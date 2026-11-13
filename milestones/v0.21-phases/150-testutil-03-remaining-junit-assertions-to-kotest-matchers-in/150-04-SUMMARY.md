---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 04
subsystem: testing
tags: [kotest, test-fixtures, matchers, scala3-tree]
requires: ["150-01", "150-02"]
provides:
  - Scala3 tree matchers (dev.kettle.model.testing.Scala3Matchers)
affects: [150-07 through 150-15, 150-18]
key-files:
  created:
    - kettle-model/src/testFixtures/kotlin/dev/kettle/model/testing/Scala3Matchers.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/testing/Scala3MatchersTest.kt
  modified:
    - kettle-model/build.gradle.kts
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 04: Scala3 tree matchers Summary

Eight Scala3 tree matchers (nine functions) shipped tests-first in kettle-model's test fixtures with failure-message tests;
`shouldHaveNoSynthesis` was dropped by the 3-site rule.

## What changed

- New `Scala3Matchers.kt` (testFixtures) and `Scala3MatchersTest.kt` (kettle-model test source set, 22 tests).
- `kettle-model/build.gradle.kts`: `testFixturesApi(project(":kettle-util"))`. The matcher signatures expose `NonEmptyString`
  (and read `NonEmptyList` / `NonEmptyString` fields of the tree), and `implementation(kettle-util)` is not visible to the
  testFixtures source set. Not in the plan's file list; required to compile. Consumers already depend on kettle-util.

## Shape tally (git grep over test sources at HEAD)

| Shape | Sites | Verdict |
|-------|-------|---------|
| `params.map { it.type }` plus `returnType` (ValueClassMappingTest only) | 12 | keep: shouldHaveSignature / shouldHaveParamTypes / shouldHaveReturnType |
| `synthesis as? Scala3DefaultForward` (DefaultArgumentMappingTest 31, ConstructorDefaultMappingTest 7) | 38 | keep: shouldBeDefaultForward, shouldBeDefaultForwardWithMask, shouldHaveDefaultForwardMasks |
| `droppedParams` | 26 (10 mapper, 16 emitter construction/reads) | covered by shouldBeDefaultForward |
| `.methods.count { it.name == }` equal to 1 on Scala3DefDef lists | 7 | keep: shouldHaveSingleMethodNamed |
| `jvmOwnerInternalName` equality on Scala3DefDef / Scala3ValDef | about 20 asserting sites (110 mentions, most construct values) | keep: shouldHaveJvmOwner for both receivers |
| `synthesis` asserted to be null / no synthesis | 0 direct (the 3 `assertEquals(null, ... as? Scala3DefaultForward)` are "not a forwarder", not "no synthesis") | drop: shouldHaveNoSynthesis |
| `Scala3OperatorAlias` / `Scala3CopyOverload` checks | 2 distinct shapes, each under 10 | no matcher |

No unlisted shape reached 10 sites.

## Evidence

- Both worktrees cut from HEAD 4216d46d (master moved to e87cea8f while working; `git diff 4216d46d HEAD -- kettle-model` is empty,
  so build.gradle.kts and the tree sources hashed here are current).
- RED: `:kettle-model:compileTestKotlin` with the test file and no matcher file: 23 `e:` lines, all `Unresolved reference
  'shouldHaveSignature'` / `'shouldHaveParamTypes'` / `'shouldHaveReturnType'` / `'shouldBeDefaultForward'` / ... .
- GREEN: `Scala3MatchersTest` tests=22 failures=0 errors=0 skipped=0. Downstream
  `:kettle-mapper:compileTestKotlin :kettle-tasty-emitter:compileTestKotlin :kettle-compiler-plugin:compileTestKotlin` and
  `:kettle-model:checkModelPurity` build successfully, 0 `e:` lines, no `w:` line mentions the matcher files.
- Parity (whole kettle-model, `compare ... --allow-added-class dev.kettle.model.testing.Scala3MatchersTest` exit 0):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 194 | 0 | 0 | 0 |
| after | 216 | 0 | 0 | 0 |

(22 added = Scala3MatchersTest.)

## Matcher catalogue

Package `dev.kettle.model.testing`, source set `kettle-model/src/testFixtures`. Import explicitly. Wrappers return the
receiver (annotated `@IgnorableReturnValue`) except the two noted. Types follow HEAD: names and owners are `NonEmptyString`
(`NES("x")`), dropped-parameter names are plain `String` (compare `it.name.toString()`).

