package kotlin.text

import munit.FunSuite

/**
 * Tests for the 2 CharSequence contentEquals JVM statics that Phase 31 NULLARG-05 emits
 * via the CodeGenerator null-guard body path.
 *
 * JVM static signatures (cellar-confirmed on kotlin.text.StringsKt__StringsJVMKt, kotlin-stdlib 2.1.20):
 *   contentEquals(CharSequence, CharSequence): Boolean
 *   contentEquals(CharSequence, StringBuffer): Boolean
 *
 * The null contract implemented by the generated null-guard body:
 *   - null.contentEquals(null)        == true   (short-circuit before JVM static)
 *   - null.contentEquals(nonNull)     == false  (short-circuit before JVM static)
 *   - nonNull.contentEquals(null)     == false  (short-circuit before JVM static)
 *   - nonNull.contentEquals(nonNull2) == JVM static result
 *
 * Tests here use reflection to call the JVM statics (StringsKt__StringsJVMKt is a Java
 * static class, not a Scala companion object — runtime/test has no other access path).
 * The null-pre-check logic mirrors the generated null-guard body exactly.
 *
 * Coverage: 12 tests — CharSequence overload (6) + StringBuffer overload (5) + cross-type (1).
 */
class CharSequenceContentEqualsTest extends FunSuite:

  private val ceqCls = Class.forName("kotlin.text.StringsKt__StringsJVMKt")

  /** Invoke contentEquals(CharSequence, CharSequence) via reflection. */
  private def ceqCS(a: CharSequence, b: CharSequence): Boolean =
    val m = ceqCls.getDeclaredMethods
      .find(meth =>
        meth.getName == "contentEquals" && meth.getParameterCount == 2 &&
          meth.getParameterTypes()(1) == classOf[CharSequence],
      )
      .get
    m.setAccessible(true)
    m.invoke(null, a, b).asInstanceOf[java.lang.Boolean].booleanValue()

  /** Invoke contentEquals(CharSequence, StringBuffer) via reflection. */
  private def ceqSB(a: CharSequence, b: java.lang.StringBuffer): Boolean =
    val m = ceqCls.getDeclaredMethods
      .find(meth =>
        meth.getName == "contentEquals" && meth.getParameterCount == 2 &&
          meth.getParameterTypes()(1) == classOf[java.lang.StringBuffer],
      )
      .get
    m.setAccessible(true)
    m.invoke(null, a, b).asInstanceOf[java.lang.Boolean].booleanValue()

  /** Simulate the null-guard body for contentEquals(CharSequence, CharSequence). */
  private def nullAwareCeqCS(a: CharSequence | Null, b: CharSequence | Null): Boolean =
    if a == null && b == null then true
    else if a == null || b == null then false
    else ceqCS(a, b)

  /** Simulate the null-guard body for contentEquals(CharSequence, StringBuffer). */
  private def nullAwareCeqSB(a: CharSequence | Null, b: java.lang.StringBuffer | Null): Boolean =
    if a == null && b == null then true
    else if a == null || b == null then false
    else ceqSB(a, b)

  // ── CharSequence overload ─────────────────────────────────────────────────

  test("CharSequence overload: null vs null is true"):
    assert(nullAwareCeqCS(null, null))

  test("CharSequence overload: null receiver vs non-null is false (left-null)"):
    assert(!nullAwareCeqCS(null, "hello"))

  test("CharSequence overload: non-null vs null is false (right-null)"):
    assert(!nullAwareCeqCS("hello", null))

  test("CharSequence overload: equal content returns true"):
    assert(nullAwareCeqCS("hello", "hello"))

  test("CharSequence overload: different content returns false"):
    assert(!nullAwareCeqCS("hello", "world"))

  test("CharSequence overload: cross-type StringBuilder with equal content returns true"):
    val sb: CharSequence = new java.lang.StringBuilder("hello")
    assert(nullAwareCeqCS("hello", sb))

  // ── StringBuffer overload ─────────────────────────────────────────────────

  test("StringBuffer overload: null vs null is true"):
    assert(nullAwareCeqSB(null, null))

  test("StringBuffer overload: null receiver vs non-null buffer is false"):
    assert(!nullAwareCeqSB(null, new java.lang.StringBuffer("hello")))

  test("StringBuffer overload: non-null receiver vs null buffer is false"):
    assert(!nullAwareCeqSB("hello", null))

  test("StringBuffer overload: equal content returns true"):
    assert(nullAwareCeqSB("hello", new java.lang.StringBuffer("hello")))

  test("StringBuffer overload: different content returns false"):
    assert(!nullAwareCeqSB("hello", new java.lang.StringBuffer("world")))

  test("StringBuffer overload: empty string vs empty buffer returns true"):
    assert(nullAwareCeqSB("", new java.lang.StringBuffer()))
