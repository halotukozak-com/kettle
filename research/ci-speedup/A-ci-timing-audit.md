# A. CI timing audit (real run data, 2026-11-13)

Source: `gh run list --workflow ci.yml --limit 40` (runs 43290220684 .. 43457889040, 2026-11-12 19:26Z to 2026-11-13 15:58Z), `gh api .../runs/<id>/jobs`, `.../attempts/1/jobs`, and raw job logs of run 43448289536 (read-only). Nothing re-run, nothing posted.

Labels: **[M]** measured from API/log, **[I]** inferred, **[?]** unknown / not visible.

## 0. Sample and caveats

- 40 runs listed: 13 cancelled (all push, one PR), 5 push failures, 10 PR failures (7 are Renovate PRs), 8 push successes, 2 PR successes, 2 still queued/in progress [M].
- The workflow changed shape during the window (14-job layout until ~10:00Z on 11-13, 18-24 jobs after; job names changed from `test-kt19 (Scala 3 3.9.0)` to `plugin on Kotlin 1.9 (Scala 3.9.0)` at 252ebffbf). Timing stats below use only the **7 completed runs with the current 24-job layout** (3 Scala legs 3.3.9 / 3.9.0 / 3.10.1(next), 6 Kotlin lines): 43451488171, 43448289536, 43443130129, 43437939123, 43432803042, 43420717375 (attempt 2 only), 43416897582. N=7 runs, 168 jobs. Small N: treat p90 as "near max".
- Cancelled jobs report fake durations in the API (all show the same value from queue-to-cancel); I exclude jobs without a runner when counting real minutes.
- Run 43451488171 (PR, wall 37.5 min) ran concurrently with other runs, so its wall is queue-inflated; kept in N.

## 1. Run wall-clock vs sum of job minutes (N=7)

| metric | median | p90 | per run |
|---|---|---|---|
| wall (run_started_at -> updated_at) | 21.4 min | 22.9 (max 37.5) | 37.5, 17.1, 20.9, 22.9, 22.9, 7.3*, 21.4 |
| sum of job minutes (started->completed, runner time) | 49.3 min | 56.5 (max 56.8) | 27.3, 36.0, 48.5, 56.5, 49.3, 56.0*, 56.8 |

\* 43420717375 attempt 2 reran only the failed jobs (wall 7.3 min counts the rerun only; the original attempt took 71 min wall, see 6).

- Sum/wall ratio is about 2.1-2.7 in the clean runs (ideal for 3 runners is 3.0). Runner utilisation = sum/(3 x wall): 70%, 77%, 82%, 72%, 89% for 43448289536, 43443130129, 43437939123, 43432803042, 43416897582 [M-derived]. Lower bound at perfect packing (sum/3) = 12.0 to 18.9 min vs actual 17.1 to 22.9, so only about 4-5 min per run is lost to imperfect packing; the rest is plain capacity: **the run is capacity-bound by 3 runners, not latency-bound by the dependency graph**.
- Average Runner minutes per push run is about 50 min for a run in which most Gradle work is cache-served (see 5).

## 2. Per-job duration (N=7 runs, current layout; started->completed, minutes)

| job | n | median | p90 | max | queue median | queue p90 | queue max |
|---|---|---|---|---|---|---|---|
| resolve Scala 3 matrix | 7 | 0.3 | 0.3 | 0.4 | 0.0 | 0.1 | 0.6 |
| lint | 7 | 0.8 | 1.2 | 1.2 | 0.0 | 0.0 | 0.1 |
| build | 7 | 0.5 | 0.8 | 1.2 | 0.0 | 0.1 | 1.2 |
| plugin on Kotlin X (6 lines, 1 Scala leg) | 12 current + 30 older-named | 2.0 (1.9 to 2.5 by line) | 2.2 | 2.8 | 11.8 | 22.4 | 23.9 |
| test-plugin | 21 | 3.3 | 4.4 | 4.7 | 4.5 | 15.6 | 16.9 |
| test-rest | 21 | 2.8 | 3.6 | 3.7 | 5.6 | 15.6 | 19.7 |
| test-gradle-plugin | 21 | 5.3 | 6.5 | 7.2 | 6.6 | 13.7 | 22.1 |
| showcase | 21 | 0.5 | 0.7 | 1.1 | 3.0 | 18.1 | 19.4 |
| collect-reports | 21 | 0.2 | 0.2 | 0.3 | 0.0 | 4.1 | 9.3 |

