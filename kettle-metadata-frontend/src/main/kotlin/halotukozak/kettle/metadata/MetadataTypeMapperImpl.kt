@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeAbbreviation
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVariance
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.util.DeepRecursiveFunction2
import halotukozak.kettle.util.DeepRecursiveFunction3
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.invoke
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import kotlin.metadata.ClassKind
import kotlin.metadata.ClassName
import kotlin.metadata.KmClass
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.KmTypeParameter
import kotlin.metadata.KmValueParameter
import kotlin.metadata.KmVariance
import kotlin.metadata.Visibility
import kotlin.metadata.declaresDefaultValue
import kotlin.metadata.isNullable
import kotlin.metadata.isReified
import kotlin.metadata.isSecondary
import kotlin.metadata.isValue
import kotlin.metadata.kind

/** Kotlin's `Any` classifier at the metadata level -- recognized by name alone across this module, never
 * resolved through [ClasspathIndex] (see [KOTLIN_BUILTIN_CLASSIFIERS]'s own KDoc for why). */
internal const val KOTLIN_ANY_CLASS_NAME: ClassName = "kotlin/Any"

/**
 * Kotlin's own built-in/"magic" types -- the compiler recognizes these structurally and none of them carry a
 * physical `.class` file in any real jar (measured against the real `kotlin-stdlib` jar: zero matches for
 * every name below). [ClasspathIndex.resolve] can never succeed for one of these, on any classpath --
 * treating that as an "unresolved classifier" diagnostic would flood the diagnostics list for essentially
 * every ordinary type reference in any real fixture. None of these can ever be a `@JvmInline value class`,
 * so `isValueClass = false` (with no `valueClassUnderlying`/`valueClassHasExtraSupertype`) is already the
 * fully correct answer without any cross-class read at all -- this mirrors `MetadataClassExtractor`'s own
 * established precedent of recognizing `kotlin/Any` by name alone rather than resolving it. `kotlin/Unit`
 * is deliberately absent from this set -- measured to have a real physical `.class` file (a genuine Kotlin
 * `object`), so it resolves normally.
 */
private val KOTLIN_BUILTIN_CLASSIFIERS: Set<ClassName> = [
    KOTLIN_ANY_CLASS_NAME,
    "kotlin/Nothing",
    "kotlin/Boolean",
    "kotlin/Char",
    "kotlin/Byte",
    "kotlin/Short",
    "kotlin/Int",
    "kotlin/Long",
    "kotlin/Float",
    "kotlin/Double",
    "kotlin/String",
    "kotlin/CharSequence",
    "kotlin/Comparable",
    "kotlin/Number",
    "kotlin/Throwable",
    "kotlin/Array",
    "kotlin/Enum",
    "kotlin/Annotation",
    "kotlin/Iterable",
    "kotlin/Collection",
    "kotlin/List",
    "kotlin/Set",
    "kotlin/Map",
    "kotlin/MutableIterable",
    "kotlin/MutableCollection",
    "kotlin/MutableList",
    "kotlin/MutableSet",
    "kotlin/MutableMap",
    "kotlin/ByteArray",
    "kotlin/IntArray",
    "kotlin/LongArray",
    "kotlin/ShortArray",
    "kotlin/FloatArray",
    "kotlin/DoubleArray",
    "kotlin/CharArray",
    "kotlin/BooleanArray",
    // The same compiler built-in classifiers above, under their `kotlin/collections/...`
    // fully-qualified metadata spelling -- measured to appear literally this way (not the short
    // `kotlin/List`-style form already in this set) at some real call sites. Both spellings name the
    // identical no-physical-.class built-in; this is not a second type, just the long form Kotlin's own
    // compiler also emits.
    "kotlin/collections/Iterable",
    "kotlin/collections/Collection",
    "kotlin/collections/List",
    "kotlin/collections/Set",
    "kotlin/collections/Map",
    "kotlin/collections/Map.Entry",
    "kotlin/collections/Iterator",
    "kotlin/collections/MutableIterator",
    "kotlin/collections/ListIterator",
    "kotlin/collections/MutableListIterator",
    "kotlin/collections/MutableIterable",
    "kotlin/collections/MutableCollection",
    "kotlin/collections/MutableList",
    "kotlin/collections/MutableSet",
    "kotlin/collections/MutableMap",
]

