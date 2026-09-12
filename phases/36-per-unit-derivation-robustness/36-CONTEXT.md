# Phase 36: Per-Unit Derivation Robustness - Context

**Gathered:** 2026-09-12 (auto mode — small, well-understood robustness fix with no user-facing gray areas)
**Status:** Ready for planning

<domain>
## Phase Boundary

`DerivedJarAssembler.assembleFromModule`'s emit loop (step 4, `kettle-consumer/src/main/kotlin/dev/kettle/
consumer/DerivedJarAssembler.kt:127-133`) isolates each unit's derivation failure so one throwing unit is
recorded as a located skip and the rest of the jar still derives, instead of the whole `assemble(...)` call
aborting. This is ROBUST-01, the sole requirement of this phase. Fixing any of the actual bugs this
robustness gap used to mask (Lens, companion-backing, etc.) is explicitly OUT of this phase — those are
Phases 37-40.

</domain>

<decisions>
## Implementation Decisions

### Skip representation
- [auto] Reuse the EXISTING `DerivedJar.skipped: List<String>` field (already returned by `assemble`,
  already populated by mapper-level refusals via `mapperUnsupported`/`frontEndDiagnostics`) rather than
  inventing a new diagnostic channel. A per-unit emission failure should be recorded the same way an
  already-known-unsupported construct is recorded — one consistent "here's what didn't make it into the
  jar, and why" surface for callers.

### Failure granularity
- [auto] Catch around each `Scala3TastyEmitter().writeTo(...)` call (one unit = one unopened `try`), not
  around the whole `for` loop — the goal is exactly "one throwing unit doesn't take down its neighbors,"
  so the catch boundary must be per-iteration.

### What to catch
- [auto] Claude's discretion during planning/research — needs real measurement of what
  `Scala3TastyEmitter().writeTo(...)` can actually throw (checked exceptions, `IllegalStateException`,
  `IllegalArgumentException` per the Lens bug's own signature, etc.) before deciding the catch type. Don't
  catch bare `Throwable`/swallow `OutOfMemoryError`-class problems — catch the realistic emission-failure
  exception types actually observed, consistent with this project's "measured, not assumed" discipline.

### Regression proof shape
- [auto] Needs a real fixture with N good units + 1 deliberately-throwing unit (reusing whatever real
  gap is easiest to construct a minimal synthetic trigger for, OR a synthetic fault-injection point if
  research finds no clean natural trigger) proving: (a) the N good units still derive correctly, (b) the
  bad unit shows up in `skipped`, (c) `assemble(...)` returns normally instead of throwing. Matches this
  project's own regression-fixture convention (v1.4 Phases 30-33 each paired a bare + realistic-shape
  fixture with a real re-run against the actual triggering library).

### Claude's Discretion
- Exact skip message format/wording in `skipped: List<String>`
- Whether the fix needs any change to `MetadataDiagnostic`/`UnsupportedFeature` or stays entirely local to
  `DerivedJarAssembler.kt`
- Logging/verbosity of a caught-and-skipped unit failure

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Root cause and rationale
- `.planning/research/post-v1.4-candidates.md` § Thread 1 (bucket A2) and § Thread 2b — why this gap
  mattered: it's *why* the Phase 30 `Handshake` and the `Lens` findings were whole-jar-fatal instead of
  1-unit skips
- `.planning/research/unsupported-construct-triage.md` bucket A2 — "should probably land FIRST (it
  de-risks everything else and turns future 'sixth gap' surprises into graceful skips)"
- `.planning/PROJECT.md` § "Current Milestone: v1.5 Engine Gap Closure" — full milestone framing
- `.planning/ROADMAP.md` § Phase 36 — phase goal, success criteria, frozen-boundary expectation
  (`kettle-consumer`)

### The code this phase touches
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` — the emit loop (step 4,
  currently lines ~127-133) and the `DerivedJar` data class (currently lines ~52-63) whose `skipped` field
  is the natural reuse target

No other external specs — requirements fully captured in ROADMAP.md's ROBUST-01 wording and the decisions
above.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `DerivedJar.skipped: List<String>` (`DerivedJarAssembler.kt:54`) — already exists, already returned by
  `assemble(...)`, already the place a caller looks for "what didn't make it in." A per-unit emission
  failure should append here, not invent a parallel mechanism.
- `mapperUnsupported: List<UnsupportedFeature>` / `frontEndDiagnostics: List<MetadataDiagnostic>`
  (`DerivedJarAssembler.kt:56-57`) — the existing sibling located-skip mechanisms at the mapper/front-end
  layers; this phase adds the missing third one at the *emission* layer.

### Established Patterns
- The mapper's own `refuse(...)` mechanism (referenced in the code comment at `DerivedJarAssembler.kt:118
  -122`) already degrades gracefully past a non-fatal refusal and keeps mapping everything else — this
  phase brings the SAME graceful-degradation philosophy to the emission step, which currently has none.
- Step 5's existing `check(...)` Pitfall-1 guard shows the codebase's convention for a clear, located,
  descriptive failure message when something in this pipeline goes wrong — match that tone for the new
  skip messages.

### Integration Points
- Single integration point: the `for (unit in mapped.units) { Scala3TastyEmitter().writeTo(...) }` loop,
  step 4 of `assembleFromModule`. No other module needs to change — `kettle-tasty-emitter`'s
  `Scala3TastyEmitter` itself is NOT expected to change; this is purely a caller-side isolation fix in
  `kettle-consumer`.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the ROADMAP.md wording and the auto-selected decisions above — this phase
was pre-scoped in detail during `/gsd:new-milestone`'s requirements-definition pass, confirmed by the user.

</specifics>

<deferred>
## Deferred Ideas

None new — the six other v1.5 gaps (LENS-01, FBOUND-01, COMPANION-01/02, DEFAULTBRIDGE-01, VARARG-01,
EXAMPLE-02) are already scoped to their own Phases 37-41 in ROADMAP.md, and the A8/A9/A10/METALS-01/
kettle-runtime/comment-de-slop items are already scoped OUT of v1.5 entirely in REQUIREMENTS.md's v2
section.

</deferred>

---

*Phase: 36-per-unit-derivation-robustness*
*Context gathered: 2026-09-12*
