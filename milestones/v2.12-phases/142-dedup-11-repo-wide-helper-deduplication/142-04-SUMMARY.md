# Phase 142 Plan 04: AstNode query helper dedup Summary

Consolidated the AstNode query helpers duplicated across kettle-tasty-emitter tests into `support/AstQueries.kt`, with no change to any test body, assertion or display name.

## Commits
- 05679bb6 refactor(142-04): consolidate AstNode query helpers into emitter test support

## Verdicts
| Helper | Verdict | Copies removed |
|---|---|---|
| pickled | CONSOLIDATE | AbstractFlagGroundTruthTest, Scala3TreePicklerTest |
| AstNode.child | CONSOLIDATE | AbstractFlagGroundTruthTest, Scala3TreePicklerTest |
| AstNode.childrenWith | CONSOLIDATE (moved, single remaining copy) | AbstractFlagGroundTruthTest |
| AstNode.hasFlag | CONSOLIDATE | AbstractFlagGroundTruthTest, Scala3TreePicklerTest |
| AstNode.clauseTags | CONSOLIDATE (identical body; only KDoc wording differed) | Scala3TreePicklerTest, SuspendOverloadShapeAcceptanceTest |
| AstNode.paramFlagTags | CONSOLIDATE | Scala3TreePicklerTest, SuspendOverloadShapeAcceptanceTest |
| flatTags | CONSOLIDATE | Scala3TreePicklerTest, ClassLevelFBoundShapeAcceptanceTest |

Unused imports left behind (NameTableWriter, TastyFileWriter, TastyDump) were dropped from the two callers.

## KEEP / dropped from work list
- AuxConstructorGroundTruthTest.kt no longer exists (removed by an earlier phase); ArrowShapeGroundTruthTest.kt has none of these helpers any more. Dropped from the list.
- `descendants` and `render` (ClassLevelFBoundShapeAcceptanceTest): only one private copy remains; `support/AstDecoder.render(asts, names)` is a different function. KEEP (no group).
- `visit` in SuspendOverloadShapeAcceptanceTest.defDefsNamed: local function with a different body (filters by name) than flatTags' visit. KEEP (R-DIVERGE).

## Verification
- `:kettle-tasty-emitter:compileTestKotlin` passes locally (compile check only).
- Scan/group-check scripts, IDE duplicate cross-check (idea MCP unavailable) and CI before/after counts: not run. CI totals for kettle-tasty-emitter must be compared by the orchestrator (tests/failures/skipped, expected unchanged).

## Deviations
None. Foreign untracked file seen and untouched: kettle-testkit/src/main/kotlin/dev/kettle/testkit/FixtureDirectories.kt.

## Self-Check: PASSED (commit 05679bb6 present, files exist)