/**
 * Kotlin's own built-in function-type classifiers `kotlin/Function0` .. `kotlin/Function22` -- the
 * metadata-level `ClassId`s that have no `.class` file on any real classpath at all (a source-level compiler
 * marker; the real JVM-backed class is the differently-named `kotlin.jvm.functions.FunctionN`, resolved
 * later by the mapper, never by this front-end). Same "no diagnostic, no resolve attempt" treatment as
 * [KOTLIN_BUILTIN_CLASSIFIERS] -- a set literal cannot express 23 near-identical names cleanly, hence a
 * regex sibling instead.
 */
internal val KOTLIN_FUNCTION_TYPE_CLASSIFIER: Regex = Regex("^kotlin/Function[0-9]+$")

/**
 * `kotlin/reflect/KFunction0` .. `kotlin/reflect/KFunction22` -- same no-`.class`-file shape as
 * [KOTLIN_FUNCTION_TYPE_CLASSIFIER]: kotlinc erases every arity to the single `kotlin.reflect.KFunction<R>`,
 * resolved later by the mapper, never by this front-end.
 */
private val KOTLIN_REFLECT_FUNCTION_TYPE_CLASSIFIER: Regex = Regex("^kotlin/reflect/KFunction[0-9]+$")

internal fun ClassName.isKnownUnbackedBuiltin(): Boolean = this in KOTLIN_BUILTIN_CLASSIFIERS ||
    KOTLIN_FUNCTION_TYPE_CLASSIFIER.matches(this) ||
    KOTLIN_REFLECT_FUNCTION_TYPE_CLASSIFIER.matches(this)

/** Members of [KOTLIN_BUILTIN_CLASSIFIERS] that are interfaces; they never resolve, so their kind is known
 * by name. */
internal val KOTLIN_BUILTIN_INTERFACES: Set<ClassName> = [
    "kotlin/CharSequence",
    "kotlin/Comparable",
    "kotlin/Annotation",
    "kotlin/Iterable",
    "kotlin/Collection",
    "kotlin/List",
    "kotlin/Set",
    "kotlin/Map",
    "kotlin/MutableIterable",
    "kotlin/MutableCollection",
    "kotlin/MutableList",
    "kotlin/MutableSet",
    "kotlin/MutableMap",
    "kotlin/collections/Iterable",
    "kotlin/collections/Collection",
    "kotlin/collections/List",
    "kotlin/collections/Set",
    "kotlin/collections/Map",
    "kotlin/collections/Map.Entry",
    "kotlin/collections/Iterator",
    "kotlin/collections/MutableIterator",
    "kotlin/collections/ListIterator",
    "kotlin/collections/MutableListIterator",
    "kotlin/collections/MutableIterable",
    "kotlin/collections/MutableCollection",
    "kotlin/collections/MutableList",
    "kotlin/collections/MutableSet",
    "kotlin/collections/MutableMap",
]

/**
 * Resolution scope for `KmClassifier.TypeParameter(id)`. Metadata identifies a type parameter by a numeric
 * id that is scoped to the declaration that owns it -- `class A<T> { fun <T> foo() }`'s two `T`s have
 * different ids. This stack is the one genuine bookkeeping difference from the IR path, which reads names
 * directly off the IR symbol.
 *
 * Immutable: [push] returns a new scope with one more (innermost) frame rather than mutating in place, so a
 * caller can hold on to the "before push" scope value and use it after the pushed declaration's frame has
 * gone out of scope — that is what "popping" means here, since there is no in-place pop operation.
 */
internal class TypeParameterScope private constructor(private val frames: List<Map<Int, String>>) {
    /** Pushes one more scope frame — [params]'s own `id -> name` map — as the new innermost frame. */
    internal fun push(params: List<KmTypeParameter>): TypeParameterScope = TypeParameterScope(
        frames + params.associate {
            it.id to it.name
        },
    )

    /** Resolves [id] to a name, innermost frame first. `null` when no live frame declares this id. */
    internal fun nameOf(id: Int): String? = frames.indices.reversed().firstNotNullOfOrNull { i ->
        frames[i][id]
    }

    companion {
        internal val EMPTY: TypeParameterScope = TypeParameterScope([])
    }
}

/**
 * [MetadataTypeMapperImpl]'s own public surface, extracted so a composing class (e.g. [MetadataClassExtractor],
 * [MetadataMemberExtractor]) can take this interface rather than the concrete impl and delegate to a held
 * instance (`: MetadataTypeMapper by types`), calling [toKotlin] and friends unqualified instead of wrapping
 * every call site in `types.run { ... }`. This is purely a dispatch-receiver convenience: delegation
 * resolves the receiver, never a context value, so a caller still needs the
 * `context(KSourceLocation, TypeParameterScope)` values [toKotlin] requires in scope.
 */
