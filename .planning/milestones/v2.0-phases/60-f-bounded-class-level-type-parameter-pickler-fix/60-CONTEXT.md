# Phase 60: F-Bounded Class-Level Type Parameter Pickler Fix - Context

**Gathered:** 2026-09-28
**Status:** Ready for planning

<domain>
## Phase Boundary

Fix the dotc `[E046]` cyclic-reference blocker for class-level F-bounded type parameters
(`class Sorter<T : Comparable<T>>`) by adding a `TYPEREFsymbol`+prefix writer to `Scala3TreePickler`, closing
`BOUNDS-02` in full — this project's own single highest-risk pickler item in the v2.0 milestone. Sequenced
after Phase 59 specifically so the class-level (this phase) and method-level (Phase 59, already closed)
erasure/pickler fixes never touch the same files simultaneously.

</domain>

<decisions>
## Implementation Decisions

This is a compiler-internals correctness phase with fully specified, measurable success criteria already in
ROADMAP.md and two dedicated, already-written pitfall analyses (Pitfalls 6 and 7 below) — there is no
founder-level product ambiguity to discuss (matching this project's own precedent for spike/engineering-shaped
phases: Phase 46, 56, 57, 58, 59 all skipped interactive discussion for the same reason). The decisions below
are this session's own investigation into current code state, carried into this phase's context so the
researcher/planner do not have to re-derive them.

### The known landmine — read Pitfalls 6 and 7 in full before planning
Two dedicated pitfalls already exist for this exact phase (`.planning/research/PITFALLS.md`, both quoted in
full in canonical_refs below). Do not treat them as background reading — they are the phase's real spec:

- **Pitfall 6**: the class-level F-bound blocker was already "fixed" once before (A1FIX-01, v1.4/Phase 34.1)
  and immediately unmasked this SAME new blocker (E046, finding A9) at a sibling call site. Type-parameter-bound
  pickling in `Scala3TreePickler.kt` is threaded through MULTIPLE independently-coded call sites —
  `identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s applied branch,
  `classParentApply`, `selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked` — all confirmed still present
  in the current codebase at these exact names. A fix verified against only the ROADMAP's one named
  `Sorter<T : Comparable<T>>` shape, with no fixture for the constructor-level/enclosing-type-param-bound shape
  (the `LENS-01` shape), is NOT considered done. This is why ROADMAP SC4 explicitly requires a LENS-01-shaped
  regression fixture in the same closing gate, not just the one named CRTP example.
- **Pitfall 7**: E046 is a genuine, still-open upstream dotty issue class (`lampepfl/dotty#3919`, `#10136`),
  independent of Kettle. It fires when the unpickler tries to fully resolve a symbol whose bound refers back to
  itself before that symbol's own denotation finishes constructing. The real fix is a `TYPEREFsymbol` node (a
  *deferred* reference via `qual.sym` + prefix) — NOT eagerly inlining the bound. A naive "write the bound
  eagerly" fix will either still cycle, or "fix" the F-bound case while silently regressing ORDINARY
  (non-self-referential) bound pickling elsewhere, because no current code path defers-and-writes-a-
  symbol-reference-with-prefix for this position. This is why ROADMAP SC3 explicitly requires zero golden-byte
  movement on every existing non-self-referential `TYPEBOUNDS` fixture — that regression class is the specific
  failure mode Pitfall 7 predicts.

### LENS-01's existing refuse — confirmed still active, must not be simply deleted
`KotlinToScala3Mapper.kt`'s `KTypeParam.map` (`ownerIsClass` block, ~L1547-1557) still refuses
`UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND` for any class-level bound with type arguments — this is the
pre-emission guard that currently prevents LENS-01's trigger shape from reaching the pickler crash at all. Per
this project's own memory record and Pitfall 6: **removing this refuse without also fixing the underlying
`TYPEREFsymbol`/prefix gap will not "unblock" anything — it will just convert a caught, diagnosed refusal into
a raw pickler crash for users.** Treat "remove the refuse AND make LENS-01's shape actually work" as one
inseparable deliverable, not two.

### Ground-truth-first, per this project's own established methodology
Per Pitfall 7's own guidance: before writing the `TYPEREFsymbol`+prefix writer, obtain a REAL dotc-compiled
TASTY dump of a hand-written Scala F-bounded class (`class C[T <: C[T]]`, compiled by real scalac, inspected via
`-Xprint-tasty` or a manual hex/structure dump) and match `TYPEREFsymbol`'s exact shape from that ground truth —
not from the TASTY spec alone. This mirrors Phase 57's own kotlinc/javap ground-truth methodology and Phase 59's
real-dotc-erasedGlb re-measurement; do not skip straight to writing the pickler change.

### Claude's Discretion
- Exact new fixture/test shapes beyond the two the pitfalls and ROADMAP SC1/SC4 already name (the CRTP
  `Builder<T : Builder<T>>` shape and a LENS-01-shaped constructor-level enclosing-type-param-bound shape).
- Whether the `TYPEREFsymbol`+prefix writer is a shared helper reused across all five/six threading call sites
  named in Pitfall 6, or a narrower change — decide based on what the real ground-truth TASTY dump actually
  requires, not in advance.
