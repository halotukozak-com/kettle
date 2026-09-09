package dev.kettle.model.intermediate

/**
 * One place in Kotlin source, as a file name and a 1-based line. Purely descriptive — kettle-model has no
 * compiler dependency (INFRA-04), so this is filled in by `IrModuleExtractor` from
 * `IrFile.fileEntry.name` + `fileEntry.getLineNumber(startOffset) + 1`.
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
 * The v1 categories of Kotlin construct Kettle deliberately does not represent.
 *
 * This is the REGISTRY: adding a row here is how a future phase declares a new gap, and every category
 * maps to a REQUIREMENTS.md entry (a v2/FUTURE requirement, or an Out-of-Scope table row) so a diagnostic
 * always tells a user where the gap is tracked. Categories are about the CONSTRUCT, never about a
 * particular library.
 */
enum class UnsupportedConstruct(val label: String, val trackedAs: String) {
    APPLIED_GENERIC_TYPE("applied generic type", "v1 representability limit"),
    HIGHER_KINDED_TYPE("higher-kinded type", "v1 representability limit"),
    KOTLIN_FUNCTION_TYPE("Kotlin function type", "v1 representability limit"),
    NESTED_CLASS("nested class", "v1 representability limit"),
    NESTED_TYPE_REFERENCE("nested-class type reference", "v1 representability limit"),
    /**
     * A Kotlin `inner class` sub-case Kettle does not represent (INNER-01, Phase 13). Distinct from
     * [NESTED_CLASS], which is about a STATIC nested declaration Kettle cannot host on the outer's
     * companion: this category is specifically about the OUTER-INSTANCE relationship. Phase 13 closes the
     * single-level case; everything that captures outer TYPE parameters, nests more than one level, or lives
     * inside a companion/`object` is deferred to v2 and refused here — loudly, with a location, replacing
     * what used to be a silent wrong-arity constructor and a real `NoSuchMethodError` at the consumer's
     * runtime (`.planning/REQUIREMENTS.md` § Inner Classes, and its "Deferred (v2+)" note).
     */
    INNER_CLASS("inner class", "INNER-01"),
    METHOD_TYPE_PARAMETER("method-level type parameter", "v1 representability limit"),
    /**
     * Kotlin CONTEXT PARAMETERS (`context(name: Type)`) are represented as of Phase 10/CTXREC-01 — this
     * constant no longer covers them. It remains the refusal category for the residual constructs Kettle
     * still cannot represent contextually (the `Raise` DSL surface, and any context shape whose TASTY
     * encoding is unmeasured). The enum NAME is retained for source compatibility with existing tests.
     */
    CONTEXT_RECEIVER_OR_RAISE("unrepresentable context/Raise construct", "FUTURE-02"),
    SUSPEND_FUNCTION("suspend function", "FUTURE-03"),
    REIFIED_TYPE_PARAMETER("reified type parameter", "FUTURE-01"),
    VALUE_CLASS("@JvmInline value class", "FUTURE-05"),
    DELEGATED_PROPERTY("delegated property", "FIDELITY-04"),
    /**
     * Used since Phase 14 (DEFARG-02) by `KotlinToScala3Mapper.resolveDefaultOverloadCollisions`: when a
     * synthesized non-trailing single-drop overload's JVM-erased signature collides with an existing
     * overload of the same name, that specific overload is refused with a located diagnostic (the omitted
     * parameter must then be supplied explicitly) and the module still compiles. DEFARG-03 additionally
     * uses it for a Kotlin SECONDARY constructor that carries a defaulted parameter, which Kettle does not
     * represent. Cases that still degrade SILENTLY rather than refuse (an abstract member's defaults, an
     * extension/contextual function's defaults) are unchanged.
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
     * `class Sorter<T : Comparable<T>>` — cannot currently be emitted for a real Scala consumer (BOUNDS-02
     * residual, Phase 16). `classLevelTypeParam`'s bound-writing path (untouched by this guard; the fix is
     * deferred to v2, `REQUIREMENTS.md` § v2+) writes the tree-position `APPLIEDtpt` (162) tag where real
     * scalac's class-level `TYPEBOUNDS` hi-slot expects the semantic `APPLIEDtype` (161) tag — causing
     * `scala.MatchError: 162` while a real Scala consumer unpickles the class
     * (`16-PROTOTYPE-FINDINGS.md` § "Open Question 1 resolved"). General to ANY applied class-level upper
     * bound, self-referential or not — not narrowly an f-bound-specific check. A class-level bound
     * consisting ONLY of plain (non-applied) traits is UNAFFECTED and still ships (Phase 15,
     * `IntersectionBoundShapeAcceptanceTest`). The user chose refuse-with-diagnostic + defer-to-v2 over
     * fixing the tag now, 2026-09-03, mirroring `BOUNDS-01`'s own erasure-divergence descope (Phase 15).
     */
    CLASS_LEVEL_APPLIED_FBOUND("class-level applied type-parameter bound", "BOUNDS-02 residual (v2)"),
    /**
     * A METHOD (or top-level function) type parameter whose own upper bound transitively references
     * itself — e.g. `fun <T : Comparable<T>> maxOf(...)` — cannot currently be called from a real Scala
     * consumer (BOUNDS-02 residual, Phase 16, measured 16-03 Task 2). The root cause is Phase 15's own
     * Problem B (`15-02-SUMMARY.md`): `JvmErasure.descriptorOf` erases the bounded method type-param to
     * `Object` in the module-facade forwarder's descriptor, which no longer matches kotlinc's real,
     * bound-erased method — `RuntimeBackingSpec` skips the forwarder (`runtimeBacking.skipped`) and a real
     * Scala consumer's call fails. `JvmErasure` is NOT modified here; the fix is deferred to v2
     * (`REQUIREMENTS.md` § v2+ BOUNDS-01 residual). A SIBLING-typed bound (e.g. Arrow's
     * `Atomic.update <V, U: V, R>`, where `U`'s bound is `V`, not `U`) is NOT self-referential and is
     * unaffected. The class-level applied-bound case ([CLASS_LEVEL_APPLIED_FBOUND]) is a DIFFERENT root
     * cause and unaffected by this category.
     */
    FBOUNDED_METHOD_TYPE_PARAMETER("f-bounded method type parameter", "BOUNDS-02 residual (v2)"),
    /**
     * A METHOD or CONSTRUCTOR type parameter whose upper bound references a type parameter declared by an
     * ENCLOSING CLASS — e.g. `class LensInjector<IN, OUT> { fun <R : OUT> invoke(v: R, t: IN): IN }`.
     * `Scala3TreePickler.defDef` calls `selfAwareConstructorLevelTypeParam` with `owner = null`, so the
     * bound's `TYPEREF` for the class type parameter has no enclosing class to qualify against and
     * `typeRef` throws `IllegalArgumentException: type-parameter reference '<N>' has no enclosing class to
     * qualify it`. Because `DerivedJarAssembler`'s emit loop has no per-unit `try/catch`, ONE such member
     * aborts the WHOLE jar — measured in exactly 3 real `org.http4k:http4k-core:6.58.0.0` units
     * (`org.http4k.lens.LensExtractor` / `LensInjector` / `BiDiLens`), 31-RESEARCH.md step 9.
     *
     * This is a DISTINCT generics gap, not one of v1.4's five diagnosed findings. Per the user decision of
     * 2026-09-09 (.planning/research/post-v1.4-candidates.md § "Thread 2"), v1.4 only REFUSES it — Kettle's normal skip-with-warning
     * contract — so the containing jar derives with a small, named, documented skip set instead of aborting.
     * The REAL fix (thread `owner` into `defDef`'s type-parameter-bound pickling, plus a per-unit
     * `try/catch` in the emit loop) is a v1.5 item. Deliberately distinct from
     * [FBOUNDED_METHOD_TYPE_PARAMETER] (a SELF-referential method bound; a different root cause, a JVM
     * erasure residual) and from [CLASS_LEVEL_APPLIED_FBOUND] (a class-level APPLIED bound; a TASTY
     * tag-selection bug). A method bound referencing another METHOD type parameter of the same method
     * (Arrow's `Atomic.update <V, U : V, R>`) is NOT affected and still ships.
     */
    ENCLOSING_CLASS_TYPE_PARAM_BOUND("method type-parameter bound referencing an enclosing class type parameter", "v1.5 candidate"),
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

    /**
     * The human-readable diagnostic line.
     *
     * The prefix `"$declarationKind $declarationName: $reason"` is CHARACTER-IDENTICAL to what
     * `KotlinToScala3Mapper.diagnostic()` produced before 08-04, so every existing test asserting on
     * diagnostic text keeps passing; the location and category are appended, never prepended.
     */
    fun render(): String =
        "$declarationKind $declarationName: $reason" +
            (if (location == KSourceLocation.UNKNOWN) "" else " [at $location]") +
            " [${construct.label}; tracked as ${construct.trackedAs}]"
}
