---
phase: 134-closing-disclosure-full-collision-check-blanket-gate
plan: 03
subsystem: testing
tags: [blanket-gate, baseline, regression, scala-3.9.0]
requires: [134-02]
provides:
  - frozen baseline at 664e2eea and blanket gate at c3bfa24b with per-test failure attribution (COMMUNITY2-10)
key-files:
  created:
    - .planning/phases/134-closing-disclosure-full-collision-check-blanket-gate/134-EVIDENCE-gate.md
  modified: []
metrics:
  completed: 2026-11-10
---

# Phase 134 Plan 03: Frozen baseline and blanket gate Summary

`./gradlew build --continue` ran in two detached worktrees (base `664e2eea`, head `c3bfa24b`) and every one of the 204 failing head tests was attributed against the base set: zero regressions. Verdict: `BLANKET-GATE: PASS (zero regression vs frozen baseline, Scala 3.9.0 single leg)`.

## Results

- Base `664e2eea`: 2739 tests, 170 failures, 1 skipped. Head `c3bfa24b`: 2811 tests, 204 failures, 1 skipped.
- The only test-count change outside kettle-gradle-plugin is kettle-testkit +1 (`Community2AllEightCollisionTest`, passing).
- kettle-gradle-plugin did not compile at base (missing `testImplementation(project(":kettle-util"))`), so it has no executed baseline. At head it ran 71 tests with 34 failures. A reference run (base plus that one dependency line) gave 71/33; the 33 sets are identical by `classname#name`. The 34th is `SpikeHarnessSmokeTest` "the real mill launcher runs and reports its version", a transient hang I terminated (deviation 4); it passes when re-run alone at HEAD (4/4).
- 145 of the 149 kettle-compiler-plugin failures (plus the E018 failures in kettle-testkit) are `[E018] Syntax Error` failures from IntelliJ-collapsed embedded Scala fixtures; they fail identically at base and are deliberately not fixed here (D-02).
- No Thread A class appears in the head failure set.

## Deviations from Plan

1. The baseline scope was widened from the planned nine-class `:kettle-testkit:test` to the identical full `./gradlew build --continue` in a base worktree (caller instruction); the narrow command was not run separately.
2. `P134_BASE` is `664e2eea` (parent of the earliest 134-01/02 commit), so five earlier idiom-sweep batches are already in the baseline.
3. A third worktree (base plus one dependency line) was needed to give kettle-gradle-plugin a comparable reference.
4. One environmental hang: `mill --version`, a child of my own test worker, blocked about 24 minutes; I killed that single child (SIGTERM) so the run could finish. The test is recorded failed in the head XML and passed on re-run. No shared daemon was stopped.
5. This SUMMARY was written afterwards by the 134-04 executor from `134-EVIDENCE-gate.md`; the original 134-03 executor wrote the evidence file and committed it (`e4f4fccd`) but produced no SUMMARY.

## Notes for 134-04

- `b2c754a6`, `c20e4708`, `c3bfa24b` (idiom sweeps, not Thread A) also change four non-test files (`KettleTastyPipeline.kt`, `IrModuleExtractor.kt`, `KettleGradlePlugin.kt`, `ScalaOracle.kt`; 16 insertions, 22 deletions). The head failure set equals the base set module by module, so no failure is attributable to them. The zero-engine-fix proof must list them separately.

## Self-Check: PASSED

Verified after writing: commit `e4f4fccd` exists and touches only `134-EVIDENCE-gate.md`; that file exists, ends with the `BLANKET-GATE: PASS` line, and its per-module table totals (2739/170 base, 2811/204 head) match the figures above.
