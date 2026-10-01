# Phase 60: F-Bounded Class-Level Type Parameter Pickler Fix - Research

**Researched:** 2026-09-28
**Domain:** `kettle-tasty-emitter`'s `Scala3TreePickler` (TASTY address-based back-references), plus
`kettle-mapper`'s `KotlinToScala3Mapper` pre-emission refuse guards
**Confidence:** HIGH for the mechanism/call-site analysis (grounded in current-mainline code, an
already-existing real-dotc ground-truth measurement, and Phase 37's own closing gate evidence); MEDIUM for
whether the literal ROADMAP-named `Builder<T : Builder<T>>` shape needs anything beyond what the existing
`Sorter<T : Comparable<T>>` ground truth already measured (flagged as an Open Question — SC2 requires an
independent check, not an assumption).

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

This is a compiler-internals correctness phase with fully specified, measurable success criteria already in
ROADMAP.md and two dedicated, already-written pitfall analyses — no founder-level product ambiguity to
discuss (matching Phase 46/56/57/58/59's own precedent for spike/engineering-shaped phases).

- **The known landmine — read Pitfalls 6 and 7 in full before planning.** Type-parameter-bound pickling in
  `Scala3TreePickler.kt` is threaded through MULTIPLE independently-coded call sites — `identTpt`,
  `classLevelTypeParam`'s `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s applied branch, `classParentApply`,
  `selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked` — all confirmed still present in the current
  codebase. A1FIX-01 (Phase 34.1) already "fixed" the class-level F-bound blocker once and immediately
  unmasked a NEW blocker (E046) at a sibling position. A fix verified against only the ROADMAP's one named
  CRTP shape, with no fixture for the constructor-level/enclosing-type-param-bound shape, is NOT done — this
  is why ROADMAP SC4 explicitly requires a second, LENS-01-shaped regression fixture in the same closing gate.
- **E046 is a genuine, still-open upstream dotty issue class** (`lampepfl/dotty#3919`, `#10136`). It fires
  when the unpickler tries to fully resolve a symbol whose bound refers back to itself before that symbol's
  own denotation finishes constructing. The real fix is a `TYPEREFsymbol` node (a *deferred* reference via
  `qual.sym` + prefix) — NOT eagerly inlining the bound. A naive "write the bound eagerly" fix will either
  still cycle, or "fix" the F-bound case while silently regressing ordinary (non-self-referential) bound
  pickling elsewhere. This is why ROADMAP SC3 requires zero golden-byte movement on every existing
  non-self-referential `TYPEBOUNDS` fixture.
- **LENS-01's existing refuse — confirmed still active, must not be simply deleted.**
  `KotlinToScala3Mapper.kt`'s `KTypeParam.map` (`ownerIsClass` block, ~L1547-1557) still refuses
  `UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND` for any class-level bound with type arguments.
  **IMPORTANT CORRECTION (this research session, read directly from current code+history — see "Critical
  finding" below):** this refuse guard is `Sorter`'s own guard (the ROADMAP's named shape), NOT the
  historical "LENS-01" `owner = null` bug. The *original* LENS-01 defect (A6,
  `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`, a METHOD/constructor type parameter whose bound
  names an ENCLOSING class's own type parameter) was already fully fixed and its refuse fully *removed* by
  Phase 37 (v1.5, `LENS-01`/`FBOUND-01`, see `37-GATE-EVIDENCE.md`). CONTEXT.md's framing conflates the two;
  see "Critical finding" below for exactly what is and isn't still open, and what ROADMAP SC4's literal
  wording most likely actually targets.
- **Ground-truth-first, per this project's own established methodology.** Per Pitfall 7: before writing the
  `TYPEREFsymbol`+prefix writer, obtain a REAL dotc-compiled TASTY dump of a hand-written Scala F-bounded
  class and match `TYPEREFsymbol`'s exact shape from that ground truth — not from the TASTY spec alone.
  **This research found that this ground-truth spike is ALREADY PARTIALLY DONE** (see "Critical finding"
  below) but not yet for the literal `Builder<T : Builder<T>>` CRTP shape ROADMAP SC1 names.

### Claude's Discretion
- Exact new fixture/test shapes beyond the two the pitfalls and ROADMAP SC1/SC4 already name.
- Whether the `TYPEREFsymbol`+prefix writer is a shared helper reused across all named threading call sites,
  or a narrower change — decide based on what the real ground-truth TASTY dump actually requires.
- Exact evidence-file layout for the ground-truth TASTY dump, following this project's own established
  evidence-committing convention.

### Deferred Ideas (OUT OF SCOPE)
None named in CONTEXT.md — scope is tightly bounded by ROADMAP SC1-SC4 and the two dedicated pitfalls.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| BOUNDS-02 (class-level half only) | `class Sorter<T : Comparable<T>>`-shaped F-bounded class-level type parameters work end-to-end (a genuine dotc `[E046]` cyclic-reference error needing a `TYPEREFsymbol`+prefix writer this pickler doesn't have). The method-level half is already closed (Phase 37's `FBOUND-01`, re-measured against real kotlin-stdlib by Phase 59). | "Critical finding" section below gives the exact current call sites, the already-measured native TASTY shape (`FBoundGroundTruthTest`), the exact tag values, and the exact reusable address-patch infrastructure (`Picked`/`Patch`/`resolvePatches`) already built for a structurally similar problem. "Common Pitfalls" section flags the two real risks (multi-call-site partial fix; golden-byte regression) with the exact grep targets to re-verify before declaring done. |
</phase_requirements>

## Summary

This phase's real work is narrower and better-scaffolded than a cold read of ROADMAP.md/CONTEXT.md suggests,
but has one genuine, unresolved ambiguity that the planner must not paper over.

**What is already done, found by this research reading current mainline code (not assumed from prior
docs):** A full ground-truth spike for `class Sorter[T <: Comparable[T]]` already exists and is committed —
`FBoundGroundTruthTest.kt` (`kettle-tasty-emitter/src/test`) compiles that exact shape with **real scalac**
(both matrix legs), decodes the real `.tasty` bytes with the project's own `TastyDump`/`AstDecoder` tooling,
and freezes the exact preorder tag sequence real dotc emits for the class-level `TYPEPARAM T` node,
including the self-referencing inner `T`. It also proves real scalac accepts and *executes* that native
shape (`SorterProbe.run == 5`). A companion emitter-level pin, `A1ClassLevelFBoundShapeAcceptanceTest.kt`,
proves Kettle's own CURRENT output for the identical shape still crashes real scalac with `Cyclic reference`
(not the old `MatchError: 162`, which A1FIX-01/Phase 34.1 already fixed) — this is this phase's literal RED
starting point. So SC2's "ground-truth spike before implementation" requirement is **already substantially
satisfied for the `Sorter` shape** — the planner's job is to re-verify it's still current (a one-command
re-run), not redo it from scratch.

**What is genuinely still open and needs a NEW measurement:** ROADMAP SC1 names `class Builder<T : Builder<T>>`
— true CRTP, where the type parameter's bound's own HEAD type is the enclosing class itself, applied to the
type parameter. This is structurally different from `Sorter<T : Comparable<T>>`, where the bound's head
(`Comparable`) is an ordinary external, already-defined type and only the bound's type ARGUMENT
self-references. `FBoundGroundTruthTest` never measured the CRTP-proper shape (self-reference in the bound's
own HEAD, not just its argument). Before coding the writer, the planner should decide whether to (a) trust
that the argument-position mechanism generalizes to the head position too (plausible — see "Open Questions"
for the reasoning) or (b) extend `FBoundGroundTruthTest` with a `class Builder[T <: Builder[T]]` case first,
per Pitfall 7's own explicit instruction to measure ground truth, not reason from the spec alone. Recommended:
(b), since it is cheap (the test harness already exists) and SC2's own wording asks for exactly this.

**Critical finding — CONTEXT.md's "LENS-01" framing is imprecise; re-derive what SC4 actually needs.**
`UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND` (the *original* LENS-01 bug — a method/constructor
type parameter's bound naming an ENCLOSING class's own type parameter, e.g. http4k's real
`class LensInjector<IN, OUT> { fun <R : OUT> invoke(...) }`) was fully diagnosed, fixed, and its refuse
**completely removed** by Phase 37 (v1.5). `defDef` now threads its real `owner` all the way through
`selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`/`andTypePicked`, and this exact shape is proven
end-to-end against real `org.http4k:http4k-core` (`EnclosingClassTypeParamBoundShapeAcceptanceTest.kt`,
`EnclosingClassTypeParamBoundRefusalTest.kt`, `37-GATE-EVIDENCE.md` SC1 PASS). The `CLASS_LEVEL_APPLIED_FBOUND`
refuse CONTEXT.md points at (~L1547-1557) is a **different, still-active** guard — it is `Sorter`'s own guard
(`ownerIsClass`), unrelated to the already-fixed `ownerIsMethod` LENS-01 shape.

Phase 37's own `37-GATE-EVIDENCE.md` explicitly records ONE deliberately-untouched asymmetry that is the most
likely candidate for what ROADMAP SC4's literal wording ("a constructor-level type-parameter bound
referencing an enclosing class type parameter") actually means: **`primaryConstructor` DELIBERATELY keeps
`owner = null`** when it re-pickles a class's own type parameters via
`selfAwareConstructorLevelTypeParam` (a SEPARATE, second pickling of the class's own type params, alongside
`classLevelTypeParam`'s TEMPLATE-level copy — see "Architecture" below for why two copies exist). Phase 37's
own gate evidence calls this asymmetry "load-bearing" and explicitly says a *future* phase that also threads
a real owner through `primaryConstructor` "will correctly make [`PerUnitEmissionRobustnessTest`'s] `skipped`
assertions fail loudly again." **This is very likely SC4's real target**: a class nested inside another
generic class (or similar), where the INNER class's own primary-constructor type-parameter bound names the
OUTER (genuinely enclosing, not self) class's type parameter — currently refused/throws via `typeRef`'s
`requireNotNull(owner)` guard, because `primaryConstructor` never threads a real owner at all. This is
DISTINCT from both (a) `Sorter`'s self-reference (this phase's main target) and (b) the already-fixed
DEFDEF/method-level LENS-01 shape. **The planner must resolve this ambiguity explicitly** — either by
re-reading ROADMAP.md's own SC4 wording in full context (not just the phrase quoted in CONTEXT.md) or by a
short investigation task, before committing to what fixture proves SC4.

**Primary recommendation:** Treat this phase as (1) a cheap re-verification of the ALREADY-DONE `Sorter`
ground truth, (2) a NEW, short ground-truth spike for the literal CRTP `Builder<T : Builder<T>>` head-position
shape, (3) a new `TYPEREFsymbol`+prefix writer built by extending the pickler's EXISTING `Picked`/`Patch`/
`resolvePatches` address-patch infrastructure (already built and proven for method-level self-references via
`TYPEREFdirect` — do not build a parallel mechanism), (4) threading that writer through `classLevelTypeParam`
specifically (the TEMPLATE-level copy — confirmed by ground truth to be the one that crashes), verifying
empirically whether `primaryConstructor`'s own ctor-level copy needs the same treatment or is already safe (it
uses a different, already-address-based mechanism — see "Open Questions"), (5) narrowing (not just re-testing)
the `CLASS_LEVEL_APPLIED_FBOUND` mapper refuse to fire only for genuinely self-referential class-level applied
bounds (mirroring Phase 37's own `FBOUNDED_METHOD_TYPE_PARAMETER` narrowing precedent — flagged as
recommended, not mandated, since CONTEXT.md doesn't explicitly ask for it), and (6) investigating and
resolving what SC4's literal shape actually is (the `primaryConstructor`-owner-null gap, most likely) with its
own dedicated fixture, separate from `Sorter`/`Builder`.

## Standard Stack

This is 100% internal, project-owned pickler code — no third-party library choices to make. The one external
dependency that matters is `org.scala-lang:tasty-core_3`, already a pinned `kettle-tasty-emitter` dependency
(`gradle/libs.versions.toml`, `tastyCore = "3.8.4"`) supplying `dotty.tools.tasty.TastyFormat`'s real tag
constants (`TYPEREFsymbol()`, `THIS()`, `TYPEBOUNDS()`, etc.) and `TastyBuffer`'s real fixed-width
address-patching primitive (`putNat`, `AddrWidth`) — the pickler already uses both for the existing
`TYPEREFdirect` mechanism, so no new dependency is needed.

### Core (already-present project tooling to reuse, not rebuild)

| Component | Location | Purpose | Why reuse, not rebuild |
|---|---|---|---|
| `Picked`/`Patch`/`resolvePatches`/`addrPlaceholder` | `Scala3TreePickler.kt` L1217-1283 | Generic, already-proven address-back-reference framework: label a byte position, patch a placeholder elsewhere, resolve once at `pickle()`'s single call site | This is EXACTLY the "defer an address, resolve once globally" mechanism `TYPEREFsymbol` needs. It already uses `TastyBuffer.putNat`, real dotc's own patching primitive. Building a second, parallel patch mechanism would violate the class's own "invariant 1" discipline and duplicate proven logic. |
| `selfReference` | `Scala3TreePickler.kt` L1398-1415 | Writes `TYPEREFdirect(<address>)` for a METHOD type parameter's self-reference | The closest existing precedent, but NOT directly reusable as-is: `TYPEREFdirect`'s grammar is bare `sym_ASTRef` (no prefix); `TYPEREFsymbol`'s grammar is `sym_ASTRef qual_Type` (address PLUS a following prefix type). A new sibling function is needed, not a parameter tweak to this one. |
| `TastyDump`/`AstDecoder` (`kettle-tasty-emitter/src/test/.../support/`) | test support | Parses a real `.tasty` file's `ASTs` section into a tree of tagged nodes; already used by every `*GroundTruthTest` in this codebase | The established, proven tool for ground-truth measurement — reuse `FBoundGroundTruthTest`'s own `compile`/`flatTags`/`render` helpers verbatim for the new `Builder` CRTP measurement. |
| `ScalaOracle` (`kettle-testkit`) | test support | Compiles/executes real Scala 3 source via a real, in-process(ish) scalac/JVM harness | Already used by every rung-3 proof in this codebase; no new compile harness needed. |

### Alternatives Considered

| Instead of | Could use | Tradeoff |
|---|---|---|
| Reusing `Picked`/`Patch` for the new writer | A brand-new, parallel address-resolution mechanism scoped only to class-level type params | Strictly worse: duplicates already-proven logic, doubles the surface area Pitfall 6/7's own regression risk applies to, and contradicts the class's own documented "one patch/label system, resolved once centrally" design. No evidence any project file wants a second mechanism. |
| Eagerly inlining the self-referencing bound (writing `Comparable[T]`'s `T` argument as a fully-expanded type, no address) | The `TYPEREFsymbol`+prefix deferred writer | Explicitly the WRONG fix per Pitfall 7 — still cycles, or "fixes" the F-bound case while regressing ordinary non-self-referential bound pickling because eager inlining is only valid when the referenced symbol is already fully resolved, which is precisely false here. |

**Installation:** None — no new dependency. `tastyCore` version stays pinned at `3.8.4` per the existing,
deliberate NO-BUMP decision (`gradle/libs.versions.toml` comment, re-confirmed still valid — Kettle emits
TASTY 28.3-0 regardless of which Scala minor version compiles the consumer, and `TastyFormat`'s tag values are
stable across the 3.3.x-3.9.x range already exercised by this codebase's own dual-matrix-leg tests).

**Version verification:** N/A (internal code change, no external package version to check). If the planner
wants to double check `tasty-core_3`'s `TYPEREFsymbol` tag value is unchanged in a newer minor release before
committing to the hardcoded literal `116`, the cached jars in `~/.ivy2/cache/org.scala-lang/tasty-core_3/jars/`
already include 3.9.0/3.10.0-RC* — a quick `javap`/decompile diff would confirm stability, but this is
low-risk (TASTY tag values are a wire-format compatibility contract dotty holds stable within a major version
line, and this codebase's own class KDoc already treats other hardcoded tag literals, e.g. `APPLIED_TYPE_TAG`,
`SEMANTIC_APPLIED_TYPE_TAG`, the same way).

## Architecture Patterns

### Why the class's own type parameter is pickled TWICE (load-bearing context for call-site scoping)

`class Sorter<T : Comparable<T>>(val value: T)`'s type parameter `T` is written by **two independent
functions**, not one:

1. **`classLevelTypeParam`** (`Scala3TreePickler.kt` L988-1007) — writes the TEMPLATE-level `TYPEPARAM` node
   (real scalac's own class-member type-parameter symbol). This is the copy `FBoundGroundTruthTest`'s ground
   truth measured, and the one `A1ClassLevelFBoundShapeAcceptanceTest` proves currently crashes with
   `Cyclic reference`.
2. **`selfAwareConstructorLevelTypeParam`** (L1051-1069), called from **`primaryConstructor`** (L290-333) —
   re-pickles the SAME class type parameters a SECOND time, as if they were a generic method's own type
   parameters (`TYPEBOUNDStpt`, not `TYPEBOUNDS`), because the primary constructor is pickled like a
   `DEFDEF`. Crucially, `primaryConstructor` calls this with `ctorTypeParamLabels` (a fresh, scoped label map)
   and `owner = null` — a self-reference to `T` here resolves through the **already-working**
   `selfReference`/`TYPEREFdirect`/`Picked`/`Patch` mechanism (the SAME one method-level self-referencing
   type params already use, e.g. Arrow's real `Atomic.update<V, U: V, R>`), not through `typeRef`'s
   owner-qualified by-name chain at all.

**This means the E046 crash is very likely isolated to `classLevelTypeParam`'s TEMPLATE-level copy alone** —
`primaryConstructor`'s own ctor-level copy already uses an address-based (not by-name) self-reference
mechanism, structurally the same KIND of fix this phase needs (just via `TYPEREFdirect`, not
`TYPEREFsymbol`). **This is an inference from reading the code, not yet independently confirmed by a targeted
test** — the planner's Wave 0 should verify it directly (a version of `A1ClassLevelFBoundShapeAcceptanceTest`
that isolates ONLY the ctor-level copy, or careful reading of the exact TASTY offset the real `Cyclic
reference` error message cites) before assuming only one call site needs the new writer. This is exactly the
kind of "don't assume, grep and fixture every call site" discipline Pitfall 6 demands.

### The reusable address-patch pattern (extend, don't replace)

The existing pattern, used identically by both `defDef` (L576-578) and `primaryConstructor` (L300-301):

```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt L576-578
val typeParams = def.typeParams.map { param ->
    val picked = selfAwareConstructorLevelTypeParam(param, owner, methodTypeParamLabels)
    picked.copy(labels = picked.labels + (methodTypeParamLabels.getValue(param.name) to 0))
}
```

The label is attached at **offset 0 of the node's own fully-wrapped `Picked`** — i.e., the exact byte position
of the `TYPEPARAM` tag itself, matching `selfReference`'s own KDoc ("the exact byte offset of the `TYPEPARAM`
node's own tag"). `resolvePatches` (called exactly once, in `pickle()`) then walks every `Patch` and writes
the resolved address via `TastyBuffer.putNat` — real dotc's own fixed-width address primitive.

**What the new class-level writer needs, concretely:**
1. `classLevelTypeParam` must change its return type from `ByteArray` to `Picked` (mirroring `primaryConstructor`'s `typeParams` handling), and label its own start the same way.
2. `pickleClass` must thread that `Picked` through (currently `plain(concat(typeParams))` — becomes `concatPicked(typeParams)`), since `pickleClass` itself already returns/participates in a `Picked`-typed `template` construction (`lengthFramedPicked(TastyFormat.TEMPLATE(), ...)`).
3. A new writer function (e.g. `selfSymbolReference`, mirroring `selfReference`'s shape) must emit `TYPEREFsymbol(tag=116) + addrPlaceholder() + <qual_Type prefix bytes>` — NOT bare `TYPEREFdirect`, because `TYPEREFsymbol`'s real TASTY grammar (confirmed against real dotty source, `tasty/src/dotty/tools/tasty/TastyFormat.scala`'s own grammar comment) is `TYPEREFsymbol sym_ASTRef qual_Type` — an address, followed by a prefix type, not a bare address like `TYPEREFdirect`.
4. The prefix (`qual_Type`) is the existing `ownerReference`/`THIS`-chain the pickler already writes for every other owner-qualified class-type-param reference (`typeRef`'s own `owner` branch, L1111-1129) — whether that existing BY-NAME prefix form is itself sufficient, or whether the ground truth's own inner `TYPEREFsymbol -> TERMREFpkg` (addressing `Sorter`'s own `TYPEDEF`, not just its package-qualified name) is REQUIRED, is the phase's own central open question — see "Open Questions" below.

### Anti-Patterns to Avoid
- **Building a second, parallel address-patch mechanism** scoped only to class-level type params, instead of extending `Picked`/`Patch`/`resolvePatches`. No evidence this codebase wants two systems; it directly contradicts the class's own "invariant 1" design note.
- **Assuming the CRTP `Builder<T : Builder<T>>` shape needs no new ground truth** because `Sorter<T : Comparable<T>>`'s was already measured. The two shapes differ in a load-bearing way (self-reference in the bound's HEAD vs. only its argument) — see "Open Questions".
- **Fixing only `classLevelTypeParam`** without independently verifying `primaryConstructor`'s ctor-level copy, `identTpt`, `selfAwareCtorParamTpt`, and `classParentApply` are each either (a) genuinely unaffected (grep-confirmed, not assumed) or (b) also fixed. This is Pitfall 6's entire warning, verbatim.
- **Widening the mapper refuse's scope accidentally** while narrowing it — Phase 37's own `FBOUNDED_METHOD_TYPE_PARAMETER` narrowing (`remainingBounds.size > 1`) is the precedent to mirror exactly: narrow the CONDITION, keep the enum entry, add a dedicated boundary-pinning test (`FBoundedMethodTypeParamNarrowingTest`'s own pattern).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Deferred/address-based symbol reference in a self-referential bound | A custom lazy-resolution or two-pass pickling scheme | The existing `Picked`/`Patch`/`resolvePatches`/`TastyBuffer.putNat` machinery, extended with a new `TYPEREFsymbol`-shaped writer | Already built, already proven correct against real scalac (method-level self-reference), already integrated into `pickle()`'s single resolution point. |
| Real dotc TASTY ground truth | Hand-reasoning from the TASTY format spec/grammar comments alone | Real `scalac`/`ScalaOracle` compile + `TastyDump`/`AstDecoder` decode, exactly as `FBoundGroundTruthTest` already does | Pitfall 7 explicitly warns against spec-only design; this project's own established methodology (CSPIKE-01/TSPIKE-01/02, Phase 57's kotlinc/javap precedent) always measures real compiler output first. |

**Key insight:** Every piece of infrastructure this fix needs (a compile-and-decode ground-truth harness, an
address-patch/label/resolve system, a real `TastyFormat` tag-constant source) already exists in this codebase
for a structurally adjacent problem. The actual net-new code is small: one new writer function plus threading
`Picked` one level further than it currently goes.

## Common Pitfalls

### Pitfall 1 (= project Pitfall 6): a partial fix for one call site leaves sibling call sites broken
**What goes wrong:** Fixing only the ROADMAP-named `Sorter`/`Builder` shape's most obvious call site
(`classLevelTypeParam`) without checking every other type-parameter-bound-pickling call site leaves a
different, real-library shape (e.g., LENS-01's precedent) newly crashing instead of newly refused.
**Why it happens:** This exact codebase has direct precedent: A1FIX-01 (Phase 34.1) "fixed" the tag-confusion
bug at 3 call sites, discovered mid-phase it needed a 4th (`classParentApply`), and its own fix for
`classLevelTypeParam`'s tag selection is what UNMASKED today's E046 gap in the first place.
**How to avoid:** Grep every call site Pitfall 6 names (`identTpt`, `classLevelTypeParam`,
`selfAwareCtorParamTpt`, `classParentApply`, `selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`) and,
for each, determine with a real fixture whether a self-referencing class-level bound can even reach it. Per
this research's own reading: `classParentApply` handles a class's own `extends Parent` clause, not a type
parameter's bound — it is very likely NOT on the critical path for `Sorter`/`Builder`'s literal shape unless
the CRTP class also extends an applied generic parent naming its own type parameter (a THIRD, compound shape
not named by ROADMAP — worth a quick check, not a mandate). `identTpt` is used for trait-parent/applied-ctor-
param positions, not class-level `TYPEBOUNDS` — also likely unaffected for the named shapes, but grep-confirm
rather than assume, exactly as Pitfall 6 demands.
**Warning signs:** Closing the phase having tested only the literal `Sorter`/`Builder` shapes with no fixture
for whatever SC4's "constructor-level... enclosing class type parameter" shape actually turns out to mean.

### Pitfall 2 (= project Pitfall 7): a naive E046 fix breaks TASTY's forward-reference/laziness contract elsewhere
**What goes wrong:** Writing the self-referencing bound as a fully-expanded/inlined type (reusing an existing
"write it eagerly" helper) either still cycles, or "fixes" the F-bound case while regressing ordinary,
non-self-referential bound pickling.
**Why it happens:** Every existing type-bound writer in this pickler assumes eager, non-cyclic resolution —
F-bounds are the first shape where that assumption is false.
**How to avoid:** Use the real dotc-measured `TYPEREFsymbol` shape (already captured for `Sorter` in
`FBoundGroundTruthTest.NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS`) as the literal target, and run the full
`kettle-tasty-emitter:test` suite (every `*GroundTruthTest`, `Scala3TreePicklerTest`'s golden `GOLDEN_BOX_ASTS`/
`GOLDEN_GENERIC_CTOR_ASTS` arrays) before/after, diffing counts — the same discipline Phase 34.1's own
`34.1-02-golden-movement-*.txt` and Phase 37's `37-01-golden-movement-*.txt`/`37-05-golden-movement-*.txt`
already established as this codebase's standard audit method for a pickler change.
**Warning signs:** Any byte movement in a non-F-bound golden-array test; a fix description that never
mentions `TYPEREFsymbol` or a real dotc-compiled comparison dump.

### Pitfall 3 (found this session, not in CONTEXT.md or PITFALLS.md): two contradictory in-repo diagnoses of the same gap
**What goes wrong:** `FBoundGroundTruthTest.kt`'s own KDoc (the measurement of the native ground truth) concludes
*"strong native evidence that Open Question 1's answer is 'class-level by-name suffices', i.e.
`classLevelTypeParam` needs no self-aware change"* — but `A1ClassLevelFBoundShapeAcceptanceTest.kt`'s own KDoc
(written referencing the SAME measurement) concludes the opposite: *"Kettle's pickler has no writer for
[`TYPEREFsymbol`] at all... Building that writer is explicitly out of scope here."* Both cannot be acted on
literally; a planner skimming only the first file could wrongly conclude no pickler change is needed at all.
**Why it happens:** The two files were very likely written in different sessions against the same raw
measurement, with the second (more specific, later) diagnosis correcting the first's own conclusion but never
looping back to update the first file's own KDoc.
**How to avoid:** Trust the EMPIRICAL result over either comment: `A1ClassLevelFBoundShapeAcceptanceTest`
currently asserts (and, per this session's re-reading, still should assert if re-run) that Kettle's CURRENT
by-name output crashes with `Cyclic reference` — that is the ground truth that matters, not either KDoc's own
prose conclusion. The planner should re-run `A1ClassLevelFBoundShapeAcceptanceTest` in Wave 0 to reconfirm the
RED state fresh, and correct `FBoundGroundTruthTest.kt`'s own stale "no self-aware change needed" sentence as
part of this phase's documentation cleanup (cheap, avoids leaving the contradiction for the next reader).

### Pitfall 4 (found this session): a stale KDoc in `FBoundAcceptanceTest.kt` still describes the pre-A1FIX-01 (162-tag) reason for refusal
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt`'s own class KDoc still says
`classLevelTypeParam` "writes the tree-position `APPLIEDtpt` (162) tag for ANY class-level APPLIED upper
bound... where real scalac's class-level `TYPEBOUNDS` hi-slot expects the semantic `APPLIEDtype` (161) tag —
`scala.MatchError: 162`". This was true before Phase 34.1 (A1FIX-01) landed `semantic = true` for
`classLevelTypeParam`'s own `TYPEBOUNDS`; it is stale today (the real, current blocker is the E046 cyclic
reference, not the tag). Worth a one-line correction alongside this phase's own work so a future reader isn't
misled about why the guard exists.

### Pitfall 5 (found this session): the mapper's `CLASS_LEVEL_APPLIED_FBOUND` refuse is currently OVER-BROAD
The guard fires for **any** class-level applied bound, self-referential or not (confirmed by
`FBoundAcceptanceTest.kt`'s own KDoc: "self-referential or not... `Sorter` and `Ranked`"). A genuinely
non-self-referential class-level applied bound (e.g. `class Box<T : List<String>>`) very likely does NOT hit
E046 at all (it never needs to resolve a not-yet-complete symbol), so it does not strictly need this phase's
new writer — yet it is refused today anyway. Narrowing this guard to fire only when the bound is genuinely
self-referential (mirroring Phase 37's own `FBOUNDED_METHOD_TYPE_PARAMETER` narrowing, which used the
existing `boundReferencesTypeParam` helper already in this same file) is a natural, low-risk scope extension
that materially widens what "closing BOUNDS-02 in full" delivers — flagged as a strong recommendation for
Claude's Discretion, not a mandate (CONTEXT.md doesn't explicitly ask for it, but nothing in CONTEXT.md
forbids it either, and it reuses an already-proven pattern from the same requirement family).

## Code Examples

### The real `TYPEREFsymbol` TASTY grammar (confirmed against real dotty source)
```
// dotty/tasty/src/dotty/tools/tasty/TastyFormat.scala (grammar comment, real dotty source, tag 116)
TYPEREFsymbol         sym_ASTRef qual_Type
TERMREFsymbol         sym_ASTRef qual_Type
// contrast:
TYPEREFpkg            fullyQualified_NameRef      // by-name, no address
TYPEREFdirect         sym_ASTRef                  // address, NO trailing prefix -- what Kettle already writes
                                                   // for a method type parameter's self-reference
```
`sym_ASTRef` is an address (exactly the same `TastyBuffer.AddrWidth`-sized nat this pickler already patches
for `TYPEREFdirect`); `qual_Type` is a full nested type (the prefix) written immediately after the address —
this is the part `TYPEREFdirect` doesn't have and the new writer must add.

### The already-measured real dotc ground truth for `Sorter[T <: Comparable[T]]`
```kotlin
// Source: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/FBoundGroundTruthTest.kt (MEASURED, both legs)
val NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS: List<Int> =
    listOf(133, 163, 117, 64, 161, 117, 64, 116, 90, 116, 64, 6, 22)
// TYPEPARAM(133) T
//   TYPEBOUNDS(163)
//     TYPEREF(117) Nothing -> TERMREFpkg(64) scala                       (lo)
//     APPLIEDtype(161)                                                    (hi = Comparable[T])
//       TYPEREF(117) Comparable -> TERMREFpkg(64) java.lang
//       TYPEREFsymbol(116) -> THIS(90) -> TYPEREFsymbol(116) -> TERMREFpkg(64) kettle.ref   (the inner T)
//   PRIVATE(6) LOCAL(22)
```
Note BOTH nested references use tag 116 (`TYPEREFsymbol`), not 117 (`TYPEREF`) — the OUTER one addressing
`T`'s own not-yet-complete `TYPEPARAM`, the INNER one (inside `THIS`'s own prefix) addressing `Sorter`'s own
`TYPEDEF`. Kettle's current `typeRef` owner-qualified branch (L1126-1129) writes tag 117 (`TYPEREF`) for both
— this is the exact, measured, byte-level delta the new writer must close, at minimum for the OUTER
reference (whether the INNER one is also required is Open Question 1 below).

### Kettle's existing (currently crashing) owner-qualified self-reference writer
```kotlin
// Source: kettle-tasty-emitter/.../Scala3TreePickler.kt, typeRef()'s owner branch, L1111-1129
val enclosing = requireNotNull(owner) { ... }
val enclosingRef = /* build a Scala3TypeRef naming the enclosing class */
return buffer {
    it.writeByte(TastyFormat.TYPEREF())          // <-- tag 117, by-name -- this is what crashes for self-reference
    it.writeNat(names.utf8(ref.simpleName))
} + buffer { it.writeByte(TastyFormat.THIS()) } + typeRef(enclosingRef, owner = null)
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|---|---|---|---|
| `classLevelTypeParam` writes tag 162 (`APPLIEDtpt`, tree-reader tag) for its own `TYPEBOUNDS` hi-slot | Writes tag 161 (`APPLIEDtype`, semantic-reader tag) via `semantic = true` | Phase 34.1 (A1FIX-01), v1.4 | Fixed the original `MatchError: 162`; UNMASKED today's E046 cyclic-reference error for the self-referential case specifically (previously hidden behind the earlier crash) |
| `defDef`'s method-type-param bound always hardcoded `owner = null` | `defDef` threads its real enclosing `Scala3ClassDef` owner through `selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`/`andTypePicked` | Phase 37 (LENS-01/FBOUND-01), v1.5 | Fully closed the *original* LENS-01 `owner = null` emission-time crash; `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse fully removed. **`primaryConstructor`'s own copy deliberately still passes `owner = null`** — an intentional, documented asymmetry this phase's SC4 may be targeting. |
| `JvmErasure`/`RuntimeBackingSpec` erased a bounded method type parameter to `Object` in the forwarder descriptor | `descriptorOf` threads `typeParamBounds` so a single-bound self-referencing method type param erases to its own bound, matching kotlinc | Phase 37 (FBOUND-01), v1.5; re-measured against real `kotlin-stdlib` by Phase 59 | Closed BOUNDS-02's METHOD-level half entirely (single-bound case); multi-bound self-referencing case (`erasedGlb` lexicographic-vs-first-bound divergence) stays deliberately refused, v2-out-of-scope for a DIFFERENT reason (unrelated to this phase) |
| No `TYPEREFsymbol` writer exists anywhere in this pickler | (this phase's own deliverable) | — | Closes BOUNDS-02's class-level half, the milestone's own highest-risk pickler item |

**Deprecated/outdated:** The `CLASS_LEVEL_APPLIED_FBOUND` refuse's own inline comment block
(`KotlinToScala3Mapper.kt` ~L1543-1548, "classLevelTypeParam... writes the tree-position APPLIEDtpt (162)
tag") is stale — describes the pre-Phase-34.1 reason, not today's actual blocker (E046). Worth correcting.

## Open Questions

1. **Does the `TYPEREFsymbol` writer's own prefix (`qual_Type`) need to ALSO be address-based
   (a second `TYPEREFsymbol` addressing `Sorter`'s/`Builder`'s own `TYPEDEF`), or does the pickler's EXISTING
   by-name `THIS -> TYPEREF <owner>$ -> TERMREFpkg` chain suffice as the prefix, with only the OUTER
   reference (to `T` itself) needing the new address-based form?**
   - What we know: real dotc's own native output for `Sorter` uses `TYPEREFsymbol` for BOTH the outer (`T`)
     and inner (`Sorter`, as `THIS`'s own qualifier) references. Kettle's general "invariant 1" philosophy
     (documented in the pickler's own class KDoc) is that dotc's own choice of address-vs-by-name is not
     load-bearing everywhere — by-name is accepted wherever it doesn't cycle, which is most positions in this
     codebase.
   - What's unclear: whether `Sorter`'s own by-name reference (as the prefix under `THIS`) *itself* triggers
     a completion cycle here (it would if resolving `Sorter` by qualified name requires `Sorter` to already
     be at least symbol-table-registered, which is normally true even mid-completion in dotc's multi-pass
     model — package-level symbol registration happens before full member completion) — or whether it's fine
     precisely BECAUSE package-level lookup doesn't require full completion the way class-member lookup
     (resolving `T` as a member of `Sorter`) does.
   - Recommendation: build BOTH the outer-only fix and (if the first alone doesn't satisfy `-Werror`
     real-scalac round-trip) the full address-based prefix, verified empirically against
     `A1ClassLevelFBoundShapeAcceptanceTest`'s own real-scalac compile — do not guess from the ground-truth
     tag list alone, since Kettle is not obligated to byte-match dotc everywhere, only wherever by-name
     genuinely cycles.

2. **What exactly does ROADMAP SC4's "a constructor-level type-parameter bound referencing an enclosing class
   type parameter" mean, precisely?**
   - What we know: the ORIGINAL LENS-01 shape (method type param referencing enclosing class type param) is
     already fixed (Phase 37) and cannot be what SC4 re-verifies (there'd be nothing new to prove). Phase 37
     itself explicitly, deliberately left `primaryConstructor`'s own `owner = null` unfixed, flagging it by
     name as a future risk.
   - What's unclear: whether SC4 means (a) `primaryConstructor`'s own deliberate `owner = null` gap for a
     GENUINELY nested-class enclosing-type-param shape (this research's own best guess, given Phase 37's own
     explicit forward-flag), or (b) simply re-running the ALREADY-FIXED `EnclosingClassTypeParamBoundShapeAcceptanceTest`
     suite as a regression check in this phase's own closing gate (a much lower-effort reading, consistent
     with "re-verified... not just the roadmap's one named CRTP example"), or (c) something else CONTEXT.md's
     summarization lost.
   - Recommendation: read `ROADMAP.md`'s own Phase 60 section in full (not just the SC4 clause CONTEXT.md
     quotes) as the very first planning step, and if still ambiguous, treat interpretation (a) as the
     substantive deliverable (it is the only one that represents genuinely NEW, unclosed work) while also
     satisfying (b) cheaply (re-running the existing suite costs nothing and directly matches SC4's literal
     "re-verified... in the same closing gate" wording either way).

3. **Does `classParentApply` need any change for the named shapes?**
   - What we know: `classParentApply` handles a class's own `extends Parent` clause (L271-275), not a type
     parameter's own bound. `Sorter`/`Builder`'s named shapes don't extend anything unusual (implicit
     `Object` parent).
   - What's unclear: whether ANY real-world or planner-added fixture combines a self-referencing class-level
     bound WITH an applied generic parent naming the same type parameter (e.g.
     `class Builder<T : Builder<T>> extends SomeBase<T>`) — Pitfall 6 explicitly warns this kind of compound
     shape is exactly how A1FIX-01 grew a 4th call site mid-phase.
   - Recommendation: grep-confirm `classParentApply`'s own call graph doesn't route through the new writer
     for the two named shapes; add it to scope only if a real or synthetic fixture demonstrates it's reached.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5, via Gradle (`./gradlew`) |
| Config file | Root `build.gradle.kts` + per-module `build.gradle.kts` (no dedicated JUnit config file; matrix leg selected via `-PscalaTestVersion=3.3.8` for LTS, default omitted for latest) |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "*FBound*" --tests "*A1ClassLevelFBound*"` |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks` (run once per matrix leg, strictly sequentially, never concurrently — this project's own established discipline for any `kettle-tasty-emitter/src/main` change) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| BOUNDS-02 (class-level, `Sorter`/re-verify) | Kettle's current by-name output for `Sorter<T : Comparable<T>>` still crashes with `Cyclic reference` (Wave 0 RED baseline) | unit/emitter-level acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*A1ClassLevelFBoundShapeAcceptanceTest*"` | ✅ exists, needs flipping post-fix |
| BOUNDS-02 (class-level, native ground truth) | Real dotc's own `Sorter` class-level `TYPEPARAM` shape stays as measured | ground-truth/acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*FBoundGroundTruthTest*"` | ✅ exists (both legs) |
| BOUNDS-02 (class-level, CRTP head-position) | Real dotc's own `Builder<T : Builder<T>>` shape (self-reference in bound HEAD, not just argument) | ground-truth/acceptance | new test, extending `FBoundGroundTruthTest`'s idiom | ❌ Wave 0 — new case needed (see Open Question re: whether required before coding) |
| SC1 (ROADMAP) | `Builder<T : Builder<T>>` compiles, derives, executes on a real JVM without E046 | acceptance, real JVM execution | new `kettle-compiler-plugin`/`kettle-testkit` rung-3 test | ❌ Wave 0 — new test needed |
| SC3 (ROADMAP) | Zero golden-byte movement on every existing non-self-referential `TYPEBOUNDS` fixture | regression/golden-byte audit | `./gradlew :kettle-tasty-emitter:test --rerun-tasks` (diff class/test counts before/after, matching `34.1-02-golden-movement-*.txt`/`37-01-golden-movement-*.txt` precedent) | ✅ existing suite, no new file needed |
| SC4 (ROADMAP) | LENS-01-shaped (or `primaryConstructor`-owner-null-shaped, per Open Question 2) fixture re-verified in the same closing gate | acceptance, plus possibly a new fixture pending Open Question 2 | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --tests "*EnclosingClassTypeParamBound*"` (existing) + a new fixture if Open Question 2 resolves to interpretation (a) | ✅ existing suite; ❌ Wave 0 for any new fixture |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-tasty-emitter:test --tests "*FBound*" --tests "*A1ClassLevel*"` (fast, isolated to the touched module)
- **Per wave merge:** the full 8-target module list above, one matrix leg
- **Phase gate:** full blanket both-legs gate (matches Phase 34.1/37's own precedent for any `kettle-tasty-emitter/src/main` change — no dependency-scoping shortcut for a pickler change)

### Wave 0 Gaps
- [ ] A new ground-truth test case for `class Builder[T <: Builder[T]]` (CRTP head-position self-reference), extending `FBoundGroundTruthTest.kt`'s existing idiom — needed before coding the writer, per Open Question above and Pitfall 7's own explicit instruction.
- [ ] A fresh re-run of `A1ClassLevelFBoundShapeAcceptanceTest` to reconfirm the RED `Cyclic reference` baseline is still current (Pitfall 3's contradictory-KDoc risk).
- [ ] A targeted investigation/fixture resolving Open Question 2 (what SC4's "constructor-level... enclosing class" shape precisely means) before committing to its own regression fixture.
- [ ] A new rung-3 (real derive + real scalac compile + real JVM execute) test for `Builder<T : Builder<T>>`, matching ROADMAP SC1's own literal wording (compile AND execute, not just compile — stronger than `Sorter`'s own current KNOWN-GAP pin, which only asserts compile-failure-with-a-specific-diagnostic).

## Sources

### Primary (HIGH confidence — all read directly from current-mainline files or real dotty source)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — read in full (class KDoc, `pickleClass`, `classParentApply`, `primaryConstructor`, `upperBoundTree`/`upperBoundTreePicked`, `classLevelTypeParam`, `selfAwareConstructorLevelTypeParam`, `identTpt`, `typeRef`, `appliedType`, `requireSupportedReference`, `Patch`/`Picked`/`resolvePatches`/`selfReference`, `defDef`'s type-param labeling).
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/FBoundGroundTruthTest.kt` — read in full; the existing real-scalac ground-truth measurement for `Sorter[T <: Comparable[T]]`.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/A1ClassLevelFBoundShapeAcceptanceTest.kt` — read in full; the current RED pin.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (~L1517-1600, `KTypeParam.map`) — read directly; confirms `CLASS_LEVEL_APPLIED_FBOUND` is still active and over-broad.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt` — read in full; confirms current refuse scope and the stale 162-tag KDoc.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnclosingClassTypeParamBoundRefusalTest.kt`,
  `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnclosingClassTypeParamBoundShapeAcceptanceTest.kt` — read in full; prove the ORIGINAL LENS-01 shape is already fixed and its refuse already removed.
- `.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md` — read in full; the authoritative record of what Phase 37 did and did NOT fix (including the deliberate `primaryConstructor` `owner = null` asymmetry).
- `.planning/milestones/v1.4-phases/34.1-a1-tag-confusion-family-fix/34.1-RESEARCH.md` — read in full; the A1FIX-01 precedent (multi-call-site growth, golden-byte-movement audit methodology, the exact tag-selection mechanism this phase builds on top of).
- `.planning/research/PITFALLS.md` §§ Pitfall 6, 7 — read in full.
- `.planning/research/unsupported-construct-triage.md` §§ A6, A9 — read in full.
- `.planning/REQUIREMENTS.md`, `.planning/phases/60-.../60-CONTEXT.md`, `.planning/phases/59-.../59-*.md` (BOUNDS-02 references) — read in full/grepped.
- Real dotty source, `tasty/src/dotty/tools/tasty/TastyFormat.scala` (fetched at the `3.8.4` tag, matching this project's own pinned `tastyCore` version) — confirmed `TYPEREFsymbol`'s exact grammar (`sym_ASTRef qual_Type`) vs. `TYPEREFdirect`'s (`sym_ASTRef` alone) and `TYPEREFpkg`'s (`fullyQualified_NameRef`).
- `~/.ivy2/cache/org.scala-lang/tasty-core_3/jars/` — confirmed the real `tasty-core_3-3.8.4.jar` (and newer minor releases) are already resolved locally, supporting the version-stability claim in "Standard Stack".

### Secondary (MEDIUM confidence)
- None beyond the above — every claim in this document is grounded in a directly-read project file, a directly-read real dotty source file, or a directly-read cached dependency artifact.

## Metadata

**Confidence breakdown:**
- Call-site/mechanism analysis (what needs to change, why the existing `Picked`/`Patch` infrastructure is the right extension point): HIGH — read verbatim from current mainline, cross-checked against Phase 34.1/37's own precedent and real dotty source.
- The "LENS-01 already fixed" correction to CONTEXT.md: HIGH — read verbatim from current test files and Phase 37's own closing gate evidence, not inferred.
- Whether the CRTP `Builder` head-position shape needs anything beyond the `Sorter` argument-position fix: MEDIUM — reasoned from dotc's general symbol-table/completion model, not independently measured; flagged as the phase's own required ground-truth spike, not asserted as fact.
- SC4's precise intended shape: MEDIUM — best-guess derived from Phase 37's own explicit forward-flag (`primaryConstructor`'s deliberate `owner = null`), not confirmed against ROADMAP.md's own full Phase 60 section text (not in this research's `<files_to_read>` list) — flagged as the planner's own first task to resolve.

**Research date:** 2026-09-28
**Valid until:** Effectively indefinite for the mechanism analysis (point-in-time code reading); should be
re-verified if any other concurrently-executing phase (Phase 59 is confirmed still active per uncommitted
`git status` changes to `IntersectionBoundDispatchAcceptanceTest.kt`/`StdlibComparableAcceptanceTest.kt` at
research time) lands a change to `Scala3TreePickler.kt` or `KotlinToScala3Mapper.kt` before this phase starts
executing.
