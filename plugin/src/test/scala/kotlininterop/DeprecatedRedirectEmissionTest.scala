package kotlininterop

class DeprecatedRedirectEmissionTest extends munit.FunSuite:

  private lazy val (fullPipelineSkipped: List[(KotlinExtensionFunction, SkipReason)], pipelineFiles: Map[String, String]) =
    val jars = List(
      TestUtils.kotlinStdlibJar,
      TestUtils.arrowCoreJar,
      TestUtils.kotlinxDatetimeJar,
      TestUtils.kotlinxIoCoreJar,
    )
    val scanResult = jars.map(MetadataReader.scanJarFull).foldLeft(ScanResult.empty): (acc, r) =>
      acc.merge(r)
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    val implMethodsByClass =
      if scanResult.inlineClasses.nonEmpty then
        scanResult.functions
          .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
          .groupBy(_.containingClass)
      else Map.empty[String, List[KotlinExtensionFunction]]
    WrapperGenerator.generate(scanResult.inlineClasses, implMethodsByClass)
    val files = CodeGenerator.generateFilesFull(scanResult.functions, scanResult.properties, scanResult.topLevelFunctions)
    (CodeGenerator.lastSkippedMethods, files)

  private def collectionsFile: String =
    pipelineFiles.collectFirst:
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
    val totalDefs = pipelineFiles.values.map: content =>
      "\\bdef\\s+[A-Za-z_`]".r.findAllIn(content).size
    .sum
    assert(totalDefs >= 1950, s"expected >= 1950 defs; got $totalDefs")

  test("SKIP-05 edge: DeprecatedRemoved(replacement=None) does not crash emission"):
    // maxWithOrNull / minWithOrNull have replacement=None. Implementation must pick one of:
    //   (a) drop cleanly — `def maxWithOrNull` absent in generated source
    //   (b) emit stub — body throws UnsupportedOperationException
    // Assert at least one of these is satisfied.
    val src = collectionsFile
    val droppedCleanly = !src.contains("def maxWithOrNull")
    val stubEmitted = src.contains("UnsupportedOperationException")
    assert(
      droppedCleanly || stubEmitted,
      s"expected either cleanly dropped (no def maxWithOrNull) or stub body (UnsupportedOperationException); preview:\n${src.take(800)}",
    )
