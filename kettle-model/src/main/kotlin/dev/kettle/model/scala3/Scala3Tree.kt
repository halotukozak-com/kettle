package dev.kettle.model.scala3

// DEFARG-03, aux ctor route: methods-list (14-DEFARG-VERDICT.md)

/**
 * The Scala 3 shape Kettle intends to emit, in target terms rather than Kotlin terms.
 *
 * `kettle-mapper` produces this from `dev.kettle.model.intermediate`; `kettle-tasty-emitter` pickles it.
 * Like its sibling, this file has zero compiler/Scala dependencies (INFRA-04) — it knows the SHAPE of
 * Scala 3 declarations, never the TASTY tag numbers that encode them.
 *
 * Each type maps to a measured node sequence recorded in 03-01-PLAN.md `<measured_facts>`.
 *
 * Phase 4 (04-02) adds the case-class shape ([Scala3ClassDef.isCase]/[Scala3ClassDef.ctorParams]/
 * [Scala3ClassDef.caseAccessors]) and the enum shape ([Scala3ClassDef.isEnum]/[Scala3ClassDef.isSealed]/
 * [Scala3ObjectDef.enumCases]), all additive. Decision A (04-02-PLAN.md): every Kotlin enum entry becomes
 * a Scala 3 "simple case" — a `val` in the companion — never a nested case class, because Kotlin compiles
 * an enum to one JVM class with static fields; a class-case shape would make `case Color.Red =>` compile
 * to an always-false `isInstanceOf` test against Kotlin's real bytecode. Phase 6 (06-02) adds
 * [Scala3DefDef.receiverParam] — parameter clause 1 of a Scala 3 extension method — as a pure additive,
 * defaulted field, following the same evolution.
 *
 * Phase 8 (08-07) adds [Scala3ObjectDef.nestedClasses]/[Scala3ObjectDef.nestedObjects] and
 * [Scala3ClassDef.owner] so a Kotlin class nested inside another class's body (Arrow's `Either.Left`,
 * `Ior.Both`) is representable at all. 08-03-SUMMARY.md measured that a cross-file reference to a
 * class-BODY-nested type needs a `SELECTtpt` type-projection shape Kettle's pickler has never written and
 * only partially measured — so 08-07 does NOT nest a `Scala3ClassDef` inside another `Scala3ClassDef`'s own
 * members. Instead, a nested (non-`inner`) Kotlin class is modelled as a member of the outer class's
 * COMPANION OBJECT ([Scala3ObjectDef.nestedClasses]), the semantically correct translation of a Kotlin
 * static nested class, which lets EVERY reference to it reuse the already-proven
 * `TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg <pkg>` chain ([Scala3TypeRef.owner],
 * `Scala3TreePickler.ownerReference`/`ownerModuleTypeRef`) instead of a never-measured type projection. No
 * "owner is an object" discriminator flag is added anywhere: under this model every owner IS an object, so the
 * existing OBJECTCLASS-name form is the only shape ever needed — 08-03 measured
 * `NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME = false` for a CLASS owner, which is precisely why a class owner
 * is never used.
 */

/** Scala 3 declaration-site variance. Encoded as a COVARIANT/CONTRAVARIANT flag, or no flag at all. */
enum class Scala3Variance { INVARIANT, COVARIANT, CONTRAVARIANT }

/**
 * A reference to a type by name — the `TYPEREF <simple> -> TERMREFpkg <package>` pair.
 *
 * [isTypeParamRef] marks a reference to an enclosing declaration's type parameter, which pickles as an
 * `IDENTtpt` naming the parameter rather than a package-rooted `TYPEREF`.
 *
 * [owner] (04-02) marks an owner-qualified nested reference such as `scala.deriving.Mirror.Product` —
 * a member type of another type rather than a top-level, package-rooted type. A nested ref carries an
 * EMPTY [packageName] (the owner supplies the qualification) and a non-null [owner]; it is mutually
 * exclusive with [isTypeParamRef].
 */
data class Scala3TypeRef(
    val packageName: String,
    val simpleName: String,
    val typeArguments: List<Scala3TypeRef> = emptyList(),
    val isTypeParamRef: Boolean = false,
    val owner: Scala3TypeRef? = null,
) {
    init {
        require(simpleName.isNotBlank()) { "Scala3TypeRef needs a simple name" }
        require(!(isTypeParamRef && owner != null)) {
            "a type-parameter ref cannot be owner-qualified; got $simpleName under ${owner?.dottedName}"
        }
        require(packageName.isEmpty() == (isTypeParamRef || owner != null)) {
            "a named top-level type needs a package, and a type-parameter ref or an owner-qualified type must " +
                "have none; got packageName='$packageName', isTypeParamRef=$isTypeParamRef, owner=${owner?.dottedName}"
        }
    }

    val dottedName: String
        get() =
            owner?.let { "${it.dottedName}.$simpleName" }
                ?: (if (packageName.isEmpty()) simpleName else "$packageName.$simpleName")

    /** True when this ref is owner-qualified — a member type of another type, not a top-level type. */
    val isNested: Boolean get() = owner != null

    /** True when this ref carries type arguments, e.g. `Array[Color]`. */
    val isApplied: Boolean get() = typeArguments.isNotEmpty()

    override fun toString(): String = dottedName + if (typeArguments.isEmpty()) "" else typeArguments.joinToString(", ", "[", "]")

    companion object {
        val NOTHING: Scala3TypeRef = Scala3TypeRef("scala", "Nothing")
        val ANY: Scala3TypeRef = Scala3TypeRef("scala", "Any")
        val UNIT: Scala3TypeRef = Scala3TypeRef("scala", "Unit")
        val OBJECT: Scala3TypeRef = Scala3TypeRef("java.lang", "Object")
        val INT: Scala3TypeRef = Scala3TypeRef("scala", "Int")
        val BOOLEAN: Scala3TypeRef = Scala3TypeRef("scala", "Boolean")
        val STRING: Scala3TypeRef = Scala3TypeRef("java.lang", "String")
        val PRODUCT: Scala3TypeRef = Scala3TypeRef("scala", "Product")

        /**
         * [SERIALIZABLE]'s package defaults to `scala.Serializable` — the standard measured shape.
         * 04-01-SUMMARY.md, which independently measures a real case class's SERIALIZABLE_PARENT_DOTTED_NAME,
         * had not yet run when this plan executed; if a later plan's measurement disagrees, update this
         * constant to match ground truth rather than the assumption recorded here.
         */
        val SERIALIZABLE: Scala3TypeRef = Scala3TypeRef("scala", "Serializable")
        val REFLECT_ENUM: Scala3TypeRef = Scala3TypeRef("scala.reflect", "Enum")
        val MIRROR: Scala3TypeRef = Scala3TypeRef("scala.deriving", "Mirror")
        val MIRROR_PRODUCT: Scala3TypeRef = Scala3TypeRef("", "Product", owner = MIRROR)
        val MIRROR_SUM: Scala3TypeRef = Scala3TypeRef("", "Sum", owner = MIRROR)
        val CHILD_ANNOTATION: Scala3TypeRef = Scala3TypeRef("scala.annotation.internal", "Child")

        fun array(element: Scala3TypeRef): Scala3TypeRef = Scala3TypeRef("scala", "Array", typeArguments = listOf(element))

        fun typeParam(name: String): Scala3TypeRef = Scala3TypeRef(packageName = "", simpleName = name, isTypeParamRef = true)
    }
}

