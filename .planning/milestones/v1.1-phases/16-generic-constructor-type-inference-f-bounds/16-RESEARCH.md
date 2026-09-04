# Phase 16: Generic-Constructor Type Inference & F-Bounds — Research

**Researched:** 2026-09-03
**Domain:** Kettle TASTY pickler (`Scala3TreePickler.kt`) — primary-constructor type-parameter pickling; the one Invariant-1-adjacent change of v1.1
**Confidence:** HIGH (all findings read directly from current repo source at commit `7882e48`; the Phase 11 verdict's mechanism is confirmed against today's code)

---

<user_constraints>
## User Constraints (from 16-CONTEXT.md)

### Locked Decisions

**Ground-truth / prototype first**
- Re-dump the row-27 shape from `Row27GroundTruthTest` (permanent, already in tree, MEASUREMENT ONLY) and re-confirm on both legs before touching production — the verdict is ~1 month old.
- A ground-truth/prototype plan carries NO requirement ID (11-01/12-01/13-01/14-01/15-01 precedent).
- Re-measure the class-level f-bound throw (15-01 OQ3) directly at the Kettle level (not just native Scala) so the fix target is precise.

**GENINFER-02 — the pickler change**
- Follow the verdict's "What Phase 16 must do" section exactly. Pickle `primaryConstructor` with the same generic-method machinery (`patchScopeCounter` scope, fresh labelled `TYPEPARAM`s via the 08-06 `Picked`/`Patch`/`resolvePatches` mechanism, `selfAwareTpt` param types).
- **NO `Scala3TypeMapping.kt` change** (verdict measured this).
- **NO cross-`TEMPLATE`/`DEFDEF` address bookkeeping** and **no departure from Invariant 1** beyond the one 08-06 already established (a same-DEFDEF method-type-parameter self-reference). If the implementation starts to require genuine cross-scope symbol sharing, STOP — that contradicts the verdict and needs re-measurement.
- `Row27GroundTruthTest` stays MEASUREMENT-ONLY and unedited; it is the regression pin.

**BOUNDS-02**
- Class-level f-bounds: give `constructorLevelTypeParam` / the ownerless path a real owner/label scope as a side effect of the GENINFER-02 change; the `requireNotNull(owner)` throw becomes a resolved `TYPEREFdirect` / label reference.
- Method-level f-bounded self-reference: measure whether `selfAwareConstructorLevelTypeParam` already handles it; ship if clean, refuse-with-located-diagnostic if not (success criterion 3 allows either).
- The intersection-bound work from Phase 15 (`ANDtype` / slot-aware `&[A,B]`) is DONE and must not regress — an f-bound can also be a multi-bound (`where T : Comparable<T>, T : Serializable`), so BOUNDS-02's tests should include a multi-bound-with-f-bound-component case and confirm Phase 15's encoding still holds.

**The regression surface (this is the risky phase)**
- MANDATORY guard, re-run every time: `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, the nested-sealed tests, `Scala3TreePicklerTest` + all `*GroundTruthTest` golden bytes, the full Arrow acceptance suite, `Row27GroundTruthTest`, `IntersectionBoundGroundTruthTest` (Phase 15).
- The closing plan proves 0 golden-byte movement for every generic class that is NOT a type-argument-inference target — the verdict already showed the prototype achieved this.

**Verification policy (per STATE.md § "v1.1 Phases 14-17 — fast-leg-only execution")**
- Ground-truth/prototype test classes run BOTH legs (the row-27 shape is leg-compared by design; cheap targeted runs).
- Full `./gradlew build` gates + showcase rebuilds run FAST LEG (3.8.4) ONLY. GENINFER-02 / BOUNDS-02 ticks in the closing plan are provisional ("Validated (fast leg)") until Phase 18 confirms on 3.3.8.
- **Caveat:** GENINFER-02 is the milestone's ONE Invariant-1-adjacent / pickler-symbol change. The fast-leg-only policy still applies (user's explicit decision), but the planner should make the closing plan's regression guard especially thorough on the fast leg, and flag in the Phase 18 handoff that this phase's both-legs confirmation is the highest-priority item in the Phase 18 batch.

**Structure**
Ground-truth/prototype plan (no req ID) → GENINFER-02 implementation → BOUNDS-02 implementation (may merge with GENINFER-02 if they truly share one pickler change) → closing plan (only one with `requirements: [GENINFER-02, BOUNDS-02]`; fast-leg gate + showcases; ticks both; updates FEATURE-PARITY.md row 27 + the f-bounds row + dated footer).

### Claude's Discretion
None called out explicitly in CONTEXT.md beyond "BOUNDS-02 implementation may merge with GENINFER-02 if they truly share one pickler change" (research finding below: **they do share one change** — see §3).

### Deferred Ideas (OUT OF SCOPE)
- Multi-type-parameter inference (`Pair[A,B]`) beyond the single-type-parameter case the requirement names. (Note: `Row27GroundTruthTest` still measures `Pair` structurally as a regression pin — that stays. What is out of scope is a *Kettle acceptance test* asserting `Pair(a, b)` inference.)
- Method-level f-bounded self-reference IF the shared-symbol mechanism doesn't resolve it cleanly — refused with a located diagnostic, deferred to v2.
- Any genuine cross-`TEMPLATE`/`DEFDEF` symbol-sharing architecture (the pre-spike hypothesis, now known wrong).
- Anything in Phases 17-18.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description (verbatim from REQUIREMENTS.md) | Research Support |
|----|--------------------------------------------|------------------|
| **GENINFER-02** *(gated on GENINFER-01 = "go" — verdict was GO)* | A Scala consumer can construct a Kettle-emitted single-type-parameter generic class with the type argument inferred — `Box(Circle(1.0))` and `new Box(Circle(1.0))` both resolve `T = Circle`. | §1 (root cause confirmed in current code), §2 (08-06 machinery to reuse), §3 (the exact diff), §5 (`Row27GroundTruthTest` shape), §6 (`GenericConstructorInferenceAcceptanceTest` — the 2 pinned tests to flip). |
| **BOUNDS-02** *(gated on GENINFER-01 outcome)* | A class-level f-bounded type parameter (`class Sorter<T : Comparable<T>>`) is emitted correctly; method-level f-bounded self-reference is included only if the GENINFER spike resolves the shared-symbol mechanism, otherwise it stays refused. | §3 (the GENINFER-02 change fixes the class-level throw — confirmed same fix), §4 (Phase 15 `ANDtype` interaction — already wired), §7 (method-level f-bound — machinery already present, likely near-free). |

REQUIREMENTS.md notes both are `Phase 16 / Pending`. BOUNDS-02's traceability note: "class-level f-bounds ship regardless; method-level f-bounded self-reference ships only if the shared-symbol mechanism resolves (it shares machinery with GENINFER-02), otherwise stays refused with a located diagnostic."
</phase_requirements>

---

## Summary

The Phase 11 spike's corrected root-cause hypothesis is **confirmed against today's `Scala3TreePickler.kt`** (commit `7882e48`, post Phase 15). Nothing Phase 15 changed invalidates the verdict; Phase 15 *added helpers that Phase 16 now gets for free* (`selfAwareTypeRef`, `upperBoundTreePicked`, `andTypePicked` all already route through the 08-06 self-reference machinery).

**The defect (row 27, GENINFER-02):** `primaryConstructor()` (`Scala3TreePickler.kt:298`) writes each class type parameter into the constructor `DEFDEF` via `constructorLevelTypeParam(it)` (`:300`, a plain `ByteArray`, no label scope), and writes every constructor value-parameter type via `identTpt(param.type, cls)` (`:313`). For a value parameter typed `T`, `identTpt` → `typeRef(T, owner = cls)` produces the **owner-qualified by-name chain** `IDENTtpt T → TYPEREF T → THIS → TYPEREF Box → TERMREFpkg` — i.e. the class *member projection* `Box#T`, not the constructor's own type-parameter symbol. That is the measured `Found: Circle, Required: Nothing & Box#T` inference failure.

**The fix (GENINFER-02):** make `primaryConstructor()` pickle itself **exactly like `defDef()` does for a generic method** — mint `val scopeId = patchScopeCounter++`, build a labels map, write the type-param clause via `selfAwareConstructorLevelTypeParam(param, labels).copy(labels = labels + (label to 0))` (verbatim idiom from `defDef` `:509–513`), write value-parameter types via `selfAwareTpt(param.type, cls, labels)` instead of `identTpt`, and return a `Picked` that `pickleClass` folds directly into the `TEMPLATE`'s `concatPicked` so the patches/labels bubble to `pickle()`'s single `resolvePatches()`. The verdict measured ~53 lines, one function + one call site.

**BOUNDS-02 shares that exact fix.** `class Sorter<T : Comparable<T>>` **throws an uncaught `IllegalArgumentException` today** — `primaryConstructor` → `constructorLevelTypeParam(param)` → `upperBoundTree(param, owner = null)` → `typeRef(Comparable[T], null)` → `appliedType` → `typeRef(T, owner = null)` → `requireNotNull(owner)` at `:987` ("type-parameter reference 'T' has no enclosing class to qualify it"). Routing the constructor type-param clause through `selfAwareConstructorLevelTypeParam` (which calls `upperBoundTreePicked` → `selfAwareTypeRef(T, null, labels)` → finds `T` in the labels map → emits a `TYPEREFdirect` self-reference **instead of calling `typeRef`**) removes the throw. So **GENINFER-02 and BOUNDS-02's class-level half are one change**; the planner can merge them.

