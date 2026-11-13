---
phase: 143-testutil-02-kotest-matchers
plan: 08
subsystem: testing
tags: [kotest, matchers, kettle-mapper, test-migration]
requires:
  - phase: 143-07
    provides: kettle-mapper testImplementation(libs.kotest.assertions.core)
provides:
  - kettle-mapper test sources (batch 2 of 3, 17 files) on Kotest matchers
affects: [143-09]
key-files:
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ (17 test files, listed below)
completed: 2026-11-11
---

# Phase 143 Plan 08: kettle-mapper Kotest migration, batch 2 of 3 Summary

All `assertTrue`/`assertFalse` calls in 17 kettle-mapper test files (205 at the plan's frozen list; 202 at HEAD after
Phase 142) became named Kotest matchers; the module still runs 439 tests, 0 failures, 0 skipped, with an identical
per-case outcome set.

## What changed

- Files: ExtensionMappingTest, ExtensionOperatorAliasMapperTest, FBoundedMethodTypeParamNarrowingTest,
  InnerClassMappingTest, InternalNestedInterfaceAcceptanceTest, JvmAbiFactMappingTest, JvmErasureBoundsTest,
  JvmNameAlternateMemberTest, JvmStaticObjectMemberMappingTest, KotlinToScala3MapperTest, NestedClassMappingTest,
  NestedObjectSealedChildTest, NestedTypeReferenceRefusalAcceptanceTest, OperatorAliasMappingTest,
  PermittedSubclassesPrecedenceTest, PlatformTypeAliasMappingTest, Scala3TypeMappingTest.
- Shapes: `isEmpty()` -> `shouldBeEmpty()`; `none { p }` / `assertFalse(any { p })` -> `filter { p }.shouldBeEmpty()`
  (failure prints the offending elements); `any { p }` -> `shouldExist { p }`; `x in coll` / `x in str` ->
  `shouldContain` (collection vs string overload per receiver; `NonEmptyString` reasons go through `.toString()`);
  `x != null` -> `shouldNotBeNull()`; `a && b` split into one matcher per statement; `startsWith`/`endsWith` ->
  `shouldStartWith`/`shouldEndWith`; boolean properties -> `shouldBeTrue()`/`shouldBeFalse()`;
  `size >= 2` -> `shouldBeGreaterThanOrEqual`.
- `x !is T` sites became `(x is T).shouldBeFalse()` (not `shouldNotBeInstanceOf`), keeping the null-tolerant semantics of
  the original (the bug found in 143-07 was not repeated).
- `objectDef == null || objectDef.nestedX.none { p }` (5 sites) became
  `objectDef?.nestedX.orEmpty().filter { p }.shouldBeEmpty()`; `||` chains with no matcher became
  `(a || b).shouldBeTrue()` (see ledger).
- Messages that only restated values (`unexpected diagnostics: ...`, `diagnostics: ...`, `got: ...`) were dropped;
  messages carrying a reason were kept verbatim in `withClue("...")` with the interpolated value tail removed.
- Imports: unused `assertTrue`/`assertFalse` removed; Kotest imports added; ktlint -F applied (the two files with
  collection literals, KotlinToScala3MapperTest.kt and Scala3TypeMappingTest.kt, cannot be parsed by ktlint, which is
  pre-existing; they were formatted by hand). No added line exceeds 120 columns.

## Method and scripted-rewrite disclosure

Two throwaway Python scripts (not committed) were used: a bracket/string-aware rewriter for the unambiguous shapes above
and an import fixer (collection vs string overload chosen from the receiver text). The `in` receiver type was verified
by the compiler (a wrong overload fails to compile). A multi-line `x == null ||\n y.none { }` condition was mis-rewritten
by the script (it only recognised the trailing `none`); the compile caught it and it was redone by hand, and every
removed condition containing `||`/`&&` was re-read in the diff. The 25 remaining non-matching sites (`all`, `||`,
`size >=`, `forEach { assert.. }`, multi-line messages, null-checked reasons) were edited by hand. Evidence: compile clean
(zero `e:`, identical `w:` set) and full-module parity.

## Evidence (module-wide, detached worktree at HEAD 29170568 plus these edits)

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (HEAD, baseline from 143-07) | 439 | 0 | 0 | 0 |
| after | 439 | 0 | 0 | 0 |

`test-counts.py compare` exit 0 (identical per-case outcomes, 0 added, 0 removed). Compile with `--rerun`: BUILD
SUCCESSFUL, zero `e:`, the same 5 pre-existing `w:` unused-return-value warnings (line numbers aside) before and after,
none new. The `.before` baseline was reused unchanged because this plan's HEAD equals the state it was captured from
(143-07 only changed assertions, outcomes identical); `.after.totals`/`.after.cases` re-snapshotted, byte-identical to
the 143-07 ones.

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no complete VERIFICATION (the IDE duplicate-fragment sweep
  is outstanding because the IDE MCP server was unreachable; that step edits no files); the 142 gate was waived for
  baselines. Phase 140 has its VERIFICATION (PASSED). 142-01 SUMMARY exists.
- Scratch path: this run's session scratchpad was used instead of the one hard-coded in the plan.
- Call counts differ from the plan's frozen list (KotlinToScala3MapperTest 52 vs 54, Scala3TypeMappingTest 13 vs 14)
  because Phase 142 and the mapper `data class` removal changed those files after the list was frozen; all calls
  present at HEAD were migrated.

## Commits

- 61263f1a test(143-08): migrate kettle-mapper batch 2 of 3 sources to Kotest matchers (17 files)
- 45d31179 test(143-08): this summary (first commit of the pair; the sources went in 61263f1a because a shell glitch
  committed the summary alone first)

## Kept-sites ledger

None as `assertTrue`/`assertFalse`. Arbitrary-boolean residue kept as `(cond).shouldBeTrue()`, each unchanged in meaning:

| Site (file, test area) | Reason |
|---|---|
| InnerClassMappingTest.kt, `refusal.reason.contains("copy") \|\| refusal.reason.contains("component")` | `\|\|` of two substrings, no single matcher |
| NestedObjectSealedChildTest.kt, `argument.name == NES("Mem") \|\| argument.name == NES("Str")` | `\|\|` of two equalities |

`git grep -E 'assert(True|False)\(' ` over the 17 files returns 0 and no `assertTrue`/`assertFalse` imports remain.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util
NonEmptyString.kt, QualifiedName*.kt (incl. staged deletion), KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt,
QualifiedRef.kt, NestedClassRouting.kt (kettle-mapper main, not in this plan), PluginDeriveFixture*.kt, and the
untracked phase 149/150 planning dirs.

## Requirement tick

TESTUTIL-02 spans kettle-mapper batch 3 (143-09) and other modules: do NOT tick it from this plan.

## Unverified

- IDE inspection (unused imports, redundant `!!` after `shouldNotBeNull`) not run; unused imports were checked by a
  script over import names plus the compiler and ktlint.

## Self-Check: PASSED
