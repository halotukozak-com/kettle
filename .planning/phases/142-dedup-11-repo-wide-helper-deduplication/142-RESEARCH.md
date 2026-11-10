# Phase 142: DEDUP-11 - Repo-Wide Helper Deduplication - Research

**Researched:** 2026-11-10 (read-only; scans re-run fresh at HEAD 1e94db79, no Gradle/sbt run)
**Domain:** test-source (and a few production) helper deduplication, Kotlin multi-module Gradle build
**Confidence:** HIGH for the candidate list and file:line anchors (tool output); MEDIUM for each verdict until the
executor re-reads the bodies (every plan starts by re-running the scan filter and diffing bodies).

## Summary

Fresh scan (`142-near-duplicate-scan.py`, same extractor as `142-duplicate-scan.py`): 2757 functions, **172 exact
groups** (6 only inside Kotlin raw strings), 107 near groups (6 kind LIT, 101 kind SIM). The 124/254 snapshot is
stale in both directions: other phases already moved some helpers (for example `CollisionClasspathHelpers.kt`
and `ZipCollisionHelpers.kt` exist in `kettle-testkit` test sources but six collision tests still carry private
copies).

**The headline number is mostly fixture data.** Of 166 non-raw exact groups, 79 sit (all or partly) in
`src/test/resources/pluginDeriveFixtures/**/*.kt` or `examples/**`. Those are Kotlin *source text of fixtures*
(each folder must compile alone, and `examples/` must stay standalone), not helpers. Verdict KEEP for the whole
class (reason R-FIXTURE, section 4). Real helper groups (both occurrences under `src/test/kotlin` or
`src/main/kotlin`, in 2+ files): **87 groups, 178 redundant copies**.

Primary recommendation: consolidate per module into a test-source support file (the module's own
`src/test/kotlin/.../support` or an existing helper file), because most groups never cross a module edge. Only
one cross-module candidate class (fixture `discover`/setup-properties loader) has a legal shared home
(`kettle-testkit/src/main`, reachable from `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin`
tests). Everything else cross-module is KEEP with a reason.

## 1. Module edges (verified in each `build.gradle.kts`)

| Module (test scope) | Can reach |
|---|---|
| `kettle-testkit` test | testkit `src/main` (ClassFileFacts, ScalaOracle, ...), util, model, mapper, tasty-emitter, metadata-frontend, consumer, runtime, asm-tree, kotlin-metadata-jvm |
| `kettle-compiler-plugin` test | testkit main, metadata-frontend, runtime, consumer |
| `kettle-tasty-emitter` test | testkit main, mapper, metadata-frontend, consumer |
| `kettle-gradle-plugin` test | testkit main, util, consumer-support (impl), model |
| `kettle-consumer` test | `testFixtures(kettle-util)` ONLY (no testkit) |
| `kettle-metadata-frontend` test | model, util, fixture jars from testkit via Gradle configurations ONLY (no testkit classes) |
| `kettle-mapper` test | model, util only |
| `kettle-consumer-support` test | util only |
| `kettle-testkit` **main** | model, util, tasty-query, asm. NOT asm-tree, NOT mapper/emitter/consumer |

Consequences: ClassNode-tree helpers cannot live in testkit main (no asm-tree) - and they are DEDUP-10's
(`classNodeOf`, `metadataAnnotation`, `reconstructMetadataAnnotation`), excluded here. `kettle-consumer`,
`kettle-mapper`, `kettle-metadata-frontend` can only share with themselves or via `kettle-util` testFixtures
(currently one file, `AssertThrows.kt`, which the WIP branch deletes).

## 2. Inputs and exclusions

- **WIP branch `wip/main-tree-dirty-2026-11-10`** (= `stash@{0}`, base `2f662c87`, 73 files): contains the
  `ScalaVersions` -> `ScalaVersion` rename, deletion of `kettle-util/src/testFixtures/.../AssertThrows.kt`,
  `ClassFileFacts.kt` and `RuntimeBackingSpecTest.kt` edits mixed with IDE reformatting. **Input only: not applied,
  not cherry-picked by any plan here.** Two interactions: (a) if the AssertThrows deletion later lands, `kettle-util`
  testFixtures becomes empty, so no plan places a new helper there; (b) `RuntimeBackingSpecTest.kt` is not a
  scan candidate (no duplicate group names it), so no overlap with plan 03/04 files.
- **Phase 136 / DEDUP-10** owns `classNodeOf` (6), `ClassNode.metadataAnnotation` (5), `ClassNode.reconstructMetadataAnnotation` (3);
  listed in section 4 as KEEP-OWNED. New copies beyond Phase 136's list: none found (the six `classNodeOf` sites are
  `MetadataFixtures.kt:21`, `MetadataReader.kt:33` plus four testkit tests, matching `136 deferred-items.md`).
- **Phases 138-140 wrappers** (`consumerResult`, `consumerResultWithoutWerror`, `compileConsumer`, `ScalaOracle.compile`
  wrappers such as `compile` in `ContextParameterAcceptanceTest:110` / `ArrowExtensionFunctionAcceptanceTest:36`): excluded,
  the FIXTURE migration deletes them.
