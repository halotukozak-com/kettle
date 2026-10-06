---
phase: 70-ground-truth-spike-real-gradle-kmp-build
plan: 02
subsystem: testing
tags: [kotlin-metadata-jvm, kmp, metadata-frontend, gradle-resolvable-configuration, version-skew]

# Dependency graph
requires: []
provides:
  - "kmpVersionSkewProbe resolvable Gradle configuration in kettle-metadata-frontend, resolving current
    published atomicfu-jvm/kotlinx-serialization-core-jvm/ktor-client-core-jvm -jvm jars by coordinate"
  - "KmpLibraryMetadataSkewTest: permanent, real-jar measurement of MetadataReader.readMetadataLenient
    against every @Metadata class in those three jars, with a strip-metadata falsifiability control"
  - "SC4 evidence (evidence/70-02-metadata-skew-preflight.txt) for 70-04's 70-VERDICT.md to quote"
affects: [70-04-closing, 72-regression-fixtures-real-library-validation-sweep]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Non-purity-scanned resolvable configuration (isCanBeConsumed=false, isCanBeResolved=true,
      isTransitive=false) consumed as FILES via jvmArgumentProviders, mirroring the existing
      companionFixture/coreFixture pattern -- keeps checkFrontendPurity's four classpaths clean"

key-files:
  created:
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/KmpLibraryMetadataSkewTest.kt
    - .planning/phases/70-ground-truth-spike-real-gradle-kmp-build/evidence/70-02-metadata-skew-preflight.txt
  modified:
    - kettle-metadata-frontend/build.gradle.kts

