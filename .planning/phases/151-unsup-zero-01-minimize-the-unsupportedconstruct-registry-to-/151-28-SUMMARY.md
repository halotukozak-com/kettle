---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 28
subsystem: compiler-plugin tests, evidence
tags: [value-class, vararg, kotlinc-rejection, evidence-only, unsupported-construct]
requires: [151-26, 151-16]
provides:
  - committed pinned-compiler proof that kotlinc rejects a vararg of a value class, with two controls
affects: [151-31]
key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassVarargKotlincRejectionTest.kt
completed: 2026-11-12
---

# Phase 151 Plan 28: Value-class vararg kotlinc rejection Summary

Verdict (a): `vararg ids: UserId` is rejected by kotlinc itself (`Prohibited vararg parameter type 'UserId'.`,
151-SPIKE-B section 1.3), so no Kotlin source can reach the mapper with such a parameter and there is nothing to lift.
The measurement now runs on the pinned compiler through `KettleCompilation` (kctfork 0.14.0, the default `test` task).

## What changed

New `ValueClassVarargKotlincRejectionTest` (3 tests, Kotest matchers):
1. `vararg ids: UserId` fails to compile and the messages contain `Prohibited vararg parameter type` and `UserId`.
2. Control: `ids: Array<UserId>` with the same value class compiles.
3. Control: `vararg ids: Int` compiles.

`pluginDeriveFixtures` has no mode that expects a kotlinc failure, so the in-process Kotlin test was used (as the plan
allowed). No production code changed (`src/main` diff of this commit is empty).

## RED / measurement evidence

- RED: the vararg assertion was temporarily flipped to `result.success shouldBe true`; the targeted run failed on exactly
  that assertion (`expected: ... but was: false`), then was reverted. Final run: `BUILD SUCCESSFUL`, 3 of 3 pass.
- The first runs also surfaced two test-authoring facts: the kotlinc message is capitalised (`Prohibited ...`), and a
  source in the default package makes the plugin's own IR extraction crash for ANY value-class parameter
  (`a type-parameter ref must have an empty package and a named type must have one; got packageName='null'`), so
  the fixtures use `package demo`. That crash is a separate, pre-existing plugin behaviour on default-package value
  classes; not touched here (see Deviations).

| Row | State |
|-----|-------|
| CI-confirm | CI-PENDING: the local targeted run on the pinned kctfork 0.14.0 line is green; no green CI run exists yet |

## Mapper guard

`FunctionMapping.kt` (`if (erased != null && vp.isVararg)` in the parameter mapping, around line 327) refuses with
`UnsupportedConstruct.VALUE_CLASS`, kind `function`, reason: "its vararg parameter '<name>' erases to a @JvmInline value
class underlying type; a value-class-erased repeated parameter is not yet representable". It is unreachable from both front ends:
kotlinc rejects the source, so neither the IR extraction nor the metadata frontend can observe such a descriptor. It is
left in place untouched as a defensive guard. No test under `kettle-*/src/test` pins that reason text (grep for the
reason text and for `erases to a @JvmInline` is empty; the plan's mention of a pinning test in `ValueClassMappingTest` did
not match). Closing plan 31's grep table decides between keeping VALUE_CLASS for the reachable shapes only and deleting
the dead guard, citing this proof once CI-confirm is resolved.

## Deviations from Plan

- [Rule 3 - test setup] Fixtures use `package demo` instead of the default package (see above). The plan's literal sources
  had no package; with the plugin attached, default-package value classes crash the plugin's extraction. Candidate
  engine gap for the plan 31 pool: "default-package value-class parameter crashes IR extraction" (not verified outside
  this harness, not fixed).
- The plan's mention of a `ValueClassMappingTest` vararg pinning test did not match anything; recorded above.

## "still fails after this lands"

Unchanged by this plan: bridges (29), generic value class (30), bare-T return and non-public constructor (31).
