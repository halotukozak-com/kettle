---
phase: 48-configuration-cache-full-gate-fix-speed-05
plan: 01
subsystem: infra
tags: [gradle, configuration-cache, gradle-testkit, gradlerunner, maven-resolution, sbt]

# Dependency graph
requires:
  - phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache
    provides: "The measured failure of every wrapping shape around kettleConsumerTool, and the deferred item this plan closes"
  - phase: 26-foundation-spikes-sbt-mill-scope-lock
    provides: "SbtToolClasspathIsolationProbeTest and its FC-1.2 isolation guarantee, the sole consumer of the removed property"
provides:
  - "kettle-gradle-plugin no longer resolves dev.kettle:kettle-consumer by Maven coordinate at configuration time"
  - "ConsumerToolClasspathResolver: GradleRunner-backed, test-execution-time resolution of the same coordinate"
  - "ConsumerToolClasspathResolverTest: first real coverage of the sbt fallback tool-classpath route"
  - "A pristine-tree transcript proving whole-project CC store, reuse, and reuse across a real publish"
affects: [48-02, 48-03, 48-04, blanket-gate, configuration-cache]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Resolve build-local Maven coordinates from a nested GradleRunner build at test-execution time, never from a Configuration reachable from cached task state"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ConsumerToolClasspathResolver.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ConsumerToolClasspathResolverTest.kt
    - .planning/phases/48-configuration-cache-full-gate-fix-speed-05/evidence/48-01-tool-classpath-resolver.txt
    - .planning/phases/48-configuration-cache-full-gate-fix-speed-05/evidence/48-01-fresh-tree-cc.txt
  modified:
    - kettle-gradle-plugin/build.gradle.kts
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtToolClasspathIsolationProbeTest.kt

key-decisions:
  - "Implemented fix (C): delete kettleConsumerTool entirely rather than re-source its classpath — SC1's intent, not its literal example"
  - "Fix (D) (project(\":kettle-consumer\")) rejected on CONTEXT's isolation constraint, not on effectiveness"
  - "Also deleted the orphaned project-level repositories{} block; the settings-level mavenCentral() applies again"
  - "No fallback to a directory glob in the resolver — a glob misses 9 of the 15 closure jars"

patterns-established:
  - "Execution-time coordinate resolution via a throwaway nested GradleRunner build, reading an absolute-path-per-line output file"
  - "A test that asserts named external jars (asm, kotlin-metadata-jvm) to prove a transitive closure is real, not a directory listing"

requirements-completed: []

# Metrics
duration: 38min
completed: 2026-09-22
---

# Phase 48 Plan 01: Configuration-Cache Full-Gate Fix Summary

**Deleted `kettleConsumerTool` and its orphaned `repositories {}` block from `kettle-gradle-plugin`, moved the `dev.kettle:kettle-consumer` resolution into a GradleRunner-backed test-time resolver, and proved on a pristine tree that the whole project's `check --configuration-cache` now stores and reuses an entry — including across a real snapshot publish.**

## Performance

- **Duration:** 38 min
- **Started:** 2026-09-22T16:37:00Z
- **Completed:** 2026-09-22T17:15:00Z
- **Tasks:** 2
- **Files modified:** 7 (3 modified, 4 created)

## Accomplishments

