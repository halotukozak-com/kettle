package kotlin.interop

import kotlin.interop.conversions.given
import kotlin.interop.conversions.*
import kotlin.interop.KotlinScalaConversion
import scala.compiletime.testing.typeChecks

/**
 * Phase 22 (TYPECLASS-01..04, TYPECLASS-09): Verifies the new `KotlinScalaConversion[S, K]`
 * trait drives all four capabilities (toScala, toKotlin, Conversion[K,S], Conversion[S,K])
 * from a single given declaration per conversion family. Pair + Triple are the proof families
 * for Plan 22-01; Plan 22-02 extends the same pattern to Function*, Sequence, and Range.
 */
class KotlinScalaConversionTest extends munit.FunSuite:

  // ── Trait resolution ─────────────────────────────────────

  test("KotlinScalaConversion[(Int, Int), kotlin.Pair[Integer, Integer]] resolves") {
    val tc = summon[KotlinScalaConversion[(Int, Int), kotlin.Pair[Integer, Integer]]]
    assert(tc != null)
  }

  test("KotlinScalaConversion[(Int, String), kotlin.Pair[Integer, String]] resolves with mixed types") {
    val tc = summon[KotlinScalaConversion[(Int, String), kotlin.Pair[Integer, String]]]
    assert(tc != null)
  }

  test("KotlinScalaConversion[(Int, Int, Int), kotlin.Triple[Integer, Integer, Integer]] resolves") {
    val tc = summon[KotlinScalaConversion[(Int, Int, Int), kotlin.Triple[Integer, Integer, Integer]]]
    assert(tc != null)
  }

  test("KotlinScalaConversion[(String, Int, Boolean), kotlin.Triple[String, Integer, java.lang.Boolean]] resolves with mixed types") {
    val tc = summon[KotlinScalaConversion[(String, Int, Boolean), kotlin.Triple[String, Integer, java.lang.Boolean]]]
    assert(tc != null)
  }

  // ── Implicit Conversion derived from typeclass (Scala → Kotlin) ─────────────

  test("(Int, Int) implicitly converts to kotlin.Pair via companion-derived Conversion") {
    val p: kotlin.Pair[Integer, Integer] = (1, 2)
    assertEquals(p.getFirst.intValue, 1)
    assertEquals(p.getSecond.intValue, 2)
  }

  test("(Int, Int, Int) implicitly converts to kotlin.Triple via companion-derived Conversion") {
    val tr: kotlin.Triple[Integer, Integer, Integer] = (1, 2, 3)
    assertEquals(tr.getFirst.intValue, 1)
    assertEquals(tr.getSecond.intValue, 2)
    assertEquals(tr.getThird.intValue, 3)
  }

  // ── Implicit Conversion derived from typeclass (Kotlin → Scala) ─────────────

  test("kotlin.Pair implicitly converts to (Int, Int) via companion-derived Conversion") {
    val t: (Int, Int) = kotlin.Pair[Integer, Integer](3, 4)
    assertEquals(t, (3, 4))
  }

  test("kotlin.Triple implicitly converts to (Int, Int, Int) via companion-derived Conversion") {
    val st: (Int, Int, Int) = kotlin.Triple[Integer, Integer, Integer](4, 5, 6)
    assertEquals(st, (4, 5, 6))
  }

  // ── Extension methods via typeclass ──────────────────────

  test("(Int, Int).toKotlin extension via typeclass") {
    val p = (1, 2).toKotlin: kotlin.Pair[Integer, Integer]
    assertEquals(p.getFirst.intValue, 1)
    assertEquals(p.getSecond.intValue, 2)
  }

  test("kotlin.Pair.toScala extension via typeclass") {
    val t = kotlin.Pair[Integer, Integer](1, 2).toScala
    assertEquals(t, (1, 2))
  }

  test("(Int, Int, Int).toKotlin extension via typeclass") {
    val tr = (1, 2, 3).toKotlin: kotlin.Triple[Integer, Integer, Integer]
    assertEquals(tr.getFirst.intValue, 1)
  }

  test("kotlin.Triple.toScala extension via typeclass") {
    val t = kotlin.Triple[Integer, Integer, Integer](1, 2, 3).toScala
    assertEquals(t, (1, 2, 3))
  }

  // ── Round-trip ───────────────────────────────────────────

  test("(Int, Int) → kotlin.Pair → (Int, Int) round-trip stable") {
    val original = (1, 2)
    val roundTripped = (original.toKotlin: kotlin.Pair[Integer, Integer]).toScala
    assertEquals(roundTripped, original)
  }

  test("kotlin.Pair.toScala equals manual (.getFirst, .getSecond)") {
    val p = kotlin.Pair[Integer, Integer](7, 8)
    assertEquals(p.toScala, (p.getFirst.intValue, p.getSecond.intValue))
  }

  // ── Negative / arity mismatch ────────────────────────────

  test("KotlinScalaConversion arity mismatch does NOT resolve (Tuple3 vs Pair)") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.given
      import kotlin.interop.KotlinScalaConversion
      summon[KotlinScalaConversion[(Int, Int, Int), kotlin.Pair[Integer, Integer]]]
    """))
  }
