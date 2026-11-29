---
phase: 196-publish-02-signing-and-repository
plan: 02
subsystem: release
tags: [publishing, maven-central, gradle-plugin-portal, nmcp]
requires: [196-01]
provides: [inert Central Portal and plugin portal upload tasks, upload mechanism decision]
affects: [196-03 sbt/Mill publication, 197 release workflow]
key-files:
  created: [buildSrc/src/main/kotlin/KettleRemotePublishing.kt, buildSrc/src/test/kotlin/KettleRemotePublishingTest.kt, .planning/phases/196-publish-02-signing-and-repository/DECISIONS.md]
  modified: [build.gradle.kts, kettle-gradle-plugin/build.gradle.kts, gradle/libs.versions.toml, docs/contributing/publishing.md]
decisions:
  - "Central upload via nmcp 1.6.2 (aggregation of existing publications), USER_MANAGED, publishingTimeout 0"
  - "Plugin portal via com.gradle.plugin-publish 2.2.1, applied only for a release version"
  - "Three guards on every upload task: releaseVersion, -Pkettle.publish.remote=true, non-blank credentials; --validate-only exempt"
  - "Credential property names follow the org precedent (sure): mavenCentralUsername/Password, signingInMemoryKey/Password; org secrets SONATYPE_*/PGP_* map onto them"
completed: 2026-11-29
status: partial (Tasks 1 and 3 done; Task 2 user checkpoint open)
---

# Phase 196 Plan 02: Remote targets Summary

nmcp bundles every existing release publication into one USER_MANAGED Central Portal deployment and
`com.gradle.plugin-publish` covers the plugin portal; both only exist in release builds and every upload task is
skipped unless the release version, `-Pkettle.publish.remote=true` and the credentials are all present.

PR #350 (https://github.com/halotukozak-com/kettle/pull/350), branch `build/publish-remote-targets`, head
`48d826ad5c83af875615da3f35b6b69ba42321d4`. Not merged.

## Commits
- db9445996 test: failing KettleRemotePublishingTest (RED: unresolved `remoteUploadBlockers`)
- 41b7ec1b0 feat: KettleRemotePublishing.kt, nmcp + plugin-publish wiring, catalog entries
- 48d826ad5 docs: "Remote repositories" section in docs/contributing/publishing.md

## Task 1 (spike)
DECISIONS.md: comparison of nmcp, vanniktech (proven in the org's `sure` repo), JReleaser and a hand-built zip;
pick nmcp (reuses the build's own publications and signing helper; vanniktech would own them); env/secret mapping;
sbt and Mill upload path (primary: shared nmcp bundle; fallback: sbt >= 1.11 `sonaUpload`, Mill
`SonatypeCentralPublishModule --shouldRelease false`) and hosted-runner launchers (`sbt/setup-sbt@v1`, Mill
1.0.6 bootstrap script from Maven Central).

## Task 2 (checkpoint, not performed)
Recorded in DECISIONS.md: 1 namespace done (user-confirmed); 2 portal token and 4 signing key present as org
secrets (keyserver publication not verified); 3 plugin portal key/secret open; 5 private vulnerability reporting open.

## Task 3 verification (nothing uploaded)
- `./gradlew -p buildSrc test --tests KettleRemotePublishingTest`: RED compile failure, GREEN 5/5; `ktlintCheck` green.
- Plan verify `-PreleaseVersion=0.0.0-rehearsal.1 :kettle-model:tasks --all | grep -ci 'portal\|central'`: 5.
- Snapshot `tasks --all`: 0 nmcp/portal tasks; snapshot `nmcpPublishAggregationToCentralPortal`: task not found.
- Release, `--dry-run nmcpPublishAggregationToCentralPortal :kettle-gradle-plugin:publishPlugins`: both SKIPPED.
- Release, executed with `-x nmcpZipAggregation -x nmcpCheckAggregationFiles`: SKIPPED, "missing:
  -Pkettle.publish.remote=true, mavenCentralUsername, mavenCentralPassword"; with the flag: "missing:
  mavenCentralUsername, mavenCentralPassword".
- Release + throwaway key, `publishPlugins` (no flag): SKIPPED, "missing: -Pkettle.publish.remote=true,
  gradle.publish.key, gradle.publish.secret".
- `publishPlugins --validate-only` + throwaway key: everything built and signed, then fails only on the missing
  credentials ("Missing publishing keys..."), i.e. it does not validate without the portal key.
- `nmcpZipAggregation`: 320 files, 13 POMs (11 libraries + 2 markers), 58 `.asc` verified with gpg, md5+sha1 for
  every artifact, no maven-metadata. Keyrings under /tmp/kg.* removed (0 left).
- Group: `group = "com.halotukozak"` in the root build; docs say the same; bundle paths all under `com/halotukozak`.
- `git grep 'BEGIN PGP PRIVATE KEY'`: no match; no phase/requirement IDs in diff or commits.

## Deviations from Plan
- [Rule 3] `docs/PUBLISHING.md` does not exist; edited `docs/contributing/publishing.md`.
- [Rule 3] The publication checker is not in the repo (decision publish-checker-local) and the earlier scratchpad
  copy is gone; group and signature checks were done directly on the nmcp bundle instead.
- [Coordinator] Secret names reuse the org secrets (SONATYPE_USERNAME/PASSWORD, PGP_PRIVATE_KEY/PASSPHRASE)
  instead of the plan's SIGNING_KEY names; Gradle property names follow the `sure` precedent.
- [Coordinator] Pushed and opened PR #350 (plan said no push/PR).
- [Tooling] Context7 MCP and ctx7 CLI unavailable; upstream docs fetched directly.
- [Tooling] The executor could not write into the .planning worktree (harness isolation); DECISIONS.md and this
  summary were staged in the session scratchpad for the coordinator to copy and commit.
- PUBLISH-02 not marked complete (checkpoint open).

## Self-Check: PASSED
Commits db9445996, 41b7ec1b0, 48d826ad5 on origin/build/publish-remote-targets; PR #350 open.
