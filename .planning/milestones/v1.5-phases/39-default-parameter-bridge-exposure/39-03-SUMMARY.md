---
phase: 39-default-parameter-bridge-exposure
plan: 03
subsystem: testing
tags: [kotlin, kotlinx-datetime, default-arguments, extension-functions, rung-3, regression-proof]

# Dependency graph
requires:
  - phase: 39-01
    provides: "DefaultReceiverSource.LOAD_LEADING_PARAM (emitter-side receiver threading for extension-function
      $default forwarders)"
  - phase: 39-02
    provides: "KotlinToScala3Mapper.mapFunction's default-overload-synthesis gate relaxed to
      receiverParam == null || jvmOwnerIsStatic, proven end-to-end against a synthetic fixture"
provides:
  - "KotlinxDatetimeConsumerProofTest.kt Method 7: a seventh, permanent, hard-asserted rung-3 regression
    method proving atStartOfDayIn/toInstant are callable from Scala without constructing OverloadMarker,
    real derive -> real -Werror scalac compile -> real JVM execution against the real, unmodified
    kotlinx-datetime-jvm:0.8.0 jar, green on both Scala 3 matrix legs (3.9.0 and 3.3.8)"
  - "The file's own class KDoc 'Finding 2' narrative updated from 'found, not fixed, routed to v1.5' to
    RESOLVED, citing the fix mechanism and this new method, historical finding preserved verbatim"
  - "Independent, real-library confirmation (beyond 39-02's synthetic fixture) that DEFAULTBRIDGE-01's own
    falsifiable acceptance bar (ROADMAP Phase 39 SC1-3) is closed"
affects: [39-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Real-library rung-3 proof reuses the SAME compiled-source/marker-assertion/evidence-recording shape
      every other method in KotlinxDatetimeConsumerProofTest.kt already establishes (derive -> compile ->
      record evidence before any assertion -> assert compile success -> assert real JVM execution values),
      just pointed at DefaultBridgeEvidence (39-02's own recorder) instead of MultiFileEvidence (Phase 33's),
      per this project's 'each phase owns its own evidence directory' discipline."

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt

key-decisions:
  - "Reused the exact compiled-source shape (explicit import kotlinx.datetime.atStartOfDayIn /
    import kotlinx.datetime.toInstant, plus fully-qualified kotlinx.datetime.LocalDate/TimeZone/
    LocalDateTime calls) recovered from an untracked evidence file
    (.planning/phases/39-default-parameter-bridge-exposure/evidence/39-03-kotlinxdatetime-rung3-scala-3.9.0.txt)
    left over from a prior, user-interrupted execution attempt of this same plan. That file's own content
    (result.success=true, both OverloadMarker/youShallNotPass markers ABSENT, real execution values
    2024-01-01T00:00:00Z / 2024-01-01T12:00:00Z) matched exactly once Method 7 was re-authored and re-run
    this session, confirming the prior attempt's work was correct and giving high confidence in the exact
    working source/expected-value shape before running any build."
  - "Did not add a dedicated localDateTimeToInstant exercise (39-RESEARCH.md Open Question 3's own
    cheap-widening suggestion) -- out of scope per this plan's own literal Task 1 action (which names only
    atStartOfDayIn/toInstant), named explicitly (not silently skipped) in both the method's own comment and
    the updated class KDoc, since the fix is general and the two exercised targets already prove it."

patterns-established: []

requirements-completed: []

# Metrics
duration: ~4min (execution-only, resuming an already-fully-diagnosed/researched plan; excludes two background
  Gradle build waits of ~20s each)
completed: 2026-09-15
---

# Phase 39 Plan 03: DEFAULTBRIDGE-01 real kotlinx-datetime rung-3 proof Summary

