package kotlininterop.tasty

import dotty.tools.dotc.Driver
import dotty.tools.dotc.interfaces.{Diagnostic, SimpleReporter}
import kotlininterop.{PathUtil, SkipReason}

import java.nio.file.{Files, Path}

/**
 * Phase 40-02 (TASTY-03): Driver-harvest harness that captures the `.tasty + .class` pair
 * `dotty.tools.dotc.Driver.process()` emits, instead of deleting the temp output dir.
 *
 * Copy-fork from `kotlininterop.legacy.CompileTestHarness.validate` (lines 43-127). NOT a
 * shared-base extraction — the two harnesses diverge in Phase 42 (wrapper-extension two-phase
 * capture path will live here only). Per Phase 40 CONTEXT.md "Harness derivation strategy:
 * copy-fork (not extract-shared base)".
 *
 * Differences from legacy.CompileTestHarness.validate:
 *
 *   - `retainOutput: Boolean` flag (default true). When true, the temp output dir is NOT deleted
 *     on success — caller receives the Path and is responsible for cleanup (use Using.resource at
 *     the call site). When false, behavior matches legacy: dir is deleted via PathUtil.
 *   - Return type: `Either[SkipReason, Path]` (NOT `CompileTestResult`). Success branch carries
 *     the captured Path; failure branch carries `SkipReason.TastyEmissionFailed(detail)`.
 *   - Failure classification uses `SkipReason.TastyEmissionFailed` (Plan 40-01 / TASTY-04), NOT
 *     `CompileTestFailure`. Inherent — TASTy emit failure means the synthesized def is structurally
 *     invalid; no avoidable surface (preserves v2.5 avoidable_skip == 0 invariant).
 *
 * Scope NOT in Phase 40:
 *
 *   - Wrapper-extension two-phase emit (Phase 42 WRAP-01..03)
 *   - GeneratorMain wiring + dual-emit toggle (Phase 41 DUAL-01..04)
 *   - tasty-query round-trip parity tests (Phase 44 PARITY-04)
 *
 * MUST NOT import from `kotlininterop.legacy.*` (NoLegacyImportsFromTastyTest enforces).
 */
object DriverEmissionHarness:

  /**
   * Run Driver.process on the supplied sources; capture or delete the output dir per `retainOutput`.
   *
   * @param files          Map of (relative-path -> file-content). Only `.scala` entries are written
   *                       and compiled; non-scala entries ignored (mirrors legacy.CompileTestHarness
   *                       single-pass validate semantics).
   * @param classpath      Pre-built `-classpath` string. Caller must include scala3-library + the
   *                       Kotlin jars + any wrapper-output dirs from earlier phases. Phase 40 does
   *                       NOT re-build this — the production wiring (Phase 41) supplies it.
   * @param retainOutput   When true (default), the temp output dir is preserved on success and
   *                       returned to the caller. When false, the temp output dir is deleted via
   *                       `PathUtil.deleteDirRecursive` on success (legacy-style fire-and-forget).
   * @return               Right(outDir) on success — outDir contains the .tasty + .class artifacts
   *                       when retainOutput=true; outDir is deleted (and the path stale) when
   *                       retainOutput=false. Left(TastyEmissionFailed(detail)) on Driver-reported
   *                       compile errors OR on infrastructure failure (Throwable from Driver).
   */
  def emit(
    files: Map[String, String],
    classpath: String,
    retainOutput: Boolean = true,
  ): Either[SkipReason, Path] =
    val tmpSrcDir = Files.createTempDirectory("kettle-emit-src")
    val tmpOutDir = Files.createTempDirectory("kettle-emit-out")

    try
      val sourceFiles = files.toList
        .filter(_._1.endsWith(".scala"))
        .map: (name, content) =>
          val path = tmpSrcDir.resolve(name)
          Files.createDirectories(path.getParent)
          Files.writeString(path, content)
          path

      if sourceFiles.isEmpty then noSourcesEmpty(tmpOutDir)
      else runEmitDriver(sourceFiles, classpath, tmpOutDir, retainOutput)
    finally PathUtil.deleteDirRecursive(tmpSrcDir)

  /**
   * Internal: empty-source-set early return for `emit` (kept as a one-liner so scalafmt
   *  parser does not need to deal with multi-line indented `then`/`else` arms inside `try`).
   */
  private def noSourcesEmpty(tmpOutDir: Path): Either[SkipReason, Path] =
    PathUtil.deleteDirRecursive(tmpOutDir)
    Left(SkipReason.TastyEmissionFailed("no .scala source files to emit"))

  /**
   * Internal: runs the Driver against the prepared source files; centralized so the parent
   *  `emit` method's indented if/then/else stays shallow enough for scalafmt's parser.
   */
  private def runEmitDriver(
    sourceFiles: List[Path],
    classpath: String,
    tmpOutDir: Path,
    retainOutput: Boolean,
  ): Either[SkipReason, Path] =
    val errors = scala.collection.mutable.ListBuffer.empty[Diagnostic]
    val reporter = new SimpleReporter:
      def report(d: Diagnostic): Unit =
        if d.level() == Diagnostic.ERROR then errors += d

    val args = Array(
      "-classpath",
      classpath,
      "-d",
      tmpOutDir.toString,
    ) ++ sourceFiles.map(_.toString)

    val driverThrew =
      try
        new Driver().process(args, reporter, null)
        None
      catch case t: Throwable => Some(t)

    driverThrew match
      case Some(t) =>
        PathUtil.deleteDirRecursive(tmpOutDir)
        Left(SkipReason.TastyEmissionFailed(s"driver infrastructure failure: ${t.getMessage}"))
      case None if errors.nonEmpty =>
        PathUtil.deleteDirRecursive(tmpOutDir)
        val detail = errors.take(3).map(_.message).mkString("; ")
        Left(SkipReason.TastyEmissionFailed(s"driver reported ${errors.size} error(s): $detail"))
      case None =>
        if !retainOutput then PathUtil.deleteDirRecursive(tmpOutDir)
        Right(tmpOutDir)