- Exact evidence-file layout for the ground-truth TASTY dump, following this project's own established
  evidence-committing convention (`.planning/phases/60-.../evidence/`).

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The phase's real spec — read in full, not skimmed
- `.planning/research/PITFALLS.md` § Pitfall 6 ("BOUNDS-02 — a partial fix for one call site leaves sibling
  call sites broken (the A1-family precedent)") — the multi-call-site risk and the LENS-01-shaped regression
  requirement.
- `.planning/research/PITFALLS.md` § Pitfall 7 ("BOUNDS-02 — a naive E046 fix breaks TASTY's
  forward-reference/laziness contract for other, unrelated symbols") — the `TYPEREFsymbol`+prefix mechanism and
  the golden-byte-movement regression risk.

### Prior findings this phase must build on
- `.planning/research/unsupported-construct-triage.md` § A9 (`class Sorter<T : Comparable<T>>`'s self-referencing
  class-level F-bound cyclic-reference gap, still OPEN as of v1.5/Phase 35) — the exact E046 diagnostic text is
  quoted verbatim there; re-confirm it is still bit-identical before designing the fix.
- `.planning/research/unsupported-construct-triage.md` § A6 (the `LENS-01` `owner = null` bug, a structurally
  similar type-parameter-bound pickling defect at a DIFFERENT call site than A1FIX-01 touched) — read this
  before assuming the CRTP fix automatically covers the LENS-01 shape too; per Pitfall 6, it does not.
- `.planning/milestones/v1.3-phases/` or wherever Phase 34.1's own A1FIX-01 SUMMARY lives — the prior "fixed
  one call site, unmasked a sibling" precedent this phase must not repeat. Locate and read it during research.
- `.planning/REQUIREMENTS.md` — `BOUNDS-02` full requirement text (Generics & Bounds section); note it also
  names the method-level erasure residual, which Phase 59 already closed (commit `8ff33b52` plus Phase 59's
  own plans 59-01/59-02) — this phase's SC1-SC4 are class-level-pickler-only, do not re-open the method-level
  half.
- `.planning/phases/59-bounds-intersection-type-erasure-fix/` (once closed) — Phase 59's own `59-GATE-EVIDENCE.md`
  records BOUNDS-01's final verdict and BOUNDS-02's method-level note; read it for the exact wording this
  phase's own bookkeeping should cross-reference.

### Existing code to understand before touching
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — every call site named
  in Pitfall 6: `identTpt` (~L1084), `classLevelTypeParam` (~L988, the `TYPEBOUNDS` writer for class-level type
  params — the most direct fix target for the ROADMAP-named CRTP shape), `selfAwareCtorParamTpt` (~L1327),
  `classParentApply` (~L271), `selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked` (~L1051/~L934 — the
  LENS-01-relevant call site, per its own KDoc cross-reference to `owner`-threading).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — the `CLASS_LEVEL_APPLIED_FBOUND`
  refuse (`KTypeParam.map`'s `ownerIsClass` block, ~L1547-1557) that currently intercepts LENS-01's trigger
  shape pre-emission; confirmed still present and active as of this session.
- `dev.kettle.emitter.pickle.TastyFormat` (or wherever the TASTY tag constants live) — `TYPEREFsymbol`'s own
  format definition, needed before writing the deferred-reference writer.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable assets
- Phase 57's kotlinc/javap ground-truth methodology and evidence-file convention
  (`.planning/phases/57-.../evidence/`) — the same "measure real compiler output before coding" discipline
  applies here, but against real dotc/scalac TASTY output instead of kotlinc bytecode.
- `A1ClassLevelFBoundShapeAcceptanceTest` (from Phase 34.1) — the existing test pinning the CRTP shape's
  CURRENT (still-failing, E046) behavior; re-run it as part of this phase's RED step, then as part of the
  closing gate once fixed.

### Established patterns
- This project's own "ground-truth spike before implementation" convention (CSPIKE-01/TSPIKE-01/TSPIKE-02
  precedent, reused for Phase 57 and reused again in Pitfall 7's own explicit guidance for this phase).
- Guard-and-test pairing: `CLASS_LEVEL_APPLIED_FBOUND`'s refuse should not be removed without a paired test
  proving the underlying shape now genuinely works end-to-end — mirroring the
  `FBoundedMethodTypeParamNarrowingTest` convention already established in Phase 59's own work.

### Integration points
- `classLevelTypeParam` (`Scala3TreePickler.kt`) is the single most direct integration point for the
  ROADMAP-named CRTP shape's `TYPEBOUNDS` writing — but per Pitfall 6, the LENS-01 shape threads through a
  DIFFERENT call site (`selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`), so a complete fix likely
  touches at least two of the named call sites, not one.

</code_context>

<specifics>
## Specific Ideas

No specific product references — this phase's shape (correctness against a real, independently-documented
dotty upstream issue class) is entirely determined by the two pitfall analyses and the ROADMAP's own SC1-SC4,
not by a stylistic or UX preference.

</specifics>

<deferred>
## Deferred Ideas

None — this phase's scope is already tightly bounded by ROADMAP SC1-SC4 and the two dedicated pitfalls; no
scope-creep ideas came up during this session's own investigation.

</deferred>

---

*Phase: 60-f-bounded-class-level-type-parameter-pickler-fix*
*Context gathered: 2026-09-28*
