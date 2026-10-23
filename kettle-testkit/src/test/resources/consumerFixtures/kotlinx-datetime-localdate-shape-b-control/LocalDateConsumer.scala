package kettle.consumer.datetime

object LocalDateConsumer {
  def run(): String = {
    val common = kotlinx.datetime.LocalDate(2024, 1, 1)
    val jvm = kotlinx.datetime.LocalDate(2024, java.time.Month.JANUARY, 1)
    common.toString + "|" + jvm.toString
  }
}
