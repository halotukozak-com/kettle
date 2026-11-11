# Phase 143 Plan 21: kettle-compiler-plugin Kotest migration, batch 5 of 6 Summary

All 113 `assertTrue`/`assertFalse` calls in the 8 still-populated files of this batch (226 in the frozen list, 14 files)
became named Kotest matchers. The 8 migrated test classes run 40 tests, 0 failures, 0 skipped, with identical per-case
outcomes before and after.

## Skipped files

Five listed files no longer exist at HEAD feaa27d2 (moved to plugin-derive fixtures by earlier phases):
SuspendMilestoneAcceptanceTest, SuspendResultRuntimeRoundTripTest, TypeAliasAcceptanceTest,
UnsignedArithmeticAcceptanceTest, UnsignedPrimitiveAcceptanceTest. ValueClassAcceptanceTest still exists but has 0
`assertTrue`/`assertFalse` calls (already migrated or moved), so it is unedited. Per-file counts dropped in survivors
(SuspendClassMemberRuntimeRoundTripTest 33 to 25, SuspendExtension 17 to 8, TopLevelAndObject 20 to 4,
ValueClassIrProbeTest 31 to 29). Neither PluginDeriveFixture.kt nor PluginDeriveFixtureFactoryTest.kt is in the list.

Edited: SuspendClassMemberRuntimeRoundTripTest, SuspendDetectionDifferentialTest, SuspendExtensionRuntimeRoundTripTest,
SuspendOverloadRuntimeRoundTripTest, TopLevelAndObjectAcceptanceTest, TypeAliasExtractionTest,
UnsupportedFeatureSkipAcceptanceTest, ValueClassIrProbeTest.

## What changed

- Shapes: `isEmpty()` to `shouldBeEmpty()` / `isNotEmpty()` to `shouldNotBeEmpty()`; `x in coll` and `x in string` to
  `shouldContain` (collection or string overload per receiver, compiler checked); `containsKey` to `shouldContainKey`;
  `any { p }` to `shouldExist { p }`; `none { p }` to `filter { p }.shouldBeEmpty()`; `startsWith` to
  `shouldStartWith`; `contains(.., ignoreCase = true)` to `shouldContainIgnoringCase`; `x != null` then `x!!` to
  `val x = ..shouldNotBeNull()` (no `!!`); `(flags and FLAG) == 0` / `!= 0` to `shouldBe 0` / `shouldNotBe 0`;
  `a != b` to `shouldNotBe`; `total > 0` to `shouldBeGreaterThan 0`; `a && b` split into separate matcher statements
  (edge-case cleanliness check became warnings/skips empty plus two `shouldHaveSize 2`); Boolean properties and calls
  to `shouldBeTrue()` / `shouldBeFalse()`.
- Messages: ones that only restated matcher-printed values were dropped; reason-carrying ones kept verbatim in
  `withClue` (interpolated values the matcher now prints removed; values the matcher cannot print, such as
  `result.messages`, `compiled.output`, `classes.keys`, `allMembers`, kept).
- Imports: unused `assertTrue`/`assertFalse` removed (`assertEquals`/`assertNotEquals` left, out of scope), Kotest
  imports added in `dev` / `io` / `org` order. No `hasMethod`/`hasField` sites existed in this batch.
- Editing method: Python scripts of exact old/new text pairs I wrote by hand, each asserted to match exactly once,
  except one literal replace-all of the identical `reference compile failed` line (5 sites, asserted count == 5). No
  pattern rewriting. Evidence: compile clean, same warnings, per-case parity.

## Evidence (detached worktrees cut from HEAD feaa27d2, `--no-daemon --rerun --continue`, `kettle-compiler-plugin` only)

Scope: the 8 edited test classes (one `--tests` per FQCN). Module-wide parity is the module's last batch plan.

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-compiler-plugin-143-21.before.*`) | 40 | 0 | 0 | 0 |
| after (`kettle-compiler-plugin-143-21.after.*`) | 40 | 0 | 0 | 0 |

`test-counts.py compare` exit 0. Gradle verdicts: test before BUILD SUCCESSFUL, test after BUILD SUCCESSFUL.
`compileTestKotlin --rerun` before and after: BUILD SUCCESSFUL, zero `e:`, 28 `w:` lines each, identical after
normalising worktree path and line/column (diff empty), none in this plan's files. The first after-compile had one `e:`
(a nullable `facadeClass` receiver in SuspendOverloadRuntimeRoundTripTest) that was fixed before the evidence runs.

The module-wide `kettle-compiler-plugin.before.totals` was not re-snapshotted; the `-143-21` baseline files are
class-scoped and cannot collide with `-143-17` / `-143-18` / `-143-19`.

## Residual grep

`git grep -nE 'assert(True|False)\(' -- <the 9 files>` after the edits: 0 hits. No `assertTrue`/`assertFalse` import
remains. No added line exceeds 120 columns.

## Kept-sites ledger

None. No `assertTrue`/`assertFalse` kept. Two `shouldBeTrue()` sites are on `const val` Booleans
(`UINT_IR_MATCHES_SOURCE_VC`, `IFACE_VC_DETECTABLE_FROM_CLASSFILE` in ValueClassIrProbeTest), kept as pinned documented
constants; every other `shouldBeTrue()`/`shouldBeFalse()` is on a genuine Boolean property or call.

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 gate waived for baselines (only the file-free IDE duplicate
  sweep is outstanding); Phase 140 PASSED. Disclosed per instruction.
- Scratch path: this session's scratchpad used instead of the plan's hard-coded one; sources and baselines were copied
  from the worktree to the main tree and committed with a temp-index recipe (explicit blobs) instead of `git apply`,
  because the main-tree index holds a foreign staged deletion that must stay staged.
- Pre-edit compile log was taken in a second detached worktree at the same HEAD after the edits, not before them, with
  the same outcome (identical warnings).
- Five listed files absent at HEAD, one with zero calls, per-file counts lower than the frozen list (see Skipped files).
- Baseline files named `kettle-compiler-plugin-143-21.{before,after}.*` (class-scoped).

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util NonEmptyString.kt,
QualifiedNameTest.kt, staged deletion of QualifiedName.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt,
QualifiedRef.kt, NestedClassRouting.kt, PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, and the untracked
phase 149/150 planning dirs.

## Requirement tick

Do NOT tick TESTUTIL-02 from this plan: kettle-compiler-plugin batch 6 and other modules remain.

## Unverified

- IDE inspection (unused imports, redundant `!!`) not run; the compiler reported no new warnings.
- A failing-assertion run was not exercised, so message rendering of the new `withClue`/matcher forms is untested.

## Self-Check: PASSED

## Commits

See the `test(143-21)` commit on master (8 sources, 4 baseline files, this SUMMARY).
