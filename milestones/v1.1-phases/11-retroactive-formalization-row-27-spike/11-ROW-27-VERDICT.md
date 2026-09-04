# Row 27 / GENINFER-01 — Go/No-Go Verdict

**Spike:** 11-02 (measurement only — NO production code merged, NO requirement ID ticked)
**Date:** 2026-08-30
**Matrix legs:** `-PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.8.4`, run independently
**Throwaway branch:** `spike/row-27-shared-typeparam` (deleted at end of 11-02 — see § Prototype)

---

## Verdict

GO.

The pre-spike hypothesis about the root cause was wrong, and the correction makes the fix *smaller* and
*safer* than the roadmap assumed. Real scalac does **not** pickle a generic class's primary-constructor
type-parameter clause as a `SHAREDtype` back-reference to the class-level `TYPEPARAM`; it writes a **fresh
`TYPEPARAM` node** in the constructor `DEFDEF` (exactly as `Scala3TreePickler` already does) and references
that node from the constructor's value-parameter types via `TYPEREFdirect` — a DEFDEF-local symbol address,
the *same* 08-06 machinery already shipped for method type parameters. The prototype (make
`primaryConstructor` pickle itself exactly like a generic method) turned all three PINNED
`GenericConstructorInferenceAcceptanceTest` cases green on **both** legs, produced **zero** regressions in
the full `./gradlew build --continue` gate on **both** legs, moved **zero** golden bytes, and left
`TastyQueryReadBackTest` and both showcases (both consumer legs) clean. There is no cross-`TEMPLATE`/`DEFDEF`
address bookkeeping and no departure from Invariant 1 beyond the one 08-06 already established.

---

## Measured ground truth (deliverable 1)

Source: `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Row27GroundTruthTest.kt` (permanent,
MEASUREMENT ONLY, carries no requirement ID). Green on **3.3.8** and **3.8.4** independently.

### `class Box[T](val x: T)` — real scalac, both legs (byte-structurally identical)

```
DEFDEF(130) name="<init>"
  TYPEPARAM(133) name="T"            <- a FRESH TYPEPARAM node (tag 133), NOT a SHAREDtype (tag 61)
    TYPEBOUNDStpt(164)                  lo/hi are interned SHAREDtype refs to Nothing / Any
  PARAM(134) name="x"
    IDENTtpt(111) name="T"
      TYPEREFdirect(63)             <- reference to T is a LOCAL-SYMBOL BYTE ADDRESS, not a by-name chain
  TYPEREF Unit
  STABLE
```

- The primary-constructor type-parameter clause tag is **`TYPEPARAM` (133)** on **3.3.8** and on **3.8.4** —
  the structure is byte-structurally identical across legs (same tag tree; only interned-name-table indices
  differ, as always).
- `SHAREDtype` (61) *does* appear in the unit, but only as ordinary interned-type de-duplication (the
  `Nothing` / `Any` bounds), **never** for the type-parameter clause itself.
- **The pre-spike hypothesis** (11-RESEARCH.md § "What is already known"; the
  `GenericConstructorInferenceAcceptanceTest` KDoc) that "the constructor `DEFDEF`'s `TYPEPARAM` clause is a
  `SHAREDtype` (tag 61) address back-reference to the class-level `TYPEPARAM` node's byte offset" **is
  false.** Real scalac writes a fresh node and shares the *symbol* via `TYPEREFdirect` from the *uses*.

### `class Pair[A, B](val a: A, val b: B)` — real scalac, both legs

- The constructor `DEFDEF` carries **two** fresh `TYPEPARAM` nodes (one per class type parameter, in
  declaration order) and **zero** `SHAREDtype` nodes in type-parameter-clause position.
- Each value parameter (`a`, `b`) references its class type parameter via `TYPEREFdirect` — one independent
  local-symbol reference per parameter.

### Does `SHAREDtype`'s nat target the `TYPEPARAM` tag byte or its length prefix?

Not applicable as posed — real scalac uses **`TYPEREFdirect`**, not `SHAREDtype`, for this. The prototype's
`TYPEREFdirect` patch targets the label at **local offset 0 of the `TYPEPARAM`'s own `Picked`, i.e. the
`TYPEPARAM` tag byte** (identical to how `defDef`/`selfReference` already resolve a method type-parameter
reference). This was confirmed **empirically**: with that target byte, the full both-legs gate,
`TastyQueryReadBackTest`, and real-scalac inference all pass; `TastyFormat.scala`'s own grammar comment for
`TYPEREFdirect` ("Reference is to definition node of symbol") is consistent with "the node's start / tag
byte". The `AstDecoder` does not expose absolute byte offsets, so this was not settled by static inspection.

---

## Prototype (deliverable 2)

