---
phase: 213-arrow-extprop-01-extension-property
plan: 04
subsystem: testkit-consumer-fixtures
tags: [extension-property, consumer-fixtures, arrow]
requires: [213-03]
provides:
  - consumer fixture filter (kettle.fixtureFilter) for ConsumerFixtureFactoryTest
  - real-jar proof for arrow-atomic value (getter and setter) and arrow-fx-stm member value
  - pinned absence of arrow-fx-coroutines errorOrNull
key-files:
  created:
    - kettle-testkit/src/test/resources/consumerFixtures/extprop-atomic-value-getter-setter/
    - kettle-testkit/src/test/resources/consumerFixtures/extprop-stm-member-value/
    - kettle-testkit/src/test/resources/consumerFixtures/extprop-exitcase-error-or-null-refused/
  modified:
    - kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/fixture/ConsumerFixtureFactoryTest.kt
    - kettle-testkit/build.gradle.kts
metrics:
  tasks: 3
  completed: 2026-11-17
---

# Phase 213 Plan 04: Real-jar proof of extension properties Summary

Against the derived arrow-atomic and arrow-fx-stm 2.3.0 jars, `atomic.value`, `atomic.value = 7` and the STM member extension `variable.value` compile and run from Scala; arrow-fx-coroutines `errorOrNull` is not derivable because it is `@PublishedApi internal` in Kotlin, and its absence is pinned.

## Commits (branch feat/extension-property-extraction, pushed)

- a474866a2 test(testkit): fixture-name filter for the consumer factory (Task 1)
- bbc25686e test(testkit): consumer fixtures for extension properties on real Arrow jars (Tasks 2 and 3)
- c2b7d08f1 style: ktlint formatting (CI lint flagged 54 violations in 4 test files from earlier plans plus the factory; `ktlintFormat` applied, `ktlintCheck` green)

## Task 1

`kettle.fixtureFilter` (-P, forwarded as a system property in `tasks.test`, read with `findTypedProperty` into a local val) selects consumer fixture folders by case-sensitive substring; a filter matching nothing fails with a message. The matching function is a small duplicate of the plugin-derive one (the two test source sets share no module). Verified: filter `arrow-either-swap` ran exactly that one fixture, BUILD SUCCESSFUL, no configuration-cache problems printed.

## RED, GREEN

RED was measured, not committed as failing: the branch already contains the feature, so the fixtures pass on it. RED evidence was taken in a throwaway worktree at the commit just before extraction (fixtures + filter copied in):

- extprop-atomic-value-getter-setter: `value value is not a member of java.util.concurrent.atomic.AtomicReference[Int]` (both read and assignment)
- extprop-stm-member-value: `value value is not a member of arrow.fx.stm.STM`
- the refused fixture passed there too (it pins an absence that holds before and after).

GREEN on the branch: `:kettle-testkit:test --tests '*ConsumerFixtureFactoryTest*' -Pkettle.fixtureFilter=extprop`: 3 passed, BUILD SUCCESSFUL (Scala 3.9.0 locally; 3.3.9 and 3.10.1 read from CI).

## Fixtures

- extprop-atomic-value-getter-setter (library `arrowCensus.arrow-atomic`, mainJar arrow-atomic-jvm-2.3.0.jar): `new AtomicReference[Int](1)`, read `.value`, `.value = 7`, read again; prints `1|7`. Uses the expanded receiver type (AtomicReference), per the shapes decision on the typealias.
- extprop-stm-member-value (library `arrowCensus.arrow-fx-stm`): member extension of the STM interface; `new STMFrame(null)` (public JVM constructor of the internal class), `new TVar[Int](5)`, `import stm.*; variable.value` prints `5`. `atomically` is suspend and was not used.
- extprop-exitcase-error-or-null-refused (library `arrowFxCoroutinesJvm`, expect compile-error): see below.

## Remaining refusal on real jars

arrow-fx-coroutines 2.3.0 `ExitCase.errorOrNull` (BracketKt): the property is `@PublishedApi internal` (the `getErrorOrNull$annotations` holder carries `kotlin.PublishedApi`), so the derived facade omits it. No diagnostic is recorded (skipped list empty, no entry in mapperUnsupported); the Scala consumer sees exactly:

`value errorOrNull is not a member of arrow.fx.coroutines.ExitCase`

The earlier plan premise (and the shapes record) treated `errorOrNull` as a public member to be included; it is not part of the public Kotlin API. No `knownGapReason`: this is intended behaviour for an internal declaration. No other extension property diagnostic appeared for the three jars in the derive logs.

## Deviations from Plan

1. [Rule 1] `errorOrNull` success fixture replaced by a pinned-refusal fixture (cause above); the "stm value" behaviour item is delivered as a success fixture, not a refusal.
2. [Rule 3] ktlint failures in earlier-plan test files fixed in a separate style commit so the PR lint job can pass.
3. RED could not be a committed failing state on this branch (see above); evidence recorded from a pre-extraction checkout.
4. The plan's consumer-cache clearing step does not apply: the testkit factory derives into a fresh temp dir per run.
5. fe-other counts per library are not asserted in-repo (plan notes this); they come from the out-of-repo measure script in the closing plan.

## CI

Run 44134670769 (first push): build and resolve green, lint failed (ktlint, fixed in c2b7d08f1). The re-run after the style push is recorded in the report to the caller.

## Known Stubs

None.

## Self-Check: PASSED
