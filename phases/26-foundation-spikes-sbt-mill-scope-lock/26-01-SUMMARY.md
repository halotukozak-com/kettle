---
phase: 26-foundation-spikes-sbt-mill-scope-lock
plan: 01
subsystem: testing
tags: [sbt, mill, coursier, junit5, gradle, processbuilder, spike-harness]

# Dependency graph
requires:
  - phase: 25-shared-consumer-support-extraction
    provides: "kettle-consumer-support (KotlinJarClassifier + DerivedJarCache), kettle-consumer's frozen ConsumerMain CLI contract, kettle.testRepo publishing infrastructure"
provides:
  - "ExternalLauncher: ProcessBuilder-only real-sbt/real-mill runner with per-run sbt.global.base/sbt.boot.directory/sbt.ivy.home/COURSIER_CACHE/MILL_HOME/XDG_CACHE_HOME isolation, 10-minute timeout, assumeLauncherPresent as the only sanctioned skip"
  - "SbtScratchProject: writeIsolationProbe (hidden 'kettle-tool' Ivy config + forked ConsumerMain), writePluginShell, writeConsumerWithPlugin, writeShadowRepoProbe writers"
  - "MillScratchProject: writeRunClasspathOverride templating both Mill 0.12 (build.sc) and 1.x (build.mill) runClasspath-override idioms"
  - "LocalMavenRepoFixture: file:// Maven repo publisher with MATCHING/MISMATCHED/NONE checksum modes + in-JVM marker-jar builder"
  - "kettleConsumerTool ground-truth resolvable configuration + kettle.consumerTool.classpath system property"
  - "four new kettle-gradle-plugin:test system properties: kettle.sbtLauncher, kettle.millLauncher, kettle.spikeEvidence.dir, junit.jupiter.execution.parallel.enabled=false"
  - "measured baseline: sbt launcher 1.10.7 (bootstraps Scala 2.12.20 for itself), mill 0.12.5, both real and working in this environment"
affects: [26-02-tool-classpath-isolation, 26-03-sbt-major-split, 26-04-shadow-repo-and-mill, 26-05-verdict, 27-sbt-delivery, 28-mill-delivery]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "ProcessBuilder-only external-tool driver (java.lang.ProcessBuilder, never scala.sys.process/Runtime.exec), combined stdout+stderr read fully before waitFor to avoid buffer deadlock"
    - "Per-run isolation dirs (gb/boot/ivy/csr/millhome/xdg under a @TempDir) so no probe run shares sbt boot state, ivy home, coursier cache, or Mill daemon/home with another"
    - "assumeTrue reserved exclusively for 'launcher binary genuinely absent'; a launcher that runs and fails returns a failing LaunchResult with full captured output, asserted on directly -- never swallowed"
    - "sbt hidden Ivy configuration (config(\"kettle-tool\").hide) as the detachedConfiguration analogue -- resolves into a scope nothing on Compile/Runtime extends"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtScratchProject.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillScratchProject.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/LocalMavenRepoFixture.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SpikeHarnessSmokeTest.kt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/README.md
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-01-sbt-harness-smoke.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-01-mill-version.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-01-loud-failure-control.txt
  modified:
    - kettle-gradle-plugin/build.gradle.kts

key-decisions:
  - "Rule 1 bug fix: the plan's verbatim blocker-fix text added ONLY a kettle-test-repo maven{} project-level repositories block; measured directly that Gradle's 'a project declares repositories, effectively ignoring settings repositories' behavior then broke compileKotlin itself (kotlin-stdlib/kotlin-gradle-plugin-api unresolvable) -- mavenCentral() was added alongside it so the project-level block is a strict superset of the inherited settings-level resolution, not a narrowing of it"
  - "MONEY_INTEROP_ACCESSOR = getAmount() confirmed via javap against the real dataEnumSealedFixture jar (kettle-testkit:dataEnumSealedFixtureJar), not guessed"
  - "sbt launcher 1.10.7 bootstraps its OWN runtime on Scala 2.12.20 while running a scalaVersion=3.8.4 scratch project -- these are independent axes (sbt's own implementation language vs. the project's build-definition/source language) and both were observed working together without conflict"

