# Architecture Research

**Domain:** Kotlin -> Scala 3 TASTY compiler-plugin pipeline (Kettle v1.1 "Extended Kotlin Fidelity")
**Researched:** 2026-08-29
**Confidence:** HIGH (read directly against the shipped v1.0 source; every claim below cites the concrete file/function)

---

## Standard Architecture

### The v1.0 pipeline (unchanged for v1.1)

```
kotlinc IR
   |
   v
kettle-compiler-plugin / IrModuleExtractor        --> KModule (dev.kettle.model.intermediate.*)
   |   IrClass/IrSimpleFunction/IrProperty/IrTypeParameter -> KClassDecl/KFunctionDecl/KPropertyDecl/KTypeParam
   v
kettle-mapper / KotlinToScala3Mapper              --> Scala3SourceUnit (dev.kettle.model.scala3.*)
   |   + CaseClassSynthesis / EnumSynthesis / SealedHierarchySynthesis (invent Scala-shaped members)
   |   + Scala3TypeMapping.toScala3 / unrepresentableReason (per-type refuse-or-translate)
   v
kettle-tasty-emitter / Scala3TreePickler          --> .tasty bytes  (hand-built pickler, dotty.tools.tasty constants)
   |   Scala3TastyEmitter.writeTo                 --> .tasty + .class attrs + <Root>.<kind>.kettle-backing sidecars
   v
kettle-gradle-plugin / RuntimeBackingPass         --> patches kotlinc's REAL .class bytecode from the sidecars
       CaseClass / Enum / ModuleFacade / PlainAccessor / DefaultForwarder / OperatorAlias RuntimeBacking (ASM)
   |
   v
kettle-testkit: real kotlinc -> real plugin -> real scalac -> real JVM, both Scala matrix legs (3.3.8 / 3.8.4)
```

### The five layers a new construct can touch

| Layer | File(s) | What lands here |
|-------|---------|-----------------|
| **Extraction** | `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt` | Read a new IR shape into the neutral model |
| **Model** | `kettle-model/.../intermediate/KotlinDecls.kt`, `kettle-model/.../scala3/Scala3Tree.kt` | New neutral fields / new Scala-3-shape nodes (guarded by `checkModelPurity` — no dotty/kotlin imports) |
| **Mapping** | `kettle-mapper/KotlinToScala3Mapper.kt`, `Scala3TypeMapping.kt`, `CaseClassSynthesis.kt` | Translate neutral -> Scala-3-shape; refuse the unrepresentable |
| **Pickler** | `kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt` | Emit TASTY node bytes; **golden-byte guarded**, **"Invariant 1: no address bookkeeping"** |
| **Runtime backing** | `kettle-tasty-emitter/.../classfile/RuntimeBackingSpec.kt` + `RuntimeBackingPass.kt` + one `*RuntimeBacking.kt` ASM emitter per `RuntimeBackingKind` | Patch kotlinc's real `.class` so the body-less TASTY `DEFDEF` actually dispatches at runtime |

The established pattern for a new construct: **extend the model -> extend the mapper -> extend the pickler -> (if runtime dispatch differs) add a `RuntimeBackingKind` + sidecar spec + ASM emitter.** The `UnsupportedFeature`/`UnsupportedConstruct` registry (`mapNotNull`-and-continue) refuses anything not yet representable, per declaration, with a located warning — never aborts the module.

### The two hard constraints (from PROJECT.md)

1. **Pickler Invariant 1 — "never do address bookkeeping, always write a node out again by name"** (`Scala3TreePickler` class KDoc). The *only* exception is 08-06's DEFDEF-scoped method-type-parameter self-reference (`TYPEREFdirect` + a local `Patch`/`Picked`/`resolvePatches` mechanism), added *because that shape has no by-name form at all*.
2. **Concurrent-Gradle-build hazard** — never run two full Gradle builds against the same non-worktree checkout concurrently (documented 08-05, 08-10). This forced **fully sequential plan execution within every v1.0 phase** (9 and 10 explicitly). v1.1 inherits this: plans that run a real build cannot be parallelised.

---

## Per-feature pipeline placement

### 1. Full default argument values (FIDELITY-01)

