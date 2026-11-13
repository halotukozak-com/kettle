---
phase: 82-arrow-package-facade-overload-matching-fix
plan: 01
subsystem: testing
tags: [kotlin, scala3, tasty, runtime-backing, default-arguments, jvm-descriptors, arrow]

# Dependency graph
requires:
  - phase: 82-arrow-package-facade-overload-matching-fix (82-RESEARCH.md)
    provides: confirmed root cause (RuntimeBackingSpec.Companion.buildDefaultForwarder permutes
      non-trailing dropped parameters to the end of the computed $default descriptor) and the
      proposed mask-driven fix
provides:
  - A fast, sub-second RuntimeBackingSpecTest unit tier reproducing the exact descriptor-ordering
    bug with mixed JVM types (3 RED cases + 1 GREEN trailing-drop guard)
  - A permanent, non-Arrow, mixed-type end-to-end DefaultArgumentAcceptanceTest fixture
    (MIXED_FIXTURE_SOURCE) reproducing the same bug through the real kotlinc -> Kettle -> scalac
    -> JVM pipeline (5 RED cases), serving as both the permanent regression guard (SC3) and the
    generality probe outside Arrow (SC4)
affects: [82-02 (the buildDefaultForwarder fix itself, gated on these RED tests flipping GREEN
  with zero assertion edits)]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Mixed-JVM-type parameter-order regression fixtures: pairing a FunctionN-shaped parameter
      with a differently-typed one (String/Int/custom type) is required to make a descriptor
      permutation visible -- same-typed parameters produce a byte-identical descriptor regardless
      of order and hide the bug."

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt

key-decisions:
  - "No deviation from the plan's exact test shapes/names/fixtures was needed -- every RED test
    failed on the first run for precisely the expected reason (the permuted $default descriptor),
    so no Scala consumer call-shape adjustments were required."
  - "requirements-completed left empty: per this project's kettle-gsd-plan-bookkeeping convention,
    only the closing plan (82-04, or whichever plan lands the actual buildDefaultForwarder fix)
    ticks ARROWFACADE-01 -- this plan deliberately writes RED-only tests and touches zero
    production code."

patterns-established:
  - "RED-first regression fixtures for parameter-order/descriptor bugs must mix JVM types on the
    kept vs. dropped parameters (ideally one FunctionN-shaped), per kettle-test-authoring's own
    rule -- reconfirmed here as the exact reason the pre-existing middleDefault/tag fixtures never
    caught this bug."

requirements-completed: []

# Metrics
duration: ~15min
completed: 2026-10-12
---

# Phase 82 Plan 01: RED Tests for the Non-Trailing Default-Forwarder Descriptor-Order Bug Summary

**Two-tier RED-first regression suite (sub-second unit tier + real kotlinc->scalac->JVM acceptance tier) that reproduces `RuntimeBackingSpec.Companion.buildDefaultForwarder`'s mixed-type non-trailing default-drop descriptor-ordering bug, with zero production code touched.**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-10-12T20:4x (session start, reading plan/context)
- **Completed:** 2026-10-12T20:53:02+02:00
- **Tasks:** 2 completed
- **Files modified:** 2

## Accomplishments

- Added 4 new `RuntimeBackingSpecTest` cases (3 RED, 1 GREEN guard) that build hand-crafted
  `Scala3DefDef`/`Scala3DefaultForward` fixtures and assert directly on
  `DefaultForwarder.defaultMethodDescriptor`, `.descriptor`, `.droppedParamDescriptors`, and
  `.mask` -- covering a leading-FunctionN-kept drop (MODULE_FACADE), a leading-FunctionN-dropped
  drop (MODULE_FACADE), and a middle drop on a plain class member (DEFAULT_FORWARD, ALOAD_THIS
  receiver), plus a trailing mixed-type guard that must stay green.
- Added a permanent, non-Arrow `MIXED_FIXTURE_SOURCE` fixture (`labelled`/`scaled`/`describe`/
  `Tagger.tagWith`) to `DefaultArgumentAcceptanceTest`, kept deliberately separate from the
  existing `FIXTURE_SOURCE` so the pre-existing 10 tests stay unaffected, with 5 new end-to-end
  tests (4 omitted-argument shapes + 1 full-arity regression) that fail RED today on the exact
  `expected no runtime-backing skips` assertion, naming the wrongly-ordered `$default` descriptor.
