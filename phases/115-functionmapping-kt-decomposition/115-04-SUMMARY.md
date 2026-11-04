---
phase: 115-functionmapping-kt-decomposition
plan: 04
subsystem: mapper
tags: [kotlin, operator-alias, jvmname-alias, kotlin-mapper, refactor, kettle-mapper]

# Dependency graph
requires: ["115-03"]
provides:
  - "synthesizeOperatorAlias: a private helper gated on the broad valueClassInSignature flag (never on primary.valueClassMangledHost) plus primary.valueClassMemberBridge"
  - "synthesizeJvmNameAlias: a private helper gated on realHostNameMangled plus primary.valueClassMemberBridge"
  - "toScala3 reduced to a pure 53-line orchestration of the 8 extracted helpers, in original order"
affects: [115-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Both alias helpers take their own gating flag as an explicit, named parameter (valueClassInSignature / realHostNameMangled) rather than re-deriving it from a field with a similarly-named-but-different meaning -- eliminates the valueClassMangledHost local/field naming collision that motivated this whole phase"
    - "listOfNotNull(...) replaces mutableList + forwarders += inside toScala3's own body for the two optional alias siblings -- both helpers are pure, so argument-order evaluation changes nothing observable"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt

key-decisions:
  - "Both guard clauses were written as the exact De Morgan negation of the originals, as the plan specified -- not rewritten or restructured -- so the moved comment blocks (verbatim) still describe the code directly beneath them"
  - "Task 2's three review steps (order, comment-preservation, import/warning diff) all found the file already correct after Task 1 -- no additional edit, and therefore no second commit, was needed for Task 2"

requirements-completed: []  # REFACTOR-01 spans all 5 plans of this phase; only 115-05 ticks it in REQUIREMENTS.md after the full gate.

# Metrics
duration: 45min
completed: 2026-11-04
---

# Phase 115 Plan 04: Extract synthesizeOperatorAlias + synthesizeJvmNameAlias; Final Orchestration Review Summary

**Extracted the last two groups (`synthesizeOperatorAlias`, `synthesizeJvmNameAlias`) out of `KFunctionDecl.toScala3`, leaving `toScala3` as a 53-line orchestration of all 8 helpers in original order -- zero behavior change (`kettle-mapper` 433/433 green, identical to 115-03's end state); Task 2's review found the result already correct, requiring no further edit.**

## Performance

- **Duration:** 45 min
- **Started:** 2026-11-04 (approx, first tool call)
- **Completed:** 2026-11-04 (approx)
- **Tasks:** 2 completed (1 committed, 1 review-only/no-op)
- **Files modified:** 1

## Accomplishments

- Extracted `synthesizeOperatorAlias(primary: Scala3DefDef, valueClassInSignature: Boolean): Scala3DefDef?` (private, no context parameters), gated on `isAbstract`/`isOperator`/the explicit `valueClassInSignature` parameter (never `primary.valueClassMangledHost`)/`primary.valueClassMemberBridge` -- the exact De Morgan negation of the original inline `if`.
- Extracted `synthesizeJvmNameAlias(primary: Scala3DefDef, realHostNameMangled: Boolean): Scala3DefDef?` (private, no context parameters), gated on `isAbstract`/`primary.valueClassMemberBridge`/the explicit `realHostNameMangled` parameter.
- Moved every comment block from both original inline sites verbatim above/inside the new helpers (the operator-alias rationale block, the unary-prefix-clause rationale block, and the `@JvmName`-alias rationale block).
- Rewrote `toScala3`'s own forwarders assembly from `.toMutableList()` + two `if`/`forwarders +=` blocks to a single expression: `synthesizeDefaultOverloads(...) + listOfNotNull(synthesizeOperatorAlias(primary, signature.valueClassInSignature), synthesizeJvmNameAlias(primary, signature.realHostNameMangled))`.
- Task 2's final orchestration review (helper call/definition order, comment-preservation diff against `PLAN01_START`, import/compiler-warning diff, toScala3 line-count, scope guard) found the file already satisfied every acceptance criterion after Task 1 -- no additional edit was needed, so no second commit was made.

## Task Commits

Each task was committed atomically:

1. **Task 1: Extract synthesizeOperatorAlias and synthesizeJvmNameAlias** - `30ca1d24` (refactor)
2. **Task 2: Final orchestration review of toScala3** - no commit (steps 1-3 found zero required changes; plan's own instruction was "commit only if steps 1-3 changed anything")

**Plan metadata:** (this commit, `.planning/phases/115-functionmapping-kt-decomposition/115-04-SUMMARY.md` + hand-edited STATE.md/ROADMAP.md)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` - extracted `synthesizeOperatorAlias` and `synthesizeJvmNameAlias` (the last two of the 8 planned helpers); `toScala3` now calls all 8 in original order and is 53 lines long (was ~513)

## Decisions Made

- **Guard clauses written as exact De Morgan negations, not restructured:** per the plan's own instruction, so the relocated rationale comments still read naturally against the code immediately below them.
- **No second commit for Task 2:** the review step is a verification gate, not a mandatory edit; since every check (order, comments, imports/warnings, line count, scope) already passed after Task 1's own careful construction, forcing an edit would have been busywork with no behavioral or readability gain.

## Deviations from Plan

**None.** Both tasks executed exactly as specified; Task 2 required no corrective action.

### Disclosed environment deviation (not a plan deviation, same as 115-01/115-02/115-03)

**1. `./gradlew :kettle-mapper:test` in the main worktree is still broken by the concurrent peer session's uncommitted `kettle-util/src/main/kotlin/dev/kettle/util/Name.kt` edit.** Every compile/test verification for both tasks ran in a detached worktree (`git worktree add --detach <scratchpad>/kettle-wt-115-04 HEAD`, created at `4a15e36d` = PLAN04_START, and a second short-lived one at `30ca1d24` for Task 2's post-commit re-check and the ValueClassMappingTest XML inspection; both removed with `--force` after their own verification completed, since each contained only a copied `FunctionMapping.kt` plus build output, never a real edit worth preserving). Every commit was made in the main tree. `Name.kt` itself was never read, staged, or touched. Neither `kettle-tasty-emitter/.../emitter/{classfile,asm}/` nor any other foreign-dirty file was touched, staged, or committed.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- All 8 helpers (`refuseUnsupportedShapes`, `erasePrimarySignature`, `computeDirectResultBridges`, `refuseCompoundingShapes`, `buildPrimaryDefDef`, `synthesizeDefaultOverloads`, `synthesizeOperatorAlias`, `synthesizeJvmNameAlias`) exist, exactly once each, private, top-level, called from `toScala3` in original order, with their data-class/result types declared directly above the helper that returns them.
- `toScala3` is now a 53-line orchestration: `refuseUnsupportedShapes` -> `erasePrimarySignature` -> `computeDirectResultBridges` -> `refuseCompoundingShapes` -> `buildPrimaryDefDef` -> (context-parameter short-circuit `return [primary]`, the ONE non-local return, still physically inside `toScala3`) -> `synthesizeDefaultOverloads` + `synthesizeOperatorAlias` + `synthesizeJvmNameAlias` -> `resolveDefaultOverloadCollisions`.
- `valueClassMangledHost` occurs exactly once in the whole file (the `Scala3DefDef` constructor argument `valueClassMangledHost = signature.realHostNameMangled` inside `buildPrimaryDefDef`); `primary.valueClassMangledHost` is read zero times.
- `kettle-mapper`'s full suite is green at 433/433, identical to every prior 115-0N end state; both 115-01 return-only value-class pins confirmed PASS by direct JUnit-XML inspection.
- `REFACTOR-01` stays open/Pending in REQUIREMENTS.md -- only the closing plan (115-05) ticks it.
- No blockers for 115-05 (the fresh two-worktree before/after gate across all 6 dependent modules, scope guards, and REFACTOR-01 bookkeeping).

---
*Phase: 115-functionmapping-kt-decomposition*
*Completed: 2026-11-04*

## Measurement Record

- **PLAN04_START:** `4a15e36d64514a8303f4852e59b8be0e5cc02a7f` (= 115-03's own closing commit)
- **MAPPER_BASELINE carried from 115-03:** `tests=433 failures=0 errors=0 skipped=0`
- **Post-Task-1 totals** (synthesizeOperatorAlias + synthesizeJvmNameAlias extraction): `tests=433 failures=0 errors=0 skipped=0` -- identical to baseline
- **Task 2 totals** (review-only, no edit): `tests=433 failures=0 errors=0 skipped=0` -- identical, re-confirmed via `BUILD SUCCESSFUL`
- **toScala3 final line count:** 53 lines (`internal fun KFunctionDecl.toScala3(` at line 52 through `}.orEmpty()` at line 104), down from ~513 at PLAN01_START (plan's own stated original was 514) -- well under the plan's 60-line ceiling
- **`return [primary]` line check:** exactly 1 match in the file, physically inside `toScala3`, never inside any helper
- **Comment-preservation check (`comm -23` of sorted `//` lines, PLAN01_START's own `toScala3` span vs. the whole current file, both leading-whitespace-stripped):** exactly 2 lines missing, both the intentional 115-02 renames (`valueClassMangledHost` -> `valueClassInSignature` in two rationale comments) -- no other comment was lost or rewritten
- **Scope guard:** `git diff --name-only PLAN01_START..HEAD` resolves to exactly `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt`; zero touches under `kettle-tasty-emitter/.../emitter/{classfile,asm}/`
- **Acceptance-criteria greps (Task 1), all matched the plan's expected counts:** `synthesizeOperatorAlias` declaration = 1; `synthesizeJvmNameAlias` declaration = 1; both call sites = 1 each; `valueClassMangledHost` total in file = 1; `forwarders +=` total = 3, all 3 inside `synthesizeDefaultOverloads`'s own body; `toMutableList()` = 0
- **Acceptance-criteria checks (Task 2):** all 8 helper declarations = 1 each; call-site line order matches definition-site line order (60, 62, 64, 66, 68, 86, 93, 94 call order vs. 108, 179, 329, 361, 426, 494, 600, 649 definition order, both strictly ascending in the same relative sequence); zero unused imports (every import symbol still referenced); zero new `FunctionMapping.kt` compiler warnings (0 before, 0 after, matching 115-01's own baseline)

## Self-Check: PASSED

- Commit `30ca1d24` and base `4a15e36d64514a8303f4852e59b8be0e5cc02a7f` both resolve in `git log`.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` exists on disk with both new helpers present (grep-confirmed above) and `toScala3` reduced to 53 lines.
- Test totals (433 at every checkpoint) and all acceptance-criteria grep counts were re-confirmed live during this session in a detached worktree, not copied from an earlier draft.
- `git diff --name-only 4a15e36d..HEAD` confirms only `FunctionMapping.kt` changed under `src/main`.
