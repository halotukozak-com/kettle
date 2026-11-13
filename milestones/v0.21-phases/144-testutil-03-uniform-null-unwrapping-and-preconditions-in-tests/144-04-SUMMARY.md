# Phase 144 Plan 04: Null unwrapping and preconditions, kettle-gradle-plugin batch Summary

Test-side `requireNotNull`, `?: error`, `error`, `check` and `require` in all 16 listed kettle-gradle-plugin test files are now `shouldNotBeNull()`, `withClue` plus matchers and `fail`; per-testcase outcomes of the scoped run are identical before and after.

Requirement: TESTUTIL-03 (the requirement stays open until the closing plan).

## What changed

Both worktrees were cut from master 3ce98af9. Master moved afterwards (02b90c44) but no commit in between touches kettle-gradle-plugin, so the baselines stay valid.

Live inventory at 3ce98af9 (`residual.py`): 80 sites in the 16 listed files (reqnn 68, check 6, require 1, error 5 of which `?: error` 4). All 16 files are edited; no listed file was foreign-dirty and no site stays.

| Kind | Before | After | Notes |
|------|--------|-------|-------|
| `requireNotNull` without message | 49 | 0 | `System.getProperty("k").shouldNotBeNull()` (including `Path.of(..)` arguments, `.substringBefore(..)` chains and default parameters of the sample-project writers) |
| `requireNotNull` with message | 19 | 0 | `withClue("... is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts") { System.getProperty("k").shouldNotBeNull() }`, the clue text verbatim (wrapped onto its own line when the call line would pass 120 columns) |
| `?: error(..)` | 4 | 0 | `withClue(msg) { x.shouldNotBeNull() }`: `ZipFile.getBytes` (Arrow validation test, Zinc `sha256OfEntry`), the `KETTLE-FORK-PROOF:` line lookup (multi-line message kept, wraps the whole `lines().map{}.firstOrNull{}` chain), the `sbt.version=` line lookup |
| `error(..)` tail | 1 | 0 | `SbtPluginFixture.publishedMetadata` tail: `fail(..)` (message and listing unchanged) |
| `check` | 6 | 0 | `matches.shouldNotBeEmpty()`, `scalaDirs shouldHaveSize 1`, `tasty.shouldExist()` and `clazz.shouldExist()` (Path), `candidates shouldHaveSize 1`, `fooJarPaths shouldHaveSize 1`, each inside `withClue` where the old message carried diagnostic context (classpath, full sbt output, target dir) |
| `require` | 1 | 0 | `jars shouldHaveSize 1` inside `withClue("expected exactly one jar under $jarDir")` |

Messages that only restated the compared values (`found ${x.size}: $x`) were dropped because the matcher prints actual and expected; messages that carry output dumps, paths, the classpath or instructions were kept.

Scripted rewrites (disclosure): (1) `requireNotNull(System.getProperty("literal"))` not followed by a lambda to `System.getProperty("literal").shouldNotBeNull()`; (2) `requireNotNull(System.getProperty(..)) { "literal" }` (lambda holding one string literal) to the `withClue` block form; (3) mechanical import insertion for the symbols a file uses. The other 11 sites were edited by hand. Evidence: the diff was read in full, compile has 0 `e:`, and the parity compare exits 0. Two imports the script proposed wrongly (`io.kotest.assertions.fail` in the two files that declare a local `fun fail`, and `paths.shouldExist` in `SbtPluginSubstitutionTest`) were removed by hand.

## Evidence

| Module | Run | tests | failures | errors | skipped |
|--------|-----|-------|----------|--------|---------|
| kettle-gradle-plugin before | 35 class filters, `--offline`, `force36.init.gradle` | 55 | 43 | 0 | 3 |
| kettle-gradle-plugin after | same | 55 | 43 | 0 | 3 |

