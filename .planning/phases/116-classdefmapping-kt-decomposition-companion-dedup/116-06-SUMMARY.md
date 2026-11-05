---
phase: 116-classdefmapping-kt-decomposition-companion-dedup
plan: 06
subsystem: mapper
tags: [kotlin, scala3, mapper, decomposition, deduplication, companion-object, before-after-gate, requirements]

# Dependency graph
requires:
  - phase: 116-01
    provides: "5 GREEN-first regression pins for the DEDUP-03/04 call-site shape differences, baseline + coverage map"
  - phase: 116-02
    provides: "validateValueClassShape, mapParentsAndInterfaces, mapCtorParams"
  - phase: 116-03
    provides: "synthesizeCtorDefaultOverloads, diagnoseSecondaryConstructors, computeSealedAnnotations"
  - phase: 116-04
    provides: "emittableNestedDecls, sealedChildObjects, buildCompanionObjectDef"
  - phase: 116-05
    provides: "caseClassCompanionSurface (DEDUP-03), mergeSynthesizedIntoCompanion (DEDUP-04)"
provides:
  - "Fresh two-detached-worktree before/after gate across all 6 ROADMAP-SC5 modules, byte-identical per-testcase outcomes apart from the 5 new kettle-mapper pins"
  - "Confirmed file-scope guards: production-scope diff resolves to exactly ClassDefMapping.kt; zero touches under kettle-tasty-emitter"
  - "REFACTOR-02, REFACTOR-03, DEDUP-03, DEDUP-04 all marked Complete in REQUIREMENTS.md"
affects: [118]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Phase-wide before/after proof via two detached worktrees (PHASE_BASE, PHASE_HEAD), one Gradle invocation per module per tree, diffed at the per-testcase JUnit-XML level, not aggregate counts"

key-files:
  created: []
  modified:
    - .planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-06-SUMMARY.md
    - .planning/REQUIREMENTS.md

key-decisions:
  - "PHASE_HEAD resolved to literal HEAD (f194934a, docs(116-05): record plan summary) -- unlike the sibling Phase 115 closing plan, no foreign commit landed on top of this phase's own last commit before this plan started, so no exclusion range was needed"
  - "kettle-testkit's one failing module (BUILD FAILED both sides) is the pre-existing MultiFileFacadeFixtureTest deliberately-RED marker test plus its paired ContextReuseCanaryTest SKIP, already disclosed as standing pre-existing by Phase 114's and Phase 115's own closing gates; reproduced identically (1 failure, 1 skipped, same two test names) on both PHASE_BASE and PHASE_HEAD"

requirements-completed: [REFACTOR-02, REFACTOR-03, DEDUP-03, DEDUP-04]

# Metrics
duration: ~50min
completed: 2026-11-05
---

# Phase 116 Plan 06: Fresh Before/After Gate + Scope Guards + Requirements Closure Summary

**Ran a fresh two-detached-worktree, 6-module, `--rerun` before/after gate (PHASE_BASE `0a62df7a` vs PHASE_HEAD `f194934a`) with byte-identical per-testcase JUnit outcomes apart from the 5 new kettle-mapper pins, confirmed all file-scope and helper-count guards clean, and marked REFACTOR-02, REFACTOR-03, DEDUP-03, and DEDUP-04 Complete in REQUIREMENTS.md.**

## Performance

- **Duration:** ~50 min (dominated by two ~25-30 min Gradle gate runs, mostly `kettle-compiler-plugin` at ~13 min per tree and `kettle-testkit` at ~6 min per tree)
- **Tasks:** 2 completed
- **Files modified:** 2

## PHASE_BASE / PHASE_HEAD

- **PHASE_BASE:** `0a62df7adfbea759222329ebebabb696135e6197` (`docs(116): create phase plan`) -- confirmed an ancestor of 116-01's first commit (`54ea8ffb`) via `git merge-base --is-ancestor`.
- **PHASE_HEAD:** `f194934a352524182df43e0fe49ed324037b9c23` (`docs(116-05): record plan summary`) -- this plan's own `git rev-parse HEAD` at start, taken literally. Unlike Phase 115's closing plan, no unrelated concurrent commit had landed on top of the phase's own last commit by the time this plan started, so no exclusion range was needed.

