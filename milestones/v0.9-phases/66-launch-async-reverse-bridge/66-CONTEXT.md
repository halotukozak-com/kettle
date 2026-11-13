# Phase 66: launch/async Reverse Bridge - Context

**Gathered:** 2026-09-30
**Status:** Ready for planning

<domain>
## Phase Boundary

Build the new, stdlib-only REVERSE-direction CPS bridge so Scala code can construct a value implementing
the compiled shape of a `suspend CoroutineScope.() -> T` parameter, letting Scala call
`CoroutineScope.launch { ... }` / `.async { ... }` with a real Scala-constructed block, executed correctly
on a real JVM. This is the mirror image of the FORWARD CPS bridge `kettle-runtime`'s own `FutureContinuation`
already implements (Kotlin suspend fn → Scala `Future`) — here, Scala authors the suspend-shaped value that
KOTLIN calls INTO.

Phase 64's own ground-truth spike (`64-RESEARCH.md` §"The suspend-lambda ABI, measured (feeds Phase 66
directly)") ALREADY did the hard measurement work this phase needs — this is not a novel-research phase,
it is a precedent-bound engineering phase applying already-measured facts:
- `block: suspend CoroutineScope.() -> T` compiles to the JVM type
  `kotlin.jvm.functions.Function2<CoroutineScope, kotlin.coroutines.Continuation<? super T>, Object>` — a
  real, ordinary stdlib functional interface with ONE erased method, `invoke(Object, Object): Object`.
- Real `javap` confirmed: only that single erased `invoke` method is ever called by anything outside
  kotlinc-generated code. The specialized, non-erased `invoke(CoroutineScope, Continuation)` overload and
  the `label`-field state-machine shape are kotlinc's own internal implementation choices for ITS OWN
  compiler-generated lambdas — NOT an external contract a hand-authored `Function2` implementation must
  replicate (`64-RESEARCH.md` Pitfall 1).
- `launch`/`async` are never called via their nominal signature — real kotlinc always routes through the
  compiler-synthesized `$default` bridge (`BuildersKt.launch$default`/`async$default`), which is the SAME
  `$default`/`OverloadMarker` convention `DEFAULTBRIDGE-01` (Phase 39) already handles. No new
  default-argument mechanism is needed.
- The reverse-direction CPS driving pattern (a Scala value that gets called with a `Continuation` and must
  itself drive suspension/resumption) should reuse `kettle-runtime`'s own already-proven
  `Continuation`/CPS-intrinsics pattern (`FutureContinuation`), just in reverse: instead of Kettle receiving
  a `Continuation` FROM Kotlin and completing a Scala `Future`, this phase's bridge value receives a
  `Continuation` and drives IT from Scala code (likely via `kotlin.coroutines.intrinsics.IntrinsicsKt`'s own
  suspend/resume primitives, per SC2's own explicit "only stdlib" constraint).

</domain>

<decisions>
## Implementation Decisions

### Bridge shape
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
  purity-guarded the way `kettle-runtime` is — confirm this distinction explicitly in research, do not
  conflate the two modules' different purity obligations).

### Reuse over reinvention
- Reuse `kettle-runtime`'s own established `FutureContinuation`/CPS-intrinsics pattern as the starting
  point for the REVERSE direction, adapting rather than redesigning from scratch.
- **Superseded, post-research (2026-09-30):** `launch`/`async`'s `$default`-bridged parameters do NOT go
  through `DEFAULTBRIDGE-01` — research built and real-JVM-measured this: the mapper's default-forwarder
  candidate generation tries two wrong parameter orderings for this exact shape (two leading defaults, one
  trailing non-default functional param, never exercised by Phase 39) and skips cleanly rather than
  producing a working forwarder. Research ALSO built and real-JVM-proved the recommended alternative: a
  plain Scala wrapper calling the already-proven, derivation-free 4-arg `launch`/`async` overload directly
  (no Kettle derivation needed for `BuildersKt` at all — ordinary Java/Kotlin-classfile interop) with
  Scala-native default parameter values. USE THIS WRAPPER APPROACH. Do not fix `DEFAULTBRIDGE-01`'s
  candidate-generation gap in this phase — no success criterion requires it, and the wrapper is simpler,
  lower-risk, and already proven end-to-end. Disclose the mapper gap as a residual in this phase's closing
  evidence, matching this milestone's established disclosure convention.

### Claude's Discretion
- Exact Scala-facing API shape for how a caller supplies the suspend block (e.g. a context-function
  parameter matching `Future.fromSuspend`'s own convention, vs. some other ergonomic shape) is Claude's/
  research's discretion, informed by `kettle-runtime`'s own existing `FutureContinuation.scala` conventions
  for consistency.
- Exact package/file layout within `kettle-coroutines-runtime` is Claude's/research's discretion.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` and `Continuation.scala` —
  the FORWARD-direction CPS bridge (Kotlin suspend fn → Scala `Future`) this phase's REVERSE bridge mirrors.
  Read this in full before designing anything — the intrinsics/Continuation-driving pattern is directly
  relevant even though the direction is inverted.
- `evidence/64-01-suspend-lambda-abi-javap.txt` (Phase 64's own real javap dump) — the authoritative,
  already-measured ABI shape for the `Function2` this phase must implement.
- Phase 39's `DEFAULTBRIDGE-01`/`OverloadMarker` mechanism — reuse for `launch`/`async`'s own
  `$default`-bridged parameters, do not reinvent.
- Phase 65's own `kettle-coroutines-runtime` module (just stood up, `Job`/`CoroutineScope`/`Deferred`/
  `Dispatchers` types already real and callable) — this phase's new bridge code lives here, consuming those
  already-real types as its own `CoroutineScope`/`Deferred<T>` parameter/return shapes.

### Established Patterns
- This milestone's own repeated "reuse an existing, proven mechanism; add one new body shape; ground every
  claim in real javap measurement" pattern (Phase 62.2's `DIRECT_BOX_BRIDGE`, Phase 62.1's
  `VALUE_CLASS_MEMBER_BRIDGE`, Phase 65's `@JvmStatic` fix) — Phase 66 is architecturally the SAME kind of
  task, just reversed in direction (Scala implementing a Kotlin-called interface, not Kotlin calling
  Kettle-derived TASTY).

### Integration Points
- `kettle-coroutines-runtime` (Phase 65's module) — this phase's new production code lives here.
- `kettle-runtime`'s own `Continuation.scala`/`FutureContinuation.scala` — read for the CPS-intrinsics
  pattern to reuse/invert; do NOT modify these files (they belong to `kettle-runtime`'s own frozen-boundary
  obligations from prior phases, and this phase's own SC2 requires zero `checkRuntimePurity` relaxation).

</code_context>

<specifics>
## Specific Ideas

- Ground every claim in Phase 64's own already-measured real `javap` evidence before assuming any shape —
  do not re-measure what's already recorded, but DO verify (a quick confirmation is fine) that the
  measurement still holds against whatever `kotlinx-coroutines-core-jvm` version Phase 65 actually pinned
  (1.8.0), since Phase 64's own spike may have used a different version for this specific measurement —
  check.
- SC1/SC3 both require REAL JVM EXECUTION, not just typechecking — matching this milestone's consistent,
  stricter-than-literal-SC-wording convention.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. Flow (Phase 67), structured concurrency/cancellation proof
(Phase 68), and the full milestone acceptance proof (Phase 69) are explicitly NOT this phase's concern.

</deferred>
