---
phase: 92-sweep-wave-3-coroutines-datetime-reconfirmation
plan: 03
subsystem: testing
tags: [collision-check, kettle-testkit, kettle-coroutines-runtime, kotlinx-coroutines-core, kotlinx-datetime, feature-parity, gate-evidence]

# Dependency graph
requires:
  - phase: 92-sweep-wave-3-coroutines-datetime-reconfirmation
    provides: "92-01's version-catalog reconciliation + re-confirmed kotlinx-coroutines-core evidence, and 92-02's extended KotlinxDatetimeConsumerProofTest.kt + kotlinx-datetime evidence -- both merged to master before this closing plan ran"
provides:
  - "CoroutinesDatetimeCollisionTest.kt: a real cross-library namespace-collision check across kotlinx-datetime-jvm-0.8.0 and kotlinx-coroutines-core-jvm-1.11.0's derived jars, measuring ZERO duplicate .class/.tasty entries, ZERO shared $package facade packages, and a successful combined -Werror compile + real JVM run"
  - "92-GATE-EVIDENCE.md: the phase's closing evidence -- both library verdicts copied byte-for-byte, the collision result, two attributed module gates (kettle-testkit:test and kettle-coroutines-runtime:test), and a zero-engine-fix confirmation across all 7 phase commits"
  - "1 new Known-gap bullet in docs/FEATURE_PARITY.md: kotlin.time.Instant's mangled plus-LRDsOJo/minus-LRDsOJo reachability finding, framed explicitly as a Scala 3/dotty codegen limitation (not a Kettle derivation gap), plus a plain no-new-gap statement for kotlinx-coroutines-core"
  - "COMMUNITY-11/12 ticked Complete in REQUIREMENTS.md with their real measured verdicts (both FULL PASS)"
affects: [93-closing-disclosure-collision-blanket-gate]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A flat cross-library collision-check test class with its own file-private jar-selection/entry-inspection helpers, deriving both libraries' jars independently inside kettle-testkit (not reaching into kettle-coroutines-runtime's own separate module-internal derivation) and comparing their raw zip entries/tasty-facade directories for overlap before attempting any combined compile"
    - "A combined probe touching a library whose own suspend-fn-shaped signatures reference kettle-runtime's CoroutineSuspended marker type needs kettle-runtime's own jar explicitly added to the combined classpath, even when the probe's own call site never suspends -- the same mechanism ArrowConsumerProofTest.kettleRuntimeJar already names for an unrelated library"
    - "Hand-editing a STATE.md status field that has accumulated many nested 'Previously:' quote wraps: insert new content immediately after the opening quote and add exactly one more escaped quote immediately before the final terminating quote, touching nothing in between -- the established convention is a flat, non-recursive escaping scheme"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoroutinesDatetimeCollisionTest.kt
    - .planning/phases/92-sweep-wave-3-coroutines-datetime-reconfirmation/92-GATE-EVIDENCE.md
  modified:
    - docs/FEATURE_PARITY.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md
    - .planning/phases/92-sweep-wave-3-coroutines-datetime-reconfirmation/92-VALIDATION.md

key-decisions:
  - "Both wave-3 verdicts (kotlinx-coroutines-core FULL PASS, kotlinx-datetime FULL PASS) are recorded exactly as landed in 92-01/92-02 -- the first sweep wave this milestone to close with zero PARTIAL/BLOCKED among its own libraries."
  - "The kotlin.time.Instant mangled-method finding is disclosed in docs/FEATURE_PARITY.md with explicit, up-front framing that it is a Scala 3/dotty codegen limitation on a real, underived kotlin-stdlib classfile -- NOT a Kettle derivation gap -- mirroring the existing Arrow cross-file flatMap bullet's own framing, so as not to mislead a reader into attributing a non-engine-gap to Kettle. kotlinx-coroutines-core's own zero-new-gap outcome is recorded as a plain sentence in the same bullet rather than a separate, empty entry."
  - "The collision-check probe derives both headline jars independently inside kettle-testkit (never reaching across to kettle-coroutines-runtime's own separate DeriveKettleJar task), per the plan's own interface note that the two derivations are independent and both legitimate."
  - "The coroutines half of the combined probe reproduces CoroutineTypesTest's own CompletableDeferred(\"done\")/isCompleted/getCompleted round trip as a plain JVM call directly against the derived coroutines jar, never through kettle-coroutines-runtime's own suspend/Flow bridge machinery (a different module)."

