---
phase: 18-milestone-validation
plan: 01
subsystem: examples
tags: [kotlin, scala-3, tasty, kettle, feature-showcase, scala-cli, gradle]

# Dependency graph
requires:
  - phase: 12-type-aliases-interface-delegation
    provides: typealias and interface-delegation emission (TYPEALIAS-01/02, DELEG-01)
  - phase: 13-inner-classes
    provides: single-level inner class Option-B emission (INNER-01)
  - phase: 14-default-arguments
    provides: copy() partial application, non-trailing defaults, constructor defaults (DEFARG-01/02/03)
  - phase: 16-generic-constructor-inference
    provides: Creator Applications / `new` inference fix for generic classes (GENINFER-02)
  - phase: 17-value-classes
    provides: "@JvmInline value class erase-everywhere + unsigned-primitive round-trip (VALCLASS-01/02)"
provides:
  - "4 new Kotlin fixture files (ValueClasses.kt, TypeAliases.kt, InterfaceDelegation.kt, InnerClasses.kt) in examples/feature-showcase/kotlin-lib"
  - "2 extended Kotlin fixture files (Defaults.kt: Person/middleDefault/Sized; Variance.kt: Pair<A,B>/Tag)"
  - "Assertion-bearing Main.scala demonstrating and asserting all 9 in-scope v1.1 constructs (DEFARG-01/02/03, VALCLASS-01/02, TYPEALIAS-01/02, DELEG-01, INNER-01, GENINFER-02)"
  - "Removal of the stale GENINFER-02 'currently mis-infers' workaround comment (Phase 16 fixed the gap)"
