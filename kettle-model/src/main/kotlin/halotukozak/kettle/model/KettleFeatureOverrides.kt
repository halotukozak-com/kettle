package halotukozak.kettle.model

/**
 * The features a `kettle { }` block set explicitly; a field left `null` was not mentioned and keeps whatever the
 * level below it says. [KettleFeatures] is the resolved result every deriving path finally works with.
 */
public data class KettleFeatureOverrides(
    val curriedInline: Boolean? = null,
    val suspendLambdaOverloads: Boolean? = null,
    val valueClassAnyVal: Boolean? = null,
) {
    /** Every explicit entry as `name=value`, joined by commas, so an explicit `true` survives the round trip. */
    public fun render(): String = listOfNotNull(
        curriedInline?.let { "${KettleFeatures.CURRIED_INLINE}=$it" },
        suspendLambdaOverloads?.let { "${KettleFeatures.SUSPEND_LAMBDA_OVERLOADS}=$it" },
        valueClassAnyVal?.let { "${KettleFeatures.VALUE_CLASS_ANY_VAL}=$it" },
    ).joinToString(",")

    public fun applyTo(base: KettleFeatures): KettleFeatures = base.copy(
        curriedInline = curriedInline ?: base.curriedInline,
        suspendLambdaOverloads = suspendLambdaOverloads ?: base.suspendLambdaOverloads,
        valueClassAnyVal = valueClassAnyVal ?: base.valueClassAnyVal,
    )

    companion {
        /** The inverse of [render] and of [KettleFeatures.render]. Unknown names and non-boolean values fail loudly. */
        public fun parse(rendered: String): KettleFeatureOverrides = rendered
            .split(',')
            .map(String::trim)
            .filter(String::isNotEmpty)
            .fold(KettleFeatureOverrides()) { overrides, entry ->
                require('=' in entry) { "kettle: feature entry '$entry' must look like name=value" }
                val name = entry.substringBefore('=')
                val value = entry.substringAfter('=')
                when (name) {
                    KettleFeatures.CURRIED_INLINE -> overrides.copy(curriedInline = parseBoolean(name, value))

                    KettleFeatures.SUSPEND_LAMBDA_OVERLOADS ->
                        overrides.copy(suspendLambdaOverloads = parseBoolean(name, value))

                    KettleFeatures.VALUE_CLASS_ANY_VAL -> overrides.copy(valueClassAnyVal = parseBoolean(name, value))

                    else -> throw IllegalArgumentException(
                        "kettle: unknown feature '$name'; known features: ${KettleFeatures.CURRIED_INLINE}, " +
                            "${KettleFeatures.SUSPEND_LAMBDA_OVERLOADS}, ${KettleFeatures.VALUE_CLASS_ANY_VAL}",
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

/**
 * The whole `kettle { }` configuration: a [global] setting and per-library settings keyed by `group:artifact`.
 * This is the one place that decides precedence: a library's own entry beats the global one, which beats the default.
 */
public data class KettleFeatureSettings(
    val global: KettleFeatureOverrides = KettleFeatureOverrides(),
    val libraries: Map<String, KettleFeatureOverrides> = emptyMap(),
) {
    /** The features for the dependency with [coordinates] (`group:artifact`), or the global ones when it is unknown or null. */
    public fun resolve(coordinates: String? = null): KettleFeatures {
        val globalFeatures = global.applyTo(KettleFeatures.DEFAULT)
        return libraries[coordinates]?.applyTo(globalFeatures) ?: globalFeatures
    }

    companion {
        /** Rebuilds the settings from the rendered global entries and the rendered entries of each library. */
        public fun parse(global: String, libraries: Map<String, String>): KettleFeatureSettings = KettleFeatureSettings(
            KettleFeatureOverrides.parse(global),
            libraries.mapValues { (_, rendered) -> KettleFeatureOverrides.parse(rendered) },
        )
    }
}
