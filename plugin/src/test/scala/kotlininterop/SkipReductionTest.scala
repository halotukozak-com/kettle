package kotlininterop

/**
 * Plan 19.1-04: long-lived regression guard for phase 19.1 deliverables (SKIP-07 + SKIP-08).
 *
 * Asserts, across the 4-jar pipeline:
 *   - DeprecatedRemoved emission: @deprecated redirects visible in generated collections source.
 *   - FacadeReplacedByOrNull emission: @deprecated redirects visible in generated collections source.
 *   - Avoidable skip count is at the post-phase minimum from SKIP-INVESTIGATION.md.
 *   - Generated method count >= 1950 (GATE-05 / v2.2 target).
 *   - OverloadConflict classified as inherent (no regression of Phase 15-02 decision).
 *   - DeprecatedRemoved + FacadeReplacedByOrNull offender list is empty (both categories emitted).
 *
 * Threshold derivation (see SKIP-INVESTIGATION.md "Expected post-fix avoidable count"):
 *   - Pre-phase-19.1 avoidable: 41 (4-jar baseline measured in 19.1-01 diagnostic)
 *   - Post-19.1-02: 36 (5 MissingFacadeClass cases now generate; 3 reclassified to MissingFacadeMethod)
 *   - Post-19.1-03: still 36 (DeprecatedRemoved/FacadeReplacedByOrNull now emitted, not avoidable-skipped)
 *   - Remaining floor: NullableReceiver(16) + OperatorName(13) + MissingFacadeMethod(7) = 36
 *   - PostPhaseAvoidableThreshold = 36 + 5 = 41 (5 tolerance for NullableReceiver/deferred-v3 order variance)
 */
