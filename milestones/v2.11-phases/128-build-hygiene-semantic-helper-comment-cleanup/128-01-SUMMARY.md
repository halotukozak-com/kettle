---
phase: 128-build-hygiene-semantic-helper-comment-cleanup
plan: 01
subsystem: build
tags: [gradle, buildsrc, junit5, build-cache, kotlin-dsl]

requires: []
provides:
  - "fun Project.enableJUnit5ClassLevelParallelism() in KettleGradleHelpers.kt, called by kettle-mapper, kettle-metadata-frontend, kettle-model"
  - "fun Project.jdk21Launcher(): Provider<JavaLauncher> in KettleGradleHelpers.kt, called by kettle-runtime and kettle-coroutines-runtime"
  - "DeriveKettleJar annotated @CacheableTask, proven FROM-CACHE-restorable for both deriveStdlibJar and deriveCoroutinesJar"
affects: [128-04-gate]

tech-stack:
  added: []
  patterns:
    - "buildSrc Project extension functions for cross-module build-script duplication, matching the file's existing idiom (detachedJarProbe, kettleConsumerTool, resolvableProbe)"

key-files:
  created: []
  modified:
    - buildSrc/src/main/kotlin/KettleGradleHelpers.kt
    - buildSrc/src/main/kotlin/DeriveKettleJar.kt
    - kettle-mapper/build.gradle.kts
    - kettle-metadata-frontend/build.gradle.kts
    - kettle-model/build.gradle.kts
    - kettle-runtime/build.gradle.kts
    - kettle-coroutines-runtime/build.gradle.kts

key-decisions:
  - "Open Question 1 (research) closed by measurement: extensions.getByType<JavaToolchainService>() (the reified org.gradle.kotlin.dsl.getByType extension) compiles cleanly in buildSrc .kt sources against the pinned Gradle 9.8.2 -- no fallback to extensions.getByType(JavaToolchainService::class.java) was needed."
  - "Worktree-then-pathspec-checkout workflow used exactly as planned: all edits, compiles and Gradle runs happened in a detached worktree so the main tree's buildSrc was never half-edited while sibling wave-1 plans ran Gradle there."
  - "Two disclosed in-file comment trims landed as part of the same two commits (not a separate commit): DeriveKettleJar's and kettleConsumerTool's KDocs each lost a refactor-history sentence ('Was a byte-for-byte duplicate task type...' / '...a byte-for-byte duplicate configuration block in both before this extraction'), per kettle-code-comment-hygiene."

requirements-completed: [DEDUP-05, DEDUP-06, BUILD-01]

duration: 62min
completed: 2026-11-06
---

# Phase 128 Plan 01: Gradle Build-Script Dedup & DeriveKettleJar Cacheable Summary

**Consolidated the JUnit5 class-level-parallelism block and the JDK 21 launcher lookup into two buildSrc extension functions, and made DeriveKettleJar `@CacheableTask`, with the resolved test/launcher configuration of every affected module proven byte-identical before and after by one init-script probe.**

## Performance

- **Duration:** 62 min
- **Started:** 2026-11-06T07:19:00Z (approx, worktree creation)
- **Completed:** 2026-11-06T07:21:34Z (master smoke-check green)
- **Tasks:** 3/3 completed
- **Files modified:** 7

## Accomplishments

