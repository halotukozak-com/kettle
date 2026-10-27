---
phase: 107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first
plan: 01
subsystem: testing
tags: [kotlinx-datetime, ktor-client-core, consumer-fixtures, cross-file-toplevel-merge, star-projection, regression-coverage]

# Dependency graph
requires:
  - phase: 106
    provides: declared-first collision precedence in resolveDefaultOverloadCollisions, which (per 107-RESEARCH.md) is the mechanism that now resolves UtcOffset's cross-file factory merge
provides:
  - Permanent GREEN-first regression coverage for both measured verdicts of DATETIME-01 (UtcOffset fully reachable; HttpClient's generic overload reachable, two overloads pinned at the pre-existing star-projection boundary)
  - A corrected, dated KDoc note replacing the stale "UtcOffset still collides" claim in KotlinxDatetimeConsumerProofTest.kt
affects: [107-02]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Consumer fixture folders (not Kotlin-string-embedded Scala) for every new derive-compile-run proof, per kettle-test-authoring"
    - "GREEN-first regression fixtures for already-working behaviour, asserting the measured value on first run"
    - "Tripwire fixtures (expect=compile-error) pin a known, already-disclosed engine boundary with its real scalac fragment, never @Disabled"

key-files:
  created:
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-datetime-utcoffset-factory-arities/{setup.properties,UtcOffsetProbe.scala,expected.check}
    - kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-factory-overload/{setup.properties,HttpClientFactoryProbe.scala,expected.check}
    - kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-block-star-projection-gap/{setup.properties,HttpClientEngineBlockProbe.scala,expected.check}
    - kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-block-only-overload-gap/{setup.properties,HttpClientBlockOnlyProbe.scala,expected.check}
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt

key-decisions:
  - "HttpClient's generic-overload fixture ships as variant B (compile-time reachability only): an anonymous HttpClientEngineFactory override of create(...) failed scalac's override check twice (wildcarded Function1[? >: HttpClientEngineConfig, Unit], then exact Function1[HttpClientEngineConfig, Unit]), both rejected with \"their type parameters differ\" -- the plan's two-attempt budget was exhausted, so the fallback compile-only shape was used instead of debugging scalac's generic-override matching further"
  - "The stale KotlinxDatetimeConsumerProofTest KDoc passage describing a live UtcOffset double-facade collision was kept verbatim (historical record) with an appended dated Resolved note, per kettle-finding-triage convention, rather than rewritten"

requirements-completed: [DATETIME-01]

# Metrics
duration: ~55min
completed: 2026-10-26
---

# Phase 107 Plan 01: UtcOffset/HttpClient Regression Fixtures Summary

**Four new consumer fixture folders plus one new Kotlin test method permanently pin both of DATETIME-01's confirmed non-defect verdicts: UtcOffset's four arities are fully reachable, and HttpClient's generic engine-factory overload compiles while the other two overloads are tripwired at the pre-existing invariant star-projection boundary.**

## Performance

- **Duration:** ~55 min
- **Started:** ~2026-10-26T19:36 UTC (approx, first file reads)
- **Completed:** 2026-10-26T20:31 UTC
- **Tasks:** 2
- **Files modified/created:** 13 (4 new fixture folders = 12 files, plus 1 existing Kotlin test file)

## Accomplishments
- `UtcOffset()`, `UtcOffset(1)`, `UtcOffset(1, 30)`, `UtcOffset(1, 30, 0)` are now permanently proven to compile `-Werror` and run on a real JVM against the real, unmodified `kotlinx-datetime-jvm:0.8.0` jar, measured value `Z|+01:00|+01:30|+01:30`
- The derivation's own skip list is pinned with a non-vacuous assertion pair: exactly one skip/unsupported entry for the synthesized `UtcOffsetJvm$package.UtcOffset()` zero-arg copy, and zero for the host `UtcOffset$package`'s declared factory
- `HttpClient(engineFactory, _ => ())` is proven to compile `-Werror` against the real, unmodified `ktor-client-core-jvm:3.6.0` jar (compile-time reachability; no real engine ships with ktor-client-core)
- The two star-projection-blocked `HttpClient` overloads are pinned as named tripwires with their real measured scalac fragments: `HttpClient(engine, block)` -> "Missing type parameter for io.ktor.client.HttpClientConfig"; `HttpClient(block)` -> "Ambiguous overload"
- The stale class-level KDoc passage in `KotlinxDatetimeConsumerProofTest.kt` describing a live UtcOffset double-facade collision now carries a dated "Resolved (re-measured 2026-10-26)" correction note, kept alongside the original text as a historical record
- Zero production-code changes: `git diff --stat a0f06d13..HEAD -- '*/src/main/*'` is empty over this plan's own commits

## Task Commits

Each task was committed atomically in a disposable worktree (`p107-01`, branched from `master` at `8baecae4`), then fast-forward-merged back into the main tree:

1. **Task 1: UtcOffset round-trip fixture, skip-list pin, and Resolved KDoc note** - `0267e537` (test)
2. **Task 2: HttpClient generic-overload fixture and two star-projection tripwires** - `40108394` (test)

**Base SHA:** `8baecae4` (master HEAD before this plan's first commit; pre-phase base for the `*/src/main/*` check is `a0f06d13`, per the plan's own frontmatter)

_No TDD RED/GREEN split was used: both tasks are GREEN-first regression fixtures for already-working behaviour, per `kettle-test-authoring`'s "Regression fixtures: GREEN-first" rule -- each fixture/assertion passed on its first real measurement, with only the two `HttpClient` variant-A `create`-override compile attempts needing correction before landing variant B._

## Files Created/Modified

- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-datetime-utcoffset-factory-arities/{setup.properties,UtcOffsetProbe.scala,expected.check}` - new success fixture; measured value `Z|+01:00|+01:30|+01:30`
- `kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-factory-overload/{setup.properties,HttpClientFactoryProbe.scala,expected.check}` - new success fixture (variant B, compile-time only); measured value `compiled`
- `kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-block-star-projection-gap/{setup.properties,HttpClientEngineBlockProbe.scala,expected.check}` - new tripwire; measured fragment `Missing type parameter for io.ktor.client.HttpClientConfig`
- `kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-block-only-overload-gap/{setup.properties,HttpClientBlockOnlyProbe.scala,expected.check}` - new tripwire; measured fragment `Ambiguous overload`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` - new test method `UtcOffset's cross-file factory merge skips only the synthesized zero-arg copy`; appended Resolved KDoc note; dropped a GSD citation ("resolves Open Question 1 by") from Method 9's own comment

## Decisions Made

- **HttpClient's generic-overload fixture ships as variant B, not variant A.** The plan's variant A (an anonymous `HttpClientEngineFactory` subclass whose `create` override throws to prove the merged call reaches a real engine factory on a real JVM) failed scalac's override-compatibility check twice: first with the plan's own wildcarded parameter type `Function1[? >: HttpClientEngineConfig, Unit]`, then with an exact-match `Function1[HttpClientEngineConfig, Unit]`. Both attempts produced the identical scalac complaint "their type parameters differ" even though the second attempt's parameter type textually matched the abstract method's `Required:` signature scalac itself printed. Per the plan's explicit two-attempt budget, variant B (compile-only reachability, proving the merged term resolves and type-checks without constructing a real engine) was used instead. This is a measurement finding about scalac's override matching against this particular Kotlin-derived generic trait shape, not a Kettle mapper/emitter defect — recorded here rather than investigated further, since the plan scoped this as out-of-bounds "fix" territory.
- **The stale KDoc passage was kept verbatim with an appended dated correction**, per `kettle-finding-triage`'s convention and the plan's explicit instruction, rather than edited or deleted — it still accurately documents a real pre-Phase-106 measurement.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] HttpClient engine-factory overload fixture fell back to variant B after two failed variant-A compile attempts**
- **Found during:** Task 2
- **Issue:** The plan's variant A `create` override (wildcarded `Function1[? >: HttpClientEngineConfig, Unit]`) failed to compile: scalac rejected it with "their type parameters differ." The plan's own fallback instruction permitted adjusting the parameter type to the exact `Required:` signature scalac printed, at most two attempts. The second attempt (exact-match `Function1[HttpClientEngineConfig, Unit]`) also failed with the identical "their type parameters differ" complaint.
- **Fix:** Fell back to the plan's own documented variant B (compile-time-only reachability probe), exactly as the plan instructed for this scenario. Updated `setup.properties`'s `description=` to the plan's variant-B wording and `expected.check` to the measured value `compiled`.
- **Files modified:** `kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-factory-overload/{HttpClientFactoryProbe.scala,setup.properties,expected.check}`
- **Verification:** `BUILD SUCCESSFUL` on a cache-cleared `--rerun`; the fixture's compile succeeded and its run returned the measured value `compiled`, matching `expected.check`.
- **Committed in:** `40108394` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking, explicitly anticipated and resolved per the plan's own fallback instruction)
**Impact on plan:** No scope creep — this is the exact contingency the plan itself described and pre-authorized ("Variant B (fallback, compile-time reachability only, the shape the research measured)"). No production code was touched or needed.

