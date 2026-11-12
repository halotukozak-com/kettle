---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 19
subsystem: mapper
tags: [nested-object, nested-enum, companion-hosting, NESTED_CLASS, NESTED_TYPE_REFERENCE]
requires:
  - phase: 151
    provides: companion hosting of nested class, interface and sealed-child object
provides:
  - nested object and nested enum class hosted in the outer's companion (no refusal)
  - NESTED_TYPE_REFERENCE cascade no longer fires for hosted nested types
affects: [151-23 closing plan (NESTED_CLASS retirement)]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
completed: 2026-11-12
---

# Phase 151 Plan 19: Nested object and nested enum class Summary

A nested `object` and a nested `enum class` (parameterised or not) now derive as members of the outer class's companion object, resolve to the Kotlin JVM classes `Outer$Registry` and `Outer$Mode`, and no longer cascade a NESTED_TYPE_REFERENCE refusal onto declarations that mention them.

## What changed

- `NestedClassRouting.kt`: the NESTED_CLASS refusal loop (`sealedChildObjects`) is gone. Every public nested object goes through the existing `mapObjectDef` plus the `Outer$Name` `jvmFacadeInternalName` override that sealed-child objects already used (Kotlin `Outer$Registry` with `INSTANCE` versus Scala `Outer$Registry$`). Every public nested enum goes through a new owner-aware enum mapping and is hosted as a `nestedClasses` / `nestedObjects` pair.
- `CompanionSynthesis.kt`: `mapEnumClass` is split into `mapEnumDecls(pkg, owner)` (root plus companion, entries and member types named owner-qualified when `owner` is set) and a thin wrapper that builds the top-level unit. Top-level behaviour is unchanged.
- `KotlinToScala3Mapper.kt`: `refusedNestedTypeNames` stays, but is now populated only when a nested object or enum fails its own mapping (the failure already carries its own diagnostic); the list is empty for every hosted nested type.
- `RuntimeBackingSpecBuilders.kt` (outside the plan's file list; no same-wave plan touches it): `nestedSpecsFor` emits an `EnumClass` backing spec for a hosted enum root, with root `Outer$Mode` and module `Outer$Mode$`. `EnumRuntimeBacking.kt` needed no change: it already resolves classes by internal name.

## TDD evidence

RED (before any main change, worktree at 1ebe92f3): all nine new plugin-derive folders failed, each on the refusal: `object kettle.sample.Outer.Registry: a Kotlin object nested in a class body is not representable ... [nested class; tracked as v1 representability limit]` (same text for enum class), and for the type-reference fixture additionally `function kettle.sample.Outer.flip: references kettle.sample.Outer.Mode, a nested enum class/object Kettle already refused ...`. Eight mapper tests failed on the refusals (log `p151-19-red-mapper.log`). The two controls that must pass on RED (internal nested object skipped silently, failed nested object still cascades) passed.

GREEN: mapper targeted tests green; all nine fixture folders pass locally through `PluginDeriveFixtureFactoryTest` (log `p151-19-fixtures-green1.log`).

## Tests added or flipped

- Fixtures (`unsup151-19-*`, plugin and derived-jar twins): `nested-object` (reg|7), `nested-enum` (exhaustive match, values, ordinal, valueOf: a,b|0|B), `nested-enum-param` (match over a parameterised enum: low,high|1), `nested-type-reference` (outer method with nested enum in its signature: B). Negative control `control-nested-object-reified-member`: the nested object derives but its reified member still refuses on its own (`expected.warnings` = `kind`).
- Mapper: `NestedObjectSealedChildTest` (non-sealed object hosted, undeclared object in sealed class hosted, nested enum hosted as root plus companion, constructor parameters kept, internal nested object skipped silently), `NestedClassMappingTest` (nested enum hosted), `NestedTypeReferenceRefusalAcceptanceTest` (references to hosted enums map; a nested object whose own mapping is refused still cascades), `UnsupportedFeatureRegistryTest` (nested object no longer refused).

## Parity (measured, not inferred)

| Module | Base 1ebe92f3 | After | Note |
|---|---|---|---|
| kettle-mapper | 471 tests, 0 failures, 0 errors | 474 tests, 0 failures, 0 errors | +3 net (new tests added, refusal tests replaced) |

`kettle-tasty-emitter` targeted (`*Enum*`, `*RuntimeBackingSpec*`, `*Nested*`, `*HierarchyLoad*`) green. `kettle-compiler-plugin` and `kettle-testkit` tests were not touched (fixture folders only).

## Real-library evidence

CI-PENDING. ktor-server-core (NESTED_CLASS 2 and NESTED_TYPE_REFERENCE 1 expected to 0), exposed-core (per-category change to record), testkit `DataObjectFixtureTest` and `Http4kConsumerProofTest` were not re-run locally (heavy consumer proofs need Maven Central and a cleared consumer cache; confirmed in CI by the orchestrator). The testkit assertions that no NESTED_CLASS / SEALED_HIERARCHY_NOT_EMITTABLE refusal remains stay valid as written.

CI confirmation (RULES section 5): the local derive ran on the repository's own build (scala3 3.9.0 forced); the nine folders are the committed CI-confirm for the (b) facts recorded in SPIKE-C (`Outer$Registry` versus `Outer$Registry$`, `Outer$Mode` on both sides).

## What still fails after this lands

- Parameterised enum property reads at runtime: `Outer.Level.HIGH.weight` compiles but throws `NoSuchMethodError: int kettle.sample.Outer$Level.weight()` (measured with a temporary probe, reverted). Matching, `ordinal`, `values` work. This is the pre-existing top-level parameterised-enum accessor gap (`EnumClass` backing has no plain-accessor spec), not specific to nesting; it is a liftable (b) shape that no listed plan covers, so the orchestrator should schedule an enum-accessor plan before the lane closes.
- Inner classes (single-level generic, multi-level, inside objects): unchanged INNER_CLASS refusals (plan 21).
- Sealed non-public child: unchanged (separate lane).
- A nested object or enum nested inside a hosted nested class, object or enum is not visited (only one nesting level is hosted); nothing is reported for it.
- Internal nested object / enum class: skipped silently as before.
- Enum constants NESTED_CLASS / NESTED_TYPE_REFERENCE are retained for the closing plan; NESTED_TYPE_REFERENCE is still raised for non-identifier path segments.

## Deviations from Plan

- [Rule 3] `RuntimeBackingSpecBuilders.kt` edited although not in `files_modified`: required to back the hosted enum (the nested spec walk had no enum branch). Checked against same-wave plan 18: no overlap.
- `EnumRuntimeBacking.kt` unchanged (no change was needed).
- The RED-alone commit could not be made: the commit script was refused by the permission system, so RED and GREEN are one uncommitted worktree state (see hand-back).

## Self-Check

Files and fixture folders listed above exist in the worktree; commit hash pending (not committed).
