# Phase 61: Inner-Class-of-Generic-Outer & Value-Class-in-Generic-Position - Context

**Gathered:** 2026-09-29
**Status:** Ready for research

<domain>
## Phase Boundary

Two independent requirements, bundled under one ROADMAP phase because both are "mapper/consumer-path
residual" items sequenced after the BOUNDS work (Phase 59/60) establishes the erasure-measurement
discipline they both reuse:

- **INNER-02**: an inner class of a *generic* outer class (`Outer<T>.Inner`) works end-to-end on a real JVM
  — constructible from Scala, and a member returning the outer's captured type parameter `T` does not need
  an unchecked cast.
- **VALCLASS-06**: a value class in a generic position (`List<UserId>`) and a `class X : Interface<Concrete>`
  shape (the `APPLIEDtpt`/162 tag) both work correctly, on whichever generation path (IR-plugin vs
  metadata/consumer) is exercised.

</domain>

<decisions>
## Implementation Decisions

This is a compiler-internals correctness phase in the same mold as Phase 59/60 — no founder-level product
ambiguity, ROADMAP already states measurable success criteria. But this session's own pre-research
investigation (below) found the ROADMAP's own framing for INNER-02 does not match the current codebase, so
**research must resolve this before planning proceeds**, exactly as Phase 60's own RESEARCH.md corrected a
similarly stale CONTEXT.md assumption about `LENS-01`.

### INNER-02: the ROADMAP's "already-shipped IR mechanism, just needs porting" framing is WRONG — confirmed by direct code reading

ROADMAP's Phase 61 goal text says: "Port the already-proven IR-plugin-path mechanisms (INNER-01's
outer-folding...) across the shared-mapper boundary so the consumer path reaches parity." Read literally,
this implies: IR path already supports `Outer<T>.Inner`, consumer/metadata path does not yet.

**That is not what the code shows.** Directly confirmed this session (2026-09-29):

- `KotlinToScala3Mapper.kt`'s `innerRefusalReason` (~L248) refuses ANY inner class whose outer is generic
  (`inner.isOuterGeneric -> "an inner class of a generic outer captures the outer's type parameters, which
  Kettle does not represent..."`) — this is SHARED mapper code, reached identically by both front-ends.
- `IrModuleExtractor.kt` (~L285) computes `isOuterGeneric` and folds it in — but the shared mapper refuses it
  regardless. The IR path does NOT make `Outer<T>.Inner` constructible today.
- `MetadataClassExtractor.kt` (~L174-185) **already has full, working parity** with the IR path: it already
  folds the outer instance in (`outerTypeRefOf(ownerInternalName)`) for the non-generic case, already
  computes `isOuterGeneric` the same way, and is refused by the SAME shared mapper code. Its own KDoc even
  says so explicitly: `"isOuterGeneric is a located skip (the frozen mapper refuses it, same as the IR
  path)"`.
- `InnerClassMappingTest.kt`'s own test name states the current, real behavior plainly: `"an inner class of a
  generic outer is refused with a located INNER_CLASS diagnostic and no nested entry"`.

**Conclusion, pending research's own re-verification against real kotlinc/scalac (do not just trust this
session's static reading)**: there is no known parity gap between the two front-ends for INNER-02 today —
both already agree, and both correctly refuse the generic-outer case. If that holds, INNER-02 is NOT a
porting task at all; it requires NEW engineering (lifting the refuse and building real support for a
parameterized `$outer` reference), matching **Pitfall 12** below almost exactly, including its explicit
warning against the "just INNER-01 on the consumer path" framing this ROADMAP text uses verbatim.

**Research's job**: confirm this reading against real kotlinc/scalac ground truth (does `MetadataClassExtractor`
truly already fold the outer for the non-generic case, verified by a real derived-jar consumer-path test —
this session read the source but did not re-run a test proving it), and — the actual open scope question —
determine what a real fix for the GENERIC-outer case requires: does `$outer`'s erased/pickled type need to
carry the outer's own type argument (Pitfall 12's specific worry), and what would that require in
`Scala3TreePickler.kt`/`JvmErasure.kt`/`JvmDescriptors.kt`? Do not assume "port INNER-01" is a meaningful
instruction — replace it with what the ground truth actually shows is missing.

