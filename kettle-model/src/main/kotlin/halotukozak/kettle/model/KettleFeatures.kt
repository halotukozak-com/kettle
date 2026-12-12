package halotukozak.kettle.model

/**
 * The optional parts of a derived Scala surface, switched per build.
 *
 * One instance travels the same way on every path that derives a surface: the Gradle `kettle { features { } }`
 * block renders it with [render], the compiler plugin and the consumer entry point read it back with [parse], and
 * the mapper receives the result. A new feature is a new field here and nothing else changes in the transport.
 *
 * @property curriedInline whether a Kotlin trailing-lambda function also gets the `inline` second-clause twin
 * (`body("c") { b => ... }`). The twin leaves no JVM method but adds one declaration per qualifying overload, which
 * is about 600 for kotlinx-html: roughly 30% more TASTy and 3% more consumer compile time.
 */
public data class KettleFeatures(val curriedInline: Boolean = true) {
    /** `name=value` entries joined by commas, or an empty string when nothing differs from the defaults. */
    public fun render(): String = listOfNotNull(
        CURRIED_INLINE.takeIf { curriedInline != DEFAULT.curriedInline }?.let { "$it=$curriedInline" },
    ).joinToString(",")

    companion {
        public const val CURRIED_INLINE: String = "curriedInline"

        public val DEFAULT: KettleFeatures = KettleFeatures()

        /** The inverse of [render]. Unknown names and non-boolean values fail loudly: a typo must not silently keep a default. */
        public fun parse(rendered: String): KettleFeatures = rendered
            .split(',')
            .map(String::trim)
            .filter(String::isNotEmpty)
            .fold(DEFAULT) { features, entry ->
                require('=' in entry) { "kettle: feature entry '$entry' must look like name=value" }
                val name = entry.substringBefore('=')
                val value = entry.substringAfter('=')
                when (name) {
                    CURRIED_INLINE -> features.copy(curriedInline = parseBoolean(name, value))

                    else -> throw IllegalArgumentException(
                        "kettle: unknown feature '$name'; known features: $CURRIED_INLINE",
                    )
                }
            }

        private fun parseBoolean(name: String, value: String): Boolean = when (value) {
            "true" -> true
            "false" -> false
            else -> throw IllegalArgumentException("kettle: feature '$name' must be true or false, not '$value'")
        }
    }
}
