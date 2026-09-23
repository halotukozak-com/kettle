---
phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache
plan: 03
subsystem: build-config
tags: [gradle, configuration-cache, build-config, maven-publish, evidence-driven]

# Dependency graph
requires:
  - phase: 45
    provides: "45-01 (flake fix) and 45-02 (JUnit5 class-level parallelism) committed before this plan
      started, so the real `check` runs here exercise the FINAL build configuration including 45-02's
      `systemProperty` additions, and a red suite would have been interpretable"
  - phase: 44
    provides: "The named risk that kettle-gradle-plugin's sbt/mill/scala-cli fixture probes can trip
      external HTTP 429 rate-limiting — watched for and confirmed absent in all three runs here"
provides:
  - "Gradle's configuration cache enabled repo-wide: `org.gradle.configuration-cache=true` in
    `gradle.properties`, earned by a zero residual problem count rather than asserted"
  - "18 real configuration-cache incompatibilities fixed across 9 build scripts, every one traced to a
    numbered entry in Gradle's own report"
  - "evidence/45-03-cc-problems.txt: the pre-fix enumeration from Gradle's own report (CC-PROBLEMS-BEFORE: 18)"
  - "evidence/45-03-cc-optin.txt: the conditional opt-in decision (CC-OPTIN-MODE: persistent,
    CC-RESIDUAL-PROBLEMS-AT-OPTIN: 0)"
  - "evidence/45-03-cc-reuse.txt: SC3 PASS (CC-PROBLEMS-AFTER: 0 over a 124/124-executed real `check`) and
    SC4 FAIL (CC-RUN2-REUSED-CACHE: no) with the cause isolated by four controlled experiments"
  - "The measured finding that the full `check` graph cannot reuse its configuration-cache entry because
    `:kettle-gradle-plugin:test` resolves the `dev.kettle:kettle-consumer` snapshot it also republishes"
