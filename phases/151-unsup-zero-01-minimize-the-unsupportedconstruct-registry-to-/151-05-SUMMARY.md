---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 05
subsystem: measurement
tags: [reified, census, evidence-only]
requires: [151-01]
provides:
  - reified marker census with NO-GO recommendation for bytecode-rewrite route (a)
key-files:
  created:
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-REIFIED-CENSUS.md
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-reified-census/
metrics:
  completed: 2026-11-12
---

# Phase 151 Plan 05: Reified marker census Summary

ASM scanner over eight real jars (Kotest, Ktor x3, Arrow, mockk, jackson-module-kotlin, koin) classifies every surviving `reifiedOperationMarker` by kind; the simple-marker share is 39.2 percent overall and 42.2 percent over the target libraries, so the recommendation is NO-GO for route (a).

## Results

- 413 marker-bearing functions (221 further methods are anonymous crossinline bodies); 162 SIMPLE.
- Marker kinds across functions: JAVA_CLASS 579, IS 64, AS 30, SAFE_AS 3, TYPE_OF 17, NEW_ARRAY 0, ENUM 0.
- Target libraries: 43 of 102 simple (42.2 percent); lenient 85 of 102 (83.3 percent). Both below 90 percent.
- ktor-server-core: 0 of 25 simple (13 TYPE_OF, 12 crossinline-lambda). Blocking counts from the sweep: Ktor 25, Kotest 4, sqldelight 1.
- recommendation: NO-GO.

## Deviations from Plan

None. The scanner reads jars via `java.util.zip.ZipFile` because it is a standalone throwaway under the phase directory, outside any module (no `kettle-util` dependency). The zero-marker TSVs for arrow-fx-coroutines and kotest-assertions-shared were not kept.

## What still fails after this lands

Nothing changes in production; the REIFIED_TYPE_PARAMETER refusal stands. Plan 09 must confirm the NO-GO with the user.

## Unverified

Marker facts come from the libraries' own compiler output; only jars present in the Gradle cache were scanned (no ktor-server-routing). No `src/main` change (diff empty).