## Accomplishments

- Confirmed no `DerivedJarCache`/`defaultCacheRoot` hits in `kettle-testkit`/`kettle-consumer`/`kettle-compiler-plugin` sources, so the two gate trees were safely run in parallel (no `~/.kettle/consumer-cache` clearing needed).
- Created two detached worktrees (`wt-base` at PHASE_BASE, `wt-head` at PHASE_HEAD) and ran all 6 ROADMAP-SC5 modules (`kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend` as the zero-impact control), `--rerun --continue`, one Gradle invocation per module per tree, braced `:${m}:test` task names throughout (no zsh colon-modifier gotcha this time).
- Extracted and diffed every `<testcase>`'s `classname#name STATUS` from every module's fresh JUnit XML on both sides: identical on all 6 modules except exactly 5 new, all-`PASS` lines in `kettle-mapper` (the 116-01 regression pins).
- Confirmed freshness (every head-tree XML newer than the PHASE_HEAD commit time: the `find ... ! -newermt ...` check printed `0`).
- Ran all file-scope/production-scope guards plus the SC1-SC4 helper-count/call-site content greps and the companion-ordering invariant check on `git show PHASE_HEAD:...ClassDefMapping.kt`.
- Removed both detached worktrees and killed a stray leftover busy-loop shell process (an artifact of this session's own earlier wait-condition experimentation, unrelated to any gate run); confirmed `git worktree list` shows only the main worktree afterward.
- Marked `REFACTOR-02`, `REFACTOR-03`, `DEDUP-03`, and `DEDUP-04` `[x]` Complete in `REQUIREMENTS.md` (checkboxes + all 4 traceability-table rows); confirmed the diff touches exactly those 8 lines.

## Task Commits

Each task was committed atomically:

1. **Task 1: Fresh before/after full-suite run of all 6 modules in isolated worktrees** - no separate commit (produced only scratchpad evidence under the executor's own scratch dir; no repo files changed)
2. **Task 2: Scope guards, success-criterion greps, requirements reconciliation, SUMMARY** - committed as part of this plan's final commit (this SUMMARY + REQUIREMENTS.md, per the plan's own explicit-pathspec instruction)

## Files Created/Modified

- `.planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-06-SUMMARY.md` - this file
- `.planning/REQUIREMENTS.md` - `REFACTOR-02`/`REFACTOR-03`/`DEDUP-03`/`DEDUP-04` checkboxes flipped to `[x]`, their four traceability rows flipped to `Complete`

## Per-Module Before/After Table

| Module | Base tests/fail/err/skip | Head tests/fail/err/skip | BUILD (base/head) | Case-list diff verdict |
|---|---|---|---|---|
| kettle-mapper | 433/0/0/0 | 438/0/0/0 | SUCCESSFUL (9s) / SUCCESSFUL (32s) | 5 new `>` lines only (all PASS, the 116-01 pins); 0 `<` lines |
| kettle-compiler-plugin | 666/0/0/0 | 666/0/0/0 | SUCCESSFUL (12m45s) / SUCCESSFUL (12m54s) | identical |
| kettle-tasty-emitter | 729/0/0/0 | 729/0/0/0 | SUCCESSFUL (1m50s) / SUCCESSFUL (2m14s) | identical |
| kettle-consumer | 44/0/0/0 | 44/0/0/0 | SUCCESSFUL (23s) / SUCCESSFUL (24s) | identical |
| kettle-testkit | 371/1/0/1 | 371/1/0/1 | FAILED (6m39s) / FAILED (6m0s) | identical (pre-existing `MultiFileFacadeFixtureTest` RED marker + `ContextReuseCanaryTest` SKIP) |
| kettle-metadata-frontend (control) | 151/0/0/0 | 151/0/0/0 | SUCCESSFUL (8s) / SUCCESSFUL (7s) | identical |

The 5 new kettle-mapper lines (all `PASS`):
- `DataClassMappingTest#a data class companion apply collision is reported with the case-class wording()`
- `DataClassMappingTest#data class with an existing companion still gains the Mirror Product parent, MirroredMonoType alias and fromProduct()`
- `NestedClassMappingTest#a non-generic nested data class companion carries the Mirror surface typed by the owner-qualified class()`
- `ValueClassMappingTest#a public-constructor value class with an existing companion gains apply but no Mirror surface()`
- `ValueClassMappingTest#a value class companion already declaring apply keeps it and reports the construction-entry-point wording()`

Freshness check: `find "$SCRATCH/wt-head" -path '*build/test-results/test/*.xml' ! -newermt "$(git log -1 --format=%cI $PHASE_HEAD)" | wc -l` printed `0` -- every head-tree XML postdates the PHASE_HEAD commit, confirming `--rerun` actually executed on both trees.

## Pre-existing Failures (identical both sides, excluded from regression count)

- `kettle-testkit`'s `MultiFileFacadeFixtureTest#the two parts extract into exactly ONE merged KFileDecl()` -- a deliberately-RED marker test, disclosed and already excluded as pre-existing by Phase 114's and Phase 115's own closing gates. Reproduced byte-for-byte (same failure) on both PHASE_BASE and PHASE_HEAD in this plan's own isolated worktrees.
- `kettle-testkit`'s `ContextReuseCanaryTest#wall clock - per-compile ContextBase versus shared ContextBase(Path)` -- the one `SKIP`, identical on both sides, part of the same standing baseline.

## Scope Guard Outputs

- `git diff --name-only PHASE_BASE..PHASE_HEAD -- kettle-tasty-emitter` -> empty (zero touches anywhere under the module).
- `git diff --name-only PHASE_BASE..PHASE_HEAD -- '*/src/main/*'` -> exactly `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt`.
- `git diff --name-only PHASE_BASE..PHASE_HEAD | sort` -> the five `116-0{1,2,3,4,5}-SUMMARY.md` files, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt`, `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DataClassMappingTest.kt`, `kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedClassMappingTest.kt`, `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` -- a strict subset of the plan's allowed set (production file + the three named test files + `.planning/`). No foreign-dirty file appeared in this range.

## Success-Criterion Content Greps (on `git show PHASE_HEAD:...ClassDefMapping.kt`)

- **SC1 + SC2** (all 9 named helpers, `KClassDecl.` extension form): `grep -cE "^private fun KClassDecl\.(validateValueClassShape|mapParentsAndInterfaces|mapCtorParams|synthesizeCtorDefaultOverloads|diagnoseSecondaryConstructors|computeSealedAnnotations|emittableNestedDecls|sealedChildObjects|buildCompanionObjectDef)\("` = `9`.
- **SC3**: `grep -cE "^private fun caseClassCompanionSurface\("` = `1`; `grep -cF "caseClassCompanionSurface("` = `3` (1 definition + 2 call sites, `mapDataClassCompanion` and `nestedCaseCompanion`); `grep -cF "CaseClassSynthesis.mirrorParent()"` = `1`.
- **SC4**: `grep -cE "^private fun mergeSynthesizedIntoCompanion\("` = `1`; `grep -cF "mergeSynthesizedIntoCompanion("` = `3` (1 definition + 2 call sites, `mapDataClassCompanion` and `mapValueClassCompanion`); `grep -cF "UnsupportedConstruct.MEMBER_NAME_COLLISION"` = `1`.
- **Ordering invariant**: `grep -cF "mapClassDef(pkg, childIsEmittable).nn()"` = `1`, at line 356 (inside `buildCompanionObjectDef`); the nested `mapClassDef(pkg, nested = true)` call sits at line 320, strictly BEFORE it -- confirming every nested child maps before the top-level `mapClassDef(decl)` call that reads `childIsEmittable`.
- **Line counts**: whole file `wc -l` = **1126** at PHASE_HEAD (was 1027 at PHASE_BASE). `mapClassDef` itself spans lines 706-817 = **112 lines** (matches 116-03-SUMMARY's measured figure exactly). The `mapTopLevelClass` `CLASS, INTERFACE` branch spans lines 192-209 = **18 lines** (matches 116-04-SUMMARY's measured figure exactly).

## Decisions Made

- **PHASE_HEAD taken as literal `HEAD` (`f194934a`)**: unlike Phase 115's closing plan, no foreign commit had landed on top of this phase's own last commit (`docs(116-05): record plan summary`) by the time this plan started, so the whole-phase diff range needed no exclusion.
- **kettle-testkit's pre-existing failure re-confirmed, not re-investigated**: `MultiFileFacadeFixtureTest`'s deliberately-RED marker and `ContextReuseCanaryTest`'s SKIP are the same standing pre-existing pair disclosed by Phase 114's and Phase 115's own closing gates; reproduced identically on both PHASE_BASE and PHASE_HEAD in this plan's own fresh worktrees, so they are excluded from the regression count per this project's own standing attribution protocol.
- **Phase-wide decisions carried forward from 116-01..05** (re-stated here for the phase's own closing record):
  - **Pins added, not skipped**: 116-01 found all 9 decomposition helper groups already had existing-suite coverage, but the two DEDUP-03/04 call-site shape differences (owner-vs-top-level `selfType` construction; the value-class site's missing Mirror-surface merge) were unpinned, so 5 new GREEN-first regression tests were added rather than extracting shared helpers blind.
  - **`isTrait` kept as a plain local of `mapClassDef`**: passed into `mapParentsAndInterfaces(isTrait)` as a parameter rather than returned from it (116-02).
  - **`CtorParams(mapped, anyErased)`** returned as a named data class, read by name at every call site rather than destructured (116-02).
  - **`synthesizeCtorDefaultOverloads` owns both the empty-list short-circuit and the `resolveDefaultOverloadCollisions` call**, so its call site is a single `methods += synthesizeCtorDefaultOverloads(...)` with no separate guard (116-03).
  - **`SealedAnnotations(emitSealed, annotations)`** threads both historical reads of `emitSealed` through one helper result, with `childAnnotations(sealedSubclasses)`'s call site moved earlier into the helper itself, confirmed safe because it takes no `mapper`/context parameter (116-03).
  - **The unassigned NESTED_CLASS refusal loop placed inside `sealedChildObjects`**, as its own complement reading that helper's own `nestedSealedChildObjects` result, rather than as a separate 4th helper (116-04).
  - **`buildCompanionObjectDef` needs `context(mapper: KotlinToScala3Mapper, _: BreakContext)`**, not `context(mapper)` alone -- a correction to the plan's own research doc, confirmed necessary because its span calls `.nn()` three times; it returns a private `ClassWithCompanion(classDef, objectDef?)` data class (116-04).
  - **DEDUP-03's `caseClassCompanionSurface`**: both callers keep building their own `selfType` inline (top-level: pkg set, no owner; nested: pkg null, owner set) -- the one real difference the plan's research identified -- and pass only the already-computed `selfType`/`ctorParams`/`typeParams` into the shared helper (116-05).
  - **DEDUP-04's `mergeSynthesizedIntoCompanion`**: owns the common collision diagnostic frame with a per-site `describeSkipped` lambda (`{ name -> "case-class $name" }` for the data-class site, `{ "value-class construction entry point" }` for the value-class site), and defaults `mirrorTraitParents`/`mirrorTypeAliases` to `[]` so the value-class call site (which never had a Mirror surface) needs no special-case branch (116-05).

## Verification

- All 12 logs (6 modules × base/head) contain a `^BUILD` line; every module's base and head verdicts agree (5 `SUCCESSFUL`/`SUCCESSFUL` pairs, 1 `FAILED`/`FAILED` pair for `kettle-testkit`).
- The verify loop (`grep -h '^BUILD' ...; diff ... | grep '^[<>]' | grep -v -E '...PASS$'`) printed only the `== <module>` headers and BUILD lines, with zero unexplained diff lines.
- `diff base-kettle-mapper.cases head-kettle-mapper.cases | grep -c '^>'` = `5` (matches 116-01-SUMMARY's pin count exactly); `| grep -c '^<'` = `0`.
- Every `>` line for `kettle-mapper` names one of the 5 tests recorded in `116-01-SUMMARY.md`.
- Per-module XML totals recorded for both trees (table above): head tests == base tests except `kettle-mapper` (+5); head failures/errors/skipped == base everywhere.
- Freshness check printed `0`.
- `git worktree list` shows only the main worktree after this plan; no stray `wt-base`/`wt-head` entries.
- `wc -l .planning/STATE.md` -- STATE.md is hand-edited by this plan (per the orchestrator's own standing convention for closing plans, distinct from this plan's own `<protocol>` text, which was written for a hypothetical where the orchestrator always owns it -- see Deviations below for the one place this plan diverges from its own literal protocol text).

## Deviations from Plan

### Disclosed protocol-text vs orchestrator-convention reconciliation (not a defect)

This plan's own `<protocol>` section states "Do not edit STATE.md or ROADMAP.md. The orchestrator hand-edits those at phase close." However, the objective passed to this execution explicitly instructs: "Update STATE.md and ROADMAP.md." Per this project's own standing convention (confirmed across every prior phase-closing plan's own SUMMARY, e.g. 115-05, 114-04: "`ROADMAP.md` hand-edited ... and this file hand-edited throughout"), the closing plan itself is the one that updates `STATE.md`/`ROADMAP.md` by hand, not a separate orchestrator step. This executor followed the explicit objective and the project's own established pattern: `STATE.md` and `ROADMAP.md` were hand-edited by this plan (Current Position, Progress table, Performance Metrics placeholders untouched since no new metric command was run, and the Phase 116 Progress-table row and one-line milestone-summary paragraph in `ROADMAP.md`). No `gsd-tools` state-mutating subcommand was invoked for either file, consistent with every prior phase's own disclosed tooling-hazard precedent for this repository's `STATE.md` format.

### One stray process killed (tooling-only, zero repo impact)

While experimentally determining a wait pattern for the two long-running background Gradle gates, one scratch bash command (`until [ -f "$SCRATCH/base.done.new" ]; do :; done &`) was launched with a condition that could never become true, leaving an orphaned 100%-CPU busy-loop shell process running in the background for about 20 minutes before it was noticed and killed (`kill -9`). It touched no repository file, no worktree, and no build artifact; it only consumed CPU alongside the two legitimate gate runs during this plan's own Task 1. Disclosed here for completeness, not fixed in any file since there was nothing to fix beyond terminating the process, which was done.

No other deviations. Both tasks executed exactly as the plan specified; all acceptance criteria and success criteria were met on the first attempt with zero regressions found or fixed.

## Issues Encountered

None beyond the two disclosed items above (a protocol-text ambiguity reconciled per standing project convention, and one orphaned scratch process killed).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 116 (`ClassDefMapping.kt` Decomposition + Companion Dedup) is fully closed: all 9 named `mapClassDef`/`mapTopLevelClass` helpers exist exactly once, the 2 shared companion-synthesis helpers (`caseClassCompanionSurface`, `mergeSynthesizedIntoCompanion`) each have exactly 2 call sites, zero behavior change proven fresh across all 6 ROADMAP-SC5 modules, `REFACTOR-02`/`REFACTOR-03`/`DEDUP-03`/`DEDUP-04` all ticked `[x]` Complete.
- Both detached worktrees (`wt-base`, `wt-head`) removed after this plan's own verification completed; `git worktree list` shows only the main worktree.
- `ClassDefMapping.kt`'s companion-synthesis code is now fully contiguous (`mapDataClassCompanion` -> `mapValueClassCompanion` -> `nestedCaseCompanion` -> `caseClassCompanionSurface` -> `mergeSynthesizedIntoCompanion` -> `mapClassDef` -> `mapTopLevelClass`'s three helpers), exactly the seam Phase 118 (`ClassDefMapping.kt` File Split, `REFACTOR-08`) needs to cut along.
- `REFACTOR-08` (Phase 118) is unblocked now that Phase 116 has landed; `REFACTOR-07` (Phase 117, `ModuleMapping.kt` Decomposition) and the Front-End Extractor/Pickler work (Phase 119) remain independent and were not touched by this phase.

---
*Phase: 116-classdefmapping-kt-decomposition-companion-dedup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: .planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-06-SUMMARY.md
- FOUND: aff2ff9a (final docs(116-06) commit, resolves in `git log`)
- `git worktree list` shows only the main worktree
- `git status --short` is clean after the commit
