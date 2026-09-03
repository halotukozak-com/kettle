# Phase 15 — Intersection-Bound (`ANDtype`) Verdict

**Measured:** 2026-09-03 against the pinned `scala3-compiler_3` (BOTH matrix legs, `3.8.4` then `3.3.8`,
run sequentially), via
`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundGroundTruthTest.kt` (8 tests,
green on both legs).

**This note carries NO requirement ID.** BOUNDS-01 is ticked only by 15-03. This plan (15-01) changed
ZERO production code.

andtype hi-position: other

andtype nesting: left-associative

15-02 greps for both lines and branches on them. Nothing else in this file is load-bearing for automation.

---

## The headline finding: the encoding is SLOT-DEPENDENT

`15-RESEARCH.md` / `15-CONTEXT.md` assumed real scalac pickles `T <: A & B` as an `ANDtype` (165) node
directly in the hi-position of BOTH the method/ctor `TYPEBOUNDStpt` (164) slot and the class-level
`TYPEBOUNDS` (163) slot. **Measurement overturns that for the method/ctor slot.**

| Pickler site | Slot tag | What real scalac emits in the hi-position |
|--------------|----------|-------------------------------------------|
| `classLevelTypeParam` (`Scala3TreePickler.kt:805`, hi at `:813`) | `TYPEBOUNDS` (163) | **`ANDtype` (165)** directly, operands are **bare `TYPEREF`** (semantic types) |
| `constructorLevelTypeParam` (`:836`, hi at `:841`) | `TYPEBOUNDStpt` (164) | **`APPLIEDtpt` (162)** of tycon `scala.&` applied to **`IDENTtpt`-wrapped** operands — `&[A, B]`, the syntactic infix form; **NOT `ANDtype`** |
| `selfAwareConstructorLevelTypeParam` (`:863`, hi at `:873`) | `TYPEBOUNDStpt` (164) | same as `constructorLevelTypeParam` — `APPLIEDtpt(scala.&)` |

Because 2 of the 3 pickler sites do **not** natively use `ANDtype` at all, `andtype hi-position` resolves
to **`other`** (Table A below), and the note spells out exactly what 15-02 must write per site.

---

## Table A — `andtype hi-position:`

| Condition | Measured (from 15-01) |
|-----------|------------------------|
| On `Bounds.pick[T <: A & B]`, the `TYPEBOUNDStpt` (164) hi half's first node is `ANDtype` (165) directly, with no wrapping frame | **no** — the first node is `APPLIEDtpt` (162); its tycon is `scala.&` (`IDENTtpt "&" -> TYPEREF "&" -> TERMREFpkg "scala"`), applied to the two bounds. `&[A, B]`. |
| On `Holder[T <: A & B]`, the `TYPEBOUNDS` (163) hi is a direct `ANDtype` (165) | **yes** — `ANDtype` directly, no wrapping frame |
| `NATIVE_ANDTYPE_OPERANDS_IDENTTPT_WRAPPED` is `false` — real scalac writes each **class-level `ANDtype`** operand as a bare `TYPEREF`/qualifier pair | **yes** — `= false`. Class-level `ANDtype` operands are bare `TYPEREF` (`A` -> `TERMREFpkg kettle.ref`; `B` -> `SHAREDtype`). |
| `NATIVE_TPT_INTERSECTION_OPERANDS_IDENTTPT_WRAPPED` — real scalac wraps each **method-level `APPLIEDtpt(&)`** operand in `IDENTtpt` | **yes** — `= true`. Method-level operands are `IDENTtpt "A" -> TYPEREF ...`, `IDENTtpt "B" -> TYPEREF ...`. |
| The consumer-module compile (15-01 test 7) succeeded `-Werror` on BOTH legs (scalac unpickled its own intersection bound), negative control failed | **yes** — `kettle.consumer.Use.f` resolved `kettle.ref.Bounds.pick` + `kettle.ref.Holder(x).sum` from the dumped TASTY on 3.8.4 AND 3.3.8; `kettle.consumer.OnlyA` (satisfies only bound `A`) failed to compile as required. |

**Rule applied:** row 1 is `no` (the method/ctor slot does not use `ANDtype` at all) → **`andtype hi-position:
other`**.

### What 15-02 must write (the `other` branch, spelled out)

