package kotlininterop

import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}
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

  test("formatSkipReport counts MissingFacadeMethod under INHERENT section (Phase 33: zip/zipWithNext closed)") {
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
    assert(msg.contains("INHERENT SKIPS"), s"Expected 'INHERENT SKIPS' section, got:\n$msg")
    assert(msg.contains("MissingFacadeMethod"), s"Expected MissingFacadeMethod in report, got:\n$msg")
    val avoidableIdx = msg.indexOf("AVOIDABLE")
    val inherentIdx = msg.indexOf("INHERENT SKIPS")
    val mfmIdx = msg.indexOf("MissingFacadeMethod")
    assert(
      mfmIdx > inherentIdx,
      s"MissingFacadeMethod should be in INHERENT section after Phase 33 reclassification, got:\n$msg",
    )
  }

  test("isAvoidable returns true for avoidable categories") {
    val avoidables: List[SkipReason] = List(
      SkipReason.BoxingMismatch("detail"),
      SkipReason.ComparatorParam("method"),
      SkipReason.InlineClassMangledMethod("cls", "method"),
      SkipReason.DeprecatedOverload("method"),
      // NullableReceiver moved to inherent in Phase 31 (all 16 cases closed: 10 runtime shim + 4 UArray relay + 2 CharSequence emit)
      // OperatorName moved to inherent in Phase 29 (all 13 UArray+Arrow cases handled by WrapperGenerator relay)
      // MissingFacadeMethod moved to inherent in Phase 33 (zip/zipWithNext closed via Function2 bridge; 0 production-scope cases)
      SkipReason.MissingFacadeClass("cls", "reason"),
      // PrimitiveArrayAmbiguity moved to inherent in Phase 13-02 (DET-02: isAvoidable=false)
      // OverloadConflict moved to inherent in Phase 15-02 (structural by JVM facade shape — 100% of 28 prod cases)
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
      // DET-02: PrimitiveArrayAmbiguity is inherent (array primitive-boxing ambiguity cannot be resolved)
      // Note: DeprecatedRemoved + FacadeReplacedByOrNull are now isAvoidable=true (plan 19.1-03: emitted as @deprecated redirects)
      SkipReason.PrimitiveArrayAmbiguity("method"),
      // Phase 15-02: OverloadConflict reclassified as inherent (structural by JVM facade shape — 100% of 28 prod cases)
      SkipReason.OverloadConflict("method"),
      // Phase 29: OperatorName reclassified as inherent (all 13 UArray+Arrow cases now handled by WrapperGenerator relay)
      SkipReason.OperatorName("method"),
      // Phase 31: NullableReceiver reclassified as inherent (all 16 cases closed: 10 runtime shim + 4 UArray relay + 2 CharSequence emit)
      SkipReason.NullableReceiver("method"),
      // Phase 33: MissingFacadeMethod reclassified as inherent (zip/zipWithNext closed via Function2 bridge; 0 production-scope cases)
      SkipReason.MissingFacadeMethod("cls", "method", "reason"),
    )
    inherents.foreach: r =>
      assert(!r.isAvoidable, s"Expected isAvoidable=false for ${r.getClass.getSimpleName}")
  }

  // --- FAC-03: DeprecatedRemoved tests ---

  test("FAC-03: DeprecatedRemoved enum has correct fields") {
    val r: SkipReason.DeprecatedRemoved = SkipReason.DeprecatedRemoved(
      "kotlin/collections/ArraysKt___ArraysJvmKt",
      "max",
      "Kotlin 1.7",
      Some("maxOrNull"),
    )
    assertEquals(r.containingClass, "kotlin/collections/ArraysKt___ArraysJvmKt")
    assertEquals(r.methodName, "max")
    assertEquals(r.sinceVersion, "Kotlin 1.7")
    assertEquals(r.replacement, Some("maxOrNull"))
  }

  test("FAC-03: DeprecatedRemoved.isAvoidable returns true (plan 19.1-03: emitted as @deprecated redirect)") {
    // Plan 19.1-03: flipped from false to true — DeprecatedRemoved cases with a replacement are now emitted
    assert(SkipReason.DeprecatedRemoved("c", "m", "1.7", Some("mOrNull")).isAvoidable)
  }

  test("FAC-03: DeprecatedRemoved.exampleName shows since version and replacement hint") {
    assertEquals(
      SkipReason.DeprecatedRemoved("c", "max", "Kotlin 1.7", Some("maxOrNull")).exampleName,
      "max (Kotlin 1.7 -> maxOrNull)",
    )
    assertEquals(
      SkipReason.DeprecatedRemoved("c", "maxWithOrNull", "Kotlin 1.7", None).exampleName,
      "maxWithOrNull (Kotlin 1.7)",
    )
  }

  test("FAC-03: DeprecatedRemoved appears in AVOIDABLE section of skip report (plan 19.1-03: isAvoidable=true)") {
    // Plan 19.1-03: DeprecatedRemoved is now avoidable (emitted as @deprecated redirect). It should appear
    // in the AVOIDABLE SKIPS section when it surfaces as a skip (e.g. replacement=None edge case).
    val skips = List(
      SkipReason.DeprecatedRemoved("kotlin/collections/ArraysKt___ArraysJvmKt", "max", "Kotlin 1.7", Some("maxOrNull")),
      SkipReason.MissingFacadeMethod("kotlin/io/ByteStreamsKt", "inputStream", "inline method"),
    )
    val report = GeneratorMain.formatSkipReport(skips).getOrElse(fail("Expected non-empty report"))
    assert(report.contains("DeprecatedRemoved"), s"Report should contain DeprecatedRemoved, got:\n$report")
    val avoidableIdx = report.indexOf("AVOIDABLE SKIPS")
    val drIdx = report.indexOf("DeprecatedRemoved")
    assert(
      avoidableIdx >= 0,
      s"Report should have AVOIDABLE SKIPS section (DeprecatedRemoved is now avoidable), got:\n$report",
    )
    assert(drIdx > avoidableIdx, s"DeprecatedRemoved should appear in AVOIDABLE section, got:\n$report")
  }

  // --- FAC-02: FacadeReplacedByOrNull tests ---

  test("FAC-02: FacadeReplacedByOrNull.isAvoidable returns true (plan 19.1-03: emitted as @deprecated redirect)") {
    // Plan 19.1-03: flipped from false to true — FacadeReplacedByOrNull cases are now emitted as @deprecated redirects
    assert(SkipReason.FacadeReplacedByOrNull("c", "maxWith", "maxWithOrNull").isAvoidable)
  }

  test("FAC-02: FacadeReplacedByOrNull.exampleName shows replacement") {
    assertEquals(
      SkipReason.FacadeReplacedByOrNull("c", "maxWith", "maxWithOrNull").exampleName,
      "maxWith -> maxWithOrNull",
    )
  }

  test("FAC-02: FacadeReplacedByOrNull appears in AVOIDABLE section of skip report (plan 19.1-03: isAvoidable=true)") {
    // Plan 19.1-03: FacadeReplacedByOrNull is now avoidable (emitted as @deprecated redirect).
    val skips = List(
      SkipReason.FacadeReplacedByOrNull(
        "kotlin/collections/CollectionsKt___CollectionsJvmKt",
        "maxWith",
        "maxWithOrNull",
      ),
      SkipReason.MissingFacadeMethod("kotlin/io/ByteStreamsKt", "inputStream", "inline method"),
    )
    val report = GeneratorMain.formatSkipReport(skips).getOrElse(fail("Expected non-empty report"))
    assert(report.contains("FacadeReplacedByOrNull"), s"Report should contain FacadeReplacedByOrNull, got:\n$report")
    val avoidableIdx = report.indexOf("AVOIDABLE SKIPS")
    val frIdx = report.indexOf("FacadeReplacedByOrNull")
    assert(
      avoidableIdx >= 0,
      s"Report should have AVOIDABLE SKIPS section (FacadeReplacedByOrNull is now avoidable), got:\n$report",
    )
    assert(frIdx > avoidableIdx, s"FacadeReplacedByOrNull should appear in AVOIDABLE section, got:\n$report")
  }

  // ── DET-03: OverloadConflict + PrimitiveArrayAmbiguity in skip report ──

  // Phase 15-02: OverloadConflict reclassified as inherent (structural by JVM facade shape).
  // Updated assertions: OverloadConflict now appears in INHERENT section, not AVOIDABLE.
  test("DET-03: OverloadConflict appears in INHERENT section of skip report (reclassified Phase 15-02)") {
    val skips = List(
      SkipReason.OverloadConflict("method1"),
      SkipReason.NothingType("nothingMethod"), // also inherent, ensures INHERENT section exists
    )
    val report = GeneratorMain.formatSkipReport(skips).getOrElse(fail("Expected non-empty report"))
    assert(report.contains("OverloadConflict"), s"Report should contain OverloadConflict, got:\n$report")
    val inherentIdx = report.indexOf("INHERENT SKIPS")
    val ocIdx = report.indexOf("OverloadConflict")
    assert(inherentIdx >= 0, s"Report should have INHERENT SKIPS section, got:\n$report")
    // OverloadConflict must appear AFTER the INHERENT SKIPS heading (isAvoidable=false since Phase 15-02)
    assert(ocIdx > inherentIdx, s"OverloadConflict should appear after INHERENT SKIPS heading, got:\n$report")
    // No AVOIDABLE SKIPS section should exist when all skips are inherent
    assert(
      !report.contains("AVOIDABLE SKIPS"),
      s"No avoidable skips present; AVOIDABLE section should be absent, got:\n$report",
    )
  }

  test("DET-03: PrimitiveArrayAmbiguity appears in INHERENT section of skip report") {
    val skips = List(
      SkipReason.PrimitiveArrayAmbiguity("sortWith"),
      SkipReason.OverloadConflict("method1"), // also inherent — both appear in INHERENT section
    )
    val report = GeneratorMain.formatSkipReport(skips).getOrElse(fail("Expected non-empty report"))
    assert(report.contains("PrimitiveArrayAmbiguity"), s"Report should contain PrimitiveArrayAmbiguity, got:\n$report")
    val inherentIdx = report.indexOf("INHERENT SKIPS")
    val paIdx = report.indexOf("PrimitiveArrayAmbiguity")
    assert(inherentIdx >= 0, s"Report should have INHERENT SKIPS section, got:\n$report")
    // PrimitiveArrayAmbiguity must appear AFTER the INHERENT SKIPS heading (isAvoidable=false)
    assert(paIdx > inherentIdx, s"PrimitiveArrayAmbiguity should appear after INHERENT SKIPS heading, got:\n$report")
  }

  test("DET-03: skip report shows correct counts for OverloadConflict and PrimitiveArrayAmbiguity") {
    val skips = List(
      SkipReason.OverloadConflict("m1"),
      SkipReason.OverloadConflict("m2"),
      SkipReason.OverloadConflict("m3"),
      SkipReason.PrimitiveArrayAmbiguity("sortWith"),
      SkipReason.PrimitiveArrayAmbiguity("binarySearch"),
    )
    val report = GeneratorMain.formatSkipReport(skips).getOrElse(fail("Expected non-empty report"))
    assert(report.contains("OverloadConflict: 3"), s"Report should show OverloadConflict: 3, got:\n$report")
    assert(
      report.contains("PrimitiveArrayAmbiguity: 2"),
      s"Report should show PrimitiveArrayAmbiguity: 2, got:\n$report",
    )
  }

  test("DET-03: skip report does not mention OverloadConflict or PrimitiveArrayAmbiguity when counts are zero") {
    // Only UnboundTypeParam — no OverloadConflict, no PrimitiveArrayAmbiguity
    val skips = List(
      SkipReason.UnboundTypeParam("f1"),
      SkipReason.UnboundTypeParam("f2"),
    )
    val report = GeneratorMain.formatSkipReport(skips).getOrElse(fail("Expected non-empty report"))
    assert(
      !report.contains("OverloadConflict"),
      s"Report should NOT contain OverloadConflict when count is 0, got:\n$report",
    )
    assert(
      !report.contains("PrimitiveArrayAmbiguity"),
      s"Report should NOT contain PrimitiveArrayAmbiguity when count is 0, got:\n$report",
    )
  }
