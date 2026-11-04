---
phase: 114-early-low-risk-deduplication
plan: 01
subsystem: kettle-mapper
tags: [kotlin, dedup, kettle-util, ir-extraction, metadata-extraction, inner-class]

requires: []
provides:
  - "kettle-util's dev.kettle.util.FreshNames.kt: shared OUTER_BASE_NAME constant + freshName(base, takenNames) helper"
  - "kettle-util's first unit test (FreshNamesTest, 5 cases)"
  - "IrModuleExtractor and MetadataClassExtractor both rewired onto the shared helper, local copies deleted"
affects: [114-02, 114-04]

tech-stack:
  added: []
  patterns:
    - "Cross-module fresh-name-synthesis logic (base + collision-avoiding suffixing) now lives once in kettle-util, imported by both kotlinc-IR and kotlin-metadata front ends"

key-files:
  created:
    - kettle-util/src/main/kotlin/dev/kettle/util/FreshNames.kt
    - kettle-util/src/test/kotlin/dev/kettle/util/FreshNamesTest.kt
  modified:
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt

key-decisions:
  - "Followed the phase's Wave 0 decision (114-VALIDATION.md item 2): added kettle-util's first unit test rather than relying solely on the two front ends' own inner-class acceptance tests for coverage."
  - "RECEIVER_BASE_NAME/receiverName (a second, separate fresh-name duplicate at IrModuleExtractor.kt:91,465 and MetadataMemberExtractor.kt:33,203) deliberately left untouched -- DEDUP-01's scope names only outerParamName/OUTER_BASE_NAME. Recorded below as a follow-up candidate the new freshName helper already fits."

requirements-completed: [DEDUP-01]

duration: ~10min
completed: 2026-11-04
---

# Phase 114 Plan 01: Shared OUTER_BASE_NAME + freshName in kettle-util Summary

Unified the two byte-identical copies of `OUTER_BASE_NAME` + `outerParamName` (one in
`kettle-compiler-plugin`'s `IrModuleExtractor`, one in `kettle-metadata-frontend`'s `MetadataClassExtractor`)
into a single new `kettle-util/FreshNames.kt`, test-first, with zero behavior change in either front end.

## Performance

- **Duration:** ~10 min (two short Gradle builds plus three targeted test re-runs, all green on first try)
- **Completed:** 2026-11-04
- **Tasks:** 2/2 complete
- **Files modified:** 5 (2 created, 3 modified)

## Accomplishments

- `kettle-util` gained its first unit test (`FreshNamesTest`, 5 cases) pinning `freshName`'s collision
  behavior directly, alongside the new `FreshNames.kt` (`OUTER_BASE_NAME` + `freshName(base, takenNames)`).
- Both `IrModuleExtractor` (kotlinc IR front end) and `MetadataClassExtractor` (kotlin-metadata front end)
  now call `freshName(OUTER_BASE_NAME, ...)` from `kettle-util`; both local `outerParamName` private
  functions and both local `OUTER_BASE_NAME` constants were deleted -- exactly one definition of each now
  exists repo-wide.
- Zero behavior change confirmed: `kettle-metadata-frontend:test` (145/0/0/0), the four targeted
  `kettle-compiler-plugin` InnerClass* test classes (`InnerClassIrProbeTest` 12/0/0/0,
  `InnerClassExtractionTest` 6/0/0/0, `InnerClassAcceptanceTest` 4/0/0/0, `InnerClassDifferentialTest`
  4/0/0/0), and `kettle-testkit`'s `InnerClassConsumerProofTest` (4/0/0/0) all stayed green on the first run.

## Task Commits

Each task was committed atomically, with explicit pathspecs in a shared worktree carrying ~68 foreign-dirty
files from a concurrent peer session (never staged or touched):

1. **Task 1 (TDD, RED):** `efaaa457` -- `test(114-01): add failing test for kettle-util freshName`
2. **Task 1 (TDD, GREEN):** `f33c0be1` -- `feat(114-01): add shared OUTER_BASE_NAME + freshName to kettle-util`
3. **Task 2:** `904daec3` -- `refactor(114-01): use shared kettle-util freshName for inner-class outer param`

_Note: Task 1 used the TDD RED/GREEN flow per its `tdd="true"` marker; Task 2 was a single-commit rewire._

## Files Created/Modified

