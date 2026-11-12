---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 30
subsystem: mapper
tags: [value-class, generic, unsupported-construct]
requires: [151-29, 151-28]
provides:
  - a generic @JvmInline value class derives an abstract generic class with a generic companion apply; construction, unwrapping and use as a type argument run
affects: [151-31]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/PlatformTypeAliasMappingTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-30-generic/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-30-generic-jar/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-30-control-alias-to-generic-value-class/
completed: 2026-11-12
---

# Phase 151 Plan 30: Generic value class (partial lift) Summary

Verdict: PARTIALLY LIFTED, a (b) remainder is open and needs an additional lift plan (151-RULES section 6).

## What changed

- `ClassDefMapping.validateValueClassShape` is gone: a generic value class maps like any generic class (type parameters
  carried, forced abstract). `kotlin.Result` handling is untouched.
- `mapValueClassCompanion`: the synthesized `apply` is generic over the class's own type parameters, returns `Box[T]`
  and takes the underlying `T`. kotlinc erases `box-impl`/`constructor-impl` of `Box<T>` uniformly to `Object` (SPIKE-B 1.1),
  so the existing `Scala3ValueClassConstructor` backing needed no emitter change.
- `Scala3TypeMapping`: the generic-value-class refusal now applies only to a DIRECT declaration position (parameter,
  return, receiver, property, constructor parameter, alias target). A type argument (`List<Box<String>>`,
  `List<Box<Box<Int>>>`, `Array<Box<Int>>`) is a boxed position and is representable. `toScala3` validates once at its
  entry, because its recursion no longer re-applies the direct-position rule to nested arguments.

## RED / GREEN evidence

- RED (`scratchpad/p151-30-red.log`): `:kettle-mapper:test --tests '*ValueClassMappingTest*' --tests '*Scala3TypeMappingTest*'`
  failed 2 of 137: the generic class still produced the refusal diagnostic (ValueClassMappingTest, empty-diagnostics
  assertion) and `List<Box<Int>>` was still refused (Scala3TypeMappingTest).
- GREEN: same filters 0 failures; whole `:kettle-mapper:test` 528 tests, 0 failures (`p151-30-full-mapper.log`).
  Plugin fixtures, only `unsup151-30-*` folders present (others parked outside the worktree and restored, tree clean
  afterwards): `PluginDeriveFixtureFactoryTest` 3 tests, 0 failures, `unsup151-30-generic` (plugin mode, `-Werror`,
  `no-kettle-warnings,no-runtime-backing-skips`) and `-jar` (derived-jar mode) print `a|6|2|ab|7`, equal to the Kotlin
  result (construct `Box("a")`, `Box(5)`, `Box(Box(1))`, read `.v`, read boxes returned inside a `List`).
- Stale pins flipped: the two class-level refusal tests (merged into one derives test), `Array` of an unrepresentable
  element (leaf now a non-identifier nested reference), the 20000-deep chain leaf and the platform-alias abbreviation
  leaf (same replacement). The direct-position refusals in `Scala3TypeMappingTest` and `NestedClassMappingTest` still pass
  unchanged and serve as controls; a new mapper control pins a direct `Box<String>` parameter staying refused.
- The pre-existing fixture `unsup151-06-control-alias-to-refused-target` pinned the class-level refusal that no longer
  exists; it was moved into `unsup151-30-control-alias-to-generic-value-class` (alias to a direct generic value class
  stays refused, one warning) with a new `expected.warnings` carrying only the alias line.

## Deviations from Plan

1. [Probe] The hand-written scalac probe under the scratchpad was not built. The type-level shape is identical to the
   already-working non-generic `Meters` companion (`apply` forwarding to `box-impl`), only the descriptor is
   `(Object)Box`; the real pipeline fixtures (derive, real scalac with `-Werror`, JVM run) measure the same thing end to end,
   so the hand probe would have added no information. Still `CI-confirm` per RULES section 5.
2. `Scala3TypeMappingTest` (reference-level class) and `PlatformTypeAliasMappingTest` edits are outside `files_modified`
   but were the stale pins the plan's own `read_first` named, plus the abbreviation leaf.
3. The full `:kettle-mapper:test` was run (about 2 seconds), not just the filters.
4. Emitter files in `files_modified` were not touched; no emitter change was needed.

## "still fails after this lands"

- A generic value class in a DIRECT position (`fun f(b: Box<String>)`, `fun <T> wrap(x: T): Box<T>`, a `Box<T>` property,
  receiver, or constructor parameter) stays refused as `VALUE_CLASS`. Measured shape (SPIKE-B 1.1): the host erases the
  position to bare `Object` under a name-mangled host, so it needs the same box/unbox bridge `kotlin.Result` has, but
  with the box owner (`Box`) as a parameter instead of the hard-coded `kotlin/Result` in `DirectBoxBridgeRuntimeBacking`
  (`emitBody`, `emitReverseBody`, `emitTransplantedBody`), the codec and the sidecar. That is a (b) shape, NOT a (c):
  per 151-RULES section 6 the orchestrator must insert an additional lift plan ("generic value class direct-position
  bridges") before this lane closes; the requirement stays PARTIAL until then. Plan 31 must not retire or retain
  `VALUE_CLASS` on the strength of this plan.
- Bare-T return and non-public constructor remain for plan 31. Arrow `NonEmptyList` (internal constructor, used in direct
  positions) therefore still refuses construction and most members; its class now maps, so the ARROW baseline counts
  may move (CI-PENDING, the baseline and `ArrowModuleCompileSmokeTest` are not edited here).
- Not lifted by design here: a generic value class whose own members use `T` through the plan-29 bridges was not
  separately fixtured; the member bridge path is unchanged.

## CI-PENDING

| Row | State |
|-----|-------|
| CI-confirm of the SPIKE-B 1.1 descriptors (`constructor-impl`/`box-impl`/`unbox-impl` over `Object`) | CI-PENDING: the two new fixtures pass locally on the force36 leg only |
| sqldelight-runtime `QueryResult.Value<T>` and arrow NonEmptyList library re-run | CI-PENDING (not run locally) |
| Full `pluginDeriveFixtures`, emitter and compiler-plugin suites | CI-PENDING |
