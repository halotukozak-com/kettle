package kettle.consumer.datetime

import kotlinx.datetime.toLocalTime
import kotlinx.datetime.atDate

object BroaderSurfaceConsumer {
  def run(): String = {
    val month = kotlinx.datetime.Month(1).toString
    val time = "10:15:30".toLocalTime()
    val date = kotlinx.datetime.LocalDate(2024, 1, 1)
    val dt = time.atDate(date)
    month + "|" + dt.toString
  }
}
