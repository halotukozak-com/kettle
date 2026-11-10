---
phase: 115-functionmapping-kt-decomposition
plan: 05
subsystem: mapper
tags: [kotlin, kotlin-mapper, refactor, kettle-mapper, before-after-gate, requirements]

# Dependency graph
requires:
  - phase: 115-01
    provides: "refuseUnsupportedShapes, computeDirectResultBridges, 4 GREEN-first regression pins"
  - phase: 115-02
    provides: "erasePrimarySignature, refuseCompoundingShapes, valueClassInSignature rename"
  - phase: 115-03
    provides: "buildPrimaryDefDef, synthesizeDefaultOverloads, primary.valueClassMemberBridge rewire"
  - phase: 115-04
    provides: "synthesizeOperatorAlias, synthesizeJvmNameAlias; toScala3 reduced to a 53-line orchestration"
provides:
  - "Fresh two-detached-worktree before/after gate across all 6 ROADMAP-SC2 modules, byte-identical per-testcase outcomes apart from the 4 new kettle-mapper pins"
  - "Confirmed file-scope guards: zero touches under kettle-tasty-emitter/.../emitter/{classfile,asm}/; production-scope diff resolves to exactly FunctionMapping.kt"
  - "REFACTOR-01 marked Complete in REQUIREMENTS.md (checkbox + traceability row)"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Phase-wide before/after proof via two detached worktrees (PHASE_BASE, PHASE_HEAD), one Gradle invocation per module per tree, diffed at the per-testcase JUnit-XML level, not aggregate counts"

key-files:
  created: []
  modified:
    - .planning/phases/115-functionmapping-kt-decomposition/115-05-SUMMARY.md
    - .planning/REQUIREMENTS.md

key-decisions:
  - "PHASE_HEAD was taken as 229b0ede (`docs(115): complete plan 04`), not literal `git rev-parse HEAD`, because an unrelated concurrent session's ASM-wrapper migration (f06e4903) landed on top of it before this plan started; that commit is disclosed, untouched, and excluded from this phase's own before/after range"
  - "The first launch of both gate runs used an unbraced `:$m:test` task name, which zsh's parameter-expansion colon-modifiers rewrote to `:kettle-mapperest` (`:t` consumed as the tail-modifier, `est` left as literal text) identically on both sides before any real test ran; relaunched with `:${m}:test` (braced) and reran clean -- no regression signal was lost since nothing had executed yet"
  - "kettle-testkit's one failing module (`BUILD FAILED` both sides) is the pre-existing `MultiFileFacadeFixtureTest` deliberately-RED marker test, already disclosed as a standing pre-existing failure by Phase 114's own closing gate; reproduced identically (1 failure, 1 skipped) on both PHASE_BASE and PHASE_HEAD, so it is excluded from the regression count per protocol"

requirements-completed: [REFACTOR-01]

# Metrics
duration: 75min
completed: 2026-11-05
---

# Phase 115 Plan 05: Fresh Before/After Gate + Scope Guards + REFACTOR-01 Closure Summary

**Ran a fresh two-detached-worktree, 6-module, `--rerun` before/after gate (PHASE_BASE `616d4c77` vs PHASE_HEAD `229b0ede`) with byte-identical per-testcase JUnit outcomes apart from the 4 new kettle-mapper pins, confirmed all file-scope guards clean, and marked REFACTOR-01 Complete in REQUIREMENTS.md.**

## Performance

- **Duration:** 75 min
- **Started:** 2026-11-05T00:05:00Z (approx, first tool call)
- **Completed:** 2026-11-05T01:20:00Z (approx)
- **Tasks:** 2 completed
- **Files modified:** 2

## Accomplishments

