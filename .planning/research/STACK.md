# Stack Research — v1.1 "Extended Kotlin Fidelity"

**Domain:** Kotlin compiler plugin emitting Scala 3 TASTY — per-feature API-surface research for the v1.1 milestone
**Researched:** 2026-08-29
**Confidence:** HIGH for the tooling baseline and the TASTY tag / Kotlin-IR-API names (verified against the resolved
`kotlin-compiler-2.4.0.jar`, `tasty-core_3` 3.3.5 / 3.3.8 / 3.8.0 / 3.8.4 `TastyFormat.scala` + bytecode, and Kettle's
own shipped v1.0 source); MEDIUM for the recommended Scala-3 *target shapes* of the two hardest features (value classes,
inner classes), which need a ground-truth spike before a shape is locked.

> This document does **not** re-litigate the v1.0 stack decisions. Kettle already ships on Kotlin 2.4.0 (K2-only) +
> `IrGenerationExtension` + a hand-written pickler on `org.scala-lang:tasty-core_3` + `tasty-query_3` 1.8.0 test oracle +
> both-legs (Scala 3.3.8 / 3.8.4) real-scalac acceptance. See the 2026-08-01 sections below (retained verbatim) for that
> baseline and its sources. **v1.1 adds no new production or test dependency.** The work is entirely inside the five
> existing modules.

---

## v1.1 headline: no new dependencies, five feature areas, two of them need new pickler machinery

| Feature area | Kettle modules touched | New production machinery? | Risk |
|---|---|---|---|
| FIDELITY-01 full default values (non-trailing, ctor, `copy()`, abstract) | mapper, model, emitter (runtime-backing) | Extends existing `DEFAULT_FORWARD` machinery; a design choice on *non-trailing* representation | Medium |
| FUTURE-05/06 `@JvmInline value class` + unsigned | model, mapper, emitter (new RuntimeBackingKind + name-demangling), pickler (new TASTY shape) | **Yes — new** | High |
| Row 27 generic-constructor type inference | emitter/pickler only | Extends the 08-06 `Picked`/`Patch` address-patch infra across a `TEMPLATE` scope boundary | Medium |
| `typealias` | model, extractor, mapper (+ pickler only for *parameterized* aliases) | Simple aliases: **no** (reuses `Scala3ObjectDef.typeAliases` + `typeAlias()` writer). Parameterized: small `LAMBDAtpt` addition | Low / Medium |
| Interface delegation (`class X : Y by z`) | (likely none) | **No** — synthesized forwarders are ordinary `IrSimpleFunction`s the extractor already accepts | Low |
| `inner class` + outer reference | model, extractor, mapper, pickler (`SELECTtpt` / genuine class-in-class nesting) | **Yes — new** (or accept a pragmatic "outer as explicit ctor param" fallback) | High |
| Complex type-param bounds (`where T : A, T : B`) | model, mapper, pickler (`ANDtype` writer) | Small — one new pickler branch + lift the mapper refusal | Low / Medium |

---

## Per-feature API surface

Notation: `IR` = Kotlin 2.4.0 compiler-IR accessor (in `org.jetbrains.kotlin.ir.*`, seen from
`IrGenerationExtension.generate`, i.e. **after Fir2Ir, before JVM lowering**). `TASTY` = `dotty.tools.tasty.TastyFormat`
constant (tag numbers identical across TASTY 28.3 → 28.8, verified in `tasty-core_3` 3.3.5 and 3.8.0). `JVM` = fact about
kotlinc-emitted `.class` bytecode. `Harness` = what the test layer needs.

### 1. FIDELITY-01 — full default argument values

**Today:** only a *strict trailing run* of defaulted value parameters on a non-abstract, non-extension, non-context
top-level/member function. `KotlinToScala3Mapper.mapFunction` walks `fn.valueParameters.asReversed()` counting
`param.hasDefault`, emits one reduced-arity `Scala3DefDef` per dropped suffix length carrying a
`Scala3DefaultForward(droppedParams, mask)`; `DefaultForwarderRuntimeBacking` gives each a real
`INVOKESTATIC <owner>.<name>$default(...)` body.

**Kotlin `$default` ABI — MEASURED** (`DefaultArgumentGroundTruthTest`, real kotlinc 2.4.0, ASM read-back + reflective
execution):

- For any function/method with ≥1 defaulted value parameter, kotlinc *always* also emits a synthetic
  **`ACC_STATIC`** method `<name>$default(<receiver?>, <all original value-parameter types, in order>, int mask,
  java.lang.Object marker)` — return type identical to the original.
- Instance method → the receiver is an explicit **leading** parameter of `$default` (still `INVOKESTATIC`-callable).
  Measured: `resize$default (Lkettle/sample/Box;IIILjava/lang/Object;)I`.
- `mask` bit `i` set (`1 shl i`, 0-indexed **over value parameters only**, receiver/context excluded) ⇒ parameter `i`
  is taken from its Kotlin default; the value physically passed in that slot is ignored (any same-shaped dummy is safe —
  `ICONST_0` / `LCONST_0` / `ACONST_NULL` etc.).
- `marker` is always `null` from a normal call site (`DefaultConstructorMarker`/`Object` — only non-null for the
  synthetic constructor-delegation path).
