---
phase: 205-arrow-measure-01-module-census
plan: 02
requirements: [ARROW-01]
completed: 2026-11-15
---

# 205-02 Summary: consumer-lane census wiring

## Delivered

- `kettle-testkit/build.gradle.kts` reads `arrow-census-modules.txt` through `providers.fileContents` and registers one resolvable probe per `candidate` / `pending-decision` module (published jar, transitive jars, `kotlin-stdlib`) at the single `kettleArrowRelease`.
- The existing proof probes keep the releases their fixtures were authored against, now as `kettleArrowCoreProofRelease=2.2.3` and `kettleArrowFxProofRelease=2.3.0` in `gradle.properties` (the fixtures name `arrow-core-jvm-2.2.3.jar` literally); only the census probes follow `kettleArrowRelease`.
- Probe files are a lenient artifact view; resolution failures reach the tests as `-Dkettle.arrowCensus.<artifact>.unresolved`, so one unresolvable module fails by name instead of breaking the configuration cache or the other modules.
- New `ArrowCensusWiringTest`: one dynamic test per module (no unresolved dependency, files exist, every `arrow-*`/`suspendapp*` jar ends with `-<release>.jar`, `kotlin-stdlib` present, every excluded entry carries a reason). 28 tests (26 module probes and 2) pass.
- Configuration cache: the second run prints `Reusing configuration cache` with no problem line. `ConsumerFixtureFactoryTest` 102 tests, `ArrowConsumerProofTest` (13) and `ArrowFxCoroutinesRealLibraryConsumerProofTest` (4) have identical per-testcase results before and after; `ArrowConsumerProofTest` also passes with `-PkettleArrowRelease=2.2.3`.
- Merged to `main` as PR #85.

## Findings for the user

- `arrow-optics-compose` cannot resolve `androidx.compose.runtime:runtime:1.12.1` (not on Maven Central, the only configured repository). It is recorded as `excluded:compose-runtime-not-on-maven-central` in `arrow-census-modules.txt`; `.github/scripts/arrow_modules.py` keeps the exclusion across regeneration through `MANUAL_EXCLUSIONS` (python tests pass, 21). The exclusion needs the user's confirmation (pending decision (b) of v0.32).

## Not covered

- The dashboard scratch test and census run over all modules (plans 03 and 04).
