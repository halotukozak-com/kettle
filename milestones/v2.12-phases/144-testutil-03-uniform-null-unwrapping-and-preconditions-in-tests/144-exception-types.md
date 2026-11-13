# Phase 144 exception-type survey (plan 144-01)

Base: master 98bf80f3. Method: `git grep` over test sources of every module for `shouldThrow<..>`, `assertThrows` (0 hits),
`assertFailsWith`/`assertFails`/`shouldThrowAny`/`shouldThrowExactly`/`shouldThrowMessage` (0 hits), `runCatching` (45), `catch (` (46),
`.onFailure`/`getOrNull`/`getOrElse`/`exceptionOrNull` (73), `is IllegalStateException`-style type tests, plus `catch (e: Exception|Throwable|RuntimeException)`
in `src/main`. Kotest throws `AssertionFailedError` (an `Error`, see 144-MEASUREMENTS 11), so only wrappers that catch `Exception`
or a specific exception subtype, or assert the thrown type, are type-sensitive.

Wrappers examined: 94 `shouldThrow` sites (of which 91 wrap PRODUCTION code: kettle-model, kettle-mapper, kettle-metadata-frontend,
kettle-tasty-emitter, kettle-consumer and kettle-testkit main throw `IllegalArgumentException` from their own `require`), 45 `runCatching`
(all catch `Throwable`), 46 `catch (` sites. Total examined groups: 6 type-sensitive candidates below. EXCEPTION-TYPE sites: 19.

## Type-sensitive wrappers and verdicts

| Helper or function | File | Wrapper kind | Construct inside | Verdict |
|--------------------|------|--------------|------------------|---------|
| `PluginDeriveFixtureSpec.parse`, `tokens`, `WarningCount.parse`, emit-check parse | kettle-compiler-plugin `.../fixture/PluginDeriveFixture.kt` | `shouldThrow<IllegalStateException>` in `PluginDeriveEmitChecksTest` (lines 54, 57, 60, 68, 217, 221, 259, 279, 280, 365, 418) | `check` at lines 131, 137, 140, 157, 169, 173, 241, 242, 362, 364, 377; `checkNotNull` at 236 | EXCEPTION-TYPE (keep) |
| `PluginDeriveFixtureSpec` classpath token resolution | same file | `shouldThrow<IllegalStateException>` (test at 278: `consumerClasspath=nope`, `invokeClasspath=kettle-runtime`) | `error` at 435 | EXCEPTION-TYPE (keep) |
| `PluginDeriveFixtureEmitChecks` observation gates | same file | `shouldThrow<IllegalStateException>` (lines 111, 240, 341, 359: "throws without the channel") | `checkNotNull` at 277, 291, 295, 305 | EXCEPTION-TYPE (keep; 295 and 305 both kept because the test does not say which one fires) |
| `deriveFor` multi-file branch | same file | `shouldThrow<IllegalStateException> { runFixture(dir, tmp) }` (line 267) | `check` at 464 | EXCEPTION-TYPE (keep) |
| `BspStdioSession.request` | kettle-gradle-plugin `.../spike/BspProbeSupport.kt:177` | `catch (e: Exception)` in `MillBspExportProbeTest` (line 217) turns the thrown message into a label plus `null` result; `Sbt*` callers do not catch | tail `error("no response to $method ...")` | EXCEPTION-TYPE (keep): a `fail()` there would skip the catch and change a recorded probe outcome into a test failure |
| (none) | kettle-gradle-plugin `.../spike/ConsumerToolClasspathResolver.kt` (`require` line 23, `check` line 41) | `shouldThrow<Throwable>` | - | NOT type-sensitive: `shouldThrow<Throwable>` catches `AssertionFailedError` (measured). Convert. |

## Wrappers examined and cleared

- `PluginDeriveFixture` `error` at 36 and 72 (mode / expect token parse), `check` at 145 and 148, `checkNotNull` at 440, `check` at 452, 478, 510, `requireNotNull`
  at 563, 564, 625, 626: no test wraps a call that reaches them in `shouldThrow<IllegalStateException>`; `PluginDeriveEmitChecksTest:329`
  uses `runCatching { runFixture(..) }.map { !it.passed }.getOrDefault(true)` (catches `Throwable`). Convert. Plan 144-11/12 must
  re-confirm the line numbers after Phase 150 pruning; the stripped text is in the ledger-free sites of `residual.py`.
