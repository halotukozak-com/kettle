# Phase 52: Suspend Extension Functions - Research

**Researched:** 2026-09-24
**Domain:** Composing two already-independent, already-shipped Kettle mechanisms — the extension-receiver-
as-leading-parameter clause (EXT-01/02, pre-v1.7) and Phase 51's new trailing `using Continuation[T]` clause
— on the SAME derived `DEFDEF`, proven under real composition rather than assumed from each working in
isolation.
**Confidence:** HIGH. Every claim below is a direct reading of this repo's own current source (not a prior
research doc, not training-data knowledge of TASTY/Scala 3 internals) or a real, already-green, already-
committed test in this same codebase. No external library research applies — this phase touches zero new
dependencies and zero new external APIs.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

No locked implementation decisions beyond the phase boundary above. This session's own codebase scout
(2026-09-24) confirmed there is no founder-level gray area to discuss for this phase — every mechanism
involved (mapper param-clause construction, pickler clause ordering, descriptor computation, runtime-backing
forwarder emission) already treats the extension receiver and the suspend trailing-Continuation parameter as
independent, composable fields, architecturally correct by construction. User confirmed (2026-09-24, via the
recommended "Gotowe, idźmy dalej" option): proceed directly to research/planning without further discussion.

### Claude's Discretion
Everything — this is a pure composition-proof phase, matching the established pattern of every phase since
44 ("pure infrastructure/mechanical-ABI-mapping"). Both ROADMAP success criteria (SC1-SC2) are already fully
prescriptive:
- SC1: derived facade places receiver leading, `Continuation` trailing `using`, matching the real compiled
  descriptor
- SC2: proven via real JVM execution, both CPS outcomes (did-not-suspend, did-suspend-and-resumed) — not
  assumed to "just work" from the two mechanisms' isolated passing cases

### Deferred Ideas (OUT OF SCOPE)
- Class/interface members (SUSPEND-04) — Phase 53
- Overloaded suspend/non-suspend pairs (SUSPEND-05) — Phase 54
- End-to-end real-fixture proof (SUSPEND-08) — Phase 55
- Full `kotlinx-coroutines` primitives, suspend-lambda-as-parameter — already out of this milestone's scope
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SUSPEND-03 | A derived Scala 3 facade for a Kotlin `suspend` extension function correctly composes the existing receiver-as-leading-parameter mechanism (EXT-01/02) with the new trailing `Continuation` `using` parameter (SUSPEND-02) — proven under composition, not assumed by analogy | This document's "Architecture Patterns" section confirms (via direct source reading, not inference) that `KotlinToScala3Mapper.KFunctionDecl.map`, `Scala3TreePickler.defDef()`, `VarargOverloadDisambiguation.descriptorsOf`, and the runtime-backing forwarder path already treat `receiverParam` and `trailingUsingParam`/`isSuspend` as fully independent `Scala3DefDef` fields with zero interaction code anywhere — the "Don't Hand-Roll" and "Code Examples" sections give the exact descriptor shape (already unit-tested) and the exact call-site syntax (measured, with two real gotchas) the new end-to-end proof needs. "Common Pitfalls" names the two real, measured call-site traps (arity-0 empty parens, `callSuspend`'s context-function shape) a new fixture must get right on the first try. |

ROADMAP.md's own two authoritative success criteria for this phase (quoted verbatim):
1. A derived Scala 3 facade for a Kotlin `suspend` extension function places the receiver as the leading
   parameter (per EXT-01/02) and the `Continuation` as the trailing `using` parameter, matching the real
   compiled descriptor.
2. The composition is proven via real JVM execution — both the did-not-suspend and did-suspend-and-resumed
   paths — not assumed to "just work" from the standalone extension-function and standalone suspend-function
   cases each already passing in isolation.
</phase_requirements>

## Summary

