package kettle.consumer.kermit

import co.touchlab.kermit.{LogWriter, Logger, Severity, StaticConfig}

object KermitProbe:
  def run: String =
    val seen = scala.collection.mutable.ListBuffer[String]()
    val writer = new LogWriter:
      override def log(severity: Severity, message: String, tag: String, throwable: Throwable): Unit =
        seen += s"$severity:$tag:$message"
    val logger = Logger(StaticConfig(Severity.Debug, java.util.List.of(writer)), "tea")
    logger.i(() => "lazy")
    logger.w("plain")
    seen.mkString(",")
