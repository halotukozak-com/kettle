---
phase: 196-publish-02-signing-and-repository
plan: 03
subsystem: release
tags: [publishing, sbt, mill, signing, maven-central, nmcp]
requires: [196-02]
provides: [release-aware sbt and Mill plugin builds, in-memory signing for both, plugin trees in the nmcp bundle, check_publication.py]
affects: [197-02 release workflow (launcher setup + publish order)]
key-files:
  created: [kettle-sbt-plugin/project/KettleRelease.scala, .github/scripts/check_publication.py, .github/scripts/test_check_publication.py]
  modified: [kettle-sbt-plugin/build.sbt, kettle-sbt-plugin/project/plugins.sbt, kettle-mill-plugin/build.mill, build.gradle.kts, .github/tool-pins/sbt.tsv, .github/tool-pins/mill.tsv, docs/contributing/publishing.md, docs/contributing/modules.md, .planning/phases/196-publish-02-signing-and-repository/DECISIONS.md]
decisions:
  - "sbt/Mill plugins ride in the shared nmcp bundle (primary path); no plugin-side upload, so the Gradle upload task's three guards cover them"
  - "Release version property is -DreleaseVersion (mirrors -PreleaseVersion), not -Dkettle.release.version"
  - "In-memory BouncyCastle 1.87 signing in both meta-builds, reading the Gradle ORG_GRADLE_PROJECT_signingInMemoryKey/-Password variables"
  - "sbt release drops the legacy unsuffixed Maven files; Mill release adds md5/sha1 via extraPublish"
