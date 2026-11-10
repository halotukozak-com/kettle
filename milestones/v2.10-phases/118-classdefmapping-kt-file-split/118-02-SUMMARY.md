---
phase: 118-classdefmapping-kt-file-split
plan: 02
subsystem: refactor
tags: [kotlin, mapper, file-split, nested-class-routing, zero-behavior-change]

# Dependency graph
requires:
  - phase: 118-classdefmapping-kt-file-split
    provides: "118-01's CompanionSynthesis.kt (391 lines) and the 761-line post-118-01 ClassDefMapping.kt, this plan's nested-class-routing group still among its 21 remaining declarations"
provides:
  - "NestedClassRouting.kt (386 lines): the 9 nested-class-routing declarations moved verbatim out of ClassDefMapping.kt"
  - "ClassDefMapping.kt at its final 384-line shape (pure deletion from the 761-line post-118-01 state, 0 added / 742 deleted against PHASE_BASE), holding only mapClassDef and its 6 helpers/3 data classes plus sealedChildMappingFailureReason and KTypeParam.isMappable"
  - "MirrorFormalValidationTest's Mirror-surface baseline swapped: ClassDefMapping.kt removed, NestedClassRouting.kt added"
affects: [118-03]

# Tech tracking
tech-stack:
  added: []
  patterns: ["Mechanical PHASE_BASE-line-range file split via the committed Python script (split118.py), verified by a line-multiset conservation check (conserved.py) and per-range verbatim-substring checks (moved.py) -- same mechanism as 118-01, applied to the `nested` stage"]

key-files:
  created:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MirrorFormalValidationTest.kt

key-decisions:
  - "Did not commit after Task 1's split alone; Task 1's split and Task 2's test-baseline update were committed together in one commit, so no commit in history has a red MirrorFormalValidationTest -- same pattern as 118-01"
  - "Zero private->internal visibility widening was needed -- planning's dry run predicted this and it held exactly, same as 118-01"
  - "Accepted the real measured line counts (384/391/386) over the ROADMAP's informal '~350' target, per the scope decision already recorded in 118-VALIDATION.md; did not add a fourth file or extract further helpers to chase the lower number"

patterns-established: []

requirements-completed: []

# Metrics
duration: ~20min
completed: 2026-11-05
---

# Phase 118 Plan 02: Cut nested-class routing group into NestedClassRouting.kt Summary

**Moved the 9 nested-class-routing declarations (innerRefusalReason, promoteOuterTypeParams, isJvmPubliclyVisible, mapTopLevelClass, emittableNestedDecls, sealedChildObjects, ClassWithCompanion, buildCompanionObjectDef, mapObjectDef) out of ClassDefMapping.kt into a new NestedClassRouting.kt via the plan's own split118.py script, bringing ClassDefMapping.kt to its final 384-line shape with zero visibility widening and zero behavior change.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-11-05 (session start)
- **Completed:** 2026-11-05T03:59:00+01:00
- **Tasks:** 2
- **Files modified:** 3 (1 created, 2 modified)

## Accomplishments
- `PHASE_BASE` resolved to `1a1a548d4168d3a484e886841f8cc12ea690ad98` ("docs(118): create phase plan"); all three preconditions passed: 118-01's refactor commit (`7446449e`) is an ancestor of HEAD, `conserved.py "$PHASE_BASE"` printed `CONSERVED old=1008 new=1008 missing=0 extra=0` before any edit, `ClassDefMapping.kt` was 761 lines, and `git status --short` on the touched paths was empty.
- Ran `python3 -I .planning/phases/118-classdefmapping-kt-file-split/scripts/split118.py nested "$PHASE_BASE"`. Result: `NestedClassRouting.kt` created at 386 lines, `ClassDefMapping.kt` rewritten to 384 lines, `CompanionSynthesis.kt` untouched (`git diff --quiet HEAD -- CompanionSynthesis.kt` exited 0).
- `git diff --numstat "$PHASE_BASE" -- ClassDefMapping.kt`: `0  742` (pure deletion against PHASE_BASE, as required).
- `conserved.py "$PHASE_BASE"` printed `CONSERVED old=1008 new=1008 missing=0 extra=0` and exited 0, both right after the split and again at HEAD after the commit.
- All four `moved.py` range checks printed `hits=1`:
  - `46-132 -> NestedClassRouting.kt: 77 lines hits=1`
  - `176-380 -> NestedClassRouting.kt: 197 lines hits=1`
  - `1056-1126 -> NestedClassRouting.kt: 67 lines hits=1`
  - `705-1054 -> ClassDefMapping.kt: 321 lines hits=1`
