---
phase: 110-kotlin-2-1-gradle-wiring-parametrization
plan: 01
subsystem: build
tags: [gradle, kotlin-version-matrix, refactor]
requires: []
provides:
  - registerKotlinLineTestTask (kettle-compiler-plugin/build.gradle.kts)
affects:
  - kettle-compiler-plugin/build.gradle.kts
tech-stack:
  added: []
  patterns:
    - "One parametrized Gradle function (registerKotlinLineTestTask) replaces three hand-duplicated
      per-Kotlin-line blocks (mainKt<line>/testKt<line> source sets, resolutionStrategy pin, kctfork fixture
      probe, Test task) -- each line becomes a 4-argument call (line, compatSeamDirs, mainOptIns, testOptIns)."
key-files:
  created:
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt19-pre.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt20-pre.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt24-pre.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt19-post.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt20-post.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt24-post.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/refactor-equivalence.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/deferred-items.md
  modified:
    - kettle-compiler-plugin/build.gradle.kts
decisions:
  - "Measured fresh --rerun baselines before touching the build script, rather than trusting the stale
    2026-10-25 XMLs the plan itself flagged as untrustworthy -- the equivalence bar for this plan is
    identical pre/post per-testcase results, not zero failures."
metrics:
  duration: "~1h40m (3 sequential --rerun test runs per side, each ~10-12 min, plus gates)"
  tasks_completed: 3
  tasks_total: 3
  commits: 3
  completed: 2026-11-04
---

# Phase 110 Plan 01: Gradle-Wiring Parametrization Refactor Summary

Collapsed `kettle-compiler-plugin/build.gradle.kts`'s three hand-duplicated per-Kotlin-line blocks
(`mainKt19`/`testKt19`, `mainKt20`/`testKt20`, `mainKt24`/`testKt24`) into a single parametrized
`registerKotlinLineTestTask(line, compatSeamDirs, mainOptIns, testOptIns)` function plus three 4-argument
call sites, and proved empirically -- via fresh, freshness-checked, one-at-a-time `--rerun` runs on both
sides of the refactor -- that nothing about the resolved dependency graph or any line's test outcomes
changed.

## What Changed

`kettle-compiler-plugin/build.gradle.kts` lost ~273 lines of duplicated per-line wiring (three copies each
of: a `resolutionStrategy.eachDependency` pin, a `detachedJarProbe` fixture configuration, `mainKt<line>`/
`testKt<line>` source-set creation and `associateWith`, per-compilation opt-ins, the ledger reads, the
per-line `dependencies{}` lines, and the `tasks.register<Test>("testKt<line>")` block) and gained ~132 lines:
one `registerKotlinLineTestTask` function containing that same wiring parametrized by `line`, plus three
short call sites:

```kotlin
registerKotlinLineTestTask(line = "19", compatSeamDirs = listOf("compatPre22", "compatKt19"),
    mainOptIns = emptyList(), testOptIns = emptyList())
registerKotlinLineTestTask(line = "20", compatSeamDirs = listOf("compatPre22", "compatKt20"),
    mainOptIns = listOf(unsafeDuringIrConstructionOptIn), testOptIns = listOf(unsafeDuringIrConstructionOptIn))
registerKotlinLineTestTask(line = "24", compatSeamDirs = listOf("compatKt24"),
    mainOptIns = listOf(unsafeDuringIrConstructionOptIn),
    testOptIns = listOf(unsafeDuringIrConstructionOptIn, compilerConfigurationInternalsOptIn))
```

The function reads `kettleKotlinLine<line>Version` via `findTypedProperty<String>`, resolves the
`kctfork-core-kt<line>` catalog alias through `VersionCatalogsExtension` (a computed-name lookup, since
type-safe `libs.kctfork.core.ktNN` accessors cannot be built from a string), and reads
`kotlin-line-exclusions/kt<line>.txt` through the existing `readKotlinLineLedger`. It is placed after
`tasks.test { configureKettlePluginTest() }` and before `testAllKotlinLines`, since the eager call sites need
`knownLedgerCategories` already initialized. The two opt-in marker strings
(`unsafeDuringIrConstructionOptIn`, `compilerConfigurationInternalsOptIn`) were promoted to script-level
`val`s and reused on both the default `main`/`test` compilations and the per-line calls, removing the only
other duplicated literal. `testAllKotlinLines` (`dependsOn("test", "testKt19", "testKt20")`) is untouched --
confirmed by an empty `git diff` over that block.