15-02's intersection-bound writer is **slot-dependent**. It is NOT a single `andType` writer shared by all
three sites (unless the readback experiment below succeeds):

1. **`classLevelTypeParam` (`TYPEBOUNDS` 163) — `ANDtype` form.** Emit
   `lengthFramed(TastyFormat.ANDtype(), typeRef(left, owner) + typeRef(right, owner))`, operands **bare**
   (exactly the current `typeRef(param.upperBound, owner)` call, no `IDENTtpt`), left-nested fold for 3+
   bounds (Table B). This is a genuinely new tag for Kettle (`grep -rn ANDtype
   kettle-tasty-emitter/src/main` is still empty).

2. **`constructorLevelTypeParam` + `selfAwareConstructorLevelTypeParam` (`TYPEBOUNDStpt` 164) —
   `APPLIEDtpt(scala.&)` form.** Emit
   `lengthFramed(APPLIEDtpt(), identTpt("&", typeRef(scalaAnd)) + identTpt-wrapped operands...)` — the
   `scala.&` tycon plus `IDENTtpt`-wrapped operands, left-nested `&[&[A,B],C]` for 3+ bounds. The
   `selfAware` site must route each operand through `selfAwareTypeRef(...)` so an operand that references
   another of the method's own type params (`Comparable[T]`) still resolves — 15-01 test 6 measured that
   `T` inside `Comparable[T]` is `IDENTtpt "T" -> TYPEREFdirect (63)`, the exact shape
   `selfAwareConstructorLevelTypeParam` already produces for a single self-referential applied bound.

3. **Experiment 15-02 SHOULD run first (cheap, could collapse 1+2 into one writer):** Kettle already
   writes a bare `TYPEREF` unwrapped in the `TYPEBOUNDStpt` hi-slot and scalac accepts it
   (`ArrowShapeGroundTruthTest.BOUNDED_METHOD_TYPEPARAM_TAGS`). `ANDtype` is likewise a `Type`-category
   tag. So a bare `ANDtype` in `TYPEBOUNDStpt` **may** unpickle cleanly even though scalac never emits it
   there. **15-01 did not measure this** — it measured native emission only. Before wiring the
   slot-dependent pair above, 15-02 must hand-build an `ANDtype`-in-`TYPEBOUNDStpt` bound and run a
   throwaway `TastyQueryReadBackTest` + `-Werror` consumer compile on both legs. If scalac accepts it,
   15-02 uses ONE `andType` (`ANDtype`, bare operands) writer for all three sites — simpler, and the
   `additionalUpperBounds.isEmpty()` guard still keeps the single-bound path byte-identical. If scalac
   rejects it, 15-02 falls back to the measured `APPLIEDtpt(scala.&)` form for the two `TYPEBOUNDStpt`
   sites.

---

## Table B — `andtype nesting:`

| Condition | Measured |
|-----------|----------|
| On the 3-bound dumps, the outer node's LEFT position is itself the same kind of intersection node (containing A, B) and its RIGHT position is the plain operand C | **yes** — method: `&[ &[A, B], C ]` (`NATIVE_THREE_BOUND_HI_TAGS`); class: `ANDtype( ANDtype(A, B), C )` (`NATIVE_CLASS_THREE_BOUND_HI_TAGS`) |
| No inter-operand `SHAREDtype` back-reference stands in for a bound | **yes** — every operand written in full on both legs. The only `SHAREDtype` nodes inside are the shared `scala.&` tycon reference (method form, second occurrence) and interned package qualifiers — never a stand-in for a bound operand. |

**Rule applied:** both rows `yes` → **`andtype nesting: left-associative`**.

15-02's fold (slot-dependent head node, same shape):

```
// class-level (ANDtype, bare operands):
refs.drop(1).fold(typeRef(refs.first(), owner)) { acc, r ->
    lengthFramed(TastyFormat.ANDtype(), acc + typeRef(r, owner))
}

// method/ctor-level (APPLIEDtpt over scala.&, IDENTtpt-wrapped operands):
refs.drop(1).fold(identTptWrapped(refs.first())) { acc, r ->
    lengthFramed(TastyFormat.APPLIEDtpt(), scalaAndTycon + acc + identTptWrapped(r))
}
```

---

## Native method-level intersection bound (measured verbatim)

`Bounds.pick[T <: A & B]` — `NATIVE_METHOD_INTERSECTION_TYPEPARAM_TAGS`:

