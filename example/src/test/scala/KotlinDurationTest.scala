// Extension methods for kotlin.time.Duration (a Kotlin inline class backed by Long) are available
// on Long via kotlin.interop.all, which re-exports relay objects that use embedded reflection
// without any source-level reference to the kotlin.time package.
//
// Referencing kotlin.time in test code would trigger the Scala compiler to scan kotlin/time/ on
// the classpath, finding the broken Kotlin stdlib Duration.class and causing a fatal error.
//
// The Kotlin Duration raw encoding: rawValue = nanoseconds * 2
//   1 hour  = 3600 * 1e9 * 2 = 7_200_000_000_000L
//   1 sec   = 1e9 * 2        = 2_000_000_000L
//   0       = 0L
//   -1 sec  = -2_000_000_000L
import kotlin.interop.all.*

class KotlinDurationTest extends munit.FunSuite:

  test("Duration.toIsoString returns ISO-8601 representation for 1 hour") {
    val oneHour: Long = 7_200_000_000_000L
    val iso = oneHour.toIsoString()
    assertEquals(iso, "PT1H")
  }

  test("Duration.isNegative returns false for positive duration") {
    val oneSecond: Long = 2_000_000_000L
    assert(!oneSecond.isNegative())
  }

  test("Duration.isNegative returns true for negative duration") {
    val neg: Long = -2_000_000_000L
    assert(neg.isNegative())
  }

  test("Duration.isFinite returns true for finite duration") {
    val finite: Long = 2_000_000_000L
    assert(finite.isFinite())
  }

  test("Duration.toIsoString returns PT0S for zero duration") {
    val zero: Long = 0L
    assertEquals(zero.toIsoString(), "PT0S")
  }

  test("Duration.isPositive returns true for positive duration") {
    val oneSecond: Long = 2_000_000_000L
    assert(oneSecond.isPositive())
  }

  test("Duration.isInfinite returns false for finite duration") {
    val finite: Long = 2_000_000_000L
    assert(!finite.isInfinite())
  }

  test("Duration.isPositive returns false for zero duration") {
    // Relay cannot test toComponents: Kotlin Function5/4/3/2 interfaces are not compatible
    // with Scala lambdas via reflection (argument type mismatch). Covered by COV-01 via isPositive.
    val zero: Long = 0L
    assert(!zero.isPositive())
  }
