---
phase: 23-gradle-artifact-transform-delivery-caching
plan: 03
subsystem: testing
tags: [gradle, artifact-transform, gradle-testkit, transform-cache, withTestKitDir, consumer-side-tasty, deliver-02]

requires:
  - phase: 23-gradle-artifact-transform-delivery-caching (plan 01)
    provides: "KettleConsumerGradlePlugin (dev.kettle.consumer) + KettleDerivedJarTransform (@CacheableTransform, @Input kettleVersion/scalaVersion) + KettleConsumerSampleProject nested-GradleRunner fixture (fixtureJar + scalaVersion parameter surface)"
  - phase: 23-gradle-artifact-transform-delivery-caching (plan 02)
    provides: "ConsumerTransformAcceptanceTest / ConsumerTransformSubstitutionControlTest — the both-legs compile+execute+TASTY acceptance path this plan's caching proofs build alongside"
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "ConsumerMain — the headless entry point whose own 'Kettle: derived ...' println is the transform-run print marker"
provides:
  - "ConsumerTransformCachingTest — DELIVER-02's four caching/incremental behaviours, each with an isolated-Gradle-user-home (GradleRunner.withTestKitDir) build: second-consecutive-build no-op, unrelated-source-touch no-op, dependency-jar content-hash-bump cache MISS, Scala-version @Input-parameter-bump cache MISS"
affects: [23-04, 23-05, phase-24]

tech-stack:
  added: []
  patterns:
    - "isolated-Gradle-user-home caching test: GradleRunner.create().withProjectDir(...).withTestKitDir(freshTempDir).forwardOutput() — a fresh @TempDir user home per scenario so the real global ~/.gradle/caches/.../transforms/ cannot mask a broken cache key"
    - "transform-run signal = markerCount(BuildResult.output) over ConsumerMain's own literal 'Kettle: derived' substring — no transform code change; zero on a cache hit, >=1 on a real execution"
    - "cache-MISS-on-jar-content-hash proof: bump a resolved fixture jar by appending one harmless zip entry via FileSystems.newFileSystem(jar:...) — same Money class, different @InputArtifact content hash — build A (original) then build B (bumped) sharing ONE isolated Gradle user home"
    - "cache-MISS-on-parameter proof: two fresh project dirs pointing at the IDENTICAL fixture jar but written with scalaVersion = 3.3.8 vs 3.8.4, sharing ONE isolated Gradle user home"

key-files:
  created:
    - "kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformCachingTest.kt"
  modified: []

key-decisions:
  - "Every scenario build runs `compileScala` (not a resolve-only task) — matches the proven 23-01/23-02 pattern where ConsumerMain stdout is confirmed forwarded into BuildResult.output; the second build of the no-op scenario is asserted UP_TO_DATE, the unrelated-touch scenario SUCCESS, but the marker-count assertion is what actually proves DELIVER-02"
  - "The bumped jar is a copy of the SAME resolved fixture jar with one extra META-INF/kettle-bump-marker.txt entry — a different content hash with an identical Money class, so the only variable is the @InputArtifact hash"
  - "The Scala-version scenario asserts BOTH builds show a marker (>=1) — a broken cache key that omitted scalaVersion as @Input would silently share one derived jar across the two legs and the SECOND build would show zero"
  - "Evidence is phrased as transform-cache invalidation, NOT a Zinc per-file incremental-granularity claim (that granularity was deliberately not measured this phase)"

patterns-established:
  - "ConsumerTransformCachingTest is a permanent regression guard for the (jar content hash, Kettle version, Scala version) cache-key triple — 23-04/23-05 run it unmodified"

requirements-completed: []

duration: ~20min
completed: 2026-09-06
---

# Phase 23 Plan 03: DELIVER-02 Caching / Incremental Proofs Summary

**`ConsumerTransformCachingTest` proves DELIVER-02's cache-key mechanics with four real, isolated-Gradle-user-home `GradleRunner` builds: a second consecutive build is a no-op (transform not re-run), an unrelated source touch is a no-op, a byte-different copy of the dependency jar is a cache MISS that re-runs the transform, and a differing `scalaVersion` `@Input` parameter is a cache MISS on an otherwise-identical jar — Gradle's own transform-output cache satisfies the `(jar hash, Kettle version, Scala version)` triple with zero hand-rolled caching.**

## Performance

- **Duration:** ~20 min
- **Completed:** 2026-09-06
- **Tasks:** 2
- **Files modified:** 1 (created, 0 production)

## Accomplishments

- **`ConsumerTransformCachingTest`** — one new test class, four `@Test` methods, all green together:
  1. **`a second consecutive build does not re-run the transform`** — `KettleConsumerSampleProject.write` → `compileScala` (isolated `@TempDir` Gradle user home). First build: `:compileScala` `SUCCESS`, marker count `>= 1`. Second consecutive build (no changes): `:compileScala` `UP_TO_DATE`, marker count **`0`** — the transform was served from the local transform cache, not re-executed.
  2. **`touching an unrelated source file does not re-run the transform`** — after a first build, write a new `Unrelated.scala` into the consumer source tree, rebuild. `:compileScala` `SUCCESS` (a new source exists) but marker count **`0`** — the transform's `@InputArtifact` (the jar) is unchanged, so it does not re-run even though the Scala compile does.
  3. **`a dependency jar content-hash change re-runs the transform for that jar`** — build project A against the original fixture jar (marker `>= 1`), then build project B against `bumpedCopyOf(...)` — the same jar with one extra `META-INF/kettle-bump-marker.txt` entry appended via `FileSystems.newFileSystem("jar:...")`, same `Money` class, different content hash — **sharing the same isolated Gradle user home**. Project B: `:compileScala` `SUCCESS`, marker count **`>= 1`** — the new content hash is a cache MISS, the transform re-runs for the changed jar.
  4. **`a Scala-version parameter change re-runs the transform`** — two fresh project dirs pointing at the **identical** fixture jar, one written with `scalaVersion = "3.3.8"`, one with `"3.8.4"`, **sharing the same isolated Gradle user home**. Both builds: `:compileScala` `SUCCESS`, marker count **`>= 1`** — the differing `scalaVersion` transform `@Input` parameter is a cache MISS even though the jar's content hash is identical (a broken cache key omitting `scalaVersion` would have shown `0` on the second build). This is DELIVER-02's "every derived jar regenerates" clause for a Scala-version bump.
