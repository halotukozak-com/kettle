# Phase 13: Inner Classes - Context

**Gathered:** 2026-09-02
**Status:** Ready for planning

<domain>
## Phase Boundary

INNER-01: a single-level Kotlin `inner class` is constructible from Scala with a correctly-wired
outer-instance reference, and executes correctly — **OR**, if measurement shows the cheap option is not
cheap, the construct is safely refused with a located diagnostic (closing today's *silent* runtime trap: an
`inner class` is currently extracted as if it were static, dropping the outer receiver entirely — a
consumer that constructs one gets a real, silent wrong-arity/`NoSuchMethodError`, not a diagnosed refusal).
Both outcomes are milestone-acceptable; this is a measure-then-decide phase, not a committed-feature phase.

The existing nested-class (non-`inner`) companion-member routing (`Either.Left`/`Ior.Both` shape,
`NESTED_CLASS_TYPEDEF_TAGS`) must not regress.

Out of scope: full path-dependent `inner class` (`val i = new o.Inner(...)`, needs `TASTY.SELECTtpt` —
"never written, only partially measured" per 08-03); multi-level nested `inner`; `inner` in a companion/
`object`; anything in Phases 14-18.
</domain>

<decisions>
## Implementation Decisions

### Two-option design, decide from measurement
- **Option A — genuine path-dependent inner class** (`outer.Inner`, Scala's own inner-class model). Needs
  `SELECTtpt` (`SELECTtpt NameRef qual_Term`) — a shape Kettle's pickler has never written. Highest fidelity,
  highest cost/risk.
- **Option B — outer as an explicit leading constructor parameter** (`new Outer.Inner(outerInstance, args...)`
  — same pattern FUTURE-07 used for an extension receiver). Reuses the existing companion-hosted class
  machinery (08-07's model) and all existing runtime backing. Loses `outer.Inner` path-typing sugar for the
  Scala caller; an honest, documented partial, same spirit as FUTURE-07's own residual.
- **Target: Option B**, per the milestone's locked scoping decision — unless the measurement task shows
  Option B is itself costly (unlikely; STACK.md rates it "moderate: extract `isInner` + outer param, one
  mapper branch"), in which case **degrade to safe refusal** (one `isInner` bool + one `refuse()` with a
  located diagnostic) and defer all support to v2. Do not attempt Option A this phase.

### Measure first
- New `InnerClassGroundTruthTest`: javap a Kotlin `inner class`, record the `$outer` field name, the
  constructor's leading-arg type/position, how a same-package Kotlin caller constructs one; compare against
  real scalac's own `class Outer { class Inner }` pickled shape (ground-truth dump, both legs). This decides
  Option B's exact constructor/field shape before any mapper/pickler code is written.
- `IrClass.isInner: Boolean` exists on Kotlin 2.4.0 IR (verified) — currently read nowhere in the extractor.
  An inner class's `IrConstructor` carries an implicit leading `IrParameterKind.DispatchReceiver` (the
  `$outer`) plus a synthetic `$outer` `IrField`; a generic outer's type params are captured too (out of
  scope for this phase — refuse an `inner class` of a generic outer, or of a generic outer with captured
  type params, if the measurement shows it's non-trivial).

### The regression guard (mandatory, not optional)
- The `inner` code path must branch **before** `KotlinToScala3Mapper`'s existing nested-class
  companion-member routing (~line 197, `Scala3ObjectDef.nestedClasses` — the `Either.Left`/`Ior.Both`
  mechanism). It must never change the non-`inner` `NESTED_CLASS_TYPEDEF_TAGS` triple
  (`TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$)`).
- Closing task (mandatory): re-run `NestedClassShapeAcceptanceTest`, `ArrowEitherAcceptanceTest`,
  `ArrowIorAcceptanceTest`, `NestedSubtypeAcceptanceTest` **unchanged** on both matrix legs.

### Acceptance bar (if Option B ships)
A Scala consumer does `val o = new Outer(...); val i = o.Inner(...)` (or the constructor-param equivalent
per the measured shape) and calls a method reading BOTH outer and inner state; `invokeObjectMethod` asserts
a value that could only come from the correct outer instance — not a `NullPointerException`, not a stale
outer. Both matrix legs. Dual-channel assertion (`kettleWarnings.isEmpty()` +
`runtimeBacking.skipped.isEmpty()`), per the pattern established in Phase 11/12.

### If safe-refusal ships instead
A Scala consumer cannot resolve the inner class; a located, categorized `INNER_CLASS`-style diagnostic
fires (never a silent construct); sibling declarations in the same file are unaffected; the previous silent
runtime trap (wrong-arity construction) is gone — refusal at compile/emit time replaces a runtime crash.

### Claude's Discretion
- Plan decomposition — likely: measurement/ground-truth plan (no requirement ID) → implementation-or-refusal
  plan (no requirement ID, decided by the measurement) → closing plan (INNER-01, full gate + regression
  guard). Follow the established closing-plan-only bookkeeping discipline.
- Exact wording/category of the refusal diagnostic if Option B is not taken.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `KotlinToScala3Mapper.kt` line ~197 `mapTopLevelClass` `KDeclKind.CLASS, KDeclKind.INTERFACE` branch — the
  nested-class-as-companion-member routing to branch BEFORE.
- FUTURE-07's extension-receiver-as-leading-param pattern — the closest existing precedent for Option B's
  "outer as leading ctor param" shape.
- `NestedClassShapeAcceptanceTest`'s `NESTED_CLASS_TYPEDEF_TAGS` — the regression tripwire.
- `ArrowShapeGroundTruthTest` idiom (`ScalaOracle.compile → TastyDump.parse → AstDecoder.decode`) — reuse for
  `InnerClassGroundTruthTest`.

### Established Patterns
- "Measured, not assumed" — javap + real-scalac ground-truth before any production change.
- "Skip with warning, never abort" — the `UnsupportedFeature`/`UnsupportedConstruct` registry; a located
  diagnostic beats a silent trap every time (this phase's entire motivation).
- Rung-3 evidence, both legs, dual-channel assertion.
- Concurrent-Gradle-build hazard → sequential plan execution.
- Closing-plan-only requirement-ID ticks (a tracked past bug).

### Integration Points
- `IrModuleExtractor.kt` — where `isInner` needs to be read (currently absent).
- `KotlinToScala3Mapper.kt` `mapTopLevelClass` — where the `inner` branch must be inserted, before the
  existing nested-class routing.
- `.planning/FEATURE-PARITY.md` — update at phase close either way (shipped Option B, or documented refusal).
- Both showcases rebuilt (not typechecked) on both consumer legs at phase close.
</code_context>

<specifics>
## Specific Ideas

- Research: `.planning/research/STACK.md` §6 "`inner class` + outer reference" (the fullest technical
  writeup — IR accessors, JVM shape, Option A/B tradeoff, harness spec); `.planning/research/PITFALLS.md`
  Pitfall 5 (the `$outer` NPE trap + the `Either.Left` regression risk in detail); `.planning/research/
  SUMMARY.md` (milestone-level phase ordering, "target Option B, fall back to safe refusal").
</specifics>

<deferred>
## Deferred Ideas

- Full path-dependent `inner class` (Option A, `SELECTtpt`) — v2, only if this phase's measurement makes it
  look cheap (unlikely per research).
- `inner class` of a generic outer with captured outer type params — refuse if non-trivial.
- Multi-level nested `inner`, `inner` in a companion/`object` — v2, explicitly out of REQUIREMENTS.md scope.
</deferred>
