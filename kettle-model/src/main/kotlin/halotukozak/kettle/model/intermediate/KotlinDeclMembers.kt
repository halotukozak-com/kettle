package halotukozak.kettle.model.intermediate

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.plus

/** A declaration-site type parameter with its Kotlin variance and upper bounds. */
public data class KTypeParam(
    val name: NonEmptyString,
    val variance: KVariance = KVariance.INVARIANT,
    val upperBounds: List<KTypeRef> = [],
    /**
     * True for a Kotlin `reified` type parameter (`inline fun <reified T> ...`). Reification is achieved
     * entirely by kotlinc inlining the function's source at every call site; the function's separately
     * compiled fallback method (kept for Java interop/reflection) carries no parameter with that type
     * info, so calling it directly — unavoidable for a Scala caller, which cannot inline Kotlin source —
     * throws at runtime rather than failing a clean typecheck. `KotlinToScala3Mapper.mapFunction` refuses
     * the whole function when any type parameter here is reified.
     */
    val isReified: Boolean = false,
)

/**
 * One regular value parameter. Receiver and context parameters are NOT represented — see KFunctionDecl.
 *
 * [hasDefault] is true when this parameter carries a Kotlin default value
 * (`IrValueParameter.defaultValue != null`). Additive, defaulted false so
 * [KFunctionDecl.extensionReceiver]/[KFunctionDecl.contextParameters], which reuse this type but can never
 * themselves carry a Kotlin default, are unaffected.
 */
public data class KValueParam(
    val name: NonEmptyString,
    val type: KTypeRef,
    val hasDefault: Boolean = false,
    /** The ELEMENT type of a Kotlin `vararg` parameter; null for every ordinary parameter. [type] itself
     *  stays the ARRAY shape (`Array<out X>`/`IntArray`) the JVM descriptor is computed from. */
    val varargElementType: KTypeRef? = null,
) {
    /** True exactly when this parameter is declared `vararg`. */
    val isVararg: Boolean get() = varargElementType != null
}

/**
 * A function declaration — signature only; bodies are not modelled.
 *
 * [valueParameters] holds only `IrParameterKind.Regular` parameters. [extensionReceiver] reuses
 * [KValueParam] verbatim — a receiver is structurally identical to a regular value parameter and differs
 * only positionally and flag-wise.
 */
