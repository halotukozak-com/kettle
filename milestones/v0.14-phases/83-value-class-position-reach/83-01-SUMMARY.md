---
phase: 83-value-class-position-reach
plan: 01
subsystem: derivation
tags: [value-class, erasure, kotlin-mapper, scala3, jvm-inline]

# Dependency graph
requires: []
provides:
  - "A `@JvmInline value class` in a `kotlin.Any`-typed direct function parameter/return position derives and round-trips on a real JVM"
  - "A Scala-side-constructed value class round-trips through a nullable value-class position on a real JVM"
  - "The bare type-parameter-return residual stays refused, documented as call-site-dependent, not a blanket block"
affects: [84-value-class-member-property-ctor-param-reach]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Function-level value-class refusal guards narrow by disjunct, one measured branch at a time, rather than refusing the whole shape class"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt
    - docs/FEATURE_PARITY.md
    - docs/SUPPORT.md
    - .planning/REQUIREMENTS.md

key-decisions:
  - "Narrowed KotlinToScala3Mapper.kt's function-level value-class guard to only the `returnType.isTypeParameterRef` disjunct; the `kotlin.Any` disjunct is removed entirely rather than special-cased, since the real host already boxes the value and needs no extra handling"
  - "SC2 (nullable construction) required zero engine change -- the companion apply mechanism already handled it since v0.9 Phase 62; the fix was purely a stale-claim correction across test KDoc and two docs pages"

patterns-established: []

requirements-completed: [VALCLASS-09]

# Metrics
duration: 28min
completed: 2026-10-13
---

# Phase 83 Plan 01: Any-Position Guard Narrowing & Nullable Construction Proof Summary

**Narrowed a one-line function-level value-class refusal guard in `KotlinToScala3Mapper.kt` so a `kotlin.Any`-return value-class function derives and round-trips on a real JVM, and proved Scala-side nullable value-class construction already worked with zero engine change.**

## Performance

- **Duration:** 28 min
- **Started:** 2026-10-13T12:20:00Z (approx.)
- **Completed:** 2026-10-13T12:47:55Z
- **Tasks:** 3
- **Files modified:** 7

## Accomplishments
- A real Scala 3 consumer calling `asAny(9.0)` (Kotlin `fun asAny(m: Meters): Any = m`) now gets back a real boxed `Meters` whose `.v` reads `9.0`, and a Scala-constructed `Meters(1.5)` passed into `fromAny(a: Any): Double` correctly reads `1.5` back -- both on a real JVM, both Scala legs (3.9.0 default, 3.3.8).
- A Scala-constructed `Meters(7.0)` round-trips through `boxNullable(m: Meters?): Meters?` on a real JVM (`"Meters(v=7.0)|null"` for the null case), proving nullable value-class positions are fully constructible, not just resolvable -- this required zero production code change since the companion `apply` mechanism already supported it.
- The bare type-parameter-return residual (`fun <T> asT(m: Meters): T`) still refuses with a located FUTURE-05 diagnostic, now documented as depending on the call site's own type argument rather than an unconditional "Any/type-parameter" block.
- Every stale "not yet constructible" / "Any-position stays refused" claim across `ValueClassAcceptanceTest.kt`'s class KDoc, `ValueClassIrProbeTest.kt`'s two test names, `docs/FEATURE_PARITY.md`, and `docs/SUPPORT.md` corrected to the measured reality.
- VALCLASS-09 ticked Complete in `.planning/REQUIREMENTS.md` -- this plan is its only and closing plan.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED -- Any-typed direct position tests, flip stale asAny refusals** - `43fd1619` (test)
2. **Task 2: GREEN -- narrow the function-level guard to the type-parameter-return case** - `c63b1e1f` (fix)
3. **Task 3: SC2 -- nullable-construction regression test and stale-claim corrections** - `4173a9fa` (test)

**Plan metadata:** `237d9b8d` (docs: tick VALCLASS-09 complete)

_Note: Task 1 is RED-first TDD (fails for the right reason on both Scala legs before the fix); Task 2 is the GREEN fix with zero test edits; Task 3 is GREEN-first (shipped behavior, passes on the first run)._

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - Narrowed the function-level value-class guard to refuse only a bare type-parameter return
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` - Mapper-unit tests for the `asAny` maps-cleanly case and the `asT` stays-refused control
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` - New `ANY_POSITION_FIXTURE` real-JVM round-trip test, new Scala-constructed-nullable round-trip test, class KDoc and one test name/comment corrected
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt` - Two stale "asAny stays refused" assertions flipped to "asAny ships"
- `docs/FEATURE_PARITY.md` - Supported-construct row widened; Deferred row narrowed to the real bare-type-parameter-return residual
- `docs/SUPPORT.md` - "Fidelity extras" row and "Not supported yet" table corrected to the measured boundary
- `.planning/REQUIREMENTS.md` - VALCLASS-09 ticked `[x]` Complete, traceability row updated

## Decisions Made
- Removed the `kotlin.Any` disjunct from the guard entirely (not special-cased as "allowed"), since the real kotlinc-compiled host already boxes the value itself and needs no extra runtime-backing work on Kettle's side.
- Kept the type-parameter-return refusal as its own named, unmeasured residual (per the plan's scope guard) -- did not attempt to resolve call-site-dependent boxing in this plan.

## Deviations from Plan

None - plan executed exactly as written. RED failed for the right reason (FUTURE-05 diagnostic naming `asAny`) identically on both Scala legs; GREEN flipped all RED tests with zero test-assertion edits; SC2's new test passed on its first run (GREEN-first, as required); zero production-code (`src/main`) changes outside the single guard edit (confirmed via `git diff --stat <plan-base>..HEAD -- '*/src/main/*'`).

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- VALCLASS-09 fully Complete. Phase 83 continues with plan 83-02 (SC3: nested-chain root-type construction fix, 3 sites, VALCLASS-11), which is independent of this plan's files (`Scala3TypeMapping.kt`, `mapValueClassCompanion`, `RuntimeBackingSpec.kt` -- explicitly out of this plan's scope guard).
- No blockers for 83-02/83-03.

---
*Phase: 83-value-class-position-reach*
*Completed: 2026-10-13*

## Self-Check: PASSED
