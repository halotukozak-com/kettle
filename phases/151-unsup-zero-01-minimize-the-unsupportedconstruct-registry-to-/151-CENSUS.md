# Phase 151 census and frozen baselines

Measured at master `1dee3278` (read-only greps over the main tree, no Gradle). Line numbers are live at that
commit; re-grep before citing in a plan, lines drift. Raw grep output: scratchpad `p151-01-raise.txt`
(script `p151-01-census.sh`, same directory).

## Entries

`UnsupportedConstruct` (kettle-model `intermediate/UnsupportedFeature.kt`): **18 live entries** (research said 18; matches).
`ArrowModuleCompileSmokeTest` (lines 55 and 150) builds its known-label set from `UnsupportedConstruct.entries`, so an
entry is never removed by a lift plan.

Raise funnels: the mapper has exactly two sinks, `KotlinToScala3Mapper.refuse` (`:130`, `unsupported +=` at `:137`)
and `refuseAndAbort` (`:143`, `unsupported +=` at `:149`); `refuseAndAbortIfUnrepresentable` (`:154`) passes a
dynamic `info.construct` (`:160`) taken from `Scala3TypeMapping.UnrepresentableInfo`, and `FunctionMapping.kt:226`
passes a dynamic `receiverInfo.construct`. Both dynamic constructs originate at the literal sites in
`Scala3TypeMapping.kt` (`:239` VALUE_CLASS, `:246` APPLIED_GENERIC_TYPE, `:253` NESTED_TYPE_REFERENCE).
No other module constructs `UnsupportedFeature(` outside kettle-model and the two funnels.

Raise-site count: 39 literal code sites (43 `UnsupportedConstruct.<NAME>` lines in `src/main`, minus 4 comment or
KDoc-only lines: `KotlinDecls.kt:411`, `KotlinDecls.kt:445`, `IrModuleExtractor.kt:370`,
`OverloadCollisionResolution.kt:17`) plus the 2 dynamic pass-throughs. Research said "45 mapper raise sites";
see "Hit counts vs research".

Legend: raise sites are in `kettle-mapper/src/main/kotlin/dev/kettle/mapper/` unless prefixed. Bare-name uses in
`src/main` (`when` arms, imports): none found for any entry (every bare-name hit in `src/main` is a comment or an
unrelated English word, notably `OTHER`). Tests listed by file (and one line where there is a single hit);
all are `src/test/kotlin` unless prefixed `res:`.