```
TYPEPARAM(133) "T"
  TYPEBOUNDStpt(164)
    TYPEREF(117) "Nothing"          -- lo
      SHAREDtype(61)                -- Nothing's `scala` qualifier, interned earlier
    APPLIEDtpt(162)                 -- hi: &[A, B]  (NOT ANDtype)
      IDENTtpt(111) "&"             -- the `&` tycon
        TYPEREF(117) "&"
          TERMREFpkg(64) "scala"
      IDENTtpt(111) "A"             -- operand A, IDENTtpt-wrapped
        TYPEREF(117) "A"
          SHAREDtype(61)            -- kettle.ref, interned earlier
      IDENTtpt(111) "B"             -- operand B, IDENTtpt-wrapped
        TYPEREF(117) "B"
          SHAREDtype(61)
```

Tag list: `[TYPEPARAM, TYPEBOUNDStpt, TYPEREF, SHAREDtype, APPLIEDtpt, IDENTtpt, TYPEREF, TERMREFpkg,
IDENTtpt, TYPEREF, SHAREDtype, IDENTtpt, TYPEREF, SHAREDtype]`.
`NATIVE_TPT_INTERSECTION_OPERANDS_IDENTTPT_WRAPPED = true`.

## Native class-level intersection bound (measured verbatim)

`Holder[T <: A & B]` — the `TEMPLATE`'s own TYPEPARAM child — `NATIVE_CLASS_INTERSECTION_TYPEPARAM_TAGS`:

```
TYPEPARAM(133) "T"
  TYPEBOUNDS(163)                   -- note: 163, not TYPEBOUNDStpt 164
    TYPEREF(117) "Nothing"          -- lo
      TERMREFpkg(64) "scala"
    ANDtype(165)                    -- hi: A & B, direct, no wrapping frame
      TYPEREF(117) "A"              -- operand A, BARE (no IDENTtpt)
        TERMREFpkg(64) "kettle.ref"
      TYPEREF(117) "B"              -- operand B, BARE
        SHAREDtype(61)
    PRIVATE(6)                      -- class-level type-param marker set
    LOCAL(22)
```

Tag list: `[TYPEPARAM, TYPEBOUNDS, TYPEREF, TERMREFpkg, ANDtype, TYPEREF, TERMREFpkg, TYPEREF, SHAREDtype,
PRIVATE, LOCAL]`. `NATIVE_ANDTYPE_OPERANDS_IDENTTPT_WRAPPED = false`.

The `TYPEBOUNDS`-vs-`TYPEBOUNDStpt` difference is the whole reason the encoding is slot-dependent:
`TYPEBOUNDS` holds semantic *types* (→ `ANDtype`), `TYPEBOUNDStpt` holds written *type trees* (→ the
syntactic `&[...]` application). The trailing `PRIVATE LOCAL` variance-marker bytes are unchanged by the
intersection — they sit after the hi node exactly as for a single bound.

## Three-bound nesting (measured verbatim)

Method — `Bounds3.pick[T <: A & B & C]`, hi subtree — `NATIVE_THREE_BOUND_HI_TAGS`:

```
APPLIEDtpt(162)                     -- &[ &[A,B], C ]
  IDENTtpt(111) "&"  -> TYPEREF "&" -> TERMREFpkg "scala"
  APPLIEDtpt(162)                   -- &[A, B]   (LEFT-nested)
    IDENTtpt(111) "&" -> SHAREDtype(61)          -- `&` tycon, shared with the outer
    IDENTtpt(111) "A" -> TYPEREF "A" -> SHAREDtype
    IDENTtpt(111) "B" -> TYPEREF "B" -> SHAREDtype
  IDENTtpt(111) "C"  -> TYPEREF "C" -> SHAREDtype -- RIGHT operand, plain
```

Class — `Holder3[T <: A & B & C]`, hi subtree — `NATIVE_CLASS_THREE_BOUND_HI_TAGS`:

```
ANDtype(165)                        -- ANDtype( ANDtype(A,B), C )
  ANDtype(165)                      -- ANDtype(A, B)   (LEFT child)
    TYPEREF(117) "A" -> TERMREFpkg "kettle.ref"
    TYPEREF(117) "B" -> SHAREDtype
  TYPEREF(117) "C" -> SHAREDtype    -- RIGHT child, plain
```

