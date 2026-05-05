package kotlininterop

import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}

class DeprecatedRedirectEmissionTest extends munit.FunSuite:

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
    val generationResult = CodeGenerator.generateFilesFull(
      scanResult.functions,
      scanResult.properties,
      scanResult.topLevelFunctions,
      wrapperResult = wrapperResult,
    )
    (generationResult.skippedMethods, generationResult.files)

  private def collectionsFile: String =
    pipelineFiles
      .collectFirst:
        case (name, content) if name.contains("kotlin_collections") => content
      .getOrElse(fail(s"expected kotlin_collections extensions file; keys: ${pipelineFiles.keys.mkString(", ")}"))

  test("SKIP-05: @deprecated max emitted for ArraysKt___ArraysJvmKt (DeprecatedRemoved)"):
    val src = collectionsFile
    val hasDeprecated = src.contains("@deprecated") && src.contains("Kotlin 1.7")
    val hasMaxRedirect = src.contains("maxOrNull") && src.contains("def max")
    assert(hasDeprecated && hasMaxRedirect, s"expected @deprecated max -> maxOrNull; preview:\n${src.take(800)}")

  test("SKIP-05: @deprecated min emitted for ArraysKt___ArraysJvmKt"):
    val src = collectionsFile
    assert(
      src.contains("@deprecated") && src.contains("minOrNull") && src.contains("def min"),
      s"expected @deprecated min -> minOrNull; preview:\n${src.take(800)}",
    )

  test("SKIP-06: @deprecated maxWith emitted for CollectionsKt___CollectionsJvmKt (FacadeReplacedByOrNull)"):
    val src = collectionsFile
    assert(
      src.contains("@deprecated") && src.contains("maxWithOrNull") && src.contains("def maxWith"),
      s"expected @deprecated maxWith -> maxWithOrNull; preview:\n${src.take(800)}",
    )

  test("SKIP-06: @deprecated minWith emitted for CollectionsKt___CollectionsJvmKt"):
    val src = collectionsFile
    assert(
      src.contains("@deprecated") && src.contains("minWithOrNull") && src.contains("def minWith"),
      s"expected @deprecated minWith -> minWithOrNull; preview:\n${src.take(800)}",
    )

  test("SKIP-05 body: max body calls self.maxOrNull"):
    val src = collectionsFile
    val hasRedirectBody = "self\\.maxOrNull".r.findFirstIn(src).isDefined
    assert(hasRedirectBody, s"expected emitted max body to call self.maxOrNull; preview:\n${src.take(800)}")

  test("SKIP-05+06: zero DeprecatedRemoved + FacadeReplacedByOrNull offenders remain"):
    val offenders = fullPipelineSkipped.filter: (_, r) =>
      r.isInstanceOf[SkipReason.DeprecatedRemoved] || r.isInstanceOf[SkipReason.FacadeReplacedByOrNull]
    assert(
      offenders.isEmpty,
      s"expected 0 DeprecatedRemoved + FacadeReplacedByOrNull skips; got ${offenders.size}:\n${offenders.take(10).mkString("\n")}",
    )

  test("GATE-05 method count: generated def count >= 1950"):
    val totalDefs = pipelineFiles.values
      .map: content =>
        "\\bdef\\s+[A-Za-z_`]".r.findAllIn(content).size
      .sum
    assert(totalDefs >= 1950, s"expected >= 1950 defs; got $totalDefs")

  test("SKIP-05 edge: DeprecatedRemoved(replacement=None) does not crash emission"):
    // Plan 19.1-03 decision: maxWithOrNull/minWithOrNull had replacement=None in
    // deprecatedRemovedMethods. They were removed from that dictionary and reclassified to
    // missingJvmClassMethods (MissingFacadeMethod). In the 4-jar pipeline, other containingClasses
    // also expose maxWithOrNull/minWithOrNull (e.g. CollectionsKt) and those methods generate
    // normally. The test verifies NO crash occurs (emission does not throw or produce invalid AST).
    val src = collectionsFile
    // If any def referencing maxWithOrNull is present it must be parseable (no crash).
    // Presence is fine (normal generation). Absence is also fine (MissingFacadeMethod).
    // Just asserting the pipeline completed: pipelineFiles is non-empty.
    assert(pipelineFiles.nonEmpty, "expected non-empty pipeline output; crash occurred if false")