**Method-level f-bounded self-reference (`fun <T : Comparable<T>> f()`):** the machinery is **already present and already exercised**. `defDef` → `selfAwareConstructorLevelTypeParam` → `upperBoundTreePicked` → `andTypePicked`/`selfAwareTypeRef` already resolve a method type-param `T` appearing in its own (or a sibling's) bound. Arrow's `Atomic.update` `<V, U: V, R>` proves the sibling case ships today; Phase 15's `MultipleUpperBoundsAcceptanceTest` fixture 2 (`fun <T> maxOf(...) where T : Comparable<T>, T : Serializable`) proves the multi-bound self-ref case. Phase 16 needs a **single-bound** method f-bound acceptance test (`fun <T : Comparable<T>>`) — expected green with **zero production change**; if green, BOUNDS-02's method-level half ships for free.

**Primary recommendation:** Structure as 4 plans — (16-01) ground-truth/prototype (no req ID): re-run `Row27GroundTruthTest` both legs, add a Kettle-level probe pinning the current `class Sorter<T : Comparable<T>>` throw + the current `GenericConstructorInferenceAcceptanceTest` red state, spike the `primaryConstructor`→`Picked` change on a throwaway branch, confirm 0 golden movement. (16-02) GENINFER-02 + BOUNDS-02 class-level f-bound as **one merged pickler change** (they share the exact diff). (16-03) BOUNDS-02 method-level f-bound: add the single-bound acceptance test; ship if green, refuse-with-diagnostic if not. (16-04) closing: fast-leg full gate + showcases, flip `GenericConstructorInferenceAcceptanceTest`, add `Pair`/partial acceptance cases, tick GENINFER-02 + BOUNDS-02 "Validated (fast leg)", FEATURE-PARITY row 27 + f-bounds row + dated footer.

---

## §0. Current repo state (concurrency note — READ FIRST)

Phase 15 is executing **concurrently** with Phase 16 planning. As of this research (commit `7882e48`):

| Commit | What landed | Relevant to Phase 16 |
|--------|-------------|----------------------|
| `3c0ab0d` feat(15-02) | `Scala3TypeParam.additionalUpperBounds` model field; `mapTypeParam` builds intersections instead of refusing `MULTIPLE_UPPER_BOUNDS`; `typeParamIsMappable` size cap dropped | The model + mapper Phase 16 builds on |
| `a88c035` feat(15-02) | `Scala3TreePickler`: new `andType` / `upperBoundTree` (ByteArray) + `andTypePicked` / `upperBoundTreePicked` (Picked) helpers, wired into all 3 type-param writer sites; `IntersectionBoundShapeAcceptanceTest.kt` created | **`upperBoundTreePicked` is exactly what `primaryConstructor` will call** once it switches to `selfAwareConstructorLevelTypeParam` |
| `7882e48` test(15-02) | flipped the 3 stale `MULTIPLE_UPPER_BOUNDS` compiler-plugin tests (`GenericSignatureAcceptanceTest`, `KettleTastyPipelineTest`, `UnsupportedFeatureSkipAcceptanceTest`) to a reified-type-param negative case | Test-file churn; not a Phase 16 concern |

**Not yet landed (Phase 15 still open):** `15-02-SUMMARY.md` does not exist; `MultipleUpperBoundsAcceptanceTest.kt` does not exist yet; 15-03 (closing, ticks BOUNDS-01, touches REQUIREMENTS.md / FEATURE-PARITY.md) has not run. **Phase 16 planning must not touch REQUIREMENTS.md / FEATURE-PARITY.md rows Phase 15 owns, and 16-01 should re-read the final `Scala3TreePickler.kt` + Phase-15 test state at execution time** (line numbers below are current at `7882e48` and may drift by a few lines when 15-03 lands doc-only changes — 15-03 changes no production code per its plan).

The verdict's line numbers ("~124–142", "~298", "~300", "~313", "~928–931") are **~1 month + one Phase-15 edit stale**. Current numbers are in §1–§3 below; trust these.

---

## §1. The current `Scala3TreePickler.primaryConstructor` writer (GENINFER-02 target)

**File:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`

### `primaryConstructor()` — `:298–323` (verbatim structure)

```kotlin
private fun primaryConstructor(cls: Scala3ClassDef): ByteArray {           // :298  <- returns ByteArray
    val nameRef = names.utf8(CONSTRUCTOR_NAME)                             // :299  interns "<init>" first
    val typeParams = concat(cls.typeParams.map { constructorLevelTypeParam(it) })  // :300  PLAIN, no label scope
    val clause =
        if (cls.ctorParams.isEmpty()) {
            buffer { it.writeByte(TastyFormat.EMPTYCLAUSE()) }
        } else {
            concat(
                cls.ctorParams.map { param ->
                    lengthFramed(
                        TastyFormat.PARAM(),
                        buffer { it.writeNat(names.utf8(param.name)) } + identTpt(param.type, cls),  // :313  <- THE DEFECT
                    )
                },
            )
        }
    val content =
        buffer { it.writeNat(nameRef) } + typeParams + clause +
            typeRef(Scala3TypeRef.UNIT, owner = null) +
            buffer { it.writeByte(TastyFormat.STABLE()) }
    return lengthFramed(TastyFormat.DEFDEF(), content)
}
```

### How a `T`-typed constructor value parameter is written TODAY (confirmed)

`identTpt(param.type, cls)` (`:956–963`):
```kotlin
private fun identTpt(ref, owner): ByteArray =
    buffer { IDENTtpt; writeNat(names.utf8(ref.simpleName)) } + typeRef(ref, owner)
```
`typeRef(T, owner = cls)` (`:965–1007`): `T.isTypeParamRef == true`, `ref.owner == null`, but `owner` param is the non-null `cls`, so it does **not** hit `requireNotNull` — it falls to `:986–1006`:
```
enclosing = cls
enclosingRef = Scala3TypeRef(cls.packageName, cls.simpleName)   // top-level class
→ writes: TYPEREF T  +  THIS  +  (TYPEREF Box -> TERMREFpkg <pkg>)
```
Net emitted tree for the `x: T` parameter: `PARAM x → IDENTtpt "T" → TYPEREF "T" → THIS → TYPEREF "Box" → TERMREFpkg "<pkg>"`. **This is the member projection `Box#T`.** The verdict's stated root cause is exactly right and unchanged by Phase 15.

### The measured target shape (real scalac, `Row27GroundTruthTest`)

```
DEFDEF "<init>"
  TYPEPARAM "T"                    <- FRESH node (tag 133), like a generic method's
    TYPEBOUNDStpt
  PARAM "x"
    IDENTtpt "T"
      TYPEREFdirect(<local addr>)  <- DEFDEF-local symbol address to the fresh TYPEPARAM's tag byte
  TYPEREF Unit
  STABLE
```

### `primaryConstructor` is called from exactly ONE place

`grep primaryConstructor kettle-tasty-emitter/src/main` → `pickleClass():124` only (`val constructor = primaryConstructor(cls)`), folded at `:139` as `plain(constructor)` inside the `TEMPLATE`'s `concatPicked(...)`. Changing the return type to `Picked` means `:139` drops the `plain(...)` wrapper. `pickleClass` already returns `Picked` and already runs `concatPicked`, so patches/labels bubble to `pickle()` (`:96–112`) which calls `resolvePatches(...)` exactly once at the true ASTs-section origin (`:111`). No other plumbing.

### `kettle-model` — NO change needed (Question 9 answer: confirmed)

`Scala3ClassDef` (`Scala3Tree.kt:468`) already carries `typeParams: List<Scala3TypeParam>` (`:472`) and `ctorParams: List<Scala3Param>` (`:481`). `Scala3TypeParam` (`:127`) and `Scala3TypeRef` (`:53`, with `isTypeParamRef` / `Scala3TypeRef.typeParam(name)` at `:109`) already express everything. The primary constructor is **derived** from `Scala3ClassDef` inside the pickler — it is not a distinct model node. `Scala3Tree.kt:219–220` even says so explicitly: "the primary constructor is still written separately from `Scala3ClassDef.ctorParams` by `Scala3TreePickler.primaryConstructor`". **This is a purely pickler-internal change.** The verdict's implication is correct.

---

## §2. The 08-06 method-type-parameter machinery to reuse

All in `Scala3TreePickler.kt`. Read every one:

| Element | Location | What it does |
|---------|----------|--------------|
| `patchScopeCounter` | `:86` (instance field) | `var`, incremented once per `defDef` call → a unique label namespace per DEFDEF so two sibling generic methods both declaring `"A"` never collide. Label strings only; **never written to bytes**. |
| `Picked` | `:1093` | `data class Picked(bytes, patches: List<Patch>, labels: Map<String,Int>)` — a byte seq + pending address writes + label offsets, all LOCAL to `bytes`, shifted automatically by `concatPicked` / `lengthFramedPicked`. |
| `Patch` | `:1086` | `data class Patch(placeholderOffset: Int, targetLabel: String)` — "at this offset, write the absolute address recorded under this label". |
| `plain(bytes)` | `:1100` | `Picked(bytes)` with no patches/labels. |
| `concatPicked(parts)` | `:1103` | concatenates, shifting each part's patches + labels by its start offset. |
| `lengthFramedPicked(tag, content)` | `:1118` | `lengthFramed` for `Picked` — prepends tag+length, shifts content's patches/labels. |
| `resolvePatches(picked)` | `:1136` | physically writes each patch's target address via `TastyBuffer.putNat` (dotc's own fixed-width primitive). No-op if no patches. Called ONLY by `pickle()` `:111`. |
| `selfReference(ref, label, wrapInIdentTpt)` | `:1213` | emits `[IDENTtpt name]? + TYPEREFdirect + addrPlaceholder()` and returns a `Picked` with one `Patch(placeholderOffset, label)`. |
| `selfAwareTpt(ref, owner, labels)` | `:1160` | tree-position: if `ref` is a type-param ref whose name is in `labels` → `selfReference(..., wrapInIdentTpt = true)`; if applied → `selfAwareApplied`; else `plain(tpt(ref, owner))`. |
| `selfAwareTypeRef(ref, owner, labels)` | `:1176` | nested-argument position (no `IDENTtpt` sugar): same logic, `wrapInIdentTpt = false`; else `plain(typeRef(ref, owner))`. |
| `selfAwareApplied(ref, owner, labels)` | `:1187` | `appliedType` recursing through `selfAwareTypeRef` so `Box[A]` / `Comparable[T]` args resolve. |
| `selfAwareConstructorLevelTypeParam(param, labels)` | `:921–939` | `constructorLevelTypeParam` but writes the bound via `selfAwareTypeRef(lo)` + `upperBoundTreePicked(param, labels)` (hi). Returns `Picked`. **Currently called ONLY by `defDef`** (`:511`). |
| `upperBoundTreePicked` / `andTypePicked` | `:832 / :843` | Phase 15's `Picked` intersection writers — already route every operand through `selfAwareTypeRef`. |

