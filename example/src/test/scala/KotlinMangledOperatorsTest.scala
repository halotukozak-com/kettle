// Runtime tests for hash-mangled Kotlin operator methods on inline class families.
//
// Inline classes like UInt, ULong, UByte, UShort, and Duration have operator methods
// with hash-mangled JVM names (e.g. plus-LRDsOJo, compareTo-7apg3OU). These are
// exposed by the kettle generator via reflection proxies after Phase 14.
//
// Raw encoding:
//   UInt   receiver: Int   (kotlin/UInt)  — underlying Int, unsigned semantics
//   ULong  receiver: Long  (kotlin/ULong) — underlying Long, unsigned semantics
//   UByte  receiver: Byte  (kotlin/UByte) — values > 127 are negative in signed Byte
//   UShort receiver: Short (kotlin/UShort)
//   Duration receiver: Long (raw nanoseconds * 2 encoding)
//
// Import pattern: always use kotlin.interop.all.* (NOT kotlin.UInt etc. which trigger
// Kotlin classfile scan — see KotlinUnsignedTypesTest header comment).
//
// These tests assert ACTUAL return values (not just compilation), exercising the full
// reflection proxy dispatch pipeline. A NoSuchElementException means arity offset or
// JVM name string is wrong (Pitfall 1 or 2 from PITFALLS.md).
//
// Architecture note:
//   UInt  (Int)  — relay has operators: plus, minus, times, div, rem, compareTo (unique underlying)
//   UByte (Byte) — relay has operators via relay object (direct dot-call is ambiguous with UInt/UShort)
//   UShort(Short)— relay has operators via relay object (direct dot-call is ambiguous with UInt/UByte)
//   ULong (Long) — relay has ONLY -impl methods (Long shared with Duration — no relay operators)
//   Duration(Long)— relay has ONLY -impl methods (Long shared with ULong — no relay operators)
//
// Resolution notes:
//   UShort/UByte operators: exported from all via _uShortInterop/_uByteInterop but calling
//   `a.times(b)` on Short/Byte is ambiguous with UInt's `times(self: Int)(other: Short/Byte)`
//   because Scala 3 applies numeric widening to extension receiver matching.
//   Use explicit relay object calls: `_uShortInterop.times(a)(b)` to bypass ambiguity.
//
//   ULong relay methods (toByte, toInt, toDouble): Scala's built-in `Long.toInt` (no parens)
//   shadows relay extension names in dot-call. Use explicit curried call: `_uLongInterop.toInt(a)()`.
//   The method signature is `def toInt(self: Long)(): Int` — the empty `()` is required.
//
//   Duration relay methods (isNegative, isPositive, etc.): no conflict with built-in Long.
//   Dot-call syntax `a.isNegative()` works because Long has no built-in `isNegative`.
import kotlin.interop.all.*
import kotlin.interop.{_uByteInterop, _uLongInterop, _uShortInterop}

