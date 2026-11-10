---
phase: 118-classdefmapping-kt-file-split
plan: 01
subsystem: refactor
tags: [kotlin, mapper, file-split, mirror-synthesis, zero-behavior-change]

# Dependency graph
requires:
  - phase: 116-classdefmapping-kt-decomposition-companion-dedup
    provides: "The 1126-line ClassDefMapping.kt with 29 top-level declarations, no wrapping facade, this plan's companion/Mirror group among them"
provides:
  - "CompanionSynthesis.kt (391 lines): the 8 companion/Mirror-synthesis declarations moved verbatim out of ClassDefMapping.kt"
  - "ClassDefMapping.kt shrunk to 761 lines (pure deletion, 0 added / 365 deleted)"
  - "MirrorFormalValidationTest's Mirror-surface baseline updated to include CompanionSynthesis.kt"
affects: [118-02, 118-03]

# Tech tracking
tech-stack:
  added: []
  patterns: ["Mechanical PHASE_BASE-line-range file split via a committed Python script (split118.py), verified by a line-multiset conservation check (conserved.py) and per-range verbatim-substring checks (moved.py)"]

key-files:
  created:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MirrorFormalValidationTest.kt

key-decisions:
  - "Did not commit after Task 1's split alone; Task 1's split and Task 2's test-baseline update were committed together in one commit, so no commit in history has a red MirrorFormalValidationTest"
  - "Zero private->internal visibility widening was needed -- planning's dry run predicted this and it held exactly"

patterns-established: []

requirements-completed: []

# Metrics
duration: ~20min
completed: 2026-11-05
---

# Phase 118 Plan 01: Cut companion/Mirror-synthesis group into CompanionSynthesis.kt Summary

**Moved the 8 companion/Mirror-synthesis declarations (withCompanionHandle, mapEnumClass, mapDataClassCompanion, mapValueClassCompanion, nestedCaseCompanion, CaseClassCompanionSurface, caseClassCompanionSurface, mergeSynthesizedIntoCompanion) out of ClassDefMapping.kt into a new CompanionSynthesis.kt via the plan's own split118.py script, with zero visibility widening and zero behavior change.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-11-05 (session start)
- **Completed:** 2026-11-05T03:54:41+01:00
- **Tasks:** 2
- **Files modified:** 3 (1 created, 2 modified)

## Accomplishments
- `PHASE_BASE` resolved to `1a1a548d4168d3a484e886841f8cc12ea690ad98` ("docs(118): create phase plan"); both protocol preconditions passed (`git diff 20d05249..PHASE_BASE -- kettle-mapper/src/main` empty, PHASE_BASE `ClassDefMapping.kt` is 1126 lines).
- Ran `python3 -I .planning/phases/118-classdefmapping-kt-file-split/scripts/split118.py companion "$PHASE_BASE"`. Result: `CompanionSynthesis.kt` created at 391 lines, `ClassDefMapping.kt` rewritten to 761 lines.
- `git diff --numstat -- ClassDefMapping.kt`: `0  365` (pure deletion, as required).
- `conserved.py "$PHASE_BASE"` printed `CONSERVED old=1008 new=1008 missing=0 extra=0` and exited 0.
- All three `moved.py` range checks printed `hits=1`:
  - `134-174 -> CompanionSynthesis.kt: 41 lines hits=1`
  - `382-486 -> CompanionSynthesis.kt: 94 lines hits=1`
  - `488-703 -> CompanionSynthesis.kt: 211 lines hits=1`
