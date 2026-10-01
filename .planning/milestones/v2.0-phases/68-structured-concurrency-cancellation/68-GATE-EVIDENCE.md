# Phase 68 Gate Evidence — Structured Concurrency & Cancellation

**Date measured:** 2026-10-01
**Requirement:** COROUTINES-05
**68-01 commit hashes:** `7afa0c6b` (test(68-01): add permanent real-JVM cancellation and dispatcher-hop tests), `442c382a` (docs(68-01): add plan summary)
**68-02 commit hashes (this plan, Task 1):** `20b35c46` (docs(68-02): frozen boundary and targeted both-legs evidence)

**Status: Blanket gate: PASS**

(One of the three permitted status lines per this plan's own template — "Blanket gate: PASS",
"Blanket gate: FAIL (narrow verdict rule applied)", or "Blanket gate: PENDING (environmental: Maven Central
429, no leg could even attempt the SC-critical classes)". The measured outcome for this plan is the first:
both legs of `./scripts/blanket-gate.sh` ran to a clean `OVERALL: PASS` on the first attempt — no retry was
needed, and the historical Maven Central 429 condition that blocked every other v2.0 closing plan's gate
this session did not recur.)

**Chosen verdict rule, quoted verbatim from this plan's own `<objective>`:**

> Verdict rule chosen for this phase, and why (document this exact reasoning in 68-GATE-EVIDENCE.md): this
> phase adopts the NARROWER verdict rule established by Phases 62.1/62.2/63 -- the blanket gate's own OVERALL
> exit may be FAIL, and COROUTINES-05 can still be validly ticked, PROVIDED every one of this phase's own
> SC-critical test classes (CancellationTest, plus the pre-existing ReverseBridgeTest/SuspendChainTest/
> DispatchersTest/CoroutineTypesTest/FlowCollectorTest/FlowOperatorTest/FlowReifiedNegativeControlTest, none
> of which this phase modified but all of which must stay green since they share the module) are confirmed
> green with ZERO failures/skips on BOTH Scala legs, AND every other gate failure is independently classified
> as pre-existing/environmental (the same Maven Central 429 condition Phases 62.1/62.2/63/65/66/67 have all
> independently hit) or attributable to a foreign, concurrently-landed commit -- never a Phase 68 FAIL. This
> is the correct rule for THIS phase (not the "full gate must pass" rule Phases 65/66/67 used) because Phase
> 68's own real, measured engineering footprint is a single, surgical, test-only addition with zero
> production surface at all -- structurally identical in shape to 62.1/62.2/63's own narrow, surgical changes,
> not to 65/66/67's own broad new-bridge-mechanism builds where full-gate confidence carried more weight. Do
> not use the 65/66/67 "full gate must pass" rule for this phase's own tick decision.

As measured, this phase did not even need to invoke the narrow rule's own FAIL-tolerance clause — the gate's
OVERALL exit itself was PASS on both legs, a strictly stronger result than the rule requires. The rule is
still stated here in full per this plan's own explicit instruction, since it was the rule chosen and
plan-checker-approved BEFORE this measurement was known.

**Phase 65/66/67's own current gate status (named explicitly, not silently assumed resolved):** As of this
measurement, `REQUIREMENTS.md`'s own Traceability table still records `COROUTINES-02 | Phase 65 | Pending`,
`COROUTINES-03 | Phase 66 | Pending`, `COROUTINES-04 | Phase 67 | Pending`. `ROADMAP.md`'s own Progress
narrative (as of the 62.2 close) records: Phase 65 ENGINEERING COMPLETE 2026-09-30 (3/4 plans, blanket gate
PENDING, environmental Maven Central 429); Phase 66 ENGINEERING COMPLETE 2026-09-30 (2/3 plans, blanket gate
PENDING, same environmental condition); Phase 67 ENGINEERING COMPLETE 2026-09-30 (2/3 plans — 67-03's own
Task 1/Task 2 done, SC1-SC3 PASS on targeted both-legs offline runs via `67-GATE-EVIDENCE.md`, blanket gate
PENDING, same environmental condition). None of the three phases' own closing gates are recorded as resolved
by this measurement — this plan's own clean gate run does not retroactively resolve Phase 65/66/67's own
still-open PENDING status, since each of their own closing plans must independently re-run and record its
own gate. This plan's own engineering dependency is on Phase 67's ENGINEERING (the Flow/FlowCollector
mechanism, already committed and green on targeted runs, reconfirmed again by this plan's own both-legs run
above), not on Phase 67's own bookkeeping tick.

---

## SC1 — parent-cancels-child, real JVM

> ROADMAP SC1 (verbatim): "Cancelling a parent `Job` from Scala causes a real running child coroutine to
> observe `CancellationException` and stop, verified via real JVM execution, not a typecheck."

