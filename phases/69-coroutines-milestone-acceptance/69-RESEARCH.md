# Phase 69: Coroutines Milestone Acceptance - Research

**Researched:** 2026-10-01
**Domain:** Composing Phases 64-68's already-proven `kettle-coroutines-runtime` bridge (`launch`/`async`/
`Job`/`Deferred`/`Dispatchers`, the reverse CPS bridge + `suspendThen`, `Flow`/`FlowCollector`/`onEach`,
real cancellation propagation) into ONE coherent milestone-acceptance scenario; real-library-vs-purpose-
built-fixture choice for the whole coroutines sub-sequence (mirrors v1.7's SUSPEND-08 precedent); whether
constructing a NEW `Flow` from Scala (not just consuming one) is possible today
**Confidence:** HIGH — every load-bearing claim below is backed by a real, today-executed, both-Scala-legs
(3.3.8, 3.9.0) throwaway spike added directly to `kettle-coroutines-runtime/src/test/scala`, run via the
project's own real Gradle/scalac toolchain on a real JVM, then deleted (`git status --porcelain` and
`git diff --stat -- kettle-coroutines-runtime` both confirmed empty at the end of this research session)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Scope
- This phase proves the WHOLE coroutines sub-sequence (64-68) composes correctly in one real scenario — it
  does not re-prove any individual SC already proven by Phases 65-68's own closing gates (reuse, don't
  re-derive).
- Milestone-closing bookkeeping (`REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`) happens ONLY in this phase's own
  designated closing plan, hand-edited, per this project's own repeatedly-confirmed convention (no
  `gsd-tools` state/roadmap/requirements-mutating subcommand).
- This phase's own closing plan should ALSO be the point where the milestone's own overall status is
  assessed honestly: as of this writing, Phases 65/66/67 (COROUTINES-02/03/04) remain "ENGINEERING COMPLETE,
  gate PENDING (environmental: intermittent Maven Central 429)" — their own targeted SC-critical tests are
  green, but their own full blanket gates have not yet passed clean. This phase's own closing plan must name
  this explicitly in its milestone-level bookkeeping, not silently assume it's resolved, matching how Phase
  68's own closing plan (`68-GATE-EVIDENCE.md`) already named it.

### Claude's Discretion
- Whether to use a real library or a purpose-built fixture is a research finding, not locked here.
- Exact scenario shape (which builders/collectors/cancellation point compose the one coherent proof) is
  research's/the planner's own discretion, informed by what's already proven in Phases 65-68.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope. This is the last phase of the v2.0 milestone; after this phase's
own closing plan, the milestone lifecycle (audit → complete → cleanup) follows.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COROUTINES-06 | A real, honestly-labeled milestone-acceptance proof for coroutines support — a real, unmodified, coroutines-using Kotlin library if one is identified as suitable during phase research, else a purpose-built, honestly-labeled fixture (matching v1.7's own SUSPEND-08 precedent when no suitable real library exists) — compiled, derived, and executed on a real JVM, both Scala 3 matrix legs. | Fully measured this session: §"Summary"/"Real-library search" records the quick, time-boxed search finding (no suitable real library, purpose-built fixture recommended, matching SUSPEND-08's own precedent); §"Architecture Patterns" records the real, both-legs-executed composed scenario (a Scala-CONSTRUCTED `Flow`, collected inside a `launch`ed child, observing real parent cancellation mid-stream) that satisfies SC1/SC2; §"Code Examples" gives the exact, reusable code shape; §"Open Questions"/"Don't Hand-Roll" record that ZERO new production code is needed — every mechanism composes from Phases 65-68's existing, unmodified bridge. |

</phase_requirements>

## Summary

This phase's job is composition, not invention. Every individual mechanism this milestone-acceptance proof
needs — `launch`/`async`, `Job`/`Deferred`/`CoroutineScope`, the reverse CPS bridge (`ReverseSuspendBlock`/
`suspendThen`), `Flow`/`FlowCollector`/`onEach`, and real cancellation propagation — was already built and
proven in Phases 65-68. This research's own job was to (a) quickly check whether a real, external
coroutines-using Kotlin library is a viable acceptance fixture instead of a purpose-built one, and (b) prove,
for real, that `launch`/`async`, `Flow`, and cancellation genuinely compose in ONE coherent call path (not
three isolated micro-tests) — including measuring a capability the sub-sequence has never exercised before:
constructing a brand-new `Flow` from Scala (not merely consuming/operating on a Kotlin-built one).

