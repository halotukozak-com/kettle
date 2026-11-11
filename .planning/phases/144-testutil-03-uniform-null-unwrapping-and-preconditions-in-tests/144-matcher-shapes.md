# Phase 144 recurring shapes for domain matchers (plan 144-01, input of plan 144-02)

Base: master 98bf80f3. Read by hand: all 24 non-elvis `error(` rows (9 CONVERT-WHEN-FAIL, 15 CONVERT-TAIL-FAIL; none needed REVIEW), 31 CONVERT-ELVIS rows
(every 8th of 253, sorted), all 8 test `require` sites and 14 `check` sites (every 20th of the sorted list). No row was reclassified.
Catalogue state: the Phase 150 SUMMARIES 150-02, 150-04, 150-05, 150-06 exist; their catalogues cover UnsupportedFeature refusals, Scala3 def/val shapes, KClassDecl
kind and superclass, MetadataDiagnostic, ClassFacts and RuntimeBackingSpec names. None covers the lookups below.

## Replacement per non-elvis row (all CONVERT)

| Site | Replacement |
|------|-------------|
| SuspendAbiGroundTruthTest:60 `merge(name, descriptor) { a, b -> error(..) }` | `fail(..)` (type Nothing, lambda result unchanged) |
| SuspendDetectionDifferentialTest:159 tail of recursive class search | shape S1 lookup matcher, else `fail` |
| PluginDeriveFixture:36, 72, 435 `else -> error(..)` | `else -> io.kotest.assertions.fail(..)` fully qualified (line 435 is a KEEP, see exception-types); 36 and 72 convert |
| DifferentialSupport:58 tail of class search | shape S1 |
| BspProbeSupport:177 tail with transcript | KEEP (exception type observed by `MillBspExportProbeTest`) |
| LocalMavenRepoFixture:71 `ChecksumMode.NONE -> { error("unreachable") }` | `fail("unreachable")` |
| MillPluginArrowValidationTest:50, MillPluginPurityTest:46, 205 `error("unreachable")` after `assumeTrue(false, ..)` | `fail("unreachable")`; keep the `Assumptions` call untouched |
| SbtPluginFixture:99 tail with recursive listing | `fail(..)` with the message verbatim |
| CaseClassRuntimeBackingTest:178, 183 `when` branches | `-> fail("not needed by this test")`, `else -> fail(..)` (watch: the Proxy `InvocationHandler` lambda; `fail` is Nothing so the `when` stays an `Any?` expression) |
| ClassPicklerTest:137, KettleClassFileWriterTest:32, DirectBoxBridgeRuntimeBackingSpecTest:100 `else -> { error(..) }` | `else -> fail(..)` |
| TastyDumpFixture:78, ConsumerFixture:118, ContextReuseCanaryTest:45, VersionSkewConsumerProofTest:84 `else -> error(..)` | `else -> fail(..)`; inside the fixture classes use `io.kotest.assertions.fail(..)` fully qualified (member `fail` returns a result) |
| SkewFixtureHygieneTest:87, VersionSkewConsumerProofTest:125 tail "has no 'mv' key" | shape S2 |
| MirrorFormalValidationTest:251 tail "could not locate repo root" | `fail(..)` (loop with `return`) |

## S1. Lookup of a class or function by simple name, ending in "not found (found: ...)"

Sites (6): `kettle-compiler-plugin/.../support/DifferentialSupport.kt:58` (class in `KModule`, message lists files),
`.../SuspendDetectionDifferentialTest.kt:159` (function in class search, message lists found), `.../DataClassIrOriginTest.kt:53` and `:63` and
`.../ValueClassIrProbeTest.kt:162` (class of an `IrModuleFragment` by simple name; IR types, not `KModule`),
`kettle-metadata-frontend/.../ClassifierRefNormalizationTest.kt:41` (class in the top-level list). Also the same mechanism with an
ASM-less shape at `SuspendClassMemberRuntimeRoundTripTest.kt:307-343` (8 sites, `access(owner, name+desc) ?: error("missing ...")`).
Proposed: `fun KModule.shouldContainClass(simpleName): KClassDecl` (recursive search over files and nested classes; failure names
the class and lists the simple names found) and `fun KClassDecl.shouldContainFunction(name): KFunctionDecl` for the function-by-name
search. The IR-module sites and the access-flag map lookup are not KModule shapes: use `withClue { ...firstOrNull{..}.shouldNotBeNull() }` there.
Phase 150 catalogue: not covered (150-05 has only `shouldHaveKind`, `shouldHaveNoSuperClass`). Plan 144-02 adds S1.

## S2. Value of an annotation key on an ASM `AnnotationNode`

