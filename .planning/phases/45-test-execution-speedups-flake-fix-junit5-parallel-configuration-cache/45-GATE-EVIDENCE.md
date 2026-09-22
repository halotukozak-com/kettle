# Phase 45 Gate Evidence — Test Execution Speedups (Flake Fix, JUnit5 Parallel, Configuration Cache)

**Measured:** 2026-09-21 / 2026-09-22 (plans 45-01 through 45-04) · **Requirements:** SPEED-03, SPEED-04,
SPEED-05 · **Tools:** Gradle 9.6.1, Java 21 (OpenJDK 21.0.10, Homebrew), Kotlin 2.4.0, Scala 3 matrix:
LTS leg 3.3.8 + latest leg 3.9.0.

This is Phase 45's designated closing-plan gate (45-04), backing all four of `ROADMAP.md`'s "### Phase 45"
success criteria. Every quoted line below comes from a committed file under
`.planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/evidence/`,
named per quote — never a paraphrase presented as measurement.

Two of the four criteria are met, two are not. The verdicts below are what the committed numbers say.

---

## SC1 — the TargetNameSpikeTest / DerivedTastyLoadSweep flake

**ROADMAP criterion (verbatim):**

> 1. `TargetNameSpikeTest`/`DerivedTastyLoadSweep` pass consistently (N consecutive real green runs) when
>    `kettle-tasty-emitter:test` and `kettle-testkit:test` run in the SAME Gradle invocation — the exact
>    combination that reproduced the flake per Phase 40's own recorded finding.

### Before

The flake is recorded in four independent prior places, quoted in `evidence/45-01-flake-repeat.txt`'s own
`## BEFORE (cited, not re-measured)` section. From
`.planning/milestones/v1.5-phases/40-generic-array-vararg-support/deferred-items.md`, via that file:

```
**Issue:** `TargetNameSpikeTest > the TASTY shape of a targetName annotation on a DEFDEF is captured
verbatim` (added by plan 40-08, unmodified by this plan) fails
(`expected printed TASTY to contain ANNOTATION: ==> expected: <true> but was: <false>`) when
`./gradlew :kettle-tasty-emitter:test :kettle-testkit:test` runs as ONE combined invocation --
reproduced identically on both matrix legs, with and without `--max-workers=1`.
```

It also fired on both legs of the Phase 41-05 blanket gate and in all three of Phase 44's full-scale gate
attempts (`44-GATE-EVIDENCE.md`, quoted in the same section).

### After

Commit `52d5dc81` converted `DerivedTastyLoadSweep` from a Kotlin `object` — whose `by lazy` dotc-backed
`URLClassLoader` was built once per Gradle worker JVM and accumulated dotc's JVM-static compiler state
across every test class in that JVM — into an `internal class ... : AutoCloseable`, instantiated once per
consuming test class under `@TestInstance(Lifecycle.PER_CLASS)` and closed in that class's `@AfterAll`.
Three test-source files changed; no build file and no `gradle.properties` was touched.

### Measured

From `evidence/45-01-flake-repeat.txt` (`## Machine-readable`), five real consecutive
`./gradlew :kettle-tasty-emitter:test :kettle-testkit:test --rerun-tasks` invocations — the exact
combination SC1 names — with nothing re-rolled or discarded:

```
FLAKE-REPEAT-N: 5
FLAKE-REPEAT-GREEN-RUNS: 5
FLAKE-REPEAT-RED-RUNS: 0
FLAKE-REPEAT-TARGETNAME-FAILURES: 0
```

Its per-run table, same file:

