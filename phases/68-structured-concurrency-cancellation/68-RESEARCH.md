# Phase 68: Structured Concurrency & Cancellation - Research

**Researched:** 2026-10-01
**Domain:** Real, JVM-measured cancellation propagation through `kettle-coroutines-runtime`'s existing
`launch`/`async`/`suspendThen`/`Future.fromSuspend` bridge; the real compiled class hierarchy of a Kotlin
coroutine cancellation exception; real dispatcher-hop thread affinity through `withContext`
**Confidence:** HIGH — every claim below is backed by a real, today-executed, both-Scala-legs (3.3.8, 3.9.0)
JUnit spike added directly to `kettle-coroutines-runtime/src/test/scala`, run via the project's own real
Gradle/scalac toolchain, plus real `javap`/reflection measurement against the actual cached
`kotlinx-coroutines-core-jvm-1.8.0.jar` (byte-identical, re-hashed, to every prior phase's own measured jar)
and the real JDK's own `java.util.concurrent.CancellationException`. The spike was deleted after measurement
(`git status --porcelain -- kettle-coroutines-runtime kettle-runtime` confirmed clean; `git diff --stat --
kettle-coroutines-runtime` confirmed empty).

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Scope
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
  affinity assertion) is research's own finding, informed by what's already proven vs. still open.
- Whether SC2's proof needs one fixture or several (to cover both the `resumeWith`-level Result.Failure path
  AND the `Try`-wrapped `suspendThen` path, if both turn out to be real distinct code paths a cancellation can
  travel through) is a research question.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope. The full milestone acceptance proof (Phase 69) is explicitly NOT
this phase's concern.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COROUTINES-05 | Structured concurrency and cancellation propagate correctly end-to-end — a real, JVM-executed parent-cancels-child proof (not just typechecked), including correct `CancellationException` propagation (not silently swallowed by a generic error path). | Fully measured this session, all three literal success criteria (SC1 parent-cancels-child through a real JVM execution; SC2 `CancellationException` NOT swallowed by any generic error path in the bridge; SC3 dispatcher-hop thread affinity), via a real, throwaway, both-Scala-legs spike (`CancellationSpikeTest.scala`, deleted after measurement). See "Summary"/"Code Examples"/"Common Pitfalls" below for the full, real evidence, and "Validation Architecture" for the planner's own Wave-0 test-file gap. |

</phase_requirements>

## Summary

CONTEXT.md flagged one concrete, unmeasured risk going into this phase: that `SuspendChain.suspendThen`'s
`scala.util.Try(andThen(...))` wrapping — combined with Scala's own `NonFatal` classification treating
`kotlinx.coroutines.CancellationException` as an ordinary catchable failure — might silently swallow or
miscategorize a real cancellation on its way through the bridge. This research built a real, six-test,
both-Scala-legs, real-JVM spike directly measuring this (and the two other ROADMAP success criteria) and
**refutes the hypothesis as a bug**: cancellation is never actually caught by either of the bridge's two
`Try(...)` call sites in practice, for a structural reason specific to how each site is written, not because
`NonFatal`'s classification of `CancellationException` is somehow different from what CONTEXT.md suspected
(that classification is, in fact, confirmed true — see below). **No code fix is needed anywhere in
`kettle-coroutines-runtime` or `kettle-runtime`; no scope-widening decision is needed for the user.**

Six things were measured for real, this session, none assumed:

1. **The real exception class hierarchy.** `kotlinx.coroutines.CancellationException` (and
   `kotlin.coroutines.cancellation.CancellationException`, confirmed via real `javap` on both jars to be the
   exact same underlying type) is a typealias for **`java.util.concurrent.CancellationException`**, which —
   real, live JDK 21 reflection, `Class.getSuperclass()` walked to `Object` — extends
   `java.lang.IllegalStateException extends java.lang.RuntimeException extends java.lang.Exception extends
   java.lang.Throwable`. `kotlinx-coroutines-core-jvm-1.8.0` itself ships **no class literally named
   `CancellationException`** — real `unzip -l` on the jar shows only `JobCancellationException` and
   `TimeoutCancellationException`, both `extends java.util.concurrent.CancellationException` (real `javap`).
   **The exact real exception object delivered into a real cancelled `delay()` suspension, captured via
   `Job.invokeOnCompletion`, is `kotlinx.coroutines.JobCancellationException`** — confirmed, not assumed:
   `captured.getClass.getName == "kotlinx.coroutines.JobCancellationException"`, full measured superclass
   chain: `JobCancellationException -> java.util.concurrent.CancellationException ->
   java.lang.IllegalStateException -> java.lang.RuntimeException -> java.lang.Exception -> java.lang.Throwable
   -> java.lang.Object`. CONTEXT.md's own risk description ("extends `IllegalStateException`, an ordinary
   `RuntimeException`, which IS `NonFatal`") is **confirmed true as a classification fact** — `NonFatal`
   genuinely would catch this exception if a generic `catch`/`Try`/`recover` ever actually received it
   synchronously. What CONTEXT.md could not have known without measurement is *whether the bridge's own code
   ever hands it to `Try` in the first place* — see finding 2.
