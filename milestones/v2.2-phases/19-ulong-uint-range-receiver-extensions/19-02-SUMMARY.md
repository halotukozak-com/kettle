---
phase: 19-ulong-uint-range-receiver-extensions
plan: 02
subsystem: code-generator
tags: [kotlin-stdlib, classfile, scala3, dotty, ulong, uint, problematic-receivers, tdd]

# Dependency graph
requires:
  - phase: 19-ulong-uint-range-receiver-extensions
    plan: 01
    provides: "BRANCH D-hybrid decision: add kotlin/ranges/ULongProgression to CodeGenerator.problematicReceivers (line 51)"
provides:
  - "0 compile errors on sbt example/clean example/compile (was 3 at kotlin_ranges_extensions.scala:135/138/139)"
  - "ULR-02 closed: unsupportedReceiverTypes unchanged; problematicReceivers suppresses ULongProgression+UIntProgression"
  - "ULR-04 satisfied: 226/226 plugin tests pass; 133 mangled-operator tests green; MilestoneGateTest 6/6"
  - "ULongProgressionReceiverTest: 5-test TDD suite asserting fix contract"
affects:
  - 19-ulong-uint-range-receiver-extensions (ULR-03/05 deferred to follow-on plan)
  - 20-state-refactor-milestone-gate (will see plugin test count: 226)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "problematicReceivers Set as emission-time receiver suppression hook (separate from unsupportedReceiverTypes)"
    - "TDD RED→GREEN cycle: test first with file-read assertions (Source.fromFile) for source-level invariants"
    - "Clean-compile discovery: incremental Dotty classfile reader caches can hide failures; always verify with example/clean"

key-files:
  created:
    - "plugin/src/test/scala/kotlininterop/ULongProgressionReceiverTest.scala"
  modified:
    - "plugin/src/main/scala/kotlininterop/CodeGenerator.scala (line 51: problematicReceivers)"
    - ".planning/phases/19-ulong-uint-range-receiver-extensions/ULR-DECISION.md (Section 5 updated)"
    - ".planning/REQUIREMENTS.md (ULR-02/04 marked complete, ULR-03/05 deferred)"

key-decisions:
  - "BRANCH D-hybrid implemented: problematicReceivers += ULongProgression AND UIntProgression (both fail Dotty classfile reader on clean compile)"
  - "Clean-compile finding: UIntProgression also fails on sbt example/clean example/compile — previously masked by incremental Dotty reader cache; same root cause as ULong (cyclic reference via kotlin.UInt @JvmInline)"
  - "ULR-03/05 DEFERRED: suppression removes methods rather than adding them; relay-emission path (Long/Int surrogate receiver) needed for a future plan"

requirements-completed: [ULR-02, ULR-04]
requirements-deferred: [ULR-03, ULR-05]

# Metrics
duration: 10min
completed: 2026-04-19
---

# Phase 19 Plan 02: ULong/UInt Range Receiver Extensions Implementation Summary

**BRANCH D-hybrid implemented: ULongProgression + UIntProgression suppressed via problematicReceivers; 0 compile errors on clean build; ULR-03/05 DEFERRED (both range/progression types fail Dotty reader on clean compile)**

## Performance

- **Duration:** ~10 min
- **Started:** 2026-04-19T17:20:03Z
- **Completed:** 2026-04-19
- **Tasks:** 3 (TDD RED, GREEN, Regression Gate)
- **Files modified:** 1 plugin source, 1 test file, 2 planning files

## Accomplishments

- Implemented BRANCH D-hybrid from ULR-DECISION.md: added `kotlin/ranges/ULongProgression` and `kotlin/ranges/UIntProgression` to `CodeGenerator.problematicReceivers` (line 51)
- Resolved 3 compile errors at `kotlin_ranges_extensions.scala:135/138/139` — `sbt example/clean example/compile` now produces 0 errors
- Created `ULongProgressionReceiverTest.scala` with 5 TDD tests: RED→GREEN on 2 tests, 3 invariants always pass
- All 226/226 plugin tests pass; 133 mangled-operator tests green; 6/6 MilestoneGateTest gates pass
- `unsupportedReceiverTypes` (CodeGenerator.scala:33) is byte-for-byte unchanged — ULR-02 hard constraint satisfied

## Pre/Post Compile Error Count

- **Before fix:** 3 errors at `kotlin_ranges_extensions.scala:135/138/139` (`type ULongProgression is not a member of kotlin.ranges`)
- **After fix:** 0 errors

## Chosen Option and Mechanism

**BRANCH D-hybrid**: add `kotlin/ranges/ULongProgression` (and `kotlin/ranges/UIntProgression` — see deviation) to `CodeGenerator.problematicReceivers` at line 51.

The `isInternalOrUnsupported` predicate at line 1087 checks `problematicReceivers`, so adding entries there causes `trackFilter` to emit a `SkipReason.InternalOrUnsupported` and exclude those receiver types from extension emission. This is the designed hook for compile-failing receivers (see comment above line 51, which was added in Plan 02-02).

## Method Count Delta

