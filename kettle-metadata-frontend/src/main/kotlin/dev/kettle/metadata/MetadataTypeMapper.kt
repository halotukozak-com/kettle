package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVariance
import dev.kettle.model.intermediate.KVisibility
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

/**
 * Kotlin's own built-in/"magic" types -- the compiler recognizes these structurally and NONE of them carry a
 * physical `.class` file in ANY real jar. MEASURED (2026-09-04, `unzip -l` against the real, pinned
 * `kotlin-stdlib-2.4.0.jar`): zero matches for every name below (the SAME finding `20-02-SUMMARY.md` already
 * made specifically for `kotlin/CharSequence`/`kotlin/String`, generalized here to the full set this plan's
 * differential test actually exercises plus their obvious siblings). [ClasspathIndex.resolve] can NEVER
 * succeed for one of these, on ANY classpath -- treating that as an "unresolved classifier" diagnostic would
 * flood the diagnostics list for essentially every ordinary type reference in any real fixture (caught by
 * this plan's own EXTRACT-05 differential test: "the metadata path reports zero diagnostics on the clean core
 * fixture"). None of these can ever be a `@JvmInline value class`, so `isValueClass = false` (with no
 * `valueClassUnderlying`/`valueClassHasExtraSupertype`) is already the fully correct answer without any
 * cross-class read at all -- this mirrors `MetadataClassExtractor`'s own established precedent of recognizing
 * `kotlin/Any` BY NAME ALONE (20-04-SUMMARY.md) rather than resolving it. `kotlin/Unit` is deliberately
 * ABSENT from this set -- measured to have a real physical `.class` file (a genuine Kotlin `object`), so it
 * resolves normally.
 */
private val KOTLIN_BUILTIN_CLASSIFIERS: Set<ClassName> =
    setOf(
        "kotlin/Any", "kotlin/Nothing", "kotlin/Boolean", "kotlin/Char", "kotlin/Byte", "kotlin/Short",
        "kotlin/Int", "kotlin/Long", "kotlin/Float", "kotlin/Double", "kotlin/String", "kotlin/CharSequence",
        "kotlin/Comparable", "kotlin/Number", "kotlin/Throwable", "kotlin/Array", "kotlin/Enum",
        "kotlin/Annotation", "kotlin/Iterable", "kotlin/Collection", "kotlin/List", "kotlin/Set", "kotlin/Map",
        "kotlin/MutableIterable", "kotlin/MutableCollection", "kotlin/MutableList", "kotlin/MutableSet",
        "kotlin/MutableMap", "kotlin/ByteArray", "kotlin/IntArray", "kotlin/LongArray", "kotlin/ShortArray",
        "kotlin/FloatArray", "kotlin/DoubleArray", "kotlin/CharArray", "kotlin/BooleanArray",
        // Phase 24 / 24-02 (CVALID-01, forced by real Arrow's `Comparison.kt`/`Iterable.kt`): the SAME
        // compiler built-in classifiers above, under their `kotlin/collections/...` FULLY-QUALIFIED metadata
        // spelling -- MEASURED to appear literally this way (not the short `kotlin/List`-style form already
        // in this set) at some real Arrow call sites. Both spellings name the identical no-physical-.class
        // built-in; this is not a second type, just the long form Kotlin's own compiler also emits.
        "kotlin/collections/Iterable", "kotlin/collections/Collection", "kotlin/collections/List",
        "kotlin/collections/Set", "kotlin/collections/Map", "kotlin/collections/Map.Entry",
        "kotlin/collections/Iterator", "kotlin/collections/MutableIterator", "kotlin/collections/MutableIterable",
        "kotlin/collections/MutableCollection", "kotlin/collections/MutableList", "kotlin/collections/MutableSet",
        "kotlin/collections/MutableMap",
    )

/**
 * Phase 24 / 24-02 (CVALID-01, forced by real Arrow's `Comparison.kt`/`Iterable.kt`/the `raise` package's
 * function-typed parameters): Kotlin's own built-in function-type classifiers `kotlin/Function0` ..
 * `kotlin/Function22` -- the metadata-level `ClassId` `kettle-mapper`'s `Scala3TypeMapping.isKotlinFunctionType`
 * KDoc already documents as having "no `.class` file on any real classpath at all" (it is a SOURCE-level
 * compiler marker; the real JVM-backed class is the differently-named `kotlin.jvm.functions.FunctionN`,
 * resolved later by the mapper, never by this front-end). Same "no diagnostic, no resolve attempt" treatment
 * as [KOTLIN_BUILTIN_CLASSIFIERS] -- a set literal cannot express 23 near-identical names cleanly, hence a
 * regex sibling instead.
 */
