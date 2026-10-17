package dev.kettle.model.scala3

/**
 * The Scala 3 shape Kettle intends to emit, in target terms rather than Kotlin terms.
 *
 * `kettle-mapper` produces this from `dev.kettle.model.intermediate`; `kettle-tasty-emitter` pickles it.
 * Like its sibling, this file has zero compiler/Scala dependencies — it knows the SHAPE of Scala 3
 * declarations, never the TASTY tag numbers that encode them.
 *
 * A Kotlin class nested inside another class's body (Arrow's `Either.Left`, `Ior.Both`) is not nested
 * inside another `Scala3ClassDef`'s own members — a cross-file reference to a class-body-nested type would
 * need a `SELECTtpt` type-projection shape Kettle does not implement. Instead a nested (non-`inner`) Kotlin
 * class is modelled as a member of the outer class's COMPANION OBJECT ([Scala3ObjectDef.nestedClasses]), the
 * semantically correct translation of a Kotlin static nested class, letting every reference to it reuse the
 * already-proven `TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg <pkg>` chain ([Scala3TypeRef.owner],
 * `Scala3TreePickler.ownerReference`/`ownerModuleTypeRef`) instead of that unsupported type projection.
 */

/** Scala 3 declaration-site variance. Encoded as a COVARIANT/CONTRAVARIANT flag, or no flag at all. */
enum class Scala3Variance { INVARIANT, COVARIANT, CONTRAVARIANT }

/**
 * A reference to a type by name — the `TYPEREF <simple> -> TERMREFpkg <package>` pair.
 *
 * [isTypeParamRef] marks a reference to an enclosing declaration's type parameter, which pickles as an
 * `IDENTtpt` naming the parameter rather than a package-rooted `TYPEREF`.
 *
 * [owner] marks an owner-qualified nested reference such as `scala.deriving.Mirror.Product` — a member
 * type of another type rather than a top-level, package-rooted type. A nested ref carries an EMPTY
 * [packageName] (the owner supplies the qualification) and a non-null [owner]; it is mutually exclusive
 * with [isTypeParamRef].
 */