Phase 52 is a **composition-proof phase, not a new-mechanism phase**. Every piece of machinery it needs
already exists and was already built independently: EXT-01/02 (pre-v1.7) gave `Scala3DefDef` a
`receiverParam` field consumed by the pickler's `receiverClause`/`splitClause` (positioned early in the
DEFDEF) and by `VarargOverloadDisambiguation.descriptorsOf` (prepended to the descriptor's leading params);
Phase 51 gave `Scala3DefDef` a `trailingUsingParam`/`isSuspend` pair consumed by the pickler's
`trailingSplitClause`/`trailingUsingClause` (positioned at the OPPOSITE end of the DEFDEF, after `clause`,
before the wrapped return type) and by the same `descriptorsOf` function (appended to the descriptor's
trailing params). Reading `KotlinToScala3Mapper.KFunctionDecl.map`, `Scala3TreePickler.defDef()`, and
`VarargOverloadDisambiguation.descriptorsOf` directly this session confirms **zero code anywhere branches on
`extensionReceiver != null && isSuspend` together** — the two fields are structurally orthogonal by
construction, not merely "probably fine by analogy." `Scala3DefDef.isExtension` is a pure computed property
(`receiverParam != null`), entirely independent of `isSuspend`.

The composed descriptor shape is **already unit-tested and already green**, before this phase starts:
`VarargOverloadDisambiguationSuspendTest`'s third test (`` `a suspend def with a leading context param and a
receiver keeps leading order, trailing continuation last` ``) builds a `Scala3DefDef` with both
`receiverParam` and `trailingUsingParam` set and asserts the exact composed descriptor
`(Lkettle/sample/Logger;Lkettle/sample/Box;ILkotlin/coroutines/Continuation;)Ljava/lang/Object;` — receiver
in leading position, Continuation trailing, `Object` return. This is descriptor-level (unit) evidence, not
real-JVM evidence; **what genuinely does not exist yet is a real Kotlin `suspend fun T.foo()` compiled
through the FULL pipeline (real kotlinc → Kettle plugin → real scalac → real JVM, both CPS outcomes)** — this
is the one true gap SC2 exists to close, and it is a proof gap, not a design gap.

**Primary recommendation:** Do not add any new mapper/pickler/descriptor code. Write ONE new end-to-end
acceptance test class (modeled directly on `SuspendAbiConstructionAcceptanceTest`, Phase 51's own closing
proof, combined with `ExtensionRuntimeRoundTripTest`'s dot-syntax call-site idiom) exercising a real `suspend
fun T.foo(...)` fixture on a real JVM through BOTH CPS outcomes, plus one companion mapper-unit test
confirming `KFunctionDecl.map` actually produces a `Scala3DefDef` with both fields set for a real
extension-receiver + `isSuspend` input (not just a hand-built `Scala3DefDef`, which
`VarargOverloadDisambiguationSuspendTest` already covers).

## Standard Stack

No new external dependency, no new internal module dependency, no new production code. This phase's entire
job is a test-writing + verification exercise over already-shipped machinery.

| Component | Status | Purpose | Why Standard |
|---|---|---|---|
| `KotlinToScala3Mapper.KFunctionDecl.map` (`kettle-mapper`) | Unmodified, already builds `receiverParam` (~line 1205) and `trailingUsingParam` (~line 1364) as independent fields on the same `Scala3DefDef` | Produces the composed mapper output for a real `suspend fun T.foo()` | Direct source reading this session confirms no refusal/guard keyed on the combination |
| `Scala3TreePickler.defDef()` (`kettle-tasty-emitter`) | Unmodified, clause order `contextClause, contextSplitClause, receiverClause, splitClause, clause, trailingSplitClause, trailingUsingClause, returnType(wrapped ORtype if isSuspend), ...` | Emits the composed TASTY shape | Receiver clause (position 3) and trailing-using clause (position 7) are maximally separated, each with its own independent SPLITCLAUSE computation |
| `VarargOverloadDisambiguation.descriptorsOf` (`kettle-tasty-emitter`) | Unmodified, `leading = contextParams + receiverParam`, `trailing = trailingUsingParam`, `effectiveReturn = Object if isSuspend` | Computes the composed real JVM descriptor for both facade and forwarder | Already the ONE place receiver + suspend descriptor computation is exercised together (pre-Phase-51 code, only `trailing`/`effectiveReturn` added by 51-01) |
| `SuspendRuntimeBacking`/`ModuleFacadeRuntimeBacking` (`kettle-tasty-emitter`) | Unmodified, descriptor-driven body emission (loads args by descriptor list + slot arithmetic) | Emits the real forwarder bytecode for the composed method | No semantic "this is a receiver" awareness in body emission — receiver-as-leading-param composition already proven transparent for non-suspend extension forwarders (Phase 44-and-earlier); suspend forwarder body emission reuses the identical shape (51-03) |
| `kettle-runtime`'s `FutureContinuation.callSuspend` (Scala, `Continuation[T] ?=> T \| CoroutineSuspended`) | Unmodified, changed post-Phase-51-closing (commit `3d9f8b75`, 2026-09-24) from a plain-function parameter to a Scala 3 **context function** | Drives the composed CPS call to completion from a real Scala 3 consumer | A context function erases to the identical `scala.Function1` shape as a plain function — verified safe for Kotlin callers in a real scratch build before the change landed; simplifies every consumer call site (see Code Examples) |

**Installation:** none — no `build.gradle.kts`/`libs.versions.toml` change. This phase adds test sources
only (most likely `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/` for the end-to-end proof,
`kettle-mapper/src/test/kotlin/dev/kettle/mapper/` for the mapper-unit companion).

**Version verification:** not applicable — zero dependency version touched by this phase. The pinned
`kotlinc` 2.4.0 / Scala 3 LTS 3.3.8 (+ latest 3.9.0/3.8.4 depending on module) versions are unchanged from
Phase 51.

## Architecture Patterns

### The composition is orthogonal by construction — direct source evidence

**Mapper** (`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`, `KFunctionDecl.map`,
read in full this session):
- `receiverParam` is computed at ~line 1205 from `extensionReceiver?.let { ... }`, entirely independent of
  `isSuspend`.
- `trailingUsingParam` is computed at ~line 1364 from `if (isSuspend) Scala3Param("$completion",
  Scala3TypeRef.continuation(...)) else null`, entirely independent of `receiverParam`/`extensionReceiver`.
- Both are passed as separate, sibling constructor arguments into the same `Scala3DefDef(...)` call — no
  branch, no `if (isSuspend && receiverParam != null)` special case exists anywhere in this function (grep
  confirms zero hits for that combination across the whole mapper module).
- The two EXISTING refusals that DO combine with `isSuspend`
  (`SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING`/`SUSPEND_VALUE_CLASS_COMPOUNDING`, both from Phase 51) are keyed on
  default-valued parameters and value-class mangling respectively — NEITHER checks `extensionReceiver`.
  Nothing in the mapper refuses an extension receiver + suspend combination.

**Model** (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`):
```kotlin
data class Scala3DefDef(
    // ...
    val receiverParam: Scala3Param? = null,      // EXT-01/02, unrelated file/commit
    // ...
    val trailingUsingParam: Scala3Param? = null, // Phase 51
    val isSuspend: Boolean = false,               // Phase 51
    // ...
) {
    val isExtension: Boolean get() = receiverParam != null   // pure function of receiverParam ONLY
}
```
`isExtension` — the flag that drives the pickler's trailing `EXTENSION` TASTY byte — is a computed property
of `receiverParam` alone; `isSuspend` never enters its computation, confirming the EXTENSION flag and the
suspend machinery are structurally unrelated bits.