public data class KFunctionDecl(
    val name: NonEmptyString,
    val returnType: KTypeRef,
    val typeParameters: List<KTypeParam> = [],
    val valueParameters: List<KValueParam> = [],
    val extensionReceiver: KValueParam? = null,
    /**
     * Kotlin CONTEXT PARAMETERS (`context(logger: Logger) fun greet(...)`), in source declaration order.
     *
     * These are the stable `context(name: Type)` context parameters, not the older unnamed
     * `context(Foo)` "context receivers" being removed upstream. `IrParameterKind.Context`'s name is
     * already a legal identifier, so unlike [extensionReceiver] no synthesis is needed — the raw IR name
     * is used directly. They precede [extensionReceiver] and [valueParameters] in both IR order and the
     * compiled JVM method descriptor.
     */
    val contextParameters: List<KValueParam> = [],
    val hasParameterClause: Boolean = true,
    val isAbstract: Boolean = false,
    /** False for an `open`, `abstract` or overriding-open member, whose method a subclass may replace. */
    val isFinal: Boolean = true,
    val visibility: KVisibility = KVisibility.PUBLIC,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    /**
     * The JVM internal name of the class that really declares this member's implementation — a file
     * facade for a top-level/extension function, or the owning class/object otherwise. `null` when
     * unknown; a runtime-backing forwarder is then skipped rather than guessed.
     */
    val jvmOwnerInternalName: JvmInternalName? = null,
    /**
     * True when this function carries Kotlin's `operator` modifier (`IrSimpleFunction.isOperator`). The
     * compiled JVM method name is unchanged by this modifier — `operator fun plus(...)` still compiles to
     * a plain method named `plus` — this flag exists purely so `KotlinToScala3Mapper` can offer an
     * additional Scala-symbolic-named forwarder (`+`, `apply`, ...) for the recognized subset of Kotlin
     * operator conventions, alongside the always-unchanged plain-named method.
     */
    val isOperator: Boolean = false,
    /**
     * True when this function carries Kotlin's `suspend` modifier (`IrSimpleFunction.isSuspend` /
     * `KmFunction.isSuspend`). Carries NO Scala-target shape decision — no `Continuation` parameter, no
     * union return type. Those are `KotlinToScala3Mapper`'s job, computed from this flag plus the
     * already-correct logical `returnType`/`valueParameters` this record already carries.
     */
    val isSuspend: Boolean = false,
    /**
     * The real compiled JVM method name (`KmFunction.signature?.name`) when it DIVERGES from [name] — i.e.
     * an `@JvmName`-renamed declaration such as http4k's `@JvmName("create") operator fun invoke`. Null
     * whenever the two agree, and always null on the IR extraction path, so every `?: <source name>`
     * fallback preserves prior behaviour by construction.
     */
    val jvmMethodName: NonEmptyString? = null,
    /**
     * True when this function has a real instance-dispatchable form on the compiled class. Defaults
     * `true` for every ordinary function; only a `@JvmInline value class`'s own declared member without
     * an interface override or `Any`-member shape compiles static-only, giving `false` here.
     */
    val hasDispatchableTwin: Boolean = true,
    /**
     * Whether the compiled host method calls `Intrinsics.reifiedOperationMarker`. Only meaningful for a
     * function with a `reified` type parameter: a marker-free host is an ordinary callable method (the
     * parameter is never used reifiedly), a marker-bearing host throws when called without inlining.
     * `null` means the front end could not tell and is treated as marker-bearing.
     */
    val hostHoldsReifiedMarker: Boolean? = null,
    /**
     * True when every `reifiedOperationMarker` in the host body is an is-check, as-cast or class literal and
     * nothing else (no `typeOf`, no `$default` sibling), and every class of its own the host instantiates (a
     * regenerated object or crossinline lambda) can be cloned with the classes as state (not a suspend lambda,
     * not generic in a type variable, not a singleton), so a variant taking one `java.lang.Class` per reified
     * type parameter can be produced by rewriting the host bytecode.
     * Only meaningful together with [hostHoldsReifiedMarker]; false when unknown.
     */
    val reifiedMarkersAreSimple: Boolean = false,
    /**
     * The reified type parameters the host body asks `typeOf` for (marker kind 6, in the host or its `$default`
     * sibling). A variant takes a `KTypeOf` evidence parameter for each of these instead of a `ClassTag`; empty for a
     * host whose markers are all is-checks, casts and class literals, and when the front end could not tell.
     */
    val reifiedKTypeParameterNames: List<NonEmptyString> = [],
    /**
     * The internal name of the superclass of the object expression that captures each reified type, by type parameter.
     * Either empty or holding every reified parameter of the function.
     */
    val reifiedCapturedSuperclasses: Map<NonEmptyString, NonEmptyString> = emptyMap(),
    /**
     * The compiled descriptor of the same-named overload, taking one more parameter, that this reified `suspend`
     * host does nothing but call after building that parameter from its reified markers; null for any other host.
     * A variant then builds the parameter from its evidence and calls the overload instead of replaying the host body.
     */
    val reifiedDelegateDescriptor: Descriptor? = null,
    /**
     * True when the IR shows this reified `suspend` function to be a call of a same-named inline overload with one
     * added constructed argument. The compiled host is paired with that overload after compilation, from its bytes;
     * where it does not pair, the variant is refused like any other host the rewrite cannot replay.
     */
    val reifiedDelegatesToOverload: Boolean = false,
    /**
     * True for the getter or setter an extension property lowers to ([extensionPropertyAccessors]). Its
     * [jvmMethodName] is the accessor's compiled name (`getValue`), which is not an author-chosen alternate
     * name, so the mapper emits no second member under it.
     */
    val isPropertyAccessor: Boolean = false,
) {
    init {
        require(extensionReceiver == null || valueParameters.none { it.name == extensionReceiver.name }) {
            "$name's extension receiver is named '${extensionReceiver?.name}', which collides with one of " +
                "its own value parameters"
        }
        require(contextParameters.map { it.name }.toSet().size == contextParameters.size) {
            "$name has duplicate context-parameter names: ${contextParameters.map { it.name }}"
        }
        require(contextParameters.none { cp -> valueParameters.any { it.name == cp.name } }) {
            "$name has a context parameter whose name collides with one of its own value parameters: " +
                contextParameters.map { it.name }.filter { n -> valueParameters.any { it.name == n } }
        }
        require(extensionReceiver == null || contextParameters.none { it.name == extensionReceiver.name }) {
            "$name has a context parameter named '${extensionReceiver?.name}', which collides with its " +
                "extension receiver"
        }
    }

    /** True when this is a Kotlin extension function — it declares an extension receiver. */
    val isExtension: Boolean get() = extensionReceiver != null
}

/**
 * A property declaration — type only, no initialiser.
 *
 * Only a property without a receiver is a [KPropertyDecl]. A Kotlin extension property has no property shape
 * on the Scala side: it is lowered to the accessor [KFunctionDecl]s it compiles to (see [PropertyExtraction]),
 * a getter named after the property and, for a `var`, a setter named `<name>_=`. Each carries the receiver in
 * [KFunctionDecl.extensionReceiver], the property's own type parameters in [KFunctionDecl.typeParameters] and
 * the real compiled accessor name in [KFunctionDecl.jvmMethodName]. A property that declares context
 * parameters is not representable at all.
 */
