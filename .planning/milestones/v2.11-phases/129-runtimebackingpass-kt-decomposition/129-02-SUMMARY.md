---
phase: 129-runtimebackingpass-kt-decomposition
plan: 02
subsystem: testing
tags: [kotlin, refactoring, runtime-backing, bytecode, asm]

# Dependency graph
requires:
  - phase: 129-runtimebackingpass-kt-decomposition
    provides: "GREEN-first run() dispatch pins for all 12 branches, plus a 746-line per-testcase baseline (129-01)"
provides:
  - "RuntimeBackingPass.run() reduced from a 358-line, 10-level-deep (48-space-indent) dispatcher to an 84-line, 12-arm, dispatch-only `when` with each arm a 3-line `is RuntimeBackingSpec.<V> -> { apply<V>(spec, ...) }` call"
  - "12 named private apply<Variant> functions (applyCaseClass .. applyModuleFacade), each taking exactly the parameters its own body reads, declared after run() in branch order"
  - "Proof that every move is verbatim (arm_body_check.py --all and 12 independent verify_verbatim_move.py checks) and that full-module per-testcase behavior is byte-for-byte unchanged from the 129-01 baseline"
affects: [129-runtimebackingpass-kt-decomposition]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "extract_arm.py / arm_body_check.py pair: shared PARAMS/TYPES table drives both the mechanical extraction and its own proof, so the extraction and the check can never disagree on a signature"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt

key-decisions:
  - "Followed the plan's per-branch signature table exactly rather than a uniform signature: SuspendForward takes no backedFiles, ValueClass/ModuleFacade take no rootClassFile, and 5 arms (OperatorAliasRoot/DirectBoxBridgeRoot/CtorDefaultForward/ValueClassMemberBridgeRoot/ValueClassErasureBridge) take no rootDir, matching what each body actually reads."
  - "Used the plan's own extract_arm.py for all 12 moves rather than hand-editing, so every move is mechanically verbatim by construction and only needed independent proof, not independent authoring."

requirements-completed: []

# Metrics
duration: ~20min
completed: 2026-11-06
---

# Phase 129 Plan 02: RuntimeBackingPass.run() arm extraction Summary

**All 12 `when (spec)` arms of `RuntimeBackingPass.run()` moved verbatim into named private `apply<Variant>` functions; `run()` is now an 84-line, 12-arm dispatcher with max indent 28 (down from 48), and full-module per-testcase behavior is unchanged.**

## Performance

- **Duration:** ~20 min
- **Completed:** 2026-11-06T10:50Z
- **Tasks:** 3
- **Files modified:** 1 (`RuntimeBackingPass.kt`)

## PLAN_BASE

`7ec4b8fd` (the `docs(129-01)` SUMMARY commit). Confirmed `git diff --stat c7e81d79 7ec4b8fd -- '*/src/main/*'` is empty, so no `src/main` drift exists between the dry-run ref and this plan's own base.

## Commits

1. **Task 1: Extract CaseClass, PlainAccessors, DefaultForward, OperatorAliasRoot** - `cc2879d3` (refactor)
2. **Task 2: Extract DirectBoxBridgeRoot, CtorDefaultForward, EnumClass, SuspendForward** - `40920740` (refactor)
3. **Task 3: Extract ValueClass, ValueClassMemberBridgeRoot, ValueClassErasureBridge, ModuleFacade** - `a58697b3` (refactor)

All three touch only `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt`. `git log --format=%s 7ec4b8fd..HEAD | grep -c '^refactor(129-02)'` = 3. `git diff --name-only 7ec4b8fd HEAD -- '*/src/*'` prints exactly that one file.

## ARM-BODY-IDENTICAL proofs (arm_body_check.py, ref=7ec4b8fd)

```
ARM-BODY-IDENTICAL CaseClass lines=30
ARM-BODY-IDENTICAL PlainAccessors lines=19
ARM-BODY-IDENTICAL DefaultForward lines=27
ARM-BODY-IDENTICAL OperatorAliasRoot lines=17
ARM-BODY-IDENTICAL DirectBoxBridgeRoot lines=20
ARM-BODY-IDENTICAL CtorDefaultForward lines=20
ARM-BODY-IDENTICAL EnumClass lines=16
ARM-BODY-IDENTICAL SuspendForward lines=15
ARM-BODY-IDENTICAL ValueClass lines=29
ARM-BODY-IDENTICAL ValueClassMemberBridgeRoot lines=17
ARM-BODY-IDENTICAL ValueClassErasureBridge lines=19
ARM-BODY-IDENTICAL ModuleFacade lines=44
RUN-DISPATCH-ONLY arms=12 run_lines=84 max_indent=28
```

All 12 match the plan's predicted per-variant line counts exactly. `RUN-DISPATCH-ONLY` confirms `run()` holds no `BackingResult`, `RuntimeBacking.apply`/`verify`, `Files.write`/`readAllBytes`, `addPermittedSubclass`, `for (parent`, `for (forwarder` or `requireNotNull`, has exactly 12 dispatch arms, and the 12 `apply<Variant>` functions are declared after `run()` in branch order.

