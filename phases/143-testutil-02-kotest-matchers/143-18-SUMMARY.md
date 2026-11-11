# Phase 143 Plan 18: kettle-compiler-plugin Kotest migration, batch 2 of 6 Summary

All 105 `assertTrue`/`assertFalse` calls in the 15 still-existing files of this batch (199 in the frozen list, 25 files)
became named Kotest matchers. The 15 migrated test classes run 48 tests, 0 failures, 0 skipped, with identical per-case
outcomes before and after.

## Skipped files

Ten listed files no longer exist at HEAD 018baf8c (moved or removed by earlier phases): DefaultArgumentAcceptanceTest,
DelegatedPropertyAcceptanceTest, ExpectActualDefaultAcceptanceTest, ExtensionRuntimeRoundTripTest,
FunInterfaceAcceptanceTest, FunctionLiteralWithReceiverAcceptanceTest, FunctionTypeAcceptanceTest,
GenericConstructorInferenceAcceptanceTest, GenericOverrideBoxingAcceptanceTest, GenericSignatureAcceptanceTest.
Per-file counts also dropped in several survivors (EnumClassCaseAcceptanceTest 14 to 4, FBoundAcceptanceTest 20 to 5,
ExtensionAcceptanceTest 16 to 6). Neither PluginDeriveFixture.kt nor PluginDeriveFixtureFactoryTest.kt is in the list.

## What changed

- Shapes: `x in coll` / `!in` to `shouldContain` / `shouldNotContain` (collection or string overload per receiver, compiler
  checked); `containsKey` to `shouldContainKey` / `shouldNotContainKey`; `isEmpty()` to `shouldBeEmpty()`;
  `isNotEmpty()` to `shouldNotBeEmpty()`; `none { p }` / `assertFalse(any { p })` to `filter { p }.shouldBeEmpty()`;
  `any { p }` to `shouldExist { p }`; `all { p }` to `forAll { .. shouldNotBe .. }`; `count >= 2` to
  `filter { p }.shouldHaveAtLeastSize(2)`; `a < b` to `shouldBeLessThan`; `a == 0 || a == 1` to `shouldBeIn listOf(0, 1)`;
  `Files.exists` to `Path.shouldExist()`; Boolean properties/calls and `const val`s to `shouldBeTrue()` / `shouldBeFalse()`;
  `Regex.containsMatchIn` to `shouldContain(Regex)`.
- `hasField`/`hasMethod` sites (EnumRuntimeBackingTest, 13) became `shouldHaveField` / `shouldHaveMethod` statements
  (143-05 wrappers, now `@IgnorableReturnValue` on master): no new return-value warnings.
- Messages: ones that only restated matcher-printed values were dropped; reason-carrying ones kept verbatim in `withClue`
  (interpolated values the matcher prints removed; values it cannot print, such as `result.messages`, kept).
- Imports: unused `assertTrue`/`assertFalse` removed, Kotest imports added in `dev` / `io` / `org` order.
- Editing method: two throwaway Python scripts applying exact, hand-written old/new text pairs (each asserted to match
  exactly once). One regex shape: the seven `assertTrue(module ... .hasDefault,)` chains in
  ExpectActualDefaultExtractionTest (unambiguous, count asserted = 7, then verified by compile and parity run).

## Evidence (detached worktrees: before at HEAD 018baf8c, after = HEAD plus edits; `--no-daemon --rerun --continue`)

Scope: the 15 edited test classes (one `--tests` per FQCN). Module-wide parity is the module's last batch plan.

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-compiler-plugin-143-18.before.*`) | 48 | 0 | 0 | 0 |
| after (`kettle-compiler-plugin-143-18.after.*`) | 48 | 0 | 0 | 0 |

`test-counts.py compare` exit 0. Gradle verdicts: test before BUILD SUCCESSFUL, test after BUILD SUCCESSFUL.
`compileTestKotlin --rerun` before and after: BUILD SUCCESSFUL, zero `e:`, 28 `w:` lines each, identical after
path normalisation (diff empty).

The module-wide `kettle-compiler-plugin.before.totals` was not re-snapshotted; the `-143-18` baseline files are
class-scoped and named so they cannot collide with it or with `-143-17`.

## Residual grep

`git grep -nE 'assert(True|False)\(' -- <the 15 files>` after the edits: 0 hits; no `assertTrue`/`assertFalse` import
remains. No added line exceeds 120 columns.

## Kept-sites ledger

None. No `assertTrue`/`assertFalse` kept. One derived-Boolean `shouldBeTrue()` under `withClue` stays in
ExpectActualDefaultExtractionTest (`mppHas`, a local `any {}` result also compared via `assertEquals` just above); it is
a genuine Boolean value, not an `||` residue.

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no complete VERIFICATION (the file-free IDE duplicate-fragment
  sweep is outstanding because the IDE MCP server was unreachable); the 142 gate was waived for baselines. Phase 140
  PASSED.
- Scratch path: this session's scratchpad used instead of the one hard-coded in the plan; committed with a temp-index
  recipe (explicit paths) instead of `git apply` of a patch, because the main tree's shared index holds a foreign staged
  deletion of kettle-util QualifiedName.kt.
- Ten listed files absent at HEAD and lower per-file counts (see Skipped files).
- Baseline files named `kettle-compiler-plugin-143-18.{before,after}.*` (class-scoped).
- The before-compile log was taken from a second pristine worktree at HEAD (editing had already started in the first),
  not from the edit worktree.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util NonEmptyString.kt,
QualifiedNameTest.kt, staged deletion of QualifiedName.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt,
QualifiedRef.kt, NestedClassRouting.kt, PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, and the untracked
phase 149/150 planning dirs.

## Requirement tick

Do NOT tick TESTUTIL-02 from this plan: kettle-compiler-plugin batches 3..6 and other modules remain.

## Unverified

- IDE inspection (unused imports) not run; the compiler reported no new warnings.
- A failing-assertion run was not exercised, so rendering of the new `withClue`/matcher messages is untested.
- ArrowEitherAcceptanceTest is not in this batch; its 2/7 pre-existing failure was not exercised here.

## Self-Check: PASSED
