---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 53
subsystem: mapper, emitter
tags: [nested-class, companion-hosting, object, data-object, owner-chain]
requires:
  - phase: 151
    provides: plan 46 hosted nested classes and enums, plan 45 pickler owner threading, plan 40 spec builders
provides:
  - object, data object and an object nested in an object declared inside a hosted nested class derive and run at any depth
affects: [151-23 closing plan]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedInNestedMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-53-*/ (10 folders, 5 shapes x plugin and -jar twin)
completed: 2026-11-12
---

# Phase 151 Plan 53: Objects inside hosted nested classes Summary

Finishes plan 46's NO-GO. `mapHostedClass` now calls `hostNestedObjects` at every nesting level, `hostNestedObjects` recurses into an object's own nested objects, and `RuntimeBackingSpecBuilders` threads the owner `Scala3TypeRef` of each object through both spec walks, so the module-class backing `Outer$Mid$Deep$` is generated. CI is unavailable (self-hosted runner offline): everything below was measured locally with the force36 init script, offline; CI-PENDING for the pinned-compiler confirmation of the 10 fixture folders.

## Per-shape final class

| Shape | Final | Evidence |
|---|---|---|
| object in a static nested class (`Outer.Mid.Deep`) | lifted (b) | `unsup151-53-object-in-nested` (+`-jar`); mapper test |
| deep chain `A.B.C` with an object and an enum | lifted (b) | `unsup151-53-object-in-deep-chain` (+`-jar`); mapper test |
| generic grandparent `G<T>.Mid` with an object | lifted (b) | `unsup151-53-object-in-generic-grandparent` (+`-jar`) |
| `data object` in a nested class | lifted (b) | `unsup151-53-data-object-in-nested` (+`-jar`); mapper test |
| object nested in an object inside a nested class | lifted (b) | `unsup151-53-object-in-object-in-nested` (+`-jar`); mapper test |

No shape needed a (c) proof: all five measured green.

## Prepared versus measured expected values

`expected.check` was regenerated from a Kotlin-direct run (local kotlinc, Host.kt plus a main calling the same expressions the Scala `Use.scala` calls): `deep|1`, `3|4|X,Y`, `3|5` (equal to the prepared values), plus `tok|6` and `1|2` for the two new shapes. No difference.

## What changed

- `NestedClassRouting.kt`: `mapHostedClass` hosts the nested objects via `hostNestedObjects` (the extracted helper) next to classes and enums. `hostNestedObjects` now also hosts each object's own nested objects (recursively, with the object's own `Scala3TypeRef` as owner, so every `jvmFacadeInternalName` is the `$`-joined chain).
- `RuntimeBackingSpecBuilders.kt`: `standaloneNestedModuleSpecsForFunction` and `nestedSpecsForFunction` became `DeepRecursiveFunction2<Scala3ObjectDef, Scala3TypeRef?, ...>`; the second argument is the owner of the object itself (`null` for a top-level object), and a new private `Scala3ObjectDef.ownRef(owner)` computes the object's own reference. A flat `Scala3TypeRef(pkg, name)` is no longer used for a nested object.
- Pickler: the owner threading into `nestedObjectMembersFunction` was already present on master (plan 45); the planned hunk was not re-applied. A new pickler test pins the owner chain.
- The prepared patch was not applied as a patch: its NestedClassRouting hunks were superseded by plans 45/46 on master (hand-applied the remaining two lines), the pickler hunk was already present.

## TDD evidence

RED (this worktree, mapper tests added first, log `p151-53-red.log`): 4 of the 8 `NestedInNestedMappingTest` cases failed (object, data object, deep chain, object in object: the hosted object missing from the companion); the plan 46 cases passed. Pickler test: control, passes on master already because plan 45 landed the pickler threading. Spec builders: no isolated RED run; the failure they prevent (`NoClassDefFoundError G$Mid$Deep$`) was measured in plan 46, and the fixtures exercise it at run time (a fixture only passes if the module class backing exists). RED and GREEN are one commit (invoking instructions).

GREEN: `NestedInNestedMappingTest` (8), `NestedClassMappingTest`, `InnerClassMappingTest`, `Scala3TreePicklerTest` (73 + new) green; 10 `unsup151-53-*` fixture folders pass through `PluginDeriveFixtureFactoryTest` (`p151-53-fx1.log`); controls: plan 19, 21, 45 and 46 fixtures, 39 tests, all PASSED (`p151-53-ctl.log`).

## Parity (base worktree at 548c9605, same commands both sides)

| Module | Filter | Base | After | compare |
|---|---|---|---|---|
| kettle-mapper | full module | 511 tests, 0 fail | 515 tests, 0 fail | exit 0 (4 added in `NestedInNestedMappingTest`) |
| kettle-tasty-emitter | `*Scala3TreePicklerTest*`, `*RuntimeBackingSpec*` | 200 tests, 0 fail | 201 tests, 0 fail | exit 0 (1 added in `Scala3TreePicklerTest`) |

Tool: `143-tools/test-counts.py snapshot/compare`.

## Real-library evidence

CI-PENDING. Prediction only: exposed-core nested objects under nested classes (`TableEngine`, `Dual`) stop being silently missing.

## Enum-entry audit

No UnsupportedConstruct entry raised or deleted (skipped objects raised no diagnostic). `git grep -nw NESTED_CLASS -- '*/src/main/*'` for closing plan 23:

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt:35` (the enum entry itself)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt:39` (KDoc reference of the INNER_CLASS entry)

## What still fails after this lands

- An object nested in an object is hosted only below a nested class (the hosted path); a top-level `object O { object I }` was not exercised or changed here (`mapObjectDef` for a top-level object still ignores nested declarations).
- A nested class or enum declared inside a hosted object is still not visited (only nested objects are recursed into).
- Depths beyond those exercised (three levels) and generic chains beyond the single-generic-grandparent fixture are not exercised.

## Deviations from Plan

- [Scope] The pickler hunk was already on master (plan 45); no pickler main change in this commit.
- [Scope] `hostNestedObjects` was extended to recurse into nested objects (the "object in object, lifted if green" clause); measured green.
- RED and GREEN in one commit; spec-builder RED not isolated (see TDD evidence).
- The pickler test is a control, not a RED.

## Self-Check

Files and fixture folders listed above exist; the commit hash is in the hand-back.
