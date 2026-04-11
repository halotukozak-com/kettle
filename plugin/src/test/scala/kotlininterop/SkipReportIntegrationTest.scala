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

  test("full pipeline skip report contains InlineClassMangledMethod entries for kotlin-stdlib") {
    val jar = TestUtils.kotlinStdlibJar
    val scanResult = MetadataReader.scanJarFull(jar)
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    CodeGenerator.generateFilesFull(scanResult.functions, scanResult.properties, scanResult.topLevelFunctions)
    val skipped = CodeGenerator.lastSkippedMethods
    val mangledSkips = skipped.filter(_._2.isInstanceOf[SkipReason.InlineClassMangledMethod])
    assert(
      mangledSkips.nonEmpty,
      s"Expected InlineClassMangledMethod entries in skip report, got categories: ${skipped.map(_._2.getClass.getSimpleName).distinct.sorted.mkString(", ")}",
    )
    val report = GeneratorMain.formatSkipReport(skipped.map(_._2))
    assert(
      report.exists(_.contains("InlineClassMangledMethod")),
      s"Skip report should mention InlineClassMangledMethod, got: ${report.getOrElse("None")}",
    )
  }
