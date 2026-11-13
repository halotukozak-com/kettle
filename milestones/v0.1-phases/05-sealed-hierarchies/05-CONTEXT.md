# Phase 5: Sealed Hierarchies - Context

**Gathered:** 2026-08-24 **Status:** Ready for planning

<domain>
## Phase Boundary

Kotlin sealed class/interface hierarchies — including hierarchies whose subclasses are declared across multiple files
within the same module, and hierarchies nested more than one level deep — translate into genuine Scala 3 `sealed trait`
(or `sealed abstract class`) + case-class-subtype hierarchies, never a Scala 3 `enum`. A Scala 3 `match` over any level
of such a hierarchy must be exhaustiveness-checked correctly by `scalac`. This phase builds on Phase 4's data-class
runtime-backing infrastructure (`ClassFileEditor`, `RuntimeBackingSpec`, `.kettle-backing` sidecar,
`RuntimeBackingPass`)
since most real sealed subtypes are themselves data classes (e.g. Arrow's `Either.Left`/`Right`).

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion

This phase has no user-facing/visual decisions — it's backend compiler-plugin plumbing with concrete, technical success
criteria (same category as Phases 1-4, all of which used Claude's Discretion). All implementation choices are at
Claude's discretion, guided by:

- Research findings in `.planning/research/FEATURES.md`: sealed hierarchies must map to a **sealed trait/abstract class
    + case-class subtypes**, not a Scala 3 `enum` — Kotlin sealed classes impose none of the constraints Scala 3 `enum`
      requires (subclasses can be `data class`, plain `class`, or nested `object`; can live in separate files since
      Kotlin 1.5; can carry arbitrary extra members per subtype)
- Explicit dependency noted in FEATURES.md: "Data classes → case classes is a prerequisite for sealed-hierarchy
  fidelity, not an independent feature" — Phase 4's case-class runtime backing (module class + `Product`/`Equals`
  bytecode augmentation) is the direct foundation for sealed-subtype-that-is-a-data-class shapes here
- `.planning/research/PITFALLS.md` Pitfall 3 (whole-module subclass discovery): Scala's exhaustiveness checker and the
  JVM-level `@scala.annotation.internal.Child` annotations require **all** direct subclasses to be known at the moment
  the sealed supertype's TASTY is finalized/emitted. Kotlin only requires same-package-same-module, not same-file —
  subclasses may legally live in separate files. A per-file/per-class IR-generation hook that emits TASTY before all
  sibling files are resolved will silently under-report children, producing either false non-exhaustiveness or a
  false-safe `match` with a real runtime `MatchError` risk. This phase requires a genuine two-pass whole-module
  discovery step (find all direct subclasses across the entire module before emitting the sealed supertype's TASTY), not
  an incremental/streaming approach
- Nested/multi-level hierarchies (a sealed subtype that is itself sealed) must remain exhaustiveness-checkable at every
  level, not just the root — this is SEALED-03's explicit success criterion and should inform how the subclass-discovery
  and `@Child`-encoding logic is structured (recursive, not root-only)

</decisions>

<code_context>

## Existing Code Insights

### Reusable Assets

- Phase 3's IR extractor, intermediate model (`kettle-model`), semantic mapper (`kettle-mapper`), and pickler
  (`kettle-tasty-emitter`) — this phase adds sealed-hierarchy-specific extraction/mapping/pickling rules on top
- Phase 4's `ClassFileEditor` (ASM-based JVM bytecode editing), `RuntimeBackingSpec` + `.kettle-backing` sidecar
  protocol, and `RuntimeBackingPass` (wired into `TastyAttributionPass`, running before TASTY attribution) — sealed
  subtypes that are data classes reuse `CaseClassRuntimeBacking` directly; the sidecar mechanism generalizes to carrying
  sealed-hierarchy semantics (parent/children linkage) from IR-generation time to post-compile time the same way it
  already carries case-class/enum semantics
- `kettle-testkit` (`ScalaOracle`, `TastyInspector`, `KettleEmittedClasspath`) — reuse for acceptance tests, same
  pattern as every prior phase; the "three rungs of evidence" pattern established in Phase 4 (typecheck-only →
  reflection-execution → real-scalac-compile-and-execute) is directly applicable here too, especially for proving
  exhaustiveness checking actually fires (a typecheck-only rung can prove a non-exhaustive `match` is rejected by
  `scalac`, which reflection execution cannot)

### Established Patterns

- Ground-truth empirical measurement before implementing byte-level pickling logic (established in Phase 2, continued
  through Phases 3-4)
- TDD discipline throughout
- Six-module split with strict dependency direction
- `@scala.annotation.internal.Child` annotation must be encoded as `TERMREF` in `TYPEAPPLY` type-argument position (a
  fact already discovered and load-bearing in this codebase for other TASTY encoding work) — the same care applies to
  sealed-hierarchy `Child` annotations

### Integration Points

- Sealed-hierarchy extraction feeds into the same TASTY emission pipeline Phases 3-4 built; requires a new whole-module
  discovery pass (likely running before or alongside the existing per-file `IrGenerationExtension` hook) to collect all
  direct subclasses of every sealed type before any of that module's TASTY is finalized
- `SEALED` TASTY flag plus `@Child` annotation encoding on the sealed supertype; subclasses that are data classes route
  through Phase 4's existing `CaseClassRuntimeBacking`/`RuntimeBackingPass` machinery unchanged

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond what's already captured in PROJECT.md, REQUIREMENTS.md (SEALED-01, SEALED-02,
SEALED-03), and the research documents (`FEATURES.md`, `PITFALLS.md` Pitfall 3, `ARCHITECTURE.md`).

</specifics>

<deferred>
## Deferred Ideas

- Extension functions, method-body IR translation (Phases 6-7) — a Kotlin `when` expression over a sealed hierarchy
  becoming a genuine Scala 3 `match` with correct branch bodies is explicitly Phase 7's BODY-02, not this phase's
  concern; this phase only needs to make the *type-level* hierarchy exhaustively matchable, not translate `when`/`match`
  bodies themselves
- Arrow real-world validation (`Either`/`Ior` sealed hierarchies with generic variance) — Phase 8

</deferred>
