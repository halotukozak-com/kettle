---
phase: 119-front-end-extractor-pickler-decomposition
plan: 03
subsystem: compiler-plugin
tags: [kotlin-ir, extractClass, decomposition, refactor-05, kettle-compiler-plugin]

requires: []
provides:
  - "IrModuleExtractor.extractClass decomposed into 3 named helpers (extractPrimaryConstructorParams, extractSecondaryConstructors, jvmInternalNameOf), zero behavior change"
affects: [119-05, 119-06]

tech-stack:
  added: []
  patterns:
    - "Verbatim block extraction into plain private fun helpers (no context parameters needed), proven with verify_verbatim_move.py per block"

key-files:
  created: []
  modified:
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt

key-decisions:
  - "Open Question 2 resolved: the IR track (this plan) and the metadata track (119-04/119-05) stay in separate plans/files, since they live in different modules with different test gates and an asymmetric pin requirement -- not merged into one plan."
  - "isOuterGeneric stays inline in extractClass at its original position (between the secondary-constructors and classInternalName blocks), not relocated into the ctor-param helper group -- avoids a Pair return or a fourth helper and preserves evaluation order trivially; 119-05 makes the same choice for its metadata-side twin."

requirements-completed: []

duration: ~25min
completed: 2026-11-05
---

# Phase 119 Plan 03: IrModuleExtractor.extractClass Decomposition Summary

**Split `IrModuleExtractor.extractClass` (kettle-compiler-plugin) into 3 named, verbatim-moved private helpers -- `extractPrimaryConstructorParams`, `extractSecondaryConstructors`, `jvmInternalNameOf` -- zero behavior change, full module suite unchanged at 666/0/0/0.**

## Performance

- **Duration:** ~25 min (dominated by the detached-worktree compile/test cycle and the ~12-minute full-module gate)
- **Completed:** 2026-11-05
- **Tasks:** 2
- **Files modified:** 1 (production); evidence only for Task 2

## Accomplishments
- Extracted `extractPrimaryConstructorParams(irClass: IrClass): List<KValueParam>` -- the declared-ctor-params read plus the inner-class outer-param folding -- moved verbatim (comments included, each exactly once) out of `extractClass`.
- Extracted `extractSecondaryConstructors(irClass: IrClass, file: IrFile): List<KSecondaryConstructor>` -- the secondary-constructor diagnostic read -- moved verbatim.
- Extracted `jvmInternalNameOf(pkg: String, irClass: IrClass, ownerInternalName: Name?): Name` -- the JVM internal-name computation -- moved verbatim.
- Left `isOuterGeneric` inline in `extractClass` at its original position (not one of the 3 named helpers), per the plan's own Open-Question resolution.
- Placed all 3 helpers directly after `extractClass`'s closing brace, in call order, before `extractFunction`.
- Ran the full `kettle-compiler-plugin` suite in a detached worktree: `BUILD SUCCESSFUL`, 666 tests, 0 failures/errors/skipped -- identical to the 118-03-SUMMARY cross-check baseline (666/0/0/0), with no test file touched.

## Task Commits

Each task was committed atomically:

1. **Task 1: Extract the 3 IR helpers, compiling after each extraction** - `90d80a4a` (refactor)
2. **Task 2: Full kettle-compiler-plugin gate** - no commit (evidence-only task; no repo files changed)

