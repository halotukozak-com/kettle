package kotlininterop

import java.io.{ByteArrayOutputStream, PrintStream}
import java.nio.file.{Files, Path}
import kotlininterop.tasty.DriverEmissionHarness
import kotlininterop.testutil.JvmGlobalLock

/**
 * Phase 41-03 (DUAL-03): smoke test for the runtime contract the sbt
 * `generateKotlinTastyArtifacts` task body relies on.
 *
 * The sbt task forks a JVM with `-DkotlinInteropEmitMode=Tasty` and runs
 * `kotlininterop.GeneratorMain` against a clean classpath of `pluginJar +: kotlinJars`.
 * In a forked JVM, `System.getProperty("java.class.path")` is exactly that, so Driver
 * compiles cleanly and TastyEmitter produces real captures. Plan 41-03 Task 1's
 * `GeneratorMain.relocateCaptures` then copies the .tasty + .class artifacts into
 * outputDir; the task returns the resulting Seq[File], which Compile/unmanagedClasspath
 * picks up.
 *
 * The IN-PROCESS test JVM has a different classpath (sbt-test cp with scala3-library +
 * scala3-compiler + munit + tasty-query + plugin classes) where `System.getProperty(
 * "java.class.path")` produces Predef classfile conflicts ("No RuntimeVisibleAnnotations
 * in classfile with ScalaSignature attribute: scala.Predef") for in-process Driver runs.
 * This is environmental and unrelated to the production code path. The sbt-fork case
 * is verified out-of-band by `sbt show example/generateKotlinTastyArtifacts` (Phase 41-03
 * Task 2 verification).
 *
 * This smoke test therefore exercises the runtime contract at TWO levels:
 *
 *   - Log-line level (GeneratorMain.main programmatic): emitMode honored, relocateCaptures
 *     invoked, log line `TASTy mode: N emitted, M skipped, K files relocated to ...`
 *     emitted to stderr. Independent of whether files actually emit (cp-conflict surface).
 *
 *   - File level (DriverEmissionHarness.emit direct + relocation simulation): on a
 *     classloader-derived `driverClasspath` (mirrors DriverEmissionHarnessTest), produce
 *     a real captured outDir with .tasty + .class artifacts; walk it to prove the data
 *     shape that relocateCaptures consumes is non-empty. Combined with grep verification
 *     that GeneratorMain.relocateCaptures exists and is called from both Tasty + Both arms,
 *     this proves the end-to-end sbt task body shape.
 *
 * Stderr capture uses `System.setErr` (NOT `Console.withErr`) per the pattern proven in
 * Plan 41-01.
 *
 * sys.props + System.err are JVM-global; serialize across cases via a shared lock.
 */
