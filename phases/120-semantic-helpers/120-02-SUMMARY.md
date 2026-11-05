---
phase: 120-semantic-helpers
plan: 02
subsystem: model
tags: [kotlin, scala3, jvm-erasure, extract-helper, zero-behavior-change]

# Dependency graph
requires: ["120-01"]
provides:
  - "Scala3TypeRef.isScalaArray, a member predicate replacing 3 separately derived structural checks"
  - "JvmErasure.descriptorOf's array branch now requires the scala package, closing the mis-erasure gap 120-01 pinned"
affects: [120-04]

# Tech tracking
tech-stack:
  added: []
  patterns: ["single named predicate (isScalaArray) unifying 3 call sites with different safety profiles, one real behavior change disclosed and test-pinned ahead of the fix"]

key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt

key-decisions:
  - "isScalaArray placed as a computed member property in Scala3TypeRef's class body, directly after isApplied, reusing the companion's private scalaPkg without widening its visibility"
  - "Scala3TreePickler.kt's require collapsed from a 7-line block to one line; the message string and param.type.typeArguments.size == 1 arity check stayed untouched, since isScalaArray checks identity only, never arity"
  - "FunctionMapping.kt's inner element-type check (packageName == scala && simpleName in SCALA_PRIMITIVE_NAMES) stayed exactly as is -- it tests the vararg's ELEMENT type, not the array ref isScalaArray replaced"

requirements-completed: []  # HELPER-01 is ticked only by the closing plan 120-04, per this plan's own protocol

# Metrics
duration: 20min
completed: 2026-11-05
---

# Phase 120 Plan 02: Scala3TypeRef.isScalaArray at all 3 call sites Summary

**Added one member predicate `Scala3TypeRef.isScalaArray` and applied it at all 3 raw `simpleName == Name("Array")` checks, closing `JvmErasure.descriptorOf`'s real mis-erasure gap (the only behavior change) while leaving the pickler and mapper sites behavior-identical.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-11-05T05:58Z (session start)
- **Completed:** 2026-11-05T06:06:39Z
- **Tasks:** 2 completed
- **Files modified:** 4

## Accomplishments

