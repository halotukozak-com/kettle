# Phase 142 Plan 09: kettle-compiler-plugin helper deduplication Summary

Differential-test and IR-probe helpers in kettle-compiler-plugin moved into `support/DifferentialSupport.kt` and `support/IrProbeSupport.kt`; zero test-body, assertion or test-count change.

## Commits

- 7b4a4077 refactor(142-09): share differential-test helpers via DifferentialSupport
- de3516e7 refactor(142-09): share IR probe helpers via IrProbeSupport

## Verdicts

| Group | Verdict | Target | Copies removed |
|-------|---------|--------|----------------|
| assertClassesEqual | CONSOLIDATE (signature now `(oracle, metadataModule, simpleName)`, call sites updated) | DifferentialSupport.kt | 5 |
| classIn | CONSOLIDATE (the two destructuring variants in InnerClassDifferentialTest and FidelityReachDifferentialTest are behavior-identical to `file.classes`) | DifferentialSupport.kt | 4 (Inner's differs only by destructuring; Inner keeps using shared one) |
| normalizeStandaloneClass | CONSOLIDATE (both layouts, 226 and 215 char, are the same expression) | DifferentialSupport.kt | 5 |
| renameFunction | CONSOLIDATE (Fidelity one-line `if` is equivalent to the braced form) | DifferentialSupport.kt | 4 |
| compileOnce + kotlinStdlibJar field | CONSOLIDATE as `compileDifferentialFixture(fixtureSrcDir, label, tmp)`; the `@BeforeAll` stays as a 3-line thin wrapper per class, label literal is the only variation | DifferentialSupport.kt | 5 bodies |
| search | local fun inside classIn, moved with it | DifferentialSupport.kt | 4 |
| captureIrModule | CONSOLIDATE for ExtensionReceiver and Vararg (identical) | IrProbeSupport.kt | 2 |
| allFunctions, named | CONSOLIDATE | IrProbeSupport.kt | 3 each |
| qualifiedName | CONSOLIDATE; Vararg variant used `.asString()` on FqName pieces, the others string-template them: `FqName.toString()` equals `asString()` so output is identical | IrProbeSupport.kt | 3 |
| allClasses, flatten | CONSOLIDATE | IrProbeSupport.kt | 3 |

## KEEP decisions

- KEEP (R-DIVERGE) ContextParameterIrProbeTest.captureIrModule: adds an `extraArgs` parameter defaulting to `contextParametersFlagArgs()`; not a literal-only variant.
- KEEP (R-DIVERGE) DataClassIrOriginTest.captureIrModule: wraps the compile in try/catch and tolerates a failed compile; different behavior.
- KEEP SuspendDetectionDifferentialTest.compileOnce: compiles an inline source string via `KettleCompilation.compile`, not a fixture directory. Not in files_modified.
- KEEP InnerClassDifferentialTest.mappedNestedClass/renameNestedFunction and the topLevelTypeAliasNamed copies (the two copies differ only by lambda layout but are class-local and outside the named groups).

## Deviations

- Plan said work in a worktree with a temporary index; the orchestrator instead instructed working in the main tree with explicit-pathspec commits, which is what was done.
- One local compile check, `./gradlew --no-daemon :kettle-compiler-plugin:compileTestKotlin`, passed. No tests were run.

## Unverified

- CI before/after test totals and run id: not recorded; the commits are not pushed by this executor.
- IDE duplicate-fragment cross-check: the `idea` MCP server was unreachable (ECONNREFUSED), so the before/after counts are UNMEASURED.
- The group-check scan scripts were not run.
- Per-source-set (testKt19..22) compilation of the new support files is covered only by CI; the new files use no newer-Kotlin-only syntax beyond the `[...]` literals the neighbouring files already use.

## Foreign dirty files seen

ConstructorDefaultGroundTruthTest.kt, DefaultArgumentGroundTruthTest.kt, JvmStaticObjectMemberAcceptanceTest.kt, SuspendClassMemberRuntimeRoundTripTest.kt, SuspendOverloadRuntimeRoundTripTest.kt, ValueClassMemberBridgeAcceptanceTest.kt, support/ClassFileReadSupport.kt, support/DefaultGroundTruthSupport.kt, support/SuspendRoundTripSupport.kt (other executors; untouched).
