---
phase: 127-remaining-requirenotnull-invariant-fixes
plan: 02
subsystem: mapper
tags: [kotlin, refactor, mapNotNull, requireNotNull-removal]

requires:
  - phase: 127-remaining-requirenotnull-invariant-fixes
    provides: baseline NestedClassRouting.kt behavior (INVARIANT-03's target site, untouched by Plan 01)
provides:
  - "emittableNestedDecls() computes each inner decl's refusal reason exactly once, carrying the (decl, reason) pair through the refusal loop instead of recomputing it after filtering"
affects: [127-remaining-requirenotnull-invariant-fixes]

tech-stack:
  added: []
  patterns:
    - "filter-then-mapNotNull-to-pair replaces filter-with-side-predicate-then-recompute-with-!! when a pure function is called twice on the same inputs"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt

key-decisions:
  - "Used the house square-bracket destructuring form `for ([bad, reason] in refusedInner)`, matching ModuleMapping.kt's and ValueClassMemberBridgeRuntimeBacking.kt's existing precedent, not the paren form `for ((bad, reason) in ...)`"
  - "Left the long explanatory comment block above the edited statements byte-identical; no new comments added"

requirements-completed: [INVARIANT-03]

duration: 9min
completed: 2026-11-06
---

# Phase 127 Plan 02: Capture inner-class refusal reasons once Summary

**`emittableNestedDecls()` in NestedClassRouting.kt now computes `innerRefusalReason` exactly once per inner nested decl via `.mapNotNull`, carrying the captured `(decl, reason)` pair through the refusal loop and removing the file's only `!!`.**

## Performance

- **Duration:** 9 min
- **Started:** 2026-11-06T02:28:00Z
- **Completed:** 2026-11-06T02:36:56Z
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments
- Replaced the `filter { ... && innerRefusalReason(...) != null }` + recompute-with-`innerRefusalReason(...)!!` pattern with a single `.filter { it.isInner }.mapNotNull { inner -> innerRefusalReason(this, inner)?.let { inner to it } }` pass
- Refusal loop destructures the captured pair with the house square-bracket form (`for ([bad, reason] in refusedInner)`) and passes `reason` directly to `mapper.refuse`, with no recomputation and no `!!`
- Return statement updated to `nestedDecls - refusedInner.map { it.first }.toSet()`, preserving the exact same returned decl set as before

## Task Commits

1. **Task 1: Capture (decl, reason) pairs once with mapNotNull and commit** - `d962b53c` (refactor)

**Plan metadata:** this SUMMARY.md, committed separately with pathspec.

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt` - `emittableNestedDecls()`'s refusal block restructured to compute `innerRefusalReason` once per inner decl

## Decisions Made
- Matched the plan's prescribed destructuring style and left the surrounding documentation comment untouched (both decisions already fixed in the plan; no new decisions required during execution)

## Deviations from Plan

None - plan executed exactly as written. The file matched the plan's measured interface exactly (same line numbers, same surrounding code), so no re-measurement adjustments were needed.

## Verification Evidence

- **Baseline** (unmodified file, `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.InnerClassMappingTest' --rerun`): `BUILD SUCCESSFUL`, JUnit XML `tests="7" skipped="0" failures="0" errors="0"`
- **After edit** (same command, re-run): `BUILD SUCCESSFUL`, JUnit XML `tests="7" skipped="0" failures="0" errors="0"` — identical to baseline
- **Structural check** on the edited file: `bang=0 calls=2 capture=1 loop=1 ret=1` (zero `!!`, `innerRefusalReason` appears twice — the definition plus one call — the single capturing `.mapNotNull` line, the destructuring loop header, and the updated return statement each appear exactly once)
- **Warnings:** `./gradlew :kettle-mapper:compileKotlin --rerun` produced no `w:` line referencing `NestedClassRouting.kt`
- **Commit scope:** `git show --stat d962b53c` lists only `kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt` (6 insertions, 4 deletions)
- **No added comments:** `git show d962b53c | grep '^+' | grep -c '//'` = 0

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
INVARIANT-03's target site is fixed and verified zero-behavior-change. Per this plan's own scope, `.planning/REQUIREMENTS.md` and `.planning/STATE.md` are intentionally left untouched — Plan 05 (the phase's closing gate) ticks INVARIANT-03 and does all bookkeeping after all four wave-1 plans land. No blockers for Plans 03/04/05.

## Self-Check: PASSED

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt` — FOUND (verified via Read after edit)
- Commit `d962b53c` — FOUND (`git log --oneline --all | grep d962b53c` matches `d962b53c refactor(127-02): capture inner-class refusal reasons once in emittableNestedDecls`)
- No FAILED markers above.

---
*Phase: 127-remaining-requirenotnull-invariant-fixes*
*Completed: 2026-11-06*