2. **Neither of the bridge's two `Try(...)` call sites actually intercepts a real cancellation, in either
   direction, measured end-to-end.** `grep -rn "recover\|\.transform\b\|catch\b\|NonFatal"
   kettle-coroutines-runtime/src/main/scala kettle-runtime/src/main/scala` returns **zero hits** — the bridge's
   own production code contains no generic Scala-side error-handling combinator at all, only two raw
   `scala.util.Try(...)` calls: `FutureContinuation.scala:45` (`Future.fromSuspend`'s `Try(call)`, wrapping the
   synchronous first invocation of a suspend body) and `SuspendChain.scala:21` (`suspendThen`'s
   `Try(andThen(...))`, wrapping only the follow-up step). **Both of the Kotlin-side resumption paths that
   actually deliver an async cancellation — `FutureContinuation.resumeWith`'s `case failure: Result.Failure =>
   complete(Failure(failure.exception))` and `suspendThen`'s own intermediate `step.resumeWith`'s `case
   failure: kotlin.Result.Failure => outer.resumeWith(failure)` — are direct pattern matches on Kotlin's
   `Result.Failure` box, which run BEFORE either `Try` and bypass it entirely for this exact, real, measured
   shape.** A real, live, both-legs-green spike (`suspendThen mid-chain cancellation...not swallowed`) proves
   this for the `suspendThen` path specifically: `Await.result` on the resulting `Deferred`'s `Future` rethrows
   the exact real `kotlinx.coroutines.JobCancellationException`, not a masked/generic failure.
3. **`Future.fromSuspend(deferred.await()).recover { case e: java.util.concurrent.CancellationException => ... }`
   and `.transform { case Failure(e) => ... }` both correctly distinguish the real cancellation from an
   ordinary failure, real JVM, both legs.** Measured output: `recover() result:
   RECOVERED-DISTINCT:JobCancellationException`; `transform() result:
   TRANSFORM-FAILURE:JobCancellationException` — the FORWARD bridge (`FutureContinuation.resumeWith`) hands the
   real, unmodified, type-intact exception object all the way to ordinary Scala `Future` combinators.
4. **A genuinely real, but NOT bridge-internal, version of the named risk DOES exist and was measured
   directly, to give the planner the real (not hypothetical) shape of it**: an ordinary, user-authored
   `future.recover { case NonFatal(_) => defaultValue }` on the Future the bridge returns **does** silently
   absorb a real cancellation into a normal successful value (`generic NonFatal recover result: -1`, measured,
   real JVM). This is inherent to `scala.concurrent.Future`/`PartialFunction`-based recovery everywhere in
   Scala, not specific to Kettle's bridge and not fixable by bridge code without changing what a `Future`
   fundamentally is — a `Future[T]`'s failure channel is, by design, opaque to any handler that doesn't
   explicitly pattern-match the exception type. The bridge preserves the real, distinguishable exception
   class at every hop (finding 2/3); whether a *caller* writes a narrow or a careless `recover` is a call-site
   concern, identical to any other Scala `Future`-returning API.
5. **SC1 (parent-cancels-child) reconfirmed through the project's OWN `launch()` wrapper specifically** (Phase
   64's spike used raw `BuildersKt.launch`, never this project's own Scala extension method) — real, measured:
   cancelling a `Job` returned by `scope.launch() { delay(30000) match { case CoroutineSuspended() => ... } }`
   completes it in **7ms**, not 30000ms, real JVM, real timing. `job.isCancelled == true`.
6. **SC3 (dispatcher-hop thread affinity) proven using the existing bridge mechanism, zero new bridge class**:
   `kotlinx.coroutines.BuildersKt.withContext(CoroutineContext, Function2, Continuation)` is a real, plain
   method (real `javap`: not `$default`-bridged, since `withContext` has no default parameters) — composing
   `ReverseSuspendBlock` (the block argument) with an explicit `Continuation` (the forward-bridge convention,
   same as `Flow.collect`/`TestCoroutines.delay`) calls it directly with **zero new bridge code**. Measured,
   real, both legs: a `launch(Dispatchers.Unconfined)` body starts on `Test worker` (confirmed identical to
   `Thread.currentThread.getName` at the call site — `Unconfined`'s own real, already-proven same-thread
   semantics), then `withContext(Dispatchers.Default) { ... }` resumes the inner block on
   `DefaultDispatcher-worker-1` — a real, different, named thread.

**Primary recommendation: ship Phase 68 as a pure verification/hardening phase — no production code changes
to `kettle-coroutines-runtime` or `kettle-runtime` at all.** The only artifact Phase 68 needs to produce is a
**permanent** test file capturing this research's own six real, passing measurements (the throwaway spike was
deleted per this role's own convention). CONTEXT.md's own central open risk is resolved: **REFUTED, not
confirmed** — real measurement shows the existing bridge correctly threads a real, type-distinguishable
`CancellationException` through both its resumption paths, does not need a `CancellationException`-specific
carve-out anywhere, and requires no scope-widening decision for the user (no change to `kettle-runtime`'s
frozen `FutureContinuation.scala`/`Continuation.scala` is needed — both were read again this session and
confirmed already correct for this exact scenario).

## Standard Stack

### Core

| Library | Version measured | Purpose | Why this exact coordinate |
|---------|-------------------|---------|----------------------------|
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | **1.8.0** — re-hashed this session, `sha256 9860906a1937490bf5f3b06d2f0e10ef451e65b95b269f22daf68a3d1f5065c5`, byte-identical to every prior phase (64-67) | `Job`/`CoroutineScope`/`Deferred`/`Dispatchers`/`BuildersKt.withContext`/the real `JobCancellationException` this phase measures | Already pinned by Phase 65's `gradle/libs.versions.toml`; zero version change needed or recommended, matching every prior phase's own "no version churn without a concrete reason" discipline. |

No new library dependency is needed for this phase — `kettle-coroutines-runtime/build.gradle.kts` already
depends on `:kettle-runtime` and the real coroutines jar. No `sliceEntries`/build-file change was needed: the
entire spike ran with zero modification to `deriveCoroutinesSlice`'s slice list (`withContext` is called via
plain, undereived `BuildersKt` classfile interop, exactly like Phase 66's own `launch`/`async` plain-overload
finding).

**Version verification:** re-hashed directly from
`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.8.0/.../kotlinx-coroutines-core-jvm-1.8.0.jar`
via `shasum -a 256`, 2026-10-01, this research session — identical to every prior phase's own hash.

## Architecture Patterns

### Recommended project structure (extends Phases 65-67's module, no new module, no new production file)

```
kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/
├── ReverseBridgeTest.scala          # Phase 66, unchanged
├── SuspendChainTest.scala           # Phase 66, unchanged
├── DispatchersTest.scala            # Phase 65, unchanged
├── FlowCollectorTest.scala          # Phase 67, unchanged
├── FlowOperatorTest.scala           # Phase 67, unchanged
├── FlowReifiedNegativeControlTest.scala  # Phase 67, unchanged -- the "assert this does not compile" idiom
└── CancellationTest.scala           # NEW (proposed name) -- this phase's own permanent test file,
                                        reconstructing the six measurements below
