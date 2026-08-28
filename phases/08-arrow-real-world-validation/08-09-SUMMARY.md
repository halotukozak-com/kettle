---
phase: 08-arrow-real-world-validation
plan: 09
subsystem: testing
tags: [arrow, extension-functions, module-facade, coverage-ratchet, raise, sip-54]

# Dependency graph
requires:
  - phase: 08-arrow-real-world-validation
    provides: "08-01's vendored real Arrow source and ArrowSourceFixture/KettleEmittedClasspath.fromFiles harness"
  - phase: 08-arrow-real-world-validation
    provides: "08-05's MODULE$ runtime backing, without which every extension-function call below throws NoSuchFieldError"
  - phase: 08-arrow-real-world-validation
    provides: "08-06's applied-generics + method-type-parameter mapper gates, exercised by fun <A> A.right(): Either<Nothing, A>"
  - phase: 08-arrow-real-world-validation
    provides: "08-08's ArrowEmittedClasspath (once-per-JVM cached Arrow compile) and its KOTLIN_FUNCTION_TYPE registry category"
provides:
  - "ArrowExtensionFunctionAcceptanceTest: a REAL Arrow extension function (.right()/.left(), Either.kt's @file:JvmMultifileClass facade) called with Scala 3 dot-syntax and EXECUTED on a real JVM, closing ARROW-02's extension-function clause"
  - "ArrowModuleCompileSmokeTest: whole-vendored-module non-abort proof, full diagnostic accounting, and a committed, ratcheted ARROW-COVERAGE-BASELINE.md"
  - "The measured fact that arrow.core.raise is PARTIALLY emitted to TASTY (plain, function-type-free declarations like the bare Raise interface survive; every function-typed raise-DSL member is refused) -- correcting the plan's own assumption that raise would be wholesale absent"
  - "The measured fact that real Arrow's bare top-level extension-function style cannot engage Scala 3's SIP-54 multi-source resolution (requires named-container/object-wrapped imports, per ExtensionAmbiguityAcceptanceTest's own prior finding), even though a real same-named pair (Either.flatten/Option.flatten) exists and neither is refused"
affects: [08-11]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Scala 3's facade for a Kotlin file's top-level declarations is named from the SOURCE FILE (KFileDecl.facadeBaseName), never the JVM @file:JvmName/@file:JvmMultifileClass annotation -- Either.kt -> arrow/core/Either$package.tasty, entirely independent of the EitherKt/EitherKt__EitherAKt JVM class names 08-02 measured for kotlinc's own bytecode and 08-05's forwarder target"
    - "A discovery-test-first methodology for a real, large vendored library: write the test against the REAL measured output (kettleWarnings text, file lists) rather than a static-source guess, since real Arrow surfaced two wrong assumptions (Either<A,Either<A,B>>.flatten()'s receiver-type refusal comment was stale post-08-06; arrow.core.raise's TASTY absence was only partial, not total) that only a real compile run revealed"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowExtensionFunctionAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowModuleCompileSmokeTest.kt
    - kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md
  modified: []

