---
phase: 11-foundation
plan: "04"
subsystem: codegen
tags: [scala, kotlin, operator-overloading, code-generation, type-parameters]

requires:
  - phase: 11-foundation-plan-01
    provides: ScalaBuiltinShadow filter and SkipReason infrastructure

provides:
  - componentN destructuring methods (component1, component2, component3) generate as Scala extension methods
  - hasOperatorName predicate narrowed to exclude componentN pattern
  - renderPackageFile correctly allows simple fns on parameterized receivers through raw-type guard

affects:
  - Phase 12 (boxing fixes): componentN now generates so boxing checks apply to them
  - Phase 14 (InlineClassMangledMethod): OperatorName residual count reduced
  - Phase 15 (gate verification): avoidable skip count reduced by component-related entries

tech-stack:
  added: []
  patterns:
    - "TDD red-green-green cycle for predicate narrowing"
    - "hasParameterizedReceiver guard: allow simpleFns through raw-type filter when receiver carries type args"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala

key-decisions:
  - "hasOperatorName predicate loses name.startsWith('component') clause — plain names like component1 don't match remaining get-/set-/$"
  - "renderPackageFile raw-type guard gets hasParameterizedReceiver exception — fns with receiver type args (e.g. Pair[A,B]) always pass through"
  - "Pre-existing example/compile failure (kotlin.String.Companion) confirmed unrelated to these changes"

patterns-established:
  - "Receiver parameterization check: simpleFns.exists(_.receiverType.arguments.nonEmpty) determines whether raw-type guard applies"

requirements-completed:
  - OPER-01
  - OPER-02

duration: 7min
completed: "2026-04-13"
---

# Phase 11 Plan 04: componentN OperatorName Narrowing Summary

**hasOperatorName predicate narrowed to exclude componentN, and raw-type render guard fixed to allow Pair[A,B].component1 through**

## Performance

- **Duration:** 7 min
- **Started:** 2026-04-13T15:20:00Z
- **Completed:** 2026-04-13T15:27:00Z
- **Tasks:** 1 (TDD: 2 commits)
- **Files modified:** 2

## Accomplishments

- Removed `name.startsWith("component")` from `hasOperatorName` — component1, component2, component3 now pass the OperatorName filter
- Fixed `renderPackageFile` raw-type guard to allow simple fns on parameterized receivers (Pair[A, B]) through — without this fix, component1 would pass the filter pipeline but silently produce no output
- All 132 plugin tests pass; 6 new tests added specifically covering OPER-01 and OPER-02 correctness
- `get-*`, `set-*`, and `$`-containing patterns still correctly caught by OperatorName

## Task Commits

1. **Task 1 (RED): add failing tests for componentN** - `27c1f4b` (test)
2. **Task 1 (GREEN): narrow hasOperatorName + fix raw-type render guard** - `57f926c` (feat)

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — removed `name.startsWith("component")` from `hasOperatorName`; added `hasParameterizedReceiver` exception to raw-type guard in `renderPackageFile`
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — 6 new tests: component1/component2 not skipped, get-/set-/dollar still skipped, static delegate body generated

## Decisions Made

- `hasParameterizedReceiver` exception in `renderPackageFile`: rather than overhauling the raw-type guard logic, a single `simpleFns.exists(_.receiverType.arguments.nonEmpty)` check lets methods with receiver type args through. This is correct because `buildExtensionBlock` already handles `receiverTpNames` extraction for these cases.
- Pre-existing `example/compile` failure (`kotlin.String.Companion not found`) confirmed out-of-scope — identical error present before these changes.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] renderPackageFile silently dropped Pair[A,B].component1**
- **Found during:** Task 1 (GREEN phase — tests still failing after hasOperatorName fix)
- **Issue:** `isRawScalaType("kotlin.Pair")` is true, so `filteredSimple = Nil` for all methods on Pair/Triple regardless of receiver parameterization. Methods like `component1` on `Pair[A, B]` survived the filter pipeline but produced empty output.
- **Fix:** Added `hasParameterizedReceiver` check — if any `simpleFns` have receiver type args, the raw-type guard is bypassed. `buildExtensionBlock` already handles these correctly via `receiverTpNames` extraction.
- **Files modified:** `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` (renderPackageFile, line 280)
- **Verification:** `componentN generates standard static delegate body` test passes; all 132 plugin tests pass
- **Committed in:** `57f926c` (feat commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - Bug)
**Impact on plan:** Fix essential for correctness — without it, the predicate change would have no observable effect on generated output.

## Issues Encountered

None beyond the auto-fixed rendering bug above.

## Next Phase Readiness

- OPER-01 and OPER-02 requirements satisfied
- Phase 11-foundation is now complete (all 4 plans: 11-01 ScalaBuiltinShadow, 11-02 DeprecatedOverload, 11-03 NullableReceiver, 11-04 componentN)
- OperatorName skip count reduced for component-related entries
- Residual OperatorName skips are true operator overloads (plus, minus, etc.) — inherent

---
*Phase: 11-foundation*
*Completed: 2026-04-13*
