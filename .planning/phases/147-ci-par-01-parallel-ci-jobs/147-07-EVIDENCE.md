# 147-07 evidence: test-default split into test-plugin and test-rest

Run evaluated: GitHub Actions run 42860121301, head f96f34e5 (ci.yml from 80448dd9, docs from f96f34e5), all jobs green. Parity baseline: run 42853684303 (head 9b216249, single test-default). Cold-vs-cold reference: run 42812021957 (old single job, 2053 s). Nothing was run locally; data from `gh run view --json/--log` and the artifact zips.

VERDICT: FAIL

Reading: criteria (a), (b), (d) hold; criterion (c) (timing) is NOT MET on this run. Per the plan rule this is reported as "split correct but did not pay off" on the timing gate as written (max job 994 s vs 540 s, run wall 1030 s vs 600 s). The user decides whether to keep the split or revert the two jobs. Context the user needs for that decision (see "Why the timing gate is not comparable", below): the run was cold for tests, the 627 s / 657 s baseline was warm, and cold-vs-cold the split cut the wall from 2053 s to 1030 s (-50 percent). The criteria were not bent.

## 1. Timings (run 42860121301)

Run wall: createdAt/start 16:58:47Z to last job end 17:15:57Z = 1030 s (17.2 min). Queue delay: 0 s (run start 16:58:47, first job 16:58:49; all parallel jobs started 16:59:09-16:59:10).

| job | wall (s) | main step (s) | step |
|-----|----------|---------------|------|
| resolve Scala 3 matrix | 18 | 15 | checkout |
| build (compile only) | 266 | 207 | Assemble and compile all test classes (16:59:43-17:03:10) |
| test-plugin | 334 | 281 | Test compiler plugin (16:59:40-17:04:21); `BUILD SUCCESSFUL in 4m 40s`, 24 executed / 2 from cache |
| test-rest | 994 | 929 | Build and test everything else (16:59:42-17:15:11); `BUILD SUCCESSFUL in 15m 28s`, 173 tasks: 135 executed / 38 from cache |
| showcase | 226 | 102 + 78 | publish plugin modules / build and run feature-showcase |
| lint | 84 | 1 | assertions |
| test-kt19 | 290 | 242 | |
| test-kt20 | 305 | 260 | |
| test-kt21 | 245 | 207 | |
| test-kt22 | 319 | 280 | |
| test-kt23 | 349 | 307 | |
| test-kt24 | 409 | 378 | |
| collect-reports | 12 | | starts 17:15:45 right after test-rest ends (17:15:43) |

`:kettle-compiler-plugin:test` shows `> Task :kettle-compiler-plugin:test` with no FROM-CACHE marker (started 17:00:49, ran to 17:04:20), i.e. executed. The run is cold for tests (see below).

Critical path: resolve (18 s) then test-rest (994 s) then collect-reports (12 s). Next slowest job after test-rest is test-kt24 at 409 s.

## 2. Timing criteria vs measured (cold-for-tests run)

| criterion | required | measured | result |
|-----------|----------|----------|--------|
| max(test-plugin wall, test-rest wall) | at most 540 s | 994 s | NOT MET |
| run wall | at most 600 s | 1030 s | NOT MET |

### Why the timing gate is not comparable (recorded, not used to bend the criteria)

- The 627 s test-default / 657 s wall baseline (147-03-TIMINGS.md) was effectively a warm run: nine modules' `test` tasks, including `:kettle-gradle-plugin:test`, were FROM-CACHE (only the plugin `test`, testkit, consumer and the six testKt tasks executed).
- Run 42860121301 is cold for tests: commit 4c95b765 changed kettle-util (NonEmptyString.dot), which invalidated the Gradle build cache for the tests of nearly all modules. Here `:kettle-gradle-plugin:test` (about 808 s, see section 6), `:kettle-testkit:test` (about 402 s) and `:kettle-tasty-emitter:test` really executed, none of which were in the baseline's executed set. test-rest only had one task from cache among the test tasks I could see (`:kettle-runtime:test FROM-CACHE`).
- Fair comparison is cold-vs-cold: old single job cold 2053 s (run 42812021957) against 1030 s now: -1023 s (-50 percent). The part that matches the baseline's executed set improved too: `:kettle-compiler-plugin:test` finished in 4m 40s inside test-plugin (old report duration 8m44s inside the single job, where it competed with testkit and others for 4 vCPUs).
- What this run does not show: the cold-run behaviour of a layout whose workload equals the baseline's. The 540/600 s thresholds were derived from the warm 627/657 s baseline and are not reachable on a cold run because the cold workload contains about 13 minutes of gradle-plugin test time that a warm run skips entirely.
- No existing run in this repo satisfies both "plugin test executed" and "gradle-plugin/testkit tests cached" for the new layout, so the plan's gate (c) cannot be PASS on any run where the plugin test executes and gradle-plugin does not. A further run on a push that touches only plugin test sources would be the like-for-like comparison.

## 3. Parity (step 2)

Artifacts: `test-reports-scala-3.9.0` of run 42853684303 (old) and 42860121301 (new). `gh run download -n` fails on both artifacts with `error extracting zip archive ... base-style.css: file exists` (the merged artifact contains one duplicated zip entry, same in old and new, so it is not caused by the split); I fetched the zips with `gh api .../artifacts/<id>/zip` and extracted with `unzip -o` instead.

`147-07-parity.sh` was genuinely broken: its `find -mindepth 4 -maxdepth 4` never matched `<module>/build/reports/tests/<task>` (depth 5), so it compared 0 cases and printed `PARITY: OK` vacuously (first run: "old cases: 0, new cases: 0"). Fixed to `-mindepth 5 -maxdepth 5`; rerun output:

