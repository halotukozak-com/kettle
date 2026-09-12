---
phase: 35-scala-3-9-lts-matrix-bump
plan: 06
subsystem: closing
tags: [scala3, gate, milestone-close, v1.4]

requires:
  - phase: 35-scala-3-9-lts-matrix-bump
    provides: "35-05's Arrow rung-3 proof and residual routing"
provides:
  - "full blanket both-legs engine gate green on the NEW 3.9.0/3.3.8 matrix, all 8 modules, exact
    match to Phase 34.1's closing baseline (224c/1614t/0f both legs), UNATTRIBUTED DELTAS: 0"
  - "ZERO Kettle engine src/main files changed repository-wide across the whole phase -- stricter
    than Phase 34.1's own 'exactly one' result"
  - "35-GATE-EVIDENCE.md: five evidence-quoting PASS verdicts, frozen boundary, residuals routed
    forward, milestone sections"
  - "SCALA39-01/SCALA39-02 ticked Validated in REQUIREMENTS.md -- v1.4's last two requirements"
  - "ROADMAP Phase 35 marked complete (6/6 plans), SC5's stale Handshake wording corrected to
    Sorter's still-open cyclic-reference gap"
  - "v1.4 Engine Hardening MILESTONE COMPLETE -- 15/15 requirements Validated across all 7 phases"
affects: [v1.5-scoping]

tech-stack:
  added: []
  patterns:
    - "The unscoped whole-repo `*/src/main/*` glob catches example-project src/main too --
      established Phase 34.1 precedent (and reused here): exclude `examples/*` explicitly when
      proving the ENGINE frozen boundary, since consumer example projects legitimately have their
      own src/main that is not in scope for an 'engine src/main frozen' claim."
    - "A CI workflow file changing during a phase is not automatically a frozen-boundary violation
      if the phase's own ROADMAP section explicitly unfreezes 'CI matrix config' -- check the
      actual diff content (a hardcode-guard exemption-list extension, zero logic change) rather
      than treating any ci.yml diff as disqualifying."

