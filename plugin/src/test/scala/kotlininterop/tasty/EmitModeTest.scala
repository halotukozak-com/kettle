package kotlininterop.tasty

import java.io.{ByteArrayOutputStream, PrintStream}
import kotlininterop.testutil.JvmGlobalLock

/**
 * Phase 41-01 (DUAL-02) RED→GREEN test for `EmitMode.parse`.
 *
 * Asserts the single-read sys-prop parser:
 *   - default to Source when missing/empty/invalid
 *   - case-insensitive + trim-tolerant on positive values (Source/Tasty/Both)
 *   - WARN line emitted to stderr on invalid/empty values (does NOT throw)
 */
class EmitModeTest extends munit.FunSuite:

  // EmitMode.parse writes via System.err (not scala Console.err), so we must redirect
  // System.err for the duration of the call. Synchronized on the JVM `System` lock-equivalent
  // because tests run in parallel by default — concurrent System.setErr swaps would race.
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

  test("None defaults to Source"):
    assertEquals(EmitMode.parse(None), EmitMode.Source)

  test("Explicit Source/Tasty/Both parse correctly"):
    assertEquals(EmitMode.parse(Some("Source")), EmitMode.Source)
    assertEquals(EmitMode.parse(Some("Tasty")), EmitMode.Tasty)
    assertEquals(EmitMode.parse(Some("Both")), EmitMode.Both)

  test("Case-insensitive parse"):
    assertEquals(EmitMode.parse(Some("source")), EmitMode.Source)
    assertEquals(EmitMode.parse(Some("TASTY")), EmitMode.Tasty)
    assertEquals(EmitMode.parse(Some("bOtH")), EmitMode.Both)

  test("Invalid value falls back to Source with WARN to stderr"):
    val (result, err) = captureStderr(EmitMode.parse(Some("Banana")))
    assertEquals(result, EmitMode.Source)
    assert(err.contains("WARN"), s"expected WARN in stderr, got: $err")
    assert(err.contains("Banana"), s"expected 'Banana' in stderr, got: $err")
    assert(err.contains("Source"), s"expected fallback 'Source' in stderr, got: $err")

  test("Empty string falls back to Source with WARN"):
    val (result, err) = captureStderr(EmitMode.parse(Some("")))
    assertEquals(result, EmitMode.Source)
    assert(err.contains("WARN"), s"expected WARN in stderr, got: $err")

  test("Whitespace trimmed before parse"):
    assertEquals(EmitMode.parse(Some("  Both  ")), EmitMode.Both)

// Plan 41-03 (DUAL-03): formerly used a private `systemErrLock`; promoted to shared
// `kotlininterop.testutil.JvmGlobalLock` to serialize stderr/sys.props mutations across
// parallel suites (this, GeneratorMainEmitModeReadTest, DualEmitWiringTest,
// SbtTastyTaskSmokeTest). Per Plan 41-01 escape hatch.
