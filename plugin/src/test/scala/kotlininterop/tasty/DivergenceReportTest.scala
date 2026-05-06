package kotlininterop.tasty

import kotlininterop.SkipReason

import java.nio.file.Paths

/**
 * Phase 41-02 (DUAL-04) RED→GREEN test for `DivergenceReport.format`.
 *
 * Asserts the frozen output format used by the dual-emit divergence summary.
 * Phase 45 cutover criterion will grep these lines — the leading
 * `[KETTLE-DUAL-EMIT] divergence-report` prefix is the stable anchor.
 *
 * Six cases cover:
 *   - equal counts (no divergence)
 *   - source > tasty (positive delta, 1 categorical-divergence)
 *   - tasty > source (negative delta, 1 categorical-divergence)
 *   - all-zeros edge case
 *   - disjoint categories (divergence == 2)
 *   - frozen-prefix invariant (first line starts with `[KETTLE-DUAL-EMIT] divergence-report`)
 */
class DivergenceReportTest extends munit.FunSuite:

  private val somePath = Paths.get("/tmp/dummy")

  test("Equal counts, no skips → 0 delta, 0 divergence"):
    val report = DivergenceReport.format(
      sourceEmitCount = 2,
      sourceSkips = Nil,
      tastyResults = Seq(Right(somePath), Right(somePath)),
    )
    assert(report.contains("source-emit-count: 2"), report)
    assert(report.contains("tasty-emit-count: 2"), report)
    assert(report.contains("delta: 0"), report)
    assert(report.contains("categorical-divergence: 0"), report)

  test("Source > tasty → positive delta, 1 categorical-divergence"):
    val report = DivergenceReport.format(
      sourceEmitCount = 3,
      sourceSkips = Nil,
      tastyResults = Seq(
        Right(somePath),
        Right(somePath),
        Left(SkipReason.TastyEmissionFailed("driver error")),
      ),
    )
    assert(report.contains("source-emit-count: 3"), report)
    assert(report.contains("tasty-emit-count: 2"), report)
    assert(report.contains("delta: 1"), report)
    assert(report.contains("TastyEmissionFailed: 1"), report)
    assert(report.contains("categorical-divergence: 1"), report)

  test("Tasty > source → negative delta, 1 categorical-divergence"):
    val report = DivergenceReport.format(
      sourceEmitCount = 1,
      sourceSkips = List(SkipReason.CompileTestFailure("legacy compile error")),
      tastyResults = Seq(Right(somePath), Right(somePath)),
    )
    assert(report.contains("source-emit-count: 1"), report)
    assert(report.contains("tasty-emit-count: 2"), report)
    assert(report.contains("delta: -1"), report)
    assert(report.contains("CompileTestFailure: 1"), report)
    assert(report.contains("categorical-divergence: 1"), report)

  test("All zeros edge case"):
    val report = DivergenceReport.format(
      sourceEmitCount = 0,
      sourceSkips = Nil,
      tastyResults = Nil,
    )
    assert(report.contains("source-emit-count: 0"), report)
    assert(report.contains("tasty-emit-count: 0"), report)
    assert(report.contains("delta: 0"), report)
    assert(report.contains("source-skip-categories: {}"), report)
    assert(report.contains("tasty-skip-categories: {}"), report)
    assert(report.contains("categorical-divergence: 0"), report)

  test("Disjoint categories → divergence == 2"):
    val report = DivergenceReport.format(
      sourceEmitCount = 0,
      sourceSkips = List(
        SkipReason.CompileTestFailure("a"),
        SkipReason.CompileTestFailure("b"),
      ),
      tastyResults = Seq(
        Left(SkipReason.TastyEmissionFailed("c")),
        Right(somePath),
      ),
    )
    assert(report.contains("CompileTestFailure: 2"), report)
    assert(report.contains("TastyEmissionFailed: 1"), report)
    assert(report.contains("categorical-divergence: 2"), report)

  test("Format starts with frozen prefix [KETTLE-DUAL-EMIT] divergence-report"):
    val report = DivergenceReport.format(0, Nil, Nil)
    val firstLine = report.linesIterator.next()
    assert(
      firstLine.startsWith("[KETTLE-DUAL-EMIT] divergence-report"),
      s"first line must start with frozen prefix, got: $firstLine",
    )
