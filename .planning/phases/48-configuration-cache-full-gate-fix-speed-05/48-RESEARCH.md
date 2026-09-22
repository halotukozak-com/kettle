# Phase 48: Configuration-Cache Full-Gate Fix (SPEED-05) - Research

**Researched:** 2026-09-22
**Domain:** Gradle 9.6.1 configuration cache; build-local Maven publish/consume cycle; `:kettle-gradle-plugin:test` task state
**Confidence:** HIGH (every load-bearing claim below was measured in this session against a pristine `git archive HEAD` copy of the repo, with Gradle 9.6.1, not inferred from documentation)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

None. CONTEXT.md records no `## Decisions` section — the phase is entirely Claude's discretion.

### Claude's Discretion

> All implementation choices are at Claude's discretion — pure infrastructure phase, matching Phase 44/45/46's
> own treatment. Every ROADMAP success criterion is a technical, mechanically-verifiable outcome (a real fix,
> a real zero-problem forced-execution check, a real persistent both-legs gate PASS, a real cache-reuse proof
> on a second invocation). No user-facing behavior. The exact fix mechanism (configuration-time file
> collection capture, a project dependency instead of a coordinate-based resolution, or another approach) is a
> technical judgment call for research/planning, grounded in what actually works when measured — this phase
> is NOT permitted to conclude "no fix is possible" without exhausting real, concrete candidates first, unlike
> Phase 47's honest-negative-result allowance, because Phase 45's own summary already named a credible fix
> direction (changing how `kettleConsumerTool` sources its classpath) rather than finding an architectural
> dead end the way Phase 46 did for dotc Context reuse.

### Binding constraint from `<code_context>` / Integration Points (quoted verbatim)

> Must preserve `SbtToolClasspathIsolationProbeTest`'s isolation guarantee (FC-1.2) — the fix must not
> accidentally turn `kettleConsumerTool` into a project dependency that would leak Kettle's own build
> classpath into the isolated classpath-resolution test this configuration exists to support.

