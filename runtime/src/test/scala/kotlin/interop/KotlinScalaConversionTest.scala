package kotlin.interop

import kotlin.interop.conversions.given
import kotlin.interop.conversions.*
import kotlin.interop.KotlinScalaConversion
import kotlin.interop.KotlinScalaConversion.given
import scala.compiletime.testing.typeChecks

/**
 * Phase 22 (TYPECLASS-01..04, TYPECLASS-09): Verifies the new `KotlinScalaConversion[S, K]`
 * trait drives all four capabilities (toScala, toKotlin, Conversion[K,S], Conversion[S,K])
 * from a single given declaration per conversion family. Pair + Triple are the proof families
 * for Plan 22-01; Plan 22-02 extends the same pattern to Function*, Sequence, and Range.
 */
class KotlinScalaConversionTest extends munit.FunSuite:

  // ── Trait resolution ─────────────────────────────────────

  test("KotlinScalaConversion[(Int, Int), kotlin.Pair[Int, Int]] resolves") {
    val tc = summon[KotlinScalaConversion[(Int, Int), kotlin.Pair[Int, Int]]]
    assert(tc != null)
  }

  test("KotlinScalaConversion[(Int, String), kotlin.Pair[Int, String]] resolves with mixed types") {
    val tc = summon[KotlinScalaConversion[(Int, String), kotlin.Pair[Int, String]]]
    assert(tc != null)
  }

  test("KotlinScalaConversion[(Int, Int, Int), kotlin.Triple[Int, Int, Int]] resolves") {
    val tc = summon[KotlinScalaConversion[(Int, Int, Int), kotlin.Triple[Int, Int, Int]]]
    assert(tc != null)
  }

  test("KotlinScalaConversion[(String, Int, Boolean), kotlin.Triple[String, Int, Boolean]] resolves with mixed types") {
    val tc = summon[KotlinScalaConversion[(String, Int, Boolean), kotlin.Triple[String, Int, Boolean]]]
    assert(tc != null)
  }

  // ── Implicit Conversion derived from typeclass (Scala → Kotlin) ─────────────

  test("(Int, Int) implicitly converts to kotlin.Pair via companion-derived Conversion") {
    val p: kotlin.Pair[Int, Int] = (1, 2)
    assertEquals(p.getFirst, 1)
    assertEquals(p.getSecond, 2)
  }

  test("(Int, Int, Int) implicitly converts to kotlin.Triple via companion-derived Conversion") {
    val tr: kotlin.Triple[Int, Int, Int] = (1, 2, 3)
    assertEquals(tr.getFirst, 1)
    assertEquals(tr.getSecond, 2)
    assertEquals(tr.getThird, 3)
  }

  // ── Implicit Conversion derived from typeclass (Kotlin → Scala) ─────────────

  test("kotlin.Pair implicitly converts to (Int, Int) via companion-derived Conversion") {
    val t: (Int, Int) = kotlin.Pair(3, 4)
    assertEquals(t, (3, 4))
  }

  test("kotlin.Triple implicitly converts to (Int, Int, Int) via companion-derived Conversion") {
    val st: (Int, Int, Int) = kotlin.Triple(4, 5, 6)
    assertEquals(st, (4, 5, 6))
  }

  // ── Extension methods via typeclass ──────────────────────

  test("(Int, Int).toKotlin extension via typeclass") {
    val p = (1, 2).toKotlin
    assertEquals(p.getFirst, 1)
    assertEquals(p.getSecond, 2)
  }

  test("kotlin.Pair.toScala extension via typeclass") {
    val t = kotlin.Pair(1, 2).toScala
    assertEquals(t, (1, 2))
  }

  test("(Int, Int, Int).toKotlin extension via typeclass") {
    val tr = (1, 2, 3).toKotlin
    assertEquals(tr.getFirst, 1)
  }

  test("kotlin.Triple.toScala extension via typeclass") {
    val t = kotlin.Triple(1, 2, 3).toScala
    assertEquals(t, (1, 2, 3))
  }

  // ── Round-trip ───────────────────────────────────────────

  test("(Int, Int) → kotlin.Pair → (Int, Int) round-trip stable") {
    val original = (1, 2)
    val roundTripped = original.toKotlin.toScala
    assertEquals(roundTripped, original)
  }

  test("kotlin.Pair.toScala equals manual (.getFirst, .getSecond)") {
    val p = kotlin.Pair(7, 8)
    assertEquals(p.toScala, (p.getFirst, p.getSecond))
  }

  // ── Negative / arity mismatch ────────────────────────────

  test("KotlinScalaConversion arity mismatch does NOT resolve (Tuple3 vs Pair)") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.given
      import kotlin.interop.KotlinScalaConversion
      summon[KotlinScalaConversion[(Int, Int, Int), kotlin.Pair[Int, Int]]]
    """))
  }

  // ── Function0/1/2 (KotlinScalaConversion typeclass) ────────

  test("KotlinScalaConversion[() => Int, kotlin.jvm.functions.Function0[Int]] resolves") {
    val tc = summon[KotlinScalaConversion[() => Int, kotlin.jvm.functions.Function0[Int]]]
    assert(tc != null)
  }

  test("KotlinScalaConversion[Int => String, Function1[Int, String]] resolves") {
    val tc = summon[KotlinScalaConversion[Int => String, kotlin.jvm.functions.Function1[Int, String]]]
    assert(tc != null)
  }

  test("KotlinScalaConversion[(Int, Int) => Int, Function2[Int, Int, Int]] resolves") {
    val tc = summon[KotlinScalaConversion[(Int, Int) => Int, kotlin.jvm.functions.Function2[Int, Int, Int]]]
    assert(tc != null)
  }

  test("Scala () => R implicitly converts to Function0 via typeclass-derived Conversion") {
    val k0: kotlin.jvm.functions.Function0[String] = () => "hi"
    assertEquals(k0.invoke(), "hi")
  }

  test("Scala A => R implicitly converts to Function1 via typeclass-derived Conversion") {
    val k1: kotlin.jvm.functions.Function1[Int, String] = (n: Int) => n.toString
    assertEquals(k1.invoke(7), "7")
  }

  test("Scala (A, B) => R implicitly converts to Function2 via typeclass-derived Conversion") {
    val k2: kotlin.jvm.functions.Function2[Int, Int, Int] = (a: Int, b: Int) => a + b
    assertEquals(k2.invoke(3, 4), 7)
  }

  test("Function0 implicitly converts to () => R via typeclass-derived Conversion") {
    val k = new kotlin.jvm.functions.Function0[Int]:
      def invoke(): Int = 42
    val s: () => Int = k
    assertEquals(s(), 42)
  }

  test("Function1 implicitly converts to A => R via typeclass-derived Conversion") {
    val k = new kotlin.jvm.functions.Function1[Int, String]:
      def invoke(n: Int): String = n.toString
    val s: Int => String = k
    assertEquals(s(9), "9")
  }

  test("Function2 implicitly converts to (A, B) => R via typeclass-derived Conversion") {
    val k = new kotlin.jvm.functions.Function2[Int, Int, Int]:
      def invoke(a: Int, b: Int): Int = a + b
    val s: (Int, Int) => Int = k
    assertEquals(s(2, 3), 5)
  }

  test("Function1 round-trip via typeclass extensions") {
    val orig: Int => String = _.toString
    val rt: Int => String = orig.toKotlin.toScala
    assertEquals(rt(5), "5")
  }
