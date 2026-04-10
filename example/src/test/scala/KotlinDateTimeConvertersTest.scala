import kotlinx.datetime._ktInterop.*
import kotlin.interop.datetimeConversions.{given, *}
import scala.language.implicitConversions

class KotlinDateTimeConvertersTest extends munit.FunSuite:

  // ── Auto-generated converter methods (from ConvertersKt) ──

  test("Instant.toJavaInstant converts correctly") {
    val ki = kotlinx.datetime.Instant.Companion.fromEpochSeconds(1000L, 500)
    val ji = ki.toJavaInstant()
    assertEquals(ji.getEpochSecond, 1000L)
    assertEquals(ji.getNano, 500)
  }

  test("java.time.Instant.toKotlinInstant converts correctly") {
    val ji = java.time.Instant.ofEpochSecond(2000L, 999)
    val ki = ji.toKotlinInstant()
    assertEquals(ki.getEpochSeconds, 2000L)
    assertEquals(ki.getNanosecondsOfSecond, 999)
  }

  test("Instant roundtrip java → kotlin → java") {
    val original = java.time.Instant.parse("2026-01-15T10:30:00Z")
    val roundtripped = original.toKotlinInstant().toJavaInstant()
    assertEquals(roundtripped, original)
  }

  test("LocalDate.toJavaLocalDate converts correctly") {
    val kd = new kotlinx.datetime.LocalDate(2026, 4, 8)
    val jd = kd.toJavaLocalDate()
    assertEquals(jd.getYear, 2026)
    assertEquals(jd.getMonthValue, 4)
    assertEquals(jd.getDayOfMonth, 8)
  }

  test("java.time.LocalDate.toKotlinLocalDate converts correctly") {
    val jd = java.time.LocalDate.of(2025, 12, 25)
    val kd = jd.toKotlinLocalDate()
    assertEquals(kd.getYear, 2025)
    assertEquals(kd.getMonthNumber, 12)
    assertEquals(kd.getDayOfMonth, 25)
  }

  test("LocalDateTime roundtrip") {
    val jdt = java.time.LocalDateTime.of(2026, 4, 8, 14, 30, 45, 123456789)
    val kdt = jdt.toKotlinLocalDateTime()
    val back = kdt.toJavaLocalDateTime()
    assertEquals(back, jdt)
  }

  test("LocalTime roundtrip") {
    val jt = java.time.LocalTime.of(10, 30, 45, 999)
    val kt = jt.toKotlinLocalTime()
    val back = kt.toJavaLocalTime()
    assertEquals(back, jt)
  }

  test("TimeZone.toJavaZoneId converts correctly") {
    val ktz = kotlinx.datetime.TimeZone.Companion.of("Europe/Warsaw")
    val jz = ktz.toJavaZoneId()
    assertEquals(jz.getId, "Europe/Warsaw")
  }

  test("java.time.ZoneId.toKotlinTimeZone converts correctly") {
    val jz = java.time.ZoneId.of("America/New_York")
    val ktz = jz.toKotlinTimeZone()
    assertEquals(ktz.getId, "America/New_York")
  }

  test("DatePeriod.toJavaPeriod converts correctly") {
    val kdp = "P1Y2M3D".toDatePeriod()
    val jp = kdp.toJavaPeriod()
    assertEquals(jp.getYears, 1)
    assertEquals(jp.getMonths, 2)
    assertEquals(jp.getDays, 3)
  }

  // ── Implicit conversions (given Conversion from datetime module) ──

  test("implicit Instant kotlin → java") {
    val ki = kotlinx.datetime.Instant.Companion.fromEpochSeconds(5000L, 0)
    val ji: java.time.Instant = ki
    assertEquals(ji.getEpochSecond, 5000L)
  }

  test("implicit Instant java → kotlin") {
    val ji = java.time.Instant.ofEpochSecond(6000L, 0)
    val ki: kotlinx.datetime.Instant = ji
    assertEquals(ki.getEpochSeconds, 6000L)
  }

  test("implicit LocalDate kotlin → java") {
    val kd = new kotlinx.datetime.LocalDate(2026, 1, 1)
    val jd: java.time.LocalDate = kd
    assertEquals(jd.getYear, 2026)
  }

  test("implicit LocalDate java → kotlin") {
    val jd = java.time.LocalDate.of(2025, 6, 15)
    val kd: kotlinx.datetime.LocalDate = jd
    assertEquals(kd.getYear, 2025)
    assertEquals(kd.getMonthNumber, 6)
  }

  test("implicit TimeZone kotlin → java ZoneId") {
    val ktz = kotlinx.datetime.TimeZone.Companion.of("UTC")
    val jz: java.time.ZoneId = ktz
    assertEquals(jz.getId, "UTC")
  }

  // ── Arithmetic methods on Instant/LocalDate ──

  test("Instant.daysUntil computes days between instants") {
    val utc = kotlinx.datetime.TimeZone.Companion.of("UTC")
    val a = "2026-01-01T00:00:00Z".toInstant()
    val b = "2026-01-10T00:00:00Z".toInstant()
    assertEquals(a.daysUntil(b, utc), 9)
  }

  test("LocalDate.daysUntil computes days between dates") {
    val a = "2026-04-01".toLocalDate()
    val b = "2026-04-08".toLocalDate()
    assertEquals(a.daysUntil(b), 7)
  }

  test("LocalDate.atTime creates LocalDateTime") {
    val d = "2026-04-08".toLocalDate()
    val t = new kotlinx.datetime.LocalTime(14, 30, 0, 0)
    val dt = d.atTime(t)
    assertEquals(dt.getHour, 14)
    assertEquals(dt.getMinute, 30)
  }
