package kotlin.time

import kotlin.time.DurationSyntax.*

/**
 * Tests for DurationSyntax extension methods.
 *
 * In the `runtime` module, `kotlin.time.Duration` is the actual Kotlin class
 * (not a type alias for Long as in the generated `example` module code).
 * Duration is a Kotlin @JvmInline value class: DurationSyntax.milliseconds etc.
 * return properly boxed Duration instances via box-impl (reflection).
 *
 * To call the static `-impl` helper methods (toLong-impl, getInWhole*-impl,
 * isNegative-impl, etc.) we need the underlying raw Long. The instance method
 * `unbox-impl()` on Duration provides it but is not surfaced by Scala 3's
 * classfile reader, so we access it via reflection in the `raw()` helper below.
 */
class DurationSyntaxTest extends munit.FunSuite:

  // ── Reflection helpers ────────────────────────────────────────────────────
  private val _dCls = java.lang.Class.forName("kotlin.time.Duration")
  private val _unbox = _dCls.getDeclaredMethods.find(m => m.getName == "unbox-impl" && m.getParameterCount == 0).get

  // Extract the underlying raw Long from a boxed Duration.
  private def raw(d: kotlin.time.Duration): Long =
    _unbox.invoke(d).asInstanceOf[java.lang.Long].longValue()

  // Static -impl helpers called with the raw Long via reflection (avoids the
  // Scala 3 issue where Duration static methods are not surfaced as class-object members).
  private def toLongImpl(d: kotlin.time.Duration, unit: DurationUnit): Long =
    val m = _dCls.getDeclaredMethods.find(_.getName == "toLong-impl").get
    m.invoke(null, raw(d).asInstanceOf[AnyRef], unit).asInstanceOf[java.lang.Long].longValue()
  private def getInWholeMs(d: kotlin.time.Duration): Long =
    val m = _dCls.getDeclaredMethods.find(_.getName == "getInWholeMilliseconds-impl").get
    m.invoke(null, raw(d).asInstanceOf[AnyRef]).asInstanceOf[java.lang.Long].longValue()
  private def getInWholeHours(d: kotlin.time.Duration): Long =
    val m = _dCls.getDeclaredMethods.find(_.getName == "getInWholeHours-impl").get
    m.invoke(null, raw(d).asInstanceOf[AnyRef]).asInstanceOf[java.lang.Long].longValue()
  private def getInWholeNanos(d: kotlin.time.Duration): Long =
    val m = _dCls.getDeclaredMethods.find(_.getName == "getInWholeNanoseconds-impl").get
    m.invoke(null, raw(d).asInstanceOf[AnyRef]).asInstanceOf[java.lang.Long].longValue()
  private def isNegative(d: kotlin.time.Duration): Boolean =
    val m = _dCls.getDeclaredMethods.find(_.getName == "isNegative-impl").get
    m.invoke(null, raw(d).asInstanceOf[AnyRef]).asInstanceOf[java.lang.Boolean].booleanValue()
  private def isPositive(d: kotlin.time.Duration): Boolean =
    val m = _dCls.getDeclaredMethods.find(_.getName == "isPositive-impl").get
    m.invoke(null, raw(d).asInstanceOf[AnyRef]).asInstanceOf[java.lang.Boolean].booleanValue()
  private def isFinite(d: kotlin.time.Duration): Boolean =
    val m = _dCls.getDeclaredMethods.find(_.getName == "isFinite-impl").get
    m.invoke(null, raw(d).asInstanceOf[AnyRef]).asInstanceOf[java.lang.Boolean].booleanValue()

  // ── (1) Return-type positive tests: all 21 extensions yield Duration ──────

  test("Long.nanoseconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1L.nanoseconds
    assert(d != null)

  test("Long.microseconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1L.microseconds
    assert(d != null)

  test("Long.milliseconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1L.milliseconds
    assert(d != null)

  test("Long.seconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1L.seconds
    assert(d != null)

  test("Long.minutes returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1L.minutes
    assert(d != null)

  test("Long.hours returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1L.hours
    assert(d != null)

  test("Long.days returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1L.days
    assert(d != null)

  test("Int.nanoseconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.nanoseconds
    assert(d != null)

  test("Int.microseconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.microseconds
    assert(d != null)

  test("Int.milliseconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.milliseconds
    assert(d != null)

  test("Int.seconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.seconds
    assert(d != null)

  test("Int.minutes returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.minutes
    assert(d != null)

  test("Int.hours returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.hours
    assert(d != null)

  test("Int.days returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.days
    assert(d != null)

  test("Double.nanoseconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.0.nanoseconds
    assert(d != null)

  test("Double.microseconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.0.microseconds
    assert(d != null)

  test("Double.milliseconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.0.milliseconds
    assert(d != null)

  test("Double.seconds returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.0.seconds
    assert(d != null)

  test("Double.minutes returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.0.minutes
    assert(d != null)

  test("Double.hours returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.0.hours
    assert(d != null)

  test("Double.days returns kotlin.time.Duration"):
    val d: kotlin.time.Duration = 1.0.days
    assert(d != null)

  // ── (2) Round-trip: toLong-impl(rawLong, UNIT) == input value ────────────

  test("Long round-trip: 500.milliseconds round-trips to 500"):
    val d: kotlin.time.Duration = 500L.milliseconds
    assertEquals(toLongImpl(d, DurationUnit.MILLISECONDS), 500L)

  test("Long round-trip: 5.seconds round-trips to 5"):
    val d: kotlin.time.Duration = 5L.seconds
    assertEquals(toLongImpl(d, DurationUnit.SECONDS), 5L)

  test("Long round-trip: 2.hours round-trips to 2"):
    val d: kotlin.time.Duration = 2L.hours
    assertEquals(toLongImpl(d, DurationUnit.HOURS), 2L)

  test("Int round-trip: 500.milliseconds round-trips to 500"):
    val d: kotlin.time.Duration = 500.milliseconds
    assertEquals(toLongImpl(d, DurationUnit.MILLISECONDS), 500L)

  test("Int round-trip: 42.seconds round-trips to 42"):
    val d: kotlin.time.Duration = 42.seconds
    assertEquals(toLongImpl(d, DurationUnit.SECONDS), 42L)

  test("Double round-trip: 2.5.seconds -> 2500 ms whole"):
    val d: kotlin.time.Duration = 2.5.seconds
    assertEquals(toLongImpl(d, DurationUnit.MILLISECONDS), 2500L)

  test("Double round-trip: 0.5.hours -> 30 minutes whole"):
    val d: kotlin.time.Duration = 0.5.hours
    assertEquals(toLongImpl(d, DurationUnit.MINUTES), 30L)

  // ── (3) DUR-05 usage example (verbatim from 17-CONTEXT.md) ───────────────

  test("DUR-05 usage: val timeout: Duration = 500.milliseconds"):
    val timeout: kotlin.time.Duration = 500.milliseconds
    assertEquals(getInWholeMs(timeout), 500L)

  test("DUR-05 usage: val refresh: Duration = 2.hours"):
    val refresh: kotlin.time.Duration = 2.hours
    assertEquals(getInWholeHours(refresh), 2L)

  test("DUR-05 usage: val tiny: Duration = 10L.nanoseconds"):
    val tiny: kotlin.time.Duration = 10L.nanoseconds
    assertEquals(getInWholeNanos(tiny), 10L)

  test("DUR-05 usage: val slow: Duration = 2.5.seconds"):
    val slow: kotlin.time.Duration = 2.5.seconds
    assertEquals(getInWholeMs(slow), 2500L)

  // ── (4) Cross-unit integration (Duration equality across paths) ───────────
  // Duration.equals(Object) compares by underlying long value (Kotlin inline
  // class semantics) — works correctly for boxed Duration instances.

  test("1.seconds == 1000.milliseconds"):
    assertEquals(1.seconds, 1000.milliseconds)

  test("1.minutes == 60.seconds"):
    assertEquals(1.minutes, 60.seconds)

  test("1.hours == 60.minutes"):
    assertEquals(1.hours, 60.minutes)

  test("1.days == 24.hours"):
    assertEquals(1.days, 24.hours)

  test("Long, Int, Double agree for same numeric value"):
    assertEquals(500.milliseconds, 500L.milliseconds)
    assertEquals(500.milliseconds, 500.0.milliseconds)

  // ── (5) Edge cases: zero, negative, boundary ──────────────────────────────

  test("Zero across all 3 receivers is equal and isPositive == false"):
    assertEquals(0.milliseconds, 0L.milliseconds)
    assertEquals(0.milliseconds, 0.0.milliseconds)
    assert(!isPositive(0.milliseconds))
    assert(!isNegative(0.milliseconds))

  test("Negative millisecond value produces isNegative Duration"):
    val d: kotlin.time.Duration = -500.milliseconds
    assert(isNegative(d))
    assertEquals(toLongImpl(d, DurationUnit.MILLISECONDS), -500L)

  test("Long.MaxValue.nanoseconds does not throw and yields finite Duration"):
    // Kotlin clamps very large nanosecond values — assert the call does not throw
    // and returns a Duration (finiteness: Kotlin stdlib behaviour with Long.MaxValue
    // nanoseconds is to produce a finite Duration just under the overflow threshold).
    val d: kotlin.time.Duration = Long.MaxValue.nanoseconds
    assert(d != null)
    // Long.MaxValue nanoseconds = ~292 years, within Duration's finite range
    // (Kotlin uses millis-based representation with a separate infinite sentinel).
    // As of kotlin-stdlib 2.1, Long.MaxValue.nanoseconds is finite:
    assert(isFinite(d), "Long.MaxValue.nanoseconds should be finite")
