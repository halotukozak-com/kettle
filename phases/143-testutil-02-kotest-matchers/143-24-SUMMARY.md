# Phase 143 Plan 24: kettle-gradle-plugin Kotest migration, batch 2 of 2 and module gate Summary

All 56 `assertTrue`/`assertFalse` calls in the 9 listed kettle-gradle-plugin test files (all still present at HEAD
c5a8e723, call counts match the frozen list) became named Kotest matchers. The module-wide gate holds: 84 tests,
1 failure, 0 errors, 4 skipped before and after, identical per-case outcomes.

## What changed

- Shapes: `x in str` / `str.contains` to `shouldContain` (`String`); `startsWith` to `shouldNotStartWith`;
  `Regex.containsMatchIn` to `shouldContain(Regex)`; `any { p }` to `shouldExist { p }` (collection overload);
  `none { p }` to `filter { p }.shouldBeEmpty()` (prints the offenders); `isNotEmpty()` to `shouldNotBeEmpty()`;
  `isNotBlank()` to `shouldNotBeBlank()`; `==` / `!=` to `shouldBe` / `shouldNotBe`; `a == x || a == y` to
  `shouldBeIn listOf(x, y)`; `Files.exists` to `Path.shouldExist()`; `Files.notExists` to `shouldNot exist()`;
  `leakFindings.isEmpty()` (StringBuilder) to `toString().shouldBeEmpty()`; `a && b` to two `shouldBeTrue()`
  statements; plain Booleans to `shouldBeTrue()` / `shouldBeFalse()`.
- Messages: every reason-carrying message kept verbatim in `withClue`; the trailing `$cp` / `$output` / `$entries`
  dumps dropped where the matcher already prints the actual value (the same data), kept where the message was the only
  carrier (for example the `$runCp`/`$runtimeCp` in the kotlin-stdlib-missing clue, `$nameResult.output` on the
  hostile-neighbour clue, `negativeControl.output`).
- Imports: unused `assertTrue`/`assertFalse` removed (`assertEquals`, `assertNull`, `assertNotEquals` imports remain
  where still used), Kotest imports added in dev / io / org / java order.
- Editing method: two throwaway scripted exact-string replacements (scratchpad, not committed), one pair per site,
  each asserted to match exactly once; the receiver's static type was read by hand per site. Evidence: full diff
  reviewed, compile clean, per-case before/after parity below.

## Evidence (detached worktrees at HEAD c5a8e723, `--no-daemon --rerun --continue`, full `:kettle-gradle-plugin:test`)

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-gradle-plugin.before.*`, untouched HEAD, re-run this plan) | 84 | 1 | 0 | 4 |
| after (`kettle-gradle-plugin.after.*`, edited HEAD) | 84 | 1 | 0 | 4 |

`test-counts.py compare before after` exit 0 (0 added, 0 removed, no outcome change). Also compared against the
committed 143-05 baseline in master (`kettle-gradle-plugin.before.*`, committed): exit 0. The before side was
re-measured here (26 min 53 s, run concurrently with the after side, 26 min 47 s) instead of trusting the 143-05
baseline blindly, because Phases 138-142 landed in between; the re-measurement equals the committed baseline, so
the committed `before.*` files were left untouched. The single failure in both is the known environment failure
`SbtPluginArrowValidationTest` (BUILD FAILED on that test only, both sides).

`compileTestKotlin --rerun` before (untouched HEAD) and after: BUILD SUCCESSFUL, zero `e:`, and the per-file `w:`
multiset (47 lines, all pre-existing "Unused return value" warnings, none from Kotest matchers) is identical.

## Module residual grep

`git grep -nE 'assert(True|False)\(' -- 'kettle-gradle-plugin/*.kt'`: 0 hits. No file outside the plan lists
contained calls (range rule: nothing extra to migrate). No `assertTrue`/`assertFalse` import remains in the 9 files.

## Kept-sites ledger

No `assertTrue`/`assertFalse` kept. Arbitrary-boolean residue kept as `(cond).shouldBeTrue()` inside `withClue`:

- `spike/SbtPluginHostileNeighborTest.kt` (hostile-artifact check) `hostileArtifact != null ||
  nameResult.output.contains("asm", ignoreCase = true)`: `||` of a nullable-presence test and a substring test, no
  single matcher.

The other `shouldBeTrue()` / `shouldBeFalse()` calls are on genuine Boolean values (`purityVerdictYes`,
`tastyVerdictYes`, `verdictYes`, `supportOnCp`, `hasAsm`, `hasKotlinMetadata`, `negativeControl.succeeded`,
`result.succeeded`).

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 gate waived for baselines, as in 143-23.
- Scratch path: this session's scratchpad used instead of the hard-coded one; files landed with a temp-index commit of
  explicit paths (main-tree index holds a foreign staged deletion) instead of `git apply`.
- Both module sides measured in parallel in two worktrees rather than reusing the 143-05 baseline alone (see Evidence).
- `shouldNotExist` does not exist in 6.2.6, so `Files.notExists` became `shouldNot exist()`;
  `shouldContainAnyOf` is not available for `String` here, so the `unapply`/`copy` check became
  `["unapply", "copy"] shouldExist { it in output }`.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util
NonEmptyString.kt, QualifiedNameTest.kt, staged deletion of QualifiedName.kt, KotlinDecls.kt, Scala3Tree.kt,
MinimalClassDef.kt, QualifiedRef.kt, NestedClassRouting.kt, PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt,
and the untracked phase 149/150 planning dirs.

## Requirement tick

kettle-gradle-plugin module gate closed. Do NOT tick TESTUTIL-02 from this plan: other modules remain.

## Unverified

- IDE inspection (unused imports) not run; the compiler reported no new warnings.
- A failing-assertion run was not exercised, so message rendering of the new `withClue`/matcher forms is untested.
- `shouldNot exist()` for `Files.notExists` differs from `notExists` only for unreadable paths; not exercised.

## Self-Check: PASSED
