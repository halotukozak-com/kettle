@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.pickle

import dotty.tools.tasty.TastyBuffer
import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.emitter.VarargOverloadDisambiguation
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.Scala3Annotation
import halotukozak.kettle.model.scala3.Scala3AnyValClass
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3CurriedInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3EnumCase
import halotukozak.kettle.model.scala3.Scala3KTypeInline
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.TermOwnerArg
import halotukozak.kettle.model.scala3.TermPackageArg
import halotukozak.kettle.model.scala3.TypeArg
import halotukozak.kettle.util.DeepRecursiveFunction2
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.invoke

/**
 * Pickles a [Scala3SourceUnit] into the bytes of a TASTY `ASTs` section, matching real scalac 3.3.8/3.8.4
 * output. Supersedes [ClassPickler], which is frozen (hard-rejects multiple/trait/generic parents, no
 * type-parameter or member support).
 *
 * Where dotc uses an address back-reference (`SHAREDtype`, `SHAREDterm`, `TYPEREFdirect`, `TYPEREFsymbol`),
 * this pickler writes the referenced node out again by name instead -- accepted by both compilers and by
 * tasty-query, keeping the pickler free of address bookkeeping (**invariant 1**). Two narrow exceptions: a
 * METHOD type parameter ([Scala3MemberPickler.defDef]/[primaryConstructor], each with its own `patchScopeCounter` scope) has
 * no nameable owner-qualified path, so only a `TYPEREFdirect` byte address works, patched by [pickle] via
 * `dotty.tools.tasty.TastyBuffer.putNat`; and [Scala3TypePickler.classLevelTypeParam] writes a class-level self-referencing
 * bound as a `TYPEREFsymbol` address, because the by-name form cycles dotc's unpickler mid-completion.
 *
 * Real dotc's `TreeUnpickler` reads a type child through ONE of two readers depending on TASTY grammar
 * position, never on whether the reference is applied: genuine source-level type-tree positions accept
 * tag 162 (`APPLIEDtpt`); computed-Type positions (an `IDENTtpt`'s trailing type, a `TYPEBOUNDS` lo/hi)
 * accept tag 161 (`APPLIEDtype`) and have **no case for 162** -- writing 162 there crashes scalac with
 * `MatchError: 162`. A `semantic` flag threaded through [Scala3TypePickler.typeRef]/[appliedType] selects 161 at those sites.
 *
 * A `(proof: X)` note in a comment below names the test that pins the shape its sentence describes. X is a
 * `tastyDumpFixtures/<name>` folder under kettle-tasty-emitter's `src/test/resources` (real scalac compiles the
 * folder's Scala source and `TastyDumpFixtureFactoryTest` diffs the AST dump against its `expected.check`), a
 * `*GroundTruthTest` class or one of its constants holding a measured value, or a `*AcceptanceTest` that
 * compiles Scala code against this pickler's own output with real scalac.
 *
 * [Scala3DefDef]'s fields split into a TASTY-shape group read by [Scala3MemberPickler.defDef] and a runtime-backing group this
 * pickler never reads; that class's KDoc lists both.
 */
internal class Scala3TreePickler(private val names: NameTableWriter) {
    /** See [Scala3MemberPickler.defDef]'s own KDoc: a fresh scope per DEFDEF, so two sibling generic methods sharing a
     *  type-parameter name (e.g. two methods each declaring their own "A") never collide. */
    private val patchScopes = PatchScopes()
    private val types = Scala3TypePickler(names)
    private val memberPickler = Scala3MemberPickler(names, types, patchScopes)

