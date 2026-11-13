# Phase 13 — Inner Class Option-B-vs-Refusal Verdict

**Measured:** 2026-09-02 against the pinned `kotlin-compiler:2.4.0` and `scala3-compiler_3` (both matrix
legs, `3.8.4` and `3.3.8`), via
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt` and
`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/InnerClassGroundTruthTest.kt`.

**This note carries NO requirement ID.** INNER-01 is ticked only by 13-03.

inner option: B

outer param name basis: synthesized

13-02 greps for `inner option:` and branches on it. Nothing else in this file is load-bearing for
automation.

## The decision table

Every row below is a fact seen from real kotlinc/scalac output — the `Measured` column states what was
actually observed, not what `13-RESEARCH.md` hypothesized (`13-RESEARCH.md` rated its own confidence on
this shape MEDIUM; that is exactly what this task closes).

| Condition | Required for Option B | Measured |
|-----------|----------------------|----------|
| `Outer$Inner.<init>` descriptor puts the outer type FIRST | yes | **yes** — `(Lkettle/sample/Outer;I)V` |
| `Solo$Bare.<init>` is exactly `(LSolo;)V` — no extra synthetic parameter (no `DefaultConstructorMarker`, no int mask) | yes | **yes** — `(Lkettle/sample/Solo;)V` |
| The outer parameter is reachable as `primaryConstructor.parameters.singleOrNull { it.kind == IrParameterKind.DispatchReceiver }` (exactly ONE such parameter) | yes | **yes** — exactly one `<this>:DispatchReceiver` parameter, present at the pre-lowering vantage point `IrGenerationExtension.generate()` actually extracts from (see "A measurement trap found and avoided" below) |
| The outer's type is a plain, non-generic class reference for the monomorphic fixture | yes | **yes** — `Inner`'s `DispatchReceiver` parameter's `.type` resolves to `classId=kettle/sample/Outer`, zero type arguments |
| The static-nested control (`Holder$Plain`) is JVM- and extraction-level DISTINGUISHABLE from the inner case | yes | **yes** — `Holder$Plain.<init>` is `(I)V` (no outer) vs `Outer$Inner.<init>`'s `(Lkettle/sample/Outer;I)V`; `Plain.isInner == false` vs `Inner.isInner == true`; `Plain.primaryConstructor.parameters` carries no `DispatchReceiver` at all |
| Nothing about the shape requires `SELECTtpt` or any other unwritten pickler node for Option B | yes | **yes** — Option B folds the outer in as an ordinary leading constructor parameter, reusing the *existing* companion-hosted nested-class routing and the *existing* `TYPEREF`/`APPLIEDtpt` pickler paths every other constructor parameter already uses. `InnerClassGroundTruthTest`'s native-Scala dump — which *does* carry the path-dependent, prefix-based shape that would need `SELECTtpt` — is the explicit COMPARISON REFERENCE Kettle is NOT matching. |

**Every row measured `yes` → verdict: `inner option: B`.**

## A measurement trap found and avoided

The first pass at row 3 above nearly recorded a `no`: reading the `IrModuleFragment` captured via
`onIrModule` *after* `KettleCompilation.compile(...)` fully returns shows `Inner.primaryConstructor
.parameters == [this$0:Regular, n:Regular]` — a `Regular`-kind `this$0` parameter, not `DispatchReceiver`,
and by that point `singleOrNull { it.kind == IrParameterKind.DispatchReceiver }` returns `null`.

That reading is **real but happens too late**. `KettleIrGenerationExtension.generate()`
(`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleIrGenerationExtension.kt`) calls
`onIrModule(moduleFragment)` and `IrModuleExtractor().extract(moduleFragment)` synchronously, back to back,
**before any lowering runs** (its own KDoc: "Fires once per module, after Fir2Ir and BEFORE any JVM
lowering"). `IrModuleFragment` is a mutable tree; a later stage of the SAME `kctfork` compilation (JVM
backend lowering, specifically the common `InnerClassesLowering` pass, which runs after
`IrGenerationExtension.generate()` returns but before `.class` files are written) mutates the *same* object
in place, adding the `this$0` field and rewriting the primary constructor to accept it as an ordinary
`Regular` parameter. A test that captures the `IrModuleFragment` reference via `onIrModule` and reads it
*after* `KettleCompilation.compile()` returns is reading **post-lowering** IR, not the pre-lowering IR
Kettle's own extractor sees.

Measured **inside** the `onIrModule` callback (the correct, pre-lowering vantage point — verified by
printing synchronously from within the lambda, same compile, same object identity):

```
Inner.primaryConstructor.parameters  = [<this>:DispatchReceiver, n:Regular]
Inner DispatchReceiver .type classId = kettle/sample/Outer
GInner.primaryConstructor.parameters = [<this>:DispatchReceiver, q:Regular]
GInner DispatchReceiver .type classId = kettle/sample/GOuter, typeArguments = [P]  (GOuter's OWN type param)
Plain.primaryConstructor.parameters  = [n:Regular]   -- no DispatchReceiver at all, isInner == false
```

This confirms `13-RESEARCH.md` §2's original hypothesis exactly: `IrParameterKind.DispatchReceiver` IS
present, singular, and correctly typed, at the vantage point `IrModuleExtractor.extractClass` actually
runs from. **Any future re-measurement of this shape (13-02 included) must read IR state synchronously
inside the `onIrModule`/extraction callback, never from a captured reference read after the surrounding
`compile()` call returns** — this trap is easy to fall into and silently produces the exact opposite
answer.

## Kotlin JVM shape

| Class | `<init>` descriptor | `$outer` field |
|-------|---------------------|----------------|
| `kettle/sample/Outer$Inner` | `(Lkettle/sample/Outer;I)V` | `this$0` : `Lkettle/sample/Outer;` (exactly one field of that descriptor) |
| `kettle/sample/Solo$Bare` | `(Lkettle/sample/Solo;)V` | (not separately probed; same convention) |
| `kettle/sample/Holder$Plain` (static-nested CONTROL) | `(I)V` — no outer argument | none |
| `kettle/sample/GOuter$GInner` | `(Lkettle/sample/GOuter;Ljava/lang/Object;)V` — `P` and `Q` both erase to `Object` | — |

The `$outer` field's measured name is `this$0` — the Java/Kotlin JVM convention, confirmed against real
kotlinc rather than assumed.

## Extraction shape today

From `IrModuleExtractor.extractClass`'s CURRENT `ctorParams` filter (`filter { it.kind ==
IrParameterKind.Regular }`), which silently drops the pre-lowering `DispatchReceiver` parameter:

| Class | Extracted `primaryConstructorParams` names |
|-------|---------------------------------------------|
| `kettle.sample.Inner` | `["n"]` — outer ABSENT (the bug) |
| `kettle.sample.Plain` (static-nested control) | `["n"]` — correctly outer-free, must stay exactly this under 13-02 |
| `kettle.sample.Bare` | (not separately extracted-model-probed; JVM-level `(Lkettle/sample/Solo;)V` is the isolation proof) |
| `kettle.sample.GInner` | declared params only (`q`); `typeParameters == ["Q"]` |

**`GInner.typeParameters == ["Q"]`** — the captured outer type parameter `P` is INVISIBLE at extraction
level on `GInner` itself. This is exactly what 13-02 must use to detect the refused generic-outer
sub-case: not `GInner.typeParameters` (always just `["Q"]`, no signal there), but whether **the outer
class itself** (`irClass.parent as IrClass`, or equivalently the type resolved for the `DispatchReceiver`
parameter) carries its own type parameters. Measured directly: `GInner`'s `DispatchReceiver` parameter's
`.type` is `GOuter<P>` — an `IrSimpleType` with ONE type argument referencing `GOuter`'s own type-parameter
symbol `P`, which is a *different* `IrTypeParameterSymbol* than any of `GInner`'s own (`GInner.typeParameters
== ["Q"]` only). Naively running the existing `IrType.toKTypeRef()` over this `DispatchReceiver` type would
therefore emit `KTypeRef.typeParameter("P")` — a dangling reference to a type-parameter name `GInner`'s own
`KClassDecl.typeParameters` never declares. That dangling reference is the concrete mechanism 13-02 must
refuse before it ever reaches the mapper/pickler: **detect via `(irClass.parent as? IrClass)
?.typeParameters?.isNotEmpty() == true`** (the outer class is itself generic) → refuse, never fold.

## Native Scala reference (comparison only)

Real scalac's own `class Outer { class Inner }` (dumped by `InnerClassGroundTruthTest`, both legs):

- `Inner`'s `TYPEDEF` sits directly inside `Outer`'s own `TEMPLATE` (a genuine nested-class member), NOT
  inside any companion/module `TEMPLATE`, and NOT a direct `PACKAGE` child.
- `Inner`'s `<init>` `DEFDEF` carries exactly ONE `PARAM` (`n`) — **no outer argument at all**. The outer
  instance is carried entirely by the PREFIX (`new o.Inner(5)`), never by a constructor argument. This is
  the direct opposite of Kotlin's own JVM shape (`Outer$Inner.<init>` = `(Lkettle/sample/Outer;I)V`, outer
  FIRST) — that single contrast is the Option A / Option B fork.
- The native shape does NOT reuse `ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS`'s frozen
  companion-hosted `TYPEDEF, VALDEF, TYPEDEF` triple — Kettle's existing (non-`inner`) nested-class model
  and Scala's own native inner-class model are measurably different constructs.
- Native construction through the outer prefix executes: `val o = new Outer("L"); val i = new o.Inner(5);
  i.describe` → `"L:5"`, on a real JVM.

**Kettle is NOT matching this shape.** Option B deliberately produces a companion-hosted class with the
outer instance as a leading ordinary constructor parameter — an honest, documented partial that loses
`outer.Inner` path-typing sugar, in exchange for reusing every existing runtime/pickler code path unchanged.

## Consequences for 13-02 and 13-03

Verdict is `B`. 13-02's scope:

- **`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`**: `KClassDecl` gains
  `isInner: Boolean = false` (mirrors `isValueClass`/`isCompanion`).
- **`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`**: read
  `irClass.isInner`. When true, resolve the outer instance from `irClass.primaryConstructor
  ?.parameters?.singleOrNull { it.kind == IrParameterKind.DispatchReceiver }` — **measured to work exactly
  as `13-RESEARCH.md` §2 hypothesized**, PROVIDED the read happens at the extractor's own pre-lowering
  vantage point (it always does; only a test capturing IR across the `compile()` call boundary can be
  fooled — see "A measurement trap found and avoided" above). Prepend a synthetic `KValueParam` to
  `ctorParams` using a NEW sibling constant `OUTER_BASE_NAME` (parallel to the existing
  `RECEIVER_BASE_NAME = "self"`) through the existing `receiverName()`/collision-avoidance idiom — the
  `DispatchReceiver` parameter's IR name is `<this>` (measured, same synthetic as
  `ExtensionReceiverIrProbeTest`'s own finding for the *same* parameter kind on a different receiver), NOT a
  legal Scala identifier, so it must never be reused directly (`outer param name basis: synthesized` above).
  Refuse (do not silently drop) when `(irClass.parent as? IrClass)?.typeParameters?.isNotEmpty() == true`
  (the captured-generic-outer sub-case, mechanism above) — thread the refusal reason through to
  `KClassDecl`/the mapper, exactly like Phase 12's `typealias` extractor-can't-refuse /
  mapper-refuses-with-propagated-reason precedent (the extractor itself has no diagnostic registry access).
- **`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`**: likely NO code change
  needed for the happy path — once the outer parameter is an ordinary entry in
  `decl.primaryConstructorParams`, the EXISTING nested-class companion-member routing
  (`mapTopLevelClass`, ~line 244-300) picks it up like any other constructor parameter. Add the refusal
  branch for `isInner == true` with a generic outer, using the propagated reason from the extractor.
- **Sub-cases to refuse in the mapper** (per `13-CONTEXT.md`, unchanged by this measurement):
  `inner class` of a generic outer with captured outer type parameters (mechanism above); multi-level
  nested `inner` (`Outer.Middle.Inner`); `inner` declared inside a companion/`object`; `inner data class`
  (not separately measured this task — 13-02 should treat it as refused-until-measured, consistent with
  `13-CONTEXT.md`'s scope).
- **Pickler, runtime backing: NO CHANGE** — both already treat `primaryConstructorParams` uniformly.

13-03's acceptance scope: a Scala consumer constructing a Kettle-emitted inner class via the folded-in outer
parameter and reading BOTH outer and inner state, both legs, dual-channel assertion — reproducing the same
`"L:5"`-shaped observable value `InnerClassGroundTruthTest` pinned for the native reference, through
Kettle's different (constructor-argument, not prefix) call syntax. Re-run the regression guard
(`NestedClassShapeAcceptanceTest`, `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`,
`NestedSubtypeAcceptanceTest`) unchanged, both legs.

## Still refused either way

- `inner class` of a generic outer with captured outer type parameters.
- Multi-level nested `inner` (`Outer.Middle.Inner`).
- `inner` declared inside a companion / `object`.
- Full path-dependent construction syntax (`outer.Inner(...)`, i.e. Option A) — v2.