```
| Run | Start (UTC)          | End (UTC)            | Outcome | Notes                                                              |
| 1   | 2026-09-21T16:28:35Z | 2026-09-21T16:31:31Z | GREEN   | `BUILD SUCCESSFUL in 2m 54s`, 59/59 tasks executed, 746 PASSED lines |
| 2   | 2026-09-21T16:31:31Z | 2026-09-21T16:34:16Z | GREEN   | `BUILD SUCCESSFUL in 2m 44s`, 59/59 tasks executed, 746 PASSED lines |
| 3   | 2026-09-21T16:34:16Z | 2026-09-21T16:37:24Z | GREEN   | `BUILD SUCCESSFUL in 3m 7s`, 59/59 tasks executed, 746 PASSED lines  |
| 4   | 2026-09-21T16:37:24Z | 2026-09-21T16:40:20Z | GREEN   | `BUILD SUCCESSFUL in 2m 55s`, 59/59 tasks executed, 746 PASSED lines |
| 5   | 2026-09-21T16:40:20Z | 2026-09-21T16:43:01Z | GREEN   | `BUILD SUCCESSFUL in 2m 38s`, 59/59 tasks executed, 746 PASSED lines |
```

The larger sample — this phase's own full blanket gate, both Scala legs, from
`evidence/45-04-blanket-gate.txt` (`## Machine-readable`):

```
GATE-TARGETNAME-FAILURES: 0
```

and, from the same file's `## Failures and classification`, read from the JUnit XML rather than console
output:

```
lts    : TEST-dev.kettle.testkit.consumer.TargetNameSpikeTest.xml  tests="2" skipped="0" failures="0" errors="0"
latest : TEST-dev.kettle.testkit.consumer.TargetNameSpikeTest.xml  tests="2" skipped="0" failures="0" errors="0"
```

That file also records what makes this the strongest available sample: *"This is the first blanket gate in
the project's history in which that class is green on both legs without a re-run. Phase 41-05 hit it on
both legs; all three of Phase 44's attempts hit it."*

## Verdict: PASS

Both PASS conditions hold: 5/5 in the repeat check (`FLAKE-REPEAT-GREEN-RUNS: 5`,
`FLAKE-REPEAT-TARGETNAME-FAILURES: 0`) AND `GATE-TARGETNAME-FAILURES: 0` in the larger, both-legs,
full-scale sample. The gate does not contradict the plan-level measurement; it corroborates it on a leg
(3.3.8) the repeat check never exercised.

Honest scope: five repeat runs plus one two-leg gate cannot prove a non-deterministic failure impossible.
They establish exactly what SC1 asks for, against a flake that previously fired in every comparable
full-scale run this project has recorded, and they are consistent with the named root cause having been
removed rather than merely made less likely.

---

## SC2 — JUnit5 parallel execution for the three safe modules

**ROADMAP criterion (verbatim):**

> 2. JUnit5 parallel execution is enabled for `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`
>    with `kettle-gradle-plugin` and `kettle-testkit`/`kettle-compiler-plugin` confirmed still sequential
>    (real `build.gradle.kts` config), a real measured wall-clock reduction for the parallelized modules,
>    and zero new flakes across a real N-run repeat-execution check.

### Before

Sequential execution everywhere: the three target modules carried a bare
`tasks.test { useJUnitPlatform() }` with no parallelism properties. The measured sequential baseline is
`evidence/45-02-parallel-baseline.txt`.

### After

Commit `baaa7fd8` added the identical four-line block to exactly three `build.gradle.kts` files
(`kettle-model`, `kettle-mapper`, `kettle-metadata-frontend`), quoted from
`evidence/45-02-parallel-measurement.txt`:

```
systemProperty("junit.jupiter.execution.parallel.enabled", "true")
systemProperty("junit.jupiter.execution.parallel.mode.default", "same_thread")
systemProperty("junit.jupiter.execution.parallel.mode.classes.default", "concurrent")
systemProperty("junit.jupiter.execution.parallel.config.strategy", "dynamic")
```

A method-level escalation (`mode.default=concurrent`) was tried, measured slower still, and reverted; see
that file's `## Escalation attempt`.

### Measured

SC2 has four conjunct clauses. Each is addressed separately, and the weakest sets the verdict.

**Clause 1 — enabled for the three modules. MET.** From `evidence/45-02-parallel-measurement.txt`:

```
MODULES-CHANGED: 3
```

```
$ git diff --name-only "$BASE" HEAD -- '*.gradle.kts'
kettle-mapper/build.gradle.kts
kettle-metadata-frontend/build.gradle.kts
kettle-model/build.gradle.kts
```