    /**
     * Pickles [unit] into a complete `PACKAGE` node.
     *
     * Child order (`class Pair; object Pair`): the package ref, then the class `TYPEDEF` if there is
     * one, then the object's `VALDEF` + module-class `TYPEDEF` pair. A class and its companion share
     * ONE `.tasty` and carry no explicit link node — companionship in TASTY is same-package +
     * same-base-name + same-file.
     */
    internal fun pickle(unit: Scala3SourceUnit): ByteArray {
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
        val scopeId = patchScopes.next()
        val classLabel = "class$scopeId"
        // Evaluated top to bottom on purpose, matching real scalac's TEMPLATE child order: case-accessor
        // PARAMs precede the parents, which precede the primary constructor DEFDEF, which precedes the
        // remaining members.
        val typeParams = cls.typeParams.map { types.classLevelTypeParam(it, cls, classLabel, "$classLabel:${it.name}") }
        val caseAccessors = cls.caseAccessors.map { caseAccessor(it, cls) } + anyValParamAccessors(cls)
        val parents = pickleParents(cls)
        val constructor = primaryConstructor(cls)
        val members = cls.typeAliases.map { typeAlias(it) } + pickleClassMembers(cls)

        val template = lengthFramedPicked(
            TastyFormat.TEMPLATE(),
            concatPicked(
                listOf(concatPicked(typeParams), plain(concat(caseAccessors)), plain(parents), constructor) + members,
            ),
        )
        val flags = classFlags(cls)
        val annotations = concat(cls.annotations.map { annotation(it, cls) })
        val typedef = lengthFramedPicked(
            TastyFormat.TYPEDEF(),
            concatPicked([plain(buffer { writeNat(nameRef) }), template, plain(flags), plain(annotations)]),
        )
        // Labelled at its own tag byte so a self-referencing class-level bound's TYPEREFsymbol prefix
        // (classSymbolRef) can address this class's own not-yet-complete TYPEDEF.
        return typedef.copy(labels = typedef.labels + (classLabel to 0))
    }

    /** The class's methods, then each value (with its setter right after a mutable one), in `TEMPLATE` order. */
    private fun pickleClassMembers(cls: Scala3ClassDef): List<Picked> {
        // A Kotlin object's methods get the forwarders of a module class, which rename colliding vararg overloads.
        val varargTargetNames =
            if (cls.isKotlinObject) VarargOverloadDisambiguation.targetNames(cls.methods) else emptyMap()
        // A curried inline overload calls the flat method on `this`, whose type this pickler does not spell for a
        // generic class, so such a class gets no curried overloads; the typeOf twin names the class by its raw type.
        val overloads = cls.methods + cls.repeatedOverloads
        val leadingTypeClauseNames = namesWithLeadingTypeClause(overloads)
        val methods = overloads
            .filterNot { it.isInlineTwin && it.synthesis !is Scala3KTypeInline && cls.typeParams.isNotEmpty() }
            .map {
                memberPickler.defDef(
                    it,
                    cls,
                    it.targetName?.toString() ?: varargTargetNames[VarargOverloadDisambiguation.keyOf(it)],
                    enclosingThisType = types.thisType(cls).takeIf { _ -> it.isInlineTwin },
                    typeClauseFollowsReceiver = it.name !in leadingTypeClauseNames,
                )
            }
        return methods + cls.values.flatMap { value ->
            // A MUTABLE value gets its own setter DEFDEF as an immediately-following sibling.
            listOfNotNull(
                plain(memberPickler.valDef(value, cls)),
                ifOrNull(value.isMutable) { plain(memberPickler.mutableSetterDefDef(value, cls)) },
            )
        }
    }

