---
phase: 25-shared-consumer-support-extraction
plan: 02
subsystem: infra
tags: [cache, kotlin, content-hash, consumer-support, sha-256, atomic-write]

# Dependency graph
requires:
  - phase: 25-shared-consumer-support-extraction
    provides: "new kettle-consumer-support module + checkConsumerSupportPurity gate (25-01)"
provides:
  - "dev.kettle.consumer.support.DerivedJarCache — the canonical, tool-agnostic on-disk derived-jar cache: (jarContentHash, kettleVersion, scalaVersion)-keyed lookup/store, temp-then-ATOMIC_MOVE writes"
  - "DerivedJarCache.contentHash(File) — SHA-256 hex digest of a jar's full bytes, the jarContentHash key component (same identity signal Gradle's @CacheableTransform + PathSensitivity.NONE keys on)"
  - "DerivedJarCache.defaultCacheRoot() — <user.home>/.kettle/consumer-cache convenience default (caller-overridable, never a build-tool location)"
  - "DerivedJarCacheTest — 8 real @TempDir on-disk round-trip tests, no test doubles"
affects: [25-03, phase-27, phase-28, sbt-delivery, mill-delivery]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "content-hash-addressed on-disk cache: java.security.MessageDigest SHA-256 + java.nio.file atomic-move, zero build-tool involvement"
    - "temp-file-then-ATOMIC_MOVE write: a crash mid-write never leaves a file lookup() treats as a hit"
key-files:
  created:
    - kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/DerivedJarCache.kt
    - kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/DerivedJarCacheTest.kt
  modified: []

key-decisions:
  - "DerivedJarCache is genuinely NEW code, not an extraction — v1.2's Gradle path relied entirely on Gradle's own transform cache; no path/naming helper existed to hoist"
  - "Cache key triple (jarContentHash, kettleVersion, scalaVersion) mirrors byte-for-byte the axes Gradle's transform already keys on (input content hash + the two @Input params), so a future cross-tool cache-hit-rate comparison stays meaningful"
  - "Flat <hash>-<kettleVersion>-<scalaVersion>.jar naming in a single caller-supplied cache root — no nested-directory scheme; simplest thing that gives a build-tool-state-free hit"
  - "No ATOMIC_MOVE fallback to plain REPLACE_EXISTING — if a filesystem rejects it the catch cleans up the temp and rethrows; Phases 27/28 revisit if real CI trips it"
  - "Cache is NOT wired into kettle-gradle-plugin — Gradle keeps its own better transform-level cache (SHARE-03 zero-regression bar); this cache exists purely for Phases 27/28 to consume directly"

patterns-established:
  - "store() is idempotent for a key: the second write atomically replaces the first; the cache root holds exactly one *.jar per key and never a leftover *.tmp"

requirements-completed: []

# Metrics
duration: 6min
completed: 2026-09-07
---

# Phase 25 Plan 02: Shared Derived-Jar Cache Summary

**New `dev.kettle.consumer.support.DerivedJarCache` — a Gradle-free, `(jarContentHash, kettleVersion, scalaVersion)`-keyed on-disk cache with SHA-256 content-hashing and temp-then-`ATOMIC_MOVE` writes, proven by 8 real `@TempDir` round-trip tests that each of the three key axes genuinely participates in hit/miss.**

## Performance

- **Duration:** ~6 min
- **Started:** 2026-09-07T06:40:00Z
- **Completed:** 2026-09-07T06:46:00Z
- **Tasks:** 2
- **Files created:** 2

## Accomplishments

