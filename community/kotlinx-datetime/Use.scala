// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library.
import kotlinx.datetime.*

@main def use(): Unit =
  val date = new LocalDate(2024, 2, 29)
  assert(date.getYear() == 2024)
  assert(date.getDayOfMonth() == 29)
  assert(date.getDayOfWeek() == DayOfWeek.THURSDAY)
  assert(date.compareTo(new LocalDate(2024, 3, 1)) < 0)

  val time = new LocalTime(13, 45, 30)
  assert(time.getHour() == 13)
  assert(time.getMinute() == 45)

  val dateTime = new LocalDateTime(date, time)
  assert(dateTime.getDate() == date)
  assert(dateTime.getTime() == time)

  assert(UtcOffset.getZERO().getTotalSeconds() == 0)
  println("kotlinx-datetime: ok")