| # | Entry (label; trackedAs) | Raise sites | Pinning tests / resources | docs |
|---|---|---|---|---|
| 1 | `APPLIED_GENERIC_TYPE` (applied generic type; v1 representability limit) | `Scala3TypeMapping.kt:246` | kettle-model `UnsupportedFeatureTest:51,62` (hand-built sample only); no mapper test | UNSUPPORTED_CONSTRUCTS.md:48,57 |
| 2 | `NESTED_CLASS` (nested class; v1) | `NestedClassRouting.kt:221` | mapper `UnsupportedFeatureRegistryTest:99-114`, `NestedObjectSealedChildTest:116-210`, `NestedClassMappingTest:322`, `NestedTypeReferenceRefusalAcceptanceTest:70`; testkit `DataObjectFixtureTest:119`, `Http4kConsumerProofTest:191`; model `UnsupportedFeatureMatchersTest:21-94` (sample value); compiler-plugin `UnsupportedFeatureSkipAcceptanceTest:22` (KDoc) | UNSUPPORTED_CONSTRUCTS.md:48,132,146-147; FEATURE_PARITY.md:351 |
| 3 | `NESTED_TYPE_REFERENCE` (nested-class type reference; v1) | `KotlinToScala3Mapper.kt:165` (cascade), `Scala3TypeMapping.kt:253` (non-identifier segment) | mapper `UnsupportedFeatureRegistryTest:79-92`, `TypeAliasMappingTest:124`, `ContextParameterMappingTest:96` | UNSUPPORTED_CONSTRUCTS.md:48,133 |
| 4 | `INNER_CLASS` (inner class; INNER-01) | `NestedClassRouting.kt:181` (reason from the inner refusal helper) | mapper `InnerClassMappingTest:182,220`; model `InnerClassDeclTest:37-47` (pins `"[inner class; tracked as INNER-01]"` at `:46` and `.label shouldBe "inner class"` at `:47`); emitter `InnerClassShapeAcceptanceTest`, `NestedClassShapeAcceptanceTest` (local vals named `INNER_CLASS`, not the enum) | UNSUPPORTED_CONSTRUCTS.md:48,134 |
| 5 | `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` (suspend function with a default-valued parameter; SUSPEND-02) | `FunctionMapping.kt:376` | mapper `SuspendMappingTest:188`; res: fixture `suspendabi-sc4-scenario-1-suspend-plus-default-argument-s/expected.warnings` (`greetDefault`, `SUSPEND-02`, `suspend function with a default-valued parameter`) | UNSUPPORTED_CONSTRUCTS.md:47,195 |
| 6 | `SUSPEND_VALUE_CLASS_COMPOUNDING` (suspend function with a @JvmInline value class parameter or return; SUSPEND-02) | `FunctionMapping.kt:395` | mapper `SuspendMappingTest:278,296,319`; compiler-plugin `SuspendExtensionRuntimeRoundTripTest:67,161` (comments); res fixtures `suspendabi-sc4-scenario-3-suspend-plus-value-class` (`addMeter`, `SUSPEND-02`), `suspendext-value-class-receiver-the-non-suspend-twin-now-a` and `-b` (`plusOneSuspend:`, `SUSPEND-02`), `suspendmember-value-class-class-member-a-suspend-member` (`lengthPlusOneSuspend`, `SUSPEND-02`) | UNSUPPORTED_CONSTRUCTS.md:47,194 |
| 7 | `REIFIED_TYPE_PARAMETER` (reified type parameter; FUTURE-01) | `FunctionMapping.kt:129` | compiler-plugin `ReifiedTypeParameterAcceptanceTest:15`, `KettleTastyPipelineTest:240`; res: `ARROW-COVERAGE-BASELINE.md:49`; res fixture `gensig-a-reified-declaration-is-refused-with-a/expected.warnings` (`nameOf`); testkit `KoinCoreRealLibraryConsumerProofTest:149`, `JacksonModuleKotlinRealLibraryConsumerProofTest:28`, `KotestAssertionsCoreRealLibraryConsumerProofTest:124-126`, `MockkRealLibraryConsumerProofTest:142` | UNSUPPORTED_CONSTRUCTS.md:47,58; FEATURE_PARITY.md:243,392,460,551 |
| 8 | `VALUE_CLASS` (@JvmInline value class; FUTURE-05) | `FunctionMapping.kt:278` (value-class vararg), `:362` (function + default param), `:409` (bare type-parameter return); `ClassDefMapping.kt:160` (generic value class); `Scala3TypeMapping.kt:239` (reference); `CompanionSynthesis.kt:286` (non-public ctor) | mapper `TypeAliasMappingTest:114`, `Scala3TypeMappingTest:498,621`, `ValueClassMappingTest:887`; compiler-plugin `ResultValueClassRuntimeRoundTripTest:72`; res: `ARROW-COVERAGE-BASELINE.md:62`; emitter `ValueClassRuntimeBackingSpecTest` (spec-kind name `VALUE_CLASS`, unrelated enum), `ValueClassMemberBridgeRuntimeBackingTest:180` | UNSUPPORTED_CONSTRUCTS.md:48,192,235 |
| 9 | `VALUE_CLASS_MEMBER_BRIDGE` (@JvmInline value class member with no instance-dispatchable form; VALCLASS-07) | `FunctionMapping.kt:146`, `:455` | compiler-plugin `ValueClassMemberBridgeAcceptanceTest:30`; emitter `ValueClassMemberBridgeRuntimeBackingTest:109,149,210` (spec-kind name); `RuntimeBackingPass.kt:423` (comment only) | UNSUPPORTED_CONSTRUCTS.md:47,193; FEATURE_PARITY.md:227 |
| 10 | `DEFAULT_ARGUMENT` (default argument; FIDELITY-01) | `ClassDefMapping.kt:297` (secondary ctor with a default), `OverloadCollisionResolution.kt:75` (overload erasure collision); comments: `IrModuleExtractor.kt:370`, `KotlinDecls.kt:411` | mapper `ConstructorDefaultMappingTest:185-262` (pins `"[default argument; tracked as FIDELITY-01]"` at `:208,241`), `DefaultArgumentMappingTest:297,370-394,627,698` (pin at `:394`); compiler-plugin `DefaultArgumentCollisionAcceptanceTest:52`; testkit `MockkRealLibraryConsumerProofTest:116,137`, `KotlinxHtmlRealLibraryConsumerProofTest:243`; res fixture `ctordefault-secondary-ctor-refused/expected.warnings` (`Labeled`, `Labeled.kt`, `[default argument; tracked as FIDELITY-01]`) | UNSUPPORTED_CONSTRUCTS.md:48,254; FEATURE_PARITY.md:268 |
| 11 | `TYPE_ALIAS` (type alias; v1) | `ModuleMapping.kt:504` | mapper `TypeAliasMappingTest:77,91`, `PlatformTypeAliasMappingTest:116`; compiler-plugin `TypeAliasExtractionTest:29` (comment); res: `ARROW-COVERAGE-BASELINE.md:79`; model `UnsupportedFeatureMatchersTest:47-57` (sample value) | UNSUPPORTED_CONSTRUCTS.md:48,59 |
| 12 | `UNNAMED_PACKAGE` (declaration in the default (unnamed) package; v1) | `ModuleMapping.kt:422` | mapper `UnsupportedFeatureRegistryTest:118,122` | UNSUPPORTED_CONSTRUCTS.md:47,278,288 |
| 13 | `NON_IDENTIFIER_NAME` (name that is not a plain identifier; v1) | `FunctionMapping.kt:161`, `:202` | mapper `ContextParameterMappingTest:106,116` | UNSUPPORTED_CONSTRUCTS.md:47,279,299 |
| 14 | `SEALED_HIERARCHY_NOT_EMITTABLE` (sealed hierarchy with an unemittable child; SEALED-01) | `ClassDefMapping.kt:330` | kettle-consumer `SealedRefusalTest:116-217`, `PermittedSubclassesDisagreementTest:124,151`; mapper `PermittedSubclassesPrecedenceTest:119-133`, `NestedObjectSealedChildTest:116-121`; testkit `DataObjectFixtureTest:120`, `Http4kConsumerProofTest:178,192`, `SqldelightRuntimeRealLibraryConsumerProofTest:137`; res fixture `sealed-a-hierarchy-with-a-nested-subclass-is-emitted/expected.warnings` (`exhaustiveness`, `Leaf`; not label-keyed) | UNSUPPORTED_CONSTRUCTS.md:48,135 |
| 15 | `MEMBER_NAME_COLLISION` (member name collision with a synthesized member; v1) | `ModuleMapping.kt:105,133,182,343,366,390`; `FunctionMapping.kt:231,435`; `CompanionSynthesis.kt:380`; `OverloadCollisionResolution.kt:38` (`:17` is KDoc) | mapper `CrossFileToplevelMergeTest:321-541`, `CompanionFactoryRelocationTest:266-421`, `DataClassMappingTest:226`, `OperatorAliasMappingTest:141-165`, `ValueClassMappingTest:1045`; model `UnsupportedFeatureMatchersTest:22-94` (sample value) | UNSUPPORTED_CONSTRUCTS.md:48,280 |
| 16 | `CLASS_LEVEL_APPLIED_FBOUND` (class-level applied type-parameter bound; BOUNDS-02 residual (v2)) | `FunctionMapping.kt:711` | mapper `ClassLevelFBoundNarrowingTest:27,158,183,211`, `EnclosingClassTypeParamBoundRefusalTest:228`; emitter `ClassLevelFBoundShapeAcceptanceTest:204`; testkit `Http4kConsumerProofTest:782,812`; res: `ARROW-COVERAGE-BASELINE.md:111` | UNSUPPORTED_CONSTRUCTS.md:48,98 |
| 17 | `FBOUNDED_METHOD_TYPE_PARAMETER` (f-bounded method type parameter; BOUNDS-02 residual (v2)) | `FunctionMapping.kt:739` | mapper `JvmErasureBoundsTest:134,143`, `EnclosingClassTypeParamBoundRefusalTest:197`, `FBoundedMethodTypeParamNarrowingTest:29,44,96`; res: `ARROW-COVERAGE-BASELINE.md:93`; `RuntimeBackingSpecBuilders.kt:695` (comment) | UNSUPPORTED_CONSTRUCTS.md:48,99 |
| 18 | `OTHER` (unsupported construct; v1) | `FunctionMapping.kt:266` (vararg not last), `:298` (primitive-element vararg); `CompanionSynthesis.kt:80` (empty enum class), `:122` (enum entry with a body) | model `UnsupportedFeatureTest:74-99` (sample value); compiler-plugin `UnsupportedFeatureSkipAcceptanceTest`, `IrModuleExtractorTest:447`; mapper `ExtensionOperatorAliasMapperTest:147`; the shape tests (`VarargMappingTest`) assert by message, not by the enum constant (the whole-word grep for `OTHER` finds them only through prose) | UNSUPPORTED_CONSTRUCTS.md:48,326 |

