---
phase: 143-testutil-02-kotest-matchers
plan: 10
subsystem: testing
tags: [kotest, matchers, kettle-tasty-emitter, test-migration]
requires:
  - phase: 143-05
    provides: Kotest wiring, ClassFactsMatchers, kettle-tasty-emitter before baseline
provides:
  - kettle-tasty-emitter test sources (batch 1 of 3, 24 files) on Kotest matchers
key-files:
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ (24 test files)
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFactsMatchers.kt
  created:
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-tasty-emitter.143-10.after.totals
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-tasty-emitter.143-10.after.cases
requirements-completed: []
completed: 2026-11-11
---

# Phase 143 Plan 10: kettle-tasty-emitter Kotest migration, batch 1 of 3 Summary

All 187 `assertTrue`/`assertFalse` calls in the 24 surviving files of this batch became named Kotest matchers
(0 remaining, no Kept sites). The full kettle-tasty-emitter run is identical to the pre-143 baseline: 748 tests,
0 failures, 0 errors, 0 skipped, identical per-case set.

## What changed

- 24 test files migrated. The plan's frozen list had 25 files and 195 calls; at HEAD `AuxConstructorGroundTruthTest.kt`
  no longer exists (Phase 140) and `ArrowShapeGroundTruthTest.kt` has 1 call instead of 6, hence 187.
- Shapes: `facts.hasMethod/hasField(n, d)` -> `facts shouldHaveMethod (n to d)` / `shouldHaveField`; `x in coll` / `x in str`
  -> `shouldContain` / `shouldNotContain` (collection vs string overload chosen per receiver type);
  `.contains(lit)` -> `shouldContain`; `any { }` -> `shouldExist { }`; negated `any { }` -> `filter { }.shouldBeEmpty()`;
  `isEmpty()` / `isBlank()` -> `shouldBeEmpty()` / `shouldBeBlank()` / `shouldNotBeBlank()`; `x is T` ->
  `shouldBeInstanceOf<T>()` (smart-cast, which let a redundant `as` cast go); `!= null` -> `shouldNotBeNull()`
  (replacing `!!` receivers); `Files.exists(p)` -> `p.shouldNotExist()`; `a >= b` / `a < b` ->
  `shouldBeGreaterThanOrEqualTo` / `shouldBeLessThan`; `a == b` -> `shouldBe`; `.success` -> `shouldBeTrue()/shouldBeFalse()`;
  an `&&`/`||` of `contains` calls -> two `shouldContain` or one `shouldContain Regex(..)` (`given|implicit`,
  `exhaustiv|match` with `IGNORE_CASE`), so no `||` residue.
- Messages: `withClue(...)` keeps text a matcher cannot print (scalac output next to a bare `success` flag, `AstDecoder.render`
  context, scenario reasons, `render(root)`); messages that only restated printed values (`reason was: ...`, `cause was ...`,
  `parents were: ...`) were dropped; interpolated tails were stripped from kept reasons.
- `kettle-testkit/.../ClassFactsMatchers.kt`: the eight `shouldHaveMethod/Field` and `shouldNotHaveMethod/Field` wrappers
  (infix and two-arg) got `@IgnorableReturnValue`. They return the receiver for chaining, and under
  `-Xreturn-value-checker=full` every bare call in a test raised `Unused return value of 'shouldHaveMethod'` (48 new
  `w:` lines on first compile). This is outside the plan's file list; needed to meet the plan's no-new-warnings gate.
  Plans 143-11 and later testkit-dependent batches benefit.

## Method and scripted-rewrite disclosure

A throwaway Python rewriter (not committed) applied the shapes above: it parsed each `assertTrue/False(` call with a
bracket/string-aware scanner and rewrote the condition by top-level-operator matching; the `in` receiver type was
chosen by a name heuristic (`output`, `reason`, `consumer`, `lower`, `desc` = String, everything else collection). Nine
residual sites (`||`/`&&` chains, `and`-mask comparisons, plain `Boolean` locals, `declaresMethod`) and several message
and formatting fixes were edited by hand; the whole diff was read. Evidence: compile error list drove the
import and receiver-type fixes (String vs `List<String>` for `declaredNames`; `defaultCtorDescriptor` is a `NonEmptyString`,
so one site calls `.toString()`), and the full-module before/after parity run below. ktlint cannot parse these files
(collection literals, `companion {`), so import order (java/javax/kotlin last) and wrapping were done by hand; no new
line over 120 columns was introduced.

## Evidence (detached worktree at 29170568 plus these edits, `--no-daemon`, one module per invocation)

| Run | Totals |
|---|---|
| before (143-05 baseline, kettle-tasty-emitter.before) | tests=748 failures=0 errors=0 skipped=0 |
| after (kettle-tasty-emitter.143-10.after) | tests=748 failures=0 errors=0 skipped=0 |

`test-counts.py compare` exited 0 (identical per-case set). `ClassFactsMatchersTest` re-run after the annotation:
6/6 green.

Compile hygiene: `compileTestKotlin` clean, zero `e:` lines. Before-log taken with `clean` + `--no-build-cache`
in a separate worktree at master c376f0bd (a cached compile prints no warnings, so the first before-log was discarded):
65 `w:` lines. After: 64 `w:` lines; the set differs only by one line missing after, the pre-existing
`Opt-in requirement marker ... ExperimentalCompilerApi is unresolved`, which appears only in the baseline worktree's
log (different master commit). No new `w:` line.

## Kept-sites ledger

None. Residual `assertTrue(`/`assertFalse(` in this plan's files: 0; unused JUnit imports: 0. Test files outside this
plan's list in kettle-tasty-emitter (classfile/, fixture/, remaining top-level files) still contain calls and belong to
143-11 and the closing plan.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign dirt present and untouched: kettle-util NonEmptyString.kt,
QualifiedName.kt (staged deletion), QualifiedNameTest.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt,
NestedClassRouting.kt, PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, untracked phase 149/150 planning dirs.

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no complete VERIFICATION (IDE duplicate-fragment sweep
  outstanding, IDE MCP unreachable, edits no files); treated as satisfied for baselines. Phase 140 has its VERIFICATION (PASSED).
- File list: 24 of 25 files (see What changed).
- Scope addition: `@IgnorableReturnValue` on the testkit matcher wrappers (Rule 3, blocking: otherwise 48 new warnings).
- Scratch path: this run's session scratchpad instead of the hard-coded one; the after-snapshot artifacts are named
  `kettle-tasty-emitter.143-10.after.*` so 143-11 can keep the module-final `.after` name.
- Verification ran the full module (748 tests) rather than only the edited classes.

## Unverified

- IDE inspection was not run (unused imports checked by `git grep` for the JUnit imports plus the compiler).
- Intermediate and oldest/newest Kotlin matrix legs were not re-run for this plan (test-source-only change plus a testkit annotation).

## Self-Check: PASSED
