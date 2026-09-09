---
phase: 28-mill-delivery
plan: 05
subsystem: build-tooling
tags: [mill, scala3, kotlin-interop, arrow, rung-3-acceptance]

# Dependency graph
requires:
  - phase: 28-mill-delivery
    plan: 02
    provides: "KettleClasspathOverride.substitute (real classify/cache/derive/substitute mechanism), KettleModule.compileClasspath/.runClasspath, MillPluginFixture.writeConsumer"
  - phase: 28-mill-delivery
    plan: 04
    provides: "MILL-02 MEASURED PASS + per-jar cache-granularity decision (Rung 1, monolithic retained) -- this plan's Arrow topology (multiple sibling derived jars in one Task) is interpreted directly against that baseline, no new caching-mechanism work owed"
provides:
  - "MILL-03, MEASURED PASS: real published io.arrow-kt:arrow-core-jvm:2.2.3, consumed through ONLY the KettleModule mixin, resolves via Mill's own coursier resolver with zero Kettle involvement in Arrow's own build"
  - "A TASTY-carrying derived Arrow jar on BOTH compileClasspath and runClasspath (each .dest-rooted, original arrow-core-jvm-2.2.3.jar absent from both, zero tool-denylist entries), kotlin-stdlib byte-identical pass-through (SHA-256 match)"
  - "A real forked JVM (probe.run) printing KETTLE-MILL-ARROW= + the exact shared ARROW_EXPECTED_RUN_OUTPUT string -- byte-identical to the v1.2 Gradle and Phase 27 sbt precedents"
  - "28-05-mill03-arrow.txt -- the committed evidence 28-06's gate cites for MILL-03"
  - "All three of Phase 28's requirement bars (MILL-01/02/03) now have real, measured PASS evidence on disk -- 28-06 can tick all three against citations, not re-derive anything"
