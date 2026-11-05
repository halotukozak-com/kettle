---
phase: 126-callback-hell-reduction
plan: 04
subsystem: mapper
tags: [kotlin, refactor, callback-hell, local-fun, cross-file-collision]

# Dependency graph
requires:
  - phase: 117-modulemapping-kt-decomposition
    provides: local-fun extraction shape and capture/shadowing precedent for resolveNameCollision's siblings
provides:
  - "keptMovingMethods: a sibling local fun of migrateMethods inside resolveNameCollision, holding the per-origin buildList/refuse collision logic verbatim"
  - "migrateMethods flattened to two nesting levels (for/if)"
affects: [126-05 (phase gate closing CALLBACK-05)]

# Tech tracking
tech-stack:
  added: []
  patterns: ["local fun sibling extraction for functions that close over a function-local data class (FacadeRef)"]

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt

key-decisions:
  - "Helper declared as a plain local fun (no private/internal/public, no context(...) header) because FacadeRef is a data class local to mergeCrossFileToplevelCollisions; mapper and pkg are captured lexically exactly as migrateMethods's existing siblings already do. No context(...) header was needed -- compiled first try."
  - "Placed directly above migrateMethods, inside resolveNameCollision's breakable { ... } body, matching the plan's specified sibling order."

requirements-completed: [CALLBACK-05]

# Metrics
duration: ~12min
completed: 2026-11-06
---

# Phase 126 Plan 04: Flatten ModuleMapping.migrateMethods Summary

**Extracted the per-origin "keep non-colliding methods, refuse the rest" buildList/refuse block out of `migrateMethods` into a new sibling local fun `keptMovingMethods`, reducing `migrateMethods` from six nesting levels to two (for/if), with zero behavior change.**

## Performance

- **Duration:** ~12 min
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments
- `keptMovingMethods(ref, originFacade, moving, seen)` now holds the verbatim `buildList { for (def in moving) { ... } }` collision-refusal logic as a local fun sibling of `migrateMethods`, inside `resolveNameCollision`'s `breakable { ... }` body.
- `migrateMethods` body is now two levels deep: `for (ref in nonHostRefs) { if (moving.isNotEmpty()) { ... } }`, with the collision logic replaced by one call: `val keptMoving = keptMovingMethods(ref, originFacade, moving, seen)`.
- Verified byte-for-byte verbatim move of the block via `verify_verbatim_move.py` (`hits=1`).
- Confirmed zero behavior change: CrossFileToplevelMergeTest (18/18) and the full kettle-mapper aggregate (445/445) both identical before and after; 0 `ModuleMapping` compiler warnings before and after.

## Task Commits

1. **Task 1: Extract keptMovingMethods as a sibling local fun and flatten migrateMethods (CALLBACK-05)** - `b68526bc` (refactor)

**Plan metadata:** (this commit, docs)

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` - added local fun `keptMovingMethods` as a sibling of `migrateMethods` inside `resolveNameCollision`; flattened `migrateMethods`'s body to call it instead of inlining the `buildList`/`for`/`if`-`else`/`context{}` block.

## Decisions Made
- No `context(...)` header or visibility modifier needed on `keptMovingMethods` -- it compiled correctly as a bare local fun on the first attempt, confirming the plan's prediction from Phase 117's precedent.
- No new comments added; the moved block's existing comment-free body was preserved verbatim.

## Deviations from Plan

None - plan executed exactly as written. The file's `migrateMethods` location (line 169) matched the plan's "re-measured 2026-11-06" citation exactly; no further drift was found.

## Before/After Measurements

**Baseline (unmodified ModuleMapping.kt, HEAD before this plan's commit):**
- Full kettle-mapper aggregate: `tests=445 skipped=0 errors=0 failures=0`
- `CrossFileToplevelMergeTest`: `tests=18 skipped=0 failures=0 errors=0`
- `ModuleMapping` compiler warning count (`grep -c '^w: .*ModuleMapping'` on `:kettle-mapper:compileKotlin --rerun`): `0`

**After the change:**
- Full kettle-mapper aggregate: `tests=445 skipped=0 errors=0 failures=0` (identical)
- `CrossFileToplevelMergeTest`: `tests=18 skipped=0 failures=0 errors=0` (identical)
- `ModuleMapping` compiler warning count: `0` (unchanged, `<=` base)
- Verbatim-move proof: `VERBATIM 18 hits=1`
- Acceptance-criteria grep: `occ=2 vis=0 call=1 inMigrate=0`; `NES("${originFacade.fullName}.${def.name}")` occurs exactly once (moved, not duplicated or rewritten)
- `git show --stat HEAD` lists only `ModuleMapping.kt`, subject `refactor(126-04): extract keptMovingMethods from ModuleMapping migrateMethods`

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
`migrateMethods` is now at most two levels deep, with the collision-refusal logic in one named local helper and tests unchanged. CALLBACK-05 is implemented in one atomic, verified commit. Plan 05 (the phase gate) can now re-run the full before/after proof across all four 126 plans and tick CALLBACK-05 complete in REQUIREMENTS.md.

---
*Phase: 126-callback-hell-reduction*
*Completed: 2026-11-06*
