# Phase 143 Plan 19: kettle-compiler-plugin Kotest migration, batch 3 of 6 Summary

All 130 `assertTrue`/`assertFalse` calls in the 14 still-existing files of this batch (218 in the frozen list, 17 files)
became named Kotest matchers. The 14 migrated test classes run 102 tests, 0 failures, 0 skipped, with identical
per-case outcomes before and after.

## Skipped files

Three listed files no longer exist at HEAD 118d72a8: InnerClassAcceptanceTest, InterfaceDelegationAcceptanceTest,
InternalVisibilityAcceptanceTest. Per-file counts dropped in several survivors (InheritanceAndVarianceAcceptanceTest 18
to 3, IrModuleExtractorTest 71 to 56, IntersectionBoundDispatchAcceptanceTest 11 to 5). Neither PluginDeriveFixture.kt
nor PluginDeriveFixtureFactoryTest.kt is in the list.

## What changed

- Shapes: `isEmpty()` to `shouldBeEmpty()`; `isNotEmpty()` to `shouldNotBeEmpty()`; `x in coll` / `!in` to
  `shouldContain` / `shouldNotContain` (collection or string overload per receiver, compiler checked); `any { p }` to
  `shouldExist { p }`; `none { p }` to `filter { p }.shouldBeEmpty()`; `all { p }` to `forAll { .. shouldBeTrue()/
  shouldBeFalse()/shouldNotBe .. }`; `a == b` / `a != b` to `shouldNotBe`; `x != null` / `== null` to
  `shouldNotBeNull()` / `shouldBeNull()` (the `companion!!` and `cursor!!` casts became `val x = ..shouldNotBeNull()`);
  `startsWith` to `shouldStartWith`; `Regex.matches` to `shouldMatch`; `a && b` split into two statements; Boolean
  properties and calls to `shouldBeTrue()` / `shouldBeFalse()`.
- Messages: ones that only restated matcher-printed values were dropped; reason-carrying ones kept verbatim in
  `withClue` (values the matcher cannot print, such as `result.messages` next to `result.success.shouldBeTrue()`, kept).
  In IntersectionBoundDispatchAcceptanceTest the now-unused `warningsText` local was removed.
- Imports: unused `assertTrue`/`assertFalse` removed, Kotest imports added, block ordered with the repo layout
  (others, then `java`, `javax`, `kotlin`).
- Editing method: one throwaway Python script of exact old/new text pairs (each asserted to match exactly once, except
  the three-site `reference compile failed` message shape) plus regexes for four unambiguous single-line shapes:
  `assertTrue(a.b.isEmpty())`, `assertTrue(a.b)` / `assertFalse(a.b)` on pure property chains, and `assertTrue(a.b != null)` /
  `== null`. Evidence: compile clean, same warnings, per-case parity.

## Evidence (detached worktree cut from HEAD 118d72a8, `--no-daemon --rerun --continue`)

Scope: the 14 edited test classes (one `--tests` per FQCN). Module-wide parity is the module's last batch plan.

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-compiler-plugin-143-19.before.*`) | 102 | 0 | 0 | 0 |
| after (`kettle-compiler-plugin-143-19.after.*`) | 102 | 0 | 0 | 0 |

`test-counts.py compare` exit 0. Gradle verdicts: test before BUILD SUCCESSFUL, test after BUILD SUCCESSFUL.
`compileTestKotlin --rerun` before and after: BUILD SUCCESSFUL, zero `e:`, 28 `w:` lines each, identical after
removing line/column numbers (diff empty), so no new return-value warnings.

The module-wide `kettle-compiler-plugin.before.totals` was not re-snapshotted; the `-143-19` baseline files are
class-scoped and named so they cannot collide with it or with `-143-17` / `-143-18`.

## Residual grep

`git grep -nE 'assert(True|False)\(' -- <the 14 files>` after the edits: 0 hits; no `assertTrue`/`assertFalse` import
remains. One added line initially exceeded 120 columns and was wrapped; pre-existing long lines were left alone.

## Kept-sites ledger

None. No `assertTrue`/`assertFalse` kept and no arbitrary-boolean residue: every `shouldBeTrue()` / `shouldBeFalse()` is
on a genuine Boolean property or Boolean-returning call (`success`, `isInner`, `isOuterGeneric`, `isMutable`, `isData`,
`isSealed`, `isObject`, `containsSubsequence(..)`, `Files.isRegularFile(..)`, `skippedNoOutputDir`, and similar).

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no complete VERIFICATION (the file-free IDE duplicate-fragment
  sweep is outstanding because the IDE MCP server was unreachable); the 142 gate was waived for baselines. Phase 140
  PASSED.
- Scratch path: this session's scratchpad used instead of the one hard-coded in the plan; committed with a temp-index
  recipe (explicit paths) instead of `git apply` of a patch, because the main tree's shared index holds a foreign staged
  deletion of kettle-util QualifiedName.kt.
- Three listed files absent at HEAD and lower per-file counts (see Skipped files).
- Baseline files named `kettle-compiler-plugin-143-19.{before,after}.*` (class-scoped).
- ArrowEitherAcceptanceTest is not in this batch; its 2/7 pre-existing failure was not exercised.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util NonEmptyString.kt,
QualifiedNameTest.kt, staged deletion of QualifiedName.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt,
QualifiedRef.kt, NestedClassRouting.kt, PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, and the untracked
phase 149/150 planning dirs.

## Requirement tick

Do NOT tick TESTUTIL-02 from this plan: kettle-compiler-plugin batches 4..6 and other modules remain.

## Unverified

- IDE inspection (unused imports) not run; the compiler reported no new warnings.
- A failing-assertion run was not exercised, so rendering of the new `withClue`/matcher messages is untested.

## Self-Check: PASSED
