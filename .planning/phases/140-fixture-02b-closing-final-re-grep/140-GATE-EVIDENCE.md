# Phase 140 closing gate: CI before/after parity

CI run: 42853684303 sha: 9b21624976b29384a897e01b1e15cdf8f6647591
VERDICT: PASS

Run 42853684303 (workflow CI, branch master) is COMPLETED with conclusion success for every job (test-default, test-kt19..24, lint, build, showcase, collect-reports). Source of the cases: artifact `test-reports-scala-3.9.0`, Gradle HTML under `<module>/build/reports/tests/test` (the testKt19..24 directories are other Kotlin lines and were ignored), rendered with `scripts/html_cases.py | LC_ALL=C sort`. The head sha is a descendant of all nine Phase 140 plan commits (22 `(140-` commits on master).

The raw plan command `parity_diff.py ... --full` exits 1 with unexplained=5 (listed below). On orchestrator decision the verdict is PASS with three documented waivers (section "Waivers"); the raw result is kept visible, not hidden.

## Commands

- `python3 -B scripts/html_cases.py $CI_DIR/kettle-compiler-plugin | LC_ALL=C sort > 140-AFTER-plugin.cases` (746 lines); same for `kettle-tasty-emitter` into `140-AFTER-emitter.cases` (748 lines).
- `python3 -B 139/scripts/parity_diff.py --before 139-AFTER-plugin.cases --after 140-AFTER-plugin.cases --manifest 140-01..08-MANIFEST.tsv --full` -> exit 1:
  `removed=145 added=156 fail_to_pass=0 unexplained=5`
- Same command plus `--allow-added-class dev.kettle.plugin.KReflectRichSurfaceAcceptanceTest --allow-added-class dev.kettle.plugin.KReflectTypeAcceptanceTest` (the flag Plan 140-06 used for the same four cases) -> `removed=145 added=160 fail_to_pass=0 unexplained=1`.
- Emitter: `comm -23`/`comm -13` of `140-BEFORE-emitter.cases` vs `140-AFTER-emitter.cases`.

## Unexplained lines (plugin, raw command)

1. removed: `IrModuleExtractorTest#a hand-built declaration with a skipped parameter kind still forces isOutOfScope() [PASS]`
2. added: `KReflectRichSurfaceAcceptanceTest#the injected kotlin-reflect jar is a real kotlin-reflect file() PASS`
3. added: `KReflectRichSurfaceAcceptanceTest#the scalaOracle classpath carries no kotlin-reflect jar of its own() PASS`
4. added: `KReflectTypeAcceptanceTest#the KFunction fixture derives with no front-end diagnostics and no mapper-unsupported entries(Path) PASS`
5. added: `KReflectTypeAcceptanceTest#the KProperty fixture derives with no front-end diagnostics and no mapper-unsupported entries(Path) PASS`

## Classification

- Line 1: removed by commit d3324097 ("refactor: remove unsupported-construct categories Kettle never reports", not a Phase 140 commit), which deleted `KFunctionDecl.skippedParameterKinds`/`isOutOfScope` and the test that exercised them. Not a Phase 140 migration; no manifest row exists for it.
- Lines 2-5: the four Kotlin-side derive-only tests that Plan 140-06 split out of the KReflectRich/KReflectType migrations ("Kept as derive-only Kotlin", 140-06-SUMMARY). They are new case names in the Kotlin classes and are not factory cases; 140-06 recorded the same four as unexplained=4 without `--allow-added-class`. The plan's manifests carry no row for them, so the checker cannot match them.

## Waivers (orchestrator decision, not hidden passes)

1. KReflect derive-only cases (4 added lines, items 2-5): waived via the Plan 140-06 precedent `--allow-added-class dev.kettle.plugin.KReflectRichSurfaceAcceptanceTest --allow-added-class dev.kettle.plugin.KReflectTypeAcceptanceTest`. With the flag: `removed=145 added=160 fail_to_pass=0 unexplained=1`. They are PASS Kotlin cases that 140-06-SUMMARY lists as "Kept as derive-only Kotlin".
2. IrModuleExtractorTest removal (item 1): waived. Commit d3324097 (not a Phase 140 commit) removed `KFunctionDecl.skippedParameterKinds`/`isOutOfScope` from production (IrModuleExtractor.kt, KotlinDecls.kt, FunctionMapping.kt, ModuleMapping.kt, metadata-frontend extractors; `git show d3324097` diff lines delete `skippedParameterKinds`, and no live reference remains in `kettle-*/src`) and deleted the test that exercised it. Not a Phase 140 regression.
3. Ledger drift: see the ledger report below (38 stale entries), a follow-up finding only; ledgers not edited.

