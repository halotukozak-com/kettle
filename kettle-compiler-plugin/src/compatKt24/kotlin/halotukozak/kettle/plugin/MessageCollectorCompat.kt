package halotukozak.kettle.plugin

import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.MessageCollectorAccess
import org.jetbrains.kotlin.config.messageCollector

// 2.4.20+: CompilerConfiguration.messageCollector, gated by @MessageCollectorAccess.
internal var CompilerConfiguration.kettleMessageCollector: MessageCollector
    @OptIn(MessageCollectorAccess::class)
    get() = messageCollector

    @OptIn(MessageCollectorAccess::class)
    set(value) {
        messageCollector = value
    }
