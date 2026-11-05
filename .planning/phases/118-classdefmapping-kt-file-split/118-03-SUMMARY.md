---
phase: 118-classdefmapping-kt-file-split
plan: 03
subsystem: refactor
tags: [kotlin, mapper, file-split, before-after-gate, zero-behavior-change, phase-close]

# Dependency graph
requires:
  - phase: 118-classdefmapping-kt-file-split
    provides: "118-01's CompanionSynthesis.kt and 118-02's NestedClassRouting.kt + final 384-line ClassDefMapping.kt, both plans' deferred STATE/ROADMAP/REQUIREMENTS bookkeeping"
provides:
  - "Fresh two-detached-worktree before/after gate across 6 modules: byte-identical per-testcase PASS/FAIL/SKIP outcomes, PHASE_BASE 1a1a548d vs PHASE_HEAD ff055054"
  - "SC1/SC2 proof on committed content: conservation (missing=0/extra=0), 7/7 moved.py ranges hits=1, 29-declaration visibility diff empty, real line counts 384/391/386"
  - "REFACTOR-08 marked Complete in REQUIREMENTS.md"
  - "118-VALIDATION.md finalized (status: complete, all 3 task rows green, Scope Decision Outcome section)"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns: ["Two-detached-worktree fresh --rerun gate per module, diffed by sorted per-testcase JUnit XML status lines (cases.py)", "Post-hoc conservation/move/visibility proof run against committed PHASE_HEAD content in a scratch worktree, independent of the per-plan compile-time proofs 118-01/118-02 already ran"]

key-files:
  created:
    - .planning/phases/118-classdefmapping-kt-file-split/118-03-SUMMARY.md
  modified:
    - .planning/phases/118-classdefmapping-kt-file-split/118-VALIDATION.md
    - .planning/REQUIREMENTS.md

key-decisions:
  - "Recorded the real measured line counts (384/391/386, total 1161) as this phase's SC1 evidence verbatim, not rounded to '~350' -- the scope decision to accept this over forcing a 4th file was already made during planning (118-VALIDATION.md Open Question 1) and is now closed out in the new Scope Decision Outcome section"
  - "STATE.md and ROADMAP.md are intentionally NOT touched by this plan, per its own protocol and this milestone's Phase 115/116/117 closing-plan precedent; the orchestrator hand-edits them after this plan's own evidence lands, using the hand-off text below"
  - "Used the two background Gradle jobs' ~25-minute runtime to execute Task 2's pure git/python scope-guard and conservation/move/visibility proof concurrently, rather than sequentially"

patterns-established: []

requirements-completed: [REFACTOR-08]

# Metrics
duration: ~35min
completed: 2026-11-05
---

# Phase 118 Plan 03: Fresh before/after gate, SC1/SC2 proof, VALIDATION finalization, REFACTOR-08 tick Summary

**Ran a fresh two-detached-worktree, 6-module `--rerun --continue` before/after gate (PHASE_BASE `1a1a548d` vs PHASE_HEAD `ff055054`) that found byte-identical per-testcase outcomes everywhere, then proved SC1 (three files, real line counts 384/391/386) and SC2 (line-level conservation, 7 contiguous moves, unchanged 29-declaration visibility) on committed content, finalized 118-VALIDATION.md, and ticked REFACTOR-08 Complete.**

## Performance

