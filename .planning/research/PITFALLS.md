# Pitfalls Research

**Domain:** Kotlin→Scala 3 TASTY compiler-plugin fidelity work (Kettle v1.1 "Extended Kotlin Fidelity")
**Researched:** 2026-08-29
**Confidence:** HIGH for pipeline-specific mechanics (read directly from `Scala3TreePickler`, `KotlinToScala3Mapper`,
`Scala3TypeMapping`, `DefaultForwarderRuntimeBacking`, the acceptance-test harness, `FEATURE-PARITY.md` rows 8/26/27
and the 2026-08-29 footer entries); MEDIUM for the exact JVM/TASTY byte shapes each feature must match — those are
*deliberately* unverified here because this project's own discipline is to measure them against real
kotlinc/scalac/dotc output inside the owning phase, not to trust a research doc (or training data) for them.

This file is Kettle-pipeline-specific. It does not repeat generic compiler-writing advice. Every pitfall names the
Kettle component that breaks, the v1.1 feature that triggers it, and the phase practice or test-harness rung that
prevents it.

---

## The one meta-pitfall that generated every past emergency

**"It typechecked, so it works."** Every serious defect this project has hit — `MODULE$` (`NoSuchFieldError`),
FIDELITY-09/10/11 (properties with no runtime backing), and on 2026-08-29 the reified-type-parameter and
`@JvmInline value class` traps (`InvocationTargetException` when actually called) — passed a typecheck-only test and
threw at runtime. Three of the seven v1.1 features (default values, value classes, interface delegation) synthesize
**real JVM bytecode** (`RuntimeBackingPass` / `*RuntimeBacking` writers) whose method names, descriptors, static-ness,
and argument order must match kotlinc's *undocumented* conventions exactly. A fourth (row 27) changes the pickler's
symbol-identity model. None of these can be signed off on a `ScalaOracle.compile(...).success` assertion.

**Non-negotiable for every v1.1 requirement tick:** `ScalaOracle.invokeObjectMethod(...)` (the "execute" half of the
tier-3 round trip) must run the emitted symbol and assert on a concrete return value, on **both** matrix legs
(`-PscalaTestVersion=3.3.8` and `3.8.4`). A requirement whose acceptance test only calls `.compile(...)` is not
tickable, per the rung-3 evidence bar.

---

## Critical Pitfalls

### Pitfall 1: Row 27 fix violates pickler Invariant 1 and silently regresses every generic class Kettle emits

**What goes wrong:**
`Scala3TreePickler`'s class KDoc documents **Invariant 1**: "Where dotc uses an address back-reference (`SHAREDtype`,
`SHAREDterm`, `TYPEREFdirect`, `TYPEREFsymbol`), this pickler writes the referenced node out again by name." Row 27's
measured root cause is that real scalac shares **one `Symbol`** between a class's own type parameter and its primary
constructor's matching one (pickled as a `SHAREDtype` address back-reference); `constructorLevelTypeParam` instead
writes a fresh, independently-bounded `TYPEPARAM`. A fix requires genuine cross-scope (`TEMPLATE`→`DEFDEF`)
address-based symbol sharing — a materially bigger version of the *one* narrow same-`DEFDEF` exception 08-06 already
added (`selfReference`/`Picked`/`Patch`/`resolvePatches`). Getting the address arithmetic wrong, or the
label-resolution scope wrong, corrupts `TastyReader.base`-relative offsets for the **whole `ASTs` section**, not just
the constructor — every class in that unit unpickles garbage.

**Why it happens:**
The pickler was deliberately built address-free for maintainability; the 08-06 exception is described in its own KDoc
as "the only function that produces a real address." Extending address bookkeeping across a scope boundary touches
`pickle()`'s single resolve point, `patchScopeCounter`, and every function between `pickleClass` and the constructor
`DEFDEF` that currently deals only in "plain, fully-resolved ByteArrays." A developer under-scopes the blast radius
because the *symptom* (inference fails) looks local to one method.

**How to avoid:**
- **A dedicated measurement/spike phase before any production change** (see "Row 27 spike recommendation" below). The
  spike produces a real-scalac ground-truth AST + byte dump of `class Box[T](x: T)` on 3.3.8 *and* 3.8.4, confirms the
  `SHAREDtype` target is byte-identical across both, and prototypes the cross-scope patch on a throwaway branch
  measured with `TastyQueryReadBackTest` + a real `new Box(Circle(1.0))` inference test.
- Gate the production change behind the **full existing acceptance-test suite re-run on both matrix legs** as an
  explicit task, not a "should still pass" assumption — the regression surface is "every generic class, every generic
  data class, every sealed hierarchy with a generic root, every `Mirror.Product`/`Mirror.Sum` derivation."
- Keep `GenericConstructorInferenceAcceptanceTest`'s three PINNED tests as the turn-green target; its KDoc already
  says "if this now SUCCEEDS ... flip this assertion."

**Warning signs:**
- `TastyQueryReadBackTest` reports a different tree for an *unchanged* generic class after the pickler change.
- 3.3.8 and 3.8.4 disagree (one unpickles, one throws / infers differently) — means the address encoding is
  version-fragile.