**(A) Real-library search — time-boxed, inconclusive, purpose-built fixture recommended.** A targeted,
time-boxed WebSearch (two queries, this session) found no small, real, permissively-licensed, JVM-classfile-
resolvable Kotlin library that exercises `launch`/`async` + `Flow` + cancellation together in one realistic
call path without pulling in additional, never-yet-derived transitive dependencies. The one semi-plausible
candidate surfaced (`KStore`, a tiny Kotlin-Multiplatform persistence library using `kotlinx.coroutines` +
`kotlinx.serialization` + `kotlinx.io`) was judged NOT suitable on inspection, without a deep spike: it would
require deriving/trusting at least two additional, never-before-derived external jars
(`kotlinx-serialization-core`, `kotlinx-io-core`) through Kettle's pipeline, is Kotlin-Multiplatform-published
(the same unclassified-coordinate GMM-redirect risk Phase 64's own research flagged and sidestepped, never
re-resolved), and its own actual API surface centers on `Flow`-based state observation for persistence, not a
natural `launch`/`async`+`Flow`+cancellation composition in one call path. Confirmed, directly, this session:
none of `examples/{arrow,consumer,feature}-showcase` reference any `kotlinx.coroutines` coroutine-builder
symbol (`grep -rl "kotlinx.coroutines" examples/` returns only two unrelated Arrow-internal
`CancellationException` references, not coroutine usage). Per CONTEXT.md's own explicit instruction ("if
nothing suitable surfaces reasonably quickly ... recommend the purpose-built-fixture path ... and move on"),
this research recommends the **purpose-built, honestly-labeled fixture** path, matching v1.7's own SUSPEND-08
precedent (`.planning/milestones/v1.7-phases/55-milestone-acceptance-real-end-to-end-proof/`) — an ACCEPTED
outcome, not a fallback-of-shame.

**(B)/(C) The composed scenario — built and REALLY RUN, both legs, then deleted per this role's own
convention.** This research's own central measurement: a throwaway spike
(`ComposedAcceptanceSpikeTest.scala`) proved, for real, that a Scala-CONSTRUCTED `Flow[Integer]` — built via
the real `kotlinx.coroutines.flow.FlowKt.flow(block)` builder (the actual `flow { ... }` Kotlin source-level
builder) — can be collected inside a `launch`ed child coroutine, and that cancelling the PARENT `Job`
genuinely, observably stops the child's Flow collection mid-stream, on a real JVM, both Scala legs. Two
things were measured, neither assumed:

