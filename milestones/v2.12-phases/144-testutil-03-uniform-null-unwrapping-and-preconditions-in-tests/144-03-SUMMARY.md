# Phase 144 Plan 03: Null unwrapping and preconditions, kettle-gradle-plugin batch Summary

Test-side `requireNotNull`, `!!`, `?: error`, `check`, `require` and `error` in 24 of the 25 listed kettle-gradle-plugin test files are now `shouldNotBeNull()`, `withClue` plus matchers and `fail`; per-testcase outcomes of the scoped run are identical before and after.

Requirement: TESTUTIL-03 (the requirement stays open until the closing plan).

## What changed

Both worktrees were cut from master f221d3ef. Master moved afterwards (2aba94f9, 9b7016cc) but neither commit touches kettle-gradle-plugin, so the baselines stay valid.

Live inventory at f221d3ef (`residual.py`): 92 sites in the 25 listed files (bang 1, reqnn 61, check 13, require 1, error 16). 24 files are edited; `BspProbeSupport.kt` holds only the kept site and is unchanged. No listed file was foreign-dirty.

| Kind | Before | After | Notes |
|------|--------|-------|-------|
| `requireNotNull` | 61 | 0 | 21 with a message became `withClue(msg) { .. .shouldNotBeNull() }`, 40 without a message became `x.shouldNotBeNull()` (including the Dual-target `var` properties `jsDir`, `linuxX64Dir`, `jsInvocation`, `linuxX64Invocation`) |
| `!!` | 1 | 0 | `return launcher!!` after `assumeTrue` became `return launcher.shouldNotBeNull()` |
| `?: error(..)` | 11 | 0 | all became `withClue(msg) { x.shouldNotBeNull() }` (lazy `withClue({ .. })` form when the message interpolates) |
| `error("unreachable")` | 4 | 0 | `fail("unreachable")` (`io.kotest.assertions.fail`; `LocalMavenRepoFixture` branch of a `when`, three `getOrElse` lambdas after `assumeTrue(false, ..)`) |
| `error(..)` kept | 1 | 1 | `BspProbeSupport.kt:177` (shared keep ledger, EXCEPTION-TYPE) |
| `check` | 13 | 0 | `succeeded.shouldBeTrue()`, `matches shouldHaveSize 1`, `exit shouldBe 0`, `statusCode() shouldBe 200`, `body().shouldNotBeEmpty()`, `shouldBeInRange`, `shouldBeGreaterThanOrEqualTo`, `shouldBeGreaterThan`, `Path.shouldBeAFile()`, one `check(session != null)` became the bound `val session = withClue { (a ?: b).shouldNotBeNull() }` |
| `require` | 1 | 0 | `kettleTestRepo.shouldBeADirectory()` inside `withClue` |

Messages that carry a reason or a dump are kept verbatim as the clue text. Long clue lines are wrapped to the 120-column limit.

Scripted rewrites (disclosure): two regex passes over the plan's files, (1) `requireNotNull(System.getProperty(..)) { "literal" }` to the `withClue` form, (2) `requireNotNull(System.getProperty(..))` without a message to `System.getProperty(..).shouldNotBeNull()`; plus a mechanical import insertion and a wrap of `withClue(..) {` lines over 120 columns. Evidence: the diff was read in full, compile has 0 `e:` and the parity compare exits 0.

## Evidence

| Module | Run | tests | failures | errors | skipped |
|--------|-----|-------|----------|--------|---------|
| kettle-gradle-plugin before | 38 classes, `--offline`, `force36.init.gradle` | 58 | 40 | 0 | 3 |
| kettle-gradle-plugin after | same | 58 | 40 | 0 | 3 |

`test-counts.py compare` exits 0 with zero allowed additions: the same set of PASS/FAIL/SKIP per testcase. The 40 failures are the environment baseline (Maven Central HTTP 429, sbt/Mill bootstrap not resolvable offline; about 90 429 lines in each log) and are identical in both runs, including the known `SbtPluginArrowValidationTest` failure. The 3 skipped are the same cases.

Compile: before and after 0 `e:`; the normalised `w:` multiset is identical (46 lines each, all pre-existing "Unused return value" and similar). `withClue` and the matchers raised no new warning.

