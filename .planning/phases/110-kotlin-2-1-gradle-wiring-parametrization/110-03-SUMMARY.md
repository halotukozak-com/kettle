---
phase: 110-kotlin-2-1-gradle-wiring-parametrization
plan: 03
subsystem: testing
tags: [kotlin, kctfork, gradle, kotlinc, skew-fixture, consumer-proof, scala3, version-matrix]

# Dependency graph
requires:
  - phase: 110-02
    provides: kettleKotlinLine21Version=2.1.21 pin (gradle.properties) and the author-side testKt21 line
provides:
  - a fourth real-kotlinc skew jar (skewFixtureKt21Jar) built by a genuine K2JVMCompiler 2.1.x JavaExec,
    covering all seven fixture construct categories
  - a measured consumer-side result for Kotlin 2.1.21: both parametrized VersionSkewConsumerProofTest kt21
    cases land in OUTCOME (a) CONSUMED CORRECTLY (-Werror and -Werror -Ycheck:all), measured from JUnit XML
affects: [110-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A fourth real-kotlinc-line call to the existing, unmodified registerRealKotlincSkewBuild helper,
       mirroring the kt20 call site at every wiring site (val, probes, dependencies, tasks.test inputs/
       captured val/-D line) rather than special-casing the helper itself"

key-files:
  created:
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/consumer-kt21.txt
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "RED-first: extended both skew-fixture test classes to demand kt21 (kt21JarPath/kt21Jar, the mv=[2,1,0]
     assertion, the pairwise-different set-size-4 check, both ValueSource lists) BEFORE wiring the build;
     confirmed BUILD FAILED for the right reason (kettle.skewFixture.kt21.jar is not set, zero compile
     errors) before touching kettle-testkit/build.gradle.kts"
  - "Wired skewFixtureKt21Jar as a pure byte-for-byte mirror of the kt20 call site at every site named in
     the plan's interfaces block; kt24's own lines are untouched (confirmed via a git diff grep for removed
     Kt24/kt24 lines, zero matches)"
  - "The measured outcome is OUTCOME (a) CONSUMED CORRECTLY on both parametrized cases (plain -Werror and
     -Werror -Ycheck:all), not the accepted OUTCOME (b) fallback -- the real kotlinc 2.1.21 build's mv=[2, 1,
     0] sits at the pinned reader ceiling and every one of the seven construct categories round-trips
     through the real DerivedJarAssembler and a real Scala 3 consumer to the expected value
     2|2|7|A3|By|6|5|jvm"

requirements-completed: []

# Metrics
duration: 8min
completed: 2026-11-04
---

# Phase 110 Plan 03: Kotlin 2.1.x Consumer-Side Skew Proof Summary

**Wired a fourth real-kotlinc skew jar (K2JVMCompiler 2.1.21 JavaExec) into kettle-testkit's existing
version-skew route, measuring both parametrized VersionSkewConsumerProofTest kt21 cases at OUTCOME (a)
CONSUMED CORRECTLY under -Werror and -Werror -Ycheck:all.**

This plan closed the CONSUMER-side half of `KTMATRIX-02` for the 2.1.x line: all seven fixture construct
categories (data class, enum, generics, sealed hierarchy, suspend fn, value class, KMP expect/actual),
compiled by a real `kotlinc` 2.1.21, driven through the real production `DerivedJarAssembler` and a real
`scalac`-compiled consumer, executed on a real JVM.

## Performance

- **Duration:** 8 min (03:34 -> 03:42, the two task commits)
- **Started:** 2026-11-04T03:34:00+01:00
- **Completed:** 2026-11-04T03:42:10+01:00
- **Tasks:** 2
- **Files modified:** 2 test files + 1 build script + 1 new evidence file

## Accomplishments

- Extended `SkewFixtureHygieneTest` and `VersionSkewConsumerProofTest` to require a real kotlinc 2.1.x skew
  jar (`kt21JarPath`/`kt21Jar`, both mirroring the existing `kt20` entries exactly), with a `mv=[2, 1, 0]`
  expectation and the pairwise-different check widened from set size 3 to set size 4. Confirmed RED for the
  right reason: `BUILD FAILED`, the per-class XML's `system-err` contains
  `kettle.skewFixture.kt21.jar is not set`, zero `^e: ` compile errors.
