# Pitfalls Research — v2.0 "Deferred-to-v2 Closure"

**Domain:** Kotlin→Scala-3-TASTY compiler (Kettle) — closing a 15-item backlog deferred across v1.1-v1.7
**Researched:** 2026-09-27
**Confidence:** HIGH for items grounded in Kettle's own measured findings (BOUNDS-01/02, value-class,
default-args, EXTRACT-02, nested-`val`, inner-class, Zinc, v1.7 tech debt); MEDIUM-HIGH for COROUTINES-01
(established kotlinx-coroutines/JVM prior art, no Kettle-specific measurement exists yet); MEDIUM for the
E046/TASTY self-referential-encoding mechanism (corroborated by upstream dotty issues, exact fix shape
unverified until a real spike). Every "Critical Pitfall" below is anchored either to a real Kettle
`unsupported-construct-triage.md`/`PROJECT.md` finding (cited by ID) or to a specific external
issue/doc (cited by URL) — none is generic "watch out for bugs" advice.

## Critical Pitfalls

### Pitfall 1: COROUTINES-01 — treating `Job`/structured concurrency as an ABI-mapping problem (it isn't)

**What goes wrong:**
v1.7 succeeded because plain `suspend fun` really is just an ABI-mapping problem: a compiled `suspend fun`
is an ordinary static/virtual method taking `Continuation[T]` and returning `T | COROUTINE_SUSPENDED` — no
runtime state machine needed on Kettle's side, just a faithful facade + `kettle-runtime`'s adapter. Teams
that carry this same mental model into `launch`/`async`/`CoroutineScope` assume the same "facade + thin
adapter" shape will work for the whole coroutines primitive set. It won't: `Job` is a live, mutable,
*stateful* parent-child tree (`CoroutineContext[Job]`, `SupervisorJob`, `children`, `cancel(cause)`,
`join()`) that kotlinx-coroutines' own dispatcher machinery walks at runtime — there is no "just forward the
call to kotlinc's compiled bytecode" shortcut here, because the thing being bridged is a *long-lived runtime
object graph*, not a single method call.

**Why it happens:**
The project's own precedent (BODY-01/02: "method bodies emitted as body-less DEFDEF, runtime dispatches to
kotlinc's own compiled bytecode") and v1.7's SUSPEND-06/07 both trained the team to reach for "thin
Scala-visible facade over real Kotlin bytecode" as the default mechanism. That pattern is correct for a
single suspend call; it silently fails to cover cancellation propagating from a Scala-side cancel of a
derived `Job` facade into still-running Kotlin-side children, because nothing in a facade-only design
subscribes Scala call sites into the real `Job`'s cancellation graph — the facade would only ever forward
the *initial* call, not participate in the tree afterward.

**How to avoid:**
Before any phase plan is written, spike a minimal round-trip: derive a facade for `CoroutineScope.launch {
delay(...) }`, cancel the returned `Job` from Scala code, and assert (real JVM execution, not a typecheck)
that the child coroutine's own cancellation-check point (e.g. `delay`) actually throws
`CancellationException` and stops — exactly the same "measured, not assumed" discipline v1.2's CSPIKE-01
and v1.5's TSPIKE-01/02 already established as this project's own norm. Explicitly scope COROUTINES-01 in
the roadmap as "expose real `kotlinx-coroutines` runtime objects through Scala-callable facades" (the
runtime objects already implement the Job tree correctly; Kettle need not reimplement it), not "reimplement
coroutine semantics" — the risk is scope-creep into building a second concurrency runtime.

**Warning signs:**
Any plan draft that describes `launch`/`async` as "just another suspend-shaped forwarder"; any design that
does not mention `CoroutineContext.Element`/`Job` as first-class Scala-visible types; a spike that only
compiles but is never executed against a real cancellation scenario.

**Phase to address:**
Ground-truth spike, first phase of the coroutines theme — before any construct-specific mapper/emitter work,
mirroring CSPIKE-01/TSPIKE-01's precedent of measuring the foundation before building on it.

---

### Pitfall 2: COROUTINES-01 — `CancellationException` swallowed by generic error-handling paths

**What goes wrong:**
kotlinx-coroutines models cancellation *as an exception* (`CancellationException`) that must be allowed to
propagate unchanged through every intermediate frame; catching it generically (`catch (e: Throwable)` /
`catch (e: Exception)`) and not rethrowing breaks the whole cancellation tree silently — no crash, no test
failure, just a coroutine that keeps running after its scope was cancelled. This is documented as a
top-tier, real-world production bug class in the kotlinx-coroutines ecosystem itself (see Sources).

