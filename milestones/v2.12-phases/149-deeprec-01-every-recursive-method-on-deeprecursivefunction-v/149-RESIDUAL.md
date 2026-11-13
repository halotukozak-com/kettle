# Phase 149 residual rows (plan 149-13)

Evidence file: dispositions of every census row owned by plan 149-13, the independent second census pass, and the items outside Phase 149 scope. Row numbers and file:line are those of 149-CENSUS.md (line numbers there are as of the census HEAD 97b56927 and have drifted).

## Converted by plan 149-13 (nested-class axis, test support)

| census row | function | disposition |
|---|---|---|
| 37 | `classIn` local `search` (DifferentialSupport.kt) | converted: local `DeepRecursiveFunction<List<KClassDecl>, KClassDecl?>` closing over `simpleName` |
| 38 | `allClasses` local `flatten` (IrProbeSupport.kt) | converted: local `DeepRecursiveFunction<KClassDecl, List<KClassDecl>>`; `::flatten` became a lambda |
| 39 | `KModuleNormalizer.normalizeClass` | converted: private `normalizeClassFunction` plus `private val normalizeClass: KClassDecl.() -> KClassDecl = normalizeClassFunction.asExtension()` (protocol rule 7: private, 1-arity, no default/override/context) |

Depth tests: `DeepSupportRecursionTest` (DEPTH 20000 on `onSmallStack(262144)`), RED on the plain code, GREEN after.

## Keep rows owned by 149-13 (61)

All restated by re-reading the call; every reason is allowed shape (a) of the protocol (not recursive: the same-named call resolves to a different overload or type, or is a delegate). `ClassFileFacts.read` (kettle-testkit, row 269) delegates `read(Path)` to `read(ByteArray)`, a different overload; `ConsumerJarOracle.compile` (row 270) delegates to `ScalaOracle.compile`, a different object. Neither path returns to itself.

