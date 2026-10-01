# Phase 68: Structured Concurrency & Cancellation - Context

**Gathered:** 2026-10-01
**Status:** Ready for planning

<domain>
## Phase Boundary

Prove real, JVM-executed parent-cancels-child structured-concurrency and cancellation propagation through
`kettle-coroutines-runtime`'s own bridge (Phases 65-67's `launch`/`async`/`Flow` mechanism), including correct
`CancellationException` handling distinct from ordinary failure, and correct dispatcher-hop thread affinity.
This is a verification/hardening phase over the ALREADY-BUILT bridge — no new builder/collector mechanism, no
new module.

### Honest scoping: partial ground truth, one real known risk

Phase 64's own ground-truth spike (`64-RESEARCH.md` §"Job-cancellation round-trip") already proved the
SIMPLEST case: a bare `.cancel()` call on a real `Job` correctly and immediately throws `CancellationException`
into the coroutine's own `delay()` suspension point (`evidence/64-03-job-cancellation-proof.txt`, real JVM,
0.57s wall-clock vs. a 30s delay) — this directly backs SC1's basic mechanism. It did NOT measure SC2 (whether
this project's OWN Scala-side bridge code silently swallows `CancellationException` on its way through) or SC3
(dispatcher-hop thread affinity) at all — those need fresh, real measurement this phase.

**A concrete, already-visible risk for SC2, found by inspection (not yet measured) that research must resolve
first:** `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/SuspendChain.scala`'s `suspendThen`
wraps `andThen(...)` in `scala.util.Try(...)` (`case Failure(e) => outer.resumeWith(kotlin.ResultKt.createFailure(e))`).
Scala's `Try` catches every `NonFatal` exception by default. Kotlin's `kotlinx.coroutines.CancellationException`
extends `IllegalStateException` (an ordinary `RuntimeException`), which IS `NonFatal` under Scala's own
classification — meaning `Try` would catch it exactly like any other failure UNLESS something upstream already
intercepts/rethrows it first. `kettle-runtime`'s own `FutureContinuation.resumeWith` (the OTHER place a failure
can arrive) pattern-matches `Result.Failure` (Kotlin's own success/failure boxing) BEFORE anything Scala-side
ever runs `Try` — so the real question is which of these two paths a cancellation actually travels through in
practice, and whether either one needs a `CancellationException`-specific carve-out. Research must build a
real fixture and MEASURE this, not assume either outcome.

</domain>

<decisions>
## Implementation Decisions

### Scope
- Reuse `kettle-coroutines-runtime`'s existing `launch`/`async`/`Job`/`Deferred`/`CoroutineScope`/`Dispatchers`
  bridge (Phases 65-66) and `FutureContinuation`/`Continuation`/`suspendThen` (kettle-runtime + Phase 66) as
  the mechanism under test — this phase does not add a new bridge shape, it proves the EXISTING one handles
  cancellation and dispatcher-hops correctly, and fixes it if research finds it does not.
- If research confirms `Try`'s `NonFatal` catch genuinely swallows/miscategorizes `CancellationException`
  somewhere in the existing bridge, fixing that IS in scope (a real correctness bug in already-shipped code,
  not a residual to merely disclose) — mirrors this milestone's own "widen scope when a real measured gap
  undermines the phase's own success criteria" pattern (Phase 62.1's compareTo, Phase 65's @JvmStatic). Bring
  a concrete AskUserQuestion-worthy decision back to the user only if the fix would need to touch
  `kettle-runtime`'s own frozen `FutureContinuation.scala`/`Continuation.scala` (breaking prior phases'
  "byte-unchanged" frozen-boundary claims) — a fix confined to `kettle-coroutines-runtime`'s own files is a
  normal in-scope bug fix, not a scope-widening decision.

### Claude's Discretion
- Exact fixture shape (which builder/collector combination proves parent-cancels-child, which Scala-side
  error-handling path(s) to specifically exercise for SC2, which dispatcher pair to use for SC3's thread-
  affinity assertion) is research's own finding, informed by what's already proven vs. still open per the
  Domain section above.
- Whether SC2's proof needs one fixture or several (to cover both the `resumeWith`-level Result.Failure path
  AND the `Try`-wrapped `suspendThen` path, if both turn out to be real distinct code paths a cancellation can
  travel through) is a research question.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/{Builders,ReverseSuspendBlock,SuspendChain,
  TestCoroutines}.scala` — the launch/async bridge and test helpers this phase's fixtures build on.
- `kettle-runtime/src/main/scala/dev/kettle/runtime/{Continuation,FutureContinuation}.scala` — read in full;
  do NOT modify unless research finds a genuine bug here specifically (see Decisions).
- `.planning/phases/64-coroutines-ground-truth-spike/64-RESEARCH.md` §"Job-cancellation round-trip" and
  `evidence/64-03-*` — the existing real cancellation proof to build on for SC1, not re-derive.

### Established Patterns
- This milestone's own repeated discipline: measure real ABI/behavior via a live, executed spike BEFORE
  designing a fix or writing a fixture (Phase 66's own prototype-then-generalize pattern, Phase 67's real
  `javap`+spike measurement).
- The "widen scope when research finds a real bug undermining literal success criteria, present via
  AskUserQuestion only when the fix crosses a frozen module boundary" pattern established across 62.1/65/68
  (this phase).

### Integration Points
- `kettle-coroutines-runtime` — this phase's own fixtures and any bug fix land here.
- `kettle-runtime`'s `FutureContinuation`/`Continuation` — read-only reference unless a real bug is found
  there specifically.

</code_context>

<specifics>
## Specific Ideas

- Ground every claim in real measurement, per this milestone's own established discipline — the
  `Try`/`NonFatal` risk above is a hypothesis from code inspection, not yet a measured fact; research must
  build a real, executed fixture (cancel a real Job whose coroutine is mid-`suspendThen` chain, or mid a
  Scala-side `recover`/`transform` on the resulting `Future`) and observe what actually happens, before any
  fix is designed.
- SC1/SC2/SC3 all require real JVM execution, not just typechecking — matching this milestone's consistent
  convention.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. The full milestone acceptance proof (Phase 69) is explicitly NOT
this phase's concern.

</deferred>
