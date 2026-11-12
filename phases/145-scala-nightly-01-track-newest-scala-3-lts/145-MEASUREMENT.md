# Phase 145 measurement (plan 145-01)

Measured 2026-11-12 by CI only, unchanged suite (`./gradlew test --continue --no-parallel --max-workers=2 -PscalaTestVersion=<v>`),
head sha `e505a17a75a1863a0d6e062033d31692c198720e` on branch `measure-145`, workflow `scala-leg-measure.yml`, run id 43302368249
(attempts before it were infrastructure losses, see "Run history"). Master base 3956f038 (warning guard active: -Werror for Scala).
Control: green master `ci.yml` run 43290835120 (sha 02fa876a), artifact `test-reports-scala-3.9.0`.

Raw lists: artifacts `measure-3.3.9`, `measure-3.10.1`, `showcase-3.3.9`, `showcase-3.10.1` of run 43302368249.

## Run history

| run | sha | outcome |
|-----|-----|---------|
| 43293680827 | cb06027a | both suite jobs: "runner lost communication" after ~18 min (4 workers, parallel Gradle); no artifacts. Showcases green. |
| 43297041073 | 1f29a4cb | queued ~15 min, cancelled by the runner pool, rerun twice; the final rerun hit a typo in my Gradle line (`--max-workers=2-P...`), suites exited in seconds with no data. |
| 43302368249 | e505a17a | valid measurement (this document). |

## Control (3.9.0, ci.yml run 43290835120), tests / failures / ignored per module

compiler-plugin 985/0/0, consumer-support 40/0/0, consumer 45/0/0, coroutines-runtime 15/0/0, gradle-plugin 88/0/25, mapper 547/0/0,
metadata-frontend 165/0/0, model 256/0/0, runtime 35/0/0, tasty-emitter 854/0/3, testkit 466/0/2, util 20/0/0.
(Source: index.html counters of the merged report; ci.yml excludes nothing from these modules.)

## Leg 3.10.1 (3-next)

FAILED TASKS: `:kettle-compiler-plugin:test`, `:kettle-gradle-plugin:test`, `:kettle-tasty-emitter:test`, `:kettle-testkit:test`. No compile task failed
(`kettle-runtime`, `kettle-coroutines-runtime` compile and pass 35 and 15 tests).

Per-module totals (tests/failures/errors/skipped): compiler-plugin 985/7/0/0, consumer 45/0/0/0, consumer-support 40/0/0/0, coroutines-runtime 15/0/0/0,
gradle-plugin 88/12/0/25, mapper 547/0/0/0, metadata-frontend 165/0/0/0, model 256/0/0/0, runtime 35/0/0/0, tasty-emitter 854/83/0/3,
testkit 466/19/0/2, util 20/0/0/0. Test COUNTS equal the control everywhere (nothing disappeared).

Total 121 failing cases, classification:

