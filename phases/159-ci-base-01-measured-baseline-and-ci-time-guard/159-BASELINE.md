# CI baseline after PR #36

Taken 2026-11-13T17:53Z, read-only (gh GETs only), with `.github/scripts/ci_timing.py` from branch `ci/159-baseline`.

## Method

After-sample command (the dump is written by this same invocation):

```
python3 -I .github/scripts/ci_timing.py --workflow ci.yml --limit 60 --since 2026-11-13T17:09:00Z \
  --dump 159-baseline-dump.json --format markdown
```

Recompute offline, byte-identical to the tables below: `python3 -I .github/scripts/ci_timing.py --input 159-baseline-dump.json`.

Definitions: wall = run `updatedAt - startedAt`; queue = job `started_at - created_at` (`created_at` is when the job's dependencies were satisfied); runner-minutes = sum of `completed_at - started_at` over jobs that had a runner. Runs that are cancelled or unfinished, and jobs without a runner, are counted but excluded from wall, minutes and queue. Push statistics use only runs of the configured branch (`--branch`, default `main`).

Runner type: every job ran on the self-hosted pool (`self-hosted`, runner names `ubuntu-1..3`; all three share one machine). The runner string is part of each job row.

## Sample caveat

Only 2 main runs exist after PR #36 (43469900016 and 43469909290, both created 17:09Z, both push to main) and 0 pull_request runs. N=2 means median and p90 are interpolations between two values and carry no statistical weight. The command, not these numbers, is the deliverable: re-run it with the same `--since` once more runs have landed. The two runs were created four seconds apart, so they compete for the same three runners; wall and queue figures are likely inflated by that (not isolated here).

## After PR #36 (since 2026-11-13T17:09:00Z)

### push

2 runs, 48 jobs; excluded runs: 0 cancelled, 0 not_finished, 0 other_branch; 0 reruns; 0 jobs that never got a runner are left out of minutes and queue.

| metric | median | p90 |
|---|---|---|
| run wall-clock | 22.8 | 29.5 |
| runner-minutes per run | 29.5 | 34.6 |
| job queue wait | 3.9 | 11.5 |

| job | n | median min | p90 min | queue median | queue p90 | runner |
|---|---|---|---|---|---|---|
| build (Scala 3.9.0) | 2 | 0.4 | 0.4 | 0.0 | 0.0 | self-hosted:ubuntu-2,ubuntu-3 |
| collect-reports (Scala 3.10.1) | 2 | 0.2 | 0.2 | 0.0 | 0.0 | self-hosted:ubuntu-3 |
| collect-reports (Scala 3.3.9) | 2 | 0.2 | 0.2 | 0.0 | 0.0 | self-hosted:ubuntu-1 |
| collect-reports (Scala 3.9.0) | 2 | 0.3 | 0.3 | 0.0 | 0.0 | self-hosted:ubuntu-2 |
| lint (Scala 3.9.0) | 2 | 0.6 | 0.6 | 0.0 | 0.0 | self-hosted:ubuntu-1,ubuntu-3 |
| plugin on Kotlin 1.9 (Scala 3.9.0) | 2 | 0.4 | 0.4 | 6.5 | 9.1 | self-hosted:ubuntu-1,ubuntu-2 |
| plugin on Kotlin 2.0 (Scala 3.9.0) | 2 | 1.4 | 2.2 | 5.2 | 9.4 | self-hosted:ubuntu-2,ubuntu-3 |
| plugin on Kotlin 2.1 (Scala 3.9.0) | 2 | 1.2 | 1.9 | 11.4 | 12.6 | self-hosted:ubuntu-3 |
| plugin on Kotlin 2.2 (Scala 3.9.0) | 2 | 2.1 | 2.1 | 3.4 | 6.1 | self-hosted:ubuntu-1,ubuntu-3 |
| plugin on Kotlin 2.3 (Scala 3.9.0) | 2 | 1.5 | 2.3 | 8.8 | 12.0 | self-hosted:ubuntu-1 |
| plugin on Kotlin 2.4 (Scala 3.9.0) | 2 | 0.4 | 0.4 | 8.2 | 13.1 | self-hosted:ubuntu-1,ubuntu-2 |
| resolve Scala 3 matrix | 2 | 0.3 | 0.3 | 0.0 | 0.0 | self-hosted:ubuntu-2,ubuntu-3 |
| showcase (Scala 3.10.1) | 2 | 0.6 | 0.6 | 4.2 | 7.5 | self-hosted:ubuntu-1,ubuntu-2 |
| showcase (Scala 3.3.9) | 2 | 0.5 | 0.5 | 8.1 | 9.6 | self-hosted:ubuntu-1,ubuntu-3 |
| showcase (Scala 3.9.0) | 2 | 0.8 | 1.0 | 5.9 | 7.3 | self-hosted:ubuntu-2,ubuntu-3 |
| test-gradle-plugin (Scala 3.10.1) | 2 | 4.4 | 4.5 | 2.4 | 3.3 | self-hosted:ubuntu-1,ubuntu-2 |
| test-gradle-plugin (Scala 3.3.9) | 2 | 0.4 | 0.4 | 9.2 | 9.8 | self-hosted:ubuntu-3 |
| test-gradle-plugin (Scala 3.9.0) | 2 | 2.5 | 4.2 | 1.2 | 1.7 | self-hosted:ubuntu-2 |
| test-plugin (Scala 3.10.1) | 2 | 2.5 | 2.6 | 6.4 | 6.9 | self-hosted:ubuntu-1,ubuntu-3 |
| test-plugin (Scala 3.3.9) | 2 | 1.4 | 2.2 | 12.5 | 13.3 | self-hosted:ubuntu-2 |
| test-plugin (Scala 3.9.0) | 2 | 1.8 | 2.9 | 6.8 | 9.8 | self-hosted:ubuntu-1,ubuntu-3 |
| test-rest (Scala 3.10.1) | 2 | 1.9 | 2.1 | 6.0 | 9.7 | self-hosted:ubuntu-1,ubuntu-3 |
| test-rest (Scala 3.3.9) | 2 | 1.9 | 2.1 | 10.0 | 11.0 | self-hosted:ubuntu-2 |
| test-rest (Scala 3.9.0) | 2 | 1.8 | 1.9 | 5.8 | 10.4 | self-hosted:ubuntu-3 |

N is the number of runs behind each number; p90 is close to the maximum when N is small.

### pull_request

0 runs, 0 jobs; excluded runs: 0 cancelled, 0 not_finished, 0 other_branch; 0 reruns; 0 jobs that never got a runner are left out of minutes and queue.

| metric | median | p90 |
|---|---|---|
| run wall-clock | n/a | n/a |
| runner-minutes per run | n/a | n/a |
| job queue wait | n/a | n/a |

| job | n | median min | p90 min | queue median | queue p90 | runner |
|---|---|---|---|---|---|---|

N is the number of runs behind each number; p90 is close to the maximum when N is small.

Deltas against a baseline are not computed by this script; subtract two tables by hand.

## Before (24-job layout)

Produced by the script, not copied from the research note. The seven run ids named in the CI timing audit were fetched with `--run-id` and dumped to `159-before-dump.json`:

```
python3 -I .github/scripts/ci_timing.py --branch master --run-id 43451488171 --run-id 43448289536 \
  --run-id 43443130129 --run-id 43437939123 --run-id 43432803042 --run-id 43420717375 --run-id 43416897582 \
  --dump 159-before-dump.json --format markdown
```

Recompute: `python3 -I .github/scripts/ci_timing.py --input 159-before-dump.json --branch master`.

Findings about the sample:

- Five of the seven runs are push runs on branch `master` (the branch was renamed to `main` later the same day), two are pull_request runs (43451488171, 43437939123). The default `--branch main` therefore dropped all five push runs as other_branch and fetched no jobs for them; `--branch master` is required for this sample. That is why the push table below reads 5 runs.
- Run 43420717375 is attempt 2; the script reports the latest attempt only (7.4 min wall), counted once under reruns.
- The job names mix two layouts (`build (Scala 3 3.9.0)` is the old name, `build (Scala 3.9.0)` the newer one), because 43451488171 already ran the layout of PR #36's branch. Per-job rows are therefore split by name.

Cross-check with the research note (21.4 min push wall median, 49.3 runner-minutes median): runner-minutes median matches (49.3). Push wall median is 20.9 here against 21.4 there; the script counts attempt 2 of 43420717375 by its attempt-2 start (7.4 min wall); how the research note treated that run was not verified. The 0.5 min difference is most likely that definition.

### push

5 runs, 120 jobs; excluded runs: 0 cancelled, 0 not_finished, 0 other_branch; 1 reruns; 0 jobs that never got a runner are left out of minutes and queue.

| metric | median | p90 |
|---|---|---|
| run wall-clock | 20.9 | 22.3 |
| runner-minutes per run | 49.3 | 56.5 |
| job queue wait | 0.7 | 13.7 |

| job | n | median min | p90 min | queue median | queue p90 | runner |
|---|---|---|---|---|---|---|
| build (Scala 3 3.9.0) | 4 | 0.5 | 0.7 | 0.0 | 0.0 | self-hosted:ubuntu-2,ubuntu-3 |
| build (Scala 3.9.0) | 1 | 0.4 | 0.4 | 0.0 | 0.0 | self-hosted:ubuntu-1 |
| collect-reports (Scala 3 3.10.1) | 4 | 0.2 | 0.2 | 0.0 | 0.0 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| collect-reports (Scala 3 3.3.9) | 4 | 0.2 | 0.2 | 0.0 | 0.0 | self-hosted:ubuntu-2,ubuntu-3 |
| collect-reports (Scala 3 3.9.0) | 4 | 0.2 | 0.3 | 0.0 | 0.0 | self-hosted:ubuntu-1,ubuntu-2 |
| collect-reports (Scala 3.10.1) | 1 | 0.2 | 0.2 | 0.1 | 0.1 | self-hosted:ubuntu-3 |
| collect-reports (Scala 3.3.9) | 1 | 0.2 | 0.2 | 0.0 | 0.0 | self-hosted:ubuntu-1 |
| collect-reports (Scala 3.9.0) | 1 | 0.2 | 0.2 | 0.1 | 0.1 | self-hosted:ubuntu-2 |
| lint (Scala 3 3.9.0) | 4 | 0.7 | 1.1 | 0.0 | 0.0 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| lint (Scala 3.9.0) | 1 | 0.8 | 0.8 | 0.0 | 0.0 | self-hosted:ubuntu-3 |
| plugin on Kotlin 1.9 (Scala 3.9.0) | 1 | 0.4 | 0.4 | 11.2 | 11.2 | self-hosted:ubuntu-3 |
| plugin on Kotlin 2.0 (Scala 3.9.0) | 1 | 2.2 | 2.2 | 11.6 | 11.6 | self-hosted:ubuntu-3 |
| plugin on Kotlin 2.1 (Scala 3.9.0) | 1 | 2.2 | 2.2 | 8.9 | 8.9 | self-hosted:ubuntu-3 |
| plugin on Kotlin 2.2 (Scala 3.9.0) | 1 | 1.9 | 1.9 | 6.8 | 6.8 | self-hosted:ubuntu-2 |
| plugin on Kotlin 2.3 (Scala 3.9.0) | 1 | 0.5 | 0.5 | 12.0 | 12.0 | self-hosted:ubuntu-1 |
| plugin on Kotlin 2.4 (Scala 3.9.0) | 1 | 2.3 | 2.3 | 13.7 | 13.7 | self-hosted:ubuntu-1 |
| resolve Scala 3 matrix | 5 | 0.3 | 0.4 | 0.0 | 0.3 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| showcase (Scala 3 3.10.1) | 4 | 0.6 | 0.6 | 0.1 | 5.6 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| showcase (Scala 3 3.3.9) | 4 | 0.5 | 0.5 | 1.8 | 4.0 | self-hosted:ubuntu-1,ubuntu-3 |
| showcase (Scala 3 3.9.0) | 4 | 0.6 | 0.6 | 0.6 | 2.5 | self-hosted:ubuntu-1,ubuntu-2 |
| showcase (Scala 3.10.1) | 1 | 0.5 | 0.5 | 14.9 | 14.9 | self-hosted:ubuntu-2 |
| showcase (Scala 3.3.9) | 1 | 0.5 | 0.5 | 14.9 | 14.9 | self-hosted:ubuntu-3 |
| showcase (Scala 3.9.0) | 1 | 0.6 | 0.6 | 9.9 | 9.9 | self-hosted:ubuntu-2 |
| test-gradle-plugin (Scala 3 3.10.1) | 4 | 6.1 | 7.0 | 4.6 | 8.1 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| test-gradle-plugin (Scala 3 3.3.9) | 4 | 4.5 | 4.7 | 7.1 | 14.7 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| test-gradle-plugin (Scala 3 3.9.0) | 4 | 6.1 | 6.8 | 6.8 | 10.5 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| test-gradle-plugin (Scala 3.10.1) | 1 | 5.9 | 5.9 | 0.4 | 0.4 | self-hosted:ubuntu-3 |
| test-gradle-plugin (Scala 3.3.9) | 1 | 4.0 | 4.0 | 3.1 | 3.1 | self-hosted:ubuntu-1 |
| test-gradle-plugin (Scala 3.9.0) | 1 | 1.2 | 1.2 | 13.7 | 13.7 | self-hosted:ubuntu-2 |
| test-kt19 (Scala 3 3.9.0) | 4 | 2.1 | 2.1 | 4.7 | 14.3 | self-hosted:ubuntu-2,ubuntu-3 |
| test-kt20 (Scala 3 3.9.0) | 4 | 2.1 | 2.3 | 12.5 | 14.5 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| test-kt21 (Scala 3 3.9.0) | 4 | 2.2 | 2.3 | 10.2 | 12.5 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| test-kt22 (Scala 3 3.9.0) | 4 | 2.2 | 2.6 | 11.2 | 18.4 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| test-kt23 (Scala 3 3.9.0) | 4 | 2.4 | 2.7 | 9.1 | 11.2 | self-hosted:ubuntu-1,ubuntu-3 |
| test-kt24 (Scala 3 3.9.0) | 4 | 2.6 | 2.8 | 3.6 | 8.0 | self-hosted:ubuntu-1,ubuntu-2 |
| test-plugin (Scala 3 3.10.1) | 4 | 4.4 | 4.6 | 2.0 | 4.3 | self-hosted:ubuntu-1,ubuntu-3 |
| test-plugin (Scala 3 3.3.9) | 4 | 3.0 | 3.1 | 8.1 | 15.2 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| test-plugin (Scala 3 3.9.0) | 4 | 3.5 | 3.8 | 4.6 | 14.6 | self-hosted:ubuntu-2,ubuntu-3 |
| test-plugin (Scala 3.10.1) | 1 | 2.0 | 2.0 | 0.0 | 0.0 | self-hosted:ubuntu-1 |
| test-plugin (Scala 3.3.9) | 1 | 0.4 | 0.4 | 7.4 | 7.4 | self-hosted:ubuntu-3 |
| test-plugin (Scala 3.9.0) | 1 | 1.2 | 1.2 | 4.5 | 4.5 | self-hosted:ubuntu-2 |
| test-rest (Scala 3 3.10.1) | 4 | 3.5 | 3.6 | 1.5 | 8.8 | self-hosted:ubuntu-1,ubuntu-2 |
| test-rest (Scala 3 3.3.9) | 4 | 2.1 | 2.3 | 3.5 | 10.5 | self-hosted:ubuntu-1,ubuntu-2,ubuntu-3 |
| test-rest (Scala 3 3.9.0) | 4 | 3.0 | 3.1 | 3.5 | 11.3 | self-hosted:ubuntu-1,ubuntu-3 |
| test-rest (Scala 3.10.1) | 1 | 3.3 | 3.3 | 0.0 | 0.0 | self-hosted:ubuntu-2 |
| test-rest (Scala 3.3.9) | 1 | 2.0 | 2.0 | 11.6 | 11.6 | self-hosted:ubuntu-2 |
| test-rest (Scala 3.9.0) | 1 | 2.6 | 2.6 | 8.3 | 8.3 | self-hosted:ubuntu-1 |

N is the number of runs behind each number; p90 is close to the maximum when N is small.

### pull_request

2 runs, 48 jobs; excluded runs: 0 cancelled, 0 not_finished, 0 other_branch; 0 reruns; 0 jobs that never got a runner are left out of minutes and queue.

| metric | median | p90 |
|---|---|---|
| run wall-clock | 30.2 | 36.1 |
| runner-minutes per run | 41.9 | 53.6 |
| job queue wait | 8.2 | 19.8 |

| job | n | median min | p90 min | queue median | queue p90 | runner |
|---|---|---|---|---|---|---|
| build (Scala 3 3.9.0) | 1 | 1.2 | 1.2 | 0.0 | 0.0 | self-hosted:ubuntu-3 |
| build (Scala 3.9.0) | 1 | 0.3 | 0.3 | 1.2 | 1.2 | self-hosted:ubuntu-3 |
| collect-reports (Scala 3 3.10.1) | 1 | 0.2 | 0.2 | 0.0 | 0.0 | self-hosted:ubuntu-2 |
| collect-reports (Scala 3 3.3.9) | 1 | 0.2 | 0.2 | 0.0 | 0.0 | self-hosted:ubuntu-3 |
| collect-reports (Scala 3 3.9.0) | 1 | 0.2 | 0.2 | 0.0 | 0.0 | self-hosted:ubuntu-1 |
| collect-reports (Scala 3.10.1) | 1 | 0.2 | 0.2 | 4.1 | 4.1 | self-hosted:ubuntu-2 |
| collect-reports (Scala 3.3.9) | 1 | 0.2 | 0.2 | 9.3 | 9.3 | self-hosted:ubuntu-3 |
| collect-reports (Scala 3.9.0) | 1 | 0.3 | 0.3 | 6.8 | 6.8 | self-hosted:ubuntu-3 |
| lint (Scala 3 3.9.0) | 1 | 1.2 | 1.2 | 0.0 | 0.0 | self-hosted:ubuntu-2 |
| lint (Scala 3.9.0) | 1 | 0.6 | 0.6 | 0.0 | 0.0 | self-hosted:ubuntu-2 |
| plugin on Kotlin 1.9 (Scala 3.9.0) | 1 | 2.1 | 2.1 | 2.9 | 2.9 | self-hosted:ubuntu-2 |
| plugin on Kotlin 2.0 (Scala 3.9.0) | 1 | 0.4 | 0.4 | 20.1 | 20.1 | self-hosted:ubuntu-3 |
| plugin on Kotlin 2.1 (Scala 3.9.0) | 1 | 0.4 | 0.4 | 21.0 | 21.0 | self-hosted:ubuntu-2 |
| plugin on Kotlin 2.2 (Scala 3.9.0) | 1 | 0.4 | 0.4 | 22.4 | 22.4 | self-hosted:ubuntu-3 |
| plugin on Kotlin 2.3 (Scala 3.9.0) | 1 | 2.1 | 2.1 | 23.9 | 23.9 | self-hosted:ubuntu-3 |
| plugin on Kotlin 2.4 (Scala 3.9.0) | 1 | 2.2 | 2.2 | 5.8 | 5.8 | self-hosted:ubuntu-3 |
| resolve Scala 3 matrix | 2 | 0.3 | 0.3 | 0.0 | 0.0 | self-hosted:ubuntu-1,ubuntu-2 |
| showcase (Scala 3 3.10.1) | 1 | 1.1 | 1.1 | 0.0 | 0.0 | self-hosted:ubuntu-2 |
| showcase (Scala 3 3.3.9) | 1 | 1.1 | 1.1 | 0.0 | 0.0 | self-hosted:ubuntu-1 |
| showcase (Scala 3 3.9.0) | 1 | 0.5 | 0.5 | 19.2 | 19.2 | self-hosted:ubuntu-2 |
| showcase (Scala 3.10.1) | 1 | 0.5 | 0.5 | 19.4 | 19.4 | self-hosted:ubuntu-2 |
| showcase (Scala 3.3.9) | 1 | 0.5 | 0.5 | 17.3 | 17.3 | self-hosted:ubuntu-2 |
| showcase (Scala 3.9.0) | 1 | 0.5 | 0.5 | 18.1 | 18.1 | self-hosted:ubuntu-2 |
| test-gradle-plugin (Scala 3 3.10.1) | 1 | 6.0 | 6.0 | 1.2 | 1.2 | self-hosted:ubuntu-2 |
| test-gradle-plugin (Scala 3 3.3.9) | 1 | 6.4 | 6.4 | 9.2 | 9.2 | self-hosted:ubuntu-3 |
| test-gradle-plugin (Scala 3 3.9.0) | 1 | 5.3 | 5.3 | 7.2 | 7.2 | self-hosted:ubuntu-2 |
| test-gradle-plugin (Scala 3.10.1) | 1 | 1.9 | 1.9 | 11.7 | 11.7 | self-hosted:ubuntu-3 |
| test-gradle-plugin (Scala 3.3.9) | 1 | 0.4 | 0.4 | 22.1 | 22.1 | self-hosted:ubuntu-3 |
| test-gradle-plugin (Scala 3.9.0) | 1 | 1.1 | 1.1 | 6.6 | 6.6 | self-hosted:ubuntu-2 |
| test-kt19 (Scala 3 3.9.0) | 1 | 2.2 | 2.2 | 15.4 | 15.4 | self-hosted:ubuntu-1 |
| test-kt20 (Scala 3 3.9.0) | 1 | 1.9 | 1.9 | 0.0 | 0.0 | self-hosted:ubuntu-3 |
| test-kt21 (Scala 3 3.9.0) | 1 | 2.1 | 2.1 | 16.0 | 16.0 | self-hosted:ubuntu-2 |
| test-kt22 (Scala 3 3.9.0) | 1 | 2.3 | 2.3 | 12.6 | 12.6 | self-hosted:ubuntu-2 |
| test-kt23 (Scala 3 3.9.0) | 1 | 2.1 | 2.1 | 18.8 | 18.8 | self-hosted:ubuntu-1 |
| test-kt24 (Scala 3 3.9.0) | 1 | 2.5 | 2.5 | 1.9 | 1.9 | self-hosted:ubuntu-3 |
| test-plugin (Scala 3 3.10.1) | 1 | 4.4 | 4.4 | 7.1 | 7.1 | self-hosted:ubuntu-1 |
| test-plugin (Scala 3 3.3.9) | 1 | 2.8 | 2.8 | 15.6 | 15.6 | self-hosted:ubuntu-3 |
| test-plugin (Scala 3 3.9.0) | 1 | 3.6 | 3.6 | 1.1 | 1.1 | self-hosted:ubuntu-1 |
| test-plugin (Scala 3.10.1) | 1 | 4.0 | 4.0 | 13.2 | 13.2 | self-hosted:ubuntu-2 |
| test-plugin (Scala 3.3.9) | 1 | 0.4 | 0.4 | 12.8 | 12.8 | self-hosted:ubuntu-2 |
| test-plugin (Scala 3.9.0) | 1 | 1.1 | 1.1 | 16.4 | 16.4 | self-hosted:ubuntu-1 |
| test-rest (Scala 3 3.10.1) | 1 | 3.6 | 3.6 | 5.6 | 5.6 | self-hosted:ubuntu-3 |
| test-rest (Scala 3 3.3.9) | 1 | 2.3 | 2.3 | 4.8 | 4.8 | self-hosted:ubuntu-1 |
| test-rest (Scala 3 3.9.0) | 1 | 2.8 | 2.8 | 12.7 | 12.7 | self-hosted:ubuntu-1 |
| test-rest (Scala 3.10.1) | 1 | 3.2 | 3.2 | 19.7 | 19.7 | self-hosted:ubuntu-1 |
| test-rest (Scala 3.3.9) | 1 | 1.8 | 1.8 | 15.6 | 15.6 | self-hosted:ubuntu-3 |
| test-rest (Scala 3.9.0) | 1 | 2.5 | 2.5 | 17.4 | 17.4 | self-hosted:ubuntu-3 |

N is the number of runs behind each number; p90 is close to the maximum when N is small.

Deltas against a baseline are not computed by this script; subtract two tables by hand.

## Comparison (hand arithmetic; the script does not compute deltas)

| metric | before | after | delta |
|---|---|---|---|
| main run wall-clock median, min | 20.9 (N=5) | 22.8 (N=2) | 22.8 - 20.9 = +1.9 |
| main run wall-clock p90, min | 22.3 (N=5) | 29.5 (N=2) | 29.5 - 22.3 = +7.2 |
| main runner-minutes per run median | 49.3 (N=5) | 29.5 (N=2) | 29.5 - 49.3 = -19.8 |
| main job queue wait median, min | 0.7 (N=5) | 3.9 (N=2) | 3.9 - 0.7 = +3.2 |
| main job queue wait p90, min | 13.7 (N=5) | 11.5 (N=2) | 11.5 - 13.7 = -2.2 |
| PR run wall-clock median, min | 30.2 (N=2) | unavailable | no completed pull_request run since 17:09Z |

With N=2 after and p90 near the maximum below 10 runs, none of these deltas is a conclusion. The wall-clock increase on main is possibly explained by the two post-#36 runs being created seconds apart and sharing three runners (not verified); the runner-minutes drop is the larger signal but still rests on two runs.

## What changed between before and after

PR #36 (cheap wins, commit `87e55e9b1`): runs on `main` are no longer cancelled by a newer push, and `test-gradle-plugin` runs only the primary Scala leg on pull requests. The before sample also mixes two job layouts (see the job names above). A reader should not credit the delta to PR #36 alone: the layout mix, the master to main rename and the tiny N all contribute.
