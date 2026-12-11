---
phase: 198-publish-04-rehearsal-and-runbook
verified: 2026-12-11
status: passed
score: 3/3 rewritten success criteria verified
---

# Phase 198: PUBLISH-04 Verification

**Goal (rewritten 2026-12-11 by the user):** The release path is proven before `v1.0.0` by the real pre-release publications `v1.0.0-RC1` and `v1.0.0-RC2`; the staged rehearsal and the separate runbook are replaced, and no `docs/contributing/release.md` is written.
**Method:** fresh checks on 2026-12-11 against `origin/main` (7a5e0e2a2), `gh run view`, and `curl` on Maven Central and the Gradle plugin portal. No Gradle build was run. Plans 198-01 and 198-02 are superseded, not executed.

| # | Criterion (as rewritten) | Verdict | Evidence |
|---|--------------------------|---------|----------|
| 1 | `v1.0.0-RC1` and `v1.0.0-RC2` went through the tag-gated release workflow, the second end to end | VERIFIED | Tags `v1.0.0-RC1`, `v1.0.0-RC2` exist; GitHub pre-releases for both. `release.yml` run 48418325799 on `v1.0.0-RC2` (2026-12-09): `gate` success, `publish` success. RC1 runs 48055886405 and 48046988766: `gate` success, `publish` failed at the step "Upload to Maven Central" (see Gaps). |
| 2 | Central and the plugin portal list RC1/RC2 | VERIFIED | `repo1.maven.org/.../kettle-model/maven-metadata.xml` lists 1.0.0-RC1 and 1.0.0-RC2; `plugins.gradle.org/plugin/com.halotukozak.kettle` and `.../com.halotukozak.kettle.consumer` both show 1.0.0-RC2 (all fetched 2026-12-11). |
| 3 | The release steps live in the workflow and `docs/contributing/publishing.md`; no further runbook required | VERIFIED (by decision) | The runbook was dropped by the user on 2026-12-11. `docs/contributing/publishing.md` exists on main. Whether it alone lets a maintainer release `v1.0.0` was not re-read in this pass. |

## Gaps

- RC1's two workflow runs ended `failure` at the Central upload step, yet Central lists RC1 and the GitHub pre-release exists. The cause of this mismatch (upload accepted but status polling reported failure, or a manual publish) was not investigated; the logs were not read.
- `publishing.md` completeness against the real release flow was not audited here.
