# Phase 17: Value Classes & Unsigned Primitives - Context

**Gathered:** 2026-09-03
**Status:** Ready for planning

<domain>
## Phase Boundary

Table-stakes pass-through for `@JvmInline value class` and Kotlin unsigned primitives — the largest surface
of the milestone, deliberately last of the feature phases, positioned so a "refuse more sub-cases" outcome
is still a milestone success (`.planning/ROADMAP.md`).

### VALCLASS-01 — single-field `@JvmInline value class` over a primitive or `String`

Currently **safely refused** (since 2026-08-29 — a value-class-typed function used to typecheck fine and
THROW at runtime; now a located `UnsupportedConstruct.VALUE_CLASS` diagnostic). This phase makes the
table-stakes case actually work: a Scala consumer passes a value into a Kotlin function taking a value-class
parameter, and receives the value-class return of another Kotlin function, `invokeObjectMethod` asserting
the concrete round-trip value on both legs. Mechanism (from ROADMAP): erase-to-underlying plus forwarding to
the real mangled method name (`-impl` suffixes, `constructor-impl` / `box-impl` / `unbox-impl`) read from
the compiled `.class`.

### VALCLASS-02 — Kotlin unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`)

Measured (2026-08-29): `kotlin.UInt` etc. ARE `@JvmInline value class`es. So VALCLASS-02 is largely a
direct consequence of VALCLASS-01's mechanism applied to the four stdlib unsigned types — a Scala consumer
calls a Kotlin function taking and returning `UInt`/etc. and gets the concrete value, both legs. Unsigned
*arithmetic semantics* are explicitly OUT (deferred v2).

### Ground truth first (no requirement ID)

`ValueClassGroundTruthTest` must record: the full `constructor-impl` / `box-impl` / `unbox-impl` method set;
the box-vs-erase position matrix (when does kotlinc box the value class vs pass the underlying — parameter,
return, generic position, nullable position, `Any` position); the same for `kotlin.UInt`; and the
opaque-type-vs-`AnyVal` target shape measured on both legs (a native Scala `opaque type` dumped first as the
comparison reference).

Out of scope (stay refused with a located diagnostic — success criterion 4): value class at a
generic / nullable / `Any` position; non-primitive underlying type; nested value class; value class
implementing an interface; `kotlin.Result`; unsigned arithmetic semantics. Anything in Phase 18.
</domain>

<decisions>
## Implementation Decisions

