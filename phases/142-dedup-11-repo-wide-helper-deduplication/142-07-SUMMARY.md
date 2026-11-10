# Phase 142 Plan 07: kettle-testkit proof helper deduplication Summary

Real-library proof helpers in kettle-testkit consolidated into `ProofTestSupport.kt`, `FixtureHygieneSupport.kt` and `DeriveWithEvidence.kt`; no test body, assertion or count changed.

## Commits

- 65f4e498 refactor(142-07): consolidate real-library proof helpers and evidence recorders

## Verdicts

| Group | Verdict | Target | Copies removed |
|-------|---------|--------|----------------|
| declarationNameOf (`removePrefix().substringBefore(' ')`) | CONSOLIDATE | ProofTestSupport.kt | 8 (Serialization, Exposed, Okio, Sqldelight, KtorClient, KotestAssertions, KotlinxIo, KotlinxSerializationJson) |
| declarationNameOf (after-last-dot body) | CONSOLIDATE as `declarationMemberNameOf` (not equivalent: extra `substringAfterLast('.')`) | ProofTestSupport.kt | 3 (KotlinxCollectionsImmutable, Atomicfu, KotlinLogging) |
| entryBytes (nullable) | CONSOLIDATE | ProofTestSupport.kt | 2 (ExtensionOperatorAlias, DerivedJarAssembly) |
| classBytesFromJar | CONSOLIDATE | ProofTestSupport.kt | 3 (Arrow, KotlinxHtml, ContextReceiverTypesMeasurement) |
| derive (reach fixture) | CONSOLIDATE as `deriveReachFixture(jar, stdlib, tmp)` | ProofTestSupport.kt | 3 (FidelityReach, ValueClass, InnerClass) |
| plainJarHasClass | CONSOLIDATE (takes the jar as a parameter) | ProofTestSupport.kt | 3 |
| derive (OkHttp) | CONSOLIDATE as `deriveOkHttp(jar, siblings, tmp)`; KDoc moved | ProofTestSupport.kt | 2 (OkHttp, RequestBody) |
| declaredTypeOf | CONSOLIDATE (takes `inspector` as first parameter) | ProofTestSupport.kt | 2 |
| classBytes | CONSOLIDATE | FixtureHygieneSupport.kt (new) | 2 |
| Evidence recorders | CONSOLIDATE body into `recordEvidence(dirProperty, ...)` | DeriveWithEvidence.kt | 9 bodies (RequestBody, MultiFile, QueryFacade, A1, Companion, Vararg, Corrupt, DefaultBridge, DataObject) |

Evidence file names and contents are unchanged (`<dir>/<baseName>-scala-<version>.txt`). The only observable difference is the missing-property error text, which no longer carries the old planning-ID suffixes.

## KEEP decisions

- KotlinxHtml `declarationNameOf` (R-DIVERGE): a different, regex-based body that handles two message shapes. It is kept, but renamed `htmlDeclarationNameOf` so it cannot clash with the shared internal function in the same package.
- MultiReleaseJarAssemblerProofTest `entryBytes` (R-DIVERGE): returns non-null and calls `error("$name not found in $jar")`, unlike the nullable shared one. It is not in files_modified and was left untouched.
- The nine `*Evidence` objects keep a one-line `record(...)` delegate and a `DIR_PROPERTY` const. `Evidence::record` bound references are used by `A1FixtureProofTest`, `DataObjectFixtureTest` and others, and each suite needs its own directory property. This is the single group the scan still reports (`record`, 9 x 103ch, "unexplained groups: 1"). It is a deliberate KEEP: only a delegate remains.
- SIM `derive` peers in other proof tests (Http4k, Moshi, Koin and so on) were left alone, as each wires a different library.

## Deviations from Plan

- Worked directly in the main tree and committed with an explicit pathspec, as the orchestrator instructed, rather than in a detached worktree with a temporary index.
- Files outside the plan's list were added, as the plan allows: `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` (the "+1" declarationNameOf copy) and the peer evidence files `A1Evidence`, `CompanionEvidence`, `VarargEvidence`, `CorruptEvidence`, `DefaultBridgeEvidence` and `DataObjectEvidence`.
- Unused imports (`ZipFile`, `Symbols`, `toKotlinList`, `Files`, `ScalaOracle`) were removed from the touched files.

## Unverified

- Compile: `:kettle-testkit:compileTestKotlin` could not run. `kettle-tasty-emitter` fails to compile because of another executor's in-progress edit (`PlainAccessorRuntimeBacking.kt`: unresolved `kotlinGetterName`), which is unrelated to this plan. Only static checks were done: a scan for unused imports, `git diff` review, and the group scan.
- CI run id and before/after JUnit totals: not recorded, because nothing was pushed. This is for the orchestrator to compare.
- IDE duplicate-fragment cross-check: not run, because the `idea` MCP server was unreachable (ECONNREFUSED). The per-file before/after table is UNMEASURED.

## Self-Check: PASSED