**Pickler** (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`,
`defDef()`, read in full this session) — the real clause-assembly order:
```
contextClause, contextSplitClause,        // leading `using` (Kotlin context params) -- Phase <pre-v1.7>
receiverClause, splitClause,               // extension receiver -- EXT-01/02
clause,                                    // ordinary own params
trailingSplitClause, trailingUsingClause,  // trailing `using Continuation[T]` -- Phase 51
returnType (ORtype-wrapped iff isSuspend), // Phase 51
rhs, flags (ABSTRACT, EXTENSION), annotations
```
`receiverClause` (position 3 of 9) and `trailingUsingClause` (position 7 of 9) are maximally far apart in
this sequence, and EACH computes its own `SPLITCLAUSE` independently, gated only on its own immediate
neighbors (`def.receiverParam`/`def.params` for `splitClause`; `def.trailingUsingParam`/`def.params` for
`trailingSplitClause`). Neither separator's condition references the other clause at all — there is no
shared/derived state between the two mechanisms, only the shared `def.params` (ordinary own params) each
independently checks for emptiness. This is the concrete reason the composition is "proven by construction"
rather than merely "expected by analogy": the two clause-writers literally cannot see each other.

**Descriptor computation** (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt`,
`descriptorsOf`, read in full this session):
```kotlin
val leading = def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type)
val own = def.params.map { it.type }
val trailing = listOfNotNull(def.trailingUsingParam?.type)
val effectiveReturn = if (def.isSuspend) Scala3TypeRef.OBJECT else def.returnType
val host = JvmDescriptors.methodDescriptor(leading + own + trailing, effectiveReturn, typeParamBounds)
```
This is the ONE place in the whole codebase where receiver-param inclusion (`leading`, pre-existing,
unchanged by Phase 51) and suspend-aware descriptor computation (`trailing`/`effectiveReturn`, added by
51-01) are already exercised TOGETHER in the same function body — and this exact composed shape already has
a passing, committed unit test (see Code Examples).

