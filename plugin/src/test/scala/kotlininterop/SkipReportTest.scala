package kotlininterop

import munit.FunSuite

class SkipReportTest extends FunSuite:

  test("formatSkipReport returns None for empty skip list") {
    assertEquals(GeneratorMain.formatSkipReport(Nil), None)
  }

  test("formatSkipReport counts and sorts categories correctly") {
    val skips = List(
      SkipReason.UnboundTypeParam("f1"),
      SkipReason.UnboundTypeParam("f2"),
      SkipReason.UnboundTypeParam("f3"),
      SkipReason.DeprecatedOverload("g1"),
      SkipReason.DeprecatedOverload("g2"),
    )
    val result = GeneratorMain.formatSkipReport(skips)
    assert(result.isDefined, "Expected a report for non-empty skips")
    val msg = result.get
    assert(msg.startsWith("Skipped 5 methods:"), s"Expected 'Skipped 5 methods:' prefix, got: $msg")
    assert(msg.contains("UnboundTypeParam: 3"), s"Expected 'UnboundTypeParam: 3', got: $msg")
    assert(msg.contains("DeprecatedOverload: 2"), s"Expected 'DeprecatedOverload: 2', got: $msg")
    // Higher count should come first
    val utpIdx = msg.indexOf("UnboundTypeParam")
    val depIdx = msg.indexOf("DeprecatedOverload")
    assert(utpIdx < depIdx, s"UnboundTypeParam (count 3) should appear before DeprecatedOverload (count 2)")
  }

  test("formatSkipReport includes CompileTestFailure in category counts") {
    val skips = List(
      SkipReason.UnboundTypeParam("f1"),
      SkipReason.CompileTestFailure("error: type mismatch"),
      SkipReason.CompileTestFailure("error: not found"),
      SkipReason.DeprecatedOverload("g1"),
    )
    val result = GeneratorMain.formatSkipReport(skips)
    assert(result.isDefined, "Expected a report for non-empty skips")
    val msg = result.get
    assert(msg.startsWith("Skipped 4 methods:"), s"Expected 'Skipped 4 methods:' prefix, got: $msg")
    assert(msg.contains("CompileTestFailure: 2"), s"Expected 'CompileTestFailure: 2', got: $msg")
    assert(msg.contains("UnboundTypeParam: 1"), s"Expected 'UnboundTypeParam: 1', got: $msg")
    assert(msg.contains("DeprecatedOverload: 1"), s"Expected 'DeprecatedOverload: 1', got: $msg")
  }

  test("formatSkipReport counts MissingFacadeMethod and MissingFacadeClass entries") {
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
      SkipReason.MissingFacadeClass(
        "kotlin/text/StringsKt__StringsJvmKt",
        "JVM-only class; static methods not exposed as extension function delegates",
      ),
      SkipReason.UnboundTypeParam("f1"),
    )
    val result = GeneratorMain.formatSkipReport(skips)
    assert(result.isDefined, "Expected a report for non-empty skips")
    val msg = result.get
    assert(msg.startsWith("Skipped 4 methods:"), s"Expected 'Skipped 4 methods:' prefix, got: $msg")
    assert(msg.contains("MissingFacadeMethod: 2"), s"Expected 'MissingFacadeMethod: 2', got: $msg")
    assert(msg.contains("MissingFacadeClass: 1"), s"Expected 'MissingFacadeClass: 1', got: $msg")
    assert(msg.contains("UnboundTypeParam: 1"), s"Expected 'UnboundTypeParam: 1', got: $msg")
  }
