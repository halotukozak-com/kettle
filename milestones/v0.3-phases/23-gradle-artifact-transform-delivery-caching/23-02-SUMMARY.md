---
phase: 23-gradle-artifact-transform-delivery-caching
plan: 02
subsystem: testing
tags: [gradle, artifact-transform, gradle-testkit, scala-plugin, consumer-side-tasty, tasty-attribute, dependency-substitution]

requires:
  - phase: 23-gradle-artifact-transform-delivery-caching (plan 01)
    provides: "KettleConsumerGradlePlugin (dev.kettle.consumer) + KettleDerivedJarTransform + KettleConsumerSampleProject nested-GradleRunner fixture (full parameter surface, incl. overrideRuntimeClasspathAttribute) + publishing-chain fix"
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "kettle-consumer DerivedJarAssembler + ConsumerMain headless entry point"
provides:
  - "ConsumerTransformAcceptanceTest — DELIVER-01 + ROADMAP criterion 4's positive proof: real nested GradleRunner compileScala + real JVM execution to 8 + TASTY-attribute check on the resolved runtimeClasspath derived jar, GREEN on both Scala 3 matrix legs (3.3.8, 3.8.4)"
  - "ConsumerTransformSubstitutionControlTest — the dedicated substitution-not-prepend negative control: reverting the plugin's runtimeClasspath attribute request reverts resolution to the original un-derived jar"
affects: [23-03, 23-04, 23-05, phase-24]

tech-stack:
  added: []
  patterns:
    - "nested-GradleRunner acceptance test for the transform-delivery path: KettleConsumerSampleProject.write -> GradleRunner compileScala+kettleResolveRuntimeClasspath -> assert one *-kettle-derived.jar on the copied-out runtimeClasspath -> ZipFile ISO-8859-1 TASTY byte-scan on Money.class -> ScalaOracle.invokeObjectMethod against listOf(scalaClassesDir, derivedJar, kotlinStdlibJar)"
    - "attribute-driven-substitution negative control: KettleConsumerSampleProject.write(overrideRuntimeClasspathAttribute = true) re-requests dev.kettle.derived=false AFTER the plugin's apply(); assert the fixture dep reverts to its original jar name"

key-files:
  created:
    - "kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformAcceptanceTest.kt"
    - "kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformSubstitutionControlTest.kt"
  modified: []

key-decisions:
  - "The execute half reuses ONLY ScalaOracle.invokeObjectMethod (never ScalaOracle.compile / ConsumerJarOracle) — compilation must happen via the REAL nested Gradle compileScala task, mirroring ConsumerJarOracle.run's classpath composition listOf(scalaClassesDir, derivedJar, kotlinStdlibJar)"
  - "kotlinStdlibJar resolved via Class.forName(\"kotlin.jvm.internal.Intrinsics\").protectionDomain.codeSource.location — ScalaConsumerDependencyTest's own companion-object idiom (the transform's derived jar keeps the original plain-kotlinc .class files, which still call Intrinsics at execution time)"
  - "Acceptance test asserts EXACTLY ONE *-kettle-derived.jar on the resolved runtimeClasspath (filtered) — one entry per dependency, proving substitution not prepend (ROADMAP criterion 4's positive half)"
  - "Substitution control asserts the fixture dependency resolves to the exact original name kettle-dataenum-fixture-1.0.jar, not merely 'not derived' — the strongest form of 'reverted to the original jar'"

patterns-established:
  - "KettleConsumerSampleProject.scalaClassesDir's hardcoded build/classes/scala/main is CORRECT for Gradle 9.6.1's built-in scala plugin — verified by this plan, no helper fix needed"
  - "both-matrix-legs discipline for a transform-delivery acceptance test = two strictly-sequential ./gradlew invocations (-PscalaTestVersion=3.3.8 then 3.8.4), never concurrent (nested-GradleRunner concurrent-build hazard)"

requirements-completed: []

duration: ~35min
completed: 2026-09-06
---

# Phase 23 Plan 02: DELIVER-01 + ROADMAP Criterion 4 Acceptance (Both Legs) Summary

**A real nested `GradleRunner` build of a Scala 3 project applying `dev.kettle.consumer` + a normal `implementation(...)` of a plain-kotlinc (NOT Kettle-built) Kotlin jar has `compileScala` succeed, a real JVM execute the compiled program to `8` against the transform's substituted `runtimeClasspath` artifact, that artifact carry the `TASTY` class-file attribute, and a dedicated negative control prove the substitution is genuinely attribute-driven — all GREEN on both Scala 3 matrix legs.**

## Performance

- **Duration:** ~35 min
- **Completed:** 2026-09-06
- **Tasks:** 2
- **Files modified:** 2 (both created, 0 production)

## Accomplishments

- **`ConsumerTransformAcceptanceTest`** (one `@Test`) — DELIVER-01 + ROADMAP success criterion 4's positive half, end-to-end for the Gradle artifact-transform delivery path:
  1. `KettleConsumerSampleProject.write(projectDir)` then `GradleRunner ... withArguments("compileScala", "kettleResolveRuntimeClasspath", "--stacktrace").forwardOutput().build()`.
  2. `:compileScala` outcome `SUCCESS` inside the nested build.
  3. The copied-out `runtimeClasspath` contains **exactly one** `*-kettle-derived.jar` (filtered) — substitution, one entry per dependency, not a prepend.
  4. That jar's `kettle/dataenum/Money.class` bytes contain `"TASTY"` (ISO-8859-1 scan — the `KettleGradlePluginFunctionalTest` idiom).
  5. `ScalaOracle.invokeObjectMethod(listOf(scalaClassesDir, derivedJar, kotlinStdlibJar), "kettle.consumer.transform.TransformConsumer", "run")` returns `8` (`Money(5,"USD").copy(amount = 8)` pattern-matched back to `8`) — a real JVM executed the compiled Scala program against the derived jar.
  - **GREEN on `-PscalaTestVersion=3.3.8`** (`BUILD SUCCESSFUL in 43s`) **then `-PscalaTestVersion=3.8.4`** (`BUILD SUCCESSFUL in 24s`), run as two strictly-sequential invocations.