Evidence: `CancellationTest`'s exception-class-hierarchy case
(`a real cancellation delivers JobCancellationException extending java-util-concurrent CancellationException`)
cancels a real `Job` created via the project's own `launch()` wrapper (`freshScope().launch() { delay(5000)
... }`), captures the real thrown cause via `job.invokeOnCompletion(cause => captured.set(cause))`, and
asserts both the exact runtime class name (`kotlinx.coroutines.JobCancellationException`) and the
`java.util.concurrent.CancellationException` supertype relationship — not a typecheck, a real captured
exception instance from a real cancelled `Job`.

The SC1-labeled timing case (`SC1 -- cancelling a Job through the project's own launch wrapper stops a
running child fast`) starts a child mid-`delay(30000)` (a 30-second real delay), calls `job.cancel()`,
measures real wall-clock elapsed time via `System.nanoTime()`, and asserts both `job.isCancelled` and
`elapsedMillis < 5000L` — proving the real child actually stops fast rather than running to its full 30s
delay.

Both legs: `CancellationTest` 6/6 tests, 0 failures, 0 skipped (both the blanket-gate's own both-leg kept
worktrees and this plan's Task 1 targeted both-legs `--rerun-tasks` run independently confirm this).

### Verdict: PASS

---

## SC2 — CancellationException not swallowed by any generic bridge error path

> ROADMAP SC2 (verbatim): "`CancellationException` is not swallowed by any generic Scala-side
> error-handling path (`recover`/`transform`) in the bridge — verified by a dedicated cancellation-path
> fixture distinct from the success/failure fixtures."

Forward-bridge case (`SC2 forward bridge -- recover and transform see the real cancellation distinctly from
an ordinary failure`): a real `Deferred<Integer>` mid-`delay(30000)` is bridged via
`Future.fromSuspend[Integer](deferred.await())`, then `.recover { case e: CancellationException => ... }`
and `.transform { ... }` are both exercised against the SAME future after `deferred.cancel()`. Both paths
correctly observe the real `JobCancellationException` DISTINCTLY — `recover`'s type-specific case matches it
by its real concrete exception class (not absorbed into a generic success value), and `transform`'s
`Failure(e)` branch sees `e.getClass.getSimpleName == "JobCancellationException"`, never silently treated as
an ordinary completed value.

Reverse-bridge case (`SC2 reverse bridge -- suspendThen mid-chain cancellation is not swallowed by Try`): a
`suspendThen[Unit, Integer](delay(30000))(_ => Integer.valueOf(99))` chain is cancelled mid-suspension;
`awaitValue(deferred)` (built on `Await.result`) is asserted to throw exactly
`java.util.concurrent.CancellationException`, concrete runtime class `kotlinx.coroutines.JobCancellationException`
— the reverse bridge's own internal `Try(...)` wrapping never converts this into an ordinary failed/successful
value, it genuinely propagates as a thrown cancellation.

Disclosed non-bug demonstration (`disclosed non-bug -- a generic NonFatal recover genuinely absorbs a real
cancellation, inherent to Future`): a deliberately GENERIC `.recover { case NonFatal(_) => ... }` (not
type-specific to `CancellationException`) DOES absorb the real cancellation into an ordinary recovered value
(`Integer.valueOf(-1)`). This is explicitly NOT counted against this SC2 verdict — it documents an inherent,
general `scala.concurrent.Future` fact (any `NonFatal` catch-all absorbs ANY throwable, cancellation
included — this is `scala.concurrent.Future`'s own documented semantics, not a Kettle bridge defect), kept
as a permanent, clearly-labeled fact rather than a regression guard. SC2's own text requires only that the
bridge's OWN mechanism (not a caller's own deliberately-broad generic catch) does not silently swallow
cancellation — which the type-specific `recover`/`transform`/`suspendThen` cases above independently prove.

Both legs: `CancellationTest`'s SC2-labeled and non-bug-labeled cases all green (part of the same 6/6, 0
failures, 0 skipped total), both the blanket-gate's kept worktrees and Task 1's targeted run.

### Verdict: PASS

---

## SC3 — dispatcher-hop thread affinity

> ROADMAP SC3 (verbatim): "A dispatcher-hop fixture (`withContext(Dispatchers.Default) { ... }` called from
> Scala) asserts which thread resumes the continuation, not only the result value."

Evidence: `SC3 -- withContext Dispatchers-Default resumes the continuation on a real different named
thread` captures `Thread.currentThread.getName` BEFORE the `withContext` call (`threadBefore`, inside a
`Dispatchers.Unconfined`-launched outer coroutine, equal to the real calling thread) and again INSIDE the
`ReverseSuspendBlock` body passed to `BuildersKt.withContext(Dispatchers.Default, innerBlock, ...)`
(`threadInside`). The test asserts `threadInside.get().startsWith("DefaultDispatcher-worker-")` — a real,
named kotlinx-coroutines default-dispatcher worker thread, not a mock or synthetic name — and
`assertNotEquals(threadBefore.get(), threadInside.get())`, proving the continuation genuinely resumed on a
DIFFERENT, real thread, not merely that the computed value was correct.

Both legs: this case is part of the same green `CancellationTest` 6/6, 0 failures, 0 skipped total, both the
blanket-gate's kept worktrees and Task 1's targeted run.

### Verdict: PASS

---

## Mechanism summary

Zero production code was changed anywhere in the repository across the whole phase (both 68-01 and 68-02 —
see Frozen boundary section below). The existing `launch`/`async`/`suspendThen`/`Future.fromSuspend` bridge,
built in Phases 65-66 and unmodified since, already correctly threads real cancellation end-to-end in both
directions: a `Job.cancel()` call genuinely interrupts a real running suspended child (SC1); the forward
bridge's `Future.fromSuspend` plus ordinary `.recover`/`.transform` combinators, and the reverse bridge's
`suspendThen`, both deliver the real, concrete `kotlinx.coroutines.JobCancellationException` distinctly from
an ordinary failure value, with neither of the bridge's own two `Try(...)` sites ever actually reached by a
real async cancellation (SC2); `withContext(Dispatchers.Default) { ... }` composes with the existing
`ReverseSuspendBlock` plus an explicit `Continuation` convention and resumes on a real, different, named
`DefaultDispatcher-worker-*` thread — zero new bridge class, zero new mechanism (SC3). This phase's own real
engineering output is exactly one new permanent test file proving all of the above was already true.

---

## Gate

**Blanket gate (full, both legs, first attempt, no retry needed):**
```
==================== BLANKET GATE SUMMARY ====================
head=20b35c46926ea20587edb96bdf63b63e2b145575
args=check --rerun-tasks --max-workers=5
leg=lts     scala=3.3.8     verdict=PASS duration=01:00:11 start=2026-09-30T23:01:37Z end=2026-10-01T00:01:48Z
leg=latest  scala=3.9.0  verdict=PASS duration=01:02:02 start=2026-09-30T23:01:37Z end=2026-10-01T00:03:39Z
wall-clock-both-legs=01:02:02
OVERALL: PASS
==============================================================
```
Full detail: `evidence/68-02-blanket-gate.txt`. SC-critical class per-class JUnit XML confirmed from BOTH
kept worktrees independently (`.gate-worktrees/lts`, `.gate-worktrees/latest`, both read before removal):
`CancellationTest`/`ReverseBridgeTest`/`SuspendChainTest`/`DispatchersTest`/`CoroutineTypesTest`/
`FlowCollectorTest`/`FlowOperatorTest`/`FlowReifiedNegativeControlTest` all 0 failures/0 skipped/0 errors,
both legs (16/16 leg-class combinations).

**Task 1's own targeted both-legs results** (`evidence/68-02-frozen-boundary.txt`, run earlier the same
session, `./gradlew --offline :kettle-runtime:check :kettle-coroutines-runtime:check --rerun-tasks`): the
same eight classes, same 0/0/0 outcome both legs (3.9.0 and 3.3.8), PLUS `kettle-runtime`'s own
`CoroutineSuspendedIdentityTest`/`DoubleResumeWithTest`/`FutureContinuationOutcomesTest` all green (19/0/0
total, both legs) — confirming zero regression in `kettle-runtime`'s own pre-existing test suite as well.

The narrow verdict rule's conditions were met, with margin to spare: not only are all SC-critical classes
green both legs (the rule's minimum bar), but the gate's own overall exit is also clean PASS on both legs —
a result stronger than the rule requires, and distinct from every other v2.0 closing plan this session.

---

## Frozen boundary

From `evidence/68-02-frozen-boundary.txt` (whole-phase range, BASE=`4f2056ad` "docs(68): create phase plan"
to HEAD): commit log shows exactly two commits in range, both 68-01's own (`7afa0c6b`, `442c382a`) — zero
foreign commits landed in this range. `git diff --stat BASE..HEAD -- ':!.planning'` shows EXACTLY one file:
`kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CancellationTest.scala`, new, 117
insertions. `kettle-runtime/`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`,
`kettle-consumer/src/main`, `kettle-coroutines-runtime/src/main`, and
`kettle-coroutines-runtime/build.gradle.kts` are ALL byte-unchanged (empty diffs) across the entire range.
`./gradlew --offline :kettle-runtime:checkRuntimePurity` reconfirmed `BUILD SUCCESSFUL`. No foreign commits
to disclose — this plan's own gate run (Task 2) added no new commits to the repository's `master` branch
before this evidence was written (the gate itself runs in ephemeral worktrees, never touching `master`).