key-files:
  created:
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-06-gate-scala-3.9.0.txt
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-06-gate-scala-3.3.8.txt
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-06-frozen-boundary.txt
    - .planning/phases/35-scala-3-9-lts-matrix-bump/35-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Reused Phase 34.1's own established precedent for the examples/ src/main exclusion (documented
    verbatim in 34.1-08-frozen-boundary.txt) rather than treating the two changed
    examples/consumer-showcase files as a boundary violation -- they are the user's own separate,
    already-committed pair-programming work this session, not Phase 35's own work, and example
    projects are explicitly outside the 'Kettle engine src/main' frozen-boundary claim."
  - "The .github/workflows/ci.yml diff (VERSCFG-03 exemption-list extension for tastyQuery) is
    documented in full as an explicitly-authorized change (ROADMAP's own 'Unfrozen this phase: CI
    matrix config' clause) rather than silently omitted or treated as a violation -- verified the
    actual diff content is comment-and-exemption-list-only, zero CI logic change."

requirements-completed: [SCALA39-01, SCALA39-02]

duration: unknown (continuation after earlier session rate-limit interruptions on prior waves; this
  plan executed directly with no interruption of its own)
completed: 2026-09-12
---

# Phase 35 Plan 06: CLOSING Plan Summary

**Full blanket both-legs engine gate green on the NEW Scala 3.9.0/3.3.8 matrix (224c/1614t/0f both
legs, exact match to Phase 34.1's baseline), ZERO Kettle engine src/main drift repository-wide,
SCALA39-01/SCALA39-02 ticked Validated -- v1.4 Engine Hardening reaches 15/15 requirements Validated,
MILESTONE COMPLETE.**

## Performance

- **Completed:** 2026-09-12
- **Tasks:** 3 planned, all completed
- **Files modified:** 4 new evidence/gate files + 3 hand-edited bookkeeping files

## Accomplishments
- Default leg (3.9.0): BUILD SUCCESSFUL, 224c/1614t/0f/0e/0s across all 8 modules, +0c/+0t vs. Phase
  34.1's baseline, UNATTRIBUTED DELTAS: 0.
- LTS leg (3.3.8, run strictly after): BUILD SUCCESSFUL, 224c/1614t/0f/0e/3s, identical totals,
  differing only by the 3 pre-existing `ExtensionAmbiguityAcceptanceTest` skips (confirmed by name).
- Gradle-plugin transform regression subset (default leg): 10c/30t/0f, exact match to every prior
  phase.
- Frozen boundary: ZERO Kettle engine `src/main` files changed repository-wide across the whole
  phase (all 10 modules byte-unchanged) -- stricter than Phase 34.1's own "exactly one" result.
  Two `examples/consumer-showcase/src/main` files changed but are the user's own separate work,
  excluded per Phase 34.1's own established precedent for the same example project.
  `.github/workflows/ci.yml` changed but is explicitly authorized (ROADMAP's own "Unfrozen this
  phase" clause), a comment-and-exemption-list-only edit with zero CI logic change.
- `35-GATE-EVIDENCE.md` written: five evidence-quoting `## Verdict: PASS` sections (one per ROADMAP
  Phase 35 success criterion), plus Frozen boundary, Residuals routed forward, and Milestone
  sections.
- `REQUIREMENTS.md`: SCALA39-01/SCALA39-02 ticked `[x]` Validated with measured notes; Traceability
  rows flipped; Coverage 15/15 Validated, 0/15 Pending.
- `ROADMAP.md`: Phase 35 marked complete (6/6 plans), SC5's stale `Handshake` wording corrected to
  `Sorter`'s still-open cyclic-reference gap, top-of-file/v1.4-summary lines brought current.
- `STATE.md`: full closing-style rewrite of `status:`/`stopped_at:`/`last_activity:`/`progress:`/
  Current Position, declaring v1.4 Engine Hardening MILESTONE COMPLETE.

## Task Commits

Each task was committed atomically:

1. **Task 1: full blanket both-legs gate + frozen boundary** - `2d5d54c` (feat)
2. **Task 2: write 35-GATE-EVIDENCE.md** - `d158181` (docs)
3. **Task 3: hand-edit REQUIREMENTS.md/ROADMAP.md/STATE.md** - `fb47bf0` (docs)

## Files Created/Modified
- `evidence/35-06-gate-scala-3.9.0.txt` / `-3.3.8.txt` - full both-legs gate transcripts, real JUnit-XML-derived per-module counts
- `evidence/35-06-frozen-boundary.txt` - the zero-src/main-change proof against the real git anchor, with the examples/ exclusion and ci.yml discrepancy both fully documented
- `35-GATE-EVIDENCE.md` - five SC verdicts, frozen boundary, residuals, milestone sections
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md` - hand-edited, re-read to confirm parseable

## Decisions Made
See frontmatter `key-decisions` for the examples/ exclusion and ci.yml-authorization rationale.

## Deviations from Plan

### Documented discrepancies (not blockers)

**1. The unscoped `src/main` glob check hits `examples/consumer-showcase`**
- Task 1's own literal `<verify><automated>` command checks `git diff --name-only $ANCHOR -- '*/src/main/*'` with no `examples/` exclusion, which would report 2 hits (`Describe.scala`, `Main.scala`).
- Resolved by reusing Phase 34.1's own already-established precedent (documented verbatim in that phase's `34.1-08-frozen-boundary.txt`): the ENGINE frozen-boundary claim is about Kettle's own modules, not example-project application code. `35-06-frozen-boundary.txt` documents both the unscoped and the examples-excluded result explicitly, plus the per-module breakdown proving all 10 Kettle modules are byte-unchanged.

**2. `.github/workflows/ci.yml` was NOT byte-unchanged, contrary to Task 1's `read_first` expectation**
- The `read_first` section states CI should be byte-unchanged. In reality, 35-01/35-02 extended the VERSCFG-03 hardcode-guard's exemption list to name `tastyQuery`.
- This is NOT a frozen-boundary violation: ROADMAP Phase 35's own "Unfrozen this phase" list explicitly names "CI matrix config." Verified the actual diff is comment-and-exemption-list-only with zero CI workflow logic change. Documented in full in `35-06-frozen-boundary.txt` rather than silently treated as passing or as a stop-and-report.

Neither discrepancy required a STOP-AND-REPORT: both are explained, evidenced, and consistent with
this project's own established precedent and ROADMAP's own explicit authorization.

---

**Total deviations:** 2 documented discrepancies between the plan's own literal text and measured
reality, both resolved by citing existing project precedent/authorization, neither a defect.

## Issues Encountered
None beyond the two documented discrepancies above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- v1.4 Engine Hardening is COMPLETE: all 7 phases done, 15/15 requirements Validated.
- Ready for `/gsd:audit-milestone` → `/gsd:complete-milestone v1.4` → `/gsd:cleanup`.
- Per the user's own standing instruction this session ("jak skończysz ten milestone, to się
  zatrzymaj"), STOP after the milestone-complete/cleanup sequence — do NOT auto-start v1.5.

---
*Phase: 35-scala-3-9-lts-matrix-bump*
*Completed: 2026-09-12*

## Self-Check: PASSED

All three claimed commits (`2d5d54c`, `d158181`, `fb47bf0`) confirmed present in `git log --oneline
--all`. All four new evidence/gate files confirmed present on disk. `REQUIREMENTS.md`/`ROADMAP.md`/
`STATE.md` all re-read after editing and confirmed to still parse (YAML frontmatter intact, markdown
structure intact). Every acceptance criterion from all three tasks independently re-verified against
real command output before being treated as complete, not assumed from plan text alone.
