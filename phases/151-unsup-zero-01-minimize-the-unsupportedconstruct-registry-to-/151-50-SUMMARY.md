---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 50
subsystem: mapper, metadata-frontend, compiler-plugin
tags: [reified, REIFIED_TYPE_PARAMETER, marker-scan]
requirements: [UNSUP-ZERO-01]
key-files:
  created:
    - kettle-compiler-plugin/src/main/kotlin/halotukozak/kettle/plugin/ir/ReifiedMarkerScan.kt
    - kettle-mapper/src/test/kotlin/halotukozak/kettle/mapper/ReifiedUnusedParameterMappingTest.kt
    - kettle-metadata-frontend/src/test/kotlin/halotukozak/kettle/metadata/ReifiedMarkerScanTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-50-*
  modified:
    - kettle-model/.../KotlinDecls.kt
    - kettle-mapper/.../FunctionMapping.kt
    - kettle-metadata-frontend/.../AsmClassFacts.kt, MetadataMemberExtractor.kt, MetadataClassExtractor.kt, MetadataModuleExtractor.kt
    - kettle-compiler-plugin/.../IrModuleExtractor.kt
---

# Phase 151 Plan 50: Marker-free reified lift Summary

A reified function whose host has no `Intrinsics.reifiedOperationMarker` call now derives as an ordinary generic function in both front ends; marker-bearing and unknown hosts keep the REIFIED_TYPE_PARAMETER refusal.

PR: https://github.com/halotukozak-com/kettle/pull/37 (branch feat/151-50-marker-free-reified, not merged).

Un-defer note (quoted from the plan): this plan UN-DEFERS the earlier decision (151-REIFIED-DECISION.md, "Superseded 2026-11-12": marker-scan lift deferred to the KType-macro milestone); marker-bearing functions, typeOf and crossinline bodies stay deferred to the KType-macro milestone.

## Commits

- b1ec0738a test (RED): model flag (inert), mapper test, scan test, 10 fixtures
- b95818dce feat (GREEN): scan in both front ends, mapper branch

## Evidence

- RED mapper: ReifiedUnusedParameterMappingTest 3 tests, 1 failure (marker-free case, "List should be empty but has 1 elements", the REIFIED_TYPE_PARAMETER refusal); the two refusal cases pass.
- RED scan: ReifiedMarkerScanTest did not compile (AsmClassFacts.hostHoldsReifiedMarker absent).
- GREEN mapper: 3/3. GREEN scan: 5/5; MetadataMemberExtractionTest 15/15.
- Fixtures (local, Kotlin 2.4 line, temporary FIXTURE_ONLY filter, not committed): 10/10 unsup151-50-*; marker-free single and two-params in both modes pass and match Kotlin-direct output (`hi-2`, `x/3`); controls refuse. A first IR scan using a visitElement override was measured wrong (controls not refused, 4 failures) and replaced. Existing reified fixtures (reified-*, gensig-a-reified, unsupportedskip, unsup151-17/19): 18/18. ReifiedTypeParameterAcceptanceTest, UnsupportedFeatureSkipAcceptanceTest, KettleTastyPipelineTest: 14/14. Plugin main compiles on lines 19, 20, 21, 22, 23, 24 (compileMainKt<L>Kotlin).

## Deviations

1. [Rule 3] The four plugin control fixtures needed a plain sibling function (greet): a fixture whose declarations are all refused emits no .tasty and the runner fails (same pattern as existing controls).
2. [Rule 3] IR scan lives in a new file ReifiedMarkerScan.kt (outside files_modified, same package, no other plan owns it). It overrides IrElementTransformerVoid visitCall, visitConstructorCall, visitClassReference, visitTypeOperator, visitFunctionReference: no visitor API is common to Kotlin 1.9 to 2.4, and a visitElement override is not reached on 2.4.
3. Conservative additions: (a) metadata scan treats a NEW of the class's own nested class as marker-bearing (crossinline and object bodies); (b) IR scan treats any call to a function with reified type parameters as marker-bearing even with a concrete type argument.

## Known limits / CI-PENDING

- Library hit counts (kotest-assertions-core, sqldelight-runtime, ktor-server-core) NOT measured: CI-PENDING.
- Parity (full :kettle-mapper:test and :kettle-metadata-frontend:test vs base) not run locally per orchestrator instruction: CI-PENDING.
- Fixtures on Kotlin lines other than the default were compile-checked only.

## What still fails after this lands

Marker-bearing reified functions: is-check, as-cast, `T::class.java`, `typeOf`, delegation to a marker-bearing reified function, crossinline bodies (KType-macro milestone). An unknown marker state also stays refused.
