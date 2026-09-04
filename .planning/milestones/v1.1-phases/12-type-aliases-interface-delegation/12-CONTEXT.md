# Phase 12: Type Aliases & Interface Delegation - Context

**Gathered:** 2026-08-31
**Status:** Ready for planning

<domain>
## Phase Boundary

Two independent, low-risk additive constructs — the milestone's confidence-builder phase (research "Phase 2:
cheap additive constructs"). Both barely touch the risky pickler surface.

1. **`typealias`** (TYPEALIAS-01, TYPEALIAS-02) — a Kotlin monomorphic `typealias` and a `typealias` to a
   function type are emitted as a Scala 3 top-level `type` alias, resolving transparently in signatures a
   Scala consumer calls. `Mirror` derivation and pattern matching must work *through* the alias.
2. **Interface delegation** (DELEG-01) — a Kotlin `class Store : Repo by backing` exposes `Repo`'s full
   surface to a Scala consumer, every delegated member executing correctly. Research strongly suspects this
   is **zero production code** — kotlinc's `DELEGATED_MEMBER` forwarders already pass
   `IrModuleExtractor.isEligibleMember()` as ordinary methods with real bodies — so this may reduce to a
   javap probe + an acceptance test.

Out of scope: generic `typealias` (`typealias Name<T> = ...`, needs type-lambda `LAMBDAtpt` TASTY) — v2
UNLESS the phase has clear slack after the two table-stakes items land; `inner class` (Phase 13); anything
in Phases 14-18.
</domain>

<decisions>
## Implementation Decisions