Sites (8 `error` rows in 4 files): `kettle-testkit/.../consumer/VersionSkewConsumerProofTest.kt:122,123,125` (`values ?: error`, `mv` key), `.../SkewFixtureHygieneTest.kt:82,83,87`
(same loop), `kettle-metadata-frontend/.../MetadataFixtures.kt:49,50,52` (annotation, values, `mv` index), plus the `mv` index lookup in
`.../consumer/TooNewMetadataVersionAssemblyTest.kt:74` (a `firstOrNull` with no `error` row). Three of them are the same hand-written
"find the `mv` entry in `values`" loop returning `List<Int>`. Proposed: a shared helper in the testkit/fixture module,
`fun AnnotationNode.annotationValue<T>(key: String): T` implemented with `shouldNotBeNull` and a failure naming the key and the
keys present, used by the three loops. Not a `Matcher`: it returns a value, so it is a test-support function with its own unit test.
Phase 150 catalogue: not covered (`MetadataFixtures.metadataVersion()` reads the key but returns nullable). Plan 144-02 adds S2 only if the three
call sites can import one location (kettle-testkit main is visible to testkit tests; metadata-frontend has its own helper file, which stays).

## S3a. Required system property injected by Gradle (`... is not set`)

Sites: 80 `?: error("... is not set ...")` rows in 69 files (kettle-testkit consumer proof tests dominate; also kettle-consumer, kettle-metadata-frontend,
kettle-compiler-plugin). Hand-written shape: `Path.of(System.getProperty("kettle.xFixture.jar") ?: error("... is not set -- run via Gradle: ./gradlew :kettle-testkit:test"))`.
Rules 5.2 convert each to `withClue("...") { System.getProperty(..).shouldNotBeNull() }` verbatim (message kept: instruction). No matcher; each batch converts
mechanically. Recommendation to the orchestrator (an open decision, not blocking): a single `fun requiredSystemProperty(name, hint)` helper would remove 80
repetitions of a 100-character message, but rules 5.2 and CONTEXT say verbatim `withClue`, so plan 144-02 does NOT add it.

## S3b. Zip entry bytes with "not found in jar"

Sites (16 in 13 files): `ZipFile(jar.toFile()).getBytes(entry) ?: error("no entry ... in $jar")` in kettle-compiler-plugin (2), kettle-gradle-plugin (1),
kettle-metadata-frontend (`CoreFixtureJars.kt:65,74`, `MetadataDataObjectExtractionTest.kt:35`), kettle-testkit (`CoreFixtureHygieneTest` 2, `DataEnumSealedFixtureHygieneTest`,
`FixtureHygieneSupport:7`, `ToyFixtureHygieneTest`, `MultiReleaseJarAssemblerProofTest:61`, `RequestBodyConsumerProofTest:134`, `RequestBodyFixtureTest:98`,
`VersionSkewConsumerProofTest:119`) and `kettle-util/src/testFixtures/.../JarEntries.kt:7`. `ProofTestSupport.kt:30` already holds the nullable
`entryBytes(jar, name)`. Proposed: `infix fun Path.shouldContainEntry(name: String): ByteArray` (returns the bytes, failure `"<jar> should contain <name> but had <first 10 entries>"`)
in kettle-util testFixtures, next to `classBytesFromJar`; the 16 sites then call it. Phase 150 catalogue: not covered. Plan 144-02 adds S3b.

## S3c. `check(result is BackingResult.Backed|Skipped)` (no matcher needed)

Sites: 73 `check(result is BackingResult.B...)`, 19 `Skipped`, 6 `check(expected is BackingResult...)` in kettle-tasty-emitter (+ kettle-testkit). Replacement is
`val backed = result.shouldBeInstanceOf<BackingResult.Backed<*>>()` (generic star projection; keeps the smart cast). Messages "expected Backed, got $result" restate the value: dropped.
No domain matcher. Phase 150 catalogue: `RuntimeBackingSpec` matchers do not touch `BackingResult`; not needed.

## S3d. `check(result.success)` / `check(result.passed)` with the compiler output as message

Sites: 33 `check(result.success)`, 4 `check(result.passed)`, `check(d.frontEndDiagnostics.isEmpty())` 7. The existing `PluginDeriveFixtureMatchers.shouldHavePassed()` and
`KettleCompilationMatchers.shouldCompile()` cover the compile-result and fixture-result types; the other `.success` receivers (`ConsumerFixtureResult`,
`ScalaExecFixtureResult`, `TastyDumpFixtureResult`, oracle `CompileResult`) need a read in plan 144-02 to decide whether `shouldHavePassed`-style matchers
exist for them. Where none exists the message (`result.output`) is a rendered artifact: `withClue({ "..." + result.output }) { result.success.shouldBeTrue() }`.
