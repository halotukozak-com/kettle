---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 08
subsystem: mapper
tags: [array, star-projection, wildcard, lift, kettle-model, kettle-mapper, kettle-tasty-emitter]
requires: [151-01, 151-02]
provides: kotlin.Array<*> lift (class b) as Array[? <: AnyRef]
affects: [kettle-model, kettle-mapper, kettle-tasty-emitter, kettle-compiler-plugin, kettle-metadata-frontend]
key-files:
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedClassMappingTest.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-08-* (4 folders)
metrics:
  completed: 2026-11-12
---

# Phase 151 Plan 08: lift APPLIED_GENERIC_TYPE (Array<*>) Summary

A star-projected `kotlin.Array<*>` now derives as `scala.Array[? <: AnyRef]`, which erases to `Object[]` exactly like Kotlin. Both front ends emit a sealed wildcard element, the mapper maps it, and the pickler writes it as a `TYPEBOUNDStpt(Nothing, AnyRef)` type argument (`TYPEBOUNDS` in semantic positions), the shape measured in the spike.

## What changed

- Model (additive, sealed): `KTypeRef.Shape` gains `Wildcard`; `KTypeRef.STAR_PROJECTION` is the wildcard element and `KTypeRef.arrayStarProjection` yields it only for `kotlin.Array`. `Scala3TypeRef` gains the `UpperBoundedWildcard(upperBound)` variant (`ANY_REF`, `ANY_REF_WILDCARD` constants); `JvmErasure` erases it to its upper bound, so `Array[? <: AnyRef]` is `[Ljava/lang/Object;`.
- Front ends: `IrModuleExtractor.toKotlin` and `MetadataTypeMapperImpl.typeArgumentsOf` substitute the wildcard for the star of `kotlin.Array` before the existing variance-based substitution. The metadata path needed the simple name added to its `ResolvedTarget` because `kotlin/Array` is a built-in that never resolves to a `KmClass`. Other star projections behave as before.
- Mapper: the arity refusal is gone; `toScala3` maps the wildcard and keeps a `check` (internal invariant, `IllegalStateException`) that `kotlin.Array` carries one argument. `UnsupportedConstruct.APPLIED_GENERIC_TYPE` now has no raise site: `git grep -n APPLIED_GENERIC_TYPE -- '*/src/main/*'` shows only the enum declaration in `UnsupportedFeature.kt`.
- Pickler: wildcard case in `typeRefFunction` and an `error` branch in `qualifierFunction`; every argument path (tree, semantic, self-aware) reaches it through `typeRef`.
- Tests: `Scala3TypeMappingTest` arity-refusal test replaced by four tests (star Array maps to `Array[? <: AnyRef]`, erases to `[Ljava/lang/Object;`, nested in `List`, zero-argument `Array` is an invariant failure); `JvmErasureTest` two descriptor tests; `Scala3TreePicklerTest` one TYPEBOUNDStpt-argument test; fixtures `unsup151-08-array-star-projection-{parameter,property}` with `-jar` derived-jar twins (all `expect=success`, `-Werror`).

## RED evidence (base source, captured before the change)

- `:kettle-mapper:test --tests '*Scala3TypeMappingTest*'` with the flipped assertion: 1 failed, `a star projected kotlin Array is representable` (the arity refusal returned a reason).
- Four fixtures with the production change reverted (patch applied in reverse in the worktree only): 4/4 fail with `kotlin.Array must carry exactly one type argument to map to scala.Array; got 0 [applied generic type; tracked as v1 representability limit]`, in plugin and derived-jar mode.

## GREEN evidence

- `:kettle-mapper:test` (full module), `:kettle-model:test` (full module): BUILD SUCCESSFUL. Parity: the only mapper tests changed are the Array arity test (replaced), the `toScala3 throws for an unrepresentable reference` and `a sealed class with an unmappable nested subclass` tests (both used a zero-argument `kotlin.Array` as their stand-in unrepresentable type; repointed to a generic value class), everything else unchanged and green. No separate pre-change full-suite run was made; the base state is the pinned, CI-green master.
- `:kettle-tasty-emitter:test --tests '*Scala3TreePicklerTest*' --tests '*JvmDescriptorsTest*'` green; `:kettle-compiler-plugin:compileTestKotlin`, `:kettle-metadata-frontend:compileTestKotlin` green (offline, force36 init script).
- Fixtures: 4/4 pass in plugin and derived-jar mode on the compiler-plugin test task's pinned toolchain (scalac 3.9.0), run with only the new folders present in the worktree (the other 418 were set aside in the worktree only, never committed).

## Deviations from Plan

**1. [Rule 3 - compile blocker] `SealedHierarchySynthesis.kt` and `NestedClassMappingTest.kt` edited.** The new sealed `Shape` variant made `KTypeRef.jvmInternalName`'s `when` non-exhaustive (added `KTypeRef.Wildcard` to the empty-package branch). `NestedClassMappingTest` used a bare `kotlin.Array` as its "genuinely unrepresentable" bound, which is now an invariant failure; repointed to a generic value class. Neither file is locked by another plan.

**2. [Scope] Fixture drops the plan's `fun <T> f(a: Array<*>, b: Array<T>)` shape.** Kotlin erases `Array<T>` to `Object[]`, while the existing mapping spells it `Array[T]`, which Scala erases to `Object`: the first run of such a fixture failed with `NoSuchMethodError: both(Object[], Object)`. That is a pre-existing gap for `Array<T>` with a type-parameter element, independent of this lift (it did not involve a star projection). The fixture keeps `Array<*>` next to `Array<String>`, which works. The mapper test for the wildcard nested inside a generic stays.

**3. Single commit.** Per the orchestrator RED and GREEN are one commit; the RED evidence above was captured beforehand.

**4. No arity-control fixture.** Kotlin cannot express a `kotlin.Array` of arity other than one, so no refusing sibling exists; the invariant is covered by a unit test.

## CI-PENDING

- Real-library proof (kotest-assertions-core `APPLIED_GENERIC_TYPE` 1 to 0, no other category moves): not run locally (heavy consumer proof, network). Command: `./gradlew --offline --init-script <force36> :kettle-testkit:test --tests '*KotestAssertionsCoreRealLibraryConsumerProofTest*'` with a cleared `~/.kettle/consumer-cache`. Unmeasured: whether the Array parameter in that library maps cleanly or surfaces a different category.
- Full `PluginDeriveFixtureFactoryTest` (all folders), `kettle-metadata-frontend` and `kettle-compiler-plugin` full suites, `ArrowModuleCompileSmokeTest`: CI. The Kotlin-side `Object[]` descriptor claim is local-kotlinc ground truth, confirmed on the pinned toolchain by the fixtures' own runtime result in CI. `ARROW-COVERAGE-BASELINE.md` is untouched (closing plan).

## What still fails after this lands

- `APPLIED_GENERIC_TYPE` is no longer raised anywhere; the closing plan can retire the constant once CI is green.
- Star projections of other generics keep today's behavior (substitute where sound, else the arguments are dropped).
- `Array<T>` with a type-parameter element erases to `Object` on the Scala side versus `Object[]` in Kotlin (descriptor mismatch for Scala callers); unchanged by this plan and not an `UnsupportedConstruct`.

## Known Stubs

None.

## Threat Flags

None. A jar-supplied star projection can only produce the fixed `AnyRef` wildcard, and the descriptor is asserted as `[Ljava/lang/Object;`.
