package dev.kettle.plugin

import dev.kettle.model.KettlePluginCoordinates
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOptionProcessingException
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.config.CompilerConfiguration

/** Kettle takes no compiler-plugin options in Phase 3; this exists so kotlinc accepts the plugin id. */
class KettleCommandLineProcessor : CommandLineProcessor {
    override val pluginId: String = KettlePluginCoordinates.PLUGIN_ID
    override val pluginOptions: Collection<AbstractCliOption> = emptyList()

    override fun processOption(option: AbstractCliOption, value: String, configuration: CompilerConfiguration) {
        throw CliOptionProcessingException("Unknown option for ${KettlePluginCoordinates.PLUGIN_ID}: ${option.optionName}")
    }
}