1. **Constructing a NEW `Flow` from Scala composes for FREE — zero new bridge class, zero new production
   code.** Real, measured `javap -p` against the real, already-cached `kotlinx-coroutines-core-jvm-1.8.0.jar`
   (byte-identical, re-hashed, to every Phase 64-68 measurement) shows
   `FlowKt.flow(Function2<FlowCollector<? super T>, Continuation<? super Unit>, Object>)` — a real, public,
   NON-synthetic, non-`reified` static method. This `Function2` shape is STRUCTURALLY IDENTICAL to
   `FlowOperatorBlock[T, R]`'s own existing shape (Phase 67, built for `onEach`): both thread their first
   `invoke` argument to the block rather than discarding it. Real, measured, both legs: instantiating
   `FlowOperatorBlock[FlowCollector[Integer], Unit](collector => ...)` and passing it directly to
   `FlowKt.flow(...)` — with **zero cast, zero wildcard gymnastics, zero new class** — compiled and ran
   correctly on the first successful attempt (a first attempt using an explicit wildcard-cast, mirroring
   `FlowOperators.onEach`'s own cast idiom, crashed `dotc` with an internal assertion error on both legs;
   removing the cast entirely and passing the typed value directly resolved it cleanly — see "Common
   Pitfalls"). This directly answers task (C): building a NEW Flow from Scala is possible today and requires
   NO new engineering — it is the EXISTING `FlowOperatorBlock` class, reused for a different call site than
   the one it was originally built for.
2. **The composed cancel-mid-Flow-collection scenario genuinely works, real JVM, both legs.** A Scala-built
   `Flow[Integer]` emitting 10,000 values (each preceded by a real 5ms `delay`, via `suspendThen` chaining —
   the SAME generic primitive Phase 66 built) was collected inside a `launch`ed child under a real parent
   `Job`; cancelling the parent 40ms after the child started collecting stopped the child far short of
   completion (measured: 4 of 10,000 values received on one leg, 5 of 10,000 on the other — both well under
   the 40ms/5ms-per-value window, confirming real, timing-consistent early termination, not an
   already-complete flow) and the child `Job` observed `isCancelled == true`. This directly closes
   68-GATE-EVIDENCE.md's own disclosed "Scala-authored `FlowCollector.emit` cancellation mid-suspension"
   residual (Structurally-open #1) — it composes correctly, using the existing `suspendThen`/cancellation
   mechanism with zero modification.

**No code fix, no new bridge class, no mapper/emitter/consumer change is needed anywhere.** This phase's own
real engineering output is exactly one new, PERMANENT test file (or acceptance-test method) reconstructing
this research's own two real measurements — identical in shape to every prior phase in this sub-sequence
(65-68), all of which also concluded "the existing bridge already works; write the proof, don't build new
mechanism."

**(D) Milestone-level honest status, confirmed, not re-verified:** as of this writing, Phases 65/66/67
(`COROUTINES-02/03/04`) remain `ENGINEERING COMPLETE, gate PENDING (environmental: intermittent Maven Central
429)` in `REQUIREMENTS.md`/`ROADMAP.md`; Phase 68 (`COROUTINES-05`) is `Validated` (its own blanket gate ran
clean on the first attempt, per `68-GATE-EVIDENCE.md`). This phase's own closing plan must report this
honestly in its milestone-level bookkeeping — this research does not re-verify it (today's real, already-
committed git history), only confirms understanding of it, per the task's own instruction.

**Primary recommendation:** build Phase 69 as a purpose-built, honestly-labeled fixture — a single new
PERMANENT acceptance test (e.g. `CoroutinesMilestoneAcceptanceTest.scala`, in
`kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/`, mirroring this sub-sequence's own existing
per-phase test-file convention rather than a new `examples/` showcase project — SUSPEND-08's own precedent
also chose the existing test-harness location over a new showcase, for the identical "this is a proof
artifact, not a disguised library" reason) that: (a) honestly labels itself as NOT a real external library
(this sub-sequence's own `kettle-coroutines-runtime` bridge code IS real, unmodified `kotlinx-coroutines-core`
API usage — the "fixture" being purpose-built refers to the SCENARIO/script exercising it, exactly matching
SUSPEND-08's own "a toy warehouse stock ledger, not a real library" framing); (b) constructs a new `Flow` from
Scala via `FlowKt.flow` + the EXISTING `FlowOperatorBlock`; (c) collects it inside a `launch`ed child of a real
parent `Job`; (d) cancels the parent mid-collection and asserts BOTH that the child observed cancellation
(`Job.isCancelled`) AND that collection genuinely stopped early (received count substantially less than
total emitted); (e) runs on both Scala 3 matrix legs, real JVM, matching every closing gate in this
sub-sequence.

## Standard Stack

### Core

| Library | Version measured | Purpose | Why this exact coordinate |
|---------|-------------------|---------|----------------------------|
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | **1.8.0** — re-hashed this session, `sha256 9860906a1937490bf5f3b06d2f0e10ef451e65b95b269f22daf68a3d1f5065c5`, byte-identical to every prior phase (64-68) | `FlowKt.flow(...)` (the real `flow { ... }` builder), plus every already-derived/already-plain-interop type this phase composes (`Job`, `CoroutineScope`, `Deferred`, `Flow`, `FlowCollector`) | Already pinned by Phase 65's `gradle/libs.versions.toml`; zero version change needed, matching every prior phase's "no version churn without a concrete reason" discipline. |

No new library dependency is needed for this phase — `kettle-coroutines-runtime/build.gradle.kts` already
depends on `:kettle-runtime` and the real coroutines jar. No `sliceEntries`/build-file change was needed: the
entire spike ran with zero modification to `deriveCoroutinesSlice`'s slice list (`FlowKt.flow` is called via
plain, undereived `FlowKt` classfile interop, exactly like every other `Flow`-related finding in Phase 67).

**Version verification:** re-hashed directly from
`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.8.0/.../kotlinx-coroutines-core-jvm-1.8.0.jar`
via `shasum -a 256`, 2026-10-01, this research session — identical to every prior phase's own hash.

### Real-library search (COROUTINES-06's own "real vs. purpose-built" decision point)

| Candidate | Verdict | Why |
|-----------|---------|-----|
| `KStore` (tiny Kotlin-Multiplatform persistence library, `kotlinx.coroutines` + `kotlinx.serialization` + `kotlinx.io`) | NOT suitable | Requires deriving/trusting ≥2 additional, never-before-derived external jars through Kettle's pipeline (`kotlinx-serialization-core`, `kotlinx-io-core`); Kotlin-Multiplatform-published (the same unclassified-coordinate GMM-redirect risk Phase 64 flagged and never re-resolved); its own real API surface is `Flow`-based persistence state observation, not a natural one-call-path composition of `launch`/`async` + `Flow` + cancellation. |
| Any of `examples/{arrow,consumer,feature}-showcase`'s own four existing libraries (Arrow, http4k, kotlinx-datetime, OkHttp) | NOT suitable (reconfirmed) | None exercise `kotlinx.coroutines` coroutine builders at all — confirmed by `grep -rl "kotlinx.coroutines" examples/`, which returns only two unrelated Arrow-internal `CancellationException` type references (Arrow's own `Effect`/`CancellationExceptionNoTrace` files use the JDK-visible exception type, not a coroutine builder). |
| (general) small, real, well-known coroutines-using JVM libraries exercising `launch`/`async`+`Flow`+cancellation in one realistic call path, permissively licensed | None found | Two targeted WebSearch queries this session (see Sources) surfaced only `kotlinx.coroutines` itself, tutorial/demo repositories (not real libraries), and `KStore` (addressed above) — no further candidate was identified within this phase's own time-boxed search budget, per CONTEXT.md's explicit "don't over-invest" instruction. |

**Recommendation: purpose-built, honestly-labeled fixture**, matching v1.7's own SUSPEND-08 precedent exactly
— an accepted, not lesser, outcome per CONTEXT.md's own framing.

## Architecture Patterns

### Recommended location (extends Phases 65-68's module, no new module, no new production file)

```
kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/
├── ReverseBridgeTest.scala, SuspendChainTest.scala, DispatchersTest.scala,     # Phases 65-66, unchanged
│   FlowCollectorTest.scala, FlowOperatorTest.scala,                            # Phase 67, unchanged
│   FlowReifiedNegativeControlTest.scala, CancellationTest.scala                # Phase 67/68, unchanged
└── CoroutinesMilestoneAcceptanceTest.scala   # NEW (proposed name) -- this phase's own permanent,
                                                 honestly-labeled composed-scenario proof
```

### Pattern 1: constructing a NEW `Flow` from Scala via `FlowKt.flow`, reusing `FlowOperatorBlock` UNMODIFIED
(REAL, PROVEN — the task (C) measurement)

**What:** `FlowKt.flow(Function2<FlowCollector<? super T>, Continuation<? super Unit>, Object>)` — real,
measured `javap -p` against the real jar:

```
// Source: real javap -p against kotlinx/coroutines/flow/FlowKt__BuildersKt.class, this research session
public static final <T> kotlinx.coroutines.flow.Flow<T> flow(
    kotlin.jvm.functions.Function2<? super kotlinx.coroutines.flow.FlowCollector<? super T>,
                                    ? super kotlin.coroutines.Continuation<? super kotlin.Unit>,
                                    ? extends java.lang.Object>);
```

This is the SAME `Function2`-threads-its-first-argument shape `FlowOperatorBlock[T, R]` (Phase 67) already
implements for `onEach` — the only difference is WHAT the first argument represents (a `FlowCollector<T>`
receiver here, vs. the emitted value for `onEach`). `FlowOperatorBlock` is generic over `T`, so instantiating
it with `T = FlowCollector[Integer]` makes it fit `FlowKt.flow`'s own parameter type directly, with **zero
new class**.

**Example (real, executed on a real JVM, both Scala legs, this research session — reproduced from the
now-deleted spike, `ComposedAcceptanceSpikeTest.scala`):**

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike (deleted after
// measurement; git status clean). PASSED on real JVM, both Scala legs (LTS 3.3.8, latest 3.9.0).
def emitAll(collector: FlowCollector[Integer], values: List[Int])(using outer: Continuation[Unit])
    : Unit | CoroutineSuspended =
  values match
    case Nil => ()
    case v :: rest =>
      suspendThen[Unit, Unit](delay(5)) { _ =>
        suspendThen[Unit, Unit] {
          val step = summon[Continuation[Unit]]
          collector.emit(Integer.valueOf(v), step.asInstanceOf[Continuation[Any]]) match
            case CoroutineSuspended() => CoroutineSuspended.instance
            case _                    => ()
        } { _ => emitAll(collector, rest) }
      }

val builderBlock = FlowOperatorBlock[FlowCollector[Integer], Unit] { collector =>
  emitAll(collector, (1 to 5).toList)
}
val flow: Flow[Integer] = FlowKt.flow(builderBlock)   // <- no cast needed at all
```

**A real, measured pitfall (and its fix) on the way to this clean result:** the FIRST attempt mirrored
`FlowOperators.onEach`'s own explicit-wildcard-cast idiom
(`.asInstanceOf[kotlin.jvm.functions.Function2[? >: FlowCollector[? >: Integer], ...]]`) — this crashed
`dotc` with an internal `AssertionError` on BOTH legs (`ClassfileParser.enterOwnInnerClasses`, a real scalac
internal-compiler-error signature, not an ordinary type error). Removing the cast entirely and passing the
typed `builderBlock` value directly (letting scalac's own generic-method type inference unify `T` against
the concrete `FlowCollector[Integer]` instantiation) compiled and ran cleanly, both legs, on the next attempt
— the cast was unnecessary here because, unlike `onEach`'s own call site (where `T` is still an ABSTRACT
extension-method type parameter at the call site), `FlowOperatorBlock[FlowCollector[Integer], Unit]` is
already a FULLY CONCRETE instantiation, so ordinary Java-generics-style unification succeeds without help.

**When to use:** this is the shape Phase 69's own composed-scenario fixture needs for "a producer `Flow[Int]`
built via a `flow { ... }`-equivalent."

### Pattern 2: the composed scenario — `launch` + a Scala-built `Flow` + real parent cancellation (REAL,
PROVEN, both legs — directly satisfies ROADMAP SC2's "one coherent scenario, not three isolated
micro-tests")

**What:** a real parent `Job`, a real child `launch`ed under its `CoroutineScope`, collecting a Scala-built
`Flow` (Pattern 1) inside that child — cancelling the parent stops the child's collection mid-stream.

**Real, executed proof** (both Scala legs, this research session, then deleted):

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike. PASSED both legs.
val parentJob = JobKt.Job(null)
val scope = CoroutineScopeKt.CoroutineScope(parentJob)
val received = new java.util.concurrent.atomic.AtomicInteger(0)
val totalEmitted = 10_000
val builderBlock = FlowOperatorBlock[FlowCollector[Integer], Unit] { collector =>
  emitAll(collector, (1 to totalEmitted).toList)   // 5ms delay before each emit (Pattern 1)
}
val flow: Flow[Integer] = FlowKt.flow(builderBlock)
val childJob = scope.launch() {
  flow.collectFlow(_ => received.incrementAndGet(): Unit)
}
Thread.sleep(40)
parentJob.cancel()
awaitCompletion(childJob)
// measured real output, leg 3.9.0: received=4  of 10000, childJob.isCancelled=true
// measured real output, leg 3.3.8: received=5  of 10000, childJob.isCancelled=true
```

Both measurements are timing-consistent with a genuine early stop (40ms / 5ms-per-value ≈ 8 values is the
right order of magnitude for 4-5 actually observed, not a coincidental near-complete run) and both legs
report `childJob.isCancelled == true` — a real, structural parent-cancels-child-mid-Flow-collection proof,
composing `launch` (Phase 66), a Scala-constructed `Flow` (Pattern 1, new this session), `collectFlow` (Phase
67), and real cancellation (Phase 68) in ONE call path, exactly as ROADMAP's SC2 requires.

**Zero new production code was needed for this entire pattern** — `FlowOperatorBlock`, `suspendThen`,
`launch`, `collectFlow`, and `Job.cancel()` are all Phases 65-68's own existing, unmodified symbols.

### Anti-Patterns to Avoid

- **Mirroring `FlowOperators.onEach`'s own wildcard-cast idiom when the type parameter is already concrete.**
  Real, measured: produces a genuine `dotc` internal-compiler-error crash (not merely a type error) on both
  legs for this specific call shape. Pass the already-concretely-typed `FlowOperatorBlock` value directly to
  `FlowKt.flow` instead — no cast needed.
- **Writing three separate, isolated `@Test` methods (one for `launch`/`async`, one for `Flow`, one for
  cancellation) and calling that "composed."** ROADMAP's SC2 explicitly requires ONE coherent scenario — this
  research's own Pattern 2 is the minimum shape that genuinely satisfies that bar (a single call path where
  all three constructs depend on and observe each other).
- **Treating the existing per-construct tests (`ReverseBridgeTest`, `FlowCollectorTest`, `CancellationTest`,
  etc.) as already satisfying SC1/SC2.** They do not — SC2's own literal wording requires the THREE constructs
  together, in one scenario, which no existing Phase 65-68 test file does (each phase's own tests are
  deliberately scoped to that phase's own narrow SC, per this sub-sequence's own "don't re-prove" convention).
- **Assuming a real external library acceptance proof is required.** CONTEXT.md and ROADMAP both frame
  "real vs. purpose-built" as a research finding — this research's own time-boxed search found no suitable
  candidate and recommends the purpose-built path, an accepted outcome.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Constructing a new `Flow` from Scala | A new `Function2`-implementing bridge class specific to `FlowKt.flow` | `FlowOperatorBlock[T, R]` (Phase 67), instantiated with `T = FlowCollector[X]` | Real, measured: the EXACT existing class already fits `FlowKt.flow`'s own parameter shape with zero modification — building a new, differently-named class for the identical JVM-level shape would be pure duplication. |
| Chaining multiple suspending `emit` calls inside a Flow-builder block | A new, Flow-specific suspend-chaining helper | `suspendThen[A, T]` (Phase 66) | Already generic over any `Continuation[T]`; this research's own `emitAll` recursion composes it directly, with zero modification, exactly as Phase 67's own `FlowCollectorTest` already proved for the CONSUMING side. |
| Observing/asserting real parent-cancels-child-Flow-collection | A new cancellation-aware Flow wrapper | `Job.cancel()` + `Job.isCancelled` + a received-count assertion (the SAME idiom `CancellationTest`, Phase 68, already uses for `launch`/`async`) | Real, measured: the existing bridge's cancellation propagation (Phase 68's own finding — cancellation bypasses `Try` cleanly) applies identically to a `Flow`-collecting child; no Flow-specific cancellation mechanism exists or is needed. |

**Key insight:** Phase 69's entire technical risk surface was "does Flow construction from Scala compose with
the existing bridge, and does cancellation genuinely propagate into it" — both measured true, with the
EXACT existing Phase 65-68 toolkit, zero new mechanism.

## Common Pitfalls

### Pitfall 1: Reusing `onEach`'s own explicit-wildcard-cast idiom for a fully-concrete type instantiation

**What goes wrong:** copying `FlowOperators.onEach`'s own
`.asInstanceOf[kotlin.jvm.functions.Function2[? >: T, ...]]` cast pattern when passing a `FlowOperatorBlock`
value to `FlowKt.flow`, because it is the existing, battle-tested idiom for a structurally similar call.
**Why it happens:** `onEach`'s own call site genuinely needs the cast because `T` is still an ABSTRACT
extension-method type parameter there, not yet unified against a concrete type — but at a NEW `Flow`-builder
call site where the block's own type parameter is already instantiated concretely (e.g.
`FlowOperatorBlock[FlowCollector[Integer], Unit]`), the same cast is unnecessary AND crashes `dotc` with a
genuine internal-compiler-error (`ClassfileParser.enterOwnInnerClasses` assertion failure), not merely a type
error.
**How to avoid:** when the `FlowOperatorBlock`/similar bridge value's own type parameters are already fully
concrete at the call site, pass the value directly with no cast — let ordinary generic-method unification
resolve it.
**Warning signs:** a `dotc` crash with a `java.lang.AssertionError` deep inside `ClassfileParser`/
`ImportSuggestions` rather than an ordinary, readable type-mismatch message.

