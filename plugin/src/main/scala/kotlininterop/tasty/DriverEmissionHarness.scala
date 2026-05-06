package kotlininterop.tasty

import dotty.tools.dotc.Driver
import dotty.tools.dotc.interfaces.{Diagnostic, SimpleReporter}
import kotlininterop.{InlineClassInfo, PathUtil, SkipReason}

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

  /**
   * Phase 42-01 (WRAP-01): two-phase wrapper-then-extension Driver-harvest entry point.
   *
   * Port of `kotlininterop.legacy.CompileTestHarness.validateWithWrappers` (lines 143-370) under
   * capture semantics. Pass-1 compiles `wrapperFiles` into `tmpWrappersOut`; Pass-2 compiles
   * `extensionFiles` against `effectiveCp + File.pathSeparator + tmpWrappersOut.toString` (Pitfall 8 —
   * APPEND order, mirrors legacy line 305 verbatim) into `tmpExtOut`.
   *
   * Both temp output dirs are preserved on success when `retainOutput=true`; deleted via
   * `PathUtil.deleteDirRecursive` when `retainOutput=false`. On any failure both wrapper + extension
   * temp dirs are cleaned (failure path always deletes — there is no partial-capture artifact worth
   * retaining).
   *
   * **Locked-final method signature** (declared at this plan; Plan 42-02 will ACTIVATE the inert
   * callbacks WITHOUT changing the signature, per CONTEXT.md callback-parameter approach). The 3
   * callback-related parameters (`typeAliasFallback`, `inlineClasses`, `wrapperFileNameFor`) are
   * wired with safe defaults at this plan but DO NOT FIRE — wrapper-compile failures propagate as
   * Left(TastyEmissionFailed(...)) directly. No fallback retry in 42-01.
   *
   * MUST NOT import from `kotlininterop.legacy.*` (NoLegacyImportsFromTastyTest enforces).
   *
   * @param wrapperFiles       Pass-1 wrapper sources (e.g. opaque-type wrappers around inline classes).
   * @param extensionFiles     Pass-2 extension sources (reference wrapper types via the augmented cp).
   * @param classpath          Pre-built `-classpath` string (the `effectiveCp` — caller-supplied;
   *                           production wiring lives in Phase 42-02 dispatcher / Phase 41 GeneratorMain).
   * @param outputRoot         Reserved for 42-02 dispatcher integration; temp dirs are filesystem-temp
   *                           regardless of this param. Kept for signature-stability per CONTEXT.md.
   * @param retainOutput       When true (default), both temp output dirs are preserved on success;
   *                           caller cleans both via `Using.resource`. When false, both dirs are
   *                           deleted before the Right is returned (caller cleanup becomes a no-op).
   * @param typeAliasFallback  WIRED-BUT-INERT in 42-01 (Plan 42-02 activation). Default `_ => None`.
   * @param inlineClasses      WIRED-BUT-INERT in 42-01 (Plan 42-02 activation). Default `Nil`.
   * @param wrapperFileNameFor WIRED-BUT-INERT in 42-01 (Plan 42-02 activation). Default `_ => ""`.
   * @return Right(WrapperCaptureResult(wrapperPath, extensionPath)) on full two-pass success;
   *         Left(TastyEmissionFailed(detail)) on either-pass compile errors or driver-thrown
   *         infrastructure failures. Empty wrapperFiles/extensionFiles also yields Left.
   */
  def emitWithWrappers(
    wrapperFiles: Map[String, String],
    extensionFiles: Map[String, String],
    classpath: String,
    outputRoot: Path,
    retainOutput: Boolean = true,
    typeAliasFallback: InlineClassInfo => Option[String] = _ => None,
    inlineClasses: List[InlineClassInfo] = Nil,
    wrapperFileNameFor: InlineClassInfo => String = _ => "",
  ): Either[SkipReason, WrapperCaptureResult] =
    // outputRoot: reserved for 42-02 dispatcher integration; temp dirs are filesystem-temp regardless.
    val _ = outputRoot
    // TODO(42-02): activate typeAliasFallback retry path (mirrors legacy lines 199-258);
    // signature already includes inlineClasses + wrapperFileNameFor for the activation.
    val _ = (typeAliasFallback, inlineClasses, wrapperFileNameFor)

    if wrapperFiles.isEmpty || extensionFiles.isEmpty then
      Left(SkipReason.TastyEmissionFailed("emitWithWrappers called with empty wrapperFiles or extensionFiles"))
    else emitTwoPass(wrapperFiles, extensionFiles, classpath, retainOutput)

  /**
   * Internal: orchestrates the two-pass Driver invocations. Extracted from `emitWithWrappers` to
   * keep nesting depth shallow (scalafmt scala3-dialect parser limit) and the cleanup discipline
   * uniform across success + both-failure paths.
   */
  private def emitTwoPass(
    wrapperFiles: Map[String, String],
    extensionFiles: Map[String, String],
    classpath: String,
    retainOutput: Boolean,
  ): Either[SkipReason, WrapperCaptureResult] =
    val tmpWrappersSrc = Files.createTempDirectory("kettle-emit-wrappers-src")
    val tmpWrappersOut = Files.createTempDirectory("kettle-emit-wrappers-out")
    val tmpExtSrc = Files.createTempDirectory("kettle-emit-ext-src")
    val tmpExtOut = Files.createTempDirectory("kettle-emit-ext-out")

    def cleanCaptures(): Unit =
      PathUtil.deleteDirRecursive(tmpWrappersOut)
      PathUtil.deleteDirRecursive(tmpExtOut)

    try
      runWrapperPass(wrapperFiles, classpath, tmpWrappersSrc, tmpWrappersOut) match
        case Left(reason) =>
          cleanCaptures()
          Left(reason)
        case Right(()) =>
          runExtensionPass(extensionFiles, classpath, tmpWrappersOut, tmpExtSrc, tmpExtOut) match
            case Left(reason) =>
              cleanCaptures()
              Left(reason)
            case Right(()) =>
              if !retainOutput then cleanCaptures()
              Right(WrapperCaptureResult(tmpWrappersOut, tmpExtOut))
    finally
      PathUtil.deleteDirRecursive(tmpWrappersSrc)
      PathUtil.deleteDirRecursive(tmpExtSrc)

  /** Internal: writes wrapper sources, runs Driver into tmpWrappersOut. Right(()) on success. */
  private def runWrapperPass(
    wrapperFiles: Map[String, String],
    classpath: String,
    tmpWrappersSrc: Path,
    tmpWrappersOut: Path,
  ): Either[SkipReason, Unit] =
    val wrapperSourceFiles = wrapperFiles.toList
      .filter(_._1.endsWith(".scala"))
      .map: (name, content) =>
        val path = tmpWrappersSrc.resolve(name)
        Files.createDirectories(path.getParent)
        Files.writeString(path, content)
        path

    if wrapperSourceFiles.isEmpty then
      Left(SkipReason.TastyEmissionFailed("emitWithWrappers: no .scala wrapper sources to compile"))
    else runWrapperDriver(wrapperSourceFiles, classpath, tmpWrappersOut)

  /** Internal: invokes Driver for the wrapper pass; one-liner extracted for scalafmt parser. */
  private def runWrapperDriver(
    wrapperSourceFiles: List[Path],
    classpath: String,
    tmpWrappersOut: Path,
  ): Either[SkipReason, Unit] =
    val errors = scala.collection.mutable.ListBuffer.empty[Diagnostic]
    val reporter = new SimpleReporter:
      def report(d: Diagnostic): Unit =
        if d.level() == Diagnostic.ERROR then errors += d

    val args = Array(
      "-classpath",
      classpath,
      "-d",
      tmpWrappersOut.toString,
    ) ++ wrapperSourceFiles.map(_.toString)

    val driverThrew =
      try
        new Driver().process(args, reporter, null)
        None
      catch case t: Throwable => Some(t)

    driverThrew match
      case Some(t) =>
        Left(SkipReason.TastyEmissionFailed(s"driver infrastructure failure (wrapper pass): ${t.getMessage}"))
      case None if errors.nonEmpty =>
        val detail = errors.take(3).map(_.message).mkString("; ")
        Left(SkipReason.TastyEmissionFailed(s"wrapper pass reported ${errors.size} error(s): $detail"))
      case None => Right(())

  /**
   * Internal: writes extension sources, runs Driver against APPENDED tmpWrappersOut classpath
   *  (Pitfall 8) into tmpExtOut. Right(()) on success.
   */
  private def runExtensionPass(
    extensionFiles: Map[String, String],
    classpath: String,
    tmpWrappersOut: Path,
    tmpExtSrc: Path,
    tmpExtOut: Path,
  ): Either[SkipReason, Unit] =
    val extSourceFiles = extensionFiles.toList
      .filter(_._1.endsWith(".scala"))
      .map: (name, content) =>
        val path = tmpExtSrc.resolve(name)
        Files.createDirectories(path.getParent)
        Files.writeString(path, content)
        path

    if extSourceFiles.isEmpty then
      Left(SkipReason.TastyEmissionFailed("emitWithWrappers: no .scala extension sources to compile"))
    else runExtensionDriver(extSourceFiles, classpath, tmpWrappersOut, tmpExtOut)

  /** Internal: invokes Driver for the extension pass with APPEND-augmented classpath (Pitfall 8). */
  private def runExtensionDriver(
    extSourceFiles: List[Path],
    classpath: String,
    tmpWrappersOut: Path,
    tmpExtOut: Path,
  ): Either[SkipReason, Unit] =
    val errors = scala.collection.mutable.ListBuffer.empty[Diagnostic]
    val reporter = new SimpleReporter:
      def report(d: Diagnostic): Unit =
        if d.level() == Diagnostic.ERROR then errors += d

    // Pitfall 8: APPEND tmpWrappersOut to effectiveCp (mirror legacy line 305 verbatim).
    val effectiveCp = classpath
    val extCp = effectiveCp + java.io.File.pathSeparator + tmpWrappersOut.toString
    val args = Array(
      "-classpath",
      extCp,
      "-d",
      tmpExtOut.toString,
    ) ++ extSourceFiles.map(_.toString)

    val driverThrew =
      try
        new Driver().process(args, reporter, null)
        None
      catch case t: Throwable => Some(t)

    driverThrew match
      case Some(t) =>
        Left(SkipReason.TastyEmissionFailed(s"driver infrastructure failure (extension pass): ${t.getMessage}"))
      case None if errors.nonEmpty =>
        val detail = errors.take(3).map(_.message).mkString("; ")
        Left(SkipReason.TastyEmissionFailed(s"extension pass reported ${errors.size} error(s): $detail"))
      case None => Right(())
