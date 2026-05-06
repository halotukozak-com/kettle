package kotlininterop.tasty

import kotlininterop.{PathUtil, SkipReason, TestUtils}

import java.nio.file.{Files, Path, Paths}

/**
 * Phase 41-02 (DUAL-01) RED→GREEN test for `TastyEmitter.emitAll`.
 *
 * Reuses the classpath-construction pattern from `DriverEmissionHarnessTest` (proven small-corpus
 * path; same JVM classpath sufficient for trivial `object Foo` style sources to compile through
 * `dotty.tools.dotc.Driver.process()`).
 *
 * Five cases cover:
 *   - empty input fast-path (no Driver invocation, returns empty Seq)
 *   - one valid trivial source → Seq(Right(path)) with .tasty + .class artifacts
 *   - two valid sources in different packages → 2 Rights
 *   - syntactically invalid source → at least one Left(TastyEmissionFailed)
 *   - non-.scala entries silently skipped (e.g., compile-failures.txt)
 */
class TastyEmitterTest extends munit.FunSuite:

  /** Mirrors DriverEmissionHarnessTest.driverClasspath — collects classloader URLs. */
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

  private val tmpRoot = Paths.get(System.getProperty("java.io.tmpdir"))

  private def cleanup(paths: Seq[Path]): Unit =
    paths.foreach: p =>
      if p != null && Files.exists(p) then PathUtil.deleteDirRecursive(p)

  test("emitAll on empty map returns empty Seq (fast-path, no Driver invocation)"):
    val result = TastyEmitter.emitAll(Map.empty, driverClasspath, tmpRoot)
    assertEquals(result, Nil)

  test("emitAll on one valid trivial source returns Seq(Right(path)) with .tasty + .class artifacts"):
    val files = Map("Foo.scala" -> "package emit_one\nobject Foo")
    val result = TastyEmitter.emitAll(files, driverClasspath, tmpRoot)
    try
      assertEquals(result.size, 1)
      val captured = result.head match
        case Right(p) => p
        case Left(reason) => fail(s"expected Right, got Left($reason)")
      assert(Files.exists(captured), s"captured path should exist: $captured")
      val produced = Files.walk(captured)
      val names =
        try
          import scala.jdk.CollectionConverters.*
          produced
            .iterator()
            .asScala
            .filter(Files.isRegularFile(_))
            .map(_.getFileName.toString)
            .toList
        finally produced.close()
      assert(
        names.exists(_.endsWith(".tasty")) && names.exists(_.endsWith(".class")),
        s"expected .tasty + .class pair, got: $names",
      )
    finally cleanup(result.collect { case Right(p) => p })

  test("emitAll on two valid sources in different packages returns ≥2 Rights"):
    val files = Map(
      "A.scala" -> "package emit_a\nobject A",
      "B.scala" -> "package emit_b\nobject B",
    )
    val result = TastyEmitter.emitAll(files, driverClasspath, tmpRoot)
    try
      assertEquals(result.size, 2)
      val rights = result.collect { case Right(p) => p }
      assertEquals(rights.size, 2, s"expected 2 Rights, got: $result")
    finally cleanup(result.collect { case Right(p) => p })

  test("emitAll on a syntactically invalid source returns at least one Left(TastyEmissionFailed)"):
    val files = Map("Bad.scala" -> "package emit_bad\nthis is not scala $$$ =")
    val result = TastyEmitter.emitAll(files, driverClasspath, tmpRoot)
    try
      assertEquals(result.size, 1)
      result.head match
        case Left(_: SkipReason.TastyEmissionFailed) => ()
        case Left(other) => fail(s"expected TastyEmissionFailed, got Left($other)")
        case Right(p) => fail(s"expected Left, got Right($p)")
    finally cleanup(result.collect { case Right(p) => p })

  test("emitAll skips non-.scala entries silently (e.g., compile-failures.txt)"):
    val files = Map(
      "Real.scala" -> "package emit_skip\nobject Real",
      "compile-failures.txt" -> "ignored content",
    )
    val result = TastyEmitter.emitAll(files, driverClasspath, tmpRoot)
    try
      assertEquals(result.size, 1, s"only the .scala entry should be processed: $result")
      assert(result.head.isRight, s"expected Right, got: ${result.head}")
    finally cleanup(result.collect { case Right(p) => p })
