# Phase 59: Bounds & Intersection-Type Erasure Fix - Context

**Gathered:** 2026-09-28
**Status:** Ready for planning

<domain>
## Phase Boundary

Fix the shared `JvmErasure`/`JvmDescriptors` "first bound only" erasure divergence for multi-interface-bound
and F-bounded method type parameters, matching real kotlinc-compiled forwarder targets — not dotc's own
`erasedGlb`. Closes `BOUNDS-01` in full and `BOUNDS-02`'s method-level half (class-level F-bounds are Phase
60's own `[E046]` pickler problem, explicitly out of scope here). Method-level only; no class-level pickler
work in this phase.

</domain>

<decisions>
## Implementation Decisions

This is a compiler-internals correctness phase with fully specified, measurable success criteria already in
ROADMAP.md and an exact ground-truth spec already committed as evidence — there is no founder-level product
ambiguity to discuss (matching this project's own precedent for spike/engineering-shaped phases: Phase 46,
56, 57, 58 all skipped interactive discussion for the same reason). The decisions below are findings from
this session's own investigation, carried into this phase's context so the researcher/planner do not have to
re-derive them.

### Groundwork already done — build on this, do not redo it
- **Commit `8ff33b52`** (made directly in this session, ahead of this phase, not via any plan) already fixed
  the exact divergence risk 57-02's own evidence flagged as unmeasured: `KotlinToScala3Mapper.KTypeParam.map`
  now sorts a type parameter's `remainingBounds` stably by `KTypeRef.isInterface` (a new field, populated from
  real `IrClass.kind` at extraction time in `IrModuleExtractor.kt`) before picking `mapped.firstOrNull()` as
  `Scala3TypeParam.upperBound`. A class bound now always sorts first, matching kotlinc's real erasure rule,
  regardless of `where`-clause declaration order; interface-only bound lists are unaffected (stable sort).
