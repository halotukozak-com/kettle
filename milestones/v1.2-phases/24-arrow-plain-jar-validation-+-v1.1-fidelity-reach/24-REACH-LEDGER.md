# 24-REACH-LEDGER — CPARITY-06 per-construct ship / skip / refuse record

**Date:** 2026-09-06
**Plans:** 24-05 (XS-S batch) + 24-06 (M batch). This file is the running per-construct outcome record
the closing plan (24-07) folds into `24-GATE-EVIDENCE.md` and `.planning/FEATURE-PARITY.md`'s
"Consumer-Side (v1.2)" section. **It ticks nothing** — `.planning/REQUIREMENTS.md` is untouched by 24-05
and 24-06; CPARITY-06 is ticked only by 24-07 after all four ROADMAP criteria hold.

CPARITY-06's own text: *"the v1.1 fidelity surface … is layered onto the consumer path additively as reach
allows; anything not reached stays a located skip-with-warning with a Java-interop fallback, never a silent
gap — a 'refuse more, ship less' close is an acceptable milestone outcome."*

**Outcome vocabulary**
- **SHIPPED** — a real Scala 3 consumer compiles `-Werror` and a real JVM EXECUTES a concrete value,
  through the REAL `kettle-consumer` `DerivedJarAssembler`, on BOTH matrix legs (3.3.8 + 3.8.4).
- **LOCATED SKIP** — the front-end / frozen shared mapper recorded a LOCATED diagnostic (every
  `KSourceLocation` names a real `.kt` file) AND the un-derived plain jar still carries the class for
  Java-interop — never a silent gap.
- **REFUSED** — a known, pre-existing v1 representability limit; a located diagnostic OR (absent one on the
  metadata path) a consumer compile that fails LOUDLY. NOT fixed this milestone (ROADMAP v1.2 cross-cutting
  rule: pre-existing pickler gaps are asserted, not fixed).

All rung-3 evidence is the plain-kotlinc `reachFixture` jar (`kettle.reach.*`, `ReachSurface.kt` +
`InnerAndValue.kt`, NO `dev.kettle` — `ReachFixtureHygieneTest`), consumed headless through the production
assembler by `FidelityReachProofTest` / `InnerClassConsumerProofTest` / `ValueClassConsumerProofTest`, with
IR-oracle normalized-`KModule` differential equivalence by `FidelityReachDifferentialTest` /
`InnerClassDifferentialTest` (`kettle-compiler-plugin/src/test`).

---

## The v1.1 fidelity constructs