**Why it happens:**
`kettle-runtime`'s existing `FutureContinuation`/`Future.fromSuspend` adapter (Phase 50) already has a
"distinguish did-not-suspend vs. did-suspend, propagate failure on both paths" contract (SUSPEND-07) — a
plausible, easy mistake when extending this adapter to `Job`/`Deferred` is to route `Job.cancel(cause)`
through the *same* generic failure-propagation path used for ordinary suspend-function exceptions, which
would surface cancellation as an ordinary Scala-visible failure (or, worse, get caught by a
`Future`-combinator's `recover`/`transform` block expecting to swallow errors) instead of the
structured-concurrency-specific "quiet, expected, don't log as an error" semantics kotlinx-coroutines gives
it.

**How to avoid:**
Any Scala-visible `Try`/`Future`-shaped wrapper Kettle emits over `Deferred<T>`/`Job` must special-case
`CancellationException` (and its Kotlin-side `also rethrow` convention) distinctly from ordinary failure,
matching kotlinx-coroutines' own `Job.invokeOnCompletion`/`CompletionHandler` cause-classification rather
than inventing a new one. Write the fixture so cancellation-during-await is a first-class test case, not an
afterthought discovered later (unlike the Unit-boxing gap, which shipped three times across Phases 53/54/55
before being flagged as tech debt — the same *class* of "adapter edge case missed because the happy-path
fixture didn't exercise it" mistake this project has already paid for once).

**Warning signs:**
A fixture suite with suspend-success and suspend-failure cases but no suspend-*cancelled* case; any adapter
code with a single `catch`/`recoverWith` branch handling both ordinary exceptions and cancellation.

**Phase to address:**
Construct-specific implementation phase for `Job`/`Deferred`/`CoroutineScope`, verified by a dedicated
cancellation-path fixture (not folded into the general "does it call through" happy-path test).

---

### Pitfall 3: COROUTINES-01 — dispatcher/thread-affinity mismatch at the Continuation-resumption boundary

**What goes wrong:**
`CoroutineContext` elements (notably `ThreadContextElement`, and dispatcher selection itself —
`Dispatchers.Default`/`IO`/`Main`) are propagated by kotlinx-coroutines' own machinery based on *which
dispatcher actually resumes the continuation*, not lexical call-site position. If Kettle's facade resumes a
derived `Continuation` from a Scala-side thread that isn't running inside a real kotlinx-coroutines
dispatcher loop (e.g., a raw `MethodHandles`-based direct call, similar to what v1.7's *first* draft of
`kettle-runtime`'s tests did before being rewritten to direct Scala calls per Phase 53's own decision),
context elements silently fail to restore/propagate, and code relying on them (thread-local-like state,
MDC/logging context, `CoroutineName`) breaks with no compile-time or obvious runtime signal.

**Why it happens:**
v1.7 already had to explicitly correct this exact class of assumption once: Phase 53's own decision log notes
the runtime test suite was moved from `MethodHandles` reflection to direct Scala calls specifically because
"a compiled `suspend fun` is an ordinary static method callable directly from Scala." That is true for a
*single* suspend call with no dispatcher hop, but `launch`/`withContext`/dispatcher switches genuinely do
hop real OS/JVM threads, and Kettle's existing `kettle-runtime` module has no dispatcher-awareness at all
today (deliberately minimal, `checkRuntimePurity`-guarded, no `kotlinx-coroutines` dependency).

**How to avoid:**
Do not attempt to reimplement dispatcher/thread-affinity logic in `kettle-runtime` at all — the correct
integration point is exposing the *real* `kotlinx-coroutines` `Dispatchers`/`CoroutineContext` objects as
Scala-callable values and letting the real kotlinx-coroutines scheduler own thread affinity end-to-end,
exactly as `kettle-runtime`'s existing `Continuation[T]`/`COROUTINE_SUSPENDED` bindings are "real bindings...
not reimplementations" (SUSPEND-06). Any new adapter code must be measured with a dispatcher-hop fixture
(e.g., `withContext(Dispatchers.Default) { ... }` called from Scala, asserting the continuation resumes on
a `Dispatchers.Default` worker thread, not the caller's thread) before being called done.

**Warning signs:**
A design for `launch`/`async` support that never mentions `Dispatchers` as a distinct Scala-visible
concern; any test that only asserts a *result value*, never *which thread* resumed.

**Phase to address:**
Same construct-implementation phase as Pitfall 2 — the dispatcher-hop fixture should be a required rung-3
proof for that phase's closing gate, not deferred.

---

### Pitfall 4: COROUTINES-01 — treating cold `Flow` as a Reactive-Streams `Publisher`

**What goes wrong:**
`Flow` is cold (re-executed per collector) and uses suspend-based backpressure with no `Subscription` object
to leak or manage; Reactive Streams `Publisher`/`Subscriber` is push-based with an explicit
request/cancel-via-`Subscription` protocol. A design that maps `Flow<T>` to something Scala/Java-interop
code would recognize as "a Publisher" (or that reuses Reactive-Streams-shaped cancellation/backpressure
reasoning) will produce a facade whose cancellation and multiple-collection semantics don't match either
side's real contract — kotlinx-coroutines' own maintainers documented this exact mismatch as the reason a
*dedicated* `kotlinx-coroutines-reactive` adapter module (`Flow.asPublisher()`/`Publisher.asFlow()`) exists
rather than a 1:1 type identification.

**Why it happens:**
Both models are "streams of values arriving over time" at a glance, and Scala/JVM engineers commonly reach
for Reactive-Streams-shaped intuition (`onNext`/`onComplete`/`request(n)`) when asked to expose an
async-stream type across a language boundary, because that is the dominant JVM idiom for this shape.

**How to avoid:**
Expose `Flow<T>`'s real Kotlin-compiled shape (a `suspend fun collect(collector: FlowCollector<T>)`-based
interface) as a Scala-callable facade using the *same* suspend-ABI mechanism v1.7 already proved
(`FlowCollector.emit` is itself a `suspend fun` and composes with SUSPEND-03's extension-function
mechanism), rather than inventing a Reactive-Streams-shaped Scala API. If Reactive-Streams interop is ever
wanted, treat it as a distinct, explicitly-scoped future feature riding the *real* `kotlinx-coroutines-reactive`
library's own adapters — never a Kettle-invented equivalent.

**Warning signs:**
Any Flow-support design that introduces new Scala-visible `Subscription`/`request(n)`/backpressure
vocabulary not present in Kotlin's real `Flow`/`FlowCollector` interfaces.

**Phase to address:**
Flow-specific construct phase (likely the last/most complex slice of the coroutines theme, sequenced after
`Job`/`CoroutineScope`/dispatchers are proven, since `Flow` composes suspend-lambda-with-receiver dispatch
which itself depends on those foundations working first).

---

### Pitfall 5: BOUNDS-01/BOUNDS-02 — "first bound only" erasure is a real, already-measured landmine, not a hypothetical

**What goes wrong:**
Kettle's own `JvmErasure.descriptorOf`/`JvmDescriptors.descriptorOf` erase a bounded type parameter to its
**first** listed bound's raw erasure (deliberately, matching kotlinc's own single-bound erasure rule) — but
this was measured to diverge from Scala's own multi-interface-bound erasure algorithm (`erasedGlb`, which
computes a greatest-lower-bound across *all* bounds and is not commutative in bound order) whenever a type
parameter has **more than one interface bound with no class bound** (`BOUNDS-01`'s exact shape). A fix that
naively extends "first bound" to "compute a glb like Scala does" without checking it against real kotlinc
output will silently swap which JVM method signature the forwarder targets — compiling clean, then failing
at the JVM linkage step with `NoSuchMethodError`/`AbstractMethodError`, exactly the failure mode already
confirmed for the *single*-bound case (`A7`: `kettle/sample/MaxOf$.maxOf` — real, measured, in
`.planning/research/unsupported-construct-triage.md` § A7).

**Why it happens:**
There are three independent erasure authorities in play — kotlinc's real compiled bytecode (ground truth),
dotc's `erasedGlb` (what a hand-written Scala 3 forwarder's own signature would erase to), and Kettle's own
`JvmErasure`/`JvmDescriptors` (a **deliberately duplicated**, hand-maintained pair of tables per the
project's own code comment: "a deliberate, documented duplicate... The two must be kept in sync by hand").
Any BOUNDS-01/02 fix that updates one erasure table's algorithm without re-verifying it against a real
`javap`-dumped kotlinc multi-bound method (the same technique that found A7 in the first place) risks fixing
the *symptom* for one construct shape while reintroducing a mismatch for another.

**How to avoid:**
Before writing the fix, measure real kotlinc-compiled bytecode for `fun <T> f(x: T) where T : A, T : B`
(and the class-level equivalent) via `javap -v`, record the exact erased descriptor kotlinc chose, and treat
*that* — not dotc's `erasedGlb` — as ground truth (this project's forwarders must match the real JVM method
that exists, not Scala's own erasure convention for a symmetric problem). Update **both** `JvmErasure.kt`
(`kettle-mapper`) and `JvmDescriptors.kt` (`kettle-tasty-emitter`) in the same change — the file header's own
warning that they must be hand-kept-in-sync is a real, already-load-bearing constraint, not boilerplate.

**Warning signs:**
A fix that touches only one of the two duplicated erasure files; a fix that derives the new descriptor from
Scala/dotc semantics rather than a `javap` dump of real kotlinc output; a green compile with no accompanying
real-JVM-execution proof (this exact bug class — A7 — compiles clean and fails only at call time).

**Phase to address:**
Dedicated ground-truth spike at the start of the generics/bounds theme (measure real kotlinc erasure for
2-bound, 3-bound, and mixed class+interface-bound shapes via `javap` before writing any mapper/emitter
change) — this is exactly the kind of foundation-before-construct-work spike CSPIKE-01/TSPIKE-01/02 already
modeled for this project.

---

### Pitfall 6: BOUNDS-02 — a partial fix for one call site leaves sibling call sites broken (the A1-family precedent)

**What goes wrong:**
The class-level F-bound blocker was *already* "fixed" once (A1FIX-01, Phase 34.1) and immediately unmasked a
**new**, previously-hidden blocker (the E046 cyclic-reference error, `A9`) — and A1FIX-01 itself grew from a
planned 3 call sites to a real 4th (`classParentApply`) discovered only by building the real showcase, not
by static analysis. `LENS-01`'s `owner = null` bug (`A6`) is a structurally similar "type-parameter-bound
pickling" defect at a *different* call site (`selfAwareConstructorLevelTypeParam` /
`upperBoundTreePicked`) than the one A1FIX-01 touched, and per this project's own memory
(`project_kettle_lens01_already_refused`), a mapper-level `refuse` already intercepts LENS-01's trigger
shape *before* emission — so a "fix" that only removes the refuse without also fixing the underlying
`owner`-threading bug will simply move the failure from a caught-and-refused diagnostic to a raw crash.