**Ships today:** trailing-suffix run of Kotlin-defaulted value parameters on ordinary functions.
- Model: `Scala3DefaultForward(droppedParams, mask)` + `Scala3DefDef.defaultForward` (`Scala3Tree.kt`); `KValueParam.hasDefault` (`KotlinDecls.kt`), set by `IrModuleExtractor.toKValueParam` from `IrValueParameter.defaultValue != null`.
- Mapper: `KotlinToScala3Mapper.mapFunction` scans `fn.valueParameters.asReversed()` for a trailing default run and emits one extra reduced-arity `Scala3DefDef` per suffix length.
- Pickler: **no change** — a reduced-arity `Scala3DefDef` pickles as an ordinary overload through existing machinery; the pickler never reads `defaultForward`.
- Runtime backing: `RuntimeBackingKind.DEFAULT_FORWARD` (patches the real root class directly, `ALOAD_THIS`) and `RuntimeBackingSpec.DefaultForwarder` on `MODULE_FACADE`/`CASE_CLASS` specs; `DefaultForwarderRuntimeBacking` emits a body that `INVOKESTATIC`s kotlinc's real `<name>$default`.

**v1.1 delta — where each sub-case lands:**

| Sub-case | Same machinery extended, or new? | Concrete work |
|----------|--------------------------------|---------------|
| **Non-trailing default** (`fun f(a, b = 1, c)`) | **Same machinery, real work in the mapper + runtime-backing descriptor/body** | Mapper: enumerate the "drop the defaulted params, keep the required" overload(s) instead of only trailing suffixes; loosen `Scala3DefaultForward.mask`'s "sum of `1 shl i` for trailing indices" KDoc invariant to an arbitrary bit set. Runtime backing: `RuntimeBackingSpec.buildDefaultForwarder` currently computes `defaultMethodDescriptor` as `kept ++ dropped` (assumes dropped are trailing) and `DefaultForwarderRuntimeBacking.emitBody` pushes dummies as a trailing block — both must **interleave dummies at the right positions per `mask`** against `$default`'s original-order signature. No new `RuntimeBackingKind`. |
| **`copy()` defaults** | **Same DEFAULT_FORWARD machinery, cleanly reused** | `copy` is synthesized in `CaseClassSynthesis.classMembers` as `Scala3DefDef("copy", selfType, params = ctorParams)` with **all params required**. Real Kotlin `copy` has every param defaulted and kotlinc emits `copy$default`. Fix: `CaseClassSynthesis` emits the reduced-arity `copy` overloads carrying `defaultForward`; because they land in `classDef.methods`, `RuntimeBackingSpec.allFor`'s existing `defaultForwardSpec` branch (`classDef?.methods.mapNotNull { buildDefaultForwarder(def, host = rootInternalName, receiverSource = ALOAD_THIS) }`) picks them up unchanged. Only new work: ground-truth `copy$default`'s exact descriptor (`(LOuter;<all params>ILjava/lang/Object;)LOuter;`). |
| **Constructor / `apply()` defaults** (`class C(val a: Int, val b: Int = 1)`) | **New — needs a receiver/host decision the current machinery doesn't cover** | kotlinc emits `<init>$default` (constructor) but there is no instance to `ALOAD_THIS`. Options: (a) synthesize reduced-arity companion `apply` overloads whose runtime backing calls `<init>$default` via `NEW`/`DUP`/`INVOKESPECIAL` — a **new `RuntimeBackingKind` (or a new `DefaultReceiverSource`)** targeting a constructor host on the companion facade; (b) synthesize secondary `<init>` overloads patched onto the real root class. `CaseClassSynthesis.companionMembers` (`apply`/`unapply`) is where the synthesized `apply` lives. `primaryConstructorParams` already carry `hasDefault` (extractor uses `.toKValueParam()`). |
| **Abstract members with defaults** | **New host — `DefaultImpls`** | `mapFunction` currently suppresses overloads when `fn.isAbstract` ("no real body to own a `$default` forwarder"). kotlinc puts an abstract interface method's `$default` in `<Iface>$DefaultImpls`. Needs the runtime backing to resolve that host. Lowest priority; smallest real-world footprint. |