### Pitfall 2: Treating the real-library search as mandatory deep integration work

**What goes wrong:** spending significant time trying to vendor and derive a real external library (e.g.
`KStore`) through Kettle's pipeline before confirming it is even a realistic fit.
**Why it happens:** CONTEXT.md's own wording ("research should still look for a small, real ... Kotlin
library ... before falling back to SUSPEND-08's own purpose-built-fixture precedent") can read as requiring
a deep spike.
**How to avoid:** CONTEXT.md's own later sentence is explicit: "If a suitable real library is NOT found
cleanly and quickly, do not force one." A quick inspection (does it need new, never-derived transitive
dependencies? does its own real API naturally compose all three constructs in one call path? is it
KMP-published, re-raising Phase 64's own disclosed, never-resolved GMM-redirect risk?) is sufficient to rule
a candidate out without a derivation attempt.
**Warning signs:** time spent writing `build.gradle.kts` slice-derivation entries or attempting
`DerivedJarAssembler` runs against a candidate library before first confirming its own API shape is even a
natural fit.

## Code Examples

### The full, real, both-legs-passing composed scenario (reconstructed here; the actual spike file was
deleted after measurement, per this role's own convention)

```scala
// Source: this research's own real, throwaway, offline-compiled-and-executed spike
// (kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/ComposedAcceptanceSpikeTest.scala,
// deleted after measurement; git status/diff --stat both confirmed empty). PASSED real JVM, both Scala
// legs (LTS 3.3.8: received=5/10000; latest 3.9.0: received=4/10000 — both childJob.isCancelled=true).
def emitAll(collector: FlowCollector[Integer], values: List[Int])(using outer: Continuation[Unit])
    : Unit | CoroutineSuspended =
  values match
    case Nil => ()
    case v :: rest =>
      suspendThen[Unit, Unit](delay(5)) { _ =>
        suspendThen[Unit, Unit] {
          val step = summon[Continuation[Unit]]
          collector.emit(Integer.valueOf(v), step.asInstanceOf[Continuation[Any]]) match
            case CoroutineSuspended() => CoroutineSuspended.instance
            case _                    => ()
        } { _ => emitAll(collector, rest) }
      }

val parentJob = JobKt.Job(null)
val scope = CoroutineScopeKt.CoroutineScope(parentJob)
val received = new java.util.concurrent.atomic.AtomicInteger(0)
val totalEmitted = 10_000
val builderBlock = FlowOperatorBlock[FlowCollector[Integer], Unit] { collector =>
  emitAll(collector, (1 to totalEmitted).toList)
}
val flow: Flow[Integer] = FlowKt.flow(builderBlock)
val childJob = scope.launch() {
  flow.collectFlow(_ => received.incrementAndGet(): Unit)
}
Thread.sleep(40)
parentJob.cancel()
awaitCompletion(childJob)
assertTrue(childJob.isCancelled)
assertTrue(received.get() < totalEmitted)
```