patterns-established:
  - "Wave-0 harness-first spike structure: build+prove the external-tool driver and scratch-project writers in one plan before any measurement probe (26-02/03/04) is built on top of them, mirroring ConsumerTransformSanityProbeTest's Phase 23 precedent"

requirements-completed: []

# Metrics
duration: 27min
completed: 2026-09-07
---

# Phase 26 Plan 01: Spike Harness Foundation Summary

**ProcessBuilder-only sbt/Mill launcher wrapper + scratch-project writers + local Maven repo fixture, proven against REAL sbt 1.10.7 and REAL Mill 0.12.5 in one green smoke test before any measurement probe is built on top of it**

## Performance

- **Duration:** 27 min
- **Started:** 2026-09-07T09:33:00+02:00 (approx.)
- **Completed:** 2026-09-07T10:00:32+02:00
- **Tasks:** 3/3 completed
- **Files modified:** 1 (`kettle-gradle-plugin/build.gradle.kts`); 8 created (5 Kotlin source + 3 evidence/placeholder)

## Accomplishments
- `ExternalLauncher` genuinely drives the real `/opt/homebrew/bin/sbt` and `/opt/homebrew/bin/mill` launchers via `ProcessBuilder`, each run isolated with fresh `sbt.global.base`/`sbt.boot.directory`/`sbt.ivy.home`/`COURSIER_CACHE`/`MILL_HOME`/`XDG_CACHE_HOME` directories under a `@TempDir` — no probe run can leak state into another.
- `SbtScratchProject` writes all four scratch sbt builds 26-02/03/04 need (hidden-Ivy-config isolation probe + forked `ConsumerMain`, sbt-major plugin shell, cross-suffix plugin consumer, shadow-repo probe); `MillScratchProject` templates both the Mill 0.12 and 1.x `runClasspath`-override idioms.
- `LocalMavenRepoFixture` hand-publishes Maven-layout jars with correct (or deliberately incorrect) `.sha1`/`.md5` sidecars, and can compile byte-divergent same-FQN jars in-JVM via `javax.tools`.
- `SpikeHarnessSmokeTest` (4 tests, all green on first real run): real sbt resolved `kettle-dataenum-fixture-1.0.jar` off a `file://` repo and reported it on `Compile/fullClasspath`; real Mill reported `0.12.5`; a MISMATCHED-mode publication was proven to carry the ORIGINAL jar's SHA-1, not the actually-published SHADOW bytes' own; a bogus sbt command failed with non-blank captured output while a genuinely-unset launcher property correctly resolved to `null`.
- Fixed a real (measured, not theoretical) blocker in the plan's own verbatim blocker-fix text: see Deviations.

## Task Commits

1. **Task 1: Wire the spike test-task system properties and write ExternalLauncher** - `d058be2` (feat)
2. **Task 2: Write SbtScratchProject and MillScratchProject** - `fe1fa5a` (feat)
3. **Task 3: Write LocalMavenRepoFixture and prove the harness drives real sbt and real mill** - `c8ef569` (test)

**Plan metadata:** (this commit, following SUMMARY.md creation)

