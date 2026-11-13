---
phase: 101-kotlin-logging-scalac-compiler-crash-research-fix-disclosure
plan: 03
subsystem: testing
tags: [scala3, tasty, dotc, scalac, kotlin-logging, kettle-testkit, real-library-proof]

# Dependency graph
requires:
  - phase: 101-kotlin-logging-scalac-compiler-crash-research-fix-disclosure (101-02)
    provides: both LOGCRASH-01 fix locations (Scala3TreePickler.kt's moduleClass setter pairing + RuntimeBackingSpec.kt's NameTransformer-encoded setter forwarder), proven correct on a from-scratch fixture
provides:
  - SC3 closed -- the real, unmodified kotlin-logging-jvm:8.0.4 jar's own KotlinLoggingConfiguration.loggerFactory assignment compiles under -Werror and executes correctly on a real JVM against both fix locations together
  - Zero remaining scalac-crash tripwire (assertThrows/InvocationTargetException/AssertionError) anywhere in KotlinLoggingRealLibraryConsumerProofTest.kt
affects: [101-04-close-gate-disclosure]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A real published library's own var-property default value can itself already be the exact object a flipped RED-to-GREEN test would otherwise compare a post-assignment value against -- when that happens, assert identity against a DISTINCT custom implementation of the same interface instead of relying on the library's own singleton, to keep the before/after distinction genuine."
    - "A Kotlin-derived interface's first real touch on a classpath that carries none of its optional backend providers (SLF4J/Logback/JUL) must have its no-backend-detection system property set BEFORE that first touch, not merely before the specific call that would otherwise misbehave -- the provider mis-detection happens at <clinit>, not at the logging call site."

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt

key-decisions:
  - "Measured the real default io.github.oshai.kotlinlogging.KotlinLoggingConfiguration.loggerFactory bytecode (javap -p -c on the real jar's <clinit>) before finalizing the assertion shape, confirming default detection falls through detectLogger() to Slf4jLoggerFactory.INSTANCE unless steered -- and that steering it (required anyway, to avoid a NoClassDefFoundError on this slf4j-free classpath) makes the default identical to DirectLoggerFactory.INSTANCE. Assigned a distinct custom KLoggerFactory implementation instead of DirectLoggerFactory so `before eq after` stays a genuine, non-degenerate assertion."
  - "Discovered during execution (not part of this plan's own scope) that an unrelated, already-committed same-day refactor (commit eefda0fa, 'remove consumer test methods now covered by folder fixtures') had already removed this file's NamedProbe and LambdaProbe @Test methods, migrating them to separate ConsumerFixture folders. The plan's own acceptance criteria and must_haves text assumed a 4-test file with those two methods still present; the real file has 2 tests (the main smoke test and the flipped setter test). This plan's actual objective (flip SetterGapProbe) is unaffected -- the scope guard's instruction to leave NamedProbe/LambdaProbe untouched is trivially satisfied since they are no longer in this file at all. Acceptance criteria below are reported against the real, current file shape."

requirements-completed: []

# Metrics
duration: 18min
completed: 2026-10-23
---

# Phase 101 Plan 03: Flip SetterGapProbe to a Real Value-Asserted Round Trip Summary

**`SetterGapProbe` renamed to a real compile-and-execute assertion against the unmodified `kotlin-logging-jvm:8.0.4` jar, measuring `"false|true"` on a real JVM for the before/after `KotlinLoggingConfiguration.loggerFactory` identity check, closing SC3 with zero remaining scalac-crash tripwire in the file.**

## Performance