    private fun classFlags(cls: Scala3ClassDef): ByteArray = buffer {
        // One order satisfies every combination real scalac emits:
        //   case class      -> CASE
        //   enum root       -> ENUM, SEALED, ABSTRACT
        //   sealed trait    -> SEALED, TRAIT
        //   sealed abstract -> SEALED, ABSTRACT
        //   plain trait     -> TRAIT
        //   private member  -> PRIVATE, LOCAL after any of the above
        // TRAIT after SEALED is safe because no shape combines TRAIT with any other flag.
        if (cls.isAnyValClass) writeByte(TastyFormat.FINAL())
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
     * an address form, here written by name per invariant 1).
     */
    private fun annotation(ann: Scala3Annotation, owner: Scala3ClassDef?): ByteArray {
        val typeTree = types.typeRef(ann.type, owner)
        val body = if (ann.argument == null) {
            ByteArray(0)
        } else {
            val ctorRef = names.signedRef(names.utf8(CONSTRUCTOR_NAME.toString()), names.qualified(ann.type.dottedName))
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
     * The `@Child` argument, in TYPEAPPLY type-argument position. Three shapes, one per
     * [Scala3Annotation] argument kind:
     *  - a TYPE child (a case class or plain class, the common sealed-hierarchy case): the ordinary
     *    `TYPEREF <simple> -> TERMREFpkg <package>` pair [Scala3TypePickler.typeRef] already produces
     *  - a TOP-LEVEL term child (a Kotlin `object` subtype): `TERMREF <name> -> TERMREFpkg <package>`
     *  - a member term child (an enum case `val` in a companion): `TERMREF <name> -> THIS -> TYPEREF
     *    <owner>$ ...`
     */
    private fun childArgument(ann: Scala3Annotation, owner: Scala3ClassDef?): ByteArray {
        val argument =
            // the value is set by the preceding pass; a missing one is a bug that must fail loudly
            @Suppress("ForbiddenMethodCall")
            requireNotNull(ann.argument) { "annotation ${ann.type.dottedName} has no argument" }
        return when (argument) {
            is TypeArg -> types.typeRef(argument.type, owner)

            is TermOwnerArg -> {
                buffer {
                    writeByte(TastyFormat.TERMREF())
                    writeNat(names.utf8(argument.name.toString()))
                } + types.ownerReference(argument.owner)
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
        concat(cls.traitParents.map { types.typeRef(it, cls) })
    } else {
        val classParent =
            // the value is set by the preceding pass; a missing one is a bug that must fail loudly
            @Suppress("ForbiddenMethodCall")
            requireNotNull(cls.classParent) { "${cls.fullName} is a class with no class parent" }
        classParentApply(classParent, cls) + concat(cls.traitParents.map { types.identTpt(it, cls) })
    }

    /**
     * `APPLY(SELECTin(nat(ctorRef), NEW, <type>, <type>))` — a parent constructor call.
     *
     * The owner type is written a SECOND time in place of dotc's `SHAREDtype` address back-reference,
     * accepted by scalac and tasty-query. It must be the class reference itself ([ownerTree]), never an applied
     * type: tasty-query reads it as a plain `TypeRef`, and dotc writes the unapplied class there.
     *
     * [ctorRef] MUST already be interned by the caller before [typeTree] is built: the parent's SIGNED
     * `<init>` name (and, inside it, the parent's dotted parts) must intern ahead of the bare
     * `TYPEREF`/`TERMREFpkg` pair. Reordering silently shifts every later name-table index with no
     * compile-time signal.
     */
    private fun constructorApply(
        ctorRef: Int,
        typeTree: ByteArray,
        ownerTree: ByteArray = typeTree,
    ): ByteArray {
        val selectIn = buffer {
            writeNat(ctorRef)
            writeByte(TastyFormat.NEW())
        } + typeTree + ownerTree
        return lengthFramed(TastyFormat.APPLY(), lengthFramed(TastyFormat.SELECTin(), selectIn))
    }

    /**
     * The class-half parent constructor call. Intern order: ctor name first, then the type.
     *
     * [owner] lets an APPLIED class parent whose type ARGUMENT is one of [owner]'s own class-level type
     * parameters resolve through [Scala3TypePickler.typeRef]'s existing owner-qualified chain — e.g. a Kotlin `class
     * Left<A>(a: A) : Either<A, Nothing>()` (Arrow's own case-class-extends-generic-base shape). `null`
     * (an object's own class parent, which has no class-level type parameters to qualify against) qualifies
     * against nothing.
     */
    private fun classParentApply(parent: Scala3TypeRef, owner: Scala3ClassDef? = null): ByteArray {
        types.requireSupportedReference(parent)
        val ctorRef = names.signedRef(names.utf8(CONSTRUCTOR_NAME.toString()), names.qualified(parent.dottedName))
        val parentTree = types.typeRef(parent, owner, semantic = true)
        val ownerTree = if (parent.isApplied) {
            types.typeRef(parent.withTypeArguments([]), owner, semantic = true)
        } else {
            parentTree
        }
        return constructorApply(ctorRef, parentTree, ownerTree)
    }

    /**
     * `EMPTYCLAUSE` when there are no constructor value parameters; otherwise one `PARAM` per
     * [Scala3ClassDef.ctorParams], in order.
     *
     * Pickled exactly like [Scala3MemberPickler.defDef] pickles a generic method: its own `patchScopeCounter` scope
     * (`ctorTypeParamLabels`), each class type parameter re-emitted as a fresh labelled `TYPEPARAM` via
     * [Scala3TypePickler.selfAwareConstructorLevelTypeParam], and every constructor value-parameter type written via
     * [Scala3TypePickler.selfAwareCtorParamTpt] (not [Scala3TypePickler.selfAwareTpt] — see its own KDoc for why) so a reference to one of
     * those fresh type parameters resolves to a `TYPEREFdirect` local-symbol address, not an
     * owner-qualified by-name `Box#T` chain. A non-generic class has no labels and writes no address
     * patch.
     */
    private fun primaryConstructor(cls: Scala3ClassDef): Picked {
        val scopeId = patchScopes.next()
        val ctorTypeParamLabels = cls.typeParams.associate { it.name to "ctor$scopeId:${it.name}" }
        val typeParams = cls.typeParams.map { param ->
            // DELIBERATE: a class is not its own enclosing class. `ctorTypeParamLabels` already
            // covers every name in `cls.typeParams`, so a bound naming one of the class's own type
            // parameters resolves via selfAwareTypeRef's self-reference match before typeRef's owner
            // branch is ever reached -- passing `cls` here would be semantically wrong. This asymmetry
            // with memberPickler.defDef (which DOES get the real owner) is load-bearing: it's what still lets a
            // dangling class-level type-parameter bound reach typeRef's requireNotNull(owner) throw.
            val picked = types.selfAwareConstructorLevelTypeParam(param, owner = null, ctorTypeParamLabels)
            picked.copy(labels = picked.labels + (ctorTypeParamLabels.getValue(param.name) to 0))
        }
        val clause = ctorParamClause(cls, ctorTypeParamLabels)
        val content = concatPicked(
            listOf(plain(buffer { writeNat(names.utf8(CONSTRUCTOR_NAME.toString())) })) + typeParams + listOf(
                clause,
                plain(types.typeRef(Scala3TypeRef.UNIT, owner = null)),
                plain(
                    buffer {
                        if (cls.constructorIsPrivate) writeByte(TastyFormat.PRIVATE())
                        writeByte(TastyFormat.STABLE())
                    },
                ),
            ),
        )
        return lengthFramedPicked(TastyFormat.DEFDEF(), content)
    }

    private fun ctorParamClause(cls: Scala3ClassDef, ctorTypeParamLabels: Map<NonEmptyString, String>): Picked =
        if (cls.ctorParams.isEmpty()) {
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
                                types.selfAwareCtorParamTpt(param.type, cls, ctorTypeParamLabels),
                            ],
                        ),
                    )
                },
            )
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
            buffer { writeNat(nameRef) } + types.typeRef(value.type, owner) + caseAccessorFlags(),
        )
    }

    /** The case-accessor flag set is exactly one flag, `CASEaccessor` — there is no `PARAMaccessor`
     *  accessor on `TastyFormat`. */

    private fun caseAccessorFlags(): ByteArray = buffer { writeByte(TastyFormat.CASEaccessor()) }

    /** The `PARAM` of a Scala `AnyVal` class's one constructor parameter, which scalac unboxes the class through. */
    private fun anyValParamAccessors(cls: Scala3ClassDef): List<ByteArray> {
        val kind = cls.kind as? Scala3AnyValClass ?: return []
        return cls.ctorParams.map { param ->
            val nameRef = names.utf8(param.name.toString())
            val flags = buffer { if (kind.underlyingIsPrivate) writeByte(TastyFormat.PRIVATE()) }
            lengthFramed(TastyFormat.PARAM(), buffer { writeNat(nameRef) } + types.typeRef(param.type, cls) + flags)
        }
    }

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
        val value = if (obj.isNamespace) namespaceRootValue(obj) else moduleValue(obj, owner = null)
        return concatPicked([plain(value), moduleClass(obj, owner = null)])
    }

    /**
     * Next to a top-level namespace `X$`, scalac's loader enters a module `X` for the file. Left without a
     * definition, a Scala `X` loads `X$.MODULE$`. This `OBJECT` value of the object's own class completes that
     * symbol, and scalac resolves `X` to the value of the same name in the synthetic `$package` object instead.
     * A value without the `OBJECT` flag wins that lookup on Scala 3.10.
     */
    private fun namespaceRootValue(obj: Scala3ObjectDef): ByteArray {
        val nameRef = names.utf8(obj.simpleName.toString())
        return lengthFramed(
            TastyFormat.VALDEF(),
            buffer { writeNat(nameRef) } +
                types.typeRef(Scala3TypeRef.inPackage(obj.packageName, obj.simpleName), owner = null) +
                buffer { writeByte(TastyFormat.OBJECT()) },
        )
    }

    private fun moduleValueUnlessNamespace(obj: Scala3ObjectDef, owner: Scala3TypeRef?): Picked? =
        if (obj.isNamespace) null else plain(moduleValue(obj, owner))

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
            names.utf8(CONSTRUCTOR_NAME.toString()),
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
                classParentApply(obj.classParent) + concat(obj.traitParents.map { types.identTpt(it, owner = null) })
            val selfDef = buffer {
                writeByte(TastyFormat.SELFDEF())
                writeNat(names.utf8(SELF_NAME))
                writeByte(TastyFormat.SINGLETONtpt())
            } + moduleValueTermRef(obj, owner)
            val constructor = moduleConstructor()
            val nested = nestedObjectMembersFunction.callRecursive(Pair(obj, owner))
            // Shared with RuntimeBackingSpec's forwarder via VarargOverloadDisambiguation so they always agree.
            val varargTargetNames = VarargOverloadDisambiguation.targetNames(obj.methods)
            val leadingTypeClauseNames = namesWithLeadingTypeClause(obj.methods)
            val members = buildList {
                for (enumCase in obj.enumCases) {
                    add(plain(enumCaseValDef(enumCase)))
                }
                for (defDef in obj.methods) {
                    add(
                        memberPickler.defDef(
                            defDef,
                            owner = null,
                            targetName =
                                defDef.targetName?.toString()
                                    ?: varargTargetNames[VarargOverloadDisambiguation.keyOf(defDef)],
                            enclosingThisType = moduleClassTypeRef(obj, owner).takeIf { defDef.isInlineTwin },
                            typeClauseFollowsReceiver = defDef.name !in leadingTypeClauseNames,
                        ),
                    )
                }
                for (valDef in obj.values) {
                    // A MUTABLE valDef gets its own setter DEFDEF as an immediately-following sibling, mirroring
                    // pickleClass's placement for a class-body var and real scalac's object-body shape
                    // (proof: tastyDumpFixtures/scala-object-body-mutable-var-setter).
                    add(plain(memberPickler.valDef(valDef, owner = null)))
                    if (valDef.isMutable) add(plain(memberPickler.mutableSetterDefDef(valDef, owner = null)))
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
                    listOfNotNull(
                        moduleValueUnlessNamespace(nestedObj, owner),
                        callRecursive(moduleClassFunction, nestedObj, owner),
                    )
                }

            // One TYPEDEF/VALDEF/TYPEDEF$ triple per nested case class, in the order TYPEDEF(Inner),
            // VALDEF(Inner), TYPEDEF(Inner$) (proof: `ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS`).
            // cls.owner (every nestedClasses entry carries one) is threaded through as the nested companion's
            // own owner, so its moduleValue/moduleClass calls route through ownerReference too.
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
            // shape). Emitted as a PLAIN module member of [obj] (`OBJECT`, never `CASE`), owner-qualified
            // against [obj] itself. Appended AFTER the paired entries, which keep their order.
            val pairedNestedObjectNames = obj.nestedClasses.map { it.simpleName }.toSet()
            val standaloneNestedObjects = obj.nestedObjects.filterNot { it.simpleName in pairedNestedObjectNames }
            val standaloneOwner = if (objOwner == null) {
                Scala3TypeRef.inPackage(obj.packageName, obj.simpleName)
            } else {
                Scala3TypeRef(null, obj.simpleName, owner = objOwner)
            }
            val standaloneNested =
                standaloneNestedObjects.flatMap { callRecursive(companionMembers, it, standaloneOwner) }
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
            buffer { writeNat(nameRef) } + types.typeRef(case.enumType, owner = null) + enumCaseFlags(),
        )
    }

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
     * `patchScopeCounter` scope (same mechanism [Scala3MemberPickler.defDef] uses for a method's own type parameters): a
     * reference to it inside `body` resolves via [Scala3TypePickler.selfAwareTypeRef]'s `TYPEREFdirect` address patch, since
     * a type-lambda-bound parameter has no nameable owner-qualified path, exactly like a method's own.
     */
    private fun typeAlias(alias: Scala3TypeAlias): Picked {
        val nameRef = names.utf8(alias.name.toString())
        if (alias.typeParams.isEmpty()) {
            return plain(
                lengthFramed(
                    TastyFormat.TYPEDEF(),
                    buffer { writeNat(nameRef) } + types.typeRef(alias.target, owner = null),
                ),
            )
        }
        val scopeId = patchScopes.next()
        val typeParamLabels = alias.typeParams.associate { NES(it) to "alias$scopeId:$it" }
        val typeParamNodes = alias.typeParams.map { name ->
            val picked = types
                .selfAwareConstructorLevelTypeParam(Scala3TypeParam(NES(name)), owner = null, typeParamLabels)
            picked.copy(labels = picked.labels + (typeParamLabels.getValue(NES(name)) to 0))
        }
        val body = types.selfAwareTypeRef(alias.target, owner = null, typeParamLabels)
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

    private fun moduleConstructor(): ByteArray = lengthFramed(
        TastyFormat.DEFDEF(),
        buffer { writeNat(names.utf8(CONSTRUCTOR_NAME.toString())) } + buffer { writeByte(TastyFormat.EMPTYCLAUSE()) } +
            types.typeRef(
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
     * [Scala3TypePickler.ownerReference] chain a nested-class reference uses ([Scala3TypePickler.typeRef]'s `Nested` branch),
     * instead of the package-rooted `TERMREFpkg` form — a package-rooted self-type on a member nested
     * inside another object's own TEMPLATE leaves `Root.Inner` unresolvable
     * (`value Inner is not a member of object Root`).
     */
    private fun moduleClassTypeRef(obj: Scala3ObjectDef, owner: Scala3TypeRef?): ByteArray = buffer {
        writeByte(TastyFormat.TYPEREF())
        writeNat(moduleClassNameRef(obj))
    } + (
        if (owner != null) {
            types.ownerReference(owner)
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
        // A namespace has no module value; its self type is the handle declared next to the object's own value.
        writeNat(names.utf8((if (obj.isNamespace) obj.namespaceHandleName else obj.simpleName).toString()))
    } + (
        if (owner != null) {
            types.ownerReference(owner)
        } else {
            buffer {
                writeByte(TastyFormat.TERMREFpkg())
                writeNat(names.qualified(obj.packageName))
            }
        }
    )

    // ---- type parameters ----------------------------------------------------------------------

    companion {
        internal const val SELF_NAME = "_"

        /**
         * TASTY `APPLIEDtpt` — the tag a *declared* applied-generic type uses (`scala.Array[Color]`'s own
         * result-type annotation) (proof: `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`).
         * `TastyFormat` has no accessor usable from a `const val` (it is a Scala method, not a Java static
         * final field), so the literal is hardcoded here exactly as `ENUM_VALUES_APPLIED_TAG` is.
         */
        internal const val APPLIED_TYPE_TAG: Int = 162 // TastyFormat.APPLIEDtpt()

        /**
         * TASTY `APPLIEDtype` — the SEMANTIC-reader tag for an applied generic type, used at exactly the
         * three positions real dotc reads through `readType()` rather than `readTpt()`/`readTree()` (see
         * this class's own KDoc on tag 161 vs. 162, and [appliedType]'s own KDoc). `readType()` has a case for
         * this tag and NO case for [APPLIED_TYPE_TAG] at all — writing 162 at one of these three positions
         * crashes real scalac with `scala.MatchError: 162 (of class java.lang.Integer)` while unpickling.
         */
        internal const val SEMANTIC_APPLIED_TYPE_TAG: Int = 161 // TastyFormat.APPLIEDtype()
    }
}
