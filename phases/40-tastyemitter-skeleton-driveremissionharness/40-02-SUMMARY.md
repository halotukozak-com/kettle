---
phase: 40-tastyemitter-skeleton-driveremissionharness
plan: 02
subsystem: tasty
tags: [driver-harvest, tasty-emission, harness-fork, copy-fork, retain-output, skip-reason]

# Dependency graph
requires:
  - phase: 40-tastyemitter-skeleton-driveremissionharness/40-01
    provides: tasty-core on Compile cp; tasty-query on Test cp; SkipReason.TastyEmissionFailed; PathUtil.deleteDirRecursive at parent-package layer
  - phase: 38-driver-harvest-spike
    provides: GO verdict; proven Driver-harvest pattern via DriverHarvestSpike (driverClasspath helper, synthesizeOneExtension trivial source)
  - phase: 39-module-split-+-package-marker
    provides: kotlininterop.tasty package boundary + NoLegacyImportsFromTastyTest invariant
provides:
  - kotlininterop.tasty.DriverEmissionHarness — capture-mode harness around dotty.tools.dotc.Driver.process()
  - emit(files, classpath, retainOutput=true) returning Either[SkipReason, Path]
  - 7 net new munit cases (positive capture + delete + 3 negative + output-shape + Using.resource)
affects: [41-dual-emit (DUAL-01..04 wires emit() into GeneratorMain), 42-wrapper-two-phase (WRAP-01..03 adds two-phase capture path), 44-parity-coverage (PARITY-04 round-trip parity tests)]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Copy-fork harness derivation (NOT shared-base extraction) — locked decision per Phase 40 CONTEXT.md; the two harnesses diverge in Phase 42's wrapper-extension two-phase path"
    - "retainOutput Boolean flag (default true = capture-by-default) toggles between capture-mode (caller owns cleanup via Using.resource) and legacy-mode (PathUtil.deleteDirRecursive on success)"
    - "Either[SkipReason, Path] return shape — Right carries captured outDir, Left carries SkipReason.TastyEmissionFailed(detail). Mirrors v2.5 STATE-01..07 per-invocation result-type convention"
    - "Always-cleanup tmpSrcDir in finally (no retain semantics for inputs); conditional-cleanup tmpOutDir only on the success path when retainOutput=true"
    - "Failure detail formatting: 'driver reported N error(s): msg1; msg2; msg3' (top-3 errors) for compile-error path; 'driver infrastructure failure: <msg>' for Throwable path — both grep-able prefixes for downstream diagnostics"

key-files:
  created:
    - plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala
    - plugin/src/test/scala/kotlininterop/tasty/DriverEmissionHarnessTest.scala
  modified: []

key-decisions:
  - "Always-clean tmpSrcDir, conditional-clean tmpOutDir — the source temp dir has no retain semantics (inputs are ephemeral); only the output dir benefits from the retainOutput flag because it holds the .tasty + .class deliverables"
  - "Failure paths cleanup tmpOutDir unconditionally — both Driver-throws and compile-errors branches deleteDirRecursive(tmpOutDir) before returning Left, so the filesystem doesn't accumulate failed-emit dirs regardless of retainOutput value"
  - "Failure detail caps at top-3 errors — full Driver error stream can be hundreds of messages; capping at 3 keeps SkipReason.TastyEmissionFailed.detail bounded and grep-friendly without losing the leading-cause signal"
  - "Test 7 uses Using.Releasable[Path] given to demonstrate the documented call-site cleanup contract — proves the 'caller responsible for cleanup when retainOutput=true' rule from CONTEXT.md is mechanically enforceable via the standard scala.util.Using API"
  - "Folded scalafmt rewrite of Task 1 into Task 2 commit — the rewrite was mechanical (.filter().map: chain reshape), no semantic change; folding into the test commit avoids a third fixup commit per kettle convention"

patterns-established:
  - "Capture-mode harness pattern: copy-fork the Driver-invocation skeleton, swap return type to Either[SkipReason, Path] with Right carrying captured outDir, add retainOutput Boolean to toggle cleanup-on-success — the same shape will be reused for the wrapper-two-phase path in Phase 42"
  - "Test discipline for capture-mode harnesses: positive (capture+delete both modes), negative (invalid source + 2 empty-input variants), output-shape (paired-emit base name match), call-site discipline (Using.resource cleanup) — 7 cases covers the full state space cheaply"

requirements-completed: [TASTY-03]

# Metrics
duration: 3m 54s
completed: 2026-05-05
---

# Phase 40 Plan 02: DriverEmissionHarness — Capture-Mode Driver Harness Summary

