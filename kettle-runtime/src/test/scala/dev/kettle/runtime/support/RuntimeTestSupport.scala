package dev.kettle.runtime.support

import kotlin.Result
import kotlin.coroutines.{Continuation, CoroutineContext, EmptyCoroutineContext}

import java.util.concurrent.CopyOnWriteArrayList
import java.util.logging.{Handler, Logger, LogRecord}
import scala.jdk.CollectionConverters.*

object DiscardingContinuation extends Continuation[Any]:
  override val context: CoroutineContext = EmptyCoroutineContext

  override def resumeWith(result: Result[Any]): Unit = ()

// Holds a strong reference to the logger: java.util.logging keeps loggers only weakly.
final class WarningCapture(loggerName: String) extends AutoCloseable:
  private val logger = Logger.getLogger(loggerName)
  private val underlying = new CopyOnWriteArrayList[LogRecord]()
  private val handler = new Handler:
    override def publish(record: LogRecord): Unit = underlying.add(record)
    override def flush(): Unit = ()
    override def close(): Unit = ()

  logger.addHandler(handler)

  def records: Seq[LogRecord] = underlying.asScala.toSeq

  override def close(): Unit = logger.removeHandler(handler)
