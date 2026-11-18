package halotukozak.kettle.model.intermediate

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.freshName
import halotukozak.kettle.util.plus
import halotukozak.kettle.util.replace
import halotukozak.kettle.util.replaceFirstChar
import halotukozak.kettle.util.substringAfterLast
import halotukozak.kettle.util.substringBeforeLast

/**
 * Language-neutral description of the Kotlin declarations Kettle read out of one compilation module.
 *
 * This is the seam the pipeline is built around: `kettle-compiler-plugin` fills it in from Kotlin IR,
 * `kettle-mapper` reads it and produces `halotukozak.kettle.model.scala3`. Nothing here may reference
 * `org.jetbrains.kotlin.*` or any Scala/TASTY type — enforced mechanically by `:kettle-model:checkModelPurity`.
 *
 * One notable modelling decision: every Kotlin enum entry maps to a Scala 3 "simple case" (a `val` in the
 * companion), never a nested case class — Kotlin compiles an enum to ONE JVM class with static fields, so
 * a nested-case-class TASTY shape would make `case Color.Red =>` an always-false `isInstanceOf` test
 * against Kotlin's real bytecode.
 */

/** Kotlin declaration-site variance. */
enum class KVariance { INVARIANT, IN, OUT }

/** The subset of `org.jetbrains.kotlin.descriptors.ClassKind` Kettle handles. */
enum class KDeclKind { CLASS, INTERFACE, OBJECT, ENUM_CLASS }

/** Kotlin visibility, kept whole so later phases can filter without re-extracting. */
enum class KVisibility { PUBLIC, PROTECTED, INTERNAL, PRIVATE }

private val toStringFunction: DeepRecursiveFunction<KTypeRef, String> = DeepRecursiveFunction { ref ->
    ref.dottedName.toString() +
        if (ref.typeArguments.isEmpty()) "" else ref.typeArguments.map { callRecursive(it) }.joinToString(", ", "<", ">")
}

/**
 * A reference to a type by name: a package-rooted [Named] type, or a [TypeParam] reference to an enclosing
 * declaration's type parameter, which has no package.
 */