### General
- **Measure before building** — the box-vs-erase matrix is the load-bearing fact; a wrong call here means
  wrong descriptors and `runtimeBacking.skipped` (the exact failure mode Phase 15's Problem B showed).
  Ground-truth plan carries NO requirement ID (11-01/12-01/13-01/14-01/15-01 precedent).
- **Erase-to-underlying at the boundary, forward to the real mangled name.** The Scala consumer sees the
  underlying type (`Int`, `String`) directly; Kettle's runtime backing forwards to kotlinc's real
  `foo-<hash>impl(...)` static method. This is the same "read the real mangled name from the compiled
  `.class`, patch a forwarder" strategy `RuntimeBackingPass` already uses for operator aliases / default
  forwarders.
- **Only the table-stakes positions.** Parameter and return position, underlying = primitive or `String`,
  single field. Every other position/shape → located `VALUE_CLASS` (or a more specific) diagnostic.
- **Rung-3 evidence bar**: real kotlinc → real Kettle plugin → real scalac → real JVM `invokeObjectMethod`,
  dual-channel (`kettleWarnings.isEmpty()` + `runtimeBacking.skipped.isEmpty()`) under `-Werror`.

### Target shape (opaque type vs AnyVal) — decide from ground truth
- A Scala 3 `opaque type` is the natural analog but is module-scoped and needs the alias to live somewhere
  resolvable (like TYPEALIAS-01's `$package` route). `AnyVal` (a value class) is the other option. Measure
  what real scalac produces for a native `opaque type Meters = Double` and what a consumer can actually do
  with a Kettle-emitted version, then pick. If BOTH are materially harder than just erasing to the
  underlying at every boundary (so the value class name never appears in emitted TASTY at all — the
  consumer just sees `Int`), the erase-everywhere approach may be the honest table-stakes answer, with the
  value-class name documented as not surfaced. The ground-truth plan resolves this.

### Interaction with the shared files
- This phase "touches both shared files" (`Scala3TreePickler` and `Scala3TypeMapping`, per ROADMAP) — the
  first feature phase since Phase 11 to touch `Scala3TypeMapping`. Phase 16 (GENINFER-02) also touches the
  pickler and lands FIRST. The closing plan's regression guard must confirm Phase 16's generic-constructor
  inference + Phase 15's `ANDtype` bounds are both unmoved.

### Verification policy (per STATE.md § "v1.1 Phases 14-17 — fast-leg-only execution")
- Ground-truth test classes run BOTH legs (the box-vs-erase matrix + opaque-type shape are leg-compared).
- Full `./gradlew build` gates + showcase rebuilds FAST LEG (3.8.4) ONLY. VALCLASS-01/02 ticks in the
  closing plan are provisional ("Validated (fast leg)") until Phase 18.

### Structure
Ground-truth plan (no req ID — the method-set + box-vs-erase matrix + opaque-vs-AnyVal decision) →
VALCLASS-01 implementation → VALCLASS-02 implementation (may be small if it rides VALCLASS-01) → closing
plan (only one with `requirements: [VALCLASS-01, VALCLASS-02]`; fast-leg gate + showcases; ticks both;
updates FEATURE-PARITY.md rows 3/4 + the `@JvmInline`/unsigned Extended Fidelity rows + dated footer).

**A "refuse more, ship less" outcome is an acceptable milestone success** (ROADMAP says so explicitly) —
if the ground truth shows the table-stakes case is materially harder than expected, scoping VALCLASS-01/02
down to a documented subset (or even to "still refused, but now with a better diagnostic and a measured
plan for v2") is a legitimate close, mirroring the BOUNDS-01 (Phase 15) and INNER-01/DEFARG-03 precedents.
The planner should build this fork into the structure.
</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `UnsupportedConstruct.VALUE_CLASS` (kettle-model) — the current refusal category; narrow it to the
  still-refused sub-cases.
- `Scala3TypeMapping.kt` (kettle-mapper) — where the value-class type is currently mapped/refused; the
  erase-to-underlying decision lives here.
- `RuntimeBackingPass` / `RuntimeBackingSpec` / the `-impl`-mangled-name-reading machinery in
  `kettle-tasty-emitter` — operator aliases and default forwarders already read real mangled names from the
  compiled `.class` and patch forwarders; the value-class forwarder is the same pattern.
- `ValueClassAcceptanceTest` (kettle-compiler-plugin) — the current "safely refused, not silently broken"
  proof; extend it for the now-working table-stakes cases.
- TYPEALIAS-01's `$package`-module route (Phase 12) — the precedent if an `opaque type` needs a home.
- `JvmDescriptors` / `JvmErasure` — descriptor computation (note Phase 15's Problem B: `JvmErasure` erases
  type-params to `Object`; a value class erases to its underlying — make sure the value-class path computes
  the right descriptor).

### Established Patterns
- Ground-truth-first, closing-plan-only requirement ticks.
- "Skip with warning, never abort" for the deep-cut sub-cases.
- Dual-channel acceptance assertions + `-Werror` (fast-leg-only for 14-17).
- Read the real mangled name from the compiled `.class`, don't guess it.

### Integration Points
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` + `KotlinToScala3Mapper.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/` — pickler (if a type/alias node is needed) +
  runtime-backing (the forwarder)
- `kettle-model` — `KotlinDecls.kt` (is `isValue` / `@JvmInline` already extracted?), `UnsupportedFeature.kt`

</code_context>

<specifics>
## Specific Ideas

- The round-trip fixture: `@JvmInline value class Meters(val v: Double)` + `fun stretch(m: Meters): Meters`
  + `fun raw(m: Meters): Double` — a Scala consumer calls `stretch` then `raw` and asserts a concrete
  `Double`.
- `fun addU(a: UInt, b: UInt): UInt` — a Scala consumer calls it and asserts the concrete unsigned value.
- Native Scala `opaque type Meters = Double` as the comparison-reference dump.

</specifics>

<deferred>
## Deferred Ideas

Per `.planning/REQUIREMENTS.md` § FUTURE-05/06 "Deferred (v2+)": value class at a generic / nullable / `Any`
position; non-primitive underlying type; nested value class; value class implementing an interface;
`kotlin.Result`; unsigned arithmetic semantics.

</deferred>
