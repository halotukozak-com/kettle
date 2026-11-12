---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 33
subsystem: mapper, tasty-emitter
tags: [bounds, method-level, multi-bound, erasure, forwarder]
requires: [151-32]
provides:
  - multi-bound self-referencing method type parameter of a top-level or object function derives and runs (descriptor-reconciling facade forwarder)
affects: [151-35]
key-files:
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/FBoundedMethodTypeParamNarrowingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-33-* (7 folders)
requirements-completed: []
completed: 2026-11-12
---

# Phase 151 Plan 33: method-level multi-bound type parameter Summary

A multi-bound method type parameter that names itself (`fun <T> pick(a: T, b: T): T where T : Comparable<T>, T : Serializable`) now derives for top-level and object functions: the facade forwarder carries the erasure dotc picks and casts to the first-bound descriptor kotlinc compiled. Verdict: (b), lifted for facade-backed owners; the class-member variant is still refused and needs a further lift plan (below).

## What changed

- Model: `Scala3TypeParam.scalaErasure` (optional) is the bound dotc erases the parameter to when that differs from `upperBound`, the bound kotlinc erases to.
- Mapper (`KTypeParam.toScala3`): the refusal now applies only to owners without a facade forwarder (`forwarderBacked` = the existing `seqForwarded` routing flag). For a forwarder-backed method with several interface bounds the mapper records `scalaErasure` = the bound with the lexicographically smallest erased internal name (kept only when it differs from the first bound). A class bound listed first erases the same way on both sides and needs nothing.
- Emitter: `VarargOverloadDisambiguation.descriptorsOf` computes the facade descriptor from `scalaErasure ?: upperBound` and the host descriptor from `upperBound`; the default-argument forwarder's facade descriptor does the same. `ModuleFacadeRuntimeBacking` emits `CHECKCAST` to the host class for each divergent argument and to the facade class for a divergent result. `RuntimeBackingSpec.Forwarder` accepts a facade/host divergence that is confined to reference classes in the same positions.

## RED evidence

Before the mapper change, `:kettle-mapper:test --tests '*FBoundedMethodTypeParamNarrowingTest*'`: 5 tests, 1 failed (`a MULTI-bound self-referencing top-level function type parameter is mapped with the Scala erasure recorded`, assertion at the `fboundRefusals(result).shouldBeEmpty()` line, i.e. the located `FBOUNDED_METHOD_TYPE_PARAMETER` refusal). Log: scratchpad `p151-33-red.log`.

## GREEN evidence

- Mapper `*FBounded*`, `*JvmErasureBounds*`, `*EnclosingClassTypeParam*`, `*ClassLevelFBound*`, `*Bound*`, `*TypeParam*`, `*Default*`, `*Unsupported*`, `*Facade*`: BUILD SUCCESSFUL.
- Emitter `*RuntimeBackingSpec*`, `*ModuleFacade*`, `*VarargOverload*`, `*JvmDescriptors*`, `*DefaultForwarder*`, `*Forwarder*`: 279 passed. New `descriptorsOf` unit test pins facade `(Ljava/io/Serializable;)Ljava/io/Serializable;` against host `(Ljava/lang/Comparable;)Ljava/lang/Comparable;`.
- 7 `unsup151-33-*` plugin-derive fixtures ran against the real pinned compilers (Scala 3.9.0, force36 leg): all passed.
  - `top-level-pick`, `top-level-pick-jar`, `object-member-pick`, `object-member-pick-jar`: String arguments, results `pear|zebra` and `apple|mango`, same as Kotlin direct.
  - `interface-order-a` (`Comparable<T>, Runnable`, no divergence) and `interface-order-b` (`Runnable, Comparable<T>`, divergence): both run on a real JVM. They distinguish the lexicographic-by-full-name rule from a descending simple-name rule, so the erasure rule is pinned by two data points beyond the SPIKE-C `Serializable` one.
  - `control-class-member`: a class member of the same shape keeps one located BOUNDS-02 warning.
  - The fixture `unsup151-32-control-method-multi-bound` was flipped by `git mv` into `unsup151-33-top-level-pick` with its `expected.warnings` removed.
- Parity: 143 existing fixtures whose names match bound/vararg/default/generic/typeparam/nothing/extension/topLevel (150 fixtures in the run with the new ones): all green. The same run derived the Kotlin stdlib (`deriveStdlibJar`), which contains this shape (`R.contains` with `R : Iterable<T>, R : ClosedRange<T>`, facade `(Ljava/lang/Iterable;Ljava/lang/Comparable;)Z` against host `(Lkotlin/ranges/ClosedRange;Ljava/lang/Comparable;)Z`) and previously failed on the forwarder invariant until it was extended.

## Deviations from Plan

- [Rule 3] `RuntimeBackingSpec.kt` and `RuntimeBackingSpecBuilders.kt` are outside the plan's `files_modified` and no other plan of the wave names them as far as read; the first holds the forwarder divergence invariant that rejected the stdlib shape, the second builds the default forwarder descriptor. `Scala3Tree.kt` (model field) is also new to the lock list. The plan names `ModuleFacadeRuntimeBacking.kt`, which only got the cast helpers; the descriptor logic lives in `VarargOverloadDisambiguation.kt`.
- `JvmErasureBoundsTest.kt` needed no change: its class-member pick shape is still refused and the test stays valid.
- The control fixture is a new class-member folder, since the old control is the lifted shape.
- Ground-truth ABI facts were measured through the fixture runner on the pinned compilers (not the local kotlinc), so they are CI-confirmable as committed fixtures.

## Still fails after this lands

- Multi-bound self-referencing method type parameter of a CLASS member (or companion, interface member): dotc links against the Scala-erased descriptor on the host class, which has only kotlinc's. Needs host-class overloads, the same new backing kind as the class-level `Ranked` shape left open by plan 32. Both are (b) per SPIKE-C; a further lift plan covering host-class descriptor overloads (constructor, members, accessors) is required before the lane closes, and `FBOUNDED_METHOD_TYPE_PARAMETER` / `CLASS_LEVEL_APPLIED_FBOUND` must not be retired or retained as (c).
- Several interface bounds with a non-applied bound on a class member (no self-reference) are unchanged and out of scope.

## CI-PENDING

- Whole plugin-derive fixture suite, emitter and mapper full suites, and the Kotlin 19..24 legs: CI.
- Real-library re-runs (arrow modules with method-level f-bounds per 151-CENSUS, order of magnitude 9 baseline; stdlib already derives locally with the shape lifted): not run with a cleared consumer cache; CI-confirm.
- REQUIREMENTS.md is not ticked.
