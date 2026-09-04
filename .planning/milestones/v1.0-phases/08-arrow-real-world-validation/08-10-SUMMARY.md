---
phase: 08-arrow-real-world-validation
plan: 10
subsystem: testing
tags: [gradle, jar, scalac, tasty, arrow-01, real-world-validation]

# Dependency graph
requires:
  - phase: 08-arrow-real-world-validation
    provides: "08-01's KettleEmittedClasspath/KettleCompilation infrastructure (referenced conceptually, not directly used -- this plan needed a real Gradle jar, not an in-process classes directory)"
  - phase: 08-arrow-real-world-validation
    provides: "08-05's MODULE_FACADE runtime backing (real MODULE$ + thin-forwarder bytecode for every object/$package facade) -- the concrete mechanism that makes a real consumer's manhattan()/describe() calls executable rather than NoSuchFieldError: MODULE$"
  - phase: 08-arrow-real-world-validation
    provides: "08-06's applied-generics/method-type-parameter mapper gates (not directly exercised by this plan's small fixture, but confirms the same kettle-gradle-plugin harness this plan extends stayed green throughout Phase 8)"
provides:
  - "ScalaConsumerDependencyTest: the only test in the repository that puts a real, Gradle-built, packaged JAR on a real scalac classpath -- ARROW-01's literal 'add a Kotlin library built with Kettle as a dependency' wording, proven end-to-end (real kotlinc -> real kettleAttachTastyMain Gradle task -> real jar task -> real scalac typecheck under -Werror -> real JVM execution) with a genuine no-Java-interop-fallback negative control (same consumer, same jar, .tasty entries stripped, fails to compile)"
  - "kettle-gradle-plugin's test task now resolves kettle-testkit and a matrix-pinned Scala 3 scalaOracle, matching kettle-compiler-plugin's/kettle-testkit's own wiring verbatim"
  - "KettleSampleProject extended with Library.kt (a case class, an extension function, a top-level function) and a jarFile() helper, reused by both this plan's new test and the pre-existing TYPE-01 functional test"
affects: [08-11]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A companion-object `by lazy` shared Gradle build (one real GradleRunner `jar` invocation for the whole test class) rather than a per-@Test build, since the Gradle build itself is the expensive part and is otherwise identical across all five tests"
    - "jarFile() globs for the single *.jar under build/libs rather than hardcoding a version-qualified name, so it stays correct regardless of whether the sample project's build.gradle.kts template ever gains an explicit `version`"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ScalaConsumerDependencyTest.kt
  modified:
    - kettle-gradle-plugin/build.gradle.kts
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleSampleProject.kt

key-decisions:
  - "Deviated from the plan's literal 'version = \"0.1.0\"' instruction: added base { archivesName.set(\"kettle-sample\") } but deliberately did NOT set an explicit project version, because doing so would rename the jar to kettle-sample-0.1.0.jar and break KettleGradlePluginFunctionalTest's own already-passing, must-keep-passing 'the assembled jar carries the tasty files alongside the class files' test, which hardcodes build/libs/kettle-sample.jar. The archive name was already deterministic via the fixed rootProject.name; jarFile() globs for the jar either way, so it is robust to both."

requirements-completed: []  # ARROW-01 deliberately left [ ] Pending -- only 08-11 may tick ARROW IDs