- **File overlap with 138-140** (`files_modified` of their PLANs): ~84 `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/*.kt`
  files plus `fixture/PluginDeriveFixture.kt`, and in `kettle-tasty-emitter` only `ArrowShapeGroundTruthTest.kt` and
  `AuxConstructorGroundTruthTest.kt`. All other modules have zero overlap. Plans touching overlapping files are
  wave 2 (the whole phase starts after Phase 140 per the roadmap; re-diff `files_modified` against the landed
  140 commits before editing, and re-run the scan: a file Phase 140 deleted drops out of its group).

## 3. Placement rules used for every verdict

1. Production already has the helper in the same module and it is reachable: reuse it (none found for test copies;
   the only production-vs-production pairs are inside `kettle-tasty-emitter/src/main`).
2. Same module, test-only: one `internal` top-level function in a `support/` (or existing helper) file of that test source set.
3. Cross-module, test-only: `kettle-testkit/src/main` only if every caller depends on testkit main AND the body needs only
   testkit-main dependencies; else KEEP with reason.
4. Never widen a module's production API (`public`/`internal` in `src/main`) to serve a test (rules out
   `DerivedJarAssembler.writeJarDeterministically` sharing).
5. No Gradle edits unless a verdict says so (none do).
6. Source comments: no GSD phase/plan/ID citations, minimal prose (repo comment-hygiene rule). Behavior-preserving:
   no test body, assertion, name, or `@Test` count changes.

## 4. Candidate groups and verdicts

Notation: `T:` = `src/test/kotlin/dev/kettle/<pkg>/`, `M:` = `src/main/kotlin/dev/kettle/<pkg>/`; copies x N.
"size" = normalized characters. Plan column = which `142-NN-PLAN.md` executes it.

### 4.1 kettle-mapper (plan 01) - CONSOLIDATE

| Group | Copies | Files (file:line) | Target |
|---|---|---|---|
| `fileWith` (124ch, LIT variant `"Fixture.kt"` vs `"Inner.kt"`) | 13 exact + 1 LIT | `T:mapper/CompanionHandleMappingTest.kt:28`, `UnsupportedFeatureRegistryTest.kt:33`, `KotlinToScala3MapperTest.kt:32`, `InternalNestedInterfaceAcceptanceTest.kt:16`, `ClassLevelFBoundNarrowingTest.kt:23`, `EnumMappingTest.kt:26`, `DataClassMappingTest.kt:28`, `NestedObjectSealedChildTest.kt:33`, `SealedMappingTest.kt:26`, `NestedClassMappingTest.kt:39`, `NestedTypeReferenceRefusalAcceptanceTest.kt`, +2 more (re-list with scan), `InnerClassMappingTest.kt:31` (the `"Inner.kt"` variant) | new `kettle-mapper/src/test/kotlin/dev/kettle/mapper/support/MapperTestSupport.kt`: `internal fun fileWith(vararg classes: KClassDecl, fileName: String = "Fixture.kt")`; `InnerClassMappingTest` passes `fileName = "Inner.kt"` only if the name is asserted, else uses the default |
| `mapOne` (225ch) | 4 exact + 1 SIM (`AbstractPropertyTargetNameTest.kt:33`) | `KotlinToScala3MapperTest.kt:34`, `EnumMappingTest.kt:28`, `DataClassMappingTest.kt:30`, `SealedMappingTest.kt:28` | same file; the SIM copy stays if it differs in more than literals |
| `mapAlias` (196ch) | 2 | `TypeAliasMappingTest.kt:31`, `PlatformTypeAliasMappingTest.kt:29` | same file |

Risk: `fileWith` currently `private` inside each class; the support function must be an extension-free top-level so call sites
need only an import. `mapped()` (used by `mapOne`) must also be reachable: check it is not itself a private copy.

### 4.2 kettle-metadata-frontend / consumer-support / consumer (plan 02)

| Group | Files | Verdict |
|---|---|---|
| `classNamed` (159ch) x2 | `T:metadata/DataEnumSealedExtractionTest.kt:29`, `PermittedSubclassesExtractionTest.kt:21` | CONSOLIDATE into existing `T:metadata/MetadataFixtures.kt` |
| `metadataCarryingClassBytes` (199ch) x2 | `kettle-consumer-support/src/test/.../consumer/support/KettleDoctorReportTest.kt:197`, `KotlinJarClassifierTest.kt:187` | CONSOLIDATE into new `kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/ClassFileFixtures.kt` (package `dev.kettle.consumer.support`; confirm the package of both tests) |
| `classBytesFromJar` x4 incl. `MetadataFixtures.kt:74` | metadata-frontend vs testkit | metadata-frontend copy moves to kettle-util testFixtures with the testkit ones (plan 12, section 4.11); the 3 testkit copies are plan 06 |

### 4.3 kettle-tasty-emitter production (plan 03) - CONSOLIDATE (behavior-preserving, `internal`)

