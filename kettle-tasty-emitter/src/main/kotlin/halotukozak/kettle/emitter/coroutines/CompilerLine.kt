package halotukozak.kettle.emitter.coroutines

/**
 * A group of Kotlin compiler versions whose coroutine transformer is built by the same adapter. [adapterVariant] names
 * the adapter that ships beside the bridge when it is not the one the bridge itself carries, and [needsTrove] says that
 * the compiler of the group needs trove4j on the class path beside it.
 */
internal enum class CompilerLine(
    val label: String,
    val adapterVariant: String?,
    val needsTrove: Boolean,
) {
    KOTLIN_1_9_TO_2_0("1.9 to 2.0", "20", true),
    KOTLIN_2_1_TO_2_3("2.1 to 2.3", null, false),
    KOTLIN_2_4_TO_2_5("2.4 to 2.5", "24", false),
    ;

    companion {
        /** The line a compiler of [major].[minor] belongs to, or null when no adapter covers it. */
        fun of(major: Int, minor: Int): CompilerLine? = when {
            (major == 1 && minor == 9) || (major == 2 && minor == 0) -> KOTLIN_1_9_TO_2_0
            major == 2 && minor in 1..3 -> KOTLIN_2_1_TO_2_3
            major == 2 && minor in 4..5 -> KOTLIN_2_4_TO_2_5
            else -> null
        }

        /** The lines that have an adapter, as a sentence part. */
        val COVERED: String = entries.joinToString(", ") { it.label }
    }
}
