# Phase 14: Default Argument Values (Full) - Research

**Researched:** 2026-09-03
**Domain:** Kettle's own mapper/pickler/runtime-backing pipeline (internal codebase research, not an external library)
**Confidence:** MEDIUM-HIGH on what exists today (all measured directly from source); LOW-MEDIUM on the unmeasured constructor-ABI and multi-`<init>`-pickling questions the phase's own ground-truth plan must resolve first

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Phase boundary:** Completes FIDELITY-01 (started ad-hoc post-v1.0, formalized in Phase 11 for the
TRAILING-run case only). Three independent extensions to Kotlin default-argument support, all self-contained
in `kettle-mapper` + `CaseClassSynthesis` + runtime backing — this phase does NOT touch `Scala3TreePickler` or
`Scala3TypeMapping` (per `.planning/ROADMAP.md`'s own phase description), so it must land before any
TYPEPARAM-pickler churn (Phase 16).

1. **DEFARG-01 — `copy()` partial application.** A Kettle-emitted data class's `copy()` must be callable with
   a partial argument list (`p.copy(x = 10)`); omitted fields keep their CURRENT value (not the class's
   default). This is Scala's own named/default-argument mechanism operating on the synthesized `copy` method
   — the question is whether Kettle's emitted `copy` signature actually carries the right default-getter
   wiring for scalac to permit partial calls at all.
2. **DEFARG-02 — non-trailing function defaults.** A single defaulted parameter NOT in trailing position
   (`fun f(a, b = 1, c)`) must be omittable from Scala, both positionally-with-trailing-fill and via named
   argument. Currently only a strict TRAILING run of defaulted parameters gets a real Scala overload
   (FIDELITY-01a, Phase 11). Scope is explicitly narrowed to "single-parameter drop + trailing run" — NOT
   arbitrary-subset omission (that needs a real default-getter/expression translator, explicitly deferred
   v2+ since Phase 7).
3. **DEFARG-03 — constructor / secondary-constructor defaults.** A Kotlin primary or secondary constructor
   with default parameters must be callable from Scala omitting the defaulted parameters (`new Foo(1)`).

Out of scope (v2+, unchanged from `REQUIREMENTS.md`): abstract/interface-member defaults; arbitrary-subset
omission via true Scala default-getters. Out of scope for this phase entirely: anything in Phases 15-18
(type bounds, generic-constructor inference, value classes, milestone validation).

### General approach (all three sub-requirements)
- **Measure before building**: for each sub-case, dump the REAL scalac-native shape (a hand-written Scala
  class/method with the equivalent default-argument shape) and compare against what Kettle currently emits,
  before writing any mapper/runtime-backing change. Reuse the Phase 11 FIDELITY-01a mechanism (real,
  executable Scala overloads forwarding to the unchanged plain-defaulted method) as the load-bearing
  precedent — extend its trigger condition, don't replace its strategy, unless measurement shows the
  trailing-run mechanism cannot cover a target case.
- **"Skip with warning, never abort"** applies to every genuinely unrepresentable sub-case — a located
  `UnsupportedFeature`/`UnsupportedConstruct` diagnostic, module still compiles.
- **Rung-3 evidence bar** for all three: real kotlinc → real Kettle plugin → real scalac → real JVM
  execution asserting a concrete value via `invokeObjectMethod`, both matrix legs (3.3.8, 3.8.4), dual-channel
  (`kettleWarnings.isEmpty()` + `runtimeBacking.skipped.isEmpty()`) under `-Werror`.

### DEFARG-01 (`copy()` partial application)
- **Claude's discretion** on the exact mechanism, informed by ground truth: whether Kettle's current
  `copy()` emission already carries correct Scala default-getter wiring (`copy$default$N`) for every
  constructor parameter, or needs a synthesis fix in `CaseClassSynthesis`. Measure first.
- Omitted fields take the field's CURRENT (`this`) value, not the class's original default; do not build
  custom dispatch logic to simulate it if scalac's own mechanism already provides it.

### DEFARG-02 (non-trailing function defaults)
- Scope is exactly: single-parameter drop (any ONE non-trailing defaulted parameter omittable alone, by
  name) PLUS the existing trailing-run mechanism — not arbitrary combinations of multiple non-trailing
  omissions in one call.
- **Erased-signature collision guard is mandatory**: refuse the specific overload with a located diagnostic
  rather than emit broken/ambiguous bytecode — never abort the module.
- Full-arity calls must keep working unchanged — a pure additive change.

### DEFARG-03 (constructor / secondary-constructor defaults)
- Same overload-synthesis strategy as DEFARG-02, applied to constructors: omitting a defaulted constructor
  parameter must route to a real, executable Scala constructor overload holding the Kotlin default value —
  not a `DefaultConstructorMarker`/int-bitmask. Secondary constructors get the same treatment as the primary.

### Ground truth plan
- One plan in this phase is ground-truth/measurement-only and carries NO requirement ID — confirm what
  Kettle emits TODAY for each of the three sub-cases before any implementation plan.

### Claude's Discretion
- DEFARG-01's exact mechanism (see above).
- Diagnostic category chosen for the erasure-collision guard and any other refused sub-case (reuse an
  existing `UnsupportedConstruct` entry unless none fits).

### Deferred Ideas (OUT OF SCOPE)
None beyond `.planning/REQUIREMENTS.md`'s own "Deferred (v2+)" note for this section: abstract/interface-member
defaults; arbitrary-subset omission via true Scala default-getters (needs an expression translator Phase 7
deliberately avoided).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| DEFARG-01 | `p.copy(x = 10)` partial application, omitted fields keep current value | § "DEFARG-01 finding", § "Recommended design: `copy()`" — `copy` currently carries zero default machinery (`CaseClassSynthesis.kt:40`, `CaseClassRuntimeBacking.kt:507-509`); recommend reusing the sibling-overload strategy with a NEW `GETFIELD`-based forward marker, not true `HASDEFAULT`/`DEFAULTGETTER` TASTY (which is unbuilt and would touch the pickler) |
| DEFARG-02 | Single non-trailing defaulted parameter omittable + trailing run keeps working, erasure-collision guard mandatory | § "DEFARG-02 finding" — `DefaultForwarderRuntimeBacking.emitBody` (lines 113-153) hardcodes trailing-suffix argument order and must be generalized to interleave dummies at their ORIGINAL position for a non-trailing drop; `UnsupportedConstruct.DEFAULT_ARGUMENT` already exists, unused, reserved for exactly this refusal; `JvmDescriptors` (erasure computation) lives in `kettle-tasty-emitter`, unreachable from `kettle-mapper` — a duplicate helper is needed there |
| DEFARG-03 | Constructor / secondary-constructor defaulted-parameter omission, `new Foo(1)`, no `DefaultConstructorMarker`/mask in emitted TASTY | § "DEFARG-03 finding — the two blocking gaps" — (a) `Scala3TreePickler.pickleClass` emits EXACTLY ONE `<init>` via a dedicated, non-generic writer (`primaryConstructor()`, lines 298-323), with no multi-constructor mechanism at all; (b) secondary constructors are not extracted AT ALL today (`IrModuleExtractor` reads only `irClass.primaryConstructor`; `IrConstructor` is structurally excluded from every `filterIsInstance<IrSimpleFunction>()` walk) — both are real, unmeasured gaps the ground-truth plan must resolve before any implementation plan is scoped |
</phase_requirements>

## Summary

Phase 11 (FIDELITY-01a) already proved the load-bearing pattern this phase must extend: for a function/method
with a **trailing run** of Kotlin-defaulted parameters, `KotlinToScala3Mapper.mapFunction` synthesizes one
extra, real, separate Scala overload per dropped-suffix-length, and `kettle-tasty-emitter`'s
`DefaultForwarderRuntimeBacking` gives each a real JVM body that pushes dummy values for the dropped
parameters, computes kotlinc's own bitmask, and `INVOKESTATIC`s kotlinc's real synthetic
`<name>$default(...)` method. This is a genuine second Scala overload (not a JVM-native marker+mask on the
SAME method) — confirming the phase's success criterion #4 premise. It needs **zero** `Scala3TreePickler`
changes because a reduced-arity `Scala3DefDef` pickles through the pre-existing, fully generic `defDef()`
writer.

That precedent transfers cleanly to **DEFARG-02** (single non-trailing drop) at the MAPPER level, but the
EXISTING runtime-backing body-emission code (`DefaultForwarderRuntimeBacking.emitBody`) hardcodes
"supplied params first, dropped dummies appended at the end" — correct only because a trailing drop happens
to leave the supplied prefix in original order. A non-trailing single drop needs the dummy value INTERLEAVED
at its original position, which is a real, non-trivial extension of that function (and of the
`RuntimeBackingSpec.DefaultForwarder`/`Scala3DefaultForward` data shapes, which currently only carry a
trailing count + a flat dropped-descriptor list). The erasure-collision guard the phase mandates also needs a
NEW helper: the mapper (`kettle-mapper`) has no access to `JvmDescriptors` (it lives in
`kettle-tasty-emitter`, and `kettle-mapper`'s `build.gradle.kts` depends on `kettle-model` only) — a small,
deliberately duplicated erasure-computation helper is the path consistent with this project's existing
"deliberate duplicate" convention.

**DEFARG-01** (`copy()`) has NO default-argument machinery at all today: `CaseClassSynthesis.classMembers`
builds `copy` as a plain, full-arity `Scala3DefDef`, and `CaseClassRuntimeBacking.apply`'s `copy` bytecode
always requires every accessor. The codebase's own KDoc (`CaseClassRuntimeBacking.kt:27-30`) explicitly
documents this as a "deliberate, known difference from native Scala 3, not a v2 deferral" — i.e. this phase is
the first to touch it. Real Scala 3's own `copy$default$N` mechanism is a genuinely different, more invasive
TASTY shape (`HASDEFAULT` PARAM flag + `DEFAULTGETTER`-tagged name, confirmed present in
`dotty.tools.tasty.TastyFormat` but NEVER used anywhere in Kettle's pickler) that would require touching
`Scala3TreePickler` — in tension with the phase's stated boundary. The tractable, in-boundary alternative is
to reuse the SAME sibling-overload strategy DEFARG-02 uses, but forward the omitted parameter to
`GETFIELD this.<name>` instead of `INVOKESTATIC ...$default` — this needs a NEW forward-marker (not literally
`Scala3DefaultForward`, which is `$default`-specific) but stays entirely inside `CaseClassSynthesis` +
runtime backing, exactly as the phase boundary requires, and needs zero pickler changes for the same reason
the function-overload trick does.

**DEFARG-03** (constructors) is where the phase's stated boundary ("does not touch `Scala3TreePickler`") is
most at risk, and this is the single most important finding to carry into planning:

1. **Pickler gap**: `Scala3TreePickler.pickleClass` calls `primaryConstructor(cls)` exactly ONCE
   (`Scala3TreePickler.kt:124`), via a dedicated writer completely separate from the generic `defDef()` used
   for `cls.methods`. There is no notion of a second/auxiliary `<init>` anywhere in `Scala3ClassDef`
   (`ctorParams: List<Scala3Param>` is singular) or in the pickler. Unlike `copy()` (an ordinary named method
   that can simply gain sibling entries in `cls.methods`), a constructor overload genuinely cannot be added
   today without new pickler-side work — even if that work turns out to be small (e.g. teaching the existing
   generic `defDef()` writer to also accept a `name == "<init>"` entry appended to `cls.methods`, which is
   the most promising un-measured hypothesis).
2. **Extraction gap**: secondary constructors are not modeled AT ALL. `IrModuleExtractor.extractClass`
   reads only `irClass.primaryConstructor` (`IrModuleExtractor.kt:231-236`); `IrConstructor` is a distinct IR
   type from `IrSimpleFunction` and is excluded by construction from every `filterIsInstance<IrSimpleFunction>()`
   walk (confirmed by the class's own KDoc, `IrModuleExtractor.kt:494-496`). `KClassDecl` has no
   `secondaryConstructors` field. Building this is real extractor + model work, in tension with the phase's
   "self-contained in mapper + `CaseClassSynthesis` + runtime backing" framing.

Neither gap is small, and both should be resolved by the phase's own mandated ground-truth plan BEFORE any
implementation plan is scoped — the outcome may require either accepting a documented, narrow pickler/extractor
touch (with explicit sign-off, since it contradicts the phase description in `ROADMAP.md`) or descoping the
secondary-constructor half of DEFARG-03 with a located refusal.

**Primary recommendation:** Run the ground-truth plan FIRST, and give it three concrete measurement targets
beyond what CONTEXT.md already lists: (1) does a hand-written Scala 3 class with an auxiliary constructor
(`def this(...) = this(...)`) pickle as a second ordinary `<init>` DEFDEF reachable through the SAME
machinery `defDef()` already provides, or does it need constructor-specific handling; (2) what exact JVM ABI
does kotlinc compile for a class's OWN primary constructor with a default-valued parameter (is there a
`DefaultConstructorMarker`+mask overload analogous to, but distinct from, the function `$default` static
method — `DefaultArgumentGroundTruthTest.kt` currently measures ONLY functions/methods, never a constructor);
(3) confirm whether secondary constructors need to be extracted from IR at all before DEFARG-03 can be
scoped, or whether the phase should split into "primary-constructor defaults only" (tractable if finding 1
resolves favorably) plus a located refusal for secondary constructors (with a clear rationale for the
executor/orchestrator to accept as an intentional, documented scope cut).

## Architecture Patterns

### The established sibling-overload pattern (Phase 11 / FIDELITY-01a) — the load-bearing precedent

**What:** For a function/method with a trailing run of `hasDefault` value parameters,
`KotlinToScala3Mapper.mapFunction` builds one extra `Scala3DefDef` per dropped-suffix length (fewer `params`,
`defaultForward = Scala3DefaultForward(droppedParams, mask)` set), alongside the always-unchanged full-arity
one. `kettle-tasty-emitter`'s `DefaultForwarderRuntimeBacking.apply`/`emitBody` gives each a real JVM body.

**Where:**
- Trigger + overload synthesis: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1132-1150`
  (`mapFunction`, guarded by `fn.isAbstract || receiverParam != null || contextParams.isNotEmpty()` at
  line 1127 — abstract members, extension functions, and contextual functions get NO overloads at all;
  DEFARG-02/03 must decide whether to inherit this same exclusion set or measure it independently).
- Model: `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:195-203` (`Scala3DefaultForward`)
  and `:241` (`Scala3DefDef.defaultForward`, explicitly documented as adding "NO new TASTY shape" — the
  pickler never reads this field).
- Runtime backing: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt`
  (shared body-emission `emitBody`, lines 113-153, and descriptor-safety `verify`, lines 75-91).
- Two landing sites reuse the identical body shape: `RuntimeBackingKind.DEFAULT_FORWARD` (patches a real,
  kotlinc-compiled root class directly — an ordinary class member's overload) and
  `ModuleFacadeRuntimeBacking`/`CaseClassRuntimeBacking`'s own `spec.defaultForwarders` loop (a
  Kettle-authored facade/companion class — a top-level function's or a data class's companion's overload).
  See `CaseClassRuntimeBacking.kt:340-353` for the companion-forwarder wiring precedent (structurally what
  DEFARG-01 could reuse for `apply`, though not for `copy`, since `copy`'s omitted-value semantics differ —
  see below).

**When to use:** This is the ONLY mechanism this codebase has ever built for representing a Kotlin default in
TASTY without a real Scala default-getter. It needs zero `Scala3TreePickler` changes for any target that is
an ORDINARY named method landing in an already-iterated `methods` list (`cls.methods` for a class,
`objectDef.methods` for a companion/facade) — the pickler's generic `defDef()` writer handles arbitrary
`Scala3DefDef` entries already. It does NOT extend for free to a constructor, because constructors are
pickled through a dedicated, singular writer, not the generic `methods` list (see DEFARG-03 finding below).

### `Scala3DefaultForward`'s trailing-only assumption — must be generalized for DEFARG-02

**What goes wrong if reused unmodified:** `DefaultForwarderRuntimeBacking.emitBody`
(`DefaultForwarderRuntimeBacking.kt:113-153`) loads the NEW (reduced-arity) method's OWN supplied parameters
first, in the new method's own descriptor order, THEN appends one dummy per `droppedParamDescriptors` entry
AT THE END, then the mask, then invokes `<name>$default`. For a trailing drop this is correct because
"supplied prefix, in order" + "dropped suffix, in order" IS the original parameter order. For a single
NON-trailing drop (`fun f(a, b = 1, c)`, dropping `b`), the real `f$default` static method still expects
arguments in ORIGINAL order — `(a, <dummy-b>, c, mask, marker)` — but the current `emitBody` would produce
`(a, c, <dummy-b>, mask, marker)`, a wrong-order call that a real JVM would either reject at verification time
or silently miscompute. `RuntimeBackingSpec.DefaultForwarder.droppedParamDescriptors`'s own KDoc
(`RuntimeBackingSpec.kt:148`) says "JVM descriptor of each DROPPED TRAILING parameter" — confirming this is a
documented, deliberate trailing-only assumption baked into the current shape, not an oversight to work around
silently.

**What to build instead:** Either (a) generalize `DefaultForwarder`/`Scala3DefaultForward` to carry a
per-original-parameter-position ordering (e.g. a sealed "supplied at local slot N" vs "dropped, push dummy of
descriptor D" list, in ORIGINAL declaration order) and rewrite `emitBody`'s loop to walk that list instead of
"all supplied, then all dropped", or (b) keep the trailing-run path untouched and add a second, narrower
sibling mechanism specifically for the single-non-trailing-drop case (simpler code, more duplication — a
defensible choice given this phase's narrow "exactly one non-trailing drop" scope). Either choice is
runtime-backing + model work only; no pickler change either way.

### DEFARG-01 — recommended design for `copy()` partial application

**What's there today:** `CaseClassSynthesis.classMembers` (`CaseClassSynthesis.kt:40`) builds `copy` as
`Scala3DefDef("copy", selfType, params = ctorParams)` — a plain, full-arity method, no `defaultForward`, no
per-parameter default marker (`Scala3Param` itself has no `hasDefault` field at all —
`Scala3Tree.kt:129-136`). `CaseClassRuntimeBacking.apply`'s `copy` bytecode
(`CaseClassRuntimeBacking.kt:507-509`) always requires every accessor, via the same `constructAndReturn`
helper `apply`/`fromProduct` use. The file's own KDoc says this is deliberate, not accidental
(`CaseClassRuntimeBacking.kt:27-30`).

**Why real Scala's own mechanism is out of bounds for this phase:** a real case class's `copy` declares each
parameter with the TASTY `HASDEFAULT` modifier flag (confirmed present at
`dotty.tools.tasty.TastyFormat.scala:223,498,698,763` in the actual scala3 compiler source — this project
depends on `tasty-core_3` 3.3.8/3.8.4) plus a NAME-table entry using the `DEFAULTGETTER` name tag
(`<meth-name>$default$<param-num>`, `TastyFormat.scala:414-415`) pointing at a real, separately-emitted
`copy$default$N` method. Kettle's pickler has never emitted `HASDEFAULT` or a `DEFAULTGETTER`-tagged name
anywhere (`grep` across `kettle-tasty-emitter` found zero hits) — building this is genuinely new
`Scala3TreePickler` work, directly contradicting the phase's stated non-goal.

**Recommended in-boundary design:** reuse the SIBLING-OVERLOAD STRATEGY (not the `Scala3DefaultForward` type
itself, which is `$default`-static-method-specific): `CaseClassSynthesis` synthesizes one extra `copy`
`Scala3DefDef` per omittable trailing/single-non-trailing parameter (same shape restriction as DEFARG-02,
since `copy` success criterion #1's own example, `p.copy(x = 10)` on a two-field `Point(x, y)`, omits `y` —
the trailing field), whose runtime-backing body is `NEW <root>; DUP; <load supplied args>; ALOAD 0; GETFIELD
<root>.<omittedField>; INVOKESPECIAL <root>.<init>; ARETURN` — i.e. `CaseClassRuntimeBacking.constructAndReturn`
generalized to source ONE OR MORE of its arguments from `GETFIELD this.<name>` instead of a supplied local
slot. This needs a new, small model type (e.g. a `Scala3DefDef`-attached "which ctorParams are
field-sourced" marker) and new (but structurally trivial, precedented by the existing GETFIELD-based
accessor methods at `CaseClassRuntimeBacking.kt:491-497`) runtime-backing code — entirely inside
`CaseClassSynthesis` + `CaseClassRuntimeBacking`, zero pickler touch, consistent with the phase boundary.

### DEFARG-03 — the two blocking gaps (read before scoping any plan)

**Gap 1 — no multi-constructor pickling.** `Scala3TreePickler.pickleClass`
(`Scala3TreePickler.kt:116-164`) calls `primaryConstructor(cls)` (`:124`) exactly once; `primaryConstructor`
(`:298-323`) is a DEDICATED writer, structurally unrelated to the generic `defDef()` writer `cls.methods`
uses (different PARAM typing convention — `identTpt` name-only vs. `defDef`'s fuller machinery — different
trailing-flags set, no context/receiver/default-forward handling at all). `Scala3ClassDef.ctorParams` is a
single `List<Scala3Param>` (`Scala3Tree.kt:397-459`) — there is no field for a second constructor's
parameter list anywhere in the model. Adding a reduced-arity constructor overload therefore is NOT free the
way a `copy`/function overload is; it requires either a second call to some `<init>`-writing function, or
teaching `pickleClass` to emit N `<init>` DEFDEFs where the model provides more than one — new
`Scala3TreePickler` code either way, even if a large fraction of `defDef()`'s existing logic turns out to be
reusable for the aux-constructor DEFDEF shape once measured.

**Gap 2 — secondary constructors are not extracted.** `IrModuleExtractor.extractClass` reads only
`irClass.primaryConstructor` (`IrModuleExtractor.kt:231-236` for its parameters; the class KDoc at
`:494-496` confirms `IrConstructor` — the IR type for BOTH primary and secondary constructors — is
categorically excluded from every `filterIsInstance<IrSimpleFunction>()` walk, so a secondary constructor is
invisible to Kettle's whole pipeline today, not merely dropped at the mapper). `KClassDecl`
(`KotlinDecls.kt:308-397`) has no `secondaryConstructors` field. This is model + extractor work, which the
phase description frames as out of scope ("self-contained in mapper + `CaseClassSynthesis` + runtime
backing").

**What primary-constructor defaults get for free vs. what they don't:** `KValueParam.hasDefault`
(`KotlinDecls.kt:129-137`) IS already populated for primary-constructor parameters today — `IrModuleExtractor`
converts every `IrValueParameter` (constructor or function) through the SAME shared `toKValueParam()`
extension (`IrModuleExtractor.kt:572-581`), which reads `defaultValue != null` unconditionally. So the
EXTRACTION-level signal Kettle needs to know "this primary-constructor parameter has a Kotlin default"
already exists and required zero new extractor work — CONTEXT.md's uncertainty about this ("does
`KFunctionDecl`/constructor-param already carry default-value info... or is it currently dropped entirely at
extraction") is resolved: it is already carried, for the PRIMARY constructor only. The blocking work is
entirely in the pickler (Gap 1) and, for secondary constructors specifically, the extractor (Gap 2).

**Unmeasured: kotlinc's own JVM ABI for a constructor with a default parameter.**
`DefaultArgumentGroundTruthTest.kt` (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/`) measures
ONLY functions/methods (`greet`, `threeDefaults`, `Box.resize`) — no fixture in this project has ever measured
what kotlinc compiles for `class Box(val w: Int, val h: Int = 5)`. General JVM/Kotlin knowledge (LOW
confidence here — NOT yet verified against this project's own pinned kotlinc, and the ground-truth plan
should verify or correct this before any implementation plan relies on it) suggests kotlinc does NOT generate
a static `$default` forwarder for a constructor (a JVM `<init>` cannot be `INVOKESTATIC`d); instead it likely
compiles a SECOND `<init>` overload carrying trailing `int mask, kotlin.jvm.internal.DefaultConstructorMarker`
parameters, whose body computes real defaults for masked-off arguments and delegates via
`ALOAD 0; ...; INVOKESPECIAL <init>` to the real full-arity constructor — i.e. a marker+mask pattern similar
in SPIRIT to the function case but different in MECHANISM (constructor chaining via `INVOKESPECIAL`, not a
static helper). If confirmed, Kettle's own synthesized reduced-arity `<init>` overload could reuse the exact
same "push dummy args, push mask, delegate to kotlinc's real, already-compiled marker+mask constructor"
pattern `DefaultForwarderRuntimeBacking` already establishes for functions — this satisfies success
criterion #4 (no marker/mask in Kettle's OWN EMITTED TASTY; calling INTO kotlinc's real marker+mask
constructor from Kettle's own runtime-backing bytecode is a completely different, allowed thing). This
hypothesis is the single highest-value thing for the ground-truth plan to confirm or correct with a real
javap/ASM dump.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "This overload's signature already exists elsewhere on the same owner" | A bespoke ad-hoc `if` chain per call site | The existing `resolveOperatorAliasCollisions`-style dedup pattern (`KotlinToScala3Mapper.kt:936-959`) as a STARTING POINT — but note it compares `Scala3TypeRef` equality, NOT JVM erasure equality, so it does not by itself satisfy DEFARG-02's erasure-collision guard; a NEW erasure-based comparison (mirroring `JvmDescriptors.descriptorOf`, `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt:96-122`) is needed in `kettle-mapper` since the mapper cannot depend on `kettle-tasty-emitter` (`kettle-mapper/build.gradle.kts` declares only `api(project(":kettle-model"))`) |
| "Refuse this construct with a located diagnostic" | A brand-new `UnsupportedConstruct` enum entry | `UnsupportedConstruct.DEFAULT_ARGUMENT` (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt:66`) — ALREADY EXISTS, explicitly documented as unused and "retained... in case a future phase's refusal path does need it." This phase is that future phase. `MEMBER_NAME_COLLISION` is the closest already-USED precedent for a signature clash if `DEFAULT_ARGUMENT` doesn't fit the wording better |
| Computing a JVM erasure descriptor from a `Scala3TypeRef` | A fresh ad-hoc primitive/array/reference table | Mirror `JvmDescriptors.descriptorOf`'s exact algorithm (`kettle-tasty-emitter/.../JvmDescriptors.kt:96-122`) — it already encodes every guard-rail this project has measured (primitives, `scala.Array` keeps its type argument, every other applied type erases to its raw head) |
| Pushing a placeholder value for an omitted defaulted parameter | Inventing a new "figure out the real default" mechanism per call site | For a FUNCTION/METHOD or (probably, pending ground truth) CONSTRUCTOR: push ANY same-shaped dummy and let kotlinc's own real `$default`/marker-overload compute the actual default internally (measured: `DefaultArgumentGroundTruthTest`'s "dropped-parameter dummy value must be ignored" test, `DefaultArgumentGroundTruthTest.kt:192-212`). For `copy()`: there is no kotlinc-compiled forwarder to hide behind — the omitted value genuinely must be read via `GETFIELD this.<name>`, which IS the correct "no hand-rolled logic" answer for that one case (see DEFARG-01 recommended design above) |

**Key insight:** every part of this phase that stays inside "synthesize one more sibling overload, forward to
something kotlinc/Kettle already compiled for real" needs zero new TASTY shapes and zero `Scala3TreePickler`
changes — the pickler's generic `defDef()` writer already treats an arbitrary reduced-arity `Scala3DefDef` as
an ordinary overload. The only place this phase is tempted to reach for a genuinely NEW TASTY shape (real
`HASDEFAULT`/`DEFAULTGETTER` default-getters, or a second `<init>` DEFDEF) is exactly where the phase's own
stated boundary would be violated — which is why DEFARG-01 has a clean in-boundary alternative and DEFARG-03
does not (yet — pending the ground-truth plan's finding on whether an auxiliary-constructor DEFDEF can reuse
the generic `defDef()` writer with no NEW writer code, only a new call site).

## Common Pitfalls

### Pitfall 1: Assuming the trailing-run runtime-backing body generalizes to non-trailing drops
**What goes wrong:** Reusing `DefaultForwarderRuntimeBacking.emitBody` unmodified for a DEFARG-02
single-non-trailing-drop overload silently produces a wrong-argument-order `INVOKESTATIC` call (supplied
params, then dropped dummies appended at the end, instead of interleaved at original position).
**Why it happens:** The function's own KDoc and the `RuntimeBackingSpec.DefaultForwarder.droppedParamDescriptors`
field KDoc both say "trailing" explicitly, but it is easy to skim past given how naturally the strategy
("push supplied, push dummies, mask, invoke") seems to generalize.
**How to avoid:** Any DEFARG-02 implementation plan task touching `DefaultForwarderRuntimeBacking`/
`RuntimeBackingSpec.DefaultForwarder` must explicitly design the per-position interleaving before writing
code, and a dedicated ground-truth or acceptance test should assert on the exact bytecode argument order for
the non-trailing-drop case (not just that the RESULT value is correct — a same-typed-parameter fixture like
`fun f(a: Int, b: Int = 1, c: Int)` with `a != c` at the call site would only catch this by luck; use
distinguishable values, e.g. non-commutative computation, or add an explicit ASM-level assertion).
**Warning signs:** A JVM `VerifyError` at the consumer's runtime, or a silently-wrong computed result where
positions were swapped without a type mismatch (e.g. two `Int` parameters).

### Pitfall 2: Treating DEFARG-03 as "just apply the DEFARG-02 pattern to constructors"
**What goes wrong:** CONTEXT.md's own framing ("Same overload-synthesis strategy as DEFARG-02, applied to
constructors") reads as a small, mechanical extension. In reality it hits a completely different part of the
pickler (`primaryConstructor()`, a dedicated non-generic writer, vs. `cls.methods`'s generic `defDef()`), and
a completely unmeasured JVM ABI (no ground-truth test has ever compiled a class with a defaulted
constructor parameter).
**Why it happens:** The mapper-level TRIGGER logic (detect a trailing/single-non-trailing defaulted
parameter run) genuinely is the same shape for a constructor's parameter list as for a function's — it's
tempting to assume the DOWNSTREAM (pickler + runtime backing) is equally reusable.
**How to avoid:** Scope DEFARG-03 as its OWN ground-truth investigation (real kotlinc `javap` dump of a
defaulted-constructor class, real scalac TASTY dump of a hand-written auxiliary constructor) before writing
any mapper code for it — exactly what CONTEXT.md's "ground truth plan" already mandates, but this phase's
scope decomposition should treat DEFARG-03 as higher-risk/higher-priority-to-measure-first than DEFARG-01/02.
**Warning signs:** A plan that touches only `kettle-mapper` for DEFARG-03 with no `Scala3TreePickler`/
`IrModuleExtractor` line items is very likely under-scoped given the two gaps above.

### Pitfall 3: Assuming `resolveOperatorAliasCollisions`'s dedup already satisfies the erasure-collision guard
**What goes wrong:** That existing function compares `(name, receiverParam?.type, params.map { it.type })` —
i.e. `Scala3TypeRef` STRUCTURAL equality, not JVM erasure equality. Two overloads with genuinely different
`Scala3TypeRef`s (e.g. involving a type parameter vs. its erasure-equivalent bound, or two distinct classes
that happen to erase identically after Kettle's own erasure rules) would NOT be caught by reusing this
function verbatim.
**Why it happens:** It is the closest-named, most obviously reusable precedent in the same file, for a
superficially similar "signature collision" problem.
**How to avoid:** Build (or reuse a NEW, erasure-aware variant of) a comparison based on computed JVM
descriptors, mirroring `JvmDescriptors.descriptorOf`/`methodDescriptor`, duplicated into `kettle-mapper` per
this project's own established "deliberate duplicate" convention (see `CaseClassRuntimeBacking`/
`EnumRuntimeBacking`'s own duplicated `pushInt`/`readHostShape`-style helpers for precedent language to
follow in code comments).

### Pitfall 4: Missing that `copy()`'s "current value" semantics rule out reusing `Scala3DefaultForward` as-is
**What goes wrong:** `Scala3DefaultForward`'s entire design assumes the omitted value comes from
`INVOKESTATIC ...$default` — i.e. from kotlinc's real compiled default-computation. `copy()` is entirely
Kettle-synthesized; there is no kotlinc `copy$default$N` to call. Trying to force `copy`'s omitted-parameter
handling through the existing `Scala3DefaultForward`/`DefaultForwarderRuntimeBacking` path (e.g. by inventing
a fake host method) is a dead end — see the file's own explicit KDoc disclaiming this
(`CaseClassRuntimeBacking.kt:27-30`).
**How to avoid:** Build the small, new `GETFIELD`-sourced forward marker described in the DEFARG-01 design
above, rather than trying to bend the existing `$default`-shaped mechanism to fit.

## Code Examples

### The trailing-run mapper trigger — the pattern DEFARG-02 extends
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1132-1150
var trailingDefaultRun = 0
for (param in fn.valueParameters.asReversed()) {
    if (!param.hasDefault) break
    trailingDefaultRun++
}
if (trailingDefaultRun > 0) {
    forwarders +=
        (1..trailingDefaultRun).map { dropCount ->
            val keepCount = params.size - dropCount
            val droppedParams = params.subList(keepCount, params.size).toList()
            val mask = (keepCount until params.size).sumOf { 1 shl it }
            primary.copy(
                params = params.subList(0, keepCount).toList(),
                defaultForward = Scala3DefaultForward(droppedParams = droppedParams, mask = mask),
            )
        }
}
```

### The runtime-backing body this synthesizes — the part DEFARG-02 must generalize for a non-trailing drop
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt:113-153
// Loads ALL of this new method's own supplied params (in ITS OWN descriptor order) ...
var slot = 1
for (argType in Type.getArgumentTypes(forwarder.descriptor)) {
    visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot)
    slot += argType.size
}
// ... THEN appends one dummy per dropped param, unconditionally at the end.
// Correct only when dropped params are a TRAILING suffix of the ORIGINAL parameter order.
forwarder.droppedParamDescriptors.forEach { pushDummy(it) }
visitLdcInsn(forwarder.mask)
visitInsn(Opcodes.ACONST_NULL)
visitMethodInsn(Opcodes.INVOKESTATIC, forwarder.hostInternalName, "${forwarder.name}\$default", forwarder.defaultMethodDescriptor, false)
```

### `copy()`'s current (default-argument-free) bytecode — the exact thing DEFARG-01 must extend
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt:507-509
method("copy", "(" + realAccessors.joinToString("") { it.descriptor } + ")$rootDesc") {
    constructAndReturn(root, ctorDescriptor, realAccessors.map { it.descriptor })
}
// constructAndReturn (CaseClassRuntimeBacking.kt:149-160) unconditionally loads every parameter from a
// local slot -- no GETFIELD path exists yet for an omitted, field-sourced argument.
```

### Real TASTY's own default-getter mechanism — confirmed real, confirmed unused by Kettle, confirmed out of
### bounds for this phase's stated boundary
```
// Source: dotty.tools.tasty.TastyFormat (scala3 compiler source, tasty-core_3 3.3.8/3.8.4 dependency)
// Grammar comment, TastyFormat.scala:223:
HASDEFAULT   -- Parameter with default arg; method with default parameters
             -- (default arguments are separate methods with DEFAULTGETTER names)
// Name-tag definition, TastyFormat.scala:414-415:
final val DEFAULTGETTER = 11  // The name `<meth-name>$default$<param-num>`
                              // of a default getter that returns a default argument.
```
`grep -rn "DEFAULTparameter\|HASDEFAULT\|DefaultParameter" kettle-tasty-emitter/src/main/kotlin/` returns
zero hits — confirming this mechanism is real, available in the TASTY format Kettle already depends on, but
genuinely unbuilt in this codebase.

## Open Questions

1. **Does an auxiliary-constructor `<init>` DEFDEF pickle correctly through the existing generic `defDef()`
   writer, or does it need constructor-specific pickler code (type-param placement, case-accessor ordering,
   the `STABLE` flag, etc.)?**
   - What we know: `primaryConstructor()` (`Scala3TreePickler.kt:298-323`) and `defDef()` (`:405` onward) are
     structurally different writers today; real Scala 3 auxiliary constructors are an ordinary, well-known
     language feature, so SOME measurable TASTY shape for them exists in principle.
   - What's unclear: whether that shape is close enough to `defDef()`'s existing output that appending an
     `Scala3DefDef(name = "<init>", returnType = selfType, ...)`-shaped entry to `cls.methods` "just works",
     or whether it needs a genuinely new writer (which either way is `Scala3TreePickler` work, just possibly
     small).
   - Recommendation: the ground-truth plan should hand-write a Scala 3 class with an auxiliary constructor,
     dump its TASTY (the same `CaseClassGroundTruthTest`/`Row27GroundTruthTest`-style javap+TASTY-byte
     measurement this project always does first), and directly compare node-for-node against what
     `defDef()` already emits for an ordinary method of the same shape.

2. **What is kotlinc's real JVM ABI for a class's own primary constructor with a default-valued parameter?**
   - What we know: no ground-truth test in this project has ever measured it (`DefaultArgumentGroundTruthTest`
     covers functions/methods only). General JVM/Kotlin knowledge suggests a `DefaultConstructorMarker`+mask
     second `<init>` overload, delegated to via `INVOKESPECIAL`, but this is unverified against this
     project's own pinned kotlinc.
   - What's unclear: exact descriptor shape, whether `DefaultConstructorMarker`'s FQN
     (`kotlin.jvm.internal.DefaultConstructorMarker`) and mask-bit convention exactly mirror the function
     case, and whether Kettle's own synthesized reduced-arity `<init>` overload can safely
     `INVOKESPECIAL`-delegate to it the same way `DefaultForwarderRuntimeBacking` `INVOKESTATIC`s a function's
     real `$default`.
   - Recommendation: extend `DefaultArgumentGroundTruthTest`-style measurement (or a new sibling test) to a
     `class Box(val w: Int, val h: Int = 5)` fixture, read back with ASM exactly as the existing test does for
     functions.

3. **Should DEFARG-03's secondary-constructor half be built in this phase at all, given it needs new
   extraction (not just mapper) work?**
   - What we know: zero secondary-constructor extraction exists anywhere in `IrModuleExtractor`/`KotlinDecls.kt`
     today.
   - What's unclear: whether the phase's "self-contained in mapper + `CaseClassSynthesis` + runtime backing"
     framing was written with this gap in mind (CONTEXT.md's own wording — "Secondary constructors get the
     same treatment as the primary" — reads as if it assumed secondary constructors were already
     representable).
   - Recommendation: raise this explicitly as a scope question once the ground-truth plan confirms the gap;
     a defensible outcome is "primary-constructor defaults ship this phase; secondary-constructor defaults
     get a located `UnsupportedConstruct` refusal with a documented rationale, secondary-constructor
     EXTRACTION deferred" — but that is a scope decision for the orchestrator/user, not something to decide
     silently inside an implementation plan.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter (JUnit 5), via Gradle's `useJUnitPlatform()` — every module under test (`kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`) already wires this |
| Config file | none — plain `tasks.test { useJUnitPlatform() }` per module `build.gradle.kts` |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgument*"` (module-scoped, filtered by class-name pattern; swap the module/pattern per task) |
| Full suite command | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` (both matrix legs, sequential — the project's own documented concurrent-Gradle-build hazard) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DEFARG-01 | `p.copy(x = 10)` real JVM execution, omitted field keeps current value, both legs | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.CopyPartialApplicationAcceptanceTest"` | ❌ Wave 0 |
| DEFARG-01 | Ground truth: what `copy` currently emits (TASTY + bytecode), before any change | measurement (ground-truth plan only, no requirement ID) | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.*CopyGroundTruth*"` or a `kettle-tasty-emitter` equivalent | ❌ Wave 0 |
| DEFARG-02 | Non-trailing single-param drop, positional-with-trailing-fill AND named, real JVM execution, both legs | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest"` (extend existing class — it already has the `middleDefault` fixture proving the CURRENT negative/unrepresented behavior at lines ~257-280, which must flip to a positive assertion) | ✅ existing file, extend |
| DEFARG-02 | Full-arity call still works unchanged (regression) | acceptance | same class, existing `middleDefault` full-arity assertion (lines ~257-264) | ✅ existing |
| DEFARG-02 | Erased-signature collision refused with a located diagnostic, module still compiles | unit/acceptance | new test in `kettle-mapper` (mapper-level refusal) asserting `UnsupportedConstruct.DEFAULT_ARGUMENT` (or the chosen category) fires, plus a plugin-level acceptance test asserting `out.kettleWarnings` contains it | ❌ Wave 0 |
| DEFARG-03 | Primary-constructor default omission, `new Foo(1)`, real JVM execution, both legs | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ConstructorDefaultAcceptanceTest"` | ❌ Wave 0 |
| DEFARG-03 | Secondary-constructor default omission (or a documented, located refusal if descoped per Open Question 3) | acceptance (rung-3) or refusal unit test | same class or a sibling, depending on the scope decision | ❌ Wave 0 |
| DEFARG-03 | Ground truth: kotlinc's real constructor-default JVM ABI; real scalac's aux-constructor TASTY shape | measurement (ground-truth plan only) | new sibling to `DefaultArgumentGroundTruthTest.kt`, plus a new `ConstructorDefaultGroundTruthTest`/`AuxConstructorGroundTruthTest`-style class | ❌ Wave 0 |
| (criterion #4) | Emitted DEFDEF/ctor param lists contain no `DefaultConstructorMarker`/int mask; `runtimeBacking.skipped.isEmpty()`; both showcases rebuild green, both legs | phase-gate (manual grep + full build) | `grep -r DefaultConstructorMarker` against emitted `.tasty` is not directly greppable (binary) — use a `TastyInspector`/name-table read-back assertion instead, mirroring existing golden-byte tests | N/A — phase-gate, not a unit test |

### Sampling Rate
- **Per task commit:** the quick, module-scoped test-class command for whatever file the task touched.
- **Per wave merge:** the relevant module's full `./gradlew :<module>:test`.
- **Phase gate:** full suite green on both legs before `/gsd:verify-work`, per this project's standing
  discipline (documented in every phase since 11 in `.planning/STATE.md`).

### Wave 0 Gaps
- [ ] A ground-truth test class measuring `copy`'s CURRENT emitted TASTY/bytecode shape (no change) —
      covers DEFARG-01's own ground-truth plan.
- [ ] A ground-truth test class extending `DefaultArgumentGroundTruthTest`'s pattern to a class with a
      defaulted PRIMARY-CONSTRUCTOR parameter (measures kotlinc's real constructor-default JVM ABI) —
      covers DEFARG-03's ground-truth plan, resolves Open Question 2.
- [ ] A ground-truth test measuring a hand-written Scala 3 auxiliary constructor's real TASTY shape —
      covers DEFARG-03's ground-truth plan, resolves Open Question 1.
- [ ] `CopyPartialApplicationAcceptanceTest` (or similarly named) — covers DEFARG-01's rung-3 evidence.
- [ ] `ConstructorDefaultAcceptanceTest` (or similarly named) — covers DEFARG-03's rung-3 evidence.
- [ ] Extend the existing `DefaultArgumentAcceptanceTest` with a non-trailing-single-drop positive case and
      an erasure-collision-refusal case — covers DEFARG-02.
- [ ] Framework install: none — JUnit Jupiter is already wired in every relevant module.

## Sources

### Primary (HIGH confidence — read directly from this project's own source, 2026-09-03)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt` — `copy` synthesis, no default machinery
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines 880-1160) — trailing-run trigger, `resolveOperatorAliasCollisions` precedent
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KValueParam.hasDefault`, `KClassDecl.primaryConstructorParams`, no secondary-constructor field
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — `UnsupportedConstruct.DEFAULT_ARGUMENT` (line 66), unused, reserved
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3DefaultForward`, `Scala3DefDef`, `Scala3Param` (no `hasDefault`), `Scala3ClassDef` (single `ctorParams`)
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (lines 220-343, 489-582) — `primaryConstructor`-only extraction, `toKValueParam` shared hasDefault population, `IrConstructor` exclusion
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (lines 100-410) — single `primaryConstructor()` call, generic `defDef()` writer
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt` — full-arity-only `copy` bytecode, explicit KDoc disclaiming `copy$default$N`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt` — trailing-run body-emission mechanism
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — `RuntimeBackingKind`, `DefaultForwarder` fields (trailing-only KDoc)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` — erasure computation, not reachable from `kettle-mapper`
- `kettle-mapper/build.gradle.kts` — confirms `kettle-mapper` depends on `kettle-model` only
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentGroundTruthTest.kt` — confirms function/method-only ABI coverage today
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt` — confirms current non-trailing-default negative-scope proof
- `/Users/bartlomiejkozak/IdeaProjects/scala3/scala3/tasty/src/dotty/tools/tasty/TastyFormat.scala` (local scala3 compiler checkout, matches the `tasty-core_3` 3.3.8/3.8.4 dependency this project already pins) — `HASDEFAULT` modifier, `DEFAULTGETTER` name tag, confirmed real and confirmed unused in Kettle's own pickler

### Secondary (MEDIUM confidence)
- None used beyond the primary sources above — no WebSearch/Context7 lookups were needed or used; this
  research is entirely internal-codebase archaeology plus the local scala3 compiler source as ground truth.

### Tertiary (LOW confidence — flagged explicitly, needs the ground-truth plan's own measurement)
- The hypothesis that kotlinc compiles a `DefaultConstructorMarker`+mask second `<init>` overload for a
  class's own defaulted primary constructor, and that Kettle's synthesized reduced-arity overload can
  `INVOKESPECIAL`-delegate to it the same way `DefaultForwarderRuntimeBacking` `INVOKESTATIC`s a function's
  `$default` — general JVM/Kotlin knowledge, NOT yet verified against this project's own pinned kotlinc 2.4.0.
  See Open Question 2.
- The hypothesis that an auxiliary-constructor DEFDEF can reuse the existing generic `defDef()` writer with
  little or no new pickler code — plausible from the TASTY grammar's general shape but not directly measured
  against a real scalac TASTY dump by this research. See Open Question 1.

## Metadata

**Confidence breakdown:**
- Existing mechanism (Phase 11 FIDELITY-01a) and its exact code shape: HIGH — read directly, line-cited.
- DEFARG-01/02's in-boundary tractability and the specific generalization needed: HIGH — derived directly
  from reading the exact runtime-backing code and its own KDocs, cross-checked against the real TASTY grammar.
- DEFARG-03's two blocking gaps (pickler singularity, missing secondary-constructor extraction): HIGH that
  the gaps exist (confirmed by direct code search with zero matching hits for any multi-constructor or
  `IrConstructor`-reading code path) — MEDIUM on the exact remediation shape, which depends on unmeasured
  kotlinc/scalac ABI (Open Questions 1-2).
- Constructor JVM ABI (`DefaultConstructorMarker`/mask specifics): LOW — general knowledge, explicitly
  flagged, not yet measured against this project's pinned toolchain.

**Research date:** 2026-09-03
**Valid until:** Effectively permanent for the STRUCTURAL findings (pickler singularity, extraction gap,
existing-mechanism shape) — these are load-bearing architecture facts, not fast-moving library docs.
The unmeasured ABI hypotheses (Open Questions 1-2) are "valid until the ground-truth plan runs," which
should be immediately (this phase's own first plan).
