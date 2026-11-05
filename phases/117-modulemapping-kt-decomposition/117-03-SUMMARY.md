---
phase: 117-modulemapping-kt-decomposition
plan: 03
subsystem: mapper
tags: [kotlin, scala3, refactoring, local-functions, resolveNameCollision]

# Dependency graph
requires:
  - phase: 117-modulemapping-kt-decomposition
    provides: "117-02's refuseValueValueCollisions and filterErasureClashes as proven no-modifier/no-context-header local funs, and the MAPPER_BASELINE+2 (tests=440) totals plan 03 must keep green"
provides:
  - "backfillOwnership, migrateMethods, migrateValue as the remaining three local funs inside resolveNameCollision's breakable body, completing REFACTOR-07's five named passes"
  - "resolveNameCollision's body reduced to a 17-line orchestration block after the five helper declarations"
affects: [117-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Local fun extraction inside a breakable { ... } body: no private/internal/public modifier (illegal on local declarations), no context(...) header, relying on lexical capture of mapper/objectDefAt/updateFacade -- same shape as 117-02, proven again on three more helpers that mutate hostFacade/seen local state"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt

key-decisions:
  - "Fallback context(_: BreakContext) header was not needed for any of the three new helpers: none of them calls abort(), so the fallback described in the plan's objective never applied."
  - "Removed the blank line between refuseValueValueCollisions(ordered, valueContributors) and val valueRef = filterErasureClashes(...) (present since 117-02) to make the final orchestration block match the plan's required exact 17-line shape."
  - "Over-120-column lines left unwrapped, consistent with 117-02: all six over-120 lines are either the diagnostic reason-string continuations (expected) or pre-existing unrelated lines shifted down by net growth."

patterns-established:
  - "All five resolveNameCollision passes (refuseValueValueCollisions, filterErasureClashes, backfillOwnership, migrateMethods, migrateValue) are now named local helpers declared at the top of the breakable body in pass order, closing out REFACTOR-07's five-helper decomposition started in 117-02."

requirements-completed: []

# Metrics
duration: ~7min
completed: 2026-11-05
---

# Phase 117 Plan 03: Extract backfillOwnership, migrateMethods, migrateValue Summary

**Pulled the remaining three of resolveNameCollision's five inline passes (JVM-owner backfill, host-method migration, value migration) into local funs declared in pass order, leaving resolveNameCollision as a 17-line orchestration block and completing REFACTOR-07's five named helpers; kettle-mapper's full suite is unchanged at tests=440.**

## Performance

- **PLAN03_START:** `abeae9ac3a08a005109561e27494e5117095c0a0`
- **Started:** 2026-11-05T01:45:00Z (approx, session start)
- **Completed:** 2026-11-05T01:51:51Z (third task commit)
- **Duration:** ~7 min
- **Tasks:** 3
- **Files modified:** 1

## Accomplishments

- `backfillOwnership(ordered: List<FacadeRef>)` is a local `fun` declared directly after `filterErasureClashes`'s closing `}` (one blank line between), carrying the 3-line "Fill in every contributing def's real JVM owner..." comment moved verbatim to sit directly above its `fun` line. Called as `backfillOwnership(ordered)` at the original call position, still before any method/value move.
- `migrateMethods(hostRef: FacadeRef, nonHostRefs: List<FacadeRef>)` is a local `fun` declared directly after `backfillOwnership`'s closing `}`, holding the `var hostFacade`/`seen`/host-migration loop verbatim. Called as `migrateMethods(hostRef, nonHostRefs)` immediately after `backfillOwnership(ordered)`.
- `migrateValue(valueRef: FacadeRef?, hostRef: FacadeRef)` is a local `fun` declared directly after `migrateMethods`'s closing `}`, holding the `if (valueRef != null && valueRef != hostRef) { ... }` block verbatim. Called as `migrateValue(valueRef, hostRef)` as the last line of the body.
- None of the three new helpers carries a visibility modifier or a `context(...)` header, and none needed the `context(_: BreakContext)` FALLBACK described in the plan's objective, since none of them calls `abort()`.
- `resolveNameCollision`'s body after the five helper declarations is now exactly the 17-line orchestration block the plan specifies (setup lines, `refuseValueValueCollisions`, `val valueRef = filterErasureClashes(...)` with no blank line between them, `hostRef`/`nonHostRefs`, then the three new calls in pass order). Confirmed by an exact `diff` against `$SCRATCH/orchestration.expected` (empty output).
- All five helper declarations (`refuseValueValueCollisions` line 96, `filterErasureClashes` line 115, `backfillOwnership` line 157, `migrateMethods` line 173, `migrateValue` line 208) sit between `fun resolveNameCollision(` (line 88) and `fun resolveCollisionsInPackage(` (line 238), in that exact order, each with exactly one declaration and one call site (`grep -cF` == 2 for each name).
- `moved.py` checks against `PLAN03_START` (re-derived this session; see Notes below): `VERBATIM 13` (Task 1, the ownership-backfill for-loop), `VERBATIM 3` (Task 1, the comment block), `VERBATIM 32` (Task 2, the host-migration loop), `VERBATIM 10` (Task 3, the value-migration block) -- all four blocks are textually identical to `PLAN03_START` apart from indentation, confirmed as contiguous subsequences of the post-edit file (the naive marker-range approach fails once a block has been relocated past its neighboring markers; the recreated script instead extracts the block solely from the ref copy, then checks it appears unchanged as a contiguous run anywhere in the current file).
- No new compiler warning: `comm -13` between pre-edit (`PLAN03_START`, via `git stash`) and post-edit `ModuleMapping.kt`-scoped warning lists was empty; both lists were empty (zero warnings reported for this file at either end).
- Full `:kettle-mapper:test --rerun` suite: aggregated JUnit XML totals `tests=440 failures=0 errors=0 skipped=0`, matching 117-01's end state exactly (`MAPPER_BASELINE` 438 + 2 pins). Targeted `*CrossFileToplevelMergeTest*` runs after each task also showed `BUILD SUCCESSFUL`.
- `git diff --name-only PLAN03_START..HEAD` lists only `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Extract backfillOwnership** - `fa8964f8` (refactor)
2. **Task 2: Extract migrateMethods** - `663a928c` (refactor)
3. **Task 3: Extract migrateValue and confirm the final orchestration shape** - `ba9c1569` (refactor)

_No separate plan-metadata commit requested by this plan's protocol: STATE.md/ROADMAP.md/REQUIREMENTS.md updates are deferred to the phase's closing plan (117-04), per this plan's own `<protocol>` block._

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` - the remaining three of `resolveNameCollision`'s five inline passes extracted as local funs (`backfillOwnership`, `migrateMethods`, `migrateValue`), called in their original order; no other file touched. 510 lines total (was 491 at the phase base, per 117-02-SUMMARY).

## Decisions Made

- Followed the plan's exact placement and signatures for all three helpers; no deviation from the specified shape.
- Removed the blank line 117-02 had left between `refuseValueValueCollisions(ordered, valueContributors)` and `val valueRef = filterErasureClashes(...)`, since the plan's Task 3 step 2 specifies those two lines adjacent with no blank line in the final 17-line orchestration block; this is purely a whitespace change to match the plan's literal required text, not a behavior change.
- Did not apply the plan's FALLBACK (`context(_: BreakContext)`) for any of the three helpers: all three compiled cleanly on the first attempt, confirming 117-02's finding extends to helpers that mutate loop-local state (`hostFacade`, `seen`) as well.
- Re-created `$SCRATCH/moved.py` and `$SCRATCH/totals.py` from scratch this session (not present in this session's scratchpad). The first draft of `moved.py` used a naive "range between first occurrence of each marker in the same file" algorithm, which produced incorrect larger spans once a block had moved past where its end-marker now sits in the edited file (e.g. 30 lines instead of 13 for Task 1's for-loop, because the literal next "var hostFacade" occurrence after the relocated for-loop is now much further down the file). The script was corrected to extract the delimited block only from the ref (`PLAN03_START`) copy of the file, then check that exact block appears as an unchanged contiguous run anywhere in the current file; all four plan-specified `VERBATIM N` outputs then matched exactly.

## Deviations from Plan

None affecting production code or test outcomes - the file content matches the plan's literal specification exactly (verified via the orchestration diff and all `moved.py`/`grep` acceptance checks). The one correction made was to my own recreated verification tooling (`moved.py`'s matching algorithm), not to the plan or the edited source file.