/**
 * A declaration-site type parameter: `TYPEPARAM <name> TYPEBOUNDS(<lower>, <upper>) [PRIVATE LOCAL]
 * [COVARIANT|CONTRAVARIANT]`.
 *
 * Defaults match every measured shape: unbounded parameters pickle `scala.Nothing` .. `scala.Any`.
 *
 * BOUNDS-01 (Phase 15) adds [additionalUpperBounds] — bounds 2..n of a Kotlin type parameter with
 * multiple upper bounds (`where T : A, T : B`). [upperBound] stays the FIRST bound; the rest are carried
 * here in declaration order. An EMPTY list means the pickler runs its exact single-bound code path, so the
 * single-upper-bound byte sequence is structurally (not merely test-) identical. When non-empty, the
 * pickler emits a Scala 3 intersection upper bound (`T <: A & B`) — a slot-dependent encoding measured in
 * `15-ANDTYPE-VERDICT.md`. This mirrors the established defaulted-extra-field evolution pattern in this
 * file ([Scala3DefDef.receiverParam] / [Scala3DefDef.defaultForward] / [Scala3ObjectDef.nestedClasses]).
 */
data class Scala3TypeParam(
    val name: String,
    val variance: Scala3Variance = Scala3Variance.INVARIANT,
    val lowerBound: Scala3TypeRef = Scala3TypeRef.NOTHING,
    val upperBound: Scala3TypeRef = Scala3TypeRef.ANY,
    val additionalUpperBounds: List<Scala3TypeRef> = emptyList(),
) {
    init {
        require(name.isNotBlank()) { "Scala3TypeParam needs a name" }
    }
}

/** One value parameter: `PARAM <name> <type tpt>`. */
data class Scala3Param(
    val name: String,
    val type: Scala3TypeRef,
) {
    init {
        require(name.isNotBlank()) { "Scala3Param needs a name" }
    }
}

/**
 * A method: `DEFDEF <name> <typeParams> (<params> | EMPTYCLAUSE | nothing) <returnType>`.
 *
 * Measured distinction, and the reason [hasParamClause] exists as a separate flag:
 *  - `def greet(): String`  -> one EMPTY parameter clause  -> `EMPTYCLAUSE` byte
 *  - `def name: String`     -> NO parameter clause at all  -> no byte
 * Collapsing the two would change the emitted signature.
 *
 * No body field — deliberately, and permanently for v1. Phase 3 emitted signatures only, and a body-less
 * `DEFDEF` was measured to be accepted by both scalac 3.3.8 and 3.8.4. Phase 7 then MEASURED, with a real
 * kotlinc + real Kettle plugin + real scalac compile-and-EXECUTE round trip, that a body-less `DEFDEF`
 * ALREADY satisfies BODY-01 and BODY-02 in full for ordinary instance/companion methods — so no body field
 * was added, and no expression/statement IR translation exists in Kettle. See
 * `MethodBodyAcceptanceTest` and `WhenOverSealedAcceptanceTest` (kettle-compiler-plugin), which pin this
 * permanently on both CI matrix legs, and `.planning/phases/07-method-body-ir-translation/07-RESEARCH.md`
 * (Patterns 1-2, Open Question 2) for the evidence.
 *
 * Why it holds: TASTY drives the CALLER's typechecking, while at runtime the JVM resolves the call by
 * descriptor against kotlinc's own real, already-correct `.class` bytecode, which Kettle ships untouched
 * alongside its TASTY sidecar. And `match` exhaustiveness for a Scala 3 consumer is a property of the
 * SEALED/`@Child` TYPE declaration (Phase 5), checked when scalac typechecks the consumer's OWN source —
 * not of the producing method's body tree, which no non-inline consumer ever re-typechecks.
 *
 * Two boundary conditions, both measured, neither in v1 scope:
 *  - `inline` members (FUTURE-01) ARE re-typechecked at the call site, so a body-less `DEFDEF` would NOT
 *    suffice if inline support is ever picked up. 07-RESEARCH.md Pattern 3 records the ground-truth
 *    `MATCH`/`CASEDEF`/`UNAPPLY`/`BIND` TASTY shape a body translator would need at that point.
 *  - The finding covers classes carrying kotlinc's own real bytecode. It does NOT extend to Kettle's own
 *    synthesized module/facade stubs (`KettleClassFileWriter.emptyClass()`): a top-level or extension
 *    function called through `Ext$package$` used to throw `NoSuchFieldError: ... MODULE$` at runtime — a
 *    separate, pre-existing module-facade runtime-backing gap. **CLOSED by 08-05**:
 *    `dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking` now builds a real `MODULE$` plus one
 *    thin `INVOKESTATIC`/`INVOKEVIRTUAL` forwarder per member into [jvmOwnerInternalName] /
 *    [jvmOwnerIsStatic] below — these two fields are what make that forwarding possible.
 *
 * Phase 6 (06-02) adds [receiverParam] — parameter clause 1 of a Scala 3 extension method. Measured shape
 * (06-01 ExtensionGroundTruthTest):
 *   receiver + zero own params -> PARAM(receiver), EMPTYCLAUSE, <returnType>, EXTENSION
 *   receiver + N own params    -> PARAM(receiver), SPLITCLAUSE, PARAM x N, <returnType>, EXTENSION
 * SPLITCLAUSE appears ONLY between the receiver clause and a NON-EMPTY own clause; EMPTYCLAUSE is already an
 * unambiguous tag and needs no separator before it. The EXTENSION modifier byte is written LAST, after the
 * return type — the same trailing-flags position `Scala3TreePickler.pickleClass()` already uses for
 * CASE/ENUM/SEALED/TRAIT/ABSTRACT. There is NO grouping construct: two Kotlin extension functions sharing a
 * receiver type each become one independent [Scala3DefDef] carrying its own receiver copy.
 */
