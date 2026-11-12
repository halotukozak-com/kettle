---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 26
subsystem: mapper, runtime-backing
tags: [value-class, default-parameters, name-mangling, runtime-backing, unsupported-construct]
requires: [151-24, 151-11, 151-03]
provides:
  - non-suspend functions and class members taking or returning a `@JvmInline` value class AND a defaulted parameter derive and run, the reduced-arity overloads calling kotlinc's mangled `name-hash$default` resolved from the real class file
affects: [151-28, 151-29, 151-30, 151-31]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-26-*/
completed: 2026-11-12
---

# Phase 151 Plan 26: Value-class plus default parameter lift Summary

The VALUE_CLASS refusal "takes or returns a value class AND has a default-valued parameter" is lifted for ordinary
(non-suspend) functions, extensions, objects and class members. The mapper already erases the value class and
synthesizes the dropped-parameter overloads; the only missing piece was the host name of kotlinc's `$default`
bridge, which carries the same `-<hash>` mangle as the base method (SPIKE-B 1.2: `scaled-0yDHmgk$default`).

## What changed

- `FunctionMapping.refuseCompoundingShapes`: the value-class + default refusal now fires only for suspend functions.
- `RuntimeBackingSpec.DefaultForwarder` gained `hostNameResolution` (default `EXACT`); the builder sets
  `KOTLIN_VALUE_CLASS_MANGLED` when the primary carries `valueClassMangledHost`; the sidecar carries it as an optional
  trailing `mangled` token (`SidecarSuffixTag.MANGLED`), so derived-jar mode round-trips it.
- `DefaultForwarderRuntimeBacking.resolve` finds the single `<name>-*$default` static whose descriptor equals the
  expected `$default` descriptor through the shared `ClassMemberTable.mangledCandidates` scan (no hash is computed, no
  new scan routine) and returns the forwarder with the real host name. Zero or several candidates leave it
  unresolved, so `verify` skips it with its normal loud reason. `resolve` runs before `verify` at all three consumers
  (`DefaultForwarderRuntimeBacking.apply` including the `$DefaultImpls` retry, `ModuleFacadeRuntimeBacking`,
  `CaseClassRuntimeBacking`); `emitBody` is unchanged.

## RED evidence

Before any production change: `:kettle-mapper:test --tests '*ValueClassMappingTest*'`: 54 tests, 3 failed, each at the
`diagnostics.shouldBeEmpty()` assertion (trailing default, non-trailing plus defaulted value-class parameter, class
member), i.e. the VALUE_CLASS refusal itself (log `scratchpad/p151-26-red.log`). The pinned
"documented refused gap" test was flipped in place. The run instruction asked for one commit, so RED and GREEN ship
together.

## Tests

- Mapper (`ValueClassMappingTest`): trailing default (`scaled(m: Meters, by = 2.0): Meters`, mangled-host overload with
  erased `Double` params and return), non-trailing default plus a defaulted value-class parameter (masks 1, 2, 3), class
  member, and the control (value class + default + bare type-parameter return still refused, FUTURE-05).
- Fixtures (`pluginDeriveFixtures`): `unsup151-26-value-class-default` (IR plugin mode) and `-jar`
  (derived-jar mode): `scaled` with one and two args, `mix(a = 1, m, b = 3)` non-trailing (all call shapes),
  `fromDefault(m = Meters(1.5), k)` defaulted value-class parameter, and `Scaler.scale` member; the consumer output
  `6.0|12.0|1/2.0/3|5/2.0/3|1/2.0/7|9/2.0/8|6.0|8.0|12.0|30.0` was derived by hand from the Kotlin semantics.
  `unsup151-26-control-value-class-default-bare-type-param` (still refuses, one FUTURE-05 warning).

## Verification (local, offline, force36)

- `:kettle-mapper:test --tests '*ValueClassMappingTest*'`: 54 tests, 0 failures after the change.
  `*SuspendMappingTest*`, `*Default*`, `*ValueClass*` filters: 12, 23, 24 and 54 tests, 0 failures.
- `:kettle-tasty-emitter:compileTestKotlin`, `:kettle-compiler-plugin:compileTestKotlin`: successful;
  `:kettle-tasty-emitter:test --tests '*DefaultForwarder*' '*Codec*' '*RuntimeBackingSpec*'`: successful.
- `PluginDeriveFixtureFactoryTest` with every other fixture folder parked outside the worktree (restored before the
  commit): the three `unsup151-26-*` fixtures passed (real JVM output equal to the expectation in both modes,
  `no-runtime-backing-skips`). The full fixture run is left to CI.

## Deviations from Plan

**1. Suspend plus value class plus default stays refused (reported, rule 6).** SPIKE-A measured the suspend
`h-twm--No$default` host as working, so that compound is a (b) shape, but lifting it would flip
`SuspendMappingTest` ("a suspend function taking a value class and a default-valued parameter is still refused") and
the `unsup151-11-control-suspend-value-class-default` fixture, both outside this plan's file locks. The refusal is now
narrowed to `isSuspend` only. The orchestrator should insert a lift plan (the resolver here already handles the
`Continuation`-carrying descriptor, because the builder includes it in `defaultMethodDescriptor`).

**2. Edits outside `files_modified`** (all needed for the sidecar round-trip and the three consumers):
`RuntimeBackingSpecBuilders.kt`, `RuntimeBackingSpecCodec.kt`, `RuntimeBackingSidecarFormat.kt`,
`ModuleFacadeRuntimeBacking.kt`, `CaseClassRuntimeBacking.kt`. `RuntimeBackingSpec.kt` change is one added field.

**3. Single commit** instead of RED-then-GREEN, per the run instruction.

## Control fixture note

`unsup151-26-control-value-class-default-bare-type-param` pins a shape the spike classed (b) (bare `<T>` return,
plan 31). Plan 31 must flip it (`git mv` into its own prefix, drop `expected.warnings`) when it lifts that shape.

## Still fails after this lands

- Suspend value-class function with a default parameter (new lift plan needed, see deviation 1).
- Value-class vararg (plan 28), bridges (29), generic (30), bare-T return (31), non-public constructor (31).

## CI-PENDING

- Pinned-compiler confirmation of the mangled `$default` name and descriptor (measured on local kotlinc, hashes found
  by scan): the two success fixtures are the CI confirmation; run the full `PluginDeriveFixtureFactoryTest`.
- okio `Unsigned.write*` (7 to 0) and kotest-assertions-core real-library re-runs not run locally (empty consumer
  cache, offline): `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests '*OkioRealLibraryConsumerProofTest' --tests '*KotestAssertionsCoreRealLibraryConsumerProofTest' --info`.
  Expected: only the VALUE_CLASS value-class-default refusals move; no other category.

## Self-Check: PASSED