## Issues Encountered

None beyond the documented deviation above. All three Task 2 tripwire/success fixtures' measured texts matched (or, for the two compile-error tripwires, exactly matched) the research document's predicted fragments on the very first real measurement:
- `ktor-client-core-httpclient-engine-block-star-projection-gap`: measured `Missing type parameter for io.ktor.client.HttpClientConfig` (exact match to research prediction)
- `ktor-client-core-httpclient-block-only-overload-gap`: measured `Ambiguous overload` (exact match to research prediction)

## Measured expected.check values (verbatim)

- `kotlinx-datetime-utcoffset-factory-arities/expected.check`: `Z|+01:00|+01:30|+01:30`
- `ktor-client-core-httpclient-engine-factory-overload/expected.check`: `compiled`
- `ktor-client-core-httpclient-engine-block-star-projection-gap/expected.check`: `Missing type parameter for io.ktor.client.HttpClientConfig`
- `ktor-client-core-httpclient-block-only-overload-gap/expected.check`: `Ambiguous overload`

**HttpClient verdict line:** HttpClient: 1 overload proven (compile-time reachability, variant B), 2 pinned (star-projection boundary)

## Verification Evidence

- Both task-level verify commands (`./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" [--tests "*KotlinxDatetimeConsumerProofTest*"] --rerun`, cache-cleared with `rm -rf ~/.kettle/consumer-cache` beforehand) ended `BUILD SUCCESSFUL` on their final run, executed in the plan-mandated clean worktree (`p107-01`, branched from `master`'s `8baecae4`).
- Final combined verification run (both test filters together, cache-cleared, `--rerun`): `BUILD SUCCESSFUL in 3m 7s`.
- `TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml`: `tests="102" failures="0" errors="0"` (99 pre-existing + 3 new from this plan's Task 2; Task 1's new fixture folder brought the pre-Task-2 count to 100, consistent with 99 pre-existing fixtures plus 1 new).
- `TEST-dev.kettle.testkit.consumer.KotlinxDatetimeConsumerProofTest.xml`: `tests="7" failures="0" errors="0"` (6 pre-existing methods + the 1 new method this plan added).
- `git diff --stat a0f06d13..HEAD -- '*/src/main/*'` (restricted to this plan's own two commits): empty. `git log --oneline a0f06d13..HEAD -- '*/src/main/*' | grep -c "107"`: `0`.
- `git diff --stat a0f06d13..HEAD -- kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorClientCoreRealLibraryConsumerProofTest.kt`: empty (file never touched).
- Worktree cleanup confirmed: `git worktree list` shows no `p107-01` entry after the fast-forward merge and `git worktree remove --force` (the `--force` was required only because of a single pre-existing, untracked, explicitly-do-not-touch leftover directory, `.planning/phases/39-default-parameter-bridge-exposure/`, that predated this plan and was never staged, read, or modified).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- DATETIME-01 is now permanently regression-guarded for both measured halves; 107-02 (docs and bookkeeping, per this plan's own scope guard) can proceed to update `docs/FEATURE_PARITY.md`/`ROADMAP.md`/`REQUIREMENTS.md`/`STATE.md` without any further mapper/emitter investigation needed.
- One open, unresolved observation for 107-02 (or a future milestone) to optionally note: the two failed variant-A `create`-override attempts against `HttpClientEngineFactory` ("their type parameters differ" even with an exact-match parameter type) may be worth a closer look if a future phase ever needs to construct a real `HttpClientEngineFactory` instance from Scala against a derived jar — this plan deliberately did not investigate further, per its own scope guard against "fixing" anything in this research-first phase.

## Self-Check: PASSED

All 13 created/modified files confirmed present on disk; both task commits (`0267e537`, `40108394`) confirmed present in `git log --oneline --all`.

---
*Phase: 107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first*
*Completed: 2026-10-26*
