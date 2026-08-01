package kotlininterop.tasty

import kotlininterop.{PathUtil, SkipReason, TestUtils}
import munit.FunSuite

import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*

/**
 * Phase 42-01 (WRAP-01) smoke coverage for DriverEmissionHarness.emitWithWrappers.
 *
 * 4 cases:
 *   1. Positive 2-pass: valid wrapper + extension; retainOutput=true → Right with both dirs populated
 *   2. retainOutput=true preserves both dirs (Files.exists for both)
 *   3. retainOutput=false deletes both dirs (Files.notExists for both)
 *   4. Classpath augmentation reachable: extension references type defined ONLY in wrapper;
 *      Right is returned, proving Pass-2 sees tmpWrappersOut on its classpath (Pitfall 8 verifier)
 */
class DriverEmissionHarnessWrappersTest extends FunSuite:

  // ── helpers (copied verbatim from DriverEmissionHarnessTest) ──────────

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

  private def tmpOutputRoot(): Path = Files.createTempDirectory("kettle-emit-wrappers-test-out")

  // ── fixtures ─────────────────────────────────────────────────────────

  /** Wrapper file: trivial Scala 3 case class — compiles cleanly with stdlib only. */
  private val wrapperFiles: Map[String, String] = Map(
    "smoke_W_wrapper.scala" -> """package smoke
                                 |
                                 |case class W(value: Int)
                                 |""".stripMargin,
  )

  /** Extension file: references smoke.W — compiles ONLY if Pass-2 sees tmpWrappersOut on cp. */
  private val extensionFiles: Map[String, String] = Map(
    "smoke_extensions.scala" -> """package smoke.ext
                                  |
                                  |import smoke.W
                                  |
                                  |object SmokeExt:
                                  |  def takeW(w: W): Int = w.value
                                  |""".stripMargin,
  )

  private def listFiles(dir: Path, suffix: String): List[Path] =
    if !Files.exists(dir) then Nil
    else
      val walker = Files.walk(dir)
      try walker.iterator.asScala.filter(p => Files.isRegularFile(p) && p.toString.endsWith(suffix)).toList
      finally walker.close()

  // ── tests ───────────────────────────────────────────────────────────

  test("Test 1 (positive 2-pass): retainOutput=true → Right with .class artifacts in both dirs"):
    val outRoot = tmpOutputRoot()
    try
      val result = DriverEmissionHarness.emitWithWrappers(
        wrapperFiles = wrapperFiles,
        extensionFiles = extensionFiles,
        classpath = driverClasspath,
        outputRoot = outRoot,
        retainOutput = true,
      )
      result match
        case Left(reason) => fail(s"expected Right, got Left($reason)")
        case Right(WrapperCaptureResult(wp, ep)) =>
          try
            assert(Files.exists(wp), s"wrapperPath $wp must exist")
            assert(Files.exists(ep), s"extensionPath $ep must exist")
            val wpClasses = listFiles(wp, ".class")
            val epClasses = listFiles(ep, ".class")
            assert(wpClasses.nonEmpty, s"expected >=1 .class in wrapper dir; got: ${wpClasses.mkString(",")}")
            assert(epClasses.nonEmpty, s"expected >=1 .class in extension dir; got: ${epClasses.mkString(",")}")
          finally
            PathUtil.deleteDirRecursive(wp)
            PathUtil.deleteDirRecursive(ep)
    finally PathUtil.deleteDirRecursive(outRoot)

  test("Test 2 (retainOutput=true preserves both dirs)"):
    val outRoot = tmpOutputRoot()
    try
      val result = DriverEmissionHarness.emitWithWrappers(
        wrapperFiles = wrapperFiles,
        extensionFiles = extensionFiles,
        classpath = driverClasspath,
        outputRoot = outRoot,
        retainOutput = true,
      )
      result match
        case Left(reason) => fail(s"expected Right, got Left($reason)")
        case Right(WrapperCaptureResult(wp, ep)) =>
          try
            assert(Files.exists(wp), s"wrapperPath $wp must be retained when retainOutput=true")
            assert(Files.exists(ep), s"extensionPath $ep must be retained when retainOutput=true")
          finally
            PathUtil.deleteDirRecursive(wp)
            PathUtil.deleteDirRecursive(ep)
    finally PathUtil.deleteDirRecursive(outRoot)

  test("Test 3 (retainOutput=false deletes both dirs on success)"):
    val outRoot = tmpOutputRoot()
    try
      val result = DriverEmissionHarness.emitWithWrappers(
        wrapperFiles = wrapperFiles,
        extensionFiles = extensionFiles,
        classpath = driverClasspath,
        outputRoot = outRoot,
        retainOutput = false,
      )
      result match
        case Left(reason) => fail(s"expected Right, got Left($reason)")
        case Right(WrapperCaptureResult(wp, ep)) =>
          assert(!Files.exists(wp), s"wrapperPath $wp must be deleted when retainOutput=false")
          assert(!Files.exists(ep), s"extensionPath $ep must be deleted when retainOutput=false")
    finally PathUtil.deleteDirRecursive(outRoot)

  test("Test 4 (classpath augmentation reachable): extension referencing wrapper-only type compiles"):
    // The extension file IMPORTS smoke.W from the wrapper file. If Pitfall 8 is broken
    // (extCp = tmpWrappersOut + cp instead of cp + tmpWrappersOut), Pass-2 still works in
    // most cases because the augmentation is bidirectional. The harder failure mode is
    // when augmentation is OMITTED entirely → Pass-2 fails with "not found: type W".
    // This test validates the AUGMENTATION HAPPENS (Right is returned, not Left).
    val outRoot = tmpOutputRoot()
    try
      val result = DriverEmissionHarness.emitWithWrappers(
        wrapperFiles = wrapperFiles,
        extensionFiles = extensionFiles,
        classpath = driverClasspath,
        outputRoot = outRoot,
        retainOutput = true,
      )
      result match
        case Left(SkipReason.TastyEmissionFailed(detail)) =>
          fail(s"classpath augmentation broken — extension cannot resolve smoke.W: $detail")
        case Left(other) =>
          fail(s"expected Right, got Left($other)")
        case Right(WrapperCaptureResult(wp, ep)) =>
          try
            // Sanity: extension class file must exist (proves Pass-2 succeeded against augmented cp)
            val epClasses = listFiles(ep, ".class")
            assert(
              epClasses.exists(_.getFileName.toString.contains("SmokeExt")),
              s"expected SmokeExt$$.class in extension dir; got: ${epClasses.map(_.getFileName).mkString(",")}",
            )
          finally
            PathUtil.deleteDirRecursive(wp)
            PathUtil.deleteDirRecursive(ep)
    finally PathUtil.deleteDirRecursive(outRoot)
