# Phase 2: TASTY Emitter Core - Context

**Gathered:** 2026-08-01 **Status:** Ready for planning

<domain>
## Phase Boundary

The TASTY-writing core works and is provable standalone, using hand-built fixtures, before the Kotlin-reading side needs
to be trusted. This phase builds `kettle-tasty-emitter`: a from-scratch tree-walking pickler on top of `tasty-core`'s
buffer/format primitives (no public TASTY writer library exists, per `.planning/research/PITFALLS.md` Pitfall 1 and
`.planning/research/ARCHITECTURE.md`), proven by pickling a hand-built minimal class tree model into bytes a real Scala
3 compiler accepts as a classpath dependency — using Phase 1's `kettle-testkit` verification harness (structural parse,
semantic diff, real-compiler round trip) as the proof mechanism, not new test infrastructure.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion

This is a pure infrastructure phase — no user-facing behavior, only the TASTY-writing mechanism and its proof. All
implementation choices (exact pickler internals, tree-model shape for this phase's minimal fixtures, section-write
ordering) are at Claude's discretion, guided by:

- Research findings in `.planning/research/STACK.md` (`org.scala-lang:tasty-core_3` for buffer/tag primitives,
  `ch.epfl.scala:tasty-query_3:1.8.0` for read-only stdlib symbol lookup, target a low/LTS-aligned TASTY minor version)
- Architecture findings in `.planning/research/ARCHITECTURE.md` (Pattern 2: reference-implementation-not-dependency —
  use dotc's `TreePickler`/`TastyPickler` source as a design reference, never a dependency; Pattern 3: external stdlib
  references resolved by `tasty-query` lookup, not hand-encoded)
- Pitfalls findings in `.planning/research/PITFALLS.md` (Pitfall 1: no TASTY writer library exists, budget for a bespoke
  pickler as core architecture; Pitfall 2: target a documented minimum Scala 3 version, e.g. the LTS floor, for maximum
  downstream `scalac` compatibility)
- Phase 1's `01-RESEARCH.md` and its concrete version pins (Kotlin 2.4.0, `tasty-core_3`/`scala3-compiler_3` 3.8.4,
  Scala 3 LTS floor 3.3.8, `tasty-query_3` 1.8.0) — this phase should reuse those same pins, not re-derive them
- Phase 1's `kettle-testkit` verification harness (`ScalaOracle`, `TastyInspector`, `RealCompilerRoundTripTest`
  infrastructure) — this phase's proof should use that harness against the new emitter's output, not build parallel
  verification tooling

</decisions>

<code_context>

## Existing Code Insights

### Reusable Assets

- `kettle-testkit` module (Phase 1): `ScalaOracle.kt` (in-process `dotc` Driver wrapper), `TastyInspector.kt`
  (tasty-query read-back), `ConsumerFixtures.kt`/`RealCompilerRoundTripTest.kt` (real-compiler round trip) — this
  phase's emitter output should be run through this exact harness as its acceptance test
- `kettle-tasty-emitter` module scaffold (Phase 1, `01-01-PLAN.md`): empty Gradle module already wired into the
  multi-module build with `tasty-core` as a dependency placeholder

### Established Patterns

- Six-module split established in Phase 1: `kettle-model` (zero compiler deps), `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`
- Version catalog (`gradle/libs.versions.toml`) established in Phase 1 for all dependency coordinates — reuse existing
  aliases, add new ones there rather than hand-writing coordinates in this module's `build.gradle.kts`

### Integration Points

- `kettle-tasty-emitter` consumes the Scala 3 tree model shape it will itself define for this phase's minimal fixtures
  (full `kettle-model.scala3tree` types come in later phases per `.planning/research/ARCHITECTURE.md`'s module map —
  this phase can use a local/minimal placeholder shape scoped to what's needed to prove the pickler, without
  over-building the general model prematurely)
- Proof path: emitter writes `.tasty` bytes → Phase 1's `TastyInspector` (tasty-query) reads it back → Phase 1's
  `ScalaOracle`/round-trip harness compiles a real Scala 3 consumer against it

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond what's already captured in PROJECT.md, REQUIREMENTS.md (EMIT-01 through EMIT-03), and
the research documents — open to standard approaches for pickler internals and fixture design.

</specifics>

<deferred>
## Deferred Ideas

- Full `kettle-model.intermediate`/`kettle-model.scala3tree` general-purpose model — deferred to Phase 3+ where the
  Kotlin-reading side needs a real, general-purpose target shape. This phase should use only the minimal tree-model
  shape needed to prove the pickler works, per `.planning/research/ARCHITECTURE.md`'s guidance not to over-invest in
  body-translation or general modeling this early.

</deferred>