Pinned label and reason strings (verbatim, must survive until the lane lifts them):
`[default argument; tracked as FIDELITY-01]` (`ConstructorDefaultMappingTest:208,241`, `DefaultArgumentMappingTest:394`,
`DefaultArgumentCollisionAcceptanceTest:52`, fixture `ctordefault-secondary-ctor-refused`), `[inner class; tracked as INNER-01]`
(`InnerClassDeclTest:46`), `tracked as FIDELITY-01` on declaration `html` (`KotlinxHtmlRealLibraryConsumerProofTest:243`),
`SUSPEND-02` plus `suspend function with a default-valued parameter` (fixtures above), the generic regex
`; tracked as [^\]]+]$` plus label-in-`entries` check (`ArrowModuleCompileSmokeTest:58-60,150`).
Eight `expected.warnings` files exist in `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/`:
`ctordefault-secondary-ctor-refused`, `gensig-a-reified-declaration-is-refused-with-a`,
`sealed-a-hierarchy-with-a-nested-subclass-is-emitted`, `suspendabi-sc4-scenario-1-suspend-plus-default-argument-s`,
`suspendabi-sc4-scenario-3-suspend-plus-value-class`, `suspendext-value-class-receiver-the-non-suspend-twin-now-a`,
`suspendext-value-class-receiver-the-non-suspend-twin-now-b`, `suspendmember-value-class-class-member-a-suspend-member`.
Other pinned prose: `ARROW-COVERAGE-BASELINE.md` rows for `REIFIED_TYPE_PARAMETER` (`:49`), `VALUE_CLASS` (`:62`),
`TYPE_ALIAS` (`:79`), `FBOUNDED_METHOD_TYPE_PARAMETER` (`:93`), `CLASS_LEVEL_APPLIED_FBOUND` (`:111`).
docs summary table `UNSUPPORTED_CONSTRUCTS.md:47` ("Refused", 6 entries) and `:48` ("Partly refused", 12 entries) = 18.