Full module regression (`./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0`, all
pre-existing Phase 65-68 tests, 29+ tests across 7 classes) confirmed green alongside the spike, both legs —
zero regression introduced. Spike file deleted immediately after; `git status --porcelain -- kettle-coroutines-runtime`
and `git diff --stat -- kettle-coroutines-runtime` both confirmed empty at the end of this session.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| Phase 67 proved CONSUMING/OPERATING ON an existing Kotlin-built `Flow` (`FlowKt.flowOf`/`FlowKt.onEach`) | This research proves CONSTRUCTING a brand-new `Flow` from Scala (`FlowKt.flow`), reusing `FlowOperatorBlock` unmodified | This phase's own research | Closes the one capability gap 67-RESEARCH.md itself did not attempt (building a NEW flow, vs. consuming one) — needed for a cancellable, Scala-authored producer in the composed scenario. |

**Deprecated/outdated:** none — no prior Kettle research measured `FlowKt.flow`'s own real shape before this
session.

## Open Questions

None of this phase's own two success criteria (SC1/SC2) are left open — both were measured directly, real
JVM, both Scala legs, this session. One narrower observation worth flagging forward:

1. **Whether `FlowOperatorBlock` should be renamed/generalized now that it is used for two conceptually
   different call sites (`onEach`'s value-transform vs. `FlowKt.flow`'s collector-receiver builder).**
   - What we know: the class works correctly, unmodified, for both uses — it is a pure `Function2`-threads-
     its-first-argument shape, agnostic to what that argument semantically represents.
   - What's unclear: whether a future reader finds the name `FlowOperatorBlock` surprising at a `flow`-builder
     call site.
   - Recommendation: leave the rename decision to the planner — this is a readability/naming judgment call,
     not a functional gap. Reusing the class unmodified (zero new code) is the load-bearing finding; the name
     is cosmetic.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`kettle-coroutines-runtime`'s existing test setup, Phases 65-68 — `src/test/scala`) |