**Modules/classes touched:** `IrModuleExtractor` (none — `hasDefault` already extracted for both regular params and ctor params), `kettle-model` (KDoc-only loosening of `Scala3DefaultForward.mask`), `KotlinToScala3Mapper.mapFunction` + `CaseClassSynthesis` (real), `RuntimeBackingSpec` (`buildDefaultForwarder` / new kind for ctor) + `DefaultForwarderRuntimeBacking` (interleaved dummies). **Pickler: untouched for the overload strategy.**
**Integration risk:** LOW–MEDIUM. Self-contained; does not touch `Scala3TreePickler` or `Scala3TypeMapping`. The riskiest sub-case (constructor defaults) is a localized new `RuntimeBackingKind`.

---

### 2. Full `@JvmInline value class` / unsigned primitives (FUTURE-05/06)

**Today:** hard refusal.
- Extraction: `IrModuleExtractor.extractClass` early-returns on `irClass.isValue` — the class is **never extracted at all**. `IrType.toKTypeRef` sets `KTypeRef.isValueClass = classSymbol.owner.isValue`.
- Mapper: `Scala3TypeMapping.unrepresentableReason` / `unrepresentableConstruct` return `VALUE_CLASS` for **any** declaration that references a value-class type as a parameter/return/property/bound. `KotlinToScala3Mapper.mapClassDef` has an (unreachable) `decl.isValueClass` backstop.

**Real support — blast radius by layer:**

| Layer | Work | Size |
|-------|------|------|
| **Extraction** | Stop the `isValue` early-return; extract the class, its single underlying `val`, and awareness of the `constructor-impl` / `box-impl` / `unbox-impl` synthetic statics. New neutral field: underlying type on `KClassDecl` (`isValueClass` already exists). | MEDIUM |
| **Model** | `Scala3ClassDef` needs an `extends AnyVal` representation (single-param value class) — or an opaque-type-alias node. Additive fields; `checkModelPurity` still applies. | LOW–MEDIUM |
| **`Scala3TypeMapping`** (SHARED FILE) | Remove the `VALUE_CLASS` refusal from `unrepresentableReason`/`unrepresentableConstruct`. Add a mapping path: a value-class-typed reference maps either to the value-class name (Scala sees an `AnyVal`) or to its erased underlying type — **and the choice must be threaded to runtime backing** because kotlinc erases value-class params in the JVM signature *and* mangles the method name (`foo-<hash>`). `kotlin.UInt`/`ULong`/`UByte`/`UShort` are themselves `@JvmInline value class`es (measured) — they ride the same path plus a stdlib table row. | HIGH |
| **`Scala3TreePickler`** (SHARED FILE) | New `scala.AnyVal` parent shape in `pickleParents` / a `TYPEDEF`-alias-with-`opaque` shape. Structurally modest (parent + one `PARAM`), but a **new measured node shape**. | MEDIUM |
| **Runtime backing** | **New `RuntimeBackingKind` (e.g. `VALUE_CLASS_FORWARD`)**: resolve kotlinc's mangled real method name, emit an un-mangled alias forwarding to it; handle `box-impl`/`unbox-impl`/`constructor-impl` at the call boundary. New ASM emitter. | HIGH |

**Modules/classes touched:** all six modules. `Scala3TypeMapping` and `Scala3TreePickler` — both shared, high-traffic files.
**Integration risk:** HIGH — the single largest v1.1 item. Recommend its own phase, split into two waves: (a) representability / typecheck-only (AnyVal parent, type mapping, remove refusal), then (b) runtime name-mangling + box/unbox. FUTURE-06 (unsigned) closes for free in wave (a)/(b) with a stdlib table row.

---

### 3. Generic-constructor type-argument inference (FEATURE-PARITY row 27)

**Root cause (measured, `GenericConstructorInferenceAcceptanceTest` KDoc):** real scalac pickles the primary constructor's own type-parameter clause as a **`SHAREDtype` address back-reference to the same symbol the enclosing class's type parameter already is** (dotc reuses one `Symbol` for both). `Scala3TreePickler.constructorLevelTypeParam` instead writes a **fresh, independently-bounded `TYPEPARAM`** (`primaryConstructor` -> `cls.typeParams.map { constructorLevelTypeParam(it) }`). Fresh-symbol typechecks and executes fine but breaks type-argument inference (`Box(x)` and `new Box(x)` both fail `Required: Nothing & Box#T`; only `new Box[T](x)` works).