**Clause 2 — the other three confirmed still sequential. MET.** Same file:

```
$ grep -n 'junit.jupiter.execution.parallel.enabled' kettle-gradle-plugin/build.gradle.kts
301:    systemProperty("junit.jupiter.execution.parallel.enabled", "false")
```

```
$ git grep -n 'junit.jupiter.execution.parallel' -- kettle-testkit/build.gradle.kts \
      kettle-compiler-plugin/build.gradle.kts || echo "EXCLUDED-MODULES-HAVE-NO-PARALLEL-CONFIG: yes"
EXCLUDED-MODULES-HAVE-NO-PARALLEL-CONFIG: yes
```

That line 301 survived plan 45-03's permitted edits to the same file — re-checked here rather than assumed
(`evidence/45-04-blanket-gate.txt`, `## PRE-FLIGHT`):

```
$ git diff 02c12472~1 HEAD -- kettle-gradle-plugin/build.gradle.kts | grep -c 'junit.jupiter.execution.parallel'
0
```

This clause is additionally corroborated at full gate scale, from `evidence/45-04-blanket-gate.txt`'s
harvest of the real gate XML: `kettle-mapper`'s classes start in the SAME millisecond
(`2026-09-22T08:45:43.769Z` for `AppliedGenericMappingTest`, `ConstructorDefaultMappingTest`,
`ContextParameterMappingTest` and `DataClassMappingTest` alike), while `kettle-gradle-plugin`'s classes run
strictly end-to-start (`ArrowTransformAcceptanceTest` at 08:45:54.126 for 220.486 s, then
`ConsumerTransformAcceptanceTest` at 08:49:34.648 for 59.435 s, then `ConsumerTransformCachingTest` at
08:50:34.095) — non-overlapping, exactly as its `"false"` line requires.

**Clause 3 — a real measured wall-clock reduction for the parallelized modules. NOT MET.** From
`evidence/45-02-parallel-measurement.txt` (`## Machine-readable`):

```
BASELINE-TESTTASK-SECONDS-MEDIAN: 7.876
PARALLEL-TESTTASK-SECONDS-MEDIAN: 8.310
PARALLEL-SPEEDUP-RATIO: 0.95
```

The load-bearing number is the Test tasks' OWN duration from Gradle's profile report, not an aggregate
wall clock. 0.95 is a ~5% SLOWDOWN. That file states it plainly and shows it is not a single-run artifact:
*"the FASTEST of the three AFTER runs (8.153 s) is still slower than the MEDIAN of the three BEFORE runs
(7.876 s)"*.

The secondary aggregate wall clock, quoted for completeness, points the other way:

```
BASELINE-WALLCLOCK-SECONDS-MEDIAN: 11.00
PARALLEL-WALLCLOCK-SECONDS-MEDIAN: 9.74
PARALLEL-WALLCLOCK-SPEEDUP-RATIO: 1.13
```

**That 1.13 is explicitly NOT used to rescue this clause, and a ~1.00 aggregate wall-clock ratio would not
be evidence against SC2 either.** The `--rerun-tasks` aggregate is dominated by upstream compile/jar/
fixture work (eight `kettle-testkit` fixture compile+jar pairs plus five `compileKotlin`/`compileTestKotlin`
tasks per invocation), which is why the plan made the Test tasks' own durations primary. Trusting the
aggregate here would have manufactured a false PASS.

**Clause 4 — zero new flakes across a real N-run repeat check. MET.** Same file:

```
PARALLEL-REPEAT-N: 5
PARALLEL-REPEAT-GREEN-RUNS: 5
PARALLEL-NEW-FLAKES: 0
```

No test class needed an `@Execution(ExecutionMode.SAME_THREAD)` opt-out. Corroborated at gate scale by
`evidence/45-04-blanket-gate.txt`: 268 classes / 1800 tests / 0 failures / 0 errors on BOTH legs, with the
three parallelized modules' counts (7/139, 23/254, 15/88) identical to the 41-05 sequential baseline.

