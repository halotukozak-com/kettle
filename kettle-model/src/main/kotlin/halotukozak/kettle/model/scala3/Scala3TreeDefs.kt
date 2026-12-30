package halotukozak.kettle.model.scala3

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyList
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.plus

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
public data class Scala3TypeParam(
    val name: NonEmptyString,
    val variance: Scala3Variance = Scala3Variance.INVARIANT,
    val lowerBound: Scala3TypeRef = Scala3TypeRef.NOTHING,
    val upperBound: Scala3TypeRef = Scala3TypeRef.ANY,
    val additionalUpperBounds: List<Scala3TypeRef> = [],
    /** The bound dotc erases this METHOD type parameter to when it differs from [upperBound], the bound kotlinc
     *  erases to: several interface bounds, where scalac picks one by its own rule. Null when both agree. */
    val scalaErasure: Scala3TypeRef? = null,
    /** True for a CLASS type parameter with several interface bounds whose dotc erasure would differ from the first
     *  bound kotlinc erases to. The emitter marks the file as Scala 2 sourced, which erases to the first bound. */
    val needsScala2Erasure: Boolean = false,
)

/** One value parameter: `PARAM <name> <type tpt>`. */
public data class Scala3Param(
    val name: NonEmptyString,
    val type: Scala3TypeRef,
    /** True when this is a Kotlin `vararg` / Scala repeated parameter. [type] stays the ARRAY shape the
     *  real kotlinc host method's descriptor is computed from; only the PICKLED type tree becomes
     *  `scala.<repeated>[T]`, and only the module-facade forwarder's OWN descriptor becomes Seq-shaped. */
    val isVararg: Boolean = false,
    /** True when scalac must find a default getter for this parameter: pickled as `HASDEFAULT`. */
    val hasDefault: Boolean = false,
)

/*
 * A method: `DEFDEF <name> <typeParams> (<params> | EMPTYCLAUSE | nothing) <returnType>`.
 *
 * `hasParamClause` is separate because the two zero-param shapes pickle differently: `def greet(): String`
 * emits one EMPTYCLAUSE byte, `def name: String` emits none. Collapsing them changes the signature.
 *
 * No body field, permanently: TASTY drives the caller's typechecking; the JVM resolves the call by
 * descriptor against kotlinc's own untouched `.class` bytecode. `match` exhaustiveness is a property of
 * the consumer's own SEALED/`@Child` type declaration, not of the producing method's body, which no
 * non-inline consumer re-typechecks. Exceptions: `inline` members ARE re-typechecked at the call site, and
 * Kettle's own synthesized module/facade stubs (`KettleClassFileWriter.emptyClass()`) need a real `MODULE$`
 * plus per-member forwarders (`ModuleFacadeRuntimeBacking`) or a top-level call throws `NoSuchFieldError`.
 *
 * `receiverParam` is extension-method parameter clause 1: zero own params ->
 * `PARAM(receiver), EMPTYCLAUSE, <returnType>, EXTENSION`; N own params -> `PARAM(receiver), SPLITCLAUSE,
 * PARAM x N, <returnType>, EXTENSION`. SPLITCLAUSE separates the receiver clause from a non-empty own
 * clause only. EXTENSION is written last, like `Scala3TreePickler.pickleClass()`'s other trailing flags.
 * No grouping construct: each extension function becomes its own [Scala3DefDef] with its own receiver copy.
 */

/**
 * What a [Scala3DefDef] IS beyond an ordinary, unmodified-from-Kotlin method: exactly one of these kinds,
 * carried in [Scala3DefDef.synthesis] (`null` for an ordinary method). A sealed type makes "exactly one of
 * these, or none" a property of the type itself rather than a set of require()s cross-checking four
 * separately-nullable fields for mutual exclusion.
 */
