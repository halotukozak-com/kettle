---
phase: 143-testutil-02-kotest-matchers
plan: 06
subsystem: testing
tags: [kotest, assertions, kettle-consumer]
requires: [143-01]
provides: [kettle-consumer tests free of assertTrue/assertFalse]
key-files:
  modified:
    - kettle-consumer/build.gradle.kts
    - kettle-consumer/src/test/kotlin/dev/kettle/consumer/*Test.kt (10 files)
  created:
    - .planning/phases/143-testutil-02-kotest-matchers/143-baselines/kettle-consumer.{before,after}.{totals,cases}
requirements-completed: [TESTUTIL-02]
completed: 2026-11-10
---

# Phase 143 Plan 06: kettle-consumer Kotest matchers Summary

All 99 `assertTrue`/`assertFalse` calls in the 10 kettle-consumer test files became named Kotest matchers, with identical test outcomes before and after.

## What changed

- `kettle-consumer/build.gradle.kts`: added `testImplementation(libs.kotest.assertions.core)` after `libs.junit.jupiter`. This module cannot depend on kettle-testkit, so it uses the catalog line directly. Plan 143-05 does not touch this file.
- 10 test files migrated by manual per-site edits (receiver type read at every `in` site). Messages that only restated values were dropped; messages carrying a reason were kept verbatim in `withClue`.
- Shapes used: `shouldExist()` on `Path` (replaces `Files.exists`), `shouldBeEmpty`, `shouldContainAll`, `shouldContain`/`shouldNotContain` (collection and string overloads), `shouldExist { }` (replaces `any`), `shouldStartWith`, `shouldNotBeBlank`, `shouldBe` (byte arrays), `shouldNotBeNull` (value-returning form inside `withClue`, replacing `!!`), `shouldBeTrue/False` on boolean helpers (`isSealed`, `hasTasty()`, `isSignatureFile`), `shouldContain Regex(..)`.
- Negated `any { }` sites were rewritten as `filter { }.shouldBeEmpty()` so a failure prints the offending elements.
- `UnsupportedFeature.reason` is a `NonEmptyString`; the Kotest string matchers need `String`, so those two sites call `.toString()`.
- Python was used only to apply literal, pre-decided text replacements per site (every replacement string was asserted to exist); no regex rewrite of unseen code, apart from the two uniform `isSignatureFile` shapes.

## Before/after evidence

| Run | Totals |
|---|---|
| before (master, clean worktree) | tests=45 failures=0 errors=0 skipped=0 |
| after | tests=45 failures=0 errors=0 skipped=0 |

`test-counts.py compare` exited 0 (identical per-case set). Compile: zero `e:` lines; the single `w:` (`Unused return value of 'assemble'`, DeterministicAssemblyTest) exists identically before and after. No coroutines or kotlin-reflect regression: the full module run, including kctfork tests, is green, so no constraint or exclude was added.

## Kept-sites ledger

None. Residual `assertTrue(`/`assertFalse(` in `kettle-consumer`: 0 (`git grep` empty). No module file outside this plan's list contained calls.

## Module residual grep

Empty.

## Deferred: foreign-dirty

None of this plan's files were dirty in the main tree. Foreign dirt present and untouched: `kettle-util` NonEmptyString.kt, QualifiedName.kt (staged deletion), QualifiedNameTest.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt, NestedClassRouting.kt, PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, and untracked phase 149/150 planning dirs.

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 has no complete VERIFICATION (the IDE duplicate-fragment sweep is outstanding because the IDE MCP server was unreachable; that step edits no files). The 142 gate was treated as satisfied for baselines. Phase 140 has its VERIFICATION (PASSED).
- Scratch path: the session scratchpad of this run was used instead of the one hard-coded in the plan.
- After `ktlint -F` the files were reformatted (wrapping of long `withClue` calls). MultiReleaseJarSupportTest.kt cannot be parsed by ktlint (collection literals, pre-existing), so its long lines were wrapped by hand.

## Unverified

- IDE inspection was not run; unused imports were checked by a script over import names (one unused `Files` import removed) plus the compiler and ktlint.

## Self-Check: PASSED