- Confirmed, by direct measurement on both Scala matrix legs (default `3.9.0` and
  `-PscalaTestVersion=3.3.8`), that every RED/GREEN outcome is identical across legs -- as
  expected, since neither tier depends on the Scala compiler version (the unit tier is pure
  Kotlin/JUnit; the acceptance tier's skip is detected before scalac ever runs).

## Task Commits

1. **Task 1: Unit-tier RED cases in RuntimeBackingSpecTest for mixed-type non-trailing default drops** - `c0a5f056` (test)
2. **Task 2: End-to-end RED fixture in DefaultArgumentAcceptanceTest (permanent regression + non-Arrow generality probe)** - `5fba405e` (test)

**Plan metadata:** (this commit, docs: complete plan)

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` - added `function1`/`function3` private `Scala3TypeRef` fixtures, a `facadeDefaultForwarderFor` helper, and 4 new tests (3 RED, 1 GREEN) pinning the true-original-order contract for `buildDefaultForwarder`.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt` - added `MIXED_FIXTURE_SOURCE`, generalized `fixture`/`run` with an optional `fixtureSource` parameter (existing call sites unchanged), and 5 new end-to-end tests (all RED today).

## Decisions Made

- No fixture/assertion adjustments were needed for either tier -- every new test failed for exactly the predicted reason on the very first run, so no Rule 1/2/3 auto-fixes or deviations from the plan's literal test shapes were applied.
- `requirements-completed` left empty in this summary's frontmatter and REQUIREMENTS.md left untouched, per the project's `kettle-gsd-plan-bookkeeping` convention: this plan writes RED tests only (zero production code), so ARROWFACADE-01 stays Pending until the fix itself lands and the closing plan re-verifies all four success criteria.

## Deviations from Plan

None - plan executed exactly as written. Every RED test failed for the predicted reason on the first run; the one GREEN guard (`a trailing mixed-type drop keeps its descriptor unchanged`) passed as predicted; all 10 pre-existing `DefaultArgumentAcceptanceTest` tests and all pre-existing `RuntimeBackingSpecTest` tests stayed green on both Scala legs.

## Pre-Phase Base

`a7364ced` (confirmed via `git rev-parse HEAD` before Task 1's edits; matches the plan's expected `95ada317...`-descended tip, since `a7364ced` is the actual latest commit — `docs(82): create phase plan`, on top of `95ada317`).

## Verbatim RED Evidence

### Task 1 — RuntimeBackingSpecTest (identical on both Scala legs: default `3.9.0` and `-PscalaTestVersion=3.3.8`)

```
RuntimeBackingSpecTest > a non-trailing drop of a leading parameter keeps the real declaration order when the kept parameter is a FunctionN() FAILED
    org.opentest4j.AssertionFailedError: expected: <(Lkettle/sample/Cache;Lkotlin/jvm/functions/Function3;ILjava/lang/Object;)Ljava/lang/String;> but was: <(Lkotlin/jvm/functions/Function3;Lkettle/sample/Cache;ILjava/lang/Object;)Ljava/lang/String;>

RuntimeBackingSpecTest > a non-trailing drop of a leading FunctionN parameter keeps the real declaration order() FAILED
    org.opentest4j.AssertionFailedError: expected: <(Lkotlin/jvm/functions/Function1;IILjava/lang/Object;)I> but was: <(ILkotlin/jvm/functions/Function1;ILjava/lang/Object;)I>

RuntimeBackingSpecTest > a middle drop on a class member keeps the real declaration order after the receiver() FAILED
    org.opentest4j.AssertionFailedError: expected: <(Lkettle/sample/Box;ILjava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/String;> but was: <(Lkettle/sample/Box;ILkotlin/jvm/functions/Function1;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;>

RuntimeBackingSpecTest > a trailing mixed-type drop keeps its descriptor unchanged() PASSED
```

Test counts both legs: 74 tests completed, 3 failed (the three above), 71 passed (including the trailing-drop guard and every pre-existing case).

### Task 2 — DefaultArgumentAcceptanceTest (identical on both Scala legs: default `3.9.0` and `-PscalaTestVersion=3.3.8`)

```
DefaultArgumentAcceptanceTest > a leading defaulted parameter before a function-typed parameter can be omitted(Path) FAILED
    org.opentest4j.AssertionFailedError: expected no runtime-backing skips; got: [kettle: expected kettle/sample/DefaultsKt.labelled$default(Lkotlin/jvm/functions/Function1;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped, ...]

DefaultArgumentAcceptanceTest > a leading defaulted function-typed parameter can be omitted(Path) FAILED
    (same skip list; relevant entry: kettle/sample/DefaultsKt.scaled$default(ILkotlin/jvm/functions/Function1;ILjava/lang/Object;)I, but that host declares no such member; skipped)

DefaultArgumentAcceptanceTest > a middle defaulted parameter between differently-typed parameters can be omitted(Path) FAILED
    (same skip list; relevant entry: kettle/sample/DefaultsKt.describe$default(ILkotlin/jvm/functions/Function1;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;, but that host declares no such member; skipped)

DefaultArgumentAcceptanceTest > an instance method's leading defaulted parameter of a different type than the kept one can be omitted(Path) FAILED
    (same skip list; relevant entry: kettle/sample/Tagger.tagWith$default(Lkettle/sample/Tagger;ILjava/lang/String;ILjava/lang/Object;)Ljava/lang/String;, but that host declares no such member; skipped)

DefaultArgumentAcceptanceTest > the full-arity call on the mixed-type fixture still works(Path) FAILED
    (same skip list -- run()'s no-skips assertion fails before the full-arity call under test is even reached, since the fixture-wide skip list is checked first)
```

Test counts both legs: 15 tests completed, 5 failed (the five new ones above), 10 passed (every pre-existing `DefaultArgumentAcceptanceTest` test, unaffected by the separate `MIXED_FIXTURE_SOURCE`).

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Both RED tiers are in place and measured on both Scala matrix legs, with assertions written against the TRUE original-declaration-order contract (not implementation details), so the next plan's `buildDefaultForwarder` fix should flip all 8 new assertions (3 unit RED + 5 acceptance RED) GREEN with zero test-assertion edits, per `kettle-test-authoring`'s RED-first discipline.
- `git diff --stat a7364ced..HEAD -- '*/src/main/*'` is empty — confirmed zero production code was touched in this plan, exactly as scoped.
- No blockers. The next plan can proceed directly to implementing the mask-driven `fullParamDescriptors` fix in `RuntimeBackingSpec.Companion.buildDefaultForwarder` (82-RESEARCH.md's proposed fix), then re-run both tiers on both legs plus `ArrowConsumerProofTest` and the sbt/Mill/Gradle Arrow validation spikes per 82-VALIDATION.md's Wave 2 plan.

---
*Phase: 82-arrow-package-facade-overload-matching-fix*
*Completed: 2026-10-12*

## Self-Check: PASSED

- FOUND: `.planning/phases/82-arrow-package-facade-overload-matching-fix/82-01-SUMMARY.md`
- FOUND: `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt`
- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt`
- FOUND commit: `c0a5f056`
- FOUND commit: `5fba405e`