data class KTypeRef(
    val shape: Shape,
    val simpleName: NonEmptyString,
    val typeArguments: List<KTypeRef> = [],
    val isNullable: Boolean = false,
    /**
     * True when this reference resolves to a Kotlin/Java interface rather than a class. Used to reorder a
     * type parameter's multiple upper bounds the way kotlinc itself does: a class bound always sorts before
     * interface bounds, regardless of `where`-clause declaration order (real kotlinc ground truth).
     */
    val isInterface: Boolean = false,
    /**
     * True when this reference resolves to a Kotlin `@JvmInline value class`. A value class's real
     * compiled ABI is fundamentally incompatible with Kettle's ordinary-class mapping: its primary
     * constructor's real `<init>` is PRIVATE+SYNTHETIC (construction goes through a static
     * `constructor-impl` factory returning the UNBOXED underlying value instead), and any method taking
     * the value class as a parameter gets kotlinc's own undocumented name-mangling hash suffix
     * (`-jj2u0mU`-style) to avoid an erasure collision. `Scala3TypeMapping.unrepresentableReason` treats a
     * value-class reference as intrinsically unrepresentable and refuses every declaration using it as a
     * parameter/return/property type; the class's own declaration is separately excluded from extraction
     * entirely (`IrModuleExtractor.extractClass`'s `irClass.isValue` early-return), so this field's own
     * consumer in `KotlinToScala3Mapper.mapClassDef` is currently unreachable but kept as a backstop.
     */
    val isValueClass: Boolean = false,
    /**
     * When [isValueClass], the single primary-constructor parameter's type (`Meters(val v: Double)` ->
     * `kotlin.Double`; `kotlin.UInt` -> `kotlin.Int`). Null when not a value class, or the value class is
     * not single-field / its field type could not be read. The table-stakes erase path in
     * `Scala3TypeMapping.tableStakesValueClassUnderlying` fires only when this is a primitive or `String`;
     * every other value-class shape stays refused.
     */
    val valueClassUnderlying: KTypeRef? = null,
    /**
     * True when [isValueClass] AND the value class declares a supertype other than `kotlin.Any` (i.e. it
     * implements an interface, e.g. `@JvmInline value class Ordinal(val v: Int) : Comparable<Ordinal>`).
     * Such a value class stays refused: kotlinc boxes it whenever used AS the interface, and the
     * table-stakes erase cannot represent that. `Scala3TypeMapping.tableStakesValueClassUnderlying` gates
     * on `!valueClassHasExtraSupertype`.
     */
    val valueClassHasExtraSupertype: Boolean = false,
    /**
     * True at a member's RETURN position when it overrides a generic supertype's own bare type
     * parameter, concretely bound here to one of Kotlin's 8 primitive-backed builtins. Real kotlinc's
     * specialized override is ALWAYS boxed here (`Integer of()`, never `int of()`) -- a separate
     * synthetic `Object`-erased bridge absorbs dispatch instead.
     */
    val overridesPrimitiveGenericSupertypeMember: Boolean = false,
    /** The alias this use site was written as (e.g. `AtomicRef<T>`) -- the ref itself stays the expansion
     * (e.g. `java.util.concurrent.atomic.AtomicReference<T>`). Null for every ordinary reference. */
    val abbreviation: KTypeAbbreviation? = null,
) {
    init {
        require(shape !is TypeParam || typeArguments.isEmpty()) {
            "a type-parameter reference cannot carry type arguments (Kotlin has no higher-kinded types); got " +
                "$simpleName with ${typeArguments.size} type argument(s)"
        }
    }

    /** Exactly one of: a package-rooted named type, a named type in the empty package, a type-parameter
     *  reference, or the array star projection. */
    sealed interface Shape

    data class Named(val packageName: NonEmptyString) : Shape

    /** A named type declared in the empty (default) package. */
    data object EmptyPackage : Shape

    data object TypeParam : Shape

    /** The star projection `*` standing in for a `kotlin.Array`'s element type; see [STAR_PROJECTION]. */
    data object Wildcard : Shape

    val packageName: NonEmptyString? get() = (shape as? Named)?.packageName

    val isTypeParameterRef: Boolean get() = shape is TypeParam

    val isInEmptyPackage: Boolean get() = shape is EmptyPackage

    val isStarProjection: Boolean get() = shape is Wildcard

    /** `kotlin.String`, or just `T` for a type-parameter reference. */
    val dottedName: NonEmptyString get() = packageName dot simpleName

    override fun toString(): String = toStringFunction(this)

    companion {
        private val kotlinPkg = NES("kotlin")

        /** Builds a reference from the flat package/flag pair, rejecting a packaged type-parameter ref and a
         *  package-less named type. */
        operator fun invoke(
            packageName: NonEmptyString?,
            simpleName: NonEmptyString,
            typeArguments: List<KTypeRef> = [],
            isTypeParameterRef: Boolean = false,
            isNullable: Boolean = false,
            isInterface: Boolean = false,
            isValueClass: Boolean = false,
            valueClassUnderlying: KTypeRef? = null,
            valueClassHasExtraSupertype: Boolean = false,
            overridesPrimitiveGenericSupertypeMember: Boolean = false,
            abbreviation: KTypeAbbreviation? = null,
            inEmptyPackage: Boolean = false,
        ): KTypeRef {
            require(!(inEmptyPackage && isTypeParameterRef)) {
                "a type-parameter ref cannot be in the empty package; got $simpleName"
            }
            require((packageName == null) == (isTypeParameterRef || inEmptyPackage)) {
                "a type-parameter ref must have an empty package and a named type must have one; got " +
                    "packageName='$packageName', isTypeParameterRef=$isTypeParameterRef"
            }
            val shape = when {
                inEmptyPackage -> EmptyPackage
                packageName == null -> TypeParam
                else -> Named(packageName)
            }
            return KTypeRef(
                shape,
                simpleName,
                typeArguments,
                isNullable,
                isInterface,
                isValueClass,
                valueClassUnderlying,
                valueClassHasExtraSupertype,
                overridesPrimitiveGenericSupertypeMember,
                abbreviation,
            )
        }

        val INT: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Int"))
        val LONG: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Long"))
        val SHORT: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Short"))
        val BYTE: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Byte"))
        val FLOAT: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Float"))
        val DOUBLE: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Double"))
        val BOOLEAN: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Boolean"))
        val CHAR: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Char"))
        val STRING: KTypeRef = KTypeRef(Named(kotlinPkg), NES("String"))
        val CHAR_SEQUENCE: KTypeRef = KTypeRef(Named(kotlinPkg), NES("CharSequence"))
        val UNIT: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Unit"))
        val ANY: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Any"))

        /**
         * The element type of a star-projected `kotlin.Array<*>`: a wildcard rather than a type, so the array keeps
         * its single type argument. Only [arrayStarProjection] produces it.
         */
        val STAR_PROJECTION: KTypeRef = KTypeRef(Wildcard, NES("*"))

        /** [STAR_PROJECTION] when the star-projected target is `kotlin.Array`, else null. */
        fun arrayStarProjection(targetPackageName: NonEmptyString, targetSimpleName: NonEmptyString): KTypeRef? =
            if (targetPackageName == kotlinPkg && targetSimpleName == NES("Array")) STAR_PROJECTION else null

        /** Reference to the type parameter named [name] of an enclosing declaration. */
        fun typeParameter(name: NonEmptyString): KTypeRef = KTypeRef(TypeParam, name)

        /**
         * The argument a star projection (`Box<*>`) stands for at a use site, so the reference keeps its arity and
         * stays an applied type: `Nothing` for a contravariant parameter, `Any` for a covariant one bounded only by
         * `Any`. Null when no single type is sound (an invariant parameter, a covariant one with a real bound) and
         * for every `kotlin`/`kotlin.*` target, whose Scala-side mapping does not carry the declared variance.
         */
        fun starProjectionSubstitute(
            targetPackageName: NonEmptyString,
            variance: KVariance,
            boundedOnlyByAny: Boolean,
        ): KTypeRef? = when {
            targetPackageName == kotlinPkg || targetPackageName.startsWith("kotlin.") -> null
            variance == KVariance.IN -> KTypeRef(Named(kotlinPkg), NES("Nothing"))
            variance == KVariance.OUT && boundedOnlyByAny -> ANY
            else -> null
        }
    }
}

