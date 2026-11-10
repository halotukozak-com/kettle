---
phase: 127-remaining-requirenotnull-invariant-fixes
plan: 03
subsystem: emitter
tags: [kotlin, refactor, vararg, tasty-emitter]

# Dependency graph
requires: []
provides:
  - "VarargOverloadDisambiguation.kt's targetNames no longer re-reads varargElementInternalName with !! after filtering on it"
affects: [127-05]

# Tech tracking
tech-stack:
  added: []
  patterns: ["mapNotNull to capture a filtered-on nullable field once, instead of filter+!! two steps later"]

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt

key-decisions:
  - "Kept the square-bracket lambda destructuring style already used elsewhere in targetNames"
  - "Left the outer group-level filter (group.any { varargElementInternalName != null }) untouched -- it is an early exit on a different list, not a recompute of an unwrapped value"

patterns-established:
  - "Pattern: group.mapNotNull { [k, v] -> v.nullableField?.let { k to it } } to carry a just-proven-non-null field forward without a later !!"

requirements-completed: [INVARIANT-04]

# Metrics
duration: 5min
completed: 2026-11-06
---

# Phase 127 Plan 03: Capture the vararg element name once in targetNames Summary

**Replaced `VarargOverloadDisambiguation.kt`'s recompute-after-filter `d.varargElementInternalName!!` (line 110) with a value captured non-null via `mapNotNull` in `targetNames`, zero behavior change.**

## Performance

- **Duration:** 5 min
- **Started:** 2026-11-06T02:30:00Z (approx, continued after a rate-limit interruption)
- **Completed:** 2026-11-06T02:39:30Z
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments
- `targetNames`'s `varargs` list is now `List<Pair<Scala3DefDef, NonEmptyString>>` built via `group.mapNotNull { [def, d] -> d.varargElementInternalName?.let { def to it } }`, so the vararg element name is captured at the exact point its non-nullness is known.
- The `!!` on `d.varargElementInternalName!!` is gone; `associate` now reads the already-captured `elementName` directly.
- `VarargOverloadDisambiguationTest` (15 tests) is byte-identical before and after: `tests=15 failures=0 errors=0 skipped=0` on both the baseline and the edited file, `BUILD SUCCESSFUL` both times.
- Measured `!!` line at HEAD before this edit: line 110 (confirms the plan's own citation; the ROADMAP/REQUIREMENTS `:109` citation remains stale and is Plan 05's to correct).

## Task Commits

Each task was committed atomically:

1. **Task 1: Capture the non-null vararg element name in mapNotNull and commit** - `72b03cd8` (refactor)

**Plan metadata:** (this commit, docs: complete plan summary)

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` - `targetNames`'s `varargs`/`proposed` pair restructured to capture the vararg element name once via `mapNotNull`, removing the sole `!!` in the file

## Decisions Made
- Kept the file's existing square-bracket lambda destructuring style (already used twice in `targetNames`), rather than introducing `.first`/`.second` or renaming the destructuring convention.
- Left the outer `group.filter { ... group.any { it.second.varargElementInternalName != null } }` early-exit untouched, since it filters whole groups and never itself unwraps the nullable field with `!!`.

## Deviations from Plan

None - plan executed exactly as written. The `!!` was confirmed at the plan-cited line 110 before editing, matching the plan's "line 110 at HEAD 8ae88f03" citation exactly (no `:109`/`:110` drift found on this file in this session).

## Issues Encountered

One benign interruption: this session was cut off mid-plan by a rate limit after the task's own commit (`72b03cd8`) had already landed and `git status` was already clean. On resumption, the landed commit was verified (`git log`, `git status --short`) before any further action; no edit, re-edit, or re-commit was made to the already-committed file.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `VarargOverloadDisambiguation.kt` now has zero `!!` sites (`grep -c '!!'` = 0), tested green, one commit.
- INVARIANT-04 is NOT ticked in `.planning/REQUIREMENTS.md` by this plan, per this phase's wave-1 convention; Plan 127-05 (the closing gate) ticks it after all 4 wave-1 plans land and corrects the stale `:109` -> `:110` citation.
- No blockers for sibling wave-1 plans (127-01, 127-02 already landed; 127-04 not yet observed in this tree as of this plan's commit).

## Self-Check

```
$ git log --oneline --all | grep -q "72b03cd8" && echo "FOUND: 72b03cd8" || echo "MISSING: 72b03cd8"
FOUND: 72b03cd8
$ [ -f "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt" ] && echo "FOUND: VarargOverloadDisambiguation.kt" || echo "MISSING"
FOUND: VarargOverloadDisambiguation.kt
$ grep -c '!!' kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt
0
```

## Self-Check: PASSED

---
*Phase: 127-remaining-requirenotnull-invariant-fixes*
*Completed: 2026-11-06*
