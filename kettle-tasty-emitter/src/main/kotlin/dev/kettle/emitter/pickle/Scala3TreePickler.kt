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
 * tasty-query 1.8.0, which keeps the pickler free of all address bookkeeping.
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
 */
class Scala3TreePickler(
    private val names: NameTableWriter,
) {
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
        val classPart = unit.classDef?.let { pickleClass(it) } ?: ByteArray(0)
        val objectPart = unit.objectDef?.let { pickleObject(it) } ?: ByteArray(0)
        return lengthFramed(TastyFormat.PACKAGE(), prefix + classPart + objectPart)
    }

    // ---- declarations -------------------------------------------------------------------------

    private fun pickleClass(cls: Scala3ClassDef): ByteArray {
        val nameRef = names.utf8(cls.simpleName)
        // Evaluated top to bottom on purpose, matching the measured TEMPLATE child order
        // (CaseClassGroundTruthTest, 04-01): case-accessor PARAMs precede the parents, which precede the
        // primary constructor DEFDEF, which precedes the remaining members.
        val typeParams = cls.typeParams.map { classLevelTypeParam(it, cls) }
        val caseAccessors = cls.caseAccessors.map { caseAccessor(it, cls) }
        val parents = pickleParents(cls)
        val constructor = primaryConstructor(cls)
        val members = cls.methods.map { defDef(it, cls) } + cls.values.map { valDef(it, cls) }

        val template =
            lengthFramed(
                TastyFormat.TEMPLATE(),
                concat(typeParams) + concat(caseAccessors) + parents + constructor + concat(members),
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
        return lengthFramed(TastyFormat.TYPEDEF(), buffer { it.writeNat(nameRef) } + template + flags + annotations)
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
        return classParentApply(classParent) + concat(cls.traitParents.map { identTpt(it, cls) })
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

    /** The class-half parent constructor call. Unchanged intern order: ctor name first, then the type. */
    private fun classParentApply(parent: Scala3TypeRef): ByteArray {
        requireSupportedReference(parent)
        val ctorRef = names.signedRef(names.utf8(CONSTRUCTOR_NAME), names.qualified(parent.dottedName))
        return constructorApply(ctorRef, typeRef(parent, owner = null))
    }

    /**
     * `EMPTYCLAUSE` when there are no constructor value parameters; otherwise one `PARAM` per
     * [Scala3ClassDef.ctorParams], in order. Measured (04-01, `CaseClassGroundTruthTest`) accepted shape
     * for `case class Point(x: Int, y: Int)`'s `<init>`. [owner] is passed to each parameter's `tpt` so a
     * generic case class's `Box[A](value: A)` resolves `A` through the existing type-parameter path.
     */
    private fun primaryConstructor(cls: Scala3ClassDef): ByteArray {
        val nameRef = names.utf8(CONSTRUCTOR_NAME)
        val typeParams = concat(cls.typeParams.map { constructorLevelTypeParam(it) })
        val clause =
            if (cls.ctorParams.isEmpty()) {
                buffer { it.writeByte(TastyFormat.EMPTYCLAUSE()) }
            } else {
                concat(
                    cls.ctorParams.map { param ->
                        lengthFramed(
                            TastyFormat.PARAM(),
                            // Measured (CaseClassGroundTruthTest, 04-01): the primary constructor's own
                            // PARAM types itself via IDENTtpt (name-only), unlike the already-resolved
                            // case-accessor PARAM (typeRef/TYPEREF) — the two param lists are pickled
                            // differently even though they describe the same field.
                            buffer { it.writeNat(names.utf8(param.name)) } + identTpt(param.type, cls),
                        )
                    },
                )
            }
        val content =
            buffer { it.writeNat(nameRef) } + typeParams + clause +
                typeRef(Scala3TypeRef.UNIT, owner = null) +
                buffer { it.writeByte(TastyFormat.STABLE()) }
        return lengthFramed(TastyFormat.DEFDEF(), content)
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
     * A method: `DEFDEF <name> <typeParams> [<receiverParam>] [SPLITCLAUSE] (<params> | EMPTYCLAUSE |
     * nothing) <returnType> [EXTENSION]`.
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
     */
    private fun defDef(
        def: Scala3DefDef,
        owner: Scala3ClassDef?,
    ): ByteArray {
        // Evaluated top to bottom on purpose: the receiver's name (if any) must intern BEFORE the own
        // parameters' names, exactly matching real scalac's own clause order (03-03 fixed a past
        // intern-order defect from this exact mistake — reordering these `val`s silently shifts every
        // later name-table index with no compile-time signal).
        val receiverClause =
            def.receiverParam?.let { rp ->
                lengthFramed(
                    TastyFormat.PARAM(),
                    buffer { it.writeNat(names.utf8(rp.name)) } + tpt(rp.type, owner),
                )
            } ?: ByteArray(0)

        val splitClause =
            if (def.receiverParam != null && def.params.isNotEmpty()) {
                buffer { it.writeByte(TastyFormat.SPLITCLAUSE()) }
            } else {
                ByteArray(0)
            }

        val clause =
            when {
                def.params.isNotEmpty() -> {
                    concat(
                        def.params.map { param ->
                            lengthFramed(
                                TastyFormat.PARAM(),
                                buffer { it.writeNat(names.utf8(param.name)) } + tpt(param.type, owner),
                            )
                        },
                    )
                }

                def.hasParamClause -> {
                    buffer { it.writeByte(TastyFormat.EMPTYCLAUSE()) }
                }

                else -> {
                    ByteArray(0)
                }
            }

        val flags =
            buffer {
                if (def.isExtension) it.writeByte(TastyFormat.EXTENSION())
            }

        val content =
            buffer { it.writeNat(names.utf8(def.name)) } +
                concat(def.typeParams.map { constructorLevelTypeParam(it) }) +
                receiverClause +
                splitClause +
                clause +
                tpt(def.returnType, owner) +
                flags
        return lengthFramed(TastyFormat.DEFDEF(), content)
    }

    private fun valDef(
        value: Scala3ValDef,
        owner: Scala3ClassDef?,
    ): ByteArray =
        lengthFramed(
            TastyFormat.VALDEF(),
            buffer { it.writeNat(names.utf8(value.name)) } + tpt(value.type, owner),
        )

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
    private fun pickleObject(obj: Scala3ObjectDef): ByteArray = moduleValue(obj) + moduleClass(obj)

    private fun moduleValue(obj: Scala3ObjectDef): ByteArray {
        val valueNameRef = names.utf8(obj.simpleName) // interned first, like every other declaration
        val moduleClassNameRef = moduleClassNameRef(obj)
        val moduleType = moduleClassTypeRef(obj)
        val tpt =
            buffer {
                it.writeByte(TastyFormat.IDENTtpt())
                it.writeNat(moduleClassNameRef)
            } + moduleType
        val ctorRef =
            names.signedRef(
                names.utf8(CONSTRUCTOR_NAME),
                names.objectClass(names.qualified(obj.fullName)),
            )
        val initializer = constructorApply(ctorRef, moduleType)
        return lengthFramed(
            TastyFormat.VALDEF(),
            buffer { it.writeNat(valueNameRef) } + tpt + initializer + moduleFlags(obj),
        )
    }

    private fun moduleClass(obj: Scala3ObjectDef): ByteArray {
        val nameRef = moduleClassNameRef(obj)
        val parents =
            classParentApply(obj.classParent) +
                concat(obj.traitParents.map { identTpt(it, owner = null) })
        val selfDef =
            buffer {
                it.writeByte(TastyFormat.SELFDEF())
                it.writeNat(names.utf8(SELF_NAME))
                it.writeByte(TastyFormat.SINGLETONtpt())
            } + moduleValueTermRef(obj)
        val constructor = moduleConstructor()
        val members =
            obj.enumCases.map { enumCaseValDef(it) } +
                obj.methods.map { defDef(it, owner = null) } +
                obj.values.map { valDef(it, owner = null) } +
                obj.typeAliases.map { typeAlias(it) }
        val template =
            lengthFramed(
                TastyFormat.TEMPLATE(),
                parents + selfDef + constructor + concat(members),
            )
        return lengthFramed(
            TastyFormat.TYPEDEF(),
            buffer { it.writeNat(nameRef) } + template + moduleFlags(obj),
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

    /** By-name replacement for dotc's `TYPEREFsymbol` reference to the module class. */
    private fun moduleClassTypeRef(obj: Scala3ObjectDef): ByteArray =
        buffer {
            it.writeByte(TastyFormat.TYPEREF())
            it.writeNat(moduleClassNameRef(obj))
            it.writeByte(TastyFormat.TERMREFpkg())
            it.writeNat(names.qualified(obj.packageName))
        }

    /** By-name replacement for dotc's `TERMREFsymbol` reference to the module VALUE. */
    private fun moduleValueTermRef(obj: Scala3ObjectDef): ByteArray =
        buffer {
            it.writeByte(TastyFormat.TERMREF())
            it.writeNat(names.utf8(obj.simpleName))
            it.writeByte(TastyFormat.TERMREFpkg())
            it.writeNat(names.qualified(obj.packageName))
        }

    // ---- type parameters ----------------------------------------------------------------------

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
                typeRef(param.lowerBound, owner) + typeRef(param.upperBound, owner),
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
     * `TYPEPARAM name TYPEBOUNDStpt(lo, hi)` — no flags, no variance. Used by constructors and methods.
     *
     * Same intern-order requirement as [classLevelTypeParam]: name before bounds.
     */
    private fun constructorLevelTypeParam(param: Scala3TypeParam): ByteArray {
        val nameRef = names.utf8(param.name)
        val bounds =
            lengthFramed(
                TastyFormat.TYPEBOUNDStpt(),
                typeRef(param.lowerBound, owner = null) + typeRef(param.upperBound, owner = null),
            )
        return lengthFramed(
            TastyFormat.TYPEPARAM(),
            buffer { it.writeNat(nameRef) } + bounds,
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
        } + typeRef(ref, owner)

    private fun typeRef(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
    ): ByteArray {
        requireSupportedReference(ref)
        if (ref.isApplied) return appliedType(ref, owner)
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
        return buffer {
            it.writeByte(TastyFormat.TYPEREF())
            it.writeNat(names.utf8(ref.simpleName))
            it.writeByte(TastyFormat.THIS())
            it.writeByte(TastyFormat.TYPEREF())
            it.writeNat(names.utf8(enclosing.simpleName))
            it.writeByte(TastyFormat.TERMREFpkg())
            it.writeNat(names.qualified(enclosing.packageName))
        }
    }

    /**
     * `APPLIEDtpt(tycon, arg*)` — an applied generic type such as `scala.Array[Color]`. Tag measured by
     * 04-01 (`EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`) as the tag a *declared* result type uses (as
     * opposed to `APPLIEDtype`, which real scalac reserves for an already-resolved field's own type — not
     * a distinction this pickler's tree-position-only writer needs to make).
     */
    private fun appliedType(
        ref: Scala3TypeRef,
        owner: Scala3ClassDef?,
    ): ByteArray {
        val head = ref.copy(typeArguments = emptyList())
        return lengthFramed(
            APPLIED_TYPE_TAG,
            typeRef(head, owner) + concat(ref.typeArguments.map { typeRef(it, owner) }),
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
    }
}
