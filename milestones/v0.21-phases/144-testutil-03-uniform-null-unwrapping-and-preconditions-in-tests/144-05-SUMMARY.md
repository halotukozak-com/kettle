---
phase: 144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests
plan: 05
subsystem: testing
tags: [kotest, shouldNotBeNull, withClue, kettle-tasty-emitter]
requires:
  - phase: 144-01
    provides: measurements, rules, tools
provides:
  - kettle-tasty-emitter batch 05 (16 test files) free of test-side !!, check and error
affects: [144-06, 144-07, 144-19]
key-files:
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ (16 files, listed below)
metrics:
  completed: 2026-11-12
---

# Phase 144 Plan 05: kettle-tasty-emitter tests, batch 05 Summary

Null unwrapping and preconditions in 16 kettle-tasty-emitter test files now use `shouldNotBeNull()`, `shouldBeInstanceOf`, `withClue` + matcher and `fail`; per-testcase outcomes are identical (180 tests, 0 failures, compare exit 0).

## What changed

Base commit both worktrees were cut from: a43c846ef070e679f8362fc4e79dec35860d5c89 (master). Live inventory at that HEAD: 60 sites (!! 34, check 19, error 7 of which `?: error` 3) as planned; all 60 rewritten, none kept.

| Construct | Before | After | Rewritten as |
|-----------|--------|-------|--------------|
| `x!!` (value used) | 34 | 0 | `x.shouldNotBeNull()`; `)!!` after a multi-line call became `).shouldNotBeNull()`; `args!![0]` became `args.shouldNotBeNull()[0]`; `it.nameRef!!` inside a lambda became `it.nameRef.shouldNotBeNull()` |
| `check(result.success) { "...failed:\n" + output }` | 5 | 0 | `withClue("..." + result.output) { result.success.shouldBeTrue() }` (message carries the compiler output) |
| `check(x is BackingResult.Backed/Skipped)` (message restated the value or none) | 13 | 0 | `x.shouldBeInstanceOf<BackingResult.Backed<Applied>>()` / `<BackingResult.Skipped>()` statement form (contract smart cast, compile-verified) |
| `check(Files.exists(tastyFile)) { lazy walk }` | 1 | 0 | `withClue({ ... }) { tastyFile.shouldExist() }` (lazy overload, the directory walk only runs on failure) |
| `result as? Backed<..> ?: error("expected Backed, got $result")` | 3 | 0 | `result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()` bound to `backed` (message only restated the value) |
| `error(..)` in `when` branches and a tail `while(true)` branch | 4 | 0 | `fail(..)` from `io.kotest.assertions` |

Scripted rewrite disclosure: the `)!!` -> `).shouldNotBeNull()` line-end replacement in `ClassFileEditorTest.kt` (13 identical sites, each the result of `writer.visitMethod(..)` bound to a local val) and the `'check(result.success)'` / `'check(x is T)'` text shapes were applied by exact-text replacement in a small script; evidence is compile with zero `e:` plus the per-testcase parity compare.

Files (16): AbstractFlagGroundTruthTest, ArrowShapeGroundTruthTest, CaseClassRuntimeBackingTest, CaseClassShapeAcceptanceTest, ClassFileEditorTest, ClassLevelFBoundShapeAcceptanceTest, ClassPicklerTest, CompanionClassWriterTest, CompanionFieldRuntimeBackingTest, CtorDefaultForwarderRuntimeBackingTest, DefaultForwarderRuntimeBackingTest, EnumRuntimeBackingTest, GenericTypeAliasGroundTruthTest, JvmDescriptorsTest, KettleClassFileWriterTest, MinimalClassRoundTripTest (all under kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/).

## Evidence

| Module | Run | tests | failures | errors | skipped |
|--------|-----|-------|----------|--------|---------|
| kettle-tasty-emitter (16 classes, class-scoped) | before | 180 | 0 | 0 | 0 |
| kettle-tasty-emitter (16 classes, class-scoped) | after | 180 | 0 | 0 | 0 |

- `test-counts.py compare` exit code: 0 (no allowed additions).
- Compile: `e:` 0 before and after; the normalised `w:` multiset is identical (49 lines before, 49 after).
- Worktree note: `--offline` plus an init script forcing scala3-library 3.9.0 on testFixtures configurations (local dependency-resolution workaround, not committed).

## Residual

`residual.py` over the 16 files with `144-keep-ledger.tsv` and `144-05-keep.tsv`: `UNEXPLAINED 0`. `git grep '!!'` over the 16 files: no hit. No `assume*` call exists in these files (count 0 before and after).

## Kept sites

None. `144-05-keep.tsv` holds only its header line.

## Ledgers

- Boolean fallback (`a || b`): none.
- Type ledger: 0 `==`/`!=` conditions among the rewritten `check` sites (all were `is T`, a Boolean flag `success`, or `Files.exists`); no mismatched-type site found.
- Exception-type sites examined: `productProxy` `InvocationHandler` in `CaseClassRuntimeBackingTest` (its `error` sites became `fail`; the only wrappers in the file are `shouldThrow<InvocationTargetException>` around `Method.invoke` on a different object, the proxy handler throws only on an unexpected method), `ClassPicklerTest.coreTagSequence` (the file's `shouldThrow<IllegalArgumentException>` sites wrap production `ClassPickler`, not this helper), `KettleClassFileWriterTest` constant-pool reader (no wrapper). No EXCEPTION-TYPE site found.
- Smart-cast rebinds: `CaseClassRuntimeBackingTest` 6 statement-form (4 `Backed`, 2 `Skipped`) `shouldBeInstanceOf` (smart cast then `result.value.rootBytes` etc.; the type argument is the real `CaseClassRuntimeBacking.Applied` because `Backed<*>` yields `Any?` and failed to compile), `EnumRuntimeBackingTest` 4 (`EnumRuntimeBacking.Applied`), `CompanionFieldRuntimeBackingTest` 1 (`ModuleFacadeRuntimeBacking.Applied`), `DefaultForwarderRuntimeBackingTest` 4 (3 bound `val backed`, 1 statement), `CaseClassRuntimeBackingTest` also 2 `Skipped` statements counted in its 6, `CtorDefaultForwarderRuntimeBackingTest` 1 (`Skipped`). No other rebinding needed.
- Name clashes: none (no member or top-level `fail` in these files; the imported Kotest `fail` resolves, verified by compile of `else -> fail(..)` as `Nothing`).
- Production-source sites seen: none (no `src/main` edit).

## Matchers used

`shouldNotBeNull` (34), `shouldBeTrue` on `result.success` (5, inside `withClue`), `shouldBeInstanceOf` (16: 13 from `check`, 3 from `?: error`), `shouldExist` (paths, 1), `fail` (4).

## Deferred: foreign-dirty

None: the main-tree status was clean when the plan started.

## Deviations

None. `Backed<*>` was tried first and replaced by the concrete payload type argument because the star projection erased `value` to `Any?` (compile error); this is a typing choice, not a behaviour change.

## Unverified

- A failing-assertion render of the new `withClue`/matcher messages was not exercised.
- IDE inspections were not run; the full kettle-tasty-emitter suite was not run (class-scoped only; CI covers it).
- First scoped runs of both sides used a malformed filter set (a header line leaked into the `eval`), giving 180 vs 13 tests; both sides were rerun with the 16 correct `--tests` filters and the reported numbers come from the rerun.
