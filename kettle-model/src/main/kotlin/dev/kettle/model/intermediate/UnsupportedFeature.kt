package dev.kettle.model.intermediate

/**
 * One place in Kotlin source, as a file name and a 1-based line. Purely descriptive — kettle-model has no
 * compiler dependency, so this is filled in by `IrModuleExtractor` from `IrFile.fileEntry.name` +
 * `fileEntry.getLineNumber(startOffset) + 1`.
 */
data class KSourceLocation(val fileName: String, val line: Int) {
    init {
        require(fileName.isNotBlank()) { "KSourceLocation needs a file name" }
        require(line >= 0) { "KSourceLocation line must be non-negative, got $line" }
    }

    /** `Either.kt:488`, or just `Either.kt` when the line is unknown (0). */
    override fun toString(): String = if (line <= 0) fileName else "$fileName:$line"

    companion object {
        val UNKNOWN: KSourceLocation = KSourceLocation("<unknown>", 0)
    }
}

/**
 * The categories of Kotlin construct Kettle deliberately does not represent.
 *
 * This is the registry: adding a row here is how a gap gets declared, and every category maps to a
 * requirements-tracking entry so a diagnostic always tells a user where the gap is tracked. Categories are
 * about the CONSTRUCT, never about a particular library.
 */
enum class UnsupportedConstruct(val label: String, val trackedAs: String) {
    APPLIED_GENERIC_TYPE("applied generic type", "v1 representability limit"),
    HIGHER_KINDED_TYPE("higher-kinded type", "v1 representability limit"),
    KOTLIN_FUNCTION_TYPE("Kotlin function type", "v1 representability limit"),
    NESTED_CLASS("nested class", "v1 representability limit"),
    NESTED_TYPE_REFERENCE("nested-class type reference", "v1 representability limit"),

    /**
     * A Kotlin `inner class` sub-case Kettle does not represent. Distinct from [NESTED_CLASS], which is
     * about a STATIC nested declaration Kettle cannot host on the outer's companion: this category is
     * specifically about the OUTER-INSTANCE relationship. The single-level case is supported; anything
     * that captures outer type parameters, nests more than one level, or lives inside a companion/`object`
     * is refused here — loudly, with a location, rather than silently producing a wrong-arity constructor
     * and a `NoSuchMethodError` at the consumer's runtime.
     */
    INNER_CLASS("inner class", "INNER-01"),
    METHOD_TYPE_PARAMETER("method-level type parameter", "v1 representability limit"),

    /**
     * Kotlin CONTEXT PARAMETERS (`context(name: Type)`) are represented — this constant no longer covers
     * them. It remains the refusal category for the residual constructs Kettle still cannot represent
     * contextually (the `Raise` DSL surface, and any context shape whose TASTY encoding is unmeasured).
     * The enum NAME is retained for source compatibility with existing tests.
     */
    CONTEXT_RECEIVER_OR_RAISE("unrepresentable context/Raise construct", "FUTURE-02"),
    SUSPEND_FUNCTION("suspend function", "FUTURE-03"),

    /**
     * A `suspend fun` that ALSO carries a Kotlin default-valued parameter. The trailing synthetic
     * `Continuation` parameter this milestone's suspend-mapping machinery appends and kotlinc's own
     * `<name>$default` mask-based overload synthesis have never been measured together — SC4
     * (`.planning/ROADMAP.md` Phase 51) explicitly sanctions a named, located refusal for this exact
     * compounding scenario rather than risking an unverified emitted shape.
     */
    SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING("suspend function with a default-valued parameter", "SUSPEND-02"),

    /**
     * A `suspend fun` whose own erased shape is ALSO a value-class-mangled host (a `@JvmInline value class`
     * parameter or return in a direct, non-nullable position). 51-04's own real end-to-end measurement found
     * `SuspendRuntimeBacking.verify` (51-03) performs an EXACT host-name/descriptor lookup only -- unlike the
     * ordinary-forwarder path, it never consults `Forwarder.hostNameResolution`/`KOTLIN_VALUE_CLASS_MANGLED` --
     * so a value-class-erased suspend function's real compiled host method (kotlinc's own `<name>-<hash>`
     * mangled name) is never found, and the suspend forwarder is silently SKIPPED (a real, located
     * `"kettle: suspend forwarder ..."` diagnostic) even though the function's own TASTY signature is still
     * emitted -- leaving a callable-looking Scala member with no working forwarder behind it. Refused here
     * instead, before emission, mirroring [SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING]'s own precedent exactly.
     */
    SUSPEND_VALUE_CLASS_COMPOUNDING("suspend function with a @JvmInline value class parameter or return", "SUSPEND-02"),
    REIFIED_TYPE_PARAMETER("reified type parameter", "FUTURE-01"),
    VALUE_CLASS("@JvmInline value class", "FUTURE-05"),

    /**
     * A `@JvmInline value class`'s own declared member with no real instance-dispatchable form on the
     * compiled class (kotlinc compiles it static-only, since nothing else needs it dispatchable). The
     * class itself still derives and ships; only this one member is refused, per-member, not the class.
     */
    VALUE_CLASS_MEMBER_BRIDGE("@JvmInline value class member with no instance-dispatchable form", "VALCLASS-07"),
    DELEGATED_PROPERTY("delegated property", "FIDELITY-04"),

