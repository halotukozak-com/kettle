---
phase: 119-front-end-extractor-pickler-decomposition
plan: 04
subsystem: testing
tags: [kotlin-metadata, kmclass, kmconstructor, regression-pin, kettle-metadata-frontend]

requires: []
provides:
  - "A GREEN-first regression pin over MetadataClassExtractor.extractClass's secondary-constructor branch, the one previously-unpinned hazard REFACTOR-06's research found on the metadata track"
affects: [119-05, 119-06]

tech-stack:
  added: []
  patterns:
    - "Hand-built KmClass/KmConstructor fixtures for metadata-shape-only pins, avoiding a compiled fixture jar or a Gradle source-set change"

key-files:
  created: []
  modified:
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt

key-decisions:
  - "Pinned the secondary-constructor branch on unmodified production code -- it passed on the first run, so this is a true GREEN-first regression pin, not a TDD RED phase or a finding."
  - "Used a hand-built KmClass/ClassNode pair (no compiled fixture, no Gradle edit) per the plan's fixture-route guidance, matching OverrideBoxingMetadataExtractionTest's own precedent for pure metadata-shape logic."

requirements-completed: []

duration: 12min
completed: 2026-11-05
---

# Phase 119 Plan 04: Secondary-Constructor Extraction Pin Summary

**Hand-built-KmClass regression pin over `MetadataClassExtractor.extractClass`'s secondary-constructor branch, confirming it correctly fixes params (names, types, hasDefault) and the class-level `KSourceLocation` for every secondary constructor, and keeps them out of `primaryConstructorParams` -- GREEN on the first run against unmodified production code.**

## Performance

- **Duration:** 12 min
- **Started:** 2026-11-05T04:05:00Z (approx, worktree setup)
- **Completed:** 2026-11-05T04:17:00Z
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments
- Added a hand-built fixture builder `widgetWithSecondaryConstructors()` modeling `class Widget(val x: Int) { constructor(s: String, flag: Boolean = false) : this(0); constructor() : this(0) }` as a `KmClass` + ASM `ClassNode` pair, with no compiled fixture jar and no Gradle change.
- Added `` `secondary constructors extract their params and the class source location` ``, asserting both `decl.primaryConstructorParams` (only `x: Int`, confirming secondary constructors never leak into it) and `decl.secondaryConstructors` (both ctors' params, including `flag`'s `hasDefault = true`, and both ctors sharing the class's own `KSourceLocation("Widget.kt", 0)`).
- The new test passed on its first run against completely unmodified production code -- the branch was already correct, closing REFACTOR-06's one confirmed coverage gap before 119-05's planned extraction of this code.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the GREEN-first secondary-constructor pin over a hand-built KmClass** - `726fb655` (test)

**Plan metadata:** (this SUMMARY's own commit)

## Files Created/Modified
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt` - added the fixture builder and the new pin test (74 lines)

## Decisions Made
- Followed the plan's fixture route exactly: a hand-built `KmClass`/`KmConstructor`/`KmValueParameter` tree plus a minimal ASM `ClassNode` (name, sourceFile, superName, access), passed directly to `extractor.extractClass(KotlinClassFile(...), kmClass)`. No classfile round-trip, no shared-fixture edit, no module-local source set.
- No fixture completion was needed: the hand-built `ClassNode`/`KmClass` had every field `extractClass` reads in the constructor section (and its own `locationOf`/`outerTypeRefOf` helpers never touched here, since `ownerInternalName` stays null) on the very first run.

## Deviations from Plan

None - plan executed exactly as written. The test passed on its first run (a true GREEN-first pin, not a finding to report); no production or Gradle change was needed, matching the plan's objective.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Verification Evidence

- Targeted run (`:kettle-metadata-frontend:test --tests "*MetadataClassExtractionTest*" --rerun`, in a detached worktree): `BUILD SUCCESSFUL`, all 8 testcases in `MetadataClassExtractionTest` passed including the new one, `grep -cF` on the testcase name in the JUnit XML printed `1`, no `<failure` child.
- Full-module run (`:kettle-metadata-frontend:test --rerun --continue`, same worktree): `BUILD SUCCESSFUL`, aggregated JUnit XML totals across the module: 152 tests, 0 failures, 0 errors, 0 skipped -- exactly 151 (118-03-SUMMARY's own measured baseline) + 1 new pin.
- Scope guard: `git show --stat HEAD` on the task commit lists only `MetadataClassExtractionTest.kt`; `git diff --stat HEAD -- '*/src/main/*' '*.gradle.kts'` in the worktree printed nothing.
- `grep -cF 'isSecondary = true' MetadataClassExtractionTest.kt` -> `2`; `grep -cF 'hasDefault = true' MetadataClassExtractionTest.kt` -> `1`.
- Detached worktree removed with `git worktree remove --force` (the worktree itself carried the uncommitted copy of the already-edited-in-main-tree test file, nothing else); `git worktree list` afterward showed only the main tree plus the two sibling in-flight agents' worktrees (119-01, 119-03), confirming this plan's own worktree is gone.

## Next Phase Readiness
- REFACTOR-06's secondary-constructor coverage gap is now pinned GREEN; 119-05 can extract `extractClass`'s secondary-constructor block with this pin as its regression guard.
- Per this plan's own protocol, REFACTOR-06 stays Pending in REQUIREMENTS.md -- only 119-06 (the closing plan) ticks it. STATE.md and ROADMAP.md are deliberately left untouched by this plan, matching this phase's established pattern (117-04/118-03) of deferring that bookkeeping to the orchestrator.

---
*Phase: 119-front-end-extractor-pickler-decomposition*
*Completed: 2026-11-05*

## Self-Check: PASSED
- FOUND: kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt
- FOUND: .planning/phases/119-front-end-extractor-pickler-decomposition/119-04-SUMMARY.md
- FOUND commit: 726fb655
