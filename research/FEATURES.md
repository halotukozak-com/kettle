# Feature Research

**Domain:** Kotlin → Scala 3 TASTY compiler-plugin fidelity (Kettle v1.1 "Extended Kotlin Fidelity")
**Researched:** 2026-08-29
**Confidence:** HIGH for constructs measured in-repo (default-arg ABI, value-class refusal, row-27 root cause,
delegation IR shape, type-param bound mapper); MEDIUM for the JVM-ABI edges not yet measured against pinned
kotlinc 2.4.0 (interface-`$default` under `-jvm-default=all`, value-class mangling-hash reproduction,
inner-class `this$0` ctor shape); these are flagged per-feature and are the natural first measurement tasks.

> **Scope.** This file covers ONLY the seven NEW v1.1 work items. The 2026-08-29 post-v1.0 gap-closure set
> (FIDELITY-02..06, FUTURE-07/10/11, mutable `var`, named args, trailing-default run) is already shipped and
> is being *formalized* as v1.1 requirements, not re-researched. Every "done" statement below is a concrete
> Scala-3-caller snippet that must **compile AND run** (rung-3 evidence, both CI matrix legs: Scala 3.3.8 LTS
> and 3.8.4), matching this project's standing discipline.

---

## Observable-success bar (how every v1.1 feature is judged)

Pattern, from the existing `*AcceptanceTest` suite (`DefaultArgumentAcceptanceTest`,
`GenericConstructorInferenceAcceptanceTest`, `ValueClassAcceptanceTest`, `MutablePropertyAcceptanceTest`, …):

1. real kotlinc 2.4.0 compiles a Kotlin fixture, with the real Kettle plugin attached (`KettleEmittedClasspath.from`)
2. assert `out.kettleWarnings.isEmpty()` **and** `out.attribution.runtimeBacking.skipped.isEmpty()` (a
   real signal channel a whole class of bugs hid behind pre-2026-08-29)
3. real scalac (both legs) compiles a Scala 3 consumer against the emitted `.tasty` + `.class`, `-Werror`
4. `ScalaOracle.invokeObjectMethod(...)` runs the consumer on a real JVM and the returned value is asserted
5. for a *refusal*, instead assert the located, categorised `FUTURE-xx`/`FIDELITY-xx` warning fires AND the
   symbol is genuinely absent from TASTY (consumer fails to resolve it) — never silently present-and-broken

A "GroundTruthTest" (changes no production code) freezes the real kotlinc ABI first; the acceptance test
then depends on those frozen constants. Expect a `*GroundTruthTest` for value-class mangling, inner-class
ctor shape, constructor-`$default`, and the `copy$default` / interface-`$default` ABIs.

---

## Feature Landscape

### Table Stakes (a "native fidelity" bridge is expected to have these)

| Feature | Why expected | Complexity | Notes |
|---------|--------------|------------|-------|
| **Interface delegation** (`class Store : Repo by backing`) | Common Kotlin composition idiom; a Scala caller expects `Store` to *be* a `Repo` with the full method surface | **LOW** | Very likely **zero production code** — kotlinc emits the forwarders as ordinary `DELEGATED_MEMBER` methods that already pass `isEligibleMember()` and get body-less DEFDEFs + real-bytecode dispatch. Needs an acceptance test + a `jvmOwnerInternalName` check. |
| **`inner class` — safe refusal** | Silent runtime trap today (mapped as a static nested class; real ctor needs an outer `this`) — same failure family as pre-fix value classes / reified | **LOW** | One `IrClass.isInner` boolean threaded into `KClassDecl` + one `refuse(...)` in the mapper. Correctness fix, not a feature. Should land first. |
| **`copy()` with partial args** on a data class (`x.copy(field = y)`) | *The* idiomatic case-class operation; `feature-showcase` already had to write the un-idiomatic `p1.copy(x = 10, y = p1.y)` | **MEDIUM** | Default values are trivially `this.<field>` — no expression reconstruction. Needs Scala default-getter accessors (`copy$default$N`) + `HASDEFAULT` param flag + runtime backing that returns `this.componentN()`. |
| **Non-trailing default arg, single-param drop** (`f(a, b = 1, c)` callable as `f(a, x)` / `f(a, c = x)`) | Named/default args already "work"; the trailing-only restriction is an obvious hole a caller hits immediately | **MEDIUM** | `$default`-method ABI + `Scala3DefaultForward` + mask machinery already exist for the trailing run. Generalise the mapper loop (`KotlinToScala3Mapper` ~line 1038) to emit one reduced overload per individually-droppable defaulted param, with a signature-collision guard. |
| **`typealias` (monomorphic)** → `type Name = Other` | A named public type in a Kotlin API should be nameable from Scala | **LOW–MEDIUM** | kotlinc already *expands* every use site in IR, so calls work without it — this is additive sugar. Un-drop `IrTypeAlias` in the extractor + reuse the existing `Scala3TypeAlias` pickler path (built for `MirroredMonoType`). |
| **Multiple upper bounds** (`where T : A, T : B`) → `T <: A & B` | Bounded generics are everywhere in real Kotlin libs (and Arrow); Kettle currently *refuses* them (`MULTIPLE_UPPER_BOUNDS`) | **MEDIUM** | Model: `Scala3TypeParam.upperBound` → intersection (list / `AndType`). Pickler: new `ANDtpt`/`AndType` node. Mapper: delete the refusal at `mapTypeParam`. |
| **Value class / unsigned primitive — table-stakes pass-through** | `UInt`/`ULong`/… and one-field wrappers appear in real APIs (Arrow `NonEmptyList`: 111 refused decls today); a bridge that refuses all of them feels broken | **MEDIUM** | Erase the value class to its underlying type everywhere (`Wrapper` → `Int`), forward to the **real mangled method name read from the compiled `.class`** (don't reproduce kotlinc's hash). Covers: fn taking one VC param, fn returning a VC, `UInt` params/returns. |

