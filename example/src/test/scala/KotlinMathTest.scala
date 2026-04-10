import kotlin.math._ktInterop.*

class KotlinMathTest extends munit.FunSuite:

  test("Double.pow with double exponent") {
    assertEqualsDouble(2.0.pow(10.0), 1024.0, 0.001)
  }

  test("Double.pow with int exponent") {
    assertEqualsDouble(3.0.pow(3), 27.0, 0.001)
  }

  test("Double.IEEErem") {
    assertEqualsDouble(10.0.IEEErem(3.0), 1.0, 0.001)
    assertEqualsDouble(7.0.IEEErem(2.5), -0.5, 0.001)
  }

  test("Double.roundToInt") {
    assertEquals(2.7.roundToInt(), 3)
    assertEquals(2.3.roundToInt(), 2)
    // Kotlin uses Math.round (round half up), not banker's rounding
    assertEquals(2.5.roundToInt(), 3)
    assertEquals(3.5.roundToInt(), 4)
  }

  test("Double.roundToLong") {
    assertEquals(2.7.roundToLong(), 3L)
    assertEquals(100000000000.7.roundToLong(), 100000000001L)
  }

  test("Double.withSign copies sign") {
    assertEqualsDouble(5.0.withSign(-1.0), -5.0, 0.0)
    assertEqualsDouble(-5.0.withSign(1.0), 5.0, 0.0)
  }

  test("Double.withSign from Int") {
    assertEqualsDouble(5.0.withSign(-1), -5.0, 0.0)
  }

  test("Double.nextUp") {
    val x = 1.0
    val next = x.nextUp()
    assert(next > x)
    assert(next - x < 1e-15)
  }

  test("Double.nextTowards") {
    val x = 1.0
    assert(x.nextTowards(2.0) > x)
    assert(x.nextTowards(0.0) < x)
  }

  test("Float.roundToInt") {
    assertEquals(2.7f.roundToInt(), 3)
    assertEquals(2.3f.roundToInt(), 2)
  }

  test("Float.roundToLong") {
    assertEquals(2.7f.roundToLong(), 3L)
  }

  test("Int.sign") {
    assertEquals(42.sign(), 1)
    assertEquals(0.sign(), 0)
    assertEquals(-7.sign(), -1)
  }

  test("Long.sign") {
    assertEquals(100L.sign(), 1)
    assertEquals(0L.sign(), 0)
    assertEquals(-1L.sign(), -1)
  }
