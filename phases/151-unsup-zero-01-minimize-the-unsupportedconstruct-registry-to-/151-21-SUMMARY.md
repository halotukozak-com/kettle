---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 21
subsystem: mapper
tags: [inner-class, multi-level, companion-hosting, INNER_CLASS]
requires:
  - phase: 151
    provides: companion hosting of nested class, object and enum (plan 19), SPIKE-C inner verdicts
provides:
  - multi-level inner chains (Host.Mid.Leaf) and inner classes of a static nested class derive with no refusal
affects: [151-23 closing plan (INNER_CLASS retirement)]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/InnerClassMappingTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-21-inner-chain/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-21-inner-chain-jar/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-21-inner-in-static-nested/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-21-inner-in-static-nested-jar/
completed: 2026-11-12
---

# Phase 151 Plan 21: Inner class shapes lift Summary

Inner classes nested below another class now derive: a nested class's own inner classes are hosted in that nested class's companion, recursively, matching kotlinc's `Host$Mid$Leaf` and the scalac shape `object Host { class Mid; object Mid { class Leaf } }` measured in SPIKE-C.

## Per-shape final class (SPIKE-C verdicts)

| Shape | SPIKE-C | Final | Evidence |
|---|---|---|---|
| inner data class | (a) | (a) unreachable: kotlinc 2.4.0 rejects `inner` + `data` | SPIKE-C section 2; the mapper arm stays as a defensive refusal, no code added |
| inner class in `object` / companion / interface | (a) | (a) unreachable: kotlinc rejects; the mapper arm for an `object` owner is additionally never reached (object owners do not go through the nested-class routing) | SPIKE-C section 2 |
| multi-level inner `A.B.C` | (b) | lifted | fixtures `unsup151-21-inner-chain`, `-jar` |
| inner class of a static nested class (`A.B` static, `B.C` inner) | (b) by the same recursion, not named separately in SPIKE-C | lifted | fixtures `unsup151-21-inner-in-static-nested`, `-jar` |

No (b) verdict is left retained as (c).

## What changed

- `NestedClassRouting.kt`: new `mapHostedClass` maps a nested class plus the companion that hosts it (case-class companion and/or the companion carrying its own inner classes) and recurses into inner classes, so any depth works. The `inner.nested.any { it.isInner }` multi-level refusal branch is removed. `buildCompanionObjectDef` uses it for the outer's nested classes; the output for single-level shapes and case classes is unchanged. The pickler, runtime-backing walk and `Scala3ObjectDef` invariants already recurse through `nestedClasses`/`nestedObjects`, so no emitter change was needed.
- Remaining refusals in `innerRefusalReason` are untouched and keep the pinned label `[inner class; tracked as INNER-01]`.

## TDD evidence

RED (worktree at master 189744ef, before any main change; logs `p151-21-red-mapper.log`, `p151-21-red-fixtures.log`):
- mapper: `a multi-level inner chain is hosted level by level in nested companions` failed on `result.unsupported.shouldBeEmpty()` (the INNER_CLASS refusal); `an inner class of a static nested class is hosted in the nested class's companion` failed with `NoSuchElementException` (the inner class was silently dropped).
- fixtures: `inner-chain` failed with `a multi-level nested inner class (Outer.Middle.Inner) is not supported; only single-level is [inner class; tracked as INNER-01]`; the jar twin and both static-nested fixtures failed with `type Mid / Leaf is not a member of object kettle.sample.Host`.

GREEN: all four fixtures pass locally through `PluginDeriveFixtureFactoryTest` (log `p151-21-fixtures-green1.log`), including the run-time check of `expected.check`; mapper targeted tests green.

## Tests added or flipped

- Fixtures (plugin and derived-jar twins): `inner-chain` (`H:2:3`), `inner-in-static-nested` (`4:5`).
- Mapper: the multi-level refusal test was flipped to `a multi-level inner chain is hosted level by level in nested companions`; added `an inner class of a static nested class is hosted in the nested class's companion`. Controls kept: inner data class still refused, generic-outer promotion, sibling-survives, static-nested control.
- Negative-control fixture: not possible, every remaining INNER_CLASS refusal is unreachable from kotlinc input (inner data class, inner in object), so the controls are the existing mapper-level tests.

## Parity (measured)

| Module | Base 189744ef | After |
|---|---|---|
| kettle-mapper | 476 tests, 0 failures, 0 errors | 477 tests, 0 failures, 0 errors |

kettle-model is untouched (244 tests both sides; `InnerClassDeclTest` pins the label and is unchanged). Emitter and compiler-plugin have no source change.

## Real-library evidence

No real-library hits for the lifted shapes (0 measured in the census). Nothing CI-PENDING beyond the standard confirmation of the four new fixture folders on the pinned compiler in CI (RULES section 5).

## What still fails after this lands

- Inner data class and inner class inside an `object`/companion keep their INNER_CLASS refusal branches as defensive code; kotlinc cannot produce them, so they are unobservable.
- An `object` or `enum class` nested inside a hosted nested class is still not visited (unchanged from before; kotlinc forbids them inside an `inner` class, but a static nested class can hold them).
- A static nested class inside a static nested class is still not hosted (unchanged, outside this plan).
- Generic outer chains where only the grandparent is generic were not exercised (the existing promotion applies per level; no fixture).

## Deviations from Plan

- RED and GREEN are in a single commit (the invoking instructions require one commit); RED evidence is recorded above.
- Task 3's "negative control fixture" is replaced by mapper-level controls (see above).
- `kettle-model` `InnerClassDeclTest` needed no change.

## Self-Check

Files and fixture folders listed above exist; commit hash is in the hand-back.