**Branch:** `spike/row-27-shared-typeparam` — committed as `spike(11-02): row 27 cross-scope TYPEPARAM
share prototype (THROWAWAY)`, **deleted** after this document was written. `Scala3TreePickler.kt` and
`Scala3TypeMapping.kt` on `master` are byte-identical to their pre-11-02 state (`Scala3TypeMapping.kt` was
never touched).

### Exact `Scala3TreePickler.kt` changes (function, line, before → after)

| # | Location | Before | After |
|---|----------|--------|-------|
| 1 | `pickleClass()` (~line 124–142) | `val constructor = primaryConstructor(cls)` returns `ByteArray`; folded into the `TEMPLATE` as `plain(constructor)` | `primaryConstructor(cls)` returns `Picked`; folded in directly as `constructor` inside the existing `concatPicked(...)` list — its labels/patches bubble to `pickle()` |
| 2 | `primaryConstructor()` (~line 298) | `private fun primaryConstructor(cls): ByteArray` | `private fun primaryConstructor(cls): Picked` |
| 3 | `primaryConstructor()` body | `val typeParams = concat(cls.typeParams.map { constructorLevelTypeParam(it) })` | `val scopeId = patchScopeCounter++`; `val ctorTypeParamLabels = cls.typeParams.associate { it.name to "ctor$scopeId:${it.name}" }`; each param via `selfAwareConstructorLevelTypeParam(param, ctorTypeParamLabels)` then `.copy(labels = labels + (label to 0))` — a FRESH `TYPEPARAM` labelled at local offset 0, identical idiom to `defDef()` line ~509 |
| 4 | `primaryConstructor()` value params | `buffer { writeNat(name) } + identTpt(param.type, cls)` (→ owner-qualified by-name `IDENTtpt(T) → TYPEREF T → THIS → TYPEREF Box → TERMREFpkg`) | `concatPicked([plain(name), selfAwareTpt(param.type, cls, ctorTypeParamLabels)])` (→ `IDENTtpt(T) → TYPEREFdirect(<local addr>)` + `Patch`, for a type-param ref; unchanged for any other type) |
| 5 | `primaryConstructor()` tail | `lengthFramed(DEFDEF, buffer{name} + typeParams + clause + typeRef(Unit) + STABLE)` | `lengthFramedPicked(DEFDEF, concatPicked([plain(name)] + typeParams + [clause, plain(typeRef(Unit)), plain(STABLE)]))` |
| 6 | new helper | — | `constructorLevelTypeParamLegacy()` — a `@Suppress("unused")` one-liner keeping `constructorLevelTypeParam` referenced for a clean revert; delete on real implementation |

`classLevelTypeParam()` was **not** touched. `constructorLevelTypeParam()` stays (still used by
`selfAwareConstructorLevelTypeParam` transitively via `defDef`, and by the legacy shim). No helper between
`pickleClass`'s `TEMPLATE` and `primaryConstructor` needed threading — `caseAccessor`, `pickleParents`,
`valDef`, `mutableSetterDefDef` all stay `ByteArray` wrapped in `plain(...)`.

### Drafted second Invariant-1-exception KDoc paragraph (for Phase 16 to paste into the class KDoc)

> Phase 16 (GENINFER-02) adds a SECOND narrow exception, structurally identical to 08-06's: a generic
> class's PRIMARY CONSTRUCTOR is pickled exactly like a generic method. It gets its own `patchScopeCounter`
> scope; each class type parameter is re-emitted in the constructor `DEFDEF` as a FRESH `TYPEPARAM` node
> (real scalac does the same — `Row27GroundTruthTest`), labelled at local offset 0; and every constructor
> value-parameter type that references one of those parameters is written `IDENTtpt(name) →
> TYPEREFdirect(<address>)` via `selfAwareTpt`, not the owner-qualified by-name `Box#T` chain `identTpt`
> produced before. Reference and target are both inside the one `DEFDEF`, so this is still DEFDEF-local:
> `pickle()`'s single `resolvePatches()` call resolves it. A non-generic class emits byte-for-byte the same
> output as before.

### Prototype validation — steps (a)–(e), per leg

