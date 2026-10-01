# Phase 64: Coroutines Ground-Truth Spike - Context

**Gathered:** 2026-09-29
**Status:** Ready for research

<domain>
## Phase Boundary

Measure, via real `javap`/decompilation, the exact compiled ABI shape of a suspend-function-TYPE
parameter (`block: suspend CoroutineScope.() -> T`, as `launch`/`async`/`Flow` builders declare it), and
confirm `kotlinx-coroutines-core-jvm` resolves consistently across Gradle/sbt/Mill. Plus a minimal real
`Job`-cancellation round-trip proof. No construct-specific code (no `launch`/`async`/`Flow` facade) is
built in this phase — that is Phases 65-69's job. **Requirements**: COROUTINES-01 (ground-truth spike,
feeds Phases 65-69, not independently ticked in REQUIREMENTS.md).

</domain>

<decisions>
## Implementation Decisions

This is a pure ground-truth measurement phase in the same mold as Phase 57 — no founder-level product
ambiguity, and explicitly no code-design decision to make yet (that's what the spike's own GO/NO-GO
verdict feeds into, for Phase 65+). Per REQUIREMENTS.md, this is flagged **LOW-MEDIUM confidence** by
prior research — the single most load-bearing unverified claim in the entire coroutines sub-sequence — so
research must not assume the ABI shape from general `kotlinx-coroutines` knowledge; it must be measured
from a real compiled call site.

### What must be measured, concretely

1. **The suspend-lambda ABI shape.** Compile a real, minimal Kotlin call site using
   `kotlinx-coroutines-core`'s actual `launch { ... }` / `async { ... }`, then `javap -p -s -c` the
   generated call site and the synthesized lambda class. Record the exact parameter descriptor Kettle's
   own mapper/pickler would need to reproduce for a Scala-authored value to satisfy that parameter type
   (this directly determines Phase 66's reverse-bridge feasibility).
2. **Cross-build-tool artifact resolution.** Confirm `kotlinx-coroutines-core-jvm` (not the unclassified/
   Multiplatform `-core` artifact) resolves to the identical real jar via Gradle Module Metadata variant
   selection across Gradle, sbt, and Mill's independent classpath-resolution mechanisms — a genuine
   cross-build-tool risk this project has hit before with other Kotlin Multiplatform-published libraries.
3. **A minimal real `Job`-cancellation round-trip.** A derived facade's `.cancel()` called from Scala must
   cause a real running Kotlin coroutine's `delay()` to throw `CancellationException` and actually stop,
   executed on a real JVM. This is the mandatory foundation proof for the "thin facade over the real `Job`
   tree" architecture — not a reimplementation of cancellation semantics (explicitly out of scope per
   PROJECT.md/REQUIREMENTS.md's own anti-pattern list).
4. A written GO/NO-GO verdict for that "thin facade over the real Job tree" architecture, recorded
   explicitly (not left implicit) — if the measurement contradicts the architecture's own assumptions,
   research must say so plainly rather than forcing a GO verdict.

### Relationship to Phase 62/63 (file-region independence)

Unlike Phase 63 (same file region as Phase 62 — `Scala3TypeMapping.kt`/`KotlinToScala3Mapper.kt`), Phase
64 touches an entirely disjoint area: no `kettle-mapper`/`kettle-tasty-emitter` production code is read or
modified here at all. This phase is pure measurement (new `javap`-dump fixtures, a new minimal derived
`kettle-runtime`-adjacent proof, cross-build-tool project scaffolding under a scratch/evidence directory).
ROADMAP's "Depends on: Phase 63" is an explicit soft/sequencing dependency ("reduces the risk of
rediscovering the same erasure divergence Phases 59-61 already closed"), not a hard file/data dependency —
this phase's own research can proceed independently and in parallel with Phase 62/63's execution.

### Claude's Discretion

- Exact fixture shape and measurement tooling (real Gradle/sbt/Mill minimal projects under a scratch
  directory, or reuse of this project's own existing multi-build-tool test infrastructure if one already
  exists — check first).
- Whether the "thin facade over the real Job tree" GO/NO-GO verdict comes back GO, NO-GO, or GO-with-caveats
  — record whatever the real measurement shows, do not assume GO in advance.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The phase's real spec — read in full, not skimmed
- `.planning/REQUIREMENTS.md` — full `COROUTINES-01` text (Ground-Truth Spikes section) and the "Out of
  Scope" table's coroutines-specific entries (platform-specific dispatchers, hand-reimplementing Job/
  CoroutineScope, cats-effect/ZIO/Ox as mapping target).
- `.planning/ROADMAP.md` Phase 64 section — full goal/success-criteria text.
- `.planning/PROJECT.md` — "Deferred to v2" history for why COROUTINES-01..06 exists as its own six-phase
  sub-sequence, sequenced last.

### Existing code to understand before touching
- `kettle-runtime/` — the existing suspend-function CPS support (`FutureContinuation`,
  `Future.fromSuspend`) this spike's `Job`-cancellation proof will sit adjacent to; read to confirm this
  phase adds new evidence/fixture code only, not runtime production changes (`kettle-runtime`'s own
  `checkRuntimePurity` guard must stay green — see Phase 65's own success criteria for the purity
  constraint this whole sub-sequence must respect throughout).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable assets
- Phase 57's ground-truth-spike methodology and evidence-file format — apply identically here (real
  `javap -p -s -c` dumps, `DECISION`-line-per-question evidence files, this project's established
  convention).
- This project's existing multi-Scala-matrix-leg test infrastructure (`-PscalaTestVersion=3.3.8` for LTS)
  — check whether an analogous multi-build-tool (Gradle/sbt/Mill) test harness already exists anywhere in
  the repo before building one from scratch for the cross-build-tool resolution check.

### Established patterns
- "Measured, not assumed" verdict discipline (Phase 57/59-63 precedent) — a real compiled artifact/`javap`
  dump is the only acceptable evidence for the ABI-shape and cross-build-tool claims; general knowledge of
  `kotlinx-coroutines`' public API is explicitly NOT sufficient evidence per REQUIREMENTS.md's own
  LOW-MEDIUM-confidence flag.

</code_context>

<specifics>
## Specific Ideas

No specific product references — this phase's shape is entirely determined by COROUTINES-01's own
ground-truth-spike text, not by a stylistic or UX preference.

</specifics>

<deferred>
## Deferred Ideas

None new — construct-specific work (launch/async bridge, Flow, structured concurrency, milestone
acceptance) is already scoped to Phases 65-69, not this phase.

</deferred>

---

*Phase: 64-coroutines-ground-truth-spike*
*Context gathered: 2026-09-29*
