---
phase: 35-scala-3-9-lts-matrix-bump
plan: 03
subsystem: testing
tags: [scala3, tasty, gradle, version-matrix, kettle-testkit]

requires:
  - phase: 35-scala-3-9-lts-matrix-bump
    provides: "35-02's kettle-tasty-emitter version-guard repairs, both legs green (54c/438t/0f)"
provides:
  - "kettle-testkit's three version-conditional test-code sites (2 smoke-test allow-lists,
    ConsumerJarProofTest's two divergence branches) now name 3.9.0 explicitly"
  - "a real captured CSPIKE-01 stdout marker proving the newest-leg -help scan actually runs on
    3.9.0, behaviour identical to the prior 3.8.4 measurement"
  - "Open Question 2 RESOLVED in writing: TooNewMetadataVersionAssemblyTest's '99.0.0' assertion
    checks Kettle's own internally-generated Diagnostic.reason, never scalac's own diagnostic
    text -- provably independent of which Scala matrix leg runs it"
  - "Http4kConsumerProofTest's Wildcard JVM-execution residual (triage A8) real 3.9.0 reading:
    identical stale Object.toString() shape, no new divergence, ready for 35-05 to route"
  - "a real, both-legs :kettle-testkit:test sweep (45c/223t/0f on both 3.9.0 and 3.3.8, +0c/+0t
    vs. the 34.1-08 baseline) with UNEXPECTED COUNT: 0"
  - "evidence hygiene across Phases 30-34.1's own shared-recorder transcripts: 7 pure-noise
    rewrites reverted, 6 genuine already-landed-fix reflections kept, every -scala-3.9.0.txt
    variant committed as fresh first-time-on-3.9.0 evidence"
affects: [35-05, 35-06-closing-gate]

tech-stack:
  added: []
  patterns:
    - "A RECORDED-not-hard-asserted probe (Wildcard's JVM-execution marker) is the right shape
      for a residual whose exact behaviour might shift between environments/legs without that
      shift being a test failure -- it stays green while still capturing the real value for
      later routing."
    - "Re-running an old phase's test suite for the first time since a later phase fixed the bug
      it was probing regenerates that phase's own evidence transcript to reflect the fix --
      distinguish this (KEEP) from genuinely volatile fields like temp paths, Object.hashCode()
      suffixes, or a per-run TASTY UUID (REVERT)."

key-files:
  created:
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-03-testkit-sweep-scala-3.9.0.txt
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-03-testkit-sweep-scala-3.3.8.txt
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-03-measured-3.9.0-divergences.txt
    - "~60 -scala-3.9.0.txt evidence transcripts across phases 30/31/32/33/34.1 (first-ever
      3.9.0-leg measurement of each phase's own existing recorder tests)"
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaOracleSmokeTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleSmokeTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt
    - "6 pre-existing evidence transcripts (phases 30-32) whose content reflects already-landed
      Phase 32/34.1 fixes, last regenerated before those fixes landed"