**Seventh, hard-asserted regression method in `KotlinxDatetimeConsumerProofTest.kt` proving real
`kotlinx.datetime.TimeZoneKt.atStartOfDayIn`/`toInstant` are now callable from Scala via their reduced-arity
form without constructing the internal `OverloadMarker` sentinel — real derive, real `-Werror` scalac
compile, real JVM execution against the unmodified `kotlinx-datetime-jvm:0.8.0` jar, green on both Scala 3
matrix legs (3.9.0 default, 3.3.8 LTS floor).**

## Performance

- **Duration:** ~4 min of active execution (two background Gradle test runs, ~20s each, ran in parallel with
  handoffs to the coordinator; plan required zero further diagnosis since 39-01/39-02 had already landed and
  proven the fix mechanism)
- **Tasks:** 2/2 completed
- **Files modified:** 1 production/test file (`KotlinxDatetimeConsumerProofTest.kt`); 2 evidence files created

## Accomplishments

- Added Method 7, `` `DEFAULTBRIDGE-01 -- atStartOfDayIn and toInstant callable without constructing
  OverloadMarker`(@TempDir tmp: Path) ``, to the ALREADY-COMMITTED (Phase 33) `KotlinxDatetimeConsumerProofTest.kt`
  — extending the existing file rather than creating a new one, per this project's own established precedent
  (39-RESEARCH.md's Validation Architecture table).
- The method derives the real jar, compiles a Scala 3 consumer calling `atStartOfDayIn`/`toInstant` in their
  real reduced-arity, receiver-only-plus-supplied form, records full evidence via `DefaultBridgeEvidence`
  (39-02's own recorder — never `MultiFileEvidence`, per this file's own established "each phase owns its own
  evidence directory" discipline) BEFORE any assertion, then hard-asserts: `-Werror` compile success; explicit
  PRESENT/ABSENT markers for `"OverloadMarker"`/`"youShallNotPass"` in compiler output (both ABSENT); real JVM
  execution returning `"2024-01-01T00:00:00Z"` (`zoned()`) and `"2024-01-01T12:00:00Z"` (`instant()`); and
  anti-vacuity checks (compiled source references both target names; `d.skipped` carries zero entries
  mentioning `OverloadMarker`/`youShallNotPass`).
- Updated the file's own class KDoc "Finding 2" narrative (Method 6's own comment block) from "found, not
  fixed, routed to v1.5" to a `**RESOLVED (Phase 39, DEFAULTBRIDGE-01, plans 39-01/39-02)**` paragraph citing
  the mapper gate relaxation, `LOAD_LEADING_PARAM`, and this new Method 7 — the historical finding text is
  preserved verbatim, per this project's "carry forward, don't silently rewrite" discipline.
- Both Scala 3 matrix legs green: `./gradlew :kettle-testkit:test --tests
  'dev.kettle.testkit.consumer.KotlinxDatetimeConsumerProofTest'` (default, 3.9.0) and the same command with
  `-PscalaTestVersion=3.3.8` (LTS floor) both report BUILD SUCCESSFUL, 7/7 tests PASSED, zero failures. Methods
  1-6 (Phase 33's own MULTIFILE-01/02 regression coverage) unchanged and still green on both legs.
- Two evidence files committed:
  `.planning/phases/39-default-parameter-bridge-exposure/evidence/39-03-kotlinxdatetime-rung3-scala-3.9.0.txt`
  and `...-scala-3.3.8.txt` — identical `result.success = true`, identical ABSENT markers for
  `OverloadMarker`/`youShallNotPass` and for the two pre-existing, out-of-Phase-33-scope defect markers
  (`scala.MatchError: 162` / `ENCLOSING_CLASS_TYPE_PARAM_BOUND`), identical real execution values across both
  legs.
- `DEFAULTBRIDGE-01` is NOT ticked in `REQUIREMENTS.md` by this plan (confirmed: `git log --oneline
  10e74507..HEAD -- .planning/REQUIREMENTS.md` is empty) — only plan 39-04 (the phase's closing plan) does that.

## Task Commits

Each task was committed atomically:

1. **Task 1: Method 7 -- real atStartOfDayIn/toInstant reduced-arity proof, default leg** - `38f3a344` (test)
2. **Task 2: Both matrix legs green, final anti-regression confirmation** - `2f45cc69` (test)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` - added
  Method 7 (the new rung-3 proof) and updated Method 6's own class KDoc "Finding 2" narrative to RESOLVED.
- `.planning/phases/39-default-parameter-bridge-exposure/evidence/39-03-kotlinxdatetime-rung3-scala-3.9.0.txt` -
  default-leg evidence (compiled source, markers, execution outcomes, skip list).
- `.planning/phases/39-default-parameter-bridge-exposure/evidence/39-03-kotlinxdatetime-rung3-scala-3.3.8.txt` -
  LTS-floor-leg evidence, same shape.

## Decisions Made

See `key-decisions` in frontmatter: (1) reused the exact compiled-source/expected-value shape recovered from
an untracked evidence file left over from a prior, user-interrupted attempt at this same plan — its content
matched exactly once Method 7 was re-authored and re-run fresh this session, an independent confirmation the
mechanism is deterministic and correct; (2) deliberately did not add a dedicated `localDateTimeToInstant`
exercise, named explicitly as an intentional omission (matching the plan's own literal Task 1 scope and
39-RESEARCH.md's own "name explicitly, never silently skip" guidance) rather than silently dropped.

## Deviations from Plan

None — plan executed exactly as written. The one notable circumstance (an untracked evidence file left over
from a prior, user-interrupted execution session, predating this session's work) was not a deviation from the
plan's own instructions: it was independently-corroborating evidence used to write Method 7 with higher
confidence, and the method was still authored, compiled, and run fresh this session exactly per the plan's own
`<action>` steps 1-6, producing byte-identical results to the recovered file.

### Pre-existing, out-of-plan-scope observation (documented, not auto-fixed)

Per this plan's own `<verification>` step 3, `git diff --name-only <phase-base>..HEAD -- '*/src/main/*'`
lists a wide set of `kettle-*` `src/main` files beyond this plan's own scope. This is NOT caused by this
plan's own commits (`38f3a344`/`2f45cc69` touch zero `src/main` files, confirmed by `git show --stat` on both)
-- it is the same phenomenon 39-02-SUMMARY.md already named explicitly: unrelated, concurrent, user-authorized
style-refactor commits (the "strip GSD-process comment bureaucracy" series, visible in `git log` at session
start) landed on `master` in between plans 39-01/39-02 and this plan's own execution window. Named explicitly
here per this project's "name explicitly, never silently fold in" convention, rather than either quietly
claiming the literal verification bullet passed with zero extra files or leaving the discrepancy unexplained.
This plan's own file-scope constraint (`kettle-testkit/.../KotlinxDatetimeConsumerProofTest.kt` only, per its
own `files_modified` frontmatter) was honored exactly: neither commit touches any other file.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- DEFAULTBRIDGE-01's own falsifiable acceptance bar (ROADMAP Phase 39 SC1-3) is now proven on both Scala 3
  matrix legs against the real, unmodified `kotlinx-datetime-jvm:0.8.0` jar, independent of 39-02's own
  synthetic-fixture proof.
- Phase 33's own six pre-existing MULTIFILE-01/02 regression methods are confirmed unchanged and green on
  both legs, alongside the two pre-existing, out-of-Phase-33-scope defect markers (`scala.MatchError: 162` /
  `ENCLOSING_CLASS_TYPE_PARAM_BOUND`) confirmed still ABSENT (no regression).
  `REQUIREMENTS.md`/`STATE.md`/`ROADMAP.md` are all untouched by this plan, per its own explicit boundary --
  ready for plan 39-04 (the phase's closing plan) to tick `DEFAULTBRIDGE-01` and close the phase.
- No blockers for 39-04.

---
*Phase: 39-default-parameter-bridge-exposure*
*Completed: 2026-09-15*

## Self-Check: PASSED

All 4 claimed files found on disk (1 modified test file, 2 evidence files, this summary); both task commit
hashes (38f3a344, 2f45cc69) found in git log.
