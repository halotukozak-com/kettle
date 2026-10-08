---
phase: 75-version-matrix-core-consumer-path-skew-extension
plan: 02
subsystem: infra
tags: [gradle, kotlin, version-skew, consumer-path, build-config]

requires: [75-01]
provides:
  - "Third real-kotlinc skew line (2.0.x) alongside the pinned KGP line and the 1.9.x line, via the existing out-of-process JavaExec + K2JVMCompiler route"
  - "kettle-testkit/build.gradle.kts carries zero literal 1.9.25/2.0.21 -- both older-line coordinates now read from gradle.properties (kettleKotlinLine19Version/kettleKotlinLine20Version)"
  - "registerRealKotlincSkewBuild(label, compiler, stdlib, kotlinVersion) shared helper replacing the hand-written kt19-only JavaExec/Jar/Elements block"
  - "SkewFixtureHygieneTest and VersionSkewConsumerProofTest extended to three jars (kt24/kt20/kt19), parameterized where the old code had hand-duplicated per-jar tests"
affects: [75-03, 75-04]

tech-stack:
  added: []
  patterns: ["registerRealKotlincSkewBuild(label, compiler, stdlib, kotlinVersion) script-level helper, parameterized over label so both older-line builds share one configuration-cache-clean JavaExec task definition"]

key-files:
  created: []
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt
    - .planning/phases/75-version-matrix-core-consumer-path-skew-extension/evidence/75-02-kt20-line.txt

key-decisions:
  - "Shared helper (KT20-HELPER=shared), not a fallback copy: registerRealKotlincSkewBuild genuinely stayed configuration-cache-clean for both lines on the first real attempt -- no need for the plan's own explicit fallback-copy escape hatch"
  - "kt20's measured @Metadata mv stamp ([2, 0, 0]) matched the research's own prediction exactly (KT20-MV-PREDICTION=held) -- no test-expectation correction needed"

patterns-established:
  - "Three-line consumer-path skew matrix (kt24 pinned-KGP / kt20 / kt19), all property-driven, zero Kotlin-version literals anywhere in kettle-testkit/build.gradle.kts"

requirements-completed: []

duration: ~15min (measured portion; RED/measurement work by a prior interrupted session, verified and committed this session)
completed: 2026-10-08
---

# Phase 75 Plan 02: Third Real-Kotlinc Skew Line (2.0.x) Summary

**Extended the consumer-path version-skew mechanism from two real kotlinc lines to three (adding 2.0.x), and closed the pre-existing hardcoded `"1.9.25"` literal in the same edit so every older-line coordinate reads from `gradle.properties`.**

## Performance