key-decisions:
  - "Both ConsumerJarProofTest divergence branches ('3.8.4' -> becomes '3.9.0' ->) were
    re-measured directly against real scalac 3.9.0, not renamed by assumption -- confirmed
    IDENTICAL to the prior 3.8.4 measurement (bare-.tasty COMPILE-time success, Java-interop
    -shape COMPILE-time failure), so this is a re-confirmation, not a new finding."
  - "Open Question 2 resolved via direct code inspection, not a test run: TooNewMetadataVersionAssemblyTest's
    reason.contains(\"99.0.0\") checks a string Kettle's OWN MetadataModuleExtractor/DerivedJarAssembler
    generates when it detects a synthetic ASM-patched too-new Kotlin @Metadata mv array -- it never
    touches scalac's diagnostics, so it cannot be wording-fragile against Scala 3.9.0's improved
    diagnostics. Confirmed empirically: identical PASS on both legs."
  - "Evidence-hygiene triage (Part D): of 13 tracked evidence files modified by re-running the full
    :kettle-testkit:test suite, 7 were pure noise (temp dir names, Object.hashCode() toString
    suffixes, a ~1-byte TASTY-UUID-driven length shift on the SAME leg run twice) and were reverted;
    6 carried a genuine semantic update reflecting Phase 32/34.1 fixes (MediaType/Handshake
    APPLIEDtpt/162 now fixed, ByteArray descriptor notation Lkotlin/ByteArray; -> [B) that these
    files simply hadn't been regenerated since -- kept."

requirements-completed: []

duration: ~40min (continuation after a session rate-limit interruption mid-execution)
completed: 2026-09-12
---

# Phase 35 Plan 03: kettle-testkit Version-Guard Repairs Summary

**kettle-testkit's three remaining hardcoded 3.8.4-vs-3.3.8 sites repaired for 3.9.0, both named
residuals (Open Question 2, Wildcard's JVM-execution bug) resolved/re-measured in writing, and a
full both-legs sweep (45c/223t/0f each) confirms zero regressions -- plus a careful evidence-hygiene
pass across five OLDER phases' own shared-recorder transcripts, keeping the ones that finally
reflect already-landed fixes and reverting the ones that were just noise.**

## Performance

- **Duration:** ~40 min (continuation of an executor run interrupted mid-Task-3 by a session rate
  limit; resumed directly rather than re-spawning, since the interrupted diff was small, complete,
  and independently re-verified against a real build before committing)
- **Completed:** 2026-09-12
- **Tasks:** 3 planned, all completed
- **Files modified:** 3 source/test files + 6 kept pre-existing evidence transcripts
- **Files created:** 3 this plan's own evidence files + ~60 first-ever 3.9.0-leg transcripts from
  older phases' own tests

## Accomplishments
- `ScalaOracleSmokeTest`/`ConsumerJarOracleSmokeTest`'s matrix-leg allow-lists now name `3.9.0`
  explicitly.
- `ConsumerJarProofTest`'s two `"3.8.4" ->` divergence branches become `"3.9.0" ->`, each
  re-measured against real scalac 3.9.0 and confirmed IDENTICAL to the prior measurement; both
  `else -> error(...)` tripwires survive.
- The newest-leg CSPIKE-01 `-help` scan's real captured marker (`[CSPIKE-01] 3.9.0 -help output
  scanned...`) confirms no named classpath-level tasty-resolution flag exists beyond `-from-tasty`,
  identical to 3.8.4.
- Open Question 2 resolved in writing: `TooNewMetadataVersionAssemblyTest` never touches scalac's
  own diagnostics, so it cannot be wording-fragile against Scala 3.9.0's improved diagnostics.
- `Http4kConsumerProofTest`'s Wildcard residual real 3.9.0 reading captured verbatim
  (`org.http4k.core.Wildcard$@453ff774`) -- identical stale-toString shape, no new divergence.
- Full both-legs `:kettle-testkit:test` sweep: 45 classes / 223 tests / 0 failures on BOTH the
  default (3.9.0) and LTS (3.3.8) legs, `+0c/+0t` vs. the 34.1-08 baseline, `UNATTRIBUTED DELTAS: 0`,
  `UNEXPECTED COUNT: 0`.
- Evidence-hygiene pass across Phases 30-34.1's own shared-recorder transcripts: 7 noise-only
  rewrites reverted, 6 genuine already-landed-fix reflections (MediaType/Handshake A1FIX-01,
  ByteArray descriptor notation) kept, and every newly-generated `-scala-3.9.0.txt` variant
  committed as fresh, first-ever-on-3.9.0 evidence for those phases' own claims.

## Task Commits

Each task was committed atomically:

1. **Task 1 + Task 2: smoke-test allow-lists + ConsumerJarProofTest divergence branches** - `28dabe1` (feat)
2. **Task 3: full both-legs sweep + classified failure inventory + evidence hygiene** - `dc4d2fd` (docs)

_No separate plan-metadata-only commit was needed beyond this SUMMARY/STATE/ROADMAP update._

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaOracleSmokeTest.kt` - allow-list now checks `"3.9.0"` instead of `"3.8.4"`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleSmokeTest.kt` - identical allow-list fix
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt` - two `"3.8.4" ->` branches become `"3.9.0" ->`, re-measured; KDoc updated to describe the current matrix
- `.planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-03-testkit-sweep-scala-3.9.0.txt` / `-3.3.8.txt` - real JUnit-XML-derived both-legs sweep transcripts
- `.planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-03-measured-3.9.0-divergences.txt` - CSPIKE-01 marker, Open Question 2 resolution, Wildcard reading, failure inventory
- 6 pre-existing Phase 30-32 evidence transcripts kept with updated content reflecting already-landed fixes (see key-decisions)
- ~60 new `-scala-3.9.0.txt` evidence transcripts across Phases 30/31/32/33/34.1 (side effect of running their own tests for the first time on the new leg)

## Decisions Made
See frontmatter `key-decisions` for the full rationale on the divergence-branch re-measurement,
Open Question 2's resolution, and the evidence-hygiene triage criteria.

## Deviations from Plan

### Auto-fixed / Continuation Notes

**1. [Session rate limit, not a plan defect] Execution interrupted mid-Task-3**
- **Found during:** the original executor agent's Task 3 (full sweep), after Task 1+2 were already
  verified complete on its own account ("All Task 2 acceptance criteria pass").
- **Issue:** the session hit Claude's own API rate limit mid-run, before Task 1+2 could be
  committed and before Task 3's sweep began.
- **Fix:** the interrupted Task 1+2 diff (3 files, already stated as acceptance-criteria-clean by
  the original executor) was independently re-verified with a real build
  (`./gradlew :kettle-testkit:test --tests "*ScalaOracleSmokeTest*" --tests
  "*ConsumerJarOracleSmokeTest*" --tests "*ConsumerJarProofTest*" --rerun-tasks`, both legs, 12/12
  PASSED each) before committing, rather than trusted blindly. Task 3 was then executed fresh:
  full sweep, CSPIKE-01 marker capture, Open Question 2 resolution, Wildcard reading, and the
  evidence-hygiene triage, all with real command output.
- **Committed in:** `28dabe1` (Task 1+2), `dc4d2fd` (Task 3)

**2. [Rule 1 - deviation, noted] Task 1 and Task 2 landed in the same files**
- Per the plan's own acceptance criteria being satisfied together, Task 1 (smoke tests) and Task 2
  (ConsumerJarProofTest) are committed together rather than split, matching the interleaved-edit
  pattern the original executor had already established before the interruption.

---

**Total deviations:** 1 process note (rate-limit continuation, not a plan or code defect), 1 Rule-1
commit-grouping deviation.
**Impact on plan:** None on scope or correctness -- every task's acceptance criteria were
independently re-verified against real build output before being treated as complete.

## Issues Encountered
None beyond the rate-limit interruption noted above, fully resolved by direct continuation.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `kettle-testkit` is fully green on both matrix legs (45c/223t/0f each), with every
  version-conditional site this module owns now explicit about 3.9.0 and every branch's value
  real-measured rather than assumed.
- `35-03-measured-3.9.0-divergences.txt` gives 35-05 a ready-made residual-routing input: the
  Wildcard reading (identical, no new divergence) and confirmation that Open Question 2 needs no
  further action.
- SCALA39-01/SCALA39-02 remain unticked in `.planning/REQUIREMENTS.md`, as required -- only 35-06
  may tick them.
- Ready for 35-04 (docs currency sweep, already running/complete in parallel this wave) and then
  35-05 (Arrow rung-3 proof).

---
*Phase: 35-scala-3-9-lts-matrix-bump*
*Completed: 2026-09-12*

## Self-Check: PASSED

All claimed files confirmed present on disk (3 new evidence files, this SUMMARY.md, 3 modified
source/test files, 6 kept pre-existing evidence files). Both claimed commits (`28dabe1`, `dc4d2fd`)
confirmed present in `git log --oneline --all`. Full both-legs sweep re-verified via real
`./gradlew` output before this summary was written, not assumed from the interrupted agent's
self-report.