- **Duration:** 18 min
- **Started:** 2026-10-23T16:07:00Z (approx.)
- **Completed:** 2026-10-23T16:25:39Z
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments
- Re-read `KotlinLoggingRealLibraryConsumerProofTest.kt` fresh and discovered the file's real current shape (2 `@Test` methods, not the plan's assumed 4) -- NamedProbe/LambdaProbe had already been migrated out of this file by an unrelated, already-committed same-day refactor (`eefda0fa`). Proceeded with the plan's actual objective (the `SetterGapProbe` flip) unaffected by that drift.
- Measured the real `KotlinLoggingConfiguration` class's `<clinit>` bytecode via `javap -p -c` on the real `kotlin-logging-jvm-8.0.4.jar` extracted from the Gradle cache, confirming: (1) the default `loggerFactory` is computed once, at first class touch, by `detectLogger()`; (2) with no `kotlin-logging-to-{jul,logback,direct}` system property set and no SLF4J/Logback/JUL provider on this probe's classpath (only `kotlin-logging-jvm` + `kotlin-stdlib`, confirmed from `build.gradle.kts`'s `kotlinLoggingProbe` configuration), the un-steered default path crashes with `NoClassDefFoundError` resolving `Slf4jLoggerFactory`; (3) steering via `kotlin-logging-to-direct=true` BEFORE the first touch makes the real default already `DirectLoggerFactory.INSTANCE`.
- Rewrote the test: renamed from `` `SetterGapProbe -- ...is a pinned, disclosed gap` `` to `` `setting KotlinLoggingConfiguration's derived var property from Scala compiles and executes correctly, reading back the real assigned value` ``. The new Scala probe sets the steering property first, reads `before`, assigns a NEW Scala-defined `CustomLoggerFactory` object (implementing the real derived `KLoggerFactory` interface, delegating its single abstract `logger(String)` method to `DirectLoggerFactory.logger(name)`) rather than `DirectLoggerFactory` itself, reads `after`, and returns `(before eq after)+"|"+(after eq CustomLoggerFactory)`.
- Removed the now-fully-unused `assertThrows` import (the main smoke test never used it) and the inline fully-qualified `java.lang.reflect.InvocationTargetException` reference; re-added the `DerivedJarResult` import (needed by the new test's `ConsumerJarOracle.run` call, previously removed when NamedProbe/LambdaProbe -- the only other callers -- were migrated out).
- Ran the whole class fresh after `rm -rf ~/.kettle/consumer-cache`: 2/2 tests passed, measured `KOTLIN-LOGGING-E2E-SETTER: false|true` on a real JVM.

## Task Commits

Each task was committed atomically:

1. **Task 1: Flip SetterGapProbe to a real value-asserted round trip (SC3)** - `508dda54` (fix)

**Plan metadata:** this SUMMARY's own commit (pending, see below)

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt` - `SetterGapProbe` renamed and rewritten into a real compile-and-execute value assertion; `assertThrows` import removed, `DerivedJarResult` import re-added; class-level KDoc paragraph for this test updated to describe the fixed mechanism instead of the disclosed gap

## Decisions Made
- Measured the real default `loggerFactory` value/identity directly (via `javap` on the real jar's bytecode, plus re-reading `kotlinLoggingProbe`'s Gradle dependency list) before finalizing the assertion, per the plan's own explicit instruction not to assume the snippet's exact before/after shape.
- Used a distinct custom `KLoggerFactory` implementation (delegating to `DirectLoggerFactory.logger(...)`) rather than relying on `DirectLoggerFactory`'s own singleton identity, since the real steered default IS already a `DirectLoggerFactory` -- confirmed empirically, not assumed, exactly as the plan's own `<interfaces>` section anticipated as a possibility.
- Reported this plan's acceptance criteria against the file's real, current 2-test shape (see Deviations) rather than silently reinterpreting the plan's stale 4-test/3-`ConsumerJarOracle.run(`-call assumption.

## Deviations from Plan

### Auto-fixed Issues
None -- no bugs, missing functionality, or blocking issues required a Rule 1/2/3 fix. The only departure from the plan's own text was pre-existing drift in the plan's assumptions (see below), not something introduced or fixed during this task.

### Plan-assumption drift (not a Rule 1-4 deviation; reported for traceability)
The plan's `<interfaces>` and `<acceptance_criteria>` sections assumed `KotlinLoggingRealLibraryConsumerProofTest.kt` still contained `NamedProbe` and `LambdaProbe` as two of "the other 3" `@Test` methods alongside the main smoke test, for a 4-test file total. An unrelated, already-committed same-day commit (`eefda0fa`, "remove consumer test methods now covered by folder fixtures") had migrated both methods out of this file into separate `ConsumerFixture` folders before this plan began executing -- confirmed via `git log`/`git show` on that commit, which explicitly diffs their removal from this exact file. This plan never touched, and did not need to touch, those methods; the scope guard's instruction to leave them "byte-for-byte unchanged" is satisfied vacuously since they are not present. The real, measured acceptance-criteria results:
- JUnit XML: **2 tests, 0 failures** (not the plan's assumed 4; the 2 that exist are both green).
- `grep -cF "ConsumerJarOracle.run("` returns **1** (not the plan's assumed 3; the sole remaining call site is this newly-flipped test's own).
- `grep -cF "InvocationTargetException"` returns 0; `grep -cF "assertThrows"` returns 0 -- both exactly as the plan required.
- `git diff --stat` against the pre-plan HEAD lists exactly this one file, as required.

---
**Total deviations:** 0 auto-fixed; 1 pre-existing plan-assumption drift reported for traceability (not a Rule 1-4 fix, since nothing needed fixing -- the plan's own stated objective was already fully achievable and was achieved).

## Issues Encountered
None beyond the plan-assumption drift documented above.

## Measured Before/After Shape

Real `KotlinLoggingConfiguration` `<clinit>` bytecode (`javap -p -c`, extracted from the real `kotlin-logging-jvm-8.0.4.jar`):
```
static {};
   ...
   10: getstatic     #87   // Field INSTANCE
   13: invokespecial #89   // Method detectLogger:()Lio/github/oshai/kotlinlogging/KLoggerFactory;
   16: putstatic     #17   // Field loggerFactory
```
`detectLogger()` checks `kotlin-logging-to-jul` / `kotlin-logging-to-logback` / `kotlin-logging-to-direct` system properties in order, falling back to `Slf4jLoggerFactory.INSTANCE` if none are set -- and this probe's classpath (`kotlin-logging-jvm` + `kotlin-stdlib` only, per `kettle-testkit/build.gradle.kts`'s `kotlinLoggingProbe` configuration) carries no real SLF4J provider, so the un-steered path crashes with `NoClassDefFoundError`.

Final probe (Scala, compiled against the derived jar under `-Werror`, executed on a real JVM):
```scala
object CustomLoggerFactory extends KLoggerFactory:
  override def logger(name: String): KLogger = DirectLoggerFactory.logger(name)

object SetterProbe:
  def run: String =
    System.setProperty("kotlin-logging-to-direct", "true")
    val before = KotlinLoggingConfiguration.loggerFactory
    KotlinLoggingConfiguration.loggerFactory = CustomLoggerFactory
    val after = KotlinLoggingConfiguration.loggerFactory
    (before eq after).toString + "|" + (after eq CustomLoggerFactory).toString
```

**Measured real JVM result:** `KOTLIN-LOGGING-E2E-SETTER: false|true` -- `before != after` (the assignment genuinely changed the singleton's own field) and `after` is reference-identical to the real `CustomLoggerFactory` object assigned.

## Final Test Run (fresh, cache-cleared)

`rm -rf ~/.kettle/consumer-cache` then `./gradlew :kettle-testkit:test --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun`:
```
KotlinLoggingRealLibraryConsumerProofTest > setting KotlinLoggingConfiguration's derived var property from Scala compiles and executes correctly, reading back the real assigned value(Path) PASSED
KotlinLoggingRealLibraryConsumerProofTest > the real jar derives and none of the logger-factory smoke call sites is skipped or refused(Path) PASSED

BUILD SUCCESSFUL
```
JUnit XML (`TEST-dev.kettle.testkit.consumer.KotlinLoggingRealLibraryConsumerProofTest.xml`): `tests="2" skipped="0" failures="0" errors="0"`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- SC3 is closed: the real, unmodified `kotlin-logging-jvm:8.0.4` jar's `KotlinLoggingConfiguration.loggerFactory` assignment compiles and executes correctly end-to-end, with zero remaining compiler-crash tripwire anywhere in this file.
- 101-04 (close-gate disclosure) can now reference this real-library proof as closing LOGCRASH-01's last open success criterion, alongside 101-02's from-scratch fixture proof.
- No blockers. The only pre-existing, unrelated uncommitted noise in the working tree (`gradle.properties`, several `kettle-coroutines-runtime`/`kettle-tasty-emitter` test files, `docs/FEATURE_PARITY.md`) was left untouched, confirmed via `git status --short` before and after this plan's single commit -- only the one target file was staged and committed.

## Self-Check: PASSED

The modified file was confirmed present on disk with the described changes (edited directly via the Edit tool in this session). Commit `508dda54` was confirmed present via `git log --oneline -1`. The 2/2 JUnit pass count and the measured `false|true` runtime value were re-confirmed directly from the fresh JUnit XML (`TEST-dev.kettle.testkit.consumer.KotlinLoggingRealLibraryConsumerProofTest.xml`) immediately before writing this summary, not assumed from console output alone.

---
*Phase: 101-kotlin-logging-scalac-compiler-crash-research-fix-disclosure*
*Completed: 2026-10-23*
