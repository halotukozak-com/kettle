# Phase 144 Plan 12: kettle-compiler-plugin batch 12 Summary

12 test files in kettle-compiler-plugin now unwrap nulls with `shouldNotBeNull()` and state preconditions as Kotest or domain matchers; the 18 exception-type sites in `PluginDeriveFixture.kt` stay; per-testcase parity is identical (726 tests, compare exit 0).

Base: master f1d13404 (both worktrees). Requirement TESTUTIL-03 stays open (later batches).

## What changed

Live inventory (`residual.py` in the after worktree): 40 sites outside the shared keep ledger in 12 files, plus the 18 `PluginDeriveFixture.kt` ledger rows. Result: 0 unexplained, 18 kept, `ASSUME 1` (the `Assumptions.assumeFalse` in `PluginDeriveFixtureFactoryTest`, untouched).

| Kind | Replacement |
|------|-------------|
| `requireNotNull`/`checkNotNull` with message (ValueClassAcceptanceTest, ValueClassMemberPositionAcceptanceTest x4, ArrowSourceFixture, PluginDeriveFixture property lookup) | `withClue(msg) { x.shouldNotBeNull() }`; the three/four Position sites bind `val xCtor = withClue(..) { accessFlagsOf(..).shouldNotBeNull() }` because a cast made inside the block would be lost outside |
| bare `requireNotNull(spec.entryPointFqn/Method)` (4, inside call argument lists) | `.shouldNotBeNull()` |
| `?: error(..)` (ValueClassIrProbeTest 7, ValueClassMemberBridgeAcceptanceTest 2, IrProbeSupport 3, FactoryTest 1) | `withClue(msg) { x.shouldNotBeNull() }`; lazy `withClue({ .. })` where the message calls `toString`/`map` (`realMember`, `named`, `qualifiedName`) |
| `else -> error(..)` in the two enum `parse` companions | `else -> fail(..)` (Kotest, `Nothing`) |
| `error(..)` tail of `classIn` (DifferentialSupport) | `fail(..)` |
| `check(result.success)` (VarargIrProbeTest, IrProbeSupport) | `result.shouldCompile()` |
| labelled `check(result.success)` (DifferentialSupport, KettleEmittedClasspath) | `withClue(label) { result.shouldCompile() }` |
| `check(result.passed) { failureMessage }` | `result.shouldHavePassed()` (existing `PluginDeriveFixtureMatchers`) |
| `check(x.isNotEmpty())`, `check(size == 1)`, `check(total > 0)`, `check(lastDot > 0)`, `check(expect in SET)`, `check(exitCode == OK)` | `shouldNotBeEmpty()`, `shouldHaveSize 1`, `shouldBeGreaterThan 0`, `shouldContain`, `shouldBe`, each under `withClue` (message carries the directory/compiler output) |

`PluginDeriveFixture.kt`: 12 converted (lines 36, 72, 145, 148, 440, 452, 478, 510, 563, 564, 625, 626), 18 kept per the shared ledger. No scripted rewrite of source shapes; edits were exact-string per-site replacements with occurrence-count assertions.

## Evidence

| Module | Before | After | compare |
|--------|--------|-------|---------|
| kettle-compiler-plugin (77 classes, filters from `scope-tests.py`) | tests=726 failures=0 errors=0 skipped=0 | tests=726 failures=0 errors=0 skipped=0 | exit 0, allowed additions 0 |

Test count was 726 on both sides before trusting compare. Compile (`compileTestKotlin --rerun`, `--offline`, `force36.init.gradle`): `e:` 0 before and after; normalised `w:` multiset 11 lines, identical. Baselines: `144-baselines/kettle-compiler-plugin-144-12.{before,after}.{totals,cases}`. Master moved to f221d3ef during the run (144-07, 144-13, 144-14 only); none touches kettle-compiler-plugin.

## Residual

`residual.py --ledger 144-keep-ledger.tsv --ledger 144-12-keep.tsv --assume-count <12 files>`: `UNEXPLAINED 0`, `ASSUME 1`. `git grep '!!'` over the 12 files: one hit, a KDoc comment line in `IrProbeSupport.kt` (`classOrNull!!.owner.classIdOrFail` quoting production code).

## Kept sites

18 rows in `PluginDeriveFixture.kt`, all already in `144-keep-ledger.tsv` (EXCEPTION-TYPE, `PluginDeriveEmitChecksTest` asserts `shouldThrow<IllegalStateException>`); lines 295 and 305 both kept because the `files = null` test does not say which fires. `144-12-keep.tsv` holds only its header.

## Ledgers

- Boolean fallback (`a || b`): none rewritten (the `||` checks in `PluginDeriveFixture.kt` are kept sites).
- Type ledger: 6 `==`/`in` sites checked (`ktFiles.size == 1` Int/Int, `lastDot > 0` Int/Int, `total > 0` Int/Int, `exitCode == OK` same enum, `expect in ENTRY_POINT_OPTIONAL` enum in Set of enum); no mismatched-type site found.
- Exception-type sites examined: the 12 converted `PluginDeriveFixture` sites are not reached by any `shouldThrow<IllegalStateException>`; lines 625/626 run inside `runCatching`, which catches `AssertionError` as it caught `IllegalArgumentException`; support helpers (`captureIrModule`, `classIn`, `named`, `compilePlainFixtureJar`, `KettleEmittedClasspath.finish`) have no `shouldThrow`/`catch (e: Exception)` wrapper in the module.
- Smart-cast rebinds: `ValueClassMemberPositionAcceptanceTest` 4 (`privateCtor`, `markerCtor`, `pointyPrivateCtor`, `plainCtorAccess` now the `withClue` result); `ValueClassIrProbeTest` `byName`, `irVis`, `kmClass`, `primaryCtor`, `entry` bound from `withClue` results.
- Name clashes: `PluginDeriveFixtureRunner.run` declares a local `fun fail(message)`; none of the converted `fail(..)` calls (enum companions) is in that scope, and the added `io.kotest.assertions.fail` import does not change `run` (local wins).
- Production-source sites seen: none.

## Matchers used

`shouldCompile` (4 sites + 2 under `withClue`), `shouldHavePassed` (1).

## Deferred: foreign-dirty

None (all 12 paths clean in the main tree at commit time).

## Deviations from Plan

None.

## Unverified

- Failing-assertion render of the new `withClue` texts was not exercised (only the passing path runs).
- Full kettle-compiler-plugin suite not run; IDE inspections not run.
- The fixture-parse error paths (`parse` else branches, `check`-to-matcher sites in `deriveFor`/`run`) are not exercised by any failing test, so their new `AssertionError` type is unobserved.