**Does the 08-06 exception generalize?** Partially, and not enough to call it a generalization:

| Aspect | 08-06 (method type-param self-ref) | Row 27 (ctor/class shared symbol) |
|--------|-----------------------------------|----------------------------------|
| Motivation | The shape has **no by-name form** | The current by-name form **works for typechecking**; sharing is opt-in *inference* correctness |
| Scope | Strictly **within one `DEFDEF`** — `defDef()` builds `Picked`/`Patch`/`labels`, `resolvePatches` runs at `pickle()` top level | Spans the **`TEMPLATE` -> primary-constructor `DEFDEF` boundary** |
| Machinery reuse | `Picked`/`Patch`/`concatPicked`/`lengthFramedPicked`/`resolvePatches` already bubble labels to `pickle()` — **reusable** | Same infra reusable in principle, BUT `pickleClass`, `primaryConstructor`, `classLevelTypeParam`, `classParentApply`, `caseAccessor` all currently return plain `ByteArray` and would have to be **converted to the `Picked` protocol** so the class `TYPEPARAM` can carry a label the constructor clause patches against (or emits `SHAREDtype` against) |
| Invariant | Documented as *the one* exception | Would make address bookkeeping a **structural feature of class emission**, forcing a rewrite of the Invariant 1 KDoc |

**Assessment: a genuine architectural change to the pickler's symbol/address model, not a quick patch** — matching FEATURE-PARITY's own verdict ("a materially bigger, riskier version... a real architectural departure").

**Regression surface:** **every generic class Kettle emits** — `Box<T>`, and all of Arrow: `Either`, `Option`, `Ior`, `Some`, `Left`, `Right`, generic data classes, generic sealed hierarchies, generic enums, plus `CaseClassSynthesis`'s generic companion `apply`/`unapply` (which already lean on 08-06's `selfAwareTpt`). The non-generic path must stay **byte-identical** — `03-03`'s 86-byte `GOLDEN_BOX_ASTS` and every golden-byte guard is the tripwire.

**Modules/classes touched:** `Scala3TreePickler.kt` only (`constructorLevelTypeParam`, `primaryConstructor`, `pickleClass`, `classLevelTypeParam`, the `Picked`-protocol conversion). No model/mapper/extractor change.
**Integration risk:** HIGH, concentrated in one shared file. Needs a ground-truth measurement plan first (exact `SHAREDtype` byte shape across the boundary; whether a class `TYPEPARAM` is a legal shared target from a `DEFDEF` type clause), golden-byte regeneration, and full Arrow re-validation as the regression gate.

---

### 4. `typealias`

**Today:** completely dropped. `IrModuleExtractor.extractFile`'s `when` has `else -> Unit // IrTypeAlias, IrScript, IrField ... out of scope`.

**Work:**
- Extraction: new `IrTypeAlias` case -> new neutral node `KTypeAlias(name, typeParams, aliasedType: KTypeRef, visibility)` in `KotlinDecls.kt`.
- Model: `Scala3TypeAlias(name, target)` **already exists** in `Scala3Tree.kt` — but only used *inside* enum/data companions (`MirroredMonoType`). Needs: a top-level slot on `Scala3SourceUnit` (or emit as a `$package`-facade member), and type-parameter support (currently `Scala3TypeAlias` is name+target only).
- Mapper: new `mapTypeAlias` -> `Scala3TypeAlias`.
- Pickler: `Scala3TreePickler.typeAlias()` **already exists** (`TYPEDEF <name> <bare type>`, no `TEMPLATE`) — but hardcodes `owner = null` and has no type-param clause. Extend for package-level placement + `type Foo[A] = Bar[A]` (`TYPEPARAM`/`LAMBDAtpt`).

**Does anything downstream need to see through aliases?** Mostly **no** — Fir2Ir expands type aliases transparently, so `KTypeRef`s referencing an alias arrive already resolved to the underlying `ClassId`. `Scala3TypeMapping` needs no alias-awareness for the common case. Purely additive. Edge cases that need a look: alias to a function type / nullable type, and generic aliases.
**Modules/classes touched:** `IrModuleExtractor` (+case), `kettle-model` (`KTypeAlias`, `Scala3SourceUnit` slot, `Scala3TypeAlias` type params), `KotlinToScala3Mapper` (`mapTypeAlias`), `Scala3TreePickler.typeAlias` (extend).
**Integration risk:** LOW–MEDIUM. Additive; the pickler change is a small extension of an existing writer.