    /**
     * Used by `KotlinToScala3Mapper.resolveDefaultOverloadCollisions`: when a synthesized non-trailing
     * single-drop overload's JVM-erased signature collides with an existing overload of the same name,
     * that specific overload is refused with a located diagnostic (the omitted parameter must then be
     * supplied explicitly) and the module still compiles. Also used for a Kotlin SECONDARY constructor
     * that carries a defaulted parameter, which Kettle does not represent. Cases that still degrade
     * SILENTLY rather than refuse (an abstract member's defaults, an extension/contextual function's
     * defaults) are unchanged.
     */
    DEFAULT_ARGUMENT("default argument", "FIDELITY-01"),
    OPERATOR_OVERLOAD("operator overload", "FIDELITY-02"),
    TYPE_ALIAS("type alias", "v1 representability limit"),
    MULTIPLE_UPPER_BOUNDS("multiple upper bounds", "v1 representability limit"),
    UNNAMED_PACKAGE("declaration in the default (unnamed) package", "v1 representability limit"),
    NON_IDENTIFIER_NAME("name that is not a plain identifier", "v1 representability limit"),
    SEALED_HIERARCHY_NOT_EMITTABLE("sealed hierarchy with an unemittable child", "SEALED-01"),
    MEMBER_NAME_COLLISION("member name collision with a synthesized member", "v1 representability limit"),

    /**
     * A class-level (or trait/enum-class-level) type parameter whose upper bound is an APPLIED type — e.g.
     * `class Sorter<T : Comparable<T>>` — cannot currently be emitted for a real Scala consumer. The
     * class-level bound-writing path writes the tree-position `APPLIEDtpt` (162) tag where real scalac's
     * class-level `TYPEBOUNDS` hi-slot expects the semantic `APPLIEDtype` (161) tag, causing
     * `scala.MatchError: 162` while a real Scala consumer unpickles the class. General to ANY applied
     * class-level upper bound, self-referential or not. A class-level bound consisting ONLY of plain
     * (non-applied) traits is UNAFFECTED and still ships.
     */
    CLASS_LEVEL_APPLIED_FBOUND("class-level applied type-parameter bound", "BOUNDS-02 residual (v2)"),

    /**
     * A METHOD (or top-level function) type parameter whose own upper bound transitively references
     * itself — e.g. `fun <T : Comparable<T>> maxOf(...)` — cannot currently be called from a real Scala
     * consumer. `JvmErasure.descriptorOf` erases the bounded method type-param to `Object` in the
     * module-facade forwarder's descriptor, which no longer matches kotlinc's real, bound-erased method —
     * `RuntimeBackingSpec` skips the forwarder and a real Scala consumer's call fails. A SIBLING-typed
     * bound (e.g. Arrow's `Atomic.update <V, U: V, R>`, where `U`'s bound is `V`, not `U`) is NOT
     * self-referential and is unaffected. The class-level applied-bound case ([CLASS_LEVEL_APPLIED_FBOUND])
     * is a DIFFERENT root cause and unaffected by this category.
     */
    FBOUNDED_METHOD_TYPE_PARAMETER("f-bounded method type parameter", "BOUNDS-02 residual (v2)"),

    /**
     * A METHOD or CONSTRUCTOR type parameter whose upper bound references a type parameter declared by an
     * ENCLOSING CLASS — e.g. `class LensInjector<IN, OUT> { fun <R : OUT> invoke(v: R, t: IN): IN }`.
     * `Scala3TreePickler.defDef` calls `selfAwareConstructorLevelTypeParam` with `owner = null`, so the
     * bound's `TYPEREF` for the class type parameter has no enclosing class to qualify against and
     * `typeRef` throws `IllegalArgumentException`. Since `DerivedJarAssembler`'s emit loop has no per-unit
     * `try/catch`, one such member would abort the whole jar (seen in real `org.http4k:http4k-core`'s
     * `LensExtractor`/`LensInjector`/`BiDiLens`), so it is refused instead and the containing jar derives
     * with a small, named skip set. Distinct from [FBOUNDED_METHOD_TYPE_PARAMETER] (a SELF-referential
     * method bound; a JVM erasure residual) and [CLASS_LEVEL_APPLIED_FBOUND] (a class-level APPLIED bound;
     * a TASTY tag-selection bug). A method bound referencing another METHOD type parameter of the same
     * method (Arrow's `Atomic.update <V, U : V, R>`) is unaffected and still ships.
     */
    ENCLOSING_CLASS_TYPE_PARAM_BOUND(
        "method type-parameter bound referencing an enclosing class type parameter",
        "v1.5 candidate",
    ),
    OTHER("unsupported construct", "v1 representability limit"),
}

/**
 * One declaration Kettle refused to represent, and why. The whole point is that the gap is DIAGNOSABLE:
 * category + declaration + location + reason, never a bare string.
 */
data class UnsupportedFeature(
    val construct: UnsupportedConstruct,
    val declarationKind: String,
    val declarationName: String,
    val reason: String,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
) {
    init {
        require(declarationKind.isNotBlank()) { "UnsupportedFeature needs a declaration kind" }
        require(declarationName.isNotBlank()) { "UnsupportedFeature needs a declaration name" }
        require(reason.isNotBlank()) { "UnsupportedFeature needs a reason" }
    }

    /** The human-readable diagnostic line. */
    fun render(): String = "$declarationKind $declarationName: $reason" +
        (if (location == KSourceLocation.UNKNOWN) "" else " [at $location]") +
        " [${construct.label}; tracked as ${construct.trackedAs}]"
}
