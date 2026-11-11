---
phase: 143-testutil-02-kotest-matchers
plan: 11
subsystem: testing
tags: [kotest, matchers, kettle-tasty-emitter, test-migration]
requires:
  - phase: 143-05
    provides: Kotest wiring, kettle-tasty-emitter before baseline
  - phase: 143-10
    provides: ClassFactsMatchers with @IgnorableReturnValue wrappers
provides:
  - kettle-tasty-emitter test sources (batch 2 of 3, 16 files) on Kotest matchers
key-files:
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ (16 test files)
  created:
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-tasty-emitter.143-11.after.totals
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-tasty-emitter.143-11.after.cases
requirements-completed: []
completed: 2026-11-11
---

# Phase 143 Plan 11: kettle-tasty-emitter Kotest migration, batch 2 of 3 Summary

All 211 `assertTrue`/`assertFalse` calls in the 16 files became Kotest matchers (0 `assertTrue(`/`assertFalse(` remain,
no unused JUnit imports). Full kettle-tasty-emitter run equals the pre-143 baseline: 748 tests, 0 failures, 0 errors,
0 skipped, identical per-case set (`test-counts.py compare` exit 0).

## What changed

- Shapes: `x.success` -> `shouldBeTrue()/shouldBeFalse()` (clue keeps the scalac output); `isEmpty()/isNotEmpty()/isBlank()` ->
  `shouldBeEmpty()/shouldNotBeEmpty()/shouldBeBlank()`; `x in coll|str` and `.contains(lit)` -> `shouldContain/shouldNotContain`
  (collection vs string overload by receiver); `none {}`/negated `any {}` -> `filter {}.shouldBeEmpty()`; `any {}` ->
  `shouldExist {}`; `Files.exists(p)` -> `p.shouldExist()/shouldNotExist()` (paths package); `>=`/`>` ->
  `shouldBeGreaterThanOrEqualTo/shouldBeGreaterThan`; `facts.hasMethod` -> `shouldHaveMethod`; `endsWith` ->
  `shouldEndWith`; `exhaustiv || match` ignore-case `||` -> one `shouldContain Regex("exhaustiv|match", IGNORE_CASE)`;
  a two-part `&&` of `in` checks -> two `shouldContain` on a local.
- Messages: dropped when they only restated printed values (`reason was`, `rendered was`, `refs was`, `unexpected skips`, zero-warning output,
  etc.); kept as `withClue` when they carry text the matcher cannot print (scalac output beside a bare `success` flag, why-text).
  Interpolated tails were stripped from kept why-text where the matcher prints the value.
- Long `shouldExist` lambdas were wrapped; new lines over 120 columns: none (per-file count of >120-col lines versus HEAD checked).
- Import blocks were re-sorted (ASCII, java/javax/kotlin last), which moved a few pre-existing mis-sorted lines (for example `assertThrows`).

## Method and scripted-rewrite disclosure

A throwaway Python rewriter (not committed) parsed each call with a bracket/string-aware scanner and rewrote the condition by
top-level shape; the `in` receiver was typed by a name heuristic (`output`, `reason`, `rendered`, `consumer`, `single()` ... = String,
else collection). Residual sites were hand-edited (the `||`/`&&` cases above, `ctor > 0`, `orEmpty()` String receiver
that the heuristic typed as a collection). The whole diff was read; evidence is the compile (zero `e:`), the receiver-type
fix it forced, and the full-module before/after parity run. ktlint was not run (collection literals / `companion {` are not parseable).

## Evidence (detached worktree at 018baf8c plus these edits, `--no-daemon`, one module per invocation)

| Run | Totals |
|---|---|
| before (143-05 baseline, kettle-tasty-emitter.before) | tests=748 failures=0 errors=0 skipped=0 |
| after (kettle-tasty-emitter.143-11.after) | tests=748 failures=0 errors=0 skipped=0 |

Compile hygiene (`cleanCompileTestKotlin` + `compileTestKotlin`, `--no-build-cache`, base worktree at the same HEAD vs edited
worktree): zero `e:`. 65 `w:` before, 64 after; the sets are identical modulo line-number shifts, the one missing line is the
pre-existing `Opt-in requirement marker ... ExperimentalCompilerApi is unresolved` (printed by the base worktree only). No new `w:`.

## Kept-sites ledger

No `assertTrue(`/`assertFalse(` kept. Boolean residue handled with `shouldBeTrue()/shouldBeFalse()` (no dedicated matcher):
- `ModuleFacadeRuntimeBackingTest.kt:282` `moduleClass.isInstance(module)` (reflective `Class.isInstance`, runtime-loaded class).
- `RuntimeBackingPassTest.kt` lines 785, 837, 879, 919, 1011, 1014, 1056, 1059, 1093: `declaresMethod(file, name, desc)` is a private
  helper returning Boolean.
- `Scala3ShapeGroundTruthTest.kt:82-84`: `carriesTasty(path)` private helper returning Boolean.
- `ModuleFacadeRuntimeBackingTest.kt` ~667-674: `equals.invoke(...) as Boolean` reflective results (`shouldBeTrue/False` with clue).

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign dirt present and untouched: kettle-util NonEmptyString.kt,
QualifiedNameTest.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt, NestedClassRouting.kt,
PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, untracked phase 149/150 planning dirs. Real index `git diff --cached --stat`
before committing: see handback.

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no complete VERIFICATION (IDE duplicate sweep outstanding, IDE MCP
  unreachable); treated as satisfied for baselines. Phase 140 PASSED.
- Base breakage: HEAD 6d70ac74 had accidentally deleted kettle-util `QualifiedName.kt`, so kettle-model did not compile. My first
  worktree was cut in that window; the coordinator restored the file (018baf8c) and I recut both worktrees from that commit. The file is
  not part of this commit. (An intermediate attempt to overlay the foreign dirty kettle-util edits failed to compile and was discarded.)
- Verification ran the full module (748 tests), not only the 16 edited classes; artifacts use the `.143-11.after` name (module-final
  `.after` is for the last emitter plan).

## Unverified

- IDE inspection not run; unused imports checked by a script over the kotest/testkit imports plus the compiler.
- Kotlin version-matrix legs not re-run (test-source-only change).

## Self-Check: PASSED
