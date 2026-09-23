# Phase 48 Gate Evidence — Configuration-Cache Full-Gate Fix (SPEED-05)

**Measured:** 2026-09-22 / 2026-09-23 (plans 48-01 through 48-03) · **Requirement:** SPEED-05 · **Tools:**
Gradle 9.6.1, Java 21 (OpenJDK 21.0.10, Homebrew), Kotlin 2.4.0, Scala 3 matrix: LTS leg 3.3.8 + latest leg
3.9.0.

This is Phase 48's designated closing-plan gate (48-04), backing all four of `ROADMAP.md`'s "### Phase 48"
success criteria. Every quoted line below comes from a committed file under
`.planning/phases/48-configuration-cache-full-gate-fix-speed-05/evidence/`, named per quote — never a
paraphrase presented as measurement.

All four criteria are met by this phase's own executed measurements.

---

## SC1 — the tool classpath no longer depends on a store-time coordinate resolution

**ROADMAP criterion (verbatim):**

> 1. `kettleConsumerTool`'s classpath is sourced in a way that does not depend on execution-time resolution of a published Maven coordinate from `build/kettle-test-repo` (e.g. a file collection captured at configuration time, or an explicit dependency on the already-built project output) — named and implemented as a real, working fix, not a workaround that masks the symptom.

### Before

Quoted from `48-RESEARCH.md`, §"The baseline failure (17 s cold, 3 s warm)", and re-cited verbatim in
`evidence/48-01-fresh-tree-cc.txt`'s own `## Before` section:

```
$ ./gradlew check --configuration-cache --dry-run
Configuration cache state could not be cached: field `$kettleConsumerToolFiles` of `Build_gradle$7$5` bean
found in field `jvmArgumentProviders` of `org.gradle.process.internal.DefaultJavaForkOptions_Decorated` bean
found in field `forkOptions` of task `:kettle-gradle-plugin:test` of type `org.gradle.api.tasks.testing.Test`:
error writing value of type 'org.gradle.api.internal.file.collections.DefaultConfigurableFileCollection'
> Could not resolve all files for configuration ':kettle-gradle-plugin:kettleConsumerTool'.
   > Could not find dev.kettle:kettle-consumer:0.1.0-SNAPSHOT.
BUILD FAILED in 3s
Configuration cache entry discarded due to serialization error.
```

### On SC1's wording

SC1 offers two named example routes, in parenthesis: "a file collection captured at configuration time, or
an explicit dependency on the already-built project output." The fix this phase implemented — fix (C),
deleting `kettleConsumerTool` and resolving `dev.kettle:kettle-consumer` lazily inside
`SbtToolClasspathIsolationProbeTest` via a `ConsumerToolClasspathResolver` (GradleRunner-backed,
test-execution-time) — **does not take either of SC1's two named example routes**. It takes neither: it is
not a file collection captured at configuration time (there is no configuration-time capture of this
coordinate left in the build at all), and it is not an explicit dependency on the already-built project
output (the resolver still resolves a Maven coordinate, just later).

The fix nonetheless **satisfies SC1's underlying intent**: after this phase, no execution-time-only
Maven-coordinate resolution is captured in any cached task state anywhere in the build — which is the
property SC1 exists to secure. `kettleConsumerTool` is not re-plumbed into a safer shape; it is removed, and
the same coordinate resolution moves to a place (a throwaway nested Gradle build, invoked from a JUnit test
method) that is never reachable from `:kettle-gradle-plugin:test`'s own configuration-cache-serialized
state. The substantive proof is the measured store + reuse transcripts below, not the phrasing.

The option that **would** have matched SC1's second named example verbatim is fix (D),
`add("kettleConsumerTool", project(":kettle-consumer"))` — an explicit dependency on the already-built
project output, one line. `48-RESEARCH.md` measured fix (D) working end to end (CC stores on a fresh
checkout, CC is reused on the next run, an identical resolved 15-jar artifact set). It was not taken; see
`## Rejected alternatives` below for why.

### Measured

From `evidence/48-01-tool-classpath-resolver.txt` (`## Machine-readable`):

```
BUILDFILE-KETTLECONSUMERTOOL-OCCURRENCES: 0
BUILDFILE-PROJECT-REPOSITORIES-BLOCKS: 0
RESOLVER-JAR-COUNT: 15
RESOLVER-HAS-ASM: yes
RESOLVER-HAS-KOTLIN-METADATA: yes
RESOLVER-TEST-TESTS: 4
RESOLVER-TEST-SKIPPED: 0
```

