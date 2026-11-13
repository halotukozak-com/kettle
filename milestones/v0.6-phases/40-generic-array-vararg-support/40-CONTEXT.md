# Phase 40: Generic-Array Vararg Support - Context

**Gathered:** 2026-09-16
**Status:** Ready for planning
**Mode:** `--auto` — all gray areas auto-selected, all questions auto-answered with the recommended option. Each choice is logged inline below.

<domain>
## Phase Boundary

A Kotlin `vararg` parameter of a generic array type (`kotlin.Array<T>`) becomes consumable from Scala using Scala's own varargs call syntax (`T*`), confirmed against real `org.http4k.routing.routes(vararg RoutingHttpHandler)` and `routes(vararg Pair<Method, HttpHandler>)`. Rewriting `examples/consumer-showcase` to actually use this is Phase 41's job (EXAMPLE-02), not this phase's.

</domain>

<decisions>
## Implementation Decisions

### Element-type scope (reification vs. full generic erasure)
[auto] Q: "Should Phase 40 target concrete (possibly parametrized) vararg element types, or also fully type-parameter-erased generic vararg methods (`fun <T> f(vararg items: T)`)?" → Selected: **Concrete/parametrized element types only** (recommended default — this is what both SC1 `vararg RoutingHttpHandler` and SC2 `vararg Pair<Method, HttpHandler>` actually need; a fully polymorphic `vararg items: T` where `T` is itself an unbound type parameter is a materially harder, separate erasure problem with no SC requiring it).
- A genuinely type-parameter-erased generic vararg (`<T> f(vararg items: T)`) is explicitly OUT of this phase's scope — note as deferred below.

### Call-site syntax on the Scala side
[auto] Q: "What counts as success for 'real Scala varargs call syntax'?" → Selected: **True `T*` repeated-parameter syntax** (recommended default — matches the phase goal's own wording: "not a fully-qualified non-vararg overload workaround"). Both direct-arg calls (`routes(h1, h2, h3)`) and spread calls (`routes(handlers*)` / `routes(handlers: _*)` depending on Scala 3 syntax) should work if Scala's own varargs desugaring supports them for the emitted method shape.

### Regression / fix scope
[auto] Q: "Should the fix apply broadly to any generic-array vararg call site found anywhere, or stay scoped to what the two SCs name?" → Selected: **Scoped to the two named http4k call sites** (recommended default — SC4 explicitly guards against regressing "other routing-DSL call sites already working"; broadening beyond http4k's `routes(...)` risks scope creep into territory SC1-4 don't cover and that Phase 41's `consumer-showcase` rewrite will exercise anyway).

### Frozen-boundary flexibility
[auto] Q: "ROADMAP's frozen-boundary expectation names only `kettle-mapper`'s `Scala3TypeMapping.kt` — should research/planning treat that as a hard limit or a plan-time estimate?" → Selected: **Plan-time estimate, not a hard limit** (recommended default — the codebase scout found `kettle-tasty-emitter/.../JvmDescriptors.kt:124-126` already special-cases `scala.Array` descriptor generation, meaning making vararg calls genuinely work end-to-end may require touching the emitter too, not just the mapper's type-mapping. Phases 38 and 39 both already exceeded their own ROADMAP-stated narrow frozen-boundary expectations when the fix genuinely required it, documenting the expansion explicitly rather than pretending it didn't happen — same discipline applies here.).

### Claude's Discretion
- Exact reification strategy for the JVM array descriptor of the vararg's element type (e.g., how `Pair<Method, HttpHandler>`'s own generic shape is reflected in the emitted array descriptor).
- Whether the fix is implemented as a new "isVararg" marking threaded through `KTypeRef`/mapper/emitter, or some other internal representation — this is architecture, not vision.
- Nullability/boxing details for the vararg's element type, within whatever the existing `PRIMITIVE_ARRAY_ELEMENTS`-adjacent conventions already establish.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The unmeasured design question this phase must resolve
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (~lines 154-175) — the "Open Question 1" KDoc immediately above `PRIMITIVE_ARRAY_ELEMENTS`, which states verbatim why generic `kotlin.Array<T>` was deliberately NOT included in that table: "its element is a full recursive `KTypeRef`, not a fixed primitive, so nullability/boxing, variance, and the `[Ljava/lang/Object;`-vs-`[Ljava/lang/String;` erasure choice all need their own ground-truth measurement, which has not been done." `PRIMITIVE_ARRAY_ELEMENTS` itself is the pattern to generalize from.
- `kettle-mapper/src/test/kotlin/.../Scala3TypeMappingTest.kt` — contains a pinning test literally named `generic kotlin Array is deliberately NOT primitive-array-mapped`; this phase must update or remove it once support lands.

### Target real-world call sites and existing workaround
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt:783-810` — documents the exact gap and the deliberate workaround currently in place (`HttpKt.routes(java.util.List.of(h))` instead of the real vararg overload), and names the target call site: `org.http4k.routing.routes(RoutingHttpHandler...)`.

### Possible emitter-side touchpoint (see frozen-boundary decision above)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt:124-126` — already special-cases `scala.Array` (requires exactly one type argument) for descriptor generation; relevant if the mapper alone can't make vararg calls actually work end-to-end.

No other external specs/ADRs apply — requirements are fully captured in `.planning/REQUIREMENTS.md`'s VARARG-01 entry and the decisions above.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `PRIMITIVE_ARRAY_ELEMENTS` in `Scala3TypeMapping.kt` — the 8-row primitive-array-type table; the pattern (not the rows themselves) generalizes to generic `Array<T>`.

### Established Patterns
- NONE exist yet for vararg-awareness — a repo-wide `grep` for `isVararg|varargElementType|VARARG|REPEATED` across kettle-mapper, kettle-tasty-emitter, and kettle-compiler-plugin returns zero hits in the real source tree. This is genuinely greenfield: no parameter is currently marked "repeated"/vararg-callable anywhere in the pipeline, not even for primitive arrays.

### Integration Points
- Mapper: wherever `KTypeRef`/parameter mapping currently handles `PRIMITIVE_ARRAY_ELEMENTS` is the natural insertion point for a generalized `Array<T>` case.
- Emitter: `JvmDescriptors.kt`'s existing `scala.Array` descriptor special-case is a likely downstream consumer of whatever the mapper produces.

</code_context>

<specifics>
## Specific Ideas

No specific ideas beyond ROADMAP's own SC1-4 — this is a narrowly-scoped, already-well-specified technical phase (concrete real-library targets, both Scala 3 matrix legs, explicit non-regression guard).

</specifics>

<deferred>
## Deferred Ideas

- Fully type-parameter-erased generic vararg support (`fun <T> f(vararg items: T)` where `T` is a genuinely unbound type parameter, not a concrete/parametrized type like `RoutingHttpHandler` or `Pair<Method, HttpHandler>`) — a materially harder, separate erasure problem; no current SC requires it. Future phase if a real-world gap surfaces.
- Broadening the fix to any other generic-array vararg call site beyond http4k's `routes(...)` — explicitly out of scope per the regression/fix-scope decision above; would be discovered and addressed via `examples/consumer-showcase` in Phase 41 if needed.

</deferred>

---

*Phase: 40-generic-array-vararg-support*
*Context gathered: 2026-09-16 via --auto*
