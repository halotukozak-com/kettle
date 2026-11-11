---
phase: 143-testutil-02-kotest-matchers
plan: 15
subsystem: testing
tags: [kotest, matchers, kettle-testkit, test-migration]
requires:
  - phase: 143-05
    provides: ClassFactsMatchers (shouldHaveMethod/shouldHaveField) and the pre-143 kettle-testkit baseline
  - phase: 143-14
    provides: conventions for the kettle-testkit batches
provides:
  - kettle-testkit test batch 3 of 4 (25 files, 193 assertTrue/assertFalse calls) on Kotest matchers
key-files:
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ (25 files, see plan files_modified)
completed: 2026-11-11
---

# Phase 143 Plan 15: kettle-testkit Kotest migration, batch 3 of 4 Summary

All 193 `assertTrue`/`assertFalse` calls in the 25 listed `consumer/` test files (the plan said 192; KotlinxIoCore has 6, not 5)
are Kotest matchers or boolean `shouldBeTrue()/shouldBeFalse()`. Residual grep over the 25 files: 0 hits, no JUnit
`assertTrue`/`assertFalse` import left. All 25 listed files exist at HEAD; none skipped. `assertEquals` sites are out of scope.

## What changed

- Same conventions as 143-13/143-14: `none { p }` -> `filter { p }.shouldBeEmpty()`, `any { p }` -> `shouldExist { p }`,
  `isEmpty()/isNotEmpty()` -> `shouldBeEmpty()/shouldNotBeEmpty()` (`io.kotest.matchers.maps` where the receiver is a Map:
  MultiFileClassGroundTruthTest `differing`, `realSplitGroups`; `io.kotest.matchers.string` for a String receiver),
  `x in c` / `x !in c` -> `c shouldContain x` / `shouldNotContain` (string vs collection overload picked per receiver, imports
  pruned to what each file uses), `hasMethod` -> `shouldHaveMethod` (143-05), `x != null` / `== null` -> `shouldNotBeNull()` /
  `shouldBeNull()`, `x is T` -> `shouldBeInstanceOf<T>()`, `(access and FLAG) != 0` -> `shouldNotBe 0` / `shouldBe 0`,
  `size >= n` -> `shouldBeGreaterThanOrEqual`, `Long > n` -> `io.kotest.matchers.longs.shouldBeGreaterThan`, regex
  `containsMatchIn` -> `shouldContain regex`, `all { p }` -> `forAll` inspector (receiver form `xs.forAll { ... }`, lambda asserts).
- `&&`/`||` conditions split into separate matcher lines (Mirror `circle is Int && square is Int`, RequestBodyFixture
  `leakedArrayNames.isEmpty() && any`, DatetimeExpectActualShapes `skippedHits.isNotEmpty() || ...` -> two `shouldBeEmpty`).
- Messages: every `.success` site keeps `withClue(...)` with the compiler `output`; reason-carrying messages kept verbatim as
  `withClue`; `hasMethod` messages and single-line `: <collection>` restatements dropped (matcher prints the value).
- `rootCause.shouldBeInstanceOf<NoSuchMethodError>()` now smart-casts, so the two `rootCause!!` became `rootCause`.

## Method and scripted-rewrite disclosure

A throwaway Python rewriter (not committed; string/paren-aware call parser, one rule per shape) did the first pass, followed by a
second table-driven pass of exact-text replacements for the shapes it left as `(cond).shouldBeTrue()` and an import
fixer. Its output was reviewed in the diff. The import fixer briefly touched the other 24 files in `consumer/`; those were
reverted with per-file `git checkout -- <file>` before any compile, and this plan's commit contains only the 25 listed files.
Evidence: compile clean plus per-case parity on all 25 classes.

## Evidence (detached worktree cut from HEAD feaa27d2, `cleanTest test --tests <25 classes>`, `--no-daemon`)

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-testkit.before.cases` from 143-05, restricted to these 25 classes) | 79 | 0 | 0 | 0 |
| after (`kettle-testkit-143-15.after.cases`) | 79 | 0 | 0 | 0 |

Per-case diff against the committed pre-143 baseline (both sides `LC_ALL=C sort`): identical, 79 PASS lines, 0 status differences, 0
missing. `compileTestKotlin --rerun`: BUILD SUCCESSFUL, zero `e:`, 7 `w:` lines, all pre-existing unused-return-value warnings in
untouched code (ScalaVersionsTest:71, TastyQueryReadBackTest:69, CompanionFixtureTest x3, DefaultBridgeFixtureTest,
TargetNameSpikeTest) -- same set as 143-13/143-14. Two `!!` warnings introduced mid-way were fixed before the final compile.
Artifacts: `143-baselines/kettle-testkit-143-15.after.cases` and `.totals` (class-scoped names).

## Kept-sites ledger

No `assertTrue`/`assertFalse` remain and no arbitrary-boolean `shouldBeTrue()` on a compound condition remains. The only
`shouldBeTrue()/shouldBeFalse()` sites are boolean properties/calls (`result.success`, `uuidIn(...)`, `forwardsToOwnPart`,
`typeExtensionPropertyRefused`, `toplevelPresent`, `overloadMarkerPresent`, `youShallNotPassPresent`, `mediaType162`).

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no VERIFICATION (file-free IDE duplicate sweep outstanding);
  gate waived for baselines. Phase 140 PASSED.
- Scratch path: this run's session scratchpad and a worktree cut from current HEAD instead of the one hard-coded in the plan.
  Committed with a temp-index recipe (main tree index holds a foreign staged deletion of kettle-util QualifiedName.kt) instead of
  `git apply`.
- Call count 193 vs 192 in the plan.
- Pre-edit compile log not captured separately; the warning set was compared against the 143-13/143-14 summaries (identical 7).

## Commits

See the `test(143-15)` commit on master.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util NonEmptyString.kt,
QualifiedNameTest.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt, NestedClassRouting.kt,
PluginDeriveFixture*.kt, the staged QualifiedName.kt deletion, and the untracked phase 149/150 planning dirs.

## Requirement tick

Do NOT tick TESTUTIL-02: kettle-testkit batch 4 (143-16) and other modules are still open.

## Unverified

- Module-wide kettle-testkit parity (module's last batch plan); IDE inspections (unused imports, redundant casts) not run;
  ktlint not run, some added `withClue` lines exceed 120 columns (the original message lines did too).

## Self-Check: PASSED