Net: every plugin removed/added line is a manifest migration, a documented kept-in-Kotlin case (waiver 1) or the foreign removal (waiver 2); FAIL->PASS 0; emitter fully explained.

## Arithmetic

Plugin (PASS/FAIL/SKIP): BEFORE (139-AFTER) 732/0/0 -> AFTER 746/0/0.
removed 146 (145 manifest-explained + 1 foreign, line 1), added 160 (156 explained factory/other + 4 kept-derive-only, lines 2-5), FAIL->PASS 0: 732 - 146 + 160 = 746. No FAIL, no SKIP, no duplicated case lines in either file.

Emitter (PASS/FAIL/SKIP): BEFORE (140-BEFORE-emitter) 746/0/0 -> AFTER 748/0/0.
removed 2 (`ArrowShapeGroundTruthTest#a method-level type parameter on a DEFDEF`, `AuxConstructorGroundTruthTest#a native case class with a defaulted parameter uses HASDEFAULT plus a DEFAULTGETTER-named method`, both rows of 140-09-MANIFEST.tsv), added 4 (only `TastyDumpFixtureFactoryTest` PASS: scala-arrow-extension-typeparam, scala-arrow-method-typeparam, scala-arrow-nested-class-type-projection, scala-auxctor-defaulted-case-class), FAIL->PASS 0: 746 - 2 + 4 = 748. Emitter diff fully explained.

Other test-file commits between the plan bases and the CI sha: d3324097 changed ContextParameterIrProbeTest, ExtensionReceiverIrProbeTest, IrModuleExtractorTest, ResultValueClassRuntimeRoundTripTest, UnsupportedFeatureSkipAcceptanceTest and support/KModuleNormalizer.kt (only the IrModuleExtractorTest removal changes the case list); a8feb552 and 9b216249 touch only `ARROW-COVERAGE-BASELINE.md`.

## FAIL->PASS list

None (0).

## Per-plan fixture counts (from the nine SUMMARYs)

| Plan | manifest rows | folders created | factory cases added | Kotlin cases removed |
|------|---------------|-----------------|---------------------|----------------------|
| 140-01 | 26 | 22 | 22 | 21 |
| 140-02 | 21 | 22 | 22 | 21 |
| 140-03 | 12 | 11 | 11 | 11 (rows migrated 11, stays-derive-only 1) |
| 140-04 | 35 | 13 | 13 | 13 |
| 140-05 | 21 | 17 | 17 | 16 |
| 140-06 | 21 | 19 | 19 | 17 |
| 140-07 | 32 | 32 | 32 | 29 |
| 140-08 | 29 | 20 | 20 | 17 |
| 140-09 | 3 | 4 | 4 | 2 |

Sums for 140-01..08: folders / factory cases 22+22+11+13+17+19+32+20 = 156 (the explained added plugin cases), Kotlin cases removed 21+21+11+13+16+17+29+17 = 145 (the explained removed plugin cases).

## Kotlin-line ledger report (report only, never edited)

Heuristic check (class file or `fun`/backtick method name no longer present in `kettle-compiler-plugin/src/test`) of `kettle-compiler-plugin/kotlin-line-exclusions/kt19..kt24.txt`:

