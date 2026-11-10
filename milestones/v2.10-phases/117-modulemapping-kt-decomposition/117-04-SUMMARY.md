---
phase: 117-modulemapping-kt-decomposition
plan: 04
subsystem: mapper
tags: [kotlin, mapper, scala3, name-collision, gate-evidence, closing-plan]

# Dependency graph
requires:
  - phase: 117-modulemapping-kt-decomposition
    provides: "117-01's 2 GREEN-first pins + MAPPER_BASELINE (438), 117-02's refuseValueValueCollisions/filterErasureClashes, 117-03's backfillOwnership/migrateMethods/migrateValue and the 17-line orchestration"
provides:
  - "Fresh two-detached-worktree before/after proof across all 6 ROADMAP-SC5 modules confirming zero behavior change"
  - "REFACTOR-07 marked Complete in REQUIREMENTS.md"
  - "117-VALIDATION.md finalized (status: complete, all 4 task rows green, Scope Decision section)"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created:
    - .planning/phases/117-modulemapping-kt-decomposition/117-04-SUMMARY.md
  modified:
    - .planning/phases/117-modulemapping-kt-decomposition/117-VALIDATION.md
    - .planning/REQUIREMENTS.md

key-decisions:
  - "Did not reuse a stale set of base-*/head-*.cases/.log/.done files already sitting in the session's shared scratchpad -- traced them (by timestamp vs commit time, and by the 433->438 kettle-mapper count matching 116-06-SUMMARY.md exactly) to Phase 116's own closing gate, not this plan's. Created a fresh 117-04/ scratch subdirectory and re-ran the full two-worktree gate from zero against this phase's own PHASE_BASE/PHASE_HEAD."
  - "117-01's own VALIDATION.md row already read '2 GREEN-first pins' (not the 'one' the plan's action text expected to find), so that row's wording was left untouched -- only its Status cell was flipped to green."
  - "REQUIREMENTS.md has no validated/pending footer count line (only a Coverage block tracking mapped/unmapped totals, unaffected by ticking one requirement's status), so nothing beyond the checkbox and traceability row was touched there."

patterns-established: []

requirements-completed: [REFACTOR-07]

# Metrics
duration: ~45min
completed: 2026-11-05
---

# Phase 117 Plan 04: Fresh before/after gate, scope guards, REFACTOR-07 bookkeeping Summary

**Ran a fresh two-detached-worktree before/after gate across all 6 ROADMAP-SC5 modules (PHASE_BASE `c7b5fcd5` vs PHASE_HEAD `4057e409`), confirming byte-identical per-testcase outcomes apart from 117-01's 2 new passing kettle-mapper pins, confirmed both scope guards clean and all 5 named local helpers present exactly once, finalized 117-VALIDATION.md, and marked REFACTOR-07 Complete.**

## Performance

- **Started:** 2026-11-05T01:53:58Z
- **PHASE_BASE:** `c7b5fcd50107ace36378a4dcffb7463654b00b0e` (commit `docs(117): create phase plan`)
- **PHASE_HEAD:** `4057e409f0dbe013e1c72dc0019605ae79afbf38` (commit `docs(117-03): add plan summary`, HEAD at plan start)
- **Duration:** ~45 min (dominated by the ~20-25 min two-worktree Gradle gate, run once after a false-start investigation of stale scratchpad evidence)
- **Tasks:** 2
- **Files modified:** 2 (`117-VALIDATION.md`, `REQUIREMENTS.md`), 1 created (`117-04-SUMMARY.md`)

## Accomplishments

### Task 1: Fresh before/after full-suite run of all 6 modules in isolated worktrees