- The root cause is gone from the build, not re-wrapped: zero occurrences of `kettleConsumerTool`, zero occurrences of `consumerTool.classpath` and zero project-level `repositories {` blocks remain in `kettle-gradle-plugin/build.gradle.kts`, with `dependsOn(kettleTestRepoPublishTasks)` and the other four `jvmArgumentProviders` entries byte-unchanged.
- `ConsumerToolClasspathResolver` performs the same coordinate resolution against the same published POM in the same repo, from a throwaway nested Gradle build, at the moment the artifact exists. The hand-run probe resolved the real **15-jar** closure, 9 entries of which are not published `dev.kettle` modules (`asm`, `asm-tree`, `kotlin-metadata-jvm`, `kotlin-stdlib`, `annotations`, `tasty-core_3`, `tasty-query_3`, `scala3-library_3`, `scala-library`).
- The never-before-exercised sbt fallback route has its first real test: 4 tests, 0 failures, 0 errors, **0 skipped** (read from the JUnit XML, from a cleared results directory).
- On a pristine `git archive HEAD` copy with zero jars in `build/`, `./gradlew check --configuration-cache --dry-run` — the exact invocation that died in 3 s with `Configuration cache entry discarded due to serialization error.` — now prints `Configuration cache entry stored.` with 0 problems and 0 discards, and the next identical invocation prints `Reusing configuration cache.` with zero `no cached configuration is available` lines.
- Reuse survives a **real** publish: two `--rerun-tasks` publishes rewrote `maven-metadata.xml` (md5 `0a101c05…` → `94b6d524…`) and added `kettle-consumer-0.1.0-20260922.165900-2.jar`, and the same `check` invocation still reused the entry. This is what Phase 45's deferred item 2 recorded as impossible.
- `SbtToolClasspathIsolationProbeTest` still passes with its isolation guarantee intact: 2 tests, 0 failures, 0 skipped, and its re-recorded evidence header still reads `usedFallback=false` — the FC-1.2 `asm` / `kotlin-metadata` assertions ran, as they always have, against sbt's own `show kettleToolClasspath` output.

## Task Commits

1. **Task 1: Delete kettleConsumerTool from the build and resolve the coordinate at test time instead** — `db36e54d` (fix, TDD)
2. **Task 2: Prove on a pristine tree that the whole project stores and reuses a configuration-cache entry** — `203cc055` (test)

## Files Created/Modified

- `kettle-gradle-plugin/build.gradle.kts` — 42 lines deleted: the project-level `repositories {}` block with its 23-line comment, the `kettleConsumerTool` configuration with its GROUND TRUTH comment, its dependency, its `inputs.files`, its `files(...)` capture and its `jvmArgumentProviders` entry
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ConsumerToolClasspathResolver.kt` — writes a throwaway single-project build into a work dir and runs `writeToolCp` with GradleRunner, returning one absolute path per line; no `lenient`, no glob fallback
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ConsumerToolClasspathResolverTest.kt` — four assertions: >= 10 real files on disk, exactly one `kettle-consumer-*.jar`, `asm-*.jar` + `kotlin-metadata-jvm-*.jar` present, and a bad version throws instead of returning an empty list
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt` — `CONSUMER_TOOL_CLASSPATH_PROPERTY`, `consumerToolClasspath()` and the now-unused `java.io.File` import deleted
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtToolClasspathIsolationProbeTest.kt` — the fallback branch calls the new resolver; `resolveToolClasspath`'s KDoc updated to describe what it now does
- `.planning/phases/48-.../evidence/48-01-tool-classpath-resolver.txt` — removed sites, RED, GREEN, the 15-jar closure, the XML counts
- `.planning/phases/48-.../evidence/48-01-fresh-tree-cc.txt` — pristine store, reuse, reuse-after-publish

## Decisions Made

**SC1's wording tension, stated rather than papered over.** ROADMAP SC1 reads, verbatim:

> 1. `kettleConsumerTool`'s classpath is sourced in a way that does not depend on execution-time
>    resolution of a published Maven coordinate from `build/kettle-test-repo` (e.g. a file collection
>    captured at configuration time, or an explicit dependency on the already-built project output) —
>    named and implemented as a real, working fix, not a workaround that masks the symptom.

Fix (C) takes **neither** of SC1's two named example routes: it *deletes* `kettleConsumerTool` rather than sourcing its classpath differently. It satisfies SC1's underlying **intent** — after this plan there is no execution-time-only Maven-coordinate resolution captured in any cached task state anywhere in the build, which is the property SC1 exists to secure — by removing the construct instead of re-plumbing it. Plan 48-04 carries this paragraph into `48-GATE-EVIDENCE.md`'s SC1 section.