| # | Construct (v1.1 req) | Outcome | Evidence — test · executed value / verbatim located diagnostic | Plan |
|---|---|---|---|---|
| 1 | **Nullable types / nullable-primitive boxing** (FIDELITY-03) | **SHIPPED** both legs | `FidelityReachProofTest`: `new NullableHolder("abc", null)` → `h.name.length + (if h.count == null 0 else h.count.intValue)` = **3**; `firstNonBlank(null, "y")` = **"y"** (nullable ref param + nullable ref return); `h.count` is `null` and `.intValue`-callable (boxed `java.lang.Integer`) | 24-05 |
| 2 | **Class-member operators** (`operator fun plus`) (FIDELITY-02) | **SHIPPED** both legs | `FidelityReachProofTest`: `(Vec(1,1) + Vec(2,2)).x` = **3** — symbolic `+`, `OPERATOR_ALIAS` fires from a metadata-sourced `KModule` (Phase 22 had only proven the *extension* form) | 24-05 |
| 3 | **Delegated & mutable properties** (FIDELITY-04) | **SHIPPED** both legs | `FidelityReachProofTest`: `Config` — read `label` (`by lazy`) = `"L1"`, `c.level_=(9)` (mutable `var` setter), read back → **"L1\|9"** | 24-05 |
| 4 | **Companion factory methods** (FIDELITY-05) | **SHIPPED** both legs | `FidelityReachProofTest`: `Widget(5).id + Widget.blank().id` = **5** — companion `operator fun invoke` → `apply` alias + plain companion factory + `MODULE$` backing | 24-05 |
| 5 | **Default arguments** (DEFARG / FIDELITY-01) | **SHIPPED** both legs (shipped omission set); **2 residual call shapes REFUSED** (located) | `FidelityReachProofTest`: `new Prefs()` / `new Prefs("light")` / `new Prefs("light", 20)` → **"dark/14/false\|light/14/false\|light/20/false"**; `Prefs("dark",14,false).copy(theme="light")` + `.copy(fontSize=99, compact=true)` → **"light/14/false\|dark/99/true"**; `greet("K")` + `greet("K", loud=true)` → **"Hello, K\|HELLO, K"**. REFUSED (14-DEFARG-VERDICT.md v1.1 scoping, matches the IR path): companion-`apply` + arbitrary-subset omission `Prefs(fontSize = 20)` (loud consumer-compile failure: *"missing argument for parameter theme of method apply"*); nested-class defaulted ctor params `DefaultsOuter.Nested` (full-arity ships, omitting call fails to compile — the frozen mapper synthesizes no reduced-arity overload inside a nested template) | 24-05 |
| 6 | **`typealias`** (TYPEALIAS-01/02) | **SHIPPED** both legs (monomorphic) | `FidelityReachProofTest`: `greetByName("K"): String` then `.length` = **4** (alias transparent where `String` expected); alias-to-nested-type `typealias LeafAlias = Tree.Leaf` — `val leaf: LeafAlias = new Tree.Leaf(7)` pattern-matches as `Tree.Leaf`; `classify(leaf) + classify(branch)*10` = **21** (routes through the 24-01 `classifierRef` dot-vs-`$` fix). Generic typealias stays refused (needs type-lambda TASTY, same as the IR path) | 24-05 |
| 7 | **Interface delegation** (`class S : Repo by backing`) (DELEG-01) | **SHIPPED** both legs, zero front-end code; **generic-supertype case REFUSED** (located) | `FidelityReachProofTest`: `new CachingRepo(new InMemory).get("hello")` = **5** — zero runtime-backing skips, zero mapper refusals; one benign located `MemberKind.DELEGATION` forwarder drop (`get`, recovered through the `Repo` supertype). REFUSED: generic-supertype delegation `class IntRepo : GRepo<Int> by g` — consumer compile fails loudly `Could not read definition class IntRepo … scala.MatchError: 162` (the pre-existing `APPLIEDtpt`/162 pickler gap; see row 10) | 24-05 |
| 8 | **Inner classes** (INNER-01) | **SHIPPED** both legs (single-level, non-generic outer); **generic-outer case LOCATED SKIP** | `InnerClassConsumerProofTest`: `val o = new Outer("x"); new Outer.Inner(o, 5).describe()` = **"x:5"** (reads BOTH outer `tag` + inner `n` — the folded `$outer` param, Option B); identity control `new Outer.Inner(a,1)` / `(b,2)` → **"a:1\|b:2"** (distinct outers). `InnerClassDifferentialTest`: the metadata front-end's `$outer` synthesis (`MetadataClassExtractor.OUTER_BASE_NAME` / `isOuterGeneric` — **first fixture exercise ever**, "fully general but UNTESTED" per its own KDoc) produces a normalized `KModule` **byte-identical** to the Phase-13 IR oracle for `Outer.Inner`. LOCATED SKIP: `inner class` of a generic outer (`GenericOuter.View`, `isOuterGeneric`) — frozen mapper `INNER_CLASS` diagnostic `kettle.reach.View: "an inner class of a generic outer captures the outer's type parameters, which Kettle does not represent; only a single-level inner class of a non-generic outer is supported" [at InnerAndValue.kt]`; Java-interop fallback `GenericOuter$View.class` present. Both paths carry `isOuterGeneric=true` (refused either way — 13-INNER-VERDICT.md) | 24-06 |
| 9 | **`@JvmInline value class` + unsigned primitives** (VALCLASS-01/02, FUTURE-05/06) | **SHIPPED** both legs (top-level-`fun` slice); **every deeper shape REFUSED** (located FUTURE-05) | `ValueClassConsumerProofTest`: `render(mint(42L))` = **"user-42"** (top-level fun taking + returning `@JvmInline value class UserId(val raw: Long)` — erases everywhere to `Long`); `slugify("Hello")` = **"hello"** (`Slug(val text: String)` — erases to `String`); `twice(21)` = **42** (`kotlin.UInt` rides the same erase+mangle, RAW round-trip only — unsigned-correct arithmetic permanently out of scope). The value-class DECLARATIONS (`UserId` / `Slug`) are skipped by the front-end's out-of-scope guard, now **LOCATED** at `InnerAndValue.kt` (24-06 front-end fix — see below), mirroring `IrModuleExtractor`'s own value-class early-return. REFUSED with the located `FUTURE-05` diagnostic: value class in generic position — `function InnerAndValue.idCount: kettle.reach.UserId is a @JvmInline value class; its real compiled ABI (a private/synthetic constructor, parameter-position name mangling) is not representable [at InnerAndValue.kt] [@JvmInline value class; tracked as FUTURE-05]`. (Also still refused, unchanged from v1.1: nullable / `Any` / type-param position, non-primitive underlying, nested value class, interface-impl value class, `kotlin.Result`, class-member/property/ctor-param positions.) | 24-06 |
| 10 | **Generic-constructor type inference** (GENINFER-02) | **SHIPPED** in v1.1 (Phase 16, front-end-agnostic); the `class X : Interface<Concrete>` `APPLIEDtpt`/162 residual is **REFUSED** — asserted, NOT fixed | `ValueClassConsumerProofTest`: `class AppliedIntRepo(private val n: Int) : GRepo<Int>` — an applied class-path mixin parent — the consumer compile fails LOUDLY with `scala.MatchError: 162` (`Scala3TreePickler` writes `APPLIEDtpt`/162 inside-out for ANY `class X : SomeInterface<Concrete>`, a latent pre-existing pickler gap — FEATURE-PARITY row 27, 16-04-SUMMARY.md). Kept refused per the ROADMAP v1.2 cross-cutting rule. **Finding:** the plan's literal fixture `class Wrapper : Comparable<Wrapper>` does NOT reproduce the gap on the metadata path — `kotlin/Comparable` is a compiler built-in with no `.class` file, so the supertype partition drops it and `Wrapper` maps as a plain class; a USER generic interface (`GRepo<T>`) was substituted | 24-06 |

