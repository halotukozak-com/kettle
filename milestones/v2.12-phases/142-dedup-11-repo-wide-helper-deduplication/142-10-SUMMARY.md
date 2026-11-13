# Phase 142 Plan 10: kettle-compiler-plugin test helper deduplication Summary

Consolidated compiledMembers/ClassMembers/maskFor, readMethodStaticness and callSites into plugin test support; execClasspath, run and the delegation find helper no longer exist at HEAD and were dropped.

## Verdict table

| Group | Verdict | Target | Copies removed |
|-------|---------|--------|----------------|
| compiledMembers + ClassMembers + maskFor | CONSOLIDATE | support/DefaultGroundTruthSupport.kt | DefaultArgumentGroundTruthTest, ConstructorDefaultGroundTruthTest (2 each) |
| readMethodStaticness(bytes) | CONSOLIDATE | support/ClassFileReadSupport.kt | JvmStaticObjectMemberAcceptanceTest, ValueClassMemberBridgeAcceptanceTest |
| callSites (+ OPCODE_NAMES) | CONSOLIDATE | support/SuspendRoundTripSupport.kt | SuspendClassMemberRuntimeRoundTripTest, SuspendOverloadRuntimeRoundTripTest |
| execClasspath | DROPPED | n/a | no longer present at HEAD (removed by Phases 138-140) |
| run (Suspend) | DROPPED | n/a | no longer present at HEAD |
| find (InterfaceDelegationAcceptanceTest) | DROPPED | n/a | file no longer exists |
| shapeFixture | KEEP (R-DIVERGE) | n/a | fixture texts differ: WhenOverSealedAcceptanceTest adds `class Describer` with a `when`, and blank-line layout differs from SealedHierarchyAcceptanceTest |
| readJarEntryBytes | KEEP (R-DIVERGE) | n/a | JvmStatic version errors with `"$entryName not found in $jar"`, NothingErasure version appends `; entries were: ${jarEntryNames(jar)}` and depends on a file-private helper |

Notes: the shared ClassMembers carries the `initDescriptors` property that only ConstructorDefaultGroundTruthTest used (harmless for the other caller). ValueClassMemberBridgeAcceptanceTest keeps its private `readMethodStaticness(Path)` and jar-entry overloads, now delegating to the imported function. Unused imports (ASM, kotlin.io.path.name, KettleCompilation) removed in touched files. compileConsumer wrappers untouched.

## Deviations

None to behavior. Files from plan files_modified that no longer have a copy (ArrowOption/Either/Ior, SuspendExtension, SuspendAbi, InterfaceDelegation, NothingErasure, WhenOverSealed, SealedHierarchy, ArrowTestSupport.kt, SealedFixtureSupport.kt) were not touched / not created.

## Verification

Static only: no Gradle run, no tests run locally. CI evidence (run id, before/after JUnit totals) not recorded: nothing pushed by this executor. IDE duplicate-fragment cross-check UNMEASURED (idea MCP failed to connect). Foreign dirty files seen: plan 09's Differential*/DifferentialSupport.kt edits, not touched.

## Commits

refactor(142-10): 303b4630; docs(142-10): summary commit follows.
