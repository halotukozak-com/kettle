# Phase 163 Result

## Launchers

Inventory pasted by the user on 2026-11-14 after the user installed and warmed the launchers (the executor installed nothing). Decision `p163-launcher-runners` answered "all": ubuntu-1, ubuntu-2 and ubuntu-3 are one machine, so `/usr/local/bin` is shared and one set of files covers all three runners.

Machine: `uname -m` = aarch64 (ARM64 Linux). Runners: ubuntu-1 (`ci-fast`), ubuntu-2 and ubuntu-3 (`ci-long`). Repo variables `CI_FAST_RUNNER=ci-fast`, `CI_LONG_RUNNER=ci-long`, `MAVEN_MIRROR_URL=http://127.0.0.1:8081/`.

| tool | path | version | installed by | date |
|------|------|---------|--------------|------|
| sbt | `/usr/local/bin/sbt` -> `/opt/sbt-1.10.7/bin/sbt` | `sbt --version`: "sbt script version: 1.10.7" (project sbt 1.10.7) | user | 2026-11-13/14 |
| Mill | `/usr/local/bin/mill` (wrapper script) | `MILL_VERSION=0.12.5 mill --version`: "Mill Build Tool version 0.12.5"; with no `MILL_VERSION` and no `.mill-version` it answers "No mill version specified" (normal outside a project) | user | 2026-11-13 |
| scala-cli | `/usr/local/bin/scala-cli` | Scala CLI 1.19.0 (default Scala 3.10.1) | user | 2026-11-13/14 |

Java: system OpenJDK 21.0.13 (Ubuntu) at `/usr/lib/jvm/java-21-openjdk-arm64`; Temurin 21.0.13 also in the runner tool cache.

Warm-up: the first sbt and Mill start hit HTTP 429 on Maven Central from the shared IP; the user warmed both through a mirror/retry.

Not part of this step: the Kotlin/Native probe (decision `p163-native-probe`: off).

Docs: `docs/CI.md` section `### Build-tool launchers` (branch `ci/external-launcher-tests`).

## Recorded green run

Run 43729808420 of `external-tools.yml`, dispatched manually on the branch that fixes the two launcher suites, job `launcher suites`, conclusion success. The report artifact holds 39 test classes, 91 tests, 0 skipped, 0 failures, 0 errors, so every launcher suite ran with the launchers above (sbt, Mill, scala-cli) and nothing was skipped.

An earlier run on `main` (43725857075) showed two failures, both test bugs and neither a runner or mirror problem: `SbtBspExportProbeTest` read a subdirectory of `.bloop/` as a file, and `SbtPluginArrowValidationTest` compared the sbt-resolved `kotlin-stdlib:2.4.0` jar with a probe jar of the repo's own Kotlin version. The sha256 pair that older gate files call a known pre-existing issue is the same stale-probe bug.

The run was dispatched on the fix branch, not on `main`; a dispatch on `main` after the fix merges is the final confirmation.
