---
phase: 12-type-system-boxing
plan: 01
subsystem: codegen
tags: [scala, kotlin, type-system, boxing, jvm, codegen, type-mapper]

# Dependency graph
requires:
  - phase: 11-foundation
    provides: filter chain conventions, SkipReason enum with isAvoidable, trackFilter helper
provides:
  - javaGenericContainers with ClosedFloatingPointRange, OpenEndRange, Comparator (39 entries)
  - BoxingMismatch skip count reduced from 4 to 0
  - ComparatorParam skip count reduced from 40 to 0
  - hasReturnTypeBoxingIssue dead code removed
  - ~44 new methods generated (rangeTo on Float/Double, maxWith/minWith/sortedWith/sortWith on primitive arrays)
affects:
  - 13-facade-wiring (OverloadConflict wiring may see increased method counts; Comparator methods now generated)
  - 15-gate (success metric: zero avoidable skips)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Extend javaGenericContainers Set to unblock categories of skipped methods — all boxing logic is data-driven off this Set"
    - "Remove-the-skip: once container in Set, trackFilter step becomes dead code and is deleted"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala

key-decisions:
  - "Add ClosedFloatingPointRange + OpenEndRange after ClosedRange in javaGenericContainers; add Comparator after NavigableMap"
  - "Remove hasReturnTypeBoxingIssue helper entirely (was redundant once its types moved into javaGenericContainers)"
  - "Remove both trackFilter steps for BoxingMismatch and ComparatorParam (filters now dead)"
  - "Preserve SkipReason.BoxingMismatch and SkipReason.ComparatorParam enum cases — reserved for Phase 13 wiring"

patterns-established:
  - "javaGenericContainers is the single control surface for boxing: add a container entry, the filter skip becomes dead code, remove it"

requirements-completed: [BOX-01, BOX-02, BOX-03]

# Metrics
duration: 3min
completed: 2026-04-15
---

# Phase 12 Plan 01: Type System Boxing Summary

**Three-string fix: adding ClosedFloatingPointRange, OpenEndRange, and Comparator to javaGenericContainers eliminates ~44 BoxingMismatch and ComparatorParam skips, shrinking avoidable skip count toward zero**

## Performance

- **Duration:** ~3 min
- **Started:** 2026-04-15T08:50:44Z
- **Completed:** 2026-04-15T08:53:09Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments
- Added 3 entries to `javaGenericContainers` (36 -> 39 entries): `ClosedFloatingPointRange`, `OpenEndRange`, `Comparator`
- Removed `BoxingMismatch` trackFilter step and dead `hasReturnTypeBoxingIssue` helper
- Removed `ComparatorParam` trackFilter step for primitive-array receivers
- All 145 plugin tests pass; `SkipReason.BoxingMismatch` and `SkipReason.ComparatorParam` enum cases preserved for Phase 13
- `sbt example/compile` has zero new errors (pre-existing `kotlin.String.Companion` error unchanged)

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — add failing tests for BoxingMismatch and ComparatorParam** - `c82a797` (test)
2. **Task 2: GREEN — extend javaGenericContainers + remove dead filters** - `3563e75` (feat)

_TDD: RED then GREEN as specified._

## Files Created/Modified
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` - Added 3 entries to javaGenericContainers; removed BoxingMismatch + ComparatorParam filter blocks; removed hasReturnTypeBoxingIssue helper
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` - Added BOX-01, BOX-02 tests; inverted OVER-01 to BOX-02b

## Decisions Made
- Used TDD RED/GREEN split into separate commits as required by plan type
- SkipReason enum cases preserved (not removed) — Phase 13 wiring may still emit them from BytecodeVerifier ambiguity checks

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 13 (Facade + OverloadConflict wiring) can proceed: Comparator methods now generate rather than skip, giving accurate counts for conflict detection
- `javaGenericContainers` is at 39 entries; any further boxing gaps would follow the same add-entry pattern
- `SkipReason.BoxingMismatch` and `SkipReason.ComparatorParam` reserved for Phase 13 emit paths if needed

---
*Phase: 12-type-system-boxing*
*Completed: 2026-04-15*