patterns-established:
  - "A phase-closing collision check that measures real zip-entry/tasty-facade overlap directly (not merely 'no compile error'), now applied a third time (Phase 90, Phase 91, Phase 92), confirming it as a reusable, library-count-agnostic pattern even at a 2-library scale."

requirements-completed: [COMMUNITY-11, COMMUNITY-12]

# Metrics
duration: ~1h10m
completed: 2026-10-20
---

# Phase 92 Plan 03: Closing -- Cross-Library Collision Check, Gate Evidence & Known-Gap Disclosure Summary

**Confirmed zero package-namespace collision across kotlinx-datetime-jvm-0.8.0 and
kotlinx-coroutines-core-jvm-1.11.0's derived jars, ran two clean module-scoped gates (kettle-testkit and
kettle-coroutines-runtime) with zero engine fixes anywhere in the phase, disclosed one new Known gap in
`docs/FEATURE_PARITY.md` framed explicitly as a non-Kettle Scala 3/dotty interop limitation, and ticked
COMMUNITY-11/12 Complete with their real, unrounded verdicts -- both FULL PASS, the first sweep wave this
milestone to land zero PARTIAL/BLOCKED.**

## Performance

- **Duration:** ~1h10m of active tool-calling (one failed-then-fixed collision-test run, ~16s each; the
  two module-scoped gates, 5m 23s and 57s respectively)
- **Completed:** 2026-10-20
- **Tasks:** 3/3 completed
- **Files modified:** 2 created, 5 modified

## Accomplishments

- Wrote `CoroutinesDatetimeCollisionTest.kt` and ran it for real: derived `kotlinx-datetime-jvm-0.8.0.jar`
  and `kotlinx-coroutines-core-jvm-1.11.0.jar` independently inside `kettle-testkit`, found **zero**
  duplicate `.class`/`.tasty` entries and **zero** Scala packages receiving a `$package` facade from both
  jars, then compiled one already-passing call per library (`LocalDate` common+jvm round trip;
  `CompletableDeferred("done")`'s `isCompleted`/`getCompleted` round trip, reproduced as a plain JVM call
  directly against the derived coroutines jar) on one shared, de-duplicated classpath under `-Werror` with
  zero Dotty "Toplevel definition" package-merge errors, and executed it on a real JVM for the exact
  expected result `"2024-01-01|2024-01-01|true|done"`.
- The first compile attempt failed with `Cannot resolve reference to type dev.kettle.runtime.type.CoroutineSuspended`
  -- fixed by adding `kettle-runtime`'s own jar to the combined classpath (the same mechanism
  `ArrowConsumerProofTest.kettleRuntimeJar` already names for an unrelated library, resolved via
  `Class.forName("dev.kettle.runtime.FutureContinuation").protectionDomain.codeSource.location`), after
  which the test passed cleanly on the first real run.
- Computed the phase base (`661b646a`) and confirmed, across all 7 of this phase's own commits, zero
  changes under `*/src/main/*` and zero `*.gradle.kts` changes (the sole Gradle-touching change is 92-01's
  own `gradle/libs.versions.toml` version-catalog bump) -- no Kettle engine fix landed anywhere in this
  phase's diff, per the milestone's binding scope override.
- Ran both real module-scoped gates: `./gradlew :kettle-testkit:test --rerun --console=plain` (`BUILD
  SUCCESSFUL in 5m 23s`, 336 tests / 0 failures / 0 errors / 1 pre-existing skip -- the same
  standing-baseline `ContextReuseCanaryTest` wall-clock canary spike, with the 333 -> 336 delta accounted
  for by this phase's own 3 new test methods) and `./gradlew :kettle-coroutines-runtime:test --rerun --console=plain`
  (`BUILD SUCCESSFUL in 57s`, 15 tests / 0 failures / 0 errors / 0 skipped).
- Wrote `92-GATE-EVIDENCE.md`, aggregating both libraries' verdicts (copied byte-for-byte, re-verified with
  `grep -F` against each source evidence file), the scope notes, the collision check result
  (`COLLISION-CHECK: ZERO COLLISION`), both module gates with per-failure attribution (empty -- zero
  failing test classes in either run), and the zero-engine-fix proof, ending in `PHASE92-GATE: PASS`.