Same file, test totals table: 4 tests, 0 failures, 0 errors, 0 skipped — the first real coverage of the
previously never-exercised sbt fallback route.

From `evidence/48-01-fresh-tree-cc.txt` (`## Machine-readable`), on a pristine `git archive HEAD` copy whose
`build/` did not exist at all:

```
FRESHTREE-RUN1-STORED: yes
FRESHTREE-RUN2-REUSED: yes
FRESHTREE-RUN3-REUSED-AFTER-PUBLISH: yes
```

The third value matters because it closes the exact failure Phase 45's own deferred item 2 recorded as
impossible: a **real** `:kettle-consumer:publishAllPublicationsToKettleTestRepoRepository` run (not
`--dry-run`) rewrote `maven-metadata.xml` (md5 `0a101c05fa42cd0c16044ba434ff824f` →
`94b6d524e602d9ac9564bd7ef0f19198`) and produced a new timestamped snapshot jar
(`kettle-consumer-0.1.0-20260922.165900-2.jar`), and the following `check --configuration-cache --dry-run`
still printed `Reusing configuration cache.` — nothing in the `check` task graph reads that file any more.

## Verdict: PASS

`BUILDFILE-KETTLECONSUMERTOOL-OCCURRENCES: 0` (the root cause is removed, not re-wrapped),
`RESOLVER-HAS-ASM`/`RESOLVER-HAS-KOTLIN-METADATA` both `yes` (the resolved closure carries the jars FC-1.2
cares about), `RESOLVER-TEST-FAILURES`/`RESOLVER-TEST-ERRORS`/`RESOLVER-TEST-SKIPPED` all `0` (the new
fallback-route test genuinely ran and passed), and `FRESHTREE-RUN1-STORED`/`FRESHTREE-RUN2-REUSED` both
`yes` (a pristine tree stores and then reuses an entry that used to die in 3 s). Not a workaround: the
construct that masked resolution (`kettleConsumerTool`) is gone from the build, and the one measured
workaround shape (`artifactView { lenient(true) }`, silently 0 files) was explicitly not taken — see
`## Rejected alternatives`.

---

## SC2 — zero configuration-cache problems under forced execution, whole project

**ROADMAP criterion (verbatim):**

> 2. A real, forced-execution `check --configuration-cache --rerun-tasks` run across the full project (not just `:kettle-gradle-plugin`) reports zero configuration-cache problems.

### Before

Quoted from `45-GATE-EVIDENCE.md`'s `## Machine-readable` block (lines 306-307) — the project's own real
both-legs blanket-gate run under Phase 45:

```
GATE-CC-PROBLEMS-LTS: 1
GATE-CC-PROBLEMS-LATEST: 1
```

### Measured

This is the fresh-tree × forced-execution combination `48-RESEARCH.md`'s Open Question 2 named as never
having been run: plan 45-03's forced-execution run was on a **warm** checkout (`build/kettle-test-repo`
already populated), and plan 48-01's fresh-tree proof was `--dry-run`, which by construction cannot surface
an execution-time problem. Plan 48-02 ran on a **fresh git worktree** (`0` jars in `build/` at start) with
`--rerun-tasks` and **no task filter, no module scoping** — the full project, as SC2 demands.

From `evidence/48-02-forced-execution-check.txt` (`## Machine-readable`):

```
SC2-TREE: fresh-worktree
SC2-EXIT: 0
SC2-CC-PROBLEMS: 0
SC2-CC-ENTRY-STORED: yes
SC2-ACTIONABLE-TASKS: 124
SC2-TASKS-EXECUTED: 124
SC2-TESTS: 1808
SC2-TEST-FAILURES: 0
SC2-WALL-CLOCK-SECONDS: 2666
```

`SC2-ACTIONABLE-TASKS` equals `SC2-TASKS-EXECUTED` — every task in the real `check` graph actually ran
(`--rerun-tasks` defeats `org.gradle.caching=true`, which is on repo-wide and would otherwise have served
tasks `FROM-CACHE`), so an execution-time configuration-cache problem had nowhere to hide. 1808 tests across
270 classes ran with 0 failures and 0 errors, read from the worktree's own JUnit XML — the suite really ran
rather than the build configuring and stopping.

## Verdict: PASS

`SC2-CC-PROBLEMS: 0` and `SC2-EXIT: 0` (evidence/48-02-forced-execution-check.txt), with
`SC2-CC-ENTRY-STORED: yes` — the same-file invocation reports zero configuration-cache problems across the
full project under forced execution, exactly the criterion's own wording.