- Confirmed `PHASE_BASE` (`616d4c77622a126f320ce45bc84bb0cb7b8b1a6f`, `docs(115): create phase plan`) is an ancestor of `PLAN01_START`, and resolved `PHASE_HEAD` to `229b0edea1661175f650618666a67126cb625bff` (`docs(115): complete plan 04`) rather than literal `HEAD`, since an unrelated already-committed ASM-wrapper migration (`f06e4903`) sits on top of it and is explicitly out of this phase's scope.
- Ran all 6 ROADMAP-SC2 modules (`kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend`), `--rerun --continue`, one Gradle invocation per module per tree, in two isolated detached worktrees (`wt-base` at PHASE_BASE, `wt-head` at PHASE_HEAD).
- Caught and fixed a zsh colon-modifier gotcha (`:$m:test` → `:kettle-mapperest`) that broke the first launch identically on both sides before any test executed; relaunched with braced `:${m}:test` and reran clean.
- Extracted and diffed every `<testcase>`'s `classname#name STATUS` from every module's fresh JUnit XML on both sides: identical on all 6 modules except exactly 4 new, all-`PASS` lines in `kettle-mapper` (the 115-01 regression pins).
- Confirmed freshness (every head-tree XML newer than the PHASE_HEAD commit time) and ran all four file-scope/production-scope guards plus the 4 success-criterion content greps on `git show PHASE_HEAD:...FunctionMapping.kt`.
- Marked `REFACTOR-01` `[x]` Complete in `REQUIREMENTS.md` (checkbox + traceability-table row), confirmed the diff touches exactly those two lines.

## Task Commits

Each task was committed atomically:

