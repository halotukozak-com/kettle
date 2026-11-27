---
phase: 196-publish-02-signing-and-repository
plan: 01
subsystem: release
tags: [publishing, signing, gradle, gpg]
requires: [195-02]
provides: [release signing with in-memory key]
affects: [197 release workflow]
key-files:
  created: [buildSrc/src/main/kotlin/KettleSigning.kt, buildSrc/src/test/kotlin/KettleSigningTest.kt]
  modified: [build.gradle.kts, docs/contributing/publishing.md]
decisions:
  - "Signing plugin applied only when -PreleaseVersion is set; snapshot builds never sign even with a key in env"
  - "Missing key/password fails the Sign tasks (doFirst), not configuration, so non-signing tasks still run with a release version"
  - "Both signingInMemoryKey and signingInMemoryKeyPassword required"
completed: 2026-11-26
---

# Phase 196 Plan 01: Release signing Summary

Release builds sign every publication (11 libraries incl. the kettle-runtime derived-stdlib classifier jar, 2 plugin markers; 58 `.asc`) with an armored in-memory key from `ORG_GRADLE_PROJECT_signingInMemoryKey` / `...Password`; missing variables fail the sign tasks with a message naming them; snapshot builds are untouched.

PR #328 (https://github.com/halotukozak-com/kettle/pull/328), branch `build/sign-release-publications`, head `f0f8bf207ceb93bfdd98af652827584103bebe76`. Not merged.

## Commits
- d9d80cbab test: failing KettleSigningTest (RED: unresolved `missingSigningProperties`)
- 797ed93a4 feat: KettleSigning.kt + root wiring
- fdcabe021 docs: Signing section in docs/contributing/publishing.md
- f0f8bf207 style: ktlint function-signature/indent fix

## Red/green
- `./gradlew -p buildSrc test --tests KettleSigningTest`: RED compile failure, GREEN 4/4.
- Rehearsal script `scratchpad/publish/tools/rehearse.sh <worktree> key|nokey|snapshot` (checker `scratchpad/publish/tools/check_publication.py --require-signatures`), release version `0.0.0-rehearsal.1`, `-Dmaven.repo.local` in scratchpad:
  - before wiring, key in env: gradle 0, checker 1 (58 unsigned)
  - before wiring, no key: gradle 0 (nothing fails)
  - after, no key: gradle 1, "Signing a release needs signingInMemoryKey, signingInMemoryKeyPassword (set ORG_GRADLE_PROJECT_... in the environment)"
  - after, key: gradle 0, checker 0 "OK: 11 modules + 2 markers, 58 signatures verified"; appended byte to kettle-model POM -> "bad signature", exit 1
  - after, snapshot with key in env: gradle 0, 0 `.asc`, artifact set OK
  - keyring removed after each run (trap cleanup).
- Configuration cache: stored then reused for both snapshot and release-version `:kettle-model:generatePomFileForMavenPublication`.
- `./gradlew ktlintCheck detektMain detektTest`: green after one ktlint fix.
- `git grep 'BEGIN PGP PRIVATE KEY'`: no match.

## Deviations from Plan
- [User override] `check_publication.py` and its test NOT added to the repo (decision publish-checker-local); checker with `--require-signatures` lives in `scratchpad/publish/tools/`. Plan task 1 (Python RED) replaced by the buildSrc unit test plus recorded rehearsal red/green.
- [Rule 3] `docs/PUBLISHING.md` does not exist; the publishing doc on main is `docs/contributing/publishing.md`, extended there. Also updated its "Signing key" open item.
- [Rule 3] gpg-agent socket path too long under the scratchpad on macOS; the scratchpad keyring is reached through a short `/tmp/kg.*` symlink, removed with the keyring. The limit is documented.
- Rehearsal key is RSA 3072; docs recommend e.g. RSA 4096 for the real key.
- Configuration cache note: with a key present, the in-memory signatory becomes part of the (encrypted) CC entry; fine for an ephemeral release runner, worth keeping in mind for the release workflow.

## Self-Check: PASSED
Files exist on branch; commits d9d80cbab, 797ed93a4, fdcabe021, f0f8bf207 present on origin/build/sign-release-publications.
