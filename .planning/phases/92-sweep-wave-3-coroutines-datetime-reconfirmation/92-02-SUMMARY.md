---
phase: 92-sweep-wave-3-coroutines-datetime-reconfirmation
plan: 02
subsystem: testing
tags: [kotlinx-datetime, kotlin.time, scala3-interop, consumer-proof, javap, scalac-mangling]

# Dependency graph
requires:
  - phase: 89-foundation-candidate-lock-harness
    provides: the locked kotlinxDatetimeProbe (pre-existing, unchanged since Phase 89) and the 89-ACCEPTANCE-TEMPLATE.md per-library floor/taxonomy/verdict rules
provides:
  - a real, value-asserted measurement of kotlinx-datetime's drifted Instant/Clock surface (kotlinx.datetime.Instant/Clock are @Deprecated typealias-only shims; real signatures operate on kotlin.time.Instant/Clock)
  - a precisely measured, honestly-disclosed answer to Open Question 1 (mangled Instant.plus/minus unreachable from Scala 3 via backtick selection, due to scalac's own hyphen-to-$minus codegen re-encoding)
  - a third confirmed-absent check of the ConsumerJarOracle.kotlinStdlibJar mis-resolution risk (did not recur here)
  - divergence (a) closed (exposed-core's classpath-only kotlinx-datetime sibling needs no reconciliation)
affects: [92-03 (closing: carries this plan's FULL PASS verdict and the mangled-method Known gap into docs/FEATURE_PARITY.md, REQUIREMENTS.md, ROADMAP.md, STATE.md)]

# Tech tracking
tech-stack:
  added: []
  patterns: ["kotlin.time.Clock.System must be selected as Clock.System.INSTANCE from Scala (a Java static nested class, not a true Scala-module-shaped companion)", "backtick-quoted hyphenated Kotlin ABI member names type-check in Scala 3 but scalac's own codegen re-mangles the hyphen to $minus at the call site, producing a real-JVM NoSuchMethodError despite a clean -Werror compile"]

key-files:
  created:
    - .planning/phases/92-sweep-wave-3-coroutines-datetime-reconfirmation/92-EVIDENCE-kotlinx-datetime.md
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt

key-decisions:
  - "Used kotlin.time.Clock.System.INSTANCE.now() (not Clock.System.now()) after a first compile attempt measured that Clock.System alone selects the Java static nested class's TYPE, not its singleton value"
  - "Used the top-level Long.toDuration(DurationUnit) extension for the Duration construction path, not Duration.Companion's named factories (.seconds(Long) etc.), after javap -p measured those Companion factories as private in this kotlin-stdlib build -- correcting research's own anticipated path"
  - "Verdict recorded as FULL PASS: Method 9 (the mangled-method reachability probe) is designed to pass regardless of outcome and does pass against its measured NoSuchMethodError outcome; only Method 8 (the basic Clock/Instant construction) failing would have forced PARTIAL, and it passed cleanly"

requirements-completed: []  # COMMUNITY-12 spans this plan + 92-03's closing tick; this interim plan leaves it Pending per project convention

# Metrics
duration: 28min
completed: 2026-10-20
---

# Phase 92 Plan 02: kotlinx-datetime Instant/Clock Re-confirmation Summary

**Measured that `kotlinx.datetime.Instant`/`Clock` are now dead typealias shims over real `kotlin.time.Instant`/`Clock`, added a value-asserted construction round trip for the new surface, and pinned the exact reason the mangled `Instant.plus`/`minus` members are unreachable from Scala 3 (scalac's own backtick-hyphen-to-`$minus` codegen re-encoding, not a Kettle derivation gap) -- verdict FULL PASS.**

## Performance

- **Duration:** ~28 min
- **Started:** 2026-10-20T09:30:00+02:00 (approx.)
- **Completed:** 2026-10-20T09:58:13+02:00
- **Tasks:** 2 completed
- **Files modified:** 2 (1 test file extended, 1 new evidence file)

## Accomplishments
- Re-measured `kotlin.time.Instant`/`Clock`/`Duration`'s real shape directly via `javap -p` against the real cached `kotlin-stdlib-2.4.20.jar`, re-confirming the drift and correcting one research assumption (`Duration.Companion`'s named factories are private; the real public path is `Long.toDuration(DurationUnit)`).
- Added two new `@Test` methods to the existing `KotlinxDatetimeConsumerProofTest.kt` (Methods 8 and 9, after the existing 7), both real derive -> real `-Werror` scalac compile -> real JVM execution, extending the file per `89-ACCEPTANCE-TEMPLATE.md` §7's locked instruction rather than creating a parallel file.
- Resolved Open Question 1 honestly and precisely: the mangled `Instant.plus-LRDsOJo`/`minus-LRDsOJo` members compile clean via backtick-quoted selection but throw `NoSuchMethodError` at real JVM link time, because scalac's own bytecode backend re-encodes the backtick-quoted hyphen to `$minus` at codegen time -- a different JVM method name than the one its typer matched. Confirmed first via a standalone `scalac`/`java` probe outside Kettle entirely, then reproduced byte-for-byte through the real derived-jar pipeline.
- Confirmed the recurring `ConsumerJarOracle.kotlinStdlibJar` mis-resolution bug (two prior occurrences this milestone) did NOT recur on this call site.
- All 9 methods in the file (7 unmodified + 2 new) pass; zero edits to any pre-existing method body (`git diff` shows additions only).

## Task Commits

Each task was committed atomically:

1. **Task 1: Re-measure kotlin.time.Instant/Clock's real shape, add the two new test methods** - `accee2b4` (test)
2. **Task 2: Write 92-EVIDENCE-kotlinx-datetime.md** - `32a74266` (docs)

_No separate plan-metadata commit -- this executor prompt forbids touching STATE.md/ROADMAP.md/REQUIREMENTS.md/docs/, which plan 92-03 owns exclusively._

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` - added Method 8 (`Clock.System.INSTANCE.now()`/`Instant.Companion.fromEpochSeconds` construction, value-asserted) and Method 9 (mangled `plus-LRDsOJo`/`minus-LRDsOJo` reachability, designed to pass under any of three measured outcomes)
- `.planning/phases/92-sweep-wave-3-coroutines-datetime-reconfirmation/92-EVIDENCE-kotlinx-datetime.md` - new evidence file: javap re-measurement, the two new methods' full derivation reports and execution outcomes, Open Question 1's precise resolution, the `ConsumerJarOracle.kotlinStdlibJar` non-recurrence, divergence (a)'s closure, and the `KOTLINX-DATETIME-VERDICT: FULL PASS` line

## Decisions Made
- `Clock.System.INSTANCE.now()` over `Clock.System.now()` -- measured by a real compile failure (`value now is not a member of object kotlin.time.Clock.System`) that `kotlin.time.Clock.System` is a Java static nested class from Scala's point of view, requiring the explicit `INSTANCE` static-field accessor, not a true Scala-module-shaped companion.
- `Long.toDuration(DurationUnit)` over `Duration.Companion.seconds(Long)` -- `javap -p` measured the Companion's named factories as `private` in this stdlib build, correcting what research's own Open Question 1 anticipated.
- Verdict FULL PASS, not PARTIAL -- per the plan's own locked rule, Method 9's "unreachable" finding does not by itself force PARTIAL since it is designed to pass regardless of outcome; only Method 8 failing would have forced PARTIAL, and it passed with both its live-invariant and deterministic-exact-value halves green.

## Deviations from Plan

None beyond the two measured corrections already described above as "Decisions Made" (both were required to make the plan's own Step 1/Step 2 instructions concrete against the real jar, not unplanned scope additions): the plan's own example call shapes (`Clock.System.now()`, `Duration.Companion.seconds(5L)`) were explicitly illustrative ("e.g.") and instructed re-measurement before hardcoding, which is exactly what happened. No engine-gap fix was made anywhere under `*/src/main/*` (confirmed: `git diff --stat accee2b4~1..32a74266 -- '*/src/main/*'` is empty), per the binding scope override.

## Issues Encountered
- First compile attempt for Method 8 failed with `value now is not a member of object kotlin.time.Clock.System` -- resolved by measurement (see Decisions Made), not by guessing.
- Two concurrent `./gradlew` invocations were briefly running against the same worktree during Task 1 verification (an operator error on my part, not a plan defect) -- the stray earlier process was killed before it could race with the tracked run; the final test run that produced the committed evidence was the single, clean one.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `KOTLINX-DATETIME-VERDICT: FULL PASS` is ready for plan 92-03 to carry into `docs/FEATURE_PARITY.md`'s Known gaps (the mangled-method Scala-interop limitation) and into `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`'s COMMUNITY-12 tick.
- No blockers. This plan's files (`KotlinxDatetimeConsumerProofTest.kt`, `92-EVIDENCE-kotlinx-datetime.md`) are fully disjoint from 92-01's (`gradle/libs.versions.toml`, `92-EVIDENCE-kotlinx-coroutines-core.md`), so 92-03's cross-library collision check and closing bookkeeping can proceed once both are merged.

## Self-Check: PASSED

- Commit `accee2b4` found in `git log`.
- Commit `32a74266` found in `git log`.
- File `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` exists, contains 9 `@Test` methods.
- File `.planning/phases/92-sweep-wave-3-coroutines-datetime-reconfirmation/92-EVIDENCE-kotlinx-datetime.md` exists, contains exactly one `^KOTLINX-DATETIME-VERDICT: ` line reading `FULL PASS`.
- `./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*" --rerun --console=plain` reported `BUILD SUCCESSFUL`, 9/9 tests `PASSED`.

---
*Phase: 92-sweep-wave-3-coroutines-datetime-reconfirmation*
*Completed: 2026-10-20*
