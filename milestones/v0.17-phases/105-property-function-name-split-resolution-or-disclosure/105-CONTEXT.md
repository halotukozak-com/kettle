# Phase 105: property-function-name-split-resolution-or-disclosure - Context

**Gathered:** 2026-10-24
**Status:** Ready for planning

<domain>
## Phase Boundary

A name colliding between a top-level property and a top-level function across two files of the same package
is either genuinely merged into one callable derived object, or confirmed as a permanent Scala-side
limitation (Scala cannot hold both a `val` and a `def` of one name in one object) and disclosed as such,
rather than left as a silent, unexplained refusal.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/research-gated phase, same shape
as Phase 103/104 and v0.16's own gap-fix phases (95-102). Success Criterion 1 explicitly requires a written
fixable-vs-permanent verdict BEFORE any production code change — this is a research-first phase, not an
assumed-fixable one.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `102-GATE-EVIDENCE.md` (Phase 102, `.planning/phases/102-.../`) names this exact mechanism and its current
  behavior: "a name colliding between a top-level property and a top-level function across files is still
  refused, not merged (Scala cannot hold both a `val` and a `def` of one name in one object) — left split
  and reported, one diagnostic per such name, exactly as `mergeCrossFileToplevelCollisions` was designed."
  This is the mapper's OWN deliberate design choice for this one collision shape, not an accidental gap —
  research must determine whether that original design choice was itself a true Scala-side necessity or
  whether some Scala 3 mechanism unknown at design time (eta-expansion, an apply-shaped synthetic wrapper,
  etc.) could lift it.
- `mergeCrossFileToplevelCollisions` (the mapper pass itself — exact file to be pinned down by research) —
  already merges SOME cross-file top-level collisions (functions-with-functions, e.g. Arrow's `flatMap`
  co-located per 102-GATE-EVIDENCE.md's "Scope Decision -- co-located names in other libraries"); the
  val/def case is the one shape it still refuses.
- `kettle-testkit` real-library consumer-proof suites — reusable for a real kotlinx-html call site if one
  exercises this exact collision shape.

### Established Patterns
- This milestone's own fix-phase shape (mirroring Phases 103-104 and v0.16's 95-102): research measures first
  (here: a written verdict on fixability, not just a root-cause location), then either a regression fixture +
  fix lands, or the permanent-limitation finding is disclosed in `docs/FEATURE_PARITY.md` with the existing
  refusal diagnostic regression-tested to stay in place.
- Per ROADMAP Success Criterion 1: this is explicitly a two-outcome phase (fixable XOR permanent limitation) —
  the plan structure itself may differ sharply depending on which outcome research finds, unlike Phases 103/104
  which were both known-fixable going into planning.

### Integration Points
- The mapper's cross-file top-level merge pass (`KotlinToScala3Mapper` or a sibling file — left for
  `105-RESEARCH.md` to pin down exactly) and whatever TASTY-level mechanism (if any) could let one derived
  Scala object expose both a `val` and a `def` of the same name — not assumed to exist; research must measure
  this against real Scala 3 semantics, not assume either outcome.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the phase's own stated Success Criteria (`ROADMAP.md`) and the explicit scope
guard from the roadmap's own grouping rationale: this phase is independent of Phases 103-104, 106-107 — no
shared file or mechanism was found with any of them during roadmapping.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>

---

*Phase: 105-property-function-name-split-resolution-or-disclosure*
*Context gathered: 2026-10-24 via autonomous infrastructure-phase default (no interactive discuss needed)*
