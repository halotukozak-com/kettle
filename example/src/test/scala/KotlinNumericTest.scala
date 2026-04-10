import kotlin._ktInterop.*
import kotlin.text._ktInterop.*

class KotlinNumericTest extends munit.FunSuite:

  // ── Byte ───────────────────────────────────────────────────

  test("Byte.rotateLeft") {
    val b: Byte = 1
    val rotated = b.rotateLeft(2)
    assertEquals(rotated, 4.toByte)
  }

  test("Byte.rotateRight") {
    val b: Byte = 4
    val rotated = b.rotateRight(2)
    assertEquals(rotated, 1.toByte)
  }

  // ── Short ──────────────────────────────────────────────────

  test("Short.rotateLeft") {
    val s: Short = 1
    val rotated = s.rotateLeft(4)
    assertEquals(rotated, 16.toShort)
  }

  test("Short.rotateRight") {
    val s: Short = 16
    val rotated = s.rotateRight(4)
    assertEquals(rotated, 1.toShort)
  }

  // ── Float ──────────────────────────────────────────────────

  test("Float.isNaN") {
    assert(Float.NaN.isNaN())
    assert(!1.0f.isNaN())
  }

  test("Float.isInfinite") {
    assert(Float.PositiveInfinity.isInfinite())
    assert(Float.NegativeInfinity.isInfinite())
    assert(!1.0f.isInfinite())
  }

  test("Float.toBits") {
    val bits = 1.0f.toBits()
    assertEquals(bits, java.lang.Float.floatToIntBits(1.0f))
  }

  test("Float.toRawBits") {
    val bits = 1.0f.toRawBits()
    assertEquals(bits, java.lang.Float.floatToRawIntBits(1.0f))
  }

  // ── Int / Long toBigDecimal / toBigInteger ─────────────────

  test("Double.toBigDecimal") {
    val bd = 42.0.toBigDecimal()
    assertEqualsDouble(bd.doubleValue, 42.0, 0.001)
  }

  test("Double.toBigDecimal with MathContext") {
    val bd = 3.14.toBigDecimal(java.math.MathContext.DECIMAL64)
    assertEqualsDouble(bd.doubleValue, 3.14, 0.001)
  }

  test("Double.toBigDecimal no-arg") {
    val bd = 3.14.toBigDecimal()
    assertEqualsDouble(bd.doubleValue, 3.14, 0.001)
  }

  test("Long.countOneBits") {
    assertEquals(0b1010101L.countOneBits(), 4)
  }

  test("Long.takeHighestOneBit") {
    assertEquals(0b1010L.takeHighestOneBit(), 0b1000L)
  }

  test("Long.takeLowestOneBit") {
    assertEquals(0b1010L.takeLowestOneBit(), 0b0010L)
  }

  test("Long.countTrailingZeroBits") {
    assertEquals(0b1000L.countTrailingZeroBits(), 3)
  }

  // ── BigInteger bitwise ─────────────────────────────────────

  test("BigInteger.and") {
    val a = java.math.BigInteger.valueOf(0b1110)
    val b = java.math.BigInteger.valueOf(0b1010)
    assertEquals(a.and(b), java.math.BigInteger.valueOf(0b1010))
  }

  test("BigInteger.or") {
    val a = java.math.BigInteger.valueOf(0b1100)
    val b = java.math.BigInteger.valueOf(0b0011)
    assertEquals(a.or(b), java.math.BigInteger.valueOf(0b1111))
  }

  test("BigInteger.xor") {
    val a = java.math.BigInteger.valueOf(0b1100)
    val b = java.math.BigInteger.valueOf(0b1010)
    assertEquals(a.xor(b), java.math.BigInteger.valueOf(0b0110))
  }

  test("BigInteger.inv") {
    val a = java.math.BigInteger.valueOf(0)
    assertEquals(a.inv(), java.math.BigInteger.valueOf(-1))
  }

  test("BigInteger.shl and shr") {
    val a = java.math.BigInteger.valueOf(1)
    assertEquals(a.shl(4), java.math.BigInteger.valueOf(16))
    assertEquals(java.math.BigInteger.valueOf(16).shr(4), java.math.BigInteger.ONE)
  }

  test("BigInteger.toBigDecimal") {
    val bi = java.math.BigInteger.valueOf(42)
    assertEquals(bi.toBigDecimal(), java.math.BigDecimal.valueOf(42))
  }

  // ── Pair.toList / Triple.toList ────────────────────────────

  test("Pair.toList") {
    val pair = kotlin.Pair(1, 2)
    val list = pair.toList()
    assertEquals(list.size(), 2)
    assertEquals(list.get(0), 1)
    assertEquals(list.get(1), 2)
  }

  test("Triple.toList") {
    val triple = kotlin.Triple("a", "b", "c")
    val list = triple.toList()
    assertEquals(list.size(), 3)
    assertEquals(list.get(2), "c")
  }

  // ── Generic to() for Pair creation ─────────────────────────

  test("A.to(B) creates Pair") {
    val pair = "key".to("value")
    assertEquals(pair.getFirst, "key")
    assertEquals(pair.getSecond, "value")
  }
