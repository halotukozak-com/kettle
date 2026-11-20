---
phase: 237-zero-network-access-at-test-time-for-launcher-tests
plan: 02
subsystem: ci
tags: [sbt, coursier, prefetch, sha256, offline]
requirements-completed: []
completed: 2026-11-20
---

# Phase 237 Plan 02: sbt closure prefetch Summary

PR: https://github.com/halotukozak-com/kettle/pull/258 (branch `ci/sbt-offline-prefetch`, base origin/main 25737e411). Commits: 9fabb3d2e (prefetch tooling and selection rule), 68afa35ad (Kotlin seed support and pin file), e33abf657 (action, workflows, docs).

## What changed vs the plan

- Mechanism measured, not guessed. A `file://` repository works for sbt boot (offline `sbt about` with fresh boot/ivy/csr passed; empty-seed negative control failed with "not found"). But coursier does not cache files read from `file://`, and ShadowMavenRepoProbeTest (2 tests), SbtHostileNeighborProbeTest, SbtPluginHostileNeighborTest assert the isolated csr is non-empty, so 4 tests failed offline. Switched to the plan's fallback: the seed is copied into the per-run csr under the layout coursier uses for the configured mirror (`<scheme>/<host with %3Aport>/<path>`), and `COURSIER_MODE=offline` is set for sbt so a missing file fails instead of downloading (measured: offline mode with an empty cache and network available fails with "not found").
- Launcher selection fix beyond the plan: `select_tests.explain` returned at the first rule that selected everything, dropping the launcher job another path selected. It now unions.
- Only `ciSbtCoursierMirrorEnv` (sbt) uses the seed; Mill and scala-cli keep `ciCoursierMirrorEnv`.

## Measurements

- Baseline (offline, sandbox-exec, `--rerun`): SpikeHarnessSmokeTest 1 of 4 failed, ScalaCliExportSbtTest 1 of 1 failed; line `Caught java.net.SocketException (Operation not permitted) while downloading https://cache-redirector.jetbrains.com/maven-central/org/scala-sbt/sbt/1.10.7/sbt-1.10.7.pom`.
- Closure recording (networked, shared csr, uncommitted probe, reverted): 3276 files under the mirror prefix, 654 jar/pom files after dropping coursier bookkeeping (.sha1, .computed, .checked, .error). Everything landed under the mirror prefix; no non-mirror host was seen (sbt 1.x and 2.0.4, Scala 2.12/3.x, arrow 2.2.3/2.3.0, bloop-config, flexmark). 6 `.error` entries are tolerated 404 lookups (kettle-sbt-probe snapshot, one flexmark -sources jar). 58 `-sources` jars are in the set (fetched by the BSP probe).
- The recording run's own failures (SbtHostileNeighborProbeTest, SbtPluginHostileNeighborTest, KettleDoctorCrossToolTest) came from the shared-cache probe and from Gradle TestKit resolving without the mirror init script (HTTP 429), not from sbt.
- Maven Central answered HTTP 429 to this machine, so `.github/tool-pins/sbt.tsv` has provenance `mirror-served, NOT independent`. All rows are arch `any` (JVM artifacts); no per-architecture value exists for the sbt closure.
- Final offline run (seed set, sandbox, cache fresh per test), JUnit XML counts: SbtBspExportProbeTest 1, SbtHostileNeighborProbeTest 1, SbtMajorVersionSplitProbeTest 2, SbtPluginArrowSecondModuleValidationTest 1, SbtPluginArrowValidationTest 1, SbtPluginCacheNoOpTest 1, SbtPluginHostileNeighborTest 2, SbtPluginPurityTest 2, SbtPluginSubstitutionTest 1, SbtToolClasspathIsolationProbeTest 2, SbtZincRecompileSetProbeTest 1, ScalaCliExportSbtTest 1, ShadowMavenRepoProbeTest 3, SpikeHarnessSmokeTest 4: 23 tests, 0 failures, 0 errors, 0 skipped. KettleDoctorCrossToolTest 1 test failed offline in its Gradle TestKit step (Gradle resolution, belongs to the Gradle plan); its sbt and Mill steps were not reached.
- Python: 196 tests OK (new tests first failed: 23 NotImplementedError in test_prefetch_pins, 6 assertion failures in test_select_tests). `CiMirrorTest` 23 tests 0 failures (first run 10 NotImplementedError failures). ktlintCheck and detekt tasks pass.
- Negative control in every offline run: curl to repo1.maven.org inside the block exits 7.

## Not measured

- Linux network blocking (`unshare -rn` or a container) was not run; every block measurement is macOS.
- The seed was recorded on macOS with Homebrew sbt 1.10.7; a Linux-only artifact would be a cache miss that now fails loudly. The Linux PR CI run is the first test of that.
- ScalaCliExportMillTest, ScalaCliDerivedJarProbeTest, Mill classes: not touched.
- Independent Central digests for the 654 files (needs a machine Central accepts).

## Deviations

- [Rule 1] select_tests union fix (above).
- [Design change] copy-into-cache plus offline mode instead of in-place file repository (measured, above).

## Threat flags

None beyond the plan's register. The cache key has no restore keys and fetch re-verifies cached files.

## PR CI (run 44782069098, head e33abf657)

All jobs passed, including test-launchers (selected by the new rule): sbt-prefetch step on the ARM64 Linux runner printed "Cache not found" then "verified 654 files" (sha256 pins hold on Linux) and the post step "Cache saved with key sbt-seed-Linux-ARM64-1.10.7-..."; launcher suites BUILD SUCCESSFUL in 8m 40s, 29 PASSED lines, 0 FAILED. This proves the Linux seed is complete for the classes that ran, with coursier offline for sbt; it does not prove the network was blocked on the runner.
