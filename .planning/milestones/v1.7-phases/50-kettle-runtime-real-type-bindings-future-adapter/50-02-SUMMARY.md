---
phase: 50-kettle-runtime-real-type-bindings-future-adapter
plan: 02
subsystem: infra
tags: [scala3, kotlin-coroutines, kettle-runtime, method-handles, opaque-types]

# Dependency graph
requires:
  - phase: 50-01
    provides: "a working :kettle-runtime module (scala + kotlin.jvm co-applied), both Scala legs green,
      checkRuntimePurity guard wired into :kettle-runtime:check"
provides:
  - "dev.kettle.runtime.Continuation[T] -- a pure type alias of kotlin.coroutines.Continuation[T], no
    reimplemented class"
  - "dev.kettle.runtime.CoroutineSuspended -- an opaque type bound to the real
    kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED() singleton via
    MethodHandles.publicLookup().findStatic, matched by reference identity (eq/if_acmpne), not equals()"
  - "Real compiled Kotlin suspend fixtures (syncSuccess, syncThrow, asyncSuccess, asyncFailure,
    resumesTwice) in kettle-runtime's own test sources, compiled by the real pinned kotlinc with no
    Kettle plugin attached, callable via a static-call/trailing-Continuation MethodHandle -- the shape a
    derived facade will call"
  - "evidence/50-02-sentinel-binding.txt: measured proof of the direct-call-form failure, both-leg 5/5
    test results, class-file absence checks, and bytecode confirming findStatic + if_acmpne"
affects: [50-03, 50-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Scala 3 opaque type + companion object bound to a real JVM singleton via
       MethodHandles.publicLookup().findStatic against a public facade that only INHERITS the target
       method from a package-private declaring class -- the same route 49-VERDICT.md SC2 measured
       working, when the direct compiled-call form does not typecheck in scalac"
    - "Kotlin suspend fixtures as plain test sources (not kctfork strings) compiled by the module's own
       pinned kotlinc, invoked from Kotlin test code via MethodHandle.invokeWithArguments with an
       explicit trailing Continuation -- mirrors exactly how a derived Kettle facade will call them, and
       avoids kctfork's transitive kotlinx-coroutines dependency (which would violate the module's own
       purity guard)"

key-files:
  created:
    - kettle-runtime/src/main/scala/dev/kettle/runtime/Continuation.scala
    - kettle-runtime/src/main/scala/dev/kettle/runtime/CoroutineSuspended.scala
    - kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt
    - kettle-runtime/src/test/kotlin/dev/kettle/runtime/support/RuntimeTestSupport.kt
    - kettle-runtime/src/test/kotlin/dev/kettle/runtime/CoroutineSuspendedIdentityTest.kt
    - .planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-02-sentinel-binding.txt
  modified: []

