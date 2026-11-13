package dev.kettle.emitter.pickle

import dev.kettle.emitter.VarargOverloadDisambiguation
import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.Scala3Variance
import dev.kettle.model.scala3.TermOwnerArg
import dev.kettle.model.scala3.TermPackageArg
import dev.kettle.model.scala3.TypeArg
import dev.kettle.util.DeepRecursiveFunction2
import dev.kettle.util.DeepRecursiveFunction3
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import dev.kettle.util.callRecursive
import dev.kettle.util.invoke
import dotty.tools.tasty.TastyBuffer
import dotty.tools.tasty.TastyFormat

/**
 * Pickles a [Scala3SourceUnit] into the bytes of a TASTY `ASTs` section, matching real scalac 3.3.8/3.8.4
 * output. Supersedes [ClassPickler], which is frozen (hard-rejects multiple/trait/generic parents, no
 * type-parameter or member support).
 *
 * Where dotc uses an address back-reference (`SHAREDtype`, `SHAREDterm`, `TYPEREFdirect`, `TYPEREFsymbol`),
 * this pickler writes the referenced node out again by name instead -- accepted by both compilers and by
 * tasty-query, keeping the pickler free of address bookkeeping (**invariant 1**). Two narrow exceptions: a
 * METHOD type parameter ([defDef]/[primaryConstructor], each with its own `patchScopeCounter` scope) has
 * no nameable owner-qualified path, so only a `TYPEREFdirect` byte address works, patched by [pickle] via
 * `dotty.tools.tasty.TastyBuffer.putNat`; and [classLevelTypeParam] writes a class-level self-referencing
 * bound as a `TYPEREFsymbol` address, because the by-name form cycles dotc's unpickler mid-completion.
 *
 * Real dotc's `TreeUnpickler` reads a type child through ONE of two readers depending on TASTY grammar
 * position, never on whether the reference is applied: genuine source-level type-tree positions accept
 * tag 162 (`APPLIEDtpt`); computed-Type positions (an `IDENTtpt`'s trailing type, a `TYPEBOUNDS` lo/hi)
 * accept tag 161 (`APPLIEDtype`) and have **no case for 162** -- writing 162 there crashes scalac with
 * `MatchError: 162`. A `semantic` flag threaded through [typeRef]/[appliedType] selects 161 at those sites.
 *
 * A `(proof: X)` note in a comment below names the test that pins the shape its sentence describes. X is a
 * `tastyDumpFixtures/<name>` folder under kettle-tasty-emitter's `src/test/resources` (real scalac compiles the
 * folder's Scala source and `TastyDumpFixtureFactoryTest` diffs the AST dump against its `expected.check`), a
 * `*GroundTruthTest` class or one of its constants holding a measured value, or a `*AcceptanceTest` that
 * compiles Scala code against this pickler's own output with real scalac.
 *
 * [Scala3DefDef]'s fields split into a TASTY-shape group read by [defDef] and a runtime-backing group this
 * pickler never reads; that class's KDoc lists both.
 */
class Scala3TreePickler(private val names: NameTableWriter) {
    /** See [defDef]'s own KDoc: a fresh scope per DEFDEF, so two sibling generic methods sharing a
     *  type-parameter name (e.g. two methods each declaring their own "A") never collide. */
    private var patchScopeCounter = 0

    /**
     * Pickles [unit] into a complete `PACKAGE` node.
     *
     * Child order (`class Pair; object Pair`): the package ref, then the class `TYPEDEF` if there is
     * one, then the object's `VALDEF` + module-class `TYPEDEF` pair. A class and its companion share
     * ONE `.tasty` and carry no explicit link node — companionship in TASTY is same-package +
     * same-base-name + same-file.
     */
    fun pickle(unit: Scala3SourceUnit): ByteArray {
        val packageRef = names.qualified(unit.packageName)
        val prefix = buffer {
            writeByte(TastyFormat.TERMREFpkg())
            writeNat(packageRef)
        }
        // Evaluated top to bottom on purpose: the class half's name-table indices are pinned by the
        // golden ASTs reference, so the class must be visited before the object.
        val classPart = unit.classDef?.let { pickleClass(it) } ?: plain(ByteArray(0))
        val objectPart = unit.objectDef?.let { pickleObject(it) } ?: plain(ByteArray(0))
        // Every method-type-parameter self-reference patch is resolved HERE, exactly once, at the only
        // point where "offset 0" truly means "the start of the ASTs section" — the same anchor
        // TastyReader.base uses to interpret every address in the file. No patch is ever left pending
        // past this call; every function above this one deals in plain, fully-resolved ByteArrays.
        return resolvePatches(
            lengthFramedPicked(TastyFormat.PACKAGE(), concatPicked([plain(prefix), classPart, objectPart])),
        )
    }

    // ---- declarations -------------------------------------------------------------------------

    private fun pickleClass(cls: Scala3ClassDef): Picked {
        val nameRef = names.utf8(cls.simpleName.toString())
        // A scope for this class's own TYPEDEF/TYPEPARAM labels, so a self-referencing class-level bound
        // (Sorter<T : Comparable<T>>, Builder<T : Builder<T>>) can address them -- see classLevelTypeParam.
        val scopeId = patchScopeCounter++
        val classLabel = "class$scopeId"
        // Evaluated top to bottom on purpose, matching real scalac's TEMPLATE child order: case-accessor
        // PARAMs precede the parents, which precede the primary constructor DEFDEF, which precedes the
        // remaining members.
        val typeParams = cls.typeParams.map { classLevelTypeParam(it, cls, classLabel, "$classLabel:${it.name}") }
        val caseAccessors = cls.caseAccessors.map { caseAccessor(it, cls) }
        val parents = pickleParents(cls)
        val constructor = primaryConstructor(cls)
        val members = cls.methods.map { defDef(it, cls) } + cls.values.flatMap { value ->
            // A MUTABLE value gets its own setter DEFDEF as an immediately-following sibling,
            // matching real scalac's own placement.
            listOf(plain(valDef(value, cls))) + if (value.isMutable) {
                listOf(
                    plain(
                        mutableSetterDefDef(
                            value,
                            cls,
                        ),
                    ),
                )
            } else {
                emptyList()
            }
        }

        val template = lengthFramedPicked(
            TastyFormat.TEMPLATE(),
            concatPicked(
                listOf(concatPicked(typeParams), plain(concat(caseAccessors)), plain(parents), constructor) + members,
            ),
        )
        val flags = buffer {
            // One order satisfies every combination real scalac emits:
            //   case class      -> CASE
            //   enum root       -> ENUM, SEALED, ABSTRACT
            //   sealed trait    -> SEALED, TRAIT
            //   sealed abstract -> SEALED, ABSTRACT
            //   plain trait     -> TRAIT
            //   private member  -> PRIVATE, LOCAL after any of the above
            // TRAIT after SEALED is safe because no shape combines TRAIT with any other flag.
            if (cls.isCase) writeByte(TastyFormat.CASE())
            if (cls.isEnum) writeByte(TastyFormat.ENUM())
            if (cls.isSealed) writeByte(TastyFormat.SEALED())
            if (cls.isTrait) writeByte(TastyFormat.TRAIT())
            if (cls.isAbstract) writeByte(TastyFormat.ABSTRACT())
            if (cls.isPrivate) {
                writeByte(TastyFormat.PRIVATE())
                writeByte(TastyFormat.LOCAL())
            }
        }
        val annotations = concat(cls.annotations.map { annotation(it, cls) })
        val typedef = lengthFramedPicked(
            TastyFormat.TYPEDEF(),
            concatPicked([plain(buffer { writeNat(nameRef) }), template, plain(flags), plain(annotations)]),
        )
        // Labelled at its own tag byte so a self-referencing class-level bound's TYPEREFsymbol prefix
        // (classSymbolRef) can address this class's own not-yet-complete TYPEDEF.
        return typedef.copy(labels = typedef.labels + (classLabel to 0))
    }

    /**
     * `@scala.annotation.internal.Child` on an enum/sealed root, one per case.
     *
     * A bare `ANNOTATION(tycon, TERMREF <case>)` typechecks fine but **crashes real dotc's own
     * exhaustivity machinery** with `scala.MatchError` inside `Annotation.Child.unapply`: that extractor
     * pattern-matches the annotation's *tree shape*, not merely its resolved type, and requires
     * `Apply(TypeApply(Select(New(tycon), <init>), <singleton-type arg>), Nil)` — i.e. `new
     * Child[Red.type]` — not a bare term-level `Child(Red)` call. [ann]'s tycon is written as an ordinary
     * by-name type reference (per invariant 1); the case reference is written as a by-name `TERMREF
     * <name> -> <owner reference>` used **in type-argument position** inside a `TYPEAPPLY`, which is how
     * TASTY encodes a term reference denoting its own singleton type (dotc itself writes `TERMREFsymbol`,
     * an address form, here written by name per invariant 1). [ownerReference] already exists for
     * exactly this "select a member of another declaration by name" shape, so it is reused here too.
     */
    private fun annotation(ann: Scala3Annotation, owner: Scala3ClassDef?): ByteArray {
        val typeTree = typeRef(ann.type, owner)
        val body = if (ann.argument == null) {
            ByteArray(0)
        } else {
            val ctorRef = names.signedRef(names.utf8(CONSTRUCTOR_NAME), names.qualified(ann.type.dottedName))
            val selectIn = buffer {
                writeNat(ctorRef)
                writeByte(TastyFormat.NEW())
            } + typeTree + typeTree
            val ctorSelect = lengthFramed(TastyFormat.SELECTin(), selectIn)
            val typeApply = lengthFramed(TastyFormat.TYPEAPPLY(), ctorSelect + childArgument(ann, owner))
            lengthFramed(TastyFormat.APPLY(), typeApply)
        }
        return lengthFramed(TastyFormat.ANNOTATION(), typeTree + body)
    }

    /**
     * `@scala.annotation.targetName("...")` on a DEFDEF -- the real JVM name
     * [dev.kettle.emitter.VarargOverloadDisambiguation.targetNames] chose for a same-erasure vararg
     * overload, in the byte shape measured from real scalac: `ANNOTATION -> TYPEREF(targetName) -> APPLY ->
     * SELECTin(<init>) -> STRINGconst`. Unlike [annotation] (which has no constructor argument at all, or a
     * type argument in TYPEAPPLY position), this constructor takes a single `java.lang.String` value
     * argument -- no `TYPEAPPLY`, a `STRINGconst` directly inside `APPLY`.
     */
    private fun targetNameAnnotation(targetName: String): ByteArray {
        val tpe = Scala3TypeRef.TopLevel(NES("scala.annotation"), NES("targetName"))
        val typeTree = typeRef(tpe, owner = null)
        val ctorRef = names.signedRef(
            names.utf8(CONSTRUCTOR_NAME),
            names.qualified(tpe.dottedName),
            [names.qualified(Scala3TypeRef.STRING.dottedName)],
        )
        val selectIn = buffer {
            writeNat(ctorRef)
            writeByte(TastyFormat.NEW())
        } + typeTree + typeTree
        val ctorSelect = lengthFramed(TastyFormat.SELECTin(), selectIn)
        val arg = buffer {
            writeByte(TastyFormat.STRINGconst())
            writeNat(names.utf8(targetName))
        }
        return lengthFramed(TastyFormat.ANNOTATION(), typeTree + lengthFramed(TastyFormat.APPLY(), ctorSelect + arg))
    }