111 entries 38 stale
kotlin-line-exclusions/kt19.txt | support.ArrowEmittedClasspathSmokeTest | class missing
kotlin-line-exclusions/kt19.txt | ContextParameterAcceptanceTest | class missing
kotlin-line-exclusions/kt19.txt | SuspendAbiConstructionAcceptanceTest#suspend fun triple(x) composes correctly with a non-empty ordinary param clause on a real JVM | class missing
kotlin-line-exclusions/kt19.txt | SuspendAbiConstructionAcceptanceTest#suspend fun greetString() String returns hi -- the reference-return differential half of SC3 | class missing
kotlin-line-exclusions/kt19.txt | SuspendAbiConstructionAcceptanceTest#SC4 scenario 2 -- a leading context parameter PLUS the trailing suspend continuation on the SAME function | class missing
kotlin-line-exclusions/kt19.txt | SuspendAbiConstructionAcceptanceTest#suspend fun answer() Int returns 42 on a real JVM via FutureContinuation | class missing
kotlin-line-exclusions/kt19.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-not-suspend -- suspend extension with own params composes receiver and ordinary clause | method missing
kotlin-line-exclusions/kt19.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-suspend-and-resumed -- a primitive-returning suspend extension genuinely suspends and resumes on another thread | method missing
kotlin-line-exclusions/kt19.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-not-suspend -- arity-0 suspend extension returns 42 and the Future is already complete | method missing
kotlin-line-exclusions/kt19.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-not-suspend -- context param, receiver and trailing continuation all on one function | method missing
kotlin-line-exclusions/kt19.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-suspend-and-resumed -- a reference-returning suspend extension with own params resumes with the real value | method missing
kotlin-line-exclusions/kt19.txt | ExpectActualDefaultAcceptanceTest | class missing
kotlin-line-exclusions/kt19.txt | ResultValueClassRuntimeRoundTripTest#Result receivers execute from a real Scala call | method missing
kotlin-line-exclusions/kt20.txt | support.ArrowEmittedClasspathSmokeTest | class missing
kotlin-line-exclusions/kt20.txt | ContextParameterAcceptanceTest | class missing
kotlin-line-exclusions/kt20.txt | SuspendAbiConstructionAcceptanceTest#suspend fun triple(x) composes correctly with a non-empty ordinary param clause on a real JVM | class missing
kotlin-line-exclusions/kt20.txt | SuspendAbiConstructionAcceptanceTest#suspend fun greetString() String returns hi -- the reference-return differential half of SC3 | class missing
kotlin-line-exclusions/kt20.txt | SuspendAbiConstructionAcceptanceTest#SC4 scenario 2 -- a leading context parameter PLUS the trailing suspend continuation on the SAME function | class missing
kotlin-line-exclusions/kt20.txt | SuspendAbiConstructionAcceptanceTest#suspend fun answer() Int returns 42 on a real JVM via FutureContinuation | class missing
kotlin-line-exclusions/kt20.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-not-suspend -- suspend extension with own params composes receiver and ordinary clause | method missing
kotlin-line-exclusions/kt20.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-suspend-and-resumed -- a primitive-returning suspend extension genuinely suspends and resumes on another thread | method missing
kotlin-line-exclusions/kt20.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-not-suspend -- arity-0 suspend extension returns 42 and the Future is already complete | method missing
kotlin-line-exclusions/kt20.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-not-suspend -- context param, receiver and trailing continuation all on one function | method missing
kotlin-line-exclusions/kt20.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-suspend-and-resumed -- a reference-returning suspend extension with own params resumes with the real value | method missing
kotlin-line-exclusions/kt20.txt | ResultValueClassRuntimeRoundTripTest#Result receivers execute from a real Scala call | method missing
kotlin-line-exclusions/kt21.txt | support.ArrowEmittedClasspathSmokeTest | class missing
kotlin-line-exclusions/kt21.txt | ContextParameterAcceptanceTest | class missing
kotlin-line-exclusions/kt21.txt | SuspendAbiConstructionAcceptanceTest#suspend fun triple(x) composes correctly with a non-empty ordinary param clause on a real JVM | class missing
kotlin-line-exclusions/kt21.txt | SuspendAbiConstructionAcceptanceTest#suspend fun greetString() String returns hi -- the reference-return differential half of SC3 | class missing
kotlin-line-exclusions/kt21.txt | SuspendAbiConstructionAcceptanceTest#SC4 scenario 2 -- a leading context parameter PLUS the trailing suspend continuation on the SAME function | class missing
kotlin-line-exclusions/kt21.txt | SuspendAbiConstructionAcceptanceTest#suspend fun answer() Int returns 42 on a real JVM via FutureContinuation | class missing
kotlin-line-exclusions/kt21.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-not-suspend -- suspend extension with own params composes receiver and ordinary clause | method missing
kotlin-line-exclusions/kt21.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-suspend-and-resumed -- a primitive-returning suspend extension genuinely suspends and resumes on another thread | method missing
kotlin-line-exclusions/kt21.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-not-suspend -- arity-0 suspend extension returns 42 and the Future is already complete | method missing
kotlin-line-exclusions/kt21.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-not-suspend -- context param, receiver and trailing continuation all on one function | method missing
kotlin-line-exclusions/kt21.txt | SuspendExtensionRuntimeRoundTripTest#SC2 did-suspend-and-resumed -- a reference-returning suspend extension with own params resumes with the real value | method missing
kotlin-line-exclusions/kt21.txt | ResultValueClassRuntimeRoundTripTest#Result receivers execute from a real Scala call | method missing
kotlin-line-exclusions/kt22.txt | support.ArrowEmittedClasspathSmokeTest | class missing
