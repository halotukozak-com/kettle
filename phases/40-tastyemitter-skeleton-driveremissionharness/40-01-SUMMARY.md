---
phase: 40-tastyemitter-skeleton-driveremissionharness
plan: 01
subsystem: infra
tags: [tasty-core, tasty-query, scala3, sbt, dependencies, skip-reason, path-utility, refactor]

# Dependency graph
requires:
  - phase: 38-driver-harvest-spike
    provides: GO verdict locking Driver-harvest premise; tasty-core_3 % Test declaration baseline
  - phase: 39-module-split-+-package-marker
    provides: kotlininterop.legacy / kotlininterop.tasty package boundary + NoLegacyImportsFromTastyTest invariant
provides:
  - tasty-core_3:3.8.3 promoted to Compile scope (DriverEmissionHarness Plan 40-02 can reference TastyHeaderUnpickler/TastyFormat from main code)
  - tasty-query_3:1.8.0 added to Test scope (round-trip TASTy structural validation in tests)
  - SkipReason.TastyEmissionFailed(detail: String) — new inherent enum case mirroring CompileTestFailure shape
  - kotlininterop.PathUtil shared module hosting deleteDirRecursive, accessible from both legacy.* and tasty.* without violating Phase 39 boundary
  - 10 net new munit cases (5 SkipReasonTest + 5 PathUtilTest), all green
affects: [40-02 (DriverEmissionHarness consumes all four deliverables), 41-dual-emit, 42-wrapper-two-phase, 44-parity-coverage]

# Tech tracking
tech-stack:
  added: ["ch.epfl.scala:tasty-query_3:1.8.0"]
  patterns:
    - "Shared utility extraction via parent-package module (kotlininterop.PathUtil) to bridge legacy.*/tasty.* without violating NoLegacyImportsFromTastyTest"
    - "SkipReason inherent classification: explicit `case _: TastyEmissionFailed => false` arm above catch-all for grep visibility + accident resistance"
    - "Pre-emit dep-promotion-as-foundation: split dep wiring + skip-reason + utility extraction into a Wave-1 plan ahead of behavior-changing harness fork (Plan 40-02)"

key-files:
  created:
    - plugin/src/main/scala/kotlininterop/PathUtil.scala
    - plugin/src/test/scala/kotlininterop/PathUtilTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReasonTest.scala
  modified:
    - build.sbt
    - plugin/src/main/scala/kotlininterop/SkipReason.scala
    - plugin/src/main/scala/kotlininterop/legacy/CompileTestHarness.scala

key-decisions:
  - "PathUtil hosted at kotlininterop.* (parent package) — NOT legacy.* and NOT tasty.* — to keep the Phase 39 NoLegacyImportsFromTastyTest invariant trivially satisfied for both consumers"
  - "Added explicit Files.exists(dir) guard on top of legacy deleteDirRecursive impl to make the no-op-on-missing-path contract explicit (test 3); non-existent path NonFatal-swallow behavior of legacy preserved as second-line defense"
  - "Explicit `case _: TastyEmissionFailed => false` arm in isAvoidable above the catch-all — the catch-all would also cover it, but the explicit arm is grep-able and accident-resistant in future SkipReason refactors"
  - "TastyEmissionFailed mirrors CompileTestFailure shape (single detail: String); inherent classification preserves v2.5 avoidable_skip == 0 invariant"
  - "Unqualified PathUtil.deleteDirRecursive(...) at all 6 legacy call sites — no top-of-file `import kotlininterop.PathUtil.deleteDirRecursive` — kettle convention favors short-qualified for grep visibility"

patterns-established:
  - "Wave-1 foundation plan pattern: bundle dep wiring + new SkipReason case + shared utility extraction in a single plan that lands before any behavior-changing harness/work — keeps subsequent harness plan single-concern and enables independent verification of the foundation"
  - "Test-first per case for new SkipReason additions: ≥4 cases covering isAvoidable, exampleName, parity with sibling case, pattern-match constructibility, and no-regression sentinel for adjacent inherent cases"
  - "PathUtil extraction template: shared parent-package object, NonFatal-swallowed best-effort impl, explicit existence guard, idempotent contract via tests"

requirements-completed: [TASTY-01, TASTY-02, TASTY-04]

# Metrics
duration: 5m 12s
completed: 2026-05-05
---

# Phase 40 Plan 01: Dependency wiring + SkipReason.TastyEmissionFailed + PathUtil extraction Summary

