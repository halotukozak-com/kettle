import kotlin._ktInterop.*
import kotlin.io._ktInterop.*
import kotlin.text._ktInterop.{elementAt, sumOf}
import java.io.{ByteArrayInputStream, InputStream}
import java.math.{BigDecimal, BigInteger}

/**
 * Runtime tests for Phase 32 inline-body decompilation expansion.
 *
 * Covers DECOMP-01..05 — 5 inline-only Kotlin extension methods that Phase 32 enabled:
 *   - DECOMP-01: ByteArray.inputStream(): InputStream  (InlineDecompiler Constructor pattern)
 *   - DECOMP-02: ByteArray.inputStream(offset, length): InputStream  (Constructor 3-arg)
 *   - DECOMP-03: CharSequence.elementAt(index): Char  (InlineDecompiler Delegation pattern)
 *   - DECOMP-04: CharSequence.sumOf(selector: Char => BigDecimal): BigDecimal  (verifiedHandTemplate)
 *   - DECOMP-05: CharSequence.sumOf(selector: Char => BigInteger): BigInteger  (verifiedHandTemplate)
 *
 * Plan 32-03 — runtime verification per VALIDATION.md Wave 0 + project rule "generous tests".
 */
class KotlinInlineBodyDecompTest extends munit.FunSuite:

  // ── DECOMP-01: inputStream() 0-arg ────────────────────────────

  test("inputStream() on empty array yields empty stream"):
    val arr = Array.empty[Byte]
    val is = arr.inputStream()
    assert(is.read() == -1)
    is.close()

  test("inputStream() on single-byte array yields that byte then EOF"):
    val arr = Array[Byte](42.toByte)
    val is = arr.inputStream()
    assert(is.read() == 42)
    assert(is.read() == -1)
    is.close()

  test("inputStream() on 4-byte array yields all bytes in order"):
    val arr = Array[Byte](1, 2, 3, 4)
    val is = arr.inputStream()
    val readBack = Array.fill(4)(is.read().toByte)
    assertEquals(readBack.toSeq, arr.toSeq)
    assert(is.read() == -1)
    is.close()

  test("inputStream() returns ByteArrayInputStream subtype (Constructor body shape)"):
    val arr = Array[Byte](0)
    val is = arr.inputStream()
    assertEquals(is.getClass.getName, "java.io.ByteArrayInputStream")
    is.close()

  test("inputStream() on 100-byte array roundtrips through bulk read"):
    val arr = Array.tabulate(100)(i => i.toByte)
    val is = arr.inputStream()
    val buf = new Array[Byte](100)
    val n = is.read(buf, 0, 100)
    assert(n == 100)
    assertEquals(buf.toSeq, arr.toSeq)
    is.close()

  test("inputStream() available() returns full length initially"):
    val arr = Array[Byte](10, 20, 30)
    val is = arr.inputStream()
    assert(is.available() == 3)
    is.close()

  // ── DECOMP-02: inputStream(offset, length) 3-arg ──────────────

  test("inputStream(offset, length) clips to a sub-range"):
    val arr = Array[Byte](10, 20, 30, 40, 50)
    val is = arr.inputStream(1, 3)
    assert(is.read() == 20)
    assert(is.read() == 30)
    assert(is.read() == 40)
    assert(is.read() == -1)
    is.close()

  test("inputStream(0, length) is equivalent to full-array form"):
    val arr = Array[Byte](7, 8, 9)
    val full = arr.inputStream()
    val ranged = arr.inputStream(0, 3)
    assert(full.read() == ranged.read())
    assert(full.read() == ranged.read())
    assert(full.read() == ranged.read())
    full.close()
    ranged.close()

  test("inputStream(offset, 0) yields empty stream"):
    val arr = Array[Byte](1, 2, 3)
    val is = arr.inputStream(2, 0)
    assert(is.read() == -1)
    is.close()

  test("inputStream(offset, length) returns ByteArrayInputStream subtype"):
    val arr = Array[Byte](1, 2, 3)
    val is = arr.inputStream(0, 1)
    assertEquals(is.getClass.getName, "java.io.ByteArrayInputStream")
    is.close()

  test("inputStream(offset, 1) reads exactly one byte at offset"):
    val arr = Array[Byte](11, 22, 33, 44)
    val is = arr.inputStream(2, 1)
    assert(is.read() == 33)
    assert(is.read() == -1)
    is.close()

  // ── DECOMP-03: CharSequence.elementAt ─────────────────────────

  test("elementAt on String first index"):
    val s: CharSequence = "Hello"
    assert(s.elementAt(0) == 'H')

  test("elementAt on String last index"):
    val s: CharSequence = "Hello"
    assert(s.elementAt(4) == 'o')

  test("elementAt on String middle index"):
    val s: CharSequence = "Hello"
    assert(s.elementAt(2) == 'l')

  test("elementAt works on StringBuilder receiver"):
    val sb = new StringBuilder("World")
    val cs: CharSequence = sb
    assert(cs.elementAt(0) == 'W')
    assert(cs.elementAt(4) == 'd')

  test("elementAt on single-char string returns that char"):
    val s: CharSequence = "Z"
    assert(s.elementAt(0) == 'Z')

  // ── DECOMP-04: CharSequence.sumOf(selector: Char => BigDecimal) ──

  test("sumOf BigDecimal on empty CharSequence returns ZERO"):
    val s: CharSequence = ""
    val total = s.sumOf((c: Char) => BigDecimal.valueOf(c.toLong))
    assertEquals(total, BigDecimal.ZERO)

  test("sumOf BigDecimal on single 'A' returns 65"):
    val s: CharSequence = "A"
    val total = s.sumOf((c: Char) => BigDecimal.valueOf(c.toLong))
    assertEquals(total, BigDecimal.valueOf(65L))

  test("sumOf BigDecimal on \"AB\" returns 65 + 66 = 131"):
    val s: CharSequence = "AB"
    val total = s.sumOf((c: Char) => BigDecimal.valueOf(c.toLong))
    assertEquals(total, BigDecimal.valueOf(131L))

  test("sumOf BigDecimal preserves decimal precision via selector"):
    val s: CharSequence = "ABC"
    val total = s.sumOf((c: Char) => BigDecimal.valueOf(c.toLong, 2))
    // BigDecimal.ZERO (scale 0) + 0.65 + 0.66 + 0.67 = 1.98 (scale 2)
    assertEquals(total, BigDecimal.valueOf(198L, 2))

  test("sumOf BigDecimal works on StringBuilder receiver"):
    val sb = new StringBuilder("AB")
    val cs: CharSequence = sb
    val total = cs.sumOf((c: Char) => BigDecimal.valueOf(c.toLong))
    assertEquals(total, BigDecimal.valueOf(131L))

  test("sumOf BigDecimal on repeated char accumulates correctly"):
    val s: CharSequence = "AAAA"
    val total = s.sumOf((c: Char) => BigDecimal.valueOf(c.toLong))
    assertEquals(total, BigDecimal.valueOf(260L))

  // ── DECOMP-05: CharSequence.sumOf(selector: Char => BigInteger) ──

  test("sumOf BigInteger on empty CharSequence returns ZERO"):
    val s: CharSequence = ""
    val total = s.sumOf((c: Char) => BigInteger.valueOf(c.toLong))
    assertEquals(total, BigInteger.ZERO)

  test("sumOf BigInteger on single '0' returns 48 (ASCII)"):
    val s: CharSequence = "0"
    val total = s.sumOf((c: Char) => BigInteger.valueOf(c.toLong))
    assertEquals(total, BigInteger.valueOf(48L))

  test("sumOf BigInteger on \"012\" sums ASCII codes 48 + 49 + 50 = 147"):
    val s: CharSequence = "012"
    val total = s.sumOf((c: Char) => BigInteger.valueOf(c.toLong))
    assertEquals(total, BigInteger.valueOf(147L))

  test("sumOf BigInteger overload distinct from BigDecimal overload (compile-time disambiguation)"):
    val s: CharSequence = "X"
    val asBigDecimal = s.sumOf((c: Char) => BigDecimal.valueOf(c.toLong))
    val asBigInteger = s.sumOf((c: Char) => BigInteger.valueOf(c.toLong))
    assertEquals(asBigDecimal, BigDecimal.valueOf(88L))
    assertEquals(asBigInteger, BigInteger.valueOf(88L))

  test("sumOf BigInteger on long ASCII string accumulates predictably"):
    val s: CharSequence = "AAAAAAAAAA"
    val total = s.sumOf((c: Char) => BigInteger.valueOf(c.toLong))
    assertEquals(total, BigInteger.valueOf(650L))

  test("sumOf BigInteger on StringBuilder receiver"):
    val sb = new StringBuilder("012")
    val cs: CharSequence = sb
    val total = cs.sumOf((c: Char) => BigInteger.valueOf(c.toLong))
    assertEquals(total, BigInteger.valueOf(147L))

  // ── Cross-cutting integration ─────────────────────────────────

  test("inputStream + elementAt round-trip: byte-array → CharSequence"):
    val arr = Array[Byte]('a'.toByte, 'b'.toByte, 'c'.toByte)
    val is = arr.inputStream()
    val cs: CharSequence = new String(arr)
    assert(cs.elementAt(0) == 'a')
    assert(is.read() == 'a'.toInt)
    is.close()

  test("sumOf BigDecimal and BigInteger yield consistent numeric values for same input"):
    val s: CharSequence = "ABC"
    val bd = s.sumOf((c: Char) => BigDecimal.valueOf(c.toLong))
    val bi = s.sumOf((c: Char) => BigInteger.valueOf(c.toLong))
    // 65 + 66 + 67 = 198
    assert(bd.longValue() == 198L)
    assert(bi.longValue() == 198L)