---

## SC3 — the persistent opt-in survives a real both-legs gate

**ROADMAP criterion (verbatim):**

> 3. `org.gradle.configuration-cache=true` is persisted in `gradle.properties` and survives a **real, both-legs full blanket-gate run** (`scripts/blanket-gate.sh` with `--configuration-cache` in `KETTLE_GATE_GRADLE_ARGS`) with `OVERALL: PASS` on both legs — the exact invocation that failed during Phase 45's own attempt.

### Before

Quoted from `45-GATE-EVIDENCE.md`'s `## Machine-readable` block (line 271):

```
GATE-CC-OPTIN-MODE: flag-only
```

Phase 45 reverted the repo-wide persistent opt-in to flag-only after finding it broke `./gradlew check`
outright on every fresh checkout, CI checkout and gate worktree — the store-time resolution failure SC1
above fixes at its root.

### On SC3's "persisted in `gradle.properties`" clause

The clause is not nominal here. `evidence/48-02-persistent-optin.txt`'s `## Machine-readable` block records
the durability half directly — a **no-flag** fresh-checkout run, seeded so the claim is checkable rather
than vacuous (Gradle never echoes its own command line, so "no `--configuration-cache` appears in the log"
is otherwise vacuously true regardless of what was passed):

```
OPTIN-MODE: persistent
OPTIN-NOFLAG-STORED: yes
OPTIN-NOFLAG-FLAG-PASSED: no
```

`OPTIN-NOFLAG-FLAG-PASSED: no` means the store succeeded from the persisted `gradle.properties` value alone,
on a fresh `git worktree add --detach … HEAD`, with the literal invocation `./gradlew check --dry-run
--console=plain` — no `--configuration-cache` anywhere in the seeded log. This is what makes the opt-in
durable rather than a command-line-only convenience.

### Measured

From `evidence/48-03-blanket-gate.txt` (`## Machine-readable`) — the exact invocation Phase 45's attempt ran
and failed on both legs, `scripts/blanket-gate.sh` with `--configuration-cache` in
`KETTLE_GATE_GRADLE_ARGS`, re-run against a HEAD whose `org.gradle.configuration-cache=true` is already
persistent (not passed only as a flag):

```
GATE-OVERALL: PASS
GATE-LEG-LTS-VERDICT: PASS
GATE-LEG-LATEST-VERDICT: PASS
GATE-CC-OPTIN-MODE: persistent
GATE-ARGS: check --rerun-tasks --configuration-cache --max-workers=5
GATE-CC-PROBLEMS-LTS: 0
GATE-CC-PROBLEMS-LATEST: 0
GATE-WALL-CLOCK-SECONDS: 3474
```

Both legs stored a real entry with zero problems and zero discards (`Configuration cache entry stored.`),
`124 actionable tasks: 124 executed` on both, and 1808 tests / 0 failures / 0 errors per leg — this is the
same `OVERALL: PASS` gate summary, not a partial or module-scoped run.

## Verdict: PASS

`GATE-OVERALL: PASS` with both `GATE-LEG-*-VERDICT` `PASS`, `GATE-CC-OPTIN-MODE: persistent` (not
`flag-only`), and both `GATE-CC-PROBLEMS-*` `0`. `OPTIN-MODE: persistent` and `OPTIN-NOFLAG-STORED: yes`
(evidence/48-02-persistent-optin.txt) independently confirm the `gradle.properties` persistence survives a
fresh checkout with no flag passed — the exact invocation that failed during Phase 45's own attempt now
passes on both legs under the persisted opt-in.

---

## SC4 — a second consecutive invocation genuinely reuses the entry

**ROADMAP criterion (verbatim):**

> 4. A second consecutive real invocation of the same gate genuinely reuses the configuration cache (`Reusing configuration cache.` in the log, not a rejected-and-rebuilt entry) — closing SC4's own unresolved FAIL from Phase 45.

### Before

Quoted from `45-GATE-EVIDENCE.md`'s `## Machine-readable` block (line 391):

```
CC-RUN2-REUSED-CACHE: no
```

Phase 45's second consecutive build did not print `Reusing configuration cache.` — the entry was rebuilt
rather than reused, and SC4 was left an unresolved FAIL.

### Why the measurement has this shape

