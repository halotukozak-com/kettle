---
phase: 62-value-class-deep-cut
plan: 02
subsystem: mapper
tags: [kotlin, scala3, value-class, tasty, jvminline]

# Dependency graph
requires: []
provides:
  - "tableStakesValueClassUnderlying walks the full nested @JvmInline value-class chain (any depth) down to the first non-value-class primitive/String underlying, instead of refusing at one level"
  - "A real kotlinc-compiled, real-scalac-compiled, real-JVM-executed two-level and three-level nested value-class round-trip fixture"
  - "An interface-implementing intermediate level in a nested value-class chain stays refused with FUTURE-05, proven at every level of the chain, not just the outer one"
affects: [62-03, 62-04, 62-05, 62-06, 62-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "generateSequence-based chain walk over a recursive KTypeRef.valueClassUnderlying field, reusing the existing erase-and-mangled-scan mechanism unchanged"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt

key-decisions:
  - "Walked the chain with generateSequence(ref) { it.valueClassUnderlying?.takeIf { u -> u.isValueClass } }, checking valueClassHasExtraSupertype at EVERY level in the sequence (not just the outer ref), so an interface-implementing intermediate level stays refused even though it is reached through an outer value class"
  - "Updated a pre-existing Scala3TypeMappingTest case ('a value class whose underlying is itself a value class does not erase') that pinned the OLD single-level refusal -- this task's own change is exactly what moves that boundary, so the old assertion was flipped to assert the new erase-to-Int behavior, and a new sibling test was added pinning the still-refused interface-intermediate case"

requirements-completed: [VALCLASS-03]

# Metrics
duration: 35min
completed: 2026-09-29
---

# Phase 62 Plan 02: Nested-Direct-Position Value-Class Erasure Summary

**`tableStakesValueClassUnderlying` now walks an arbitrary-depth nested `@JvmInline value class` chain (via `generateSequence`) to its root primitive/`String`, erasing everywhere, instead of refusing at one level of nesting -- proven on a real JVM for both a two-level and a three-level chain.**

## Performance

- **Duration:** 35 min
- **Started:** 2026-09-29T09:52:00Z
- **Completed:** 2026-09-29T10:02:00Z
- **Tasks:** 2 completed
- **Files modified:** 4

## Accomplishments
- A value class nested inside another value class (`Outer(val i: Inner)`), at a DIRECT non-nullable parameter/return position, now erases all the way to its root primitive/`String` underlying instead of being refused -- verified end-to-end on a real JVM (kotlinc-compiled producer, scalac-compiled consumer, real invocation).
- The walk is depth-general, not hardcoded to two levels: a three-level chain (`Outer2(val o: Outer)`) erases identically, proven with its own real-JVM fixture.
- An interface-implementing intermediate level (`Outer(val i: Inner)` where `Inner : Comparable<Inner>`) correctly stays refused with the `FUTURE-05` diagnostic, proven both at the mapper-unit level and with a real kotlinc/scalac fixture asserting genuine absence from emitted TASTY.
- Zero new class-derivation machinery: this is a pure extension of the existing erase-and-mangled-scan mechanism (`ModuleFacadeRuntimeBacking`'s `KOTLIN_VALUE_CLASS_MANGLED` scan is untouched and, per 62-RESEARCH.md's own measurement, was already depth-indifferent).
- Zero golden-byte movement: every existing single-level value-class fixture in `ValueClassAcceptanceTest.kt` (`stretch`/`raw`, `greet`/`label`, the erased-name-absent-from-TASTY test, the generic/nullable/non-primitive/interface/`Result` refusal fixtures, and the Arrow `@JvmInline value class` refusal-count baseline at 106) is unchanged and still green.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED -- a two-level nested value class at a direct position is refused today** - `c9cdaa8a` (test)
2. **Task 2: GREEN -- walk the nested chain in tableStakesValueClassUnderlying, real JVM proof** - `a9fb7eec` (feat)

**Plan metadata:** (this SUMMARY commit, to follow)

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - `tableStakesValueClassUnderlying` walks the nested chain via `generateSequence`, checking `valueClassHasExtraSupertype` at every level, erasing to the root's `toScala3()`
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` - two-level/three-level erase-to-`Int` unit tests, plus an interface-intermediate refusal unit test
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` - flipped the pre-existing single-level-pinning test to assert the new erase behavior; added a sibling pinning the still-refused interface-intermediate case
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` - a real kotlinc/scalac/JVM two-level-and-three-level nested value-class round-trip acceptance test, plus a real-fixture interface-intermediate refusal test

## Decisions Made
- The extra-supertype guard is checked at every level of the `generateSequence` chain (including the outermost `ref`, matching prior behavior exactly for the non-nested case), so an interface-implementing value class ANYWHERE in the chain -- not just at the outermost position -- keeps the whole chain refused.
- `SANCTIONED_UNSIGNED_PRIMITIVES` exemption is preserved per-level (via `level.dottedName`), matching the pre-existing single-level exemption semantics; no unsigned-primitive-in-a-nested-chain fixture exists today so this is an unexercised but conservative generalization of the existing rule, not new policy.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug/behavior-pinning test] Updated a pre-existing test outside the plan's declared file scope that pinned the old single-level refusal**
- **Found during:** Task 2, running the full `:kettle-mapper:test` suite as an extra safety check beyond the plan's own filtered verification command
- **Issue:** `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` (not in this plan's declared `files_modified`) contained `` `a value class whose underlying is itself a value class does not erase`() ``, asserting `tableStakesValueClassUnderlying(nested) == null` for a two-level `Outer(Inner(Int))` case -- directly the old behavior this task's own change was designed to flip
- **Fix:** Renamed the test to `` `a value class whose underlying is itself a value class walks the chain to the root Int`() `` and updated its assertion to expect the erased `Int` reference; added a new sibling test pinning the still-refused interface-intermediate case at the same unit-test level
- **Files modified:** `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt`
- **Verification:** `./gradlew :kettle-mapper:test` (full suite, 308 tests) green after the fix
- **Committed in:** `a9fb7eec` (part of Task 2's commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 -- a behavior-pinning test directly contradicted by this task's own intended change)
**Impact on plan:** Necessary for correctness of the test suite as a whole; no scope creep beyond what this task's own change required. The plan's own declared `files_modified` list did not anticipate this file, but the fix is a direct, mechanical consequence of the plan's own Task 2 objective, not new functionality.

## Issues Encountered
None beyond the deviation above.

**Concurrent-agent note:** During execution, a foreign commit (`8bf6733d`, `test(61-06): prove parameter-position and nullable-interaction override boxing on a real JVM`) appeared in the working tree between this plan's own two commits, from a sibling Phase 61 wave running concurrently. Verified via `git show --stat 8bf6733d`: it touches only `kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt` and `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/consumer/ValueClassConsumerProofTest.kt` -- zero overlap with this plan's declared file scope. Not reverted, not touched.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- The DIRECT-position half of VALCLASS-03's "...or nested inside another value class" wording is now closed, independent of whether 62-03..62-06 (the harder generic/nullable/Any/interface-implementation real-class-derivation work) fits this phase's wave budget.
- A nested value class reachable only through a GENERIC/nullable/interface position of the OUTER class is still refused, unchanged -- that remains in scope for the harder derivation work in later waves of this phase, not this plan.
- `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` were deliberately left untouched per this phase's own bookkeeping convention -- owned exclusively by the phase's closing plan (62-07).

## Self-Check: PASSED

- FOUND: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`
- FOUND: `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt`
- FOUND: `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt`
- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt`
- FOUND: `.planning/phases/62-value-class-deep-cut/62-02-SUMMARY.md`
- FOUND commit: `c9cdaa8a` (Task 1, RED)
- FOUND commit: `a9fb7eec` (Task 2, GREEN)
- `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*"` -- green (10 tests)
- `./gradlew :kettle-compiler-plugin:test --tests "*ValueClass*"` -- green (25 tests, including the two-level/three-level nested round-trip and the interface-intermediate refusal)
- `./gradlew :kettle-mapper:test` (full suite) -- green (308 tests), confirming zero regression beyond the deliberately-updated `Scala3TypeMappingTest` case

---
*Phase: 62-value-class-deep-cut*
*Completed: 2026-09-29*
