package dev.kettle.emitter.pickle

import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.Scala3Variance
import dotty.tools.tasty.TastyBuffer
import dotty.tools.tasty.TastyFormat

/**
 * Pickles a [Scala3SourceUnit] into the bytes of a TASTY `ASTs` section.
 *
 * Supersedes Phase 2's [ClassPickler], which is frozen: it hard-rejects multiple parents, trait parents
 * and generic parents, and has no field for type parameters or members (03-RESEARCH.md Pattern 4). That
 * class and its golden-byte tests stay untouched.
 *
 * Every node shape here was measured against real scalac 3.3.8 AND 3.8.4 output during Phase 3 planning
 * and found identical; see 03-03-PLAN.md `<ground_truth>` for the byte-level reference. Where dotc uses
 * an address back-reference (`SHAREDtype`, `SHAREDterm`, `TYPEREFdirect`, `TYPEREFsymbol`), this pickler
 * writes the referenced node out again by name — measured accepted by both compilers and by
 * tasty-query 1.8.0, which keeps the pickler free of all address bookkeeping (**invariant 1**).
 *
 * Phase 8 (08-06) adds ONE narrow, DEFDEF-scoped exception: a reference to a METHOD's own type parameter
 * (`fun <A> identity(a: A): A`) has no by-name form at all — `TastyFormat.scala`'s own grammar comment on
 * `TYPEREFdirect` is explicit that it is "a reference to a local symbol (without a prefix)", unlike a
 * class type parameter, which this pickler resolves through an owner-qualified THIS/TYPEREF/TERMREFpkg
 * chain (see [typeRef]) because a class type parameter, unlike a method's, IS a class member with a
 * nameable path. [defDef] is the only function that produces a real address (a `TYPEREFdirect` byte
 * offset into the `ASTs` section); [pickle] is the only function that resolves it, using the SAME
 * fixed-width address-patching primitive ([dotty.tools.tasty.TastyBuffer.putNat]) real dotc's own pickler
 * uses. No other function in this file, and no external caller, ever sees the intermediate `Picked`/
 * `Patch` types this needs — see [defDef]'s own KDoc for the full account, including the real-scalac
 * ground-truth spike that measured the exact byte shape.
 *
 * Phase 16 (GENINFER-02) adds a SECOND narrow exception, structurally identical to 08-06's: a generic
 * class's PRIMARY CONSTRUCTOR is pickled exactly like a generic method. It gets its own `patchScopeCounter`
 * scope; each class type parameter is re-emitted in the constructor `DEFDEF` as a FRESH `TYPEPARAM` node
 * (real scalac does the same — `Row27GroundTruthTest`), labelled at local offset 0; and every constructor
 * value-parameter type that references one of those parameters is written `IDENTtpt(name) ->
 * TYPEREFdirect(<address>)` via `selfAwareTpt`, not the owner-qualified by-name `Box#T` chain `identTpt`
 * produced before. Reference and target are both inside the one `DEFDEF`, so this is still DEFDEF-local:
 * `pickle()`'s single `resolvePatches()` call resolves it. A non-generic class emits byte-for-byte the same
 * output as before.
 *
 * Objects, companion pairs and the `$package` facade (03-05) are supported the same way: the object
 * encoding is DERIVED, not byte-measured (there is no golden byte array for it — see 03-05-PLAN.md
 * `<proposed_encoding>`), and its proof is `ObjectShapeAcceptanceTest`'s real-scalac round trip rather
 * than a golden byte comparison.
 *
 * Phase 4 (04-04) adds constructor value parameters, case-accessor fields and the `CASE` flag, so a
 * [Scala3ClassDef] with `isCase = true` pickles into a genuine Scala 3 case class. Every one of these
 * shapes — including the surprising ones (case accessors are `PARAM` nodes directly in `TEMPLATE`, not
 * body `VALDEF`s; a primary-constructor `PARAM`'s own type is `IDENTtpt`; `Product`/`Serializable` are
 * `SELECTtpt`, not `IDENTtpt`) — is measured against real scalac 3.3.8/3.8.4 in `CaseClassGroundTruthTest`
 * (04-01). Where this pickler's own encoding diverges from what dotc itself writes (e.g. constructor
 * parameter types stay `TYPEREF`, not `IDENTtpt`), that divergence is a deliberate, real-scalac-accepted
 * simplification — see `CaseClassShapeAcceptanceTest` (04-04) for the real-compiler proof, not a byte
 * comparison against the ground truth.
 *
 * Phase 3 emits signatures only. Method bodies and value initialisers are Phase 7 (BODY-01); a body-less
 * `DEFDEF`/`VALDEF` was measured to be accepted.
 *
 * Phase 4 (04-06) adds enum roots: a [Scala3ClassDef] with `isEnum = true` pickles the `ENUM | SEALED |
 * ABSTRACT` flag set plus one `@scala.annotation.internal.Child` [Scala3Annotation] per case (measured,
 * `EnumGroundTruthTest.ENUM_ROOT_FLAG_TAGS`, 04-01), and its companion [Scala3ObjectDef] pickles one
 * flagged `val` per [Scala3EnumCase] plus any [Scala3TypeAlias]. Real dotc wraps the `@Child` argument in
 * an address-based `APPLY`/`TYPEAPPLY`/`SELECTin`/`NEW` chain over a `TERMREFsymbol`; per invariant 1 this
 * pickler writes the same semantic reference by name instead — a deliberate simplification, proven
 * real-scalac-accepted by `EnumShapeAcceptanceTest` (04-06), not asserted byte-for-byte against dotc's own
 * wrapped shape.
 *
 * Phase 5 (05-03) adds sealed roots (a plain `sealed trait` or `sealed abstract class`, not necessarily an
 * enum): a [Scala3ClassDef] with `isSealed = true` pickles the `SEALED` flag plus one `@Child`
 * [Scala3Annotation] per direct child (`SealedGroundTruthTest.SEALED_TRAIT_ROOT_FLAG_TAGS` /
 * `SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS`, 05-01). A CLASS child (a case class or plain class, the common
 * case) uses [Scala3Annotation.typeArgument] and pickles the ordinary `TYPEREF <simple> -> TERMREFpkg
 * <package>` shape; a top-level `object` child uses [Scala3Annotation.termArgumentPackage] +
 * [Scala3Annotation.termArgumentName] and pickles `TERMREF <name> -> TERMREFpkg <package>` — both measured
 * by 05-01 (`CLASS_CHILD_ARGUMENT_TAGS` / `OBJECT_CHILD_ARGUMENT_TAGS`). The `@Child` tree shape itself is
 * unchanged from 04-06's `APPLY(TYPEAPPLY(SELECTin(NEW(tycon), <init>), <arg>))`, which dotc's own
 * `Annotation.Child.unapply` extractor pattern-matches structurally — only the argument node in
 * `TYPEAPPLY` type-argument position varies, branched by [childArgument].
 *
 * Phase 34.1 (A1FIX-01) fixes the "A1 tag-confusion family": real dotc's `TreeUnpickler` reads a type
 * child through ONE of two readers depending on the surrounding TASTY grammar production, never based on
 * whether the reference happens to be applied. `readTpt()`/`readTree()` (the TREE reader) has an explicit
 * `case APPLIEDtpt` (tag 162) — used for genuine source-level type-tree positions (a `DEFDEF`/`VALDEF`/
 * `PARAM`'s own `tpt`, a `TYPEBOUNDStpt` lo/hi, an `APPLY`/`NEW` constructor-call's type). `readType()`
 * (the SEMANTIC reader) has a case for `APPLIEDtype` (tag 161) and **no case for 162 at all** — used for a
 * handful of positions that are always resolved as a computed Type, never a syntax tree: an `IDENTtpt`
 * node's own trailing type, a class-level (non-`tpt`) `TYPEBOUNDS`'s own lo/hi, and (transitively, through
 * a primary-constructor value parameter's applied type). Before this fix, this pickler always wrote tag
 * 162 regardless of position, so an APPLIED type reference landing in one of the three semantic-reader
 * positions crashed real scalac with `scala.MatchError: 162 (of class java.lang.Integer)` while
 * unpickling (`okhttp3.Handshake`/`MediaType`, `org.http4k.routing.RoutingHttpHandler`,
 * `class X : Interface<Concrete>`). A defaulted `semantic` flag threaded through
 * [typeRef]/[appliedType] (and their self-aware `Picked` counterparts [selfAwareTypeRef]/
 * [selfAwareApplied]) lets [identTpt], [classLevelTypeParam]'s own `TYPEBOUNDS`, and
 * [selfAwareCtorParamTpt]'s applied branch — the three call sites dotc actually routes through
 * `readType()` — select the semantic `APPLIEDtype` tag (161) instead of [APPLIED_TYPE_TAG] (162); every
 * other call site keeps the default and is thus byte-identical to before this change.
 */