## Files Created/Modified
- `kettle-gradle-plugin/build.gradle.kts` — new project-level `repositories { mavenCentral(); maven(kettle-test-repo) }`, new `kettleConsumerTool` resolvable configuration (ground truth `dev.kettle:kettle-consumer` classpath), four new `tasks.test` system properties (`kettle.sbtLauncher`, `kettle.millLauncher`, `kettle.spikeEvidence.dir`, `junit.jupiter.execution.parallel.enabled=false`) plus the `kettle.consumerTool.classpath` jvm argument provider
- `.../spike/ExternalLauncher.kt` — the only subprocess-spawning point in Phase 26; `runSbt`/`runMill`/`launcherOrNull`/`assumeLauncherPresent`/`isolationRoot`/`recordEvidence`/`consumerToolClasspath`
- `.../spike/SbtScratchProject.kt` — `writeIsolationProbe`, `writePluginShell`, `writeConsumerWithPlugin`, `writeShadowRepoProbe`; `MONEY_INTEROP_ACCESSOR = "getAmount()"` measured off the real fixture jar
- `.../spike/MillScratchProject.kt` — `writeRunClasspathOverride` for both `build.sc` (0.12) and `build.mill` (1.x)
- `.../spike/LocalMavenRepoFixture.kt` — `publishJar`, `buildMarkerJar`, `sha256`/`sha1`
- `.../spike/SpikeHarnessSmokeTest.kt` — the 4-test Wave-0 combined sanity probe
- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/` — `README.md` placeholder + 3 committed real-tool-output captures

## Decisions Made
- Kept `mavenCentral()` alongside the plan-specified `kettle-test-repo` maven repo in the new project-level `repositories {}` block (Rule 1 fix — see Deviations); this is the only place the plan's verbatim text needed correction.
- `MONEY_INTEROP_ACCESSOR` measured via `javap` rather than assumed, per the plan's own explicit instruction.
- No probe-specific logic (isolation-leak grep, major-split compile, shadow-repo checksum measurement) was built in this plan — strictly Wave-0 harness + smoke proof, as scoped.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] The plan's verbatim `repositories {}` blocker-fix text was itself incomplete and broke `compileKotlin`**
- **Found during:** Task 1, first `./gradlew :kettle-gradle-plugin:compileTestKotlin` run
- **Issue:** The plan (already carrying one plan-checker blocker fix) specified adding only a `maven { url = ...kettle-test-repo... }` project-level `repositories {}` block. Measured directly: declaring ANY project-level `repositories {}` makes Gradle ignore ALL settings-level `dependencyResolutionManagement` repositories for that project ("The project declares repositories, effectively ignoring the repositories you have declared in the settings") — not just add to them. This broke `:kettle-gradle-plugin:compileKotlin` itself with `Could not find org.jetbrains.kotlin:kotlin-stdlib:2.4.0` / `kotlin-gradle-plugin-api:2.4.0`, since those Maven-Central coordinates were no longer reachable through any repository the project could see.
- **Fix:** Added `mavenCentral()` inside the same project-level `repositories {}` block, alongside the `kettle-test-repo` maven entry, making the new block a strict superset of what settings-level resolution provided rather than a narrowing of it (exactly the same precedent `KettleConsumerSampleProject.kt`'s own comment already documents for its nested `GradleRunner` fixture builds).
- **Files modified:** `kettle-gradle-plugin/build.gradle.kts`
- **Verification:** `./gradlew :kettle-gradle-plugin:compileTestKotlin` → BUILD SUCCESSFUL; `./gradlew :kettle-gradle-plugin:dependencies --configuration kettleConsumerTool` → `dev.kettle:kettle-consumer:0.1.0-SNAPSHOT` resolved with its full real transitive tree (asm, kotlin-metadata-jvm, kettle-metadata-frontend, etc.), no `FAILED` entries
- **Committed in:** `d058be2` (Task 1 commit)

**2. [Rule 1 - Bug] Two doc-comment strings accidentally matched the plan's own forbidden-pattern greps**
- **Found during:** Task 1/Task 2 self-verification against the plan's acceptance-criteria grep commands
- **Issue:** KDoc prose literally containing the backtick-quoted strings `scala.sys.process` (in `ExternalLauncher.kt`'s class doc) and `import sbt.*` (in `SbtScratchProject.kt`'s `writePluginShell` doc, explaining why the underscore-import form is required) tripped the acceptance criteria's `grep -c` checks meant to catch those patterns in *code*, not documentation.
- **Fix:** Reworded both doc comments to describe the same fact without using the exact literal substring (e.g. "the sbt-idiomatic `sys.process` shim" instead of `scala.sys.process`; "the Scala-3-only wildcard-import syntax" instead of `import sbt.*`).
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt`, `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtScratchProject.kt`
- **Verification:** both greps now print `0` as required
- **Committed in:** `d058be2`, `fe1fa5a` (part of the respective task commits)

---