key-decisions:
  - "Used the plan's reconfirmed coordinates verbatim (atomicfu-jvm:0.33.0, kotlinx-serialization-core-jvm:1.11.0,
    ktor-client-core-jvm:3.6.0); re-confirmed independently via Maven Central maven-metadata.xml before editing"
  - "Left the pinned null-read set (PINNED_LENIENT_NULL_CLASSES) as an empty map -- the real measurement found
    zero lenient-null reads across all 774 @Metadata classes, so 'measured empty' is itself the pinned fact"
  - "Added a leading println() before the first SKEW- line so every one of the 29 machine-readable lines lands
    on its own line in the JUnit XML system-out (otherwise the first line glues to the <![CDATA[ opening tag
    and an anchored ^SKEW- grep undercounts by one)"

patterns-established: []

requirements-completed: [KMP-01]

# Metrics
duration: 35min
completed: 2026-10-06
---

# Phase 70 Plan 02: KMP-Library Metadata-Version-Skew Pre-Flight Summary

**Measured Kettle's own `readMetadataLenient` against every `@Metadata` class in the current published `-jvm` jars of atomicfu, kotlinx-serialization-core and ktor-client-core (774 classes, 0 null reads, all within the `[2, 4, 0]` reader ceiling), with a real strip-metadata falsifiability control.**

## Performance

- **Duration:** ~35 min
- **Completed:** 2026-10-06
- **Tasks:** 2/2
- **Files modified:** 3 (1 build file, 1 new test file, 1 new evidence file)

## Accomplishments
- Added a `kmpVersionSkewProbe` resolvable Gradle configuration resolving the real, current, published
  `-jvm` jars of `atomicfu-jvm:0.33.0`, `kotlinx-serialization-core-jvm:1.11.0` and
  `ktor-client-core-jvm:3.6.0` by Maven coordinate (never hand-downloaded), wired into
  `kettle-metadata-frontend`'s test JVM args the same configuration-cache-safe way as the existing fixture
  configurations.
- `KmpLibraryMetadataSkewTest` walks every `.class` entry in all three jars (excluding `META-INF/**`),
  reads each through Kettle's own unmodified `MetadataReader.classNodeOf`/`readMetadataLenient`, and
  asserts: every jar carries at least one `@Metadata` class; every `@Metadata` class yields a non-null
  lenient read (measured — the pinned null set is genuinely empty); at least one
  `KotlinClassMetadata.Class` per jar reconstructs a non-blank-named class with a non-empty
  function/property/constructor set; and a real atomicfu class with `@Metadata` stripped proves the
  harness can tell a metadata-bearing class apart from one without.
- Measured and recorded, per jar: class counts, with-metadata counts, lenient-ok/null counts, distinct
  `mv` values, the max `mv`, and the count above the pinned `[2, 4, 0]` reader ceiling — zero above-ceiling
  anywhere, max observed `mv` is `[2, 3, 0]` (serialization-core, ktor) / `[2, 2, 0]` (atomicfu).
- Captured `evidence/70-02-metadata-skew-preflight.txt` with the reconfirmation `curl` output, the real
  JUnit XML result (11/11 tests, 0 failures), all 29 `SKEW-*`/`SCOPE-*` machine-readable lines, and an
  explicit `does NOT claim` end-to-end-consumption scope statement for 70-04's `70-VERDICT.md` to quote.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the kmpVersionSkewProbe configuration and KmpLibraryMetadataSkewTest** - `1aa22ba2` (test)
2. **Task 2: Capture the SC4 evidence transcript with machine-readable lines and the scope guard** - `ff385184` (docs)

_No separate plan-metadata commit was made beyond this SUMMARY/STATE/ROADMAP update, per this task list's own two-task shape._

## Files Created/Modified
- `kettle-metadata-frontend/build.gradle.kts` - adds the `kmpVersionSkewProbe` resolvable configuration, its
  three dependency coordinates, and the `-Dkettle.kmpVersionSkewProbe.jars=` JVM argument provider entry
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/KmpLibraryMetadataSkewTest.kt` - the
  version-skew pre-flight test (new, 230 lines)
- `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/evidence/70-02-metadata-skew-preflight.txt` -
  the SC4 evidence transcript (new)

## Decisions Made
- Reconfirmed all three Maven coordinates independently via `maven-metadata.xml` before editing the build
  file; they matched the plan's own pre-reconfirmed values exactly (including the `kotlinx-serialization-core-jvm`
  1.12.0-RC pre-release exclusion).
- Kept `PINNED_LENIENT_NULL_CLASSES` as an empty map rather than inventing a placeholder non-empty set —
  the real run genuinely found zero null-read `@Metadata` classes across all three jars, so an empty pinned
  set is itself the correct, measured assertion (any future regression that produces even one null read
  will now fail loudly rather than being silently absorbed).
- Added a leading blank `println()` in the machine-readable-lines test so the JUnit XML's first `SKEW-` line
  doesn't glue to the `<![CDATA[` opening tag — needed for the anchored `grep -c '^SKEW-'` acceptance check
  to see all 29 lines (minor test-authoring fix, not a deviation from behavior).

## Deviations from Plan

None — plan executed exactly as written. The `println()` leading-blank-line addition above is a test
implementation detail to satisfy the plan's own acceptance criterion literally, not a change in scope,
behavior, or assertions.

## Issues Encountered

None requiring auto-fix. One operational note (not a defect): plan 70-01 was running concurrently in the
same git working directory during this plan's execution (no separate worktrees), per this plan's own
`important_context` warning. `git add` was always scoped to this plan's own specific files (never
`git add -A`/`.`), confirmed via `git status --short` before every commit — 70-01's untracked
`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt` was never staged or
touched. The evidence file's own scope-guard `git status --porcelain` capture shows that file in its raw
listing (disclosed in the evidence's own `## Findings` section); `SCOPE-MAIN-SRC-FILES`/`SCOPE-BUILD-FILES`
are unaffected since that file is neither under `/src/main/` nor a build file.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

SC4's evidence is ready for plan 70-04 (CLOSING) to quote verbatim in `70-VERDICT.md`. `KMP-01` as a whole
is NOT marked Validated by this plan — it depends on SC1 (70-01), SC2/SC3 (70-03), and SC4 (this plan)
together; `REQUIREMENTS.md` is deliberately left untouched here (KMP-01 stays Pending), matching the
established project convention that only the phase's own closing plan makes that bookkeeping call once
every success criterion is measured. No blockers for 70-03 or 70-04.

---
*Phase: 70-ground-truth-spike-real-gradle-kmp-build*
*Completed: 2026-10-06*

## Self-Check: PASSED

All created files confirmed present on disk; both task commits (`1aa22ba2`, `ff385184`) confirmed present
in `git log`.
