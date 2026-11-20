---
phase: 237-zero-network-access-at-test-time-for-launcher-tests
plan: 01
subsystem: ci
tags: [measurement, network, launchers, sbt, mill, scala-cli, coursier]
requires: []
provides:
  - measured network-access inventory (237-01-INVENTORY.md)
  - sized follow-up plans 237-02..06
affects: [.github/workflows/ci.yml, .github/workflows/external-tools.yml, kettle-gradle-plugin test support]
key-files:
  created: [237-01-INVENTORY.md, 237-01-SUMMARY.md]
  modified: []
decisions:
  - tests isolate every tool cache per test, so a warmed cache directory alone cannot remove an access; follow-ups must seed or point at prefetched content
requirements-completed: []
duration: ~2h wall (mostly waiting on suites)
completed: 2026-11-20
---

# Phase 237 Plan 01: Network access inventory Summary

Measurement only. No file in the repository changed, nothing pushed, no PR, no comment. Files are in `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p237-01/planning-files/` (they could not be written into .planning).

## Measured facts

- 8 rows (N-01..N-08). Per tool: sbt 1 (N-02), Mill 3 (N-01, N-03, N-04), scala-cli 2 (N-05, N-06), Gradle 2 (N-07, N-08). GitHub releases 0.
- Measured by an offline-run failure: N-02, N-04 (N-03 by an online failure on main). Measured from CI log lines: N-01 (429 from repo1.maven.org in a failed external-tools run), N-06 (scala-cli through the mirror). N-07 measured only as host counts in networked warm-ups. N-05 partial. N-08 is UNMEASURED (suspect, log-consistent).
- Mirror vs not: sbt, Mill 1.x toolchain, scala-cli go through the mirror (127.0.0.1:8081 on the runners). Direct and not through the mirror: the runner's Mill wrapper (N-01, repo1.maven.org, answers 429), Gradle plugin portal and wrapper distributions (N-07, N-08).
- Cached vs not: the tools' own caches are NOT shared between tests (per-test temp sbt.boot.directory, COURSIER_CACHE, MILL_HOME, XDG_CACHE_HOME, SCALA_CLI_HOME), so sbt boot and Mill toolchain are downloaded again in every test that starts a tool. Only Gradle and the runner's persistent homes are warm.
- Per job: test-gradle-plugin/test-launchers (when the test task actually runs) and external-tools: N-01..N-05, N-07. showcase: N-06, N-08. Green logs show none of this: CI logs hide it (see INVENTORY scope limits). Run 44708400098 test-launchers was FROM-CACHE and ran no launcher.
- Architectures: only ARM64 self-hosted runners (ubuntu-1..3, aarch64 JDK path) appear in every log read. No hosted x64 run was observed.
- A finding beyond the hypothesis: on main, `MillPluginFixture` fails with the mirror because it answers HTTP 307 and the JDK HttpClient does not follow it (both MillPluginPurityTest tests failed with the network ON). PR #252 adds `followRedirects(NORMAL)`.

Negative control: `curl https://repo1.maven.org/maven2/` returned 429 outside the block and `Failed to connect ... Couldn't connect to server` (rc 7) inside `sandbox-exec` with `(deny network-outbound (remote ip))` plus `(allow ... "localhost:*")`; loopback still served 200 inside it. Details and exact command in the inventory "Offline method".

## Roadmap hypothesis verdicts

sbt CONFIRMED. Mill plugin publish and validation CONFIRMED (toolchain resolve, N-04). MillPluginFixture launcher download CONFIRMED (N-03). MillClasspathOverrideProbeTest UNMEASURED (same pattern in code). scala-cli export --mill UNMEASURED (export --sbt measured, N-05). coursier through COURSIER_MIRRORS CONFIRMED indirectly. GitHub releases lookups ABSENT: no log hit and no source hit.

## Residual UNMEASURED

Full list in the inventory: roughly 30 launcher classes were not run offline (only SpikeHarnessSmokeTest, MillPluginPurityTest, ScalaCliExportSbtTest, KettleGradlePluginFunctionalTest were), MillClasspathOverrideProbeTest, ScalaCliExportMillTest, ScalaCliDerivedJarProbeTest, N-08, the matrix-job scripts that query Maven Central (arrow_modules.py, scala_legs.py), scala-cli's own fetches inside N-05. Local machine is macOS with different tool versions (scala-cli 1.16.0, Homebrew mill 0.12.5) than the runners, so the failure ORDER on Linux may differ. Each follow-up below starts by running the offline method on its own classes to close these.

## Follow-up plans

All entries: setup step fails loudly (`set -euo pipefail`, `::error::`). No retry, no backoff, no flaky mark, no skip is part of any of them. This is CI and test infrastructure, so the real-code-fixture rule (.kt + .scala + setup.properties + expected.check) does not apply to any of them. Cache entries keyed on os, arch and pinned version; runners measured as ARM64 Linux, so the key has `linux-arm64` and a `linux-x64` pin is added only if a hosted x64 job is introduced (not observed, not assumed). Checksums are committed in the repo as sha256 per arch, from the vendor value where one exists, else computed once and recorded with source; a mismatch fails the step. Note: PR #252 pins only the sha1 served by the same mirror, which is not an independent pin.

### 237-02 sbt boot and launcher closure

