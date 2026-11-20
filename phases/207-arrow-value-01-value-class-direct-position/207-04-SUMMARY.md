---
phase: 207-arrow-value-01-value-class-direct-position
plan: 04
subsystem: fixtures (no production change)
tags: [value-class, generic, override, abstract]
requirements: [ARROW-03]
pr: https://github.com/halotukozak-com/kettle/pull/260
commits: [545e3ee1b pin fixtures]
---

# Phase 207 Plan 04: abstract parameter and override return Summary

Measurement decided both shapes. The override return (jackson) is already derived on main; the abstract parameter (S4) is not liftable without a model and surface change and stays refused, proposed as an intended negative.

## Measured descriptors

- `arrow-core-jackson` and `arrow-core-jackson2` 2.3.0: `public final class NonEmptyListDeserializer extends StdDeserializer<NonEmptyList<*>>`; `deserialize-L4fWQpE(JsonParser, DeserializationContext)Ljava/util/List;` plus synthetic bridge `deserialize(...)Ljava/lang/Object;` (ACC_BRIDGE, ACC_SYNTHETIC). Set variant: `deserialize-OZgIoXQ(...)Ljava/util/Set;`. Owner is final, not open. Signature attribute `List<Object>`.
- Deriving both real jars via `DerivedJarAssembler` on current main: `mapperUnsupported` empty, 0 skipped. The 2+2 census refusals no longer reproduce (lifted by the earlier return and member work; the override is a concrete member).
- `Accumulate.accumulateAll` (arrow-core-jvm 2.3.0): `public abstract RaiseAccumulate$Value accumulateAll-GZgkXh4(java.util.List<? extends Error>)`, descriptor `(Ljava/util/List;)Larrow/core/raise/RaiseAccumulate$Value;`. Used as an interface by Kotlin callers.

## Decision: S4 not lifted

A Scala implementor with a `Nel[Item]` parameter compiles to `(Lkettle/sample/Nel;)I`, never the mangled `(Ljava/util/List;)` interface method, so a Kotlin caller gets `AbstractMethodError`. No concrete host body exists for a bridge to call (the plan's premise). Backing it would need an erased Scala view (`java.util.List[Item]`, `@targetName` mangled) like the table-stakes value class path, plus a type-argument-substituted `valueClassUnderlying` (currently left in terms of the value class's own parameter `E`, and class type parameter names are not on `KTypeRef`) in both the IR and the metadata extractor. Proposed as an intended negative for user approval (1 declaration; entry-by-entry approval required). Abstract-function refusal stays pinned by `generic-value-class-refusal-abstract-function`.

## Fixtures

`generic-vc-override-return` and `-jar` (final class, abstract generic base, `Nel<*>` override return, run on the JVM). Green before any change: not red-first because no fix was needed; the abstract-param fixtures were written and verified red (value-class refusal warning in the source lane, `value collectAll is not a member` in the jar lane) and then removed since the shape is not lifted.

## Plan staleness

`bridgesOrKeepsBox` does not exist; the planned file list (FunctionMapping.kt, DirectBoxBridgeRuntimeBacking.kt, two tests) needed no edit.

## Verification (0 failures, 0 errors, 0 skipped; fixture factory with `-Pkettle.fixtureFilter`)

`generic-vc` 30 (includes unsup151-62/66 generic-vc controls and 207-01..03 fixtures plus the 2 new), `generic-vc-override` 2, `generic-value-class-refusal` 11, `value-class` 54, `unsup151-` 270. ktlintCheck and detekt (main, test, testFixtures, redPathCheck) pass.

## Not verified

Rest of the suite and other Scala/Kotlin legs (CI); the real consumer lane was probed through the existing derive assembler only, not the census script. ARROW-03 not ticked (multi-plan).
