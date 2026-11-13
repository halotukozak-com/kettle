---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 07
subsystem: testing
tags: [kotest, matchers, kettle-tasty-emitter, junit-removal]
requires: ["150-01", "150-02", "150-03", "150-04", "150-05", "150-06"]
provides:
  - 21 kettle-tasty-emitter test files free of JUnit assertion calls
key-files:
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/*.kt (the 21 files listed in the plan)
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 07: kettle-tasty-emitter batch Summary

All 296 JUnit assertion calls in the 21 planned kettle-tasty-emitter test files are Kotest matchers; the class-scoped
per-testcase parity run is identical (228 tests, compare exit 0).

## What changed

- 21 files migrated (the frozen list of the plan, none skipped). Imports of `Assertions.*` / `assertThrows` dropped, Kotest
  imports added in the files' existing order.
- Mapping applied: `assertEquals(e, a)` to `a shouldBe e`; message-carrying calls to `withClue("...") { a shouldBe e }` (lazy
  `{ ... }` messages to `withClue({ ... }) { ... }`); `assertThrows` to `shouldThrow` (exception kept where used);
  `assertNotNull` to `shouldNotBeNull()` (value bound where reused); `assertNull` to `shouldBeNull()`; `assertSame` to
  `shouldBeSameInstanceAs`; `assertArrayEquals` to `shouldBe`; `assertNotEquals` to `shouldNotBe`; `assertEquals(n, array.size)`
  to `shouldHaveSize`.
- Catalogue matchers used: `shouldHaveSuperName` 15 sites (ClassFileEditorTest 4, ModuleFacadeRuntimeBackingTest 11),
  `shouldHaveInternalName` 3 sites (ClassFileEditorTest, CaseClassRuntimeBackingTest, EnumRuntimeBackingTest). The Scala3 tree
  matchers of 150-04 and `shouldHaveNames`/`shouldHaveRootAndModule` of 150-06 have no matching hand-written block in these 21
  files (no `Scala3DefDef` or `RuntimeBackingSpec` name triple is asserted here).
- Redundant `assertNotNull(reason)` lines (5 sites: CompanionFieldRuntimeBackingTest 4, DefaultForwarderRuntimeBackingTest 1)
  were dropped because the very next statement is `reason.shouldNotBeNull() shouldContain ...`, which asserts the same fact with
  a better message; nothing is weakened. In CtorDefaultForwarderRuntimeBackingTest the message-carrying `assertNotNull(reason,
  "...")` became `withClue("...") { reason.shouldNotBeNull() }`.
- ModuleFacadeRuntimeBackingTest: `reason!!` after `assertNotNull(reason, msg)` became `val reason = withClue(msg) { ....shouldNotBeNull() }`
  (no `!!`).

### Scripted rewrite disclosure

- `150-07-` scratch tool (`eq2.py`, not committed): statement-level `assertEquals(expected, actual[, "literal message"])` to
  infix `shouldBe` / `withClue`, operands copied verbatim, operands with top-level infix operators parenthesised, skipping
  `true/false/null` expectations, `n`-vs-`size` shapes, non-literal messages and calls followed by a trailing lambda. Applied to
  JvmDescriptorsTest (59 sites), CaseClassRuntimeBackingTest (23), ModuleFacadeRuntimeBackingTest (35); every produced diff was
  read. Skipped sites were rewritten by hand.
- Regex in DefaultForwarderRuntimeBackingTest: the 5 sites of shape `assertEquals(listOf(...), emit(forwarder))` to
  `emit(forwarder) shouldBe listOf(...)`.
- `sed` in ModuleFacadeRuntimeBackingTest / ClassFileEditorTest: `assertThrows<` to `shouldThrow<` (ModuleFacade 5, ClassFileEditor
  4), `assertNotNull(moduleClass.getField("MODULE$").get(null))` to `.shouldNotBeNull()` (7), `ClassFileFacts.read(..).superName`
  equality to `shouldHaveSuperName` (11), `assertEquals(1, ....skippedMembers.size, "skips were: ...")` to `withClue` +
  `shouldHaveSize 1` (4).
- Evidence for all scripted shapes: module compile with zero `e:` and the per-testcase parity run below.

## Evidence

- Both worktrees cut from master 6525059a5f77 (`git rev-parse HEAD`). Master advanced to f2fed97d while working; `git diff
  6525059a HEAD` touches none of the 21 migrated files (it changed Scala3TreePickler.kt, DeepTreePicklerTest.kt, AstDecoder.kt,
  AstQueries.kt and planning docs, none of them hashed here). The new rules section 12 (inspectors, boolean assertions) needs no
  rewrite in this batch (no inspector or predicate-matcher site).
- Scoped run (21 classes, `scope-tests.py`, `--rerun-tasks --no-daemon`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 228 | 0 | 0 | 0 |
| after | 228 | 0 | 0 | 0 |

  `test-counts.py compare` exit code 0, allowed additions 0.
- Compile (`:kettle-tasty-emitter:compileTestKotlin --rerun`): `e:` 0 before, 0 after; normalised `w:` multiset 65 lines before,
  55 after, no line gained (`comm -13` empty).
- Baselines: `150-baselines/kettle-tasty-emitter-150-07.{before,after}.{totals,cases}`.

## Residual grep

`grep -E` for JUnit assertion calls and `org.junit.jupiter.api.(Assertions|assert*|fail)` imports over the 21 files (comments
excluded): 0 hits.

## Type ledger

223 `assertEquals`/`assertNotEquals` sites checked (221 `assertEquals`, 2 `assertNotEquals`). No `NonEmptyString`/`Name` versus
`String` mismatch and no `Set`/`List`/`Array` mismatch found. Sites where the static types differ, all recorded and none
vacuous:
- `Any?` (reflection `invoke`/`get`) versus a literal `Int`/`String`/`Boolean`/`Double`: CaseClassRuntimeBackingTest (about 20
  sites), EnumRuntimeBackingTest (9), ModuleFacadeRuntimeBackingTest (7). The `Boolean` expectations stay `shouldBe true`/`shouldBe false` because the receiver is `Any?` or
  `Boolean?` (`shouldBeTrue` needs a `Boolean`).
- Nullable versus non-null: JvmDescriptorsTest `descriptors?.host`/`varargElementInternalName shouldBe NES(...)` (2) and
  `descriptors?.facade shouldBe descriptors?.host` (both nullable); DefaultForwarderRuntimeBackingTest `target shouldBe (Pair)`
  with `target: Pair<String, String>?`.
- `assertNotEquals` (2 sites, NameTableWriterTest): `Int` versus `Int` on both, identical static types.

## Non-infix matchers

None. The only dot-form calls are the zero-argument `shouldBeNull()` / `shouldNotBeNull()`.

## Kept sites

None.

## Deferred: foreign-dirty

None. The two user-owned ProbeTest files in kettle-compiler-plugin were not touched; none of the 21 files was dirty in the main
tree.

## Deviations

- Line-length and import-order fixes were done by hand after the scripted passes (two lines in JvmDescriptorsTest
  wrapped to stay within 120 columns; `io.kotest.assertions.throwables.shouldThrow` placed before `io.kotest.assertions.withClue`).
- `assertNotNull(reason)` removals as described under "What changed".

## Unverified

- IDE inspections.
- A failing-assertion render of the new `withClue`/matcher texts (no failure was provoked).
- Full-module kettle-tasty-emitter suite (only the 21 affected classes were run; CI runs the rest).
- `shouldHaveSize` on `Array<*>` (EnumRuntimeBackingTest) compiled and passed, but its failure text was not inspected.
