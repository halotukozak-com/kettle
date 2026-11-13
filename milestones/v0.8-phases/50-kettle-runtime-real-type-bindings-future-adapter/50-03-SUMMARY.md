---
phase: 50-kettle-runtime-real-type-bindings-future-adapter
plan: 03
subsystem: infra
tags: [scala3, kotlin-coroutines, kettle-runtime, scala-future, java-util-logging]

# Dependency graph
requires:
  - phase: 50-02
    provides: "Continuation[T]/CoroutineSuspended real type bindings, real compiled Kotlin suspend
      fixtures (syncSuccess/syncThrow/asyncSuccess/asyncFailure/resumesTwice), and MethodHandle-based
      test support (SuspendFixture, ScalaSentinel, DiscardingContinuation)"
provides:
  - "dev.kettle.runtime.FutureContinuation[T] -- a scala.concurrent.Future adapter implementing the
    real kotlin.coroutines.Continuation[T], driving a raw CPS call to completion via
    Promise.tryComplete"
  - "FutureContinuation.callSuspend[T] -- the entry point a derived Scala facade hands its trailing
    Continuation[T] argument to; resolves synchronous return, synchronous throw, and the
    COROUTINE_SUSPENDED sentinel (leaving completion to resumeWith)"
  - "A locked, tested, log-and-drop double-resumeWith policy: the first outcome wins, any later one
    is logged via java.util.logging at WARNING and dropped, never thrown into the delivering thread"
  - "evidence/50-03-future-adapter.txt: per-test results on both Scala legs, javap bytecode
    confirming the real Continuation interface and erased resumeWith(Object) signature, captured
    WARNING log lines"
affects: [50-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "One private complete(outcome: Try[T]) on Promise.tryComplete shared by both resumeWith and
       callSuspend's synchronous path, so a callee that both resumes AND returns a value is never
       silently dropped"
    - "java.util.logging (JDK built-in) for the double-resume warning, observable in tests via a
       Handler attached to the class's own Logger -- no dependency, no global stream swapping"
    - "Try(call(continuation)) instead of try/catch Throwable, so a VirtualMachineError does not
       become a failed Future"
    - "Kotlin test code must reference a raw Scala-compiled Continuation-implementing class through
       the kotlin.coroutines.Continuation<T> interface type (not the concrete class) to get Kotlin's
       inline-class-aware Result<T> unboxing on resumeWith"

key-files:
  created:
    - kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala
    - kettle-runtime/src/test/kotlin/dev/kettle/runtime/support/WarningCapture.kt
    - kettle-runtime/src/test/kotlin/dev/kettle/runtime/FutureContinuationOutcomesTest.kt
    - kettle-runtime/src/test/kotlin/dev/kettle/runtime/DoubleResumeWithTest.kt
    - .planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-03-future-adapter.txt
  modified: []

key-decisions:
  - "Implemented the adapter exactly as the plan's own important_context prescribed (already compiled
     and measured 6/6 by the planner on both Scala legs) -- no deviation from the given source."
  - "Fixed a bug in the plan's own Task 1 test spec (Rule 1): assertDoesNotThrow around a
     callFixture<Int>(...) call does not compile -- JUnit's Executable/ThrowingSupplier<T> overloads
     are ambiguous over a Kotlin lambda whose last expression is a non-Unit
     scala.concurrent.Future<Int>, so Kotlin picks the Unit-returning Executable overload and rejects
     the Future-typed body. Removed the wrapper in both call sites (the syncThrow outcomes test, and
     the double-resume-and-return test): the underlying assurance is unchanged, since a throwing
     callSuspend already fails the test with its own exception."
  - "REQUIREMENTS.md left untouched -- SUSPEND-07 stays Pending; this plan's own important_context
     explicitly defers that bookkeeping to 50-04's closing step, and no gsd-tools state/roadmap/
     requirements-mutating subcommand was invoked anywhere in this plan's execution."
  - "CoroutineSuspended.scala, which this plan does not touch, was observed being actively edited
     outside this session (a live IntelliJ Scala-compile-server session, unrelated to this plan) while
     Task 2's build ran -- broke the module compile twice transiently. Left entirely untouched (not
     reverted, not staged, not committed) once its content stabilized back to matching HEAD content
     (module compiles and all tests pass); it remains locally modified only by a missing trailing
     newline, out of this plan's file scope."

