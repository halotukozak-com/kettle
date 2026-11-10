# Phase 142 Plan 05: Emitter test helper deduplication Summary

Consolidated the exact-copy emitter test helpers into `support/EmitterTestSupport.kt` and `support/RuntimeBackingTestSupport.kt`; diverging near copies kept.

## Commits

- b5b3f4b0: refactor(142-05): single openEmitter, openStdlib, in-memory classLoader, writeUnit, instructionsOf and isStaticMethod test helpers

Landed in the main tree with explicit pathspec (no worktree, per orchestrator instruction). No Gradle run; CI evidence not yet available (not pushed).

## Verdicts

| Group | Verdict | Target | Copies removed |
|-------|---------|--------|----------------|
| openEmitter (3) | CONSOLIDATE | `openEmitter()` in EmitterTestSupport.kt | MinimalClassRoundTripTest, TastyHeaderVersionTest, TastyEmitterTest |
| openStdlib (2) | CONSOLIDATE | `openStdlib()` in EmitterTestSupport.kt (KDoc kept: real why) | ClassPicklerTest, StdlibSymbolsTest |
| classLoader, platform parent (2) | CONSOLIDATE | `platformClassLoaderOf` | OperatorAliasRuntimeBackingTest, InlineBodyTransplantRuntimeBackingTest |
| classLoader, scalaRuntimeClasspath parent (2) | CONSOLIDATE | `scalaRuntimeClassLoaderOf` | EnumRuntimeBackingTest, CaseClassRuntimeBackingTest |
| writeUnit (2 exact) | CONSOLIDATE | `writeUnit(tmp, unit)` | EnumShapeAcceptanceTest, CaseClassShapeAcceptanceTest (call sites pass `UNIT`) |
| instructionsOf (2 exact) | CONSOLIDATE | `instructionsOf` | DirectBoxBridgeRuntimeBackingSpecTest, ValueClassErasureBridgeRuntimeBackingTest (bodies diffed identical) |
| isStaticMethod (2) | CONSOLIDATE | `isStaticMethod` | ValueClassErasureBridgeRuntimeBackingTest, ValueClassMemberBridgeRuntimeBackingTest (bodies diffed identical) |

The two classLoader variants differ only in the parent loader, so they got distinct names. The former `@BeforeAll lateinit` openers became `private val x = openEmitter()` / `openStdlib()` in the companions (initialised once at class load).

## KEEP (R-DIVERGE)

- SuspendRuntimeBackingTest.classLoader: parent is `javaClass.classLoader` (kotlin Continuation must resolve), not a literal difference.
- SuspendRuntimeBackingTest.instructionsOf: adds label naming and jump/label capture.
- ValueClassMemberBridgeRuntimeBackingTest.instructionsOf: extra `visitFieldInsn` override and a simpler INVOKESTATIC-only `op` mapping (diff at the first `visitMethodInsn`/field block, lines 26-37 of the body).
- ValueClassRuntimeBackingSpecTest.instructionsOf: structurally shorter body (41 vs 45 lines).
- OperatorAliasRuntimeBackingSpecTest.instructionsOf: delegates to a `Recorder`.
- NestedClassShapeAcceptanceTest.writeUnit: uses `ROOT_UNIT` (and its file is not in this plan's files_modified).
- ClassLevelFBoundShapeAcceptanceTest.writeUnit: takes `unit` and `dirName` params (file not in files_modified).

## Deviations

None to code behavior. The plan's worktree/temporary-index recipe was replaced by the orchestrator's explicit-pathspec commit instruction. The plan's near-duplicate scan scripts and the IDE duplicate-fragment cross-check were not run (no worktree; the idea MCP server was unreachable). Task 3 CI evidence (run id, before/after JUnit totals) is not recorded because nothing is pushed.

## Unverified

Compilation and test totals for kettle-tasty-emitter (CI only). Import ordering was kept ktlint-style (java/javax/kotlin last) by script.

## Self-Check: PASSED

Commit b5b3f4b0 exists and its stat lists only the 16 owned test paths.