**Runtime backing** (`RuntimeBackingSpec.suspendForwarders`/`methodForwarders`, both call the same
`descriptorsOf(def)`; `ModuleFacadeRuntimeBacking`'s body emission is purely descriptor-driven — loads
arguments by descriptor-list position + JVM slot arithmetic, with no semantic awareness of "this slot is a
receiver" vs. "this slot is an ordinary param" vs. "this slot is the trailing Continuation"). Receiver-as-
leading-param composition is already proven transparent for non-suspend extension forwarders (this is how
every existing Kettle extension function's forwarder already works); the suspend forwarder body-emission
(51-03) reuses the identical descriptor-driven shape. No new body-emission logic is predicted to be needed.

### What genuinely has NOT been measured

Every fact above is descriptor/pickler/mapper-level (golden-byte or unit-test level, or direct source
reading). **No existing test compiles a real Kotlin `suspend fun T.foo()` through the full pipeline** (real
kotlinc → Kettle plugin → real scalac → real JVM) and executes it. This is exactly what SC2 requires and
exactly what Phase 52's own new test(s) must supply — not because the design is in doubt, but because this
project's own "measured, not assumed" discipline (the same discipline that caught the real
`SUSPEND_VALUE_CLASS_COMPOUNDING` gap in Phase 51, which analogy alone would have missed) requires proving it
for real before calling SUSPEND-03 Validated.

### Recommended test shape (two tests, modeled on real precedent)

**1. End-to-end acceptance test** — new class, e.g.
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt`, modeled
on `SuspendAbiConstructionAcceptanceTest`'s real kotlinc → plugin → scalac → JVM idiom (NOT
`ExtensionContextParamProofTest`'s `kettle-consumer`/metadata-sourced idiom — Phase 51's own precedent is the
closer match since it already proves suspend+JVM execution end to end):

```kotlin
//language=kotlin
const val FIXTURE_SOURCE = """
    package kettle.sample

    suspend fun Int.doubledSuspend(): Int = this * 2

    suspend fun String.greetSuspend(greeting: String): String = "${'$'}greeting, ${'$'}this"
    """
```
Call sites (see Code Examples below for the exact, currently-correct syntax) exercise:
- SC1 (descriptor/TASTY shape) — implicitly, by the consumer compiling `-Werror` and resolving via dot
  syntax with the receiver leading.
- SC2 "did-not-suspend" path — a synchronous-return suspend extension function (`doubledSuspend`), executed
  via `FutureContinuation.callSuspend`, asserted on the real returned value.
- SC2 "did-suspend-and-resumed" path — needs a fixture that GENUINELY suspends
  (`kotlin.coroutines.suspendCoroutine`, stdlib-only, resumed from another thread), not merely a
  synchronous-return function; `kettle-runtime`'s own `DoubleResumeWithTest`/`FutureContinuationOutcomesTest`
  already have a real `asyncSuccess`-shaped fixture idiom to model this on (see Sources) — Phase 52's own new
  fixture needs an EXTENSION-receiver variant of that same idiom, since no existing suspend fixture in this
  repo is also an extension function.

**2. Mapper-unit companion test** — new class or new test method in
`kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` (or a new sibling), proving
`KFunctionDecl.map` itself (not a hand-built `Scala3DefDef`) produces the composed `receiverParam` +
`trailingUsingParam` for a real `KFunctionDecl(isSuspend = true, extensionReceiver = ...)` input — closing
the one real gap between `VarargOverloadDisambiguationSuspendTest`'s existing hand-built-`Scala3DefDef` proof
and the real mapper entry point.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Composed receiver+suspend descriptor computation | Any new "combine leading and trailing params" helper | `VarargOverloadDisambiguation.descriptorsOf`, unchanged — already computes `leading (incl. receiver) + own + trailing (Continuation)` correctly | Already unit-tested for exactly this combination (`VarargOverloadDisambiguationSuspendTest`'s third test); a new helper would duplicate proven logic |
| Composed receiver+suspend TASTY clause emission | Any new pickler branch keyed on `receiverParam != null && isSuspend` | `Scala3TreePickler.defDef()`, unchanged — `receiverClause` and `trailingUsingClause` are independent, non-interacting writers | The two clauses are already maximally separated in the assembly order with zero shared state; a combined-case branch would be dead code that could only diverge from the correct independent-composition behavior |
| Composed forwarder body bytecode | Any new "receiver-plus-continuation-aware" forwarder emitter | `ModuleFacadeRuntimeBacking`'s existing descriptor-driven body emission (loads args by descriptor-list position, no semantic awareness of param kind) | Already proven transparent to receiver-as-leading-param for non-suspend extensions; suspend forwarder emission (51-03) reuses the identical shape — no param-kind-aware code exists to extend |
| Proving the composition | A new synthetic mini test-harness or golden-byte scaffold | The exact `SuspendAbiConstructionAcceptanceTest`(real-JVM idiom) + `ExtensionRuntimeRoundTripTest`(dot-syntax idiom) combination this codebase already has, both real, both green | Re-deriving a test harness from scratch when two working, directly-applicable precedents already exist in this exact repo wastes effort and risks a subtly different (and unproven) harness shape |

**Key insight:** Phase 52's entire risk surface is "did two independently-built, independently-tested
clause mechanisms accidentally interact when placed on the same DEFDEF" — and direct source reading this
session found literally zero code path where they COULD interact (no shared mutable state, no conditional
branching on the conjunction, maximally separated clause positions). The remaining work is proof, not design.

## Common Pitfalls

### Pitfall 1: Arity-0 suspend function still needs an explicit `()` before any trailing clause
**What goes wrong:** Calling a zero-own-arity suspend (extension) function by writing only the receiver/
implicit clause and skipping the empty ordinary-params clause — e.g. attempting
`21.doubledSuspend` or relying on `(using c)` alone to complete the call.
**Why it happens:** Kettle always sets `hasParamClause = true`, so even an arity-0 function pickles an
explicit `EMPTYCLAUSE` — real scalac requires the caller to supply that empty `()` explicitly before any
following clause (`using` or otherwise) is considered.
**How to avoid:** Phase 51's own gate evidence measured this directly: `answer(using c)` alone genuinely
fails real scalac ("Missing arguments for method answer"); `answer()(using c)` is correct. The 2026-09-24
`callSuspend` context-function change (see Pitfall 2) further changes the trailing-clause syntax, but the
LEADING empty-parens requirement for an arity-0 method is unaffected — an extension version needs
`receiver.methodName()` (dot syntax with explicit empty parens), not `receiver.methodName`.
**Warning signs:** "Missing arguments for method X" from real scalac on a zero-own-arity suspend extension
function call site.

### Pitfall 2: `callSuspend`'s call-site shape changed AFTER Phase 51 closed — do not copy Phase 51's own gate-evidence syntax verbatim
**What goes wrong:** Copying `answer()(using c)`-style explicit `using`-threading from `51-GATE-EVIDENCE.md`
or `51-CONTEXT.md` into a new Phase 52 test, when the real, current call-site shape (post commit `3d9f8b75`,
2026-09-24, landed AFTER Phase 51's own closing gate) is simpler and different.
**Why it happens:** `FutureContinuation.callSuspend` was changed from a plain-function parameter
(`Continuation[T] => T | CoroutineSuspended`) to a Scala 3 **context function**
(`Continuation[T] ?=> T | CoroutineSuspended`) specifically so the derived suspend method's own `using`
clause is satisfied AMBIENTLY inside the `callSuspend` block, with no manual `using` argument needed at the
call site at all.
**How to avoid:** the CURRENT, correct call-site shape (verified in `FutureContinuation.scala` and
`SuspendAbiConstructionAcceptanceTest.kt`'s own post-change call sites, both read directly this session) is:
```scala
import dev.kettle.runtime.FutureContinuation
import scala.concurrent.Await
import scala.concurrent.duration.Duration

// composed extension + suspend call, arity-0 own-params:
Await.result(FutureContinuation.callSuspend(21.doubledSuspend()), Duration.Inf)

// composed extension + suspend call, arity>0 own-params:
Await.result(FutureContinuation.callSuspend("hi".greetSuspend("hello")), Duration.Inf)
```
No `(using c)` anywhere at the call site — `callSuspend`'s own context-function parameter supplies the
`Continuation[T]` ambiently inside the block. `21.doubledSuspend()` is still needed with explicit empty
parens per Pitfall 1 (that requirement is orthogonal to and unaffected by the `callSuspend` signature
change).
**Warning signs:** a test written against this call-site shape that still manually threads `(using c)` will
likely still compile (context functions are call-site-optional, not call-site-forbidding) but does not
reflect the CURRENT idiomatic/tested shape used by this repo's own most recent commits — prefer matching
`SuspendAbiConstructionAcceptanceTest.kt`'s post-`3d9f8b75` call sites exactly, since that file is the
living, most-current precedent.

### Pitfall 3: Conflating a synchronous-return suspend fixture with a genuinely-suspending one
**What goes wrong:** Writing only a `suspend fun T.foo(): X = <immediate value>`-shaped fixture and treating
that as proof of SC2's "did-suspend-and-resumed" path — it only proves the "did-not-suspend" (fast) path.
**Why it happens:** a synchronous-return suspend function is simpler to write and still compiles/executes
correctly, but it never actually returns the `COROUTINE_SUSPENDED` sentinel, so it exercises a structurally
different code path through `FutureContinuation.callSuspend` (the `Success(value)` branch, never the
`Success(CoroutineSuspended())` branch that defers completion to a later `resumeWith`).
**How to avoid:** SC2 explicitly requires BOTH paths measured independently. Model the genuinely-suspending
extension fixture on `kettle-runtime`'s own real `asyncSuccess`-shaped fixture idiom (stdlib-only
`kotlin.coroutines.suspendCoroutine`, resumed from a background thread) — `FutureContinuationOutcomesTest`/
`DoubleResumeWithTest` already have this exact idiom for the non-extension case; Phase 52 needs the
extension-receiver variant of it.
**Warning signs:** a phase gate that only ever exercises the synchronous-return branch is NOT sufficient
evidence for SC2, even if all tests pass — the missing branch is a silent, uncaught gap, not a failure.

## Code Examples

### The already-green, already-committed unit proof of the composed descriptor shape

```kotlin
// Source: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationSuspendTest.kt
// (already exists, already green — NOT something this phase needs to write, but the exact target shape
// this phase's own new end-to-end test must reproduce via a REAL compiled fixture instead of a hand-built
// Scala3DefDef)
@Test
fun `a suspend def with a leading context param and a receiver keeps leading order, trailing continuation last`() {
    val loggerType = Scala3TypeRef("kettle.sample", "Logger")
    val boxType = Scala3TypeRef("kettle.sample", "Box")
    val def = ownerStatic(
        Scala3DefDef(
            name = "described",
            returnType = Scala3TypeRef.INT,
            contextParams = listOf(Scala3Param("logger", loggerType)),
            receiverParam = Scala3Param("b", boxType),
            params = listOf(Scala3Param("x", Scala3TypeRef.INT)),
            trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(Scala3TypeRef.INT)),
            isSuspend = true,
        ),
    )
    val descriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(def))
    assertEquals(
        "(Lkettle/sample/Logger;Lkettle/sample/Box;ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        descriptors.host,
    )
    assertEquals(descriptors.facade, descriptors.host)
}
```
Phase 52's own new end-to-end test proves this SAME descriptor shape arises from a REAL `suspend fun
T.foo(x: Int): Int`-style Kotlin source through the full pipeline, not from a hand-constructed model object.

### The real, CURRENT `callSuspend` call-site idiom (post `3d9f8b75`, 2026-09-24)

```scala
// Source: kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala:38
def callSuspend[T](call: Continuation[T] ?=> T | CoroutineSuspended): Future[T] =
    val continuation = FutureContinuation[T]()
    Try(call(using continuation)) match
        case Success(CoroutineSuspended()) => ()
        case outcome => continuation.complete(outcome.map(_.asInstanceOf[T]))
    continuation.future
