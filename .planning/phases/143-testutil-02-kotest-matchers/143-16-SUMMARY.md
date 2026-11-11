---
phase: 143-testutil-02-kotest-matchers
plan: 16
subsystem: testing
tags: [kotest, matchers, kettle-testkit, test-migration, module-gate]
requires:
  - phase: 143-05
    provides: ClassFactsMatchers and the pre-143 kettle-testkit baseline
  - phase: 143-13
  - phase: 143-14
  - phase: 143-15
provides:
  - kettle-testkit test batch 4 of 4 (7 listed files + 1 unlisted gate file, 109 assertTrue/assertFalse calls) on Kotest matchers
  - kettle-testkit module gate: zero assertTrue/assertFalse left, full-module per-case parity
key-files:
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ (TargetNameSpikeTest, TooNewMetadataVersionAssemblyTest, ValueClassConsumerProofTest, VarargFixtureTest, VersionSkewConsumerProofTest, Wave1CollisionTest, Community2AllEightCollisionTest)
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseCanaryTest.kt
completed: 2026-11-11
---

# Phase 143 Plan 16: kettle-testkit Kotest migration, batch 4 of 4 and module gate Summary

All 109 `assertTrue`/`assertFalse` calls in the 7 listed files (104, per plan) plus `Community2AllEightCollisionTest.kt`
(5 calls, in no plan's list; migrated here under the gate range rule) are Kotest matchers. Module residual grep
`git grep -E 'assert(True|False)\(' -- kettle-testkit`: 0 hits, no JUnit `assertTrue`/`assertFalse` import left. All listed files
existed; none skipped. `assertEquals` sites are out of scope.

## What changed

- `isEmpty()/isNotEmpty()` -> `shouldBeEmpty()/shouldNotBeEmpty()`, `"s" in x` / `!in` -> `x shouldContain/shouldNotContain "s"`,
  `any { p }` -> `shouldExist { p }`, `none { p }` -> `filter { p }.shouldBeEmpty()`, `Files.exists(p)` -> `p.shouldExist()`
  (`io.kotest.matchers.paths`), `hasMethod` -> `shouldHaveMethod` (143-05), `a != b` -> `a shouldNotBe b`,
  `all { it.location.fileName != NES("<unknown>") }` -> `forAll { ... shouldNotBe NES("<unknown>") }` (5 sites),
  Boolean values / `.success` -> `shouldBeTrue()/shouldBeFalse()`.
- Two compound conditions rewritten to matchers: TargetNameSpikeTest `contains("erasure") || contains("double definition")` ->
  `output should (containIgnoringCase("erasure") or containIgnoringCase("double definition"))`; VersionSkewConsumerProofTest
  `otherDiagnostics.isNotEmpty() || d.skipped.isNotEmpty()` -> `(otherDiagnostics.size + d.skipped.size) shouldBeGreaterThan 0`.
- Messages: every message is kept verbatim as `withClue(...)` (all `.success` sites keep the compiler `output`); only the
  `hasMethod` messages (restating the member list) were dropped. Some `withClue` lines exceed 120 columns, as the original message lines did.

## Method and scripted-rewrite disclosure

A throwaway Python rewriter (not committed; string/template-aware call parser, one rule per shape, import sorter) did the
rewrite; its shapes are the ones listed above, 7 residual compound sites (listed above) were fixed by hand. Evidence: compile
clean plus full-module per-case parity.

## Evidence (detached worktree cut from HEAD 0d7cc449, `cleanTest test`, `--no-daemon`, `--rerun`, whole kettle-testkit)

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-testkit.before.totals`, 143-05) | 408 | 0 | 0 | 1 |
| after (`kettle-testkit.after.totals`, this plan) | 414 | 0 | 0 | 1 |

`test-counts.py compare kettle-testkit.before kettle-testkit.after --allow-added-class dev.kettle.testkit.ClassFactsMatchersTest`
exits 0: per-case outcomes identical, the only addition is the 6 `ClassFactsMatchersTest` cases from 143-05 (408 + 6 = 414).
`compileTestKotlin`: BUILD SUCCESSFUL, zero `e:`, 7 `w:` lines, all pre-existing unused-return-value warnings in untouched
code (ScalaVersionsTest:71, TastyQueryReadBackTest:69, CompanionFixtureTest x3, DefaultBridgeFixtureTest, TargetNameSpikeTest:192
`fold`) -- same set as 143-13/14/15. Artifacts: `143-baselines/kettle-testkit.after.totals` and `.cases`.

## Kept-sites ledger

None. No `assertTrue`/`assertFalse` and no arbitrary-boolean `shouldBeTrue()` on a compound condition remain; the only
`shouldBeTrue()/shouldBeFalse()` sites are boolean properties/calls (`success`, `isSuccess`, `plainJarHasClass(...)`, `hasAnnotation`,
`leadingVarargRefused`, etc.).

## Module residual grep

`git grep -nE 'assert(True|False)\(' -- kettle-testkit`: empty (0).

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no VERIFICATION (file-free IDE duplicate sweep outstanding); gate
  waived for baselines. Phase 140 PASSED.
- Scratch path/worktree: this session's scratchpad and a worktree cut from current HEAD; committed with a temp-index recipe (main
  tree index holds a foreign staged deletion of kettle-util QualifiedName.kt) instead of `git apply`.
- `Community2AllEightCollisionTest.kt` migrated here (gate range rule), 5 calls.
- Pre-edit compile log not captured separately; warning set compared against the 143-13/14/15 summaries (identical 7).
- No `kettle-testkit/build.gradle.kts` change was needed (no Kotest-induced regression).

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util NonEmptyString.kt,
QualifiedNameTest.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt, NestedClassRouting.kt,
PluginDeriveFixture*.kt, the staged QualifiedName.kt deletion, and the untracked phase 149/150 planning dirs.

## Requirement tick

Do NOT tick TESTUTIL-02: other modules (e.g. kettle-gradle-plugin, 143-23) are still open. kettle-testkit module gate is met.

## Unverified

- IDE inspections (unused imports, redundant casts) not run; ktlint not run.

## Self-Check: PASSED
