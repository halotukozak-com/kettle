package halotukozak.kettle.plugin

import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.model.KettlePluginCoordinates
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOption
import org.jetbrains.kotlin.compiler.plugin.CliOptionProcessingException
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.config.CompilerConfiguration

/**
 * Kettle's compiler-plugin options: where to write `.tasty` output, and which optional features are on.
 *
 * [OUTPUT_DIR_OPTION] is a public constant because the Gradle plugin passes the exact same string in a
 * `SubpluginOption`; a mismatch would make kotlinc reject the build with an opaque message.
 */
internal class KettleCommandLineProcessor : CommandLineProcessor {
    override val pluginId: String = KettlePluginCoordinates.PLUGIN_ID

    override val pluginOptions: Collection<AbstractCliOption> = [
        CliOption(
            optionName = OUTPUT_DIR_OPTION,
            valueDescription = "<path>",
            description = "Directory to write .tasty output into, normally the Kotlin classes output directory",
            required = false,
        ),
        CliOption(
            optionName = FEATURES_OPTION,
            valueDescription = "<name=value,...>",
            description = "Optional features to switch, for example curriedInline=false; all are on by default",
            required = false,
        ),
    ]

    override fun processOption(
        option: AbstractCliOption,
        value: String,
        configuration: CompilerConfiguration,
    ) = when (option.optionName) {
        OUTPUT_DIR_OPTION -> configuration.put(KettleConfigurationKeys.OUTPUT_DIR, value)

        FEATURES_OPTION -> configuration.put(KettleConfigurationKeys.FEATURES, KettleFeatures.parse(value).render())

        else -> throw CliOptionProcessingException(
            "Unknown option for ${KettlePluginCoordinates.PLUGIN_ID}: ${option.optionName}",
        )
    }

    companion {
        /** Single source of truth lives in kettle-model so kettle-gradle-plugin can use it too. */
        internal const val OUTPUT_DIR_OPTION: String = KettlePluginCoordinates.OUTPUT_DIR_OPTION
        internal const val FEATURES_OPTION: String = KettlePluginCoordinates.FEATURES_OPTION
    }
}