- Added one new Known-gap bullet to `docs/FEATURE_PARITY.md`: `kotlin.time.Instant`'s mangled
  `plus-LRDsOJo`/`minus-LRDsOJo` reachability finding, framed up front as a Scala 3/dotty codegen
  limitation on a real, underived `kotlin-stdlib` classfile -- explicitly NOT a Kettle derivation gap,
  mirroring the existing Arrow `flatMap` bullet's own framing -- plus a plain statement that
  `kotlinx-coroutines-core` found zero new gap this wave.
- Ticked COMMUNITY-11/12 Complete in `REQUIREMENTS.md` with each library's real measured FULL PASS verdict
  appended inline, and set each traceability row to `Complete (FULL PASS)`; hand-edited `ROADMAP.md`'s
  Phase 92 checkbox, all three plan checkboxes, and the Progress row (`3/3 | Complete | 2026-10-20`);
  prepended a new `STATE.md` status entry summarizing the close, with the previous Phase 91 status moved
  under `Previously:`; finalized `92-VALIDATION.md` (status: complete, `nyquist_compliant`/
  `wave_0_complete` both true, all 7 Per-Task Verification Map rows flipped to green, Scope Decision
  confirmations added, all Sign-Off checkboxes ticked, `**Approval:** approved 2026-10-20`).

## Task Commits

Each task was committed atomically:

1. **Task 1: Cross-library namespace collision check across the two wave-3 derived jars** - `60c3ba53` (test)
2. **Task 2: Dual module gate with failure attribution, zero-engine-fix check, and 92-GATE-EVIDENCE.md** - `f242db98` (docs)
3. **Task 3a: Disclose Known gaps in FEATURE_PARITY.md** - `5d7b9b72` (docs)
3. **Task 3b: Hand-close REQUIREMENTS/ROADMAP/STATE/VALIDATION bookkeeping** - `a5de1e17` (docs)

Per the plan's own Task 3 instructions, step 1 (the `docs/FEATURE_PARITY.md` disclosure) was committed
separately from steps 2-5 (the REQUIREMENTS/ROADMAP/STATE/VALIDATION bookkeeping), mirroring the Phase
90/91 closing-plan precedent.

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoroutinesDatetimeCollisionTest.kt` - Flat
  collision-check class: file-private jar-selection/entry-inspection helpers, one `@Test` method that
  derives both libraries independently, compares raw zip entries and `$package`-facade directories across
  them, de-duplicates the union sibling classpath by artifact identity, adds `kettle-runtime`'s own jar for
  the coroutines jar's `CoroutineSuspended`-marker reference, and compiles+runs one already-passing call
  per library on one shared classpath.
- `.planning/phases/92-sweep-wave-3-coroutines-datetime-reconfirmation/92-GATE-EVIDENCE.md` - Phase base,
  both libraries' evidence rows and verdict lines, scope notes, the cross-library collision result, both
  attributed module gates, the zero-engine-fix proof, and `PHASE92-GATE: PASS`.
- `docs/FEATURE_PARITY.md` - 1 new Known-gap bullet (`kotlin.time.Instant`'s mangled-method reachability
  finding, explicitly disclosed as non-Kettle).
- `.planning/REQUIREMENTS.md` - COMMUNITY-11/12 ticked Complete with measured FULL PASS verdicts;
  traceability table updated.
- `.planning/ROADMAP.md` - Phase 92 checkbox, 3 plan checkboxes, Progress row set to `3/3 | Complete`.
- `.planning/STATE.md` - New status entry for Phase 92's close; prior status preserved under `Previously:`.
- `.planning/phases/92-sweep-wave-3-coroutines-datetime-reconfirmation/92-VALIDATION.md` - Finalized:
  complete status, all rows green, Scope Decision confirmations, Sign-Off approved.

## Decisions Made

- Both verdicts are recorded exactly as the two prior plans measured them (FULL PASS, FULL PASS) -- this
  closing plan's own job is accurate aggregation and disclosure, not re-judgment.
- The `kotlin.time.Instant` mangled-method finding is disclosed with up-front, unambiguous framing that it
  is a Scala 3/dotty codegen limitation on a real, underived stdlib classfile, not a Kettle engine gap --
  following the orchestrator's explicit instruction to err toward not inflating a non-engine-gap into a
  misleading FEATURE_PARITY entry, while still satisfying the plan's own instruction to name the finding
  precisely (`plus-LRDsOJo`/`minus-LRDsOJo`) and state the working alternative.
- `kotlinx-coroutines-core`'s own zero-new-gap outcome is folded into the same bullet as one plain sentence
  rather than a separate entry, since it has no distinct content to disclose.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added kettle-runtime's own jar to the collision test's combined classpath**
- **Found during:** Task 1 (first real run of `CoroutinesDatetimeCollisionTest`)
- **Issue:** The combined compile failed with `Cannot resolve reference to type dev.kettle.runtime.type.CoroutineSuspended` -- the derived coroutines jar's own suspend-fn-shaped signatures (inherited, e.g., by `Deferred`) pickle a reference to kettle-runtime's `CoroutineSuspended` marker type, which scalac needs on the classpath to resolve the facade at all, even for a call site that never itself suspends.
- **Fix:** Added a `kettleRuntimeJar` val (resolved via `Class.forName("dev.kettle.runtime.FutureContinuation").protectionDomain.codeSource.location`, the identical mechanism `ArrowConsumerProofTest.kettleRuntimeJar` already uses for an unrelated library) to the combined compile+run classpath.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoroutinesDatetimeCollisionTest.kt`
- **Verification:** Re-ran `./gradlew :kettle-testkit:test --tests "*CoroutinesDatetimeCollisionTest*" --rerun --console=plain` -- `BUILD SUCCESSFUL`, `PASSED`, with the exact expected combined value.
- **Committed in:** `60c3ba53` (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking)
**Impact on plan:** No engine code touched; a test-classpath fix needed to resolve a real, already-known
mechanism (the same one `ArrowConsumerProofTest` already names). No scope creep.

