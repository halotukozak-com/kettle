---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 02
subsystem: testing
tags: [kotest, test-fixtures, matchers, unsupported-feature]
requires: ["150-01"]
provides:
  - kettle-model java-test-fixtures source set exposing Kotest
  - UnsupportedFeature refusal matchers (dev.kettle.model.testing)
affects: [150-07 through 150-21]
key-files:
  created:
    - kettle-model/src/testFixtures/kotlin/dev/kettle/model/testing/UnsupportedFeatureMatchers.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/testing/UnsupportedFeatureMatchersTest.kt
  modified:
    - kettle-model/build.gradle.kts
    - kettle-mapper/build.gradle.kts
    - kettle-metadata-frontend/build.gradle.kts
    - kettle-tasty-emitter/build.gradle.kts
    - kettle-compiler-plugin/build.gradle.kts
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 02: Test-fixtures home and UnsupportedFeature matchers Summary

kettle-model now has a `java-test-fixtures` source set (Kotest on `testFixturesApi`) wired into four consumer test classpaths,
`checkModelPurity` stays green and the published module metadata carries no test-fixtures variant. Five UnsupportedFeature
matchers shipped tests-first with failure-message tests.

## What changed

- `kettle-model/build.gradle.kts`: `java-library` and `java-test-fixtures` plugins, `testFixturesApi(libs.kotest.assertions.core)`,
  and the two `skip()` lines for `testFixturesApiElements` / `testFixturesRuntimeElements` exactly as kettle-util has them.
- `kettle-mapper`, `kettle-metadata-frontend`, `kettle-tasty-emitter`, `kettle-compiler-plugin`:
  `testImplementation(testFixtures(project(":kettle-model")))` next to the existing Kotest dependency. Not added to kettle-testkit,
  kettle-consumer, kettle-consumer-support, kettle-gradle-plugin.
- New: `UnsupportedFeatureMatchers.kt` (testFixtures) and `UnsupportedFeatureMatchersTest.kt` (kettle-model test source set, 11 tests).

## Evidence

Both worktrees cut from HEAD 7919ceea.

Build wiring:
- `:kettle-model:checkModelPurity` is green with Kotest on the testFixtures classpath (STOP rule not triggered).
- `:kettle-model:outgoingVariants` before: apiElements, mainSourceElements, runtimeElements, testResultsElementsForTest.
  After: those four plus `testFixturesApiElements` and `testFixturesRuntimeElements`. Those two exist only as project-internal
  outgoing variants (needed for `testFixtures(project(...))`); `skip()` keeps them off the `java` component.
- Published-variant proof: `:kettle-model:generateMetadataFileForMavenPublication` writes `build/publications/maven/module.json`
  whose variants are exactly `apiElements` and `runtimeElements` (kettle-model is in `publishableModules`).
- `:kettle-model:compileTestFixturesKotlin`, and `compileTestKotlin` of kettle-model, mapper, metadata-frontend, tasty-emitter,
  compiler-plugin: BUILD SUCCESSFUL, 0 `e:` lines. `w:` lines normalised (path, line:column): 151 before, 151 after, multiset identical.

RED then GREEN:
- RED (`:kettle-model:compileTestKotlin` before the matcher file existed): `e: .../UnsupportedFeatureMatchersTest.kt:28:14 Unresolved
  reference 'shouldHaveSingleRefusal' on receiver of type 'List<UnsupportedFeature>'.` plus the same for `shouldHaveRefusals`
  (53:13) and `shouldHaveNoRefusals` (68:41).
- GREEN: `UnsupportedFeatureMatchersTest` tests=11 failures=0 errors=0 skipped=0. No `w:` line mentions the matcher files.

Class-scoped parity (all `compare` exit 0):

| Module | Scope | before | after |
|--------|-------|--------|-------|
| kettle-model | whole module | 178/0/0/0 | 189/0/0/0 (11 allowed additions: UnsupportedFeatureMatchersTest) |
| kettle-mapper | UnsupportedFeatureRegistryTest | 9/0/0/0 | 9/0/0/0 |
| kettle-metadata-frontend | ClassifierRefNormalizationTest | 6/0/0/0 | 6/0/0/0 |
| kettle-tasty-emitter | NameTableWriterTest | 8/0/0/0 | 8/0/0/0 |
| kettle-compiler-plugin | IrModuleExtractorTest | 53/0/0/0 | 53/0/0/0 |

(tests/failures/errors/skipped.)

