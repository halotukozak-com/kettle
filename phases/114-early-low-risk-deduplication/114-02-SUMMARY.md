---
phase: 114-early-low-risk-deduplication
plan: 02
subsystem: refactor
tags: [kotlin, metadata-frontend, dedup, splitClassName]

requires:
  - phase: 114-early-low-risk-deduplication (plan 01)
    provides: "file ownership precedent only (both plans touch MetadataClassExtractor.kt, not shared content)"
provides:
  - "Single shared internal splitClassName(ClassName) in dev.kettle.metadata (ClassNames.kt)"
  - "Direct unit test (SplitClassNameTest) pinning both the dot-qualified type-reference shape and the bare declaration shape"
affects: [114-04]

tech-stack:
  added: []
  patterns:
    - "Shared internal top-level parsing helper in its own small cohesive file (ClassNames.kt), rather than folded into an existing file with a different cohesive concern (JvmSignatureFacts.kt)"
    - "A call site that needs a stricter/narrower output than the shared helper applies the narrowing transform locally (.substringAfterLast('.')) rather than parameterizing the shared function"

key-files:
  created:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClassNames.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/SplitClassNameTest.kt
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt

key-decisions:
  - "The seeding audit's 'behavior-identical' claim for the two splitClassName bodies was wrong; the merge preserves BOTH outputs exactly (dot-qualified for type references, bare last-segment for a declaration's own simpleName) rather than collapsing them"
  - "The shared function's body is MetadataTypeMapperImpl's former private splitClassName (the more general, dot-qualified shape), moved verbatim into a new internal top-level function"
  - "MetadataClassExtractor's single call site now applies .substringAfterLast('.') on the shared function's result to reproduce its prior bare output, instead of the shared function taking a mode flag"
  - "New file ClassNames.kt (not JvmSignatureFacts.kt) keeps class-name parsing separate from JvmSignatureFacts.kt's distinct KmFunction/KmProperty JVM-signature-accessor concern"

requirements-completed: []

duration: ~15min
completed: 2026-11-04
---

# Phase 114 Plan 02: Merge duplicate splitClassName Summary

**Merged the two private `splitClassName` functions in `kettle-metadata-frontend` into one `internal` function in a new `ClassNames.kt`, preserving both the dot-qualified type-reference shape and the bare declaration shape exactly, pinned by a new direct unit test.**

## Performance

- **Duration:** ~15 min
- **Tasks:** 2 completed
- **Files modified:** 4 (2 created, 2 modified)

## Accomplishments
- Added `SplitClassNameTest` (6 test methods) directly pinning both output shapes and the blank-rejection behavior, written RED-first against the not-yet-existing top-level `splitClassName`.
- Added `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClassNames.kt` with a single `internal data class SplitClassName` + `internal fun splitClassName(name: ClassName): SplitClassName`, body copied verbatim from `MetadataTypeMapperImpl`'s former private version (the dot-qualified shape).
- Routed both `MetadataTypeMapperImpl.kt` call sites (unchanged, now resolving to the shared top-level function in the same package) and `MetadataClassExtractor.kt`'s single call site (now applying `.substringAfterLast('.')` locally to recover its prior bare-name behavior) through the shared function.
- Deleted both private `SplitClassName`/`splitClassName` copies and their KDoc blocks from `MetadataTypeMapperImpl.kt` and `MetadataClassExtractor.kt`; removed the now-unused `dev.kettle.util.replace`/`dev.kettle.util.substring` imports from `MetadataTypeMapperImpl.kt`.
- Confirmed zero behavior change: `:kettle-metadata-frontend:test --rerun` is `BUILD SUCCESSFUL` on HEAD (151 test cases) and on `PHASE_BASE` (145 test cases); per-testcase status lists are identical except for the 6 new `SplitClassNameTest` cases present only at HEAD, all PASS.

## Task Commits

1. **Task 1: Pin both split shapes in a test, then add the single shared splitClassName** - TDD, two commits:
   - `6653437c` test(114-02): pin type-reference and declaration splitClassName shapes
   - `90118003` feat(114-02): add single shared splitClassName
2. **Task 2: Route both call sites through the shared function and delete both private copies** - `a4b74226` refactor(114-02): merge splitClassName into one shared function

_No plan-metadata commit yet - this SUMMARY.md and STATE.md updates are committed separately below._

## Files Created/Modified
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClassNames.kt` - the single shared `internal fun splitClassName(ClassName): SplitClassName`
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/SplitClassNameTest.kt` - direct unit test pinning both output shapes
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - call site now destructures `qualifiedSimpleName` and applies `.substringAfterLast('.')`; private copy and its KDoc removed
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt` - private copy and its KDoc removed; unused `replace`/`substring` imports removed; both call sites otherwise textually unchanged

## Decisions Made
- See `key-decisions` in frontmatter. In short: the plan's own correction of the seeding audit was followed exactly — the two output shapes were NOT collapsed, and the narrowing (`.substringAfterLast('.')`) was pushed to the one call site that needs it rather than added as a parameter on the shared function.

## Deviations from Plan

None - plan executed exactly as written. The plan's own interfaces section (file contents, line numbers, import lines) matched the actual code read at execution time with no drift.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- DEDUP-02's code change is complete and verified behavior-neutral in a before/after detached-worktree comparison.
- Per this project's "Requirement ticks" convention for a multi-plan phase, `REQUIREMENTS.md`'s `DEDUP-02` row is deliberately left Pending here; plan 114-04 (the closing gate) ticks it after the full-phase cross-module gate run.
- Remaining Phase 114 plans: 114-04 (closing gate, reconciles `DEDUP-01`/`DEDUP-02`/`DEDUP-05` requirement checkboxes after a full-phase before/after re-run).

---
*Phase: 114-early-low-risk-deduplication*
*Completed: 2026-11-04*

## Self-Check: PASSED

All created files found on disk; all three task commit hashes (`6653437c`, `90118003`, `a4b74226`) found in git log.