### Pitfall 12 — read in full before planning; it independently predicts the above

`.planning/research/PITFALLS.md` § Pitfall 12 ("Inner class of a generic outer (consumer path) — the
`$outer` reference must carry the outer's type arguments, not just its raw type") was written BEFORE this
session's code-reading, and predicts almost exactly the same finding from a different angle: it warns that
treating this as "just INNER-01 on the consumer path" is itself the warning sign of an under-scoped fix, and
that the `$outer` reference's *static* type needs to carry `Outer[T]` (parameterized), not raw `Outer`, or a
Scala-side use of an outer-type-parameter-typed member risks a real `ClassCastException` at the JVM boundary.
Its own prescribed fix approach: treat this as a genuinely new construct, get a real kotlinc-compiled,
`javap`-verified ground-truth fixture for the generic-outer shape BEFORE assuming any existing mechanism
"just needs plumbing."

### VALCLASS-06: likely a lighter, verification-shaped task — but confirm, don't assume

Unlike INNER-02's requirement text, VALCLASS-06 says "work correctly... matching the already-shipped
IR-plugin-path mechanism on WHICHEVER generation path is exercised" — phrasing that (unlike INNER-02) does
NOT claim one path already works and the other needs porting. Since `A1FIX-01`'s fix (the `semantic: Boolean`
flag in `Scala3TreePickler.kt`'s `typeRef`/`appliedType`) lives entirely in the shared pickler stage
downstream of BOTH front-ends, it should already apply uniformly regardless of which front-end produced the
mapper's output — there may be no real front-end parity gap here at all, only a verification gap (no
existing regression test proves the `List<UserId>` / `class X : Interface<Concrete>` shapes work on the
consumer path specifically). Research should determine, with real fixtures on both paths, whether this
requirement is already effectively satisfied (just needs a pinning regression test) or whether a real gap
exists — do not assume either answer in advance.

### User decision (2026-09-29, post-research): A10 IS in scope

`61-RESEARCH.md`'s Open Question 2 asked whether `A10` (a real, reproducible `NoSuchMethodError:
'int kettle.reach.AppliedIntRepo.of()'` at real JVM execution of `class X : Interface<Concrete>`, a
generic-bridge boxing mismatch, tracked since Phase 34.1/35, unassigned to any REQUIREMENTS.md ID) belongs
to this phase's scope. Research recommended NO by default. **The user explicitly chose YES** — A10 must be
root-caused and fixed as part of this phase's VALCLASS-06 work, not merely documented as an open residual.

This is real, currently root-cause-unknown work — research's own sizing for INNER-02/VALCLASS-06 did NOT
budget for it. Follow this project's own ground-truth-first discipline (Phase 57/59/60/61's own precedent):
root-cause A10 with real `javap`-measured evidence BEFORE designing a fix, exactly as Pitfall 7 prescribes
for E046. Do not assume the fix is small just because the bug report is short.

### Claude's Discretion
- Whether INNER-02 and VALCLASS-06 end up needing one combined plan sequence or two independent ones, once
  research clarifies their real (possibly very different) sizes.
- Exact new fixture/test shapes, following this project's own ground-truth-first methodology (Phase 57/59/60
  precedent: real kotlinc/scalac output measured before any code is written).
- Whether INNER-02's generic-outer support (if research confirms it is real, unstarted engineering) is
  reachable within this phase's own budget, or should itself be split/deferred — flag honestly rather than
  force a fix that only covers part of the real shape (this milestone's own recurring theme: a partial fix
  that "passes" its one named example while leaving the general case broken, per Pitfall 6/12 both).

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The phase's real spec — read in full, not skimmed
- `.planning/research/PITFALLS.md` § Pitfall 12 — the `$outer` erasure/variance hazard for INNER-02; read
  in full, not just the summary above.
- `.planning/REQUIREMENTS.md` — full `INNER-02` and `VALCLASS-06` text (Value-Class & Numeric Semantics /
  Mapper & Consumer-Path Residuals sections).

### Prior findings this phase must build on
- `.planning/milestones/v1.1-phases/13-inner-classes/13-INNER-VERDICT.md` — the original "inner option: B"
  decision (fold outer as a leading constructor parameter, reusing existing pickler paths, no `SELECTtpt`)
  and its own explicit generic-outer-refusal detection note (outer class's OWN `typeParameters`, not the
  inner class's).
- `.planning/milestones/v1.4-phases/34.1-a1-tag-confusion-family-fix/34.1-CONTEXT.md` and its SUMMARY files
  — A1FIX-01's `semantic` flag mechanism and exactly which 3 call sites it touches in
  `Scala3TreePickler.kt` (`identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s applied
  branch) — the last of these is the literal reason ROADMAP lists Phase 60 as a dependency (shared file,
  sequenced to avoid simultaneous edits, now that Phase 60 is closed).
