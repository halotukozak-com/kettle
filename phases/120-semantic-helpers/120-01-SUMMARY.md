---
phase: 120-semantic-helpers
plan: 01
subsystem: testing
tags: [kotlin, scala3, jvm-erasure, red-first, junit5]

# Dependency graph
requires: []
provides:
  - "A committed RED JUnit test in JvmErasureTest.kt that proves JvmErasure.descriptorOf mis-erases a non-scala type named Array to a JVM array descriptor"
affects: [120-02]

# Tech tracking
tech-stack:
  added: []
  patterns: ["RED-first feature-work test pinned ahead of its fix, per kettle-test-authoring's 'Feature work: RED-first, contract assertions'"]

key-files:
  created: []
  modified:
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt

key-decisions:
  - "Added exactly one new @Test plus an updated class KDoc; no other test code touched, confirming the existing 3 tests stay byte-identical"
  - "Ran all Gradle verification in a disposable detached worktree (/tmp/kettle-worktrees/120-01) to avoid colliding with plan 120-03's concurrent build in the same shared tree, per kettle-gradle-build-hygiene's parallel-builds guidance"

patterns-established:
  - "RED-first test proving a latent descriptorOf gap before its fix lands, ready for 120-02 to flip GREEN with zero test edits"

requirements-completed: []  # HELPER-01 is ticked only by the closing plan 120-04, per this plan's own protocol

# Metrics
duration: 10min
completed: 2026-11-05
---

# Phase 120 Plan 01: RED-first test for Array-named-type erasure gap Summary

**Added one failing JUnit test proving `JvmErasure.descriptorOf` mis-erases `com.example.Array[Int]` to the JVM array descriptor `[I` instead of `Lcom/example/Array;`, because its `Array` check only tests the simple name and never the package.**

## Performance

- **Duration:** ~10 min
- **Started:** 2026-11-05 (session start)
- **Completed:** 2026-11-05T05:56:46Z
- **Tasks:** 1 completed
- **Files modified:** 1

## Accomplishments
- Baselined `:kettle-model:test` on unmodified code: BUILD SUCCESSFUL, 137 tests, 0 failures/errors/skips (BASE_MODEL).
- Added `a type named Array outside package scala erases to its own class descriptor` to `JvmErasureTest`, asserting `descriptorOf(Scala3TypeRef(Name("com.example"), Name("Array"), typeArguments = [Scala3TypeRef.INT]), emptyMap(), emptyMap()) == Name("Lcom/example/Array;")`.
- Confirmed RED for the right reason: targeted run on `JvmErasureTest` alone reports `tests="4" failures="1"`, with the 3 pre-existing tests PASSED and only the new test FAILED. The JUnit XML's `<failure message=...>` reads `expected: <Lcom/example/Array;> but was: <[I>` — the exact wrong value research predicted, not a compile error or an `init` require throwing.
- Confirmed the full-module blast radius: `:kettle-model:test --continue` totals 138 tests (BASE_MODEL.tests + 1) with exactly 1 failure — the new test, and nothing else regressed.
- Confirmed zero production-file changes: `git diff --stat HEAD~1 HEAD -- '*/src/main/*'` is empty.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the RED test for a non-scala type named Array and confirm it fails on unmodified code for the right reason** - `7cda866a` (test)

**Plan metadata:** not applicable — per this plan's own `<protocol>`, 120-01 is a non-closing plan and makes no separate metadata commit; STATE.md/ROADMAP.md/REQUIREMENTS.md are intentionally left untouched (see below).

## Files Created/Modified
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt` - added the new RED test method and updated the class KDoc to describe both pinned behaviors (hostAliases precedence and the Array-package check); no other test code changed.

## Decisions Made
- Used the bracket collection literal `[Scala3TypeRef.INT]` for `typeArguments`, matching the existing convention in `Scala3TreeTest.kt` in the same package (kettle-model compiles with `-Xcollection-literals`).
- Ran every Gradle verification step in a disposable detached worktree (`git worktree add --detach /tmp/kettle-worktrees/120-01 HEAD`, removed after use) rather than the shared main tree, because plan 120-03 was executing concurrently in the same tree per the orchestrator's wave-1 dispatch. The edit and commit themselves were made directly in the main tree (copied into the worktree only for test runs), and the final commit used an explicit pathspec naming only `JvmErasureTest.kt`.

## Deviations from Plan

None — plan executed exactly as written. The new test, KDoc replacement, baseline/RED/full-module verification sequence, and commit message all match the plan's `<action>` steps verbatim.

**Foreign dirty files disclosed, not touched:** `git status --short` at commit time showed 4 modified files and 1 untracked file under `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/` (AsmClassFacts.kt, ClasspathIndex.kt, MetadataClassExtractor.kt, MetadataTypeMapperImpl.kt, and new AsmAccessFlags.kt). These belong to plan 120-03's concurrent execution in the same shared working tree, per the plan's own concurrency note. They were never staged, stashed, or committed; the commit's `git diff --cached --stat` and `git show --stat HEAD` both list only `JvmErasureTest.kt`.

## Issues Encountered
None. The gap reproduced exactly as research described on the first RED run; no retries were needed.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness

- Plan 120-02 has a ready RED test (`JvmErasureTest`, 4th `@Test`) that should flip GREEN with zero test edits once `Scala3TypeRef.isScalaArray` is added and applied in `JvmErasure.descriptorOf`'s `else ->` branch.
- `kettle-model`'s test suite is EXPECTED to show exactly one failure (138 tests, 1 failure) until 120-02 lands. This is intentional RED-first state, not a regression to chase.
- Per this plan's own `<protocol>`, no STATE.md, ROADMAP.md, or REQUIREMENTS.md edits were made here. HELPER-01 stays unticked until the closing plan 120-04.

---
*Phase: 120-semantic-helpers*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt
- FOUND: .planning/phases/120-semantic-helpers/120-01-SUMMARY.md
- FOUND: commit 7cda866a (test commit)
- FOUND: commit e0258107 (summary commit)
- `grep -cF` for the new test's name returns 1