| row | file:line | function | reason |
|---|---|---|---|
| 244 | kettle-compiler-plugin/test/…/plugin/ValueClassMemberBridgeAcceptanceTest.kt:82 | readMethodStaticness | keep |
| 245 | kettle-compiler-plugin/test/…/plugin/fixture/PluginDeriveFixture.kt:103 | parse | keep |
| 246 | kettle-compiler-plugin/test/…/plugin/fixture/PluginDeriveFixture.kt:334 | parse | keep |
| 247 | kettle-compiler-plugin/test/…/plugin/support/KettleCompilation.kt:36 | compile | keep |
| 248 | kettle-compiler-plugin/test/…/plugin/support/KettleCompilation.kt:111 | run | keep |
| 249 | kettle-consumer/…/consumer/ConsumerMain.kt:15 | main | keep |
| 250 | kettle-consumer/test/…/consumer/MultiReleaseJarSupportTest.kt:50 | write | keep |
| 251 | kettle-gradle-plugin/…/gradle/consumer/KettleDerivedJarTransform.kt:72 | transform | keep |
| 252 | kettle-gradle-plugin/…/gradle/consumer/KettleDoctorTask.kt:36 | report | keep |
| 253 | kettle-gradle-plugin/…/gradle/consumer/KettleDoctorTask.kt:43 | printReport | keep |
| 254 | kettle-gradle-plugin/test/…/gradle/KettleGradlePluginFunctionalTest.kt:150 | build | keep |
| 255 | kettle-gradle-plugin/test/…/gradle/spike/ConsumerToolClasspathResolver.kt:18 | resolve | keep |
| 256 | kettle-gradle-plugin/test/…/gradle/spike/KettleDoctorCrossToolTest.kt:105 | runMill | keep |
| 257 | kettle-gradle-plugin/test/…/gradle/spike/LocalMavenRepoFixture.kt:135 | digest | keep |
| 258 | kettle-metadata-frontend/test/…/metadata/MetadataFixtures.kt:20 | classNodeOf | keep |
| 259 | kettle-tasty-emitter/test/…/emitter/GenericTypeAliasGroundTruthTest.kt:27 | compile | keep |
| 260 | kettle-tasty-emitter/test/…/emitter/ModuleFacadeRuntimeBackingTest.kt:50 | write | keep |
| 261 | kettle-tasty-emitter/test/…/emitter/Scala3ShapeGroundTruthTest.kt:45 | hashCode | keep |
| 262 | kettle-tasty-emitter/test/…/emitter/Scala3ShapeGroundTruthTest.kt:56 | compile | keep |
| 263 | kettle-tasty-emitter/test/…/emitter/Scala3TreePicklerTest.kt:53 | pickle | keep |
| 264 | kettle-tasty-emitter/test/…/emitter/fixture/ScalaExecFixture.kt:35 | parse | keep |
| 265 | kettle-tasty-emitter/test/…/emitter/fixture/TastyDumpFixture.kt:71 | parse | keep |
| 266 | kettle-tasty-emitter/test/…/emitter/fixture/TastyDumpFixture.kt:117 | run | keep |
| 267 | kettle-tasty-emitter/test/…/emitter/support/EmittedDependency.kt:21 | write | keep |
| 268 | kettle-tasty-emitter/test/…/emitter/support/EmittedDependency.kt:54 | write | keep |
| 269 | kettle-testkit/…/testkit/ClassFileFacts.kt:57 | read | keep |
| 270 | kettle-testkit/…/testkit/ConsumerJarOracle.kt:42 | compile | keep |
| 271 | kettle-testkit/test/…/testkit/ActualTypeAliasFixtureHygieneTest.kt:31 | render | keep |
| 272 | kettle-testkit/test/…/testkit/consumer/DerivedTastyLoadSweep.kt:167 | close | keep |
| 273 | kettle-testkit/test/…/testkit/consumer/MockkRealLibraryConsumerProofTest.kt:49 | assemble | keep |
| 274 | kettle-testkit/test/…/testkit/consumer/SqldelightRuntimeRealLibraryConsumerProofTest.kt:160 | compile | keep |
| 275 | kettle-testkit/test/…/testkit/consumer/SqldelightRuntimeRealLibraryConsumerProofTest.kt:163 | run | keep |
| 276 | kettle-testkit/test/…/testkit/consumer/TooNewMetadataVersionAssemblyTest.kt:98 | assemble | keep |
| 277 | kettle-testkit/test/…/testkit/fixture/ConsumerFixture.kt:85 | parse | keep |
| 278 | kettle-testkit/test/…/testkit/fixture/ConsumerFixture.kt:147 | run | keep |
| 279 | kettle-util/…/util/DeepRecursive.kt:9 | callRecursive | keep |
| 280 | kettle-util/…/util/DeepRecursive.kt:11 | callRecursive | keep |
| 281 | kettle-util/…/util/DeepRecursive.kt:40 | invoke | keep |
| 282 | kettle-util/…/util/DeepRecursive.kt:42 | invoke | keep |
| 283 | kettle-util/…/util/DeepRecursive.kt:48 | asExtension | keep |
| 284 | kettle-util/…/util/IO.kt:4 | print | keep |
| 285 | kettle-util/…/util/IO.kt:9 | print | keep |
| 286 | kettle-util/…/util/NonEmptyList.kt:14 | map | keep |
| 287 | kettle-util/…/util/NonEmptyString.kt:26 | chars | keep |
| 288 | kettle-util/…/util/NonEmptyString.kt:28 | codePoints | keep |
| 289 | kettle-util/…/util/NonEmptyString.kt:58 | substring | keep |
| 290 | kettle-util/…/util/NonEmptyString.kt:61 | replace | keep |
| 291 | kettle-util/…/util/NonEmptyString.kt:67 | replace | keep |
| 292 | kettle-util/…/util/NonEmptyString.kt:73 | substringAfterLast | keep |
| 293 | kettle-util/…/util/NonEmptyString.kt:79 | substringBeforeLast | keep |
| 294 | kettle-util/…/util/NonEmptyString.kt:85 | substringAfter | keep |
| 295 | kettle-util/…/util/NonEmptyString.kt:91 | substringBefore | keep |
| 296 | kettle-util/…/util/NonEmptyString.kt:97 | replaceFirstChar | keep |
| 297 | kettle-util/…/util/NonEmptyString.kt:100 | removeSuffix | keep |
| 298 | kettle-util/…/util/NonEmptyString.kt:103 | removePrefix | keep |
| 299 | kettle-util/…/util/NonEmptyString.kt:110 | removeSurrounding | keep |
| 300 | kettle-util/…/util/ZipFile.kt:16 | getInputStream | keep |
| 301 | kettle-util/…/util/ZipFile.kt:18 | getEntry | keep |
| 302 | kettle-util/…/util/ZipFile.kt:20 | getBytes | keep |
| 303 | kettle-util/…/util/ZipFile.kt:23 | getBytes | keep |
| 304 | kettle-util/src/testFixtures/kotlin/dev/kettle/util/AssertThrows.kt:11 | assertThrows | keep |

## Second census pass (after plans 149-03..12 landed)

