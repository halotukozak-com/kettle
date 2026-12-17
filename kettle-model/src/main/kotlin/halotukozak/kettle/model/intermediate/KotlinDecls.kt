package halotukozak.kettle.model.intermediate

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.freshName
import halotukozak.kettle.util.plus

/*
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
public enum class KVariance { INVARIANT, IN, OUT }

/** The subset of `org.jetbrains.kotlin.descriptors.ClassKind` Kettle handles. */
public enum class KDeclKind { CLASS, INTERFACE, OBJECT, ENUM_CLASS }

/** Kotlin visibility, kept whole so later phases can filter without re-extracting. */
public enum class KVisibility { PUBLIC, PROTECTED, INTERNAL, PRIVATE }

private val toStringFunction: DeepRecursiveFunction<KTypeRef, String> = DeepRecursiveFunction { ref ->
    ref.dottedName.toString() +
        if (ref.typeArguments.isEmpty()) {
            ""
        } else {
            ref.typeArguments
                .map { callRecursive(it) }
                .joinToString(", ", "<", ">")
        }
}

/**
 * A reference to a type by name: a package-rooted [Named] type, or a [TypeParam] reference to an enclosing
 * declaration's type parameter, which has no package.
 */
public data class KTypeRef(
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
    /**
     * True when this reference resolves to a Kotlin `object` that is not a companion: a use of the object as a
     * type (`fun use(r: Registry)`), which Scala sees as the singleton type `Registry.type`. Set from the class
     * kind of the referenced class by both front ends; false when that class cannot be resolved.
     */
    val isObject: Boolean = false,
    /**
     * The use-site variance this reference was written with as a type argument: [KVariance.IN] for `Column<in S>`
     * (Java `? super S`), [KVariance.OUT] for `Column<out S>`. Invariant everywhere else, so a plain `Column<S>`
     * and a declaration-site `Function1<in T, out R>` carry nothing here. Only [KVariance.IN] is read, by the
     * mapper, which turns it into a lower-bounded wildcard.
     */
    val useSiteVariance: KVariance = KVariance.INVARIANT,
) {
    init {
        require(shape !is TypeParam || typeArguments.isEmpty()) {
            "a type-parameter reference cannot carry type arguments (Kotlin has no higher-kinded types); got " +
                "$simpleName with ${typeArguments.size} type argument(s)"
        }
    }

    /** Exactly one of: a package-rooted named type, a named type in the empty package, a type-parameter
     *  reference, or the array star projection. */
    public sealed interface Shape

    public data class Named(val packageName: NonEmptyString) : Shape

    /** A named type declared in the empty (default) package. */
    public data object EmptyPackage : Shape

    public data object TypeParam : Shape

    /** The star projection `*` standing in for a `kotlin.Array`'s element type; see [STAR_PROJECTION]. */
    public data object Wildcard : Shape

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
        public operator fun invoke(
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
            isObject: Boolean = false,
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
                isObject,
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
        val NOTHING: KTypeRef = KTypeRef(Named(kotlinPkg), NES("Nothing"))

        /**
         * The wildcard argument of a star-projected slot that has no single sound substitute, such as the element
         * of `kotlin.Array<*>`: a wildcard rather than a type, so the applied type keeps its arity.
         */
        val STAR_PROJECTION: KTypeRef = KTypeRef(Wildcard, NES("*"))

        /** [STAR_PROJECTION] when the star-projected target is `kotlin.Array`, else null. */
        public fun arrayStarProjection(targetPackageName: NonEmptyString, targetSimpleName: NonEmptyString): KTypeRef? =
            if (targetPackageName == kotlinPkg && targetSimpleName == NES("Array")) STAR_PROJECTION else null

        /**
         * The type kotlinc compiles a `suspend (P1, ..., Pn) -> R` to: `kotlin.FunctionN+1` over the parameters, a
         * `kotlin.coroutines.Continuation<R>` and `Any?`. The metadata front end reads this shape from the class
         * file; the IR front end builds it here, since its `kotlin.coroutines.SuspendFunctionN` has no class file.
         */
        public fun suspendFunction(
            parameterTypes: List<KTypeRef>,
            returnType: KTypeRef,
            isNullable: Boolean,
        ): KTypeRef = KTypeRef(
            Named(kotlinPkg),
            NES("Function${parameterTypes.size + 1}"),
            parameterTypes + KTypeRef(
                Named(NES("kotlin.coroutines")),
                NES("Continuation"),
                [returnType],
                isInterface = true,
            ) + ANY.copy(isNullable = true),
            isNullable,
            isInterface = true,
        )

        /** Reference to the type parameter named [name] of an enclosing declaration. */
        public fun typeParameter(name: NonEmptyString): KTypeRef = KTypeRef(TypeParam, name)

        /**
         * The argument a star projection (`Box<*>`) stands for at a use site, so the reference keeps its arity and
         * stays an applied type: `Nothing` for a contravariant parameter, `Any` for a covariant one bounded only by
         * `Any`. Null when no single type is sound (an invariant parameter, a covariant one with a real bound) and
         * for every `kotlin`/`kotlin.*` target, whose Scala-side mapping does not carry the declared variance.
         */
        public fun starProjectionSubstitute(
            targetPackageName: NonEmptyString,
            variance: KVariance,
            boundedOnlyByAny: Boolean,
        ): KTypeRef? = when {
            targetPackageName == kotlinPkg || targetPackageName.startsWith("kotlin.") -> null
            variance == KVariance.IN -> NOTHING
            variance == KVariance.OUT && boundedOnlyByAny -> ANY
            else -> null
        }

        /**
         * The argument one star-projected slot (`Box<*>`) keeps at a use site: the [starProjectionSubstitute] when a
         * single type is sound, otherwise [STAR_PROJECTION], so the applied type keeps its arity instead of
         * decaying into a bare unapplied type. Null only for a `kotlin`/`kotlin.*` target, whose Scala-side mapping
         * does not carry the declared variance; see [starProjectedArguments]. [variance] is null when the target's
         * own parameter is unknown (a Java class carries no Kotlin metadata).
         */
        public fun starProjectionArgument(
            targetPackageName: NonEmptyString,
            variance: KVariance?,
            boundedOnlyByAny: Boolean,
        ): KTypeRef? = when {
            targetPackageName == kotlinPkg || targetPackageName.startsWith("kotlin.") -> null
            variance == null -> STAR_PROJECTION
            else -> starProjectionSubstitute(targetPackageName, variance, boundedOnlyByAny) ?: STAR_PROJECTION
        }

        /**
         * A use site's argument list from its [slots], where a null slot is a star with no [starProjectionArgument].
         * When every slot is null the list is empty, so `List<*>` stays the bare type. Otherwise a null slot becomes
         * [STAR_PROJECTION], so `Map<String, *>` keeps both of its arguments.
         */
        public fun starProjectedArguments(slots: List<KTypeRef?>): List<KTypeRef> =
            if (slots.all { it == null }) [] else slots.map { it ?: STAR_PROJECTION }
    }
}

