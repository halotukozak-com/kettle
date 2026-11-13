---
phase: 143-testutil-02-kotest-matchers
plan: 07
subsystem: testing
tags: [kotest, matchers, kettle-mapper, test-migration]
requires:
  - phase: 143-01
    provides: kotest-assertions-core catalog entry
provides:
  - kettle-mapper test sources (batch 1 of 3, 12 files) on Kotest matchers
  - kettle-mapper testImplementation(libs.kotest.assertions.core)
affects: [143-08, 143-09]
key-files:
  modified:
    - kettle-mapper/build.gradle.kts
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ (12 test files, see below)
  created:
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-mapper.before.totals
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-mapper.before.cases
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-mapper.after.totals
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-mapper.after.cases
requirements-completed: []
completed: 2026-11-10
---

# Phase 143 Plan 07: kettle-mapper Kotest migration, batch 1 of 3 Summary

All `assertTrue`/`assertFalse` calls in 12 kettle-mapper test files (223 calls at the plan's frozen
list; 222 at HEAD after Phase 142 and the mapper `data class` removal) became named Kotest matchers; the module still runs
439 tests, 0 failures, 0 skipped, with an identical per-case PASS set.

## What changed

- `kettle-mapper/build.gradle.kts`: `testImplementation(libs.kotest.assertions.core)` after the junit line.
- Files: AbstractPropertyTargetNameTest, AppliedGenericMappingTest, ClassLevelFBoundNarrowingTest,
  CompanionFactoryRelocationTest, CompanionHandleMappingTest, ConstructorDefaultMappingTest,
  ContextParameterMappingTest, CrossFileToplevelMergeTest, DataClassMappingTest, DefaultArgumentMappingTest,
  EnclosingClassTypeParamBoundRefusalTest, EnumMappingTest.
- Shapes: `isEmpty()` -> `shouldBeEmpty()`; `none { p }` / `assertFalse(any { p })` -> `filter { p }.shouldBeEmpty()`
  (failure prints the offending elements); `any { p }` -> `shouldExist { p }`; `x in coll` / `x in str` ->
  `shouldContain` (collection vs string matcher chosen per receiver type); `endsWith` -> `shouldEndWith`;
  `!x`/boolean properties -> `shouldBeFalse()`/`shouldBeTrue()`; `containsAll` -> `shouldContainAll`;
  `count >= 2` -> `shouldBeGreaterThanOrEqualTo`.
- Messages: `"unexpected diagnostics: ${...}"`-style messages that only restated values were dropped; messages carrying
  a reason kept verbatim as `withClue("...")` with the interpolated value tail removed (the matcher prints it).

## Method and scripted-rewrite disclosure

A throwaway Python rewriter (not committed) applied the unambiguous shapes above with a bracket/string-aware parser; the
`in` receiver type was chosen by a name heuristic (`render()`, `rendered`, `.reason`, `diagnostics.single()` = String,
everything else collection) and verified by compile plus the before/after parity run. The whole diff was then read and
the hand edits made for: `containsAll`, the `names.count` clue, a multi-line message, the `$functionBase` clue, the
`NonEmptyString` reason, and over-120-column lines. Evidence: compile clean, full module parity.

## Evidence (module-wide, run in a detached worktree at HEAD 3ddb042d plus these edits)

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (clean HEAD) | 439 | 0 | 0 | 0 |
| after | 439 | 0 | 0 | 0 |

`test-counts.py compare` exit 0 (identical per-case outcomes; 0 added, 0 removed). Compile: zero `e:`; the same 5
pre-existing `w:` Unused-return-value warnings before and after (ExtensionMappingTest:189, Scala3TypeMappingTest:209/223,
SuspendMappingTest:458/486), none new. Baseline note: baselines come from clean HEAD (master at 3ddb042d), not from the
older 4d02397e file-list commit, because Phase 142-01 and the mapper `data class` removal changed mapper sources and
tests after it.

## Deviations from Plan

- [Rule 1 - Bug in own rewrite] `assertTrue(x.synthesis !is Scala3DefaultForward)` was first rewritten to
  `shouldNotBeInstanceOf`, which fails on a null `synthesis` (Kotest rejects null) where the original passed. Found by
  the parity run (CrossFileToplevelMergeTest "a defaulted function keeps its full-arity overload..." FAIL); fixed by
  `(x.synthesis is Scala3DefaultForward).shouldBeFalse()`, which keeps the original null-tolerant semantics.
- Only the `before`-baseline and compile-log steps used HEAD instead of the plan's `master` literal (identical here).
- The plan's `files_modified` lists only the `.before` baselines; the `.after` artifacts were committed too.

## Commits

- 97b56927 test(143-07): migrate kettle-mapper batch 1 of 3 to Kotest matchers (sources, build file, baselines, this summary)

## Kept-sites ledger

None. `git grep -E 'assert(True|False)\(' ` over the 12 files returns 0 and no `assertTrue`/`assertFalse` imports remain.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util
NonEmptyString.kt, QualifiedName*.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt,
NestedClassRouting.kt, PluginDeriveFixture*.kt, and the untracked phase-149 dir.

## Requirement tick

TESTUTIL-02 spans 3 kettle-mapper batches and other modules: do NOT tick it from this plan. Evidence for this batch is
met (parity compare exit 0 on the full module; compile clean).

## Self-Check: PASSED