| Group | Files | Target |
|---|---|---|
| `ByteArrayOutputStream.writeShort` (105ch), `.writeInt` (167ch) | `M:emitter/classfile/CompanionClassWriter.kt:116,121`, `KettleClassFileWriter.kt:66,71` | keep the `KettleClassFileWriter.kt` definitions as `internal` extension functions; `CompanionClassWriter` deletes its private copies |
| `MethodVisitor.throwIndexOutOfBounds` (474ch) | `M:emitter/classfile/CaseClassRuntimeBacking.kt:138`, `EnumRuntimeBacking.kt:50` | move to the existing shared `classfile` helper file the two already import from, or a new `classfile/BytecodeEmitters.kt` (executor checks existing sibling helper files first) |
| `kotlinGetterName` (198ch), `startsWithIsPrefix` (120ch) | `M:emitter/classfile/PlainAccessorRuntimeBacking.kt:43,57`, `RuntimeBackingSpecBuilders.kt:1258,1263` | keep one, `internal`, in the file with fewer dependents; delete the other |
| `lengthFramed` (142ch), `buffer` (141ch) | `M:emitter/pickle/Scala3TreePickler.kt:1673,1679`, `ClassPickler.kt:105,111` | keep the `ClassPickler.kt` pair as `internal`; delete the `Scala3TreePickler.kt` pair. Risk: `Scala3TreePickler.kt` has a pending `defDef` split (backlog D.2/D.3): touch only the two tail functions, no reordering |

Production dedup is exactly the "production already defines it" rule; pickled TASTY and emitted classfile bytes must stay
byte-identical (existing emitter tests are the guard; CI only).

### 4.4 kettle-tasty-emitter tests (plan 04; contains the only emitter files overlapping 138-140)

CONSOLIDATE, all in one new `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstQueries.kt` (AST helpers) and
`.../support/RuntimeBackingTestSupport.kt` (class loading / bytecode helpers):

| Group | Copies | Files |
|---|---|---|
| `AstNode.child` (78) | 4 | `T:emitter/AbstractFlagGroundTruthTest.kt:54`, `AuxConstructorGroundTruthTest.kt:106`*, `Scala3TreePicklerTest.kt:1075`, `ArrowShapeGroundTruthTest.kt:202`* |
| `AstNode.childrenWith` (85) | 3 | `AbstractFlagGroundTruthTest.kt:56`, `AuxConstructorGroundTruthTest.kt:108`*, `ArrowShapeGroundTruthTest.kt:204`* |
| `AstNode.hasFlag` (71) | 3 | `AbstractFlagGroundTruthTest.kt:58`, `Scala3TreePicklerTest.kt:1077`, `ArrowShapeGroundTruthTest.kt:206`* |
| `flatTags` (171) / `visit` (72) | 4 / 4 | `AuxConstructorGroundTruthTest.kt:85,88`*, `ClassLevelFBoundShapeAcceptanceTest.kt:36,39`, `Scala3TreePicklerTest.kt:188,190`, `ArrowShapeGroundTruthTest.kt:169,171`* |
| `visit` (120, different body) | 2 | `SuspendOverloadShapeAcceptanceTest.kt:39`, `ArrowShapeGroundTruthTest.kt:183`* |
| `AstNode.clauseTags` (170), `AstNode.paramFlagTags` (101) | 2 each | `SuspendOverloadShapeAcceptanceTest.kt:49,54`, `Scala3TreePicklerTest.kt:311,430` |
| `descendants` (104), `render` (285) | 2 each | `AuxConstructorGroundTruthTest.kt:96,98`*, `ClassLevelFBoundShapeAcceptanceTest.kt:34,47` |
| `pickled` (245) | 2 | `AbstractFlagGroundTruthTest.kt:48`, `Scala3TreePicklerTest.kt:1068` |
| `openEmitter` (94) | 3 | `MinimalClassRoundTripTest.kt:22`, `TastyHeaderVersionTest.kt:25`, `TastyEmitterTest.kt:28` |
| `openStdlib` (78) | 2 | `ClassPicklerTest.kt:25`, `stdlib/StdlibSymbolsTest.kt:19` |
| `classLoader` (148) / (135) | 2 / 2 (+3 SIM) | `OperatorAliasRuntimeBackingTest.kt:40`, `classfile/InlineBodyTransplantRuntimeBackingTest.kt:28` / `EnumRuntimeBackingTest.kt:192`, `CaseClassRuntimeBackingTest.kt:163` |
| `writeUnit` (151) | 2 (+2 SIM) | `EnumShapeAcceptanceTest.kt:196`, `CaseClassShapeAcceptanceTest.kt:195` |
| `instructionsOf` (1011) | 2 (+3 SIM) | `classfile/DirectBoxBridgeRuntimeBackingSpecTest.kt:51`, `ValueClassErasureBridgeRuntimeBackingTest.kt:241` |
| `isStaticMethod` (660) | 2 | `ValueClassMemberBridgeRuntimeBackingTest.kt:398`, `ValueClassErasureBridgeRuntimeBackingTest.kt:312` |

