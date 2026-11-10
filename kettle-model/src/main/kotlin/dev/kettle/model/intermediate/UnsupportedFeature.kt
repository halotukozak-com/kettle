package dev.kettle.model.intermediate

import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString

/**
 * One place in Kotlin source, as a file name and a 1-based line. Purely descriptive — kettle-model has no
 * compiler dependency, so this is filled in by `IrModuleExtractor` from `IrFile.fileEntry.name` +
 * `fileEntry.getLineNumber(startOffset) + 1`.
 */
data class KSourceLocation(val fileName: NonEmptyString, val line: Int) {
    init {
        require(line >= 0) { "KSourceLocation line must be non-negative, got $line" }
    }

    /** `Either.kt:488`, or just `Either.kt` when the line is unknown (0). */
    override fun toString(): String = if (line <= 0) fileName.toString() else "$fileName:$line"

    companion {
        val UNKNOWN: KSourceLocation = KSourceLocation(NES("<unknown>"), 0)
    }
}

/**
 * The categories of Kotlin construct Kettle deliberately does not represent.
 *
 * This is the registry: adding a row here is how a gap gets declared. Categories are about the CONSTRUCT,
 * never about a particular library. [trackedAs] is the label printed at the end of every diagnostic
 * (`[<label>; tracked as <trackedAs>]`); several values are historical identifiers that existing
 * acceptance tests pin verbatim, so treat them as stable text, not as a live pointer to an open item.
 * `docs/UNSUPPORTED_CONSTRUCTS.md` explains, per category, what is refused today, why, and what would
 * allow supporting it.
 */
enum class UnsupportedConstruct(val label: String, val trackedAs: String) {
    /**
     * Raised only for `kotlin.Array` with a type-argument count other than one (a star-projected
     * `Array<*>` has none), which cannot map to `scala.Array[T]`. Every other applied type is representable.
     */
    APPLIED_GENERIC_TYPE("applied generic type", "v1 representability limit"),
    NESTED_CLASS("nested class", "v1 representability limit"),
    NESTED_TYPE_REFERENCE("nested-class type reference", "v1 representability limit"),

    /**
     * A Kotlin `inner class` sub-case Kettle does not represent. Distinct from [NESTED_CLASS], which is
     * about a STATIC nested declaration Kettle cannot host on the outer's companion: this category is
     * specifically about the OUTER-INSTANCE relationship. The single-level case is supported, including
     * one nested in a generic outer class (the outer's type parameters are promoted onto the inner
     * class). Refused, loudly and with a location rather than as a wrong-arity constructor and a
     * `NoSuchMethodError` at the consumer's runtime: an inner `data class`, an inner class inside a
     * companion or `object`, and a chain of more than one inner level.
     */
    INNER_CLASS("inner class", "INNER-01"),

    /**
     * A `suspend fun` that ALSO carries a Kotlin default-valued parameter. The trailing synthetic
     * `Continuation` parameter the suspend mapping appends and kotlinc's own `<name>$default`
     * mask-based overload synthesis have never been measured together, so this is a named, located
     * refusal for this exact compounding scenario rather than risking an unverified emitted shape.
     */
    SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING("suspend function with a default-valued parameter", "SUSPEND-02"),

    /**
     * A `suspend fun` whose own erased shape is ALSO a value-class-mangled host (a `@JvmInline value class`
     * parameter or return in a direct, non-nullable position). The suspend forwarder lookup is an EXACT
     * host-name/descriptor match only -- unlike the ordinary-forwarder path it never consults
     * `Forwarder.hostNameResolution`/`KOTLIN_VALUE_CLASS_MANGLED` -- so kotlinc's real `<name>-<hash>`
     * mangled method is never found and the forwarder would be silently SKIPPED while the function's TASTY
     * signature is still emitted, leaving a callable-looking Scala member with nothing behind it. Refused
     * before emission instead, mirroring [SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING].
     */
    SUSPEND_VALUE_CLASS_COMPOUNDING(
        "suspend function with a @JvmInline value class parameter or return",
        "SUSPEND-02",
    ),
    REIFIED_TYPE_PARAMETER("reified type parameter", "FUTURE-01"),

    /**
     * A `@JvmInline value class` shape the table-stakes erase path cannot represent: a generic value
     * class, one with a default-valued parameter, a bare type-parameter return, a value-class `vararg`, or a
     * non-public constructor. Plain single-field value classes over a primitive or `String` are
     * supported.
     */
    VALUE_CLASS("@JvmInline value class", "FUTURE-05"),

