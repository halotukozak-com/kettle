package kotlininterop

import java.io.{ByteArrayOutputStream, PrintStream}

/**
 * Phase 41-01 (DUAL-02): asserts GeneratorMain reads `kotlinInteropEmitMode` at entry.
 *
 * This test is intentionally narrow — it asserts the SINGLE-READ contract (read once, log
 * the value), not branching behavior. The branch on emitMode lands in Plan 41-02.
 *
 * Implementation strategy: redirect System.err around a programmatic GeneratorMain.main call
 * with `kotlinInteropEmitMode=Tasty`; assert the log line `[kotlin-interop] emit mode: Tasty`
 * appears. The pipeline runs against a non-existent jar — metadata scan logs an error and
 * the rest of the pipeline coasts through with empty inputs (no exception). What matters here
 * is that the emit-mode log appears at run entry, before any pipeline work.
 *
 * sys.props + System.err are JVM-global; we serialize across cases via a shared lock.
 */
class GeneratorMainEmitModeReadTest extends munit.FunSuite:

  private def captureStderr[A](body: => A): (A, String) =
    val baos = ByteArrayOutputStream()
    val ps = PrintStream(baos)
    GeneratorMainEmitModeReadTest.lock.synchronized:
      val original = System.err
      System.setErr(ps)
      try
        val result = body
        ps.flush()
        (result, baos.toString)
      finally System.setErr(original)

  private def withEmitModeProp[A](value: Option[String])(body: => A): A =
    GeneratorMainEmitModeReadTest.lock.synchronized:
      val prior = sys.props.get("kotlinInteropEmitMode")
      value match
        case Some(v) => sys.props.put("kotlinInteropEmitMode", v)
        case None => sys.props.remove("kotlinInteropEmitMode")
      try body
      finally
        prior match
          case Some(v) => sys.props.put("kotlinInteropEmitMode", v)
          case None => sys.props.remove("kotlinInteropEmitMode")

  test("GeneratorMain logs emit mode at entry when kotlinInteropEmitMode=Tasty"):
    withEmitModeProp(Some("Tasty")):
      val tmpDir = java.nio.file.Files.createTempDirectory("gen-main-emit-read").toFile
      val (_, err) = captureStderr:
        try GeneratorMain.main(Array(tmpDir.getAbsolutePath, "/nonexistent.jar"))
        catch case _: Throwable => () // pipeline may throw on bogus jar; only the entry log line matters
      assert(
        err.contains("emit mode: Tasty"),
        s"expected '[kotlin-interop] emit mode: Tasty' in stderr, got: $err",
      )

  test("GeneratorMain logs emit mode: Source by default (no system property set)"):
    withEmitModeProp(None):
      val tmpDir = java.nio.file.Files.createTempDirectory("gen-main-emit-read-default").toFile
      val (_, err) = captureStderr:
        try GeneratorMain.main(Array(tmpDir.getAbsolutePath, "/nonexistent.jar"))
        catch case _: Throwable => ()
      assert(
        err.contains("emit mode: Source"),
        s"expected '[kotlin-interop] emit mode: Source' default in stderr, got: $err",
      )

object GeneratorMainEmitModeReadTest:
  // Single shared lock — sys.props and System.err are JVM-global; serialize swaps to prevent
  // races between parallel munit cases here AND with EmitModeTest (its lock is independent;
  // these two suites do not share a lock, but each suite's internal cases are serialized).
  private val lock = Object()