affects: [45-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Treating Gradle's own `configuration-cache-report.html` as the only authority on what is
      incompatible, and reading its `totalProblemCount` out of the embedded JSON rather than eyeballing the
      rendered page or trusting the exit code"
    - "Separating a cache MISS from a cache PROBLEM: an invalidated entry is reported as a
      `cacheActionDescription`, never appears in the problem list, and is not grounds to downgrade an opt-in"
    - "Isolating a cache invalidation with controlled store/mutate/repeat experiments across progressively
      larger task graphs, so the cause is named by measurement instead of inferred from a build script"
    - "Running a forced-execution coverage invocation (`--rerun-tasks`) SEPARATELY from the two ordinary
      consecutive builds, because mixing a start-parameter change into the pair would change the
      configuration-cache key and produce a miss unrelated to the claim under test"
    - "Verifying regenerated untracked directories with `find ! -path '*/evidence/*'` and `diff -rq`
      against their archived copies before any `rm -rf`, never a blanket `git clean -fd`"

key-files:
  created:
    - .planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/evidence/45-03-cc-problems.txt
    - .planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/evidence/45-03-cc-optin.txt
    - .planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/evidence/45-03-cc-reuse.txt
  modified:
    - gradle.properties
    - build.gradle.kts
    - kettle-testkit/build.gradle.kts
    - kettle-model/build.gradle.kts
    - kettle-metadata-frontend/build.gradle.kts
    - kettle-consumer/build.gradle.kts
    - kettle-consumer-support/build.gradle.kts
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-tasty-emitter/build.gradle.kts
    - kettle-gradle-plugin/build.gradle.kts

key-decisions:
  - "Recorded SC4 as FAIL with its real cause instead of engineering around it: removing the invalidation
    means changing how `kettleConsumerTool` obtains its classpath, which changes what
    `:kettle-gradle-plugin:test` actually exercises — a test-infrastructure design decision, not a
    configuration-cache fix, and out of scope for a measurement task"
  - "Kept the persistent opt-in after SC4 failed, because a cache miss is not a cache problem: the residual
    problem count is still 0, Gradle's default problems mode `fail` is therefore never triggered, and both
    authoritative runs exited 0"
  - "Added a forced-execution coverage run when the ordinary pair came back fully UP-TO-DATE in 5s and 2s —
    a 3-second green `check` proves nothing about execution-time problems, so SC3's coverage was earned
    from a 40m 31s run in which all 124 actionable tasks really executed"
  - "Disclosed that run 2 overwrote run 1's HTML report (same entry directory, 2 seconds apart) rather than
    quietly citing one report as though it were both"

metrics:
  duration: ~55 min (Task 3 only; ~47 min of it real Gradle execution)
  completed: 2026-09-21
---

# Phase 45 Plan 03: Configuration Cache Enablement and Verification Summary

Gradle's configuration cache is enabled repo-wide after fixing 18 real incompatibilities from Gradle's own
report; SC3 passes with zero problems over a fully-executed `check`, and SC4 fails for a structural
publish/consume cycle that is named, isolated and recorded rather than worked around.

## What was built

**Task 1 — enumeration (commit `5534c260`).** Ran the build under `--configuration-cache` for the first
time in its history and transcribed Gradle's own report: 18 problems, only 3 of which 45-RESEARCH.md had
predicted. Zero build scripts were touched by this commit, so Task 2's fixes could be checked against
evidence rather than against a hypothesis.

**Task 2 — fixes and the conditional opt-in (commit `affb4277`).** Fixed all 18 across 9 build scripts.
They collapsed into three shapes: a serialized lambda reading a script-level `val` (15), a live `Project`
captured through `rootProject` (1), and `Task.project` reached at execution time (1). The residual count
reached 0, which earned the PERSISTENT opt-in — `org.gradle.configuration-cache=true` written into
`gradle.properties`.

**Task 3 — the authoritative proof (commit `9982ef19`).** Three real Gradle invocations. SC3 and SC4 are
measured and reported as two separate claims.

## Key implementation details

- **SC3 PASS.** `./gradlew check --configuration-cache --rerun-tasks` ran 40m 31s with
  `124 actionable tasks: 124 executed`, BUILD SUCCESSFUL, and Gradle's report reads
  `"totalProblemCount":0,"uniqueProblemCount":0`. All four `checkXxxPurity` tasks and both
  `jvmArgumentProviders`-carrying test tasks genuinely executed — 4 of 4 and 2 of 2. 18 → 0.
- **SC4 FAIL.** Two ordinary consecutive `./gradlew check --configuration-cache` runs. Run 2 did not print
  `Reusing configuration cache.` It printed
  `Calculating task graph as configuration cache cannot be reused because file 'build/kettle-test-repo/dev/kettle/kettle-consumer/0.1.0-SNAPSHOT/maven-metadata.xml' has changed.`
  Note it is NOT `Calculating task graph as no cached configuration is available` — the entry existed and
  was found, then rejected. Run 2 is not a cold cache.
- **The cause, isolated rather than guessed.** `:kettle-gradle-plugin:test` resolves
  `dev.kettle:kettle-consumer:0.1.0-SNAPSHOT` by coordinate from the build-local `build/kettle-test-repo`
  (`kettle-gradle-plugin/build.gradle.kts:179`, consumed at `:306`) AND depends on the publish tasks that
  rewrite that snapshot (`:218` → the `:189-211` list, which includes `:kettle-consumer`). Unique-snapshot
  publishing bumps `<lastUpdated>` and `<buildNumber>` every time — measured directly, the file's md5
  changed across a single publish. Gradle fingerprints the resolved snapshot metadata into the entry, so
  every `check` invalidates the next one's.
- **Four controlled experiments** separated "this build cannot reuse" from "this one task graph cannot
  reuse". `help`, `:kettle-model:checkModelPurity` and `:kettle-gradle-plugin:tasks` all reuse across a
  deliberate republish; `:kettle-gradle-plugin:test --dry-run` does not. The decisive pair is
  `:kettle-gradle-plugin:tasks` (configures the project — reuses) versus `:kettle-gradle-plugin:test`
  (enters the cycle — invalidated).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] The ordinary pair came back fully UP-TO-DATE and could not carry SC3's coverage**

- **Found during:** Task 3, Step 1
- **Issue:** Task 2's own verification invocations had left the tree fully built, so the first authoritative
  `check` finished in 3s with every test task `UP-TO-DATE`. Execution-time configuration-cache problems
  only surface when a task actually runs, and the plan's Step 3 forbids claiming SC3 for a task that never
  ran. A 3-second green `check` would have been a green number with nothing behind it.
- **Fix:** Added a separate forced-execution coverage invocation,
  `./gradlew check --configuration-cache --rerun-tasks`, which ran 40m 31s with all 124 actionable tasks
  executed and reported 0 problems. It is deliberately NOT part of the SC4 pair: `--rerun-tasks` is a start
  parameter, and mixing it in would change the configuration-cache key between the two runs and produce a
  miss unrelated to the claim under test. The pair was then run as two identical ordinary builds.
- **Files modified:** none (measurement only)
- **Commit:** `9982ef19`