class Scala3TreePickler(
    private val names: NameTableWriter,
) {
    /** See [defDef]'s own KDoc: a fresh scope per DEFDEF, so two sibling generic methods sharing a
     *  type-parameter name (e.g. two methods each declaring their own "A") never collide. */
    private var patchScopeCounter = 0

    /**
     * Pickles [unit] into a complete `PACKAGE` node.
     *
     * Child order is measured (03-01 Shape 5, `class Pair; object Pair`): the package ref, then the class
     * `TYPEDEF` if there is one, then the object's `VALDEF` + module-class `TYPEDEF` pair. A class and its
     * companion share ONE `.tasty` and carry no explicit link node — companionship in TASTY is
     * same-package + same-base-name + same-file.
     */
    fun pickle(unit: Scala3SourceUnit): ByteArray {
        val packageRef = names.qualified(unit.packageName)
        val prefix =
            buffer {
                it.writeByte(TastyFormat.TERMREFpkg())
                it.writeNat(packageRef)
            }
        // Evaluated top to bottom on purpose: the class half's name-table indices are pinned by 03-03's
        // 86-byte GOLDEN_BOX_ASTS, so the class must be visited before the object.
        val classPart = unit.classDef?.let { pickleClass(it) } ?: plain(ByteArray(0))
        val objectPart = unit.objectDef?.let { pickleObject(it) } ?: plain(ByteArray(0))
        // Every method-type-parameter self-reference patch (08-06) is resolved HERE, exactly once, at the
        // only point where "offset 0" truly means "the start of the ASTs section" — the same anchor
        // TastyReader.base uses to interpret every address in the file. No patch is ever left pending past
        // this call; every function above this one deals in plain, fully-resolved ByteArrays.
        return resolvePatches(lengthFramedPicked(TastyFormat.PACKAGE(), concatPicked(listOf(plain(prefix), classPart, objectPart))))
    }

    // ---- declarations -------------------------------------------------------------------------

    private fun pickleClass(cls: Scala3ClassDef): Picked {
        val nameRef = names.utf8(cls.simpleName)
        // Evaluated top to bottom on purpose, matching the measured TEMPLATE child order
        // (CaseClassGroundTruthTest, 04-01): case-accessor PARAMs precede the parents, which precede the
        // primary constructor DEFDEF, which precedes the remaining members.
        val typeParams = cls.typeParams.map { classLevelTypeParam(it, cls) }
        val caseAccessors = cls.caseAccessors.map { caseAccessor(it, cls) }
        val parents = pickleParents(cls)
        val constructor = primaryConstructor(cls)
        val members =
            cls.methods.map { defDef(it, cls) } +
                cls.values.flatMap { value ->
                    // row 26 (`.planning/FEATURE-PARITY.md`): a MUTABLE value gets its own setter DEFDEF as
                    // an immediately-following sibling, matching real scalac's own measured placement
                    // (`MutablePropertyGroundTruthTest`).
                    listOf(plain(valDef(value, cls))) +
                        if (value.isMutable) listOf(plain(mutableSetterDefDef(value, cls))) else emptyList()
                }

        val template =
            lengthFramedPicked(
                TastyFormat.TEMPLATE(),
                concatPicked(
                    listOf(plain(concat(typeParams)), plain(concat(caseAccessors)), plain(parents), constructor) +
                        members,
                ),
            )
        val flags =
            buffer {
                // One order satisfies every measured combination:
                //   case class      -> CASE                     (CaseClassGroundTruthTest, 04-01)
                //   enum root       -> ENUM, SEALED, ABSTRACT   (EnumGroundTruthTest.ENUM_ROOT_FLAG_TAGS, 04-01)
                //   sealed trait    -> SEALED, TRAIT            (SealedGroundTruthTest.SEALED_TRAIT_ROOT_FLAG_TAGS, 05-01)
                //   sealed abstract -> SEALED, ABSTRACT         (SealedGroundTruthTest.SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS, 05-01)
                //   plain trait     -> TRAIT                    (03-01 Shape 1)
                // Moving TRAIT after SEALED changes no already-emitted shape, because no Phase 3/4 shape
                // carries TRAIT together with any other flag.
                if (cls.isCase) it.writeByte(TastyFormat.CASE())
                if (cls.isEnum) it.writeByte(TastyFormat.ENUM())
                if (cls.isSealed) it.writeByte(TastyFormat.SEALED())
                if (cls.isTrait) it.writeByte(TastyFormat.TRAIT())
                if (cls.isAbstract) it.writeByte(TastyFormat.ABSTRACT())
            }
        val annotations = concat(cls.annotations.map { annotation(it, cls) })
        return lengthFramedPicked(
            TastyFormat.TYPEDEF(),
            concatPicked(listOf(plain(buffer { it.writeNat(nameRef) }), template, plain(flags), plain(annotations))),
        )
    }

    /**
     * Phase 4's one annotation shape: `@scala.annotation.internal.Child` on an enum/sealed root, one per
     * case.
     *
     * A bare `ANNOTATION(tycon, TERMREF <case>)` — this pickler's first attempt — typechecks fine but
     * **crashes real dotc's own exhaustivity machinery** with `scala.MatchError` inside
     * `Annotation.Child.unapply` (measured during 04-06 Task 3's real-scalac acceptance test): that
     * extractor pattern-matches the annotation's *tree shape*, not merely its resolved type, and requires
     * `Apply(TypeApply(Select(New(tycon), <init>), <singleton-type arg>), Nil)` — i.e. `new Child[Red.type]`
     * — not a bare term-level `Child(Red)` call. [ann]'s tycon is written as an ordinary by-name type
     * reference (per invariant 1); the case reference is written as a by-name `TERMREF <name> ->
     * <owner reference>` used **in type-argument position** inside a `TYPEAPPLY`, which is how TASTY
     * encodes a term reference denoting its own singleton type — the exact node `TastyFormat.TERMREF()`
     * measured verbatim in this position by `EnumGroundTruthTest`'s recorded `@Child` KDoc (there written
     * `TERMREFsymbol`, an address form; here written by name, per invariant 1). [ownerReference] already
     * exists for exactly this "select a member of another declaration by name" shape (it backs the
     * `Mirror.Sum`/`Mirror.Product` owner-qualified type references), so it is reused here too.
     */
    private fun annotation(
        ann: Scala3Annotation,
        owner: Scala3ClassDef?,
    ): ByteArray {
        val typeTree = typeRef(ann.type, owner)
        val body =
            if (ann.typeArgument == null && ann.termArgumentName == null) {
                ByteArray(0)
            } else {
                val ctorRef = names.signedRef(names.utf8(CONSTRUCTOR_NAME), names.qualified(ann.type.dottedName))
                val selectIn =
                    buffer {
                        it.writeNat(ctorRef)
                        it.writeByte(TastyFormat.NEW())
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
     *    `TYPEREF <simple> -> TERMREFpkg <package>` pair [typeRef] already produces — measured as
     *    `SealedGroundTruthTest.CLASS_CHILD_ARGUMENT_TAGS` (05-01)
     *  - a TOP-LEVEL term child (a Kotlin `object` subtype): `TERMREF <name> -> TERMREFpkg <package>`
     *  - a member term child (an enum case `val` in a companion): `TERMREF <name> -> THIS -> TYPEREF
     *    <owner>$ ...`, Phase 4's shape, unchanged
     */
    private fun childArgument(
        ann: Scala3Annotation,
        owner: Scala3ClassDef?,
    ): ByteArray {
        ann.typeArgument?.let { return typeRef(it, owner) }
        val name = requireNotNull(ann.termArgumentName) { "annotation ${ann.type.dottedName} has no argument" }
        val head =
            buffer {
                it.writeByte(TastyFormat.TERMREF())
                it.writeNat(names.utf8(name))
            }
        val pkg = ann.termArgumentPackage
        return if (pkg != null) {
            head +
                buffer {
                    it.writeByte(TastyFormat.TERMREFpkg())
                    it.writeNat(names.qualified(pkg))
                }
        } else {
            head + ownerReference(requireNotNull(ann.termArgumentOwner))
        }
    }

    /**
     * Measured parent encoding (03-01 Shapes 1 and 2):
     *  - a trait writes each parent as a BARE type
     *  - a class writes its class parent as an `APPLY` constructor call, then each mixin as an `IDENTtpt`
     */
    private fun pickleParents(cls: Scala3ClassDef): ByteArray {
        if (cls.isTrait) return concat(cls.traitParents.map { typeRef(it, cls) })
        val classParent = requireNotNull(cls.classParent) { "${cls.fullName} is a class with no class parent" }
        return classParentApply(classParent, cls) + concat(cls.traitParents.map { identTpt(it, cls) })
    }

    /**
     * `APPLY(SELECTin(nat(ctorRef), NEW, <type>, <type>))` — a parent constructor call.
     *
     * The owner type is written a SECOND time in place of dotc's `SHAREDtype` address back-reference
     * (03-03 `<ground_truth>`, measured accepted by scalac 3.3.8/3.8.4 and tasty-query 1.8.0).
     *
     * [ctorRef] MUST already be interned by the caller before [typeTree] is built: 03-03's golden byte
     * sequence interns the parent's SIGNED `<init>` name (and, inside it, the parent's dotted parts) ahead
     * of the bare `TYPEREF`/`TERMREFpkg` pair. Reordering silently shifts every later name-table index
     * with no compile-time signal.
     */
    private fun constructorApply(
        ctorRef: Int,
        typeTree: ByteArray,
    ): ByteArray {
        val selectIn =
            buffer {
                it.writeNat(ctorRef)
                it.writeByte(TastyFormat.NEW())
            } + typeTree + typeTree
        return lengthFramed(TastyFormat.APPLY(), lengthFramed(TastyFormat.SELECTin(), selectIn))
    }

    /**
     * The class-half parent constructor call. Unchanged intern order: ctor name first, then the type.
     *
     * [owner] (08-06) lets an APPLIED class parent whose type ARGUMENT is one of [owner]'s own class-level
     * type parameters resolve through [typeRef]'s existing owner-qualified chain — e.g. a Kotlin `class
     * Left<A>(a: A) : Either<A, Nothing>()` (Arrow's own case-class-extends-generic-base shape). Before
     * 08-06 Task 1 widened applied-type representability, the mapper refused every applied parent outright,
     * so this path was unreachable; `null` (an object's own class parent, which has no class-level type
     * parameters to qualify against) preserves the exact prior behavior.
     */
    private fun classParentApply(
        parent: Scala3TypeRef,
        owner: Scala3ClassDef? = null,
    ): ByteArray {
        requireSupportedReference(parent)
        val ctorRef = names.signedRef(names.utf8(CONSTRUCTOR_NAME), names.qualified(parent.dottedName))
        return constructorApply(ctorRef, typeRef(parent, owner, semantic = true))
    }

    /**
     * `EMPTYCLAUSE` when there are no constructor value parameters; otherwise one `PARAM` per
     * [Scala3ClassDef.ctorParams], in order. Measured (04-01, `CaseClassGroundTruthTest`) accepted shape
     * for `case class Point(x: Int, y: Int)`'s `<init>`.
     *
     * Phase 16 (GENINFER-02, see the class KDoc's second Invariant-1-exception paragraph): pickled EXACTLY
     * like [defDef] pickles a generic method — its own `patchScopeCounter` scope
     * (`ctorTypeParamLabels`), each class type parameter re-emitted as a FRESH labelled `TYPEPARAM` via
     * [selfAwareConstructorLevelTypeParam] (not the plain, unaware [constructorLevelTypeParam]), and every
     * constructor value-parameter type written via [selfAwareCtorParamTpt] (a self-aware sibling of
     * [identTpt], NOT [selfAwareTpt] — see [selfAwareCtorParamTpt]'s own KDoc for why [defDef]'s
     * [selfAwareTpt] is the wrong reuse here) so a reference to one of those fresh type parameters resolves
     * to a `TYPEREFdirect` local-symbol address instead of the owner-qualified by-name `Box#T`
     * member-projection chain [identTpt] produced before. [selfAwareCtorParamTpt] degrades to [identTpt]'s
     * unchanged, unconditional-wrap path for every other type, so a non-generic class (or a generic class
     * whose value-parameter types don't reference a class type parameter) emits byte-for-byte the same
     * output as before this change. Returns [Picked]; [pickleClass] folds it directly into the `TEMPLATE`'s
     * `concatPicked` so this DEFDEF's own patches/labels bubble up to [pickle]'s single [resolvePatches]
     * call, exactly like [defDef]'s own `Picked` does.
     */
    private fun primaryConstructor(cls: Scala3ClassDef): Picked {
        val scopeId = patchScopeCounter++
        val ctorTypeParamLabels = cls.typeParams.associate { it.name to "ctor$scopeId:${it.name}" }
        val typeParams =
            cls.typeParams.map { param ->
                // Phase 37 (LENS-01), DELIBERATE: a class is NOT its own enclosing class. `ctorTypeParamLabels`
                // already covers every name in `cls.typeParams`, so a bound naming one of the class's OWN type
                // parameters is resolved by selfAwareTypeRef's self-reference match before typeRef's owner branch is
                // ever reached. Passing `cls` here would be semantically wrong. This asymmetry with defDef (line ~616,
                // which DOES get the real owner) is load-bearing: Phase 36's PerUnitEmissionRobustnessTest re-points
                // its dangling-bound trigger onto a CLASS-level type parameter precisely because THIS path still
                // reaches typeRef's requireNotNull(owner) throw. See 37-RESEARCH.md Pitfall 3.
                val picked = selfAwareConstructorLevelTypeParam(param, owner = null, ctorTypeParamLabels)
                picked.copy(labels = picked.labels + (ctorTypeParamLabels.getValue(param.name) to 0))
            }
        val clause =
            if (cls.ctorParams.isEmpty()) {
                plain(buffer { it.writeByte(TastyFormat.EMPTYCLAUSE()) })
            } else {
                concatPicked(
                    cls.ctorParams.map { param ->
                        // Measured (CaseClassGroundTruthTest, 04-01): the primary constructor's own PARAM
                        // types itself via IDENTtpt (name-only), unlike the already-resolved case-accessor
                        // PARAM (typeRef/TYPEREF) — the two param lists are pickled differently even though
                        // they describe the same field.
                        lengthFramedPicked(
                            TastyFormat.PARAM(),
                            concatPicked(
                                listOf(
                                    plain(buffer { it.writeNat(names.utf8(param.name)) }),
                                    selfAwareCtorParamTpt(param.type, cls, ctorTypeParamLabels),
                                ),
                            ),
                        )
                    },
                )
            }
        val content =
            concatPicked(
                listOf(plain(buffer { it.writeNat(names.utf8(CONSTRUCTOR_NAME)) })) +
                    typeParams +
                    listOf(
                        clause,
                        plain(typeRef(Scala3TypeRef.UNIT, owner = null)),
                        plain(buffer { it.writeByte(TastyFormat.STABLE()) }),
                    ),
            )
        return lengthFramedPicked(TastyFormat.DEFDEF(), content)
    }

    /**
     * A case-accessor field: a `PARAM` node written directly as a `TEMPLATE` child (sibling of the primary
     * constructor `DEFDEF`, NOT a body `VALDEF` and NOT nested inside the constructor) carrying exactly
     * the [caseAccessorFlags] flag set. This is real scalac's own measured shape (`CaseClassGroundTruthTest`,
     * 04-01) — `04-RESEARCH.md`'s VALDEF assumption was wrong; see that plan's key-decisions.
     */
    private fun caseAccessor(
        value: Scala3ValDef,
        owner: Scala3ClassDef,
    ): ByteArray {
        val nameRef = names.utf8(value.name)
        return lengthFramed(
            TastyFormat.PARAM(),
            buffer { it.writeNat(nameRef) } + typeRef(value.type, owner) + caseAccessorFlags(),
        )
    }

    /**
     * The measured case-accessor flag set (`CaseClassGroundTruthTest.CASE_ACCESSOR_FLAG_TAGS`, 04-01):
     * exactly one flag, `CASEaccessor`. There is no `PARAMaccessor` accessor on `TastyFormat` — confirmed
     * absent, javap-verified during 04-01 — so `CASEaccessor` is the whole set.
     */
    private fun caseAccessorFlags(): ByteArray = buffer { it.writeByte(TastyFormat.CASEaccessor()) }

    /**
     * A method: `DEFDEF <name> <typeParams> [<contextParams> [SPLITCLAUSE]] [<receiverParam>]
     * [SPLITCLAUSE] (<params> | EMPTYCLAUSE | nothing) <returnType> [EXTENSION]`.
     *
     * Phase 10 (10-03) adds the leading `using` clause (CTXREC-01), measured against real scalac by
     * `ContextParameterGroundTruthTest` (10-02):
     *   `def f(using x: T): R`         -> PARAM(GIVEN), no separator
     *   `def f(using x: T)(y: U): R`   -> PARAM(GIVEN), SPLITCLAUSE, PARAM
     *   `def f(using x: T)(): R`       -> PARAM(GIVEN), EMPTYCLAUSE (Kettle's own always-parenthesized shape)
     * `GIVEN` is written INSIDE each context PARAM's own length-framed body, right after its type tree —
     * NOT in the trailing-flags slot where `EXTENSION` lives. A [Scala3DefDef] with an empty
     * `contextParams` emits zero new bytes, making this a pure additive change. The
     * context-parameter + extension-receiver combination IS emitted here: 10-02's
     * `EXTENSION_WITH_USING_IS_REPRODUCIBLE` measured real scalac's own shape for
     * `extension (using l: Logger)(b: Box) def described: Int` as exactly
     * `[PARAM(GIVEN), SPLITCLAUSE, PARAM]` — the ordering this function's existing
     * `receiverClause, splitClause, clause` machinery already produces once a leading context clause is
     * prepended the same way.
     *
     * Phase 6 (06-03) adds extension-method support, measured against real scalac in
     * `ExtensionGroundTruthTest` (06-01):
     *   receiver + zero own params -> PARAM(receiver), EMPTYCLAUSE, <returnType>, EXTENSION
     *   receiver + N own params    -> PARAM(receiver), SPLITCLAUSE, PARAM x N, <returnType>, EXTENSION
     * `SPLITCLAUSE` separates the receiver clause from a NON-EMPTY own clause only; `EMPTYCLAUSE` is
     * already an unambiguous tag and needs no separator before it. `EXTENSION` is written LAST, after the
     * return type — the same trailing-flags slot `pickleClass()` uses for CASE/ENUM/SEALED/TRAIT/ABSTRACT.
     * A [Scala3DefDef] with `receiverParam == null` emits neither byte, so this is a pure additive change.
     *
     * Phase 8 (08-06): `def.typeParams` — a method's OWN declared type parameters, e.g. `fun <A>
     * identity(a: A): A` — already reuses [constructorLevelTypeParam], not [classLevelTypeParam]. This is
     * not a new writer; it was already the code path before 08-06, simply unreachable because the mapper
     * hardcoded `typeParams = emptyList()`. `ArrowShapeGroundTruthTest` (08-03) measured a real
     * method-level DEFDEF TYPEPARAM against real scalac and found its flag set matches
     * `constructorLevelTypeParam`'s shape EXACTLY (no `PRIVATE`/`LOCAL`/variance flags) — i.e. it DIFFERS
     * from `classLevelTypeParam`'s shape, which does carry those flags — so no `methodLevelTypeParam`
     * variant is needed. `08-03`'s `METHOD_TYPEPARAM_POSITION == 0` also confirms `TYPEPARAM` is written
     * FIRST, before the receiver/own-parameter clauses, exactly the position this function already writes
     * it in. See `ArrowShapeGroundTruthTest.METHOD_TYPEPARAM_TAGS`/`EXTENSION_WITH_TYPEPARAM_DEFDEF_TAGS`.
     *
     * Phase 8 (08-06), second finding: once a method can declare its OWN type parameter, its receiver/
     * parameter/return types can REFERENCE that same parameter (`fun <A> A.left(): Either<A, Nothing>` —
     * Arrow's actual shape, and even the minimal `fun <A> identity(a: A): A`). Measured directly against
     * real scalac 3.3.8 (a scratch ground-truth spike, since `ArrowShapeGroundTruthTest`/08-03 measured
     * only the `TYPEPARAM` node's own shape, never how OTHER nodes reference it): such a reference pickles
     * as `IDENTtpt(name) -> TYPEREFdirect(<address>)`, where the address is the exact byte offset of the
     * `TYPEPARAM` node's own tag, relative to the START of the `ASTs` section. Unlike every other
     * back-reference in this file, `TastyFormat.scala`'s own grammar comment on `TYPEREFdirect` — "a
     * reference to a local symbol (without a prefix)" — confirms there is NO by-name alternative: a
     * method type parameter is not a class member, so it has no THIS/owner chain to qualify it by name
     * the way [typeRef] already does for a CLASS type parameter. This is the one narrow, DEFDEF-scoped
     * exception to this pickler's "no address back-references" policy (class KDoc, invariant 1) — every
     * address here is a small, purely LOCAL patch resolved before [defDef] returns (see [resolvePatches]);
     * no other function in this file gains any address bookkeeping, and a [Scala3DefDef] with no
     * `typeParams` produces byte-for-byte the same output as before (`selfAwareTpt`/`selfAwareTypeRef`
     * degrade to a no-op wrapper around the unchanged [tpt]/[typeRef] in that case).
     */
    private fun defDef(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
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

        // CTXREC-01: the leading `using` clause. Declared BEFORE receiverClause on purpose -- these vals
        // are evaluated top to bottom and that order fixes name-table intern order, which must match real
        // scalac's own clause order (context names, then the receiver name, then own parameter names).
        // Measured shape: ContextParameterGroundTruthTest (10-02) -- one ordinary PARAM per context
        // parameter, each carrying a single trailing GIVEN flag byte, exactly like the receiver PARAM plus
        // one byte.
        val contextClause =
            concatPicked(
                def.contextParams.map { cp ->
                    val inner =
                        concatPicked(
                            listOf(
                                plain(buffer { it.writeNat(names.utf8(cp.name)) }),
                                selfAwareTpt(cp.type, owner, methodTypeParamLabels),
                                plain(buffer { it.writeByte(TastyFormat.GIVEN()) }),
                            ),
                        )
                    lengthFramedPicked(TastyFormat.PARAM(), inner)
                },
            )

        // SPLITCLAUSE separates the using clause from a following NON-EMPTY clause only -- EMPTYCLAUSE is
        // self-delimiting and needs no separator, the same rule the receiver clause already follows.
        val contextSplitClause =
            plain(
                if (def.contextParams.isNotEmpty() && (def.receiverParam != null || def.params.isNotEmpty())) {
                    buffer { it.writeByte(TastyFormat.SPLITCLAUSE()) }
                } else {
                    ByteArray(0)
                },
            )

        // Evaluated top to bottom on purpose: the receiver's name (if any) must intern BEFORE the own
        // parameters' names, exactly matching real scalac's own clause order (03-03 fixed a past
        // intern-order defect from this exact mistake — reordering these `val`s silently shifts every
        // later name-table index with no compile-time signal).
        val receiverClause =
            def.receiverParam?.let { rp ->
                val inner =
                    concatPicked(
                        listOf(plain(buffer { it.writeNat(names.utf8(rp.name)) }), selfAwareTpt(rp.type, owner, methodTypeParamLabels)),
                    )
                lengthFramedPicked(TastyFormat.PARAM(), inner)
            } ?: plain(ByteArray(0))

        val splitClause =
            plain(
                if (def.receiverParam != null && def.params.isNotEmpty()) {
                    buffer { it.writeByte(TastyFormat.SPLITCLAUSE()) }
                } else {
                    ByteArray(0)
                },
            )

        val clause =
            when {
                def.params.isNotEmpty() -> {
                    concatPicked(
                        def.params.map { param ->
                            val inner =
                                concatPicked(
                                    listOf(
                                        plain(buffer { it.writeNat(names.utf8(param.name)) }),
                                        selfAwareTpt(param.type, owner, methodTypeParamLabels),
                                    ),
                                )
                            lengthFramedPicked(TastyFormat.PARAM(), inner)
                        },
                    )
                }

                def.hasParamClause -> {
                    plain(buffer { it.writeByte(TastyFormat.EMPTYCLAUSE()) })
                }

                else -> {
                    plain(ByteArray(0))
                }
            }

        // ABSTRACT-01 (Phase 32, 32-04): a minimal placeholder rhs, written strictly between the
        // return-type `tpt` and the flags block -- the byte-order contract `TreeUnpickler.createMemberSymbol`
        // reads (name -> params -> tpt -> rhs (MAY be empty) -> modifiers). It is a single `UNITconst` byte
        // (TASTY tag 2, a "simple tree tag" needing no length framing), the absolute minimal legal non-empty
        // rhs term (verified: real scalac 3.3.8/3.8.4 accepts it and real JVM execution still dispatches
        // correctly to kotlinc's real compiled bytecode via runtime backing -- the placeholder is
        // compile-time-only scaffolding, NEVER executed).
        //
        // WHY a placeholder is needed at all: real dotc's `TreeUnpickler.normalizeFlags` computes the
        // `Deferred` (abstract) flag PURELY from rhs ABSENCE (`rhsIsEmpty`, i.e. `nothingButMods(end)` --
        // true iff the NEXT byte after `tpt` is already a modifier tag), never from any explicit flags byte,
        // for any non-constructor, non-`PARAM`-tagged term member:
        //   `if (lacksDefinition && tag != PARAM) flags |= Deferred`
        // Kettle has never written a body for any member (the BODY-01 convention -- dispatch happens via
        // runtime-backing bytecode patches, never via a pickled tree), so EVERY derived method looked
        // abstract to dotc regardless of the real Kotlin source, until this placeholder existed.
        //
        // Written ONLY when `!def.isAbstract` -- a genuinely-abstract member's rhs stays empty, exactly as
        // today, and dotc's own `Deferred` inference then correctly still applies.
        val rhs =
            plain(
                if (!def.isAbstract) {
                    buffer { it.writeByte(TastyFormat.UNITconst()) }
                } else {
                    ByteArray(0)
                },
            )

        // The explicit `ABSTRACT` TASTY flag (Open Question 2, 32-RESEARCH.md): written for a genuinely
        // abstract member, BEFORE the existing `EXTENSION` byte -- symmetry with `pickleClass`'s own
        // already-correct class-level `ABSTRACT` write. This is belt-and-braces, NOT the fix: dotc's own
        // `rhsIsEmpty`-driven inference above already handles the semantic on its own (an explicit flag
        // write ALONE, with no rhs change, would be a complete no-op for the false-abstract direction --
        // 32-RESEARCH.md Pitfall 1). It removes any future doubt about which mechanism is load-bearing.
        //
        // Deliberately untouched siblings, each for its own measured reason (32-RESEARCH.md / 32-04-PLAN.md
        // `<constraints>`): [primaryConstructor]/[moduleConstructor] are constructor-named, structurally
        // exempt from `normalizeFlags`' `Deferred` inference (`!name.isConstructorName`); [moduleValue]
        // already writes a real initializer ([constructorApply]), so its rhs was never empty; [caseAccessor]
        // uses the TASTY `PARAM` tag, which `normalizeFlags`' own `tag != PARAM` guard structurally exempts
        // regardless of flags (this is WHY case classes have always worked, v1.0-v1.3, and is NOT part of
        // this bug); [enumCaseValDef] is an enum case's companion `val`, deliberately body-less since Phase 4
        // with its own measured `CASE, STATIC, ENUM` flag set -- it has no `isAbstract` fact at all (its
        // input is a [Scala3EnumCase], not a [Scala3ValDef]), no named requirement, and no measured symptom
        // (objects are never subclassed); routed forward as a v1.5 candidate, not fixed here.
        val flags =
            plain(
                buffer {
                    if (def.isAbstract) it.writeByte(TastyFormat.ABSTRACT())
                    if (def.isExtension) it.writeByte(TastyFormat.EXTENSION())
                },
            )

        // A TYPEPARAM's own tag byte is the target every self-reference patch resolves against — labelled
        // at LOCAL offset 0 of its own Picked, so concatPicked's uniform shifting lands it at the right
        // final offset with no separate offset bookkeeping here.
        val typeParams =
            def.typeParams.map { param ->
                val picked = selfAwareConstructorLevelTypeParam(param, owner, methodTypeParamLabels)
                picked.copy(labels = picked.labels + (methodTypeParamLabels.getValue(param.name) to 0))
            }

        val content =
            concatPicked(
                listOf(plain(buffer { it.writeNat(names.utf8(def.name)) })) +
                    typeParams +
                    listOf(
                        contextClause,
                        contextSplitClause,
                        receiverClause,
                        splitClause,
                        clause,
                        selfAwareTpt(def.returnType, owner, methodTypeParamLabels),
                        rhs,
                        flags,
                    ),
            )
        // Deliberately NOT resolved here: this DEFDEF's own byte-0 is not yet "the start of the ASTs
        // section" (it still needs to be embedded in a TEMPLATE, a TYPEDEF, and a PACKAGE) — resolving now
        // would patch in the wrong (too-small) address. Every patch/label bubbles up, unresolved, to
        // pickle()'s own top level, the only place "offset 0" is truly the ASTs section's own start.
        return lengthFramedPicked(TastyFormat.DEFDEF(), content)
    }

    /**
     * ABSTRACT-01 (Phase 32, 32-04): the identical placeholder-rhs mechanism [defDef] carries, applied to a
     * `VALDEF` — see that function's own KDoc for the full `normalizeFlags`/`rhsIsEmpty` rationale, quoted
     * there in full, and for the reasoning behind each of the five deliberately-untouched sibling writers.
     * The placeholder (`TastyFormat.UNITconst()`, a single byte, no length framing) is written strictly
     * between `tpt` and the `MUTABLE` byte, exactly when `!value.isAbstract`; a genuinely-abstract property's
     * rhs stays empty, exactly as today. The explicit `ABSTRACT` flag (Open Question 2) is written for a
     * genuinely-abstract property BEFORE the existing `MUTABLE` byte — belt-and-braces, not the fix; dotc's
     * own rhs-absence inference already handles the semantic on its own.
     *
     * Only matters for a PLAIN-class constructor `val`/class-body property pickled through THIS path — a
     * `data class` constructor accessor routes through [caseAccessor]'s `PARAM` tag instead, structurally
     * exempt (see [Scala3ValDef.isAbstract]'s own KDoc).
     */
    private fun valDef(
        value: Scala3ValDef,
        owner: Scala3ClassDef?,
    ): ByteArray =
        lengthFramed(
            TastyFormat.VALDEF(),
            buffer { it.writeNat(names.utf8(value.name)) } + tpt(value.type, owner) +
                buffer {
                    if (!value.isAbstract) it.writeByte(TastyFormat.UNITconst())
                } +
                buffer {
                    if (value.isAbstract) it.writeByte(TastyFormat.ABSTRACT())
                    if (value.isMutable) it.writeByte(TastyFormat.MUTABLE())
                },
        )

    /**
     * The synthetic setter `DEFDEF` a `MUTABLE` (Kotlin `var`) class-body [Scala3ValDef] needs alongside its
     * own [valDef] — a class-body property ONLY (row 26, `.planning/FEATURE-PARITY.md`); a
     * primary-constructor `var` is [Scala3ClassDef.caseAccessors]' own distinct PARAM/CASEaccessor shape,
     * unaffected. Ground-truth measured (`MutablePropertyGroundTruthTest`): real scalac pickles a
     * class-body `var x: T` as `DEFDEF x_= (x$1: T): Unit`, flagged both `MUTABLE` and `FIELDaccessor`,
     * immediately following the VALDEF itself. Body-less, the same BODY-01 convention every other ordinary
     * DEFDEF here already follows — [dev.kettle.emitter.classfile.PlainAccessorRuntimeBacking]'s own setter
     * counterpart dispatches to kotlinc's REAL compiled `setX(...)` method (or a direct field write) at
     * runtime; this DEFDEF exists purely so a Scala 3 caller's own typechecking sees a real settable member
     * (`b.x = 5` desugars to a call on exactly this method).
     */
    private fun mutableSetterDefDef(
        value: Scala3ValDef,
        owner: Scala3ClassDef?,
    ): ByteArray {
        val nameRef = names.utf8("${value.name}_=")
        val paramNameRef = names.utf8("${value.name}\$1")
        val param =
            lengthFramed(
                TastyFormat.PARAM(),
                buffer { it.writeNat(paramNameRef) } + typeRef(value.type, owner),
            )
        val content =
            buffer { it.writeNat(nameRef) } + param +
                typeRef(Scala3TypeRef.UNIT, owner = null) +
                // ABSTRACT-01 (Phase 32, 32-04): unconditional placeholder rhs -- this synthetic setter is
                // Kettle-synthesized and never abstract by construction (see [defDef]'s own KDoc for the
                // full mechanism this placeholder exists for).
                buffer { it.writeByte(TastyFormat.UNITconst()) } +
                buffer {
                    it.writeByte(TastyFormat.MUTABLE())
                    it.writeByte(TastyFormat.FIELDaccessor())
                }
        return lengthFramed(TastyFormat.DEFDEF(), content)
    }

    // ---- objects and modules --------------------------------------------------------------------

    /**
     * The measured `VALDEF <name> ... OBJECT` + `TYPEDEF OBJECTCLASS(<name>) TEMPLATE(...) OBJECT` pair
     * (03-01 Shapes 4, 5 and 6).
     *
     * DERIVED, not byte-measured: dotc writes `TYPEREFsymbol`/`SHAREDterm`/`SHAREDtype` address
     * back-references throughout this shape. Each is replaced here by writing the referenced node out
     * again by name, the same substitution 03-03 proved accepted by real scalac for the class half. The
     * proof for this shape is `ObjectShapeAcceptanceTest`, not a golden byte array — see 03-05-PLAN.md
     * `<proposed_encoding>`.
     *
     * `writeReplace` (serialization support) and the `@SourceFile` annotation are deliberately omitted;
     * 03-01 measured both as unnecessary for a consumer to typecheck against.
     *
     * Phase 4 (04-06) adds enum companions: [Scala3ObjectDef.enumCases] pickles one flagged `val` per case
     * (never a nested case class — Decision A, 04-02-PLAN.md, locked for runtime-representation correctness
     * against Kotlin's one-JVM-class enum bytecode) plus any [Scala3ObjectDef.typeAliases].
     */
    private fun pickleObject(obj: Scala3ObjectDef): Picked = concatPicked(listOf(plain(moduleValue(obj, owner = null)), moduleClass(obj, owner = null)))

    /**
     * [owner] (08-07): non-null only when [obj] is a NESTED companion (one of another object's own
     * [Scala3ObjectDef.nestedObjects]) — the outer's own [Scala3ClassDef.owner] the matching
     * [Scala3ObjectDef.nestedClasses] entry carries, threaded straight through by [moduleClass]'s own
     * `nested` recursion. A top-level object (every call before 08-07, and every [pickleObject] call still
     * today) passes `owner = null` and gets byte-identical output to before this parameter existed.
     */
    private fun moduleValue(
        obj: Scala3ObjectDef,
        owner: Scala3TypeRef?,
    ): ByteArray {
        val valueNameRef = names.utf8(obj.simpleName) // interned first, like every other declaration
        val moduleClassNameRef = moduleClassNameRef(obj)
        val moduleType = moduleClassTypeRef(obj, owner)
        val tpt =
            buffer {
                it.writeByte(TastyFormat.IDENTtpt())
                it.writeNat(moduleClassNameRef)
            } + moduleType
        // A nested companion has no simple dotted fullName (Scala3ObjectDef carries no owner field of its
        // own) -- build the source-level dotted spelling ("pkg.Root.Inner") from the SAME owner chain
        // ownerModuleTypeRef already walks, via Scala3TypeRef.dottedName. This is only the constructor's
        // OWN signature spelling in the name table (the `new Inner$()` initializer below), not a symbol
        // resolution path -- unlike moduleClassTypeRef/moduleValueTermRef, which genuinely must be
        // owner-qualified for scalac to resolve the member at all.
        val ctorResultDottedName = if (owner != null) Scala3TypeRef("", obj.simpleName, owner = owner).dottedName else obj.fullName
        val ctorRef =
            names.signedRef(
                names.utf8(CONSTRUCTOR_NAME),
                names.objectClass(names.qualified(ctorResultDottedName)),
            )
        val initializer = constructorApply(ctorRef, moduleType)
        return lengthFramed(
            TastyFormat.VALDEF(),
            buffer { it.writeNat(valueNameRef) } + tpt + initializer + moduleFlags(obj),
        )
    }

    /** See [moduleValue]'s KDoc for [owner]. */
    private fun moduleClass(
        obj: Scala3ObjectDef,
        owner: Scala3TypeRef?,
    ): Picked {
        val nameRef = moduleClassNameRef(obj)
        val parents =
            classParentApply(obj.classParent) +
                concat(obj.traitParents.map { identTpt(it, owner = null) })
        val selfDef =
            buffer {
                it.writeByte(TastyFormat.SELFDEF())
                it.writeNat(names.utf8(SELF_NAME))
                it.writeByte(TastyFormat.SINGLETONtpt())
            } + moduleValueTermRef(obj, owner)
        val constructor = moduleConstructor()
        // 08-07: one TYPEDEF/VALDEF/TYPEDEF$ triple per nested case class, in the order
        // ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS measured (TYPEDEF(Inner), VALDEF(Inner),
        // TYPEDEF(Inner$)). Recursion is free: pickleClass()/moduleValue()/moduleClass() already handle
        // everything a nested case class and its own companion need, because both are ordinary
        // Scala3ClassDef/Scala3ObjectDef values -- no new writer, no new node kind. cls.owner (Task 1's
        // invariant: every nestedClasses entry carries one) is threaded through as the nested companion's
        // OWN owner, so ITS moduleValue/moduleClass calls route through ownerReference too.
        val nested =
            obj.nestedClasses.flatMap { cls ->
                listOf(pickleClass(cls)) +
                    (
                        obj.nestedObjects.firstOrNull { it.simpleName == cls.simpleName }?.let {
                            listOf(plain(moduleValue(it, owner = cls.owner)), moduleClass(it, owner = cls.owner))
                        } ?: emptyList()
                    )
            }
        // DATAOBJ-01 (Phase 31): a `nestedObjects` entry with NO matching `nestedClasses` sibling is a
        // standalone nested singleton -- a Kotlin `object`/`data object` that is a sealed-hierarchy child
        // declared in its parent's class body (http4k's real `sealed class BodyMode { data object Memory }`
        // shape; see 31-NESTED-OBJECT-VERDICT.md). Emitted as a PLAIN module member of [obj] (`moduleFlags`
        // unchanged: `OBJECT`, never `CASE` -- the verdict's own measured decision), via the SAME
        // `moduleValue`/`moduleClass` pair the paired branch above already calls, owner-qualified against
        // [obj] itself -- the identical owner shape `cls.owner` carries for a paired nested case-class
        // companion (`Scala3TypeRef(obj.packageName, obj.simpleName)`, never a second owner-computation
        // path). Appended AFTER the paired entries so an object carrying both keeps the frozen 08-07
        // ordering, and an object with NO standalone entries pickles byte-identically to before this change.
        val pairedNestedObjectNames = obj.nestedClasses.map { it.simpleName }.toSet()
        val standaloneNestedObjects = obj.nestedObjects.filterNot { it.simpleName in pairedNestedObjectNames }
        val standaloneOwner = Scala3TypeRef(obj.packageName, obj.simpleName)
        val standaloneNested =
            standaloneNestedObjects.flatMap {
                listOf(plain(moduleValue(it, owner = standaloneOwner)), moduleClass(it, owner = standaloneOwner))
            }
        val members =
            obj.enumCases.map { plain(enumCaseValDef(it)) } +
                obj.methods.map { defDef(it, owner = null) } +
                obj.values.map { plain(valDef(it, owner = null)) } +
                obj.typeAliases.map { plain(typeAlias(it)) } +
                nested +
                standaloneNested
        val template =
            lengthFramedPicked(
                TastyFormat.TEMPLATE(),
                concatPicked(listOf(plain(parents), plain(selfDef), plain(constructor)) + members),
            )
        return lengthFramedPicked(
            TastyFormat.TYPEDEF(),
            concatPicked(listOf(plain(buffer { it.writeNat(nameRef) }), template, plain(moduleFlags(obj)))),
        )
    }

    /**
     * An enum case's companion `val`: a `VALDEF <name> <enum type> [CASE, STATIC, ENUM]` — deliberately NO
     * initializer. Real dotc writes `$new(<ordinal>, "<name>")` there; Phase 4 emits signatures only, and a
     * body-less `VALDEF` was measured accepted (03-03). The runtime value comes from the real forwarder
     * 04-09 generates into the enum's companion `.class`, not from TASTY.
     *
     * Flag order is the measured set (`EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS`, 04-01): `CASE`,
     * `STATIC`, `ENUM`.
     */
    private fun enumCaseValDef(case: Scala3EnumCase): ByteArray {
        val nameRef = names.utf8(case.name)
        return lengthFramed(
            TastyFormat.VALDEF(),
            buffer { it.writeNat(nameRef) } + typeRef(case.enumType, owner = null) + enumCaseFlags(),
        )
    }

    /** The measured enum-case VALDEF flag set (`EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS`, 04-01). */
    private fun enumCaseFlags(): ByteArray =
        buffer {
            it.writeByte(TastyFormat.CASE())
            it.writeByte(TastyFormat.STATIC())
            it.writeByte(TastyFormat.ENUM())
        }

    /**
     * A type alias member: a `TYPEDEF <name> <bare type>` — no `TEMPLATE`, which is what distinguishes a
     * type alias from a class/module `TYPEDEF`. 04-07 needs this to give a case-class companion its
     * `MirroredMonoType` alias to `scala.deriving.Mirror.Product`'s `MirroredMonoType`; 04-06 reuses it
     * verbatim for an enum companion's own `MirroredMonoType` alias to `scala.deriving.Mirror.Sum`'s.
     * [owner] is always `null` here because every [Scala3TypeAlias] target measured so far (04-01) is
     * either a package-rooted or owner-qualified [Scala3TypeRef], never a type-parameter reference.
     */
    private fun typeAlias(alias: Scala3TypeAlias): ByteArray {
        val nameRef = names.utf8(alias.name)
        return lengthFramed(
            TastyFormat.TYPEDEF(),
            buffer { it.writeNat(nameRef) } + typeRef(alias.target, owner = null),
        )
    }

    /** `OBJECT`, then `SYNTHETIC` for the `<File>$package` facade. Measured order (03-01 Shape 6). */
    private fun moduleFlags(obj: Scala3ObjectDef): ByteArray =
        buffer {
            it.writeByte(TastyFormat.OBJECT())
            if (obj.isSynthetic) it.writeByte(TastyFormat.SYNTHETIC())
        }

    /** A module class has no type parameters and no value parameters. */
    private fun moduleConstructor(): ByteArray =
        lengthFramed(
            TastyFormat.DEFDEF(),
            buffer { it.writeNat(names.utf8(CONSTRUCTOR_NAME)) } +
                buffer { it.writeByte(TastyFormat.EMPTYCLAUSE()) } +
                typeRef(Scala3TypeRef.UNIT, owner = null) +
                buffer { it.writeByte(TastyFormat.STABLE()) },
        )

    /** `Solo$` — an OBJECTCLASS name-table entry over the base name. */
    private fun moduleClassNameRef(obj: Scala3ObjectDef): Int = names.objectClass(names.utf8(obj.simpleName))

    /**
     * By-name replacement for dotc's `TYPEREFsymbol` reference to the module class.
     *
     * 08-07: [owner] non-null (a NESTED companion, e.g. `Inner$` inside `Root$`) routes through the SAME
     * [ownerReference] chain a nested-class reference uses ([typeRef]'s `ref.owner != null` branch),
     * instead of the package-rooted `TERMREFpkg` form — a package-rooted self-type on a member nested
     * inside another object's own TEMPLATE is exactly the shape that left `Root.Inner` unresolvable
     * (`value Inner is not a member of object Root`) before this fix.
     */
    private fun moduleClassTypeRef(
        obj: Scala3ObjectDef,
        owner: Scala3TypeRef?,
    ): ByteArray =
        buffer {
            it.writeByte(TastyFormat.TYPEREF())
            it.writeNat(moduleClassNameRef(obj))
        } + (
            if (owner != null) {
                ownerReference(owner)
            } else {
                buffer {
                    it.writeByte(TastyFormat.TERMREFpkg())
                    it.writeNat(names.qualified(obj.packageName))
                }
            }
        )

    /** By-name replacement for dotc's `TERMREFsymbol` reference to the module VALUE. See [moduleClassTypeRef]'s KDoc for [owner]. */
    private fun moduleValueTermRef(
        obj: Scala3ObjectDef,
        owner: Scala3TypeRef?,
    ): ByteArray =
        buffer {
            it.writeByte(TastyFormat.TERMREF())
            it.writeNat(names.utf8(obj.simpleName))
        } + (
            if (owner != null) {
                ownerReference(owner)
            } else {
                buffer {
                    it.writeByte(TastyFormat.TERMREFpkg())
                    it.writeNat(names.qualified(obj.packageName))
                }
            }
        )

    // ---- type parameters ----------------------------------------------------------------------

    /**
     * The hi-bound tree for a type parameter — a single `TYPEREF` when [Scala3TypeParam.upperBound] is the
     * only bound, or a left-nested `ANDtype` (tag 165) intersection `A & B [& C ...]` when
     * [Scala3TypeParam.additionalUpperBounds] is non-empty (BOUNDS-01, Phase 15).
     *
     * `ANDtype` is a NEW use site for Kettle (`grep -rn ANDtype kettle-tasty-emitter/src/main` was empty
     * before this plan). An EMPTY [Scala3TypeParam.additionalUpperBounds] returns the EXACT byte sequence
     * the single-bound path produced before this plan — structural byte-identity, not test-only — which is
     * what keeps every golden-byte / read-back guard green and unmoved.
     *
     * Shape measured by `15-ANDTYPE-VERDICT.md`: `andtype hi-position: other` /
     * `andtype nesting: left-associative`. Operands are written BARE (no `IDENTtpt` sugar), matching the
     * class-level `TYPEBOUNDS` native encoding and this file's established simplification for every other
     * bound; the readback acceptance test (`IntersectionBoundShapeAcceptanceTest`) confirms real scalac
     * unpickles a bare `ANDtype` in the `TYPEBOUNDStpt` slot too.
     */
    private fun upperBoundTree(
        param: Scala3TypeParam,
        owner: Scala3ClassDef?,
        semantic: Boolean = false,
    ): ByteArray =
        if (param.additionalUpperBounds.isEmpty()) {
            typeRef(param.upperBound, owner, semantic)
        } else {
            andType(listOf(param.upperBound) + param.additionalUpperBounds, owner, semantic)
        }

    /** Left-nested `ANDtype(ANDtype(A, B), C)` fold over [refs] (2+ elements), bare operands. */
    private fun andType(
        refs: List<Scala3TypeRef>,
        owner: Scala3ClassDef?,
        semantic: Boolean = false,
    ): ByteArray =
        refs.drop(1).fold(typeRef(refs.first(), owner, semantic)) { acc, r ->
            lengthFramed(TastyFormat.ANDtype(), acc + typeRef(r, owner, semantic))
        }

    /** [upperBoundTree]'s self-aware `Picked` counterpart for [selfAwareConstructorLevelTypeParam]. */
    private fun upperBoundTreePicked(
        param: Scala3TypeParam,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<String, String>,
    ): Picked =
        if (param.additionalUpperBounds.isEmpty()) {
            selfAwareTypeRef(param.upperBound, owner, methodTypeParamLabels)
        } else {
            andTypePicked(listOf(param.upperBound) + param.additionalUpperBounds, owner, methodTypeParamLabels)
        }

    /** [andType]'s `Picked` counterpart — routes each operand through [selfAwareTypeRef]. */
    private fun andTypePicked(
        refs: List<Scala3TypeRef>,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<String, String>,
    ): Picked =
        refs.drop(1).fold(selfAwareTypeRef(refs.first(), owner, methodTypeParamLabels)) { acc, r ->
            lengthFramedPicked(
                TastyFormat.ANDtype(),
                concatPicked(listOf(acc, selfAwareTypeRef(r, owner, methodTypeParamLabels))),
            )
        }

    /**
     * `TYPEPARAM name TYPEBOUNDS(lo, hi) PRIVATE LOCAL [COVARIANT|CONTRAVARIANT]`.
     *
     * **Intern order matters here.** The name must be interned BEFORE the bounds — the golden name-table
     * indices (03-03-PLAN.md `<ground_truth>`) intern the type parameter's own name first, then its lower
     * and upper bounds. Computing `bounds` as a `val` before the name buffer would intern the bounds
     * first and shift every later index; the name ref is captured into its own `val` up front so it is
     * guaranteed to intern first regardless of how the rest of this function is edited later.
     */
    private fun classLevelTypeParam(
        param: Scala3TypeParam,
        owner: Scala3ClassDef,
    ): ByteArray {
        val nameRef = names.utf8(param.name)
        val bounds =
            lengthFramed(
                TastyFormat.TYPEBOUNDS(),
                typeRef(param.lowerBound, owner, semantic = true) + upperBoundTree(param, owner, semantic = true),
            )
        val flags =
            buffer {
                it.writeByte(TastyFormat.PRIVATE())
                it.writeByte(TastyFormat.LOCAL())
                when (param.variance) {
                    Scala3Variance.COVARIANT -> it.writeByte(TastyFormat.COVARIANT())
                    Scala3Variance.CONTRAVARIANT -> it.writeByte(TastyFormat.CONTRAVARIANT())
                    Scala3Variance.INVARIANT -> Unit // invariance is the ABSENCE of a flag
                }
            }
        return lengthFramed(
            TastyFormat.TYPEPARAM(),
            buffer { it.writeNat(nameRef) } + bounds + flags,
        )
    }

    /**
     * `TYPEPARAM name TYPEBOUNDStpt(lo, hi)` — no flags, no variance.
     *
     * Same intern-order requirement as [classLevelTypeParam]: name before bounds.
     *
     * Phase 16 (GENINFER-02): [primaryConstructor] now calls [selfAwareConstructorLevelTypeParam] instead
     * of this plain, unaware writer (see [primaryConstructor]'s own KDoc), so this function has no
     * remaining call site — kept, `@Suppress`ed rather than deleted, per 16-02's verdict-table row 6
     * ("do NOT add `constructorLevelTypeParamLegacy`; leave `constructorLevelTypeParam` reachable
     * transitively; if the compiler flags it fully unused, inline it or `@Suppress` it"). Its body is
     * intentionally UNCHANGED.
     */
    @Suppress("unused")
    private fun constructorLevelTypeParam(param: Scala3TypeParam): ByteArray {
        val nameRef = names.utf8(param.name)
        val bounds =
            lengthFramed(
                TastyFormat.TYPEBOUNDStpt(),
                typeRef(param.lowerBound, owner = null) + upperBoundTree(param, owner = null),
            )
        return lengthFramed(
            TastyFormat.TYPEPARAM(),
            buffer { it.writeNat(nameRef) } + bounds,
        )
    }

    /**
     * [constructorLevelTypeParam], but aware that [param]'s own bound may reference ANOTHER of the SAME
     * DEFDEF's type parameters — real Arrow source does exactly this (`arrow.atomic.Atomic.update`'s
     * `<V, U: V, R>`, found by 08-06 Task 5's full downstream gate against the real vendored subset): `U`'s
     * upper bound is bare `V`, which needs the SAME [selfReference] address-patch machinery a receiver/
     * parameter/return-type self-reference already uses (`selfAwareTpt`/[defDef]'s own KDoc) — a class
     * type parameter's bound has a nameable owner-qualified path ([typeRef]'s existing `owner` chain), but
     * a METHOD type parameter's bound, like a method type parameter's own USE, has none. Used by both
     * [defDef] and [primaryConstructor].
     *
     * Phase 37 (LENS-01): [owner] threads the REAL enclosing [Scala3ClassDef] so a bound naming an
     * ENCLOSING class's own type parameter (http4k's `class LensInjector<IN, OUT> { fun <R : OUT>
     * invoke(...) }`) resolves through [typeRef]'s pre-existing `TYPEREF -> THIS -> TYPEREF <owner>` writer
     * instead of throwing, rather than always being written with `owner = null` as before this plan.
     * [defDef] passes its own real `owner`; [primaryConstructor] DELIBERATELY passes `owner = null` — see
     * [primaryConstructor]'s own call site for the rationale.
     * Bounds are written UNWRAPPED (no [identTpt] sugar), matching [constructorLevelTypeParam]'s own
     * established simplification for every other bound.
     */
    private fun selfAwareConstructorLevelTypeParam(
        param: Scala3TypeParam,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<String, String>,
    ): Picked {
        val bounds =
            lengthFramedPicked(
                TastyFormat.TYPEBOUNDStpt(),
                concatPicked(
                    listOf(
                        selfAwareTypeRef(param.lowerBound, owner, methodTypeParamLabels),
                        upperBoundTreePicked(param, owner, methodTypeParamLabels),
                    ),
                ),
            )
        return lengthFramedPicked(
            TastyFormat.TYPEPARAM(),
            concatPicked(listOf(plain(buffer { it.writeNat(names.utf8(param.name)) }), bounds)),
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
    private fun tpt(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
    ): ByteArray = if (ref.isTypeParamRef) identTpt(ref, owner) else typeRef(ref, owner)

    private fun identTpt(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
    ): ByteArray =
        buffer {
            it.writeByte(TastyFormat.IDENTtpt())
            it.writeNat(names.utf8(ref.simpleName))
        } + typeRef(ref, owner, semantic = true)

    private fun typeRef(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        semantic: Boolean = false,
    ): ByteArray {
        requireSupportedReference(ref)
        if (ref.isApplied) return appliedType(ref, owner, semantic)
        val refOwner = ref.owner
        if (refOwner != null) {
            return buffer {
                it.writeByte(TastyFormat.TYPEREF())
                it.writeNat(names.utf8(ref.simpleName))
            } + ownerReference(refOwner)
        }
        if (!ref.isTypeParamRef) {
            return buffer {
                it.writeByte(TastyFormat.TYPEREF())
                it.writeNat(names.utf8(ref.simpleName))
                it.writeByte(TastyFormat.TERMREFpkg())
                it.writeNat(names.qualified(ref.packageName))
            }
        }
        val enclosing =
            requireNotNull(owner) {
                "type-parameter reference '${ref.simpleName}' has no enclosing class to qualify it"
            }
        // 08-07: the enclosing qualifier is no longer hardcoded to a package-rooted TYPEREF/TERMREFpkg
        // pair -- a NESTED enclosing class (Either.Left) has no top-level arrow.core.Left to qualify
        // against. Routed through the EXISTING typeRef()/ownerReference() writers instead: for a top-level
        // enclosing class this produces byte-IDENTICAL output to the old hardcoded form (proven by
        // GOLDEN_BOX_ASTS staying unchanged); for a nested enclosing class it produces
        // `TYPEREF A -> THIS -> TYPEREF Left -> THIS -> TYPEREF Either$ -> TERMREFpkg arrow.core`, using
        // only tags already written elsewhere in this file (see the <interfaces> note this implements).
        val enclosingRef =
            if (enclosing.owner != null) {
                Scala3TypeRef("", enclosing.simpleName, owner = enclosing.owner)
            } else {
                Scala3TypeRef(enclosing.packageName, enclosing.simpleName)
            }
        return buffer {
            it.writeByte(TastyFormat.TYPEREF())
            it.writeNat(names.utf8(ref.simpleName))
        } + buffer { it.writeByte(TastyFormat.THIS()) } + typeRef(enclosingRef, owner = null)
    }

    /**
     * `APPLIEDtpt(tycon, arg*)` / `APPLIEDtype(tycon, arg*)` — an applied generic type such as
     * `scala.Array[Color]`. Tag measured by 04-01 (`EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`) as the
     * tag a *declared* result type uses.
     *
     * A1FIX-01 (Phase 34.1): this distinction IS one this pickler's writer needs to make, contrary to what
     * this KDoc previously claimed. Real dotc reads a type child through one of TWO readers depending on
     * the surrounding TASTY grammar production, never based on whether the reference happens to be
     * applied: `readTpt()`/`readTree()` (the tree reader) has an explicit `case APPLIEDtpt` (162) and is
     * used for genuine tree positions; `readType()` (the semantic reader) has a case for `APPLIEDtype`
     * (161) and NO case for 162 at all, and is used for a handful of positions always resolved as a
     * computed Type — an `IDENTtpt` node's own trailing type, a class-level (non-`tpt`) `TYPEBOUNDS`'s
     * lo/hi, and (transitively, through [selfAwareApplied]) a primary-constructor value parameter's
     * applied type. [semantic] threads the caller's own knowledge of which reader position it is writing
     * into all the way down to this tag selection, and recurses into the type constructor AND every type
     * argument so a nested applied argument (`Map<String, List<Int>>`) gets the correct tag at every level.
     */
    private fun appliedType(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        semantic: Boolean = false,
    ): ByteArray {
        val head = ref.copy(typeArguments = emptyList())
        val tag = if (semantic) SEMANTIC_APPLIED_TYPE_TAG else APPLIED_TYPE_TAG
        return lengthFramed(
            tag,
            typeRef(head, owner, semantic) + concat(ref.typeArguments.map { typeRef(it, owner, semantic) }),
        )
    }

    /**
     * The `THIS(TYPEREF <owner>$ -> <owner's own qualifier>)` prefix for an owner-qualified reference such
     * as `scala.deriving.Mirror.Product`. Measured (04-01, `EnumGroundTruthTest`'s `Mirror.Sum` KDoc):
     * `TYPEREF Sum -> THIS -> TYPEREF Mirror$ -> TERMREFpkg scala.deriving`. Recurses through
     * [ownerModuleTypeRef] so an arbitrarily deep owner chain works, not just depth 1.
     */
    private fun ownerReference(owner: Scala3TypeRef): ByteArray = buffer { it.writeByte(TastyFormat.THIS()) } + ownerModuleTypeRef(owner)

    /**
     * `TYPEREF <owner>$ -> (TERMREFpkg <pkg> | THIS(...))` — the owner's own module-class reference,
     * package-qualified if it is itself top-level, or recursively owner-qualified if it is nested.
     *
     * 08-07: every [Scala3TypeRef.owner] this pickler ever sees denotes an OBJECT (a Kotlin nested class is
     * modelled as a companion-object member — see `Scala3Tree.kt`'s Phase 8 KDoc paragraph and
     * `Scala3ObjectDef.nestedClasses`), so this function's OBJECTCLASS `<name>$` name-table form is the
     * only shape ever needed here; no "owner is an object" discriminator flag was added anywhere.
     * `ArrowShapeGroundTruthTest.NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME = false` measured that a CLASS
     * owner does NOT reuse this shape — which is precisely why 08-07 never routes a class owner through
     * here, rather than adding a flag to branch on it.
     */
    private fun ownerModuleTypeRef(owner: Scala3TypeRef): ByteArray {
        val moduleNameRef = names.objectClass(names.utf8(owner.simpleName))
        val ownerOfOwner = owner.owner
        val qualifier =
            if (ownerOfOwner != null) {
                buffer { it.writeByte(TastyFormat.THIS()) } + ownerModuleTypeRef(ownerOfOwner)
            } else {
                buffer {
                    it.writeByte(TastyFormat.TERMREFpkg())
                    it.writeNat(names.qualified(owner.packageName))
                }
            }
        return buffer {
            it.writeByte(TastyFormat.TYPEREF())
            it.writeNat(moduleNameRef)
        } + qualifier
    }

    /**
     * Applied types are legal (see [appliedType]); only an applied *type-parameter* reference has no
     * measured TASTY form and stays unsupported (higher-kinded types are out of scope for Phase 4).
     */
    private fun requireSupportedReference(ref: Scala3TypeRef) {
        require(!(ref.isTypeParamRef && ref.typeArguments.isNotEmpty())) {
            "applied type-parameter reference '$ref' has no measured TASTY form; higher-kinded types are out " +
                "of scope for Phase 4"
        }
    }

    // ---- method-owned type-parameter self-reference (08-06) --------------------------------------
    //
    // See defDef()'s own KDoc for why this exists. Everything below is used ONLY by defDef() and is
    // fully resolved before it returns a plain ByteArray -- no other function in this file, and no
    // caller of defDef(), ever sees a Picked or a Patch.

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
        val patches: List<Patch> = emptyList(),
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
        for (part in parts) {
            byteParts += part.bytes
            part.patches.forEach { patches += Patch(it.placeholderOffset + offset, it.targetLabel) }
            part.labels.forEach { (label, at) -> labels[label] = at + offset }
            offset += part.bytes.size
        }
        return Picked(concat(byteParts), patches, labels)
    }

    /** [lengthFramed], but shifting [content]'s patches/labels by the prepended tag+length prefix width. */
    private fun lengthFramedPicked(
        tag: Int,
        content: Picked,
    ): Picked {
        val prefix = buffer { it.writeByte(tag); it.writeNat(content.bytes.size) }
        return concatPicked(listOf(plain(prefix), content))
    }

    /** [TastyBuffer.AddrWidth]-sized zero placeholder — the space [resolvePatches] later fills in. */
    private fun addrPlaceholder(): ByteArray = ByteArray(TastyBuffer.AddrWidth())

    /**
     * Physically writes every patch's target address into [picked]'s own bytes, using [TastyBuffer.putNat]
     * — real dotc's OWN fixed-width address-patching primitive (the same one [TastyBuffer.fillAddr] calls),
     * guaranteeing a byte-identical address encoding to what a real Scala 3 compiler itself would write.
     * A [Picked] with no patches (the overwhelmingly common case — no method declares its own type
     * parameters) returns [Picked.bytes] untouched, with no [TastyBuffer] allocation at all.
     */
    private fun resolvePatches(picked: Picked): ByteArray {
        if (picked.patches.isEmpty()) return picked.bytes
        val buf = TastyBuffer(picked.bytes.size)
        buf.writeBytes(picked.bytes, picked.bytes.size)
        picked.patches.forEach { patch ->
            val target =
                requireNotNull(picked.labels[patch.targetLabel]) {
                    "no label '${patch.targetLabel}' for a method-type-parameter self-reference patch"
                }
            buf.putNat(patch.placeholderOffset, target, TastyBuffer.AddrWidth())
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
        methodTypeParamLabels: Map<String, String>,
    ): Picked {
        if (ref.isTypeParamRef) methodTypeParamLabels[ref.simpleName]?.let { label -> return selfReference(ref, label, wrapInIdentTpt = true) }
        if (ref.isApplied) return selfAwareApplied(ref, owner, methodTypeParamLabels)
        return plain(tpt(ref, owner))
    }

    /**
     * [selfAwareTpt]'s primary-constructor-only counterpart. [primaryConstructor]'s own value-parameter
     * PARAM type has always used [identTpt] UNCONDITIONALLY (matching real scalac's own measured, "surprising"
     * primary-constructor idiosyncrasy — `CaseClassGroundTruthTest`'s "case class constructor parameters are
     * PARAM children of the primary constructor DEFDEF" test: "the primary constructor's own PARAM nodes
     * type themselves via IDENTtpt (an... unconditional wrap, even for a plain `Int`)"), unlike [selfAwareTpt]
     * (used by [defDef]'s ordinary method params), which only wraps [identTpt] when [ref] is itself a
     * type-param reference — [tpt]'s own conditional rule. Reusing [selfAwareTpt] verbatim for
     * [primaryConstructor] would silently DROP that unconditional wrap for every NON-type-param-typed
     * constructor value parameter (`class Circle(val radius: Double)`, `class Plain(val n: Int)`) — a real
     * byte-shape regression from before GENINFER-02, caught by re-deriving [GOLDEN_GENERIC_CTOR_ASTS]'s own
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
        ctorTypeParamLabels: Map<String, String>,
    ): Picked {
        if (ref.isTypeParamRef) {
            ctorTypeParamLabels[ref.simpleName]?.let { label -> return selfReference(ref, label, wrapInIdentTpt = true) }
        }
        if (ref.isApplied) {
            val identPrefix =
                plain(
                    buffer {
                        it.writeByte(TastyFormat.IDENTtpt())
                        it.writeNat(names.utf8(ref.simpleName))
                    },
                )
            return concatPicked(listOf(identPrefix, selfAwareApplied(ref, owner, ctorTypeParamLabels, semantic = true)))
        }
        return plain(identTpt(ref, owner))
    }

    /**
     * [selfAwareTpt]'s nested-argument-position counterpart, mirroring [typeRef] vs [tpt]'s own split: a
     * nested applied-type argument never gets the [identTpt] sugar wrapper (04-01's established
     * simplification — "constructor parameter types stay TYPEREF, not IDENTtpt" — extended here to any
     * nested argument position), self-referencing or not.
     */
    private fun selfAwareTypeRef(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<String, String>,
        semantic: Boolean = false,
    ): Picked {
        if (ref.isTypeParamRef) methodTypeParamLabels[ref.simpleName]?.let { label -> return selfReference(ref, label, wrapInIdentTpt = false) }
        if (ref.isApplied) return selfAwareApplied(ref, owner, methodTypeParamLabels, semantic)
        return plain(typeRef(ref, owner, semantic))
    }

    /** [appliedType], but recursing through [selfAwareTypeRef] so a self-referencing argument (`Box[A]`) resolves too. */
    private fun selfAwareApplied(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
        methodTypeParamLabels: Map<String, String>,
        semantic: Boolean = false,
    ): Picked {
        requireSupportedReference(ref)
        val head = ref.copy(typeArguments = emptyList())
        val inner =
            concatPicked(
                listOf(selfAwareTypeRef(head, owner, methodTypeParamLabels, semantic)) +
                    ref.typeArguments.map { selfAwareTypeRef(it, owner, methodTypeParamLabels, semantic) },
            )
        val tag = if (semantic) SEMANTIC_APPLIED_TYPE_TAG else APPLIED_TYPE_TAG
        return lengthFramedPicked(tag, inner)
    }

    /**
     * The measured shape (08-06, a real-scalac 3.3.8 ground-truth spike over `identity[A](a: A): A` — see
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
        val identPrefix =
            if (wrapInIdentTpt) {
                buffer {
                    it.writeByte(TastyFormat.IDENTtpt())
                    it.writeNat(names.utf8(ref.simpleName))
                }
            } else {
                ByteArray(0)
            }
        val refTag = buffer { it.writeByte(TastyFormat.TYPEREFdirect()) }
        val placeholderOffset = identPrefix.size + refTag.size
        val bytes = identPrefix + refTag + addrPlaceholder()
        return Picked(bytes, patches = listOf(Patch(placeholderOffset, label)))
    }

    // ---- buffer plumbing (same idiom as Phase 2's ClassPickler) --------------------------------

    private fun concat(parts: List<ByteArray>): ByteArray {
        if (parts.isEmpty()) return ByteArray(0)
        val out = ByteArray(parts.sumOf { it.size })
        var offset = 0
        parts.forEach {
            it.copyInto(out, offset)
            offset += it.size
        }
        return out
    }

    private fun lengthFramed(
        tag: Int,
        content: ByteArray,
    ): ByteArray =
        buffer {
            it.writeByte(tag)
            it.writeNat(content.size)
            it.writeBytes(content, content.size)
        }

    private inline fun buffer(write: (TastyBuffer) -> Unit): ByteArray {
        val buf = TastyBuffer(64)
        write(buf)
        return buf.bytes().copyOf(buf.length())
    }

    private companion object {
        const val CONSTRUCTOR_NAME = "<init>"
        const val SELF_NAME = "_"

        /**
         * TASTY `APPLIEDtpt` — the tag a *declared* applied-generic type uses (`scala.Array[Color]`'s own
         * result-type annotation), measured by 04-01 as `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`.
         * `TastyFormat` has no accessor usable from a `const val` (it is a Scala method, not a Java static
         * final field), so the literal is hardcoded here exactly as `ENUM_VALUES_APPLIED_TAG` is.
         */
        const val APPLIED_TYPE_TAG: Int = 162 // TastyFormat.APPLIEDtpt()

        /**
         * TASTY `APPLIEDtype` — the SEMANTIC-reader tag for an applied generic type, used at exactly the
         * three positions real dotc reads through `readType()` rather than `readTpt()`/`readTree()` (see
         * the class KDoc's A1FIX-01 paragraph and [appliedType]'s own KDoc). `readType()` has a case for
         * this tag and NO case for [APPLIED_TYPE_TAG] at all — writing 162 at one of these three positions
         * crashes real scalac with `scala.MatchError: 162 (of class java.lang.Integer)` while unpickling.
         */
        const val SEMANTIC_APPLIED_TYPE_TAG: Int = 161 // TastyFormat.APPLIEDtype()
    }
}
