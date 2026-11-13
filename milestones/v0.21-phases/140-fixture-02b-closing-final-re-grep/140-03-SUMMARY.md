---
phase: 140-fixture-02b-closing-final-re-grep
plan: 03
subsystem: testing
tags: [plugin-derive-fixtures, fixture-02b, unsigned, property-accessors]
requires:
  - phase: 139-fixture-02b-bulk-migration-wave
    provides: 139-AFTER-plugin.cases parity baseline, runner keys
provides:
  - 11 folder fixtures replacing 11 string-embedded ScalaOracle.compile tests
affects: [140-10]
key-files:
  created: [kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{propbacking,nestedprop,unsignedarith,unsignedprim}-*]
  modified: [kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedPlainClassPropertyAcceptanceTest.kt]
metrics:
  completed: 2026-11-10
---

# Phase 140 Plan 03: PropertyAndAccessor / NestedPlainClassProperty / UnsignedArithmetic / UnsignedPrimitive migration

Eleven folder fixtures (W, W+S, scoped S emit checks restored) replace the four classes' compile sites; three classes are deleted, `NestedPlainClassPropertyAcceptanceTest` keeps only its ClassReader accessor test (no compile site).

## Mapping

| old class#name | folder | expect |
|---|---|---|
| PropertyAndAccessorRuntimeBackingAcceptanceTest#FIDELITY-10 | propbacking-fidelity-10-a-top-level-val-property-is | success |
| ...#FIDELITY-09 | propbacking-fidelity-09-a-data-class-companion-s-own-method (W+S, runtimeBackingSkipScope=origin) | success |
| ...#FIDELITY-11 | propbacking-fidelity-11-a-plain-class-s-own-constructor | success |
| NestedPlainClassPropertyAcceptanceTest#a nested plain class's constructor val... | nestedprop-a-nested-plain-class-s-constructor-val-var-and | success |
| NestedPlainClassPropertyAcceptanceTest#the patched Outer Inner class file... | stays Kotlin (no compile site) | - |
| UnsignedArithmeticAcceptanceTest#boundary comparison... | unsignedarith-boundary-comparison-division-and-remainder (W+S) | success |
| ...#a Scala consumer's own direct comparison... | unsignedarith-a-scala-consumer-s-own-direct-comparison-of-two | success |
| ...#a nullable-position UInt... | unsignedarith-a-nullable-position-uint-is-boxed-not-erased-so (W+S) | success |
| UnsignedPrimitiveAcceptanceTest#UInt/ULong/UByte/UShort round trips | unsignedprim-a-{uint,ulong,ubyte,ushort}-param-and-return-round-trips-through[-the] (W+S) | success |

## Counts

Rows migrated 11, stays-derive-only 1, residue 0. Folders created 11. FAIL->PASS 0. Factory cases added 11. Factory class 272/272 green, NestedPlainClassPropertyAcceptanceTest 1/1. Checker: `MANIFEST CHECK OK rows=12 waivers=0`. Parity: `removed=11 added=11 fail_to_pass=0 unexplained=0`.

## Deviations / disclosures

- Multi-invocation originals (UnsignedArithmetic shape1 11 calls, shape2 3 calls, shape2b 2 calls) became one folder each (matching the manifest) with a single `run` entry point that joins the original results with commas; `expected.check` carries every original literal (e.g. `false,1,1073741824,9,-2147483648,-1,false,1,4611686018427387904,false,false`; `-2147483648,1,true`; `2147483648,1`). Failure localisation is coarser than the per-call asserts; no assertion was dropped. The naive-signed WRONG case still pins `directLess == true`.
- NestedPlainClass row 1 disposition changed split -> migrate (DISPOSITION note): the checker requires a same-named Kotlin test for split, and the accessor inspection is its own row.
- expected.check values were written from the original literals (not PLACEHOLDER-first); the real runs matched them, so no literal mismatch exists.
- `Outer$Inner`-style Scala consumers use braces; extra stdlib classpath entry in originals is supplied by the runner.
- Original `scalaOptions` were an explicit `-Werror` everywhere, equal to the runner default, so no `scalaOptions` key.
- No dual-outcome tests; no waivers; no runner-key gaps; no residue (nothing for the exception list).
- skipKotlinLines: none (no ledger kt19..kt24 names these classes).
- Foreign dirty files in the main tree at start: none (`git status` clean).
- Commands: `bash run-140-03.sh` (factory + Nested class, `--rerun`) 9m38s; manifest_check/cases.py/parity_diff.py as in the plan, seconds.

## Commits

f2ec99e7 (Property/Nested), f2dadf92 (Unsigned x2), plus docs commit for this SUMMARY and the manifest.

## Self-Check: PASSED