private val KOTLIN_FUNCTION_TYPE_CLASSIFIER: Regex = Regex("^kotlin/Function[0-9]+$")

private fun ClassName.isKnownUnbackedBuiltin(): Boolean = this in KOTLIN_BUILTIN_CLASSIFIERS || KOTLIN_FUNCTION_TYPE_CLASSIFIER.matches(this)

/**
 * Resolution scope for `KmClassifier.TypeParameter(id)`. Metadata identifies a type parameter by a numeric
 * id that is scoped to the DECLARATION that owns it (19-SPIKE-VERDICT.md §4, `KTypeRef.isTypeParameterRef`;
 * 20-RESEARCH.md `KmTypeParameter.id`) — `class A<T> { fun <T> foo() }`'s two `T`s have different ids. This
 * stack is the ONE genuine bookkeeping difference from the IR path, which reads names directly off the IR
 * symbol.
 *
 * Immutable: [push] returns a NEW scope with one more (innermost) frame rather than mutating in place, so a
 * caller can hold on to the "before push" scope value and use it after the pushed declaration's frame has
 * gone out of scope — that is what "popping" means here, since there is no in-place pop operation.
 */
class TypeParameterScope private constructor(private val frames: List<Map<Int, String>>) {
    /** Pushes one more scope frame — [params]'s own `id -> name` map — as the new innermost frame. */
    fun push(params: List<KmTypeParameter>): TypeParameterScope = TypeParameterScope(frames + params.associate { it.id to it.name })

    /** Resolves [id] to a name, innermost frame first. `null` when no live frame declares this id. */
    fun nameOf(id: Int): String? {
        for (i in frames.indices.reversed()) {
            frames[i][id]?.let { return it }
        }
        return null
    }

    companion object {
        val EMPTY: TypeParameterScope = TypeParameterScope(emptyList())
    }
}

/**
 * Maps the leaf level of the metadata tree — types, type parameters, value parameters and visibility — onto
 * `kettle-model`. Each function here is a literal structural mirror of `IrModuleExtractor`'s own
 * `toKTypeRef`/`toKTypeParam`/`toKValueParam`/`toKVisibility`/`toKVariance` (20-03-PLAN.md), with the
 * metadata source substituted per 19-SPIKE-VERDICT.md §4's field table.
 *
 * Cross-class classifier reads (value-class detection, an unresolved-classifier check) go through [index] —
 * never a second jar walk of this module's own — so every read is lazy and memoized exactly once
 * ([ClasspathIndex.resolve]'s own contract). An unrepresentable or unresolved shape is always reported via
 * [diagnostics] and degraded to a best-effort value, never thrown ("skip with warning, never abort").
 */
