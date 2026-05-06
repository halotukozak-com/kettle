package kotlininterop

import java.io.{ByteArrayOutputStream, PrintStream}
import java.nio.file.{Files, Path}
import kotlininterop.testutil.JvmGlobalLock

/**
 * Phase 41-02 (DUAL-01 + DUAL-04 verification): exercises the GeneratorMain emitMode branch
 * end-to-end against a single small jar.
 *
 * Strategy: invoke `GeneratorMain.main` programmatically with `kotlinInteropEmitMode` set on each
 * mode; capture System.err; assert the expected log + artifact invariants.
 *
 * Stderr capture uses `System.setErr` (NOT `Console.withErr`) per the pattern proven in
 * Plan 41-01: production code uses `System.err.println`, so `Console.withErr` (which only
 * redirects scala-stdlib `Console.err`) leaves `System.err` untouched. See
 * GeneratorMainEmitModeReadTest + EmitModeTest for the canonical helpers.
 *
 * sys.props + System.err are JVM-global; serialize across cases via a shared lock.
 *
 * Uses `TestUtils.kotlinStdlibJar` (proven small-corpus path; same jar MilestoneGateTest uses).
 * Reduces scope to one jar to keep the test runtime sub-minute.
 *
 * Five cases:
 *   - default (no system property) → Source mode (.scala files written; no [KETTLE-DUAL-EMIT])
 *   - explicit Source → identical to default
 *   - Tasty mode → 'TASTy mode:' log line + 'emit mode: Tasty' (no .scala-files invariant relaxed
 *     because Steps 6+ still write extras — see Plan 41-02 Task 3 action notes)
 *   - Both mode → .scala files written AND [KETTLE-DUAL-EMIT] divergence-report line emitted
 *   - invalid emitMode (Banana) → fallback to Source with WARN line containing 'Banana' and 'Source'
 */
class DualEmitWiringTest extends munit.FunSuite:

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

  private def withEmitModeProp[A](value: Option[String])(body: => A): A =
    JvmGlobalLock.synchronized:
      val prior = sys.props.get("kotlinInteropEmitMode")
      value match
        case Some(v) => sys.props.put("kotlinInteropEmitMode", v)
        case None => sys.props.remove("kotlinInteropEmitMode")
      try body
      finally
        prior match
          case Some(v) => sys.props.put("kotlinInteropEmitMode", v)
          case None => sys.props.remove("kotlinInteropEmitMode")

  private def runWith(mode: Option[String]): (Path, String) =
    withEmitModeProp(mode):
      val outDir = Files.createTempDirectory("dual-emit-wiring-test")
      val (_, err) = captureStderr:
        try GeneratorMain.main(Array(outDir.toFile.getAbsolutePath, TestUtils.kotlinStdlibJar))
        catch case t: Throwable => System.err.println(s"[test] generator threw: ${t.getMessage}")
      (outDir, err)

  private def countScala(dir: Path): Int =
    val walked = Files.walk(dir)
    try
      import scala.jdk.CollectionConverters.*
      walked
        .iterator()
        .asScala
        .count(p => Files.isRegularFile(p) && p.getFileName.toString.endsWith(".scala"))
    finally walked.close()

  test("Default (no system property) → Source mode: .scala files written; no [KETTLE-DUAL-EMIT] line"):
    val (outDir, err) = runWith(None)
    try
      assert(countScala(outDir) > 0, s"expected .scala files in Source mode (default), got 0 in $outDir")
      assert(!err.contains("[KETTLE-DUAL-EMIT]"), s"Source mode must not emit divergence-report; got: ${err.take(500)}")
      assert(err.contains("emit mode: Source"), s"expected 'emit mode: Source' log, got: ${err.take(500)}")
    finally PathUtil.deleteDirRecursive(outDir)

  test("Explicit Source → identical to default"):
    val (outDir, err) = runWith(Some("Source"))
    try
      assert(countScala(outDir) > 0, s"expected .scala files in explicit Source mode")
      assert(!err.contains("[KETTLE-DUAL-EMIT]"), s"Source mode must not emit divergence-report; got: ${err.take(500)}")
    finally PathUtil.deleteDirRecursive(outDir)

  test("Tasty mode → TASTy mode log line emitted; no [KETTLE-DUAL-EMIT] divergence-report"):
    val (outDir, err) = runWith(Some("Tasty"))
    try
      // Step 6+ may still produce .scala files (data class extractors, sealed mirrors, relays,
      // auto-import). Plan 41-02 explicitly keeps Steps 6+ out of the branch (see PLAN.md Task 3
      // action). The Tasty-mode invariant is: STEP-5 .scala writes are skipped (no validatedFiles
      // → outputDir for the verified-extension files). The post-Step-5 conveniences may write.
      assert(err.contains("TASTy mode:"), s"expected 'TASTy mode:' log, got: ${err.take(2000)}")
      assert(err.contains("emit mode: Tasty"), s"expected 'emit mode: Tasty' log, got: ${err.take(500)}")
      assert(
        !err.contains("[KETTLE-DUAL-EMIT]"),
        s"Tasty-only mode must not emit divergence-report; got: ${err.take(500)}",
      )
    finally PathUtil.deleteDirRecursive(outDir)

  test("Both mode → .scala files AND [KETTLE-DUAL-EMIT] divergence-report line"):
    val (outDir, err) = runWith(Some("Both"))
    try
      assert(countScala(outDir) > 0, s"expected .scala files in Both mode")
      assert(
        err.contains("[KETTLE-DUAL-EMIT] divergence-report"),
        s"expected '[KETTLE-DUAL-EMIT] divergence-report' line, got: ${err.takeRight(2000)}",
      )
      assert(err.contains("source-emit-count:"), s"expected 'source-emit-count:' field; got: ${err.takeRight(2000)}")
      assert(err.contains("tasty-emit-count:"), s"expected 'tasty-emit-count:' field; got: ${err.takeRight(2000)}")
      assert(
        err.contains("categorical-divergence:"),
        s"expected 'categorical-divergence:' field; got: ${err.takeRight(2000)}",
      )
    finally PathUtil.deleteDirRecursive(outDir)

  test("Invalid emitMode (Banana) → fallback to Source with WARN line"):
    val (outDir, err) = runWith(Some("Banana"))
    try
      assert(countScala(outDir) > 0, s"expected .scala files in fallback Source mode")
      assert(err.contains("WARN"), s"expected WARN line, got: ${err.take(500)}")
      assert(err.contains("Banana"), s"expected 'Banana' in WARN line, got: ${err.take(500)}")
      assert(err.contains("emit mode: Source"), s"expected 'emit mode: Source' after fallback, got: ${err.take(500)}")
      assert(!err.contains("[KETTLE-DUAL-EMIT]"), s"fallback Source mode must not emit divergence-report")
    finally PathUtil.deleteDirRecursive(outDir)

// Plan 41-03 (DUAL-03): formerly used a private lock; promoted to shared
// `kotlininterop.testutil.JvmGlobalLock` to serialize stderr/sys.props mutations across
// parallel suites (this, GeneratorMainEmitModeReadTest, EmitModeTest, SbtTastyTaskSmokeTest).
// Per Plan 41-01 escape hatch.