| Config file | `kettle-coroutines-runtime/build.gradle.kts` (`useJUnitPlatform()`) |
| Quick run command | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.<NewTestClass>" -PscalaTestVersion=<3.3.8\|3.9.0>` |
| Full suite command | `./gradlew check` (both Scala matrix legs, per this project's own worktree-parallel convention) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COROUTINES-06 (SC1) | The acceptance fixture (purpose-built, honestly labeled) compiles, derives [n/a — `kettle-coroutines-runtime`'s existing derivation], and executes correctly on both Scala 3 matrix legs | unit (real JVM) | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.<NewAcceptanceTest>" -PscalaTestVersion=<leg>` | ❌ Wave 0 — this research's own spike proved the mechanism but was deleted (evidence-only, per this role's convention); planner's Wave 0 must author the permanent version |
| COROUTINES-06 (SC2) | `launch`/`async`, `Flow`, and cancellation are exercised TOGETHER in one coherent scenario (Pattern 2 above), not three isolated micro-tests | unit (real JVM) | same test file as SC1 | ❌ Wave 0 |
| COROUTINES-06 (SC3, bookkeeping) | Milestone-closing bookkeeping updated only by this phase's own designated closing plan, hand-edited | manual (process, not test-automatable) | n/a — a hand-edit discipline, verified by the closing plan's own `git diff` review | n/a |

