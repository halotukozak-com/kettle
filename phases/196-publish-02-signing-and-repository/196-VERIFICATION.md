---
phase: 196-publish-02-signing-and-repository
verified: 2026-12-08
status: passed
score: 5/5 success criteria verified
---

# Phase 196: PUBLISH-02 Verification

**Goal:** Signed artifacts and inert remote targets; credentials and namespace stay user actions.
**Method:** evidence only, from `origin/main` (fc66ab69e), PRs and runs. No builds were run.

| # | Success criterion | Status | Evidence |
|---|---|---|---|
| 1 | Release version + key gives verifying `.asc`; no key fails naming the variable; no release version changes nothing | VERIFIED | PR #328 merged 2026-11-27 (7e633f418): `KettleSigning.kt` + `KettleSigningTest` (RED then GREEN, 4/4); rehearsal recorded in 196-01 (58 `.asc` verified, bad signature detected). `release.yml` "Check the published tree" runs `check_publication.py --require-signatures --verify-gpg`; run 48055886405 passed it with the real key. |
| 2 | Central upload mechanism chosen from a recorded comparison | VERIFIED | `DECISIONS.md` (nmcp vs vanniktech vs JReleaser vs hand-built zip); PR #350 merged 2026-11-29 (76c874c2e). |
| 3 | Remote tasks and `publishPlugins` skipped unless release version, credentials and `-Pkettle.publish.remote=true`; `--validate-only` recorded | VERIFIED | `KettleRemotePublishing.kt` + 5 tests (#350); 196-02 records skipped outputs per missing guard; `--validate-only` result recorded (needs the real portal key, so it is not part of the no-secret dry run, documented in `docs/contributing/release.md`). |
| 4 | No key or token in the repository | VERIFIED | `git grep 'BEGIN PGP PRIVATE KEY'` recorded clean in 196-01/03; release run used environment secrets only. |
| 5 | sbt and Mill plugins: release version, signing, inert publication, checker coverage; conditional on hosted-runner launchers | VERIFIED | PR #351 merged 2026-11-30 (e068aaf98); both plugin trees signed and in the nmcp bundle; hosted-runner launchers proven by dry run (run 46434089071, PR #353) and by release run 48055886405 (sbt 1.x, sbt 2.x, Mill steps green). |

## User checkpoint (credentials)
Portal token and signing key: present, used by release run 48055886405 (Central upload reached validation). Plugin-portal key/secret: the step "Publish the Gradle plugins to the plugin portal" succeeded in that run. Private vulnerability reporting: `enabled: true` (GitHub API). Namespace `com.halotukozak`: applied.

## Caveats (not gaps)
- 196-02's PR #350 and #351 were pushed by the coordinator, against the plan text; irrelevant to the outcome.
- First Gradle-plugin publication on the plugin portal is waiting for approval by Gradle engineers; that is external and belongs to PUBLISH-04, not to this phase's wiring.

## Requirement
PUBLISH-02: fully delivered, safe to tick.