Both are strictly left-associative: `intersect(intersect(A, B), C)`. Right-associative
(`intersect(A, intersect(B, C))`) was explicitly asserted absent.

## f-bound component (measured verbatim)

`FBound.maxOf[T <: Comparable[T] & java.io.Serializable]` — hi subtree:

```
APPLIEDtpt(162)                     -- &[ Comparable[T], java.io.Serializable ]
  IDENTtpt(111) "&" -> TYPEREF "&" -> TERMREFpkg "scala"
  APPLIEDtpt(162)                   -- Comparable[T]
    IDENTtpt(111) "Comparable" -> TYPEREF "Comparable" -> TERMREFpkg "java.lang"
    IDENTtpt(111) "T" -> TYPEREFdirect(63)          -- `T` = the method's own param, direct ref
  SELECTtpt(113) "Serializable"     -- written qualified, so a SELECT chain, not a TYPEREF
    SELECT(112) "io" -> TERMREFpkg(64) "java"
```

- Native dotted name for an unqualified `Comparable` bound: **`java.lang.Comparable`**
  (`NATIVE_COMPARABLE_DOTTED_NAME`). Scala auto-imports `java.lang._`, so `Comparable` resolves there.
- Native dotted name for `java.io.Serializable`: **`java.io.Serializable`**
  (`NATIVE_SERIALIZABLE_DOTTED_NAME`).
- `T` inside `Comparable[T]` is `IDENTtpt "T" -> TYPEREFdirect (63)` — identical to what
  `selfAwareConstructorLevelTypeParam` already emits for a single self-referential applied bound. No new
  self-reference machinery is needed; the intersection is the only new work.
- `java.io.Serializable` written qualified pickles as a `SELECTtpt` chain. Kettle maps a Kotlin
  `java.io.Serializable` bound through `Scala3TypeMapping.toScala3(...)` → a normal `Scala3TypeRef`; the
  pickler's existing `typeRef(...)` writer produces a `TYPEREF`/`TERMREFpkg` chain (not `SELECTtpt`), which
  is the same accepted simplification Kettle already uses everywhere. 15-02 need not reproduce `SELECTtpt`.

## Acceptance and execution (measured, both legs)

- The consumer module `kettle.consumer.Use` compiled `-Werror` against the dumped TASTY on 3.8.4 AND
  3.3.8, resolving both `Bounds.pick[T <: A & B]` and `class Holder[T <: A & B]` (scalac unpickling its own
  intersection bound in both the method `TYPEBOUNDStpt` and the class `TYPEBOUNDS` slot).
- The negative control (`kettle.consumer.OnlyA`, a type satisfying only bound `A`) **failed** to compile,
  on both legs — the discriminator that makes the acceptance meaningful.
- `kettle.ref.BoundsProbe.run` executed on a real JVM to exactly **`14`** on both legs
  (`Bounds.pick(AB(3,4))` == 7, `Holder(AB(3,4)).sum` == 7). **`14` is the value the 15-02
  `MultipleUpperBoundsAcceptanceTest` must reproduce through the Kettle path** with the same observable
  behaviour and call syntax.

---

## Consequences for 15-02 / 15-03

1. **15-02 model** — add `Scala3TypeParam.additionalUpperBounds: List<Scala3TypeRef> = emptyList()`
   (`kettle-model/.../Scala3Tree.kt:119-124`; `upperBound` stays the first bound). Additive: an empty list
   ⇒ the pickler's current byte-identical path, structurally guaranteed. Do NOT rewrite `upperBound` to a
   list.

2. **15-02 mapper** — in `KotlinToScala3Mapper.mapTypeParam` (currently at `:1368`; plan cites the
   pre-drift location `:1238-1247`), replace the terminal `else -> refuse(MULTIPLE_UPPER_BOUNDS)` (the
   `refuse` call is currently at `:1403`) with
   `Scala3TypeParam(upperBound = first, additionalUpperBounds = rest)`. Relax `typeParamIsMappable`'s
   `remaining.size <= 1` (currently at `:889-892`; plan cites the pre-drift location `:801-805`) to "every
   remaining bound representable" — drop the size cap; the per-bound `unrepresentableReason` check above it
   is unchanged, so a multi-bound with ONE unrepresentable bound still refuses with the propagated
   per-bound diagnostic (the Phase-12 typealias-bad-target precedent). Keep `MULTIPLE_UPPER_BOUNDS` in the
   `UnsupportedConstruct` enum as a deliberately-unused entry (the `METHOD_TYPE_PARAMETER` / `DEFAULT_ARGUMENT`
   precedent) for source-compat with existing test references.

