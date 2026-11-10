---
phase: 136-v2-11-residual-mechanical-cleanup
plan: 04
subsystem: kettle-tasty-emitter tests
tags: [dedup, classloader, test-only]
requirements: [DEDUP-09]
key-files:
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt
metrics:
  completed: 2026-11-10
---

# Phase 136 Plan 04: URLClassLoader sites routed through urlClassLoaderOf

All 6 raw `URLClassLoader(` constructions in three kettle-tasty-emitter test files now call
`dev.kettle.util.urlClassLoaderOf([tmp], parent)`. Zero behavior change, no production API change.

## Commits

- 09a7e65d: ClassFileEditorTest (2 sites) and ModuleFacadeRuntimeBackingTest (1 site)
- 2b703f5a: RuntimeBackingPassTest (3 sites)

## Sites changed (before line, as located at execution)

- ClassFileEditorTest.kt:48 and :112, parent `ClassLoader.getPlatformClassLoader()`
- ModuleFacadeRuntimeBackingTest.kt:60 (`classpathLoader()`), parent platform loader
- RuntimeBackingPassTest.kt:561 (parent `null`, kept `null`), :716 and :1049 (parent platform loader)

`import java.net.URLClassLoader` kept in ClassFileEditorTest.kt (KDoc reference at line 100) and
ModuleFacadeRuntimeBackingTest.kt (return type annotation of `classpathLoader`).

## Verification

- Preflight: all three files clean in `git status`, mtimes older than 10 minutes.
- `./gradlew --no-daemon :kettle-tasty-emitter:compileTestKotlin`: BUILD SUCCESSFUL.
- DEDUP-09 grep `git grep -nE 'URLClassLoader\(' -- '*.kt' ':!.planning'` returns only
  `ClassLoading.kt:8` (the factory) and the KDoc mention in `DerivedStdlibSelfConsistencyTest.kt:57`.
- CI per-testcase comparison: CI pending (no push done by the executor); plan 136-05 must resolve before ticking
  DEDUP-09. DEDUP-09 is ticked by plan 136-05 (closing bookkeeping), not here.

## Deviations from Plan

None.
