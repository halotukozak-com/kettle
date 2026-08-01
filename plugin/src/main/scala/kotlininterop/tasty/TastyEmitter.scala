package kotlininterop.tasty

import kotlininterop.{InlineClassInfo, SkipReason}

import java.nio.file.Path

/**
 * Phase 41-02 (DUAL-01): orchestrator over `DriverEmissionHarness.emit`.
 *
 * Consumes the same `validatedFiles: Map[String, String]` map that the legacy SourceWriter
 * consumes (output of GeneratorMain Step 5b compile-test validation). For each file (or chunk
 * of files), invokes `DriverEmissionHarness.emit(...)` once and aggregates the result.
 *
 * Chunking strategy: ONE-FILE-PER-EMIT. Each entry of the validatedFiles map becomes a single
 * Driver invocation with retainOutput=true. The harness produces one captured outDir per call.
 * Per-file is the simplest correct strategy; later phases (Phase 42 wrapper-extension two-phase,
 * Phase 44 parity coverage) may revise the chunking. Keeping per-file here keeps the failure
 * mode crisp: a single bad file produces a single Left, not a cascade.
 *
 * Performance trade-off: spinning up Driver per file is slow but bounded. Phase 44 will
 * optimize once the parity surface is proven. v3.0 correctness > speed (per PROJECT.md).
 *
 * MUST NOT import from `kotlininterop.legacy.*` (NoLegacyImportsFromTastyTest enforces).
 */
object TastyEmitter:

  /**
   * Drive each (fileName -> content) pair through DriverEmissionHarness; return per-file results.
   *
   * @param files       map of (relative-path -> content); only `.scala` entries are emitted.
   *                    Non-`.scala` entries are silently skipped (NOT counted as failures —
   *                    e.g. compile-failures.txt is filtered out at this layer).
   * @param classpath   pre-built `-classpath` string. Must include scala3-library + Kotlin jars +
   *                    any wrapper-output dirs. Caller (GeneratorMain) supplies the same cp it
   *                    feeds to legacy.CompileTestHarness in Step 5b.
   * @param outputRoot  retained for future use (Phase 42 may relocate captured artifacts under
   *                    this root). In Plan 41-02, captured paths come from temp dirs created
   *                    by DriverEmissionHarness; outputRoot is currently informational and
   *                    ignored at the emit-call layer. Logged for observability.
   * @param inlineClasses      Phase 42-02 (WRAP-02): known inline classes. When non-empty AND
   *                           `files` contains `_wrapper.scala`-suffixed entries, dispatches to
   *                           `DriverEmissionHarness.emitWithWrappers` for the whole batch instead
   *                           of the Phase 41-02 per-file loop. Default `Nil` (no-op — Phase 41-02
   *                           single-pass behavior preserved).
   * @param typeAliasFallback  Threaded into `emitWithWrappers` when the wrapper-detection dispatcher
   *                           fires. Default `_ => None`.
   * @param wrapperFileNameFor Threaded into `emitWithWrappers` when the wrapper-detection dispatcher
   *                           fires. Default `_ => ""`.
   * @return            Seq of Either. Phase 41-02 single-pass mode: one per `.scala` entry processed;
   *                    success carries the captured outDir Path (caller responsible for cleanup via
   *                    Using.resource). Phase 42-02 wrapper-dispatch mode: on success, unwraps the
   *                    single `WrapperCaptureResult` into TWO `Right(Path)` entries
   *                    `Seq(Right(wrapperPath), Right(extensionPath))` — preserves the existing
   *                    `GeneratorMain.relocateCaptures` contract (walks each `Right` path). TODO
   *                    (Phase 44 PARITY-02): this unwrapping doubles tasty-side counts vs source-side
   *                    in DivergenceReport (one wrapper-extension capture -> 2 Rights in the seq, but
   *                    corresponds to 1 wrapper batch + 1 extension batch in source-side accounting).
   *                    Phase 44 must adjust DivergenceReport to count CaptureResults rather than
   *                    per-path Rights for parity comparison.
   */
  def emitAll(
    files: Map[String, String],
    classpath: String,
    outputRoot: Path,
    inlineClasses: List[InlineClassInfo] = Nil,
    typeAliasFallback: InlineClassInfo => Option[String] = _ => None,
    wrapperFileNameFor: InlineClassInfo => String = _ => "",
  ): Seq[Either[SkipReason, Path]] =
    val WrapperFilenameSuffix = "_wrapper.scala"
    val (wrapperEntries, extensionEntries) = files.partition(_._1.endsWith(WrapperFilenameSuffix))
    val hasWrappers = wrapperEntries.nonEmpty && extensionEntries.nonEmpty && inlineClasses.nonEmpty

    if hasWrappers then
      System.err.println(
        s"[kotlin-interop] TastyEmitter.emitAll: wrapper-extension two-pass " +
          s"(${wrapperEntries.size} wrappers, ${extensionEntries.size} extensions, outputRoot=$outputRoot)",
      )
      DriverEmissionHarness.emitWithWrappers(
        wrapperFiles = wrapperEntries,
        extensionFiles = extensionEntries.filter(_._1.endsWith(".scala")),
        classpath = classpath,
        outputRoot = outputRoot,
        retainOutput = true,
        typeAliasFallback = typeAliasFallback,
        inlineClasses = inlineClasses,
        wrapperFileNameFor = wrapperFileNameFor,
      ) match
        case Right(WrapperCaptureResult(wp, ep)) => Seq(Right(wp), Right(ep))
        case Left(reason) => Seq(Left(reason))
    else if files.isEmpty then
      System.err.println(s"[kotlin-interop] TastyEmitter.emitAll: no files to emit (outputRoot=$outputRoot)")
      Nil
    else
      val scalaEntries = files.filter(_._1.endsWith(".scala"))
      System.err.println(
        s"[kotlin-interop] TastyEmitter.emitAll: ${scalaEntries.size} .scala file(s) (outputRoot=$outputRoot)",
      )
      scalaEntries.toSeq.map: (name, content) =>
        DriverEmissionHarness.emit(
          files = Map(name -> content),
          classpath = classpath,
          retainOutput = true,
        )