- **Duration:** work was started in a prior session that was interrupted before committing (RED confirmed, mv stamps measured, configuration-cache checked, GREEN reached on the skew tests, but not yet verified against the whole module or committed). This session: reran the skew tests to confirm full GREEN (10/10), ran the whole `:kettle-testkit:test` module with `--continue` to confirm zero new regressions, completed the evidence file's remaining markers, and committed.
- **Tasks:** 2/2 completed (RED in Task 1, GREEN + module regression check + commit in Task 2 -- committed together per the plan's own instruction that the repo never sits at a red commit)
- **Files modified:** 4

## Accomplishments

- `kettle-testkit/build.gradle.kts`: added `kettleKotlinLine19Version`/`kettleKotlinLine20Version` reads (mirroring the existing `kettlePinnedKotlinVersion` pattern), introduced `registerRealKotlincSkewBuild(label, compiler, stdlib, kotlinVersion)` as a single shared, configuration-cache-clean helper, and called it twice (`Kt19`, `Kt20`) in place of the old kt19-only hand-written `JavaExec`/`Jar`/`Elements` block. `kotlin20Compiler`/`kotlin20Stdlib` configurations added; dependency coordinates for both lines now interpolate `$kettleKotlinLine19Version`/`$kettleKotlinLine20Version` instead of literals. `tasks.test` wired with the kt20 jar as a tracked input and a new `-Dkettle.skewFixture.kt20.jar=...` system property.
- `grep -nF -e 1.9.25 -e 2.0.21 kettle-testkit/build.gradle.kts` now prints nothing -- the pre-existing hardcode bug (the build-file half of KOTVER-04) is closed, comments included.
- `SkewFixtureHygieneTest`: extended to iterate all three jars (`allJars = listOf("kt24" to ..., "kt20" to ..., "kt19" to ...)`), replacing the duplicated two-jar literal lists; the mv test renamed to `the three builds carry pairwise-different @Metadata mv arrays`, asserting kt24 major == 2, kt20 == `[2, 0, 0]`, kt19 == `[1, 9, 0]`, and all three pairwise-distinct.
- `VersionSkewConsumerProofTest`: the two hand-duplicated per-jar "consumed correctly" tests collapsed into one `@ParameterizedTest(["kt24", "kt20", "kt19"])`; the kt19-only `-Ycheck:all` test extended to `["kt20", "kt19"]`; the real-route check extended to assert kt20's mv stamp too.
- Live-measured (not assumed) `@Metadata mv` stamps for all three lines: `KT24-MV=[2, 4, 0]`, `KT20-MV=[2, 0, 0]`, `KT19-MV=[1, 9, 0]` -- the research's kt20 prediction held exactly.
- Configuration cache verified clean for the new `skewFixtureKt20Jar` task across two runs (second run: `Reusing configuration cache.`, no `Configuration cache problems` on either run).
- Full module regression check (`./gradlew :kettle-testkit:test --continue`): only the two known pre-existing failures (`DataObjectFixtureTest`, `RequestBodyFixtureTest`, both already documented in 75-01-SUMMARY.md) -- zero new failures introduced by this plan.

## Task Commits

1. **Task 1 (RED) + Task 2 (GREEN, module check, commit)** - `50891806` (test) -- committed together per the plan's explicit instruction not to commit a red state.

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - shared `registerRealKotlincSkewBuild` helper, kt20 configurations/task/dependencies, property-driven coordinates for both older lines, `tasks.test` wiring for the kt20 jar
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt` - three-jar iteration, three-way mv assertion
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt` - parameterized three-jar consumer proof, extended `-Ycheck:all` and real-route checks
- `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/evidence/75-02-kt20-line.txt` - RED transcript, measured mv stamps, configuration-cache check, GREEN transcript, module regression check

## Decisions Made

- **Shared helper, not a fallback copy:** the plan's own task text pre-authorized falling back to an explicit second hand-written copy if the shared helper couldn't be made configuration-cache-clean. It stayed clean on the real attempt (verified via two real `skewFixtureKt20Jar` runs), so `KT20-HELPER=shared` -- no duplication introduced.
- **No test-expectation correction needed:** kt20's live-measured mv stamp matched the research's stated prediction (`[2, 0, 0]`) exactly, so the Task-1-authored `listOf(2, 0, 0)` assertions in both test classes needed no follow-up edit.

## Deviations from Plan

None. All acceptance criteria met as specified; no scope widening, no unplanned files touched.

## Issues Encountered

This plan's Task 1 and most of Task 2 (RED confirmation, live mv measurement, configuration-cache check) were completed by an executor agent in a prior session that was interrupted (process/session ended) before the final module-wide regression check and commit. This session verified the prior work was genuinely correct -- reran the skew tests from a clean invocation (full GREEN, 10/10), ran the whole-module `--continue` check (zero new regressions), completed the two missing evidence-file markers (`KT20-GREEN=pass`, `KT20-MODULE-NEW-FAILURES=0`), and committed with the explicit 4-file pathspec. `docs/FEATURE_PARITY.md` (the user's own unrelated, pre-existing uncommitted edit) was confirmed untouched throughout (file mtime predates this plan's work) and was excluded from the commit.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- KSKEW-01's three-line mechanism and the build-file half of KOTVER-04/KOTVER-05 are code-complete and green, but **not yet ticked in REQUIREMENTS.md** -- per this plan's own explicit instruction, 75-04 (the closing plan) owns all REQUIREMENTS.md/ROADMAP.md/STATE.md bookkeeping for this phase. `requirements-completed` is deliberately left empty above for that reason.
- 75-03 can now extend `registerRealKotlincSkewBuild` further (it already depends on this plan's exact helper signature) and the `kettle.skew.*` fixture's construct coverage.
- No new blockers introduced; the pre-existing `kettle-compiler-plugin/src/main` bump-regression (documented in 75-01-SUMMARY.md) remains unfixed and un-widened-into, exactly as scoped.

---
*Phase: 75-version-matrix-core-consumer-path-skew-extension*
*Completed: 2026-10-08*

## Self-Check: PASSED

All 4 claimed modified files confirmed present on disk; claimed commit hash (`50891806`) confirmed present in `git log --oneline`; evidence file contains all 8 required markers (`KT20-RED=confirmed`, `KT19-MV=`, `KT20-MV=`, `KT24-MV=`, `KT20-MV-PREDICTION=`, `KT20-HELPER=`, `KT20-GREEN=pass`, `KT20-MODULE-NEW-FAILURES=0`); `git show --stat HEAD` lists exactly the 4 intended paths.
