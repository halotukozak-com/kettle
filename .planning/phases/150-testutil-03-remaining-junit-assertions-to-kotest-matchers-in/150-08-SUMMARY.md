---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 08
subsystem: testing
tags: [kotest, junit-migration, kettle-tasty-emitter]
requires: ["150-04", "150-06"]
provides:
  - 5 kettle-tasty-emitter test files free of JUnit assertion calls
requirements-completed: []
metrics:
  completed: 2026-11-12
---

# Phase 150 Plan 08: kettle-tasty-emitter batch Summary

291 JUnit assertion calls in 5 kettle-tasty-emitter test files became Kotest matchers; the class-scoped before/after run is
identical (121 tests, 0 failures, `compare` exit 0).

## What changed

Files: `OperatorAliasRuntimeBackingTest`, `RuntimeBackingPassTest`, `RuntimeBackingSpecTest`, `Scala3ShapeGroundTruthTest`,
`Scala3TastyEmitterTest` (all in `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter`). Shapes rewritten:
`assertEquals(e, a)` to `a shouldBe e`; `assertEquals(n, x.size)` to `x shouldHaveSize n` / `x.shouldBeEmpty()`;
`assertArrayEquals` to `shouldBe`; `assertNull`/`assertNotNull` to `shouldBeNull()`/`shouldNotBeNull()` (the `reason!!` uses
became a bound `val reason = ....shouldNotBeNull()`); `assertInstanceOf<T>(x)` to `x.shouldBeInstanceOf<T>()` (result bound
where the original bound it); `assertThrows<T> {}` to `shouldThrow<T> {}`. Messages that carry a reason or a rendered value
became `withClue(...) { ... }`; messages of the form `"<name> was: ${<same collection>}"` on size checks were dropped because
`shouldHaveSize` prints the values.

Catalogue matchers used (150-06, `dev.kettle.emitter.support`): `shouldHaveNames` 5 sites, `shouldHaveRootAndModule` 3 sites
(the root/module(/simple) assertEquals/assertNull runs in RuntimeBackingSpecTest, found by regex on consecutive lines of the
same receiver; null module maps to `assertNull(...moduleInternalName?.toString())`). 150-04 matchers: no site (the spec test
does not use Scala3 tree shapes the matchers cover). 150-06 ClassFacts matchers: no site in these files.

Scripted rewrite disclosure (RuntimeBackingSpecTest, 230 of the 291 calls; the small files were hand edited):
two throwaway scripts (kept in the scratchpad, not committed): (1) a regex for the root/module/simple runs above, (2) a
parser that finds balanced `assertEquals/assertNull/assertNotNull/assertInstanceOf<T>/assertThrows<T>` calls (string and
`$$"..."` aware), splits top-level arguments, flips `assertEquals(e, a)` to `a shouldBe e`, parenthesises an operand with a
top-level infix/`to`/`?:`, wraps a third message argument in `withClue`, and refuses (leaves for hand edit) anything with a
multi-line actual, statement-external `assertEquals`, or an unusual argument count. Shape proof: a 20-site sample run was
diffed by eye before the full run; the full run converted 217 sites and bailed on 13 (multi-line expected operands and multi-line
`assertInstanceOf`), then a second pass with multi-line expected support converted those 13. The result compiled with 0 `e:`
and the scoped parity run is identical. Long `shouldBeInstanceOf` lines were wrapped by a third small edit pass.

## Evidence

- Both worktrees cut from master f2fed97d. Master later advanced to 4847f100; `git diff f2fed97d HEAD` over the 5 files is
  empty, so the hashed files are current.
- Scoped run (5 classes, `--tests 'dev.kettle.emitter.<Class>*'`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 121 | 0 | 0 | 0 |
| after | 121 | 0 | 0 | 0 |

`compare` exit 0 (0 allowed additions).
- Compile (`:kettle-tasty-emitter:compileTestKotlin`): before `e:` 0, `w:` 65 normalised lines; after `e:` 0, `w:` 63. The two
  removed warnings were "Unused return value of 'Forwarder'/'parse' ... coerced to 'Unit'" in RuntimeBackingSpecTest (they came
  from the old `assertEquals` lambda shapes); no warning was added.
- Baselines: `150-baselines/kettle-tasty-emitter-150-08.{before,after}.{totals,cases}`.

## Residual grep

`git grep` of the 5 files for JUnit assertion calls/imports (RULES pattern): 0 hits. `dotted-infix.py`: no hit in these files.

## Type ledger

Checked 213 `assertEquals` sites (0 `assertNotEquals`). Sites whose static types differ:

| Site | Expected | Actual | Note |
|------|----------|--------|------|
| OperatorAliasRuntimeBackingTest, 5 reflective `invoke(...)` results (`10`, `10`, `10`, `105`, `105`) | Int | Any? | boxed Integer equals; test passes |
| OperatorAliasRuntimeBackingTest `Files.readAllBytes(..) shouldBe ...rootBytes` | ByteArray | ByteArray | arrays compared structurally by Kotest (MEASUREMENTS 1) |
| RuntimeBackingPassTest 2 `readAllBytes` array pairs; Scala3TastyEmitterTest 6 array pairs | ByteArray | ByteArray | same |
| Scala3TastyEmitterTest `emitted.uuid shouldHaveSize 16` | Int | ByteArray size | `shouldHaveSize` on ByteArray compiled (kotest arrays overload) |

No `NonEmptyString` vs `String` mismatch: the RuntimeBackingSpec name checks compare `toString()` on both sides (the
`shouldHaveNames` matcher does the same), and `NES(..)` literals meet `NES` properties. No numeric-width, Set/List or Char/Int
mismatch found.

## Non-infix matchers

`shouldHaveNames`, `shouldHaveRootAndModule` (2-3 args, by rule) and the zero-argument forms. No one-argument matcher needed
the dot form.

## Kept sites

None.

## Deferred: foreign-dirty

None of the 5 files was dirty in the main tree. The two user-owned ProbeTest files in kettle-compiler-plugin were not touched.

## Deviations

- Rule: no inspector (`forAll`/`forAny`...) was used in this plan, so the return-value-checker and failure-text measurement
  required by RULES 12.1 was not taken here; the question stays open for the first batch that needs an inspector.
- `Scala3ShapeGroundTruthTest` keeps a `withClue` around the version check because its message names the `-PscalaTestVersion`
  flag (a reason, not a restatement).
- Kept user-facing message strings verbatim even where they mention a historic phase ("the pre-Phase-38 default") since the rule
  is not to edit message text.

## Unverified

- IDE inspections; the failure rendering of the new `withClue`/matcher texts (nothing was made to fail).
- Full `kettle-tasty-emitter` suite and other modules (CI after push).
- Line length: some rewritten lines in RuntimeBackingSpecTest exceed 120 columns (long string operands); the file already had
  31 such lines before and no formatter gate was run.