**tasty-core promoted to Compile scope, tasty-query 1.8.0 added Test, SkipReason.TastyEmissionFailed inherent case wired with parity tests, and deleteDirRecursive extracted to shared kotlininterop.PathUtil module — Phase 39 boundary preserved.**

## Performance

- **Duration:** 5m 12s
- **Started:** 2026-05-05T12:55:07Z
- **Completed:** 2026-05-05T13:00:19Z
- **Tasks:** 3 (Task 2 + Task 3 TDD: each RED → GREEN)
- **Files modified:** 3 (`build.sbt`, `SkipReason.scala`, `legacy/CompileTestHarness.scala`)
- **Files created:** 3 (`PathUtil.scala`, `PathUtilTest.scala`, `SkipReasonTest.scala`)

## Accomplishments

- **TASTY-01:** `tasty-core_3:3.8.3` dropped `% Test` and now sits on the plugin Compile classpath (verified: `show plugin/Compile/dependencyClasspath` includes the jar). DriverEmissionHarness Plan 40-02 can reference TastyHeaderUnpickler / TastyFormat from main code paths.
- **TASTY-02:** `ch.epfl.scala:tasty-query_3:1.8.0 % Test` declared and resolved (verified: `show plugin/Test/dependencyClasspath` includes the jar). 1.8.0 targets Scala 3.8.x classfile format. Substantive round-trip parity tests deferred to Phase 44 PARITY-04.
- **TASTY-04:** `SkipReason.TastyEmissionFailed(detail: String)` enum case added immediately after `CompileTestFailure` (parallel inherent failure cases sit adjacent). Three SkipReason changes: enum body case, explicit `case _: TastyEmissionFailed => false` arm in `isAvoidable` above the catch-all, and `case TastyEmissionFailed(d) => d.take(40)` arm in `exampleName` mirroring CompileTestFailure exactly.
- **Path-utility hygiene:** Extracted `deleteDirRecursive` from `legacy.CompileTestHarness` (was `private`) into shared `kotlininterop.PathUtil`; rewired 6 call sites in legacy harness to `PathUtil.deleteDirRecursive(...)`. Added explicit `Files.exists(dir)` guard on top of the verbatim source impl.
- **Test growth:** 358 → 368 plugin tests (+10 net new; +5 SkipReasonTest, +5 PathUtilTest), zero regressions; MilestoneGateTest 11/11 still green proving legacy harness cleanup is unbroken; NoLegacyImportsFromTastyTest 4/4 still green preserving the Phase 39 boundary.

## Task Commits

Each task was committed atomically; Tasks 2 and 3 followed TDD with separate RED + GREEN commits per kettle convention:

1. **Task 1: build.sbt — promote tasty-core, add tasty-query Test** — `12594a2` (chore)
2. **Task 2 RED: failing TastyEmissionFailed tests** — `e2de5a2` (test)
3. **Task 2 GREEN: TastyEmissionFailed case + isAvoidable + exampleName arms** — `7876311` (feat)
4. **Task 3 RED: failing PathUtil tests** — `8cf190a` (test)
5. **Task 3 GREEN: PathUtil extraction + 6 legacy call sites rewired** — `7059dae` (refactor)

**Plan metadata:** to follow (final commit including SUMMARY.md, STATE.md, ROADMAP.md, REQUIREMENTS.md)

## Files Created/Modified

- `build.sbt` — promoted tasty-core to Compile scope; added tasty-query Test scope; Phase 40-01 comment block mirrors Phase 38-01 style
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — new TastyEmissionFailed enum case + isAvoidable arm + exampleName arm
- `plugin/src/test/scala/kotlininterop/SkipReasonTest.scala` (new) — 5 munit cases
- `plugin/src/main/scala/kotlininterop/PathUtil.scala` (new) — shared deleteDirRecursive helper
- `plugin/src/test/scala/kotlininterop/PathUtilTest.scala` (new) — 5 munit cases
- `plugin/src/main/scala/kotlininterop/legacy/CompileTestHarness.scala` — private deleteDirRecursive removed; 6 call sites rewired to PathUtil

## Decisions Made

