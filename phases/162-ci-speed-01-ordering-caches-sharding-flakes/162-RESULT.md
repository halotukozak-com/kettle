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

Diagnosis (local, two git worktrees of one commit at different absolute paths, `--build-cache --info -Dorg.gradle.caching.debug=true -PscalaTestVersion=3.9.0 --offline`, key lines compared with a scratchpad awk/diff):

- `:kettle-compiler-plugin:testKt24` is cacheable (key computed, no "Caching disabled"), but 4 of 79 key lines differed between checkouts: `coreFixtureSrcDir`, `dataEnumSealedFixtureSrcDir`, `nestedClassifierFixtureSrcDir`, `reachFixtureSrcDir`, all fingerprinted `ABSOLUTE_PATH{...}` because `inputs.dir(...)` defaults to absolute path sensitivity. `scalaOracleClasspath`, `kotlinReflectProbeFile` and `kctforkFixtureKt24Classpath` were also `ABSOLUTE_PATH` (Gradle User Home path; equal across the shared runner machine, but path-dependent in principle). The compiled-class classpath was already `CLASSPATH`-normalised and the `java.io.tmpdir` / argument-provider values did not move the key. On the self-hosted machine each runner has its own workspace path, so an entry stored by a job on one runner could never serve a job on another: consistent with `:testKt22` executing with identical inputs while the single-valued `test` was sometimes served.
- Fix: `PathSensitivity.RELATIVE` for the four source directories, `NAME_ONLY` for the three jar sets. After the change both worktrees compute key `adf8a1a6a682734758c1a20dcb10c284` for `testKt24`, and the 18 other key lines are identical (RED before: keys `2cc54f9b...` vs `20bcd237...`). Proof of a real hit: ran `testKt24` to completion in worktree A, then in worktree B at a different path: `> Task :kettle-compiler-plugin:testKt24 FROM-CACHE` (0.85 s total). A source change still changes the key (the classpath and test class inputs are untouched).
- Configuration cache: `./gradlew help` twice in one worktree -> "Configuration cache entry stored." then "Reusing configuration cache."; after `rm -rf .gradle/configuration-cache` (what `actions/checkout`'s clean does) -> "stored" again, so the entry is never reused across jobs. A persistent `-Dorg.gradle.projectcachedir` was not added: the saving is 1.5 to 8 s per job, it cannot be verified across two jobs without a CI run, and a shared directory between concurrent runners is a risk (T-162-08). Dropped.
- `:kettle-gradle-plugin:test`: also cacheable by Gradle's own rules (key computed), but 12 key lines differ across checkouts: `systemProperties` (absolute `kettle.testRepo`, evidence dirs, `kettle.sbtPluginDir`, `kettle.millPluginDir`), `arrowGlueFixtureJar`, `consumerFixtureJar`, `zincBumpFixtureV1Jar`, `zincBumpFixtureV2Jar`, `kettleSbtPluginSrc`, `kettleSbtPluginBuildSbt`, `kettleMillPluginSrc`, `kettleMillPluginBuildMill`. The launcher identity (sbt, Mill, scala-cli under `/opt/homebrew/bin`) and the dependency mirror are not declared inputs, so a hit could hide an external-tool regression. NOT changed: waiting for the option-a / option-b decision (default recommendation: option-a, explicit `doNotCacheIf`).

Hit rate from CI: CI-PENDING. After merge, for the push run: `gh run view <run-id> --repo halotukozak-com/kettle --log | grep -E 'Task :.*testKt[0-9]+' | grep -cE 'FROM-CACHE|UP-TO-DATE'` against the executed count, and the `plugin on Kotlin X` step times against the 112 s median. Expectation: same-tree re-runs (rerun of failed jobs, push after merge of an unchanged PR head) hit regardless of which runner picks the job; a PR that changes compiler-plugin sources still misses.

## 162-03 retry policy

## 162-04 sharding

## Conclusion
