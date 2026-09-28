# Phase 57: Ergonomics Ground-Truth Spikes & Verdicts - Context

**Gathered:** 2026-09-28
**Status:** Ready for planning

<domain>
## Phase Boundary

Resolve four "measure first" backlog items with written, falsifiable verdicts before any BOUNDS/erasure
implementation work starts (Phases 59-60) and before spending engineering time on Metals/Zinc/scala-cli
items that may already be closed or need no code at all. Parallel-safe with Phase 56 (sequenced after it by
phase number only, no real dependency). No BOUNDS-shaped mapper/emitter code is written in this phase —
that's explicitly out of scope, deferred to Phases 59-60 which consume this phase's own ground truth.

</domain>

<decisions>
## Implementation Decisions

This phase is entirely measurement methodology, already fully specified by ROADMAP.md's own four success
criteria (BSP-export probe, Zinc recompile-set measurement, scala-cli dated re-check, kotlinc/javap erasure
ground truth) — no founder-level product/UX ambiguity to discuss. Matches this project's own established
"pre-construction spike" pattern (CSPIKE-01, TSPIKE-01/02, GENINFER-01, Phase 46's canary spike): write a
real, falsifiable verdict per item, implement only where the verdict says GO, and a well-evidenced NO-GO
(or "stays out of scope") is a complete, acceptable phase outcome — not a failure to force past.

### METALS-01 (BSP-export probe)
- Real probe per delivery layer: sbt (`bloopInstall`/`--client`), Mill (`mill.bsp`) — written GO/NO-GO
  verdict PER LAYER, implement only where GO. A NO-GO on one or both layers is an acceptable, complete
  outcome (matching Phase 46's own precedent), not something to force.

### DELIVER-02 (Zinc per-file granularity)
- Real multi-file sbt consumer project, real one-class dependency-version bump, observable is Zinc's own
  recompiled-file/analysis output — not build success/failure alone (a build can succeed while
  over-recompiling everything, silently invalidating the granularity claim).

### SCALACLI-02 (re-check)
- Fresh, dated check of scala-cli's CURRENT release (not the v1.3 TSPIKE-era version) for a post-resolution
  extension point. Absent one, stays explicitly out of scope with the check's date recorded — matching
  v1.3's own TSPIKE-02 NO-GO precedent. If a new extension point IS found, this phase records that finding
  and escalates the scope decision to the user rather than silently expanding into implementation (this
  phase's own frozen boundary forbids new-feature construction).

### Shared bounds/erasure ground-truth spike (feeds Phases 59-60, not independently ticked as its own
requirement — see REQUIREMENTS.md's own "Ground-Truth Spikes" section)
- Real kotlinc-compiled, `javap`-dumped erasure descriptor for a genuine two-interface-bound fixture, BOTH
  method-level and class-level shapes, recorded as ground truth. Zero BOUNDS-shaped mapper/emitter code
  written here — purely measurement, consumed by Phase 59 (BOUNDS-01) and Phase 60 (BOUNDS-02 class-level).

### Claude's Discretion
- Whether all four items land in one plan or are split across 2-3 plans — they're independent measurements
  with no file contention (confirmed by this milestone's own architecture research), so parallelization
  across plans/waves is safe; use judgment based on natural grouping (e.g., the two build-tool-integration
  spikes together, the two type-system spikes together) vs. planner's own preferred granularity.
- Exact fixture construction for the two-interface-bound erasure spike (a purpose-built synthetic fixture,
  since this milestone's own FEATURES.md research found no confirmed real-library trigger for the
  all-interface-bound shape specifically) — any honestly-labeled, minimal fixture that exercises a genuine
  `<T : A, T : B>`-shaped (or `<T : A & B>`) two-interface bound at both method and class level is
  acceptable.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Spike methodology precedent
- `.planning/milestones/v1.3-phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` — the
  TSPIKE-01/02 written-verdict format this phase's own verdicts should mirror
  (LOCKED/GO/NO-GO with real evidence, not a prose recommendation)
- `.planning/milestones/v1.6-phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/46-VERDICT.md`
  — the most recent example of a well-evidenced NO-GO being a complete, accepted phase outcome
- `.planning/milestones/v1.6-phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/46-GATE-EVIDENCE.md`
  — structure to mirror for this phase's own closing evidence

### v2.0 research (this milestone's own synthesis, already covers all four items)
- `.planning/research/ARCHITECTURE.md` — per-item integration analysis, explicitly names METALS-01/
  DELIVER-02/SCALACLI-02 as "forward-looking spikes by design, not yet-measured code" and specifies exactly
  what to measure for each
- `.planning/research/PITFALLS.md` — classic Java/Scala/Kotlin generics-erasure interop traps most likely
  to bite the shared BOUNDS erasure spike specifically (bridge methods, wildcard-vs-declaration-site
  variance mismatches)
- `.planning/research/FEATURES.md` — confirms no known real-library trigger exists for the all-interface
  intersection-bound shape; recommends a purpose-built fixture

### Requirements
- `.planning/REQUIREMENTS.md` — METALS-01, DELIVER-02, SCALACLI-02 entries (lines ~69-82), plus the
  "Ground-Truth Spikes" section (the shared BOUNDS erasure spike, not independently ticked)

No other external specs — requirements are fully captured above.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `KettleClasspathOverride` (both `kettle-sbt-plugin` and `kettle-mill-plugin` have their own copy per
  Phase 25's `kettle-consumer-support` extraction pattern) — the substitution mechanism METALS-01's BSP
  probe checks for visibility.
- v1.3 Phase 26's own TSPIKE scratch-probe methodology (a real, throwaway scratch project measuring a
  specific claim, verdict recorded, scratch project discarded or kept as a minimal regression fixture per
  planner's judgment) — the established pattern for all four of this phase's spikes.

### Established Patterns
- "Measured, not assumed": every spike in this project's history produces a written, falsifiable verdict
  with real command output quoted, never a reasoned-but-unmeasured recommendation.
- A NO-GO is a complete, acceptable phase outcome when well-evidenced (TSPIKE-02, Phase 46's SPEED-06) —
  the gate firing correctly, not a forced positive result, is what "done" looks like for a spike.

### Integration Points
- None new — this phase produces verdicts/ground-truth documents only. Any GO-verdict implementation work
  is explicitly out of this phase's own scope (would be a future phase if METALS-01 lands GO on any layer,
  or if SCALACLI-02 finds a new extension point).

</code_context>

<specifics>
No specific requirements beyond the phase boundary and decisions above.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. (No interactive discussion was needed: all four items are
already fully specified by ROADMAP.md's own success criteria as pure measurement/verdict work, no
founder-level product ambiguity — matching Phase 46/TSPIKE-01/02's own precedent of skipping discuss-phase
questions for spike-shaped phases.)

</deferred>

---

*Phase: 57-ergonomics-ground-truth-spikes-verdicts*
*Context gathered: 2026-09-28*
