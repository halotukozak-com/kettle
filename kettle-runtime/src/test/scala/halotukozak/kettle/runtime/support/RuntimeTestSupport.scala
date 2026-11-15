package halotukozak.kettle.runtime.support

import kotlin.coroutines.{Continuation, CoroutineContext, EmptyCoroutineContext}

import java.util.concurrent.CopyOnWriteArrayList
import java.util.logging.{Handler, LogRecord, Logger}
import scala.annotation.targetName
import scala.jdk.CollectionConverters.*

object DiscardingContinuation extends Continuation[Any]:
  @targetName("getContext")
  override val context: CoroutineContext = EmptyCoroutineContext

  // Real JVM param is raw Object, like FutureContinuation's own resumeWith -- Result<T> never actually
  // boxes as a Result instance at this boundary.
  override def resumeWith(result: Object): Unit = ()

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
