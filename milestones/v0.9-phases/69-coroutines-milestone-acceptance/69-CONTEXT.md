# Phase 69: Coroutines Milestone Acceptance - Context

**Gathered:** 2026-10-01
**Status:** Ready for planning

<domain>
## Phase Boundary

A real, honestly-labeled milestone-acceptance proof for the ENTIRE coroutines sub-sequence (Phases 64-68): a
real, unmodified, coroutines-using Kotlin library if one is found suitable during research, else a disclosed
purpose-built fixture (matching v0.8's own SUSPEND-08 precedent — a purpose-built, honestly-labeled Kotlin
fixture, not a real library, since none of `examples/consumer-showcase`'s four existing libraries exercise
`suspend fun` either) — compiled, derived, and executed on a real JVM, both Scala 3 matrix legs. This phase
closes the WHOLE v0.9 milestone.

Critically, per ROADMAP's own SC2, this is NOT three isolated micro-tests stitched together — the acceptance
proof must exercise `launch`/`async`, `Flow`, and cancellation TOGETHER in ONE coherent scenario. Research
must design (or find) a scenario where these three genuinely compose (e.g. a producer `Flow` consumed inside
a `launch`ed child coroutine that gets cancelled mid-collection, or an `async`-built `Deferred` feeding a
`Flow` operator chain that is itself cancellable) — not just three separate `@Test` methods in one file.

### Why research must check for a real library first, not assume a purpose-built fixture

ROADMAP's own wording ("if one is identified as suitable during phase research, else a purpose-built...
fixture") makes the real-vs-purpose-built choice a RESEARCH FINDING, not a locked decision. A quick check of
`examples/`'s existing three showcases (arrow-showcase, consumer-showcase, feature-showcase) confirms none use
`kotlinx-coroutines` today — but research should still look for a small, real, genuinely coroutines-using
Kotlin library (not necessarily already vendored in this repo) before falling back to SUSPEND-08's own
purpose-built-fixture precedent. If a suitable real library is NOT found cleanly and quickly, do not force
one — SUSPEND-08 itself established that a purpose-built, honestly-labeled fixture is an accepted, precedented
outcome, not a lesser one.

</domain>

<decisions>
## Implementation Decisions

### Scope
- This phase proves the WHOLE coroutines sub-sequence (64-68) composes correctly in one real scenario — it
  does not re-prove any individual SC already proven by Phases 65-68's own closing gates (reuse, don't
  re-derive).
- Milestone-closing bookkeeping (REQUIREMENTS.md/ROADMAP.md/STATE.md) happens ONLY in this phase's own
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

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-coroutines-runtime`'s full, already-proven bridge: `launch`/`async`/`Job`/`Deferred`/
  `CoroutineScope`/`Dispatchers` (Phase 65-66), `Flow`/`FlowCollector`/`onEach` (Phase 67), real cancellation
  semantics (Phase 68) — this phase composes these, does not add new bridge mechanism.
- `.planning/phases/55-*/` (v0.8's SUSPEND-08 precedent) — the exact shape and honesty convention for a
  purpose-built fixture, if research finds no suitable real library.
- `examples/consumer-showcase`/`arrow-showcase`/`feature-showcase` — existing real-library acceptance
  precedent (none currently use coroutines; confirmed via `grep` this session).

### Established Patterns
- This milestone's own repeated "measure before designing" discipline — research must actually search for a
  real candidate library, not skip straight to a purpose-built fixture out of convenience.

### Integration Points
- `kettle-coroutines-runtime` and/or a new `examples/`-level showcase, depending on research's own choice of
  real-library vs. purpose-built fixture.

</code_context>

<specifics>
## Specific Ideas

- SC1/SC2 both require real JVM execution on both Scala legs, matching this milestone's consistent
  convention.
- Honesty about the fixture's own nature (real library vs. purpose-built) must be explicit in the gate
  evidence, mirroring SUSPEND-08's own disclosure convention — never silently presented as a real library if
  it's purpose-built, or vice versa.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. This is the last phase of the v0.9 milestone; after this phase's
own closing plan, the milestone lifecycle (audit → complete → cleanup) follows.

</deferred>
