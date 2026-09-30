# Phase 67: Flow/FlowCollector Support - Research

**Researched:** 2026-09-30
**Domain:** Kotlin `kotlinx.coroutines.flow.Flow<T>`/`FlowCollector<T>` real compiled ABI shape; whether
Phase 66's `Function2`-erased-invoke reverse-bridge pattern transfers to `FlowCollector`; whether `Flow`
needs Kettle derivation at all; identifying a real non-`reified` vs. `reified` `Flow` operator pair
**Confidence:** HIGH — every load-bearing claim below is backed by a real, today-executed `javap`
disassembly against the actual cached `kotlinx-coroutines-core-jvm-1.8.0.jar` (byte-identical, re-hashed,
to the jar Phases 64/65/66 measured), or a real, throwaway, offline-compiled-and-executed Scala spike
added directly to `kettle-coroutines-runtime/src/test/scala`, run on BOTH Scala matrix legs (LTS 3.3.8,
latest 3.9.0), then deleted before this document was written (`git status` confirmed clean)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions (mechanism family)

- Reuse the FORWARD-direction CPS bridge pattern (`kettle-runtime`'s `FutureContinuation`/`Continuation`) —
  `Flow.collect` is Kotlin calling into a suspend-shaped operation, conceptually closer to "Kotlin drives a
  Continuation Kettle provides" (forward direction) for the `collect` call itself, but a Scala-authored
  `FlowCollector.emit` override is Kotlin calling INTO Scala code (reverse direction, Phase 66's own
  pattern) for each emitted value. Both directions likely compose in this one phase — confirm the exact
  split via research, do not assume only one direction is needed.
- No Reactive-Streams-shaped vocabulary (`Subscription`/`request(n)`, backpressure protocols) anywhere in
  the facade — `Flow`'s own actual Kotlin-native shape (suspend-based, not push/pull subscription-based) is
  the only contract surface.

### Claude's Discretion

- Exact Scala-facing API shape for constructing/consuming a `Flow<T>` facade is Claude's/research's
  discretion, informed by consistency with `kettle-coroutines-runtime`'s existing conventions
  (Phase 65's type aliases, Phase 66's `launch`/`async` extension-method wrappers).
- Which specific non-`reified` operator becomes the required proof fixture is a research finding, not a
  locked decision — pick whatever real measurement shows is both non-reified and representative.

### Deferred Ideas (OUT OF SCOPE)

None — discussion stayed within phase scope. Structured concurrency/cancellation proof (Phase 68) and the
full milestone acceptance proof (Phase 69) are explicitly NOT this phase's concern.

### Honest scoping note carried over from CONTEXT.md (restated, now resolved by real measurement below)

CONTEXT.md explicitly flagged that Phase 64's spike never measured `Flow`/`FlowCollector`'s own real
compiled shape, and speculated `FlowCollector.emit` might be `Function2`-shaped like `launch`/`async`'s
`block` parameter, "confirm or refute this structural transfer with real code, not assumption." **Real
measurement below REFUTES that speculation**: `FlowCollector.emit` is an ordinary suspend INTERFACE
method (single abstract method on a plain Kotlin interface), not a `Function2`-typed lambda parameter at
all. See "Architecture Patterns" below for the full, measured shape.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COROUTINES-04 | Scala code can collect a real Kotlin `Flow<T>` by implementing `FlowCollector<T>` correctly, including at least one non-`reified`-generic `Flow` operator exercised end-to-end (verified distinct from any `reified`-generic operator, which cannot be called from outside Kotlin source at all). | Fully measured this session, both SC1 (real `FlowCollector<T>` implementation collecting `flowOf(1,2,3)` end-to-end) and SC2 (`onEach` proven non-reified and working; `filterIsInstance()` proven reified and unreachable), via a real, throwaway, offline `kotlinc`-free (no Kotlin compilation needed at all — see below) Scala spike built directly inside `kettle-coroutines-runtime`, executed on both Scala legs. SC3 (no Reactive-Streams vocabulary) confirmed structurally: the measured API surface (`Flow`, `FlowCollector`, `FlowKt`'s operators) is 100% suspend/`Continuation`-shaped; zero `Subscription`/`Subscriber`/`Publisher`/`request(n)` symbols appear anywhere in what was measured. |

</phase_requirements>

## Summary

This phase's entire mechanism was built and REAL-JVM-PROVEN during research, exactly as Phases 65/66's own
researchers did — not read about, not assumed from `kotlinx-coroutines` familiarity. A throwaway Scala test
file (`FlowResearchSpikeTest.scala`) was added directly to `kettle-coroutines-runtime/src/test/scala`,
compiled via the project's own real Gradle/scalac toolchain, executed on a real JVM on both Scala legs
(`-PscalaTestVersion=3.3.8` and the plain/LTS default, plus `3.9.0`), then deleted (`git status` confirmed
clean; `git diff --stat -- kettle-coroutines-runtime/build.gradle.kts` confirmed empty — zero derivation-slice
changes were needed).

Six things were measured for real, none assumed:

1. **`Flow<T>.collect(FlowCollector<? super T>, Continuation<? super Unit>): Object` and
   `FlowCollector<T>.emit(T, Continuation<? super Unit>): Object` are BOTH ordinary suspend INTERFACE
   methods — NOT `Function2`-shaped lambda parameters.** Real `javap -v` on the actual cached
   `kotlinx-coroutines-core-jvm-1.8.0.jar`'s `Flow.class`/`FlowCollector.class` confirms this: each is a
   single abstract method on a plain Kotlin interface, structurally IDENTICAL in shape to
   `Deferred<T>.await(Continuation<? super T>): Object` (Phase 65's own already-derived, already-proven
   member) — not to `launch`/`async`'s `block: Function2<CoroutineScope, Continuation<? super T>, Object>`
   parameter (Phase 64/66's own measured shape). **This directly refutes CONTEXT.md's own speculative
   "confirm or refute" question**: the `Function2`-erased-invoke reverse-bridge pattern Phase 66 built does
   NOT transfer to `FlowCollector` — a completely different, and in fact SIMPLER, mechanism applies: Scala
   directly implements the Kotlin interface, the same way any JVM language implements any single-abstract
   suspend-method interface.

2. **A Scala class directly implementing `kotlinx.coroutines.flow.FlowCollector<T>` (`extends
   FlowCollector[T]`, `override def emit(value: T, continuation: kotlin.coroutines.Continuation[? >:
   kotlin.Unit]): AnyRef`) genuinely works — compiled and real-JVM-executed against `FlowKt.flowOf(1, 2, 3)`
   on both Scala legs, collecting the correct values in order.** No `Function2` bridge, no
   `SuspendLambda`-replica, nothing beyond an ordinary Scala class extending an ordinary Kotlin interface.

3. **`Flow`/`FlowCollector`/`FlowKt` need ZERO Kettle derivation** — confirmed by running the entire real
   spike WITHOUT touching `kettle-coroutines-runtime/build.gradle.kts`'s `deriveCoroutinesSlice` task or its
   `sliceEntries` list at all; `deriveCoroutinesSlice` stayed `UP-TO-DATE` across every run. This exactly
   mirrors Phase 66's own `BuildersKt` finding: `Flow`/`FlowCollector`/`FlowKt` are plain, generic,
   classfile-interop-visible Kotlin interfaces/file-facades with no value classes, no `@JvmStatic`-object
   members, no default-argument `$default` bridges anywhere in the surface this phase needs — ordinary Java/
   Kotlin-classfile interop handles them completely.

4. **`Flow.collect` genuinely needs the FORWARD bridge** (Scala calling INTO a real Kotlin suspend function,
   driven by `kettle-runtime`'s existing, unmodified `Future.fromSuspend` plus an explicit
   `kotlin.coroutines.Continuation` argument — NOT the idiomatic Kettle-derived "zero-arg, `using
   Continuation`" sugar, since `Flow`/`FlowCollector` are undereived). This is structurally IDENTICAL to how
   `TestCoroutines.scala`'s own `delay` helper already consumes the undereived `DelayKt.delay` — no new
   mechanism, reuse as-is.

5. **A real non-`reified` operator (`onEach`) and a real `reified` operator (`filterIsInstance<R>()`) were
   both measured directly from the real `FlowKt`/`FlowKt__TransformKt` bytecode, and both were exercised end
   to end — proving the distinction SC2 requires, not assuming it.** `onEach`'s `Function2`-typed
   value-transform parameter DOES need a small bridge — but it is a DIFFERENT `Function2` shape than Phase
   66's `ReverseSuspendBlock` (which ignores its first argument, the `CoroutineScope` receiver): `onEach`'s
   `Function2` receives the EMITTED VALUE as its first argument, not an ignorable receiver. A new, small,
   sibling bridge class (real, measured, working — see "Architecture Patterns" Pattern 2) is needed for this
   shape. `filterIsInstance()`'s 0-arg, `reified`-backing overload is compiled `ACC_SYNTHETIC` and is
   UNREACHABLE from ordinary Scala source at all (a real, measured compile error: scalac's overload
   resolution silently resolves to the DIFFERENT, 2-arg, `KClass`-taking overload instead, producing "not
   enough arguments" rather than resolving to the reified-backing one) — a stronger negative control than a
   mere runtime throw. Forcing the call via reflection produces a real, measured
   `UnsupportedOperationException: This function has a reified type parameter and thus can only be inlined
   at compilation time, not called directly.`

6. **No Reactive-Streams-shaped vocabulary was needed anywhere, confirmed structurally.** Every symbol this
   phase's mechanism touches (`Flow`, `FlowCollector`, `Continuation`, `CoroutineSuspended`,
   `Future.fromSuspend`) is suspend/CPS-shaped; zero `Subscription`/`Subscriber`/`Publisher`/`request(n)`
   symbols appear anywhere in the real, measured `Flow`/`FlowCollector`/`FlowKt` API surface itself (it is
   fundamentally not a push/pull, backpressure-protocol-based design at the JVM level — `collect`/`emit` are
   ordinary suspend calls, full stop).

**Primary recommendation:** build Phase 67 as a small set of NEW Scala facade files in
`kettle-coroutines-runtime` (no new module, no mapper/emitter/derivation-slice changes at all): (a) a
`ScalaFlowCollector[T]`-style class directly implementing `kotlinx.coroutines.flow.FlowCollector<T>`
(Pattern 1 below); (b) a `collect`-style extension/helper reusing `Future.fromSuspend` + explicit
`Continuation` (Pattern 3 below, mirroring `TestCoroutines.delay`); (c) a NEW, small `Function2` sibling
bridge (distinct from `ReverseSuspendBlock`) for value-transform operators like `onEach`/`filter`/`map`
(Pattern 2 below); (d) type aliases for `Flow[+T]`/`FlowCollector[-T]` in `types.scala`, matching the
existing `Job`/`CoroutineScope`/`Deferred[+T]` convention. Prove SC1/SC2 end to end with `onEach` (real,
measured, working) as the non-`reified` fixture and `filterIsInstance()` (real, measured, refused two
different ways) as the `reified` negative control.

## Standard Stack

### Core

| Library | Version measured | Purpose | Why this exact coordinate |
|---------|-------------------|---------|----------------------------|
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | **1.8.0** — re-hashed this session, `sha256 9860906a1937490bf5f3b06d2f0e10ef451e65b95b269f22daf68a3d1f5065c5`, byte-identical to Phases 64/65/66's own measured jar | `kotlinx.coroutines.flow.{Flow, FlowCollector, FlowKt}` — the real classes this phase's facade calls into/implements | Already pinned by Phase 65's `gradle/libs.versions.toml`; no version change needed or recommended, matching the "no version churn without a concrete reason" discipline every prior phase in this sub-sequence has followed. |

No new library dependency is needed for this phase — `kettle-coroutines-runtime/build.gradle.kts` already
depends on `:kettle-runtime` and the real coroutines jar (Phase 65). No new `implementation(...)` line, no
`deriveCoroutinesSlice` sliceEntries change, confirmed by running the real spike with zero build-file
modification.

**Version verification:** re-hashed directly from
`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.8.0/.../kotlinx-coroutines-core-jvm-1.8.0.jar`
via `shasum -a 256`, 2026-09-30, this research session — identical to every prior phase's own hash.

## Architecture Patterns

### Recommended project structure (extends Phase 65/66's module, no new module)

```
kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/
├── types.scala                # Phase 65 (Job/CoroutineScope/Deferred[+T]) + this phase's new
│                                 Flow[+T]/FlowCollector[-T] aliases
├── ReverseSuspendBlock.scala   # Phase 66, unchanged — receiver-ignoring Function2 (launch/async block)
├── SuspendChain.scala          # Phase 66, unchanged — suspendThen[A,T], REUSABLE as-is for a
│                                 suspending FlowCollector.emit body (see Don't Hand-Roll)
├── Builders.scala              # Phase 66, unchanged — launch/async wrappers
├── FlowCollector.scala         # NEW (proposed name): the Scala-implements-FlowCollector<T> class
├── FlowOperatorBlock.scala     # NEW (proposed name): the value-threading Function2 sibling bridge for
│                                 onEach/filter/map/transform-shaped operators
└── Flow.scala                  # NEW (proposed name): `collect`/consumption helper reusing
                                   Future.fromSuspend, mirroring TestCoroutines.delay's own pattern
```

### Pattern 1: a Scala class directly implements `FlowCollector<T>` (REAL, PROVEN — the core SC1 mechanism)

**What:** `FlowCollector<T>.emit(T, Continuation<? super Unit>): Object` is a plain suspend interface
method — real `javap -v` on `FlowCollector.class`:

```
// Source: real javap -v against the actual cached kotlinx-coroutines-core-jvm-1.8.0.jar
public interface kotlinx.coroutines.flow.FlowCollector<T> {
  public abstract java.lang.Object emit(T, kotlin.coroutines.Continuation<? super kotlin.Unit>);
    descriptor: (Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
    Signature: (TT;Lkotlin/coroutines/Continuation<-Lkotlin/Unit;>;)Ljava/lang/Object;
}
```

A Scala class can simply `extends FlowCollector[T]` and override `emit` with an ordinary generic-interface
override — scalac synthesizes the erasure bridge automatically, exactly as it would for any Java/Kotlin
generic interface. **No `Function2`/erased-invoke bridge is needed at all** — this is structurally simpler
than Phase 66's reverse bridge, not a variant of it.

**Example (real, executed on a real JVM, both Scala legs, this research session — reproduced from the
now-deleted spike, `FlowResearchSpikeTest.scala`):**

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike (deleted after
// measurement; git status clean). PASSED on real JVM, both Scala legs (LTS 3.3.8, latest 3.9.0).
final class ScalaCollector[T](onValue: T => Unit) extends FlowCollector[T]:
  override def emit(value: T, continuation: kotlin.coroutines.Continuation[? >: kotlin.Unit]): AnyRef =
    onValue(value)
    kotlin.Unit.INSTANCE
```

**A real, measured, disclosed gap in this simplified shape:** the spike's `onValue: T => Unit` is a PLAIN
function — it always completes `emit` synchronously and never itself suspends. A production facade's
`emit` body will often need to call further suspend functions (e.g. write to a channel, await another
bridged `Deferred`) — which means `emit` itself may need to return the `CoroutineSuspended` sentinel and
resume the continuation it was handed LATER, exactly like Phase 66's own multi-step `suspendThen` pattern.
**This was not exercised end-to-end by this research's own spike** (time-bounded; all three spike tests
completed synchronously within `emit`) — see "Open Questions" below. The mechanism to handle it already
exists and needs zero new design, only a real proof: `SuspendChain.suspendThen[A, T]` (Phase 66) is
GENERIC over any `Continuation[T]`, not specific to `launch`/`async` — it should compose directly with a
suspending `emit` body's own `Continuation[Unit]`, unverified by this research but structurally sound (see
"Don't Hand-Roll").

### Pattern 2: a NEW, value-threading `Function2` bridge for `onEach`/`filter`/`map`/`transform` (REAL, PROVEN)

**What:** real `javap -p` on `FlowKt` shows `onEach`/`filter`/`map`/`mapNotNull`/`transform`/`transformWhile`/
`transformLatest` all take a `Function2`/`Function3`-typed suspend-lambda parameter — the SAME JVM-level
shape (`Function2<AnyRef, AnyRef, AnyRef>`'s single erased `invoke(Object, Object): Object`) Phase 64/66
already measured and proved bridgeable — but the semantics of the FIRST argument differ: `launch`/`async`'s
`Function2`'s first argument is an IGNORABLE `CoroutineScope` receiver (`ReverseSuspendBlock` never
references it); `onEach`'s `Function2`'s first argument IS THE EMITTED VALUE the block needs to act on.
`ReverseSuspendBlock` cannot be reused unmodified for this shape — a new, small sibling class is needed
that THREADS the first argument to the block instead of discarding it.

**Real, measured signature** (`javap -p` against the real jar):
```
public static final <T> kotlinx.coroutines.flow.Flow<T> onEach(
    kotlinx.coroutines.flow.Flow<? extends T>,
    kotlin.jvm.functions.Function2<? super T, ? super kotlin.coroutines.Continuation<? super kotlin.Unit>, ? extends java.lang.Object>);
```

**Example (real, executed on a real JVM, both Scala legs, this research session):**

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike. PASSED both legs.
final class ValueContinuationBlock[T, R](block: T => Continuation[R] ?=> R | CoroutineSuspended)
    extends kotlin.jvm.functions.Function2[AnyRef, AnyRef, AnyRef]:
  override def invoke(value: AnyRef, continuation: AnyRef): AnyRef =
    block(value.asInstanceOf[T])(using continuation.asInstanceOf[Continuation[R]]).asInstanceOf[AnyRef]

// Real usage, both legs green:
val onEachBlock = ValueContinuationBlock[Integer, Unit](v => { seen += v.intValue(); () })
val decorated: Flow[Integer] = FlowKt.onEach(flow, onEachBlock)
```

**When to use:** any `Flow` operator whose `Function2`/`Function3` suspend-lambda parameter needs to observe
the emitted value itself (`onEach`, `filter`, `filterNot`, `map`, `mapNotNull`) — as opposed to `launch`/
`async`'s block, which never receives a meaningful first argument. `transform`/`transformWhile`/
`transformLatest` are `Function3`-shaped (`FlowCollector<R>`, `T`, `Continuation`) — NOT measured end-to-end
by this research (out of this phase's minimum SC2 scope, which only needs ONE non-reified operator), but
structurally the same generalization (a `Function3` sibling threading two arguments instead of one) — flagged
as a real, disclosed follow-on generalization question, not attempted.

### Pattern 3: consuming `Flow.collect` — the EXISTING FORWARD bridge, explicit `Continuation` (REAL, PROVEN)

**What:** `Flow<T>.collect(FlowCollector<? super T>, Continuation<? super Unit>): Object` is an ordinary,
undereived suspend function — real `javap -v`:

```
// Source: real javap -v against the actual cached kotlinx-coroutines-core-jvm-1.8.0.jar
public abstract java.lang.Object collect(kotlinx.coroutines.flow.FlowCollector<? super T>, kotlin.coroutines.Continuation<? super kotlin.Unit>);
  descriptor: (Lkotlinx/coroutines/flow/FlowCollector;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
  Signature: (Lkotlinx/coroutines/flow/FlowCollector<-TT;>;Lkotlin/coroutines/Continuation<-Lkotlin/Unit;>;)Ljava/lang/Object;
```

Since `Flow`/`FlowCollector` are NOT Kettle-derived (see Standard Stack / Don't Hand-Roll), `collect` must
be called with an EXPLICIT `kotlin.coroutines.Continuation` argument — exactly like
`TestCoroutines.scala`'s own existing `delay` helper already does for the undereived `DelayKt.delay`. Reuse
`kettle-runtime`'s existing `Future.fromSuspend` (the FORWARD bridge) unmodified.

**Real, executed proof** (both Scala legs, this research session, then deleted):

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike. PASSED both legs.
def collectAll[T](flow: Flow[T]): List[T] =
  val received = ListBuffer[T]()
  val collector = ScalaCollector[T](v => received += v)
  val future = Future.fromSuspend[Unit] {
    val continuation = summon[Continuation[Unit]]
    val raw: AnyRef =
      flow.collect(collector, continuation.asInstanceOf[kotlin.coroutines.Continuation[Any]])
    raw match
      case CoroutineSuspended() => CoroutineSuspended.instance
      case _                    => ()
  }
  Await.result(future, 5.seconds)
  received.toList

// val flow: Flow[Integer] = FlowKt.flowOf(Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3))
// collectAll(flow).map(_.intValue()) == List(1, 2, 3)   -- real, measured, both legs
```

### Pattern 4: the `reified`-vs-non-`reified` fixture pair (REAL, PROVEN, the required SC2 distinction)

**Non-`reified` fixture chosen: `onEach`.** Real, measured, exercised end-to-end (Pattern 2 above). `filter`/
`map`/`mapNotNull`/`transform`/`transformWhile`/`transformLatest` are ALSO confirmed non-`reified` (plain
`Function2`/`Function3` parameters, real `javap` — no `reified`/synthetic-overload shape found for any of
them) and would work identically; `onEach` was chosen as the simplest (`Function2<T, Continuation<Unit>,
Object>`, no return-value threading needed).

**`reified` fixture found: `Flow<*>.filterIsInstance<R>()`.** Real, measured, TWO independent refusal
mechanisms:

1. **Unreachable via ordinary Scala source, at compile time.** `javap -p` shows TWO overloads:
   `filterIsInstance(Flow<?>)` (0-arg, the `reified`-backing one, compiled `ACC_SYNTHETIC`) and
   `filterIsInstance(Flow<?>, KClass<R>)` (2-arg, ordinary, non-reified, Java-interop-friendly). scalac's
   overload resolution does not see the synthetic one at all — attempting
   `FlowKt.filterIsInstance(flow)` (matching the Kotlin source-level 0-arg call) produces a REAL, measured
   compile error:
   ```
   not enough arguments for method filterIsInstance in object FlowKt:
     (x$0: kotlinx.coroutines.flow.Flow[?], x$1: kotlin.reflect.KClass[R]): kotlinx.coroutines.flow.Flow[R]
   one error found
   ```
   (scalac silently resolves the call to the OTHER, 2-arg overload instead, then complains about arity — it
   never even considers the synthetic 0-arg one.)
2. **Throws at real JVM execution if forced via reflection.** Real, measured, standalone Java reflection
   probe (`ReifiedProbe.java`, this research session, compiled/run directly against the cached jar, not
   kept):
   ```
   Cause class: java.lang.UnsupportedOperationException
   Cause message: This function has a reified type parameter and thus can only be inlined at compilation
   time, not called directly.
   ```
   Root cause, real `javap -c` on `FlowKt__TransformKt.filterIsInstance(Flow)` (the real implementation the
   synthetic 0-arg `FlowKt.filterIsInstance` delegates to): its FIRST bytecode instruction is
   `invokestatic kotlin/jvm/internal/Intrinsics.needClassReification:()V` — the intrinsic Kotlin's own
   compiler inserts specifically to throw when a `reified`-generic inline function is reached WITHOUT being
   inlined at its call site (which is exactly what happens when Scala/Java calls it directly rather than
   Kotlin source inlining it).

This is a stronger, more complete proof than SC2's own literal wording strictly requires ("cannot be called
from outside Kotlin source at all") — both the SOURCE-level unreachability and the RUNTIME-level throw are
measured, not just one.

### Variance (measured, informs the type-alias design)

Real `javap -v` generic signatures: `Flow<T>.collect`'s own parameter signature is
`(Lkotlinx/coroutines/flow/FlowCollector<-TT;>;...)` — a `? super T` (contravariant) USE-site wildcard on
`FlowCollector`, consistent with `Flow<out T>`'s own declaration-site covariance (Kotlin's mandated-wildcard
projection rule: a covariant type param used in a consumer/input position is automatically wildcarded this
way, regardless of the consumed type's own declared variance). `FlowCollector<T>.emit`'s OWN signature uses
`T` directly, unwildcarded, in parameter position — consistent with (but not independently, fully proven by
bytecode alone to BE) `FlowCollector`'s well-known real declaration `fun interface FlowCollector<in T>`
(MEDIUM confidence: this specific declaration-site variance claim is Kotlin-ecosystem common knowledge, not
independently re-verified against the real Kotlin source or a metadata reader this session — flagged
honestly per this role's own discipline, not asserted as directly bytecode-proven the way `Flow<out T>` is).

**Recommendation:** add `type Flow[+T] = kotlinx.coroutines.flow.Flow[T @uncheckedVariance]` and `type
FlowCollector[-T] = kotlinx.coroutines.flow.FlowCollector[T @uncheckedVariance]` to `types.scala`, mirroring
the EXISTING `Deferred[+T]` precedent exactly (Phase 65 already proved `@uncheckedVariance` type aliases
work cleanly for a covariant real Kotlin type with zero downgrade needed).

### Anti-Patterns to Avoid

- **Assuming `FlowCollector.emit` needs Phase 66's `Function2`-erased-invoke reverse bridge.** Real,
  measured refutation: it is an ordinary suspend interface method, structurally like `Deferred.await()`, not
  like `launch`/`async`'s block parameter. Implementing the interface directly is simpler AND correct.
- **Reusing `ReverseSuspendBlock` unmodified for `onEach`/`filter`/`map`-shaped operators.** Real, measured:
  `ReverseSuspendBlock` ignores its first `invoke` argument (correct for `launch`/`async`'s ignorable
  `CoroutineScope` receiver) — but `onEach`'s first argument IS the emitted value, which must be threaded to
  the block, not discarded. A new, small sibling class is needed (Pattern 2).
- **Adding `Flow`/`FlowCollector`/`FlowKt` to `kettle-coroutines-runtime`'s `DeriveKettleSlice`
  `sliceEntries`.** Real, measured: unnecessary — the whole spike ran with zero changes to
  `build.gradle.kts`, `deriveCoroutinesSlice` stayed `UP-TO-DATE` throughout.
- **Calling `FlowKt.filterIsInstance(flow)` (the 0-arg, source-level-idiomatic Kotlin call shape) from
  Scala and expecting a compile error that clearly names the reason.** Real, measured: scalac's own error
  message is misleading ("not enough arguments...") because it silently resolves to the WRONG (2-arg)
  overload rather than reporting "this member is synthetic/reified and cannot be called" — know this before
  writing a Wave-0 negative-control test, so the test asserts the ACTUAL real compile-error text, not an
  assumed one.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Implementing a Scala-authored `FlowCollector<T>` | A `Function2`-erased-invoke reverse-bridge wrapper (Phase 66's shape) | An ordinary Scala class directly `extends FlowCollector[T]` | Real, measured: `FlowCollector.emit` is a plain suspend interface method, not a `Function2` lambda parameter — direct interface implementation is simpler, correct, and proven end-to-end. |
| Deriving TASTY for `Flow`/`FlowCollector`/`FlowKt` | A `DeriveKettleSlice` sliceEntries addition (the Phase 65 mechanism) | Plain Java/Kotlin-classfile interop (zero derivation) | Real, measured: the whole spike compiled and ran with zero build-file changes, mirroring Phase 66's own `BuildersKt` finding exactly. |
| Driving a suspending `Flow.collect` call from Scala | A new FORWARD-bridge mechanism | `kettle-runtime`'s EXISTING, unmodified `Future.fromSuspend` + an explicit `Continuation` argument (same pattern `TestCoroutines.delay` already uses for undereived `DelayKt.delay`) | Real, measured, proven end-to-end; zero new mechanism needed. |
| Handling a `FlowCollector.emit` body that itself needs to suspend (call further suspend functions before completing) | A new, `Flow`-specific continuation-chaining helper | Phase 66's EXISTING, already-generic `SuspendChain.suspendThen[A, T]` (parameterized over ANY `Continuation[T]`, not `launch`/`async`-specific) | Not independently re-verified end-to-end THIS session (a real, disclosed gap — see Open Questions) but structurally sound: `suspendThen`'s own signature takes an arbitrary `outer: Continuation[T]` — a suspending `emit`'s own continuation argument fits this exactly, with zero modification to `SuspendChain.scala` needed. |

**Key insight:** every mechanism this phase needs already exists in some form in this codebase — a plain
Kotlin-interface-implementing Scala class (a pattern this project has used since v1.7 for other interfaces),
the existing FORWARD bridge (`Future.fromSuspend`), and the existing generic continuation-chaining helper
(`suspendThen`). The ONE genuinely new piece of code is the value-threading `Function2` sibling bridge
(Pattern 2) for operators like `onEach` — everything else is direct reuse or a one-line application of an
existing pattern.

## Common Pitfalls

### Pitfall 1: Assuming CONTEXT.md's own `Function2` structural-transfer speculation was correct

**What goes wrong:** building a `Function2`-erased-invoke reverse bridge for `FlowCollector.emit`, mirroring
`ReverseSuspendBlock`, because CONTEXT.md's own domain notes suggested this transfer was likely.
**Why it happens:** `launch`/`async`'s `block` parameter and `FlowCollector.emit` are both "suspend-shaped,
Kotlin-calls-into-Scala" constructs, so it is easy to assume they share the same JVM-level representation.
**How to avoid:** real `javap -v` on `FlowCollector.class` shows a plain suspend interface method, not a
`Function2` type anywhere. Implement the interface directly (Pattern 1).
**Warning signs:** a Phase 67 design document or plan describing `FlowCollector`'s bridge as "the same
`Function2` shape as Phase 66."

### Pitfall 2: Reusing `ReverseSuspendBlock` unmodified for `onEach`/`filter`/`map`

**What goes wrong:** `ReverseSuspendBlock.invoke(scope, continuation)` ignores its first argument — correct
for `launch`/`async`'s ignorable `CoroutineScope` receiver, but WRONG for `onEach`'s `Function2`, whose
first argument is the value the block needs.
**Why it happens:** both are `Function2<AnyRef, AnyRef, AnyRef>` at the JVM level, so it looks like the same
type and is tempting to reuse directly.
**How to avoid:** use the value-threading sibling class (Pattern 2), not `ReverseSuspendBlock`.
**Warning signs:** an `onEach`/`filter`/`map` call site where the block never seems to receive the emitted
value (because it was silently discarded by `ReverseSuspendBlock`'s own ignore-first-arg `invoke`).

### Pitfall 3: Assuming `FlowKt.filterIsInstance(flow)`'s Scala compile error clearly names the cause

**What goes wrong:** writing a Wave-0 negative-control test that expects a compile error mentioning
"synthetic" or "reified", and being surprised when scalac instead reports "not enough arguments."
**Why it happens:** scalac's overload resolution silently prefers the OTHER, visible 2-arg overload rather
than reporting that the 0-arg one is filtered out for being synthetic.
**How to avoid:** know the real, measured error text in advance (quoted verbatim in Pattern 4 above); if the
Wave-0 test needs a compile-time assertion, match on "not enough arguments"/arity, not a "reified" keyword
that will never appear at the Scala compile-error level (it DOES appear at the real JVM runtime-exception
level, if forced via reflection — a separate, also-real proof).
**Warning signs:** a test asserting a compile-error message contains "reified" — this is true only for the
REFLECTION-forced runtime path, not the plain compile-time path.

### Pitfall 4: Treating the spike's synchronous-only `emit` as proof that suspending `emit` bodies work

**What goes wrong:** concluding SC1 is fully proven for ANY `FlowCollector.emit` body, including one that
itself suspends, based on this research's own spike (all three tests completed `emit` synchronously).
**Why it happens:** the spike's own `ScalaCollector` uses a plain `T => Unit` callback with no suspension
path at all — it was sufficient to prove the INTERFACE-implementation mechanism, but not the FULL suspend
lifecycle of a Scala-authored `emit`.
**How to avoid:** the planner's own Wave-0 test suite should include at least one `FlowCollector` whose
`emit` body genuinely suspends (e.g. a real `delay` inside `emit`, chained via `suspendThen`) — this
research flags the mechanism as STRUCTURALLY SOUND (reusing an already-generic primitive) but NOT
independently re-verified end-to-end this session. See Open Questions.
**Warning signs:** a plan's acceptance test only exercises `emit` bodies that never suspend.

## Code Examples

### Full real spike file (reconstructed here for reference; the actual file was deleted after measurement)

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike
// (kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowResearchSpikeTest.scala,
// deleted after measurement; git status clean). PASSED real JVM, both Scala legs (LTS 3.3.8, latest 3.9.0).
package dev.kettle.coroutines

import dev.kettle.runtime.*
import kotlinx.coroutines.flow.{Flow, FlowCollector, FlowKt}
import scala.collection.mutable.ListBuffer
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

final class ScalaCollector[T](onValue: T => Unit) extends FlowCollector[T]:
  override def emit(value: T, continuation: kotlin.coroutines.Continuation[? >: kotlin.Unit]): AnyRef =
    onValue(value)
    kotlin.Unit.INSTANCE

final class ValueContinuationBlock[T, R](block: T => Continuation[R] ?=> R | CoroutineSuspended)
    extends kotlin.jvm.functions.Function2[AnyRef, AnyRef, AnyRef]:
  override def invoke(value: AnyRef, continuation: AnyRef): AnyRef =
    block(value.asInstanceOf[T])(using continuation.asInstanceOf[Continuation[R]]).asInstanceOf[AnyRef]

def collectAll[T](flow: Flow[T]): List[T] =
  val received = ListBuffer[T]()
  val collector = ScalaCollector[T](v => received += v)
  val future = Future.fromSuspend[Unit] {
    val continuation = summon[Continuation[Unit]]
    val raw: AnyRef = flow.collect(collector, continuation.asInstanceOf[kotlin.coroutines.Continuation[Any]])
    raw match
      case CoroutineSuspended() => CoroutineSuspended.instance
      case _                    => ()
  }
  Await.result(future, 5.seconds)
  received.toList

// Test 1 (SC1): real FlowCollector, real flowOf, real values observed -- PASSED both legs
val flow: Flow[Integer] = FlowKt.flowOf(Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3))
assert(collectAll(flow).map(_.intValue()) == List(1, 2, 3))

// Test 2 (SC2, non-reified): onEach exercised end-to-end -- PASSED both legs
val seen = ListBuffer[Int]()
val onEachBlock = ValueContinuationBlock[Integer, Unit](v => { seen += v.intValue(); () })
val decorated: Flow[Integer] = FlowKt.onEach(flow, onEachBlock)
assert(collectAll(decorated).map(_.intValue()) == List(1, 2, 3))
assert(seen.toList == List(1, 2, 3))

// Test 3 (SC2, reified negative control): reflection-forced call throws -- PASSED both legs
val synthetic = classOf[FlowKt].getMethod("filterIsInstance", classOf[Flow[?]])
val ex = assertThrows(
  classOf[java.lang.reflect.InvocationTargetException],
  () => synthetic.invoke(null, flow),
)
assert(ex.getCause.isInstanceOf[UnsupportedOperationException])
assert(ex.getCause.getMessage.contains("reified"))
```

### Real `javap -v` disassembly, `Flow`/`FlowCollector` (the full ABI shape)

```
// Source: real javap -v against kotlinx-coroutines-core-jvm-1.8.0.jar (sha256 9860906a...5065c5)
public interface kotlinx.coroutines.flow.Flow<T> {
  public abstract java.lang.Object collect(kotlinx.coroutines.flow.FlowCollector<? super T>, kotlin.coroutines.Continuation<? super kotlin.Unit>);
    descriptor: (Lkotlinx/coroutines/flow/FlowCollector;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
    Signature: (Lkotlinx/coroutines/flow/FlowCollector<-TT;>;Lkotlin/coroutines/Continuation<-Lkotlin/Unit;>;)Ljava/lang/Object;
}

public interface kotlinx.coroutines.flow.FlowCollector<T> {
  public abstract java.lang.Object emit(T, kotlin.coroutines.Continuation<? super kotlin.Unit>);
    descriptor: (Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
    Signature: (TT;Lkotlin/coroutines/Continuation<-Lkotlin/Unit;>;)Ljava/lang/Object;
}
```

### Real, measured negative-control evidence (`filterIsInstance`, the reified fixture)

```
// Source: real, standalone java/javac probe against the real cached jar (this research session)
Cause class: java.lang.UnsupportedOperationException
Cause message: This function has a reified type parameter and thus can only be inlined at compilation
time, not called directly.
```
```
// Source: real scalac compile error, this research's own spike, first attempt
[Error] .../FlowResearchSpikeTest.scala:69:36: not enough arguments for method filterIsInstance in object FlowKt:
  (x$0: kotlinx.coroutines.flow.Flow[?], x$1: kotlin.reflect.KClass[R]): kotlinx.coroutines.flow.Flow[R]
one error found
```
```
// Source: real javap -c against FlowKt__TransformKt.class -- the real implementation body, showing the
// reification-guard intrinsic as its FIRST bytecode instruction
public static final <R> kotlinx.coroutines.flow.Flow<R> filterIsInstance(kotlinx.coroutines.flow.Flow<?>);
  flags: (0x1019) ACC_PUBLIC, ACC_STATIC, ACC_FINAL, ACC_SYNTHETIC
  Code:
     0: iconst_0
     ...
    15: invokestatic  #40   // Method kotlin/jvm/internal/Intrinsics.needClassReification:()V
    18: new           #42   // class kotlinx/coroutines/flow/FlowKt__TransformKt$filterIsInstance$$inlined$filter$1
    ...
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| N/A — this project's first attempt at any `kotlinx.coroutines.flow` construct | Measured directly this session: `Flow`/`FlowCollector` are ordinary suspend-interface-shaped, not `Function2`-shaped, and need zero Kettle derivation, mirroring Phase 66's `BuildersKt` finding rather than its `Function2` reverse-bridge finding | This phase's own research | Confirms the sub-sequence's overall "measure, don't assume the shape transfers" discipline once more — the SAME `kotlinx-coroutines-core-jvm` jar contains at least two structurally DIFFERENT suspend-parameter shapes (`Function2`-lambda for `launch`/`async`/`onEach`, plain-suspend-interface for `Deferred.await()`/`Flow.collect`/`FlowCollector.emit`), and this phase needed BOTH, not just the one already proven in Phase 66. |

**Deprecated/outdated:** none — no prior Kettle research on `kotlinx.coroutines.flow` existed before this
session (CONTEXT.md explicitly flagged this gap going in).

## Open Questions

1. **Does a Scala-authored `FlowCollector.emit` body that ITSELF suspends (not just completes synchronously)
   genuinely work end-to-end via `suspendThen`?**
   - What we know: `SuspendChain.suspendThen[A, T]` (Phase 66) is generic over any `Continuation[T]`, not
     `launch`/`async`-specific — structurally, `emit`'s own `Continuation[Unit]` argument should compose with
     it identically to how `launch`'s block body already does.
   - What's unclear: not independently re-verified this session (time-bounded; all three spike tests used a
     synchronous-only `onValue: T => Unit` callback).
   - Recommendation: the planner's own Wave-0 test suite should include a real `FlowCollector` whose `emit`
     body suspends (e.g. a real `delay` before completing), proving the `CoroutineSuspended`-sentinel path
     for `emit` specifically, not just for `launch`/`async`.

2. **Does the value-threading `Function2` bridge (Pattern 2) generalize cleanly to `Function3`-shaped
   operators (`transform`/`transformWhile`/`transformLatest`, whose lambda receives a `FlowCollector<R>` AND
   a value AND a `Continuation`)?**
   - What we know: the TWO-argument case (`onEach`, `filter`, `map`) is proven correct, real, on a real JVM.
   - What's unclear: `transform`'s own `Function3` shape was read via `javap` but not exercised — this
     research judged `onEach` sufficient to satisfy SC2's own single-non-reified-operator requirement and did
     not attempt the more complex `Function3` generalization.
   - Recommendation: out of scope for satisfying SC1-SC3 as literally worded; a real, disclosed follow-on
     generalization question if a future phase/consumer needs `transform` specifically.

3. **Is `FlowCollector`'s own declared variance (`in T`, contravariant) load-bearing for the `types.scala`
   alias, or can it default to invariant without breaking anything this phase needs?**
   - What we know: real `javap` directly proves `Flow<out T>`'s own covariance (via the `? super T`
     use-site wildcard on `FlowCollector` inside `Flow.collect`'s signature). `FlowCollector`'s OWN declared
     variance is NOT independently, fully bytecode-proven by this research (MEDIUM confidence, Kotlin
     ecosystem common knowledge only).
   - What's unclear: whether an invariant `type FlowCollector[T] = ...` (no variance annotation) would cause
     any real typecheck friction for this phase's own SC1/SC2 fixtures (which only ever instantiate concrete,
     non-generic `FlowCollector[Integer]`-shaped values, where variance is moot).
   - Recommendation: default to `type FlowCollector[-T] = kotlinx.coroutines.flow.FlowCollector[T
     @uncheckedVariance]` (matching the real Kotlin declaration, best available evidence) but this is a low-
     risk, easily-revisited choice — not worth further research time given this phase's own fixtures don't
     exercise variance-sensitive code paths.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`kettle-coroutines-runtime`'s existing test setup, Phases 65/66 — `src/test/scala`) |
| Config file | `kettle-coroutines-runtime/build.gradle.kts` (`useJUnitPlatform()`) |
| Quick run command | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.<NewTestClass>"` |
| Full suite command | `./gradlew check` (both Scala matrix legs, per this project's own worktree-parallel convention) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COROUTINES-04 (SC1) | A Scala-implemented `FlowCollector<T>` collects a real `Flow<T>` (`flowOf`) end-to-end, real JVM | unit (real JVM) | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.<NewFlowTest>"` | ❌ Wave 0 — the real test file this research prototyped was deleted (research evidence, not production code); planner's Wave 0 must create the permanent version |
| COROUTINES-04 (SC2, non-reified) | `onEach` (or an equivalent non-reified operator) exercised end-to-end, real JVM | unit (real JVM) | same test file as SC1 | ❌ Wave 0 |
| COROUTINES-04 (SC2, reified negative control) | `filterIsInstance()`'s 0-arg overload is unreachable from Scala source (compile-time) AND throws `UnsupportedOperationException` when forced via reflection (runtime) | structural (compile-error assertion) + unit (real JVM, reflection) | same test file; a compile-error-shaped test needs the project's own existing "expect a compile failure" test harness if one exists (not located by this research — check `kettle-compiler-plugin`'s own acceptance-test conventions for a precedent), plus an ordinary JUnit test for the reflection-forced throw | ❌ Wave 0 |
| COROUTINES-04 (SC3) | No Reactive-Streams vocabulary anywhere in the new facade code | structural/manual | `grep -n "Subscription\|Subscriber\|Publisher\|request(" <new files>` — expect empty | ❌ Wave 0 |

### Sampling Rate

- **Per task commit:** `./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0`
- **Per wave merge:** both legs (`-PscalaTestVersion=3.3.8` and `3.9.0`), plus
  `./gradlew --offline :kettle-runtime:checkRuntimePurity` to reconfirm the frozen-boundary claim (unaffected
  by this phase, same directional-configuration argument Phases 65/66 already established)
- **Phase gate:** full both-legs blanket gate (`./scripts/blanket-gate.sh`) before `/gsd:verify-work` — same
  environmental caveat (Maven Central 429) Phases 62.1/62.2/63/65/66 are all independently, currently blocked
  on; disclose the same way if it recurs, never force to green.

### Wave 0 Gaps

- [ ] A new, PERMANENT test file (e.g.
  `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowTest.scala`) — this research's own
  spike proved the mechanism but was deleted (evidence-only, per this role's own convention of not leaving
  research-authored production/test code behind); the planner's Wave 0 must author the real, kept version,
  covering SC1 (`FlowCollector` implementation + `collect`), SC2 (`onEach` non-reified proof + the
  `filterIsInstance` reified negative control, both refusal mechanisms), and ideally the suspending-`emit`
  case flagged in Open Question 1.
- [ ] The new production facade files themselves (`FlowCollector`-implementing class, the value-threading
  `Function2` sibling bridge, the `collect` consumption helper, the `Flow`/`FlowCollector` type aliases) —
  none exist yet; this research proved the design in throwaway test-file code only, never as production
  `src/main` code.
- [ ] A compile-error-shaped negative-control test for `filterIsInstance()`'s unreachability — check whether
  this project already has a "assert this does not compile" test harness convention (not located by this
  research) before inventing a new one.

## Sources

### Primary (HIGH confidence — real, live measurements taken today, this research session)

- Real `javap -p -s -c -v` against `kotlinx/coroutines/flow/Flow.class`, `FlowCollector.class`, `FlowKt.class`,
  `FlowKt__TransformKt.class` — extracted directly from the actual cached
  `kotlinx-coroutines-core-jvm-1.8.0.jar` (re-hashed, byte-identical to Phases 64/65/66's own measured jar).
- Real, throwaway, offline `./gradlew --offline :kettle-coroutines-runtime:test --tests
  "dev.kettle.coroutines.FlowResearchSpikeTest"` compile-and-execute, BOTH Scala legs (plain/LTS default and
  `-PscalaTestVersion=3.9.0`) — all 3 tests PASSED both times; the spike file was then deleted (`git status`
  confirmed clean; `git diff --stat -- kettle-coroutines-runtime/build.gradle.kts` confirmed empty).
- A real, standalone `javac`/`java` reflection probe (`ReifiedProbe.java`, compiled and run directly against
  the cached jar + `kotlin-stdlib-2.1.21.jar`, in a scratch directory, not committed) — captured the exact,
  verbatim `UnsupportedOperationException` message for `filterIsInstance()`'s reified-guard intrinsic.
- `kettle-runtime/src/main/scala/dev/kettle/runtime/{Continuation,FutureContinuation,CoroutineSuspended}.scala`
  (read in full) — reused directly (unmodified) by the real spike.
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/{types,ReverseSuspendBlock,SuspendChain,
  Builders}.scala` and `build.gradle.kts` (read in full) — the existing conventions/mechanisms this research
  confirms reuse of, or explicitly does NOT reuse (Pitfall 2).
- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/{ReverseBridgeTest,TestCoroutines}.scala`
  (read in full) — the existing test conventions and the `DelayKt.delay`-with-explicit-continuation precedent
  this research's own `Flow.collect` consumption pattern mirrors exactly.

### Secondary (reused, already-committed evidence from prior phases, re-verified not merely cited)

- `.planning/phases/64-coroutines-ground-truth-spike/64-RESEARCH.md` — the `Function2`-erased-invoke ABI
  shape for `launch`/`async`'s block parameter, confirmed DISTINCT from (not the same shape as)
  `FlowCollector.emit`'s own real shape measured this session.
- `.planning/phases/65-.../65-RESEARCH.md` and `65-GATE-EVIDENCE.md` — the `DeriveKettleSlice`
  slice-derivation mechanism and `checkRuntimePurity`'s own directional-configuration non-applicability
  argument, both reused unmodified (confirmed still true this session: zero build-file changes needed).
- `.planning/phases/66-.../66-RESEARCH.md` and `66-GATE-EVIDENCE.md` — the `BuildersKt`-needs-zero-derivation
  finding (directly mirrored by this session's `Flow`/`FlowCollector`/`FlowKt` finding) and `suspendThen`'s own
  generic, reusable design (proposed, not re-verified, for a suspending `FlowCollector.emit`, Open Question 1).

### Tertiary (LOW/MEDIUM confidence, flagged for validation)

- `FlowCollector<in T>`'s own declared, source-level contravariance — Kotlin-ecosystem common knowledge, not
  independently re-verified against the real Kotlin source or a Kotlin-metadata reader this session (MEDIUM
  confidence; see Open Question 3).

## Metadata

**Confidence breakdown:**
- `Flow.collect`/`FlowCollector.emit` real compiled shape (plain suspend interface methods, NOT
  `Function2`-shaped): HIGH — real, live `javap -v`, today, against the real cached jar.
- Scala directly implementing `FlowCollector<T>`, collecting a real `flowOf` end-to-end: HIGH — real,
  executed, both Scala legs.
- Zero Kettle derivation needed for `Flow`/`FlowCollector`/`FlowKt`: HIGH — real, live build with zero
  build-file changes, both legs.
- `onEach` non-reified / `filterIsInstance` reified distinction, both refusal mechanisms: HIGH — real,
  measured `javap`, real scalac compile error, real reflection-forced runtime exception, all today.
- Suspending-`FlowCollector.emit` via `suspendThen`: MEDIUM — mechanism is structurally sound (existing,
  already-generic primitive) but not independently re-verified end-to-end this session (Open Question 1).
- `FlowCollector<in T>`'s own declared variance: MEDIUM — Kotlin ecosystem common knowledge, not
  independently re-verified against real Kotlin source/metadata this session (Open Question 3).
- No Reactive-Streams vocabulary needed: HIGH — structurally confirmed against the real, measured API
  surface (zero `Subscription`/`Subscriber`/`Publisher`/`request(n)` symbols found anywhere touched).

**Research date:** 2026-09-30
**Valid until:** the ABI-shape findings (`Flow`/`FlowCollector`/`FlowKt` compiled shapes,
`filterIsInstance`'s reified-guard mechanism) are tied to `kotlinx-coroutines-core-jvm:1.8.0`'s own compiled
output — re-check only if Phase 65's version pin changes. The zero-derivation-needed finding is tied to
Kettle's own current mapper/emitter capabilities — re-check if a future phase changes how `DeriveKettleSlice`
or the mapper's generic-interface handling works.

---
*Phase: 67-flow-flowcollector-support*
*Researched: 2026-09-30*
