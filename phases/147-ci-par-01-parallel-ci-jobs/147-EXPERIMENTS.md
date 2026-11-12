# 147 experiments: test-default speedup variants (criterion 5)

Recorded 2026-11-12. Docs-only closing; nothing was run for this file. Every number below is copied from 147-03-TIMINGS.md, 147-07-EVIDENCE.md or 147-07-SUMMARY.md.

## Outcome

No test-default speedup variant was adopted through the criterion-5 rule (median whole-run wall down at least 20 percent over at least 3 runs against a same-window baseline, billable minutes up less than 30 percent or user-accepted, identical case list, artifact contract intact). The rule's experiment harness (147-04), the rule-based decision plan (147-05) and the sharding plan (147-06) were never executed. The only structural change beyond 147-01/02 is the test-plugin / test-rest split of 147-07, which was a one-shot split judged by its own gate, not by the criterion-5 rule. The user decided on 2026-11-12 ("domykamy") to stop splitting CI further.

## Measured facts

| quantity | value | source |
|----------|-------|--------|
| old single job, cold | 2053 s wall (run 42812021957) | 147-03-TIMINGS |
| old single job, warm (build cache restored test results) | 528 s wall (run 42817056674) | 147-03-TIMINGS |
| split (10 jobs), warm for tests | 657 s wall, test-default 627 s (run 42853684303) | 147-03-TIMINGS |
| split with test-plugin / test-rest, cold for tests | 1030 s wall (run 42860121301) | 147-07-EVIDENCE |
| test-plugin | 334 s wall | 147-07-EVIDENCE |
| test-rest | 994 s wall, run's critical path | 147-07-EVIDENCE |
| `:kettle-gradle-plugin:test` window inside test-rest | about 808 s, the pole of test-rest | 147-07-EVIDENCE |
| `:kettle-testkit:test` window inside test-rest | about 402 s, ends about 4 minutes before the pole | 147-07-EVIDENCE |
| next slowest job after test-rest | test-kt24, 409 s | 147-07-EVIDENCE |
| sum of job walls, 10-job layout vs cold single job | 2694 s (44.9 min) vs 2051 s (34.2 min), about +31 percent wall minutes | 147-03-TIMINGS |
| billable minutes (each job rounded up), 10 jobs vs single job | 51 vs 35 | 147-03-TIMINGS |

Note on the cost figure: the +31 percent is the wall-minute sum. The billable-minute ratio from the same source is 51/35, which is about +46 percent (147-03-TIMINGS states both). The layout after 147-07 has more jobs (test-plugin and test-rest instead of test-default), so setup is paid more often than in those figures; no billable-minute total was recorded for the 13-job layout.

Cold-vs-cold, the first split cut the wall from 2053 s to 1030 s (-50 percent); that comparison is single-run (one run per side), not the 3-run median the criterion asks for.

## Decision

Further splits are not adopted. They trade wall time for billable minutes while GitHub Actions minutes are about 90 percent used (user decision 2026-11-12).

## Deferred candidates (not adopted, expected gain from the measurements above)

1. Own job for `:kettle-gradle-plugin:test`. Measured pole of test-rest: critical path 994 s would become about 850 s (about 140 s, 147-07-EVIDENCE section 6). Pays off only on cold runs; on a warm run the task is FROM-CACHE. See "Inconsistency" below: ci.yml already contains this job.
2. Move `:kettle-testkit:test` (about 402 s) out of test-rest. Nothing on the critical path (it is not the pole); at best 1 to 2 minutes off the gradle-plugin window by freeing vCPUs (estimate in 147-07-EVIDENCE, not measured).
3. Fork lever `maxParallelForks` (`-PkettleTestForks=2`). NOT ATTEMPTED (needs a push and a second clean run; fork-safety of kctfork/ScalaOracle suites unverified; heap ceiling 2 forks x 4 GB plus a 4 GB Gradle JVM on a 16 GB runner). No gain measured.
4. Fixture sharding (147-06, `kettle.fixtureShard`). Not started; no measurement.
5. Splitting the gradle-plugin tests internally (Mill/sbt/Gradle TestKit suites) to approach the old 540 s target. Needs a build-script change; no measurement.
6. test-kt24 (409 s) becomes relevant only once the pole is below it.

## Inconsistency found while closing (not resolved here, ci.yml untouched)

`.github/workflows/ci.yml` on master contains a `test-gradle-plugin` job (commit 3fca855b, 2026-11-10 20:48, "run :kettle-gradle-plugin:test in its own job"), made after the 147-07 evidence (18:21) and listed in docs/CI.md and in `collect-reports`' needs. That is candidate 1 above. No evidence file in this phase records a CI run of it or a criterion-5 measurement. So "ci.yml unchanged beyond 147-07" holds only if 3fca855b is counted as part of 147-07 (its subject says 147-07). Whether to keep it or revert it is a user decision; it is outside the facts measured here.