---

## The two carried-forward items

| Item | Outcome | Detail | Plan |
|---|---|---|---|
| **`MetadataTypeMapper.classifierRef` dot-vs-`$` gap** | **SHIPPED / CLOSED** | The raw dot-joined metadata `ClassName` for a nested classifier (`Tree.Leaf`, Arrow's `Either.Left` / `Ior.Both`) now goes through `ClassName.toAsmInternalName()` (`.` → `$`) at the resolve call site — the identical normalization `MetadataClassExtractor` already applies at its own three resolve sites (`toAsmInternalName` promoted `private` → `internal`). Zero spurious "unresolved classifier" diagnostic; a nested value-class-typed reference now resolves `isValueClass` / `valueClassUnderlying` correctly. `kettle-metadata-frontend/src/main` only — NOT a pickler-boundary change. Proven by `ClassifierRefNormalizationTest` + the `LeafAlias = Tree.Leaf` reach proof (24-05) + the real Arrow `Either`/`Ior` sealed surface (24-02) | 24-01 |
| **EXTRACT-02 `PermittedSubclasses`** | **STILL-DEFERRED** (measured reason) | The real published `arrow-core-jvm-2.2.3.jar` is **Java 8 bytecode (class major 52)** — it carries **no `PermittedSubclasses` attribute anywhere** (JEP 409 sealing is emitted only at `-jvm-target 17+`); Kotlin `sealed` at target 8 lives entirely in `@Metadata`. The Phase-21 consumer-path sealed fixture has no `object` subclass. **No CVALID-01 or v1.1-reach construct forces the assembler to consume/patch `PermittedSubclasses`.** `AsmClassFacts.permittedSubclassesOf` stays captured-but-unconsumed. Per 24-RESEARCH §6: do **NOT** build a bespoke jvm-21-sealed-`object` fixture solely to close it — a sealed hierarchy with an `object` subclass is a v1.0 construct (CPARITY-03, already Validated for the plain-class case), not a v1.1 reach item; cleanly deferrable | 24-02..06 (measured) |

---

## The nested-plain-class `val`-accessor gap (24-04 → 24-05 → 24-06)

A plain **nested** class's `val` accessor is emitted by Kettle TASTY as `name()` where kotlinc's real
bytecode emits `getName()`. **Top-level `val` accessors are unaffected** (`getName()` — proven across every
`ReachSurface.kt` top-level construct); data-class `componentN` extraction is unaffected (proven by the
`Tree.Leaf` / `Node.A` sealed pattern matches). The gap is **nested-plain-class-`val`-specific**.

**24-06 assessment (this plan owns the inner/nested paths):** the gap is **NOT a
`kettle-metadata-frontend/src/main` population gap** — the front-end's `MetadataMemberExtractor` extracts
the nested property faithfully; the `name()` vs `getName()` choice is a **shared-mapper/emitter accessor-name
synthesis decision for nested classes**, which is FROZEN this phase (no pre-blessed exception). It is
therefore a **LOCATED, narrow, documented v1.1-boundary limitation**, not a construct verdict:

- **Inner classes SHIP** — `Outer.Inner.describe()` is a *method* call; the identity control reads outer +
  inner state through `describe()`, never a `val` field read (`InnerClassConsumerProofTest`).
- **The 24-05 constructs that touch it** (`Tree.Leaf(val n)`, `DefaultsOuter.Nested(val v, val w)`) ship
  their verdicts via *structural* use (pattern match, construction + `getClass.getName`), never a nested
  `val` read — no verdict changed.

Recorded, not closed. Closing it is a shared-mapper/emitter change → v1.3 / a future fidelity pass.

---

## Verdict for CPARITY-06

**"Refuse more, ship less" — landed exactly where 24-RESEARCH #7 predicted (after inner classes / a partial
value class), and pre-blessed.**

