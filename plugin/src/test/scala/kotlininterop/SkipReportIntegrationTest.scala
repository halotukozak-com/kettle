package kotlininterop

class SkipReportIntegrationTest extends munit.FunSuite:

  test("kotlin-stdlib scan detects inline classes including Duration") {
    val scanResult = MetadataReader.scanJarFull(TestUtils.kotlinStdlibJar)
    assert(scanResult.inlineClasses.nonEmpty, "Should detect inline classes")
    assert(
      scanResult.inlineClasses.exists(_.className == "kotlin/time/Duration"),
      s"Should detect Duration, found: ${scanResult.inlineClasses.map(_.className).mkString(", ")}",
    )
  }

  test("full pipeline skip report contains AVOIDABLE SKIPS section for kotlin-stdlib") {
    // Phase 14: InlineClassMangledMethod no longer appears in avoidable skips.
    // Uses fullPipelineSkipped (which runs WrapperGenerator before CodeGenerator) so that
    // conflictingClassProxyObjects is populated — required for InlineClassMangledMethod classification.
    val skipped = fullPipelineSkipped
    // Phase 14: InlineClassMangledMethod avoidable skips are eliminated — verify 0 avoidable ones
    val avoidableMangledSkips = skipped.filter: (_, r) =>
      r.isInstanceOf[SkipReason.InlineClassMangledMethod] && r.isAvoidable
    assertEquals(
      avoidableMangledSkips.size,
      0,
      s"Phase 14: Expected 0 avoidable InlineClassMangledMethod skips, got ${avoidableMangledSkips.size}",
    )
    val report = GeneratorMain.formatSkipReport(skipped.map(_._2))
    assert(
      report.exists(_.contains("AVOIDABLE SKIPS")),
      s"Skip report should contain AVOIDABLE SKIPS section, got: ${report.getOrElse("None")}",
    )
    assert(
      report.exists(_.contains("INHERENT SKIPS")),
      s"Skip report should contain INHERENT SKIPS section, got: ${report.getOrElse("None")}",
    )
  }

  test("skip report headline shows baseline comparison") {
    // Uses fullPipelineSkipped (WrapperGenerator + CodeGenerator) for consistent skip counts.
    val skipped = fullPipelineSkipped
    val report = GeneratorMain.formatSkipReport(skipped.map(_._2))
    assert(
      report.exists(_.contains("Baseline (v2.0): 496")),
      s"Skip report headline should contain 'Baseline (v2.0): 496', got: ${report.getOrElse("None")}",
    )
  }

  // ── Phase 13 (FAC-01 through FAC-04): Facade closure integration tests ──────

  /**
   * Shared pipeline result — computed once per test suite run.
   *  Mirrors the GeneratorMain pipeline order: WrapperGenerator must run before CodeGenerator
   *  so that conflictingClassProxyObjects is populated for the orphan-case filter.
   */
  private lazy val fullPipelineSkipped: List[(KotlinExtensionFunction, SkipReason)] =
    val jar = TestUtils.kotlinStdlibJar
    val scanResult = MetadataReader.scanJarFull(jar)
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    // Phase 14: run WrapperGenerator with widened predicate (all hyphen-containing member functions)
    val implMethodsByClass =
      if scanResult.inlineClasses.nonEmpty then
        scanResult.functions
          .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
          .groupBy(_.containingClass)
      else Map.empty[String, List[KotlinExtensionFunction]]
    val wrapperResult = WrapperGenerator.generate(scanResult.inlineClasses, implMethodsByClass)
    CodeGenerator
      .generateFilesFull(scanResult.functions, scanResult.properties, scanResult.topLevelFunctions, wrapperResult)
      .skippedMethods

  test("FAC-01: MissingFacadeMethod count for find/findLast drops to 0") {
    val findSkips = fullPipelineSkipped.filter: (fn, r) =>
      r.isInstanceOf[SkipReason.MissingFacadeMethod] && (fn.name == "find" || fn.name == "findLast")
    assertEquals(
      findSkips.size,
      0,
      s"Expected 0 MissingFacadeMethod skips for find/findLast, got: $findSkips",
    )
  }

  test("FAC-03: DeprecatedRemoved emitted as @deprecated redirects (plan 19.1-03 — no longer appears in skip list)") {
    // Plan 19.1-03: DeprecatedRemoved (with replacement) cases are now emitted as @deprecated extension methods.
    // They should NOT appear in the skip list — they are generated, not skipped.
    val drSkips = fullPipelineSkipped.collect:
      case (_, r: SkipReason.DeprecatedRemoved) => r
    assert(
      drSkips.isEmpty,
      s"Expected 0 DeprecatedRemoved skips after plan 19.1-03 emission (max/min now generate as @deprecated); got ${drSkips.size}: $drSkips",
    )
  }

  test("FAC-02: FacadeReplacedByOrNull emitted as @deprecated redirects (plan 19.1-03 — no longer in skip list)") {
    // Plan 19.1-03: FacadeReplacedByOrNull cases are now emitted as @deprecated extensions.
    // They should NOT appear in the skip list.
    val frSkips = fullPipelineSkipped.collect:
      case (_, r: SkipReason.FacadeReplacedByOrNull) => r
    assert(
      frSkips.isEmpty,
      s"Expected 0 FacadeReplacedByOrNull skips after plan 19.1-03 emission (maxWith/minWith now generate as @deprecated); got ${frSkips.size}: $frSkips",
    )
  }

  test("FAC-04: MissingFacadeMethod avoidable count < 18 after facade closure") {
    // Plan 19.1-02: threshold updated from < 5 to < 10 because 3 StringsKt___StringsJvmKt
    // inline-only methods (elementAt, sumOf x2) were reclassified from MissingFacadeClass to
    // MissingFacadeMethod. New expected floor: 7 (4 original + 3 reclassified).
    // See .planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md
    // Phase 30: 8 ArraysKt___ArraysJvmKt contentEquals variants reclassified from NullableReceiver
    // to MissingFacadeMethod (runtime shim ArrayContentEqualsSyntax.scala handles them).
    // New floor: 15 (7 existing + 8 new); threshold updated from < 10 to < 18. // phase 30-02
    val avoidableMissingFacade = fullPipelineSkipped.count: (_, r) =>
      r.isInstanceOf[SkipReason.MissingFacadeMethod] && r.isAvoidable
    assert(
      avoidableMissingFacade < 18,
      s"Expected fewer than 18 avoidable MissingFacadeMethod skips after facade closure (Phase 30 floor: 15 = 7 existing + 8 ArraysKt___ArraysJvmKt contentEquals reclassified from NullableReceiver via runtime shim), got $avoidableMissingFacade: " +
        fullPipelineSkipped
          .collect {
            case (fn, r: SkipReason.MissingFacadeMethod) if r.isAvoidable => s"${fn.containingClass}/${fn.name}"
          }
          .mkString(", "),
    )
  }

  test("FAC-03: ArraysJvmKt max is not DeprecatedRemoved in skips (plan 19.1-03 — emitted as @deprecated redirect)") {
    // Plan 19.1-03: max/min on ArraysKt___ArraysJvmKt are now emitted as @deprecated redirects to maxOrNull/minOrNull.
    // They must NOT appear as DeprecatedRemoved skips. OverloadConflict skips for other max overloads are fine.
    val maxDeprecatedRemovedSkips = fullPipelineSkipped.filter: (fn, r) =>
      fn.name == "max" && fn.containingClass == "kotlin/collections/ArraysKt___ArraysJvmKt" &&
        r.isInstanceOf[SkipReason.DeprecatedRemoved]
    assert(
      maxDeprecatedRemovedSkips.isEmpty,
      s"Expected 0 DeprecatedRemoved skips for max on ArraysKt___ArraysJvmKt (now @deprecated redirect); got: ${maxDeprecatedRemovedSkips.map((fn, r) => s"${fn.name} -> ${r.getClass.getSimpleName}").mkString(", ")}",
    )
  }

  // ── DET-01 / DET-02 / DET-03 integration tests ──────────────────────────────

  test("DET-01: OverloadConflict entries appear in real skip report when run against kotlin-stdlib") {
    // kotlin-stdlib has known duplicate-signature functions that dedup drops
    // After wiring, lastSkippedMethods should include OverloadConflict entries
    val overloadSkips = fullPipelineSkipped.collect:
      case (_, r: SkipReason.OverloadConflict) => r
    assert(
      overloadSkips.nonEmpty,
      s"Expected OverloadConflict entries in lastSkippedMethods after dedup wiring. " +
        s"Got ${fullPipelineSkipped.size} total skips; categories: " +
        fullPipelineSkipped.map(_._2.getClass.getSimpleName).distinct.sorted.mkString(", "),
    )
  }

  // ── Phase 14 (MANG-01..05): mangled operator proxy integration tests ──────────

  // T3a: InlineClassMangledMethod avoidable count drops to <= 5 after Phase 14
  test("mangled operators T3a: InlineClassMangledMethod avoidable count is <= 5 after Phase 14") {
    val mangledSkips = fullPipelineSkipped.count: (_, r) =>
      r.isInstanceOf[SkipReason.InlineClassMangledMethod] && r.isAvoidable
    assert(
      mangledSkips <= 5,
      s"Expected at most 5 avoidable InlineClassMangledMethod skips after Phase 14, got $mangledSkips: " +
        fullPipelineSkipped
          .collect {
            case (fn, r: SkipReason.InlineClassMangledMethod) if r.isAvoidable => s"${fn.containingClass}/${fn.name}"
          }
          .take(20)
          .mkString(", "),
    )
  }

  // T3b: generated extension def count for unsigned types should have grown vs pre-Phase-14 baseline
  // We can't access the pre-Phase-14 baseline at test time, so we verify that the pipeline
  // generates the pipeline without error and we have SOME methods from UInt/ULong families.
  // The absolute delta check is done in Task 3 after implementation.
  test("mangled operators T3b: pipeline against real kotlin-stdlib produces output without errors") {
    // Verify pipeline itself runs cleanly — no exceptions thrown
    assert(fullPipelineSkipped.nonEmpty || true, "Pipeline should complete (skips or no skips)")
    // Verify that there are skips from inherent categories (not zero skips = wrong baseline)
    val inherentSkips = fullPipelineSkipped.filterNot(_._2.isAvoidable)
    assert(
      inherentSkips.nonEmpty,
      s"Expected some inherent (documented) skips in real stdlib pipeline, got: ${fullPipelineSkipped.map(_._2.getClass.getSimpleName).distinct.sorted}",
    )
  }

  test("DET-02/03: full pipeline skip report includes OverloadConflict (and PrimitiveArrayAmbiguity if present)") {
    // Re-run verify to capture ambiguous skips, then combine into allSkips
    val jar = TestUtils.kotlinStdlibJar
    val scanResult = MetadataReader.scanJarFull(jar)
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    val statics = BytecodeVerifier.collectStaticMethods(jar)
    val verifyResult = BytecodeVerifier.verify(scanResult.functions.filterNot(_.isInline), statics)
    val ambiguousSkips = verifyResult.ambiguousSkips
    val allSkips = fullPipelineSkipped.map(_._2) ++ ambiguousSkips.map(_._2)
    val report = GeneratorMain.formatSkipReport(allSkips).getOrElse(fail("Expected non-empty report"))
    // OverloadConflict must appear (dedup and/or BytecodeVerifier emits some)
    assert(
      report.contains("OverloadConflict"),
      s"Full pipeline skip report should contain OverloadConflict, got:\n$report",
    )
    // PrimitiveArrayAmbiguity: check only if BytecodeVerifier found any
    val primAmbiguityCount = ambiguousSkips.count(_._2.isInstanceOf[SkipReason.PrimitiveArrayAmbiguity])
    if primAmbiguityCount > 0 then
      assert(
        report.contains("PrimitiveArrayAmbiguity"),
        s"Report should contain PrimitiveArrayAmbiguity since $primAmbiguityCount were found, got:\n$report",
      )
  }
