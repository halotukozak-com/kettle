package halotukozak.kettle.model.intermediate

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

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
 * `docs/guide/unsupported-constructs.md` explains, per category, what is refused today, why, and what would
 * allow supporting it.
 */
enum class UnsupportedConstruct(val label: String, val trackedAs: String) {
    /**
     * A reference to a nested class that cannot be emitted: either its target was refused, or a path segment
     * is not a plain identifier. The second case is a measured limit: scalac flat-encodes `Outer$Weird name`
     * to `Outer$Weird$u0020name`, so no Scala-side reference reaches the real Kotlin class
     * (151-52-MEASUREMENTS.md). UNCONFIRMED until the `unsup151-52-*` fixtures are green on the pinned
     * compilers in CI.
     */
    NESTED_TYPE_REFERENCE("nested-class type reference", "v1 representability limit"),

    /**
     * A Kotlin `inner class` sub-case Kettle does not represent. This category is
     * about the OUTER-INSTANCE relationship. The single-level case is supported, including
     * one nested in a generic outer class (the outer's type parameters are promoted onto the inner
     * class). Refused, loudly and with a location rather than as a wrong-arity constructor and a
     * `NoSuchMethodError` at the consumer's runtime: an inner `data class` and an inner class inside a
     * companion or `object`. Multi-level chains are hosted level by level. No committed (c) proof exists for
     * the remaining shapes; they are lift candidates.
     */
    INNER_CLASS("inner class", "INNER-01"),

    /**
     * A `suspend fun` returning a `@JvmInline value class` over a REFERENCE type. kotlinc delivers the bare
     * underlying value when the function completes without suspending and the box after a suspension, so no
     * single Scala result type is correct on both paths. A value class over a primitive always delivers the
     * box and is supported. Refused before emission instead.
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
     * Raised at two sites. `resolveDefaultOverloadCollisions`: a synthesized non-trailing default-argument
     * overload whose JVM-erased signature collides with an existing overload of the same name is
     * skipped with a located diagnostic (the parameter must then be supplied explicitly; plan 34 probe:
     * a Scala default getter cannot read earlier parameters or reproduce kotlinc's `name$default`, and
     * `(using DummyImplicit)` leaves the call ambiguous). `diagnoseSecondaryConstructors`: a public
     * secondary constructor with a defaulted parameter that sits in a nested class or takes a
     * value-class or unrepresentable parameter type. Other secondary constructors with defaults derive
     * (plan 12), as do interface, abstract and top-level extension members.
     */
    DEFAULT_ARGUMENT("default argument", "FIDELITY-01"),

    /**
     * A sealed hierarchy with a child Kettle cannot emit (for example a `Nothing`-typed or otherwise
     * unemittable subclass). The class itself still ships, as an open type without the sealed
     * `PermittedSubclasses` closure, and the located diagnostic names the child.
     *
     * The `@Metadata` versus `PermittedSubclasses` disagreement is retained as a (c), pinned by
     * `PermittedSubclassesDisagreementTest`. The other triggers (hidden child with an unrepresentable
     * supertype, no committed (c) proof) are lift candidates.
     */
    SEALED_HIERARCHY_NOT_EMITTABLE("sealed hierarchy with an unemittable child", "SEALED-01"),

    /**
     * A member whose Scala name or erased signature would clash with another declaration in the same
     * emitted unit. Every remaining raise site has a measured (c) control on the pinned compiler: a
     * companion `apply` re-homing or synthesized member whose erased signature is already occupied
     * (`unsup151-56-control-occupied-apply`, `unsup151-56-control-value-class-same-apply`), an extension
     * receiver named like a companion (`unsup151-25-control-extension-named-like-companion`), an operator
     * alias onto a second `apply` (`unsup151-24-control-operator-alias-collision`) and an encoded-name
     * collision (`unsup151-15-control-encoded-name-collision`). The value-versus-value cross-file guard
     * and the property-named-like-a-companion guard are unreachable (kotlinc rejects the source). The
     * `reason` text says which.
     */
    MEMBER_NAME_COLLISION("member name collision with a synthesized member", "v1 representability limit"),

    /**
     * A class-level (or trait/enum-class-level) type parameter with SEVERAL interface-only bounds, one of
     * them applied (`class Ranked<T> where T : Comparable<T>, T : java.io.Serializable`). kotlinc erases
     * it to the first bound while dotc's `erasedGlb` picks an interface by its own order, so the host
     * class lacks the descriptors a Scala caller links against (measured `NoSuchMethodError`, plan 32;
     * control `unsup151-32-control-multi-bound-interfaces`). A single bound, a sibling-parameter bound
     * and a class-led multi-bound ship. Not a (c): reconciling it needs overloads on the host class, so
     * it stays open as a (b) lift.
     */
    CLASS_LEVEL_APPLIED_FBOUND("class-level applied type-parameter bound", "BOUNDS-02 residual (v2)"),

    /**
     * A CLASS-MEMBER method type parameter with MULTIPLE upper bounds one of which references the
     * parameter itself. A single self-referencing bound ships, and so does the multi-bound form on a
     * top-level or object function (a facade forwarder carries the Scala erasure, plan 33). A class
     * member has no forwarder to reconcile kotlinc's first-bound erasure with dotc's `erasedGlb` (control
     * `unsup151-33-control-class-member`). Not a (c): it stays open as a (b) lift. Distinct from
     * [CLASS_LEVEL_APPLIED_FBOUND], which is the class-level shape.
     */
    FBOUNDED_METHOD_TYPE_PARAMETER("f-bounded method type parameter", "BOUNDS-02 residual (v2)"),
}

/**
 * One declaration Kettle refused to represent, and why. The whole point is that the gap is DIAGNOSABLE:
 * category + declaration + location + reason, never a bare string.
 */
class UnsupportedFeature(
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