## VERBATIM proofs (skill's verify_verbatim_move.py, same ref)

```
CaseClass: VERBATIM 31 hits=1
PlainAccessors: VERBATIM 19 hits=1
DefaultForward: VERBATIM 28 hits=1
OperatorAliasRoot: VERBATIM 18 hits=1
DirectBoxBridgeRoot: VERBATIM 21 hits=1
CtorDefaultForward: VERBATIM 21 hits=1
EnumClass: VERBATIM 17 hits=1
SuspendForward: VERBATIM 16 hits=1
ValueClass: VERBATIM 30 hits=1
ValueClassMemberBridgeRoot: VERBATIM 18 hits=1
ValueClassErasureBridge: VERBATIM 20 hits=1
ModuleFacade: VERBATIM 39 hits=1
```

All 12 match the plan's predicted dry-run values exactly, each `hits=1`.

## Before/After metrics

| Metric | Before (`7ec4b8fd`) | After (HEAD) |
|---|---|---|
| File line count | 385 | 497 |
| Max indent (spaces) | 48 | 28 |
| `is RuntimeBackingSpec.` occurrences | 13 (12 arms + the `!is` guard) | 13 |

ktlint (`ktlint RuntimeBackingPass.kt \| grep -c 'standard:'`) = `0` after every task. No `^w: .*RuntimeBackingPass.kt` warning line in any task's test log.

## Full-module parity

`./gradlew :kettle-tasty-emitter:test --rerun --continue --console=plain` ended `BUILD SUCCESSFUL in 1m 42s`. `cases.py kettle-tasty-emitter | sort` produced a 746-line after-file, identical to `129-emitter-baseline.cases` (also 746 lines): `diff` between the two is **empty**. Every per-testcase PASS/FAIL/SKIP in the module is unchanged by this plan's extraction.

Per-task gates (`RuntimeBackingPassTest --rerun`) were green after every task: 16/16 PASSED, 0 FAILED, 0 warnings, each time. Task 2 additionally ran `ClassMemberSuspendRuntimeBackingTest --rerun`: 8/8 PASSED (matching the baseline's 8 `ClassMemberSuspendRuntimeBackingTest#` lines), confirming `applySuspendForward` kept its verify-loop shape with no `backedFiles` parameter (`awk '/private fun applySuspendForward\(/,/\) \{$/' RuntimeBackingPass.kt | grep -c backedFiles` = 0).

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` - `run()` reduced to a 12-arm dispatch-only `when`; 12 new `private fun apply<Variant>` members added after it in branch order, each a verbatim, line-for-line move of its former arm body (20-space indent removed).

## Decisions Made
- Followed the plan's per-branch parameter table literally rather than passing a uniform signature to every function: `applySuspendForward` has no `backedFiles`; `applyValueClass`/`applyModuleFacade` have no `rootClassFile`; `applyOperatorAliasRoot`/`applyDirectBoxBridgeRoot`/`applyCtorDefaultForward`/`applyValueClassMemberBridgeRoot`/`applyValueClassErasureBridge` have no `rootDir`. An unused parameter would have been dead indirection.
- Used `extract_arm.py` for all 12 moves (never hand-edited), so each move is mechanically verbatim by construction; the task's own work was verification (reading the extracted function bodies, running the proof scripts, running the test gates), not authoring the moves.

## Deviations from Plan

None - plan executed exactly as written. All three tasks' acceptance criteria were met on the first attempt, with no auto-fixes needed.

## Issues Encountered

One incidental observation, not an issue: running `ClassMemberSuspendRuntimeBackingTest` with a different `--tests` filter right after `RuntimeBackingPassTest` caused Gradle to clean `RuntimeBackingPassTest`'s own JUnit XML from `build/test-results/test/` (a different filter is a different task execution). The XML for `RuntimeBackingPassTest` was unavailable for a direct `grep` after that point in Task 2, but its console log (`129-02-t2-test.log`) already recorded all 16 testcases as `PASSED` with 0 `FAILED`, which was used as the proof instead. This did not affect any gate: both test classes were run with `--rerun` and both showed clean passes in their own console output.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

All 12 `RuntimeBackingPass.run()` branches now live in their own named functions, `run()` is a pure dispatcher, and the file is ktlint-clean with max indent 28. Full per-testcase parity with the pre-extraction baseline is proven. ROADMAP Phase 129 criteria 1 and 2 hold on committed HEAD (`a58697b3`). Criterion 3 (the downstream closure gate) and all `.planning/STATE.md` / `.planning/REQUIREMENTS.md` / `.planning/ROADMAP.md` bookkeeping are explicitly left to Plan 03, per this plan's own conventions.

---
*Phase: 129-runtimebackingpass-kt-decomposition*
*Completed: 2026-11-06*

## Self-Check: PASSED

- Commits `cc2879d3`, `40920740`, `a58697b3` all found in `git log --oneline --all`.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` found on disk, with exactly 12 `private fun apply...` members.
