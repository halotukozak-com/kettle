# B: test-suite cost and module graph (read-only audit, 2026-11-13)

Method: read every kettle-*/build.gradle.kts, settings.gradle.kts, root build.gradle.kts, buildSrc, ci.yml, docs/CI.md, gradle.properties; parsed the JUnit XML left in */build/test-results/. No Gradle run. "Unsure" items are listed at the end.

## 1. Real module dependency graph

Notation: `main` = implementation/api, `test` = testImplementation, `tf(x)` = testFixtures(project(x)), `fx` = consumes a kettle-testkit fixture jar through a `project(path, configuration=...)` dependency, `tool` = buildSrc `kettleConsumerTool()` (a project dependency on :kettle-consumer used by a DeriveKettleJar task), `pub` = must be published to build/kettle-test-repo before the test task runs.

Adjacency (module -> what it needs):
- kettle-util: nothing (testFixtures only)
- kettle-model: main util; test tf(util)
- kettle-mapper: main model, util; test tf(util), tf(model)
- kettle-metadata-frontend: main model, util; test tf(util), tf(model); fx testkit (toy, toyOld, core, dataEnumSealed, nestedClassifier, reach, dataObject, companion, actualTypeAlias)
- kettle-tasty-emitter: main model, util; test testkit, mapper, metadata-frontend, consumer, tf(model), tf(util); testFixtures api testkit; fx testkit (extContext); own fixture sourceset mutableObjectFixture
- kettle-consumer: main util, metadata-frontend, mapper, tasty-emitter; test tf(util), tf(consumer-support); fx testkit (dataEnumSealed, extContext, signed, mrjar, plainOnly)
- kettle-consumer-support: main util; test (own tf)
- kettle-compiler-plugin: main util, model, mapper, tasty-emitter; test testkit, metadata-frontend, runtime, consumer, tf(model), tf(util), tf(tasty-emitter); also Scala oracle jars + 6 frozen kotlin-compiler/kctfork lines
- kettle-gradle-plugin: main model, consumer-support; test testkit, util, tf(consumer-support); fx testkit (dataEnumSealed, arrowGlue, zincBumpV1/V2); test task `dependsOn` pub of model, util, mapper, tasty-emitter, compiler-plugin, gradle-plugin, consumer, metadata-frontend, consumer-support
- kettle-testkit: main model, util; test mapper, tasty-emitter, metadata-frontend, consumer, runtime, tf(util); produces ~30 fixture jars (own sourcesets, some compiled by real out-of-process kotlinc 1.9/2.0/2.1/2.4 via JavaExec) and Maven Central probe configurations (~35 real libraries, pinned)
- kettle-runtime (Scala 3 source, Kotlin tests only): no project main dep (guarded "standalone"); tool -> kettle-consumer (deriveStdlibJar runs before test)
- kettle-coroutines-runtime: main runtime; test testkit; tool -> kettle-consumer (deriveCoroutinesJar)
- buildSrc: no project deps; supplies DeriveKettleJar, KettleGradleHelpers, KettleKtlint. A buildSrc change invalidates configuration + every module's classpath -> run everything.

Cycle-looking but legal: emitter main -> none of testkit; testkit test -> emitter; emitter test -> testkit/consumer; consumer main -> emitter.

Reverse-dependency closure (what must be tested when X changes; "T" = tests only, no production edge):
- util: ALL 12 modules.
- model: model, mapper, frontend, emitter, consumer, compiler-plugin, testkit, runtime(T via consumer tool), coroutines-runtime(T), gradle-plugin. (Not util, consumer-support.)
- mapper: mapper, consumer, emitter, compiler-plugin, testkit, runtime(T), coroutines-runtime(T), gradle-plugin(pub).
- metadata-frontend: frontend, consumer, emitter(T), compiler-plugin(T), testkit(T), runtime(T), coroutines-runtime(T), gradle-plugin(pub).
- tasty-emitter: emitter, consumer, compiler-plugin, testkit(T), runtime(T), coroutines-runtime(T), gradle-plugin(pub).
- consumer: consumer, emitter(T), compiler-plugin(T), testkit(T), runtime, coroutines-runtime, gradle-plugin(pub).
- consumer-support: consumer-support, consumer(T), gradle-plugin. Production closure is only gradle-plugin; consumer/compiler-plugin/etc. are not rebuilt by it except through consumer's tf use.
- testkit (main or fixtures or test resources): testkit, frontend, emitter, consumer, compiler-plugin, coroutines-runtime, gradle-plugin.
- runtime: runtime, coroutines-runtime, compiler-plugin(T), testkit(T). (runtime is NOT in the gradle-plugin pub list; it is only published in the CI showcase job.)
- compiler-plugin: compiler-plugin, gradle-plugin(pub).
- gradle-plugin: itself (plus its nested-build inputs, see 2).
- coroutines-runtime: itself.