- **Shared parent-package PathUtil (decision per 40-CONTEXT.md):** Hosting at `kotlininterop.PathUtil` (not `legacy.PathUtil` or `tasty.PathUtil`) trivially satisfies the Phase 39 NoLegacyImportsFromTastyTest invariant for the upcoming Plan 40-02 DriverEmissionHarness consumer.
- **Explicit existence guard:** Added `if Files.exists(dir) then` in `PathUtil.deleteDirRecursive` on top of the verbatim NonFatal-swallow source. This makes the no-op-on-missing-path contract grep-able (Test 3 asserts it) without sacrificing the second-line NonFatal defense.
- **Explicit isAvoidable arm:** `case _: TastyEmissionFailed => false` placed above the catch-all even though the catch-all already covers it — kettle convention prefers grep-friendly explicit classification over implicit fallthrough, and this guards against accidental reclassification in future SkipReason refactors.
- **Unqualified `PathUtil.deleteDirRecursive(...)` form at call sites:** No top-of-file `import kotlininterop.PathUtil.deleteDirRecursive` — short-qualified form is more grep-friendly per kettle convention. Reachable as `PathUtil.X` because `import kotlininterop.*` already exists at line 5 of CompileTestHarness.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] scalafmt complaint after deleting private deleteDirRecursive in legacy.CompileTestHarness**
- **Found during:** Task 3 (post-edit `sbt scalafmtCheckAll`)
- **Issue:** Removing the private impl left trailing whitespace / blank-line spacing scalafmt flagged
- **Fix:** Ran `sbt scalafmtAll` to autoformat; the only change was whitespace tidying around the deletion site (1 file, mechanical)
- **Files modified:** `plugin/src/main/scala/kotlininterop/legacy/CompileTestHarness.scala` (whitespace only)
- **Verification:** `sbt scalafmtCheckAll` exits 0 after autoformat; full plugin test suite re-run 368/368 green
- **Committed in:** `7059dae` (Task 3 GREEN — autoformat folded into the refactor commit since both edits target the same file in the same logical change)

---

**Total deviations:** 1 auto-fixed (1 blocking)
**Impact on plan:** Cosmetic-only; no scope creep. Removing a method legitimately leaves whitespace artifacts that scalafmt expects to be cleaned up; folded into the same task commit.

## Issues Encountered

None. The plan was specified at sufficient depth (interfaces block in PLAN.md included exact line numbers, exact replacement text, exact grep verifiers) that no investigation or backtracking was needed at any task. RED phases compiled-failed exactly as predicted; GREEN phases passed first-try.

## User Setup Required

None — no external service configuration, no env vars, no secrets. Pure dep + code refactor.

## Next Phase Readiness

- **Plan 40-02 (DriverEmissionHarness fork) unblocked.** All four foundation pieces this plan promised are in place:
  - `tasty-core` on Compile classpath (harness can reference TASTy types from main code)
  - `tasty-query` on Test classpath (smoke validation in DriverEmissionHarnessTest can resolve a captured `.tasty` and assert at least one method symbol)
  - `SkipReason.TastyEmissionFailed` available for the harness's `Either[SkipReason, Path]` failure branch
  - `PathUtil.deleteDirRecursive` reachable from `kotlininterop.tasty.*` without violating Phase 39 boundary; harness can do conditional cleanup via `retainOutput` flag
- **No new blockers introduced.** Phase 39 invariant (NoLegacyImportsFromTastyTest 4/4) preserved; v2.5 `avoidable_skip == 0` invariant preserved (TastyEmissionFailed inherent); MilestoneGateTest 11/11 still green proving the legacy compile-test pipeline is unaffected.

## Self-Check: PASSED

- All 5 commits (`12594a2`, `e2de5a2`, `7876311`, `8cf190a`, `7059dae`) verified present in `git log`.
- All 5 declared files (3 created, 3 modified) verified on disk.
- All success criteria from PLAN.md verified:
  - tasty-core on Compile cp (verified via `show plugin/Compile/dependencyClasspath`)
  - tasty-query on Test cp (verified via `show plugin/Test/dependencyClasspath`)
  - SkipReason.TastyEmissionFailed case + isAvoidable=false arm + exampleName arm (3 grep verifiers all green)
  - PathUtil.deleteDirRecursive exists, legacy private impl gone, 6 call sites use PathUtil.X
  - 368/368 plugin tests green (358 baseline + 10 net new)
  - scalafmtCheckAll exits 0
  - NoLegacyImportsFromTastyTest 4/4 still green

---
*Phase: 40-tastyemitter-skeleton-driveremissionharness*
*Completed: 2026-05-05*