key-decisions:
  - "The direct call form (IntrinsicsKt.getCOROUTINE_SUSPENDED()) was re-measured in this plan's own
     execution and confirmed NOT to compile ('value getCOROUTINE_SUSPENDED is not a member of object
     kotlin.coroutines.intrinsics.IntrinsicsKt') -- scalac does not expose static members inherited from
     a package-private Java superclass. Bound instead via
     MethodHandles.publicLookup().findStatic(classOf[IntrinsicsKt], \"getCOROUTINE_SUSPENDED\", ...),
     the same route 49-VERDICT.md SC2 measured working without setAccessible."
  - "Fixed a bug in the plan's own Task 1 test (Rule 1): assertSame(42, result) is not a valid check for
     independently-boxed Integers -- Kotlin's own literal boxing and the MethodHandle's own boxing are
     not guaranteed to reuse the same cached Integer instance, and the first GREEN run genuinely failed
     on this. Switched to assertEquals(42, result), matching the behavior spec's literal wording ('returns
     boxed 42', not 'the same boxed 42')."
  - "REQUIREMENTS.md left untouched -- SUSPEND-06 stays Pending; this plan's own important_context
     explicitly defers that bookkeeping to 50-04's closing step, and no gsd-tools state/roadmap/
     requirements-mutating subcommand was invoked anywhere in this plan's execution."

patterns-established:
  - "opaque type CoroutineSuspended = AnyRef with its companion's val instance bound via
     MethodHandles.publicLookup().findStatic and its unapply using eq -- the shape 50-03's Future adapter
     and any later facade emitter consuming this sentinel should follow"

requirements-completed: []  # SUSPEND-06 intentionally NOT ticked -- see key-decisions; bookkeeping deferred to 50-04

# Metrics
duration: ~20min
completed: 2026-09-24
---

# Phase 50 Plan 02: Continuation/CoroutineSuspended Real Type Bindings Summary

**Bound `Continuation[T]` and `COROUTINE_SUSPENDED` in `kettle-runtime` to the real kotlin-stdlib types via
a `MethodHandles.publicLookup().findStatic` call against the public `IntrinsicsKt` facade, test-first, with
a passing reference-identity (`eq`/`if_acmpne`) regression test on both Scala legs and real compiled Kotlin
suspend fixtures for 50-03 to reuse.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-09-24 (session start)
- **Completed:** 2026-09-24T09:46:05Z (last commit)
- **Tasks:** 2
- **Files modified:** 8 (6 created, 2 modified/deleted counted separately below)

## Accomplishments
- `Continuation[T]` is a pure Scala 3 type alias of `kotlin.coroutines.Continuation[T]` -- confirmed no
  `Continuation.class` is compiled (`build/classes/scala/main/dev/kettle/runtime` has no such file)
- `CoroutineSuspended` is an opaque type whose singleton `instance` is reached through
  `MethodHandles.publicLookup().findStatic(classOf[IntrinsicsKt], "getCOROUTINE_SUSPENDED", ...)`,
  confirmed by `javap` to compile to exactly that `findStatic` call against the class literal
  `kotlin/coroutines/intrinsics/IntrinsicsKt` and the string `getCOROUTINE_SUSPENDED`
- `unapply` compiles to `if_acmpne` (JVM reference comparison) -- proof the matcher rejects `equals()`
  by construction, not just by testing it
- `CoroutineSuspendedIdentityTest`: 5/5 green on both the LTS (3.3.8) and latest (3.9.0) Scala legs,
  covering identity with the real accessor, read-stability, a genuinely-suspending compiled function
  (`asyncSuccess`, invoked through a `MethodHandle` the way a derived facade would call it), a
  synchronously-completing function, and rejection of an `equals()`-always-true object, a string, and
  `null`
- Real compiled suspend fixtures (`syncSuccess`, `syncThrow`, `asyncSuccess`, `asyncFailure`,
  `resumesTwice`) added as plain Kotlin test sources -- no `kotlinx.` import anywhere in the fixture file,
  keeping `checkRuntimePurity` genuinely green
- `./gradlew :kettle-runtime:check` passes (purity guard still green; module still depends on nothing but
  `kotlin-stdlib` and the Scala 3 library)
- `evidence/50-02-sentinel-binding.txt` records the direct-form re-measurement, both-leg test results,
  class-file absence checks, and the two load-bearing bytecode fragments

## Task Commits

1. **Task 1: RED -- suspend fixtures, test support, and the reference-identity regression test** -
   `a52b57f4` (test)
2. **Task 2: GREEN -- Continuation alias and CoroutineSuspended bound to the real accessor** -
   `1cf6a2f1` (feat), `dc686aff` (docs)

_Note: per this plan's own `important_context`, no separate plan-metadata `gsd-tools` commit step was run;
STATE.md is hand-edited (see below) rather than via any `gsd-tools state`/`roadmap`/`requirements`
subcommand._

## Files Created/Modified
- `kettle-runtime/src/main/scala/dev/kettle/runtime/Continuation.scala` - `type Continuation[T] =
  kotlin.coroutines.Continuation[T]`
- `kettle-runtime/src/main/scala/dev/kettle/runtime/CoroutineSuspended.scala` - opaque type + companion
  binding the real sentinel via `MethodHandles.publicLookup().findStatic`, `unapply` using `eq`
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt` - five real compiled
  suspend fixtures for this plan and 50-03 (sync success/throw, async success/failure with a
  `CountDownLatch` gate, a double-resume fixture using the unintercepted intrinsic)
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/support/RuntimeTestSupport.kt` - `SuspendFixture`
  (MethodHandle lookup helper), `ScalaSentinel` (bridges to the opaque type's package-object-nested
  companion), `DiscardingContinuation`
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/CoroutineSuspendedIdentityTest.kt` - the 5-case
  reference-identity regression test
- `kettle-runtime/src/main/scala/dev/kettle/runtime/Ping.scala` (deleted) - 50-01's throwaway smoke object
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/PingTest.kt` (deleted) - 50-01's throwaway smoke test
- `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-02-sentinel-binding.txt` -
  full measurement record

## Decisions Made
- Direct call form re-measured and confirmed non-compiling in this repo's own toolchain (scalac 3.3.8);
  bound via `MethodHandles.publicLookup().findStatic` instead, per 49-VERDICT.md SC2's measured-working
  route
- Fixed a bug in the plan's own Task 1 test spec (Rule 1 -- auto-fixed inline): `assertSame` on boxed
  `Integer` literals is not a valid identity check; switched to `assertEquals` for the
  "does-not-return-the-sentinel" case
- REQUIREMENTS.md deliberately untouched -- SUSPEND-06 stays Pending until 50-04's closing bookkeeping

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed an invalid `assertSame` on independently-boxed `Integer`s in Task 1's own test**
- **Found during:** Task 2 (first GREEN run of `CoroutineSuspendedIdentityTest`)
- **Issue:** `assertSame(42, result)` failed with `expected: Integer@66c92293<42> but was: Integer@332796d3<42>`
  -- Kotlin's own autoboxing of the literal `42` and the `MethodHandle`'s own boxing of the primitive
  return are not guaranteed to produce the same cached `Integer` instance, even within the JDK's
  `Integer` cache range
- **Fix:** Changed the assertion to `assertEquals(42, result)`, matching the behavior spec's literal
  wording ("returns boxed 42")
- **Files modified:** `kettle-runtime/src/test/kotlin/dev/kettle/runtime/CoroutineSuspendedIdentityTest.kt`
- **Verification:** All 5 tests pass on both Scala legs after the fix
- **Committed in:** `1cf6a2f1` (folded into the Task 2 feat commit, since the test file did not yet exist
  as a committed GREEN artifact until this commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - test bug)
**Impact on plan:** No scope creep -- the fix only corrects an incorrect assertion in the plan's own
prescribed test code; the underlying binding behavior is exactly as specified.

## Issues Encountered
None beyond the one auto-fixed test bug above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `Continuation[T]` and `CoroutineSuspended` are real, tested bindings ready for 50-03's Future adapter to
  consume directly
- The five compiled suspend fixtures (`syncSuccess`, `syncThrow`, `asyncSuccess`, `asyncFailure`,
  `resumesTwice`) and `SuspendFixture`/`DiscardingContinuation` test support already exist for 50-03 to
  reuse without re-deriving the MethodHandle-invocation pattern
- SUSPEND-06 remains Pending in REQUIREMENTS.md by design -- only 50-04's closing bookkeeping step will
  tick it, after 50-03's Future adapter lands

---
*Phase: 50-kettle-runtime-real-type-bindings-future-adapter*
*Completed: 2026-09-24*

## Self-Check: PASSED

All 6 created files (Continuation.scala, CoroutineSuspended.scala, SuspendFixture.kt,
RuntimeTestSupport.kt, CoroutineSuspendedIdentityTest.kt, evidence/50-02-sentinel-binding.txt) confirmed
present on disk; Ping.scala/PingTest.kt confirmed deleted; all 3 task commits (`a52b57f4`, `1cf6a2f1`,
`dc686aff`) confirmed present in `git log --oneline --all`.
