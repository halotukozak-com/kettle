# Phase 158 live run (2026-11-13)

Repository: `halotukozak-com/kettle` (private, GitHub Free). Each point ran only after the user's explicit ack.

## Point 1 (ack: "punkt 1 ack") - merge settings, applied
- Merge commit only (squash and rebase off), delete branch on merge on, update branch on, Projects off.
- Auto-merge: `PATCH allow_auto_merge=true` is accepted but reads back `false` on the private free plan; recorded as blocked.

## Point 2 (ack: "punkt 2 ack") - master renamed to main, applied
- Gate: CI run 43448289536 on rewritten master (252ebffb) finished `success` before the rename.
- `POST /branches/master/rename new_name=main`; local `git branch -m master main`, upstream set to `origin/main`, `origin/HEAD` -> `main`.
- Follow-up PR #34 (`ci/branch-main`): `ci.yml` triggers and `cache-read-only` expressions and `docs/CI.md` name only `main`.
- Open: delete `origin/master` once PR #34 is green and merged.

## Point 3 (ruleset, branch protection, secret scanning, push protection, auto-merge) - blocked, deferred
- API answers 403 on a private repo on the free plan. User decision 2026-11-13: review these settings (and the Actions allow-list and SHA pinning) when the repository is made public; owned by milestone v1.0.0.
- Read-only facts 2026-11-13: default `GITHUB_TOKEN` permissions `read`, Actions cannot approve PRs, `allowed_actions=all`, `sha_pinning_required=false`.
- Dependabot security updates: not enabled, by user decision.
- Convention until protection exists: every change to `main` goes through a PR (not enforced); `planning` is committed directly.
