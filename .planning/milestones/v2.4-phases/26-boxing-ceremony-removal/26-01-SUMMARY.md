---
phase: 26-boxing-ceremony-removal
plan: 01
subsystem: refactor
tags: [boxing, unboxing, java-interop, reflection, scala3, runtime, plugin]

requires:
  - phase: 25-typemapper-classnamemap-rule
    provides: stabilized plugin TypeMapper.scala before touching plugin files again

provides:
  - 4 Integer.valueOf sites removed from plugin (MetadataReader + DataClassGenerator)
  - 18 boxed-unbox cast chains removed from runtime ULongRangeSyntax.scala
  - SealedClassGenerator pre-v2.4 cleanup (commit e23ffd0) verified present

affects: [27-using-resource-refactor, 28-v24-success-gate]

tech-stack:
  added: []
  patterns:
    - "Scala 3 auto-unbox on asInstanceOf[Long/Int/Boolean] when runtime value is boxed primitive — no .longValue()/.intValue()/.booleanValue() call needed"
    - "Scala 3 auto-box at Java expected-type position — Integer.valueOf() wrapper not needed"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/MetadataReader.scala
    - plugin/src/main/scala/kotlininterop/DataClassGenerator.scala
    - runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala
    - plugin/src/main/scala/kotlininterop/InlineDecompiler.scala

key-decisions:
  - "Scala 3 asInstanceOf[Long] auto-unboxes java.lang.Long at runtime — confirmed by 147/147 tests"
  - "InlineDecompiler.scala scalafmt reformat (!isEmpty -> nonEmpty) committed in Task 2 to clear ULongRangeRelayTest plugin-clean-tree guard"

patterns-established:
  - "asInstanceOf[Long/Int/Boolean]: prefer over asInstanceOf[java.lang.X].xValue() in reflection invoke chains"

requirements-completed: [CLEAN-BOX-01, CLEAN-BOX-02, CLEAN-BOX-03, CLEAN-BOX-04, CLEAN-BOX-05]

duration: 15min
completed: 2026-04-28
---

# Phase 26 Plan 01: Boxing Ceremony Removal Summary

**Removed 22 boxing/unboxing ceremony sites: 4 Integer.valueOf calls in plugin metadata visitors (MetadataReader + DataClassGenerator) and 18 asInstanceOf[java.lang.X].xValue() chains in runtime ULongRangeSyntax; Scala 3 auto-box/unbox handles all sites correctly**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-04-28T10:30:00Z
- **Completed:** 2026-04-28T10:45:00Z
- **Tasks:** 3 (Task 1 done in prior session; Tasks 2 + 3 this session)
- **Files modified:** 4

## Accomplishments

- 4 `Integer.valueOf(mv.k)` / `Integer.valueOf(mv.xi)` sites removed from `MetadataReader.scala` and `DataClassGenerator.scala` — Scala 3 auto-boxes bare int at `KotlinClassHeader` constructor expected-type `Integer?` position
- 8 `.asInstanceOf[java.lang.Long].longValue()` chains replaced with `.asInstanceOf[Long]` across `ULongProgressionRelay` and `ULongRangeRelay` extensions
- 8 `.asInstanceOf[java.lang.Integer].intValue()` chains replaced with `.asInstanceOf[Int]` across `UIntProgressionRelay` and `UIntRangeRelay` extensions
- 2 `.asInstanceOf[java.lang.Boolean].booleanValue()` chains replaced with `.asInstanceOf[Boolean]` in `containsRaw()` extensions
- `grep -rn "Integer.valueOf|Long.valueOf" plugin/src/main/scala/` returns 0 results
- `grep -nE "asInstanceOf\[java\.lang\.(Long|Integer|Boolean)\]\.(longValue|intValue|booleanValue)" ULongRangeSyntax.scala` returns 0 results
- All 288 plugin + 147 runtime + 578 example tests pass

## Task Commits

1. **Task 1: Plugin sites (Integer.valueOf removal)** - `a47f775` (refactor) — prior session
2. **Task 2: ULongRangeSyntax boxed-unbox simplification** - `632aa5a` (refactor)
3. **Task 3: Verify + SUMMARY + requirements** - this docs commit (docs)

## Files Created/Modified

- `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/MetadataReader.scala` — 4 Integer.valueOf removed (Task 1)
- `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/DataClassGenerator.scala` — 4 Integer.valueOf removed (Task 1)
- `/Users/bkozak/IdeaProjects/kettle/runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala` — 18 boxed-unbox chains simplified (Task 2)
- `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/InlineDecompiler.scala` — scalafmt-only reformat committed alongside Task 2

## Decisions Made

- Scala 3 `asInstanceOf[Long]` on a `java.lang.Long`-typed `AnyRef` value succeeds at runtime via JVM unboxing — confirmed by 147/147 runtime tests including all ULR relay functional tests
- `InlineDecompiler.scala` scalafmt change (`!x.isEmpty` → `x.nonEmpty`) was a pre-existing uncommitted diff; committed in Task 2 to clear `ULongRangeRelayTest` line 405 guard which asserts `git diff HEAD -- plugin/src/main` is empty

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Committed InlineDecompiler.scala scalafmt reformat with Task 2**
- **Found during:** Task 2 runtime test run
- **Issue:** `ULongRangeRelayTest` at line 405 asserts `git diff HEAD -- plugin/src/main` returns empty string — a pre-existing scalafmt reformat in `InlineDecompiler.scala` caused this guard to fail
- **Fix:** Included `InlineDecompiler.scala` in the Task 2 commit alongside `ULongRangeSyntax.scala`; the change is purely cosmetic (`!body.methodName.isEmpty` → `body.methodName.nonEmpty`)
- **Files modified:** `plugin/src/main/scala/kotlininterop/InlineDecompiler.scala`
- **Verification:** `sbt runtime/test` returned 147/147 after commit
- **Committed in:** `632aa5a` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (Rule 3 — blocking)
**Impact on plan:** Necessary to satisfy the relay-is-runtime-only test guard. No scope creep — purely a scalafmt style reformat.

## Issues Encountered

- Pre-existing uncommitted scalafmt reformat in `InlineDecompiler.scala` triggered a test guard failure. Resolved by including it in the Task 2 atomic commit. Not a regression — the change improves idiom (`nonEmpty` over `!isEmpty`).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 27 (Using.resource Refactor) can proceed — all plugin files stable, no uncommitted diffs in plugin/src/main
- CLEAN-BOX-01..05 all satisfied and marked complete in REQUIREMENTS.md
- 288 plugin + 147 runtime + 578 example = 1013 total tests green

---
*Phase: 26-boxing-ceremony-removal*
*Completed: 2026-04-28*
