# Phase 143 Plan 23: kettle-gradle-plugin Kotest migration, batch 1 of 2 Summary

All 146 `assertTrue`/`assertFalse` calls in the 25 listed kettle-gradle-plugin test files (all 25 still exist at HEAD
7ec9a84e, call counts match the frozen list) became named Kotest matchers. The 25 migrated classes run 65 tests,
1 failure, 4 skipped, with identical per-case outcomes before and after.

## What changed

- Shapes: `x in coll` / `!in` to `shouldContain` / `shouldNotContain` (collection or String overload by receiver; the
  compiler checked each, the unneeded overload import was pruned by compile trials); `isEmpty()` / `isNotEmpty()` to
  `shouldBeEmpty()` / `shouldNotBeEmpty()`; `any { p }` to `shouldExist { p }`; `none { p }` and `all { p }` to
  `filter { ... }.shouldBeEmpty()` (prints the offenders); `==` to `shouldBe`; `>=` to
  `shouldBeGreaterThanOrEqualTo`; `endsWith` / `startsWith` to `shouldEndWith` / `shouldNotEndWith` /
  `shouldStartWith`; `matches(Regex)` to `shouldMatch`; `Files.isDirectory` / `isRegularFile` / `exists` to
  `Path.shouldBeADirectory()` / `shouldBeAFile()` / `shouldExist()`; `x != null` plus `x!!` to
  `val x = ....shouldNotBeNull()` (no `!!`); `a && b` split into two matcher statements; StringBuilder emptiness via
  `toString().shouldBeEmpty()`.
- Messages: reason-carrying messages kept verbatim in `withClue` (lazy `withClue({ ... })` where the original message
  was a lambda that walks a directory tree); pure value restatements dropped or reduced; the `measured='$x'` part of
  two sbt version messages dropped because `shouldNotBeNull() shouldStartWith` prints it.
- Imports: unused `assertTrue`/`assertFalse` removed, Kotest imports added in dev / io / org / java order.
- Editing method: a throwaway scripted converter (scratchpad, not committed) rewrote the proven-unambiguous shapes
  above, the 20 compound / lambda-message sites were written by hand. Evidence: the diff was reviewed in full,
  compile is clean with identical warning multiset, and the per-case before/after parity run below passed.

## Evidence (detached worktrees at HEAD 7ec9a84e, `--no-daemon --rerun --continue`, `kettle-gradle-plugin` only)

Scope: the 25 edited test classes (one `--tests` per FQCN), before in an untouched HEAD worktree and after in the
edited one. Module-wide parity is left to the module's last batch plan (143-24).

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-gradle-plugin-143-23.before.*`) | 65 | 1 | 0 | 4 |
| after (`kettle-gradle-plugin-143-23.after.*`) | 65 | 1 | 0 | 4 |

`test-counts.py compare` exit 0 (0 added, 0 removed, no outcome change). The single failure in both runs is the known
environment failure `SbtPluginArrowValidationTest` (same as the 143-05 baseline: 84 tests, 1 failure, 4 skips
module-wide). Gradle verdict before and after: BUILD FAILED on that one test only (about 18 min each, run in parallel).
`compileTestKotlin --rerun`: zero `e:`, and the per-file `w:` multiset is identical before and after
(`143-23-compile-before.log` vs `143-23-compile-after2.log`, scratchpad).

## Residual grep

`git grep -nE 'assert(True|False)\(' -- <the 25 files>`: 0 hits. No `assertTrue`/`assertFalse` import remains.

## Kept-sites ledger

No `assertTrue`/`assertFalse` kept. Arbitrary-boolean residue kept as `(cond).shouldBeTrue()` inside `withClue`
(an `||` chain with no matcher):

- `ScalaConsumerDependencyTest.kt:233` five-way `||` over diagnostic substrings.
- `spike/MillClasspathOverrideProbeTest.kt:138` `"runClasspath.dest" in fooEntry || "dest" in destSegment`.
- `spike/SbtHostileNeighborProbeTest.kt:84` `hostileArtifact != null || output.contains("asm", ignoreCase = true)`.
- `spike/SbtMajorVersionSplitProbeTest.kt:141` `exactSuffixHits.isNotEmpty() || observedSuffixes.isNotEmpty()`.

The other `shouldBeTrue()` / `shouldBeFalse()` calls are on genuine Boolean values (`success`, `verdictYes`,
`supportOnCp`, `hasAsm`, `isGenuineBootstrapFailure`, `hasPlugin(..)`, `isKotlinRuntimeJar(..)` and similar locals).

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no complete VERIFICATION (only the file-free IDE
  duplicate-fragment sweep is outstanding); the 142 gate was waived for baselines. Phase 140 has its VERIFICATION
  (PASSED).
- Scratch path: this session's scratchpad used instead of the one hard-coded in the plan; files were landed with a
  temp-index commit of explicit paths (main-tree index holds a foreign staged deletion that stays staged) instead of
  `git apply`.
- Class-scoped runs instead of the full module run (orchestrator instruction); baseline files named
  `kettle-gradle-plugin-143-23.{before,after}.*` so they do not collide with the module-wide
  `kettle-gradle-plugin.before.*`.
- No listed file was missing at HEAD.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util
NonEmptyString.kt, QualifiedNameTest.kt, staged deletion of QualifiedName.kt, KotlinDecls.kt, Scala3Tree.kt,
MinimalClassDef.kt, QualifiedRef.kt, NestedClassRouting.kt, PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt,
and the untracked phase 149/150 planning dirs.

## Requirement tick

Do NOT tick TESTUTIL-02 from this plan: kettle-gradle-plugin batch 2 (143-24) and other modules remain.

## Unverified

- IDE inspection (unused imports) not run; the compiler reported no new warnings and unused overload imports were
  pruned by compile trial.
- A failing-assertion run was not exercised, so message rendering of the new `withClue`/matcher forms is untested.

## Self-Check: PASSED
