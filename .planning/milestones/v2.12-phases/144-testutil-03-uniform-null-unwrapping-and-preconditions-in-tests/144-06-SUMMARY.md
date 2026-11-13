# Phase 144 Plan 06 Summary: kettle-tasty-emitter null unwrapping and preconditions, batch 06

Test-side `!!`, `?: error` and `check` in 7 kettle-tasty-emitter test files are now Kotest `shouldNotBeNull()` / `shouldBeInstanceOf` / `withClue`; per-testcase parity is identical.

## What changed

Base commit both worktrees were cut from: a43c846ef070e679f8362fc4e79dec35860d5c89.

Live inventory at that base: 142 sites in 7 files (bang 105, check 36, `?: error` 1). All were converted; none stays.

| Construct | Before | After | Replacement |
|-----------|--------|-------|-------------|
| `..)!!` closing a call (`visitMethod(..)`, `child(..)`), one or several lines | 68 lines (3 of them chain two) | 0 | `..).shouldNotBeNull()` |
| `spec.moduleInternalName!!` | 27 | 0 | `spec.moduleInternalName.shouldNotBeNull()` |
| `RuntimeBackingSpec.of(..)!!` | 5 | 0 | `.shouldNotBeNull()` |
| `ex.message!!` / `diagnostic!!` before `shouldContain` | 2 | 0 | `.shouldNotBeNull() shouldContain ..` |
| `check(result is BackingResult.Backed) { .. }` (incl. `expected`) | 34 | 0 | `result.shouldBeInstanceOf<BackingResult.Backed<T>>()` as a statement (message restated the type, dropped) |
| `check(.. is BackingResult.Skipped)` | 1 | 0 | `result.shouldBeInstanceOf<BackingResult.Skipped>()` |
| `check(result.success) { "reference compile failed:\n" + output }` | 1 | 0 | `withClue({ .. }) { result.success.shouldBeTrue() }` (message carries the compiler output, lazy) |
| `System.getProperty(..) ?: error(msg)` | 1 | 0 | `withClue(msg) { System.getProperty(..).shouldNotBeNull() }` |

The explicit type argument matters: `shouldBeInstanceOf<BackingResult.Backed<*>>()` smart-casts `result` to `Backed<*>`, so `result.value.moduleBytes` fails to compile (`Any?`). The argument is the real payload type: `ModuleFacadeRuntimeBacking.Applied` (ModuleFacadeRuntimeBackingTest, one site in OperatorAliasRuntimeBackingTest) and `RootBytesWithSkips` (OperatorAliasRuntimeBackingTest). The bare statement form smart-casts the local `val` (measured in 144-MEASUREMENTS section 2), so later `result.value` uses stay unchanged.

Scripted rewrites (disclosed): `)!!` -> `).shouldNotBeNull()`, `moduleInternalName!!` -> `moduleInternalName.shouldNotBeNull()` and the `check(result is BackingResult.Backed)` line by Perl one-liners in ModuleFacadeRuntimeBackingTest, RuntimeBackingPassTest, RuntimeBackingSpecTest, Scala3TreePicklerTest; every `)!!` in those files ends a single call (a `visitMethod` or `child` or `of` result), proven by compile and the parity run. OperatorAliasRuntimeBackingTest and MutableObjectRuntimeBackingTest by a small Python script choosing the type argument from the `val result =` line above, then compile-checked.

## Evidence

| Module | Before (tests/fail/err/skip) | After | compare exit |
|--------|------------------------------|-------|--------------|
| kettle-tasty-emitter (7 classes) | 215/0/0/0 | 215/0/0/0 | 0 |

Compile: `e:` 0 after; `w:` multiset identical before and after (50 lines each, normalised for path and position). Run with `--offline` and an external init script forcing scala3-library 3.9.0 for the testFixtures configurations.

## Residual

`residual.py` with the shared ledger and `144-06-keep.tsv`: `UNEXPLAINED 0`. No `!!`, `check(` or `error(` remains in the plan's files. The files hold 2 `assume` mentions before and 2 after (unchanged; none touched).

## Kept sites

None. `144-06-keep.tsv` holds only its header.

## Ledgers

- Boolean fallback: none.
- Type ledger: 0 `check(a == b)` / `check(a != b)` sites; "no mismatched-type site found".
- Exception-type sites examined: no `shouldThrow<IllegalStateException>`, `catch (e: Exception)` or `runCatching` wraps a converted construct in these files; the `MutableObjectRuntimeBackingTest` property initialiser failure (missing system property) is not observed by any test.
- Smart-cast rebinds: none needed as new names; the bare `shouldBeInstanceOf` statement smart-casts the local `val result` / `expected` (ModuleFacadeRuntimeBackingTest 30, OperatorAliasRuntimeBackingTest 5 incl. the Skipped one).
- Name clashes: none (no member `fail`, `check`, `require` or `error` in these files).
- Production-source sites seen: none, no `src/main` file edited.
- Matchers used: Kotest `shouldNotBeNull` (102 sites plus the `withClue` one), `shouldBeInstanceOf` (35), `withClue` (2), `shouldBeTrue` (1).

## Deferred: foreign-dirty

None; the main tree was clean at start and every migrated path was clean at commit time.

## Deviations

None. Plan counts (148 sites) were stale after Phase 150 and earlier plans; the live inventory above was used.

## Unverified

- Failing-assertion render of the new `withClue` and matcher texts was not run (only the passing path is exercised).
- IDE inspections and full-module runs were not run (CI does that).