`*` = file overlaps Phase 138-140 `files_modified` (ArrowShapeGroundTruthTest, AuxConstructorGroundTruthTest) - this plan is wave 2 and
re-diffs them against HEAD first. SIM variants (`writeUnits` x9, remaining `classLoader`/`instructionsOf`/`writeUnit`
shapes) are listed in 4.9, not forced.

### 4.5 kettle-testkit collision tests (plan 05) - CONSOLIDATE (finish an existing consolidation)

Seven files: `KotestOkioSqldelightKotlinxIoCollisionTest.kt`, `AllLibrariesCollisionTest.kt`,
`Community2AllEightCollisionTest.kt`, `JsonReflectiveLibrariesCollisionTest.kt`,
`CollectionsLoggingHtmlKoinCollisionTest.kt`, `Wave1CollisionTest.kt`, `CoroutinesDatetimeCollisionTest.kt` (all
`T:testkit/consumer/`).

| Group | Copies | Anchors | Target |
|---|---|---|---|
| `filesFor` (251) | 7 | lines 40/62/40/42/39/60/56 in the files above | move to `CollisionClasspathHelpers.kt` (exists) as `internal fun collisionFilesFor(systemProperty)` (caller-side wording of the `error(...)` message stays identical) |
| `selectHeadline` (213) | 7 | 44/67/45/46/43/65/61 | same file |
| `artifactKey` (199) / `dedupeByHighestVersion` (196) | 6 / 6 | 16/18/19/18/17/18 and 23/25/28/25/24/25 | **already exist** as `collisionArtifactKey` / `collisionDedupeByHighestVersion` in `CollisionClasspathHelpers.kt`: delete the private copies, switch callers |
| `kettleRuntimeJar` (not a function, ignore) | - | - | - |

`filesFor`/`selectHeadline` are `private` members of each test class; the move turns them into file-level `internal` functions taking the same parameters.

### 4.6 kettle-testkit proof tests (plan 06) - CONSOLIDATE

| Group | Copies | Anchors (`T:testkit/consumer/`) | Target |
|---|---|---|---|
| `declarationNameOf` (102) | 8 | `SerializationCoreRealLibraryConsumerProofTest.kt:20`, `ExposedCoreRealLibraryConsumerProofTest.kt:19`, `OkioRealLibraryConsumerProofTest.kt:22`, `SqldelightRuntimeRealLibraryConsumerProofTest.kt:25`, `KtorClientCoreRealLibraryConsumerProofTest.kt:17`, `KotestAssertionsCoreRealLibraryConsumerProofTest.kt:23`, `KotlinxIoCo...` +1 | new `T:testkit/consumer/ProofTestSupport.kt` `internal fun declarationNameOf(message: String): String`; its KDoc says "copied per the per-file convention" - the doc moves with it, convention sentence deleted |
| `declarationNameOf` (178, different body) | 3 | `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt:19`, `AtomicfuRealLibraryConsumerProofTest.kt:19`, `KotlinLoggingRealLibraryConsumerProofTest.kt:21` | same file, named `declarationNameOfSkipMessage` only if the bodies truly differ semantically; else unify after reading both |
| `derive` (205) | 3 (+ 12 SIM) | `FidelityReachProofTest.kt:41`, `ValueClassConsumerProofTest.kt:41`, `InnerClassConsumerProofTest.kt:38` | same file |
| `derive` (230) | 2 | `OkHttpConsumerProofTest.kt:65`, `RequestBodyConsumerProofTest.kt:111` | same file |
| `plainJarHasClass` (138) | 3 | `FidelityReachProofTest.kt:48`, `ValueClassConsumerProofTest.kt:48`, `InnerClassConsumerProofTest.kt:45` | same file |
| `record` (385; LIT variants x7 more) | 3 (+9 LIT) | `RequestBodyEvidence.kt:25`, `MultiFileEvidence.kt:30`, `QueryFacadeEvidence.kt:22`; LIT peers `CompanionEvidence.kt:21`, `VarargEvidence.kt:22`, `CorruptEvidence.kt:21`, `A1Evidence.kt:24`, `DefaultBridgeEvidence.kt:21`, `DataObjectEvidence.kt:23` | `DeriveWithEvidence.kt` (exists); the LIT peers differ only by string literals, make a `record(evidenceName, ...)` with the literal as parameter |
| `declaredTypeOf` (310) | 2 | `MonomorphicActualTypeAliasConsumerProofTest.kt:140`, `ActualTypeAliasConsumerProofTest.kt:132` | same file |
| `classBytes` (129) | 2 | `T:testkit/ActualTypeAliasFixtureHygieneTest.kt:15`, `SkewFixtureHygieneTest.kt:65` | new `T:testkit/FixtureHygieneSupport.kt` |
| `entryBytes` (90) | 2 | `ExtensionOperatorAliasProofTest.kt:57`, `DerivedJarAssemblyTest.kt:17` | `ProofTestSupport.kt` |
| `classBytesFromJar` (136) | 3 testkit copies | `ArrowConsumerProofTest.kt:95`, `KotlinxHtmlRealLibraryConsumerProofTest.kt:81`, `ContextReceiverTypesMeasurementTest.kt:44` | `ProofTestSupport.kt`; the 4th copy (`MetadataFixtures.kt:74`) stays (R-EDGE) |

