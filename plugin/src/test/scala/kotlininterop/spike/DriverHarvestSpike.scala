package kotlininterop.spike

import dotty.tools.dotc.Driver
import dotty.tools.dotc.interfaces.{Diagnostic, SimpleReporter}
import dotty.tools.tasty.TastyHeaderUnpickler
import kotlininterop.{MetadataReader, ScanResult, TestUtils}
import kotlininterop.legacy.CodeGenerator
import munit.FunSuite

import java.nio.file.{Files, Path}
import java.util.UUID
import scala.jdk.CollectionConverters.*

/**
 * Phase 38-01 (v3.0): proves dotty.tools.dotc.Driver.process() emits a usable .tasty + .class
 * pair when the temp output dir is preserved instead of deleted. Single-extension end-to-end.
 *
 * Reference: legacy CompileTestHarness.scala lines 71-126 already invokes Driver.process() with
 *  `-d tmpOutDir`; line 125-126 deletes the dir post-validation. The harvest spike runs the same
 * shape but captures outDir contents before cleanup. Phase 40 (TASTY-03) productionizes this.
 */
class DriverHarvestSpike extends FunSuite:

  // ── helpers ─────────────────────────────────────────────────────────

  /** sbt test classpath — collects classloader URLs (mirrors `CompileTestHarness.buildEffectiveClasspath`). */
  private def driverClasspath: String =
    import scala.language.unsafeNulls
    val javaCp =
      sys.props.getOrElse("java.class.path", "").split(java.io.File.pathSeparatorChar).toSet.filter(_.nonEmpty)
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

  /**
   * Trivial hand-crafted source. Spike isolates Driver-harvest behavior from CodeGenerator
   * complexity; full CodeGenerator-driven harvest is Phase 40 (TASTY-03 production refactor).
   */
  private def synthesizeOneExtension(target: Path): String =
    val outFile = target.resolve("Spike.scala")
    Files.writeString(
      outFile,
      """package kotlininterop.spike.harvest
        |
        |object Spike:
        |  inline def takeIfPositive(n: Int): Int | Null =
        |    if n > 0 then n else null
        |
        |  def listOfOne(s: String): java.util.List[String] =
        |    java.util.List.of(s)
        |""".stripMargin,
    )
    "Spike.scala"

  /** Drives Driver.process; returns the output dir for the caller to walk. */
  private def harvestOnce(scratch: Path): Path =
    val srcDir = scratch.resolve("src")
    Files.createDirectories(srcDir)
    val sourceName = synthesizeOneExtension(srcDir)
    val outDir = scratch.resolve("out")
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
      driverClasspath,
      "-d",
      outDir.toString,
    ) ++ srcFiles

    new Driver().process(args, reporter, null)
    assert(
      errors.isEmpty,
      s"Driver reported ${errors.size} errors compiling spike source ($sourceName):\n${errors.map(_.message).mkString("\n")}",
    )
    outDir

  private def deleteRecursive(p: Path): Unit =
    if Files.exists(p) then
      Files
        .walk(p)
        .sorted(java.util.Comparator.reverseOrder())
        .forEach: child =>
          try Files.delete(child)
          catch case _: Exception => ()

  private def listOutputFiles(outDir: Path): List[Path] =
    Files
      .walk(outDir)
      .iterator
      .asScala
      .filter(Files.isRegularFile(_))
      .toList

  // ── tests ───────────────────────────────────────────────────────────

  test("SPIKE-01: Driver.process emits .tasty + .class pair for one synthesized kotlin-stdlib extension"):
    val tmp = Files.createTempDirectory("kettle-spike-paired-")
    try
      val outDir = harvestOnce(tmp)
      val outFiles = listOutputFiles(outDir)
      val tastyFiles = outFiles.filter(_.toString.endsWith(".tasty"))
      val classFiles = outFiles.filter(_.toString.endsWith(".class"))
      assert(
        tastyFiles.nonEmpty,
        s"Expected ≥1 .tasty file in $outDir; got ${outFiles.size} files: ${outFiles.map(_.getFileName).mkString(", ")}",
      )
      assert(
        classFiles.nonEmpty,
        s"Expected ≥1 .class file in $outDir; got ${outFiles.size} files: ${outFiles.map(_.getFileName).mkString(", ")}",
      )
    finally deleteRecursive(tmp)

  test("SPIKE-01: harvested .tasty file is well-formed (TastyHeaderUnpickler reads UUID + version)"):
    val tmp = Files.createTempDirectory("kettle-spike-header-")
    try
      val outDir = harvestOnce(tmp)
      val tasty = listOutputFiles(outDir)
        .find(_.toString.endsWith(".tasty"))
        .getOrElse(throw new AssertionError(s"No .tasty file in $outDir"))
      val bytes = Files.readAllBytes(tasty)
      val unpickler = new TastyHeaderUnpickler(bytes)
      val header = unpickler.readFullHeader()
      // Scala 3.8.3 emits TASTy major version 28 (stable since Scala 3.0; verified per .planning/research/STACK.md)
      assertEquals(header.majorVersion, 28, s"Expected TASTy MajorVersion=28; got ${header.majorVersion}")
      // Minor version is per-Scala-3-minor; 3.8.3 emits 9 per research, but the spike accepts any
      // reasonable value to avoid coupling to a Scala 3 patch revision.
      assert(header.minorVersion >= 0, s"TASTy MinorVersion should be ≥ 0; got ${header.minorVersion}")
      assert(
        header.uuid.getMostSignificantBits != 0L || header.uuid.getLeastSignificantBits != 0L,
        s"TASTy UUID should be non-zero; got ${header.uuid}",
      )
    finally deleteRecursive(tmp)

  test("SPIKE-01: harvested .class + .tasty pair share a common base name (matched by Dotty backend)"):
    val tmp = Files.createTempDirectory("kettle-spike-classfile-")
    try
      val outDir = harvestOnce(tmp)
      val files = listOutputFiles(outDir)
      val tasty = files
        .find(_.toString.endsWith(".tasty"))
        .getOrElse(throw new AssertionError(s"No .tasty file in $outDir"))
      val klass = files
        .find(_.toString.endsWith(".class"))
        .getOrElse(throw new AssertionError(s"No .class file in $outDir"))
      val tastyBase = tasty.getFileName.toString.stripSuffix(".tasty")
      val classBase = klass.getFileName.toString.stripSuffix(".class")
      // Both Dotty Pickler + GenBCode use the type name as the base — proves the pair
      // is the matched output for the same compilation unit.
      // Class names may differ for inner classes / objects; assert that at least one
      // .class shares the .tasty base name.
      val anyMatch = files
        .filter(_.toString.endsWith(".class"))
        .exists: c =>
          c.getFileName.toString.stripSuffix(".class") == tastyBase
      assert(
        anyMatch,
        s"Expected at least one .class file with base name '$tastyBase'; got: ${files.map(_.getFileName).mkString(", ")}",
      )
    finally deleteRecursive(tmp)

  test("SPIKE-02: harvested .tasty + .class pair is consumer-reachable from a fresh Driver compile"):
    val tmp = Files.createTempDirectory("kettle-spike-consumer-")
    try
      // Step 1: harvest from one source
      val harvest = tmp.resolve("harvest")
      Files.createDirectories(harvest)
      val harvestOut = harvestOnce(harvest)

      // Step 2: synthesize a fresh consumer .scala that compiles against harvestOut
      // (no source from step 1; classpath includes harvestOut)
      val consumerSrc = tmp.resolve("Consumer.scala")
      Files.writeString(
        consumerSrc,
        """package kettle.spike.consumer
          |
          |import kotlininterop.spike.harvest.Spike
          |
          |object Consumer:
          |  def main(args: Array[String]): Unit =
          |    val r: Int | Null = Spike.takeIfPositive(42)
          |    val xs = Spike.listOfOne("hello")
          |    println(s"r=$r xs=$xs")
          |""".stripMargin,
      )
      val consumerOut = tmp.resolve("consumer-out")
      Files.createDirectories(consumerOut)

      val cpWithHarvest = s"$harvestOut${java.io.File.pathSeparator}$driverClasspath"
      val errors = scala.collection.mutable.ListBuffer.empty[Diagnostic]
      val reporter = new SimpleReporter:
        def report(d: Diagnostic): Unit =
          if d.level() == Diagnostic.ERROR then errors += d

      val args = Array(
        "-classpath",
        cpWithHarvest,
        "-d",
        consumerOut.toString,
        consumerSrc.toString,
      )
      new Driver().process(args, reporter, null)
      assert(
        errors.isEmpty,
        s"Consumer-side Driver errors with harvest on classpath:\n${errors.map(_.message).mkString("\n")}",
      )
      val consumerClasses = listOutputFiles(consumerOut).filter(_.toString.endsWith(".class"))
      assert(
        consumerClasses.nonEmpty,
        s"Expected ≥1 consumer .class; got: ${listOutputFiles(consumerOut).map(_.getFileName).mkString(", ")}",
      )
    finally deleteRecursive(tmp)
