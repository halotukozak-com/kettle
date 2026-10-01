---
phase: 66-launch-async-reverse-bridge
plan: 01
subsystem: coroutines
tags: [kotlin-interop, coroutines, cps-bridge, kotlinx-coroutines, scala3]

requires:
  - phase: 65-coroutines-runtime-module
    provides: kettle-coroutines-runtime module with derived Job/CoroutineScope/Deferred/Dispatchers types
provides:
  - ReverseSuspendBlock[T], a stdlib-only Function2 erased-invoke bridge letting Scala author a
    suspend-shaped block that real kotlinx BuildersKt.launch/async can call into
  - CoroutineScope.launch/async extension wrappers over the plain 4-arg BuildersKt overloads
  - TestCoroutines shared test helpers (freshScope/delay/awaitValue/awaitCompletion) for 66-02 reuse
affects: [66-02-suspendThen-chaining, 66-03-closing-gate]

tech-stack:
  added: []
  patterns:
    - "Reverse CPS bridge: a hand-written Function2 implementing only the erased invoke(Object,Object),
      mirroring FutureContinuation's given/pattern-match idiom in reverse"
    - "Plain-overload wrapper sidesteps a broken $default candidate-generation path (DEFAULTBRIDGE-01) by
      calling the derivation-free 4-arg BuildersKt.launch/async directly with Scala-native defaults"

key-files:
  created:
    - kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/ReverseSuspendBlock.scala
    - kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/Builders.scala
    - kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/TestCoroutines.scala
    - kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/ReverseBridgeTest.scala
  modified:
    - kettle-coroutines-runtime/build.gradle.kts