### Sampling Rate

- **Per task commit:** `./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0`
- **Per wave merge:** both legs (`-PscalaTestVersion=3.3.8` and `3.9.0`), plus
  `./gradlew --offline :kettle-runtime:checkRuntimePurity` to reconfirm the frozen-boundary claim (unaffected
  by this phase — no `kettle-runtime` production file is touched; this phase composes existing
  `kettle-coroutines-runtime` symbols only)
- **Phase gate:** full both-legs blanket gate (`./scripts/blanket-gate.sh`) before `/gsd:verify-work` —
  Phase 68's own gate ran clean on the first attempt (no environmental block that day); Phases 65/66/67 remain
  independently PENDING on the Maven Central 429 condition — disclose the same way if it recurs for this
  phase too, never force to green. This phase's own closing plan should ALSO explicitly name Phase 65/66/67's
  own still-open status, per CONTEXT.md's own locked instruction.

### Wave 0 Gaps

- [ ] A new, PERMANENT, honestly-labeled test file (e.g.
  `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CoroutinesMilestoneAcceptanceTest.scala`)
  — this research's own spike proved both measurements (Flow-construction-from-Scala, and the composed
  cancel-mid-Flow-collection scenario) but was deleted (evidence-only, per this role's own convention); the
  planner's Wave 0 must author the real, kept version, covering SC1 (both-legs real JVM execution) and SC2
  (the ONE coherent `launch`+`Flow`+cancellation scenario, Pattern 2 above), with an explicit doc-comment
  disclosing the fixture's own purpose-built nature (mirroring `CancellationTest.scala`'s and
  `55-GATE-EVIDENCE.md`'s own fixture's "Purpose-built acceptance fixture, not a real library" disclosure
  convention).
- No production code gap — this research found no bug and recommends no fix to `kettle-coroutines-runtime`
  or `kettle-runtime`; `FlowOperatorBlock` is reused completely unmodified.

## Sources

### Primary (HIGH confidence — real, live measurements taken today, this research session)

