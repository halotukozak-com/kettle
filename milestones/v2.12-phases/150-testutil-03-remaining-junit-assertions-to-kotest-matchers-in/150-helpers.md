# Phase 150 helper catalogue (plan 150-01)

Measured at HEAD e37ead50. Occurrence counts are `git grep -w <name>` over tracked `.kt` files and include the definition
line (call sites = count - 1 where the helper is defined once).

## 1. Repo functions named `assert*` / `fail` that are NOT JUnit (never migrate, never count as gap)

| Function | Defined in | Occurrences |
|---|---|---|
| assertPatchedBytecode (private) | kettle-compiler-plugin AbstractMemberDefaultArgumentAcceptanceTest | 2 |
| assertHostAndDescriptor (private) | kettle-compiler-plugin AbstractMemberDefaultGroundTruthTest | 10 |
| assertFilesEqual (private) | kettle-compiler-plugin DifferentialEquivalenceTest | 2 |
| assertDerivesCleanly (private) | kettle-compiler-plugin KReflectTypeAcceptanceTest | 3 |
| assertNoSkips | kettle-compiler-plugin ResultValueClassRuntimeRoundTripTest | 3 |
| assertIrPair / assertMappedPair | kettle-compiler-plugin SuspendOverloadRuntimeRoundTripTest | 7 / 7 |
| assertClassesEqual | kettle-compiler-plugin support/DifferentialSupport.kt | 35 |
| assertReportBlocks, assertNoDerivation (private) | kettle-gradle-plugin KettleDoctorGradleTest | 3 / 3 |
| assertJvmOutputMatchesSingleTarget (private) | kettle-gradle-plugin KettleKmpGroundTruthDualTargetTest | 3 |
| assertHeaders, assertRowsMatchPattern (private) | kettle-gradle-plugin spike/KettleDoctorCrossToolTest | 2 / 2 |
| assertMillArrowClasspath, assertSubstitutedClasspath (Mill) | gradle-plugin spike Mill*Test | 4 / 6 (6 shared with the Sbt copy) |
| assertArrowClasspath, assertSubstitutedClasspath (Sbt) | gradle-plugin spike Sbt*Test | 4 / 6 (shared name) |
| assertNoCrossCompileLeak (private) | kettle-testkit spike/ContextReuseCanaryTest | 3 |
| assertRoundTrips / assertRoundTripsAgainst | kettle-testkit main ConsumerJarOracle.kt | 14 / 19 |
| `fun fail(message: String)` members (builders) | PluginDeriveFixture.kt:529, ScalaExecFixture.kt:82, TastyDumpFixture.kt:127, ConsumerFixture.kt:244, MillPluginCacheNoOpTest:74, MillPluginHostileNeighborTest:107/271, SbtPluginCacheNoOpTest:57, SbtPluginHostileNeighborTest:300 | 164 `fail` word occurrences repo-wide, mostly these builders and `Result.fail(...)` call sites; only the 2 JUnit `fail` calls in the census are in scope |
| `inline fun <reified T : Throwable> assertThrows(executable: () -> Any): T` | kettle-util testFixtures AssertThrows.kt | helper; keeps name and signature, plan 150-21 rewrites the body |

Consequence: the repo helper `dev.kettle.util.assertThrows` is called 8 times in kettle-util AssertThrowsTest.kt and imported by
kettle-consumer UtilTestFixturesConsumptionTest.kt; census.py counts the 8 AssertThrowsTest calls as JUnit because the file
imports `Assertions.assertSame` (see 150-DRIFT.md caveat). The helper must not be migrated to `shouldThrow` at call sites.

## 2. `.scala` files that call an assertion (kept, count only)

11 test files use JUnit 5 `org.junit.jupiter.api.Assertions.*` from Scala (135 assertion-looking call lines across 12 files
including one example):

- kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines: CoroutineTypesTest, DispatchersTest,
  ExpectActualShapesTest, FlowReifiedNegativeControlTest, SuspendFlowBridgeTest
- kettle-runtime/src/test/scala/dev/kettle/runtime: ConversionsTest, CoroutineSuspendedIdentityTest, DoubleResumeWithTest,
  FutureContinuationOutcomesTest, MultiParamSuspendBridgeTest, ToSuspendTest
- examples/feature-showcase/scala-consumer/Main.scala: its own `assert` helper (no framework import)

No scalatest, munit or utest import exists in any `.scala` file (0 hits). Framework: JUnit 5 (Assertions). All stay.

## 3. Kotest-as-input source strings with dotted `.shouldBe(` (keep)

Confirmed by grep (`shouldBe(` in `*.kt`): exactly three Kotlin files, kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/
Community2AllEightCollisionTest.kt (1 `shouldBe(`), KotestAssertionsCoreRealLibraryConsumerProofTest.kt (2),
KotestOkioSqldelightKotlinxIoCollisionTest.kt (1). The other dotted hits in those files (`shouldContain`, `shouldHaveSize`,
`shouldBeInstanceOf`) are in the same compiled-as-input strings (one is in a comment). See 150-dotted.txt and 150-DRIFT.md.

## 4. Numeric delta assertions

3-argument `assertEquals` with a delta: 0. `git grep -nE 'assertEquals\([^)]*[0-9]\.[0-9]'` has 8 hits; read each: 6 compare
version strings (`"1.8"`, `"1.0"`, `"9.5"`, `"3.9.0"`), one is `assertEquals(6.0, returned)` (ModuleFacadeRuntimeBackingTest:756, two
arguments, `returned` is a boxed result: a type-ledger site, not a delta) and one is `assertEquals(9, scalacMinor, "...")` (an
`Int` with a message, not a delta). No `plusOrMinus` needed.
