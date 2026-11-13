---
phase: 142-dedup-11-repo-wide-helper-deduplication
plan: 11
subsystem: testkit
tags: [dedup, fixtures]
requirements: [DEDUP-11]
key-files:
  created:
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/FixtureDirectories.kt
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/fixture/ScalaExecFixture.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/fixture/TastyDumpFixture.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/fixture/ConsumerFixture.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt
---

# Phase 142 Plan 11: Fixture discovery / setup.properties helper Summary

One testkit-main file (`FixtureDirectories.kt`: `discoverFixtureDirs(root)` and `SetupProperties(setupFile).require(key)`) replaces four copies of `discover` and four of the `require` closure in the fixture runners.

## Commits

- 81b0f4e6: refactor(142-11): share fixture discovery and setup.properties reading via testkit FixtureDirectories (tasks 1 and 2 landed together)

## Verdicts

| Group | Verdict | Copies removed |
|-------|---------|----------------|
| discover (ScalaExec, Consumer, PluginDerive exact; TastyDump near) | CONSOLIDATE | 4. TastyDump differed only by block body vs expression body, same logic, folded in |
| require closure | CONSOLIDATE | 4. Identical bodies and error text; `SetupProperties.require` carries `@IgnorableReturnValue` because TastyDump discards the result under `-Xreturn-value-checker=full` |

## KEEP decisions

- Each runner keeps a one-line `fun discover(root) = discoverFixtureDirs(root)` delegate: the four FactoryTest files call `XRunner.discover(root)` and are outside files_modified.
- `fail` closures stay (R-DIVERGE, different result types).
- `SetupProperties.properties` is exposed because the specs read optional keys directly from the loaded `Properties`.

## Deviations

None in behavior. The PluginDeriveFixture work was done on HEAD in the main tree (explicit-pathspec commit as instructed) instead of a worktree.

## Unverified

- No Gradle, scan scripts or IDE duplicate lint were run (instructed: CI is the oracle; the idea MCP server was unreachable). CI run id and per-module JUnit totals (BEFORE/AFTER) are not recorded and must be taken from the CI run after push.
- Foreign dirty files in the main tree at the time (plan 142-04's emitter test files) were left untouched.