- `MirrorAcceptanceTest` (generic data class case) or any nested-sealed test starts failing — symbol identity leaked
  into `Mirror` synthesis or `@Child` resolution.

**Phase to address:**
A **standalone spike/measurement phase** first (Row 27 Spike), then a **dedicated, single-feature phase** for the
fix — never bundled with other v1.1 features, so a regression is unambiguously attributable.

---

### Pitfall 2: `@JvmInline value class` encoding that typechecks and throws `InvocationTargetException` at runtime

**What goes wrong:**
Exactly what got FUTURE-05 refused on 2026-08-29. A value class's real compiled ABI is fundamentally incompatible
with ordinary-class mapping, and the mismatch is invisible at typecheck:
- Its real `<init>` is `PRIVATE`+`SYNTHETIC`; construction goes through a static `constructor-impl(<underlying>)` that
  returns the **unboxed underlying value**, never a `Wrapper` reference (in the non-boxed case).
- A function taking a value class as a parameter gets kotlinc's **undocumented internal name-mangling hash suffix**
  (`takesWrapper` → `takesWrapper-jj2u0mU`). Kettle emitting `takesWrapper` in TASTY produces a call site that
  resolves at compile time and hits `NoSuchMethodError` / `InvocationTargetException` at runtime.
- The value class is **sometimes erased to its underlying type and sometimes boxed** — `box-impl`/`unbox-impl` are
  invoked at generic positions, nullable positions, and `Any`-typed positions, but not at monomorphic direct-call
  positions. A single encoding cannot be right for both.

**Why it happens:**
The mangling hash is a function of the erased parameter signature and is not documented anywhere; a developer maps the
value class to a Scala 3 `opaque type` or `AnyVal`, sees the consumer compile, and never calls it. `IrModuleExtractor`
already excludes `irClass.isValue` at extraction (08-01), so the *value class itself* has no diagnosable-vs-silent
question — the trap is every **other** declaration that references one.

**How to avoid:**
- **Ground-truth measurement task first** (mirroring `DefaultArgumentGroundTruthTest` / `MutablePropertyGroundTruthTest`):
  compile `value class Wrapper(val raw: Int)` plus functions taking/returning/generic-over it with real kotlinc 2.4.0,
  javap-dump every compiled method name, descriptor, and the `box-impl`/`unbox-impl`/`constructor-impl` signatures.
  Record which positions box and which erase.
- Only implement the sub-cases the measurement proves stable. **Keep refusing the rest** (see "still refuse" list).
- Acceptance test must `invokeObjectMethod` a real round trip: Scala constructs a `Wrapper` (via whatever Kettle
  emits), passes it to `takesWrapper`, gets `raw*2` back — on both matrix legs. `ValueClassAcceptanceTest`'s existing
  "genuinely ABSENT from TASTY" test flips to "genuinely callable" only for the proven sub-cases.

**Warning signs:**
- The emitted TASTY method name has no `-<hash>` suffix but javap shows one on the real class.
- A consumer test passes a `Wrapper` through a generic function and gets a `ClassCastException` (box/unbox missing).
- `unbox-impl` return type in javap ≠ what Kettle pickled.

**Phase to address:**
Dedicated value-class phase, gated on a ground-truth measurement task as task 1.

---

### Pitfall 3: Non-trailing / constructor / `copy()` default values — the `$default` bitmask ABI and `DefaultConstructorMarker` leak

**What goes wrong:**
The trailing-suffix implementation already found one real bug (`Scala3TastyEmitter.writeTo` sidecar-filename
collision when one unit has multiple spec kinds — fixed by folding `kind` into the filename). Extending to non-trailing
and constructor defaults hits new ABI traps:
- **Bitmask semantics:** kotlinc's synthetic `<name>$default(<receiver?>, <all original params>, int mask, Object marker)`
  uses `mask` as a bit-per-parameter "this arg is absent, use the default" flag — **bit _i_ set = parameter _i_
  omitted**. For a *non-trailing* default (`f(a, b = 1, c)`) the overload Kettle must synthesize drops a **middle**
  argument, so the mask is not `(1 << n) - 1` for a suffix count — it is a specific bit pattern per synthesized
  overload. Getting the bit index wrong passes a real value where kotlinc expects the dummy, or vice versa → wrong
  runtime result, no crash (silent corruption).
- **`DefaultConstructorMarker` leak:** a **constructor's** `$default` synthetic is
  `<init>(<params>, int mask, kotlin.jvm.internal.DefaultConstructorMarker)` — the last param type is
  `DefaultConstructorMarker`, not `Object`. If Kettle pickles a Scala-visible constructor signature that includes that
  synthetic trailing parameter, a Scala caller sees a bogus required `DefaultConstructorMarker` argument. The forwarder
  body must push `null` for it and it must **never** appear in the emitted `DEFDEF` param list.
- **`copy()` defaults:** `copy` is a synthesized method on the Kotlin data class; its own `copy$default` exists and has
  the receiver as leading arg. Kettle currently gets `copy` "for free" via the Scala case-class encoding — adding
  default awareness means Kettle-synthesized `copy` overloads must forward to `copy$default`, not to `<init>`.
