---
phase: 158-repository-settings-parity-with-the-sibling-repositories
plan: 03
requirements-completed: []
requirements-partial: [REPO-SETTINGS-01]
completed: 2026-11-13
---
# Phase 158 Plan 03: Ruleset, protection, secret scanning Summary

Not applied: blocked and deferred (recorded in `158-LIVE-RUN.md`, point 3).

- The settings API answers 403 on a private repository on the GitHub Free plan, so the ruleset, classic branch protection,
  secret scanning and push protection could not be applied.
- **User decision 2026-11-13:** review these settings, the Actions allow-list and SHA pinning when the repository is made
  public; owned by milestone v1.0.0. Dependabot security updates stay off by user decision.
- Read-only facts: default `GITHUB_TOKEN` permissions `read`, Actions cannot approve PRs, `allowed_actions=all`,
  `sha_pinning_required=false`.
- Convention until protection exists: every change to `main` goes through a PR (not enforced); `planning` is committed
  directly.

## Deviations from Plan

- `158-PREPUBLIC.md` (blocker proof and pre-public checklist, task 1) was never written; the pre-public checklist
  is carried into milestone v1.0.0. The scalafmt required check stays deferred to backlog 999.9.