DEDUP-10 sites (`classNodeOf`, `metadataAnnotation`, `reconstructMetadataAnnotation`) in these files stay untouched (KEEP-OWNED).

### 4.7 kettle-gradle-plugin (plan 07) - CONSOLIDATE

| Group | Copies | Anchors (`T:gradle/...`) | Target |
|---|---|---|---|
| `compareStructure` (1109) + `compilerArgs` (431) | 2 each | `KettleKmpGroundTruthTest.kt:256,65` vs `support/KmpGroundTruthSupport.kt:54,17` | delete the test-class copies, call the `support/KmpGroundTruthSupport.kt` ones (cheapest, largest win) |
| `write` (112) | 7 | `support/KettleSampleProject.kt:175`, `KettleKmpSampleProject.kt:199`, `KettleConsumerSampleProject.kt:303`, `spike/SbtScratchProject.kt:274`, `SbtPluginFixture.kt:293`, `MillPluginFixture.kt:559`, `MillScratchProject.kt:115` (+1 SIM `kettle-consumer/.../MultiReleaseJarSupportTest.kt:49` KEEP, R-EDGE) | new `support/ProjectFiles.kt` `internal fun Path.writeText...`-style helper named after the body (executor reads the body first) |
| `fail` (77) | 5 | `spike/SbtPluginCacheNoOpTest.kt:55`, `MillPluginCacheNoOpTest.kt:72`, `MillPluginHostileNeighborTest.kt:102,263`, `SbtPluginHostileNeighborTest.kt:296` | `spike/ExternalLauncher.kt` or new `spike/SpikeAsserts.kt` |
| `listCacheJars` (192), `deleteRecursively` (171) | 2 each | `SbtPluginCacheNoOpTest.kt:230,235`, `MillPluginCacheNoOpTest.kt:248,253` | `spike/CacheNoOpSupport.kt` |
| `findArtifactUnder` (242) | 2 | `SbtHostileNeighborProbeTest.kt:202`, `SbtPluginHostileNeighborTest.kt:389` | `spike/BspProbeSupport.kt` (exists) or new `HostileNeighborSupport.kt` |
| `buildDir` (129), `publishArrowGlue` (526) | 2 each | `SbtPluginFixture.kt:34,279` vs `MillPluginFixture.kt:38,517` | shared `spike/ToolFixtureSupport.kt` |
| `devKettleListing` (270) | 2 | `SbtPluginFixture.kt:111`, `MillPluginPurityTest.kt:359` | same |
| `run` (211) | 2 (+4 SIM) | `MillPluginSubstitutionTest.kt:52`, `MillBspExportProbeTest.kt:47` | `MillPluginFixture.kt` if it already exposes `run` (SIM `MillPluginFixture.kt:110`), else `ToolFixtureSupport.kt` |
| `sbt` (135) | 2 | `SbtZincRecompileSetProbeTest.kt:335`, `SbtBspExportProbeTest.kt:47` | `SbtPluginFixture.kt` / `BspProbeSupport.kt` |

Gradle-plugin tests are slow external-tool probes (sbt/mill): no local run; CI only.

### 4.8 kettle-compiler-plugin (plans 08, 09; ALL overlap 138-140: wave 2, after 140)

CONSOLIDATE targets are new files under `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/` (the directory does not exist yet; `fixture/` is the Phase-138 runner and is not touched by plan 08).