- `DerivedJarCache.kt` written verbatim from the plan's code block: `class DerivedJarCache(cacheRoot: File)` with `lookup(...): File?` (null on miss), `store(...): File` (temp file in the cache root → `Files.move` with `REPLACE_EXISTING` + `ATOMIC_MOVE`, `catch` deletes the temp and rethrows), a private `entryFile(...)` computing the `$jarContentHash-$kettleVersion-$scalaVersion.jar` path, and a companion object with `contentHash(File)` (streaming SHA-256, `%02x` hex join) + `defaultCacheRoot()` (`<user.home>/.kettle/consumer-cache`).
- Imports are `java.io.File`, `java.nio.file.Files`, `java.nio.file.StandardCopyOption`, `java.security.MessageDigest` only — zero Gradle/sbt/mill types. `grep -Ec 'import.*(gradle|sbt|mill)'` is `0`.
- `DerivedJarCacheTest.kt`: 8 `@Test` methods, each against a genuine JUnit `@TempDir` directory as the cache root (no in-memory FS, no doubles):
  1. store → lookup returns the same path with byte-identical content (the SHARE-02 bar).
  2. lookup is a miss before any store.
  3. a different `scalaVersion` is a miss (axis participates).
  4. a different `kettleVersion` is a miss (axis participates).
  5. a different `jarContentHash` is a miss (axis participates).
  6. store is idempotent: second write with different bytes wins, exactly one `*.jar` in the root, zero `*.tmp` left behind.
  7. `contentHash` is a stable 64-char lowercase hex (`Regex("[0-9a-f]{64}")`), identical for identical bytes, different for one flipped byte.
  8. `defaultCacheRoot()` resolves under `<user.home>/.kettle/consumer-cache`, not a Gradle location.
- `./gradlew :kettle-consumer-support:build` green — `test` runs **19 tests** (8 `DerivedJarCacheTest` + 11 `KotlinJarClassifierTest` from 25-01), 0 failures, 0 errors; `checkConsumerSupportPurity` still passes.

## Task Commits

1. **Task 1: add shared Gradle-free DerivedJarCache** — `d00e7a1` (feat)
2. **Task 2: real @TempDir on-disk round-trip tests for DerivedJarCache** — `0970b32` (test)

**Plan metadata:** (this commit) `docs(25-02): complete plan`

## Files Created/Modified

- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/DerivedJarCache.kt` — created, the canonical on-disk cache
- `kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/DerivedJarCacheTest.kt` — created, 8 real-`@TempDir` tests

## Decisions Made

- Kept the plan's verbatim code block unchanged — no fallback path, no nested-directory layout, `File` (not `Path`) public surface for consistency with `kettle-consumer`'s `DerivedJarAssembler` / `KettleDerivedJarTransform`.
- Added an 8th test (`defaultCacheRoot` shape) beyond the plan's required 7 — cheap assertion that the default root is genuinely not a build-tool location, reinforcing the caller-overridable-root decision.

## Deviations from Plan

**None — plan executed exactly as written.**

One trivial wording fix during Task 2 (same class of fix as 25-01): the test file's KDoc originally contained the phrases "in-memory FS" and "no mocks", which tripped the `grep -c 'mock\|Mockito\|mockk\|Jimfs\|in-memory'` == 0 acceptance check. Reworded to "a real directory on disk, never a test double". Not a behavioural deviation.

## Issues Encountered

None.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- `DerivedJarCache` is ready for Phases 27 (sbt) and 28 (Mill) to consume directly — one canonical format, not three independently invented ones.
- 25-03 (wire `KettleDerivedJarTransform` to delegate to `KotlinJarClassifier`, delete its duplicate) is unaffected by this plan — this plan added only new files and did **not** touch `KettleDerivedJarTransform.kt`.
- Verified byte-unchanged via `git diff --stat HEAD`: `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-metadata-frontend`, `kettle-consumer/src/main`, and `kettle-gradle-plugin/.../KettleDerivedJarTransform.kt` — all clean.

## Self-Check: PASSED

- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/DerivedJarCache.kt` — FOUND
- `kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/DerivedJarCacheTest.kt` — FOUND
- Commit `d00e7a1` — FOUND
- Commit `0970b32` — FOUND
- `:kettle-consumer-support:build` — green (19 tests, 0 failures/errors; checkConsumerSupportPurity passes)
- `KettleDerivedJarTransform.kt` + 5 frozen modules — byte-unchanged

---
*Phase: 25-shared-consumer-support-extraction*
*Completed: 2026-09-07*
