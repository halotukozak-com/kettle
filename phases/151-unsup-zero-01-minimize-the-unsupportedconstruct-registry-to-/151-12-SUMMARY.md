---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 12
subsystem: mapper / front ends / emitter backing
tags: [default-argument, secondary-constructor, FIDELITY-01]
requirements: [UNSUP-ZERO-01]
key-files:
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ConstructorDefaultMappingTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultExtractionTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-12-*/
---

# Phase 151 Plan 12: secondary-constructor default arguments lifted

A public secondary constructor with a defaulted parameter now derives: the mapper emits the constructor itself as a declared `<init>` plus one reduced-arity `<init>` overload per omittable parameter set. Each overload is a `Scala3DefaultForward`, so the existing constructor default-forwarder backing calls the real marker+mask `<init>` of that secondary constructor.

## What changed

- Model: `KSecondaryConstructor` gained an additive `visibility` (default PUBLIC), populated by both `IrModuleExtractor` and `MetadataClassExtractor`.
- Mapper (`ClassDefMapping.kt`): the primary and secondary paths share one enumeration (`defaultOverloads`: trailing drops plus non-trailing subsets). The primary constructor's own JVM key now joins the erased-signature collision check, so a secondary-constructor omission that erases like the primary constructor is refused with the collision reason (control fixture). A defaulted secondary constructor that cannot be lifted (nested or value class, value-class or unrepresentable parameter type) keeps a located DEFAULT_ARGUMENT refusal; non-public ones are silent; secondary constructors without defaults are untouched.
- Emitter (`RuntimeBackingSpecBuilders.kt`): `buildCtorDefaultForwarder` rebuilds the target constructor's parameter list from `def.params` plus the dropped parameters at the mask positions, instead of reading the primary `ctorParams`. The mask-constructor descriptor therefore names the real secondary constructor. `CtorDefaultForwarderRuntimeBacking.kt` needed no change.

## RED evidence (the refusal, not a typo)

- Mapper: 3 of 12 `ConstructorDefaultMappingTest` failed on the flipped asserts (refusal count 1 instead of 0, collision text lacked "JVM signature").
- Fixtures (`p151-12-fixtures-red.log`): `unsup151-12-secondary-ctor-default` and its `-jar` twin failed with the old warning `its defaulted parameters cannot be omitted from Scala ... [default argument; tracked as FIDELITY-01]` and an E007 on `new Labeled("x", true)`; the control failed because the warning text lacked "JVM signature". The no-default regression passed (unchanged behaviour). The additive `visibility` model field was added before the RED run so the test compiled.

## GREEN and parity (local, base worktree at d5eaf7ff measured separately)

| Suite | Base | After |
|-------|------|-------|
| kettle-model:test | 239 pass | 239 pass |
| kettle-mapper:test | 461 pass | 464 pass (net +3 tests) |
| kettle-metadata-frontend:test | 163 pass | 163 pass |
| CtorDefaultForwarderRuntimeBackingTest + ModuleFacadeRuntimeBackingTest | n/a | 5 pass |
| 4 `unsup151-12-*` fixtures (only these folders run locally) | n/a | 4 pass |
| ExpectActualDefaultExtractionTest | 1 failing (`fetch`) | 1 failing (`fetch`), same cause |

kettle-compiler-plugin targeted (ConstructorDefaultAcceptanceTest, ConstructorDefaultGroundTruthTest, DifferentialEquivalenceTest) pass.

## Deviations from Plan

1. [Rule 3 - Blocking] Files outside `files_modified`, none claimed by another plan of wave 4: `RuntimeBackingSpecBuilders.kt` (needed to compute the secondary mask-constructor descriptor), `MetadataClassExtractionTest.kt` (hand-built `KmConstructor` defaults to INTERNAL visibility; the test now sets PUBLIC), `ExpectActualDefaultExtractionTest.kt` (its Conn refusal reason text moved from the retired text to the collision text; Conn's `(host, port = 80)` omission erases like its primary constructor).
2. `ExpectActualDefaultExtractionTest` "refusal parity" still fails on its `fetch` case at base and after: a suspend function with a default is now lifted by plan 07, so the pinned refusal no longer fires. Out of scope here; the test needs its `fetch` case dropped by whoever owns the suspend lane closing.
3. The task text said RED commits alone; the orchestrator instruction required one commit for everything, so RED/GREEN evidence is recorded above instead.

## Real libraries

No real-library count is expected to move (0 measured hits in the census). No heavy proof run.

## What still fails after this lands

- Secondary constructor with defaults in a nested class or a value class, or taking a value-class or unrepresentable parameter type: still refused as DEFAULT_ARGUMENT.
- A secondary-constructor omission whose JVM erasure equals an existing constructor (primary or declared secondary): refused with the collision reason (plan 34 owns the erasure-collision half).
- Secondary constructors without defaults stay unrepresented (not callable from Scala through a derived class); not changed here.
- Non-public secondary constructors are not derived.

## CI-PENDING

All ABI facts (mask-constructor descriptor `(..., I, DefaultConstructorMarker)V` for a secondary constructor) were measured on local kotlinc 2.0.21 per the spike; the four `unsup151-12-*` fixtures assert them on the pinned compiler and need a green CI run before the constant's (c) status can be judged. Full `kettle-compiler-plugin` and fixture-runner suites run in CI only.

## Known Stubs

None.

## Self-Check

Fixtures, tests and sources listed above exist in the commit; commit hash verified with `git show --stat` after commit.