- **The mask supports arbitrary subsets, not just a trailing suffix** — measured with `maskFor(1, 2)` dropping the
  middle+last of three. So the ABI is *already* capable of non-trailing defaults; only Kettle's mapper logic is
  trailing-only.

**IR:**
- `IrValueParameter.defaultValue: IrExpressionBody?` → non-null ⇔ this parameter has a Kotlin default. Already threaded:
  `IrModuleExtractor.toKValueParam()` sets `KValueParam.hasDefault = defaultValue != null` — **and this already runs for
  primary-constructor parameters too** (`extractClass` line ~217 maps `primaryConstructor.parameters` through the same
  `toKValueParam()`), so `KClassDecl.primaryConstructorParams[i].hasDefault` is *already populated and currently unused*.
- Constructors: `IrClass.primaryConstructor` (`org.jetbrains.kotlin.ir.util.primaryConstructor`), `IrConstructor` — a
  distinct type from `IrSimpleFunction`, currently never extracted as a callable. `IrConstructor.parameters` filtered to
  `IrParameterKind.Regular`.
- `copy()`: currently *discarded* at extraction (`isSynthesizedDataClassMember()` returns true for `"copy"`) and
  re-synthesized by `CaseClassSynthesis.classMembers` as `Scala3DefDef("copy", selfType, params = ctorParams)` with all
  params **required**.
- Abstract: `IrSimpleFunction.modality == Modality.ABSTRACT` → `KFunctionDecl.isAbstract`. The mapper already suppresses
  overloads for these.

**JVM facts to MEASURE for v1.1** (extend `DefaultArgumentGroundTruthTest`; each is a distinct synthetic method):
- Constructor: expected `<init>(<orig params>, int mask, kotlin/jvm/internal/DefaultConstructorMarker)` — the marker
  type is `DefaultConstructorMarker`, **not** `Object`, for constructors specifically. Confirm the exact
  descriptor + that it is a real constructor (not a `$default` static).
- `data class` copy: expected `copy$default(LFoo;<all field types>ILjava/lang/Object;)LFoo;`, `ACC_STATIC`, same mask
  convention.
- Abstract/open member with a defaulted param: measure whether kotlinc emits `<name>$default` on the declaring class at
  all (for `abstract` it generally does **not** — there is no body to hold the default). If absent, an abstract member's
  default cannot be runtime-backed → represent Scala-side only (see below) or refuse with a diagnostic.

**TASTY — two possible target encodings:**
1. **Reduced-arity overloads** (what Kettle does today; keep as the primary mechanism). Pure existing machinery:
   ordinary `DEFDEF` with fewer `PARAM`s, `Scala3DefaultForward` drives runtime backing. Extending to constructors /
   `copy()` = point the forwarder's `hostInternalName`/`$default` name at `<init>$default` / `copy$default` and adjust
   `DefaultForwarderRuntimeBacking.emitBody` for the `DefaultConstructorMarker` slot.
2. **Scala-native default parameters** (needed for genuinely non-trailing, and the clean representation for `copy`):
   `TASTY.HASDEFAULT()` (tag 31) flag on the `PARAM`, **plus** a sibling method whose name-table entry is
   `NameTags.DEFAULTGETTER` (tag 11) = `<meth-name>$default$<param-num>` (1-indexed). `TastyFormat.scala`:
   *"method with default parameters (default arguments are separate methods with DEFAULTGETTER names)"*. scalac's
   caller-side desugaring inserts `<owner>.<name>$default$i` for each omitted argument.
   - **Blocker:** a `<name>$default$i` getter must *produce the default value*. Kettle is body-less by philosophy and
     the Kotlin default expression lives inside `<name>$default`'s body, not isolable per-parameter. Options for the
     roadmapper: (a) translate just the default-value `IrExpressionBody` for these params (small IR→bytecode translator,
     scoped to constant/simple expressions); (b) restrict Scala-native defaults to *trailing* and keep reduced-arity
     overloads for non-trailing; (c) emit `$default$i` forwarders that call `<name>$default` with an
     all-but-`i`-defaulted mask and a recognizable sentinel, then... (does not generalize — reject).
   - `NameTableWriter` currently has no `DEFAULTGETTER`-kind name entry — small addition (it already does
     `signedRef`/`objectClass`/`qualified`).

**Harness:** `DefaultArgumentGroundTruthTest` template (ASM + reflective exec) per synthetic ABI above; real-scalac
acceptance on both legs for `Foo(x = 1)` / `foo.copy(y = 2)` / omitted-middle call sites; `TastyDump` assertion that the
`HASDEFAULT` flag / `DEFAULTGETTER` name lands where scalac's own output puts it (measure a native Scala
`def f(a: Int, b: Int = 1)` first).

**Reuses vs new:** reduced-arity path = **reuses** (`DEFAULT_FORWARD`, `Scala3DefaultForward`,
`DefaultForwarderRuntimeBacking`). Constructor/`copy` = **small extension** (new forwarder host targets +
`DefaultConstructorMarker` slot). Non-trailing via Scala-native defaults = **new** (`HASDEFAULT` flag write,
`DEFAULTGETTER` name entry, and a default-value decision).

