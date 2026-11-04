---
phase: 115-functionmapping-kt-decomposition
plan: 03
subsystem: mapper
tags: [kotlin, value-class, kotlin-mapper, refactor, kettle-mapper]

# Dependency graph
requires: ["115-02"]
provides:
  - "buildPrimaryDefDef: a private helper running the name-collision refusal, the trailing suspend clause, the value-class member-bridge refusal, and the Scala3DefDef construction, in original order"
  - "synthesizeDefaultOverloads: a private helper building the trailing-suffix, non-trailing-subset and trailing-lambda default overloads, in original order, with the non-local return still physically inside toScala3"
affects: [115-04, 115-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A single ordinary (non-inline) ownership boundary per extraction: the ONE non-local `return` in toScala3's inlined nullable/context body stays physically inside toScala3 itself, with only the forwarders-building logic that runs when the short-circuit does NOT fire moved into the new ordinary helper -- the extraction point is chosen to sit strictly after the only branch with a non-local return"
    - "A local computed and consumed only within one extracted span (valueClassMemberBridge) is read back from the helper's OWN return value's equivalent field (primary.valueClassMemberBridge) at every downstream toScala3 call site, instead of being threaded out as a second return value or an extra output parameter -- the constructor line proves the two are the same value by construction"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt

key-decisions:
  - "buildPrimaryDefDef returns only Scala3DefDef (per the plan's own output-shape decision): the two toScala3 call sites that previously read the local `valueClassMemberBridge` (the operator-alias gate and the @JvmName-alias gate) now read `primary.valueClassMemberBridge` instead -- Scala3DefDef's own init block only validates this field, never rewrites it, so it is provably the same value the local held"
  - "synthesizeDefaultOverloads takes params/receiverParam/directBridgeParamIndices as plain parameters and reads them as bare identifiers inside its body (never primary.params/primary.directBridgeParamIndices/primary.receiverParam), exactly as the plan required"
  - "The short-circuit `if (signature.contextParams.isNotEmpty()) { return [primary] }` was left completely untouched in toScala3's own body -- confirmed by grep: it is still the only `return [primary]` in the file, and it sits between toScala3's own declaration and the first `}.orEmpty()` after it, i.e. inside toScala3's inlined body, not inside any extracted helper"

requirements-completed: []  # REFACTOR-01 spans all 5 plans of this phase; only 115-05 ticks it in REQUIREMENTS.md after the full gate.

# Metrics
duration: 35min
completed: 2026-11-04
---

# Phase 115 Plan 03: Extract buildPrimaryDefDef + synthesizeDefaultOverloads Summary

**Extracted group 5 (`buildPrimaryDefDef`, the most dependency-heavy group) and group 6 (`synthesizeDefaultOverloads`, the group containing the non-local-return hazard) out of `KFunctionDecl.toScala3`, keeping the context-parameter short-circuit `return [primary]` physically inside `toScala3`'s own inlined body -- zero behavior change (`kettle-mapper` 433/433 green, identical to 115-02's end state).**

## Performance

- **Duration:** 35 min
- **Started:** 2026-11-04 (approx, first tool call)
- **Completed:** 2026-11-04 (approx)
- **Tasks:** 2 completed
- **Files modified:** 1

## Accomplishments

- Extracted `buildPrimaryDefDef(fullName, jvmOwnerIsStatic, ownerIsValueClass, mappedTypeParams, signature, bridges)` (private, `context(mapper, _: BreakContext, _: KSourceLocation)`), holding the name-collision refusal, the trailing `using Continuation[T]` clause, the value-class member-bridge computation + refusal, and the `Scala3DefDef(...)` construction itself, in original order, returning only `Scala3DefDef`. Placed in call order directly after `refuseCompoundingShapes`.
- Because the local `valueClassMemberBridge` no longer escapes `toScala3` after this extraction, rewired `toScala3`'s own two downstream readers (the operator-alias gate, the `@JvmName`-alias gate) to read `primary.valueClassMemberBridge` instead -- per the plan's own stated output-shape decision, proven safe because `Scala3DefDef`'s `init` block only validates this field, never rewrites it.
- Extracted `synthesizeDefaultOverloads(primary, params, receiverParam, jvmOwnerIsStatic, directBridgeParamIndices)` (private, no context parameters), holding the trailing-suffix drops, the non-trailing-subset loop (including the local `forwarderDropping` helper), and the trailing-lambda overloads, in original order. Its own `if (receiverParam != null && !jvmOwnerIsStatic) return []` is the logical negation of the original guard clause (`if (receiverParam == null || jvmOwnerIsStatic) { ... }`) and is a deliberate LOCAL return of the helper's own empty-list result -- not a stand-in for the hazard return.
- Left `toScala3`'s own `if (signature.contextParams.isNotEmpty()) { return [primary] }` completely untouched, in position and wording, directly after the `val primary = buildPrimaryDefDef(...)` call -- this is still the ONE non-local return in the function, exiting `toScala3` itself (skipping `.orEmpty()`, alias synthesis, and collision resolution), exactly as before this phase started.
- `toScala3` now reads `signature.params`/`signature.receiverParam`/`bridges.directBridgeParamIndices` once, at the `synthesizeDefaultOverloads(...)` call site, instead of repeating them throughout the removed inline block.

