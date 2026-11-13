---
phase: 143-testutil-02-kotest-matchers
plan: 12
subsystem: testing
tags: [kotest, matchers, kettle-tasty-emitter, test-migration, module-gate]
requires:
  - phase: 143-05
    provides: Kotest wiring, kettle-tasty-emitter before baseline
  - phase: 143-10
    provides: ClassFactsMatchers with @IgnorableReturnValue wrappers
  - phase: 143-11
    provides: batch 2 of the module
provides:
  - kettle-tasty-emitter test sources (batch 3 of 3, 24 files) on Kotest matchers; module gate closed
key-files:
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ (24 test files)
    - kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/README.md
  created:
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-tasty-emitter.after.totals
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-tasty-emitter.after.cases
requirements-completed: []
completed: 2026-11-11
---

# Phase 143 Plan 12: kettle-tasty-emitter Kotest migration, batch 3 of 3 + module gate Summary

All 224 `assertTrue`/`assertFalse` calls in the 24 files became Kotest matchers. Module gate:
`git grep -E 'assert(True|False)\(' -- kettle-tasty-emitter` is empty (0 hits) and no file imports the JUnit
`assertTrue`/`assertFalse`. The full-module run equals the pre-143 baseline: 748 tests, 0 failures, 0 errors, 0 skipped,
`test-counts.py compare before after` exit 0.

## What changed

- The plan's frozen list said 225 calls; at HEAD it is 224 plus two prose mentions of `assertTrue(hasFlag(...))` (a KDoc in
  `TastyDumpFixture.kt` and `tastyDumpFixtures/README.md`, 226 grep hits total). The two prose mentions were reworded
  (`...hasFlag(...)` checks) so the module-wide grep is empty without a justified residue. The README is outside the plan's file list;
  edit is text-only.
- Shapes as in 143-10/143-11: `in`/`contains` -> `shouldContain/shouldNotContain` (String vs List/Set by receiver, `Map` ->
  `shouldContainKey`); `isEmpty()` -> `shouldBeEmpty()` (maps overload for `targetNames`); `any {}` -> `shouldExist {}`; `none {}`
  and negated `any {}` -> `filter {}.shouldBeEmpty()`; `Files.exists/notExists` -> `shouldExist/shouldNotExist`; `a != b` ->
  `shouldNotBe`; `contentEquals` -> `shouldBe`; `>`/`>=`/`<` -> `shouldBeGreaterThan[OrEqualTo]/shouldBeLessThan`; `(access and FLAG) != 0`
  negation -> `shouldBe 0`; `x is T` -> `shouldBeInstanceOf<T>()` (smart-cast removed one redundant `as`); `.success`,
  `.isPublic`, `.isTrait`, `hasFlag(..)`, private Boolean helpers (`isStaticMethod`) -> `shouldBeTrue()/shouldBeFalse()`.
- `||` of two `contains(.., ignoreCase = true)` (3 sites in `SealedShapeAcceptanceTest`) -> one `shouldContain Regex("exhaustiv|match",
  IGNORE_CASE)`; `&&` chains split into one matcher per conjunct (`!=` x3 in `Scala3TreePicklerTest`, `hasFlag` pairs, `padding > ...` x3).
- Messages: kept as `withClue(...)` when they carry text the matcher cannot print (scalac output, `AstDecoder.render`, why-text);
  trivially restating ones dropped.

## Method and scripted-rewrite disclosure

A throwaway Python rewriter (not committed; extension of the 143-10 one with `none`, `contentEquals`, `Files.notExists`, `!=` and a
generic Boolean `shouldBeTrue/False` fallback) rewrote 217 sites; 7 `&&`/`||` residual sites were hand-edited. A second throwaway pass
fixed receiver types from compiler errors (String vs List vs Map overloads, `BackingResult.Backed<*>`). Hazard found and fixed by
reading the whole added-lines diff: the `in` splitter mis-parsed `"Name" in names && "Handler" in names` into
`names.contains("Name") && names shouldContain "Handler"` (compiled, but would have asserted only one conjunct);
`TypeAliasShapeAcceptanceTest` now has two `shouldContain` calls. Every added line containing `&&`/`||` was inspected (all remaining ones are
inside `shouldExist`/`filter` lambdas that were in the original). Evidence: compile (zero `e:`), full-module parity run. ktlint not run
(collection literals / `companion {` are not parseable); imports sorted by script (ASCII, java/javax/kotlin last), unused removed.

## Evidence (detached worktree at 9a90bdf1 plus these edits, `--no-daemon`, one module per invocation)

| Run | Totals |
|---|---|
| before (143-05 baseline, kettle-tasty-emitter.before) | tests=748 failures=0 errors=0 skipped=0 |
| after (kettle-tasty-emitter.after) | tests=748 failures=0 errors=0 skipped=0 |

Compile hygiene (`cleanCompileTestKotlin` + `compileTestKotlin`, `--no-build-cache`, before-log at HEAD, after-log with edits): zero `e:`,
65 `w:` before and after, normalized sets identical (one new `Cast is redundant` in `ValueClassRuntimeBackingSpecTest` was removed). New lines
over 120 columns: none (two long `shouldExist` lambdas in `TargetNameAcceptanceTest` were wrapped).

## Kept-sites ledger

No `assertTrue(`/`assertFalse(` kept. Boolean residue handled with `shouldBeTrue()/shouldBeFalse()` (no dedicated matcher):
`decoded.isNotEmpty()`, `Modifier.isPublic(..)`, `forwarder.directBridgeReturn`, `bridge.returnBridged`, `forwarder.hostIsStatic`,
`isStaticMethod(..)` (private helper), `*.isTrait`, `ctorAccess.isPublic/isPrivate`, `hasFlag(..)`, `containsTag(..)`, `embedded`
(local Boolean), `KETTLE_EMITS_OPAQUE`.

## Module residual grep

`git grep -nE 'assert(True|False)\(' -- kettle-tasty-emitter` : 0 hits.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign dirt present and untouched: kettle-util NonEmptyString.kt,
QualifiedNameTest.kt, staged deletion of QualifiedName.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt,
NestedClassRouting.kt, PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, untracked phase 149/150 planning dirs.

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 140 PASSED; Phase 142 code plans landed but its file-free IDE duplicate sweep is
  outstanding (IDE MCP unreachable), so the 142 gate is waived for baselines.
- Call count 224 (not 225) and the README/KDoc prose rewording above.
- Transplant by temp-index commit (orchestrator's recipe) instead of `git apply`, because the shared main index holds a foreign staged deletion.
- Verification ran the whole module (748 tests); my first background test run overlapped a recompile, so the evidence run was repeated alone.
- No Kotest-induced regression; `kettle-tasty-emitter/build.gradle.kts` untouched.

## Unverified

- IDE inspection not run (unused imports checked by script + compiler). Kotlin version-matrix legs not re-run (test-source-only change).

## Self-Check: PASSED
