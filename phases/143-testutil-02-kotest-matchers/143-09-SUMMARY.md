---
phase: 143-testutil-02-kotest-matchers
plan: 09
subsystem: testing
tags: [kotest, matchers, kettle-mapper, test-migration]
requires:
  - phase: 143-08
    provides: kettle-mapper batches 1 and 2 on Kotest matchers
provides:
  - kettle-mapper test sources (batch 3 of 3, 6 files plus the unlisted support helper) on Kotest matchers
  - kettle-mapper module gate: zero assertTrue/assertFalse left
affects: []
key-files:
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ (SealedMappingTest, SuspendMappingTest, TypeAliasMappingTest, UnsupportedFeatureRegistryTest, ValueClassMappingTest, VarargMappingTest)
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/support/MapperTestSupport.kt
completed: 2026-11-11
---

# Phase 143 Plan 09: kettle-mapper Kotest migration, batch 3 of 3 and module gate Summary

All `assertTrue`/`assertFalse` calls in the 6 listed kettle-mapper test files (222 at HEAD; the plan's frozen list said 224
because Phase 142 removed 2 in SealedMappingTest/UnsupportedFeatureRegistryTest) plus the one in the unlisted
`support/MapperTestSupport.kt` (gate rule) became named Kotest matchers. The module runs 439 tests, 0 failures, 0 skipped,
identical per-case outcomes.

## What changed

- Shapes: `isEmpty()` -> `shouldBeEmpty()`; `none { p }` / `assertFalse(any { p })` -> `filter { p }.shouldBeEmpty()`;
  `any { p }` -> `shouldExist { p }`; `"x" in str` -> `str shouldContain "x"` (string overload; `NES(..) in names` ->
  collection overload); `x != null` / `== null` -> `shouldNotBeNull()` / `shouldBeNull()`; `x is T` ->
  `shouldBeInstanceOf<T>()`; `x !is T` -> `(x is T).shouldBeFalse()` (null-tolerant, per 143-07); `startsWith`/`endsWith`
  -> `shouldStartWith`/`shouldEndWith`; boolean properties -> `shouldBeTrue()`/`shouldBeFalse()`.
- `objectDef == null || objectDef.methods.none { p }` (3 sites) -> `objectDef?.methods.orEmpty().filter { p }.shouldBeEmpty()`.
- ValueClassMappingTest `applyMember != null` then `applyMember.params` : the value-returning form
  `val applyMember = withClue("...") { ....shouldNotBeNull() }` (a statement-form `shouldNotBeNull()` inside `withClue`
  does not smart-cast outside it; the compiler caught this).
- Messages: ones that only restated values (`unexpected diagnostics: ...`, `diagnostics: ...`, `reason: ...`) dropped;
  messages carrying a reason kept in `withClue("...")` with the interpolated value tail removed.
- Imports: unused `assertTrue`/`assertFalse` removed, Kotest imports added, import block sorted.

## Method and scripted-rewrite disclosure

A throwaway Python rewriter (not committed; bracket/string-aware call parser, one rule per shape) did the bulk; its
output was fully reviewed in the diff and the sites it could not handle (`.single().endsWith`, `startsWith` on a
`single()` receiver, `"x" in reasonFor(..)`, `single { }.valueClassMemberBridge`, multi-line lambda indentation, the
`applyMember` smart-cast) were fixed by hand. The `in` receiver type (String vs collection) was chosen by a name rule
(`NES(..)` in `names` = collection, everything else string) and verified by the compiler. Evidence: compile clean and
full-module parity. ktlint was not run (not wired as a Gradle task here; two files in the module contain collection
literals ktlint cannot parse); no added line exceeds 120 columns.

## Evidence (module-wide, detached worktree at HEAD c376f0bd plus these edits)

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (baseline `kettle-mapper.before.*`, still valid at HEAD) | 439 | 0 | 0 | 0 |
| after | 439 | 0 | 0 | 0 |

`test-counts.py compare` exit 0 (0 added, 0 removed). `compileTestKotlin --rerun`: BUILD SUCCESSFUL, zero `e:`, the same 5
pre-existing `w:` unused-return-value warnings (ExtensionMappingTest:197, Scala3TypeMappingTest:212/226,
SuspendMappingTest:463/491), none new. The `.after.totals`/`.after.cases` re-snapshot is byte-identical to the one already
committed by 143-08, so no baseline file changed.

## Module residual grep

`git grep -E 'assert(True|False)\(' -- kettle-mapper` after the edits: 0 hits. No `assertTrue`/`assertFalse` import remains.

## Kept-sites ledger

None. No `assertTrue`/`assertFalse` kept and no arbitrary-boolean `shouldBeTrue()` residue in this batch (the `||`
sites were all of the `x == null || ...none` shape, which has a matcher form).

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no complete VERIFICATION (the IDE duplicate-fragment sweep is
  outstanding because the IDE MCP server was unreachable; that step edits no files); the 142 gate was waived for baselines.
  Phase 140 has its VERIFICATION (PASSED). 142-01 SUMMARY exists.
- Scratch path: this run's session scratchpad was used instead of the one hard-coded in the plan; the patch-transplant
  step was replaced by committing from the main tree after applying the worktree diff (explicit pathspec).
- Gate rule: `support/MapperTestSupport.kt` (1 call, in no plan's list) migrated here.
- Call counts differ from the frozen list (SealedMappingTest 34 vs 35, UnsupportedFeatureRegistryTest 7 vs 8).

## Commits

- ceeface7 test(143-09): migrate kettle-mapper batch 3 of 3 to Kotest matchers (7 files)

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util NonEmptyString.kt,
QualifiedName*.kt (incl. staged deletion), KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt,
NestedClassRouting.kt (kettle-mapper main), PluginDeriveFixture*.kt, and the untracked phase 149/150 planning dirs.

## Requirement tick

kettle-mapper is complete (143-07, 143-08, 143-09). TESTUTIL-02 spans other modules: do NOT tick the requirement from this
plan; tick only the kettle-mapper line in any per-module tracking.

## Unverified

- IDE inspection (unused imports, redundant `!!` after `shouldNotBeNull`) not run; the compiler reported no new warnings.

## Self-Check: PASSED
