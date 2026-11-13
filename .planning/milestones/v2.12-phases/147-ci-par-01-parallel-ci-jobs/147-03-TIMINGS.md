# 147-03 timings: measured from CI

Source: `gh run view --json jobs` and `gh run view --log` for run 42853684303 (head 9b216249, first complete green split run with the showcase job) against the last pre-split runs. Nothing was run locally.

## Runs compared

| run | sha | layout | wall (first job start to last job end) | note |
|-----|-----|--------|------|------|
| 42812021957 | f4725a92 | single `build` job | 2053 s (34.2 min) | last full-execution pre-split run; Gradle build cache did not short-circuit the tests |
| 42817056674 | 76700364 | single `build` job | 528 s (8.8 min) | same layout; docs-only change since the previous run, test and testKt tasks restored `FROM-CACHE` (16 test tasks from cache, 2 executed) |
| 42825817317 | dc40ec9f | split, no showcase job | 991 s (16.5 min) | first split run; showcase still inside test-default |
| 42853684303 | 9b216249 | split + showcase job | 657 s (10.9 min); 660 s from run creation | measured layout |

Important caveat: the old 34 min and the new 11 min are not the same workload state. The 9 min figure of run 42817056674 shows that a build-cache-warm single job is already about as fast as the split run. In run 42853684303 most of the cheap modules (kettle-mapper, -model, -tasty-emitter, -gradle-plugin, -metadata-frontend, -runtime, -util, -consumer-support, -coroutines-runtime `test`) were `FROM-CACHE`; `kettle-compiler-plugin:test`, `kettle-testkit:test`, `kettle-consumer:test` and all six `testKt*` tasks executed (test sources changed). The split speedup for a cache-cold or test-source-changing push is real (the six testKt tasks ran in parallel instead of in sequence), but a cache-warm push does not gain 3x.

## Per-job wall, run 42853684303

| job | wall | slowest step | gradle cache | cache role |
|-----|------|--------------|--------------|-----------|
| resolve Scala 3 matrix | 15 s | checkout 10 s | n/a | n/a |
| test-default | 627 s | Build and test 556 s (Gradle `BUILD SUCCESSFUL in 9m 15s`) | restore-key hit, saved | writer (master/main) |
| test-kt22 | 331 s | Test Kotlin line 22, 293 s | restore-key hit | read-only |
| test-kt24 | 311 s | line 24, 270 s | restore-key hit | read-only |
| test-kt19 | 298 s | line 19, 270 s | restore-key hit | read-only |
| test-kt20 | 295 s | line 20, 264 s | restore-key hit | read-only |
| test-kt23 | 267 s | line 23, 229 s | restore-key hit | read-only |
| test-kt21 | 218 s | line 21, 181 s | restore-key hit | read-only |
| showcase | 155 s | Build and run feature-showcase 80 s | restore-key hit | read-only |
| lint | 83 s | Kotlin-resolved assertion 29 s | restore-key hit | read-only |
| build (compile only) | 83 s | Set up Gradle 28 s; Assemble and compile all test classes 23 s | restore-key hit, saved | writer (master/main) |
| collect-reports | 11 s | upload merged reports 5 s | n/a | n/a |

Critical path: resolve (15 s) then test-default (627 s) then collect-reports (11 s), about 653 s plus scheduling; run wall 657 s. Queueing delay (run creation to first job start): 3 s, i.e. none; all ten parallel jobs started within 1 s of each other, so the runner pool was not the limit for this run.

Next slowest job after test-default is test-kt22 at 331 s, so removing 5 minutes from test-default is the only thing that shortens the run; changing any testKt leg changes nothing.

## What inside test-default dominates

From the Gradle task timestamps in the job log: `:kettle-compiler-plugin:test` ran 16:22:55 to 16:31:26 (about 8.5 min) and `:kettle-testkit:test` ran concurrently from 16:24:07 to 16:30:58 (about 6.8 min); the other module tests were cache hits or seconds long. So test-default is bounded by the plugin `test` task, with testkit running beside it on the same 4 vCPU runner.

## Runner minutes (cost side)

Sum of job walls: new 2694 s (44.9 min; 51 billable minutes when each job is rounded up to a minute) against old 2051 s (34.2 min; 35 billable minutes) for the cold single job, i.e. about +31 percent wall minutes and about +46 percent when billed in whole minutes per job. Setup (checkout, JDK, Gradle restore) is paid ten times instead of once. For the warm single job (528 s) the split costs about 5x the minutes.

## Fork lever (`maxParallelForks`)

Decision: NOT ATTEMPTED. Reason: it qualifies on the data (test-default dominates by 296 s over the next job, and the plugin `test` task is the single long pole), but the plan's trial needs a CI run with `-PkettleTestForks=2` and a second clean run, which requires a push, and this execution may not push. No build script or ci.yml edit was made; the default behavior (one fork per test task) is unchanged. A trial is still the only way to find out whether the kctfork/ScalaOracle suites are fork-safe (shared temp dirs and `build/kettle-test-repo` are the suspects named in the research; 2 forks x 4 GB heap plus the 4 GB Gradle JVM is the ceiling on a 16 GB runner).

## Recommendation only (a further split is a user decision)

- Split `test-default` into `:kettle-compiler-plugin:test` and the rest (`test` of every other module, mainly testkit). Expected gain: testkit stops competing with the plugin task for the 4 vCPUs, so the long pole becomes the plugin test alone, probably 1 to 2 minutes less; cost: another job with set-up, and cache-hit tests would run in a job that does nothing else.
- Or the fork trial above, in the same job.
- Splitting the plugin `test` task by test class group would be the next lever but needs Gradle test filtering, which is a build-script change not in this phase.