| Step | 3.8.4 | 3.3.8 | Notes |
|------|-------|-------|-------|
| (a) byte sanity — `:kettle-tasty-emitter:test` | PASS | PASS (via full gate) | `Scala3TreePicklerTest.GOLDEN_BOX_ASTS` (86 bytes) and `ClassPicklerTest` did NOT move: `BOX_UNIT` has type parameters but **no constructor value parameters**, and `selfAwareConstructorLevelTypeParam` emits byte-identical output to `constructorLevelTypeParam` when no bound self-references exist (labels write zero bytes, no patches). No golden-byte guard in the repo covers a generic class WITH constructor value params, so **zero golden assertions moved**. |
| (b) `TastyQueryReadBackTest` | PASS | PASS | An unchanged generic class still unpickles to an identical semantic tree. |
| (c) `GenericConstructorInferenceAcceptanceTest` (2 PINNED assertions flipped to expect success + `invokeObjectMethod`) | PASS | PASS | `new Box(Circle(1.0))` infers `T = Circle` (typechecks AND executes, `radius = 1.0`); bare `Box(Circle(1.0))` (Creator Application) infers AND executes; the explicit-type-argument control (line 88) still passes. |
| (d) both legs for (b) + (c) | — | — | Covered above: 3.3.8 and 3.8.4 give the SAME answer. SIP-46 creator-application solver differences did not matter here. |
| (e) generic DATA class companion `apply` | PASS (prototype) / **PASS on baseline `master` too** | PASS on baseline `master` | `data class DataBox<out T>(val value: T)` + `val b: DataBox[Circle] = DataBox(new Circle(1.0))` infers on the UNMODIFIED baseline, both legs. The synthesized companion `apply` is emitted via `defDef`, which already carries the 08-06 self-reference machinery — it does NOT share the primary-constructor defect. |

---

## Regression list (deliverable 3)

Full gate, prototype branch, each leg sequentially (never concurrent — 08-05 / 08-10 hazard):

```
./gradlew build --continue -PscalaTestVersion=3.8.4     -> BUILD SUCCESSFUL (6m47s)
./gradlew build --continue -PscalaTestVersion=3.3.8     -> BUILD SUCCESSFUL (6m24s)
examples/feature-showcase/run.sh                        -> clean (3.3.8 consumer leg)
examples/arrow-showcase/run.sh                          -> clean (3.3.8 consumer leg)
scala-cli run examples/feature-showcase/.../Main.scala --scala 3.8.4  -> clean
scala-cli run examples/arrow-showcase/.../Main.scala   --scala 3.8.4  -> clean
```

**Newly-red tests: 0. Expected golden-byte movement: 0. Genuine semantic regressions: 0.**

| test | module | leg(s) red | failure | root cause | expected-vs-genuine |
|------|--------|-----------|---------|-----------|---------------------|
| `Scala3TreePicklerTest` (`GOLDEN_BOX_ASTS`, 86 bytes) | kettle-tasty-emitter | none | — | golden `BOX_UNIT` has no ctor value params; `selfAwareConstructorLevelTypeParam` is byte-identical to `constructorLevelTypeParam` with no bound self-ref | n/a — no movement |
| `ClassPicklerTest` | kettle-tasty-emitter | none | — | frozen Phase-2 pickler, untouched | n/a |
| `MirrorAcceptanceTest` | kettle-compiler-plugin | none | — | `Mirror.Product`/`Mirror.Sum` synthesis unaffected — symbol identity of the ctor tparam does not leak into `Mirror` | n/a |
| `NestedSealedHierarchyAcceptanceTest` | kettle-compiler-plugin | none | — | generic sealed roots unaffected | n/a |
| `NestedSubtypeAcceptanceTest` | kettle-compiler-plugin | none | — | `@Child` resolution unaffected | n/a |
| `MultiFileSealedHierarchyAcceptanceTest` | kettle-compiler-plugin | none | — | unaffected | n/a |
| `NestedSealedExhaustivenessAcceptanceTest` | kettle-compiler-plugin | none | — | unaffected | n/a |
| `TastyQueryReadBackTest` | kettle-testkit | none | — | unchanged generic class unpickles identically (validation step b) | n/a |
| `NestedClassShapeAcceptanceTest` | kettle-compiler-plugin | none | — | `TEMPLATE` child order / `TYPEPARAM` placement in the ctor unchanged (fresh node, same slot) | n/a |
| `ArrowShapeGroundTruthTest` | kettle-tasty-emitter | none | — | measures real scalac, not Kettle output | n/a |
| `AppliedGenericShapeAcceptanceTest` | kettle-compiler-plugin | none | — | applied generic types in signatures unaffected | n/a |
| `GenericSignatureAcceptanceTest` | kettle-compiler-plugin | none | — | generic signatures unaffected | n/a |
| `GenericConstructorInferenceAcceptanceTest` | kettle-compiler-plugin | none (with flipped assertions) | — | the prototype's target: all three cases green both legs | **the intended change** |
| `CaseClassGroundTruthTest` | kettle-tasty-emitter | none | — | measures real scalac | n/a |
| `SealedGroundTruthTest` | kettle-tasty-emitter | none | — | measures real scalac | n/a |
| `EnumGroundTruthTest` | kettle-tasty-emitter | none | — | measures real scalac | n/a |
| `Scala3ShapeGroundTruthTest` | kettle-tasty-emitter | none | — | measures real scalac | n/a |
| `CaseClassShapeAcceptanceTest` | kettle-tasty-emitter | none | — | real-scalac round trip of a generic case class still accepted both legs | n/a |
| `examples/feature-showcase` | example | none (3.3.8 + 3.8.4 consumer) | — | full end-to-end run clean | n/a |
| `examples/arrow-showcase` | example | none (3.3.8 + 3.8.4 consumer) | — | real vendored Arrow, both consumer legs clean | n/a |

