---
phase: 18-arrow-nel-nset-wrapper-fix
plan: 01
subsystem: generator
tags: [typemapper, kotlin-collections, java-util, nel, arrow, scala-3]

requires:
  - phase: 17-duration-scala-side-ux
    provides: stable plugin test suite at 198 baseline before NEL work

provides:
  - classNameMap entries for kotlin/collections/ListIterator and MutableListIterator
  - 4 new TypeMapperTest assertions (positive, alias, parameterized, nullable)

affects:
  - 18-02 (usesTypeParam / renderWrapper fix — consumes corrected TypeMapper to turn NEL wrapper GREEN)
  - WrapperGenerator.renderWrapper (proxy method return types now resolve ListIterator correctly)

tech-stack:
  added: []
  patterns:
    - "kotlin/collections/Mutable* -> same java.util.* as read-only counterpart (MutableListIterator maps to java.util.ListIterator, mirrors MutableList->java.util.List)"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/TypeMapper.scala
    - plugin/src/test/scala/kotlininterop/TypeMapperTest.scala

key-decisions:
  - "ListIterator and MutableListIterator map to java.util.ListIterator — these are compile-time Kotlin fictions with no independent JVM classfile"
  - "Entries placed after kotlin/collections/Iterator and before kotlin/collections/Map.Entry in classNameMap — preserves sorted grouping"

patterns-established:
  - "TDD for classNameMap additions: write 4 RED tests (positive/alias/parameterized/nullable), then add map entries to turn GREEN"

requirements-completed: [NEL-01]

duration: 2min
completed: 2026-04-19
---

# Phase 18 Plan 01: TypeMapper ListIterator Entries Summary

**Added kotlin/collections/ListIterator and MutableListIterator -> java.util.ListIterator to TypeMapper.classNameMap, fixing the root cause of NEL wrapper compile errors (NEL-01)**

## Performance

- **Duration:** 2 min
- **Started:** 2026-04-19T16:44:09Z
- **Completed:** 2026-04-19T16:45:47Z
- **Tasks:** 2 (TDD RED + GREEN)
- **Files modified:** 2

## Accomplishments
- Added 2 classNameMap entries after `kotlin/collections/Iterator` and before `kotlin/collections/Map.Entry`
- Wrote 4 munit tests covering positive mapping, MutableListIterator alias, parameterized form (`ListIterator[Int]`), and nullable form (`java.util.ListIterator | Null`)
- Full plugin suite went from 204 to 208 tests (4 new), all passing; MilestoneGate 6/6 still green

## Task Commits

Each task was committed atomically:

1. **Task 1: Add failing tests (RED)** - `1d6d48c` (test)
2. **Task 2: Add classNameMap entries (GREEN)** - `c996358` (feat)

**Plan metadata:** (docs commit — pending)

_Note: TDD tasks have two commits: test (RED) then feat (GREEN)_

## Files Created/Modified
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` — 3 lines added (comment + 2 map entries) at line 142
- `plugin/src/test/scala/kotlininterop/TypeMapperTest.scala` — 25 lines added (4 new munit tests at end of suite)

## Exact Diff

### TypeMapper.scala additions (lines 142-144 after edit)
```scala
    // Arrow NEL fix (NEL-01): ListIterator is a JVM fiction over java.util.ListIterator; MutableListIterator aliases the same JVM type.
    "kotlin/collections/ListIterator" -> "java.util.ListIterator",
    "kotlin/collections/MutableListIterator" -> "java.util.ListIterator",
```

### TypeMapperTest.scala additions (end of file)
Four new tests: positive plain, MutableListIterator alias, parameterized `ListIterator[Int]`, nullable `ListIterator | Null`.

## Plugin Test Count

| Suite | Before | After |
|-------|--------|-------|
| TypeMapperTest | 27 | 31 |
| Full plugin/test | 204 | 208 |
| MilestoneGateTest | 6 | 6 |

## NEL-01 Requirement Verification

```
grep -n '"kotlin/collections/ListIterator" -> "java.util.ListIterator"' plugin/src/main/scala/kotlininterop/TypeMapper.scala
# 143:    "kotlin/collections/ListIterator" -> "java.util.ListIterator",

grep -n '"kotlin/collections/MutableListIterator" -> "java.util.ListIterator"' plugin/src/main/scala/kotlininterop/TypeMapper.scala
# 144:    "kotlin/collections/MutableListIterator" -> "java.util.ListIterator",
```

NEL-01 is satisfied. TypeMapper.toScala now correctly resolves both types to `java.util.ListIterator`.

## Scope Note

This plan intentionally does NOT investigate or touch `usesTypeParam` in WrapperGenerator.scala. NEL-02 through NEL-06 (wrapper compile, method recovery count, NSet parity, Result regression guard) remain pending in Plan 18-02.

## Observations from sbt "plugin/test"

The full run (208 tests, 6 seconds) confirmed zero regressions. MilestoneGateTest passed all 6 assertions. The NEL/NSet `WrapperCompileFailed` entries are expected to still exist at this point — Plan 18-02 addresses `usesTypeParam` to turn those from compile failures to passing wrappers.

## Decisions Made
- Placed entries between `kotlin/collections/Iterator` and `kotlin/collections/Map.Entry` — preserves alphabetical grouping of kotlin/collections/* block
- Used `java.util.ListIterator` (not `java.lang.` prefix) consistent with other collection mappings in the same block

## Deviations from Plan
None — plan executed exactly as written.

## Issues Encountered
None.

## Next Phase Readiness
- Plan 18-02 can now assume TypeMapper resolves ListIterator correctly; its sole focus is `usesTypeParam` recursion in WrapperGenerator to fix NEL/NSet wrapper compilation
- No blockers

---
*Phase: 18-arrow-nel-nset-wrapper-fix*
*Completed: 2026-04-19*
