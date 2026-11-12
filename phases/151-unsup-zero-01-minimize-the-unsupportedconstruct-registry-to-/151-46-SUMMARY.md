---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 46
subsystem: mapper
tags: [nested-class, companion-hosting, enum, partial]
requires:
  - phase: 151
    provides: recursive hosting of inner classes (plan 21), nested object/enum hosting (plan 19)
provides:
  - enum classes and static nested classes inside a static nested class derive at any depth
affects: [151-45, follow-up plan for nested objects inside hosted nested classes]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedInNestedMappingTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-46-enum-in-nested/ (and -jar)
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-46-static-in-nested/ (and -jar)
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-46-deep-chain/ (and -jar)
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-46-generic-grandparent/ (and -jar)
completed: 2026-11-12
---

# Phase 151 Plan 46: Nested shapes inside hosted nested classes (PARTIAL, objects blocked)

`mapHostedClass` now hosts every nested class, interface and enum of a hosted nested class in that class's companion, recursively, so `Outer.Mid.Leaf`, `Outer.Mid.Kind` and `A.B.C.E` appear at the Kotlin depth. The `object` half is NOT lifted: it hit a file lock (below) and is reported as a NO-GO for this plan.

## Per-shape final class

| Shape | Final | Evidence |
|---|---|---|
| static nested class inside a static nested class | lifted (b) | fixtures `unsup151-46-static-in-nested`, `-jar`; mapper test |
| enum class inside a static nested class | lifted (b) | fixtures `unsup151-46-enum-in-nested`, `-jar`; mapper test |
| three-level chain `A.B.C.E` mixing classes and an enum | lifted (b) | fixtures `unsup151-46-deep-chain`, `-jar` |
| generic grandparent (`G<T>.Mid.Leaf`, `G<T>.Mid.Kind`) | lifted (b) | fixtures `unsup151-46-generic-grandparent`, `-jar` |
| object inside a static nested class (also inside a deeper chain) | (b), NOT lifted here: needs an edit in a file locked to plan 40 | measurement below |

## What changed

- `NestedClassRouting.kt`: `mapHostedClass` visits all nested classes (not only `inner` ones) and enums. The object and enum hosting of `buildCompanionObjectDef` is extracted into `hostNestedObjects` / `hostNestedEnums`, shared by the top-level and hosted paths; top-level output is unchanged. `hostNestedObjects` is not yet called from `mapHostedClass`.

## TDD evidence

RED (worktree at master c2d68ab3, mapper only): all 4 `NestedInNestedMappingTest` tests that exercise hosting failed with `NoSuchElementException` (`Mid` had no companion, the nested declaration was silently skipped); the no-nested control passed. Log `p151-46-red.log`. RED and GREEN are one commit (invoking instructions).

GREEN: `NestedInNestedMappingTest` (4), `NestedClassMappingTest`, `InnerClassMappingTest` green; the 8 `unsup151-46-*` fixtures (plugin and derived-jar twins) pass locally through `PluginDeriveFixtureFactoryTest` including the run-time `expected.check` (logs `p151-46-fixtures-final2.log`); plan 19 and 21 fixtures (13 folders) still pass (`p151-46-ctl.log`). `expected.check` values are hand-derived from the Kotlin semantics (not a separate Kotlin-direct run); the fixture runner compares them against the JVM run of the derived output and passes.

## NO-GO: nested object inside a hosted nested class

Measured with the full object hosting applied (patch kept at `scratchpad/p151-46-full-with-objects.patch`, fixtures at `scratchpad/p151-46-objects-aside/`):

1. scalac crashed (`MatchError: val <none> ... ThisType.cls`) because `Scala3TreePickler.nestedObjectMembersFunction` computes the owner of a standalone nested object as `Scala3TypeRef(obj.packageName, obj.simpleName)`, ignoring that `obj` is itself nested (`Outer.Mid`, not `pkg.Mid`). Fix (3 lines, tested): thread the owning `Scala3TypeRef` of `obj` into that function. `Scala3TreePickler.kt` is not locked and was fixed in the experiment, then reverted from the commit because it is useless without step 2.
2. With step 1 applied scalac accepts the output but the run fails with `NoClassDefFoundError: kettle/sample/G$Mid$Deep$`: `RuntimeBackingSpecBuilders.standaloneNestedModuleSpecsForFunction` and `nestedSpecsForFunction` derive the owner as `Scala3TypeRef(objectDef.packageName, objectDef.simpleName)` too, so the module class `Outer$Mid$Deep$` backing is not generated. Fix: pass the object's own `Scala3TypeRef` through both recursive functions (`DeepRecursiveFunction2`). `RuntimeBackingSpecBuilders.kt` is in plan 40's `files_modified` (same wave), so per the lock rule it was not edited and no object hosting is shipped (hosting without backing would turn a compile error into a runtime `NoClassDefFoundError`).

Required follow-up plan (RULES section 6, a (b) must not be left as (c)): after plan 40 lands, apply the pickler owner threading plus the `RuntimeBackingSpecBuilders` owner threading, call `hostNestedObjects` from `mapHostedClass`, and add fixtures `object-in-nested`, plus an object in the deep chain and in the generic grandparent shape (all prepared in the aside folder with measured expected values `deep|1`, `3|4|X,Y`, `3|5`).

## Parity

`:kettle-mapper:test` full module after: 494 tests, 0 failures, 0 errors; the only added class is `NestedInNestedMappingTest` (4 tests). Base-side count not re-measured separately (no other mapper source changed in this commit).

## Real-library evidence

CI-PENDING: fixture folders above on the pinned compiler (RULES section 5). Prediction only: exposed-core nested enum members under nested classes stop being missing; nested objects under nested classes (`TableEngine`, `Dual`) do NOT move until the follow-up lands.

## Enum-entry audit

The skipped shapes raised no diagnostic and this plan adds none: no UnsupportedConstruct entry is raised or deleted. Checked with `git grep -nw NESTED_CLASS -- '*/src/main/*'`.

## What still fails after this lands

- An `object` (or `data object`) declared inside a hosted nested class is still silently skipped (see NO-GO).
- An object nested inside an `object` is not visited by `mapObjectDef` (unchanged, not exercised).
- Depths beyond three and generic chains beyond the single-generic-grandparent fixture are not exercised.

## Deviations from Plan

- [Rule 4 / file lock] The object lift was not delivered: it needs `RuntimeBackingSpecBuilders.kt`, locked to plan 40. Reported instead of forced.
- RED and GREEN are one commit.
- `Scala3TreePickler.kt` was not changed in the shipped commit.

## Self-Check

Files and fixture folders listed above exist; the commit hash is in the hand-back.