### Differentiators (raise the fidelity bar past "good enough")

| Feature | Value proposition | Complexity | Notes |
|---------|------------------|------------|-------|
| **Generic-constructor type inference** (row 27): `Box(Circle(1.0))` / `new Box(Circle(1.0))` infer `T = Circle` | The single documented gap that forces un-idiomatic `new Box[Circle](...)` throughout `feature-showcase`; "Creator Applications" (SIP 46) is a headline Scala 3 ergonomic | **HIGH** | Architectural: the pickler must share ONE symbol between a class's `TYPEPARAM` (written in the TEMPLATE) and its primary-constructor DEFDEF's matching one, via a `SHAREDtype`/`TYPEREFdirect` back-reference across a TEMPLATE→DEFDEF scope boundary — a deliberate departure from the pickler's "Invariant 1" (never do address bookkeeping). 08-06 built a *narrower* precedent (method-type-param self-reference within one DEFDEF). |
| **Full value-class support** | Genuine name-mangling / box-unbox / `constructor-impl` awareness — makes VC-heavy APIs first-class, not just "callable if you squint" | **HIGH** | Beyond pass-through: nested VCs, a VC implementing an interface (boxed form appears at interface-typed sites → box/unbox insertion), a VC in a generic position (`List<Wrapper>` always boxed), VC `equals`/`hashCode`. Construction lowering (`Wrapper(5)` → `constructor-impl`). |
| **`typealias` (generic)** → `type Name[T] = Other[T, String]` | Parameterised aliases are the common case (`typealias StringMap<V> = Map<String, V>`) | **MEDIUM** | Needs `Scala3TypeAlias.typeParams` + a type-lambda RHS in TASTY (`LAMBDAtpt` / `HKTypeLambda`) — real pickler work the monomorphic case doesn't touch. Alias-to-function-type is free once function types map (already do). Nested aliases: emit fully-expanded (IR already expands). |
| **f-bounded type params on classes** (`class Sorter<T : Comparable<T>>`) | Self-referential bounds are standard for comparable/builder-style APIs | **MEDIUM** | 08-06's `TYPEREFdirect` + `Picked`/label/patch machinery already handles a *method* type-param self-reference; extend to `classLevelTypeParam`. Overlaps the row-27 "address sharing" family. |
| **Full path-dependent `inner class`** — `val i = outer.Inner(...)`, captured outer ref usable | Kotlin inner classes model "a thing that belongs to an instance"; a real translation preserves that | **HIGH** | Requires the class-body-nested `Scala3ClassDef` + `SELECTtpt` type-projection shape that **08-07 explicitly deferred** ("never written and only partially measured"). New runtime backing: `new Outer$Inner(outer, args)` with the outer ref as leading ctor arg. |
| **Constructor default args** (`class Foo(val a: Int, val b: Int = 1)` → `new Foo(1)`) | Symmetry with function defaults; common in config-object-style Kotlin | **MEDIUM–HIGH** | `<init>$default` / `DefaultConstructorMarker` ABI. No existing "extra constructor overload" pickler path (constructors go through `ClassPickler`/`primaryConstructor`). Interacts with case-class synthesis for data classes. |
| **Abstract / interface members with defaults** (`interface I { fun f(x: Int = 1) }`) | Completes FIDELITY-01 | **HIGH**, lower value | Kotlin 2.2+ (2.4.0 pinned) compiles interface bodies to real JVM default methods, but the *default-arg* `f$default` is still a separate synthetic static. No single impl to forward from; Kettle would emit a genuine default method on the trait calling `f$default`. Candidate to **partial / defer**. |

### Anti-Features (tempting, wrong for this milestone)