affects: [28-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Arrow's own dependency siblings (arrow-atomic-jvm, arrow-annotations-jvm, arrow-exception-utils-jvm) all classify as 'derived' under Mill, matching the sbt precedent's own recorded map from 27-04 -- consistent classifier behavior across both delivery mechanisms, not a Mill-specific quirk"
    - "Zero 'Kettle: skipped' lines appeared in this run -- the classpath-roots gap (24-03/27-04's own prior finding) did not recur for Mill; ConsumerMain's roots already carry every Arrow sibling and kotlin-stdlib correctly"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginArrowValidationTest.kt
    - .planning/phases/28-mill-delivery/evidence/28-05-mill03-arrow.txt
  modified:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginFixture.kt

key-decisions:
  - "arrowCoordinate resolved: io.arrow-kt:arrow-core-jvm:2.2.3 (the plain io.arrow-kt:arrow-core:2.2.3 fallback was never needed -- Mill's coursier resolver accepted the JVM-suffixed coordinate directly on the first attempt, same coordinate Gradle itself variant-selects to and the same one SBT-04 already used)."
  - "Arrow sibling derive-vs-passthrough map is IDENTICAL between Mill and the Phase 27 sbt precedent: {arrow-atomic-jvm=derived, arrow-annotations-jvm=derived, arrow-exception-utils-jvm=derived} on both compileClasspath and runClasspath -- no delivery-mechanism-specific divergence in classifier behavior."
  - "No executed-surface narrowing was needed -- Arrow's full Either/Option/Ior exhaustive-matching, declaration-site-variance, and swap() surface compiled and executed unmodified, exactly as the Gradle/sbt precedents already proved for the frozen engine."

requirements-completed: []  # 28-05 carries requirements: [] -- MILL-01/02/03 tick in the phase-closing plan (28-06)

# Metrics
duration: ~1h10min (including two rate-limit-death recoveries and 4 rounds of environmental-hang cleanup during the mandatory full-suite verification)
completed: 2026-09-09
---

# Phase 28 Plan 05: MILL-03 Arrow acceptance -- real Central Arrow, derived on both targets, executed on a real JVM Summary

**Proved MILL-03 for real: a genuinely published `io.arrow-kt:arrow-core-jvm:2.2.3`, touched by nothing but the `KettleModule` mixin's one header-import line, resolves through Mill's own coursier, gets substituted for a TASTY-carrying derived jar on both classpaths, and executes on a real forked JVM to print the exact string the already-shipped Gradle and sbt delivery paths produce -- closing the last of Phase 28's three requirement bars.**

## Performance

- **Task 1 (Arrow scratch-consumer writer):** committed `cd3a824` in a prior session segment.
- **Task 2 (MILL-03 acceptance test + evidence):** test authored and evidence recorded in a prior session segment (`28-05-mill03-arrow.txt`, `Sep 8 21:32`); the plan's own mandatory closing verification step (`--tests "dev.kettle.gradle.spike.*"`) then hung on an unrelated Phase 27 test and outlived two rate-limit deaths of the executing agent before I completed it directly.
- **Real wall-clock cost of `MillPluginArrowValidationTest` alone:** ~9-10 min real Mill subprocess time (4 sequential `--no-daemon` invocations: two `show` classpath dumps, one `compile`, one `run`), matching 28-RESEARCH's own estimate.
- **Full `dev.kettle.gradle.spike.*` suite, final clean run:** all Mill classes (6/6: `MillPluginPurityTest`, `MillPluginSubstitutionTest`, `MillPluginHostileNeighborTest`, `MillClasspathOverrideProbeTest`, `MillPluginCacheNoOpTest`, `MillPluginArrowValidationTest`) green, zero failures.

## Accomplishments

- **MILL-03 is MEASURED PASS, not assumed.** The committed evidence carries both required verbatim lines: `MILL-03 real published Arrow via only KettleModule: PASS` and `MILL-03 executed output matches the v1.2 Gradle / SBT-04 precedent byte-for-byte: PASS`.
- **Real Maven Central resolution, zero Kettle in Arrow's own build:** `arrowCoordinate=io.arrow-kt:arrow-core-jvm:2.2.3` resolved directly by Mill's own coursier resolver from an ordinary `mvnDeps` entry in the scratch consumer's `build.mill` -- the plain `arrow-core` fallback coordinate was never needed.
- **Both classpaths carry a genuinely substituted, TASTY-carrying Arrow jar:** the identified derived entry (`sha256: 54d6cc22...`) is present on BOTH `compileClasspath.dest` and `runClasspath.dest` with `arrow/core/Either.class carries TASTY: yes`; the original `arrow-core-jvm-2.2.3.jar` is absent from both sections (verified via the evidence file's `COMPILE CLASSPATH`/`RUN CLASSPATH` section markers); zero tool-denylist hits (`kettle-consumer`, ASM, `tasty-core`) on either.
- **`kotlin-stdlib` passes through byte-identically:** `kotlin-stdlib sha256 match: yes` against the shared probe jar -- the `KotlinJarClassifier` runtime-jar guard fires correctly under Mill exactly as it does under Gradle and sbt.
- **Real rung-3 execution, not a typecheck-only proof:** `probe.compile` succeeded on Arrow's `Either`/`Option`/`Ior` exhaustive matching, declaration-site variance, and `Either.swap()` surface; `probe.run` on a real forked JVM printed `KETTLE-MILL-ARROW=Right(42),Left(negative: -7);Some(Hello from Kettle!),None;Left(no scores provided),Right(5),Both(both scores provided, summing,7);1;99` -- byte-identical to the shared `ARROW_EXPECTED_RUN_OUTPUT` constant the v1.2 Gradle and Phase 27 sbt acceptance tests already assert against.
- **Zero `Kettle: skipped` lines** -- the classpath-roots gap that 24-03 and 27-04 both had to diagnose and fix did not recur for Mill; `ConsumerMain`'s roots were already correctly wired from 28-02 onward.
- **All three of Phase 28's requirement bars (MILL-01, MILL-02, MILL-03) now have real, measured PASS evidence on disk.** 28-06 can tick all three directly against citations.
- **The mandatory full-spike-suite verification, run to completion after recovering from two separate rate-limit deaths of the executing session, confirms zero regression:** all 6 Mill test classes green; the two Phase 27 Sbt-side blips the interrupted run surfaced (see Issues Encountered) both reproduced clean on an isolated rerun, so no real regression exists anywhere in the frozen boundary or the already-shipped sbt delivery path.

## Task Commits

Each task was committed atomically:

1. **Task 1: Arrow scratch-consumer writer for Mill, reusing shared v1.2/sbt Arrow constants** - `cd3a824` (feat)
2. **Task 2: MILL-03 acceptance -- real Central Arrow, derived on both targets, executed on a real JVM** - `76e8b98` (test)

_No separate plan-metadata commit was made per this execution's instructions -- STATE.md/ROADMAP.md are hand-edited directly per the project's gsd-tools-corruption workaround; see the STATE.md update accompanying this SUMMARY. This plan does NOT touch REQUIREMENTS.md (carries `requirements: []`)._

## Files Created/Modified

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginArrowValidationTest.kt` - new file: the MILL-03 acceptance test, mirroring `SbtPluginArrowValidationTest`'s run/parse/evidence shape and `ArrowTransformAcceptanceTest`'s content-identification/TASTY/kotlin-stdlib assertions
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt` - no new constants added; `ARROW_*` constants (already made public by 27-04) referenced directly, never re-typed
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginFixture.kt` - added `writeArrowConsumer(...)` and `publishArrowGlue(...)`, mirroring `SbtPluginFixture`'s own Arrow fixture shape for Mill's `build.mill` syntax
- `.planning/phases/28-mill-delivery/evidence/28-05-mill03-arrow.txt` - the committed evidence: header, verbatim consumer `build.mill`, both classpath dumps under exact section markers, the identified derived entry's path/SHA-256/TASTY confirmation for both targets, the sibling derive-vs-passthrough map, kotlin-stdlib match confirmation, the full `probe.run` output, and both verbatim MILL-03 PASS lines

## Decisions Made

- **`io.arrow-kt:arrow-core-jvm:2.2.3` resolved on the first attempt** -- no need for the plain `arrow-core` fallback the plan flagged as a contingency.
- **The Arrow sibling derive-vs-passthrough map is identical to the sbt precedent's own recorded map** (`arrow-atomic-jvm`, `arrow-annotations-jvm`, `arrow-exception-utils-jvm`, all derived, on both classpaths) -- no Mill-specific classifier divergence to record as a finding.
- **No executed-surface narrowing was required** -- the full Arrow construct surface (exhaustive matching, variance, `swap()`) compiled and ran unmodified.

## Deviations from Plan

None in the plan's own task logic -- both tasks' acceptance criteria passed as specified once the code was correct. All deviations this wave were environmental, not implementation bugs; see Issues Encountered.

## Issues Encountered

**This wave's closing verification step was disrupted by the SAME `ExternalLauncher.launch()` environmental hang documented in `27-GATE-EVIDENCE.md` §6, recurring for a fourth time this milestone -- now in `SbtPluginArrowValidationTest` (a Phase 27 test, unrelated to this plan's own Mill-only code):**

- The executor running this plan's mandatory `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` verification died mid-run to a session rate limit. Its own underlying Gradle build survived as an orphaned-but-live process and was left running rather than killed.
- On resuming, that orphaned build was found genuinely hung (not progressing): `SbtPluginArrowValidationTest` had been blocked inside `ExternalLauncher.launch()`'s `readText()`-before-`waitFor()` ordering (the same confirmed root cause as the three prior incidents this milestone) for approximately 9.4 hours (`time="33909.635"` in the resulting JUnit XML). Diagnosed via elapsed-time-vs-CPU-time comparison on the underlying sbt subprocess (11.77s CPU burned across 8+ hours elapsed) rather than assumed.
- Killed the hung sbt subprocess and its blocked Gradle worker individually (pre-approved cleanup). Gradle's daemon automatically retried the interrupted test class in a fresh worker, which then made genuine progress.
- The resulting full-suite run completed with two Phase-27-side (not Phase 28) results needing a closer look: `SbtPluginArrowValidationTest` reported `skipped` (collateral of the kill, not a real failure) and `SbtMajorVersionSplitProbeTest` reported one genuine assertion failure on the sbt 2.x leg's bootstrap download (`getting sbt 2.0.4 ... expected: true but was: false`). **All 6 Mill test classes in this same run were already 100% green with zero failures** -- the two affected tests are both pre-existing, already-shipped Phase 27 sbt-delivery tests, outside this plan's own scope.
- Re-ran both affected tests in isolation with a real `--rerun`: `BUILD SUCCESSFUL in 5m 6s`, both tests PASSED cleanly. This confirms both were transient environmental noise (the interrupted-hang collateral, and what appears to have been a one-off flaky network hiccup during the sbt 2.0.4 launcher download) -- **no real regression exists in Phase 27's shipped sbt delivery path.**
- One further orphaned idle sbt 2.x thin-client server process was left behind after that isolated rerun (0% CPU, non-progressing) and was killed individually.
- **The underlying `ExternalLauncher.launch()` design bug itself remains deliberately unfixed** -- it is Phase-26-owned test-harness code, explicitly out of Phase 27/28's scope, and continues to be carried forward as a documented deferred finding (now confirmed to recur across multiple, unrelated test classes whenever the host is under any memory/scheduling pressure during a long session). No production code in this plan's own scope (`kettle-mill-plugin`, the Mill-side test fixtures) was affected by or contributed to this hang.

## Next Phase Readiness

- **All three of Phase 28's requirement bars (MILL-01, MILL-02, MILL-03) are now proven with real, measured PASS evidence on disk**, ready for 28-06 to cite directly in `28-GATE-EVIDENCE.md`:
  - MILL-01: `28-02-mill01-*.txt` (substitution) + `28-03-mill01-hostile-neighbor.txt` (isolation)
  - MILL-02: `28-04-mill02-cache-noop.txt`
  - MILL-03: `28-05-mill03-arrow.txt` (this plan)
- **28-06 (the closing plan) can now run its phase gate.** It will need to derive the frozen-boundary anchor commit via `git log` (never hardcoded) and check the correct EIGHT paths per the standing project convention.
- **No open Phase 28 architectural questions remain.** The isolation question (28-03) and the cache-granularity question (28-04) were both already closed with measurement; this plan closed the last requirement bar with no new open questions of its own.

---
*Phase: 28-mill-delivery*
*Completed: 2026-09-09*

## Self-Check: PASSED

All cited files found on disk (`MillPluginArrowValidationTest.kt`, `28-05-mill03-arrow.txt`); both cited commit hashes (`cd3a824`, `76e8b98`) found in `git log`.
