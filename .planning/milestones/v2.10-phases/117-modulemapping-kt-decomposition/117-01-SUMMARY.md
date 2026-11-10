---
phase: 117-modulemapping-kt-decomposition
plan: 01
subsystem: testing
tags: [kotlin, mapper, scala3, name-collision, regression-pin]

# Dependency graph
requires: []
provides:
  - "Two GREEN-first regression pins for the value-vs-value top-level property collision pass of resolveNameCollision"
  - "MAPPER_BASELINE: pre-pin kettle-mapper fresh-run totals, for plans 02-04 to diff against after the local-helper extraction"
affects: [117-02, 117-03, 117-04]

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt

key-decisions:
  - "Two pins, not one: the second pin adds a function contributor sorting last to prove the refusal loop walks ordered.drop(1) (all contributors), not valueContributors.drop(1), and that abort() stops later passes from moving the function"
  - "Both pins passed on unmodified production code on the first run -- no test correction was needed"

patterns-established: []

requirements-completed: []

# Metrics
duration: ~15min
completed: 2026-11-05
---

# Phase 117 Plan 01: Pin the value-vs-value top-level property collision refusal Summary

**Added two GREEN-first JUnit pins for the only previously-untested pass of `resolveNameCollision` (two-or-more files of one package each declaring a same-named top-level property), and recorded the plan-start kettle-mapper baseline (438 tests, 0 failures/errors/skipped) that plans 02-04 will diff against.**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-11-05 (session start, PLAN01_START = `c7b5fcd5`)
- **Completed:** 2026-11-05T01:41:02Z
- **Tasks:** 2
- **Files modified:** 1

## Accomplishments
- Recorded MAPPER_BASELINE from a fresh (`--rerun`) `:kettle-mapper:test` run: `tests=438 failures=0 errors=0 skipped=0`, matching the research document's expectation exactly. `CrossFileToplevelMergeTest` baseline count: `tests="14"`.
- Added Pin A (`two files declaring one top-level property name keep both properties and report the later file's copy`): two files each declaring a top-level `tag: Int` property produce exactly one `MEMBER_NAME_COLLISION` (`declarationKind="property"`, name `kettle.sample.Beta$package.tag`, located in `Beta.kt`), and both `Alpha$package`/`Beta$package` keep `tag` in their own `values`.
- Added Pin B (`a property declared in two files leaves a same-named function in its own facade and reports every later file`): adding a third file `Gamma` contributing a same-named *function* (which sorts last) proves the refusal loop reports every contributor in `ordered.drop(1)` (both `Beta.kt` and `Gamma.kt`, both labeled `"property"`), not just `valueContributors.drop(1)`, and that `abort()` prevents the function from moving: `Gamma$package` keeps its own `tag` method, `Alpha$package` gets none, and both properties stay split.
- Both pins passed GREEN on the very first run against unmodified production code -- no test correction was required.
- Full `kettle-mapper` suite after the pins: `tests=440 failures=0 errors=0 skipped=0` (MAPPER_BASELINE + 2, failures/errors/skipped unchanged).
- Confirmed zero `src/main` changes: `git diff --stat c7b5fcd5..HEAD -- '*/src/main/*'` prints nothing; the only file touched across the plan is `CrossFileToplevelMergeTest.kt`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Record the kettle-mapper baseline** - no commit (no repo files modified; baseline recorded below and in this SUMMARY only, confirmed `git status --short` was clean after the run)
2. **Task 2: Add the two value-vs-value collision pins (GREEN-first)** - `e593e4f9` (test)

_Note: this plan's own protocol defers all STATE.md/ROADMAP.md/REQUIREMENTS.md bookkeeping to the closing plan 117-04; no plan-metadata commit was made here._

## Files Created/Modified
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` - added the two value-vs-value top-level property collision pins (Pin A, Pin B) described above

## Baseline and Measurements (for plans 02-04)

- `PLAN01_START` = `c7b5fcd50107ace36378a4dcffb7463654b00b0e`
- `MAPPER_BASELINE` (pre-pin, fresh `--rerun`): `tests=438 failures=0 errors=0 skipped=0`
- `CrossFileToplevelMergeTest` pre-pin count: `tests="14"`
- Post-pin targeted run (`--tests "*CrossFileToplevelMergeTest*" --rerun`): `BUILD SUCCESSFUL`, XML `tests="16" skipped="0" failures="0" errors="0"`
- Post-pin full `kettle-mapper` suite (`--rerun`): `tests=440 failures=0 errors=0 skipped=0`
- Pin commit: `e593e4f9` ("test(kettle-mapper): pin the value-vs-value top-level property collision refusal")
- New pin test names: `two files declaring one top-level property name keep both properties and report the later file's copy`, `a property declared in two files leaves a same-named function in its own facade and reports every later file`

## Decisions Made
- No test correction was needed: both pins measured correctly against unmodified production code on the first run, so no "measured vs. predicted" discrepancy is recorded.
- Per this plan's own protocol, no `gsd-tools` write subcommand was run and `STATE.md`/`ROADMAP.md`/`REQUIREMENTS.md` were left untouched; `REFACTOR-07` stays unticked until plan 117-04.

## Deviations from Plan

None - plan executed exactly as written. Both pins passed GREEN-first on the first run; no production code was touched.

## Issues Encountered
None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- The one previously-untested pass of `resolveNameCollision` (value-vs-value top-level property collision) now has a regression tripwire in place before plans 02-03 extract it into a local helper taking both `ordered` and `valueContributors` as parameters.
- `MAPPER_BASELINE` (`tests=438 failures=0 errors=0 skipped=0`) is recorded above for plans 02-04 to diff their own post-extraction totals against (expected: MAPPER_BASELINE + 2, i.e. `tests=440`, once this plan's pins are included).
- No blockers.

---
*Phase: 117-modulemapping-kt-decomposition*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt
- FOUND: commit e593e4f9 in `git log --oneline --all`
- FOUND: .planning/phases/117-modulemapping-kt-decomposition/117-01-SUMMARY.md