(Per-kind counts mix both job-name eras, so the "plugin on Kotlin" row n=12 is the new-name subset; the old `test-kt19..24` names give the same 2.1-2.5 min and queue medians 5.8-12.6 min, n=5 each.)

- Most per-job durations include a deliberate sleep (see 5): test-plugin / test-rest / test-gradle-plugin contain 0/45/90 s "Stagger Scala legs".
- Cold reference: run 43304176026 (older 14-job layout, push master, success): test-gradle-plugin 13.7 min (802 s test step), test-plugin 4.5 min (250 s), test-rest 3.4 min (183 s). So a cache-cold sbt/Mill test step is about 3x the warm 254 s median. docs/CI.md says "about 13 minutes of summed test time" for the same job: consistent.
- Total of the three longest kinds per run (3 legs each): test-gradle-plugin 3 x 5.3 = about 16 min, test-plugin 3 x 3.3 = about 10 min, test-rest 3 x 2.8 = about 8.4 min, plugin-on-Kotlin 6 x 2.0 = about 12 min; showcase 3 x 0.5, lint 0.8, build 0.5, matrix 0.3, collect 3 x 0.2.

## 3. Critical path

Graph [M, from ci.yml]: `matrix` -> {`lint`, `build`}; `build` -> {test-kt x6, test-plugin x3, test-rest x3, test-gradle-plugin x3, showcase x3} (18 jobs); those -> `collect-reports` x3 (showcase is NOT a dependency of collect-reports; lint is not either).

Latency critical path with unlimited runners [I from measured durations]: matrix 0.3 + build 0.5 + longest leaf (test-gradle-plugin 3.10.1 about 5.9 incl. 90 s stagger, or 6.5 p90) + collect 0.2 + job setup/queue overhead = about **8 min**. Measured actual wall is 17-23 min. The 10-15 min gap is the queue of 18 post-build jobs on 3 runners.

- `build` finishes at 0.8-1.7 min after run start (43448289536: 0.8; 43443130129: 1.6; 43437939123: 1.7; 43432803042: 1.5; 43416897582: 0.8) [M]. After that 18 jobs (+3 collect) are released at once onto 3 slots.
- Post-build jobs (everything except matrix/lint/build/collect) queue median 5.5-9.4 min per run, max 14.9-19.2 min [M]. So wall = about (post-build runner minutes / 3) + tail. The `needs: build` gate itself costs only about 0.5-1.5 min; it is not the bottleneck.
- Last-finishing job is always something that was queued late (e.g. in 43448289536 collect-reports ran at 16.8 min after start; showcase/kt jobs started at 9.8-15.8 min).

## 4. Queue time with 3 self-hosted runners

Runners ubuntu-1..3: ARM64 Linux, repo-level, online, all busy at query time [M, `gh api .../actions/runners`]. `jobs[].created_at` is when dependencies are satisfied (collect-reports shows queue 0.0 although it starts at minute 16.8), so created->started is a true runner-wait [M/I].

- Of 168 jobs in the 7 clean runs, 96 (57%) waited more than 1 min and 74 more than 5 min; overall queue median 3.6 min, p90 16.0 min [M].
- Per-job queue medians for the fan-out jobs: 4.5 to 11.8 min (above table); p90 13.7 to 22.4 min. Queue is longer than the job work for every job type except test-gradle-plugin.
- `lint`, `matrix`, `build` almost never wait (they go first) [M]; everything after the gate waits.
- Starvation across runs (shared 3 slots): 43309713913 (Renovate PR) was queued 646.9 min for collect-reports (wall 660.8 min); 43309275245 (push) test-kt19 queued 19.4 min and ran 14.0 min with a failure at "Upload test reports" (wall 663.6 min); 43393980169 test-gradle-plugin queued 63.6 min; seven Renovate PRs opened within 90 s of each other (11-13 08:26 to 08:33Z) produced run walls of 73-82 min [M]. Cause of the 660-min cases (runner offline vs a very long queue) is [?] not visible in the API.
- A cancelled run's already-running jobs keep holding runners until cancellation finishes [I from 43455570656/43451427199 overlap], which delays the replacement run.