> No specific requirements — open to standard approaches, grounded in the three already-measured-failing
> candidates above (don't re-try A/B/C as originally shaped; a genuinely different approach is needed).

### Deferred Ideas (OUT OF SCOPE)

> None — discussion stayed within phase scope (infra/gap-closure phase, no discussion held).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description (verbatim, `.planning/REQUIREMENTS.md:58-65`) | Research Support |
|----|-----------------------------------------------------------|------------------|
| SPEED-05 | "Gradle `configuration-cache` is enabled and verified compatible with the project's custom purity-check tasks and `jvmArgumentProviders`/`systemProperty` blocks — Pending: all 18 problems Gradle's own report named are fixed and every named construct was verified executing under the cache with a zero-problem report, but the cache is NOT enabled (`GATE-CC-OPTIN-MODE: flag-only`, reverted because a repo-wide opt-in broke `./gradlew check` on every fresh checkout) and `:kettle-gradle-plugin:test` still cannot be stored there (`GATE-CC-PROBLEMS-LTS: 1` / `GATE-CC-PROBLEMS-LATEST: 1`, `CC-RUN2-REUSED-CACHE: no`)" | §Recommended Fix (two measured, working fix shapes), §Measured Experiment Log (store half AND reuse half both measured fixed), §Common Pitfalls (SC4's gate-worktree wrinkle — the literal SC4 invocation cannot show reuse unless the worktree is kept) |

### ROADMAP success criteria, quoted verbatim (`.planning/ROADMAP.md:463-476`)

> **Success Criteria** (what must be TRUE):
>   1. `kettleConsumerTool`'s classpath is sourced in a way that does not depend on execution-time
>      resolution of a published Maven coordinate from `build/kettle-test-repo` (e.g. a file collection
>      captured at configuration time, or an explicit dependency on the already-built project output) —
>      named and implemented as a real, working fix, not a workaround that masks the symptom.
>   2. A real, forced-execution `check --configuration-cache --rerun-tasks` run across the full project
>      (not just `:kettle-gradle-plugin`) reports zero configuration-cache problems.
>   3. `org.gradle.configuration-cache=true` is persisted in `gradle.properties` and survives a **real,
>      both-legs full blanket-gate run** (`scripts/blanket-gate.sh` with `--configuration-cache` in
>      `KETTLE_GATE_GRADLE_ARGS`) with `OVERALL: PASS` on both legs — the exact invocation that failed
>      during Phase 45's own attempt.
>   4. A second consecutive real invocation of the same gate genuinely reuses the configuration cache
>      (`Reusing configuration cache.` in the log, not a rejected-and-rebuilt entry) — closing SC4's own
>      unresolved FAIL from Phase 45.

Also quoted verbatim, the ROADMAP Goal (`.planning/ROADMAP.md:453-458`):

> The real, deeper configuration-cache incompatibility Phase 45's own full blanket-gate run
> surfaced in `:kettle-gradle-plugin:test` — a `jvmArgumentProviders` field (`$kettleConsumerToolFiles`)
> that cannot survive configuration-cache serialization because it depends on `kettleConsumerTool`
> resolving a not-yet-published unique-Maven-snapshot artifact under full multi-project task ordering — is
> fixed at its root, verified by a real, clean, both-legs full blanket-gate run with a **persistent**
> configuration-cache opt-in that survives a fresh checkout.
</phase_requirements>

## Summary

The root cause is not a wrapping bug and not a `Configuration`-serialization bug. **Gradle 9.6.1 performs
dependency resolution for anything reachable from cached task state at configuration-cache STORE time, and
freezes the result into the entry.** `build/kettle-test-repo` is empty at that moment on a fresh checkout,
so the resolution of `dev.kettle:kettle-consumer:0.1.0-SNAPSHOT` has nothing to find and the store fails.
Phase 45's attempts A, B and C all failed identically because all three still left the configuration
reachable from `:kettle-gradle-plugin:test`'s state. I measured a fourth wrapping (`Provider<String>` from
`incoming.artifacts.resolvedArtifacts`) — it fails too, with a fifth distinct error class
(`TransformBackedProvider`). I then measured the decisive proof that resolution really is frozen at store
time: with a `lenient(true)` artifact view the entry **stores successfully and the execution-time classpath
is EMPTY (0 files) even though the publish tasks ran first**. So no amount of reshaping can work; the
resolution must leave the build's cached task state entirely.

Two fix shapes were then built and measured end-to-end in a pristine copy of the repo, and **both work**:
(C) delete `kettleConsumerTool` from the build and have `SbtToolClasspathIsolationProbeTest` resolve the
same coordinate itself at test time (the publish has already run by then); and (D) replace the coordinate
with `project(":kettle-consumer")` — SC1's own parenthetical example. Both make a fresh-checkout
`check --configuration-cache` store an entry, and — measured across a **real** publish that rewrote
`maven-metadata.xml` with a new timestamped snapshot — both make the second invocation print
`Reusing configuration cache.`, which closes Phase 45's deferred item 2 (the SC4 reuse half) as well as
item 1 (the store half). With the reference removed, the **entire project's** `check --configuration-cache`
stores cleanly on a fresh checkout: `:kettle-gradle-plugin:test` is the only remaining blocker repo-wide.

The escape hatch was measured too and is **ruled out on the criteria's own wording**:
`notCompatibleWithConfigurationCache(reason)` on `tasks.test` makes the build succeed but Gradle then reports
`2 problems were found storing the configuration cache` and `Configuration cache entry discarded with 2
problems` on **every** run — the entry is never stored, so it can never be reused. That fails SC2 (zero
problems) and makes SC4 (`Reusing configuration cache.`) structurally impossible.

**Primary recommendation:** Fix (C) — remove `kettleConsumerTool`, the `-Dkettle.consumerTool.classpath`
argument provider and (measured safe) the project-level `repositories {}` block from
`kettle-gradle-plugin/build.gradle.kts`, and resolve the same coordinate lazily inside the test's fallback
path via GradleRunner from the `kettle.testRepo`/`kettle.version` system properties it already receives.
Fix (D) is the one-line, SC1-verbatim alternative and is measured to produce a **byte-for-byte identical
15-jar artifact set**; take it if the plan judges (C)'s test-side work too costly. Full decision table below.

## User-visible constraint check: does fix (D) violate CONTEXT's "must not leak" clause?

CONTEXT's prohibition is conditional — it forbids a project dependency "**that would leak Kettle's own build
classpath**". Measured, that leak does not occur. `project(":kettle-consumer")` in a dedicated resolvable
configuration resolves kettle-consumer's `runtimeElements` variant, which is exactly the closure its
published POM declares. Side-by-side measurement (both lists produced in this session, full transcripts in
§Measured Experiment Log):

| Coordinate route (today) | Project-dependency route (fix D) |
|---|---|
| kettle-consumer, kettle-metadata-frontend, kettle-mapper, kettle-tasty-emitter, kettle-util, kettle-model, kotlin-metadata-jvm-2.4.0, kotlin-stdlib-2.4.0, asm-tree-9.10.1, asm-9.10.1, tasty-core_3-3.8.4, tasty-query_3-1.9.0, annotations-13.0, scala3-library_3-3.9.0, scala-library-3.9.0 | identical 15 artifacts, same versions |

The only difference is the *path* of the six `dev.kettle` jars (`<module>/build/libs/…` instead of the
Gradle module cache's copy of the published snapshot); the external jars are literally the same files in
`~/.gradle/caches/modules-2`. Nothing from `:kettle-gradle-plugin`'s own compile/test classpath enters.
FC-1.2's assertion (`asm` and `kotlin-metadata` present) still holds for both, and — critically — that
assertion is made against **sbt's own** `show kettleToolClasspath` output, not against this property (see
next section). The honest loss of fix (D) is different and smaller than CONTEXT feared: it stops proving
that the *published POM* resolves transitively. That property is already covered elsewhere (below).

## What `-Dkettle.consumerTool.classpath` is actually for (read the code, not the comment)

The comment at `kettle-gradle-plugin/build.gradle.kts:140-144` says, verbatim:

```
// Phase 26 / TSPIKE-01: the transitive tool classpath KettleConsumerGradlePlugin resolves with
// `detachedConfiguration("dev.kettle:kettle-consumer:$KETTLE_VERSION")`, resolved here as GROUND TRUTH
// so SbtToolClasspathIsolationProbeTest can compare sbt's own hidden-Ivy-config resolution against it
// (FC-1.2: asm + kotlin-metadata-jvm MUST be in the isolated scope) and can fall back to these exact
// jars if sbt cannot resolve a unique-versioned snapshot from a file:// repo.
```

Measured against the real code, only the **second** half of that sentence is implemented:

1. **There is no comparison.** The single consumer is
   `SbtToolClasspathIsolationProbeTest.kt:277`, inside `resolveToolClasspath(...)`, and it is reached **only
   after** `sbt show kettleToolClasspath` has already failed (`SbtToolClasspathIsolationProbeTest.kt:263-284`).
   The FC-1.2 assertions (`toolCpOutput.contains("asm")`, `contains("kotlin-metadata")`,
   lines 91-99) are made against **sbt's** output. `TOOL_LEAK_DENYLIST` (lines 69-82) is checked against sbt's
   `Compile`/`Runtime` fullClasspath. Neither ever reads this property.
2. **The fallback has never fired in the committed record.** `26-02-fc12-tool-classpath.txt` line 1 reads
   `sbt=1.10.7 scala=3.8.4 usedFallback=false`, and the failure-path evidence file
   `26-02-fc12-snapshot-resolution-blocked.txt` does not exist in
   `.planning/milestones/v1.3-phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/`.
3. **"Published POM resolves transitively" is covered independently.** Every nested GradleRunner consumer
   build applies `id("dev.kettle.consumer") version "$kettleVersion"` from the test repo
   (`KettleConsumerSampleProject.kt:99,256`), and `KettleConsumerGradlePlugin.kt:27` then does
   `project.configurations.detachedConfiguration(...)` on `dev.kettle:kettle-consumer` — a real,
   execution-time, published-POM resolution inside a real consumer build, in `ConsumerTransform*Test`,
   `ArrowTransformAcceptanceTest`, `ScalaConsumerDependencyTest` and others.

**Planning consequence:** the property is a never-yet-exercised contingency jar list. It must keep working
(when it does fire, `requireNotNull` makes its absence a loud failure), but its fidelity bar is "a working
`ConsumerMain` tool classpath", not "a jar-by-jar oracle". This is what makes both fixes viable.

## Standard Stack

Build-infrastructure phase — no new libraries. The APIs in play, all verified against the pinned toolchain:

| Component | Version | Where verified | Role in this phase |
|-----------|---------|----------------|--------------------|
| Gradle | 9.6.1 | `gradle/wrapper/gradle-wrapper.properties` (`gradle-9.6.1-bin.zip`); Gradle's own error output cites `docs.gradle.org/9.6.1/...` | The configuration cache implementation whose store-time resolution behaviour is the root cause |
| `org.gradle.api.provider.ValueSource` + `ProviderFactory.of(...)` | Gradle 9.6.1 | Measured working in this session (see Experiment 6) | The **only** measured construct whose value is computed at EXECUTION time and still serializes into a CC entry |
| `CommandLineArgumentProvider` | Gradle 9.6.1 | `kettle-gradle-plugin/build.gradle.kts:317-336` | Already used correctly; NOT the problem (Phase 45 attempt C proved removing it does not help) |
| `Task.notCompatibleWithConfigurationCache(String)` | Gradle 9.6.1 | Measured (Experiment 5) | Escape hatch — measured incompatible with SC2 and SC4 |
| GradleRunner (`gradleTestKit()`) | Gradle 9.6.1 | `kettle-gradle-plugin/build.gradle.kts:164`; 9 existing test files use it | The execution-time coordinate-resolution vehicle fix (C) uses |
| JUnit Jupiter | 5.14.4 | `gradle/libs.versions.toml:40,52` | Test framework for any new assertion |

No `npm`/registry step applies. Nothing needs installing; `sbt 1.10.7`, `mill 0.12.5` and `scala-cli 1.16.0`
are all present at the paths `tasks.test` defaults to, so `SbtToolClasspathIsolationProbeTest` will really
run (not `assumeTrue`-skip) during verification on this machine.

## Architecture Patterns

### The exact code in play today (line numbers current at HEAD)

```
kettle-gradle-plugin/build.gradle.kts
  29-34   repositories { mavenCentral(); maven { url = <root>/build/kettle-test-repo } }   <- exists ONLY for kettleConsumerTool
  140-144 the GROUND TRUTH comment quoted above
  145-149 val kettleConsumerTool = configurations.create("kettleConsumerTool") { isCanBeConsumed=false; isCanBeResolved=true }
  179     add("kettleConsumerTool", "dev.kettle:kettle-consumer:${project.version}")
  189-211 val kettleTestRepoPublishTasks = listOf(...9 modules...).map { "$it:publishAllPublicationsToKettleTestRepoRepository" }
  218     tasks.test { dependsOn(kettleTestRepoPublishTasks) }
  306     inputs.files(kettleConsumerTool).withPropertyName("kettleConsumerToolClasspath")
  316     val kettleConsumerToolFiles = files(kettleConsumerTool)
  334-336 jvmArgumentProviders.add(CommandLineArgumentProvider { listOf("-Dkettle.consumerTool.classpath=${kettleConsumerToolFiles.asPath}") })
```

### Pattern: Fix (C) — resolve the coordinate at TEST time (recommended)

**What:** the build stops resolving `dev.kettle:kettle-consumer` altogether; the test resolves it, lazily,
only when the fallback path fires, using the `kettle.testRepo` + `kettle.version` system properties it
already receives (`tasks.test` lines 219-227) and GradleRunner, which is already on its classpath.

**Build side** — delete lines 145-149, 179, 306, 316 and 334-336; measured safe to also delete lines 29-34
(see Pitfall 4). What remains of the wiring is unchanged: `dependsOn(kettleTestRepoPublishTasks)` still
guarantees the repo is populated before the test JVM starts.

**Test side** — replace `ExternalLauncher.consumerToolClasspath()`
(`ExternalLauncher.kt:241-247`) with a resolver in the same `support`/`spike` style as
`KettleConsumerSampleProject`. Shape measured working in this session (Experiment 7 resolved the real
15-jar closure from the repo's own populated `build/kettle-test-repo`):

```kotlin
// settings.gradle.kts:  rootProject.name = "kettle-tool-classpath-probe"
// build.gradle.kts:
repositories {
    mavenCentral()
    maven { url = uri("$kettleTestRepo") }
}
val tool = configurations.create("tool") { isCanBeConsumed = false; isCanBeResolved = true }
dependencies { add("tool", "dev.kettle:kettle-consumer:$kettleVersion") }
tasks.register("writeToolCp") {
    val cp = tool.incoming.files
    val out = layout.buildDirectory.file("tool-classpath.txt")
    outputs.file(out)
    doLast { out.get().asFile.writeText(cp.files.joinToString("\n") { it.absolutePath }) }
}
```

driven by `GradleRunner.create().withProjectDir(dir).withArguments("writeToolCp").build()` — the identical
shape `ConsumerTransformSanityProbeTest.kt:26-31` already uses.

**Why this is the fidelity-maximal option:** it is still coordinate resolution, still against the published
POM, still from `build/kettle-test-repo` — it is simply performed by a different Gradle build, at a moment
when the artifact exists. It is arguably a *stronger* ground truth than today's, because a nested consumer
build is exactly the vantage point the comment claims to be modelling.

### Pattern: Fix (D) — `project(":kettle-consumer")` (SC1's own example, one line)

```kotlin
// kettle-gradle-plugin/build.gradle.kts:179
- add("kettleConsumerTool", "dev.kettle:kettle-consumer:${project.version}")
+ add("kettleConsumerTool", project(":kettle-consumer"))
```

Everything else — lines 306, 316, 334-336, the property, the test — stays byte-identical. Measured: CC
stores on a fresh checkout, CC is reused on the next run, and the resolved artifact set is identical
(table above). No dependency cycle exists (`:kettle-consumer` depends on `:kettle-util`,
`:kettle-metadata-frontend`, `:kettle-mapper`, `:kettle-tasty-emitter`; none depends on
`:kettle-gradle-plugin`).

### Pattern: `ValueSource` is the one execution-time escape valve (use only if needed)

Measured (Experiment 6): a `ValueSource` queried **only from a task action** has its `obtain()` invoked at
EXECUTION time — after `dependsOn` tasks have run — and the entry still stores. This is the mechanism to
reach for if any *other* execution-time value ever has to cross the CC boundary in this build. It cannot
solve this phase's problem on its own, because no dependency-resolution service is injectable into a
`ValueSource`; a repo glob would return the 9 published `dev.kettle` jars and miss `asm`,
`kotlin-metadata-jvm`, `kotlin-stdlib` and the Scala jars entirely. Documented here so a planner does not
spend a task rediscovering both halves.

### Anti-Patterns to Avoid

- **Re-wrapping the `Configuration`.** Five shapes now measured failing (A, B, C from Phase 45; D
  `resolvedArtifacts`-`Provider` and the lenient view from this session). The object graph is not the
  problem; store-time resolution is.
- **`artifactView { lenient(true) }`.** It *looks* like a fix — the build goes green and the entry stores —
  and it silently yields an empty classpath at execution time. This is precisely the "workaround that masks
  the symptom" SC1 forbids, and it would make the sbt fallback pin `Seq()` and fail obscurely, years later,
  the first time the contingency fires.
- **`notCompatibleWithConfigurationCache`.** Measured to fail SC2 and SC4 by construction (below).
- **Leaving `inputs.files(kettleConsumerTool)` behind** when removing the argument provider — Phase 45's
  attempt C proved that line alone reproduces the failure.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Getting the transitive tool closure without Gradle resolution | A POM/`maven-metadata.xml` parser, or a glob of `build/kettle-test-repo` | A real resolution (nested GradleRunner build, fix C) or the project dependency (fix D) | A glob returns the 9 published `dev.kettle` jars and misses `asm`, `asm-tree`, `kotlin-metadata-jvm`, `kotlin-stdlib`, `tasty-core_3`, `tasty-query_3`, `annotations`, `scala3-library_3`, `scala-library` — measured. FC-1.2 is specifically about `asm` + `kotlin-metadata-jvm` being present |
| Making a `Configuration` CC-safe | Another wrapper shape | Stop referencing it from task state | Five measured failures across two phases |
| An execution-time value inside cached task state | `doFirst { project... }`, `@Internal` back-doors | `ValueSource` (measured working) or a `Provider` of a real task output | `Project` is unavailable at execution time under CC; `ValueSource` is the sanctioned, measured-working mechanism |
| Proving the published POM closure resolves | A new assertion built on `kettleConsumerTool` | The existing nested-consumer tests (`ConsumerTransform*`, `ArrowTransformAcceptanceTest`, `ScalaConsumerDependencyTest`), which resolve it for real via `detachedConfiguration` | Already covered; `kettleConsumerTool` is not the guard it is described as |

## Common Pitfalls

### Pitfall 1: Measuring on a warm checkout
**What goes wrong:** `./gradlew check --configuration-cache --dry-run` succeeds in the main checkout and
fails in a fresh one. Phase 45's plan 45-03 earned an honest PASS this way and plan 45-04 had to revoke it.
**Why:** `build/kettle-test-repo` in the main checkout is populated (today it holds
`kettle-consumer-0.1.0-20260906.081847-1.jar` and successors), so the store-time resolution finds an artifact.
**How to avoid:** measure on a pristine tree. `git archive HEAD | tar -x -C <scratch>` is a 3-second,
zero-risk way to get one (used for every measurement in this document); the gate's own worktrees are
equivalent. **Reproduction is 3 s** once the daemon is warm.
**Warning sign:** any CC claim whose transcript does not name the tree it ran in.

### Pitfall 2: `--dry-run` is a complete harness for this class of bug — and only this class
**What:** the entry is written at the END of the configuration phase, so `--dry-run` exercises store-time
serialization fully (confirmed again here: the failure and both fixes all reproduce under `--dry-run`).
It does **not** exercise execution-time problems, which is exactly why SC2 demands `--rerun-tasks`.
Budget accordingly: Phase 45's own forced-execution run took **40m 32s** (`evidence/45-03-cc-reuse.txt`).

### Pitfall 3: SC4's literal invocation cannot show reuse unless the worktree is kept
**What goes wrong:** SC4 says "a second consecutive real invocation of the same gate genuinely reuses the
configuration cache". Gradle stores CC entries **project-locally** — verified on disk at
`<projectDir>/.gradle/configuration-cache` (3.9 MB after these experiments) — and
`scripts/blanket-gate.sh:155-163` does `git worktree remove --force` + `git worktree prune` +
`git worktree add` on every run, with `KETTLE_GATE_KEEP_WORKTREES` defaulting to `"0"` (line 74) so a
passing leg's worktree is deleted (lines 316-320). A second gate invocation therefore starts from a
brand-new directory with no entry and will print `Calculating task graph as no cached configuration is
available` — a miss caused by the harness, not by the fix.
**How to avoid:** run the gate once with `KETTLE_GATE_KEEP_WORKTREES=1`, then re-run the **identical**
Gradle command inside the kept worktree with the same `GRADLE_USER_HOME` (`.gate-worktrees/gradle-home-lts`
/ `-latest`, which are persisted across runs per the script header, line 52):
`cd .gate-worktrees/<leg> && GRADLE_USER_HOME=<its home> ./gradlew <same tasks> <same args>`.
The argument set must match exactly — 45-03 already documented that `--rerun-tasks` is a start parameter
that changes the cache key, so the pair must either both have it or both not.
**Warning sign:** an SC4 transcript whose two runs have different argument strings or different directories.

### Pitfall 4: Removing `kettleConsumerTool` also orphans the project-level `repositories {}` block
**What:** lines 29-34 exist solely so `kettleConsumerTool` can resolve from the test repo, and their own
26-line comment documents that adding them forced `mavenCentral()` to be repeated (a project `repositories`
block makes Gradle ignore settings-level `dependencyResolutionManagement`). Gradle still prints
`> The project declares repositories, effectively ignoring the repositories you have declared in the
settings.` in today's failure output.
**Measured:** with the block deleted alongside the configuration, `:kettle-gradle-plugin:compileKotlin`
compiles and the whole `check` graph configures and stores. Removing it is safe and removes a documented
footgun — but it is **optional**, and if fix (D) is chosen the block is still orphaned in the same way.
**Warning sign:** deleting the block while leaving any `dev.kettle` coordinate in that project.

### Pitfall 5: Build-cache `FROM-CACHE` hiding a "real" run
Already bit Phase 46's plan 46-02 and bit this session too: a `printToolCp`-style task returned in 1 s
because `org.gradle.caching=true` served every jar from the local build cache. Any invocation meant to
produce fresh evidence needs `--rerun-tasks` (SC2 already demands it).

### Pitfall 6: The stale-evidence-directory hazard will fire again
`tasks.test` declares `.planning/phases/26-…/evidence`, `27-…`, `28-…`, `29-…` as **system properties the
tests write into** (lines 241-299). Running the sbt probe for real rewrites
`26-02-fc11-*`, `26-02-fc12-*`, `26-02-fc13-*`. Per the established protocol (Phases 45/46), clean with
`diff -rq` + targeted `rm -rf`, never `git clean -fd`, and expect a non-empty `git status` after any real
`SbtToolClasspathIsolationProbeTest` run.

## Code Examples

All transcripts below are from this session, Gradle 9.6.1, against a pristine `git archive HEAD` copy with
`build/kettle-test-repo` deleted before each run.

### The baseline failure (17 s cold, 3 s warm)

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

### Candidate D (new, 4th wrapping attempt) — FAILS

```kotlin
val kettleConsumerToolPath =
    kettleConsumerTool.incoming.artifacts.resolvedArtifacts.map { arts ->
        arts.joinToString(System.getProperty("path.separator")) { it.file.absolutePath }
    }
// used as ...=${kettleConsumerToolPath.get()} in the CommandLineArgumentProvider
```
```
Configuration cache state could not be cached: field `$kettleConsumerToolPath` ... :
error writing value of type 'org.gradle.api.internal.provider.TransformBackedProvider'
> Could not resolve all artifacts for configuration ':kettle-gradle-plugin:kettleConsumerTool'.
BUILD FAILED
```

### The decisive proof that resolution is frozen at store time — lenient view

```kotlin
tasks.register("printToolCp") {
    dependsOn(kettleTestRepoPublishTasks)                       // publish REALLY runs first
    val cp = kettleConsumerTool.incoming.artifactView { lenient(true) }.files
    doLast { println("LENIENT_COUNT " + cp.files.size) }
}
```
```
$ ./gradlew :kettle-gradle-plugin:printToolCp --configuration-cache
LENIENT_COUNT 0
BUILD SUCCESSFUL in 9s
Configuration cache entry stored.
```
Nine modules published during that very build, and the configuration still saw zero artifacts: the
resolution result came from store time, not execution time.

### Fix simulation (C) — fresh checkout, whole project, zero problems + real reuse

```
$ rm -rf build/kettle-test-repo && ./gradlew check --configuration-cache --dry-run
BUILD SUCCESSFUL in 9s
Configuration cache entry stored.

$ ./gradlew check --configuration-cache --dry-run
Reusing configuration cache.
BUILD SUCCESSFUL

$ printf '<x/>' > build/kettle-test-repo/.../maven-metadata.xml && ./gradlew check --configuration-cache --dry-run
Reusing configuration cache.
BUILD SUCCESSFUL
```

And with a **real** publish executing (not `--dry-run`), which is what invalidated the entry in Phase 45:

```
$ rm -rf build/kettle-test-repo
$ ./gradlew :kettle-gradle-plugin:publishProbe :kettle-gradle-plugin:compileKotlin --configuration-cache
> Task :kettle-consumer:publishAllPublicationsToKettleTestRepoRepository
PUBLISH_PROBE_RAN
Configuration cache entry stored.
$ ls build/kettle-test-repo/dev/kettle/kettle-consumer/0.1.0-SNAPSHOT/*.jar
   kettle-consumer-0.1.0-20260922.151212-1.jar        # a NEW unique snapshot + rewritten maven-metadata.xml
$ ./gradlew :kettle-gradle-plugin:publishProbe :kettle-gradle-plugin:compileKotlin --configuration-cache --rerun-tasks
Reusing configuration cache.
> Task :kettle-gradle-plugin:compileKotlin          # (compiled with the project-level repositories{} block DELETED)
```

### Fix (D) — project dependency

```
$ rm -rf build/kettle-test-repo && ./gradlew check --configuration-cache --dry-run
BUILD SUCCESSFUL in 8s
Configuration cache entry stored.
$ ./gradlew check --configuration-cache --dry-run
Reusing configuration cache.
BUILD SUCCESSFUL in 1s

$ ./gradlew :kettle-gradle-plugin:printToolCp --configuration-cache
TOOLJAR .../kettle-consumer/build/libs/kettle-consumer-0.1.0-SNAPSHOT.jar
TOOLJAR .../kettle-metadata-frontend/build/libs/kettle-metadata-frontend-0.1.0-SNAPSHOT.jar
... (6 dev.kettle jars)
TOOLJAR ~/.gradle/caches/modules-2/.../kotlin-metadata-jvm-2.4.0.jar
TOOLJAR ~/.gradle/caches/modules-2/.../kotlin-stdlib-2.4.0.jar
TOOLJAR asm-tree-9.10.1.jar / asm-9.10.1.jar / tasty-core_3-3.8.4.jar / tasty-query_3-1.9.0.jar
TOOLJAR annotations-13.0.jar / scala3-library_3-3.9.0.jar / scala-library-3.9.0.jar
```

### The escape hatch — measured, and ruled out

```kotlin
tasks.test { notCompatibleWithConfigurationCache("kettleConsumerTool resolves a coordinate published at execution time") }
```
```
$ ./gradlew check --configuration-cache --dry-run          # run 1
2 problems were found storing the configuration cache.
BUILD SUCCESSFUL in 8s
Configuration cache entry discarded with 2 problems.
$ ./gradlew check --configuration-cache --dry-run          # runs 2, 3, 4 — identical every time
Configuration cache entry discarded with 2 problems.
```
Problem text from the report: `… is incompatible with the configuration cache. Reason: kettleConsumerTool
resolves a coordinate published at execution time.`
**Verdict: fails SC2 verbatim ("reports zero configuration-cache problems" — it reports two) and makes SC4
impossible (the entry is discarded, never stored, so no run can ever print `Reusing configuration cache.`).**
It is not an acceptable answer here, and this phase does not need it, because two real fixes are measured working.

### `ValueSource` runs at EXECUTION time (kept for the toolbox)

```kotlin
abstract class RepoListingValueSource : ValueSource<String, RepoListingValueSource.Params> {
    interface Params : ValueSourceParameters { val repoDir: DirectoryProperty }
    override fun obtain(): String { println("VALUESOURCE_OBTAIN_RUNNING"); /* walk repoDir */ }
}
tasks.register("printToolCp") {
    dependsOn(kettleTestRepoPublishTasks)
    val v = providers.of(RepoListingValueSource::class) { parameters.repoDir.set(...) }
    doLast { println("VALUESOURCE_JAR_COUNT " + ...) }
}
```
```
> Task :kettle-consumer:publishAllPublicationsToKettleTestRepoRepository
VALUESOURCE_OBTAIN_RUNNING          <- AFTER the publishes
VALUESOURCE_JAR_COUNT 9
BUILD SUCCESSFUL in 7s
Configuration cache entry stored.
```

## Recommended Fix — decision table

| | (C) resolve at test time **[recommended]** | (D) `project(":kettle-consumer")` | (E) lenient view | (F) `notCompatibleWithConfigurationCache` |
|---|---|---|---|---|
| CC stores on fresh checkout | ✅ measured | ✅ measured | ✅ measured | ⚠️ succeeds with 2 problems |
| CC reused on 2nd run (SC4) | ✅ measured, incl. after a real publish | ✅ measured | ✅ (but value is wrong) | ❌ entry discarded every run |
| SC1 "real working fix, not a workaround" | ✅ root cause removed from the build | ✅ **matches SC1's own parenthetical verbatim** | ❌ masks the symptom | ❌ exemption, not a fix |
| SC2 zero problems | ✅ whole-project store measured clean | ✅ measured clean | ✅ | ❌ 2 problems |
| Preserves coordinate resolution semantics | ✅ identical coordinate, identical repo, later moment | ⚠️ same 15 artifacts, different `dev.kettle` paths; stops exercising the published POM (covered elsewhere) | ❌ resolves to nothing | ✅ unchanged |
| Honors CONTEXT's "not a project dependency" clause | ✅ | ⚠️ is a project dependency, but measured NOT to leak anything | — | ✅ |
| Diff size | build −6 sites (+ optional `repositories{}` removal); test +~40 lines | **1 line** | 1 line | 1 line |
| New risk | fallback path gains untested code → mitigate with a direct assertion test | none measured | silent wrong answer | never-cached build |

**Recommended plan shape:**
1. Apply fix (C): delete lines 145-149, 179, 306, 316, 334-336 and (optional, measured safe) 29-34 of
   `kettle-gradle-plugin/build.gradle.kts`; replace `ExternalLauncher.consumerToolClasspath()` with a
   GradleRunner-backed resolver rooted at `kettle.testRepo` + `kettle.version`.
2. Add one new JUnit 5 test that calls that resolver directly and asserts the returned list contains
   `kettle-consumer`, `asm` and `kotlin-metadata` — this is cheap (one nested Gradle run), it covers the
   otherwise-untested fallback path, and it makes FC-1.2's "ground truth" claim true in code for the first
   time. Note `-Dkettle.consumerTool.classpath` disappears, so delete
   `ExternalLauncher.CONSUMER_TOOL_CLASSPATH_PROPERTY` with it.
3. Verify on a pristine tree (`git archive HEAD | tar -x`): `check --configuration-cache --dry-run` stores,
   second run reuses.
4. SC2: `./gradlew check --configuration-cache --rerun-tasks` (budget ~40 min, per 45-03).
5. Persist `org.gradle.configuration-cache=true` in `gradle.properties` only after step 4 is green,
   replacing the current SPEED-05 comment block (`gradle.properties:4-12`).
6. SC3: `KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --configuration-cache" KETTLE_GATE_KEEP_WORKTREES=1
   scripts/blanket-gate.sh` (~55 min per Phase 45's passing gate; attempt 1 with the same flags took
   2h09 before failing).
7. SC4: inside the kept worktree, re-run the identical Gradle command with the identical
   `GRADLE_USER_HOME`; assert `Reusing configuration cache.` (see Pitfall 3 — do **not** simply run the gate
   twice).

If step 1-2's test-side work is judged too expensive for this phase's budget, fix (D) is a measured,
SC1-verbatim substitute that touches one line and needs no test change — take it deliberately, and record
in the summary that the published-POM-closure coverage moves entirely onto the nested-consumer tests.

## State of the Art

| Old belief (Phase 45) | Measured reality (this session) | Impact |
|---|---|---|
| "The `Configuration` object is unserializable however referenced" | The object is not the problem; **store-time resolution** is. A lenient view serializes fine and returns 0 files | Explains all 5 failures uniformly and tells you exactly what a real fix must change |
| "A CC-friendly `CommandLineArgumentProvider` with `@get:Classpath FileCollection` is the documented fix" | Gradle's own `configuration_cache_requirements.html` still advises "If referencing a `Configuration` to get resolved files, declare a `FileCollection` input" — measured, that advice does **not** defer resolution past store time when the artifacts do not exist yet | Do not treat the docs page as authoritative for this scenario; the docs do not document store-time resolution at all |
| "A correct fix is a design change requiring the network-dependent probe to be run for real" | True for fix (C) (sbt is installed here, so it runs, not skips), and **not** true for fix (D) | The phase is smaller than 45-04 assumed either way |
| deferred-items item 2 ("the cache is never reused; each `check` republishes a unique snapshot that rewrites the fingerprinted `maven-metadata.xml`") | Confirmed as a *consequence* of the same root cause, and measured **fixed** by the same change — reuse now survives a real publish | SC4 is not a separate problem needing separate work |

**Deprecated/outdated in the tree:**
- The `GROUND TRUTH … can compare` half of the comment at `build.gradle.kts:140-144` describes a comparison
  the code never performs. Whatever fix is chosen, the replacement comment should describe what the code does.
- `gradle.properties:4-12`'s SPEED-05 comment block documents the flag-only state this phase removes.

## Open Questions

1. **Does the planner accept fix (C) as satisfying SC1's literal wording?**
   - Known: SC1 is phrased as "`kettleConsumerTool`'s classpath is sourced in a way that…". Fix (C) deletes
     `kettleConsumerTool`, so the criterion is satisfied by removal; fix (D) satisfies the criterion's own
     parenthetical example word-for-word.
   - Unclear: whether a verifier will read satisfaction-by-removal as compliance.
   - Recommendation: if (C) is chosen, state explicitly in the summary/gate evidence that the criterion is
     met by eliminating the construct, and quote the measured store+reuse transcripts as the substantive proof.
     This is a wording risk, not a technical one.
2. **Will the real gate surface a *second*, execution-time CC problem that `--dry-run` cannot see?**
   - Known: Phase 45's plan 45-03 already ran a full forced-execution `check --configuration-cache
     --rerun-tasks` (40m 32s, `BUILD SUCCESSFUL`, entry stored) on a warm checkout, so every task has been
     executed under the cache once; and this session's whole-project `--dry-run` store is clean on a *fresh* tree.
   - Unclear: nothing has combined "fresh tree" + "forced execution" + "both Scala legs".
   - Recommendation: that combination *is* SC2 + SC3; budget for it rather than trying to predict it.
3. **Is the fallback path worth keeping at all?**
   - Known: `usedFallback=false` in committed evidence and no recorded failure transcript — it has never fired.
   - Recommendation: keep it (deleting a contingency because it has not fired is how contingencies become
     bugs) but do not spend the phase's budget making it faster; it is off the hot path either way.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 5.14.4 (`gradle/libs.versions.toml:40`), `junit-platform-launcher` 1.14.4 |
| Config file | `kettle-gradle-plugin/build.gradle.kts` `tasks.test { useJUnitPlatform() … }` (lines 213-341) |
| Quick run command | `./gradlew :kettle-gradle-plugin:test --tests '*SbtToolClasspathIsolationProbeTest*' --rerun-tasks` |
| Full suite command | `./gradlew check --configuration-cache --rerun-tasks` |
| CC-specific harness | `rm -rf <pristine copy> && git archive HEAD \| tar -x -C <pristine copy> && (cd <pristine copy> && ./gradlew check --configuration-cache --dry-run)` — 3 s, and a complete harness for store-time incompatibility |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|--------------|
| SPEED-05 / SC1 | The tool classpath is sourced without a store-time coordinate resolution | build-config smoke | `git archive HEAD \| tar -x -C /tmp/p && (cd /tmp/p && ./gradlew :kettle-gradle-plugin:test --configuration-cache --dry-run)` → `Configuration cache entry stored.` | ✅ (harness is a shell one-liner; no file needed) |
| SPEED-05 / SC1 | The fallback tool classpath still contains the real closure (`asm`, `kotlin-metadata-jvm`) | unit/integration (new) | `./gradlew :kettle-gradle-plugin:test --tests '*ToolClasspath*' --rerun-tasks` | ❌ Wave 0 — new test asserting the resolver's output (only needed for fix C) |
| SPEED-05 / SC1 | `SbtToolClasspathIsolationProbeTest` still passes for real (sbt 1.10.7 present → no skip) | integration (existing) | `./gradlew :kettle-gradle-plugin:test --tests '*SbtToolClasspathIsolationProbeTest*' --rerun-tasks` | ✅ `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtToolClasspathIsolationProbeTest.kt` |
| SPEED-05 / SC2 | Zero CC problems, forced execution, whole project | full suite | `./gradlew check --configuration-cache --rerun-tasks --console=plain` (~40 min) | ✅ existing `check` graph |
| SPEED-05 / SC3 | Persistent opt-in survives a real both-legs gate | gate | `KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --configuration-cache" KETTLE_GATE_KEEP_WORKTREES=1 scripts/blanket-gate.sh` → `OVERALL: PASS` (~55 min) | ✅ `scripts/blanket-gate.sh` |
| SPEED-05 / SC4 | Second consecutive invocation reuses the entry | gate follow-up | in the **kept** worktree: `GRADLE_USER_HOME=.gate-worktrees/gradle-home-<leg> ./gradlew <identical tasks+args>` → `Reusing configuration cache.` | ✅ (see Pitfall 3 — plain re-invocation of the gate cannot show this) |

### Sampling Rate
- **Per task commit:** the 3-second pristine-copy `--dry-run` store check (above) — it is the cheapest
  possible signal for the exact regression this phase exists to fix.
- **Per wave merge:** `./gradlew :kettle-gradle-plugin:test --rerun-tasks` (the only module touched).
- **Phase gate:** SC2's forced-execution `check`, then SC3's both-legs gate, then SC4's reuse run.

### Wave 0 Gaps
- [ ] A test asserting the replacement resolver returns `kettle-consumer` + `asm` + `kotlin-metadata` —
      only required if fix (C) is chosen; it is the mitigation for (C)'s single new risk.
- Framework install: none — JUnit 5 and GradleRunner are already wired into this module.

## Sources

### Primary (HIGH confidence — measured in this session)
- Real Gradle 9.6.1 invocations against a pristine `git archive HEAD` copy at
  `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-.../scratchpad/fresh`:
  baseline failure; candidate-D `resolvedArtifacts` failure; lenient-view empty classpath;
  `notCompatibleWithConfigurationCache` discarded-entry behaviour (4 consecutive runs); ValueSource
  execution-time `obtain()`; fix-(C) simulation store + reuse (incl. after a real publish); fix-(D) store +
  reuse + artifact listing.
- Out-of-build coordinate resolution probe against the repo's own populated `build/kettle-test-repo`
  (15-jar closure incl. `asm`, `kotlin-metadata-jvm`).
- Repo files read directly: `kettle-gradle-plugin/build.gradle.kts`,
  `.../spike/SbtToolClasspathIsolationProbeTest.kt`, `.../spike/ExternalLauncher.kt`,
  `.../spike/SbtScratchProject.kt`, `.../support/KettleConsumerSampleProject.kt`,
  `kettle-consumer/build.gradle.kts`, `scripts/blanket-gate.sh`, `gradle.properties`,
  `gradle/wrapper/gradle-wrapper.properties`, `gradle/libs.versions.toml`.
- Phase 45 record: `45-04-SUMMARY.md`, `deferred-items.md`, `evidence/45-03-cc-reuse.txt`.
- Phase 26 evidence: `26-02-fc12-tool-classpath.txt` (`usedFallback=false`) and the absence of
  `26-02-fc12-snapshot-resolution-blocked.txt`.

### Secondary (MEDIUM confidence)
- Gradle user guide, `configuration_cache_requirements.html` (9.6.1) — "Tasks should avoid referencing
  *resolved* results and instead rely on lazy specifications to defer dependency resolution until execution
  time" and "If referencing a `Configuration` to get resolved files, declare a `FileCollection` input".
  Directionally right, but **does not describe store-time resolution**, and its concrete advice is exactly
  Phase 45's measured-failing attempt B. Treated as background, not as evidence.
- Gradle user guide `performance.html` / `best_practices_tasks.html` `ConfigurableFileCollection` and
  `doFirst` deferral patterns (via Context7, `/websites/gradle_current_userguide`).

### Tertiary (LOW confidence)
- None relied upon. No claim in this document rests on unverified web search.

## Metadata

**Confidence breakdown:**
- Root-cause mechanism (store-time resolution, frozen result): **HIGH** — proven by the lenient-view
  experiment, which separates "cannot serialize" from "resolves too early" decisively.
- Fix (C) and fix (D) both work for SC1/SC2/SC4-mechanics: **HIGH** — measured on a pristine tree,
  including a real publish.
- Fix (D) preserves the artifact set: **HIGH** — both lists produced and compared.
- `notCompatibleWithConfigurationCache` cannot satisfy SC2/SC4: **HIGH** — measured across 4 runs.
- SC3 (the full both-legs gate passes end-to-end): **MEDIUM** — the store-time blocker is provably gone and
  Phase 45's forced-execution run was already clean, but no fresh-tree × forced-execution × two-legs run has
  been performed; that is the phase's own work.
- Pitfall 3 (gate worktrees defeat a naive SC4 measurement): **HIGH** — CC entry location verified on disk,
  worktree teardown read in the script.

**Research date:** 2026-09-22
**Valid until:** ~30 days (stable — pinned Gradle 9.6.1; only a Gradle upgrade would invalidate the
store-time-resolution finding)
