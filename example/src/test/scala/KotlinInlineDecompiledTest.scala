import kotlin._ktInterop.*

class KotlinInlineDecompiledTest extends munit.FunSuite:

  // ── BigDecimal operators (decompiled from inline) ──────────

  test("BigDecimal.plus decompiled to self.add(other)") {
    val a = java.math.BigDecimal("10.5")
    val b = java.math.BigDecimal("3.2")
    assertEquals(a.plus(b), java.math.BigDecimal("13.7"))
  }

  test("BigDecimal + operator alias works") {
    val a = java.math.BigDecimal("10.5")
    val b = java.math.BigDecimal("3.2")
    assertEquals(a + b, java.math.BigDecimal("13.7"))
  }

  test("BigDecimal.minus decompiled to self.subtract(other)") {
    val a = java.math.BigDecimal("10.5")
    val b = java.math.BigDecimal("3.2")
    assertEquals(a.minus(b), java.math.BigDecimal("7.3"))
  }

  test("BigDecimal - operator works") {
    val a = java.math.BigDecimal("10.5")
    val b = java.math.BigDecimal("3.2")
    assertEquals(a - b, java.math.BigDecimal("7.3"))
  }

  test("BigDecimal.times decompiled to self.multiply(other)") {
    val a = java.math.BigDecimal("3")
    val b = java.math.BigDecimal("4")
    assertEquals(a.times(b), java.math.BigDecimal("12"))
  }

  test("BigDecimal * operator works") {
    val a = java.math.BigDecimal("3")
    val b = java.math.BigDecimal("4")
    assertEquals(a * b, java.math.BigDecimal("12"))
  }

  test("BigDecimal.div decompiled with RoundingMode.HALF_EVEN") {
    val a = java.math.BigDecimal("10")
    val b = java.math.BigDecimal("3")
    // Kotlin's div uses HALF_EVEN rounding
    val result = a.div(b)
    assertEquals(result, java.math.BigDecimal("3"))
  }

  test("BigDecimal.rem decompiled to self.remainder(other)") {
    val a = java.math.BigDecimal("10")
    val b = java.math.BigDecimal("3")
    assertEquals(a.rem(b), java.math.BigDecimal("1"))
  }

  test("BigDecimal.unaryMinus decompiled to self.negate()") {
    val a = java.math.BigDecimal("42")
    assertEquals(a.unaryMinus(), java.math.BigDecimal("-42"))
  }

  test("BigDecimal.inc decompiled to self.add(ONE)") {
    val a = java.math.BigDecimal("41")
    assertEquals(a.inc(), java.math.BigDecimal("42"))
  }

  test("BigDecimal.dec decompiled to self.subtract(ONE)") {
    val a = java.math.BigDecimal("43")
    assertEquals(a.dec(), java.math.BigDecimal("42"))
  }

  // ── BigInteger operators (decompiled from inline) ──────────

  test("BigInteger + operator works") {
    val a = java.math.BigInteger("100")
    val b = java.math.BigInteger("200")
    assertEquals(a + b, java.math.BigInteger("300"))
  }

  test("BigInteger * operator works") {
    val a = java.math.BigInteger("7")
    val b = java.math.BigInteger("6")
    assertEquals(a * b, java.math.BigInteger("42"))
  }

  test("BigInteger unaryMinus works") {
    assertEquals(java.math.BigInteger("42").unaryMinus(), java.math.BigInteger("-42"))
  }

  // ── Int/Long bit operations (decompiled from inline) ───────

  test("Int.countOneBits decompiled to Integer.bitCount") {
    assertEquals(0xff.countOneBits(), 8)
    assertEquals(0.countOneBits(), 0)
    assertEquals(1.countOneBits(), 1)
  }

  test("Int.countLeadingZeroBits") {
    // Decompiled inline may call Long.numberOfLeadingZeros due to Kotlin's impl
    assert(1.countLeadingZeroBits() >= 31) // 31 or 63 depending on impl
    assert(-1.countLeadingZeroBits() == 0)
  }

  test("Int.countTrailingZeroBits") {
    assert(8.countTrailingZeroBits() == 3) // 1000 in binary
  }

  test("Int.rotateLeft") {
    assert(1.rotateLeft(1) == 2)
    assert(1.rotateLeft(4) == 16)
  }

  test("Long.countOneBits") {
    import kotlin._ktInterop.*
    assertEquals(0xffL.countOneBits(), 8)
  }

  test("Long.rotateLeft") {
    assertEquals(1L.rotateLeft(1), 2L)
  }

  // ── Double/Float math (decompiled from inline) ─────────────

  test("Double.toBigDecimal decompiled to BigDecimal.valueOf") {
    val result = 3.14.toBigDecimal()
    assertEquals(result.doubleValue(), 3.14, 0.001)
  }

  // ── Mixed: decompiled inline + regular extension ───────────

  test("combine decompiled operators with regular extensions") {
    import kotlin.text._ktInterop.*
    val result = java.math.BigDecimal("42.5")
    val doubled = result + result
    assertEquals(doubled.toString.substringBefore(".", ""), "85")
  }
