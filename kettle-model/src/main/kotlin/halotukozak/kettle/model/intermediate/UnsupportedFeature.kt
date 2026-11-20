package halotukozak.kettle.model.intermediate

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * One place in Kotlin source, as a file name and a 1-based line. Purely descriptive — kettle-model has no
 * compiler dependency, so this is filled in by `IrModuleExtractor` from `IrFile.fileEntry.name` +
 * `fileEntry.getLineNumber(startOffset) + 1`.
 */
public data class KSourceLocation(val fileName: NonEmptyString, val line: Int) {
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
 * never about a particular library. [label] is printed at the end of every diagnostic (`[<label>]`);
 * [reason] is one public-readable sentence on why the construct is refused (by design, an upstream limit, or
 * pending), shown on the guide page.
 * `docs/guide/unsupported-constructs.md` explains, per category, what is refused today, why, and what would
 * allow supporting it.
 */
public enum class UnsupportedConstruct(public val label: String, public val reason: String) {
    /**
     * A nested class that cannot be emitted, or a reference to one: its target was refused, a path segment of the
     * reference is not a plain identifier, or the class's own name is not a plain identifier. The last two are a
     * measured limit: scalac flat-encodes `Outer$Weird name` to `Outer$Weird$u0020name`, so no Scala-side
     * reference reaches the real Kotlin class. Such a class is refused with a diagnostic and is not emitted under
     * another name, which would break binary compatibility with the Kotlin class.
     */
    NESTED_TYPE_REFERENCE(
        "nested-class type reference",
        "A reference to a nested class that was itself refused, or whose name is not a plain identifier, cannot be written on the Scala side.",
    ),

    /**
     * A reference to a top-level Kotlin `object` used as a type, as in the receiver of `fun Registry.describe()` or a
     * parameter `registry: Registry`. Scala names that type `Registry.type`, which erases to `Registry$`, while kotlinc
     * compiled the host signature against the object's own class `Registry`. Emitting the reference as the class
     * makes every Scala call ill-typed and crashes some scalac backends, and emitting it as the singleton type needs
     * an argument adapter at each call; the declaration is refused with a located diagnostic instead.
     */
    OBJECT_TYPE_REFERENCE(
        "object used as a type",
        "A Kotlin object named as a parameter, receiver, return or property type erases differently in kotlinc and Scala, so the declaration is skipped.",
    ),

    /**
     * A Kotlin `inner class` sub-case Kettle does not represent. This category is
     * about the OUTER-INSTANCE relationship. The single-level case is supported, including
     * one nested in a generic outer class (the outer's type parameters are promoted onto the inner
     * class). Refused, loudly and with a location rather than as a wrong-arity constructor and a
     * `NoSuchMethodError` at the consumer's runtime: an inner `data class` and an inner class inside a
     * companion or `object`. Multi-level chains are hosted level by level. No committed (c) proof exists for
     * the remaining shapes; they are lift candidates.
     */
    INNER_CLASS(
        "inner class",
        "An inner data class, or an inner class inside an object or companion, is rejected by kotlinc, so this is not applicable to real input; only hand-built input reaches this refusal.",
    ),

    /**
     * A `reified` type parameter on a function that still keeps a marker (`is`, `as`, `::class.java`,
     * `typeOf`) after every rewrite Kettle has. Calling the compiled method, which kotlinc keeps only for
     * Java interop, throws at run time because reification is kotlinc inlining the body at each call site;
     * a Scala caller cannot trigger that inlining. This call-site-inlining limit is measured and fixed,
     * with the caveat that the measurement was taken on a local kotlinc and is not yet confirmed on the CI
     * compiler.
     *
     * Not refused: a reified parameter the body never uses (derived as an ordinary generic function), and a
     * function whose markers a `ClassTag` can answer (derived as a `using ClassTag` variant, including
     * bounded parameters, multi-file facades, `try`/`catch`, anonymous classes, string concatenation and
     * default-valued parameters). Still refused, deferred to a later `KType`-based design and not shown to
     * be impossible: `typeOf`, member functions, `vararg` parameters, superclasses generic in a type
     * variable, suspend lambdas, a nullable is-check and singleton lambdas reached by instantiation.
     */
    REIFIED_TYPE_PARAMETER(
        "reified type parameter",
        "Reification is kotlinc inlining the source at each call site; the compiled method carries no type information and would fail at run time.",
    ),

