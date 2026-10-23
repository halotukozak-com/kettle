package kettle.consumer.datetime

object LocalDateTimeConsumer {
  def run(): String = {
    val common = kotlinx.datetime.LocalDateTime(2024, 1, 1, 0, 0, 0, 0)
    val jvm = kotlinx.datetime.LocalDateTime(2024, java.time.Month.JANUARY, 1, 0, 0, 0, 0)
    common.toString + "|" + jvm.toString
  }
}