### What a generic METHOD's DEFDEF does that a generic class's primary constructor does NOT

`defDef()` `:405–533` (the shape to copy — lines are current):

```kotlin
val scopeId = patchScopeCounter++                                                  // :416
val methodTypeParamLabels = def.typeParams.associate { it.name to "defdef$scopeId:${it.name}" }  // :417
// ... clauses via selfAwareTpt(cp.type / rp.type / param.type / def.returnType, owner, methodTypeParamLabels) ...
val typeParams =
    def.typeParams.map { param ->                                                  // :509–513
        val picked = selfAwareConstructorLevelTypeParam(param, methodTypeParamLabels)
        picked.copy(labels = picked.labels + (methodTypeParamLabels.getValue(param.name) to 0))  // label at LOCAL offset 0 = the TYPEPARAM's own tag byte
    }
val content = concatPicked(listOf(plain(name)) + typeParams + listOf(contextClause, ..., clause, selfAwareTpt(returnType,...), flags))
return lengthFramedPicked(TastyFormat.DEFDEF(), content)                            // :533  <- Picked, NOT resolved here
```

**The delta for `primaryConstructor`** ("make it pickle itself exactly like a generic method"):

1. `scopeId`/`labels` — `primaryConstructor` has neither. Add both, keyed `"ctor$scopeId:${name}"` (any prefix works — label strings never hit bytes; matching the verdict's prototype naming is fine).
2. type-param clause — currently `concat(cls.typeParams.map { constructorLevelTypeParam(it) })` (plain). Becomes the `defDef` `:509–513` idiom verbatim (`selfAwareConstructorLevelTypeParam` + `.copy(labels = ... + (label to 0))`).
3. value-param types — currently `identTpt(param.type, cls)`. Becomes `selfAwareTpt(param.type, cls, ctorTypeParamLabels)` (returns `Picked`; a non-type-param type degrades to `plain(tpt(...))` = byte-identical).
4. return type — `typeRef(Scala3TypeRef.UNIT, null)` stays (Unit is not a type-param ref; no change needed, but wrapping in `plain(...)` for the `concatPicked`).
5. `STABLE` byte — unchanged, wrap in `plain(...)`.
6. return `lengthFramedPicked(TastyFormat.DEFDEF(), content)` (Picked) instead of `lengthFramed(...)` (ByteArray).
7. `pickleClass:139` — `plain(constructor)` → `constructor`.

The verdict's 6-row prototype table (`11-ROW-27-VERDICT.md` § Prototype) maps 1:1 onto this. Drop the `constructorLevelTypeParamLegacy` shim it mentions — `constructorLevelTypeParam` stays reachable transitively (see §4).

### Byte-order vs intern-order caveat (worth the planner's awareness; verdict already proved it empirically)

`defDef` interns clause/param names BEFORE the type-param names (the `val`s at `:425/:455/:473` run before `:509`), yet writes `[name, typeParams, clauses...]`. `primaryConstructor` after the change will do the same. This mismatch is **harmless**: no golden byte array covers a generic class *with constructor value parameters* (`Scala3TreePicklerTest`'s `BOX_UNIT` has type params but **empty `ctorParams`** — confirmed `:661–665` "an isCase false class with empty ctorParams still pickles the golden Box bytes"; and `CaseClassShapeAcceptanceTest`'s `Point` is non-generic). Name-table order only matters for matching a frozen golden. The prototype measured **0 golden-byte movement** and this is why.

### `patchScopeCounter` ordering shift (safe)

`pickleClass` evaluates `primaryConstructor(cls)` (`:124`) BEFORE `cls.methods.map { defDef(it, cls) }` (`:126`). After the change the constructor consumes `scopeId = 0` and the first method gets `scopeId = 1` (was `0`). `scopeId` appears only in label map keys, never bytes → **zero output change**. Note for the planner in case a reviewer asks.

---

## §3. The `requireNotNull(owner)` throw — BOUNDS-02 class-level f-bound (`class Sorter<T : Comparable<T>>`)

### The throw site — `typeRef()` `:986–989`

```kotlin
private fun typeRef(ref: Scala3TypeRef, owner: Scala3ClassDef?): ByteArray {
    requireSupportedReference(ref)
    if (ref.isApplied) return appliedType(ref, owner)               // :970
    val refOwner = ref.owner
    if (refOwner != null) { ... }                                   // :972
    if (!ref.isTypeParamRef) { ... top-level TYPEREF/TERMREFpkg ... } // :978
    val enclosing =
        requireNotNull(owner) {                                     // :987  <- THROWS
            "type-parameter reference '${ref.simpleName}' has no enclosing class to qualify it"
        }
    ...
}
```

### The exact call path that reaches it with `owner == null` for `class Sorter<T : Comparable<T>>`

1. `pickleClass(Sorter)` → `primaryConstructor(Sorter)` `:124`.
2. `primaryConstructor` → `concat(cls.typeParams.map { constructorLevelTypeParam(it) })` `:300`.
3. `constructorLevelTypeParam(param = T:Comparable[T])` `:894–905`:
   ```kotlin
   val bounds = lengthFramed(TYPEBOUNDStpt(),
       typeRef(param.lowerBound, owner = null) + upperBoundTree(param, owner = null))   // :899
   ```
4. `upperBoundTree(param, owner = null)` `:812–820` → `additionalUpperBounds` empty → `typeRef(param.upperBound = Comparable[T], owner = null)`.
5. `typeRef(Comparable[T], null)` → `ref.isApplied` → `appliedType(Comparable[T], owner = null)` `:1015–1024`:
   ```kotlin
   typeRef(head = Comparable, owner) + concat(ref.typeArguments.map { typeRef(it, owner) })  // owner still null
   ```
6. `typeRef(T, owner = null)` → `T.isTypeParamRef == true`, `T.owner == null`, `!isTypeParamRef` false → **`requireNotNull(owner = null)` throws `IllegalArgumentException`**.

**Confirmed end-to-end:** extraction (`IrModuleExtractor.toKTypeRef:610–632` — a type-parameter classifier → `KTypeRef.typeParameter(name)`, args recursed) and the mapper (`mapTypeParam:1371–1407` — **no self-referential-bound guard**; `Comparable<T>` is representable, `T` arg → `Scala3TypeRef.typeParam("T")`) both pass it straight through to the pickler, which throws. It is an **uncaught crash of the whole emit**, not a `UnsupportedConstruct` located refusal. This matches 15-01 OQ3 / `15-ANDTYPE-VERDICT.md` § "Residual questions" exactly. 16-01 must pin this at the Kettle level (throw vs refuse) before the fix.

### The GENINFER-02 change fixes this same throw — CONFIRMED, they are ONE change

Once `primaryConstructor` writes its type-param clause via `selfAwareConstructorLevelTypeParam(param, ctorTypeParamLabels)` instead of `constructorLevelTypeParam(param)`:

- `selfAwareConstructorLevelTypeParam` `:921` → bound hi via `upperBoundTreePicked(param, methodTypeParamLabels)` `:832`.
- `additionalUpperBounds` empty → `selfAwareTypeRef(param.upperBound = Comparable[T], owner = null, labels)` `:837`.
- `selfAwareTypeRef` `:1176` → `ref.isApplied` → `selfAwareApplied(Comparable[T], null, labels)` `:1187`.
- `selfAwareApplied` recurses: `selfAwareTypeRef(T, null, labels)` → `T.isTypeParamRef` **and `labels["T"]` exists** (the ctor's own type param) → `selfReference(T, label, wrapInIdentTpt = false)` → emits `TYPEREFdirect` + a `Patch`. **`typeRef` is never called; `requireNotNull` is never reached.**
- The `Patch` resolves (via `pickleClass`→`pickle`→`resolvePatches`) to the fresh ctor `TYPEPARAM T`'s own tag byte (the `label to 0` copy at the `defDef`-style `:512` idiom).

So: **the fresh labelled `TYPEPARAM` + `selfAwareTypeRef` routing is simultaneously (a) row 27's fix and (b) the class-level f-bound throw's fix.** The planner should merge GENINFER-02 and BOUNDS-02's class-level half into one implementation plan (16-02). CONTEXT.md's "may merge with GENINFER-02 if they truly share one pickler change" → **they do.**

### One genuine open sub-question for 16-01 to measure

The **class-level `TYPEPARAM`** (in the `TEMPLATE`, written by `classLevelTypeParam(param, owner = cls)` `:863`) still writes the `Comparable<T>` bound's inner `T` as the by-name owner-qualified chain `TYPEREF T → THIS → TYPEREF Sorter → TERMREFpkg` (i.e. `Sorter#T`) — it does **not** throw (owner is non-null there) and the verdict's prototype **deliberately did not touch `classLevelTypeParam`**. 16-01 must run a Kettle-level probe: does a real Scala consumer accept + use `class Sorter<T : Comparable<T>>` when *only* the constructor clause is self-aware and the class-level clause keeps the `Sorter#T` by-name form?
- **If yes** (likely — this is the same by-name simplification Kettle uses for every class-type-param reference in member signatures, e.g. case-accessor `Box[A](value: A)` writes `A` as `Box#A` and it works): BOUNDS-02 class-level ships with the merged GENINFER-02 change, `classLevelTypeParam` untouched.
- **If no**: `classLevelTypeParam` also needs a self-aware variant — a larger change (its output is `plain(concat(typeParams))` at `pickleClass:139`, would need `Picked` bubbling from `pickleClass`). This would be a scope expansion; flag to the user per CONTEXT.md's "if the implementation starts to require genuine cross-scope symbol sharing, STOP". (It would still be *within* one TYPEDEF, not cross-TEMPLATE/DEFDEF, so arguably still Invariant-1-compatible — but it's beyond the verdict's measured prototype and needs a call.)

---

## §4. How Phase 15 changed this file — the GENINFER-02 interaction surface

Phase 15 (`a88c035`) added, all in the `// ---- type parameters ----` region (`:794–939`):

| Helper | Location | Signature | GENINFER-02 interaction |
|--------|----------|-----------|-------------------------|
| `upperBoundTree(param, owner)` | `:812` | `→ ByteArray` | Used by `classLevelTypeParam:871` + `constructorLevelTypeParam:899`. Empty `additionalUpperBounds` ⇒ `typeRef(param.upperBound, owner)` = pre-Phase-15 bytes. |
| `andType(refs, owner)` | `:823` | `→ ByteArray` | Left-nested `ANDtype(ANDtype(A,B),C)` fold, bare operands. |
| `upperBoundTreePicked(param, labels)` | `:832` | `→ Picked` | **Used by `selfAwareConstructorLevelTypeParam:931`** — which `primaryConstructor` will start calling. Empty `additionalUpperBounds` ⇒ `selfAwareTypeRef(param.upperBound, null, labels)`. |
| `andTypePicked(refs, labels)` | `:843` | `→ Picked` | Left-nested `ANDtype` fold routing every operand through `selfAwareTypeRef` → self-references in intersection operands resolve. |

**Key finding: GENINFER-02 needs NO new pickler helper.** By switching `primaryConstructor` to `selfAwareConstructorLevelTypeParam` + `selfAwareTpt`, it automatically picks up `upperBoundTreePicked` → a **constructor** type-param with an intersection bound *or* an f-bound *or* a multi-bound f-bound (`class C<T> where T : Comparable<T>, T : Serializable`) all ride the already-wired path. The `additionalUpperBounds.isEmpty()` fork in `upperBoundTree`/`upperBoundTreePicked` structurally guarantees a single-bound constructor type-param is byte-identical to today (modulo the `TYPEREFdirect`-vs-`Box#T` change GENINFER-02 intends).

**Regression risk to Phase 15:** GENINFER-02 changes `primaryConstructor`'s call from `constructorLevelTypeParam` (plain) to `selfAwareConstructorLevelTypeParam` (Picked). `classLevelTypeParam` and `constructorLevelTypeParam` themselves are **not touched**, so Phase 15's `ANDtype` class-level encoding and the `TYPEBOUNDStpt` method encoding are unaffected. `IntersectionBoundGroundTruthTest` + `IntersectionBoundShapeAcceptanceTest` + `MultipleUpperBoundsAcceptanceTest` (once it exists) must be in the mandatory guard anyway. Note: 15-01's verdict says the `ANDtype` in `TYPEBOUNDStpt` was accepted by scalac via readback — Phase 16 does not revisit that decision.

**Also aware (STATE.md open item, 12-03):** `Scala3TreePickler` emits an applied class-path mixin parent (`class X : SomeInterface<Concrete>`) inside-out → real scalac `scala.MatchError: 162` (`APPLIEDtpt`) while unpickling. This is in `pickleParents` / `classParentApply` (`:283`), a **separate** latent bug, NOT touched by GENINFER-02/BOUNDS-02 (which touch only the type-param clause + ctor value-param types). Phase 16 fixtures must avoid `class X<T> : SomeGenericInterface<T>` shapes. Flag in the Phase 16 SUMMARY that Phase 16 did not address it.

---

## §5. `Row27GroundTruthTest.kt` — the permanent measurement pin

**File:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Row27GroundTruthTest.kt` (211 lines, 3 `@Test`s). **MEASUREMENT ONLY — carries no requirement ID, not even GENINFER-01.** Stays unedited (CONTEXT.md).

It compiles real scalac source and asserts the tag tree of the *native* `.tasty`:

| Test | Fixture | Freezes |
|------|---------|---------|
| `the primary constructor of a native generic class carries a FRESH TYPEPARAM, not a SHAREDtype` | `class Box[T](val x: T)` | ctor's first type-param-clause child is `TYPEPARAM` (133), **not** `SHAREDtype` (61); the `x` PARAM subtree `contains(TYPEREFdirect)` (63); `SHAREDtype` appears somewhere in the unit (interned `Nothing`/`Any`). |
| `a two-parameter native generic class carries TWO fresh TYPEPARAMs in its primary constructor` | `class Pair[A, B](val a: A, val b: B)` | exactly 2 `TYPEPARAM`, 0 `SHAREDtype` in clause position; each of `a`, `b` PARAM subtrees `contains(TYPEREFdirect)`. |
| `records the ctor TYPEPARAM shape and TYPEREFdirect usage for the verdict document` | `class Box[T](val x: T)` | prints the full ASTs render (for the verdict doc); asserts render `contains("TYPEREFdirect")` and `contains("SHAREDtype")`. |

**It measures native scalac, which is unchanged** → it stays green regardless of what Kettle does. Its value to Phase 16 is as the **spec for the target shape** and as a leg-comparison pin (run both legs in 16-01). It does **not** pin Kettle output — so "0 golden-byte movement for unchanged generic classes" must be pinned by `Scala3TreePicklerTest` (existing goldens) + a NEW golden (see §6/§8). The decoder helpers (`Compiled`, `compile`, `flatTags`, `defDefNamed`, `typeParamClause`) are copied verbatim from `ArrowShapeGroundTruthTest`.

**Cannot run it here** (no Gradle in this research pass). 16-01 must run `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Row27GroundTruthTest' --rerun -PscalaTestVersion=3.8.4` then `=3.3.8` (sequential — concurrent-Gradle hazard) and confirm both green.

---

## §6. `GenericConstructorInferenceAcceptanceTest.kt` — the pinned gap that flips green

**File:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt` (174 lines, 3 `@Test`s).

### Fixture (`FIXTURE_SOURCE`, `:57–66`) — single-type-parameter only

```kotlin
package kettle.sample
class Box<out T>(val value: T)
class Circle(val radius: Double)
```
**`Box[T]` is the only generic shape. There is NO `Pair[A,B]` here.** GENINFER-02's requirement text is single-type-parameter; a `Pair[A,B]` acceptance case is what the verdict's "What Phase 16 must do" step 4 asks Phase 16 to *add* (and CONTEXT.md defers multi-param inference). Recommendation: add a `Pair[A,B]` case as a **secondary** assertion proving it *also* works (the verdict measured it structurally via `Row27GroundTruthTest`), but keep `Box[T]` as the headline and do not let `Pair` block the phase.

### The 3 tests

| Test | `:line` | State today | Phase 16 action |
|------|---------|-------------|-----------------|
| `an explicit type argument always works -- regression control` | `:87–114` | GREEN — `new Box[Circle](new Circle(1.0))`, `-Werror`, `invokeObjectMethod` asserts `radius == 1.0` (returns `1.0`, a `Double`). | **Keep as-is** (verdict step 3: "Keep the line-88 explicit-type-argument control"). |
| `PINNED, KNOWN GAP -- an inferred type argument via new fails to typecheck (row 27)` | `:116–146` | RED-expected — `new Box(new Circle(1.0))`, `werror = false`, `assertFalse(compiled.success)` + asserts output `contains("Box#T") || contains("Nothing")`. | **FLIP:** `assertFalse` → `assertTrue(compiled.success)`; drop the `werror = false` (use `-Werror`); add `invokeObjectMethod` asserting `1.0`; delete the `Box#T`/`Nothing` output assertion; rewrite KDoc from "PINS the current broken behaviour" to "verifies row 27 is fixed". |
| `PINNED, KNOWN GAP -- bare construction with no new also fails (Creator Applications)` | `:148–173` | RED-expected — `Box(new Circle(1.0))`, `werror = false`, `assertFalse(compiled.success)`. | **FLIP:** same as above — `assertTrue` + `-Werror` + `invokeObjectMethod` asserting `1.0`. |

The class KDoc (`:15–45`) still carries the **wrong** (pre-spike) root-cause explanation ("`SHAREDtype` address back-reference ... genuine architectural departure from Invariant 1"). 16-04 rewrites it to match `Row27GroundTruthTest`'s corrected account + the drafted second-Invariant-1-exception paragraph from `11-ROW-27-VERDICT.md` § Prototype.

`fixture()` helper asserts `out.kettleWarnings.isEmpty()` — GENINFER-02 must not introduce a warning. `kotlinStdlibJar` lazy is at `:48–55` (the standard copy-from-`Intrinsics` idiom).

### Concrete acceptance values for the planner

- `new Box(new Circle(1.0))` → infers `T = Circle`, `-Werror` clean, `invokeObjectMethod(... "run")` returns `1.0` (Double).
- `Box(new Circle(1.0))` (Creator Application, no `new`) → same.
- `new Box[Circle](new Circle(1.0))` (explicit) → still `1.0` (unchanged control).
- Both legs give the same answer (verdict § "Open sub-questions": "on 3.3.8: yes, on 3.8.4: yes"). Fast-leg-only for 16-02..04; both legs for 16-01's confirmation + deferred to Phase 18.

---

## §7. Method-level f-bounded self-reference (`fun <T : Comparable<T>> f()`) — BOUNDS-02 method half

### Does `selfAwareConstructorLevelTypeParam` already resolve `T` in a method type-param's OWN bound today? — YES (by construction)

`defDef` `:509–513`: for each `def.typeParams` param, `methodTypeParamLabels` (built `:417` from `def.typeParams.associate`) contains an entry for **every** method type param including the one being written. `selfAwareConstructorLevelTypeParam(param, methodTypeParamLabels)` `:921` writes the bound via `upperBoundTreePicked(param, methodTypeParamLabels)` `:832` → for `Comparable[T]` → `selfAwareTypeRef` → `selfAwareApplied` → `selfAwareTypeRef(T, null, labels)` → `labels["T"]` present → `selfReference(T, label, wrapInIdentTpt = false)` → `TYPEREFdirect` + `Patch`. The label `label to 0` is added to the returned `Picked` at `:512`, so the self-reference resolves to *this same TYPEPARAM's* tag byte. **The f-bound and the "sibling bound" case (`<V, U: V>`) are the identical mechanism.**

### Evidence it already ships

1. **Arrow `Atomic.update` `<V, U: V, R>`** — `kettle-compiler-plugin/src/test/resources/arrow/arrow/atomic/Atomic.kt:82` (`public inline fun <V, U: V, R> Atomic<V>.update(function: (V) -> U, transform: (old: V, new: U) -> R): R`). `U`'s bound is the sibling `V`. Proven shipping by 08-06 Task 5's full downstream gate against vendored Arrow (per `defDef`'s own KDoc `:388–403` and `selfAwareConstructorLevelTypeParam`'s KDoc `:907–920`). This is a *sibling* ref, not a true self-ref, but the label-lookup path is identical.
2. **Phase 15 `15-01` f-bound-component measurement** (`15-ANDTYPE-VERDICT.md` § "f-bound component"): native `FBound.maxOf[T <: Comparable[T] & java.io.Serializable]` — `T` inside `Comparable[T]` is `IDENTtpt "T" → TYPEREFdirect (63)`, "identical to what `selfAwareConstructorLevelTypeParam` already emits ... No new self-reference machinery is needed."
3. **Phase 15 `MultipleUpperBoundsAcceptanceTest` fixture 2** (per `15-02-PLAN.md` Task 3 Step 1): `object MaxOf { fun <T> maxOf(x: T, y: T): T where T : Comparable<T>, T : Serializable = if (x >= y) x else y }` — a **method-level multi-bound f-bound**, rung-3, expected to execute to `7`. If this lands green in Phase 15 (it is in flight), BOUNDS-02's method half is *already proven for the multi-bound case*.

### What Phase 16 (16-03) must actually do

Add a **single-bound** method f-bound acceptance test — `fun <T : Comparable<T>> maxOf(a: T, b: T): T` (no `Serializable`, so `additionalUpperBounds` empty → `upperBoundTreePicked` takes the `selfAwareTypeRef(param.upperBound, null, labels)` branch, not `andTypePicked`). Expected: **green with zero production change**. Rung-3, dual-channel, `-Werror`, `invokeObjectMethod` asserts a concrete value.
- **If green:** BOUNDS-02 method-level half ships. FEATURE-PARITY f-bounds row → both class + method.
- **If red:** refuse `fun <T : Comparable<T>>` (a method type param whose own bound references itself) with a located `UnsupportedConstruct` diagnostic — CONTEXT.md and success criterion 3 explicitly allow this. There is currently **no** `UnsupportedConstruct` entry for "f-bounded method type parameter" (checked `UnsupportedFeature.kt` references — `MULTIPLE_UPPER_BOUNDS`, `HIGHER_KINDED_TYPE`, `REIFIED_TYPE_PARAMETER`, `METHOD_TYPE_PARAMETER` exist); a new enum entry + a mapper guard in `mapTypeParam` (detect `param.name` appearing in its own `upperBounds` transitively) would be needed. Given the strong evidence above, **plan for green; keep the refuse path as a documented fallback in 16-03, not a separate plan.**

---

## §8. The regression surface — mandatory guard

Every one of these must be re-run (fast leg, `--rerun`) at 16-02, 16-03 and 16-04, byte-checked on disk where golden. One line each on what it protects:

### Golden-byte / pickler (kettle-tasty-emitter)

| Test | Protects |
|------|----------|
| `Scala3TreePicklerTest` | `GOLDEN_BOX_ASTS` (86 bytes, asserted at `:61`, `:419`, `:558`, `:661`, `:664`) — `BOX_UNIT` = generic (`typeParams=[A]`) but **empty `ctorParams`**, so it does NOT exercise the GENINFER-02 path; must stay byte-identical. The method-level `TYPEPARAM` shape guard (`:193–225`, vs `ArrowShapeGroundTruthTest.METHOD_TYPEPARAM_TAGS`) + the generic-method `TYPEREFdirect` guards (`:241–320`) — GENINFER-02 reuses this exact machinery, must not perturb it. |
| `ClassPicklerTest` | Frozen Phase-2 pickler — untouched, n/a but named in the verdict's regression list. |
| `Scala3ShapeGroundTruthTest` | `TYPEBOUNDS` / `TYPEBOUNDStpt` structural guards (`:115–145` per 15-RESEARCH) — measures real scalac, unchanged. |
| `CaseClassGroundTruthTest` / `SealedGroundTruthTest` / `EnumGroundTruthTest` / `ArrowShapeGroundTruthTest` / `ContextParameterGroundTruthTest` / `ExtensionGroundTruthTest` / `MutablePropertyGroundTruthTest` / `AuxConstructorGroundTruthTest` / `InnerClassGroundTruthTest` / `TypeAliasGroundTruthTest` / `TastyGroundTruthTest` / `Scala3ShapeGroundTruthTest` | All measure **real scalac**, which Phase 16 does not touch → all stay green, 0 edits. |
| **`Row27GroundTruthTest`** | The row-27 target shape, both legs — the permanent pin (§5). MEASUREMENT ONLY, unedited. |
| **`IntersectionBoundGroundTruthTest`** (Phase 15) | Native intersection-bound shape (`ANDtype` class-level, `APPLIEDtpt(scala.&)` method-level), both legs — measures real scalac. |
| **`IntersectionBoundShapeAcceptanceTest`** (Phase 15, `a88c035`) | Real scalac unpickles Kettle's emitted `ANDtype` bound (method + class), `-Werror`, one-bound negative control. GENINFER-02 must not regress the `selfAwareConstructorLevelTypeParam` path this shares. |
| `CaseClassShapeAcceptanceTest` | Real-scalac round trip of a (non-generic `Point`) case class — `Point(1,2)` still resolves + executes, both legs. |
| `AppliedGenericShapeAcceptanceTest` | Hand-built generic-class + generic-method units round-trip through real scalac; the `writeUnits`/`Scala3TastyEmitter().writeTo` idiom 16-01's probe should copy. |

### readback / mirror / sealed (kettle-testkit + kettle-compiler-plugin)

| Test | Module | Protects |
|------|--------|----------|
| `TastyQueryReadBackTest` | kettle-testkit | An unchanged generic class unpickles to an identical semantic tree via tasty-query 1.8.0 (verdict validation step b). |
| `MirrorAcceptanceTest` | kettle-compiler-plugin | `Mirror.Product` / `Mirror.Sum` synthesis unaffected — the ctor type-param's symbol identity must not leak into `Mirror` derivation (verdict: it doesn't). Includes generic + nested-sealed. |
| `NestedSealedHierarchyAcceptanceTest` | kettle-compiler-plugin | Generic sealed roots + nested `@Child` resolution. |
| `NestedSubtypeAcceptanceTest` | kettle-compiler-plugin | `@Child` / `NESTED_CLASS_TYPEDEF_TAGS` nested-subtype resolution (also the 08-06 machinery's downstream). |
| `MultiFileSealedHierarchyAcceptanceTest` | kettle-compiler-plugin | Cross-file sealed hierarchy. |
| `NestedSealedExhaustivenessAcceptanceTest` | kettle-tasty-emitter | Exhaustivity machinery over generic sealed roots. |
| `SealedHierarchyAcceptanceTest` | kettle-compiler-plugin | Flat sealed hierarchy. |
| `NestedClassShapeAcceptanceTest` | kettle-compiler-plugin | `TEMPLATE` child order / `TYPEPARAM` placement in the ctor (fresh node, same slot — must not move). |
| `GenericSignatureAcceptanceTest` | kettle-compiler-plugin | Real Kotlin generics: `fun <A> A.boxed(): Box<A>`, applied param types, declaration-site variance, generic extension functions, the (Phase-15-flipped) multi-upper-bound positive case. **Note: this file is in flux from Phase 15's `7882e48`** — 16-01 re-reads it. |
| `AppliedGenericMappingTest` / `AppliedGenericShapeAcceptanceTest` | kettle-mapper / kettle-tasty-emitter | Applied generic types in signatures. |

### Arrow acceptance suite (kettle-compiler-plugin) — name the classes

| Test | Protects |
|------|----------|
| `ArrowOptionAcceptanceTest` | Vendored Arrow `Option` — generic sealed + companion `apply` inference (which already works on baseline — verdict step 2e). |
| `ArrowEitherAcceptanceTest` | Vendored `Either.Left`/`Right` — nested generic case classes extending a generic base (`Left<A>(a: A) : Either<A, Nothing>`); the `classParentApply(owner)` path. Also carries DEFARG-01's nested-copy scoping. |
| `ArrowIorAcceptanceTest` | Vendored `Ior` — 3-constructor nested generic sealed. |
| `ArrowExtensionFunctionAcceptanceTest` | `fun <A> A.left()` etc. — method-type-param self-reference downstream (the 08-06 machinery). |
| `ArrowModuleCompileSmokeTest` | Whole vendored Arrow subset compiles; `ARROW-COVERAGE-BASELINE.md` ratchet (122→128 after Phase 12) must not move. |
| `ArrowSourceFixtureTest` / `ArrowOptionAcceptanceTest` | Fixture integrity. |

### Also (per CONTEXT.md)

`MultipleUpperBoundsAcceptanceTest` (Phase 15, once it exists) — class multi-bound + method f-bound-component multi-bound execute; add to the guard when present.

### Concrete "0 golden movement" acceptance criterion for 16-04

> After GENINFER-02, `git status --porcelain kettle-tasty-emitter/src/test` shows no modification to any `GOLDEN_*` constant or `*GroundTruthTest`; `Scala3TreePicklerTest` + all `*GroundTruthTest` + `TastyQueryReadBackTest` + `MirrorAcceptanceTest` green and byte-unmoved on disk (fast leg, `--rerun`). If Phase 16 wants a golden guard for the NEW shape, ADD one new `GOLDEN_GENERIC_CTOR_ASTS`-style array + test in `Scala3TreePicklerTest` (a generic class *with* a `T`-typed ctor value param) — do not edit an existing golden.

---

## §9. Anti-patterns / pitfalls specific to this phase

1. **Touching `classLevelTypeParam` or `constructorLevelTypeParam` bodies.** The verdict's prototype changed neither. `constructorLevelTypeParam` stays (reached transitively — actually, after GENINFER-02 it is reached ONLY by nothing in the ctor path; confirm it is still referenced by `defDef` or inline it per verdict step 1). GENINFER-02 is `primaryConstructor` + `pickleClass:139` + KDoc only.
2. **Editing `Row27GroundTruthTest` or any `*GroundTruthTest`.** They measure native scalac. CONTEXT.md: `Row27GroundTruthTest` stays MEASUREMENT-ONLY and unedited.
3. **Editing an existing `GOLDEN_*` constant.** If a golden moves, the `additionalUpperBounds.isEmpty()` / non-type-param-ref fork is wrong — fix the helper, not the golden (`15-RESEARCH` Pitfall 2 precedent).
4. **`Scala3TypeMapping.kt` / `kettle-mapper` changes.** Verdict measured none needed for GENINFER-02. BOUNDS-02 method-level *refuse* fallback (only if the method f-bound test is red) is the sole possible mapper touch, and the evidence says it won't be needed.
5. **Multi-type-parameter inference scope creep.** `Pair[A,B]` inference: add ONE acceptance case proving it works (verdict step 4), do not build machinery for partial inference (`Pair[String, ?]`) beyond one probe — CONTEXT.md defers it.
6. **Generic applied supertypes in fixtures** (`class X<T> : GenIface<T>`) — hits the separate unfixed `scala.MatchError: 162` pickler bug (STATE.md 12-03 open item). Keep BOUNDS-02 fixtures to plain-trait bounds + `Comparable<T>`.
7. **Running two Gradle builds concurrently** against this checkout — documented corruption hazard (08-05/08-10/13-03). All 16-* plan verification runs strictly sequential. `../kettle-lts` worktree exists for any genuine both-legs parallel need (16-01).
8. **Cross-scope symbol sharing.** If the implementation starts needing an address reference from the constructor `DEFDEF` to the class-level `TEMPLATE` `TYPEPARAM` (or vice versa), STOP — that is the disproven pre-spike hypothesis. The fix is entirely DEFDEF-local (fresh `TYPEPARAM` in the ctor, `TYPEREFdirect` from the ctor's own value params to it, resolved by the one `pickle()` `resolvePatches`).

---

## §10. Code Examples (verified against current source)

### The `defDef` type-param idiom `primaryConstructor` must copy — `Scala3TreePickler.kt:509–513`

```kotlin
val scopeId = patchScopeCounter++
val methodTypeParamLabels = def.typeParams.associate { it.name to "defdef$scopeId:${it.name}" }
// ...
val typeParams =
    def.typeParams.map { param ->
        val picked = selfAwareConstructorLevelTypeParam(param, methodTypeParamLabels)
        picked.copy(labels = picked.labels + (methodTypeParamLabels.getValue(param.name) to 0))
    }
```

### The value-param-type write `primaryConstructor` must switch to — cf. `defDef` `:477–486`

```kotlin
// current primaryConstructor :306-314 (identTpt — the defect):
lengthFramed(TastyFormat.PARAM(),
    buffer { it.writeNat(names.utf8(param.name)) } + identTpt(param.type, cls))

// target (defDef's own param idiom):
lengthFramedPicked(TastyFormat.PARAM(), concatPicked(listOf(
    plain(buffer { it.writeNat(names.utf8(param.name)) }),
    selfAwareTpt(param.type, cls, ctorTypeParamLabels),   // Picked; degrades to plain(tpt(...)) for non-type-param types
)))
```

### `selfAwareConstructorLevelTypeParam` — already routes bounds self-awarely — `:921–939`

```kotlin
private fun selfAwareConstructorLevelTypeParam(param, methodTypeParamLabels): Picked {
    val bounds = lengthFramedPicked(TastyFormat.TYPEBOUNDStpt(), concatPicked(listOf(
        selfAwareTypeRef(param.lowerBound, owner = null, methodTypeParamLabels),
        upperBoundTreePicked(param, methodTypeParamLabels),          // <- handles f-bound + intersection
    )))
    return lengthFramedPicked(TastyFormat.TYPEPARAM(),
        concatPicked(listOf(plain(buffer { it.writeNat(names.utf8(param.name)) }), bounds)))
}
```

### The drafted second-Invariant-1-exception KDoc paragraph (paste into `Scala3TreePickler` class KDoc, after the 08-06 paragraph at `:30–40`)

From `11-ROW-27-VERDICT.md` § Prototype (verbatim, ready to use):
> Phase 16 (GENINFER-02) adds a SECOND narrow exception, structurally identical to 08-06's: a generic class's PRIMARY CONSTRUCTOR is pickled exactly like a generic method. It gets its own `patchScopeCounter` scope; each class type parameter is re-emitted in the constructor `DEFDEF` as a FRESH `TYPEPARAM` node (real scalac does the same — `Row27GroundTruthTest`), labelled at local offset 0; and every constructor value-parameter type that references one of those parameters is written `IDENTtpt(name) → TYPEREFdirect(<address>)` via `selfAwareTpt`, not the owner-qualified by-name `Box#T` chain `identTpt` produced before. Reference and target are both inside the one `DEFDEF`, so this is still DEFDEF-local: `pickle()`'s single `resolvePatches()` call resolves it. A non-generic class emits byte-for-byte the same output as before.

---

## State of the Art

| Old (pre-spike hypothesis) | Corrected (verdict `11-ROW-27-VERDICT.md`, confirmed here) | Impact |
|---|---|---|
| Real scalac pickles the primary ctor's type-param clause as a `SHAREDtype` (61) cross-scope back-reference to the class `TYPEPARAM` | Real scalac writes a **FRESH `TYPEPARAM` (133)** in the ctor `DEFDEF` and references it from value-param types via `TYPEREFdirect` (63) — a DEFDEF-local symbol address | Fix is the existing 08-06 machinery, not new architecture; ~53 lines |
| The fix is "a genuine architectural departure from Invariant 1" (per `GenericConstructorInferenceAcceptanceTest` KDoc, still un-updated) | One more narrow DEFDEF-local exception, identical in kind to 08-06 | `GenericConstructorInferenceAcceptanceTest` KDoc is stale — 16-04 rewrites it |
| `15-RESEARCH` assumed `ANDtype` everywhere in bound hi-position | `15-ANDTYPE-VERDICT`: slot-dependent — `ANDtype` (class `TYPEBOUNDS`), `APPLIEDtpt(scala.&)` (method/ctor `TYPEBOUNDStpt`)... BUT Phase 15 shipped a single bare-`ANDtype` writer for all 3 sites (readback-accepted). | GENINFER-02 inherits Phase 15's `upperBoundTreePicked` unchanged; no re-decision |

**Deprecated/outdated in the repo:** `GenericConstructorInferenceAcceptanceTest`'s class KDoc (`:15–45`) — wrong root cause, "deliberately NOT attempted", "PINS the current broken behavior". 16-04 replaces it.

---

## Open Questions

1. **Does the class-level `TYPEPARAM` (`classLevelTypeParam`) need self-aware treatment for `class Sorter<T : Comparable<T>>`, or does the by-name `Sorter#T` bound suffice for a Scala consumer?**
   - Known: `primaryConstructor`'s throw is fixed by the GENINFER-02 change (§3). `classLevelTypeParam` does NOT throw — it writes `Sorter#T` by-name and the verdict's prototype never touched it.
   - Unclear: whether a real Scala consumer can *use* the f-bound (`T <: Comparable[T]` checkable at the call site) when the class-level bound's inner `T` is the `Sorter#T` member projection.
   - Recommendation: **16-01 ground-truth plan must probe this at the Kettle level** (emit `class Sorter<T : Comparable<T>>` with only the ctor self-aware, compile a real consumer `-Werror`, execute). If it works → BOUNDS-02 class-level ships with the merged 16-02 change. If not → escalate to the user (small scope expansion: `classLevelTypeParam` → `Picked` + `pickleClass:139` threading; still within one TYPEDEF, arguably Invariant-1-compatible, but beyond the measured prototype).

2. **Will the single-bound method f-bound (`fun <T : Comparable<T>>`) test be green?**
   - Known: the machinery resolves it by construction (§7); sibling-ref (`<V, U: V>`, Arrow `Atomic.update`) and multi-bound self-ref (Phase 15 fixture 2) both work.
   - Unclear: nothing structural suggests a problem, but it's unmeasured in isolation.
   - Recommendation: 16-03 adds the test expecting green; documented refuse-with-diagnostic fallback if red (needs a new `UnsupportedConstruct` + mapper guard).

3. **`Pair[A,B]` inference — one acceptance case only.**
   - Known: `Row27GroundTruthTest` measures `Pair` natively (2 fresh `TYPEPARAM`, per-param `TYPEREFdirect`); verdict says "one independent `TYPEPARAM` label + one `TYPEREFdirect` patch per class type parameter, exactly as `cls.typeParams.associate` produces".
   - Recommendation: add `class Pair<A, B>(val a: A, val b: B)` + `Pair(x, y)` infers → one test; do NOT pursue partial application (`Pair<String, ?>`) beyond a single probe.

4. **Phase 15 not yet closed.** `MultipleUpperBoundsAcceptanceTest` doesn't exist yet; 15-03 hasn't run. 16-01 must re-read the final `Scala3TreePickler.kt` + Phase-15 test files at execution time (line numbers here are `7882e48`-current). 15-03 changes no production code, so `Scala3TreePickler.kt` production lines are stable.

---

## Validation Architecture

*(`workflow.nyquist_validation: true` in `.planning/config.json` → included.)*

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), Kotlin, via Gradle `useJUnitPlatform()` — already wired in `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-testkit` |
| Config file | none — plain `tasks.test { useJUnitPlatform() }` per module `build.gradle.kts`; matrix leg via `-PscalaTestVersion=3.8.4` (fast) / `=3.3.8` (LTS) |
| Quick run command | `./gradlew :<module>:test --tests "dev.kettle.<pkg>.<Name>" --rerun -PscalaTestVersion=3.8.4` |
| Full suite command (this phase) | `./gradlew build --continue -PscalaTestVersion=3.8.4` — **fast leg only** per STATE.md § "v1.1 Phases 14-17"; both legs batched to Phase 18 |
| Ground-truth / prototype exception | 16-01's `Row27GroundTruthTest` re-run + the class-level-f-bound probe + the `GenericConstructorInferenceAcceptanceTest` current-red confirmation run on BOTH legs (`3.8.4` then `3.3.8`, sequential — concurrent-Gradle hazard). This phase's both-legs GENINFER-02/BOUNDS-02 confirmation is the **#1 Phase-18 priority** (Invariant-1 change). |
| Estimated runtime | ~60–90 s single test class (fast leg); ~7 min full fast-leg gate; ~7 min/leg for 16-01's both-legs ground-truth runs |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|--------------|
| (ground truth, NO req ID) | Native `class Box[T](val x: T)` / `Pair[A,B]` ctor carries FRESH `TYPEPARAM` + `TYPEREFdirect`, both legs | measurement | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.Row27GroundTruthTest" --rerun -PscalaTestVersion=3.8.4` (then `=3.3.8`) | ✅ exists, unedited |
| (ground truth, NO req ID) | Kettle emitting `class Sorter<T : Comparable<T>>` throws `IllegalArgumentException` at `typeRef:987` today (throw vs refuse pinned) | probe (new) | new `FBoundGroundTruthTest` / probe in 16-01 — `assertThrows` on the emit; + a hand-built-model probe of the ctor-only-self-aware fix accepted by real scalac both legs | ❌ Wave 0 |
| (ground truth, NO req ID) | `GenericConstructorInferenceAcceptanceTest`'s 2 pinned tests are red-expected today (`new Box(...)` / `Box(...)` fail) | measurement | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.GenericConstructorInferenceAcceptanceTest" --rerun -PscalaTestVersion=3.8.4` | ✅ exists (pinned) |
| GENINFER-02 | `new Box(new Circle(1.0))` and `Box(new Circle(1.0))` infer `T = Circle`, `-Werror`, `invokeObjectMethod` returns `1.0`; `new Box[Circle](...)` still `1.0` | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.GenericConstructorInferenceAcceptanceTest" --rerun -PscalaTestVersion=3.8.4` (2 tests flipped `assertFalse`→`assertTrue`+exec) | ✅ exists, must flip |
| GENINFER-02 | `class Pair<A,B>(val a,val b)` — `Pair(x, y)` infers both params | acceptance (rung-3) | same class, new test | ❌ Wave 0 |
| GENINFER-02 | single-bound generic class byte-identical except the intended `TYPEREFdirect` shape; 0 existing golden movement | regression (golden byte) | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.Scala3TreePicklerTest" --tests "dev.kettle.emitter.*GroundTruthTest" --rerun -PscalaTestVersion=3.8.4` + `TastyQueryReadBackTest` + `MirrorAcceptanceTest` | ✅ existing |
| BOUNDS-02 (class) | `class Sorter<T : Comparable<T>>` compiles + executes on a real Scala consumer, `-Werror`, `invokeObjectMethod` returns the asserted value | acceptance (rung-3) | new `FBoundAcceptanceTest` — `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.FBoundAcceptanceTest" --rerun -PscalaTestVersion=3.8.4` | ❌ Wave 0 |
| BOUNDS-02 (class) | a type arg NOT satisfying the f-bound is rejected by scalac (negative control) | acceptance | same class, negative-compile assertion | ❌ Wave 0 |
| BOUNDS-02 (class) | class-level f-bound + a `Serializable` multi-bound (`where T : Comparable<T>, T : Serializable`) — Phase 15's `ANDtype` still holds | acceptance (rung-3) | same class, multi-bound fixture; assert `IntersectionBoundGroundTruthTest` unmoved | ❌ Wave 0 |
| BOUNDS-02 (method) | `fun <T : Comparable<T>> maxOf(a,b): T` executes on a real consumer, `-Werror` — OR is refused with a located diagnostic | acceptance (rung-3) / refusal | new `FBoundAcceptanceTest` method fixture; if refused: `out.kettleWarnings` single located entry | ❌ Wave 0 |
| (criterion 5) | both showcases rebuild green (fast leg); full downstream gate green (fast leg) | phase gate | `./gradlew build --continue -PscalaTestVersion=3.8.4` + `examples/feature-showcase/run.sh` + `scala-cli run examples/*/Main.scala --scala 3.8.4` | N/A |

### Sampling Rate

- **Per task commit:** the module-scoped `--tests` command for the file(s) the task touched, fast leg, `--rerun`.
- **Per wave / plan merge:** the touched module's full `./gradlew :<module>:test -PscalaTestVersion=3.8.4`, PLUS the golden-byte guard set (`Scala3TreePicklerTest`, all `*GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, `IntersectionBoundGroundTruthTest`, `Row27GroundTruthTest`) green + byte-unmoved on disk.
- **Phase gate (16-04):** `./gradlew build --continue -PscalaTestVersion=3.8.4` green + both showcases rebuilt on the 3.8.4 consumer leg + the full mandatory regression guard (§8) `--rerun` green. Provisional GENINFER-02 + BOUNDS-02 tick ("Validated (fast leg)").
- **16-01 exception:** `Row27GroundTruthTest` + the f-bound probe + `GenericConstructorInferenceAcceptanceTest` current-state run on BOTH legs sequentially.
- **Deferred to Phase 18:** both-legs full gate, both-legs regression guard, both-legs showcase rebuild — flagged as the **#1** Phase-18 item.
- **Max feedback latency:** ~120 s (single test class, fast leg).

### Wave 0 Gaps

- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/FBoundGroundTruthTest.kt` (or fold into an existing ground-truth) — MEASUREMENT ONLY, no req ID: pins the current `class Sorter<T : Comparable<T>>` Kettle-emit throw (`assertThrows<IllegalArgumentException>`), and a hand-built-model probe (copy `AppliedGenericShapeAcceptanceTest` / `IntersectionBoundShapeAcceptanceTest` idiom) of the ctor-only-self-aware fix accepted by real scalac on both legs. Resolves Open Question 1.
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt` — rung-3, fast leg: class-level f-bound executes + negative control + a `where T : Comparable<T>, T : Serializable` multi-bound + the method-level `fun <T : Comparable<T>>` case (ship or refuse), all dual-channel (`kettleWarnings` + `runtimeBacking.skipped`) under `-Werror`.
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` — ADD a new `GOLDEN_GENERIC_CTOR_ASTS` array + test for a generic class WITH a `T`-typed ctor value param (the shape no existing golden covers). Do not edit an existing golden.
- [ ] `GenericConstructorInferenceAcceptanceTest.kt` — flip the 2 pinned tests (`:116–146`, `:148–173`) to `assertTrue` + `-Werror` + `invokeObjectMethod`; add a `Pair[A,B]` case; rewrite the class KDoc.
- [ ] Prototype (16-01, throwaway branch): the `primaryConstructor` → `Picked` change, confirm 0 golden movement + `Row27GroundTruthTest` + both showcases clean, then discard (re-implement in 16-02 from the verdict + this doc — do NOT resurrect a branch, per CONTEXT.md).
- [ ] Framework install: none — JUnit Jupiter already wired everywhere.

### Manual-Only Verifications

None — every behavior is rung-3 automated (fast leg), a deterministic throw/refusal assertion, a golden-byte regression guard, or a both-legs ground-truth measurement. Showcase rebuilds are scripted (`run.sh` / `scala-cli`).

---

## Sources

### Primary (HIGH confidence — read directly from this repo, 2026-09-03, commit `7882e48`)

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — class KDoc (`:17–80`, invariant 1 at `:28`, 08-06 exception at `:30–40`); `pickle` `:96–112`; `pickleClass` `:116–164` (ctor fold `:124`, `:139`); `primaryConstructor` `:298–323` (defect `:313`); `defDef` `:405–533` (scope/label idiom `:416–417`, `:509–513`); type-param writers `:794–939` (`upperBoundTree` `:812`, `andType` `:823`, `upperBoundTreePicked` `:832`, `andTypePicked` `:843`, `classLevelTypeParam` `:863`, `constructorLevelTypeParam` `:894`, `selfAwareConstructorLevelTypeParam` `:921`); `typeRef` + `requireNotNull(owner)` `:965–1007` (throw at `:987`); `appliedType` `:1015`; `Picked`/`Patch`/`concatPicked`/`lengthFramedPicked`/`resolvePatches` `:1086–1148`; `selfAwareTpt`/`selfAwareTypeRef`/`selfAwareApplied`/`selfReference` `:1160–1231`
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3TypeRef` `:53–110` (`isTypeParamRef`, `typeParam()` `:109`); `Scala3TypeParam` `:113–137` (`additionalUpperBounds` `:132`); `Scala3DefDef` `:252`, `typeParams` `:255`; `Scala3ClassDef` `:468`, `typeParams` `:472`, `ctorParams` `:481`; primary-ctor-is-derived note `:219–220`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `mapTypeParam` `:1371–1407` (no self-ref-bound guard; intersection build `:1399–1406`); `typeParamIsMappable` `:893–896` (Phase-15 size cap dropped); 3 callers `:382` / `:632` / `:1139`; sealed-child predictor `:869–882`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — `toScala3` `:268–288` (`isTypeParameterRef` → `Scala3TypeRef.typeParam` `:272`); `unrepresentableReason`/`unrepresentableConstruct` `:193–256` (higher-kinded only refusal for type-param refs)
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — `IrType.toKTypeRef` `:610–632` (type-param classifier → `KTypeRef.typeParameter`, args recursed `:623`); `toKTypeParam` `:591–596` (`upperBounds = superTypes.map { it.toKTypeRef() }`, `isReified`)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Row27GroundTruthTest.kt` — full file (3 tests, MEASUREMENT ONLY, corrected-root-cause KDoc `:22–56`)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt` — full file (fixture `:57–66`, 3 tests, stale KDoc `:15–45`)
- `kettle-compiler-plugin/src/test/resources/arrow/arrow/atomic/Atomic.kt:82` — `fun <V, U: V, R> Atomic<V>.update(...)` sibling-bound f-bound-adjacent proof
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` — `GOLDEN_BOX_ASTS` guards `:61`,`:419`,`:558`,`:661–665` (`BOX_UNIT` = generic, empty `ctorParams`); method-`TYPEPARAM` shape guard `:193–225`; generic-method `TYPEREFdirect` guards `:241–320`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassShapeAcceptanceTest.kt` — non-generic `Point` only (no generic-ctor-value-param golden anywhere)
- `.planning/phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md` — the GO verdict, corrected root cause, 6-row prototype change table, drafted KDoc paragraph, § "What Phase 16 must do"
- `.planning/phases/15-complex-type-parameter-bounds/15-01-SUMMARY.md`, `15-ANDTYPE-VERDICT.md` — slot-dependent intersection encoding; f-bound-component `T` → `IDENTtpt → TYPEREFdirect`; OQ3 (class-level f-bound throw), OQ4
- `.planning/phases/15-complex-type-parameter-bounds/15-02-PLAN.md` — the `ANDtype` helper design + method-level f-bound-component fixture 2 (`where T : Comparable<T>, T : Serializable`)
- `.planning/phases/15-complex-type-parameter-bounds/15-RESEARCH.md` § "Validation Architecture" `:484–537` — the shape mirrored here
- `.planning/phases/16-generic-constructor-type-inference-f-bounds/16-CONTEXT.md` — the locked decisions above
- `.planning/STATE.md` — § "v1.1 Phases 14-17 — fast-leg-only execution"; § "Row 27 / GENINFER-01 spike verdict"; § "Open Items" 12-03 applied-supertype `MatchError: 162`
- `.planning/REQUIREMENTS.md:74–124` — GENINFER-02, BOUNDS-02 verbatim + traceability notes
- `.planning/config.json` — `workflow.nyquist_validation: true`
- Git: `git log --oneline` (Phase 15 concurrency: `3c0ab0d`, `a88c035`, `7882e48`)

### Secondary (MEDIUM confidence)

- `.planning/phases/15-complex-type-parameter-bounds/15-VALIDATION.md` — validation-strategy shape precedent
- The verdict's empirical claims (both-legs gate BUILD SUCCESSFUL, 0 newly-red, 0 golden movement, `TastyQueryReadBackTest` clean, both showcases clean) — measured 2026-08-30 on the throwaway branch `spike/row-27-shared-typeparam` (deleted); not re-verifiable here, hence 16-01's re-confirmation mandate.

### Not consulted

- Context7 / web — this is a repo-internal pickler change against a pinned `scala3-compiler_3`; the authoritative source is `TastyFormat.scala` in the vendored `scala3` checkout (`ANDtype` 165, `TYPEBOUNDStpt` 164, `TYPEBOUNDS` 163, `TYPEREFdirect` 63, `TYPEPARAM` 133 — all already cited by `15-RESEARCH` and matched in `Scala3TreePickler`/`Row27GroundTruthTest`).

---

## Metadata

**Confidence breakdown:**
- Root cause & fix mechanism (GENINFER-02): **HIGH** — traced through current source line by line; matches the verdict; the 08-06 machinery to reuse is fully read.
- BOUNDS-02 class-level = same fix: **HIGH** — the throw path and its resolution via `selfAwareTypeRef` are both confirmed in current code.
- BOUNDS-02 class-level `classLevelTypeParam` sufficiency (Open Q1): **MEDIUM** — the by-name simplification works everywhere else, but the f-bound-usability at the consumer is unmeasured; 16-01 must probe.
- BOUNDS-02 method-level f-bound already works: **MEDIUM-HIGH** — machinery present by construction, sibling case + multi-bound case proven; single-bound isolation unmeasured.
- Regression surface completeness: **HIGH** — cross-checked the verdict's list against `find`/`grep` of the current test tree.
- 0 golden movement: **HIGH** — no existing golden covers a generic class with ctor value params (verified).

**Research date:** 2026-09-03
**Valid until:** ~2026-09-17 (14 days) — but re-read `Scala3TreePickler.kt` + Phase-15 test files at 16-01 execution time regardless; Phase 15 is closing concurrently (15-03 is doc-only, no production change).
