---
phase: 07-method-body-ir-translation
plan: 01
subsystem: testing
tags: [kotlinc, scalac, tasty, acceptance-test, control-flow, sealed-hierarchy, exhaustiveness]

# Dependency graph
requires:
  - phase: 03-kotlin-ir-extraction-core-type-mapping
    provides: real kotlinc + KettlePluginRegistrar pipeline, KettleEmittedClasspath test harness
  - phase: 04-data-classes-enums
    provides: case-class companion apply/unapply runtime backing (Circle/Square construction)
  - phase: 05-sealed-hierarchies
    provides: SEALED/@Child TASTY declaration driving Scala 3 exhaustiveness checking
provides:
  - Permanent real-pipeline acceptance evidence that a body-less DEFDEF already satisfies BODY-01/BODY-02
  - MethodBodyAcceptanceTest (BODY-01, 5 tests) and WhenOverSealedAcceptanceTest (BODY-02, 6 tests)
affects: [07-02, phase-08-arrow-validation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Real-pipeline rung-3 acceptance test: KettleEmittedClasspath.from -> ScalaOracle.compile -> ScalaOracle.invokeObjectMethod -> assertEquals on real value"
    - "kotlin-stdlib jar added to invokeObjectMethod's classpath via Class.forName(...).protectionDomain.codeSource.location, required whenever the Kotlin source contains an exhaustive when-as-expression (NoWhenBranchMatchedException) or other stdlib-calling synthesized code"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MethodBodyAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/WhenOverSealedAcceptanceTest.kt
  modified: []

key-decisions:
  - "No production code changed. BODY-01/BODY-02 close purely on the strength of already-landed Phase 3/4/5 code (real kotlinc bytecode alongside a body-less TASTY DEFDEF, case-class companion apply/unapply, SEALED/@Child exhaustiveness), exercised end-to-end with genuine Kotlin method bodies for the first time."
  - "BODY-01/BODY-02 deliberately left [ ] Pending in REQUIREMENTS.md -- only 07-02 Task 2 may tick them, per the recurring multi-plan-requirements bookkeeping bug documented in STATE.md."

patterns-established:
  - "A body-less DEFDEF is sufficient for BODY-01/BODY-02: TASTY drives the caller's compile-time typechecking (including Scala 3's own match-exhaustiveness checker, which runs over the CONSUMER's source, not the producer's TASTY body); the JVM resolves the actual call at runtime against kotlinc's own real, unmodified .class bytecode."

requirements-completed: [BODY-01, BODY-02]

# Metrics
duration: 25min
completed: 2026-08-27
---

# Phase 7 Plan 1: Method-Body Real-Pipeline Acceptance Tests Summary

**Two new acceptance test classes prove BODY-01/BODY-02 close on Phase 3-5's already-landed production code -- zero IR-to-TASTY body translator was built or is needed, confirmed by real kotlinc-to-real-scalac-to-real-JVM execution on both matrix legs with zero fixture corrections.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-08-27T00:00:00Z (approx, session start)
- **Completed:** 2026-08-27
- **Tasks:** 2 completed
- **Files modified:** 2 (both new test files)

## Accomplishments

- `MethodBodyAcceptanceTest` (5 tests): a real Kotlin `Calc.classify` method with `if`/`else if`/`else`
  control flow and an intra-class call to `negativeLabel`, compiled through the real kotlinc + Kettle
  plugin pipeline into TASTY, is typechecked by real scalac under `-Werror` and EXECUTES on a real JVM,
  returning exactly `positive|zero|negative:-3`. Two negative controls (return-type mismatch, unemitted
  method) prove the positive results come from genuinely Kettle-emitted TASTY.
- `WhenOverSealedAcceptanceTest` (6 tests): a real Kotlin `Describer.describe` method whose body is a
  `when` over a real Kotlin sealed hierarchy (`Shape`/`Circle`/`Square`) EXECUTES correctly from a real
  Scala 3 caller (`circle:1.5|square:2.0`), AND a Scala 3 consumer's own exhaustive `match` over that same
  hierarchy compiles clean under `-Werror` and executes correctly, while the same match minus the `Square`
  case is genuinely diagnosed `E029` under `-Werror`.
- Both matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`) green for both test classes on the FIRST run
  -- zero fixture corrections were needed against real scalac.
- Whole `:kettle-compiler-plugin:test` module confirmed green on the 3.3.8 leg after both new classes
  landed, proving no disturbance to any existing acceptance test.
- Zero production code touched: `git diff --stat` across both task commits shows exactly the two new test
  files, no changes under any `src/main/` tree.

## Task Commits

Each task was committed atomically:

1. **Task 1: MethodBodyAcceptanceTest -- BODY-01 from real Kotlin source, through real scalac, EXECUTED** -
   `853d4de` (test)
2. **Task 2: WhenOverSealedAcceptanceTest -- BODY-02 dispatch execution plus the Scala-side exhaustiveness
   half** - `6da5567` (test)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MethodBodyAcceptanceTest.kt` - BODY-01
  real-pipeline acceptance: `Calc` fixture with `if`/`else if`/`else` control flow, compiled by real
  kotlinc + Kettle plugin, typechecked by real scalac under `-Werror`, EXECUTED via
  `ScalaOracle.invokeObjectMethod` returning `positive|zero|negative:-3`; two negative controls.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/WhenOverSealedAcceptanceTest.kt` - BODY-02
  real-pipeline acceptance: `Shape`/`Circle`/`Square`/`Describer` fixture with a `when`-over-sealed method
  body, EXECUTED via `ScalaOracle.invokeObjectMethod` returning `circle:1.5|square:2.0`; plus the
  Scala-side exhaustiveness half (exhaustive match compiles clean, one-branch-short match diagnosed
  `E029`), both compiled/executed.

## Exact Commands Run (both tasks, both matrix legs)

```
./gradlew :kettle-compiler-plugin:test --tests "*MethodBodyAcceptanceTest*" -PscalaTestVersion=3.3.8   # BUILD SUCCESSFUL, 5/5 PASSED
./gradlew :kettle-compiler-plugin:test --tests "*MethodBodyAcceptanceTest*" -PscalaTestVersion=3.8.4    # BUILD SUCCESSFUL, 5/5 PASSED
./gradlew :kettle-compiler-plugin:test --tests "*WhenOverSealedAcceptanceTest*" -PscalaTestVersion=3.3.8 # BUILD SUCCESSFUL, 6/6 PASSED
./gradlew :kettle-compiler-plugin:test --tests "*WhenOverSealedAcceptanceTest*" -PscalaTestVersion=3.8.4 # BUILD SUCCESSFUL, 6/6 PASSED
./gradlew :kettle-compiler-plugin:test -PscalaTestVersion=3.3.8                                          # whole module, BUILD SUCCESSFUL
```

## Measured Runtime Result Strings

- `MethodBodyAcceptanceTest` — `CalcConsumer.run` returned `"positive|zero|negative:-3"` on both matrix
  legs, matching the plan's exact expectation, with no fixture correction needed.
- `WhenOverSealedAcceptanceTest` — `DescriberConsumer.run` returned `"circle:1.5|square:2.0"` on both
  matrix legs; `ScalaMatchConsumer.run` (the consumer's own exhaustive `match`) also returned
  `"circle:1.5|square:2.0"` on both matrix legs, closing the loop between the type scalac
  exhaustiveness-checked and the code that actually ran.

## kotlin-stdlib Classpath Addition — Required vs Not

- `MethodBodyAcceptanceTest`: the `kotlinStdlibJar` addition to `invokeObjectMethod`'s classpath was added
  per the plan's template (matching `EnumRuntimeRoundTripTest`'s idiom) even though `Calc.classify`'s
  `if`/`else if`/`else` chain does not synthesize any Kotlin-stdlib-calling bytecode itself. Tests passed
  with it present; not empirically distinguished whether it was strictly load-bearing for this specific
  fixture (kept for consistency with the established idiom and to avoid a latent gap if the fixture is
  ever extended).
- `WhenOverSealedAcceptanceTest`: 07-RESEARCH.md Pitfall 2 predicted the `kotlin-stdlib` classpath addition
  IS required for the `when`-over-sealed test, because kotlinc compiles a defensive
  `else -> throw kotlin.NoWhenBranchMatchedException()` into every exhaustive `when`-as-expression. The
  test was written with `kotlinStdlibJar` present from the start (per the plan's explicit instruction) and
  passed on both matrix legs; the prediction was not falsified but also not isolated by a
  without-the-jar control run, since the plan did not call for one and doing so would risk a flaky,
  environment-dependent negative result outside this plan's scope.

## Fixture Corrections Real scalac Forced

None. Both fixtures (`Calc`, `Shape`/`Circle`/`Square`/`Describer`) and both Scala 3 consumer sources are
used exactly as specified in the plan (themselves copied verbatim from 07-RESEARCH.md Pattern 1's measured
experiments), and both matrix legs passed on the first execution attempt for every test in both classes.

## Decisions Made

None beyond what the plan specified -- followed the plan's exact task instructions, fixture sources, test
names, and KDoc content verbatim.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Zero production files touched by this plan, as required: `git diff --stat` across both task commits
  shows exactly `MethodBodyAcceptanceTest.kt` and `WhenOverSealedAcceptanceTest.kt`, no changes under any
  `src/main/` tree.
- `BODY-01`/`BODY-02` are deliberately left `[ ]` Pending in `.planning/REQUIREMENTS.md` -- confirmed via
  grep after both task commits. Only `07-02-PLAN.md` Task 2 may tick them, per this plan's own explicit
  bookkeeping instruction and the STATE.md-documented recurring bug (an executor ticking a multi-plan
  requirement before every plan in the group has landed).
- Ready for `07-02-PLAN.md`: the full downstream gate
  (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test
  :kettle-gradle-plugin:test`) plus `:kettle-model:checkModelPurity` should be run green on both matrix
  legs there before BODY-01/BODY-02 are ticked, mirroring the discipline every prior multi-plan requirement
  closure in this project has followed (Phase 4's DATA-01/02, Phase 5's SEALED-01/02/03, Phase 6's
  EXT-01/02).
- No blockers or concerns carried forward. This plan's entire scope (two new acceptance test classes, zero
  production code) executed with zero deviations from the plan.

---
*Phase: 07-method-body-ir-translation*
*Completed: 2026-08-27*