key-decisions:
  - "async[T] wrapper casts BuildersKt.async's erased Deferred[Nothing] return to Deferred[T] once, inside
    the wrapper -- callers never cast (research's measured footgun, avoided as designed)"
  - "kettle-coroutines-runtime's test JVM now sets kotlinx.coroutines.debug=off: Gradle's default -ea
    auto-enables kotlinx's debug agent, which renames the running thread to append @coroutine#N for the
    body's duration and broke a same-thread identity assertion under Dispatchers.Unconfined -- a real,
    newly-measured finding, not anticipated by 66-RESEARCH.md"
  - "compileScala already depended on deriveCoroutinesSlice transitively (via the derived-jar FileCollection
    on the main source set's classpath) -- no build-script wiring change was needed for the main-compile leg"

patterns-established:
  - "Multi-step suspend bodies hand-build a small intermediate kotlin.coroutines.Continuation that resumes
    the outer Continuation with the real computed value -- generalized into a helper by 66-02"

requirements-completed: []

duration: 10min
completed: 2026-09-30
---

# Phase 66 Plan 01: launch/async Reverse Bridge Summary

**A hand-written `Function2` erased-invoke bridge (`ReverseSuspendBlock`) plus `CoroutineScope.launch`/`.async`
Scala wrappers let Scala-constructed blocks run inside the real, unmodified `kotlinx.coroutines.BuildersKt`
builders on a real JVM, both Scala legs.**

## Performance

- **Duration:** ~10 min (RED to GREEN)
- **Started:** 2026-09-30T15:46:00Z (approx, first commit 17:46:48+02:00)
- **Completed:** 2026-09-30T15:50:00Z (approx, second commit 17:49:56+02:00)
- **Tasks:** 2
- **Files modified:** 5 (2 new test files, 2 new production files, 1 build script edit)

## Accomplishments
- `ReverseSuspendBlock[T]` implements `kotlin.jvm.functions.Function2[AnyRef, AnyRef, AnyRef]` with zero
  `kotlinx` imports -- confirmed both by source grep and a real `javap -c -p` bytecode scan (0 `kotlinx`
  references in the compiled class).
- `CoroutineScope.launch`/`.async` extension methods call the plain, derivation-free 4-arg `BuildersKt`
  overloads directly with Scala-native default parameter values, sidestepping the `DEFAULTBRIDGE-01`
  candidate-generation gap research disclosed (not fixed here, out of scope).
- Both SC1 (launch, single- and multi-step suspension) and SC3 (async + `Deferred[T].await()` through the
  existing, unmodified `Future.fromSuspend`) proven on a real JVM, both Scala legs (LTS 3.3.8, latest 3.9.0).
- `TestCoroutines` shared helpers (`freshScope`, `delay`, `awaitValue`, `awaitCompletion`) committed for
  66-02 to reuse directly.

## Task Commits

1. **Task 1: RED -- shared test helpers and the real-JVM reverse-bridge test** - `08c63508` (test)
2. **Task 2: GREEN -- ReverseSuspendBlock and the launch/async wrappers** - `e76fee4b` (feat)

_No plan-metadata commit yet at time of writing this file -- STATE.md/ROADMAP.md bookkeeping commit follows._

## RED Error Lines (Task 1)

`./gradlew --offline :kettle-coroutines-runtime:compileTestScala` failed (exit 1) with 13 errors. The primary
errors named the not-yet-existing symbols exactly as required:
```
Not found: ReverseSuspendBlock                                          (x2)
value launch is not a member of dev.kettle.coroutines.CoroutineScope    (x3)
value async is not a member of dev.kettle.coroutines.CoroutineScope    (x3)
```
The remaining errors are direct, expected cascades from those missing symbols, not independent test bugs:
`No given instance of type dev.kettle.runtime.Continuation[A]` (the `given continuation` only exists inside
a block actually invoked *through* the not-yet-existing `ReverseSuspendBlock`/`launch`/`async`, so `delay`
and `summon[Continuation[...]]` inside those literal blocks have no given to find), and one `Ambiguous
overload. assertEquals` cascade (an `async` call site typed `Nothing` because `async` itself doesn't exist
yet). `grep -qE "ReverseSuspendBlock|launch|async"` matched, confirming RED-OK per the plan's own automated
verify command.

## Both Legs' Per-Class JUnit Counts (Task 2, GREEN)

| Class | 3.9.0 (latest) | 3.3.8 (LTS) |
|---|---|---|
| ReverseBridgeTest | tests=8 failures=0 errors=0 skipped=0 | tests=8 failures=0 errors=0 skipped=0 |
| CoroutineTypesTest | tests=4 failures=0 errors=0 skipped=0 | tests=4 failures=0 errors=0 skipped=0 |
| DispatchersTest | tests=4 failures=0 errors=0 skipped=0 | tests=4 failures=0 errors=0 skipped=0 |

## Build-Script Wiring Decision

`./gradlew --offline :kettle-coroutines-runtime:compileScala --dry-run | grep deriveCoroutinesSlice` listed
`:kettle-coroutines-runtime:deriveCoroutinesSlice SKIPPED` (dry-run's own "would-run" marker) -- i.e.
`compileScala` already transitively depends on it via the derived-jar `FileCollection` prepended onto the
main source set's `compileClasspath`/`runtimeClasspath` (65-02's own wiring). **No `build.gradle.kts` change
was needed for this dependency** -- `compileScala` ran clean with zero prior derivation step missing.

The one `build.gradle.kts` edit this plan DID make is unrelated to that check: adding
`systemProperty("kotlinx.coroutines.debug", "off")` to `tasks.test`, to fix the debug-agent thread-renaming
finding below (`BuildersKt` itself was never added to the derivation slice -- confirmed by
`grep -n "BuildersKt" kettle-coroutines-runtime/build.gradle.kts` returning empty).

## javap kotlinx Count (SC2 precursor)

```
$ grep -n "kotlinx" kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/ReverseSuspendBlock.scala
(no output)
$ javap -c -p .../ReverseSuspendBlock.class | grep -c kotlinx
0
```

## Files Created/Modified
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/ReverseSuspendBlock.scala` - stdlib-only reverse CPS bridge value
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/Builders.scala` - `CoroutineScope.launch`/`.async` extension wrappers
- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/TestCoroutines.scala` - shared test helpers (reused by 66-02)
- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/ReverseBridgeTest.scala` - real-JVM SC1/SC3 proof, 8 cases
- `kettle-coroutines-runtime/build.gradle.kts` - test JVM disables kotlinx's coroutine-debug thread renaming

## Decisions Made
- Kept the plan's literal design: `async[T]`'s single `BuildersKt.async(...).asInstanceOf[Deferred[T]]` cast
  compiled and typechecked on the first attempt with no explicit `[T]` type argument to `BuildersKt.async`
  needed -- the plan's own documented fallback for a possible type-argument mismatch was not required.
- `ReverseSuspendBlock(block)`'s own type inference also worked without an explicit `[Unit]`/`[T]`
  annotation at either wrapper call site -- the plan's second documented fallback was likewise not required.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] kotlinx.coroutines debug agent renamed the test thread mid-coroutine, breaking a same-thread identity assertion**
- **Found during:** Task 2 (`./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0`)
- **Issue:** `an explicit context reaches the coroutine` failed: `expected: <Test worker> but was: <Test
  worker @coroutine#2>`. Root cause: Gradle's `Test` task defaults `enableAssertions = true` (`-ea`);
  kotlinx-coroutines' debug agent auto-enables whenever assertions are on and renames the currently-running
  thread to append `@coroutine#N` for the duration of a coroutine body -- unrelated to whether the block
  actually switched threads (`Dispatchers.Unconfined` really did keep it on the calling thread; only the
  `Thread.getName()` string changed).
- **Fix:** Added `systemProperty("kotlinx.coroutines.debug", "off")` to `kettle-coroutines-runtime`'s
  `tasks.test` block -- an explicit, documented kotlinx override that disables the debug agent regardless of
  `-ea`, leaving the assertion's actual same-thread claim intact and provably correct.
- **Files modified:** `kettle-coroutines-runtime/build.gradle.kts`
- **Verification:** Both legs re-run green afterward, 16/16 tests, 0 failures/skips each leg.
- **Committed in:** `e76fee4b` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 bug fix, environmental to the test harness, zero production-code behavior change).
**Impact on plan:** No scope creep -- the fix stayed inside `build.gradle.kts`, already one of this plan's
own declared `files_modified`, and only affects test-JVM configuration, not the shipped bridge/wrapper code.

