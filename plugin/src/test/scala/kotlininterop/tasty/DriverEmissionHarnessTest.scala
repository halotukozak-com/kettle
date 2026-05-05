package kotlininterop.tasty

import kotlininterop.{PathUtil, SkipReason, TestUtils}
import munit.FunSuite

import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*

/**
 * Phase 40-02 (TASTY-03) smoke coverage for `DriverEmissionHarness.emit`.
 *
 * Reuses the trivial-source pattern proven by `kotlininterop.spike.DriverHarvestSpike` —
 * the spike isolated Driver-harvest behavior from `CodeGenerator` complexity; this test
 * does the same. Production `CodeGenerator` integration ships in Phase 41 (DUAL-01..04).
 *
 * Substantive tasty-query round-trip validation (e.g., load .tasty back + assert symbol
 * resolution) is DEFERRED to Phase 44 (PARITY-04) per CONTEXT.md "tasty-query usage scope
 * in this phase" — Phase 40 only wires the dep + uses raw byte-level checks via .tasty/.class
 * file presence.
 */
class DriverEmissionHarnessTest extends FunSuite:

  // ── helpers ─────────────────────────────────────────────────────────

  /** sbt test classpath — collects classloader URLs (mirrors DriverHarvestSpike.driverClasspath). */
  private def driverClasspath: String =
    import scala.language.unsafeNulls
    val javaCp = sys.props
      .getOrElse("java.class.path", "")
      .split(java.io.File.pathSeparatorChar)
      .toSet
      .filter(_.nonEmpty)
    val loader = collectClassloaderUrls(Thread.currentThread().getContextClassLoader)
    val excludes = Set("sbt-launch.jar", "compiler-interface", "util-interface", "test-interface")
    val all = (javaCp ++ loader + TestUtils.kotlinStdlibJar)
      .filter(entry => !excludes.exists(pat => entry.contains(pat)))
    all.mkString(java.io.File.pathSeparator)

  private def collectClassloaderUrls(cl: ClassLoader | Null): Set[String] =
    if cl == null then Set.empty
    else
      val own: Set[String] = cl match
        case ucl: java.net.URLClassLoader =>
          ucl.getURLs.map(_.getFile).filter(_.nonEmpty).toSet
        case _ =>
          try
            val m = cl.getClass.getMethod("getURLs")
            m.invoke(cl).asInstanceOf[Array[java.net.URL]].map(_.getFile).filter(_.nonEmpty).toSet
          catch case _: Exception => Set.empty
      own ++ collectClassloaderUrls(cl.getParent)

  /** Trivial valid Scala 3 source — same shape as DriverHarvestSpike.synthesizeOneExtension. */
  private val trivialFiles: Map[String, String] = Map(
    "Spike.scala" -> """package kotlininterop.tasty.harness
                       |
                       |object Spike:
                       |  inline def takeIfPositive(n: Int): Int | Null =
                       |    if n > 0 then n else null
                       |
                       |  def listOfOne(s: String): java.util.List[String] =
                       |    java.util.List.of(s)
                       |""".stripMargin,
  )

  private def listOutputFiles(outDir: Path): List[Path] =
    Files.walk(outDir).iterator.asScala.filter(Files.isRegularFile(_)).toList

  // ── tests ───────────────────────────────────────────────────────────

  test("Test 1 (positive, capture): retainOutput=true returns Right(outDir) with .tasty + .class artifacts"):
    val result = DriverEmissionHarness.emit(trivialFiles, driverClasspath, retainOutput = true)
    result match
      case Left(reason) => fail(s"expected Right, got Left($reason)")
      case Right(outDir) =>
        try
          assert(Files.exists(outDir), s"$outDir should exist when retainOutput=true")
          val files = listOutputFiles(outDir)
          val tasty = files.filter(_.toString.endsWith(".tasty"))
          val klass = files.filter(_.toString.endsWith(".class"))
          assert(
            tasty.nonEmpty,
            s"expected >=1 .tasty in $outDir; got ${files.map(_.getFileName).mkString(", ")}",
          )
          assert(
            klass.nonEmpty,
            s"expected >=1 .class in $outDir; got ${files.map(_.getFileName).mkString(", ")}",
          )
        finally PathUtil.deleteDirRecursive(outDir)

  test("Test 2 (positive, delete): retainOutput=false deletes outDir on success"):
    val result = DriverEmissionHarness.emit(trivialFiles, driverClasspath, retainOutput = false)
    result match
      case Left(reason) => fail(s"expected Right, got Left($reason)")
      case Right(outDir) =>
        assert(!Files.exists(outDir), s"$outDir should be deleted when retainOutput=false")

  test(
    "Test 3 (negative, invalid source): returns Left(TastyEmissionFailed) with detail starting with 'driver reported'",
  ):
    val badFiles = Map("Bad.scala" -> "this is not scala syntax at all !!!")
    val result = DriverEmissionHarness.emit(badFiles, driverClasspath, retainOutput = true)
    result match
      case Right(p) =>
        PathUtil.deleteDirRecursive(p)
        fail(s"expected Left, got Right($p)")
      case Left(reason) =>
        reason match
          case SkipReason.TastyEmissionFailed(detail) =>
            assert(
              detail.startsWith("driver reported"),
              s"expected detail starting with 'driver reported'; got: $detail",
            )
          case other => fail(s"expected TastyEmissionFailed; got $other")

  test("Test 4 (negative, empty file map): returns Left with 'no .scala source files to emit'"):
    val result = DriverEmissionHarness.emit(Map.empty, driverClasspath)
    assertEquals(
      result,
      Left(SkipReason.TastyEmissionFailed("no .scala source files to emit")),
    )

  test("Test 5 (negative, only non-scala): returns Left with 'no .scala source files to emit'"):
    val result = DriverEmissionHarness.emit(Map("README.txt" -> "hello"), driverClasspath)
    assertEquals(
      result,
      Left(SkipReason.TastyEmissionFailed("no .scala source files to emit")),
    )

  test("Test 6 (output-shape): at least one .class shares base name with a .tasty"):
    val result = DriverEmissionHarness.emit(trivialFiles, driverClasspath, retainOutput = true)
    result.foreach: outDir =>
      try
        val files = listOutputFiles(outDir)
        val tastyBases = files
          .filter(_.toString.endsWith(".tasty"))
          .map(_.getFileName.toString.stripSuffix(".tasty"))
          .toSet
        val classBases = files
          .filter(_.toString.endsWith(".class"))
          .map(_.getFileName.toString.stripSuffix(".class"))
          .toSet
        val shared = tastyBases.intersect(classBases)
        assert(
          shared.nonEmpty,
          s"expected >=1 base name shared between .tasty and .class; tasty=${tastyBases.mkString(",")} class=${classBases.mkString(",")}",
        )
      finally PathUtil.deleteDirRecursive(outDir)
    assert(result.isRight, s"expected Right; got $result")

  test("Test 7 (Using.resource discipline): caller-cleanup pattern works for retainOutput=true"):
    import scala.util.Using
    val result = DriverEmissionHarness.emit(trivialFiles, driverClasspath, retainOutput = true)
    val capturedPath = result match
      case Right(p) => p
      case Left(r) => fail(s"expected Right, got Left($r)")

    // Documented call-site cleanup: wrap the captured Path with a Releasable that delegates
    // to PathUtil.deleteDirRecursive. After the Using block exits the dir must be gone.
    given Using.Releasable[Path] = (p: Path) => PathUtil.deleteDirRecursive(p)
    Using.resource(capturedPath)(p => assert(Files.exists(p), s"$p should exist inside Using block"))

    assert(!Files.exists(capturedPath), s"$capturedPath should be deleted after Using.resource block")
