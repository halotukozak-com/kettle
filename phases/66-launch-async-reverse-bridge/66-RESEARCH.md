# Phase 66: launch/async Reverse Bridge - Research

**Researched:** 2026-09-30
**Domain:** Kotlin CPS interop — a hand-authored, stdlib-only Scala value implementing the compiled shape of a
`suspend CoroutineScope.() -> T` parameter, consumed by the real, unmodified `kotlinx-coroutines-core-jvm`
`launch`/`async` builders
**Confidence:** HIGH — every claim below is backed by a real, today-executed `javap`/kotlinc/scalac/JVM
measurement (either reused from Phase 64/65's own committed evidence, or freshly produced by this research
via a real, throwaway, offline compile-and-run against the project's own `kettle-coroutines-runtime` module
and reverted before this document was written)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

- A new, real, JVM-loadable class/object in `kettle-coroutines-runtime` (Phase 65's own module — this phase
  extends it, does not create a new module) implementing `kotlin.jvm.functions.Function2` with exactly the
  ONE erased `invoke(Object, Object): Object` method real call sites need — no attempt to replicate
  kotlinc's own internal specialized-overload/label-field/state-machine shape (per Phase 64's own Pitfall 1
  finding: that shape is not an external contract).
- The block body a Scala caller supplies (`CoroutineScope ?=> T` or similar Scala-idiomatic shape, mirroring
  `Future.fromSuspend`'s own existing `Continuation[T] ?=> T | CoroutineSuspended` context-function
  convention from `kettle-runtime`) drives suspension/resumption using ONLY
  `kotlin.jvm.functions.FunctionN`/`kotlin.coroutines.Continuation`/`kotlin.coroutines.intrinsics.IntrinsicsKt`
  — stdlib-only, per SC2's explicit constraint. Zero relaxation of `checkRuntimePurity` anywhere (this
  applies to `kettle-runtime` specifically; `kettle-coroutines-runtime`, this phase's own home, is NOT
  purity-guarded the way `kettle-runtime` is — **research below confirms this distinction explicitly,
  measured, not assumed**).
- Reuse `kettle-runtime`'s own established `FutureContinuation`/CPS-intrinsics pattern as the starting
  point for the REVERSE direction, adapting rather than redesigning from scratch.
- `launch`/`async`'s `$default`-bridged default parameters (`context`, `start`) reuse the EXISTING
  `DEFAULTBRIDGE-01` mechanism (Phase 39) — do not hand-roll a new overload-resolution shim.
  **IMPORTANT — see "Standard Stack"/"Common Pitfalls" below: real measurement shows `DEFAULTBRIDGE-01`'s
  current candidate-generation logic does NOT correctly handle this exact shape (two leading
  default-valued params followed by one non-default trailing functional param) and skips cleanly rather
  than producing a working forwarder. This is disclosed plainly, not silently worked around, per this
  role's own "honest reporting over confirmation" discipline — the planner must make an explicit call
  between fixing the mapper gap and the simpler, fully-proven alternative documented below.**

### Claude's Discretion

