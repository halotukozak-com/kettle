---
phase: 03-universal-coverage
plan: 01
subsystem: codegen
tags: [kotlin-interop, heuristics, boxing, compile-test, code-generation]

# Dependency graph
requires:
  - phase: 02-validation-architecture
    provides: CompileTestHarness that removes failing defs, GeneratorMain with skip report
provides:
  - Zero compile-test failures across all 4 jars (kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io)
  - Recursive primitive boxing detection for nested generic containers
  - Stale compile-failures.txt cleanup when zero failures remain
  - Empty extension block removal after def elimination
  - Safe collectDefs recursion that stops at anonymous class boundaries
affects: [03-universal-coverage/03-02]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "needsBoxing uses hasJavaContainerPrimitiveBoxing for recursive nested-primitive detection"
    - "GeneratorMain cleans up stale compile-failures.txt on zero-failure runs"
    - "collectDefs stops at Term.NewAnonymous to avoid breaking lambda adapter bodies"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/main/scala/kotlininterop/CompileTestHarness.scala

key-decisions:
  - "needsBoxing extended with hasJavaContainerPrimitiveBoxing: catches primitives nested 2+ levels deep in generic containers (e.g. Iterable<IndexedValue<Char>>)"
  - "GeneratorMain deletes stale compile-failures.txt on zero-failure run to avoid confusing users with old data"
  - "Rounds 2 and 3 are no-ops: single Round 1 fix eliminated all compile-test failures"

patterns-established:
  - "Use hasJavaContainerPrimitiveBoxing (recursive) instead of shallow arg-check for needsBoxing decisions"

requirements-completed: [COV-01, COV-02, COV-03, COV-04]

# Metrics
duration: 5min
completed: 2026-04-10
---

# Phase 03 Plan 01: Universal Coverage - Heuristic Fixes Summary

**Recursive nested-boxing detection eliminates all compile-test failures across all 4 Kotlin jars, bringing generated method count to 1323 with zero compilation errors**

## Performance

- **Duration:** 5 min
- **Started:** 2026-04-10T07:40:10Z
- **Completed:** 2026-04-10T07:46:04Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments
- Extended `needsBoxing` check in `buildMethodDef` to use `hasJavaContainerPrimitiveBoxing` for recursive detection of primitives nested in generic containers — fixes `withIndex()` on `CharSequence` which returns `Iterable<IndexedValue<Char>>` (2 levels deep)
- `GeneratorMain` now removes stale `compile-failures.txt` when zero failures remain, preventing user confusion from outdated failure data
- `CompileTestHarness.removeEmptyExtensionBlocks` strips empty `extension { }` blocks left behind after def removal
- `CompileTestHarness.collectDefs` stops recursion at `Term.NewAnonymous` boundaries so inner lambda `invoke` methods are never independently removed
- Zero compile-test failures after Round 1 (baseline: 1 failure); Rounds 2 and 3 were no-ops

## Task Commits

Each task was committed atomically:

1. **Task 1: Baseline run and Round 1 heuristic fixes** - `c8d8c80` (feat)
2. **Task 2: Rounds 2-3 and convergence** - `f3a4f6e` (feat)

**Plan metadata:** (docs commit follows)

## Files Created/Modified
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` - Extended `needsBoxing` with recursive `hasJavaContainerPrimitiveBoxing` check
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` - Delete stale `compile-failures.txt` on zero-failure runs
- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` - `removeEmptyExtensionBlocks` + safe `collectDefs` recursion

## Decisions Made
- Extended `needsBoxing` to use `hasJavaContainerPrimitiveBoxing` (already existed) rather than writing a new recursive helper — DRY, leverages battle-tested logic
- Accepted that `toScalaTypeBoxed` correctly handles the boxing when `needsBoxing` triggers — no change to TypeMapper needed
- Rounds 2 and 3 confirmed no-op — single Round 1 fix was sufficient to eliminate all failures

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed stale compile-failures.txt persisting after zero-failure runs**
- **Found during:** Task 1 (baseline analysis)
- **Issue:** GeneratorMain only writes compile-failures.txt when failures exist, never deletes old file — users see stale failure data from previous runs
- **Fix:** Added `else if failuresFile.exists() then failuresFile.delete()` branch to remove stale file
- **Files modified:** plugin/src/main/scala/kotlininterop/GeneratorMain.scala
- **Verification:** `compile-failures.txt` absent after zero-failure run
- **Committed in:** c8d8c80 (Task 1 commit)

**2. [Rule 2 - Pre-existing] CommitTestHarness improvements committed from working tree**
- **Found during:** Task 2 (git status review)
- **Issue:** `CompileTestHarness.scala` had uncommitted improvements: `removeEmptyExtensionBlocks` and safe `collectDefs` recursion
- **Fix:** Committed pre-existing working tree changes as part of Task 2
- **Files modified:** plugin/src/main/scala/kotlininterop/CompileTestHarness.scala
- **Committed in:** f3a4f6e (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (1 bug, 1 pre-existing uncommitted work)
**Impact on plan:** Both fixes essential for correctness and housekeeping. No scope creep.

## Issues Encountered
- Baseline compile-failures.txt appeared to show many failures (old cached version) but fresh run showed only 1 failure — the shallow `needsBoxing` check for `Iterable<IndexedValue<Char>>` was the only real issue

## Next Phase Readiness
- All 4 jars compile cleanly: COV-01 through COV-04 met
- 1323 generated methods (up from 1322 baseline); `withIndex` on `CharSequence` recovered
- 193 methods still heuristic-skipped (UnboundTypeParam: 98, InternalOrUnsupported: 58, ComparatorParam: 15, DeprecatedOverload: 8, NothingType: 5, BoxingMismatch: 4, ObjectMethod: 3, NullableReceiver: 2) — these are expected/acceptable

## Self-Check: PASSED

- CodeGenerator.scala: FOUND
- GeneratorMain.scala: FOUND
- CompileTestHarness.scala: FOUND
- 03-01-SUMMARY.md: FOUND
- Commit c8d8c80: FOUND
- Commit f3a4f6e: FOUND
- sbt example/compile: [success]

---
*Phase: 03-universal-coverage*
*Completed: 2026-04-10*
