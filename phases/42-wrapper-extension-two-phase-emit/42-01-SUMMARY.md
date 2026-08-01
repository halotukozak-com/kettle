---
phase: 42-wrapper-extension-two-phase-emit
plan: 01
subsystem: tasty-emission
tags: [scala3, dotty-driver, tasty, wrapper-extension, two-phase-compile]

# Dependency graph
requires:
  - phase: 40-tastyemitter-skeleton-driveremissionharness
    provides: "DriverEmissionHarness.emit single-pass Driver-harvest entry point + SkipReason.TastyEmissionFailed"
provides:
  - "WrapperCaptureResult(wrapperPath: Path, extensionPath: Path) case class"
  - "DriverEmissionHarness.emitWithWrappers two-phase (wrapper-then-extension) Driver-harvest entry point with locked-final 8-parameter signature"
  - "4-case munit smoke suite validating positive capture, retention, deletion, and classpath-augmentation (Pitfall 8) behavior"
affects: [42-02-dispatcher-wiring, 42-03-round-trip-regression-guard]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Two-pass Driver.process() invocation: wrapper pass writes to tmpWrappersOut, extension pass compiles against effectiveCp + File.pathSeparator + tmpWrappersOut.toString (APPEND order, Pitfall 8)"
    - "Locked-final signature declared up front with inert callback parameters (typeAliasFallback, inlineClasses, wrapperFileNameFor) carrying safe no-op defaults; later plans activate behavior without breaking the signature"
    - "Internal helper extraction (emitTwoPass/runWrapperPass/runWrapperDriver/runExtensionPass/runExtensionDriver) to keep indentation shallow enough for scalafmt's scala3-dialect parser"

key-files:
  created:
    - plugin/src/main/scala/kotlininterop/tasty/WrapperCaptureResult.scala
    - plugin/src/test/scala/kotlininterop/tasty/DriverEmissionHarnessWrappersTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala

key-decisions:
  - "emitWithWrappers signature locked-final at this plan (8 params: wrapperFiles, extensionFiles, classpath, outputRoot, retainOutput, typeAliasFallback, inlineClasses, wrapperFileNameFor) so Plan 42-02 can activate the callback behavior without a signature-breaking change"
  - "outputRoot parameter accepted but unused in the body (temp dirs remain filesystem-temp); reserved for 42-02 dispatcher integration per CONTEXT.md"
  - "Failure path always cleans BOTH wrapper + extension temp output dirs (no partial-capture artifact is ever retained); success path only skips cleanup when retainOutput=true"
  - "emit() method body flattened into private helpers (noSourcesEmpty/runEmitDriver) as a Rule-3 blocking-issue auto-fix to satisfy the scalafmt-3.10.7 scala3-dialect parser once tasty/*.scala files entered scalafmt's check-set; behavior verified unchanged (DriverEmissionHarnessTest 7/7 still green)"

patterns-established:
  - "Pitfall 8 verifier: grep for the literal APPEND-order expression (effectiveCp + pathSeparator + tmpWrappersOut.toString) as a regression guard against accidental PREPEND reordering"

requirements-completed: [WRAP-01]

# Metrics
duration: 15min
completed: 2026-08-01
---

# Phase 42 Plan 01: Wrapper-Extension Two-Phase Emit Entry Point Summary

**Ported the v2.6 wrapper-then-extension two-pass Driver-harvest mechanics into `DriverEmissionHarness.emitWithWrappers`, closing WRAP-01 with a locked-final 8-parameter signature and a 4-case munit smoke suite.**

## Performance

- **Duration:** ~15 min active work across two sessions (Tasks 1-2 executed 2026-05-06; Task 3 + verification completed 2026-08-01 after a session gap — no work was lost, git history confirms Tasks 1-2 already committed and green)
- **Started:** 2026-05-06T12:32:05+02:00 (Task 1 commit)
- **Completed:** 2026-08-01T09:07:06+02:00 (Task 3 commit)
- **Tasks:** 3/3
- **Files modified:** 3 (1 created + 1 modified in main; 1 created in test)

## Accomplishments
- `WrapperCaptureResult(wrapperPath: Path, extensionPath: Path)` case class added at `kotlininterop.tasty.WrapperCaptureResult`
- `DriverEmissionHarness.emitWithWrappers` two-phase entry point: Pass-1 compiles `wrapperFiles` into `tmpWrappersOut`; Pass-2 compiles `extensionFiles` against `effectiveCp + File.pathSeparator + tmpWrappersOut.toString` (Pitfall 8 — APPEND order verified via grep) into `tmpExtOut`
- Locked-final signature (all 8 parameters, including inert `typeAliasFallback`/`inlineClasses`/`wrapperFileNameFor` callbacks with safe no-op defaults) declared so Plan 42-02 can activate callback behavior without a signature change
- 4-case `DriverEmissionHarnessWrappersTest` smoke suite: positive 2-pass capture, retention on `retainOutput=true`, deletion on `retainOutput=false`, and a classpath-augmentation reachability proof (extension file imports a type defined only in the wrapper file — Pass-2 only succeeds if Pitfall 8 augmentation is wired correctly)
- Existing `DriverEmissionHarness.emit` (Phase 40 single-pass path) behavior preserved verbatim — 7/7 still green

## Task Commits

