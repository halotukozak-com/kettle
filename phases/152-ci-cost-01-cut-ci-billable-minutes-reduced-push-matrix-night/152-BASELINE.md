# 152 baseline: wall-clock of the push CI run on main

Measured 2026-11-20 with ad hoc `gh api` commands (no timing tool, decision 7). All numbers are measured, none are
research-reported. Raw job TSVs were kept only in the session scratchpad.

## Why not 43416897582

Run 43416897582 (21 min 23 s) predates the current main: it had ~21 jobs and no runner routing. Main now runs 38 jobs
per push (resolve, detekt, lint, build, test-launchers, test-rest x3, test-plugin x3, showcase x3, test-gradle-plugin x3,
18 `plugin on Kotlin` jobs, collect-reports x3), with `CI_FAST_RUNNER=ci-fast`, `CI_LONG_RUNNER=ci-long` already set
(repository variables confirmed with `gh api repos/halotukozak-com/kettle/actions/variables`) and `max-parallel: 2`. The
"first run after PR #50" table is therefore moot: every run below already has label routing, so there is no pre/post
split to credit. The baseline is the latest 5 green push-to-main runs (event `push`, conclusion `success`,
`run_attempt` 1), picked from `gh run list --workflow ci.yml --branch main --limit 20 --json databaseId,event,conclusion,createdAt,updatedAt`.

## Commands

```
gh api repos/halotukozak-com/kettle/actions/runs/<id> --jq '{created_at,run_started_at,updated_at,run_attempt,head_sha}'
gh api repos/halotukozak-com/kettle/actions/runs/<id>/jobs --paginate \
  --jq '.jobs[]|[.name,.created_at,.started_at,.completed_at,.conclusion,.runner_name]|@tsv'
```
Queue = started_at - created_at (job); duration = completed_at - started_at; all 38 jobs in every run had a runner
and success, so no job was excluded. Stats computed by a throwaway script in the scratchpad.

## Per-run results

| Run | Merged PR/sha | created -> updated (wall) | Wait before first job was created | Active wall (first job start -> last job end) | Mean job queue | Max job queue | Job minutes (sum of durations) |
|-----|---------------|---------------------------|----------------------------------|-----------------------------------------------|----------------|---------------|-------------------------------|
| 44627184552 | c47e428ce | 40m20s | 18m18s | 22.0 min | 9m03s | 20.0 min | 34.4 |
| 44624177340 | 195be5be7 | 36m28s | 15m00s | 21.3 min | 9m16s | 19.4 min | 35.5 |
| 44618500639 | 0c89eedab | 49m26s | 8m36s | 40.8 min | 17m44s | 36.8 min | 75.2 |
| 44614143115 | 1320ed8da | 34m18s | 0m01s | 34.2 min | 15m26s | 32.0 min | 36.7 |
| 44578812214 | c28c97630 | 36m06s | 5m23s | 30.7 min | 10m09s | 25.9 min | 59.7 |
| **median** | | **36m28s** | 8m36s | **30.7 min** | 10m09s | 25.9 min | 36.7 |

Reading the columns:

- "Wait before first job was created" is the concurrency group (`CI-refs/heads/main`, `cancel-in-progress: false`).
  A push run waits until the previous main run finishes (run 44627184552 created 22:17:24, its `resolve` job was created
  22:35:42, two seconds after run 44624177340 ended at 22:35:40). It is not CI work, but it is inside `createdAt ->
  updatedAt`, so the plain wall-clock metric is inflated by how fast merges land. Report both: wall-clock (user's
  metric, createdAt to updatedAt) and active wall (what a change to ci.yml can actually move).
- Mean/max job queue is dominated by the 18 `plugin on Kotlin` jobs and the three-leg test jobs waiting for a runner
  (max single-job queue 19-37 min). There are 4 runners (ubuntu-1..4): the fast pool (`ci-fast`) is ubuntu-3 + ubuntu-4
  and the long pool (`ci-long`) is ubuntu-1 + ubuntu-2 + ubuntu-3 as observed from `runner_name`; ubuntu-3 serves both.
- Job minutes are a poor guide here: runs 44618500639 and 44578812214 spent 75.2 and 59.7 min, versus about 35 min in the
  others, because the `plugin on Kotlin` jobs took 148-157 s each instead of ~25 s (sum 29.4 min against 6-7 min). Same
  job set, so the variance is runner/cache state (cold Gradle caches, contention), not workload.

## Critical path

Cleanest run, 44614143115 (no concurrency wait, wall 34m18s), times UTC:

| Stage | Window | Note |
|-------|--------|------|
| resolve Scala 3 matrix | 20:59:07 - 20:59:28 (21 s) | |
| build (3.9.0) / lint / detekt | 20:59:30 - 21:02:03 | build 25 s, lint 39 s, detekt 20 s (detekt queued 135 s) |
| test-launchers | 21:00:56 - 21:13:26 (750 s) | longest single test job |
| test-rest x3 | 21:06:38 - 21:22:53 | queued up to 1212 s, each 174 s at most |
| test-gradle-plugin x3 | 21:05:36 - 21:15:22 | queued up to 772 s, each 250 s at most |
| showcase x3 / test-plugin x3 | 21:04:05 - 21:15:27 | each under 60 s, queued up to 860 s |
| plugin on Kotlin x18 | 21:12:20 - 21:32:56 | each 23 s at most, queued up to 1919 s |
| collect-reports x3 | 21:32:58 - 21:33:22 | 24 s |

The last job to finish is a collect-reports leg in every run, preceded by the `plugin on Kotlin` jobs. The path is
queue-bound, not execution-bound: the 38 jobs hold only about 35 job minutes of work (34 min in the clean run), yet the
active wall is 21-41 min, i.e. roughly one runner's worth of throughput for the long pool, because `max-parallel: 2` plus
the shared long pool serialise ~34 jobs that each last 20-250 s. The single longest job is test-launchers (11-12.5 min when
it actually runs; 19-40 s or 28 s in three of the five runs, which suggests it was largely skipped/cached there, and it
is the only stage whose duration is the floor of the path in the other two).

Stage maxima across the five runs (execution, not queue): resolve 20-21 s, detekt 18-31 s, lint 39-43 s, build 18-27 s,
test-launchers 19-750 s, test-rest 144-179 s, test-gradle-plugin 234-391 s, showcase 36-60 s, test-plugin 28-190 s,
plugin on Kotlin 23-157 s, collect-reports 11-12 s (89 s once, queue 81 s).

## Takeaways for plans 03-05

1. Active wall median 30.7 min is the figure a ci.yml change should move; wall-clock median 36m28s also contains
   concurrency waiting that no job-graph change removes.
2. Queueing on the long pool, not step duration, decides the path. Cutting job count (the 18 `plugin on Kotlin`
   jobs are 0.3-0.5 min each but wait up to 32 min) or adding runner capacity moves it; shaving seconds off a test does not.
3. Sample variance is large (21 to 41 min active wall, 34 to 75 job minutes), so plan 05 must compare medians of >= 5
   runs, and note that overlapping runs share the runners.