    /**
     * A `@JvmInline value class`'s own declared member with no real instance-dispatchable form on the
     * compiled class (kotlinc compiles it static-only, since nothing else needs it dispatchable). The
     * class itself still derives and ships; only this one member is refused, per-member, not the class.
     */
    VALUE_CLASS_MEMBER_BRIDGE(
        "@JvmInline value class member with no instance-dispatchable form",
        "VALCLASS-07",
    ),

    /**
     * Used by `KotlinToScala3Mapper.resolveDefaultOverloadCollisions`: when a synthesized non-trailing
     * single-drop overload's JVM-erased signature collides with an existing overload of the same name,
     * that specific overload is refused with a located diagnostic (the omitted parameter must then be
     * supplied explicitly) and the module still compiles. Also used for a Kotlin SECONDARY constructor
     * that carries a defaulted parameter, which Kettle does not represent. Interface and abstract members
     * and top-level extension functions DO get default-argument overloads; a class-member extension
     * function and a signature over the overload budget get none, silently.
     */
    DEFAULT_ARGUMENT("default argument", "FIDELITY-01"),

    /**
     * A type alias Kettle does not emit as an alias: it is expanded at the use site, and the alias
     * declaration itself is refused when it cannot be expanded to a platform class (the
     * `expandsToPlatformClass` gate in the mapper). Generic aliases are emitted as `LAMBDAtpt` aliases.
     */
    TYPE_ALIAS("type alias", "v1 representability limit"),
    UNNAMED_PACKAGE("declaration in the default (unnamed) package", "v1 representability limit"),
    NON_IDENTIFIER_NAME("name that is not a plain identifier", "v1 representability limit"),

    /**
     * A sealed hierarchy with a child Kettle cannot emit (for example a `Nothing`-typed or otherwise
     * unemittable subclass). The class itself still ships, as an open type without the sealed
     * `PermittedSubclasses` closure, and the located diagnostic names the child.
     */
    SEALED_HIERARCHY_NOT_EMITTABLE("sealed hierarchy with an unemittable child", "SEALED-01"),

    /**
     * A member whose Scala name would clash with another declaration in the same emitted unit. Raised at
     * more than one site with different meanings: a cross-file facade merge, a companion `apply`
     * re-homing, an operator alias, a synthesized companion member, and receiver and context
     * parameter name clashes. The `reason` text says which.
     */
    MEMBER_NAME_COLLISION("member name collision with a synthesized member", "v1 representability limit"),

    /**
     * A class-level (or trait/enum-class-level) type parameter whose upper bound shape the class-level
     * bound-writing path cannot emit: several bounds at once, or a bound that names another type
     * parameter. A single bound, including a self-referencing one such as `class Sorter<T : Comparable<T>>`,
     * ships (`ClassLevelFBoundNarrowingTest`); the earlier `scala.MatchError: 162` from writing the
     * tree-position `APPLIEDtpt` tag in the `TYPEBOUNDS` hi-slot is fixed. A class-level bound consisting
     * only of plain (non-applied) traits is unaffected.
     */
    CLASS_LEVEL_APPLIED_FBOUND("class-level applied type-parameter bound", "BOUNDS-02 residual (v2)"),

    /**
     * A METHOD (or top-level function) type parameter with MULTIPLE upper bounds one of which references
     * the parameter itself. A single self-referencing bound -- `fun <T : Comparable<T>> maxOf(...)` --
     * ships. A SIBLING-typed bound (Arrow's `Atomic.update <V, U : V, R>`) is not self-referential and is
     * unaffected. Distinct from [CLASS_LEVEL_APPLIED_FBOUND], which is the class-level shape.
     */
    FBOUNDED_METHOD_TYPE_PARAMETER("f-bounded method type parameter", "BOUNDS-02 residual (v2)"),
    OTHER("unsupported construct", "v1 representability limit"),
}

/**
 * One declaration Kettle refused to represent, and why. The whole point is that the gap is DIAGNOSABLE:
 * category + declaration + location + reason, never a bare string.
 */
data class UnsupportedFeature(
    val construct: UnsupportedConstruct,
    val declarationKind: NonEmptyString,
    val declarationName: NonEmptyString,
    val reason: NonEmptyString,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
) {

    /** The human-readable diagnostic line. */
    fun render(): String = "$declarationKind $declarationName: $reason" +
        (if (location == KSourceLocation.UNKNOWN) "" else " [at $location]") +
        " [${construct.label}; tracked as ${construct.trackedAs}]"
}