    /**
     * The `@Child` argument, in TYPEAPPLY type-argument position. Three shapes, one per
     * [Scala3Annotation] argument kind:
     *  - a TYPE child (a case class or plain class, the common sealed-hierarchy case): the ordinary
     *    `TYPEREF <simple> -> TERMREFpkg <package>` pair [typeRef] already produces
     *  - a TOP-LEVEL term child (a Kotlin `object` subtype): `TERMREF <name> -> TERMREFpkg <package>`
     *  - a member term child (an enum case `val` in a companion): `TERMREF <name> -> THIS -> TYPEREF
     *    <owner>$ ...`
     */
    private fun childArgument(ann: Scala3Annotation, owner: Scala3ClassDef?): ByteArray {
        val argument = requireNotNull(ann.argument) { "annotation ${ann.type.dottedName} has no argument" }
        return when (argument) {
            is TypeArg -> {
                typeRef(argument.type, owner)
            }

            is TermOwnerArg -> {
                buffer {
                    writeByte(TastyFormat.TERMREF())
                    writeNat(names.utf8(argument.name.toString()))
                } + ownerReference(argument.owner)
            }

            is TermPackageArg -> {
                buffer {
                    writeByte(TastyFormat.TERMREF())
                    writeNat(names.utf8(argument.name.toString()))
                } + buffer {
                    writeByte(TastyFormat.TERMREFpkg())
                    writeNat(names.qualified(argument.packageName))
                }
            }
        }
    }

    /**
     * Parent encoding:
     *  - a trait writes each parent as a BARE type
     *  - a class writes its class parent as an `APPLY` constructor call, then each mixin as an `IDENTtpt`
     */
    private fun pickleParents(cls: Scala3ClassDef): ByteArray = if (cls.isTrait) {
        concat(cls.traitParents.map { typeRef(it, cls) })
    } else {
        val classParent = requireNotNull(cls.classParent) { "${cls.fullName} is a class with no class parent" }
        classParentApply(classParent, cls) + concat(cls.traitParents.map { identTpt(it, cls) })
    }

    /**
     * `APPLY(SELECTin(nat(ctorRef), NEW, <type>, <type>))` — a parent constructor call.
     *
     * The owner type is written a SECOND time in place of dotc's `SHAREDtype` address back-reference,
     * accepted by scalac and tasty-query.
     *
     * [ctorRef] MUST already be interned by the caller before [typeTree] is built: the parent's SIGNED
     * `<init>` name (and, inside it, the parent's dotted parts) must intern ahead of the bare
     * `TYPEREF`/`TERMREFpkg` pair. Reordering silently shifts every later name-table index with no
     * compile-time signal.
     */
    private fun constructorApply(ctorRef: Int, typeTree: ByteArray): ByteArray {
        val selectIn = buffer {
            writeNat(ctorRef)
            writeByte(TastyFormat.NEW())
        } + typeTree + typeTree
        return lengthFramed(TastyFormat.APPLY(), lengthFramed(TastyFormat.SELECTin(), selectIn))
    }

    /**
     * The class-half parent constructor call. Intern order: ctor name first, then the type.
     *
     * [owner] lets an APPLIED class parent whose type ARGUMENT is one of [owner]'s own class-level type
     * parameters resolve through [typeRef]'s existing owner-qualified chain — e.g. a Kotlin `class
     * Left<A>(a: A) : Either<A, Nothing>()` (Arrow's own case-class-extends-generic-base shape). `null`
     * (an object's own class parent, which has no class-level type parameters to qualify against)
     * preserves the exact prior behavior.
     */
    private fun classParentApply(parent: Scala3TypeRef, owner: Scala3ClassDef? = null): ByteArray {
        requireSupportedReference(parent)
        val ctorRef = names.signedRef(names.utf8(CONSTRUCTOR_NAME), names.qualified(parent.dottedName))
        return constructorApply(ctorRef, typeRef(parent, owner, semantic = true))
    }

    /**
     * `EMPTYCLAUSE` when there are no constructor value parameters; otherwise one `PARAM` per
     * [Scala3ClassDef.ctorParams], in order.
     *
     * Pickled exactly like [defDef] pickles a generic method: its own `patchScopeCounter` scope
     * (`ctorTypeParamLabels`), each class type parameter re-emitted as a fresh labelled `TYPEPARAM` via
     * [selfAwareConstructorLevelTypeParam], and every constructor value-parameter type written via
     * [selfAwareCtorParamTpt] (not [selfAwareTpt] — see its own KDoc for why) so a reference to one of
     * those fresh type parameters resolves to a `TYPEREFdirect` local-symbol address, not an
     * owner-qualified by-name `Box#T` chain. A non-generic class has no labels and writes no address
     * patch. Returns [Picked]; [pickleClass] folds it into the
     * `TEMPLATE` so this DEFDEF's own patches/labels bubble up to [pickle]'s single [resolvePatches] call.
     */
    private fun primaryConstructor(cls: Scala3ClassDef): Picked {
        val scopeId = patchScopeCounter++
        val ctorTypeParamLabels = cls.typeParams.associate { it.name to "ctor$scopeId:${it.name}" }
        val typeParams = cls.typeParams.map { param ->
            // DELIBERATE: a class is not its own enclosing class. `ctorTypeParamLabels` already
            // covers every name in `cls.typeParams`, so a bound naming one of the class's own type
            // parameters resolves via selfAwareTypeRef's self-reference match before typeRef's owner
            // branch is ever reached -- passing `cls` here would be semantically wrong. This asymmetry
            // with defDef (which DOES get the real owner) is load-bearing: it's what still lets a
            // dangling class-level type-parameter bound reach typeRef's requireNotNull(owner) throw.
            val picked = selfAwareConstructorLevelTypeParam(param, owner = null, ctorTypeParamLabels)
            picked.copy(labels = picked.labels + (ctorTypeParamLabels.getValue(param.name) to 0))
        }
        val clause = if (cls.ctorParams.isEmpty()) {
            plain(buffer { writeByte(TastyFormat.EMPTYCLAUSE()) })
        } else {
            concatPicked(
                cls.ctorParams.map { param ->
                    // The primary constructor's own PARAM types itself via IDENTtpt (name-only),
                    // unlike the already-resolved case-accessor PARAM (typeRef/TYPEREF) — the two
                    // param lists are pickled differently even though they describe the same field.
                    lengthFramedPicked(
                        TastyFormat.PARAM(),
                        concatPicked(
                            [
                                plain(buffer { writeNat(names.utf8(param.name.toString())) }),
                                selfAwareCtorParamTpt(param.type, cls, ctorTypeParamLabels),
                            ],
                        ),
                    )
                },
            )
        }
        val content = concatPicked(
            listOf(plain(buffer { writeNat(names.utf8(CONSTRUCTOR_NAME)) })) + typeParams + listOf(
                clause,
                plain(typeRef(Scala3TypeRef.UNIT, owner = null)),
                plain(buffer { writeByte(TastyFormat.STABLE()) }),
            ),
        )
        return lengthFramedPicked(TastyFormat.DEFDEF(), content)
    }

    /**
     * A case-accessor field: a `PARAM` node written directly as a `TEMPLATE` child (sibling of the primary
     * constructor `DEFDEF`, NOT a body `VALDEF` and NOT nested inside the constructor) carrying exactly
     * the [caseAccessorFlags] flag set — real scalac's own shape.
     */
    private fun caseAccessor(value: Scala3ValDef, owner: Scala3ClassDef): ByteArray {
        val nameRef = names.utf8(value.name.toString())
        return lengthFramed(
            TastyFormat.PARAM(),
            buffer { writeNat(nameRef) } + typeRef(value.type, owner) + caseAccessorFlags(),
        )
    }

    /** The case-accessor flag set is exactly one flag, `CASEaccessor` — there is no `PARAMaccessor`
     *  accessor on `TastyFormat`. */
    private fun caseAccessorFlags(): ByteArray = buffer { writeByte(TastyFormat.CASEaccessor()) }

    /**
     * A method: `DEFDEF <name> <typeParams> [<contextParams> [SPLITCLAUSE]] [<receiverParam>]
     * [SPLITCLAUSE] (<params> | EMPTYCLAUSE | nothing) <returnType> [EXTENSION]`.
     *
     * A leading `using` clause matches real scalac:
     *   `def f(using x: T): R`         -> PARAM(GIVEN), no separator
     *   `def f(using x: T)(y: U): R`   -> PARAM(GIVEN), SPLITCLAUSE, PARAM
     *   `def f(using x: T)(): R`       -> PARAM(GIVEN), EMPTYCLAUSE (Kettle's own always-parenthesized shape)
     * `GIVEN` is written INSIDE each context PARAM's own length-framed body, right after its type tree —
     * NOT in the trailing-flags slot where `EXTENSION` lives. An empty `contextParams` emits zero new
     * bytes, so this is a pure additive change; a context clause plus an extension receiver combines the
     * same way (`[PARAM(GIVEN), SPLITCLAUSE, PARAM]`).
     *
     * Extension methods match real scalac too:
     *   receiver + zero own params -> PARAM(receiver), EMPTYCLAUSE, <returnType>, EXTENSION
     *   receiver + N own params    -> PARAM(receiver), SPLITCLAUSE, PARAM x N, <returnType>, EXTENSION
     * `SPLITCLAUSE` separates the receiver clause from a NON-EMPTY own clause only; `EMPTYCLAUSE` needs no
     * separator. `EXTENSION` is written LAST, after the return type — the same trailing-flags slot
     * `pickleClass()` uses for CASE/ENUM/SEALED/TRAIT/ABSTRACT. A null `receiverParam` emits neither byte.
     *
     * A method's OWN declared type parameters (`fun <A> identity(a: A): A`) reuse
     * [constructorLevelTypeParam]'s flag set exactly (no `PRIVATE`/`LOCAL`/variance), unlike
     * [classLevelTypeParam]'s, and are written FIRST, before the receiver/own-parameter clauses.
     *
     * Once a method declares its own type parameter, its receiver/parameter/return types can reference
     * that same parameter (`fun <A> A.left(): Either<A, Nothing>`). Such a reference pickles as
     * `IDENTtpt(name) -> TYPEREFdirect(<address>)`, where the address is the exact byte offset of the
     * `TYPEPARAM` node's own tag relative to the start of the `ASTs` section — the one narrow address
     * back-reference this pickler ever writes (class KDoc, invariant 1), because a method type parameter
     * is not a class member and so has no by-name owner chain to qualify it. Every such address is a
     * small, purely LOCAL patch resolved before [defDef] returns (see [resolvePatches]); a
     * [Scala3DefDef] with no `typeParams` writes no address patch
     * (`selfAwareTpt`/`selfAwareTypeRef` degrade to a no-op wrapper around [tpt]/[typeRef]).
     */
    private fun defDef(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
        targetName: String? = null,
    ): Picked {
        // Labels are keyed by a STRING unique to this one defDef() call, not by the bare type-parameter
        // name: two independent generic methods sharing the SAME owner (e.g. two sibling members of one
        // object, both declaring their own "A") would otherwise collide once concatPicked merges every
        // sibling's labels into one flat map -- the LAST "A" written would silently win, and an EARLIER
        // method's patch would resolve to a LATER method's TYPEPARAM address. `patchScopeCounter` (an
        // instance field, since one Scala3TreePickler instance pickles exactly one Scala3SourceUnit — see
        // the class KDoc/every call site) guarantees a fresh scope per DEFDEF regardless of sibling names.
        val scopeId = patchScopeCounter++
        val methodTypeParamLabels = def.typeParams.associate { it.name to "defdef$scopeId:${it.name}" }

        // Each clause below is a separate `val`, evaluated top to bottom in this exact order, because that
        // order fixes name-table intern order -- it must match real scalac's own clause order (context
        // names, then the receiver name, then own parameter names, then the trailing suspend parameter).
        // Reordering these `val`s changes intern order, so the clause-building logic lives in helper
        // functions while every call site stays here, in this sequence.
        val contextClause = pickleUsingParams(def.contextParams, owner, methodTypeParamLabels)

        // SPLITCLAUSE separates the using clause from a following NON-EMPTY clause only -- EMPTYCLAUSE is
        // self-delimiting and needs no separator, the same rule the receiver clause already follows.
        val contextSplitClause = pickleSplitClauseIfBothNonEmpty(
            leftNonEmpty = def.contextParams.isNotEmpty(),
            rightNonEmpty = def.receiverParam != null || def.params.isNotEmpty(),
        )

        val receiverClause = pickleReceiverClause(def.receiverParam, owner, methodTypeParamLabels)

        val splitClause = pickleSplitClauseIfBothNonEmpty(
            leftNonEmpty = def.receiverParam != null,
            rightNonEmpty = def.params.isNotEmpty(),
        )

        val clause = pickleOwnParamClause(def, owner, methodTypeParamLabels)

        // The trailing `using Continuation[T]` clause -- a suspend-derived DEFDEF only, built by the same
        // [pickleUsingParams] helper as contextClause above (identical PARAM(name, type, GIVEN) inner
        // shape), just fed def.suspendClause?.param instead of def.contextParams, and positioned AFTER
        // `clause` (the ordinary own params) rather than before it. The SPLITCLAUSE rule mirrors
        // contextSplitClause's own "only between two non-empty clauses" rule, measured separately for this
        // TRAILING position as [..own PARAMs.., SPLITCLAUSE, PARAM]
        // (proof: tastyDumpFixtures/scala-trailing-using-clause-splitclause-placement).
        val trailingUsingClause = pickleUsingParams(
            listOfNotNull(def.suspendClause?.param),
            owner,
            methodTypeParamLabels,
        )

        val trailingSplitClause = pickleSplitClauseIfBothNonEmpty(
            leftNonEmpty = def.suspendClause != null,
            rightNonEmpty = def.params.isNotEmpty(),
        )

        val rhs = pickleDefDefRhsPlaceholder(def.isAbstract)

        val flags = pickleDefDefFlags(def)

        // A TYPEPARAM's own tag byte is the target every self-reference patch resolves against — labelled
        // at LOCAL offset 0 of its own Picked, so concatPicked's uniform shifting lands it at the right
        // final offset with no separate offset bookkeeping here.
        val typeParams = pickleMethodTypeParams(def.typeParams, owner, methodTypeParamLabels)

        // Built LAST, immediately before content is assembled -- this DEFDEF's own name/params/tpt must
        // intern first, matching real scalac's own flags-then-annotations order (mirroring pickleClass).
        val annotations = plain(targetName?.let { targetNameAnnotation(it) } ?: ByteArray(0))

        val content = concatPicked(
            listOf(plain(buffer { writeNat(names.utf8(def.name.toString())) })) + typeParams + listOf(
                contextClause,
                contextSplitClause,
                receiverClause,
                splitClause,
                clause,
                trailingSplitClause,
                trailingUsingClause,
                // A suspend-derived DEFDEF's return type pickles as ORtype(<returnType>,
                // CoroutineSuspended) instead of the bare type -- every other DEFDEF keeps selfAwareTpt's
                // existing, unchanged path. Evaluated INLINE here, not as an earlier `val` -- this
                // DEFDEF's own name must intern BEFORE its return type (the golden name-table order
                // every other slot in this list already preserves; hoisting this into a val declared
                // before `content` would intern the return type FIRST instead, shifting every later
                // name-table index for every DEFDEF, suspend or not).
                pickleDefDefReturnType(def, owner, methodTypeParamLabels),
                rhs,
                flags,
                annotations,
            ),
        )
        // Deliberately NOT resolved here: this DEFDEF's own byte-0 is not yet "the start of the ASTs
        // section" (it still needs to be embedded in a TEMPLATE, a TYPEDEF, and a PACKAGE) — resolving now
        // would patch in the wrong (too-small) address. Every patch/label bubbles up, unresolved, to
        // pickle()'s own top level, the only place "offset 0" is truly the ASTs section's own start.
        return lengthFramedPicked(TastyFormat.DEFDEF(), content)
    }