```

### Pattern 1: measuring the real exception class, not assuming it (real, proven)

**What:** walk `captured.getClass` -> `getSuperclass` to `Object`, on the REAL object delivered by
`Job.invokeOnCompletion`, rather than trusting training-data knowledge of what `CancellationException`
"is."

**Example (real, executed on a real JVM, both Scala legs, this research session — reproduced from the
now-deleted spike, `CancellationSpikeTest.scala`):**

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike (deleted after
// measurement; git status clean). PASSED on real JVM, both Scala legs (LTS 3.3.8, latest 3.9.0).
val job = scope.launch() {
  delay(5000) match
    case CoroutineSuspended() => CoroutineSuspended.instance
    case _ => ()
}
job.invokeOnCompletion { cause => captured = cause }
job.cancel()
// measured real output:
//   captured.getClass.getName == "kotlinx.coroutines.JobCancellationException"
//   superclass chain: JobCancellationException -> java.util.concurrent.CancellationException ->
//     java.lang.IllegalStateException -> java.lang.RuntimeException -> java.lang.Exception ->
//     java.lang.Throwable -> java.lang.Object
```

**When to use:** this pattern (`Job.invokeOnCompletion`, already a plain, un-`$default`-bridged member
directly on the derived `Job` interface — confirmed via `javap`, no fix needed) is the cheapest way to
observe the REAL cancellation cause object without threading it through any Scala-side combinator at all —
useful as the permanent test's own first, most basic proof before layering `recover`/`transform`/`suspendThen`
on top.

### Pattern 2: why `suspendThen`'s `Try` never actually catches a real cancellation (real, measured, the
central finding resolving CONTEXT.md's own flagged risk)

**What:** `SuspendChain.scala`'s own `step.resumeWith` (the continuation `suspendThen` hands to `call`)
pattern-matches Kotlin's own `Result.Failure` box **before** anything is wrapped in `Try`:

```scala
// Source: kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/SuspendChain.scala:16-24 (read,
// unmodified, this session)
val step = new Continuation[A]:
  override def getContext: CoroutineContext = outer.getContext
  override def resumeWith(result: Any): Unit = result match
    case failure: kotlin.Result.Failure => outer.resumeWith(failure)   // <- cancellation lands HERE, real,
                                                                        //    measured; bypasses Try entirely
    case value =>
      Try(andThen(fromKotlin(value))(using outer)) match              // <- Try only ever wraps the FOLLOW-UP
        case Success(CoroutineSuspended()) => ()                      //    step's OWN synchronous execution,
        case Success(next) => outer.resumeWith(next)                  //    never an incoming async failure
        case Failure(e) => outer.resumeWith(kotlin.ResultKt.createFailure(e))
```

