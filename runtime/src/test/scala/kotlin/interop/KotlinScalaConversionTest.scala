package kotlin.interop

import kotlin.interop.conversions.given
import kotlin.interop.conversions.*
import kotlin.interop.KotlinScalaConversion
import kotlin.interop.KotlinScalaConversion.given
import scala.compiletime.testing.typeChecks
import scala.jdk.CollectionConverters.*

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

  // ── Sequence ↔ Iterator (KotlinScalaConversion typeclass) ──

  test("KotlinScalaConversion[Iterator[Int], kotlin.sequences.Sequence[Int]] resolves") {
    val tc = summon[KotlinScalaConversion[Iterator[Int], kotlin.sequences.Sequence[Int]]]
    assert(tc != null)
  }

  test("kotlin.sequences.Sequence[Int] implicitly converts to Iterator[Int] via typeclass-derived Conversion") {
    val seq: kotlin.sequences.Sequence[Int] = new kotlin.sequences.Sequence[Int]:
      def iterator(): java.util.Iterator[Int] = java.util.Arrays.asList(10, 20, 30).iterator()
    val it: Iterator[Int] = seq
    assertEquals(it.toList, List(10, 20, 30))
  }

  test("Iterator[String] implicitly converts to kotlin.sequences.Sequence[String] via typeclass-derived Conversion") {
    val it = Iterator("a", "b", "c")
    val seq: kotlin.sequences.Sequence[String] = it
    val rt = seq.iterator().asScala.toList
    assertEquals(rt, List("a", "b", "c"))
  }

  test("kotlin.sequences.Sequence.toScala extension via typeclass") {
    val seq: kotlin.sequences.Sequence[Int] = new kotlin.sequences.Sequence[Int]:
      def iterator(): java.util.Iterator[Int] = java.util.Arrays.asList(1, 2).iterator()
    assertEquals(seq.toScala.toList, List(1, 2))
  }

  test("toScalaList convenience extension preserved (asymmetric — sibling of typeclass)") {
    val seq: kotlin.sequences.Sequence[String] = new kotlin.sequences.Sequence[String]:
      def iterator(): java.util.Iterator[String] = java.util.Arrays.asList("x", "y").iterator()
    assertEquals(seq.toScalaList, List("x", "y"))
  }

  test("Iterator round-trip via Sequence typeclass extensions") {
    val it = Iterator(1, 2, 3)
    val rt = it.toKotlin.toScala.toList
    assertEquals(rt, List(1, 2, 3))
  }

  // ── IntRange ↔ Range (KotlinScalaConversion typeclass) ────

  test("KotlinScalaConversion[Range, kotlin.ranges.IntRange] resolves") {
    val tc = summon[KotlinScalaConversion[Range, kotlin.ranges.IntRange]]
    assert(tc != null)
  }

  test("kotlin.ranges.IntRange implicitly converts to Range via typeclass-derived Conversion") {
    val r: Range = kotlin.ranges.IntRange(1, 5)
    assertEquals(r.toList, List(1, 2, 3, 4, 5))
  }

  test("Range implicitly converts to kotlin.ranges.IntRange via typeclass-derived Conversion") {
    val k: kotlin.ranges.IntRange = 3 to 8
    assertEquals(k.getStart.intValue, 3)
    assertEquals(k.getEndInclusive.intValue, 8)
  }

  test("kotlin.ranges.IntRange.toScala extension via typeclass") {
    assertEquals(kotlin.ranges.IntRange(1, 5).toScala, 1 to 5)
  }

  // ── LongRange ↔ NumericRange[Long] (KotlinScalaConversion typeclass) ──

  test("KotlinScalaConversion[NumericRange[Long], kotlin.ranges.LongRange] resolves") {
    val tc = summon[KotlinScalaConversion[scala.collection.immutable.NumericRange[Long], kotlin.ranges.LongRange]]
    assert(tc != null)
  }

  test("kotlin.ranges.LongRange implicitly converts to NumericRange[Long] via typeclass-derived Conversion") {
    val nr: scala.collection.immutable.NumericRange[Long] = kotlin.ranges.LongRange(1L, 5L)
    assertEquals(nr.toList, List(1L, 2L, 3L, 4L, 5L))
  }

  test("NumericRange[Long] implicitly converts to kotlin.ranges.LongRange via typeclass-derived Conversion") {
    val lr: kotlin.ranges.LongRange = 1L to 5L
    assertEquals(lr.getStart.longValue, 1L)
    assertEquals(lr.getEndInclusive.longValue, 5L)
  }

  test("kotlin.ranges.LongRange.toScala extension via typeclass") {
    val nr = kotlin.ranges.LongRange(1L, 5L).toScala
    assertEquals(nr.toList, List(1L, 2L, 3L, 4L, 5L))
  }