This plan deliberately does NOT add the Kotlin 2.1.x line (plan 02's job) and does not touch
`kotlin-line-exclusions/*.txt`, docs, CI, the root build script, `buildSrc`, `gradle.properties`, the version
catalog, `kettle-compiler-plugin/src/**`, or `kettle-testkit/**` -- confirmed by an empty
`git diff --stat` over all of them across this plan's three commits.

## Evidence: Fresh Baselines and Identical Post-Refactor Results

Pre-refactor (unmodified build script, base commit `c4630f8f`), fresh `--rerun`, one line at a time:

| Line | BUILD | TOTAL |
|------|-------|-------|
| testKt19 | FAILED in 9m 54s | tests=579 failures=2 errors=0 skipped=0 |
| testKt20 | FAILED in 9m 29s | tests=593 failures=2 errors=0 skipped=0 |
| testKt24 | SUCCESSFUL in 11m 32s | tests=666 failures=0 errors=0 skipped=0 |

Both `testKt19`/`testKt20`'s 2 failures are the same pre-existing `ResultValueClassRuntimeRoundTripTest`
pair (an `OrdinaryResult.kt` fixture parse error), matching the stale 2026-10-25 XML counts the plan's own
"Baseline facts" named -- re-measured fresh here, not trusted from the old file. Recorded in
`deferred-items.md`, not fixed (out of this Gradle-wiring plan's scope).

Post-refactor (after the `registerKotlinLineTestTask` commit `67ff1ffc`), fresh `--rerun`, one line at a
time:

| Line | BUILD | TOTAL | Per-testcase diff vs pre |
|------|-------|-------|---------------------------|
| testKt19 | FAILED in 9m 33s | tests=579 failures=2 errors=0 skipped=0 | EMPTY |
| testKt20 | FAILED in 9m 11s | tests=593 failures=2 errors=0 skipped=0 | EMPTY |
| testKt24 | SUCCESSFUL in 11m 57s | tests=666 failures=0 errors=0 skipped=0 | EMPTY |

Every run's `find ... -name 'TEST-*.xml' ! -newer <launch-marker>` freshness check printed `0`. The tree
fingerprint (`git diff HEAD -- . ':(exclude).planning' | shasum -a 256`, which covers only the pre-existing
unrelated `RuntimeBackingSpecBuilders.kt` edit) was
`ce5432ffc2c7eccc8543828d8e076a477d4ab7fa5c43a0b16f044c44024470d5` at every checkpoint across both the
pre- and post-refactor measurement windows -- that file compiled into every one of the six test runs here,
and its own diff never moved.

Additional refactor-safety gates, all green: `./gradlew :kettle-compiler-plugin:dependencies` output
identical pre vs post refactor (filtered diff printed nothing); `--dry-run` on all three `testKt<line>` tasks
stayed `BUILD SUCCESSFUL` with zero configuration-cache-problem lines; a `--rerun-tasks --no-build-cache`
compile of all eight touched compilations (`compileKotlin`/`compileTestKotlin` plus each per-line
`compileMainKt<line>Kotlin`/`compileTestKt<line>Kotlin`) was `BUILD SUCCESSFUL in 55s` with zero `^e: ` lines.

Full detail: `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/refactor-equivalence.txt`.

## Deviations from Plan

None -- plan executed exactly as written. The two pre-existing `ResultValueClassRuntimeRoundTripTest`
failures were anticipated by the plan's own "Baseline facts" section and handled exactly as it specified
(re-measured fresh, recorded in `deferred-items.md`, not fixed).

## Commits

- `1fee46d5` -- `test(110-01): record pre-refactor testKt19/20/24 baseline`
- `67ff1ffc` -- `build(110-01): wire Kotlin test-matrix lines through one parametrized function`
- `3701e686` -- `test(110-01): prove refactor leaves testKt19/20/24 results unchanged`

## Self-Check: PASSED

- `git cat-file -e 1fee46d5`, `git cat-file -e 67ff1ffc`, `git cat-file -e 3701e686` all resolve.
- All seven evidence/deferred-items files exist on disk under
  `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/`.
- `grep -c '^registerKotlinLineTestTask(' kettle-compiler-plugin/build.gradle.kts` = 3;
  `grep -c 'resolutionStrategy.eachDependency' kettle-compiler-plugin/build.gradle.kts` = 1.
- `diff evidence/testKt19-pre.txt evidence/testKt19-post.txt`, same for 20/24: all three empty.
- `git diff --stat c4630f8f..3701e686 -- docs .github build.gradle.kts buildSrc gradle.properties gradle kettle-compiler-plugin/kotlin-line-exclusions kettle-compiler-plugin/src kettle-testkit` is empty.
- `kettle-tasty-emitter/.../RuntimeBackingSpecBuilders.kt` remains uncommitted and untouched (same diff stat
  as at session start: 60 lines, 21 insertions / 39 deletions).
