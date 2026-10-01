---
phase: 61-inner-class-of-generic-outer-value-class-in-generic-position
plan: 01
subsystem: testing
tags: [kotlin, scala3, tasty, value-class, generics, applied-type, kctfork]

# Dependency graph
requires:
  - phase: 34.1 (A1FIX-01)
    provides: "The classParentApply/identTpt fix in Scala3TreePickler.kt that writes the semantic
      APPLIEDtype(161) tag instead of the crashing APPLIEDtpt(162) one for a class's own parent-type position"
provides:
  - "An IR-plugin-path (source-compiled kotlinc) acceptance test proving class X : Interface<Concrete>
    compiles, derives, and executes on a real JVM, closing the fixture gap ROADMAP SC3 named"
  - "A fresh, both-legs, both-front-end re-verification of VALCLASS-06's already-existing compile-time
    proofs, committed as evidence for the phase's closing plan"
affects: [61-07 (closing plan, cites this evidence), 62 (VALCLASS-03 List<UserId> representability work)]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "IR-plugin-path acceptance test idiom: KettleEmittedClasspath.from(tmp, source) -> ScalaOracle.compile
      -> ScalaOracle.invokeObjectMethod, mirroring ArrowEitherAcceptanceTest's real-kotlinc/real-scalac/
      real-JVM round trip but for an ad hoc fixture rather than a vendored library"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AppliedParentAcceptanceTest.kt
    - .planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-01-compile-time-reverify.txt
  modified: []

key-decisions:
  - "Used a fully reference-typed fixture (Box<String>/StringBox) rather than a primitive type argument,
    per the plan's own instruction -- zero A10-style boxing risk in this specific proof, since that boxing
    defect is a separate, already-disclosed, not-fixed-here finding"
  - "The plan's literal repeated-task-path Gradle command form (':kettle-compiler-plugin:test --tests X
    :kettle-compiler-plugin:test --tests Y') silently drops the first --tests filter; folded both filters
    onto a single task-path occurrence instead, confirmed empirically via the JUnit XML each run produced"

patterns-established: []

requirements-completed: []  # VALCLASS-06 stays open until the phase's closing plan ticks it; this plan is not the closer

# Metrics
duration: 8min
completed: 2026-09-29
---

# Phase 61 Plan 01: IR-plugin-path applied-parent fixture + VALCLASS-06 compile-time re-verification Summary

**New `AppliedParentAcceptanceTest` proves `class StringBox : Box<String>` derives/compiles/executes through the real IR-plugin path (kctfork), closing the one fixture gap ROADMAP SC3 named; both pre-existing compile-time halves of VALCLASS-06 (`class X : Interface<Concrete>` fixed, `List<UserId>` refused) are freshly re-confirmed green on both Scala legs.**

## Performance

- **Duration:** 8 min (commit-to-commit; ~35 min including test-running wall clock across both legs)
- **Started:** 2026-09-29T08:46:24Z
- **Completed:** 2026-09-29T08:54:34Z
- **Tasks:** 2/2
- **Files modified:** 2 (both new)

## Accomplishments
- `AppliedParentAcceptanceTest` (new): a source-compiled `interface Box<T> { fun get(): T }` /
  `class StringBox(...) : Box<String>` fixture derives with no located diagnostic, its Scala consumer
  compiles with no `scala.MatchError: 162`, and `new StringBox("hi").get()` executes on a real JVM
  returning `"hi"` -- the IR-plugin-path counterpart to the metadata path's already-fixed `AppliedIntRepo`
  proof.
- Both-legs (3.3.8 LTS, 3.9.0 latest), both-front-end re-verification: `ValueClassConsumerProofTest`
  (metadata path, 6/6), `ValueClassAcceptanceTest` (IR-plugin path, 10/10), and the new
  `AppliedParentAcceptanceTest` (1/1) all green on both legs -- zero test modifications, zero new
  representability code.
- The pre-existing, disclosed-not-fixed A10 real-JVM boxing defect (`NoSuchMethodError:
  'int kettle.reach.AppliedIntRepo.of()'`) is re-measured identical on both legs, confirming its recorded
  state is unchanged.

## Task Commits

1. **Task 1: New IR-plugin-path fixture for `class X : Interface<Concrete>`** - `517c3cac` (test)
2. **Task 2: Both-legs re-verification of the already-existing compile-time proofs** - `d2e310b0` (test)