- Added `val isScalaArray: Boolean get() = packageName == scalaPkg && simpleName == Name("Array")` to `Scala3TypeRef`'s class body, right after `isApplied`, with the wrapped KDoc the plan specified. `scalaPkg` stayed `private` in the companion block, visible to the member via this repo's companion-block syntax.
- Changed `JvmErasure.kt`'s array-branch guard from `ref.isApplied && ref.simpleName == Name("Array")` to `ref.isApplied && ref.isScalaArray`.
- `:kettle-model:test --rerun --continue` after Task 1: BUILD SUCCESSFUL, 138 tests, 0 failures, 0 errors (120-01's BASE_MODEL 137 + 1, now fully green). `JvmErasureTest`'s own XML: `tests="4" failures="0"`. 120-01's RED test (`a type named Array outside package scala erases to its own class descriptor`) flipped GREEN with zero edits to the test file: `git diff -- kettle-model/src/test` printed nothing.
- Collapsed `Scala3TreePickler.kt`'s repeated-param `require` from a 7-line block (`param.type.packageName == Name("scala") && param.type.simpleName == Name("Array") && param.type.typeArguments.size == 1`) to the single line `require(!param.isVararg || (param.type.isScalaArray && param.type.typeArguments.size == 1))`. The message string and the arity check are untouched.
- Changed `FunctionMapping.kt`'s vararg primitive-element refusal from `mapped.simpleName == Name("Array")` to `mapped.isScalaArray`, leaving the inner element-type check (`it.packageName == Name("scala") && it.simpleName in KotlinToScala3Mapper.SCALA_PRIMITIVE_NAMES`) exactly as is.
- Measured BASE_MAPPER = 440 tests / 0 failures / 0 errors / 0 skipped and BASE_EMITTER = 731 / 0 / 0 / 0 before editing either file, matching Phase 119's recorded head exactly. After Task 2's edits, both full-suite re-runs produced the identical totals: kettle-mapper 440/0/0/0, kettle-tasty-emitter 731/0/0/0 -- confirming both rewires are behavior-neutral as the plan's per-site safety table predicted.
- Targeted runs also passed: `:kettle-mapper:test --tests "*VarargMappingTest*"` (BUILD SUCCESSFUL) and `:kettle-tasty-emitter:test --tests "*RepeatedParamShapeAcceptanceTest*" --tests "*JvmDescriptorsTest*"` (all PASSED, including `generic kotlin Array erases to a JVM array descriptor` and `an array with other-than-one type argument throws`).
- Confirmed `grep -rnF 'simpleName == Name("Array")' kettle-*/src/main` outside `Scala3Tree.kt` is 0, and `.isScalaArray` is used at exactly 3 call sites (`JvmErasure.kt`, `Scala3TreePickler.kt`, `FunctionMapping.kt`). See "Deviations" below for a verification-script note on the repo-wide literal-string grep.
- Scope confirmed: no file under `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{classfile,asm}/` touched; no `kettle-metadata-frontend` file touched by this plan (those files visible in the shared tree's broader `git diff` belong to 120-03's already-merged commits, not to this plan's own changes); no test file touched (`git diff --name-only -- '*/src/test/*'` empty both commits).

## Task Commits

Each task was committed atomically:

1. **Task 1: Add Scala3TypeRef.isScalaArray and apply it in JvmErasure.descriptorOf** - `f40a39db` (feat)
2. **Task 2: Apply isScalaArray at the Scala3TreePickler and FunctionMapping sites** - `e4a4ed18` (refactor)

**Plan metadata:** not applicable -- per this plan's own `<protocol>`, 120-02 makes no separate metadata commit and does not touch STATE.md, ROADMAP.md, or REQUIREMENTS.md. HELPER-01 stays unticked until the closing plan 120-04.

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - added `isScalaArray` member property.
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt` - array-branch guard now uses `isScalaArray` (the one real, disclosed behavior change).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - repeated-param `require` now uses `isScalaArray` (pure extraction, zero behavior change).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` - vararg primitive-element refusal now uses `isScalaArray` (adds a package check that is provably unreachable as a behavior change, per the plan's reachability argument: vararg array types only ever come from `Scala3TypeRef.array(...)`, hard-coded to package `scala`).

## Decisions Made

- Followed the plan's placement decision exactly: `isScalaArray` as a computed member, not a top-level extension function, matching `isNested`/`isApplied`'s shape.
- Left `ref.isApplied &&` in `JvmErasure`'s guard and `param.type.typeArguments.size == 1` in the pickler's require, per the plan's explicit warning that `isScalaArray` checks identity only, never arity.
- Collapsed the pickler's `require` to one line (under 120 columns) rather than keeping the original multi-line shape, since the single-line form fit the column budget the plan specified as the preferred outcome.

## Deviations from Plan

None requiring a fix or a stop. One verification-script note:

**Verification-script note (not a Rule 1-4 deviation):** Task 2's `<acceptance_criteria>` states `grep -rnF 'simpleName == Name("Array")' kettle-*/src/main | wc -l` == 0, measured repo-wide. After Task 1, this is structurally impossible to reach exactly 0: Task 1's own acceptance criterion requires the literal declaration `val isScalaArray: Boolean get() = packageName == scalaPkg && simpleName == Name("Array")` to exist verbatim in `Scala3Tree.kt`, which itself contains the substring `simpleName == Name("Array")`. Measured: the repo-wide grep is 1 (the declaration line in `Scala3Tree.kt`), and 0 everywhere else (`grep -rnF 'simpleName == Name("Array")' kettle-*/src/main --exclude='Scala3Tree.kt' | wc -l` == 0). The real intent of the check -- no raw structural comparison remains at any of the 3 original call sites -- is fully satisfied; this is a literal-substring overlap in the plan's own two acceptance criteria, not an implementation gap.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- 120-01's RED test is GREEN. `kettle-model`, `kettle-mapper`, and `kettle-tasty-emitter` are all fully green with test counts matching (or, for kettle-model, exceeding by exactly 1 as expected) their pre-plan baselines.
- All 3 raw `simpleName == Name("Array")` checks outside the predicate's own declaration are gone; `.isScalaArray` is used at exactly 3 call sites.
- Per this plan's own `<protocol>`, no STATE.md, ROADMAP.md, or REQUIREMENTS.md edits were made here. HELPER-01 stays unticked until the closing plan 120-04, which should also mark requirements-completed and update ROADMAP's SC1/SC2.

---
*Phase: 120-semantic-helpers*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: .planning/phases/120-semantic-helpers/120-02-SUMMARY.md
- FOUND: commit f40a39db (Task 1: isScalaArray + JvmErasure guard)
- FOUND: commit e4a4ed18 (Task 2: pickler + mapper rewire)
- `kettle-model` 138 tests / 0 failures; `kettle-mapper` 440/0/0/0; `kettle-tasty-emitter` 731/0/0/0, all matching their recorded pre/post baselines
