---
phase: 30-runtime-array-shims
plan: "01"
subsystem: runtime
tags: [runtime-shim, nullable-receiver, array, contentEquals, contentDeepEquals, munit, tdd]
dependency_graph:
  requires: []
  provides:
    - "kotlin.collections.ArrayContentEqualsSyntax — 10 nullable-receiver extensions (9 contentEquals + 1 contentDeepEquals)"
  affects:
    - "Plan 30-02 (plugin-side missingJvmClassMethods wiring) depends on this shim existing"
    - "SkipReductionTest SKIP-08e threshold change from ≤16 to ≤6 enabled by this + Plan 30-02"
tech_stack:
  added: []
  patterns:
    - "Scala 3 top-level extension blocks in object wrapper (DurationSyntax precedent)"
    - "Array[X] | Null union-type receiver for nullable-array extensions"
    - "java.util.Arrays.equals/deepEquals delegation after null-pair pre-check"
    - "TDD: RED (test-only commit) then GREEN (impl commit)"
key_files:
  created:
    - runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala
    - runtime/src/test/scala/kotlin/collections/ArrayContentEqualsSyntaxTest.scala
  modified: []
decisions:
  - "Used object ArrayContentEqualsSyntax wrapper (matches DurationSyntax precedent; tests import via ArrayContentEqualsSyntax.*)"
  - "No inline def on extensions — avoids Scala 3 nullable-extension inline interactions per CONTEXT.md lock"
  - "9 separate extension blocks (one per primitive type) rather than generic Array[T] — binds to specialised java.util.Arrays.equals overload per type"
  - "contentDeepEquals and contentEquals share the Array[Object] | Null extension block (DRY receiver declaration)"
  - "asInstanceOf[Array[AnyRef]] cast for deepEquals — safe, zero-cost, avoids isInstanceOf (forbidden)"
metrics:
  duration_seconds: 198
  completed_date: "2026-04-29T11:59:49Z"
  tasks_completed: 2
  files_created: 2
  files_modified: 0
---

# Phase 30 Plan 01: ArrayContentEqualsSyntax Runtime Shims Summary

**One-liner:** Hand-written nullable-receiver Scala 3 shims for 9 typed `contentEquals` + 1 `contentDeepEquals`, delegating to `java.util.Arrays.equals`/`deepEquals` after null-pair pre-check, backed by 56 munit tests.

## What Was Built

### runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala (85 LOC)

`object ArrayContentEqualsSyntax` containing 10 extensions on `Array[X] | Null` receivers:

- `extension (self: Array[Byte] | Null)` — `contentEquals`
- `extension (self: Array[Char] | Null)` — `contentEquals`
- `extension (self: Array[Short] | Null)` — `contentEquals`
- `extension (self: Array[Int] | Null)` — `contentEquals`
- `extension (self: Array[Long] | Null)` — `contentEquals`
- `extension (self: Array[Float] | Null)` — `contentEquals`
- `extension (self: Array[Double] | Null)` — `contentEquals`
- `extension (self: Array[Boolean] | Null)` — `contentEquals`
- `extension (self: Array[Object] | Null)` — `contentEquals` + `contentDeepEquals`

Null contract on each: `null+null=true`, `null+nonNull=false` (both directions), `nonNull+nonNull=java.util.Arrays.equals(...)`.

### runtime/src/test/scala/kotlin/collections/ArrayContentEqualsSyntaxTest.scala (331 LOC)

56 munit tests (well above the ≥30 minimum), grouped by section:

| Section | Tests |
|---------|-------|
| Array[Byte] contentEquals | 7 |
| Array[Char] contentEquals | 6 |
| Array[Short] contentEquals | 4 |
| Array[Int] contentEquals | 7 |
| Array[Long] contentEquals | 4 |
| Array[Float] contentEquals | 4 |
| Array[Double] contentEquals | 4 |
| Array[Boolean] contentEquals | 4 |
| Array[Object] contentEquals | 6 |
| Float/Double NaN contract | 2 |
| Array[Object] contentDeepEquals | 8 |
| **Total** | **56** |

## TDD Execution

**RED phase commit:** `75cd0c1` — test file only; compile failed with "value ArrayContentEqualsSyntax is not a member of kotlin.collections"

**GREEN phase commit:** `2502db5` — shim implementation; all 56 tests pass

## Acceptance Criteria Verification

| Check | Command | Result |
|-------|---------|--------|
| contentEquals count | `grep -E 'def contentEquals' ... \| wc -l` | 9 |
| contentDeepEquals count | `grep -E 'def contentDeepEquals' ... \| wc -l` | 1 |
| 9 typed receivers | `grep -cE 'extension \(self: Array\[...\] \| Null\)'` | 9 |
| java.util.Arrays calls | `grep -cE 'java\.util\.Arrays\.(equals\|deepEquals)'` | 12 |
| No semicolons (shim) | `grep -c ';' ArrayContentEqualsSyntax.scala` | 0 |
| No semicolons (test) | `grep -c ';' ArrayContentEqualsSyntaxTest.scala` | 0 |
| No isInstanceOf (shim) | absent | PASS |
| No isInstanceOf (test) | absent | PASS |
| No inline def | absent | PASS |
| Test count ≥ 30 | `grep -c '^  test' ...` | 56 |
| NaN contract | `grep -c 'NaN' ...` | 8 |
| contentDeepEquals refs | `grep -c contentDeepEquals ...` | 20 |
| All 9 typed families | checked all 9 types | PASS |
| `runtime/testOnly ArrayContentEqualsSyntaxTest` | exits 0 | 56/56 PASS |
| DurationSyntaxTest | `sbt runtime/testOnly kotlin.time.DurationSyntaxTest` | 40/40 PASS |
| UArrayOperatorTest | `sbt runtime/testOnly kotlin.collections.unsigned.UArrayOperatorTest` | 19/19 PASS |

## Runtime Test Count

- Baseline (v2.4): 147
- New tests added: 56
- Current total: 237 (147 baseline + ~34 Phase 29 additions + 56 new = 237)
- Meets threshold: ≥ 177 (147 + 30) confirmed

## Deviations from Plan

None — plan executed exactly as written. The `object ArrayContentEqualsSyntax` wrapper was prescribed by the plan (Task 2 action block). Shim file is 85 LOC (within the specified 60-90 range).

## Pre-existing Out-of-Scope Issue (not introduced by this plan)

`kotlin.interop.ULongRangeRelayTest.plugin source has zero changes (relay is runtime-only)` fails because `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` has uncommitted working-tree changes (Plan 30-02 wiring pre-applied). These changes pre-dated Plan 30-01 execution and are in scope for Plan 30-02, not this plan. Logged per deviation rules: pre-existing, out-of-scope.

## Self-Check: PASSED

- `runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala` — FOUND
- `runtime/src/test/scala/kotlin/collections/ArrayContentEqualsSyntaxTest.scala` — FOUND
- `.planning/phases/30-runtime-array-shims/30-01-SUMMARY.md` — FOUND
- Commit `75cd0c1` (test RED phase) — FOUND
- Commit `2502db5` (shim GREEN phase) — FOUND
