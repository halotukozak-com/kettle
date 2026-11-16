---
phase: 161-ci-queue-01-queue-control
plan: 02
requirements: [CI-QUEUE-01]
completed: 2026-11-16
---

# 161-02 Summary: labels applied, queue wait measured again

CI-QUEUE-01 stays unticked: the measurement exists, but the goal (shorter short-job queue wait) is not met and the keep-or-drop decision is the user's.

## Applied

- Labels are on the runners (read back 2026-11-16): ubuntu-1 and ubuntu-2 `ci-long`, ubuntu-3 `ci-fast` + `ci-long`, ubuntu-4 `ci-fast`. This differs from the plan (three runners, one fast and two long) because there are four.
- `CI_FAST_RUNNER=ci-fast` and `CI_LONG_RUNNER=ci-long` set 2026-11-14T09:46Z; ci.yml on main routes through them.

## Measurement

Full tables, run ids, caveats and conclusions are in `161-RESULT.md` (`## After`). Same method as Before (job `started_at` minus `created_at`).

| Group | Before (10 runs, 192 jobs) | After, steady view (66 runs, 869 jobs) | After, all (99 runs, 1353 jobs) |
|-------|---------------------------:|---------------------------------------:|--------------------------------:|
| pooled median / p90 | 136 s / 675 s | 839 s / 3915 s | 995 s / 6536 s |
| short median / p90 | 2 s / 135 s | 184 s / 685 s | 174 s / 738 s |
| long median / p90 | 306 s / 766 s | 1408 s / 4671 s | 1734 s / 7748 s |

Run wall-clock (successful runs, no Before value): median 76 min (steady, 53 runs) to 94 min (all, 77 runs).

An older baseline in `research/ci-speedup/A-ci-timing-audit.md` (3 runners, no split; 168 jobs in 7 runs; pooled median 3.6 min, p90 16.0 min) used the same created-to-started definition. It is comparable to the 136 s / 675 s Before in order of magnitude, and both are far below the After numbers.

## Honest reading

- Queue wait is worse after the switch in every view, for short and long jobs alike. The sample is not comparable: After covers two days with a burst of about 20 pull requests, an overnight runner outage (13 runs, waits up to 10 h) and a heavier workflow, against a 10-run Before. The data cannot attribute the rise to the split, and cannot show the split helped.
- A short-only runner (ubuntu-4) still left short jobs waiting about 3 min at the median, so queue time of short jobs is not governed by runner availability alone (one machine's CPU, `needs` ordering counted into the wait, runs queued behind each other).
- Small, overlapping, uncontrolled sample: indicative only.
- The scheduler decision in the CI docs stands; its revisit condition (short-job p90 above 2 min after the split) is met.

## Needs from the user (not decided here)

Options:
1. Keep the split and gather a controlled comparison (a quiet-period run with the variables deleted against one with them set).
2. Drop the split: `gh variable delete CI_FAST_RUNNER` and `gh variable delete CI_LONG_RUNNER` (jobs fall back to `self-hosted`).
3. Add capacity (a second machine) and revisit the scheduler decision.

## Not done

- Plan Task 2 asks for a docs/CI.md labels sentence and separate commits and a push; this run changed no repo file, committed nothing and pushed nothing. The docs file in the repo is `docs/contributing/ci.md`.
- ROADMAP box not ticked.
