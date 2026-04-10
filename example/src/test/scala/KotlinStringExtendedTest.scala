import kotlin.text._ktInterop.*
import scala.jdk.CollectionConverters.*

class KotlinStringExtendedTest extends munit.FunSuite:

  // ── toRegex ────────────────────────────────────────────────

  test("String.toRegex") {
    val regex = "\\d+".toRegex()
    assert(regex.containsMatchIn("abc123"))
    assert(!regex.containsMatchIn("abc"))
  }

  test("String.toRegex with option") {
    val regex = "hello".toRegex(kotlin.text.RegexOption.IGNORE_CASE)
    assert(regex.matches("HELLO"))
  }

  // ── Code point operations ──────────────────────────────────

  test("String.codePointAt") {
    assertEquals("ABC".codePointAt(0), 65)
    assertEquals("ABC".codePointAt(2), 67)
  }

  test("String.codePointBefore") {
    assertEquals("ABC".codePointBefore(1), 65) // before B → A
  }

  test("String.codePointCount") {
    assertEquals("Hello".codePointCount(0, 5), 5)
  }

  test("String.offsetByCodePoints") {
    assertEquals("Hello".offsetByCodePoints(0, 3), 3)
  }

  // ── regionMatches ──────────────────────────────────────────

  test("String.regionMatches with ignoreCase") {
    assert("Hello World".regionMatches(0, "HELLO", 0, 5, true))
    assert(!"Hello World".regionMatches(0, "HELLO", 0, 5, false))
  }

  // ── subSequence / substring(range) ─────────────────────────

  test("String.subSequence") {
    val cs = "Hello World".subSequence(0, 5)
    assertEquals(cs.toString, "Hello")
  }

  test("String.substring with start index") {
    val sub = "Hello World".substring(6)
    assertEquals(sub, "World")
  }

  test("String.substring with start and end") {
    val sub = "Hello World".substring(0, 5)
    assertEquals(sub, "Hello")
  }

  // ── replaceAfterLast / replaceBeforeLast ───────────────────

  test("String.replaceAfterLast with char") {
    val result = "a.b.c.txt".replaceAfterLast('.', "md", "a.b.c.txt")
    assertEquals(result, "a.b.c.md")
  }

  test("String.replaceBeforeLast with char") {
    val result = "a/b/c/file.txt".replaceBeforeLast('/', "src", "")
    assertEquals(result, "src/file.txt")
  }

  // ── replaceIndentByMargin ──────────────────────────────────

  test("String.replaceIndentByMargin") {
    val input = "|line1\n|line2\n|line3"
    val result = input.replaceIndentByMargin("  ", "|")
    assertEquals(result, "  line1\n  line2\n  line3")
  }

  // ── numeric parsing extras ─────────────────────────────────

  test("String.toShortOrNull") {
    assertEquals("123".toShortOrNull().shortValue, 123.toShort)
    assert("99999".toShortOrNull() == null) // overflow
    assert("abc".toShortOrNull() == null)
  }

  test("String.toBigInteger") {
    val bi = "12345678901234567890".toBigInteger()
    assertEquals(bi.toString, "12345678901234567890")
  }

  test("String.toBigIntegerOrNull") {
    assertEquals("42".toBigIntegerOrNull(), java.math.BigInteger.valueOf(42))
    assert("not_a_number".toBigIntegerOrNull() == null)
  }

  test("String.toBigDecimal") {
    val bd = "3.14159".toBigDecimal()
    assertEqualsDouble(bd.doubleValue(), 3.14159, 0.00001)
  }

  test("String.toBigDecimalOrNull") {
    assert("abc".toBigDecimalOrNull() == null)
    assertEquals("2.71".toBigDecimalOrNull().doubleValue(), 2.71, 0.001)
  }

  // ── intern ─────────────────────────────────────────────────

  test("String.intern returns same reference for equal strings") {
    val a = new String("hello").intern()
    val b = "hello"
    assert(a eq b)
  }

  // ── StringBuilder ──────────────────────────────────────────

  test("StringBuilder.appendRange") {
    val sb = java.lang.StringBuilder()
    sb.appendRange("ABCDEF", 1, 4)
    assertEquals(sb.toString, "BCD")
  }

  test("StringBuilder.deleteAt") {
    val sb = java.lang.StringBuilder("ABCD")
    sb.deleteAt(1)
    assertEquals(sb.toString, "ACD")
  }

  test("StringBuilder.deleteRange") {
    val sb = java.lang.StringBuilder("ABCDE")
    sb.deleteRange(1, 3)
    assertEquals(sb.toString, "ADE")
  }

  test("StringBuilder.insertRange") {
    val sb = java.lang.StringBuilder("AD")
    sb.insertRange(1, "ABCDE", 1, 4)
    assertEquals(sb.toString, "ABCDD")
  }

  test("StringBuilder.setRange") {
    val sb = java.lang.StringBuilder("ABCDE")
    sb.setRange(1, 3, "XY")
    assertEquals(sb.toString, "AXYDE")
  }

  test("StringBuilder.set / update") {
    val sb = java.lang.StringBuilder("ABC")
    sb.set(1, 'X')
    assertEquals(sb.toString, "AXC")
  }

  test("StringBuilder.clear") {
    val sb = java.lang.StringBuilder("hello")
    sb.clear()
    assertEquals(sb.toString, "")
  }