_No TDD RED/GREEN split was used -- Task 1 was written test-first against the real toolchain and verified
green on its first run; no separate failing-test commit was needed since there was no production code to
make it fail against._

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AppliedParentAcceptanceTest.kt` - new IR-plugin-path acceptance test for the `class X : Interface<Concrete>` shape
- `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-01-compile-time-reverify.txt` - both-legs re-verification evidence (test counts, MARKER line, RE-VERIFY GREEN lines)

## Decisions Made
- Fixture uses a reference type argument (`String`), not a primitive, deliberately isolating this proof
  from A10's separate boxing-at-the-generic-bridge defect (out of this plan's scope).
- Folded the two `--tests` filters for `:kettle-compiler-plugin:test` onto one task-path occurrence in the
  actual Gradle invocations, rather than the plan's literal repeated-task-path form, after confirming via
  JUnit XML that the repeated form silently ran only the last filter.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Plan's literal repeated-task-path Gradle command dropped a test filter**
- **Found during:** Task 2
- **Issue:** `./gradlew ... :kettle-compiler-plugin:test --tests "...ValueClassAcceptanceTest" :kettle-compiler-plugin:test --tests "...AppliedParentAcceptanceTest" --rerun-tasks` (the plan's literal form) produced a JUnit XML report only for `AppliedParentAcceptanceTest` -- `ValueClassAcceptanceTest`'s report was absent, meaning it silently never ran.
- **Fix:** Combined both `--tests` filters onto the single `:kettle-compiler-plugin:test` task-path occurrence (`:kettle-compiler-plugin:test --tests "...ValueClassAcceptanceTest" --tests "...AppliedParentAcceptanceTest"`); re-ran and confirmed both classes' JUnit XML present with correct pass counts.
- **Files modified:** None (command-line invocation only, no plan/source file changed).
- **Verification:** `TEST-dev.kettle.plugin.ValueClassAcceptanceTest.xml` and `TEST-dev.kettle.plugin.AppliedParentAcceptanceTest.xml` both present with `tests="10"`/`tests="1"`, 0 failures, on both legs.
- **Committed in:** d2e310b0 (evidence file records the corrected command and both classes' real counts).

**2. [Rule 3 - Blocking] Two transient concurrent-build races, cleared on retry**
- **Found during:** Task 2 (both occurrences, default-leg run)
- **Issue:** (a) One `--rerun-tasks` invocation produced spurious `Unresolved reference` compile errors in several git-clean, untouched files (e.g. `RuntimeContract.kt`), traced to another Phase 61 wave-1 plan's concurrent Gradle process compiling the same shared working tree at the same moment. (b) A later invocation reported every individual test PASSED but then failed the whole task with `NoSuchFileException: .../build/test-results/test/binary/in-progress-results-generic.bin`, a build-output-directory collision from a concurrently running sibling plan's own `:kettle-compiler-plugin:test` invocation.
- **Fix:** Re-ran the identical command with no source change; both races cleared on the next uncontended attempt (green, correct counts, correct JUnit XML).
- **Files modified:** None -- no repository file touched or reverted for either race.
- **Verification:** The final, retained run for both legs completed `BUILD SUCCESSFUL` with correct JUnit XML for all three test classes.
- **Committed in:** N/A (no commit needed; command-invocation retry only).

---

**Total deviations:** 2 auto-fixed (1 blocking command-form issue, 1 blocking concurrent-build race, discovered as 2 separate race occurrences)
**Impact on plan:** Both fixes were necessary to get a genuine, both-legs, both-classes re-verification rather than a silently incomplete one. No scope creep -- no plan/source file was touched by either fix, only the Gradle invocation itself.

## Issues Encountered
- This plan runs in a shared working tree alongside 61-02 and 61-03 executing concurrently. `InnerClassIrProbeTest.kt` (owned by another wave-1 plan) showed up as locally modified during this session's `git status` checks; it was never staged or touched by this plan's own `git add`/commits, per the standing constraint to stay strictly within 61-01's own `files_modified` list.

## New findings

None beyond the two already-tracked deviations above (the plan's literal repeated-task-path Gradle command
form, and two transient concurrent-build races from sibling wave-1 plans sharing this working tree) -- no
new engine gap, no new refusal, no new production-code finding surfaced by this plan's own work.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- The fixture gap ROADMAP SC3's "both example suites" wording named is now closed: both front ends have a
  real, currently-passing proof of `class X : Interface<Concrete>`.
- `List<UserId>`'s refusal-consistency is reconfirmed, not rebuilt, on both front ends -- `VALCLASS-03`
  (Phase 62's own scope) remains the only place new representability code for that shape should be written.
- VALCLASS-06 itself is intentionally left un-ticked in `REQUIREMENTS.md` by this plan -- per this plan's own
  `<output>` instructions, only the phase's closing plan (61-07) owns that bookkeeping, after all other
  Phase 61 sub-tasks (INNER-02, the A10 boxing fix) have also landed.

---
*Phase: 61-inner-class-of-generic-outer-value-class-in-generic-position*
*Completed: 2026-09-29*

## Self-Check: PASSED

- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AppliedParentAcceptanceTest.kt`
- FOUND: `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-01-compile-time-reverify.txt`
- FOUND: `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/61-01-SUMMARY.md`
- FOUND commit: `517c3cac`
- FOUND commit: `d2e310b0`