## 5. Per-step breakdown of the longest jobs (run 43448289536 raw logs + step aggregates N=21 per kind)

Common overhead per job [M, step names/durations in all 7 runs]: Set up job 4-5 s (max 15), checkout 1 s, maven-mirror 0 s, setup-java 0 s, "Set up Gradle" 0-1 s, "Post Set up Gradle" 0-1 s (max 1.0 s over n=280 samples), upload-artifact 4-5 s (up to 7 s), complete job 0 s. Roughly 7-10 s of fixed overhead per job x 24 jobs = about 3 min of runner time per run (about 6%).

| job (median, step durations) | stagger sleep | main Gradle step | other |
|---|---|---|---|
| test-gradle-plugin 5.3 min | 45 s median (0/45/90) | 254 s median (max 366 s; 802 s cold in 43304176026) | upload 4 s |
| test-plugin 3.3 min | 45 s median (0/45/90) | 153 s median, but 10-12 s when `:kettle-compiler-plugin:test` is `FROM-CACHE` (see below) | upload 4-5 s |
| test-rest 2.8 min | 45 s median (0/45/90) | 104 s median (93 s in 43448289536) | upload 5 s |
| plugin on Kotlin X 2.0 min | none | 112 s median (max 149 s) | upload 4 s |
| build 0.5 min | 0 s (single primary leg) | 12 s median (35-60 s in 43443130129 / 43437939123) | |
| lint 0.8 min | | ktlint 17 s, "Kotlin version resolved" 13 s, "Scala version resolved" 8 s | |
| showcase 0.5 min | | publish 7 s, build + scala-cli 13 s | |

Cache behaviour:
- **GitHub Actions cache restore/save never happens on these runners** [M]: log of every sampled job says `Gradle User Home already exists at /home/admin/.gradle ... will not restore from cache` and (post step) `Cache will not be saved: not restored in main action step` (jobs 131963645467, 131963898282, 131963898383, 131963898500, 131963898501, all with `cache-read-only: false` on a push to main). Set up Gradle takes 0-1 s because it does nothing. The workflow comments and docs/CI.md ("writer on main", restore keys, "saves the compile and build-cache entries") describe a mechanism that is inert on the self-hosted machine. The effective cache is the persistent `~/.gradle` (incl. local build cache `caches/build-cache-1`) on the shared machine [M that the dir exists; I that the three runners share it, based on the ci.yml comment "several self-hosted runners share one machine"].
- **Gradle build cache does hit, but only for some tasks** [M, run 43448289536]: build 85 tasks: 37 executed, 48 FROM-CACHE (11 s); test-plugin 35 tasks 17 from cache, `:kettle-compiler-plugin:test FROM-CACHE`, step 11-12 s; test-rest 146 tasks 69 from cache, 77 executed, 93 s; test-gradle-plugin 75 tasks 19 from cache, `:kettle-gradle-plugin:test` executed (3m 43s / 4m 8s); plugin on Kotlin 2.2 36 tasks 17 from cache, `:testKt22` executed (1m 39s). That run changed only ci.yml, so a hit rate this low for test-gradle-plugin / testKt<N> means those tasks are not served from cache even with identical inputs [I: maybe not cacheable]. test-plugin with unchanged inputs is nearly free (12 s vs 150-250 s when sources change).
- Each Gradle step logs "Calculating task graph as no cached configuration is available" (about 1.5-8 s) so the configuration cache never hits across jobs [M].
- Whether the 3.3.9/3.9.0/3.10.1 test-plugin legs hit the cache with each other: legs share the build cache but have different `-PscalaTestVersion`; 43448289536 shows both 3.10.1 and 3.9.0 test-plugin FROM-CACHE, source of those entries (previous run vs sibling leg) is [?].

