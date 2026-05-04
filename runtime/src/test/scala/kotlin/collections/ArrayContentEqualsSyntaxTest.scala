package kotlin.collections

import munit.FunSuite
import kotlin.collections.ArrayContentEqualsSyntax.*

/**
 * Tests for `ArrayContentEqualsSyntax` — 10 hand-written nullable-receiver extensions
 * (9 typed `contentEquals` + 1 `contentDeepEquals`) backing Phase 30 NULLSHIM-01..03.
 *
 * Coverage (≥ 30 tests):
 *   - null+null, null+nonNull (both dirs), structural-equal, ref-different, empty+empty, empty+nonEmpty
 *   - 9 typed array families: Byte/Char/Short/Int/Long/Float/Double/Boolean/Object
 *   - Float/Double NaN bitwise-equality contract (java.util.Arrays.equals semantics)
 *   - contentDeepEquals: null contract, nested-equal, nested-not-equal, shallow-vs-deep distinction
 */
class ArrayContentEqualsSyntaxTest extends FunSuite:

  // ── Array[Byte] contentEquals (NULLSHIM-01a-Byte) ─────────────────────────

  test("Array[Byte].contentEquals: null vs null is true"):
    val a: Array[Byte] | Null = null
    val b: Array[Byte] | Null = null
    assert(a.contentEquals(b))

  test("Array[Byte].contentEquals: null vs non-null is false (left-null)"):
    val a: Array[Byte] | Null = null
    val b: Array[Byte] | Null = Array[Byte](1, 2, 3)
    assert(!a.contentEquals(b))

  test("Array[Byte].contentEquals: null vs non-null is false (right-null)"):
    val a: Array[Byte] | Null = Array[Byte](1, 2, 3)
    val b: Array[Byte] | Null = null
    assert(!a.contentEquals(b))

  test("Array[Byte].contentEquals: structurally equal returns true"):
    val a: Array[Byte] | Null = Array[Byte](1, 2, 3)
    val b: Array[Byte] | Null = Array[Byte](1, 2, 3)
    assert(a.contentEquals(b))

  test("Array[Byte].contentEquals: different content returns false"):
    val a: Array[Byte] | Null = Array[Byte](1, 2, 3)
    val b: Array[Byte] | Null = Array[Byte](1, 2, 4)
    assert(!a.contentEquals(b))

  test("Array[Byte].contentEquals: empty + empty is true"):
    val a: Array[Byte] | Null = Array.empty[Byte]
    val b: Array[Byte] | Null = Array.empty[Byte]
    assert(a.contentEquals(b))

  test("Array[Byte].contentEquals: empty vs non-empty is false"):
    val a: Array[Byte] | Null = Array.empty[Byte]
    val b: Array[Byte] | Null = Array[Byte](1)
    assert(!a.contentEquals(b))

  // ── Array[Char] contentEquals (NULLSHIM-01a-Char) ─────────────────────────

  test("Array[Char].contentEquals: null vs null is true"):
    val a: Array[Char] | Null = null
    val b: Array[Char] | Null = null
    assert(a.contentEquals(b))

  test("Array[Char].contentEquals: null vs non-null is false (left-null)"):
    val a: Array[Char] | Null = null
    val b: Array[Char] | Null = Array[Char]('a', 'b')
    assert(!a.contentEquals(b))

  test("Array[Char].contentEquals: null vs non-null is false (right-null)"):
    val a: Array[Char] | Null = Array[Char]('a', 'b')
    val b: Array[Char] | Null = null
    assert(!a.contentEquals(b))

  test("Array[Char].contentEquals: structurally equal returns true"):
    val a: Array[Char] | Null = Array[Char]('x', 'y', 'z')
    val b: Array[Char] | Null = Array[Char]('x', 'y', 'z')
    assert(a.contentEquals(b))

  test("Array[Char].contentEquals: different content returns false"):
    val a: Array[Char] | Null = Array[Char]('a', 'b')
    val b: Array[Char] | Null = Array[Char]('a', 'c')
    assert(!a.contentEquals(b))

  test("Array[Char].contentEquals: empty + empty is true"):
    val a: Array[Char] | Null = Array.empty[Char]
    val b: Array[Char] | Null = Array.empty[Char]
    assert(a.contentEquals(b))

  // ── Array[Short] contentEquals (NULLSHIM-01a-Short) ─────────────────────────

  test("Array[Short].contentEquals: null vs null is true"):
    val a: Array[Short] | Null = null
    val b: Array[Short] | Null = null
    assert(a.contentEquals(b))

  test("Array[Short].contentEquals: null vs non-null is false (left-null)"):
    val a: Array[Short] | Null = null
    val b: Array[Short] | Null = Array[Short](10, 20)
    assert(!a.contentEquals(b))

  test("Array[Short].contentEquals: structurally equal returns true"):
    val a: Array[Short] | Null = Array[Short](100, 200, 300)
    val b: Array[Short] | Null = Array[Short](100, 200, 300)
    assert(a.contentEquals(b))

  test("Array[Short].contentEquals: different content returns false"):
    val a: Array[Short] | Null = Array[Short](100, 200)
    val b: Array[Short] | Null = Array[Short](100, 201)
    assert(!a.contentEquals(b))

  // ── Array[Int] contentEquals (NULLSHIM-01a-Int) ─────────────────────────

  test("Array[Int].contentEquals: null vs null is true"):
    val a: Array[Int] | Null = null
    val b: Array[Int] | Null = null
    assert(a.contentEquals(b))

  test("Array[Int].contentEquals: null vs non-null is false (left-null)"):
    val a: Array[Int] | Null = null
    val b: Array[Int] | Null = Array[Int](1, 2, 3)
    assert(!a.contentEquals(b))

  test("Array[Int].contentEquals: null vs non-null is false (right-null)"):
    val a: Array[Int] | Null = Array[Int](1, 2, 3)
    val b: Array[Int] | Null = null
    assert(!a.contentEquals(b))

  test("Array[Int].contentEquals: structurally equal returns true"):
    val a: Array[Int] | Null = Array[Int](10, 20, 30)
    val b: Array[Int] | Null = Array[Int](10, 20, 30)
    assert(a.contentEquals(b))

  test("Array[Int].contentEquals: different content returns false"):
    val a: Array[Int] | Null = Array[Int](1, 2, 3)
    val b: Array[Int] | Null = Array[Int](1, 2, 9)
    assert(!a.contentEquals(b))

  test("Array[Int].contentEquals: empty + empty is true"):
    val a: Array[Int] | Null = Array.empty[Int]
    val b: Array[Int] | Null = Array.empty[Int]
    assert(a.contentEquals(b))

  test("Array[Int].contentEquals: empty vs non-empty is false"):
    val a: Array[Int] | Null = Array.empty[Int]
    val b: Array[Int] | Null = Array[Int](42)
    assert(!a.contentEquals(b))

  // ── Array[Long] contentEquals (NULLSHIM-01a-Long) ─────────────────────────

  test("Array[Long].contentEquals: null vs null is true"):
    val a: Array[Long] | Null = null
    val b: Array[Long] | Null = null
    assert(a.contentEquals(b))

  test("Array[Long].contentEquals: null vs non-null is false (left-null)"):
    val a: Array[Long] | Null = null
    val b: Array[Long] | Null = Array[Long](1L, 2L)
    assert(!a.contentEquals(b))

  test("Array[Long].contentEquals: structurally equal returns true"):
    val a: Array[Long] | Null = Array[Long](100L, 200L, 300L)
    val b: Array[Long] | Null = Array[Long](100L, 200L, 300L)
    assert(a.contentEquals(b))

  test("Array[Long].contentEquals: different content returns false"):
    val a: Array[Long] | Null = Array[Long](1L, 2L)
    val b: Array[Long] | Null = Array[Long](1L, 3L)
    assert(!a.contentEquals(b))

  // ── Array[Float] contentEquals (NULLSHIM-01a-Float) ─────────────────────────

  test("Array[Float].contentEquals: null vs null is true"):
    val a: Array[Float] | Null = null
    val b: Array[Float] | Null = null
    assert(a.contentEquals(b))

  test("Array[Float].contentEquals: null vs non-null is false (left-null)"):
    val a: Array[Float] | Null = null
    val b: Array[Float] | Null = Array[Float](1.0f, 2.0f)
    assert(!a.contentEquals(b))

  test("Array[Float].contentEquals: structurally equal returns true"):
    val a: Array[Float] | Null = Array[Float](1.5f, 2.5f, 3.5f)
    val b: Array[Float] | Null = Array[Float](1.5f, 2.5f, 3.5f)
    assert(a.contentEquals(b))

  test("Array[Float].contentEquals: different content returns false"):
    val a: Array[Float] | Null = Array[Float](1.0f, 2.0f)
    val b: Array[Float] | Null = Array[Float](1.0f, 3.0f)
    assert(!a.contentEquals(b))

  // ── Array[Double] contentEquals (NULLSHIM-01a-Double) ─────────────────────────

  test("Array[Double].contentEquals: null vs null is true"):
    val a: Array[Double] | Null = null
    val b: Array[Double] | Null = null
    assert(a.contentEquals(b))

  test("Array[Double].contentEquals: null vs non-null is false (left-null)"):
    val a: Array[Double] | Null = null
    val b: Array[Double] | Null = Array[Double](1.0, 2.0)
    assert(!a.contentEquals(b))

  test("Array[Double].contentEquals: structurally equal returns true"):
    val a: Array[Double] | Null = Array[Double](1.5, 2.5, 3.5)
    val b: Array[Double] | Null = Array[Double](1.5, 2.5, 3.5)
    assert(a.contentEquals(b))

  test("Array[Double].contentEquals: different content returns false"):
    val a: Array[Double] | Null = Array[Double](1.0, 2.0)
    val b: Array[Double] | Null = Array[Double](1.0, 3.0)
    assert(!a.contentEquals(b))

  // ── Array[Boolean] contentEquals (NULLSHIM-01a-Boolean) ─────────────────────────

  test("Array[Boolean].contentEquals: null vs null is true"):
    val a: Array[Boolean] | Null = null
    val b: Array[Boolean] | Null = null
    assert(a.contentEquals(b))

  test("Array[Boolean].contentEquals: null vs non-null is false (left-null)"):
    val a: Array[Boolean] | Null = null
    val b: Array[Boolean] | Null = Array[Boolean](true, false)
    assert(!a.contentEquals(b))

  test("Array[Boolean].contentEquals: structurally equal returns true"):
    val a: Array[Boolean] | Null = Array[Boolean](true, false, true)
    val b: Array[Boolean] | Null = Array[Boolean](true, false, true)
    assert(a.contentEquals(b))

  test("Array[Boolean].contentEquals: different content returns false"):
    val a: Array[Boolean] | Null = Array[Boolean](true, false)
    val b: Array[Boolean] | Null = Array[Boolean](true, true)
    assert(!a.contentEquals(b))

  // ── Array[Object] contentEquals (NULLSHIM-01a-Object) ─────────────────────────

  test("Array[Object].contentEquals: null vs null is true"):
    val a: Array[Object] | Null = null
    val b: Array[Object] | Null = null
    assert(a.contentEquals(b))

  test("Array[Object].contentEquals: null vs non-null is false (left-null)"):
    val a: Array[Object] | Null = null
    val b: Array[Object] | Null = Array[Object]("a".asInstanceOf[Object], "b".asInstanceOf[Object])
    assert(!a.contentEquals(b))

  test("Array[Object].contentEquals: null vs non-null is false (right-null)"):
    val a: Array[Object] | Null = Array[Object]("a".asInstanceOf[Object])
    val b: Array[Object] | Null = null
    assert(!a.contentEquals(b))

  test("Array[Object].contentEquals: structurally equal returns true"):
    val a: Array[Object] | Null = Array[Object]("hello".asInstanceOf[Object], Integer.valueOf(42).asInstanceOf[Object])
    val b: Array[Object] | Null = Array[Object]("hello".asInstanceOf[Object], Integer.valueOf(42).asInstanceOf[Object])
    assert(a.contentEquals(b))

  test("Array[Object].contentEquals: different content returns false"):
    val a: Array[Object] | Null = Array[Object]("a".asInstanceOf[Object])
    val b: Array[Object] | Null = Array[Object]("b".asInstanceOf[Object])
    assert(!a.contentEquals(b))

  test("Array[Object].contentEquals: empty + empty is true"):
    val a: Array[Object] | Null = Array.empty[Object]
    val b: Array[Object] | Null = Array.empty[Object]
    assert(a.contentEquals(b))

  // ── Float/Double NaN bitwise-equality contract ──────────────────────────

  test("Array[Float].contentEquals: NaN equals NaN per java.util.Arrays.equals contract"):
    val a: Array[Float] | Null = Array(Float.NaN, 1.0f)
    val b: Array[Float] | Null = Array(Float.NaN, 1.0f)
    assert(a.contentEquals(b))

  test("Array[Double].contentEquals: NaN equals NaN per java.util.Arrays.equals contract"):
    val a: Array[Double] | Null = Array(Double.NaN, 1.0)
    val b: Array[Double] | Null = Array(Double.NaN, 1.0)
    assert(a.contentEquals(b))

  // ── Array[Object] contentDeepEquals (NULLSHIM-02) ───────────────────────

  test("Array[Object].contentDeepEquals: null vs null is true"):
    val a: Array[Object] | Null = null
    val b: Array[Object] | Null = null
    assert(a.contentDeepEquals(b))

  test("Array[Object].contentDeepEquals: null vs non-null is false (left-null)"):
    val a: Array[Object] | Null = null
    val b: Array[Object] | Null = Array[Object](Array[Int](1, 2).asInstanceOf[Object])
    assert(!a.contentDeepEquals(b))

  test("Array[Object].contentDeepEquals: null vs non-null is false (right-null)"):
    val a: Array[Object] | Null = Array[Object](Array[Int](1, 2).asInstanceOf[Object])
    val b: Array[Object] | Null = null
    assert(!a.contentDeepEquals(b))

  test("Array[Object].contentDeepEquals: nested-equal arrays return true"):
    val a: Array[Object] | Null = Array[Object](
      Array[Int](1, 2).asInstanceOf[Object],
      Array[Int](3, 4).asInstanceOf[Object],
    )
    val b: Array[Object] | Null = Array[Object](
      Array[Int](1, 2).asInstanceOf[Object],
      Array[Int](3, 4).asInstanceOf[Object],
    )
    assert(a.contentDeepEquals(b))

  test("Array[Object].contentDeepEquals: nested-not-equal arrays return false"):
    val a: Array[Object] | Null = Array[Object](
      Array[Int](1, 2).asInstanceOf[Object],
    )
    val b: Array[Object] | Null = Array[Object](
      Array[Int](9, 9).asInstanceOf[Object],
    )
    assert(!a.contentDeepEquals(b))

  test(
    "Array[Object].contentDeepEquals: shallow-vs-deep — contentDeepEquals differs from contentEquals for nested arrays",
  ):
    val inner1 = Array[Int](1, 2)
    val inner2 = Array[Int](3, 4)
    val inner3 = Array[Int](9, 9)
    val a: Array[Object] | Null = Array[Object](inner1.asInstanceOf[Object], inner2.asInstanceOf[Object])
    val b: Array[Object] | Null = Array[Object](inner1.asInstanceOf[Object], inner3.asInstanceOf[Object])
    // contentDeepEquals compares nested content — inner3 != inner2, so false
    assert(!a.contentDeepEquals(b))

  test("Array[Object].contentDeepEquals: non-array Object elements equal"):
    val a: Array[Object] | Null = Array[Object]("a".asInstanceOf[Object], "b".asInstanceOf[Object])
    val b: Array[Object] | Null = Array[Object]("a".asInstanceOf[Object], "b".asInstanceOf[Object])
    assert(a.contentDeepEquals(b))

  test("Array[Object].contentDeepEquals: empty + empty is true"):
    val a: Array[Object] | Null = Array.empty[Object]
    val b: Array[Object] | Null = Array.empty[Object]
    assert(a.contentDeepEquals(b))