public sealed interface Scala3DefDefSynthesis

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
public class Scala3DefaultForward(
    public val droppedParams: NonEmptyList<Scala3Param>,
    /**
     * Bitmask over ALL of the original function's value parameters (0-indexed, receiver/context NOT
     * counted): bit `i` set means value-parameter `i` is dropped by this overload. One bit per dropped
     * parameter: a trailing run, or a single non-trailing index.
     */
    public val mask: Int,
    /**
     * Original-position indices (the same space as [mask]) of dropped parameters that are a direct,
     * non-nullable `kotlin.Result`: kotlinc compiles those positions of `<name>$default` as bare `Object`.
     */
    public val droppedDirectResultIndices: Set<Int> = [],
    /**
     * True for a constructor overload that forwards to a secondary constructor: its real marker-and-mask
     * `<init>` takes the declared parameter types, not the erased types of a bridged primary constructor.
     */
    public val targetsSecondaryConstructor: Boolean = false,
    /**
     * True for a constructor overload of an inner class: its first parameter is the outer instance, which is
     * never dropped and takes no bit of kotlinc's own mask, so [mask] is shifted by one position.
     */
    public val leadingOuter: Boolean = false,
    /**
     * Where the declaration this overload omits a parameter of is written, set when a collision between two
     * omission overloads of that declaration is left for the pass over the whole owner to refuse, which no longer
     * knows the declaration.
     */
    public val declaredAt: KSourceLocation? = null,
) : Scala3DefDefSynthesis {
    public fun declaredAt(location: KSourceLocation): Scala3DefaultForward = Scala3DefaultForward(
        droppedParams,
        mask,
        droppedDirectResultIndices,
        targetsSecondaryConstructor,
        leadingOuter,
        location,
    )
}

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED curried `inline` overload of an ordinary method whose last
 * parameter is a function (a Kotlin trailing lambda): `body("c") { b => ... }` next to the flat
 * `body("c", b => ...)`. The [Scala3DefDef.params] are the leading clause, [trailing] is the second clause's single
 * `inline` parameter, and the body is a plain call of the flat method with the same arguments. The def is
 * `inline`, so scalac expands it at the call site and no JVM method, forwarder or runtime backing exists for it;
 * the flat method it calls is the real host method.
 */
public class Scala3CurriedInline(
    public val trailing: Scala3Param,
    /** The parameter the twin declares in place of [trailing]: `A => Suspend[R]` for a `suspend (A) -> R` one. */
    public val declaredTrailing: Scala3Param = trailing,
    /** Wraps the declared trailing argument into the flat method's `suspend` function type, when it was swapped. */
    public val suspendAdapter: Scala3SuspendAdapter? = null,
) : Scala3DefDefSynthesis

/**
 * Marks a [Scala3DefDef] as the `inline` face of a reified function that reads its type from the generic superclass of
 * an object expression: the body creates that object where the call is written, with primitive type arguments boxed,
 * and passes it to [flatName]. [evidence] holds the superclass of each reified parameter, in declaration order, each
 * applied to its type parameter; one object is created for each, inside a nested match on that type.
 */
public class Scala3CapturedSuperclassInline(
    public val flatName: NonEmptyString,
    public val evidence: List<Scala3TypeRef>,
) : Scala3DefDefSynthesis

/**
 * Marks a [Scala3DefDef] as the `inline` face of a reified function whose host body asks for `typeOf`: its signature
 * names no `KTypeOf`, and its body calls [flatName], the sibling that takes the evidence, with the `KTypeOf` given of
 * each of [evidenceTypeParams] spelled out. Only a call of the `inline` method needs `kettle-runtime-reflect`; the other
 * overloads of the name resolve without it.
 */
public class Scala3KTypeInline(
    public val flatName: NonEmptyString,
    public val evidenceTypeParams: List<NonEmptyString>,
) : Scala3DefDefSynthesis

/**
 * One parameter of a flat method that kotlinc compiled from a `suspend (A) -> R` function type, which Scala sees as
 * `Function2[A, Continuation[R], Object]`. The twin takes `A => Suspend[R]` there instead and wraps it with
 * `halotukozak.kettle.runtime.<adapter>[<typeArguments>]` before the flat call.
 */
public data class Scala3SuspendAdapter(
    val paramIndex: Int,
    val adapter: NonEmptyString,
    val typeArguments: List<Scala3TypeRef>,
)

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED `inline` overload of an ordinary method with `suspend` function-type
 * parameters: [Scala3DefDef.params] declare `A => Suspend[R]` at each of [adapters] and the body is the flat call with
 * each such argument wrapped by its adapter. The def is `inline`, so it leaves no JVM method; [flatParams] are the
 * parameters of the flat method it calls, which the pickler needs to spell that method's signed name.
 */
public class Scala3SuspendLambdaInline(
    public val flatParams: List<Scala3Param>,
    public val adapters: NonEmptyList<Scala3SuspendAdapter>,
) : Scala3DefDefSynthesis

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED operator-alias forwarder: [realMethodName] is the ORIGINAL
 * Kotlin method name to forward to — this `Scala3DefDef`'s own `name`/`params`/`returnType`/
 * `receiverParam`/`jvmOwner*` are otherwise IDENTICAL to the real method's (same descriptor), so
 * `kettle-tasty-emitter`'s runtime backing needs no dummy values or mask (unlike [Scala3DefaultForward]) —
 * just a pure pass-through call to the real method under this different name.
 */