---

### 2. FUTURE-05 / FUTURE-06 — `@JvmInline value class` and unsigned primitives

**Today:** *safely refused.* `IrModuleExtractor.extractClass` early-returns on `irClass.isValue`;
`KTypeRef.isValueClass` (from `classSymbol.owner.isValue`) makes `Scala3TypeMapping.unrepresentableReason` refuse every
declaration that references a value class as a parameter/return/property type. `kotlin.UInt`/`ULong`/`UByte`/`UShort`
are themselves `@JvmInline value class`es (measured) so FUTURE-06 rides on the same refusal.

**IR:**
- `IrClass.isValue: Boolean` — `@JvmInline value class` (single-field) *and* `@JvmInline`-less multi-field value classes.
- `IrClass.valueClassRepresentation: ValueClassRepresentation<IrSimpleType>` — sealed:
  - `InlineClassRepresentation` (single field): `.underlyingPropertyName: Name`, `.underlyingType: IrSimpleType`.
  - `MultiFieldValueClassRepresentation` — out of scope, refuse.
- `org.jetbrains.kotlin.backend.jvm.InlineClassAbiKt.getInlineClassFieldName(IrClass): Name` and
  `unboxInlineClass(IrType): IrType` — both callable at IR time (no `JvmBackendContext` needed).
- **`InlineClassAbi.mangledNameFor(JvmBackendContext, IrFunction, ...)` is NOT callable from
  `IrGenerationExtension.generate`** — it needs the JVM backend context, which does not exist yet. The mangling hash
  (`InlineClassAbi.hashSuffix` — MD5-of-signature, base64) would have to be reimplemented, **or** (recommended) the
  mangled names are read back from the real `.class` files in `RuntimeBackingPass`, which already runs post-kotlinc and
  already reads real bytecode via ASM (`ClassFileEditor`).

**JVM name-mangling scheme — needs a ground-truth spike, but the shape is known:**
- Static factory / accessors on the value class's own compiled class (name is `Foo` at package root, the class is
  *not* `Foo$Inline` — kotlinc keeps the box type as `Foo`):
  `constructor-impl(V)V`, `box-impl(V)LFoo;`, `unbox-impl()V` (instance), `toString-impl(V)String`,
  `hashCode-impl(V)I`, `equals-impl(V, Object)Z`, `equals-impl0(V, V)Z`.
- Any *public* function whose signature contains the value class in a mangling-relevant position gets its JVM name
  suffixed `-<hashSuffix>` (e.g. `plus-WZ4Q5Ns`, `getData-impl` etc.). `hasMangledParameters(IrFunction, ...)` /
  `getHasMangledReturnType(IrFunction)` decide when.