**Why it happens:**
Type-parameter-bound pickling in this codebase is threaded through multiple, structurally similar but
independently-coded call sites (`identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`,
`selfAwareCtorParamTpt`'s applied branch, `classParentApply`, `selfAwareConstructorLevelTypeParam` /
`upperBoundTreePicked`) — exactly the shape that produced the A1 "tag-confusion family" needing a
`semantic: Boolean` flag threaded through *four* call sites once the real fourth site was found mid-phase.
F-bounds and multi-bound generics are rare enough in typical Kotlin code that most call sites were never
exercised by the v1.0/v1.1 test suite, so latent divergences between sibling call sites survive undetected
until a real-library construct (like http4k's `Lens` API) exercises the untested one.

**How to avoid:**
Before declaring BOUNDS-02 done, grep every call site that threads a type-parameter bound through the
pickler (the same five/six named above) and write a fixture for each shape (class-level F-bound,
method-level F-bound, constructor-level type-param bound referencing an enclosing class type-param, applied
supertype bound) rather than fixing only the one shape the roadmap names. Treat `LENS-01`'s existing refuse
as a real, dedicated task — "remove the refuse AND make it work," per the memory note — not a two-line
diff.

**Warning signs:**
A fix verified against only the `Sorter<T : Comparable<T>>` shape named in the ROADMAP, with no fixture for
the constructor-level/enclosing-type-param-bound shape (`LensInjector<IN, OUT> { fun <R : OUT> invoke... }`);
closing BOUNDS-02 without re-running `A1ClassLevelFBoundShapeAcceptanceTest` and a new LENS-01-shaped test in
the same gate.

**Phase to address:**
Implementation phase for BOUNDS-02, closing gate must include both the originally-named F-bound fixture AND
a LENS-01-shaped regression fixture, not just the roadmap's literal named example.

---

### Pitfall 7: BOUNDS-02 — a naive E046 fix breaks TASTY's forward-reference/laziness contract for *other*, unrelated symbols

**What goes wrong:**
E046 ("Cyclic Reference Involving") fires when the `TreeUnpickler` tries to fully resolve
(`completeFromClassfile`/type-complete) a symbol whose own bound-type refers back to itself, before that
symbol's own denotation has finished being constructed — confirmed as a real, still-open upstream dotty
issue class (`lampepfl/dotty#3919`, `#10136`) independent of Kettle. TASTY's actual mechanism for this is a
`TYPEREFsymbol` node (a *reference* to a symbol via `qual.sym` with an explicit *prefix*, deliberately not a
fully-resolved type) rather than eagerly inlining the bound — the whole point of `TYPEREFsymbol` is to let
the unpickler defer completion until the reference is actually dereferenced, breaking the cycle. A naive fix
that instead tries to write the bound as a fully-expanded/inlined type (or reuses an existing "write the
type eagerly" helper because it's simpler) will still hit the cycle, or will "fix" the F-bound case while
regressing ordinary (non-self-referential) bound pickling elsewhere, because the pickler doesn't currently
have *any* code path that defers-and-writes-a-symbol-reference-with-prefix for this position (per the
project's own diagnosis: "needs a `TYPEREFsymbol`+prefix writer this pickler doesn't have").

**Why it happens:**
Kettle's existing type-bound pickling machinery was built against ordinary, non-self-referential bounds
(the v1.1 `TYPEBOUNDS` work), where eager resolution never cycles. F-bounds are the *first* shape in this
project's history where the bound's own resolution depends on the symbol being bounded — a genuinely new
requirement, not a variant of an existing one, and it's easy to underestimate the size of "write a
`TYPEREFsymbol`+prefix" as "just change how one type gets pickled" when it actually requires threading a
real owner/prefix through the same write path Pitfall 6 already flags as multi-call-site.

**How to avoid:**
Study `TastyFormat.scala`'s own `TYPEREFsymbol` definition and at least one real dotc-emitted TASTY dump of
an F-bounded class (`scalac -Xprint-tasty`/manual hexdump of a hand-written `class C[T <: C[T]]` compiled by
*real* scalac) as the ground-truth shape before writing Kettle's own writer — mirroring this project's own
precedent of measuring real compiler output (`javap`, real TASTY dumps) rather than reasoning from the spec
alone. Add a regression fixture for an *ordinary*, non-self-referential bounded type parameter to the same
closing gate, to catch a fix that only special-cases the self-referential path and accidentally changes the
common path's pickled bytes (a golden-byte-movement check, per this project's own "zero golden-byte
movement" bar used for GENINFER-02/VALCLASS-01 in v1.1).

**Warning signs:**
A fix description that doesn't reference `TYPEREFsymbol` or a real dotc-compiled comparison TASTY dump; any
golden-byte-diff on non-F-bound existing test fixtures after the change lands.

**Phase to address:**
Same BOUNDS-02 implementation phase as Pitfall 6, but sequenced as its own dedicated plan/spike (measure the
real TASTY shape first) before the writer is coded — this is squarely a "ground-truth spike before
implementation" item per the quality gate's own guidance.

---

### Pitfall 8: Value-class deep-cut — `kotlin.Result` is compiler magic, not an ordinary value class

**What goes wrong:**
`kotlin.Result<T>` is an `expect`/`inline`-class-shaped type with special-cased compiler treatment (it's
used as a suspend function's own CPS-transformed return-channel convention in some Kotlin compiler
internals, and its boxing/unboxing rules are NOT the same as a user-defined `@JvmInline value class`). A fix
that treats "add `kotlin.Result` to the value-class deep-cut list" as "just another interface-implementing
value class with a non-primitive underlying type" (per how it's grouped in the ROADMAP backlog wording) risks
either producing a facade that never matches kotlinc's real compiled representation, or one that works for
simple cases but breaks the moment `Result` interacts with this project's *already shipped* suspend-function
machinery (v1.7's CPS-transform ABI, which itself has its own `T | COROUTINE_SUSPENDED` union-return
convention that is a DIFFERENT mechanism from `Result`'s own success/failure encoding, easy to conflate).

**Why it happens:**
The ROADMAP backlog groups `kotlin.Result` alongside ordinary value-class deep-cut items (generic/nullable
position, non-primitive underlying type, nested/interface-implementing value classes) because it happens to
be `@JvmInline value class Result<T> internal constructor(...)` under the hood — but its *usage* surface
(as a suspend-call outcome type, `runCatching`, `getOrThrow`) is much more special-cased in real Kotlin code
than a typical user value class, so treating it as "just another deep-cut case" undercounts the actual work
and risk.

**How to avoid:**
Scope `kotlin.Result` as its own fixture, separate from the other deep-cut shapes, and explicitly test its
interaction with v1.7's suspend-facade mechanism (a `suspend fun f(): Result<T>` — does the union-return
convention and Result's own boxing collide?) before declaring the general value-class mechanism sufficient
for it.

**Warning signs:**
A single generic "value class deep-cut" fixture family with `kotlin.Result` as just one more row, with no
dedicated suspend-interaction test.

**Phase to address:**
Value-class/numeric-semantics theme, as a distinct plan within that phase group — sequenced after (or
alongside, with explicit cross-check) any suspend/coroutines work in the same milestone, since the two
surfaces can interact.

---

### Pitfall 9: Unsigned-arithmetic semantics — assuming raw signed pass-through generalizes from `+`/`-` to comparison/division

**What goes wrong:**
For `UInt`/`ULong`/etc., `+` and `-` genuinely ARE bit-identical to the underlying signed two's-complement
operation (wraparound arithmetic is representation-invariant) — so a raw pass-through, which is exactly what
v1.1 already shipped ("raw round-trip only"), happens to produce correct results for those two operators by
coincidence. The classic mistake is generalizing that coincidence to comparison (`<`, `<=`, `compareTo`) and
division/remainder, which are NOT representation-invariant: a naive signed `<` on the underlying `Int`
compares `0x80000000` (`UInt.MAX_VALUE/2 + 1`, a huge positive unsigned value) as *less than* `0x00000001`
(a signed-negative vs. signed-positive comparison), which is backwards for unsigned semantics. Signed
division/remainder similarly differ from `Integer.divideUnsigned`/`remainderUnsigned` whenever the
dividend's high bit is set.

**Why it happens:**
"Unsigned arithmetic on a signed-only host representation" is a well-known JVM-wide gotcha (Java itself
added `Integer.compareUnsigned`/`divideUnsigned`/`toUnsignedString` in Java 8 specifically because the
naive signed operators are wrong for these cases) — but because `+`/`-` are the exception where the naive
approach *happens* to work, and those are usually the first operators anyone tests, the wrongness of the
naive approach for comparison/division is easy to miss until a boundary-value test (an operand ≥
`Int.MAX_VALUE` when read as unsigned) is specifically written.

**How to avoid:**
This project's own established mechanism — "method bodies emitted as body-less DEFDEF, runtime dispatches
to kotlinc's own compiled bytecode" — already sidesteps this entire class of bug IF the forwarder actually
calls Kotlin's real compiled operator method (which itself correctly implements unsigned comparison,
verified in real Kotlin stdlib source as a sign-bit-flip-then-signed-compare trick, mathematically
equivalent to `compareUnsigned`) rather than reimplementing the semantics or substituting the underlying
signed type's own operator. The actual risk is therefore in the *forwarder/mangled-name-resolution*
mechanism (VALCLASS-01's real `.class`-scan mangled-name forwarder) failing to route comparison/division
call sites to the real Kotlin-compiled method — verify with a boundary-value fixture (operands straddling
`Int.MAX_VALUE`/`Long.MAX_VALUE` as unsigned magnitudes) executed on a real JVM, not a typecheck-only test.

**Warning signs:**
A fixture suite whose unsigned test values are all small positive numbers (never exercising the sign-bit
boundary); any new code that computes comparison/division results in Kettle-side Kotlin/Scala rather than
forwarding to the real compiled Kotlin operator method.

**Phase to address:**
Value-class/numeric-semantics theme — verify with a dedicated boundary-value rung-3 fixture as this phase's
own closing-gate proof, mirroring VALCLASS-01/02's own "erase-to-underlying + real mangled-name forwarder"
precedent rather than introducing new arithmetic-reimplementation code.

---

### Pitfall 10: Default argument values on abstract (interface) members — no concrete body to dispatch `$default` from

**What goes wrong:**
v1.1's DEFARG-01/02/03 and v1.5's DEFAULTBRIDGE-01 both handle Kotlin's `$default`/`OverloadMarker`
convention for **concrete** members (there's a real method body kotlinc compiles the default-filling
forwarder into). An interface member with a default parameter value has no single compiled body to route
to — kotlinc's own convention synthesizes the default-filling logic differently depending on target
(historically a `DefaultImpls` companion class pre-Kotlin-1.4-style interfaces, or a JVM `default` method
carrying the fill-in logic directly on newer targets) — and a fix that reuses DEFAULTBRIDGE-01's existing
concrete-member mechanism unmodified will look for a forwarder target that doesn't exist in the abstract
case, either silently skipping (matching this project's existing "skip and disclose, never assume" pattern)
or, worse, emitting a forwarder to the wrong synthesized target for the specific kotlinc version that
compiled the dependency.

**Why it happens:**
The backlog wording ("default argument values on abstract members") groups this with the already-shipped
concrete-member case, inviting the assumption that it's the same mechanism applied one level up the
modality ladder — but the *compiled-bytecode shape* genuinely differs by modality and by which Kotlin/JVM
target the dependency was compiled with, a real "config-scope blindness"-shaped trap (assuming one shape
covers all when a differently-configured build produces a different shape).

**How to avoid:**
`javap`-dump a real interface with a default-valued abstract member compiled at more than one relevant
Kotlin target/version (mirroring the metadata-version-skew tolerance work already done for EXTRACT-04) before
assuming DEFAULTBRIDGE-01's mechanism generalizes unchanged.

**Warning signs:**
A fix verified against only one kotlinc version's compiled output; reusing DEFAULTBRIDGE-01's forwarder
lookup code path with no interface/abstract-specific branch.

**Phase to address:**
Mapper/consumer-path-residuals theme — ground-truth `javap` measurement first, implementation second.

---

### Pitfall 11: `EXTRACT-02`'s `PermittedSubclasses` consumption may collide with the existing metadata-based sealed-hierarchy detection

**What goes wrong:**
Kettle already derives sealed hierarchies correctly (SEALED-01/02/03, shipped v1.0) using Kotlin
`@Metadata`'s own sealed-subclass information — `PermittedSubclasses` is a *separate*, JVM-bytecode-level
(Java 17+ `sealed`-adjacent) attribute that was captured but never consumed because real Arrow's own Java-8
bytecode never carries it. Wiring it up now risks two independent sources of "which classes may extend this
sealed type" disagreeing for a jar compiled with a newer Kotlin/JVM target that *does* emit
`PermittedSubclasses` alongside `@Metadata` — e.g. if the two lists differ in ordering, in module-visibility
scoping, or if `PermittedSubclasses` includes JVM-synthetic permits `@Metadata` doesn't know about.

**Why it happens:**
The item has sat "captured but unconsumed" since v1.2 specifically because nothing forced it — no real jar in
this project's validation set actually needed it — meaning there is currently zero real evidence for what a
genuine divergence between the two sources would look like or how common it is.

**How to avoid:**
Find or construct a real (or minimal-but-realistic) Kotlin-compiled jar targeting a JVM version high enough
to emit `PermittedSubclasses`, and diff its `@Metadata` sealed-subclass list against the bytecode attribute
directly before writing any consumption logic — treat disagreement as the expected case to design for, not
an edge case to discover later.

**Warning signs:**
Consumption logic that unconditionally trusts `PermittedSubclasses` over the existing `@Metadata`-based path
(or vice versa) with no reconciliation/precedence rule stated anywhere.

**Phase to address:**
Mapper/consumer-path-residuals theme — needs its own small ground-truth jar before implementation, per the
quality gate's "measure X via a ground-truth spike before implementing Y" bar.

---

### Pitfall 12: Inner class of a generic outer (consumer path) — the `$outer` reference must carry the outer's type arguments, not just its raw type

**What goes wrong:**
v1.1's INNER-01 (single-level inner class, non-generic outer) folds the outer instance into the inner
class's primary constructor with no pickler change. A generic outer (`class Outer<T> { inner class Inner
{ fun get(): T } }`) needs the `$outer` reference's *static* type to be `Outer[T]` (parameterized), not raw
`Outer` — if the consumer-path fix reuses INNER-01's mechanism unchanged, the naive version will erase the
outer reference to the raw type (matching this milestone's own erasure-divergence theme, Pitfall 5), and any
Scala-side use of `Inner.get()`'s declared return type `T` will require an unchecked/erased cast at the JVM
boundary, risking a `ClassCastException` if the actual outer's `T` doesn't match what the call site expects
statically — the same generic/erasure-boundary hazard as the BOUNDS items, but on the consumer (bytecode +
`@Metadata`-only) path where there's no compiler IR to lean on for extra type information.

**Why it happens:**
INNER-01 was proven correct for the shape it targeted (non-generic outer); "inner class of a generic outer"
sounds like a straightforward generalization but actually reintroduces the erasure/variance concerns that
make BOUNDS-01/02 hard, this time compounded by the consumer path's narrower information source
(`@Metadata` + ASM, not full compiler IR).

**How to avoid:**
Treat this as a genuinely new construct requiring its own real-kotlinc-compiled fixture (a generic outer
class with an inner class referencing the outer's type parameter), `javap`-verified for the exact descriptor
kotlinc gives the synthetic `$outer`-referencing constructor parameter/field, before assuming INNER-01's
existing mechanism just needs "consumer-path plumbing."

**Warning signs:**
A fix description that calls this "just INNER-01 on the consumer path" with no mention of the outer's own
type parameters; no real-JVM-execution test using the inner class's outer-type-parameter-typed member.

**Phase to address:**
Mapper/consumer-path-residuals theme, sequenced to reuse whatever erasure-measurement discipline BOUNDS-01/02
establishes earlier in the same milestone (shared root-cause class: generic erasure at a forwarder/reference
boundary).

---

### Pitfall 13: `DELIVER-02`'s Zinc per-file granularity proof — proving the wrong granularity looks like success

**What goes wrong:**
The requirement's *narrower* wording ("a dependency-version bump invalidates exactly the right targets") is
already satisfied at **transform-cache-invalidation** granularity (Kettle's own `DerivedJarCache`, keyed by
jar hash + Kettle version + Scala version) — but the deferred item specifically asks for proof at **Zinc's
own per-file incremental-compilation** granularity, a different layer entirely (Zinc decides which of the
*consumer's own* `.scala` files to recompile based on its name-hash/API dependency tracking, downstream of
whatever jar Kettle's transform produced). A test that re-runs the existing transform-cache test and asserts
"the right thing got invalidated" without ever inspecting Zinc's own recompilation set (e.g., via
`sbt`'s `--debug` incremental-compiler logging or a deliberately multi-file consumer project where only
files that transitively depend on the changed Kotlin API should recompile) will look like it proves the
requirement while actually re-proving the already-satisfied, narrower claim.

**Why it happens:**
"Cache invalidated correctly" and "Zinc recompiled the minimal correct file set" are easy to conflate because
both are downstream of the same triggering event (a dependency-version bump) and both are usually
observed indirectly (via build success/failure) rather than by directly inspecting which layer made which
decision.

**How to avoid:**
Design the proof around a multi-file sbt consumer project where changing ONE Kotlin API surface should cause
Zinc to recompile only the Scala files that reference it, not the whole project — assert on Zinc's own
incremental-compilation analysis output (or an equivalent observable, e.g. comparing `.class` file
mtimes/compile-analysis-store contents before/after), not merely "the build succeeded and produced correct
output."

**Warning signs:**
A "proof" that only re-runs `DerivedJarCache`'s existing test; no assertion that references Zinc's own
incremental-analysis internals or recompilation set.

**Phase to address:**
Mapper/consumer-path-residuals theme (or its own small closing task) — this is a proof-only item, so the
main risk is entirely in designing the right observable, not in writing new production code.

---

### Pitfall 14: v1.7 tech debt — fixing the Unit-boxing gap or `overloadKey`'s exclusion without checking interaction with COROUTINES-01's new surface

**What goes wrong:**
Both carried-forward tech-debt items are explicitly flagged in `PROJECT.md` as "confirmed harmless **today**"
— `JvmErasure.overloadKey`'s exclusion of `Scala3DefDef.trailingUsingParam` is safe only because "suspend +
default is refused earlier unconditionally," a precondition that a NEW coroutines-shaped overload family
(e.g. `launch`'s multiple context-parameter overloads, or any COROUTINES-01-introduced synthesized-overload
feature) could invalidate. Likewise the `FutureContinuation.fromSuspend[T]` Unit-boxing gap is scoped as a
single-adapter-layer concern today, but COROUTINES-01 will almost certainly build new adapters *on top of*
`FutureContinuation` (per the milestone brief's own framing: "v1.7 delivered the ABI-mapping foundation... a
future coroutines milestone would build on directly") — any new adapter inheriting `FutureContinuation`'s
existing Unit-boxing bug without being told about it will silently reproduce the same defect a third
time, exactly the pattern already observed recurring across Phases 53/54/55.

**Why it happens:**
Tech-debt items get scoped and "confirmed harmless" against the codebase *as it existed at the time of that
finding* — the precondition ("suspend+default refused unconditionally") is a fact about the code today, not
an invariant enforced by a test that would fail loudly if a future phase's new code violated it.

**How to avoid:**
Fix (or explicitly re-verify and re-document) both tech-debt items as an early phase in this milestone,
*before* any COROUTINES-01 construct work that builds on `kettle-runtime`/`FutureContinuation` — don't let a
third recurrence of the Unit-boxing gap ship. If `overloadKey`'s exclusion is left as-is, add a real
regression test that asserts the "suspend+default refused unconditionally" precondition still holds,
so a future COROUTINES-01 change that violates it fails loudly instead of silently reintroducing the latent
collision the KDoc note only warns about.

**Warning signs:**
COROUTINES-01 implementation work starting before this milestone's own tech-debt-closure phase; any new
`kettle-runtime` adapter built by copy-pasting `FutureContinuation`'s existing Unit-handling code rather than
fixing it once at the source.

**Phase to address:**
First phase of the milestone (grouped with, or immediately before, the coroutines ground-truth spike in
Pitfall 1) — fix the two carried-forward tech-debt items before anything is built on top of the module they
live in.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|-----------------|------------------|
| Treating `launch`/`async`/`Flow` as "another suspend-shaped forwarder" reusing v1.7's mechanism unchanged | Fast to plan, reuses proven code | Misses the stateful `Job`-tree/cancellation semantics entirely (Pitfall 1) | Never — this is the milestone's own stated risk ("a meaningful slice of a concurrency runtime, not a TASTY-mapping problem") |
| Fixing BOUNDS-01/02 by updating only one of the two hand-duplicated erasure tables (`kettle-mapper`'s `JvmErasure` / `kettle-tasty-emitter`'s `JvmDescriptors`) | Half the diff, looks done faster | Reintroduces the exact class of divergence A7 already found once | Never — the file's own header comment states this explicitly |
| Reusing DEFAULTBRIDGE-01's concrete-member forwarder lookup unmodified for abstract-member defaults | Zero new mapper code | Silently misses interface/`DefaultImpls`-shaped compiled targets on some Kotlin versions | Only after a real multi-version `javap` measurement proves the shape is actually identical |
| Consuming `PermittedSubclasses` with unconditional trust over `@Metadata`'s existing sealed-subclass list | Simple, one data source "wins" | Silent divergence on a real jar with disagreeing sources, no test ever exercised it | Only if a real ground-truth jar is found/built and measured to always agree (unlikely to be provably true without measurement) |
| Proving Zinc per-file granularity by re-running the existing transform-cache test | Reuses existing test infra | Proves a different, already-satisfied claim while leaving the actual requirement unverified | Never — this is exactly the pitfall the requirement was deferred to close |

## Integration Gotchas

Pitfalls specific to integrating with THIS project's own existing mechanisms (not third-party services).

| Existing mechanism | Common mistake when extending it | Correct approach |
|---------------------|-----------------------------------|-------------------|
| `kettle-runtime`'s `FutureContinuation`/`Future.fromSuspend` (Phase 50) | Building a new coroutines adapter on top without first fixing the known Unit-boxing gap it will inherit | Fix/re-verify the gap first (Pitfall 14), then build new adapters on the corrected base |
| `checkRuntimePurity` Gradle guard on `kettle-runtime` (no `kotlinx-coroutines`, no other Kettle module dependency) | Assuming COROUTINES-01 can add `kotlinx-coroutines` as a `kettle-runtime` dependency for convenience | `kettle-runtime` ships onto consumers' runtime classpaths — any new coroutines-adapter code must respect the same purity guard, or the guard needs an explicit, deliberate, user-confirmed relaxation decision first |
| `JvmErasure`/`JvmDescriptors` hand-duplicated erasure tables | Updating the algorithm in a way not mirrored in both files | Change both in the same commit/plan; the duplication is deliberate (documented) but only safe if kept genuinely in sync |
| Mapper-level `refuse` diagnostics (e.g. LENS-01's existing refuse) | Removing a refuse to "unblock" a construct without fixing the underlying defect it was refusing | Per project memory: refuses at this layer already intercept the bug pre-emission — removing one without also fixing the root cause just moves the failure to a raw crash |
| Frozen-boundary discipline (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main`) | Assuming a "small" bounds/value-class fix stays inside one module | BOUNDS-01/02 and value-class deep-cut fixes have historically touched multiple modules (mapper AND emitter) — scope the frozen-boundary claim per-phase honestly, don't assume single-module |
| `--rerun-tasks` cadence convention (routine checks skip it, closing gates use it) | Applying this convention unchanged to COROUTINES-01's concurrency fixtures, which may need real-time-dependent (`delay`, dispatcher-hop) assertions Gradle's cache has no way to know are flaky vs. genuinely fixed | Concurrency fixtures need explicit re-run-for-flakiness verification (run N times, not just once), a different reliability concern than Gradle's cache-freshness convention addresses |

## "Looks Done But Isn't" Checklist

- [ ] **COROUTINES-01 cancellation:** Often missing a real cancellation-during-await test — verify a
  fixture that cancels a `Job` from Scala mid-flight and asserts (real JVM execution) that a Kotlin-side
  `delay`/cancellation-check point actually throws and the coroutine tree stops, not just "the happy path
  returns the right value."
- [ ] **COROUTINES-01 dispatchers:** Often missing a which-thread-resumed assertion — verify a
  `withContext(Dispatchers.Default)`-shaped fixture asserts the resuming thread, not only the result value.
- [ ] **BOUNDS-01/02 erasure fixes:** Often missing the *sibling* call-site fixtures (constructor-level
  bound referencing an enclosing type param, applied-supertype bound, method-level vs. class-level) — verify
  against the full list of type-parameter-bound pickling call sites, not just the roadmap's one named
  example.
- [ ] **Unsigned arithmetic:** Often missing boundary-value tests (operands ≥ `Int.MAX_VALUE`/`Long.MAX_VALUE`
  read as unsigned) — verify comparison and division specifically at that boundary, not just small positive
  numbers.
- [ ] **Value-class deep-cut, `kotlin.Result`:** Often missing an interaction test with v1.7's suspend-facade
  ABI — verify `suspend fun f(): Result<T>` specifically, not just `Result` in isolation.
- [ ] **`EXTRACT-02` `PermittedSubclasses`:** Often missing a real jar where `@Metadata` and the bytecode
  attribute could disagree — verify against a jar compiled at a JVM target high enough to emit the
  attribute, not only jars that never carry it (like Arrow's real Java-8 bytecode).
- [ ] **`DELIVER-02` Zinc proof:** Often missing an assertion on Zinc's own incremental-analysis output —
  verify the proof inspects Zinc's recompilation decision directly, not just build success.

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|----------------|------------------|
| COROUTINES-01 shipped as ABI-only, cancellation doesn't propagate | HIGH | Would require reopening the construct phase's frozen boundary to add real `Job`-tree wiring — cheaper to catch via Pitfall 1's spike than to recover post-ship |
| BOUNDS-01/02 fix updates only one erasure table | LOW | Grep both files, port the change, re-run the shared fixture suite — mechanical once caught |
| E046 fix regresses ordinary (non-F-bound) bound pickling | MEDIUM | Golden-byte diff on the existing non-F-bound fixtures should catch this at the SAME gate that verifies the fix works — recovery is reverting the writer change and re-measuring the real TASTY shape (Pitfall 7) |
| `PermittedSubclasses` consumption disagrees with `@Metadata` on a real jar found post-ship | MEDIUM | Add an explicit precedence rule (which source wins) and a regression fixture pinning the chosen behavior; likely a follow-up phase, not a full revert |
| Unit-boxing gap reproduced a third time in a new COROUTINES-01 adapter | LOW (if caught early) / MEDIUM (if shipped) | Fix once at `FutureContinuation`'s source rather than patching each adapter; per Pitfall 14, doing this BEFORE new adapters exist avoids the cost entirely |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|--------------------|----------------|
| 1: `Job`/structured-concurrency isn't ABI-mapping | Coroutines theme, ground-truth spike (first phase) | Real JVM execution: cancel a Scala-derived `Job`, assert a Kotlin-side child coroutine's cancellation-check point throws and stops |
| 2: `CancellationException` swallowed | Coroutines theme, construct-implementation phase | Dedicated cancellation-path fixture distinct from success/failure fixtures |
| 3: dispatcher/thread-affinity mismatch | Coroutines theme, same construct-implementation phase | Fixture asserts which thread resumed after a `withContext` dispatcher hop |
| 4: `Flow` treated as Reactive-Streams `Publisher` | Coroutines theme, Flow-specific phase (sequenced last) | Facade reuses SUSPEND-03's extension-function mechanism for `FlowCollector.emit`; no new Reactive-Streams vocabulary introduced |
| 5: "first bound only" erasure divergence | Generics/bounds theme, ground-truth spike (before implementation) | `javap` dump of real kotlinc multi-bound output compared against both `JvmErasure`/`JvmDescriptors` outputs |
| 6: partial fix leaves sibling call sites broken | Generics/bounds theme, BOUNDS-02 implementation phase | Fixture for every named type-parameter-bound pickling call site, not just the roadmap's one example; re-run `A1ClassLevelFBoundShapeAcceptanceTest` |
| 7: naive E046 fix breaks forward-reference contract | Generics/bounds theme, dedicated spike before BOUNDS-02's writer is coded | Real dotc-compiled TASTY dump of an F-bounded class as ground truth; golden-byte check on non-F-bound fixtures |
| 8: `kotlin.Result` isn't an ordinary value class | Value-class/numeric theme | Dedicated `suspend fun f(): Result<T>` interaction fixture, separate from other deep-cut cases |
| 9: unsigned comparison/division correctness | Value-class/numeric theme | Boundary-value fixture (operands ≥ `Int.MAX_VALUE`/`Long.MAX_VALUE` unsigned) on real JVM |
| 10: abstract-member default args, no concrete `$default` target | Mapper/consumer-residuals theme | `javap` measurement across ≥2 Kotlin/JVM target versions before implementation |
| 11: `PermittedSubclasses` vs. `@Metadata` disagreement | Mapper/consumer-residuals theme | Ground-truth jar compiled at a JVM target that emits the attribute, diffed against `@Metadata`'s sealed list |
| 12: generic-outer inner class erasure | Mapper/consumer-residuals theme | Real-JVM-execution test using the inner class's outer-type-parameter-typed member, `javap`-verified descriptor |
| 13: Zinc granularity proof proves the wrong layer | Mapper/consumer-residuals theme (proof-only) | Multi-file sbt consumer project, assertion on Zinc's own incremental-analysis output, not build success alone |
| 14: tech-debt recurrence in new adapters | First phase of milestone (before any COROUTINES-01 construct work) | Fix/re-verify both v1.7 tech-debt items; add a regression test pinning `overloadKey`'s "suspend+default always refused" precondition |

## Sources

- Kettle project-internal, HIGH confidence (this project's own real, measured findings):
  - `/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/PROJECT.md` (Deferred-to-v2 backlog, v1.1-v1.7
    milestone history, tech-debt entries, Key Decisions log)
  - `/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/research/unsupported-construct-triage.md`
    (§ A6 `LENS-01` owner=null; § A7 `FBOUNDED_METHOD_TYPE_PARAMETER`; § A9 the E046 cyclic-reference finding;
    § A10 generic-bridge boxing `NoSuchMethodError`)
  - `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt`
    and `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt`/
    `RuntimeBackingSpec.kt` (the "first bound only" erasure mechanism and its own in-code warning about the
    hand-duplicated tables and the unaddressed `erasedGlb` divergence)
  - User auto-memory: `project_kettle_lens01_already_refused` (LENS-01's pre-emission refuse must be removed
    AND fixed, not just unblocked)
- External, MEDIUM-HIGH confidence (established kotlinx-coroutines/JVM ecosystem prior art):
  - [Cancellation and timeouts — kotlinx.coroutines official docs](https://kotlinlang.org/docs/coroutines-cancellation.html)
  - [Kotlin Coroutine Structured Concurrency Pitfalls in Production — dev.to](https://dev.to/software_mvp-factory/kotlin-coroutine-structured-concurrency-pitfalls-in-production-2el5)
  - [Reactive Streams and Kotlin Flows — Roman Elizarov (kotlinx-coroutines lead)](https://elizarov.medium.com/reactive-streams-and-kotlin-flows-bfd12772cda4)
  - [Structured concurrency and cancellation — reactive-streams-jvm#482](https://github.com/reactive-streams/reactive-streams-jvm/issues/482)
  - [JvmSuppressWildcards — Kotlin stdlib docs](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.jvm/-jvm-suppress-wildcards/)
- External, MEDIUM confidence (TASTY/dotc self-referential-type mechanism — corroborated but not
  Kettle-specific-verified):
  - [E046: Cyclic Reference Involving — Scala 3 error index](https://nightly.scala-lang.org/docs/reference/error-codes/E046.html)
  - [Cyclic reference while unpickling definition — lampepfl/dotty#3919](https://github.com/lampepfl/dotty/issues/3919)
  - [Illegal cyclic type reference or not — lampepfl/dotty#10136](https://github.com/lampepfl/dotty/issues/10136)
  - [`TastyFormat.scala` — `TYPEREFsymbol`/`RECtype` definitions, scala/scala3](https://github.com/lampepfl/dotty/blob/master/tasty/src/dotty/tools/tasty/TastyFormat.scala)
- Unsigned-arithmetic-on-JVM correctness (well-established JVM platform fact, HIGH confidence, no citation
  needed beyond `java.lang.Integer`/`Long`'s own `compareUnsigned`/`divideUnsigned`/`remainderUnsigned`
  methods added in Java 8 specifically to address this class of bug).

---
*Pitfalls research for: Kettle v2.0 "Deferred-to-v2 Closure" milestone*
*Researched: 2026-09-27*