Gradle stores its configuration-cache entry **project-locally**, under
`<projectDir>/.gradle/configuration-cache`. `scripts/blanket-gate.sh:154-163` (`setup_worktree`) runs
`git worktree remove --force` + `rm -rf` + `git worktree prune` + `git worktree add` on **every** invocation,
so a second plain run of the gate begins in a brand-new, empty directory with no entry in it and necessarily
prints `Calculating task graph as no cached configuration is available` — a harness artifact, not a property
of the fix. This is exactly `48-RESEARCH.md`'s §Common Pitfalls, Pitfall 3 ("SC4's literal invocation cannot
show reuse unless the worktree is kept"). Plan 48-03 therefore did **not** re-invoke
`scripts/blanket-gate.sh` a second time; it ran the gate once with `KETTLE_GATE_KEEP_WORKTREES=1` (SC3
above), then replayed the gate's own per-leg command — read from `summary.txt`'s `args=` line, not
recomputed — inside the two kept worktrees, with their own persisted `GRADLE_USER_HOME`s, both legs
concurrent.

### Measured

From `evidence/48-03-cc-reuse.txt` (`## Machine-readable`):

```
REUSE-METHOD: kept-worktree-second-invocation
REUSE-ARGS-IDENTICAL: yes
CC-RUN2-REUSED-CACHE-LTS: yes
CC-RUN2-REUSED-CACHE-LATEST: yes
CC-RUN2-NOCACHE-MESSAGES-LTS: 0
CC-RUN2-NOCACHE-MESSAGES-LATEST: 0
CC-RUN2-EXECUTED-LTS: 124
CC-RUN2-EXECUTED-LATEST: 124
CC-RUN2-WALL-CLOCK-SECONDS: 3142
```

Both legs opened their second-invocation log with `Reusing configuration cache.` and closed with
`Configuration cache entry reused.`, `BUILD SUCCESSFUL` (51m 29s / 52m 21s), `124 actionable tasks: 124
executed`, exit 0 — a completed run, not a first-line grep. One replay attempt (3848 s) was discarded for an
unrelated, previously-diagnosed `@TempDir` teardown race in `ConsumerTransformCachingTest`
(`evidence/48-03-cc-reuse.txt`, `## Discarded runs`); that attempt's own configuration-cache behaviour was
already exactly what SC4 asks for (`Reusing configuration cache.` on both legs, zero miss/discard/problem
messages) — only the unrelated teardown race cost it `BUILD SUCCESSFUL`, so it is recorded as a retry, not a
finding.

## Verdict: PASS

Both `CC-RUN2-REUSED-CACHE-*` are `yes` and both `CC-RUN2-NOCACHE-MESSAGES-*` are `0`
(evidence/48-03-cc-reuse.txt) — a real, completed, byte-identical second invocation reused the stored entry
on both legs. This is a real reuse, not a rejected-and-rebuilt entry: zero discarded entries, zero storing
problems, and `REUSE-ARGS-IDENTICAL: yes` confirms the second invocation was byte-identical to the first,
not a weaker or differently-scoped command that would trivially avoid invalidation.

---

## Rejected alternatives

| Alternative | Measured outcome | Why not taken |
|---|---|---|
| `project(":kettle-consumer")` (fix D) | **Measured working** — stores on a fresh checkout, reuses on the next run, resolves a byte-for-byte identical 15-jar artifact set | Rejected on 48-CONTEXT.md's own constraint (quoted below), not on effectiveness |
| `artifactView { lenient(true) }` | Entry stores; classpath is **0 files** at execution time even though the publish tasks ran first | The "workaround that masks the symptom" SC1 forbids — a silent wrong answer, not a fix |
| `notCompatibleWithConfigurationCache(reason)` | Build green, but `2 problems were found storing the configuration cache` and the entry is discarded on every one of 4 consecutive runs | Fails SC2 (`reports zero configuration-cache problems`) verbatim, and makes SC4 (`Reusing configuration cache.`) structurally impossible — the entry is never stored |
| The five `Configuration`-wrapping shapes (Phase 45's A/B/C, a `resolvedArtifacts`-`Provider`, and the lenient view) | All measured failing, each with a distinct error class | The object graph was never the problem; store-time resolution was — no amount of reshaping the `Configuration` reference changes when Gradle resolves it |
| A `ValueSource` over a `build/kettle-test-repo` glob | Would run at execution time and still serialize into a CC entry, but returns only the 9 published `dev.kettle` jars | Misses `asm`, `kotlin-metadata-jvm`, `kotlin-stdlib`, `asm-tree`, `annotations` and the Scala jars — exactly what FC-1.2 checks for |

**Fix (D) was measured working, not tried-and-failed.** `48-RESEARCH.md` measured
`add("kettleConsumerTool", project(":kettle-consumer"))` storing on a fresh checkout, reusing on the next
run, and resolving an identical 15-jar closure to today's coordinate-based route. It is rejected anyway, on
48-CONTEXT.md's own stated constraint, quoted verbatim:

> Must preserve `SbtToolClasspathIsolationProbeTest`'s isolation guarantee (FC-1.2) — the fix must not accidentally turn `kettleConsumerTool` into a project dependency that would leak Kettle's own build classpath into the isolated classpath-resolution test this configuration exists to support.

`48-RESEARCH.md` separately measured that this leak does not in fact materialise for fix (D) — but the plan
chose not to take a project-dependency route CONTEXT explicitly named as a risk to avoid, even a measured-safe
one, when fix (C) achieves the same result without ever creating that shape at all.

---

## Scope

The git-computed scope of the phase, over Phase 48's own commits only (attribution-filtered, never a bare
range diff — Phase 47 committed inside this same sha range):