## Task Commits

Each task was committed atomically:

1. **Task 1: Extract buildPrimaryDefDef** - `d11c59b0` (refactor)
2. **Task 2: Extract synthesizeDefaultOverloads, keeping the short-circuit return in toScala3** - `2e8bcf3f` (refactor)

**Plan metadata:** (this commit, `.planning/phases/115-functionmapping-kt-decomposition/115-03-SUMMARY.md` + hand-edited STATE.md/ROADMAP.md)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` - extracted `buildPrimaryDefDef` (group 5) and `synthesizeDefaultOverloads` (group 6); rewired `toScala3`'s two `valueClassMemberBridge` reads to `primary.valueClassMemberBridge`

## Decisions Made

- **`buildPrimaryDefDef` returns only `Scala3DefDef`, per the plan's own explicit output-shape decision.** The alternative (returning a pair, or an extra output parameter, to carry `valueClassMemberBridge` back out) was rejected in favor of reading `primary.valueClassMemberBridge` at the two downstream call sites -- the constructor assignment `valueClassMemberBridge = valueClassMemberBridge` inside the helper, combined with `Scala3DefDef`'s own non-rewriting `init` block, makes the field and the local provably equal.
- **`synthesizeDefaultOverloads`'s own early `return []` is a local, helper-scoped result, not a relocation of the hazard.** The plan's own NON-LOCAL-RETURN HAZARD section was followed exactly: only the forwarders-building logic that runs when the context-parameter short-circuit does NOT fire was moved; the short-circuit `if` and its `return [primary]` stayed physically inside `toScala3`.
- **No smart-cast workaround was needed** for `signature.receiverParam` inside the moved name-collision refusal, confirming 115-02's own prior finding under the same `signature.receiverParam != null && ... .name` pattern, now inside a different function body.

## Deviations from Plan

**One necessary, plan-anticipated adjustment; otherwise executed exactly as specified.**

### Auto-fixed Issues

**1. [Rule 3 - Blocking issue] `valueClassMemberBridge` no longer escaped `toScala3` after the `buildPrimaryDefDef` extraction, breaking the two downstream alias-gate reads.**
- **Found during:** Task 1, first compile attempt in the detached worktree (`Unresolved reference 'valueClassMemberBridge'` at the operator-alias gate and the `@JvmName`-alias gate).
- **Issue:** The local `valueClassMemberBridge` was computed inside the span moved into `buildPrimaryDefDef` but was also read twice further down in `toScala3`'s own body (the operator-alias gate's `!valueClassMemberBridge` and the `@JvmName`-alias gate's `!valueClassMemberBridge`), neither of which this plan's interface spec threaded as a helper input or output.
- **Fix:** Rewrote both reads to `primary.valueClassMemberBridge` -- exactly the fix the plan's own objective text pre-announced ("the alias helpers in 115-04 read it from `primary`... this is safe precisely because... the local and the field here hold the same value"). No new test, no behavior change: `primary.valueClassMemberBridge` is the same value the local held, by construction of the `Scala3DefDef` constructor call inside `buildPrimaryDefDef`.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` (2 lines, inside `toScala3`, not inside any helper).
- **Commit:** `d11c59b0`

### Disclosed environment deviation (not a plan deviation, same as 115-01/115-02)

