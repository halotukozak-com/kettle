# Phase 144 Plan 16: Uniform null unwrapping and preconditions, kettle-testkit batch 16 Summary

12 kettle-testkit test files now unwrap nulls with `shouldNotBeNull()` and state preconditions as Kotest matchers; the scoped per-testcase run is identical before and after (141 tests, 0 failures, 0 errors, 1 skipped).

Requirement: TESTUTIL-03 (batch plan; the requirement is closed by plan 144-19).

## What changed

Base commit both worktrees were cut from: 2aba94f9065db49db26299d90600995abf0eb03f.

48 census sites in 12 files, all rewritten by hand (no scripted rewrite); 0 sites kept.

| Kind | Before | After |
|------|--------|-------|
| `!!` | 4 | 0 |
| `requireNotNull` | 9 | 0 |
| `check` | 6 | 0 |
| `require` | 1 | 0 |
| `error(` (28, of which `?: error` 24) | 28 | 0 |

- `System.getProperty(..) ?: error("..")` (fixture-jar and file-list properties, 17 sites in 8 files): `withClue("<same message>") { System.getProperty(..).shouldNotBeNull() }`; lazy `withClue({ .. })` where the message interpolates.
- `requireNotNull(member) { msg }` in `VarargFixtureTest` (8) and `TargetNameSpikeTest` (1): bound to a new local (`echo`, `echoPairs`, `countArray`, `mergeString`, `mergePair`, `sortedOf`, `maxOfAll`, `totalLength`, `libFacts`) because the check sits inside `withClue` and the later uses need the non-null value.
- `rootCause.message!! shouldContain ..` (2): `rootCause.message.shouldNotBeNull() shouldContain ..`.
- `zip.getBytes(..)!!` (2): `.shouldNotBeNull()`.
- `VersionSkewConsumerProofTest.pair2MetadataVersion`: the hand-written Pair2 / `@Metadata` / `mv` lookup with four `error(..)` tails is replaced by the catalogue matchers `jar shouldContainEntry "kettle/skew/Pair2.class"` (`dev.kettle.util`, 144-02) and `ClassNode.metadataVersion()` (`dev.kettle.testkit.testing`, 144-02); the `@Suppress("UNCHECKED_CAST")` and the `METADATA_DESC` and `AnnotationNode` imports are gone. `else -> error(..)` in `jarFor` and `ConsumerFixtureSpec.parse` and in `ContextReuseCanaryTest`: `fail(..)` from `io.kotest.assertions`.
- `check(d.frontEndDiagnostics.isEmpty()) { .. }`: `withClue({ .. }) { ..shouldBeEmpty() }`; `check(scalaSources.isNotEmpty())`, `check(fixtures.isNotEmpty())`: `shouldNotBeEmpty()` under a lazy clue; `check(lastDot > 0)`: `lastDot shouldBeGreaterThan 0`; `check(result.passed) { result.failureMessage }`: `withClue({ result.failureMessage }) { result.passed.shouldBeTrue() }`; `check(!closed)`: `closed.shouldBeFalse()` under a lazy clue; `require(arm1.success && arm1.errorCount == 0)`: `arm1.shouldCompile()` then `arm1.errorCount shouldBe 0`.
- `ContextReuseOracle.compile`: the `?: error("dotc Driver.process .. returned null")` after the `use` block became `withClue(..) { processMethod.invoke(..).shouldNotBeNull() }` as the last expression of the `use` lambda (same message, still inside the try/finally).

## Evidence

| Module | Run | Before | After | compare |
|--------|-----|--------|-------|---------|
| kettle-testkit | 14 `--tests` class filters from `scope-tests.py` over the 12 files | tests=141 failures=0 errors=0 skipped=1 | tests=141 failures=0 errors=0 skipped=1 | exit 0 (0 allowed additions) |

Compile (`:kettle-testkit:compileTestKotlin`): before `e:` 0 / `w:` 5; after `e:` 0 / `w:` 5, normalised multiset identical (the five pre-existing `Unused return value of 'fold'` lines). Baselines: `144-baselines/kettle-testkit-144-16.{before,after}.{totals,cases}`.

## Residual

`residual.py --ledger 144-keep-ledger.tsv --ledger 144-16-keep.tsv <12 files>`: `UNEXPLAINED 0`. `git grep '!!'` over the 12 files: no hit. `assume*` calls in the 12 files: 0 before and after (the one textual match is the word "hand-assume" in a KDoc).

## Kept sites

None. `144-16-keep.tsv` holds only its header line.

## Ledgers

- Boolean fallback (`a || b`): none.
- Type ledger: 2 comparisons checked (`lastDot > 0` Int against Int literal, `arm1.errorCount shouldBe 0` Int against Int); no mismatched-type site found.
- Exception-type sites examined: the `catch (e: IllegalStateException)` rewraps in `SignedJarAssemblerProofTest`, `TooNewMetadataVersionAssemblyTest`, `VersionSkewConsumerProofTest` wrap only `ConsumerJarOracle.assertRoundTrips` (testkit main, untouched); none of the converted sites runs inside them. `runCatching` blocks in `SqldelightRuntime..`, `VarargFixtureTest`, `TargetNameSpikeTest`, `ConsumerFixtureRunner` catch `Throwable`, so an `AssertionFailedError` is caught as before. `ConsumerFixtureSpec.parse` and `ConsumerFixtureRunner.run` are not wrapped in `shouldThrow`/`catch` anywhere in the module tests. No EXCEPTION-TYPE site found.
- Smart-cast rebinds: `VarargFixtureTest` 8 new locals, `TargetNameSpikeTest` 1 (`libFacts`); `ConsumerFixture.kt` binds `filesValue`, `mainJar`, `jar`, `value` in the file-list branch.
- Name clashes: `ConsumerFixtureRunner.run` declares a local `fun fail(message)` at line ~244, after all converted sites in that function, so no `fail(..)` call there resolves to it; the only `fail(..)` added in `ConsumerFixture.kt` is in `ConsumerFixtureSpec.parse` (no clash).
- Production-source sites seen (never edited): none in this plan's files.

## Matchers used from the catalogue

`shouldContainEntry` (kettle-util testFixtures, 144-02): 1 site; `metadataVersion` (kettle-testkit testFixtures, 144-02): 1 site; `shouldCompile` (existing): 1 site; Kotest `shouldNotBeNull` 34 call lines, `shouldBeEmpty`/`shouldNotBeEmpty` 4, `shouldBeFalse`/`shouldBeTrue` 2, `shouldBeGreaterThan` 1, `fail` 3.

## Deferred: foreign-dirty

None. The main tree was clean at the start and none of this plan's paths was dirty at commit time.

## Deviations from Plan

None. The plan's files were commit-ready as listed; no listed file was missing or had changed counts.

## Unverified

- IDE inspections and ktlint were not run; no added line exceeds 120 characters.
- The failing-assertion render of the new `withClue` messages was not exercised (all tests pass).
- Full kettle-testkit suite not run; only the 14 class filters covering the 12 files.