- `-` is not a legal JVM identifier char in source but is legal in bytecode; scalac cannot call such a method by
  Scala name — so a runtime-backing alias is mandatory (same category of problem as FIDELITY-02's `$plus`).

**Scala 3 target — DESIGN DECISION, needs a spike measuring BOTH sides:**
- **Option A — `opaque type`** (closest to Kotlin's erasure semantics; both fully erase to `V`):
  `TASTY.OPAQUE()` (tag 35) flag. Encoded as a `TYPEDEF <name>` whose RHS in the public-facing TASTY is
  `TYPEBOUNDStpt(lo, hi)` bounding by the underlying type, with the *actual* `= V` alias visible only inside the
  defining scope (the companion). Kettle has never written an opaque type; `TastyDump` a native
  `opaque type Meters = Double` first.
- **Option B — `class Foo(val v: V) extends scala.AnyVal`** (closest to what Kettle's runtime-backing machinery can
  bridge): ordinary class `TYPEDEF` extending `scala.AnyVal`, one `CASEaccessor`-less `PARAM`. Runtime backing (a new
  `RuntimeBackingKind.VALUE_CLASS_BRIDGE`) unboxes the Scala wrapper to `V`, `INVOKESTATIC`s the mangled
  `-<hash>`/`-impl` Kotlin method, re-boxes. This is a real new pass but structurally parallel to `OPERATOR_ALIAS` /
  `DEFAULT_FORWARD`.
- Recommendation: **spike both**; if the `opaque` TASTY shape proves writable by-name within invariant-1 discipline,
  prefer A (no runtime bridge for pure pass-through); otherwise B.

**Harness:** a `ValueClassGroundTruthTest` (new) measuring the full `-impl` / `-<hash>` method set for a
1-field value class and for `kotlin.UInt.plus`; real-scalac acceptance for a Kotlin `fun scale(m: Meters): Meters`
called from Scala on both legs; negative control that a raw `Meters`-typed field still round-trips.

**Reuses vs new:** **new.** New model fields (underlying type/field name), new mapper branch (stop refusing), a new
pickler shape (opaque or AnyVal), and — for Option B — a new `RuntimeBackingKind` + a demangling step in
`RuntimeBackingPass`. Highest-effort v1.1 item.

---

### 3. Row 27 — generic-constructor type-argument inference (`Box(x)` / `new Box(x)`)

**Root cause (already measured, `GenericConstructorInferenceAcceptanceTest` KDoc):** real scalac pickles a generic
class's **primary-constructor type-parameter clause** as a `SHAREDtype` address back-reference to *the same* `TYPEPARAM`
node the enclosing class's own type parameter already is (dotc reuses one `Symbol` for both). Kettle's
`Scala3TreePickler.primaryConstructor()` instead calls `constructorLevelTypeParam(it)` which writes a **fresh,
independently-bounded** `TYPEPARAM` — same name/bounds, *different symbol* once unpickled. Typechecks and executes fine;
breaks type-argument *inference*, which needs the shared identity. `new Box[Circle](...)` (explicit type arg) is the
current, always-working workaround.

**TASTY mechanism:**
- `TASTY.SHAREDtype()` (tag 61): grammar `SHAREDtype path_ASTRef` where `ASTRef = Nat` = *"Byte position in AST
  payload"* (a byte offset, relative to the start of the `ASTs` section, of a previously-serialized node). Sibling
  `SHAREDterm` (tag 60) for terms. `firstNatTreeTag = SHAREDterm`, i.e. both take a single `Nat` operand and no length
  prefix.
- This is the *same* address primitive Kettle already uses for the 08-06 exception — `TYPEREFdirect` + a fixed-width
  `Nat` patched with `dotty.tools.tasty.TastyBuffer.putNat`, via the private `Picked` / `Patch` / `resolvePatches` /
  `concatPicked` / `lengthFramedPicked` machinery, resolved exactly once at `pickle()`'s top level ("the one place
  offset 0 truly means the start of the ASTs section").

**How the 08-06 exception works and what is reusable:**
- `defDef()` assigns a per-call `scopeId` (`patchScopeCounter++`) and builds `methodTypeParamLabels: name → "defdef$N:name"`.
- Each of the method's own `TYPEPARAM` `Picked`s is labelled at *local offset 0* (`picked.copy(labels = ... + (label to 0))`).
- A reference to that param (`selfReference()`) emits `TYPEREFdirect` + `addrPlaceholder()` and records a
  `Patch(placeholderOffset, label)`.
- `concatPicked` shifts every label/patch by its piece's start offset as pieces merge; `lengthFramedPicked` shifts by
  the tag+length prefix width; `pickle()` calls `resolvePatches` once at the top, which does `buf.putNat(offset,
  targetAbsoluteOffset, AddrWidth)`.
- **Reusable as-is:** the whole `Picked`/`Patch` plumbing, `resolvePatches`, `addrPlaceholder`, the top-level
  single-resolution point.
- **What's new for row 27:** the reference and its target are in *different children of the `TEMPLATE`* (the class-level
  `TYPEPARAM` list vs. the primary-constructor `DEFDEF`'s type-param slot), not within one `defDef()`. Concretely:
  1. `pickleClass()` must label each `classLevelTypeParam(it, cls)` result at local offset 0 (it currently returns a
     plain `ByteArray` via `concat(typeParams)` — needs to become `Picked`s carried through `concatPicked`).
  2. `primaryConstructor()` (currently returns `ByteArray`) must emit, for each class type parameter, a `SHAREDtype` +
     `addrPlaceholder()` + `Patch` targeting the class-level label — instead of `constructorLevelTypeParam`.
     `primaryConstructor` and everything up to `pickleClass`'s `TEMPLATE` assembly must thread `Picked`.
  3. The class KDoc "invariant 1" gains a *second* documented, narrow exception (first was 08-06).
- **Spike needed:** confirm real scalac 3.3.8 **and** 3.8.4 accept a `SHAREDtype` in primary-constructor `TYPEPARAM`
  position pointing at the class `TYPEPARAM`, and that inference then succeeds. Inference behaviour (SIP-46 creator
  applications, GADT-ish reasoning) differs across 3.3.x/3.8.x — **test both legs explicitly.**

**Harness:** `GenericConstructorInferenceAcceptanceTest` already pins the *broken* behaviour with a "if this now
succeeds, update this row" note — flip it to a positive assertion. Add a `TastyDump`/`Scala3TreePicklerTest`
golden-bytes check that `GOLDEN_BOX_ASTS` and every non-generic-class shape stay byte-identical (same discipline that
protected 08-06).

**Reuses vs new:** **extends existing machinery** — no new dependency, no new tag, reuses the address-patch infra;
new work is threading `Picked` through `pickleClass`/`primaryConstructor` and one `SHAREDtype` write site.
Emitter-only; mapper/model untouched.

---

### 4. `typealias`

**Today:** dropped. `IrModuleExtractor.extractFile`'s `when` has `else -> Unit // IrTypeAlias, IrScript, IrField...`.
Arrow's `IorNel` (a top-level `typealias`) is silently absent from emitted TASTY.

**IR:** `IrTypeAlias` (in `IrFile.declarations`, and in `IrClass.declarations` for nested aliases):
- `IrTypeAlias.name: Name`, `.visibility: DescriptorVisibility`, `.isActual: Boolean`
- `.expandedType: IrType` — the RHS (fully expanded, e.g. `typealias OI = Outer.Inner` → `expandedType = Outer.Inner`)
- implements `IrTypeParametersContainer` → `.typeParameters: List<IrTypeParameter>` for `typealias Predicate<T> = (T) -> Boolean`
- IR dump form: `TYPEALIAS name:Action visibility:public expandedType:kotlin.Function1<..., kotlin.Unit>` with child
  `TYPE_PARAMETER` nodes.

**Model/mapper:** new `KTypeAliasDecl(name, expandedType: KTypeRef, typeParameters, visibility)` + a
`KFileDecl.topLevelTypeAliases` list (and optionally `KClassDecl.nestedTypeAliases`). The mapper routes a top-level
alias into the `<File>$package` facade `Scala3ObjectDef.typeAliases` — **`Scala3TypeAlias` already exists** (currently
only used for enum `MirroredMonoType`), as does the pickler's private `typeAlias()`.

**TASTY:** `TASTY.TYPEDEF()` (tag 131): grammar `TYPEDEF Length NameRef (type_Term | Template) Modifier*` — *"modifiers
type name (= type | bounds) | modifiers class name template"*. A type alias is a `TYPEDEF` carrying a **type tree**
instead of a `TEMPLATE`. The existing `typeAlias()` emits exactly `lengthFramed(TYPEDEF, nat(name) + typeRef(target))` —
**correct as-is for a simple, non-parameterized alias.**
- Parameterized alias RHS: `TASTY.LAMBDAtpt` — grammar `LAMBDAtpt Length TypeParam* body_Term` (`[TypeParams] => body`).
  New pickler branch. Also needs `Scala3TypeAlias` to carry `typeParams`.
- Function-type RHS (`(T) -> Boolean`): maps to `scala.Function1[T, Boolean]` via the existing
  `kotlin.jvm.functions.FunctionN` handling — reuses FIDELITY-07.

**Runtime backing:** **none.** A type alias is compile-time only; it erases to `expandedType`. Zero runtime code, zero
`.kettle-backing` sidecar.

**Harness:** mapper unit test; real-scalac acceptance that `val x: IorNel[String, Int] = ...` resolves through the alias
on both legs; `TastyDump` that the member is a `TYPEDEF` with no `TEMPLATE`.

**Reuses vs new:** simple aliases **reuse** existing (`Scala3TypeAlias`, `typeAlias()`) — work is extraction + mapper
wiring only. Parameterized aliases: **small new** (`LAMBDAtpt`).

---

### 5. Interface delegation (`class X : Y by z`)

**What kotlinc synthesizes** (verified against IR semantics; confirm with a probe test): a private synthetic field
`$$delegate_0` (`IrField`) holding the delegate expression, plus — for every member of `Y` not explicitly overridden in
`X` — an `IrSimpleFunction` (or property accessor) with `origin = IrDeclarationOrigin.DELEGATED_MEMBER`, `isFakeOverride
== false`, whose body forwards to `$$delegate_0.member(...)`. `X.superTypes` genuinely contains `Y`, and the compiled
`X.class` genuinely implements `Y`.

**IR / extractor interaction:** `IrModuleExtractor.isEligibleMember()` filters `!isFakeOverride &&
correspondingPropertySymbol == null && !isSynthesizedDataClassMember() && !isSynthesizedEnumMember()`. A
`DELEGATED_MEMBER` function is **not** a fake override and has no `correspondingPropertySymbol` (unless it's a property
accessor, which is filtered and re-picked-up by `extractProperty`) — **so it already passes the filter and is
extracted as an ordinary method.** Emitted as a body-less `DEFDEF`; at runtime the JVM resolves the call by descriptor
to kotlinc's real forwarding bytecode in `X.class`. This is exactly the BODY-01 model and it already works for this
case.

**Likely v1.1 work:** *verification, not implementation.* Add a real-pipeline acceptance test
(`class Logger : Appender by consoleAppender`, call an inherited method from Scala, assert the runtime result on both
legs). Possible small gaps to check:
- delegated members inherited from a **generic** supertype (`class X : List<String> by ...`) — the forwarder's mapped
  signature must resolve `String`, not a raw type; exercises the 08-06 applied-generic path.
- a `DELEGATED_MEMBER` that is `ACC_SYNTHETIC` or `ACC_BRIDGE` — should still map, but confirm it isn't accidentally
  double-counted with a bridge.
- delegated **`val`/`var`** members → `IrProperty` path (`extractProperty` + `PlainAccessorRuntimeBacking`'s getter/
  setter fallback, already shipped for FIDELITY-04/row-26).

**Reuses vs new:** **no new machinery expected.** Budget it as a probe + acceptance-test plan with a contingency for a
small mapper tweak if generic-supertype delegation misbehaves.

---

### 6. `inner class` + outer reference

**Today:** an `inner class` is extracted as if it were a *static* nested class. `extractClass` reads only
`primaryConstructor.parameters.filter { it.kind == IrParameterKind.Regular }` — it **drops the outer receiver**. 08-07
models every nested (non-inner) class as a member of the outer's **companion object**
(`Scala3ObjectDef.nestedClasses`) — the correct translation of a *static* nested class, wrong for an `inner` class,
which needs an enclosing instance.

**IR:**
- `IrClass.isInner: Boolean` (verified present on `IrClass` in 2.4.0).
- An inner class's `IrConstructor` carries an implicit leading **`IrParameterKind.DispatchReceiver`** parameter of the
  outer type (the `$outer`), *and* the class has a synthetic `$outer` `IrField`. IR dump shows constructors as
  `Outer<T>.constructor(): Outer.Inner<...>` — the outer appears as a receiver, and an inner class of a generic outer
  captures the outer's type parameters (`Inner<Q, Outer(P)>` in dumps — the `Outer(P)` entries are the captured outer
  type params).
- JVM: `new Outer$Inner(outerInstance, args...)`; field `Outer$Inner.this$0` (kotlinc uses `$outer`).

**Scala 3 target — DESIGN DECISION:**
- **Option A — genuine path-dependent inner class.** The `Scala3ClassDef` `TYPEDEF` is nested directly inside the
  outer's `TEMPLATE` (a new model shape — 08-07 deliberately avoided `Scala3ClassDef`-in-`Scala3ClassDef`). References
  to it need `TASTY.SELECTtpt` — grammar `SELECTtpt NameRef qual_Term` (`qual.name`) — which **08-03 flagged as "a shape
  Kettle's pickler has never written and only partially measured."** Highest fidelity, most new pickler work.
- **Option B — outer as an explicit leading constructor parameter.** Model `Outer.Inner` as an ordinary (companion-
  hosted, like 08-07) class whose primary constructor takes `$outer: Outer` first, mirroring how FUTURE-07 folded an
  extension receiver into a leading positional param. Loses `outer.Inner` path-typing sugar for the Scala caller (they
  write `new Outer.Inner(outerInstance, ...)`), but reuses all existing machinery and runtime backing. Honest partial,
  same spirit as FUTURE-07 row 24.
- Recommendation: **Option B for v1.1** unless a `SELECTtpt` spike is cheap; document the ergonomic gap explicitly.

**Harness:** `InnerClassGroundTruthTest` measuring the `$outer` field name + constructor descriptor; real-scalac
acceptance constructing an inner instance and calling a method that uses the outer; both legs.

**Reuses vs new:** Option A = **substantial new** (`SELECTtpt`, class-in-class model, captured outer type params).
Option B = **moderate** (extract `isInner` + outer param, one mapper branch) — recommended.

---

### 7. Complex / named type-parameter bounds (`where T : A, T : B`)

**Today:** refused. `KotlinToScala3Mapper.mapTypeParam` filters `java.lang.Object` out of the upper bounds, then:
`0 bounds → scala.Any`, `1 → that bound`, `≥2 → refuse` with `UnsupportedConstruct.MULTIPLE_UPPER_BOUNDS`.

**IR:** `IrTypeParameter.superTypes: List<IrType>` — **already fully read** into `KTypeParam.upperBounds` by
`toKTypeParam()`. Kotlin's `where` clause is pure syntax; the frontend flattens named + inline bounds into this one
flat list. Multiple entries ⇒ intersection. F-bounded (`T : Comparable<T>`) already works via applied types + the
self-reference machinery.

**Scala 3 target:** `T <: A & B` — an **intersection type**.
- `TASTY.ANDtype()` (tag 165): grammar `ANDtype Length left_Type right_Type` (`left & right`). Sibling
  `ORtype` (167) for unions. Present since ≤ 28.3 (verified in `tasty-core_3` 3.3.5).
- Kettle's `classLevelTypeParam` / `constructorLevelTypeParam` write bounds as `TYPEBOUNDS(lo, hi)` /
  `TYPEBOUNDStpt(lo, hi)` with `hi = typeRef(param.upperBound)`. New: a `Scala3TypeRef` intersection shape (or a
  dedicated `Scala3TypeBound` sum) + an `andType(a, b)` writer = `lengthFramed(ANDtype, typeRef(a) + typeRef(b))`,
  left-folded for >2 bounds.
- **Spike:** confirm scalac 3.3.8 + 3.8.4 accept `ANDtype` directly in `TYPEBOUNDStpt` hi-position (vs. needing a
  `REFINEDtpt` or an `APPLIEDtpt`-wrapped form). Measure a native `def f[T <: A & B]` first with `TastyDump`.
- Method-level multi-bound (`fun <T> f() where T : A, T : B`) also routes through `mapTypeParam` and needs the
  08-06 `selfAwareConstructorLevelTypeParam` path if a bound references a sibling method type param.

**Harness:** `mapTypeParam` unit test (stop refusing); real-scalac acceptance passing a value satisfying both bounds
to a Kettle-emitted `class Repo<T> where T : Entity, T : Serializable`; both legs.

**Reuses vs new:** **small new** — one `ANDtype` pickler branch + a model shape for the intersection bound + lifting one
mapper refusal. Contained.

---

## Version-specific notes: Scala 3.3.8 vs 3.8.4, Kotlin 2.4.0

| Concern | Finding |
|---|---|
| TASTY format target | Stays **28.3-0** (`TastyVersionTarget`), the version 3.3.8 stamps. Every tag v1.1 needs — `SHAREDtype` (61), `SHAREDterm` (60), `ANDtype` (165), `HASDEFAULT` (31), `OPAQUE` (35), `TYPEDEF` (131), `TYPEPARAM` (133), `TYPEBOUNDStpt` (164), `LAMBDAtpt`, `SELECTtpt`, `DEFAULTGETTER` name-tag (11) — is present in `tasty-core_3` **3.3.5** already. No format-version bump. Do **not** switch to `TastyFormat.MajorVersion()`/`MinorVersion()` (those describe the 3.8.4 `tasty-core` artifact = 28.8-0 and would raise the floor — see 02-RESEARCH.md Pitfall 1). |
| `tasty-core_3` production pin | `3.8.4` (28.8) in `gradle/libs.versions.toml` (`tastyCore`), independent of the test matrix (Phase 9). Only used for `TastyBuffer`/`TastyFormat`/`putNat` primitives — constants are value-stable across 28.x. |
| Type-argument **inference** (row 27) | Creator-application (SIP-46) and constraint-solving behaviour genuinely **differs** between the 3.3 LTS line and 3.8 — the row-27 fix **must be acceptance-tested on both legs independently**, not just 3.8.4. A `SHAREDtype`-in-`TYPEPARAM` shape accepted by one is not guaranteed accepted by the other; measure both. |
| `opaque type` (FUTURE-05 Option A) | Semantics stable since 3.0; the *pickled* shape is stable 3.3→3.8. Still `TastyDump` a native opaque type on **both** legs before locking Kettle's encoding. |
| SIP-54 extension resolution | The one known 3.3.8-floor gap (Phase 9, `ScalaVersions` gate). Not re-triggered by any v1.1 feature, but `typealias` + extension interaction should be smoke-tested. |
| Kotlin frontend | 2.4.0 is **K2/FIR only** (K1 removed, `-language-version 1.9` errors). All IR accessors above are the post-2.2 unified-`parameters` / `IrParameterKind` model — already adopted throughout `IrModuleExtractor`. |
| `IrClass.valueClassRepresentation` | Confirmed the accessor name in 2.4.0 (`getValueClassRepresentation(): ValueClassRepresentation<IrSimpleType>`) — **not** the older `inlineClassRepresentation`. `InlineClassRepresentation.getUnderlyingPropertyName()` / `getUnderlyingType()` confirmed. |
| `InlineClassAbi.mangledNameFor` | Requires `JvmBackendContext` ⇒ **unavailable** in `IrGenerationExtension.generate`. Read mangled names from compiled `.class` in `RuntimeBackingPass` instead (it already does ASM read-back). |

---

## What NOT to do in v1.1

| Avoid | Why | Instead |
|---|---|---|
| Adding any new Gradle dependency | The whole feature set is representable with `tasty-core` primitives + existing IR APIs + ASM (already a test dep via the emitter). No TASTY-writer library exists and none is needed. | Extend the five existing modules. |
| Calling `InlineClassAbi.mangledNameFor` / building a `JvmBackendContext` | Not available pre-lowering; pulling in backend context is a large, fragile surface. | Demangle from real bytecode in `RuntimeBackingPass`. |
| Emitting `SHAREDtype` broadly to "de-duplicate" types | Violates the pickler's invariant 1 (write-by-name); every prior attempt to reuse dotc address forms broke golden-byte stability. | Use `SHAREDtype` **only** for the row-27 constructor↔class type-param identity, scoped like the 08-06 `TYPEREFdirect` exception, golden-byte-guarded. |
| Genuine `Scala3ClassDef`-in-`Scala3ClassDef` nesting + `SELECTtpt` for `inner class` on a tight timeline | 08-03 already found `SELECTtpt` "never written, only partially measured" — high risk. | Option B (outer as leading ctor param), document the ergonomic gap like FUTURE-07 row 24. |
| Translating arbitrary default-value expressions for non-trailing defaults | Reintroduces the expression-IR-to-TASTY translator BODY-01 deliberately avoided. | Reduced-arity overloads (trailing + explicit non-trailing combos the mask already supports), or a scoped constant-only default-value translator if genuinely required. |
| Sealing / repurposing `Scala3DefaultForward.mask` semantics | It is measured against kotlinc's `$default` ABI (`1 shl i` over value params, receiver excluded). | Keep the measured convention; add ground-truth tests for `<init>$default` / `copy$default` separately. |

---

## Stack patterns by feature risk

**Low-risk, do first (build confidence, unblock others):**
- `typealias` (simple), interface delegation (probe + acceptance), complex bounds (`ANDtype`). All small, mostly
  mapper/extractor, each independently shippable.

**Medium-risk, needs a pickler spike first:**
- Row 27 (`SHAREDtype` cross-scope address patch, both legs) — emitter-only, unblocks `examples/feature-showcase`
  ergonomics.
- FIDELITY-01 constructor / `copy()` defaults (extend `DEFAULT_FORWARD`).

**High-risk, needs a ground-truth spike measuring both Kotlin ABI and Scala target before planning tasks:**
- FUTURE-05/06 value classes (new `RuntimeBackingKind` + demangling + opaque-vs-AnyVal decision).
- `inner class` (Option A vs B decision).
- FIDELITY-01 non-trailing defaults (Scala-native `HASDEFAULT`/`DEFAULTGETTER` vs. combinatorial overloads).

---

## Sources

- Kettle v1.0 shipped source (read directly): `kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt` (invariant 1,
  the 08-06 `Picked`/`Patch`/`resolvePatches` address-patch mechanism, `typeAlias()`, `constructorLevelTypeParam`),
  `kettle-model/.../scala3/Scala3Tree.kt` (`Scala3DefDef`/`Scala3DefaultForward`/`Scala3TypeAlias`/`Scala3TypeParam`),
  `kettle-model/.../intermediate/KotlinDecls.kt` (`KValueParam.hasDefault`, `KTypeRef.isValueClass`,
  `KTypeParam`/`upperBounds`), `kettle-mapper/.../KotlinToScala3Mapper.kt` + `Scala3TypeMapping.kt`
  (`mapTypeParam` multi-bound refusal, trailing-default-run logic, value-class refusal),
  `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt` (`IrParameterKind`, `toKValueParam`, `isEligibleMember`,
  `IrTypeAlias` drop site, `irClass.isValue` early return), `.../classfile/DefaultForwarderRuntimeBacking.kt` +
  `RuntimeBackingSpec.kt` (`RuntimeBackingKind`, `$default` body emission) — HIGH confidence.
- `kettle-compiler-plugin/src/test/.../DefaultArgumentGroundTruthTest.kt` — the measured kotlinc `$default` ABI
  (static, receiver-as-leading-param, `1 shl i` mask over value params, dummy-ignored, arbitrary non-trailing masks) —
  HIGH confidence (real kotlinc 2.4.0, reflective execution).
- `.planning/FEATURE-PARITY.md` row 27 + the 2026-08-29 footer entries (FUTURE-01/05/06, FIDELITY-01..06) and
  `.planning/phases/08-arrow-real-world-validation/08-06-SUMMARY.md` (the address-patch exception, its scope, the
  `SELECTtpt` "never written" note) — HIGH confidence.
- `dotty.tools.tasty.TastyFormat` — `javap` of `tasty-core_3` 3.3.5 / 3.3.8 / 3.8.0 jars (tag presence + numbers)
  and `TastyFormat.scala` grammar comments from the 3.3.8-sources jar: `TYPEDEF` (131) `= (type_Term | Template)`,
  `TYPEPARAM` (133) `NameRef type_Term Modifier*`, `TYPEBOUNDStpt` (164), `SHAREDtype` (61) `path_ASTRef`,
  `SHAREDterm` (60), `ANDtype` (165) `left_Type right_Type`, `HASDEFAULT` (31) *"default arguments are separate
  methods with DEFAULTGETTER names"*, `OPAQUE` (35), `LAMBDAtpt` `[TypeParams] => body`, `SELECTtpt NameRef qual_Term`,
  `NameTags.DEFAULTGETTER` (11) `<meth-name>$default$<param-num>`, `ASTRef = Nat` *"Byte position in AST payload"* —
  HIGH confidence.
- Resolved `kotlin-compiler-2.4.0.jar` (`javap`): `IrClass.isInner()` / `isValue()` /
  `getValueClassRepresentation(): ValueClassRepresentation<IrSimpleType>`; `InlineClassRepresentation`
  `.getUnderlyingPropertyName()` / `.getUnderlyingType()`; `IrTypeAlias` `.getExpandedType(): IrType` / `.isActual()` /
  `IrTypeParametersContainer`; `InlineClassAbi.mangledNameFor(JvmBackendContext, IrFunction, ...)`,
  `InlineClassAbiKt.getInlineClassFieldName(IrClass)` / `unboxInlineClass(IrType)` / `hasMangledParameters` /
  `getHasMangledReturnType` — HIGH confidence.
- Context7 `/jetbrains/kotlin` (IR test-data dumps): `TYPEALIAS name:X visibility:public expandedType:...` with
  `TYPE_PARAMETER` children; `inner class` IR shape with captured outer type params (`Inner<Q, Outer(P)>`) — MEDIUM-HIGH
  confidence (illustrative dumps, not API reference).
- `gradle/libs.versions.toml` / `gradle.properties`: `tastyCore = 3.8.4`, `kettleScalaLtsVersion = 3.3.8`,
  `kettleScalaLatestVersion = 3.8.4`, Kotlin pinned 2.4.0 — HIGH confidence.

---

## v1.0 baseline (retained from 2026-08-01 research — unchanged for v1.1)

*(The original v1.0 stack research followed here. It established: Kotlin 2.4.0 `kotlin-compiler` `compileOnly` +
`IrGenerationExtension` (backend-only, no FIR extension); a hand-written tree pickler on `org.scala-lang:tasty-core_3`
(no public TASTY writer exists); `ch.epfl.scala:tasty-query_3` 1.8.0 as the unit-level test oracle; embedded
`scala3-compiler_3` for the true both-legs acceptance tests; `kotlin-compiler-internal-test-framework` +
`dev.zacsweers.kctfork` for the Kotlin side; TASTY target pinned to the 28.3-0 LTS floor. All of that still holds —
v1.1 introduces no new dependency and changes no version pin. The full original tables and source list are preserved in
git history at the previous revision of this file.)*

---
*Stack research for: Kettle v1.1 Extended Kotlin Fidelity*
*Researched: 2026-08-29*
