---
phase: 33-multifile-class-facade-merging
plan: 03
subsystem: testing
tags: [kotlin-metadata, scalac, kotlinx-datetime, real-library, red-by-design, gate-scope, dependency-graph]

# Dependency graph
requires:
  - phase: 33-multifile-class-facade-merging (33-01)
    provides: "kotlinxDatetimeProbe Gradle config, MultiFileEvidence.kt, the measured per-part member inventory and the chosen merge key (group MultiFileClassPart by facadeClassName) this plan's consumer probes exercise"
  - phase: 33-multifile-class-facade-merging (33-02)
    provides: "the synthetic-fixture RED-by-design convention (class KDoc roster, record-before-assert, compileAgainst never assertRoundTrips) this plan's real-library half mirrors"
provides:
  - "KotlinxDatetimeConsumerProofTest.kt -- MULTIFILE-02 / ROADMAP Phase 33 SC3+SC4's real-library regression bar against the REAL, unmodified org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0, RED by design on exactly methods 3/4/6"
  - "33-RESEARCH.md Open Question 2 RESOLVED by real measurement: DayOfWeek COLLIDES on 0.8.0 (same root cause as LocalDateTime; the same 33-04 fix covers it)"
  - "a green pre-fix seven-module engine baseline (178 classes / 1389 tests / 0 failures) for 33-05/33-06 to compare post-fix movement against"
  - "a MEASURED (not assumed) dependency-scoped gate-scope table for 33-06: kettle-metadata-frontend's real reverse-dependency set + all nine modules' scalaOracle counts"
