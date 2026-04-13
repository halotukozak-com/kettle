---
phase: 11-foundation
plan: 01
subsystem: codegen
tags: [scala, kotlin, skip-report, filter-chain, SkipReason]

# Dependency graph
requires: []
provides:
  - ScalaBuiltinShadow SkipReason enum case with (receiverClass, methodName) fields
  - ScalaBuiltins object with AnyVal numeric shadow set (7 methods x 7 types = 49 pairs)
  - ScalaBuiltinShadow filter wired in CodeGenerator BEFORE InlineClassMangledMethod
  - isAvoidable: Boolean and exampleName: String methods on SkipReason enum
  - Two-section skip report (AVOIDABLE SKIPS / INHERENT SKIPS) with per-category examples
  - Baseline comparison headline: Avoidable skips: N / Baseline (v2.0): 496 / Reduction: X%
affects: [11-02, 11-03, 11-04, 12-foundation, 13-foundation, 14-foundation, 15-foundation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "ScalaBuiltins hardcoded shadow set: Set[(String, String)] keyed on (scalaReceiverType, methodName)"
    - "Filter chain ordering: ScalaBuiltinShadow before InlineClassMangledMethod — earlier filter claims attribution"
    - "Two-section skip report: isAvoidable partitions SkipReason list; formatSection renders per-category with examples"

key-files:
  created:
    - plugin/src/main/scala/kotlininterop/ScalaBuiltins.scala
  modified:
    - plugin/src/main/scala/kotlininterop/SkipReason.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala

key-decisions:
  - "ScalaBuiltinShadow is inherent (not avoidable) — it represents fundamental Kotlin-Scala name collision, not fixable by generation"
  - "Shadow set starts conservative: AnyVal numeric conversions only (toInt/toLong/toByte/toShort/toFloat/toDouble/toChar on Int/Long/Byte/Short/Float/Double/Char)"
  - "Filter order: ScalaBuiltinShadow before InlineClassMangledMethod ensures shadowing dominates attribution"
  - "exampleName accessor centralized on SkipReason enum for uniform per-category example extraction"
  - "V2_0_BASELINE = 496 hardcoded in GeneratorMain — tracks avoidable skip reduction over Phase 11-15 work"

patterns-established:
  - "isAvoidable: Boolean on SkipReason — all future SkipReason cases must be classified avoidable or inherent"
  - "exampleName: String on SkipReason — all future SkipReason cases must provide a display name"
  - "TDD flow: RED commit (failing tests) → GREEN commit (implementation) per task"

requirements-completed: [FOUND-01, FOUND-02, FOUND-03]

# Metrics
duration: 4min
completed: 2026-04-13
---

# Phase 11 Plan 01: ScalaBuiltinShadow + Two-Section Skip Report Summary

**ScalaBuiltinShadow SkipReason + ScalaBuiltins filter wired before InlineClassMangledMethod; skip report restructured into avoidable/inherent sections with v2.0 baseline comparison**

## Performance

- **Duration:** ~4 min
- **Started:** 2026-04-13T15:03:09Z
- **Completed:** 2026-04-13T15:07:00Z
- **Tasks:** 2
- **Files modified:** 6 (1 created)

## Accomplishments

- ScalaBuiltinShadow(receiverClass, methodName) case added to SkipReason enum; covers AnyVal numeric conversions (49 pairs)
- ScalaBuiltins.isScalaBuiltinShadow filter wired in CodeGenerator chain BEFORE InlineClassMangledMethod so shadowing dominates attribution
- Skip report restructured: AVOIDABLE SKIPS (target: 0) + INHERENT SKIPS (documented) sections with per-category counts and up to 3 example names
- Baseline headline: `Avoidable skips: N / Baseline (v2.0): 496 / Reduction: X%` — tracks v2.1 progress
- All 118 tests pass (28 CodeGeneratorTest + 9 SkipReport tests + 81 others)

## Task Commits

Each task was committed atomically with TDD RED/GREEN commits:

1. **Task 1 RED: ScalaBuiltinShadow tests** - `e107d1e` (test)
2. **Task 1 GREEN: ScalaBuiltinShadow implementation** - `506e07d` (feat)
3. **Task 2 RED: skip report tests** - `becb236` (test)
4. **Task 2 GREEN: skip report implementation** - `ec040ec` (feat)

**Plan metadata:** (docs commit follows)

_TDD tasks have separate RED and GREEN commits per protocol._

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/ScalaBuiltins.scala` — New: hardcoded (scalaReceiverType, methodName) shadow set; isScalaBuiltinShadow predicate
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — Added ScalaBuiltinShadow case, isAvoidable method, exampleName accessor
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — ScalaBuiltinShadow trackFilter inserted before InlineClassMangledMethod
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — formatSkipReport rewritten with two-section layout and V2_0_BASELINE constant
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — 3 ScalaBuiltinShadow filter tests added
- `plugin/src/test/scala/kotlininterop/SkipReportTest.scala` — Rewritten for two-section format, isAvoidable classification tests
- `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` — Two-section + baseline headline integration tests

## Decisions Made

- ScalaBuiltinShadow classified as **inherent** (not avoidable) — the collision is fundamental, not a generator bug
- Initial shadow set: AnyVal numeric conversions only; conservative start, expand when CompileTestFailure surfaces new collisions
- `exampleName` and `isAvoidable` placed directly on the SkipReason enum (not in a separate helper) for cohesion

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## Next Phase Readiness

- ScalaBuiltinShadow is the gating dependency for Plan 11-02 (NullableReceiver generation) and Plan 11-04 (DeprecatedOverload), both of which require the filter to be in place before generating methods that might shadow Scala builtins
- The isAvoidable classification is frozen for v2.1 as documented in 11-CONTEXT.md
- All downstream plans (11-02, 11-03, 11-04) can now see avoidable skip count trending toward 0 in the skip report

---
*Phase: 11-foundation*
*Completed: 2026-04-13*
