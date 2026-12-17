package kettle.consumer

import kettle.extctx.{describeValue, Logger}

object CapturedUsingConsumer {
  val logger: Logger = new Logger {
    def tag(): Int = 7
  }

  def run(): String = describeValue[Map[String, Int]](using logger)(Map("a" -> 1))
}
