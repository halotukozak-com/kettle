---
phase: 25-shared-consumer-support-extraction
plan: 01
subsystem: infra
tags: [gradle, kotlin, jar-classification, module-topology, consumer-support]

# Dependency graph
requires:
  - phase: 24-consumer-fidelity-hardening
    provides: "KettleDerivedJarTransform's three-signal Kotlin-runtime-jar denylist + carriesKotlinMetadata (24-03, measured against real Arrow / real kotlin-stdlib)"
provides:
  - "new kettle-consumer-support Gradle module (included + publishable, zero project-internal deps, checkConsumerSupportPurity gate)"
  - "dev.kettle.consumer.support.KotlinJarClassifier — the single canonical, tool-agnostic Kotlin-jar classifier (carriesKotlinMetadata + isKotlinRuntimeJar)"
  - "KotlinJarClassifierTest — 11 real hand-built-jar tests, no mocks, all three isKotlinRuntimeJar signals independently + carriesKotlinMetadata branches"
affects: [25-02, 25-03, sbt-delivery, mill-delivery, phase-27, phase-28]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "tool-agnostic support library: pure java.util.zip/java.nio.file, ZERO build-tool API deps, purity gate as tripwire"
    - "verbatim hoist before second copy: extract shared logic once, tool-agnostically, before a second build-tool integration copy-pastes it"
key-files:
  created:
    - kettle-consumer-support/build.gradle.kts
    - kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt
    - kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/KotlinJarClassifierTest.kt
  modified:
    - settings.gradle.kts
    - build.gradle.kts

key-decisions:
  - "KotlinJarClassifier is a verbatim hoist of KettleDerivedJarTransform's implementation (only reformatting + internal->public visibility differ) — not a re-derivation; the 24-03-measured denylist constants are byte-identical"
  - "Duplicate left in KettleDerivedJarTransform.kt on purpose — delegation + duplicate-deletion is 25-03's job; after this plan the classifier exists in both places, which is expected"

patterns-established:
  - "checkConsumerSupportPurity: mirrors :kettle-consumer's checkConsumerPurity four-classpath scan, denylist keyed on Gradle API artifact filenames (gradle-api-, gradle-test-kit-, gradle-installation-beacon-, gradle-core-api-, gradle-base-services-)"

requirements-completed: []

# Metrics
duration: 12min
completed: 2026-09-07
---

# Phase 25 Plan 01: Shared Consumer-Support Extraction Summary

**New tool-agnostic `kettle-consumer-support` module with `KotlinJarClassifier` — a verbatim, Gradle-free hoist of `KettleDerivedJarTransform`'s `carriesKotlinMetadata` + `isKotlinRuntimeJar` three-signal denylist, its own `checkConsumerSupportPurity` gate, and 11 real hand-built-jar unit tests.**

## Performance

- **Duration:** ~12 min
- **Started:** 2026-09-07T06:20:00Z
- **Completed:** 2026-09-07T06:32:17Z
- **Tasks:** 3
- **Files modified:** 5 (3 created, 2 edited)

## Accomplishments

- New `kettle-consumer-support` Gradle module: applies only `org.jetbrains.kotlin.jvm` + `jvmToolchain(21)`, ZERO `project(...)` dependencies, wired into `settings.gradle.kts` `include(...)` (grouped with the consumer-side modules) and root `build.gradle.kts` `publishableModules`.
- `checkConsumerSupportPurity` task registered and wired into `check` — four-classpath (`compile`/`runtime`/`testCompile`/`testRuntime`) artifact-filename scan that fails on any `gradle-api-` / `gradle-test-kit-` / `gradle-installation-beacon-` / `gradle-core-api-` / `gradle-base-services-` jar.
- `dev.kettle.consumer.support.KotlinJarClassifier`: verbatim hoist of `KettleDerivedJarTransform` lines 117-195 — 7 filename prefixes, `kotlin/Metadata` marker, the three manifest/module constants, both function bodies + `indexOfBytes`. `internal` → public, `java.io.File` import, no Gradle types.
- `KotlinJarClassifierTest`: 11 `@Test` methods, each building its own jar in a `@TempDir` via `ZipOutputStream` (no mocks). Covers all three `isKotlinRuntimeJar` signals independently (filename prefix loop, `Kotlin-Runtime-Component:` manifest line, `META-INF/kotlin-stdlib*.kotlin_module` entry), negative cases (real-shaped Arrow jar carrying `@Metadata` → still `false`; `scala3-library_3` name; non-existent file), and `carriesKotlinMetadata` true/false/no-class/non-existent/directory-entry branches.
- `./gradlew :kettle-consumer-support:build` green: `compileKotlin` + `test` (11 tests, 0 failures, 0 errors) + `checkConsumerSupportPurity` all pass.

## Task Commits

All three tasks committed as one atomic unit (the module does not build without all three files):

1. **Task 1-3: extract KotlinJarClassifier into new kettle-consumer-support module** - `383018c` (feat)

**Plan metadata:** (this commit) `docs(25-01): complete plan`

## Files Created/Modified

- `settings.gradle.kts` - added `"kettle-consumer-support",` to `include(...)`, immediately after `"kettle-consumer",`
- `build.gradle.kts` (root) - added `"kettle-consumer-support",` to `publishableModules` with the SHARE-01 rationale comment
- `kettle-consumer-support/build.gradle.kts` - new module build script + `forbiddenConsumerSupportArtifacts` denylist + `checkConsumerSupportPurity` task wired into `check`
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt` - the canonical classifier `object`
- `kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/KotlinJarClassifierTest.kt` - 11 real-jar-fixture tests

## Decisions Made

- Committed all three tasks as a single atomic commit rather than per-task: the module fails to build (and Task 1's `:help` / Task 2's `:compileKotlin` verifications are the only intermediate signals) until all three files exist, so a per-task commit series would contain non-building intermediate states.
- `metadataCarryingClassBytes()` test helper builds a byte array with a `CAFEBABE` prefix + an ASCII `Lkotlin/Metadata;` substring rather than a real compiled `.class` — the classifier only does a constant-pool byte scan for `kotlin/Metadata`, so a real kotlinc artifact is unnecessary and would reintroduce a build-tool/compiler dependency this module must not have.

## Deviations from Plan

**None - plan executed exactly as written.**

One trivial wording fix during Task 3: the test file's KDoc originally said "never a mock" which tripped the `grep -c 'mock\|Mockito\|mockk'` == 0 acceptance check; reworded to "no test doubles". Not a behavioural deviation.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `KotlinJarClassifier` is ready for 25-02 (cache-key logic extraction into the same module) and 25-03 (wire `KettleDerivedJarTransform` to delegate, then delete its duplicate).
- The classifier currently exists in BOTH `kettle-consumer-support` and `KettleDerivedJarTransform.kt` — this is expected and intentional until 25-03.
- `KettleDerivedJarTransform.kt` and the 5 frozen modules (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-metadata-frontend`, `kettle-consumer`) are byte-unchanged — verified via `git diff --exit-code` and `git status --porcelain`.

## Self-Check: PASSED

- `kettle-consumer-support/build.gradle.kts` — FOUND
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt` — FOUND
- `kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/KotlinJarClassifierTest.kt` — FOUND
- Commit `383018c` — FOUND
- `:kettle-consumer-support:build` — green (11 tests, 0 failures/errors; checkConsumerSupportPurity passes)
- `KettleDerivedJarTransform.kt` — unchanged
- Frozen modules — clean

---
*Phase: 25-shared-consumer-support-extraction*
*Completed: 2026-09-07*
