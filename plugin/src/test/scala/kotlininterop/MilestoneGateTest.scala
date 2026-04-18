package kotlininterop

/** Milestone regression gate for v2.1 "Skip Reasons -> Zero".
 *
 * Six focused assertions that must hold on every future build:
 *   GATE-01a: total avoidable skip count < 5 (target: 0)
 *   GATE-01b: each previously-targeted avoidable category has count == 0
 *   GATE-03:  generated method count >= 1850
 *   GATE-02a: skip report headline shows Reduction >= 99%
 *   GATE-02b: skip report format preserved (two-section invariant)
 *   GATE-03b: inherent skips non-empty (pipeline sanity guard)
 *
 * If any of these fail, the offender list is printed so a future developer
 * can copy-paste the category + class/method into a gap-closure prompt.
 */
class MilestoneGateTest extends munit.FunSuite:

  /** Full pipeline replay — WrapperGenerator MUST run before CodeGenerator
   *  so that conflictingClassProxyObjects is populated for InlineClassMangledMethod classification.
   *  Duplicated from SkipReportIntegrationTest intentionally: each suite needs its own
   *  isolated pipeline replay.
   */
  private lazy val fullPipelineSkipped: List[(KotlinExtensionFunction, SkipReason)] =
    val jar = TestUtils.kotlinStdlibJar
    val scanResult = MetadataReader.scanJarFull(jar)
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    val implMethodsByClass =
      if scanResult.inlineClasses.nonEmpty then
        scanResult.functions
          .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
          .groupBy(_.containingClass)
      else Map.empty[String, List[KotlinExtensionFunction]]
    WrapperGenerator.generate(scanResult.inlineClasses, implMethodsByClass)
    CodeGenerator.generateFilesFull(scanResult.functions, scanResult.properties, scanResult.topLevelFunctions)
    CodeGenerator.lastSkippedMethods

  /** Generated file map — separate lazy val so Test 3 re-uses results without re-running the pipeline. */
  private lazy val pipelineFiles: Map[String, String] =
    val jar = TestUtils.kotlinStdlibJar
    val scanResult = MetadataReader.scanJarFull(jar)
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    val implMethodsByClass =
      if scanResult.inlineClasses.nonEmpty then
        scanResult.functions
          .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
          .groupBy(_.containingClass)
      else Map.empty[String, List[KotlinExtensionFunction]]
    WrapperGenerator.generate(scanResult.inlineClasses, implMethodsByClass)
    CodeGenerator.generateFilesFull(scanResult.functions, scanResult.properties, scanResult.topLevelFunctions)

  test("GATE-01a: total avoidable skip count across kotlin-stdlib pipeline is < 5 (target: 0)") {
    val (avoidable, _) = fullPipelineSkipped.partition(_._2.isAvoidable)
    val offenders = avoidable.map: (fn, r) =>
      s"  ${r.getClass.getSimpleName.stripSuffix("$")}: ${fn.containingClass}/${fn.name}"
    assert(
      avoidable.size < 5,
      s"v2.1 gate: expected < 5 avoidable skips across kotlin-stdlib, got ${avoidable.size}.\nOffenders:\n${offenders.mkString("\n")}",
    )
  }

  test("GATE-01b: each previously-targeted avoidable category has count == 0") {
    val (avoidable, _) = fullPipelineSkipped.partition(_._2.isAvoidable)

    def offendersOf(category: String, skips: List[(KotlinExtensionFunction, SkipReason)]): String =
      skips.map: (fn, _) =>
        s"    ${fn.containingClass}/${fn.name}"
      .mkString("\n")

    val deprecatedOverload = avoidable.filter(_._2.isInstanceOf[SkipReason.DeprecatedOverload])
    assertEquals(
      deprecatedOverload.size, 0,
      s"Expected 0 DeprecatedOverload avoidable skips after Phase 11, got ${deprecatedOverload.size}. Offenders:\n${offendersOf("DeprecatedOverload", deprecatedOverload)}",
    )

    val nullableReceiver = avoidable.filter(_._2.isInstanceOf[SkipReason.NullableReceiver])
    assertEquals(
      nullableReceiver.size, 0,
      s"Expected 0 NullableReceiver avoidable skips after Phase 11, got ${nullableReceiver.size}. Offenders:\n${offendersOf("NullableReceiver", nullableReceiver)}",
    )

    val operatorName = avoidable.filter(_._2.isInstanceOf[SkipReason.OperatorName])
    assertEquals(
      operatorName.size, 0,
      s"Expected 0 OperatorName avoidable skips after Phase 11, got ${operatorName.size}. Offenders:\n${offendersOf("OperatorName", operatorName)}",
    )

    val boxingMismatch = avoidable.filter(_._2.isInstanceOf[SkipReason.BoxingMismatch])
    assertEquals(
      boxingMismatch.size, 0,
      s"Expected 0 BoxingMismatch avoidable skips after Phase 12, got ${boxingMismatch.size}. Offenders:\n${offendersOf("BoxingMismatch", boxingMismatch)}",
    )

    val comparatorParam = avoidable.filter(_._2.isInstanceOf[SkipReason.ComparatorParam])
    assertEquals(
      comparatorParam.size, 0,
      s"Expected 0 ComparatorParam avoidable skips after Phase 12, got ${comparatorParam.size}. Offenders:\n${offendersOf("ComparatorParam", comparatorParam)}",
    )

    val inlineClassMangled = avoidable.filter(_._2.isInstanceOf[SkipReason.InlineClassMangledMethod])
    assertEquals(
      inlineClassMangled.size, 0,
      s"Expected 0 InlineClassMangledMethod avoidable skips after Phase 14, got ${inlineClassMangled.size}. Offenders:\n${offendersOf("InlineClassMangledMethod", inlineClassMangled)}",
    )

    // Phase 13 target: < 5 (not strict 0) for facade-related avoidable skips
    val missingFacadeMethod = avoidable.filter(_._2.isInstanceOf[SkipReason.MissingFacadeMethod])
    assert(
      missingFacadeMethod.size < 5,
      s"Expected < 5 avoidable MissingFacadeMethod skips after Phase 13, got ${missingFacadeMethod.size}. Offenders:\n${offendersOf("MissingFacadeMethod", missingFacadeMethod)}",
    )

    val missingFacadeClass = avoidable.filter(_._2.isInstanceOf[SkipReason.MissingFacadeClass])
    assert(
      missingFacadeClass.size < 5,
      s"Expected < 5 avoidable MissingFacadeClass skips after Phase 13, got ${missingFacadeClass.size}. Offenders:\n${offendersOf("MissingFacadeClass", missingFacadeClass)}",
    )
  }

  test("GATE-03: generated method count across pipeline is >= 1850") {
    val totalDefs = pipelineFiles.values.map: content =>
      "\\bdef\\s+[A-Za-z_`]".r.findAllIn(content).size
    .sum
    assert(
      totalDefs >= 1850,
      s"v2.1 gate: expected >= 1850 generated extension defs, got $totalDefs. " +
        s"This indicates a method-count regression. File count: ${pipelineFiles.size}.",
    )
  }

  test("GATE-02a: skip report headline shows Reduction >= 99% vs V2_0_BASELINE = 496") {
    val report = GeneratorMain.formatSkipReport(fullPipelineSkipped.map(_._2))
      .getOrElse(fail("Expected non-empty skip report from kotlin-stdlib pipeline"))
    assert(
      report.contains("Baseline (v2.0): 496"),
      s"Skip report must show 'Baseline (v2.0): 496'. Got:\n$report",
    )
    val reductionMatch = "Reduction: (\\d+)%".r.findFirstMatchIn(report)
    val reduction = reductionMatch.map(m => Option(m.group(1)).getOrElse("0").toInt)
      .getOrElse(fail(s"Could not extract Reduction: N% from report:\n$report"))
    assert(
      reduction >= 99,
      s"Expected Reduction >= 99% (tolerance for <= 5 residual avoidable skips), got $reduction%. Report:\n$report",
    )
  }

  test("GATE-02b: skip report AVOIDABLE section is absent or near-empty (two-section format preserved)") {
    val (avoidable, _) = fullPipelineSkipped.partition(_._2.isAvoidable)
    val report = GeneratorMain.formatSkipReport(fullPipelineSkipped.map(_._2))
      .getOrElse(fail("Expected non-empty skip report"))
    if avoidable.isEmpty then
      assert(
        !report.contains("AVOIDABLE SKIPS"),
        s"When avoidable skips are empty, AVOIDABLE SKIPS section should be absent. Got:\n$report",
      )
    else
      assert(
        report.contains("AVOIDABLE SKIPS"),
        s"When avoidable skips are non-empty, AVOIDABLE SKIPS section must be present. Got:\n$report",
      )
    assert(
      report.contains("INHERENT SKIPS"),
      s"INHERENT SKIPS section must always be present (real stdlib has inherent skips). Got:\n$report",
    )
  }

  test("GATE-03b: inherent skips are non-empty (pipeline actually ran against real stdlib)") {
    val (_, inherent) = fullPipelineSkipped.partition(_._2.isAvoidable)
    assert(
      inherent.nonEmpty,
      s"Expected non-empty inherent skips from kotlin-stdlib pipeline. " +
        s"If 0 skips total, pipeline did not run or jar is missing. Total skips: ${fullPipelineSkipped.size}.",
    )
  }