- `enableJUnit5ClassLevelParallelism()` now defined once in `KettleGradleHelpers.kt`; `kettle-mapper`, `kettle-metadata-frontend` and `kettle-model` each call it as a single top-level line, replacing their own 9-10 line `tasks.test { ... }` block. No `.gradle.kts` outside `KettleGradleHelpers.kt` contains the string `junit.jupiter.execution.parallel` anymore.
- `jdk21Launcher(): Provider<JavaLauncher>` now defined once; `kettle-runtime` and `kettle-coroutines-runtime` call `launcher.set(jdk21Launcher())` instead of each inlining `javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) }`. No `*.gradle.kts` in the repo contains `launcherFor` anymore.
- `DeriveKettleJar` is `@CacheableTask`. After `:kettle-runtime:clean`, `:kettle-runtime:deriveStdlibJar --build-cache` restores `FROM-CACHE`; same for `:kettle-coroutines-runtime:deriveCoroutinesJar` after its own `clean`. Both restored derived jars are non-empty (1584 and 1088 entries respectively) and both `derivation-report.txt` files are non-empty.
- An init-script probe (`$S/testcfg.init.gradle.kts`) measured the resolved `test` task's JUnit options class plus every `junit.jupiter.*` system property, and both derive tasks' launcher language version and installation path, across all 14 modules, before and after the edit. The two sorted outputs (`128-01-cfg-before.txt`, `128-01-cfg-after.txt`) are byte-identical (`diff` prints nothing).
- `kettle-model` (169 tests), `kettle-metadata-frontend` (152 tests) and `kettle-mapper` (445 tests) all pass with 0 FAIL/ERROR after the rewire, measured via fresh `--rerun` JUnit XML in the validating worktree.

## Open Question 1 Outcome (research)

`extensions.getByType<JavaToolchainService>()` — the reified `org.gradle.kotlin.dsl.getByType` extension — compiled on the first attempt in `buildSrc/src/main/kotlin/KettleGradleHelpers.kt` against the pinned Gradle 9.8.2 (`./gradlew help` in the worktree: `BUILD SUCCESSFUL in 54s`). No fallback to the Java-class-literal form (`extensions.getByType(JavaToolchainService::class.java)`) was needed.

## Task Commits

Each task was committed atomically, first validated in a detached worktree, then landed on master with a pathspec `git checkout <sha> -- <paths>` + commit:

1. **Task 1: buildSrc helpers + rewire 5 build scripts** - worktree validation commit `94fe1667`, landed on master as `7e525a43` (refactor)
2. **Task 2: DeriveKettleJar @CacheableTask + FROM-CACHE proof** - worktree validation commit `81c00cce`, landed on master as `50b86392` (refactor)
3. **Task 3: land both commits on master, remove worktree** - no new content commit (pathspec checkouts + the two commits above); worktree confirmed removed (`git worktree list` shows only the main tree)

**PLAN_BASE:** `e3552b0355f439e5c32cb7bd12d4dc2c0a8697bf` (HEAD before this plan started: `docs(128): create phase plan`)

**Worktree path (removed at close):** `$S/wt-128-01` where `$S` is this session's scratchpad directory.

## Files Created/Modified

- `buildSrc/src/main/kotlin/KettleGradleHelpers.kt` - added `enableJUnit5ClassLevelParallelism()` and `jdk21Launcher()` extensions after `resolvableProbe`; added 6 new imports; trimmed `kettleConsumerTool`'s KDoc refactor-history sentence
- `buildSrc/src/main/kotlin/DeriveKettleJar.kt` - added `@CacheableTask` annotation and its import; trimmed the class KDoc's refactor-history sentence
- `kettle-mapper/build.gradle.kts` - replaced the 10-line `tasks.test { ... }` block with `enableJUnit5ClassLevelParallelism()`
- `kettle-metadata-frontend/build.gradle.kts` - replaced the FIRST `tasks.test { ... }` block (of five) with `enableJUnit5ClassLevelParallelism()`; the other four fixture-provider blocks untouched (confirmed: `grep -c 'tasks.test {'` = 4 remaining)
- `kettle-model/build.gradle.kts` - replaced the 10-line `tasks.test { ... }` block with `enableJUnit5ClassLevelParallelism()`
- `kettle-runtime/build.gradle.kts` - replaced the inline `launcher.set(javaToolchains.launcherFor { ... })` with `launcher.set(jdk21Launcher())`; removed the now-unused `JavaLanguageVersion` import
- `kettle-coroutines-runtime/build.gradle.kts` - same launcher change and import removal as `kettle-runtime`