internal interface MetadataTypeMapper {
    context(location: KSourceLocation, scope: TypeParameterScope)
    public fun KmType.toKotlin(): KTypeRef

    public fun KmType.expandsToPlatformClass(): Boolean

    context(location: KSourceLocation, scope: TypeParameterScope)
    public fun KmTypeParameter.toKotlin(): KTypeParam

    context(location: KSourceLocation, scope: TypeParameterScope)
    public fun KmValueParameter.toKotlin(): KValueParam

    public fun Visibility.toKotlin(): KVisibility

    public fun KmVariance.toKotlin(): KVariance
}

private class TypeMappingContext(val location: KSourceLocation, val scope: TypeParameterScope)

private class ResolvedTarget(
    val packageName: NonEmptyString?,
    val simpleName: NonEmptyString,
    val kmClass: KmClass?
)

/**
 * Maps the leaf level of the metadata tree — types, type parameters, value parameters and visibility — onto
 * `kettle-model`. Each function here structurally mirrors `IrModuleExtractor`'s own
 * `toKTypeRef`/`toKTypeParam`/`toKValueParam`/`toKVisibility`/`toKVariance`, with the metadata source
 * substituted per field.
 *
 * Cross-class classifier reads (value-class detection, an unresolved-classifier check) go through [index] —
 * never a second jar walk of this module's own — so every read is lazy and memoized exactly once
 * ([ClasspathIndex.resolve]'s own contract). An unrepresentable or unresolved shape is always reported via
 * [diagnostics] and degraded to a best-effort value, never thrown ("skip with warning, never abort").
 *
 * [localAliases] maps a public, emittable `typealias`'s own metadata `ClassName` (e.g.
 * `"kettle/aliasfix/AtomicRef"`) to the facade base name ([halotukozak.kettle.model.intermediate.KFileDecl.facadeBaseName])
 * it will be emitted under -- built by the caller ([MetadataModuleExtractor]'s own pre-pass) BEFORE this
 * mapper runs. It scopes [KTypeAbbreviation] recovery to a jar-LOCAL alias only; a consumed alias (stdlib's
 * own `ArrayList`/`HashMap`/etc.) is never in this map, so it keeps expanding with no abbreviation.
 *
 * [expectActuals] maps an `expect` class with no class file to the JVM class behind it ([expectActualsOf]); a
 * classifier found there is read as that JVM class everywhere, so it matches the host descriptors.
 */