## Verdict: PARTIAL

Three of four clauses are MET and one is NOT: there is no measured reduction — the primary measurement is
0.95, a slowdown. Parallelism is provably enabled, provably scoped to exactly the right three modules,
provably engaging (same-millisecond class starts in the real gate XML), provably leaving the three excluded
modules sequential, and provably flake-free over five repeat runs plus a full both-legs gate. But SC2's
"real measured wall-clock reduction for the parallelized modules" is not demonstrated.

The mechanical reading, offered as interpretation rather than measurement (from
`evidence/45-02-parallel-measurement.txt`): under 2.7 s of actual in-JVM test execution across all 45
classes and 481 tests, against test tasks of 2.0-3.1 s each dominated by fork and discovery — too little
work to profit from a thread pool.

---

## SC3 — `--configuration-cache` runs with zero unresolved problems

**ROADMAP criterion (verbatim):**

> 3. `--configuration-cache` runs successfully for the project's real Gradle invocations, including its
>    custom purity-check tasks and `jvmArgumentProviders`/`systemProperty` blocks, with a real
>    configuration-cache report showing zero unresolved "not compatible" problems.

### Before

`evidence/45-03-cc-problems.txt` enumerated what Gradle's own report named before anything was changed:

```
CC-PROBLEMS-BEFORE: 18
```

### After

Commit `affb4277` fixed all 18, each answering a numbered entry in that report — no speculative change.
Then commit `df94d7b6` (this plan) reverted the repo-wide opt-in those fixes had enabled.

**The opt-in mode is FLAG-ONLY, and this document must not assert otherwise.** Plan 45-03 recorded, in
`evidence/45-03-cc-optin.txt`:

```
CC-OPTIN-MODE: persistent
CC-RESIDUAL-PROBLEMS-AT-OPTIN: 0
```

That was honest when written, under the evidence then available. This plan changed it. The real current
value, from `evidence/45-04-blanket-gate.txt` (`## Machine-readable`):

```
GATE-CC-OPTIN-MODE: flag-only
```

`gradle.properties` carries NO `org.gradle.configuration-cache` line. The configuration cache is NOT this
repo's default; it is engaged only where `--configuration-cache` is passed explicitly.

### Measured

**What genuinely works, and it is substantial.** From `evidence/45-03-cc-reuse.txt`, over a real
`./gradlew check --configuration-cache --rerun-tasks` on the main checkout in which all 124 actionable
tasks really executed:

```
CC-PROBLEMS-BEFORE: 18
CC-PROBLEMS-AFTER:  0
CC-PURITY-TASKS-EXECUTED: 4 of 4
CC-JVMARGPROVIDER-TASKS-EXECUTED: 2 of 2
```

Gradle's own report for that run, quoted in the same file:

```
"totalProblemCount":0,"uniqueProblemCount":0,"overflownProblemCount":0,
"buildName":"build ':'","requestedTasks":"check","cacheAction":"storing"
```

Its `## Residual problems` section reads, in full: `None.` Both constructs SC3 names by name are covered
and really ran: all four `checkXxxPurity` tasks, and both `jvmArgumentProviders`-carrying test tasks —
including `kettle-gradle-plugin`'s own `systemProperty("junit.jupiter.execution.parallel.enabled", "false")`
block.

**What does not work — measured by this phase's own gate, on both legs.** From
`evidence/45-04-blanket-gate.txt` (`## Machine-readable`):

```
GATE-CC-PROBLEMS-LTS: 1
GATE-CC-PROBLEMS-LATEST: 1
```

The unresolved problem, verbatim, identical on both legs:

```
Configuration cache state could not be cached: field `$kettleConsumerToolFiles` of `Build_gradle$7$5` bean found in field `jvmArgumentProviders` of `org.gradle.process.internal.DefaultJavaForkOptions_Decorated` bean found in field `forkOptions` of task `:kettle-gradle-plugin:test` of type `org.gradle.api.tasks.testing.Test`: error writing value of type 'org.gradle.api.internal.file.collections.DefaultConfigurableFileCollection'
> Could not resolve all files for configuration ':kettle-gradle-plugin:kettleConsumerTool'.
   > Could not resolve all dependencies for configuration ':kettle-gradle-plugin:kettleConsumerTool'.
      > Could not find dev.kettle:kettle-consumer:0.1.0-SNAPSHOT.
```

