---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 03
subsystem: testing
tags: [kotest, infix]
requires: [150-01]
key-files:
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumClassCaseAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMangledMemberAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberBridgeAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/WhenOverSealedAcceptanceTest.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthDualTargetTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ClassFactsMatchersTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssemblyTest.kt
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 03: Dotted single-argument Kotest matchers to infix Summary

The 18 dotted one-argument matcher calls left by Phase 143 in eight test files are now infix; semantics are unchanged.

## What changed

Hand-written edits (a small exact-string Python script asserted each pattern occurred the expected number of times; no regex rewrite).

| Site | After |
|------|-------|
| EnumClassCaseAcceptanceTest:62 | `out.kettleWarnings.filter { ... } shouldHaveAtLeastSize 2` |
| ValueClassMangledMemberAcceptanceTest:73 | `signatures shouldContain "lengthPlusOne(D)D"` |
| ValueClassMemberBridgeAcceptanceTest:175 / 234 / 246 | `rootMethods shouldContainKey nameDescriptor`, `derivedMethods shouldContainKey sig`, `originalMethods shouldNotContainKey sig` |
| WhenOverSealedAcceptanceTest:64-67 | `out.files shouldContain "kettle/sample/<Shape\|Circle\|Square\|Describer>.tasty"` |
| KettleKmpGroundTruthDualTargetTest:225 / 283 | `args?.shouldNotContain(..)` became `if (args != null) { args shouldNotContain "kettle-compiler-plugin" }` (pass-on-null kept) |
| ClassFactsMatchersTest:54/56/58/60 | `(facts shouldHaveMethod ("x" to "()I")) shouldBe facts` and the Field / not-variants likewise |
| ClassFactsMatchersTest:62 | `shouldThrow<AssertionError> { facts shouldNotHaveMethod ("x" to "()I") }` |
| ContextReceiverTypesMeasurementTest:63 | `citedRejection shouldContainIgnoringCase "context parameters"` |
| DerivedJarAssemblyTest:74 | `uuid shouldHaveSize 16` |

Two-argument calls (`facts.shouldHaveMethod("copy", "(II)L...;")` etc.) stay dotted. Imports unchanged (same functions).

Untouched on purpose (9 finder hits that are not real calls): Community2AllEightCollisionTest:216/217,
KotestAssertionsCoreRealLibraryConsumerProofTest:143/144/189/234/266, KotestOkioSqldelightKotlinxIoCollisionTest:124/125
(source strings compiled as input, one of them a comment).

## Evidence

- Both worktrees cut from HEAD 7919ceea.
- Compile (after worktree): `:kettle-compiler-plugin:compileTestKotlin :kettle-gradle-plugin:compileTestKotlin
  :kettle-testkit:compileTestKotlin` BUILD SUCCESSFUL, 0 `e:` lines; no `w:` line in any of the eight files except the
  pre-existing KettleKmpGroundTruthDualTargetTest:120 "Expression is unused" (an untouched line).
- Finder (`dotted-infix.py`) in the after worktree: 9 lines total, 0 after filtering the three fixture-string files.

| Module (class-scoped) | before | after | compare |
|-----------------------|--------|-------|---------|
| kettle-compiler-plugin (4 classes) | 8/0/0/0 | 8/0/0/0 | exit 0 |
| kettle-testkit (3 classes) | 12/0/0/0 | 12/0/0/0 | exit 0 |
| kettle-gradle-plugin (1 class) | 1/1/0/0 | 1/1/0/0 | exit 0 (vacuous, see below) |

(tests/failures/errors/skipped.)

## Residual grep

No JUnit assertion in these files; the finder is the closing check (above).

## Type ledger, non-infix matchers, kept sites

None. Every matcher compiled infix. Nothing kept. No foreign-dirty paths among this plan's files.

## Deviations

None in code. The gradle-plugin class parity is vacuous: `KettleKmpGroundTruthDualTargetTest` fails identically before and
after with `initializationError` because the Gradle TestKit build it launches gets HTTP 429 (Too Many Requests) from
repo.maven.apache.org while resolving `kotlin-gradle-plugins-bom:2.5.0-Beta2`. Two attempts on each side, same result. This is
a network rate limit, not caused by the edit.

## Unverified

- Runtime behaviour of the two rewritten `args` sites in KettleKmpGroundTruthDualTargetTest (the test cannot run here; compile
  verified only; the rewrite is a mechanical `?.` to null-guarded call).
- IDE inspections; full-module test runs.
