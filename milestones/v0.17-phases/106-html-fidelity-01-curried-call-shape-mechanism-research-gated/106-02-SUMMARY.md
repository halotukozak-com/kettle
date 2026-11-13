---
phase: 106-html-fidelity-01-curried-call-shape-mechanism-research-gated
plan: 02
subsystem: testing
tags: [consumer-fixtures, kotlinx-html, gradle, scala3, red-first]

requires: []
provides:
  - trailingBlockFixture Gradle source set (plain-kotlinc, package kettle.trailingblock), additive-only in kettle-testkit/build.gradle.kts
  - trailing-block-omitted-leading-defaults consumer folder pinning the generality gap (defaulted trailing block after defaulted leading parameters) RED
  - kotlinx-html-nested-bare-block-chain consumer folder pinning the roadmap's canonical html/body/p-with-only-a-block shape RED against the real kotlinx-html-jvm:0.12.0 jar
  - kotlinx-html-lone-null-leading-default consumer folder pinning the fix's measured trade-off (div(null) compiles today, will become ambiguous once Mechanism 1 lands) RED
affects: [106-03]

tech-stack:
  added: []
  patterns:
    - "trailingBlockFixture mirrors nameSplitFixture's five Gradle wiring points exactly (SourceSet, Jar task, stdlib dependency, test input, -D system property)"

key-files:
  created:
    - kettle-testkit/src/trailingBlockFixture/kotlin/kettle/trailingblock/TrailingBlocks.kt
    - kettle-testkit/src/test/resources/consumerFixtures/trailing-block-omitted-leading-defaults/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/trailing-block-omitted-leading-defaults/TrailingBlockConsumer.scala
    - kettle-testkit/src/test/resources/consumerFixtures/trailing-block-omitted-leading-defaults/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-bare-block-chain/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-bare-block-chain/NestedBareProbe.scala
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-bare-block-chain/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-lone-null-leading-default/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-lone-null-leading-default/LoneNullProbe.scala
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-lone-null-leading-default/expected.check
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "Measured expected.check fragments directly from real scalac output rather than hand-writing them, per project rule."
  - "lone-null-leading-default's expected.check was pre-filled with the planning-measured fix-prototype fragment (Ambiguous overload...) rather than PLACEHOLDER, per the plan's explicit instruction, since that fragment is never read on this run (the folder fails earlier at the 'expected compilation to fail but it succeeded' check)."
  - "Combined the two kotlinx-html folders' measurement run with the trailing-block folder's final confirmation run into one shared final rerun, since both tasks' fixtures coexist safely and Gradle's own JUnit XML distinguishes each folder's verdict independently."

requirements-completed: [HTMLDSL-04]

duration: 16min
completed: 2026-10-26
---

# Phase 106 Plan 02: RED-first trailing-block fixtures Summary

**Added a plain-kotlinc `trailingBlockFixture` Gradle source set plus three RED consumer-fixture folders (one synthetic generality probe, two real `kotlinx-html-jvm:0.12.0` folders) that pin today's defaulted-trailing-block compile failure and the fix's measured lone-null ambiguity trade-off, with zero production-code changes.**

## Performance

- **Duration:** ~16 min
- **Completed:** 2026-10-26
- **Tasks:** 2 completed
- **Files modified:** 11 (1 modified, 10 created)

## Base SHA