Gradle's own attribution names the task (`:kettle-gradle-plugin:test`), the field
(`$kettleConsumerToolFiles` inside `jvmArgumentProviders`) and the configuration
(`:kettle-gradle-plugin:kettleConsumerTool`). Both legs died before executing a single task — the gate
produced zero test XML on either leg — because the cache entry is written at the end of the CONFIGURATION
phase.

**Why 45-03's own zero-problem run did not see it**, measured rather than guessed
(`evidence/45-04-blanket-gate.txt`):

```
main checkout   $ ./gradlew check --dry-run   -> BUILD SUCCESSFUL in 5s / Configuration cache entry stored.
fresh worktree  $ ./gradlew check --dry-run   -> 1 problem was found storing the configuration cache. / BUILD FAILED
```

`kettleConsumerTool` resolves `dev.kettle:kettle-consumer` by coordinate from the build-local
`build/kettle-test-repo`, which an in-build publish task fills at EXECUTION time. The main checkout already
had jars there from earlier runs; a gate worktree, a fresh clone and a CI checkout do not. 45-03's
measurement was correct for the checkout it ran on and does not generalise to "the project's real Gradle
invocations".

**Three candidate narrow fixes were measured and all failed**, including Gradle's own documented
CC-friendly argument-provider shape, and a diagnostic that removed the argument provider entirely and still
failed against `DefaultLegacyConfiguration` — the configuration is unserializable however it is referenced
from task state. Full table in `deferred-items.md`.

## Verdict: PARTIAL

Not PASS: the project's own real gate invocation, on both Scala legs, produced a configuration-cache report
with ONE unresolved problem, and `--configuration-cache` at `check` scope cannot complete on a fresh
checkout at all.

Not FAIL: 18 of Gradle's own 18 report-named problems are genuinely fixed and stay fixed; every construct
SC3 names by name (all four custom purity-check tasks, both `jvmArgumentProviders` blocks, the
`systemProperty` blocks) was verified executing under the cache with a real zero-problem report over a full
124-task `check`.

**The single measured gap:** `:kettle-gradle-plugin:test` cannot be stored in the configuration cache on
any checkout whose `build/kettle-test-repo` is not already populated, because its `kettleConsumerTool`
configuration resolves a Maven coordinate that a task in the same build publishes at execution time.

**Regression note, recorded rather than absorbed.** Because Gradle's default problems mode is `fail`, the
persisted opt-in plan 45-03 wrote made `./gradlew check` — no flags — fail in 3 seconds on every fresh
clone, CI checkout and gate worktree. That was a real, total build break introduced inside this phase,
found by this phase's own gate, and fixed inside it by `df94d7b6`. Reverting to flag-only also costs
nothing measurable: per SC4 below, the cache was never reused across consecutive `check` runs anyway, so
the persisted opt-in was carrying full breakage risk for zero measured benefit.

---

## SC4 — a second consecutive build reuses the cached configuration

**ROADMAP criterion (verbatim):**

> 4. A second consecutive `--configuration-cache` build reuses the cached configuration, confirmed by a
>    real "Reusing configuration cache" log line, not just a first-build success.

### Before

Not applicable — no configuration cache existed before plan 45-03.

### After

Plan 45-03 ran the required pair: two consecutive `./gradlew check --configuration-cache` builds on the
same checkout, RUN 1 storing and RUN 2 expected to reuse.

### Measured

From `evidence/45-03-cc-reuse.txt` (`## Machine-readable`):

```
CC-RUN1-BUILD-RESULT: SUCCESSFUL
CC-RUN2-BUILD-RESULT: SUCCESSFUL
CC-RUN2-REUSED-CACHE: no
```