## Issues Encountered

None beyond the documented deviation above. Both the collision test (after the one classpath fix) and the
full dual module gate passed on their first subsequent attempt with no further debugging needed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 92 is now CLOSED: 3/3 plans, COMMUNITY-11/12 both Complete with honest, measured FULL PASS
  verdicts -- the first sweep wave this milestone to close with zero PARTIAL/BLOCKED.
- Phase 93 (Closing -- Disclosure, Full Collision Check & Blanket Gate) is the milestone's final remaining
  phase, depending on Phases 90, 91, and 92 (all now closed).
- One new Known-gap bullet in `docs/FEATURE_PARITY.md` (the `kotlin.time.Instant` mangled-method finding)
  is available for Phase 93's own closing-disclosure aggregation pass, already citing its own evidence test
  class path.
- No blockers. This plan's own files are fully disjoint from Phase 93's expected scope (a full 10-library
  cross-sweep collision check and the one reserved blanket gate).

---
*Phase: 92-sweep-wave-3-coroutines-datetime-reconfirmation*
*Completed: 2026-10-20*

## Self-Check: PASSED

- FOUND commit: `60c3ba53`
- FOUND commit: `f242db98`
- FOUND commit: `5d7b9b72`
- FOUND commit: `a5de1e17`
- FOUND: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoroutinesDatetimeCollisionTest.kt`
- FOUND: `.planning/phases/92-sweep-wave-3-coroutines-datetime-reconfirmation/92-GATE-EVIDENCE.md`
- FOUND: `docs/FEATURE_PARITY.md`
- FOUND: `.planning/REQUIREMENTS.md`
- FOUND: `.planning/ROADMAP.md`
- FOUND: `.planning/STATE.md`
- FOUND: `.planning/phases/92-sweep-wave-3-coroutines-datetime-reconfirmation/92-VALIDATION.md`
- `./gradlew :kettle-testkit:test --tests "*CoroutinesDatetimeCollisionTest*" --rerun --console=plain` reported `BUILD SUCCESSFUL`, 1/1 test `PASSED`.
- `./gradlew :kettle-testkit:test --rerun --console=plain` reported `BUILD SUCCESSFUL in 5m 23s`, 336 tests / 0 failures / 0 errors / 1 pre-existing skip.
- `./gradlew :kettle-coroutines-runtime:test --rerun --console=plain` reported `BUILD SUCCESSFUL in 57s`, 15 tests / 0 failures / 0 errors / 0 skipped.