## Over-120-column lines (recorded per Task 3 step 6)

`awk 'length > 120 {print NR": "length}' kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` after all three tasks:

```
106: 121
134: 127
135: 126
136: 130
335: 127
504: 122
```

- Lines 106 and 134-136 are the same reason-string continuation lines already over 120 columns at the end of 117-02 (inside `refuseValueValueCollisions` and `filterErasureClashes`), unchanged by this plan's edits to later helpers.
- Lines 335 and 504 are the same pre-existing, unrelated over-120 lines 117-02 recorded as lines 326 and 495, shifted further down only by this plan's own net line-count growth (+19 lines from the three extractions: 491 -> 510).

## Line counts

- `resolveNameCollision` span (its `fun` line through the line before `fun resolveCollisionsInPackage(`): lines 88-237, 150 lines total (up from 140 at the end of 117-02).
- Orchestration block after all five helper declarations: 17 lines (lines 220-236), matching the plan's Task 3 step 2 block exactly (confirmed via `diff`, empty output).
- Whole file: 510 lines (491 at the phase base per 117-02-SUMMARY, 501 after 117-02, 510 after this plan).

## Issues Encountered

None in the production code or test results. The only issue was in this session's own recreated `moved.py` verification script (see Decisions Made above), caught and corrected before relying on its output for any acceptance check.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- All five `resolveNameCollision` passes (`refuseValueValueCollisions`, `filterErasureClashes`, `backfillOwnership`, `migrateMethods`, `migrateValue`) are now named local helpers with the no-modifier/no-context-header shape, called in their original order from a 17-line orchestration block. REFACTOR-07's five-helper decomposition is complete in the source; only the closing plan's cross-module before/after gate and STATE.md/ROADMAP.md/REQUIREMENTS.md bookkeeping (ticking REFACTOR-07) remain, per this phase's own protocol.
- No blockers.

## Self-Check: PASSED

- FOUND: commit `fa8964f8` in `git log`.
- FOUND: commit `663a928c` in `git log`.
- FOUND: commit `ba9c1569` in `git log`.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` exists and contains `fun backfillOwnership(`, `fun migrateMethods(`, and `fun migrateValue(` all at 8-space indent inside `resolveNameCollision`.

---
*Phase: 117-modulemapping-kt-decomposition*
*Completed: 2026-11-05*