The literal line SC4 requires is absent; the same file records the check and what RUN 2 printed instead,
verbatim:

```
$ grep -n 'Reusing configuration cache\.' 45-03-cc-run2.log
(no output -- zero matches)
```

```
Calculating task graph as configuration cache cannot be reused because file
'build/kettle-test-repo/dev/kettle/kettle-consumer/0.1.0-SNAPSHOT/maven-metadata.xml' has changed.
```

Both runs exited `BUILD SUCCESSFUL`, which SC4 explicitly does not accept as evidence. The cause was
isolated by four controlled experiments rather than inferred: every `check` republishes
`dev.kettle:kettle-consumer` as a unique timestamped snapshot, rewriting the `maven-metadata.xml` the
stored entry had fingerprinted, so each run invalidates the next.

## Verdict: FAIL

`CC-RUN2-REUSED-CACHE: no`. The second consecutive build did not print `Reusing configuration cache.`; it
printed `Calculating task graph as configuration cache cannot be reused because file ... has changed.`

This is a real property of the build's publish/consume wiring, not a configuration-cache incompatibility —
the problem count in that run is zero, and invocations that do not republish what they resolve (`help`,
`printResolvedVersions`, `check --dry-run`, the four purity tasks) reuse their entries normally.

---

## Frozen boundary

Computed from git, not asserted. The plan's own suggested anchor command over-reaches: its `--grep='docs(45)'`
term resolves to `02c12472 docs(45): smart discuss context`, and Phase 43's closing commits landed AFTER
that point, so a plain `git diff 02c12472~1 HEAD` wrongly attributes `docs/FEATURE_PARITY.md` and three
Phase 43 planning files to Phase 45. Both results are reported; the attributed one is authoritative.

The union of files touched by the 24 commits in `02c12472~1..HEAD` whose subject actually matches
`(45)`/`(45-0N)`, excluding `.planning/`:

```
build.gradle.kts
gradle.properties
kettle-compiler-plugin/build.gradle.kts
kettle-consumer-support/build.gradle.kts
kettle-consumer/build.gradle.kts
kettle-gradle-plugin/build.gradle.kts
kettle-mapper/build.gradle.kts
kettle-metadata-frontend/build.gradle.kts
kettle-model/build.gradle.kts
kettle-tasty-emitter/build.gradle.kts
kettle-testkit/build.gradle.kts
kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt
kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TargetNameSpikeTest.kt
```

14 files, attributed per commit:

| Commit | Plan | Files |
|--------|------|-------|
| `52d5dc81` | 45-01 | the three `kettle-testkit/src/test` sources — the certain set |
| `baaa7fd8` | 45-02 | `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend` build files — the certain set |
| `affb4277` | 45-03 | root `build.gradle.kts`, `gradle.properties`, and seven module build files |
| `df94d7b6` | 45-04 | `gradle.properties` |

Everything in the certain set is present and nothing else from 45-01/45-02 appears.

**`gradle.properties` — present, for BOTH of the reasons the plan anticipated, in sequence.** 45-03 added
the persistent opt-in; 45-04 removed it. Its NET diff across the whole phase is comment-only:

```
$ git diff 02c12472~1 HEAD -- gradle.properties
+# SPEED-05: Gradle's configuration cache is deliberately NOT enabled by default here. [...]
```

No functional setting was added or removed by Phase 45. `GATE-CC-OPTIN-MODE: flag-only` is why.

**The 45-03 build files — inside the permitted set, and the four beyond the plan's enumerated list are each
justified by a named report entry.** The plan listed root `build.gradle.kts`, `kettle-testkit`,
`kettle-model`, `kettle-metadata-frontend` and `kettle-gradle-plugin` as report-conditional. 45-03 also
touched `kettle-compiler-plugin`, `kettle-consumer`, `kettle-consumer-support` and `kettle-tasty-emitter`.
Each maps to a numbered entry in Gradle's own report via `evidence/45-03-cc-optin.txt`'s fix table —
entry 1 (`:kettle-compiler-plugin:test`), entries 10 and 11 (`:kettle-consumer:checkConsumerPurity`,
`:kettle-consumer:test`), entry 12 (`:kettle-consumer-support:checkConsumerSupportPurity`) and entry 3
(`:kettle-tasty-emitter:test`). All 18 report entries map to a file; no file was changed without one.
This is not a boundary violation: the plan's own wording made the 45-03 set "conditional on what Gradle's
own configuration-cache report actually named", and every one is named.