- Compile gate `:kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun`: `BUILD SUCCESSFUL in 5s`, 0 `^e:` lines, 0 `^w:` lines under `/src/main/`. No visibility widening was needed (planning's dry run predicted zero; confirmed).
- Declaration-count, visibility and import-count spot checks all matched the plan's acceptance criteria exactly: ClassDefMapping.kt has 12 top-level `(internal|private) (fun|val|data class)` declarations, CompanionSynthesis.kt 8, NestedClassRouting.kt 9 (29 total, equal to PHASE_BASE's 29); the 4 named nested-routing private helpers (`isJvmPubliclyVisible`, `emittableNestedDecls`, `sealedChildObjects`, `buildCompanionObjectDef`) landed in NestedClassRouting.kt and the 6 named ClassDefMapping private helpers stayed in ClassDefMapping.kt; import counts 29 (ClassDefMapping.kt) and 18 (NestedClassRouting.kt); `@file:OptIn` present exactly once in ClassDefMapping.kt and zero times in NestedClassRouting.kt.
- Measured the Mirror-token file set before editing the test baseline: `grep -lP 'Mirror(?!s)' kettle-mapper/src/main/kotlin/dev/kettle/mapper/*.kt` listed exactly `CaseClassSynthesis.kt, CompanionSynthesis.kt, EnumSynthesis.kt, KotlinToScala3Mapper.kt, NestedClassRouting.kt, SealedHierarchySynthesis.kt` -- matching the plan's prediction exactly (ClassDefMapping.kt no longer matches; NestedClassRouting.kt now does), so the baseline edit needed no further disclosure.
- Swapped one line in `MirrorFormalValidationTest`'s `baseline` sortedSetOf: deleted the `ClassDefMapping.kt` entry, inserted `NestedClassRouting.kt` directly after `KotlinToScala3Mapper.kt`, keeping the list alphabetical. No other line in the file was touched (KDoc and assertion message unchanged).
- Targeted test `:kettle-testkit:test --tests 'dev.kettle.testkit.consumer.MirrorFormalValidationTest' --rerun`: `BUILD SUCCESSFUL in 19s`; XML `tests="4" skipped="0" failures="0" errors="0"`.
- Wave gate `:kettle-mapper:test --rerun` (run in background): `BUILD SUCCESSFUL in 5s`. Summed JUnit XML totals across all 35 `kettle-mapper/build/test-results/test/TEST-*.xml` files (fresh timestamps, same minute as the run): `tests=440 failures=0 errors=0 skipped=0`, matching the 117-04-SUMMARY.md / 118-01-SUMMARY.md baseline of 440 exactly (pure relocation, no new or dropped tests).
- Committed all three files together in one commit: `179be1d0` ("refactor(kettle-mapper): move nested-class routing into NestedClassRouting.kt").
- Verified the commit: exactly 1 added line / 1 removed line in `MirrorFormalValidationTest.kt` (the swap), `git show --name-only` lists exactly the three expected files (ClassDefMapping.kt, NestedClassRouting.kt, MirrorFormalValidationTest.kt), and `git diff --stat PHASE_BASE..HEAD -- .planning/STATE.md .planning/ROADMAP.md .planning/REQUIREMENTS.md` is empty (no planning-doc bookkeeping touched, per this plan's protocol, deferred to 118-03).

## Task Commits

Each task was committed atomically:

1. **Task 1: Cut the nested-class routing group into NestedClassRouting.kt and finalize ClassDefMapping.kt** - no separate commit (plan step 5 explicitly defers committing until Task 2, so that no commit in history has a red `MirrorFormalValidationTest`)
2. **Task 2: Swap MirrorFormalValidationTest's baseline entry, run the wave gate, commit** - `179be1d0` (refactor) -- includes both the Task 1 split and the test baseline swap

_Note: this plan's own protocol defers all STATE.md/ROADMAP.md/REQUIREMENTS.md bookkeeping to the closing plan 118-03; no `gsd-tools` write subcommand was run and no plan-metadata commit was made for STATE/ROADMAP here._

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt` - new file, 386 lines; holds the 9 nested-class-routing declarations moved verbatim from `ClassDefMapping.kt`, with no `@file:OptIn` header (the group uses no experimental API) and an 18-import subset of PHASE_BASE's 40
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` - 761 -> 384 lines (the final shape for REFACTOR-08): pure deletion of exactly the 742 lines moved out versus PHASE_BASE (378 of those deleted in this plan, the remainder already deleted by 118-01), its import block rewritten from the inherited 40 down to its final 29, the `@file:OptIn(ExperimentalStdlibApi::class)` header kept, holding only `mapClassDef` and its 6 helpers/3 data classes plus `sealedChildMappingFailureReason` and `KTypeParam.isMappable`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MirrorFormalValidationTest.kt` - one line swapped in the Mirror-surface file baseline (`ClassDefMapping.kt` removed, `NestedClassRouting.kt` added, alphabetical order preserved), nothing else changed

## Decisions Made
- Followed the plan's instruction to commit Task 1's split together with Task 2's test-baseline fix in a single commit, rather than two commits, keeping history green throughout -- same pattern as 118-01.
- No visibility widening was required; the plan's "widen the single unresolved-reference declaration" fallback rule was not exercised.
- Accepted the measured 384/391/386 line counts as final per 118-VALIDATION.md's recorded scope decision, rather than extracting a fourth file to chase the ROADMAP's informal "~350" figure.

## Deviations from Plan

None - plan executed exactly as written. All line counts, conservation/move-check outputs, compile results, and test totals matched the plan's acceptance criteria and the planning dry run's predictions exactly.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `ClassDefMapping.kt` is now at its final 384-line shape; `CompanionSynthesis.kt` (391 lines) and `NestedClassRouting.kt` (386 lines) are both fully in place with their own verified import sets. Across all three files, every PHASE_BASE declaration line is conserved exactly once (`conserved.py` confirms 0 missing / 0 extra).
- `MirrorFormalValidationTest`'s Mirror-surface baseline now names CompanionSynthesis.kt and NestedClassRouting.kt (not ClassDefMapping.kt), and passes 4/4.
- REFACTOR-08's code-level work is complete (both cuts landed, kettle-mapper 440/440 green), but REFACTOR-08 remains Pending in REQUIREMENTS.md; STATE.md and ROADMAP.md are untouched, as this plan's protocol requires -- all three bookkeeping updates are deferred to 118-03, the closing plan.
- No blockers. 118-03 should run the phase-wide closing gate (whole-phase scope guard, REFACTOR-08 bookkeeping, STATE.md/ROADMAP.md/REQUIREMENTS.md updates) per 118-VALIDATION.md.

---
*Phase: 118-classdefmapping-kt-file-split*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
- FOUND: commit 179be1d0 in `git log --oneline --all`
- FOUND: .planning/phases/118-classdefmapping-kt-file-split/118-02-SUMMARY.md