## New Findings (for 66-02/66-03 to carry forward)

- **kotlinx.coroutines' debug agent auto-enables under `-ea` and renames the running thread for a
  coroutine's duration.** Not one of `66-RESEARCH.md`'s disclosed shapes. Now suppressed at the
  `kettle-coroutines-runtime` test-task level (`kotlinx.coroutines.debug=off`); any future test elsewhere in
  the tree asserting on `Thread.currentThread.getName()` inside a coroutine body should be aware of this if
  its own test task's assertions default to on.
- `Job.start()` -- used by the `CoroutineStart.LAZY` test -- IS a real member of the derived `Job` trait
  (the plan's own documented compile-failure fallback for a missing `start()` member was never triggered).

## Issues Encountered
None beyond the one deviation above, which was fixed within the task's own execution.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `ReverseSuspendBlock`, `launch`, `async`, and the shared `TestCoroutines` helpers are all committed and
  green on both legs -- 66-02 (multi-step chaining generalization) can build directly on this plan's own
  `TestCoroutines` object and the Pattern-3-shaped inline test bodies here as its own starting point.
- `kettle-runtime/`, `kettle-mapper/`, `kettle-tasty-emitter/`, `kettle-consumer/`, and
  `.planning/REQUIREMENTS.md` are byte-unchanged across both of this plan's commits (`git diff --stat
  HEAD~2` against all four paths is empty) -- frozen-boundary and no-premature-tick obligations both held.
- COROUTINES-03 intentionally NOT ticked in REQUIREMENTS.md, per this plan's own explicit instruction (66-03
  ticks it, after the closing gate).

---
*Phase: 66-launch-async-reverse-bridge*
*Completed: 2026-09-30*

## Self-Check: PASSED

All 5 key files confirmed present on disk; both task commits (`08c63508`, `e76fee4b`) confirmed in `git log`.