When a coroutine suspended inside `call` (e.g. `delay(10)`) is cancelled, `kotlinx-coroutines-core`'s own
internal machinery resumes `step` with `Result.failure(JobCancellationException(...))` — a **real Kotlin
`Result.Failure` box** — which the FIRST `case` above intercepts directly, forwarding the exact, unmodified
exception object to `outer.resumeWith(failure)`. `Try` is never invoked for this shape at all. `Try` only
ever wraps `andThen`'s own subsequent, synchronous Scala-side computation (catching, e.g., an ordinary
business-logic exception `andThen` itself throws) — and even there, `Failure(e) =>
outer.resumeWith(kotlin.ResultKt.createFailure(e))` re-boxes the SAME exception object `e` unchanged (Scala's
`Try` never alters a caught `Throwable`'s own class), so no information is lost even in that branch.

**Real, measured proof** (both Scala legs, this research session, then deleted):

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike. PASSED both legs.
val deferred = scope.async[java.lang.Integer]() {
  suspendThen[Unit, java.lang.Integer] { delay(5000) } { _ => java.lang.Integer.valueOf(99) }
}
// ... cancel deferred.asInstanceOf[Job] mid-delay ...
val thrown = try { awaitValue(deferred); fail() } catch case e: Throwable => e
// measured: thrown.getClass.getName == "kotlinx.coroutines.JobCancellationException"
```

**When to use:** cite this directly as the permanent test's own SC2 proof for the `suspendThen`/reverse-bridge
path specifically — distinct from the `FutureContinuation`/forward-bridge proof (Pattern 3).

### Pattern 3: the FORWARD bridge (`Future.fromSuspend`/`FutureContinuation`) also preserves the real type,
all the way to ordinary `recover`/`transform` (real, measured — `kettle-runtime` confirmed correct,
unmodified)

**What:** `FutureContinuation.resumeWith` (`kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala:18-20`)
also pattern-matches `Result.Failure` directly, with **zero** `Try`/`NonFatal` involvement on this path at
all:

```scala
// Source: kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala (read, unmodified,
// this session -- frozen boundary confirmed intact, no fix needed)
override def resumeWith(result: Any): Unit = result match
  case failure: Result.Failure => complete(Failure(failure.exception))
  case value: T @unchecked => complete(Success(value))
```

**Real, measured proof, both legs** (`deferred.await()` consumed via the existing, unmodified
`Future.fromSuspend`):

```scala
val future: Future[java.lang.Integer] = Future.fromSuspend[java.lang.Integer](deferred.await())
val recovered = future.map(_ => "SUCCESS").recover {
  case e: java.util.concurrent.CancellationException => s"RECOVERED-DISTINCT:${e.getClass.getSimpleName}"
}
val transformed = future.transform {
  case Success(v) => Success(s"TRANSFORM-SUCCESS:$v")
  case Failure(e) => Success(s"TRANSFORM-FAILURE:${e.getClass.getSimpleName}")
}
// ... cancel deferred.asInstanceOf[Job] mid-delay ...
// measured real output:
//   recover() result: RECOVERED-DISTINCT:JobCancellationException
//   transform() result: TRANSFORM-FAILURE:JobCancellationException
```

**When to use:** cite this as the permanent test's own SC2 proof for the forward-bridge path — both
`.recover` (a narrow, type-matching handler) and `.transform` (a total handler that still sees the real
exception class in its `Failure` branch) correctly distinguish cancellation from an ordinary failure.

### Pattern 4: the real, inherent (non-bridge) risk — a careless, generic `recover` DOES absorb cancellation

**What:** demonstrating the risk CONTEXT.md named, in its REAL (not hypothetical) shape, so the planner can
see exactly what it looks like and confirm it is a call-site concern, not a bridge defect:

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike. PASSED both legs.
val genericRecover: Future[java.lang.Integer] =
  Future.fromSuspend[java.lang.Integer](deferred.await()).recover { case NonFatal(_) => java.lang.Integer.valueOf(-1) }
// ... cancel deferred.asInstanceOf[Job] mid-delay ...
// measured: Await.result(genericRecover, 5.seconds) == -1 -- the cancellation was recovered into an
// ordinary, successful-looking value, exactly as `scala.concurrent.Future`'s own semantics dictate for any
// PartialFunction-based recovery that doesn't discriminate by exception type.
```

**When to use:** document this in the permanent test suite as a NAMED, disclosed, non-bug finding (a
"warning-sign" test, not a regression test) — it is not something Phase 68's own bridge code can or should
"fix" (doing so would mean secretly special-casing `CancellationException` inside `Future`'s own generic
combinators, which is not how `scala.concurrent.Future` works anywhere in the Scala ecosystem, and would be
a surprising, non-standard behavior change for any OTHER exception type flowing through the same bridge).

### Pattern 5: dispatcher-hop thread affinity via `withContext`, composing two already-proven mechanisms,
zero new bridge class

**What:** `kotlinx.coroutines.BuildersKt.withContext(CoroutineContext, Function2, Continuation)` — real,
measured `javap`: a plain method (`withContext` declares no default-valued parameters, so there is no
`$default`-bridge complication to route around at all, unlike `launch`/`async`). Composing
`ReverseSuspendBlock` (Phase 66, for the `block` argument) with an explicit `Continuation` argument (the
same forward-bridge convention `TestCoroutines.delay`/`Flow.collect` already use for undereived suspend
calls) calls it directly.

**Real, measured signature** (`javap -p` against the real jar):
```
public static final <T> java.lang.Object withContext(
    kotlin.coroutines.CoroutineContext,
    kotlin.jvm.functions.Function2<? super kotlinx.coroutines.CoroutineScope, ? super kotlin.coroutines.Continuation<? super T>, ? extends java.lang.Object>,
    kotlin.coroutines.Continuation<? super T>);
```

**Real, executed proof** (both Scala legs, this research session, then deleted):

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike. PASSED both legs.
val job = scope.launch(Dispatchers.Unconfined) {
  threadBefore = Thread.currentThread.getName
  val outer = summon[Continuation[Unit]]
  val innerBlock = ReverseSuspendBlock[String] {
    threadInside = Thread.currentThread.getName
    threadInside
  }
  val raw: AnyRef =
    BuildersKt.withContext(Dispatchers.Default, innerBlock, outer.asInstanceOf[kotlin.coroutines.Continuation[Any]])
  raw match
    case CoroutineSuspended() => CoroutineSuspended.instance
    case _ => ()
}
// measured real output: threadBefore == "Test worker" (== Thread.currentThread.getName at the call site,
// confirming Dispatchers.Unconfined's own already-proven same-thread semantics as a real, not assumed,
// baseline), threadInside == "DefaultDispatcher-worker-1" -- a real, different, named thread.
```

**When to use:** cite this as SC3's own permanent-test proof — no new `Function2`/`Continuation` bridge class
was needed; `withContext` slots directly into the existing `ReverseSuspendBlock` + explicit-`Continuation`
composition Phase 66/67 already established.

### Anti-Patterns to Avoid

- **Assuming `kotlinx.coroutines.CancellationException` is itself a distinct, kotlinx-coroutines-authored
  class.** Real, measured: it does not exist as a standalone class in `kotlinx-coroutines-core-jvm-1.8.0.jar`
  at all — it (and `kotlin.coroutines.cancellation.CancellationException`) are both typealiases for the same
  real JVM type, `java.util.concurrent.CancellationException`. A `case e: kotlinx.coroutines.CancellationException`
  guard and a `case e: java.util.concurrent.CancellationException` guard compile to the literal same
  bytecode-level type check.
- **Assuming `suspendThen`'s `Try(andThen(...))` needs a `CancellationException`-specific carve-out.** Real,
  measured: it is never reached by an async cancellation at all, for the exact shape the existing code uses
  (cancellation always arrives as a `Result.Failure`, intercepted by direct pattern match before `Try` runs).
  Adding a carve-out would be dead code, not a fix.
- **Trying to "fix" a generic, user-authored `.recover { case NonFatal(_) => ... }` inside the bridge itself.**
  Real, measured, and structurally correct behavior of `scala.concurrent.Future` — not a bridge defect; any
  fix attempt here would mean deviating from ordinary `Future` semantics for one specific exception type,
  which is not how any other JVM-language Future-based API behaves.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Observing the real cancellation cause of a `Job` | A custom cancellation-cause-tracking wrapper | `Job.invokeOnCompletion(Function1)` — already a plain, un-`$default`-bridged member on the derived `Job` interface | Real, measured: works with zero mapper/emitter changes, delivers the exact real `JobCancellationException` object. |
| Dispatcher-hop thread affinity assertion | A new bridge class or a custom thread-tracking dispatcher wrapper | `BuildersKt.withContext` composed directly with the EXISTING `ReverseSuspendBlock` + explicit `Continuation` convention | Real, measured: `withContext` is a plain (non-`$default`) method; the existing composition pattern (Phase 66's reverse bridge + Phase 67's forward-bridge-with-explicit-continuation convention) handles it with zero new code. |
| Distinguishing cancellation from an ordinary failure in Scala-side code | A bespoke `CancellationException`-aware `Future` combinator inside the bridge | Ordinary `case e: java.util.concurrent.CancellationException => ...` pattern matching in `.recover`/`.transform`, exactly as any other JVM exception type is distinguished | Real, measured: the bridge already preserves the real exception class end-to-end; no new mechanism is needed, only the caller's own `recover`/`transform` partial function needs to discriminate by type (ordinary Scala idiom, not Kettle-specific). |

**Key insight:** every mechanism this phase's success criteria need already exists and already works
correctly — `Job.invokeOnCompletion`, `Future.fromSuspend`/`FutureContinuation`, `suspendThen`, and
`ReverseSuspendBlock` composed with `BuildersKt.withContext`. This phase's own real, novel output is
measurement and a permanent regression-test suite, not new bridge code.

### Pattern 6: the existing "assert a specific exception type / this does not compile" idiom (reusable, not built this session)

**What:** this project already has an established idiom for asserting a NEGATIVE, specific-type outcome --
`FlowReifiedNegativeControlTest.scala` (Phase 67) uses `dev.kettle.testkit.ScalaOracle.INSTANCE.compile(...)`
to run a real, isolated scalac compile of a small snippet, then asserts `assertFalse(result.getSuccess)` and
checks the real error text with `assertTrue(result.getOutput.contains("..."))`. This is a COMPILE-TIME
negative-control idiom (asserting something is UNREACHABLE from Scala source), not a runtime
specific-exception-type idiom.

**Is it needed for Phase 68?** Not as a compile-time check -- this phase's own risk (whether
`CancellationException` is swallowed) is a RUNTIME behavior question, not a compile-time reachability
question, so `ScalaOracle`'s own negative-control idiom does not directly transfer. The runtime equivalent
this research actually used throughout -- `assertTrue(thrown.isInstanceOf[java.util.concurrent.CancellationException], ...)`
plus a printed `getClass.getName` for a positive, human-readable confirmation -- is the correct idiom for
THIS phase's own permanent test file; it requires no new harness, just ordinary JUnit 5 `assertTrue`/
`assertInstanceOf`-shaped assertions already used throughout `ReverseBridgeTest`/`SuspendChainTest`.

**When to use `ScalaOracle`'s own idiom instead:** if a future phase needs to prove something is UNREACHABLE
from Scala source at compile time (mirroring `filterIsInstance()`'s own reified-generic refusal, Phase 67) --
not applicable to any of COROUTINES-05's own three success criteria, which are all runtime behaviors.

## Common Pitfalls

### Pitfall 1: Assuming CONTEXT.md's own risk hypothesis, once confirmed as a *classification* fact, must
also mean the bridge has a bug

**What goes wrong:** concluding "CancellationException IS NonFatal, therefore `Try` in `suspendThen` must be
silently swallowing it" — the FIRST half is true (real, measured), but the SECOND half does not follow
without checking exactly *when* `Try` actually runs relative to how the bridge's own code receives an
incoming asynchronous failure.
**Why it happens:** `NonFatal`'s classification is a property of the exception TYPE, not of whether any
particular piece of code actually routes that exception through a `catch`/`Try` block at all.
**How to avoid:** trace the real control flow, as this research did: a cancellation delivered via
`resumeWith(Result.Failure(...))` is intercepted by a direct pattern match in BOTH `FutureContinuation` and
`suspendThen`'s own `step`, before either site's own `Try` is ever invoked.
**Warning signs:** a plan or fix proposal that adds a `case e: CancellationException => ...` carve-out inside
`Try(andThen(...))`'s own `Failure(e) => ...` branch, without first measuring whether that branch is ever
actually reached by a real cancellation (it is not, for the code as it stands today).

### Pitfall 2: Confusing "the bridge preserves the real exception type" with "no caller can ever accidentally
absorb a cancellation"

**What goes wrong:** treating SC2 ("not silently swallowed by a generic error path") as fully satisfied by
proving the bridge's own internal code doesn't lose the exception type, without also checking whether a
CALLER'S OWN careless `recover`/`transform` could still absorb it.
**Why it happens:** the ROADMAP's own SC2 wording says "swallowed by a generic error path... in the bridge" —
which this research interprets (and measures) as scoped to the BRIDGE's own code, not arbitrary caller code.
**How to avoid:** this research measured BOTH: the bridge's own internal handling (correct, real,
type-preserving) AND the real, inherent caller-side risk (Pattern 4) — document both explicitly in the
permanent test suite so this distinction is never re-litigated ambiguously later.
**Warning signs:** a plan that tries to make `.recover { case NonFatal(_) => ... }` "safe" by construction
inside the bridge — not possible without deviating from ordinary `Future` semantics (see Anti-Patterns).

### Pitfall 3: Assuming `kotlinx-coroutines-core-jvm` ships its own `CancellationException` class

**What goes wrong:** writing a mapper/emitter check or a derivation-slice entry for a
`kotlinx/coroutines/CancellationException.class` file that does not exist in the real jar.
**Why it happens:** the fully-qualified name `kotlinx.coroutines.CancellationException` is used constantly in
Kotlin source and documentation, making it easy to assume it is backed by a real, standalone `.class` file in
that package.
**How to avoid:** real `unzip -l` on the actual jar shows no such class — it is purely a typealias, resolved
at Kotlin-compile-time to `java.util.concurrent.CancellationException`, which is already a plain JDK class,
needing zero Kettle derivation (consistent with `Job`/`CoroutineScope`/`Deferred` already being derived, but
`CancellationException` itself never needing to be, since ordinary Java/Kotlin classfile interop already
makes `java.util.concurrent.CancellationException` visible to Scala with no help from Kettle at all).
**Warning signs:** a plan step that tries to add `CancellationException` to `deriveCoroutinesSlice`'s
`sliceEntries` — real measurement shows this is both unneeded and would not find the file to slice on this
jar anyway.

## Code Examples

### Real, measured JDK class hierarchy (the exact answer to "what would a `case e: CancellationException`
guard need to match against")

```
// Source: real, live JDK 21 `javap`/reflection, this research session
java.util.concurrent.CancellationException
java.lang.IllegalStateException
java.lang.RuntimeException
java.lang.Exception
java.lang.Throwable
java.lang.Object
```

### Real, measured `kotlinx-coroutines-core-jvm-1.8.0.jar` contents (no standalone `CancellationException`
class)

```
// Source: real `unzip -l` against the actual cached jar (sha256 9860906a...5065c5), this research session
kotlinx/coroutines/JobCancellationException.class       -- extends java.util.concurrent.CancellationException
kotlinx/coroutines/TimeoutCancellationException.class   -- extends java.util.concurrent.CancellationException
// (no kotlinx/coroutines/CancellationException.class entry exists in the jar at all)
```

### Real, measured `kotlin-stdlib-2.4.0.jar`'s own `kotlin.coroutines.cancellation.CancellationException`
constructor helper (confirms it resolves to the SAME real JVM type)

```
// Source: real javap -c against kotlin/coroutines/cancellation/CancellationExceptionKt.class (kettleKotlinVersion=2.4.0)
private static final java.util.concurrent.CancellationException CancellationException(java.lang.String, java.lang.Throwable);
  Code:
     0: new  #12  // class java/util/concurrent/CancellationException
     ...
```

### Real, measured full six-test spike run (both legs green; reproduced here for reference — the actual file
was deleted after measurement)

```
CancellationSpikeTest > measure the real class of a cancellation exception delivered into a real suspension() PASSED
CancellationSpikeTest > SC3 -- withContext Dispatchers-Default resumes the continuation on a different real thread() PASSED
CancellationSpikeTest > SC1 -- cancel through the launch wrapper stops a real delay fast() PASSED
CancellationSpikeTest > cancellation through Future-fromSuspend-await is delivered as a real CancellationException to recover() PASSED
CancellationSpikeTest > cancellation through suspendThen mid-chain is delivered as a real CancellationException, not swallowed() PASSED
CancellationSpikeTest > a generic NonFatal recover on the resulting Future genuinely absorbs a real cancellation (inherent Future risk)() PASSED
-- both `-PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.9.0`, real ./gradlew --offline runs, this session.
-- println evidence (real, captured via --info):
KETTLE-SPIKE measured cancellation exception class: kotlinx.coroutines.JobCancellationException
KETTLE-SPIKE measured superclass chain: kotlinx.coroutines.JobCancellationException -> java.util.concurrent.CancellationException -> java.lang.IllegalStateException -> java.lang.RuntimeException -> java.lang.Exception -> java.lang.Throwable -> java.lang.Object
KETTLE-SPIKE thread before withContext: Test worker, inside withContext(Dispatchers.Default): DefaultDispatcher-worker-1
KETTLE-SPIKE SC1 elapsed 7ms (vs 30000ms delay)
KETTLE-SPIKE recover() result: RECOVERED-DISTINCT:JobCancellationException
KETTLE-SPIKE transform() result: TRANSFORM-FAILURE:JobCancellationException
KETTLE-SPIKE suspendThen mid-chain cancellation real exception class: kotlinx.coroutines.JobCancellationException
KETTLE-SPIKE generic NonFatal recover result: -1 (demonstrates the real, generic-catch risk)
```

Full module regression (`./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.3.8`, all
pre-existing Phase 65-67 tests) confirmed green alongside the spike — zero regression introduced by adding
the throwaway file. Spike file deleted immediately after; `git status --porcelain -- kettle-coroutines-runtime
kettle-runtime` empty, `git diff --stat -- kettle-coroutines-runtime` empty.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| N/A — CONTEXT.md's own risk was a from-inspection hypothesis, never measured | Measured directly this session: the hypothesis's CLASSIFICATION half is true (CancellationException is NonFatal), but the BUG half is refuted (neither `Try` site is ever actually reached by a real cancellation) | This phase's own research | Confirms the sub-sequence's overall "measure, don't assume the shape transfers" discipline once more — a plausible-looking, code-inspection-only risk turned out to be structurally impossible for the code as written, not merely "not yet observed." |

**Deprecated/outdated:** none — no prior Kettle research measured cancellation-exception class hierarchy or
`withContext`'s real shape before this session.

## Open Questions

None of this phase's own three success criteria (SC1/SC2/SC3) are left open — all three were measured
directly, real JVM, both Scala legs, this session. Two narrower, explicitly out-of-scope-for-this-phase
observations are worth flagging forward:

1. **Whether a Scala-authored `emit` body inside `ScalaFlowCollector` (Phase 67) that suspends AND gets
   cancelled mid-suspension behaves identically to the `launch`/`async` cases measured here.**
   - What we know: `ScalaFlowCollector.emit` composes with `suspendThen` exactly like `launch`/`async`'s own
     block bodies (same generic `Continuation[T]`-parameterized mechanism, per Phase 67's own "Don't
     Hand-Roll" finding) — structurally, the SAME cancellation-bypasses-`Try` mechanism this research measured
     should apply identically.
   - What's unclear: not independently re-verified this session (out of this phase's own ROADMAP scope, which
     names `launch`/`async`/dispatcher-hop specifically, not `Flow`).
   - Recommendation: low priority follow-on for a future phase/consumer if `Flow`-specific cancellation
     behavior becomes a concrete need; not blocking COROUTINES-05 or COROUTINES-06.
2. **Whether a coroutine that is cancelled BEFORE its first suspension point (i.e., `delay()` throws
   synchronously rather than suspending, because the job was already cancelled when the suspend call was
   made) is also correctly handled by `Future.fromSuspend`'s own top-level `Try(call)`.**
   - What we know: `Try` here simply wraps the synchronous invocation, preserving the caught `Throwable`'s
     real class unchanged (a basic, unconditional property of `scala.util.Try` — it does not rewrap or alter
     an exception's own type under any circumstance) — so this scenario is very likely equally safe, on
     general Scala semantics.
   - What's unclear: not independently, separately measured this session (time-bounded; the mid-flight
     cancellation scenario is what COROUTINES-05's own ROADMAP wording actually asks for: "parent-cancels-
     CHILD", i.e., an already-running child, not a pre-cancelled one).
   - Recommendation: not needed for this phase's own closing evidence; flag only if a future phase's fixture
     specifically needs to launch children onto an already-cancelled parent scope.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`kettle-coroutines-runtime`'s existing test setup, Phases 65-67 — `src/test/scala`) |
| Config file | `kettle-coroutines-runtime/build.gradle.kts` (`useJUnitPlatform()`) |
| Quick run command | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.<NewTestClass>" -PscalaTestVersion=<3.3.8\|3.9.0>` |
| Full suite command | `./gradlew check` (both Scala matrix legs, per this project's own worktree-parallel convention) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COROUTINES-05 (SC1) | Cancelling a parent `Job` (via the project's own `launch()` wrapper) causes a real running child coroutine to observe cancellation and stop fast, real JVM | unit (real JVM) | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.<NewCancellationTest>"` | ❌ Wave 0 — this research's own spike proved the mechanism but was deleted (evidence-only, per this role's convention); planner's Wave 0 must author the permanent version |
| COROUTINES-05 (SC2) | `CancellationException` is not swallowed by any generic Scala-side error-handling path (`recover`/`transform`) in the bridge — a dedicated cancellation-path fixture, distinct from success/failure fixtures, for BOTH the forward (`FutureContinuation`) and reverse (`suspendThen`) resumption paths | unit (real JVM) | same test file as SC1 | ❌ Wave 0 |
| COROUTINES-05 (SC3) | A dispatcher-hop fixture (`withContext(Dispatchers.Default) { ... }` from Scala) asserts WHICH thread resumes the continuation, not only the result value | unit (real JVM, thread-name assertion) | same test file as SC1 | ❌ Wave 0 |

### Sampling Rate

- **Per task commit:** `./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0`
- **Per wave merge:** both legs (`-PscalaTestVersion=3.3.8` and `3.9.0`), plus
  `./gradlew --offline :kettle-runtime:checkRuntimePurity` to reconfirm the frozen-boundary claim (unaffected
  by this phase — no `kettle-runtime` production file is touched; both its files were only READ this session)
- **Phase gate:** full both-legs blanket gate (`./scripts/blanket-gate.sh`) before `/gsd:verify-work` — same
  environmental caveat (Maven Central 429) Phases 62.1/62.2/63/65/66/67 are all independently, currently
  blocked on; disclose the same way if it recurs, never force to green.

### Wave 0 Gaps

- [ ] A new, PERMANENT test file (e.g.
  `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CancellationTest.scala`) — this research's
  own spike proved all six measurements but was deleted (evidence-only, per this role's own convention of not
  leaving research-authored production/test code behind); the planner's Wave 0 must author the real, kept
  version, covering: (1) the real exception-class measurement via `invokeOnCompletion`, (2) SC1 timing proof
  through the `launch()` wrapper, (3) the forward-bridge (`Future.fromSuspend`/`recover`/`transform`)
  cancellation-distinct-from-failure proof, (4) the reverse-bridge (`suspendThen`) cancellation-not-swallowed
  proof, (5) the disclosed, NAMED "generic `NonFatal` recover absorbs cancellation" non-bug finding (as a
  clearly-labeled demonstration test, not a regression-guard), and (6) the SC3 `withContext` thread-affinity
  proof.
- No production code gap — this research found no bug and recommends no fix to either
  `kettle-coroutines-runtime` or `kettle-runtime`.

## Sources

### Primary (HIGH confidence — real, live measurements taken today, this research session)

- Real, throwaway, offline `./gradlew --offline :kettle-coroutines-runtime:test --tests
  "dev.kettle.coroutines.CancellationSpikeTest"` compile-and-execute, BOTH Scala legs (`-PscalaTestVersion=3.3.8`
  and `3.9.0`) — all 6 tests PASSED both times; plus a full, unfiltered
  `:kettle-coroutines-runtime:test -PscalaTestVersion=3.3.8` run confirming zero regression to Phases 65-67's
  own existing tests. The spike file was then deleted (`git status --porcelain -- kettle-coroutines-runtime
  kettle-runtime` confirmed empty; `git diff --stat -- kettle-coroutines-runtime` confirmed empty).
- Real `unzip -l`/`javap -p -c` against the actual cached `kotlinx-coroutines-core-jvm-1.8.0.jar` (re-hashed,
  byte-identical to Phases 64-67's own measured jar) — `JobCancellationException`/`TimeoutCancellationException`/
  `Job`/`Job$DefaultImpls`/`BuildersKt` classfiles.
- Real `javap -c` against `kotlin/coroutines/cancellation/CancellationExceptionKt.class` from the actual
  `kotlin-stdlib-2.4.0.jar` (this project's own pinned `kettleKotlinVersion`) — confirms
  `kotlin.coroutines.cancellation.CancellationException` resolves to `java.util.concurrent.CancellationException`.
- Real, live JDK 21 reflection (`Class.getSuperclass()` walked to `Object`) against
  `java.util.concurrent.CancellationException` — the real class hierarchy.
- `kettle-runtime/src/main/scala/dev/kettle/runtime/{Continuation,FutureContinuation,CoroutineSuspended}.scala`
  (read in full, unmodified — frozen-boundary confirmed intact).
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/{Builders,ReverseSuspendBlock,SuspendChain,
  FlowCollector,Flow,FlowOperatorBlock,FlowOperators,TestCoroutines,types}.scala` (read in full).
- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/{ReverseBridgeTest,SuspendChainTest,
  DispatchersTest,FlowReifiedNegativeControlTest}.scala` (read in full) — existing test conventions and the
  "assert this does not compile" idiom (see below).
- `grep -rn "recover\|\.transform\b\|catch\b\|NonFatal" kettle-coroutines-runtime/src/main/scala
  kettle-runtime/src/main/scala` — zero hits, confirming the bridge's own production code contains no generic
  Scala-side error-handling combinator anywhere, only the two `Try(...)` sites discussed above.

### Secondary (reused, already-committed evidence from prior phases, re-verified not merely cited)

- `.planning/phases/64-coroutines-ground-truth-spike/64-RESEARCH.md` §"Job-cancellation round-trip" — the
  already-proven bare `.cancel()` → real `delay()` `CancellationException` mechanism (via raw `BuildersKt.launch`),
  reconfirmed this session through the project's OWN `launch()` wrapper specifically (SC1, finding 5).
- `.planning/phases/65-.../65-RESEARCH.md`, `66-RESEARCH.md`, `67-RESEARCH.md` and their `GATE-EVIDENCE.md`
  files — the `Job`/`CoroutineScope`/`Deferred`/`Dispatchers` derivation, the `ReverseSuspendBlock`/
  `suspendThen` mechanism, and the `Flow`/`FlowCollector` mechanism, all reused unmodified this session.

### Tertiary (LOW confidence)

None flagged this session — every load-bearing claim above was independently, directly measured.

## Metadata

**Confidence breakdown:**
- Real exception-class hierarchy (`CancellationException` = typealias for
  `java.util.concurrent.CancellationException`, extends `IllegalStateException`): HIGH — real, live `javap`/
  reflection, both jars, today.
- `Try`'s `NonFatal` catch never actually intercepting a real cancellation in either bridge path: HIGH — real,
  executed, both Scala legs, root-caused against the actual source.
- Forward-bridge (`FutureContinuation`/`recover`/`transform`) type-preservation: HIGH — real, executed, both
  legs.
- The inherent, non-bridge "generic recover absorbs cancellation" risk: HIGH — real, executed, both legs;
  this is a measured FACT about `scala.concurrent.Future`, not a hypothesis.
- SC1 reconfirmation through the project's own `launch()` wrapper: HIGH — real, executed, timed (7ms vs.
  30000ms), both legs.
- SC3 dispatcher-hop thread affinity via `withContext`: HIGH — real, executed, named real threads captured,
  both legs.

**Research date:** 2026-10-01
**Valid until:** the exception-class-hierarchy and `Try`-bypass findings are tied to
`kotlinx-coroutines-core-jvm:1.8.0`'s own compiled shape and this project's own current
`SuspendChain.scala`/`FutureContinuation.scala` source — stable until either changes. Re-check only if the
`kotlinx-coroutines-core-jvm` version pin changes (a different minor/major release could in principle change
which continuation receives a cancellation `Result.Failure` first) or if `SuspendChain.scala`'s own
`resumeWith` implementation is ever restructured.

---
*Phase: 68-structured-concurrency-cancellation*
*Researched: 2026-10-01*