| Group | Copies | Anchors (`T:plugin/`) | Target (`support/`) |
|---|---|---|---|
| `assertClassesEqual` (296), `search` (171), `classIn` (399), `renameFunction` (496), `normalizeStandaloneClass` (226 / 215), `compileOnce` (480, LIT) | 5,5,3,3,3+2,2 (+LIT 5) | `DifferentialEquivalenceTest.kt:167,185,184,211,205,56`, `InnerClassDifferentialTest.kt:136,169,181,55`, `DataEnumSealedDifferentialTest.kt:130,139,138,170,155,51`, `FidelityReachDifferentialTest.kt:125,133,149,49`, `NestedClassifierDifferentialTest.kt:130,139,138,177,162,55` | `DifferentialSupport.kt` |
| `IrModuleFragment.allFunctions` (266), `List<IrSimpleFunction>.named` (201), `captureIrModule` (352), `IrType.qualifiedName` (197) | 3,3,2(+2 SIM),2 | `ExtensionReceiverIrProbeTest.kt:37,42,29,52`, `ContextParameterIrProbeTest.kt:49,54,36,64`, `VarargIrProbeTest.kt:35,41,29,48` | `IrProbeSupport.kt` |
| `allClasses` (225), `flatten` (166) | 3,3 | `InnerClassIrProbeTest.kt:111,113`, `InterfaceDelegationProbeTest.kt:106,108`, `InnerClassExtractionTest.kt:25,26` | `IrProbeSupport.kt` |
| `execClasspath` (122) | 3 | `ArrowOptionAcceptanceTest.kt:50`, `ArrowEitherAcceptanceTest.kt:36`, `ArrowIorAcceptanceTest.kt:34` | `ArrowTestSupport.kt` |
| `compiledMembers` (1475), `maskFor` (100) | 2 each | `DefaultArgumentGroundTruthTest.kt:48,149`, `ConstructorDefaultGroundTruthTest.kt:72,220` | `DefaultGroundTruthSupport.kt` |
| `readMethodStaticness` (501) | 2 | `JvmStaticObjectMemberAcceptanceTest.kt:68`, `ValueClassMemberBridgeAcceptanceTest.kt:87` | `ClassFileReadSupport.kt` (+ LIT `readJarEntryBytes` `JvmStaticObjectMemberAcceptanceTest.kt:137`, `NothingErasureAcceptanceTest.kt:68`) |
| `shapeFixture` (124) | 2 | `WhenOverSealedAcceptanceTest.kt:33`, `SealedHierarchyAcceptanceTest.kt:35` | `SealedFixtureSupport.kt` |
| `run` (690), `callSites` (802) | 4, 2 | `SuspendExtensionRuntimeRoundTripTest.kt:133`, `SuspendClassMemberRuntimeRoundTripTest.kt:181,260`, `SuspendAbiConstructionAcceptanceTest.kt:135`, `SuspendOverloadRuntimeRoundTripTest.kt:161,235` | `SuspendRoundTripSupport.kt` |
| `find` (188, 3 copies, one in `examples/`) | 2 real | `InterfaceDelegationAcceptanceTest.kt:68`, + peer | re-check: if the other copy is in `examples/` KEEP (R-FIXTURE) |
| **EXCLUDED (138-140 wrappers)** `compileConsumer` (393) x5 (Suspend*), `consumerResult` (250), `consumerResultWithoutWerror` (240), `compile` (321) | - | `SuspendExtensionRuntimeRoundTripTest.kt:117`, ... , `ExtensionAcceptanceTest.kt:42,54`, `ExtensionAmbiguityAcceptanceTest.kt:88,100` | not touched; the closing scan must list whichever of these 140 did not delete as KEEP-OWNED-BY-140 |

Source-set caveat: besides the default `test` source set, this module has `testKt19..22` per-Kotlin-line source sets reusing these sources
(`kettle-compiler-plugin/build.gradle.kts`, `kotlin-line-exclusions/kt*.txt`). A new `support/` file must be included by every one of them
(check how `srcDir`s are wired) and must compile on the oldest line (1.9): no newer-Kotlin-only syntax in the new files; kotlin-line
exclusion ledgers name classes, not helpers, so they stay valid.

### 4.9 Cross-module fixture infrastructure (plan 09; touches `PluginDeriveFixture.kt`, so wave 2)

