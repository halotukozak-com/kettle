package halotukozak.kettle.emitter.stdlib

import halotukozak.kettle.util.NonEmptyString

/**
 * A stdlib reference whose shape was confirmed by looking the symbol up in a real scala3-library,
 * rather than by typing a dotted name into the pickler.
 *
 * [packageName] and [simpleName] are the two halves TASTY needs separately: a package-owned type is
 * pickled as `TYPEREF(simpleName)` whose prefix is `TERMREFpkg(packageName)`.
 */
internal class ResolvedStdlibRef(
    /** The dotted name as the emitter must write it, e.g. `java.lang.Object`. */
    internal val dottedName: NonEmptyString,
    /** Package part, e.g. `java.lang`. */
    internal val packageName: NonEmptyString,
    /** Simple type name, e.g. `Object`. */
    internal val simpleName: NonEmptyString,
    /** Declared type-parameter count. Non-zero means the reference cannot be written unapplied. */
    internal val typeParamCount: Int,
    /** True for traits — relevant because a class's first parent must be a class, not a trait. */
    internal val isTrait: Boolean,
    /** The name the caller asked for. Differs from [dottedName] for aliases such as `scala.AnyRef`. */
    internal val requestedName: NonEmptyString,
)

/** Raised when a [halotukozak.kettle.emitter.model.QualifiedRef] cannot be resolved against the given classpath. */
internal class StdlibResolutionException(
    dottedName: NonEmptyString,
    classpathSize: Int,
    cause: Throwable? = null,
) : RuntimeException(
        "cannot resolve stdlib reference '$dottedName' against $classpathSize classpath entries; " +
            "the emitter refuses to hand-encode an unverified reference",
        cause,
    )
