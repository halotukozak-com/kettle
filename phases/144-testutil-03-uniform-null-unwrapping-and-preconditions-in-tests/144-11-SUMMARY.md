# Phase 144 Plan 11: kettle-compiler-plugin batch 11 Summary

25 test files in kettle-compiler-plugin now unwrap nulls with `shouldNotBeNull()` and state preconditions as Kotest or domain matchers; per-testcase parity is identical (161 tests, compare exit 0).

Base: master 6767c701 (both worktrees). Requirement TESTUTIL-03 stays open (later batches).

## What changed

Live inventory in the after worktree (`residual.py`): 64 sites in 25 files (the plan listed 65; `IrModuleExtractorTest` lost one to Phase 150). Result: 0 sites remain, 0 kept, `UNEXPLAINED 0`, `ASSUME 0` before and after.

| Kind | Before | After | Replacement |
|------|--------|-------|-------------|
| `!!` | 16 | 0 | `x.shouldNotBeNull()`; `Int::class.javaPrimitiveType!!` (10 sites) became `.shouldNotBeNull()`, in `DataClassRuntimeBackingTest` bound once as `intType` |
| `requireNotNull` | 6 | 0 | `.shouldNotBeNull()`; the ones with a message became `withClue(msg) { .. }` (Arrow x3, AbstractMember x1 folded into the `val`) |
| `check(result.success) { .. }` | 15 | 0 | `result.shouldCompile()` (`dev.kettle.plugin.support`, message is in the matcher) |
| `check(exit == 0) { .. }` | 1 | 0 | `withClue({ "javap failed for $className:\n$output" }) { exit shouldBe 0 }` |
| `?: error(..)` | 24 | 0 | `withClue(msg) { x.shouldNotBeNull() }`, lazy `withClue({ .. })` where the message has a template |
| bare `error(..)` | 2 | 0 | `SuspendAbiGroundTruthTest` merge lambda -> `fail(..)`; `SuspendDetectionDifferentialTest.functionNamed` tail -> catalogue matcher |

Catalogue matchers from 144-02 used: `shouldContainFunctionNamed` (1 site, replaces the 20-line `functionNamed`/`search` helper pair, same traversal order), `Path.shouldContainEntry` (2 sites: `JvmStaticObjectMemberAcceptanceTest`, `NothingErasureAcceptanceTest`; `testFixtures(project(":kettle-util"))` was already on the compiler-plugin test classpath, so `build.gradle.kts` is untouched). `ZipFile` import dropped in `JvmStaticObjectMemberAcceptanceTest`; `KClassDecl`/`NonEmptyString` imports dropped in `SuspendDetectionDifferentialTest`.

No scripted rewrite of source shapes; all edits were per-site (a helper script only did exact-string replacement with an occurrence count check, plus the proven shape `check(result.success) { "<text>" + result.messages }` -> `result.shouldCompile()` over 15 sites, proven by compile and parity).

## Evidence

| Module | Before | After | compare |
|--------|--------|-------|---------|
| kettle-compiler-plugin (25 classes, class-scoped `--tests` filters from `scope-tests.py`) | tests=161 failures=0 errors=0 skipped=0 | tests=161 failures=0 errors=0 skipped=0 | exit 0, allowed additions 0 |

Compile (`compileTestKotlin --rerun`): `e:` 0 before and after; normalised `w:` multiset 11 lines before and after, identical (pre-existing "Unused return value" and `fromPath` deprecation). Run with `--offline` and the `force36.init.gradle` init script (scala3-library 3.9.0).
Baselines: `144-baselines/kettle-compiler-plugin-144-11.{before,after}.{totals,cases}`. Master moved to 81c27636 during the run; that commit only touched kettle-tasty-emitter test sources, none in kettle-compiler-plugin.

## Residual

`residual.py --ledger 144-keep-ledger.tsv --ledger 144-11-keep.tsv <25 files>`: `ASSUME 0`, `UNEXPLAINED 0`. `git grep '!!'` over the 25 files: no hits.

## Kept sites

None. `144-11-keep.tsv` holds only its header. `PluginDeriveFixture.kt` (18 keep sites) belongs to 144-12 and was not touched.

## Ledgers

- Boolean fallback (`a || b`): none.
- Type ledger: 1 `==` site checked (`exit == 0`, Int vs Int literal); no mismatched-type site found.
- Exception-type sites examined: `DataClassIrOriginTest` (`findClass`/`captureIrModule` run inside `try { .. } catch (_: Throwable)`: `AssertionError` is caught exactly as `IllegalStateException` was, outcome unchanged); `ConstructorDefaultGroundTruthTest`'s `runCatching`/`catch (Throwable)` blocks contain no converted site; `SuspendAbiGroundTruthTest` merge lambda runs under `ClassReader.accept` with no catch; property initialisers (`*FixtureSrcDir`) fail as initialiser errors either way. No `shouldThrow<IllegalStateException>`/`catch (e: Exception)` wrapper reaches any converted construct.
- Smart-cast rebinds: `AbstractMemberDefaultArgumentAcceptanceTest` 1 (`barDefaultRef` is now the `withClue` result, a cast made inside the block would be lost outside); `DataClassRuntimeBackingTest` 1 (`intType`); `IrModuleExtractorTest` 1 (`companion` bound from `shouldNotBeNull()`); the `forAll` flag lookups in `SuspendClassMemberRuntimeRoundTripTest` bind `flags` from the `withClue` result.
- Name clashes found: none (`fail` is not declared in any converted file or hierarchy; `shouldCompile` resolves by receiver, `SuspendOverloadRuntimeRoundTripTest` imports both the emitter and the plugin overload).
- Production-source sites seen: none (no `src/main` edit).

## Deferred: foreign-dirty

None (main tree was clean for all 25 paths at start and at commit time).

## Deviations from Plan

None. The plan said 65 sites; the live count is 64 (Phase 150 reduced `IrModuleExtractorTest`).

## Unverified

- Failing-assertion render of the new `withClue`/matcher texts was not exercised (only the passing path runs).
- Full kettle-compiler-plugin suite not run (class-scoped runs only); IDE inspections not run.
- Message shape changes accepted by the plan: `check(exit == 0)` message lost the numeric exit code text (the matcher prints expected 0 and actual).
