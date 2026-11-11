---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 11
subsystem: testing
tags: [kotest, matchers, kettle-mapper, junit-removal]
requires: ["150-01", "150-02", "150-03", "150-04", "150-05", "150-06"]
provides:
  - 16 kettle-mapper test files free of JUnit assertion calls
key-files:
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/*.kt (the 16 files listed in the plan)
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 11: kettle-mapper batch Summary

All 257 JUnit assertion calls in the 16 planned kettle-mapper test files are Kotest matchers (or catalogue matchers from
150-02); the class-scoped per-testcase parity run is identical (157 tests, compare exit 0).

## What changed

- 16 files migrated (the frozen list of the plan, none skipped). JUnit assertion imports dropped, Kotest imports added in
  the files' existing order (no pre-existing import reordered).
- Mapping applied: `assertEquals(e, a)` to `a shouldBe e`; `assertEquals(n, c.size)` to `c shouldHaveSize n`; message-carrying
  calls to `withClue("msg") { ... }` (the message string kept verbatim, except one text trimmed by 3 words to stay within
  120 columns, see Deviations); `assertEquals(null, x)` and `assertNull(x)` to `x.shouldBeNull()`; `assertNotNull(x)` to
  `x.shouldNotBeNull()` (DataClassMappingTest binds `val objectDef = unit.objectDef.shouldNotBeNull()` and drops the `!!`);
  `assertThrows<T>` to `shouldThrow<T>` (exception kept, it is used); `assertDoesNotThrow<MappedModule> { }` to
  `shouldNotThrowAny { }`.
- Collection literals on the expected side (`actual shouldBe [..]`) kept where the original used `[..]` (module has
  `-Xcollection-literals`).

### Matchers used from the catalogue (150-02)

| Matcher | Sites | Where |
|---------|-------|-------|
| `shouldHaveConstruct` | 7 | CompanionFactoryRelocationTest 3, ContextParameterMappingTest 2, InnerClassMappingTest 2 (`result.unsupported.single() shouldHaveConstruct X`, replaces `single()` plus `assertEquals(X, f.construct)`) |
| `shouldHaveSingleRefusal` | 5 | ClassLevelFBoundNarrowingTest 3 (replaces `assertEquals(1, refusals.size, msg)` on a list that was already filtered by the same construct), FBoundedMethodTypeParamNarrowingTest 1 (same shape), DefaultArgumentMappingTest 1 (wrapped in `withClue` to keep the original reason text) |

Not used: `shouldHaveRefusals`, `shouldHaveNoRefusals`, `shouldBeLocatedAt` (no matching hand-written block in these files:
the existing `unsupported.shouldBeEmpty()` lines are not JUnit and were left alone; the file-name checks assert
`location.fileName`, not the whole location). The Scala3 tree matchers of 150-04 have no matching block (no
`signature`/`paramTypes` triple is asserted here).

Where the plan text suggests replacing `assertEquals(1, result.unsupported.size)` plus `.single().construct` with
`shouldHaveSingleRefusal`, I kept `result.unsupported shouldHaveSize 1` and used `single() shouldHaveConstruct X`:
`shouldHaveSingleRefusal` counts only features with that construct, so on the unfiltered list it would accept an extra
refusal of another construct and be weaker than the original.

### Scripted rewrite disclosure

- `150-11-` scratch tools (`eq11.py`, `eq11b.py`, `imports11.py`, not committed). Shapes:
  - `eq11.py`: statement-level two-argument `assertEquals(expected, actual)` to `actual shouldBe expected`, operands copied
    verbatim (balanced-paren/string aware split), top-level infix/elvis operands parenthesised, trailing-comma form
    accepted, multi-line operand chains dedented by one level; skipped `true/false/null` expectations, `.size` shapes and
    messages.
  - one regex: `assertEquals(<digits>, <expr>.size)` to `<expr> shouldHaveSize <n>` (`shouldBeEmpty()` for 0).
  - `eq11b.py`: statement-level three-argument `assertEquals(expected, actual, message)` to `withClue(message) { ... }`
    (with the `.size` and `null` forms inside).
  - `imports11.py`: adds the Kotest/catalogue imports whose simple name is used in a file and removes the JUnit assertion
    imports; sorts imports lexicographically (diff shows no pre-existing import moved).
  - Everything else (assertNull/NotNull/Throws/DoesNotThrow, domain matchers, `forEach { assertEquals }`, joins of
    wrapped lines) was edited by hand.
- Evidence for the scripted shapes: module test compile with zero `e:`, the per-testcase parity run below, and a read of
  the full diff. The scripts caused two defects, both caught by compile and fixed: a line-joining pass dropped the word
  `shouldBe` at 3 sites (CrossFileToplevelMergeTest 2, DataClassMappingTest 1; compile errors), and a glob
  mistakenly rewrote 9 other kettle-mapper test files (reverted with `git checkout -- <file>` in the worktree before any
  compile or commit; none is in this commit).

## Evidence

- Both worktrees cut from master b098e6e8 (`git rev-parse HEAD`). Master advanced to 1ad91e2b (plan 150-10) while working;
  `git diff b098e6e8 1ad91e2b` touches only kettle-tasty-emitter test files and planning docs, none under kettle-mapper
  or kettle-model, so the result is equivalent to HEAD plus this plan's changes.
- Scoped run (16 classes, `scope-tests.py`, `--rerun-tasks --no-daemon`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 157 | 0 | 0 | 0 |
| after | 157 | 0 | 0 | 0 |

  `test-counts.py compare` exit code 0, allowed additions 0.
- Compile (`:kettle-mapper:compileTestKotlin --rerun`): `e:` 0 before, 0 after; normalised `w:` multiset 5 lines before,
  4 after, no line gained (`comm -13` empty). The remaining warnings are in files outside this plan.
- Baselines: `150-baselines/kettle-mapper-150-11.{before,after}.{totals,cases}`.
- The first after-run was killed (my own gradle client and script only) because I edited sources (infix form of
  `shouldHaveSingleRefusal`) while it compiled; the committed after snapshot is from a complete rerun on the final sources.

## Residual grep

`git grep -E` for JUnit assertion calls and `org.junit.jupiter.api.(Assertions|assert*|fail)` imports and `Assertions.`
qualifiers over the 16 files (comments excluded): 0 hits. The dotted-infix finder lists no hit in these 16 files (it flagged
five `.shouldHaveSingleRefusal(` dot forms mid-way; they were rewritten infix and the finder was rerun).

## Type ledger

247 `assertEquals` sites checked, 0 `assertNotEquals` sites in this plan. No `NonEmptyString`/`Name` versus `String`
mismatch (every NES-valued actual is compared with `NES(..)`), no `Set`/`List`/`Array` mismatch, no `Char` versus `Int`.
Sites where the static types differ, all recorded and none vacuous:
- Nullable actual versus non-null expected: `(x.synthesis as? Scala3DefaultForward)?.mask shouldBe <Int>` (about 25 sites,
  DefaultArgumentMappingTest and ConstructorDefaultMappingTest); `method.receiverParam?.name?.toString() shouldBe "self"`
  and `receiverParam?.type shouldBe ..` (ContextParameterMappingTest, ExtensionMappingTest, ExtensionOperatorAliasMapperTest);
  `...?.droppedParams?.map { } shouldBe [..]`; `?.dottedName shouldBe NES(..)`.
- `List<Int?>` actual versus `[null, 4, 6]`-style literals (`overloads.map { ..?.mask }`), `List<List<Int>?>` versus
  `listOf(null, [0], emptyList<Int>())` (DataClassMappingTest).
- `Set<Scala3TypeRef?>` actual (`map { it.receiverParam?.type }.toSet()`) versus `Set<Scala3TypeRef>` expected
  (CrossFileToplevelMergeTest, ExtensionMappingTest).
- `Integer.bitCount(mask) shouldBe 1` and `typeParamNames.toSet().size shouldBe typeParamNames.size`: `Int` both sides.
All of these pass in the parity run, so the expectation is also true at runtime.

## Non-infix matchers

None. The only dot-form calls are the zero-argument `shouldBeNull()` / `shouldNotBeNull()` and the existing
`shouldBeEmpty()` / `shouldBeTrue()`.

## Kept sites

None.

## Inspectors

Not used in this batch; the return-value-checker and failure-message measurement for inspectors was therefore not made.

## Deferred: foreign-dirty

None. None of the 16 files was dirty in the main tree at start or at commit time (the dirty files at start were
kettle-compiler-plugin IrModuleExtractor.kt and two ProbeTests and kettle-tasty-emitter Scala3ShapeGroundTruthTest.kt, all
outside this plan).

## Deviations

- Two `withClue` texts: DefaultArgumentMappingTest's "the synthesized run(label) overload must be refused, not kept beside
  the declared one" lost its last word ("one") to fit the 120-column limit inside `withClue(..)`; FBoundedMethodTypeParamNarrowingTest's
  clue "exactly one FBOUNDED_METHOD_TYPE_PARAMETER refusal expected: <unsupported>" was dropped because
  `shouldHaveSingleRefusal` prints the construct and all rendered refusals itself.
- `ConstructorDefaultMappingTest`, `CrossFileToplevelMergeTest` and others: wrapped lines in expected operands were
  reflowed by hand to keep `shouldBe` on the first line.

## Unverified

- IDE inspections.
- A failing-assertion render of the new `withClue` / matcher texts (no failure was provoked).
- Full kettle-mapper suite (only the 16 affected classes were run; CI runs the rest).
- `shouldHaveSize` on a `Map` or `Array` receiver: none occurred here, all compiled receivers are `List`.