/**
 * The alias name a [KTypeRef] use site was written as, carried ALONGSIDE the expanded reference rather than
 * replacing it -- every pre-existing consumer (JVM descriptors, value-class detection, producer/consumer
 * parity) keeps reading the expanded identity unchanged. [facadeBaseName] is the Scala 3 `$package` module
 * ([KFileDecl.facadeBaseName]) the alias itself will be emitted under.
 */
public data class KTypeAbbreviation(
    val packageName: NonEmptyString,
    val simpleName: NonEmptyString,
    val typeArguments: List<KTypeRef> = [],
    val facadeBaseName: NonEmptyString,
)

/**
 * The accessor functions an extension property lowers to: a getter named [name] and, when [setterJvmName] is
 * given (a `var`), a setter named `<name>_=` taking the property's value. Both carry [receiver], [typeParameters]
 * and the real compiled accessor name in [KFunctionDecl.jvmMethodName]; only the getter is parameterless. [contextParameters] lead both accessors, as in the compiled signature.
 */
public fun extensionPropertyAccessors(
    name: NonEmptyString,
    receiver: KValueParam,
    typeParameters: List<KTypeParam>,
    contextParameters: List<KValueParam> = [],
    type: KTypeRef,
    getterJvmName: NonEmptyString,
    setterJvmName: NonEmptyString?,
    isAbstract: Boolean,
    isFinal: Boolean,
    visibility: KVisibility,
    location: KSourceLocation,
    jvmOwnerInternalName: JvmInternalName?,
): List<KFunctionDecl> {
    val getter = KFunctionDecl(
        name = name,
        returnType = type,
        typeParameters = typeParameters,
        extensionReceiver = receiver,
        contextParameters = contextParameters,
        hasParameterClause = false,
        isPropertyAccessor = true,
        isAbstract = isAbstract,
        isFinal = isFinal,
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