```bash
cd /Users/bartlomiejkozak/IdeaProjects/kettle
B=d6ae7b49
git log -E --grep='\((48|48-0[0-9])\)' --stat --format='%h %s' "$B"..HEAD
git log -E --grep='\((48|48-0[0-9])\)' --name-only --format= "$B"..HEAD \
  | grep -v '^\.planning/' | sort -u
```

Non-planning files THIS phase changed, computed with that filter:

```
gradle.properties
kettle-gradle-plugin/build.gradle.kts
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ConsumerToolClasspathResolver.kt
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ConsumerToolClasspathResolverTest.kt
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtToolClasspathIsolationProbeTest.kt
```

Nothing else changed. `gradle.properties` carries the persistent opt-in (SC3);
`kettle-gradle-plugin/build.gradle.kts` carries fix (C)'s deletions (SC1); the four
`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/*.kt` files are the new
`ConsumerToolClasspathResolver`/`ConsumerToolClasspathResolverTest` plus the two files that wire the
resolver into `SbtToolClasspathIsolationProbeTest`'s fallback branch and drop the now-unused
`ExternalLauncher.consumerToolClasspath()`. All other files this phase touched are under `.planning/`
(plans, summaries, evidence, this document) and are excluded from the count by the `grep -v '^\.planning/'`
filter above, as with every prior gate-evidence document in this project.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s SPEED-05 entry, quoted verbatim (its requirement sentence, before this phase's
edit):

> **SPEED-05**: Gradle `configuration-cache` is enabled and verified compatible with the project's custom
> purity-check tasks and `jvmArgumentProviders`/`systemProperty` blocks

Its three named Pending numbers, set against this phase's measured replacements:

| Pending (from 45-GATE-EVIDENCE.md) | This phase's measured replacement | Source |
|---|---|---|
| `GATE-CC-OPTIN-MODE: flag-only` | `GATE-CC-OPTIN-MODE: persistent` | evidence/48-03-blanket-gate.txt, evidence/48-02-persistent-optin.txt (`OPTIN-MODE: persistent`) |
| `GATE-CC-PROBLEMS-LTS: 1` / `GATE-CC-PROBLEMS-LATEST: 1` | `GATE-CC-PROBLEMS-LTS: 0` / `GATE-CC-PROBLEMS-LATEST: 0` | evidence/48-03-blanket-gate.txt |
| `CC-RUN2-REUSED-CACHE: no` | `CC-RUN2-REUSED-CACHE-LTS: yes` / `CC-RUN2-REUSED-CACHE-LATEST: yes` | evidence/48-03-cc-reuse.txt |

All four `## Verdict:` lines above are `PASS`: SC1 PASS, SC2 PASS, SC3 PASS, SC4 PASS. Each PASS is grounded
in that criterion's own committed `## Machine-readable` values, quoted above, not asserted.

SPEED-05-CALL: tick

The requirement's remaining gap from Phase 45 — a deeper, structural configuration-cache incompatibility in
`:kettle-gradle-plugin:test` that the original 18-problem fix set did not reach — is closed at its root by
fix (C) (SC1), proved zero-problem under forced execution across the whole project (SC2), proved to survive
a real both-legs blanket-gate run under a persisted, durable opt-in (SC3), and proved to genuinely reuse the
stored entry on a real second invocation on both legs (SC4).

---
