---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 41
subsystem: tasty-emitter runtime backing
tags: [enum, property-accessor, runtime-backing, PlainAccessors]
requires: [17, 19, 40]
provides:
  - enum class public property accessors (primitive, reference, body getter, var setter) forwarded to the Kotlin host
key-files:
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/EnumRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnumMappingTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-41-* (4 shapes, plugin and derived-jar twins)
requirements-completed: []
completed: 2026-11-12
---

# Phase 151 Plan 41: Enum property accessors Summary

A parameterised enum's public properties (`enum class Level(val weight: Int, val label: String)`) are now readable from Scala: the `EnumClass` backing carries accessors and routes them through the existing `PlainAccessorRuntimeBacking` (same-named field, else JavaBean getter, `<name>_=` setter for `var`), for top-level and class-nested enums.

## Reproduced failure (RED, worktree at 527e5df9)

Eight new fixtures (four shapes x plugin and derived-jar mode), run through `PluginDeriveFixtureFactoryTest` with all other fixture folders parked:

- top-level: `NoSuchMethodError: 'java.lang.String kettle.sample.Level.label()'`
- nested in a class: `NoSuchMethodError: 'int kettle.sample.Outer$Level.weight()'`
- body property plus `var` constructor property plus entries overriding a member: `NoSuchMethodError: 'void kettle.sample.Op.tag_$eq(java.lang.String)'`
- control (private and internal constructor properties, property-less enum: matching, values, valueOf, ordinal): passed on RED.

`8 tests completed, 6 failed` (log `151-41-red-fixtures.log` in the session scratchpad). The emitter RED is the missing `accessors` parameter on `RuntimeBackingSpec.EnumClass`.

## What changed

- `RuntimeBackingSpec.EnumClass` gets `accessors: List<Accessor>`; the sidecar codec renders and parses them (the existing `accessor` line).
- `RuntimeBackingSpecBuilders.kt`: top-level and hosted-nested enum specs populate `accessors` through the existing `plainAccessorsSpec` (public, non-abstract values only; the mapper already drops non-public properties).
- `EnumRuntimeBacking.apply` runs `PlainAccessorRuntimeBacking.apply` on the augmented root. One accessor mechanism, no new emission code. No model, pickler or mapper-main change.

## Evidence (GREEN)

- `:kettle-compiler-plugin:test --tests '*PluginDeriveFixtureFactoryTest*'` with only `unsup151-41-*` present: 8 tests, 0 failures (plugin and derived-jar, runtime asserts values equal to Kotlin).
- `:kettle-tasty-emitter:test --tests '*EnumRuntimeBackingTest*'`: 12 tests, 0 failures (two new: accessors forward to a Kotlin field and to a getter and execute; spec without accessors adds none).
- `:kettle-mapper:test --tests '*EnumMappingTest*'`: 10 tests, 0 failures (new: values carry only public properties and keep the mutable flag).
- Parity: targeted emitter `*Enum*`, `*RuntimeBacking*`, `*Codec*`, `*Sidecar*` and mapper `*Enum*`, `*Nested*` green. Full mapper task not run locally (standing no-full-suites rule); CI covers it.
- All generated classes load and run under the JVM verifier in the executed fixtures.

CI-PENDING (CI-confirm line): fixtures `unsup151-41-top-level-enum-property`, `unsup151-41-nested-enum-property`, `unsup151-41-enum-body-and-var-property`, `unsup151-41-control-enum-nonpublic-property` and their `-jar` twins must be green on the pinned compiler in CI. No (c) claim rests on local kotlinc.

## What still fails after this lands

- An enum nested in an `object` (`object Holder { enum class Kind(...) }`) is not hosted at all: `Holder.Kind` is "not a member of object Holder" in Scala, with no refusal. Found while building fixture 2; independent of properties. A (b)-class gap with no owning plan seen here (151-19 hosts enums only in a class's companion; plan 53 covers objects inside hosted nested classes). Needs an owner before the lane closes.
- Properties declared only in an enum entry body remain unreachable (Scala cannot name them without reflection).
- A property accessor whose host field and getter cannot both be resolved is skipped silently (same descriptor-safety rule as plain classes).

## Deviations from Plan

- [Rule 3] `RuntimeBackingSpecCodec.kt` edited though not in `files_modified`: the sidecar must round-trip the new `accessors` or the derived-jar mode loses them. No overlap with 151-24.
- `CompanionSynthesis.kt` unchanged (the mapped enum already carries public values).
- Fixture 2 covers class-nested only; the object-nested variant is the gap above, not a regression.
- RED and GREEN are one commit (single-commit instruction); RED evidence is recorded above.

## Self-Check: PASSED (fixtures, tests and sources present in the commit)
