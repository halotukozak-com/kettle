# Phase 3: Kotlin IR Extraction & Core Type Mapping - Context

**Gathered:** 2026-08-02 **Status:** Ready for planning

<domain>
## Phase Boundary

The full pipeline — Kotlin compiler plugin, IR extraction, mapper, emitter, Gradle wiring — works end-to-end for the
cleanest, most mechanical Kotlin constructs: classes/interfaces with inheritance, generics with declaration-site
variance, top-level functions/properties, and objects/companion objects. This is the first phase where a real Gradle
build on a real Kotlin module (not a hand-built tree model) produces a `.tasty` file, using the emitter core proven
standalone in Phase 2.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion

This phase has no user-facing/visual decisions — it's backend compiler-plugin plumbing with concrete, technical success
criteria. All implementation choices (exact IR-extraction visitor structure, intermediate model shape, variance-mapping
details, Gradle plugin wiring specifics) are at Claude's discretion, guided by:

- Research findings in `.planning/research/STACK.md` (Kotlin 2.4.0, `IrGenerationExtension` as the single stable
  extension point, no FIR extensions needed, `kotlin-compiler` not `-embeddable`)
- Architecture findings in `.planning/research/ARCHITECTURE.md` (five-module pipeline: IR Extractor → Intermediate
  Model → Semantic Mapper → TASTY Emitter; `kettle-compiler-plugin` and `kettle-gradle-plugin` as separate artifacts
  referenced only by Maven coordinates, never direct class dependencies — Anti-Pattern 3)
- Features findings in `.planning/research/FEATURES.md` (classes/interfaces, generics/variance, objects/companion
  objects, top-level functions/properties are all "table stakes," near-1:1 JVM-level mappings, low-medium complexity —
  the cleanest starting point)
- Pitfalls findings in `.planning/research/PITFALLS.md` (Pitfall 8: Kotlin plugin API instability — isolate FIR-touching
  code behind a seam, though this phase shouldn't need FIR at all per the architecture decision; Pitfall 9: incremental
  compilation tension with whole-module analysis — not yet load-bearing until Phase 5's sealed hierarchies, but worth
  keeping in mind for the extraction design)
- Phase 2's proven `kettle-tasty-emitter` (`TastyEmitter`, `ClassPickler`, `StdlibSymbols`) and `kettle-testkit`
  (`ScalaOracle`, `TastyInspector`) — this phase's IR extractor and mapper feed into that existing, tested emitter; do
  not rebuild or duplicate emitter/pickling logic

</decisions>

<code_context>

## Existing Code Insights

### Reusable Assets

- `kettle-tasty-emitter` module (Phase 2): `TastyEmitter.writeTo(...)`, `ClassPickler`, `StdlibSymbols`/
  `ResolvedStdlibRef` — the proven emitter this phase's mapper output should feed into
- `kettle-testkit` module (Phase 1): `ScalaOracle`, `TastyInspector`, `ConsumerFixtures` — the three-tier verification
  harness this phase's acceptance tests should reuse
- `kettle-model` module (Phase 1 scaffold, currently empty except purity guard): the natural home for the
  language-neutral intermediate model this phase introduces, per `.planning/research/ARCHITECTURE.md`'s module map
- `kettle-compiler-plugin`, `kettle-gradle-plugin` modules (Phase 1 scaffold, currently empty): where this phase's
  `IrGenerationExtension` hook and Gradle wiring land

### Established Patterns

- Six-module split with strict dependency direction (`kettle-model` has zero compiler deps, enforced by
  `checkModelPurity`)
- Version catalog (`gradle/libs.versions.toml`) for all dependency coordinates
- TDD discipline throughout: failing test committed before implementation, per task
- Golden/measured-fact testing: prefer empirically verifying real compiler behavior over trusting assumptions
  (established in Phase 2's ground-truth tests)

### Integration Points

- `IrGenerationExtension.generate(IrModuleFragment, ...)` is the single Kotlin compiler hook point (no FIR extension)
- Output path: IR Extractor (new, this phase) → Intermediate Model (new, this phase, in `kettle-model`) → Semantic
  Mapper (new, this phase, in `kettle-mapper`) → existing Phase 2 `TastyEmitter`
- Gradle plugin (`kettle-gradle-plugin`) wires the compiler plugin via `compilerPluginClasspath` coordinates only, never
  a direct project dependency on `kettle-compiler-plugin`

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond what's already captured in PROJECT.md, REQUIREMENTS.md (TYPE-01 through TYPE-05), and
the research documents — open to standard approaches for IR visitor structure and intermediate model shape.

</specifics>

<deferred>
## Deferred Ideas

- Data classes, sealed hierarchies, extension functions, enums, method-body translation — explicitly out of scope for
  this phase, covered by Phases 4-7
- Use-site variance / star-projections (`List<out T>` at call sites) — flagged as an open question in
  `.planning/research/FEATURES.md`; only declaration-site variance is in scope here

</deferred>