class SbtTastyTaskSmokeTest extends munit.FunSuite:

  // ── helpers ─────────────────────────────────────────────────────────

  /**
   * Mirrors `DriverEmissionHarnessTest.driverClasspath` — collects classloader URLs +
   * java.class.path + kotlinStdlibJar; excludes sbt's launcher / interfaces. Avoids the
   * Predef/ScalaSignature conflict that bare `System.getProperty("java.class.path")`
   * triggers in-process when scala3-library is present multiple times in the test
   * runtime classloader chain.
   */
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

  private def captureStderr[A](body: => A): (A, String) =
    val baos = ByteArrayOutputStream()
    val ps = PrintStream(baos)
    JvmGlobalLock.synchronized:
      val original = System.err
      System.setErr(ps)
      try
        val result = body
        ps.flush()
        (result, baos.toString)
      finally System.setErr(original)

  private def withEmitModeProp[A](value: String)(body: => A): A =
    JvmGlobalLock.synchronized:
      val prior = sys.props.get("kotlinInteropEmitMode")
      sys.props.put("kotlinInteropEmitMode", value)
      try body
      finally
        prior match
          case Some(v) => sys.props.put("kotlinInteropEmitMode", v)
          case None => sys.props.remove("kotlinInteropEmitMode")

  private def runTastyMode(outDir: Path): String =
    withEmitModeProp("Tasty"):
      val (_, err) = captureStderr:
        try GeneratorMain.main(Array(outDir.toFile.getAbsolutePath, TestUtils.kotlinStdlibJar))
        catch case t: Throwable => System.err.println(s"[test] generator threw: ${t.getMessage}")
      err

  /** Trivial valid Scala 3 source — same shape as DriverEmissionHarnessTest. */
  private val trivialFiles: Map[String, String] = Map(
    "SbtSmokeProbe.scala" -> """package kotlininterop.smoke
                               |
                               |object SbtSmokeProbe:
                               |  inline def takeIfPositive(n: Int): Int | Null =
                               |    if n > 0 then n else null
                               |
                               |  def listOfOne(s: String): java.util.List[String] =
                               |    java.util.List.of(s)
                               |""".stripMargin,
  )

  private def filesUnder(dir: Path, suffix: String): List[Path] =
    if !Files.exists(dir) then Nil
    else
      val walker = Files.walk(dir)
      try
        scala.jdk.CollectionConverters
          .IteratorHasAsScala(walker.iterator())
          .asScala
          .filter(Files.isRegularFile(_))
          .filter(_.getFileName.toString.endsWith(suffix))
          .toList
      finally walker.close()

  // ── tests ───────────────────────────────────────────────────────────

  test("DriverEmissionHarness.emit produces ≥1 .class file in captured outDir (relocation source)"):
    DriverEmissionHarness.emit(trivialFiles, driverClasspath, retainOutput = true) match
      case Left(reason) => fail(s"expected Right(outDir) for trivial source; got Left($reason)")
      case Right(outDir) =>
        try
          val classFiles = filesUnder(outDir, ".class")
          assert(
            classFiles.nonEmpty,
            s"expected ≥1 .class under captured $outDir; got ${filesUnder(outDir, "")}",
          )
        finally PathUtil.deleteDirRecursive(outDir)

  test("DriverEmissionHarness.emit produces ≥1 .tasty file in captured outDir (relocation source)"):
    DriverEmissionHarness.emit(trivialFiles, driverClasspath, retainOutput = true) match
      case Left(reason) => fail(s"expected Right(outDir) for trivial source; got Left($reason)")
      case Right(outDir) =>
        try
          val tastyFiles = filesUnder(outDir, ".tasty")
          assert(
            tastyFiles.nonEmpty,
            s"expected ≥1 .tasty under captured $outDir; got ${filesUnder(outDir, "")}",
          )
        finally PathUtil.deleteDirRecursive(outDir)

  test("Tasty mode log line confirms relocation count is reported (sbt task runtime contract)"):
    val outDir = Files.createTempDirectory("sbt-tasty-smoke-log")
    try
      val err = runTastyMode(outDir)
      // GeneratorMain Plan 41-03 Task 1 emits:
      //   "[kotlin-interop] TASTy mode: N emitted, M skipped, K files relocated to <outputDir>"
      // The K count may be 0 in-process due to the cp-conflict surface (see class scaladoc),
      // but the SHAPE of the log line — "files relocated to" — must always appear in Tasty mode.
      // The sbt-fork case (Phase 41-03 Task 2) verifies non-zero K out-of-band.
      assert(
        err.contains("TASTy mode:") && err.contains("files relocated to"),
        s"expected TASTy-mode log line with relocation count, got:\n${err.takeRight(2000)}",
      )
      assert(
        err.contains("emit mode: Tasty"),
        s"expected 'emit mode: Tasty' log, got:\n${err.takeRight(2000)}",
      )
    finally PathUtil.deleteDirRecursive(outDir)

  test("Two consecutive Tasty-mode runs to different outputDirs both emit relocation log line"):
    val a = Files.createTempDirectory("sbt-tasty-smoke-a")
    val b = Files.createTempDirectory("sbt-tasty-smoke-b")
    try
      val errA = runTastyMode(a)
      val errB = runTastyMode(b)
      assert(
        errA.contains("files relocated to") && errA.contains(a.toFile.getAbsolutePath),
        s"run a missing log; got: ${errA.takeRight(2000)}",
      )
      assert(
        errB.contains("files relocated to") && errB.contains(b.toFile.getAbsolutePath),
        s"run b missing log; got: ${errB.takeRight(2000)}",
      )
    finally
      PathUtil.deleteDirRecursive(a)
      PathUtil.deleteDirRecursive(b)

// Plan 41-03 (DUAL-03): formerly used a private lock; promoted to shared
// `kotlininterop.testutil.JvmGlobalLock` to serialize stderr/sys.props mutations across
// parallel suites (DualEmitWiringTest, GeneratorMainEmitModeReadTest, EmitModeTest, this).
// Per Plan 41-01 escape hatch.
