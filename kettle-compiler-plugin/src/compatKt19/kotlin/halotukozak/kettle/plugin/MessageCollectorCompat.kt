package halotukozak.kettle.plugin

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.cli.common.CLIConfigurationKeys
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar.ExtensionStorage
import org.jetbrains.kotlin.config.CompilerConfiguration

// 1.9.x: the message collector lives under CLIConfigurationKeys, not CommonConfigurationKeys.
internal var CompilerConfiguration.kettleMessageCollector: MessageCollector
    get() = this[CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY] ?: MessageCollector.NONE
    set(value) {
        put(CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY, value)
    }

// The shared code registers its IR extension through this name; on 1.9 the plugin is not served by the compat bands.
internal fun ExtensionStorage.registerKettleIr(extension: IrGenerationExtension) {
    with(this) {
        IrGenerationExtension
            .registerExtension(extension)
    }
}