public class Scala3OperatorAlias(public val realMethodName: NonEmptyString) : Scala3DefDefSynthesis

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED value-class companion `apply(underlying: U): V` -- the sole
 * construction entry point a derived `@JvmInline value class` supports, present only when its primary
 * constructor is public. Adds NO new TASTY shape (an ordinary companion method through the existing
 * pickler machinery); it exists purely so `RuntimeBackingSpec`/`ValueClassRuntimeBacking` know this
 * method's real body must `INVOKESTATIC` the root class's `box-impl`, and so the facade-forwarder walk
 * does not ALSO try to forward it as an ordinary same-named companion method (which never exists on any
 * real compiled host).
 */
public object Scala3ValueClassConstructor : Scala3DefDefSynthesis

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED reduced-arity companion `apply` of a data class with a defaulted
 * primary-constructor parameter: `Point(1)` for `data class Point(val x: Int, val y: Int = 2)`. It mirrors the
 * reduced-arity `<init>` overload described by [forward], and its runtime body constructs the root class through
 * kotlinc's own marker+mask `<init>` the same way that constructor overload does. Adds NO new TASTY shape (an
 * ordinary companion overload through the existing pickler machinery); the facade-forwarder walk skips it because
 * no real compiled host declares such an `apply`.
 */
public class Scala3CtorDefaultApply(public val forward: Scala3DefaultForward) : Scala3DefDefSynthesis

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED `apply` on the class of a Kotlin companion object whose bare owner name is
 * a value: `Owner(...)` then resolves to this `apply`, and its runtime body allocates the owner through the
 * constructor with the same parameter list.
 */
public object Scala3ConstructorApply : Scala3DefDefSynthesis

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
public class Scala3CopyOverload(public val suppliedIndices: List<Int>) : Scala3DefDefSynthesis {
    init {
        require(suppliedIndices == suppliedIndices.sorted()) {
            "copyOverload.suppliedIndices must be in ascending constructor-parameter order, got $suppliedIndices"
        }
    }
}

/**
 * Marks a [Scala3DefDef] as the default getter `<method>$default$<N>` of the parameter at [parameterIndex] (0-based) of
 * a method whose [Scala3Param.hasDefault] is set. It pickles as a body-less member whose name is the `DEFAULTGETTER`
 * form scalac expects, flagged `SYNTHETIC`; the runtime backing supplies the real method.
 */
public class Scala3DefaultGetter(public val method: NonEmptyString, public val parameterIndex: Int) :
    Scala3DefDefSynthesis {
    init {
        require(parameterIndex >= 0) { "default getter parameter index must not be negative, got $parameterIndex" }
    }
}

/**
 * The trailing `using Continuation[T]` clause of a suspend-derived [Scala3DefDef], written by
 * `Scala3TreePickler.defDef()` strictly AFTER [Scala3DefDef.params] (the ordinary own clause) and BEFORE
 * [Scala3DefDef.returnType] — the opposite end of the DEFDEF from [Scala3DefDef.contextParams], which
 * stays leading-only and semantically distinct (real Kotlin `context(...)`, never suspend's
 * `Continuation`). [Scala3DefDef.suspendClause] being non-null IS the suspend signal — there is no
 * separate boolean to keep paired with it.
 */
public class SuspendClause(public val param: Scala3Param, public val boxedReturn: SuspendBoxedReturn? = null)

/**
 * Marks a suspend function whose return type is a `@JvmInline` value class over a reference type. kotlinc
 * returns the bare underlying value when the call completes without suspending and the value class box only
 * after a suspension, so the runtime forwarder must box the bare value itself. The box class is
 * [Scala3DefDef.returnType]; [rootUnderlying] is the type `box-impl` takes (the root of a nested chain).
 * [nullableReturn] is true when the declared return is nullable, in which case a `null` result is an absent
 * value and stays `null` instead of being boxed.
 */
public data class SuspendBoxedReturn(val rootUnderlying: Scala3TypeRef, val nullableReturn: Boolean)

/** A Scala 3 member whose runtime backing forwards to a member of a real Kotlin JVM class. */
internal sealed interface Scala3JvmBackedMember {
    /** True when the forwarded-to member is a JVM STATIC (a file facade) rather than an instance method on a
     *  Kotlin `object` singleton reached through its `INSTANCE` field. */
    public val jvmOwnerIsStatic: Boolean
}

/**
 * One method signature. Its fields have two different readers:
 * - TASTY shape: [name], [returnType], [typeParams], [receiverParam], [contextParams], [params],
 *   [hasParamClause], [isAbstract] and [suspendClause] are read by `Scala3TreePickler.defDef()`, whose KDoc
 *   (and its helpers' KDoc) carries the encoding rationale.
 * - Runtime backing: [jvmOwnerInternalName], [jvmOwnerIsStatic], [synthesis], [valueClassMangledHost],
 *   [jvmMethodName], [directBridgeReturn], [directBridgeParamIndices], [directBridgeReceiver] and
 *   [valueClassMemberBridge] are never read by the pickler. `RuntimeBackingSpecBuilders` (kettle-tasty-emitter)
 *   turns them into the bytecode patches that forward to the real compiled Kotlin method. Each defaults to
 *   its no-op value, so a construction site sets only the ones that apply.
 */
