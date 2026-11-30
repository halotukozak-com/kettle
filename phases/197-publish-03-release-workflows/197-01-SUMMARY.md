---
phase: 197-publish-03-release-workflows
plan: 01
subsystem: ci
tags: [workflows, secrets, runners]
provides: [.github/scripts/check_workflows.py]
status: complete (PR #353 open, draft, not merged)
---

# Phase 197 Plan 01: Workflow safety checker Summary

`check_workflows.py [--publishing NAME[,NAME...]]... FILE [FILE...]` is stdlib-only (minimal indentation parser; PyYAML is not
used anywhere under `.github/scripts`). It prints `file:job: problem` to stderr, exits 1 on findings and 2 on usage errors
(argparse, no files).

Rules, every file: (a) a job with `secrets.` or `environment:` whose `runs-on` contains `self-hosted` (also through a `vars.X || 'self-hosted'`
expression); (b) `pull_request_target`; (e) `secrets.` in a job not named `publish`, or outside any job (top-level `env`).
Rules, only files named by `--publishing` (matched by basename): (c) `uses:` not pinned to a 40-character SHA (local `./` actions exempt);
(d) no workflow-level `permissions:`. Comments are stripped first, so text in comments never triggers a rule.

## Commits (PR #353, branch ci/release-workflow-dry-run)
- d0c74df33 test: 23 tests, written first (RED: module missing)
- 87e607898 feat: the checker (GREEN: 23/23)

## Verification
- `check_workflows.py ci.yml scala-nightly.yml external-tools.yml`: clean. `--publishing release.yml` with no files: exit 2.
- Test showing `ci.yml` named as publishing fails (c) and (d).
- Whole helper suite: 254 tests OK.

## Deviations
- None for this plan. 170-04 dependency ignored as instructed.