class KotlinMangledOperatorsTest extends munit.FunSuite:

  // ── UInt family (underlying: Int, unique — relay has operators) ────────────────
  // UInt operators are unique on Int receiver — no ambiguity, dot-call works directly.

  // T4a: UInt plus (+) operator — asserts actual arithmetic value
  test("UInt plus: 1 + 2 == 3 via generated plus method") {
    val a: Int = 1 // raw UInt value
    val b: Int = 2 // raw UInt value
    val result = a.plus(b)
    assertEquals(result, 3)
  }

  // T4b: UInt named plus — same proxy, larger values
  test("UInt named plus: 10.plus(5) == 15") {
    val a: Int = 10
    val b: Int = 5
    assertEquals(a.plus(b), 15)
  }

  // T4c: UInt compareTo — returns positive when a > b (UInt-aware comparison)
  test("UInt compareTo: 10.compareTo(5) > 0") {
    val a: Int = 10
    val b: Int = 5
    assert(a.compareTo(b) > 0, s"Expected 10.compareTo(5) > 0, got: ${a.compareTo(b)}")
  }

  // T4c': UInt compareTo — returns negative when a < b
  test("UInt compareTo: 5.compareTo(10) < 0") {
    val a: Int = 5
    val b: Int = 10
    assert(a.compareTo(b) < 0, s"Expected 5.compareTo(10) < 0, got: ${a.compareTo(b)}")
  }

  // T4d: UInt compareTo — equal values give 0
  test("UInt compareTo: equal values give 0") {
    val a: Int = 42
    assertEquals(a.compareTo(42), 0)
  }

  // T4e: UInt minus
  test("UInt minus: 10 - 3 == 7") {
    val a: Int = 10
    val b: Int = 3
    assertEquals(a.minus(b), 7)
  }

  // T4f: UInt times
  test("UInt times: 6 * 7 == 42") {
    val a: Int = 6
    val b: Int = 7
    assertEquals(a.times(b), 42)
  }

  // T4g: UInt div
  test("UInt div: 20 / 4 == 5") {
    val a: Int = 20
    val b: Int = 4
    assertEquals(a.div(b), 5)
  }

  // T4h: UInt rem
  test("UInt rem: 17 % 5 == 2") {
    val a: Int = 17
    val b: Int = 5
    assertEquals(a.rem(b), 2)
  }

  // T4i: UInt shl (unsigned shift)
  test("UInt shl: 1.shl(3) == 8") {
    val a: Int = 1
    assertEquals(a.shl(3), 8)
  }

  // T4j: UInt and (bitwise)
  test("UInt and: 0xFF.and(0x0F) == 0x0F") {
    val a: Int = 0xff
    val b: Int = 0x0f
    assertEquals(a.and(b), 0x0f)
  }

  // ── UByte family (underlying: Byte, unique — relay has operators) ──────────────
  // UByte operators are ambiguous with UInt via Scala 3 widening (Byte→Int).
  // Use explicit _uByteInterop object notation.

  // T6a: UByte plus — explicit relay object notation
  test("UByte plus: 10.toByte + 20.toByte == 30 (as Int)") {
    val a: Byte = 10
    val b: Byte = 20
    // UByte.plus(UByte) returns Int per Kotlin spec
    assertEquals(_uByteInterop.plus(a)(b), 30)
  }

  // T6b: UByte compareTo — dot-call works (Int receiver has no compareTo(Byte))
  test("UByte compareTo: 100.toByte.compareTo(10.toByte) > 0") {
    val a: Byte = 100.toByte // unsigned: 100
    val b: Byte = 10.toByte // unsigned: 10
    assert(a.compareTo(b) > 0, s"Expected unsigned 100.compareTo(10) > 0, got: ${a.compareTo(b)}")
  }

  // T6c: UByte minus — explicit relay object notation
  test("UByte minus: 50.toByte - 20.toByte == 30 (as Int)") {
    val a: Byte = 50
    val b: Byte = 20
    assertEquals(_uByteInterop.minus(a)(b), 30)
  }

  // T6d: UByte times — explicit relay object notation
  test("UByte times: 3.toByte * 4.toByte == 12 (as Int)") {
    val a: Byte = 3
    val b: Byte = 4
    assertEquals(_uByteInterop.times(a)(b), 12)
  }

  // ── UShort family (underlying: Short, unique — relay has operators) ────────────
  // UShort operators are ambiguous with UInt/UByte via Scala 3 widening (Short→Int).
  // Use explicit _uShortInterop object notation.

  // T7a: UShort plus — explicit relay object notation
  test("UShort plus: 100.toShort + 200.toShort == 300 (as Int)") {
    val a: Short = 100
    val b: Short = 200
    // UShort.plus(UShort) returns Int per Kotlin spec
    assertEquals(_uShortInterop.plus(a)(b), 300)
  }

  // T7b: UShort compareTo — explicit relay object notation
  test("UShort compareTo: 1000.toShort.compareTo(500.toShort) > 0") {
    val a: Short = 1000
    val b: Short = 500
    assert(
      _uShortInterop.compareTo(a)(b) > 0,
      s"Expected 1000.compareTo(500) > 0, got: ${_uShortInterop.compareTo(a)(b)}",
    )
  }

  // T7c: UShort times — explicit relay object notation
  test("UShort times: 10.toShort * 10.toShort == 100 (as Int)") {
    val a: Short = 10
    val b: Short = 10
    assertEquals(_uShortInterop.times(a)(b), 100)
  }

  // T7d: UShort div — explicit relay object notation
  test("UShort div: 100.toShort / 5.toShort == 20 (as Int)") {
    val a: Short = 100
    val b: Short = 5
    assertEquals(_uShortInterop.div(a)(b), 20)
  }

  // T7e: UShort rem — explicit relay object notation
  test("UShort rem: 17.toShort rem 5.toShort == 2 (as Int)") {
    val a: Short = 17
    val b: Short = 5
    assertEquals(_uShortInterop.rem(a)(b), 2)
  }

  // ── ULong family (underlying: Long, shared with Duration — relay has -impl only) ──────
  // Scala's built-in Long.toByte/toInt/toDouble shadow relay extension names in dot-call syntax.
  // Extension method signature: def toInt(self: Long)(): Int — call with `_uLongInterop.toInt(a)()`.

  // T5a: ULong toByte conversion via relay — explicit curried call
  test("ULong toByte: 65L raw gives 65.toByte") {
    val a: Long = 65L
    assertEquals(_uLongInterop.toByte(a)(), 65.toByte)
  }

  // T5b: ULong toInt conversion via relay — explicit curried call
  test("ULong toInt: 1000000L raw gives 1000000") {
    val a: Long = 1000000L
    assertEquals(_uLongInterop.toInt(a)(), 1000000)
  }

  // T5c: ULong toDouble conversion via relay — explicit curried call
  test("ULong toDouble: 42L raw gives 42.0") {
    val a: Long = 42L
    assertEquals(_uLongInterop.toDouble(a)(), 42.0)
  }

  // T5d: ULong toFloat conversion via relay — explicit curried call
  test("ULong toFloat: 100L raw gives 100.0f") {
    val a: Long = 100L
    assertEquals(_uLongInterop.toFloat(a)(), 100.0f)
  }

  // ── Duration family (underlying: Long, shared with ULong — relay has -impl only) ──────
  // Duration raw encoding: nanoseconds * 2 (the Kotlin internal representation)
  // 1 second  = 1_000_000_000 ns * 2 = 2_000_000_000L
  // 30 minutes = 1800 * 1e9 * 2 = 3_600_000_000_000L
  // Duration extensions have no conflict with built-in Long methods — dot-call works.

  private val oneSecondRaw: Long = 2_000_000_000L
  private val thirtyMinRaw: Long = 3_600_000_000_000L

  // T8a: Duration isNegative via relay
  test("Duration isNegative: 1s_raw is not negative") {
    assert(!oneSecondRaw.isNegative(), s"1s_raw should not be negative, got: ${oneSecondRaw.isNegative()}")
  }

  // T8b: Duration isPositive via relay
  test("Duration isPositive: 1s_raw is positive") {
    assert(oneSecondRaw.isPositive(), s"1s_raw should be positive, got: ${oneSecondRaw.isPositive()}")
  }

  // T8c: Duration isFinite via relay
  test("Duration isFinite: 1s_raw is finite") {
    assert(oneSecondRaw.isFinite(), s"1s_raw should be finite, got: ${oneSecondRaw.isFinite()}")
  }

  // T8d: Duration getInWholeSeconds via relay — 1s_raw should give 1 second
  test("Duration getInWholeSeconds: 1s_raw.getInWholeSeconds == 1") {
    assertEquals(oneSecondRaw.getInWholeSeconds(), 1L)
  }

  // T8e: Duration getInWholeMinutes — 30min_raw should give 30 minutes
  test("Duration getInWholeMinutes: 30min_raw.getInWholeMinutes == 30") {
    assertEquals(thirtyMinRaw.getInWholeMinutes(), 30L)
  }

  // T8f: Duration toIsoString via relay
  test("Duration toIsoString: 1s_raw gives non-empty ISO string") {
    val isoStr = oneSecondRaw.toIsoString()
    assert(isoStr.nonEmpty, s"toIsoString should return non-empty string, got: '$isoStr'")
    // Kotlin Duration's ISO string for 1 second is "PT1S"
    assert(
      isoStr.contains("S") || isoStr.contains("M") || isoStr.contains("H"),
      s"ISO string should contain a unit, got: '$isoStr'",
    )
  }

  // T8g: Duration getInWholeDays — 2 days raw
  test("Duration getInWholeDays: 2 days raw gives 2") {
    val twoDaysRaw: Long = 2L * 24L * 3600L * 1_000_000_000L * 2L
    assertEquals(twoDaysRaw.getInWholeDays(), 2L)
  }

  // T8h: Duration getInWholeHours — 3 hours raw
  test("Duration getInWholeHours: 3 hours raw gives 3") {
    val threeHoursRaw: Long = 3L * 3600L * 1_000_000_000L * 2L
    assertEquals(threeHoursRaw.getInWholeHours(), 3L)
  }
