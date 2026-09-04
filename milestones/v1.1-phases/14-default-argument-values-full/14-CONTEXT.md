# Phase 14: Default Argument Values (Full) - Context

**Gathered:** 2026-09-03
**Status:** Ready for planning

<domain>
## Phase Boundary

Completes FIDELITY-01 (started ad-hoc post-v1.0, formalized in Phase 11 for the TRAILING-run case only).
Three independent extensions to Kotlin default-argument support, all self-contained in `kettle-mapper` +
`CaseClassSynthesis` + runtime backing — this phase does NOT touch `Scala3TreePickler` or
`Scala3TypeMapping` (per `.planning/ROADMAP.md`'s own phase description), so it must land before any
TYPEPARAM-pickler churn (Phase 16).

1. **DEFARG-01 — `copy()` partial application.** A Kettle-emitted data class's `copy()` must be callable with
   a partial argument list (`p.copy(x = 10)`); omitted fields keep their CURRENT value (not the class's
   default). This is Scala's own named/default-argument mechanism operating on the synthesized `copy` method
   — the question is whether Kettle's emitted `copy` signature actually carries the right default-getter
   wiring for scalac to permit partial calls at all.
2. **DEFARG-02 — non-trailing function defaults.** A single defaulted parameter NOT in trailing position
   (`fun f(a, b = 1, c)`) must be omittable from Scala, both positionally-with-trailing-fill and via named
   argument. Currently only a strict TRAILING run of defaulted parameters gets a real Scala overload
   (FIDELITY-01a, Phase 11). Scope is explicitly narrowed to "single-parameter drop + trailing run" — NOT
   arbitrary-subset omission (that needs a real default-getter/expression translator, explicitly deferred
   v2+ since Phase 7).
3. **DEFARG-03 — constructor / secondary-constructor defaults.** A Kotlin primary or secondary constructor
   with default parameters must be callable from Scala omitting the defaulted parameters (`new Foo(1)`).

Out of scope (v2+, unchanged from `REQUIREMENTS.md`): abstract/interface-member defaults; arbitrary-subset
omission via true Scala default-getters. Out of scope for this phase entirely: anything in Phases 15-18
(type bounds, generic-constructor inference, value classes, milestone validation).
</domain>

<decisions>
## Implementation Decisions

### General approach (all three sub-requirements)
- **Measure before building**, per this project's founding discipline: for each sub-case, dump the REAL
  scalac-native shape (a hand-written Scala class/method with the equivalent default-argument shape) and
  compare against what Kettle currently emits, before writing any mapper/runtime-backing change. Reuse the
  Phase 11 FIDELITY-01a mechanism (real, executable Scala overloads forwarding to the unchanged
  plain-defaulted method) as the load-bearing precedent — extend its trigger condition, don't replace its
  strategy, unless measurement shows the trailing-run mechanism cannot cover a target case.
- **"Skip with warning, never abort"** applies to every genuinely unrepresentable sub-case (e.g. an
  erased-signature collision between two overloads DEFARG-02's own success criteria calls out) — a located
  `UnsupportedFeature`/`UnsupportedConstruct` diagnostic, module still compiles.
- **Rung-3 evidence bar** for all three: real kotlinc → real Kettle plugin → real scalac → real JVM
  execution asserting a concrete value via `invokeObjectMethod`, both matrix legs (3.3.8, 3.8.4), dual-channel
  (`kettleWarnings.isEmpty()` + `runtimeBacking.skipped.isEmpty()`) under `-Werror` — the project's standing
  discipline, reconfirmed every phase since 11.

### DEFARG-01 (`copy()` partial application)
- **Claude's discretion** on the exact mechanism, informed by ground truth: whether Kettle's current
  `copy()` emission already carries correct Scala default-getter wiring (`copy$default$N`) for every
  constructor parameter, or needs a synthesis fix in `CaseClassSynthesis`. Measure first.
- Omitted fields take the field's CURRENT (`this`) value, not the class's original default — this is
  standard Scala `copy()` semantics once default-getters are wired correctly; do not build custom dispatch
  logic to simulate it if scalac's own mechanism already provides it.

### DEFARG-02 (non-trailing function defaults)
- **Scope is exactly**: single-parameter drop (any one non-trailing defaulted parameter omittable alone,
  by name) PLUS the existing trailing-run mechanism (already shipped, FIDELITY-01a) — not arbitrary
  combinations of multiple non-trailing omissions in one call.
- **Erased-signature collision guard is mandatory**: if generating an overload for the single-parameter-drop
  case would produce a JVM signature colliding with another overload (erasure collision), refuse that
  specific overload with a located diagnostic rather than emit broken/ambiguous bytecode — never abort the
  module.
- Full-arity calls (all parameters supplied) must keep working unchanged — a pure additive change.

### DEFARG-03 (constructor / secondary-constructor defaults)
- Same overload-synthesis strategy as DEFARG-02, applied to constructors: omitting a defaulted constructor
  parameter must route to a real, executable Scala constructor overload holding the Kotlin default value —
  not a `DefaultConstructorMarker`/int-bitmask (the JVM-level mechanism `javac`/Kotlin itself uses
  internally, and which the phase's own success criteria explicitly forbid appearing in emitted TASTY).
  Secondary constructors get the same treatment as the primary.

### Ground truth plan
- Per the phase's own 4th success criterion, one plan in this phase is ground-truth/measurement-only and
  carries NO requirement ID (mirrors the 13-01/12-01 pattern) — confirm what Kettle emits TODAY for each of
  the three sub-cases (copy() signature, non-trailing default handling, constructor default handling) before
  any implementation plan.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `CaseClassSynthesis` (kettle-mapper) — already synthesizes `copy()` for data classes; the file to inspect
  first for DEFARG-01.
- The Phase 11 FIDELITY-01a trailing-run default-overload mechanism (mapper + runtime-backing) — the direct
  precedent/starting point for DEFARG-02's single-parameter-drop extension and DEFARG-03's constructor case.
- `UnsupportedFeature`/`UnsupportedConstruct` registry (kettle-model) — reuse for the erased-signature
  collision guard and any other refused sub-case; add a category only if none of the existing ones fit.

### Established Patterns
- Extractor-can't-refuse / mapper-refuses-with-located-diagnostic (Phase 12 typealias, Phase 13 inner class
  precedent) — apply if any DEFARG sub-case needs a refusal channel the extractor itself lacks.
- Dual-channel acceptance-test assertion pair + `-Werror`, both legs — every phase since 11.
- Closing-plan-only requirement-ID ticks — only this phase's designated closing plan may tick
  DEFARG-01/02/03 in `REQUIREMENTS.md`; measurement/ground-truth plans carry `requirements: []`.

### Integration Points
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/` — `CaseClassSynthesis`, `KotlinToScala3Mapper` (default
  overload synthesis).
- Runtime backing (`kettle-gradle-plugin`'s `RuntimeBackingPass` / `RuntimeBackingSpec`) — every synthesized
  overload needs real, non-skipped runtime backing (the `PlainAccessorRuntimeBacking` family is the closest
  existing precedent for a synthesized-method backing).

</code_context>

<specifics>
## Specific Ideas

No specific UI/UX ideas — this phase is pure compiler-fidelity work with success criteria fully specified in
`.planning/ROADMAP.md` and `.planning/REQUIREMENTS.md`. No open grey areas beyond the implementation-mechanism
questions already resolved above via "measure first, reuse the Phase 11 precedent."

</specifics>

<deferred>
## Deferred Ideas

None beyond what `.planning/REQUIREMENTS.md`'s own "Deferred (v2+)" note for this section already states:
abstract/interface-member defaults; arbitrary-subset omission via true Scala default-getters (needs an
expression translator Phase 7 deliberately avoided).

</deferred>
