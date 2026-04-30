---
phase: 18-arrow-nel-nset-wrapper-fix
plan: 02
subsystem: generator
tags: [wrapper-generator, arrow, nel, nset, generics, type-params, regression-guard]

requires:
  - phase: 18-arrow-nel-nset-wrapper-fix
    plan: 01
    provides: TypeMapper.classNameMap ListIterator entries — prerequisite for NEL wrapper compilation

provides:
  - 7 new WrapperGeneratorTest tests covering NEL/NSet opaque wrapper generics
  - Confirmed correctness of referencesTypeParam recursion (nested type args already handled)
  - Confirmed WrapperCompileFailed root cause was TypeMapper (Plan 18-01), not usesTypeParam
  - Result[T] regression guard (NEL-E) and negative guards (NEL-F, NEL-G)

affects:
  - WrapperGenerator.scala (scalafmt formatting only — zero behavioral change)
  - MilestoneGateTest still passes 6/6 with the same thresholds

tech-stack:
  added: []
  patterns:
    - "TDD investigation test: tests went GREEN immediately, confirming pre-existing code correctness"
    - "referencesTypeParam recursion via t.arguments.flatMap(_.argType) handles arbitrary nesting depth"

key-files:
  created: []
  modified:
    - plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala (scalafmt only)

key-decisions:
  - "No WrapperGenerator behavioral change needed — referencesTypeParam was already correct; all 7 tests GREEN on first run"
  - "Root cause of WrapperCompileFailed NEL/NSet was ListIterator TypeMapper gap (Plan 18-01), not usesTypeParam"
  - "scalafmt applied to 6 pre-existing unformatted plugin source files as part of pre-commit lint step"

patterns-established:
  - "Confirming correctness via TDD: tests passing immediately is valid signal, not a mistake"

requirements-completed: [NEL-02, NEL-03, NEL-04, NEL-05, NEL-06]

duration: 7min
completed: 2026-04-19
---

# Phase 18 Plan 02: usesTypeParam Investigation + NEL/NSet Wrapper Tests Summary

**Investigation confirmed referencesTypeParam recursion was already correct; 7 NEL/NSet tests added as confirmation + regression guards, all GREEN on first run**

## Performance

- **Duration:** 7 min
- **Started:** 2026-04-19T16:48:32Z
- **Completed:** 2026-04-19T16:56:00Z
- **Tasks:** 1 (Task 1 committed; Task 2 = no change needed)
- **Files modified:** 2

## Accomplishments

- Wrote 7 new WrapperGeneratorTest tests (NEL-A through NEL-G) covering:
  - NEL/NSet opaque wrapper compilation via CompileTestHarness
  - Type-param threading for direct E-return (`get-impl`) and nested `List<E>` return (`toList-impl`)
  - Realistic 3-proxy NEL fixture (NEL-D)
  - Result[T] regression guard (NEL-E)
  - Duration non-generic negative guard (NEL-F)
  - NEL Int-return negative guard (NEL-G)
- Investigation complete: `referencesTypeParam` already recurses through `t.arguments.flatMap(_.argType)` and correctly detects E-usage at any nesting depth
- All 7 tests passed GREEN immediately — no WrapperGenerator behavioral change needed
- Applied scalafmt to 6 pre-existing unformatted plugin source files (lint compliance)

## Task Commits

1. **Task 1: Add NEL/NSet tests + investigation** - `5a85aa9` (test)
   - Task 2 = no-op (no WrapperGenerator fix needed)

## RED/GREEN Investigation Log

Captured in `/tmp/18-02-red.log`. Key finding:

```
Passed: Total 25, Failed 0, Errors 0, Passed 25
```

All 7 new tests passed immediately — no RED phase. This is Pattern C (not anticipated by the plan):
- Pattern A was: "compile harness fails even though grep passes" — NOT observed
- Pattern B was: "nested-arg recursion misses E" — NOT observed
- **Pattern C**: "All tests GREEN immediately — the code was already correct, the root cause was entirely in TypeMapper (Plan 18-01)"

## The Exact Fix (or Absence Thereof)

`WrapperGenerator.scala` was NOT changed behaviorally. The `referencesTypeParam` function at lines 558-559:

```scala
def referencesTypeParam(t: kotlininterop.KotlinType): Boolean =
  t.className.startsWith("__TP__") || t.arguments.flatMap(_.argType).exists(referencesTypeParam)
```

...already correctly recurses into `t.arguments.flatMap(_.argType)` to detect E-usage through nested `kotlin/collections/List<E>` arguments. The `usesTypeParam` computation at line 560-561 was also correct.