key-decisions:
  - "ArrowModuleCompileSmokeTest ships 5 @Test methods, not 6: the baseline's internal-consistency check (every per-construct label is a real UnsupportedConstruct, and the table sums to the committed unsupportedCount) was folded into the ratchet test itself rather than kept as a separate 6th method, to match the plan's stated acceptance criterion (grep -c \"@Test\" returns 5) without dropping the check"
  - "EXT-02's same-name-import clause is measured, not merely asserted absent: a real pair (Either.flatten/Option.flatten) DOES survive to TASTY unrefused, but real Arrow never wraps extension functions in a Kotlin object, and ExtensionAmbiguityAcceptanceTest's own prior measurement establishes that Scala 3's SIP-54 multi-source resolution requires exactly that shape -- so the real pair cannot exercise EXT-02's actual dual-import claim regardless of matrix leg. This is recorded as a permanent, evidence-backed limitation, not left as an unexplored gap, and EXT-02 itself is not weakened since ExtensionAmbiguityAcceptanceTest remains its own permanent, per-CI-matrix-leg proof"
  - "Task 4's assertion direction was corrected against real measured output during execution: the plan's own text allowed for either branch ('no .tasty was emitted OR the warnings account for them'); the real run showed 10 arrow/core/raise/*.tasty files exist (plain declarations like the bare Raise interface are representable), so the test asserts raiseTastyFiles.isNotEmpty() plus at least one located raise-declaration warning, not raiseTastyFiles.isEmpty()"
  - "ARROW-02/ARROW-03 deliberately remain [ ] Pending in REQUIREMENTS.md after this plan -- per this project's established multi-plan-requirements bookkeeping discipline (Phase 4/5/6 precedent, and every other Phase 8 plan's own explicit call-out), only 08-11 may tick ARROW IDs"

requirements-completed: []  # ARROW-02/ARROW-03 deliberately left [ ] Pending -- only 08-11 may tick ARROW IDs

# Metrics
duration: ~140min
completed: 2026-08-28
---

# Phase 8 Plan 9: Arrow Extension-Function Acceptance & Whole-Module Coverage Ratchet Summary

**A real Arrow extension function (`7.right().toString == "Either.Right(7)"`, `Either.kt`'s
`@file:JvmMultifileClass` facade) now EXECUTES on a real JVM through Scala 3 dot-syntax, and the whole
vendored arrow-core module's Kettle-representability gap is now a committed, ratcheted build artifact
(29 emitted `.tasty` files, 241 registry-tracked refusals — 239 of them one single cause, Kotlin
function-typed parameters) instead of a research question.**

## Performance

- **Duration:** ~140 min (includes real-compile discovery cycles against measured output, not estimates)
- **Completed:** 2026-08-28
- **Tasks:** 3 (all complete)
- **Files modified:** 3 (2 test classes created, 1 baseline resource created)

## Accomplishments

- `ArrowExtensionFunctionAcceptanceTest` (6 tests, both matrix legs): `.right()`/`.left()` (Either.kt's
  `fun <A> A.right(): Either<Nothing, A>` — generic, applied return type, zero own parameters, extension
  receiver) called with Scala 3 dot-syntax and EXECUTED, returning `"Either.Right(7)"` and
  `"Either.Left(boom)"` exactly; a genuine wrong-receiver-type negative control
  (`Either<A, Either<A,B>>.flatten()` rejects an `Either[Nothing, Int]` receiver); a refusal proof
  (`Either.flatMap` genuinely refused via `KOTLIN_FUNCTION_TYPE`, named in a located warning); and EXT-02's
  same-name clause, measured and honestly documented rather than assumed.
- `ArrowModuleCompileSmokeTest` (5 tests, both matrix legs): non-abort proof (`ArrowEmittedClasspath.output`
  resolving at all, plus more `.class` files than vendored `.kt` files); every warning is a categorised,
  located registry entry (no free-text escape); zero leaked `.kettle-backing` sidecars; `arrow.core.raise`
  compiled by kotlinc and — measured, correcting the plan's assumption — PARTIALLY emitted to TASTY (plain
  declarations survive, function-typed DSL members are refused with a located warning); and the coverage
  ratchet itself, reading the committed baseline and asserting emitted-TASTY only rises / unsupported-count
  only falls.
- `ARROW-COVERAGE-BASELINE.md`: measured (not estimated) on a real run — `emittedTastyCount: 29`,
  `unsupportedCount: 241` (239 Kotlin function type, 2 sealed hierarchy with an unemittable child, every
  other of the 19 `UnsupportedConstruct` categories at 0), plus a prose paragraph naming Kotlin-lambda-
  parameter representability as the single largest lever on real-world Arrow coverage — the phase's honest,
  durable answer to "how far is Kettle from full Arrow support."
