---
phase: 237-zero-network-access-at-test-time-for-launcher-tests
plan: 03
subsystem: ci
tags: [mill, prefetch, sha256, offline, coursier]
requirements-completed: []
completed: 2026-11-20
---

# Phase 237 Plan 03: Mill distribution and toolchain prefetch Summary

PR: https://github.com/halotukozak-com/kettle/pull/261 (branch `ci/mill-offline-prefetch`, base c8af3bfa1), MERGED as d08b510bd. Commits: 297faf73a (manifests, action, docs), 930b18d47 (tests and fixtures), 1360817b0 (prefetch step added to the Gradle plugin test job).

## Gates
PR 252 MERGED, PR 258 (sbt prefetch tooling) merged; `prefetch_pins.py`, `KETTLE_MAVEN_SEED_REPO` and the composite-action pattern reused, nothing duplicated.

## Measurements (macOS arm64, mirror cache-redirector.jetbrains.com)
- N-03: mirror answers 307 to artifacts-caching-proxy.aws.intellij.net for both `mill-dist-1.0.6-mill.sh` (11342 bytes) and `mill-dist-1.0.6.exe` (36611777 bytes); with PR 252 the redirect is followed.
- Distribution: `.mill-version` is `1.0.6-jvm` in every measured test, so the wrapper stores `$MILL_DOWNLOAD_PATH/1.0.6` = the `.exe` JVM assembly. It is architecture-neutral: one `any` row, no per-arch rows. The native file (`mill-dist-native-linux-aarch64`) is not used by any measured test and was not pinned.
- N-04 closure, recorded networked with a shared csr (probe edit in ExternalLauncher, reverted): 10 Mill classes, 3200 files under the mirror prefix, 640 jar/pom files after dropping coursier bookkeeping; 198 of them are also in the sbt manifest with identical sha256. Everything landed under the single mirror prefix; Mill's other state is `xdg/mill/download/1.0.6` (the distribution, covered by the manifest) and `xdg/mill/jline/3.29.0/Mac/arm64/libjlinenative.jnilib` (macOS file extracted from the jline jar; not seeded, not needed, Linux would extract its own).
- Seed layout: copy-into-csr plus `COURSIER_MODE=offline` (same as sbt) worked for Mill; the in-place `file://` variant was not retried because 237-02 already measured that coursier does not cache `file://` reads.
- N-01 call sites: every `runMill`/`millProcessBuilder` user I read pins a version (`.mill-version` written by SpikeHarnessSmokeTest, MillPluginFixture, MillScratchProject, ScalaCliExportMillTest, `kettle-mill-plugin/.mill-version`). Residue found and fixed: MillClasspathOverrideProbeTest ran `mill --help` before writing its project. KettleDoctorCrossToolTest's project not checked (UNMEASURED).
- Central answered 429 from this machine: both manifests carry `mirror-served, NOT independent`. The sha1 PR 252 compared against came from the same mirror and is gone.

## Failing first
CiMirrorTest: 28 tests, 5 failed (NotImplementedError) before `millDistLauncherScript` and `millDownloadDir` were implemented; 28 pass after, no assertion edits. Python: 196 tests OK.

## Offline result (sandbox-exec, negative control curl rc=7, fresh persistent fixture dirs, GITHUB_ACTIONS=true, `--rerun`, JUnit XML counts)
MillPluginPurityTest 2, MillClasspathOverrideProbeTest 1 (Mill 1.0.6, evidence line `CHOSEN MILL LINE = 1.0.6`), SpikeHarnessSmokeTest 4, MillPluginSubstitutionTest 1, MillPluginCacheNoOpTest 1, MillPluginHostileNeighborTest 2, MillPluginArrowValidationTest 1, MillPluginArrowSecondModuleValidationTest 1, MillBspExportProbeTest 1: all pass, 0 failures. Negative control: seed with only the distribution, MillPluginPurityTest 2 of 2 failed at resolution.
ScalaCliExportMillTest 1 failed: `scala-cli export --mill` downloads `https://github.com/com-lihaoyi/mill/raw/1.1.7/mill` and `mill.bat` (the only blocked-socket line). New finding: a GitHub download exists after all (scala-cli's, not the repo's); belongs to the scala-cli plan.

## Deviations
- [Rule 1] MillClasspathOverrideProbeTest also lost its second fallback (1.x run fails -> 0.12.5), not only the download-failure one; it tolerated any failure including a blocked network. Evidence block lost the 0.12.5 delta table (only the 1.x branch remains).
- `sbtSeedEnv` renamed `offlineSeedEnv` since Mill uses it too.
- [Rule 3] The workflow change I first judged unnecessary was needed (see PR CI).

## Unmeasured
Linux network block (`unshare`); KettleDoctorCrossToolTest and the other launcher classes offline; x64 runner; Central-independent digests; the two prefetch actions saving overlapping cache entries (each cache holds both tools' files; harmless, larger).

## PR CI
- Run 44824810669 (head 930b18d47): test-launchers passed (11m11s, prefetch step green); lint, detekt, build, test-plugin, test-rest, showcase, six Kotlin legs, collect-reports passed. test-gradle-plugin FAILED (2m21s). This was a code/CI-config defect of mine, not a runner or infra failure: the job runs the Mill fixture classes without the launcher flag and has no prefetch step, and the new check fails them with `KETTLE_MAVEN_SEED_REPO is not set: the Mill prefetch step did not run` (MillBspExportProbeTest, MillPluginArrowValidationTest, MillPluginCacheNoOpTest, MillPluginHostileNeighborTest x2, MillPluginPurityTest x2, MillPluginSubstitutionTest). My local runs used `-PexternalLaunchers=true` with the variable set, so they could not show it.
- Fix: 1360817b0 adds the `mill-prefetch` step to test-gradle-plugin in ci.yml. Run 44834716486 (head 1360817b0) was green; PR merged. I did not read that run's per-job logs myself (the gh log download failed with a connection reset), so only the conclusion is known to me.
- The CI proves the sha256 pins hold on the ARM64 Linux runner for test-launchers; it does not prove the network was blocked there.

## Counts in hand
- CiMirrorTest 28 (5 failed first, then 28 pass); Python helper tests 196 OK.
- Networked recording run: 10 classes, BUILD SUCCESSFUL, 14 tests, 0 failures.
- Offline sandbox run: 9 classes pass (counts above, 15 tests); ScalaCliExportMillTest 1 failed (scala-cli downloads Mill wrapper scripts from github.com); negative control with a distribution-only seed: MillPluginPurityTest 2 of 2 failed.
- ktlintCheck and detekt tasks passed locally.

## Known stubs
None.
