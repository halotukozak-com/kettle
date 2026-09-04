# Phase 15: Complex Type-Parameter Bounds - Context

**Gathered:** 2026-09-03
**Status:** Ready for planning

<domain>
## Phase Boundary

A single, low-risk additive construct — BOUNDS-01 only (BOUNDS-02 is Phase 16). The milestone's warm-up
before the symbol-sharing pickler work in Phase 16.

**BOUNDS-01** — a Kotlin type parameter with multiple upper bounds (`fun <T> f() where T : Comparable<T>,
T : Serializable` / `class C<T>() where T : A, T : B`) is emitted as a Scala 3 intersection upper bound
(`T <: Comparable[T] & Serializable`), replacing the current `MULTIPLE_UPPER_BOUNDS` refusal in
`KotlinToScala3Mapper` / `UnsupportedFeature`.

Mechanism (from ROADMAP): an additive `ANDtype` pickler branch at the three type-parameter call sites; the
single-bound path stays byte-identical. Ground-truth first: dump a native Scala `def f[T <: A & B]` on both
legs (3.3.8, 3.8.4) and confirm scalac accepts `ANDtype` directly in `TYPEBOUNDStpt` hi-position before
implementing.

Out of scope: class-level and method-level f-bounds where the bound refers to the parameter's own symbol in
a way needing cross-scope symbol sharing (`class Sorter<T : Comparable<T>>` self-reference beyond what
already works) — that is BOUNDS-02 / GENINFER-02, Phase 16, and shares machinery with the pickler
symbol-sharing work. A plain `where T : Comparable<T>, T : Serializable` (where `Comparable<T>` refers to
`T` but only as an ordinary applied-type argument, which already works for single-bound f-bounds today) IS
in scope — the new work is purely the intersection (`&` / `ANDtype`), not new self-reference machinery.
Lower bounds / `in` variance bounds: not part of BOUNDS-01. Anything in Phases 16-18.
</domain>

<decisions>
## Implementation Decisions

### General
- **Measure before building**: dump native Scala `def f[T <: A & B]`'s real TASTY on BOTH legs first
  (`TYPEBOUNDStpt` with an `ANDtype` in hi-position) — the ground-truth plan carries NO requirement ID,
  mirroring 13-01 / 14-01.
- **Additive only**: the single-upper-bound path (the overwhelmingly common case) must stay byte-identical
  — proven by the existing golden-byte guards (`Scala3TreePicklerTest`, `*GroundTruthTest`),
  `TastyQueryReadBackTest`, `MirrorAcceptanceTest` staying green. The `ANDtype` branch is only taken when a
  type parameter has 2+ upper bounds.
- **Three call sites**: ROADMAP says the type-parameter bound is pickled at three places
  (class-level TYPEPARAM, method-level TYPEPARAM, and likely the `TYPEBOUNDStpt` writer itself) — the
  additive branch goes in whatever shared helper emits a type-param's bounds, or at all three sites if
  there's no shared helper. Research must identify the exact call sites.
- **Rung-3 evidence bar** for BOUNDS-01: real kotlinc → real Kettle plugin → real scalac → real JVM
  execution via `invokeObjectMethod`, dual-channel (`kettleWarnings.isEmpty()` +
  `runtimeBacking.skipped.isEmpty()`) under `-Werror`. A type argument satisfying only ONE of the two
  bounds must be rejected at scalac compile time (negative control).

### Refusal behaviour (unchanged / inherited)
- A multi-bound where ONE bound references an unrepresentable type must still be refused, inheriting the
  existing per-bound unrepresentable-type diagnostic (propagate `Scala3TypeMapping`'s reason, same pattern
  as Phase 12's typealias-bad-target).
- The `MULTIPLE_UPPER_BOUNDS` `UnsupportedFeature`/`UnsupportedConstruct` category is REMOVED (or narrowed to
  only the genuinely-still-refused sub-cases, if any remain after measurement) — its former callers now take
  the `ANDtype` path. Every test currently asserting the `MULTIPLE_UPPER_BOUNDS` refusal
  (`GenericSignatureAcceptanceTest`, `UnsupportedFeatureSkipAcceptanceTest`, `KettleTastyPipelineTest` per
  grep) must be updated to assert the new positive behaviour — a deliberate, reviewed test change, the same
  way Phase 12 flipped the `IorNel` typealias assertion.

### Verification policy (per STATE.md § "v1.1 Phases 14-17 — fast-leg-only execution")
- Ground-truth dump test classes run on BOTH legs (leg comparison is their purpose, cheap targeted runs).
- Full `./gradlew build` gates run FAST LEG (3.8.4) ONLY per this phase; the both-legs gate + both-legs
  showcases are batched into Phase 18. Requirement tick for BOUNDS-01 in the closing plan is provisional
  ("Validated (fast leg)") until Phase 18 confirms on 3.3.8.

### Structure
- Ground-truth plan (wave 1, no requirement ID) → implementation plan(s) for BOUNDS-01 → closing plan
  (only one carrying `requirements: [BOUNDS-01]`, runs the fast-leg gate + fast-leg showcase, ticks
  BOUNDS-01, updates FEATURE-PARITY.md).

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `KotlinToScala3Mapper.kt` — currently emits the `MULTIPLE_UPPER_BOUNDS` refusal; the entry point for the
  new intersection-bound path.
- `Scala3TypeMapping` — per-bound type mapping + unrepresentable-reason propagation (reuse for the
  bad-bound-type refusal).
- `Scala3TreePickler.kt` — the `TYPEBOUNDStpt` / TYPEPARAM writers; needs the additive `ANDtype` branch.
  **Correction (per 15-RESEARCH.md):** `ANDtype` (`TastyFormat` tag 165, binary `left_Type right_Type`) is
  a BRAND-NEW use site for Kettle — it is NOT currently emitted anywhere (mixin parents go through
  `identTpt`, not `ANDtype`). Plan a new writer + a left-nested fold for 3+ bounds
  (`ANDtype(ANDtype(A,B),C)`), not a reuse.
- `UnsupportedFeature.kt` — `MULTIPLE_UPPER_BOUNDS` category, to remove/narrow.
- Existing tests asserting the refusal: `GenericSignatureAcceptanceTest`,
  `UnsupportedFeatureSkipAcceptanceTest`, `KettleTastyPipelineTest` — to update.

### Established Patterns
- Ground-truth-first, closing-plan-only requirement ticks (every phase since 11).
- Dual-channel acceptance assertions + `-Werror` + both-legs (fast-leg-only for phases 14-17 per the
  STATE.md policy note).
- "Skip with warning, never abort" for the still-unrepresentable sub-cases.
- Flip-a-stale-refusal-assertion is a reviewed, deliberate test change (Phase 12 precedent).

### Integration Points
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/` — mapper refusal removal + intersection construction.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/` — `Scala3TreePickler` `ANDtype` bound branch.
- `kettle-model` — if the Scala3 tree model needs an intersection-bound node (check whether
  `Scala3TypeRef`/bound already models `&` / `ANDtype`).

</code_context>

<specifics>
## Specific Ideas

No UI/UX ideas — pure compiler-fidelity work, success criteria fully specified in ROADMAP.md. The one
concrete reference shape: native Scala `def f[T <: A & B]` → `TYPEBOUNDStpt` hi = `ANDtype(A, B)`.

</specifics>

<deferred>
## Deferred Ideas

- BOUNDS-02 (class-level + method-level f-bounds needing cross-scope symbol sharing) — Phase 16, shares
  machinery with GENINFER-02.
- Lower bounds, variance bounds — not part of BOUNDS-01, no current requirement.

</deferred>
