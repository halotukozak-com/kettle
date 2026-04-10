import kotlinx.datetime._ktInterop.*

class KotlinxDateTimeExtendedTest extends munit.FunSuite:

  test("String.toInstant parses ISO instant") {
    val instant = "2024-01-15T10:30:00Z".toInstant()
    assert(instant != null)
    assertEquals(instant.getEpochSeconds, 1705314600L)
  }

  test("String.toLocalDate parses date") {
    val date = "2024-03-15".toLocalDate()
    assertEquals(date.getYear, 2024)
    assertEquals(date.getMonthNumber, 3)
    assertEquals(date.getDayOfMonth, 15)
  }

  test("String.toLocalDateTime parses datetime") {
    val dt = "2024-06-15T14:30:00".toLocalDateTime()
    assertEquals(dt.getYear, 2024)
    assertEquals(dt.getMonthNumber, 6)
    assertEquals(dt.getHour, 14)
    assertEquals(dt.getMinute, 30)
  }

  test("String.toLocalTime parses time") {
    val time = "14:30:45".toLocalTime()
    assertEquals(time.getHour, 14)
    assertEquals(time.getMinute, 30)
    assertEquals(time.getSecond, 45)
  }

  test("String.toDatePeriod parses period") {
    val period = "P1Y2M3D".toDatePeriod()
    assertEquals(period.getYears, 1)
    assertEquals(period.getMonths, 2)
    assertEquals(period.getDays, 3)
  }

  test("String.toDateTimePeriod parses full period") {
    val period = "P1Y2M3DT4H5M6S".toDateTimePeriod()
    assertEquals(period.getYears, 1)
    assertEquals(period.getMonths, 2)
    assertEquals(period.getDays, 3)
    assertEquals(period.getHours, 4)
    assertEquals(period.getMinutes, 5)
    assertEquals(period.getSeconds, 6)
  }
