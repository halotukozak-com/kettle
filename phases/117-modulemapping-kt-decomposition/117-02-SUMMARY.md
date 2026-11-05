---
phase: 117-modulemapping-kt-decomposition
plan: 02
subsystem: mapper
tags: [kotlin, scala3, refactoring, local-functions, resolveNameCollision]

# Dependency graph
requires:
  - phase: 117-modulemapping-kt-decomposition
    provides: "117-01's MAPPER_BASELINE (tests=438) and the two value-vs-value collision pins (tests=440) that this plan's extraction must keep green"
provides:
  - "refuseValueValueCollisions and filterErasureClashes as local funs inside resolveNameCollision's breakable body, proving the nested-local shape (no visibility modifier, no context(...) header) compiles"
  - "The valueRef cross-pass data dependency now flows through filterErasureClashes's return value instead of an inline val"
affects: [117-03, 117-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Local fun extraction inside a breakable { ... } body: no private/internal/public modifier (illegal on local declarations), no context(...) header, relying on lexical capture of mapper/objectDefAt/updateFacade/abort"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt

key-decisions:
  - "Fallback context(_: BreakContext) header was not needed: abort()'s implicit BreakContext capture resolved correctly from the enclosing breakable lambda with no modifier and no explicit context header, on both tasks."
  - "Over-120-column lines left unwrapped per plan instruction, since the diagnostic reason-string concatenations are byte-identical to pre-phase text apart from indentation."

patterns-established:
  - "Nested-local-function shape (no modifier, no context header) for the remaining three passes plan 03 will extract, proven to compile here first."

requirements-completed: []

# Metrics
duration: 9min
completed: 2026-11-05
---

# Phase 117 Plan 02: Extract refuseValueValueCollisions and filterErasureClashes Summary

**Pulled the first two of resolveNameCollision's five inline passes into local funs (refuseValueValueCollisions, filterErasureClashes) declared at the top of the breakable body, proving the no-modifier/no-context-header nested-local shape compiles and keeps all 440 kettle-mapper tests green.**

## Performance

- **Duration:** ~9 min
- **Started:** 2026-11-05T01:45:06Z
- **Completed:** 2026-11-05T01:44:58+01:00 (second task commit)
- **Tasks:** 2
- **Files modified:** 1

## Accomplishments
- `refuseValueValueCollisions(ordered, valueContributors)` is now a local `fun` declared as the first statement of `resolveNameCollision`'s `breakable { ... }` body (8-space indent), moved verbatim (re-indented only) from the inline `if (valueContributors.size > 1) { ... abort() }` block. Called at its original position, right after `val ordered = ...`.
- `filterErasureClashes(methodContributors, valueContributors): FacadeRef?` is a second local `fun`, declared directly after `refuseValueValueCollisions` (one blank line between), moved verbatim from the inline `val valueRef = valueContributors.singleOrNull() ... if (valueRef != null) { ... }` block, now ending in `return valueRef`. The orchestration reads `val valueRef = filterErasureClashes(methodContributors, valueContributors)` at the original call position; the later `if (valueRef != null && valueRef != hostRef)` block is untouched and still reads the orchestration's own `valueRef`.
- Neither helper carries a visibility modifier or a `context(...)` header. The FALLBACK described in the plan's objective was not needed: `./gradlew :kettle-mapper:compileKotlin --rerun` succeeded on the first attempt for both tasks, confirming `abort()`'s implicit `BreakContext` capture, `mapper.refuse(...)`, `objectDefAt(ref)` and `updateFacade(ref, ...)` all resolve correctly from inside the nested local funs with no extra context header.
- Both `moved.py` checks passed: `VERBATIM 16` (Task 1, the value-vs-value refusal block) and `VERBATIM 35` (Task 2, the erasure-clash filter block), confirming each moved block is textually identical to the PLAN02_START source apart from indentation.
- No new compiler warning: `comm -13` between pre- and post-edit `ModuleMapping.kt` warning lists (filtered to that file) was empty after both tasks — in particular no `NAME_SHADOWING` on the helper parameters, despite `ordered`/`methodContributors`/`valueContributors` already existing as orchestration locals (the plan's top-of-body placement decision avoids the shadow).
- Full `:kettle-mapper:test --rerun` suite: aggregated JUnit XML totals across all `kettle-mapper` test classes are `tests=440 failures=0 errors=0 skipped=0`, exactly matching 117-01's end state (`MAPPER_BASELINE` 438 + 2 pins = 440). The targeted `*CrossFileToplevelMergeTest*` run after Task 1 alone also showed `tests="16" skipped="0" failures="0" errors="0"`.
- `git diff --name-only PLAN02_START..HEAD` lists only `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Extract refuseValueValueCollisions as a local fun** - `9000f8b3` (refactor)
2. **Task 2: Extract filterErasureClashes as a local fun returning valueRef** - `b492a267` (refactor)

_No separate plan-metadata commit requested by this plan's protocol: STATE.md/ROADMAP.md/REQUIREMENTS.md updates are deferred to the phase's closing plan (117-04), per this plan's own `<protocol>` block._

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` - two of `resolveNameCollision`'s five inline passes extracted as local funs (`refuseValueValueCollisions`, `filterErasureClashes`), called in their original order; no other file touched.

## Decisions Made
- Followed the plan's placement decision (both helpers declared together at the top of the `breakable { ... }` body, in pass order) rather than research's "declare each helper just above its call" alternative, to avoid a parameter name shadowing an already-declared orchestration local of the same name.
- Did not apply the plan's FALLBACK (`context(_: BreakContext)`): the implicit capture compiled cleanly for both helpers on the first attempt, so no correction to research is needed.
- Left the over-120-column diagnostic lines un-rewrapped, per the plan's explicit instruction, recorded below.

## Deviations from Plan

None - plan executed exactly as written. Both tasks completed with their acceptance criteria passing on the first attempt; no auto-fixes, no architectural questions, no fallback needed.

## Over-120-column lines (recorded per Task 2 step 6)

`awk 'length > 120 {print NR": "length}' kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` after both tasks:

```
106: 121
134: 127
135: 126
136: 130
326: 127
495: 122
```

- Lines 106 (the value-vs-value refusal reason string, now inside `refuseValueValueCollisions`) and 134-136 (the erasure-clash reason string, now inside `filterErasureClashes`) grew past 120 columns purely from the +4 re-indent into the new local-fun bodies; at PLAN02_START (pre-indent) the corresponding lines were 116, 123, 122 and 126 columns respectively. These are the reason-string continuation lines the plan's objective names as expected to exceed 120 columns after re-indenting, and were left un-rewrapped as instructed.
- Lines 326 and 495 are pre-existing, unrelated to this plan's edit: they correspond to lines 316 and 485 in the PLAN02_START file (already over 120 columns before any change here), shifted down only by the net line-count growth from the two extractions.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Two of five `resolveNameCollision` passes are now local helpers with the no-modifier/no-context-header shape proven to compile and pass the full suite; plan 03 can build the remaining three helpers (the JVM-owner backfill, the host-migration loop, and the value-migration step) on the same proven shape.
- `valueRef` now flows from `filterErasureClashes`'s return value into the still-inline value-migration code exactly as before; plan 03's host-migration/value-migration extraction can read this current state directly.
- No blockers.

## Self-Check: PASSED

- Commit `9000f8b3` found in `git log`.
- Commit `b492a267` found in `git log`.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` exists and contains both `fun refuseValueValueCollisions(` and `fun filterErasureClashes(` at 8-space indent inside `resolveNameCollision`.

---
*Phase: 117-modulemapping-kt-decomposition*
*Completed: 2026-11-05*