**`kotlininterop.tasty.DriverEmissionHarness` copy-forked from `legacy.CompileTestHarness.validate` with `retainOutput: Boolean = true` flag and `Either[SkipReason, Path]` return shape; 7 generous munit cases covering capture/delete/failure paths; Phase 39 boundary preserved.**

## Performance

- **Duration:** 3m 54s
- **Started:** 2026-05-05T13:04:34Z
- **Completed:** 2026-05-05T13:08:28Z
- **Tasks:** 2 (Task 1 GREEN-only since SUT created first; Task 2 GREEN-only since tests passed against Task 1's SUT — kettle no-RED-needed because behavior was specified verbatim in plan)
- **Files created:** 2 (`DriverEmissionHarness.scala`, `DriverEmissionHarnessTest.scala`)
- **Files modified:** 0 (legacy harness untouched, TastyEmitter.scala placeholder untouched, build.sbt untouched)

## Accomplishments

- **TASTY-03:** `kotlininterop.tasty.DriverEmissionHarness` exists as an `object` (parallel to legacy.CompileTestHarness, NOT a trait). `emit(files, classpath, retainOutput = true)` returns `Either[SkipReason, Path]` — Right carries the captured outDir, Left carries `SkipReason.TastyEmissionFailed(detail)`.
- **retainOutput flag honored both modes:** retainOutput=true preserves outDir for caller (Using.resource discipline); retainOutput=false deletes via `PathUtil.deleteDirRecursive` on success (legacy-style fire-and-forget).
- **Failure-path cleanup bulletproof:** Both Driver-throws and compile-errors branches deleteDirRecursive(tmpOutDir) before returning Left; the failure detail caps at top-3 errors with grep-able prefixes ("driver reported N error(s): ..." / "driver infrastructure failure: ..."). tmpSrcDir always cleaned in `finally`.
- **Test coverage (7 cases, all green):** positive capture-mode (Test 1) + positive delete-mode (Test 2) + invalid-source negative (Test 3) + empty-file-map negative (Test 4) + only-non-scala negative (Test 5) + paired-emit base-name match (Test 6) + Using.resource call-site discipline (Test 7).
- **Boundary preserved:** Imports only `kotlininterop.{PathUtil, SkipReason}` from shared layer + Dotty types — `NoLegacyImportsFromTastyTest` 4/4 still green.
- **Test growth:** 368 → 375 plugin tests (+7 net new); zero regressions; MilestoneGateTest 11/11 still green proving legacy compile-test pipeline is unaffected; SkipReductionTest + DeprecatedRedirectEmissionTest invariants held.

## Task Commits

Each task committed atomically. No RED commits because behavior was fully specified in the plan and SUT-first creation passed tests on the first run:

1. **Task 1: DriverEmissionHarness — capture-mode Driver harness with retainOutput flag** — `7c777f8` (feat)
2. **Task 2: DriverEmissionHarnessTest — 7 munit cases** — `622a3bb` (test)

**Plan metadata:** to follow (final commit including SUMMARY.md, STATE.md, ROADMAP.md, REQUIREMENTS.md)

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala` (new) — capture-mode harness object; 106 lines; 1 public method `emit(files, classpath, retainOutput=true): Either[SkipReason, Path]`; copy-forked from legacy.CompileTestHarness.validate (lines 43-127); single-pass path only (wrapper two-phase path 143-370 belongs to Phase 42)
- `plugin/src/test/scala/kotlininterop/tasty/DriverEmissionHarnessTest.scala` (new) — 7 munit cases; reuses driverClasspath helper from DriverHarvestSpike; trivial-source pattern matches synthesizeOneExtension shape

## Decisions Made

- **Always-clean tmpSrcDir, conditional-clean tmpOutDir:** The source temp dir has no retain semantics — input files are ephemeral, generated by the caller and not part of the deliverable. Only the output dir benefits from the retainOutput toggle because that's where the .tasty + .class artifacts land. tmpSrcDir is cleaned unconditionally in `finally`; tmpOutDir is cleaned only on the success path when retainOutput=false (and unconditionally on failure paths, regardless of retainOutput).
- **Failure detail caps at top-3 errors:** A Driver compile-error stream can be hundreds of messages for a syntactically broken source. Capping the detail string at the top-3 errors keeps `SkipReason.TastyEmissionFailed.detail` bounded and grep-friendly without losing leading-cause signal. Mirrors the way the spike harness in Phase 38 handled noisy compile-error reporting.
- **Failure-path cleanup is unconditional:** Both Driver-throws and compile-errors branches delete tmpOutDir before returning Left, regardless of `retainOutput`. Reasoning: a failed emit produces no artifact worth retaining (no .tasty + .class pair), so the retainOutput flag's contract — "preserve dir for caller's downstream consumption" — has no meaningful semantics on the failure path. Caller would just have to delete an empty/partial dir anyway.
- **Test 7 uses `given Using.Releasable[Path]` to demonstrate the call-site cleanup pattern:** Proves the documented "caller responsible for cleanup when retainOutput=true" contract from CONTEXT.md is mechanically enforceable via stdlib `scala.util.Using` API. Future call sites (Phase 41 GeneratorMain wiring) will use this same pattern.
- **Folded Task 1 scalafmt rewrite into Task 2 commit:** scalafmt reshaped the `.filter(...).map: ...` chain in DriverEmissionHarness.scala (mechanical, no semantic change). Folding into the test commit avoids a third fixup commit; per kettle convention, mechanical formatting changes ride along with the next logical commit if no semantic interaction.

## Deviations from Plan

None — plan was specified at sufficient depth (verbatim file contents, grep verifiers, exact test names) that no investigation or backtracking was needed.

The only mechanical adjustment was scalafmt's reshape of the `.filter(...).map: (name, content) =>` chain in DriverEmissionHarness — folded into the Task 2 commit as a no-op formatting pass. Not a deviation; an expected scalafmt round-trip.

## Issues Encountered

None. All 7 test cases passed first-try against the SUT created in Task 1. Plan-specified behavior matched implementation behavior exactly.

## User Setup Required

None — no external service configuration, no env vars, no secrets. Pure code addition.

## Next Phase Readiness

- **Phase 41 (DUAL-01..04 — Dual-Emit Wiring in GeneratorMain) unblocked.** All four pieces of v3.0 infrastructure now in place:
  - `tasty-core` on Compile classpath (Plan 40-01)
  - `tasty-query` on Test classpath (Plan 40-01)
  - `SkipReason.TastyEmissionFailed` available for harness failure branches (Plan 40-01)
  - `PathUtil.deleteDirRecursive` reachable from both legacy.* and tasty.* (Plan 40-01)
  - `DriverEmissionHarness.emit(...): Either[SkipReason, Path]` ready to be invoked from `GeneratorMain` post-source-emit (Plan 40-02 — this plan)
- **Phase 42 (WRAP-01..03 — Wrapper-Extension Two-Phase Emit) unblocked.** The single-pass capture-mode pattern is now in production; Phase 42 forks `DriverEmissionHarness` to add the two-phase wrapper path (separate `emitWithWrapper(...)` entry point or extension method on the existing object — Phase 42 chooses).
- **No new blockers introduced.** Phase 39 invariant (NoLegacyImportsFromTastyTest 4/4) preserved; v2.5 `avoidable_skip == 0` invariant preserved (TastyEmissionFailed inherent — see Plan 40-01); MilestoneGateTest 11/11 still green proving legacy compile-test pipeline is unaffected.

## Self-Check: PASSED

- Both commits (`7c777f8`, `622a3bb`) verified present in `git log`.
- Both declared files (2 created, 0 modified) verified on disk.
- All success criteria from PLAN.md verified:
  - DriverEmissionHarness.scala exists at `plugin/src/main/scala/kotlininterop/tasty/`
  - DriverEmissionHarnessTest.scala exists at `plugin/src/test/scala/kotlininterop/tasty/`
  - Returns `Either[SkipReason, Path]` (grep verified)
  - `retainOutput: Boolean = true` flag exists and honored in both modes (Tests 1+2 cover)
  - Failure path uses `SkipReason.TastyEmissionFailed` (Tests 3+4+5 assert)
  - NoLegacyImportsFromTastyTest 4/4 still green (no `import kotlininterop.legacy` substrings in tasty/* files)
  - 7 munit cases all green (covers positive capture, retain toggle both modes, invalid source, output pair shape, cleanup discipline)
  - MilestoneGateTest 11/11 still green (legacy path unaffected)
  - sbt scalafmtCheckAll exits 0
  - sbt plugin/test reports 375/375 (368 baseline + 7 new); zero regressions
  - File contains zero `import kotlininterop.legacy` substrings
  - File contains zero `;` characters in actual Scala code (only in scaladoc comment prose + assertion-message string literals — kettle rule honored)
  - File contains zero `isInstanceOf` substrings

---
*Phase: 40-tastyemitter-skeleton-driveremissionharness*
*Completed: 2026-05-05*