---

### 5. Interface delegation (`class X : Y by z`)

**Today:** likely **already flows through** — kotlinc generates the forwarding members as real methods/properties on `X` with `origin = DELEGATED_MEMBER`, `isFakeOverride = false`, real bodies. `IrModuleExtractor.isEligibleMember()` (`!isFakeOverride && correspondingPropertySymbol == null && !synthesizedDataClass && !synthesizedEnum`) **passes** delegated methods; `extractProperty` handles delegated properties (`IrProperty.isVar`/getter present). `Y` is already in `superInterfaces` -> emitted as a trait parent. The class is a plain class -> its methods get **no** runtime forwarder (called straight through TASTY onto the real root class, which has the real delegating bodies).

**Assessment: mapper-only, quite possibly zero production code.**
**Where it could break:** (a) a delegated member that *is* a fake override in some IR configuration; (b) generic delegation (`class X<T> : List<T> by ...`) hitting the same type-param resolution paths; (c) the delegate backing field `z` if it is a public constructor `val` (exposed harmlessly); (d) **no acceptance-test coverage exists** — this is a test-coverage gap more than a code gap.
**Modules/classes touched:** possibly none; at most `IrModuleExtractor.isEligibleMember` / `KotlinToScala3Mapper`.
**Integration risk:** LOW. Start with a probe test (`kettle-testkit`) to confirm the zero-code hypothesis before budgeting implementation.

---

### 6. `inner class`

**Today:** `IrClass.isInner` is **not read anywhere**. `IrModuleExtractor.extractClass` recurses `irClass.declarations.filterIsInstance<IrClass>()` into `nested`; `KotlinToScala3Mapper.mapTopLevelClass` (CLASS/INTERFACE branch) routes a public non-companion nested class into the **outer's companion object** as `Scala3ObjectDef.nestedClasses` (the Phase 8 `Either.Left` model). That model is **semantically correct only for *static* nested classes** — an `inner` class carries an `$outer` reference and is path-dependent (`outer.Inner`).

**Why this is hard:** `Scala3Tree.kt`'s own Phase 8 KDoc states that 08-07 chose the companion-member model **specifically to avoid** the `SELECTtpt` type-projection shape "Kettle's pickler has never written and only partially measured." A real `inner class` needs exactly that avoided shape: Scala 3 path-dependent types / `Outer#Inner` references pickle via `SELECTtpt`.

**Work:**
- Extraction: `KClassDecl.isInner` (from `IrClass.isInner`); handle the constructor's `$outer` parameter (kotlinc models it — must not leak as an ordinary ctor param).
- Model: distinguish inner from static-nested — a new nesting slot (`Scala3ClassDef.innerClasses` vs `Scala3ObjectDef.nestedClasses`).
- Mapper: `mapTopLevelClass` branches on `isInner` -> real class-body nesting path instead of companion-member path.
- Pickler: **new `SELECTtpt` type-projection node**; class-body-nested `TYPEDEF` placement (not companion-member).
- `Scala3TypeMapping`: inner-class reference resolution (`Outer.Inner` -> path-dependent form, not the owner-qualified-object form `ownerQualified` produces).

**Interacts with the existing nested-class code?** Directly — `mapTopLevelClass`'s nested-class handling, `Scala3ObjectDef.nestedClasses`/`nestedObjects`, `RuntimeBackingSpec.nestedSpecsFor`, and `Scala3TreePickler.ownerReference`/`ownerModuleTypeRef` all assume "every owner is an object." Inner classes break that assumption.
**Modules/classes touched:** `IrModuleExtractor`, `kettle-model` (both files), `KotlinToScala3Mapper`, `Scala3TypeMapping` (SHARED), `Scala3TreePickler` (SHARED — new node kind).
**Integration risk:** MEDIUM–HIGH. Second-hardest after value classes, purely because of the `SELECTtpt` shape that was deliberately dodged in v1.0. Least Arrow-relevant (Arrow uses static nested, not inner).

---

### 7. Complex / named type-parameter bounds (`where T : A, T : B`)

