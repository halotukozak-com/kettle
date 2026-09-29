# Phase 63: Unsigned Arithmetic Semantics - Context

**Gathered:** 2026-09-29
**Status:** Ready for research

<domain>
## Phase Boundary

Correct `UInt`/`ULong`/`UByte`/`UShort` `+`/`-`/comparison/division semantics end-to-end. Per
`.planning/research/PITFALLS.md` § Pitfall 9, `+`/`-` are representation-invariant under naive signed
pass-through (already correct, by coincidence) but comparison (`<`, `compareTo`) and division/remainder are
NOT — a naive signed operation is backwards at the sign-bit boundary (an operand ≥ `Int.MAX_VALUE`/
`Long.MAX_VALUE` read as unsigned). **Requirements**: UNSIGNED-01.

</domain>

<decisions>
## Implementation Decisions

This is a compiler-internals correctness phase in the same mold as Phase 59-62 — no founder-level product
ambiguity. Pitfall 9 already gives this phase's own prescribed approach: verify the existing "body-less
DEFDEF, runtime dispatches to kotlinc's own compiled bytecode" forwarder mechanism actually routes
comparison/division to Kotlin's real compiled operator methods, rather than reimplementing the semantics.
**But this session's own pre-research investigation found a real ambiguity in what that forwarder mechanism
actually covers, which research must resolve before planning proceeds — the same "verify before designing"
discipline already applied to Phase 61/62.**

### The real open question: does the forwarder mechanism even apply to a bare Scala-authored comparison?

Directly confirmed this session (2026-09-29), reading current code:

- `UInt`/`ULong`/`UByte`/`UShort` are `SANCTIONED_UNSIGNED_PRIMITIVES` (`Scala3TypeMapping.kt` ~L378-382) —
  explicitly exempted from the "value class with an extra supertype stays refused" rule, so they DO go
  through `tableStakesValueClassUnderlying`'s erase-to-underlying-primitive path at a direct parameter/return
  position (confirmed at `KotlinToScala3Mapper.kt` ~L1182/1234) — i.e. `UInt` erases all the way to plain
  `scala.Int` at the TASTY-declared-type level, exactly like Phase 62's own finding that value classes get no
  real Scala-side identity.
- `valueClassMangledHost` (set when this erase fires) signals the OWNING FUNCTION needs kotlinc's own
  mangled name — i.e. the forwarder mechanism Pitfall 9 describes operates at the granularity of a whole
  DERIVED KOTLIN FUNCTION (a body-less DEFDEF dispatching into real kotlinc bytecode for that function),
  not at the granularity of an individual operator call.

**Why this matters**: if a Kotlin function `fun clampedDiff(a: UInt, b: UInt): UInt = if (a > b) a - b else
0u` is derived, the `a > b` comparison happens INSIDE real kotlinc-compiled bytecode when the forwarder is
invoked — correct by construction, exactly as Pitfall 9's optimistic framing describes. But if a Scala
CONSUMER instead receives two separately-obtained `UInt`-erased-to-`Int` values and writes THEIR OWN new
Scala code comparing them directly (`if (x < y) ...`), there is no Kettle-emitted method call happening at
all at that point — the TASTY-declared type is plain `Int`, so the Scala compiler uses its own native signed
`Int.<` with zero interception point available. **This second shape cannot be fixed by "verifying the
forwarder routes correctly," because no forwarder is ever reached for it** — it would need UInt to carry a
real Scala-side identity instead (the same unbuilt capability Phase 62's own research found for
VALCLASS-03/04), a structurally different and much larger fix.

**Research's job**: determine, with real kotlinc-compiled, javap-verified, real-JVM-executed fixtures for
BOTH shapes, which one (or both) ROADMAP's SC1-SC3 actually require:
1. A comparison/division INSIDE a derived Kotlin function's own body (forwarder-mediated) — likely already
   correct, needs only a boundary-value regression fixture proving it (Pitfall 9's own prescribed proof).
2. A comparison/division written directly in NEW Scala consumer code against two erased-to-primitive `UInt`
   values obtained separately — if ROADMAP intends this shape too, it is NOT fixable by the forwarder
   mechanism at all, and the real fix (if pursued) would need to give `UInt`/etc. real Scala-side identity,
   likely sharing whatever Phase 62 builds for VALCLASS-03/04's own interface-implementing value classes
   (`UInt` already implements `Comparable<UInt>` — the exact VALCLASS-04 shape).

Do not assume either reading — test both against real, `javap`-measured evidence, and read Phase 62's own
RESEARCH.md/closing state first (this phase depends on the same file region and may reuse whatever real
value-class representation mechanism Phase 62 ends up building, per ROADMAP's own "same file region,
sequenced for clean attribution" note).

### Claude's Discretion
- Exact new fixture/test shapes, following ground-truth-first methodology (real kotlinc-compiled, javap
  verified, boundary values straddling `Int.MAX_VALUE`/`Long.MAX_VALUE` read as unsigned).
- Whether this phase's real scope turns out to be narrow (shape 1 only — a verification-and-regression-proof
  task, matching ROADMAP's own apparent framing) or must expand to shape 2 (real UInt identity, riding on
  Phase 62's own new capability) — flag honestly if research finds ROADMAP's wording implies shape 2 and
  Phase 62 hasn't built what that would need yet.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The phase's real spec — read in full, not skimmed
- `.planning/research/PITFALLS.md` § Pitfall 9 — the representation-invariance trap for `+`/`-` vs.
  comparison/division; read in full.
- `.planning/REQUIREMENTS.md` — full `UNSIGNED-01` text.
- `.planning/phases/62-value-class-deep-cut/` (once its research/closing lands) — whatever real value-class
  representation mechanism it builds directly bears on this phase's shape-2 question above; read before
  assuming Phase 63 must build its own separate mechanism.

### Existing code to understand before touching
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — `SANCTIONED_UNSIGNED_PRIMITIVES`
  (~L378-382), `tableStakesValueClassUnderlying` (~L396) — the current erase-to-underlying boundary these
  four types already cross.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `valueClassMangledHost` and its
  two call sites (~L1182, ~L1231-1236) — the forwarder-naming mechanism Pitfall 9's fix must verify, not
  reinvent.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable assets
- Phase 57/59/60/61's ground-truth-first methodology — apply identically: a real kotlinc-compiled, javap-
  verified, real-JVM-executed boundary-value fixture (both shapes above) before any fix (if one turns out to
  be needed at all) is designed.
- Real Kotlin stdlib source for `UInt.compareTo`/`div` (a sign-bit-flip-then-signed-compare trick,
  mathematically equivalent to `Integer.compareUnsigned`/`divideUnsigned`) — already cited in Pitfall 9 as
  the ground truth to verify the forwarder reaches.

### Established patterns
- This project's "measured, not forced" verdict discipline — if shape 1 is already correct (likely, per
  Pitfall 9's own reasoning), this phase may close as almost entirely a verification/regression-proof task,
  similar to how Phase 61 found VALCLASS-06's `class X : Interface<Concrete>` half already fixed.

</code_context>

<specifics>
## Specific Ideas

No specific product references — this phase's shape (correctness against real kotlinc-compiled unsigned
arithmetic) is entirely determined by UNSIGNED-01's own success criteria and Pitfall 9, not by a stylistic
or UX preference.

</specifics>

<deferred>
## Deferred Ideas

None new.

</deferred>

---

*Phase: 63-unsigned-arithmetic-semantics*
*Context gathered: 2026-09-29*