3. **15-02 pickler** — first run the readback experiment (Table A step 3). Then either:
   - **one `andType` writer** (`ANDtype`, bare operands, left-nested fold) shared by all three sites via a
     new `upperBoundTree(...)` helper with three overloads feeding `classLevelTypeParam` (`:805`,
     owner-aware `ByteArray`), `constructorLevelTypeParam` (`:836`, ownerless `ByteArray`),
     `selfAwareConstructorLevelTypeParam` (`:863`, `Picked`) — IF scalac accepts `ANDtype` in
     `TYPEBOUNDStpt`; or
   - **two writers**: `ANDtype`/bare for `classLevelTypeParam`; `APPLIEDtpt(scala.&)`/`IDENTtpt`-wrapped
     for the two `TYPEBOUNDStpt` sites — the measured native shapes, if the readback experiment fails.
   Either way each site is `if (param.additionalUpperBounds.isEmpty()) <exact current expression> else
   <fold>`, so the single-bound path stays byte-identical (proven by the pickler golden-byte guards +
   `TastyQueryReadBackTest` + `MirrorAcceptanceTest`).

4. **15-02 tests to flip** (reviewed edits, not deletions — the KDocs forbid deleting the negative case,
   so substitute a still-refused construct, `UnsupportedConstruct.REIFIED_TYPE_PARAMETER` / a reified type
   parameter): `KotlinToScala3MapperTest.kt:158-181`, `GenericSignatureAcceptanceTest.kt:63-76,233-265`,
   `UnsupportedFeatureSkipAcceptanceTest.kt:39-58,90-100`, `KettleTastyPipelineTest.kt:244-269`.

5. **15-02 acceptance** — `MultipleUpperBoundsAcceptanceTest` (rung-3, dual-channel, `-Werror`, fast leg):
   a class multi-bound + a method f-bound-component multi-bound (`Comparable<T>` + `Serializable`) + a
   one-bound-only negative control + a bad-bound refusal. Must reproduce the executed value **`14`**
   through the Kettle path.

6. **15-03 (closing)** — fast-leg full gate + fast-leg showcases + golden-byte guard set green and
   unmoved; tick BOUNDS-01 "Validated (fast leg)"; add the FEATURE-PARITY row + dated 2026-09-03 footer.
   Only 15-03 touches `.planning/REQUIREMENTS.md` / `.planning/FEATURE-PARITY.md`.

## Residual questions for 15-02

- **Open Question 3 — single-bound CLASS-level f-bound (`class Sorter<T : Comparable<T>>`).** 15-01
  measured the NATIVE Scala side only; it did not run a Kettle-side probe for this shape. `15-RESEARCH.md`
  reads `constructorLevelTypeParam` (owner = null) + `typeRef`'s `requireNotNull(owner)`
  (`Scala3TreePickler.kt` ~`:928`) as **throwing an uncaught `IllegalArgumentException` at pickling time**
  ("type-parameter reference '…' has no enclosing class to qualify it") rather than producing a located
  refusal. This is a pre-existing latent bug that Phase 16 / BOUNDS-02 owns. BOUNDS-01 fixtures avoid the
  shape entirely (Pitfall 3): every class-level fixture uses non-recursive bounds (`T <: A & B` with plain
  traits), every self-referential component (`Comparable[T]`) sits on a METHOD. **15-02 documents the
  current failure mode in its SUMMARY (confirm throw-vs-refuse with a one-off probe), does not fix it.**

- **Open Question 4 — do `kotlin.Comparable<T>` / `java.io.Serializable` map cleanly as bounds?** Expected
  **yes**. 15-01 measured the native target names (`java.lang.Comparable`, `java.io.Serializable`) and the
  `T`-encoding (`IDENTtpt -> TYPEREFdirect`). On the Kettle side, `Comparable` is in
  `Scala3TypeMapping.BUILTINS` and `Serializable` is a plain reference type with no special-case in
  `unrepresentableReason` — 15-02's `MultipleUpperBoundsAcceptanceTest` f-bound-component method fixture
  confirms it end-to-end.
