# Phase 143 Plan 22: kettle-compiler-plugin Kotest migration, batch 6 of 6 + module gate Summary

All remaining `assertTrue`/`assertFalse` calls in kettle-compiler-plugin (8 files, 75 calls) became named Kotest
matchers, and the module parity gate passes: 746 tests, 0 failures, 0 errors, 0 skipped before and after, identical
per-case outcomes (`test-counts.py compare` exit 0). `git grep -E 'assert(True|False)\(' -- kettle-compiler-plugin`
is empty at the worktree HEAD after the edits.

## Files migrated

Listed in the plan (6 files, 48 calls in the frozen list, 29 left at HEAD):
ValueClassMangledMemberAcceptanceTest (3 calls at HEAD), ValueClassMemberBridgeAcceptanceTest (12),
ValueClassMemberPositionAcceptanceTest (6), WhenOverSealedAcceptanceTest (5), support/ArrowEmittedClasspath (2),
support/KModuleNormalizer (1).

Gate additions (files with calls that no batch plan listed; introduced by Phases 138-140): fixture/PluginDeriveEmitChecksTest
(45 calls) and support/DefaultGroundTruthSupport (1). PluginDeriveFixture.kt and PluginDeriveFixtureFactoryTest.kt
(foreign-dirty in the main tree) contain no `assertTrue`/`assertFalse` at HEAD, so nothing there was touched.

## What changed

- Shapes: `x.isEmpty()` to `shouldBeEmpty()`, `!isEmpty()` to `shouldNotBeEmpty()`; `any { p }` to `shouldExist { p }`;
  `none { p }` to `filter { p }.shouldBeEmpty()`; `contains` / `in` to `shouldContain` (receiver types read: `Set<String>`,
  `List<String>`); `containsKey` to `shouldContainKey` / `shouldNotContainKey`; `(flags and F) != 0` to `shouldNotBe 0`,
  `== 0` to `shouldBe 0`; `a && b` flag check split into two matcher statements; Boolean values (`success`, `passed`,
  `Map<String, Boolean>` values) to `shouldBeTrue()` / `shouldBeFalse()`.
- Messages: restating ones dropped; reason-carrying ones kept verbatim in `withClue`; interpolated collection dumps the
  matcher now prints were removed, ones it cannot print (`compiled.output`, `result.messages`, `render()`) kept.
- Imports: unused `assertTrue`/`assertFalse` removed, Kotest imports added (`assertEquals`/`assertThrows` untouched).
- Method: a Python script of exact old/new text pairs (each asserted to match once) for the hand-written sites. For
  PluginDeriveEmitChecksTest only, five anchored line regexes were used on shapes that are unambiguous in that file:
  `assertTrue/False(<violations call>.isEmpty())` (13 + 20 lines, `violations` returns `List<String>`),
  `assertTrue(x.passed, x.failureMessage)` (5), `assertTrue/False(runFixture(..).passed)` (2 + 3); each regex asserted its
  exact expected count. Evidence: zero compile errors, identical warnings, full-module per-case parity.

## Evidence (detached worktree cut from HEAD b9d8fd8f, `kettle-compiler-plugin`)

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-compiler-plugin.before.*`, existing baseline) | 746 | 0 | 0 | 0 |
| after (`kettle-compiler-plugin.after.*`) | 746 | 0 | 0 | 0 |

`test-counts.py compare` exit 0, "allowed additions: 0". Gradle verdicts: compileTestKotlin before BUILD SUCCESSFUL, after
BUILD SUCCESSFUL; `cleanTest test --continue` after BUILD SUCCESSFUL. Compile: zero `e:`, 28 `w:` before and after,
identical after normalising worktree path and line/column; all are pre-existing return-value-checker warnings in
PluginDeriveEmitChecksTest and others, none from the new matchers.

Note: the plan text says ArrowEitherAcceptanceTest fails 2/7 before and after. In the recorded baseline and in this run the
module has 0 failures and ArrowEitherAcceptanceTest has a single PASS case, so that statement is stale; parity holds either way.

## Module residual grep

`git grep -nE 'assert(True|False)\(' -- kettle-compiler-plugin` after the edits: 0 hits. No `assertTrue`/`assertFalse`
import remains in the module.

## Kept-sites ledger

None. One `shouldBeTrue()` call is on a genuine Boolean expression that has no dedicated matcher:
PluginDeriveEmitChecksTest `runCatching { runFixture(..) }.map { !it.passed }.getOrDefault(true).shouldBeTrue()`
(an either-throws-or-fails check, assertion unchanged).

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 gate waived for baselines (only the file-free IDE duplicate
  sweep is outstanding); disclosed per instruction, same as 143-16.
- Scratch path: this session's scratchpad instead of the plan's hard-coded one; sources committed with a temp-index recipe
  (explicit blobs) instead of `git apply`, because the main-tree index holds a foreign staged deletion.
- Two gate-range files outside the plan list migrated (PluginDeriveEmitChecksTest, DefaultGroundTruthSupport), as the
  plan's range rule requires.
- Per-file call counts at HEAD are lower than the frozen list for the listed files.
- Pre-edit compile log taken in the same worktree before any edit (Gradle started concurrently with reading); after-compile
  used `--rerun`.

## Deferred: foreign-dirty

None of this plan's paths were dirty in the main tree. Untouched foreign WIP: PluginDeriveFixture.kt,
PluginDeriveFixtureFactoryTest.kt, NestedClassRouting.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt,
QualifiedRef.kt, NonEmptyString.kt, QualifiedNameTest.kt, staged deletion of QualifiedName.kt, untracked phase 149/150
planning dirs.

## Requirement tick

Not performed here (orchestrator owns REQUIREMENTS.md): kettle-compiler-plugin module gate is complete, but TESTUTIL-02
spans other modules.

## Unverified

- IDE inspections (unused imports, redundant `!!`) not run.
- No failing-assertion run, so rendering of the new `withClue`/matcher failure messages is untested.
- Reported only this module; other modules' gates are separate plans.

## Self-Check: PASSED