public data class Scala3DefDef(
    val name: NonEmptyString,
    val returnType: Scala3TypeRef,
    val typeParams: List<Scala3TypeParam> = [],
    val receiverParam: Scala3Param? = null,
    /**
     * Scala 3 CONTEXTUAL parameters — the `using` clause of `def f(using logger: Logger)(name: String): R` —
     * a leading clause of `GIVEN`-flagged `PARAM`s BEFORE [receiverParam] and [params]. This is the
     * `using`-clause shape, not the `Foo ?=> R` context-function-value shape; both erase to the identical
     * JVM descriptor and support identical caller syntax.
     */
    val contextParams: List<Scala3Param> = [],
    /**
     * True when [contextParams] join the trailing `using` clause, after [params], so Scala can choose between
     * overloads that omit defaults. The compiled method keeps kotlinc's order, so the emitter adds an adapter.
     */
    val usingLast: Boolean = false,
    val params: List<Scala3Param> = [],
    /**
     * Indices into [params] where a further parameter clause starts, besides the one that always follows a
     * repeated parameter that is not the last: `f(x)(rest*)(block)` is `[1, 2]` over `[x, rest, block]`.
     */
    val splitBefore: List<Int> = [],
    val hasParamClause: Boolean = true,
    /** JVM internal name of the real Kotlin class this method forwards to at runtime, or `null` when unknown. */
    val jvmOwnerInternalName: JvmInternalName? = null,
    override val jvmOwnerIsStatic: Boolean = true,
    /**
     * What this `Scala3DefDef` is beyond an ordinary, unmodified-from-Kotlin method, or `null` for an
     * ordinary one: exactly one of [Scala3DefaultForward]/[Scala3OperatorAlias]/[Scala3CopyOverload]/
     * [Scala3ValueClassConstructor], selecting which forwarding body the runtime backing synthesizes. It adds
     * no TASTY shape: the def pickles as an ordinary method or overload. An operator alias of a method whose host
     * is name-mangled ([valueClassMangledHost]) or bridged keeps those markers and is backed by the same kind of
     * entry as its primary, under the alias name and the real method's name.
     */
    val synthesis: Scala3DefDefSynthesis? = null,
    /**
     * True when a parameter or the return type is a `@JvmInline value class` erased to its underlying
     * primitive/`String` by `Scala3TypeMapping.tableStakesValueClassUnderlying`. kotlinc name-mangles such a
     * method (`-<hash>`), so the runtime backing resolves the real host method by scanning the compiled host
     * `.class` (name prefix plus erased-descriptor match) rather than trusting [name]. For an operator alias
     * [name] is the symbolic name, so the prefix is [Scala3OperatorAlias.realMethodName].
     */
    val valueClassMangledHost: Boolean = false,
    /**
     * True when the real Kotlin method is genuinely abstract (`KFunctionDecl.isAbstract`). Kettle pickles no
     * method bodies, so `Scala3TreePickler.defDef()` writes a placeholder rhs unless this is set; see
     * `pickleDefDefRhsPlaceholder`'s KDoc for the dotc rule that makes this necessary. Every
     * Kettle-synthesized `Scala3DefDef` (`copy`/`apply`/`unapply`/`values()`/default-forward/operator-alias/
     * constructor overload) is concrete, hence the `false` default.
     */
    val isAbstract: Boolean = false,
    /** Mirrors [halotukozak.kettle.model.intermediate.KFunctionDecl.jvmMethodName] — the real compiled JVM method
     *  name when `@JvmName` made it diverge from the Kotlin source name, else null. */
    val jvmMethodName: NonEmptyString? = null,
    /**
     * The real JVM name of a class or interface member whose Scala name differs from it (an extension property's
     * `value` over `getValue`), pickled as `@targetName` so a call site links to the compiled method directly. Null
     * for every other member, and for a facade member, whose forwarder is generated under the Scala name.
     */
    val targetName: NonEmptyString? = null,
    /**
     * Non-null ONLY on a suspend-derived DEFDEF; `suspendClause != null` IS the suspend signal. Read by:
     *  - `Scala3TreePickler.defDef()`: pickles [returnType] wrapped as `ORtype(<returnType>,
     *    CoroutineSuspended)` instead of the bare type.
     *  - `VarargOverloadDisambiguation.descriptorsOf`: the descriptor's return component is
     *    `Ljava/lang/Object;` (real dotc erases `T | CoroutineSuspended` to `Object` for every `T`), and
     *    [SuspendClause.param] is appended AFTER [params], mirroring how [contextParams] is prepended
     *    BEFORE [receiverParam]/[params].
     */
    val suspendClause: SuspendClause? = null,
    /**
     * True ONLY when this def's own return type is a DIRECT, non-nullable `kotlin.Result<T>` reference --
     * a position real kotlinc compiles to a bare `java.lang.Object` (never `Lkotlin/Result;`, never a
     * `box-impl` call). The `DIRECT_BOX_BRIDGE` runtime backing patches a bridge method that calls the
     * bare-`Object`-shaped host and boxes its raw result. Computed from the ORIGINAL `KTypeRef`, before
     * `.toScala3()` drops nullability: a nullable or generic-argument-nested `Result` stays `false`, since
     * kotlinc boxes those itself.
     */
    val directBridgeReturn: Boolean = false,
    /**
     * True when the bridged return of [directBridgeReturn] is a NULLABLE generic value class over a non-null
     * reference type: kotlinc erases it to the nullable underlying type, so the bridge returns null for a null
     * host result and boxes only a non-null one.
     */
    val directBridgeReturnNullable: Boolean = false,
    /**
     * 0-based indices into [params] (never [receiverParam]/[contextParams]) that are each a DIRECT,
     * non-nullable `kotlin.Result<T>` reference -- the parameter-position sibling of [directBridgeReturn].
     * `DIRECT_BOX_BRIDGE` unboxes each marked argument (`unbox-impl`) before forwarding it to the real,
     * bare-`Object`-shaped host method.
     * `RuntimeBackingSpec.DirectBoxBridge.paramBridgedIndices` re-expresses these against the FULL
     * context+receiver+params+trailing descriptor list, never against [params] alone -- see [directBridgeReceiver].
     */
    val directBridgeParamIndices: Set<Int> = [],
    /**
     * The subset of [directBridgeParamIndices] that is a NULLABLE generic value class over a non-null reference type:
     * kotlinc passes the bare underlying value or null, so `DIRECT_BOX_BRIDGE` forwards a null argument unchanged and
     * unboxes only a box.
     */
    val directBridgeNullableParamIndices: Set<Int> = [],
    /**
     * True only when [receiverParam] is a DIRECT, non-nullable `kotlin.Result<T>` reference -- the
     * receiver-position sibling of [directBridgeReturn]/[directBridgeParamIndices]. kotlinc compiles this
     * position to a bare `java.lang.Object` too, so `DIRECT_BOX_BRIDGE` unboxes it before the real host call
     * exactly like a marked value parameter.
     */
    val directBridgeReceiver: Boolean = false,
    /**
     * 0-based indices into [contextParams] that are each a bridged non-null generic value class: kotlinc compiles
     * a context parameter to a leading host parameter of the underlying type, so `DIRECT_BOX_BRIDGE` unboxes
     * each marked argument before forwarding it. The underlying type is keyed by [contextBridgeKey].
     */
    val directBridgeContextIndices: Set<Int> = [],
    /**
     * True for a `@JvmInline value class` member whose real compiled method does not exist under this
     * name and descriptor: static-only, or a name-mangled instance form. The emitter patches a real
     * instance method under this name that forwards to the real one.
     */
    val valueClassMemberBridge: Boolean = false,
    /**
     * True for an open member of an ordinary class or an interface whose signature holds a class derived as a Scala
     * `AnyVal` class: Scala links the typed name and kotlinc compiled the name-mangled host, which the emitter reaches
     * through a bridge in both directions, so an override on either side is called by both.
     */
    val anyValDispatch: Boolean = false,
    /**
     * The Kotlin source name of a [valueClassMangledHost] method whose Scala [name] differs from it -- a top-level
     * factory re-homed as companion `apply`. The runtime backing scans the host for `<hostSourceName>-<hash>`;
     * null means [name] is that prefix.
     */
    val hostSourceName: NonEmptyString? = null,
    /**
     * The reified type parameters of a Kotlin `inline fun <reified T>` whose host body is rewritten into a
     * `ClassTag`-taking variant. Each gets one entry of [reifiedTagParams], a trailing `using ClassTag[T]`
     * clause (`def f[T: ClassTag](...)`) that the real host method does not take.
     */
    val reifiedClassParams: List<NonEmptyString> = [],
    /**
     * The subset of [reifiedClassParams] whose evidence is a `KTypeOf[T]` (the opaque `kotlin.reflect.KType`) in
     * place of a `ClassTag[T]`: the host body asks `typeOf` for them. Their evidence sits at the same position of
     * [reifiedTagParams] as a `ClassTag` would.
     */
    val reifiedKTypeParams: List<NonEmptyString> = [],
    /**
     * The superclass of the object expression (`object : Super<T>() {}`) whose instance replaces the evidence of each
     * reified parameter it names: the call site creates it and passes it in.
     */
    val reifiedCapturedSuperclasses: Map<NonEmptyString, Scala3TypeRef> = emptyMap(),
    /**
     * The compiled overload this reified `suspend` variant calls after building its extra parameter from the evidence;
     * see [halotukozak.kettle.model.intermediate.KFunctionDecl.reifiedDelegateDescriptor]. Null when the variant replays the host body.
     */
    val reifiedDelegateDescriptor: Descriptor? = null,
    /**
     * True when the IR showed this reified `suspend` variant to be a delegation to a same-named overload; see
     * [halotukozak.kettle.model.intermediate.KFunctionDecl.reifiedDelegatesToOverload]. A host that does not pair
     * with that overload after compilation is refused.
     */
    val reifiedDelegatesToOverload: Boolean = false,
    /**
     * The package this method is qualified-private to (`private[pkg] def`), or null for an unrestricted method.
     * Pickled as `PRIVATEqualified` over a reference to the package, so scalac rejects a caller outside it;
     * the compiled method itself stays public.
     */
    val privateWithin: NonEmptyString? = null,
    /**
     * True for a Kotlin `protected` method, pickled as `PROTECTED` so a Scala subclass can call and override it
     * while any other caller is refused. The compiled method stays `protected` on the JVM, which also lets
     * same-package code in; Scala's `protected` does not.
     */
    val isProtected: Boolean = false,
    /**
     * True for an open concrete Kotlin member that Kotlin callers reach through another method than the typed one,
     * because a value class occurs in its signature, and whose runtime backing cannot make that method dispatch to a
     * Scala override. Pickled as `FINAL`, so Scala refuses the override instead of letting it run silently as dead
     * code. Calling the member from Scala is unaffected.
     */
    val isFinal: Boolean = false,
    /**
     * The underlying type each bridged generic value class position wraps, keyed by param index,
     * [BRIDGE_RECEIVER], [BRIDGE_RETURN] or [contextBridgeKey]. Absent when unknown; the real host method is then matched on any
     * reference type at that position.
     */
    val directBridgeUnderlying: Map<Int, Scala3TypeRef> = emptyMap(),
    /**
     * True when the Kotlin return type is nullable: [returnType] then pickles as the union `returnType | Null`.
     * `T | Null` erases to `T`, so every JVM descriptor, overload key and runtime-backing entry still reads
     * [returnType] alone. It is source-visible only under `-Yexplicit-nulls`.
     */
    val nullableReturn: Boolean = false,
    /**
     * True for a final, concrete member of a class whose trailing `vararg` stays an array in [params]. The class
     * additionally declares a twin of it with a repeated last parameter in [Scala3ClassDef.repeatedOverloads].
     */
    val hasRepeatedTwin: Boolean = false,
) : Scala3JvmBackedMember {
    companion {
        const val BRIDGE_RECEIVER: Int = -1
        const val BRIDGE_RETURN: Int = -2
        private const val BRIDGE_CONTEXT_FIRST: Int = -3

        /** The [directBridgeUnderlying] key of the context parameter at [index]. */
        public fun contextBridgeKey(index: Int): Int = BRIDGE_CONTEXT_FIRST - index

        private val CLASS_TAG = Scala3TypeRef(NES("scala.reflect"), NES("ClassTag"))

        /**
         * The opaque `KTypeOf` of `kettle-runtime-reflect`, referenced from outside its package the way scalac
         * references a top-level type alias, and erasing to `kotlin.reflect.KType`.
         */
        private val KTYPE_OF = Scala3TypeRef(
            NES("halotukozak.kettle.runtime.reflect"),
            NES("KTypeOf"),
            aliasExpansion = Scala3TypeRef.KTYPE,
        )
    }

    /** True when the return, the receiver or a parameter is bridged between its box type and the real host's type. */
    val hasDirectBridge: Boolean
        get() = directBridgeReturn || directBridgeParamIndices.isNotEmpty() || directBridgeReceiver ||
            directBridgeContextIndices.isNotEmpty()

    /**
     * The trailing `using` parameters for [reifiedClassParams], named as scalac names context-bound evidence: a
     * `ClassTag[T]` each, or a `KTypeOf[T]` for a parameter of [reifiedKTypeParams].
     */
    val reifiedTagParams: List<Scala3Param>
        get() = reifiedClassParams.mapIndexed { index, typeParam ->
            val evidence = reifiedCapturedSuperclasses[typeParam]
                ?: if (typeParam in reifiedKTypeParams) KTYPE_OF else CLASS_TAG
            Scala3Param(
                NES("evidence\$${index + 1}"),
                evidence.withTypeArguments([Scala3TypeRef.TypeParam(typeParam)]),
            )
        }

    /** [params] cut into the parameter clauses of the Scala signature; the first is empty for `f()(rest*)`. */
    val paramClauses: List<List<Scala3Param>>
        get() {
            val repeated = params.indexOfFirst { it.isVararg }
            val afterRepeated = listOfNotNull((repeated + 1).takeIf { repeated >= 0 && it < params.size })
            val cuts = (splitBefore + afterRepeated).distinct().sorted()
            val bounds = listOf(0) + cuts.filter { it > 0 } + params.size
            val clauses = bounds.zipWithNext { from, to -> params.subList(from, to) }
            return if (0 in cuts) listOf(emptyList<Scala3Param>()) + clauses else clauses
        }

    /** True for the synthesized `inline` twins, which leave no JVM method and call their flat sibling on `this`. */
    val isInlineTwin: Boolean get() = synthesis is Scala3CurriedInline || synthesis is Scala3SuspendLambdaInline ||
        synthesis is Scala3CapturedSuperclassInline || synthesis is Scala3KTypeInline

    init {
        require(reifiedClassParams.containsAll(reifiedKTypeParams)) {
            "$name takes KTypeOf evidence for $reifiedKTypeParams, which are not all among its reified parameters " +
                "$reifiedClassParams"
        }
        require(hasParamClause || params.isEmpty()) {
            "$name declares ${params.size} parameters but hasParamClause=false"
        }
        require(synthesis !is Scala3CopyOverload || name == NES("copy")) {
            "$name carries a copyOverload but is not named copy; only CaseClassSynthesis synthesizes these"
        }
        require(synthesis !is Scala3CopyOverload || synthesis.suppliedIndices.size == params.size) {
            "$name: copyOverload supplies ${(synthesis as? Scala3CopyOverload)?.suppliedIndices?.size} indices " +
                "but the DefDef declares ${params.size} parameters"
        }
        require(receiverParam == null || params.none { it.name == receiverParam.name }) {
            "$name's receiver is named '${receiverParam?.name}', which collides with one of its own parameters"
        }
        require(directBridgeParamIndices.all { it in params.indices }) {
            "$name: directBridgeParamIndices $directBridgeParamIndices must all index into params (size ${params.size})"
        }
        require(directBridgeNullableParamIndices.all { it in directBridgeParamIndices }) {
            "$name: directBridgeNullableParamIndices $directBridgeNullableParamIndices must all be bridged " +
                "parameters $directBridgeParamIndices"
        }
        require(directBridgeContextIndices.all { it in contextParams.indices }) {
            "$name: directBridgeContextIndices $directBridgeContextIndices must all index into contextParams " +
                "(size ${contextParams.size})"
        }
        require(!directBridgeReceiver || receiverParam != null) {
            "$name: directBridgeReceiver needs a receiverParam"
        }
        require(!usingLast || contextParams.isNotEmpty()) {
            "$name: usingLast needs contextParams"
        }
        require(contextParams.isEmpty() || hasParamClause || receiverParam != null) {
            "$name declares a using clause but hasParamClause=false and no receiver; a Kotlin-derived contextual " +
                "function is fully parenthesized and needs EMPTYCLAUSE after the using clause, except an " +
                "extension property getter, whose receiver clause follows the using clause"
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
}

/** What a [Scala3ValDef] stands for. */
public enum class Scala3ValRole {
    /** An ordinary property. */
    MEMBER,

    /** The one instance of a Kotlin `object`, `CASE`-flagged so a `@Child` can name it and a match covers it. */
    OBJECT_INSTANCE,

    /**
     * The value through which scalac reaches a [Scala3ObjectDef.isNamespace] module class. Its declared type is that
     * module class itself, [Scala3ValDef.type] being the module singleton of it.
     */
    NAMESPACE_HANDLE,
}

/** A value: `VALDEF <name> <type tpt>`. No initialiser — see [Scala3DefDef]. */
public data class Scala3ValDef(
    val name: NonEmptyString,
    val type: Scala3TypeRef,
    /**
     * JVM internal name of the real Kotlin class this property's getter forwards to at runtime, or `null`
     * when unknown/not applicable (e.g. a case-class constructor accessor, which `RuntimeBackingSpec`'s own
     * `accessors`/`Accessor` mechanism already backs by reading the real field directly — this field is only
     * consulted for a `Scala3ObjectDef.values` entry, i.e. a module/companion-level property).
     */
    val jvmOwnerInternalName: JvmInternalName? = null,
    override val jvmOwnerIsStatic: Boolean = true,
    /**
     * True for a Kotlin `var` property — a class-body one only; a primary-constructor `var` is a distinct
     * shape ([Scala3ClassDef.values]' own PARAM/CASEaccessor encoding, not this VALDEF one) not affected by
     * this field. Real scalac pickles a class-body `var x: T` as a `MUTABLE`-flagged VALDEF (this flag)
     * PLUS a SEPARATE sibling `DEFDEF x_= (x$1: T): Unit`, flagged both `MUTABLE` and
     * `FIELDaccessor` — `Scala3TreePickler.classDef` emits that second DEFDEF only when this is true.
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
    /**
     * Pickled `final`, so a Scala override is a compile error. Set for an open property of a value class type whose
     * getter Kotlin callers reach under a name a Scala override of the typed property would not replace.
     */
    val isFinal: Boolean = false,
    val role: Scala3ValRole = Scala3ValRole.MEMBER,
    /** Mirrors [halotukozak.kettle.model.intermediate.KPropertyDecl.jvmGetterName] — null means kotlinc compiled NO
     *  getter (the `@JvmField`-hoisted shape). Read by `RuntimeBackingSpec` to decide whether this value's
     *  facade forwarder reads a real static FIELD or calls a real getter METHOD. */
    val jvmGetterName: NonEmptyString? = null,
    /** Mirrors [halotukozak.kettle.model.intermediate.KPropertyDecl.jvmFieldName]. */
    val jvmFieldName: NonEmptyString? = null,
    /** Real JVM accessor name when it differs from [name] (e.g. `getContext`); emitted as `@targetName`. */
    val targetName: NonEmptyString? = null,
    /**
     * True for a `@JvmInline value class` property whose real compiled getter does not exist as a real
     * instance-dispatchable form on the root class: static-only (`kotlin.Result.isFailure`, compiled
     * `isFailure-impl(Object): Boolean`, no instance twin). Mirrors [Scala3DefDef.valueClassMemberBridge]
     * -- a property is read-only (zero-arg getter), so it needs none of that field's method-specific
     * param/receiver/suspend gap checks, only the same "no real instance form exists under this name"
     * fact. The emitter patches a real instance method under this name that forwards to the real one.
     */
    val valueClassMemberBridge: Boolean = false,
    /**
     * True for a property whose type is a `@JvmInline value class` the emitter has to box (`Box<String>`, also as a `var`;
     * a non-generic one likewise): kotlinc
     * compiles its getter to the erased underlying type under a mangled name, so the emitter patches a getter
     * returning the box class that calls the real one and boxes its result.
     */
    val directBridgeGetter: Boolean = false,
    /** For a non-generic value class property: the type kotlinc's accessors take and return, boxed or unboxed
     *  around the call. Null for a generic value class, whose accessor returns `Object` or a bound. */
    val directBridgeUnderlying: Scala3TypeRef? = null,
    /** True for a Kotlin `protected` property, pickled as `PROTECTED`; see [Scala3DefDef.isProtected]. */
    val isProtected: Boolean = false,
) : Scala3JvmBackedMember

/** One Scala 3 enum case, emitted as a `val` in the enum's companion. */
public data class Scala3EnumCase(
    val name: NonEmptyString,
    val ordinal: Int,
    val enumType: Scala3TypeRef,
) {
    init {
        require(ordinal >= 0) { "$name has a negative ordinal $ordinal" }
    }
}

/*
 * A [Scala3Annotation]'s single argument, because dotc's own `Annotations.Child` builds it as
 * `sym.owner.thisType.select(sym.name, sym)` — which is a `TermRef` for a term symbol and a `TypeRef` for
 * a type symbol. Exactly one of these three shapes — a property of the type, not of require()
 * cross-checking four separately-nullable fields (the same idiom [Scala3ClassKind] already uses).
 * Reusing the enum (term) shape for a class child would emit a `TERMREF` where dotc expects a `TYPEREF`.
 * Every shape is described BY NAME; the pickler never writes dotc's address back-references (see
 * Scala3TreePickler's class KDoc, invariant 1).
 */

/** True when a def's receiver, a parameter or the return type is a class that erases as a Scala `AnyVal` class. */
public fun Scala3DefDef.erasesAnyVal(): Boolean =
    (listOfNotNull(receiverParam) + contextParams + params).any { it.type.erasesAnyVal() } || returnType.erasesAnyVal()

/** True when a value's type is a class that erases as a Scala `AnyVal` class. */
public fun Scala3ValDef.erasesAnyVal(): Boolean = type.erasesAnyVal()

private fun Scala3TypeRef.erasesAnyVal(): Boolean =
    isNullableAnyVal || (this is Scala3TypeRef.TopLevel && valueErasure != null)