## Runners

kettle-compiler-plugin fixture runner (test sources `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/`):
- Discovery: `PluginDeriveFixtureFactoryTest` (`@TestFactory fun \`plugin derive fixtures\``, one `DynamicTest` per folder of
  `src/test/resources/pluginDeriveFixtures/`; 418 folders at HEAD, 0 with the `unsup151` prefix yet).
- Execution: `object PluginDeriveFixtureRunner` (`PluginDeriveFixture.kt:423`), driven by `setup.properties`
  (`mode=new-plugin-derive` -> `PluginDeriveMode.IR_PLUGIN`; `mode=new-plugin-derive(derived-jar-mode)` -> `PluginDeriveMode.DERIVED_JAR`;
  `expect=success|compile-error|crash|runtime-error|compile-success` -> `PluginDeriveExpect`; optional `entryPoint`, `emitChecks`,
  `scalaOptions`, `arrowCore`, `description`; `kotlincArgs`/`jvmTarget` only in IR_PLUGIN mode with a single `.kt`).
- Support classes: `PluginDeriveEmitChecksTest` (named `emitChecks`, for example `no-runtime-backing-skips`),
  `PluginDeriveFixtureMatchers`, `PluginDeriveFixtureMatchersTest`, `PluginDeriveFixtureFactoryTest` itself (parser round-trips).
