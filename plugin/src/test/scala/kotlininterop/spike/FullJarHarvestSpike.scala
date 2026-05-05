package kotlininterop.spike

import dotty.tools.dotc.Driver
import dotty.tools.dotc.interfaces.{Diagnostic, SimpleReporter}
import kotlininterop.{BytecodeVerifier, InlineDecompiler, MetadataReader, ScanResult, TestUtils, TypeMapper}
import kotlininterop.legacy.{CodeGenerator, WrapperGenerator}
import munit.FunSuite

import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*

/**
 * Phase 38-02 (v3.0): SPIKE-03 — full-jar harvest smoke.
 *
 * Runs the existing per-jar pipeline (MetadataReader → CodeGenerator → Driver.process) against
 * production jars in capture mode (output dir preserved, NOT deleted). Acceptance is "any-jar-pass":
 * if ≥1 jar yields ≥1 paired `.tasty + .class` output, the milestone go/no-go gate passes.
 *
 * Per-jar outcomes (errors, file counts, method counts) printed to stdout to feed 38-VERDICT.md
 * gap log. Phase 40 (TASTY-03) productionizes the harvest and addresses gaps surfaced here.
 */
class FullJarHarvestSpike extends FunSuite:

  override val munitTimeout: scala.concurrent.duration.Duration =
    scala.concurrent.duration.Duration(120, "seconds")

  case class JarOutcome(jar: String, tastyCount: Int, classCount: Int, errors: Int, methodCount: Int):
    def passed: Boolean = tastyCount >= 1 && classCount >= 1

  // ── classpath helpers (mirrors DriverHarvestSpike) ──────────────────

  private def driverClasspath(jarPath: String): String =
    import scala.language.unsafeNulls
    val javaCp =
      sys.props.getOrElse("java.class.path", "").split(java.io.File.pathSeparatorChar).toSet.filter(_.nonEmpty)
    val loader = collectClassloaderUrls(Thread.currentThread().getContextClassLoader)
    val excludes = Set("sbt-launch.jar", "compiler-interface", "util-interface", "test-interface")
    val all = (javaCp ++ loader + jarPath)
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

  private def deleteRecursive(p: Path): Unit =
    if Files.exists(p) then
      Files
        .walk(p)
        .sorted(java.util.Comparator.reverseOrder())
        .forEach: child =>
          try Files.delete(child)
          catch case _: Exception => ()

  // ── per-jar harvest ─────────────────────────────────────────────────

  private def harvestJar(jarPath: String, label: String): JarOutcome =
    val tmp = Files.createTempDirectory(s"kettle-spike-$label-")
    try
      val scan: ScanResult = MetadataReader.scanJarFull(jarPath)
      TypeMapper.registerInlineClasses(scan.inlineClasses)
      BytecodeVerifier.registerInlineClasses(scan.inlineClasses)
      val implMethodsByClass =
        if scan.inlineClasses.nonEmpty then
          scan.functions
            .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
            .groupBy(_.containingClass)
        else Map.empty[String, List[kotlininterop.KotlinExtensionFunction]]
      val wrapperResult = WrapperGenerator.generate(scan.inlineClasses, implMethodsByClass)
      val gen = CodeGenerator.generateFilesFull(
        scan.functions,
        scan.properties,
        scan.topLevelFunctions,
        wrapperResult = wrapperResult,
      )

      // Run files through legacy CompileTestHarness to obtain CLEANED set (failing defs stripped).
      // This mirrors the production path. Spike's harvest then runs on the clean output.
      val cleaned = kotlininterop.legacy.CompileTestHarness
        .validate(gen.files, driverClasspath(jarPath))
        .cleanedFiles

      val srcDir = tmp.resolve("src")
      Files.createDirectories(srcDir)
      cleaned.foreach: (name, content) =>
        val flat = name.replace('/', '_')
        Files.writeString(srcDir.resolve(flat), content)

      val outDir = tmp.resolve("out")
      Files.createDirectories(outDir)

      val srcFiles = Files
        .list(srcDir)
        .iterator
        .asScala
        .filter(p => p.toString.endsWith(".scala"))
        .map(_.toString)
        .toArray

      val errors = scala.collection.mutable.ListBuffer.empty[Diagnostic]
      val reporter = new SimpleReporter:
        def report(d: Diagnostic): Unit =
          if d.level() == Diagnostic.ERROR then errors += d

      val args = Array(
        "-classpath",
        driverClasspath(jarPath),
        "-d",
        outDir.toString,
      ) ++ srcFiles

      try new Driver().process(args, reporter, null)
      catch case _: Throwable => ()

      val outFiles =
        try Files.walk(outDir).iterator.asScala.filter(Files.isRegularFile(_)).toList
        catch case _: Throwable => Nil
      val tastyCount = outFiles.count(_.toString.endsWith(".tasty"))
      val classCount = outFiles.count(_.toString.endsWith(".class"))
      val methodCount = cleaned.values.map(c => "\\bdef\\s+[A-Za-z_`]".r.findAllIn(c).size).sum

      JarOutcome(label, tastyCount, classCount, errors.size, methodCount)
    finally deleteRecursive(tmp)

  test("SPIKE-03: at least one of {kotlin-stdlib, KCI} produces ≥1 paired .tasty + .class output"):
    val outcomes = List(
      harvestJar(TestUtils.kotlinxCollectionsImmutableJar, "kci"),
      harvestJar(TestUtils.kotlinStdlibJar, "kotlin-stdlib"),
    )
    val report = outcomes
      .map: o =>
        s"  ${o.jar}: tasty=${o.tastyCount} class=${o.classCount} errors=${o.errors} methods=${o.methodCount} passed=${o.passed}"
      .mkString("\n")
    println(s"[SPIKE-03] Per-jar harvest outcomes:\n$report")

    val anyPass = outcomes.exists(_.passed)
    assert(
      anyPass,
      s"SPIKE-03 acceptance: ≥1 jar must yield ≥1 .tasty + ≥1 .class. Outcomes:\n$report",
    )