class MetadataTypeMapper(
    private val index: ClasspathIndex,
    private val diagnostics: MetadataDiagnostics,
) {
    /**
     * `type.abbreviatedType` is DELIBERATELY never read here for ordinary mapping: `type.classifier` is
     * already fully expanded by the Kotlin compiler at every use site (20-RESEARCH.md `KmType.abbreviatedType`
     * KDoc, MEASURED probe 5) — reading `.classifier` directly and ignoring `.abbreviatedType` reproduces
     * `IrModuleExtractor`'s own expand-at-use-site behavior exactly. The ONE place `abbreviatedType` would
     * ever matter (recovering the alias NAME itself, not its expansion) is out of this function's scope.
     */
    fun toKTypeRef(
        type: KmType,
        scope: TypeParameterScope,
        location: KSourceLocation,
    ): KTypeRef =
        when (val classifier = type.classifier) {
            is KmClassifier.TypeParameter -> typeParameterRef(classifier.id, scope, location)
            is KmClassifier.Class -> classifierRef(classifier.name, type, scope, location)
            is KmClassifier.TypeAlias -> {
                // `KmClassifier.TypeAlias` can only legitimately appear inside `KmType.abbreviatedType`
                // (20-RESEARCH.md `KmClassifier` table) — `toKTypeRef` is never called on an
                // `abbreviatedType`, so reaching this branch means one was seen at the TOP level. Record it
                // and fall back to the same name-only shape an unresolved classifier gets below.
                diagnostics.skip(
                    classifier.name,
                    "unexpected top-level TypeAlias classifier (metadata should already have expanded it)",
                    location,
                )
                classifierRef(classifier.name, type, scope, location)
            }
        }

    private fun typeParameterRef(
        id: Int,
        scope: TypeParameterScope,
        location: KSourceLocation,
    ): KTypeRef {
        val name = scope.nameOf(id)
        if (name == null) {
            diagnostics.skip("type-parameter id $id", "no enclosing scope frame declares this id", location)
            return KTypeRef.typeParameter("T$id")
        }
        return KTypeRef.typeParameter(name)
    }

    private fun classifierRef(
        name: ClassName,
        type: KmType,
        scope: TypeParameterScope,
        location: KSourceLocation,
    ): KTypeRef {
        val (packageName, simpleName) = splitClassName(name)
        val typeArguments =
            type.arguments.mapNotNull { projection ->
                // `KmTypeProjection.STAR` (`*`) has a null `.type` and is DROPPED here, mirroring IR's own
                // `typeOrNull == null` drop for a star projection.
                projection.type?.let { toKTypeRef(it, scope, location) }
            }
        // Kotlin's own built-in/"magic" types (below) can NEVER resolve -- skip both the resolve call and
        // the diagnostic for them (see KOTLIN_BUILTIN_CLASSIFIERS' own KDoc). A genuinely unresolved
        // classifier (missing from an incomplete classpath) is still diagnosed exactly as before.
        // Phase 24 (24-RESEARCH.md §5): `name` is the raw, DOT-joined metadata ClassName (e.g.
        // "arrow/core/Either.Left" for a nested sealed subclass) but ClasspathIndex.resolve is ALWAYS keyed
        // by the $-joined ASM internal name -- toAsmInternalName() (promoted `internal` in
        // MetadataClassExtractor.kt for this exact call) normalizes the lookup KEY only; `name` itself (and
        // packageName/simpleName below) stays untouched, so KTypeRef's own dot-nested simpleName is unaffected.
        val resolved = if (name.isKnownUnbackedBuiltin()) null else index.resolve(name.toAsmInternalName())
        if (resolved == null && !name.isKnownUnbackedBuiltin()) {
            // Never a crash: an unresolved classifier still yields a legal KTypeRef built from the name
            // alone (packageName/simpleName are always available from the ClassName itself).
            diagnostics.skip(name, "unresolved classifier on the classpath", location)
        }
        val kmClass = (resolved as? ResolvedClassifier.KotlinAuthored)?.kmClass
        val isValueClass = kmClass?.isValue == true
        return KTypeRef(
            packageName = packageName,
            simpleName = simpleName,
            typeArguments = typeArguments,
            isTypeParameterRef = false,
            isNullable = type.isNullable,
            isValueClass = isValueClass,
            // `KmClass.inlineClassUnderlyingType`/`.inlineClassUnderlyingPropertyName` is a MORE DIRECT
            // candidate for this read (20-RESEARCH.md Open Question 3) — left for Phase 21 to measure since
            // Phase 20's fixtures contain no value class to measure it against. This reads the primary
            // constructor's single parameter instead, mirroring `IrModuleExtractor.toKTypeRef`'s own
            // `primaryConstructor?.parameters?.singleOrNull{...}` shape exactly.
            valueClassUnderlying = if (isValueClass) valueClassUnderlyingOf(kmClass, location) else null,
            valueClassHasExtraSupertype = if (isValueClass) kmClass.supertypes.any { !it.isKotlinAny() } else false,
        )
    }

    /** Resolves a value class's single primary-constructor parameter type — general-purpose from day one,
     * even though no Phase 20 fixture exercises it (see [classifierRef]'s own KDoc). */
    private fun valueClassUnderlyingOf(
        kmClass: KmClass,
        location: KSourceLocation,
    ): KTypeRef? {
        val primaryCtor = kmClass.constructors.firstOrNull { !it.isSecondary } ?: return null
        val param = primaryCtor.valueParameters.singleOrNull() ?: return null
        // A fresh scope rooted at the RESOLVED class's own type parameters — this is a foreign class read
        // via cross-class resolution, so the caller's scope (a different declaration entirely) does not apply.
        val ownScope = TypeParameterScope.EMPTY.push(kmClass.typeParameters)
        return toKTypeRef(param.type, ownScope, location)
    }

    /** True when [this] type's classifier is exactly `kotlin/Any` — used by [classifierRef] to decide
     * whether a value class declares an EXTRA supertype (an interface), mirroring
     * `IrModuleExtractor.isKotlinAny`. */
    private fun KmType.isKotlinAny(): Boolean {
        val c = classifier
        return c is KmClassifier.Class && c.name == "kotlin/Any"
    }

    /** Splits a metadata `ClassName` (slash-separated package, dot-nested simple name) on its LAST `/`,
     * matching IR's own `classId.packageFqName`/`classId.relativeClassName` split exactly — a nested class's
     * simple name stays dot-joined (`"Widget.Companion"`), never further split. A name with no `/` at all is
     * in the default package. */
    private fun splitClassName(name: ClassName): Pair<String, String> {
        val slash = name.lastIndexOf('/')
        return if (slash < 0) "" to name else name.substring(0, slash).replace('/', '.') to name.substring(slash + 1)
    }

    /**
     * MEASURED (this plan's own differential test, EXTRACT-05): unlike IR -- where `IrTypeParameter.superTypes`
     * ALWAYS carries an explicit `kotlin.Any` entry for an unbounded type parameter (Fir2Ir materializes it, a
     * real IR fact `IrModuleExtractor.toKTypeParam` merely reads off `superTypes` verbatim) -- `@Metadata`'s
     * `KmTypeParameter.upperBounds` is genuinely EMPTY for the same unbounded case (`Crate<out T>`/`Sink<in T>`,
     * confirmed against the real core fixture). This is the type-parameter-level sibling of
     * `MetadataClassExtractor`'s own already-documented `kotlin.Any` implicit-superclass rule -- the SAME
     * synthesis, applied here so `KTypeParam.upperBounds` matches the IR oracle exactly (a `full` Audit-1 row,
     * not a tolerated divergence).
     */
    fun toKTypeParam(
        param: KmTypeParameter,
        scope: TypeParameterScope,
        location: KSourceLocation,
    ): KTypeParam =
        KTypeParam(
            name = param.name,
            variance = toKVariance(param.variance),
            upperBounds =
                param.upperBounds.takeIf { it.isNotEmpty() }?.map { toKTypeRef(it, scope, location) }
                    // Kotlin's own default upper bound for an unbounded type parameter is `Any?` (NULLABLE),
                    // per the language spec -- confirmed here by direct equality against the IR oracle's own
                    // synthesized bound (a plain `isNullable = false` placeholder failed EXTRACT-05's
                    // differential test on the first attempt).
                    ?: listOf(KTypeRef(packageName = "kotlin", simpleName = "Any", isNullable = true)),
            isReified = param.isReified,
        )

    fun toKValueParam(
        param: KmValueParameter,
        scope: TypeParameterScope,
        location: KSourceLocation,
    ): KValueParam =
        KValueParam(
            name = param.name,
            type = toKTypeRef(param.type, scope, location),
            hasDefault = param.declaresDefaultValue,
        )

    /** Mirrors `IrModuleExtractor.toKVisibility`'s own defensive `else -> KVisibility.PUBLIC` catch-all
     * shape, with the one deliberate refinement `PRIVATE_TO_THIS -> KVisibility.PRIVATE` (closest semantic
     * match — still hidden from a Scala consumer). `Visibility.LOCAL` is structurally unreachable at this
     * layer (a local declaration lives inside a function body, which metadata does not model at all) but
     * falls through the same defensive `else`, per this project's "never assume, always defend" convention. */
    fun toKVisibility(visibility: Visibility): KVisibility =
        when (visibility) {
            Visibility.PUBLIC -> KVisibility.PUBLIC
            Visibility.PROTECTED -> KVisibility.PROTECTED
            Visibility.INTERNAL -> KVisibility.INTERNAL
            Visibility.PRIVATE -> KVisibility.PRIVATE
            Visibility.PRIVATE_TO_THIS -> KVisibility.PRIVATE
            else -> KVisibility.PUBLIC
        }

    /** Declaration-site (or use-site projection) variance, carried VERBATIM in both directions — MEASURED
     * (19-SPIKE-VERDICT.md §4 `KTypeParam.variance`): `Crate<out T>`'s `T` is `KmVariance.OUT`,
     * `Sink<in T>`'s `T` is `KmVariance.IN`. `KmVariance`'s three cases map 1:1 onto `KVariance`'s. */
    fun toKVariance(variance: KmVariance): KVariance =
        when (variance) {
            KmVariance.INVARIANT -> KVariance.INVARIANT
            KmVariance.IN -> KVariance.IN
            KmVariance.OUT -> KVariance.OUT
        }
}
