package kotlininterop.testutil

/**
 * Phase 41-03 (DUAL-03): JVM-wide lock guarding mutations of `sys.props` and `System.err`
 * during test runs.
 *
 * Background: munit runs cases in parallel by default. Several test suites
 * (`EmitModeTest`, `GeneratorMainEmitModeReadTest`, `DualEmitWiringTest`,
 * `SbtTastyTaskSmokeTest`) need to swap `System.err` and/or `sys.props
 * .put("kotlinInteropEmitMode", ...)` to capture stderr from production code that uses
 * `System.err.println` directly. Each suite originally held its own private lock —
 * sufficient for within-suite parallelism but insufficient for cross-suite
 * parallelism (sbt may interleave cases across suites in the same JVM).
 *
 * Symptom of the cross-suite race: a `DualEmitWiringTest` case captures stderr that
 * was redirected away by an in-flight `SbtTastyTaskSmokeTest` case (or vice versa),
 * producing empty/wrong captures and intermittent CI failures.
 *
 * Plan 41-01's per-suite-lock escape hatch: "If cross-suite races emerge later, a
 * shared `kotlininterop.testutil` lock can be promoted." This object is that promotion.
 *
 * Usage:
 * {{{
 *   JvmGlobalLock.synchronized:
 *     val original = System.err
 *     System.setErr(ps)
 *     try body
 *     finally System.setErr(original)
 * }}}
 */
object JvmGlobalLock