/**
 * The alias name a [KTypeRef] use site was written as, carried ALONGSIDE the expanded reference rather than
 * replacing it -- every pre-existing consumer (JVM descriptors, value-class detection, producer/consumer
 * parity) keeps reading the expanded identity unchanged. [facadeBaseName] is the Scala 3 `$package` module
 * ([KFileDecl.facadeBaseName]) the alias itself will be emitted under.
 */
data class KTypeAbbreviation(
    val packageName: NonEmptyString,
    val simpleName: NonEmptyString,
    val typeArguments: List<KTypeRef> = [],
    val facadeBaseName: NonEmptyString,
)

/** A declaration-site type parameter with its Kotlin variance and upper bounds. */
data class KTypeParam(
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
data class KValueParam(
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
data class KFunctionDecl(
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
    val visibility: KVisibility = KVisibility.PUBLIC,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    /**
     * The JVM internal name of the class that really declares this member's implementation — a file
     * facade for a top-level/extension function, or the owning class/object otherwise. `null` when
     * unknown; a runtime-backing forwarder is then skipped rather than guessed.
     */
    val jvmOwnerInternalName: NonEmptyString? = null,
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
data class KPropertyDecl(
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
    val jvmOwnerInternalName: NonEmptyString? = null,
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
    /**
     * True when this property has a real instance-dispatchable getter form on the compiled class. Mirrors
     * [KFunctionDecl.hasDispatchableTwin] -- defaults `true` for every ordinary property; only a
     * `@JvmInline value class`'s own declared property without an interface override or `Any`-member shape
     * compiles its getter static-only (`kotlin.Result.isFailure`, real compiled `isFailure-impl(Object):
     * Boolean`), giving `false` here.
     */
    val hasDispatchableTwin: Boolean = true,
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
data class KEnumEntry(val name: NonEmptyString, val hasBodyOverride: Boolean = false) {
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
data class KSealedSubclass(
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
 * stays unrepresented.
 */
data class KSecondaryConstructor(
    val params: List<KValueParam>,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    val visibility: KVisibility = KVisibility.PUBLIC,
)

/**
 * What a [KClassDecl] IS: exactly one of these four shapes, mirroring [KDeclKind]. A sealed type makes "a
 * flag valid only for some kind" a property of the type itself rather than a boolean cross-checked by
 * require() — the same idiom [halotukozak.kettle.model.scala3.Scala3ClassKind] already uses for
 * [halotukozak.kettle.model.scala3.Scala3ClassDef].
 */
sealed interface KClassShape

/**
 * An ordinary Kotlin `class`. [isInner]/[isOuterGeneric]/[isValueClass] are all CLASS-only by Kotlin's own
 * language rules — an interface, object, or enum class can be none of these. [isSealed] recurs on
 * [KInterface] too (Kotlin seals both classes and interfaces), so it is not CLASS-exclusive the way the
 * other three flags here are, but it still cannot live on [KObject]/[KEnumClass].
 */
data class KPlainClass(
    val isData: Boolean = false,
    /**
     * True for a Kotlin `inner class` — a nested class holding an implicit reference to an instance of its
     * outer class. Without this flag an `inner class` is indistinguishable from a static nested one, with
     * its outer receiver silently dropped by the extractor's `IrParameterKind.Regular` filter — a real,
     * silent wrong-arity `NoSuchMethodError` for any Scala consumer who constructed one.
     */
    val isInner: Boolean = false,
    /**
     * True when an [isInner] class's OUTER class declares its own type parameters, so the inner class
     * captures them. The mapper promotes the outer's type parameters onto the inner class for the
     * single-level case. An inner data class or an inner class in an object cannot occur in Kotlin source
     * (kotlinc rejects both); a hand-built declaration of either is refused with a located
     * [UnsupportedConstruct.INNER_CLASS] diagnostic. The flag is carried on the declaration because the extractor has no diagnostic channel —
     * the `UnsupportedFeature` registry is populated exclusively by `KotlinToScala3Mapper.refuse`.
     */
    val isOuterGeneric: Boolean = false,
    /** True for a Kotlin `@JvmInline value class` — see [KTypeRef.isValueClass]'s own KDoc for why a
     *  reference to one is refused. */
    val isValueClass: Boolean = false,
    val isSealed: Boolean = false,
    val sealedSubclasses: List<KSealedSubclass> = [],
    /** JVM internal names from the class file's `PermittedSubclasses` attribute (JEP 409, Java 17+). Empty
     *  when the attribute is absent (pre-17 bytecode) or on the IR path. */
    val permittedSubclasses: List<String> = [],
) : KClassShape {
    init {
        require(!isOuterGeneric || isInner) { "isOuterGeneric is marked but this is not an inner class" }
        require(sealedSubclasses.isEmpty() || isSealed) {
            "declares ${sealedSubclasses.size} sealed subclasses but is not sealed"
        }
        require(sealedSubclasses.map { it.type.dottedName }.toSet().size == sealedSubclasses.size) {
            "has duplicate sealed subclasses: ${sealedSubclasses.map { it.type.dottedName }}"
        }
        require(permittedSubclasses.isEmpty() || isSealed) { "carries PermittedSubclasses but is not sealed" }
    }
}

/** A Kotlin `interface`. [isSealed]/[sealedSubclasses]/[permittedSubclasses] recur here exactly as on
 *  [KPlainClass] — an interface can never be [KPlainClass.isData]/isInner/isOuterGeneric/isValueClass,
 *  which is why those stay CLASS-only above rather than living on [KClassDecl] itself. */
data class KInterface(
    val isSealed: Boolean = false,
    val sealedSubclasses: List<KSealedSubclass> = [],
    val permittedSubclasses: List<String> = [],
) : KClassShape {
    init {
        require(sealedSubclasses.isEmpty() || isSealed) {
            "declares ${sealedSubclasses.size} sealed subclasses but is not sealed"
        }
        require(sealedSubclasses.map { it.type.dottedName }.toSet().size == sealedSubclasses.size) {
            "has duplicate sealed subclasses: ${sealedSubclasses.map { it.type.dottedName }}"
        }
        require(permittedSubclasses.isEmpty() || isSealed) { "carries PermittedSubclasses but is not sealed" }
    }
}

/** A Kotlin `object` or `companion object`. An object can never be sealed, inner, or a value class — only
 *  [isData] (a `data object`) and [isCompanion] apply. */
data class KObject(val isCompanion: Boolean = false, val isData: Boolean = false) : KClassShape

/** A Kotlin `enum class`. [entries] mirrors [halotukozak.kettle.model.scala3.Scala3CaseClass.caseAccessors]'s
 *  "payload only this variant carries" shape. */
data class KEnumClass(val entries: List<KEnumEntry> = []) : KClassShape

/**
 * A class, interface, object or enum class.
 *
 * [superClass] is Kotlin's single class parent, [superInterfaces] its interface parents. The extractor
 * partitions `IrClass.superTypes` by `IrType.isInterface()` rather than by position — the IR list is flat
 * with no guaranteed ordering.
 *
 * A companion object appears as a [nested] entry of its owner with `kind == OBJECT` and
 * [isCompanion] == true. There is no back-pointer: containment IS the companion relationship, matching
 * Scala 3's own TASTY layout.
 */
data class KClassDecl(
    val packageName: NonEmptyString?,
    val simpleName: NonEmptyString,
    val shape: KClassShape,
    val typeParameters: List<KTypeParam> = [],
    val superClass: KTypeRef? = null,
    val superInterfaces: List<KTypeRef> = [],
    val functions: List<KFunctionDecl> = [],
    val properties: List<KPropertyDecl> = [],
    val primaryConstructorParams: List<KValueParam> = [],
    val nested: List<KClassDecl> = [],
    val isAbstract: Boolean = false,
    val visibility: KVisibility = KVisibility.PUBLIC,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    /**
     * The primary constructor's Kotlin-level visibility. Feeds a value class's construction-refuse
     * boundary: its real compiled `box-impl` allocator stays JVM-public regardless of this visibility, so
     * only this field lets Kettle itself refuse constructing a non-public one.
     */
    val primaryConstructorVisibility: KVisibility = KVisibility.PUBLIC,
    /** This class's SECONDARY constructors — see [KSecondaryConstructor]'s own KDoc for why this exists
     *  purely for diagnosis. */
    val secondaryConstructors: List<KSecondaryConstructor> = [],
) {
    init {
        require(shape !is KInterface || superClass == null) {
            "$simpleName is an interface but declares a super CLASS ${superClass?.dottedName}"
        }
        // kind == OBJECT is the narrowest relaxation letting a zero-ctor-param `data object` through --
        // an empty-ctor `data class`, a `data interface`, and a `data enum class` still throw (DataObjectRequireTest).
        require(!isData || primaryConstructorParams.isNotEmpty() || shape is KObject) {
            "$simpleName is a data class but has no primary-constructor parameters; Kotlin requires a data " +
                "class primary constructor to have at least one parameter"
        }
        require(primaryConstructorParams.map { it.name }.toSet().size == primaryConstructorParams.size) {
            "$simpleName has duplicate primary-constructor parameter names"
        }
    }

    val kind: KDeclKind
        get() = when (shape) {
            is KPlainClass -> KDeclKind.CLASS
            is KInterface -> KDeclKind.INTERFACE
            is KObject -> KDeclKind.OBJECT
            is KEnumClass -> KDeclKind.ENUM_CLASS
        }

    val isData: Boolean
        get() = when (val s = shape) {
            is KPlainClass -> s.isData
            is KObject -> s.isData
            else -> false
        }

    /** True for a Kotlin `@JvmInline value class` — see [KTypeRef.isValueClass]'s own KDoc for why a
     *  reference to one is refused. */
    val isValueClass: Boolean get() = (shape as? KPlainClass)?.isValueClass ?: false
    val isInner: Boolean get() = (shape as? KPlainClass)?.isInner ?: false
    val isOuterGeneric: Boolean get() = (shape as? KPlainClass)?.isOuterGeneric ?: false
    val isCompanion: Boolean get() = (shape as? KObject)?.isCompanion ?: false

    val isSealed: Boolean
        get() = when (val s = shape) {
            is KPlainClass -> s.isSealed
            is KInterface -> s.isSealed
            else -> false
        }
    val sealedSubclasses: List<KSealedSubclass>
        get() = when (val s = shape) {
            is KPlainClass -> s.sealedSubclasses
            is KInterface -> s.sealedSubclasses
            else -> []
        }

    /** JVM internal names from the class file's `PermittedSubclasses` attribute (JEP 409, Java 17+). Empty
     *  when the attribute is absent (pre-17 bytecode) or on the IR path. */
    val permittedSubclasses: List<String>
        get() = when (val s = shape) {
            is KPlainClass -> s.permittedSubclasses
            is KInterface -> s.permittedSubclasses
            else -> []
        }
    val enumEntries: List<KEnumEntry> get() = (shape as? KEnumClass)?.entries.orEmpty()

    val fullName: NonEmptyString get() = packageName dot simpleName

    /** The companion object declared inside this class, if any. */
    val companion: KClassDecl? get() = nested.firstOrNull { it.isCompanion }
}

/**
 * One top-level Kotlin `typealias`. This declaration is the ONLY place an alias survives: Fir2Ir expands
 * every USE site, so downstream type mapping never sees an alias reference.
 *
 * [typeParameterNames] is non-empty only for a GENERIC alias (`typealias N<T> = ...`), which is
 * deliberately not supported — a Scala 3 generic alias needs a type lambda (`LAMBDAtpt`) that Kettle does
 * not yet emit. It is carried here rather than filtered out in the extractor because the extractor has no
 * diagnostic channel: only `KotlinToScala3Mapper` can refuse it with a located, categorized
 * `UnsupportedFeature`.
 */
data class KTypeAliasDecl(
    val name: NonEmptyString,
    val target: KTypeRef,
    val typeParameterNames: List<String> = [],
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    /** True when [target] expands to a Java/metadataless platform class -- the jar-locality precondition
     * for preserving this alias's name at its own use sites (see [KTypeAbbreviation]). */
    val expandsToPlatformClass: Boolean = false,
)

/**
 * The accessor functions an extension property lowers to: a getter named [name] and, when [setterJvmName] is
 * given (a `var`), a setter named `<name>_=` taking the property's value. Both carry [receiver], [typeParameters]
 * and the real compiled accessor name in [KFunctionDecl.jvmMethodName]; only the getter is parameterless.
 */
fun extensionPropertyAccessors(
    name: NonEmptyString,
    receiver: KValueParam,
    typeParameters: List<KTypeParam>,
    type: KTypeRef,
    getterJvmName: NonEmptyString,
    setterJvmName: NonEmptyString?,
    isAbstract: Boolean,
    visibility: KVisibility,
    location: KSourceLocation,
    jvmOwnerInternalName: NonEmptyString?,
): List<KFunctionDecl> {
    val getter = KFunctionDecl(
        name = name,
        returnType = type,
        typeParameters = typeParameters,
        extensionReceiver = receiver,
        hasParameterClause = false,
        isPropertyAccessor = true,
        isAbstract = isAbstract,
        visibility = visibility,
        location = location,
        jvmOwnerInternalName = jvmOwnerInternalName,
        jvmMethodName = getterJvmName,
    )
    val setter = setterJvmName?.let {
        getter.copy(
            name = name + "_=",
            returnType = KTypeRef.UNIT,
            valueParameters = [KValueParam(name = freshName(NES("value"), [receiver.name]), type = type)],
            hasParameterClause = true,
            jvmMethodName = it,
        )
    }
    return listOfNotNull(getter, setter)
}

/**
 * What one extracted Kotlin property contributes to the model: an ordinary property is a [KPropertyDecl]; an
 * extension property is the accessor [KFunctionDecl]s it lowers to. Both lists are empty when the property
 * was skipped.
 */
data class PropertyExtraction(
    val properties: List<KPropertyDecl> = [],
    val functions: List<KFunctionDecl> = [],
)

/** Everything Kettle read out of one Kotlin source file. */
data class KFileDecl(
    val packageName: NonEmptyString?,
    val fileName: NonEmptyString,
    val classes: List<KClassDecl> = [],
    val topLevelFunctions: List<KFunctionDecl> = [],
    val topLevelProperties: List<KPropertyDecl> = [],
    /**
     * The JVM internal name of the class kotlinc really emits for this file's top-level declarations, e.g.
     * `arrow/core/EitherKt`. Read from Kotlin's own frontend rather than derived from the file name,
     * because `@file:JvmName` and `@file:JvmMultifileClass` both change it. `null` when the file declares
     * no top-level functions or properties.
     */
    val jvmFacadeInternalName: NonEmptyString? = null,
    /** Public top-level `typealias` declarations. */
    val topLevelTypeAliases: List<KTypeAliasDecl> = [],
) {
    /**
     * Base name of the Scala 3 `$package` module that will hold this file's top-level declarations.
     *
     * `Tops.kt` -> `Tops`, so the emitted module is `Tops$package` and the file is `Tops$package.tasty`.
     * Scala 3 materialises this module into TASTY — it is not a bytecode-only artefact.
     *
     * Remaining dots and hyphens become underscores, matching kotlinc's own facade class name
     * (`X.common.kt` -> `X_commonKt`, `gen-consumer-tags.kt` -> `Gen_consumer_tagsKt`). Neither character is
     * legal in a Scala identifier: a hyphen left here is name-mangled to `$minus` in TASTY while the backing
     * class is written under the literal name, so the compiled caller links against a class that does not
     * exist.
     */
    val facadeBaseName: NonEmptyString by lazy {
        fileName
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .replace('.', '_')
            .replace('-', '_')
            .replaceFirstChar { it.uppercaseChar() }
    }

    val hasTopLevelDeclarations: Boolean
        get() = topLevelFunctions.isNotEmpty() || topLevelProperties.isNotEmpty() || topLevelTypeAliases.isNotEmpty()
}

/** Everything Kettle read out of one Kotlin compilation module. */
data class KModule(val files: List<KFileDecl> = [])