- **Abstract members:** `fn.isAbstract` has no `$default` method to forward to (`DefaultForwarderRuntimeBacking.verify`
  already returns a skip reason "the real `$default` method genuinely does not exist -- most likely an abstract
  member"). An interface default parameter's real `$default` lives on a synthetic `DefaultImpls` class, a different
  host.

**Why it happens:**
The trailing-suffix code computes `mask` from a suffix length; the non-trailing case needs a per-overload bit set.
`DefaultForwarderRuntimeBacking` currently assumes `Object marker` (line ~18: `java.lang.Object marker`) — the
constructor case needs `DefaultConstructorMarker`. Both are one-line assumptions that a developer carries forward
without re-measuring.

**How to avoid:**
- Extend `DefaultArgumentGroundTruthTest` to cover: a non-trailing default, a constructor with defaults, `copy()` with
  defaults, an interface method with a default. Record each `$default` method's **exact** descriptor (including the
  marker type), static-ness, host class, and the mask bit meaning **by compiling a caller that omits each specific
  parameter and disassembling the mask kotlinc itself passes**.
- Assert in the acceptance test that the emitted `DEFDEF` param list contains **no** `DefaultConstructorMarker` and
  **no** `int mask` — grep the pickled tree, not just "it compiled."
- `invokeObjectMethod` round trip: Scala calls the constructor / `copy` omitting a middle parameter, asserts the field
  actually holds the Kotlin-side default value (not `0`/`null`).

**Warning signs:**
- A consumer test that omits a defaulted arg gets `0` / `null` / `""` instead of the declared default — mask bit wrong.
- javap of the emitted forwarder shows `DefaultConstructorMarker` in a signature a Scala caller can reach.
- `RuntimeBackingPass` skip report (`out.attribution.runtimeBacking.skipped`) names a `copy$default` forwarder — host
  resolution wrong.

**Phase to address:**
Default-values phase, ground-truth task first, with an explicit "no marker/mask in Scala-visible signature" assertion
in the closing acceptance test.

---

### Pitfall 4: Interface delegation — synthesized forwarders dropped by the PUBLIC-only filter, or `SYNTHETIC`/`BRIDGE` confusion

**What goes wrong:**
`class X : Y by z` makes kotlinc synthesize, on `X`, one forwarding method per member of `Y`, each body `return z.m(...)`.
Kettle's mapper filters every declaration list to `PUBLIC` only (`KVisibility.PUBLIC`, the FIDELITY-06 mechanism) and
`IrModuleExtractor` drops `isFakeOverride`. The delegated forwarders are **real, non-fake-override, public**
`IrSimpleFunction`s — but kotlinc may flag them `origin = DELEGATED_MEMBER` and/or emit them with synthetic/bridge
JVM access flags. Two failure modes:
1. **They get dropped** (filtered as synthetic) → the Scala consumer sees `X` claiming to implement `Y` but the
   methods are absent from TASTY → `AbstractMethodError` at runtime, or a typecheck error that `X` doesn't conform.
2. **They get double-counted** with the trait's own abstract methods → duplicate `DEFDEF` → scalac double-definition
   error at the consumer.
3. **Diamond delegation** (`X : A by a, B by b` where `A`, `B` share a supertype) and **delegation + explicit
   `override`** (user overrides one delegated method) produce members whose `overriddenSymbols` set is non-trivial;
   Kettle's parent-list and member-list synthesis has no path for "this method exists because of a `by` clause."

**Why it happens:**
`IrModuleExtractor.isEmittableMember` (line ~438) keys on `!isFakeOverride` and modality; nobody has checked what
`origin`/visibility/flags a `DELEGATED_MEMBER` carries in Kotlin 2.4.0. The runtime backing is *also* unclear — the
forwarder body already exists in kotlinc's `.class`, so Kettle needs a body-less `DEFDEF` that dispatches to it
(the BODY-01 pattern), which only works if the JVM method is actually there under the plain name.

**How to avoid:**
- Measurement task: compile `class X : Y by z`, javap `X`, record every synthesized method's name, descriptor, and
  **ACC_SYNTHETIC / ACC_BRIDGE** flags and the IR `origin`. Decide filter policy from that, not from training data.
- Acceptance test with `invokeObjectMethod`: Scala calls a delegated method on an `X` instance and gets `z`'s result;
  plus a diamond case; plus a delegate-then-override case.
- Explicitly decide and document which delegation shapes stay refused (see "still refuse" list).

**Warning signs:**
- Consumer typecheck: "class X needs to be abstract, method m is not defined."
- `AbstractMethodError` at `invokeObjectMethod` time.
- Duplicate-definition error naming a delegated method.

**Phase to address:**
Interface-delegation phase (can share a phase with `inner class` if both measurements are cheap; keep separate from
Row 27 and value classes).

---

### Pitfall 5: `inner class` — `$outer` NPE at runtime, or regression of `Either.Left` companion-member nesting

