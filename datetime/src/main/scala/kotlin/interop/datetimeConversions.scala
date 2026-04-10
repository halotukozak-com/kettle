package kotlin.interop

import scala.annotation.targetName
import scala.language.implicitConversions

/**
 * Implicit conversions between kotlinx.datetime and java.time types.
 *
 * Explicit conversions (.toJavaInstant, .toKotlinInstant etc.) are
 * auto-generated from Kotlin's own ConvertersKt extension functions.
 * This module adds Scala 3 `given Conversion` instances for seamless interop.
 */
object datetimeConversions:

  // ── Instant ↔ java.time.Instant ────────────────────────

  @targetName("kotlinInstantToJava")
  given Conversion[kotlinx.datetime.Instant, java.time.Instant] = ki =>
    java.time.Instant.ofEpochSecond(ki.getEpochSeconds, ki.getNanosecondsOfSecond.toLong)

  @targetName("javaInstantToKotlin")
  given Conversion[java.time.Instant, kotlinx.datetime.Instant] = ji =>
    kotlinx.datetime.Instant.Companion.fromEpochSeconds(ji.getEpochSecond, ji.getNano)

  // ── LocalDate ↔ java.time.LocalDate ────────────────────

  @targetName("kotlinLocalDateToJava")
  given Conversion[kotlinx.datetime.LocalDate, java.time.LocalDate] = kd =>
    java.time.LocalDate.of(kd.getYear, kd.getMonthNumber, kd.getDayOfMonth)

  @targetName("javaLocalDateToKotlin")
  given Conversion[java.time.LocalDate, kotlinx.datetime.LocalDate] = jd =>
    new kotlinx.datetime.LocalDate(jd.getYear, jd.getMonthValue, jd.getDayOfMonth)

  // ── LocalDateTime ↔ java.time.LocalDateTime ────────────

  @targetName("kotlinLocalDateTimeToJava")
  given Conversion[kotlinx.datetime.LocalDateTime, java.time.LocalDateTime] = kdt =>
    java.time.LocalDateTime.of(
      kdt.getYear,
      kdt.getMonthNumber,
      kdt.getDayOfMonth,
      kdt.getHour,
      kdt.getMinute,
      kdt.getSecond,
      kdt.getNanosecond,
    )

  @targetName("javaLocalDateTimeToKotlin")
  given Conversion[java.time.LocalDateTime, kotlinx.datetime.LocalDateTime] = jdt =>
    new kotlinx.datetime.LocalDateTime(
      jdt.getYear,
      jdt.getMonthValue,
      jdt.getDayOfMonth,
      jdt.getHour,
      jdt.getMinute,
      jdt.getSecond,
      jdt.getNano,
    )

  // ── LocalTime ↔ java.time.LocalTime ────────────────────

  @targetName("kotlinLocalTimeToJava")
  given Conversion[kotlinx.datetime.LocalTime, java.time.LocalTime] = kt =>
    java.time.LocalTime.of(kt.getHour, kt.getMinute, kt.getSecond, kt.getNanosecond)

  @targetName("javaLocalTimeToKotlin")
  given Conversion[java.time.LocalTime, kotlinx.datetime.LocalTime] = jt =>
    new kotlinx.datetime.LocalTime(jt.getHour, jt.getMinute, jt.getSecond, jt.getNano)

  // ── TimeZone ↔ java.time.ZoneId ────────────────────────

  @targetName("kotlinTimeZoneToJava")
  given Conversion[kotlinx.datetime.TimeZone, java.time.ZoneId] = ktz => java.time.ZoneId.of(ktz.getId)

  @targetName("javaZoneIdToKotlin")
  given Conversion[java.time.ZoneId, kotlinx.datetime.TimeZone] = jz => kotlinx.datetime.TimeZone.Companion.of(jz.getId)
