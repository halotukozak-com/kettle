---
phase: 100-koin-core-static-only-object-runtime-backing-forwarder
plan: 04
subsystem: testing
tags: [koin-core, scala-interop, runtime-backing, static-only-object, consumer-proof]

# Dependency graph
requires:
  - phase: 100-02
    provides: "widened upstream hasDispatchableTwin fact-collection recognizing static-only object members"
  - phase: 100-03
    provides: "VALUE_CLASS_MEMBER_BRIDGE mapper refusal gate scoped to ownerIsValueClass, no longer wrongly refusing non-value-class static-only members"
provides:
  - "KoinJavaComponent.get/.getOrNull/.inject/.injectOrNull/.getKoin proven reachable and correctly callable from a real Scala 3 consumer against the real published koin-core-jvm:4.2.2 jar, real JVM execution"
  - "the main smoke test's koinJavaComponentSkips assertion flipped from a gap-pinning tripwire (> 0) to a real fixed-state assertion (== 0)"
  - "zero remaining NoSuchMethodError/InvocationTargetException gap-pinning assertion anywhere in KoinCoreRealLibraryConsumerProofTest.kt"
affects: [100-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Static-only object member proof pattern: start a real Koin context via GlobalContext.startKoin/KoinGlueKt.buildGreeterModule(), call all 5 KoinJavaComponent members, join results with '|', assert the full pipe-joined string in one shot"

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt

key-decisions:
  - "Renamed the dedicated gap test from 'UNEXPECTED GAP -- ...throws NoSuchMethodError' to 'KoinJavaComponent -- get, getOrNull, inject, injectOrNull and getKoin are all reachable and correctly callable', replacing the runCatching/InvocationTargetException/NoSuchMethodError body with a real -Werror compile + JVM execution value assertion"
  - "inject/injectOrNull return kotlin.Lazy<T>; .getValue().asInstanceOf[Greeter] worked unchanged as planned -- no fallback needed"
  - "Measured real value exactly as predicted: 'hello from koin|hello from koin|hello from koin|hello from koin|true'"
  - "Removed the now-unused java.lang.reflect.InvocationTargetException import (0 remaining references after the flip)"
  - "Flipped assertTrue(koinJavaComponentSkips > 0, ...) to assertEquals(0, koinJavaComponentSkips, ...) in the main smoke test, confirmed measured 0 on a fresh cache-cleared derivation"
  - "Updated the class-level KDoc's KoinJavaComponent paragraph to describe the fixed INVOKESTATIC-shaped-forwarder mechanism instead of the former gap"
  - "Left the seven-reified-refusals assertion block (assertEquals(7, confirmedRefusals.size, ...)) and DefaultProbe/QualifierProbe/OmitDefaultProbe untouched, confirmed via git diff --stat listing exactly one file across both commits"

patterns-established:
  - "Pipe-joined multi-call single-string value assertion for proving several related static members callable in one real JVM invocation, rather than one test per member"

requirements-completed: []

# Metrics
duration: 25min
completed: 2026-10-23
---

# Phase 100 Plan 04: KoinJavaComponent Gap Test Flip Summary

**Flipped KoinCoreRealLibraryConsumerProofTest's dedicated KoinJavaComponent gap test and the main smoke test's koinJavaComponentSkips assertion from gap-pinning tripwires to real passing value assertions, closing DI-01's SC1 and SC4 now that 100-02+100-03's combined fix lands.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-10-23T05:00Z (approx)
- **Completed:** 2026-10-23T05:25Z (approx)
- **Tasks:** 2 completed
- **Files modified:** 1

## Accomplishments
- Dedicated gap test now starts a real Koin context and asserts a real, non-null value for all five `KoinJavaComponent` members (`get`/`getOrNull`/`inject`/`injectOrNull`/`getKoin`) against the real published `koin-core-jvm:4.2.2` jar
- Main smoke test's `koinJavaComponentSkips` assertion flipped from `assertTrue(... > 0)` to `assertEquals(0, ...)`, confirmed `0` on a fresh, cache-cleared, post-fix derivation
- All 5 tests in `KoinCoreRealLibraryConsumerProofTest` pass fresh (`--rerun`, cleared `~/.kettle/consumer-cache`)
- Zero remaining `NoSuchMethodError`/`InvocationTargetException` gap-pinning assertion anywhere in the file

## Task Commits

Each task was committed atomically:

1. **Task 1: Flip the dedicated gap test -- all 5 members reachable and correctly callable (SC1, SC4)** - `4cf6b317` (test)
2. **Task 2: Flip the main smoke test's koinJavaComponentSkips assertion; confirm the whole file is green** - `1a3ff751` (test)

_No separate plan-metadata commit required beyond this SUMMARY's own commit._

## Before/After Assertion Shapes

### Location A -- main smoke test's `koinJavaComponentSkips` assertion

**Before:**
```kotlin
val koinJavaComponentSkips = d.skipped.count { it.contains("KoinJavaComponent") }
println("KOIN-CORE-KOINJAVACOMPONENT-SKIPPED (unexpected, not among the seven): $koinJavaComponentSkips")
assertTrue(koinJavaComponentSkips > 0, "expected KoinJavaComponent's static-only members to be flagged in d.skipped: ${d.skipped}")
```

**After:**
```kotlin
val koinJavaComponentSkips = d.skipped.count { it.contains("KoinJavaComponent") }
println("KOIN-CORE-KOINJAVACOMPONENT-SKIPPED (fixed, expected 0): $koinJavaComponentSkips")
assertEquals(0, koinJavaComponentSkips, "expected zero KoinJavaComponent skip entries now the fix lands: ${d.skipped}")
```

**Measured value:** `KOIN-CORE-KOINJAVACOMPONENT-SKIPPED (fixed, expected 0): 0` (JUnit XML system-out, fresh cache-cleared derivation).

### Location B -- the dedicated gap test

**Before** (test name `` `UNEXPECTED GAP -- KoinJavaComponent's object members are compiled static-only, so a real retrieval call throws NoSuchMethodError` ``):
```kotlin
val outcome = runCatching {
    ConsumerJarOracle.run(
        DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
        outDir,
        "kettle.consumer.koin.gap.KoinJavaComponentGapProbe",
        "run",
    )
}
val thrown = outcome.exceptionOrNull()
assertTrue(thrown is InvocationTargetException, "expected an InvocationTargetException wrapping the real runtime failure; got: $thrown")
val cause = thrown?.cause
assertTrue(cause is NoSuchMethodError, "expected the real cause to be a NoSuchMethodError; got: $cause")
assertTrue(cause?.message?.contains("KoinJavaComponent\$.get") == true, ...)
```

**After** (test renamed to `` `KoinJavaComponent -- get, getOrNull, inject, injectOrNull and getKoin are all reachable and correctly callable` ``):
```kotlin
val value = ConsumerJarOracle.run(
    DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
    outDir,
    "kettle.consumer.koin.staticonly.KoinJavaComponentProbe",
    "run",
)
println("KOIN-CORE-E2E-STATICONLY: $value")
assertEquals(
    "hello from koin|hello from koin|hello from koin|hello from koin|true",
    value,
    "get/getOrNull/inject/injectOrNull all resolve the fixture's default Greeter binding; getKoin returns non-null",
)
```
The Scala probe starts a real Koin context (`GlobalContext.startKoin` + `KoinGlueKt.buildGreeterModule()`), calls `KoinJavaComponent.get(clazz)`, `.getOrNull(clazz)`, `.inject(clazz).getValue().asInstanceOf[Greeter]`, `.injectOrNull(clazz).getValue().asInstanceOf[Greeter]`, and `.getKoin()`, then joins the four `Greeter.getMessage` results plus a `(koin != null).toString` with `"|"`.

**Measured value:** `KOIN-CORE-E2E-STATICONLY: hello from koin|hello from koin|hello from koin|hello from koin|true` (JUnit XML system-out, fresh cache-cleared derivation) -- exactly the predicted shape, no fallback needed for the `.getValue().asInstanceOf[Greeter]` call pattern.

## Final JUnit XML Count

`kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.KoinCoreRealLibraryConsumerProofTest.xml`:
```
tests="5" skipped="0" failures="0" errors="0"
```
All 5 tests pass: the flipped dedicated gap test, the flipped main smoke test, and the untouched `DefaultProbe`/`QualifierProbe`/`OmitDefaultProbe` tests.

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt` - dedicated gap test flipped to a real value assertion; main smoke test's `koinJavaComponentSkips` assertion flipped to `== 0`; class-level KDoc's `KoinJavaComponent` paragraph updated to describe the fixed mechanism; unused `InvocationTargetException` import removed

## Decisions Made
- Confirmed `ConsumerJarOracle.compileAgainst`/`.run`/`DerivedJarResult`'s real signatures matched the plan's assumed shapes exactly (no adjustment needed)
- Confirmed via fresh `javap -p` against the real `koin-core-jvm-4.2.2.jar` that `KoinJavaComponent`'s compiled member shapes (`get`/`getOrNull`/`inject`/`injectOrNull`/`getKoin`, all `public static final`) matched the plan's cited shapes exactly
- The `.getValue().asInstanceOf[Greeter]` call pattern for `inject`/`injectOrNull`'s `kotlin.Lazy<T>` return worked unchanged on the first attempt -- no fallback to a different interop shape was needed
- Used `assertEquals` (not `assertFalse(... > 0)`) for the skip-count flip per the plan's explicit instruction, so a partial fix leaving some but not all members skipped would be caught

## Deviations from Plan

None - plan executed exactly as written. Both flipped locations, the KDoc update, and the import removal all matched the plan's `<interfaces>` section's predicted shapes and values with no adjustment required.

## Issues Encountered

One intermediate acceptance-criteria grep in the plan (`` `grep -cF "assertEquals(7, confirmedRefusals.size" ...` `` expecting `1`) returned `0` because the pre-existing, untouched `assertEquals(7, confirmedRefusals.size, ...)` call is formatted as a multi-line call (the `7,` and `confirmedRefusals.size,` arguments are on separate lines), not the single-line form the literal grep pattern assumes. This is pre-existing formatting this plan never touched -- confirmed via `git diff` that neither commit modifies that block at all, and the test (`the real jar derives, ...`) itself passes with `confirmedRefusals.size == 7` intact. No action taken; documented here rather than altering pre-existing, out-of-scope code to satisfy a literal grep string.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- SC1 (all five `KoinJavaComponent` call sites reachable and correctly callable, real JVM), SC3 (GlobalContext/Koin.get unaffected -- `DefaultProbe`/`QualifierProbe`/`OmitDefaultProbe` all pass unchanged), and SC4 (both matrix legs, now with a second real invocation) all confirmed with real, passing value assertions
- 100-05 (the next, not-yet-executed plan in this phase) can now proceed against a fully closed SC1/SC4 state in this test file

---
*Phase: 100-koin-core-static-only-object-runtime-backing-forwarder*
*Completed: 2026-10-23*