public data class KPropertyDecl(
    val name: NonEmptyString,
    val type: KTypeRef,
    val isMutable: Boolean = false,
    val isAbstract: Boolean = false,
    val visibility: KVisibility = KVisibility.PUBLIC,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    /**
     * The JVM internal name of the class that really declares this member's implementation — a file
     * facade for a top-level/extension function, or the owning class/object otherwise. `null` when
     * unknown; a runtime-backing forwarder is then skipped rather than guessed.
     */
    val jvmOwnerInternalName: JvmInternalName? = null,
    /**
     * The real compiled getter-method name, or null when kotlinc compiled NO getter at all — the
     * `@JvmField` shape, where the property is a hoisted static field instead.
     */
    val jvmGetterName: NonEmptyString? = null,
    /** The real compiled backing-field name (`KmProperty.fieldSignature?.name`), or null when the property
     *  has no backing field. An ORDINARY `val` has BOTH this and [jvmGetterName]; only a `@JvmField`-hoisted
     *  one has this WITHOUT [jvmGetterName]. */
    val jvmFieldName: NonEmptyString? = null,
    /** True when the real compiled getter on [jvmOwnerInternalName] is `static` with no instance twin -- a
     *  Kotlin `@JvmStatic` property of a plain `object` (a companion's `@JvmStatic` keeps an instance getter
     *  on the companion class, so it stays false). */
    val jvmGetterIsStatic: Boolean = false,
    /** True when this (possibly concrete) property's getter overrides another property's getter -- e.g. a
     *  kotlinc-generated `DELEGATED_MEMBER` forwarder implementing an interface member. Such an override
     *  must carry the SAME real JVM accessor name as what it overrides, even when concrete. */
    val isOverride: Boolean = false,
    /** True when a declaration this property overrides is typed by a type parameter, a value class or `Nothing`, so
     *  its getter keeps the `@targetName` alias that every override must repeat. */
    val overridesAliasedVar: Boolean = false,
    /**
     * True when this property has a real instance-dispatchable getter form on the compiled class. Mirrors
     * [KFunctionDecl.hasDispatchableTwin] -- defaults `true` for every ordinary property; only a
     * `@JvmInline value class`'s own declared property without an interface override or `Any`-member shape
     * compiles its getter static-only (`kotlin.Result.isFailure`, real compiled `isFailure-impl(Object):
     * Boolean`), giving `false` here.
     */
    val hasDispatchableTwin: Boolean = true,
    /** False for an `open` or overriding-open property, whose getter a subclass may replace. */
    val isFinal: Boolean = true,
)

/**
 * One `IrEnumEntry` of a Kotlin `enum class`.
 *
 * `constructorArguments` is deliberately NOT modelled: only signatures are emitted, and the entry's
 * arguments are visible through the enum class's own properties. [hasBodyOverride] mirrors
 * `IrEnumEntry.correspondingClass != null` — an entry with an anonymous-class body. Such an entry is still
 * emitted as a plain companion `val`, losing its extra members, so the mapper MUST report a diagnostic
 * rather than drop it silently.
 */
public data class KEnumEntry(val name: NonEmptyString, val hasBodyOverride: Boolean = false) {
    val isOutOfScope: Boolean get() = hasBodyOverride
}

/**
 * One DIRECT subclass of a Kotlin sealed class/interface, as reported by the Kotlin frontend's own
 * whole-module analysis (`FirSealedClassInheritorsProcessor` -> `IrClass.sealedSubclasses`).
 *
 * Direct children only, at every level: a grandchild is recorded against its own immediate sealed parent
 * and never against an ancestor, so no transitive-closure computation is needed.
 *
 * [isObject] distinguishes a `object Bar : Shape` subtype from a class subtype: the two need DIFFERENT
 * `@scala.annotation.internal.Child` argument shapes on the Scala 3 side (a term reference versus a type
 * reference).
 *
 * [isTopLevel] is false when the subclass is declared INSIDE another class's body. Kettle emits one
 * `.tasty` per top-level declaration and reports a diagnostic for every nested non-companion class, so a
 * non-top-level child is one Kettle cannot emit — the mapper must then refuse to seal the hierarchy at all
 * rather than emit a `@Child` pointing at a type that will never exist (which would give a Scala 3
 * consumer a false-safe exhaustive `match` and a real runtime `MatchError` risk).
 */
public data class KSealedSubclass(
    val type: KTypeRef,
    val isObject: Boolean = false,
    val isTopLevel: Boolean = true,
) {
    init {
        require(!type.isTypeParameterRef) { "a sealed subclass must be a named type, got ${type.dottedName}" }
    }
}

/**
 * One Kotlin SECONDARY constructor (`constructor(...) : this(...)`). `KotlinToScala3Mapper` (`kettle-mapper`)
 * turns a [KVisibility.PUBLIC] one that carries a defaulted parameter into a declared `<init>` plus one
 * reduced-arity overload per omittable parameter set; a secondary constructor with no defaulted parameter
 * stays unrepresented. A top-level non-generic value class derives each public one as a companion `apply`
 * overload instead.
 */
public data class KSecondaryConstructor(
    val params: List<KValueParam>,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    val visibility: KVisibility = KVisibility.PUBLIC,
)
