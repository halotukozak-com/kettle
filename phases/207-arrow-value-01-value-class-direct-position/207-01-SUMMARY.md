---
phase: 207-arrow-value-01-value-class-direct-position
plan: 01
subsystem: mapper, tasty-emitter
tags: [value-class, generic, member-bridge]
requirements: [ARROW-03]
key-files:
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/generic-vc-member-return (+ -jar)
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/generic-vc-member-param (+ -jar)
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/generic-vc-member-cross-class (+ -jar)
  modified:
    - kettle-mapper/.../FunctionMapping.kt, FunctionMappingErasure.kt
    - kettle-tasty-emitter/.../RuntimeBackingSpec.kt, RuntimeBackingSpecBuildersForwarders.kt, RuntimeBackingSpecCodec.kt, RuntimeBackingSpecCodecParse.kt, ValueClassMemberBridgeRuntimeBacking.kt
    - docs/guide/unsupported-constructs.md
pr: https://github.com/halotukozak-com/kettle/pull/253
commits: [785c59848 red, 042b9d1a0 fix, cb933fcda keep the kotlin.Result owner (regression found by CI)]
---

# Phase 207 Plan 01: generic value class members Summary

Members of a generic value class taking or returning a generic value class now derive and run: the value-class member bridge unboxes/boxes through the box class and resolves the real mangled method by erased descriptor.

## What changed

- Gate: `representsGenericValueClass` and `erasePrimarySignature` no longer refuse a value-class-owned member for the bridged (non-nullable, non-suspend, non-abstract, no default/vararg) shapes. The nullable boxed case stays refused for value-class owners. The gate lived in `FunctionMappingErasure.kt`, not only `FunctionMapping.kt`.
- `valueClassMemberBridge` is now also set for an override that bridges a generic value class (its real instance twin returns the interface type).
- `ValueClassMemberBridge` gained `hostDescriptor` (erased underlying at bridged positions), carried through the sidecar codec.
- `ValueClassMemberBridgeRuntimeBacking` derives the box class and unboxed type from descriptors (still `kotlin/Result` / `Object` for Result).

## Deviations

- Spec test placed in `ValueClassMemberBridgeRuntimeBackingTest` (has the synthetic class-file helpers) rather than `GenericValueClassBridgeTest`.
- Stale refusal pin: control fixture `generic-value-class-refusal-own-member` pinned the refusal of the now-derivable member; switched to a suspend member (still refused).
- Red commit for the emitter test is a compile failure (new `hostDescriptor` parameter); fixtures and mapper tests were red by behaviour.

## Verification

- Fixture groups run locally on Scala 3.9.0: `generic-vc-member` (6/6), `generic-value-class-refusal` (11), `generic-vc` (22), `unsup151-62` (9), `value-class` (54), one arrowCore fixture; mapper `ValueClassMappingTest`; emitter `GenericValueClassBridgeTest`, `ValueClassMemberBridgeRuntimeBackingTest`.
- Source-lane arrow derive: refusal warnings 40 -> 10 (remaining 10 are the other shapes: vararg 4, nullable-over-reference 5, abstract 1); zero runtime-backing skips mention NonEmptyList/NonEmptySet.

## Not verified

- CI on other Scala/Kotlin legs; consumer (jar) lane of real arrow not measured here; the 30 arrow declarations run only via mirrored fixtures, not invoked individually.
