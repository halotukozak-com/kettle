package kotlininterop

import munit.FunSuite

class SkipReasonTest extends FunSuite:

  test("TASTY-04: TastyEmissionFailed.isAvoidable == false (inherent)"):
    assertEquals(SkipReason.TastyEmissionFailed("driver pickle failed").isAvoidable, false)

  test("TASTY-04: TastyEmissionFailed.exampleName uses .take(40) like CompileTestFailure"):
    val long = "a very long detail string that exceeds forty characters by quite a lot"
    assertEquals(SkipReason.TastyEmissionFailed(long).exampleName, long.take(40))

  test("TASTY-04: TastyEmissionFailed parallels CompileTestFailure (both inherent)"):
    val a = SkipReason.CompileTestFailure("x").isAvoidable
    val b = SkipReason.TastyEmissionFailed("x").isAvoidable
    assertEquals(a, b)
    assertEquals(b, false)

  test("TASTY-04: TastyEmissionFailed is constructible + pattern-matchable (no isInstanceOf)"):
    val r: SkipReason = SkipReason.TastyEmissionFailed("d")
    val matched = r match
      case _: SkipReason.TastyEmissionFailed => true
      case _ => false
    assertEquals(matched, true)

  test("TASTY-04: existing inherent cases unchanged"):
    assertEquals(SkipReason.CompileTestFailure("x").isAvoidable, false)
    assertEquals(SkipReason.OperatorName("m").isAvoidable, false)
    assertEquals(SkipReason.NullableReceiver("m").isAvoidable, false)
    assertEquals(SkipReason.RawGeneric("kotlin/Foo").isAvoidable, false)
