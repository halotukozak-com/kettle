# Phase 144 verification (TESTUTIL-03: uniform null unwrapping and preconditions in tests)

Status: PASSED for everything that can run in the local environment; heavy modules and the Maven-Central-dependent gradle-plugin
tests are Unverified here and handed to CI (section 6). Evidence base: master 43aee1db plus the nine straggler edits of plan 144-19.

## 1. Roadmap criteria

| # | Criterion | Evidence |
|---|-----------|----------|
| 1 | Census of every construct in test sources | `144-census.tsv`, `144-detail.tsv`, `144-DRIFT.md` (TEST: bang 566, reqnn 200, check 228, require 8, error 277, elvis_fail 2 at the start; production and resource files counted separately) |
| 2 | One mapping per construct, locked rules | `144-RULES.md` plus the measured Kotest 6.2.6 behaviour in `144-MEASUREMENTS.md` |
| 3 | Closing re-grep per construct shows zero unexplained matches | section 2 below; `residual.py --all-tests` ends `UNEXPLAINED 0`, `ASSUME 8` |
| 4 | Pass/fail/skip counts of every touched module unchanged | section 4: class-scoped compares of plans 144-02 .. 144-18, full-module compares of the six light modules in this plan |

## 2. Closing re-grep per construct (after worktree at master plus plan 19 edits; test scope = src/test and src/testFixtures, no resources)

`residual.py --all-tests --assume-count` with `144-keep-ledger.tsv` and `144-03-keep.tsv` .. `144-19-keep.tsv`: `ASSUME 8`, `UNEXPLAINED 0`.

| Construct | Plain `git grep` matches | Explanation |
|-----------|--------------------------|-------------|
| `!!` | 2 | both inside comments (`IrProbeSupport.kt:35`, `TastyDumpFixture.kt:29`); no code site |
| `requireNotNull` / `checkNotNull` | 10 | 5 code sites in `PluginDeriveFixture.kt` (EXCEPTION-TYPE keep ledger rows) and 5 comment matches (prose and a KDoc mention of `Intrinsics.checkNotNullParameter`) |
| `check(` | 14 | 12 code sites in `PluginDeriveFixture.kt` (EXCEPTION-TYPE), 2 comment matches (`ArrowModuleCompileSmokeTest`, `ArrowEmittedClasspath`) |
| `require(` | 1 | comment in `KotlinToScala3MapperTest.kt:762` |
| `?: error(` / `?: fail(` | 0 | |
| `error(` | 4 | code: `PluginDeriveFixture.kt:447` (EXCEPTION-TYPE) and `BspProbeSupport.kt:177` (EXCEPTION-TYPE, wrapped by `catch (e: Exception)`); the other two are string content (`error(s)`) |
| `fail(` | 94 | files without a local `fail` import `io.kotest.assertions.fail` or call it qualified; files that declare a member `fail` (`PluginDeriveFixture`, `ScalaExecFixture`, `TastyDumpFixture`, `ConsumerFixture`, the Mill/Sbt probes) keep their pre-existing member calls and use the fully qualified Kotest function for converted sites; confirmed by the clean compile of all modules |
| `assumeTrue` / `assumeFalse` / `assumingThat` | 8 | equals the plan 144-01 census; `import org.junit.jupiter.api.Assumptions` lines 5 before and after |

Counts by construct, census tool, test scope: start of the phase (BASE tree with only the Phase 144 source commits reverted) bang 566, reqnn 200,
check 228, require 8, error 277 (253 `?: error`), elvis_fail 2; final: bang 0, reqnn 5, check 12, require 0, error 2, elvis_fail 0. The final
rows are exactly the 19 kept sites (18 in `PluginDeriveFixture.kt`: 12 check, 5 reqnn, 1 error; 1 error in `BspProbeSupport.kt`), see `144-keep-ledger.tsv`.
Shape count added by Phase 144 (reverted tree versus after tree, matching lines in test sources): `shouldNotBeNull()` 163 -> 1163, `withClue(` 610 -> 1008, `fail(` 77 -> 94.

Production proof: `git log --name-only --grep='(144-[0-9]' -- '*/src/main/*' 'buildSrc/*'` lists no file. Phase 144 changed no production file; the new matchers
(plan 144-02) live in `testFixtures` source sets (`kettle-model`, `kettle-util`, `kettle-testkit`). `census.py` PROD and FIXT totals equal
`144-prod-ledger.tsv`: PROD require 100, reqnn 31, error 20 (17 `?: error`), check 8, bang 3 over 49 files; FIXT require 2, error 2 over 3 files.

## 3. Aggregated ledgers (details in each plan SUMMARY)

- Type ledger: every batch reports "no mismatched-type site found" (`==`/`!=` conditions checked: 144-03: 3, 144-07: 9, 144-12: 6, 144-14: 3, 144-16: 2, 144-11: 1, 144-18: 2, others 0).
- Boolean fallbacks (`a || b` to `(a || b).shouldBeTrue()`): none anywhere; the only `||` checks stay in `PluginDeriveFixture.kt` as EXCEPTION-TYPE keeps.
- EXCEPTION-TYPE keeps: 19 (`144-keep-ledger.tsv`). 18 in `PluginDeriveFixture.kt` (observed by `PluginDeriveEmitChecksTest` via `shouldThrow<IllegalStateException>`) and
  1 in `BspProbeSupport.kt:177` (`BspStdioSession.request` is wrapped by `catch (e: Exception)` in `MillBspExportProbeTest`). Plan 144-19 adds no keep row (`144-19-keep.tsv` holds only its header).