## 6. Reruns, flakes, cancellations

Cancellations [M]: 13 of 40 runs cancelled, 12 of them push-to-main. `concurrency: group: workflow-ref, cancel-in-progress: true` is unconditional in ci.yml, so a push to main cancels the previous main run (docs/CI.md says "pushes to `main` are not cancelled" and is wrong against the YAML). 11-13 10:47 to 11:21Z shows 8 consecutive main pushes (43411838647, 43412153141, 43412486741, 43413074709, 43414788370, 43415609651, 43419890286 ...) each cancelled 2.7-12.9 min in. Real runner minutes spent on cancelled runs: **165 min** over 13 runs (about 8 min median, up to 35.6 min in 43413074709). Combined with the 8 successful pushes (about 50 runner-min each = about 400 min), about 29% of runner time in this window was thrown away by cancellation. The proof-of-CI commits (e.g. 43412486741 "ci: probe the Kotlin/Native toolchain", "ci: pass the Linux runner's sbt, Mill and scala-cli", 43412153141) were deliberate CI-debug pushes: [I] about 5 runs of iteration on test-gradle-plugin's launcher flags.

Failed-then-succeeded [M]:
- 43408505819 (push, attempt 1): test-gradle-plugin 3.9.0 failed after 3.1 min and 3.3.9 failed after 5.3 min; attempt 2 reran only failures, success in 5.3 min. Cause not visible without logs [?].
- 43420717375 (push): attempt 1 took 71 min wall (11:54 to 13:05Z). test-gradle-plugin 3.9.0 (12.0 min), test-rest 3.10.1 and 3.3.9 (10.0 min each) failed at about 12:27Z, then collect-reports did not fail until 13:05Z, 38 min later, so something (likely the test-kt or other jobs) sat queued behind other runs [I]. Attempt 2: 7.3 min.
- 43298344337: attempt 1 cancelled `resolve Scala 3 matrix` after 9 min (hung job, [M]) then attempt 2 failed.
- Failures with no retry: build failures at 0.8-1.3 min (43303753998, 43290220684, 43416375141 ktlint format) are cheap; each also triggers 3 `collect-reports` jobs that fail with a misleading "Assert the module layout" error (because `if: !cancelled()`), costing 3 runner slots for about 6 s plus queue.
- 43393980169 / 43393958827 etc. (Renovate PRs, failure after 80 min wall) are largely queue-driven: sum of real job minutes 30-53, wall 80 min.
- Flaky pattern: only test-gradle-plugin (sbt/Mill spikes, Maven mirror / 429 history per ci.yml comments) appears in the failed-then-green set.

## 7. Docs-only / tiny change cost today