class SkipReductionTest extends munit.FunSuite:

  private lazy val (
    fullPipelineSkipped: List[(KotlinExtensionFunction, SkipReason)],
    pipelineFiles: Map[String, String],
  ) =
    val jars = List(
      TestUtils.kotlinStdlibJar,
      TestUtils.arrowCoreJar,
      TestUtils.kotlinxDatetimeJar,
      TestUtils.kotlinxIoCoreJar,
    )
    val scanResult = jars
      .map(MetadataReader.scanJarFull)
      .foldLeft(ScanResult.empty): (acc, r) =>
        acc.merge(r)
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    val implMethodsByClass =
      if scanResult.inlineClasses.nonEmpty then
        scanResult.functions
          .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
          .groupBy(_.containingClass)
      else Map.empty[String, List[KotlinExtensionFunction]]
    val wrapperResult = WrapperGenerator.generate(scanResult.inlineClasses, implMethodsByClass)
    val genResult = CodeGenerator.generateFilesFull(
      scanResult.functions,
      scanResult.properties,
      scanResult.topLevelFunctions,
      wrapperResult,
    )
    (genResult.skippedMethods, genResult.files)

  private def allGeneratedSource: String = pipelineFiles.values.mkString("\n\n")

  // SKIP-07: emission presence — DeprecatedRemoved redirects

  test("SKIP-07a: @deprecated DeprecatedRemoved redirects present in generated source (Kotlin 1.7 removal message)"):
    val src = allGeneratedSource
    // @deprecated annotations from DeprecatedRemoved emission carry "Kotlin 1.7" in the message
    val hasDeprecatedKotlin17 = src.contains("@deprecated") && src.contains("Kotlin 1.7")
    assert(hasDeprecatedKotlin17, s"expected @deprecated methods with 'Kotlin 1.7' message from DeprecatedRemoved emission; preview:\n${src.take(1200)}")

  test("SKIP-07b: @deprecated FacadeReplacedByOrNull redirects present in generated source (Replaced by message)"):
    val src = allGeneratedSource
    // @deprecated annotations from FacadeReplacedByOrNull emission carry "Replaced by" in the message
    val hasReplacedBy = src.contains("@deprecated") && src.contains("Replaced by")
    assert(hasReplacedBy, s"expected @deprecated methods with 'Replaced by' message from FacadeReplacedByOrNull emission; preview:\n${src.take(1200)}")

  test("SKIP-07c: specific emission — max redirect present with self.maxOrNull dispatch"):
    val src = allGeneratedSource
    val hasMaxRedirect =
      src.contains("@deprecated") && "def max\\b".r.findFirstIn(src).isDefined &&
        "self\\.maxOrNull".r.findFirstIn(src).isDefined
    assert(hasMaxRedirect, s"expected @deprecated def max dispatching to self.maxOrNull; preview:\n${src.take(1200)}")

  test("SKIP-07d: specific emission — maxWith redirect present with self.maxWithOrNull dispatch"):
    val src = allGeneratedSource
    val hasMaxWithRedirect =
      src.contains("@deprecated") && "def maxWith\\b".r.findFirstIn(src).isDefined &&
        "self\\.maxWithOrNull".r.findFirstIn(src).isDefined
    assert(
      hasMaxWithRedirect,
      s"expected @deprecated def maxWith dispatching to self.maxWithOrNull; preview:\n${src.take(1200)}",
    )

  // SKIP-07e: zero DeprecatedRemoved offenders in skip list (all emitted)
  test("SKIP-07e: DeprecatedRemoved offenders in skip list == 0 (all converted to @deprecated emissions)"):
    val removed = fullPipelineSkipped.filter(_._2.isInstanceOf[SkipReason.DeprecatedRemoved])
    assert(
      removed.isEmpty,
      s"expected 0 DeprecatedRemoved offenders post-emission (plan 19.1-03 closed this); got ${removed.size}:\n${removed.take(10).mkString("\n")}",
    )

  test("SKIP-07f: FacadeReplacedByOrNull offenders in skip list == 0 (all converted to @deprecated emissions)"):
    val replaced = fullPipelineSkipped.filter(_._2.isInstanceOf[SkipReason.FacadeReplacedByOrNull])
    assert(
      replaced.isEmpty,
      s"expected 0 FacadeReplacedByOrNull offenders post-emission (plan 19.1-03 closed this); got ${replaced.size}:\n${replaced.take(10).mkString("\n")}",
    )

  // SKIP-08: avoidable count at honest floor

  // PostPhaseAvoidableThreshold = 12 + 5 tolerance (Phase 32 close-out)
  //   12 = post-Phase-32 floor (NullableReceiver:0 + OperatorName:0 + MissingFacadeMethod:12)
  //   +5 = deferred-v3 test-order variance buffer (see SKIP-INVESTIGATION.md)
  // Phase 32 closed all 5 inline-body cases (DECOMP-01..05):
  //   inputStream 0-arg + 3-arg → InlineDecompiler Constructor pattern (Plan 32-01)
  //   elementAt → InlineDecompiler Delegation pattern (Plan 32-01)
  //   sumOf BigDecimal + BigInteger → verifiedHandTemplate + buildMethodDef branch (Plan 32-02)
  // MissingFacadeMethod floor drops from 17 to 12 (5-case removal); Phase 33 Function2 bridge target: 2.
  // MilestoneGateTest GATE-01a kept in sync (also at <= 17).
  private val PostPhaseAvoidableThreshold: Int = 17

  test("SKIP-08a: total avoidable skip count is at the post-phase floor (plan 19.1 gate)"):
    val (avoidable, _) = fullPipelineSkipped.partition(_._2.isAvoidable)
    assert(
      avoidable.size <= PostPhaseAvoidableThreshold,
      s"Phase 32 gate: expected <= $PostPhaseAvoidableThreshold avoidable skips (post-Phase-32 floor 12 + 5 tolerance; see 32-03-SUMMARY.md); got ${avoidable.size}. " +
        s"Offenders:\n${avoidable.map((fn, r) => s"  ${r.getClass.getSimpleName.stripSuffix("$")}: ${fn.containingClass}/${fn.name}").mkString("\n")}",
    )

  test("SKIP-08b: MissingFacadeClass avoidable count == 0 (SKIP-01 satisfied in plan 19.1-02)"):
    val (avoidable, _) = fullPipelineSkipped.partition(_._2.isAvoidable)
    val missingFacadeClass = avoidable.filter(_._2.isInstanceOf[SkipReason.MissingFacadeClass])
    assertEquals(
      missingFacadeClass.size,
      0,
      s"expected 0 MissingFacadeClass avoidable skips (SKIP-01: StringsKt___StringsJvmKt entry removed in plan 19.1-02); got ${missingFacadeClass.size}:\n${missingFacadeClass.take(10).mkString("\n")}",
    )

  test("SKIP-08c: OverloadConflict remains inherent (DO-NOT-REOPEN guard from Phase 15-02)"):
    // Regression guard for Phase 15-02 decision. If this fires, someone touched the OverloadConflict arm.
    val avoidableOverload = fullPipelineSkipped.filter: (_, r) =>
      r.isInstanceOf[SkipReason.OverloadConflict] && r.isAvoidable
    assertEquals(
      avoidableOverload.size,
      0,
      s"OverloadConflict must stay inherent (Phase 15-02 decision; all 28 cases are JVM-structural); got ${avoidableOverload.size} avoidable cases",
    )

  // GATE-05: method count regression guard
  test("SKIP-08d: generated method count >= 1950 (v2.2 target from ROADMAP GATE-05)"):
    val totalDefs = pipelineFiles.values
      .map: content =>
        "\\bdef\\s+[A-Za-z_`]".r.findAllIn(content).size
      .sum
    assert(
      totalDefs >= 1950,
      s"phase 19.1 gate: expected >= 1950 generated extension defs (v2.2 GATE-05 target; phase 19.1-03 adds @deprecated redirects above the 1940 v2.1 baseline); got $totalDefs. " +
        s"File count: ${pipelineFiles.size}.",
    )

  // Deferred-v3 category floor guards (ensure we don't silently regress past the documented floor)
  test("SKIP-08e: NullableReceiver avoidable count == 0 (Phase 31 close-out: 4 UArray + 2 CharSequence emit)"):
    val (avoidable, _) = fullPipelineSkipped.partition(_._2.isAvoidable)
    val nullableReceiver = avoidable.filter(_._2.isInstanceOf[SkipReason.NullableReceiver])
    assertEquals(
      nullableReceiver.size,
      0,
      s"expected 0 NullableReceiver avoidable skips after Phase 31 (Plan 31-01: 4 UArray contentEquals " +
        s"via WrapperGenerator opaque-receiver relay; Plan 31-02: 2 CharSequence contentEquals via " +
        s"CodeGenerator nullableBlocks path; Plan 31-03 reclassified isAvoidable to false). " +
        s"Got ${nullableReceiver.size}: ${nullableReceiver.map((fn, _) => s"${fn.containingClass}/${fn.name}").mkString(", ")}",
    )

  test("SKIP-08f: OperatorName avoidable count == 0 (Phase 29: 8 UArray + 5 Arrow now generate via WrapperGenerator relay)"):
    val (avoidable, _) = fullPipelineSkipped.partition(_._2.isAvoidable)
    val operatorName = avoidable.filter(_._2.isInstanceOf[SkipReason.OperatorName])
    assertEquals(
      operatorName.size,
      0,
      s"expected 0 OperatorName avoidable skips (Phase 29 gate: 8 UArray opaque-receiver relays + 5 Arrow inline-class apply/update via renderWrapper); got ${operatorName.size}: ${operatorName.map((fn, _) => s"${fn.containingClass}/${fn.name}").mkString(", ")}",
    )