- Both `JvmErasure.kt` (`kettle-mapper`) and `JvmDescriptors.kt` (`kettle-tasty-emitter`) derive their
  `typeParamBounds` map entries from `Scala3TypeParam.upperBound` at their call sites (see
  `RuntimeBackingSpec.kt`'s `def.typeParams.associate { it.name to it.upperBound }` and
  `VarargOverloadDisambiguation.kt`'s identical construction) — neither file re-derives bound ordering itself.
  This means the class-first fix already flows through to BOTH erasure computations without touching either
  file directly.
- **Researcher must verify, before assuming more work is needed**: whether ROADMAP SC3 ("Both `JvmErasure.kt`
  and `JvmDescriptors.kt` are updated together in the same change") is satisfied by this upstream fix plus
  regression tests proving both files now produce kotlinc-matching descriptors for the ground-truth shapes —
  or whether it genuinely requires a direct code change inside those two files. Do not assume either answer;
  measure it against the committed evidence (see Canonical References below) the same way 57-02 did.

### What still needs real engineering work (not yet done)
- **The F-bounded MULTI-bound method-level refusal.** `KotlinToScala3Mapper.KTypeParam.map` (~L1586-1598)
  still hard-refuses (`UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER`) any method type parameter with
  2+ upper bounds where one transitively self-references (e.g. `fun <T> f(x: T) where T : Comparable<T>, T :
  Serializable`), pinned by `FBoundedMethodTypeParamNarrowingTest`. Whether real kotlin-stdlib code ever hits
  this MULTI-bound shape (vs. the single-bound `Comparable<T>` shape `.sorted()`/`maxOf`/`minOf` actually use)
  needs checking — do not assume it does or doesn't without looking.
- **The single-bound F-bounded case** (`fun <T : Comparable<T>> ...`, the actual shape `.sorted()`/`maxOf`/
  `minOf` use) already has a KDoc comment in `KotlinToScala3Mapper.kt` (~L1560-1571) claiming it is
  "SUPPORTED" as of an earlier fix (root-caused in `15-02-SUMMARY.md`, tracked as finding A7 in
  `unsupported-construct-triage.md`). ROADMAP SC2 requires this proven against REAL kotlin-stdlib bytecode
  (not just a synthetic single-bound fixture) — treat this as a verification/acceptance-test gap first, a
  code-fix gap only if the verification actually fails.
- **All-interface multi-bound, non-self-referential** (`where T : A, T : B`, ROADMAP SC1's exact shape) is not
  currently refused by any guard — it already produces a Scala 3 intersection type (`T <: A & B`) via the
  existing `additionalUpperBounds` mechanism (pre-existing, tested: `KotlinToScala3MapperTest`'s "two non-Any
  upper bounds" test). What is NOT yet proven is REAL JVM EXECUTION through this path (SC1 explicitly says
  "not just a typecheck") — likely another verification gap, not a code gap, but confirm rather than assume.

### Explicit non-goal
- Do not touch `remainingBounds.size > 1 && ownerIsClass` (the class-level applied-bound refuse) — that is
  Phase 60's `[E046]` territory, not this phase's.
- Do not attempt to make dotc's own `erasedGlb` order-dependent (PITFALLS.md Pitfall 5's own explicit warning:
  a fix must target kotlinc's real bytecode, not re-derive Scala's algorithm).

### Claude's Discretion
- Exact new fixture/test shapes beyond what the ground-truth evidence already specifies.
- Whether `JvmErasure.kt`/`JvmDescriptors.kt` need a direct source change or only new regression tests, per
  the "verify before assuming" note above.
- Whether the F-bounded multi-bound refusal needs relaxing at all for this phase's SC2, based on what real
  kotlin-stdlib signatures actually require.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Ground truth (measured, committed evidence — Phase 57)
- `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-kotlinc-javap-bounds-erasure.txt`
  — real kotlinc 2.0.21+2.4.0 compile + javap of a 10-declaration two-interface/mixed-bound fixture. The
  `BOUNDS-ERASURE-RULE:`, `BOUNDS-MATCHES-KETTLE-FIRST-BOUND-DESIGN:`, and `DOTC-DIVERGES-FROM-KOTLINC:`
  machine-readable lines at the end are the authoritative spec this phase must match.
- `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-bounds-probe/{Bounds.kt,ScalaRef.scala,run.sh}`
  — the real fixture source and probe script; reusable/extensible for this phase's own fixtures.
- `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/57-VERDICT.md` §4 "Bounds erasure ground truth
  (feeds Phases 59-60)" — being written by this phase's own closing plan (57-04) concurrently with this
  context; read it once it exists (check before researching — it may already carry a distilled "What Phases
  59-60 must match" paragraph).

### Prior root-cause and pitfall documentation
- `.planning/research/PITFALLS.md` § Pitfall 5 ("BOUNDS-01/BOUNDS-02 — 'first bound only' erasure is a real,
  already-measured landmine, not a hypothetical") — explains why "first bound" is kotlinc's OWN real rule
  (not a Kettle shortcut to remove), and why naively computing a Scala-style glb would be wrong.
- `.planning/research/unsupported-construct-triage.md` § A7 (`FBOUNDED_METHOD_TYPE_PARAMETER`) — the original
  single-bound F-bound erasure bug, root-caused in `.planning/phases/15-*/15-02-SUMMARY.md` (read that
  SUMMARY for the original fix's exact mechanism).
- `.planning/REQUIREMENTS.md` — `BOUNDS-01`/`BOUNDS-02` full requirement text (Generics & Bounds section).

### This session's own groundwork (read the commit, not just this file)
- Commit `8ff33b52` (`fix(mapper): sort type-param bounds class-first, matching kotlinc erasure order`) —
  touches `kettle-model/.../KotlinDecls.kt` (new `KTypeRef.isInterface` field),
  `kettle-compiler-plugin/.../IrModuleExtractor.kt` (populates it), `kettle-mapper/.../KotlinToScala3Mapper.kt`
  (the stable sort), `kettle-mapper/.../KotlinToScala3MapperTest.kt` (the pinning test). Read the diff before
  planning — do not re-derive or duplicate this work.

### Existing guard/test to understand before touching
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` ~L1518-1613 (`KTypeParam.map`,
  full context including both guards and their KDoc explanations).
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/FBoundedMethodTypeParamNarrowingTest.kt` — pins the current
  multi-bound self-referential refusal boundary; do not widen or delete without updating this test first (per
  its own KDoc, quoted in `KotlinToScala3Mapper.kt`'s comment above the guard).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` and
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` — the deliberately
  duplicated erasure tables named in ROADMAP SC3.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable assets
- `evidence/57-02-bounds-probe/run.sh` — a working real-kotlinc-compile + javap probe script; the same
  technique (not necessarily the same fixture) should back this phase's own ground-truth verification tests.
- `Scala3TypeParam.upperBound`/`additionalUpperBounds` — the existing intersection-type model shape; already
  correctly ordered as of commit `8ff33b52`.
- `RuntimeBackingSpec.kt`'s `def.typeParams.associate { it.name to it.upperBound }` and
  `VarargOverloadDisambiguation.kt`'s identical construction — the two real call sites that build
  `typeParamBounds` maps for `JvmErasure`/`JvmDescriptors`; both already benefit from the upstream ordering
  fix without modification.

### Established patterns
- Ground-truth-first methodology (real kotlinc compile + `javap -v`, never simulated) is this project's own
  established practice for exactly this class of erasure question — Phase 57 is the direct precedent to
  follow, not a novel approach to invent.
- Guard-and-test pairing: every refusal (`FBOUNDED_METHOD_TYPE_PARAMETER`, `CLASS_LEVEL_APPLIED_FBOUND`) has a
  narrowly-scoped pinning test naming its exact boundary — widening a guard means updating its test's KDoc
  first, per this project's own stated convention (see the `FBoundedMethodTypeParamNarrowingTest` note above).

### Integration points
- `KotlinToScala3Mapper.KTypeParam.map` is the single point where Kotlin bound lists become
  `Scala3TypeParam.upperBound`/`additionalUpperBounds` — any remaining fix, if code-level, most likely lands
  here or in the guard immediately below it (~L1586-1598), not in `JvmErasure.kt`/`JvmDescriptors.kt`
  themselves (per the "groundwork already done" decision above).

</code_context>

<specifics>
## Specific Ideas

No specific product references — this phase's shape (correctness against measured real bytecode) is entirely
determined by the ground-truth evidence already committed in Phase 57, not by a stylistic or UX preference.

</specifics>

<deferred>
## Deferred Ideas

- Class-level F-bounded type parameters (`class Sorter<T : Comparable<T>>`, dotc's `[E046]` cyclic-reference
  pickler gap) — explicitly Phase 60, sequenced after this phase specifically so the class-level and
  method-level fixes don't touch the same files simultaneously (ROADMAP's own stated reason for the phase
  split).

</deferred>

---

*Phase: 59-bounds-intersection-type-erasure-fix*
*Context gathered: 2026-09-28*
