---
phase: 143-testutil-02-kotest-matchers
plan: 01
subsystem: kettle-util tests
tags: [kotest, power-assert, pilot]
requirements-completed: []
key-files:
  modified:
    - gradle/libs.versions.toml
    - kettle-util/build.gradle.kts
    - kettle-util/src/test/kotlin/dev/kettle/util/PowerAssertWiringTest.kt
    - kettle-util/src/test/kotlin/dev/kettle/util/AssertThrowsTest.kt
  deleted:
    - kettle-util/src/testFixtures/kotlin/dev/kettle/util/AssertContains.kt
    - kettle-util/src/testFixtures/kotlin/dev/kettle/util/AssertIs.kt
    - kettle-util/src/testFixtures/kotlin/dev/kettle/util/AssertSameElementsAs.kt
    - kettle-util/src/test/kotlin/dev/kettle/util/AssertContainsTest.kt
    - kettle-util/src/test/kotlin/dev/kettle/util/AssertIsTest.kt
    - kettle-util/src/test/kotlin/dev/kettle/util/AssertSameElementsAsTest.kt
---

# Phase 143 Plan 01: kettle-util Kotest pilot Summary

Kotest 6.2.6 wired into kettle-util via a new catalog entry, Power Assert moved off the deprecated `includedSourceSets` to `compilationFilter`, kettle-util's seven `assertTrue` calls migrated, and the three hand-rolled assert helpers deleted with their tests.

## What changed

- `gradle/libs.versions.toml`: `kotestAssertions = "6.2.6"` and `kotest-assertions-core` library. `kettle-testkit/build.gradle.kts` (its `kotestAssertionsCoreProbe`) is unchanged.
- `kettle-util/build.gradle.kts`: `testImplementation(libs.kotest.assertions.core)` (not on `testFixturesApi`); `compilationFilter` is an object implementing `PowerAssertCompilationFilter` accepting compilations named `test` and `testFixtures`. The `@OptIn(ExperimentalKotlinGradlePluginApi::class)` is still required (the property is experimental).
- `PowerAssertWiringTest` (3 calls) and `AssertThrowsTest` (4 calls) migrated to `shouldContain` / `shouldBe` / `shouldBeInstanceOf`. The `assert(...)` in PowerAssertWiringTest stays.
- Deleted `assertIs`, `assertContains`, `assertSameElementsAs` fixtures and their three test classes. Repo-wide `git grep` for the three names: 0 hits (no caller existed outside kettle-util).

## Power Assert filter proof

- Real filter: `PowerAssertWiringTest` PASS.
- RED check (filter returning `false`): `PowerAssertWiringTest > a plain assert failure reports the actual sub-expression values() FAILED`, BUILD FAILED; filter restored afterwards, byte-identical to the version that passed.
- `includedSourceSets` does not appear in the forced-rerun Gradle log.

## Counts and parity (from build/test-results XML via 143-tools/test-counts.py)

| Module | Before | After |
|---|---|---|
| kettle-util | tests=30 failures=0 errors=0 skipped=0 | tests=19 failures=0 errors=0 skipped=0 |

Declared parity exception: 11 cases removed with the deleted helper tests, nothing else changed. The diff of `.cases` (before minus the three classes vs after) is empty.
Removed cases:
- AssertContainsTest: fails with a readable message when the element is absent; passes when the element is present; works on a plain Iterable, not just a List
- AssertIsTest: accepts a subtype of the expected type; fails with a readable message when the value is a different type; fails with a readable message when the value is null; returns the value narrowed to the reified type
- AssertSameElementsAsTest: distinguishes duplicate counts; fails with a readable message on a missing element; passes on two empty collections; passes when both collections hold the same elements in a different order

## Compat facts at commit time

1. `:kettle-util:test` green with Kotest on the classpath under `-Xreturn-value-checker=full`.
2. Forced-rerun compile of kettle-util test/testFixtures and kettle-consumer test: zero `e:` lines, no kettle-util warnings, no ignored-return warning from Kotest matchers (the one `Unused return value of 'assemble'` warning is in kettle-consumer's own pre-existing `DeterministicAssemblyTest.kt`, unrelated).
3. `:kettle-coroutines-runtime` testRuntimeClasspath still resolves kotlinx-coroutines-core-jvm 1.11.0.

## Kept-sites ledger

None. `git grep -E 'assert(True|False)\(' -- kettle-util` prints 0.

## Deferred: foreign-dirty

None. `git status -- kettle-util` and the build files were clean in the main tree before editing (the cleanup sweep had already committed `AssertThrows.kt`/`IO.kt` state); neither file was touched.

## Deviations

None. Scripted edits: none beyond catalog/build-file text insertion; test sources were edited per site.

## Wave-2 gate

Wave 2 may start: catalog entry and pilot are committed, all three compat checks hold, kettle-util parity is exact apart from the declared removals.

## Self-Check: PASSED