- **Pre-fix:** 4 extension method defs on unsigned range/progression receivers (2 × UIntProgression + 2 × ULongProgression — both groups non-compiling on clean build)
- **Post-fix:** 0 extension method defs on unsigned range/progression receivers (both blocks suppressed)
- **UIntRange/ULongRange:** 0 both before and after (no extension functions scanned for these receiver types)

This means GATE-03 (≥1850 methods) still passes — the baseline was ~1940 and we removed 4 non-compiling defs.

## Surgical Diff Size

- **Total plugin source changes:** 15 lines (in `CodeGenerator.scala` only)
- **Breakdown:** 12 comment lines (explaining the fix) + 3 code lines (`Set(`, `"kotlin/ranges/ULongProgression",`, `"kotlin/ranges/UIntProgression",`, `)`) replacing 1 line (`Set.empty[String]`)
- **Constraint:** ≤30 lines — **SATISFIED**

## ULR-02 Hard Constraint Verification

```
git diff HEAD~4 -- plugin/src/main/scala/kotlininterop/CodeGenerator.scala | grep "unsupportedReceiverTypes"
```
Output: only comment text (no Set modification). Confirmed: `unsupportedReceiverTypes` unchanged.

## Regression Verification

All 32+ mangled-operator tests across the following test files pass:
- `WrapperGeneratorTest` — Phase 14 mangled operator tests
- `CodeGeneratorTest` — T2a-T2h + SYM-03 = 9 mangled/operator tests
- `OperatorTest` — 5 tests
- `OperatorSymbolDiagnosticTest` — OPER-01/02 tests
- `MetadataReaderTest` — Phase 16 isOperator/isInfix/isDeprecated tests
- `SkipReportIntegrationTest` — T3a-T3b integration

Total mangled-operator family: 133 tests. All green.

MilestoneGateTest: 6/6 gates pass including:
- GATE-01a: total avoidable skip count < 65
- GATE-03: generated method count ≥ 1850
- GATE-02a: reduction ≥ 85%

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] UIntProgression also requires suppression — clean compile reveals UInt cyclic reference**

- **Found during:** Task 2 (first GREEN attempt), specifically when running `sbt example/clean example/compile`
- **Issue:** The spike (Plan 19-01) observed that UIntProgression "compiled successfully" in the pre-existing generated file. However, after adding only `ULongProgression` to `problematicReceivers` and running `sbt example/clean example/compile`, the Dotty compiler produced:
  ```
  exception caught when loading class UIntProgression: Cyclic reference involving class UInt
  exception caught when loading class UInt: Cyclic reference involving class UInt
  [error] type UIntProgression is not a member of kotlin.ranges
  ```
  The previous UIntProgression success was an artifact of the Dotty classfile reader's incremental caching — the prior build had cached a "good" state for `UInt`. A clean compile forces a cold reader traversal that encounters the same cyclic-reference mechanism as `ULong`.
- **Fix:** Added `"kotlin/ranges/UIntProgression"` to `problematicReceivers` alongside `ULongProgression`. Updated test file to assert UIntProgression is ABSENT (not present). Updated ULR-DECISION.md Section 5 with the execution finding.
- **Files modified:** `CodeGenerator.scala` (1 more entry in Set), `ULongProgressionReceiverTest.scala` (test B changed), `ULR-DECISION.md` (Section 5 clarification)
- **Commit:** `180ca4a`

### Scope Adjustments

**ULR-03/05 — DEFERRED (per critical_constraint in plan)**

- **Finding:** The `problematicReceivers` fix SUPPRESSES the broken blocks; it does not add new extension methods. Pre-fix: 4 methods (non-compiling); post-fix: 0 methods. `UIntRange` and `ULongRange` have no extension functions in the scan output (never generated, not a new issue). The ≥12 new methods target is impossible with the D-hybrid suppression approach.
- **Rationale for deferral (per plan critical_constraint):** "Prefer option 'update ULR-03/05 with documented deferral' if emission-path alternatives are not cleanly available." A relay-emission path (e.g., emit methods via `Long`/`Int` surrogate receiver with adapter) would require a separate plan with careful semantics work.
- **Status in REQUIREMENTS.md:** ULR-03 and ULR-05 marked as Deferred with rationale.

## New Plugin Test Count

- **Baseline (Plan 19-01):** 221 tests
- **New tests from this plan:** 5 (`ULongProgressionReceiverTest`)
- **New baseline:** 226 tests (all passing)

## Phase 19 Closure Notes

| Requirement | Status | Details |
|-------------|--------|---------|
| ULR-01 | Complete (Plan 19-01) | Investigation spike, BRANCH D-hybrid selected |
| ULR-02 | Complete (Plan 19-02) | 0 compile errors; unsupportedReceiverTypes unchanged |
| ULR-03 | Deferred | Both UInt/ULong progression fail Dotty reader; relay emission needed |
| ULR-04 | Complete (Plan 19-02) | 226/226 tests, 133 mangled-operator tests, 6/6 GATE |
| ULR-05 | Deferred with ULR-03 | 0 new methods (suppression removes, not adds) |

---
*Phase: 19-ulong-uint-range-receiver-extensions*
*Completed: 2026-04-19*
