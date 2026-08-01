---
phase: 42-wrapper-extension-two-phase-emit
plan: 02
subsystem: tasty-generation
tags: [scala3, dotty-driver, tasty, wrapper-extension, type-alias-fallback, kotlin-interop]

# Dependency graph
requires:
  - phase: 42-01
    provides: "DriverEmissionHarness.emitWithWrappers locked-final 8-param signature with inert typeAliasFallback/inlineClasses/wrapperFileNameFor callbacks; WrapperCaptureResult case class"
provides:
  - "Active typeAliasFallback retry path in DriverEmissionHarness.emitWithWrappers (WRAP-02 closed)"
  - "TastyEmitter.emitAll wrapper-detection dispatcher (_wrapper.scala suffix heuristic)"
  - "GeneratorMain Tasty + Both arms wired to WrapperGenerator.renderTypeAliasFallback + fileNameFor via closures"
  - "WrapperFallbackHarvestTest 3-case regression suite"
affects: [42-03, 44-parity-coverage]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Callback-closure boundary bridge: GeneratorMain (shared kotlininterop.* package) imports both legacy.WrapperGenerator and tasty.TastyEmitter, threading InlineClassInfo => Option[String] / InlineClassInfo => String closures across the Phase 39 boundary without tasty/* ever importing legacy.*"
    - "Two-tier error collection: runWrapperDriverCollecting returns raw List[Diagnostic] instead of pre-aggregating into a single SkipReason, so the caller can group-by-file for fallback substitution while still surfacing driver-thrown Throwables as an immediate Left"

key-files:
  created:
    - plugin/src/test/scala/kotlininterop/tasty/WrapperFallbackHarvestTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala
    - plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala

key-decisions:
  - "emitWithWrappers method signature stayed byte-for-byte identical to the Plan 42-01 lock — only the wrapper-failure branch body changed (grouping-by-file, substitution, recompile, exhaustion classification)."
  - "TastyEmitter.emitAll unwraps a single WrapperCaptureResult into Seq(Right(wrapperPath), Right(extensionPath)) to preserve the existing GeneratorMain.relocateCaptures per-Right-path contract; this doubles tasty-side counts vs source-side in DivergenceReport (TODO Phase 44 PARITY-02 to count CaptureResults instead of per-path Rights)."
  - "GeneratorMain passes validatedFiles directly to TastyEmitter.emitAll (no `++ wrapperFiles` merge) because CompileTestHarness.validateWithWrappers already merges wrappers+extensions into cleanedFiles; double-merging would double-count wrapper entries."
  - "Harvest-path fallback retry treats exhaustion as Left(WrapperCompileFailed) — unlike legacy CompileTestHarness which swallows retry errors via a dummy reporter (compile-test there is best-effort); the TASTy emit path needs an explicit failure signal since there's no downstream compile-test net."

patterns-established:
  - "Wrapper-detection heuristic (`_wrapper.scala` filename suffix) partitions a merged files map back into wrapper vs extension entries at the TastyEmitter dispatcher boundary, avoiding the need for GeneratorMain to pass two separate maps."

requirements-completed: [WRAP-02]

# Metrics
duration: 11min
completed: 2026-08-01
---

# Phase 42 Plan 02: Wrapper Type-Alias Fallback Activation Summary

**Type-alias fallback retry now fires end-to-end on wrapper Pass-1 compile failure: GeneratorMain's legacy `WrapperGenerator.renderTypeAliasFallback` closure crosses the Phase 39 tasty/legacy boundary via callback parameters, `DriverEmissionHarness.emitWithWrappers` substitutes and recompiles in place, and `TastyEmitter.emitAll` auto-dispatches to the two-pass harness whenever `_wrapper.scala` files + inline classes are present.**

## Performance

- **Duration:** ~11 min (commit span)
- **Started:** 2026-08-01T09:22:00+02:00 (approx)
- **Completed:** 2026-08-01T09:33:45+02:00
- **Tasks:** 3
- **Files modified:** 3 (+ 1 created)

## Accomplishments
- `DriverEmissionHarness.emitWithWrappers` fallback retry path activated: wrapper compile errors are grouped by source file, mapped to `InlineClassInfo` via the injected `wrapperFileNameFor` callback, and substituted with `typeAliasFallback(ic)` content that is rewritten in-place and recompiled into the same `tmpWrappersOut` dir.
- Exhaustion (substitute content also fails to compile) correctly classifies as `Left(SkipReason.WrapperCompileFailed(className, detail))`, distinct from the `TastyEmissionFailed` used when no fallback is available at all.
- `TastyEmitter.emitAll` gained a wrapper-detection dispatcher: when the input map contains `_wrapper.scala`-suffixed entries AND `inlineClasses` is non-empty, the whole batch routes through `DriverEmissionHarness.emitWithWrappers` in one call instead of the Phase 41-02 per-file loop; the Phase 41-02 single-pass behavior is preserved verbatim as the else-branch (default no-op callbacks — zero regression).
- `GeneratorMain` Tasty + Both arms now pass the `renderTypeAliasFallback` + `fileNameFor` closures (bridging `legacy.WrapperGenerator` into the tasty layer without breaching `NoLegacyImportsFromTastyTest`), and pass `validatedFiles` directly (no double-merge).
- New `WrapperFallbackHarvestTest` (3 munit cases) exercises fallback-fires, fallback-produces-working-extension-classfile, and fallback-exhaustion — all green on first run.

## Task Commits

Each task was committed atomically:

1. **Task 1: Activate typeAliasFallback retry in DriverEmissionHarness.emitWithWrappers** - `e4ea5c9` (feat)
2. **Task 2: TastyEmitter.emitAll wrapper-detection dispatcher + GeneratorMain callback wiring** - `995732a` (feat)
3. **Task 3: WrapperFallbackHarvestTest — 3 munit cases** - `7bd36e0` (test; also carries a scalafmt reformat of Task 1's file — see Deviations)

_Note: no TDD RED→GREEN split was used per-commit; each task's implementation + verification was validated together before a single commit, consistent with the plan's "auto" task type (tdd="true" markers in the plan describe the behavior-first read/verify discipline, not a strict separate test-then-impl commit pair)._

## Files Created/Modified
- `plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala` - Fallback retry path: `attemptFallbackRetry`, `retryWithSubstitutes`, `runWrapperDriverCollecting`, `writeWrapperSources` helpers added; `runWrapperPass`/`emitTwoPass`/`emitWithWrappers` thread the 3 callback params through
- `plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala` - `emitAll` gains `inlineClasses`/`typeAliasFallback`/`wrapperFileNameFor` optional params + `_wrapper.scala`-suffix dispatcher branch
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` - Tasty + Both arms build and pass the `typeAliasFallback`/`wrapperFileNameFor` closures bridging `legacy.WrapperGenerator`
- `plugin/src/test/scala/kotlininterop/tasty/WrapperFallbackHarvestTest.scala` - 3 new munit cases (fallback fires, type-alias emits, exhaustion)

## Decisions Made
See `key-decisions` in frontmatter above. Summary: signature stability preserved, count-inflation TODO deferred explicitly to Phase 44 PARITY-02, `validatedFiles` passed unmerged, and harvest-path exhaustion is a hard failure (unlike legacy's best-effort swallow).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] scalafmt line-wrap reformat of DriverEmissionHarness.scala**
- **Found during:** Task 3 (running `sbt scalafmtCheckAll` per the plan's phase-level verification)
- **Issue:** Several lines introduced in Task 1's `attemptFallbackRetry`/`retryWithSubstitutes` helpers exceeded the project's `maxColumn = 120` scalafmt setting (long `SkipReason.WrapperCompileFailed(...)` constructor calls with interpolated detail strings).
- **Fix:** Ran `sbt scalafmtAll`; the tool re-wrapped the affected multi-argument calls across additional lines. No logic changed — verified via full re-run of `DriverEmissionHarnessWrappersTest`, `DriverEmissionHarnessTest`, and `WrapperFallbackHarvestTest` (all green) plus `sbt scalafmtCheckAll` (clean) after the fix.
- **Files modified:** `plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala`
- **Verification:** `sbt scalafmtCheckAll` exits 0; `sbt plugin/test` 414/414 green.
- **Committed in:** `7bd36e0` (folded into Task 3 commit since it was discovered during Task 3's verification step and touches only whitespace/line-wrapping in the Task 1 file)

---

**Total deviations:** 1 auto-fixed (1 blocking/formatting)
**Impact on plan:** Zero behavioral impact — purely mechanical scalafmt re-wrap required to satisfy the plan's `sbt scalafmtCheckAll` exit-0 gate. No scope creep.

## Issues Encountered
None beyond the scalafmt reformat above. The `DualEmitWiringTest` "Tasty mode" and "Both mode" cases exercise the new wrapper dispatcher end-to-end against the real kotlin-stdlib jar (triggering the known milestone-tracked "Cyclic reference" Driver-infrastructure-Throwable on UByte/UShort/ULong/UByteArray etc.) — this correctly short-circuits to `Left(TastyEmissionFailed(driver infrastructure failure...))` before the fallback logic even engages (Throwables bypass the Diagnostic-based fallback grouping by design), and all 5 DualEmitWiringTest cases still pass on log-line assertions.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- WRAP-02 closed. `emitWithWrappers` signature remains locked-final and unchanged from Plan 42-01 across this plan.
- Plan 42-03 (round-trip regression guard, WRAP-03) can proceed — the fallback-retry path and dispatcher wiring are now both active and covered by regression tests.
- TODO(Phase 44 PARITY-02) recorded in `must_haves.truths` (plan frontmatter) and in the `TastyEmitter.emitAll` docstring: the wrapper-dispatch mode's `Seq(Right(wrapperPath), Right(extensionPath))` unwrapping doubles tasty-side counts vs source-side in `DivergenceReport`; Phase 44 must adjust `DivergenceReport` to count `CaptureResult`s rather than per-path `Right`s for parity comparison.
- Test count: 411 (post 42-01) -> 414 (+3 net new; 0 regressions). `sbt scalafmtCheckAll` exits 0.

---
*Phase: 42-wrapper-extension-two-phase-emit*
*Completed: 2026-08-01*

## Self-Check: PASSED

All 4 created/modified files confirmed present on disk; all 3 task commits (e4ea5c9, 995732a, 7bd36e0) confirmed present in git history.
