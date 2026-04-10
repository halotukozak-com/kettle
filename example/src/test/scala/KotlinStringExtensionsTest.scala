import kotlin.text._ktInterop.*

class KotlinStringExtensionsTest extends munit.FunSuite:

  // ── trimIndent / trimMargin ─────────────────────────────────

  test("trimIndent removes common leading whitespace") {
    val input = "    hello\n      world\n    !"
    assertEquals(input.trimIndent(), "hello\n  world\n!")
  }

  test("trimIndent on already-trimmed string is identity") {
    assertEquals("abc".trimIndent(), "abc")
  }

  test("trimMargin strips margin with default prefix") {
    val input = "    |line1\n    |line2"
    assertEquals(input.trimMargin("|"), "line1\nline2")
  }

  test("trimMargin with custom prefix") {
    val input = "  # hello\n  # world"
    assertEquals(input.trimMargin("#"), " hello\n world")
  }

  // ── substringBefore / substringAfter ────────────────────────

  test("substringBefore with String delimiter") {
    assertEquals("hello.world.test".substringBefore(".", ""), "hello")
  }

  test("substringBefore with Char delimiter") {
    assertEquals("hello.world".substringBefore('.', ""), "hello")
  }

  test("substringBefore returns missingDelimiterValue when delimiter not found") {
    assertEquals("hello".substringBefore(".", "fallback"), "fallback")
  }

  test("substringAfter with String delimiter") {
    assertEquals("hello.world".substringAfter(".", ""), "world")
  }

  test("substringBeforeLast gets everything before last delimiter") {
    assertEquals("com.example.MyClass".substringBeforeLast(".", ""), "com.example")
  }

  test("substringAfterLast gets everything after last delimiter") {
    assertEquals("com.example.MyClass".substringAfterLast(".", ""), "MyClass")
  }

  test("substringAfterLast with Char delimiter") {
    assertEquals("/path/to/file.txt".substringAfterLast('/', ""), "file.txt")
  }

  // ── removePrefix / removeSuffix / removeSurrounding ─────────

  test("removePrefix removes matching prefix") {
    assertEquals("HelloWorld".removePrefix("Hello"), "World")
  }

  test("removePrefix does nothing when prefix doesn't match") {
    assertEquals("HelloWorld".removePrefix("Bye"), "HelloWorld")
  }

  test("removeSuffix removes matching suffix") {
    assertEquals("file.txt".removeSuffix(".txt"), "file")
  }

  test("removeSurrounding removes both prefix and suffix") {
    // Annotate result as String so Scala picks the String-returning overload over CharSequence
    val result: String = "<tag>".removeSurrounding("<", ">")
    assertEquals(result, "tag")
  }

  test("removeSurrounding with single delimiter") {
    val result: String = "***bold***".removeSurrounding("***")
    assertEquals(result, "bold")
  }

  // ── padStart / padEnd ───────────────────────────────────────

  test("padStart pads with char to target length") {
    assertEquals("42".padStart(5, '0'), "00042")
  }

  test("padStart does nothing when already long enough") {
    assertEquals("12345".padStart(3, '0'), "12345")
  }

  test("padEnd pads at end") {
    assertEquals("hi".padEnd(5, '.'), "hi...")
  }

  // ── capitalize / decapitalize ───────────────────────────────

  test("capitalize uppercases first char") {
    assertEquals("hello".capitalize(), "Hello")
  }

  test("capitalize on empty string") {
    assertEquals("".capitalize(), "")
  }

  test("decapitalize lowercases first char") {
    assertEquals("Hello".decapitalize(), "hello")
  }

  // ── drop / take ─────────────────────────────────────────────

  test("drop removes first n characters") {
    assertEquals("Kotlin".drop(3), "lin")
  }

  test("dropLast removes last n characters") {
    assertEquals("Kotlin".dropLast(3), "Kot")
  }

  test("take keeps first n characters") {
    assertEquals("Kotlin".take(3), "Kot")
  }

  test("takeLast keeps last n characters") {
    assertEquals("Kotlin".takeLast(3), "lin")
  }

  // ── replace variants ────────────────────────────────────────

  test("replace with ignoreCase") {
    assertEquals("Hello hello".replace("hello", "world", true), "world world")
  }

  test("replaceFirst with ignoreCase") {
    assertEquals("Hello hello".replaceFirst("hello", "world", true), "world hello")
  }

  test("replaceAfter replaces everything after delimiter") {
    assertEquals("key=value".replaceAfter("=", "new", ""), "key=new")
  }

  test("replaceBefore replaces everything before delimiter") {
    assertEquals("key=value".replaceBefore("=", "other", ""), "other=value")
  }

  // ── prependIndent / replaceIndent ───────────────────────────

  test("prependIndent adds prefix to each line") {
    assertEquals("a\nb\nc".prependIndent("  "), "  a\n  b\n  c")
  }

  test("replaceIndent changes indentation") {
    assertEquals("    hello\n    world".replaceIndent("--"), "--hello\n--world")
  }

  // ── comparison extensions ───────────────────────────────────

  test("contentEquals compares with CharSequence") {
    val cs: CharSequence = "hello"
    assert("hello".contentEquals(cs))
    assert(!"hello".contentEquals("world": CharSequence))
  }

  test("startsWith with ignoreCase") {
    assert("Hello".startsWith("hello", true))
    assert(!"Hello".startsWith("world", true))
  }

  test("endsWith with ignoreCase") {
    assert("Hello".endsWith("ELLO", true))
    assert(!"Hello".endsWith("WORLD", true))
  }

  test("compareTo with ignoreCase") {
    assertEquals("abc".compareTo("ABC", true), 0)
    assert("abc".compareTo("def", true) < 0)
  }

  // ── parsing extensions ──────────────────────────────────────

  test("toBooleanStrict parses true/false") {
    assert("true".toBooleanStrict())
    assert(!"false".toBooleanStrict())
  }

  test("toBooleanStrict throws on invalid input") {
    intercept[IllegalArgumentException] {
      "yes".toBooleanStrict()
    }
  }

  // ── trim variants ───────────────────────────────────────────

  test("trim trims whitespace") {
    assertEquals("  hello  ".trim(), "hello")
  }

  // ── varargs: trimStart/trimEnd with specific chars ──────────

  test("trimStart with vararg chars trims specified leading chars") {
    assertEquals("---hello---".trimStart('-'), "hello---")
  }

  test("trimEnd with vararg chars trims specified trailing chars") {
    assertEquals("---hello---".trimEnd('-'), "---hello")
  }

  test("trim with vararg chars trims both sides") {
    assertEquals("***hello***".trim('*'), "hello")
  }

  test("trimStart with multiple vararg chars") {
    assertEquals("+-+hello+-+".trimStart('+', '-'), "hello+-+")
  }

  test("trimEnd with multiple vararg chars") {
    assertEquals("+-+hello+-+".trimEnd('+', '-'), "+-+hello")
  }

  test("trim with multiple vararg chars trims both sides") {
    assertEquals("<>hello<>".trim('<', '>'), "hello")
  }

  // ── nullable return types (boxed primitives) ────────────────

  test("toIntOrNull returns boxed null that Scala can check") {
    val result: java.lang.Integer | Null = "abc".toIntOrNull()
    assert(result == null, s"Expected null for invalid int, got: $result")
  }

  test("toIntOrNull returns boxed value for valid input") {
    val result: java.lang.Integer | Null = "42".toIntOrNull()
    assert(result != null, "Expected non-null for valid int")
    assertEquals(result.intValue(), 42)
  }

  test("toLongOrNull returns null for invalid") {
    val result: java.lang.Long | Null = "xyz".toLongOrNull()
    assert(result == null)
  }

  test("toLongOrNull returns value for valid") {
    val result: java.lang.Long | Null = "999999999999".toLongOrNull()
    assert(result != null)
    assertEquals(result.longValue(), 999999999999L)
  }

  test("toDoubleOrNull returns null for invalid") {
    val result: java.lang.Double | Null = "not-a-number".toDoubleOrNull()
    assert(result == null)
  }

  test("toDoubleOrNull returns value for valid") {
    val result: java.lang.Double | Null = "3.14".toDoubleOrNull()
    assert(result != null)
    assertEquals(result.doubleValue(), 3.14, 0.001)
  }

  test("toBooleanStrictOrNull returns null for invalid") {
    val result: java.lang.Boolean | Null = "yes".toBooleanStrictOrNull()
    assert(result == null)
  }

  test("toBooleanStrictOrNull returns value for valid") {
    val result: java.lang.Boolean | Null = "true".toBooleanStrictOrNull()
    assert(result != null)
    assert(result.booleanValue())
  }

  test("toByteOrNull returns null for out of range") {
    val result: java.lang.Byte | Null = "300".toByteOrNull()
    assert(result == null)
  }

  test("toIntOrNull with radix 16 parses hex") {
    val result: java.lang.Integer | Null = "FF".toIntOrNull(16)
    assert(result != null)
    assertEquals(result.intValue(), 255)
  }

  test("toFloatOrNull returns null for invalid") {
    val result: java.lang.Float | Null = "hello".toFloatOrNull()
    assert(result == null)
  }

  test("nullable String return stays null") {
    // toBigDecimalOrNull returns java.math.BigDecimal | Null (reference type, no unboxing)
    val result = "not-a-decimal".toBigDecimalOrNull()
    assertEquals(result, null)
  }

  // ── edge cases ──────────────────────────────────────────────

  test("extensions work on empty string") {
    assertEquals("".padStart(3, '-'), "---")
    assertEquals("".capitalize(), "")
    assertEquals("".trimIndent(), "")
    assertEquals("".substringBefore(".", "default"), "default")
  }

  test("extensions work with unicode") {
    assertEquals("привет мир".capitalize(), "Привет мир")
    assertEquals("日本語テスト".take(3), "日本語")
    // Emojis are surrogate pairs (2 chars each on JVM), so drop(2) drops one emoji
    assertEquals("🎉🎊🎈".drop(2), "🎊🎈")
  }

  test("chained extensions work") {
    val result = "  |Hello, World!  "
      .trim()
      .removePrefix("|")
      .substringBefore(",", "")
      .capitalize()
      .padEnd(10, '.')
    assertEquals(result, "Hello.....")
  }