- **`ConsumerTransformSubstitutionControlTest`** (one `@Test`, single leg — a mechanism check) — ROADMAP criterion 4's "substitution, not prepend" clause, as a dedicated negative control independent of the positive path and a permanent regression guard for `23-RESEARCH.md` Pitfall 2:
  1. `KettleConsumerSampleProject.write(projectDir, overrideRuntimeClasspathAttribute = true)` — the generated build script re-requests `dev.kettle.derived = false` on `runtimeClasspath` **after** the plugin's own `apply()` requested `true` (last write on the same `Configuration` wins).
  2. `GradleRunner ... withArguments("kettleResolveRuntimeClasspath", "--stacktrace").build()` (no `compileScala` assertion — the override only touches `runtimeClasspath`).
  3. The fixture dependency resolves to `kettle-dataenum-fixture-1.0.jar` — the **original, un-derived** jar, **not** `*-kettle-derived.jar`. Reverting the attribute request reverts resolution to the original, proving the Task-1 substitution is attribute-driven, not a prepend or an always-on hack.
  - **GREEN.**
- Full `--tests "*ConsumerTransform*"` (acceptance + substitution control + 23-01's sanity probe, 3 tests) re-confirmed GREEN on **both** legs, strictly sequential.

## Observed facts (per `<output>` request)

- **Both legs' `BUILD SUCCESSFUL` lines:** `-PscalaTestVersion=3.3.8` → `BUILD SUCCESSFUL in 43s` (first acceptance run); `-PscalaTestVersion=3.8.4` → `BUILD SUCCESSFUL in 24s`. Full-pattern reruns: 3.3.8 `BUILD SUCCESSFUL in 37s`, 3.8.4 `BUILD SUCCESSFUL in 30s`.
- **Resolved derived-jar file name observed:** `kettle-dataenum-fixture-1.0-kettle-derived.jar` (input `kettle-dataenum-fixture-1.0.jar`).
- **Executed value:** `8` — identical on both legs (`Money(5,"USD").copy(amount = 8)` → `case Money(amount, _) => amount`).
- **Negative control's observed reverted file name:** `kettle-dataenum-fixture-1.0.jar` (the original, un-derived jar).
- **`KettleConsumerSampleProject.scalaClassesDir`** (`build/classes/scala/main`) matched the actual `compileScala` output directory on Gradle 9.6.1 — the planning-time assumption held, no helper fix required.

## Task Commits

1. **Task 1: ConsumerTransformAcceptanceTest — both legs, compile + execute + TASTY attribute** — `a499b61` (test)
2. **Task 2: ConsumerTransformSubstitutionControlTest — proving substitution, not prepend** — `db3fa8c` (test)

**Plan metadata:** _this commit_ (docs)

## Files Created/Modified

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformAcceptanceTest.kt` — the DELIVER-01 + criterion-4 positive acceptance test, both matrix legs
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformSubstitutionControlTest.kt` — the substitution-not-prepend negative control

## Decisions Made

See frontmatter `key-decisions`. In short: (1) reuse only `ScalaOracle.invokeObjectMethod` for the execute half — compilation must be the real nested Gradle `compileScala`; (2) `kotlinStdlibJar` via `Class.forName("kotlin.jvm.internal.Intrinsics")…codeSource`; (3) assert exactly one `*-kettle-derived.jar` (filtered) for the positive proof; (4) assert the exact original jar name for the negative control.

## Deviations from Plan

None - plan executed exactly as written. Both test classes compiled and passed on the first run; the one planning-time unverified assumption (`scalaClassesDir` = `build/classes/scala/main`) turned out correct.

## Issues Encountered

None.

## Production-Code Boundary

`git status --porcelain` on `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-consumer` `src/main` — EMPTY throughout. `git diff --stat` on the frozen trio's `src/main` — EMPTY. Only two new test files were added.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- DELIVER-01 and ROADMAP success criterion 4 now hold with automated, both-legs, real-Gradle, real-JVM evidence. `.planning/REQUIREMENTS.md` is deliberately **not** ticked (`requirements: []` — DELIVER-01/02/03 tick only in 23-05).
- `ConsumerTransformAcceptanceTest` + `ConsumerTransformSubstitutionControlTest` are permanent regression guards the 23-03 (DELIVER-02 caching) and 23-04 (DELIVER-03 purity gate) plans build alongside, unmodified.
- 23-03 must run strictly after this plan (concurrent nested-`GradleRunner` hazard).
- Still open (carried from 23-01's scope-boundary note): the real-`kotlin-stdlib`-on-classpath transform-cost question — this fixture's only `implementation` dependency is the plain fixture jar itself.

---
*Phase: 23-gradle-artifact-transform-delivery-caching*
*Completed: 2026-09-06*

## Self-Check: PASSED

- Both created test files exist on disk; `23-02-SUMMARY.md` exists.
- Commits `a499b61` (Task 1) and `db3fa8c` (Task 2) present in `git log`.
- `git status --porcelain` on `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-consumer` `src/main` — EMPTY.
- `.planning/REQUIREMENTS.md` untouched (`requirements: []`).
- `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformAcceptanceTest*"` GREEN on `-PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.8.4` (strictly sequential).
- `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformSubstitutionControlTest*"` GREEN.
- `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransform*"` GREEN on both legs (3 tests each).
