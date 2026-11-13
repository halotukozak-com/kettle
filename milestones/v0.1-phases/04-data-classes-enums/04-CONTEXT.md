# Phase 4: Data Classes & Enums - Context

**Gathered:** 2026-08-02 **Status:** Ready for planning

<domain>
## Phase Boundary

Kotlin data classes and enum classes translate into shapes indistinguishable in use from native Scala 3 case classes and
enums — not just structurally present, but behaviorally correct (`copy`/`equals`/`hashCode`/`unapply` work as a real
Scala 3 caller would expect). This phase builds on Phase 3's general IR extraction pipeline (extractor → intermediate
model → mapper → emitter), adding data-class and enum-class specific extraction/mapping/pickling rules.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion

This phase has no user-facing/visual decisions — it's backend compiler-plugin plumbing with concrete, technical success
criteria. All implementation choices are at Claude's discretion, guided by:

- Research findings in `.planning/research/FEATURES.md` (data classes → case classes: "Kotlin auto-generates
  equals/hashCode/toString/copy/componentN; Scala case classes auto-generate
  equals/hashCode/toString/copy/unapply/productElement. The generated methods differ in name and shape... faithful
  emission means synthesizing genuine case-class-shaped TASTY members, not just copying Kotlin's synthetic methods
  as-is"; enum classes → Scala 3 enums: "direct conceptual match... much cleaner 1:1 mapping than sealed-class-hierarchy
  handling")
- Dependency note from `.planning/research/FEATURES.md`: data classes are also a prerequisite for Phase 5's sealed
  hierarchies (most real sealed subtypes are data classes) — get this right and general enough to be reused there, not
  narrowly special-cased for this phase alone
- Phase 3's general intermediate model and mapper (once it lands) — this phase extends that model with
  data-class/enum-specific extraction, not a parallel pipeline

</decisions>

<code_context>

## Existing Code Insights

### Reusable Assets

- Phase 3's IR extractor, intermediate model (`kettle-model`), semantic mapper (`kettle-mapper`), and general pickler
  (`kettle-tasty-emitter`) — this phase adds data-class/enum-specific rules on top, not new infrastructure
- `kettle-testkit` (`ScalaOracle`, `TastyInspector`) — reuse for acceptance tests, same as every prior phase

### Established Patterns

- Ground-truth empirical measurement before implementing byte-level pickling logic (established in Phase 2, continued in
  Phase 3 for objects/generics)
- TDD discipline throughout
- Six-module split with strict dependency direction

### Integration Points

- Data class extraction/mapping feeds into the same TASTY emission pipeline Phase 3 builds; case-class-specific TASTY
  tagging (the `CASE` flag mentioned in `.planning/research/PITFALLS.md`'s tag list) plus real `copy`/`unapply`/
  `productElement`-shaped members, not copies of Kotlin's `componentN`
- Enum classes map to Scala 3 `enum` — a cleaner, more constrained target than the general sealed-hierarchy machinery
  Phase 5 will need

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond what's already captured in PROJECT.md, REQUIREMENTS.md (DATA-01, DATA-02), and the
research documents.

</specifics>

<deferred>
## Deferred Ideas

- Sealed class/interface hierarchies (Phase 5) — this phase's data-class work is an explicit prerequisite, but
  sealed-hierarchy discovery/emission itself is out of scope here
- Extension functions, method-body translation — Phases 6-7

</deferred>
