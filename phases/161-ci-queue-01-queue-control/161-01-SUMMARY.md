---
phase: 161-ci-queue-01-queue-control
plan: 01
requirements: [CI-QUEUE-01]
completed: 2026-11-14
---

# 161-01 Summary: route CI jobs by runner label

CI-QUEUE-01 stays unticked; plan 02 (apply the labels, switch the variables on, measure again) is still open.

## Delivered

- Short jobs (resolve/matrix, lint, build, collect-reports) ask for `vars.CI_FAST_RUNNER`, jobs that run a test suite ask for `vars.CI_LONG_RUNNER`. Both fall back to `self-hosted`, so nothing changes until the variables are set.
- `max-parallel: 2` on the five long matrix jobs.
- `docs/CI.md` section covering the labels, the variables, rollback and the scheduler decision (not worth it now).
- Baseline queue wait from 10 runs (192 jobs), recorded in the pull request description: median 136 s, p90 675 s; short jobs median 2 s, p90 135 s; long jobs median 306 s, p90 766 s. Small sample with overlapping runs, not a benchmark.
- Checked with actionlint (exit 0); no Gradle run. Merged to `main`.

## Not covered

- `161-RESULT.md` was not written; the baseline numbers exist only in the pull request description.
- Labels on the runners and the repository variables (plan 02, user action).