Method, run on a worktree of master after plan 149-12 (plus the 149-13 conversion):
1. `149-census-seed.py` re-run (src/main, `fun` whose body calls its own name): 131 hits; 4 not in the census: `ClassFactsMatchers.kt` `shouldHaveMethod`, `shouldNotHaveMethod`, `shouldHaveField`, `shouldNotHaveField` (added by plan 150). Each is an `infix` overload delegating to the same-named two-argument overload (different signature, no path back): keep (a).
2. A new call-graph scan over every `.kt` file in the repository (src/main, src/test, src/testFixtures, fixture source sets; same-file name edges including `::name` references; cycle = function reaches itself): 33 hits not already census rows. Read each: 6 are the test-class-local helpers listed below (D5); the rest are name collisions or source text inside fixture string literals (`MethodBodyAcceptanceTest.classify/negativeLabel`, `SuspendOverloadRuntimeRoundTripTest.describe/fetch`, `ByteBody.create`), calls to a differently-typed function of the same name (`Scala3Matchers.describe` on a different receiver type, `MapperTestSupport.mapOne/fileWith`, `ConstructorDefaultMappingTest.classDef`, `ClassShapeAcceptanceTest.widen/narrow`, `ArrowConsumerProofTest.derived`, `CorruptedClassfileFixtureTest.derive`, `RequestBodyFixtureTest.classNode`, `ConsumerFixture.pass`, `PluginDeriveFixture.blankViolation`, `KettleGradlePluginFunctionalTest.runner`), or non-recursive calls (`FunctionMapping.computeDirectResultBridges`, `Scala3TreePickler.pickle` / `pickleClass` / `primaryConstructor`: `pickleClass` does not descend into nested classes, it is called once per `nestedClasses` entry from the already-converted `nestedObjectMembersFunction`). All keep (a). No new convert row.
3. Shape greps over the repository: `generateSequence` (all iterative walks over a `cause` chain or a fresh-name loop: IrModuleExtractor.kt:484, MetadataMemberExtractor.kt:204, FreshNames.kt:11, Scala3TypeMapping.kt:302, DerivedJarCache.kt:66, ModuleFacadeRuntimeBacking.kt:358, PlainAccessorRuntimeBacking.kt:62, plus test-side cause-chain walks): none recursive; `sequence {}` / `iterator {}`: none; hand-written `toString` / `equals` / `hashCode` in src/main: only the two converted `toString` bodies (KotlinDecls.kt:114, Scala3Tree.kt:138, both delegating to `DeepRecursiveFunction`s) and `AsmCode.kt` / `Type.kt` / `QualifiedRef.kt` / `UnsupportedFeature.kt` delegations to a differently-typed `toString`: keep (a).

Result: 0 new convert rows. Outcome is not BLOCKED-NEEDS-PLAN.

## Out of scope, user decision pending

D5: test-class-local recursive helpers (9), not converted, not edited:
- kettle-testkit/test/…/testkit/consumer/PermittedSubclassesRealLibraryTest.kt:23 walk [nested classes]
- kettle-compiler-plugin/test/…/plugin/InnerClassDifferentialTest.kt:158 rewrite [nested classes]
- kettle-compiler-plugin/test/…/plugin/SuspendClassMemberRuntimeRoundTripTest.kt:202 resolves [supertype chain]
- kettle-compiler-plugin/test/…/plugin/SuspendDetectionDifferentialTest.kt:174 search [nested classes]
- kettle-tasty-emitter/test/…/emitter/ClassLevelFBoundShapeAcceptanceTest.kt:36 descendants [tree children]
- kettle-metadata-frontend/test/…/metadata/ClassifierRefNormalizationTest.kt:30 search [nested classes]
- kettle-tasty-emitter/test/…/emitter/ClassLevelFBoundShapeAcceptanceTest.kt:38 render [tree children]
- kettle-tasty-emitter/test/…/emitter/SuspendOverloadShapeAcceptanceTest.kt:42 visit [tree children]
- kettle-tasty-emitter/test/…/emitter/SuspendOverloadShapeAcceptanceTest.kt:55 containsTag [tree children]

D6: compiler-generated data-class recursion (`equals`, `hashCode`, `copy`, `componentN`; hand-written `toString` of the two type-ref classes is converted):
- kettle-model Scala3Tree.kt: Scala3TypeRef.TopLevel, .TypeParam, .Nested (owner), .Alias (aliasExpansion) via typeArguments / owner / aliasExpansion; Scala3ObjectDef (nestedObjects / nestedClasses).
- kettle-model KotlinDecls.kt: KTypeRef (typeArguments, valueClassUnderlying), KTypeAbbreviation (typeArguments), KClassDecl (nested).
