---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 29
subsystem: mapper, runtime-backing
tags: [value-class, member-bridge, suspend, default, vararg, kotlin-result, unsupported-construct]
requires: [151-28, 151-26, 151-11]
provides:
  - value-class members with an extension receiver, context parameter, suspend, default, vararg or direct kotlin.Result derive an instance bridge and run
affects: [151-31]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/OverloadCollisionResolution.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassMemberBridgeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-29-*/
completed: 2026-11-12
---

# Phase 151 Plan 29: Value-class member bridge lift Summary

Six value-class member shapes that `valueClassMemberBridgeGap` refused with `VALUE_CLASS_MEMBER_BRIDGE` now map and are
backed by an instance method patched onto the value class that forwards to the static `<name>-impl` (or mangled
`<name>-<hash>`) host.

## What changed

- `OverloadCollisionResolution.valueClassMemberBridgeGap`: the extension-receiver, context-parameter, suspend-only,
  default-only, vararg-only and direct-`Result`-only branches are gone. Only the two measured-unlifted compounds remain
  (suspend with a default parameter; suspend with a direct `Result` position), reason text unchanged in spirit.
- `RuntimeBackingSpecBuilders.buildValueClassMemberBridge`: the bridge descriptor is now the full facade descriptor from
  `VarargOverloadDisambiguation.descriptorsOf` (context parameters, receiver, own parameters, trailing Continuation,
  `Object` return for suspend). Synthesized default overloads are excluded from it. Direct-`Result` positions are carried
  as `returnBridged` / `paramBridgedIndices` on `ValueClassMemberBridge` (sidecar line gets two optional trailing tokens).
- `ValueClassMemberBridgeRuntimeBacking`: resolution scans against the host descriptor (`Object` at Result positions);
  the body `unbox-impl`s each bridged parameter and `box-impl`s a bridged return
  (`DirectBoxBridgeRuntimeBacking.emitBoxImpl` added next to the existing `emitUnboxImpl`).
- Default overloads of a value-class member: `DefaultForwarder` gained `underlyingFieldName` (sidecar tag `underlying`).
  With `ALOAD_THIS` it emits `GETFIELD` of the underlying field before the call, because kotlinc's static
  `<name>-impl$default` takes the unboxed underlying value first; the host name resolves through the existing
  `KOTLIN_VALUE_CLASS_MANGLED` scan.
- A value-class member def is now excluded from the `DirectBoxBridge` and class-member `SuspendForward` specs, which
  would otherwise verify an instance host that does not exist and report a runtime-backing skip.

## RED / GREEN evidence

- RED: `:kettle-mapper:test --tests '*ValueClassMappingTest*'` before any production change: 56 tests, 2 failed, both at
  the empty-diagnostics assertion, naming the refusal itself ("is a static-only @JvmInline value class member with a
  default-valued parameter ..." and "is a name-mangled ... member with a vararg parameter ...", log
  `scratchpad/p151-29-red.log`).
- GREEN: same filter after the change, 0 failures; plus `*SuspendMappingTest*`, `*Default*` (mapper) and
  `*ValueClassMemberBridge*`, `*DefaultForwarder*`, `*Codec*`, `*RuntimeBackingSpec*`, `*DirectBoxBridge*`,
  `*RuntimeBackingPass*` (emitter): BUILD SUCCESSFUL; `:kettle-compiler-plugin:compileTestKotlin` green.
- Fixtures (`PluginDeriveFixtureFactoryTest`, every other fixture folder parked outside the worktree and restored,
  working tree clean afterwards): all 12 `unsup151-29-*` folders PASSED locally (real JVM output equal to the
  Kotlin-direct expectation, `no-runtime-backing-skips`; plugin mode also `no-kettle-warnings`).

## Per-shape final class

| Shape | Class | Evidence |
|-------|-------|----------|
| extension receiver | b, lifted | `unsup151-29-ext`, `-ext-jar` (24.0) |
| context parameter | b, lifted | `unsup151-29-context`, `-context-jar` (p-2.05; Kotlin legs 19-21 skipped as for the other ctxparam fixtures) |
| suspend | b, lifted | `unsup151-29-suspend`, `-suspend-jar` (5) |
| default | b, lifted | `unsup151-29-default`, `-default-jar` (212, 252, 256) |
| vararg | b, lifted | `unsup151-29-vararg`, `-vararg-jar` (8) |
| direct kotlin.Result | b, lifted | `unsup151-29-result`, `-result-jar` (Success(6), Success(8)) |
| suspend + default compound | b (unmeasured here), NOT lifted | mapper control test keeps the refusal |
| suspend + direct Result compound | b (unmeasured here), NOT lifted | mapper control test keeps the refusal |

No shape was classified (c); the plan's "(c) keeps its refusal" control therefore has nothing to pin, and the two
unlifted compounds are the negative controls.

## CI-PENDING

| Row | State |
|-----|-------|
| CI-confirm of the six shape measurements (SPIKE-B section 2) | CI-PENDING: fixtures pass on the local pinned-line run only; no green CI run yet |
| Full `pluginDeriveFixtures` run and full emitter/mapper suites | CI-PENDING (only targeted filters and the 12 new folders ran locally) |

## Deviations from Plan

1. [Rule 6 report] The two compounds above stay refused. They are (b) shapes by SPIKE-A/SPIKE-B reasoning but were not
   lifted here (a suspend `$default` for a value-class member and the suspend plus Result completion check are not
   measured); the orchestrator should schedule an additional lift plan before the lane closes, per 151-RULES section 6.
2. `RuntimeBackingSpec.kt`, `RuntimeBackingSpecCodec.kt`, `RuntimeBackingSidecarFormat.kt`, `RuntimeBackingSpecBuilders.kt`,
   `DefaultForwarderRuntimeBacking.kt` and `DirectBoxBridgeRuntimeBacking.kt` were edited although the plan's
   `files_modified` lists only `RuntimeBackingSpec.kt` and the bridge backing; the default and Result shapes need the
   sidecar fields and the shared box helper. No other plan of wave 12 was reported to hold them.
3. `FunctionMapping.kt` was not edited: both call sites already route through `valueClassMemberBridgeGap`, which lives in
   `OverloadCollisionResolution.kt`.

## "still fails after this lands"

- The suspend + default and suspend + direct-Result value-class member compounds (both stay `VALUE_CLASS_MEMBER_BRIDGE`).
- `VALUE_CLASS_MEMBER_BRIDGE` keeps a production reference, so the constant is not retired here; closing plan 31 decides.
- Unchanged by this plan: generic value class (30), bare-T return and non-public constructor (31).
