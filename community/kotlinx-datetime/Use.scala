// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library.
import kotlinx.datetime.*

@main def use(): Unit =
  val date = new LocalDate(2024, 2, 29)
  assert(date.year == 2024)
  assert(date.dayOfMonth == 29)
  assert(date.dayOfWeek.toString == "THURSDAY")
  assert(date.compareTo(new LocalDate(2024, 3, 1)) < 0)

  val time = new LocalTime(13, 45, 30)
  assert(time.hour == 13)
  assert(time.minute == 45)

  val dateTime = new LocalDateTime(date, time)
  assert(dateTime.date == date)
  assert(dateTime.time == time)

  assert(UtcOffset.ZERO.totalSeconds == 0)
  println("kotlinx-datetime: ok")