| Group | Copies | Anchors | Verdict |
|---|---|---|---|
| `discover` (243) | 3 (+1 SIM) | `kettle-tasty-emitter/T:emitter/fixture/ScalaExecFixture.kt:109`, `kettle-testkit/T:testkit/fixture/ConsumerFixture.kt:364`, `kettle-compiler-plugin/T:plugin/fixture/PluginDeriveFixture.kt:626` (SIM `TastyDumpFixture.kt:242`) | CONSOLIDATE into new `kettle-testkit/src/main/kotlin/dev/kettle/testkit/FixtureDirectories.kt` (`fun discoverFixtureDirs(root: Path): List<Path>`): body uses only `java.nio.file`, so it fits testkit main; all four callers reach testkit main (ConsumerFixture is testkit's own test set) |
| `require` (137, local closure over `props`/`setupFile`) | 4 | `ScalaExecFixture.kt:37`, `TastyDumpFixture.kt:75`, `ConsumerFixture.kt:87`, `PluginDeriveFixture.kt:104` | CONSOLIDATE as `class SetupProperties(setupFile: Path)` with `fun require(key)` in the same new testkit main file; call sites replace the local `fun require` with `val setup = SetupProperties(setupFile)` + `setup.require(...)`; error message text unchanged |
| `fail` (SIM 4 variants) | - | `ScalaExecFixture.kt:83`, `TastyDumpFixture.kt:129`, `ConsumerFixture.kt:245`, `PluginDeriveFixture.kt:507` | KEEP: each closes over its own result type (R-DIVERGE) |

Open decision (see section 7): testkit main gaining a second fixture helper file is in policy ("test-only helpers use a testkit location").

### 4.10 KEEP verdicts with reasons

| Reason code | Meaning | Groups |
|---|---|---|
| R-FIXTURE | Kotlin source text of a fixture; must stay self-contained (folder fixture compiled in isolation, `examples/` standalone) | all 79 groups with an occurrence under `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/**` or `examples/**` (`area`, `read`, `greet`, `sum3`, `resize`, `middleDefault`, `tag`, `Cfg`, `multi*`, `triple`, `fmt`, `total`, `bar`, `two`, `render`, `describe`, `label`, ...) and the `KettleKmpSampleProject.kt` embedded `greet`/`standard`/`format` |
| R-EDGE | no legal shared home without a forbidden module edge or new production API | ONLY `writeJarDeterministically` x2 (see 4.11); the `write` SIM in kettle-consumer `MultiReleaseJarSupportTest.kt:49` is a different body, not an exact group |
| R-DIVERGE | looks alike, closes over different types/state | `fail` x4 fixture runners; `Box.described`/`greetTwo`/`hi` LIT (fixture strings inside raw literals); `derive` SIM peers (21 variants, each wires a different library); `fixture` SIM x20 |
| KEEP-OWNED (DEDUP-10, Phase 136) | | `classNodeOf` x6, `ClassNode.metadataAnnotation` x5, `ClassNode.reconstructMetadataAnnotation` x3 |

> Update 2026-11-10: Phase 136 was reopened with plans 136-04/136-05, which must land before Phase 142's closing scan (142-13); after 136-05 these three names are consolidated and the KEEP-OWNED (Phase 136) row above is expected to be empty. DEDUP-09 (URLClassLoader sites) is closed by 136-04.
| KEEP-OWNED-BY-140 | wrappers deleted by Phases 138-140 | `compileConsumer`, `consumerResult`, `consumerResultWithoutWerror`, `compile` x2 |

Near-duplicates (101 SIM groups): single-linkage similar-by-name families (`writeUnits` x9, `doc`/`derived` x6, `compile` LIT x2, `deriveRecording` x4, `entryBytes`, ...) are
recorded, not forced. Only the 6 LIT groups (`fileWith`, `record`, `compileOnce`, `Box.described`, `IrType.qualifiedName`, `greetTwo`/`hi`/`readJarEntryBytes`)
are pure literal variation; the three non-fixture ones (`fileWith`, `record`, `compileOnce`) are folded into 4.1/4.6/4.8, `readJarEntryBytes` into 4.8. SIM
families with a clear parameterizable shape (`writeUnits`/`writeUnit` in te tests, `derive` in testkit) are listed in the closing KEEP table with reason
R-DIVERGE unless the executor of plan 04/06 shows they differ only in literals.

### 4.11 Decisions of 2026-11-10 (user) and the writeJarDeterministically investigation

- **`sha256` x3 and `classBytesFromJar` (metadata-frontend + testkit): CONSOLIDATE (plan 12).** New `kettle-util/src/testFixtures/kotlin/dev/kettle/util/Digests.kt` (`sha256`) and `JarEntries.kt` (`classBytesFromJar`, built on `dev.kettle.util.ZipFile` from util main); `testImplementation(testFixtures(project(":kettle-util")))` added to `kettle-tasty-emitter`, `kettle-testkit`, `kettle-metadata-frontend` (kettle-consumer already has it). The two files keep testFixtures non-empty if the WIP deletion of `AssertThrows.kt` ever lands. testFixtures variants are skipped from publication in `kettle-util/build.gradle.kts`, so no published API grows.
- **`writeJarDeterministically` x2: no clean legal merge; the single remaining KEEP-R-EDGE.** Facts: `kettle-consumer/M:consumer/DerivedJarAssembler.kt:172` is `private` inside a production `object`; the other is `private` inside the testkit throwaway `kettle-testkit/T:testkit/consumer/DerivedJarAssembler.kt:79`, whose KDoc says it only composes mapper + emitter + `TastyAttributionPass` over a hand-built `KModule`. Options checked: (1) make the production function `internal`: invisible across Gradle modules; (2) make it public in `kettle-consumer`: widens a published module's API for a test (forbidden by success criterion 2); (3) deterministic-zip writer in `kettle-util` main: `kettle-util` is a published dependency of the plugin artifacts, so new production API; (4) `kettle-util` testFixtures: unreachable from `kettle-consumer` main; (5) testkit assembler delegating to production: `assembleFromModule(KModule, ...)` is private and the public `assemble` extracts the model itself from a jar, so delegation needs a new cross-module seam; (6) JDK/stdlib: no deterministic zip writer. Conclusion: KEEP, reason R-EDGE, one row in `142-KEEP.tsv`; revisit only if production exposes an assembly seam for other reasons. (Note: the copies are also byte-identical in the `explode` step, 152-170 vs testkit step 2, but that is a loop inside larger functions, not a function group.)

## 4.12 IDE duplicate-fragment cross-check

**Why:** `142-group-check.py` hashes whole function bodies, so it cannot see repeated fragments INSIDE functions (identical ASM instruction sequences, repeated `when` blocks, repeated filter/skip loops). IntelliJ's inspection "Duplicated code fragment" (weak warning, reported with the fragment length) finds them and is reachable through the MCP tool `mcp__idea__lint_files`.

**Method (static, IDE-based; not CI):**
1. Call `mcp__idea__lint_files` on a list of Kotlin files, batches of at most 6-10 files, large files singly.
2. Read ONLY the "Duplicated code fragment" problems (file, line range, length, partner). Ignore everything else: unresolved Scala/tasty/tastyquery ERRORs are IDE false positives.
3. `timedOut: true` with empty problems means NOT measured, never clean: retry that file alone; if it still times out, record UNMEASURED.
4. Per plan: lint the plan's touched files before and after; the count per file must not grow and the targeted fragments must disappear. Closing plan 13 Task 4 sweeps src/main (all modules) and src/test (touched modules) into `142-IDE-DUPLICATES.tsv`; the phase fails that task only for a remaining fragment without a verdict.

**Seeds already found by hand (kettle-tasty-emitter/src/main), with verdicts:**

| Fragment | Where | Verdict | Plan |
|---|---|---|---|
| IndexOutOfBoundsException throw block (18 lines) | `classfile/CaseClassRuntimeBacking.kt:139`, `classfile/EnumRuntimeBacking.kt:51` | CONSOLIDATE: it IS the `MethodVisitor.throwIndexOutOfBounds` group of 4.3 | 03 Task 1 |
| `val ready = spec.valueClassErasureForwarders / valueClassMemberBridges ... filterNot ... mapNotNull { when (resolve) { Backed / Skipped -> skipped += reason } }` (15 lines) | `classfile/ValueClassErasureBridgeRuntimeBacking.kt:152`, `classfile/ValueClassMemberBridgeRuntimeBacking.kt:150` | CONSOLIDATE: one internal generic resolve-and-partition helper in the classfile package (order of filterNot, resolve and skipped appends preserved) | 03 Task 3 |
| `val skipped = mutableListOf<String>()` + `filter { verify(...) ; skipped += reason }` (8 lines) | `classfile/DirectBoxBridgeRuntimeBacking.kt:355`, `classfile/OperatorAliasRuntimeBacking.kt:139` | CONSOLIDATE: internal `filterVerified(items, skipped, verify)` helper | 03 Task 3 |
| `val receiverText = when (receiverSource) {...}` (12-14 lines, twice) | `classfile/RuntimeBackingSpecCodec.kt:125` and `:168` | CONSOLIDATE: one private function mapping `DefaultReceiverSource` to its `RECEIVER_*` token in the same file | 03 Task 3 |
| `val out = ByteArray(entries.sumOf ...)` | `pickle/NameTableWriter.kt:108` | partner unknown until linted: consolidate if identical modulo names, else KEEP R-DIVERGE with first differing line | 03 Task 3 |

Not covered by plans 01-12 beyond these seeds: any fragment the sweep reports in other modules; those get a verdict in the closing table (consolidate in the closing task only if small and same-module, otherwise KEEP with reason). Refactors follow the extract-helper-with-zero-behavior-change discipline: no change to emitted bytes, side-effect order, exception types/messages, or visibility beyond `internal`.

## 5. Tooling for execution and the closing gate

- Scan: `python3 -I -B .planning/phases/142-dedup-11-repo-wide-helper-deduplication/142-near-duplicate-scan.py <repo-root> <out.json>`
  (JSON: `exact[]` with `name,size,occ[{path,line,raw}]`; `near[]` with `kind`). The closing plan adds
  `142-closing-check.py` that loads that JSON and fails on any exact group with 2+ distinct files where every
  occurrence is under `src/test/kotlin` or `src/main/kotlin`, not raw, and not matched by a row of
  `142-KEEP.tsv` (columns: name, size, reason code, justification, file list). Resource/examples/raw occurrences are excluded by the script itself (R-FIXTURE).
- No local Gradle/sbt (user rule). Behavior evidence: GitHub CI JUnit totals per touched module, BEFORE from the
  run on the commit preceding the first 142 commit, AFTER from the final run; pass/fail/skip equal.
  Pre-push static gates per task: `git diff --stat`, scan filter, `grep` of removed private helper names.

## 6. Pitfalls

- A helper copy that is `private` inside a class and uses class state (a `@TempDir`, a property): not byte-identical in reality; the scan hashes the body text only. Executor diffs the real bodies, then confirms every free identifier resolves at file level.
- Name clashes: moving `visit`, `child`, `classLoader`, `run`, `write` to file-level `internal` names collides with same-named members in other test classes of the module; import with a more specific name when shadowing happens (compile-checked in CI).
- Extension receiver imports: a moved `AstNode.child` is only visible where imported; each former user needs `import dev.kettle.emitter.support.child`.
- Same-package `internal` helpers across Gradle `testKt19..22` source sets: see 4.8 caveat.
- Concurrent writers: BACKLOG notes live IDE/external writers on the main tree; executors edit in their own worktree and commit via explicit paths (protocol in each PLAN).

## 7. Open questions

1. RESOLVED (user 2026-11-10: yes): the second testkit-main file `FixtureDirectories.kt` is in plan 11.
2. RESOLVED (user 2026-11-10): `sha256` and `classBytesFromJar` consolidate into kettle-util testFixtures (plan 12); `writeJarDeterministically` stays the single documented R-EDGE KEEP (4.11).
3. Per user ordering decision (2026-11-10), plans 04, 09, 10, 11 (anything touching kettle-compiler-plugin or its overlapping files) carry `blocked_until: Phase 140 closed` and re-diff first; plans 01-03, 05-08, 12 may run earlier. Plan 13 (closing) needs all.
