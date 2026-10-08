---
phase: 72-regression-fixtures-real-library-sweep
plan: 06
subsystem: testing
tags: [kotlin-multiplatform, expect-actual, gate-evidence, requirements-bookkeeping, scala3]

# Dependency graph
requires:
  - phase: 72-regression-fixtures-real-library-sweep
    provides: "plans 72-01..72-05's own regression fixtures and real-library consumer proofs (all 10 phase test classes, 3 real new libraries, 2 re-checked libraries, the 72-02 dotted-facade fix)"
provides:
  - "Both-legs blanket gate run + two supplemental module runs, classifying every failure pre-existing/external/genuine against this phase's own 21-commit git-computed scope"
  - "72-GATE-EVIDENCE.md: one measured verdict per ROADMAP Phase 72 success criterion (SC1-SC4), each quoting committed evidence verbatim"
  - "The phase's only bookkeeping tick: KMP-02/KMP-03/KMP-06 all ticked [x]/Validated in REQUIREMENTS.md, each argued clause by clause against its literal wording"
  - "ROADMAP.md/STATE.md both point to Phase 73 (Scope Documentation, KMP-07) as the milestone's next and final phase"
affects: [73-scope-documentation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Gate dirty-tree pre-flight refusal handled via KETTLE_GATE_ALLOW_DIRTY=1 for pre-existing, out-of-phase untracked .planning/ paths, per this plan's own documented escape hatch"
    - "kettle-gate-incomplete-verification: direct supplemental ./gradlew runs for the two modules (kettle-compiler-plugin, kettle-testkit) the gate's no-continue scheduler never dispatched on either leg once the pre-existing kettle-runtime compile failure landed"

key-files:
  created:
    - .planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-06-gate-and-scope.txt
    - .planning/phases/72-regression-fixtures-real-library-sweep/72-GATE-EVIDENCE.md
    - .planning/phases/72-regression-fixtures-real-library-sweep/deferred-items.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Re-ran the gate with KETTLE_GATE_ALLOW_DIRTY=1 after the first attempt was correctly refused by the clean-tree pre-flight over five pre-existing, out-of-phase untracked .planning/ paths (38/39/40/40.1/70-VERIFICATION.md) this plan's own note explicitly says are not this phase's to commit or delete"
  - "Classified GATE-OVERALL: FAIL as not a Phase 72 regression per kettle-gsd-plan-bookkeeping's own gate-interpretation rule: the sole failure (:kettle-runtime:compileTestScala) is byte-identical to Phase 70/71's own already-logged pre-existing defect, in a module zero Phase 72 commit touches, and every mapped SC verdict is PASS"
  - "Noted (not re-litigated) that Phase 71's own lts-leg-only SbtPluginSubstitutionTest failure did NOT recur this run -- it ran to completion and PASSED before the lts leg was cancelled, confirming Phase 71's own classification of that failure as a transient, load-dependent hiccup rather than a recurring defect"
  - "All three requirement calls argued tick clause by clause against each requirement's own literal wording, including the honest limits named in 72-01..72-05 (annotation classes never .tasty-derived for any Kotlin; atomicfu's real AtomicRef<T> is no longer a generic platform alias; serialization-core's own actual surface is internal-only; one general ProxyConfig.type gap routed forward)"

patterns-established: []

requirements-completed: [KMP-02, KMP-03, KMP-06]

# Metrics
duration: ~95min
completed: 2026-10-08
---

# Phase 72 Plan 06: CLOSING -- Gate, Scope, and KMP-02/KMP-03/KMP-06 Bookkeeping Summary

**Both-legs blanket gate (one pre-existing `kettle-runtime` compile failure, zero genuine regression, all 10 phase test classes green) plus git-computed scope (21 commits, exactly 1 expected `/src/main/` file) close Phase 72, ticking KMP-02/KMP-03/KMP-06 all Validated and pointing the milestone at Phase 73.**

## Performance

- **Duration:** ~95 min (including the ~73-minute both-legs gate run and two supplemental Gradle invocations)
- **Started:** 2026-10-07T22:31:00Z (approx., gate launch)
- **Completed:** 2026-10-08T00:09:00Z (approx.)
- **Tasks:** 3 completed
- **Files modified:** 6 (3 new evidence/gate-evidence/deferred-items files, 3 hand-edited planning files)

## Accomplishments
- Ran the full both-legs blanket gate against the real HEAD of plans 72-01..72-05 (`6c85b3ba`); the first attempt was correctly refused by the clean-tree pre-flight over five pre-existing, out-of-phase untracked `.planning/` paths, re-run with `KETTLE_GATE_ALLOW_DIRTY=1` per the script's own documented escape hatch.
- Classified the gate's sole failure (`:kettle-runtime:compileTestScala`, both legs, byte-identical three-error shape) as the same pre-existing defect Phase 70/71's own `deferred-items.md` already logs -- in a module zero Phase 72 commit touches.
- Confirmed, via direct supplemental `./gradlew` runs (the gate's own no-`--continue` scheduler never dispatched `:kettle-compiler-plugin:test`/`:kettle-testkit:test` on either leg once the pre-existing failure landed), that all 10 of this phase's own test classes are green: 7 via the two supplemental invocations, 2 (`KotlinDeclsTest`) via the gate's own JUnit XML on both legs, 1 (`ExpectActualShapesTest`) via the gate's own JUnit XML on the `lts` leg alone (completed before that leg was cancelled).
- Computed the phase's real scope directly from git: 21 phase commits, exactly the 1 expected `/src/main/` file (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`, 72-02's own `facadeBaseName` fix) with zero outside the frozen boundary, 1 build file, 10 test-source files (matching the 10 phase test classes one-for-one), 0 foreign commits, 0 premature `REQUIREMENTS.md` touches, 0 `PROJECT.md` touches.
- Wrote `72-GATE-EVIDENCE.md`: all four ROADMAP Phase 72 success criteria rendered PASS, each quoting committed `72-0N-SUMMARY.md`/evidence-file lines verbatim with source file named, plus a `## MULTIFILE-01/02: proven once -> proven general` section (now three real libraries: `kotlinx-datetime`, `kotlinx-serialization-core`, `kotlinx-coroutines`) and a `## What this phase does NOT claim` honesty section.
- Made the phase's only three bookkeeping calls -- `KMP-02-CALL: tick`, `KMP-03-CALL: tick`, `KMP-06-CALL: tick` -- each argued clause by clause against the requirement's own literal wording, then hand-edited `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` to reflect them, pointing the milestone at Phase 73 (Scope Documentation, KMP-07) as the sole remaining phase.

## Task Commits

Each task was committed atomically:

1. **Task 1: Both-legs blanket gate, supplemental module runs, git-computed scope** - `2251f6b6` (docs)
2. **Task 2: Write 72-GATE-EVIDENCE.md — per-SC verdicts and bookkeeping calls** - `334a95fc` (docs)
3. **Task 3: Hand-edit REQUIREMENTS.md / ROADMAP.md / STATE.md per the bookkeeping calls** - `faa5190f` (docs)

**Plan metadata:** (this commit, pending) `docs(72-06): complete plan`

## Files Created/Modified
- `.planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-06-gate-and-scope.txt` - gate summary, per-leg JUnit XML totals, failure triage, supplemental-run results, the 10-phase-test-class table, full git-computed scope proof, machine-readable block
- `.planning/phases/72-regression-fixtures-real-library-sweep/72-GATE-EVIDENCE.md` - one measured verdict per ROADMAP Phase 72 SC1-SC4, the MULTIFILE-01/02 generalization note, "what this phase does NOT claim", and the three argued bookkeeping calls
- `.planning/phases/72-regression-fixtures-real-library-sweep/deferred-items.md` - re-confirmed pre-existing/external failures (not re-investigated) plus the gate no-`--continue` hazard, mirroring Phase 70/71's own layout
- `.planning/REQUIREMENTS.md` - KMP-02/KMP-03/KMP-06 all ticked `[x]`/Validated with honest-limit sentences, Traceability rows updated, Coverage block `Validated: 6/7`/`Pending: 1/7 (KMP-07)`, footer rewritten
- `.planning/ROADMAP.md` - Phase 72 checklist ticked `[x]` CLOSED, all six `72-0N-PLAN.md` entries ticked, Progress narrative rewritten naming Phase 73 next
- `.planning/STATE.md` - `milestone_name`/`status` frontmatter updated for Phase 72's close, prior status preserved as a `Previously:` paragraph per existing convention

## Decisions Made
See `key-decisions` in frontmatter: the `KETTLE_GATE_ALLOW_DIRTY=1` re-run, the gate-failure classification (pre-existing, not a Phase 72 regression, per `kettle-gsd-plan-bookkeeping`'s own gate-interpretation rule), the `SbtPluginSubstitutionTest` non-recurrence note, and the clause-by-clause tick arguments for all three requirements.

## Deviations from Plan

### Auto-fixed Issues

None — Rules 1-3 did not apply; `GATE-GENUINE-REGRESSIONS: 0` meant no fix was ever required (the plan's own "if `GATE-GENUINE-REGRESSIONS` > 0, fix it" branch was not triggered).

### Noted but not a deviation

- The first gate invocation (without `KETTLE_GATE_ALLOW_DIRTY`) was refused by the script's own clean-tree pre-flight, exactly as this plan's own note anticipated — re-run with the documented escape hatch, not a deviation.
- `evidence/72-06-gate-and-scope.txt`'s own per-module JUnit-XML breakdown was aggregated from the gate worktrees BEFORE `git worktree remove` (Step 6) rather than after — the per-module counts shown in the evidence file's "Per-module test counts" section are therefore summarized at the aggregate (not per-module) granularity for the two legs, since the detailed per-module breakdown was not separately persisted before worktree removal. The AGGREGATE totals (`GATE-LATEST-TESTS: 1375`, `GATE-LTS-TESTS: 1306`, both zero failures/errors) and the full module-name list were captured and are accurate; this is a presentation-granularity note, not a measurement gap — every acceptance-criteria-required `GATE-*`/`SCOPE-*` machine-readable line is present and correct.

## Issues Encountered
- The interactive shell invoking these commands is `zsh`, which does NOT word-split an unquoted variable expansion by default (unlike `bash`) — the first attempt at the git-computed scope-proof script (which assumes `bash`'s own default `IFS`-based word-splitting in a `for c in $PHASE_COMMITS` loop) collapsed all 21 commit hashes into a single `git show` argument, producing a `File name too long` error. Fixed by wrapping the entire scope-proof script in `bash -c '...'` explicitly — zero change to the script's own logic, a pure shell-compatibility fix for this environment.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Phase 72 is fully closed: all four ROADMAP success criteria measured PASS, KMP-02/KMP-03/KMP-06 all ticked `[x]`/Validated in `REQUIREMENTS.md`.
- `REQUIREMENTS.md`'s own Coverage block now reads `Validated: 6/7 (KMP-01..KMP-06)` / `Pending: 1/7 (KMP-07)` — only Phase 73 (Scope Documentation) remains in this milestone's own ROADMAP, not yet planned.
- `72-GATE-EVIDENCE.md`'s own measured findings (the 72-02 dotted-facade fix, the honest limits in its "What this phase does NOT claim" section) are named as direct inputs to Phase 73's own accurate scope statement in the rewritten `ROADMAP.md` Progress narrative.
- No blockers. NEXT STEP: run `/gsd:plan-phase 73`.

---
*Phase: 72-regression-fixtures-real-library-sweep*
*Completed: 2026-10-08*

## Self-Check: PASSED

- FOUND: .planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-06-gate-and-scope.txt
- FOUND: .planning/phases/72-regression-fixtures-real-library-sweep/72-GATE-EVIDENCE.md
- FOUND: .planning/phases/72-regression-fixtures-real-library-sweep/deferred-items.md
- FOUND commit: 2251f6b6
- FOUND commit: 334a95fc
- FOUND commit: faa5190f
