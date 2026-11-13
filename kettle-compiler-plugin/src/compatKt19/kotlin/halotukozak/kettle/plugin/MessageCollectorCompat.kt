package halotukozak.kettle.plugin

import org.jetbrains.kotlin.cli.common.CLIConfigurationKeys
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.config.CompilerConfiguration

// 1.9.x: the message collector lives under CLIConfigurationKeys, not CommonConfigurationKeys.
internal var CompilerConfiguration.kettleMessageCollector: MessageCollector
    get() = this[CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY] ?: MessageCollector.NONE
    set(value) {
        put(CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY, value)
    }