- Wired `kettle-testkit/build.gradle.kts`: `kettleKotlinLine21Version` val, `kotlin21Compiler`/
  `kotlin21Stdlib` probes, the fourth `registerRealKotlincSkewBuild("Kt21", ...)` call (unmodified helper),
  the two Maven-coordinate dependency lines, and the three `tasks.test` wiring sites (`inputs.files`,
  captured `Provider<RegularFile>`, the `-D` line) -- each a byte-for-byte mirror of the kt20 site. The
  literal `2.1.21` never appears in the build script (read only through `kettleKotlinLine21Version`).
- Measured GREEN: `./gradlew :kettle-testkit:skewFixtureKt21Jar` -> `BUILD SUCCESSFUL`, the jar carries 12
  `kettle/skew/` entries. A configuration-cache dry-run on `:kettle-testkit:test` prints no cache-problem
  line. The targeted rerun of both test classes -> `BUILD SUCCESSFUL`,
  `SkewFixtureHygieneTest: tests=6 failures=0 errors=0`,
  `VersionSkewConsumerProofTest: tests=8 failures=0 errors=0`, both per-class XML files newer than the
  pre-launch marker.
- The real kt21 mv is `[2, 1, 0]`, confirmed pairwise different from kt24/kt20/kt19 (set size 4). Both
  parametrized `VersionSkewConsumerProofTest` kt21 cases are self-closing `<testcase>` entries (no
  `<failure>`/`<error>`) and their `system-out` shows
  `[VersionSkewConsumerProofTest] kt21 OUTCOME (a) CONSUMED CORRECTLY on Scala 3.9.0: 2|2|7|A3|By|6|5|jvm`
  for both the plain `-Werror` case and the `-Werror -Ycheck:all` case
  (`-Ycheck:all PASSED on Scala 3.9.0 for the kt21 skew TASTY`). kt24/kt20/kt19 cases in the same run are
  unchanged and still pass.
- Recorded the full measurement in
  `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/consumer-kt21.txt`.

## Task Commits

1. **Task 1: Extend SkewFixtureHygieneTest and VersionSkewConsumerProofTest to require a real kotlinc 2.1.x
   skew jar (RED)** - `2f4d10ca` (test)
2. **Task 2: Build the kotlinc 2.1.21 skew jar in kettle-testkit, inject it, run GREEN and record the
   measured consumer-side result** - `c01cc73e` (build)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt` - adds `kt21JarPath`,
  widens `allJars`/the construct-category check/the mv pairwise-different check to four lines, renames the
  three count-bearing test names to drop "three"/"all three" wording
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt` - adds
  `kt21Jar`/`jarFor("kt21")`, adds `"kt21"` to both `@ValueSource` lists, extends the real-routes test and
  its KDoc to cover kt21
- `kettle-testkit/build.gradle.kts` - adds `kettleKotlinLine21Version`, `kotlin21Compiler`/`kotlin21Stdlib`
  probes, the fourth `registerRealKotlincSkewBuild("Kt21", ...)` call, its two dependency coordinates, and
  the three `tasks.test` wiring sites for `-Dkettle.skewFixture.kt21.jar`
- `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/consumer-kt21.txt` (new) - the
  measured consumer-side result quoted above

## Decisions Made

See `key-decisions` in the frontmatter. In short: RED-first per the plan's own TDD order; the build wiring
is a pure mirror of the kt20 call site at every named site, touching nothing else in
`registerRealKotlincSkewBuild` or the kt24 lines; and the measured result is the preferred OUTCOME (a), not
the accepted OUTCOME (b) fallback -- no engine gap was found on this fixture's seven construct categories.

## Deviations from Plan

None - plan executed exactly as written. No Rule 1-3 auto-fixes were needed: both gates (the skew-jar build
and the GREEN test run) passed on the first attempt, so no `deferred-items.md` entry was needed for this
plan.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The consumer side of `KTMATRIX-02` for Kotlin 2.1.21 is now measured and green, matching the author side
  already shipped by plan 110-02 (598/0 on `testKt21`).
- Per this plan's own `<output>` instruction, no requirement was ticked in `REQUIREMENTS.md`. Neither
  `KTMATRIX-02` nor `KTMATRIX-05` was touched -- only phase 110's closing plan (110-04) ticks them.
- The pre-existing uncommitted edit to
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` was
  never staged, stashed, or reverted by this plan; it remains exactly as it was before this session started.
- Plan 110-04 (the phase's closing plan) can proceed: both the author-side (110-02) and consumer-side
  (110-03) measurements for the 2.1.x line are complete and committed.

---
*Phase: 110-kotlin-2-1-gradle-wiring-parametrization*
*Completed: 2026-11-04*

## Self-Check: PASSED

Both cited commits (`2f4d10ca`, `c01cc73e`) resolve in `git log`. All five cited key-files exist on disk at
HEAD.