- There is **no paths-ignore and no changed-files gate**: `git log -S paths-ignore` shows it was dropped in 252ebffbf ("drop the dead paths-ignore"). Every push to main and every PR runs all 24 jobs (3 matrix legs x test-plugin/test-rest/test-gradle-plugin/showcase/collect-reports + lint/build/matrix + 6 Kotlin lines) [M from ci.yml, and 21-24 job counts in runs 43455246021 and 43451488171].
- Evidence of cost: 43432803042 (push, title "docs(ci): note the paths-ignore rule...", a docs-only commit by title, cannot diff because the SHA was rewritten away [I]) ran 22.9 min wall / 49.3 runner-min. 43455246021 (PR "chore: relabel old v1.x/v2.x milestone references", a text relabel) started a full 21+ job run.
- Best case with a warm build cache and unchanged Kotlin: run 43448289536 (CI-yaml-only change) still took 17.1 min wall / 36.0 runner-min, because the fixed overhead is queue (9.4 min median post-build), the 6 x 2 min Kotlin-line tests and the 3 x 4 min gradle-plugin tests that do not cache, plus 6.8 min of stagger.
- Duplicated testing of the same tree: a PR run followed by the post-merge push run on main (e.g. PR #35 run 43455246021 then main push 43455570656 and 43457889040 for the merge commit) means every merged change is built twice; both cost the full matrix [M run pairs; I about 2x].
- Minimal useful run for a docs-only change would be matrix + lint (about 1.3 min) [I].

## 8. Stagger sleeps (new finding, measured)

`Stagger Scala legs` runs `sleep $(( strategy.job-index * 45 ))` in test-plugin, test-rest, test-gradle-plugin (and build). With 3 Scala legs that is 0 + 45 + 90 s per job kind: **6.8 min of runner time per run, identical in all 7 runs** [M: 10 stagger steps, 6.75 min]. It is about 14% of the 49 min median runner time, and because runners are the bottleneck it extends wall by roughly 6.8/3 = 2.3 min [I]. The comment says it protects cold caches from simultaneous Maven Central requests; on a warm shared `~/.gradle` and with a Maven mirror configured it has no visible effect (steps then take 10-12 s after the sleep). Measured: in run 43448289536 test-plugin (3.10.1) spends 90 s sleeping then 12 s working.

## Ranked time sinks and cheapest wins

| # | time sink | evidence | cheapest win |
|---|---|---|---|
| 1 | Runner capacity: 18 post-build jobs on 3 slots; wall is queue, not work | critical path about 8 min vs wall 17-23; post-build queue median 5.5-9.4 min, 57% of jobs wait over 1 min, utilisation 70-89% | Cut job count (each job pays about 10 s fixed + a slot) by merging Kotlin lines into fewer jobs, or run the Scala 3.3.9/3.10.1 legs only where needed; add a runner. |
| 2 | Full 24-job run for docs/CI-only/tiny changes, on PR and again on main push | no paths-ignore (252ebffbf); 43432803042 docs commit = 22.9 min / 49 runner-min; 43448289536 yaml-only = 36 runner-min | Restore a `paths-ignore` (docs, .md, .planning) or a changed-files gate; skip Scala legs 3.3.9/next on PRs. |
| 3 | Cancel-in-progress waste on main pushes | 12 cancelled main runs, 165 runner-min wasted of about 565 (29%); bursts of 8 pushes in 34 min | `cancel-in-progress: ${{ github.event_name == 'pull_request' }}` is what docs say; or batch commits. Fix doc/YAML mismatch either way. |
| 4 | test-gradle-plugin (sbt/Mill spikes) is the longest job: 5.3 min median, 13.7 cold, x3 legs = about 16 runner-min | step 254 s median, executed (not FROM-CACHE) even with unchanged inputs (log 131963898383) | Run it for one Scala leg on PRs, or make `:kettle-gradle-plugin:test` cacheable; keep as only leg-per-version job on main. |
| 5 | Stagger sleeps | 6.8 min runner time per run in every run; 90 s sleep before a 12 s job | Delete the 3 sleeps (zero risk on a warm shared Gradle home with a mirror), saving about 6.8 runner-min and about 2.3 min wall. |
| 6 | plugin-on-Kotlin x6: 12 runner-min, never cached | step 112 s median each; `:testKt22` executed with 17 other tasks cached (log kt) | Fold 6 jobs into 2-3 (shared setup and up to 40 s of config + classes per job), or only run all lines on main, a subset on PRs. |
| 7 | Re-testing identical inputs across Scala legs and across runs where cacheable | test-plugin `FROM-CACHE` = 12 s vs 150-250 s; test-rest 93-183 s executed 77 of 146 tasks | Verify that the Scala-3.3.9 / 3.10.1 legs really need different test inputs; where not, one leg. Unknown whether a remote build cache would help. |
| 8 | Inert Actions-cache machinery plus per-job fixed overhead | `Gradle User Home already exists ... will not restore`, `Cache will not be saved`; 24 jobs x 7-10 s = about 3 min; config cache never reused (1.5-8 s each) | Set `cache-disabled: true` (documents reality, saves the 5-6 s "post" steps) or drop the doc claims; consider a persistent Gradle configuration cache; failed build then no `collect-reports` noise (3 fake failures per red run). |

Also worth fixing (not time but correctness): docs/CI.md claims main pushes are not cancelled (YAML says cancel always) and describes setup-gradle cache writers that do not execute.

Raw data cached in `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/` (runs.json, jobs/<id>.json, log_*.txt).
