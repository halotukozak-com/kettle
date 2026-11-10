---
phase: 120-semantic-helpers
plan: 03
subsystem: metadata-frontend
tags: [asm, bytecode, access-flags, kotlin, refactor, zero-behavior-change]

# Dependency graph
requires:
  - phase: 119
    provides: "REFACTOR-04 front-end extractor decomposition (MetadataClassExtractor.kt's current shape)"
provides:
  - "AsmAccessFlags.kt: 5 named internal ASM access-flag predicates (MethodNode.isStatic, MethodNode.isInstanceVisible, InnerClassNode.isStatic, ClassNode.isInterfaceFlag, ClassNode.isAnnotationClass)"
  - "All 7 raw `access and Opcodes.ACC_*` bit-tests in kettle-metadata-frontend/src/main replaced by named predicates"
affects: [kettle-metadata-frontend]

# Tech tracking
tech-stack:
  added: []
  patterns: ["Named Boolean extension-property predicates over raw ASM access-flag bit masks, module-scoped `internal` visibility, one dedicated file per concern rather than attaching to an existing call-site file"]

key-files:
  created:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmAccessFlags.kt
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClasspathIndex.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/InheritedPropertyNames.kt

key-decisions:
  - "Premise correction confirmed from plan: 4 HELPER-02 predicates (not ROADMAP SC3's stated 3), because AsmClassFacts.nestingOf tests ACC_STATIC on an InnerClassNode, not a MethodNode or ClassNode, and ASM's InnerClassNode is not a MethodNode -- InnerClassNode.isStatic shares its name with MethodNode.isStatic on a different receiver without colliding. 5 declarations total (4 HELPER-02 + 1 HELPER-03 compound) cover 7 call sites (6 HELPER-02 + 1 HELPER-03)."
  - "New dedicated file AsmAccessFlags.kt rather than adding predicates to AsmClassFacts.kt, since AsmClassFacts.kt is itself one of the rewired call sites."
  - "isAnnotationClass stays a single-bit ACC_ANNOTATION test (not a compound interface+annotation test); the MetadataTypeMapperImpl.kt call site keeps composing it with resolved.isInterface itself."
  - "isInterfaceFlag, not isInterface, chosen so it does not read as the semantically different ResolvedClassifier.isInterface property it backs."
  - "No new test added: the existing suite (AsmFactTest, StaticOnlyObjectExtractionTest, ClasspathIndexTest, MetadataTypeMappingTest, PropertyOverrideExtractionTest) already exercises every rewritten site; each rewrite is a provable boolean identity."

requirements-completed: [HELPER-02, HELPER-03]

# Metrics
duration: 5min
completed: 2026-11-05
---

# Phase 120 Plan 03: Named ASM Access-Flag Predicates Summary

**New `AsmAccessFlags.kt` with 5 named internal predicates (MethodNode.isStatic/isInstanceVisible, InnerClassNode.isStatic, ClassNode.isInterfaceFlag/isAnnotationClass) replacing all 7 raw `access and Opcodes.ACC_*` bit-tests across kettle-metadata-frontend, with zero behavior change.**

## Performance

- **Duration:** 5 min (06:56:46 to 06:58:26 UTC+1, commit timestamps)
- **Started:** 2026-11-05T05:56:00Z (approx, before first gate)
- **Completed:** 2026-11-05T05:58:26Z
- **Tasks:** 2
- **Files modified:** 6 (1 created, 5 modified)

## Accomplishments
- Created `AsmAccessFlags.kt` declaring exactly 5 `internal` named access-flag predicates on third-party ASM tree types (`MethodNode`, `InnerClassNode`, `ClassNode`).
- Rewired all 6 HELPER-02 raw bit-tests (3 in `MetadataClassExtractor.kt`, 1 in `AsmClassFacts.kt`, 1 in `ClasspathIndex.kt`, 1 in `MetadataTypeMapperImpl.kt`) to read through named predicates, and removed the now-unused `import org.objectweb.asm.Opcodes` from each of those 4 files.
- Added the HELPER-03 compound predicate `MethodNode.isInstanceVisible` and rewired `InheritedPropertyNames.kt`'s one raw `(ACC_STATIC or ACC_PRIVATE)` mask test to use it, removing its now-unused `Opcodes` import.
- Confirmed, via a whole-module grep, that `Opcodes.ACC_` and `access and` now appear in `kettle-metadata-frontend/src/main` only inside `AsmAccessFlags.kt` (5 lines each).
- Ran `kettle-metadata-frontend`'s full test suite before and after the full rewrite in a detached worktree (isolated from the concurrently-running 120-01 plan sharing the same main tree): both measured 152 tests / 0 failures / 0 errors / 0 skipped -- count-identical, confirming zero behavior change.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create AsmAccessFlags.kt with the 4 HELPER-02 predicates and rewire the 6 HELPER-02 sites** - `a258f6be` (refactor)
2. **Task 2: Add the HELPER-03 compound predicate MethodNode.isInstanceVisible, rewire InheritedPropertyNames, and gate the full module** - `6584a06a` (refactor)