Consequence: anything at or below mapper/frontend/emitter/consumer/model/util hits compiler-plugin (default test + 6 testKtNN) and gradle-plugin, which are 90%+ of runtime. The module graph alone gives almost no savings for core changes; savings come from changes confined to leaves (gradle-plugin, consumer-support, coroutines-runtime, compiler-plugin, docs, examples, scripts).

## 2. Non-obvious edges a pure Gradle graph misses

- Version pins: gradle.properties (kettleKotlinVersion, kettleKotlinLine19..24Version, kettleScalaPushLegs/LtsVersion/LatestVersion), gradle/libs.versions.toml (kctfork per line, tastyCore, tastyQuery, kotlinMetadataJvm, junit/kotest/asm), settings.gradle.kts (pluginManagement reads kotlinVersion), root build.gradle.kts (group/version -SNAPSHOT, publishableModules), buildSrc/**, gradle/wrapper. Any of these -> run everything. Note: libs.versions.toml is currently dirty in the working tree.
- compiler-plugin test inputs: `-Dkettle.{core,dataEnumSealed,nestedClassifier,reach}Fixture.srcDir` point at kettle-testkit/src/<x>Fixture/kotlin (declared as task inputs) -> testkit fixture source edits invalidate compiler-plugin tests. Also `kotlin-line-exclusions/kt19..kt24.txt` (ledger) drive which tests run per line; src/compatKt19, compatKt20, compatKt24, compatPre22, compatIrType*, compatPluginId* are per-line source dirs.
- compiler-plugin src/test/resources/pluginDeriveFixtures: 760 expected.check folders + setup.properties (811 total) read by PluginDeriveFixtureFactoryTest (dynamic test factory, 628 tests, ~140 s on the default line, repeated in every testKtNN). src/test/resources/arrow = vendored arrow sources.
- testkit src/test/resources/consumerFixtures: fixture folders read by ConsumerFixtureFactoryTest (and setup.properties/expected.check). Real-library proofs resolve ~35 pinned Maven Central jars (resolvableProbe configs) -> need network/mirror but not a Kettle module.
- kettle-gradle-plugin tests run real nested builds: GradleRunner (KettleSampleProject fixture), real `sbt publish`, real Mill, scala-cli, coursier. They publish 9 modules into build/kettle-test-repo first. They read kettle-sbt-plugin/** and kettle-mill-plugin/** (NOT in settings.gradle.kts; SbtPluginFixture/MillPluginFixture copy them) -> those two directories are test inputs of :kettle-gradle-plugin:test but invisible to Gradle's graph. Launchers via -PsbtLauncher/-PmillLauncher/-PscalaCliLauncher. kmpNativeProbe excluded in CI.
- kettle-gradle-plugin ShadowMavenRepoProbeTest, ToolFixtureSupport, SpikeHarnessSmokeTest, LocalMavenRepoFixture reference repo-relative paths (`../`, examples/, docs/ style strings); I did not read each to find which exact external file they open. See unsure list.
- kettle-consumer-support KotlinJarClassifierTest and kettle-metadata-frontend overrideFixture/collectionSupertypeFixture/staticOnlyObjectFixture sourcesets are module-local (no external reads found).
- examples/: NOT in settings.gradle.kts, NOT read by any Gradle test (grep of kettle-*/src/test found no examples/ file reads). Only CI job `showcase` (feature-showcase, publishes 9 modules then scala-cli) and manual scripts (examples/*/run.sh, consumer-showcase/verify.sh, coroutines-showcase) consume them. consumer-showcase, coroutines-showcase and arrow-showcase are not run by CI at all.
- docs/: read by the `lint` job (docs/COMPATIBILITY.md must mention every version in gradle.properties; checks `3-next`). No Gradle test reads docs/ (no hits found). .planning is not read by tests.
- .github/scripts/scala_legs.py (+ test_scala_legs.py) reads gradle.properties; `matrix` and `lint` jobs. ci.yml currently has no paths-ignore.
- Per-job overlap in current CI: `build` compiles all; test-plugin = compiler-plugin:test; test-kt = 6 legs testKtNN; test-gradle-plugin; test-rest = `build -x` those two (so also runs consumer-support/purity gates, runtime, coroutines-runtime, testkit, ...); showcase. Each x 3 Scala legs (3.3.9, 3.9.0, next); lint x primary legs.

## 3. Timings (existing JUnit XML; staleness matters)

XML exists, but each task directory holds a different date, so it is not one coherent run:
- compiler-plugin `test`: only 3 XML (2026-11-13, partial: PluginDeriveFixtureFactoryTest 628 tests, 139.9 s; rest ~0).
- compiler-plugin testKt19..24: full runs 2026-11-04; summed class time 568 s, 536 s, 554 s, 583 s, 818 s (Kt23), 685 s (Kt24); 579..666 tests each.
- gradle-plugin `test`: full run 2026-11-07, 71 tests in the XML, summed 2019 s (~34 min summed; docs/CI.md claims ~13 min, older).
- coroutines-runtime 15 tests 17.7 s (11-05); model 169 tests 7.4 s; metadata-frontend 165 tests 5.7 s (11-12); tasty-emitter XML has 4 tests 4.6 s (partial 11-12, annotation count says ~742 methods); consumer 5 tests 1.5 s; runtime 9 tests 0.5 s; mapper/consumer-support/testkit/util XML partial, <1 s (testkit XML covers only 7 of 97 classes -> NO usable testkit timings, notably the real-library proofs are untimed).
- No committed timing records found: grep of .planning and docs for wall-clock/slowest/TEST_PINS only gives qualitative notes (TEST_PINS.md is about known-gap pins, not timing; STATE archive mentions a ~62 minute full-gate wall-clock; docs/CI.md "about 13 minutes of summed test time" for gradle-plugin). Real per-job timings must come from `gh run view` (CI-COST-01 / v0.29).

Slowest classes (seconds):
- gradle-plugin: ConsumerTransformCachingTest 222.6 (4 tests, nested Gradle); SbtMajorVersionSplitProbeTest 188.2; MillPluginHostileNeighborTest 148.4; MillClasspathOverrideProbeTest 135.8; MillPluginPurityTest 129.8; ShadowMavenRepoProbeTest 115.6; SbtToolClasspathIsolationProbeTest 111.9; ArrowTransformAcceptanceTest 110.4; MillPluginArrowValidationTest 94.8; SbtHostileNeighborProbeTest 87.4; MillPluginCacheNoOpTest 79.4; MillBspExportProbeTest 73.3; ScalaCliExportMillTest 64.3; MillPluginSubstitutionTest 64.2; SpikeHarnessSmokeTest 61.5; KettleGradlePluginFunctionalTest 45.1; SbtPluginHostileNeighborTest 32.5; SbtPluginPurityTest 31.9; KettleDoctorCrossToolTest 24.2. Top 15 = ~1.6 ks of 2.0 ks. JUnit parallel disabled there (daemon/lock files), so these are serial.
- compiler-plugin (per Kotlin line; Kt23 values): SuspendOverloadRuntimeRoundTripTest 63.4; SuspendResultRuntimeRoundTripTest 44.7; ArrowSourceFixtureTest 42.8; ArrowEitherAcceptanceTest 37.0; SuspendClassMemberRuntimeRoundTripTest 32.3 (29-36 on every line); InterfaceDelegationMetadataPathAcceptanceTest 33.6; ValueClassAcceptanceTest 24.5; DefaultArgumentAcceptanceTest 23.9. PluginDeriveFixtureFactoryTest 140 s on the default line (and presumably similar on each testKt line; it is in the 560-820 s sums).
- Cheap by comparison: model ~7 s, frontend ~6 s, everything in util/mapper/consumer-support/runtime/consumer < 2 s each by XML (mapper and emitter numbers are partial).

Test counts (static count of @Test/@ParameterizedTest/@TestFactory methods; dynamic factories expand more at run time, so XML counts differ): compiler-plugin 364 methods / 85 classes (XML 631 on default line, 579-666 on kt lines); tasty-emitter 742 / 78; mapper 517 / 45; testkit 371 / 97; model 256 / 17; metadata-frontend 160 / 28; gradle-plugin 94 / 38; consumer 45 / 10; consumer-support 40 / 5; runtime 35 / 0 class-suffix; util 20 / 6; coroutines-runtime 15.

## 4. Classification of test source sets

Class A = cheap unit; B = in-process compiler (kctfork Kotlin and/or in-process scalac ScalaOracle); C = real external build (nested Gradle via GradleRunner, sbt, Mill, scala-cli, out-of-process kotlinc); D = real-library consumer proof (resolve pinned Maven Central jar, derive, scalac).
- kettle-util test: A. kettle-model test: A. kettle-mapper test: A (IR/model-level).
- kettle-metadata-frontend test: A with disk reads of testkit fixture jars (A+, ~6 s).
- kettle-consumer-support test: A. kettle-consumer test: A+ (5 tests, uses fixture jars).
- kettle-tasty-emitter test: B-lite (tasty-query/tasty-core decode, some scalac via testkit; 742 methods); I classify B but cost unmeasured.
- kettle-runtime test: A/B (derives whole kotlin-stdlib via consumer tool in deriveStdlibJar, Scala compile; the derive task, not the tests, is the cost). kettle-coroutines-runtime test: same pattern, 17.7 s, deriveCoroutinesJar cost not in XML.
- kettle-testkit test: mixed. Hygiene/Matchers/ScalaOracle tests = A/B; ConsumerFixtureFactoryTest (consumerFixtures, kctfork/scalac) = B; ~45 `*RealLibraryConsumerProofTest`/`*ConsumerProofTest`/`*CollisionTest`/`MirrorFormalValidationTest` (Http4k, OkHttp, Arrow, Clikt, Koin, Mockk, Okio, Ktor, kotlinx-*, Moshi, Jackson, Exposed, ...) = D (network resolve of ~35 jars; cost unmeasured). ProcessBuilder/real kotlinc used in some (ArrowConsumerProofTest, Wave1/Community2/AllLibraries collision tests, Clikt, KotlinLogging).
- testkit non-test sourcesets: ~30 fixture jars, 4-6 built by real out-of-process kotlinc (skewFixtureKt19/20/21/24, actualTypeAlias, actualMonoAlias), signing keystore via Exec: these are build costs for every consumer of testkit fixtures.
- kettle-compiler-plugin test: B (kctfork full in-process kotlinc + ScalaOracle) ; x7 (default + 6 frozen lines). Highest total cost in the repo.
- kettle-gradle-plugin test: C (GradleRunner + sbt + Mill + scala-cli); plus some D-like Arrow transform proofs (ArrowTransformAcceptanceTest 110 s, ScalaConsumerDependencyTest in-process scalac).
- examples/*: C/D but outside Gradle tests (showcase CI job, manual).

## 5. Proposed path -> test-set mapping (first match wins, evaluate top to bottom)

RUN EVERYTHING (all jobs, all Scala legs): 
- gradle.properties, gradle/libs.versions.toml, gradle/wrapper/**, settings.gradle.kts, build.gradle.kts, buildSrc/**, kettle-util/src/**, kettle-util/build.gradle.kts, `**/build.gradle.kts` of any module not covered below (conservative), .github/workflows/**, .github/actions/**, .github/scripts/**, config/** (ktlint; run lint only if that is all), renovate.json (nothing but lint).
- Any kettle-util change: all modules (closure = all).

Per-path rules:
| changed glob | run |
|---|---|
| docs/**, README.md, **/*.md, .planning/**, renovate.json | lint job only (version-literal + COMPATIBILITY.md guard when docs/COMPATIBILITY.md or gradle.properties touched); no tests |
| .editorconfig, config/ktlint/**, **/*.kt formatting-only | lint only |
| examples/** | showcase job only (+ ktlintCheck); NOT any Gradle test |
| scripts/** | nothing (unless blanket-gate.sh is called by CI: unsure) |
| kettle-model/** | build + model, mapper, frontend, emitter, consumer, compiler-plugin (default+kt), testkit, runtime, coroutines-runtime, gradle-plugin |
| kettle-mapper/** | mapper, consumer, emitter, compiler-plugin (default+kt), testkit, runtime, coroutines, gradle-plugin |
| kettle-metadata-frontend/** | frontend, consumer, emitter, compiler-plugin, testkit, runtime, coroutines, gradle-plugin |
| kettle-tasty-emitter/** | emitter, consumer, compiler-plugin, testkit, runtime, coroutines, gradle-plugin |
| kettle-consumer/** | consumer, emitter, compiler-plugin, testkit, runtime, coroutines, gradle-plugin, showcase |
| kettle-consumer-support/** | consumer-support, consumer(T), gradle-plugin (+showcase) |
| kettle-testkit/src/*Fixture*/**, kettle-testkit/build.gradle.kts | testkit, frontend, consumer, emitter, compiler-plugin (srcDir inputs), coroutines, gradle-plugin |
| kettle-testkit/src/test/**, kettle-testkit/src/testFixtures/** | testkit; plus emitter + compiler-plugin + coroutines + gradle-plugin ONLY if src/testFixtures or src/main changed (they depend on its main/testFixtures, not its test dir) |
| kettle-testkit/src/main/** | same as full testkit closure |
| kettle-compiler-plugin/src/main/**, src/compat*/**, kotlin-line-exclusions/** | compiler-plugin default test + only the testKtNN affected (compat dir named for one line -> that line plus default; src/main or ledger-wide -> all six) + gradle-plugin |
| kettle-compiler-plugin/src/test/** | compiler-plugin default test; testKtNN lines (all six unless the change is in a compatKtNN dir); no gradle-plugin |
| kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/** | compiler-plugin default + six lines (it is the 140 s class); no gradle-plugin |
| kettle-gradle-plugin/** | gradle-plugin test only (+ showcase if src/main) |
| kettle-sbt-plugin/**, kettle-mill-plugin/** | gradle-plugin test (sbt/Mill spike classes only: Sbt*, Mill*, ScalaCli*) + consumer-showcase manually; not compiler-plugin |
| kettle-runtime/**, kettle-coroutines-runtime/** | that module; runtime change also compiler-plugin tests + testkit tests (they have it as test dep) |

Suggested cheap tiers to expose by tag/task: tier 0 (util/model/mapper/frontend/consumer-support/consumer, ~30 s total) ; tier 1 (emitter, testkit non-proof, runtime, coroutines); tier 2 compiler-plugin default; tier 3 testKtNN (per line, ~9-14 min each); tier 4 gradle-plugin sbt/Mill (~34 min summed serial) and testkit real-library proofs.

## Unsure / needs follow-up
1. Only partial XML for testkit, tasty-emitter, mapper, compiler-plugin default `test`: the real-library consumer proofs have no timing at all; measure via `gh run view`/CI reports artifacts (test-reports-scala-<ver>).
2. Which exact external files the gradle-plugin spike tests (ShadowMavenRepoProbeTest, ToolFixtureSupport, SpikeHarnessSmokeTest, LocalMavenRepoFixture) open under the repo root; assumed kettle-sbt-plugin/kettle-mill-plugin plus build/kettle-test-repo and evidence dirs.
3. Whether the testKtNN legs share PluginDeriveFixtureFactoryTest time (assumed yes: same src/test).
4. Whether a src/main change in compiler-plugin can be scoped to fewer than six lines: compat seams suggest per-line effects only for compat dirs, but shared main compiles on all lines.
5. kettle-runtime Scala sources are compiled with -PscalaTestVersion, so a Scala-leg change affects runtime and testkit oracle only; no change here would skip a leg without losing 3.3.9 floor coverage.
6. scripts/blanket-gate.sh role in CI not read.
7. The CI `build` job compiles everything incl. testClasses; whether to skip it for docs-only is moot (skipped at workflow level).
