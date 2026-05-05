package kotlininterop

import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*
import scala.util.control.NonFatal

/**
 * Phase 40-01 (TASTY-03 prep): shared filesystem helpers used by both legacy and tasty paths.
 *
 * Hosted at the top of `kotlininterop.*` (NOT `kotlininterop.legacy.*` and NOT `kotlininterop.tasty.*`)
 * so both `kotlininterop.legacy.CompileTestHarness` and the upcoming `kotlininterop.tasty.DriverEmissionHarness`
 * can consume the same impl without violating `NoLegacyImportsFromTastyTest`. The `tasty.*` package is
 * forbidden from importing `legacy.*`; using a shared parent-package module sidesteps that constraint
 * cleanly.
 *
 * Sourced verbatim from `legacy.CompileTestHarness#deleteDirRecursive` (was private, lines 593-602
 * before the refactor). Best-effort cleanup; swallows NonFatal — temp-dir cleanup is non-load-bearing.
 */
object PathUtil:

  /**
   * Recursively delete `dir` and all contents. Best-effort: NonFatal exceptions during traversal
   * (concurrent modification, read-only entries, missing dir) are swallowed. Idempotent — calling
   * on an already-deleted or never-created path is a no-op.
   */
  def deleteDirRecursive(dir: Path): Unit =
    try
      if Files.exists(dir) then
        Files
          .walk(dir)
          .sorted(java.util.Comparator.reverseOrder())
          .iterator()
          .asScala
          .foreach(p => Files.deleteIfExists(p))
    catch case NonFatal(_) => ()