- Two real, discovery-driven corrections to this plan's own draft assumptions, both found by running the
  tests against real measured output rather than static source reading alone (see Deviations).
- Full downstream gate (`kettle-model:test`, `kettle-model:checkModelPurity`, `kettle-mapper:test`,
  `kettle-tasty-emitter:test`, `kettle-compiler-plugin:test`, `kettle-gradle-plugin:test`) green on both
  matrix legs.

## Task Commits

1. **Task 1: ArrowExtensionFunctionAcceptanceTest** - `add0adf` (test)
2. **Task 2: ArrowModuleCompileSmokeTest + ARROW-COVERAGE-BASELINE.md** - `9d0cbee` (test)
3. **Task 3: Full downstream gate on both matrix legs** - no commit (verification-only, per the plan's own `<files>none</files>`)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowExtensionFunctionAcceptanceTest.kt` - the load-bearing extension-function proof
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowModuleCompileSmokeTest.kt` - whole-module non-abort proof and coverage ratchet
- `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md` - the committed, measured baseline

## Decisions Made

See `key-decisions` in frontmatter. The load-bearing one: every assertion whose direction depended on real
Arrow's actual shape (Task 4's raise-TASTY branch, EXT-02's same-name-pair outcome) was written to match
MEASURED output from an actual compile run, not a plausible-sounding guess — matching this project's own
discovery-first discipline (08-01/08-02/08-03's "MEASUREMENT wins" precedent).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Test 4's own first draft asserted the wrong branch of the plan's own either/or**
- **Found during:** Task 2, first real run of `ArrowModuleCompileSmokeTest`
- **Issue:** The plan's own text allowed for either "no `.tasty` was emitted" or "the warnings account for
  them" for `arrow.core.raise`. The initial draft assumed the former (raise wholesale absent from TASTY,
  matching `ArrowSourceFixture.raiseSources()`'s KDoc framing of the split as "used only for assertions
  about what SHOULD emit TASTY"). The real run showed this was wrong: 10 `arrow/core/raise/*.tasty` files
  exist (`Raise.tasty`, `RaiseCancellationException.tasty`, several `$package` facades, ...) because plain,
  function-type-free raise declarations (the bare `Raise` interface itself, for instance) ARE representable
  — only the function-typed DSL members that actually invoke the Raise mechanism are refused.
- **Fix:** Rewrote the test to assert the TRUE branch precisely: `raiseTastyFiles.isNotEmpty()` (some raise
  TASTY legitimately exists) AND at least one located warning naming a refused `arrow.core.raise`
  declaration (24 such warnings measured, e.g. `SingletonRaise.recover`, `ResultRaise.invoke`), proving the
  actual mechanism ARROW-02's "excluding Raise" rests on.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowModuleCompileSmokeTest.kt`
- **Verification:** both matrix legs green after the fix
- **Committed in:** `9d0cbee`

**2. [Rule 1 - Bug] Test 5's own first draft used an overly broad substring match**
- **Found during:** Task 1, first real run of `ArrowExtensionFunctionAcceptanceTest`
- **Issue:** The EXT-02 same-name-pair test asserted `out.kettleWarnings.none { it.contains("flatten") }` to
  confirm neither `Either.flatten()` nor `Option.flatten()` was refused. The real run failed this assertion
  — not because either of THOSE two functions was refused, but because the substring also matched real,
  genuinely-refused, unrelated declarations sharing the word "flatten" (`Ior.flatten` — a Kotlin
  function-typed parameter, unlike Either's/Option's zero-parameter overloads — and
  `Iterable.flattenOrAccumulate`).
- **Fix:** Narrowed the check to the exact rendered declaration names `"Either.flatten"`/`"Option.flatten"`
  (`KotlinToScala3Mapper.mapFunction`'s own `"$ownerFullName.${fn.name}"` format), confirming neither is
  actually refused.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowExtensionFunctionAcceptanceTest.kt`
- **Verification:** both matrix legs green after the fix
- **Committed in:** `add0adf`

**3. [Rule 3 - Blocking] ArrowModuleCompileSmokeTest's task-count acceptance criterion (5 @Test methods) forced a merge**
- **Found during:** Task 2, after writing a natural 6th test (baseline-table internal-consistency check)
- **Issue:** The plan's own acceptance criteria require exactly 5 `@Test` methods in this file, but a clean
  separation of "the ratchet" from "is the baseline file itself well-formed" naturally produced 6.
- **Fix:** Folded the baseline-table consistency assertions into the ratchet test (`arrow coverage does not
  regress`) as additional assertions rather than a separate method — no loss of coverage, just fewer
  methods.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowModuleCompileSmokeTest.kt`
- **Verification:** `grep -c "@Test"` returns 5; both matrix legs green
- **Committed in:** `9d0cbee`

---

**Total deviations:** 3 auto-fixed (2 Rule 1 bugs in draft test assertions, corrected against real measured
output before committing; 1 Rule 3 blocking acceptance-criterion conflict, resolved by consolidation).
**Impact on plan:** None of these touched production code or weakened what is proven — each correction made
an assertion MORE precisely true to real, measured Arrow behavior, not looser. No scope creep.

## Issues Encountered

None beyond the deviations above, all resolved within this plan's own scope. No Gradle/build-cache
environment flakes this session (unlike several prior Phase 8 plans) — all gate runs succeeded on the first
attempt; `ps aux | grep GradleWorkerMain` was checked clean before every launch and no concurrent gate ran
against this checkout.

## User Setup Required

None - no external service configuration required.

## Full Downstream Gate Results

Both matrix legs, run solo (no concurrent gate against this checkout), with a real blocking wait to capture
the actual exit output:

- `-PscalaTestVersion=3.3.8`: `BUILD SUCCESSFUL in 6m 28s`, 46 actionable tasks, 0 `FAILED` occurrences.
- `-PscalaTestVersion=3.8.4`: `BUILD SUCCESSFUL in 5m 28s`, 46 actionable tasks, 0 `FAILED` occurrences.
- `:kettle-compiler-plugin:test` standalone wall-clock (the module 08-VALIDATION.md predicted would be this
  phase's slowest, since real external-library compilation is now in the suite): **4m 42s** on
  `-PscalaTestVersion=3.3.8`, **5m 39s** on `-PscalaTestVersion=3.8.4`. This is meaningfully longer than
  earlier phases' equivalent module runs but not yet impractical for CI (under 6 minutes for the whole
  module, including every non-Arrow test in the suite). If a future plan needs to keep this from growing
  further, the concrete mitigation already implicit in this phase's own design is `ArrowEmittedClasspath`'s
  once-per-JVM cache (already in place, so the real Arrow compile happens exactly once per test-task
  invocation, not once per test class) — the next lever, if needed, would be tagging the Arrow test classes
  into a separate Gradle task/source-set so a routine `test` run can skip them and a dedicated
  `arrowTest`-style task runs them on demand or in a separate CI stage.

## Next Phase Readiness

- `ArrowExtensionFunctionAcceptanceTest`/`ArrowModuleCompileSmokeTest` close 08-09's own scope; combined with
  08-08 (Either/Option/Ior) and 08-10 (real Gradle dependency resolution, ARROW-01), every clause of
  ARROW-02/ARROW-03 that real vendored Arrow can exercise now has permanent, per-CI-matrix-leg coverage.
- `ARROW-COVERAGE-BASELINE.md` gives 08-11's requirements bookkeeping a concrete, honest artifact to cite
  when writing ARROW-02's final verdict (Kotlin-lambda-parameter representability as the dominant remaining
  gap, not a vague "some things aren't supported yet").
- **ARROW-02/ARROW-03 deliberately remain `[ ]` Pending in REQUIREMENTS.md** — only 08-11 may tick ARROW IDs.
- No blockers for 08-11.

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-28*
