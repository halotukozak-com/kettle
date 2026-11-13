---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 10
subsystem: testing
tags: [kotest, junit, kettle-tasty-emitter]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 10: kettle-tasty-emitter runtime-backing bridge tests and StdlibSymbolsTest to Kotest matchers

All 142 JUnit assertion calls in 9 kettle-tasty-emitter test files are now Kotest matchers; the class-scoped before/after run is identical (100 tests, 0 failures/errors/skipped).

## What changed

Files (all under `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/`):
`classfile/ClassMemberSuspendRuntimeBackingTest.kt`, `DirectBoxBridgeRuntimeBackingSpecTest.kt`,
`InlineBodyTransplantRuntimeBackingTest.kt`, `OperatorAliasRuntimeBackingSpecTest.kt`, `PropertyNameBridgeClassHostTest.kt`,
`ValueClassErasureBridgeRuntimeBackingTest.kt`, `ValueClassMemberBridgeRuntimeBackingTest.kt`,
`ValueClassRuntimeBackingSpecTest.kt`, `stdlib/StdlibSymbolsTest.kt`.

Shapes rewritten:
- `assertEquals(e, a)` to `a shouldBe e` (122 sites), multi-line `assertEquals(listOf(...), x)` to `x shouldBe listOf(...)`.
- `assertNull` to `shouldBeNull()` (5), `assertNotNull` + follow-up to `withClue(...) { x.shouldNotBeNull() }` bound to the reason (1).
- `assertInstanceOf` to `shouldBeInstanceOf<T>()` (2, chained into `shouldHaveRootAndModule` in one of them).
- `assertArrayEquals` to `Files.readAllBytes(...) shouldBe ...` (3).
- `assertThrows` to `shouldThrow` (2).
- `assertEquals(n, c.size, msg)` to `c shouldHaveSize n` (3; the dropped messages only printed the collection, which the matcher prints as `Values`).
- `assertEquals(false, x)` to `x.shouldBeFalse()`; `assertEquals(emptyList<String>(), x)` to `x.shouldBeEmpty()` (2).
- Messages that carry a reason are kept verbatim as `withClue("...") { ... }`.

Scripted-rewrite disclosure: two regex shapes were applied per file, each with an asserted match count, and proven by compile
plus the parity run: (1) `assertEquals(\n listOf(...),\n <single-line expr>,\n)` to `<expr> shouldBe\n listOf(...)` (4 + 5 + 15 + 2 = 26 sites
across 4 files); (2) exact old/new text pairs per site (the rest). No bare-name find-and-replace.

## Evidence

- Both worktrees cut from master 45b37ea92ef3718b3562c91b0464997dc847d613. Master advanced to b098e6e8 while working;
  `git diff 45b37ea9 b098e6e8` touches none of the 9 migrated files.
- Scoped run (9 test classes via `scope-tests.py`, `--rerun-tasks --no-daemon`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 100 | 0 | 0 | 0 |
| after | 100 | 0 | 0 | 0 |

  `test-counts.py compare` exit code 0, allowed additions 0.
- Compile of `:kettle-tasty-emitter:compileTestKotlin`: `e:` 0 before and 0 after; normalised `w:` multiset 53 before, 51 after
  (the two `Unused return value of 'resolve' ... coerced to 'Unit'` warnings in StdlibSymbolsTest disappeared with `shouldThrow`;
  no warning gained).

## Residual grep

`git grep` over the 9 files for JUnit assertion calls and imports: 0 hits. The dotted-infix finder lists nothing for these files.

## Type ledger

122 `assertEquals` sites checked, 0 `assertNotEquals`. Sites whose static operand types differ, all equal under Kotest at runtime
(confirmed by the unchanged parity run):
- `PropertyNameBridgeClassHostTest` (2): `List<Any?>` actual (reflection results) vs `List<String>` expected.
- `InlineBodyTransplantRuntimeBackingTest` (1): `Any?` (`Method.invoke`) vs `Int` literal `42`.
- `ValueClassErasureBridgeRuntimeBackingTest` (1): `AccessFlag?` actual vs `AccessFlag` expected.
- `ValueClassMemberBridgeRuntimeBackingTest` (1): `String?` (`moduleInternalName?.toString()`) vs `String` literal.
No numeric-width, `NonEmptyString` vs `String`, or Set/List/Array mismatch was found.

## Non-infix matchers

None. Every one-argument matcher compiled infix.

## Matchers used from the catalogue

- `shouldHaveRootAndModule` (`dev.kettle.emitter.support`): 4 sites (ClassMemberSuspend, ValueClassErasureBridge, ValueClassMemberBridge,
  ValueClassRuntimeBackingSpec). `shouldHaveNames` had no matching site.
- Not applicable: Scala3 tree matchers (150-04) and ClassFacts matchers (150-06); these files assert on `RuntimeBackingSpec`
  members, instruction lists and descriptors, not on those shapes.

## Kept sites

None.

## Deferred: foreign-dirty

None of the 9 files was dirty in the main tree. Foreign-dirty paths seen at start and not touched:
`kettle-compiler-plugin/.../IrModuleExtractor.kt`, `ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`,
`kettle-tasty-emitter/.../Scala3ShapeGroundTruthTest.kt`.

## Deviations

- No inspector (`forAll`/`forAny`...) was used, so the return-value-checker and failure-text measurement requested by RULES
  12.1 was not taken.
- `RuntimeBackingSpec.of(...)` in PropertyNameBridgeClassHostTest lost its surrounding `requireNotNull(...)`;
  `shouldBeInstanceOf` fails on null with `Expecting actual not to be null`, so the null case is still asserted.
- The `StdlibSymbolsTest` version check keeps a `withClue` because its message names the `-PscalaTestVersion` flag.

## Unverified

- IDE inspections; the failure rendering of the new `withClue`/matcher texts (nothing was made to fail); full-module runs
  (CI does that after the orchestrator pushes).