    /**
     * A `@JvmInline value class` shape that is still refused. A generic value class (other than `kotlin.Result`)
     * derives as a type argument, as a type-alias target and in a direct parameter, return, receiver or read-only
     * property position of a non-suspend, non-abstract function with no defaulted parameter. A nullable `Box<T>?`
     * that stays boxed also derives in a suspend function and in one with defaulted parameters. It is refused as a
     * constructor parameter, in a `var`, abstract or overriding property, in an abstract function (nullable
     * included), when non-null in a suspend function or one with a defaulted parameter, as a context parameter, as
     * a member of a generic value class itself, as a type-parameter bound, and when nullable over a non-null
     * reference underlying type (kotlinc erases that to the underlying type). A non-public primary constructor
     * derives the class but gives it no `apply` (the real `constructor-impl` of a `private` constructor is private,
     * measured as an `IllegalAccessException`; an `internal` one is public on the JVM). A value-class `vararg`, a
     * `@JvmField` or `lateinit` property of a value-class type, and a class extending a value class are rejected
     * by kotlinc, so only non-kotlinc input reaches those guards. Non-generic value classes, including defaulted
     * parameters, a bare type-parameter return and use as a type argument, are supported.
     */
    VALUE_CLASS(
        "@JvmInline value class",
        "A generic value class is refused where no bridge exists (constructor, var, abstract, non-null in suspend or default functions, context); a non-public constructor is deliberate.",
    ),

    /**
     * Raised at two sites. `resolveDefaultOverloadCollisions`: a synthesized non-trailing default-argument
     * overload whose JVM-erased signature collides with an existing overload of the same name is
     * skipped with a located diagnostic (the parameter must then be supplied explicitly; probed: a Scala default getter cannot read earlier parameters or reproduce kotlinc's `name$default`, and
     * `(using DummyImplicit)` leaves the call ambiguous). `diagnoseSecondaryConstructors`: a public
     * secondary constructor with a defaulted parameter that sits in a nested class or takes a
     * value-class or unrepresentable parameter type. Other secondary constructors with defaults derive,
     * as do interface, abstract and top-level extension members.
     */
    DEFAULT_ARGUMENT(
        "default argument",
        "Two overloads with one JVM-erased signature cannot coexist, and secondary constructors with defaults are not modelled; a trailing or non-trailing default elsewhere ships.",
    ),

    /**
     * A sealed hierarchy with a child Kettle cannot emit (for example a `Nothing`-typed or otherwise
     * unemittable subclass). The class itself still ships, as an open type without the sealed
     * `PermittedSubclasses` closure, and the located diagnostic names the child.
     *
     * The `@Metadata` versus `PermittedSubclasses` disagreement is retained as a (c), pinned by
     * `PermittedSubclassesDisagreementTest`. The other triggers (hidden child with an unrepresentable
     * supertype, no committed (c) proof) are lift candidates.
     */
    SEALED_HIERARCHY_NOT_EMITTABLE(
        "sealed hierarchy with an unemittable child",
        "A sealed Scala type whose child was never emitted would claim exhaustiveness and fail at run time, so the hierarchy ships as an open type instead.",
    ),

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
    MEMBER_NAME_COLLISION(
        "member name collision with a synthesized member",
        "One Scala object or package cannot hold two members with the same name or erased signature, so the colliding member is skipped and its neighbors ship.",
    ),

    /**
     * A class-level (or trait/enum-class-level) type parameter with SEVERAL interface-only bounds, one of
     * them applied (`class Ranked<T> where T : Comparable<T>, T : java.io.Serializable`). kotlinc erases
     * it to the first bound while dotc's `erasedGlb` picks an interface by its own order, so the host
     * class lacks the descriptors a Scala caller links against (measured `NoSuchMethodError`). A single bound, a sibling-parameter bound
     * and a class-led multi-bound ship. Not a (c): reconciling it needs overloads on the host class, so
     * it stays open as a (b) lift.
     */
    CLASS_LEVEL_APPLIED_FBOUND(
        "class-level applied type-parameter bound",
        "With several interface bounds kotlinc and Scala erase a type parameter to different bounds, so the host class would lack the expected descriptors; a fix is pending.",
    ),

    /**
     * A CLASS-MEMBER method type parameter with MULTIPLE upper bounds one of which references the
     * parameter itself. A single self-referencing bound ships, and so does the multi-bound form on a
     * top-level or object function (a facade forwarder carries the Scala erasure). A class
     * member has no forwarder to reconcile kotlinc's first-bound erasure with dotc's `erasedGlb`. Distinct from
     * [CLASS_LEVEL_APPLIED_FBOUND], which is the class-level shape.
     */
    FBOUNDED_METHOD_TYPE_PARAMETER(
        "f-bounded method type parameter",
        "A class member with several bounds, one naming itself, erases differently in kotlinc and Scala and has no forwarder to reconcile them; a fix is pending.",
    ),
}

/**
 * One declaration Kettle refused to represent, and why. The whole point is that the gap is DIAGNOSABLE:
 * category + declaration + location + reason, never a bare string.
 */
public class UnsupportedFeature(
    public val construct: UnsupportedConstruct,
    public val declarationKind: NonEmptyString,
    public val declarationName: NonEmptyString,
    public val reason: NonEmptyString,
    public val location: KSourceLocation = KSourceLocation.UNKNOWN,
) {
    /** The human-readable diagnostic line. */
    public fun render(): String = "$declarationKind $declarationName: $reason" +
        (if (location == KSourceLocation.UNKNOWN) "" else " [at $location]") +
        " [${construct.label}]"
}
