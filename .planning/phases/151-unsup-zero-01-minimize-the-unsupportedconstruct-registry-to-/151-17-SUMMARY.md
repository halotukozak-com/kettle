---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 17
subsystem: mapper
tags: [enum, OTHER, unsupported-construct]
requires: [151-12]
provides:
  - empty `enum class` derives (no refusal)
  - enum entry body no longer reports a loss warning
affects: [151-20]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnumMappingTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-17-*/
requirements-completed: []
---

# Phase 151 Plan 17: Empty enum and enum entry body Summary

Removing the two `OTHER` raise sites in `mapEnumClass` is the whole change: an entry-less Kotlin enum derives through the unchanged enum synthesis and backing, and an entry body no longer reports a loss.

## What changed

- `CompanionSynthesis.kt`: dropped the "has no entries" abort and the per-entry body refusal. No other mapper, emitter or backing change was needed.
- Mechanism for the empty enum: the existing enum root plus companion with zero `@Child` annotations and zero cases is accepted as-is by the pipeline (the E145 rule is a Scala source parser rule and does not apply to emitted TASTy). `values` on the companion is a zero-length array through the existing enum backing, `valueOf` delegates to the real class. No backing-only fallback and no retained (c) shape.
- Entry body: members declared only in an entry body are unreachable from Scala without reflection and overrides dispatch through the real class (measured in the spike), so the diagnostic reported an unobservable loss.

## Tests added

- `EnumMappingTest`: two pinned refusal tests flipped (zero entries maps to one unit with no cases and no diagnostic; entry body maps to one case with no diagnostic).
- Fixtures `unsup151-17-empty-enum` (+ `-jar`), `unsup151-17-enum-entry-body` (+ `-jar`), negative control `unsup151-17-control-enum-reified-member` (a reified member of an enum that also has a body entry still refuses on its own, exactly one warning, the entry adds none).

## RED evidence

- Mapper: both flipped tests failed (`FAILED` for the zero-entries and entry-body tests in `p151-17-red-mapper.log`).
- Fixtures (`p151-17-fixtures-red.log`): `unsup151-17-empty-enum` failed with `enum class kettle.sample.Empty: has no entries`; `unsup151-17-enum-entry-body` failed with `expected no Kettle warnings; got ... its anonymous-class body is dropped`; the control failed with 2 warnings instead of 1 (the reified one plus the entry-body one). The two `-jar` twins passed on RED: in derived-jar mode the refused shape is left to scalac reading the Kotlin class file as a Java class, so these twins only confirm the consumer still works after the lift (warnings cannot be asserted in that mode).

## GREEN and parity

- Targeted: `EnumMappingTest` 9/9 pass; the five `unsup151-17-*` fixtures pass (only these folders were run locally, `p151-17-fixtures-green.log`).
- Parity of the one module whose tests changed: `kettle-mapper` base 471 tests / 0 failures, after 471 tests / 0 failures (measured in a base worktree at 55df2f7d).

## What still fails after this lands

The remaining `OTHER` shapes: primitive vararg and value-class vararg (plans 16 and 18). The `OTHER` constant stays registered until closing plan 20. The model field `KEnumEntry.hasBodyOverride` is still populated by both front ends but no longer read by the mapper.

## CI-PENDING

Empty-enum `values()` and the `Mode$A` entry-body class shape were measured on local kotlinc 2.0.21; the fixtures assert them on the pinned compiler and need a green CI run. No real-library hit counts (0 measured).

## Deviations from Plan

None in code. Process: the Task 1 RED commit and the Task 2 GREEN commit could not be made as separate commits (see hand-back); contents are ready in the worktree.
