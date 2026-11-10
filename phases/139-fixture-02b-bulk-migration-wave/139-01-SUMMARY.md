---
phase: 139-fixture-02b-bulk-migration-wave
plan: 01
subsystem: testing
tags: [plugin-derive-fixtures, runner, tdd]
requires: []
provides:
  - plugin-derive runner keys R1-R6 (compile-success, no-derived-skips, kotlincArgs/jvmTarget, consumerClasspath/invokeClasspath, expectFiles/expectNoFiles, expectWarningCount, re: warning lines, comma scope, expectConsumerOutputBlank)
  - 139-BEFORE-plugin.cases baseline
affects: [139-02, 139-03, 139-04, 139-05, 139-06, 139-07, 139-08]
key-files:
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveEmitChecksTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/README.md
  created:
    - .planning/phases/139-fixture-02b-bulk-migration-wave/139-BEFORE-plugin.cases
requirements-completed: [FIXTURE-02b]
completed: 2026-11-10
---

# Phase 139 Plan 01: Runner capabilities and BEFORE baseline Summary

The plugin-derive fixture runner now expresses every emit-time and consumer-side assertion class the 45 Phase 139 originals made, each key fail-fast on bad input and covered by a positive and a negative control.

## Baseline (Task 1)

Base SHA aa6f7f7a, untouched detached worktree, full `:kettle-compiler-plugin:test --continue --rerun-tasks` (14m5s, BUILD FAILED on the frozen failures): 683 cases = 537 PASS / 146 FAIL / 0 SKIP, identical line-for-line to 138-AFTER-plugin.cases. Pre-change counts: PluginDeriveEmitChecksTest 10, PluginDeriveFixtureFactoryTest 49 (dynamic). Commit 6d0447ae.

## New runner keys

- `expect=compile-success`: consumer must compile under `scalaOptions`, nothing executed; `entryPoint` or an `expected.check` file is a fail-fast error; the runner never reads `expected.check` for it.
- `emitChecks=no-derived-skips` (+ `EmitObservation.derivedSkips`, set from `DerivedJar.skipped` in derived-jar mode, null in IR/arrowCore mode where it throws).
- `kotlincArgs` (with `@context-parameters` token expanding via `contextParametersFlagArgs()`), `jvmTarget`: IR mode, no arrowCore, single `.kt` file; rejected at parse for derived-jar/arrowCore and at run time for multi-file folders.
- `consumerClasspath` (`kettle-runtime`, `kettle-runtime-derived-stdlib`; compile + invoke) and `invokeClasspath` (`kotlin-reflect`; invoke only); unknown tokens fail at parse, missing system property fails naming it.
- `expectFiles` / `expectNoFiles`: exact match on the emitted file list; null channel (derived-jar) throws.
- `expectWarningCount`: `min..max=text;...`, either bound optional; malformed entries (no bound, min>max, bad shape) fail fast.
- `expected.warnings` lines starting `re:` are regexes (find semantics); regexes are validated at parse; paragraph rule unchanged.
- `runtimeBackingSkipScope` accepts a comma list (any-of).
- `expectConsumerOutputBlank=true`: scalac output must be blank after a successful compile; only legal with success/compile-success/runtime-error.

README documents every key with syntax and mode restrictions.

## Evidence

- RED (12037f05): PluginDeriveEmitChecksTest fails to compile (missing `EmitObservation.derivedSkips`, `PluginDeriveExpect.COMPILE_SUCCESS`, spec `kotlincArgs`/`jvmTarget`/`consumerClasspath`/`invokeClasspath`). The red is compile-level because the tests use those new members.
- GREEN (18958deb): PluginDeriveEmitChecksTest 28/28 (10 unchanged + 18 new), PluginDeriveFixtureFactoryTest 49/49, `dev.kettle.plugin.fixture.*` green. `git diff` of `*/src/main` empty.
- Parity after the full suite: 701 cases = 555 PASS / 146 FAIL (the same 146); zero BEFORE lines removed or changed (`comm -23` empty); the only additions are the 18 new PluginDeriveEmitChecksTest cases, all PASS. Counts from build/test-results XML via cases.py.

## Deviations from Plan

- [Rule 1 - test defects, no assertion edited] After the first green run two test-side defects surfaced and were fixed without changing any asserted behaviour: `assertEquals([], ...)` needed an explicit `emptyList<String>()`, and `FutureContinuation` is generic so the consumer Scala uses `classOf[...FutureContinuation[?]]`.
- The red state is a single compile failure covering the whole class, so the pre-existing 10 cases were not individually "still passing" during RED; they pass in GREEN unchanged.
- Foreign dirty files in the main tree (IDE reformatting, ~75 entries) were not touched; the three runner paths were clean in the main tree and were refreshed from HEAD (cmp byte-identical to the green worktree copies).

## Wave 2

139-02/03/04 can start: the keys above exist at HEAD 18958deb and the BEFORE baseline is frozen.

## Self-Check: PASSED

Commits 6d0447ae, 12037f05, 18958deb exist; the three runner files and 139-BEFORE-plugin.cases are present and byte-identical to the worktree copies that ran green.