- **SHIPPED in full, both legs:** nullable types, class-member operators, delegated & mutable properties,
  companion factories, default arguments (the shipped omission set), monomorphic `typealias` (incl.
  alias-to-nested-type), interface delegation, **single-level inner classes of a non-generic outer**, the
  **`@JvmInline value class` top-level-`fun` slice** (primitive + `String` underlying), **unsigned
  primitives** — 10 of the 10 v1.1 construct groups have a shipped slice.
- **LOCATED SKIP (skip-with-warning + Java-interop fallback):** inner class of a generic outer
  (`isOuterGeneric`).
- **REFUSED (pre-existing, kept, matches the IR path):** generic `typealias`; generic-supertype interface
  delegation and any `class X : Interface<Concrete>` (`APPLIEDtpt`/162); companion-`apply` arbitrary-subset
  default omission; nested-class default arguments; every value-class shape outside the top-level-`fun`
  slice (`FUTURE-05`).
- **CLOSED:** the `classifierRef` dot-vs-`$` gap (24-01).
- **STILL-DEFERRED with a measured reason:** EXTRACT-02 `PermittedSubclasses` (real Arrow is Java 8 — no
  attribute exists; nothing in scope forces it).

**Production-code boundary:** `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-consumer`
`src/main` byte-unchanged across 24-05 + 24-06. The only `src/main` change in either plan is
`kettle-metadata-frontend` (in scope): 24-01's `classifierRef` normalization + `toAsmInternalName`
promotion, and 24-06's one-line fix locating the value-class/annotation-class declaration skip at its own
`SourceFile` (it was the last unlocated front-end diagnostic — "never a silent/unlocated gap"). No mapper /
pickler / emitter spec-population was surfaced — the shipped v1.1 runtime-backing logic fires from a
metadata-sourced `KModule` unchanged for every SHIPPED construct.
