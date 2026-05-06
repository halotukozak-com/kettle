package kotlininterop.tasty

import kotlininterop.SkipReason

import java.nio.file.Path

/**
 * Phase 41-02 (DUAL-04): pure helper that computes + formats the dual-emit divergence summary.
 *
 * Output format frozen — Phase 45 cutover criterion will grep these lines. Prefix
 * `[KETTLE-DUAL-EMIT] divergence-report` is the stable anchor.
 *
 * Inputs:
 *   - sourceEmitCount: count of .scala files written by legacy SourceWriter (= validatedFiles.size)
 *   - sourceSkips:     skip reasons accumulated on the legacy path (compile-test failures + verifier ambiguous + generator skips)
 *   - tastyResults:    Seq[Either[SkipReason, Path]] from TastyEmitter.emitAll
 *
 * Lives under `kotlininterop.tasty.*` because the divergence report is conceptually part of
 * the dual-emit instrumentation. Imports SkipReason (shared layer) only — Phase 39 boundary
 * preserved (NoLegacyImportsFromTastyTest enforces).
 */
object DivergenceReport:

  /**
   * Compute and return the multi-line divergence summary. Caller prints it to stderr.
   *
   * Format (frozen — Phase 45 grep target):
   * ```
   * [KETTLE-DUAL-EMIT] divergence-report (informational, non-gating):
   *   source-emit-count: N
   *   tasty-emit-count: M
   *   delta: K
   *   source-skip-categories: { Cat1: n, Cat2: m }
   *   tasty-skip-categories: { Cat3: x }
   *   categorical-divergence: D reasons differ between paths
   * ```
   */
  def format(
    sourceEmitCount: Int,
    sourceSkips: List[SkipReason],
    tastyResults: Seq[Either[SkipReason, Path]],
  ): String =
    val tastyEmitCount = tastyResults.count(_.isRight)
    val tastySkips = tastyResults.collect:
      case Left(reason) => reason
    val delta = sourceEmitCount - tastyEmitCount

    val sourceCats = categoryHistogram(sourceSkips)
    val tastyCats = categoryHistogram(tastySkips.toList)

    // Categorical divergence: number of category names that appear in only one of the two paths
    val sourceOnly = sourceCats.keySet.diff(tastyCats.keySet)
    val tastyOnly = tastyCats.keySet.diff(sourceCats.keySet)
    val divergence = sourceOnly.size + tastyOnly.size

    val sb = StringBuilder()
    sb.append("[KETTLE-DUAL-EMIT] divergence-report (informational, non-gating):\n")
    sb.append(s"  source-emit-count: $sourceEmitCount\n")
    sb.append(s"  tasty-emit-count: $tastyEmitCount\n")
    sb.append(s"  delta: $delta\n")
    sb.append(s"  source-skip-categories: ${formatHistogram(sourceCats)}\n")
    sb.append(s"  tasty-skip-categories: ${formatHistogram(tastyCats)}\n")
    sb.append(s"  categorical-divergence: $divergence reasons differ between paths")
    sb.toString

  private def categoryHistogram(skips: List[SkipReason]): Map[String, Int] =
    skips
      .groupBy(_.getClass.getSimpleName.stripSuffix("$"))
      .view
      .mapValues(_.size)
      .toMap

  private def formatHistogram(hist: Map[String, Int]): String =
    if hist.isEmpty then "{}"
    else
      val entries = hist.toList
        .sortBy(-_._2)
        .map: (k, v) =>
          s"$k: $v"
      entries.mkString("{ ", ", ", " }")