| Signature | Semantics | Failure message |
|-----------|-----------|-----------------|
| `fun Scala3DefDef.shouldHaveSignature(paramTypes: List<Scala3TypeRef>, returnType: Scala3TypeRef): Scala3DefDef` | `params.map { it.type }` and `returnType` both equal | `<name> should have parameter types <exp> and return type <exp> but had parameter types <act> and return type <act>` |
| `infix fun Scala3DefDef.shouldHaveParamTypes(types: List<Scala3TypeRef>): Scala3DefDef` | `params.map { it.type }` equals | `<name> should have parameter types <exp> but had <act>` |
| `infix fun Scala3DefDef.shouldHaveReturnType(type: Scala3TypeRef): Scala3DefDef` | `returnType` equals | `<name> should have return type <exp> but had <act>` |
| `fun Scala3DefDef.shouldBeDefaultForward(mask: Int, droppedParamNames: List<String>): Scala3DefDef` | synthesis is Scala3DefaultForward with this mask and these dropped names in order | `<name> should be a default-argument forwarder with mask <m> dropping <names> but was <desc>`; desc is `an ordinary method` (null synthesis), `mask <m> dropping <names>` (other forwarder), or the synthesis class simple name |
| `infix fun Scala3DefDef.shouldBeDefaultForwardWithMask(mask: Int): Scala3DefDef` | synthesis is a Scala3DefaultForward with this mask | `<name> should be a default-argument forwarder with mask <m> but was <desc>` |
| `infix fun Iterable<Scala3DefDef>.shouldHaveDefaultForwardMasks(masks: List<Int?>)` (returns Unit) | per-method mask in order, null for a non-forwarder | `default-forward masks should be <exp> but were <act>` |
| `infix fun Scala3DefDef.shouldHaveJvmOwner(internalName: NonEmptyString): Scala3DefDef` | `jvmOwnerInternalName` equals | `<name> should have JVM owner <exp> but was <act>` (null prints null) |
| `infix fun Scala3ValDef.shouldHaveJvmOwner(internalName: NonEmptyString): Scala3ValDef` | same for a value definition | same format |
| `infix fun Iterable<Scala3DefDef>.shouldHaveSingleMethodNamed(name: NonEmptyString): Scala3DefDef` | exactly one method has the name; returns it | `expected exactly one method named <name> but found <k> among [<names>]` |

Factories (`Matcher<...>` for `should`/`shouldNot`): `haveSignature`, `haveParamTypes`, `haveReturnType`, `beDefaultForward`,
`beDefaultForwardWithMask`, `haveDefaultForwardMasks`, `haveJvmOwner` (DefDef), `haveValueJvmOwner` (ValDef),
`haveSingleMethodNamed`.

Usage notes for batch plans:
- `shouldHaveSignature` replaces the `assertEquals(listOf(T), m.params.map { it.type })` plus `assertEquals(R, m.returnType)` pair.
  Only own `params` are compared (receiver and context parameters are not).
- `shouldHaveDefaultForwardMasks` replaces `overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask }` equality; the
  `mapNotNull` / `filter { ... mask == n }` forms are not covered.
- `assertEquals(NES("a/B"), x.jvmOwnerInternalName)` becomes `x shouldHaveJvmOwner NES("a/B")`; comparing against a `String`
  is not supported (NonEmptyString never equals String under Kotest).
- `shouldHaveSingleMethodNamed` replaces `assertEquals(1, methods.count { it.name == NES("x") })`; it applies to
  `Iterable<Scala3DefDef>` only (not `directBoxBridges` and other member kinds).

## Residual grep

Not applicable: no existing test file was rewritten in this plan.

## Type ledger

No `assertEquals` / `assertNotEquals` site rewritten (0 checked).

## Deviations

- Rule 3: added `testFixturesApi(project(":kettle-util"))` to kettle-model/build.gradle.kts (compile failure `Cannot access class
  NonEmptyString` otherwise). The published-metadata skip lines are untouched.
- Rule 3: the ValDef overload needed a distinct factory name (`haveValueJvmOwner`); same-named factories with different
  `Matcher<T>` types clash on the JVM.
- The plan listed `shouldHaveNoSynthesis`; the tally found no site, so it is not shipped.
- The before run recorded 194 tests (not the 178/189 of plan 150-02) because other plans added tests to master meanwhile.

## Risks

- Matcher signatures are written against HEAD declarations (`NonEmptyString`, `NonEmptyList<Scala3Param>`). A later type-driven
  migration of `Scala3DefDef`/`Scala3Param` fields means the owner updates these matchers.

## Unverified

- IDE inspections; the negated forms of the matchers (no tests).
- Consumption of the matchers from kettle-mapper / kettle-tasty-emitter / kettle-compiler-plugin tests at runtime (compile only).
- Other modules' suites (CI runs them).