---

## New findings

None beyond what 68-01-SUMMARY.md already recorded: the one disclosed test-authoring deviation (an implicit
`ExecutionContext` the plan's own embedded code sample omitted, fixed by adding
`private given ExecutionContext = ExecutionContext.global` — a test-authoring fix, not a production or
research finding). No new findings surfaced during this closing plan's own frozen-boundary or gate work.

---

## What this phase did NOT do

- No production code change anywhere in the repository (confirmed independently by both 68-01's own
  per-plan frozen boundary and this plan's own whole-phase-range frozen boundary).
- No new bridge mechanism — `withContext`, `launch`, `async`, `suspendThen`, and `Future.fromSuspend` are all
  Phases 65-66's own pre-existing symbols, composed, not extended or modified.
- No milestone-acceptance proof — that is Phase 69's own scope (COROUTINES-06), not this phase's.
- No Flow-specific cancellation fixture (a `FlowCollector.emit` body that suspends and gets cancelled
  mid-suspension) — research's own first open question, explicitly out of ROADMAP's literal Phase 68 scope
  (which names only `launch`/`async`/dispatcher-hop, not `Flow`), disclosed below as a structurally-open,
  not-independently-measured residual rather than silently fixed or dropped.

---

## Structurally open

1. **Scala-authored `FlowCollector.emit` cancellation mid-suspension** — research's own first open question:
   whether a Scala-authored `FlowCollector<T>.emit` body that genuinely suspends AND gets cancelled
   mid-suspension behaves identically to the `launch`/`async`/`withContext` cases this phase did measure.
   NOT independently re-verified this phase — out of ROADMAP's own literal Phase 68 scope (SC1-SC3 name only
   `launch`/`async`/`withContext`, not `Flow`). A candidate follow-on for whichever phase next touches
   `FlowCollector`, not a Phase 68 blocker.