_No plan-metadata commit from this plan: per this plan's own `<protocol>` section, STATE.md/ROADMAP.md/REQUIREMENTS.md are explicitly not touched here -- that is deferred to the phase's closing plan (120-04), matching the 117-04/118-03/119-06 precedent._

## Files Created/Modified
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmAccessFlags.kt` - new file, 5 named `internal` ASM access-flag predicates
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - `hasRealDispatchableTwin`/`hasStaticOnlyGetter` now read `!method.isStatic` / `it.isStatic` / `!it.isStatic`; dropped unused `Opcodes` import
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt` - `nestingOf` now passes `entry.isStatic` (an `InnerClassNode` predicate) to `Nesting`; dropped unused `Opcodes` import
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClasspathIndex.kt` - `JavaOrMetadataless.isInterface` getter now reads `classFile.node.isInterfaceFlag`; dropped unused `Opcodes` import
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt` - `classifierRef`'s annotation check now reads `!resolved.classFile.node.isAnnotationClass`; dropped unused `Opcodes` import
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/InheritedPropertyNames.kt` - no-arg instance-method filter now reads `it.isInstanceVisible`; dropped unused `Opcodes` import

## Decisions Made
- See `key-decisions` in frontmatter: premise correction (4, not 3, HELPER-02 predicates; 5 total declarations for 7 sites), dedicated new file, single-bit `isAnnotationClass`, `isInterfaceFlag` naming to avoid colliding in meaning with the pre-existing `ResolvedClassifier.isInterface`, and no new test (existing suite already proves every rewrite is a boolean identity).

## Deviations from Plan

None - plan executed exactly as written. The plan's own premise-correction note (4 vs. ROADMAP's stated 3 HELPER-02 predicates) was itself part of the plan text and was followed, not discovered as a deviation during execution.

One mechanical correction during the commit step, not a plan deviation: the Task 1 commit command as written committed a never-yet-tracked new file via pathspec, which `git commit -- <path>` rejects for untracked paths ("did not match any file(s) known to git"); `git add` on that single new file (and only that file) before the pathspec commit resolved it. No other files were staged or touched.

## Issues Encountered
Plan 120-01 was executing concurrently in the same shared working tree (kettle-model test sources only, a disjoint module). Its own commit landed between this plan's edit and commit steps with no file-level conflict; verified via `git status --short` before and after that only this plan's 5 files_modified-scoped paths were staged for each commit, and 120-01's own untracked `120-01-SUMMARY.md` was left untouched. All Gradle test runs for this plan were executed in a dedicated detached worktree (`git worktree add --detach`, removed at the end) rather than the shared main tree, per the plan's concurrency note and `kettle-gradle-build-hygiene`'s parallel-builds isolation guidance -- edited files were rsynced from the main tree into the worktree before each run since a worktree checkout does not see another tree's uncommitted changes.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- HELPER-02 and HELPER-03 fully delivered; `kettle-metadata-frontend/src/main` now has zero raw ASM access-flag bit-tests outside `AsmAccessFlags.kt`.
- Ready for 120-04 (the phase's closing plan), which per this plan's own protocol is the one that edits STATE.md, ROADMAP.md and REQUIREMENTS.md and ticks HELPER-02/HELPER-03 complete.
- No blockers.

---
*Phase: 120-semantic-helpers*
*Completed: 2026-11-05*

## Self-Check: PASSED

All 6 key files (1 created, 5 modified) confirmed present on disk, plus this SUMMARY.md. Both task commits (`a258f6be`, `6584a06a`) confirmed present in `git log`.
