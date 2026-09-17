---
phase: 38-companion-surface-backing
plan: 06
subsystem: testkit+mapper+tasty-emitter (closing/verification only)
tags: [closing, blanket-gate, gate-evidence, frozen-boundary, companion-object, jvmfield, jvmname, http4k]

# Dependency graph
requires:
  - phase: 38-companion-surface-backing
    provides: "COMPANION-01's field-backed companion accessor (38-03), COMPANION-02's alternate-@JvmName
      member (38-04), and the real-http4k rung-3 convergence (38-05) -- all already proven on both Scala 3
      matrix legs before this plan began"
provides:
  - "38-06-blanket-gate-scala-default.txt / 38-06-blanket-gate-scala-3.3.8.txt: full 8-command blanket-gate
    evidence, both Scala 3 matrix legs, 260 classes/1724 tests/0 failures each (LTS leg: 3 pre-existing
    version-gated skips matching Phase 37's own baseline exactly)"
  - "38-06-frozen-boundary.txt: proof the phase's whole src/main boundary is SEVEN files, identical to this
    plan's own pre-stated expected shape -- zero silent divergence"
  - "38-GATE-EVIDENCE.md: four ROADMAP Phase 38 success-criterion verdicts, all PASS, each citing committed
    evidence files with real measured values"
  - "COMPANION-01 and COMPANION-02 both [x]/Validated in REQUIREMENTS.md -- the phase's closing tick"
  - "ROADMAP.md/STATE.md updated to reflect Phase 38's close and point at Phase 39"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Closing-plan discipline mirrors Phase 36/37's own precedent exactly: strictly-sequential
      --rerun-tasks blanket gate on both matrix legs, a frozen-boundary diff anchored at the phase's own
      plan-creation commit, a per-success-criterion PASS/PARTIAL/FAIL gate-evidence document quoting
      committed evidence files (never a SUMMARY paraphrase), and hand-edited REQUIREMENTS.md/ROADMAP.md/
      STATE.md with zero gsd-tools state-mutating subcommands"

key-files:
  created:
    - .planning/phases/38-companion-surface-backing/evidence/38-06-blanket-gate-scala-default.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-06-blanket-gate-scala-3.3.8.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-06-frozen-boundary.txt
    - .planning/phases/38-companion-surface-backing/38-GATE-EVIDENCE.md
  modified:
    - .planning/phases/38-companion-surface-backing/deferred-items.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Phase-base anchor is a6ed35a9377bbf5c2c3d227c42290623ca40880c ('docs(38): create phase plan'), the
    commit that created the six 38-*-PLAN.md files -- the identical convention 37-07 used for its own
    anchor commit (matching, not diverging from, the established precedent)."
  - "The real src/main diff is IDENTICAL to this plan's own pre-stated <interfaces>-block expected
    seven-file shape -- no divergence to reconcile, unlike 37-06/37-07's own Scala3TypeMapping.kt
    sixth-file finding. Still classified explicitly (EXPECTED vs. PLAN-AUTHORIZED-BEYOND-EXPECTATION) per
    this project's own convention, rather than treated as self-evidently fine."
  - "All four ROADMAP Phase 38 success criteria render PASS outright -- no PARTIAL this time, unlike Phase
    37's own SC2. Phase 37's own 37-GATE-EVIDENCE.md is explicitly NOT retroactively edited to reflect
    COMPANION-02's discharge (a past gate document is evidence, not a living document); the discharge is
    recorded in this plan's own 38-GATE-EVIDENCE.md and was already recorded in plan 38-05's own LENS-01
    test KDoc."
  - "The regenerated-evidence-file drift (five files across three earlier plans) and two stray untracked
    38-01 files, both surfaced by this plan's own :kettle-testkit:test runs, were reverted/deleted rather
    than committed -- the exact same established mitigation as every prior Phase 38 plan (38-02 through
    38-05), individually confirmed via git diff before reverting to distinguish genuine content drift from
    pure non-deterministic temp-path noise."

patterns-established: []

requirements-completed: [COMPANION-01, COMPANION-02]

# Metrics
duration: ~2.5hr (including a ~54min default-leg blanket gate and a ~50min LTS-leg blanket gate, both run
  as a detached background process while other work continued)
completed: 2026-09-14
---

# Phase 38 Plan 06: CLOSING — Full Blanket Gate, Gate Evidence, COMPANION-01/02 Tick Summary

**Phase 38 (Companion-Surface Backing) is CLOSED: full blanket gate green on both Scala 3 matrix legs (260
classes/1724 tests/0 failures each; LTS leg's 3 skips match Phase 37's own recorded baseline exactly), the
phase's whole `src/main` boundary is proven to be exactly the seven files this plan's own `<interfaces>`
block predicted, `38-GATE-EVIDENCE.md` renders all four ROADMAP success criteria PASS, and COMPANION-01 +
COMPANION-02 are ticked `[x]`/Validated in REQUIREMENTS.md — the phase's own closing plan, and the only one
permitted to make that tick.**

## Performance

- **Duration:** ~2.5 hr (dominated by two sequential ~50-minute Gradle blanket-gate runs, executed as a
  detached background process)
- **Tasks:** 3/3 completed
- **Files modified:** 4 new evidence/gate-evidence files, 4 existing planning files updated (deferred-items,
  REQUIREMENTS, ROADMAP, STATE)

## Accomplishments

- **Task 1 — full blanket gate, both matrix legs.** Ran 8 commands strictly sequentially
  (`:kettle-model:test`, `:kettle-metadata-frontend:check`, `:kettle-mapper:test`,
  `:kettle-tasty-emitter:test`, `:kettle-compiler-plugin:test`, `:kettle-consumer:check`,
  `:kettle-testkit:test`, root `check`), each with `--rerun-tasks`, on the default leg (resolved Scala
  3.9.0) then the LTS 3.3.8 floor. Both legs: `BUILD SUCCESSFUL` throughout, 260 classes/1724 tests/0
  failures/0 errors each; the LTS leg's 3 skips (`ExtensionAmbiguityAcceptanceTest`) are the IDENTICAL set
  Phase 37 already recorded as pre-existing and version-gated, confirmed by name-for-name reconciliation.
  Pre-flight `git status --porcelain` confirmed no unexpected `src/main` mutation existed before command 1
  (unlike 37-07 Task 1, which hit and reverted a two-file unexplained mutation at this exact checkpoint).
- **Task 2 — frozen boundary + `38-GATE-EVIDENCE.md`.** The whole-phase `src/main` diff (anchored at the
  phase's own plan-creation commit) is SEVEN files, IDENTICAL to this plan's own pre-stated expected shape:
  `KotlinToScala3Mapper.kt`/`RuntimeBackingSpec.kt`/`ModuleFacadeRuntimeBacking.kt` (ROADMAP's own
  two-module expectation) plus `CompanionFieldRuntimeBacking.kt` (new sibling, 38-03) and
  `MetadataMemberExtractor.kt`/`KotlinDecls.kt`/`Scala3Tree.kt` (beyond ROADMAP's own expectation, 38-02).
  Negative proofs confirmed: `resolveSuperInit` (the `Query$` territory) untouched, `IrModuleExtractor.kt`
  untouched, `CompanionClassWriter.kt`/`TastyAttributionPass.kt` needed no change.
  `MetadataModuleExtractor.kt`'s user-owned live edit confirmed absent from committed history
  (`git log ...` empty) across the whole phase. `38-GATE-EVIDENCE.md` renders all FOUR ROADMAP success
  criteria `PASS`, each citing real measured values from committed evidence (`statusGetterSkips=[]`,
  `invokeSkips=[]`, `tastyHasCreate=true`, `okCode->200`, `viaRealJvmName->201`, both matrix legs). A
  "Carried forward, not fixed" section names all four still-open findings; a "Phase 37 cross-reference"
  section records COMPANION-02's discharge of one of Phase 37's own two named SC2 blockers without editing
  Phase 37's own gate document (`git diff` confirms zero edits to it).
- **Task 3 — REQUIREMENTS.md / ROADMAP.md / STATE.md.** Verified the bookkeeping guard
  (`git log <base>..HEAD -- REQUIREMENTS.md` empty before this task's own commit) before ticking
  COMPANION-01 and COMPANION-02 `[x]`/Validated (traceability rows flipped Pending → Validated).
  `ROADMAP.md`: Phase 38 `[x]` complete, all six plans listed with real outcomes, Progress row `6/6
  Complete 2026-09-14`, the v1.5 milestone-summary paragraph rewritten to "3/6 phases, 15 plans complete"
  including the Phase 38 narrative. `STATE.md`: frontmatter `status` field rewritten to lead with Phase
  38's close, Phase 37's own narrative demoted behind a `// PRIOR:` marker (unmodified, just relocated),
  Current Position/Progress bar/Performance Metrics/Decisions/Blockers/Session Continuity all updated,
  the `owner = null` load-bearing invariant explicitly reconfirmed untouched this phase, NEXT STEP
  `/gsd:plan-phase 39`.
- `deferred-items.md` gained a fourth entry (the stale `kettle.companionEvidence.dir`/
  `kettle.dataObjectEvidence.dir` regeneration hazard, which recurred on every single Phase 38 plan from
  38-02 through this closing plan) plus a closing line marking the file complete as of Phase 38's close.

## Task Commits

Each task was committed atomically:

1. **Task 1: Full blanket gate, both Scala 3 matrix legs** - `d750684` (test)
2. **Task 2: Frozen boundary proof + 38-GATE-EVIDENCE.md** - `17899ce` (docs)
3. **Task 3: REQUIREMENTS.md/ROADMAP.md/STATE.md close-out** - `10e7450` (docs)

## Files Created/Modified

- `.planning/phases/38-companion-surface-backing/evidence/38-06-blanket-gate-scala-default.txt` - full
  8-command blanket-gate record, default leg (resolved 3.9.0).
- `.planning/phases/38-companion-surface-backing/evidence/38-06-blanket-gate-scala-3.3.8.txt` - the same,
  LTS 3.3.8 floor, plus the enumerated skip-set reconciliation against Phase 37's own baseline.
- `.planning/phases/38-companion-surface-backing/evidence/38-06-frozen-boundary.txt` - the whole-phase
  `src/main`/`src/test`/`build.gradle.kts` diff, classified file-by-file, plus the user-owned-file proof.
- `.planning/phases/38-companion-surface-backing/38-GATE-EVIDENCE.md` - four SC verdicts, carried-forward
  findings, Phase 37 cross-reference.
- `.planning/phases/38-companion-surface-backing/deferred-items.md` - fourth entry + closing line appended.
- `.planning/REQUIREMENTS.md` - COMPANION-01/COMPANION-02 ticked `[x]`/Validated.
- `.planning/ROADMAP.md` - Phase 38 marked complete, Progress table and milestone-summary paragraph updated.
- `.planning/STATE.md` - frontmatter and body sections updated to lead with Phase 38's close.

## Decisions Made

- The phase-base anchor commit (`a6ed35a9377bbf5c2c3d227c42290623ca40880c`) is the SAME convention 37-07
  used for its own anchor — the commit that created the phase's own `*-PLAN.md` files, not its parent.
- The real `src/main` diff turned out IDENTICAL to this plan's own pre-stated `<interfaces>`-block expected
  seven-file shape — still classified file-by-file (EXPECTED vs. PLAN-AUTHORIZED-BEYOND-EXPECTATION) rather
  than waved through as self-evidently fine, matching this project's own discipline.
- All four SCs render `PASS` outright; Phase 37's own `37-GATE-EVIDENCE.md` is left completely untouched
  (confirmed by `git diff`) even though this plan's own gate document records one of its two named blockers
  as now discharged — a past gate document is evidence of what was true when written, not a living document.

## Deviations from Plan

None — plan executed exactly as written. The bash-3.2-on-macOS empty-array-under-`set -u` bug hit while
building this plan's own scratchpad driver script (unrelated to the plan's own `files_modified`, entirely a
scratchpad tooling issue) was fixed inline before the gate ever ran, not a production deviation.

## Issues Encountered

- The already-logged stale-evidence-dir regeneration bug (STATE.md, 37-03/38-02/38-03/38-04/38-05) recurred
  during Task 1's own `:kettle-testkit:test` runs (both matrix legs): five earlier plans' own committed
  evidence files (`38-01-red-baseline-scala-3.9.0.txt`, `38-03-companion01-rung3-scala-{3.9.0,3.3.8}.txt`,
  `38-04-companion02-rung3-scala-{3.9.0,3.3.8}.txt`) were regenerated with fresh non-deterministic temp-dir
  paths (and, for the 38-01/38-03 files, genuinely different content reflecting the current post-38-04
  fixture state rather than their own historical pinned snapshot), and two brand-new stray untracked 38-01
  evidence files appeared for the 3.3.8 leg. Reverted the five drifted files from `HEAD` (individually, per
  a sandbox restriction on combined destructive commands) and deleted the two stray files — the exact same
  mitigation every prior Phase 38 plan applied. Logged as `deferred-items.md`'s own fourth (and final)
  entry rather than fixed, consistent with every prior plan's own scope discipline.
- `MetadataModuleExtractor.kt`'s user-owned, uncommitted, in-progress edit was verified unchanged
  (`git status --porcelain`) before Task 1's first command and after Task 3's final commit.
- The pre-existing, unrelated untracked `examples/epfl-application/` directory was observed throughout and
  never touched.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- **Phase 38 (Companion-Surface Backing) is CLOSED.** COMPANION-01 and COMPANION-02 are both
  `[x]`/Validated in `REQUIREMENTS.md`, ticked by this plan and provably by no earlier one in the phase
  (`git log --oneline <base>..HEAD~1 -- .planning/REQUIREMENTS.md` is empty).
- Four findings are carried forward, named, and routed for future phases: the `Query$` module-facade
  `super_class` defect (Phase 41), the metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload
  (Phase 39/DEFAULTBRIDGE-01), the IR-path JVM-ABI-fact asymmetry (deliberate, unscoped), and the stale
  evidence-dir regeneration hazard (unscoped future work).
- `ROADMAP.md`/`STATE.md` both point at `/gsd:plan-phase 39` (Default-Parameter Bridge Exposure) as the
  next step. v1.5 stands at 3/6 phases closed, 15 plans complete, 5/8 requirements Validated.
- No blockers for Phase 39.

---
*Phase: 38-companion-surface-backing*
*Completed: 2026-09-14*

## Self-Check: PASSED

All 9 claimed files found on disk; all 3 task commit hashes (d750684, 17899ce, 10e7450) found in git log.