**Today:** the bounds are **already extracted**, then refused.
- Extraction: `IrModuleExtractor.toKTypeParam` sets `upperBounds = superTypes.map { it.toKTypeRef() }` — the **full list**.
- Mapper: `KotlinToScala3Mapper.mapTypeParam` does `when (remainingBounds.size) { 0 -> ANY; 1 -> single; else -> refuse(MULTIPLE_UPPER_BOUNDS) }`.
- Model: `Scala3TypeParam.upperBound: Scala3TypeRef` — **single**.
- Pickler: `classLevelTypeParam` / `constructorLevelTypeParam` / `selfAwareConstructorLevelTypeParam` all write `TYPEBOUNDS(lo, hi)` with one `typeRef(param.upperBound)`.

**Work:**
- Model: `Scala3TypeParam.upperBound` becomes an intersection (add `upperBounds: List<Scala3TypeRef>` or an explicit `Scala3IntersectionTypeRef`).
- Mapper: drop the `MULTIPLE_UPPER_BOUNDS` refusal; build the intersection.
- Pickler: **new `ANDtype(t1, t2, ...)` writer**; the `hi` slot of `TYPEBOUNDS`/`TYPEBOUNDStpt` becomes an `ANDtype` when there is more than one bound. Applied at **3 call sites** (`classLevelTypeParam`, `constructorLevelTypeParam`, `selfAwareConstructorLevelTypeParam`).

**How much of the single-bound path is reusable?** Almost all of it. The `TYPEPARAM name TYPEBOUNDS(lo, hi) [flags]` frame is unchanged; only the `hi` sub-tree changes shape, and the single-bound case stays byte-identical (crucial for golden-byte guards). "Named" bounds (`where`) are just multiple bounds on the same parameter — no naming machinery needed.
**Modules/classes touched:** `kettle-model` (`Scala3TypeParam`), `KotlinToScala3Mapper.mapTypeParam` (+ `typeParamIsMappable` prediction helper), `Scala3TreePickler` (SHARED — new `ANDtype` writer at 3 sites).
**Integration risk:** LOW–MEDIUM. Pickler change is localized and additive; needs ground-truth measurement of the `ANDtype` byte shape. Natural co-tenant of the row-27 phase (both are TYPEPARAM/pickler work).

---

## Shared-file / cross-phase-integration risk

| Shared file | Features that touch it | Risk | Mitigation |
|-------------|------------------------|------|------------|
| **`Scala3TreePickler.kt`** | Complex bounds (`ANDtype`), row 27 (symbol sharing — architectural), value class (`AnyVal` parent), `typealias` (package-level + generic alias), `inner class` (`SELECTtpt`) — **5 of 7 features** | **HIGHEST** | Never run two pickler-touching phases in parallel (also forced by the concurrent-build hazard). Golden-byte guard tests (`GOLDEN_BOX_ASTS`, the `*GroundTruthTest` / `*ShapeAcceptanceTest` pairs) are the tripwire — regenerate once per phase, not per plan. Sequence so row 27 (the invariant-breaking one) lands in a dedicated phase with its own measurement plan. |
| **`Scala3TypeMapping.kt`** | Value class (remove refusal + mapping path + mangling thread-through), `inner class` (inner-ref resolution), `typealias` (only if aliases arrive unexpanded) | MEDIUM | Each is an independent additive branch (`unrepresentableReason`/`toScala3` already fan out cleanly, cf. nullable-primitive and function-type precedents). Keep value-class and inner-class in separate phases. |
| **`KotlinToScala3Mapper.kt`** | Nearly every feature (`mapFunction`, `mapClassDef`, `mapTypeParam`, new `mapTypeAlias`, `mapTopLevelClass`) | MEDIUM | Large file, but changes are mostly independent additive branches / new private methods. The `refuse`-and-continue contract contains blast radius. |
| **`RuntimeBackingSpec.kt` + `RuntimeBackingPass.kt`** | FIDELITY-01 (extend `buildDefaultForwarder` + maybe new ctor kind), value class (new `RuntimeBackingKind`) | MEDIUM | `RuntimeBackingKind` enum + the `render`/`parse` sidecar round-trip must stay in lockstep — add a kind and its parse branch together, cover with `RuntimeBackingSpecTest`. |
| **`IrModuleExtractor.kt`** | `typealias`, `inner class`, value class (un-gate `isValue`), delegation (probably none) | LOW–MEDIUM | Additive `when`/field changes; `checkModelPurity` enforces the seam from the model side. |
| **Model files** (`KotlinDecls.kt`, `Scala3Tree.kt`) | Every feature adds a field or node | LOW | Additive, defaulted fields (the established evolution pattern). `checkModelPurity` guard unchanged. |