# Metrics
duration: ~95min (including two long waits for 08-08's concurrent in-flight work in the shared checkout to stabilize before a clean full-gate run could be captured)
completed: 2026-08-28
---

# Phase 8 Plan 10: Real Gradle-Built JAR on a Real scalac Classpath (ARROW-01 Evidence) Summary

**`ScalaConsumerDependencyTest` puts a real, Gradle-built, packaged Kotlin JAR on a real `scalac` classpath for the first time in this repository -- typechecked under `-Werror`, EXECUTED on a real JVM returning exactly `"3/-4|7|point"`, and proven load-bearing by a negative control where the same consumer against the same jar with its `.tasty` entries stripped genuinely fails to compile.**

## Performance

- **Duration:** ~95 min (includes ~35 min of blocked-and-waiting time while 08-08, running in the same wave against the same shared checkout, landed ArrowOptionAcceptanceTest/ArrowEitherAcceptanceTest/ArrowIorAcceptanceTest concurrently -- two of this plan's full-gate attempts failed with the exact `NoSuchFileException` / test-results corruption 08-05-SUMMARY.md already documented as the signature of two concurrent Gradle builds writing to the same module's `build/test-results` directory)
- **Completed:** 2026-08-28
- **Tasks:** 4 (3 code tasks + 1 verification-only gate task)
- **Files modified:** 3 (2 modified, 1 created)

## Accomplishments

- `kettle-gradle-plugin/build.gradle.kts` now resolves `kettle-testkit` (test-only) and a matrix-pinned
  `scalaOracle` configuration (`org.scala-lang:scala3-compiler_3`/`scala3-library_3` at `scalaTestVersion`),
  wired identically to `kettle-compiler-plugin`'s own copy -- every pre-existing publish-task `dependsOn`
  and system property (`kettle.testRepo`/`kettle.version`/`kettle.kotlinVersion`) is untouched.
  `maxHeapSize = "4g"` added since this task now runs a real Gradle build AND an in-process `scalac`.
- `KettleSampleProject` gained `Library.kt` (a case class `Point`, an extension function
  `Point.manhattan()`, and a top-level `describe(Point)` function) -- shapes chosen specifically because
  Java classfile interop reading the same jar could not supply them to Scala 3 (a real `unapply` in TASTY
  for pattern-match binding; the TASTY `EXTENSION` flag for dot-syntax). `Widget.kt`/`Greeter.kt`/`Solo.kt`
  and every existing `KettleGradlePluginFunctionalTest` assertion are untouched. Also added `JAR_DIR` and
  `jarFile(projectDir)` to locate the assembled artifact.
- `ScalaConsumerDependencyTest` (5 tests, both matrix legs, all passing on the FIRST execution attempt with
  zero fixture corrections):
  1. the built jar contains `Point.class`/`Point.tasty`/`Point$.class` (runtime-backed module) and the
     `Library$package.tasty` facade, with zero `.kettle-backing` sidecar entries.
  2. a real `scalac` typechecks a Scala 3 consumer under `-Werror` that exercises a case-class `apply`, a
     pattern match with binding (`unapply`), an extension method with dot-syntax, and a top-level function.
  3. the consumer EXECUTES on a real JVM via `ScalaOracle.invokeObjectMethod`, returning exactly
     `"3/-4|7|point"`.
  4. the no-Java-interop-fallback negative control: the SAME consumer against the SAME jar with its
     `.tasty` entries stripped (a `ZipInputStream` -> `ZipOutputStream` copy) FAILS to compile.
  5. the control-for-the-control: the stripped jar still contains its class files.
- Full five-module downstream gate (`kettle-model:test`, `kettle-model:checkModelPurity`,
  `kettle-mapper:test`, `kettle-tasty-emitter:test`, `kettle-compiler-plugin:test`,
  `kettle-gradle-plugin:test`) green on both matrix legs (3.3.8: `BUILD SUCCESSFUL` in 6m 26s, 46 tasks, 0
  `FAILED`; 3.8.4: `BUILD SUCCESSFUL` in 6m 26s, 46 tasks, 0 `FAILED`), captured with a real blocking wait
  after clearing stale `build/test-results`/`build/reports` per 08-05-SUMMARY.md's own documented
  remediation.

## Task Commits

Each task was committed atomically:

1. **Task 1: Wire kettle-testkit and the Scala oracle into kettle-gradle-plugin's test task** - `f4caa1c` (chore)
2. **Task 2: Extend KettleSampleProject with a jar-producing, TASTY-only-consumable library** - `a026b65` (feat)
3. **Task 3: ScalaConsumerDependencyTest — jar on the classpath, typechecked, executed, with a stripped-TASTY control** - `c24fe8a` (test)
4. **Task 4: Full downstream gate on both matrix legs** - verification-only, `<files>none</files>` per the plan; no commit produced (see this SUMMARY + plan metadata commit for the record)

## Files Created/Modified

- `kettle-gradle-plugin/build.gradle.kts` - `scalaTestVersion`/`scalaOracle` wiring, `kettle-testkit` testImplementation, `maxHeapSize = "4g"`
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleSampleProject.kt` - `Library.kt` fixture source, `JAR_DIR`/`jarFile()`, deterministic `archivesName`
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ScalaConsumerDependencyTest.kt` - the 5-test ARROW-01 evidence class

## Decisions Made

See `key-decisions` in frontmatter. The load-bearing one: skipped the plan's literal `version = "0.1.0"`
instruction because it would have renamed the jar and broken `KettleGradlePluginFunctionalTest`'s own
already-passing, must-keep-passing jar-name assertion -- real, already-verified test behavior overrides a
plan's literal text per this project's own deviation discipline (Rule 1). `jarFile()` globs for the jar
rather than hardcoding either name, so the decision has no downstream cost.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Did not set an explicit `version` in the generated sample project's build.gradle.kts**
- **Found during:** Task 2 (extending `KettleSampleProject`)
- **Issue:** The plan's literal text asks for `version = "0.1.0"` alongside `base { archivesName.set("kettle-sample") }` "so the jar name is deterministic." Setting a real version renames the assembled jar to `kettle-sample-0.1.0.jar`. `KettleGradlePluginFunctionalTest`'s pre-existing "the assembled jar carries the tasty files alongside the class files" test hardcodes `build/libs/kettle-sample.jar` and is required by this same plan's own Task 2 acceptance criteria to keep passing.
- **Fix:** Added `base { archivesName.set("kettle-sample") }` (harmless/redundant, since `rootProject.name` already fixes the archive base name) but omitted the `version` line. The jar was already deterministically named `kettle-sample.jar` because the project's `version` defaults to Gradle's `"unspecified"`, which the `jar` task omits from the archive file name.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleSampleProject.kt`
- **Verification:** `KettleGradlePluginFunctionalTest` (all 5 tests, including the jar-name assertion) passes; `ScalaConsumerDependencyTest`'s `jarFile()` finds the jar via a glob, not a hardcoded name, so it works regardless.
- **Committed in:** `a026b65` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 bug/Rule 1).
**Impact on plan:** No scope change -- both this plan's own new test and the pre-existing TYPE-01 functional test pass; the jar is still deterministically named, just without an explicit version bump that would have been actively harmful.

## Issues Encountered

**Full downstream gate contention with 08-08 (same wave, parallel execution in the same shared checkout,
not a worktree):** the first two attempts at Task 4's full gate on the 3.3.8 leg failed --

1. First attempt: `ArrowOptionAcceptanceTest` (08-08's own new test, not in this plan's `files_modified`)
   failed with `dotty.tools.dotc.core.MissingType: Cannot resolve reference to type kotlin.type.Function1`.
   This was 08-08's own in-flight, uncommitted work mid-fix, not caused by anything in this plan.
2. Second attempt (after waiting for 08-08 to commit a fix): failed with
   `java.nio.file.NoSuchFileException: .../kettle-compiler-plugin/build/test-results/test/binary/in-progress-results-generic.bin`
   -- the exact signature 08-05-SUMMARY.md already documented for two concurrent Gradle builds writing to
   the same module's test-results output, confirming 08-08 had started another `kettle-compiler-plugin:test`
   run (its own Task 3/4 verification for `ArrowEitherAcceptanceTest`/`ArrowIorAcceptanceTest`) while this
   plan's gate was still running.

Resolved by polling (`ps aux | grep GradleWorkerMain`, `git status`/`git log`) until 08-08 reached a fully
stable, idle state (its `08-08-SUMMARY.md` committed, zero active Gradle worker processes), then clearing
`*/build/test-results`/`*/build/reports` for every module in the gate and re-running solo with
`--no-build-cache`, exactly matching 08-05-SUMMARY.md's own documented remediation. Both legs then passed
cleanly on the first retry. This is now the THIRD plan in this project (after 08-05's own closing session)
to hit this exact concurrency hazard -- reinforcing the standing lesson that no two full downstream gates
should run concurrently against the same (non-worktree) checkout, even when the two plans' own
`files_modified` lists are disjoint, because the shared `build/` output directories are not.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- ARROW-01 deliberately remains `[ ]` Pending in `.planning/REQUIREMENTS.md` -- only `08-11` may tick ARROW
  IDs, per this project's established multi-plan bookkeeping discipline (STATE.md's own recorded
  Phase-4/Phase-5 lesson about ticking multi-plan requirements too early).
- `ScalaConsumerDependencyTest` gives `08-11` (the phase-closing plan) direct, real-jar-on-classpath
  evidence for ARROW-01's literal wording, alongside `08-08`/`08-09`'s Arrow-specific evidence for ARROW-02
  and whatever ARROW-03 test-coverage plan follows.
- No blockers for any later plan: the full five-module downstream gate is green on both matrix legs as of
  this plan's own closing state, with 08-08's concurrent work (now merged into the same shared history)
  included in that same green run.

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-28*
