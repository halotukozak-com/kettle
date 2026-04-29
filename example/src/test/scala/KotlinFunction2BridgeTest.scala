import munit.FunSuite
import kotlin.interop.all.*

class KotlinFunction2BridgeTest extends FunSuite:

  // ── zip — equal length ───────────────────────────────────────────

  test("zip on equal-length CharSequences with String transform"):
    val result = "abc".zip("123", (a, b) => s"$a$b")
    assertEquals(result.size, 3)
    assertEquals(result.get(0), "a1")
    assertEquals(result.get(1), "b2")
    assertEquals(result.get(2), "c3")

  test("zip on equal-length CharSequences with Int transform (sum of code points)"):
    val result = "ab".zip("cd", (a, b) => Int.box(a.toInt + b.toInt))
    assertEquals(result.size, 2)
    assertEquals(result.get(0), Int.box('a'.toInt + 'c'.toInt))
    assertEquals(result.get(1), Int.box('b'.toInt + 'd'.toInt))

  // ── zip — length mismatch (truncates to shorter) ─────────────────

  test("zip truncates to shorter sequence when first is longer"):
    val result = "hello".zip("ab", (a, b) => s"$a$b")
    assertEquals(result.size, 2)
    assertEquals(result.get(0), "ha")
    assertEquals(result.get(1), "eb")

  test("zip truncates to shorter sequence when second is longer"):
    val result = "ab".zip("hello", (a, b) => s"$a$b")
    assertEquals(result.size, 2)
    assertEquals(result.get(0), "ah")
    assertEquals(result.get(1), "be")

  // ── zip — edge cases ─────────────────────────────────────────────

  test("zip on empty CharSequences returns empty list"):
    val result = "".zip("", (a, b) => s"$a$b")
    assertEquals(result.size, 0)

  test("zip with one empty side returns empty list"):
    val result = "abc".zip("", (a, b) => s"$a$b")
    assertEquals(result.size, 0)

  test("zip on single-char CharSequences returns single-element list"):
    val result = "a".zip("b", (a, b) => s"$a$b")
    assertEquals(result.size, 1)
    assertEquals(result.get(0), "ab")

  test("zip with custom case-class transform"):
    case class Pair(left: Char, right: Char)
    val result = "ab".zip("12", (a, b) => Pair(a, b))
    assertEquals(result.size, 2)
    assertEquals(result.get(0), Pair('a', '1'))
    assertEquals(result.get(1), Pair('b', '2'))

  // ── zipWithNext — pairs ──────────────────────────────────────────

  test("zipWithNext on multi-char CharSequence returns adjacent pairs"):
    val result = "abcd".zipWithNext((a, b) => s"$a$b")
    assertEquals(result.size, 3)
    assertEquals(result.get(0), "ab")
    assertEquals(result.get(1), "bc")
    assertEquals(result.get(2), "cd")

  test("zipWithNext with Int transform (sum of code points)"):
    val result = "abc".zipWithNext((a, b) => Int.box(a.toInt + b.toInt))
    assertEquals(result.size, 2)
    assertEquals(result.get(0), Int.box('a'.toInt + 'b'.toInt))
    assertEquals(result.get(1), Int.box('b'.toInt + 'c'.toInt))

  // ── zipWithNext — edge cases ─────────────────────────────────────

  test("zipWithNext on empty CharSequence returns empty list"):
    val result = "".zipWithNext((a, b) => s"$a$b")
    assertEquals(result.size, 0)

  test("zipWithNext on single-char CharSequence returns empty list"):
    val result = "a".zipWithNext((a, b) => s"$a$b")
    assertEquals(result.size, 0)

  test("zipWithNext on two-char CharSequence returns single pair"):
    val result = "ab".zipWithNext((a, b) => s"$a$b")
    assertEquals(result.size, 1)
    assertEquals(result.get(0), "ab")
