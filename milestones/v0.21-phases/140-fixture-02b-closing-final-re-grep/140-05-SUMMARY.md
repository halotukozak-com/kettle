---
phase: 140-fixture-02b-closing-final-re-grep
plan: 05
subsystem: testing
tags: [plugin-derive-fixtures, fixture-02b, arrow, arrowCore]
requires:
  - phase: 139
    provides: 139-AFTER-plugin.cases baseline, manifest_check.py, parity_diff.py, runner keys
provides:
  - 17 arrowCore folder fixtures replacing 16 string-embedded ScalaOracle.compile tests of 4 Arrow classes
affects: [140-10]
key-files:
  created: [kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{arroweither,arrowext,arrowior,arrowoption}-*]
  modified: [ArrowEitherAcceptanceTest.kt, ArrowExtensionFunctionAcceptanceTest.kt, ArrowIorAcceptanceTest.kt, ArrowOptionAcceptanceTest.kt]
requirements-completed: []
completed: 2026-11-10
---

# Phase 140 Plan 05: Arrow Either / ExtensionFunction / Ior / Option migration

16 `@Test`s became 17 folder fixtures (all `arrowCore=true`, sharing the cached real-arrow derivation); every `ScalaOracle.compile(` site of the four classes is gone, no residue. The four `what kettle emitted ...` tests and the dual-import extension test stay as derive-only Kotlin tests (no compile call).

## Mapping (old class#name -> folder -> expect)

| Old test | Folder | Expect |
|---|---|---|
| ArrowEither#a match missing the Left case is genuinely diagnosed | arroweither-a-match-missing-the-left-case-is-genuinely | compile-error (`match may not be exhaustive.`) |
| ArrowEither#a curated Either member is reachable, or its gap is diagnosed | arroweither-a-curated-either-member-is-reachable-or-its-gap | success (`true/false`) |
| ArrowExt#a scala 3 consumer calls a real arrow extension function ... executes | arrowext-a-scala-3-consumer-calls-a-real-arrow-extension | success (`Either.Right(7)`) |
| ArrowExt#the same extension function on a value producing the opposite branch ... | arrowext-the-same-extension-function-on-a-value | success (`Either.Left(boom)`) |
| ArrowExt#a wrong receiver type is genuinely rejected | arrowext-a-wrong-receiver-type-is-genuinely-rejected | compile-error (blank scalaOptions) |
| ArrowExt#a real Arrow member with a Kotlin function-typed parameter now executes | arrowext-a-real-arrow-member-with-a-kotlin-function | success (`Either.Left(4)`) |
| ArrowIor#a scala 3 consumer constructs and reads Ior Both | arrowior-a-scala-3-consumer-constructs-and-reads-ior-both | success (`boom/7`) |
| ArrowIor#a scala 3 consumer constructs Ior Left and Ior Right | arrowior-a-scala-3-consumer-constructs-ior-left-and-ior | success (`boom/7`) |
| ArrowIor#an exhaustive three-way match ... | arrowior-an-exhaustive-three-way-match-compiles-under | success (`left:boom\|right:7\|both:boom/7`) |
| ArrowIor#a match missing the Both case is genuinely diagnosed | arrowior-a-match-missing-the-both-case-is-genuinely | compile-error |
| ArrowIor#declaration-site variance on Ior survives to the use site | arrowior-declaration-site-variance-on-ior-survives-to-a (widen), -b (narrow) | compile-success; compile-error (blank scalaOptions) |
| ArrowOption#a scala 3 consumer constructs and reads a Some | arrowoption-a-scala-3-consumer-constructs-and-reads-a-some | success (`7`) |
| ArrowOption#a scala 3 consumer references None | arrowoption-a-scala-3-consumer-references-none | success (`Option.None`) |
| ArrowOption#an exhaustive match over None and Some ... | arrowoption-an-exhaustive-match-over-none-and-some-compiles | success (`some:7\|none`) |
| ArrowOption#a match missing the None case is genuinely diagnosed | arrowoption-a-match-missing-the-none-case-is-genuinely | compile-error |
| ArrowOption#a wrong type argument is genuinely rejected | arrowoption-a-wrong-type-argument-is-genuinely-rejected | compile-error (blank scalaOptions) |

