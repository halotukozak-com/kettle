---
phase: 01-foundation-test-harness
plan: 05
subsystem: infra
tags: [ci, github-actions, gradle, scala3, kotlin, documentation]

# Dependency graph
requires:
  - phase: 01-foundation-test-harness (Plan 01)
    provides: gradle/libs.versions.toml catalog with pinned kotlin/scala3Lts/scala3Latest/tastyQuery/junit/kctfork versions
  - phase: 01-foundation-test-harness (Plan 02)
    provides: kettle-testkit scalaOracle Gradle configuration and -PscalaTestVersion property wiring
  - phase: 01-foundation-test-harness (Plan 03)
    provides: TastyInspector / TastyQueryReadBackTest (tier 1/2 entry points documented in README)
  - phase: 01-foundation-test-harness (Plan 04)
    provides: ScalaOracle / RealCompilerRoundTripTest (tier 3 entry points documented in README)
provides:
  - ".github/workflows/ci.yml: two-leg Scala 3 (3.3.8/3.8.4) x single pinned Kotlin 2.4.0 GitHub Actions matrix, both legs proven green locally with the exact commands CI runs"
  - "README.md: module map, pinned-version table, three-tier verification description with real entry points, and local CI-reproduction commands"
affects: [02-tasty-emitter-core, 03-kotlin-ir-extraction, 04-data-classes, 05-sealed-hierarchies, 06-arrow-fp-core, 07-method-body-ir, 08-arrow-validation]

# Tech tracking
tech-stack:
  added: [github-actions (setup-java, setup-gradle, upload-artifact)]
  patterns:
    - "CI matrix axis is the Scala 3 *test dependency* version (-PscalaTestVersion), not a Kotlin/Gradle toolchain axis — Kotlin compilation is identical on both legs, only the scalaOracle configuration's resolved jars change"
    - "CI self-asserts its own version pins (grep against gradle/libs.versions.toml) and that the requested Scala 3 version actually resolved in the scalaOracle configuration, before running the real build — a drifting catalog fails fast instead of silently testing the wrong version"

key-files:
  created:
    - .github/workflows/ci.yml
    - README.md

key-decisions:
  - "No deviations — plan's literal ci.yml and README.md content used verbatim; both matrix legs verified BUILD SUCCESSFUL locally with the exact commands CI runs before committing"

patterns-established:
  - "Version-matrix CI discipline (INFRA-01) closed for the whole project before any TASTY emitter code exists, so a Scala-version incompatibility surfaces on Plan 1 of Phase 2 rather than late in the project"

requirements-completed: [INFRA-01]

# Metrics
duration: 20min
completed: 2026-08-01
---

# Phase 1 Plan 5: Version-Matrix CI + README Summary

**GitHub Actions now builds and tests Kettle on every push/PR against a single pinned Kotlin 2.4.0 and both the Scala 3
LTS floor (3.3.8) and latest (3.8.4), and README.md documents the six modules, every pinned version, and the three
verification tiers with their real class names — both matrix legs proven green locally (16s and 18s) before this plan
closed.**

## Performance

- **Duration:** ~20 min
- **Tasks:** 2
- **Files modified:** 2 (both created)

## Accomplishments

- `.github/workflows/ci.yml`: `ubuntu-latest`, JDK 21 (temurin) via `actions/setup-java@v4`,
  `gradle/actions/setup-gradle@v4`, a `fail-fast: false` matrix over `scala3-version: ["3.3.8", "3.8.4"]` threaded
  through as `-PscalaTestVersion`, a pin-assertion step (`grep` against `gradle/libs.versions.toml` for
  `kotlin = "2.4.0"`, `scala3Lts = "3.3.8"`, `scala3Latest = "3.8.4"`), a resolved-version assertion step
  (`:kettle-testkit:dependencies --configuration scalaOracle` must contain `scala3-compiler_3:<matrix-version>`), the
  real `./gradlew build --continue -PscalaTestVersion=...` build/test step, and a test-report upload step. No Kotlin
  matrix axis — Kotlin stays pinned to 2.4.0 via the version catalog on both legs.
