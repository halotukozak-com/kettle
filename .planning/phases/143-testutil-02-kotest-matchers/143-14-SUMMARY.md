---
phase: 143-testutil-02-kotest-matchers
plan: 14
subsystem: testing
tags: [kotest, matchers, kettle-testkit, test-migration]
requires:
  - phase: 143-05
    provides: ClassFactsMatchers and the pre-143 kettle-testkit baseline
  - phase: 143-13
    provides: conventions for the kettle-testkit batches
provides:
  - kettle-testkit test batch 2 of 4 (25 files, 171 assertTrue/assertFalse calls) on Kotest matchers
key-files:
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ (25 files, see plan files_modified)
completed: 2026-11-11
---

# Phase 143 Plan 14: kettle-testkit Kotest migration, batch 2 of 4 Summary

All 171 `assertTrue`/`assertFalse` calls in the 25 listed `consumer/` test files are Kotest matchers or boolean
`shouldBeTrue()/shouldBeFalse()`. Residual `assertTrue|assertFalse` grep over the 25 files: 0 hits, no JUnit
`assertTrue`/`assertFalse` import left. `assertEquals` call sites were not in scope and are untouched.

## What changed

- Same conventions as 143-13: `x in c` -> `c shouldContain x`, `none { p }` -> `filter { p }.shouldBeEmpty()`,
  `any { p }` -> `shouldExist { p }`, `isEmpty()/isNotEmpty()` -> `shouldBeEmpty()/shouldNotBeEmpty()`, `Files.exists(p)` ->
  `Path.shouldExist()` (`io.kotest.matchers.paths`), `x != null` -> `shouldNotBeNull()`, `size == n` -> `shouldHaveSize`,
  `(access and FLAG) != 0` -> `shouldNotBe 0`, `x is T` -> `shouldBeInstanceOf<T>()`, regex `containsMatchIn` ->
  `shouldContain regex`, `contains(.., ignoreCase)` -> `shouldContainIgnoringCase`.
- `shouldContain`/`shouldNotContain` come from `io.kotest.matchers.collections` where the receiver is a Set/List and from
  `io.kotest.matchers.string` where it is a String (compiler-verified; files with both import both).
- `&&` conditions split into two matcher lines (Clikt Mordant diagnostics, Companion tasty keys, DataObject INSTANCE static+final,
  Jackson size/reason, Http4k/Json/Kotest probe-source references, `all { != unknown }` inspectors) or into a `forAll` inspector.
  `expectedTastyPaths.all { it in keys }` -> `keys shouldContainAll expectedTastyPaths`.
- Messages: `.success` sites keep `withClue(...)` with the compiler `output`; reason-carrying messages ("must stay refused",
  "VerifyError this test disproves", "must NOT declare", "a `data object` must have NO ...", anti-vacuity notes) kept as
  `withClue`; messages that only restated the failing collection were dropped (the matcher prints it).
- `it.reason` on `NonEmptyString` uses `.toString() shouldContain` (CharSequence, not String). `metadata.shouldBeInstanceOf<FileFacade>()`
  now supplies the smart cast, so the redundant `as` cast is gone; `bytes!!` dropped after `shouldNotBeNull()` for the same reason.

## Method and scripted-rewrite disclosure

A throwaway Python rewriter (not committed; string/paren-aware call parser, one regex rule per shape) produced the first pass
over all 25 files, then an import fixer. Its output was reviewed against the diff and the following were repaired by hand: lambda
sites it mangled (`in` inside a lambda body, a `||` lambda with a trailing comma), two multi-line lambdas whose `//` comments it
had collapsed onto one line (Jackson, Koin; restored to the original multi-line form), a comment that ended up inside a
`withClue` argument list (DefaultBridge), long lines, and the String-vs-collection import choice. Evidence: compile clean plus
per-case parity on all 25 classes.

## Evidence (detached worktree cut from HEAD 018baf8c, `cleanTest test --tests <25 classes>`)

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before (`kettle-testkit.before.cases` from 143-05, restricted to these 25 classes) | 84 | 0 | 0 | 0 |
| after (`kettle-testkit-143-14.after.cases`) | 84 | 0 | 0 | 0 |

Per-case diff against the committed pre-143 baseline: identical (84 PASS lines, 0 status differences, 0 missing).
`compileTestKotlin --rerun`: BUILD SUCCESSFUL, zero `e:`, 7 `w:` lines, all pre-existing unused-return-value warnings in
untouched code (ScalaVersionsTest:71, TastyQueryReadBackTest:69, CompanionFixtureTest x3 `fold`, DefaultBridgeFixtureTest `fold`,
TargetNameSpikeTest) -- same set as 143-13. Artifacts: `143-baselines/kettle-testkit-143-14.after.cases` and `.totals`
(class-scoped name so it cannot collide with other plans).

## Kept-sites ledger

No `assertTrue`/`assertFalse` remain. `shouldBeTrue()` on an arbitrary compound boolean (the `||` residue with no matcher form):

- `CompanionFixtureTest.kt:217` `d.skipped.isNotEmpty() || result.success` (either-or by design)
- `ConsumerJarProofTest.kt:284` `cause is NoSuchMethodError || cause is NoClassDefFoundError`
- `FidelityReachProofTest.kt:131` and `InnerClassConsumerProofTest.kt:54` `location.fileName != unknown || subject == "<module>"`
  (inside a `forAll` with `withClue`, per element)

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no VERIFICATION (file-free IDE duplicate sweep outstanding, IDE MCP
  unreachable); gate waived for baselines. Phase 140 PASSED.
- Scratch path: this run's session scratchpad and a worktree cut from current HEAD instead of the one hard-coded in the plan.
  Committed with a temp-index recipe (main tree index holds a foreign staged deletion) instead of `git apply`.
- Call count 171 as planned.
- Pre-edit compile log not captured separately; the warning set was compared against the 143-13 summary's list (identical 7).

## Commits

See the `test(143-14)` commit on master.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign WIP present and untouched: kettle-util NonEmptyString.kt,
QualifiedNameTest.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt, NestedClassRouting.kt,
PluginDeriveFixture*.kt, the staged QualifiedName.kt deletion, and the untracked phase 149/150 planning dirs.

## Requirement tick

Do NOT tick TESTUTIL-02: kettle-testkit batches 3-4 (143-15, 143-16) and other modules are still open.

## Unverified

- Module-wide kettle-testkit parity (module's last batch plan); IDE inspections (unused imports, redundant casts) not run.

## Self-Check: PASSED
