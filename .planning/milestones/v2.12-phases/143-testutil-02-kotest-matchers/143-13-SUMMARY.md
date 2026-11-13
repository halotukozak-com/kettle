---
phase: 143-testutil-02-kotest-matchers
plan: 13
subsystem: testing
tags: [kotest, matchers, kettle-testkit, test-migration]
requires:
  - phase: 143-05
    provides: ClassFactsMatchers (shouldHaveMethod/shouldHaveField) and the pre-143 kettle-testkit baseline
provides:
  - kettle-testkit test batch 1 of 4 (25 files, 216 assertTrue/assertFalse calls) on Kotest matchers
key-files:
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ (19 *HygieneTest/*Test files, see plan files_modified)
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ (6 files)
completed: 2026-11-11
---

# Phase 143 Plan 13: kettle-testkit Kotest migration, batch 1 of 4 Summary

All 216 `assertTrue`/`assertFalse` calls in the 25 listed kettle-testkit test files (the plan said 218; Phase 142 removed 2 in
ArrowConsumerProofTest) are named Kotest matchers. Residual grep over the 25 files: 0 hits, no `assertTrue`/`assertFalse`
import left.

## What changed

- Shapes: `x in names` -> `names shouldContain x` (string overload for `text`/`result.output`/`manifest`/type strings,
  collection overload otherwise; compiler-verified); `none { p }` / `assertFalse(any { p })` -> `filter { p }.shouldBeEmpty()`
  (prints the offenders); `any { p }` -> `shouldExist { p }`; `isEmpty()/isNotEmpty()` -> `shouldBeEmpty()/shouldNotBeEmpty()`;
  `Files.exists(p)` -> `p.shouldExist()` (`io.kotest.matchers.paths`, Path overload; the `file` package one takes `File`);
  `hasMethod/hasField` -> `shouldHaveMethod/shouldHaveField` (143-05); `size == n` -> `shouldHaveSize`; `(access and FLAG) != 0`
  -> `shouldNotBe 0` / `shouldBe 0`; `>= 1` -> `io.kotest.matchers.ints.shouldBeGreaterThanOrEqual`; `startsWith/endsWith` ->
  `shouldStartWith/shouldEndWith`; `regex.containsMatchIn(s)` -> `s shouldContain regex`; `regex.matches(s)` ->
  `s shouldMatch regex`; `x != null` -> `shouldNotBeNull()`; boolean properties -> `shouldBeTrue()/shouldBeFalse()`.
- `&&` conditions split by hand: `isNotEmpty() && all { p }` -> `shouldNotBeEmpty()` + `forAll { it.x shouldEndWith ... }`
  (ArrowConsumerProofTest x3, the inspector lambdas assert); `all { != unknown }` -> two `forAll { ... shouldNotBe ... }`
  (A1FixtureProofTest); four `mv.first() <= 2` -> four `shouldBeLessThanOrEqual 2` (SkewFixtureHygieneTest);
  `listOf(..).all { member -> refs.any { .. } }` -> `for` over members with `shouldExist` (the lambda-returning-Unit form would
  not assert); `value is String` + `as String` -> `val str = value.shouldBeInstanceOf<String>()`.
- Messages: dropped when they only restated matcher output (`: $names`, `declared were: ...`). Kept as `withClue(...)` when they
  carry a reason or context the matcher cannot print: compiler `output` on every `.success` site (the output is not a matcher
  value), `$entryName`/`${entry.name}`/`$label`/`$term` context around loops, `jar must be unsigned/single-release`, the bridge
  method, no-companion, Nothing$ shape, A1 fixture reasons, and the verbatim non-interpolated messages.
- Imports: unused JUnit imports removed, Kotest imports added, block sorted (java/javax/kotlin last).

## Method and scripted-rewrite disclosure

A throwaway Python rewriter (not committed; string/paren-aware call parser, one rule per shape) did the bulk of the
straightforward sites. Its full output was reviewed in the diff; the 6 `&&` sites, the smart-cast/inspector cases, the
lost-context messages, import receiver-type picks and long lines were fixed by hand. Evidence: compile clean (compiler
rejected every wrong receiver-type import) plus per-case parity on all 25 classes. ktlint not run (not a Gradle task here);
no added line exceeds 120 columns.

## Evidence (detached worktree off master, 25 test classes, `cleanTest test --tests ...`)

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (baseline `kettle-testkit.before.cases`, restricted to these 25 classes) | 113 | 0 | 0 | 0 |
| after | 113 | 0 | 0 | 0 |

Per-case comparison against the committed pre-143 baseline: 113 cases, 0 status differences, 0 missing. Module-wide parity is
the module's last batch plan. `compileTestKotlin --rerun`: BUILD SUCCESSFUL, zero `e:`; 7 `w:` unused-return-value warnings,
all in untouched code (ScalaVersionsTest:71 `assertThrows { parse }`, TastyQueryReadBackTest:69, CompanionFixtureTest,
DefaultBridgeFixtureTest, TargetNameSpikeTest `fold`), none new from this plan.

## Kept-sites ledger

None. No `assertTrue`/`assertFalse` and no arbitrary-boolean `shouldBeTrue()` on a compound condition remain; the only
`shouldBeTrue()` sites are boolean properties/calls (`result.success`, `ScalaVersions.atLeast`, `isCaseClass`, plain flags) and
one `||` predicate inside a `forAll` (ArrowFxCoroutinesRealLibraryConsumerProofTest) which has no matcher form.

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no VERIFICATION (file-free IDE duplicate sweep outstanding, IDE
  MCP unreachable); gate waived for baselines. Phase 140 PASSED.
- Scratch path: this run's session scratchpad used instead of the one hard-coded in the plan; the patch was applied to the main
  tree and committed with an explicit pathspec.
- Master was found broken by a sibling commit: 6d70ac74 (143-10) swept in the foreign staged deletion of
  `kettle-util/src/main/kotlin/dev/kettle/util/QualifiedName.kt` while the foreign WIP that stops importing it
  (KotlinDecls.kt, Scala3Tree.kt, ...) stayed uncommitted, so `kettle-model` no longer compiles at master. For my Gradle runs only,
  the worktree restored `QualifiedName.kt` from 5eff133c as an untracked file; it is not in this plan's commit. The orchestrator
  must restore that file (or land the QualifiedName foreign WIP) before any further module build at master.
- Call count 216 vs 218 in the frozen list (Phase 142).

## Commits

- a591f441 test(143-13): migrate kettle-testkit batch 1 of 4 to Kotest matchers (25 files)

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util NonEmptyString.kt,
QualifiedName*.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt, NestedClassRouting.kt,
PluginDeriveFixture*.kt, and the untracked phase 149/150 planning dirs.

## Requirement tick

Do NOT tick TESTUTIL-02: kettle-testkit batches 2-4 (143-14, 143-15, 143-16) and other modules are still open.

## Unverified

- Module-wide kettle-testkit parity (covered by the module's last batch plan); IDE inspections (unused imports, redundant
  casts) not run.

## Self-Check: PASSED
