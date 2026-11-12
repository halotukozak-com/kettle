---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 51
subsystem: mapper, tasty-emitter
tags: [non-identifier-name, vararg, value-class, kotlin-result, UNSUP-ZERO-01]
requires: [151-15, 151-16, 151-18, 151-29]
provides: non-identifier-named functions with vararg, value-class and direct-Result signatures
affects: [151-20]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ContextParameterMappingTest.kt
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/NonIdentifierNameCombinationsTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-51-*/
requirements: [UNSUP-ZERO-01]
---

# Phase 151 Plan 51: Non-identifier names combined with vararg, value-class and Result Summary

A function named with a non-identifier name (`` `my fun` ``) now derives together with a vararg, a value-class parameter, receiver or owner, or a direct `kotlin.Result` position: the name axis (encoded JVM name) and the bridge axis (array vararg, mangled host, Result box/unbox) are independent.

## Census of the refused combinations

All combinations were one refusal: `refuseNonIdentifierNameWithBridgedShape` in `FunctionMapping.kt` (called from `mapErased`), raising `NON_IDENTIFIER_NAME` for: value-class owner, mangled real host name (value-class parameter or receiver), direct Result return/parameter/receiver, and any vararg parameter. The function and its call are removed.

## What changed

- Mapper: the refusal is deleted; the unused `scalaJvmName` import is dropped.
- Emitter (outside the plan's file list, see Deviations): each backing builder keeps the TASTY/JVM-visible bridge name encoded and the real host name raw.
  - `buildDirectBoxBridge`, `buildValueClassMemberBridge` (method), `ValueClassErasureForwarder`: `name = scalaJvmName(def.name)`; host name stays the raw Kotlin name.
  - Facade and suspend `Forwarder`: `hostName = def.name` when the host name is value-class mangled (the same rule `buildDefaultForwarder` already followed).
  - `ModuleFacadeRuntimeBacking` mangled resolution scans for `<hostName>-<hash>` instead of `<name>-<hash>` (the encoded name never matches the real class).
  - `RuntimeBackingSpecCodec`: `directboxbridge`, `valueclassmemberbridge`, `valueclasserasureforwarder` lines escape names with the existing `escapeSidecarName` (a name with a space split the whitespace-delimited line).

## RED evidence

- Mapper (`NonIdentifierNameCombinationsTest`, new, 6 tests): 5 failed on `unsupported.shouldBeEmpty()` (the refusal), the plain-name control passed. Command: `:kettle-mapper:test --tests '*NonIdentifierNameCombinationsTest*'`.
- Fixtures (`scratchpad/p151-51-red.log`): 8 `unsup151-51-*` fixtures failed with `its name is not a plain identifier and the function also has a vararg, a value-class or a kotlin.Result position` (plugin mode) or compile errors for the missing members (derived-jar mode). The collision control failed at RED because the refusal fired before the collision lane and the expected collision warning did not match; it passes after the lift (collision is now reported by its own lane).
- RED was not committed separately: the orchestrator required a single commit for this plan.

## GREEN evidence (local, offline, single Scala 3.9.0 leg)

- `*NonIdentifierNameCombinationsTest*`: 6/6.
- `PluginDeriveFixtureFactoryTest` restricted (other fixture folders parked outside the worktree and restored): 9/9 `unsup151-51-*` pass, then 69/69 across `unsup151-(07|11|15|16|18|26|29|40|48|49|51)-*` (regression of the vararg, value-class, default, suspend, result and name lanes).
- Expected outputs come from the Kotlin-direct run on local kotlinc 2.0.21 (`a+b+c|6|tx,y`, `3.0|5.0|8.0|6.0`, `8.0`, `Success(5)`).

## Fixtures

| Folder (plugin and `-jar`) | Shape | Output |
|---|---|---|
| `unsup151-51-vararg` | top-level reference and primitive vararg, class member vararg, spaced names | `a+b+c\|6\|tx,y` |
| `unsup151-51-value-class` | value-class parameter, return-only, extension receiver, class member parameter | `3.0\|5.0\|8.0\|6.0` |
| `unsup151-51-value-class-owner` | member of a `@JvmInline` class with a spaced name | `8.0` |
| `unsup151-51-result` | top-level direct Result parameter and return | `Success(5)` |
| `unsup151-51-control-collision-with-vararg` (plugin only) | two vararg members encoding to one JVM name stay a name collision | `3` |

## Parity (local, offline, base worktree at 4a5f42d7)

| Module (filter) | Base | After | Delta |
|---|---|---|---|
| kettle-mapper (full) | 527 | 532, 0 failures | +6 new tests, -1 flipped (pinned refusal removed from ContextParameterMappingTest) |
| kettle-tasty-emitter (`*RuntimeBacking*`, `*ValueClass*`, `*DirectBox*`, `*NonIdentifier*`, `*Sidecar*`) | 319 | 319, 0 failures | 0 |

## NON_IDENTIFIER_NAME remaining main references (for plan 20)

`git grep -nw NON_IDENTIFIER_NAME -- '*/src/main/*'`: only the enum declaration `kettle-model/.../UnsupportedFeature.kt:91`. No production refusal remains; the entry is not deleted here (lane closing plan 20 owns it).

## Deviations from Plan

**1. [Rule 3 - blocking] Emitter files outside `files_modified`.** The mapper change alone left every combination failing at emit time (`malformed directboxbridge line`, `NoSuchMethodError make$u0020result`, mangled-host scan for `add$u0020meters-*`). The plan says to stop and report if an emitter change is needed; the orchestrator's brief allowed necessary files, so the minimal emitter edits listed above were made. Files touched: `RuntimeBackingSpecBuilders.kt`, `RuntimeBackingSpecCodec.kt`, `ModuleFacadeRuntimeBacking.kt`. Plan 30 locks `RuntimeBackingSpec.kt` and `ValueClassMemberBridgeRuntimeBacking.kt`, not these, but `FunctionMapping.kt` is in both plans' lists (the deleted block is far from other edits; the commit rebases onto master).

**2. Single commit instead of RED-then-GREEN commits** (orchestrator instruction).

**3. Collision control semantics.** The control stays a refusal for a reason other than the combination (member name collision), but it was red at RED because the old refusal masked the collision lane.

## Still fails after this lands

- A class member (not top-level) taking a direct `kotlin.Result` is not derivable in plugin mode, with a plain or a non-identifier name: kotlinc name-mangles the member (`run it-bjn95JY`), the plugin path has no `jvmMethodName`, and the direct-box bridge verifies the unmangled name (`expected Runner.run it(Ljava/lang/Object;)Ljava/lang/Object;, but that host declares no such member`). Measured with a plain-name probe (`fun runit(r: Result<Int>)` on a class) that failed identically, so it is independent of this plan; derived-jar mode (metadata gives the mangled name) passes. This is a class (b) shape (the host name must be resolved by the mangled-name scan) and is reported to the orchestrator per RULES section 6; no fixture pins it here.
- A suspend function with a non-identifier name keeps the pre-existing path (`classMemberSuspendForwarder` verifies under the raw name) and is not covered by this plan's fixtures.
- Non-identifier name on a nested class path segment stays refused (plan 52, a (c)).

## CI-PENDING

All fixture and unit claims were measured on the local Scala 3.9.0 leg and local kotlinc 2.0.21; the pinned-compiler confirmation (RULES section 5) for `unsup151-51-*` is CI-PENDING. Real-library proof: none run; prediction only, from the census row (NON_IDENTIFIER_NAME library hits with vararg or value-class shapes should move to derived).

## Self-Check

Files and fixtures listed above exist in the commit; fixture runs and parity logs are in the session scratchpad (`p151-51-*.log`, `parity51-*.txt`).