**`kettle-gradle-plugin/build.gradle.kts` appears, and the one line that was never permitted to move did
not move:**

```
$ grep -n 'systemProperty("junit.jupiter.execution.parallel.enabled", "false")' kettle-gradle-plugin/build.gradle.kts
301:    systemProperty("junit.jupiter.execution.parallel.enabled", "false")

$ git diff 02c12472~1 HEAD -- kettle-gradle-plugin/build.gradle.kts | grep -c 'junit.jupiter.execution.parallel'
0
```

Byte-identical across the whole phase, at the same line number. 45-02's SC2 exclusion proof survived
45-03's permitted edits to the same file (report entries 13-17, all `:kettle-gradle-plugin:test`).

**Production source changed: ZERO files.**

```
$ git diff --name-only 02c12472~1 HEAD -- 'kettle-*/src/main'
(no output)
$ ... | wc -l
0
```

Phase 45 changed no `kettle-*/src/main` file anywhere. The only Kotlin sources it touched are three files
under `kettle-testkit/src/test`.

---

## New findings

Three, none of which was predicted by `45-RESEARCH.md` or any plan.

**Finding 1 — `:kettle-gradle-plugin:test` is structurally incompatible with the configuration cache on a
fresh checkout, and the incompatibility is invisible on a warm one.** This is the finding that changed
SC3's verdict and forced a code change in the closing plan. Gradle writes the cache entry at the end of the
configuration phase and must resolve every file collection reachable from task state; `kettleConsumerTool`
resolves `dev.kettle:kettle-consumer` by coordinate from `build/kettle-test-repo`, which
`:kettle-consumer:publishAllPublicationsToKettleTestRepoRepository` fills at execution time. On the main
checkout the artifact was already there from earlier runs, so 45-03's verification passed honestly and
missed it; on both gate worktrees it is absent and the build dies in seconds. Three candidate fixes were
measured and all failed, including the diagnostic that removed the argument provider entirely. Recorded in
`deferred-items.md` with a ranked follow-up.

**Finding 2 — a persisted `org.gradle.configuration-cache=true` is a build-breaking default in this repo.**
Gradle's default problems mode is `fail`, so between commits `affb4277` and `df94d7b6` the project's own
gate command, with no flags, failed in 3 seconds on any checkout with an empty `build/`. Reverting to
flag-only costs nothing measurable, because SC4 shows the cache was never reused across consecutive `check`
runs anyway: the persisted opt-in was carrying total breakage risk for zero measured benefit.

