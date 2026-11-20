---
phase: 207-arrow-value-01-value-class-direct-position
plan: 03
subsystem: mapper, tasty-emitter
tags: [value-class, generic, nullable, direct-box-bridge]
requirements: [ARROW-03]
pr: https://github.com/halotukozak-com/kettle/pull/257
commits: [887a8ed0f red fixtures, efb4cc4ea red unit tests + model flag, 628b7a310 fix]
---

# Phase 207 Plan 03: nullable generic value class over a reference underlying Summary

A function returning a nullable generic value class over a non-null reference type (`Nel<T>?` over `List<T>`) now derives and runs; the bridge passes null through and boxes only a non-null host result.

## Measured descriptor (task 1)

kotlinc: `fun <T> Iterable<T>.toNelOrNull(): Nel<T>?` -> `(Ljava/lang/Iterable;)Ljava/util/List;`, `List<T>.wrapOrNull()` -> `(Ljava/util/List;)Ljava/util/List;`. Return erases to the nullable underlying type. A class member is mangled (`wrap-qzx1rmY`) with the same erased descriptor. Receiver and parameter positions of `Nel<T>?` also erase to `List` under a mangled name (`sizeOrZero-FY--3Hc (Ljava/util/List;)I`), so they would need unbox with a null guard too.

## Scope decision

Fixed: return position only (all five S3 declarations are returns), for top-level functions, extension functions and class members that are not value-class members. Receiver and parameter positions measured as erased but are NOT lifted (stay refused; unit test pins it). Not lifted: suspend, abstract, value-class members.

## Changes

- `FunctionMapping.kt`: `isNullableBridgedGenericValueClass`, `representsGenericValueClassReturn`; KDoc of `isBoxedGenericValueClass` describes the split.
- `FunctionMappingErasure.kt`: return gate uses the new predicate; `directBridgeReturn` plus new `directBridgeReturnNullable`; bridge underlying recorded.
- `Scala3DefDef.directBridgeReturnNullable` (model), `DirectBoxBridge.returnNullable` (spec, builder, sidecar token `nullreturn`), `emitBoxReturn` emits DUP/IFNULL/box-impl/GOTO/POP/ACONST_NULL.
- Fixtures: `generic-vc-nullable-reference-return` and `-jar` (Iterable/List/Set receivers, primitive type argument, class member; null and boxed results).

## Plan staleness

`bridgesOrKeepsBox` does not exist; the gates are `isBoxedGenericValueClass`, `representsGenericValueClass` and `genericValueClassBridgeable(ownerIsValueClass)`. Plan file list lacked model, spec, builder and codec files; the null flag needed them. Extension functions need `f(x)()` in Scala. Kotlin collections cross as `java.util` (use `asJava`).

## Verification (all 0 failures, 0 errors, 0 skipped)

Fixture factory by `-Pkettle.fixtureFilter`: `generic-vc` 28 (the 2 new, 02 fixtures and `unsup151-62`/`66` generic-vc controls), `generic-value-class-refusal` 11, `value-class` 54, `resultvc` 5, `unsup151-` 270. Unit: ValueClassMappingTest 80, GenericValueClassBridgeTest 14, DirectBoxBridgeRuntimeBackingSpecTest 18, RuntimeBackingSpecTest 93, ValueClassMemberBridgeRuntimeBackingTest 26. ktlintCheck and detekt (main, test, testFixtures, redPathCheck) pass.
Red first: fixtures failed with the value-class refusal warnings; mapper and emitter tests failed on behavior before the fix.

## Not verified

Other Scala/Kotlin legs and the rest of the suite (CI); real arrow-core consumer lane not re-measured; docs/guide/unsupported-constructs.md left for the closure plan.