**Plan metadata:** (this SUMMARY's own commit)

## Files Created/Modified
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - `extractClass` now orchestrates 3 named helpers via `val ctorParams = extractPrimaryConstructorParams(irClass)`, `val secondaryConstructors = extractSecondaryConstructors(irClass, file)`, `val classInternalName = jvmInternalNameOf(pkg, irClass, ownerInternalName)`; the 3 helper declarations follow `extractClass`'s closing brace in that same order. 68 insertions / 56 deletions.

## Decisions Made
- Open Question 2: kept the IR track (this plan) and the metadata track (119-04/119-05) as separate plans/files -- different modules, different test gates, one asymmetric pin only the metadata side needs.
- Kept `isOuterGeneric` inline at its original position in `extractClass`, not folded into `extractPrimaryConstructorParams` or made a fourth helper -- per the plan's own resolution of the two conflicting research recommendations.
- All 3 helpers are plain `private fun`s with no `context(...)` header: none of the 3 moved blocks calls `assume`/`nn()` or needs `nullable { }`'s `BreakContext`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Original comment left duplicated in extractClass after the secondary-constructors extraction**
- **Found during:** Task 1, step 3 (extracting `extractSecondaryConstructors`)
- **Issue:** The edit that replaced the `val secondaryConstructors = irClass.declarations...toList()` block with the call-site line did not also remove the 6-line comment ("// Secondary constructors are read only enough...") that had preceded it, because that comment had already been moved into the new helper's body. This left the comment duplicated at both the call site and inside the helper, which the verbatim-move proof for marker pair 2 caught directly: `hits=2` instead of the required `hits=1`.
- **Fix:** Removed the stray duplicate comment from the call site in `extractClass`, leaving it exactly once, inside `extractSecondaryConstructors`.
- **Files modified:** `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (fixed before the Task 1 commit, so the committed diff never contained the duplicate)
- **Commit:** `90d80a4a` (the fix is folded into Task 1's single commit; no separate commit was needed since the duplicate was caught and corrected before committing)

No other deviations. All 5 `verify_verbatim_move.py` proofs printed `hits=1` after the fix, WARN_AFTER (0) equaled WARN_BEFORE (0), and the full-module gate matched the pre-plan baseline exactly.

## Issues Encountered
None beyond the self-caught duplicate comment above.

## User Setup Required
None - no external service configuration required.

## Verification Evidence

- Compile-per-step gate (detached worktree `git worktree add --detach`): `compileKotlin` succeeded after each of the 3 extractions; the final `compileKotlin :kettle-compiler-plugin:compileTestKotlin --rerun` run printed `BUILD SUCCESSFUL in 50s`. `grep -c '^w: .*IrModuleExtractor.kt'` was `0` both before and after (WARN_BEFORE == WARN_AFTER).
- Acceptance-criteria grep line (run from the main repo root) printed, in order: `3`, `1`, `1`, `1`, `6`, `1` -- exactly as required (3 helper declarations, 1 each call site, 6 total declaration+call occurrences, 1 `isOuterGeneric` line still present).
- All 5 `verify_verbatim_move.py` calls against `$PLAN_START` (`347256b5`) printed `hits=1`.
- Line-order check: `val secondaryConstructors = extractSecondaryConstructors` (line 222) precedes `val isOuterGeneric = irClass.isInner` (line 226), which precedes `val classInternalName = jvmInternalNameOf` (line 249) -- original relative order preserved.
- `git show --stat 90d80a4a` lists only `IrModuleExtractor.kt`.
- Targeted suite (`:kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --tests "*InnerClass*" --tests "*ConstructorDefault*" --tests "*ExpectActualDefaultExtraction*" --rerun`): `BUILD SUCCESSFUL in 1m 59s`.
- Full-module suite (`:kettle-compiler-plugin:test --rerun --continue`): `BUILD SUCCESSFUL in 11m 55s`; aggregated JUnit XML totals: 666 tests, 0 failures, 0 errors, 0 skipped -- matches the 118-03-SUMMARY cross-check baseline (666/0/0/0) exactly, no test file touched (`git diff --stat "$PLAN_START" HEAD -- '*/src/test/*'` shows only the two sibling plans' own test files -- `MetadataClassExtractionTest.kt` from 119-04 and `Scala3TreePicklerTest.kt` from 119-01 -- never `kettle-compiler-plugin`'s own tests, confirming this plan touched zero test files).
- Detached worktree removed with `git worktree remove --force` (the worktree itself carried only the uncommitted copy of the already-committed production file); `git worktree list` afterward showed only the main tree.

## Next Phase Readiness
- `extractClass` is now decomposed per ROADMAP SC2 into ctor-param + outer-param-folding extraction, secondary-constructor extraction, and JVM-internal-name computation, all as named helpers -- ready for 119-05's metadata-side mirror (`extractPrimaryConstructorParams`/`extractSecondaryConstructors` share names where the source allows).
- Per this plan's own protocol, REFACTOR-05 stays Pending in REQUIREMENTS.md -- only 119-06 (the closing plan) ticks it. STATE.md and ROADMAP.md are deliberately left untouched by this plan, matching this phase's established pattern (117-04/118-03/119-01/119-04) of deferring that bookkeeping to the orchestrator.
- This plan ran concurrently with 119-01 (kettle-tasty-emitter test sources) and 119-04 (kettle-metadata-frontend test sources) in the same shared working tree; all three landed disjoint production/test files with no conflicts, confirmed by `git log --oneline 347256b5..HEAD` showing all 5 commits (2 per sibling plan plus this plan's 1) cleanly interleaved.

---
*Phase: 119-front-end-extractor-pickler-decomposition*
*Completed: 2026-11-05*

## Self-Check: PASSED
- FOUND: kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
- FOUND: .planning/phases/119-front-end-extractor-pickler-decomposition/119-03-SUMMARY.md
- FOUND commit: 90d80a4a