- **Duration:** ~35 min (dominated by the ~25-minute `kettle-compiler-plugin` leg inside each tree's sequential 6-module run)
- **Started:** 2026-11-05 (session start)
- **Completed:** 2026-11-05
- **Tasks:** 2
- **Files modified:** 3 (0 created beyond this SUMMARY, 2 modified)

## PHASE_BASE / PHASE_HEAD

- `PHASE_BASE=1a1a548d4168d3a484e886841f8cc12ea690ad98` (`docs(118): create phase plan`)
- `PHASE_HEAD=ff055054d0392e64747b04dd5c014375259333ac` (`docs(118-02): record nested-class routing split evidence`)
- Commits spanned: `7446449e` (118-01 refactor), `4e697a71`/`52274a93` (118-01 docs), `179be1d0` (118-02 refactor), `ff055054` (118-02 docs)

## Task 1: Fresh before/after full-suite run of all 6 modules in isolated worktrees

- Pre-check: `grep -rln "DerivedJarCache\|defaultCacheRoot" kettle-testkit/src kettle-consumer/src kettle-compiler-plugin/src` printed nothing, so the two trees ran in parallel as two background jobs.
- Created `$SCRATCH/wt-base` (detached at PHASE_BASE) and `$SCRATCH/wt-head` (detached at PHASE_HEAD), in this session's own fresh `118-03/` scratch subdirectory -- the shared top-level scratchpad still held stale `base-*`/`head-*` files from Phase 116's and 117's own gates, confirmed unread.
- Both trees' 6-module `--rerun --continue` runs completed cleanly; extracted sorted per-testcase status lines via `cases.py` and diffed per module.

### 6-module base vs head table

| Module | Base tests/F/E/S | Head tests/F/E/S | Base BUILD | Head BUILD | Case-list diff |
|---|---|---|---|---|---|
| kettle-mapper | 440/0/0/0 | 440/0/0/0 | SUCCESSFUL (8s) | SUCCESSFUL (31s) | 0 lines |
| kettle-compiler-plugin | 666/0/0/0 | 666/0/0/0 | SUCCESSFUL (12m 59s) | SUCCESSFUL (13m 26s) | 0 lines |
| kettle-tasty-emitter | 729/0/0/0 | 729/0/0/0 | SUCCESSFUL (1m 52s) | SUCCESSFUL (2m 7s) | 0 lines |
| kettle-consumer | 44/0/0/0 | 44/0/0/0 | SUCCESSFUL (22s) | SUCCESSFUL (22s) | 0 lines |
| kettle-testkit | 371/1/0/1 | 371/1/0/1 | FAILED (6m 10s) | FAILED (5m 47s) | 0 lines |
| kettle-metadata-frontend (control) | 151/0/0/0 | 151/0/0/0 | SUCCESSFUL (6s) | SUCCESSFUL (9s) | 0 lines |

All 6 modules: `diff base-${m}.cases head-${m}.cases | grep -c '^[<>]'` printed `0`. Every head/base pair's `tests/failures/errors/skipped` is identical, matching 117-04-SUMMARY's head-column figures exactly (this phase adds no new tests, so base == head == 117-04's head, as predicted).

- Pre-existing failure + skip, seen identically on both sides, excluded from the regression count: `dev.kettle.testkit.consumer.MultiFileFacadeFixtureTest#the two parts extract into exactly ONE merged KFileDecl() FAIL`, plus its paired `dev.kettle.testkit.spike.ContextReuseCanaryTest#wall clock - per-compile ContextBase versus shared ContextBase(Path) SKIP` -- already disclosed by Phase 114's, 115's, 116's, and 117's own gates.
- `MirrorFormalValidationTest#no hand-rolled Mirror instance exists and Mirror-surface synthesis stays confined to its known sites() PASS` on both `base-kettle-testkit.cases` and `head-kettle-testkit.cases`.
- Freshness: `find "$SCRATCH/wt-head" -path '*build/test-results/test/*.xml' ! -newermt "$(git log -1 --format=%cI $PHASE_HEAD)" | wc -l` printed `0` -- every head-tree XML postdates the PHASE_HEAD commit, proving `--rerun` actually executed.
- Both worktrees removed with `git worktree remove --force`; `git worktree list` afterward shows only the main tree.

## Task 2: Scope guards, SC1/SC2 proof on committed content, VALIDATION finalization, requirement tick, SUMMARY

Run from inside `$SCRATCH/wt-head` (committed PHASE_HEAD content, no uncommitted main-tree skew):

1. **kettle-tasty-emitter guard:** `git diff --name-only PHASE_BASE..PHASE_HEAD -- kettle-tasty-emitter` printed nothing (0 lines).
2. **Production-scope guard:** `git diff --name-status PHASE_BASE..PHASE_HEAD -- '*/src/main/*'` printed exactly:
   ```
   M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
   A	kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt
   A	kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
   ```
3. **Whole-phase file set:** `git diff --name-only PHASE_BASE..PHASE_HEAD | sort` listed exactly the 3 files above, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MirrorFormalValidationTest.kt`, and `.planning/phases/118-classdefmapping-kt-file-split/118-01-SUMMARY.md`/`118-02-SUMMARY.md` -- no scope violation.
4. **SC1/SC2 proof on committed content** (all run inside `$SCRATCH/wt-head`):
   - `conserved.py "$PHASE_BASE"` printed `CONSERVED old=1008 new=1008 missing=0 extra=0`, exit 0.
   - All 7 `moved.py` checks printed `hits=1`:
     - `MOVED 134-174 -> CompanionSynthesis.kt: 41 lines hits=1`
     - `MOVED 382-486 -> CompanionSynthesis.kt: 94 lines hits=1`
     - `MOVED 488-703 -> CompanionSynthesis.kt: 211 lines hits=1`
     - `MOVED 46-132 -> NestedClassRouting.kt: 77 lines hits=1`
     - `MOVED 176-380 -> NestedClassRouting.kt: 197 lines hits=1`
     - `MOVED 1056-1126 -> NestedClassRouting.kt: 67 lines hits=1`
     - `MOVED 705-1054 -> ClassDefMapping.kt: 321 lines hits=1`
   - Visibility preserved: `diff decl-base.txt decl-head.txt` printed nothing (empty); `wc -l decl-base.txt` printed `29`.
   - Per-file declaration counts: `grep -cE '^(internal|private) (fun|val|data class) '` gave `12` for ClassDefMapping.kt, `8` for CompanionSynthesis.kt, `9` for NestedClassRouting.kt (12+8+9=29, matching PHASE_BASE exactly).
   - `git diff --numstat PHASE_BASE PHASE_HEAD -- ClassDefMapping.kt` printed `0	742` (pure deletion).
   - **Real line counts (`wc -l`, PHASE_HEAD committed content):** `ClassDefMapping.kt 384`, `CompanionSynthesis.kt 391`, `NestedClassRouting.kt 386` -- total **1161**, against **1126** at PHASE_BASE. The 35-line growth is the two new files' own `package`/`import` header blocks, which a declaration-line-only count (the "339-357" figure from Wave 0 Requirements) does not include.
5. `118-VALIDATION.md`: frontmatter `status: complete`; all three `| 118-0N-* |` rows in the Per-Task Verification Map set to `✅ green`; the 118-03 row's scope-guard wording corrected to name the 3 mapper files plus the `MirrorFormalValidationTest.kt` baseline explicitly; appended a `## Scope Decision Outcome` section recording the real line counts, the header/import explanation for the "339-357" vs "384/391/386" figures, the "no fourth file" decision, zero visibility widening, and the `MirrorFormalValidationTest` baseline-update rationale. Sign-Off block left approved (unchanged).
6. `REQUIREMENTS.md`: `REFACTOR-08` checkbox flipped to `[x]`; its traceability row set to `| REFACTOR-08 | Phase 118 | Complete |`. `git diff -- .planning/REQUIREMENTS.md` touches exactly those 2 lines -- no other requirement flipped, no footer "Coverage" count line exists that needed updating (confirmed by inspecting Phase 115/116/117's own closing diffs: none of them touched the footer either, each touched exactly 2 lines per requirement ticked).
7. This SUMMARY written.
8. Worktrees removed in Task 1 step 7 (both `wt-base`/`wt-head` gone before this commit); `git worktree list` shows only the main tree.

## Task Commits

Each task was committed atomically:

1. **Task 1: Fresh before/after full-suite gate** -- no repo files changed (pure evidence-gathering against disposable worktrees; outputs live under `$SCRATCH`, not committed)
2. **Task 2: Scope guards, SC1/SC2 proof, VALIDATION finalization, requirement tick, SUMMARY** -- committed together: `docs(118-03): phase 118 before/after gate evidence` (see commit list in final report)

## Files Created/Modified

- `.planning/phases/118-classdefmapping-kt-file-split/118-03-SUMMARY.md` -- this file
- `.planning/phases/118-classdefmapping-kt-file-split/118-VALIDATION.md` -- `status: complete`, 3 rows green, scope-guard wording corrected, new Scope Decision Outcome section
- `.planning/REQUIREMENTS.md` -- REFACTOR-08 checkbox + traceability row, exactly 2 lines

## Decisions Made

- Recorded 384/391/386 verbatim as the phase's real, final line counts; explicitly did not round to "~350" anywhere in this plan's evidence.
- Did not touch STATE.md or ROADMAP.md, per this plan's own protocol and the Phase 115/116/117 closing-plan precedent -- see Orchestrator hand-off below.
- Ran Task 2's pure git/python proof work concurrently with Task 1's ~25-minute background gate runs, rather than waiting for the gate to finish first.

## Deviations from Plan

None - plan executed exactly as written. Every measured figure (per-module test totals, conservation/move/visibility results, real line counts) matched the plan's own predictions and 118-01/118-02's SUMMARYs exactly; no regression, no unexpected scope-guard violation, no auto-fix was needed.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Orchestrator hand-off

Per this plan's protocol, STATE.md and ROADMAP.md are **not edited by this plan**. The orchestrator should hand-edit them after reading this SUMMARY, appending the following text under ROADMAP Phase 118 SC1 (premise correction, since SC1 currently reads "under ~350 lines" and references a "1027-line" file):

```
(Premise correction 2026-11-05: the file was 1126 lines after Phase 116, not 1027; the three-file split measured
ClassDefMapping.kt 384, CompanionSynthesis.kt 391, NestedClassRouting.kt 386 lines including headers. "~350"
was treated as a soft target; see 118-VALIDATION.md "Scope Decision Outcome".)
```

The orchestrator should also mark Phase 118 complete in ROADMAP.md's phase list and progress table (6 plans: 118-01, 118-02, 118-03; all complete 2026-11-05), and update STATE.md's Current Position, Decisions, and Session Continuity sections to reflect Phase 118's close and point to Phase 119 as next (per ROADMAP's own phase ordering: "Phase 119: Front-End Extractor & Pickler Decomposition").

## Next Phase Readiness

- Phase 118 is closed: REFACTOR-08 Complete, all 3 plans (118-01, 118-02, 118-03) committed, zero regressions across all 6 gated modules, zero scope violations.
- `ClassDefMapping.kt` (384), `CompanionSynthesis.kt` (391), and `NestedClassRouting.kt` (386) are the final shape for this file split; no further work against REFACTOR-08 remains.
- Phase 119 (Front-End Extractor & Pickler Decomposition) is next per ROADMAP.md's phase ordering, not yet planned.
- No blockers.

---
*Phase: 118-classdefmapping-kt-file-split*
*Completed: 2026-11-05*