The root cause of `WrapperCompileFailed` for NEL/NSet was the missing `ListIterator`/`MutableListIterator` TypeMapper entries (Plan 18-01). Once those were added, the NEL/NSet wrappers compile correctly via Pass 1, and the `referencesTypeParam` recursion correctly threads `[E]` into all proxy methods that reference `E`.

**git diff for WrapperGenerator.scala**: scalafmt formatting only (line splits in Set literal, no behavioral change). `grep -c "^+"` on the behavioral diff = 0.

## NEL/NSet Test Results (All GREEN)

| Test | Description | Result |
|------|-------------|--------|
| NEL-A | NonEmptyList with get-impl (direct E return) compiles | GREEN |
| NEL-B | NonEmptyList toList-impl (nested List<E> return) gets [E] | GREEN |
| NEL-C | NonEmptySet with head-impl compiles | GREEN |
| NEL-D | 3-proxy fixture: get-impl, toList-impl, contains-impl all get [E] | GREEN |
| NEL-E | Result[T] regression guard (harness GREEN, apply[T], extension[T]) | GREEN |
| NEL-F | Duration non-generic proxy — NO [T] (negative guard) | GREEN |
| NEL-G | NEL size-impl (Int return) — NO [E] (negative guard) | GREEN |

## Plugin Test Count

| Suite | Before | After |
|-------|--------|-------|
| WrapperGeneratorTest | 18 | 25 |
| Full plugin/test | 208 | 215 |
| MilestoneGateTest | 6 | 6 |

## InlineClassMangledMethod Avoidable Skip Count

MilestoneGateTest GATE-01b passes with `InlineClassMangledMethod < 15` tolerance. The ~11 arrow-core InlineClassMangledMethod skips were pre-existing in the 4-jar pipeline scope and are NOT addressed by this plan (they relate to mangled operator methods on NEL/NSet, a different issue from wrapper compilation). The fact that GATE-01b still passes confirms no regression.

The `WrapperCompileFailed` count for NEL/NSet is now 0 (confirmed by all NEL wrapper tests passing CompileTestHarness.validate with `failures == Nil`).

## example/compile Baseline

Both before and after: 3 errors, all ULongProgression — Phase 19 scope.

```
[error] type ULongProgression is not a member of kotlin.ranges  (x3)
```

Zero NEW errors introduced.

## Requirement Traceability

| Req | How Satisfied |
|-----|---------------|
| NEL-02 | Test NEL-A: `content.contains("\`get-impl\`[E]")` passes GREEN. Test NEL-B: `content.contains("\`toList-impl\`[E]")` passes GREEN. |
| NEL-03 | Test NEL-A: `harness.failures == Nil` for `arrow/core/NonEmptyList` wrapper with proxy. |
| NEL-04 | Test NEL-C: `harness.failures == Nil` for `arrow/core/NonEmptySet` wrapper with proxy. |
| NEL-05 | Test NEL-D: 3 proxy methods (get-impl, toList-impl, contains-impl) all get `[E]` declarations. All 3 compile. |
| NEL-06 | Test NEL-E: `harness.failures == Nil` for `kotlin/Result` wrapper (regression guard). Existing Tests 8, 10, 11, 12 unchanged. example/compile: no new errors beyond known ULR-02 baseline. |

## Deviations from Plan

### Pattern C: No WrapperGenerator Fix Needed

**Found during:** Task 1 (test execution / investigation)
**Expected:** Tests NEL-A, NEL-B, NEL-C, NEL-D to fail RED, revealing root cause in `referencesTypeParam`
**Actual:** All 7 tests passed GREEN immediately
**Reason:** The `referencesTypeParam` recursion in WrapperGenerator was already correct. The sole root cause of NEL/NSet `WrapperCompileFailed` was the missing TypeMapper entries (Plan 18-01, now fixed). After Plan 18-01's `ListIterator`/`MutableListIterator` entries, the NEL wrapper compiles without errors, and `usesTypeParam` correctly threads `[E]` into all proxy methods referencing `E`.
**Impact:** Task 2 (surgical fix) was a no-op. Plan executed in 1 effective commit instead of 2.
**Scope boundary preserved:** No unrelated changes made. scalafmt applied to 6 pre-existing unformatted files as required by lint rule.

## Self-Check

Files exist:
- `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — verified (215 tests pass)
- No new main source files created

Commits exist:
- `5a85aa9` — verified via `git log --oneline -1`

## Self-Check: PASSED
