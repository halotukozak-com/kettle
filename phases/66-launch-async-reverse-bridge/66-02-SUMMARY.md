---
phase: 66-launch-async-reverse-bridge
plan: 02
subsystem: coroutines
tags: [kotlin-interop, coroutines, cps-bridge, kotlinx-coroutines, scala3]

requires:
  - phase: 66-launch-async-reverse-bridge
    provides: "66-01's ReverseSuspendBlock[T]/CoroutineScope.launch/.async wrappers and TestCoroutines
      shared test helpers (freshScope/delay/awaitValue/awaitCompletion)"
provides:
  - "suspendThen[A, T], a generic, stdlib-only continuation-chaining helper generalizing 66-RESEARCH.md's
    hand-built Pattern 3 fix -- lets a Scala-authored launch/async block do a suspend call followed by more
    work (including further suspend calls), composing to N steps by nesting"
affects: [66-03-closing-gate]

tech-stack:
  added: []
  patterns:
    - "suspendThen[A, T] builds one intermediate kotlin.coroutines.Continuation[A] per chained step: a
      Result.Failure resumes the outer continuation unchanged; a value runs andThen and forwards its
      outcome (value, suspension sentinel, or a caught throw turned into kotlin.Result.Failure via
      kotlin.ResultKt.createFailure) -- the outer continuation is never handed directly into the inner call"
    - "A call that completes synchronously (no suspension) runs andThen inline in the same invocation,
      skipping step-continuation construction entirely -- proven via a CompletableDeferred fast path"

key-files:
  created:
    - kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/SuspendChain.scala
    - kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/SuspendChainTest.scala
  modified: []

key-decisions:
  - "kotlin.ResultKt.createFailure was visible to scalac on both legs on the first attempt -- the plan's
    own documented new Result.Failure(e) fallback was never needed"
  - "call(using step) typechecked directly with no asInstanceOf cast -- the plan's own documented
    variance-alias fallback was never needed, matching 66-01's own experience with ReverseSuspendBlock/
    the launch/async wrappers"
  - "One primitive only (suspendThen), composing purely by nesting for N-step chains -- no monadic sugar,
    no trampolining, per the plan's own explicit scope decision (research Open Question 2); 66-03 is
    where any such sugar would be disclosed, not built here"

patterns-established:
  - "suspendThen[A, T] as the one reusable primitive for multi-step reverse-bridge blocks -- replaces
    hand-writing a fresh intermediate Continuation at every multi-step call site"

requirements-completed: []

duration: 12min
completed: 2026-09-30
---

# Phase 66 Plan 02: suspendThen Continuation Chaining Summary

**A generic, stdlib-only `suspendThen[A, T]` helper in `kettle-coroutines-runtime` generalizes research's
hand-built intermediate-continuation fix, letting Scala-authored `launch`/`async` blocks chain a suspend
call into further work (including more suspend calls, by nesting) without a hand-written `Continuation` at
every call site.**

## Performance

- **Duration:** ~12 min (RED to GREEN)
- **Started:** 2026-09-30T15:47:00Z (approx, first commit 17:56:58+02:00 local)
- **Completed:** 2026-09-30T15:59:00Z (approx, second commit 17:59:xx+02:00 local)
- **Tasks:** 2
- **Files modified:** 2 (1 new test file, 1 new production file)

## Accomplishments

- `suspendThen[A, T](call)(andThen)(using outer: Continuation[T])` implemented exactly as the plan's own
  design specified, first-attempt compile clean on both legs -- no fallback cast or `new
  kotlin.Result.Failure(e)` substitution was needed.
- The exact `ClassCastException` shape research measured (a `Unit`-resuming call followed by a
  differently-typed follow-up result) is now a permanent, passing regression test
  (`SuspendChainTest`), alongside N=3-step nesting, awaiting another bridged `Deferred`, an
  already-completed fast path, and a failure-after-suspension case.
- All 22 tests green on both Scala legs (LTS 3.3.8, latest 3.9.0): 6 new `SuspendChainTest` + 8
  `ReverseBridgeTest` + 4 `CoroutineTypesTest` + 4 `DispatchersTest`, zero failures/skips, zero
  regression to 66-01's own suite.
- `SuspendChain.scala` contains zero `kotlinx` reference, confirmed both by source grep and a real
  `javap -c -p` bytecode scan across all three emitted classes
  (`SuspendChain$package$$anon$1.class`, `SuspendChain$package$.class`, `SuspendChain$package.class`).

## Task Commits

1. **Task 1: RED -- multi-step chaining regression tests** - `09fef43a` (test)
2. **Task 2: GREEN -- suspendThen (stdlib-only), both Scala legs** - `73df9d84` (feat)

**Plan metadata:** _pending -- see final commit below_

## RED Error Lines (Task 1)

`./gradlew --offline :kettle-coroutines-runtime:compileTestScala` failed (exit 1) with exactly 7 errors, all
`Not found: suspendThen`:

```
[Error] .../SuspendChainTest.scala:17:7: Not found: suspendThen
[Error] .../SuspendChainTest.scala:24:7: Not found: suspendThen
[Error] .../SuspendChainTest.scala:33:42: Not found: suspendThen
[Error] .../SuspendChainTest.scala:34:42: Not found: suspendThen
[Error] .../SuspendChainTest.scala:41:7: Not found: suspendThen
[Error] .../SuspendChainTest.scala:48:7: Not found: suspendThen
[Error] .../SuspendChainTest.scala:56:39: Not found: suspendThen
```