data class Scala3TypeRef(
    val packageName: String,
    val simpleName: String,
    val typeArguments: List<Scala3TypeRef> = emptyList(),
    val isTypeParamRef: Boolean = false,
    val owner: Scala3TypeRef? = null,
    /** Non-null marks THIS ref as a use-site reference to a top-level type alias named
     *  `packageName.simpleName` (with the alias's own [typeArguments]) rather than an ordinary type —
     *  its JVM erasure is [aliasExpansion]'s, never a descriptor built from this ref's own name. */
    val aliasExpansion: Scala3TypeRef? = null,
    /** The `<Base>$package` module [aliasExpansion] resolves through for a SAME-package alias reference;
     *  `null` for a cross-package reference (resolved package-rooted, with no module mention). Only ever
     *  set alongside a non-null [aliasExpansion]. */
    val aliasModule: String? = null,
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
        require(aliasExpansion == null || (!isTypeParamRef && owner == null)) {
            "an alias reference cannot be a type-parameter ref or owner-qualified; got $simpleName"
        }
        require(aliasModule == null || aliasExpansion != null) {
            "aliasModule requires a non-null aliasExpansion; got $simpleName"
        }
    }

    val dottedName: String
        get() = owner?.let { "${it.dottedName}.$simpleName" }
            ?: (if (packageName.isEmpty()) simpleName else "$packageName.$simpleName")

    /** True when this ref is owner-qualified — a member type of another type, not a top-level type. */
    val isNested: Boolean get() = owner != null

    /** True when this ref carries type arguments, e.g. `Array[Color]`. */
    val isApplied: Boolean get() = typeArguments.isNotEmpty()

    override fun toString(): String =
        dottedName + if (typeArguments.isEmpty()) "" else typeArguments.joinToString(", ", "[", "]")

    companion object {
        val NOTHING: Scala3TypeRef = Scala3TypeRef("scala", "Nothing")
        val ANY: Scala3TypeRef = Scala3TypeRef("scala", "Any")
        val UNIT: Scala3TypeRef = Scala3TypeRef("scala", "Unit")
        val OBJECT: Scala3TypeRef = Scala3TypeRef("java.lang", "Object")
        val INT: Scala3TypeRef = Scala3TypeRef("scala", "Int")
        val BOOLEAN: Scala3TypeRef = Scala3TypeRef("scala", "Boolean")
        val STRING: Scala3TypeRef = Scala3TypeRef("java.lang", "String")
        val PRODUCT: Scala3TypeRef = Scala3TypeRef("scala", "Product")
        val SERIALIZABLE: Scala3TypeRef = Scala3TypeRef("scala", "Serializable")
        val REFLECT_ENUM: Scala3TypeRef = Scala3TypeRef("scala.reflect", "Enum")
        val MIRROR: Scala3TypeRef = Scala3TypeRef("scala.deriving", "Mirror")
        val MIRROR_PRODUCT: Scala3TypeRef = Scala3TypeRef("", "Product", owner = MIRROR)
        val MIRROR_SUM: Scala3TypeRef = Scala3TypeRef("", "Sum", owner = MIRROR)
        val CHILD_ANNOTATION: Scala3TypeRef = Scala3TypeRef("scala.annotation.internal", "Child")

        /** The real, production dotted name a suspend-derived DEFDEF's return type unions against --
         *  `kettle-runtime`'s own opaque type (Phase 50), referenced by name only (mirrors [MIRROR]'s own
         *  bare package-rooted reference pattern; see 51-RESEARCH.md's "Resolved" section for why the
         *  mangled companion this type's own `object` compiles to does not affect this type-position use). */
        val COROUTINE_SUSPENDED: Scala3TypeRef = Scala3TypeRef("dev.kettle.runtime", "CoroutineSuspended")

        /** `kotlin.coroutines.Continuation[T]`, referenced directly rather than via `kettle-runtime`'s own
         *  bare alias (51-CONTEXT.md's locked decision) -- a Scala consumer needs no `kettle-runtime` on its
         *  classpath just to declare/call a derived suspend signature. */
        fun continuation(result: Scala3TypeRef): Scala3TypeRef =
            Scala3TypeRef("kotlin.coroutines", "Continuation", typeArguments = listOf(result))

        fun array(element: Scala3TypeRef): Scala3TypeRef =
            Scala3TypeRef("scala", "Array", typeArguments = listOf(element))

        /** Scala 3's repeated-parameter type, `scala.<repeated>[T]` — the ONE type `T*` call syntax is
         *  gated on. Signature-only: it must never reach a JVM descriptor. */
        fun repeated(element: Scala3TypeRef): Scala3TypeRef =
            Scala3TypeRef("scala", "<repeated>", typeArguments = listOf(element))

        /** What dotc's own erasure turns a `scala.<repeated>[T]` parameter into at a call site — measured,
         *  not assumed. The module-facade forwarder's own descriptor must use this at the repeated
         *  position. */
        val SCALA_IMMUTABLE_SEQ: Scala3TypeRef = Scala3TypeRef("scala.collection.immutable", "Seq")

        fun typeParam(name: String): Scala3TypeRef =
            Scala3TypeRef(packageName = "", simpleName = name, isTypeParamRef = true)
    }
}

/**
 * A declaration-site type parameter: `TYPEPARAM <name> TYPEBOUNDS(<lower>, <upper>) [PRIVATE LOCAL]
 * [COVARIANT|CONTRAVARIANT]`.
 *
 * Defaults match Scala 3's own convention: unbounded parameters pickle `scala.Nothing` .. `scala.Any`.
 *
 * [additionalUpperBounds] holds bounds 2..n of a Kotlin type parameter with multiple upper bounds
 * (`where T : A, T : B`); [upperBound] stays the FIRST bound. An EMPTY list runs the pickler's exact
 * single-bound code path, so the single-upper-bound byte sequence is structurally identical. When
 * non-empty, the pickler emits a Scala 3 intersection upper bound (`T <: A & B`), a slot-dependent
 * encoding.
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
    /** True when this is a Kotlin `vararg` / Scala repeated parameter. [type] stays the ARRAY shape the
     *  real kotlinc host method's descriptor is computed from; only the PICKLED type tree becomes
     *  `scala.<repeated>[T]`, and only the module-facade forwarder's OWN descriptor becomes Seq-shaped. */
    val isVararg: Boolean = false,
) {
    init {
        require(name.isNotBlank()) { "Scala3Param needs a name" }
    }
}