```
```scala
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiConstructionAcceptanceTest.kt
// (post-3d9f8b75 call sites, read directly this session — the CURRENT idiom, not the superseded
// `answer()(using c)` form quoted in 51-GATE-EVIDENCE.md)
object PrimitiveReturn:
  def run: Int = Await.result(FutureContinuation.callSuspend(answer()), Duration.Inf)
```
A composed extension+suspend call site follows the identical pattern, with dot-syntax receiver dispatch
(`ExtensionRuntimeRoundTripTest`'s own proven idiom) nested inside the `callSuspend` block:
```scala
// Illustrative, NOT yet an existing test -- the exact shape Phase 52's new test should produce
object DoubledSuspendConsumer:
  def run: Int = Await.result(FutureContinuation.callSuspend(21.doubledSuspend()), Duration.Inf)
```

### The extension-receiver dot-syntax call-site idiom (unchanged, pre-v1.7, proven repeatedly)

```scala
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionRuntimeRoundTripTest.kt
object ExtConsumer:
  def run: String = 21.doubled().toString
```
Confirms: (1) a top-level Kotlin extension function needs an explicit `import kettle.<pkg>.<name>` (real
Scala 3 extension-method resolution, not a Kettle gap); (2) dot-syntax (`receiver.methodName(...)`) is the
correct, working call shape, unaffected by anything this phase changes.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|---|---|---|---|
| Extension-receiver mapping (EXT-01/02) and suspend trailing-clause mapping (Phase 51) each independently proven, never combined in a real end-to-end test | Same two mechanisms, now with an existing unit-level descriptor proof of the composition (`VarargOverloadDisambiguationSuspendTest`), still missing a real-JVM end-to-end proof | This phase (52) is the vehicle for the real-JVM proof; the unit-level proof already landed as a side effect of Phase 51's own 51-01 task | Closes the one remaining "assumed by analogy, not measured" gap for the extension+suspend combination |
| `FutureContinuation.callSuspend` took a plain function parameter, requiring manual `(using c)` threading at every call site | `callSuspend` takes a Scala 3 context function (`Continuation[T] ?=> T \| CoroutineSuspended`), supplying the Continuation ambiently | 2026-09-24, commit `3d9f8b75`, AFTER Phase 51's own closing gate (`51-GATE-EVIDENCE.md` still documents the OLD, superseded call-site shape) | Any new Phase 52 test must use the NEW, simpler call-site shape — do not copy `51-GATE-EVIDENCE.md`'s own quoted call sites verbatim |

**Deprecated/outdated:** `51-GATE-EVIDENCE.md`'s own quoted call-site examples (`answer()(using c)`) are
historically accurate for what was measured AT THE TIME but no longer reflect the current, correct
`callSuspend` call-site shape — `SuspendAbiConstructionAcceptanceTest.kt`'s own current source (not the gate
evidence doc) is the living reference.

## Open Questions

1. **Which specific extension+suspend fixture shapes constitute adequate SC1/SC2 coverage** (arity-0 vs.
   arity>0 own params, primitive vs. reference return, and the genuinely-suspending fixture's exact shape).
   - What we know: Phase 51's own SC3/SC4 fixture set (`answer()`, `greetString()`, `triple(x)`,
     `greetSuspend` composing with a context param) is the direct precedent for "what counts as adequate
     coverage of a compounding suspend scenario" — this phase's analogous minimum is one arity-0 extension
     suspend fixture (did-not-suspend path) + one arity>0 extension suspend fixture + one genuinely-
     suspending extension fixture (did-suspend-and-resumed path, modeled on `kettle-runtime`'s own
     `asyncSuccess`-shaped fixture idiom).
   - What's unclear: whether the planner wants a primitive-return extension-suspend fixture too (mirroring
     Phase 51's own SC3 "this project's own highest-probability regression class" framing) — the descriptor-
     level proof (`VarargOverloadDisambiguationSuspendTest`) already covers this at unit level via `described`
     (an `Int`-returning composed def), so the marginal real-JVM value of ALSO adding a primitive-returning
     extension-suspend fixture is smaller than it was for Phase 51 (which had zero prior coverage of any
     suspend-return-type erasure question).
   - Recommendation: planner's call; two fixtures (one did-not-suspend extension-suspend call, one did-
     suspend-and-resumed extension-suspend call) are the minimum SC2 literally requires; a third
     (arity-0-vs-arity>0 differential, matching `triple(x)`'s own precedent) is cheap insurance given this
     project's own repeated history of arity-0-specific gotchas (Pitfall 1).

2. **Whether the genuinely-suspending fixture needs its own new stdlib-only `suspendCoroutine`-based Kotlin
   source, or whether an existing `kettle-runtime` test fixture can be reused/adapted.**
   - What we know: no existing suspend fixture anywhere in this repo is ALSO an extension function — every
     `kettle-runtime` suspend fixture (`asyncSuccess`, etc.) and every Phase 51 fixture (`answer`,
     `greetString`, `triple`, `greetSuspend`) is a plain top-level or context-param function, never an
     extension.
   - What's unclear: nothing structurally — a new fixture combining `suspend fun T.foo()` with
     `kotlin.coroutines.suspendCoroutine` resumed from a background thread is a straightforward adaptation of
     the existing idiom; flagged here only so the planner doesn't spend time searching for a reusable fixture
     that does not exist.
   - Recommendation: write a new, small, purpose-built Kotlin fixture (mirrors `kettle-runtime`'s own
     `asyncSuccess` idiom, adapted to an extension receiver), in this phase's own new test fixture source, not
     reused from elsewhere.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 Jupiter (already pinned project-wide, `libs.junit.jupiter`) |
| Config file | none dedicated — existing `tasks.test { useJUnitPlatform() }` blocks in each module's `build.gradle.kts` |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.*SuspendExtension*"` |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| SUSPEND-03 (SC1) | Composed descriptor/TASTY shape (receiver leading, Continuation trailing) from a REAL mapper-processed `suspend fun T.foo()` | unit (mapper) | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` (extend, or new sibling test) | ❌ Wave 0 — descriptor-level composed case already covered by `VarargOverloadDisambiguationSuspendTest` (hand-built model only), but no existing mapper-level test feeds a real `extensionReceiver`-carrying, `isSuspend`-carrying `KFunctionDecl` through `KFunctionDecl.map` |
| SUSPEND-03 (SC2, did-not-suspend) | A real, compiled `suspend fun T.foo()` extension function executes on a real JVM via `FutureContinuation.callSuspend`, synchronous-return path | integration (real kotlinc → plugin → scalac → JVM) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendExtensionRuntimeRoundTripTest"` (new) | ❌ Wave 0 |
| SUSPEND-03 (SC2, did-suspend-and-resumed) | The SAME extension-function shape, genuinely suspending via `kotlin.coroutines.suspendCoroutine`, resumed from a background thread, `COROUTINE_SUSPENDED` sentinel path exercised | integration (real kotlinc → plugin → scalac → JVM) | same new test class, an additional `@Test` method | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** targeted `--tests` run for the file(s) touched (quick-run command above).
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test`
  (the three modules this phase's own new test sources touch; `kettle-model` need not be re-run since no
  `src/main` change is predicted).
- **Phase gate:** the new end-to-end test class green on the default Scala leg at minimum (matching Phase
  51's own "blanket gate not required for this phase, reserved for Phase 55" precedent per
  `51-VALIDATION.md`'s own scope note) before `/gsd:verify-work`. Given this phase's own predicted scope is
  test-only (no `src/main` change anywhere), the repo-wide both-legs blanket gate remains reserved for Phase
  55's milestone-closing acceptance run unless Wave 0 investigation finds an actual `src/main` gap (would be
  a genuine, surprising finding worth flagging loudly if it happens).

### Wave 0 Gaps
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt` —
      does not exist; SC1+SC2's own real end-to-end proof (both CPS outcomes), modeled on
      `SuspendAbiConstructionAcceptanceTest.kt` + `ExtensionRuntimeRoundTripTest.kt` combined.