- Real, throwaway, offline `./gradlew --offline :kettle-coroutines-runtime:compileTestScala`/`:test --tests
  "dev.kettle.coroutines.ComposedAcceptanceSpikeTest"` compile-and-execute, BOTH Scala legs
  (`-PscalaTestVersion=3.3.8` and `3.9.0`) — both tests PASSED both times (one real, both-legs `dotc`
  internal-compiler-error crash found and fixed along the way, see Common Pitfalls); the spike file was then
  deleted (`git status --porcelain -- kettle-coroutines-runtime kettle-runtime` confirmed empty; `git diff
  --stat -- kettle-coroutines-runtime` confirmed empty).
- Real `javap -p` against `kotlinx/coroutines/flow/FlowKt__BuildersKt.class`, extracted directly from the
  actual cached `kotlinx-coroutines-core-jvm-1.8.0.jar` (re-hashed, byte-identical to Phases 64-68's own
  measured jar) — the exact, real `FlowKt.flow(...)` builder signature.
- A full, unfiltered `:kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0` run (all pre-existing Phase
  65-68 tests, with the spike present) confirming zero regression.
- `grep -rl "kotlinx.coroutines" examples/` — confirmed, directly, that none of the three existing showcases
  use any `kotlinx.coroutines` coroutine-builder symbol (only two unrelated Arrow-internal
  `CancellationException` type references).
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/{types,Builders,ReverseSuspendBlock,
  SuspendChain,Flow,FlowCollector,FlowOperatorBlock,FlowOperators}.scala` (read in full) — every existing
  mechanism this phase composes, confirmed unmodified.
- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/{TestCoroutines,CancellationTest,
  FlowCollectorTest}.scala` (read in full) — existing test conventions and fixtures this phase's own new test
  should mirror.

### Secondary (reused, already-committed evidence from prior phases, re-verified not merely cited)

- `.planning/phases/64-coroutines-ground-truth-spike/64-RESEARCH.md` — the classified-vs-unclassified
  coordinate GMM-redirect risk, reused to help rule out the one KMP-published real-library candidate found.
- `.planning/phases/65-.../65-RESEARCH.md`/`65-GATE-EVIDENCE.md`, `66-RESEARCH.md`/`66-GATE-EVIDENCE.md`,
  `67-RESEARCH.md`/`67-GATE-EVIDENCE.md`, `68-RESEARCH.md`/`68-GATE-EVIDENCE.md` — every mechanism this
  phase composes (derivation slice, reverse CPS bridge, `suspendThen`, `FlowCollector`/`FlowOperatorBlock`,
  real cancellation propagation), all reused unmodified this session; 68-GATE-EVIDENCE.md's own disclosed
  "Scala-authored `FlowCollector.emit` cancellation mid-suspension" residual (Structurally-open #1) is the
  residual this phase's own composed scenario directly closes.
- `.planning/milestones/v1.7-phases/55-milestone-acceptance-real-end-to-end-proof/55-RESEARCH.md`/
  `55-GATE-EVIDENCE.md` — the SUSPEND-08 purpose-built-fixture precedent (exact honesty-disclosure
  convention, exact "not one of the existing showcases" framing, exact "existing test-harness location over
  a new showcase project" structural choice) this phase's own recommendation mirrors.

### Tertiary (LOW confidence, flagged for validation)

- WebSearch findings on "KStore" and the general real-library-candidate landscape — two targeted queries,
  this session, general web search results, not independently cross-verified against KStore's own source
  (judged unsuitable on its own described shape/dependencies without a deeper spike, per CONTEXT.md's own
  explicit "don't over-invest" instruction).

## Metadata

**Confidence breakdown:**
- Flow-construction-from-Scala mechanism (`FlowKt.flow` + `FlowOperatorBlock`, zero new code): HIGH — real,
  executed, both Scala legs, today.
- The composed `launch`+`Flow`+cancellation scenario: HIGH — real, executed, both Scala legs, timing-
  consistent measured output, today.
- Real-library search conclusion (purpose-built fixture recommended): MEDIUM — the search itself was
  deliberately time-boxed per CONTEXT.md's own instruction; the NEGATIVE conclusion (no suitable candidate)
  cannot be proven exhaustively, only that a reasonable, time-boxed search found none and the one semi-
  plausible candidate was judged unsuitable on inspection.
- Milestone-level Phase 65/66/67 PENDING / Phase 68 Validated status: HIGH — directly read from
  `REQUIREMENTS.md`/`ROADMAP.md`/`68-GATE-EVIDENCE.md`, not re-derived.

**Research date:** 2026-10-01
**Valid until:** the `FlowKt.flow` ABI shape and the composed-scenario mechanism are tied to
`kotlinx-coroutines-core-jvm:1.8.0`'s own compiled shape and this project's own current
`FlowOperatorBlock.scala`/`SuspendChain.scala`/`Builders.scala` source — stable until either changes. Re-check
only if the `kotlinx-coroutines-core-jvm` version pin changes or any of those three files are restructured.

---
*Phase: 69-coroutines-milestone-acceptance*
*Researched: 2026-10-01*