- Name clashes: member `fail` in the fixture result builders and Mill/Sbt probes (handled by qualification), `SetupProperties.require(key)` in testkit main (member call, never a bare `require(`).
- Smart-cast rebinds: per plan SUMMARY.
- Closing-plan stragglers (9 sites, 6 files) migrated here, see `144-19-SUMMARY.md`.

## 4. Parity

Class-scoped compares (plans 144-02 .. 144-18) are in `144-baselines/`; every compare exited 0 (totals of the after runs, from the `.after.totals` files):
compiler-plugin 11: 161, 12: 726; consumer 18: 36; consumer-support 18: 8; mapper 08: 190, 09: 120, 10: 56; metadata-frontend 17: 140, 18: 13; model 02: 237, 17: 124;
tasty-emitter 05: 180, 06: 215, 07: 436; testkit 02: 51, 13: 107, 14: 210, 15: 75, 16: 141 (1 skipped), 18: 17; util 02: 20, 18: 20; gradle-plugin 03: 58 tests / 40 failures / 3 skipped,
04: 55 tests / 43 failures / 3 skipped (failure counts identical before and after, see section 5).

Plan 144-19, class-scoped for the stragglers: kettle-compiler-plugin (`DeepIrNestingTest`, `KettleCompilationMatchersTest`) 4 tests, 0 failures, before = after; kettle-testkit
(`AnnotationNodeMatchersTest`) 8 tests, 0 failures, before = after.

Full-module compares of the six light modules, BEFORE = master with the 17 Phase 144 source commits reverted (path-limited reverse patches), AFTER = master plus plan 19 edits.
`~/.kettle/consumer-cache` was cleared before each tree's run, trees ran sequentially; compile `e:` count 0, `w:` multiset after is the before multiset minus one line (`SuspendRuntimeBackingTest.kt`, unnecessary `!!` warning removed).

| Module | Before | After | compare |
|--------|--------|-------|---------|
| kettle-util | 16 / 0 fail / 0 skip | 20 / 0 / 0 | exit 0 with `--allow-added-class dev.kettle.util.JarEntryBytesMatchersTest` (4 new PASS cases added by plan 144-02, none changed) |
| kettle-model | 229 / 0 / 0 | 237 / 0 / 0 | exit 0 with `--allow-added-class dev.kettle.model.testing.KModuleLookupMatchersTest` (8 new PASS cases added by plan 144-02) |
| kettle-mapper | 453 / 0 / 0 | 453 / 0 / 0 | exit 0 |
| kettle-metadata-frontend | 163 / 0 / 0 | 163 / 0 / 0 | exit 0 |
| kettle-consumer-support | 40 / 0 / 0 | 40 / 0 / 0 | exit 0 |
| kettle-consumer | 45 / 0 / 0 | 45 / 0 / 0 | exit 0 |

Note: plan 144-02 added the two matcher test classes above, so the "no test class added" statement of the rules is true for the batch plans only.

## 5. Unverified here

- kettle-gradle-plugin tests fail in this environment (Maven Central HTTP 429, offline launchers): baselines 58 tests / 40 failures (144-03) and 55 / 43 (144-04) are identical before and after, so only the compile gate and the identical failure sets back those two plans. Unverified until CI.
- Full runs of kettle-tasty-emitter, kettle-compiler-plugin, kettle-testkit and kettle-gradle-plugin (heavy modules).
- IDE inspections; rendering of the new `withClue` text on a real assertion failure.

## 6. CI hand-off (after the orchestrator pushes)

```
./gradlew :kettle-tasty-emitter:test --console=plain --continue
./gradlew :kettle-compiler-plugin:test --console=plain --continue
./gradlew :kettle-testkit:test --console=plain --continue
./gradlew :kettle-gradle-plugin:test --console=plain --continue
```

Expected: pass/fail/skip equal to the pre-Phase-144 commit (gradle-plugin: the same cases as before; locally 40/58 and 43/55 failures come from Maven Central 429).

## 7. Deferred

- Deferred: foreign-dirty: none (the main tree was clean for every migrated path at commit time).
- Open decision for the user: 17 per-site rows in `144-prod-ledger.tsv` with reason `produkcyjny helper testkit-main, poza zakresem wg CONTEXT` (assertions on behalf of tests inside
  `kettle-testkit/src/main`: `ConsumerJarOracle.kt` 33-34, 75, 102-133; `ScalaOracle.kt` 35, 48, 57, 133; `FixtureDescription.kt:14`; `FixtureDirectories.kt:24-25`; `ScalaVersions.kt:25`). Rewrite in a later phase, or keep. Not gaps of Phase 144.
- The 19 EXCEPTION-TYPE keeps stay unless a later phase changes the observing tests.
- TESTUTIL-03 is not ticked in REQUIREMENTS here; the orchestrator ticks it after green CI.