- Rows: N-02 (plus unmeasured Sbt* classes). 3 tasks, ~45% context.
- Setup step: one composite action resolves `org.scala-sbt:sbt:1.10.7` (and the Scala/zinc boot closure) once into a prefetched directory from the mirror, writes a sha256 manifest, caches it keyed `linux-arm64-sbt-1.10.7`, exports its path.
- Test change: `ExternalLauncher.runSbt` seeds each test's temp `sbt.boot.directory`/`sbt.ivy.home` by copying from the prefetched path when the env var is set, and never downloads. Failing-first: a test asserting that with the path set a spawned sbt boots under the offline method (RED run recorded: currently fails with the N-02 SocketException line, and it reaches the changed path because the helper is the only spawner).
- Unmovable: none measured. If the boot closure turns out to depend on versions resolved at runtime, the plan lists them from the offline log and pins them.

### 237-03 Mill distribution and toolchain (builds on #252)

- Rows: N-01, N-03, N-04 (plus MillClasspathOverrideProbeTest, unmeasured). 3 tasks, ~50% context.
- #252 already: follows redirects (N-03 failure), prefetches the Mill dist into a cache keyed on os+arch+version, rewrites the launcher script. Remaining after #252: replace the same-mirror sha1 by a committed sha256 per arch; N-04 (the Mill 1.0.6 libs closure resolved by coursier per test, measured at 10 blocked URLs, e.g. mill-libs_3-1.0.6.pom) is not covered by a dist prefetch; the runner's `/usr/local/bin/mill` wrapper (N-01) downloading a default 1.4.0-M3 from repo1 needs `MILL_VERSION` pinned in the launcher environment.
- Setup step: extend the prefetch to run `mill` once to populate the toolchain, then cache that directory as a seed that tests copy into their per-test `MILL_HOME`/`COURSIER_CACHE`.
- Test change: failing-first test that the fixture reads the prefetched launcher path and performs no HTTP when set; RED on main shows the 307 failure measured here.
- Unmovable: none.

### 237-04 scala-cli and coursier cache

- Rows: N-05, N-06 (plus ScalaCliExportMillTest, ScalaCliDerivedJarProbeTest unmeasured). 2 tasks, ~35% context.
- Setup step: prefetch scala-cli dependencies and `scala3-library_3` for the pinned Scala versions into a coursier cache seeded per test; showcase runs scala-cli against ivy2Local plus the seeded cache.
- N-06's three `Failed to download` lines for the locally published `feature-showcase-kotlin-lib` are lookups the mirror cannot answer. Whether scala-cli `--offline` removes them is UNVERIFIED; first task is to measure it.
- Verification: offline rerun of ScalaCliExportSbtTest and the showcase flow passes (no test code change planned, unless measurement shows otherwise).
- Unmovable: none known; scala-cli's own fetches inside N-05 are UNKNOWN until measured.

### 237-05 Gradle plugin portal and wrapper distributions

- Rows: N-07, N-08. 2 tasks, ~30% context.
- Setup step: resolve the plugin classpath and wrapper (root 9.9.2 and the example's 9.6.1) once, cache under `linux-arm64-gradle-<version>`, verify the wrapper zip against the published distribution sha256 (committed per version); jobs then run Gradle with the resolved home.
- Verification: offline rerun of the Gradle-only classes passes. KettleGradlePluginFunctionalTest already passes offline once the home is warm (measured), so the step mainly makes the warm home explicit instead of a runner side effect.
- Unmovable: the resolution step itself still needs the network; it is the setup step, by design.

### 237-06 offline gate

- Rows: none new; closes criterion 3. 2 tasks, ~30% context.
- Reruns the launcher suites with the network blocked, method from the inventory. On Linux runners use `unshare -n` (unprivileged user+net namespace) or a container with `--network none`; neither was run in this plan (only the macOS sandbox was), so first task is to verify one of them works on the self-hosted runner. Wires the check into external-tools.yml first (nightly, not PR), as the suites take 14-17 minutes.
- Unmovable: none.

## Rows assigned

N-01, N-03, N-04 -> 237-03. N-02 -> 237-02. N-05, N-06 -> 237-04. N-07, N-08 -> 237-05. All rows are movable; none needs an exemption on current evidence.

## Proposed ROADMAP Plans list for Phase 237

- [x] 237-01 measure and size (this plan)
- [ ] 237-02 sbt boot closure prefetched and seeded
- [ ] 237-03 Mill dist, toolchain and launcher pin (after #252 merges)
- [ ] 237-04 scala-cli and coursier seed
- [ ] 237-05 Gradle portal and wrapper prefetch
- [ ] 237-06 offline gate

## Deviations

- Offline attempt 1 ran with the test task UP-TO-DATE and proved nothing; discarded and redone with `--rerun`.
- Mill warm-up on main fails with the mirror, so the Mill offline run used an environment override (mirror set to its redirect target). No code change.
- Not done: offline runs of all other launcher classes (time and shared machine), a Linux network block, an x64 observation.
- Anything on a full 17-minute external-tools suite offline was not attempted.

## Cleanup

Scratchpad worktree removed with `git worktree remove --force`; `git worktree list` has no p237 entry; main checkout `git status --short` shows only the pre-existing `?? .gate-worktrees/`, `git diff --stat` empty. Other agents' worktrees changed HEAD during the run; not mine.