- `README.md`: one-paragraph project description, `## Modules` table (all six modules with role + dependency rule),
  `## Toolchain and pinned versions` table (Gradle 9.6.1, JDK 21, Kotlin 2.4.0, Scala 3 3.3.8/3.8.4, tasty-query 1.8.0,
  tasty-core 3.8.4, JUnit 5.14.4, kctfork 0.13.0 — with a note that ranges are banned because a range would pull JUnit
  6.x), `## Verification tiers` (Tier 1/2 via `TastyInspector`/`TastyQueryReadBackTest`, Tier 3 via `ScalaOracle`/
  `RealCompilerRoundTripTest`, noting the isolated-`URLClassLoader` version guarantee), `## Running the build` with the
  exact CI-reproduction commands, `## CI` and `## Status` sections.
- Verified locally with the exact commands the workflow itself runs (not merely "it should work"):
    - `./gradlew :kettle-testkit:dependencies --configuration scalaOracle -PscalaTestVersion=3.3.8` resolved
      `scala3-compiler_3:3.3.8`
    - `./gradlew :kettle-testkit:dependencies --configuration scalaOracle -PscalaTestVersion=3.8.4` resolved
      `scala3-compiler_3:3.8.4`
    - `./gradlew clean build --continue -PscalaTestVersion=3.3.8` → **BUILD SUCCESSFUL in 16s**, 18 actionable tasks,
      all 12 kettle-testkit tests passing
    - `./gradlew clean build --continue -PscalaTestVersion=3.8.4` → **BUILD SUCCESSFUL in 18s**, 18 actionable tasks,
      all 12 kettle-testkit tests passing

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the two-leg Scala 3 version matrix CI workflow** - `3a483f3` (feat)
2. **Task 2: Document the module map, version pins and verification tiers in README.md** - `2e9c4b7` (docs)

**Plan metadata:** (this commit) `docs(01-05): complete version-matrix CI + README plan`

## Files Created/Modified

- `.github/workflows/ci.yml` - GitHub Actions matrix workflow: JDK 21 + Gradle wrapper, pin assertions, resolved-version
  assertion, `./gradlew build --continue -PscalaTestVersion=<leg>`, test-report upload
- `README.md` - Module map, pinned-version table, verification-tier documentation with real class names
  (`TastyInspector`, `ScalaOracle`, `RealCompilerRoundTripTest`, `checkModelPurity`), and local CI-reproduction commands

## Decisions Made

- None beyond the plan's own content — both files were created verbatim from the plan's literal code blocks; every
  acceptance-criteria grep and both full local build legs passed without modification.

## Deviations from Plan

None - plan executed exactly as written. `.github/workflows/ci.yml` and `README.md` match the plan's literal content;
all acceptance-criteria greps passed, and both Scala 3 matrix legs were verified `BUILD SUCCESSFUL` locally using the
exact commands the workflow runs.

## Issues Encountered

None. `JAVA_HOME` was set to a JDK 25 (`/usr/libexec/java_home -v 25`) to launch the Gradle daemon per the established
Phase 1 pattern; compilation and tests ran on the JDK 21 toolchain as configured. Both `clean build` runs completed in
under 20 seconds each (partial Gradle build-cache reuse on `kettle-testkit:compileKotlin`/`compileTestKotlin` — `clean`
removes `build/` output directories but not the Gradle build cache), well within the environment note's "slow cold
Gradle" expectation; no multi-minute cold-JVM stall was observed this run.

## Next Phase Readiness

- INFRA-01 is closed: CI enforces the two-leg Scala 3 matrix against a single pinned Kotlin version, self-asserts its
  own version pins, and both legs are proven green with the exact commands CI runs.
- Phase 1 (Foundation & Test Harness) is now complete: all five plans (scaffold, acceptance oracle, tasty-query
  read-back, real-compiler round trip, version-matrix CI + README) are done, and README.md gives Phase 2 (and any future
  session) a self-contained reproduction path without reading `.planning/`.
- No blockers identified for Phase 2 (TASTY Emitter Core) beyond the pre-existing note in STATE.md that no public TASTY
  writer library exists and `dotc`'s `TastyPickler.scala`/`TreePickler.scala` need direct inspection during Phase 2
  planning.

---
*Phase: 01-foundation-test-harness*
*Completed: 2026-08-01*

## Self-Check: PASSED

Both created files verified present on disk (`.github/workflows/ci.yml`, `README.md`); both task commits (`3a483f3`,
`2e9c4b7`) verified present in git history.