| classification | n | classes (first exception line) |
|---|---|---|
| HARDCODED-VERSION-ASSERT | 9 | Scala3ShapeGroundTruthTest (1, "unexpected -PscalaTestVersion: 3.10.1"), TastyGroundTruthTest (3), TastyHeaderVersionTest (1), StdlibSymbolsTest oracle-version (1, expected:<3.9.0> but was:<3.10.1>), ScalaOracleSmokeTest (1), ConsumerJarOracleSmokeTest (1, "possible matrix-leg mix-up"), ConsumerJarProofTest bare-tasty (1, "possible matrix-leg mix-up"; may hide a real 3.10 behaviour difference) |
| TASTY-READER | 11 | `tastyquery.Exceptions$TastyFormatException: TASTy signature has wrong version.` in TastyQueryReadBackTest (5), KettleKmpGroundTruthTest (2), KettleKmpGroundTruthDualTargetTest (2), SuspendOverloadRuntimeRoundTripTest (2) |
| TASTY-READER (probable, root cause unconfirmed) | 4 | `StdlibResolutionException: cannot resolve stdlib reference 'scala.Product' / 'scala.Function0' against 13 classpath entries` in StdlibSymbolsTest (2) and ClassPicklerTest (2, one follows as "Expected IllegalArgumentException but StdlibResolutionException"). tasty-query 1.9.0 cannot read 3.10's stdlib TASTy |
| SCALAC-BEHAVIOURAL (new -W diagnostic made fatal by the -Werror guard) | 13 | `[E190] Potential Issue Warning ... Discarded non-Unit value of type kotlin.Unit. Add ': Unit' to discard silently.` in generated Combined.scala/probe sources (`{ b.append("x"); kotlin.Unit.INSTANCE }` lambdas): ConsumerFixtureFactoryTest (7), PluginDeriveFixtureFactoryTest (3), AllLibrariesCollisionTest, JsonReflectiveLibrariesCollisionTest, KotlinxSerializationJsonRealLibraryConsumerProofTest (1 each). E190 is a warning in scalac 3.10; it fails compilation only because the Scala `-Werror` guard is on. |
| SCALAC-BEHAVIOURAL (dump differs) | 73 | TastyDumpFixtureFactoryTest, "rendered AST dump did not match expected.check exactly." Per-fixture cause not analysed (probably a 3.10 pickling shape change; may overlap TASTY version header). |
| SCALAC-BEHAVIOURAL (other, cause not analysed) | 3 | ConstructorDefaultAcceptanceTest ("0 elements passed but expected 2"), RuntimeContractGroundTruthTest ("Element differ at index ..."), NativeScalaRuntimeShapeTest ("expected: MemberRef..." list differs) |
| INFRA | 8 | the 8 Mill spike tests (MillBspExportProbe, MillPluginArrowValidation, CacheNoOp, HostileNeighbor x2, Purity x2, Substitution): "every publish rung failed", cause HTTP 429 from repo1.maven.org (my measurement workflow omitted the COURSIER_REPOSITORIES mirror that ci.yml's test-gradle-plugin job sets) |
| REAL-KETTLE-BUG | 0 identified | none confirmed |

Showcase (scala-cli --scala 3.10.1, feature-showcase Main.scala): GREEN ("Done.").

## Leg 3.3.9 (floor)

FAILED TASKS: `:kettle-runtime:compileScala` (COMPILE-TASK), `:kettle-tasty-emitter:test`, `:kettle-gradle-plugin:test`.

COMPILE-TASK first error: `kettle-runtime/src/main/scala/dev/kettle/runtime/conversions.scala:5:80: value runtimeChecked is not a member of kotlin.Unit.type | T`
(`.runtimeChecked` needs a newer Scala 3 than 3.3.9; "one error found"). Consequence: with `--continue` every dependent task was skipped, so
**`:kettle-compiler-plugin:test`, `:kettle-testkit:test`, `:kettle-runtime:test` and the `kettle-coroutines-runtime` tests never executed on 3.3.9.** Those four
modules (1,501 test cases on the control) are UNMEASURED for 3.3.9 until the runtime compile is fixed (or their sources are compiled differently).

Per-module totals that did run (tests/failures/errors/skipped): consumer 45/0/0/0, consumer-support 40/0/0/0, gradle-plugin 88/8/0/25,
mapper 547/0/0/0, metadata-frontend 165/0/0/0, model 256/0/0/0, tasty-emitter 854/28/0/3, util 20/0/0/0. Counts equal the control.

Total 36 failing cases that ran:

| classification | n | detail |
|---|---|---|
| HARDCODED-VERSION-ASSERT | 6 | Scala3ShapeGroundTruthTest (1), TastyGroundTruthTest (3), TastyHeaderVersionTest (1), StdlibSymbolsTest oracle-version (1, expected:<3.9.0> but was:<3.3.9>) |
| SCALAC-BEHAVIOURAL (dump differs) | 22 | TastyDumpFixtureFactoryTest, "rendered AST dump did not match expected.check exactly." (case-class, enum, fbound, intersection, nested-child, object, package fixtures; per-line cause not analysed) |
| INFRA | 8 | the same 8 Mill tests, HTTP 429 |
| TASTY-READER | 0 | none on 3.3.9 with tasty-query 1.9.0 |

Notable passes on 3.3.9: StdlibSymbolsTest classpath-resolution tests, ClassPicklerTest, Scala3TreePicklerTest.

Showcase (scala-cli --scala 3.3.9): GREEN ("Done."). So the floor promise "Kettle-emitted TASTY is consumable by 3.3.x scalac" holds for the showcase.

## RESEARCH.md predictions

- CONFIRMED: hardcoded "3.9.0" asserts fail on every non-3.9.0 leg (StdlibSymbols, Scala3ShapeGroundTruth, TastyGroundTruth, TastyHeaderVersion, ScalaOracleSmoke, ConsumerJarOracleSmoke, ConsumerJarProof).
- CONFIRMED: tasty-query 1.9.0 raises `TastyFormatException` on 3-next (3.10.1); first line "TASTy signature has wrong version."
- DISPROVED: "on 3.3 a syntax problem in kettle-runtime/coroutines-runtime would be a compile failure": it IS a compile failure for kettle-runtime (`.runtimeChecked`), but kettle-coroutines-runtime compiled (it was just not reached; see unmeasured).
- CONFIRMED: ScalaVersions-based version conditionals did not fail on either leg.
- NEW (not predicted): the Scala `-Werror` guard makes the new 3.10 E190 diagnostic fatal in generated test sources (13 failures); 3.3.9 cannot compile `kettle-runtime`; 3.3.9 hides 4 modules; 73 dump mismatches on 3.10.1.
- UNMEASURED: whether tasty-query 1.10.0 fixes the 15 reader/stdlib failures and does not regress 3.3.9/3.9.0 (plan Task 3, see below); whether the 73/22 dump diffs and the 3 "other" behavioural failures are real emitter shape divergences; the Mill tests (infra-failed); every test in the four modules hidden on 3.3.9.

## Task 3 (conditional tastyQuery 1.10.0 re-run)

Triggered (TASTY-READER failures exist on 3-next) but NOT executed: the wall-time budget of this session was spent on infrastructure
failures of the shared runners. gradle/libs.versions.toml is untouched on every branch. Recommended follow-up: on `measure-145` change tastyQuery to 1.10.0,
add 3.9.0 to the matrix, add the Coursier mirror env to the suite job so the Mill tests stop 429-ing, and re-run.
