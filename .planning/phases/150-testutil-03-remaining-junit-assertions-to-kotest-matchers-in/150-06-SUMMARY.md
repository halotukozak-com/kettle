---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 06
subsystem: testing
tags: [kotest, matchers, classfacts, runtimebackingspec]
requires: [150-01, 150-03]
provides:
  - ClassFacts internal-name, super-name and access-flag matchers
  - RuntimeBackingSpec name matchers
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 06: ClassFacts and RuntimeBackingSpec matchers Summary

Three ClassFacts/DeclaredMember matchers and two RuntimeBackingSpec name matchers, each with a passing case and a
failure-message test. Two planned candidates were dropped after the tally.

## What changed

- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFactsMatchers.kt`: appended matchers.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ClassFactsMatchersTest.kt`: three methods appended; the six existing
  ones are untouched.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/RuntimeBackingSpecMatchers.kt` and
  `RuntimeBackingSpecMatchersTest.kt`: new.
- No existing test was rewritten; no scripted rewrite.

TDD: both test files were written first; compile failed with `Unresolved reference 'shouldHaveInternalName'` /
`'shouldHaveNames'` (RED), then the matchers were added (GREEN).

## Tally (HEAD 23a0b821, `*/src/test`)

| Candidate | Sites | Verdict |
|-----------|-------|---------|
| `shouldHaveInternalName` | 4 `assertEquals(.., facts.internalName)` | keep (>=3) |
| `shouldHaveSuperName` | 17 `assertEquals(.., ...superName)` (12 in ModuleFacadeRuntimeBackingTest) | keep |
| `shouldHaveInterfaces` | 0 equality sites; all 15+ uses are `shouldContain` on one element | drop |
| `shouldHaveAccessFlag` / `shouldNotHaveAccessFlag` | 3 `access and flag` compared with 0/not 0 in the emitter tests (rest already `shouldBe`/`shouldNotBe`) | keep |
| `shouldHaveNames` (root, module, simple) | 5 triples (RuntimeBackingSpecTest 171-173, 186-188, 682-684, 756, 801-803) | keep |
| `shouldHaveRootAndModule` (unlisted, added) | ~18 root+module pairs, many without a simple-name line | keep (>=10) |
| `shouldDrop(mask, descriptors)` | 0 assertion sites; `mask`/`droppedParamDescriptors` occur only as constructor arguments | drop |

## Matcher catalogue

Package `dev.kettle.testkit` (kettle-testkit main), wrappers `@IgnorableReturnValue`, return the receiver:

| Signature | Semantics | Failure message |
|-----------|-----------|-----------------|
| `infix fun ClassFacts.shouldHaveInternalName(name: String): ClassFacts` | `internalName` equals | `class should be named <exp> but was <act>` |
| `infix fun ClassFacts.shouldHaveSuperName(superName: String?): ClassFacts` | `superName` equals; null = none | `<internalName> should extend <exp> but extended <act>` |
| `infix fun DeclaredMember.shouldHaveAccessFlag(flag: Int): DeclaredMember` | all bits of `flag` set | `<name><descriptor> should have access flag 0x<hex> but access was 0x<hex>` |
| `infix fun DeclaredMember.shouldNotHaveAccessFlag(flag: Int): DeclaredMember` | not all bits set (use a single bit) | `<name><descriptor> should not have access flag 0x<hex> but access was 0x<hex>` |

Factories: `haveInternalName`, `haveSuperName`, `haveAccessFlag`. Note `shouldNotHaveAccessFlag` is the negation of "all bits set";
pass one flag at a time to mean "bit absent". Original `(access and F) shouldBe 0` becomes `shouldNotHaveAccessFlag F`;
`shouldNotBe 0` becomes `shouldHaveAccessFlag F`. Multi-line `withClue` messages stay as `withClue`.

Package `dev.kettle.emitter.support` (kettle-tasty-emitter test sources), return the receiver typed as the caller's subtype:

| Signature | Semantics | Failure message |
|-----------|-----------|-----------------|
| `fun <T : RuntimeBackingSpec> T.shouldHaveNames(root: String, module: String?, simple: String): T` | root, module (null = none), simple name compared via `toString()` | `spec should have root <r>, module <m>, simple name <s> but had root <r2>, module <m2>, simple name <s2>` |
| `fun <T : RuntimeBackingSpec> T.shouldHaveRootAndModule(root: String, module: String?): T` | root and module only | `spec should have root <r> and module <m> but had root <r2> and module <m2>` |

Factories: `haveNames`, `haveRootAndModule`. Usage: `assertInstanceOf<X>(..)` becomes `.shouldBeInstanceOf<X>()` and chains into
these; `assertEquals("..", spec.rootInternalName.toString())` pairs become one `shouldHaveRootAndModule`.

## Evidence

- Both worktrees cut from master 23a0b821 (master later advanced to 40cf5382; no change to this plan's files or the two
  `build.gradle.kts` between them, checked with `git diff`).
- Scoped runs:

| Module | before | after | compare |
|--------|--------|-------|---------|
| kettle-testkit (ClassFactsMatchersTest, NativeScalaRuntimeShapeTest) | 12/0/0/0 | 15/0/0/0 | exit 0 (3 allowed additions) |
| kettle-tasty-emitter (RuntimeBackingSpecTest, CaseClassRuntimeBackingTest, new matcher test) | 103/0/0/0 | 107/0/0/0 | exit 0 (4 allowed additions) |

(tests/failures/errors/skipped). Both modules compiled with 0 `e:` lines.

## Residual grep

Not applicable: no existing test file rewritten; the new files contain no JUnit assertion calls.

## Type ledger

No `assertEquals` / `assertNotEquals` site rewritten (0 checked). NonEmptyString members are compared via `toString()` inside
the emitter matchers; the public parameters are `String`.

## Non-infix matchers

`shouldHaveNames` (3 args) and `shouldHaveRootAndModule` (2 args) are plain functions by rule; the rest are infix.

## Kept sites / Deferred: foreign-dirty

None. The two user-owned ProbeTest files were not touched.

## Deviations

- `shouldHaveInterfaces` and `shouldDrop` not shipped (tally: no equality or assertion sites). `shouldHaveRootAndModule` added.
- `shouldHaveNames`/`shouldHaveRootAndModule` are generic over the spec subtype so a prior `shouldBeInstanceOf` smart cast
  keeps its type; the plan named only `RuntimeBackingSpec`.

## Unverified

- Compile-warning (`w:`) multiset diff was not compared against a pre-edit log; only the `e:` count (0) was checked.
- Full-module suites, IDE inspections, and the negated-form (`shouldNot`) messages are untested.