Counts: manifest rows 21 (migrate 16, stays-derive-only 5, split 0, residue 0), folders created 17, FAIL->PASS 0, factory cases added 17, removed Kotlin cases 16.

Kept in Kotlin: the five `what kettle emitted ...` / `two same-named arrow extension functions ...` tests (emitted-file and warning inspection through `ArrowEmittedClasspath`, no scalac). Runner-key gaps: none. Residue (compile site kept): none.

## Disclosures

- Literals: every `success` expected.check was pasted from the real `actual:` line (PLACEHOLDER measure run first) and equals the original `assertEquals` literal. No mismatch.
- Dual-outcome originals pinned strictly (stricter than original): the three `a match missing the X case` tests and the Either `curated member` test had an early-return / fail-with-warnings escape branch. Measured outcome: no refusal to seal, so each missing-case fixture is `compile-error` pinned to `match may not be exhaustive.` (original accepted any output containing `exhaustiv` or `match`), and the curated-member fixture is `success` `true/false`.
- Other negative controls pinned stricter than the original (which asserted only failure): arrowext wrong receiver pins `value flatten is not a member of arrow.core.Either[Nothing, Int]`; arrowior narrow pins `[E007] Type Mismatch Error`; arrowoption wrong type pins `Required: arrow.core.Option[String]`. The original `errorCount >= 1` check is implied by compile-error.
- Scalac options: originals with `werror = false` (wrong receiver, narrow variance, wrong type argument) have blank `scalaOptions=`; all others keep the runner default `-Werror`, as in the originals.
- The Ior variance test had two compiles, so it became `-a` (widen) and `-b` (narrow) folders. The manifest row lists both.
- Originals asserted no emit-time checks (W/S/files) on these consumer tests; the manifest floor was `-` for every row and no check was dropped. `kotlinStdlibJar` was on the scalac and invoke classpaths in the originals; the runner supplies it for `arrowCore` fixtures (all 17 pass).
- skipKotlinLines: all 17 folders carry `skipKotlinLines=19,20,21,22` (kt19..kt22 name all four classes whole; matching the existing `arrow-either-*` folders). Ledger files untouched; all four classes survive as Kotlin classes, so no ledger entry is stale.
- Dead helpers removed after grep -F showed no user: the `companion` `kotlinStdlibJar`, `execClasspath`, `compileConsumer`, `CompiledConsumer`, ext `compile`, and unused imports. KDoc of the four classes was updated to point at the folders.
- New Scala is brace-style .scala files (HEAD sources were indentation style).
- Task 1 and Task 2 were landed in one commit (shared worktree run) instead of two.
- Foreign dirty files in the main tree at start: none (git status clean).

## Commands

- Measure run: `./gradlew :kettle-compiler-plugin:test --no-daemon --rerun --continue --console=plain --tests PluginDeriveFixtureFactoryTest --tests Arrow{Either,ExtensionFunction,Ior,Option}AcceptanceTest` in the detached worktree: 584 s, 15 expected PLACEHOLDER failures (the two compile-success folder passed already).
- Final run, same command: 482 s, BUILD SUCCESSFUL, 338 PASSED, 0 FAILED; 17/17 of this plan's fixture cases PASSED.
- `manifest_check.py --classes ... --floor-rev <seed> --final` and `--prefix arroweither,arrowext,arrowior,arrowoption --final`: MANIFEST CHECK OK rows=21 waivers=0.
- `cases.py | sort`, `parity_diff.py --before 139-AFTER-plugin.cases`: removed=16 added=17 fail_to_pass=0 unexplained=0.
- `grep -c -F 'ScalaOracle.compile('` in the four classes: 0 each.
