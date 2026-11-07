---
phase: 136-v2-11-residual-mechanical-cleanup
plan: 03
status: complete
requirements: [TESTUTIL-01, DEDUP-09, DEDUP-10]
---

# 136-03 Summary: assertThrows test-fixtures helper, phase gate, closing bookkeeping

## What shipped

**TESTUTIL-01: Complete.** `kettle-util` gets its first `java-test-fixtures` source set. A reified
`assertThrows<T : Throwable>(noinline executable: () -> Any): T` helper, annotated `@IgnorableReturnValue`,
delegates to `org.junit.jupiter.api.Assertions.assertThrows` and discards the lambda's result with
`val _ = executable()`. `kettle-consumer` consumes it via
`testImplementation(testFixtures(project(":kettle-util")))` — `kettle-consumer` cannot depend on
`kettle-testkit` per its own build-file comment, and plain `src/test` output isn't visible cross-module, so
test fixtures were the only route. A new `UtilTestFixturesConsumptionTest.kt` proves the cross-module call.

Commits (all pathspec-scoped, in order):
- `30fd9008` test(136-03): add failing contract tests for a test-fixtures assertThrows helper
- `899ca635` feat(136-03): add reified assertThrows to kettle-util test fixtures
- `0cc8d442` feat(136-03): consume kettle-util test fixtures from kettle-consumer tests

## TDD evidence

RED: `$S/red.log` — `BUILD FAILED`, 5× `Unresolved reference 'assertThrows'` in `AssertThrowsTest.kt`.
GREEN: `$S/green.log` — `BUILD SUCCESSFUL in 14s`; `TEST-dev.kettle.util.AssertThrowsTest.xml` reports
`tests="5" skipped="0" failures="0" errors="0"`.

Warning contract: `grep -cE '^w: .*(AssertThrows|AssertThrowsTest)\.kt' warn.log` = `0` — the helper itself
and its test file compile with zero return-value-checker warnings.

Checker-flag probe: a temporary `returnValueCheckerProbe()` appended to `AssertThrows.kt` produced 1 `w:`
line on recompiling `:kettle-util:compileTestFixturesKotlin`, proving `-Xreturn-value-checker=full` reaches
the `testFixtures` compilation via the shared `kotlin { compilerOptions { } }` extension block. The probe
line was then removed.

Counterfactual (recorded, not committed): a throwaway `JunitAssertThrowsProbe.kt` calling
`org.junit.jupiter.api.assertThrows` directly (not this repo's helper) over `"1x".toInt()` produced:
```
w: .../JunitAssertThrowsProbe.kt:5:80 Unused return value of 'toInt'. It was coerced to 'Unit' due to a functional parameter type.
```
confirming the motivating problem (JUnit5's own `assertThrows` trips the checker on a must-use lambda
result) is real. The probe file was deleted afterward and never committed.

Consumer-side: `$S/consumer.log` — `BUILD SUCCESSFUL in 30s`;
`TEST-dev.kettle.consumer.UtilTestFixturesConsumptionTest.xml` reports `tests="1" skipped="0" failures="0"
errors="0"`, with 0 return-value-checker warnings on the new test file.

Configuration cache: `$S/cc.log` — "Configuration cache entry stored.", no problems reported.

## Publication-parity verdict

`$S/pub.diff` and `$S/pub.diff.module` are both empty (0 bytes): `kettle-util`'s generated
`pom-default.xml` and `module.json` are byte-identical before and after adding the `java-test-fixtures`
plugin, confirming the two `withVariantsFromConfiguration(...) { skip() }` lines keep both test-fixtures
variants out of the published `java` component.

## Known contract edge (disclosed, not fixed)

The helper's signature is `() -> Any`, not `() -> Any?`, as locked by TESTUTIL-01's requirement text. A
lambda whose last expression has a nullable (`Any?`) static type does not compile against this helper. This
is an accepted, deliberate narrowing, not a defect.

## Phase-wide gate (ROADMAP Success Criterion 4)

`PHASE_BASE` `8313d887` → `PHASE_HEAD` `0cc8d442`. Two detached worktrees, BASE run to completion before
HEAD, across kettle-util, kettle-metadata-frontend, kettle-tasty-emitter, kettle-consumer, kettle-testkit.
Every per-module diff is exactly the 6 declared head-only PASS additions (5 `AssertThrowsTest` +
1 `UtilTestFixturesConsumptionTest`); zero other differences. 15 pre-existing failures (kettle-tasty-emitter
4, kettle-consumer 1, kettle-testkit 10) plus 1 pre-existing SKIP (kettle-testkit) reproduce identically on
both trees — not regressions. Full detail, per-module table, and commit classification in
`136-GATE-EVIDENCE.md`. Scope guard confirms every non-`.planning` file touched between the endpoints is a
subset of the 9 code files across Plans 136-02 and 136-03; every other commit in that range (6 commits,
Phase 131 closure docs and a Phase 141 scope correction) touches only `.planning/`.

Worktrees `$WT`, `$WB`, `$WH` all removed with `git worktree remove --force`; `git worktree list` shows only
the main tree.

## Requirement status at phase close

- **TESTUTIL-01: Complete.**
- **DEDUP-09: PARTIAL.** 0/6 shipped; all 6 `URLClassLoader(` sites deferred (`ModuleFacadeRuntimeBackingTest.kt`
  1, `RuntimeBackingPassTest.kt` 3, `ClassFileEditorTest.kt` 2) — each sat under a live foreign writer when
  Plan 136-01 was attempted, so it was withdrawn. All 3 files are clean now (see `deferred-items.md`'s
  "Status at phase close"), making them candidates for a future follow-up, but no plan in this phase
  re-attempted them.
- **DEDUP-10: PARTIAL.** 2/6 `classNodeOf` + 1/5 `metadataAnnotation()` removed (both in
  `PerUnitEmissionRobustnessTest.kt` and `ActualTypeAliasFixtureHygieneTest.kt`), plus the disclosed scope
  extension `reconstructMetadataAnnotation()` 1/5 removed + `PerUnitEmissionRobustnessTest.kt`'s equivalent
  inline fold-in. 4 files remain deferred (`ContextReceiverTypesMeasurementTest.kt`,
  `MultiFileClassGroundTruthTest.kt`, `MultiFileFacadeFixtureTest.kt`, `KotlinxDatetimeConsumerProofTest.kt`)
  — each held a live foreign writer during Plan 136-02's execution window. All 4 are clean now; same
  follow-up-candidate note as DEDUP-09.
- `ConsumerMainTest.kt`'s `org.junit.jupiter.api.assertThrows` import was deliberately NOT migrated to
  `dev.kettle.util.assertThrows` — out of TESTUTIL-01's literal scope (the requirement only needs the
  helper to exist and be consumable, which `UtilTestFixturesConsumptionTest.kt` proves), and the file is
  still dirty with an unrelated live foreign writer's edit at phase close.

REQUIREMENTS.md, ROADMAP.md (Phase 136 section + progress row) and STATE.md updated accordingly in this
plan's closing commit.

## Self-Check: PASSED

- All 3 cited TESTUTIL-01 commits resolve in `git log` and their `git show --stat` match the declared files.
- The gate's 10 logs each contain a `BUILD` line; the `.cases` diffs were read directly, not summarized from
  memory.
- `git worktree list` confirms only the main tree remains.
- `grep -cE '^- \[x\] \*\*TESTUTIL-01\*\*' .planning/REQUIREMENTS.md` = 1;
  `grep -cF 'PARTIAL (Phase 136' .planning/REQUIREMENTS.md` = 2.