- Compile gate `:kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun`: `BUILD SUCCESSFUL in 8s`, 0 `^e:` lines, 0 `^w:` lines under `/src/main/`. No visibility widening was needed (planning's dry run predicted zero; confirmed).
- Declaration-count and visibility spot checks all matched the plan's acceptance criteria exactly: CompanionSynthesis.kt has 8 top-level `(internal|private) (fun|val|data class)` declarations, ClassDefMapping.kt has 21; the two originally-`private` helpers (`caseClassCompanionSurface`, `mergeSynthesizedIntoCompanion`) stayed `private`; all 5 named `internal` declarations moved out of ClassDefMapping.kt and into CompanionSynthesis.kt (0 and 5 respectively).
- Measured the Mirror-token file set before editing the test baseline: `grep -lP 'Mirror(?!s)' kettle-mapper/src/main/kotlin/dev/kettle/mapper/*.kt` listed exactly `CaseClassSynthesis.kt, ClassDefMapping.kt, CompanionSynthesis.kt, EnumSynthesis.kt, KotlinToScala3Mapper.kt, SealedHierarchySynthesis.kt` -- matching the plan's prediction, so the baseline edit needed no further disclosure.
- Added one line to `MirrorFormalValidationTest`'s `baseline` sortedSetOf, directly after the `ClassDefMapping.kt` entry: `"kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt",`. No other line in the file was touched (KDoc and assertion message unchanged).
- Targeted test `:kettle-testkit:test --tests 'dev.kettle.testkit.consumer.MirrorFormalValidationTest' --rerun`: `BUILD SUCCESSFUL in 25s`; XML `tests="4" skipped="0" failures="0" errors="0"`.
- Wave gate `:kettle-mapper:test --rerun`: `BUILD SUCCESSFUL in 4s` (the `:kettle-mapper:test` task itself executed; its compile dependencies were already up to date from the Task 1 compile gate run on the identical tree). Summed JUnit XML totals across all `kettle-mapper/build/test-results/test/TEST-*.xml`: `tests=440 failures=0 errors=0 skipped=0`, matching the 117-04-SUMMARY.md baseline of 440 exactly (pure relocation, no new or dropped tests).
- Committed all three files together in one commit: `7446449e` ("refactor(kettle-mapper): move companion and Mirror synthesis into CompanionSynthesis.kt").
- Verified the commit: exactly 1 added line / 0 removed lines in `MirrorFormalValidationTest.kt`, the added line names `CompanionSynthesis.kt`; `git show --name-only` lists exactly the three expected files; `git diff --stat PHASE_BASE..HEAD -- .planning/STATE.md .planning/ROADMAP.md .planning/REQUIREMENTS.md` is empty (no planning-doc bookkeeping touched, per this plan's protocol).

## Task Commits

Each task was committed atomically:

1. **Task 1: Cut the companion/Mirror-synthesis group into CompanionSynthesis.kt** - no separate commit (plan step 5 explicitly defers committing until Task 2, so that no commit in history has a red `MirrorFormalValidationTest`)
2. **Task 2: Re-point MirrorFormalValidationTest's file baseline, run the wave gate, commit** - `7446449e` (refactor) -- includes both the Task 1 split and the test baseline update

_Note: this plan's own protocol defers all STATE.md/ROADMAP.md/REQUIREMENTS.md bookkeeping to the closing plan 118-03; no `gsd-tools` write subcommand was run and no plan-metadata commit was made for STATE/ROADMAP here._

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt` - new file, 391 lines; holds the 8 companion/Mirror-synthesis declarations moved verbatim from `ClassDefMapping.kt`, with its own `@file:OptIn(ExperimentalStdlibApi::class)` header and a 22-import subset of the original 40
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` - 1126 -> 761 lines, pure deletion of exactly the 365 lines moved out (the remaining 21 declarations and all 40 original imports are untouched; some imports are now unused, which Kotlin does not warn about -- 118-02 rewrites the import block to the final 29)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MirrorFormalValidationTest.kt` - one line added to the Mirror-surface file baseline (`CompanionSynthesis.kt`), nothing else changed

## Decisions Made
- Followed the plan's instruction to commit Task 1's split together with Task 2's test-baseline fix in a single commit, rather than two commits, keeping history green throughout.
- No visibility widening was required; the plan's "widen the single unresolved-reference declaration" fallback rule was not exercised.

## Deviations from Plan

None - plan executed exactly as written. All line counts, conservation/move-check outputs, compile results, and test totals matched the plan's acceptance criteria and the planning dry run's predictions exactly.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `ClassDefMapping.kt` is now 761 lines with 21 remaining declarations (the plain/data/value-class group plus the nested-class-routing group, both still to be separated in 118-02).
- `CompanionSynthesis.kt` is fully in place with its own verified import set; it will not be touched by 118-02's `nested` stage.
- `MirrorFormalValidationTest`'s Mirror-surface baseline is already up to date for this plan's state; 118-02 will swap `ClassDefMapping.kt` for `NestedClassRouting.kt` in that same baseline list (per 118-VALIDATION.md's per-task verification map).
- REFACTOR-08 remains Pending in REQUIREMENTS.md; STATE.md and ROADMAP.md are untouched, as this plan's protocol requires -- all three are deferred to 118-03.
- No blockers.

---
*Phase: 118-classdefmapping-kt-file-split*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt
- FOUND: commit 7446449e in `git log --oneline --all`
- FOUND: commit 4e697a71 in `git log --oneline --all`
- FOUND: .planning/phases/118-classdefmapping-kt-file-split/118-01-SUMMARY.md