## Shape tally (git grep over test sources at HEAD)

| Shape | Sites | Matcher |
|-------|-------|---------|
| `unsupported.single { it.construct == X }` | 15 | shouldHaveSingleRefusal |
| `unsupported.single()` (then `.construct` / fields) | 21 | shouldHaveSingleRefusal / shouldHaveConstruct |
| `assertEquals(X, <feature>.construct)` | 20 | shouldHaveConstruct |
| `unsupported.size` / `refusals.size` and `count { construct == }` | 17 + 2 | shouldHaveRefusals |
| `unsupported.shouldBeEmpty()` | 50 | shouldHaveNoRefusals |
| `assertEquals(loc, <feature>.location)` | 3 | shouldBeLocatedAt |

No matcher fell below the 3-site threshold; none dropped.

## Matcher catalogue

Package `dev.kettle.model.testing`, source set `kettle-model/src/testFixtures`. Import each explicitly. Wrappers whose result
callers ignore are `@IgnorableReturnValue`. All matcher factories are `Matcher<...>` values usable with `should` / `shouldNot`.

| Signature | Semantics | Failure message |
|-----------|-----------|-----------------|
| `infix fun Iterable<UnsupportedFeature>.shouldHaveSingleRefusal(construct: UnsupportedConstruct): UnsupportedFeature` | exactly one feature has the construct; returns it | `expected exactly one refusal with construct <C> but found <k>` newline `refusals were: [<render()>, ...]` |
| `fun Iterable<UnsupportedFeature>.shouldHaveRefusals(construct: UnsupportedConstruct, count: Int)` | exactly `count` features have the construct (0 allowed) | `expected <n> refusal(s) with construct <C> but found <k>` newline `refusals were: [<render()>, ...]` |
| `fun Iterable<UnsupportedFeature>.shouldHaveNoRefusals()` | the iterable is empty | `expected no refusals but found <n>:` then one `render()` per line |
| `infix fun UnsupportedFeature.shouldHaveConstruct(construct: UnsupportedConstruct): UnsupportedFeature` | construct equals; returns receiver | `expected construct <A> but was <B>:` newline `<render()>` |
| `infix fun UnsupportedFeature.shouldBeLocatedAt(location: KSourceLocation): UnsupportedFeature` | location equals; returns receiver | `expected location <L1> but was <L2>:` newline `<render()>` |

Underlying matcher factories: `haveSingleRefusal(construct)`, `haveRefusals(construct, count)`, `haveNoRefusals()`,
`haveConstruct(construct)`, `beLocatedAt(location)`. Negated forms exist (messages `expected not exactly one refusal ...`
etc.) but are untested and not required.

Usage notes for batch plans:
- `shouldHaveSingleRefusal` replaces both `unsupported.single { it.construct == X }` and the `assertEquals(1, size)` plus
  `.single().construct` pair; chain the returned feature into `shouldBeLocatedAt` or field assertions.
- `shouldHaveNoRefusals` replaces `x.unsupported.shouldBeEmpty()` only where the receiver is the full `unsupported` list; a
  filtered-by-construct emptiness check becomes `shouldHaveRefusals(construct, 0)`.
- A filter on more than the construct (for example `"Shape" in it.declarationName`) is not covered; keep `filter` and
  `shouldHaveSize`.

## Residual grep

Not applicable: no existing test file was rewritten in this plan.

## Type ledger

No `assertEquals` / `assertNotEquals` site rewritten (0 checked).

## Deviations

- The first kettle-model before run recorded one failure, `JvmErasureTest > an array nested two thousand levels deep still erases()`
  (`StackOverflowError`), at unchanged HEAD while other executors loaded the machine. A clean rerun of the same unchanged
  worktree passed 178/178 and is the committed baseline (`kettle-model-150-02.before.*`); the failing first run is recorded here
  only. The test is load-sensitive and unrelated to this plan.
- Worktrees `wt-150-02-after` / `wt-150-02-before` already existed at HEAD 7919ceea when the executor started; used as is.
- `testFixturesImplementation(kettle-util)` was not needed and is not added.

## Unverified

- IDE inspections; negated matcher forms (no tests); `shouldBeLocatedAt` with an UNKNOWN-location feature beyond what the tests cover.
- Full-module runs of mapper, metadata-frontend, tasty-emitter, compiler-plugin (only the class-scoped sets above; CI runs the rest).
- Consumption of the fixtures from the four wired modules at test runtime (compile-only: no consumer test uses a matcher yet).