- `catch (e: IllegalStateException) { throw AssertionError(.., e) }` rewrap blocks in `ArrowConsumerProofTest` (7), `ConsumerJarProofTest`,
  `DerivedJarSubstitutionTest`, `ExtensionOperatorAliasProofTest`, `JsonReflectiveLibrariesCollisionTest`, `MultiReleaseJarAssemblerProofTest`,
  `SignedJarAssemblerProofTest`, `TooNewMetadataVersionAssemblyTest`, `VersionSkewConsumerProofTest` and the `if (e is IllegalStateException)`
  rewrap in `CorruptedClassfileFixtureTest:171`: they wrap `ConsumerJarOracle.assertRoundTrips` / `ScalaOracle` calls (`kettle-testkit/src/main`,
  ledger only) and rethrow an `AssertionError` with context. An `AssertionFailedError` raised inside passes through unwrapped; both paths
  fail the test. Outcome unchanged, nothing kept.
- `runCatching`/`catch (Throwable)` sites (CompanionFixtureTest, DefaultBridgeFixtureTest, DerivedTastyLoadSweep, KotlinxDatetimeConsumerProofTest,
  SqldelightRuntimeRealLibraryConsumerProofTest, VarargFixtureTest, TargetNameSpikeTest, ConsumerFixture 304/341, DataClassIrOriginTest 38/105,
  ConstructorDefaultGroundTruthTest:199, ScalaConsumerDependencyTest:178, DerivedStdlibSelfConsistencyTest:69, and the rest): all catch `Throwable`,
  so the converted constructs are caught exactly as before. `DataClassIrOriginTest` keeps its `captured ?: error(..)` after the try, outside the catch.
- `MetadataVersionGroundTruthTest:135`: `readStrict(patchedNode.reconstructMetadataAnnotation()!!)` sits INSIDE `try { .. } catch (e: Exception)`,
  so a null from `reconstructMetadataAnnotation()` currently becomes the "expected exception" vacuously. Converting `!!` in place would let the
  `AssertionFailedError` escape. Not a keep: plan 144-17 hoists the unwrap (`val annotation = patchedNode.reconstructMetadataAnnotation().shouldNotBeNull()`)
  above the `try`, which is stricter and passes when the value is non-null (the test passes today).
- Other `catch (e: Exception)` in kettle-gradle-plugin (`MillClasspathOverrideProbeTest:251`, `MillPluginFixture:66`, `BspProbeSupport:192`): bodies
  contain no census construct.
- `src/main` catches of `Exception`/`RuntimeException`/`Throwable` (`DerivedJarAssembler:113`, `TastyAttributionPass:113`, `StdlibSymbols:28`,
  `DerivedJarCache:53`, `Catching.kt:19`): none runs a test-side lambda.
- `shouldThrow<Exception>` in `TastyQueryReadBackTest:65` wraps `TastyInspector.topLevelClass` (testkit main). `shouldThrow<Throwable>` in
  `ValueClassMemberBridgeAcceptanceTest:295` wraps `ScalaOracle.invokeObjectMethod` (testkit main). Not test-side constructs.
- `testkit/src/main` constructs (`ConsumerJarOracle.kt`, `ScalaOracle.kt`, `FixtureDirectories.kt` `SetupProperties.require`, `ScalaVersions.kt`, `FixtureDescription.kt`):
  ledger only, additionally observed by the rewrap blocks above and by `ScalaVersionsTest` (`shouldThrow<IllegalArgumentException>` on `ScalaVersions.parse`).

## Reminder for batch plans

Every conversion inside `PluginDeriveFixture.kt` (plans 144-11, 144-12) edits only the sites NOT in `144-keep-ledger.tsv`; a plan that finds
another `shouldThrow<IllegalStateException>`/`catch (e: Exception)` caller of a helper it edits must add its own keep rows. The `fail`
shadowing note applies in that file: the companion `fail(message)` returns a result, so use `io.kotest.assertions.fail` fully qualified.