/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED trailing-default-suffix overload (FIDELITY-01, default-value
 * half, deliberately scoped to a strict trailing run of Kotlin-defaulted parameters — see
 * `KotlinToScala3Mapper.mapFunction`'s own KDoc for the full scope statement).
 *
 * [droppedParams] are the trailing parameters THIS overload omits, in Kotlin declaration order, carrying
 * their real (mapped) types — i.e. exactly `originalFunction.params.takeLast(droppedParams.size)`. Needed
 * by `kettle-tasty-emitter`'s runtime backing to know (a) how many/which dummy values to push, one per
 * dropped parameter, of the right JVM type, and (b) the full original parameter list
 * (`owningDefDef.params + droppedParams`, in order) so it can compute both the real `<name>$default`
 * descriptor and [mask].
 */
data class Scala3DefaultForward(
    val droppedParams: List<Scala3Param>,
    /**
     * Bitmask over ALL of the original function's value parameters (0-indexed, receiver/context NOT
     * counted — measured by `DefaultArgumentGroundTruthTest`): bit `i` set means value-parameter `i` is
     * dropped by this overload. Always the sum of `1 shl i` for the trailing `droppedParams.size` indices.
     */
    val mask: Int,
)

/**
 * The TASTY/JVM name of a constructor DEFDEF. A [Scala3DefDef] carrying this name in
 * [Scala3ClassDef.methods] is an AUXILIARY constructor overload (DEFARG-03, Phase 14) — the PRIMARY
 * constructor is still written separately from [Scala3ClassDef.ctorParams] by
 * `Scala3TreePickler.primaryConstructor`, which stays byte-identical (`14-DEFARG-VERDICT.md`, `aux ctor
 * route: methods-list`): a reduced-arity `Scala3DefDef` named `<init>` pickles as an ORDINARY Scala
 * overload through the pre-existing generic `Scala3TreePickler.defDef()` writer, exactly like every other
 * synthesized overload this file already models ([Scala3DefaultForward]/[Scala3CopyOverload]) — measured
 * to need no new writer, no new node kind, no new modifier flag (`AUX_MATCHES_ORDINARY_DEFDEF == true`).
 *
 * [Scala3DefDef.defaultForward] is REUSED for a constructor overload rather than adding a new marker type
 * — a constructor overload is distinguished purely by `name == CONSTRUCTOR_NAME`; when so,
 * `kettle-tasty-emitter`'s runtime backing (`CtorDefaultForwarderRuntimeBacking`) knows the forward targets
 * kotlinc's own real marker+mask `<init>` via `INVOKESPECIAL` constructor chaining, never a static
 * `$default` via `INVOKESTATIC` (kotlinc measured: a JVM `<init>` can never be `INVOKESTATIC`d).
 */
const val CONSTRUCTOR_NAME: String = "<init>"

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED PARTIAL-`copy` overload (DEFARG-01, Phase 14).
 *
 * [suppliedIndices] are the 0-indexed positions, in `Scala3ClassDef.ctorParams` order, of the
 * constructor parameters this overload DOES take as arguments; every other position is sourced at
 * runtime from the receiver's own current field value (`ALOAD 0; GETFIELD this.<name>`), which is
 * exactly Scala's `copy` semantics for an omitted argument.
 *
 * Deliberately NOT [Scala3DefaultForward]: that type's entire design assumes the omitted value comes
 * from `INVOKESTATIC <name>$default`, i.e. from kotlinc's own compiled default-computation. `copy` is
 * Kettle-synthesized from scratch; no kotlinc `copy$default$N` exists to forward to.
 *
 * Adds NO new TASTY shape: a reduced-arity [Scala3DefDef] pickles as an ordinary Scala overload through
 * the pre-existing generic `Scala3TreePickler.defDef()` writer, and the pickler never reads this field.
 * It exists purely as the signal `kettle-tasty-emitter`'s runtime backing needs.
 */
data class Scala3CopyOverload(val suppliedIndices: List<Int>)

data class Scala3DefDef(
    val name: String,
    val returnType: Scala3TypeRef,
    val typeParams: List<Scala3TypeParam> = emptyList(),
    val receiverParam: Scala3Param? = null,
    /**
     * Scala 3 CONTEXTUAL parameters — the `using` clause of `def f(using logger: Logger)(name: String): R`
     * — written by `Scala3TreePickler.defDef()` as a leading clause of `GIVEN`-flagged `PARAM` nodes,
     * BEFORE [receiverParam] and before [params] (CTXREC-01, Phase 10).
     *
     * Encoding decision (10-02, measured): CTXREC-01 targets this `using`-clause shape, one `GIVEN` flag
     * byte on an ordinary `PARAM`, NOT the literal `Foo ?=> R` context-function-VALUE shape
     * (`scala.ContextFunction1` + a synthesized `LAMBDA`/nested-`DEFDEF` + a `ContextResultCount`
     * annotation). Both were measured to erase to the identical JVM descriptor and to support identical
     * caller syntax — implicit `given` auto-supply AND explicit `f(using x)`.
     */
    val contextParams: List<Scala3Param> = emptyList(),
    val params: List<Scala3Param> = emptyList(),
    val hasParamClause: Boolean = true,
    /** JVM internal name of the real Kotlin class this method forwards to at runtime, or "" when unknown. */
    val jvmOwnerInternalName: String = "",
    /** True when [jvmOwnerInternalName]'s member is a JVM STATIC (a file facade) rather than an instance
     *  method on a Kotlin `object` singleton reached through its `INSTANCE` field (08-02). */
    val jvmOwnerIsStatic: Boolean = true,
    /**
     * Non-null ONLY on a SYNTHESIZED trailing-default-suffix overload (FIDELITY-01, default-value half):
     * `KotlinToScala3Mapper.mapFunction` builds one extra `Scala3DefDef` per dropped trailing default
     * parameter, alongside the ordinary, unchanged full-arity one (which always keeps this null). A
     * `Scala3DefDef` with fewer [params] pickles as an ordinary Scala overload through the EXISTING
     * `Scala3TreePickler` machinery — this field adds NO new TASTY shape and the pickler never reads it.
     * It exists purely as the signal `kettle-tasty-emitter`'s runtime backing needs to know it must
     * synthesize a REAL forwarding method body (load supplied params, push a dummy for each
     * [Scala3DefaultForward.droppedParams], `INVOKESTATIC` kotlinc's own real `<name>$default`) rather
     * than relying on any real kotlinc-compiled method of this exact (reduced) descriptor, which never
     * exists.
     */
    val defaultForward: Scala3DefaultForward? = null,
    /**
     * Non-null ONLY on a SYNTHESIZED operator-alias forwarder (FIDELITY-02): `KotlinToScala3Mapper.mapFunction`
     * builds one extra `Scala3DefDef`, alongside the ordinary Kotlin-named method (which always keeps this
     * null), when the Kotlin function carries `operator` and its name is one of the recognized aliasable
     * conventions (`plus` → `+`, `get`/`invoke` → `apply`, `set` → `update`, ...). [operatorAlias] is the
     * ORIGINAL Kotlin method name to forward to — this `Scala3DefDef`'s own `name`/`params`/`returnType`/
     * `receiverParam`/`jvmOwner*` are otherwise IDENTICAL to the real method's (same descriptor), so
     * `kettle-tasty-emitter`'s runtime backing needs no dummy values or mask (unlike [defaultForward]) —
     * just a pure pass-through call to the real method under this different name.
     */
    val operatorAlias: String? = null,
    /**
     * Non-null ONLY on a SYNTHESIZED partial-`copy` overload (DEFARG-01, Phase 14): [CaseClassSynthesis]
     * builds one extra `Scala3DefDef` named `copy` per omittable constructor-parameter set, alongside the
     * ordinary, unchanged full-arity `copy` (which always keeps this null). A `Scala3DefDef` with fewer
     * [params] pickles as an ordinary Scala overload through the EXISTING `Scala3TreePickler` machinery —
     * this field adds NO new TASTY shape and the pickler never reads it. It exists purely as the signal
     * `kettle-tasty-emitter`'s runtime backing needs to know it must synthesize a REAL reduced-arity `copy`
     * body sourcing every omitted argument from `ALOAD 0; GETFIELD this.<field>` (Scala's own
     * omitted-`copy`-argument semantics), rather than relying on any real kotlinc-compiled method of this
     * exact reduced descriptor, which never exists (there is no kotlinc `copy$default$N` to forward to).
     */
    val copyOverload: Scala3CopyOverload? = null,
    /**
     * VALCLASS-01 (Phase 17): true when at least one parameter or the return type was a `@JvmInline value
     * class` erased to its underlying primitive/`String` by
     * `Scala3TypeMapping.tableStakesValueClassUnderlying`. The real kotlinc-compiled method this forwards to
     * carries an undocumented `-<hash>` name-mangle keyed off the erased value-class parameter shape, so
     * `kettle-tasty-emitter`'s runtime-backing forwarder must resolve the real host method name by scanning
     * the compiled host `.class` (name-prefix + erased-descriptor match) rather than trusting [name]. Adds
     * NO new TASTY shape — the pickler never reads it; the emitted signature already carries the erased
     * underlying types.
     */
    val valueClassMangledHost: Boolean = false,
    /**
     * ABSTRACT-01 (Phase 32): true when the real Kotlin method is genuinely abstract
     * (`KFunctionDecl.isAbstract`, already captured correctly at BOTH extraction front ends —
     * `MetadataMemberExtractor.kt` and `IrModuleExtractor.kt`).
     *
     * Why the Scala-side tree needs this fact at all: real dotc's `TreeUnpickler.normalizeFlags` computes
     * the `Deferred` (abstract) flag PURELY from rhs (body) ABSENCE in the unpickled tree — never from any
     * explicit flags byte — for any non-constructor, non-`PARAM`-tagged term member:
     * `if (lacksDefinition && tag != PARAM) flags |= Deferred`, where `lacksDefinition` is driven by
     * `rhsIsEmpty`. Kettle has never written a body for any member (the BODY-01 convention — dispatch
     * happens via runtime-backing bytecode patches, never via a pickled tree), so EVERY derived method
     * looked abstract to dotc regardless of the real Kotlin source. `Scala3TreePickler.defDef()` reads this
     * field to decide whether to emit a minimal placeholder rhs.
     *
     * Defaults to `false`, deliberately: every Kettle-SYNTHESIZED `Scala3DefDef` (a `copy`/`apply`/
     * `unapply`/`values()`/default-forward/operator-alias/constructor overload) is never abstract, and the
     * default preserves every existing and synthesized construction site's behaviour byte-for-byte,
     * following this file's own established defaulted-extra-field evolution pattern (see
     * [receiverParam]/[defaultForward]/[copyOverload] above).
     */
    val isAbstract: Boolean = false,
    /** COMPANION-02: mirrors [dev.kettle.model.intermediate.KFunctionDecl.jvmMethodName] — the real
     *  compiled JVM method name when `@JvmName` made it diverge from the Kotlin source name, else null. */
    val jvmMethodName: String? = null,
) {
    init {
        require(name.isNotBlank()) { "Scala3DefDef needs a name" }
        require(!valueClassMangledHost || operatorAlias == null) {
            "$name carries valueClassMangledHost alongside an operatorAlias -- a synthesized forwarder is exactly one kind"
        }
        require(hasParamClause || params.isEmpty()) {
            "$name declares ${params.size} parameters but hasParamClause=false"
        }
        require(defaultForward == null || defaultForward.droppedParams.isNotEmpty()) {
            "$name carries a defaultForward with zero droppedParams; a trailing-default overload must drop at least one parameter"
        }
        require(operatorAlias == null || operatorAlias.isNotBlank()) {
            "$name carries a blank operatorAlias"
        }
        require(defaultForward == null || operatorAlias == null) {
            "$name carries both a defaultForward and an operatorAlias -- a synthesized forwarder is exactly one kind"
        }
        require(copyOverload == null || name == "copy") {
            "$name carries a copyOverload but is not named copy; only CaseClassSynthesis synthesizes these"
        }
        require(copyOverload == null || copyOverload.suppliedIndices == copyOverload.suppliedIndices.sorted()) {
            "$name: copyOverload.suppliedIndices must be in ascending constructor-parameter order, got ${copyOverload?.suppliedIndices}"
        }
        require(copyOverload == null || copyOverload.suppliedIndices.size == params.size) {
            "$name: copyOverload supplies ${copyOverload?.suppliedIndices?.size} indices but the DefDef declares ${params.size} parameters"
        }
        require(copyOverload == null || (defaultForward == null && operatorAlias == null)) {
            "$name carries a copyOverload alongside a defaultForward/operatorAlias -- a synthesized forwarder is exactly one kind"
        }
        require(receiverParam == null || hasParamClause) {
            "$name declares an extension receiver but hasParamClause=false; a Kotlin-derived extension " +
                "function is always fully parenthesized and needs EMPTYCLAUSE after the receiver"
        }
        require(receiverParam == null || params.none { it.name == receiverParam.name }) {
            "$name's receiver is named '${receiverParam?.name}', which collides with one of its own parameters"
        }
        require(contextParams.isEmpty() || hasParamClause) {
            "$name declares a using clause but hasParamClause=false; a Kotlin-derived contextual function " +
                "is always fully parenthesized and needs EMPTYCLAUSE after the using clause"
        }
        require(contextParams.map { it.name }.toSet().size == contextParams.size) {
            "$name has duplicate contextual-parameter names: ${contextParams.map { it.name }}"
        }
        require(contextParams.none { cp -> params.any { it.name == cp.name } }) {
            "$name has a contextual parameter whose name collides with one of its own parameters: " +
                contextParams.map { it.name }.filter { n -> params.any { it.name == n } }
        }
        require(receiverParam == null || contextParams.none { it.name == receiverParam.name }) {
            "$name has a contextual parameter named '${receiverParam?.name}', which collides with its receiver"
        }
    }

    /** True when this method pickles with a receiver clause plus TASTY's EXTENSION modifier. */
    val isExtension: Boolean get() = receiverParam != null

    /** True when this method pickles with a leading `using` clause of GIVEN-flagged PARAMs. */
    val isContextual: Boolean get() = contextParams.isNotEmpty()
}

/** A value: `VALDEF <name> <type tpt>`. No initialiser — see [Scala3DefDef]. */
data class Scala3ValDef(
    val name: String,
    val type: Scala3TypeRef,
    /**
     * JVM internal name of the real Kotlin class this property's getter forwards to at runtime, or "" when
     * unknown/not applicable (e.g. a case-class constructor accessor, which [RuntimeBackingSpec]'s own
     * `accessors`/`Accessor` mechanism already backs by reading the real field directly — this field is only
     * consulted for a `Scala3ObjectDef.values` entry, i.e. a module/companion-level property; see
     * FIDELITY-10 in `.planning/REQUIREMENTS.md`).
     */
    val jvmOwnerInternalName: String = "",
    /** True when [jvmOwnerInternalName]'s member is a JVM STATIC (a file facade) rather than an instance
     *  method on a Kotlin `object` singleton reached through its `INSTANCE` field (mirrors
     *  [Scala3DefDef.jvmOwnerIsStatic]). */
    val jvmOwnerIsStatic: Boolean = true,
    /**
     * True for a Kotlin `var` property — a class-body one only (row 26, `.planning/FEATURE-PARITY.md`); a
     * primary-constructor `var` is a distinct shape ([Scala3ClassDef.values]' own PARAM/CASEaccessor
     * encoding, not this VALDEF one) not affected by this field. Ground-truth measured
     * (`MutablePropertyGroundTruthTest`): real scalac pickles a class-body `var x: T` as a `MUTABLE`-flagged
     * VALDEF (this flag) PLUS a SEPARATE sibling `DEFDEF x_= (x$1: T): Unit`, flagged both `MUTABLE` and
     * `FIELDaccessor` — [Scala3TreePickler.classDef] emits that second DEFDEF only when this is true.
     */
    val isMutable: Boolean = false,
    /**
     * ABSTRACT-01 (Phase 32): true when the real Kotlin property is genuinely abstract
     * (`KPropertyDecl.isAbstract`, already captured correctly at BOTH extraction front ends — same
     * mechanism as [Scala3DefDef.isAbstract]; see that field's KDoc for the full `normalizeFlags`
     * rationale, quoted there in full: `if (lacksDefinition && tag != PARAM) flags |= Deferred`).
     * `Scala3TreePickler.valDef()` reads this field to decide whether to emit a minimal placeholder rhs.
     *
     * Defaults to `false`, deliberately, preserving every existing and synthesized construction site
     * (mirrors [Scala3DefDef.isAbstract]'s own default rationale).
     *
     * Only matters for a PLAIN-class constructor `val`/class-body property pickled through THIS
     * `VALDEF`-tagged path. A `data class` constructor accessor is NOT affected — it routes through
     * `Scala3ClassDef.caseAccessors` and the TASTY `PARAM` tag instead, which `normalizeFlags`' own
     * `tag != PARAM` guard structurally exempts regardless of flags (this is why case classes have always
     * worked correctly, v1.0-v1.3, and is not itself part of this bug).
     */
    val isAbstract: Boolean = false,
    /** COMPANION-01: mirrors [dev.kettle.model.intermediate.KPropertyDecl.jvmGetterName] — null means
     *  kotlinc compiled NO getter (the `@JvmField`-hoisted shape). Read by `RuntimeBackingSpec` to decide
     *  whether this value's facade forwarder reads a real static FIELD or calls a real getter METHOD. */
    val jvmGetterName: String? = null,
    /** COMPANION-01: mirrors [dev.kettle.model.intermediate.KPropertyDecl.jvmFieldName]. */
    val jvmFieldName: String? = null,
) {
    init {
        require(name.isNotBlank()) { "Scala3ValDef needs a name" }
    }
}

/** One Scala 3 enum case, emitted as a `val` in the enum's companion (04-02 Decision A). */
data class Scala3EnumCase(
    val name: String,
    val ordinal: Int,
    val enumType: Scala3TypeRef,
) {
    init {
        require(name.isNotBlank()) { "Scala3EnumCase needs a name" }
        require(ordinal >= 0) { "$name has a negative ordinal $ordinal" }
    }
}

/**
 * An annotation on a declaration. Kettle emits exactly one: `@scala.annotation.internal.Child` on an
 * enum or sealed root, one per child, whose single argument identifies that child.
 *
 * The argument has THREE mutually exclusive shapes, because dotc's own `Annotations.Child` builds it as
 * `sym.owner.thisType.select(sym.name, sym)` — which is a `TermRef` for a term symbol and a `TypeRef` for
 * a type symbol:
 *  - [termArgumentOwner] + [termArgumentName]: a member term of another declaration, e.g. an enum case
 *    `val` in the enum's companion (Phase 4, 04-06). Pickles as `TERMREF <name> -> THIS -> TYPEREF <owner>$`.
 *  - [termArgumentPackage] + [termArgumentName]: a TOP-LEVEL term, e.g. a Kotlin `object` sealed subtype
 *    (Phase 5, 05-03). Pickles as `TERMREF <name> -> TERMREFpkg <package>`.
 *  - [typeArgument]: a TYPE child, e.g. a case-class sealed subtype (Phase 5, 05-03). Pickles as the
 *    ordinary `TYPEREF <simple> -> TERMREFpkg <package>` pair — measured by 05-01's
 *    CLASS_CHILD_ARGUMENT_TAGS.
 *
 * Reusing the enum (term) shape for a class child would emit a `TERMREF` where dotc expects a `TYPEREF`
 * (05-RESEARCH.md Pitfall 1). Every shape is described BY NAME; the pickler never writes dotc's address
 * back-references (see Scala3TreePickler's class KDoc, invariant 1).
 */
data class Scala3Annotation(
    val type: Scala3TypeRef,
    val termArgumentOwner: Scala3TypeRef? = null,
    val termArgumentName: String? = null,
    val typeArgument: Scala3TypeRef? = null,
    val termArgumentPackage: String? = null,
) {
    init {
        require(!(termArgumentOwner != null && termArgumentPackage != null)) {
            "a term argument has exactly one qualifier; got owner=$termArgumentOwner and package='$termArgumentPackage'"
        }
        require((termArgumentOwner != null || termArgumentPackage != null) == (termArgumentName != null)) {
            "a term argument needs both a qualifier and a name; got owner=$termArgumentOwner, " +
                "package='$termArgumentPackage', name=$termArgumentName"
        }
        require(typeArgument == null || termArgumentName == null) {
            "an annotation argument is either a type or a term, never both; got type=$typeArgument, name=$termArgumentName"
        }
    }

    /** True when this annotation's argument is a type reference (a class child) rather than a term. */
    val hasTypeArgument: Boolean get() = typeArgument != null
}

/**
 * A class or trait: `TYPEDEF <name> TEMPLATE(<typeParams>, <parents>, <members>) [TRAIT]`.
 *
 * Measured parent encoding (03-01 Shapes 1 and 2):
 *  - a class writes [classParent] as an `APPLY` constructor call, then each [traitParents] entry as an
 *    `IDENTtpt`
 *  - a trait writes its single parent as a BARE type and has no [classParent] at all
 *
 * Phase 4 (04-02) adds the case-class shape ([isCase]/[ctorParams]/[caseAccessors]) and the enum-root
 * shape ([isEnum]/[isSealed]/[isAbstract]/[annotations]), both as flags on this same type per Decision B
 * (04-02-PLAN.md) — a new sibling type would force every downstream consumer to fan out on type at each
 * call site, including Phase 5's sealed hierarchies, most of whose subtypes are themselves data classes.
 */
data class Scala3ClassDef(
    val packageName: String,
    val simpleName: String,
    val isTrait: Boolean = false,
    val typeParams: List<Scala3TypeParam> = emptyList(),
    val classParent: Scala3TypeRef? = null,
    val traitParents: List<Scala3TypeRef> = emptyList(),
    val methods: List<Scala3DefDef> = emptyList(),
    val values: List<Scala3ValDef> = emptyList(),
    val isCase: Boolean = false,
    val isEnum: Boolean = false,
    val isSealed: Boolean = false,
    val isAbstract: Boolean = false,
    val ctorParams: List<Scala3Param> = emptyList(),
    val caseAccessors: List<Scala3ValDef> = emptyList(),
    val annotations: List<Scala3Annotation> = emptyList(),
    /**
     * The COMPANION OBJECT this class is a member of, as an owner-qualified reference target, or null for
     * a top-level class. Pickled as the `THIS -> TYPEREF <owner>$ -> TERMREFpkg <pkg>` qualifier — the same
     * chain [Scala3TypeRef.owner] uses — so this class's own type parameters resolve against
     * `Either.Left`, not against a non-existent top-level `arrow.core.Left`.
     *
     * Deliberate asymmetry with [Scala3TypeRef.owner]: THIS field does NOT blank [packageName] when set,
     * because a nested class still needs its own package for JVM naming (`arrow/core/Either$Left`) even
     * though its TASTY reference form never mentions a package directly. Do not "fix" this to match
     * `Scala3TypeRef`'s invariant — the two types encode different things (a declaration vs. a reference).
     */
    val owner: Scala3TypeRef? = null,
) {
    init {
        require(simpleName.isNotBlank()) { "Scala3ClassDef needs a simple name" }
        require(owner == null || packageName.isNotEmpty()) {
            "$simpleName is owner-qualified but has a blank packageName; a nested class still needs its " +
                "own package for JVM naming"
        }
        require(isTrait == (classParent == null)) {
            "$simpleName: a class needs exactly one classParent and a trait must have none; " +
                "isTrait=$isTrait, classParent=${classParent?.dottedName}"
        }
        require(!(isTrait && isCase)) { "$simpleName is a trait and cannot be a case class" }
        require(!(isTrait && isEnum)) { "$simpleName is a trait and cannot be an enum root" }
        require(!isCase || caseAccessors.map { it.name } == ctorParams.map { it.name }) {
            "$simpleName: case accessors must match constructor parameters one-to-one by name and order; " +
                "accessors=${caseAccessors.map { it.name }}, params=${ctorParams.map { it.name }}"
        }
        require(isCase || caseAccessors.isEmpty()) {
            "$simpleName carries caseAccessors but is not a case class; only a case class synthesizes them"
        }
        require(!isCase || ctorParams.isNotEmpty()) {
            "$simpleName is a case class with no constructor parameters; Kettle never emits the arity-0 shape " +
                "because Kotlin data classes cannot have zero fields"
        }
        require(annotations.isEmpty() || isEnum || isSealed) {
            "$simpleName carries annotations but is neither an enum root nor sealed; Kettle only emits @Child, " +
                "on an enum root (Phase 4) or a sealed root (Phase 5)"
        }
    }

    val fullName: String get() = if (packageName.isEmpty()) simpleName else "$packageName.$simpleName"

    /** Number of constructor parameters / case accessors — Scala's `ProductN` arity. */
    val arity: Int get() = ctorParams.size
}

/**
 * One type alias in an enum's companion, e.g. `type Value = Color` — needed so enum-case `val`s can be
 * typed against the enum root without repeating its full applied form.
 */
data class Scala3TypeAlias(
    val name: String,
    val target: Scala3TypeRef,
) {
    init {
        require(name.isNotBlank()) { "Scala3TypeAlias needs a name" }
    }
}

/**
 * An object / module: the measured `VALDEF <name> ... OBJECT` + `TYPEDEF <name>$ TEMPLATE(...) OBJECT`
 * pair (03-01 Shapes 4 and 6).
 *
 * [isSynthetic] is true for the `<File>$package` facade that holds a Kotlin file's top-level
 * declarations; scalac flags that module `SYNTHETIC` and resolves its members as package members.
 *
 * Phase 4 (04-02) adds [enumCases] and [typeAliases] — an enum's companion carries one ordered
 * `val` per case (Decision A: never a nested case class) plus any type aliases the enum needs.
 */
data class Scala3ObjectDef(
    val packageName: String,
    val simpleName: String,
    val classParent: Scala3TypeRef = Scala3TypeRef.OBJECT,
    val traitParents: List<Scala3TypeRef> = emptyList(),
    val methods: List<Scala3DefDef> = emptyList(),
    val values: List<Scala3ValDef> = emptyList(),
    val isSynthetic: Boolean = false,
    val enumCases: List<Scala3EnumCase> = emptyList(),
    val typeAliases: List<Scala3TypeAlias> = emptyList(),
    /**
     * JVM internal name of the real host class this object's own members are declared on — the file
     * facade for a `$package` object, or `<pkg>/<simpleName>` for a plain Kotlin `object` (08-05). Used as
     * the default forwarding host by `ModuleFacadeRuntimeBacking` when a member's own
     * [Scala3DefDef.jvmOwnerInternalName] is empty.
     */
    val jvmFacadeInternalName: String = "",
    /**
     * Classes declared inside the Kotlin OUTER class's body (`Either.Left`, `Ior.Both`), emitted as
     * TYPEDEF members of THIS object's module-class TEMPLATE — 08-03's recommended placement, chosen over
     * literal class-body nesting because a reference to an object member reuses the already-proven
     * `TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg` shape, while a reference to a
     * class-body-nested type would need an unmeasured `SELECTtpt` type projection.
     *
     * A nested class's own `packageName` is its ENCLOSING PACKAGE and its `simpleName` is the bare inner
     * name (`Left`, never `Either.Left`); its [Scala3ClassDef.owner] names this object.
     */
    val nestedClasses: List<Scala3ClassDef> = emptyList(),
    /**
     * Each [nestedClasses] entry's OWN companion, carrying its `apply`/`unapply`/`copy` surface, PLUS
     * `Mirror.Product` only when that nested class has zero type params (mapDataClassCompanion's existing
     * isGeneric gating — the generic-Mirror TASTY shape is unmeasured).
     * Emitted as the `VALDEF <Inner>` + `TYPEDEF <Inner>$` half of the triple 08-03 froze in
     * `NESTED_CLASS_TYPEDEF_TAGS` (`TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$)`).
     *
     * Phase 31 / DATAOBJ-01: an entry may ALSO be a standalone nested SINGLETON with no `nestedClasses`
     * sibling — a Kotlin `object`/`data object` that is a sealed-hierarchy child declared in its parent's
     * class body (http4k's real `sealed class BodyMode { data object Memory }` shape, and equally a
     * `sealed interface`-parented one, e.g. `ServerConfig.StopMode`). It is emitted as a plain Scala 3
     * `object` member of the parent's companion, never a `case object` (see `31-NESTED-OBJECT-VERDICT.md`).
     * Such an entry is distinguished from a malformed/mismatched one by its OWN [methods]: a standalone
     * nested singleton is routed through `mapObjectDef`, which never synthesises a GENUINE `apply`/`unapply`
     * (DATAOBJ-01's own scope forbids routing a `data object` through `mapDataClassCompanion`/
     * `CaseClassSynthesis`), whereas a nested class's own companion (the pre-existing paired shape —
     * `kettle-mapper`'s own `nestedCaseCompanion`) ALWAYS carries a synthesised `apply` via
     * `CaseClassSynthesis.companionMembers`, unconditionally, with [Scala3DefDef.operatorAlias] left `null`
     * (it is a real entity, not a forwarder).
     *
     * **Measured false-positive, found deriving real `org.http4k:http4k-core:6.58.0.0` against this exact
     * check (DATAOBJ-01):** a standalone nested singleton CAN legitimately carry a method NAMED `"apply"`
     * without being an orphaned companion — `org.http4k.core.BodyMode.Memory`/`.Stream` each declare a real
     * `operator fun invoke(InputStream): Body`, which FIDELITY-02's operator-alias mechanism
     * (`KotlinToScala3Mapper.OPERATOR_ALIAS_MAP["invoke"] = "apply"`) forwards to a Scala method literally
     * named `"apply"` — a genuine business method, not case-class synthesis. The discriminator therefore
     * checks [Scala3DefDef.operatorAlias] is `null` on the `"apply"` method, not merely its name:
     * `CaseClassSynthesis`'s own `apply` NEVER sets `operatorAlias` (confirmed: `CaseClassSynthesis.kt`'s
     * `companionMembers` builds `Scala3DefDef("apply", ...)` with every optional parameter, including
     * `operatorAlias`, left at its `null` default), while an operator-alias forwarder ALWAYS does
     * (`operatorAlias = fn.name`, i.e. `"invoke"` or `"get"`) — `"unapply"` is never a valid
     * [KotlinToScala3Mapper.OPERATOR_ALIAS_MAP] target, so a genuine orphaned companion's `apply` is the only
     * shape this check can still catch. A `classParent`-based check was considered and rejected: it would
     * misclassify a legitimate standalone singleton whose sealed parent is a `sealed interface` (no
     * `classParent`, only a `traitParents` entry — `ServerConfig.StopMode.Immediate`'s real shape) as if it
     * were a malformed/mismatched entry. See the `init` block below for the exact check.
     */
    val nestedObjects: List<Scala3ObjectDef> = emptyList(),
) {
    init {
        require(simpleName.isNotBlank()) { "Scala3ObjectDef needs a simple name" }
        require(enumCases.map { it.name }.toSet().size == enumCases.size) {
            "$simpleName has duplicate enum case names: ${enumCases.map { it.name }}"
        }
        require(enumCases.map { it.ordinal } == enumCases.indices.toList()) {
            "$simpleName's enum case ordinals must be 0..n-1 in order; got ${enumCases.map { it.ordinal }}"
        }
        require(nestedClasses.none { it.simpleName.contains('.') }) {
            "$simpleName's nestedClasses must carry bare inner names, never a dotted 'Outer.Inner' name: " +
                "${nestedClasses.map { it.simpleName }}"
        }
        require(nestedClasses.map { it.simpleName }.toSet().size == nestedClasses.size) {
            "$simpleName has duplicate nestedClasses names: ${nestedClasses.map { it.simpleName }}"
        }
        require(nestedObjects.none { it.simpleName.contains('.') }) {
            "$simpleName's nestedObjects must carry bare inner names, never a dotted 'Outer.Inner' name: " +
                "${nestedObjects.map { it.simpleName }}"
        }
        require(nestedObjects.map { it.simpleName }.toSet().size == nestedObjects.size) {
            "$simpleName has duplicate nestedObjects names: ${nestedObjects.map { it.simpleName }}"
        }
        // Phase 31 / DATAOBJ-01: the pre-31 invariant ("every nestedObjects entry has a matching
        // nestedClasses entry") is narrowed to an explicit partition, not deleted — every nestedObjects
        // entry is EITHER (a) a nested class's own companion (paired with a same-named nestedClasses entry,
        // ALWAYS carrying a synthesised `apply`, the pre-existing shape) OR (b) a standalone nested
        // singleton (DATAOBJ-01's new shape, NEVER carrying a GENUINE `apply` — see [nestedObjects]'s own
        // KDoc above for why `operatorAlias == null` rather than mere method-name is the safe discriminator;
        // an operator-alias-forwarded `"apply"` -- e.g. real http4k's `BodyMode.Memory`'s `operator fun
        // invoke` -- is a legitimate standalone singleton member, not an orphaned companion).
        val nestedClassNames = nestedClasses.map { it.simpleName }.toSet()
        val unpaired = nestedObjects.filterNot { it.simpleName in nestedClassNames }
        val unpairedLooksLikeOrphanedCompanion =
            unpaired.filter { it.methods.any { m -> m.name == "apply" && m.operatorAlias == null } }
        require(unpairedLooksLikeOrphanedCompanion.isEmpty()) {
            "$simpleName has a nestedObjects entry with no matching nestedClasses entry, but it carries a " +
                "GENUINE (non-operator-alias) synthesised 'apply' -- it looks like an orphaned case-class " +
                "companion, not a standalone nested singleton (a real standalone singleton, DATAOBJ-01, " +
                "never carries a genuine apply/unapply): ${unpairedLooksLikeOrphanedCompanion.map { it.simpleName }}"
        }
        require(nestedClasses.all { it.owner != null }) {
            "$simpleName's nestedClasses must each carry a non-null owner so the pickler can qualify their " +
                "own type parameters: ${nestedClasses.filter { it.owner == null }.map { it.simpleName }}"
        }
    }

    /** The term name of the singleton value, e.g. `Solo`. */
    val moduleValueName: String get() = simpleName

    /** The module class name, e.g. `Solo$` — an OBJECTCLASS name-table entry over [moduleValueName]. */
    val moduleClassName: String get() = "$simpleName$"

    val fullName: String get() = if (packageName.isEmpty()) simpleName else "$packageName.$simpleName"
}

/**
 * Exactly one emitted `.tasty` file and the class files that must sit beside it.
 *
 * Measured file layout (03-02-PLAN.md `<interfaces>`): a class and its companion object share ONE
 * `.tasty`, so a source unit carries an optional [classDef] and an optional [objectDef] under a shared
 * [rootName]. Companionship in TASTY is same-package + same-name + same file; there is no link node.
 *
 * For a Kotlin file's top-level declarations, [rootName] is `<FileBase>$package` and [objectDef] is the
 * synthetic facade module, with no [classDef].
 */
data class Scala3SourceUnit(
    val packageName: String,
    val rootName: String,
    val classDef: Scala3ClassDef? = null,
    val objectDef: Scala3ObjectDef? = null,
) {
    init {
        require(rootName.isNotBlank()) { "Scala3SourceUnit needs a root name" }
        require(classDef != null || objectDef != null) {
            "$packageName.$rootName has neither a class nor an object to emit"
        }
        classDef?.let {
            require(it.simpleName == rootName && it.packageName == packageName) {
                "classDef ${it.fullName} does not match source unit $packageName.$rootName"
            }
        }
        objectDef?.let {
            require(it.simpleName == rootName && it.packageName == packageName) {
                "objectDef ${it.fullName} does not match source unit $packageName.$rootName"
            }
        }
    }

    private val dir: String get() = if (packageName.isEmpty()) "" else packageName.replace('.', '/') + "/"

    /** e.g. `kettle/emitted/Pair.tasty`. */
    val tastyPath: String get() = "$dir$rootName.tasty"

    /** The class file that must carry the TASTY + Scala attributes, e.g. `kettle/emitted/Pair.class`. */
    val classPath: String get() = "$dir$rootName.class"

    /** The module class file, e.g. `kettle/emitted/Pair$.class`. Null when there is no object. */
    val moduleClassPath: String? get() = objectDef?.let { "$dir${it.moduleClassName}.class" }

    /** True when this unit is a class paired with its companion object. */
    val isCompanionPair: Boolean get() = classDef != null && objectDef != null

    val fullName: String get() = if (packageName.isEmpty()) rootName else "$packageName.$rootName"
}
