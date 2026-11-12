---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 32
subsystem: mapper, tasty-emitter
tags: [bounds, class-level, sibling-bound, intersection, tasty]
requires: [151-30, 151-04]
provides:
  - class-level sibling-parameter bound (`class Paired<A, B : Comparable<A>>`, `Handler<R, F, Self : Matcher<R, F>>`) derives and runs
  - class-level multi-bound with a class bound listed first derives and runs
affects: [151-33, 151-35]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ClassLevelFBoundNarrowingTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-32-*/ (8 folders)
requirements-completed: []
completed: 2026-11-12
---

# Phase 151 Plan 32: class-level applied bounds Summary

Sibling-parameter class bounds and class-led multi-bounds now derive and run from real Scala 3; several interface-only bounds with an applied one (`Ranked` in the Comparable-first order) stay refused because kotlinc and dotc erase it differently and the host class lacks the Scala-facing descriptors.

## What changed

- Mapper (`KTypeParam.toScala3`): the blanket class-level refusal (several bounds, or a bound naming another type parameter) is replaced by a narrow one: a class owner, 2+ bounds, all of them interfaces, at least one applied.
- Pickler (`classLevelTypeParam`): a bound that applies a SIBLING class type parameter is written like the self-referencing shape (address-based `TYPEREFsymbol -> THIS -> class symbol`), through a label map covering every class type parameter; several bounds become a left-nested `ANDtype` of address-aware operands (`selfBoundIntersection`).
- Pickler (`andTypePicked`): operands are now written as semantic types. An applied operand inside a constructor-level `ANDtype` was written as `APPLIEDtpt` (162), which real scalac rejects with `scala.MatchError: 162` (measured on the Ranked class-first/aligned probes).

## RED evidence

Before the change `./gradlew :kettle-mapper:test --tests '*ClassLevelFBound*'`: 8 tests, 3 failed (`Ranked`-class-first, `Paired`, `Handler`/`Self`), each asserting no `CLASS_LEVEL_APPLIED_FBOUND` refusal and hitting the located refusal. (The first RED set flipped the interface-only `Ranked` test as well; it was restored to a refusal pin after the measurement below.)

## GREEN evidence

- Mapper `ClassLevelFBoundNarrowingTest`, `FBounded*`, `EnclosingClassTypeParam*`, `DeepNesting*`, `Companion*`: green.
- 8 plugin-derive fixtures `unsup151-32-*` run locally against the real pinned compilers (Scala 3.9.0 leg, force36): all green, plugin and derived-jar twins: `sibling-bound`, `self-bound-sibling-arguments`, `multi-bound-class-first`, and the two controls.
- Parity: 58 existing fixtures matching `fbound|intersect|bound|typeparam|generic|crtp|variance` green with the change (BUILD SUCCESSFUL).

## Measurement: Ranked in the Comparable-first order (host-class overload step of SPIKE-C)

`class Ranked<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable`, derived with the intersection bound and called from Scala (`new Ranked[String]("b")`): derive and scalac compile succeed, the run fails with
`java.lang.NoSuchMethodError: 'void kettle.sample.Ranked.<init>(java.io.Serializable)'`
(the host only has `<init>(Comparable)`). So SPIKE-C's UNVERIFIED host-class-overload step is confirmed necessary: the shape is a class (b), not a (c). Overloads on the host class for the constructor, members with `T` in their signature and accessors would be needed (a new backing kind, outside this plan's file locks).

## Deviations from Plan

- [Scope, Rule 4 boundary] The interface-only multi-bound applied shape is NOT lifted: reconciling needs a new runtime-backing kind adding overloads to the host class. Shipping the intersection without it would derive a class that crashes on first use, violating the T-151-32-01 mitigation. It stays refused with the measured reason and a located warning; per 151-RULES section 6 an additional lift plan is required before the lane closes (CLASS_LEVEL_APPLIED_FBOUND must not be retired or retained as a (c)).
- Control fixtures: both controls are `expect=success` with `expected.warnings` (the raw Kotlin class stays visible to scalac, so a missing-symbol compile error is not observable). `unsup151-32-control-method-multi-bound` pins the method-level refusal that plan 33 lifts; plan 33 flips it via `git mv` into its own prefix.
- The jar-mode twins omit `noWarningsMentioning` (unsupported in that mode).
- `EnclosingClassTypeParamBoundRefusalTest.kt` needed no change (only its comment names the construct).
- Fixture interfaces avoid `Comparable<Item>` as a Kotlin class parent: in derived-jar mode a class implementing the generic `Comparable<Item>` did not conform to `Comparable[Item]` in Scala (separate, pre-existing derived-jar gap, not touched here).

## Still fails after this lands

- Class-level several interface bounds with one applied (`Ranked`, Comparable-first; also the declared-order-dependent aligned variants) - needs host-class overloads, a new plan.
- Method-level multi-bound self-referencing parameters (plan 33).

## CI-PENDING

- Real-library re-runs: http4k-core (class-level f-bound 2 to 0) and ktor-server-core (1 to 0) with a cleared consumer cache: not run locally; CI-confirm.
- Whole plugin-derive fixture suite and the emitter suite: CI.
- The multi-bound measurement above was taken on the local pinned compilers via the fixture runner; the NoSuchMethodError is not yet pinned as a committed CI fixture (the control fixture pins the refusal instead).