Each task was committed atomically (Tasks 1-2 executed in a prior session; Task 3 completed this session):

1. **Task 1: WrapperCaptureResult case class** - `0a3a943` (feat)
   - Rule-3 auto-fix folded in immediately after: `8e2e274` (chore) — flattened `emit()` body into private helpers to satisfy scalafmt-3.10.7 scala3-dialect parser once tasty/*.scala entered scalafmt's check-set (pre-existing formatting issue surfaced by the new file, not a behavior change)
2. **Task 2: DriverEmissionHarness.emitWithWrappers two-phase entry point** - `32c45a2` (feat)
3. **Task 3: DriverEmissionHarnessWrappersTest — 4 munit cases** - `1ceefd2` (test)

**Plan metadata:** (this commit) - `docs(42-01): complete plan`

## Files Created/Modified
- `plugin/src/main/scala/kotlininterop/tasty/WrapperCaptureResult.scala` - Two-field capture-result case class (wrapperPath, extensionPath)
- `plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala` - New `emitWithWrappers` method (+ private helpers `emitTwoPass`, `runWrapperPass`, `runWrapperDriver`, `runExtensionPass`, `runExtensionDriver`); existing `emit` method preserved verbatim (body restructured into `noSourcesEmpty`/`runEmitDriver` helpers for scalafmt compatibility, no behavior change)
- `plugin/src/test/scala/kotlininterop/tasty/DriverEmissionHarnessWrappersTest.scala` - 4 munit cases covering positive capture, retention, deletion, and classpath-augmentation reachability

## Decisions Made
- Locked the full 8-parameter `emitWithWrappers` signature at this plan (rather than adding parameters incrementally across 42-01/42-02) so the callback-parameter contract in 42-CONTEXT.md holds — Plan 42-02 activates `typeAliasFallback`/`inlineClasses`/`wrapperFileNameFor` behavior without a signature-breaking change
- `outputRoot: Path` accepted but intentionally unused in the 42-01 body (documented inline with a comment) — temp dirs remain filesystem-temp regardless; reserved for the 42-02 dispatcher integration
- Cleanup discipline: failure on either pass always deletes BOTH wrapper + extension output dirs (no partial artifact worth retaining); success path retains both or deletes both atomically per `retainOutput`

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Flattened `emit()` body for scalafmt-3.10.7 parser compatibility**
- **Found during:** Task 1 (immediately after adding `WrapperCaptureResult.scala`, which brought `tasty/*.scala` into scalafmt's git-aware check-set)
- **Issue:** `sbt scalafmtCheckAll` failed on the pre-existing `DriverEmissionHarness.emit` body with "[dialect scala3] outdent expected but else found" at a multi-line indented if/then/else nested inside a `try` block. The dotty compiler accepted the original layout fine — this was purely a scalafmt-3.10.7 scala3-dialect parser limitation, exposed only once the changeset added a new file under `tasty/` that forced scalafmt to include `DriverEmissionHarness.scala` in its check-set.
- **Fix:** Extracted the two if/else arms into private helpers `noSourcesEmpty` and `runEmitDriver`, keeping the top-level `emit` body to a single-line if/then/else inside the `try`. Behavior preserved verbatim.
- **Files modified:** `plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala`
- **Verification:** `DriverEmissionHarnessTest` 7/7 still green; `sbt scalafmtCheckAll` exits 0
- **Committed in:** `8e2e274` (chore, prior session)

---

**Total deviations:** 1 auto-fixed (1 blocking — scalafmt parser compatibility)
**Impact on plan:** Necessary to keep the build green after the new file entered scalafmt's scope; no behavior change to `emit()`, no scope creep.

## Issues Encountered
This plan was executed across two sessions with a multi-week gap between them (Tasks 1-2 committed 2026-05-06; no SUMMARY.md had been written yet). At the start of this session, git history was inspected first (`git log --oneline`, `git status`, direct reads of `WrapperCaptureResult.scala` and `DriverEmissionHarness.scala`) to confirm Tasks 1-2 were already fully implemented and matched the plan's locked-final signature and Pitfall-8 contract before proceeding — no rework was needed. Only Task 3 (the test file) and the missing SUMMARY.md remained.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `emitWithWrappers` is ready for Plan 42-02 to wire into the `TastyEmitter.emitAll` dispatcher and activate the `typeAliasFallback`/`inlineClasses`/`wrapperFileNameFor` callbacks without touching the signature
- Plan 42-03 (round-trip regression guard) can build directly on the `WrapperCaptureResult` two-path capture contract
- All phase-level verification green: `NoLegacyImportsFromTastyTest` 4/4, `MilestoneGateTest` 11/11, `DriverEmissionHarnessTest` 7/7, `DualEmitWiringTest` 5/5, full `plugin/test` 411/411 (407 baseline + 4 net new, 0 regressions), `sbt scalafmtCheckAll` exits 0

---
*Phase: 42-wrapper-extension-two-phase-emit*
*Completed: 2026-08-01*

## Self-Check: PASSED

All claimed files exist on disk (WrapperCaptureResult.scala, DriverEmissionHarness.scala,
DriverEmissionHarnessWrappersTest.scala, 42-01-SUMMARY.md) and all 4 referenced commit hashes
(0a3a943, 8e2e274, 32c45a2, 1ceefd2) are present in git history.
