package kettle.consumer.datetimeka

object DatetimeExpectActualProbe {
  def run(): String = {
    val utc: kotlinx.datetime.FixedOffsetTimeZone = kotlinx.datetime.TimeZone.UTC
    val waw = kotlinx.datetime.TimeZone.of("Europe/Warsaw")
    val sys = kotlinx.datetime.TimeZone.currentSystemDefault()
    utc.totalSeconds.toString + "|" + waw.id + "|" + (utc == kotlinx.datetime.TimeZone.UTC) + "|" + (utc == waw) + "|" +
      sys.id.nonEmpty
  }
}