Residual (`residual.py` with the shared ledger and this plan's keep file): `UNEXPLAINED 0`, `ASSUME 6`, equal to the 6 `assume*` calls in the plan's files before the edit. No `!!` remains.

## Kept sites

`144-03-keep.tsv` holds only its header; the one kept site is already in the shared ledger.

| File | Kind | Reason |
|------|------|--------|
| spike/BspProbeSupport.kt:177 | error | EXCEPTION-TYPE: `BspStdioSession.request` is wrapped by `catch (e: Exception)` in `MillBspExportProbeTest`, `fail()` would skip the catch |

## Ledgers

- Type ledger: 3 `==` conditions checked (`matches.size == 1`, `exit == 0`, `statusCode() == 200`), all `Int` against `Int` literal; no mismatched-type site found. `start in 0..<end`, `start >= 0` and `end > start` are `Int` range and comparison matchers.
- Boolean fallback (`||`): none.
- Smart-cast rebinds: `MillBspExportProbeTest` 1 (`session` bound from the `withClue` elvis, later uses read the non-null value); `KettleKmpGroundTruthDualTargetTest` 6 `val dir = jsDir/linuxX64Dir.shouldNotBeNull()` plus 4 inline uses (`var` properties never smart-cast); `ExternalLauncher.assumeLauncherPresent` returns the unwrapped value. No bare statement form was needed.
- Exception-type sites examined: `requireSuccess` (callers `Mill/SbtPluginCacheNoOpTest`, `ScalaCliExportMillTest`: no `Exception`/`IllegalStateException` wrapper); `ConsumerToolClasspathResolver.require/check` (`shouldThrow<Throwable>` in its test, not type-sensitive, converted); `MillClasspathOverrideProbeTest:46` (`runCatching`, Throwable); `MillPluginPurityTest`/`MillPluginArrowValidationTest` `runCatching { millLauncher() }.getOrElse { .. fail }` (Throwable); `MillBspExportProbeTest:217` and `MillClasspathOverrideProbeTest:251` `catch (e: Exception)` blocks contain no converted construct; `MillPluginFixture:66` `catch (e: Exception)` wraps only `client.send`. `BspProbeSupport:177` kept (above).
- Name clashes: `MillPluginHostileNeighborTest` declares a local `fun fail(message: String)` after the converted `?: error` at line 263; the converted code there uses no `fail`. `fail` is imported only in `LocalMavenRepoFixture`, `MillPluginArrowValidationTest`, `MillPluginPurityTest` (no member `fail` in those scopes; compile confirms `Nothing`).
- Production-source sites seen: none edited.

## Matchers used from the catalogue

Kotest only: `shouldNotBeNull`, `withClue`, `fail`, `shouldBeTrue`, `shouldBe`, `shouldHaveSize`, `shouldNotBeEmpty` (ByteArray), `shouldBeInRange`, `shouldBeGreaterThan(OrEqualTo)`, `paths.shouldBeAFile`, `paths.shouldBeADirectory`. No domain matcher applied.

## Deviations from Plan

None in behaviour. Jar-entry sites: `Path.shouldContainEntry` (kettle-util testFixtures) was NOT used for the 3 `ZipFile.getBytes(..) ?: error` sites (`ArrowTransformAcceptanceTest`, `ConsumerTransformAcceptanceTest`, `MillPluginArrowValidationTest`) because `kettle-gradle-plugin/build.gradle.kts` has no `testFixtures(project(":kettle-util"))` test dependency and that file is outside this plan's `files_modified`; they are plain `withClue { getBytes(..).shouldNotBeNull() }`. A later plan may add the dependency and switch them.

## Deferred: foreign-dirty

None (main tree clean for all plan paths at commit time).

## Known Stubs

None.

## Unverified

- The failure rendering of the new `withClue`/matcher text was not exercised (no test reaches those branches in this environment).
- 40 of 58 scoped cases fail in this environment (HTTP 429, offline launcher bootstraps) both before and after, so the code behind those cases (including the converted `requireSuccess`, `showJsonEntries` and the Bloop/Mill probes) is verified only by compile plus identical outcome, not by a passing run.
- No IDE inspections, no full-module run.
