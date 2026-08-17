package dev.kettle.emitter.stdlib

/**
 * A stdlib reference whose shape was confirmed by looking the symbol up in a real scala3-library,
 * rather than by typing a dotted name into the pickler (EMIT-02, ARCHITECTURE.md Pattern 3).
 *
 * [packageName] and [simpleName] are the two halves TASTY needs separately: a package-owned type is
 * pickled as `TYPEREF(simpleName)` whose prefix is `TERMREFpkg(packageName)`.
 */
data class ResolvedStdlibRef(
    /** The dotted name as the emitter must write it, e.g. `java.lang.Object`. */
    val dottedName: String,
    /** Package part, e.g. `java.lang`. */
    val packageName: String,
    /** Simple type name, e.g. `Object`. */
    val simpleName: String,
    /** Declared type-parameter count. Non-zero means the reference cannot be written unapplied. */
    val typeParamCount: Int,
    /** True for traits — relevant because a class's first parent must be a class, not a trait. */
    val isTrait: Boolean,
    /** The name the caller asked for. Differs from [dottedName] for aliases such as `scala.AnyRef`. */
    val requestedName: String,
) {
    /** True when the reference resolved to a different symbol than requested (e.g. AnyRef -> Object). */
    val isAlias: Boolean get() = requestedName != dottedName
}

/** Raised when a [dev.kettle.emitter.model.QualifiedRef] cannot be resolved against the given classpath. */
class StdlibResolutionException(
    dottedName: String,
    classpathSize: Int,
    cause: Throwable? = null,
) : RuntimeException(
        "cannot resolve stdlib reference '$dottedName' against $classpathSize classpath entries; " +
            "the emitter refuses to hand-encode an unverified reference",
        cause,
    )
