# Phase 17: Value Classes & Unsigned Primitives - Research

**Researched:** 2026-09-03
**Domain:** Kotlin `@JvmInline value class` JVM ABI (name mangling, box/unbox), Kettle's type-mapping +
runtime-backing pipeline, Scala 3 opaque-type / AnyVal TASTY shapes
**Confidence:** HIGH on Kettle's current code (read directly); MEDIUM on kotlinc's exact value-class ABI
(reasoned from the codebase's own recorded measurements + general Kotlin knowledge — the 17-01 ground-truth
plan MUST measure it against the pinned kotlinc 2.4.0, flagged throughout).

---

<user_constraints>
## User Constraints (from 17-CONTEXT.md)

### Locked Decisions

- **Measure before building.** The box-vs-erase matrix is the load-bearing fact; a wrong call means wrong
  descriptors and `runtimeBacking.skipped` (Phase 15's Problem B failure mode). The ground-truth plan
  carries **NO requirement ID** (11-01/12-01/13-01/14-01/15-01 precedent).
- **Erase-to-underlying at the boundary, forward to the real mangled name.** The Scala consumer sees the
  underlying type (`Int`, `String`, `Double`) directly; Kettle's runtime backing forwards to kotlinc's real
  `foo-<hash>impl(...)` / `foo-<hash>(...)` static method, read from the compiled `.class` — the same
  "read the real name from the `.class`, patch a forwarder" strategy `RuntimeBackingPass` already uses.
- **Only the table-stakes positions.** Parameter and return position, underlying = primitive or `String`,
  single field. Every other position/shape → located `VALUE_CLASS` (or more specific) diagnostic.
- **Rung-3 evidence bar:** real kotlinc → real Kettle plugin → real scalac → real JVM `invokeObjectMethod`,
  dual-channel (`kettleWarnings.isEmpty()` + `runtimeBacking.skipped.isEmpty()`) under `-Werror`.

### Claude's Discretion — Target shape (opaque type vs AnyVal vs erase-everywhere)

Decide from ground truth. Measure what real scalac produces for a native `opaque type Meters = Double` and
what a consumer can do with a Kettle-emitted version. **If both `opaque type` and `AnyVal` are materially
harder than erasing to the underlying at every boundary (value-class name never appears in emitted TASTY,
consumer just sees `Int`/`Double`/`String`), the erase-everywhere approach is the honest table-stakes
answer, with the value-class name documented as not surfaced.** The 17-01 ground-truth plan resolves this.

*(Research recommendation below: **erase-everywhere**. See "## Architecture Patterns" → "Target shape".)*

### Structure (locked)

Ground-truth plan (no req ID — method-set + box-vs-erase matrix + opaque-vs-AnyVal decision) →
VALCLASS-01 implementation → VALCLASS-02 implementation (may be small if it rides VALCLASS-01) → closing
plan (only one with `requirements: [VALCLASS-01, VALCLASS-02]`; fast-leg gate + showcases; ticks both;
updates FEATURE-PARITY.md rows 3/4 + the `@JvmInline`/unsigned Extended-Fidelity rows + dated footer).

**A "refuse more, ship less" outcome is an acceptable milestone success** (ROADMAP says so explicitly). If
the ground truth shows the table-stakes case is materially harder than expected, scoping VALCLASS-01/02
down to a documented subset — or even to "still refused, but now with a better diagnostic and a measured v2
plan" — is a legitimate close, mirroring BOUNDS-01 (Phase 15) and INNER-01/DEFARG-03. The planner should
build this fork into the structure.

### Verification policy (STATE.md § "v1.1 Phases 14-17 — fast-leg-only execution")

- Ground-truth test classes run BOTH legs (box-vs-erase matrix + opaque-type shape are leg-compared).
- Full `./gradlew build` gates + showcase rebuilds run FAST LEG (3.8.4) ONLY. VALCLASS-01/02 ticks are
  provisional ("Validated (fast leg)") until Phase 18.

### Deferred Ideas (OUT OF SCOPE — stay refused with a located diagnostic)

Per REQUIREMENTS.md § FUTURE-05/06 "Deferred (v2+)": value class at a generic / nullable / `Any` position;
non-primitive underlying type; nested value class; value class implementing an interface; `kotlin.Result`;
**unsigned arithmetic semantics** (a Scala consumer gets the raw round-trip value, not unsigned-correct
addition). Anything in Phase 18.
</user_constraints>

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| **VALCLASS-01** | A Kotlin function taking or returning a single-field `@JvmInline value class` (over a primitive or `String`) is callable from Scala and executes correctly, via erase-to-underlying plus forwarding to the real mangled method name read from the compiled `.class` | (a) Extend the model to carry the value class's underlying field type (§ "Don't Hand-Roll" #1, § Code Examples). (b) `Scala3TypeMapping` erases a table-stakes value-class ref to its underlying at top-level param/return position (§ Architecture Pattern 1). (c) A new runtime-backing capability resolves kotlinc's mangled method name from the compiled host `.class` by prefix + erased-descriptor match, then patches a forwarder (§ Architecture Pattern 2, § Code Examples). (d) `Scala3TreePickler` almost certainly **unchanged** (§ "State of the Art", § Pitfall 4). |
| **VALCLASS-02** | Kotlin unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`) as parameters and return types are callable from Scala and execute correctly | `kotlin.UInt`/`ULong`/`UByte`/`UShort` ARE single-field `@JvmInline value class`es over `Int`/`Long`/`Byte`/`Short` (recorded 2026-08-29, FEATURE-PARITY.md footer + ARROW baseline). If the extractor reads `classSymbol.owner.isValue` + the underlying field type uniformly for stdlib value classes, VALCLASS-02 is **the same mechanism** as VALCLASS-01 applied to four stdlib types — likely a small implementation plan. The one open risk: does IR expose `kotlin.UInt`'s primary constructor / underlying field the same way as a source-defined value class? 17-01 MUST measure (§ Open Questions #2). |

Ground-truth plan (`ValueClassGroundTruthTest` + a Kotlin-IR/ASM probe) carries **NO requirement ID**.
</phase_requirements>

---

## Summary

Kettle currently **safely refuses** every declaration that mentions a `@JvmInline value class` in a
parameter / return / property / supertype position. The refusal lives in exactly one place —
`Scala3TypeMapping.unrepresentableReason`/`unrepresentableConstruct` (`kettle-mapper`,
`Scala3TypeMapping.kt:202` and `:240`), keyed off `KTypeRef.isValueClass`, which
`IrModuleExtractor.toKTypeRef` threads from `classSymbol.owner.isValue`
(`IrModuleExtractor.kt:630`). The value class's **own** declaration is separately dropped even earlier, at
`IrModuleExtractor.extractClass:215` (`irClass.isValue` → `return null`), so `Meters` never becomes a
`KClassDecl` and never reaches the pickler. There is a currently-unreachable defensive backstop in
`KotlinToScala3Mapper.mapClassDef:618`. `UnsupportedConstruct.VALUE_CLASS` is tracked as `FUTURE-05`
(`UnsupportedFeature.kt:56`).

**What this phase changes:** narrow that blanket refusal so a *table-stakes* value-class reference
(single field, primitive- or `String`-underlying, at a direct non-nullable parameter/return position) is
**erased to its underlying type** in the emitted TASTY, and a runtime-backing forwarder is patched so the
Scala consumer's call to the erased-signature method actually reaches kotlinc's real name-mangled method.
Every other shape stays refused — most already are, a few need a **new explicit guard** (§ "Common
Pitfalls" → "Which sub-cases need a new guard").

**Two foundational gaps** the model has today: (1) the intermediate model captures *that* a type is a value
class (`KTypeRef.isValueClass`) but **not its underlying field type** — that must be added; (2) there is no
concept of kotlinc's mangled JVM method name anywhere in the model or the runtime-backing specs — the
mangle hash is undocumented and version-specific, so it MUST be discovered by scanning the compiled
`.class` at `RuntimeBackingPass` time (the codebase already reads real `.class` bytes in every
`*RuntimeBacking` file; this extends that with a prefix match).

**Primary recommendation:** erase-everywhere (value-class name never appears in emitted TASTY — consumer
sees `Double`/`Int`/`String`). It requires **zero `Scala3TreePickler` change** (matching Phases 12–14),
matches the ROADMAP's own "erase-to-underlying" language, and sidesteps the fact that neither `opaque type`
nor `AnyVal` has any pickler support today (both would be genuinely new, risky TASTY work on the milestone's
last feature phase). The native `opaque type Meters = Double` dump becomes a documented comparison
reference, exactly like 13-01's native inner-class dump.

---

## Standard Stack

No new libraries. This phase is entirely internal to Kettle's existing modules.

| Module | Role in this phase | Key files |
|--------|--------------------|-----------|
| `kettle-model` | Add the value-class underlying-type field to `KTypeRef`; (maybe) a new `UnsupportedConstruct` sub-category | `intermediate/KotlinDecls.kt`, `intermediate/UnsupportedFeature.kt` |
| `kettle-compiler-plugin` (IR extractor) | Populate the new underlying-type field in `toKTypeRef`; measure kotlinc ABI in a probe test | `plugin/ir/IrModuleExtractor.kt` |
| `kettle-mapper` | Narrow the `VALUE_CLASS` refusal → erase table-stakes refs to underlying; add the still-refused guards | `mapper/Scala3TypeMapping.kt`, `mapper/KotlinToScala3Mapper.kt` |
| `kettle-tasty-emitter` (runtime backing) | New capability: resolve kotlinc's mangled method name from the compiled `.class`, patch a forwarder | `emitter/classfile/RuntimeBackingSpec.kt`, `emitter/classfile/ModuleFacadeRuntimeBacking.kt`, `emitter/classfile/RuntimeBackingPass.kt` |
| `kettle-tasty-emitter` (pickler) | **Expected: no change.** Confirm via golden bytes (Pitfall 4) | `emitter/pickle/Scala3TreePickler.kt` |

**Test infra (already wired):** JUnit 5 Jupiter via Gradle `useJUnitPlatform()` in every module;
`ScalaOracle` / `TastyDump` / `AstDecoder` in `kettle-tasty-emitter` test set; `KettleCompilation` +
`KettleEmittedClasspath` + ASM `ClassReader` in `kettle-compiler-plugin` test set. The 12-01/13-01/14-01
two-files-across-two-modules ground-truth split applies again (`kettle-tasty-emitter` test set has neither
kotlinc nor ASM).

---

## Architecture Patterns

### Current `Scala3TypeMapping` structure (first feature phase since Phase 11 to touch it)

`Scala3TypeMapping` (an `object`, `Scala3TypeMapping.kt`) has a deliberately split contract:

- `unrepresentableConstruct(ref): UnsupportedConstruct?` and `unrepresentableReason(ref): String?` —
  callers MUST consult these first (`:193`, `:230`). Both are `when` chains; **the value-class arm is the
  first non-comment branch** (`:202` / `:240`): `ref.isValueClass -> UnsupportedConstruct.VALUE_CLASS`.
  The final branch recurses into `ref.typeArguments` (`:213` / `:255`) — this is how `Box<Meters>` /
  `List<Meters>` get refused today (outer head is fine, recursion hits `Meters.isValueClass`).
- `toScala3(ref): Scala3TypeRef` (`:268`) — throws if `unrepresentableReason != null` (`:269`), then:
  maps type args recursively; type-param refs → `Scala3TypeRef.typeParam`; dotted nested names →
  `ownerQualified`; `kotlin.FunctionN` → `kotlin.jvm.functions.FunctionN`; nullable primitive →
  `NULLABLE_PRIMITIVE_BOXES` (`:105`); then `BUILTINS` table (`:66`); else identity.

**Precedent for propagating a reason (Phase 12 typealias-bad-target):** `KotlinToScala3Mapper.mapTypeAlias`
(`:222`) calls `Scala3TypeMapping.unrepresentableReason(alias.target)` and, on non-null, `refuse(...)` with
the propagated text — a value-class *target* of a typealias already produces a `VALUE_CLASS` diagnostic
this way (STATE.md, 12-02). That propagation stays correct after this phase (a generic-position value class
is still unrepresentable).

### Pattern 1 — Erase a table-stakes value-class ref to its underlying, at top-level positions only

**What:** when a `KTypeRef` is a value class AND satisfies the table-stakes predicate, substitute its
underlying type *before* representability is checked, but **only at a direct parameter / return /
(optionally) property position** — never when it appears as a type argument, never when nullable.

**Why position-scoped substitution rather than a new `toScala3` branch:** `unrepresentableReason` recurses
into type arguments with the same predicate; if the predicate said "table-stakes value class is fine
everywhere", `List<Meters>` would stop being refused — wrong (kotlinc boxes there). The clean split is:
`unrepresentableReason`/`unrepresentableConstruct` keep refusing **all** value classes unchanged; the
erase happens at the handful of call sites in `KotlinToScala3Mapper` that handle a top-level type ref
directly:

| Call site | File:line (today) | In scope for VALCLASS-01? |
|-----------|-------------------|--------------------------|
| function return type | `KotlinToScala3Mapper.kt:1157` | **yes** (fixture: `fun raw(m): Double`, `fun stretch(m): Meters`) |
| function value parameter | `:1227` | **yes** (fixture: `m: Meters`, `a: UInt`) |
| property type | `:1357` (`mapProperty`) | planner's call — fixture doesn't need it; recommend defer unless cheap |
| primary-constructor param | `:678` (`mapClassDef`) / `:388` (enum) | planner's call — recommend defer (a value-class ctor param interacts with `CaseClassSynthesis`) |
| extension receiver / context param | `:1202` / `:1182` | **no** — out of table-stakes scope, keep refusing |

**Recommended shape:** a helper on `Scala3TypeMapping`, e.g.
`fun tableStakesValueClassUnderlying(ref: KTypeRef): Scala3TypeRef?` returning the mapped underlying
`Scala3TypeRef` when `ref` is an eraseable table-stakes value class and `null` otherwise. Each in-scope
call site does `val eff = Scala3TypeMapping.tableStakesValueClassUnderlying(t); if (eff != null) use eff
else <existing unrepresentableReason path>`.

**Table-stakes predicate** (all must hold — the 17-01 ground truth confirms the exact boundary):
1. `ref.isValueClass`
2. `!ref.isNullable` (nullable → kotlinc boxes → refuse — **new guard**)
3. the value class has exactly one field / one primary-constructor parameter (17-01 confirms how to read
   this; single-field is the only `@JvmInline` shape kotlinc allows today anyway)
4. its underlying type is in the primitive-or-`String` allowlist (`kotlin.Int/Long/Short/Byte/Boolean/
   Char/Float/Double/String` — reuse the `BUILTINS` keys minus the reference/collection rows). A
   non-primitive underlying (`NonEmptyList`'s `List`, `Result`'s `Any?`, a nested value class) fails here
   → refuse.
5. the value class declares no supertypes beyond `kotlin.Any` (interface-implementing → kotlinc boxes at
   the interface type → refuse — **new guard, needs 17-01 to confirm it's detectable in IR**)

### Pattern 2 — Resolve kotlinc's mangled method name from the compiled `.class`, then patch a forwarder

**What:** the emitted TASTY says `stretch(Double): Double` (a plain top-level def). scalac compiles the
consumer's `stretch(1.0)` to `INVOKE ... kettle/sample/VC$package.stretch(D)D`. Kettle's
`ModuleFacadeRuntimeBacking` already builds that `VC$package` class with `MODULE$` + a forwarder method per
top-level fun; today the forwarder body is `INVOKESTATIC kettle/sample/VCKt.stretch(D)D`. **kotlinc did not
compile a method named `stretch` — it compiled `stretch-<hash>` (name-mangled to dodge an erasure clash).**
So the forwarder must target the mangled name.

**Why read it from the `.class` and not compute it:** the `-<hash>` suffix is an undocumented,
kotlin-version-specific hash (base of the mangled-parameter JVM descriptors; `NonEmptySet` example in
`ValueClassAcceptanceTest`'s KDoc: `takesWrapper` → `takesWrapper-jj2u0mU`). Reimplementing it is a
maintenance trap. `RuntimeBackingPass` already runs against the compiled output directory and every
`*RuntimeBacking` file already reads real `.class` bytes with ASM `ClassReader` (the "DESCRIPTOR SAFETY
RULE: never trust a computed descriptor over the real class file" —
`DefaultForwarderRuntimeBacking.verify:75`, `ModuleFacadeRuntimeBacking.hostMethodShape:125`).

**Existing machinery to extend:**
- `RuntimeBackingSpec.Forwarder` (`RuntimeBackingSpec.kt:254`) **already** separates the Scala-visible
  `name` from the real `hostName` it invokes — this is the FIDELITY-10 getter-name precedent
  (`defaultOrigin` → `getDefaultOrigin`). A value-class forwarder is the same idea with the real name
  unknown until `.class`-scan time. Add e.g. `hostNameIsValueClassMangled: Boolean` (or an enum
  `HostNameResolution { EXACT, KOTLIN_VALUE_CLASS_MANGLED }`).
- `ModuleFacadeRuntimeBacking.hostMethodShape` (`:125`) builds `name+descriptor -> isStatic`. Currently the
  lookup key is `"${forwarder.hostName}${forwarder.descriptor}"` (`:215`). For a mangled forwarder,
  instead: find the unique method whose name is `"${forwarder.name}-<...>"` (or `startsWith("${name}-")`)
  and whose descriptor equals the **erased** `forwarder.descriptor` (already `(D)D` because
  `Scala3TypeMapping` erased `Meters`→`Double`). Emit the body invoking that resolved name. On 0 or >1
  match → SKIP with a reason (populates `runtimeBacking.skipped` — criterion 4 requires
  `.isEmpty()` for the shipped sub-cases, so a mismatch is a loud test failure, never silent bytecode).
- The class-member (non-top-level) case would go through `PlainAccessorRuntimeBacking` / direct-on-root
  patching instead — **recommend the planner scope VALCLASS-01/02 to top-level functions only** (the
  fixture is top-level; DEFARG-01/03 set the "top-level only, documented" precedent).

**`constructor-impl` / `box-impl` / `unbox-impl`:** for the *table-stakes* round trip (consumer passes a
raw `Double`, gets a raw `Double` back) these are **not needed** — the consumer never constructs a `Meters`
and never sees one. `Wrapper(x)` in `fun makeWrapper(x: Int): Wrapper` compiles to
`makeWrapper-<hash>(I)I` whose body calls `Wrapper.constructor-impl(I)I` internally; Kettle forwards to
`makeWrapper-<hash>`, and `constructor-impl` stays an implementation detail of kotlinc's own method. 17-01
still records the full method set (success criterion 1) so a future v2 (real `Meters` type surfaced to the
consumer) has the measurement.

### Target shape — recommendation: erase-everywhere

| Option | What a Scala consumer can do | Implementation cost | Verdict |
|--------|----------------------------|--------------------|---------|
| **Erase-everywhere** (value-class name absent from TASTY; consumer sees `Double`/`Int`/`String`) | Call `stretch`/`raw`/`addU` with raw underlying values, get raw underlying values back. Cannot name `Meters` or hold a distinct `Meters` type. | `Scala3TypeMapping` erase + the runtime-backing mangled-name resolution. **Zero pickler change.** | **RECOMMENDED** — matches ROADMAP "erase-to-underlying" wording; matches the table-stakes boundary exactly; lowest risk on the last feature phase. |
| Emit `opaque type Meters = Double` | Name `Meters`; distinct at compile time, same at runtime. Needs the alias to live somewhere resolvable — TYPEALIAS-01's `<Base>$package` route. | **New pickler work**: no `OPAQUE` support anywhere today (`grep opaque` in `*/src/main` → 0 hits). New TASTY flag + module-scoped bounds + `TastyQueryReadBackTest`. Regression risk to Phase 16's concurrent pickler changes. | Not for v1.1. Good v2 target; 17-01 dumps the native shape as the reference. |
| Emit a `class Meters(val v: Double) extends AnyVal` | Name `Meters`; Scala-side value class. | **New pickler work**: `AnyVal` parent + single-val-param + Scala's own erasure/boxing rules to reconcile with kotlinc's. Arguably harder than opaque. | Not for v1.1. |

**17-01 must dump** a native `opaque type Meters = Double` (+ a probe object that uses it) on both legs, as
the written comparison reference — NOT a target — exactly as `InnerClassGroundTruthTest` did for native
inner classes.

### Anti-Patterns to Avoid

- **Letting `JvmErasure` / `JvmDescriptors` see a value-class ref.** Phase 15's Problem B: `JvmErasure`
  erases an unknown type-param to `Object`. If the value-class erase happens in `Scala3TypeMapping` (as
  recommended), the value-class name is gone before any descriptor is computed — `JvmDescriptors.descriptorOf(
  Scala3TypeRef("scala","Double"))` = `D` trivially. **Do the erase in the type mapper, never downstream.**
- **Computing the `-<hash>` suffix.** Read it from the `.class`. (Pattern 2.)
- **Un-refusing `NonEmptyList` / `NonEmptySet` / `kotlin.Result`.** 111 Arrow `@JvmInline value class`
  refusals in `ARROW-COVERAGE-BASELINE.md:15` — all `List`/collection-underlying, must stay refused via
  the allowlist guard (Pattern 1 predicate #4). Closing plan asserts the baseline count is unmoved.
- **Touching `Scala3TreePickler` speculatively.** Confirm no change with golden bytes (Pitfall 4).

---

## Don't Hand-Roll

| Problem | Don't build | Use instead | Why |
|---------|-------------|-------------|-----|
| Discover kotlinc's mangled method name | A reimplementation of kotlinc's name-mangling hash | ASM `ClassReader` scan of the compiled host `.class` for `name.startsWith("$base-")` + erased-descriptor match, at `RuntimeBackingPass` time | The hash is undocumented and kotlin-version-specific; every `*RuntimeBacking` file already reads real `.class` bytes (`DefaultForwarderRuntimeBacking.readStaticMembers:39`, `ModuleFacadeRuntimeBacking.hostMethodShape:125`) |
| Model the value class's underlying type | Re-deriving it in the mapper from a `KClassDecl` (there is none — dropped at `IrModuleExtractor.kt:215`) | Populate a new `KTypeRef.valueClassUnderlying: KTypeRef?` field in `IrModuleExtractor.toKTypeRef` (it already has `classSymbol.owner` in hand at `:615`) | The declaration is dropped at extraction; only `toKTypeRef` has the IR symbol to read the primary-constructor param type |
| Value-class → underlying primitive mapping | A second primitive table | Reuse `Scala3TypeMapping.BUILTINS` (`:66`) for both the allowlist check and the final mapping of the underlying ref | Single source of truth for `kotlin.Int → scala.Int` etc. |
| The `VC$package` forwarder class, `MODULE$`, static-vs-instance dispatch | Anything new | `ModuleFacadeRuntimeBacking` already builds it for every top-level fun | Only the target *name* differs for a value-class fun |
| Boxing/unboxing at the boundary for the table-stakes case | `box-impl`/`unbox-impl` calls in a Kettle forwarder | Nothing — kotlinc's mangled method already takes/returns the erased underlying; forward straight through | The consumer only ever handles raw underlying values in the table-stakes scope |

**Key insight:** the value-class ABI is genuinely hairy (private/synthetic `<init>`, static
`constructor-impl`/`box-impl`/`unbox-impl`, per-call-site mangling, position-dependent boxing) — but the
*table-stakes slice* collapses to two mechanical operations Kettle almost already has: "map this type to
its underlying" and "forward to a real method whose name I read off the class file". Everything else is
refused.

---

## Common Pitfalls

### Pitfall 1: Assuming kotlinc always erases a value class at param/return position

**What goes wrong:** you build the erase path, and it silently mis-emits for a boxed position.
**Why:** kotlinc boxes the value class (keeps it a `Wrapper` reference) at: nullable position (`Meters?`),
generic/type-argument position (`List<Meters>`, `Box<Meters>`), `Any`/type-parameter position, and when
overriding a supertype method whose signature isn't value-class-typed. It erases to the underlying only at
a direct, non-nullable, non-generic value position.
**How to avoid:** 17-01's box-vs-erase matrix is success criterion 1. Pin every position with real
bytecode. The table-stakes predicate (Pattern 1) encodes exactly the erase cases.
**Warning signs:** a forwarder descriptor with `Lkettle/sample/Wrapper;` in it; `runtimeBacking.skipped`
non-empty.

### Pitfall 2: `runtimeBacking.skipped` non-empty for a shipped sub-case

**What goes wrong:** the mangled-name scan finds 0 or >1 candidates, the forwarder is skipped, the emitted
TASTY typechecks but `NoSuchMethodError` at runtime — exactly the trap FUTURE-05 was refused to avoid.
**Why:** wrong erased descriptor (Pitfall 1), or the method is `private`+synthetic with a differently-named
public bridge, or there IS an unmangled overload too and the match is ambiguous.
**How to avoid:** 17-01 records the *full* method set for `fun stretch(m: Meters): Meters` and
`fun raw(m: Meters): Double` — including access flags and whether an unmangled synthetic bridge coexists.
The acceptance test asserts `out.attribution.runtimeBacking.skipped.isEmpty()` (dual-channel, criterion 4).

### Pitfall 3: `kotlin.UInt` behaves differently from a source-defined value class in IR

**What goes wrong:** VALCLASS-01 works, VALCLASS-02 doesn't, because `classSymbol.owner.isValue` or the
primary-constructor read returns something unexpected for a stdlib-compiled value class.
**Why:** `kotlin.UInt` comes from `kotlin-stdlib` as compiled metadata, not source IR; its
`constructor-impl`/`box-impl` set and its `@JvmInline` marker may present differently.
**How to avoid:** 17-01 measures `kotlin.UInt` (and at least one of `ULong`/`UByte`/`UShort`) with the
same probe as `Meters`: `isValue`, underlying field type, the full `-impl` set, and the descriptor of a
user `fun addU(a: UInt, b: UInt): UInt`. If it diverges, VALCLASS-02 gets its own handling (or a documented
partial).
**Warning signs:** `UInt` not in any primitive table; `addU`'s real descriptor is `(II)I` but the method is
named plainly (no mangle) — measure, don't assume.

### Pitfall 4: A speculative `Scala3TreePickler` change

**What goes wrong:** the ROADMAP says this phase "touches both shared files"; a planner takes that as a
mandate and adds a pickler branch that isn't needed, moving golden bytes and risking Phase 16's concurrent
pickler work.
**Why:** with erase-everywhere, the pickler only ever sees `Double`/`Int`/`String` where `Meters`/`UInt`
appeared — nothing new. Phases 12, 13, and 14 each predicted a pickler change and shipped with **zero**
(`Scala3TreePickler.kt` byte-identical, confirmed by `Scala3TreePicklerTest` golden bytes +
`TastyQueryReadBackTest`).
**How to avoid:** treat "no pickler change" as the hypothesis; the closing plan's regression guard
(`Scala3TreePicklerTest`, all `*GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`,
`IntersectionBoundGroundTruthTest`, `Row27GroundTruthTest` once Phase 16 lands) must be byte-unmoved.
**If the ground truth shows the pickler genuinely must change** (e.g. the chosen target shape is `opaque
type` after all): that is a documented, narrow deviation from ROADMAP framing — the closing plan's
FEATURE-PARITY footer records it, and the single-value-class-free path must be proven byte-identical
(14-04's `aux ctor route: pickler-branch` precedent).

### Pitfall 5: Interaction with Phase 16's concurrent pickler changes

**What goes wrong:** Phase 16 (GENINFER-02 + BOUNDS-02) lands `Scala3TreePickler` changes (an Invariant-1
primary-constructor change) and is **not yet started** (ROADMAP: "0/TBD, Not started"). Phase 17 must plan
against the *post-16* pickler.
**How to avoid:** the 17 planner reads `Scala3TreePickler.kt` and `16-*-SUMMARY.md` at planning time, after
Phase 16 closes. The closing plan's regression guard explicitly re-confirms Phase 16's generic-constructor
inference and Phase 15's `ANDtype` bounds are unmoved (17-CONTEXT.md `<decisions>` § "Interaction with the
shared files").

### Which sub-cases need a NEW guard (success criterion 4)

| Refused sub-case | Already refused today? | New guard needed? |
|------------------|------------------------|-------------------|
| value class as a type argument (`Box<Meters>`, `List<Meters>`) | **Yes** — `unrepresentableReason` recurses into `typeArguments` (`Scala3TypeMapping.kt:213`/`:255`) and hits `Meters.isValueClass`. Stays refused as long as the erase is **position-scoped** (Pattern 1), not a `toScala3` branch. | No (by construction — don't erase in `toScala3`) |
| nullable value class (`Meters?`) | **Yes** currently (blanket `isValueClass` refusal), but the erase path would wrongly pick it up | **Yes** — table-stakes predicate #2 (`!ref.isNullable`) |
| non-primitive underlying (`NonEmptyList` = `List`, `value class N(val p: List<String>)`) | **Yes** currently | **Yes** — table-stakes predicate #4 (allowlist), or it silently erases to an unrepresentable underlying |
| nested value class (`value class Outer(val inner: Inner)`) | **Yes** currently | Covered by predicate #4 (underlying `isValueClass` ∉ allowlist) — verify 17-01 that the underlying `KTypeRef.isValueClass` is set for the nested one |
| interface-implementing value class (`value class M(val v: Int) : Comparable<M>`) | **Yes** currently | **Yes** — predicate #5. **17-01 MUST measure whether the value class's supertypes are readable** at the point `toKTypeRef` runs (the decl is dropped at `:215`; `classSymbol.owner.superTypes` should still be reachable). If not detectable → documented hole, "ship less" is acceptable. |
| `kotlin.Result<T>` | **Yes** currently | Covered by predicate #4 (underlying `Any?`) + #1 generic; recommend an **explicit named check** anyway since `Result` is common and its diagnostic should name it |
| `Any` position (a `fun f(): Any` returning a `Meters`) | N/A — the signature says `Any`, no value class is visible to Kettle | No guard possible or needed; 17-01 documents that kotlinc boxes to `Object` and Kettle sees only `Object` |
| unsigned **arithmetic** (`a + b` unsigned-correct) | Not applicable — Kettle never translates bodies | No — explicitly out of scope; the consumer gets the raw round-trip value |

---

## Code Examples

### Current refusal (the code this phase narrows)

```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:193-214
fun unrepresentableConstruct(ref: KTypeRef): UnsupportedConstruct? =
    when {
        // FUTURE-05 (found 2026-08-29): a @JvmInline value class -- see KTypeRef.isValueClass's own KDoc
        ref.isValueClass -> UnsupportedConstruct.VALUE_CLASS
        ref.isTypeParameterRef && ref.typeArguments.isNotEmpty() -> UnsupportedConstruct.HIGHER_KINDED_TYPE
        ref.simpleName.contains('.') && !isPlainDotChain(ref.simpleName) -> UnsupportedConstruct.NESTED_TYPE_REFERENCE
        else -> ref.typeArguments.firstNotNullOfOrNull { unrepresentableConstruct(it) }
    }
```

### The model field to add

```kotlin
// kettle-model/.../intermediate/KotlinDecls.kt  — KTypeRef, additive/defaulted
data class KTypeRef(
    val packageName: String,
    val simpleName: String,
    val typeArguments: List<KTypeRef> = emptyList(),
    val isTypeParameterRef: Boolean = false,
    val isNullable: Boolean = false,
    val isValueClass: Boolean = false,           // :76 — exists today
    /**
     * VALCLASS-01: when [isValueClass], the single primary-constructor parameter's type
     * (`Meters(val v: Double)` -> `kotlin.Double`; `kotlin.UInt` -> `kotlin.Int`). Null when not a
     * value class OR the value class is not single-field / its field type could not be read. The
     * table-stakes erase path in Scala3TypeMapping fires only when this is a primitive/String.
     */
    val valueClassUnderlying: KTypeRef? = null,  // NEW
)
```

```kotlin
// kettle-compiler-plugin/.../ir/IrModuleExtractor.kt  — inside IrType.toKTypeRef(), near :624
return KTypeRef(
    packageName = classId.packageFqName.asString(),
    simpleName = classId.relativeClassName.asString(),
    typeArguments = typeArguments,
    isNullable = isNullable(),
    isValueClass = classSymbol.owner.isValue,
    valueClassUnderlying =
        if (classSymbol.owner.isValue)
            classSymbol.owner.primaryConstructor            // 17-01: confirm reachable for kotlin.UInt too
                ?.parameters?.singleOrNull { it.kind == IrParameterKind.Regular }
                ?.type?.toKTypeRef()
        else null,
)
```

### The erase helper + call-site pattern (mapper)

```kotlin
// Scala3TypeMapping — NEW
private val VALUE_CLASS_UNDERLYING_ALLOWLIST: Set<String> =
    setOf("kotlin.Int","kotlin.Long","kotlin.Short","kotlin.Byte",
          "kotlin.Boolean","kotlin.Char","kotlin.Float","kotlin.Double","kotlin.String")

/** VALCLASS-01: the mapped underlying type when [ref] is a table-stakes value class usable at a direct
 *  parameter/return position, or null (caller then falls through to the ordinary unrepresentableReason path,
 *  which still refuses every non-table-stakes value-class shape). */
fun tableStakesValueClassUnderlying(ref: KTypeRef): Scala3TypeRef? {
    if (!ref.isValueClass || ref.isNullable) return null
    val underlying = ref.valueClassUnderlying ?: return null
    if (underlying.dottedName !in VALUE_CLASS_UNDERLYING_ALLOWLIST) return null
    // 17-01: also gate on "declares no non-Any supertype" if measurable
    return toScala3(underlying)   // reuses BUILTINS / NULLABLE_PRIMITIVE_BOXES
}
```

```kotlin
// KotlinToScala3Mapper.mapFunction — return type, ~:1157
val erasedReturn = Scala3TypeMapping.tableStakesValueClassUnderlying(fn.returnType)
val returnTypeReason = if (erasedReturn != null) null
                       else Scala3TypeMapping.unrepresentableReason(fn.returnType)
if (returnTypeReason != null) { refuse(...); return emptyList() }
// ... primary = Scala3DefDef(returnType = erasedReturn ?: Scala3TypeMapping.toScala3(fn.returnType), ...)
```

### The runtime-backing mangled-name resolution (emitter)

```kotlin
// ModuleFacadeRuntimeBacking — replacing the exact-key lookup at :215 for a value-class forwarder
// today:   val key = "${forwarder.hostName}${forwarder.descriptor}"; shape.members[key]
// value-class case: scan hostMethodShape for the mangled sibling
val candidates = shape.members.keys.filter { k ->
    k.startsWith("${forwarder.name}-") && k.endsWith(forwarder.descriptor)   // erased descriptor already
}
when (candidates.size) {
    1 -> { /* emit body: INVOKESTATIC host, <mangled name>, forwarder.descriptor */ }
    else -> skippedMembers += "kettle: ${forwarder.hostInternalName}.${forwarder.name}-<mangled>" +
        "${forwarder.descriptor} — found ${candidates.size} candidates ${candidates}; skipped"
}
```

### The round-trip fixture (from 17-CONTEXT.md § Specific Ideas)

```kotlin
// Kotlin (real kotlinc)
package kettle.sample

@JvmInline value class Meters(val v: Double)

fun stretch(m: Meters): Meters = Meters(m.v * 2.0)
fun raw(m: Meters): Double = m.v
fun addU(a: UInt, b: UInt): UInt = a + b
```

```scala
// Scala consumer — VALCLASS-01 asserts 6.0, VALCLASS-02 asserts the raw round-trip value
package kettle.consumer.vc
import kettle.sample.{stretch, raw, addU}
object Consumer:
  def run: Double = raw(stretch(3.0))          // erase-everywhere: `Meters` is `Double` to the consumer
  def runU: Int  = addU(2, 3)                   // `UInt` is `Int`; raw value, no unsigned semantics
```

*(Under erase-everywhere the consumer literally writes `Double`/`Int`. If a later decision surfaces the
name, `stretch` would take/return an `opaque type Meters`. The 17-01 opaque-type dump measures that shape.)*

---

## State of the Art

| Old approach (pre-2026-08-29) | Current (this codebase, today) | Phase 17 |
|------------------------------|-------------------------------|----------|
| Value-class-typed fun mapped as an ordinary class ref → typechecks, `InvocationTargetException` at runtime | Blanket refusal in `Scala3TypeMapping` keyed on `KTypeRef.isValueClass`; decl dropped at `IrModuleExtractor.kt:215`; `ValueClassAcceptanceTest` proves the refusal | Narrow the refusal to non-table-stakes shapes; erase table-stakes refs; forward to the `.class`-read mangled name |
| — | No `opaque type` / `AnyVal` support anywhere (`grep -r opaque */src/main` → 0) | Stays 0 (erase-everywhere); native `opaque type` dumped as reference only |
| — | No mangled-name concept in the model or `RuntimeBackingSpec` | New `.class`-scan resolution in `ModuleFacadeRuntimeBacking` |
| — | `KTypeRef` carries `isValueClass` but not the underlying type | Add `KTypeRef.valueClassUnderlying` |

**Deprecated / not to be used:** unnamed context receivers, `-Xcontext-receivers` — irrelevant here.
`kotlin.Result` support — explicitly v2.

**kotlinc value-class ABI facts recorded by this codebase (2026-08-29, `FEATURE-PARITY.md:398-411`,
`KotlinDecls.kt:56-75`, `ValueClassAcceptanceTest` KDoc) — treat as MEDIUM confidence, 17-01 re-measures:**
- real `<init>` is `private` + synthetic; construction goes through a static `constructor-impl` factory
  that returns the **unboxed** underlying (never a `Wrapper` reference) in the common case
- a fun taking a value class as a parameter gets an undocumented `-<hash>` name-mangle on the real compiled
  method (`takesWrapper` → `takesWrapper-jj2u0mU`) to avoid an erasure clash
- `kotlin.UInt`/`ULong`/`UByte`/`UShort` **are** `@JvmInline value class`es (direct measurement)
- Arrow's `NonEmptyList`/`NonEmptySet` are value classes over collections → 111 refusals, must stay refused

---

## Open Questions

1. **The exact box-vs-erase position matrix, and the full method set for `fun stretch(m: Meters): Meters`.**
   - Known: param position erases + mangles; construction via `constructor-impl`.
   - Unclear: does a *return*-only value class erase or box? Is there an unmangled synthetic bridge
     alongside the mangled method? Is `equals`/`hashCode`/`toString` `-impl`? Are the `-impl` methods
     `public static`? What is the descriptor of `box-impl`/`unbox-impl`?
   - **Resolution:** 17-01 `ValueClassGroundTruthTest` (real kotlinc 2.4.0 + ASM), success criterion 1.
     Records the matrix for `Meters` and for `kotlin.UInt`. NO requirement ID.

2. **Does `kotlin.UInt` present its `isValue` marker and underlying field the same way in IR as a
   source-defined value class?** Determines whether VALCLASS-02 is "free once VALCLASS-01 works" (small
   plan) or needs its own handling / documented partial.
   - **Resolution:** 17-01 probes `kotlin.UInt` with the same IR/ASM measurement as `Meters`.

3. **Is an interface-implementing value class detectable at the point `toKTypeRef` runs?** The decl is
   dropped at `IrModuleExtractor.kt:215`, but `classSymbol.owner.superTypes` should still be reachable from
   the type-ref extraction. If not → the interface-implementing sub-case is a documented hole (acceptable
   "ship less").
   - **Resolution:** 17-01 IR probe asserts `classSymbol.owner.superTypes` contents for
     `value class M(val v: Int) : Comparable<M>`.

4. **Top-level functions only, or also class members / properties / constructor params?** The fixture is
   top-level (→ `ModuleFacadeRuntimeBacking`). A class-member value-class fun would need
   `PlainAccessorRuntimeBacking` / direct-root patching + the same mangled-name resolution there.
   - **Recommendation:** scope VALCLASS-01/02 to **top-level functions** for the shipped tick (DEFARG-01/03
     "top-level only, documented" precedent); note class-member as a documented follow-up. The planner
     decides from 17-01's cost read.

5. **Does erasing change the emitted-TASTY parameter *name* visibility or named-arg behaviour?** Should be
   inert (only the type node changes), but the closing plan's regression guard covers `NamedArgument*`.

6. **`Scala3TreePickler` truly unchanged?** Hypothesis: yes (erase-everywhere). Confirmed only by the
   closing plan's golden-byte guard. If the ground truth forces `opaque type`, this flips — see Pitfall 4.

---

## Validation Architecture

*(`workflow.nyquist_validation: true` in `.planning/config.json` → included.)*

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), Kotlin, via Gradle `useJUnitPlatform()` — wired in `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-testkit` |
| Config file | none — plain `tasks.test { useJUnitPlatform() }` per module `build.gradle.kts`; matrix leg via `-PscalaTestVersion=3.8.4` (fast) / `=3.3.8` (LTS) |
| Quick run command | `./gradlew :<module>:test --tests "dev.kettle.<pkg>.<Name>" --rerun -PscalaTestVersion=3.8.4` |
| Full suite command (this phase) | `./gradlew build --continue -PscalaTestVersion=3.8.4` — **fast leg only** per STATE.md § "v1.1 Phases 14-17"; both legs batched to Phase 18 |
| Ground-truth exception | 17-01 (`ValueClassGroundTruthTest` + the Kotlin-IR/ASM probe + the native `opaque type` dump) runs BOTH legs sequentially (`3.8.4` then `3.3.8` — concurrent-Gradle hazard, STATE.md) |
| Estimated runtime | ~60–120 s single test class (fast leg); ~7–12 min full fast-leg gate |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|--------------|
| (ground truth, NO req ID) | Full `constructor-impl`/`box-impl`/`unbox-impl` method set + box-vs-erase matrix for `Meters` and `kotlin.UInt`; access flags; unmangled-bridge presence | measurement (kotlinc + ASM) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ValueClassIrProbeTest" --rerun -PscalaTestVersion=3.8.4` (then `=3.3.8`) | ❌ Wave 0 |
| (ground truth, NO req ID) | Native `opaque type Meters = Double` TASTY shape + a probe object executing to a pinned value, both legs (comparison reference, NOT a target) | measurement (real scalac) | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.ValueClassGroundTruthTest" --rerun -PscalaTestVersion=3.8.4` (then `=3.3.8`) | ❌ Wave 0 |
| (ground truth, NO req ID) | Today's refusal pinned: `stretch`/`raw`/`addU` all produce a located `FUTURE-05` warning and are absent from TASTY (assertions later INVERTED by the impl plan) | measurement | extend/observe `ValueClassAcceptanceTest` (do not weaken; the impl plan flips) | ✅ `ValueClassAcceptanceTest` (3 refusal tests) |
| **VALCLASS-01** | `raw(stretch(3.0)) == 6.0` from a Scala consumer, `-Werror`, `invokeObjectMethod`, both a value-class param AND a value-class return exercised; `kettleWarnings.isEmpty()` + `runtimeBacking.skipped.isEmpty()` | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ValueClassAcceptanceTest" --rerun -PscalaTestVersion=3.8.4` (assertions flipped `assertFalse`→execute) | ✅ exists, must flip |
| **VALCLASS-01** | A `String`-underlying value class (`value class Name(val s: String)`) round-trips | acceptance (rung-3) | same class, new test | ❌ Wave 0 |
| **VALCLASS-02** | `addU(2,3)` / `ULong`/`UByte`/`UShort` param+return round-trip to the raw value from a Scala consumer, `-Werror`, both legs (ground-truth) / fast leg (acceptance) | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.UnsignedPrimitiveAcceptanceTest" --rerun -PscalaTestVersion=3.8.4` | ❌ Wave 0 |
| (criterion 4) | Generic / nullable / `Any` position, non-primitive underlying, nested value class, interface-implementing value class, `kotlin.Result` each stay refused with a located diagnostic | acceptance (refusal) | new tests in `ValueClassAcceptanceTest` — one `assertTrue(kettleWarnings.any { located + FUTURE-05 })` per sub-case | partial — extend |
| (criterion 4) | Arrow `@JvmInline value class` refusal count unmoved at 111; both Arrow acceptance tests green + unedited | regression | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ArrowEitherAcceptanceTest" --tests "dev.kettle.plugin.ArrowIorAcceptanceTest" --rerun -PscalaTestVersion=3.8.4` + `ARROW-COVERAGE-BASELINE.md` diff | ✅ existing |
| (criterion 4) | `Scala3TreePickler.kt` byte-identical; golden bytes + `TastyQueryReadBackTest` + `MirrorAcceptanceTest` + all `*GroundTruthTest` + Phase 15 `IntersectionBoundGroundTruthTest` + Phase 16 `Row27GroundTruthTest` unmoved | regression (golden byte) | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.Scala3TreePicklerTest" --tests "dev.kettle.emitter.*GroundTruthTest" --tests "dev.kettle.emitter.TastyQueryReadBackTest" --rerun -PscalaTestVersion=3.8.4` | ✅ existing |
| (criterion 4) | both showcases rebuild green (fast leg); full downstream gate green (fast leg) | phase gate | `./gradlew build --continue -PscalaTestVersion=3.8.4` + `examples/feature-showcase/run.sh` + `scala-cli run examples/*/Main.scala --scala 3.8.4` | N/A |

### Sampling Rate

- **Per task commit:** the module-scoped `--tests` command for the file(s) touched, fast leg, `--rerun`.
- **Per plan merge:** the touched module's full `./gradlew :<module>:test -PscalaTestVersion=3.8.4`, PLUS
  the golden-byte guard set (`Scala3TreePicklerTest`, all `*GroundTruthTest`, `TastyQueryReadBackTest`,
  `MirrorAcceptanceTest`, `IntersectionBoundGroundTruthTest`, `Row27GroundTruthTest`) green + byte-unmoved
  on disk, PLUS `ARROW-COVERAGE-BASELINE.md` unmoved.
- **Phase gate (closing plan):** `./gradlew build --continue -PscalaTestVersion=3.8.4` green + both
  showcases rebuilt on the 3.8.4 consumer leg + the full mandatory regression guard `--rerun` green.
  Provisional VALCLASS-01/02 tick ("Validated (fast leg)").
- **17-01 exception:** `ValueClassIrProbeTest` + `ValueClassGroundTruthTest` on BOTH legs sequentially.
- **Deferred to Phase 18:** both-legs full gate, both-legs regression guard, both-legs showcase rebuild.
- **Max feedback latency:** ~120 s (single test class, fast leg).

### Wave 0 Gaps

- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt` — MEASUREMENT
  ONLY, no req ID: kotlinc 2.4.0 + ASM read-back of the full `-impl` / mangled method set for `Meters`,
  a `String`-underlying value class, a nullable/generic-position fixture, an interface-implementing
  fixture, and `kotlin.UInt`; the box-vs-erase matrix; the current-refusal pin. (13-01/14-01 split
  precedent — kotlinc + ASM live in `kettle-compiler-plugin`.)
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ValueClassGroundTruthTest.kt` — MEASUREMENT
  ONLY: native `opaque type Meters = Double` TASTY dump + probe execution, both legs, marked
  "COMPARISON REFERENCE, NOT A TARGET".
- [ ] `.planning/phases/17-value-classes-unsigned-primitives/17-VALUE-CLASS-VERDICT.md` — machine-readable
  verdict lines (`target shape: erase-everywhere | opaque | anyval | refuse`, `valclass scope: functions |
  functions+members`, `valclass-02 route: rides-01 | own-plan | partial`) derived from a filled decision
  table of 17-01 measured values.
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedPrimitiveAcceptanceTest.kt` —
  rung-3 (impl plan).
- [ ] `ValueClassAcceptanceTest.kt` — flip the two positive-refusal tests to positive round-trip for the
  table-stakes case; ADD one refusal test per still-refused sub-case (criterion 4).
- [ ] Framework install: none — JUnit Jupiter already wired everywhere.

### Manual-Only Verifications

None — every behavior is rung-3 automated (fast leg), a deterministic refusal assertion, a golden-byte
regression guard, or a both-legs ground-truth measurement. Showcase rebuilds are scripted.

---

## Sources

### Primary (HIGH confidence — read directly this session)

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — full file; the refusal
  (`:193-256`), `toScala3` (`:268-294`), `BUILTINS` (`:66`), `NULLABLE_PRIMITIVE_BOXES` (`:105`)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `mapClassDef` value-class
  backstop (`:598-628`), `mapFunction` (`:1103-1277`, return `:1157`, params `:1227`), `mapProperty`
  (`:1351-1364`), `mapTypeAlias` reason-propagation (`:222`)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KTypeRef`
  (`:50-95`, `isValueClass:76`), `KFunctionDecl` (`:151-189`, no mangled-name field),
  `KValueParam` (`:129-137`), `KClassDecl` (`isValueClass:347`)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` —
  `VALUE_CLASS("@JvmInline value class", "FUTURE-05")` (`:56`), `UnsupportedFeature.render()` (`:102`)
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — `isValue`
  early-return (`:215`), `isValueClass = irClass.isValue` (`:357`), `toKTypeRef`
  (`:610-632`, `isValueClass = classSymbol.owner.isValue:630`), `toKValueParam` (`:600-608`)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` — full file;
  `RuntimeBackingKind` (`:45`)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — `Forwarder`
  (`:254-284`, `hostName` vs `name`), `allFor` (`:322`), sidecar format (`:286-293`, `:870`, `:966`)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` —
  `hostMethodShape` (`:125`), key lookup + skip (`:212-234`), body emit (`:234-276`)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt` —
  `readStaticMembers`/`verify` descriptor-safety-rule pattern (`:39-91`)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` — full file; the
  3 current refusal proofs + the fixture + the recorded ABI notes in its KDoc
- `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md` — `@JvmInline value class |
  111` (`:15`), the value-class account (`:68-113`)
- `.planning/FEATURE-PARITY.md` — rows 78/79 (`@JvmInline`/unsigned), rows 3/4 (pain points, `:102-103`),
  the 2026-08-29 FUTURE-05 measurement footer (`:398-411`)
- `.planning/REQUIREMENTS.md` — VALCLASS-01/02 (`:65-72`) + the "Deferred (v2+)" note
- `.planning/STATE.md` — "v1.1 Phases 14-17 fast-leg-only", Phase 15 close (Problem B: `JvmErasure` erases
  type-params to `Object`)
- `.planning/phases/17-value-classes-unsigned-primitives/17-CONTEXT.md` — full file
- `.planning/phases/16-generic-constructor-type-inference-f-bounds/16-RESEARCH.md` — Validation
  Architecture section (format reference)
- `.planning/phases/13-inner-classes/13-01-PLAN.md`, `14-01-PLAN.md` — ground-truth plan format
- `.planning/config.json` — `nyquist_validation: true`, `commit_docs: true`

### Secondary (MEDIUM confidence — this codebase's own recorded measurements, to be re-measured by 17-01)

- kotlinc value-class ABI facts: `FEATURE-PARITY.md:398-411`, `KotlinDecls.kt:56-75`,
  `ValueClassAcceptanceTest` KDoc (private/synthetic `<init>`, static `constructor-impl` returning unboxed,
  `-<hash>` param-position mangle, `kotlin.UInt` IS a value class)

### Tertiary (LOW confidence — general Kotlin knowledge, flagged for 17-01)

- Exact box-vs-erase position matrix; whether a return-only value class erases; unmangled-bridge
  coexistence; `box-impl`/`unbox-impl` descriptors; whether `kotlin.UInt` IR exposes its primary
  constructor identically to source value classes; whether an interface-implementing value class's
  supertypes are readable from `classSymbol.owner` at `toKTypeRef` time

---

## Metadata

**Confidence breakdown:**
- Kettle current code (refusal site, extractor, runtime-backing pipeline): **HIGH** — read directly
- Erase-everywhere is the right target shape: **HIGH** — no `opaque`/`AnyVal` support exists; ROADMAP
  wording aligns; Phases 12-14 precedent for zero-pickler-change
- kotlinc value-class ABI details: **MEDIUM** — codebase-recorded but pre-this-phase, 17-01 re-measures
- `kotlin.UInt` rides VALCLASS-01's mechanism: **MEDIUM** — logically follows, IR shape unverified
- Which still-refused sub-cases need a new guard: **MEDIUM-HIGH** — logic is clear, interface-implementing
  detectability is the one unknown

**Research date:** 2026-09-03
**Valid until:** ~2026-10-03 for the Kettle-internal findings (stable); the kotlinc ABI section is only as
current as kotlin 2.4.0 (this project's pin) — re-measure on any kotlinc bump. Re-read `Scala3TreePickler.kt`
and `16-*-SUMMARY.md` after Phase 16 closes (Pitfall 5).