### `typealias`
- **Emission shape:** additive top-level Scala 3 `type` alias. Reuse the existing `Scala3TypeAlias` model
  node and `Scala3TreePickler.typeAlias()` — the extractor currently *drops* `IrTypeAlias` (see
  `IrModuleExtractor.kt`'s `else -> Unit // IrTypeAlias ... out of Phase 3 scope`); un-drop it and wire
  `IrTypeAlias.expandedType` / `.typeParameters`.
- **Transparency:** the alias is transparent naming sugar. kotlinc pre-expands every use site in IR, so
  downstream type-mapping and signatures are unaffected — a Scala consumer can name the alias OR the
  underlying type interchangeably. "Transparent-in-signatures" as a *hard* requirement beyond what a plain
  `TYPEDEF` gives is an anti-feature — do not build machinery for it.
- **Ground-truth first:** dump the transparent `TYPEDEF` shape on both legs (3.3.8 + 3.8.4) before
  implementing, and specifically confirm `Mirror` derivation + pattern matching still work when a consumer
  refers to a Kettle-emitted case class *through* the alias.
- **Still refuse** (located diagnostic, never abort — the established `UnsupportedFeature` pattern):
  - alias cycles (`typealias A = B; typealias B = A`) — hard refuse
  - alias whose target is unrepresentable — route the target through the existing
    `Scala3TypeMapping.unrepresentableReason` / `unrepresentableReason` path and propagate that reason
  - alias with declaration-site variance, if scalac rejects it (measure first)
  - alias to a nested / `inner` reference

### Interface delegation
- **Measure before building:** javap the synthesized `DELEGATED_MEMBER` forwarders — their
  name / descriptor / `ACC_SYNTHETIC` / `ACC_BRIDGE` flags and IR `origin` — before deciding any extractor
  filter policy. If they already flow through as ordinary eligible members (expected), DELEG-01 is a probe +
  acceptance test with no production change; if the PUBLIC-only / `isFakeOverride` filter drops them, a
  small targeted mapper/extractor tweak.
- **Acceptance bar:** a Scala consumer calls *every* member of the delegated interface (methods AND
  properties — `val`/`var`) on a `class Store : Repo by backing` instance; each forwards to the backing
  instance and returns the asserted concrete value; `Store` is usable where a `Repo` is expected.
- Check whether `DELEGATED_MEMBER` forwarders from a *generic* supertype map with resolved type arguments
  or raw — if raw and broken, a small mapper fix; if it needs real work, refuse the generic-supertype case
  and ship the monomorphic one.
- **Still refuse:** diamond delegation with conflicting forwarders; delegate whose type is unrepresentable;
  `by` to a generic interface with variance conflicts.

### Claude's Discretion
- Plan decomposition (likely: one ground-truth/probe plan carrying no requirement IDs, one implementation
  plan, one closing plan that ticks TYPEALIAS-01/02 + DELEG-01 — OR fewer if delegation is genuinely
  zero-code). Follow the phase's own closing-plan-only requirement-tick discipline.
- Whether to attempt generic `typealias` as a stretch — only if both table-stakes items are green on both
  legs with real slack remaining; otherwise firmly defer to v2 and note it.
</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `Scala3TypeAlias` model node + `Scala3TreePickler.typeAlias()` + `Scala3ObjectDef.typeAliases` — already
  exist (used for enum `MirroredMonoType` scaffolding); need package-level + type-param extension wiring only.
- `IrModuleExtractor.kt` — the `IrTypeAlias` drop site (`else -> Unit` branch); `isEligibleMember()`,
  `isFakeOverride` / PUBLIC-only filtering (the delegation risk point).
- `Scala3TypeMapping.unrepresentableReason` — the refusal-reason propagation path for unrepresentable alias
  targets.
- `UnsupportedFeature` / `UnsupportedConstruct` registry — located skip-with-warning diagnostics.
- `kettle-tasty-emitter/src/test/.../ArrowShapeGroundTruthTest.kt` + `support/{TastyDump,AstDecoder}.kt` —
  the copyable ground-truth measurement idiom (`ScalaOracle.compile` → `TastyDump.parse` → `AstDecoder`).
- `kettle-testkit` `ScalaOracle` — rung-3 harness; `MirrorAcceptanceTest`, `NestedClassShapeAcceptanceTest`,
  `TastyQueryReadBackTest` — the regression tripwires.

### Established Patterns
- "Measured, not assumed" — ground-truth the `TYPEDEF` and `DELEGATED_MEMBER` shapes against real
  scalac/kotlinc output before implementing.
- "Skip with warning, never abort."
- Rung-3 evidence bar: real kotlinc → real plugin → real scalac → real JVM execution
  (`invokeObjectMethod` asserting a concrete value) on BOTH matrix legs, plus
  `out.attribution.runtimeBacking.skipped.isEmpty()` and `out.kettleWarnings.isEmpty()` (the dual-channel
  assertion pair Phase 11 established across all acceptance tests).
- Concurrent-Gradle-build hazard → sequential plan execution within the phase.
- Closing-plan-only requirement-ID ticks (a tracked past bug — see project memory; also: after
  `gsd-tools phase complete`, diff ROADMAP.md for over-matched checkboxes).

### Integration Points
- `.planning/REQUIREMENTS.md` traceability (Phase 12 rows) — closing plan only.
- `.planning/FEATURE-PARITY.md` — the `typealias` and interface-delegation rows; update its dated footer at
  phase close.
- `examples/feature-showcase` — VALID-01 (Phase 18) extends it with these constructs; this phase does not
  have to touch it, but leaving a small usable fixture helps.
- Both showcases rebuilt (not typechecked) on both consumer legs at phase close.
</code_context>

<specifics>
## Specific Ideas

- Research: `.planning/research/SUMMARY.md` §"Phase 2", `STACK.md` (`typealias` = "reuses existing
  `Scala3TypeAlias` / `typeAlias()`"; delegation = "`DELEGATED_MEMBER` forwarders are ordinary
  `IrSimpleFunction`s that already pass `isEligibleMember()`"), `PITFALLS.md` §6 (`typealias`
  identity-through-alias / cycles / unrepresentable targets), §"Phase 2" research flags.
- `ARCHITECTURE.md`: "`typealias` is additive (model's `Scala3TypeAlias` and pickler's `typeAlias()` already
  exist, just need package-level + type-param extension; Fir2Ir expands aliases so downstream type mapping is
  unaffected). Interface delegation is probably zero production code — delegated members already pass
  `IrModuleExtractor.isEligibleMember()` as ordinary methods with real bodies; needs a probe test to confirm."
</specifics>

<deferred>
## Deferred Ideas

- Generic `typealias` (`typealias Name<T> = Other<T, String>`) — needs type-lambda `LAMBDAtpt` TASTY; v2
  unless this phase has real slack.
- Diamond interface delegation with conflicting forwarders; `by` to a generic interface with variance
  conflicts — v2.
- Alias cycles / unrepresentable targets — refused with a diagnostic, not supported.
</deferred>