internal class MetadataTypeMapperImpl(
    private val index: ClasspathIndex,
    private val diagnostics: MetadataDiagnostics,
    private val localAliases: Map<ClassName, NonEmptyString> = emptyMap(),
    private val expectActuals: Map<ClassName, ClassName> = emptyMap(),
) : MetadataTypeMapper {
    /**
     * `type.classifier` is already fully expanded by the Kotlin compiler at every use site — reading
     * `.classifier` directly and ignoring `.abbreviatedType` reproduces `IrModuleExtractor`'s own
     * expand-at-use-site behavior exactly, so the reference built below always carries the EXPANDED
     * identity. [abbreviationOfFunction] additionally recovers the alias name itself (never its expansion) when the
     * jar-locality scoping rule holds (see [localAliases], [expandsToPlatformClass]) -- every other call
     * site keeps `abbreviation == null`.
     */
    context(location: KSourceLocation, scope: TypeParameterScope)
    override fun KmType.toKotlin(): KTypeRef = toKotlinFunction(this, TypeMappingContext(location, scope))

    private val toKotlinFunction: DeepRecursiveFunction2<KmType, TypeMappingContext, KTypeRef> =
        DeepRecursiveFunction { (type, bundle) ->
            context(bundle.location, bundle.scope) {
                when (val classifier = type.classifier) {
                    is KmClassifier.TypeParameter -> typeParameterRef(classifier.id)

                    is KmClassifier.Class -> {
                        val ref = callRecursive(
                            classifierRefFunction,
                            expectActuals[classifier.name] ?: classifier.name,
                            type,
                            bundle,
                        )
                        val abbreviation = callRecursive(abbreviationOfFunction, type, bundle)
                        if (abbreviation == null) ref else ref.copy(abbreviation = abbreviation)
                    }

                    is KmClassifier.TypeAlias -> {
                        // `KmClassifier.TypeAlias` can only legitimately appear inside `KmType.abbreviatedType` --
                        // `toKTypeRef` is never called on an `abbreviatedType`, so reaching this branch means one
                        // was seen at the top level. Record it and fall back to the same name-only shape an
                        // unresolved classifier gets below.
                        diagnostics.skip(
                            NES(classifier.name),
                            "unexpected top-level TypeAlias classifier (metadata should already have expanded it)",
                        )
                        callRecursive(classifierRefFunction, classifier.name, type, bundle)
                    }
                }
            }
        }

    context(location: KSourceLocation, scope: TypeParameterScope)
    private fun typeParameterRef(id: Int): KTypeRef = scope.nameOf(id)?.let { KTypeRef.typeParameter(NES(it)) } ?: run {
        diagnostics.skip(NES("type-parameter id $id"), "no enclosing scope frame declares this id")
        KTypeRef.typeParameter(NES("T$id"))
    }

    /**
     * A type's own argument list, with every star projection (`KmTypeProjection.STAR`, a null `.type`) kept in
     * its slot as the argument [KTypeRef.starProjectionArgument] picks against [target]'s own declared type
     * parameter at that slot: the sound substitute when there is one, the wildcard otherwise. [target] is null
     * for a Java class or an unresolved classifier, so every slot of it gets the wildcard. A star of a built-in
     * `kotlin`/`kotlin.*` target has no such argument; [KTypeRef.starProjectedArguments] settles those slots.
     */
    private val typeArgumentsOfFunction:
        DeepRecursiveFunction3<KmType, ResolvedTarget, TypeMappingContext, List<KTypeRef>> =
        DeepRecursiveFunction { (type, resolvedTarget, bundle) ->
            val packageName = resolvedTarget.packageName
            val simpleName = resolvedTarget.simpleName
            val target = resolvedTarget.kmClass
            val slots = type.arguments.mapIndexed { index, projection ->
                val argument = projection.type
                when {
                    argument != null -> callRecursive(toKotlinFunction, argument, bundle).copy(
                        useSiteVariance = projection.variance?.toKotlin() ?: KVariance.INVARIANT,
                    )

                    packageName == null -> null

                    else -> KTypeRef.arrayStarProjection(packageName, simpleName)
                        ?: target?.typeParameters?.getOrNull(index).let { parameter ->
                            KTypeRef.starProjectionArgument(
                                packageName,
                                parameter?.variance?.toKotlin(),
                                boundedOnlyByAny = parameter?.upperBounds?.all { it.isKotlinAny() } == true,
                            )
                        }
                }
            }
            KTypeRef.starProjectedArguments(slots)
        }

    private val classifierRefFunction: DeepRecursiveFunction3<ClassName, KmType, TypeMappingContext, KTypeRef> =
        DeepRecursiveFunction { (name, type, bundle) ->
            context(bundle.location, bundle.scope) {
                val (packageName, simpleName) = splitClassName(name)
                // Kotlin's own built-in/"magic" types (below) can never resolve -- skip both the resolve call and
                // the diagnostic for them (see KOTLIN_BUILTIN_CLASSIFIERS' own KDoc). A genuinely unresolved
                // classifier (missing from an incomplete classpath) is still diagnosed below, after typeArguments.
                // `name` is the raw, dot-joined metadata ClassName (e.g. "arrow/core/Either.Left" for a nested
                // sealed subclass) but ClasspathIndex.resolve is always keyed by the $-joined ASM internal name --
                // toAsmInternalName() normalizes the lookup key only; `name` itself stays untouched.
                val resolved = ifOrNull(!name.isKnownUnbackedBuiltin()) { index.resolve(name.toAsmInternalName()) }
                val kmClass = (resolved as? ResolvedClassifier.KotlinAuthored)?.kmClass
                val typeArguments =
                    callRecursive(
                        typeArgumentsOfFunction,
                        type,
                        ResolvedTarget(packageName, simpleName, kmClass),
                        bundle,
                    )
                if (resolved == null && !name.isKnownUnbackedBuiltin()) {
                    // Never a crash: an unresolved classifier still yields a legal KTypeRef built from the name
                    // alone (packageName/simpleName are always available from the ClassName itself).
                    diagnostics.skip(NES(name), "unresolved classifier on the classpath")
                }
                val isValueClass = kmClass?.isValue == true
                // A companion object is the Kotlin `Companion` class plus a same-named value on the owner, which
                // already works as a type; only a plain `object` is the singleton type `X.type`.
                val isObject = kmClass?.kind == ClassKind.OBJECT
                // Mirrors the IR front end's `ClassKind.INTERFACE` check. An annotation carries ASM's
                // ACC_INTERFACE but is not an interface here, matching IR's own ANNOTATION_CLASS kind.
                val isInterface = when (resolved) {
                    is ResolvedClassifier.KotlinAuthored -> resolved.isInterface

                    is ResolvedClassifier.JavaOrMetadataless ->
                        resolved.isInterface &&
                            !resolved.classFile.node.isAnnotationClass

                    null -> {
                        name in KOTLIN_BUILTIN_INTERFACES || KOTLIN_FUNCTION_TYPE_CLASSIFIER.matches(name) ||
                            KOTLIN_REFLECT_FUNCTION_TYPE_CLASSIFIER.matches(name)
                    }
                }
                KTypeRef(
                    packageName = packageName,
                    simpleName = simpleName,
                    typeArguments = typeArguments,
                    isTypeParameterRef = false,
                    inEmptyPackage = packageName == null,
                    isNullable = type.isNullable,
                    isInterface = isInterface,
                    isValueClass = isValueClass,
                    isObject = isObject,
                    // Reads the primary constructor's single parameter, mirroring `IrModuleExtractor.toKTypeRef`'s
                    // own `primaryConstructor?.parameters?.singleOrNull{...}` shape.
                    valueClassUnderlying = ifOrNull(isValueClass) {
                        callRecursive(valueClassUnderlyingOfFunction, kmClass, bundle.location)
                    },
                    valueClassHasExtraSupertype = isValueClass && kmClass.supertypes.any { !it.isKotlinAny() },
                )
            }
        }

    /**
     * True when [this@expandsToPlatformClass]'s own (already-expanded) classifier is a real Java/metadataless platform class --
     * the jar-locality precondition half of [abbreviationOfFunction]'s scoping rule. `kotlin-stdlib` itself declares
     * many JVM `actual typealias`es straight to Java classes (`ArrayList`, `HashMap`, `Exception`,
     * `Comparator`, ...) -- this check alone is NOT enough to safely preserve an alias name (see
     * [abbreviationOfFunction]'s own KDoc).
     */
    override fun KmType.expandsToPlatformClass(): Boolean {
        val classifier = classifier
        return classifier is KmClassifier.Class &&
            !classifier.name.isKnownUnbackedBuiltin() &&
            index.resolve(classifier.name.toAsmInternalName()) is ResolvedClassifier.JavaOrMetadataless
    }

    /**
     * Recovers the alias name [type]'s use site was written as, scoped to fire ONLY for a platform-class
     * alias the jar BEING EXTRACTED itself declares and will emit -- never for a consumed alias (stdlib's
     * own `ArrayList`/`HashMap`/`Exception`/... aliases to Java classes would otherwise get rewritten to a
     * name with no Scala/TASTY symbol anywhere, breaking scalac). Both conditions below must hold:
     * [type]'s expansion resolves [expandsToPlatformClass], AND `abbreviatedType`'s own alias name is a key
     * of [localAliases] (public, emittable, declared in this very jar).
     */
    private val abbreviationOfFunction: DeepRecursiveFunction2<KmType, TypeMappingContext, KTypeAbbreviation?> =
        DeepRecursiveFunction { (type, bundle) ->
            nullable {
                val abbreviated = type.abbreviatedType.nn()
                val aliasClassifier = (abbreviated.classifier as? KmClassifier.TypeAlias).nn()
                val facadeBaseName = localAliases[aliasClassifier.name].nn()
                assume(type.expandsToPlatformClass())
                val (packageName, simpleName) = splitClassName(aliasClassifier.name)
                return@DeepRecursiveFunction KTypeAbbreviation(
                    packageName = packageName.nn(),
                    simpleName = simpleName,
                    typeArguments = abbreviated.arguments.map { projection ->
                        projection.type?.let { callRecursive(toKotlinFunction, it, bundle) } ?: KTypeRef.STAR_PROJECTION
                    },
                    facadeBaseName = facadeBaseName,
                )
            }
        }

    /** Resolves a value class's single primary-constructor parameter type. */
    private val valueClassUnderlyingOfFunction: DeepRecursiveFunction2<KmClass, KSourceLocation, KTypeRef?> =
        DeepRecursiveFunction { (kmClass, location) ->
            nullable {
                val primaryCtor = kmClass.constructors.firstOrNull { !it.isSecondary }.nn()
                val param = primaryCtor.valueParameters.singleOrNull().nn()
                // A fresh scope rooted at the RESOLVED class's own type parameters — this is a foreign class read
                // via cross-class resolution, so the caller's scope (a different declaration entirely) does not apply.
                val ownScope = TypeParameterScope.EMPTY.push(kmClass.typeParameters)
                return@DeepRecursiveFunction callRecursive(
                    toKotlinFunction,
                    param.type.erasedToNonNullBound(kmClass),
                    TypeMappingContext(location, ownScope),
                )
            }
        }

    /**
     * A type parameter of [kmClass] with a non-null class bound (`T : CharSequence`) stands for that bound where a
     * value class reads its underlying type: kotlinc erases the value class to it, so a nullable use of the class is
     * the bare bound or null, never a box. Every other type is returned unchanged.
     */
    private fun KmType.erasedToNonNullBound(kmClass: KmClass): KmType {
        val classifier = classifier as? KmClassifier.TypeParameter ?: return this
        val parameter = kmClass.typeParameters.firstOrNull { it.id == classifier.id } ?: return this
        return parameter.upperBounds.firstOrNull { it.classifier is KmClassifier.Class && !it.isNullable } ?: this
    }

    /** True when [this] type's classifier is exactly `kotlin/Any` — used by [classifierRefFunction] to decide
     * whether a value class declares an EXTRA supertype (an interface), mirroring
     * `IrModuleExtractor.isKotlinAny`. */
    private fun KmType.isKotlinAny(): Boolean {
        val c = classifier
        return c is KmClassifier.Class && c.name == KOTLIN_ANY_CLASS_NAME
    }

    /**
     * Unlike IR -- where `IrTypeParameter.superTypes` always carries an explicit `kotlin.Any` entry for an
     * unbounded type parameter (Fir2Ir materializes it, a real IR fact `IrModuleExtractor.toKTypeParam`
     * merely reads off `superTypes` verbatim) -- `@Metadata`'s `KmTypeParameter.upperBounds` is genuinely
     * empty for the same unbounded case. This is the type-parameter-level sibling of
     * `MetadataClassExtractor`'s own already-documented `kotlin.Any` implicit-superclass rule -- the same
     * synthesis, applied here so `KTypeParam.upperBounds` matches the IR oracle.
     */
    context(location: KSourceLocation, scope: TypeParameterScope)
    override fun KmTypeParameter.toKotlin(): KTypeParam = KTypeParam(
        name = NES(name),
        variance = variance.toKotlin(),
        upperBounds = upperBounds.takeIf { it.isNotEmpty() }?.map { it.toKotlin() }
            // Kotlin's own default upper bound for an unbounded type parameter is `Any?` (nullable).
            ?: [KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any"), isNullable = true)],
        isReified = isReified,
    )

    context(location: KSourceLocation, scope: TypeParameterScope)
    override fun KmValueParameter.toKotlin(): KValueParam = KValueParam(
        name = NES(name),
        type = type.toKotlin(),
        hasDefault = declaresDefaultValue,
        varargElementType = varargElementType?.toKotlin(),
    )

    /** Mirrors `IrModuleExtractor.toKVisibility`'s own defensive `else -> KVisibility.PUBLIC` catch-all
     * shape, with the one deliberate refinement `PRIVATE_TO_THIS -> KVisibility.PRIVATE` (closest semantic
     * match — still hidden from a Scala consumer). `Visibility.LOCAL` is structurally unreachable at this
     * layer (a local declaration lives inside a function body, which metadata does not model at all) but
     * falls through the same defensive `else`. */
    override fun Visibility.toKotlin(): KVisibility = when (this) {
        Visibility.PUBLIC -> KVisibility.PUBLIC
        Visibility.PROTECTED -> KVisibility.PROTECTED
        Visibility.INTERNAL -> KVisibility.INTERNAL
        Visibility.PRIVATE -> KVisibility.PRIVATE
        Visibility.PRIVATE_TO_THIS -> KVisibility.PRIVATE
        else -> KVisibility.PUBLIC
    }

    /** Declaration-site (or use-site projection) variance, carried verbatim in both directions:
     * `Crate<out T>`'s `T` is `KmVariance.OUT`, `Sink<in T>`'s `T` is `KmVariance.IN`. `KmVariance`'s three
     * cases map 1:1 onto `KVariance`'s. */
    override fun KmVariance.toKotlin(): KVariance = when (this) {
        KmVariance.INVARIANT -> KVariance.INVARIANT
        KmVariance.IN -> KVariance.IN
        KmVariance.OUT -> KVariance.OUT
    }
}
