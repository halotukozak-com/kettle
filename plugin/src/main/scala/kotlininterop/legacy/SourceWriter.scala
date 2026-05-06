package kotlininterop.legacy

import kotlininterop.SkipReason

import java.io.{File, PrintWriter}
import scala.util.Using

/**
 * Phase 41-01 (DUAL-02 foundation): centralizes the Step 5 .scala file-write block extracted
 * from GeneratorMain. Plan 41-02 calls this from the `EmitMode.Source` arm of the dual-emit
 * branch.
 *
 * Lives under `kotlininterop.legacy.*` because file-write is legacy-emission machinery — the
 * TASTy path emits `.tasty + .class` via DriverEmissionHarness, NOT `.scala` files.
 *
 * Only the Step 5 file-write cluster moves here:
 *   - validatedFiles → outputDir/<name>
 *   - compile-failures.txt write (if failures.nonEmpty) OR stale-file deletion (if empty)
 *
 * Steps 6/7/7b/7c/8 (data classes, sealed mirrors, relays, auto-import) keep their inline
 * writeFile calls in GeneratorMain — those are NOT part of the dual-emit branch.
 */
object SourceWriter:

  /**
   * Write the post-compile-test-validated .scala source files plus a compile-failures.txt
   * report (or delete a stale report if the failure list is now empty).
   *
   * @param outputDir       destination directory (created if missing)
   * @param validatedFiles  map of (file-name -> file-content) — only successful compile-test entries
   * @param failures        list of (fileName, defName, SkipReason) — non-empty produces compile-failures.txt
   */
  def writeAll(
    outputDir: File,
    validatedFiles: Map[String, String],
    failures: List[(String, String, SkipReason)],
  ): Unit =
    outputDir.mkdirs()
    for (fileName, content) <- validatedFiles do writeOne(outputDir, fileName, content)

    val failuresFile = File(outputDir, "compile-failures.txt")
    if failures.nonEmpty then
      val report = failures
        .map: (fileName, defName, reason) =>
          val detail = reason match
            case SkipReason.CompileTestFailure(d) => d
            case r => r.toString
          s"$fileName: $defName — $detail"
        .mkString("\n")
      writeOne(outputDir, "compile-failures.txt", report)
      System.err.println(
        s"[kotlin-interop] Wrote ${failures.size} compile failures to compile-failures.txt",
      )
    else if failuresFile.exists() then
      failuresFile.delete()
      System.err.println(
        "[kotlin-interop] All compile failures resolved — removed stale compile-failures.txt",
      )

  private def writeOne(dir: File, name: String, content: String): Unit =
    val file = File(dir, name)
    Using.resource(PrintWriter(file)): pw =>
      pw.write(content)
    if name.endsWith(".scala") then System.err.println(s"  Written: $name")