- `.planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/` (once closed) — Phase 60's own
  final state of `Scala3TreePickler.kt`'s `classLevelTypeParam`/`selfAwareConstructorLevelTypeParam`, which
  this phase's own pickler work (if any) must build on top of, not against a stale mental model.

### Existing code to understand before touching
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `innerRefusalReason` (~L247),
  the shared `isOuterGeneric` refuse both front-ends hit identically.
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — `outerParam`/
  `isOuterGeneric` computation (~L253-285), the IR-path extraction.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` —
  `outerParam`/`isOuterGeneric` computation (~L174-185), the metadata/consumer-path extraction — already
  measured this session to already mirror the IR path's own non-generic-outer folding.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/InnerClassMappingTest.kt` — current pinned refusal
  behavior for the generic-outer case; whatever this phase does must update this test deliberately, not
  leave it silently contradicting the new behavior.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — A1FIX-01's
  `semantic` flag call sites, for VALCLASS-06's `APPLIEDtpt`/162 half.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable assets
- Phase 57/59/60's ground-truth-first methodology and evidence-file convention — apply identically here for
  the generic-outer inner-class shape (a real kotlinc-compiled, `javap`-verified fixture) before any pickler
  change is designed.
- `InnerClassGroundTruthTest.kt` / `InnerClassIrProbeTest.kt` (Phase 13) — existing harness patterns for
  probing real kotlinc IR/JVM shape of inner classes; extend rather than re-invent for the generic-outer
  case.

### Established patterns
- Guard-and-test pairing (Phase 59's `FBoundedMethodTypeParamNarrowingTest`, Phase 60's
  `ClassLevelFBoundNarrowingTest` precedent): if `isOuterGeneric`'s refuse is narrowed or lifted, it needs a
  dedicated test pinning exactly the new accept/refuse boundary, not just a single one-shot acceptance test.
- Consumer/IR parity verification via a differential test (`DifferentialEquivalenceTest`-style, reused
  repeatedly this milestone for BOUNDS-01) — the right shape to prove INNER-02/VALCLASS-06 truly agree across
  both front-ends, once research establishes what "agree" should mean here.

### Integration points
- `Scala3TreePickler.kt` is the likely integration point for any new `$outer`-type-parameter pickling need —
  shared with Phase 60's own recent `classLevelTypeParam`/TYPEREFsymbol work, hence the ROADMAP dependency.

</code_context>

<specifics>
## Specific Ideas

No specific product references — this phase's shape (correctness against real kotlinc/dotc semantics) is
entirely determined by the two requirements' own success criteria and Pitfall 12, not by a stylistic or UX
preference.

</specifics>

<deferred>
## Deferred Ideas

None new — if research confirms INNER-02's generic-outer support is larger, unstarted engineering (not a
port), Claude's Discretion above already covers the possibility of splitting or deferring part of it; that
is a planning-time call, not a deferred idea to record here.

</deferred>

---

*Phase: 61-inner-class-of-generic-outer-value-class-in-generic-position*
*Context gathered: 2026-09-29*