**2. [Rule 3 - Blocking] Regenerated archived-phase evidence directories**

- **Found during:** Task 3, after the coverage run
- **Issue:** The recurring Phase 37-03 hazard — `kettle-testkit`'s injected `kettle.*Evidence.dir` system
  properties recreated four untracked directories for phases already archived to
  `.planning/milestones/v1.5-phases/` (38, 39, 40, 40.1).
- **Fix:** Verified before deleting, not after. `find <dir> -type f ! -path '*/evidence/*'` returned nothing
  for all four (no plan, summary, gate or research document recreated), and `diff -rq` against the archive
  confirmed every one of the 15 regenerated files is an `evidence/*.txt` with an archived counterpart. Only
  then were those four specific paths removed with `rm -rf`. No blanket `git clean -fd`.
- **Files modified:** none committed
- **Commit:** `9982ef19` (documented in the transcript's `## Working-tree hygiene`)

### Deferred Issues

**SC4's publish/consume cycle was NOT fixed, by design.** Breaking it means changing how the outer build's
`kettleConsumerTool` configuration obtains its classpath — a coordinate resolved from the build-local
snapshot repo versus a project dependency — which changes what `:kettle-gradle-plugin:test` actually
exercises. That is a design decision about test infrastructure, not a configuration-cache fix, and it sits
outside a plan whose Task 3 is explicitly a measurement task ("If reuse genuinely does not happen for a
structural reason, that is SC4 = PARTIAL/FAIL, recorded with the real cause — not retried until it looks
good"). It is also pre-existing build structure, not a regression from Task 2's fixes: the problem count is
zero in every run. **Plan 45-04 owns the decision.**

## Honest scope notes

- **Run 1's HTML report is not separately recoverable.** Runs 1 and 2 requested the same tasks, produced
  the same entry directory, and run 2 (19:55:09Z) overwrote run 1's report (19:55:07Z) two seconds later.
  What is on record for run 1 is its complete console log, which contains no problem line of any kind. SC3's
  count is taken from the coverage run's independent surviving report and corroborated by run 2's.
- **SC3's coverage comes from the coverage run, not the pair.** In the pair, the four purity tasks executed
  in both runs but the test tasks were UP-TO-DATE. This is stated plainly in the transcript's coverage table
  rather than blurred across runs.
- **No authentication gates** were encountered. **No HTTP 429** rate-limiting occurred in any of the three
  runs; the sbt/mill/scala-cli fixture probes ran and passed.

## Requirements bookkeeping

Deliberately NOT done here. SPEED-05 stays `[ ]`/Pending, and `.planning/REQUIREMENTS.md`,
`.planning/ROADMAP.md` and `.planning/STATE.md` are untouched by all three commits
(`git diff --name-only 5534c260~1 HEAD --` on those three paths is empty). Plan 45-04 (CLOSING) owns all
phase bookkeeping — and with SC4 failing, SPEED-05 should not be marked complete on this plan's evidence.

## Commits

| Task | Commit     | Message                                                                  |
| ---- | ---------- | ------------------------------------------------------------------------ |
| 1    | `5534c260` | test(45-03): enumerate the real configuration-cache problems from Gradle's own report |
| 2    | `affb4277` | fix(45-03): make the build configuration-cache-compatible and opt in persistently |
| 3    | `9982ef19` | test(45-03): prove SC3 with two real runs and record SC4's structural failure |

## Self-Check: PASSED

- All 3 evidence files and this summary exist on disk.
- All 10 files listed under `key-files.modified` exist.
- All 3 commit hashes (`5534c260`, `affb4277`, `9982ef19`) resolve in `git log`.
- The three cited `kettle-gradle-plugin/build.gradle.kts` line numbers were re-read and match what the
  summary claims they contain (`:179` the `kettleConsumerTool` coordinate, `:218` the
  `dependsOn(kettleTestRepoPublishTasks)`, `:306` the `inputs.files(kettleConsumerTool)`).
- The phase invariant holds: `kettle-gradle-plugin/build.gradle.kts:301` still reads exactly
  `systemProperty("junit.jupiter.execution.parallel.enabled", "false")`, and
  `git diff 5534c260~1 HEAD -- kettle-gradle-plugin/build.gradle.kts | grep -c 'junit.jupiter.execution.parallel'`
  is `0` across the whole plan.
- `git diff --name-only 5534c260~1 HEAD -- 'kettle-*/src'` is empty — no test or production source changed.
- Task 3's automated verify block ran and passed; the plan-level verification block passed on all 7 checks.
