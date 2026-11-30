---
phase: 197-publish-03-release-workflows
plan: 02
subsystem: ci
tags: [publishing, dry-run, github-hosted, sbt, mill]
requires: [197-01, 196-03]
status: complete (PR #353 open, draft, not merged)
---

# Phase 197 Plan 02: Publishing dry-run workflow Summary

`.github/workflows/publish-dry-run.yml`: `pull_request` (path filter) and `workflow_dispatch`, `ubuntu-latest`,
`permissions: contents: read`, no `secrets.`, every `uses:` pinned by SHA, `persist-credentials: false`. One job `dry-run`:
JDK 21, setup-gradle, `sbt/setup-sbt` (SHA-pinned v1), pinned Mill 1.1.10 launcher script and exe fetched and sha256-verified through
`prefetch_pins.py` and `.github/tool-pins/mill-dist.tsv`, `MILL_FINAL_DOWNLOAD_FOLDER` filled with the exe. A throwaway rsa3072 key
is generated in a job-local `GNUPGHOME` (each key line and the passphrase masked, written to `GITHUB_ENV` with a heredoc delimiter).
It publishes all eleven Gradle modules (`publishAllPublicationsToKettleTestRepoRepository`), then `sbt publish` and Mill
`publishM2Local --m2RepoPath ../build/kettle-test-repo` into the same tree, runs `check_publication.py --require-signatures --verify-gpg`,
builds the Central bundle (`nmcpZipAggregation`, no remote flag) and asserts both plugin trees are in it, then runs the helper
suite and `check_workflows.py`.

## Result on CI (GitHub-hosted ubuntu-latest)
- Final run https://github.com/halotukozak-com/kettle/actions/runs/46434089071 (head 037687a89): success, every step.
- **sbt (`sbt/setup-sbt`, sbt 1.10.7) and Mill 1.1.10 (pinned launcher script) both publish signed trees on the hosted runner.
  Their publication stays in 1.0.0.**
- No private key block appears in the run log.

## Findings and fixes (earlier runs)
1. Run 46428401686 (077e3a59c): `publishToMavenLocal` writes no `.md5`/`.sha1`, and the checker's `--docs` check failed because
   `docs/contributing/publishing.md` names ids in a table, not `group:artifact`. Fix: publish to the file repository
   (`kettleTestRepo`, writes checksums) and drop `--docs`.
2. Same run: the checker required jar/sources/javadoc for the two Gradle plugin marker artifacts, which are POM-only.
   Fix (test first, 05d19db0d; then in the checker): a version directory with none of the three jars needs only the POM.
3. Run 46429992627: `nmcpZipAggregation` failed on a clean machine, `Could not find com.gradleup.nmcp:nmcp-tasks:1.6.2`
   (root project had no Central repository; locally the mirror init script hid this). Real release-path bug. Fix in
   `build.gradle.kts` (release block): `repositories { mavenCentral() }`.
4. Run 46431828087: `publishPlugins --validate-only` needs keys, and with placeholder keys the portal answers `Unauthorized!`
   (run 46432803421). It cannot be part of a no-secret dry run. Removed; `publishing.md` corrected (it claimed the validation
   needs no real key).

## Commits
d0c74df33, 87e607898 (plan 01); 077e3a59c workflow + docs/contributing/ci.md; 05d19db0d test; adad2e3a8 checker POM-only + workflow rework;
e1b991beb build.gradle.kts mavenCentral; 974092c1d placeholder keys (superseded); 037687a89 drop plugin-portal validation.

## Deviations
- [Rule 1] `check_publication.py` POM-only artifacts and the nmcp repository fix (above), both found by the dry run.
- [Rule 3] `docs/PUBLISHING.md`/`docs/CI.md` do not exist; used `docs/contributing/publishing.md` and `docs/contributing/ci.md`.
- Gradle publication uses `publishAllPublicationsToKettleTestRepoRepository` instead of `publishToMavenLocal` (checksums), one tree for all.
- `COURSIER_REPOSITORIES` set to the JetBrains Central mirror, as in `ci.yml`.
- Plugin portal validation dropped (needs a real credential); it belongs to the release job (plan 03).
- Pushed and opened draft PR #353 on the coordinator's override.
- PUBLISH-03 not marked complete (plan 197-03 outstanding).
