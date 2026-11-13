---
phase: 119-front-end-extractor-pickler-decomposition
plan: 02
subsystem: testing
tags: [kotlin, tasty-pickler, refactor, kettle-tasty-emitter]

# Dependency graph
requires:
  - phase: 119-front-end-extractor-pickler-decomposition
    provides: "119-01's 2 GREEN-first golden-byte pins over the standalone and mixed nested-object branches"
provides:
  - "Scala3TreePickler.moduleClass's paired and standalone nested-object blocks unified into one
    private helper, nestedObjectMembers(obj), with zero behavior change"
  - "The [plain(moduleValue(..)), moduleClass(..)] pair built in exactly one place, a local
    companionMembers(nestedObj, owner) function inside the helper"
affects: [119-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Order-preserving partition unification: return `paired + standalone` from one helper rather than
      merging into a single loop, so append order survives even when the caller's own collection order
      differs (verified by 119-01's deliberately-reordered mixed-nested-object pin)."

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt

key-decisions:
  - "Open Question 1 resolved as the single full-list helper: nestedObjectMembers(obj) returns the
    complete nested member list (paired triples, then standalone pairs); moduleClass calls it once at
    its original call-order position, replacing two separate addAll calls with one addAll(nested)."
  - "Deliberate deviation from research's recommended shape: the paired slice keeps passing cls.owner
    (not a freshly computed Scala3TypeRef(obj.packageName, obj.simpleName)) because Scala3ClassDef.owner
    is nullable and the pickler accepts hand-built model trees the mapper never produced; re-sourcing
    the paired owner would be a behavior change for such inputs, so only the pair-construction and
    partition logic were unified, not the owner computation itself."

patterns-established: []

requirements-completed: []

# Metrics
duration: ~25min
completed: 2026-11-05
---

# Phase 119 Plan 02: Unify Pickler's Nested-Object Member Construction Summary

**Collapsed `Scala3TreePickler.moduleClass`'s two inline paired/standalone nested-object blocks into one private `nestedObjectMembers(obj)` helper with a single local `companionMembers` pair-builder, proven byte-identical by the full 731-test `kettle-tasty-emitter` suite including both of 119-01's golden-byte pins.**

## Performance

- **Duration:** ~25 min
- **Completed:** 2026-11-05
- **Tasks:** 2
- **Files modified:** 1

## Accomplishments
- Extracted `private fun nestedObjectMembers(obj: Scala3ObjectDef): List<Picked>`, called once from
  `moduleClass` at the same pickling-order position (`val nested = nestedObjectMembers(obj)`, before
  `varargTargetNames`), replacing the old two-block inline computation and the two separate `addAll`
  calls in the `buildList` with a single `addAll(nested)`.
- Moved the pair-construction `[plain(moduleValue(x, owner = o)), moduleClass(x, owner = o)]` into one
  local `fun companionMembers(nestedObj, owner)` inside the helper, called from both the paired slice
  (`owner = cls.owner`) and the standalone slice (`owner = standaloneOwner`).
- Preserved both ordering hazards named in the plan: member order (`paired + standaloneNested`, never a
  single merged loop over `nestedObjects`) and pickling-call order (the helper call sits at the exact
  original position relative to `varargTargetNames` and the enum/method/value/alias `buildList`).
- Moved both large explanatory comment blocks verbatim into the helper, confirmed with
  `verify_verbatim_move.py` against the pre-plan ref (`hits=1` for both markers).
- Confirmed zero behavior change: targeted `Scala3TreePicklerTest` run (67 tests, 0 failures, both 119-01
  pins present with no `<failure>`) and the full module suite (731 tests, 0 failures, 0 errors — exactly
  the post-119-01 count) both green in a disposable detached worktree, with no test file touched.

## Task Commits

1. **Task 1: Extract nestedObjectMembers with order-preserving partition and compile** - `24421f06` (refactor)
2. **Task 2: Full kettle-tasty-emitter gate, including the 119-01 golden pins** - no commit (verification only; evidence under the session scratchpad, summarized here)

**Plan metadata:** no separate metadata commit — plan protocol explicitly forbids editing STATE.md,
ROADMAP.md, or REQUIREMENTS.md from this plan; those are deferred to the orchestrator.

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — added
  `nestedObjectMembers`/`companionMembers`, removed the two inline blocks from `moduleClass` and
  collapsed the two `addAll` calls into one (38 insertions, 34 deletions)

## Decisions Made
- Single full-list helper shape (Open Question 1), per the plan's own resolution: one
  `nestedObjectMembers(obj): List<Picked>` returning `paired + standaloneNested`, called once.
- Kept the owner-source split (`cls.owner` for paired, `standaloneOwner` for standalone) rather than
  research's suggested single `Scala3TypeRef(obj.packageName, obj.simpleName)` computation for both, to
  avoid a behavior change for hand-built model trees whose `cls.owner` doesn't follow the mapper's own
  invariant.

## Deviations from Plan

None - plan executed exactly as written. The extraction compiled and passed on the first attempt; no
fix-and-rerun cycle was needed.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Verification Evidence

- Compile gate (detached worktree, `./gradlew :kettle-tasty-emitter:compileKotlin --rerun` before the
  edit, then `:compileKotlin :compileTestKotlin --rerun` after): both `BUILD SUCCESSFUL`; `w: ...
  Scala3TreePickler.kt` warning count was `0` before and `0` after (unchanged).
- `verify_verbatim_move.py` against `PLAN_START` (`541cb178`) for both comment-block markers: `hits=1`
  each.
- Grep-based shape checks on the committed file: one `nestedObjectMembers` declaration, one
  `val nested = nestedObjectMembers(obj)` call, two `nestedObjectMembers(` occurrences total (decl +
  call), two `plain(moduleValue(` occurrences (`pickleObject`'s own line plus `companionMembers`), zero
  `addAll(standaloneNested)`, one `return paired + standaloneNested`, one
  `companionMembers(it, owner = cls.owner)`, one `companionMembers(it, owner = standaloneOwner)`, one
  `addAll(nested)`.
- Pickling-order check: `val nested = nestedObjectMembers(obj)` is on line 808, strictly before
  `val varargTargetNames = VarargOverloadDisambiguation.targetNames(obj.methods)` on line 811.
- `git show --stat 24421f06` lists only `Scala3TreePickler.kt`; `git diff --name-only 541cb178 24421f06 --
  .../classfile .../asm` is empty — the scope-boundary directories were never touched.
- Targeted run (`:kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*" --rerun`, detached
  worktree): `BUILD SUCCESSFUL in 28s`; XML `tests="67" skipped="0" failures="0" errors="0"`; both 119-01
  pin testcases (`a standalone nested object pickles VALDEF and TYPEDEF into the enclosing module-class
  TEMPLATE`, `paired nested members precede standalone nested objects in the module-class TEMPLATE`)
  present with `0` `<failure` elements.
- Full-module run (`:kettle-tasty-emitter:test --rerun --continue`, same worktree, backgrounded):
  `BUILD SUCCESSFUL in 2m 20s`; aggregated JUnit XML totals across all classes in
  `build/test-results/test/*.xml`: `tests=731, skipped=0, failures=0, errors=0` — exactly the post-119-01
  baseline (per 119-01-SUMMARY), unchanged.
- `git diff --stat 541cb178 24421f06 -- '*/src/test/*'` — empty; no test file was edited to make the
  suite pass.
- `git worktree list` after cleanup shows no `$SCRATCH/wt` entry for this plan (force-removed after the
  full-module run, since Gradle's own build output under the worktree left it dirty).

## Next Phase Readiness

- Plan 119-06 (phase close) can now tick REFACTOR-04, since `nestedObjectMembers` is the sole source of
  `moduleClass`'s nested members, called exactly once, with the pair-construction unified into
  `companionMembers`. REFACTOR-04 itself stays Pending per this plan's own success criteria — not ticked
  here.
- STATE.md, ROADMAP.md and REQUIREMENTS.md were deliberately left untouched by this plan, per its own
  protocol — the orchestrator updates them after this plan (and its wave siblings, including the
  concurrently-running 119-05) complete.
- Plan 119-05 ran in parallel against `kettle-metadata-frontend/.../MetadataClassExtractor.kt`, a
  disjoint file; its commit (`c4ac704d`) landed on top of this plan's commit with no conflict, confirmed
  by `git status --short` returning clean after both plans' work.

---
*Phase: 119-front-end-extractor-pickler-decomposition*
*Completed: 2026-11-05*

## Self-Check: PASSED