- [ ] A mapper-level composed-case test (new test method in `SuspendMappingTest.kt` or a new sibling) proving
      `KFunctionDecl.map` itself produces the composed `receiverParam`+`trailingUsingParam` output for a real
      `isSuspend = true, extensionReceiver = ...` input — currently only proven via a hand-built
      `Scala3DefDef` in `VarargOverloadDisambiguationSuspendTest.kt`.
- [ ] A new, purpose-built genuinely-suspending Kotlin extension-function fixture (stdlib-only
      `kotlin.coroutines.suspendCoroutine`, resumed from a background thread) — no existing fixture anywhere
      in this repo combines an extension receiver with genuine suspension.
- [ ] Framework install: none — every framework needed (JUnit 5, `ScalaOracle`, `KettleEmittedClasspath`) is
      already pinned and already used by the exact precedent tests this phase's new tests are modeled on.

*(No `src/main` gap identified by this research — this is expected to remain a test-only phase per the
"orthogonal by construction" finding above; the Wave 0 gaps above are entirely new test files, not missing
production machinery.)*

## Sources

### Primary (HIGH confidence)
- This repo's own real source, read directly this session:
  `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (`KFunctionDecl.map`, full
  ~1126-1450 region, both `receiverParam` and `trailingUsingParam` construction, both suspend-compounding
  refusals),
  `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (`Scala3DefDef`'s field list,
  `isExtension` computed property),
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (`defDef()` in full,
  clause-assembly order, `contextClause`/`receiverClause`/`trailingUsingClause` construction),
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt`
  (`descriptorsOf` in full),
  `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` (current, post-`3d9f8b75`
  `callSuspend` signature)
- This repo's own real, already-green, already-committed tests, read directly this session:
  `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationSuspendTest.kt` (the
  composed-descriptor unit proof), `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/
  SuspendAbiConstructionAcceptanceTest.kt` (the real-JVM suspend-execution idiom, current call-site shape),
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionRuntimeRoundTripTest.kt` (the real-JVM
  extension dot-syntax idiom), `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/
  ExtensionContextParamProofTest.kt` (the alternate, metadata-sourced consumer-path idiom — read for
  comparison, not chosen as the primary template), `kettle-mapper/src/test/kotlin/dev/kettle/mapper/
  {SuspendMappingTest,ExtensionMappingTest}.kt` (mapper-unit-level precedents)
