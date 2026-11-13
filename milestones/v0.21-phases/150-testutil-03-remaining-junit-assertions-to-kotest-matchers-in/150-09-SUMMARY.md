---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 09
subsystem: testing
tags: [kotest, matchers, kettle-tasty-emitter, junit-removal]
requires: ["150-01", "150-02", "150-03", "150-04", "150-05", "150-06"]
provides:
  - 12 kettle-tasty-emitter test files free of JUnit assertion calls
key-files:
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/*.kt (the 12 files listed in the plan)
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 09: kettle-tasty-emitter batch Summary

All JUnit assertion calls in the 12 planned kettle-tasty-emitter test files are Kotest matchers; the class-scoped
per-testcase parity run is identical (142 tests, compare exit 0).

## What changed

- 12 files migrated (the frozen list of the plan, none skipped). JUnit assertion imports dropped, Kotest imports added in
  each file's import order (ASCII, `java`/`javax`/`kotlin` last).
- Mapping applied: `assertEquals(e, a)` to `a shouldBe e`; `assertEquals(n, c.size)` on a collection or map to
  `c shouldHaveSize n`; message-carrying calls to `withClue("...") { ... }` (lazy `{ ... }` messages to
  `withClue({ ... }) { ... }`); `assertArrayEquals` to `shouldBe`; `assertNotEquals` to `shouldNotBe`; `assertNull` and
  `assertEquals(null, x)` to `shouldBeNull()`; `assertThrows` to `shouldThrow`; `assertInstanceOf` to
  `shouldBeInstanceOf<T>()` (value bound where reused); `assertSame` to `shouldBeSameInstanceAs`.
- Scala3TreePicklerTest: `assertNotNull(enumParent) { render }` followed by `enumParent!!` became
  `val enumParentNode = withClue({ ... }) { enumParent.shouldNotBeNull() }` (no `!!`). TastyFileWriterTest: the
  `section("ASTs")!!` inside the folded 0x09 assertion became `.shouldNotBeNull()`.
- `NameTableWriter.size` is a property, not a collection: `names.size`/`nameTable.size` sites stay `size shouldBe n`
  (not `shouldHaveSize`). Map receivers (`targets` in VarargOverloadDisambiguationTest) use
  `io.kotest.matchers.maps.shouldHaveSize`.
- No catalogue matcher (150-04 Scala3 tree, 150-06 ClassFacts / RuntimeBackingSpec) matches a hand-written block in these
  12 files, so none is used. No inspector or predicate boolean assertion occurs, so the section 12 measurement of the
  return-value checker on inspectors was not needed.

### Scripted rewrite disclosure

- `conv09.py` (scratch, not committed): statement-level `assertEquals` / `assertNotEquals` / `assertArrayEquals` /
  `assertNull` with 2 or 3 arguments or a trailing message lambda, parsed with balanced brackets and strings, to infix
  `shouldBe` / `shouldNotBe` / `shouldHaveSize` / `shouldBeNull`, with operands containing top-level infix operators
  parenthesised, messages to `withClue`. It skipped any call whose operands span several lines, expected `true`/`false`/`null`
  and anything not ending a line; those (about 30 sites) were hand edits. Applied to all 12 files; the whole diff was read.
- A regex rewrote the 9 identical `assertEquals("<hash>/" + "<hash>", pin(unit))` shapes of Scala3TypeRefPicklingPinTest.
- `imports09b.py` (scratch) removed the JUnit assertion imports and added Kotest imports by used name.
- Evidence for all scripted shapes: module compile with zero `e:` and the per-testcase parity run below.

## Evidence

- Both worktrees cut from master 8dc39a82 (`git rev-parse HEAD`). Master advanced to 45b37ea9 while working (150-08,
  149-12); `git diff 8dc39a82 HEAD` touches none of the 12 migrated files, no shared test support file and no
  kettle-tasty-emitter production source.
- Scoped run (12 classes, `scope-tests.py`, `--rerun-tasks --no-daemon`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 142 | 0 | 0 | 0 |
| after | 142 | 0 | 0 | 0 |

  `test-counts.py compare` exit code 0, allowed additions 0.
- Compile (`:kettle-tasty-emitter:compileTestKotlin --rerun`): `e:` 0 before, 0 after; normalised `w:` multiset 55 lines
  before, 53 after, no line gained (`comm -13` empty).
- Baselines: `150-baselines/kettle-tasty-emitter-150-09.{before,after}.{totals,cases}`.

## Residual grep

`git grep -E` for JUnit assertion calls and `org.junit.jupiter.api.(Assertions|assert*|fail)` imports over the 12 files
(comments excluded): 0 hits. The dotted-infix finder lists no hit in these files.

## Type ledger

Every `assertEquals`/`assertNotEquals` site was checked (the 12 files held 286 JUnit assertion calls, 3 of them
`assertNotEquals`: Scala3TreePicklerTest 2, TastyHeaderVersionTest 1). Sites whose static types differ, none vacuous:
- `Any?` (reflection `invoke`) versus a literal `String` in SuspendRuntimeBackingTest (3 sites).
- Nullable versus non-null: `AstNode.name` (`String?`) versus `String` literals across Scala3TreePicklerTest (many
  sites, not counted); `targets[key]` (`String?`) versus `String` in VarargOverloadDisambiguationTest (2).
- The three `assertNotEquals` sites are `Int` versus `Int` on both sides (`tag`/`minorVersion` against
  `TastyFormat.X()`), so `shouldNotBe` is not vacuous.
- `NonEmptyString` versus `String`: none found; `descriptor`/`host`/`facade` are compared with `NES(...)` on both sides.
- Set versus List versus Array: none; `ByteArray` against `ByteArray` for the `assertArrayEquals` sites.

## Non-infix matchers

None. The only dot-form calls are zero-argument `shouldBeNull()` / `shouldNotBeNull()` / `shouldBeInstanceOf<T>()`.

## Matchers used from the catalogue

None (no hand-written block matched a catalogue matcher's shape in these files).

## Kept sites

None.

## Deferred: foreign-dirty

None. The two user-owned ProbeTest files in kettle-compiler-plugin were not touched; none of the 12 files was dirty in the
main tree. `Scala3ShapeGroundTruthTest.kt` and `IrModuleExtractor.kt` were dirty in the main tree from parallel plans
150-08 and 149-12 and are not part of this plan.

## Deviations

- Line-length fixes by hand after the scripted pass (three `withClue(` calls and two chained calls wrapped to stay within
  120 columns).
- `shouldHaveSize` replaced by `size shouldBe` at `NameTableWriter` sites (see What changed).

## Unverified

- IDE inspections.
- A failing-assertion render of the new `withClue`/matcher texts (no failure was provoked).
- Full-module kettle-tasty-emitter suite (only the 12 affected classes were run; CI runs the rest).
- Return-value-checker behaviour of inspectors and their rendered failure text: no inspector used here, still unmeasured.
