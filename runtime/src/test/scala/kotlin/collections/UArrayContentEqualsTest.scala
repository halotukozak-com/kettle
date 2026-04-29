package kotlin.collections

import munit.FunSuite

/** Tests for the 4 UArray contentEquals JVM statics that Phase 31 NULLARG-01..04 relay shims wrap.
  *
  * These tests exercise the SAME JVM statics the relay extensions dispatch to via reflection,
  * plus the null-contract behaviour the relay bodies implement in Scala.
  * Follows the pattern of UArrayOperatorTest (Phase 29) and ArrowOperatorTest (Phase 29).
  *
  * JVM static signatures (from cellar get-external on UArraysKt___UArraysKt, kotlin-stdlib 2.1.20):
  *   contentEquals-kV0jMPg(byte[], byte[]):  boolean  (UByteArray)
  *   contentEquals-KJPZfPQ(int[], int[]):    boolean  (UIntArray)
  *   contentEquals-lec5QzE(long[], long[]):  boolean  (ULongArray)
  *   contentEquals-FGO6Aew(short[], short[]): boolean (UShortArray)
  *
  * All four live in kotlin.collections.unsigned.UArraysKt___UArraysKt (static class).
  *
  * Null contract (Phase 31 relay body pattern):
  *   - null.contentEquals(null)        == true   (short-circuit in relay body, not JVM static)
  *   - null.contentEquals(nonNull)     == false  (short-circuit in relay body, not JVM static)
  *   - nonNull.contentEquals(null)     == false  (short-circuit in relay body, not JVM static)
  *   - nonNull.contentEquals(nonNull2) == JVM static result
  *
  * Coverage: 24 tests — 4 families × (null+null, left-null, right-null, equal, diff, edge).
  */
