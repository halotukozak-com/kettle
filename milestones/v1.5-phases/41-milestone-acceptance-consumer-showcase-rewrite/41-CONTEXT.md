# Phase 41: Milestone Acceptance — Consumer-Showcase Rewrite - Context

**Gathered:** 2026-09-16
**Status:** Ready for planning

<domain>
## Phase Boundary

`examples/consumer-showcase` is rewritten to use the real, idiomatic Kotlin API for all five original gaps
navigated around during v1.4, with zero workarounds remaining — the milestone's own falsifiable acceptance
bar, matching v1.4 Phase 34's precedent. Frozen-boundary expectation: `examples/consumer-showcase` only,
zero Kettle engine `src/main` files touched.

All five underlying engine fixes are now closed as of this context being written:
- COMPANION-01/02 (Phase 38) — real `Status.OK`, real `Response.create(...)`
- VARARG-01 (Phase 40, closed via gap-closure wave 40-08..40-11) — real `routes(vararg ...)`, BOTH
  overloads, both matrix legs, zero `NoSuchMethodError`
- DEFAULTBRIDGE-01 (Phase 39) — real `Clock.System.now().toLocalDateTime(zone)`
- QUERYFACADE-01 (Phase 40.1) — real typed `Lens` API (`Query.string()`), `VerifyError` gone

This phase is now unblocked on all five fronts — no known engine defect should force a workaround anywhere
in the rewrite.

</domain>

<decisions>
## Implementation Decisions

### Scope of "zero workarounds remaining"
- Full sweep of `Main.scala`/`Describe.scala`, not just the 5 originally-named call sites — read through
  and flag/fix anything else that looks like a workaround, even if not one of the original five.

### Vararg risk (now moot, decision preserved for record)
- User's original instruction: if Phase 40's vararg fix landed PARTIAL, Phase 41 should wait for full
  resolution rather than proceeding with a documented residual workaround. Phase 40's gap-closure wave
  (40-08..40-11) fully resolved this — VARARG-01 is Validated, both `routes(vararg RoutingHttpHandler)`
  and `routes(vararg Pair<Method, HttpHandler>)` execute correctly via real `T*` syntax. No blocker remains.

### README
- Update `examples/consumer-showcase/README.md` to match the rewritten code — it currently documents the
  five workarounds as the state of the world; leaving it stale after the rewrite would mislead anyone
  reading the example.

### Claude's Discretion
- Exact observable/assertion shape for each of the five real-API call sites (mirroring whatever pattern
  each fix's own acceptance test already established — e.g. `Http4kConsumerProofTest.kt`'s SC1/SC2 tests
  for vararg, `40.1-03`'s `lens.meta.location == "query"` observable for Lens).
- Whether to restructure `Main.scala` significantly or do a minimal in-place swap of workaround call sites
  for real ones — driven by what "full sweep" actually turns up, not decided in advance.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The five gaps and their real-API replacements
- `examples/consumer-showcase/src/main/scala/Main.scala` — the file being rewritten. Known workaround
  locations at time of this context: `Status.fromCode(200)` (~line 202-205) → `Status.OK`/sibling
  constants; `MemoryResponse(status, ...)` (~line 221) → `Response.create(...)`; `HttpKt.routes(java.util
  .List.of(...))` (~line 278-279) → real `routes(vararg ...)` with `T*` syntax; a Clock/`OverloadMarker`
  blocked comment (~line 77) → real `Clock.System.now().toLocalDateTime(zone)`; a Lens-avoidance comment
  (~line 185) → real `Query.string()`/`Path.of()`/`Body.auto()`.
- `examples/consumer-showcase/README.md` — needs updating to match the rewrite (see decisions above).

### Precedent for this phase's own structure
- `.planning/milestones/v1.4-phases/34-milestone-acceptance/34-CONTEXT.md` — the exact same shape of
  phase (real-library consumer-showcase rewrite closing a milestone) from v1.4. Its acceptance-criteria
  structure (compiles against real unmodified jars, executes end-to-end on real JVM, runs green under the
  project's own automated gate) is the pattern to mirror.
- `.planning/milestones/v1.4-phases/34-milestone-acceptance/34-GATE-EVIDENCE.md` — how that phase rendered
  its own gate evidence.

### Each gap's own closing evidence (what "real" looks like for each)
- `.planning/phases/38-companion-surface-backing/38-GATE-EVIDENCE.md` — COMPANION-01/02 (Status/Response)
- `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md` (Gap closure section) — VARARG-01
- `.planning/phases/39-default-parameter-bridge-exposure/39-GATE-EVIDENCE.md` — DEFAULTBRIDGE-01 (Clock)
- `.planning/phases/40.1-query-facade-supertype-fix/40.1-GATE-EVIDENCE.md` — QUERYFACADE-01 (Lens)

### Known non-blocking findings to navigate (not fix)
- `.planning/phases/40-generic-array-vararg-support/deferred-items.md` — a separate, pre-existing
  `RoutingHandler<R,F,Self>.invoke(Request): R` generics gap (`IncompatibleClassChangeError`), assessed
  low-risk for this phase since the current `Main.scala` never calls `.invoke(...).status` directly in
  Scala code (dispatch happens via a real HTTP round-trip instead). Worth checking during the rewrite
  rather than rediscovering mid-phase if a new direct `.invoke(...)` call is introduced.
- `.planning/phases/40.1-query-facade-supertype-fix/deferred-items.md` — a pre-existing `TargetNameSpikeTest`
  cross-task Gradle-parallelism flake (test-infra only, unrelated to this phase).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- Each of the four fix phases' own acceptance tests (`Http4kConsumerProofTest.kt`,
  `KotlinxDatetimeConsumerProofTest.kt` if it exists, the Lens/Query proof in `40.1-03`) already demonstrate
  the exact real-API call shape this phase's rewrite should use — read them as the reference implementation
  before writing `Main.scala`'s new code.

### Established Patterns
- v1.4 Phase 34 already did this exact kind of phase once (four gaps, not five) — its own plans/SUMMARY
  files are a structural template, not just its CONTEXT.md.

### Integration Points
- `examples/consumer-showcase/build.sbt` may need no changes (frozen boundary is examples-only) unless a
  dependency version needs bumping to match what the fix phases actually tested against (e.g.
  `http4k-core:6.58.0.0`, `kotlinx-datetime-jvm:0.8.0` per Phase 39's evidence).

</code_context>

<specifics>
## Specific Ideas

No specific ideas beyond ROADMAP's own SC1-5 and the "full sweep" scope decision above.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. (Suspend-function support and the full-docs milestone are
both separately tracked for AFTER v1.5 closes, not deferred ideas within this phase.)

</deferred>

---

*Phase: 41-milestone-acceptance-consumer-showcase-rewrite*
*Context gathered: 2026-09-16*
