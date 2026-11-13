# Phase 143 Plan 17: kettle-compiler-plugin Kotest migration, batch 1 of 6 Summary

All `assertTrue`/`assertFalse` calls in the 19 still-existing files of this batch (105 calls at HEAD 5eff133c, against 220
in the frozen list) became named Kotest matchers. The 19 migrated test classes run 57 tests, 0 failures, 0 skipped, with
identical per-case outcomes before and after.

## Skipped files

Six listed files no longer exist at HEAD (Phase 139 moved them to plugin-derive fixtures): AppliedParentAcceptanceTest,
CallableReferenceAcceptanceTest, CompanionFactoryAcceptanceTest, CompanionFactoryRelocationAcceptanceTest,
ContextParameterAcceptanceTest, DataClassUnapplyAcceptanceTest. Per-file call counts also dropped in several surviving
files for the same reason (for example ConstructorDefaultAcceptanceTest 16 to 3, DataClassAcceptanceTest 17 to 8).

## What changed

- Shapes: `isEmpty()` to `shouldBeEmpty()`, `isNotEmpty()` to `shouldNotBeEmpty()`; `x in coll` / `!in` to
  `shouldContain` / `shouldNotContain` (collection or string overload picked per receiver; the compiler checked each);
  `any { p }` to `shouldExist { p }`; `none { p }` / `assertFalse(any { p })` to `filter { p }.shouldBeEmpty()`;
  `all { p }` to `forAll { it shouldBeLessThan n }`; `a < b` to `shouldBeLessThan`; `>=`/`<=` to
  `shouldBeGreaterThanOrEqualTo` / `shouldBeLessThanOrEqualTo`; `size >= n` / `<= n` to `shouldHaveAtLeastSize` /
  `shouldHaveAtMostSize`; `endsWith` to `shouldEndWith`; `containsMatchIn(Regex)` to `shouldContain(Regex)`;
  `containsKey` to `shouldContainKey`; `Files.exists(p)` to `Path.shouldExist()` (`io.kotest.matchers.paths`);
  `x != null` then `x!!` to `val x = shouldNotBeNull()` (no `!!`); boolean properties to `shouldBeTrue()` / `shouldBeFalse()`;
  `(access and FLAG) != 0` / `== 0` to `shouldNotBe 0` / `shouldBe 0`; `a && b` split into two matcher statements.
- Messages: ones that only restated values dropped or reduced to their reason; reason-carrying ones kept verbatim in
  `withClue` (interpolated values the matcher now prints removed; values the matcher cannot print, such as `files`
  next to a `shouldBeTrue()`, kept).
- `hasField`/`hasMethod` sites (9, DataClassRuntimeBackingTest) became `module should haveField(..)` /
  `should haveMethod(..)` using the 143-05 `Matcher<ClassFacts>`, not the `shouldHaveMethod`/`shouldHaveField` wrappers
  (see Deviations).
- Imports: unused `assertTrue`/`assertFalse` removed, Kotest imports added in `dev` / `io` / `org` order.
- Editing method: manual per-site replacements; a small throwaway helper applied exact old/new text pairs I wrote by hand
  (no pattern rewriting). Evidence: compile clean and per-case parity.

## Evidence (detached worktrees at HEAD 5eff133c, `--no-daemon --rerun --continue`, `kettle-compiler-plugin` only)

Scope: the 19 edited test classes (`--tests` per FQCN). Module-wide parity is the module's last batch plan.

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-compiler-plugin-143-17.before.*`) | 57 | 0 | 0 | 0 |
| after (`kettle-compiler-plugin-143-17.after.*`) | 57 | 0 | 0 | 0 |

`test-counts.py compare` exit 0 (0 added, 0 removed). Gradle verdicts: before test BUILD SUCCESSFUL, after test BUILD
SUCCESSFUL. `compileTestKotlin --rerun` before and after: BUILD SUCCESSFUL, zero `e:`, 28 `w:` lines in both, with the
identical per-file multiset of unused-return-value warnings (diff of file-normalised lines empty).

ArrowEitherAcceptanceTest passed in both runs at this HEAD; the 2/7 failure the plan mentions was not reproduced.

The existing module-wide `kettle-compiler-plugin.before.totals` (746 tests, 0 failures) was not re-snapshotted; the
`-143-17` baseline files are class-scoped and named so they do not collide with it.

## Residual grep

`git grep -nE 'assert(True|False)\(' -- <the 19 files>` after the edits: 0 hits. No `assertTrue`/`assertFalse` import
remains in them. No line added exceeds 120 columns.

## Kept-sites ledger

None. No `assertTrue`/`assertFalse` kept, and no arbitrary-boolean `shouldBeTrue()` residue: every `shouldBeTrue()` /
`shouldBeFalse()` is on a genuine Boolean property or Boolean-returning call (`success`, `isData`, `isSealed`,
`hasInitializer`, `hasCorrespondingClass`, `emittedTasty(..)`, `Files.exists`, one `const val`).

## Deviations from Plan

- [Rule 2 - hygiene] `shouldHaveMethod`/`shouldHaveField` (143-05, kettle-testkit) return the receiver, so using them as
  statements raised 9 new `Unused return value` warnings under `-Xreturn-value-checker=full`. I did not edit the shared
  testkit file; the 9 sites use `should haveMethod(..)` / `should haveField(..)`, which has the identical failure message
  and no warning. Follow-up for whoever owns the matcher: annotate the wrappers `@IgnorableReturnValue` (or return Unit);
  sibling plans 143-18..21 will hit the same warning if they use the wrappers as statements.
- Precondition waiver (orchestrator decision): Phase 142 has no complete VERIFICATION (the IDE duplicate-fragment sweep is
  outstanding because the IDE MCP server was unreachable; that step edits no files); the 142 gate was waived for baselines.
  Phase 140 has its VERIFICATION (PASSED).
- Scratch path: this session's scratchpad used instead of the one hard-coded in the plan; files were copied from the
  worktree to the main tree and committed with an explicit pathspec instead of `git apply` of a patch.
- Six listed files absent at HEAD and per-file counts lower than the frozen list (see Skipped files).
- Baseline files named `kettle-compiler-plugin-143-17.{before,after}.*` (class-scoped), not `kettle-compiler-plugin.*`.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util NonEmptyString.kt,
QualifiedName*.kt (incl. staged deletion), KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt,
NestedClassRouting.kt, PluginDeriveFixture.kt and PluginDeriveFixtureFactoryTest.kt (neither is in this plan's list), and
the untracked phase 149/150 planning dirs.

## Requirement tick

Do NOT tick TESTUTIL-02 from this plan: kettle-compiler-plugin batches 2..6 (143-18..21 and later) and other modules
remain.

## Unverified

- IDE inspection (unused imports, redundant `!!`) not run; the compiler reported no new warnings.
- A failing-assertion run was not exercised, so message rendering of the new `withClue`/matcher forms is untested.

## Self-Check: PASSED

## Commits

- 7cdb2c71 test(143-17): migrate kettle-compiler-plugin batch 1 of 6 to Kotest matchers (19 sources + 4 baseline files)
