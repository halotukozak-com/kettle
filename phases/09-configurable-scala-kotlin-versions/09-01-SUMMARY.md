---
phase: 09-configurable-scala-kotlin-versions
plan: 01
subsystem: infra
tags: [gradle, version-catalog, gradle-properties, scala3, kotlin, build-config]

# Dependency graph
requires:
  - phase: 08-arrow-real-world-validation
    provides: a fully green, four-module scalaOracle infrastructure (INFRA-01/EMIT-03 idiom) that this plan repoints without changing its runtime shape
provides:
  - gradle.properties as the single source of truth for the Scala 3 test-matrix versions (kettleScalaLtsVersion / kettleScalaLatestVersion), readable from both settings scope and project scope
  - tastyCore as an independent version-catalog pin for Kettle's own tasty-core production dependency, structurally decoupled from the test matrix
affects: [09-02, 09-03, 09-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "gradle.properties as the settings-scope-reachable version source of truth (a version catalog is explicitly unreachable from settings.gradle.kts / pluginManagement)"
    - "scalaTestVersion accessor: findProperty(-P override) ?: findProperty(gradle.properties default) ?: error(...) — identical block duplicated verbatim across all four build files, matching this repo's established no-buildSrc idiom"

key-files:
  created: []
  modified:
    - gradle.properties
    - gradle/libs.versions.toml
    - kettle-testkit/build.gradle.kts
    - kettle-tasty-emitter/build.gradle.kts
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-gradle-plugin/build.gradle.kts

key-decisions:
  - "tasty-core (Kettle's own production pickler dependency) is pinned via a brand-new, independent tastyCore catalog key rather than continuing to ride the test-matrix scala3Latest key — a test-matrix bump can no longer silently change what Kettle itself compiles against."
  - "gradle.properties, not the version catalog, is the single source of truth for kettleScalaLtsVersion/kettleScalaLatestVersion, because it is the only file readable from BOTH settings scope (09-02's pluginManagement needs this) and project scope (findProperty in every build.gradle.kts) — a version catalog is explicitly unreachable from settings files."
  - "VERSCFG-01 stays [ ] Pending in REQUIREMENTS.md — per this plan's own success_criteria and the project's established multi-plan-requirements bookkeeping discipline, only 09-04 (the closing plan) may tick it."

patterns-established:
  - "Independent-pin-for-production-vs-test-matrix: any future case where a single catalog key backs both a configurable test dimension and a real production dependency should be split the same way tastyCore was split from scala3Latest."

requirements-completed: []

# Metrics
duration: 24min
completed: 2026-08-28
---

# Phase 9 Plan 1: gradle.properties Version Source of Truth Summary

**Moved the Scala 3 test-matrix version numbers out of the Gradle version catalog into `gradle.properties` (readable from settings scope, unlike a catalog) and gave `tasty-core` its own independent `tastyCore` pin so a test-matrix bump can never silently change Kettle's own production dependency.**

## Performance

- **Duration:** ~24 min
- **Started:** 2026-08-28T13:35:00Z (approx.)
- **Completed:** 2026-08-28T13:58:49Z
- **Tasks:** 2/2 completed
- **Files modified:** 6

## Accomplishments
- `gradle.properties` now declares `kettleScalaLtsVersion=3.3.8` and `kettleScalaLatestVersion=3.8.4`, annotated with the settings-scope-reachability rationale and the SIP-54/09-CONTEXT cross-reference.
- `gradle/libs.versions.toml` gained an independent `tastyCore = "3.8.4"` key; `tasty-core`'s `version.ref` now points at it instead of `scala3Latest`.
- All four modules' `scalaTestVersion` accessors (`kettle-testkit`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin`) now fall back to `kettleScalaLatestVersion` (`gradle.properties`) instead of `libs.versions.scala3Latest`, with an explicit `error()` if neither an override nor the default is set.
- `scala3Latest`/`scala3Lts` deleted entirely from `gradle/libs.versions.toml` — no Scala 3 test-matrix version literal remains in any `.toml` or `.kts` file in the repo (grep-verified).
- Both matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`) built fully green (`./gradlew build --continue`), and `:kettle-model:checkModelPurity` passed.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add gradle.properties version source of truth, independent tastyCore pin** - `0e69c88` (feat)
2. **Task 2: Repoint all four scalaTestVersion accessors, delete catalog Scala version keys** - `d4eaf6f` (feat)

## Files Created/Modified
- `gradle.properties` - adds `kettleScalaLtsVersion`/`kettleScalaLatestVersion`, four existing build-perf lines untouched
- `gradle/libs.versions.toml` - adds independent `tastyCore` key, repoints `tasty-core` library at it, deletes `scala3Latest`/`scala3Lts`
- `kettle-testkit/build.gradle.kts` - `scalaTestVersion` accessor now reads `kettleScalaLatestVersion` via `findProperty` fallback chain
- `kettle-tasty-emitter/build.gradle.kts` - same accessor change; `implementation(libs.tasty.core)` untouched, still resolves 3.8.4
- `kettle-compiler-plugin/build.gradle.kts` - same accessor change
- `kettle-gradle-plugin/build.gradle.kts` - same accessor change; `libs.versions.kotlin.get()` line untouched (09-02's scope)

## Decisions Made
- `gradle.properties` chosen over the version catalog as the single source of truth specifically because settings-scope files (`settings.gradle.kts`, which 09-02's `pluginManagement` block needs) cannot read a version catalog, but can read `gradle.properties` via `providers.gradleProperty`.
- `tastyCore` split out as an independent catalog key from `scala3Latest`, so bumping the test-matrix "latest" leg never silently changes Kettle's own shipped `tasty-core` production dependency.
- `VERSCFG-01` deliberately left `[ ]` Pending in `REQUIREMENTS.md` — this plan's own success criteria and the project's established closing-plan discipline (see MEMORY note on multi-plan requirements bookkeeping) reserve that tick for 09-04.

## Deviations from Plan

None — plan executed exactly as written. One informational note: Task 2's acceptance criteria stated `grep -c 'kettleScalaLatestVersion' <file>` should return 1 per file; following the plan's own mandated verbatim comment-plus-code block (which itself mentions `kettleScalaLatestVersion` in the comment, the `findProperty` call, and the `error()` message) necessarily produces 3 matching lines per file, not 1. This is an internal inconsistency in the plan's stated acceptance criteria versus its own mandated action text, not a code defect — all matches are load-bearing (comment, primary read, error diagnostic) and every other acceptance criterion (zero `libs.versions.scala3Latest` usages, zero catalog literals, both matrix legs green) passed exactly as specified.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `09-02` (the `pluginManagement`/settings-scope plan) can now read `kettleScalaLtsVersion`/`kettleScalaLatestVersion` from `gradle.properties` via `providers.gradleProperty`, which was unreachable from the old catalog-only design.
- `09-03` (CI matrix generation) can source both matrix legs from the same two `gradle.properties` keys instead of duplicating literals in `.github/workflows/ci.yml`.
- `09-04` (closing plan) is the only remaining plan permitted to mark `VERSCFG-01` `[x]` Complete in `REQUIREMENTS.md`.
- No blockers or concerns carried forward.

---
*Phase: 09-configurable-scala-kotlin-versions*
*Completed: 2026-08-28*

## Self-Check: PASSED

All modified files found on disk; both task commits (`0e69c88`, `d4eaf6f`) found in git history.
