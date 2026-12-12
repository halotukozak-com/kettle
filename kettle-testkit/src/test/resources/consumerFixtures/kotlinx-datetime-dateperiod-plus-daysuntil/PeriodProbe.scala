package kettle.consumer.datetime

import kotlinx.datetime.*

object PeriodProbe:
  def run: String =
    val start = LocalDate(2024, 1, 31)
    val shifted = start.plus(DatePeriod(0, 1, 0))
    s"$shifted days=${start.daysUntil(shifted)}"
