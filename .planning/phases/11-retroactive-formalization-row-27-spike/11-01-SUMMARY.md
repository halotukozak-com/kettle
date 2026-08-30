---
phase: 11-retroactive-formalization-row-27-spike
plan: 01
subsystem: testing
tags: [acceptance-tests, rung-3, runtime-backing, operator-overload, nullable-types, delegated-properties]

requires:
  - phase: 10
    provides: the v1.0 pipeline + the 2026-08-29 post-v1.0 gap-closure acceptance tests being hardened
provides:
  - out.attribution.runtimeBacking.skipped.isEmpty() assertion at all 11 fixture-emission sites across 8 acceptance tests
  - FIDELITY-02 operator coverage broadened to minus/times/unaryPlus/not (unary_bang) + set->update index assignment
  - FIDELITY-03 Int? -> java.lang.Integer boxed-wrapper runtime-class assertion
  - FIDELITY-04 self-contained var-delegated read+reassign case inside DelegatedPropertyAcceptanceTest
affects: [phase-11 closing plan 11-03, phase-11 verification]

tech-stack:
  added: []
  patterns:
    - "Dual-channel diagnostic assertion: assert out.kettleWarnings.isEmpty() AND out.attribution.runtimeBacking.skipped.isEmpty() at every fixture-emission site"

key-files:
  created: []
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NamedArgumentAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/OperatorOverloadAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NullableTypeAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DelegatedPropertyAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InternalVisibilityAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FunctionLiteralWithReceiverAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CallableReferenceAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FunInterfaceAcceptanceTest.kt

key-decisions:
  - "No production change needed — all 8 tests were green on the fast leg on first run with the new runtimeBacking.skipped assertion; no residual spurious skip surfaced"
  - "The `not` operator alias is tested under the 'unary_bang' convention name (OperatorOverloadAcceptanceTest line ~210), not the literal string 'unary_!' the plan's must_have guessed — substance (not() -> !a executes) is covered"

patterns-established:
  - "Dual-channel assertion pair: every acceptance-test fixture-emission site asserts BOTH kettleWarnings.isEmpty() AND attribution.runtimeBacking.skipped.isEmpty() — closes the signal channel the 2026-08-29 facadeForwarders bug hid in"

requirements-completed: []

duration: ~40min (executor rate-limited near end; bookkeeping finalized by orchestrator)
completed: 2026-08-30
---

# Phase 11 Plan 01: Test Hardening Summary

**The ten 2026-08-29 formalization acceptance tests now assert real runtime-backing cleanliness, broadened operator coverage, boxed-primitive class identity, and a self-contained var-delegated round trip — no production change was required.**

## Performance

- **Duration:** ~40 min (executor hit the session rate limit while finalizing; all 3 task commits landed; SUMMARY/STATE/ROADMAP finalized by the orchestrator)
- **Completed:** 2026-08-30
- **Tasks:** 3/3 committed (`2c96b3e`, `e6689fd`, `0a57768`)
- **Files modified:** 8 test files (+228 / −6)

## Accomplishments

- **Task 1 (`2c96b3e`)** — added `assertTrue(out.attribution.runtimeBacking.skipped.isEmpty(), ...)` immediately after the existing `kettleWarnings` assertion at all 11 fixture-emission sites across the 8 tests that previously asserted only `kettleWarnings` (`OperatorOverload` and `CallableReference` each have a second inline site). All green on `-PscalaTestVersion=3.8.4` on first run — no spurious skip, no production fix.
- **Task 2 (`e6689fd`)** — `OperatorOverloadAcceptanceTest` broadened from 4 exercised operators to 9 of FIDELITY-02's set: added `minus`, `times`, `unaryPlus`, `not` (unary_bang convention), and the distinct `set`→`update` index-assignment path (+123 lines).
- **Task 3 (`0a57768`)** — `NullableTypeAcceptanceTest` now asserts a Kotlin `Int?` return arrives in Scala as runtime class `java.lang.Integer` (not `scala.Int`); `DelegatedPropertyAcceptanceTest` gained a self-contained `var`-delegated (`setValue`/`getValue`) read-then-reassign case so FIDELITY-04's `var` half no longer depends on a different file.

## Deviations

- **Executor rate-limited near completion.** The gsd-executor hit the claude.ai session limit right after committing Task 3. All 3 task commits are clean and scoped to exactly the 8 intended test files. The orchestrator finalized SUMMARY.md / STATE.md / ROADMAP.md.
- **Rogue project-wide reformat quarantined.** The rate-limited executor left the working tree with 85 files of unrelated IDE-style reformatting (declaration reordering, trailing commas, multi-dollar-string rewrites) touching production code and vendored Arrow fixtures — none of it part of this plan. It was **not committed**; it is preserved in `git stash@{0}` ("rogue project-wide reformat from 11-01 executor") for inspection/drop. The 3 task commits are unaffected.
- **`unary_!` must_have string:** the plan's `must_haves.artifacts` expected the literal string `unary_!` in `OperatorOverloadAcceptanceTest.kt`; the executor named that case after the "unary_bang" convention instead. The behavior (`not()` → `!a`, executed, asserted) is covered.

## Verification

- Executor reported all targeted tests green on `-PscalaTestVersion=3.8.4` (fast leg). Both-legs proof + full gate is deferred to plan 11-03 per the validation strategy.
- `grep -rl 'runtimeBacking\.skipped\.isEmpty()' kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/` → 11 files (the 8 hardened + `CompanionFactory`/`MutableProperty` already solid + one more).
- `.planning/REQUIREMENTS.md` and `.planning/FEATURE-PARITY.md` unchanged (this plan carries no requirement IDs).

## Follow-ups for 11-03 (closing plan)

- Run the full gate on **both** 3.3.8 and 3.8.4; rebuild both showcases on both consumer legs.
- Decide whether `git stash@{0}` (the rogue reformat) should be dropped — recommend **drop** unless the team wants a separate formatting pass.