- Every scenario uses `GradleRunner.withTestKitDir(freshTempDir)` so the real global `~/.gradle/caches/<version>/transforms/` (warm on any developer/CI machine) cannot mask a broken cache-key implementation.

## Observed facts (per `<output>` request)

- **Marker counts observed per scenario:**
  - No-op scenario: first build **1**, second build **0**.
  - Unrelated-touch scenario: first build **1** (not asserted exactly, `build()` return value discarded), post-touch build **0**.
  - Jar content-hash bump: build A **1**, build B (bumped jar, shared user home) **1**.
  - Scala-version bump: `3.3.8` build **1**, `3.8.4` build **1** (shared user home).
  - (The fixture has exactly one Kotlin dependency jar, so one real derivation prints exactly one `"Kettle: derived"` line; the `scala` plugin's own `scala3-library_3` / `scala-library` jars are passed through by the transform's `@Metadata`-marker scan and never reach `ConsumerMain`.)
- **Bumped-jar construction technique:** `Files.copy(original, dest)` then `FileSystems.newFileSystem(URI.create("jar:" + dest.toUri()), emptyMap())` and `Files.writeString(fs.getPath("/META-INF/kettle-bump-marker.txt"), ...)` — one harmless non-`.class` entry, so the derived-jar assembly still succeeds and the only changed variable is the `@InputArtifact` content hash.
- **`compileScala` task outcomes observed per build:**
  - No-op scenario: build 1 `SUCCESS`, build 2 `UP_TO_DATE`.
  - Unrelated-touch scenario: post-touch build `SUCCESS` (new source file present).
  - Jar content-hash bump: build A `SUCCESS`, build B `SUCCESS`.
  - Scala-version bump: `3.3.8` build `SUCCESS`, `3.8.4` build `SUCCESS`.
- **Test-class run times:** Task-1 verify (2 methods) `BUILD SUCCESSFUL in 2m 40s`; full 4-method run `BUILD SUCCESSFUL in 5m 33s` (each isolated Gradle user home re-downloads the Scala toolchain from Maven Central).

## Task Commits

1. **Task 1: `ConsumerTransformCachingTest` — second-build + unrelated-touch no-op, isolated Gradle user home** — `4b8d32a` (test)
2. **Task 2: `ConsumerTransformCachingTest` — jar content-hash + Scala-version parameter cache-miss** — `0963b53` (test)

**Plan metadata:** _this commit_ (docs)

## Files Created/Modified

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformCachingTest.kt` — DELIVER-02's four caching/incremental proofs

## Decisions Made

See frontmatter `key-decisions`. In short: (1) every scenario build runs `compileScala` to match the proven 23-01/23-02 output-forwarding pattern; (2) the bumped jar is a one-entry copy of the same jar so only the `@InputArtifact` hash varies; (3) the Scala-version scenario asserts a marker on BOTH builds (a broken cache key would show zero on the second); (4) evidence is transform-cache invalidation, not a Zinc per-file-granularity claim.

## Deviations from Plan

None - plan executed exactly as written. Both tasks compiled and passed on the first run. The plan's Task-2 note that the jar-content-hash "does NOT re-run for an unrelated dependency" half is already covered by Task 1's unrelated-source-touch scenario was followed — this class's jar-hash method proves only the positive (cache-MISS) half of the content-hash axis.

## Issues Encountered

None.

## Production-Code Boundary

`git status --porcelain` on `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-consumer` `src/main` — **EMPTY** throughout (verified before both commits). Only one new test file was added. No exception was taken this phase.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- DELIVER-02's full caching/incremental claim — cache hit on no-op, cache MISS on jar-content-hash change, cache MISS on Scala-version-parameter change — now holds with automated, isolated-Gradle-user-home evidence. `.planning/REQUIREMENTS.md` is deliberately **not** ticked (`requirements: []` — DELIVER-01/02/03 tick only in 23-05).
- `ConsumerTransformCachingTest` is a permanent regression guard 23-04 (DELIVER-03 purity gate + dependency-verification guard) and 23-05 (both-legs phase gate) run unmodified.
- 23-04 must run strictly after this plan (concurrent nested-`GradleRunner` hazard).

---
*Phase: 23-gradle-artifact-transform-delivery-caching*
*Completed: 2026-09-06*

## Self-Check: PASSED

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformCachingTest.kt` exists on disk; `23-03-SUMMARY.md` exists.
- Commits `4b8d32a` (Task 1) and `0963b53` (Task 2) present in `git log`.
- `git status --porcelain` on `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-consumer` `src/main` — EMPTY.
- `.planning/REQUIREMENTS.md` untouched (`requirements: []`).
- `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformCachingTest*" --stacktrace` — GREEN, all four methods.
