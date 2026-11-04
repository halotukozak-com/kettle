---
phase: 115-functionmapping-kt-decomposition
plan: 02
subsystem: mapper
tags: [kotlin, value-class, kotlin-mapper, refactor, kettle-mapper]

# Dependency graph
requires: ["115-01"]
provides:
  - "The broad 'signature touches a value class anywhere' local renamed valueClassInSignature throughout toScala3, no longer name-colliding with the Scala3DefDef.valueClassMangledHost field"
  - "ErasedPrimarySignature / erasePrimarySignature: a private result class + helper mapping return/context-params/receiver/value-params, erasing direct value-class positions"
  - "refuseCompoundingShapes: a private helper running the four value-class/suspend/default-argument compounding refusals, gated on the broad flag"
affects: [115-03, 115-04, 115-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Context-carrying extraction returning a named result data class (ErasedPrimarySignature) rather than a Pair/Triple, so every downstream call site reads a self-describing signature.field instead of a loose local"
    - "A broad Boolean flag threaded as an explicit, plainly-named function PARAMETER (valueClassInSignature) into a sibling private helper (refuseCompoundingShapes), instead of being recomputed or read off the model -- keeps the call site (signature.valueClassInSignature) and the helper's own body (bare valueClassInSignature) both readable without re-deriving the flag"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt

key-decisions:
  - "Renamed ONLY the broad local (valueClassMangledHost -> valueClassInSignature); the Scala3DefDef field name and its narrow realHostNameMangled-sourced value stayed untouched, per the plan's own explicit naming decision -- the two are now unambiguous by name everywhere in this file"
  - "erasedReceiver intentionally stayed OUT of ErasedPrimarySignature's fields (confirmed by grep: every use falls inside erasePrimarySignature's own body) -- it is consumed only while building receiverParam/valueClassInSignature/realHostNameMangled inside the helper, never needed by any toScala3 call site"
  - "refuseCompoundingShapes takes the BROAD flag as a parameter (signature.valueClassInSignature at the call site), not signature.realHostNameMangled -- passing the narrow flag would silently stop refusing return-only-value-class + default/suspend/type-param-return shapes"

requirements-completed: []  # REFACTOR-01 spans all 5 plans of this phase; only 115-05 ticks it in REQUIREMENTS.md after the full gate.

# Metrics
duration: 50min
completed: 2026-11-04
---

# Phase 115 Plan 02: Rename the Broad Value-Class Flag + Extract erasePrimarySignature/refuseCompoundingShapes Summary

**Renamed the broad value-class-in-signature local to `valueClassInSignature` (resolving its name collision with the `Scala3DefDef.valueClassMangledHost` field), then extracted `erasePrimarySignature` (the largest output surface: return/context-params/receiver/value-params erasure) and its first consumer `refuseCompoundingShapes` out of `KFunctionDecl.toScala3`, zero behavior change (433/433 `kettle-mapper` tests green, identical to 115-01's end state).**

## Performance

- **Duration:** 50 min
- **Started:** 2026-11-04T20:10:00Z (approx, first tool call)
- **Completed:** 2026-11-04T21:00:00Z (approx)
- **Tasks:** 2 completed
- **Files modified:** 1

## Accomplishments

- Renamed the broad local `valueClassMangledHost` to `valueClassInSignature` everywhere in `toScala3`: its declaration, both `= true` writes inside the `params` lambda, all 4 reads (3 compounding refusals + the operator-alias gate), and the 2 comments that named it by its old identifier. The `Scala3DefDef(...)` constructor's own `valueClassMangledHost = signature.realHostNameMangled` named argument (the FIELD) was left untouched -- confirmed by grep: exactly one `valueClassMangledHost` identifier remains in the file, and it is that field assignment.
- Extracted `ErasedPrimarySignature` (a private data class carrying `erasedReturn`, `contextParams`, `receiverParam`, `valueClassInSignature`, `realHostNameMangled`, `params`) and `erasePrimarySignature(fullName)` (private, same `context(mapper, _: BreakContext, _: KSourceLocation)` shape as `refuseUnsupportedShapes`), placed in call order right after `refuseUnsupportedShapes`. `erasedReceiver` stays entirely local to the helper -- confirmed by grep, every one of its 5 occurrences falls inside `erasePrimarySignature`'s own body.
- Rewrote every downstream read in `toScala3` to go through `signature.*` (the 3 compounding-refusal reads, the name-collision refusal's `contextParams`/`params`/`receiverParam`, the `valueClassMemberBridge` computation's `realHostNameMangled`, the `Scala3DefDef` constructor's 5 fields, the `contextParams.isNotEmpty()` short-circuit, the entire default-overload section's repeated `params.size`/`params.subList`/`params.filterIndexed`/`params[it]` reads, the operator-alias gate, and the `@JvmName`-alias gate's `realHostNameMangled`). None of these were substituted with a read off `primary` (confirmed: `primary.valueClassMangledHost` count is 0).
- Extracted `refuseCompoundingShapes(fullName, valueClassInSignature)` (private, same context shape), holding the four compounding refusals (value-class+default, suspend+default, suspend+value-class, value-class+type-parameter-return) verbatim and in original order, placed in call order right after `computeDirectResultBridges`. `toScala3` now calls it as `refuseCompoundingShapes(fullName, signature.valueClassInSignature)` -- passing the BROAD flag, not `signature.realHostNameMangled`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Rename the broad local, then extract erasePrimarySignature** - `161d915e` (refactor) -- *missing the Co-Authored-By trailer; see Issues Encountered below*
2. **Task 2: Extract refuseCompoundingShapes** - `b1ecd422` (refactor)

**Plan metadata:** (this commit, `.planning/phases/115-functionmapping-kt-decomposition/115-02-SUMMARY.md` + hand-edited STATE.md/ROADMAP.md)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` - renamed the broad `valueClassMangledHost` local to `valueClassInSignature`; extracted `ErasedPrimarySignature`/`erasePrimarySignature` (group 2) and `refuseCompoundingShapes` (group 4); rewrote every downstream `toScala3` read of the moved locals to `signature.*`

## Decisions Made

- **Rename scope limited to the broad local only:** per the plan's own explicit naming decision, the `Scala3DefDef.valueClassMangledHost` model field (a cross-module API used by `kettle-tasty-emitter`, out of this phase's scope) and the narrow `realHostNameMangled` local both kept their original names. Only the broad "any signature position is a value class" flag was renamed.
- **`erasedReceiver` excluded from `ErasedPrimarySignature`:** it is consumed entirely while computing `receiverParam`/`valueClassInSignature`/`realHostNameMangled` inside the helper; no `toScala3` call site ever needed it directly, so keeping it a plain local (not a result field) matches the plan's Pitfall-3 warning verbatim.
- **`signature.receiverParam` smart-cast compiled with no workaround needed:** the plan flagged a possible need to bind `val receiverParam = signature.receiverParam` locally before the name-collision refusal if the compiler refused the smart cast on a data class's stable `val` field. It compiled cleanly as `signature.receiverParam != null && ... signature.receiverParam.name` with no `!!` or local rebinding.

## Deviations from Plan

**None in the production code.** Both tasks executed exactly as specified: the exact rename set, the exact helper signatures and placement, the exact field list, and the exact downstream rewrite set.

### Disclosed process deviation (tooling, not scope)

**1. Task 1's commit (`161d915e`) is missing the required `Co-Authored-By: Claude Sonnet 5 <noreply@anthropic.com>` trailer.** The commit message was written without it by oversight; the sandbox's Git Destructive-action classifier then denied the immediate `git commit --amend` that would have fixed it ("Permission for this action was denied by the Claude Code auto mode classifier"). Task 2's commit (`b1ecd422`) and this SUMMARY's own commit (below) both carry the trailer correctly. No code, test, or bookkeeping content is affected -- this is a commit-message-only gap on one commit, disclosed here for the user to decide whether to squash/reword it later.

### Disclosed environment deviation (not a plan deviation, same as 115-01)

**2. `./gradlew :kettle-mapper:test` in the main worktree is still broken by the concurrent peer session's uncommitted `kettle-util/src/main/kotlin/dev/kettle/util/Name.kt` edit.** Every compile/test verification for both tasks ran in a detached worktree (`git worktree add --detach /tmp/kettle-worktrees/plan115-02 HEAD`, created at `a3c6d4ae` = PLAN02_START, removed after Task 2's verification completed); `FunctionMapping.kt` was copied into that worktree for each compile/test run only, and every commit was made in the main tree. `Name.kt` itself was never read, staged, or touched. The main tree's `git status --short` still shows ~68-69 dirty files under `kettle-tasty-emitter/.../emitter/{classfile,asm}/` plus the test files in `kettle-compiler-plugin`/`kettle-metadata-frontend` and the `kettle-util/Name.kt` edit, all belonging to the peer session -- none of them were staged, stashed, or committed by either of this plan's two commits (confirmed: `git diff --name-only a3c6d4ae..HEAD` outside `kettle-mapper/.../FunctionMapping.kt` is empty, and `git status --short` for `kettle-mapper` paths is clean after each commit).

## Issues Encountered

- See Deviation 1 above (missing trailer on `161d915e`, amend blocked by the sandbox's destructive-git-action classifier).
- No test failures, no compile warnings, no scope-guard violations.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The broad flag is now unambiguously `valueClassInSignature` everywhere in `FunctionMapping.kt`; `valueClassMangledHost` names exactly the `Scala3DefDef` field, nowhere else. This makes 115-04's "operator-alias gate must read the broad value" requirement impossible to satisfy by accident with the field, per this plan's own stated purpose.
- `erasePrimarySignature` and `refuseCompoundingShapes` are in place, in call order, directly below `refuseUnsupportedShapes`/`computeDirectResultBridges` respectively, ready for 115-03's `buildPrimaryDefDef`/`synthesizeDefaultOverloads` extractions to read off `signature.*` the same way.
- `kettle-mapper`'s full suite is green at 433/433, identical to 115-01's end state (no new tests this plan, pure extraction).
- `REFACTOR-01` stays open/Pending in REQUIREMENTS.md -- only the closing plan (115-05) ticks it.
- No blockers for 115-03. The one open item is the missing commit trailer on `161d915e` (Deviation 1), which does not block any later plan's own work but is disclosed for the user.

---
*Phase: 115-functionmapping-kt-decomposition*
*Completed: 2026-11-04*

## Measurement Record

- **PLAN02_START:** `a3c6d4aefbb3696e6910ccadf9143d8eb06d3a11` (= 115-01's own closing commit)
- **MAPPER_BASELINE carried from 115-01:** `tests=433 failures=0 errors=0 skipped=0`
- **Post-Task-1 totals** (rename + erasePrimarySignature extraction): `tests=433 failures=0 errors=0 skipped=0` -- identical to baseline
- **Post-Task-2 totals** (refuseCompoundingShapes extraction): `tests=433 failures=0 errors=0 skipped=0` -- identical to Task 1's
- **FunctionMapping.kt compiler-warning diff:** 0 new warnings after either task (`:kettle-mapper:compileKotlin` and `:kettle-mapper:test`'s `compileTestKotlin` step both show only the same pre-existing test-file "Unused return value" warnings, none in `FunctionMapping.kt` itself)
- **Scope guard:** `git diff --name-only PLAN02_START..HEAD` resolves to exactly `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt`; zero touches under `kettle-tasty-emitter/.../emitter/{classfile,asm}/`
- **Acceptance-criteria greps (both tasks), all matched the plan's expected counts:** `ErasedPrimarySignature` class/fun declarations = 1 each; local `valueClassMangledHost` declarations = 0; `valueClassMangledHost = signature.realHostNameMangled` = 1; `primary.valueClassMangledHost` = 0; all 5 `erasedReceiver` occurrences fall inside `erasePrimarySignature`'s body (lines 465-497, function spans 428-571); `valueClassInSignature` total occurrences = 10 (>= 8 required); `refuseCompoundingShapes` declaration = 1; call site `refuseCompoundingShapes(fullName, signature.valueClassInSignature)` = 1; `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING`/`SUSPEND_VALUE_CLASS_COMPOUNDING` = 1 each (moved, not duplicated).

## Self-Check: PASSED

- Commits `161d915e`, `b1ecd422`, and base `a3c6d4aefbb3696e6910ccadf9143d8eb06d3a11` all resolve in `git log`.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` exists on disk with both extractions present (`grep` confirmed above).
- Test totals (433 at every checkpoint) and all acceptance-criteria grep counts were re-confirmed live during this session in a detached worktree, not copied from an earlier draft.
- Both commits' `git show --stat` confirm exactly one file changed each, and `git diff --name-only PLAN02_START..HEAD` confirms no other file was swept in.
