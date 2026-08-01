package dev.kettle.emitter.pickle

/**
 * EMIT-03: the single documented TASTY format version Kettle emits.
 *
 * 28.3-0 is the version stamped by Scala 3.3.8, the LTS floor already in Phase 1's CI matrix.
 * Emitting the floor means every scalac from 3.3.8 upward can read Kettle output (verified during
 * planning: a hand-built 28.3-0 file is accepted by both scalac 3.3.8 and scalac 3.8.4).
 *
 * These MUST NOT be replaced by `TastyFormat.MajorVersion()` / `MinorVersion()`. Those constants
 * describe the version of the `tasty-core_3:3.8.4` artifact itself (28.8-0), not Kettle's target.
 * Using them would silently raise the floor and break the 3.3.8 leg. See 02-RESEARCH.md Pitfall 1.
 */
object TastyVersionTarget {
    const val MAJOR: Int = 28
    const val MINOR: Int = 3
    const val EXPERIMENTAL: Int = 0

    /** Written into the header's tooling-version string; free-form, read back by TastyDump. */
    const val TOOLING: String = "Kettle 0.1.0 (TASTY 28.3-0)"
}