/**
 * A method: `DEFDEF <name> <typeParams> (<params> | EMPTYCLAUSE | nothing) <returnType>`.
 *
 * [hasParamClause] exists as a separate flag because the two zero-param shapes pickle differently:
 *  - `def greet(): String`  -> one EMPTY parameter clause  -> `EMPTYCLAUSE` byte
 *  - `def name: String`     -> NO parameter clause at all  -> no byte
 * Collapsing the two would change the emitted signature.
 *
 * No body field — deliberately, and permanently. A body-less `DEFDEF` already satisfies method-body
 * fidelity for ordinary instance/companion methods: TASTY drives the CALLER's typechecking, while at
 * runtime the JVM resolves the call by descriptor against kotlinc's own real, already-correct `.class`
 * bytecode, which Kettle ships untouched alongside its TASTY sidecar. `match` exhaustiveness for a Scala 3
 * consumer is a property of the SEALED/`@Child` TYPE declaration, checked when scalac typechecks the
 * consumer's OWN source — not of the producing method's body tree, which no non-inline consumer ever
 * re-typechecks.
 *
 * Two boundary conditions stay out of scope: `inline` members ARE re-typechecked at the call site, so a
 * body-less `DEFDEF` would NOT suffice if inline support is ever picked up. And this only covers classes
 * carrying kotlinc's own real bytecode — it does NOT extend to Kettle's own synthesized module/facade stubs
 * (`KettleClassFileWriter.emptyClass()`), where a top-level or extension function called through
 * `Ext$package$` would otherwise throw `NoSuchFieldError: ... MODULE$` at runtime;
 * `dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking` closes that by building a real `MODULE$` plus
 * one thin `INVOKESTATIC`/`INVOKEVIRTUAL` forwarder per member into [jvmOwnerInternalName] /
 * [jvmOwnerIsStatic] below.
 *
 * [receiverParam] is parameter clause 1 of a Scala 3 extension method:
 *   receiver + zero own params -> PARAM(receiver), EMPTYCLAUSE, <returnType>, EXTENSION
 *   receiver + N own params    -> PARAM(receiver), SPLITCLAUSE, PARAM x N, <returnType>, EXTENSION
 * SPLITCLAUSE appears ONLY between the receiver clause and a NON-EMPTY own clause; EMPTYCLAUSE is already an
 * unambiguous tag and needs no separator before it. The EXTENSION modifier byte is written LAST, after the
 * return type — the same trailing-flags position `Scala3TreePickler.pickleClass()` already uses for
 * CASE/ENUM/SEALED/TRAIT/ABSTRACT. There is NO grouping construct: two Kotlin extension functions sharing a
 * receiver type each become one independent [Scala3DefDef] carrying its own receiver copy.
 */

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED trailing-default-suffix overload, deliberately scoped to a
 * strict trailing run of Kotlin-defaulted parameters — see `KotlinToScala3Mapper.mapFunction`'s own KDoc
 * for the full scope statement.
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
     * counted): bit `i` set means value-parameter `i` is dropped by this overload. One bit per dropped
     * parameter: a trailing run, or a single non-trailing index.
     */
    val mask: Int,
)

/**
 * The TASTY/JVM name of a constructor DEFDEF. A [Scala3DefDef] carrying this name in
 * [Scala3ClassDef.methods] is an AUXILIARY constructor overload — the PRIMARY constructor is still written
 * separately from [Scala3ClassDef.ctorParams] by `Scala3TreePickler.primaryConstructor`, which stays
 * byte-identical: a reduced-arity `Scala3DefDef` named `<init>` pickles as an ORDINARY Scala overload
 * through the pre-existing generic `Scala3TreePickler.defDef()` writer, exactly like every other
 * synthesized overload this file already models ([Scala3DefaultForward]/[Scala3CopyOverload]) — measured
 * to need no new writer, no new node kind, no new modifier flag.
 *
 * [Scala3DefDef.defaultForward] is REUSED for a constructor overload rather than adding a new marker type
 * — a constructor overload is distinguished purely by `name == CONSTRUCTOR_NAME`; when so,
 * `kettle-tasty-emitter`'s runtime backing (`CtorDefaultForwarderRuntimeBacking`) knows the forward targets
 * kotlinc's own real marker+mask `<init>` via `INVOKESPECIAL` constructor chaining, never a static
 * `$default` via `INVOKESTATIC` (a JVM `<init>` can never be `INVOKESTATIC`d).
 */
