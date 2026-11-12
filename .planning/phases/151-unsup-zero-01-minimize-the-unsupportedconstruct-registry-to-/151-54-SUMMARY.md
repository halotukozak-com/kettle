---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 54
subsystem: mapper
tags: [nested-class, enum, object, data-object, companion-hosting]
requires: [19, 41, 53]
provides:
  - enums, static classes, interfaces and objects declared inside an object or data object derive and run
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ObjectNestedDeclarationsMappingTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-54-* (6 shapes, plugin and -jar twin)
requirements-completed: []
completed: 2026-11-12
---

# Phase 151 Plan 54: Declarations nested in an object Summary

`mapTopLevelClass` now hosts the nested classes, interfaces, enums and objects of an `object` / `data object` in that object (`Holder.Kind` is `Holder$Kind`), through the existing `mapHostedClass`, `hostNestedObjects` and `hostNestedEnums` with the object's own `Scala3TypeRef` as owner. Enums, classes and nested objects hosted under an already-hosted object are visited too (a new `withHostedDeclarations` shared by the top-level and hosted-object paths). No pickler, spec-builder or emitter change was needed: the plan 53 owner threading already handles an object owner.

## Per-cell final class

| Host | Shape | Final | Evidence |
|---|---|---|---|
| object | enum with properties | lifted (b) | `unsup151-54-enum-in-object` (+`-jar`): entries, plan 41 accessors, `values`, `valueOf`, exhaustive match |
| data object | enum | lifted (b) | `unsup151-54-enum-in-data-object` (+`-jar`) |
| object | static class and interface | lifted (b) | `unsup151-54-class-in-object` (+`-jar`): construct, call, interface implemented by a nested class |
| object | object in object | lifted (b) | mapper test (hosting shared with the class path) |
| class companion | enum | (c) measured | `unsup151-54-enum-in-companion` (+`-jar`): scalac `value Kind is not a member of object kettle.sample.Widget` |
| class companion | static class | (c) measured | `unsup151-54-class-in-companion` (+`-jar`): `type Row is not a member of object kettle.sample.Widget` |
| interface companion | enum | (c) measured | `unsup151-54-enum-in-interface-companion` (+`-jar`) |

Details and the Kotlin JVM names: `151-54-MEASUREMENTS.md`. `expected.check` of the lifted fixtures comes from a Kotlin-direct run (local kotlinc, a main calling the same expressions as `Use.scala`): `b1|first,second|1`, `ffast,sslow|1`, `42|id-x`.

## Companion cells: why (c) here, and the follow-up decision

Kotlin names a member of a companion `Widget$Companion$Kind`. Hosting it in the Scala companion object makes scalac look for `Widget$Kind` (`NoClassDefFoundError: kettle/sample/Widget$Row` for a class, a scalac `MatchError ... ThisType.cls` crash for an enum); this was tried on the real pipeline and reverted. Kettle models the Kotlin companion as a nested handle class plus a field-backed `val Companion`, so there is no Scala owner that is both the handle and a module whose flat name is `Widget$Companion`. Lifting needs a new mechanism (the handle as a generated module class, or a distinct `Widget.Companion.Kind` path), which this plan was told not to invent. Per RULES section 6 this is reported: the companion cells are class (b)-with-new-mechanism, not impossible; the orchestrator should decide on an additional lift plan before the lane closes. Until then the requirement stays PARTIAL and the silent skip stays (the three fixtures pin the current scalac output, they do not retire anything).

## TDD evidence

RED (worktree at dbeddcde): all 10 fixtures failed (`value Kind / type Tag / type Row is not a member of object ...`); `ObjectNestedDeclarationsMappingTest`: 4 of 5 failed (enum, data object enum, class owner, object in object), the no-nested control passed. GREEN: 6 lifted-cell fixtures pass, mapper test 6/6. RED and GREEN are one commit (single-commit instruction).

Fixtures run offline through `PluginDeriveFixtureFactoryTest` filtered to `unsup151-54-*` plus the plan 19, 21, 41, 46 and 53 fixtures (40 passed, 0 failed; controls unchanged).

## Parity (base worktree at dbeddcde)

| Module | Filter | Base | After | compare |
|---|---|---|---|---|
| kettle-mapper | full module | 539 tests, 0 fail | 545 tests, 0 fail | exit 0 (6 added in `ObjectNestedDeclarationsMappingTest`) |
| kettle-tasty-emitter | not run | no source change | no source change | n/a |

Tool: `143-tools/test-counts.py snapshot/compare`.

## Real-library evidence

CI-PENDING. Prediction only: enums, classes and objects nested in `object`s of exposed-core stop being silently missing; companion-nested ones do not move.

## Enum-entry audit

No UnsupportedConstruct entry raised or deleted. `git grep -nw NESTED_CLASS -- '*/src/main/*'` for closing plan 23: `kettle-model/.../UnsupportedFeature.kt:35` (entry), `:39` (KDoc reference of INNER_CLASS).

## What still fails after this lands

- Enums, classes and interfaces declared inside a class or interface companion object are still silently absent from the Scala surface (see above).
- Visibility variants (internal or private nested declarations of an object) follow the existing `isJvmPubliclyVisible` rule; not separately exercised.
- Depths beyond those exercised and generic hosts are not exercised.

## Deviations from Plan

- RED and GREEN in one commit; Task 1 measurement committed together with the code (single-commit instruction).
- `Scala3TreePickler.kt`, `EnumRuntimeBacking.kt` and `RuntimeBackingSpecBuilders.kt` unchanged: not needed.
- Companion cells delivered as measured (c) fixtures, not lifted; reported as a follow-up decision.

## Self-Check

Files, fixtures and logs listed above exist; the commit hash is in the hand-back.