- `kettle-util/src/main/kotlin/dev/kettle/util/FreshNames.kt` -- new: `OUTER_BASE_NAME` constant + `freshName(base, takenNames)` helper (the sole definition of each, repo-wide)
- `kettle-util/src/test/kotlin/dev/kettle/util/FreshNamesTest.kt` -- new: 5-case JUnit 5 unit test pinning `freshName`'s collision behavior and `OUTER_BASE_NAME`'s literal value
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` -- deleted local `OUTER_BASE_NAME` const and `outerParamName` fun (plus its KDoc); call site now `freshName(OUTER_BASE_NAME, ...)`; added `import dev.kettle.util.OUTER_BASE_NAME` and `import dev.kettle.util.freshName`
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` -- deleted local `OUTER_BASE_NAME` const and its file-level KDoc, and `outerParamName` fun; preserved the KDoc's still-true fact ("only the single-level, non-generic-outer case is supported") as a one-line comment directly above the `outerParam` call site; call site now `freshName(OUTER_BASE_NAME, ...)`; added `import dev.kettle.util.OUTER_BASE_NAME` and `import dev.kettle.util.freshName`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt` -- comment-only: stale `MetadataClassExtractor.OUTER_BASE_NAME` reference in the class KDoc corrected to `dev.kettle.util.OUTER_BASE_NAME`

## Decisions Made

- Added kettle-util's first unit test per the phase's own Wave 0 decision (114-VALIDATION.md item 2):
  the module already had JUnit 5 wired with zero tests, this plan puts real logic into it for the first
  time, and the test is small (~20 lines) -- the consuming modules' inner-class acceptance tests remain
  the integration proof, this test pins the helper itself.
- Left `RECEIVER_BASE_NAME`/`receiverName` (a second, separate copy of the same fresh-name pattern) out of
  scope, as the plan's objective explicitly named only `outerParamName`/`OUTER_BASE_NAME`. See "Follow-up
  candidates" below.

## Deviations from Plan

None -- plan executed exactly as written. Both tasks' acceptance criteria (greps, build logs, XML test
counts, commit path lists) matched exactly on the first attempt; no Rule 1/2/3 auto-fixes were needed.

## Follow-up candidates (deliberately out of scope for DEDUP-01)

- `RECEIVER_BASE_NAME` + `receiverName` are a second, independent copy of the same fresh-name-synthesis
  pattern (`IrModuleExtractor.kt:91,465` and `MetadataMemberExtractor.kt:33,203`). The new `freshName`
  helper in `kettle-util` fits them directly (`freshName(RECEIVER_BASE_NAME, takenNames)`), but DEDUP-01's
  text names only `outerParamName`/`OUTER_BASE_NAME`, so this pair was not touched here.

## Verification Evidence

- `grep -rn "fun freshName(" --include='*.kt' kettle-*/src/main` -- exactly 1 line (kettle-util/FreshNames.kt)
- `grep -rn "const val OUTER_BASE_NAME" --include='*.kt' kettle-*/src/main` -- exactly 1 line (kettle-util/FreshNames.kt)
- `grep -rn "outerParamName" --include='*.kt' kettle-*/src/main` -- zero matches
- `RECEIVER_BASE_NAME` count in `IrModuleExtractor.kt` unchanged vs phase base (4 == 4)
- `kettle-util:test` (fresh, detached worktree): RED `BUILD FAILED` then GREEN `BUILD SUCCESSFUL in 5s`, `TEST-dev.kettle.util.FreshNamesTest.xml` tests="5" failures="0" errors="0" skipped="0"
- `kettle-metadata-frontend:test --rerun`: `BUILD SUCCESSFUL in 18s`, 145/0/0/0 across its full suite
- `kettle-compiler-plugin:test --tests "*InnerClass*" --rerun`: `BUILD SUCCESSFUL in 1m 7s`; `InnerClassIrProbeTest` 12/0/0/0, `InnerClassExtractionTest` 6/0/0/0, `InnerClassAcceptanceTest` 4/0/0/0, `InnerClassDifferentialTest` 4/0/0/0
- `kettle-testkit:test --tests "*InnerClassConsumerProofTest*" --rerun`: `BUILD SUCCESSFUL in 39s`, 4/0/0/0
- `git diff --name-only <phase-base>..HEAD -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm` -- empty (peer session's in-progress migration never touched)
- All three commits (`efaaa457`, `f33c0be1`, `904daec3`) each list only their own `files_modified` paths (`git log --name-only`)
- Detached worktree `wt-114-01` removed at plan end; `git worktree list` no longer lists it

## Self-Check: PASSED

All created files confirmed present (`kettle-util/.../FreshNames.kt`, `kettle-util/.../FreshNamesTest.kt`,
this SUMMARY.md); all three task commits (`efaaa457`, `f33c0be1`, `904daec3`) confirmed present in
`git log --oneline --all`.