| Feature | Why requested | Why problematic | Better approach |
|---------|---------------|-----------------|-----------------|
| Reproduce kotlinc's value-class mangling hash in Kettle | "Then we don't need the class file" | Undocumented, versioned (changed in 1.4.30, has a compat flag), a moving target across kotlinc releases | Read the real method name from the compiled `.class` in the runtime-backing pass (`ClassFileFacts` already gives Kettle this access) |
| Emit true Scala-level default parameter *expressions* for arbitrary functions | Full `f(a, c = x)` for any subset | Needs the default *value expression* as standalone Scala — kotlinc never exposes it as a callable; would require an expression→TASTY translator Phase 7 deliberately avoided | Named-arg-friendly reduced-arity overloads for the individually-droppable params; skip-with-warning on erased-signature collision |
| Nest `Scala3ClassDef` inside `Scala3ClassDef` for every nested class | "Cleaner than the companion-object-member model" | 08-07 measured this needs an unmeasured `SELECTtpt` projection shape; would destabilise the working static-nested model | Keep static-nested-as-companion-member; add class-body nesting ONLY for `inner` (where it's semantically required) if full support is in scope |
| `typealias` transparent in *signatures* (caller must see the alias, not its expansion) | "Looks like the Kotlin docs" | kotlinc already expands aliases in IR; forcing un-expansion means reconstructing alias applications from erased types | Emit the alias as an additive top-level `type` for *naming*; signatures stay expanded (semantically identical) |
| Full `contains`/`compareTo`/`rangeTo`/compound-assign operator mapping while here | "Finish operators" | Already ruled out in FIDELITY-02 — different Scala mechanisms (`Ordered`, `Range`, `var`-rebind), not renames | Out of scope, unchanged |

---

## Per-feature dossier

### 1. Full default argument values (FIDELITY-01)

**Already shipped:** a strict *trailing* run of defaulted params (`fun f(a, b = 1, c = 2)`) → one real
reduced-arity Scala overload per dropped suffix length, each forwarding via `INVOKESTATIC` to kotlinc's
`<name>$default(<receiver?>, <all value-param types>, int mask, Object marker)`. Mask bit for value-param
index `i` is `1 shl i`. `$default` is always `ACC_STATIC` even for instance methods (receiver = explicit
leading param). Frozen by `DefaultArgumentGroundTruthTest`.

**Remaining case (a) — non-trailing defaults `fun f(a: Int, b: Int = 1, c: Int): Int`**
- *kotlinc emits:* real `f(int,int,int)` **plus** `f$default(int,int,int,int,Object)`. The `$default`
  method exists whenever *any* param has a default and can fill *any* subset via the mask — the ABI is
  already fully general; only Kettle's mapper restricts to a trailing run.
- *Today:* `b` is silently extracted as an ordinary required param (`middleDefault(1, 3)` does not compile;
  `DefaultArgumentAcceptanceTest` pins this).
- *Scala 3 target:* an extra overload `def f(a: Int, c: Int)` whose runtime backing calls
  `f$default(a, <dummy>, c, mask = 1 shl 1, null)`.
- *Done looks like:*
  ```scala
  middleDefault(1, 3)          // == 1 + 1 + 3 == 5   (positional, b dropped)
  middleDefault(1, c = 3)      // == 5                 (named, against the 2-arg overload)
  middleDefault(1, 2, 3)       // == 6                 (full arity, unchanged — regression)
  ```
- *Collision hazard:* `f(a, b = 1, c = 2, d)` — dropping `{b}` gives `f(a,c,d)`, dropping `{c}` gives
  `f(a,b,d)`, **same erased signature `(int,int,int)`**. Native Scala avoids this with positional
  default-getters; Kettle by overload cannot. Rule: emit each single-param drop + the trailing run;
  on an erased-signature collision, keep the first and `MEMBER_NAME_COLLISION`-skip the rest (never abort).
- *Complexity:* **MEDIUM.** Mapper-loop generalisation + collision guard; the pickler/runtime-backing side
  is unchanged (`Scala3DefaultForward` already carries `droppedParams` + `mask`).

**Remaining case (b) — constructor params + `copy()`**
- *Constructor:* `class Foo(val a: Int, val b: Int = 1)` → kotlinc emits `<init>(int,int)` **plus**
  `<init>(int, int, int, kotlin.jvm.internal.DefaultConstructorMarker)`.
  - *Scala 3 target:* an auxiliary constructor `def this(a: Int)` (body-less DEFDEF `<init>`), runtime
    backing → `new Foo(a, 0, mask, null)`. No existing pickler path for a second constructor.
  - *Done:* `new Foo(1)` compiles and runs; `Foo(1)` (Creator App) also — **but only once row 27 is fixed
    if `Foo` is generic**. For non-generic `Foo`, `Foo(1)` already works today.
  - *Complexity:* **MEDIUM–HIGH** (new constructor-overload pickling; case-class interaction).
- *`copy()`:* `CaseClassSynthesis.classMembers` currently emits `copy` with **all params required**. Native
  Scala's `copy` defaults every param to `this.<field>`.
  - *kotlinc emits:* `copy(...)` + `copy$default(Foo, ...args, int, Object)` static — but the Scala shape is
    per-param default-getters, not a mask call.
  - *Scala 3 target:* mark each `copy` param `HASDEFAULT`; emit `copy$default$N(): T` accessors; runtime
    backing for `copy$default$N` = `return this.componentN()` (or the field getter) — **trivial, no
    expression reconstruction**. Scala then desugars `x.copy(x = 10)` → `x.copy(10, x.copy$default$2())`.
  - *Done:*
    ```scala
    val p1 = Point(3, 4)
    p1.copy(x = 10)        // Point(10, 4)   <-- fails today
    p1.copy(y = 99)        // Point(3, 99)
    p1.copy()             // Point(3, 4)
    ```
  - *Complexity:* **MEDIUM.** Highest value-to-cost ratio in FIDELITY-01. **Independent of case (a)** —
    different code path (`CaseClassSynthesis`), and default values are always `this.field`.

**Remaining case (c) — abstract / interface members with defaults**
- `interface I { fun f(x: Int = 1): Int }`. Kotlin 2.4.0 (`-jvm-default=all` is the 2.2+ default) compiles
  `f` as an abstract JVM interface method; the default arg lives in a synthetic static `I.f$default` (or
  `I$DefaultImpls.f$default` under `disable`). There is **no single implementation** to forward from.
- *Scala 3 target:* a real default method on the emitted trait: `def f(): Int` with a genuine body
  `f$default(this, 0, 1, null)` — Kettle emits body-less DEFDEFs everywhere else, so this needs the
  runtime-backing pass to synthesise an actual default method on the trait's interface.
- *Done:* `val i: I = <kotlin impl>; i.f()  // == impl.f(1)` for *any* concrete impl.
- *Complexity:* **HIGH**, lowest value of the three. **Recommend: partial (document as unrepresented, or
  refuse with a located warning) unless cheap after (a).**

**Zero-production-code flag:** NO for all three, but (a) and the (b)-`copy()` half are small, well-scoped
extensions of existing machinery. (c) is real new work.

---

### 2. Full `@JvmInline value class` + unsigned primitives (FUTURE-05 / FUTURE-06)

**Already shipped:** *safe refusal.* `KTypeRef.isValueClass` (from `IrType.classOrNull.owner.isValue`) →
`Scala3TypeMapping.unrepresentableReason` refuses every declaration referencing a VC type, located
`FUTURE-05` warning. The VC's own declaration was already dropped at extraction
(`IrModuleExtractor.extractClass`'s `irClass.isValue` early-return). `UInt`/`ULong`/`UByte`/`UShort` are
themselves `@JvmInline value class`es → covered by the same refusal, zero extra code.

**JVM compilation (measured facts already in `ValueClassAcceptanceTest` KDoc + KEEP):**
- `<init>` is **private + synthetic**; construction goes through static `constructor-impl(<underlying>): <underlying>`
  which returns the *unboxed* value in the common case.
- a function taking a VC param is mangled: `takesWrapper` → `takesWrapper-jj2u0mU` (`<name>-<hash>`, hash
  over the signature). Return-type-only use does **not** mangle. Mangling scheme is versioned (changed
  1.4.30; `-Xuse-14-...` compat flag exists) — **do not reproduce it; read the real name from the `.class`.**
- member functions of the VC: `doubled()` → static `doubled-impl(<underlying>): Int`.
- `box-impl` / `unbox-impl` exist for when a boxed `Wrapper` reference is genuinely needed (generics,
  nullable VC, interface-typed position).

**Scala 3 target (recommended, v1.1 table-stakes):** *erase the VC to its underlying type* everywhere —
`Wrapper` disappears, every occurrence becomes `Int`. Runtime backing forwards to the real mangled method
name (read from classfile). Accept the loss of the `Wrapper`/`Int` type distinction, exactly as nullable
reference types map to plain `T` (FIDELITY-03) and Kotlin function types map to raw `FunctionN` (FIDELITY-07).

**Table-stakes done:**
```scala
// Kotlin: @JvmInline value class Wrapper(val raw: Int) { fun doubled(): Int = raw*2 }
//         fun takesWrapper(w: Wrapper): Int = w.doubled()
//         fun makeWrapper(x: Int): Wrapper = Wrapper(x)
takesWrapper(5)      // == 10   (5 passed straight to takesWrapper-<hash>(int))
makeWrapper(21)      // == 21   (Int in, Int out)
// Kotlin: fun sumU(a: UInt, b: UInt): UInt
sumU(3, 4)           // == 7
```
(`Wrapper(x)` construction from Scala: either not offered — you just use the underlying `Int` — or a
companion `apply` forwarding to `constructor-impl`.)

**Deep-cut (differentiator, likely v2 or a stretch):**
- nested VC (`value class Meters(val raw: Cm)`) — chained `constructor-impl`
- VC implementing an interface — the boxed form appears at interface-typed call sites → box/unbox insertion
- VC in a generic position (`List<Wrapper>`, `Box<Wrapper>`) — **always boxed**; erase-to-underlying is
  wrong here, must use the boxed `Wrapper` reference type
- VC `equals`/`hashCode`/`toString` (`equals-impl0`, …)

**Dependencies:** **NOT dependent on row 27** — value classes are almost never themselves generic. Depends
on classfile-name-read in the runtime-backing pass (that access already exists). The generic-*position*
deep-cut interacts with applied generics (08-06, shipped).

**Zero-production-code flag:** NO. Genuine work: drop/loosen the refusal, mangled-name resolution,
construction lowering, `Scala3TypeMapping` erasure rule.

---

### 3. Generic-constructor type inference (FEATURE-PARITY row 27)

**Today:** only `new Box[Circle](new Circle(1.0))` (explicit type arg) works. Both `new Box(new Circle(1.0))`
and bare `Box(new Circle(1.0))` fail identically: `Found: Circle, Required: Nothing & Box#T`.
`GenericConstructorInferenceAcceptanceTest` PINS the broken behaviour with a "flip this assertion when
fixed" note.

**Root cause (measured, in that test's KDoc):** real scalac reuses **one `Symbol`** for a class's type
parameter and its primary constructor's matching type parameter, pickled as a `SHAREDtype` address
back-reference. `Scala3TreePickler.constructorLevelTypeParam` instead writes a **fresh, independently-bounded
`TYPEPARAM`** (same name, same bounds, different symbol post-unpickle) — the pickler's documented
"Invariant 1" (never do address bookkeeping). Fine for typechecking/execution; **broken for inference**,
which needs the shared identity.

**Fix shape:** genuine address-based symbol sharing between the class-level `TYPEPARAM` (written first, in
the TEMPLATE) and the primary-constructor DEFDEF's type-param clause (written later, referencing backward).
Same *family* as 08-06's one narrow exception (`TYPEREFdirect` + `Picked`/label/patch for a method
type-param self-reference **within one DEFDEF**), but across a TEMPLATE→DEFDEF scope boundary — "a
materially bigger, riskier version" per the codebase's own note. Architectural, not a patch.

**Full observable success set (all must compile + run):**
```scala
// class Box<out T>(val value: T);  class Circle(val radius: Double)
val a: Box[Circle] = new Box(new Circle(1.0))     // inferred via `new`
val b: Box[Circle] = Box(new Circle(1.0))         // Creator Application, no `new` (SIP 46)
val c = new Box(new Circle(1.0)); c.value.radius  // inferred, no expected type
// multi-param
// class Pair<A, B>(val a: A, val b: B)
val p = Pair(1, "x")                              // A = Int, B = String
// bounded
// class Shelf<T : Shape>(val item: T)
val s = Shelf(new Circle(1.0))                    // T = Circle
// generic DATA class (verify separately — case-class `apply` in companion may be a distinct manifestation)
// data class Wrap<T>(val value: T)
val w = Wrap(new Circle(1.0)); w.value.radius
val w2 = w.copy(value = new Circle(2.0))          // interacts with FIDELITY-01 copy() defaults
```
Regression control: `new Box[Circle](...)` (explicit) keeps working; used throughout existing tests.

**Open question to resolve during the phase:** does a Kettle-emitted generic *data* class already infer
through its companion `apply` (`Wrap(Circle(1.0))`), or does `apply` share the same fresh-symbol defect?
MIRROR-01 proved generic data classes get `Mirror` instances; inference through `apply` is untested.

**Complexity:** **HIGH.** Riskiest single item; touches the pickler's core invariant. Recommend its own
phase, sequenced early (it unblocks idiomatic examples and the `copy()` interaction).

**Zero-production-code flag:** NO — explicitly the opposite ("a real architectural departure").

---

### 4. `typealias`

**Today:** `IrModuleExtractor` drops `IrTypeAlias` (`... -> Unit`, "out of Phase 3 scope"). kotlinc has
already **expanded every use site** in the IR, so signatures that *use* an alias work today (they carry the
expanded type). Only the alias *name* is unavailable to Scala callers.

**Does a Scala caller need transparent resolution in signatures?** **No.** Because kotlinc pre-expands,
`fun f(): StringMap<Int>` already emits as `def f(): Map[String, Int]` — semantically identical, fully
callable. The alias is purely additive naming sugar.

**Scala 3 target:** additive top-level `type Name[T] = Other[T, String]` in the emitted unit
(`Scala3SourceUnit.typeAliases` field already exists; `Scala3TypeAlias` already picklable for
`MirroredMonoType`).

**Done:**
```scala
// Kotlin: typealias Name = com.foo.Other            (monomorphic)
val x: Name = mkOther()          // Name resolves to Other; assignment typechecks
// Kotlin: typealias Handler = (Int) -> String       (alias to a function type)
val h: Handler = i => i.toString
// Kotlin: typealias StringMap<V> = Map<String, V>   (generic)
val m: StringMap[Int] = getMap()  // StringMap[Int] =:= Map[String, Int]
```

**Complexity split:**
- monomorphic + alias-to-function-type: **LOW** — un-drop `IrTypeAlias`, map, reuse existing pickler path.
  Near "just a test + tiny extraction code".
- generic alias: **MEDIUM** — needs `Scala3TypeAlias.typeParams` + a type-lambda RHS in TASTY
  (`LAMBDAtpt` / `HKTypeLambda`), which the `MirroredMonoType` path never exercised.
- nested aliases (`typealias A = B; typealias B = Int`): emit fully expanded (`type A = Int`) — IR already
  expands; no chaining logic needed.

**Zero-production-code flag:** PARTIAL — the monomorphic case is close (small extractor change); generic is
real pickler work.

**Value:** LOW (readability only). Could be de-scoped to monomorphic-only for v1.1.

---

### 5. Interface delegation (`class Store : Repo by backing`)

**JVM compilation:** kotlinc synthesises a `private final Repo $$delegate_0` field and, for **every** member
of `Repo`, a real forwarding method in `Store` (`IrDeclarationOrigin.DELEGATED_MEMBER`) with a body
`return $$delegate_0.method(args)`. These are **not** fake overrides.

**Kettle today:** those forwarders pass `isEligibleMember()` (`!isFakeOverride`, not a synthesized
data/enum member) → extracted as ordinary `KFunctionDecl`s → emitted as body-less DEFDEFs → runtime
dispatches to kotlinc's real forwarder bytecode. `Store`'s `superInterfaces` already lists `Repo` → Scala
sees `Store <: Repo`. **This should already work end-to-end with no production change.**

**Done:**
```scala
// Kotlin: interface Repo { fun get(id: Int): String; val size: Int }
//         class Store(private val backing: Repo) : Repo by backing
val s = new Store(new InMemoryRepo())
val r: Repo = s                 // Store <: Repo
s.get(1)                        // forwards to backing.get(1), runs correctly
s.size                         // delegated property getter forwards correctly
```

**Anything lost vs hand-written delegation?** Investigate during the phase:
- delegated **properties** (`val`/`var` from the interface) — rely on FIDELITY-04 / row-26 accessor
  runtime-backing; a delegated `var` needs the setter forwarder path (shipped 2026-08-29).
- a member of `Repo` that Kettle can't represent (returns a value class, etc.) → refused like anywhere else.
- manually overriding one delegated member alongside `by` — just a normal member, fine.
- verify each `DELEGATED_MEMBER`'s `jvmOwnerInternalName` is `Store`'s internal name so runtime backing
  resolves the forwarder.

**Complexity:** **LOW.** Acceptance test (both legs) proving the full `Repo` surface on `Store` compiles +
runs; fix only if the `jvmOwnerInternalName` / property-forwarder assumption breaks.

**Zero-production-code flag:** **YES — strong candidate.** Same profile as FUTURE-11 / named args /
FIDELITY-06 (each "zero production code, just a test").

**Dependencies:** none.

---

### 6. `inner class`

**JVM compilation:** `inner class Inner` in `Outer` → class `Outer$Inner` with a synthetic
`final Outer this$0` field and constructor `Outer$Inner(Outer, <declared params>)`. Kotlin construction:
`outer.Inner(args)`. **No static factory.**

**Kettle today:** `IrClass.isInner` is **not tracked anywhere** (verified by grep across
`kettle-*/src/main`). An inner class is picked up by `IrModuleExtractor`'s `filterIsInstance<IrClass>()`
nested walk and mapped by the **static-nested model** (08-07: member of the outer's companion object). A
Scala caller would get `Outer.Inner(args)` resolving to a constructor call missing the required `Outer`
receiver → **silent runtime trap** (`NoSuchMethodError` / verify error), same failure family as pre-fix
value classes and reified type params.

**Minimum viable — safe refusal (table-stakes correctness):**
- thread `IrClass.isInner` → `KClassDecl.isInner`
- in the mapper's nested-class handling, `refuse(NESTED_CLASS or new INNER_CLASS, ...)` with a located
  warning, tracked as `FUTURE-xx`
- *done:* the inner class is genuinely absent from TASTY (consumer can't resolve `Outer.Inner`); a
  located warning names it; sibling declarations unaffected
- **complexity: LOW**, near-zero production code (one bool + one refuse). **Land this first.**

**Full support (differentiator):**
- Scala 3 path-dependent nested class: `class Outer(x: Int) { class Inner(y: String) { def combined = x + y.length } }`
- requires the **class-body-nested `Scala3ClassDef`** + `SELECTtpt` type-projection shape that **08-07
  explicitly deferred** ("a `SELECTtpt` shape Kettle's pickler has never written and only partially
  measured")
- new runtime backing: `new Outer$Inner(outer, args)` — outer ref as the leading ctor argument
- *done:*
  ```scala
  val o = new Outer(10)
  val i = new o.Inner("abc")      // or o.Inner("abc")
  i.combined                       // == 13  (uses captured outer.x AND inner.y)
  ```
- **complexity: HIGH.** Depends on the deferred 08-07 SELECTtpt/nested-ClassDef machinery.

**Contrast with already-handled nested/static:** a non-`inner` nested class is modelled as a member of the
outer's companion object (`Scala3ObjectDef.nestedClasses`), reusing the proven
`TYPEREF -> THIS -> TYPEREF owner$ -> TERMREFpkg` chain — no outer instance, no projection.

**Zero-production-code flag:** the **refusal** is near-zero; **full support is not.**

---

### 7. Complex type bounds (`where T : Comparable<T>, T : Serializable`)

**Today:** `KotlinToScala3Mapper.mapTypeParam` **refuses**:
- multiple upper bounds → `UnsupportedConstruct.MULTIPLE_UPPER_BOUNDS` (`else -> refuse(...)` at ~line 1142)
- an unrepresentable single bound → refused via `unrepresentableReason`
- a single representable bound (e.g. `T : Shape`) already maps to `Scala3TypeParam.upperBound`
- `java.lang.Object` bounds are filtered out (treated as unbounded)

**JVM compilation:** erases to the leftmost bound; the generic signature attribute carries the full
intersection (`<T::Comparable<TT;>::Serializable>`). No runtime component — this is a **typecheck-only**
fidelity feature (the emitted method bodies are body-less DEFDEFs; only scalac's bound-checking at the
caller's instantiation site is affected).

**Scala 3 target:** `T <: Comparable[T] & Serializable` — an intersection (`AndType` / `ANDtpt`) as the
upper bound. Single f-bound `T : Comparable<T>` → `T <: Comparable[T]` (type-param self-reference in its
own bound).

**Complexity:**
- **multiple bounds:** MEDIUM. Model: `Scala3TypeParam.upperBound: Scala3TypeRef` →
  `upperBounds: List<Scala3TypeRef>` (or an intersection type node). Pickler: new `ANDtpt`/`AndType` node
  (measure against real scalac first — `GroundTruthTest`). Mapper: delete the `MULTIPLE_UPPER_BOUNDS`
  refusal.
- **f-bounded (single):** MEDIUM. 08-06 already added `TYPEREFdirect` + `Picked`/label/patch for a
  *method* type-param self-reference; `classLevelTypeParam` needs the same. Overlaps row 27's "address
  sharing" family — sequence them together or back-to-back.
- **combined (f-bound + multiple):** both mechanisms at once.
- applied-generic bounds (`Comparable<T>` is one): applied generics shipped in 08-06, so the bound *type*
  is representable; the open question is only the self-reference + intersection.

**Done (typecheck + a trivial run to satisfy rung-3):**
```scala
// Kotlin: class Sorter<T> where T : Comparable<T>, T : java.io.Serializable { fun pick(a: T, b: T): T }
class Key(val n: Int) extends Comparable[Key] with java.io.Serializable:
  def compareTo(o: Key) = n - o.n
val s = new Sorter[Key]()
s.pick(new Key(1), new Key(2))          // compiles: Key satisfies BOTH bounds; runs
val s2 = new Sorter[String]()            // compiles: String is Comparable[String] & Serializable
// negative: new Sorter[Object]() must NOT compile (fails Comparable bound)
```

**Value:** MEDIUM. Bounded/f-bounded generics are common in real libraries (comparable keys, builders,
recursive generics); Arrow uses them. Currently a hard refusal → a real coverage hole.

**Zero-production-code flag:** NO — model + pickler + mapper changes. Bounded in scope though.

**Dependencies:** f-bound class-level self-reference shares machinery with row 27; both are "pickler
address-sharing" work — consider one phase.

---

## Feature Dependencies

```
inner class (safe refusal)            typealias (monomorphic)          interface delegation
   └── standalone, land FIRST            └── near-standalone               └── ZERO production code
                                                                              (just a test)

FIDELITY-01 non-trailing default ──shares──> $default/mask machinery (already built, trailing run)
FIDELITY-01 copy() defaults ──independent──> (default value is always this.field; CaseClassSynthesis path)
FIDELITY-01 constructor defaults ──uses──> $default ABI + NEW aux-constructor pickling
FIDELITY-01 copy() defaults + generic data class ──interacts with──> row 27 (Wrap(x).copy(...))

row 27 (generic-ctor inference)  ─┐
                                  ├──same pickler family: address-based symbol sharing,
complex bounds: f-bounded class  ─┘   extends 08-06's narrow TYPEREFdirect/Picked/label/patch precedent

complex bounds: multiple bounds ──needs──> new ANDtpt/AndType pickler node (standalone)

value class full support ──needs──> classfile mangled-name read (access already exists)
value class full support ──NOT dependent on──> row 27  (VCs are ~never generic)
value class generic-position deep-cut ──interacts with──> applied generics (08-06, shipped)

typealias (generic) ──needs──> type-lambda TASTY (LAMBDAtpt/HKTypeLambda) — NOT the monomorphic path

inner class (full support) ──needs──> class-body-nested Scala3ClassDef + SELECTtpt  (deferred by 08-07)

abstract/interface member defaults ──needs──> synthesised real default method on the trait (new runtime backing)
```

### Dependency notes

- **`copy()` defaults ⟂ non-trailing function defaults.** Different code paths, different default-value
  stories. Sequence independently; `copy()` is higher value.
- **row 27 ↔ f-bounded class bounds.** Both are "make the pickler share a symbol via an address
  back-reference across a scope boundary". 08-06 built the in-DEFDEF version. Doing them in one phase
  amortises the risk and the ground-truth measurement.
- **value-class support is NOT gated on row 27.** The 2026-08-29 note pairs them narratively (both found
  in `feature-showcase`) but they are technically unrelated.
- **inner-class full support is gated on 08-07's deferred SELECTtpt work** — this is the real cost driver;
  the safe refusal is not gated on anything.
- **generic data class `apply`-inference is an untested unknown** that row 27's phase must resolve.

---

## MVP Definition (v1.1 committed scope)

### Launch with (v1.1)

- [ ] **`inner class` safe refusal** — closes a live silent runtime trap; near-zero code; land first
- [ ] **Interface delegation acceptance test** — confirm the zero-production-code hypothesis, both legs
- [ ] **FIDELITY-01 `copy()` partial args** — the idiomatic case-class operation; `feature-showcase` proof
- [ ] **FIDELITY-01 non-trailing default (single-param drop + trailing run)** with collision guard
- [ ] **Multiple upper bounds** → `T <: A & B` (delete the `MULTIPLE_UPPER_BOUNDS` refusal)
- [ ] **`typealias` monomorphic + alias-to-function-type** → top-level `type` (small extractor change)
- [ ] **Row 27 — generic-constructor type inference** (its own phase; sequence early; highest risk)
- [ ] **Value class / unsigned primitive table-stakes pass-through** — erase-to-underlying + real
      mangled-name forwarding (one VC param, VC return, `UInt`/`ULong`/… params & returns)

### Add after validation (v1.x, if the phase has slack)

- [ ] **FIDELITY-01 constructor default args** (`new Foo(1)`) — new aux-constructor pickling
- [ ] **f-bounded class type params** (`class Sorter<T : Comparable<T>>`) — pair with row 27's machinery
- [ ] **`typealias` generic** (`type Name[T] = ...`) — type-lambda TASTY
- [ ] **Value-class deep-cut** — VC implementing an interface; VC in generic position; nested VC

### Future consideration (v2+)

- [ ] **Full path-dependent `inner class`** — needs 08-07's deferred `SELECTtpt` / nested-`ClassDef` work
- [ ] **Abstract / interface members with default args** — HIGH cost, low marginal value; synthesised
      trait default methods
- [ ] **Arbitrary-subset default-arg omission** with true Scala default-getters — needs an expression
      translator Phase 7 deliberately avoided
- [ ] **Value-class semantic fidelity** (unsigned arithmetic semantics, `equals-impl0`, box identity)

---

## Feature Prioritization Matrix

| Feature | User value | Impl cost | Priority |
|---------|------------|-----------|----------|
| `inner class` safe refusal | MEDIUM (correctness) | LOW | **P1** |
| Interface delegation (test-only) | HIGH | LOW | **P1** |
| FIDELITY-01 `copy()` partial args | HIGH | MEDIUM | **P1** |
| FIDELITY-01 non-trailing default (bounded) | MEDIUM | MEDIUM | **P1** |
| Multiple upper bounds → `A & B` | MEDIUM | MEDIUM | **P1** |
| Row 27 generic-constructor inference | HIGH | HIGH | **P1** (own phase, early) |
| Value class table-stakes pass-through | HIGH | MEDIUM | **P1** |
| `typealias` monomorphic / fn-type | LOW | LOW | **P2** |
| FIDELITY-01 constructor default args | MEDIUM | MEDIUM–HIGH | **P2** |
| f-bounded class type params | MEDIUM | MEDIUM | **P2** (with row 27) |
| `typealias` generic | LOW | MEDIUM | **P3** |
| Value-class deep-cut (iface / generic pos / nested) | MEDIUM | HIGH | **P3** |
| Full path-dependent `inner class` | MEDIUM | HIGH | **P3** (v2 — 08-07 dep) |
| Abstract/interface member defaults | LOW | HIGH | **P3** (v2) |

**Priority key:** P1 must-have for v1.1 · P2 add when the phase permits · P3 defer.

---

## "Zero production code, just a test" scorecard

Several 2026-08-29 items (named args, `fun interface`, `internal`, callable-refs-as-function-type) turned
out to need only a test. v1.1 candidates:

| Feature | Verdict | Rationale |
|---------|---------|-----------|
| **Interface delegation** | **LIKELY ZERO CODE** | `DELEGATED_MEMBER` forwarders already pass `isEligibleMember()`, get body-less DEFDEFs, dispatch to real bytecode; `superInterfaces` already carries the parent. Only risk: `jvmOwnerInternalName` / delegated-property forwarder. |
| **`inner class` safe refusal** | **NEAR-ZERO** | one `isInner` boolean + one `refuse()` call. |
| **`typealias` monomorphic** | **SMALL** | un-drop `IrTypeAlias` in the extractor + reuse `Scala3TypeAlias` pickler; no new pickler nodes. |
| FIDELITY-01 non-trailing default | SMALL, not zero | mapper-loop generalisation + collision guard; pickler/runtime-backing unchanged. |
| FIDELITY-01 `copy()` defaults | NOT zero | new default-getter accessors + `HASDEFAULT` flag + runtime backing (though the backing body is trivial: `this.componentN()`). |
| Multiple upper bounds | NOT zero | new `ANDtpt`/`AndType` pickler node + model change. |
| Value class (any level) | NOT zero | refusal removal + mangled-name resolution + construction lowering. |
| Row 27 | NOT zero | explicitly "a real architectural departure from Invariant 1". |
| Full `inner class` | NOT zero | needs 08-07's deferred `SELECTtpt` machinery. |

---

## Sources

- `.planning/FEATURE-PARITY.md` — Extended Fidelity table, JVM Interop Pain Points rows 3/4/8/27, and all
  2026-08-29 dated footer entries (value-class refusal, row-27 root cause, default-arg partial scope)
- `.planning/PROJECT.md` — v1.1 committed scope, Key Decisions (body-less DEFDEF, pickler Invariant 1,
  08-06 address-bookkeeping exception)
- `.planning/MILESTONES.md` — v1.0 delivered surface
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentGroundTruthTest.kt` — measured
  `<name>$default(<recv?>, <params>, int mask, Object)` ABI, `1 shl i` mask, always-`ACC_STATIC`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt` — trailing-run
  behaviour, non-trailing default explicitly unrepresented (`middleDefault`), sidecar-collision regression
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt` —
  row-27 PINNED failure, `SHAREDtype` vs fresh-`TYPEPARAM` root cause, `new Box[Circle](...)` workaround
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` — VC ABI
  (`constructor-impl`, private `<init>`, `takesWrapper-jj2u0mU` mangling), refusal + genuine-absence pattern
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — `IrTypeAlias` dropped
  (~line 129), `isEligibleMember()` (`!isFakeOverride` — admits `DELEGATED_MEMBER`), `primaryConstructorParams`
  extracted for every class, no `isInner` anywhere
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `mapTypeParam`
  `MULTIPLE_UPPER_BOUNDS` refusal (~line 1142), FIDELITY-01 trailing-run mapper loop (~line 1038),
  nested-class-as-companion-member model (~line 196), abstract/receiver/context suppression of overloads
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt` — `copy` synthesised with all
  params **required** (`Scala3DefDef("copy", selfType, params = ctorParams)`)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3TypeParam` single
  `upperBound`, `Scala3TypeAlias` has **no type params**, `Scala3SourceUnit`/`Scala3ObjectDef.typeAliases`
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — `TYPE_ALIAS`,
  `MULTIPLE_UPPER_BOUNDS`, `VALUE_CLASS`, unused `DEFAULT_ARGUMENT` registry entries
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — Invariant 1,
  `constructorLevelTypeParam` (fresh symbol, no address bookkeeping), 08-06's `TYPEREFdirect`/`Picked`/
  label/patch precedent for a same-DEFDEF type-param self-reference
- `examples/feature-showcase/` — `scala-consumer/Main.scala` (`p1.copy(x = 10, y = p1.y)` workaround for
  missing `copy` defaults; `new Box[Circle](...)` workaround for row 27), `kotlin-lib/.../Variance.kt`
- [Kotlin/KEEP `inline-classes.md`](https://github.com/Kotlin/KEEP/blob/master/proposals/inline-classes.md) —
  `<name>-<hash>` mangling, `constructor-impl`/`box-impl`/`unbox-impl`, versioned scheme (changed 1.4.30)
- [Kotlin inline value classes docs](https://kotlinlang.org/docs/inline-classes.html) — mangling rationale,
  `@JvmName` opt-out, boxing rules (generic position / nullable / interface always box)
- [What's new in Kotlin 2.2](https://kotlinlang.org/docs/whatsnew22.html) — interface functions compile to
  real JVM default methods by default (`-jvm-default=all`); pinned kotlinc 2.4.0 inherits this
- [Kotlin 2.2 compatibility guide](https://kotlinlang.org/docs/compatibility-guide-22.html) — `-Xjvm-default`
  → stable `-jvm-default`, `disable` restores `DefaultImpls`

---
*Feature research for: Kotlin→Scala 3 TASTY fidelity, v1.1 milestone*
*Researched: 2026-08-29*