**Fix (D) — `add("kettleConsumerTool", project(":kettle-consumer"))` — was considered and rejected on 48-CONTEXT.md's own constraint, never as non-working.** 48-RESEARCH.md measured it working end to end (CC stores on a fresh checkout, CC is reused on the next run, identical resolved artifact set) and measured that CONTEXT's classpath-leak fear does not in fact materialise for it. It is rejected anyway, on this stated constraint:

> Must preserve `SbtToolClasspathIsolationProbeTest`'s isolation guarantee (FC-1.2) — the fix must not
> accidentally turn `kettleConsumerTool` into a project dependency that would leak Kettle's own build
> classpath into the isolated classpath-resolution test this configuration exists to support.

**Deleted the orphaned project-level `repositories {}` block too.** It existed solely to feed `kettleConsumerTool`, and its own comment documented that adding it forced `mavenCentral()` to be repeated because a project-level block makes Gradle ignore settings-level `dependencyResolutionManagement`. With it gone, `settings.gradle.kts`'s `dependencyResolutionManagement { repositories { mavenCentral() } }` applies to this project again; `:kettle-gradle-plugin:compileKotlin` and `:compileTestKotlin` were confirmed green with `--rerun-tasks`, and Gradle's standing `The project declares repositories, effectively ignoring the repositories you have declared in the settings.` warning is removed.

**No fallback to a directory glob in the resolver.** A resolution failure surfaces as GradleRunner's own exception. A glob over `build/kettle-test-repo` would return only the published `dev.kettle` jars and silently drop 9 of the 15 closure entries — the same silent-empty-classpath failure mode `artifactView { lenient(true) }` produces. Test 4 pins the loud-failure behaviour, and the verification independently asserts the resolver source contains no `lenient`.

**Three assertions share one nested build.** Tests 1-3 read a single lazily-computed resolution; only test 4 (the bad-coordinate case) drives its own. This keeps the cost the new test adds to every `check` invocation to two nested builds rather than four.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

- The plan's Step 5 hand-probe snippet derives the version from `gradle.properties`, which does not carry a `version=` key in this repo. Read the real published version off `build/kettle-test-repo/dev/kettle/kettle-consumer/` instead (`0.1.0-SNAPSHOT`) — a transcript-mechanics detail, no code impact.
- The plan's Task 2 Step 4 asks for a `maven-metadata.xml` checksum "before/after" a single publish, but on a pristine tree there is no "before" file at all (`build/` does not exist). Ran **two** real `--rerun-tasks` publishes so the rewrite is a genuine md5 comparison (`0a101c05…` → `94b6d524…`) rather than a file appearing from nothing. Both publish exits were 0; the transcript records both.
- Pitfall 6 (stale evidence directories) did not fire: the real `SbtToolClasspathIsolationProbeTest` run rewrote Phase 26's `26-02-fc1*` evidence files byte-identically, so `git status` stayed clean without any cleanup.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plans 48-02 (SC2, forced execution with `--rerun-tasks`), 48-03 (SC3, both gate legs) and 48-04 (SC4 + bookkeeping) have a committed, measured foundation.
- `ConsumerToolClasspathResolverTest` now joins every `check` invocation in `:kettle-gradle-plugin`'s `test` source set — expected in 48-02's and 48-03's task graphs, not a contaminant. It adds roughly 9 s of test time.
- No bookkeeping edit was made: `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` and `.planning/STATE.md` are untouched, and SPEED-05 remains `[ ]`. Both are 48-04's alone.

---
*Phase: 48-configuration-cache-full-gate-fix-speed-05*
*Completed: 2026-09-22*

## Self-Check: PASSED

All 5 claimed files exist on disk; both claimed commits (`db36e54d`, `203cc055`) exist in the repository;
`.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` and `.planning/STATE.md` are unmodified and SPEED-05 is
still `[ ]` / `Pending`.
