# Phase 147 verification (docs-only closing, 2026-11-12)

Re-statement of existing evidence; nothing was run. Sources: 147-01-GATE-EVIDENCE.md, 147-02-EVIDENCE.md, 147-03-TIMINGS.md, 147-07-EVIDENCE.md, 147-EXPERIMENTS.md.

CI runs used: 42853684303 (head 9b216249, first green run of the split with the showcase job; single test-default), 42860121301 (head f96f34e5, test-plugin / test-rest split, all jobs green), 42812021957 (old single job, cold), 42817056674 (old single job, warm).

## Criteria

| # | criterion | status | evidence |
|---|-----------|--------|----------|
| 1 | separate concurrent jobs, no check dropped | verified from CI | Run 42853684303: lint, build, test-kt19..24, test-default, showcase all started within 1 s and overlapped (147-01-GATE-EVIDENCE, 147-02-EVIDENCE). Run 42860121301: 13 jobs green, test-default replaced by test-plugin and test-rest (147-07-EVIDENCE section 4). The step-to-job mapping is in 147-RESEARCH.md. |
| 2 | `test-reports-scala-<ver>` artifact with same layout and same case list | verified from CI, with a stated limit | Layout identical (12 modules, same task dirs). 147-01: html_cases.py case lists, 8 of 12 modules identical, remaining differences all attributable to test-source changes between the shas, unexplained cases 0, fixture counts reconcile (261 and 417). No same-sha pre-split run exists, so byte-identical lists were not checkable. 147-07: 7438 old cases vs 7438 new, none disappeared, 18 module:task dirs identical (after fixing the vacuous 147-07-parity.sh, see below). |
| 3 | GRADLE_OPTS, concurrency group, `--continue`, matrix unchanged | verified from the workflow file, not from a CI run | 147-01-SUMMARY validated by inspection of the ci.yml diff (`--continue` kept in the Gradle test steps). Re-read of master ci.yml at closing: GRADLE_OPTS and the concurrency group keys are present; the matrix is generated from gradle.properties. This is a static check; a run cannot show that a setting is unchanged. |
| 4 | per-job timings recorded from a real run; fork lever decision | verified from CI | 147-03-TIMINGS (run 42853684303) and 147-07-EVIDENCE section 1 (run 42860121301). Fork lever `maxParallelForks`: NOT ATTEMPTED (needs a push and clean second run; fork-safety unknown); no build script change. |
| 5 | measured test-default speedup rule | resolved as: no variant adopted through the rule, negative result recorded | 147-EXPERIMENTS.md. See the caveat in "Open points". |

## 147-07 timing gate

147-07 reported VERDICT FAIL on its 540 s (max job) / 600 s (run wall) gate: test-rest 994 s, wall 1030 s. That gate was calibrated on the warm baseline (627 s test-default / 657 s wall) while the evaluated run was cold for tests (a kettle-util change invalidated the test cache; gradle-plugin about 808 s and testkit about 402 s really executed). The gate is retired as mis-calibrated; it is not claimed as met. Parity (a), artifact contract (b) and cache discipline (d) of 147-07 held; run-level criterion (c) did not and will not be re-measured.

## Verified from CI vs not

Verified from real CI runs: jobs run concurrently and green; artifact name and layout; case-list parity within the stated limit; per-job timings; cold-vs-cold wall 2053 s to 1030 s (one run each side); cache read-only/writer discipline of run 42860121301.

Not verified from CI: unchanged GRADLE_OPTS/concurrency/matrix (static inspection only); the fork lever (not attempted); any speedup variant under the criterion-5 rule (3-run medians never collected; harness and sharding plans not executed); warm-run behaviour of the test-plugin / test-rest layout; billable minutes of the 13-job layout; any run of the later `test-gradle-plugin` job.

## Open points

- Tooling defect found in 147-07: `147-07-parity.sh` used `find -mindepth 4 -maxdepth 4` and compared 0 cases while printing OK; fixed to depth 5 and rerun (7438 vs 7438). Parity claims above rely on the fixed script.
- `.github/workflows/ci.yml` now has a `test-gradle-plugin` job (commit 3fca855b, after the 147-07 evidence); no evidence in this phase covers it. See 147-EXPERIMENTS.md, "Inconsistency".
- Roadmap criterion 1 still names `test-default`; the current layout has test-plugin and test-rest (and test-gradle-plugin).
