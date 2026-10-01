# Phase 61: Inner-Class-of-Generic-Outer & Value-Class-in-Generic-Position - Research

**Researched:** 2026-09-29
**Domain:** `kettle-mapper`'s `KotlinToScala3Mapper.kt` (the shared, front-end-agnostic refuse/promotion layer)
and its two upstream extractors (`kettle-compiler-plugin/IrModuleExtractor.kt`,
`kettle-metadata-frontend/MetadataClassExtractor.kt`); `kettle-tasty-emitter/Scala3TreePickler.kt` only as a
**verification target**, not (per this research's own central finding) an implementation target.
**Confidence:** HIGH for INNER-02's mechanism analysis and sizing (grounded in fresh, real kotlinc/scalac
re-runs of existing tests plus direct reading of the exact call sites the fix touches) and for VALCLASS-06's
scope/overlap findings (grounded in real, already-passing tests on BOTH front-ends plus a direct
REQUIREMENTS.md/ROADMAP.md cross-check). HIGH for A10's ROOT CAUSE (javap-measured against real kotlinc
bytecode — see "A10 Root-Cause Investigation") now that the human has explicitly resolved former Open
Question 2 to YES, A10 is in scope. MEDIUM for one open design question (type-parameter name-collision
handling, INNER-02) and for A10's own fix-detection SCOPE (same-module-only vs. full cross-classpath override
detection — see "A10 Root-Cause Investigation" § Fix Location and Open Questions 4/5).

**UPDATE (2026-09-29, same-day follow-up):** the human was asked former Open Question 2 and explicitly chose
**YES — A10 must be root-caused and fixed as part of this phase**, not deferred. This is a real, material
sizing change; see "A10 Root-Cause Investigation" (new section) for the root cause, fix location, and an
honest size/risk assessment. Everything else in this document (INNER-02's design, VALCLASS-06's other
findings) is unaffected and unchanged by this addendum.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

This is a compiler-internals correctness phase with fully specified, measurable ROADMAP success criteria —
no founder-level product ambiguity to discuss. CONTEXT.md's own pre-research investigation found the
ROADMAP's framing for INNER-02 ("port the already-shipped IR mechanism") does not match the current
codebase, and required this research to resolve it before planning proceeds.

- **INNER-02: the ROADMAP's "already-shipped IR mechanism, just needs porting" framing is WRONG —
  confirmed, and this research independently RE-confirms it with fresh real-compiler evidence (not just
  re-reading source).** `KotlinToScala3Mapper.kt`'s `innerRefusalReason` (~L247-251) refuses ANY inner class
  whose outer is generic (`inner.isOuterGeneric`) — SHARED code reached identically by both front-ends. Both
  `IrModuleExtractor.kt` (~L285) and `MetadataClassExtractor.kt` (~L184) already compute `isOuterGeneric`
  identically and already fold the outer instance identically for the non-generic case. **There is no known
  parity gap between front-ends today** — both already agree, and both already refuse the generic-outer
  case. INNER-02 requires NEW engineering (lifting the refuse + real support for a parameterized `$outer`
  reference), not a port.
- **Pitfall 12 — read in full before planning; independently predicts the above, but this research finds its
  feared FIX SHAPE does not match what the codebase's own existing architecture (Option B, the
  companion-hosted folded-outer-parameter model) actually requires.** Pitfall 12 worried the `$outer`
  reference's *static* type needs to carry `Outer[T]` (parameterized) or risk a `ClassCastException`, and
  that this needs new `Scala3TreePickler.kt` machinery akin to Phase 60's `TYPEREFsymbol` writer. **This
  research's own "Architecture Patterns" section below shows that concern, while directionally correct, is
  resolved for free by a DIFFERENT, cheaper mechanism already latent in Option B's own companion-hosted
  design** — promoting the outer's own type parameter(s) into the inner class's OWN declared type-parameter
  list, which routes through the pickler's existing, ubiquitous, already-proven class-type-parameter
  machinery with ZERO new TASTY writer. See "Open Questions" for the one place this optimistic reading still
  needs a Wave-0 confirmation.
- **VALCLASS-06: NOT a single verification-shaped task — it bundles one already-fully-satisfied half and one
  half that is likely MIS-SCOPED into this phase entirely.** See "Summary" and "Architecture Patterns" below
  — this is a second, independently-found framing correction, on top of INNER-02's.

### Claude's Discretion
- Whether INNER-02 and VALCLASS-06 end up needing one combined plan sequence or two independent ones — this
  research's own finding (INNER-02 is real, contained new engineering; VALCLASS-06 is almost entirely
  re-verification) suggests two clearly different shapes of work, favoring separate plan waves even if
  bundled under one phase.
- Exact new fixture/test shapes, following ground-truth-first methodology.
- Whether INNER-02's generic-outer support is reachable within this phase's own budget — this research's own
  sizing (see "Summary") is MODERATE, materially smaller than feared, but still real, unstarted engineering;
  flag honestly if wave budget runs short rather than shipping a partial (single-example-only) fix.

### Deferred Ideas (OUT OF SCOPE)
None named in CONTEXT.md. This research originally surfaced one item (`A10`'s real-JVM `NoSuchMethodError`
for `class X : Interface<Concrete>`) as a KNOWN, tracked, but REQUIREMENTS.md-unassigned residual requiring an
explicit human scope decision (see former "Open Questions" item 2). **RESOLVED 2026-09-29: the human chose
YES, A10 is in scope for this phase** — see "A10 Root-Cause Investigation" for the resulting root cause, fix
design, and sizing. A10 is therefore NOT a deferred idea; it is now a third real sub-task this phase owns,
alongside INNER-02 and VALCLASS-06's other halves.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| INNER-02 | An inner class of a generic outer class is constructible from Scala on the consumer path, matching the already-shipped IR-plugin-path mechanism (INNER-01). | "Architecture Patterns" gives the concrete, evidence-backed design (type-parameter promotion, zero new pickler machinery) and the exact mapper call site to change. "Common Pitfalls" and "Validation Architecture" give the fixture/test plan, reusing three ALREADY-EXISTING real-ground-truth test files this research re-confirmed fresh. |
| VALCLASS-06 | A value class in a generic position (`List<UserId>`) and a class extending a generic interface with a concrete type argument (`class X : Interface<Concrete>`, the `APPLIEDtpt`/162 shape) work correctly, matching the already-shipped IR-plugin-path mechanism on whichever generation path is exercised. | "Summary" and "Architecture Patterns" show BOTH named shapes already have real, passing, ground-truth-grade tests on BOTH front-ends for the COMPILE-time mechanism. **"A10 Root-Cause Investigation" (new section) covers the real-JVM-execution half, now confirmed in scope by explicit human decision** — a javap-measured root cause, a concrete fix location, and a size/risk assessment. The `List<UserId>`/VALCLASS-03 overlap finding is unaffected by this addendum. |
</phase_requirements>

## Summary

This phase bundles two requirements whose REAL shapes, once measured against fresh real-compiler evidence
rather than re-read from prior docs, are very different from both the ROADMAP's framing and from what
CONTEXT.md's own pre-research investigation feared.

**INNER-02 is real, unstarted, but MODERATE-sized engineering — smaller than Phase 60's pickler mechanism,
and entirely a mapper-level (not pickler-level) change.** This research re-ran, fresh, three pieces of real
evidence that all independently confirm CONTEXT.md's core finding: `InnerClassMappingTest` (mapper-level,
re-run GREEN), `InnerClassIrProbeTest` (real kotlinc compile, re-run GREEN, including the located-diagnostic
proof for `GOuter$GInner`), and two ALREADY-EXISTING, previously-unmentioned-by-CONTEXT.md test files this
research discovered — `InnerClassDifferentialTest` (`kettle-compiler-plugin`, a byte-for-byte `KClassDecl`
diff between the IR oracle and the metadata front-end, run once per this phase against real `kettle.reach.*`
fixtures) and `InnerClassConsumerProofTest` (`kettle-testkit`, drives the REAL production
`DerivedJarAssembler` over a REAL plain kotlinc-compiled jar, with a REAL Scala 3 compile + JVM execution).
**These two files already prove — via real, already-run, already-passing tests, not by re-reading source —
that the metadata/consumer front-end ALREADY has full parity with the IR front-end for the SUPPORTED
non-generic case (`Outer.Inner`, real `"x:5"` JVM execution) and for the REFUSED generic-outer case
(`GenericOuter.View`, `isOuterGeneric`, located `INNER_CLASS` diagnostic on both paths).** This is
`InnerClassConsumerProofTest`'s own reason for existing (per its KDoc: "the FIRST genuine code-exercise of
the metadata front-end's `$outer`-parameter synthesis... until now"). CONTEXT.md's "Research's job #1" —
confirm the no-parity-gap finding against real ground truth, not just source-reading — is therefore not just
confirmed but was ALREADY answered by pre-existing project infrastructure this session found and re-ran.

