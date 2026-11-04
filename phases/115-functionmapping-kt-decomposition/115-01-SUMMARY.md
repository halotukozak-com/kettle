---
phase: 115-functionmapping-kt-decomposition
plan: 01
subsystem: mapper
tags: [kotlin, context-parameters, kotlin-mapper, refactor, kettle-mapper]

# Dependency graph
requires: []
provides:
  - "Two GREEN-first regression pins for the context-parameter short-circuit and the return-only value-class alias-gating hazard"
  - "refuseUnsupportedShapes: a private top-level helper carrying the mapper + BreakContext + KSourceLocation context shape"
  - "computeDirectResultBridges / DirectResultBridges: a private, context-free helper + result class"
affects: [115-02, 115-03, 115-04, 115-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Context-carrying extraction: a private helper that needs mapper+BreakContext+KSourceLocation declares all three as anonymous context parameters, matching the call site's own ambient scope"
    - "Context-free extraction into a named result data class (DirectResultBridges) instead of a Triple/destructure, keeping call sites self-describing"

key-files:
  created: []
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ContextParameterMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt

key-decisions:
  - "Added 4 regression tests (2 per hazard) rather than skipping test coverage for this refactor, per the plan's own Open Question 2 decision -- no existing fixture covered a non-extension operator + context-parameter combination, nor an operator whose ONLY value-class position is its return type"
  - "refuseUnsupportedShapes owns the mappedTypeParams computation (not split out separately), preserving the exact original refusal order between the reified/static-value-class refusals and the out-of-scope/non-identifier refusals"
  - "The anonymous context parameter form (context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)) compiled with no shadowing issue against KSourceLocation -- no rename to sourceLocation was needed"

requirements-completed: []  # REFACTOR-01 spans all 5 plans of this phase; only 115-05 ticks it in REQUIREMENTS.md after the full gate.

# Metrics
duration: 55min
completed: 2026-11-04
---

# Phase 115 Plan 01: GREEN-first Hazard Pins + First Two FunctionMapping.kt Extractions Summary

**Pinned the context-parameter short-circuit and return-only value-class alias-gating hazards with 4 passing regression tests, then extracted `refuseUnsupportedShapes` and `computeDirectResultBridges` out of `KFunctionDecl.toScala3` with zero behavior change (433/433 `kettle-mapper` tests green, baseline 429 + 4 new).**

## Performance

- **Duration:** 55 min
- **Started:** 2026-11-04T19:10:00Z (approx, first tool call)
- **Completed:** 2026-11-04T20:05:00Z (approx)
- **Tasks:** 2 completed
- **Files modified:** 3

## Accomplishments

- Pinned, with passing tests run against the **unmodified** production code (GREEN-first), that:
  - A context parameter suppresses default overloads, the operator alias, and the `@JvmName` alias together -- with a positive control proving the negative assertion in the paired test is not vacuous.
  - An operator whose only value-class position is its return type gets no operator alias and an unmangled real host name (`primary.valueClassMangledHost == false`), even though the broader local-scope check still withholds the alias.
  - A `@JvmName`-renamed function whose only value-class position is its return type still gets its real-name alias member.
- Extracted `refuseUnsupportedShapes` (carrying the full `mapper + BreakContext + KSourceLocation` context shape -- the first helper in the codebase to do so) and `computeDirectResultBridges` (context-free, returning a new `DirectResultBridges` data class) out of `KFunctionDecl.toScala3`, in call order, with zero behavior change.

## Task Commits

Each task was committed atomically:

1. **Task 1: GREEN-first regression pins for the two hazards** - `4f769333` (test)
2. **Task 2: Extract refuseUnsupportedShapes and computeDirectResultBridges** - `9b101801` (refactor)

**Plan metadata:** (this commit, `.planning/phases/115-functionmapping-kt-decomposition/115-01-SUMMARY.md` + hand-edited STATE.md/ROADMAP.md)

## Files Created/Modified

- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ContextParameterMappingTest.kt` - added 2 tests pinning the context-parameter short-circuit (negative + positive control)
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` - added 2 tests pinning return-only value-class alias gating (operator-alias withheld, JvmName-alias still granted)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` - extracted `refuseUnsupportedShapes` (private, `context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)`) and `computeDirectResultBridges`/`DirectResultBridges` (private, context-free); `toScala3` now calls both at the exact position their inlined code used to occupy, and the three `directBridge*` consumers (the `Scala3DefDef` constructor call, the trailing-run forwarder, and the general `forwarderDropping` helper) now read `bridges.directBridge*` instead of loose locals

## Decisions Made

- **Regression tests added, not skipped:** per the plan's own Open Question 2 resolution, this refactor adds 4 new tests because no existing fixture covered (a) a non-extension operator combined with a context parameter, a `@JvmName` divergence, and the default-overload path together, or (b) an operator whose only value-class position is its return. These go through `KModule.mapped()` and assert the public mapping contract, so they do not conflict with the project's "no new tests for a pure refactor" precedent (which is about not unit-testing helpers in isolation).
- **refuseUnsupportedShapes owns mappedTypeParams:** kept as one helper rather than split, because `mappedTypeParams` sits between two refusal groups and splitting would either need two helpers or would reorder which diagnostic fires first on a function with two simultaneous defects. The original internal statement order is preserved verbatim inside the single helper.
- **No `sourceLocation` rename needed:** the plan flagged a possible shadowing problem between an anonymous `_: KSourceLocation` context parameter and `KFunctionDecl.location`. The anonymous form compiled cleanly with no warning or error, so the rename contingency was not needed.

## Deviations from Plan

**None (within the plan's own named scope).** Both tasks executed exactly as specified, including the exact helper signatures, the verbatim-move instruction, and the `bridges.*`-qualified consumer rewrites.

### Disclosed environment deviation (not a plan deviation)

**1. `./gradlew :kettle-mapper:test` in the main worktree is broken by a concurrent peer session's uncommitted `kettle-util/src/main/kotlin/dev/kettle/util/Name.kt` edit** (changing `Name`'s constructor from `@PublishedApi internal` to `private`), which crashes every `kettle-mapper` test at runtime (`ExceptionInInitializerError`/`StackOverflowError` from `Name.kt`'s own static init), even though `kettle-mapper` does not touch that file. This reproduced the plan's own named contingency ("If it ever fails to compile because of a file you did not edit, stop and use a detached worktree"). Per protocol, all test/compile verification for this plan ran in a detached worktree (`git worktree add --detach <scratchpad>/kettle-wt-115-01 HEAD`, created at `62846e0c`, removed after the plan's own verification completed); `FunctionMapping.kt` and the two test files were copied into that worktree for compilation/test runs only, and every commit was made in the main tree. `Name.kt` itself was never read, staged, or touched.

## Issues Encountered

None beyond the disclosed environment deviation above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Both correctness hazards this phase's research found are now pinned by passing tests, so every later plan's `:kettle-mapper:test` run is a real tripwire for a silent regression in either one.
- `refuseUnsupportedShapes` and `computeDirectResultBridges` are in place, in call order, directly below `toScala3`, ready for later plans (115-02..115-04) to insert their own extracted helpers between/after them.
- `kettle-mapper`'s full suite is green at 433/433 (baseline 429 + this plan's 4 new tests), with the pre-edit/post-edit compiler-warning diff for `FunctionMapping.kt` empty (no new return-value-checker warnings).
- `REFACTOR-01` stays open/Pending in REQUIREMENTS.md -- only the closing plan (115-05) ticks it, per this phase's own multi-plan convention.
- No blockers for 115-02.

---
*Phase: 115-functionmapping-kt-decomposition*
*Completed: 2026-11-04*

## Measurement Record

- **PLAN01_START:** `62846e0c2dca9308446e43e7c803e9ed9b5c20c4`
- **MAPPER_BASELINE** (measured in a detached worktree at PLAN01_START, before any edit): `tests=429 failures=0 errors=0 skipped=0`
- **Post-Task-1 totals** (4 new tests only, production code untouched): `tests=433 failures=0 errors=0 skipped=0`
- **Post-Task-2 totals** (after the extraction): `tests=433 failures=0 errors=0 skipped=0` -- identical to post-Task-1, confirming zero behavior change
- **4 new test names:**
  1. `ContextParameterMappingTest > a context parameter suppresses default overloads, the operator alias and the JvmName alias together`
  2. `ContextParameterMappingTest > the same operator without a context parameter does get default overloads, the operator alias and the JvmName alias`
  3. `ValueClassMappingTest > an operator whose only value-class position is its return gets no operator alias and an unmangled host name`
  4. `ValueClassMappingTest > a JvmName-renamed function whose only value-class position is its return still gets its real-name alias`
- **Measured-correction to a pin:** none -- all 4 tests passed on first run against the unmodified production code, matching the plan's own hand-derived expectations exactly (no expectation had to be corrected to a measured actual value).
- **Context-param naming outcome:** the anonymous `context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)` form compiled with no shadowing error against `KFunctionDecl.location`; no rename to `sourceLocation` was needed.
- **FunctionMapping.kt compiler-warning diff:** 0 lines before, 0 lines after (`comm -13` empty) -- no new `-Xreturn-value-checker=full` warning introduced by the extraction.

## Self-Check: PASSED

- Commits `4f769333`, `9b101801`, and base `62846e0c2dca9308446e43e7c803e9ed9b5c20c4` all resolve in `git log`/`git cat-file -e`.
- All 4 key files (this SUMMARY, both test files, `FunctionMapping.kt`) exist on disk.
- Test totals (429 baseline, 433 post-Task-1, 433 post-Task-2) and all acceptance-criteria grep counts were re-confirmed live during this session, not copied from an earlier draft.
