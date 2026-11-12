---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 16
subsystem: kettle-mapper
tags: [vararg, abstract-member, descriptor]
requires: [151-14, 151-15]
provides:
  - non-last vararg and abstract-member vararg derive as Array parameters with the host JVM descriptor
affects: [kettle-mapper, kettle-compiler-plugin fixtures]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/VarargMappingTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-16-non-last-vararg/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-16-non-last-vararg-jar/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-16-interface-vararg/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-16-interface-vararg-jar/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-16-control-primitive-vararg/
requirements-completed: []
---

# Phase 151 Plan 16: non-last and abstract-member vararg Summary

A Kotlin vararg that is not the last parameter, and a vararg of an abstract member, now derive as a plain
`Array[T]` parameter at the original position, so the Scala descriptor equals the Kotlin host descriptor.

## Decision status

The encoding is the autonomous default in `151-VARARG-DECISION.md` (`array-original-position`, encoding A). It is NOT
user-confirmed and stays revisable: if the user objects, this change is the single mapper edit to revert and the
fixtures are the only thing to re-plan. This is stated here on purpose.

## What changed

- `FunctionMapping.kt`: the "vararg is not the last parameter" refusal is gone. A vararg becomes a Scala repeated
  parameter only when it is the last parameter of a non-abstract member; every other vararg keeps `Array[T]`
  (`isVararg = false`). The primitive-element and value-class vararg refusals are untouched. No pickler, emitter or
  model change was needed.
- `VarargMappingTest`: the pinned non-last refusal test is replaced by three tests (non-last maps to Array at its
  position; abstract trailing vararg maps to Array; non-last primitive vararg is still refused).
- Fixtures (all `unsup151-16-*`, plugin and derived-jar twins where the shape is liftable):
  - `non-last-vararg(+jar)`: top-level function, extension, trailing default and class member with a non-last
    vararg, called from Scala with `Array(...)`, plus a reflection assertion that the host method is
    `public static final java.lang.String kettle.sample.VarargsKt.joinThen(java.lang.String[],boolean)` (descriptor
    `([Ljava/lang/String;Z)Ljava/lang/String;`, same shape as the requested `([Ljava/lang/String;Z)V`).
  - `interface-vararg(+jar)`: a Scala class implements `listen(vararg)` and `lead(vararg, Int)` with `Array[String]`
    and Kotlin's own `fire(listener)` calls it through the interface (no `NoSuchMethodError`).
  - `control-primitive-vararg`: `vararg xs: Int` is still refused (warning asserted) while a sibling non-last
    reference vararg is callable.

## RED evidence

Against unmodified `FunctionMapping.kt` (the RED run is not a separate commit: the plan owner required one commit):
- `VarargMappingTest` 3 of 7 failed (non-last map, abstract map, primitive non-last message), all on the
  mapper behaviour, not on typos (`p151-16-red-mapper.log`).
- Fixtures failed on the refusal: `its vararg parameter 'xs' is not the last parameter ...` for `memJoin`, `joinThen`,
  `extJoin`, `withDefault`, `lead`; the jar twins failed with `Not found: joinThen`, `value lead is not a member of
  kettle.sample.Listener` (`p151-16-fixtures-red.log`).

## GREEN evidence

- `VarargMappingTest` 7/7 pass.
- The five `unsup151-16-*` fixture folders pass locally (only those folders were run; `p151-16-fixtures-green2.log`).
  `expected.check` text was copied from the real run output, not hand-written.
- Parity, `kettle-mapper` full test task, measured on a base worktree at the same master HEAD and on this tree
  (`p151-16-parity.txt`): base 471 tests, 0 failures, 0 errors; after 473 tests, 0 failures, 0 errors (+2 = one
  refusal test replaced by three).
- `kettle-compiler-plugin` changed only fixture resources; its full suite was not run locally (CI).

## Class members and constructors (findings)

- Constructor varargs already derive as `Array[T]` (a Scala caller passes `new Bus(Array("s"))`), no change needed.
- A CONCRETE class member with a LAST vararg (`class Bus { fun post(vararg tags: String) }`) still derives as a
  repeated parameter (Seq erasure) and a Scala call throws
  `NoSuchMethodError: kettle.sample.Bus.post(scala.collection.immutable.Seq)` (measured with a throwaway fixture
  that was removed). This is the pre-existing class-member vararg gap; it is not fixed here, because a fix
  (Array encoding or a class-member Seq forwarder) changes the call shape of every class/object member vararg and
  needs its own plan. Non-last varargs in class members work (`Box.memJoin` in the fixture).
- Interface members with a default body (non-abstract) and a last vararg are in the same state as concrete members.

## Still fails after this lands

- Primitive-element vararg, last or non-last (plan 18).
- Value-class vararg (plan 28; kotlinc rejects the source).
- Concrete class/object member with a last vararg: runtime `NoSuchMethodError` as above, not covered by any current plan.
- Scala callers cannot write bare varargs for these shapes (`f(Array("a"), true)` instead of `f("a", flag = true)`).
  An abstract member with a last vararg changes from `T*` to `Array[T]`, a call-shape change for Scala callers.

## Library evidence

CI-PENDING. No real-library re-run was done locally (heavy modules, rate limits). Expected on CI: ktor-server-core
vararg-not-last 6 to 0, sqldelight-runtime 4 to 0, mockk `mockkClass`, kotest 1, clikt; no other category moves.
Outside this plan's file lock and expected to need updates in `kettle-testkit` (reported, not edited):
`SqldelightRuntimeRealLibraryConsumerProofTest` `SqlDriver addListener is not callable ... non-last vararg refused`
(will now fail: `addListener` becomes callable with `Array[String]`) and `the real vararg notifyListeners compiles
but neither its override nor its call reaches the Java varargs method` (the override now takes `Array[String]`).
The ktor test only carries a comment.

The ABI facts (host descriptor, interface override) were measured on local kotlinc 2.0.21/2.4.0; the fixtures
assert them on the pinned compiler and need a green CI run before the lane is closed.

## Deviations from Plan

- RED was verified but not committed separately: the orchestrator required a single commit including this SUMMARY.
- `ExtensionOperatorAliasMapperTest` and `UnsupportedFeatureSkipAcceptanceTest` did not pin the non-last refusal
  (grep found no match), so they were not touched.
- The abstract-member trailing vararg also moves to `Array` (decision D-3c); this is in `FunctionMapping.kt`, inside
  the lock.

## Self-Check: PASSED
