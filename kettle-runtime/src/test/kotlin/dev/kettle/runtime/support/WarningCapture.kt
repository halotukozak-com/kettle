package dev.kettle.runtime.support

import dev.kettle.runtime.FutureContinuation
import java.util.Collections
import java.util.logging.Handler
import java.util.logging.LogRecord
import java.util.logging.Logger

// Holds a strong reference to the logger: java.util.logging keeps loggers only weakly.
class WarningCapture : AutoCloseable {
    private val logger = Logger.getLogger(classOf<FutureContinuation<*>>().name)
    val records: MutableList<LogRecord> = Collections.synchronizedList(mutableListOf())
    private val handler =
        object : Handler() {
            override fun publish(record: LogRecord) {
                records += record
            }

            override fun flush() = Unit

            override fun close() = Unit
        }

    init {
        logger.addHandler(handler)
    }

    override fun close() = logger.removeHandler(handler)
}