const val CONSTRUCTOR_NAME: String = "<init>"

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED PARTIAL-`copy` overload.
 *
 * [suppliedIndices] are the 0-indexed positions, in `Scala3ClassDef.ctorParams` order, of the constructor
 * parameters this overload DOES take as arguments; every other position is sourced at runtime from the
 * receiver's own current field value (`ALOAD 0; GETFIELD this.<name>`), exactly Scala's `copy` semantics
 * for an omitted argument.
 *
 * Deliberately NOT [Scala3DefaultForward]: that type's entire design assumes the omitted value comes from
 * `INVOKESTATIC <name>$default`, i.e. from kotlinc's own compiled default-computation. `copy` is
 * Kettle-synthesized from scratch; no kotlinc `copy$default$N` exists to forward to.
 *
 * Adds NO new TASTY shape: a reduced-arity [Scala3DefDef] pickles as an ordinary Scala overload through the
 * pre-existing generic `Scala3TreePickler.defDef()` writer, and the pickler never reads this field. It
 * exists purely as the signal `kettle-tasty-emitter`'s runtime backing needs.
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
     * BEFORE [receiverParam] and before [params].
     *
     * This targets a `using`-clause shape (one `GIVEN` flag byte on an ordinary `PARAM`), NOT the literal
     * `Foo ?=> R` context-function-VALUE shape (`scala.ContextFunction1` + a synthesized `LAMBDA`/nested-
     * `DEFDEF` + a `ContextResultCount` annotation). Both erase to the identical JVM descriptor and support
     * identical caller syntax — implicit `given` auto-supply AND explicit `f(using x)`.
     */
    val contextParams: List<Scala3Param> = emptyList(),
    val params: List<Scala3Param> = emptyList(),
    val hasParamClause: Boolean = true,
    /** JVM internal name of the real Kotlin class this method forwards to at runtime, or "" when unknown. */
    val jvmOwnerInternalName: String = "",
    /** True when [jvmOwnerInternalName]'s member is a JVM STATIC (a file facade) rather than an instance
     *  method on a Kotlin `object` singleton reached through its `INSTANCE` field. */
    val jvmOwnerIsStatic: Boolean = true,
    /**
     * Non-null ONLY on a SYNTHESIZED trailing-default-suffix overload: `KotlinToScala3Mapper.mapFunction`
     * builds one extra `Scala3DefDef` per dropped trailing default parameter, alongside the ordinary,
     * unchanged full-arity one (which always keeps this null). A `Scala3DefDef` with fewer [params] pickles
     * as an ordinary Scala overload through the EXISTING `Scala3TreePickler` machinery — this field adds NO
     * new TASTY shape and the pickler never reads it. It exists purely as the signal
     * `kettle-tasty-emitter`'s runtime backing needs to know it must synthesize a REAL forwarding method
     * body (load supplied params, push a dummy for each [Scala3DefaultForward.droppedParams],
     * `INVOKESTATIC` kotlinc's own real `<name>$default`) rather than relying on any real kotlinc-compiled
     * method of this exact (reduced) descriptor, which never exists.
     */
    val defaultForward: Scala3DefaultForward? = null,
    /**
     * Non-null ONLY on a SYNTHESIZED operator-alias forwarder: `KotlinToScala3Mapper.mapFunction` builds
     * one extra `Scala3DefDef`, alongside the ordinary Kotlin-named method (which always keeps this null),
     * when the Kotlin function carries `operator` and its name is one of the recognized aliasable
     * conventions (`plus` -> `+`, `get`/`invoke` -> `apply`, `set` -> `update`, ...). [operatorAlias] is the
     * ORIGINAL Kotlin method name to forward to — this `Scala3DefDef`'s own `name`/`params`/`returnType`/
     * `receiverParam`/`jvmOwner*` are otherwise IDENTICAL to the real method's (same descriptor), so
     * `kettle-tasty-emitter`'s runtime backing needs no dummy values or mask (unlike [defaultForward]) —
     * just a pure pass-through call to the real method under this different name.
     */
    val operatorAlias: String? = null,
    /**
     * Non-null ONLY on a SYNTHESIZED partial-`copy` overload: `CaseClassSynthesis` builds one extra
     * `Scala3DefDef` named `copy` per omittable constructor-parameter set, alongside the ordinary, unchanged
     * full-arity `copy` (which always keeps this null). A `Scala3DefDef` with fewer [params] pickles as an
     * ordinary Scala overload through the EXISTING `Scala3TreePickler` machinery — this field adds NO new
     * TASTY shape and the pickler never reads it. It exists purely as the signal `kettle-tasty-emitter`'s
     * runtime backing needs to know it must synthesize a REAL reduced-arity `copy` body sourcing every
     * omitted argument from `ALOAD 0; GETFIELD this.<field>` (Scala's own omitted-`copy`-argument
     * semantics), rather than relying on any real kotlinc-compiled method of this exact reduced descriptor,
     * which never exists (there is no kotlinc `copy$default$N` to forward to).
     */
    val copyOverload: Scala3CopyOverload? = null,
    /**
     * True when at least one parameter or the return type was a `@JvmInline value class` erased to its
     * underlying primitive/`String` by `Scala3TypeMapping.tableStakesValueClassUnderlying`. The real
     * kotlinc-compiled method this forwards to carries an undocumented `-<hash>` name-mangle keyed off the
     * erased value-class parameter shape, so `kettle-tasty-emitter`'s runtime-backing forwarder must
     * resolve the real host method name by scanning the compiled host `.class` (name-prefix + erased-
     * descriptor match) rather than trusting [name]. Adds NO new TASTY shape — the pickler never reads it;
     * the emitted signature already carries the erased underlying types.
     */
    val valueClassMangledHost: Boolean = false,
    /**
     * True when the real Kotlin method is genuinely abstract (`KFunctionDecl.isAbstract`, captured
     * correctly at both extraction front ends).
     *
     * Why the Scala-side tree needs this fact at all: real dotc's `TreeUnpickler.normalizeFlags` computes
     * the `Deferred` (abstract) flag PURELY from rhs (body) ABSENCE in the unpickled tree — never from any
     * explicit flags byte — for any non-constructor, non-`PARAM`-tagged term member:
     * `if (lacksDefinition && tag != PARAM) flags |= Deferred`, where `lacksDefinition` is driven by
     * `rhsIsEmpty`. Kettle never writes a body for any member (dispatch happens via runtime-backing
     * bytecode patches, never via a pickled tree), so EVERY derived method looked abstract to dotc
     * regardless of the real Kotlin source before this field existed. `Scala3TreePickler.defDef()` reads
     * this field to decide whether to emit a minimal placeholder rhs.
     *
     * Defaults to `false`, deliberately: every Kettle-SYNTHESIZED `Scala3DefDef` (a `copy`/`apply`/
     * `unapply`/`values()`/default-forward/operator-alias/constructor overload) is never abstract, and the
     * default preserves every existing and synthesized construction site's behaviour byte-for-byte.
     */
    val isAbstract: Boolean = false,
    /** Mirrors [dev.kettle.model.intermediate.KFunctionDecl.jvmMethodName] — the real compiled JVM method
     *  name when `@JvmName` made it diverge from the Kotlin source name, else null. */
    val jvmMethodName: String? = null,
    /**
     * Non-null ONLY on a suspend-derived DEFDEF: the trailing `using Continuation[T]` clause slot, written
     * by `Scala3TreePickler.defDef()` strictly AFTER [params] (the ordinary own clause) and BEFORE
     * [returnType] — the opposite end of the DEFDEF from [contextParams], which stays leading-only and
     * semantically distinct (real Kotlin `context(...)`, never suspend's `Continuation`). Its own
     * `SPLITCLAUSE`-vs-none separator follows the SAME rule [contextParams]' own leading clause already
     * uses (measured against a trailing clause specifically by `TrailingUsingClauseGroundTruthTest`,
     * 51-01-PLAN.md Task 1).
     */
    val trailingUsingParam: Scala3Param? = null,
    /**
     * True ONLY on a suspend-derived DEFDEF, cross-validated against [trailingUsingParam] below. Drives two
     * special cases nowhere else touches:
     *  - `Scala3TreePickler.defDef()`: pickles [returnType] wrapped as `ORtype(<returnType>,
     *    CoroutineSuspended)` instead of the bare type.
     *  - `VarargOverloadDisambiguation.descriptorsOf`: the computed descriptor's return component is
     *    hardcoded `Ljava/lang/Object;`, never derived from [returnType]'s own erasure rule (real dotc's
     *    own `T | CoroutineSuspended` erasure is unconditionally `Object` for every `T` — see
     *    51-RESEARCH.md's real-`dotc`-source proof), and [trailingUsingParam] is appended AFTER [params]
     *    when building the descriptor, mirroring how [contextParams] is already prepended BEFORE
     *    [receiverParam]/[params].
     */
    val isSuspend: Boolean = false,
    /**
     * True ONLY on a SYNTHESIZED value-class companion `apply(underlying: U): V` -- the sole construction
     * entry point a derived `@JvmInline value class` supports, present only when its primary constructor
     * is public. Adds NO new TASTY shape (an ordinary companion method through the existing pickler
     * machinery); it exists purely so `RuntimeBackingSpec`/`ValueClassRuntimeBacking` know this method's
     * real body must `INVOKESTATIC` the root class's `box-impl`, and so the facade-forwarder walk does not
     * ALSO try to forward it as an ordinary same-named companion method (which never exists on any real
     * compiled host).
     */
    val isValueClassConstructor: Boolean = false,
    /**
     * True ONLY when this def's own return type is a DIRECT, non-nullable `kotlin.Result<T>` reference --
     * a position real kotlinc compiles to a bare `java.lang.Object` (never `Lkotlin/Result;`, never a
     * `box-impl` call). `kettle-tasty-emitter`'s `DIRECT_BOX_BRIDGE` runtime backing reads this to
     * patch a real bridge method that calls the bare-`Object`-shaped host and boxes its raw result before
     * returning. Computed from the ORIGINAL `KTypeRef`, before nullability is dropped by `.toScala3()` --
     * a nullable or generic-argument-nested `Result` position stays `false` here, since kotlinc already
     * boxes those itself. Defaults to `false`, a no-op for every existing construction site.
     */
    val directBridgeReturn: Boolean = false,
    /**
     * 0-based indices into [params] (never [receiverParam]/[contextParams]) that are each a DIRECT,
     * non-nullable `kotlin.Result<T>` reference -- the parameter-position sibling of [directBridgeReturn].
     * `DIRECT_BOX_BRIDGE` unboxes each marked argument (`unbox-impl`) before forwarding it to the real,
     * bare-`Object`-shaped host method. Defaults to empty, a no-op for every existing construction site.
     * [RuntimeBackingSpec.DirectBoxBridge.paramBridgedIndices] re-expresses these against the FULL
     * context+receiver+params+trailing descriptor list, never against [params] alone -- see [directBridgeReceiver].
     */
    val directBridgeParamIndices: Set<Int> = emptySet(),
    /**
     * True only when [receiverParam] is a DIRECT, non-nullable `kotlin.Result<T>` reference -- the
     * receiver-position sibling of [directBridgeReturn]/[directBridgeParamIndices]. kotlinc compiles this
     * position to a bare `java.lang.Object` too, never a `box-impl` call, so `DIRECT_BOX_BRIDGE` must unbox
     * it before the real host call exactly like a marked value parameter. Defaults to `false`, a no-op for
     * every existing construction site.
     */
    val directBridgeReceiver: Boolean = false,
    /**
     * True for a `@JvmInline value class` member whose real compiled method does not exist under this
     * name and descriptor: static-only, or a name-mangled instance form. The emitter patches a real
     * instance method under this name that forwards to the real one.
     */
    val valueClassMemberBridge: Boolean = false,
) {
    init {
        require(name.isNotBlank()) { "Scala3DefDef needs a name" }
        require((trailingUsingParam != null) == isSuspend) {
            "$name: trailingUsingParam and isSuspend must be set together"
        }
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
        require(directBridgeParamIndices.all { it in params.indices }) {
            "$name: directBridgeParamIndices $directBridgeParamIndices must all index into params (size ${params.size})"
        }
        require(!directBridgeReceiver || receiverParam != null) {
            "$name: directBridgeReceiver needs a receiverParam"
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
     * consulted for a `Scala3ObjectDef.values` entry, i.e. a module/companion-level property).
     */
    val jvmOwnerInternalName: String = "",
    /** True when [jvmOwnerInternalName]'s member is a JVM STATIC (a file facade) rather than an instance
     *  method on a Kotlin `object` singleton reached through its `INSTANCE` field (mirrors
     *  [Scala3DefDef.jvmOwnerIsStatic]). */
    val jvmOwnerIsStatic: Boolean = true,
    /**
     * True for a Kotlin `var` property — a class-body one only; a primary-constructor `var` is a distinct
     * shape ([Scala3ClassDef.values]' own PARAM/CASEaccessor encoding, not this VALDEF one) not affected by
     * this field. Real scalac pickles a class-body `var x: T` as a `MUTABLE`-flagged VALDEF (this flag)
     * PLUS a SEPARATE sibling `DEFDEF x_= (x$1: T): Unit`, flagged both `MUTABLE` and
     * `FIELDaccessor` — [Scala3TreePickler.classDef] emits that second DEFDEF only when this is true.
     */
    val isMutable: Boolean = false,
    /**
     * True when the real Kotlin property is genuinely abstract (`KPropertyDecl.isAbstract`; same mechanism
     * as [Scala3DefDef.isAbstract] — see that field's KDoc for the full `normalizeFlags` rationale).
     * `Scala3TreePickler.valDef()` reads this field to decide whether to emit a minimal placeholder rhs.
     *
     * Defaults to `false`, deliberately, preserving every existing and synthesized construction site
     * (mirrors [Scala3DefDef.isAbstract]'s own default rationale).
     *
     * Only matters for a PLAIN-class constructor `val`/class-body property pickled through THIS
     * `VALDEF`-tagged path. A `data class` constructor accessor is NOT affected — it routes through
     * `Scala3ClassDef.caseAccessors` and the TASTY `PARAM` tag instead, which `normalizeFlags`' own
     * `tag != PARAM` guard structurally exempts regardless of flags (which is why case classes have always
     * worked correctly here).
     */
    val isAbstract: Boolean = false,
    /** Mirrors [dev.kettle.model.intermediate.KPropertyDecl.jvmGetterName] — null means kotlinc compiled NO
     *  getter (the `@JvmField`-hoisted shape). Read by `RuntimeBackingSpec` to decide whether this value's
     *  facade forwarder reads a real static FIELD or calls a real getter METHOD. */
    val jvmGetterName: String? = null,
    /** Mirrors [dev.kettle.model.intermediate.KPropertyDecl.jvmFieldName]. */
    val jvmFieldName: String? = null,
    /** Real JVM accessor name when it differs from [name] (e.g. `getContext`); emitted as `@targetName`. */
    val targetName: String? = null,
    /**
     * True for a `@JvmInline value class` property whose real compiled getter does not exist as a real
     * instance-dispatchable form on the root class: static-only (`kotlin.Result.isFailure`, compiled
     * `isFailure-impl(Object): Boolean`, no instance twin). Mirrors [Scala3DefDef.valueClassMemberBridge]
     * -- a property is read-only (zero-arg getter), so it needs none of that field's method-specific
     * param/receiver/suspend gap checks, only the same "no real instance form exists under this name"
     * fact. The emitter patches a real instance method under this name that forwards to the real one.
     */
    val valueClassMemberBridge: Boolean = false,
) {
    init {
        require(name.isNotBlank()) { "Scala3ValDef needs a name" }
    }
}

/** One Scala 3 enum case, emitted as a `val` in the enum's companion. */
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
 *    `val` in the enum's companion. Pickles as `TERMREF <name> -> THIS -> TYPEREF <owner>$`.
 *  - [termArgumentPackage] + [termArgumentName]: a TOP-LEVEL term, e.g. a Kotlin `object` sealed subtype.
 *    Pickles as `TERMREF <name> -> TERMREFpkg <package>`.
 *  - [typeArgument]: a TYPE child, e.g. a case-class sealed subtype. Pickles as the ordinary
 *    `TYPEREF <simple> -> TERMREFpkg <package>` pair.
 *
 * Reusing the enum (term) shape for a class child would emit a `TERMREF` where dotc expects a `TYPEREF`.
 * Every shape is described BY NAME; the pickler never writes dotc's address back-references (see
 * Scala3TreePickler's class KDoc, invariant 1).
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
 * Parent encoding:
 *  - a class writes [classParent] as an `APPLY` constructor call, then each [traitParents] entry as an
 *    `IDENTtpt`
 *  - a trait writes its single parent as a BARE type and has no [classParent] at all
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
     * True for a derived `@JvmInline value class` root -- forced [isAbstract], real `<init>` JVM-private,
     * constructed (if at all) only through a companion `apply` forwarding to the real `box-impl` static
     * factory. `RuntimeBackingSpec.allFor` reads this to know a companion `apply` member marked
     * [Scala3DefDef.isValueClassConstructor] needs its bytecode body patched to `box-impl`, not treated as
     * an ordinary forwarder.
     */
    val isValueClass: Boolean = false,
    /**
     * True when a primary-constructor parameter erased through a value class; kotlinc makes that
     * constructor private, pairing it with a public synthetic `DefaultConstructorMarker` twin only Kotlin
     * callers use. Never set for a value class's own ctor param (always unerased) or for an enum (never set).
     */
    val valueClassErasedCtor: Boolean = false,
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
                "on an enum root or a sealed root"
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
    /** The alias's own type-parameter names, e.g. `["T"]` for `type AtomicRef[T] = AtomicReference[T]`.
     *  Empty for a monomorphic alias (`type Lock = ReentrantLock`), which keeps the original byte path. */
    val typeParams: List<String> = emptyList(),
) {
    init {
        require(name.isNotBlank()) { "Scala3TypeAlias needs a name" }
        require(typeParams.toSet().size == typeParams.size) {
            "$name has duplicate type parameter names: $typeParams"
        }
    }
}