- Exact Scala-facing API shape for how a caller supplies the suspend block (e.g. a context-function
  parameter matching `Future.fromSuspend`'s own convention, vs. some other ergonomic shape) — **research
  below proposes and REAL-JVM-PROVES a concrete shape**, reusing `Future.fromSuspend`'s own
  `Continuation[T] ?=> T | CoroutineSuspended` convention exactly.
- Exact package/file layout within `kettle-coroutines-runtime` is Claude's/research's discretion — this
  document proposes one, not binding.

### Deferred Ideas (OUT OF SCOPE)

None — Flow (Phase 67), structured concurrency/cancellation proof (Phase 68), and the full milestone
acceptance proof (Phase 69) are explicitly NOT this phase's concern.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COROUTINES-03 | Scala code can call `launch`/`async`, passing a Scala-constructed value for the `suspend CoroutineScope.() -> T`-typed parameter, executed correctly on a real JVM — the reverse bridge direction from v1.7's own suspend-fn mapping. | Fully measured end-to-end, both SC1 (launch) and SC3 (async + `Deferred<T>.await()`), via a real, throwaway, offline kotlinc+scalac+JVM prototype built directly inside `kettle-coroutines-runtime` and executed on both Scala legs (LTS 3.3.8, latest 3.9.0) — see "Code Examples" and "Architecture Patterns" below. SC2 (stdlib-only, zero `checkRuntimePurity` relaxation) confirmed structurally: no new intrinsics beyond what `kettle-runtime`'s own `CoroutineSuspended.scala` already uses, and `checkRuntimePurity` does not exist as a task anywhere in `kettle-coroutines-runtime/build.gradle.kts` (confirmed by reading the file in full). |

</phase_requirements>

## Summary

This phase's entire mechanism was built and REAL-JVM-PROVEN during research, not just read about — a
throwaway Scala test file was added directly to `kettle-coroutines-runtime/src/test/scala`, compiled via
the project's own real Gradle/scalac toolchain, executed on a real JVM on both Scala legs, and then deleted
(zero trace left in git; `git status` is clean). Both of `COROUTINES-03`'s success criteria were proven for
real in that spike:

1. A hand-authored Scala class implementing `kotlin.jvm.functions.Function2`'s single erased
   `invoke(Object, Object): Object` — driving suspension via `kettle-runtime`'s own existing
   `CoroutineSuspended`/`Continuation` pattern, in reverse — was passed directly to the REAL, UNMODIFIED
   `kotlinx.coroutines.BuildersKt.launch` and correctly suspended on a real `delay(10)`, then resumed and
   completed a real `Job` on a real JVM.
2. A `Deferred<Int>` returned by a symmetric `BuildersKt.async` call was consumed from Scala via
   `kettle-runtime`'s EXISTING, unmodified `Future.fromSuspend` (the FORWARD bridge) calling
   `deferred.await()` — which is already an ordinary, Kettle-derived suspend function on Phase 65's own
   `Deferred[T]` — and returned the correct real value (`42`) through a `scala.concurrent.Future[Int]`.

Three findings materially change what CONTEXT.md assumed, all measured, not guessed:

- **`kotlinx.coroutines.BuildersKt` does NOT need to be added to Phase 65's derived slice, and does not
  need ANY Kettle derivation at all.** `launch`/`async` (the plain, non-`$default` 4-arg overloads),
  `CoroutineStart`, and `EmptyCoroutineContext` are all callable/referenceable directly from Scala via
  ordinary Java/Kotlin-classfile interop (no suspend marker, no value class, no generics Kettle needs to
  special-case on these specific signatures) — proven by the real spike compiling and running with ZERO
  slice/build-script changes.
- **The `$default`-bridge path CONTEXT.md pointed at (`DEFAULTBRIDGE-01`) is currently broken for this
  exact shape** — real measurement (adding `BuildersKt` to a scratch copy of the derivation slice, reverted
  after) shows the mapper's default-forwarder candidate generation tries two WRONG parameter orderings for
  `launch$default`/`async$default`/`runBlocking$default` and skips cleanly (never crashes, never emits
  wrong bytecode — `DefaultForwarderRuntimeBacking`'s own descriptor-verify-against-real-classfile safety
  net catches it) rather than producing a working forwarder. The plain 4-arg overload sidesteps this
  entirely and is fully proven; see "Common Pitfalls" and "Open Questions" for the explicit fork this
  leaves for the planner.
- **A block body that does more than "forward my own continuation into one suspend call and return its
  result" needs a small, real, hand-built continuation-chaining step** — this was discovered as a genuine
  `ClassCastException` in the spike's own second test (an `async` block computing `delay(10); 42`), root-
  caused, and fixed for real. See "Architecture Patterns" for the mechanism and why it's needed.

**Primary recommendation:** build the reverse bridge as a small, generic `ReverseSuspendBlock[T]` class in
`kettle-coroutines-runtime` implementing `Function2`, paired with ergonomic Scala `launch[T]`/`async[T]`
wrapper functions that call the PLAIN (non-`$default`) `BuildersKt.launch`/`async` overloads directly with
Scala-native default parameter values — not through `DEFAULTBRIDGE-01`. Consume `Deferred<T>.await()` via
the EXISTING `Future.fromSuspend`, unmodified. Ground every one of these choices in the real evidence below.

## Standard Stack

### Core

| Library | Version measured | Purpose | Why this exact coordinate |
|---------|-------------------|---------|----------------------------|
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | **1.8.0** — confirmed, this research, byte-identical to Phase 64's own measurement (see below) | `BuildersKt.launch`/`.async`/`CoroutineStart`/`DelayKt` — the real classes this phase's bridge calls into | Already pinned by Phase 65's `gradle/libs.versions.toml` (`kotlinxCoroutinesCore = "1.8.0"`); this research re-hashed the ACTUAL jar `kettle-coroutines-runtime` resolves against and confirmed `sha256 9860906a1937490bf5f3b06d2f0e10ef451e65b95b269f22daf68a3d1f5065c5` — **the exact same byte-identical jar Phase 64's own `javap` ABI spike measured** (`evidence/64-01-suspend-lambda-abi-javap.txt` line 11 quotes the identical hash). Phase 64's ABI measurement is therefore reconfirmed accurate against Phase 65's real pinned jar, not merely assumed to still hold. |

No new library dependency is needed for this phase — `kettle-coroutines-runtime/build.gradle.kts` already
depends on `:kettle-runtime` and the real coroutines jar (Phase 65). No new `implementation(...)` line is
required.

**Version verification:** re-hashed directly from
`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.8.0/.../kotlinx-coroutines-core-jvm-1.8.0.jar`
via `shasum -a 256`, 2026-09-30, this research session.

## Architecture Patterns

### Recommended project structure (extends Phase 65's module, no new module)

```
kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/
├── types.scala                # unchanged (Phase 65: Job/CoroutineScope/Deferred[+T] aliases)
└── ReverseBridge.scala         # NEW: ReverseSuspendBlock[T], launch[T]/async[T] wrappers (proposed name,
                                 # Claude's/planner's discretion per CONTEXT.md)
```

### Pattern 1: the reverse-CPS bridge value (`Function2`'s single erased method)

**What:** a Scala class implementing `kotlin.jvm.functions.Function2[AnyRef, AnyRef, AnyRef]` (the erased
shape — see Phase 64's own Pitfall 1, restated and reconfirmed here: nothing outside kotlinc-generated code
ever calls the specialized, non-erased `invoke(CoroutineScope, Continuation)` overload). The constructor
takes a `dev.kettle.runtime.Continuation[T] ?=> T | dev.kettle.runtime.CoroutineSuspended` block — the EXACT
same context-function shape `Future.fromSuspend` already uses for the FORWARD direction, just consumed in
reverse (the Continuation is SUPPLIED to the block by `invoke`, not created by the block's own caller).

**When to use:** as the value passed for `launch`/`async`'s `block` parameter.

**Example (real, executed on a real JVM, both Scala legs, this research session — reproduced from the
now-deleted spike, `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/ReverseBridgeSpikeTest.scala`):**

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike (deleted after
// measurement; git status clean). PASSED on real JVM, both Scala legs (LTS 3.3.8, latest 3.9.0).
final class ReverseSuspendBlock[T](block: KettleContinuation[T] ?=> T | CoroutineSuspended)
    extends kotlin.jvm.functions.Function2[AnyRef, AnyRef, AnyRef]:
  override def invoke(scope: AnyRef, contObj: AnyRef): AnyRef =
    given continuation: KettleContinuation[T] = contObj.asInstanceOf[KettleContinuation[T]]
    block match
      case CoroutineSuspended() => CoroutineSuspended.instance.asInstanceOf[AnyRef]
      case value                => value.asInstanceOf[AnyRef]
```

This mirrors `FutureContinuation`/`Future.fromSuspend` almost exactly (same `given continuation = ...; block
match { case CoroutineSuspended() => ...; case value => ... }` shape) — confirming CONTEXT.md's own
"reuse over reinvention" decision is not just plausible but the ACTUAL correct, minimal, working shape.

### Pattern 2: a single-suspend-point body — the "just forward my continuation" case (REAL, PROVEN)

**What:** when the block's ENTIRE body is exactly one suspend call whose own result IS the block's final
value (e.g. `launch { delay(10) }`, where `T = Unit` and `delay`'s own resume value already equals `Unit`),
forward the `Continuation[T]` `invoke` received DIRECTLY into that one suspend call. If it suspends
(`COROUTINE_SUSPENDED`), return that sentinel from `invoke` unchanged; when the delayed operation itself
later resumes, it resumes OUR continuation directly — which IS the real completion object
`launch`/`async`'s own internal `AbstractCoroutine` gave to `invoke`, so resuming it correctly completes
the whole `Job`/`Deferred`.

**Real, executed proof** (`ReverseBridgeSpikeTest`, test 1 — PASSED both legs):

```scala
val block = new ReverseSuspendBlock[Unit]({
  val continuation = summon[KettleContinuation[Unit]]
  val raw: AnyRef = DelayKt.delay(10L, continuation.asInstanceOf[KotlinContinuation[Any]])
  raw match
    case CoroutineSuspended() => CoroutineSuspended.instance
    case _                    => ()
})
val resultJob = BuildersKt.launch(scope, EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, block)
// resultJob.isCompleted becomes true after the real delay(10) elapses -- observed for real.
```

### Pattern 3: a multi-step body needs a real, small continuation-chaining step (REAL BUG FOUND AND FIXED)

**What goes wrong if you skip this:** the FIRST version of this research's own `async` spike (block body:
`delay(10); then return 42`) forwarded the outer `Continuation[Integer]` DIRECTLY into `DelayKt.delay`,
exactly like Pattern 2. It compiled fine and ran — but threw a REAL
`java.lang.ClassCastException: class scala.runtime.BoxedUnit cannot be cast to class java.lang.Integer` at
the `Await.result` call site.

**Root cause (measured, not guessed):** `DelayKt.delay(long, Continuation<? super Unit>)` resumes ITS OWN
continuation argument with `kotlin.Unit.INSTANCE` when the delay elapses — NOT with the block's own final
value. Forwarding the outer `T`-typed continuation straight into `delay` only produces the correct result
when `delay` is the LAST thing the block does AND `T = Unit` (Pattern 2). The moment there is a follow-up
step after the suspend call (here: "then return 42"), the outer continuation must NOT be handed straight to
`delay` — it must be resumed EXPLICITLY, with the real computed value, by a small intermediate
`Continuation[Unit]` this pattern hand-builds. This is a miniature, single-step version of what kotlinc's
own generated `BaseContinuationImpl.resumeWith`/label-switch machinery does automatically for a
compiler-generated `SuspendLambda` (Phase 64's own measured bytecode, `evidence/64-01-*`: `this` is passed
as its OWN suspend call's continuation, and its `resumeWith` re-enters `invokeSuspend` via the stored
`label` field) — a hand-authored Scala bridge has no compiler-generated label switch, so it must build this
chaining explicitly, one step at a time.

**The fix (real, executed, PASSED both legs after this fix):**

```scala
val block = new ReverseSuspendBlock[java.lang.Integer]({
  val outer = summon[KettleContinuation[java.lang.Integer]]
  val delayStep = new KotlinContinuation[Any]:
    override def getContext: kotlin.coroutines.CoroutineContext = outer.getContext
    override def resumeWith(result: Any): Unit =
      result match
        case failure: kotlin.Result.Failure => outer.resumeWith(result)
        case _                              => outer.resumeWith(java.lang.Integer.valueOf(42))
  val raw: AnyRef = DelayKt.delay(10L, delayStep)
  raw match
    case CoroutineSuspended() => CoroutineSuspended.instance
    case _                    => java.lang.Integer.valueOf(42) // delay completed synchronously; same "then" step inline
})
val deferred: Deferred[Int] =
  BuildersKt.async(scope, EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, block)
    .asInstanceOf[Deferred[Int]]
```

**When to use:** any block body with more than one logical step (a suspend call followed by further
computation, or two sequential suspend calls). **Recommendation for the planner:** extract this pattern into
a small, reusable, generic helper (e.g. `SuspendStep[A, T](andThen: A => T | CoroutineSuspended)` building
the intermediate `Continuation[A]`) rather than hand-writing it inline at every call site — this research
proves the MECHANISM works; generalizing it to an arbitrary number of chained steps (not just two) is real
design work the planner should scope explicitly, not assume is trivial. A fully general N-step chain is
architecturally equivalent to hand-building a tiny CPS monad/trampoline over `Continuation`; this research
proves the two-step case end-to-end and identifies the generalization as real, non-trivial follow-on design
work (see "Open Questions").

### Pattern 4: consuming `Deferred<T>.await()` — the EXISTING FORWARD bridge, zero new code

**What:** `Deferred.await()` is an ORDINARY suspend function — real `javap` on the Phase-65-derived
`Deferred` interface: `public abstract java.lang.Object await(kotlin.coroutines.Continuation<? super T>);`
— and Phase 65's own derivation ALREADY maps it through the standard suspend-fun treatment (confirmed by
this research's own spike hitting a real compile error when calling it with an explicit `Continuation`
argument: `too many arguments for method await in trait Deferred: () (using $completion:
kotlin.coroutines.Continuation[Nothing]): Nothing | dev.kettle.runtime.CoroutineSuspended` — the derived
signature already takes ZERO explicit arguments, only a `using Continuation` clause, exactly like every
other Kettle-derived suspend fun).

**When to use:** SC3's "a real `Deferred<T>.await()` value ... is consumable from Scala" — call it exactly
like any other Kettle-derived suspend function, through the EXISTING `Future.fromSuspend`. No new bridge
code is needed for this half at all.

**Real, executed proof:**

```scala
val awaited: Future[Int] = Future.fromSuspend[Int](deferred.await())
val result = Await.result(awaited, 5.seconds)
// result == 42, real JVM, both Scala legs
```

**A real, measured footgun to flag for the planner:** in the spike, `BuildersKt.async(...)`'s own return
type inferred as `Deferred[Nothing]`, not `Deferred[Int]` — because the `block` argument's STATIC Scala
type is the erased `Function2[AnyRef, AnyRef, AnyRef]` triple, carrying no Scala-visible generic evidence
for `T` at the `async<T>` call site. The spike worked around this with an explicit
`.asInstanceOf[Deferred[Int]]` cast. **The real `async[T]` wrapper function this phase builds should pin
`T` via its OWN Scala generic signature** (`def async[T](scope: CoroutineScope)(block: ...): Deferred[T] =
BuildersKt.async(...).asInstanceOf[Deferred[T]]`) so callers never need to cast by hand — the cast still
happens once, inside the wrapper, but is invisible to callers.

### Anti-Patterns to Avoid

- **Replicating kotlinc's `SuspendLambda`/`create`/`label`-field state machine** — reconfirmed unnecessary
  (Phase 64's own Pitfall 1, reconfirmed by this research: the plain `Function2` erased-invoke shape is
  sufficient and is what was actually proven working).
- **Forwarding the outer `Continuation[T]` directly into an inner suspend call when the block does anything
  AFTER that call** — real, measured `ClassCastException`, see Pattern 3. Only correct when the inner
  suspend call's own resume type already equals `T` AND it is the LAST thing the block does.
- **Assuming `BuildersKt` needs to be added to Phase 65's derived slice** — real measurement shows it does
  not; the plain overloads are ordinary classfile-interop-visible without any Kettle involvement.
- **Manually threading a raw `kotlin.coroutines.Continuation` into `Deferred.await()`** — real, measured
  compile error; Phase 65's own derivation already gives `await()` the idiomatic zero-arg
  `using Continuation` shape. Call it exactly like any other Kettle-derived suspend fun.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Getting the `COROUTINE_SUSPENDED` sentinel | A fresh reflection lookup, a new IntrinsicsKt wrapper | `dev.kettle.runtime.CoroutineSuspended` (existing, in `kettle-runtime`, already reflection-safe via `MethodHandles.publicLookup()`) | Already built, already proven, already reused correctly by this research's own real spike — `kettle-coroutines-runtime` already depends on `:kettle-runtime`. |
| Driving a `Continuation`-based suspend call from Scala | A new from-scratch CPS driver | `dev.kettle.runtime.Continuation[T]` (existing type alias) plus the `given`/pattern-match idiom `FutureContinuation`/`Future.fromSuspend` already establish | Proven, minimal, exactly what the real spike used with zero modification needed. |
| Consuming `Deferred<T>.await()` from Scala | A new "reverse-direction await adapter" | The EXISTING `Future.fromSuspend` (FORWARD bridge, `kettle-runtime`, unmodified since v1.7/Phase 56) | Real, measured: `await()` is an ordinary Kettle-derived suspend fun, needs nothing new. |
| Calling `launch`/`async` with default `context`/`start` | A new Kotlin-side `$default`-bridge derivation for `BuildersKt` | A plain Scala wrapper function with Scala-native default parameter values, calling the plain (already classfile-visible, already-derivation-free) 4-arg overload directly | Real measurement: `DEFAULTBRIDGE-01`'s current candidate generation is broken for this exact shape (see Common Pitfalls); the plain overload is fully proven working with zero mapper changes. |

**Key insight:** every mechanism this phase needs already exists somewhere in the codebase
(`kettle-runtime`'s CPS-intrinsics pattern, `kettle-runtime`'s FORWARD bridge, Phase 65's derived
`Job`/`CoroutineScope`/`Deferred` types, and even the plain, undereived `BuildersKt`/`CoroutineStart`
classfiles, which need no Kettle involvement at all) — this phase's real, novel work is (a) ONE new
`Function2`-implementing bridge class plus (b) the multi-step continuation-chaining helper Pattern 3
identifies as genuinely new design territory.

## Common Pitfalls

### Pitfall 1: Assuming `DEFAULTBRIDGE-01` already handles `launch$default`/`async$default` correctly

**What goes wrong:** CONTEXT.md's own locked decision says to reuse `DEFAULTBRIDGE-01` for `context`/`start`.
Real measurement (this research: a scratch, reverted `build.gradle.kts` edit adding `BuildersKt` +
`CoroutineStart` to Phase 65's derivation slice, then running `deriveCoroutinesSlice --offline` for real)
shows this does NOT work as-is.

**Why it happens:** `launch`/`async` declare `context: CoroutineContext = EmptyCoroutineContext` and
`start: CoroutineStart = CoroutineStart.DEFAULT` as the FIRST two value parameters, with the non-default
`block` param THIRD (a "non-trailing drop" — the defaulted params are not last). Real, measured derivation
report output:

```
Kettle: skipped kettle: expected kotlinx/coroutines/BuildersKt.launch$default(Lkotlinx/coroutines/CoroutineScope;Lkotlinx/coroutines/CoroutineStart;Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/CoroutineContext;ILjava/lang/Object;)Lkotlinx/coroutines/Job;, but that host declares no such member; skipped
Kettle: skipped kettle: expected kotlinx/coroutines/BuildersKt.launch$default(Lkotlinx/coroutines/CoroutineScope;Lkotlin/coroutines/CoroutineContext;Lkotlin/jvm/functions/Function2;Lkotlinx/coroutines/CoroutineStart;ILjava/lang/Object;)Lkotlinx/coroutines/Job;, but that host declares no such member; skipped
```

Neither candidate matches the REAL, `javap`-confirmed descriptor (Phase 64's own evidence, reconfirmed):
`(CoroutineScope, CoroutineContext, CoroutineStart, Function2, int, Object)` — i.e. exactly the declared
source order (receiver, context, start, block) with the trailing mask+marker appended. The mapper's
candidate-generation logic (upstream of `DefaultForwarderRuntimeBacking.kt`, which only VERIFIES a given
candidate against the real classfile and safely skips on mismatch — it never emits wrong bytecode) produces
the wrong ordering for this "two leading defaults, one trailing non-default functional param" shape — a
combination Phase 39's own original `DEFAULTBRIDGE-01` test cases apparently never exercised.

**How to avoid:** either (a) fix the mapper's default-forwarder candidate generation for this shape (real
follow-on mapper work, scope unknown — not investigated further by this research, which is scoped to
`kettle-coroutines-runtime`, not `kettle-mapper`/`kettle-tasty-emitter`), or (b) sidestep it entirely: call
the plain 4-arg `BuildersKt.launch`/`.async` overloads directly (proven, real, working today) from a
hand-written Scala wrapper function using Scala-native default parameter values. **This research recommends
(b) for this phase** — it is fully proven, requires zero mapper/emitter changes, and does not block or
conflict with a future, separate fix to `DEFAULTBRIDGE-01` for other consumers of this shape. This is a
genuine departure from CONTEXT.md's literal "reuse DEFAULTBRIDGE-01" instruction, disclosed here explicitly
per this role's own honesty discipline — the planner should make the explicit call, not have it made
silently.

**Warning signs:** any derivation-report line reading `"...\$default(...), but that host declares no such
member..."` for `launch$default`/`async$default`/`runBlocking$default`.

### Pitfall 2: Forwarding the wrong `Continuation` into an inner suspend call

See Pattern 3 above — a real, measured `ClassCastException`, root-caused and fixed. Warning sign: a block
body with more than one logical step, tested only with a suspend call whose OWN resume type happens to
equal the block's `T` (masking the bug, since Pattern 2's naive approach appears to "just work" until a
`T`-changing follow-up step is added).

### Pitfall 3: Assuming `CoroutineScope.coroutineContext`'s known `IncompatibleClassChangeError` blocks this phase

Phase 65 disclosed (not fixed) a real-JVM `IncompatibleClassChangeError` on `scope.coroutineContext`
(`65-GATE-EVIDENCE.md` Structurally-open #2). **This does NOT block Phase 66.** A hand-authored reverse-
bridge block never needs to call `CoroutineScope.coroutineContext` — the ambient coroutine context is
already available via the Continuation's own `getContext()` (used directly in this research's own real
spike, e.g. `outer.getContext` in Pattern 3), which is unaffected by the `CoroutineScope`-specific bug.
Simply never reference `scope.coroutineContext` inside the bridge's own implementation code, and the bug is
moot for this phase's purposes.

### Pitfall 4: Assuming `checkRuntimePurity` applies to `kettle-coroutines-runtime`

**Confirmed, not assumed:** `checkRuntimePurity` is defined ONLY in `kettle-runtime/build.gradle.kts`
(`tasks.register("checkRuntimePurity") { ... }`, scanning only `:kettle-runtime`'s own four configurations
— `compileClasspath`/`runtimeClasspath`/`testCompileClasspath`/`testRuntimeClasspath`). Reading
`kettle-coroutines-runtime/build.gradle.kts` in full (228 lines) confirms NO such task exists there, and
none is inherited (it is a per-module `tasks.register`, not a convention plugin applied project-wide).
Combined with Gradle's directional-configuration argument Phase 65 already established
(`65-GATE-EVIDENCE.md` SC1(d)): `kettle-coroutines-runtime` depending on real `kotlinx-coroutines-core-jvm`
structurally cannot trip a guard that (a) doesn't exist in its own build file and (b) only scans a project
it depends ON, never a project that depends on it. This phase's own new code has zero purity obligation to
satisfy beyond "don't touch `kettle-runtime/build.gradle.kts`" (frozen-boundary discipline, not a Gradle
mechanism).

## Code Examples

### The full, real, both-legs-passing spike (reconstructed from the now-deleted evidence for this document)

Both tests below were compiled and executed for real via
`./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.ReverseBridgeSpikeTest"`
on 2026-09-30, `-PscalaTestVersion=3.9.0` AND `-PscalaTestVersion=3.3.8`, both green, zero failures, plus a
full `:kettle-coroutines-runtime:test` run confirming zero regression to Phase 65's own `CoroutineTypesTest`/
`DispatchersTest`. The spike file was deleted immediately after (this is research evidence, not production
code); `git status` is clean.

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike, PASSED real JVM both legs
final class ReverseSuspendBlock[T](block: KettleContinuation[T] ?=> T | CoroutineSuspended)
    extends kotlin.jvm.functions.Function2[AnyRef, AnyRef, AnyRef]:
  override def invoke(scope: AnyRef, contObj: AnyRef): AnyRef =
    given continuation: KettleContinuation[T] = contObj.asInstanceOf[KettleContinuation[T]]
    block match
      case CoroutineSuspended() => CoroutineSuspended.instance.asInstanceOf[AnyRef]
      case value                => value.asInstanceOf[AnyRef]

// Test 1 (SC1): launch, single suspend point, PASSED
val job = JobKt.Job(null)
val scope = CoroutineScopeKt.CoroutineScope(job)
val block = new ReverseSuspendBlock[Unit]({
  val continuation = summon[KettleContinuation[Unit]]
  val raw: AnyRef = DelayKt.delay(10L, continuation.asInstanceOf[KotlinContinuation[Any]])
  raw match
    case CoroutineSuspended() => CoroutineSuspended.instance
    case _                    => ()
})
val resultJob = BuildersKt.launch(scope, EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, block)
// polled resultJob.isCompleted -> true after real delay elapsed; resultJob.isCancelled -> false

// Test 2 (SC3): async + Deferred<T>.await() via the existing FORWARD bridge, PASSED
val block2 = new ReverseSuspendBlock[java.lang.Integer]({
  val outer = summon[KettleContinuation[java.lang.Integer]]
  val delayStep = new KotlinContinuation[Any]:
    override def getContext: kotlin.coroutines.CoroutineContext = outer.getContext
    override def resumeWith(result: Any): Unit = result match
      case failure: kotlin.Result.Failure => outer.resumeWith(result)
      case _                              => outer.resumeWith(java.lang.Integer.valueOf(42))
  val raw: AnyRef = DelayKt.delay(10L, delayStep)
  raw match
    case CoroutineSuspended() => CoroutineSuspended.instance
    case _                    => java.lang.Integer.valueOf(42)
})
val deferred: Deferred[Int] =
  BuildersKt.async(scope, EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, block2)
    .asInstanceOf[Deferred[Int]]
val awaited: Future[Int] = Future.fromSuspend[Int](deferred.await())
val result = Await.result(awaited, 5.seconds)
// result == 42
```

### Real derivation-report evidence for Pitfall 1 (BuildersKt scratch experiment, reverted)

```
Kettle: derived .../kotlinx-coroutines-core-jvm-slice-derived.jar — patched=5 created=0 backed=10 skipped=7
Kettle: skipped kettle: expected kotlinx/coroutines/BuildersKt.launch$default(...CoroutineStart...Function2...CoroutineContext...ILjava/lang/Object;)Lkotlinx/coroutines/Job;, but that host declares no such member; skipped
Kettle: skipped kettle: expected kotlinx/coroutines/BuildersKt.launch$default(...CoroutineContext...Function2...CoroutineStart...ILjava/lang/Object;)Lkotlinx/coroutines/Job;, but that host declares no such member; skipped
```
(full transcript reproduced above in "Common Pitfalls"; the real, unmodified `BuildersKt.class` — copied
byte-for-byte into the scratch slice — DOES contain a working `launch$default` with the correct descriptor
`(CoroutineScope, CoroutineContext, CoroutineStart, Function2, int, Object)`, confirmed via
`javap -p kotlinx/coroutines/BuildersKt.class` against the derived jar's own copy of the real classfile —
Kettle's own forwarder-candidate generation is what picked the wrong orderings, not the real bytecode
itself.)

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| N/A — v1.7 only built the FORWARD direction (`Future.fromSuspend`) | This phase adds the REVERSE direction (`Function2`-implementing bridge), reusing the SAME `Continuation`/`CoroutineSuspended` primitives in the opposite role | This phase | The two directions now share one small set of stdlib-only CPS primitives in `kettle-runtime`, used both ways — no duplicated intrinsics-handling code needed. |

**Deprecated/outdated:** none — this is genuinely new territory (no prior Kettle phase built a
Kotlin-callable, Scala-authored CPS value before).

## Open Questions

1. **Does `DEFAULTBRIDGE-01`'s candidate generation get fixed, or does the plain-overload wrapper stay
   permanent?**
   - What we know: the plain-overload wrapper is fully proven, real, working today, with zero mapper
     changes. The `$default`-bridge path is real, measured broken for this exact shape (two leading
     defaults + one trailing non-default functional param).
   - What's unclear: whether a future, OTHER `$default`-bridge consumer with this same shape (leading
     defaults before a trailing non-default param) will need the mapper fixed anyway, making it worth doing
     now vs. deferring. This research did not investigate `kettle-mapper`'s own default-forwarder candidate
     generation source in depth (out of this phase's own module scope, `kettle-coroutines-runtime`).
   - Recommendation: ship the plain-overload wrapper for this phase (fully proven, unblocks COROUTINES-03
     immediately); file the `DEFAULTBRIDGE-01` gap as a named, disclosed residual for a future phase to
     decide on, exactly as Phase 65 did for `CoroutineScope.coroutineContext` and
     `Job.invokeOnCompletion$default`.

2. **How far does the multi-step continuation-chaining helper (Pattern 3) need to generalize?**
   - What we know: the TWO-step case (one suspend call, one follow-up computation) is proven correct, real,
     on a real JVM.
   - What's unclear: real Scala-authored `launch`/`async` bodies may want to call MULTIPLE suspend
     functions in sequence (e.g. two Kettle-derived suspend facades back to back), not just one suspend call
     plus a pure computation. A fully general N-step chain is architecturally a hand-built CPS
     trampoline/monad over `Continuation` — real, buildable (the same primitives this research already
     proved out compose), but genuinely more design/implementation work than the two-step case, and not
     attempted by this research (scoped to proving the MECHANISM works, not to building the fully general
     combinator library).
   - Recommendation: the planner should explicitly scope how general the composition helper needs to be for
     this phase's own SC1/SC3 (which only require ONE suspend call each, so the two-step pattern already
     suffices) vs. deferring full N-step generality to a later phase/need.

3. **Should `Job.invokeOnCompletion` be exposed through this phase's own wrapper, given its pre-existing
   `invokeOnCompletion$default` skip (Phase 65's own disclosed residual)?**
   - What we know: `Job`'s plain (non-`$default`) `invokeOnCompletion(Function1)` overload is present on the
     already-derived `Job` interface and untouched by this residual.
   - What's unclear: whether any of this phase's own SC1-SC3 require it at all (they do not, on their own
     literal wording).
   - Recommendation: out of scope for this phase; leave as Phase 65's own disclosed residual, unless a
     concrete SC forces it.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`kettle-coroutines-runtime`'s existing test setup, Phase 65 — `src/test/scala`) |
| Config file | `kettle-coroutines-runtime/build.gradle.kts` (`useJUnitPlatform()`) |
| Quick run command | `./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=<3.3.8\|3.9.0>` |
| Full suite command | `./gradlew check` (both Scala matrix legs, per this project's own worktree-parallel convention) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COROUTINES-03 (SC1) | `launch { ... }` with a Scala-constructed block executes correctly on a real JVM | unit (real JVM) | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.<NewTestClass>"` | ❌ Wave 0 — the real test file this research prototyped was deleted (research evidence, not production code); the planner's own Wave 0 must create the permanent version |
| COROUTINES-03 (SC2) | Bridge uses only stdlib `FunctionN`/`Continuation`/`IntrinsicsKt`, zero `checkRuntimePurity` relaxation | structural/manual | `grep` for non-stdlib imports in the new bridge file; `./gradlew --offline :kettle-runtime:checkRuntimePurity` stays green (unaffected, see Pitfall 4) | ❌ Wave 0 |
| COROUTINES-03 (SC3) | Real `Deferred<T>.await()` consumable from Scala, correct result, real JVM | unit (real JVM) | same test file as SC1, via `Future.fromSuspend(deferred.await())` | ❌ Wave 0 |

### Sampling Rate

- **Per task commit:** `./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0`
- **Per wave merge:** both legs (`-PscalaTestVersion=3.3.8` and `3.9.0`), plus
  `:kettle-runtime:checkRuntimePurity` to reconfirm the frozen-boundary claim
- **Phase gate:** full both-legs blanket gate (`./scripts/blanket-gate.sh`) before `/gsd:verify-work` —
  same environmental caveat (Maven Central 429) Phases 62.1/62.2/63/65 are all independently, currently
  blocked on; disclose the same way if it recurs, never force to green.

### Wave 0 Gaps

- [ ] A new, PERMANENT test file (e.g. `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/ReverseBridgeTest.scala`) — this research's own spike proved the mechanism but was deleted (evidence-only, per this role's own convention of not leaving research-authored production/test code behind); the planner's Wave 0 must author the real, kept version, covering SC1 (launch), SC3 (async + await), and ideally the multi-step chaining pattern (Pattern 3) as its own explicit regression case.
- [ ] The new bridge production file itself (`ReverseSuspendBlock` or planner's own chosen name) — does not exist yet; this research proved the design in a throwaway test file only, never as production `src/main` code.

## Sources

### Primary (HIGH confidence — real, live measurements taken today, this research session)

- Real `shasum -a 256` re-hash of the actual `kotlinx-coroutines-core-jvm-1.8.0.jar` `kettle-coroutines-runtime` resolves against — confirmed byte-identical to Phase 64's own measured jar.
- Real, throwaway, offline `./gradlew --offline :kettle-coroutines-runtime:test` compile-and-execute of a hand-authored `Function2` reverse-bridge spike, both Scala legs (3.3.8, 3.9.0) — PASSED, then deleted (evidence reproduced in this document; `git status` clean).
- Real, throwaway, offline `./gradlew --offline :kettle-coroutines-runtime:deriveCoroutinesSlice --rerun-tasks` with `BuildersKt`/`CoroutineStart` scratch-added to the slice entries — real derivation-report output showing the `DEFAULTBRIDGE-01` candidate-generation gap; `build.gradle.kts` reverted via `git checkout --` immediately after (`git diff --stat` empty, confirmed).
- Real `javap -p` against both the derived and plain `Deferred`/`BuildersKt`/`Job`/`IntrinsicsKt` classfiles from the actual pinned jar.
- `kettle-runtime/build.gradle.kts` (read in full) and `kettle-coroutines-runtime/build.gradle.kts` (read in full) — direct confirmation `checkRuntimePurity` is defined only in the former.

### Secondary (reused, already-committed evidence from prior phases, re-verified not merely cited)

- `.planning/phases/64-coroutines-ground-truth-spike/64-RESEARCH.md` and `evidence/64-01-suspend-lambda-abi-javap.txt` — the ABI shape, reconfirmed accurate against the actual pinned jar (see "Standard Stack").
- `.planning/phases/65-.../65-GATE-EVIDENCE.md` — the `CoroutineScope.coroutineContext` residual (confirmed non-blocking for this phase, see Pitfall 3) and the SC1(d) directional-configuration purity argument (reused, not re-derived, for Pitfall 4).
- `kettle-runtime/src/main/scala/dev/kettle/runtime/{Continuation,FutureContinuation,CoroutineSuspended}.scala` — read in full, reused directly (unmodified) by the real spike.

## Metadata

**Confidence breakdown:**
- Bridge mechanism (Function2 erased-invoke, single- and multi-step composition): HIGH — real, executed, both Scala legs, both directions (launch and async+await).
- `$default`-bridge gap: HIGH — real, measured derivation-report output, root-caused against the real classfile.
- `checkRuntimePurity` non-applicability: HIGH — confirmed by reading both build files in full, not inferred.
- Multi-step generalization (N > 2 steps): MEDIUM — the mechanism is proven for 2 steps; full generality is reasoned from the same primitives but not itself executed.

**Research date:** 2026-09-30
**Valid until:** the bridge mechanism and `$default` gap are tied to `kotlinx-coroutines-core-jvm:1.8.0`'s
own compiled shape and Kettle's own current `DefaultForwarderRuntimeBacking`/mapper code — re-check only if
either changes (a `kotlinx-coroutines` major/minor bump, or a `DEFAULTBRIDGE-01`-area mapper change).

---
*Phase: 66-launch-async-reverse-bridge*
*Researched: 2026-09-30*