- Confirmed no `DerivedJarCache`/`defaultCacheRoot` references in `kettle-testkit`, `kettle-consumer`, or `kettle-compiler-plugin` sources, so the two trees were safe to run in parallel.
- Created two detached worktrees: `wt-base` at `c7b5fcd5`, `wt-head` at `4057e409`.
- **Found and avoided a contamination risk:** the session's shared scratchpad already contained a complete set of `base-*`/`head-*.cases/.log/.done` files. Cross-checking file mtimes (02:10 local) against this phase's own commit timestamps (117-01 through 117-03 all landed between 02:40 and 02:52) proved these files predate even 117-01's first commit, and the kettle-mapper totals they recorded (433 base / 438 head) exactly match Phase 116's own 116-06-SUMMARY.md counts, not this phase's (438 base / 440 head expected). These were leftovers from Phase 116's closing gate, reusing the same session-scoped scratchpad directory. A fresh `117-04/` subdirectory was created and the entire gate was run from scratch against this phase's own `PHASE_BASE`/`PHASE_HEAD`, so no stale evidence was cited.
- Ran all 6 modules (`kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend`) one Gradle invocation per module per tree, `--rerun --continue`, as two background jobs (one per worktree).
- All 12 logs show a `^BUILD` line; base and head verdicts agree for every module (`kettle-testkit` is `BUILD FAILED` identically on both sides, matching its disclosed pre-existing marker).
- Per-module JUnit XML totals:

  | Module | Base tests/fail/err/skip | Head tests/fail/err/skip | BUILD (base / head) | Case-list diff verdict |
  |---|---|---|---|---|
  | kettle-mapper | 438/0/0/0 | 440/0/0/0 | SUCCESSFUL (10s) / SUCCESSFUL (30s) | identical + exactly 2 new PASS lines (117-01's pins) |
  | kettle-compiler-plugin | 666/0/0/0 | 666/0/0/0 | SUCCESSFUL (12m33s) / SUCCESSFUL (13m20s) | identical |
  | kettle-tasty-emitter | 729/0/0/0 | 729/0/0/0 | SUCCESSFUL (1m52s) / SUCCESSFUL (1m56s) | identical |
  | kettle-consumer | 44/0/0/0 | 44/0/0/0 | SUCCESSFUL (22s) / SUCCESSFUL (23s) | identical |
  | kettle-testkit | 371/1/0/1 | 371/1/0/1 | FAILED (6m15s) / FAILED (5m53s) | identical (same 1 pre-existing failure + 1 skip, see below) |
  | kettle-metadata-frontend (control) | 151/0/0/0 | 151/0/0/0 | SUCCESSFUL (7s) / SUCCESSFUL (8s) | identical (zero-impact control, as expected) |

- `diff base-kettle-mapper.cases head-kettle-mapper.cases` shows exactly 2 `>` lines and 0 `<` lines:
  - `dev.kettle.mapper.CrossFileToplevelMergeTest#two files declaring one top-level property name keep both properties and report the later file's copy() PASS`
  - `dev.kettle.mapper.CrossFileToplevelMergeTest#a property declared in two files leaves a same-named function in its own facade and reports every later file() PASS`

  Both match the pin names recorded in 117-01-SUMMARY.md verbatim.
- The other 5 modules' case-list diffs are byte-identical (zero `<`/`>` lines after excluding the expected kettle-mapper pins).
- Pre-existing `kettle-testkit` failure, seen identically on both sides, excluded from the regression count: `dev.kettle.testkit.consumer.MultiFileFacadeFixtureTest#the two parts extract into exactly ONE merged KFileDecl() FAIL`, plus its paired `dev.kettle.testkit.spike.ContextReuseCanaryTest#wall clock - per-compile ContextBase versus shared ContextBase(Path) SKIP` — both already disclosed by Phase 114's, 115's, and 116's own gates.
- Freshness check: `find "$SCRATCH/wt-head" -path '*build/test-results/test/*.xml' ! -newermt "$(git log -1 --format=%cI $PHASE_HEAD)" | wc -l` printed `0`, proving every head-tree XML postdates the PHASE_HEAD commit (so `--rerun` genuinely executed, not a cached result).
- Both worktrees removed with `git worktree remove --force`; `git worktree list` confirmed only the main tree remains.

### Task 2: Scope guards, SC1 greps, VALIDATION finalization, requirement tick, SUMMARY

- **kettle-tasty-emitter guard:** `git diff --name-only $PHASE_BASE..$PHASE_HEAD -- kettle-tasty-emitter` printed nothing.
- **Production-scope guard (SC3):** `git diff --name-only $PHASE_BASE..$PHASE_HEAD -- '*/src/main/*'` printed exactly `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt`.
- **Whole-phase file set:** `git diff --name-only $PHASE_BASE..$PHASE_HEAD | sort` printed exactly:
  - `.planning/phases/117-modulemapping-kt-decomposition/117-01-SUMMARY.md`
  - `.planning/phases/117-modulemapping-kt-decomposition/117-02-SUMMARY.md`
  - `.planning/phases/117-modulemapping-kt-decomposition/117-03-SUMMARY.md`
  - `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt`
  - `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt`

  No scope violation found.
- **SC1 greps** against `git show $PHASE_HEAD:kettle-mapper/.../ModuleMapping.kt`:
  - 5 local-`fun` declarations at 8-space indent for `refuseValueValueCollisions`, `filterErasureClashes`, `backfillOwnership`, `migrateMethods`, `migrateValue` — count `5`.
  - Each of the 5 names has exactly 2 occurrences followed by `(` (one declaration, one call).
  - `grep -cE "(private|internal|public) fun (...)"` == `0` (confirms local-fun-no-modifier shape, per the ROADMAP's premise correction).
  - All 5 declaration line numbers (96, 115, 157, 173, 208) sit strictly between `fun resolveNameCollision(` (line 88) and `fun resolveCollisionsInPackage(` (line 238).
  - `resolveNameCollision(pkg, refs, name, initialByRef, methodNamesByRef, valueNamesByRef)` occurs exactly once (the single external call site in `resolveCollisionsInPackage`).
  - `wc -l` on the committed `ModuleMapping.kt`: `491` at PHASE_BASE, `510` at PHASE_HEAD (116 insertions / 97 deletions, net +19 lines, matching 117-03-SUMMARY.md's own line-count tracking).
- **117-VALIDATION.md** finalized: frontmatter `status: complete`; all four `117-0N-*` rows' Status cells set to `✅ green`; the 117-01 row's text already read "2 GREEN-first pins" (not "one" as the plan's action text anticipated, so no wording change was needed there — only its Status cell changed); a `## Scope Decision` section appended, covering the local-fun/no-modifier shape, `pkg`/`name` read from scope, inline orchestration setup, and the unwrapped over-120-column diagnostic-string lines (listing the six lines 117-03-SUMMARY.md recorded: 106, 134-136, 335, 504). The Sign-Off block (already approved 2026-11-05) was left untouched.
- **REQUIREMENTS.md:** `REFACTOR-07` checkbox flipped to `[x]`, traceability row changed to `| REFACTOR-07 | Phase 117 | Complete |`. `git diff -- REQUIREMENTS.md` touches exactly those 2 lines; no footer count line exists to update, and no other requirement's checkbox or row was touched (confirmed `grep -cE "^- \[x\] \*\*REFACTOR-0[4568]\*\*"` == 0).

## Task Commits

Each task was committed atomically:

1. **Task 1: Fresh before/after full-suite run of all 6 modules in isolated worktrees** — no commit (no repo files modified; all outputs under the executor's scratchpad, per the task's own `files_modified` scope)
2. **Task 2: Scope guards, SC1 greps, VALIDATION finalization, requirement tick, SUMMARY** — committed as `docs(117-04): phase 117 before/after gate evidence`, touching exactly `117-04-SUMMARY.md`, `117-VALIDATION.md`, `REQUIREMENTS.md`

## Files Created/Modified

- `.planning/phases/117-modulemapping-kt-decomposition/117-04-SUMMARY.md` — this file (created)
- `.planning/phases/117-modulemapping-kt-decomposition/117-VALIDATION.md` — `status: complete`, all 4 task rows set to `✅ green`, `## Scope Decision` section appended
- `.planning/REQUIREMENTS.md` — `REFACTOR-07` checkbox and traceability row flipped to Complete

## Decisions Made

- See `key-decisions` in frontmatter: the stale-scratchpad-evidence discovery and avoidance, the already-correct 117-01 VALIDATION row wording, and the absence of a REQUIREMENTS.md footer count line to update.
- Per this plan's own `<protocol>` block ("Do not edit STATE.md or ROADMAP.md"), and per the ROADMAP/orchestrator's established practice of hand-editing both at phase close (same as Phases 114/115/116), this plan itself leaves `STATE.md`/`ROADMAP.md` untouched; the orchestrator performs that hand-edit after this plan's own evidence is in place, consistent with the plan's objective text.

## Deviations from Plan

**1. [Scope-guard / evidence-hygiene] Avoided reusing stale scratchpad gate evidence from a prior phase's close**
- **Found during:** Task 1, step 1 (pre-launch sanity check of the scratchpad)
- **Issue:** The shared session scratchpad already held a complete `base-*`/`head-*.cases/.log/.done` file set that looked superficially like a finished Task 1 run, but its kettle-mapper counts (433/438) and file mtimes (predating this phase's first commit) proved it was Phase 116's own 116-06 closing-gate evidence, left over in the same directory.
- **Fix:** Created a fresh `$SCRATCH/117-04/` subdirectory and re-ran the entire two-worktree gate from zero against this phase's own `PHASE_BASE`/`PHASE_HEAD`, rather than trusting or reusing any of the pre-existing files.
- **Files modified:** none (scratchpad-only; no repo file was affected)
- **Commit:** n/a (no repo change)

No other deviations. All acceptance criteria for both tasks were met on the first run of this plan's own evidence.

## Issues Encountered

None beyond the stale-evidence discovery above, which was caught before being relied upon.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- Phase 117 (ModuleMapping.kt Decomposition, REFACTOR-07) is closed in substance: all 3 ROADMAP success criteria have recorded evidence in this SUMMARY, `117-VALIDATION.md` is `status: complete` with all 4 task rows green, and `REFACTOR-07` is `Complete` in `REQUIREMENTS.md`.
- Per this milestone's established convention (Phases 114-116), `STATE.md` and `ROADMAP.md` are hand-edited by the orchestrator after this plan's own evidence lands, not by this plan itself.
- No blockers. Phase 118 (`ClassDefMapping.kt` File Split, depends on Phase 116, already closed) and Phase 119 (independent of Phase 117) are both unblocked for planning.

---
*Phase: 117-modulemapping-kt-decomposition*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: `.planning/phases/117-modulemapping-kt-decomposition/117-04-SUMMARY.md`
- FOUND: `.planning/phases/117-modulemapping-kt-decomposition/117-VALIDATION.md` contains `status: complete`, 4 `✅ green` task rows, and `## Scope Decision`
- FOUND: `.planning/REQUIREMENTS.md` contains `- [x] **REFACTOR-07**` and `| REFACTOR-07 | Phase 117 | Complete |`
- Git worktree list confirmed clean (no `wt-base`/`wt-head` entries) before writing this summary
