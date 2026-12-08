---
phase: 152-ci-cost-01-cut-ci-billable-minutes-reduced-push-matrix-night
verified: 2026-12-08
status: gaps_found
verdict: PARTIAL
score: 1/4 PASS at HEAD, 1 PASS superseded, 2 FAIL (3 criteria of the v0.29 text)
requirements: [CI-COST-01]
---

# Phase 152 (CI-COST-01) Verification

Criteria are the reconciled ones in `milestones/v0.29-ROADMAP.md` (the main ROADMAP only keeps a one-line summary). Verified against `origin/main` fc66ab69e.

## Cited commits and PRs

| Item | State |
|---|---|
| PR #243 (152-01), merge f0fba8cf6, commit ca4b06bb8 | MERGED, on main |
| PR #245 (152-03), merge c5fbcfbcc, commit fe231f055 | MERGED, on main |
| PR #248 (152-04), commits 4233e3427, 4eb170cf8 | CLOSED unmerged; commits not on main |
| 152-05 | dropped, no SUMMARY, no `152-RESULT.md` |
| PR #50 (runner routing) | MERGED, 2a3f308d8 |

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | Runner routing on `CI_FAST_RUNNER`/`CI_LONG_RUNNER`; every self-hosted run shows a note; docs/CI.md documents the mirror and runner risks | FAIL at HEAD (delivered, then superseded) | PR #243 landed, but PR #383 ("Run ... on GitHub-hosted runners", commits fd425297c, acdbf309e) moved CI to `ubuntu-latest`: `ci.yml` has only `runs-on: ubuntu-latest`, no self-hosted notice step, and `docs/contributing/ci.md` has no "Self-hosted runner notes" section and no mirror text (grep empty). Superseded by the owner's decision to leave self-hosted runners, not a defect. |
| 2 | Push Scala legs stay; chosen groups leave the push path, implemented once in `select_tests.py`; schedule and dispatch run everything; separate nightly concurrency group | PASS | `select_tests.py` line 17 `PUSH_DEFERRED = ("test-kt", "test-gradle-plugin")`, push selects the rest; `ci.yml` has `schedule` cron and `workflow_dispatch` with no path filter and a concurrency group suffix `nightly`/`ci`. I ran `python3 -m unittest test_select_tests` in `.github/scripts`: 44 tests OK, including `test_push_selects_everything_except_the_groups_deferred_to_the_nightly`. The `collect-reports` job and artifact contract were later removed (artifact quota), so that sub-clause no longer applies. |
| 3 | The trigger path filter excludes only audit-proven unread paths and a unit test keeps it so | FAIL | #248 (guard test `test_workflow_paths.py`, `push_paths_read.txt`) was closed unmerged. On main the filter is `'**'`, `'!**.md'`, `'docs/**.md'`, `'README.md'`; no guard test exists in `.github/scripts`. The known gap (markdown read by tests, e.g. test-resource READMEs, examples READMEs) is only partly covered by the `docs/**.md` re-include. |
| 4 | Wall-clock, critical path and queue time before/after from `gh api` data in `152-RESULT.md`, or CI-PENDING; actionlint passes | FAIL | Only the "before" half exists: `152-BASELINE.md` (5 push runs, median 36m28s, from `gh api`). No `152-RESULT.md`, no "after" measurement (152-05 dropped by the owner). Whether actionlint passes on the current workflows was not run here. v0.29-REQUIREMENTS records the first green main run 44752482825, not a before/after delta. |

## Requirements

- CI-COST-01: PARTIAL (accepted deviation recorded by the owner on 2026-11-20). Delivered and still true: push deferral of `test-kt` and `test-gradle-plugin` to the nightly with a tested selector. Not delivered or superseded: self-hosted notes/docs, path-filter guard, before/after measurement. Keep unticked.