affects: [18-02, 18-03, 18-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Showcase-as-CI-gate: every demonstrated construct in Main.scala now carries a concrete assert(actual == expected, message), converting a print-only human-eyeball artifact into a falsifiable one (non-zero scala-cli exit on regression)"
    - "Every expected value copied verbatim from an existing passing rung-3 acceptance test, never invented, to keep the showcase and the unit-suite oracle in lockstep"

key-files:
  created:
    - examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/ValueClasses.kt
    - examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/TypeAliases.kt
    - examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/InterfaceDelegation.kt
    - examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/InnerClasses.kt
  modified:
    - examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/Defaults.kt
    - examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/Variance.kt
    - examples/feature-showcase/scala-consumer/Main.scala

key-decisions:
  - "Renamed showcase symbols to avoid collisions with existing showcase fixtures: TypeAliasAcceptanceTest's Box/Alias -> AliasedBox/BoxAlias (Box<T> already taken by Variance.kt's generic fixture), ValueClassAcceptanceTest's greet/label -> greetName/nameOf (greet already taken by Defaults.kt's named-args fixture)"
  - "GENINFER-02's new assertion-bearing block was inserted directly after the existing covariance/contravariance demo in the '=== Core Shapes ===' section (where the stale comment lived), while all other 8 constructs got a new dedicated '=== v1.1 Extended Kotlin Fidelity ===' section near the end of Main.scala"

requirements-completed: []

# Metrics
duration: ~20min
completed: 2026-09-04
---

# Phase 18 Plan 01: Showcase Extension for v1.1 Constructs Summary

**Extended `examples/feature-showcase` with real Kotlin fixtures and 22 assertion-bearing Scala 3 consumer
demos covering all 9 in-scope v1.1 constructs, converting the showcase from a print-only artifact into a
CI-gradeable one that fails with a non-zero exit on any wrong computed value.**

## Performance

- **Duration:** ~20 min
- **Completed:** 2026-09-04T01:16:14+02:00
- **Tasks:** 3 completed
- **Files modified:** 7 (4 created, 3 modified)

## Accomplishments
- Added real Kotlin fixtures for DEFARG-01/02/03 (Person/middleDefault/Sized), GENINFER-02
  (Pair<A,B>/Tag), VALCLASS-01/02 (Meters/Name, addU/wideU/byteU/shortU), TYPEALIAS-01/02
  (AliasedBox/BoxAlias, Handler), DELEG-01 (Repo/Backing/Store), and INNER-01 (Outer/Inner)
- Extended `Main.scala` with 22 `assert(...)` statements — one or more per construct sub-case —
  every expected value copied verbatim from the corresponding passing rung-3 acceptance test
- Removed the stale GENINFER-02 "currently mis-infers" workaround comment; both `new Box(Circle(1.0))`
  (inferred) and bare `Box(Circle(1.0))` (Creator Applications) now compile and assert
  `.value.radius == 1.0`, alongside the still-working explicit `new Box[Circle](...)` control
- Verified end-to-end via `./run.sh` (the 3.3.8 consumer leg): real kotlinc → real Kettle compiler
  plugin → real scalac → real JVM, exit code 0, prints `Done.`, zero `AssertionError`

## Task Commits

1. **Task 1: Extend Defaults.kt (DEFARG-01/02/03) and Variance.kt (GENINFER-02 two-type-param)** - `762aeaf` (feat)
2. **Task 2: Create ValueClasses.kt, TypeAliases.kt, InterfaceDelegation.kt, InnerClasses.kt** - `e422a52` (feat)
3. **Task 3: Extend Main.scala with assertion-bearing demos; remove stale GENINFER-02 comment** - `355e5f7` (feat)

**Plan metadata:** (this commit) - `docs(18-01): complete showcase-extension plan`

_Note: no TDD tasks in this plan (type="auto" tdd="false" for Task 3); all changes are additive fixture/consumer content, verified via the real end-to-end build rather than a unit-test RED/GREEN cycle._

## Files Created/Modified
- `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/Defaults.kt` - added Person (DEFARG-01), middleDefault (DEFARG-02), Sized (DEFARG-03)
- `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/Variance.kt` - added Pair<A,B>/Tag (GENINFER-02 two-type-param fixture)
- `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/ValueClasses.kt` - new: Meters/Name (VALCLASS-01), addU/wideU/byteU/shortU (VALCLASS-02)
- `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/TypeAliases.kt` - new: AliasedBox/BoxAlias (TYPEALIAS-01), Handler (TYPEALIAS-02)
- `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/InterfaceDelegation.kt` - new: Repo/Backing/Store (DELEG-01)
- `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/InnerClasses.kt` - new: Outer/Inner (INNER-01)
- `examples/feature-showcase/scala-consumer/Main.scala` - GENINFER-02 assertion-bearing demo replacing the stale comment; new "=== v1.1 Extended Kotlin Fidelity ===" section asserting DEFARG-01/02/03, DELEG-01, TYPEALIAS-01/02, INNER-01, VALCLASS-01/02

## Decisions Made
- Renamed TypeAliasAcceptanceTest's `Box`/`Alias` to `AliasedBox`/`BoxAlias` in the showcase because `Box<T>` was already taken by `Variance.kt`'s generic covariance fixture
- Renamed ValueClassAcceptanceTest's `greet`/`label` to `greetName`/`nameOf` in the showcase because `greet(name, greeting)` was already taken by `Defaults.kt`'s named-arguments fixture
- Both renames were pre-specified in the plan's `<interfaces>` block, not discovered mid-execution — followed as written

## Deviations from Plan

None - plan executed exactly as written. The Task 3 line-range correction referenced in the user's
instructions (commit `1fc5602`) was already applied to the plan file before this execution began; the
corrected prose was followed as-is.

## Issues Encountered
None. `./gradlew compileKotlin -q` was clean after both Task 1 and Task 2; `./run.sh` passed on the first
full run with all 22 assertions holding against the real emitted TASTY.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- All 9 in-scope v1.1 constructs (DEFARG-01/02/03, VALCLASS-01/02, TYPEALIAS-01/02, DELEG-01, INNER-01,
  GENINFER-02) now have both a real Kotlin fixture and an assertion-bearing Scala consumer demo, ready for
  18-02/18-03's full both-legs gate and 18-04's VALID-01 closure.
- This plan touched ONLY `examples/**`; `git status --porcelain -- 'kettle-*/src/main/*'` is empty, confirmed
  zero Kettle production code changes.
- No requirement IDs ticked by this plan (by design — 18-04 owns VALID-01).

---
*Phase: 18-milestone-validation*
*Completed: 2026-09-04*

## Self-Check: PASSED

All 8 created/modified files found on disk; all 3 task commits (`762aeaf`, `e422a52`, `355e5f7`) found in
git log.
