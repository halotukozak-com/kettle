# Phase 162 result

## Baseline

Sample: the last 40 completed `ci.yml` runs (2026-11-14): 20 pull_request cancelled, 6 push cancelled, 4 push success, 4 pull_request success, 4 pull_request failure, 2 push failure. Cancelled runs are excluded from the timings. Not a benchmark: small sample, wall-clock includes queue time on three shared runners and competition between runs for the pool.

### Failure history (6 red runs)

| run | event | first failed job | first failure at (min after first job start) | run wall-clock (min) | runner-min running after first failure |
|---|---|---|---|---|---|
| 43582094718 | push main | test-plugin (Scala 3.3.9) | 3.6 | 94.9 | 38.9 |
| 43573847096 | PR | lint | 0.8 | 1.0 | 0.3 |
| 43531084559 | push main | lint | 0.7 | 2.2 | 0.4 |
| 43490491509 | PR | build | 0.7 | 4.0 | 0.5 |
| 43488236524 | PR | test-gradle-plugin | 7.6 | 48.4 | 38.5 |
| 43486208962 | PR | test-plugin (Scala 3.10.1) | 5.5 | 21.5 | 30.8 |

First failure: lint 2 of 6, build 1 of 6, a suite 3 of 6. The two lint-first runs were already cheap (0.3 and 0.4 runner-min after the failure). The three suite-first runs kept 30.8 to 38.9 runner-minutes running after the first failing leg. Median runner-min after first failure: about 15 over all six, 38.5 over the suite-first runs.

Reading: the lint gate protects a small slice of red runs (lint-first is 2 of 6, and those were already cheap). The cost is a suite leg failing while sibling legs and other suites keep running. PR-only matrix fail-fast removes the sibling legs of the failed matrix on pull requests; the other suites still finish.

### Green-run reference (critical path before the change)

| run | event | wall-clock (min) | lint (min) | build (min) |
|---|---|---|---|---|
| 43578870038 | push main | 92.1 | 0.6 | 0.4 |
| 43484686337 | PR | 10.3 | 0.6 | 0.4 |
| 43477811775 | PR | 11.2 | 0.6 | 0.4 |
| 43469909290 | push main | 31.2 | 0.6 | 0.4 |
| 43469900016 | push main | 14.3 | 0.6 | 0.3 |

Maximum over the five: lint 0.6 min, build 0.4 min. lint starts together with build, so adding it to the suites' needs delays them by at most about 0.2 min.

### Method (read-only)

```
gh run list --repo halotukozak-com/kettle --workflow ci.yml --status completed --limit 40 --json databaseId,event,conclusion,createdAt,updatedAt,headBranch
gh run view <id> --repo halotukozak-com/kettle --json jobs     # per failure/success run
```

First failure = job with conclusion failure and smallest completedAt. Runner-min after = sum over jobs of (completedAt minus max(first failure time, job startedAt)) for jobs finishing after it. The helper script lived in the scratchpad only; nothing committed.

## 162-01 fail-fast

Decision: option A (lint gates the suites; matrix fail-fast on pull requests only).

CI-PENDING: the pull request has not merged. After merge, fill in:

- PR number and merge commit.
- Green-path cost: wall-clock matrix to collect-reports for at least 3 green post-merge runs against the Baseline reference (must add at most 0.5 min; otherwise report it and propose option C).
- Failure path: for any post-merge red run, `gh run view <id> --repo halotukozak-com/kettle --json jobs --jq '.jobs[] | [.name,.conclusion,.startedAt,.completedAt] | @tsv'`.
- Nothing hidden: for a push or schedule run after merge, `gh run view <id> --repo halotukozak-com/kettle --json jobs --jq '[.jobs[].name]'` must list every suite job and every matrix leg.

## 162-02 caches

## 162-03 retry policy

## 162-04 sharding

## Conclusion
