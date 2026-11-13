---
phase: 140-fixture-02b-closing-final-re-grep
plan: 02
subsystem: kettle-compiler-plugin tests
tags: [fixture-02b, plugin-derive-fixtures]
requires: [139-AFTER-plugin.cases]
provides: [22 pluginDeriveFixtures folders (operator-, delegprop-, mutprop-, ifacedeleg-)]
affects: [kettle-compiler-plugin test sources]
key-files:
  created: [kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{operator,delegprop,mutprop,ifacedeleg}-*]
  deleted: [OperatorOverloadAcceptanceTest.kt, DelegatedPropertyAcceptanceTest.kt, MutablePropertyAcceptanceTest.kt, InterfaceDelegationAcceptanceTest.kt]
requirements: [FIXTURE-02b]
completed: 2026-11-10
---

# Phase 140 Plan 02: Operator / DelegatedProperty / MutableProperty / InterfaceDelegation Summary

All 21 `@Test`s of four acceptance classes became 22 folder fixtures, each restoring W+S (`emitChecks=no-kettle-warnings,no-runtime-backing-skips`); the four classes had no other tests and were deleted whole.

## Mapping (old class#name -> folder(s) -> expect)

See `140-02-MANIFEST.tsv` (final). Summary: 20 rows -> one folder each (`expect=success`, expected.check equals the original literal); the Operator negative control -> `operator-a-plain-non-operator-method-coincidentally-a` (compile-error, expected.check `value g does not take parameters`) and `-b` (success, `130`).

## Counts

Rows migrated 21, split 0, stays 0. Folders created 22. FAIL->PASS 0. Factory cases added 22, removed 21 (parity_diff: removed=21 added=22 fail_to_pass=0 unexplained=0). manifest_check --final: OK rows=21 waivers=0.

## Disclosures

- Literal mismatches: none; every original literal equals the fixture's real result (fixtures green).
- Negative control: the plan scan suggested blank scalac options, but the original `compileConsumer` passed `-Werror`, so `-a` keeps the runner default `-Werror` (same as the original). Single outcome per folder, no dual-outcome pinning.
- Kotlin-line ledgers: no `kt19..kt24.txt` entry names any of these four classes, so no `skipKotlinLines` was set.
- Runner-key gaps / KEPT-IN-KOTLIN / residue: none. No `ScalaOracle.compile(` site remains in these classes (files deleted).
- Combined landing: Tasks 1 and 2 were landed in one commit (shared worktree run) instead of two.
- Scala consumers rewritten with braces (HEAD sources were indentation style).
- Kettle-owned comment references to the deleted class names remain in `kettle-mapper` / `kettle-tasty-emitter` / `examples` comments (prose pointers, out of scope).
- Foreign dirty main-tree files: none at start (`git status` clean).
- Environment incident: the scratchpad and shared Gradle daemon are shared with parallel executors; another executor's `./gradlew --stop` killed my first two factory runs mid-way (no test failures). The final run used `--no-daemon`.
- Main-tree refresh: the working-tree deletion of the four old test files was denied by the sandbox, so they remain as untracked stale files in the main tree (HEAD has them deleted); fixture folders were restored from HEAD.

## Commands

- `./gradlew :kettle-compiler-plugin:test --no-daemon --rerun --console=plain --continue --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest'` in the worktree: BUILD SUCCESSFUL in 6m 13s, 283 cases PASSED, 0 failed (22 of them this plan's).
- `manifest_check.py ... --final`: OK. `cases.py | sort` then `parity_diff.py --classes ...`: unexplained=0.

## Commits

- 84e8cdf4 test(140-02): migrate OperatorOverload, DelegatedProperty, MutableProperty, InterfaceDelegation acceptance tests to plugin-derive fixtures

## Self-Check: PASSED