    /**
     * The PARAM list for a `using` clause -- each parameter carries a trailing GIVEN flag byte. Shared by
     * [defDef]'s leading context-parameter clause and its trailing suspend-continuation clause, which pickle
     * to the identical PARAM(name, type, GIVEN) shape and differ only in which params they're given and
     * where the caller places the result.
     */
    private fun pickleUsingParams(
        params: List<Scala3Param>,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = concatPicked(
        params.map { param ->
            val inner = concatPicked(
                [
                    plain(buffer { writeNat(names.utf8(param.name.toString())) }),
                    selfAwareTpt(param.type, owner, methodTypeParamLabels),
                    plain(buffer { writeByte(TastyFormat.GIVEN()) }),
                ],
            )
            lengthFramedPicked(TastyFormat.PARAM(), inner)
        },
    )

    /** A SPLITCLAUSE byte, written only when both neighbouring clauses are non-empty; otherwise nothing. */
    private fun pickleSplitClauseIfBothNonEmpty(leftNonEmpty: Boolean, rightNonEmpty: Boolean): Picked = plain(
        if (leftNonEmpty && rightNonEmpty) {
            buffer { writeByte(TastyFormat.SPLITCLAUSE()) }
        } else {
            ByteArray(0)
        },
    )

    /**
     * The receiver's own PARAM, evaluated as its own `val` at [defDef]'s call site (not folded into
     * [pickleUsingParams]) because the receiver's name must intern BEFORE the own parameters' names,
     * exactly matching real scalac's own clause order, so this stays a distinct step rather than a shared
     * loop over an assembled param list.
     */
    private fun pickleReceiverClause(
        receiverParam: Scala3Param?,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = receiverParam?.let { rp ->
        val inner = concatPicked(
            [
                plain(
                    buffer {
                        writeNat(names.utf8(rp.name.toString()))
                    },
                ),
                selfAwareTpt(rp.type, owner, methodTypeParamLabels),
            ],
        )
        lengthFramedPicked(TastyFormat.PARAM(), inner)
    } ?: plain(ByteArray(0))

    /**
     * The method's own, non-contextual parameter clause. [Scala3Param.isVararg] maps its single element to
     * `scala.Array[T]`'s repeated-parameter encoding instead of a bare PARAM -- validated here rather than
     * at construction time because it is this pickling step, not [Scala3DefDef] itself, that depends on
     * the `scala.Array[T]` shape and the trailing position.
     */
    private fun pickleOwnParamClause(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = when {
        def.params.isNotEmpty() -> {
            concatPicked(
                def.params.map { param ->
                    require(!param.isVararg || (param.type.isScalaArray && param.type.typeArguments.size == 1)) {
                        "a repeated parameter's own type must be the scala.Array[T] mapping; got " +
                            "${param.type} for '${param.name}'"
                    }
                    require(!param.isVararg || param === def.params.last()) {
                        "a repeated parameter must be the last parameter of its clause; got '${param.name}' " +
                            "in ${def.name}"
                    }
                    val paramType = if (param.isVararg) {
                        Scala3TypeRef.repeated(param.type.typeArguments.single())
                    } else {
                        param.type
                    }
                    val inner = concatPicked(
                        [
                            plain(buffer { writeNat(names.utf8(param.name.toString())) }),
                            selfAwareTpt(paramType, owner, methodTypeParamLabels),
                        ],
                    )
                    lengthFramedPicked(TastyFormat.PARAM(), inner)
                },
            )
        }

        def.hasParamClause -> {
            plain(buffer { writeByte(TastyFormat.EMPTYCLAUSE()) })
        }

        else -> {
            plain(ByteArray(0))
        }
    }

    /**
     * A minimal placeholder rhs, written strictly between the return-type `tpt` and the flags block -- the
     * byte-order contract `TreeUnpickler.createMemberSymbol` reads (name -> params -> tpt -> rhs (MAY be
     * empty) -> modifiers). It is a single `UNITconst` byte (TASTY tag 2, a "simple tree tag" needing no
     * length framing), the absolute minimal legal non-empty rhs term (verified: real scalac 3.3.8/3.8.4
     * accepts it and real JVM execution still dispatches correctly to kotlinc's real compiled bytecode via
     * runtime backing -- the placeholder is compile-time-only scaffolding, NEVER executed).
     *
     * WHY a placeholder is needed at all: real dotc's `TreeUnpickler.normalizeFlags` computes the
     * `Deferred` (abstract) flag PURELY from rhs ABSENCE (`rhsIsEmpty`, i.e. `nothingButMods(end)` -- true
     * iff the NEXT byte after `tpt` is already a modifier tag), never from any explicit flags byte, for any
     * non-constructor, non-`PARAM`-tagged term member: `if (lacksDefinition && tag != PARAM) flags |=
     * Deferred`. Kettle writes no real body for any member (dispatch happens via runtime-backing
     * bytecode patches, never via a pickled tree), so without this placeholder EVERY derived method would
     * look abstract to dotc regardless of the real Kotlin source.
     *
     * Written ONLY when `!isAbstract` -- a genuinely-abstract member's rhs stays empty,
     * and dotc's own `Deferred` inference then correctly still applies.
     */
    private fun pickleDefDefRhsPlaceholder(isAbstract: Boolean): Picked = plain(
        if (!isAbstract) {
            buffer { writeByte(TastyFormat.UNITconst()) }
        } else {
            ByteArray(0)
        },
    )

    /**
     * The explicit `ABSTRACT` TASTY flag: written for a genuinely abstract member, BEFORE the existing
     * `EXTENSION` byte -- symmetry with `pickleClass`'s own already-correct class-level `ABSTRACT` write.
     * This is belt-and-braces, not the load-bearing mechanism: dotc's own `rhsIsEmpty`-driven inference in
     * [pickleDefDefRhsPlaceholder] already handles the semantic on its own (an explicit flag write ALONE,
     * with no rhs change, would be a complete no-op for the false-abstract direction).
     *
     * Deliberately untouched siblings, each for its own measured reason: [primaryConstructor]/
     * [moduleConstructor] are constructor-named, structurally exempt from `normalizeFlags`' `Deferred`
     * inference (`!name.isConstructorName`); [moduleValue] already writes a real initializer
     * ([constructorApply]), so its rhs was never empty; [caseAccessor] uses the TASTY `PARAM` tag, which
     * `normalizeFlags`' own `tag != PARAM` guard structurally exempts regardless of flags; [enumCaseValDef]
     * is an enum case's companion `val`, deliberately body-less with its own measured `CASE, STATIC, ENUM`
     * flag set -- it has no `isAbstract` fact at all (its input is a [Scala3EnumCase], not a
     * [Scala3ValDef]) and no measured symptom (objects are never subclassed).
     */
    private fun pickleDefDefFlags(def: Scala3DefDef): Picked = plain(
        buffer {
            if (def.isAbstract) writeByte(TastyFormat.ABSTRACT())
            if (def.isExtension) writeByte(TastyFormat.EXTENSION())
        },
    )

    private fun pickleMethodTypeParams(
        typeParams: List<Scala3TypeParam>,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): List<Picked> = typeParams.map { param ->
        val picked = selfAwareConstructorLevelTypeParam(param, owner, methodTypeParamLabels)
        picked.copy(labels = picked.labels + (methodTypeParamLabels.getValue(param.name) to 0))
    }

    /**
     * orTypePicked is modeled 1:1 on the already-shipped andTypePicked (both operands through
     * selfAwareTypeRef with semantic = true, mirroring upperBoundTree's own semantic=true convention for a
     * semantic, non-tree-position type) -- see [defDef]'s own call site for why this must stay evaluated
     * inline there rather than hoisted into an earlier `val`.
     */
    private fun pickleDefDefReturnType(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = if (def.suspendClause != null) {
        orTypePicked(def.returnType, Scala3TypeRef.COROUTINE_SUSPENDED, owner, methodTypeParamLabels)
    } else {
        selfAwareTpt(def.returnType, owner, methodTypeParamLabels)
    }

    /**
     * The identical placeholder-rhs mechanism [defDef] carries, applied to a
     * `VALDEF` — see that function's own KDoc for the full `normalizeFlags`/`rhsIsEmpty` rationale, quoted
     * there in full, and for the reasoning behind each of the five deliberately-untouched sibling writers.
     * The placeholder (`TastyFormat.UNITconst()`, a single byte, no length framing) is written strictly
     * between `tpt` and the `MUTABLE` byte, exactly when `!value.isAbstract`; a genuinely-abstract property's
     * rhs stays empty. The explicit `ABSTRACT` flag is written for a
     * genuinely-abstract property BEFORE the `MUTABLE` byte — belt-and-braces, not load-bearing; dotc's
     * own rhs-absence inference already handles the semantic on its own.
     *
     * Only matters for a PLAIN-class constructor `val`/class-body property pickled through THIS path — a
     * `data class` constructor accessor routes through [caseAccessor]'s `PARAM` tag instead, structurally
     * exempt (see [Scala3ValDef.isAbstract]'s own KDoc).
     *
     * [Scala3ValDef.targetName] is written verbatim; this writer never decides it. For an ABSTRACT property
     * whose real JVM getter differs from its Kotlin name, dotc makes every Scala override repeat an
     * inherited `@targetName` (E164), so the mapper leaves a fresh abstract property of a top-level class
     * unaliased and [dev.kettle.emitter.classfile.RuntimeBackingSpec]'s root-direct [dev.kettle.emitter.classfile.RuntimeBackingSpec.DirectBoxBridgeRoot] spec instead
     * turns the real, abstract getter (`getKindLike()`) into a concrete forwarder to the Kotlin-named member,
     * so a Scala subclass overrides the plain name with no annotation. Interface-owned abstract properties
     * (`Continuation.context`) and abstract overrides still carry the alias.
     */
    private fun valDef(value: Scala3ValDef, owner: Scala3ClassDef?): ByteArray = lengthFramed(
        TastyFormat.VALDEF(),
        buffer { writeNat(names.utf8(value.name.toString())) } + tpt(value.type, owner) + buffer {
            if (!value.isAbstract) writeByte(TastyFormat.UNITconst())
        } + buffer {
            if (value.isAbstract) writeByte(TastyFormat.ABSTRACT())
            if (value.isMutable) writeByte(TastyFormat.MUTABLE())
        } + (value.targetName?.let { targetNameAnnotation(it.toString()) } ?: ByteArray(0)),
    )

    /**
     * The synthetic setter `DEFDEF` a `MUTABLE` (Kotlin `var`) class-body [Scala3ValDef] needs alongside its
     * own [valDef] — a class-body property ONLY; a
     * primary-constructor `var` is [Scala3ClassDef.caseAccessors]' own distinct PARAM/CASEaccessor shape,
     * unaffected. Real scalac pickles a
     * class-body `var x: T` as `DEFDEF x_= (x$1: T): Unit`, flagged both `MUTABLE` and `FIELDaccessor`,
     * immediately following the VALDEF itself (proof: tastyDumpFixtures/scala-class-body-mutable-var-setter).
     * Body-less, the same convention every other ordinary
     * DEFDEF here already follows — [dev.kettle.emitter.classfile.PlainAccessorRuntimeBacking]'s own setter
     * counterpart dispatches to kotlinc's REAL compiled `setX(...)` method (or a direct field write) at
     * runtime; this DEFDEF exists purely so a Scala 3 caller's own typechecking sees a real settable member
     * (`b.x = 5` desugars to a call on exactly this method).
     */
    private fun mutableSetterDefDef(value: Scala3ValDef, owner: Scala3ClassDef?): ByteArray {
        val nameRef = names.utf8("${value.name}_=")
        val paramNameRef = names.utf8("${value.name}\$1")
        val param = lengthFramed(
            TastyFormat.PARAM(),
            buffer { writeNat(paramNameRef) } + typeRef(value.type, owner),
        )
        val content = buffer { writeNat(nameRef) } + param + typeRef(Scala3TypeRef.UNIT, owner = null) +
            // Unconditional placeholder rhs -- this synthetic setter is
            // Kettle-synthesized and never abstract by construction (see [defDef]'s own KDoc for the
            // full mechanism this placeholder exists for).
            buffer { writeByte(TastyFormat.UNITconst()) } + buffer {
                writeByte(TastyFormat.MUTABLE())
                writeByte(TastyFormat.FIELDaccessor())
            }
        return lengthFramed(TastyFormat.DEFDEF(), content)
    }

    // ---- objects and modules --------------------------------------------------------------------

    /**
     * The measured `VALDEF <name> ... OBJECT` + `TYPEDEF OBJECTCLASS(<name>) TEMPLATE(...) OBJECT` pair.
     *
     * DERIVED, not byte-measured: dotc writes `TYPEREFsymbol`/`SHAREDterm`/`SHAREDtype` address
     * back-references throughout this shape. Each is replaced here by writing the referenced node out
     * again by name, the same substitution proved accepted by real scalac for the class half. No golden
     * byte array covers this shape (proof: `ObjectShapeAcceptanceTest`).
     *
     * `writeReplace` (serialization support) and the `@SourceFile` annotation are deliberately omitted;
     * measured as unnecessary for a consumer to typecheck against.
     *
     * Enum companions: [Scala3ObjectDef.enumCases] pickles one flagged `val` per case
     * (never a nested case class -- locked for runtime-representation correctness
     * against Kotlin's one-JVM-class enum bytecode) plus any [Scala3ObjectDef.typeAliases].
     */
    private fun pickleObject(obj: Scala3ObjectDef): Picked {
        require(!obj.isPrivate) { "${obj.simpleName} is private but is not a member of an owning companion" }
        return concatPicked([plain(moduleValue(obj, owner = null)), moduleClass(obj, owner = null)])
    }

    /**
     * [owner]: non-null only when [obj] is a NESTED companion (one of another object's own
     * [Scala3ObjectDef.nestedObjects]) — the outer's own [Scala3ClassDef.owner] the matching
     * [Scala3ObjectDef.nestedClasses] entry carries, threaded straight through by [moduleClass]'s own
     * `nested` recursion. A top-level object (every [pickleObject] call) passes `owner = null` and gets
     * the package-rooted `TERMREFpkg` form (see [moduleClassTypeRef]).
     */
    private fun moduleValue(obj: Scala3ObjectDef, owner: Scala3TypeRef?): ByteArray {
        val valueNameRef = names.utf8(obj.simpleName.toString()) // interned first, like every other declaration
        val moduleClassNameRef = moduleClassNameRef(obj)
        val moduleType = moduleClassTypeRef(obj, owner)
        val tpt = buffer {
            writeByte(TastyFormat.IDENTtpt())
            writeNat(moduleClassNameRef)
        } + moduleType
        // A nested companion has no simple dotted fullName (Scala3ObjectDef carries no owner field of its
        // own) -- build the source-level dotted spelling ("pkg.Root.Inner") from the SAME owner chain
        // ownerModuleTypeRef already walks, via Scala3TypeRef.dottedName. This is only the constructor's
        // OWN signature spelling in the name table (the `new Inner$()` initializer below), not a symbol
        // resolution path -- unlike moduleClassTypeRef/moduleValueTermRef, which genuinely must be
        // owner-qualified for scalac to resolve the member at all.
        val ctorResultDottedName = if (owner != null) {
            Scala3TypeRef.Nested(owner, obj.simpleName).dottedName
        } else {
            obj.fullName
        }
        val ctorRef = names.signedRef(
            names.utf8(CONSTRUCTOR_NAME),
            names.objectClass(names.qualified(ctorResultDottedName)),
        )
        val initializer = constructorApply(ctorRef, moduleType)
        return lengthFramed(
            TastyFormat.VALDEF(),
            buffer { writeNat(valueNameRef) } + tpt + initializer + moduleFlags(obj),
        )
    }

    /** See [moduleValue]'s KDoc for [owner]. */
    private fun moduleClass(obj: Scala3ObjectDef, owner: Scala3TypeRef?): Picked = moduleClassFunction(obj, owner)

    private val moduleClassFunction: DeepRecursiveFunction2<Scala3ObjectDef, Scala3TypeRef?, Picked> =
        DeepRecursiveFunction { (obj, owner) ->
            val nameRef = moduleClassNameRef(obj)
            val parents =
                classParentApply(obj.classParent) + concat(obj.traitParents.map { identTpt(it, owner = null) })
            val selfDef = buffer {
                writeByte(TastyFormat.SELFDEF())
                writeNat(names.utf8(SELF_NAME))
                writeByte(TastyFormat.SINGLETONtpt())
            } + moduleValueTermRef(obj, owner)
            val constructor = moduleConstructor()
            val nested = nestedObjectMembersFunction.callRecursive(Pair(obj, owner))
            // The shared collision decision, computed ONCE per object -- both this pickler and
            // RuntimeBackingSpec's own forwarder consult VarargOverloadDisambiguation so they always agree.
            val varargTargetNames = VarargOverloadDisambiguation.targetNames(obj.methods)
            val members = buildList {
                for (enumCase in obj.enumCases) {
                    add(plain(enumCaseValDef(enumCase)))
                }
                for (defDef in obj.methods) {
                    add(
                        defDef(
                            defDef,
                            owner = null,
                            targetName = varargTargetNames[VarargOverloadDisambiguation.keyOf(defDef)],
                        ),
                    )
                }
                for (valDef in obj.values) {
                    // A MUTABLE valDef gets its own setter DEFDEF as an immediately-following sibling, mirroring
                    // pickleClass's placement for a class-body var and real scalac's object-body shape
                    // (proof: tastyDumpFixtures/scala-object-body-mutable-var-setter).
                    add(plain(valDef(valDef, owner = null)))
                    if (valDef.isMutable) add(plain(mutableSetterDefDef(valDef, owner = null)))
                }

                for (alias in obj.typeAliases) {
                    add(typeAlias(alias))
                }
                addAll(nested)
            }
            val template = lengthFramedPicked(
                TastyFormat.TEMPLATE(),
                concatPicked(listOf(plain(parents), plain(selfDef), plain(constructor)) + members),
            )
            return@DeepRecursiveFunction lengthFramedPicked(
                TastyFormat.TYPEDEF(),
                concatPicked([plain(buffer { writeNat(nameRef) }), template, plain(moduleFlags(obj))]),
            )
        }

    private val nestedObjectMembersFunction: DeepRecursiveFunction2<Scala3ObjectDef, Scala3TypeRef?, List<Picked>> =
        DeepRecursiveFunction { (obj, objOwner) ->
            val companionMembers =
                DeepRecursiveFunction2<Scala3ObjectDef, Scala3TypeRef?, List<Picked>> { (nestedObj, owner) ->
                    [plain(moduleValue(nestedObj, owner = owner)), callRecursive(moduleClassFunction, nestedObj, owner)]
                }

            // One TYPEDEF/VALDEF/TYPEDEF$ triple per nested case class, in the order TYPEDEF(Inner),
            // VALDEF(Inner), TYPEDEF(Inner$) (proof: `ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS`).
            // Recursion is free: pickleClass()/moduleValue()/moduleClass() already handle
            // everything a nested case class and its own companion need, because both are ordinary
            // Scala3ClassDef/Scala3ObjectDef values -- no new writer, no new node kind. cls.owner (the
            // invariant that every nestedClasses entry carries one) is threaded through as the nested companion's
            // OWN owner, so ITS moduleValue/moduleClass calls route through ownerReference too.
            val paired = obj.nestedClasses.flatMap { cls ->
                listOf(pickleClass(cls)) + (
                    obj.nestedObjects
                        .firstOrNull { it.simpleName == cls.simpleName }
                        ?.let { callRecursive(companionMembers, it, cls.owner) }
                        .orEmpty()
                )
            }
            // A `nestedObjects` entry with NO matching `nestedClasses` sibling is a
            // standalone nested singleton -- a Kotlin `object`/`data object` that is a sealed-hierarchy child
            // declared in its parent's class body (http4k's real `sealed class BodyMode { data object Memory }`
            // shape). Emitted as a PLAIN module member of [obj] (`moduleFlags`
            // unchanged: `OBJECT`, never `CASE`), via the SAME
            // `moduleValue`/`moduleClass` pair the paired branch above already calls, owner-qualified against
            // [obj] itself -- the identical owner shape `cls.owner` carries for a paired nested case-class
            // companion (`Scala3TypeRef(obj.packageName, obj.simpleName)`, never a second owner-computation
            // path). Appended AFTER the paired entries, so an object carrying both keeps the paired entries'
            // order, and an object with NO standalone entries pickles only its paired entries.
            val pairedNestedObjectNames = obj.nestedClasses.map { it.simpleName }.toSet()
            val standaloneNestedObjects = obj.nestedObjects.filterNot { it.simpleName in pairedNestedObjectNames }
            val standaloneOwner = if (objOwner == null) {
                Scala3TypeRef.inPackage(obj.packageName, obj.simpleName)
            } else {
                Scala3TypeRef(null, obj.simpleName, owner = objOwner)
            }
            val standaloneNested = standaloneNestedObjects.flatMap {
                callRecursive(companionMembers, it, standaloneOwner)
            }
            paired + standaloneNested
        }

    /**
     * An enum case's companion `val`: a `VALDEF <name> <enum type> [CASE, STATIC, ENUM]` — deliberately NO
     * initializer. Real dotc writes `$new(<ordinal>, "<name>")` there; Kettle emits signatures only, and a
     * body-less `VALDEF` was measured accepted. The runtime value comes from the real forwarder
     * generated into the enum's companion `.class`, not from TASTY.
     *
     * Flag order: `CASE`, `STATIC`, `ENUM` (proof: `EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS`).
     */
    private fun enumCaseValDef(case: Scala3EnumCase): ByteArray {
        val nameRef = names.utf8(case.name.toString())
        return lengthFramed(
            TastyFormat.VALDEF(),
            buffer { writeNat(nameRef) } + typeRef(case.enumType, owner = null) + enumCaseFlags(),
        )
    }

    /** The enum-case VALDEF flag set, in the order [enumCaseValDef]'s KDoc gives. */
    private fun enumCaseFlags(): ByteArray = buffer {
        writeByte(TastyFormat.CASE())
        writeByte(TastyFormat.STATIC())
        writeByte(TastyFormat.ENUM())
    }

    /**
     * A type alias member: a `TYPEDEF <name> <bare type>` — no `TEMPLATE`, which is what distinguishes a
     * type alias from a class/module `TYPEDEF`. A case-class companion needs this to give its own
     * `MirroredMonoType` alias to `scala.deriving.Mirror.Product`'s `MirroredMonoType`; an enum companion
     * reuses it verbatim for its own `MirroredMonoType` alias to `scala.deriving.Mirror.Sum`'s.
     * `owner` is always `null` here because every [Scala3TypeAlias] target measured so far is
     * either a package-rooted or owner-qualified [Scala3TypeRef], never a type-parameter reference.
     *
     * A GENERIC alias (`alias.typeParams` non-empty, e.g. `type AtomicRef[T] = AtomicReference[T]`) instead
     * writes a `TYPEDEF <name> LAMBDAtpt(TYPEPARAM..., body)`, real scalac's own shape
     * (proof: tastyDumpFixtures/scala-generic-type-alias-lambdatpt). Each type parameter is its own fresh
     * `patchScopeCounter` scope (same mechanism [defDef] uses for a method's own type parameters): a
     * reference to it inside `body` resolves via [selfAwareTypeRef]'s `TYPEREFdirect` address patch, since
     * a type-lambda-bound parameter has no nameable owner-qualified path, exactly like a method's own.
     */
    private fun typeAlias(alias: Scala3TypeAlias): Picked {
        val nameRef = names.utf8(alias.name.toString())
        if (alias.typeParams.isEmpty()) {
            return plain(
                lengthFramed(
                    TastyFormat.TYPEDEF(),
                    buffer { writeNat(nameRef) } + typeRef(alias.target, owner = null),
                ),
            )
        }
        val scopeId = patchScopeCounter++
        val typeParamLabels = alias.typeParams.associate { NES(it) to "alias$scopeId:$it" }
        val typeParamNodes = alias.typeParams.map { name ->
            val picked = selfAwareConstructorLevelTypeParam(Scala3TypeParam(NES(name)), owner = null, typeParamLabels)
            picked.copy(labels = picked.labels + (typeParamLabels.getValue(NES(name)) to 0))
        }
        val body = selfAwareTypeRef(alias.target, owner = null, typeParamLabels)
        val lambda = lengthFramedPicked(TastyFormat.LAMBDAtpt(), concatPicked(typeParamNodes + listOf(body)))
        return lengthFramedPicked(
            TastyFormat.TYPEDEF(),
            concatPicked([plain(buffer { writeNat(nameRef) }), lambda]),
        )
    }

    /**
     * `OBJECT`, then `SYNTHETIC` for the `<File>$package` facade. Measured order. A private member object is
     * `PRIVATE OBJECT LOCAL`, as scalac writes `private object P` in an object (dumped from scalac 3.9.0).
     */
    private fun moduleFlags(obj: Scala3ObjectDef): ByteArray = buffer {
        if (obj.isPrivate) writeByte(TastyFormat.PRIVATE())
        writeByte(TastyFormat.OBJECT())
        if (obj.isPrivate) writeByte(TastyFormat.LOCAL())
        if (obj.isSynthetic) writeByte(TastyFormat.SYNTHETIC())
    }

    /** A module class has no type parameters and no value parameters. */
    private fun moduleConstructor(): ByteArray = lengthFramed(
        TastyFormat.DEFDEF(),
        buffer { writeNat(names.utf8(CONSTRUCTOR_NAME)) } + buffer { writeByte(TastyFormat.EMPTYCLAUSE()) } + typeRef(
            Scala3TypeRef.UNIT,
            owner = null,
        ) + buffer { writeByte(TastyFormat.STABLE()) },
    )

    /** `Solo$` — an OBJECTCLASS name-table entry over the base name. */
    private fun moduleClassNameRef(obj: Scala3ObjectDef): Int = names.objectClass(names.utf8(obj.simpleName.toString()))

    /**
     * By-name replacement for dotc's `TYPEREFsymbol` reference to the module class.
     *
     * [owner] non-null (a NESTED companion, e.g. `Inner$` inside `Root$`) routes through the SAME
     * [ownerReference] chain a nested-class reference uses ([typeRef]'s `Nested` branch),
     * instead of the package-rooted `TERMREFpkg` form — a package-rooted self-type on a member nested
     * inside another object's own TEMPLATE leaves `Root.Inner` unresolvable
     * (`value Inner is not a member of object Root`).
     */
    private fun moduleClassTypeRef(obj: Scala3ObjectDef, owner: Scala3TypeRef?): ByteArray = buffer {
        writeByte(TastyFormat.TYPEREF())
        writeNat(moduleClassNameRef(obj))
    } + (
        if (owner != null) {
            ownerReference(owner)
        } else {
            buffer {
                writeByte(TastyFormat.TERMREFpkg())
                writeNat(names.qualified(obj.packageName))
            }
        }
    )

    /** By-name replacement for dotc's `TERMREFsymbol` reference to the module VALUE. See [moduleClassTypeRef]'s KDoc for [owner]. */
    private fun moduleValueTermRef(obj: Scala3ObjectDef, owner: Scala3TypeRef?): ByteArray = buffer {
        writeByte(TastyFormat.TERMREF())
        writeNat(names.utf8(obj.simpleName.toString()))
    } + (
        if (owner != null) {
            ownerReference(owner)
        } else {
            buffer {
                writeByte(TastyFormat.TERMREFpkg())
                writeNat(names.qualified(obj.packageName))
            }
        }
    )

    // ---- type parameters ----------------------------------------------------------------------

    /**
     * The hi-bound tree for a type parameter — a single `TYPEREF` when [Scala3TypeParam.upperBound] is the
     * only bound, or a left-nested `ANDtype` (tag 165) intersection `A & B [& C ...]` when
     * [Scala3TypeParam.additionalUpperBounds] is non-empty.
     *
     * An EMPTY [Scala3TypeParam.additionalUpperBounds] writes the single bound's \`TYPEREF\` alone, never an
     * \`ANDtype\` wrapper.
     *
     * Measured shape: `andtype hi-position: other` /
     * `andtype nesting: left-associative`. Operands are written BARE (no `IDENTtpt` sugar), matching the
     * class-level `TYPEBOUNDS` native encoding and this file's established simplification for every other
     * bound; real scalac unpickles a bare `ANDtype` in the `TYPEBOUNDStpt` slot too
     * (proof: `IntersectionBoundShapeAcceptanceTest`).
     */
    private fun upperBoundTree(
        param: Scala3TypeParam,
        owner: Scala3ClassDef?,
        semantic: Boolean = false,
    ): ByteArray = if (param.additionalUpperBounds.isEmpty()) {
        typeRef(param.upperBound, owner, semantic)
    } else {
        andType(listOf(param.upperBound) + param.additionalUpperBounds, owner, semantic)
    }

    /** Left-nested `ANDtype(ANDtype(A, B), C)` fold over [refs] (2+ elements), bare operands. */
    private fun andType(
        refs: List<Scala3TypeRef>,
        owner: Scala3ClassDef?,
        semantic: Boolean = false,
    ): ByteArray = refs.drop(1).fold(typeRef(refs.first(), owner, semantic)) { acc, r ->
        lengthFramed(TastyFormat.ANDtype(), acc + typeRef(r, owner, semantic))
    }

    /** [upperBoundTree]'s self-aware `Picked` counterpart for [selfAwareConstructorLevelTypeParam]. */
    private fun upperBoundTreePicked(
        param: Scala3TypeParam,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = if (param.additionalUpperBounds.isEmpty()) {
        selfAwareTypeRef(param.upperBound, owner, methodTypeParamLabels)
    } else {
        andTypePicked(listOf(param.upperBound) + param.additionalUpperBounds, owner, methodTypeParamLabels)
    }

    /**
     * [andType]'s `Picked` counterpart — routes each operand through [selfAwareTypeRef] as a semantic type:
     * an `ANDtype` node holds types, so an applied operand is written as `APPLIEDtype`, not `APPLIEDtpt`.
     */
    private fun andTypePicked(
        refs: List<Scala3TypeRef>,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        val operands = refs.map { selfAwareTypeRef(it, owner, methodTypeParamLabels, semantic = true) }
        return operands.reduce { acc, operand ->
            lengthFramedPicked(TastyFormat.ANDtype(), concatPicked([acc, operand]))
        }
    }

    /**
     * `ORtype(left, right)` — [andTypePicked]'s union-type counterpart, used ONLY for a suspend-derived
     * DEFDEF's return type (`T | CoroutineSuspended`). Modeled 1:1 on [andTypePicked]: swap
     * `TastyFormat.ANDtype()` for `TastyFormat.ORtype()`, both operands through [selfAwareTypeRef] with
     * `semantic = true` (matching [upperBoundTree]'s own `semantic=true` convention for a semantic,
     * non-tree-position type). Exactly two operands, never a fold — a suspend return is always a binary
     * union, unlike [andTypePicked]'s multi-bound intersection.
     */
    private fun orTypePicked(
        left: Scala3TypeRef,
        right: Scala3TypeRef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked = lengthFramedPicked(
        TastyFormat.ORtype(),
        concatPicked(
            [
                selfAwareTypeRef(left, owner, methodTypeParamLabels, semantic = true),
                selfAwareTypeRef(right, owner, methodTypeParamLabels, semantic = true),
            ],
        ),
    )

    /**
     * `TYPEPARAM name TYPEBOUNDS(lo, hi) PRIVATE LOCAL [COVARIANT|CONTRAVARIANT]`.
     *
     * **Intern order matters here.** The name must be interned BEFORE the bounds — the golden name-table
     * indices intern the type parameter's own name first, then its lower
     * and upper bounds. Computing `bounds` as a `val` before the name buffer would intern the bounds
     * first and shift every later index; the name ref is captured into its own `val` up front so it is
     * guaranteed to intern first regardless of how the rest of this function is edited later.
     *
     * A self-referencing bound (`Sorter<T : Comparable<T>>`, `Builder<T : Builder<T>>`) routes through
     * [selfBoundType] instead of the plain [typeRef]/[upperBoundTree] chain: the by-name form needs this
     * class's own symbol fully resolved while still completing its own bound, which cycles real dotc's
     * unpickler (`E046`). [selfLabel] labels this node's own start so a sibling self-reference can address
     * it; [classLabel] is this class's own TYPEDEF label, already set by [pickleClass].
     */
    private fun classLevelTypeParam(
        param: Scala3TypeParam,
        owner: Scala3ClassDef,
        classLabel: String,
        selfLabel: String,
    ): Picked {
        val nameRef = names.utf8(param.name.toString())
        val node = if (!boundNeedsAddressReferences(param, owner)) {
            plain(
                lengthFramed(
                    TastyFormat.TYPEPARAM(),
                    buffer { writeNat(nameRef) } + lengthFramed(
                        TastyFormat.TYPEBOUNDS(),
                        typeRef(param.lowerBound, owner, semantic = true) + upperBoundTree(
                            param,
                            owner,
                            semantic = true,
                        ),
                    ) + classLevelTypeParamFlags(param),
                ),
            )
        } else {
            val typeParamLabels = owner.typeParams.associate { it.name to "$classLabel:${it.name}" }
            val bounds = lengthFramedPicked(
                TastyFormat.TYPEBOUNDS(),
                concatPicked(
                    [
                        plain(typeRef(param.lowerBound, owner, semantic = true)),
                        selfBoundIntersection(param, owner, classLabel, typeParamLabels),
                    ],
                ),
            )
            lengthFramedPicked(
                TastyFormat.TYPEPARAM(),
                concatPicked(
                    [plain(buffer { writeNat(nameRef) }), bounds, plain(classLevelTypeParamFlags(param))],
                ),
            )
        }
        return node.copy(labels = node.labels + (selfLabel to 0))
    }

    /** The `PRIVATE LOCAL [COVARIANT|CONTRAVARIANT]` flag set every class-level `TYPEPARAM` carries. */
    private fun classLevelTypeParamFlags(param: Scala3TypeParam): ByteArray = buffer {
        writeByte(TastyFormat.PRIVATE())
        writeByte(TastyFormat.LOCAL())
        when (param.variance) {
            Scala3Variance.COVARIANT -> writeByte(TastyFormat.COVARIANT())
            Scala3Variance.CONTRAVARIANT -> writeByte(TastyFormat.CONTRAVARIANT())
            Scala3Variance.INVARIANT -> Unit // invariance is the ABSENCE of a flag
        }
    }

    /**
     * True when [param]'s own bound (or an additional bound) self-references [param] itself, names
     * [owner] directly (the CRTP head-position shape, `Builder<T : Builder<T>>`), or applies a type to a
     * SIBLING class type parameter (`Paired<A, B : Comparable<A>>`) — the class-level shapes real dotc
     * requires an address-based `TYPEREFsymbol` for.
     */
    private fun boundNeedsAddressReferences(param: Scala3TypeParam, owner: Scala3ClassDef): Boolean =
        boundReferencesSelf(param, owner) || boundAppliesSiblingTypeParam(param, owner)

    private fun boundAppliesSiblingTypeParam(param: Scala3TypeParam, owner: Scala3ClassDef): Boolean {
        val siblings = owner.typeParams.mapTo(mutableSetOf()) { it.name }
        val refs = DeepRecursiveFunction<Scala3TypeRef, Boolean> { ref ->
            (ref.isTypeParamRef && ref.simpleName in siblings) || ref.typeArguments.any { callRecursive(it) }
        }
        return (listOf(param.upperBound) + param.additionalUpperBounds).any { it.isApplied && refs(it) }
    }

    private fun boundReferencesSelf(param: Scala3TypeParam, owner: Scala3ClassDef): Boolean {
        val refs = DeepRecursiveFunction<Scala3TypeRef, Boolean> { ref ->
            (ref.isTypeParamRef && ref.simpleName == param.name) || namesOwnerClass(
                ref,
                owner,
            ) || ref.typeArguments.any { callRecursive(it) }
        }
        return refs(param.upperBound) || param.additionalUpperBounds.any { refs(it) }
    }

    /** True when [ref] names [owner] itself — same package, simple name and owner qualifier. */
    private fun namesOwnerClass(ref: Scala3TypeRef, owner: Scala3ClassDef): Boolean =
        !ref.isTypeParamRef && ref.packageName == owner.packageName && ref.simpleName == owner.simpleName &&
            ref.owner == owner.owner

    /**
     * [typeRef]'s `Picked` twin for a self-referencing class-level bound: a plain reference stays by-name,
     * but a reference to [selfName] (the type parameter being defined) or to [owner] itself becomes an
     * address-based `TastyFormat.TYPEREFsymbol`. Recurses into an applied type's own head and arguments so
     * both `Comparable<T>` (argument self-reference) and `Builder<T>` (head self-reference) resolve.
     */
    private fun selfBoundType(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef,
        classLabel: String,
        typeParamLabels: Map<NonEmptyString, String>,
    ): Picked = selfBoundTypeFunction(ref, owner, SelfBoundLabels(classLabel, typeParamLabels))

    /** The class-level hi bound of [param]: one bound, or a left-nested `ANDtype` over each of them. */
    private fun selfBoundIntersection(
        param: Scala3TypeParam,
        owner: Scala3ClassDef,
        classLabel: String,
        typeParamLabels: Map<NonEmptyString, String>,
    ): Picked = (listOf(param.upperBound) + param.additionalUpperBounds)
        .map { selfBoundType(it, owner, classLabel, typeParamLabels) }
        .reduce { acc, operand ->
            lengthFramedPicked(TastyFormat.ANDtype(), concatPicked([acc, operand]))
        }

    private data class SelfBoundLabels(val classLabel: String, val typeParamLabels: Map<NonEmptyString, String>)

    private val selfBoundTypeFunction: DeepRecursiveFunction3<Scala3TypeRef, Scala3ClassDef, SelfBoundLabels, Picked> =
        DeepRecursiveFunction { (ref, owner, labels) ->
            val classLabel = labels.classLabel
            if (ref.isTypeParamRef) {
                labels.typeParamLabels[ref.simpleName]?.let { typeParamLabel ->
                    return@DeepRecursiveFunction classTypeParamSymbolRef(owner, classLabel, typeParamLabel)
                }
            }
            if (ref.isApplied) {
                requireSupportedReference(ref)
                val head = ref.withTypeArguments([])
                return@DeepRecursiveFunction lengthFramedPicked(
                    SEMANTIC_APPLIED_TYPE_TAG,
                    concatPicked(
                        listOf(
                            callRecursive(
                                head,
                                owner,
                                labels,
                            ),
                        ) + ref.typeArguments.map { callRecursive(it, owner, labels) },
                    ),
                )
            }
            if (namesOwnerClass(ref, owner)) {
                return@DeepRecursiveFunction classSymbolRef(owner, classLabel)
            }
            plain(typeRef(ref, owner, semantic = true))
        }

    /**
     * `TYPEPARAM name TYPEBOUNDStpt(lo, hi)` — no flags, no variance.
     *
     * Same intern-order requirement as [classLevelTypeParam]: name before bounds.
     *
     * [primaryConstructor] now calls [selfAwareConstructorLevelTypeParam] instead
     * of this plain, unaware writer (see [primaryConstructor]'s own KDoc), so this function has no
     * remaining call site — kept, `@Suppress`ed rather than deleted, so it stays reachable transitively
     * rather than being inlined or renamed. Its body is intentionally UNCHANGED.
     */
    @Suppress("unused")
    private fun constructorLevelTypeParam(param: Scala3TypeParam): ByteArray {
        val nameRef = names.utf8(param.name.toString())
        val bounds = lengthFramed(
            TastyFormat.TYPEBOUNDStpt(),
            typeRef(param.lowerBound, owner = null) + upperBoundTree(param, owner = null),
        )
        return lengthFramed(
            TastyFormat.TYPEPARAM(),
            buffer { writeNat(nameRef) } + bounds,
        )
    }

    /**
     * [constructorLevelTypeParam], but aware that [param]'s own bound may reference ANOTHER of the SAME
     * DEFDEF's type parameters — real Arrow source does exactly this (`arrow.atomic.Atomic.update`'s
     * `<V, U: V, R>`, found against the real vendored subset): `U`'s
     * upper bound is bare `V`, which needs the SAME [selfReference] address-patch machinery a receiver/
     * parameter/return-type self-reference already uses (`selfAwareTpt`/[defDef]'s own KDoc) — a class
     * type parameter's bound has a nameable owner-qualified path ([typeRef]'s existing `owner` chain), but
     * a METHOD type parameter's bound, like a method type parameter's own USE, has none. Used by both
     * [defDef] and [primaryConstructor].
     *
     * [owner] threads the REAL enclosing [Scala3ClassDef] so a bound naming an
     * ENCLOSING class's own type parameter (http4k's `class LensInjector<IN, OUT> { fun <R : OUT>
     * invoke(...) }`) resolves through [typeRef]'s `TYPEREF -> THIS -> TYPEREF <owner>` writer instead of
     * throwing.
     * [defDef] passes its own real `owner`; [primaryConstructor] DELIBERATELY passes `owner = null` — see
     * [primaryConstructor]'s own call site for the rationale.
     * Bounds are written UNWRAPPED (no [identTpt] sugar), matching [constructorLevelTypeParam]'s own
     * established simplification for every other bound.
     */
    private fun selfAwareConstructorLevelTypeParam(
        param: Scala3TypeParam,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        val bounds = lengthFramedPicked(
            TastyFormat.TYPEBOUNDStpt(),
            concatPicked(
                [
                    selfAwareTypeRef(param.lowerBound, owner, methodTypeParamLabels),
                    upperBoundTreePicked(param, owner, methodTypeParamLabels),
                ],
            ),
        )
        return lengthFramedPicked(
            TastyFormat.TYPEPARAM(),
            concatPicked([plain(buffer { writeNat(names.utf8(param.name.toString())) }), bounds]),
        )
    }

    // ---- types --------------------------------------------------------------------------------

    /**
     * A declared type in tree position.
     *
     * A reference to an enclosing class's type parameter is written as `IDENTtpt` over a by-name
     * `TYPEREF <param> -> THIS -> TYPEREF <owner> -> TERMREFpkg <ownerPkg>` chain. dotc writes
     * `TYPEREFdirect` with a byte address here; the by-name form was measured accepted by scalac 3.3.8
     * and 3.8.4 and by tasty-query, with covariance still enforced at the consumer's typecheck.
     */
    private fun tpt(ref: Scala3TypeRef, owner: Scala3ClassDef?): ByteArray =
        if (ref.isTypeParamRef) identTpt(ref, owner) else typeRef(ref, owner)

    private fun identTpt(ref: Scala3TypeRef, owner: Scala3ClassDef?): ByteArray = buffer {
        writeByte(TastyFormat.IDENTtpt())
        writeNat(names.utf8(ref.simpleName.toString()))
    } + typeRef(ref, owner, semantic = true)

    private fun typeRef(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        semantic: Boolean = false,
    ): ByteArray = typeRefFunction(ref, owner, semantic)

    private val typeRefFunction: DeepRecursiveFunction3<Scala3TypeRef, Scala3ClassDef?, Boolean, ByteArray> =
        DeepRecursiveFunction { (ref, owner, semantic) ->
            requireSupportedReference(ref)
            if (ref.isApplied) return@DeepRecursiveFunction callRecursive(appliedTypeFunction, ref, owner, semantic)
            return@DeepRecursiveFunction when (ref) {
                is Scala3TypeRef.Nested -> {
                    buffer {
                        writeByte(TastyFormat.TYPEREF())
                        writeNat(names.utf8(ref.simpleName.toString()))
                    } + ownerReferenceFunction.callRecursive(ref.owner)
                }

                // A use-site reference to a top-level alias: TYPEREF <alias name>, qualified EITHER by a
                // TERMREF to its own declaring <Base>$package module value (same-package —
                // GT-ALIAS-REF-PREFIX: package-module) or, when aliasModule is absent, by a bare TERMREFpkg
                // (cross-package — GT-ALIAS-REF-PREFIX-CROSS-PACKAGE: package). Never the expansion's own name.
                is Scala3TypeRef.Alias, is Scala3TypeRef.EmptyPackageAlias -> {
                    val aliasModule = ref.aliasModule
                    buffer {
                        writeByte(TastyFormat.TYPEREF())
                        writeNat(names.utf8(ref.simpleName.toString()))
                    } + if (aliasModule != null) {
                        buffer {
                            writeByte(TastyFormat.TERMREF())
                            writeNat(names.utf8(aliasModule))
                            writeByte(TastyFormat.TERMREFpkg())
                            writeNat(names.qualified(ref.packageName))
                        }
                    } else {
                        buffer {
                            writeByte(TastyFormat.TERMREFpkg())
                            writeNat(names.qualified(ref.packageName))
                        }
                    }
                }

                is Scala3TypeRef.EmptyPackageTopLevel -> {
                    buffer {
                        writeByte(TastyFormat.TYPEREF())
                        writeNat(names.utf8(ref.simpleName.toString()))
                        writeByte(TastyFormat.TERMREFpkg())
                        writeNat(names.qualified(ref.packageName))
                    }
                }

                // A wildcard type argument is a bounds node in place of a type: `TYPEBOUNDStpt(Nothing, <upper>)` in
                // tree position and `TYPEBOUNDS` where the semantic reader resolves the argument.
                is Scala3TypeRef.UpperBoundedWildcard -> {
                    lengthFramed(
                        if (semantic) TastyFormat.TYPEBOUNDS() else TastyFormat.TYPEBOUNDStpt(),
                        callRecursive(Scala3TypeRef.NOTHING, owner, semantic) +
                            callRecursive(ref.upperBound, owner, semantic),
                    )
                }

                is Scala3TypeRef.TypeParam -> {
                    val enclosing = requireNotNull(owner) {
                        "type-parameter reference '${ref.simpleName}' has no enclosing class to qualify it"
                    }
                    // The enclosing qualifier routes through the EXISTING typeRef()/ownerReference() writers
                    // rather than a hardcoded package-rooted pair, so a NESTED enclosing class (Either.Left)
                    // resolves too: `TYPEREF A -> THIS -> TYPEREF Left -> THIS -> TYPEREF Either$ -> TERMREFpkg
                    // arrow.core`.
                    val enclosingRef = enclosing.selfRef()
                    buffer {
                        writeByte(TastyFormat.TYPEREF())
                        writeNat(names.utf8(ref.simpleName.toString()))
                    } + buffer { writeByte(TastyFormat.THIS()) } + callRecursive(enclosingRef, null, false)
                }
            }
        }

    /** [owner]'s own [Scala3TypeRef] self reference — [Scala3TypeRef.Nested] under [Scala3ClassDef.owner]
     *  when nested, otherwise the flat top-level factory (which [Scala3ClassDef.packageName] being
     *  nullable here still needs, unlike [Scala3TypeRef.TopLevel]'s own non-null field). */
    private fun Scala3ClassDef.selfRef(): Scala3TypeRef =
        owner?.let { Scala3TypeRef.Nested(it, simpleName) } ?: Scala3TypeRef.inPackage(packageName, simpleName)

    /**
     * `APPLIEDtpt(tycon, arg*)` / `APPLIEDtype(tycon, arg*)` — an applied generic type such as
     * `scala.Array[Color]`. `APPLIEDtpt` is the tag a *declared* result type uses
     * (proof: `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`).
     *
     * This distinction IS one this pickler's writer needs to make. Real dotc reads a type child through
     * one of TWO readers depending on the surrounding TASTY grammar production, never based on whether
     * the reference happens to be
     * applied: `readTpt()`/`readTree()` (the tree reader) has an explicit `case APPLIEDtpt` (162) and is
     * used for genuine tree positions; `readType()` (the semantic reader) has a case for `APPLIEDtype`
     * (161) and NO case for 162 at all, and is used for a handful of positions always resolved as a
     * computed Type — an `IDENTtpt` node's own trailing type, a class-level (non-`tpt`) `TYPEBOUNDS`'s
     * lo/hi, and (transitively, through [selfAwareApplied]) a primary-constructor value parameter's
     * applied type. [semantic] threads the caller's own knowledge of which reader position it is writing
     * into all the way down to this tag selection, and recurses into the type constructor AND every type
     * argument so a nested applied argument (`Map<String, List<Int>>`) gets the correct tag at every level.
     */
    private val appliedTypeFunction: DeepRecursiveFunction3<Scala3TypeRef, Scala3ClassDef?, Boolean, ByteArray> =
        DeepRecursiveFunction { (ref, owner, semantic) ->
            val head = ref.withTypeArguments([])
            val tag = if (semantic) SEMANTIC_APPLIED_TYPE_TAG else APPLIED_TYPE_TAG
            lengthFramed(
                tag,
                callRecursive(typeRefFunction, head, owner, semantic) +
                    concat(ref.typeArguments.map { callRecursive(typeRefFunction, it, owner, semantic) }),
            )
        }

    /**
     * The `THIS(TYPEREF <owner>$ -> <owner's own qualifier>)` prefix for an owner-qualified reference such
     * as `scala.deriving.Mirror.Product`, e.g. `TYPEREF Sum -> THIS -> TYPEREF Mirror$ -> TERMREFpkg
     * scala.deriving` (proof: `EnumGroundTruthTest`'s `Mirror.Sum` KDoc). Recurses through
     * [ownerModuleTypeRef] so an arbitrarily deep owner chain works, not just depth 1.
     */
    private fun ownerReference(owner: Scala3TypeRef): ByteArray = ownerReferenceFunction(owner)

    private val ownerReferenceFunction: DeepRecursiveFunction<Scala3TypeRef, ByteArray> =
        DeepRecursiveFunction { owner ->
            buffer { writeByte(TastyFormat.THIS()) } + ownerModuleTypeRefFunction.callRecursive(owner)
        }

    /**
     * `TYPEREF <owner>$ -> (TERMREFpkg <pkg> | THIS(...))` — the owner's own module-class reference,
     * package-qualified if it is itself top-level, or recursively owner-qualified if it is nested.
     *
     * Every [Scala3TypeRef.owner] this pickler ever sees denotes an OBJECT (a Kotlin nested class is
     * modelled as a companion-object member — see `Scala3Tree.kt`'s own KDoc paragraph and
     * `Scala3ObjectDef.nestedClasses`), so this function's OBJECTCLASS `<name>$` name-table form is the
     * only shape ever needed here, with no "owner is an object" discriminator flag. A CLASS owner does NOT
     * reuse this shape, so it never routes through here
     * (proof: `ArrowShapeGroundTruthTest.NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME = false`).
     */
    private val ownerModuleTypeRefFunction: DeepRecursiveFunction<Scala3TypeRef, ByteArray> =
        DeepRecursiveFunction { owner ->
            val moduleNameRef = names.objectClass(names.utf8(owner.simpleName.toString()))
            val qualifier = qualifierFunction.callRecursive(owner)
            buffer {
                writeByte(TastyFormat.TYPEREF())
                writeNat(moduleNameRef)
            } + qualifier
        }

    /**
     * The package-or-owner qualifier that follows a bare `TYPEREF <name>`: [ownerReference] (`THIS ->
     * ...`) for a [Scala3TypeRef.Nested] ref, otherwise a `TERMREFpkg` over its own package. Shared by
     * [ownerModuleTypeRef] and [classSymbolRef] (through [Scala3ClassDef.selfRef]) so both write the same
     * qualifier shape for the same logical owner.
     */
    private fun qualifier(ref: Scala3TypeRef): ByteArray = qualifierFunction(ref)

    private val qualifierFunction: DeepRecursiveFunction<Scala3TypeRef, ByteArray> =
        DeepRecursiveFunction { ref ->
            when (ref) {
                is Scala3TypeRef.Nested -> {
                    ownerReferenceFunction.callRecursive(ref.owner)
                }

                is Scala3TypeRef.PackageRooted -> {
                    buffer {
                        writeByte(TastyFormat.TERMREFpkg())
                        writeNat(names.qualified(ref.packageName))
                    }
                }

                is Scala3TypeRef.EmptyPackageAlias -> {
                    buffer {
                        writeByte(TastyFormat.TERMREFpkg())
                        writeNat(names.qualified(null))
                    }
                }

                is Scala3TypeRef.TypeParam ->
                    error("a type-parameter ref '${ref.simpleName}' has no package or owner qualifier")

                is Scala3TypeRef.UpperBoundedWildcard -> error(
                    "a wildcard type argument has no package or owner qualifier",
                )
            }
        }

    /**
     * Applied types are legal (see [appliedType]); only an applied *type-parameter* reference has no
     * measured TASTY form and stays unsupported (higher-kinded types are not supported).
     */
    private fun requireSupportedReference(ref: Scala3TypeRef) {
        require(!(ref.isTypeParamRef && ref.typeArguments.isNotEmpty())) {
            "applied type-parameter reference '$ref' has no measured TASTY form; higher-kinded types are out " +
                "of scope for v1"
        }
    }

    // ---- address-based self-references ----

    /**
     * A pending address write: at [placeholderOffset] (relative to whatever [Picked] this patch is
     * currently travelling with), write the absolute address recorded under [targetLabel] once the WHOLE
     * DEFDEF's content is assembled and every label has reached its final offset.
     */
    private data class Patch(val placeholderOffset: Int, val targetLabel: String)

    /**
     * A byte sequence plus any [patches] still pending resolution and any [labels] a patch elsewhere may
     * target — both expressed as offsets LOCAL to [bytes]' own start, shifted automatically as pieces are
     * combined ([concatPicked]) or wrapped ([lengthFramedPicked]).
     */
    private data class Picked(
        val bytes: ByteArray,
        val patches: List<Patch> = [],
        val labels: Map<String, Int> = emptyMap(),
    )

    /** An ordinary byte sequence with no pending patches or labels — the common case. */
    private fun plain(bytes: ByteArray): Picked = Picked(bytes)

    /** Concatenates [parts] in order, shifting every patch placeholder and every label by its own piece's start offset. */
    private fun concatPicked(parts: List<Picked>): Picked {
        var offset = 0
        val patches = mutableListOf<Patch>()
        val labels = mutableMapOf<String, Int>()
        val byteParts = mutableListOf<ByteArray>()
        for ((bytes, patches1, labels1) in parts) {
            byteParts += bytes
            for ((placeholderOffset, targetLabel) in patches1) {
                patches += Patch(placeholderOffset + offset, targetLabel)
            }
            for ((label, at) in labels1) {
                labels[label] = at + offset
            }
            offset += bytes.size
        }
        return Picked(concat(byteParts), patches, labels)
    }

    /** [lengthFramed], but shifting [content]'s patches/labels by the prepended tag+length prefix width. */
    private fun lengthFramedPicked(tag: Int, content: Picked): Picked {
        val prefix = buffer {
            writeByte(tag)
            writeNat(content.bytes.size)
        }
        return concatPicked([plain(prefix), content])
    }

    /** `TastyBuffer.AddrWidth`-sized zero placeholder — the space [resolvePatches] later fills in. */
    private fun addrPlaceholder(): ByteArray = ByteArray(TastyBuffer.AddrWidth())

    /**
     * Physically writes every patch's target address into [picked]'s own bytes, using `TastyBuffer.putNat`
     * — real dotc's OWN fixed-width address-patching primitive (the same one `TastyBuffer.fillAddr` calls),
     * guaranteeing a byte-identical address encoding to what a real Scala 3 compiler itself would write.
     * A [Picked] with no patches (the overwhelmingly common case — no method declares its own type
     * parameters) returns [Picked.bytes] untouched, with no `TastyBuffer` allocation at all.
     */
    private fun resolvePatches(picked: Picked): ByteArray {
        if (picked.patches.isEmpty()) return picked.bytes
        val buf = TastyBuffer(picked.bytes.size)
        buf.writeBytes(picked.bytes, picked.bytes.size)
        for ((placeholderOffset, targetLabel) in picked.patches) {
            val target = requireNotNull(picked.labels[targetLabel]) {
                "no label '$targetLabel' for a method-type-parameter self-reference patch"
            }
            buf.putNat(placeholderOffset, target, TastyBuffer.AddrWidth())
        }
        return buf.bytes().copyOf(picked.bytes.size)
    }

    /**
     * Like [tpt], but aware that [ref] may reference one of [methodTypeParamLabels]' keys — [defDef]'s OWN
     * type parameter(s) (e.g. the `A` in `fun <A> identity(a: A): A`, or Arrow's own `fun <A> A.left():
     * Either<A, Nothing>`), a shape [tpt] cannot handle: it has no enclosing [Scala3ClassDef] to qualify
     * such a reference by name, because a method type parameter is not a class member. [methodTypeParamLabels]
     * maps each such parameter's bare name to a label UNIQUE to the current [defDef] call (never just the
     * bare name — see [defDef]'s own KDoc for why two sibling generic methods sharing a parameter name
     * would otherwise collide). Used ONLY for a DEFDEF's own receiver/parameter/return types; every other
     * call site keeps calling [tpt] directly.
     */
    private fun selfAwareTpt(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        if (ref.isTypeParamRef) {
            methodTypeParamLabels[ref.simpleName]?.let { label ->
                return selfReference(ref, label, wrapInIdentTpt = true)
            }
        }
        if (ref.isApplied) return selfAwareApplied(ref, owner, methodTypeParamLabels)
        return plain(tpt(ref, owner))
    }

    /**
     * [selfAwareTpt]'s primary-constructor-only counterpart. [primaryConstructor]'s own value-parameter
     * PARAM type always uses [identTpt] UNCONDITIONALLY, even for a plain `Int` — real scalac's own
     * primary-constructor idiosyncrasy (proof: tastyDumpFixtures/scala-case-class-constructor-params) —
     * unlike [selfAwareTpt]
     * (used by [defDef]'s ordinary method params), which only wraps [identTpt] when [ref] is itself a
     * type-param reference — [tpt]'s own conditional rule. Reusing [selfAwareTpt] verbatim for
     * [primaryConstructor] would silently DROP that unconditional wrap for every NON-type-param-typed
     * constructor value parameter (`class Circle(val radius: Double)`, `class Plain(val n: Int)`) — a real
     * byte-shape regression, caught by re-deriving `GOLDEN_GENERIC_CTOR_ASTS`'s own
     * non-generic control. This function restores the always-wrap invariant for the non-self-referencing,
     * non-applied case while keeping [selfAwareTpt]'s new capability (a fresh ctor `TYPEPARAM` self-reference
     * resolves via [selfReference], and an applied ctor-param type's own type ARGUMENTS route through
     * [selfAwareApplied] so a `Box[T]`-typed constructor parameter's `T` would resolve too, if ever exercised
     * — not measured, not currently exercised by any test, added only for internal consistency with
     * [selfAwareTpt]'s own applied-type branch).
     */
    private fun selfAwareCtorParamTpt(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        ctorTypeParamLabels: Map<NonEmptyString, String>,
    ): Picked {
        if (ref.isTypeParamRef) {
            ctorTypeParamLabels[ref.simpleName]?.let { label ->
                return selfReference(ref, label, wrapInIdentTpt = true)
            }
        }
        if (ref.isApplied) {
            val identPrefix = plain(
                buffer {
                    writeByte(TastyFormat.IDENTtpt())
                    writeNat(names.utf8(ref.simpleName.toString()))
                },
            )
            return concatPicked([identPrefix, selfAwareApplied(ref, owner, ctorTypeParamLabels, semantic = true)])
        }
        return plain(identTpt(ref, owner))
    }

    /**
     * [selfAwareTpt]'s nested-argument-position counterpart, mirroring [typeRef] vs [tpt]'s own split: a
     * nested applied-type argument never gets the [identTpt] sugar wrapper (the established
     * simplification — "constructor parameter types stay TYPEREF, not IDENTtpt" — extended here to any
     * nested argument position), self-referencing or not.
     */
    private fun selfAwareTypeRef(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
        semantic: Boolean = false,
    ): Picked = selfAwareTypeRefFunction(ref, owner, SelfAwareMode(methodTypeParamLabels, semantic))

    private data class SelfAwareMode(val methodTypeParamLabels: Map<NonEmptyString, String>, val semantic: Boolean)

    private val selfAwareTypeRefFunction: DeepRecursiveFunction3<Scala3TypeRef, Scala3ClassDef?, SelfAwareMode, Picked> =
        DeepRecursiveFunction { (ref, owner, mode) ->
            if (ref.isTypeParamRef) {
                mode.methodTypeParamLabels[ref.simpleName]?.let { label ->
                    return@DeepRecursiveFunction selfReference(ref, label, wrapInIdentTpt = false)
                }
            }
            if (ref.isApplied) {
                return@DeepRecursiveFunction callRecursive(selfAwareAppliedFunction, ref, owner, mode)
            }
            plain(typeRef(ref, owner, mode.semantic))
        }

    /** [appliedType], but recursing through [selfAwareTypeRef] so a self-referencing argument (`Box[A]`) resolves too. */
    private fun selfAwareApplied(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<NonEmptyString, String>,
        semantic: Boolean = false,
    ): Picked = selfAwareAppliedFunction(ref, owner, SelfAwareMode(methodTypeParamLabels, semantic))

    private val selfAwareAppliedFunction: DeepRecursiveFunction3<Scala3TypeRef, Scala3ClassDef?, SelfAwareMode, Picked> =
        DeepRecursiveFunction { (ref, owner, mode) ->
            requireSupportedReference(ref)
            val head = ref.withTypeArguments([])
            val inner = concatPicked(
                listOf(
                    callRecursive(
                        selfAwareTypeRefFunction,
                        head,
                        owner,
                        mode,
                    ),
                ) + ref.typeArguments.map { callRecursive(selfAwareTypeRefFunction, it, owner, mode) },
            )
            val tag = if (mode.semantic) SEMANTIC_APPLIED_TYPE_TAG else APPLIED_TYPE_TAG
            lengthFramedPicked(tag, inner)
        }

    /**
     * The measured shape (a real-scalac 3.3.8 ground-truth spike over `identity[A](a: A): A` — see
     * `defDef()`'s own KDoc) for a reference to a method's own type parameter: `IDENTtpt(name) ->
     * TYPEREFdirect(<address of the TYPEPARAM's own tag byte>)`. Kettle always writes a FRESH
     * `TYPEREFdirect` for every occurrence — never dotc's own `SHAREDtype` de-duplication for a second
     * reference to the same parameter — the same "write it again" idiom this pickler uses everywhere else
     * instead of reusing an address back-reference, applied here to the one part that genuinely has no
     * by-name alternative (the address itself; `TastyFormat.scala`'s own grammar comment: "A reference to
     * a local symbol (without a prefix). Reference is to definition node of symbol."). [label] is the
     * SCOPED label (see [defDef]'s own KDoc) this reference's patch targets, never the bare parameter name.
     */
    private fun selfReference(
        ref: Scala3TypeRef,
        label: String,
        wrapInIdentTpt: Boolean,
    ): Picked {
        val identPrefix = if (wrapInIdentTpt) {
            buffer {
                writeByte(TastyFormat.IDENTtpt())
                writeNat(names.utf8(ref.simpleName.toString()))
            }
        } else {
            ByteArray(0)
        }
        val refTag = buffer { writeByte(TastyFormat.TYPEREFdirect()) }
        val placeholderOffset = identPrefix.size + refTag.size
        val bytes = identPrefix + refTag + addrPlaceholder()
        return Picked(bytes, patches = [Patch(placeholderOffset, label)])
    }

    /**
     * `TYPEREFsymbol(<address of [owner]'s own TYPEDEF>) -> qual_Type` — an address-based reference to a
     * class's own not-yet-complete symbol, qualified by nothing but its enclosing package or module. This
     * is the CRTP bound-HEAD shape (`Builder<T : Builder<T>>`'s own `Builder`): real dotc needs no `THIS`
     * indirection here, unlike [classTypeParamSymbolRef]'s own argument-position prefix.
     */
    private fun classSymbolRef(owner: Scala3ClassDef, classLabel: String): Picked {
        val refTag = buffer { writeByte(TastyFormat.TYPEREFsymbol()) }
        val placeholderOffset = refTag.size
        val qual = qualifier(owner.selfRef())
        return Picked(refTag + addrPlaceholder() + qual, patches = [Patch(placeholderOffset, classLabel)])
    }

    /**
     * `TYPEREFsymbol(<address of the TYPEPARAM labelled [selfLabel]>) -> THIS -> classSymbolRef` — the
     * argument-position self-reference shape (`Comparable<T>`'s inner `T`, or `Builder<T>`'s own `T`): an
     * address to the type parameter's own symbol, prefixed by the enclosing class reached through [owner]'s
     * own not-yet-complete symbol. Matches real dotc's measured `TYPEREFsymbol -> THIS -> TYPEREFsymbol ->
     * TERMREFpkg` shape.
     */
    private fun classTypeParamSymbolRef(
        owner: Scala3ClassDef,
        classLabel: String,
        selfLabel: String,
    ): Picked {
        val refTag = buffer { writeByte(TastyFormat.TYPEREFsymbol()) }
        val selfRef = Picked(refTag + addrPlaceholder(), patches = [Patch(refTag.size, selfLabel)])
        val thisTag = plain(buffer { writeByte(TastyFormat.THIS()) })
        return concatPicked([selfRef, thisTag, classSymbolRef(owner, classLabel)])
    }

    companion {
        const val CONSTRUCTOR_NAME = "<init>"
        const val SELF_NAME = "_"

        /**
         * TASTY `APPLIEDtpt` — the tag a *declared* applied-generic type uses (`scala.Array[Color]`'s own
         * result-type annotation) (proof: `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`).
         * `TastyFormat` has no accessor usable from a `const val` (it is a Scala method, not a Java static
         * final field), so the literal is hardcoded here exactly as `ENUM_VALUES_APPLIED_TAG` is.
         */
        const val APPLIED_TYPE_TAG: Int = 162 // TastyFormat.APPLIEDtpt()

        /**
         * TASTY `APPLIEDtype` — the SEMANTIC-reader tag for an applied generic type, used at exactly the
         * three positions real dotc reads through `readType()` rather than `readTpt()`/`readTree()` (see
         * this class's own KDoc on tag 161 vs. 162, and [appliedType]'s own KDoc). `readType()` has a case for
         * this tag and NO case for [APPLIED_TYPE_TAG] at all — writing 162 at one of these three positions
         * crashes real scalac with `scala.MatchError: 162 (of class java.lang.Integer)` while unpickling.
         */
        const val SEMANTIC_APPLIED_TYPE_TAG: Int = 161 // TastyFormat.APPLIEDtype()
    }
}