**Finding 3 — SC3's blocker and SC4's blocker are the same wiring, seen from two ends.** 45-03 isolated the
reuse half (the republished snapshot's `maven-metadata.xml` invalidates the entry) without being able to
see the store half (the artifact is absent when the entry is first written). Both are the same
resolve-a-coordinate-your-own-build-publishes cycle. A follow-up that removes that cycle would likely close
SC3 and SC4 together; one that only makes store-time resolution non-fatal would close SC3 alone.

**Not a finding, but worth stating so it is not mistaken for one:** class-level parallelism measuring 0.95
is not a defect, and SC2's shortfall is a workload-size result, not a misconfiguration. The mechanism
demonstrably engages — same-millisecond class starts in the real gate XML.

---

## Carried-forward risks

Phase 44's two classified non-Kettle failure modes, and their status after this phase's own full-scale gate:

| Risk (from `44-GATE-EVIDENCE.md`) | Status after Phase 45's gate |
|---|---|
| External `HTTP 429 Too Many Requests` from `repo.maven.apache.org`/`plugins.gradle.org` against `kettle-gradle-plugin`'s sbt/mill/scala-cli fixture probes — Phase 44 measured 68-118 occurrences per leg per attempt, across two independent attempts | **NOT OBSERVED.** `grep -ci 429` returns 0 on both legs' logs (`evidence/45-04-blanket-gate.txt`). Unchanged as a latent risk — nothing in Phase 45 addressed it, and its trigger is external rate-limiting under doubled concurrent network load. Its absence here is one clean sample, not a fix. |
| The `ConsumerTransformCachingTest` GradleRunner-teardown race under two-legs-concurrent load | **NOT OBSERVED.** The class ran and passed on both legs (`tests="4" failures="0" errors="0"`, 515.517 s on the latest leg). Same caveat: one clean sample of a load-dependent race, not a fix. |

Both remain carried forward, unchanged in nature. Phase 45's gate is the first `OVERALL: PASS` the
blanket-gate script has produced, which is real evidence that neither risk is deterministic — but neither
was acted on, so neither is retired.

New risk introduced by this phase and NOT retired: the configuration cache cannot be used with `check` on a
fresh checkout (Finding 1). It is now opt-in per invocation, so it breaks nothing by default.

---

## Bookkeeping call

Per requirement ID, gated on the verdicts above.

**SPEED-03 — gates on SC1. TICK.**
SC1's verdict is `PASS`. The requirement's wording ("the flake is fixed at its root cause — lazy-singleton
reader scoped per test class, not per JVM") matches exactly what commit `52d5dc81` did, and the fix is
backed by 5/5 green repeat runs of the precise invocation SC1 names plus `GATE-TARGETNAME-FAILURES: 0`
across a full both-legs gate. Ticked `[x]`/Validated in `REQUIREMENTS.md`.

**SPEED-04 — gates on SC2. NO TICK; stays Pending.**
SC2's verdict is `PARTIAL`. The single measured gap: `PARALLEL-SPEEDUP-RATIO: 0.95` — the primary
measurement is a ~5% slowdown, where SC2 requires "a real measured wall-clock reduction for the
parallelized modules".

This one deserves a plain statement of the tension rather than a quiet resolution. SPEED-04's own literal
wording is about mechanism and scope only ("JUnit5 parallel test execution is enabled for ... with ...
explicitly excluded per their own documented reasons") and that wording IS fully satisfied — which, under
Phase 44's SPEED-01/02 precedent (ticked on mechanism despite SC4 PARTIAL), would argue for a tick.
45-04-PLAN.md nevertheless states without qualification that "SPEED-04 gates on SC2", and instructs that a
requirement whose gate is PARTIAL stays Pending with the gap named. That instruction is followed here. The
measured reality a reader needs is: the configuration is correct, scoped, engaging and flake-free, and it
does not make the suite faster.

**SPEED-05 — gates on SC3 AND SC4. NO TICK; stays Pending.**
SC3 is `PARTIAL` and SC4 is `FAIL`. Its own wording is "Gradle `configuration-cache` is **enabled** and
**verified compatible** with the project's custom purity-check tasks and `jvmArgumentProviders`/
`systemProperty` blocks". Both halves fall short, and the first now falls short by deliberate choice:

- *enabled* — no. `GATE-CC-OPTIN-MODE: flag-only`; `gradle.properties` carries no opt-in, because a
  persisted one breaks `./gradlew check` on every fresh checkout.
- *verified compatible* — partially. Every construct the requirement names by name was verified compatible
  with a real zero-problem report over a full 124-task `check`, but `:kettle-gradle-plugin:test` is not
  compatible on a fresh checkout, and the second consecutive build never reuses the entry.

The single measured gap: `GATE-CC-PROBLEMS-LTS: 1` / `GATE-CC-PROBLEMS-LATEST: 1` on the project's own real
gate, plus `CC-RUN2-REUSED-CACHE: no`. Both trace to one cause (Finding 3), tracked in `deferred-items.md`.

Summary: 1 of 3 requirements ticked. `[x]` count moves by exactly 1. SPEED-06 is Phase 46's and stays
untouched.