---

## Open sub-questions answered

- **Per-leg `SHAREDtype`/inference-acceptance answer (REQUIRED line):**
  on **3.3.8: yes**, on **3.8.4: yes**. The prototype's `TYPEREFdirect`-based primary-constructor type
  parameter is accepted for type-argument inference by both scalac 3.3.8 and 3.8.4; `new Box(x)` and bare
  `Box(x)` both infer and execute on both legs. (Note the mechanism is `TYPEREFdirect`, not `SHAREDtype` —
  see § Measured ground truth.)
- **Does `Pair[A, B]` need one patch per parameter?** Yes — one independent `TYPEPARAM` label + one
  `TYPEREFdirect` patch per class type parameter, exactly as the prototype's
  `cls.typeParams.associate { ... }` produces. Real scalac writes two fresh `TYPEPARAM` nodes too.
- **Does partial inference work?** Full inference of all class type parameters from the constructor
  arguments works (measured: `Box[T]` single param; `Pair` two params covered structurally by
  `Row27GroundTruthTest`). Genuine *partial* application (`Pair[String, ?]`) was not separately exercised;
  Phase 16 should add one acceptance case, but there is no reason from the pickle shape to expect it to
  differ from native scalac.
- **Generic-data-class companion `apply` (Task 2e), prototype AND baseline:** on the **baseline `master`**
  (no prototype), `DataBox(Circle(1.0))` **already infers** on both 3.3.8 and 3.8.4 — the synthesized
  companion `apply` is emitted through `defDef` and already carries the 08-06 self-reference machinery, so
  it never had the fresh-symbol defect. On the **prototype branch** it also infers (unchanged). The row-27
  defect is **specific to `primaryConstructor`** (`new C(...)` / Creator Application against the class's own
  constructor); the companion `apply` path is not affected and needs no work in Phase 16.

---

## What Phase 16 must do

### On GO (this verdict) — ordered change list

1. Re-apply the six `Scala3TreePickler.kt` changes in § Prototype (the table is the spec). Drop the
   `constructorLevelTypeParamLegacy` shim; instead just accept that `constructorLevelTypeParam` is reached
   only transitively, or inline it.
2. Add the drafted "second Invariant-1 exception" paragraph (§ Prototype) to the `Scala3TreePickler` class
   KDoc.
3. Un-PIN `GenericConstructorInferenceAcceptanceTest`: flip the two `assertFalse(compiled.success)` cases
   (lines ~117, ~149) to `assertTrue` + `invokeObjectMethod` asserting `radius == 1.0`; rewrite the class
   KDoc from "PINS the current broken behaviour" to "verifies row 27 is fixed". Keep the line-88
   explicit-type-argument control as-is.
4. Add a `Pair[A, B]` two-type-parameter acceptance case and one partial-application case.
5. `FEATURE-PARITY.md` row 27: flip to ✅ Complete, update the dated footer.
6. Tests that need updating and roughly how many:
   - **Golden-byte:** none of the *existing* golden arrays move (`BOX_UNIT` has no ctor value params). If
     Phase 16 wants a golden guard for the new shape, ADD one new `GOLDEN_GENERIC_CTOR_ASTS`-style array in
     `Scala3TreePicklerTest` (~1 new test) rather than editing an existing one.
   - **Ground-truth (`*GroundTruthTest`):** 0 — they measure real scalac, which is unchanged.
   - **Acceptance:** ~1–3 edits — `GenericConstructorInferenceAcceptanceTest` (flip + extend), optionally a
     new `Pair`-shaped case; every other acceptance test already uses the always-working explicit form and
     stays green (measured — full gate, both legs, zero regressions).
   - Full `./gradlew build --continue` on **3.3.8** and **3.8.4** + both showcases on both consumer legs as
     the phase gate (measured cost: ~7 min per leg).
7. F-bounds (BOUNDS-02 / Pitfall 7 "method-level f-bounded self-reference"): the symbol-identity model is
   now settled — method-level and constructor-level type-parameter self-reference both use the one 08-06
   `Picked`/`Patch`/`TYPEREFdirect` mechanism. Phase 16 can scope f-bounds against that model directly.

### On NO-GO (not this verdict, retained for completeness)

Were the verdict NO-GO: `new Box[Circle](...)` would be documented as the permanent supported form,
`FEATURE-PARITY.md` row 27 marked won't-fix, and GENINFER-02 **descoped, not failed** — Phase 16 would ship
intersection bounds + class-level f-bounds only, and the method-level f-bounded self-reference would stay
refused. This branch of the decision is moot given the measured GO evidence above.
