# Phase 14 — Default Argument Values (Full): DEFARG Verdict

**Measured:** 2026-09-03 against the pinned `kotlin-compiler:2.4.0` and `scala3-compiler_3` (both matrix
legs, `3.8.4` and `3.3.8`), via
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt` (kotlinc
JVM ABI, reflective mask proof, extraction pins, consumer-gap pins) and
`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AuxConstructorGroundTruthTest.kt` (real-scalac
auxiliary-constructor TASTY shape vs. an ordinary method, native `copy` default-getter reference).

**This note carries NO requirement ID.** DEFARG-01/02/03 are ticked only by 14-05. This plan changed
ZERO production code.

ctor default abi: marker-mask

aux ctor route: methods-list

secondary ctor scope: refuse

14-04 greps for all three lines and branches on them. Nothing else in this file is load-bearing for
automation.

---

## Table A — `ctor default abi:`

| Condition | Measured |
|-----------|----------|
| `kettle/sample/Sized` declares a SECOND `<init>` whose last two parameters are `int` and `kotlin/jvm/internal/DefaultConstructorMarker` | **yes** — full sorted `<init>` set is `["(II)V", "(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V"]`; the synthetic overload is `(w:int, h:int, mask:int, marker:DefaultConstructorMarker)` |
| `kettle/sample/Sized` declares NO static method whose name begins `<init>$default` | **yes** — no `<init>$default` static (or instance) method exists; a JVM `<init>` cannot be `INVOKESTATIC`d |
| Reflectively invoking the marker+mask `<init>` with `w=3`, dummy `h=999`, mask `2`, marker `null` yields `area() == 15` | **yes** — the constructed object holds the REAL Kotlin default `h = 5`; the garbage dummy `999` is ignored because mask bit `1` is set |

**Rule:** all three rows `yes` → **`ctor default abi: marker-mask`**.

kotlinc compiles a class with a defaulted constructor parameter exactly the way it compiles a defaulted
function — a synthetic overload carrying a trailing `int` mask + `DefaultConstructorMarker` — EXCEPT the
overload is a second `<init>` reached by `INVOKESPECIAL` constructor chaining, never a static
`<init>$default`. This is the ABI 14-04's `CtorDefaultForwarderRuntimeBacking` delegates INTO.

## Table B — `aux ctor route:`

| Condition | Required for `methods-list` | Measured |
|-----------|------------------------------|----------|
| A native Scala auxiliary constructor is a second `<init>` DEFDEF inside the SAME `TEMPLATE` as ordinary methods (Task 2 test 1) | yes | **yes** — `class Aux` pickles TWO `<init>` DEFDEFs as direct `TEMPLATE` children, in the same member list as `widen`/`area` |
| `AUX_MATCHES_ORDINARY_DEFDEF` is `true` — the auxiliary `<init>` DEFDEF signature matches an ordinary method's modulo name and return type (Task 2 test 4) | yes | **yes** — signature (param-clause encoding + trailing flags, body excluded) is byte-identical: aux `[DEFDEF, PARAM, IDENTtpt, SHAREDtype, SHAREDtype]` vs `widen` `[DEFDEF, PARAM, IDENTtpt, SHAREDtype, IDENTtpt, SHAREDtype]` — identical once the return-type node is set aside |
| The delta, if any, is expressible purely by the fields `Scala3DefDef` ALREADY carries (`name`, `returnType`, `params`, `hasParamClause`) — no new modifier byte, no new name-table tag | yes | **yes** — the deltas are exactly: (1) name `<init>` vs `widen` → `Scala3DefDef.name`; (2) return-type node → `Scala3DefDef.returnType`; (3) method BODY (`this(w, 5)` self-call vs `new Aux(w, h)`) → IRRELEVANT, Kettle pickles no bodies (the existing trailing-default function overloads are already body-less through the same `defDef()` writer). The auxiliary `<init>` carries NO `STABLE` flag (the PRIMARY constructor does) and NO other trailing modifier — nothing needs a new pickler flag. |

**Rule:** ALL rows `yes` → **`aux ctor route: methods-list`**.

14-04 appends a `Scala3DefDef(name = "<init>", returnType = Unit, params = <reduced>)` to
`Scala3ClassDef.methods` and `Scala3TreePickler.kt` stays **BYTE-IDENTICAL** — the generic `defDef()`
writer already pickles an arbitrary reduced-arity `Scala3DefDef` as an ordinary overload, and a
name-`<init>` entry needs nothing it does not already do. 14-04 must still prove the single-constructor
path stays byte-identical via `Scala3TreePickler`'s golden-byte tests and `TastyQueryReadBackTest`, but
no pickler code change is authorized or needed. This keeps Phase 14 inside its stated boundary
(`.planning/ROADMAP.md` § Phase 14: "does not touch `Scala3TreePickler` or `Scala3TypeMapping`").

## Table C — `secondary ctor scope:`

| Condition | Measured |
|-----------|----------|
| `KClassDecl` has a `secondaryConstructors` field today | **no** — `KClassDecl` has no such field at all; a secondary constructor is a STRUCTURAL absence, not a filtered-out member (Task 1 test 8) |
| `IrModuleExtractor` reads any `IrConstructor` other than `irClass.primaryConstructor` today | **no** — `IrConstructor` is a distinct IR type from `IrSimpleFunction` and is excluded by construction from every `filterIsInstance<IrSimpleFunction>()` walk (`IrModuleExtractor.kt` class KDoc); `extractClass` reads only `irClass.primaryConstructor` |
| `aux ctor route:` (Table B) is `methods-list` | **yes** |

**Rule:** `secondary ctor scope: implement` **iff** Table B resolved to `methods-list` AND the new
extractor/model work is confined to (a) one new `KClassDecl` field, (b) one new `IrModuleExtractor` read
of `irClass.declarations.filterIsInstance<IrConstructor>()`, and (c) reuse of the SAME
mapper/runtime-backing machinery the primary-constructor case uses, with no new pickler code. Otherwise
`refuse`.

**Measured outcome: NOT confined → `secondary ctor scope: refuse`.**

A Kotlin secondary constructor is ENTIRELY invisible to Kettle today — not merely its defaults. To make
`new Labeled("x")` (omitting a defaulted *secondary*-constructor parameter) resolve, Kettle would first
have to **represent and emit the secondary constructor at all** (a full-arity `<init>` overload, its own
runtime backing that chains to kotlinc's real secondary `<init>`), and only then add the reduced-arity
overload. That is model + extractor + mapper + runtime-backing work well beyond one field + one
`filterIsInstance` read — `Scala3ClassDef.ctorParams` is singular, and multi-`<init>` representation
through `methods` is new mapper wiring with no precedent. It exceeds the confinement the rule requires.

### The accepted outcome (explicit)

- **The PRIMARY-constructor default-omission case ships fully and is NOT optional.** `new Foo(1)` where
  `Foo`'s primary constructor carries the defaults (`class Sized(val w: Int, val h: Int = 5)`,
  `data class Point(val x: Int, val y: Int = 2)`, non-trailing `class Middle(val a: Int, val b: Int = 1, val c: Int)`)
  is delivered by 14-04 via the `aux ctor route: methods-list` mechanism above.
- **The SECONDARY-constructor case gets a located `UnsupportedConstruct.DEFAULT_ARGUMENT` diagnostic**
  naming the declaration and its source line — closing the silent drop rather than leaving it
  undiagnosed. Module still compiles ("skip with warning, never abort").
- Because a Kotlin secondary constructor is invisible to the whole pipeline today (Task 1 test 8),
  **14-04 must add the minimum extractor read needed to DIAGNOSE one even though it does not represent
  it**: in `IrModuleExtractor.extractClass`, inspect
  `irClass.declarations.filterIsInstance<IrConstructor>().filter { it != irClass.primaryConstructor }`;
  if any such constructor has a parameter with `defaultValue != null`, thread a refusal reason through
  to `KClassDecl`/the mapper (the Phase 12 `typealias` extractor-can't-refuse /
  mapper-refuses-with-propagated-reason precedent — the extractor has no diagnostic-registry access) and
  emit a located `DEFAULT_ARGUMENT` diagnostic from the mapper.

### Justification against DEFARG-03's own requirement text and precedent

`.planning/REQUIREMENTS.md` DEFARG-03 reads: "A Kotlin constructor / secondary constructor with default
parameters is callable from Scala omitting the defaulted parameters (`new Foo(1)`)." The text covers
whichever constructor kind carries the defaults in a given case; it does not, on its face, mandate that
BOTH kinds ship fully implemented. This is the exact precedent **INNER-01** set in Phase 13, where the
requirement's own text allowed either a working implementation or a safe, located refusal
(`13-INNER-VERDICT.md` § "Still refused either way"; `13-03` shipped INNER-01 with the generic-outer
sub-case refused). "Skip with warning, never abort" is a standing project-wide discipline
(`.planning/STATE.md` § "Established Project-Wide Disciplines").

---

## kotlinc constructor-default ABI (measured, `ConstructorDefaultGroundTruthTest`)

`DefaultConstructorMarker` FQN: **`kotlin.jvm.internal.DefaultConstructorMarker`**
(internal name `kotlin/jvm/internal/DefaultConstructorMarker`).

| Class | Fixture | Full sorted `<init>` descriptor set (verbatim) |
|-------|---------|------------------------------------------------|
| `kettle/sample/Sized` | `class Sized(val w: Int, val h: Int = 5)` | `(II)V`, `(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V` |
| `kettle/sample/Labeled` | `class Labeled(val tag, val count)` + `constructor(tag, count = 7, extra)` | `(Ljava/lang/String;I)V`, `(Ljava/lang/String;IZ)V`, `(Ljava/lang/String;IZILkotlin/jvm/internal/DefaultConstructorMarker;)V` |
| `kettle/sample/Point` | `data class Point(val x: Int, val y: Int = 2)` | `(II)V`, `(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V` |
| `kettle/sample/Middle` | `class Middle(val a: Int, val b: Int = 1, val c: Int)` | `(III)V`, `(IIIILkotlin/jvm/internal/DefaultConstructorMarker;)V` |

- **No static `<init>$default`** exists on any of them — a JVM `<init>` is never `INVOKESTATIC`-able.
  This is why a constructor's runtime backing is structurally different from
  `DefaultForwarderRuntimeBacking`'s `INVOKESTATIC ...$default` shape: 14-04 uses `INVOKESPECIAL`
  constructor chaining into the real marker+mask `<init>` instead.
- **`Labeled`** — only the SECONDARY constructor (which carries the default) gets a marker+mask overload;
  the default-free primary does not.
- **Mask-bit convention** (identical to a function's): the bit for a defaulted constructor parameter at
  0-based value-parameter index `i` is `1 shl i`. Measured: `h` in `Sized` is index `1` → mask `2`;
  `b` in `Middle` (NON-trailing) is index `1` → mask `2`.
- **Reflective execution proof**: constructing `kettle.sample.Sized` via its marker+mask `<init>`
  reflectively with `(w=3, h=999 /*garbage*/, mask=2, marker=null)` produces an object whose
  `area()` returns **`15`** (`3 * REAL-default 5`), NOT `3 * 999`. The dummy for a mask-bit-set parameter
  is ignored — exactly as `DefaultArgumentGroundTruthTest` proves for functions.
- **`kettle/sample/Point`** additionally has a static
  `copy$default (Lkettle/sample/Point;IIILjava/lang/Object;)Lkettle/sample/Point;` — informational only:
  Kettle NEVER forwards `copy` to kotlinc's own `copy` (see DEFARG-01 below), so this is not a target.

## Extraction reality today (measured, `ConstructorDefaultGroundTruthTest`)

- `kettle.sample.Sized.primaryConstructorParams` measured `name to hasDefault` pairs:
  **`[("w", false), ("h", true)]`** — the EXTRACTION-level default signal already exists for a primary
  constructor parameter and needs NO new extractor work (`IrValueParameter.toKValueParam()` reads
  `defaultValue != null` unconditionally for constructor and function parameters alike).
- `kettle.sample.Labeled.primaryConstructorParams` measured names: **`["tag", "count"]`** — the PRIMARY
  constructor only. `Labeled.functions` contains no `<init>` / `constructor` entry. `KClassDecl` has no
  `secondaryConstructors` field: the secondary constructor is a structural absence.

## Consumer-visible gaps today (measured, `ConstructorDefaultGroundTruthTest`)

Against today's Kettle-emitted TASTY, under `scalac -Werror`:

- **`new kettle.sample.Sized(3)`** (omitting the defaulted `h`) → **fails to compile**:
  `[E171] ... missing argument for parameter h of constructor Sized in class Sized: (w: Int, h: Int): kettle.sample.Sized`.
  The full-arity `new kettle.sample.Sized(3, 4)` compiles and executes: `area() == 12`. The gap is the
  OMISSION, not the construct. **This assertion is EXPECTED to be deliberately INVERTED by 14-04** — a
  red test there is the feature landing, not a regression.
- **`kettle.sample.Point(1, 2).copy(x = 10)`** (partial copy) → **fails to compile**:
  `[E171] ... missing argument for parameter y of method copy in class Point: (x: Int, y: Int): kettle.sample.Point`.
  The full-arity `Point(1, 2).copy(10, 2)` compiles and executes: `x + y == 12`. **This assertion is
  EXPECTED to be deliberately INVERTED by 14-03.**

## Native Scala reference — comparison only (measured, `AuxConstructorGroundTruthTest`, both legs)

- `AUX_CONSTRUCTOR_DEFDEF_TAGS` = `[DEFDEF, PARAM, IDENTtpt, SHAREDtype, SHAREDtype]`
  (`[130, 134, 111, 61, 61]`) — signature only, body excluded.
- `ORDINARY_METHOD_DEFDEF_TAGS` = `[DEFDEF, PARAM, IDENTtpt, SHAREDtype, IDENTtpt, SHAREDtype]`
  (`[130, 134, 111, 61, 111, 61]`) — signature only.
- `AUX_MATCHES_ORDINARY_DEFDEF` = **`true`** (identical modulo name and return-type node). The auxiliary
  `<init>` carries NO `STABLE` flag; the PRIMARY constructor's `<init>` does.
- Native `case class` `copy` default mechanism: the `copy` (and `apply`, and primary `<init>`) PARAM node
  for a defaulted parameter carries the bare **`HASDEFAULT`** modifier byte (tag `31`). **There is NO
  `copy$default$2` getter method** — nor any `$default$`-suffixed name — anywhere in `Defaulted`'s TASTY
  tree or its name table on this pinned scala3. `14-RESEARCH.md` cited the `DEFAULTGETTER` name kind
  `<meth>$default$<n>`; the observable mechanism here is the flag alone. `Scala3TreePickler` has never
  emitted `HASDEFAULT` (`grep -rn HASDEFAULT kettle-tasty-emitter/src/main` = zero hits).
- The native call shapes EXECUTE: `new Aux(3).area` (auxiliary ctor: `3 * default 5 = 15`) +
  `Defaulted(1).copy(x = 10).x` (`10`) = **`25`** on a real JVM.

**Kettle is NOT matching the `HASDEFAULT` / default-getter shape.** DEFARG-01 and DEFARG-03 both
synthesize REAL, separate, reduced-arity Scala overloads forwarding to something already compiled for
real (kotlinc's `copy$default` field values via `GETFIELD` for DEFARG-01; kotlinc's marker+mask `<init>`
via `INVOKESPECIAL` for DEFARG-03).

---

## Consequences for 14-02 / 14-03 / 14-04 / 14-05

### The three locked implementation design decisions (recorded here so they sit in one place)

1. **DEFARG-02** generalizes `DefaultForwarderRuntimeBacking.emitBody` to interleave dropped-parameter
   dummies at their ORIGINAL positions, driven by `mask` +
   `Type.getArgumentTypes(defaultMethodDescriptor)` — NOT by appending them at the end (which is correct
   only for a trailing drop). The trailing-run path must stay byte-identical.
2. **DEFARG-01** reuses the sibling-overload STRATEGY with a NEW `GETFIELD this.<field>`-sourced forward
   marker — it does NOT reproduce Scala's own `copy$default$N` / `HASDEFAULT` + `DEFAULTGETTER` TASTY
   mechanism, which would require touching `Scala3TreePickler`.
3. **DEFARG-03** follows `aux ctor route: methods-list` and `secondary ctor scope: refuse` above without
   re-measuring.

### Per-plan

- **14-02 (DEFARG-02)** — `kettle-tasty-emitter`: `DefaultForwarderRuntimeBacking.kt` (mask-driven
  per-position dummy interleaving), `RuntimeBackingSpec.kt` (`DefaultForwarder` carries per-original-
  position ordering, not a flat trailing count). `kettle-mapper`: `KotlinToScala3Mapper.kt`
  (single-non-trailing-drop overload trigger alongside the existing trailing run), a deliberately
  duplicated `JvmErasure` helper (the mapper cannot depend on `kettle-tasty-emitter`), and the mandatory
  erased-signature collision guard refusing the specific overload with a located
  `UnsupportedConstruct.DEFAULT_ARGUMENT` diagnostic. `Scala3TreePickler.kt` untouched.
- **14-03 (DEFARG-01)** — `kettle-model`: a small `Scala3CopyOverload`-style marker on `Scala3DefDef`
  (or a sibling field) recording which `copy` parameters are field-sourced. `kettle-mapper`:
  `CaseClassSynthesis.kt` synthesizes one reduced-arity `copy` overload per omittable
  trailing/single-non-trailing parameter (`copyOverloads`). `kettle-tasty-emitter`:
  `CaseClassRuntimeBacking.kt` generalizes `constructAndReturn` to source one or more arguments from
  `GETFIELD this.<field>` instead of a local slot. `Scala3TreePickler.kt` **byte-identical**.
- **14-04 (DEFARG-03)** — `kettle-mapper`: `KotlinToScala3Mapper.mapFunction`/`mapTopLevelClass`
  synthesizes reduced-arity `Scala3DefDef(name = "<init>", returnType = Unit, params = <reduced>)`
  entries appended to `Scala3ClassDef.methods` (one per droppable trailing/single-non-trailing primary-
  constructor default). `kettle-tasty-emitter`: a new `CtorDefaultForwarderRuntimeBacking` emits real
  `<init>` bytecode — `ALOAD 0`, load supplied args, push dummies for dropped params, push the `int`
  mask, `ACONST_NULL` marker, `INVOKESPECIAL <root>.<init>(...,int,DefaultConstructorMarker)V`, `RETURN`.
  Extractor: the minimal `filterIsInstance<IrConstructor>()` read for the secondary-constructor refusal
  DIAGNOSIS only (see Table C). `Scala3TreePickler.kt` **byte-identical** — 14-04 proves this via the
  pickler golden-byte tests + `TastyQueryReadBackTest`.
- **14-05 (closing)** — mandatory regression guard (`DefaultArgumentGroundTruthTest` unedited;
  `ConstructorDefaultGroundTruthTest` / `AuxConstructorGroundTruthTest` unedited except the two
  deliberately-inverted consumer-gap assertions in the former; `CaseClassGroundTruthTest` +
  pickler golden bytes unmoved); full gate on the fast leg + both showcases on the 3.8.4 consumer leg
  (per the `.planning/STATE.md` v1.1 phases 14-17 fast-leg-only note); a `TastyInspector` / name-table
  read-back assertion proving no `DefaultConstructorMarker` / `int` mask shape leaked into emitted TASTY;
  then tick DEFARG-01/02/03 (provisional "Validated (fast leg)") and update `FEATURE-PARITY.md`.

## Still refused either way

- Abstract / interface-member defaults.
- Arbitrary-subset omission via true Scala default-getters (needs the expression translator Phase 7
  deliberately avoided).
- **Secondary-constructor default omission** — located `UnsupportedConstruct.DEFAULT_ARGUMENT` refusal
  (Table C), module still compiles.
