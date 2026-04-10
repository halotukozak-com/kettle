import kotlin.text._ktInterop.*

class KotlinCharTest extends munit.FunSuite:

  // ── Classification ─────────────────────────────────────────

  test("Char.isDigit") {
    assert('5'.isDigit())
    assert(!'a'.isDigit())
  }

  test("Char.isLetter") {
    assert('a'.isLetter())
    assert('Z'.isLetter())
    assert(!'5'.isLetter())
  }

  test("Char.isLetterOrDigit") {
    assert('a'.isLetterOrDigit())
    assert('3'.isLetterOrDigit())
    assert(!' '.isLetterOrDigit())
  }

  test("Char.isWhitespace") {
    assert(' '.isWhitespace())
    assert('\t'.isWhitespace())
    assert('\n'.isWhitespace())
    assert(!'a'.isWhitespace())
  }

  test("Char.isUpperCase and isLowerCase") {
    assert('A'.isUpperCase())
    assert(!'a'.isUpperCase())
    assert('z'.isLowerCase())
    assert(!'Z'.isLowerCase())
  }

  test("Char.isDefined") {
    assert('a'.isDefined())
    assert('字'.isDefined())
  }

  test("Char.isHighSurrogate and isLowSurrogate") {
    assert(!'A'.isHighSurrogate())
    assert(!'A'.isLowSurrogate())
    assert('\uD800'.isHighSurrogate())
    assert('\uDC00'.isLowSurrogate())
  }

  test("Char.isSurrogate") {
    assert('\uD800'.isSurrogate())
    assert(!'a'.isSurrogate())
  }

  test("Char.isISOControl") {
    assert('\u0000'.isISOControl())
    assert('\u001F'.isISOControl())
    assert(!'A'.isISOControl())
  }

  // ── Conversion ─────────────────────────────────────────────

  test("Char.digitToInt") {
    assertEquals('7'.digitToInt(), 7)
    assertEquals('a'.digitToInt(16), 10)
    assertEquals('F'.digitToInt(16), 15)
  }

  test("Char.digitToIntOrNull") {
    assertEquals('5'.digitToIntOrNull().intValue, 5)
    assert('x'.digitToIntOrNull() == null)
    assertEquals('b'.digitToIntOrNull(16).intValue, 11)
    assert('g'.digitToIntOrNull(16) == null)
  }

  test("Char.lowercaseChar and uppercaseChar") {
    assertEquals('A'.lowercaseChar(), 'a')
    assertEquals('a'.uppercaseChar(), 'A')
    assertEquals('5'.lowercaseChar(), '5')
  }

  test("Int.digitToChar") {
    assertEquals(7.digitToChar(), '7')
    // Kotlin returns uppercase hex digits
    assertEquals(10.digitToChar(16), 'A')
    assertEquals(15.digitToChar(16), 'F')
  }

  test("Char.titlecaseChar") {
    assertEquals('a'.titlecaseChar(), 'A')
  }

  test("Char.category") {
    // Returns a CharCategory enum value
    val cat = '5'.category()
    assert(cat != null)
  }

  test("Char.directionality") {
    val dir = 'A'.directionality()
    assert(dir != null)
  }