completed: 2026-11-29
status: complete (PR #351 open, not merged)
---

# Phase 196 Plan 03: sbt and Mill plugin release publication Summary

Both plugin builds take `-DreleaseVersion` (rejecting `-SNAPSHOT`). In a release they sign the jar, sources jar,
javadoc jar and POM in memory with BouncyCastle, using the Gradle signing variables, and publish into
`build/kettle-test-repo`. The root `nmcpZipAggregation` then puts both plugin release directories into the same
guarded `USER_MANAGED` Central deployment. Nothing was uploaded.

PR #351 (https://github.com/halotukozak-com/kettle/pull/351), branch `build/sbt-mill-release-signing`, head
`5c541d3072596d38e57bd865b8d7e56b5e157b21`. Not merged.

## Commits
- 244550cc7 test: publication checker cases for the sbt and Mill plugin trees (RED: module missing, 1 error)
- 15a7d27d0 feat: `check_publication.py` (GREEN: 8/8)
- d823f9ca0 build: release version + in-memory signing for sbt and Mill, bundle inclusion, BouncyCastle pins
- c0da7ac1f docs: "sbt and Mill plugins" section in docs/contributing/publishing.md
- 5c541d307 docs: version override noted in docs/contributing/modules.md

## Approach
- **sbt:**
  - `project/KettleRelease.scala` (meta-build, `bcpg-jdk18on` 1.87 in `project/plugins.sbt`) validates
    `-DreleaseVersion` and signs files in memory.
  - In `build.sbt`: `kettleVersion` = release or `0.1.0-SNAPSHOT`; `packagedArtifacts` adds a `.asc` per artifact
    in a release; `sbtPluginPublishLegacyMavenStyle := releaseVersion.isEmpty`.
  - Plain `publish` writes the signed tree, and sbt adds md5/sha1 itself.
- **Mill:**
  - `//| mvnDeps: bcpg-jdk18on:1.87` and an `object KettleRelease` in `build.mill`.
  - `publishVersion` is a `Task` on `releaseVersion` (a `Task.Input` over the system property). `mvnDeps` and
    `generatedSources` use it.
  - In a release, `extraPublish` adds `.asc`, `.md5` and `.sha1` for the jar, sources jar, javadoc jar and POM, and
    `publishM2Local --m2RepoPath` writes the complete tree.
- **Gradle:** in a release, `nmcpZipAggregation` also takes the two plugin release directories from
  `kettleTestRepoDir`.
- **Pins:** BouncyCastle `bcpg`/`bcprov`/`bcutil` 1.87, jar and POM, appended to `sbt.tsv` and `mill.tsv`, because
  the network-blocked launcher tests build both plugins. The JetBrains mirror and the GCS Central mirror returned
  identical bytes, and the published sha1 matched. `test_tool_pins.py` passes.

## Verification (throwaway rsa3072 key in `/tmp/kr.*/gnupg`, never echoed; keyring and all rehearsal output deleted, 0 `/tmp/kr.*` left)
- **Signed plugin trees:**
  - `sbt -DreleaseVersion=0.0.0-rehearsal.1 -Dkettle.repo.dir=$T/m2 publish`: success, 24 files, all named
    `kettle-sbt-plugin_2.12_1.0-*`.
  - Mill 1.1.10 `-DreleaseVersion=0.0.0-rehearsal.1 publishM2Local --m2RepoPath $T/m2`: 16 files.
  - `check_publication.py --repo <both trees> --docs docs/contributing/publishing.md --group com.halotukozak
    --require-signatures --verify-gpg`: exit 0, both coordinates OK.
  - Negative check: after one byte was appended to the Mill jar, the checker exits 1 and names the md5, the sha1
    and the `.asc`.
- **Generated sources:** `KettleBuildInfo` holds `0.0.0-rehearsal.1` in both plugins.
- **Bundle:** `nmcpZipAggregation` (release, throwaway key) made a bundle of 356 files that includes both plugin
  trees. The checker passes on the unzipped plugin trees.
- **Inertness:**
  - The sbt/Mill builds have no remote repository; release `publishTo` is still the file repo.
  - `nmcpPublishAggregationToCentralPortal` without the flag or credentials was SKIPPED with "Remote upload
    skipped, missing: -Pkettle.publish.remote=true, mavenCentralUsername, mavenCentralPassword".
- **Missing signing key:** a release without the key fails in both builds with "Signing a release needs
  ORG_GRADLE_PROJECT_signingInMemoryKey, ORG_GRADLE_PROJECT_signingInMemoryKeyPassword in the environment", and no
  plugin directory is written.
- **Snapshot defaults unchanged:**
  - sbt `version` = `0.1.0-SNAPSHOT`, `publishTo` = `build/kettle-test-repo`.
  - Mill `publishVersion` = `0.1.0-SNAPSHOT`.
  - Snapshot publishes of both plugins have 0 `.asc` files. sbt still writes the legacy files for snapshots,
    which the launcher fixtures fall back to.
- **Snapshot release version rejected:** `-DreleaseVersion=1.0.0-SNAPSHOT` fails in both builds;
  `-DreleaseVersion=1.0` fails the format check.
- **Gradle:** `./gradlew help` succeeds (snapshot).
- **Commit hygiene:**
  - `git grep 'BEGIN PGP'` matches only `BEGIN PGP SIGNATURE` in the checker and its test, never a private key.
  - No phase, plan or requirement IDs in the diff, the commits or the PR.

## Deviations from Plan
- [Rule 3] `docs/PUBLISHING.md` does not exist; the docs went into `docs/contributing/publishing.md` (as in 196-02),
  and `modules.md` was also updated.
- [Rule 3] `check_publication.py` was not in the repository (196-02 noted this as well). It was written from
  scratch with its tests (RED then GREEN). Snapshots publish no `.asc`, so the checker leaves signatures optional
  without `--require-signatures`, and it adds `--verify-gpg`.
- [Rule 1] The property is named `-DreleaseVersion` rather than `-Dkettle.release.version`, to mirror Gradle's
  `-PreleaseVersion`. The remote flag stays Gradle-only (`-Pkettle.publish.remote=true`), because the only upload
  is the Gradle nmcp task. DECISIONS.md records this.
- [Rule 1] The plan coordinate `kettle-mill-plugin_mill1` is really `kettle-mill-plugin_mill1_3` (the Scala 3
  suffix is added), as the docs already said.
- [Rule 2] The sbt release dropped the legacy unsuffixed Maven files, which would put a second artifact id in the
  version directory. The Mill release added the md5/sha1 that `publishM2Local` does not write. Both were needed for
  a valid Central bundle.
- [Rule 3] The launcher tests run with the network blocked, so the new meta-build dependency (BouncyCastle) had to
  be pinned in `sbt.tsv` and `mill.tsv`.
- [Re-check vs origin/main] Mill is 1.1.10 (`.mill-version` `1.1.10-jvm`, `.mill-jvm-version` `system`).
  DECISIONS.md's Mill 1.0.6 launcher row is superseded. Mill 1.1.10's own Central client was read
  (`SonatypeCentralPublishModule`, `PgpWorkerSupport`) and not used.
- [Tooling] Context7 MCP and the ctx7 CLI were not available. Mill 1.1.10 javalib sources were read from the
  `-sources.jar` on the Maven mirror, and the sbt docs from scala-sbt.org.
- [Tooling] Maven Central answered 429 locally. The Mill daemon was resolved with
  `COURSIER_REPOSITORIES=ivy2Local|https://cache-redirector.jetbrains.com/maven-central`, and the 1.1.10 launcher
  and exe were fetched from the mirror and matched the pinned sha256.
- [Coordinator] Pushed and opened PR #351 (the plan said no push and no PR). The planning files are staged in the
  scratchpad, because the executor cannot write to `.planning`.
- [Scope] Proving the launchers on a GitHub-hosted runner is still owned by 197-02. The setup is recorded in
  DECISIONS.md.
- PUBLISH-02 is not marked complete (as instructed).

## Known Stubs
None.

## Threat Flags
None. There is no new network surface: the builds only write into local file repositories, and the only upload is
the existing guarded Gradle task.

## Self-Check: PASSED
- Commits 244550cc7, 15a7d27d0, d823f9ca0, c0da7ac1f and 5c541d307 are on origin/build/sbt-mill-release-signing.
- PR #351 is open.
- The checker and its test file exist.