1. **Task 1: Fresh before/after full-suite run of all 6 modules in isolated worktrees** - no separate commit (produced only scratchpad evidence under the executor's own scratch dir; no repo files changed)
2. **Task 2: Scope guards, success-criterion greps, requirements reconciliation, SUMMARY** - `948fc43e` (docs)

**Plan metadata:** same commit as Task 2 (`948fc43e`, this SUMMARY + REQUIREMENTS.md, per the plan's own explicit-pathspec instruction).

## Files Created/Modified

- `.planning/phases/115-functionmapping-kt-decomposition/115-05-SUMMARY.md` - this file
- `.planning/REQUIREMENTS.md` - `REFACTOR-01` checkbox flipped to `[x]`, traceability row flipped to `Complete`

## PHASE_BASE / PHASE_HEAD

- **PHASE_BASE:** `616d4c77622a126f320ce45bc84bb0cb7b8b1a6f` (`docs(115): create phase plan`) -- confirmed an ancestor of `PLAN01_START` (`62846e0c2dca9308446e43e7c803e9ed9b5c20c4`) via `git merge-base --is-ancestor`.
- **PHASE_HEAD:** `229b0edea1661175f650618666a67126cb625bff` (`docs(115): complete plan 04`) -- the phase's own last commit; NOT literal `git rev-parse HEAD`, because `f06e4903` (an unrelated, already-committed, concurrent ASM-wrapper migration under `kettle-tasty-emitter/.../emitter/{classfile,asm}/`) landed directly on top of it before this plan started. That commit is disclosed here, untouched, and excluded from every guard/diff range below.

## Per-Module Before/After Table

| Module | Base tests/fail/err/skip | Head tests/fail/err/skip | BUILD (base/head) | Case-list diff verdict |
|---|---|---|---|---|
| kettle-mapper | 429/0/0/0 | 433/0/0/0 | SUCCESSFUL / SUCCESSFUL | 4 new `>` lines only (all PASS, the 115-01 pins); 0 `<` lines |
| kettle-compiler-plugin | 666/0/0/0 | 666/0/0/0 | SUCCESSFUL / SUCCESSFUL | identical |
| kettle-tasty-emitter | 729/0/0/0 | 729/0/0/0 | SUCCESSFUL / SUCCESSFUL | identical |
| kettle-consumer | 44/0/0/0 | 44/0/0/0 | SUCCESSFUL / SUCCESSFUL | identical |
| kettle-testkit | 371/1/0/1 | 371/1/0/1 | FAILED / FAILED | identical (pre-existing `MultiFileFacadeFixtureTest` RED marker) |
| kettle-metadata-frontend (control) | 151/0/0/0 | 151/0/0/0 | SUCCESSFUL / SUCCESSFUL | identical |

The 4 new kettle-mapper lines (all `PASS`):
- `ContextParameterMappingTest#a context parameter suppresses default overloads, the operator alias and the JvmName alias together()`
- `ContextParameterMappingTest#the same operator without a context parameter does get default overloads, the operator alias and the JvmName alias()`
- `ValueClassMappingTest#a JvmName-renamed function whose only value-class position is its return still gets its real-name alias()`
- `ValueClassMappingTest#an operator whose only value-class position is its return gets no operator alias and an unmangled host name()`

Freshness check: `find "$SCRATCH/wt-head" -path '*build/test-results/test/*.xml' ! -newermt "$(git log -1 --format=%cI $PHASE_HEAD)" | wc -l` printed `0` -- every head-tree XML postdates the PHASE_HEAD commit, confirming `--rerun` actually executed on both trees.

## Pre-existing Failures (identical both sides, excluded from regression count)

- `kettle-testkit`'s `MultiFileFacadeFixtureTest > the two parts extract into exactly ONE merged KFileDecl()` -- a deliberately-RED marker test, disclosed and already excluded as pre-existing by Phase 114's own closing gate (114-04-SUMMARY). Reproduced byte-for-byte (same failure, same 1 skipped) on both PHASE_BASE and PHASE_HEAD in this plan's own isolated worktrees.

## Scope Guard Outputs

- `git diff --name-only PHASE_BASE..PHASE_HEAD -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm` -> empty.
- `git diff --name-only PHASE_BASE..PHASE_HEAD -- kettle-tasty-emitter` -> empty (zero touches anywhere under the module, not just the two named packages).
- `git diff --name-only PHASE_BASE..PHASE_HEAD -- '*/src/main/*'` -> exactly `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt`.
- `git diff --name-only PHASE_BASE..PHASE_HEAD | sort` -> `.planning/ROADMAP.md`, `.planning/STATE.md`, the four `115-0{1,2,3,4}-SUMMARY.md` files, `115-VALIDATION.md`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt`, `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ContextParameterMappingTest.kt`, `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` -- a strict subset of the plan's allowed set (production file + the two named test files + `.planning/`). No foreign-dirty file appeared in this range.

## Success-Criterion Content Greps (on `git show PHASE_HEAD:...FunctionMapping.kt`)

- All 8 named helpers (`refuseUnsupportedShapes`, `erasePrimarySignature`, `computeDirectResultBridges`, `refuseCompoundingShapes`, `buildPrimaryDefDef`, `synthesizeDefaultOverloads`, `synthesizeOperatorAlias`, `synthesizeJvmNameAlias`) each declared exactly once as `private fun KFunctionDecl.<name>(`.
- `return [primary]` occurs exactly once, at line 84, strictly between `internal fun KFunctionDecl.toScala3(` (line 52) and the function's closing `}.orEmpty()` (line 104) -- the one non-local return is still physically inside `toScala3`, per 115-04's own finding.
- `valueClassMangledHost` occurs exactly once in the whole file (the `Scala3DefDef` constructor argument inside `buildPrimaryDefDef`); `primary.valueClassMangledHost` occurs zero times.
- `synthesizeOperatorAlias(primary, signature.valueClassInSignature)` occurs exactly once (the call site inside `toScala3`).

## Decisions Made

- **PHASE_HEAD resolved to the phase's own last commit (`229b0ede`), not literal `HEAD`:** an unrelated, already-committed, concurrent ASM-wrapper migration (`f06e4903`) landed on top of this phase's own work before this plan started. It is disclosed, was never read/staged/touched by this plan, and is excluded from every diff/guard range above -- the alternative (including it in PHASE_HEAD) would have broken the production-scope guard against files this phase never touched.
- **Regression pins added in 115-01, not skipped:** carried forward from 115-01's own decision -- no existing fixture covered either hazard, so 4 new tests were added rather than leaving the refactor's two subtlest hazards (context-parameter short-circuit, return-only value-class alias gating) unpinned.
- **`mappedTypeParams` owned by `refuseUnsupportedShapes`, not split out:** kept inside the one helper (115-01's decision) because it sits between two refusal groups, and splitting it would either need a second helper or reorder which diagnostic fires first on a function with two simultaneous defects.
- **Broad flag renamed `valueClassInSignature`:** 115-02 renamed the local that previously shadowed-in-spirit `Scala3DefDef.valueClassMangledHost`, eliminating the naming collision that motivated this whole phase; confirmed above that `primary.valueClassMangledHost` is never read (0 occurrences) and the field itself is set exactly once.
- **Short-circuit `return [primary]` kept physically inside `toScala3`:** 115-03/115-04 both preserved this as the one non-local return rather than extracting it into a helper, since it is a control-flow short-circuit of the whole function, not an isolable computation.
- **`valueClassMemberBridge` read from `primary`, not threaded as a second return value:** 115-03's decision -- `buildPrimaryDefDef` returns only `Scala3DefDef`; the two downstream alias gates read `primary.valueClassMemberBridge` instead, which is provably the same value by construction of the `Scala3DefDef` constructor call (`valueClassMemberBridge = valueClassMemberBridge`), since `Scala3DefDef`'s own `init` block only validates the field, never rewrites it.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] zsh colon-modifier gotcha broke both gate runs' task names on first launch**
- **Found during:** Task 1, first background launch of both worktree gate scripts.
- **Issue:** The loop body used an unbraced `./gradlew :$m:test ...`. zsh's unquoted parameter expansion applies history-style colon-modifiers to `$m:test`; `:t` (tail/basename) is a valid modifier, so it consumed just the `t`, leaving the literal `est` appended -- producing `:kettle-mapperest` (and similarly for every other module), which Gradle rejected with "Cannot locate tasks that match". This hit all 6 modules identically in both trees, so no real test had executed and no evidence was lost.
- **Fix:** Rewrote the task name as `./gradlew ":${m}:test" ...` (braced), which zsh does not treat as a modifier target; relaunched both background runs from scratch.
- **Files modified:** none (scratchpad-only; no repo file touched).
- **Verification:** Both reruns completed with proper `^BUILD` lines and correct per-module test counts (429/433 for kettle-mapper, etc.), matching the plan's own 115-01..04 measured baselines.
- **Committed in:** n/a (no repo change; disclosed here only).

---

**Total deviations:** 1 auto-fixed (1 blocking, tooling-only, zero repo-file impact).
**Impact on plan:** No scope creep; the fix was purely in the executor's own shell invocation, not in any plan-governed file.

## Issues Encountered

None beyond the disclosed zsh gotcha above, which cost one relaunch cycle but produced no incorrect evidence (both trees failed identically before any test ran, so nothing was mis-measured).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 115 (`FunctionMapping.kt` Decomposition) is fully closed: `toScala3` is a 53-line orchestration of 8 named, single-definition helpers, zero behavior change proven fresh across all 6 ROADMAP-SC2 modules, `REFACTOR-01` ticked `[x]` Complete.
- Both detached worktrees (`wt-base`, `wt-head`) removed after this plan's own verification completed; `git worktree list` shows only the main worktree.
- The disclosed foreign commit `f06e4903` (ASM-wrapper migration) remains entirely untouched by this phase; it is the next session's own concern, not this phase's.
- `REFACTOR-02` (Phase 116, `KClassDecl.mapClassDef`) is the next queued decomposition requirement per `REQUIREMENTS.md`'s traceability table.

---
*Phase: 115-functionmapping-kt-decomposition*
*Completed: 2026-11-05*

## Self-Check: PASSED

- Commit `948fc43e` resolves in `git log`; `PHASE_BASE` (`616d4c77`) and `PHASE_HEAD` (`229b0ede`) both
  resolve via `git cat-file -e`.
- `.planning/phases/115-functionmapping-kt-decomposition/115-05-SUMMARY.md` exists on disk (this file).
- `git diff -- .planning/REQUIREMENTS.md` (pre-commit) touched only the `REFACTOR-01` checkbox line and its
  traceability-table row; re-confirmed `grep -c "^- \[x\] \*\*REFACTOR-01\*\*"` == 1 and
  `grep -cE "^- \[x\] \*\*REFACTOR-0[2-8]\*\*"` == 0 post-commit.
- All 6 modules' base/head test/failure/error/skip counts and the 4-line kettle-mapper case-list diff were
  re-confirmed live from the fresh JUnit XML under the two detached worktrees during this session, not
  copied from an earlier draft.
- Both worktrees (`wt-base`, `wt-head`) removed with `git worktree remove --force` after this plan's own
  verification completed; `git worktree list` showed only the main worktree afterward.