- `git log`/`git show` this session: commit `3d9f8b75` (`callSuspend` context-function change, with its own
  full commit message explaining the erasure-safety verification) and `6e86ccd5` (STATE.md's own "Current
  Position" bringing the record up to date through this exact change)
- `.planning/phases/51-suspend-abi-construction-base-mapping/51-GATE-EVIDENCE.md` — Phase 51's own real,
  quoted SC1-SC4 measurements (direct prerequisite this phase composes against); its own call-site examples
  are historically accurate but SUPERSEDED by the post-closing `callSuspend` change (see State of the Art)
- `.planning/phases/52-suspend-extension-functions/52-CONTEXT.md` — locked decisions (none beyond phase
  boundary) and this session's own codebase scout, copied verbatim into `<user_constraints>` above
- `.planning/REQUIREMENTS.md`, `.planning/STATE.md` — SUSPEND-03's full wording, traceability, and current
  milestone position

### Secondary (MEDIUM confidence)
- None — every claim in this document is either a direct real-source/real-test citation (HIGH) or an
  explicitly flagged, reasoned recommendation for new test scope (labeled as such in Open Questions).

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new dependencies; every mechanism already pinned and already proven by EXT-
  01/02 and Phase 51 independently
- Architecture (composition orthogonality): HIGH — independently re-derived this session by reading the
  mapper, pickler, and descriptor-computation source directly (not cited from a prior research doc or
  inferred by analogy); the composed descriptor shape has an existing, real, green unit test
- Pitfalls: HIGH for Pitfalls 1-2 (both are real, measured, quoted findings from Phase 51's own gate evidence
  and this session's own git-history reading of the post-closing `callSuspend` change); MEDIUM for Pitfall 3
  (reasoned from this project's own SC2-wording and existing `kettle-runtime` fixture idioms, not yet
  measured against an extension-receiver-shaped genuinely-suspending fixture specifically, since none exists
  yet)

**Research date:** 2026-09-24
**Valid until:** stable for the remaining lifetime of this milestone (v1.7) unless the pinned `kotlinc`/
`tasty-core_3`/`scalac` versions change, or unless `kettle-runtime`'s `callSuspend` signature changes again —
no fast-moving external dependency involved; ~30 days is a reasonable conservative estimate given this
project's own release cadence, though this phase's own likely execution window is much shorter than that.

---
*Phase: 52-suspend-extension-functions*
*Research completed: 2026-09-24*