## Verification Evidence

**Config probe (before, HEAD `e3552b03`):**
```
LAUNCHER :kettle-coroutines-runtime:deriveCoroutinesJar 21 /usr/local/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home
LAUNCHER :kettle-runtime:deriveStdlibJar 21 /usr/local/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home
TESTCFG :kettle-mapper options=JUnitPlatformOptions {junit.jupiter.execution.parallel.config.strategy=dynamic, junit.jupiter.execution.parallel.enabled=true, junit.jupiter.execution.parallel.mode.classes.default=concurrent, junit.jupiter.execution.parallel.mode.default=same_thread}
TESTCFG :kettle-metadata-frontend options=JUnitPlatformOptions {junit.jupiter.execution.parallel.config.strategy=dynamic, junit.jupiter.execution.parallel.enabled=true, junit.jupiter.execution.parallel.mode.classes.default=concurrent, junit.jupiter.execution.parallel.mode.default=same_thread}
TESTCFG :kettle-model options=JUnitPlatformOptions {junit.jupiter.execution.parallel.config.strategy=dynamic, junit.jupiter.execution.parallel.enabled=true, junit.jupiter.execution.parallel.mode.classes.default=concurrent, junit.jupiter.execution.parallel.mode.default=same_thread}
(plus 10 other modules all printing an empty {} or no junit.jupiter.* keys, unchanged below)
```
**Config probe (after, helpers wired in):** byte-identical to the above (`diff before after` printed nothing — all 15 lines, including the 10 unaffected modules, matched exactly).

**FROM-CACHE log lines (second run, after `clean`):**
```
> Task :kettle-runtime:deriveStdlibJar FROM-CACHE
> Task :kettle-coroutines-runtime:deriveCoroutinesJar FROM-CACHE
```

**Module test counts (fresh `--rerun`, JUnit XML, in the validating worktree):**
- `kettle-model`: 169 PASS, 0 FAIL/SKIP
- `kettle-metadata-frontend`: 152 PASS, 0 FAIL/SKIP
- `kettle-mapper`: 445 PASS, 0 FAIL/SKIP

**Configuration cache:** `./gradlew :kettle-model:test --dry-run` reported 0 configuration-cache problems.

**Disclosed KDoc history trims** (comment-only, same files as the plan's own edits):
- `KettleGradleHelpers.kt`'s `kettleConsumerTool()` KDoc: removed "...a byte-for-byte duplicate configuration block in both before this extraction."
- `DeriveKettleJar.kt`'s class KDoc: removed "Was a byte-for-byte duplicate task type in both modules' own `build.gradle.kts` before this extraction."

## Deviations from Plan

None - plan executed exactly as written. Open Question 1 resolved in the direction the plan's primary path expected (no fallback needed).

## Requirements Note

DEDUP-05, DEDUP-06 and BUILD-01 are functionally complete per this plan's own evidence above. Per the plan's `success_criteria` and this phase's wave-1 bookkeeping rule, `.planning/REQUIREMENTS.md` is deliberately NOT ticked here — Plan 128-04 closes all three after the phase-wide gate re-runs the FROM-CACHE proof on both trees.

## Self-Check: PASSED

- `buildSrc/src/main/kotlin/KettleGradleHelpers.kt` exists on master and contains `enableJUnit5ClassLevelParallelism` and `jdk21Launcher`: FOUND
- `buildSrc/src/main/kotlin/DeriveKettleJar.kt` exists on master and contains `@CacheableTask`: FOUND
- Commit `7e525a43` (refactor(128-01): share JUnit5 parallelism and JDK 21 launcher via buildSrc helpers): FOUND in `git log`
- Commit `50b86392` (refactor(128-01): mark DeriveKettleJar cacheable): FOUND in `git log`
- `git worktree list` no longer lists `wt-128-01`: CONFIRMED
- `./gradlew help` in the main tree: `BUILD SUCCESSFUL`