- Warning assertion: `expected.warnings` lines are substrings checked against `kettleWarnings` (IR_PLUGIN) or derived-jar warnings; in DERIVED_JAR mode `DerivedJar.skipped` is `derivedSkips`.

kettle-testkit proof classes (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/`), with the assertion or print a lift must touch:

| Library | Class | Count print / count assertion / marker |
|---|---|---|
| http4k-core | `Http4kConsumerProofTest` | grouped-by-construct evidence (`:162-170`, written to `DataObjectEvidence` file `31-02-http4k-mapper-unsupported`); `namedHierarchyRefusals.shouldBeEmpty()` (`:199`); NESTED_CLASS / SEALED filter (`:189-192`); `classRefusals` CLASS_LEVEL_APPLIED_FBOUND (`:781-812`); `d.skipped` "Query" decline-detector must be empty (`:395,471`); `MARKER:` strings at `:568,688,693,746,750,824` (gap markers, `MARKER:` prefixed messages) |
| kotlinx-html | `KotlinxHtmlRealLibraryConsumerProofTest` | prints `KOTLINX-HTML-SKIPPED` / `KOTLINX-HTML-UNSUPPORTED` (`:144-145`); `defaultSkips.shouldBeEmpty()` (`:157`); `htmlDefaultCollisions shouldHaveSize 2` (`:245`) |
| mockk | `MockkRealLibraryConsumerProofTest` | prints `MOCKK-SKIPPED`/`MOCKK-UNSUPPORTED` and `MOCKK-DSL-*` (`:94-98`); `headline.skipped.shouldBeEmpty()` (`:101`); `headlineVerifyConstructs`/`internalVerifyConstructs` forAll DEFAULT_ARGUMENT (`:116,137`); REIFIED filter (`:142`) |
| kotest-assertions-core | `KotestAssertionsCoreRealLibraryConsumerProofTest` | prints `KOTEST-ASSERTIONS-CORE-SKIPPED`/`-UNSUPPORTED` (`:97-99`); REIFIED_TYPE_PARAMETER refusal clue (`:124-126`) |
| okio | `OkioRealLibraryConsumerProofTest` | prints `OKIO-SKIPPED`/`OKIO-UNSUPPORTED` (`:91-93`); `mapperUnsupportedNames shouldNotContainAnyOf forbiddenMapperNames` (`:117`); primitive-vararg `of` refusal still expected (`:121-122`) |
| sqldelight-runtime | `SqldelightRuntimeRealLibraryConsumerProofTest` | prints `SQLDELIGHT-RUNTIME-SKIPPED`/`-UNSUPPORTED` (`:113-115`); `mapperUnsupportedNames shouldContainAll pinnedRefusals` (`:131`); `queryResultEntries` SEALED (`:134-137`); `Value` and `SqlDriver.addListener` refusals asserted present (`:224,411`) |
| ktor-server-core | `KtorServerCoreRealLibraryConsumerProofTest` | prints `KTOR-SERVER-CORE-SKIPPED`/`-UNSUPPORTED` (`:109-110`); routing-builder refusals (`:119-134`) |
| ktor-client-core | `KtorClientCoreRealLibraryConsumerProofTest` | prints `KMP-06-KTOR-SKIPPED`/`-UNSUPPORTED` (`:136-138`) |
| arrow-fx-coroutines | `ArrowFxCoroutinesRealLibraryConsumerProofTest` | prints `ARROWFX-SKIPPED`/`-UNSUPPORTED` (`:101-102`); `d.skipped.shouldBeEmpty()` (`:106`); `ExitCase`/`CountDownLatch` not refused (`:116`) |
| kotlinx-io | `KotlinxIoCoreRealLibraryConsumerProofTest` | prints `KOTLINX-IO-SKIPPED`/`-UNSUPPORTED` (`:101-103`); exact set `mapperUnsupportedNames.toSet() shouldBe` (`:123`) |
| clikt | `CliktRealLibraryConsumerProofTest` | prints `CLIKT-SKIPPED`/`CLIKT-UNSUPPORTED` (`:76-77`); `d.skipped.shouldBeEmpty()` (`:81`) |
| exposed-core | `ExposedCoreRealLibraryConsumerProofTest` | prints `EXPOSED-CORE-SKIPPED`/`-UNSUPPORTED` (`:99-101`) |

Observation for lift plans: only `Http4kConsumerProofTest` prints a per-construct grouping. Every other proof prints a flat
total plus (on failure) the rendered list; a "count dropped by exactly N, no other category moves" check therefore needs the
rendered lines grouped by their trailing `[label; tracked as X]`. A lift plan that needs a grouped baseline must add that
print inside its own task (a test edit, so it is a lift-plan action, not part of this evidence-only plan).

## Non-registry refusals

`MetadataDiagnostic(subject, reason, location)` (`kettle-metadata-frontend/.../MetadataDiagnostics.kt:6`; recorded through
`MetadataDiagnostics.skip`, `:24`) is separate from `UnsupportedConstruct`. Raise sites at HEAD:

| Kind | Raise site | Reason text |
|---|---|---|
| extension property | `MetadataMemberExtractor.kt:150` | `extension property (has a receiver type) is not representable here` |
| contextual property | `MetadataMemberExtractor.kt:157` | `contextual property (has context parameters) is not representable here` |
| non-declared member function / property kinds | `MetadataMemberExtractor.kt:80`, `:164` | `MemberKind.<kind> function|property, not a declared member` |
| annotation class / enum entry | `MetadataClassExtractor.kt:125` | `out of scope: ANNOTATION_CLASS/ENUM_ENTRY` |
| unhandled ClassKind | `MetadataClassExtractor.kt:142` | `unhandled ClassKind <kind>` |
| unresolved supertype classifier | `MetadataClassExtractor.kt:151` (not a resolvable Class reference), `:182` (unresolved on the classpath) | see left |
| unresolved nested class | `MetadataClassExtractor.kt:286` | `unresolved nested class on the classpath` |
| unresolved sealed subclass | `MetadataClassExtractor.kt:464` | `unresolved sealed subclass on the classpath` |
| module-level | `MetadataModuleExtractor.kt:88` (newer metadata version), `:118,129,152` (no SourceFile attribute), `:209` (unrecognized `@kotlin.Metadata` kind), `:214` (no `@kotlin.Metadata`) | see left |
| type mapper | `MetadataTypeMapperImpl.kt:278` (top-level TypeAlias classifier), `:291` (type-parameter id without a scope frame), `:354` (unresolved classifier on the classpath) | see left |

Follow-up candidate list for the closing plan, not Phase 151 lift work: extension properties (the largest real-library
blocker: ktor-server-core 31 per the committed sweep, clikt 7, okio 9, arrow-fx 1), unresolved supertype classifiers
(okio 3 including `kotlin/Cloneable`, `kotlin/Comparable`; sqldelight 1 `kotlin/Throwable`), annotation classes
(kotlinx-io 4 classes, arrow-fx 4).

## Baselines

Frozen `mapperUnsupported` counts before any lift. Source: committed Phase 132/133/134 evidence and
`docs/FEATURE_PARITY.md` (read at HEAD). No local derivation was run: `~/.kettle/consumer-cache` does not exist on
this machine, so every real-library proof would first download the library jars from Maven Central (6 libraries) while two
other executors share the Gradle daemon pool; the plan allows `UNMEASURED-locally` with the CI command in that case, and no
cell below is invented. "Evidence date" is the phase whose run printed the number; any later fix in an affected area makes
the number stale (flagged `STALE?`).

CI command that fills every `UNMEASURED-locally` cell (orchestrator's daily push; consumer cache cleared first):
`rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests '*MockkRealLibraryConsumerProofTest' --tests '*ArrowFxCoroutinesRealLibraryConsumerProofTest' --tests '*ExposedCoreRealLibraryConsumerProofTest' --tests '*Http4kConsumerProofTest' --tests '*KotlinxHtmlRealLibraryConsumerProofTest' --tests '*CliktRealLibraryConsumerProofTest' --info`
then read the `*-UNSUPPORTED:` lines and the rendered lists (the rendered list prints only on failure for several
classes; the recommended minimal addition, as a lift-plan test edit, is a `groupBy { it.construct }` print identical to the
one in `Http4kConsumerProofTest:162-170`).

| Library (jar) | Total `mapperUnsupported` | Per-category | Evidence |
|---|---|---|---|
| ktor-server-core (`ktor-server-core-jvm:3.6.1`) | 69 | REIFIED 25, SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING 24, DEFAULT_ARGUMENT 7, OTHER (vararg not last) 6, TYPE_ALIAS 3, NESTED_CLASS 2, NESTED_TYPE_REFERENCE 1, CLASS_LEVEL_APPLIED_FBOUND 1 (sum 69); front-end 34 (31 extension properties); skipped 0 | FEATURE_PARITY.md ktor bullet; 132-VERIFICATION.md |
| mockk (`mockk-jvm:1.14.11` headline) | 89 | UNMEASURED-locally (no committed split; headline names: `mockk<T>` REIFIED, `mockkClass` OTHER vararg-not-last, `verify` overloads DEFAULT_ARGUMENT); front-end 56, skipped 0. Sibling `mockk-dsl-jvm` (measurement only): 213 total, skipped 3 | 132-02-SUMMARY.md; CI command above |
| kotest-assertions-core (`kotest-assertions-core-jvm:6.2.6`) | 127 | OTHER primitive vararg 48, MEMBER_NAME_COLLISION 9, DEFAULT_ARGUMENT 5, VALUE_CLASS 4 plain, SUSPEND_VALUE_CLASS_COMPOUNDING 6 (also suspend), REIFIED_TYPE_PARAMETER 4 (two functions, each twice), TYPE_ALIAS 1, APPLIED_GENERIC_TYPE 1, OTHER vararg-not-last 1; the listed buckets sum to 79: the other 48 entries are not categorised in any committed file (UNMEASURED-locally for the remainder); skipped 2 | 133-EVIDENCE-kotest-assertions-core.md (line 253 `KOTEST-ASSERTIONS-CORE-UNSUPPORTED: 127`); FEATURE_PARITY.md |
| okio (`okio-jvm`, headline) | 22 | DEFAULT_ARGUMENT 12, VALUE_CLASS 7, SEALED_HIERARCHY_NOT_EMITTABLE 2, OTHER primitive vararg 1 (sum 22); front-end: 9 extension properties, 3 unresolved supertype classifiers | 133-EVIDENCE-okio.md (`mapperUnsupported (22)`); FEATURE_PARITY.md |
| sqldelight-runtime (`runtime-jvm:2.4.1`) | 11 | VALUE_CLASS (generic value class: 2 classes + `QueryResult.Value` property) 3, OTHER vararg-not-last 4, SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING 2, SEALED_HIERARCHY_NOT_EMITTABLE 1, REIFIED_TYPE_PARAMETER 1 (sum 11); front-end: unresolved `kotlin/Throwable` supertype 1 | 133-EVIDENCE-sqldelight-runtime.md (line 88); FEATURE_PARITY.md |
| arrow-fx-coroutines (`arrow-fx-coroutines-jvm:2.3.0`) | 44 | UNMEASURED-locally: no committed per-category count (the sweep states "most are suspend-with-default"; also NonEmptyList value-class mentions and 2 generic type aliases `RaiseHandler`, `Resource`); front-end 9 (errorOrNull extension property + 4 annotation classes), skipped 0 | 132-04-SUMMARY.md, 132-VERIFICATION.md; CI command above |
| kotlinx-io (`kotlinx-io-core-jvm:0.9.2`) | 3 | SEALED_HIERARCHY_NOT_EMITTABLE 3 (`Sink`, `Source`, `files.FileSystem`); front-end 9 diagnostics (4 annotation classes x2 + 1 `module-info`); skipped 0 | 133-EVIDENCE-kotlinx-io.md (`KOTLINX-IO-UNSUPPORTED: 3`) |
| clikt (`clikt-jvm:5.1.0`, headline `clikt-mordant-jvm`) | 8 | UNMEASURED-locally: no committed per-category split (8 entries across `CliktTesting.test`, `PromptOptions.prompt`, `SuspendingCliktCommand.test`); front-end 7 (extension properties `terminal`/`theme`), skipped 0 | 132-VERIFICATION.md F1; CI command above |
| http4k-core | UNMEASURED-locally | no committed total or split in any planning or docs file; the per-construct grouping is printed by `Http4kConsumerProofTest` (`:162-170`) and written to the `31-02-http4k-mapper-unsupported` evidence file during the CI run | CI command above |
| exposed-core (`exposed-core:1.6.0`) | UNMEASURED-locally, `STALE?` | last committed number is 76 `mapperUnsupported` / 25 skipped from v0.15 Phase 90 (before the v0.16 Phase 97 nested-type-reference fixes); FEATURE_PARITY.md names the still-refused `NESTED_CLASS` `object`/`enum class` members (`TableEngine`, `Dual`, `CharsetOption`, `TRUE`, `FALSE`, `MySQL`, `MariaDB`, `PostgreSQL`, `Oracle`, `H2MajorVersion`, `H2CompatibilityMode`) and `ForUpdateOption` sealed children | 90-GATE-EVIDENCE.md; FEATURE_PARITY.md:343-355; CI command above |
| kotlinx-html (`kotlinx-html-jvm:0.12.0`) | 85, `STALE?` | not categorised; v0.17 Phase 104 printed `KOTLINX-HTML-SKIPPED: 7`, `KOTLINX-HTML-UNSUPPORTED: 85`: 63 lines mention `kotlinx/html/`, 22 are FIDELITY-01 default-argument collisions rendered by bare name; 2 are the pinned `html` default collisions (`htmlDefaultCollisions shouldHaveSize 2`). Later phases touched this library, so a re-measure is needed before a drop-by-N check | 104-03-SUMMARY.md; test `KotlinxHtmlRealLibraryConsumerProofTest:245`; CI command above |

Corrections found while freezing (do not propagate): kotest's per-category list in committed prose sums to 79 of 127; the
kotest REIFIED entries are 4 (`shouldBeInstanceOf` and `shouldBeTypeOf`, each refused twice per the sweep).

## Hit counts vs research

| Item | Research | Measured at HEAD | Verdict |
|---|---|---|---|
| Entry count | 18 | 18 | matches |
| Mapper raise sites | "45" | 39 literal code sites + 2 dynamic pass-throughs (43 `src/main` lines incl. 4 comment-only) | research number differs; plans must key off the table above |
| `OverloadCollisionResolution.kt:17` listed as a MEMBER_NAME_COLLISION raise | listed | KDoc line; the code raise is `:38` | research cites a comment; ignore `:17` |
| Line numbers for every other raise site cited in research (`FunctionMapping`, `ClassDefMapping`, `ModuleMapping`, `CompanionSynthesis`, `NestedClassRouting`, `Scala3TypeMapping`, `KotlinToScala3Mapper`) | as listed | identical | no drift |
| ktor-server-core 69, okio 22, sqldelight 11, kotlinx-io 3, mockk 89, clikt 8, arrow-fx 44, kotest 127 | from FEATURE_PARITY | same totals (committed evidence agrees) | matches |
| arrow baseline "method-level ~9" for FBOUNDED_METHOD_TYPE_PARAMETER | order of magnitude, 2026-08 vintage | no live measurement | stale; treat as unmeasured |
| `MEMBER_NAME_COLLISION` research "five unrelated causes" | five | 10 literal code sites across ModuleMapping (6), FunctionMapping (2), CompanionSynthesis (1), OverloadCollisionResolution (1) plus the dynamic receiver path | consistent (many sites, five causes) |
| Bare-name `src/main` uses (`when`, imports) | not stated | none for any entry | the closing plan need only edit qualified sites |
