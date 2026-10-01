# Phase 67: Flow/FlowCollector Support - Context

**Gathered:** 2026-09-30
**Status:** Ready for planning

<domain>
## Phase Boundary

Expose real Kotlin `Flow<T>` as a Scala-callable facade using the suspend-ABI mechanism already proven in
v1.7 (the FORWARD-direction CPS bridge — `kettle-runtime`'s `FutureContinuation`/`Continuation` pattern,
the same one Phase 66 inverted for the reverse direction), with at least one real non-`reified` `Flow`
operator proven callable end-to-end on a real JVM. Explicitly NOT a Reactive-Streams-shaped reinvention —
no `Subscription`/`request(n)` vocabulary anywhere in the facade.

### Honest scoping note: this phase is NOT as precedent-bound as Phases 65/66 turned out to be

Phase 64's own ground-truth spike measured `launch`/`async`/`Job`/`CoroutineScope`/`Deferred`'s real
compiled ABI shape — it did NOT separately measure `Flow<T>`/`FlowCollector<T>`/`Flow.collect`/
`FlowCollector.emit`'s own real compiled shapes, despite one summary line in `64-RESEARCH.md` grouping
"launch/async/Flow builders" together generically. That grouping was about the SHARED
`suspend CoroutineScope.() -> T`-shaped parameter family in the abstract, not a real measurement of Flow's
own interfaces. Research for this phase must do FRESH, real `javap`/decompilation measurement of:
- `kotlinx.coroutines.flow.Flow<T>.collect(collector: FlowCollector<T>): Unit` — a suspend function; what
  does its real compiled signature look like, and how does a Scala-authored `FlowCollector<T>`
  implementation (itself needing to implement `emit(value: T): Unit`, ALSO a suspend function) interact
  with the REVERSE bridge mechanism Phase 66 just built (a `FlowCollector` is conceptually a Scala value
  Kotlin calls INTO, suspend-shaped, much like Phase 66's own `Function2` bridge — confirm or refute this
  structural similarity with real measurement, do not assume it transfers cleanly).
- Which real `Flow` operator to use as the required non-`reified` fixture (`onEach`/`filter` are ROADMAP's
  own suggested examples, not a locked choice) — confirm via real `javap` which common operators are
  reified vs. not, matching this project's own "measure, don't assume" discipline that has repeatedly paid
  off this milestone (Phase 66's own DEFAULTBRIDGE-01 surprise being the most recent example).

Do not assume this phase's engineering effort will be small just because Phases 65/66 turned out to be — it
may be, but that must be established by real measurement, not milestone momentum.

</domain>

<decisions>
## Implementation Decisions

### Mechanism family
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

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala`/`Continuation.scala` — the
  FORWARD-direction CPS bridge, likely needed for `Flow.collect`'s own suspend-call shape.
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/ReverseSuspendBlock.scala`/
  `SuspendChain.scala` (Phase 66) — the REVERSE-direction bridge, likely needed for a Scala-authored
  `FlowCollector.emit` override Kotlin calls into.
- `kettle-coroutines-runtime` module itself (Phase 65) — this phase's new code very likely lives here too,
  continuing the established module.

### Established Patterns
- This milestone's own repeated discipline: measure real ABI via `javap`/decompilation BEFORE designing a
  mechanism, never assume API knowledge from familiarity with the library's public Kotlin-source-level
  documentation alone (Phase 66's own `DEFAULTBRIDGE-01` gap was found exactly this way).

### Integration Points
- `kettle-coroutines-runtime` — continues here.

</code_context>

<specifics>
## Specific Ideas

- Ground every claim in real measurement — this phase has LESS pre-existing ground truth than Phases 65/66
  enjoyed (Phase 64's spike didn't cover Flow specifically), so research should expect to do more
  first-principles `javap` work, not just apply an already-measured shape.
- SC1/SC2 both require real JVM execution, not just typechecking, matching this milestone's consistent
  convention.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. Structured concurrency/cancellation proof (Phase 68) and the
full milestone acceptance proof (Phase 69) are explicitly NOT this phase's concern.

</deferred>
