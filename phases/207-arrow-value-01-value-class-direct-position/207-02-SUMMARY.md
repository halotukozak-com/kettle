---
phase: 207-arrow-value-01-value-class-direct-position
plan: 02
subsystem: mapper, tasty-emitter
tags: [value-class, generic, vararg, direct-box-bridge]
requirements: [ARROW-03]
key-files:
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/generic-vc-vararg-return (+ -jar)
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/generic-vc-vararg-companion (+ -jar)
  modified:
    - kettle-mapper/.../FunctionMapping.kt, FunctionMappingErasure.kt
    - kettle-tasty-emitter/.../DirectBoxBridgeRuntimeBacking.kt, ModuleFacadeRuntimeBacking.kt, RuntimeBackingSpec.kt, RuntimeBackingSpecBuildersForwarders.kt, RuntimeBackingSpecCodec.kt, RuntimeBackingSpecCodecParse.kt
    - docs/guide/unsupported-constructs.md
pr: https://github.com/halotukozak-com/kettle/pull/256
commits: [dc8c469e8 red fixtures, 0e0ee0154 red unit tests, e13654d41 fix, 087b7dab3 extract emitBody parameter loading (detekt)]
---

# Phase 207 Plan 02: vararg function returning a generic value class Summary

Top-level and companion functions with a vararg parameter that return a generic value class derive and run. The direct-box bridge now carries the vararg element type, converts the repeated Seq to the host array (shared with the ordinary vararg forwarder) and boxes the result.

## Plan staleness

- The plan names `genericValueClassBridgeable|bridgesOrKeepsBox`; `bridgesOrKeepsBox` does not exist. `genericValueClassBridgeable` exists but was a property, now a function taking `ownerIsValueClass`.
- The gate is also used in `FunctionMappingErasure.kt` (not in the plan's file list).
- The plan assumed the existing vararg path composes with the bridge. It does not: the bridge descriptor was built from the Array type, so Scala saw `Seq` while the emitted method took an array (NoSuchMethodError after the gate was lifted). Needed a new field on `DirectBoxBridge`, builder, emit-body and sidecar changes (RuntimeBackingSpec.kt, Codec, CodecParse, BuildersForwarders), not only DirectBoxBridgeRuntimeBacking.kt.
- The plan's "GenericValueClassBridgeTest" and "ValueClassMappingTest" exist at the stated paths; "three existing unsup151-62-generic-vc-* control fixtures" are actually six folders (parameter, property, receiver, return, each with -jar, plus control).
- The fixture filter is `-Pkettle.fixtureFilter=<substring>` on `PluginDeriveFixtureFactoryTest`.

## Decisions

- A vararg beside a bridged generic value class is lifted only for owners that get a facade forwarder; members of a value class keep refusing it (existing test pins that, and the Array-typed vararg of a class member is unmeasured).

## Verification

Red first: fixtures (4 failed: source lanes refusal warning, jar lanes consumer compile errors), mapper test and facade emitter test each failed on the unchanged code. Green after: `generic-vc-vararg` 4/4, `generic-vc` 26, `generic-value-class-refusal` 11, `value-class` 54, `resultvc` 5, `unsup151-` 270 (all 0 failures, Scala 3.9.0), mapper ValueClassMappingTest 77, emitter GenericValueClassBridgeTest 13, DirectBoxBridgeRuntimeBackingSpecTest 18, RuntimeBackingSpecTest 93, ValueClassMemberBridgeRuntimeBackingTest 26.

## Not verified

- Other Scala/Kotlin legs and the rest of the suite (left to CI); real arrow-core consumer lane not re-measured; the plan's non-fixture note about measuring `javap` for the real arrow `nonEmptyListOf` was not done (fixtures mirror its shape instead).
- Defaulted-parameter refusal unchanged but only covered by the pre-existing refusal fixtures run in the groups above.