/**
 * An object / module: the `VALDEF <name> ... OBJECT` + `TYPEDEF <name>$ TEMPLATE(...) OBJECT` pair.
 *
 * [isSynthetic] is true for the `<File>$package` facade that holds a Kotlin file's top-level declarations;
 * scalac flags that module `SYNTHETIC` and resolves its members as package members.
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
     * facade for a `$package` object, or `<pkg>/<simpleName>` for a plain Kotlin `object`. Used as the
     * default forwarding host by `ModuleFacadeRuntimeBacking` when a member's own
     * [Scala3DefDef.jvmOwnerInternalName] is empty.
     */
    val jvmFacadeInternalName: String = "",
    /**
     * Classes declared inside the Kotlin OUTER class's body (`Either.Left`, `Ior.Both`), emitted as
     * TYPEDEF members of THIS object's module-class TEMPLATE — chosen over literal class-body nesting
     * because a reference to an object member reuses the already-proven
     * `TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg` shape, while a reference to a
     * class-body-nested type would need a `SELECTtpt` type projection Kettle does not implement.
     *
     * A nested class's own `packageName` is its ENCLOSING PACKAGE and its `simpleName` is the bare inner
     * name (`Left`, never `Either.Left`); its [Scala3ClassDef.owner] names this object.
     */
    val nestedClasses: List<Scala3ClassDef> = emptyList(),
    /**
     * Each [nestedClasses] entry's OWN companion, carrying its `apply`/`unapply`/`copy` surface, PLUS
     * `Mirror.Product` only when that nested class has zero type params (Kettle does not yet emit the
     * generic-Mirror TASTY shape). Emitted as the `VALDEF <Inner>` + `TYPEDEF <Inner>$` half of the triple
     * `TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$)`.
     *
     * An entry may ALSO be a standalone nested SINGLETON with no `nestedClasses` sibling — a Kotlin
     * `object`/`data object` that is a sealed-hierarchy child declared in its parent's class body (http4k's
     * real `sealed class BodyMode { data object Memory }` shape, and equally a `sealed interface`-parented
     * one, e.g. `ServerConfig.StopMode`). It is emitted as a plain Scala 3 `object` member of the parent's
     * companion, never a `case object`. Such an entry is distinguished from a malformed/mismatched one by
     * its OWN [methods]: a standalone nested singleton is routed through `mapObjectDef`, which never
     * synthesises a GENUINE `apply`/`unapply`, whereas a nested class's own companion (the pre-existing
     * paired shape — `kettle-mapper`'s own `nestedCaseCompanion`) ALWAYS carries a synthesised `apply` via
     * `CaseClassSynthesis.companionMembers`, unconditionally, with [Scala3DefDef.operatorAlias] left `null`
     * (it is a real entity, not a forwarder).
     *
     * A standalone nested singleton CAN legitimately carry a method NAMED `"apply"` without being an
     * orphaned companion — e.g. a Kotlin `operator fun invoke(...)` forwarded through the operator-alias
     * mechanism (`KotlinToScala3Mapper.OPERATOR_ALIAS_MAP["invoke"] = "apply"`) to a Scala method literally
     * named `"apply"`, which is a genuine business method, not case-class synthesis. The discriminator
     * therefore checks [Scala3DefDef.operatorAlias] is `null` on the `"apply"` method, not merely its name:
     * `CaseClassSynthesis`'s own `apply` NEVER sets `operatorAlias`, while an operator-alias forwarder
     * ALWAYS does (`operatorAlias = fn.name`, i.e. `"invoke"` or `"get"`). A `classParent`-based check was
     * considered and rejected: it would misclassify a legitimate standalone singleton whose sealed parent
     * is a `sealed interface` (no `classParent`, only a `traitParents` entry) as a malformed/mismatched
     * entry. See the `init` block below for the exact check.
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
        // Every nestedObjects entry is EITHER (a) a nested class's own companion (paired with a same-named
        // nestedClasses entry, ALWAYS carrying a synthesised `apply`) OR (b) a standalone nested singleton
        // (NEVER carrying a GENUINE `apply` — see [nestedObjects]'s own KDoc above for why
        // `operatorAlias == null` rather than mere method-name is the safe discriminator).
        val nestedClassNames = nestedClasses.map { it.simpleName }.toSet()
        val unpaired = nestedObjects.filterNot { it.simpleName in nestedClassNames }
        val unpairedLooksLikeOrphanedCompanion = unpaired.filter {
            it.methods.any { m ->
                m.name == "apply" &&
                    m.operatorAlias == null
            }
        }
        require(unpairedLooksLikeOrphanedCompanion.isEmpty()) {
            "$simpleName has a nestedObjects entry with no matching nestedClasses entry, but it carries a " +
                "GENUINE (non-operator-alias) synthesised 'apply' -- it looks like an orphaned case-class " +
                "companion, not a standalone nested singleton (a real standalone singleton never carries a " +
                "genuine apply/unapply): ${unpairedLooksLikeOrphanedCompanion.map { it.simpleName }}"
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
 * A class and its companion object share ONE `.tasty`, so a source unit carries an optional [classDef] and
 * an optional [objectDef] under a shared [rootName]. Companionship in TASTY is same-package + same-name +
 * same file; there is no link node.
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