No independent test bug -- every error names the not-yet-existing symbol directly.

## Both Legs' Per-Class JUnit Counts (Task 2, GREEN)

| Class | 3.9.0 (latest) | 3.3.8 (LTS) |
|---|---|---|
| SuspendChainTest | tests=6 failures=0 errors=0 skipped=0 | tests=6 failures=0 errors=0 skipped=0 |
| ReverseBridgeTest | tests=8 failures=0 errors=0 skipped=0 | tests=8 failures=0 errors=0 skipped=0 |
| CoroutineTypesTest | tests=4 failures=0 errors=0 skipped=0 | tests=4 failures=0 errors=0 skipped=0 |
| DispatchersTest | tests=4 failures=0 errors=0 skipped=0 | tests=4 failures=0 errors=0 skipped=0 |

## Measured: resume thread

A temporary `println(s"andThen thread: ${Thread.currentThread.getName}")` was added inside the first
`SuspendChainTest` case's `andThen` lambda (the `delay(10)` then differently-typed-result case), run via
`./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0 --tests
"dev.kettle.coroutines.SuspendChainTest" -i`, then removed before committing (confirmed by `git diff`
against the RED commit showing zero diff, and `grep -q "andThen thread"` returning empty in the committed
file). Observed, verbatim:

```
andThen thread: kotlinx.coroutines.DefaultExecutor
```

Matches the plan's own expected reasoning exactly: `delay`'s non-intercepted resume path re-enters the
step's `resumeWith` on kotlinx's own `DefaultExecutor` thread rather than a `DefaultDispatcher-worker` --
chained steps built by `suspendThen` are not re-dispatched through the enclosing context's interceptor.
Recorded as fact, a residual for 66-03 to disclose, not fixed here (out of this plan's own scope).

## createFailure vs Result.Failure Choice

`kotlin.ResultKt.createFailure(Throwable): Object` was visible to scalac and used exactly as written in the
plan on the first attempt, on both legs -- the plan's own documented `new kotlin.Result.Failure(e)`
fallback was never triggered.

## javap kotlinx Counts

```
$ grep -c kotlinx kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/SuspendChain.scala
0
$ javap -c -p .../SuspendChain\$package\$\$anon\$1.class | grep -c kotlinx
0
$ javap -c -p .../SuspendChain\$package\$.class | grep -c kotlinx
0
$ javap -c -p .../SuspendChain\$package.class | grep -c kotlinx
0
```

## Files Created/Modified
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/SuspendChain.scala` - generic
  `suspendThen[A, T]` continuation-chaining helper, stdlib-only
- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/SuspendChainTest.scala` - 6 real-JVM
  regression cases (differently-typed follow-up, N=3 nesting, await-another-Deferred, fast path,
  failure-after-suspension, launch variant)

## Decisions Made
- Kept the plan's literal design and both proposed fallbacks (variance-alias cast,
  `new kotlin.Result.Failure(e)`) were checked for but never needed -- `call(using step)` and
  `kotlin.ResultKt.createFailure` both compiled and resolved on the first attempt on both legs.
- No helper was missing from `TestCoroutines` -- 66-01's own `freshScope`/`delay`/`awaitValue`/
  `awaitCompletion` covered every need this plan's tests had; nothing was added privately to
  `SuspendChainTest`.

## Deviations from Plan

None - plan executed exactly as written. Both documented fallback contingencies (a possible
`asInstanceOf[Continuation[A]]` cast for `call(using step)`, and a possible `new
kotlin.Result.Failure(e)` substitution for `kotlin.ResultKt.createFailure`) were checked and never
triggered -- the design compiled and ran correctly as specified on the first attempt, both Scala legs.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `suspendThen[A, T]` is committed, green on both legs, and proven for N=2 and N=3-step nesting,
  await-another-Deferred, an already-completed fast path, and failure-after-suspension -- 66-03 (the
  closing plan) can build directly on this and 66-01's own `ReverseSuspendBlock`/`launch`/`async`/
  `TestCoroutines`.
- `kettle-runtime/`, `kettle-mapper/`, `kettle-tasty-emitter/`, `kettle-consumer/`, and
  `.planning/REQUIREMENTS.md` are byte-unchanged across both of this plan's own commits (`git diff --stat
  HEAD~2` against all four paths, plus 66-01's own `ReverseSuspendBlock.scala`/`Builders.scala`, is empty)
  -- frozen-boundary discipline held.
- The "Measured: resume thread" finding (`kotlinx.coroutines.DefaultExecutor`, not a
  `DefaultDispatcher-worker`, runs a chained step's `andThen`) is a genuine, disclosed residual: chained
  steps are not re-dispatched through the enclosing context's interceptor. Carried forward for 66-03 to
  disclose as a named residual, not silently assumed away.
- COROUTINES-03 intentionally NOT ticked in REQUIREMENTS.md, per this plan's own explicit instruction
  (66-03 ticks it, after the closing gate).

---
*Phase: 66-launch-async-reverse-bridge*
*Completed: 2026-09-30*

## Self-Check: PASSED

Both key files confirmed present on disk; both task commits (`09fef43a`, `73df9d84`) confirmed in `git
log`.