**2. `./gradlew :kettle-mapper:test` in the main worktree is still broken by the concurrent peer session's uncommitted `kettle-util/src/main/kotlin/dev/kettle/util/Name.kt` edit.** Every compile/test verification for both tasks ran in a detached worktree (`git worktree add --detach /tmp/kettle-worktrees/plan115-03 HEAD`, created at `129999c3` = PLAN03_START, removed after Task 2's verification completed); `FunctionMapping.kt` was copied into that worktree for each compile/test run only, and every commit was made in the main tree. `Name.kt` itself was never read, staged, or touched. The main tree's `git status --short` still shows the same 69 dirty lines under `kettle-tasty-emitter/.../emitter/{classfile,asm}/` plus the test files in `kettle-compiler-plugin`/`kettle-metadata-frontend` and the `kettle-util/Name.kt` edit, all belonging to the peer session -- none of them were staged, stashed, or committed by either of this plan's two commits (confirmed: `git diff --name-only 129999c3..HEAD` outside `kettle-mapper/.../FunctionMapping.kt` is empty).

## Issues Encountered

- See Deviation 1 above (the `primary.valueClassMemberBridge` rewire, pre-anticipated by the plan's own objective text, fixed in Task 1 with no test or scope impact).
- No test failures, no compile warnings beyond the one expected-and-fixed error above, no scope-guard violations.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `buildPrimaryDefDef` and `synthesizeDefaultOverloads` are in place, private, top-level, called in original order directly after `refuseCompoundingShapes`.
- Only the two alias groups (the operator-alias block and the `@JvmName`-alias block) remain inline in `toScala3`, exactly as this plan's objective promised -- ready for 115-04's extraction.
- The non-local-return hazard is fully preserved: `return [primary]` occurs exactly once in the file, physically inside `toScala3`'s own inlined `nullable { context(location) { ... } }` body.
- `kettle-mapper`'s full suite is green at 433/433, identical to 115-01/115-02's end state (no new tests this plan, pure extraction).
- `REFACTOR-01` stays open/Pending in REQUIREMENTS.md -- only the closing plan (115-05) ticks it.
- No blockers for 115-04.

---
*Phase: 115-functionmapping-kt-decomposition*
*Completed: 2026-11-04*

## Measurement Record

- **PLAN03_START:** `129999c323ef492fd15585e0a5c340d6a462e329` (= 115-02's own closing commit)
- **MAPPER_BASELINE carried from 115-02:** `tests=433 failures=0 errors=0 skipped=0`
- **Post-Task-1 totals** (buildPrimaryDefDef extraction): `tests=433 failures=0 errors=0 skipped=0` -- identical to baseline
- **Post-Task-2 totals** (synthesizeDefaultOverloads extraction): `tests=433 failures=0 errors=0 skipped=0` -- identical to Task 1's
- **`return [primary]` line check:** exactly 1 match in the file, at line 84 -- between `internal fun KFunctionDecl.toScala3(` (line 52) and the first `}.orEmpty()` after it (line 172), i.e. physically inside `toScala3`, never inside `synthesizeDefaultOverloads`
- **Scope guard:** `git diff --name-only PLAN03_START..HEAD` resolves to exactly `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt`; zero touches under `kettle-tasty-emitter/.../emitter/{classfile,asm}/`; foreign dirty-file count unchanged at 69 lines before and after both commits
- **Acceptance-criteria greps (both tasks), all matched the plan's expected counts:** `buildPrimaryDefDef` declaration = 1; `val primary = buildPrimaryDefDef(` call site = 1; `valueClassMemberBridge = valueClassMemberBridge,` = 1; `valueClassMangledHost = signature.realHostNameMangled` = 1; `Scala3DefDef(` construction-site count = 1 (unchanged from PLAN03_START's own count of 1 -- moved, not duplicated); `synthesizeDefaultOverloads` declaration = 1; zero `[primary]` matches and zero `primary.(params|directBridgeParamIndices|receiverParam)` matches inside `synthesizeDefaultOverloads`'s own body (awk-scoped); `fun forwarderDropping` = 1 (moved, not duplicated)

## Self-Check: PASSED

- Commits `d11c59b0`, `2e8bcf3f`, and base `129999c323ef492fd15585e0a5c340d6a462e329` all resolve in `git log`.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` exists on disk with both extractions present (`grep` confirmed above).
- Test totals (433 at every checkpoint) and all acceptance-criteria grep counts were re-confirmed live during this session in a detached worktree, not copied from an earlier draft.
- Both commits' `git diff --name-only 129999c3..HEAD` confirm no other file was swept in.