---

## Recommended build order

Precedent from v1.0 (`v1.0-ROADMAP.md`): constructs grouped by shared machinery (Data Classes **&** Enums; Extension Functions **&** Objects), 2–13 plans per phase in waves, a designated closing plan does requirements bookkeeping, **fully sequential execution** within a phase.

### Phase A — Retroactive formalization + cheap new constructs
**Features:** formalize FIDELITY-02..06 / FUTURE-07/10/11 / mutable `var` as tracked v1.1 requirements; **interface delegation** (§5); **`typealias`** (§4).
**Rationale:** the formalization is pure bookkeeping + acceptance-test hardening (zero/low code) and unblocks `REQUIREMENTS.md` tracking. Delegation is likely zero-code (probe first). `typealias` is additive and touches the pickler only lightly. None of these contend for `Scala3TreePickler`'s risky surface.
**Shared-file exposure:** minor `Scala3TreePickler.typeAlias` extension; `IrModuleExtractor` (+1 case).

### Phase B — Default argument values, full (FIDELITY-01)
**Features:** non-trailing defaults, `copy()` defaults, constructor/`apply()` defaults, abstract-member defaults.
**Rationale:** self-contained in mapper + `CaseClassSynthesis` + runtime backing; **does not touch `Scala3TreePickler` or `Scala3TypeMapping`**. Early, visible win. Do it **before** any TYPEPARAM churn so `CaseClassSynthesis` edits happen against a stable pickler.
**Shared-file exposure:** `RuntimeBackingSpec` (`buildDefaultForwarder`, possibly a new ctor `RuntimeBackingKind`). No pickler.

### Phase C — Type-parameter fidelity: complex bounds + generic-constructor inference (row 27)
**Features:** complex/named bounds (§7) then row-27 shared-symbol pickling (§3).
**Rationale:** **both rewrite `Scala3TreePickler`'s TYPEPARAM/TYPEBOUNDS/symbol machinery** — concentrate the golden-byte regeneration and the full-Arrow regression gate in one phase instead of two. Complex bounds first (additive, low-risk warm-up + `ANDtype` measurement); row 27 second (architectural, breaks Invariant 1, needs its own ground-truth measurement plan and full Arrow re-validation). **If row 27 proves larger than estimated, split it into its own phase** — it is the single highest-risk change in v1.1.
**Shared-file exposure:** `Scala3TreePickler` — heavy, invariant-affecting. Highest cross-phase risk; must be sequential and isolated.

### Phase D — `@JvmInline value class` + unsigned primitives (FUTURE-05/06)
**Features:** value-class representability then runtime name-mangling / box-unbox; FUTURE-06 rides along.
**Rationale:** the largest item; benefits from a stable pickler (post-Phase C). Two waves: (a) typecheck-only (`AnyVal` parent, `Scala3TypeMapping` un-refusal + mapping), (b) runtime `VALUE_CLASS_FORWARD` backing. Touches all six modules and both shared files — keep it away from Phase C.
**Shared-file exposure:** `Scala3TypeMapping` (major), `Scala3TreePickler` (`AnyVal` shape), new `RuntimeBackingKind`.

### Phase E — `inner class`
**Features:** `IrClass.isInner` extraction, `$outer` handling, `SELECTtpt` pickler node, path-dependent reference resolution.
**Rationale:** needs the `SELECTtpt` shape deliberately avoided in 08-07 — new pickler node + new type-mapping path + rework of the "every owner is an object" assumption. Last because it is the highest chance of schedule slip and the least Arrow-relevant. Ground-truth `SELECTtpt` measurement plan up front.
**Shared-file exposure:** `Scala3TreePickler` (new node), `Scala3TypeMapping`, plus the Phase-8 nested-class model.

### Ordering rationale summary