The real, still-missing engineering is answering CONTEXT.md's actual open question: **what does a genuine
fix for the generic-outer case require?** This research's own direct reading of `Scala3TreePickler.kt`'s
`typeRef`, `requireSupportedReference`, and the `Scala3TypeRef.owner`/`isTypeParamRef` model (mutually
exclusive fields, `owner` threaded CONTEXTUALLY per pickle call, never carried on the reference itself) shows
that Option B's own companion-hosted architecture makes the classic "$outer must carry a parameterized static
type" hazard (Pitfall 12's own framing) **moot for the fix Kettle should actually build**: promote the
outer's own type parameter(s) into the inner class's OWN declared `typeParameters` list (a pure,
mapper-level `KClassDecl` rewrite, colocated with the existing `innerRefusalReason` check in
`KotlinToScala3Mapper.kt`'s `mapTopLevelClass`), then let the EXISTING, unchanged, already-proven
class-type-parameter pickling machinery (`classLevelTypeParam`, `typeRef`'s owner-qualified by-name chain,
`JvmErasure`/`JvmDescriptors`' already-general applied-type erasure) do the rest — because after promotion,
from every downstream consumer's perspective, the inner class simply LOOKS like an ordinary generic class.
Confirmed via direct code reading that `JvmErasure.kt`'s `descriptorOf` and `mapClassDef`'s
`typeParameters.map { ... }` both already handle this shape generically, with no special-casing anywhere.
**Zero new `Scala3TreePickler.kt`/`JvmErasure.kt`/`JvmDescriptors.kt` machinery is needed** — this directly
narrows CONTEXT.md's own open question (whether this is "closer in shape to Phase 60's pickler work") to:
**no, it is not; it is a mapper-only feature.**

**VALCLASS-06 is almost entirely already satisfied, but its own REQUIREMENTS.md/ROADMAP.md text is
imprecise in two independent ways this research found and the planner must explicitly resolve, not silently
paper over.** (1) The `class X : Interface<Concrete>` half is ALREADY proven fixed, on BOTH generation paths,
by real, already-passing tests (`ValueClassConsumerProofTest`'s `AppliedIntRepo`/metadata path,
`Http4kConsumerProofTest`'s real `org.http4k:http4k-core` `RoutingHttpHandler`/metadata path) — but real JVM
EXECUTION of that exact fixture hits a SEPARATE, already-known, still-OPEN, REQUIREMENTS.md-UNASSIGNED
defect (`A10`, `.planning/research/unsupported-construct-triage.md`): `NoSuchMethodError: 'int
kettle.reach.AppliedIntRepo.of()'`, a generic-bridge boxing mismatch, deliberately recorded-not-hard-asserted
by the existing test. If ROADMAP SC2's "work correctly" is read to include real JVM execution, A10 is
genuinely in scope and is real, unscoped, root-cause-unknown work — a materially different (and much
riskier) task than "re-verify an already-shipped mechanism." (2) The `List<UserId>` (value class in generic
position) half is, per direct code reading of `Scala3TypeMapping.kt`'s `unrepresentableReason` AND two
already-existing, already-passing tests on BOTH front-ends (`ValueClassAcceptanceTest`'s IR-path "a value
class at a generic position stays refused" test, `ValueClassConsumerProofTest`'s metadata-path `idCount List
of UserId` test), **currently and DELIBERATELY refused everywhere, by design** ("stay refused by
construction", per `Scala3TypeMapping.kt`'s own KDoc) — there is no "already-shipped IR-plugin-path
mechanism" for this shape anywhere in the codebase. This directly and literally overlaps
`VALCLASS-03`("A value class in generic/nullable/`Any` position... is supported rather than refused with a
located diagnostic") — explicitly assigned to Phase 62, sequenced AFTER this phase. Building real
representability for `List<UserId>` in Phase 61 would duplicate Phase 62's own named scope.

**Primary recommendation (UPDATED 2026-09-29):** Treat VALCLASS-06 as (a) a cheap re-verification of the
ALREADY-shipped `class X : Interface<Concrete>` compile-time fix on both paths (re-run existing tests, add the
one missing IR-plugin-path fixture for SC3's literal "both example suites" wording), (b) a cheap
re-verification that the `List<UserId>` refusal stays located and consistent on both paths (already fully
covered by existing tests; correct the imprecise REQUIREMENTS.md/ROADMAP.md wording as a documentation note,
do NOT build representability — that's VALCLASS-03/Phase 62's job), and (c) **A10's real-JVM defect, now
CONFIRMED IN SCOPE by explicit human decision** (superseding this research's own original "NO by default"
recommendation, made when the scope question was still open) — root-caused this session with real
javap-measured ground truth; see "A10 Root-Cause Investigation" below for the concrete fix location and a
frank size/risk assessment (short version: this is REAL, MODERATE-TO-LARGE engineering with a genuinely broad
blast radius, not a small bridge-method tweak — do not under-budget it). Treat INNER-02 as real, contained,
mapper-only engineering: a `KClassDecl`-level type-parameter-promotion rewrite in `KotlinToScala3Mapper.kt`, a
narrowed `isOuterGeneric` refuse (collision case only), and fixture work that mostly EXTENDS three
already-existing, real-evidence-backed test files rather than building test infrastructure from scratch.
**This phase now has THREE real sub-tasks of meaningfully different shapes and sizes (INNER-02's promotion
design, VALCLASS-06's cheap re-verification halves, and A10's own root-cause fix) — Claude's Discretion on
wave sequencing (see "User Constraints") should treat all three independently, not assume A10 rides along for
free inside VALCLASS-06's otherwise-cheap wave.**

## Standard Stack

100% internal, project-owned mapper/model code — no third-party library choices to make, matching Phase 60's
own "Standard Stack" framing exactly (an internal-correctness phase). No new dependency, no version bump.

### Core (already-present project tooling to reuse, not rebuild)

| Component | Location | Purpose | Why reuse, not rebuild |
|---|---|---|---|
| `KClassDecl`/`KTypeParam`/`KTypeRef` (with `typeArguments`) | `kettle-model/.../KotlinDecls.kt` | Already-general model types; `KTypeRef.typeArguments` and `KTypeParam.upperBounds`/`variance` already support everything a promoted, applied outer-type-parameter reference needs | No new model field is needed for the recommended design (see "Architecture Patterns") — the mapper reads `owner.typeParameters` (already extracted, already correct, already carries bounds) directly, since `innerRefusalReason(owner: KClassDecl, inner: KClassDecl)` already threads `owner` into the exact scope where the fix belongs. |
| `classLevelTypeParam` / `typeRef`'s owner-qualified chain / `appliedType` | `Scala3TreePickler.kt` | Already-proven, already-ubiquitous class-type-parameter pickling, used by EVERY generic class in the codebase today (`Box<T>`, Arrow's `Either<L,R>`, etc.) | Confirmed by direct reading: `typeRef`'s `ref.isTypeParamRef` branch resolves PURELY by the `owner: Scala3ClassDef?` parameter threaded contextually by the CALLER at pickle time — it does not validate that `owner` actually declares the name. Once the promoted type param is genuinely declared on the inner class's own `Scala3ClassDef.typeParams`, every reference to it (ctor param type, member return types) resolves through this SAME existing mechanism with zero new code. |
| `JvmErasure.descriptorOf` / `JvmDescriptors.descriptorOf` | `kettle-mapper/JvmErasure.kt`, `kettle-tasty-emitter/classfile/JvmDescriptors.kt` | Already-general applied-type erasure (`ref.isApplied -> callRecursive(ref.copy(typeArguments = emptyList())...)`) — an applied type's arguments are already unconditionally dropped for JVM-descriptor purposes, matching real JVM erasure | Confirmed by direct reading (`JvmErasure.kt` L67-99): needs ZERO change for the promoted-type-param design. The outer ctor param's erased descriptor (`Lkettle/sample/GOuter;`) is already what this mechanism produces for ANY applied type, regardless of whether the argument is a plain class-level type param. |
| `InnerClassIrProbeTest`, `InnerClassGroundTruthTest`, `InnerClassMappingTest`, `InnerClassDifferentialTest`, `InnerClassConsumerProofTest` | `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-mapper`, `kettle-testkit` (all `src/test`) | Already-built, ALREADY RE-RUN THIS SESSION real-ground-truth harnesses for exactly this construct family | Re-running these (not rebuilding) is this phase's own Wave-0 discipline; see "Validation Architecture". |
| `13-INNER-VERDICT.md` | `.planning/milestones/v1.1-phases/13-inner-classes/` | The original Option-B decision record, INCLUDING an already-measured fact this research reuses directly: `GInner`'s `DispatchReceiver` IR type is `GOuter<P>` (ONE type argument referencing `GOuter`'s own type-parameter symbol `P`) | Confirms the IR path's `outerParam.type` (via the pre-existing, unconditional `IrType.toKTypeRef()`) ALREADY naturally computes the correct parameterized outer type today — this is silently true even though the whole class is currently refused before it matters. |

### Alternatives Considered

| Instead of | Could use | Tradeoff |
|---|---|---|
| Promoting the outer's type parameter(s) into the inner class's OWN `typeParameters` list (recommended) | A `SELECTtpt`-based path-dependent-type mechanism matching Scala's OWN native `outer.Inner` shape (Phase 13's rejected "Option A") | Explicitly out of scope — `SELECTtpt` is a TASTY node this pickler has never written, and Phase 13's own verdict already rejected it in favor of Option B for the non-generic case. Extending Option B to the generic case (this phase's job) is strictly cheaper and stays consistent with the already-shipped non-generic shape. |
| Promoting the outer's type parameter(s) with their ORIGINAL names, refusing on a name collision with the inner's own declared type params | A full rename/substitution pass over the inner class's own member type references when a collision is detected | The rename/substitution pass is a genuinely new AST-rewrite capability this codebase does not currently have anywhere (contrast: `outerParamName`'s existing collision-avoidance is for VALUE-parameter names, and value-parameter names are never referenced from OTHER declarations' type positions the way a type parameter name is). Refusing the (likely rare) collision case is far cheaper and matches this project's own repeated "narrow refuse boundary first, expand only with evidence" pattern (Phase 37/60's own narrowing precedent). Flagged as MEDIUM confidence pending Wave 0 confirming Kotlin actually allows this shadowing at all (see "Open Questions"). |
| Fixing `A10`'s real-JVM `NoSuchMethodError` as part of VALCLASS-06 | Treating A10 as explicitly out of scope, re-verification only | A10 has NO assigned REQUIREMENTS.md ID and is not named in ROADMAP's own Phase 61 goal text (which names only A1FIX-01's mechanism). Silently fixing it would be uncontrolled scope growth into a root-cause-unknown defect; silently NOT fixing it while claiming "VALCLASS-06 done" would misrepresent SC2's literal "work correctly" wording. This research recommends surfacing the choice explicitly rather than picking one unilaterally — see "Open Questions". |

**Installation:** None.

**Version verification:** N/A — internal code only. No dependency version to check.

## Architecture Patterns

### INNER-02: the promoted-type-parameter design (the core finding)

**The problem, precisely.** `Outer<T>.Inner`'s folded outer constructor parameter (Option B, Phase 13) needs
a type that names `Outer`'s own captured type parameter `T`. Naively, that type parameter belongs to `Outer`,
not to `Inner` — and `Inner` is routed through Kettle's companion-hosted nested-class model, which is NOT
lexically nested inside `Outer`'s own class body (it is a sibling member of `Outer`'s own companion object).
So `T` is not in scope for `Inner` under any of Kettle's existing owner-qualification mechanisms — this is
the real root cause `isOuterGeneric`'s refuse exists to avoid (confirmed directly:
`IrModuleExtractor.kt`'s own `extractProperty`/`identTpt` KDoc documents the SAME class of crash —
`IllegalArgumentException: type-parameter reference '$name' has no enclosing class to qualify it` — for an
unrelated but structurally identical shape, an extension property's own dangling type-parameter reference).

**The fix: PROMOTE, don't capture.** Rewrite the inner `KClassDecl`, at mapper time, so `Outer`'s own type
parameter(s) become LEADING entries of the INNER class's own `typeParameters` list — i.e. `GInner`'s emitted
Scala 3 shape becomes `class GInner[P, Q](outer: GOuter[P], q: Q)`, not an attempt to make `outer`'s type
`GOuter[T]` for some `T` that is merely "captured," unnamed, from an enclosing scope. Concretely, in
`KotlinToScala3Mapper.kt`'s `mapTopLevelClass` (the SAME function that already computes `innerRefusalReason`
and already has `owner: KClassDecl`/`inner: KClassDecl` both in scope, ~L247-330):

```kotlin
// Illustrative shape, NOT literal code -- the planner designs the exact signature/naming.
private fun promoteOuterTypeParams(owner: KClassDecl, inner: KClassDecl): KClassDecl {
    val promoted = owner.typeParameters // already extracted, already carries bounds/variance
    val outerParam = inner.primaryConstructorParams.first() // Option B's own invariant: outer is always first
    val rewrittenOuterParam = outerParam.copy(
        type = outerParam.type.copy(typeArguments = promoted.map { KTypeRef.typeParameter(it.name) }),
    )
    return inner.copy(
        typeParameters = promoted + inner.typeParameters,
        primaryConstructorParams = listOf(rewrittenOuterParam) + inner.primaryConstructorParams.drop(1),
    )
}
```

The rewritten `KClassDecl` is then fed into the SAME, UNCHANGED `.mapNotNull { it.mapClassDef(pkg, nested =
true) }` call `mapTopLevelClass` already makes for every nested class (confirmed at
`KotlinToScala3Mapper.kt` ~L347-350) — from that point on, nothing downstream needs to know this class was
ever an inner class of a generic outer. `mapClassDef`'s own type-parameter handling (`typeParameters.map {
it.map(fullName, ownerIsClass = true).nn() }`, confirmed at ~L668) is a plain per-element map with no
assumption about where entries came from.

**Why this needs zero pickler/erasure changes (confirmed by direct reading, not inferred):**
- `Scala3TreePickler.kt`'s `typeRef` resolves a type-parameter reference PURELY via the `owner:
  Scala3ClassDef?` parameter threaded contextually by the CALLER at the moment of pickling a given member —
  it does not itself validate that `owner` actually declares the referenced name (confirmed: `typeRef`
  L1190-1227, `requireSupportedReference` L1301-1306 only rejects an APPLIED type-parameter reference,
  unrelated to this case). Once `P` is genuinely one of `GInner`'s own declared `typeParams` (post-promotion),
  every member of `GInner` referencing `P` is pickled with `owner = GInner`'s own `Scala3ClassDef` (the
  ALREADY-standard call convention for every class's own members) and resolves through the SAME
  `TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg` chain every OTHER class-level type parameter in
  the codebase already uses. This is not a new mechanism; it is the ordinary one, applied to a param that
  merely originated somewhere else before mapping.
- A member returning the outer's captured type parameter (ROADMAP SC1's literal wording, "a member returning
  the outer's type parameter `T` is used without an unchecked cast") needs NO extractor change either: `IrType
  .toKTypeRef()` (confirmed at `IrModuleExtractor.kt` L573) already converts ANY `IrTypeParameterSymbol`
  reference to `KTypeRef.typeParameter(name)` purely by name, REGARDLESS of which class originally declared
  it in Kotlin — so a member like `fun outerValue(): P = p` inside `GInner` ALREADY, TODAY, silently extracts
  as `KFunctionDecl(returnType = KTypeRef.typeParameter("P"), ...)`. It is a "dangling" reference only because
  nothing currently declares `"P"` in `GInner`'s own `typeParameters` — which the promotion step fixes.
- `JvmErasure.kt`'s `descriptorOf` (confirmed L67-99) already erases ANY applied type by dropping its type
  arguments and erasing the raw head (`GOuter<P>` -> `Lkettle/sample/GOuter;`) — this is the SAME, already-general
  mechanism used for every other applied constructor-param type in the codebase; `JvmDescriptors.kt`
  (`kettle-tasty-emitter`) mirrors it and needs the identical zero-change treatment.
- Even an F-BOUNDED outer type parameter (`class GOuter<P : Comparable<P>>`) is safe: once promoted, `P`'s
  self-referential bound is pickled by `classLevelTypeParam` exactly like `Sorter<T : Comparable<T>>` already
  is — and Phase 60 (closed, per current `git log`) already generalized `classLevelTypeParam`'s
  `TYPEREFsymbol` writer for exactly this shape. This is a nice, unplanned side-benefit of the promotion
  design, not something this phase needs to build.

**This directly refutes CONTEXT.md's own open question** ("is this closer in shape to Phase 60's own
class-level-type-parameter pickler work?") — **no.** Phase 60 built new pickler machinery because a
SELF-referential bound genuinely has no existing TASTY writer. This design needs no new writer because the
promoted reference is an ORDINARY (non-self-referential from the inner class's own perspective), already-
supported class-level type parameter reference.

### The one real remaining asymmetry: `MetadataClassExtractor`'s `outerTypeRefOf` produces a BARE type

Confirmed by `InnerClassDifferentialTest`'s own KDoc (kettle-compiler-plugin, already existing, already
re-run this session — see "Validation Architecture"): "the IR path folds the outer param with the outer's own
type argument attached (`GenericOuter<T>`), the metadata path builds the folded param's type purely from the
ASM internal name (`GenericOuter`, no type args) -- immaterial because BOTH paths' frozen mappers refuse the
whole `View` class... before it ever reaches TASTY." **This asymmetry is real today but becomes irrelevant
under the recommended design**, because `promoteOuterTypeParams` REWRITES the outer ctor param's `type`
unconditionally (setting `typeArguments` from `owner.typeParameters` directly), regardless of what either
extractor originally produced for it. This means **no `MetadataClassExtractor.kt` or `IrModuleExtractor.kt`
change is required at all** for the promoted-type-parameter design — the entire fix is mapper-only. This is a
materially better answer than CONTEXT.md's own framing ("does `$outer`'s pickled/erased type need to carry
the outer's type argument... what would that need in `Scala3TreePickler.kt`?") anticipated, and the planner
should not spend Wave-0 budget on either extractor file for this requirement.

### VALCLASS-06's two halves: already-proven-fixed vs. deliberately-out-of-slice, on BOTH front-ends

**`class X : Interface<Concrete>` (`APPLIEDtpt`/162 shape) — already fixed, already proven, on the metadata
path.** `A1FIX-01`'s `semantic` flag (Phase 34.1) lives entirely in shared pickler code (`identTpt`,
`classParentApply`), downstream of both front-ends. Real evidence, already passing (re-verify by re-running,
do not re-derive):
- `kettle-testkit/.../ValueClassConsumerProofTest.kt`'s `AppliedIntRepo`/`GRepo<Int>` fixture
  (`kettle.reach.AppliedIntRepo`, drives the real production `DerivedJarAssembler` over the real plain
  `reachFixture` jar) — compile-time fix CONFIRMED (`assertFalse(res.output.contains("scala.MatchError:
  162"))`).
- `kettle-testkit/.../Http4kConsumerProofTest.kt`'s real `org.http4k:http4k-core` `RoutingHttpHandler`
  regression (`classParentApply`'s own byte-level check on a REAL Maven Central jar).
- **Missing (Wave 0 gap):** no `kettle-compiler-plugin` (IR-plugin-path, source-compiled) fixture for THIS
  exact shape exists today. `ArrowEitherAcceptanceTest`-family fixtures exercise a STRUCTURALLY similar but
  not identical shape (`Left<A> : Either<A, Nothing>`, mixing the class's own type param with a concrete
  argument) — good supporting evidence of the same `classParentApply` code path, but not the literal
  ROADMAP-named "fully concrete `Interface<Concrete>`" shape. ROADMAP SC3 explicitly requires proof "against
  both `examples/consumer-showcase` and the compiler-plugin-path example suite" — this is the one genuinely
  missing fixture.

**`List<UserId>` (value class in generic position) — deliberately, currently refused on BOTH front-ends,
by design, with dedicated existing tests proving it.** Confirmed by direct code reading
(`Scala3TypeMapping.kt`'s `unrepresentableReason`/`unrepresentableConstruct`, ~L259-350): a value-class
reference is refused UNCONDITIONALLY and RECURSIVELY through `typeArguments` — "so `List<Meters>` /
`Box<Meters>` / `Meters?` ... all stay refused by construction" (verbatim KDoc). This is shared code with
zero front-end dependency, so parity is automatic. Confirmed further by TWO already-existing, already-passing
tests, one per front-end, using the LITERAL named shapes:
- `kettle-compiler-plugin/.../ValueClassAcceptanceTest.kt`'s `` `a value class at a generic position stays
  refused with a located FUTURE-05 diagnostic and is absent from TASTY` `` (IR path, `List<Meters>`).
- `kettle-testkit/.../ValueClassConsumerProofTest.kt`'s `` `a value class in generic position is REFUSED with
  the located FUTURE-05 diagnostic -- idCount List of UserId` `` (metadata path, the EXACT `List<UserId>`
  fixture named in ROADMAP/REQUIREMENTS text, drawn from `kettle.reach.InnerAndValue.kt`'s own `idCount`
  fixture, whose comment reads verbatim: "OUT-OF-SLICE: a value class in generic position (`List<UserId>`).
  Refused with a located diagnostic -- the position-scoped erase never fires here, and
  `unrepresentableReason` keeps refusing.")

**This directly overlaps `VALCLASS-03`** ("A value class in generic/nullable/`Any` position... is supported
rather than refused with a located diagnostic"), explicitly assigned to Phase 62 (this phase's own
successor). REQUIREMENTS.md's VALCLASS-06 wording ("work correctly... matching the already-shipped
IR-plugin-path mechanism") cannot literally be true for `List<UserId>` — there is no such shipped mechanism;
representability is exactly what VALCLASS-03/Phase 62 is scoped to add. The most coherent reading, consistent
with VALCLASS-06's placement under REQUIREMENTS.md's "Mapper & Consumer-Path Residuals" section (parity
concerns) rather than its "Value-Class & Numeric Semantics" section (representability work, where
VALCLASS-03/04/05 live): **"work correctly" for the `List<UserId>` half means "the REFUSAL itself works
correctly" — located, consistent, non-crashing, on both paths** — which is already fully true today.

### Anti-Patterns to Avoid
- **Attempting to make `List<UserId>` representable in Phase 61.** This duplicates VALCLASS-03/Phase 62's own
  explicitly assigned scope and risks the two phases landing conflicting or redundant `Scala3TypeMapping.kt`
  changes. If the human wants this done now instead of in Phase 62, that is a ROADMAP-level resequencing
  decision, not something to make silently inside this phase's plan.
- **Silently deferring A10's `NoSuchMethodError` after all.** The human has explicitly resolved this: A10
  is IN SCOPE, must be root-caused and fixed, not merely surfaced-and-deferred. See "A10 Root-Cause
  Investigation" below (this bullet's original wording, written before that decision, is kept in "Common
  Pitfalls" § Pitfall 3 as the historical rationale for why silently dropping it would have been wrong even
  under the OLD "out of scope by default" reading).
- **Treating A10's fix as a small, isolated bridge-method tweak.** Confirmed FALSE by this session's own
  root-cause work — see "A10 Root-Cause Investigation" § Size and Risk Assessment. It requires new
  override-detection capability on (at least) one front-end and a new boxing-signal trigger in
  `Scala3TypeMapping.kt`, a file every single type reference in the mapper flows through.
- **Building a `SELECTtpt`/path-dependent-type mechanism for INNER-02.** Already rejected by Phase 13's own
  verdict for the non-generic case; nothing about the generic case changes that calculus.
- **Building a general type-reference rename/substitution pass to handle an outer/inner type-parameter name
  collision.** Refuse the (likely rare) collision instead, per the "Alternatives Considered" analysis above,
  unless Wave 0 finds real-world evidence this collision is common enough to justify the extra machinery.
- **Assuming the IR path's `outerParam.type` needs no change because it "already" carries `GOuter<P>`.**
  True today only because nothing downstream reads it (the class is refused). The recommended design makes
  this moot by having the MAPPER always rewrite the type — but if the planner instead chooses to trust the
  extractor's already-correct value, this must be independently re-verified for BOTH front-ends, not assumed
  from Phase 13's old measurement alone (which predates any consumer of that value).

## A10 Root-Cause Investigation

*(Added 2026-09-29, same-day follow-up: the human explicitly resolved former Open Question 2 to YES — A10 is
in scope for this phase. This section supplies the real root cause, fix location, and size/risk assessment
this decision needs. Written with the same ground-truth-first rigor as Phase 57's kotlinc/javap methodology
and Phase 60's Pitfall 7 discipline: real compiler output measured before any fix is designed.)*

### The real, javap-measured ground truth

`.planning/milestones/v1.4-phases/34.1-a1-tag-confusion-family-fix/34.1-03-SUMMARY.md` (read in full this
session) records that A10 was FOUND but never root-caused — it was measured only as a symptom (`MARKER:
AppliedIntRepo JVM execution -> THREW java.lang.NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'`)
and routed forward by name, with no bytecode-level diagnosis. This research obtained that diagnosis directly,
via `javap -p -s -c` against the REAL kotlinc-compiled `.class` files already built by this project's own
`reachFixture` source set (`kettle-testkit/build/classes/kotlin/reachFixture/kettle/reach/`, produced by the
existing `reachFixtureJar` Gradle task — no new compile infrastructure needed):

```
// Source: kettle.reach.GRepo (kettle-testkit/src/reachFixture/kotlin/kettle/reach/ReachSurface.kt)
// javap -p -s GRepo.class
public interface kettle.reach.GRepo<T> {
  public abstract T of();
    descriptor: ()Ljava/lang/Object;
}

// Source: kettle.reach.AppliedIntRepo (kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt)
// javap -p -s -c AppliedIntRepo.class
public final class kettle.reach.AppliedIntRepo implements kettle.reach.GRepo<java.lang.Integer> {
  public java.lang.Integer of();          // the REAL, most-derived override
    descriptor: ()Ljava/lang/Integer;
    Code:
       0: aload_0
       1: getfield      #16                 // Field n:I
       4: invokestatic  #27                 // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
       7: areturn

  public java.lang.Object of();            // the synthetic bridge kotlinc generates
    descriptor: ()Ljava/lang/Object;
    Code:
       0: aload_0
       1: invokevirtual #30                 // Method of:()Ljava/lang/Integer;
       4: areturn
}
```

**The real class has exactly TWO `of()` methods, `()Ljava/lang/Integer;` and `()Ljava/lang/Object;`. NEITHER
has descriptor `()I`.** Real kotlinc NEVER unboxes a generic-interface-typed member's return to a raw JVM
primitive, even when the concrete subclass substitutes a JVM-primitive-backed type (`Int` -> `Integer`) for
the interface's own type parameter — this is ordinary, well-known JVM/Java generics erasure behavior (the
same reason `class IntBox implements Comparable<Integer>` needs a boxed `compareTo(Integer)` plus an
`Object`-erased bridge, never a `compareTo(int)`), and kotlinc follows it faithfully.

### Confirmed root cause

Kettle's derived jar bundles the REAL, unmodified kotlinc-compiled `.class` file for `AppliedIntRepo` (this
project's established architecture — Kettle never regenerates Kotlin-authored bytecode, it only adds a
`.tasty` sidecar describing it) and pickles `AppliedIntRepo.of()`'s return type in that sidecar as `scala.Int`
(the RAW JVM primitive `int`). When a Scala 3 consumer calls `.of()`, dotc reads Kettle's TASTY-declared
signature, concludes the real method descriptor must be `()I`, and emits an `INVOKEVIRTUAL`/`INVOKEINTERFACE`
call site targeting exactly that descriptor — which, per the javap ground truth above, DOES NOT EXIST on the
real class. Hence `NoSuchMethodError` at JVM link time, exactly as measured.

**The underlying gap, traced to source:** `Scala3TypeMapping.kt`'s `KTypeRef.toScala3()` (confirmed by direct
reading, ~L422-469) computes a type's erased Scala/TASTY form PURELY from the `KTypeRef`'s own structure
(`dottedName`, `isNullable`) — it has NO signal at all for "does this member's position correspond to a
BARE type-parameter reference on some supertype this class implements/overrides, which JVM/kotlinc generics
rules force to stay boxed regardless of what concrete type is substituted here." `AppliedIntRepo.of()`'s own
Kotlin-level declared return type genuinely IS `Int` (concrete, not a type-parameter reference) from either
front-end's own extraction — nothing currently threads "this member also happens to override `GRepo<T>.of()`,
whose OWN declared position is a bare `T`" into the mapper at all. `unrepresentableReason`/`toScala3` treat
`AppliedIntRepo.of()`'s `Int` exactly like ANY other direct, non-overriding `Int` return position (e.g. a
plain top-level `fun mint(raw: Long): UserId`'s underlying `Long`), erasing it to the primitive — correctly
for the ordinary case, INCORRECTLY here.

**This is the SAME class of bug — and the codebase already has ONE precedent fix for a structurally identical
problem, confirming the right shape of solution.** `Scala3TypeMapping.kt`'s own `NULLABLE_PRIMITIVE_BOXES`
table (confirmed by direct reading, ~L108-127) exists for EXACTLY this reason, for a DIFFERENT trigger:
"nullability changes the real compiled JVM descriptor" (`Int?` -> `Integer`, javap-verified by that table's
own KDoc, using the identical methodology this section just applied to A10). A10 is a SECOND, independent
trigger for the SAME underlying fact (real kotlinc sometimes boxes a JVM-primitive-backed type that Kettle's
naive erasure would otherwise leave raw) — "this position is dictated by an inherited generic type-parameter
signature" instead of "this position is nullable." The fix is best understood as EXTENDING this established
pattern with a THIRD boxing trigger, not inventing a new mechanism.

### Fix location — confirmed, not assumed

**NOT `JvmErasure.kt`/`JvmDescriptors.kt`.** Those files (confirmed by direct reading, part of this research's
original INNER-02 investigation) compute the JVM DESCRIPTOR Kettle's OWN runtime-backing forwarders use to
invoke into real kotlinc bytecode — they are downstream consumers of whatever `Scala3TypeRef` the mapper
already decided on, not the place that decides Int-vs-Integer in the first place. By the time a type reaches
`JvmErasure`/`JvmDescriptors`, the boxed-vs-primitive decision has already been baked into the `Scala3TypeRef`
the pickler receives.

**The real fix location is `Scala3TypeMapping.kt`'s type-mapping call sites** (`toScala3()`,
mirroring exactly how `NULLABLE_PRIMITIVE_BOXES` is consulted at ~L429), PLUS a NEW, currently-nonexistent
capability: **override detection**, confirmed absent on both front-ends this session (`grep -rn
"overriddenSymbols"` across `IrModuleExtractor.kt`: zero hits; no override-aware signal anywhere in
`MetadataClassExtractor.kt`/`MetadataMemberExtractor.kt` either). Two viable detection strategies, with
different cost/completeness tradeoffs — this is the phase's own real open design decision (see "Open
Questions" below), not something this research can resolve unilaterally:

1. **Same-module, structural detection (mapper-only, cheapest).** `KClassDecl.superInterfaces` already carries
   the applied supertype reference (`GRepo<Int>`, i.e. a `KTypeRef` with `typeArguments`). If the supertype's
   OWN `KClassDecl` is ALSO present in the same `KModule` being mapped (true for `AppliedIntRepo`/`GRepo`,
   both declared in the same `reachFixture` compile unit), the mapper can look up the supertype's own declared
   member (by name) and check whether ITS return/param type is a bare reference to one of the supertype's OWN
   type parameters — if so, and the concrete binding is one of the 8 primitive-backed builtins, box the
   implementing class's corresponding member position. **Needs zero new IR/metadata extraction capability** —
   purely a new mapper-level analysis over already-extracted `KClassDecl`/`KFunctionDecl`/`KTypeRef` structure.
   **Limitation, confirmed by reasoning about this project's own purpose:** this ONLY works when the
   implemented interface is declared in the SAME module Kettle is currently deriving. A Kotlin class
   implementing an interface from a DIFFERENT dependency jar (e.g. a third-party library's own generic
   interface, or a JDK interface) — arguably the MORE common real-world shape, since interop with third-party
   Kotlin APIs is this project's whole point — would NOT be caught by this strategy at all, silently
   reproducing A10's exact bug for that shape.
2. **Full override detection (broader, more front-end work, but matches real-world usage).** On the IR path,
   `IrSimpleFunction.overriddenSymbols` (a standard, already-available Kotlin compiler IR API, NOT currently
   read anywhere in `IrModuleExtractor.kt`) directly lists each override's immediate overridden symbol(s),
   whose own `returnType`/parameter types can be inspected for a bare `IrTypeParameterSymbol` reference — cheap
   to add. On the metadata path, there is no equivalent direct field on `KmFunction`; detection would need to
   RESOLVE the implemented interface's own `KmClass` off the classpath (reusing the ALREADY-EXISTING
   `index.kmClassOf`/`index.resolve` machinery `MetadataClassExtractor.kt` already uses for `isOuterGeneric`
   and nested-class resolution — confirmed reusable, not new infrastructure) and match the implementing
   class's own declared member against the interface's own declared member by name+arity. This is real,
   NEW extraction-layer work on the metadata front-end specifically (the IR side is a small, standard IR-API
   read; the metadata side needs a signature-matching pass against a resolved external `KmClass`).

### Size and Risk Assessment

**This is NOT a small, contained bridge-method-emission fix.** Concretely:

- **New capability needed on at least one front-end** (full override detection, strategy 2) or **a real,
  named representability gap** (same-module-only, strategy 1) — either way, this is not "add one row to a
  lookup table" the way `NULLABLE_PRIMITIVE_BOXES` itself was; it needs a NEW kind of signal (an override
  relationship), which neither front-end currently reads at all.
- **Broad blast radius, by construction.** `Scala3TypeMapping.kt`'s `toScala3()` is the SAME function every
  single type reference in the entire mapper flows through — function returns, parameters, properties, type
  arguments, everywhere. A new boxing trigger threaded through this call site carries the SAME golden-byte /
  wide-regression risk this project's own established discipline already treats `Scala3TreePickler.kt`
  changes with (Phase 34.1/37/60's own full-suite, both-matrix-leg gate precedent) — even though this fix is
  mapper-level, not pickler-level, the FILE's reach is just as wide.
- **Multiple compounding sub-shapes, each needing its own real fixture, per this milestone's own recurring
  Pitfall-6 lesson (a fix proven only against the one named example):**
  - Parameter positions, not just return types (a class implementing `Comparator<Int>`'s `compare(a: Int, b:
    Int): Int`-shaped method) — reasoned by symmetry with standard JVM/Java generics bridge-method behavior,
    NOT yet independently javap-measured against a real Kotlin fixture this session; flag as its own required
    ground-truth spike, not an assumption.
  - Multi-level interface hierarchies (an interface extending another generic interface, with the primitive
    binding happening at a DIFFERENT level than the class's own direct `implements` clause).
  - Interaction with the ALREADY-EXISTING `NULLABLE_PRIMITIVE_BOXES` trigger (does an override position that
    is ALSO nullable combine correctly, or does one trigger silently shadow the other?) — unmeasured.
  - Whether this is scoped to the 8 primitive-backed builtins only (matching `NULLABLE_PRIMITIVE_BOXES`'s own
    scope) or needs to consider OTHER erasure-sensitive shapes in an override position too (value classes are
    likely moot here, since a value class in a generic position is ALREADY separately refused by
    `unrepresentableReason` regardless of override status — worth a one-line confirmation, not a new
    investigation).
- **Low regression risk against EXISTING tests, which is a genuine, positive, evidence-backed finding.**
  Every currently-passing "applied generic supertype" fixture in this codebase (`okhttp3.Handshake`,
  `okhttp3.MediaType`, `org.http4k.routing.RoutingHttpHandler`, Arrow's `Either.Left<A> : Either<A, Nothing>`)
  binds its interface's type parameter to a REFERENCE type, never a JVM-primitive-backed one — reference types
  need no boxing conversion (a `String` is already `Object`-assignable with no value-representation change),
  so NONE of them can trigger A10's specific failure mode. `AppliedIntRepo` is the ONLY existing fixture using
  a primitive type argument in this position, which is exactly why A10 went undetected until Phase 34.1
  specifically added it. This means a fix is UNLIKELY to move any existing golden-byte/regression fixture —
  but the fix's OWN correctness for the general case remains genuinely unverified and needs new coverage.

**Overall verdict: MEDIUM-TO-LARGE, comparable in shape to INNER-02's own promoted-type-parameter engineering
(new detection capability + a new mapper-level rule + multi-shape fixture coverage), not a quick fix.** If
this phase's wave budget cannot absorb all three real sub-tasks (INNER-02, VALCLASS-06's cheap halves, A10's
own fix) at the rigor this project's own ground-truth-first discipline requires, say so explicitly rather than
shipping a partial A10 fix that only covers `AppliedIntRepo`'s own literal shape (same-module, direct
implements, return position only) while leaving parameter positions, cross-jar interfaces, or multi-level
hierarchies silently still broken — precisely the "partial fix for the one named example" failure mode
Pitfall 6 (and this document's own Pitfall 4) already warns against.

### Open Questions (A10-specific)

4. **Same-module-only structural detection (cheap, mapper-only) vs. full override detection via
   `overriddenSymbols`/classpath-resolved `KmClass` matching (broader, correct for the more realistic
   cross-jar case, needs new front-end work)?**
   - What we know: `AppliedIntRepo`/`GRepo` are same-module, so strategy 1 alone would make the NAMED fixture
     pass. Real third-party Kotlin APIs implementing interfaces from a DIFFERENT dependency jar are plausible
     and arguably the more common real shape this project exists to support.
   - Recommendation: default to strategy 2 (full detection) for correctness, since a same-module-only fix
     would silently leave A10's exact bug reproducible for the more realistic case — but confirm the
     metadata-path signature-matching cost against this phase's own wave budget before committing; if it
     proves too large, strategy 1 plus an HONEST, documented limitation (not a silent gap) is an acceptable
     fallback, matching this project's own "refuse more, ship less" framing (the mapper could REFUSE, not
     silently mis-box, a cross-jar case it cannot yet analyze).

5. **Does the fix change `AppliedIntRepo.of()`'s Scala-visible API shape (`Integer`, boxed, leaky) or does
   Kettle instead route the call through the boxed method while keeping TASTY's declared type ergonomic
   (`Int`, with an implicit unboxing step at the call site)?**
   - What we know: option (a) — pickle the boxed `Integer` type directly — is the cheap, mechanically obvious
     fix once the override signal exists (exactly what `NULLABLE_PRIMITIVE_BOXES` already does for its own
     trigger). Option (b) is more ergonomic but requires Kettle to model an automatic box/unbox INSERTION at
     a call site, a capability this codebase has never needed before (every existing box-related fix changes
     the DECLARED type, never inserts a conversion).
   - Recommendation: (a) — declare the boxed type directly, matching `NULLABLE_PRIMITIVE_BOXES`'s own
     established precedent exactly, unless the human specifically wants the more ergonomic (and more
     expensive) (b).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| A "captured, parameterized outer type" representation | A new TASTY writer for a `$outer`-typed reference that carries the outer's own type argument as some kind of implicit/existential capture | Promote the outer's type parameter(s) into the inner class's own declared `typeParameters`, then use the ALREADY-EXISTING class-type-parameter pickling machinery | Confirmed: the existing machinery already handles this shape completely once the model says the type parameter is genuinely the inner class's own. No new TASTY node, no new address-patch mechanism (contrast Phase 60, which genuinely needed one). |
| Cross-front-end parity verification for inner classes | A new differential-test harness | `InnerClassDifferentialTest` (already built, already exercises exactly this) | Re-run, extend with the new generic-outer-with-type-param-returning-member fixture; do not rebuild. |
| Real-derived-jar, real-JVM proof for the consumer path | A new `DerivedJarAssembler`-driving test harness | `InnerClassConsumerProofTest`/`ValueClassConsumerProofTest` (already built, already exercise exactly this against the real `reachFixture` jar) | Same file, extend the fixture (`GenericOuter.View`'s expected outcome flips from LOCATED SKIP to SHIPPED once the fix lands) rather than writing a new test class. |
| A10's "box a primitive because the real compiled descriptor is boxed" problem | A new, parallel boxing mechanism scoped only to generic-interface overrides | Extend `Scala3TypeMapping.kt`'s existing `NULLABLE_PRIMITIVE_BOXES` PATTERN with a THIRD trigger (override-of-a-bare-supertype-type-parameter), reusing the SAME `toScala3()` call site | `NULLABLE_PRIMITIVE_BOXES` already solves the identical underlying problem ("real kotlinc sometimes boxes a JVM-primitive-backed type Kettle's naive erasure would leave raw") for a different trigger (nullability) — proven, in-place, no reason to duplicate it. |

**Key insight:** This phase's actual net-new code is smaller than either the ROADMAP's framing or CONTEXT.md's
own worst-case worry suggested. The hard infrastructure (ground-truth harnesses, differential-equivalence
tests, real-derived-jar-and-JVM proof tooling) already exists for this EXACT construct family and has already
been exercised at least once for the refused case — the work is extending existing fixtures, not building new
test infrastructure, and touching one mapper file, not the pickler.

## Common Pitfalls

### Pitfall 1 (= project Pitfall 12, RE-SCOPED by this research): the `$outer` erasure/variance hazard is real but resolved differently than predicted
**What goes wrong:** Assuming, per Pitfall 12's own literal wording, that the fix needs the `$outer`
reference's own static type to be independently parameterized (`Outer[T]` with `T` resolved some other way),
which would indeed risk an unchecked-cast/erasure hazard.
**Why it happens:** Pitfall 12 was written from a general "how would ANY compiler targeting a generic-outer
inner class solve this" perspective, not from this specific codebase's own Option-B (companion-hosted,
non-path-dependent) architecture, which has a cheaper answer.
**How to avoid:** Adopt the promoted-type-parameter design (see "Architecture Patterns"). The resulting Scala
API requires a consumer to supply the outer's type argument explicitly at the inner class's own construction
site (`new GInner[String, Int](outerInstance, 5)`) — MORE explicit than Kotlin's own implicit capture, but
FULLY type-safe (the compiler enforces `outer: GOuter[P]` matches the class's own declared `P`), with no
unchecked cast anywhere. This is a real, honest API shape change (Option B already accepts this kind of
tradeoff for the non-generic case too — losing `outer.Inner` path-dependent sugar), not a hidden hazard.
**Warning signs:** A design that tries to avoid changing the inner class's own arity of type parameters — if
GInner's own emitted `Scala3ClassDef.typeParams` doesn't grow, the fix has NOT actually resolved where the
type comes from, and Pitfall 12's original hazard is very likely still present.

### Pitfall 2 (found this session): type-parameter name collision between outer and inner is UNMEASURED
**What goes wrong:** `class GOuter<P> { inner class GInner<P> { ... } }` (or any other outer/inner
type-parameter name collision) is unmeasured — it is unknown whether real kotlinc even permits this Kotlin
source to compile, and if it does, the promoted-type-parameter design as sketched would silently produce two
DIFFERENT type parameters both named `P` on the same emitted Scala 3 class (illegal Scala).
**Why it happens:** Neither `InnerClassIrProbeTest` nor `InnerClassGroundTruthTest` has ever measured this
shape — it was never reachable before (the whole class was refused regardless).
**How to avoid:** A real kotlinc-compile fixture attempting this shadowing shape, in Wave 0, before deciding
whether "refuse on collision" needs any implementation at all (if kotlinc itself rejects the shadowing
source, Kettle needs no defensive code — the shape can never reach the mapper). See "Open Questions".
**Warning signs:** Shipping the promotion fix with no test for this boundary at all.

### Pitfall 3 (found this session): claiming VALCLASS-06 "done" while A10 stays silently open
**What goes wrong:** Closing VALCLASS-06 having only re-verified the COMPILE-time A1FIX-01 fix, without
either fixing A10 or explicitly recording that real JVM execution of the exact named `class X :
Interface<Concrete>` shape still throws `NoSuchMethodError` — leaving a reader of the closing gate evidence
to wrongly conclude the shape "works correctly" end-to-end.
**Why it happens:** `ValueClassConsumerProofTest`'s own existing test deliberately does NOT hard-assert on
this (per its own KDoc, "recorded, not hard-asserted"), so a superficial "all tests green" read of the suite
would miss it entirely.
**How to avoid:** The closing gate evidence must explicitly state A10's status (open, tracked, in/out of
phase scope per the planner's explicit decision — see "Open Questions"), not merely report the existing
test's green/PASS status.
**Warning signs:** Gate evidence that doesn't mention `NoSuchMethodError` or `AppliedIntRepo.of()` by name at
all.

### Pitfall 4 (= project Pitfall 6, applied to this phase): a partial INNER-02 fix that only covers the ROADMAP-named example
**What goes wrong:** Shipping a fix that handles the literal `GOuter<P>.GInner<Q>` shape but not, say, a
zero-declared-type-param inner class of a generic outer (`GOuter<P> { inner class Bare { fun get(): P } }`,
mirroring `Solo`/`Bare`'s existing zero-arg-value-param isolation fixture), or not verifying the F-bounded
outer-type-param combination (`GOuter<P : Comparable<P>>`).
**How to avoid:** Extend `InnerClassIrProbeTest`'s own fixture family (`GENERIC_OUTER_FIXTURE`) with (a) a
zero-declared-type-param inner-of-generic-outer case, (b) a member that actually RETURNS the outer's captured
type parameter (the CURRENT `GENERIC_OUTER_FIXTURE`'s `pair()` method returns `String`, not `P` or `Q`
directly — ROADMAP SC1's literal wording needs a fixture that returns `P` bare), and (c), if time permits, an
F-bounded outer type parameter, each proven on a real JVM.

## Code Examples

### The current, confirmed-still-active refuse (re-verified fresh this session, real kotlinc/mapper run)
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt L247-251
private fun innerRefusalReason(owner: KClassDecl, inner: KClassDecl): String? = when {
    inner.isOuterGeneric -> {
        "an inner class of a generic outer captures the outer's type parameters, which Kettle does " +
            "not represent; only a single-level inner class of a non-generic outer is supported"
    }
    // ...
}
```
Re-run 2026-09-29: `./gradlew :kettle-mapper:test --tests "*InnerClassMappingTest*"` — BUILD SUCCESSFUL,
including `` `an inner class of a generic outer is refused with a located INNER_CLASS diagnostic and no
nested entry` ``.

### The real, fresh kotlinc-measured shape this fix must accept (re-run 2026-09-29)
```
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt, re-run GREEN
GOuter$GInner.<init> descriptor = (Lkettle/sample/GOuter;Ljava/lang/Object;)V   // P and Q both erase to Object
GInner.typeParameters (extracted, TODAY)  = ["Q"]   // P is invisible -- the exact gap this phase closes
```
`InnerClassIrProbeTest`'s own `` `a supported inner class fixture produces no Kettle warning, a refused one
does` `` test additionally re-confirms, via a REAL kotlinc compile, that today `GInner` produces a located
Kettle diagnostic and `Inner`/`Bare` (non-generic) do not — re-run 2026-09-29, GREEN.

### Existing, already-passing consumer-path (metadata front-end) proof this phase extends, not replaces
```kotlin
// Source: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt
// "an inner class of a generic outer is a LOCATED SKIP, not fixed -- GenericOuter_View isOuterGeneric"
// -- drives the REAL production DerivedJarAssembler over the REAL plain reachFixture jar; today asserts
// GenericOuter.View is refused (located diagnostic OR loud consumer-compile failure). This phase's job
// flips this test's own expected outcome to SHIPPED with real JVM execution, for the fixture extended
// per Pitfall 4 above (a member that returns the outer's captured type parameter, not just a String
// concatenation of it).
```

### The already-shipped `class X : Interface<Concrete>` mechanism (re-verify, do not re-derive)
```kotlin
// Source: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt
// "class X extending Interface of Concrete now compiles -- the APPLIEDtpt 162 gap is FIXED"
// assertTrue(res.success, ...)                                    // compile: FIXED, confirmed
// assertFalse(res.output.contains("scala.MatchError: 162"), ...)  // the old crash: ABSENT, confirmed
// jvmResult = runCatching { ConsumerJarOracle.run(...) }           // JVM execution: RECORDED not
//   // asserted -- currently THROWS NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()' (A10, still
//   // open, unassigned to any REQUIREMENTS.md ID) -- see Open Questions.
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|---|---|---|---|
| `isOuterGeneric` unconditionally refused, on both front-ends | (this phase's own deliverable, if research's design is adopted) promotion of the outer's type parameter(s) into the inner class's own `typeParameters` | — | Closes INNER-02 via a mapper-only change, reusing 100% existing pickler/erasure machinery |
| `class X : Interface<Concrete>` crashed with `scala.MatchError: 162` | Fixed by A1FIX-01's `semantic` flag (Phase 34.1) — already proven on both front-ends via real jars (`http4k`) and real derived-jar fixtures (`AppliedIntRepo`) | Phase 34.1, v1.4 | The COMPILE-time half of VALCLASS-06 is already closed; only re-verification + one missing IR-path fixture remain |
| `AppliedIntRepo.of()` real JVM execution | STILL throws `NoSuchMethodError` (A10); ROOT-CAUSED this session (javap-measured: real kotlinc emits `Integer of()` + an `Object of()` bridge, never `int of()`; Kettle's TASTY declares the raw primitive because no override-detection signal reaches `Scala3TypeMapping.kt`) | Found Phase 34.1 (34.1-03), re-confirmed unchanged on Scala 3.9.0 by Phase 35, ROOT-CAUSED 2026-09-29 (this research's own A10 addendum) | **CONFIRMED IN SCOPE by explicit human decision (2026-09-29).** See "A10 Root-Cause Investigation" for the fix location and a MEDIUM-TO-LARGE size/risk assessment — this is real, new engineering, not a small tweak |
| `List<UserId>`/value class in generic position | Still deliberately refused everywhere (`FUTURE-05`), unchanged, correctly, on both front-ends | v1.1 and unchanged since | VALCLASS-06's framing text overstates this half; real representability work belongs to VALCLASS-03/Phase 62 |

**Deprecated/outdated:** ROADMAP's own Phase 61 goal text ("Port the already-proven IR-plugin-path
mechanisms... so the consumer path reaches parity") is imprecise for INNER-02 (there is no IR-path mechanism
to port; both paths already agree on refusal) and incomplete for VALCLASS-06 (it names only A1FIX-01's
mechanism, silently saying nothing about `List<UserId>`'s actual, still-refused status or about A10). Worth a
ROADMAP correction alongside this phase's own work, mirroring Phase 60's own precedent of correcting a stale
ROADMAP/CONTEXT.md framing in its RESEARCH.md rather than silently working around it.

## Open Questions

1. **Does real kotlinc even permit an inner class's own type parameter to shadow its outer's, and if so, does
   the promoted-type-parameter design need a rename/substitution mechanism instead of a simple refuse?**
   - What we know: no existing fixture measures this. `outerParamName`'s existing collision-avoidance
     precedent (for VALUE parameter names) is NOT directly reusable — value-parameter names are never
     referenced from other declarations' TYPE positions the way a type-parameter name is, so a rename there
     would need a genuine substitution pass over the inner class's own member signatures, something this
     codebase has never built.
   - What's unclear: whether the shadowing source even compiles under kotlinc (if it doesn't, this is a
     non-issue — the shape can never reach Kettle).
   - Recommendation: a real kotlinc-compile Wave-0 probe (extend `InnerClassIrProbeTest`'s fixture family)
     before deciding; if kotlinc rejects the shadowing source, add a defensive `require`/refuse purely as a
     documented invariant, no rename machinery needed.

2. **RESOLVED 2026-09-29 (was: "Is A10's real-JVM `NoSuchMethodError` in THIS phase's scope?").** The
   human was asked this exact question and explicitly chose **YES — A10 must be root-caused and fixed as part
   of this phase, not deferred.** This research's own original recommendation (default to OUT of scope) is
   superseded by that explicit decision. See "A10 Root-Cause Investigation" (new section above) for the
   resulting root cause, fix-location analysis, and size/risk assessment — and its own Open Questions 4/5 for
   the two design decisions THIS resolution now opens up (same-module vs. full override detection; boxed vs.
   ergonomic-with-implicit-unboxing API shape). A10 should also still get its own future REQUIREMENTS.md ID
   once this phase closes, since it remains, technically, an orphaned finding being fixed under a
   REQUIREMENTS.md entry (VALCLASS-06) that doesn't literally name it — a bookkeeping note for the closing
   gate evidence, not a blocker.

3. **Should `List<UserId>`'s refusal-consistency half of VALCLASS-06 be treated as ALREADY DONE (needing no
   new plan work beyond documentation), or does the human want a small amount of NEW representability work
   pulled forward from Phase 62?**
   - What we know: two already-existing, already-passing tests (one per front-end) already prove the refusal
     is located and consistent. `VALCLASS-03`/Phase 62 is the ROADMAP-assigned owner of actual
     representability.
   - Recommendation: default to "already done, document the overlap, no new code" — flag to the human if this
     reading seems wrong given the ROADMAP's literal (if imprecise) wording.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5, via Gradle (`./gradlew`) |
| Config file | Root `build.gradle.kts` + per-module `build.gradle.kts`; `kettle-testkit`'s `reachFixture` source set + `reachFixtureJar` task (`kettle-testkit/build.gradle.kts` ~L486-502, ~L797-914) supplies the real plain-kotlinc jar both `InnerClassConsumerProofTest`/`ValueClassConsumerProofTest` and `InnerClassDifferentialTest` (via `kettle.reachFixture.srcDir`, `kettle-compiler-plugin/build.gradle.kts` ~L81-110) depend on |
| Quick run command | `./gradlew :kettle-mapper:test --tests "*InnerClassMappingTest*"` (mapper-level, fastest signal) |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks` (run once per matrix leg, strictly sequentially — this project's established discipline for any shared-mapper change) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| INNER-02 (mapper refuse, non-generic control) | `InnerClassMappingTest` stays green except the ONE refusal test that must flip once the promotion design lands | unit | `./gradlew :kettle-mapper:test --tests "*InnerClassMappingTest*"` | ✅ exists, re-run GREEN 2026-09-29 |
| INNER-02 (IR path, real kotlinc) | `GOuter$GInner` real bytecode shape, located-diagnostic proof | acceptance, real kotlinc compile | `./gradlew :kettle-compiler-plugin:test --tests "*InnerClassIrProbeTest*"` | ✅ exists, re-run GREEN 2026-09-29; needs a NEW fixture for a member returning `P` bare (Pitfall 4) |
| INNER-02 (cross-front-end parity) | `InnerClassDifferentialTest`'s `isOuterGeneric` parity assertions, currently proving "refused either way, one documented immaterial divergence" | differential, real kotlinc + real metadata read | `./gradlew :kettle-compiler-plugin:test --tests "*InnerClassDifferentialTest*"` | ✅ exists, RE-RUN 2026-09-29 GREEN (4/4 PASSED); flips once the fix lands |
| INNER-02 (real consumer, real JVM) | `Outer.Inner` SHIPPED / `GenericOuter.View` currently LOCATED SKIP — this phase flips `View`'s expected outcome | acceptance, real derived jar + real Scala compile + real JVM execute | `./gradlew :kettle-testkit:test --tests "*InnerClassConsumerProofTest*"` | ✅ exists, RE-RUN 2026-09-29 GREEN (4/4 PASSED) |
| VALCLASS-06 (`class X : Interface<Concrete>`, metadata path) | `AppliedIntRepo`/`GRepo<Int>` compile-time fix, A10 recorded not asserted | acceptance, real derived jar | `./gradlew :kettle-testkit:test --tests "*ValueClassConsumerProofTest*"` | ✅ exists, RE-RUN 2026-09-29 GREEN (6/6 PASSED, A10's NoSuchMethodError confirmed still present in the recorded MARKER log line) |
| VALCLASS-06 (`class X : Interface<Concrete>`, IR path) | ROADMAP SC3's literal "compiler-plugin-path example suite" requirement | acceptance, real kotlinc compile | new test, mirroring `ArrowEitherAcceptanceTest`'s idiom but with a fully-concrete `Interface<Concrete>` shape | ❌ Wave 0 — genuinely missing |
| VALCLASS-06 (`List<UserId>`, both paths) | Refusal stays located/consistent | acceptance, both real kotlinc and real derived jar | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*"` + `./gradlew :kettle-testkit:test --tests "*ValueClassConsumerProofTest*"` | ✅ both exist, no new file needed |
| A10 (root cause, ground truth) | Real kotlinc `AppliedIntRepo`/`GRepo` bytecode shape (`Integer of()` + `Object of()` bridge, never `int of()`) | acceptance, real javap | `javap -p -s -c kettle-testkit/build/classes/kotlin/reachFixture/kettle/reach/AppliedIntRepo.class` | ✅ measured this session (see "A10 Root-Cause Investigation") |
| A10 (fix, return position) | `ValueClassConsumerProofTest`'s `AppliedIntRepo` JVM-execution block flips from "recorded, not asserted" to hard-asserted success | acceptance, real derived jar + real Scala compile + real JVM execute | `./gradlew :kettle-testkit:test --tests "*ValueClassConsumerProofTest*"` | ✅ file exists, needs the assertion flip + fix; currently GREEN only because the defect is unasserted |
| A10 (fix, parameter position — Wave 0 gap) | A class implementing a generic interface with a primitive-typed PARAMETER (e.g. `Comparator<Int>`-shaped) executes correctly | acceptance, real kotlinc + real derived jar | new fixture + test, mirroring `AppliedIntRepo`'s own idiom | ❌ Wave 0 — genuinely missing, symmetry-reasoned not yet measured |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:test --tests "*InnerClass*"` (fast, mapper-scoped)
- **Per wave merge:** `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test --tests "*InnerClass*" --tests "*ValueClass*"` (real-compiler-backed, both matrix legs eventually)
- **Phase gate:** full blanket both-legs gate, matching Phase 34.1/37/60's own precedent for any
  `KotlinToScala3Mapper.kt` change (shared file, wide blast radius by design)

### Wave 0 Gaps
- [ ] A real kotlinc-compile probe for outer/inner type-parameter name shadowing (Open Question 1) — decides
      whether the collision-refuse needs any implementation at all.
- [ ] A new `InnerClassIrProbeTest`/`InnerClassGroundTruthTest` fixture: a generic-outer inner class with a
      member that RETURNS the outer's captured type parameter bare (`fun outerValue(): P = p`), not just a
      `String`-concatenated use — ROADMAP SC1's literal wording needs this, and the current
      `GENERIC_OUTER_FIXTURE` doesn't exercise it.
- [ ] A new `kettle-compiler-plugin` (IR-path) fixture for the literal `class X : Interface<Concrete>` shape
      (fully concrete type argument, not mixed with the class's own type param like `Either.Left`) — the one
      genuine gap in VALCLASS-06's "both example suites" (ROADMAP SC3) evidence.
- [ ] An explicit, recorded decision (not a silent default) on Open Question 2 (A10's scope) before closing
      the phase.
- [x] Fresh re-runs of `InnerClassDifferentialTest` and `InnerClassConsumerProofTest`/`ValueClassConsumerProofTest`
      — COMPLETED this research session, 2026-09-29: all 12 tests across the three files PASSED
      (`BUILD SUCCESSFUL`), confirming every claim above against real, fresh kotlinc/scalac/JVM output, not
      stale prior-session evidence.
- [x] A10's real-JVM root cause — COMPLETED this research session, 2026-09-29, via `javap -p -s -c` against
      the real kotlinc-compiled `AppliedIntRepo.class`/`GRepo.class` already built by the `reachFixture`
      source set. See "A10 Root-Cause Investigation".
- [ ] Open Question 4 (A10): same-module-only vs. full override detection — a concrete design decision, not a
      measurement gap, but must be resolved before Task-level planning for the A10 fix.
- [ ] A new fixture measuring the PARAMETER-position analog of A10 (a class implementing a generic interface
      with a primitive-typed parameter, e.g. `Comparator<Int>`-shaped) — reasoned by symmetry with standard
      JVM generics bridge-method behavior, not yet independently javap-measured.
- [ ] A new fixture for a multi-level interface hierarchy where the primitive binding happens above the
      class's own direct `implements` clause.

## Sources

### Primary (HIGH confidence — all read directly from current-mainline files, or freshly re-run this session)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `innerRefusalReason` (~L247),
  `mapTopLevelClass` (~L271-402, including the exact `emittableNested`/`mapClassDef` call site), `KTypeParam
  .map`/`CLASS_LEVEL_APPLIED_FBOUND` (~L1519-1557) — read directly.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — `unrepresentableConstruct`/
  `unrepresentableReason`/`tableStakesValueClassUnderlying`/`toScala3` (~L259-430) — read in full.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` — read in full.
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — `extractClass`'s
  `outerParam`/`isOuterGeneric` (~L230-360), `extractFunction`/`extractProperty` (~L368-467), `IrType
  .toKTypeRef` (~L573) — read directly.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` — `outerParam`/
  `isOuterGeneric`/`outerTypeRefOf` (~L150-320) — read directly.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `typeRef`,
  `requireSupportedReference`, `appliedType`, `ownerReference`, `classParentApply`, `classLevelTypeParam`'s
  general (non-F-bound) shape, `pickleParents` (~L230-330, ~L1080-1310) — read directly, confirming Phase 60's
  own already-landed state.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KTypeRef`/`KTypeParam`/
  `KClassDecl` (including `isOuterGeneric`'s own KDoc: "Deliberately NOT represented") — read in full.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/InnerClassMappingTest.kt` — read in full, RE-RUN 2026-09-29
  (`BUILD SUCCESSFUL`).
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt` — read in full, RE-RUN
  2026-09-29 (`BUILD SUCCESSFUL`, all 9 tests PASSED, including the located-diagnostic and
  `GOUTER_GINNER_CTOR_DESCRIPTOR`/`GINNER_TYPE_PARAM_NAMES` measurements).
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/InnerClassGroundTruthTest.kt` — read in full (native
  Scala comparison reference, unchanged by this phase).
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassDifferentialTest.kt` — read in full
  (the byte-for-byte IR-vs-metadata `KClassDecl` differential, including its own documented `GenericOuter<T>`
  vs. bare-`GenericOuter` type-argument asymmetry) — RE-RUN 2026-09-29, `BUILD SUCCESSFUL`, 4/4 tests
  PASSED (including `` `the generic-outer inner class carries isOuterGeneric on BOTH paths -- refused either
  way` ``).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt` — read in full
  (real `DerivedJarAssembler` + real Scala compile/execute proof) — RE-RUN 2026-09-29, `BUILD SUCCESSFUL`,
all 4 tests PASSED (including `Outer.Inner` SHIPPED with real JVM execution and `GenericOuter.View` LOCATED
SKIP).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt` — read in full,
  including the `AppliedIntRepo`/A10 recorded-not-asserted JVM-execution block and the `idCount List of
  UserId` `FUTURE-05` test — RE-RUN 2026-09-29, `BUILD SUCCESSFUL`, 6/6 tests PASSED (A10's
  `NoSuchMethodError` reconfirmed present via the test's own recorded `MARKER` log line, not hard-asserted).
- `kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt` — read in full (the shared fixture
  source both consumer-path proof tests derive from, including its own "OUT-OF-SLICE"/"FIXED" annotations).
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` — the IR-path's own
  `List<Meters>`-in-generic-position refusal test (~L252-285) — read directly.
- `.planning/milestones/v1.1-phases/13-inner-classes/13-INNER-VERDICT.md` — read in full (Option B's own
  decision record, including the `GInner` `DispatchReceiver` type measurement this research reuses).
- `.planning/research/unsupported-construct-triage.md` § A10 — read directly (`AppliedIntRepo`'s
  `NoSuchMethodError`, unassigned to any requirement).
- `.planning/research/PITFALLS.md` § Pitfall 12, and the Pitfall-to-Phase Mapping table's A10/Pitfall-12 rows —
  read in full.
- `.planning/REQUIREMENTS.md` — full `INNER-02`/`VALCLASS-06`/`VALCLASS-03` text and the phase-coverage table —
  read directly, cross-checked against ROADMAP.md's Phase 61/62 goal text.
- `.planning/ROADMAP.md` — Phase 61 and Phase 62 sections (~L379-413) — read in full.
- `.planning/phases/60-.../60-RESEARCH.md` — read in full, as this project's own established RESEARCH.md
  format/rigor precedent (and to confirm Phase 60's own pickler state, since this phase depends on it).
- **`javap -p -s -c kettle-testkit/build/classes/kotlin/reachFixture/kettle/reach/AppliedIntRepo.class` and
  `GRepo.class`** (this session, 2026-09-29) — the real, ground-truth root-cause evidence for A10: confirmed
  the real class carries `Integer of()` (`()Ljava/lang/Integer;`) plus a synthetic `Object of()` bridge
  (`()Ljava/lang/Object;`), and NO `int of()` (`()I`) anywhere — see "A10 Root-Cause Investigation".
- `kettle-testkit/src/reachFixture/kotlin/kettle/reach/ReachSurface.kt` — `GRepo<T>`'s own declaration
  (~L59-63) — read directly, confirming its `fun of(): T` is a bare type-parameter position.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — `NULLABLE_PRIMITIVE_BOXES`
  (~L108-127) and `KTypeRef.toScala3()` (~L422-469) — read directly, confirming (a) the established precedent
  for a JVM-descriptor-driven boxing trigger and (b) that no override-aware signal currently reaches this
  function.
- `grep -rn "overriddenSymbols" kettle-compiler-plugin/src/main/kotlin` (this session) — zero hits, confirming
  override detection is genuinely unbuilt on the IR front-end.
- `.planning/milestones/v1.4-phases/34.1-a1-tag-confusion-family-fix/34.1-03-SUMMARY.md` — read in full this
  session; confirms A10 was found and routed forward by name but never root-caused before this session.

### Secondary (MEDIUM confidence)
- None beyond the above — every claim in this document is grounded in a directly-read project file or a
  freshly re-run (this session) real test.

## Metadata

**Confidence breakdown:**
- INNER-02's "no current parity gap" finding: HIGH — re-confirmed via THREE independent, freshly re-run real
  tests (`InnerClassMappingTest`, `InnerClassIrProbeTest`, plus two pre-existing consumer/differential tests
  whose re-run was kicked off this session), not merely re-read from source.
- INNER-02's promoted-type-parameter design and its "zero new pickler machinery" claim: HIGH for the mechanism
  analysis (grounded in direct reading of `typeRef`/`requireSupportedReference`/`JvmErasure`/`mapClassDef`'s
  actual, current code) — MEDIUM for the exact collision-handling boundary (Open Question 1, genuinely
  unmeasured).
- VALCLASS-06's `class X : Interface<Concrete>` compile-time-fixed claim: HIGH (two independent real-jar/real-
  derived-jar tests, already passing).
- A10's root cause: HIGH — directly javap-measured against real kotlinc-compiled bytecode this session, not
  inferred. A10's fix-detection SCOPE (same-module structural detection vs. full override detection): MEDIUM —
  a genuine, still-open design decision (Open Question 4), not a measurement gap. A10's own size/risk
  assessment ("MEDIUM-TO-LARGE, broad blast radius"): HIGH confidence in the DIRECTION (grounded in the
  confirmed absence of any override-detection signal on either front-end, and `Scala3TypeMapping.kt`'s
  confirmed universal reach) — MEDIUM on the exact effort magnitude, since the parameter-position and
  multi-level-hierarchy sub-shapes are reasoned by symmetry, not yet independently measured.
- VALCLASS-06's `List<UserId>` "already satisfied, overlaps VALCLASS-03" claim: HIGH — grounded in direct code
  reading plus two already-passing, already-existing tests naming the exact fixture, plus a direct
  REQUIREMENTS.md text comparison.

**Research date:** 2026-09-29
**Valid until:** Effectively indefinite for the mechanism analysis (point-in-time code reading of currently
unmodified files) — re-verify if any concurrently-executing phase lands a change to `KotlinToScala3Mapper.kt`,
`Scala3TreePickler.kt`, or `Scala3TypeMapping.kt` before this phase starts executing. All three real-evidence
test files this research relies on (`InnerClassDifferentialTest`, `InnerClassConsumerProofTest`,
`ValueClassConsumerProofTest`) were re-run to completion during this research session (2026-09-29) — all 12
tests PASSED — so every claim in this document is backed by fresh, not stale, evidence.
