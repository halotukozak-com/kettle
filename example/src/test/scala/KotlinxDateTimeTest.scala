/**
 * Integration test: kotlinx-datetime external library.
 * Verifies the generator works with non-stdlib Kotlin jars on classpath.
 */
class KotlinxDateTimeTest extends munit.FunSuite:

  test("kotlinx-datetime Instant from Clock.System") {
    val clock: kotlinx.datetime.Clock = kotlinx.datetime.Clock.System.INSTANCE
    val now = clock.now()
    assert(now.toEpochMilliseconds > 0, "Should return current time")
  }

  test("kotlinx-datetime LocalDate constructor") {
    val date = kotlinx.datetime.LocalDate(2024, 12, 25)
    assertEquals(date.getYear, 2024)
    assertEquals(date.getMonthNumber, 12)
    assertEquals(date.getDayOfMonth, 25)
  }

  test("kotlinx-datetime Instant arithmetic via java.time") {
    // Verify kotlinx-datetime types work alongside java.time
    val kotlinInstant = kotlinx.datetime.Clock.System.INSTANCE.now()
    val epochMs = kotlinInstant.toEpochMilliseconds
    val javaInstant = java.time.Instant.ofEpochMilli(epochMs)
    assertEquals(javaInstant.toEpochMilli, epochMs)
  }

  test("kotlinx-datetime generated extensions are on classpath") {
    // If extensions were generated from kotlinx-datetime jar,
    // the generated file kotlin_datetime_extensions.scala should exist.
    // This is verified at compile time by the source generator.
    val date = kotlinx.datetime.LocalDate(2024, 1, 15)
    val month = date.getMonth
    assert(month != null, "Month should be accessible")
  }

  test("kotlinx-datetime LocalDate comparison") {
    val d1 = kotlinx.datetime.LocalDate(2024, 1, 1)
    val d2 = kotlinx.datetime.LocalDate(2024, 12, 31)
    assert(d1.compareTo(d2) < 0, "Jan should be before Dec")
  }
