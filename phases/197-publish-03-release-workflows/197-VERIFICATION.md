---
phase: 197-publish-03-release-workflows
verified: 2026-12-08
status: passed
score: 4/4 success criteria verified (criterion 3 with a deviation from its wording, override suggested)
overrides_suggested:
  - must_have: "release.yml runs verify, the CI gate (via workflow_call), the approved publish job and the GitHub release; secrets only in publish"
    reason: "Redesigned in #386 and #394: two jobs (gate, publish); the gate takes the version, checks main, docs pin and an existing green ci.yml run on the commit (final releases only); the GitHub release is a step of publish; no workflow_call on ci.yml."
    accepted_by: "pending owner"
    accepted_at: "pending"
---

# Phase 197: PUBLISH-03 Verification

**Goal:** Tag-gated release behind approval, and a secret-free dry run on pull requests; secrets never reach a self-hosted runner.
**Method:** evidence only, from `origin/main` (fc66ab69e), PRs, runs and the repository settings API. No builds were run.

| # | Success criterion | Status | Evidence |
|---|---|---|---|
| 1 | `check_workflows.py` rules; empty file set fails; ci.yml and scala-nightly pass without a publishing list | VERIFIED | `.github/scripts/check_workflows.py` + `test_check_workflows.py` on main (PR #353, 87e607898 after red d0c74df33; 23 tests). Rules present: self-hosted + secrets/environment, `pull_request_target`, secrets outside `publish`, pins and `permissions` only for `--publishing` files. Run in `publish-dry-run.yml` over all workflows. |
| 2 | `publish-dry-run.yml` green on hosted runners, throwaway key, no secret, Gradle modules + sbt + Mill, proven on a draft PR | VERIFIED | File on main: `ubuntu-latest`, `pull_request` trigger, no `secrets.`, key generated in job. PR #353 (draft, merged 2026-11-30): run 46434089071 success. Later runs on PRs `ci/release-rehearsal`, `fix/nmcp-user-managed`, `fix/nmcp-automatic` (#400): success (e.g. 48057394917, 48048374714). |
| 3 | `release.yml` runs verify, CI gate via `workflow_call`, approved publish, GitHub release; secrets only in `publish` | VERIFIED WITH DEVIATION | Wording not met literally: no `workflow_call`, no separate verify/github-release jobs. Delivered shape (PRs #386, #392, #394): `gate` job (tag only, version from `release_version.py`, commit on main, for final releases docs pin and a successful `ci.yml` run on the commit) then `publish` (environment `release`, GitHub-hosted, the only job with `secrets.`, ends with `gh release create`). Weaker point: a pre-release needs no green CI run by design. Secrets rule enforced by `check_workflows.py` in the dry run. Run 48055886405 (tag v1.0.0-RC1) went `gate` then `publish`, both success; Central upload reached "passed validation" (USER_MANAGED); GitHub pre-release v1.0.0-RC1 exists. |
| 4 | Docs describe the path, secrets by name only | VERIFIED | `docs/contributing/release.md` on main (not `docs/PUBLISHING.md`, which never existed): jobs, secrets table with names only, command order, checklist. |

## User checkpoint: environment `release`
GitHub API: required reviewers set (1 user); deployment policies: branch `main`, tag `v*`; rulesets "default" (branch) and "tag change" (tag) active.

## Plan 197-03
Has no SUMMARY in the planning tree until now; `197-03-SUMMARY.md` written from evidence. Its original design (workflow_call, three jobs, `docs/PUBLISHING.md`) was superseded by #386/#394.

## Requirement
PUBLISH-03: delivered. Tick is safe if the owner accepts the criterion 3 deviation (suggested override above); the intent (tag gate, CI gate for finals, approval, secrets only in `publish`, GitHub release) is met.

## Not proven here
- Central Portal "18 of 18 components validated" is in the portal UI; the run log shows only "deployment has passed validation".
- Anything about publication actually being public: not claimed, belongs to PUBLISH-04.
