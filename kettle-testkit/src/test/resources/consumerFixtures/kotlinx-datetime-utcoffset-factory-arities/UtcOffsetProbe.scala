package kettle.consumer.datetime

object UtcOffsetProbe {
  def run(): String = {
    val zero = kotlinx.datetime.UtcOffset().toString
    val hours = kotlinx.datetime.UtcOffset(1).toString
    val hoursMinutes = kotlinx.datetime.UtcOffset(1, 30).toString
    val hoursMinutesSeconds = kotlinx.datetime.UtcOffset(1, 30, 0).toString
    zero + "|" + hours + "|" + hoursMinutes + "|" + hoursMinutesSeconds
  }
}