2. **Pre-first-suspension-point cancellation** — research's own second open question: whether a coroutine
   cancelled BEFORE its first suspension point is also correctly handled by `Future.fromSuspend`'s own
   top-level `Try(call)`. Very likely safe on ordinary Scala `Try` semantics (any thrown exception, including
   a pre-suspension cancellation check, is caught and converted to a failed `Future` the same way any other
   synchronous throw would be) but NOT independently measured by a dedicated real-JVM test this phase.
3. No further residuals beyond these two — 68-01-SUMMARY.md recorded no other open items.

---

## Bookkeeping call

> COROUTINES-05 (verbatim, `REQUIREMENTS.md`): "Structured concurrency and cancellation propagate correctly
> end-to-end — a real, JVM-executed parent-cancels-child proof (not just typechecked), including correct
> `CancellationException` propagation (not silently swallowed by a generic error path)."

**TICK.** SC1, SC2, and SC3 are all measured PASS under the narrow verdict rule — every SC-critical test
class (`CancellationTest` plus the seven pre-existing coroutines-runtime classes) is confirmed green with
zero failures/skips on both Scala legs, AND the blanket gate's own overall exit is itself a clean PASS on
both legs (stronger than the rule's own minimum bar, which only requires the former). Real-JVM evidence for
all three success criteria: SC1 via a real cancelled `Job`'s captured exception class plus sub-5-second real
wall-clock stop of a 30-second delay; SC2 via both the forward bridge's `recover`/`transform` and the reverse
bridge's `suspendThen`, each independently proving the real `JobCancellationException` is delivered distinctly
from an ordinary failure, with the disclosed `NonFatal` case explicitly excluded from the verdict as an
inherent `Future` fact, not a bridge defect; SC3 via real captured thread names proving an actual
cross-thread resumption, not just a correct value. Zero production code was changed anywhere to achieve this
— the bridge built in Phases 65-66 was already correct.

**Phase 65/66/67's own current status**, stated explicitly per this plan's own instruction, not silently
assumed resolved: as of this writing, `REQUIREMENTS.md` still records `COROUTINES-02 | Phase 65 | Pending`,
`COROUTINES-03 | Phase 66 | Pending`, `COROUTINES-04 | Phase 67 | Pending`; `STATE.md`/`ROADMAP.md` record all
three as ENGINEERING COMPLETE with their own blanket gates independently PENDING (environmental Maven Central
429, confined to `kettle-gradle-plugin:test`'s nested build-tool subprocess tests) at the time of Phase
62.2's own close. This plan's own clean gate run does not retroactively resolve those three phases' own
still-open closing-gate status — each must independently re-run and record its own gate before its own
requirement can be ticked. Phase 68 depends only on Phase 67's own ENGINEERING (the Flow/FlowCollector
mechanism, reconfirmed green again by this plan's own both-legs run), not on Phase 67's own bookkeeping tick.
