# Phase 161 result: queue wait before and after the label split

## Before

Reproduced from the description of the pull request that delivered 161-01 (halotukozak-com/kettle#50, merged 2026-11-14T09:45:58Z); this file was never written at that time, so these numbers exist nowhere else. Sample: 10 runs, 192 jobs. Queue wait = job `started_at` minus `created_at` (`gh api repos/halotukozak-com/kettle/actions/runs/<id>/jobs`), pooled and short versus long. Small sample with overlapping runs, so not a benchmark. The run ids and the per-group sample sizes were not recorded.

| Group | Median | p90 |
|-------|-------:|----:|
| pooled | 136 s | 675 s |
| short (matrix, lint, build, collect-reports) | 2 s | 135 s |
| long (jobs that run a test suite) | 306 s | 766 s |

## Applied

- Read back 2026-11-16 with `gh api repos/halotukozak-com/kettle/actions/runners`, all four online:

| Runner | id | Labels |
|--------|---:|--------|
| ubuntu-1 | 25 | self-hosted, ARM64, Linux, ci-long |
| ubuntu-2 | 26 | self-hosted, ARM64, Linux, ci-long |
| ubuntu-3 | 27 | self-hosted, ARM64, Linux, ci-fast, ci-long |
| ubuntu-4 | 28 | self-hosted, ARM64, Linux, ci-fast |

- Variables `CI_FAST_RUNNER=ci-fast` and `CI_LONG_RUNNER=ci-long` were set 2026-11-14T09:46Z.
- The layout differs from the plan (one ci-fast, two ci-long, three runners) on purpose: there are four runners, ubuntu-3 carries both labels and serves both pools, so there are 2 fast-capable and 3 long-capable runners, and ubuntu-4 is fast-only (it is the only runner that can never be taken by a long job).

## After

Method identical to Before (queue wait = `started_at` minus `created_at` per job from `.../actions/runs/<id>/jobs?filter=latest`; short = resolve Scala 3 matrix, build, lint, collect-reports; long = everything else). Sample: all CI workflow runs created after 2026-11-14T09:46Z that are completed and not cancelled or skipped: 99 runs (of 242 created; the rest were cancelled, skipped or still queued), 1353 jobs. Skipped and cancelled jobs are excluded. 78 jobs in 10 runs report a start before their creation (negative wait, probably re-run bookkeeping) and are dropped; this removes 10 runs' worth of those jobs only.

Three views, because the sample is dominated by load spikes:

- all: every sampled run.
- no outage: without 13 runs created between 2026-11-15T20:30Z and 2026-11-16T07:00Z, when the runners were down overnight (waits up to 10 h).
- steady: no outage and without the 20 runs created before 2026-11-14T14:00Z, a burst of about 20 pull requests pushed at once on the first day.

| Group | Before | After, all | After, no outage | After, steady |
|-------|-------:|-----------:|-----------------:|--------------:|
| runs / jobs | 10 / 192 | 99 / 1353 | 86 / 1200 | 66 / 869 |
| pooled median | 136 s | 995 s | 990 s | 839 s |
| pooled p90 | 675 s | 6536 s | 6092 s | 3915 s |
| short median | 2 s | 174 s | 182 s | 184 s |
| short p90 | 135 s | 738 s | 762 s | 685 s |
| long median | 306 s | 1734 s | 1796 s | 1408 s |
| long p90 | 766 s | 7748 s | 7241 s | 4671 s |

Run wall-clock as a side check (`updated_at` minus `created_at`, successful runs only; no Before value exists):

| View | runs | median | p90 |
|------|-----:|-------:|----:|
| all | 77 | 94 min | 675 min |
| no outage | 69 | 88 min | 252 min |
| steady | 53 | 76 min | 145 min |

Jobs by runner (all view): ubuntu-1 340, ubuntu-2 314, ubuntu-3 356, ubuntu-4 343, so all four runners are in use.

Outage runs excluded in "no outage": 43758692961, 43759078635, 43759182179, 43760984279, 43761931977, 43762630323, 43762883613, 43763082092, 43763105804, 43763140001, 43763533707, 43764180001, 43758751169.

Sampled run ids (99): 43582094718, 43586877442, 43587846796, 43587957809, 43589577820, 43590341436, 43591232397, 43591274278, 43591874341, 43592003198, 43592470984, 43595151747, 43595171677, 43596827698, 43597149053, 43597160105, 43597168804, 43597218623, 43599199161, 43600811615, 43613739305, 43613751912, 43613925071, 43617628760, 43697481896, 43697690815, 43697807636, 43697821767, 43699589252, 43699768711, 43700572676, 43700694822, 43700721648, 43700945770, 43704777938, 43705411596, 43706214817, 43706475873, 43707483510, 43707767143, 43708867890, 43709767808, 43710323552, 43710407402, 43710994432, 43711195819, 43711619291, 43719828853, 43725216696, 43725842477, 43725869063, 43726590464, 43727553999, 43727646011, 43728902805, 43729404810, 43729994242, 43730919271, 43731775464, 43732094753, 43732102524, 43732689817, 43732940129, 43735588147, 43735610069, 43739845533, 43739851402, 43739884656, 43739990551, 43740487550, 43741206150, 43742190681, 43742962189, 43745121450, 43752227649, 43752234216, 43752420430, 43752458120, 43754917221, 43754945176, 43755166066, 43755182893, 43758692961, 43758751169, 43759078635, 43759182179, 43760984279, 43761931977, 43762630323, 43762883613, 43763082092, 43763105804, 43763140001, 43763533707, 43764180001, 43825558214, 43841846034, 43842225250, 43842420352.

### Caveats

- The load is not comparable to Before. After covers 99 runs over two days with many pull requests open at once and a heavier workflow (up to 24 jobs per run), against 10 runs before; queue wait is driven mainly by how many runs are queued, which this comparison does not control.
- Runs overlap, so the jobs are not independent; read the numbers as indicative.
- For jobs with `needs` (build, lint, collect-reports, the suites) `created_at` may predate the moment the job became runnable, which inflates "wait" for dependent jobs under both measurements; Before used the same method.
- The workflow itself changed during the window (primary Scala leg only on pull requests, ordering and cache changes), so job counts per run differ.
- The 2026-11-14 burst and the overnight outage are real load, not noise, but they say little about the split.

## Conclusions

- Short-job queue wait did not improve: median 2 s before against about 180 s after, p90 135 s against roughly 700 s, in every view including the steady one. The label split did not keep the short jobs out of the queue.
- Long jobs waited longer as well (median 306 s before against 1400 to 1800 s after), and run wall-clock is long (median 76 to 94 min).
- The data cannot attribute this to the split, because the load is an order of magnitude higher than in the Before sample, and there is no Before run wall-clock. What it does show is that with all four runners on one machine, a burst of queued runs saturates the capacity regardless of labels, as the scheduler decision in docs/contributing/ci.md predicted (the machine, not the runner count, is the limit).
- Nothing in the data shows the long pool hurting wall-clock more than the short jobs gained, because the short jobs did not gain. The configuration with ubuntu-3 serving both pools did not starve either side visibly, but a short-only runner (ubuntu-4) still had short jobs waiting about three minutes at the median, so queue time of short jobs is dominated by something other than runner availability (shared CPU, `needs` ordering counted into the wait, or runs queued behind each other).
- The scheduler decision stands (not worth it now); its revisit condition, "p90 queue wait of short jobs stays above two minutes after the label split", is met (p90 about 685 to 760 s). Revisit needs a controlled comparison: either a quiet-period run with the variables deleted against one with them set, or a second machine.
- No mitigation applied. If the split is judged not worth keeping, rollback is `gh variable delete CI_FAST_RUNNER` and `gh variable delete CI_LONG_RUNNER`.