`test-counts.py compare` exits 0 with zero allowed additions: the same set of PASS/FAIL/SKIP per testcase. The 43 failures are the environment baseline (Maven Central HTTP 429 and sbt/Mill bootstraps not resolvable offline; 120 `429` lines in each log) and are identical in both runs. The 12 PASS cases are `StdlibPassThroughTest` (5), `MillPluginArrowValidationTest` (1), `MillPluginPurityTest` (2), `ShadowMavenRepoProbeTest` (1), `SpikeHarnessSmokeTest` (3); the 3 SKIP are the same cases in both runs. Baseline files: `144-baselines/kettle-gradle-plugin-144-04.{before,after}.{totals,cases}`.

Compile: before and after 0 `e:`; the normalised `w:` multiset is identical (46 lines each, all pre-existing). `withClue` and the matchers raised no new warning.

Residual (`residual.py --assume-count` with the shared ledger and this plan's keep file): `UNEXPLAINED 0`, `ASSUME 0` (the plan's files contain no `assume*` call, before or after). No `!!` is left in the plan's files.

## Kept sites

`144-04-keep.tsv` holds only its header: no site of this plan stays. The shared-ledger site `BspProbeSupport.kt:177` is not in this plan's files.

## Ledgers

- Type ledger: 0 `==`/`!=` conditions rewritten to `shouldBe`/`shouldNotBe` (the `.size == 1` conditions became `shouldHaveSize`); no mismatched-type site found.
- Boolean fallback (`||`): none.
- Smart-cast rebinds: none needed. Every unwrapped value is a fresh `val` initialiser or a default-parameter expression; `getBytes(..).shouldNotBeNull()` and the two string lookups are bound where the old `?: error` bound them.
- Exception-type sites examined: wrappers in the module test tree are `catch (e: Throwable)` (`ScalaConsumerDependencyTest`), `catch (failure: UnexpectedBuildFailure)` (`KettleKmpGroundTruthDualTargetTest`, around Gradle runner builds, not around the sample-project defaults), `shouldThrow<Throwable>` (`ConsumerToolClasspathResolverTest`), `runCatching` and `catch (e: Exception)` in the Mill probes (`MillClasspathOverrideProbeTest`, `MillPluginFixture`, `MillBspExportProbeTest`, `MillPluginPurityTest`, `MillPluginArrowValidationTest`, `BspProbeSupport`). None calls a helper edited here (`SbtPluginFixture.publishedMetadata`, `extractClasspathLine`, `findClassesDir`, `findDerivedJar`, `resolvedFooJar`, `KettleSampleProject.jarFile`, the sample-project writers), so nothing is EXCEPTION-TYPE in this plan.
- Name clashes: `SbtPluginCacheNoOpTest` and `SbtPluginHostileNeighborTest` declare a local `fun fail(message: String)`; neither converted site there uses `fail` and `io.kotest.assertions.fail` is not imported in them. `SbtPluginFixture` has no member `fail`; compile confirms the import resolves to the `Nothing`-typed Kotest function at the tail of `publishedMetadata`.
- Production-source sites seen: none edited.

## Matchers used from the catalogue

Kotest only: `shouldNotBeNull`, `withClue`, `fail`, `shouldHaveSize`, `shouldNotBeEmpty`, `paths.shouldExist`. No domain matcher applied. As in plan 144-03, `Path.shouldContainEntry` was not used for the `ZipFile.getBytes(..)` lookups because `kettle-gradle-plugin/build.gradle.kts` is outside this plan's `files_modified`.

## Deferred: foreign-dirty

None (main tree clean for all plan paths at commit time).

## Deviations from Plan

None in behaviour. The plan text said "16 files, 80 sites"; the live inventory matched exactly.

## Known Stubs

None.

## Unverified

- The failure rendering of the new `withClue`/matcher text was not exercised (no test reaches those branches in this environment).
- 43 of 55 scoped cases fail in this environment (HTTP 429, offline launcher bootstraps) both before and after, so the sbt/Scala-CLI probe bodies edited here (`SbtPlugin*`, `SbtToolClasspathIsolationProbeTest`, `SbtZincRecompileSetProbeTest`, `ScalaCliExport*`) are verified only by compile plus identical outcome, not by a passing run.
- No IDE inspections, no full-module run.