**What goes wrong:**
A Kotlin `inner class` compiles to a JVM class with a synthetic `$outer` field and a constructor
`<init>(Outer, <params>)` — the outer instance is a **required leading constructor argument**. Scala 3's inner-class
model (`Outer#Inner`, `outer.Inner`) has its own `$outer` convention that is **not** byte-identical to Kotlin's. If
Kettle pickles the inner class as a Scala path-dependent type without wiring the outer reference into the constructor
`DEFDEF` correctly, `new outer.Inner()` compiles and throws `NullPointerException` on the first `$outer` access at
runtime.

Separately: `KotlinToScala3Mapper` (line ~197) already routes **nested non-`inner` classes** into the outer's
**companion object** (`Scala3ObjectDef.nestedClasses`) — this is the `Either.Left` / `Ior.Both` mechanism, frozen by
`NestedClassShapeAcceptanceTest`'s `NESTED_CLASS_TYPEDEF_TAGS` triple (`TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$)`).
`inner` classes are currently refused as `NESTED_CLASS`. Adding an `inner` path must branch **before** that
companion-member routing and must not change the non-`inner` triple.

**Why it happens:**
`isInner` is not currently read by the extractor at all (grep found no `isInner`). A developer adds inner-class support
by reusing the existing `nestedClasses` plumbing (because it's there) and gets the outer-reference semantics wrong,
or accidentally routes `inner` through the companion-member path and regresses `Either.Left`.

**How to avoid:**
- Measurement task: javap a Kotlin `inner class`, record the `$outer` field name, the constructor's leading-arg type
  and position, and how a same-package Kotlin caller constructs one. Compare against real scalac's own
  `class Outer { class Inner }` pickled shape (ground-truth dump) — decide if Kettle can match scalac's convention or
  must emit a Kotlin-shaped constructor.
- Acceptance test: `invokeObjectMethod` where Scala does `val o = new Outer(...); val i = o.Inner(...); i.useOuter()`
  and asserts a value that could only come from the correct outer instance (not a NPE, not a stale outer).
- **Regression guard task (mandatory):** re-run `NestedClassShapeAcceptanceTest`, `ArrowEitherAcceptanceTest`,
  `ArrowIorAcceptanceTest`, `NestedSubtypeAcceptanceTest` unchanged on both matrix legs.

**Warning signs:**
- `NullPointerException` with a stack frame in `Inner.<init>` or an `$outer`-named accessor.
- `NestedClassShapeAcceptanceTest`'s tag assertion changes.
- The pickled tag stream for a non-`inner` nested class differs from `NESTED_CLASS_TYPEDEF_TAGS`.

**Phase to address:**
`inner class` phase, with the `Either.Left` regression guard as an explicit closing task.

---

### Pitfall 6: `typealias` — cycles, aliases to unrepresentable types, and identity-through-alias breaking `Mirror`/pattern match

**What goes wrong:**
`IrModuleExtractor` currently drops `IrTypeAlias` entirely (line ~129, "out of Phase 3 scope"); `TYPE_ALIAS` is a
standing refusal category. Adding a real `type X = Y` mapping has four traps:
1. **Alias cycles** (`typealias A = B; typealias B = A`, or `typealias L = List<L>`) — a naive resolver recurses
   forever or emits a self-referential `TYPEDEF` scalac rejects.
2. **Alias to an unrepresentable type** (`typealias Handler = suspend () -> Unit`, `typealias U = UInt`,
   `typealias VC = SomeValueClass`) — the alias must inherit the refusal of its target, with a diagnostic that names
   the alias *and* the underlying reason, not a bare "type alias unsupported."
3. **Generic alias variance** (`typealias Pred<in T> = (T) -> Boolean`) — Scala 3 type aliases don't carry
   declaration-site variance the same way; the variance must be dropped or the alias refused.
4. **Identity through the alias:** in TASTY a Scala consumer that pattern-matches or derives a `Mirror` **through**
   an alias needs the alias to be transparent (dealiases to the same symbol). If Kettle emits the alias as an opaque
   or subtly-different symbol, `case Foo(...) =>` or `derives X` through the alias fails at the consumer.

**Why it happens:**
A type alias looks like the cheapest v1.1 feature ("just emit a `TYPEDEF`"), so it gets minimal measurement. The
identity/transparency question is invisible until a consumer derives through it.

**How to avoid:**
- Ground-truth dump of real scalac's `type X = Y` `TYPEDEF` shape (transparent alias) on both matrix legs.
- Cycle detection with a hard refusal (`TYPE_ALIAS` category, reason "alias cycle") — test it.
- Route the alias target through the **existing** `Scala3TypeMapping.unrepresentableReason` and propagate that
  reason.
- Acceptance test: a Scala consumer pattern-matches a Kettle-emitted case class **via an alias** and `derives` a
  typeclass **via an alias**, executed with `invokeObjectMethod`.

**Warning signs:**
- Stack overflow / hang in the mapper on a self-referential alias.
- Consumer: "no `Mirror` found for X" where `X` is an alias.
- `-Werror` consumer compile fails on a variance annotation Kettle emitted on an alias.

**Phase to address:**
`typealias` phase. Cheap if the transparency measurement confirms a plain transparent `TYPEDEF` works; do not assume it.

---

### Pitfall 7: Complex type bounds — f-bounded self-reference is the same symbol-sharing gap as Row 27

**What goes wrong:**
`where T : A, T : B` currently refuses as `MULTIPLE_UPPER_BOUNDS` (`mapTypeParam`, line ~1142) — `Scala3TypeParam`
carries a single `upperBound`. Supporting it means emitting a Scala 3 intersection-type bound `T <: A & B`. Traps:
1. **Intersection ordering / `AnyRef` filtering:** kotlinc always adds an implicit `kotlin.Any` (→ `java.lang.Object`)
   bound; the mapper already filters `java.lang.Object` (line ~1129) but for a real intersection the **order** of
   `A & B` matters to scalac's member resolution and to what `Mirror` sees.
2. **F-bounded self-reference (`T : Comparable<T>`):** the bound `Comparable<T>` references the type parameter being
   bounded. For a **class-level** type parameter this has a nameable owner-qualified path (`typeRef`'s `owner` chain
   handles it today). For a **method-level** type parameter it needs the `selfReference` / `Picked` / label machinery
   08-06 added — and `selfAwareConstructorLevelTypeParam` already handles the `<V, U : V, R>` sibling-reference case
   but **not** necessarily `U : Foo<U>` (self, applied). This is **the same class of symbol-identity problem as
   Row 27** — do not solve it twice, and do not let a bounds phase quietly re-open the invariant question.
3. **Bound referencing an unrepresentable type** (`T : SomeValueClass`, `T : suspend () -> Unit`) — must inherit the
   refusal with a located diagnostic.

**Why it happens:**
Intersection bounds and f-bounds look like independent small features; in this pickler they share machinery with the
riskiest item in the milestone.

**How to avoid:**
- **Sequence the bounds phase AFTER the Row 27 fix** (or after the Row 27 spike at minimum), so the cross-scope
  symbol-sharing decision is made once. If Row 27 is deferred, keep f-bounded method-level self-reference refused.
- Ground-truth dump: real scalac `class C[T <: A & B]` and `def f[T <: Comparable[T]]` on both legs.
- Acceptance test executes a consumer that actually calls a method with an intersection-bounded and an
  f-bounded type parameter.

**Warning signs:**
- Consumer typecheck: "Type argument does not conform to upper bound `A & B`" for an argument that should conform —
  ordering/encoding wrong.
- Method-level f-bound triggers the same `Required: Nothing & C#T`-shaped error as Row 27.

**Phase to address:**
Complex-bounds phase, **sequenced after Row 27**, with method-level f-bounds explicitly in or out based on Row 27's
outcome.

---

## Per-feature "still refuse these sub-cases" lists

The roadmapper should carry these into each feature's success criteria as explicit non-goals.

| Feature | Ships | **Stays refused (diagnosable, not silent)** |
|---|---|---|
| **Default values (FIDELITY-01)** | non-trailing defaults; primary-constructor defaults; `copy()` defaults | abstract-member defaults with no `$default` host; interface `DefaultImpls`-hosted defaults **if** the measurement shows an unstable host; default values whose **expression** references another parameter (kotlinc computes these inside `$default`, fine) vs. whose **type** is unrepresentable (refuse); `@JvmOverloads`-generated Java overloads (ignore, don't double-emit) |
| **Value class (FUTURE-05/06)** | only the sub-cases the ground-truth measurement proves stable — likely: direct monomorphic parameter/return of a single-field value class over a primitive/`String` | value class at a **generic** position; value class at a **nullable** position; value class in `Any`/`Object` position; value class with a non-primitive underlying type; nested/`@JvmInline` over another value class; `kotlin.Result`; unsigned types **if** their box/unbox differs from the general case; any value class whose `-<hash>` mangling the measurement can't reproduce deterministically |
| **Row 27 generic-ctor inference** | `Box(x)` / `new Box(x)` type-arg inference for a single-type-param generic class | multi-type-param partial inference **if** the spike shows it needs per-param sharing; GADT-shaped constructors; inference into a **sealed** generic root **until** re-measured; keep `new Box[T](x)` working as the always-safe path throughout |
| **typealias** | transparent monomorphic alias; transparent generic alias with invariant params | alias cycles (hard refuse); alias to an unrepresentable target (inherit refusal); alias with declaration-site variance **if** transparency measurement shows scalac rejects it; alias to a nested/`inner` type reference |
| **Interface delegation** | single `by` clause forwarding public methods | diamond delegation **if** the measurement shows conflicting forwarders; delegation to a delegate whose type is itself unrepresentable; `by` to a generic interface with variance conflicts; delegation + override where `overriddenSymbols` is ambiguous |
| **inner class** | single-level `inner class` with a correctly-wired outer reference | multi-level nested `inner` (`inner` in `inner`); `inner` in a companion/`object`; `inner` of a generic outer **until** re-measured; anything that would route through the `Either.Left` companion-member path |
| **Complex bounds** | intersection upper bounds `T <: A & B`; class-level f-bounds | method-level f-bounded self-reference **until Row 27 resolved**; bound referencing an unrepresentable type; lower-bound clauses (`T >: X`) if unmeasured |

---

## Row 27 spike recommendation

**Recommendation: SPIKE FIRST — do not commit to the fix without a measurement phase.**

Rationale:
- Row 27's own acceptance-test KDoc and `FEATURE-PARITY.md`'s 2026-08-29 entry both call it "a genuine architectural
  departure from Invariant 1, not a quick patch" and "a materially bigger, riskier version of the ONE narrow
  address-bookkeeping exception 08-06 already added."
- The blast radius is every generic class/data class/sealed root Kettle emits, plus `Mirror` derivation, plus
  cross-version (3.3.8 vs 3.8.4) unpickling stability — the three things the milestone most needs to keep working.
- The fix interacts with Pitfall 7 (method-level f-bounds use the same machinery); resolving the symbol-identity
  model once, deliberately, is cheaper than twice.

**Spike phase deliverables (measurement only, no production pickler change):**
1. Real-scalac ground-truth AST + raw TASTY byte dump of `class Box[T](x: T)` and `class Pair[A, B](a: A, b: B)` on
   **both** 3.3.8 and 3.8.4; confirm the class-tp ↔ constructor-tp `SHAREDtype` address target is structurally
   identical across versions.
2. A throwaway-branch prototype of the cross-`TEMPLATE`/`DEFDEF` address patch, validated by:
   `TastyQueryReadBackTest` on the prototype output; a real `new Box(Circle(1.0))` inference test; the **entire**
   existing acceptance suite on both legs.
3. A written go/no-go with the measured regression list and an estimate of which existing tests need updating.
4. If no-go: document `new Box[T](x)` as the permanent supported form and close Row 27 as "won't fix," keeping the
   PINNED tests as-is.

Only after a "go" verdict does the production fix get its own dedicated phase.

---

## Technical Debt Patterns

| Shortcut | Immediate benefit | Long-term cost | When acceptable |
|---|---|---|---|
| Acceptance test asserts `.compile(...).success` only, no `invokeObjectMethod` | Faster test, no fixture wiring | This is *the* pattern that produced `MODULE$`, FIDELITY-09/10/11, reified & value-class traps — every one typechecked | **Never** for a v1.1 requirement tick |
| Reuse the `nestedClasses` companion-member plumbing for `inner class` | It's already there | Wrong `$outer` semantics → runtime NPE; risk of regressing `Either.Left` | Never — `inner` needs its own branch before that routing |
| Compute the `$default` mask from a suffix length (as the trailing case does) for non-trailing defaults | Reuses existing code | Wrong bit index → silent wrong runtime value, no crash | Never — non-trailing needs a per-overload bit set |
| Map value class → Scala `opaque type` and move on because the consumer compiles | Feature "done" fast | `InvocationTargetException` on first real call (the 2026-08-29 refusal) | Never without javap-measured mangling reproduction |
| Assume 3.8.4 byte shape == 3.3.8 byte shape for a new pickler node | Half the measurement work | Version-fragile TASTY; one CI leg green, one red, intermittently | Only after both legs are dumped and diffed for that specific node |
| Bundle Row 27 fix with another v1.1 feature in one phase | Fewer phases | A regression can't be attributed; rollback takes the other feature with it | Never |
| Extend `DefaultConstructorMarker`/`Object marker` assumption from trailing case to constructor case | One less measurement | `DefaultConstructorMarker` leaks into Scala-visible signature | Never — constructor `$default` uses a different marker type |
| Land a new refusal category without a `REQUIREMENTS.md` / FEATURE-PARITY row | Ships the diagnostic | `UnsupportedConstruct` KDoc requires every category map to a tracked entry; orphan categories rot | Never — the registry contract is explicit |

---

## "Looks Done But Isn't" Checklist

- [ ] **Default values:** compiles for a caller omitting a *middle* argument — but does the field actually hold the
  Kotlin default, or `0`/`null`? Verify with `invokeObjectMethod` asserting the default value.
- [ ] **Default values:** emitted `DEFDEF` / constructor param list — grep the pickled tree for `DefaultConstructorMarker`
  and `int mask`; both must be absent.
- [ ] **Value class:** the emitted method name — does it carry the `-<hash>` suffix javap shows on the real class?
- [ ] **Value class:** passed through a generic function from Scala — `ClassCastException`? (box/unbox missing)
- [ ] **Row 27:** `TastyQueryReadBackTest` on an *unchanged* generic class after the pickler change — identical tree?
- [ ] **Row 27:** 3.3.8 *and* 3.8.4 both unpickle and both infer `new Box(x)` correctly?
- [ ] **Row 27:** `MirrorAcceptanceTest` (generic data class) still green?
- [ ] **Interface delegation:** javap the delegating class — are the forwarders present under the plain name, and are
  they `ACC_SYNTHETIC`? Does Kettle's PUBLIC filter keep or drop them?
- [ ] **Interface delegation:** `invokeObjectMethod` calls a delegated method — real result or `AbstractMethodError`?
- [ ] **inner class:** Scala constructs `o.Inner(...)` and calls a method needing the outer — real value or `NullPointerException`?
- [ ] **inner class:** `NestedClassShapeAcceptanceTest` tag stream unchanged; `ArrowEitherAcceptanceTest` green.
- [ ] **typealias:** consumer `derives` a typeclass *through* the alias — `Mirror` found?
- [ ] **typealias:** self-referential alias — mapper refuses (not hangs)?
- [ ] **Complex bounds:** consumer calls an intersection-bounded method — argument that should conform does?
- [ ] **Every feature:** the closing plan (not an intermediate one) is the only plan that ticks the requirement ID —
  check `REQUIREMENTS.md` after each plan finalizes.
- [ ] **Every feature:** `examples/feature-showcase` and `examples/arrow-showcase` both rebuilt (not just typechecked)
  on both matrix legs.
- [ ] **Every feature:** `out.attribution.runtimeBacking.skipped` (not just `out.kettleWarnings`) asserted in the
  acceptance test — the 2026-08-29 `facadeForwarders` signal-noise bug hid in that gap.

---

## Cross-Cutting Hazards

### Concurrent-Gradle-build hazard (documented 08-05, 08-10)

**What goes wrong:** two full Gradle builds against the same non-worktree checkout concurrently corrupt build state —
a real, repeatedly-observed hazard that shaped v1.0's fully sequential plan execution.

**Prevention for v1.1:**
- Every v1.1 phase's plans execute **strictly sequentially** — no parallel plan execution within a phase, no
  background `./gradlew` while another build runs.
- The known pre-existing flaky **multi-module parallel-test-execution race** (Phase 3 tech debt, unrelated to Kettle's
  code) means a single red test on a first run is retried before being treated as a real failure — but only for that
  known race, not as a blanket "retry until green."
- The Row 27 spike's "run the entire acceptance suite on both legs" tasks are the highest-risk for someone
  parallelizing to save time — call it out in that phase's plan.

### Multi-plan requirements bookkeeping bug (tracked in project memory)

**What goes wrong:** `gsd-executor`'s finalization marked `EMIT-01`/`EMIT-03` complete right after plan 02-01 landed,
though they also depended on 02-04/02-05 (corrected in `6c91891`). The executor ticks a requirement if the current
plan's frontmatter lists that ID, without checking all contributing plans are done.

**Prevention for v1.1:**
- Only a phase's **designated closing plan** may tick that phase's requirement IDs — hold this for every multi-plan
  v1.1 phase (Row 27 fix, default values, value class are all likely multi-plan: measurement plan + implementation
  plan(s) + closing acceptance plan).
- After **each** plan finalizes, diff `REQUIREMENTS.md` checkbox state against which plans actually implement each
  requirement's full literal text. Do not trust the executor's own marking.
- The measurement/ground-truth plan for each feature must **not** carry the feature's requirement ID in its
  `requirements-completed` frontmatter — only the closing plan does.

### Regression-guard list (must stay green, both matrix legs, every v1.1 phase close)

| Guard | Why it's at risk |
|---|---|
| `examples/arrow-showcase` (real Gradle jar + `scala-cli` consumer) | Value class (Arrow `NonEmptyList`/`NonEmptySet` — 111 refused decls), Row 27 (Arrow generic types), bounds (Arrow `<V, U : V, R>`) |
| `examples/feature-showcase` (rebuilt, not typechecked) | Every feature — this is where Row 27 and the `facadeForwarders` bug were found |
| `NestedClassShapeAcceptanceTest` + `NESTED_CLASS_TYPEDEF_TAGS` | `inner class` phase reuses adjacent plumbing |
| `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`, `NestedSubtypeAcceptanceTest` | `Either.Left`/`Ior.Both` companion-member nesting vs. `inner` |
| `MirrorAcceptanceTest` (generic + nested sealed) | Row 27 symbol-identity change |
| `TastyQueryReadBackTest`, all `*GroundTruthTest` | Any pickler-node change |
| Full downstream gate: 867+ tests, 5 modules, `--rerun-tasks` on `-PscalaTestVersion=3.8.4` **and** `3.3.8` | Row 27 especially — cross-version unpickle stability |
| `DefaultArgumentAcceptanceTest` extended `Box` fixture (multi-spec-kind sidecar) | Default-values phase touches `Scala3TastyEmitter.writeTo` sidecar naming again |
| Both CI matrix legs pass **independently** (not "3.8.4 green, assume 3.3.8") | New pickler nodes are version-fragile |

---

## Pitfall-to-Phase Mapping

| Pitfall | Prevention phase | Verification |
|---|---|---|
| 1 — Row 27 invariant violation / generic-class regression | **Row 27 Spike** (measurement only), then a dedicated Row 27 Fix phase | Spike go/no-go doc; full acceptance suite both legs; `TastyQueryReadBackTest` on unchanged generics; `MirrorAcceptanceTest` green |
| 2 — value-class runtime trap | Value-class phase, ground-truth task 1 | javap mangling reproduction; `invokeObjectMethod` round trip both legs; refusal list for unproven sub-cases |
| 3 — `$default` bitmask / `DefaultConstructorMarker` leak | Default-values phase, extended `DefaultArgumentGroundTruthTest` task 1 | pickled-tree grep for `mask`/`Marker`; `invokeObjectMethod` omitting a middle arg asserts the real default |
| 4 — delegation forwarders dropped/mislabelled | Interface-delegation phase, javap measurement task 1 | `invokeObjectMethod` on a delegated method; diamond + override cases; filter-policy documented |
| 5 — `inner class` `$outer` NPE / `Either.Left` regression | `inner class` phase | `invokeObjectMethod` uses the outer instance; `NestedClassShapeAcceptanceTest` + Arrow tests unchanged |
| 6 — typealias identity / cycles | `typealias` phase, transparency ground-truth task 1 | consumer `derives` + pattern-match through alias, executed; cycle refusal test |
| 7 — complex bounds / f-bound symbol sharing | Complex-bounds phase, **sequenced after Row 27** | executed consumer with intersection + f-bounded method; method-level f-bound in/out decided by Row 27 outcome |
| Concurrent-build hazard | Every phase's plan structure | plans marked sequential; no background builds |
| Requirements bookkeeping | Every multi-plan phase | closing-plan-only ticks; `REQUIREMENTS.md` diffed after each plan |
| Regression of Arrow / feature showcase | Every phase close | both examples rebuilt (not typechecked) both legs |

---

## Recommended phase ordering (pitfall-driven)

1. **Row 27 Spike** (measurement + throwaway prototype + go/no-go) — highest risk, blocks the f-bound decision.
2. **Retroactive formalization** of the 2026-08-29 gap-closure work (FIDELITY-02..06, FUTURE-07/10/11, mutable `var`)
   as tracked v1.1 requirements — pure bookkeeping, zero code risk, good warm-up, establishes the requirements file.
3. **typealias** — cheapest new construct *if* transparency measurement confirms a plain `TYPEDEF`; independent of the
   pickler-identity work.
4. **inner class** + **interface delegation** — both are measurement-then-implement, both have clear regression guards,
   moderate risk; can be one phase or two.
5. **Default values (full)** — self-contained ABI work, one prior bug already found, well-understood pattern.
6. **Row 27 Fix** (only if spike says "go") — dedicated, single-feature, full-suite-gated phase.
7. **Complex bounds** — last, so the f-bound symbol-sharing decision inherits Row 27's resolved model.
8. **Value class (FUTURE-05/06)** — highest "typechecks but throws" risk of the new features; do it when the team has
   the most measurement discipline loaded, with the largest refusal list, late enough that a partial ship is
   acceptable.

**Ordering rationale:** front-load the one architectural risk (Row 27) as a *spike* so its outcome informs bounds;
do the zero-risk bookkeeping early to stand up the requirements file; cluster the measurement-then-implement new
constructs in the middle; keep the two features most likely to ship *partial* (Row 27 fix, value class) positioned so
a "refuse more sub-cases" outcome is still a milestone success.

---

## Sources

- `.planning/PROJECT.md` — evidentiary discipline, concurrent-build hazard, Key Decisions, multi-plan bookkeeping
  discipline (HIGH)
- `.planning/FEATURE-PARITY.md` — rows 8/26/27, Extended Fidelity table, the full 2026-08-29 dated footer entries
  describing bugs found *during* verification (HIGH)
- `.planning/milestones/v1.0-MILESTONE-AUDIT.md` — parameterized-enum-case typecheck-only debt, flaky parallel-test
  race (HIGH)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — Invariant 1 KDoc, the 08-06
  address-bookkeeping exception, `constructorLevelTypeParam` / `selfAwareConstructorLevelTypeParam` (HIGH)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt` — `$default`
  ABI (`int mask, Object marker`), abstract-member skip path (HIGH)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — PUBLIC-only filter, nested-class
  companion-member routing (line ~197), `mapFunction` default-overload scoping (line ~807), `mapTypeParam` /
  `MULTIPLE_UPPER_BOUNDS` (line ~1110) (HIGH)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — `isValueClass` refusal, `unrepresentableReason`
  (HIGH)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — `UnsupportedConstruct` registry
  (`TYPE_ALIAS`, `MULTIPLE_UPPER_BOUNDS`, `NESTED_CLASS`, `VALUE_CLASS`, `DEFAULT_ARGUMENT`), registry contract (HIGH)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt` — Row 27
  measured root cause, PINNED tests (HIGH)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` — value-class ABI measurement,
  mangling suffix, `constructor-impl` (HIGH)
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — `isValue` early return,
  `isFakeOverride` filter, `IrTypeAlias` dropped (line ~129), `$default` synthetic note (line ~516) (HIGH)
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` — the tier-3 harness: `compile` (typecheck) vs
  `invokeObjectMethod` (execute), isolated classloader, matrix-leg version property (HIGH)
- Project memory: `feedback_tdd_approach.md` (tests-first preference), `project_kettle_requirements_bug.md`
  (multi-plan tick bug) (HIGH)

---
*Pitfalls research for: Kettle v1.1 Extended Kotlin Fidelity*
*Researched: 2026-08-29*