- **Bookkeeping + free wins first** (Phase A) — unblocks requirement tracking, no pickler contention.
- **FIDELITY-01 before pickler-heavy work** (Phase B) — it is the only substantial feature that avoids both shared hot files.
- **All TYPEPARAM/symbol pickler work in one phase** (Phase C) — regenerate golden bytes and re-validate Arrow once, not repeatedly. Contains the one invariant-breaking change.
- **Value classes after the pickler settles** (Phase D) — biggest surface, wants a stable foundation; isolates the second `Scala3TypeMapping` rewrite from Phase C.
- **`inner class` last** (Phase E) — hardest new pickler shape, lowest external payoff, most likely to slip.

### Features that can share a phase

| Phase | Co-located features | Why they belong together |
|-------|---------------------|--------------------------|
| A | retroactive formalization + interface delegation + `typealias` | all low/zero code, independent, no risky shared-file contention |
| C | complex bounds + generic-constructor inference (row 27) | both rewrite the pickler's TYPEPARAM/symbol machinery; single golden-byte + Arrow-regression gate |

Everything else (FIDELITY-01, value classes, `inner class`) is substantial enough — and, for value classes and `inner class`, shared-file-risky enough — to warrant a solo phase.

---

## Anti-patterns (Kettle-specific, from the v1.0 record)

### Adding address bookkeeping to the pickler casually
**What people do:** reach for a `SHARED`/`TYPEREFdirect` back-reference because "that's what dotc does."
**Why it's wrong:** Invariant 1 exists because by-name emission keeps the pickler stateless and golden-byte-testable; 08-06 is the *one* sanctioned exception and it is strictly DEFDEF-local.
**Do this instead:** write the node out again by name; only break the invariant with a dedicated measurement plan, a regression gate (full Arrow), and a rewrite of the invariant KDoc — as row 27 requires.

### Guessing an unmeasured TASTY shape
**What people do:** implement a node from training-data memory of the TASTY format.
**Why it's wrong:** the project's founding discipline is "measured, not assumed" — every new shape is verified against real dotc/scalac/kotlinc output (javap, TASTY byte dumps, tasty-query) first. `MirroredMonoType` for generic types was *skipped entirely* rather than guessed.
**Do this instead:** a measurement-only plan (`*GroundTruthTest`) precedes the implementation plan — the v1.0 pattern for every phase.

### Ticking a requirement before rung-3 evidence
**What people do:** mark a feature complete on a passing typecheck.
**Why it's wrong:** FIDELITY-01/05, FUTURE-01/05 all typechecked while throwing at runtime. Only real kotlinc -> real plugin -> real scalac -> real JVM *execution* counts.
**Do this instead:** every requirement needs an acceptance test that executes on both Scala matrix legs; only the phase's closing plan ticks IDs.

### Running two Gradle builds in the same checkout
**What people do:** parallelise plans within a phase.
**Why it's wrong:** documented concurrent-build hazard (08-05, 08-10).
**Do this instead:** fully sequential plan execution within every phase, as Phases 9 and 10 did.

---

## Sources

- Kettle v1.0 source, read directly (2026-08-29):
  - `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (Invariant 1 KDoc, `constructorLevelTypeParam`, `defDef`/08-06 exception, `Picked`/`Patch`/`resolvePatches`, `typeAlias`, `classLevelTypeParam`)
  - `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (`mapFunction`, `mapClassDef`, `mapTypeParam`, `mapTopLevelClass`), `Scala3TypeMapping.kt`, `CaseClassSynthesis.kt`
  - `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`, `.../intermediate/KotlinDecls.kt`
  - `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`, `RuntimeBackingPass.kt`, `DefaultForwarderRuntimeBacking.kt`
  - `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`
- `.planning/PROJECT.md` (Constraints, Key Decisions — Invariant 1, concurrent-build hazard, sequential execution)
- `.planning/FEATURE-PARITY.md` (row 27 root-cause paragraph; 2026-08-29 footer entries on FIDELITY-01..06 / FUTURE-01/05/07/10/11 "zero production code" vs real fixes)
- `.planning/milestones/v1.0-ROADMAP.md` (phase-grouping precedent, wave structure, closing-plan bookkeeping rule)

---
*Architecture research for: Kettle v1.1 Extended Kotlin Fidelity*
*Researched: 2026-08-29*
