---
phase: 138-fixture-02a-new-compiler-plugin-derive-fixture-infra
plan: 05
status: complete
requirements: [FIXTURE-02a]
tags: [fixtures, compiler-plugin, gate, phase-close]
key-files:
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/runtime-error-consumer-throws/
    - .planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra/138-AFTER-plugin.cases
    - .planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra/138-AFTER-testkit.cases
    - .planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra/138-GATE-EVIDENCE.md
  modified:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/README.md
completed: 2026-11-10
---

# 138-05 Phase 138 closing gate

## Result

PHASE138-GATE: PASS (Scala 3.9.0, single leg). The real AFTER run of `kettle-compiler-plugin` and `kettle-testkit`,
taken in a detached worktree at `c4cd5080`, matches the frozen BEFORE baseline (`66c3adf1`) except for the
intentional migration. Every diff line is classified in `138-GATE-EVIDENCE.md`.

| module | BEFORE | AFTER |
|---|---|---|
| kettle-compiler-plugin | 666 = 517 PASS / 149 FAIL / 0 SKIP | 683 = 537 PASS / 146 FAIL / 0 SKIP |
| kettle-testkit | 408 = 397 PASS / 10 FAIL / 1 SKIP | 408 = 397 PASS / 10 FAIL / 1 SKIP (diff empty) |

Plugin arithmetic: 42 migrated `@Test` cases removed (39 PASS, 3 baseline `[E018]` FAIL), 59 cases added, all PASS
(49 `PluginDeriveFixtureFactoryTest` dynamic cases and 10 `PluginDeriveEmitChecksTest` cases). 517 - 39 + 59 = 537;
149 - 3 = 146. No outcome change among the other 624 shared cases. The 146 failures are the pre-existing
IntelliJ-collapsed-embedded-Scala family, untouched by decision.

## Runtime-error fixture

`runtime-error-consumer-throws` (Kotlin `Guard` class, Scala `Consumer.run` that throws
`IllegalStateException("fixture-over-limit")`) proves `expect=runtime-error`: the logged chain is
`InvocationTargetException: null <- IllegalStateException: fixture-over-limit` and `expected.check` is a substring of
it. Committed as `c4cd5080` together with a README sentence that `crash` stays unproven.
`expect=crash` was NOT proven: no real scalac internal-assertion test exists in the old tests at `7b19fd04` (the only
`MatchError: 162` mention asserts the crash is absent), and a contrived crash was not invented.

## Final cross-plan tallies

- Fixture folders: 49 (6 ActualDeclarationKind, 2 DataClassUnapply, 2 JvmStatic, 12 ConstructorDefault, 5 ArrowEither,
  21 ValueClass, 1 runtime-error).
- Original `@Test` methods deleted: 42 (6 + 2 + 2 + 8 + 4 + 20).
- Exclusions beyond the 3 in 138-RESEARCH.md: 6 methods in 2 categories (4 DataClassUnapply compile-success-only, 2
  ArrowEither runtime-conditional).
- Phase plans: 6 (138-06 gap closure added emit-time checks to 38 fixtures).

## Disclosed gaps

Plain-JVM control half of the multiplatform annotation-class test; `no-kettle-warnings` and `expectClassWithoutTasty`
unavailable in derived-jar mode (fail loudly); `expect=crash` unproven; the exclusions above. See
`138-GATE-EVIDENCE.md`.

## Commits

- `c4cd5080` runtime-error fixture and README note (5 files).
- the gate-evidence commit (AFTER case lists, GATE-EVIDENCE, this SUMMARY) and the bookkeeping commit
  (REQUIREMENTS, ROADMAP, STATE) follow; their SHAs are in the final report.

## Deviations from Plan

**1. [Scope] Plan said 2 commits and 5 ROADMAP plan lines.** The phase gained plan 138-06 after this plan was written,
so ROADMAP lists 6 plans, and a third change (the runtime-error fixture) was requested and committed first.
**2. [Process] The testkit diff is empty.** The plan allowed for Community2AllEightCollisionTest-era differences; none
exist because the BEFORE baseline already contains that test.

## Self-Check: PASSED

Verified: `c4cd5080` exists; the 49 `PluginDeriveFixtureFactoryTest` PASS lines and the totals were read back from
`build/test-results` XML in the AFTER worktree; the testkit diff exit code was 0; the AFTER failing set minus the
BEFORE failing set is empty (`comm -13` count 0).
