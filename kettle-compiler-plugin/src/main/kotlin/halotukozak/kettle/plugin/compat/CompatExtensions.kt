package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.compat.KettleCompats
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration

// The plugin's code calls the compiler's version-dependent API through these names; each forwards to the
// KettleCompat implementation for the running compiler.

internal var CompilerConfiguration.kettleMessageCollector: MessageCollector
    get() = KettleCompats.current.messageCollector(this)
    set(value) = KettleCompats.current.setMessageCollector(this, value)

internal fun CompilerPluginRegistrar.ExtensionStorage.registerKettleIr(extension: IrGenerationExtension) {
    KettleCompats.current.registerIrExtension(this, extension)
}
