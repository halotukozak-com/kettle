package halotukozak.kettle.plugin

import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration

// 2.0.x-2.3.x: the message collector lives under CommonConfigurationKeys, ungated.
internal var CompilerConfiguration.kettleMessageCollector: MessageCollector
    get() = this[CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY] ?: MessageCollector.NONE
    set(value) {
        put(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY, value)
    }