patterns-established:
  - "callSuspend[T](call: Continuation[T] => T | CoroutineSuspended): Future[T] as the exact shape a
     derived Kettle Scala facade emits for a compiled Kotlin suspend function call -- this is what
     50-04 (and any later facade emitter) should target"

requirements-completed: []  # SUSPEND-07 intentionally NOT ticked -- see key-decisions; bookkeeping deferred to 50-04

# Metrics
duration: ~35min
completed: 2026-09-24
---

# Phase 50 Plan 03: Future Adapter (FutureContinuation) Summary

**Built `FutureContinuation`, the `scala.concurrent.Future` adapter over the raw CPS protocol, test-first
against real compiled Kotlin suspend fixtures: every CPS outcome (sync success, sync throw, suspend-then-
resume success, suspend-then-resume failure) and the locked log-and-drop double-resumeWith policy each get
their own passing test, on both Scala legs, with javap-confirmed real bytecode.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-09-24
- **Completed:** 2026-09-24
- **Tasks:** 2
- **Files modified:** 5 (4 created, 2 test files touched again during GREEN for a small assertion fix)

## Accomplishments
- `FutureContinuation[T]` genuinely `implements kotlin.coroutines.Continuation<T>` (javap-confirmed, not
  a reimplementation), reports `EmptyCoroutineContext`, and drives a `Promise[T]` to completion
- `callSuspend[T]` resolves every real CPS outcome against the compiled fixtures from 50-02: synchronous
  success (`syncSuccess`), synchronous throw with the original unwrapped exception (`syncThrow`), suspend-
  then-resume success from a background thread (`asyncSuccess`), and suspend-then-resume failure from a
  background thread (`asyncFailure`) -- each with its own dedicated test (ROADMAP SC3)
- The double-resumeWith policy -- first outcome wins, second is logged and dropped, never thrown -- is
  exercised by five deliberate tests including the real compiled `resumesTwice` fixture, a raw
  `FutureContinuation` resumed twice from a background thread in both orderings (success-then-failure and
  failure-then-success), a callee that both resumes AND returns a value, and a single-resume control that
  logs nothing (ROADMAP SC4)
- `FutureContinuationOutcomesTest` 5/5 and `DoubleResumeWithTest` 5/5, both Scala legs (LTS 3.3.8 / latest
  3.9.0); `CoroutineSuspendedIdentityTest` still 5/5; module total 15/15 on `./gradlew :kettle-runtime:check`
- `checkRuntimePurity` stays green -- `FutureContinuation.scala` adds no dependency
- `evidence/50-03-future-adapter.txt` records per-test results on both legs, the `javap` bytecode
  (`implements kotlin.coroutines.Continuation<T>`, `resumeWith(java.lang.Object)`, the static `callSuspend`
  forwarder), and the captured WARNING log lines

## Task Commits

1. **Task 1: RED -- one test per CPS outcome and deliberate double-resumeWith tests** - `ca16d991` (test)
2. **Task 2: GREEN -- FutureContinuation, both legs, evidence** - `d044d523` (feat), `b9a7e2bb` (docs)

_Note: per this plan's own `important_context`, no separate plan-metadata `gsd-tools` commit step was run;
STATE.md is hand-edited (see below) rather than via any `gsd-tools state`/`roadmap`/`requirements`
subcommand._

