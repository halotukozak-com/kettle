package halotukozak.kettle.emitter.pickle

/**
 * The TASTy format version Kettle emits: 28.3-0, the format of the Scala 3.3 line, so every scalac from 3.3
 * upward reads Kettle output.
 *
 * Do not replace these with `TastyFormat.MajorVersion()` / `MinorVersion()`: those describe the pinned
 * `tasty-core_3` artifact (28.8-0 for 3.8.4), and using them would silently raise the floor above Scala 3.3.
 */
internal object TastyVersionTarget {
    internal const val MAJOR: Int = 28
    internal const val MINOR: Int = 3
    internal const val EXPERIMENTAL: Int = 0

    /** Written into the header's tooling-version string; free-form, read back by TastyDump. */
    internal const val TOOLING: String = "Kettle 0.1.0 (TASTY 28.3-0)"
}
