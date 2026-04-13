package kotlininterop

import munit.FunSuite

class SkipReportTest extends FunSuite:

  test("formatSkipReport returns None for empty skip list") {
    assertEquals(GeneratorMain.formatSkipReport(Nil), None)
  }

  test("formatSkipReport produces two-section output with AVOIDABLE and INHERENT sections") {
    val skips = List(
      SkipReason.InlineClassMangledMethod("kotlin/UInt", "plus-LRDsOJo"),
      SkipReason.InlineClassMangledMethod("kotlin/UInt", "minus-LRDsOJo"),
      SkipReason.UnboundTypeParam("f1"),
      SkipReason.UnboundTypeParam("f2"),
      SkipReason.UnboundTypeParam("f3"),
    )
    val result = GeneratorMain.formatSkipReport(skips)
    assert(result.isDefined, "Expected a report for non-empty skips")
    val msg = result.get
    assert(msg.contains("AVOIDABLE SKIPS"), s"Expected 'AVOIDABLE SKIPS' section, got:\n$msg")
    assert(msg.contains("INHERENT SKIPS"), s"Expected 'INHERENT SKIPS' section, got:\n$msg")
    assert(msg.contains("examples:"), s"Expected 'examples:' per category, got:\n$msg")
    assert(msg.contains("Baseline (v2.0): 496"), s"Expected 'Baseline (v2.0): 496' headline, got:\n$msg")
  }

  test("formatSkipReport includes CompileTestFailure under INHERENT section") {
    val skips = List(
      SkipReason.CompileTestFailure("error: type mismatch"),
      SkipReason.CompileTestFailure("error: not found"),
    )
    val result = GeneratorMain.formatSkipReport(skips)
    assert(result.isDefined, "Expected a report for non-empty skips")
    val msg = result.get
    assert(msg.contains("INHERENT SKIPS"), s"Expected 'INHERENT SKIPS' section, got:\n$msg")
    assert(msg.contains("CompileTestFailure"), s"Expected CompileTestFailure in report, got:\n$msg")
    // Should NOT be in AVOIDABLE section
    val avoidableIdx = msg.indexOf("AVOIDABLE")
    val inherentIdx = msg.indexOf("INHERENT")
    val ctfIdx = msg.indexOf("CompileTestFailure")
    // If AVOIDABLE section exists, CompileTestFailure must appear AFTER the inherent section start
    if avoidableIdx >= 0 then
      assert(ctfIdx > inherentIdx, s"CompileTestFailure should be in INHERENT section, got:\n$msg")
  }

  test("formatSkipReport counts MissingFacadeMethod under AVOIDABLE section") {
    val skips = List(
      SkipReason.MissingFacadeMethod(
        "kotlin/io/ByteStreamsKt",
        "inputStream",
        "inline but ByteStreamsKt facade has no inputStream static",
      ),
      SkipReason.MissingFacadeMethod(
        "kotlin/text/StringsKt___StringsKt",
        "zip",
        "metadata exposes 1-param version but JVM method requires Function2 arg",
      ),
    )
    val result = GeneratorMain.formatSkipReport(skips)
    assert(result.isDefined, "Expected a report for non-empty skips")
    val msg = result.get
    assert(msg.contains("AVOIDABLE SKIPS"), s"Expected 'AVOIDABLE SKIPS' section, got:\n$msg")
    assert(msg.contains("MissingFacadeMethod"), s"Expected MissingFacadeMethod in report, got:\n$msg")
    // MissingFacadeMethod should appear before INHERENT section (or there's no inherent section)
    val avoidableIdx = msg.indexOf("AVOIDABLE")
    val inherentIdx = msg.indexOf("INHERENT SKIPS")
    val mfmIdx = msg.indexOf("MissingFacadeMethod")
    assert(mfmIdx > avoidableIdx, s"MissingFacadeMethod should be in AVOIDABLE section, got:\n$msg")
    if inherentIdx >= 0 then
      assert(mfmIdx < inherentIdx, s"MissingFacadeMethod should appear before INHERENT section, got:\n$msg")
  }

  test("isAvoidable returns true for avoidable categories") {
    val avoidables: List[SkipReason] = List(
      SkipReason.BoxingMismatch("detail"),
      SkipReason.ComparatorParam("method"),
      SkipReason.InlineClassMangledMethod("cls", "method"),
      SkipReason.DeprecatedOverload("method"),
      SkipReason.NullableReceiver("method"),
      SkipReason.OperatorName("method"),
      SkipReason.MissingFacadeMethod("cls", "method", "reason"),
      SkipReason.MissingFacadeClass("cls", "reason"),
      SkipReason.PrimitiveArrayAmbiguity("method"),
      SkipReason.OverloadConflict("method"),
    )
    avoidables.foreach: r =>
      assert(r.isAvoidable, s"Expected isAvoidable=true for ${r.getClass.getSimpleName}")
  }

  test("isAvoidable returns false for inherent categories") {
    val inherents: List[SkipReason] = List(
      SkipReason.RawGeneric("cls"),
      SkipReason.NothingType("method"),
      SkipReason.ObjectMethod("method"),
      SkipReason.LambdaInnerClass("cls"),
      SkipReason.UnboundTypeParam("method"),
      SkipReason.InternalOrUnsupported("detail"),
      SkipReason.CompileTestFailure("detail"),
      SkipReason.WrapperCompileFailed("cls", "detail"),
      SkipReason.ScalaBuiltinShadow("cls", "method"),
    )
    inherents.foreach: r =>
      assert(!r.isAvoidable, s"Expected isAvoidable=false for ${r.getClass.getSimpleName}")
  }
