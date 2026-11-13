---
phase: 16-generic-constructor-type-inference-f-bounds
plan: 01
subsystem: testing
tags: [tasty-pickler, scala3, generics, f-bounds, ground-truth, prototype]

# Dependency graph
requires:
  - phase: 11-retroactive-formalization-row-27-spike
    provides: "11-ROW-27-VERDICT.md GO verdict + measured primaryConstructor -> Picked prototype spec"
  - phase: 15-complex-type-parameter-bounds
    provides: "ANDtype/upperBoundTree/upperBoundTreePicked intersection-bound machinery; classLevelTypeParam / constructorLevelTypeParam final post-Phase-15 state"
provides:
  - "FBoundGroundTruthTest.kt: pins the current Kettle-emit throw for a class-level f-bound + freezes real scalac's native class-level f-bound TYPEPARAM shape, both legs"
  - "16-PROTOTYPE-FINDINGS.md: re-confirms the 11-02 verdict against current source; resolves Open Question 1 (class-level f-bound sufficiency: no, with root cause) for 16-02/16-03 to branch on"
affects: [16-02-implementation, 16-03-implementation, 16-04-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Ground-truth/prototype-first plan carrying no requirement ID (11-01/12-01/13-01/14-01/15-01 precedent)"
    - "Throwaway prototype applied to src/main, measured, then git checkout -- reverted within the same task -- never committed, never branched"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/FBoundGroundTruthTest.kt
    - .planning/phases/16-generic-constructor-type-inference-f-bounds/16-PROTOTYPE-FINDINGS.md
  modified: []

key-decisions:
  - "class-level f-bound sufficiency: no -- not the symbol-sharing architectural concern 16-RESEARCH anticipated, but a narrower pre-existing tag-choice bug: classLevelTypeParam writes an applied class-level upper bound via APPLIEDtpt (162, tree-position), where real scalac's class-level TYPEBOUNDS slot expects APPLIEDtype (161, semantic-position) -- causing scala.MatchError: 162 on unpickle. Previously unreachable because primaryConstructor's requireNotNull(owner) always crashed the emit first. Escalated to 16-02/16-03 as a scope-expansion decision (fix now vs. refuse-with-diagnostic and defer, mirroring BOUNDS-01's precedent)."
  - "verdict still holds: yes -- the 11-02 GO verdict is re-confirmed a month later against current (post-Phase-15) source: the throwaway prototype turns all 3 GenericConstructorInferenceAcceptanceTest cases green, 0 golden-byte movement, Row27GroundTruthTest/TastyQueryReadBackTest/MirrorAcceptanceTest/full Arrow suite green, both showcases clean (fast leg)."
  - "The primaryConstructor fix (GENINFER-02) also resolves the class-level f-bound THROW (BOUNDS-02's throw half) as a side effect -- confirmed empirically (FBoundGroundTruthTest's throw-pin test inverts under the prototype, exactly as its own KDoc predicts) -- but does NOT make the class-level f-bound consumer-usable on its own, per the finding above."

patterns-established: []

requirements-completed: []  # NO requirement ID -- this is a ground-truth/prototype plan; GENINFER-02/BOUNDS-02 ticked only by 16-04

# Metrics
duration: ~110min (session interrupted once by a rate limit between Task 1's commit and Task 2's start; resumed cleanly from disk state, no rework)
completed: 2026-09-03
---

# Phase 16 Plan 01: Ground Truth & Row-27 Prototype Re-confirmation Summary

**Re-confirmed the row-27 GO verdict via a re-applied throwaway prototype (0 golden movement, all 3 GCIAT
cases green, both showcases clean) and found that BOUNDS-02's class-level f-bound needs a SEPARATE fix — a
pre-existing `APPLIEDtpt`-vs-`APPLIEDtype` tag mismatch in `classLevelTypeParam`, not the symbol-sharing
concern originally anticipated.**

## Performance

- **Duration:** ~110 min across two commits (`23a8e1c` at 17:43 UTC+2, `e5f7644` at 19:23 UTC+2); one
  rate-limit interruption between tasks, resumed cleanly from clean disk state (per the coordinator's
  resume note: Task 1 committed, working tree clean, no uncommitted prototype).
- **Started:** 2026-09-03T15:30:00Z (session start)
- **Completed:** 2026-09-03T17:23:09Z
- **Tasks:** 2 (both `type="auto"`, no checkpoints)
- **Files modified:** 2 created (both committed); 2 files temporarily edited and fully reverted
  (`Scala3TreePickler.kt`, `GenericConstructorInferenceAcceptanceTest.kt`); 1 throwaway test file created
  and deleted, never committed

## Accomplishments

- **Task 1 — `FBoundGroundTruthTest.kt`** (both legs green): pins that emitting
  `class Sorter<T : Comparable<T>>` through the CURRENT pickler throws `IllegalArgumentException` from
  `typeRef`'s `requireNotNull(owner)` (`Scala3TreePickler.kt:987`, message "...has no enclosing class to
  qualify it") — an uncaught crash, not a located refusal. Freezes real scalac's native class-level
  `TYPEPARAM` tag sequence (`NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS = [133, 163, 117, 64, 161, 117, 64, 116, 90,
  116, 64, 6, 22]`) and records that the inner `T` inside the `Comparable[T]` class-level bound is a
  `THIS`-chained by-name projection, NOT a `TYPEREFdirect`
  (`NATIVE_CLASS_FBOUND_INNER_T_IS_TYPEREFDIRECT = false`) — matching Kettle's own by-name `Sorter#T` form.
  Native shape executes: `new Sorter[Num](Num(9)).pick(Num(4)) == 5`.
- **Task 2 — `16-PROTOTYPE-FINDINGS.md`**: baseline re-confirmed both legs (Row27GroundTruthTest green,
  GCIAT's 2 PINNED cases still red-as-expected with the exact `Found: Circle, Required: Nothing & Box#T`
  error text captured); the verdict's 6-row `primaryConstructor` -> `Picked` prototype re-applied and
  measured on the fast leg (all 3 GCIAT cases flip green, 143/144 of `Scala3TreePicklerTest` +
  `*GroundTruthTest` green with the 1 expected exception being `FBoundGroundTruthTest`'s own throw-pin
  inverting as predicted, `TastyQueryReadBackTest` + `MirrorAcceptanceTest` + full Arrow suite green, both
  showcases rebuilt clean); Open Question 1 resolved (`class-level f-bound sufficiency: no`, with a precise,
  isolated root cause); prototype fully discarded (`git checkout --`, no branch, empty stash); full fast-leg
  `./gradlew build --continue` green after the revert.

## Task Commits

Each task was committed atomically:

1. **Task 1: `FBoundGroundTruthTest.kt`** - `23a8e1c` (test)
2. **Task 2: `16-PROTOTYPE-FINDINGS.md`** - `e5f7644` (docs)

_The prototype itself (Task 2 Step 2-5) was never committed — applied, measured, and reverted with
`git checkout --` within Task 2, per the plan's premise._

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/FBoundGroundTruthTest.kt` — MEASUREMENT ONLY, no
  requirement ID; pins the current class-level f-bound emit throw + freezes the native f-bound TYPEPARAM
  shape, both legs.
- `.planning/phases/16-generic-constructor-type-inference-f-bounds/16-PROTOTYPE-FINDINGS.md` — the
  re-confirmation + Open Question 1 findings note 16-02/16-03 branch on.

## Decisions Made

- **`class-level f-bound sufficiency: no`** — see key-decisions above; full root-cause analysis and the
  16-02/16-03 escalation ask are in `16-PROTOTYPE-FINDINGS.md` § "Open Question 1 resolved" and §
  "Consequences for 16-02 / 16-03 / 16-04".
- **`verdict still holds: yes`** — the 11-02 GO verdict needs no re-scoping; 16-02 proceeds by
  re-implementing the exact 6-row change from the verdict + 16-RESEARCH §2 (this session's own throwaway
  prototype is NOT a branch to resurrect — it was git-checked-out away, per plan).
- **`golden movement: 0`** — confirmed via the passing `Scala3TreePicklerTest` golden-byte tests themselves
  while the prototype was applied.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Captured the exact baseline scalac error text via a temporary forced-fail assertion**
- **Found during:** Task 2 Step 1 (baseline confirmation)
- **Issue:** Gradle's test task (`kettle-compiler-plugin`) has no `showStandardStreams` logging configured,
  so `compiled.output` embedded in a passing `assertFalse`'s message is never surfaced anywhere — the plan
  requires recording the "exact scalac error text" in the findings note.
- **Fix:** Temporarily added `assertTrue(false, "TEMP-16-01-CAPTURE:\n" + compiled.output)` to both PINNED
  GCIAT tests, ran once to capture the forced-failure message (which Gradle's `testLogging` DOES print), then
  immediately reverted via `git checkout --` before proceeding.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt`
  (temporarily; fully reverted, confirmed via `git status --porcelain` before continuing).
- **Verification:** `git status --porcelain` showed the file clean immediately after the revert; the file's
  content at plan end is byte-identical to its pre-plan committed state (confirmed again at Task 2 Step 5).
- **Committed in:** N/A — never committed, reverted within Task 2 before any commit.

---

**Total deviations:** 1 auto-fixed (1 blocking, measurement-capture tooling gap). **Impact:** None on the
plan's premise — the temporary edit was reverted before any commit, and `git status --porcelain` was
verified clean both immediately after the revert and again at Task 2 Step 5 / plan end.

## Issues Encountered

- **Session rate-limit interruption**: the executor was killed by a session rate limit after Task 1's commit
  (`23a8e1c`) and before starting Task 2. Disk state at interruption: Task 1 committed, working tree clean,
  no uncommitted prototype (confirmed by the coordinator's resume note and independently re-verified via
  `git status --porcelain` on resume). Resumed cleanly with zero rework — Task 2 was executed fully in the
  resumed session.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- **16-02 is ready to proceed** with the exact 6-row `primaryConstructor` -> `Picked` change (GENINFER-02 +
  BOUNDS-02's throw-fix half), re-implemented from `11-ROW-27-VERDICT.md` + `16-RESEARCH.md` §2 — NOT from
  this session's discarded prototype.
- **16-02/16-03 must decide, before or during implementation**, how to handle BOUNDS-02's class-level
  f-bound gap (`class-level f-bound sufficiency: no`): either add the narrower `classLevelTypeParam`
  applied-bound tag fix (`APPLIEDtype` 161 instead of `APPLIEDtpt`/`APPLIED_TYPE_TAG` 162), or refuse the
  class-level f-bound with a located diagnostic and defer, mirroring the BOUNDS-01 erasure-divergence
  precedent (`15-01`/`15-03`). Full analysis in `16-PROTOTYPE-FINDINGS.md`.
- **16-03's method-level f-bound work is unaffected** by this finding — it never touches
  `classLevelTypeParam`.
- No blockers. `FBoundGroundTruthTest.kt` and `16-PROTOTYPE-FINDINGS.md` are both committed and are the
  ground truth 16-02/16-03/16-04 build from.

---
*Phase: 16-generic-constructor-type-inference-f-bounds*
*Completed: 2026-09-03*

## Self-Check: PASSED

- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/FBoundGroundTruthTest.kt
- FOUND: .planning/phases/16-generic-constructor-type-inference-f-bounds/16-PROTOTYPE-FINDINGS.md
- FOUND: .planning/phases/16-generic-constructor-type-inference-f-bounds/16-01-SUMMARY.md
- FOUND commit: 23a8e1c
- FOUND commit: e5f7644