```
old cases: 7438
new cases: 7438
--- disappeared (must be empty) ---
--- new (allowed) ---
PARITY: OK
```
exit 0. The module:task directory set is identical in old and new (18 entries): kettle-compiler-plugin:{test,testKt19..testKt24}, kettle-consumer-support:test, kettle-consumer:test, kettle-coroutines-runtime:test, kettle-gradle-plugin:test, kettle-mapper:test, kettle-metadata-frontend:test, kettle-model:test, kettle-runtime:test, kettle-tasty-emitter:test, kettle-testkit:test, kettle-util:test. Disappeared list empty, no new cases. Criterion (a): MET.

## 4. Artifact contract (step 3)

Jobs of the run: resolve, build, test-plugin, test-rest, test-kt19..24, showcase, lint, collect-reports. No `test-default` job. Criterion (b): all 13 jobs `success`, collect-reports `success`: MET.

Artifacts of the run: reports-test-plugin-scala-3.9.0, reports-test-rest-scala-3.9.0, reports-test-kt19..kt24-scala-3.9.0 (six), test-reports-scala-3.9.0. All present: MET. collect-reports produced `test-reports-scala-3.9.0` with the module/task set unchanged (section 3).

## 5. Cache discipline (step 4)

| job | cache-read-only | restore | save on this master run |
|-----|-----------------|---------|-------------------------|
| build | false | restore-key hit on `gradle-home-v1\|Linux-X64\|build[...]-718baf2b...` | saved `...\|build[...]-f96f34e5...` plus instrumented-jars, groovy-dsl, transforms |
| test-plugin | false | restore-key hit on the old `test-default[...]-718baf2b...` entry | saved `...\|test-plugin[...]-f96f34e5...` plus instrumented-jars, groovy-dsl, dependencies, transforms |
| test-rest | false | restore-key hit on the old `test-default[...]-718baf2b...` entry | saved `...\|test-rest[...]-f96f34e5...` plus instrumented-jars, groovy-dsl, dependencies, transforms |
| lint | true | restore-key hit (test-default entry) | "Cache is read-only: will not save state" |
| showcase | true | restore-key hit | "Cache is read-only: will not save" |
| test-kt19..24 | true | restore-key hit | "Cache is read-only: will not save" (checked kt22 in detail, all six read-only) |

Two-writer question: no warning about duplicate keys or reservation failure anywhere in the run log (grep for "already exists|reserve cache|Failed to save" = 0 matches). Each writer saves its own job-keyed home entry (`test-plugin[...]`, `test-rest[...]`), and the shared content-addressed entries (jars, groovy-dsl, transforms, dependencies) got distinct content hashes per job, so they do not collide. Because this was the first run after the split, both new writers restored from the legacy `test-default[...]` entry; later runs will restore their own entries. Criterion (d): MET.

## 6. test-rest per-task timing and the next split candidate

Measured from timestamps of the Gradle log (`> Task :x:test` and the interleaved test output lines of that task) in test-rest, plus the HTML report duration per task (summed test time, parallel work inflates it):

| task | first log line | last test output line | window (s) | report duration |
|------|----------------|-----------------------|-----------|------------------|
| :kettle-gradle-plugin:test | 17:01:42 | 17:15:10 (`:check` follows) | about 808 | 13m57.7s |
| :kettle-testkit:test | 17:04:32 | 17:11:14 (`:testkit:check`) | about 402 | 6m39.4s |
| :kettle-tasty-emitter:test | 17:02:21 | about 17:03:01 | about 40-100 | 1m25.0s |
| :kettle-consumer:test | 17:01:16 | | short | 15.1 s |
| :kettle-coroutines-runtime:test | 17:01:22 | | short | 7.5 s |
| other module tests (mapper, model, metadata-frontend, consumer-support, util, runtime) | | | seconds | 1.8-3.3 s each; runtime FROM-CACHE |

Gradle-plugin work also shows a quiet period: after `:kettle-util:test` at 17:11:27 the only output is gradle-plugin tests (MillPluginPurityTest finished at 17:14:27, SbtPluginSubstitutionTest at 17:15:09), i.e. about 223 s plus where `:kettle-gradle-plugin:test` is the only task still running while the other three vCPUs idle.

Conclusion: test-rest's 994 s is bounded by `:kettle-gradle-plugin:test` (808 s window, ends at the very end of the job); `:kettle-testkit:test` runs beside it for 402 s and finishes 4 minutes before it. Candidates, by measured size:

1. Split `:kettle-gradle-plugin:test` into its own job (`test-gradle-plugin`): test-rest would shrink to about the testkit-bound 402-430 s, the new job would be about 808 s + setup (about 850 s); critical path 994 s becomes about 850 s (saves about 140 s), because gradle-plugin alone is the pole. Not enough to reach 540 s by itself; reaching 540 s would need splitting the gradle-plugin tests internally (the Mill/sbt/Gradle TestKit suites, e.g. test filtering into two tasks), which is a build-script change.
2. Move `:kettle-testkit:test` out (about 402 s): saves nothing on the critical path (it is not the pole) but would stop it competing with gradle-plugin for 4 vCPUs, perhaps 1-2 minutes off gradle-plugin's own window.
3. test-kt24 (409 s) is the next job after these; only relevant after the pole drops below 409 s.

On a warm run `:kettle-gradle-plugin:test` and `:kettle-testkit:test` are FROM-CACHE (as in run 42853684303), so candidate 1 would only pay off on cold runs (any kettle-util or core change). No warm run of the new layout was measured.
