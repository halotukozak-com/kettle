# Phase 143 Plan 20: kettle-compiler-plugin Kotest migration, batch 4 of 6 Summary

All 68 `assertTrue`/`assertFalse` calls in the 12 still-existing files of this batch (200 in the frozen list, 23 files)
became named Kotest matchers. The 12 migrated test classes run 35 tests, 0 failures, 0 skipped, with identical per-case
outcomes before and after.

## Skipped files

Eleven listed files no longer exist at HEAD feaa27d2 (absent, recorded and skipped): MultiFileSealedHierarchyAcceptanceTest,
MutablePropertyAcceptanceTest, NamedArgumentAcceptanceTest, NestedSealedHierarchyAcceptanceTest, NullableTypeAcceptanceTest,
OperatorOverloadAcceptanceTest, PropertyAndAccessorRuntimeBackingAcceptanceTest, SealedObjectIdentityAcceptanceTest,
SealedObjectJvm17AcceptanceTest, StdlibComparableAcceptanceTest, SuspendAbiConstructionAcceptanceTest. Neither
PluginDeriveFixture.kt nor PluginDeriveFixtureFactoryTest.kt is in the list.

## What changed

- Shapes: `isEmpty()` to `shouldBeEmpty()` / `isNotEmpty()` to `shouldNotBeEmpty()`; `x in coll` / `x in string` to
  `shouldContain` / `shouldNotContain` (collection overload for `files`/`declared`/`missing`, string overload for
  `compilerMessages` and `diff.single()`); `any { p }` to `shouldExist { p }`; `none { p }` to `filter { p }.shouldBeEmpty()`;
  `hasMethod(..)` to `ClassFileFacts.shouldHaveMethod(..)`; Boolean properties, `.success`, `Files.exists(..)` and
  `ACC_* and flag != 0` tests to `shouldBeTrue()`.
- NestedPlainClassPropertyAcceptanceTest: the private ASM `hasMethod` helper became unused once the sites moved to
  `ClassFileFacts.read(bytes).shouldHaveMethod(..)`; it and its three ASM imports were removed (the other ASM helper stays).
- Messages: restatements of matcher output dropped; reason-carrying ones kept verbatim in `withClue`.
- Imports: unused `assertTrue`/`assertFalse` removed, Kotest and `dev.kettle.testkit.shouldHaveMethod` added, ordered with the
  repo layout.
- Editing method: one throwaway Python script of exact old/new text pairs (each asserted to match exactly once) plus three
  regexes for unambiguous single-line shapes (`assertTrue(a.b.isEmpty(), ..)`, and `assertTrue/False("lit" in x, "files were: " + x)`).
  Evidence: compile clean, same warnings, per-case parity.

## Evidence (detached worktree cut from HEAD feaa27d2, `--no-daemon --rerun --continue`)

Scope: the 12 edited test classes (one `--tests` per FQCN). Module-wide parity is the module's last batch plan.

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-compiler-plugin-143-20.before.*`) | 35 | 0 | 0 | 0 |
| after (`kettle-compiler-plugin-143-20.after.*`) | 35 | 0 | 0 | 0 |

`test-counts.py compare` exit 0. Gradle: test before BUILD SUCCESSFUL, test after BUILD SUCCESSFUL.
`compileTestKotlin --rerun` before and after: BUILD SUCCESSFUL, zero `e:`, 28 `w:` lines each, identical after removing
line/column numbers, so no new return-value warnings. The module-wide `kettle-compiler-plugin.before.totals` was not
re-snapshotted; class-scoped `-143-20` baseline files cannot collide with the others.

## Residual grep

`git grep -nE 'assert(True|False)\(' -- <the 12 files>` after the edits: 0 hits; no `assertTrue`/`assertFalse` import remains;
no unused import added.

## Kept-sites ledger

None. Every `shouldBeTrue()` / `shouldBeFalse()` is on a genuine Boolean (`success`, `supportsK2`,
`overridesPrimitiveGenericSupertypeMember`, `Files.exists(..)`, parenthesised ASM access-flag tests).

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 gate waived for baselines (file-free IDE sweep outstanding); Phase 140
  PASSED. Disclosed per orchestrator instruction.
- Scratch path: this session's scratchpad used; committed with a temp-index recipe (explicit paths) instead of `git apply`,
  because the main tree index holds a foreign staged deletion of kettle-util QualifiedName.kt.
- Eleven listed files absent at HEAD (see Skipped files); 68 calls migrated instead of 200.
- Baseline files named `kettle-compiler-plugin-143-20.{before,after}.*` (class-scoped).
- ArrowEitherAcceptanceTest is not in this batch; its 2/7 pre-existing failure was not exercised.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util NonEmptyString.kt,
QualifiedNameTest.kt, staged deletion of QualifiedName.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt,
NestedClassRouting.kt, PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, and the untracked phase 149/150 planning dirs.

## Requirement tick

Not ticked here (TESTUTIL-02 spans many plans; ROADMAP/REQUIREMENTS/STATE untouched per orchestrator instruction).