`c95cd2e2bad9b419f6df77e837567dc2fc0047bb` (recorded via `git rev-parse HEAD` before this plan's first commit).

## Accomplishments

- `kettle-testkit/build.gradle.kts` gained a new `trailingBlockFixture` source set, mirroring `nameSplitFixture`'s five wiring points exactly, with zero removed lines (additive-only diff) and a clean configuration-cache check (no "configuration cache" problem lines in either the dry-run or the real test runs — only the normal `Reusing configuration cache.` / `Configuration cache entry reused.` lines).
- `trailing-block-omitted-leading-defaults` pins, on a synthetic plain-kotlinc library, that a defaulted trailing block after defaulted leading parameters cannot be called alone or after a positional prefix today (measured fragment: `Required: String`).
- `kotlinx-html-nested-bare-block-chain` pins the roadmap's literal canonical nested chain (`createHTML().html { ... body { ... p { ... } } } }`) failing against the real `kotlinx-html-jvm:0.12.0` jar (measured fragment: `Required: String`, surfacing at the innermost `b.p { ... }` call site).
- `kotlinx-html-lone-null-leading-default` pins that `div(null)` compiles successfully today (RED for an `expect=compile-error` folder), with the exact `IllegalStateException` message quoted below for 106-03 to flip.
- Final combined verification run: 98 `ConsumerFixtureFactoryTest` cases, 1 intentional failure (`kotlinx-html-lone-null-leading-default`), 0 skipped, 0 errors — every pre-existing folder kept its prior verdict across all three runs.

## Measured fragments (quoted exactly)

**`trailing-block-omitted-leading-defaults/expected.check`** (measured from the real derive-compile-run pipeline, picked from the first of three `[E007] Type Mismatch Error` blocks):
```
Required: String
```
Full measured compiler output at that run (for context, not stored verbatim beyond the fragment above):
```
-- [E007] Type Mismatch Error: .../TrailingBlockConsumer.scala:5:22
5 |    val all = build { (b: Builder) => b.add("x") }
  |                      ^^^^^^^^^^^^^^^^^^^^^^^^^^
  |                      Found:    kettle.trailingblock.Builder => Unit
  |                      Required: String
...
3 errors found
```

**`kotlinx-html-nested-bare-block-chain/expected.check`** (measured from the real `kotlinx-html-jvm-0.12.0.jar` derivation, one error surfacing at the innermost `b.p { ... }` call):
```
Required: String
```
Full measured compiler output at that run:
```
-- [E007] Type Mismatch Error: .../NestedBareProbe.scala:8:14
8 |        b.p { (p: P) =>
  |              ^
  |              Found:    kotlinx.html.P => Unit
  |              Required: String
...
1 error found
```

**`kotlinx-html-lone-null-leading-default`** RED failure quote (the folder's intended RED state; 106-03 turns it GREEN by making the fragment in `expected.check` -- `Ambiguous overload. The overloaded alternatives of method div in package kotlinx.html` -- the real measured output):
```
java.lang.IllegalStateException: expected compilation to fail (a plain -Werror diagnostic) but it succeeded
    at dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.consumer_fixtures$lambda$2$0(ConsumerFixtureFactoryTest.kt:35)
```

## Task Commits

1. **Task 1: trailingBlockFixture source set and its RED consumer folder** - `75cf95d0` (test)
2. **Task 2: RED kotlinx-html folders for the SC2 nested bare chain and the lone-null trade-off** - `a6180309` (test)

_No separate plan-metadata commit was created before this SUMMARY; this file is committed on its own immediately after, per the plan's own Task 2 step 5._

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - additive-only: new `trailingBlockFixture` SourceSet, Jar task, stdlib dependency line, test input wiring, and `-Dkettle.trailingBlockFixture.jar` system property (5 insertion points, 0 deletions)
- `kettle-testkit/src/trailingBlockFixture/kotlin/kettle/trailingblock/TrailingBlocks.kt` - plain-kotlinc `Builder`/`build`/`Builder.section`/`describeRun` generality probe whose functions end in a defaulted trailing block after defaulted leading parameters
- `kettle-testkit/src/test/resources/consumerFixtures/trailing-block-omitted-leading-defaults/*` - RED consumer folder (compile-error, measured fragment `Required: String`)
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-bare-block-chain/*` - RED consumer folder on the real jar (compile-error, measured fragment `Required: String`)
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-lone-null-leading-default/*` - RED consumer folder on the real jar (compile-error expected but call compiles today; expected.check pre-filled with the fix's planning-measured target fragment for 106-03)

## Decisions Made

- Ran one combined `:kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` pass to measure both kotlinx-html folders together (rather than two separate builds), since the plan's per-task re-run instructions are satisfiable from one shared build whose JUnit XML reports each folder's verdict independently; the consumer cache was cleared with `rm -rf ~/.kettle/consumer-cache` before every run that decided a RED/GREEN state (three total: Task 1's own measurement run, Task 2's measurement run, and one final combined confirmation run).
- Worked directly in the main tree rather than a detached scratchpad worktree: the parallel 106-01 plan was already running inside its own pre-existing worktree (`.claude/worktrees/agent-aecb8e3ae47d30fce`), so the main tree's Gradle daemon activity belonged to that worktree's own build, not a contender for this tree.

## Deviations from Plan

None - plan executed exactly as written. No Rule 1-4 auto-fixes were needed; the three measured fragments matched the plan's stated predictions (`Required: String` for both the synthetic and real-jar nested-bare-block gaps; the lone-null folder's "but it succeeded" RED state as predicted).

## Issues Encountered

None. Both measurement runs behaved as predicted: the synthetic fixture's derivation succeeded and only the Scala compile failed (never a derivation-level skip for `build`/`section`/`describeRun`), and the real-jar derivation for both kotlinx-html folders succeeded with only the expected compile outcomes.

## User Setup Required

None - no external service configuration required.

## Verification Evidence

Final combined `ConsumerFixtureFactoryTest` run (JUnit XML, `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml`): `tests="98" skipped="0" failures="1" errors="0"`, with the sole failure being `kotlinx-html-lone-null-leading-default` (intentional RED). `trailing-block-omitted-leading-defaults` and `kotlinx-html-nested-bare-block-chain` both show as passing `compile-error` folders.

`git diff --stat c95cd2e2bad9b419f6df77e837567dc2fc0047bb..HEAD -- '*/src/main/*'` is empty (no production-code changes). `git diff -- kettle-testkit/build.gradle.kts | grep -c '^-[^-]'` was 0 before committing (additions only). `grep -c "trailingBlockFixture" kettle-testkit/build.gradle.kts` is 9 (>= 7). Both new kotlinx-html folders' `description=` lines are non-blank and free of phase/plan/requirement-ID citations (`grep -rcE "Phase [0-9]|106-0|HTMLDSL" <both folders>` is 0).

## Next Phase Readiness

All three RED fixtures are in place and measured, ready for 106-03 to implement Mechanism 1 (flat overloads keeping a defaulted trailing `kotlin.FunctionN` parameter after dropping each positional-prefix suffix of the defaulted run before it) and flip `trailing-block-omitted-leading-defaults`, `kotlinx-html-nested-bare-block-chain`, and `kotlinx-html-lone-null-leading-default` to their stated post-fix values/fragments. No blockers.

## Self-Check: PASSED

All 10 created fixture/source files and both task commit hashes (`75cf95d0`, `a6180309`) were confirmed present on disk and in `git log` before this SUMMARY was finalized.

---
*Phase: 106-html-fidelity-01-curried-call-shape-mechanism-research-gated*
*Completed: 2026-10-26*