**Total deviations:** 2 auto-fixed (1 bug in the plan's own blocker-fix text, 1 doc-comment/grep false-positive cleanup)
**Impact on plan:** Both fixes were necessary for the plan's own stated acceptance criteria to pass; no scope creep, no architectural change, no production code touched.

## Issues Encountered
None beyond the two auto-fixed deviations above. All four `SpikeHarnessSmokeTest` tests passed on the first real run against the actual installed `sbt`/`mill` binaries — no flakiness, no retries needed.

## User Setup Required
None — no external service configuration required. `sbt` and `mill` were already installed on this machine (`/opt/homebrew/bin/sbt`, `/opt/homebrew/bin/mill`); no new tool installation was needed.

## Next Phase Readiness

**Measured baseline for 26-02/03/04 and the closing verdict:**
- **sbt launcher driven:** `1.10.7` (the installed launcher, per `SbtScratchProject.DEFAULT_SBT_1X`). It bootstraps its OWN implementation on Scala `2.12.20` while compiling a `scalaVersion := "3.8.4"` scratch project — these are independent axes and both worked together without conflict in this environment.
- **Mill version driven:** `0.12.5` real output: `Mill Build Tool version 0.12.5 / Java version: 21.0.10.../ OS name: "Mac OS X"`.
- **Toolchain download:** the isolated per-run `sbt.boot.directory`/`sbt.ivy.home`/`COURSIER_CACHE` meant every sbt invocation re-fetched its own boot components and dependencies from scratch (no shared warm cache across probe runs by design). All four `SpikeHarnessSmokeTest` tests together (including Gradle's own publish/compile overhead) completed in **1m 25s** — well under the 10-minute per-run timeout — so first-run bootstrap cost in this environment is modest, not the multi-minute cost 26-RESEARCH.md flagged as a possibility. No download failures were observed.
- **`kettle.dataenum.Money` Java-interop accessor:** confirmed via `javap` as `getAmount()` (also `getCurrency()`, `component1()`/`component2()`, `copy(...)`) — recorded as `SbtScratchProject.MONEY_INTEROP_ACCESSOR`.
- **Whether sbt resolved anything out of `kettle.testRepo` yet:** NOT YET MEASURED. This smoke test's sbt build declares `"kettle-test-repo" at <kettleTestRepoUri>` as an `externalResolvers` entry and can resolve `dev.kettle:kettle-consumer` into the hidden `KettleTool` config, but the smoke test's `export Compile / fullClasspath` command never touches that hidden config (`show kettleToolClasspath` / `kettleDerive` were not invoked here — that is explicitly 26-02's FC-1.2/FC-1.3 job, not Wave 0's). Whether sbt/coursier can resolve a Gradle-published UNIQUE-VERSIONED snapshot (`kettle-consumer-0.1.0-<timestamp>-<n>.jar` + `maven-metadata.xml`) from a `file://` repo remains an open, unmeasured question for 26-02 to answer — `SbtScratchProject.writeIsolationProbe`'s `fallbackToolJars` parameter (backed by `kettleConsumerTool.asPath`, wired in Task 1) exists specifically as the documented fallback if that resolution fails.
- **Flags changed from the 26-RESEARCH.md text:** none. Every isolation flag (`-Dsbt.global.base`, `-Dsbt.boot.directory`, `-Dsbt.ivy.home`, `COURSIER_CACHE`, `-Dsbt.color=false`, `-Dsbt.supershell=false`, `-Dsbt.ci=true`, `-batch`) worked exactly as documented on the first real run; no captured error forced a deviation from the researched command shape.
- Full `:kettle-gradle-plugin:test` green: 30 pre-existing consumer-transform tests + 4 new spike tests = 34 tests, 0 failures, 0 errors. Frozen six-module `src/main` boundary (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer`/`kettle-consumer-support`) plus `kettle-gradle-plugin/src/main` byte-unchanged (confirmed via `git status --porcelain` against all seven paths, empty). `.planning/REQUIREMENTS.md` untouched.
- 26-02 (tool-classpath isolation), 26-03 (sbt major split), and 26-04 (shadow repo + Mill) can now build directly on `ExternalLauncher`, `SbtScratchProject`, `MillScratchProject`, and `LocalMavenRepoFixture` without re-deriving any harness plumbing.

---
*Phase: 26-foundation-spikes-sbt-mill-scope-lock*
*Completed: 2026-09-07*

## Self-Check: PASSED

All 9 created files verified present on disk; all 3 task commit hashes (`d058be2`, `fe1fa5a`, `c8ef569`) verified present in `git log --all`.