affects: [33-04, 33-05, 33-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "KotlinxDatetimeConsumerProofTest mirrors RequestBodyConsumerProofTest/Http4kConsumerProofTest's real-library rung-3 idiom verbatim (compileAgainst, DerivedJarResult(extraRuntimeJars=...), ConsumerJarOracle.run, preExistingDefectMarkers-style standing markers) while reusing 33-02's synthetic-fixture RED-by-design class-KDoc convention"
    - "same-simple-name-different-return-type factory collisions (LocalDateTime/DayOfWeek/Month) all happen to toString() IDENTICALLY regardless of which real overload a caller's context selects -- removed the need to reason about Scala's return-type-only overload resolution when picking probe expressions"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-03-real-surface-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-03-derivation-health-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-03-localdatetime-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-03-dayofweek-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-03-localdate-control-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-03-broad-surface-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-03-kotlinx-datetime-red-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-03-prefix-baseline.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-03-gate-scope.txt
  modified: []

key-decisions:
  - "Method 3 (LocalDateTime) exercises the top-level LocalDateTime(...) factory itself on BOTH halves (7-int common overload + (Int,java.time.Month,...) jvm overload) rather than two differently-named members -- the exact collision 33-RESEARCH.md's Pitfall 1 and this plan's own interfaces block reproduced, and both overloads' toString() happen to be textually identical (\"2024-01-01T00:00\"), sidestepping any Scala overload-selection ambiguity in the assertion"
  - "Method 6's third SC4 type is TimeZone, deliberately chosen even though it measures as NON-colliding (33-01: TimeZoneKt's two parts declare disjoint members) -- included to prove the fix's facadeClassName-keyed grouping also correctly unifies a real-library DISJOINT-name split (the Utils-fixture shape), not only the synthetic MergeA/MergeB collision; Month and LocalTime (via atDate) carry the genuine collisions that drive the required RED"
  - "Kettle-derived companion objects are reached WITHOUT a .Companion selector (confirmed by a compile failure during authoring: kotlinx.datetime.TimeZone.Companion.of(...) failed with \"value Companion is not a member\"; fixed to kotlinx.datetime.TimeZone.of(...), matching RequestBodyConsumerProofTest's own documented okhttp3.RequestBody.create(...) precedent) -- kotlin.time.Instant (an UNDEVRIVED kotlin-stdlib class, called via plain bytecode-level Java interop, not Kettle derivation) correctly KEEPS its .Companion.fromEpochSeconds(...) form"

patterns-established:
  - "KotlinxDatetimeConsumerProofTest is the FIFTH RED-by-design regression-bar test in this project's history, and the first to combine a fresh, in-test open-question resolution (Method 4) with the established record-before-assert / standing-marker conventions"

requirements-completed: []  # MULTIFILE-01/02 ticked exclusively by 33-06 (this plan's own frontmatter constraint)

# Metrics
duration: ~110min
completed: 2026-09-10
---

# Phase 33 Plan 03: Real-Library Bar (SC3/SC4) + Pre-fix Baseline + Gate Scope Summary

**`KotlinxDatetimeConsumerProofTest` drives the REAL, unmodified `kotlinx-datetime-jvm:0.8.0` through the real production `DerivedJarAssembler`, reproducing the exact v1.3 `Toplevel definition X is defined in ... and also in ...` diagnostic end to end for the first time in this project, resolving Open Question 2 by measurement (DayOfWeek COLLIDES), and pairing it with a green seven-module pre-fix baseline plus a measured, kettle-metadata-frontend-specific dependency-scoped gate table for 33-06.**

## Performance

- **Duration:** ~110 min
- **Tasks:** 2/2 completed
- **Files modified:** 9 created (1 test class, 6 per-method evidence files auto-recorded by the test run, 1 combined RED evidence file, 1 pre-fix baseline evidence file, 1 gate-scope evidence file) -- 10 total counting the combined-RED file

## Accomplishments

- `KotlinxDatetimeConsumerProofTest.kt` -- six `@Test` methods against the real, unmodified
  `kotlinx-datetime-jvm:0.8.0`, driving the REAL production `DerivedJarAssembler`:
  - Method 1 (surface anti-vacuity) and Method 2 (derivation health) -- **PASSED**, GREEN before and after.
  - Method 3 (`LocalDateTime`) and Method 6 (SC4 broader spot-check: Month/LocalTime/TimeZone) -- **FAILED**,
    RED as required, reproducing the real dotc `Toplevel definition ... is defined in ... and also in ...`
    diagnostic against the real jar for the first time in this project (33-02 only reproduced it
    synthetically).
  - Method 5 (`LocalDate` Shape-B control) -- **PASSED**, GREEN, pinning that the fix must not touch it.
  - Method 4 (`DayOfWeek`) -- **FAILED**, resolving 33-RESEARCH.md Open Question 2 by real, fresh measurement
    (not reused from 33-01): `DayOfWeek` COLLIDES on 0.8.0, identically to `LocalDateTime`.
- A green pre-fix seven-module engine baseline (`kettle-model`/`mapper`/`metadata-frontend`/`tasty-emitter`/
  `consumer`/`consumer-support`/`compiler-plugin`, default leg, `--rerun-tasks`): BUILD SUCCESSFUL, 178 test
  classes, 1389 tests, 0 failures/errors/skipped, read from real JUnit XML (never console grep, per the
  documented `kettle-model`/`kettle-metadata-frontend` `testLogging` trap).
- A MEASURED dependency-scoped gate-scope table for 33-06: `kettle-metadata-frontend`'s real
  reverse-dependency set (`kettle-consumer` implementation, `kettle-tasty-emitter`/`kettle-compiler-plugin`/
  `kettle-testkit` testImplementation) plus all nine modules' `grep -c scalaOracle` counts, explicitly proving
  `kettle-gradle-plugin` is NOT a reverse-dep of `kettle-metadata-frontend` (unlike Phase 32's `kettle-model`
  case) and is therefore a legitimate skip candidate for 33-06.

## Task Commits

1. **Task 1: KotlinxDatetimeConsumerProofTest -- the real-library bar, RED by design, resolving Open Question 2** -- `d82b28d` (test)
2. **Task 2: Pre-fix engine baseline + the MEASURED dependency-scoped gate scope** -- `adf1dbb` (docs)

_No TDD flow used -- Task 1 is deliberately RED-by-design per this project's own convention (not the ordinary
TDD RED/GREEN/REFACTOR cycle: the fix that turns methods 3/4/6 GREEN is scoped to 33-04, a separate plan);
Task 2 is measurement-only, no code changes._

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` -- the new
  real-library regression-bar test class (six methods, detailed below).
- `.planning/phases/33-multifile-class-facade-merging/evidence/33-03-real-surface-scala-3.8.4.txt`,
  `33-03-derivation-health-scala-3.8.4.txt`, `33-03-localdatetime-scala-3.8.4.txt`,
  `33-03-dayofweek-scala-3.8.4.txt`, `33-03-localdate-control-scala-3.8.4.txt`,
  `33-03-broad-surface-scala-3.8.4.txt` -- the six per-method record-before-assert evidence files, written
  automatically by `MultiFileEvidence.record` during the test run.
- `.planning/phases/33-multifile-class-facade-merging/evidence/33-03-kotlinx-datetime-red-scala-3.8.4.txt` --
  the combined RED-run evidence document (command/exit code, all six verdicts, the verbatim `Toplevel
  definition` blocks, the OPEN QUESTION 2 VERDICT, the SC4 type list, both standing markers).
- `.planning/phases/33-multifile-class-facade-merging/evidence/33-03-prefix-baseline.txt` -- Task 2A's
  seven-module pre-fix baseline.
- `.planning/phases/33-multifile-class-facade-merging/evidence/33-03-gate-scope.txt` -- Task 2B's measured
  gate-scope table.

## Decisions Made

See `key-decisions` above. In brief: Method 3 reuses the SAME top-level `LocalDateTime(...)` factory name on
both halves (the exact Pitfall-1 collision) rather than two differently-named members, relying on the
convenient fact that both overloads' `toString()` values are textually identical; Method 6's third SC4 type
(`TimeZone`) is deliberately the ONE measured NON-colliding facade, included to prove the fix's grouping key
also unifies a disjoint-name real-library split, not only the synthetic collision; and a companion-access
authoring mistake (`TimeZone.Companion.of(...)`) was caught and fixed to match this project's own documented
"no `.Companion` selector for Kettle-derived companions" convention, while `kotlin.time.Instant` (an
undevrived kotlin-stdlib class) correctly kept its `.Companion` form.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `kotlinx.datetime.TimeZone.Companion.of(...)` is not how Kettle-derived companions are reached**
- **Found during:** Task 1, first test run of Method 6 (`kotlinx-datetime's broader public surface compiles and executes`)
- **Issue:** The consumer source called `kotlinx.datetime.TimeZone.Companion.of("UTC")`, which failed to
  compile with `value Companion is not a member of object kotlinx.datetime.TimeZone` -- Kettle-derived
  companion members are reached WITHOUT the `.Companion` selector (an already-documented convention,
  `RequestBodyConsumerProofTest`'s own `okhttp3.RequestBody.create(...)` precedent), which this plan's
  authoring initially missed for `TimeZone` specifically.
- **Fix:** Changed to `kotlinx.datetime.TimeZone.of("UTC")`. `kotlin.time.Instant.Companion.fromEpochSeconds(...)`
  was correctly LEFT AS-IS (verified via reflection against the real jar): `kotlin.time.Instant` is an
  undevrived `kotlin-stdlib` class, reached via plain bytecode-level Java interop (like `okio.ByteString`
  elsewhere in this project), where the real `.Companion` static field genuinely must be selected.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt`
- **Verification:** Re-ran the test; the ONLY remaining Method 6 compile errors after the fix were the two
  EXPECTED, genuine pre-fix collisions (`atDate`/`Month`) plus their one cascading "not a member" error (a
  direct consequence of the `atDate` import itself failing) -- no other unexplained error remained.
- **Committed in:** `d82b28d` (Task 1 commit -- the file was never committed in its broken state)

---

**Total deviations:** 1 auto-fixed (1 bug -- Rule 1).
**Impact on plan:** Caught and fixed before the task's commit; never reached git history in a broken state.
No scope creep -- the fix is strictly internal to this plan's own new file.

## Issues Encountered

None beyond the one deviation above (a self-contained authoring mistake within this plan's own new file, not
a pre-existing issue).

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

33-04 (THE FIX) now has BOTH halves of its falsifiable regression bar committed: the synthetic
`MultiFileFacadeFixtureTest` (33-02, methods 2/3 RED) and the real-library `KotlinxDatetimeConsumerProofTest`
(this plan, methods 3/4/6 RED) must ALL flip to GREEN, with Open Question 2 already resolved (DayOfWeek
collides, same fix covers it) so 33-04 does not need to re-investigate it. 33-05 has a green, real-JUnit-XML
pre-fix baseline (178 classes / 1389 tests / 0 failures across seven modules) to diff post-fix movement
against. 33-06 has a MEASURED, `kettle-metadata-frontend`-specific dependency-scoped gate table -- explicitly
DIFFERENT from Phase 32's `kettle-model`-rooted table -- naming exactly which modules are in scope
(`kettle-metadata-frontend`, `kettle-consumer`, `kettle-tasty-emitter`, `kettle-compiler-plugin`,
`kettle-testkit`) and which four are proposed for skip (`kettle-model`, `kettle-mapper`,
`kettle-consumer-support`, `kettle-gradle-plugin`), pending 33-06's own frozen-boundary byte-unchanged
re-verification.

---

## Verbatim record (per this plan's `<output>` spec)

### The six per-method verdicts (real run, Scala 3.8.4, `6 tests completed, 3 failed`)

1. `the real jar still has the measured multifile facade-and-part shape` -- **PASSED** (anti-vacuity, GREEN before and after)
2. `the real jar derives and emits kotlinx datetime tasty entries` -- **PASSED** (derivation health, GREEN before and after)
3. `LocalDateTime compiles and executes, exercising both merged halves` -- **FAILED** (RED until 33-04)
4. `DayOfWeek -- measured collision status on 0-8-0, then compiles and executes` -- **FAILED** (RED, measured: COLLIDES)
5. `LocalDate is not broken today and is not broken by the fix` -- **PASSED** (Shape-B control, GREEN before and after)
6. `kotlinx-datetime's broader public surface compiles and executes` -- **FAILED** (RED until 33-04, SC4 broader spot-check)

Matches the class KDoc's own prediction exactly: "EXPECTED STATE UNTIL 33-04 LANDS: methods 3, 4 and 6 are RED
(or, for method 4, RED-or-GREEN as measured -- see Open Question 2); methods 1, 2 and 5 are GREEN." No
STOP-AND-REPORT condition was triggered.

### The real dotc `Toplevel definition LocalDateTime` block (Method 3, quoted verbatim)

```
-- Error: .../LocalDateTimeConsumer.scala:5:34
5 |    val common = kotlinx.datetime.LocalDateTime(2024, 1, 1, 0, 0, 0, 0)
  |                                  ^
  |Toplevel definition LocalDateTime is defined in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeJvm$package.tasty)
  |and also in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTime$package.tasty)
  |One of these files should be removed from the classpath.
-- Error: .../LocalDateTimeConsumer.scala:6:31
6 |    val jvm = kotlinx.datetime.LocalDateTime(2024, java.time.Month.JANUARY, 1, 0, 0, 0, 0)
  |                               ^
  |Toplevel definition LocalDateTime is defined in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeJvm$package.tasty)
  |and also in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTime$package.tasty)
  |One of these files should be removed from the classpath.
2 errors found
```

### Members used per part, and where each came from (Methods 3/4/5)

- **Method 3 (`LocalDateTime`)**: common part `LocalDateTimeKt__LocalDateTimeKt`'s `LocalDateTime(Int,Int,Int,Int,Int,Int,Int)`
  overload, and JVM part `LocalDateTimeKt__LocalDateTimeJvmKt`'s `LocalDateTime(Int,java.time.Month,Int,Int,Int,Int,Int)`
  overload -- both taken from `33-GROUND-TRUTH.md` § "Per-part member inventory", re-confirmed by a fresh
  `javap`/reflection measurement this plan performed against the real jar.
- **Method 4 (`DayOfWeek`)**: both parts (`DayOfWeekKt__DayOfWeekJvmKt`, `DayOfWeekKt__DayOfWeekKt`) declare a
  function literally named `DayOfWeek` -- confirmed by this plan's OWN fresh ASM/`@Metadata` measurement
  (Method 4's own "RECORD FIRST" step), not reused from 33-01.
- **Method 5 (`LocalDate` control)**: `LocalDateKt`'s (common, `k=2` `FileFacade`) `LocalDate(Int,Int,Int)`, and
  `LocalDateJvmKt`'s (jvm, `k=2` `FileFacade`) `LocalDate(Int,java.time.Month,Int)` -- both re-measured via
  `javap` against the real jar during this plan's authoring.

### `OPEN QUESTION 2 VERDICT` (DayOfWeek, quoted verbatim)

> **COLLIDES on member DayOfWeek (same root cause as LocalDateTime; the same fix covers it).**

Fresh measurement: `DayOfWeekKt` is `k=4` with exactly two parts; both declare a function named `DayOfWeek`;
real scalac 3.8.4 reproduces the literal `Toplevel definition DayOfWeek is defined in ... and also in ...`
diagnostic against the real 0.8.0 jar, naming `kotlinx/datetime/DayOfWeek$package.tasty` and
`kotlinx/datetime/DayOfWeekJvm$package.tasty`.

### The SC4 (Method 6) type list actually chosen, and why

- **Month** (`MonthKt`, k=4, 2 parts) -- COLLIDES on `Month` (same factory-collision shape as `DayOfWeek`).
- **LocalTime** (`LocalTimeKt`, k=4, 2 parts) -- COLLIDES on `atDate` (the ONLY colliding simple name its two
  parts share, per 33-01's raw-metadata measurement).
- **TimeZone** (`TimeZoneKt`, k=4, 2 parts) -- measured to have NO colliding simple name; deliberately chosen
  to prove the fix's `facadeClassName`-keyed grouping also correctly unifies a real-library DISJOINT-name
  split (the Phase-20 `Utils`-fixture shape), not only a genuine collision. Its own `offsetIn`/`offsetAt`
  calls compile and resolve fine on their own; the overall Method 6 run is RED purely because of Month's and
  LocalTime's genuine collisions living in the SAME compilation unit.

Per-type measured PRESENT/ABSENT this run: Month PRESENT, LocalTime (`atDate`) PRESENT, TimeZone ABSENT --
exactly as predicted by 33-01's raw-metadata collision measurement.

### Both PRE-EXISTING PRESENT/ABSENT marker results (every method, this run)

```
MARKER: scala.MatchError: 162 (APPLIEDtpt, A1 generics family, Phases 30-32) -> ABSENT -- PRE-EXISTING, OUT OF PHASE-33 SCOPE, routed to v1.5
MARKER: ENCLOSING_CLASS_TYPE_PARAM_BOUND (fun <R : EnclosingClassTypeParam>, Phase 31) -> ABSENT -- PRE-EXISTING, OUT OF PHASE-33 SCOPE, routed to v1.5
```

Neither pre-existing, out-of-scope defect appeared anywhere in this run -- every RED result is attributable
exclusively to the MULTIFILE-01/02 collision this phase owns.

### Pre-fix baseline counts (Task 2A)

```
$ ./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test \
    :kettle-consumer:test :kettle-consumer-support:test :kettle-compiler-plugin:test --rerun-tasks
BUILD SUCCESSFUL in 8m 59s
```

| module                   | test classes | tests | failures | errors | skipped |
|--------------------------|---------------|-------|----------|--------|---------|
| kettle-model             | 7             | 135   | 0        | 0      | 0       |
| kettle-mapper            | 19            | 233   | 0        | 0      | 0       |
| kettle-metadata-frontend | 14            | 81    | 0        | 0      | 0       |
| kettle-tasty-emitter     | 53            | 437   | 0        | 0      | 0       |
| kettle-consumer          | 6             | 33    | 0        | 0      | 0       |
| kettle-consumer-support  | 2             | 19    | 0        | 0      | 0       |
| kettle-compiler-plugin   | 77            | 451   | 0        | 0      | 0       |
| **TOTAL**                | **178**       | **1389** | **0** | **0**  | **0**   |

Counts read from the real JUnit XML under each module's `build/test-results/test/*.xml` (never console grep,
per the documented `kettle-model`/`kettle-metadata-frontend` `testLogging` trap, STATE.md § Blockers/Concerns).
`kettle-testkit` deliberately EXCLUDED (intentionally RED since 33-02/33-03).

### Measured gate-scope table, with its skip list (Task 2B)

Raw `grep -c scalaOracle`, all nine modules:

```
kettle-model              : 0   -- DEFAULT LEG ONLY
kettle-mapper             : 0   -- DEFAULT LEG ONLY
kettle-metadata-frontend  : 0   -- DEFAULT LEG ONLY
kettle-tasty-emitter      : 7   -- BOTH LEGS
kettle-compiler-plugin    : 7   -- BOTH LEGS
kettle-consumer           : 0   -- DEFAULT LEG ONLY
kettle-consumer-support   : 0   -- DEFAULT LEG ONLY
kettle-testkit            : 7   -- BOTH LEGS
kettle-gradle-plugin      : 7   -- BOTH LEGS
```

Measured reverse-dependency set of `:kettle-metadata-frontend` (`grep -rn 'project(":kettle-metadata-frontend")'
--include=build.gradle.kts .`): `kettle-tasty-emitter` (testImplementation), `kettle-consumer`
(implementation), `kettle-testkit` (testImplementation), `kettle-compiler-plugin` (testImplementation).
`kettle-gradle-plugin` and `kettle-mapper` were explicitly checked and confirmed to have NO path to
`kettle-metadata-frontend` (unlike Phase 32's `kettle-model`-rooted case, where `kettle-gradle-plugin` WAS in
scope).

Proposed table:

| module                   | in scope? | once or both legs? |
|--------------------------|-----------|---------------------|
| kettle-model             | NO        | (skipped)           |
| kettle-mapper            | NO        | (skipped)           |
| kettle-metadata-frontend | YES       | ONCE (default leg)  |
| kettle-tasty-emitter     | YES       | BOTH LEGS           |
| kettle-compiler-plugin   | YES       | BOTH LEGS           |
| kettle-consumer          | YES       | ONCE (default leg)  |
| kettle-consumer-support  | NO        | (skipped)           |
| kettle-testkit           | YES       | BOTH LEGS           |
| kettle-gradle-plugin     | NO        | (skipped)           |

**Proposed skip list**: `kettle-model`, `kettle-mapper`, `kettle-consumer-support`, `kettle-gradle-plugin` --
none has any `project(":...")` edge reaching `kettle-metadata-frontend`, and none has its `src/main` touched
by Phase 33 (33-04 is scoped exclusively to `kettle-metadata-frontend/src/main`). 33-06 must re-verify the
byte-unchanged half of this justification against its own frozen-boundary proof before honouring the skip.

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-03-real-surface-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-03-derivation-health-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-03-localdatetime-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-03-dayofweek-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-03-localdate-control-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-03-broad-surface-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-03-kotlinx-datetime-red-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-03-prefix-baseline.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-03-gate-scope.txt
- FOUND: commit d82b28d (git log --oneline --all)
- FOUND: commit adf1dbb (git log --oneline --all)

---
*Phase: 33-multifile-class-facade-merging*
*Completed: 2026-09-10*