class UArrayContentEqualsTest extends FunSuite:

  private val ceqClass = "kotlin.collections.unsigned.UArraysKt___UArraysKt"

  // Helper: invoke a contentEquals JVM static (2 params), mirroring the relay body pattern.
  private def ceqStatic(jvmName: String, a: AnyRef, b: AnyRef): Boolean =
    val cls = Class.forName(ceqClass)
    val m   = cls.getDeclaredMethods
      .find(meth => meth.getName == jvmName && meth.getParameterCount == 2)
      .get
    m.setAccessible(true)
    m.invoke(null, a, b).asInstanceOf[java.lang.Boolean].booleanValue()

  // Helper: simulate the relay null-pre-check (matches the emitted relay body exactly).
  private def nullAwareCeq(jvmName: String, a: AnyRef | Null, b: AnyRef | Null): Boolean =
    if a == null && b == null then true
    else if a == null || b == null then false
    else ceqStatic(jvmName, a, b)

  // ── UByteArray (contentEquals-kV0jMPg) ────────────────────────────────────

  test("UByteArray.contentEquals: null vs null is true"):
    assert(nullAwareCeq("contentEquals-kV0jMPg", null, null))

  test("UByteArray.contentEquals: null vs non-null is false (left-null)"):
    assert(!nullAwareCeq("contentEquals-kV0jMPg", null, Array[Byte](1, 2, 3)))

  test("UByteArray.contentEquals: non-null vs null is false (right-null)"):
    assert(!nullAwareCeq("contentEquals-kV0jMPg", Array[Byte](1, 2, 3), null))

  test("UByteArray.contentEquals: structurally equal returns true"):
    assert(nullAwareCeq("contentEquals-kV0jMPg", Array[Byte](1, 2, 3), Array[Byte](1, 2, 3)))

  test("UByteArray.contentEquals: different content returns false"):
    assert(!nullAwareCeq("contentEquals-kV0jMPg", Array[Byte](1, 2, 3), Array[Byte](1, 2, 4)))

  test("UByteArray.contentEquals: empty + empty is true"):
    assert(nullAwareCeq("contentEquals-kV0jMPg", Array.empty[Byte], Array.empty[Byte]))

  // ── UIntArray (contentEquals-KJPZfPQ) ─────────────────────────────────────

  test("UIntArray.contentEquals: null vs null is true"):
    assert(nullAwareCeq("contentEquals-KJPZfPQ", null, null))

  test("UIntArray.contentEquals: null vs non-null is false (left-null)"):
    assert(!nullAwareCeq("contentEquals-KJPZfPQ", null, Array[Int](10, 20, 30)))

  test("UIntArray.contentEquals: non-null vs null is false (right-null)"):
    assert(!nullAwareCeq("contentEquals-KJPZfPQ", Array[Int](10, 20, 30), null))

  test("UIntArray.contentEquals: structurally equal returns true"):
    assert(nullAwareCeq("contentEquals-KJPZfPQ", Array[Int](10, 20, 30), Array[Int](10, 20, 30)))

  test("UIntArray.contentEquals: different content returns false"):
    assert(!nullAwareCeq("contentEquals-KJPZfPQ", Array[Int](10, 20, 30), Array[Int](10, 20, 99)))

  // ── ULongArray (contentEquals-lec5QzE) ────────────────────────────────────

  test("ULongArray.contentEquals: null vs null is true"):
    assert(nullAwareCeq("contentEquals-lec5QzE", null, null))

  test("ULongArray.contentEquals: null vs non-null is false (left-null)"):
    assert(!nullAwareCeq("contentEquals-lec5QzE", null, Array[Long](100L, 200L)))

  test("ULongArray.contentEquals: non-null vs null is false (right-null)"):
    assert(!nullAwareCeq("contentEquals-lec5QzE", Array[Long](100L, 200L), null))

  test("ULongArray.contentEquals: structurally equal returns true"):
    assert(nullAwareCeq("contentEquals-lec5QzE", Array[Long](100L, 200L, 300L), Array[Long](100L, 200L, 300L)))

  test("ULongArray.contentEquals: different content returns false"):
    assert(!nullAwareCeq("contentEquals-lec5QzE", Array[Long](100L, 200L), Array[Long](100L, 999L)))

  test("ULongArray.contentEquals: large array (256 elements) equal returns true"):
    val data = Array.tabulate[Long](256)(i => i.toLong)
    assert(nullAwareCeq("contentEquals-lec5QzE", data, data.clone()))

  test("ULongArray.contentEquals: large array (256 elements) different at last element returns false"):
    val dataA = Array.tabulate[Long](256)(i => i.toLong)
    val dataB = Array.tabulate[Long](256)(i => i.toLong)
    dataB(255) = -1L
    assert(!nullAwareCeq("contentEquals-lec5QzE", dataA, dataB))

  // ── UShortArray (contentEquals-FGO6Aew) ───────────────────────────────────

  test("UShortArray.contentEquals: null vs null is true"):
    assert(nullAwareCeq("contentEquals-FGO6Aew", null, null))

  test("UShortArray.contentEquals: null vs non-null is false (left-null)"):
    assert(!nullAwareCeq("contentEquals-FGO6Aew", null, Array[Short](1, 2, 3)))

  test("UShortArray.contentEquals: non-null vs null is false (right-null)"):
    assert(!nullAwareCeq("contentEquals-FGO6Aew", Array[Short](1, 2, 3), null))

  test("UShortArray.contentEquals: structurally equal returns true"):
    assert(nullAwareCeq("contentEquals-FGO6Aew", Array[Short](1, 2, 3), Array[Short](1, 2, 3)))

  test("UShortArray.contentEquals: different content returns false"):
    assert(!nullAwareCeq("contentEquals-FGO6Aew", Array[Short](1, 2, 3), Array[Short](1, 2, 4)))

  test("UShortArray.contentEquals: empty + empty is true"):
    assert(nullAwareCeq("contentEquals-FGO6Aew", Array.empty[Short], Array.empty[Short]))

  // ── Cross-family: JVM static existence guard ───────────────────────────────

  test("all 4 UArray contentEquals JVM statics resolve via reflection"):
    val expected = List(
      "contentEquals-kV0jMPg",
      "contentEquals-KJPZfPQ",
      "contentEquals-lec5QzE",
      "contentEquals-FGO6Aew",
    )
    val cls = Class.forName(ceqClass)
    for jvmName <- expected do
      val found = cls.getDeclaredMethods.exists(m => m.getName == jvmName && m.getParameterCount == 2)
      assert(found, s"Expected to find $jvmName with 2 params in $ceqClass")
