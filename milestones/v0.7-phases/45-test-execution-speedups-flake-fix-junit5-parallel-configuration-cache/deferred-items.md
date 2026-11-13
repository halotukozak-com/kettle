# Phase 45 — deferred items

## 1. `:kettle-gradle-plugin:test` cannot be stored in the configuration cache on a fresh checkout

**Found during:** plan 45-04, Task 1 (the full blanket-gate run with `--configuration-cache`), then isolated
to a 3-second reproduction.

**Symptom** (identical on both Scala legs, verbatim from `.gate-worktrees/logs/latest.log`):

```
Configuration cache state could not be cached: field `$kettleConsumerToolFiles` of `Build_gradle$7$5` bean
found in field `jvmArgumentProviders` of `org.gradle.process.internal.DefaultJavaForkOptions_Decorated` bean
found in field `forkOptions` of task `:kettle-gradle-plugin:test` of type
`org.gradle.api.tasks.testing.Test`: error writing value of type
'org.gradle.api.internal.file.collections.DefaultConfigurableFileCollection'
> Could not resolve all files for configuration ':kettle-gradle-plugin:kettleConsumerTool'.
   > Could not find dev.kettle:kettle-consumer:0.1.0-SNAPSHOT.
```

**Root cause.** `kettle-gradle-plugin/build.gradle.kts:145-149` creates a `kettleConsumerTool` configuration
that resolves `dev.kettle:kettle-consumer:${project.version}` **by Maven coordinate** from the build-local
`build/kettle-test-repo`. That repository is filled at EXECUTION time by
`:kettle-consumer:publishAllPublicationsToKettleTestRepoRepository` (a `dependsOn` of the test task). The
configuration cache entry is written at the END of the CONFIGURATION phase — before any task runs — and
Gradle must resolve every file collection reachable from task state in order to write it. On a checkout
whose `build/kettle-test-repo` is not already populated, that resolution has nothing to find.

It is deliberately a coordinate and not a project dependency: the comment at
`kettle-gradle-plugin/build.gradle.kts:140-144` explains the configuration exists as GROUND TRUTH for
`SbtToolClasspathIsolationProbeTest` (FC-1.2), which compares sbt's own hidden-Ivy-config resolution against
what Gradle resolves from the published POM. Converting it to `project(":kettle-consumer")` would change the
ground truth the probe is asserting against, so it is not a drop-in fix.

**Fixes attempted and measured as insufficient** (all three reproduced the same failure in ~3-5 s, in a
fresh worktree, via `./gradlew :kettle-gradle-plugin:test --configuration-cache --dry-run`):

| Attempt | Change | Result |
|---------|--------|--------|
| A | `val kettleConsumerToolFiles = kettleConsumerTool.incoming.files` instead of `files(kettleConsumerTool)` | Same failure, now reported against `ResolutionBackedFileCollection` |
| B | A dedicated `class ConsumerToolClasspathArgumentProvider(@get:Classpath val classpath: FileCollection)` — Gradle's own documented CC-friendly argument-provider shape | Same failure, reported against the class's `classpath` field |
| C (diagnostic) | Delete the `jvmArgumentProviders` entry entirely, leaving only `inputs.files(kettleConsumerTool)` (line 306) | Still fails, now against `DefaultLegacyConfiguration` |

Attempt C is the decisive one: the configuration is unserializable **however** it is referenced from task
state. This is not a lambda-capture bug of the kind plan 45-03 fixed; it is a structural conflict between
the configuration cache and the "resolve a coordinate that a task in the same build publishes" pattern.

**Action taken in 45-04:** the repo-wide `org.gradle.configuration-cache=true` opt-in plan 45-03 wrote into
`gradle.properties` was reverted to flag-only, because with it in place `./gradlew check` — the project's
own gate command, with no flags — fails in 3 seconds on every fresh clone, CI checkout and gate worktree.

**Suggested follow-up (not actioned).** Give `SbtToolClasspathIsolationProbeTest` its ground-truth tool
classpath without resolving a coordinate at configuration time. Options, cheapest first:
1. Have the test resolve the jars itself at runtime from the `kettle.testRepo` + `kettle.version` system
   properties it already receives (the publish has run by then, because the test task `dependsOn` it).
2. Keep the configuration but give it a non-fatal fallback so store-time resolution cannot fail
   (e.g. an `isTransitive=false` detached resolution performed inside the test).
3. Restructure the test-repo publish into an included build, so the coordinate resolves before configuration
   of the consuming project completes.
Whichever is chosen, it must be verified by running `SbtToolClasspathIsolationProbeTest` for real (it is the
only consumer of `-Dkettle.consumerTool.classpath`), and by re-running
`./gradlew check --configuration-cache` in a FRESH worktree — not on the main checkout, whose
`build/kettle-test-repo` is already populated and therefore hides the failure.

## 2. The configuration cache is never reused across consecutive `check` runs

Carried forward from plan 45-03's SC4 measurement (`evidence/45-03-cc-reuse.txt`, `CC-RUN2-REUSED-CACHE: no`).
Every `check` republishes `dev.kettle:kettle-consumer` into `build/kettle-test-repo` as a unique timestamped
SNAPSHOT, rewriting the `maven-metadata.xml` that the stored entry fingerprinted, so run 2 recalculates the
task graph instead of reusing it.

**The two items share one root cause** — `:kettle-gradle-plugin:test` resolves `dev.kettle:kettle-consumer`
by coordinate from a repository that the same build's own publish tasks write at execution time. Item 1 is
that cycle's STORE half (the artifact is absent when the entry is written), item 2 its REUSE half (the
artifact's metadata changes after the entry is written). Plan 45-03 isolated the reuse half exactly right
but could not see the store half, because the main checkout it measured on always had a previously-published
`kettle-consumer` sitting in `build/kettle-test-repo`. Follow-up option 1 or 3 above would likely resolve
both halves together; option 2 addresses item 1 only.
