---
phase: 35-scala-3-9-lts-matrix-bump
plan: 05
subsystem: acceptance
tags: [scala3, arrow, rung3, residual-routing, triage]

requires:
  - phase: 35-scala-3-9-lts-matrix-bump
    provides: "35-03/35-04's completed both-legs kettle-testkit sweep and docs currency (Wave 3)"
provides:
  - "Arrow rung-3 proof on real scalac 3.9.0: real derive -> real compile -> real JVM execution,
    with the compiler version independently proven via the real Bloop/BSP resolved artifact path,
    zero examples/ edits"
  - "every still-open v1.5 residual this phase could reach (A8 Wildcard, A9 Sorter, A10
    AppliedIntRepo) carries a dated Scala 3.9.0 reading in both shared triage docs, IDENTICAL to
    the prior 3.8.4 measurement in every case"
  - "A6/A7's emission-side, compiler-version-insensitive framing stated explicitly"
  - "okio.ByteString's A1 status stays explicitly UNMEASURED, not silently implied fixed"
  - "ROADMAP SC5's stale Handshake example substituted with Sorter's cyclic-reference gap, ready
    for 35-06 to cite"
affects: [35-06-closing-gate]

tech-stack:
  added: []
  patterns:
    - "A residual that fires at Kettle's own EMISSION time (before any scalac reads the output) is
      provably compiler-version-insensitive by construction -- state that explicitly rather than
      re-testing it against every new matrix leg for no reason."

key-files:
  created:
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-05-arrow-rung3-scala-3.9.0.txt
  modified:
    - .planning/research/unsupported-construct-triage.md
    - .planning/research/post-v1.4-candidates.md

key-decisions:
  - "Sorter's cyclic-reference gap (A9) is the substitute for ROADMAP SC5's stale Handshake example,
    not Wildcard or the Lens bug -- it is the only still-open residual that is genuinely
    compiler-read-time (a real dotc [E046] produced by scalac reading Kettle's TASTY), so 'does it
    behave differently on 3.9?' is a meaningful question, and it was already pinned by an existing
    test (A1ClassLevelFBoundShapeAcceptanceTest) that 35-02's own sweep re-ran for free."
  - "Compiler version proof used method (b) from the plan (inspecting the real resolved artifact
    path) via the Bloop/BSP project config scala-cli itself generated for this exact run -- more
    precise than a bare Coursier cache directory listing, since it's the literal classpath entry
    passed to the compiler, not just an artifact that happens to exist in cache with an
    ambiguous mtime."

requirements-completed: []

duration: unknown (continuation after a session rate-limit interruption on the prior wave; this
  plan executed directly, no interruption of its own)
completed: 2026-09-12
---

# Phase 35 Plan 05: Arrow Rung-3 Proof + Residual Routing Summary

**Real derive -> real scalac 3.9.0 compile -> real JVM execution of the Arrow acceptance fixture,
all three rungs PASS with the compiler version independently proven; every still-open v1.5 residual
this phase could reach reads IDENTICAL to its 3.8.4 measurement; Sorter's cyclic-reference gap
substitutes for ROADMAP SC5's stale Handshake example.**

## Performance

- **Completed:** 2026-09-12
- **Tasks:** 2 planned, both completed
- **Files modified:** 2 shared triage docs + 1 new evidence file

## Accomplishments
- Arrow rung-3 proof: Step 1 (publish Kettle's 5 modules) BUILD SUCCESSFUL; Step 2 (real kotlinc +
  real Kettle plugin publish kotlin-lib) BUILD SUCCESSFUL, no stale-cache incident; Step 3
  (`scala-cli run ... --scala 3.9.0`) "Compiled project (Scala 3.9.0, JVM (21))", full expected
  stdout across all six markers, ending "Done."
- Compiler version independently proven: the real Bloop/BSP project config names the exact resolved
  `scala3-compiler_3-3.9.0.jar` classpath entry used for this compile.
- Zero `examples/` edits (`git status --porcelain examples/` clean); `Main.scala`'s `//> using
  scala 3.3.8` directive untouched.
- A8 (Wildcard), A9 (Sorter), A10 (AppliedIntRepo) all re-measured against real scalac 3.9.0:
  IDENTICAL to 3.8.4, zero diagnostic-wording drift.
- A6 (Lens `owner = null`) and A7 (`FBOUNDED_METHOD_TYPE_PARAMETER`) explicitly framed as
  emission-side and compiler-version-insensitive by construction.
- `okio.ByteString`'s A1 status recorded as deliberately UNMEASURED, unchanged by this phase.
- Both shared triage docs now state explicitly: "Phase 35 found 0 residual(s) that reproduce only
  on Scala 3.9.0."

## Task Commits

Each task was committed atomically:

1. **Task 1: Arrow rung-3 proof** - `0fa2386` (feat)
2. **Task 2: residual routing + SC5 substitution** - `631cf81` (docs)

_No separate plan-metadata-only commit was needed beyond this SUMMARY/STATE/ROADMAP update._

## Files Created/Modified
- `.planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-05-arrow-rung3-scala-3.9.0.txt` - full 3-step transcript, compiler-version proof, RUNG 1/2/3 verdicts
- `.planning/research/unsupported-construct-triage.md` - dated 3.9.0 readings appended to A6-A10, new ByteString entry, closing statement
- `.planning/research/post-v1.4-candidates.md` - matching readings on Thread 2's "Still open, v1.5" list, Thread 2b, Thread 8, plus a top-level aggregate note

## Decisions Made
See frontmatter `key-decisions` for the SC5-substitute rationale and the compiler-version-proof
method choice.

## Deviations from Plan
None. Both tasks executed as planned with no blocking issues.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- ROADMAP Phase 35 SC3 is provable at rung 3 from the single committed transcript.
- ROADMAP Phase 35 SC5 has a live, still-open subject (Sorter) with a real measurement -- 35-06 can
  write a verdict without depending on the stale Handshake wording, and can fix ROADMAP's own SC5
  text.
- SCALA39-01/SCALA39-02 remain unticked in `.planning/REQUIREMENTS.md`, as required -- only 35-06
  may tick them.
- Ready for 35-06 (the closing plan): full blanket both-legs gate, frozen boundary, GATE-EVIDENCE,
  ROADMAP SC5 wording fix, requirement ticks.

---
*Phase: 35-scala-3-9-lts-matrix-bump*
*Completed: 2026-09-12*

## Self-Check: PASSED

Both claimed commits (`0fa2386`, `631cf81`) confirmed present in `git log --oneline --all`. The new
evidence file and both modified triage docs confirmed present on disk with the exact grep-verifiable
content the plan's acceptance criteria require (checked directly, not assumed).
