package dev.kettle.plugin

import dev.kettle.model.KettlePluginCoordinates
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOption
import org.jetbrains.kotlin.compiler.plugin.CliOptionProcessingException
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.config.CompilerConfiguration

/**
 * Kettle's one compiler-plugin option: where to write `.tasty` output.
 *
 * [OUTPUT_DIR_OPTION] is a public constant because 03-09's Gradle plugin passes the exact same string in a
 * `SubpluginOption`; a mismatch would make kotlinc reject the build with an opaque message, the same drift
 * hazard `KettlePluginCoordinates.PLUGIN_ID` exists to prevent.
 */
class KettleCommandLineProcessor : CommandLineProcessor {
    override val pluginId: String = KettlePluginCoordinates.PLUGIN_ID

    override val pluginOptions: Collection<AbstractCliOption> =
        listOf(
            CliOption(
                optionName = OUTPUT_DIR_OPTION,
                valueDescription = "<path>",
                description = "Directory to write .tasty output into, normally the Kotlin classes output directory",
                required = false,
            ),
        )

    override fun processOption(
        option: AbstractCliOption,
        value: String,
        configuration: CompilerConfiguration,
    ) {
        when (option.optionName) {
            OUTPUT_DIR_OPTION -> configuration.put(KettleConfigurationKeys.OUTPUT_DIR, value)

            else -> throw CliOptionProcessingException(
                "Unknown option for ${KettlePluginCoordinates.PLUGIN_ID}: ${option.optionName}",
            )
        }
    }

    companion object {
        /** Single source of truth lives in kettle-model so kettle-gradle-plugin can use it too. */
        const val OUTPUT_DIR_OPTION: String = KettlePluginCoordinates.OUTPUT_DIR_OPTION
    }
}