## Files Created/Modified
- `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` - the `Future` adapter:
  `resumeWith` pattern-matches the erased `kotlin.Result`; a private `complete` shared by `resumeWith` and
  `callSuspend`'s synchronous path, built on `Promise.tryComplete`
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/support/WarningCapture.kt` - `java.util.logging`
  `Handler`-based test helper for observing the double-resume warning
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/FutureContinuationOutcomesTest.kt` - one test per
  real CPS outcome (SC3)
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/DoubleResumeWithTest.kt` - deliberate double-resumeWith
  tests pinning the log-and-drop policy (SC4)
- `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-03-future-adapter.txt` -
  measurement record

## Decisions Made
- Adapter implemented exactly as the plan's own already-measured Scala source, no deviation
- Fixed an invalid `assertDoesNotThrow` usage in the plan's own prescribed test code (Rule 1 -- see
  Deviations below)
- REQUIREMENTS.md deliberately untouched -- SUSPEND-07 stays Pending until 50-04's closing bookkeeping
- `CoroutineSuspended.scala` (out of this plan's scope, actively edited elsewhere during execution) left
  untouched once it stabilized back to its committed content

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Removed an invalid `assertDoesNotThrow` wrapper around a `Future`-returning lambda**
- **Found during:** Task 2 (first `compileTestKotlin`/GREEN attempt)
- **Issue:** `assertDoesNotThrow { callFixture<Int>(handle) }` and
  `assertDoesNotThrow { FutureContinuation.callSuspend<Int> { ... ; 2 } }` failed to compile:
  `Argument type mismatch: actual type is 'Unit', but 'Future<...>' was expected` -- JUnit's
  `assertDoesNotThrow` has both an `Executable` (returns `Unit`) and a `ThrowingSupplier<T>` (returns `T`)
  overload, and Kotlin resolved the lambda against the `Executable` overload, rejecting the
  `scala.concurrent.Future`-typed lambda body
- **Fix:** Removed the `assertDoesNotThrow` wrapper at both call sites; the underlying assurance ("callSuspend
  does not throw") is unchanged, since any exception escaping `callSuspend` would already fail the test with
  that exception
- **Files modified:** `kettle-runtime/src/test/kotlin/dev/kettle/runtime/FutureContinuationOutcomesTest.kt`,
  `kettle-runtime/src/test/kotlin/dev/kettle/runtime/DoubleResumeWithTest.kt`
- **Verification:** All 10 new tests plus the 5 identity-regression tests pass on both Scala legs after the fix
- **Committed in:** `d044d523` (folded into the Task 2 feat commit, alongside `FutureContinuation.scala` itself)

---

**Total deviations:** 1 auto-fixed (Rule 1 - test bug)
**Impact on plan:** No scope creep -- the fix only corrects an unusable JUnit overload-resolution attempt in
the plan's own prescribed test code; the adapter's behavior is exactly as specified and measured by the planner.

## Issues Encountered
- `kettle-runtime/src/main/scala/dev/kettle/runtime/CoroutineSuspended.scala` -- a file this plan does not
  touch -- was observed changing on disk mid-execution (confirmed via repeated `git diff`/`tail` snapshots
  showing incomplete, non-compiling Scala fragments), consistent with a live IntelliJ Scala-compile-server
  session (visible in `ps aux` as a running nailgun process) editing it concurrently and outside this
  session's control. This broke `:kettle-runtime:compileScala` twice mid-Task-2. Handled by waiting (a
  background-polled `git diff --quiet` loop) rather than reverting or fighting the concurrent edit; once the
  file's content stabilized back to matching the committed version (`1cf6a2f1`'s state, modulo a trailing
  newline), the build proceeded and all verification passed. The file was never staged, edited, or committed
  by this plan's execution.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `FutureContinuation`/`callSuspend` are the exact shape (`Continuation[T] => T | CoroutineSuspended` in,
  `Future[T]` out) 50-04 and any later derived Scala facade emitter should target
- SUSPEND-07 remains Pending in REQUIREMENTS.md by design -- only 50-04's closing bookkeeping step will tick
  it (alongside SUSPEND-06 from 50-02)
- `kettle-runtime/src/main/scala/dev/kettle/runtime/CoroutineSuspended.scala` has an unstaged, uncommitted
  local diff (trailing newline only, functionally inert) left over from the concurrent-editing episode above;
  worth a human glance before 50-04 runs, though it does not affect this plan's own passing state

---
*Phase: 50-kettle-runtime-real-type-bindings-future-adapter*
*Completed: 2026-09-24*

## Self-Check: PASSED

All 5 files (FutureContinuation.scala, WarningCapture.kt, FutureContinuationOutcomesTest.kt,
DoubleResumeWithTest.kt, evidence/50-03-future-adapter.txt) confirmed present on disk; all 3 task commits
(`ca16d991`, `d044d523`, `b9a7e2bb`) confirmed present in `git log --oneline --all`.
