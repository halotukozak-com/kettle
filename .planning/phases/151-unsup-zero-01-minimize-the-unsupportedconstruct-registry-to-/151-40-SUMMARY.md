---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 40
subsystem: kettle-mapper, kettle-tasty-emitter
tags: [vararg, class-member, interface-member, case-companion, descriptor]
requires: [151-16, 151-18]
provides:
  - a concrete class or non-abstract interface member with a last vararg keeps the host Array descriptor (no NoSuchMethodError)
  - a data class companion member with a vararg is backed by a Seq-to-array forwarder (bare-argument call works)
affects: [kettle-mapper, kettle-tasty-emitter, kettle-compiler-plugin fixtures]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/VarargMappingTest.kt
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ClassMemberVarargMappingTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-40-class-vararg/ (and -jar)
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-40-interface-vararg-default/ (and -jar)
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-40-case-companion-vararg/ (and -jar)
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-40-control-object-vararg/ (and -jar)
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-40-MEASUREMENTS.md
requirements-completed: []
---

# Phase 151 Plan 40: class-member and case-companion vararg Summary

A Kotlin `class Bus { fun post(vararg tags: String) }` no longer derives a `Seq`-erased repeated parameter that throws
`NoSuchMethodError: Bus.post(scala.collection.immutable.Seq)`: the member is an `Array[String]` parameter with the host descriptor
`([Ljava/lang/String;)Ljava/lang/String;`. A data class companion member with a vararg now gets a forwarder instead of being skipped.

## Decision status

Adopted encoding per host kind (151-40-MEASUREMENTS.md): `encoding-class`, `encoding-object`, `encoding-interface` all `array-only`
(no companion extension). The user-suggested bare-vararg extension passed the scalac 3.9.0 `-Werror` rows for plain class, object, interface
and subclass hosts, but cannot be adopted inside this plan's locks (it needs a synthesized companion object def for classes without a
Kotlin companion, which lives in `NestedClassRouting.kt`, owned by a parallel plan, and a new forwarder direction in the backing) and fails
for generic inline receivers, repeated defaults and same-erasure collisions. It stays a follow-up candidate; the Array encoding is the
floor and revisable.

## What changed

- `FunctionMapping.kt`: a vararg is a repeated parameter only for a member whose owner gets a Seq forwarder (`seqForwarded`, true for top-level
  facade functions and object members). Class, interface and enum bodies pass `seqForwarded = false`, so their last vararg, reference or
  primitive, keeps `Array[T]` with `isVararg = false`. The now-unused `isPrimitiveArray` helper is removed. Objects are unchanged (control).
- `CaseClassRuntimeBacking.kt`: a companion forwarder with a repeated parameter is no longer skipped. It is looked up on the host with the host
  (Array) descriptor and its trailing Seq is copied into the host array via `ModuleFacadeRuntimeBacking.loadArgsBridgingTrailingSeq`
  (now `internal`; reference `ANEWARRAY`, primitive `NEWARRAY`). The case companion keeps its bare-argument `T*` call shape.
- No pickler, model or `NestedClassRouting.kt` / `KotlinToScala3Mapper.kt` edit.

## RED evidence

Against unmodified main code (`p151-40-red-mapper.log`, `p151-40-fixtures-red.log`):
- `ClassMemberVarargMappingTest`: 2 of 15 tests across the two vararg test classes failed (concrete class member and non-abstract
  interface member still `isVararg = true`); the controls passed.
- Fixtures: `unsup151-40-class-vararg(+jar)` failed with scalac `Found: Array[String] Required: String` (the Seq-shaped repeated parameter);
  `unsup151-40-interface-vararg-default(+jar)` the same; `unsup151-40-case-companion-vararg(+jar)` failed on the runtime-backing skip
  `kettle/sample/Item$.of has a repeated (vararg) parameter; Seq-to-array forwarding is implemented for module facades only; skipped`;
  `control-object-vararg(+jar)` passed. (The first fixture draft also had a Scala-side `List` vs `java.util.List` mistake, fixed before GREEN;
  the Array-vs-String mismatch is what remained at RED.)

## GREEN evidence

- 141 targeted `kettle-mapper` tests (`*VarargMappingTest*`, `*ClassMemberVarargMappingTest*`, `*ValueClassMappingTest*`, `*SuspendMappingTest*`,
  `*ContextParameterMappingTest*`, `*AbstractPropertyTargetNameTest*`, `*SealedHiddenChildMappingTest*`, `*DefaultArgument*`) 0 failures
  (`p151-40-green-mapper2.log`).
- Targeted `kettle-tasty-emitter` tests (`*RuntimeBackingSpecTest*`, `*ModuleFacadeRuntimeBackingTest*`, `*CaseClass*`,
  `*VarargOverloadDisambiguationTest*`) pass; `kettle-compiler-plugin` and `kettle-testkit` test sources compile (`p151-40-green-emitter.log`).
- All 8 `unsup151-40-*` fixtures pass locally through `PluginDeriveFixtureFactoryTest` with the other folders moved aside
  (`p151-40-fixtures-green2.log`). `expected.check` values were predicted from Kotlin semantics before the run and equal the run output.
- No full-suite parity run was done (policy: no full suites locally).

## CI-PENDING

CI-confirm (resolved only by a green CI run): descriptor and call-shape fixtures `unsup151-40-class-vararg`, `-class-vararg-jar`,
`-interface-vararg-default`, `-interface-vararg-default-jar`, `-case-companion-vararg`, `-case-companion-vararg-jar`,
`-control-object-vararg`, `-control-object-vararg-jar`. Real-library consumers with class-member varargs (http4k, kotlinx-collections-immutable,
arrow, ktor, mockk, sqldelight) were not re-run: heavy proofs are CI-only and any pinned expectation of a Seq-shaped class member there
would now see an Array parameter.

## What still fails after this lands

- Scala callers of a class, object-hosted-as-class or interface member write `bus.post(Array("a", "b"))`, not bare varargs (extension encoding
  not adopted; follow-up needs a plan that owns `NestedClassRouting.kt`).
- Abstract members and companion-relocated members keep the Array encoding of plan 16 (unchanged).
- The enum root and enum companion members get the Array encoding too (they pass `seqForwarded = false`), a call-shape change for a Scala caller.
- `KotlinToScala3Mapper.SCALA_PRIMITIVE_NAMES` is now unused (the file is outside this plan's lock); removable by whichever plan next owns it.

## Deviations from Plan

1. [Rule 3 - lock] Extension encoding not adopted for any host kind (see Decision status); Task 3's extension synthesis was therefore skipped.
2. [Deviation] The case-class companion keeps the bare `T*` shape and gets a Seq-to-array forwarder instead of the Array encoding the plan text
   names, because the companion members are mapped in the locked `NestedClassRouting.kt`; the `encoding-case-companion` line reads `array-only`
   (no extension). The user-visible result is strictly better (bare call works) and the host descriptor is hit.
3. [Process] One commit (RED and GREEN together) as instructed by the orchestrator instead of a separate RED commit.
4. `ModuleFacadeRuntimeBacking.loadArgsBridgingTrailingSeq` changed from `private` to `internal`.

## Threat model

T-151-40-01 (wrong descriptor / verifier error): the host descriptor is asserted by reflection in the class and interface fixtures; the
case-companion forwarder reuses the ASM-verified helper from plan 18. T-151-40-02: the extension was not adopted, so no member/extension
ambiguity is introduced. T-151-40-SC: facts are fixture-backed; CI-confirm open.

## Self-Check: PASSED
