# Phase 62: Value-Class Deep-Cut - Research

**Researched:** 2026-09-29
**Domain:** `kettle-compiler-plugin/IrModuleExtractor.kt` + `kettle-metadata-frontend/MetadataClassExtractor.kt`
(extraction), `kettle-mapper/Scala3TypeMapping.kt` + `KotlinToScala3Mapper.kt` (representability/derivation),
`kettle-tasty-emitter/Scala3TreePickler.kt` + `classfile/*RuntimeBacking.kt` (pickling + post-compile
bytecode patching), and `kettle-runtime` (the v1.7 suspend-facade ABI, for VALCLASS-05 only).
**Confidence:** HIGH for the core "no existing mechanism, real class-derivation required" finding and for
every real-kotlinc-measured ABI fact below (all freshly `javap`-measured this session against the project's
own pinned Kotlin 2.4.0 compiler, not inferred from training data or re-read from prior docs). MEDIUM for
the exact TASTY/pickler encoding strategy (a genuine open design choice — see "Open Questions") and for the
precise wave-split/sizing call (a judgment call this document makes explicit, not a measurement).

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

This is a compiler-internals correctness phase, same mold as Phase 59/60/61 — no founder-level product
ambiguity. But this session's own pre-research investigation found the ROADMAP's own goal-line framing
("extend the VALCLASS-01/02 mechanism") likely undersells the real scope, mirroring the exact pattern
already found and corrected for Phase 61's INNER-02. **Research must confirm or correct this before
planning proceeds.**

#### VALCLASS-01/02's mechanism cannot simply be "extended" — it structurally excludes every VALCLASS-03/04 shape today

Directly confirmed this session (2026-09-29), reading current code:

- `IrModuleExtractor.extractClass` (~L205-217) EXCLUDES every `@JvmInline value class` DECLARATION from
  extraction entirely (`!irClass.isValue` in its own `assume(...)` guard). Its own comment states the reason
  plainly: **"Kettle never models a value class's unboxed representation in `KClassDecl`/
  `KotlinToScala3Mapper`."** There is no real derived class for a value class anywhere in this codebase
  today — not a refused one, an ABSENT one.
- `Scala3TypeMapping.tableStakesValueClassUnderlying` (the VALCLASS-01/02 mechanism) only fires for a
  DIRECT (non-nested, non-nullable, non-`Any`) parameter/return-type reference, and only when the
  underlying type is a primitive or `String` (`VALUE_CLASS_UNDERLYING_ALLOWLIST`) with no extra supertype.
  It erases the reference to the underlying type at the call site with kotlinc's own mangled-name
  convention — the value class itself is never given a real Scala-side identity.
- Every OTHER value-class shape (generic position, nullable, `Any` position, nested, non-primitive
  underlying, ANY interface implementation) hits a blanket refuse in
  `Scala3TypeMapping.unrepresentableConstruct`/`unrepresentableReason` (`ref.isValueClass -> refuse`).

**Why this matters for scope**: `List<UserId>` (a value class in generic position) and
`kotlin.time.Duration : Comparable<Duration>` (interface implementation) BOTH require the value class to
exist as a real, nominally-addressable Scala-side type — you cannot erase `UserId` to its underlying
`String` inside `List<UserId>` (the list's own element type would silently become `List[String]`, losing
the distinction entirely) and you cannot implement `Comparable<Duration>` without `Duration` existing as a
real type to be the interface's own type argument. The erase-to-underlying trick that makes VALCLASS-01/02
work is fundamentally position-limited by construction, not merely narrow-by-policy — it cannot be
generalized by loosening a filter. VALCLASS-03/04 require building a genuinely new representational
capability: deriving a value class as a real Scala-side class matching kotlinc's actual compiled ABI
(private/synthetic constructor, a static `constructor-impl` factory returning the unboxed underlying value,
kotlinc's own undocumented parameter-position name-mangling for any function taking the value class
directly) — not extending the existing erase-to-underlying allowlist.

**Research's job**: confirm this reading against real kotlinc/scalac ground truth (get a real compiled
`@JvmInline value class` — including an interface-implementing one like a hand-written `Duration`-shaped
fixture — and `javap` its actual ABI), and determine concretely what deriving a real value-class
representation requires across the pipeline: `IrModuleExtractor`/`MetadataClassExtractor` (would need to
stop excluding `isValue` classes and instead extract a genuine, ABI-matching declaration),
`KotlinToScala3Mapper.kt`, and `Scala3TreePickler.kt`/`JvmDescriptors.kt` (the mangled-name convention and
box/unbox call shapes). Do not assume "extend VALCLASS-01/02" is sufficient framing — replace it with what
the ground truth actually requires.

**RESULT (this research, 2026-09-29): fully CONFIRMED, and independently RE-CONFIRMED with fresh,
`javap`-measured ground truth against the project's own real, pinned kotlinc 2.4.0 compiler** (see
"Architecture Patterns"). Not merely re-derived from the already-correct code reading above — this session
compiled and disassembled five real fixtures (`Meters : Comparable<Meters>` over `Double`, `UserId` over
`String` used inside `List<UserId>`, a two-level nested value class, `kotlin.time.Duration` itself pulled
directly from the real `kotlin-stdlib:2.4.0` jar, and three `suspend fun … : Result<T>` shapes) and found
the real ABI is, if anything, MORE demanding than CONTEXT.md's own reading anticipated: a nullable or
`Any`-typed value-class PARAMETER position is *also* name-mangled (not just generic/interface positions),
and `kotlin.Result`'s real suspend-CPS interaction is a genuine, previously-unmeasured ABI collision (see
VALCLASS-05 below), not just a "needs its own fixture" caution.

#### `kotlin.Result` — treat as its own fixture, per Pitfall 8, not folded into the general deep-cut mechanism

`.planning/research/PITFALLS.md` § Pitfall 8 ("Value-class deep-cut — `kotlin.Result` is compiler magic,
not an ordinary value class") is directly on point and must be read in full before planning. Its core
warning: `kotlin.Result<T>` LOOKS like just another interface-implementing/non-primitive-underlying value
class (so the ROADMAP backlog groups it alongside VALCLASS-03/04), but its real *usage* surface (suspend-call
outcome type, `runCatching`, `getOrThrow`) is far more special-cased in real Kotlin than a typical
user-defined value class, and it can collide with this project's ALREADY-SHIPPED v1.7 suspend-facade ABI
(`Continuation[T]`/`Future.fromSuspend`'s own `T | COROUTINE_SUSPENDED` union-return convention — a
DIFFERENT mechanism from `Result`'s own success/failure encoding). `VALCLASS-05`'s own requirement text
already names this interaction explicitly. Pitfall 8's prescribed approach: a dedicated
`suspend fun f(): Result<T>` fixture, tested against the real suspend-facade mechanism, sequenced as its
own plan within this phase rather than one more row in a generic fixture table.

**RESULT (this research, 2026-09-29): CONFIRMED and SHARPENED into a concrete, root-caused ABI collision**,
not just a risk to test for — see "VALCLASS-05: `kotlin.Result` is a genuinely separate, harder problem"
under "Architecture Patterns". This is real, new `kettle-runtime` engineering (a dedicated
`Continuation`/forwarder variant), not a mapper/pickler change plus a fixture.

### Claude's Discretion
- Whether VALCLASS-03 (generic/nullable/Any/nested) and VALCLASS-04 (interface implementation) end up as
  one combined "derive a real value-class representation" plan or two, once research clarifies the real
  ABI requirements. **This research's own finding (see "Summary"): they share ONE root cause and ONE fix
  mechanism — real class derivation plus box/unbox-aware forwarding — and should be planned as a SINGLE
  underlying capability, even if split into multiple waves for risk management.**
- Exact new fixture/test shapes, following this project's own ground-truth-first methodology.
- Whether the full real-value-class-derivation capability is reachable within this phase's own budget, or
  should itself be split — flag honestly rather than force a fix that only covers the ROADMAP's one named
  example (`kotlin.time.Duration`) while leaving the general shape broken (this milestone's own recurring
  failure mode, per Pitfall 6/12/8 all). **This research's own verdict: LARGER than Phase 60's pickler work,
  likely NOT closeable in a single phase at this project's established rigor — see "Size and Risk
  Assessment".**

### Deferred Ideas (OUT OF SCOPE)

None new — if research confirms the full real-value-class-derivation capability is larger than one phase's
budget, Claude's Discretion above already covers splitting it; that is a planning-time call, not a deferred
idea to record here.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| VALCLASS-03 | A value class in generic/nullable/`Any` position, with a non-primitive underlying type, or nested inside another value class, is supported rather than refused with a located diagnostic. | "Architecture Patterns" gives real, `javap`-measured ABI ground truth for ALL FOUR named sub-shapes (generic-position boxing via `List<UserId>`, nullable-position boxing+mangling via `Meters?`, `Any`-position boxing, and a two-level nested value class's FULLY-erased-to-primitive field) and the concrete derivation design each needs. The nested-at-a-direct-position sub-shape is separately shown to be a CHEAP, low-risk extension of the existing erase mechanism — see "The one cheap win: nested value class at a direct position". |
| VALCLASS-04 | A value class implementing an interface (e.g. `Comparable<T>`, matching real `kotlin.time.Duration`) works correctly end-to-end on a real JVM. | "Architecture Patterns" measures `kotlin.time.Duration`'s REAL compiled ABI directly from the real `kotlin-stdlib:2.4.0` jar (confirming it is structurally identical in shape to a hand-built `Meters : Comparable<Meters>` fixture) and shows the interface-DISPATCH half is CHEAP (reuses A1FIX-01's already-shipped `classParentApply` plus a real kotlinc-emitted bridge method, zero new pickler work) — the hard, shared part is the SAME real-class-derivation VALCLASS-03 needs. |
| VALCLASS-05 | `kotlin.Result` is supported as a value-class parameter/return position, including its interaction with v1.7's suspend-facade ABI (`Continuation[T]`/`Future.fromSuspend`). | "VALCLASS-05" section root-causes a REAL, previously unmeasured ABI collision between a `Result<T>`-returning suspend function's compiled CPS protocol and `FutureContinuation.resumeWith`'s existing `Result.Failure` special-case, via a fresh `javap` of three real compiled suspend functions, and gives a concrete fix shape (a dedicated `Continuation` variant, not a reuse of `Future.fromSuspend`). |
</phase_requirements>

## Summary

CONTEXT.md's own pre-research finding is not just confirmed but SHARPENED by fresh, real ground truth this
session obtained directly (real kotlinc 2.4.0 — the project's own pinned compiler version, pulled from
`~/.m2` — compiling five hand-built fixtures, plus a direct `javap` of the REAL `kotlin.time.Duration` and
`kotlin.Result` classes from the real, project-pinned `kotlin-stdlib:2.4.0` jar; see "Sources" for exact
commands). **There is no existing mechanism to "extend." VALCLASS-03 and VALCLASS-04 share ONE real,
unbuilt capability — deriving a value class as a genuine, nominally-addressable Scala-side class whose
member ABI matches kotlinc's real compiled shape, plus a NEW box/unbox-insertion capability at every call
boundary where that derived class is used — and VALCLASS-05 is a SEPARATE, harder problem with its own
newly-discovered ABI collision against already-shipped `kettle-runtime` code.**

**The core measured fact.** A `@JvmInline value class`'s real compiled ABI has a private, synthetic-feeling
(but JVM-`private`, not `ACC_SYNTHETIC`) constructor; a public static `constructor-impl` factory that
returns the UNBOXED underlying value (identity for a reference-typed underlying, e.g. `String`/`Any?`); a
public static `box-impl` factory that ACTUALLY ALLOCATES a real instance (`new` + `<init>`) when a boxed
representation is needed; and a public instance `unbox-impl` to get back to the raw underlying. **Which of
these two representations (raw underlying vs. boxed instance) a given position uses is determined ENTIRELY
by JVM erasure rules Kettle does not control**: a DIRECT, non-nullable parameter or return position always
uses the raw underlying (VALCLASS-01/02's existing table-stakes shape) — but a **nullable** position, an
**`Any`-typed** position, and a **generic-type-argument** position ALL use the BOXED, nominally-typed
representation instead (measured directly: `fun maybe(x: Double?): Meters?` returns descriptor
`Lvp/Meters;` via `box-impl`, not the raw double; `fun show(m: Meters?): String`'s parameter descriptor is
ALSO `Lvp/Meters;`, name-mangled; `val anyBox: Any = Meters(1.0)` stores via `box-impl`; and
`fun idsOf(): List<UserId>` compiles to `java.util.List<vc.UserId>` — a REAL `.class`-backed generic
signature, with REAL boxed `vc.UserId` instances inside the list, not `java.util.List<String>`). **This
means representing ANY of VALCLASS-03/04's named shapes requires the value class to exist as a real Scala-
visible class with a real box/unbox protocol — the SAME derivation, regardless of which of the four
(generic/nullable/Any/interface) positions triggers it.** This directly answers CONTEXT.md's own Claude's-
Discretion question: VALCLASS-03 and VALCLASS-04 are ONE capability, not two, and should be planned as such
(even if split into multiple waves for risk containment — see "Size and Risk Assessment").

**A real, structurally-identical example already exists on the real classpath: `kotlin.time.Duration`
itself.** `javap`-disassembling the REAL `kotlin.time.Duration.class` from the project-pinned
`kotlin-stdlib:2.4.0` jar (not a synthetic fixture) confirms it has the IDENTICAL ABI shape as this
session's own hand-built `Meters : Comparable<Meters>` fixture — `private kotlin.time.Duration(long)`, a
public static `constructor-impl(long): long`, `box-impl(long): Duration`, `unbox-impl(): long`, a mangled
instance `compareTo-LRDsOJo(long): int` PLUS a real, already-kotlinc-emitted bridge
`public int compareTo(java.lang.Object)` (`ACC_BRIDGE, ACC_SYNTHETIC`) that unboxes and dispatches to the
mangled method. This directly confirms ROADMAP's named target is a real, in-scope instance of the general
shape, not a special case needing its own bespoke handling — and separately confirms that VALCLASS-04's own
interface-DISPATCH half is CHEAP once the class is derivable: the bridge method already exists in real
compiled bytecode and dotc's own, already-proven Java/Scala interop erasure rules (the same mechanism every
`java.lang.Comparable`-implementing real Java/Kotlin class already relies on from Scala today) route a
direct `.compareTo(...)` call straight to it, with ZERO new pickler work, PROVIDED `Scala3TreePickler`'s
already-shipped A1FIX-01 `classParentApply` mechanism declares the parent correctly — which it already does.

**The real, hard, genuinely-new work is representability plus box/unbox-aware call generation — the SAME
category of problem this codebase has already solved once, for a DIFFERENT trigger, via the
`RuntimeBackingSpec`/`*RuntimeBacking.kt` post-compile bytecode-patching machinery** (`CaseClassRuntimeBacking`
already synthesizes a companion `apply` factory forwarding into a real root class's constructor, and
`DefaultForwarderRuntimeBacking`/`OperatorAliasRuntimeBacking`/`CtorDefaultForwarderRuntimeBacking` already
patch NEW bridge methods directly onto a real, already-kotlinc-compiled root class when the ordinary TASTY-
declared-signature-plus-INVOKE-whatever-exists path can't reach the real member). Concretely: a Scala
consumer holding a real, boxed `vc.Meters` object and calling an ORDINARY (non-interface-overriding) member
like `.plus(other)` cannot simply `INVOKEVIRTUAL Meters.plus(...)` — **that method does not exist on the
real class at all**; kotlinc compiles an ordinary value-class member function with a value-class-typed
parameter as a STATIC-ONLY method (`public static final double plus-GLlwluo(double, double)`), because
nothing needs it dispatchable. So EVERY such member call needs a NEW, real bridge method (unbox both
operands, `INVOKESTATIC` the real mangled static method, `box-impl` the result) patched directly onto the
real root class — architecturally identical in SHAPE to the existing `OPERATOR_ALIAS`/`DEFAULT_FORWARD`
`RuntimeBackingKind`s, but a NEW trigger (a value-class member with a value-class-typed parameter/return
that lacks an instance-dispatchable static-only twin), and genuinely new code, not a reuse of an existing
one. Construction has the identical shape: a Scala consumer cannot `new Meters(5.0)` (the real `<init>` is
JVM-`private`), so Kettle needs a synthesized companion factory forwarding to `box-impl` — the SAME
`CaseClassRuntimeBacking`-style companion-module-with-`apply` pattern already proven for case classes,
reused for a new trigger.

**`kotlin.Result` is a SEPARATE, harder, previously-unmeasured problem.** A fresh `javap` of three real
compiled `suspend fun … : Result<Int>` shapes (see "VALCLASS-05") shows kotlinc's suspend-CPS transform
delivers a `Result<T>`-returning function's outcome to `resumeWith` using the exact SAME raw shape
(bare success payload, or a bare `kotlin.Result$Failure` instance) that an ORDINARY (non-`Result`-typed)
suspend function's genuine THROWN exception ALSO uses — because `resumeWithException` IS, at the bytecode
level, just `resumeWith(Result.failure(exception))`. **This means the raw delivered value is, by
construction, IDENTICAL and INDISTINGUISHABLE between "the coroutine crashed" and "the coroutine's own
`Result<T>`-declared body legitimately returned `Result.failure(...)`."** The already-shipped
`FutureContinuation.resumeWith` (`kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala`)
ALREADY pattern-matches `Result.Failure` and unconditionally treats it as a Scala `Failure` (a real crash) —
which is CORRECT for `Future.fromSuspend`'s existing, already-tested use (an ordinary `T`-returning suspend
function), but would be WRONG, silently, for a `Result<T>`-returning one, where a `Result.failure(...)`
outcome is a NORMAL, successful return that should surface as `Success(Result.failure(...))`, never as a
Scala `Future` failure. **Real Kotlin resolves this ambiguity purely at the SOURCE/caller-codegen level**
(the compiler-generated calling code for a `Result<T>`-returning suspend call always re-wraps the raw
delivered value into a real `Result` via `box-impl` and returns it normally; the calling code for a
`T`-returning suspend call re-throws on a `Result.Failure` payload) — so Kettle's fix must live in the
FORWARDER/facade Kettle generates for a `Result<T>`-returning suspend function specifically, not in the
generic `Future.fromSuspend`/`FutureContinuation` path as it stands today. This is real, new
`kettle-runtime` engineering (a dedicated `Continuation` implementation whose `resumeWith` always
`box-impl`s the raw delivered value and completes successfully), not a fixture-only verification task.

**Primary recommendation:** Treat VALCLASS-03/VALCLASS-04 as ONE real-value-class-derivation capability
(extraction changes on both front-ends + a new mapper-level derivation path + a new
`RuntimeBackingKind`-shaped post-compile bridging mechanism + a companion-factory construction path), sized
LARGER than Phase 60's own F-bounded pickler work (see "Size and Risk Assessment" for the concrete
comparison) — this is very likely NOT closeable to full generality within one phase at this project's
established ground-truth-then-real-JVM-proof rigor. Treat VALCLASS-05 (`kotlin.Result`) as fully separate
per Pitfall 8, now with a concrete root cause and fix shape: a new, dedicated `kettle-runtime` `Continuation`
variant, sequenced independently of VALCLASS-03/04's derivation work (it depends on value-class
representability existing at all, since `Result<T>` itself needs to be derivable as a real class before a
Scala consumer can even hold one — but its OWN new logic, the resumeWith reinterpretation, is orthogonal
engineering). If VALCLASS-03/04's full generality does not fit this phase's wave budget, the ONE cheap,
low-risk, clearly-scoped win worth shipping regardless is the "nested value class at a direct position"
sub-case (a small, recursive extension of the EXISTING `tableStakesValueClassUnderlying` erase mechanism,
zero new derivation machinery) — see "The one cheap win" below.

## Standard Stack

100% internal, project-owned extraction/mapper/pickler/runtime code — no third-party library choices to
make, matching Phase 59/60/61's own "Standard Stack" framing exactly (an internal-correctness phase). No
new dependency, no version bump.

### Core (already-present project tooling and precedents to reuse, not rebuild)

| Component | Location | Purpose | Why reuse, not rebuild |
|---|---|---|---|
| `RuntimeBackingSpec`/`ClassFileEditor`/`*RuntimeBacking.kt` post-compile bytecode patching | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/` | Already-proven mechanism for patching a NEW method directly onto a real, already-kotlinc-compiled root class (`DEFAULT_FORWARD`, `OPERATOR_ALIAS`, `CTOR_DEFAULT_FORWARD` all do exactly this) | The value-class member-call bridging problem (a Scala-visible instance method whose real compiled form is a static-only method taking unboxed args) is architecturally IDENTICAL in shape to these three existing `RuntimeBackingKind`s — a new bridge method, ASM-patched onto the real class, that unboxes/`INVOKESTATIC`s/reboxes. A NEW `RuntimeBackingKind` (or an extension of an existing one), not new infrastructure. |
| `CaseClassRuntimeBacking`'s companion-`apply`-factory pattern | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt` | A synthesized companion module (`Point$`) whose `apply` forwards into the real root class's own constructor | The exact shape a derived value class's own construction needs: a Scala consumer cannot call the real, JVM-`private` `<init>` directly, so a synthesized companion `apply` (forwarding to the real `box-impl` static factory) is the SAME already-proven pattern, reused for a new trigger. |
| `ModuleFacadeRuntimeBacking`'s `HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED` scan | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` (~L397-427) | Resolves kotlinc's undocumented `-<hash>` mangled method name by SCANNING the real compiled host `.class` for the single method matching `"$name-*" + hostDescriptor`, rather than computing the hash | Already handles arbitrary/unknown mangling schemes and, confirmed by this session's own nested-value-class measurement, already generalizes for FREE to a multi-level-nested-underlying chain (the scan is purely name-prefix + exact-descriptor matched, indifferent to how many levels of value-class wrapping produced that descriptor). No new mangling-scheme reverse-engineering is needed — `.planning/research/unsupported-construct-triage.md`'s own B1 framing ("the blocker is reproducing kotlinc's undocumented... name-mangling") is measurably NOT the blocker; the scan mechanism already sidesteps it. |
| `Scala3TreePickler.classParentApply`/A1FIX-01's `semantic` flag | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (~L282+) | Already-shipped, already-proven mechanism for pickling `class X : Interface<Concrete>` (Phase 34.1) | VALCLASS-04's interface-implementation half needs ZERO new pickler work for the parent-declaration itself — `Comparable[Duration]`/`Comparable[Meters]` picklers exactly like any other applied-interface parent once the value class exists as a real `KClassDecl`. Confirmed via direct reading (Phase 61's own research already re-verified this mechanism fresh, 2026-09-29). |
| `KTypeRef.isValueClass`/`valueClassUnderlying`/`valueClassHasExtraSupertype` | `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (~L44-71) | Already-general model fields, including a RECURSIVE `valueClassUnderlying` (a value class's underlying, if itself a value class, carries ITS OWN populated `valueClassUnderlying`) | Confirmed by direct reading AND real measurement (this session's `Outer(val i: Inner)` fixture): extraction ALREADY reads the full nested chain; only the MAPPER'S single-level `assume(!underlying.isValueClass)` guard in `tableStakesValueClassUnderlying` blocks the direct-position nested case — a model change is NOT needed for that cheap win. |
| `Scala3ClassDef`/`Scala3TastyEmitter` | `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`, `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt` | The Scala-3-shaped IR the pickler consumes | Confirmed by direct reading: NO existing `isValueClass`/`AnyVal`/opaque-type concept anywhere in this model. A derived value class must be represented as an ORDINARY `Scala3ClassDef` (see "State of the Art" — Scala 3's own `opaque type`/`AnyVal` machinery is NOT reusable here, a genuine correction to this project's own `unsupported-construct-triage.md` framing). |

### Alternatives Considered

| Instead of | Could use | Tradeoff |
|---|---|---|
| Deriving a genuine, ABI-matching `Scala3ClassDef` for a value class, with hand-written box/unbox bridging | Scala 3's native `opaque type` mechanism (suggested by `.planning/research/unsupported-construct-triage.md`'s own B1 entry: "Scala 3 `opaque type` is the natural target") | **REFUTED by this session's own real measurement** — see "State of the Art". An `opaque type Meters = Double` erases IDENTICALLY to `Double` at every JVM boundary, including inside a generic type argument (`List[Meters]` would need to be `java.util.List[Double]`/boxed `Double`s) — but the REAL, measured `List<UserId>` bytecode contains REAL BOXED `vc.UserId` objects, not boxed `String`s. `opaque type`'s own erasure semantics cannot represent kotlinc's real generic-position boxing at all; using it would produce a `ClassCastException` at runtime the moment a Scala consumer read an element out of the list. This is a genuine documentation correction this phase's planning must carry forward, not silently re-derive `opaque type` as if it were still viable. |
| A new `RuntimeBackingKind` for value-class member bridging | A generic "insert a box/unbox conversion at any call site" mechanism in the pickler itself | Explicitly NOT recommended: the pickler (`Scala3TreePickler`) describes types/symbols for dotc's OWN bytecode generation — it has no mechanism to say "call THIS method, but box/unbox the arguments first" at an arbitrary Scala-authored call site (dotc generates the calling bytecode itself, from the TASTY-declared signature, for ANY ordinary call). The ONLY place Kettle controls the ACTUAL bytecode of a member is a method it patches directly onto the real root class post-compile — i.e. the `RuntimeBackingSpec` mechanism, not new pickler machinery. |
| Deriving `kotlin.Result<T>` as a value class using the SAME mechanism as an ordinary value class, relying on `Future.fromSuspend`'s existing convention for the suspend-interaction half | A dedicated `Continuation` implementation for a `Result<T>`-returning suspend function | Explicitly rejected by real, `javap`-measured ground truth (see "VALCLASS-05") — the ambiguity between "coroutine crashed" and "coroutine's own `Result<T>` body returned failure" is IRREDUCIBLE from the raw delivered value alone; only the STATIC, TASTY-known declared return type (known at Kettle's own facade-generation time, not at runtime) can disambiguate, which means the fix MUST live in a new, dedicated forwarder/Continuation variant, not a reinterpretation inside the existing generic one. |

**Installation:** None.

**Version verification:** N/A — internal code only. No dependency version to check. All real-kotlinc
measurements in this document were compiled/disassembled against the project's own pinned Kotlin compiler,
`org.jetbrains.kotlin:kotlin-compiler:2.4.0` (`gradle.properties`'s `kettleKotlinVersion=2.4.0`), resolved
directly from the local Gradle/Maven cache — NOT the ambient system `kotlinc` (which reports 2.0.21,
confirmed a different, un-pinned version, deliberately not used for any measurement in this document).

## Architecture Patterns

### The real, `javap`-measured ABI: four fixtures, five facts

All five fixtures below were compiled with the project's own pinned `kotlin-compiler:2.4.0` (see
"Sources" for the exact command) and disassembled with `javap -p -s -c`.

**Fact 1 — interface implementation (`Meters : Comparable<Meters>`, hand-built) and the REAL
`kotlin.time.Duration` are structurally identical.**
```
// Source: hand-built vc.Meters (this session), javap -p -s -c
private vc.Meters(double);                              // real JVM ctor: private, ordinary (not ACC_SYNTHETIC)
public static double constructor-impl(double);           // identity for a primitive/String underlying
public static final vc.Meters box-impl(double);           // REAL allocation: new + <init>
public final double unbox-impl();
public static int compareTo-5xMnuqU(double, double);      // static twin, unboxed args
public int compareTo-5xMnuqU(double);                      // instance twin, unboxed arg
public int compareTo(java.lang.Object);                    // ACC_BRIDGE, ACC_SYNTHETIC -- unboxes then
                                                             // INVOKEVIRTUALs the instance twin above
public static final double plus-GLlwluo(double, double);   // STATIC ONLY -- no instance twin exists at all
```
```
// Source: REAL kotlin.time.Duration, kotlin-stdlib:2.4.0 (project-pinned), javap -p -s
private kotlin.time.Duration(long);
public static long constructor-impl(long);
public static final kotlin.time.Duration box-impl(long);
public final long unbox-impl();
public static int compareTo-LRDsOJo(long, long);
public int compareTo-LRDsOJo(long);
public int compareTo(java.lang.Object);                    // identical bridge shape
```
The REAL `kotlin.time.Duration` (~100+ members, an `internal` primary constructor, a `Companion`) is
structurally the SAME shape as the minimal hand-built fixture — same private ctor, same
`constructor-impl`/`box-impl`/`unbox-impl` triad, same mangled-instance-plus-bridge `compareTo` shape. This
confirms VALCLASS-04's named ROADMAP target is a real, representative instance of the general problem, with
no Duration-specific ABI surprise found.

**Fact 2 — a value class in generic position is REALLY BOXED, with a real generic `Signature` attribute.**
```
// Source: fun idsOf(): List<UserId>, javap -v -- List<UserId> is NOT erased to List<String>
public static final java.util.List<vc.UserId> idsOf();
  descriptor: ()Ljava/util/List;
  Signature: ()Ljava/util/List<Lvc/UserId;>;     // a REAL generic-signature attribute naming vc.UserId
  Code:
     ... invokestatic UserId."constructor-impl":(Ljava/lang/String;)Ljava/lang/String;
     ... invokestatic UserId."box-impl":(Ljava/lang/String;)Lvc/UserId;   // REAL boxed UserId instances
     ... invokestatic CollectionsKt.listOf:([Ljava/lang/Object;)Ljava/util/List;
```
A Scala consumer reading an element out of this list gets a REAL `vc.UserId` object, not a raw `String`.
`UserId` MUST exist as a real, nominally-addressable class for `List<UserId>` to be representable at all —
there is no way to "erase inside the list."

**Fact 3 — nullable and `Any`-typed positions are ALSO boxed+mangled, not merely "generic."**
```
// Source: fun maybe(x: Double?): Meters?  /  fun show(m: Meters?): String  /  val anyBox: Any = Meters(1.0)
public static final vp.Meters maybe(java.lang.Double);          // return: boxed (box-impl), NOT mangled
  descriptor: (Ljava/lang/Double;)Lvp/Meters;
public static final java.lang.String show-YmLhRnQ(vp.Meters);    // param: boxed AND mangled
  descriptor: (Lvp/Meters;)Ljava/lang/String;
private static final java.lang.Object anyBox;                    // Any-typed: boxed (box-impl in <clinit>)
  descriptor: Ljava/lang/Object;
```
This directly refutes any reading that would treat "nullable" as a smaller/cheaper sub-case than "generic"
— a nullable value-class PARAMETER is boxed AND mangled exactly like the interface/generic cases; only a
nullable value-class RETURN skips the mangle (consistent with the already-known rule: mangling exists only
to avoid a platform-signature CLASH between overloads, and return type alone never participates in JVM
overload resolution).

**Fact 4 — a value class nested inside another value class is RECURSIVELY erased all the way to the root
primitive/String, at a direct position — a cheap, separate, low-risk sub-case.**
```
// Source: value class Inner(val v: Int); value class Outer(val i: Inner)
public final int getI-MIjb77U();          // Outer's OWN field is a raw `int`, NOT a boxed Inner reference
fun make(x: Int): Outer                    // compiles to: Inner.constructor-impl(I) -> Outer.constructor-impl(I)
  descriptor: (I)I                          // -- chained IDENTITY calls, still a raw int, no box-impl anywhere
fun unwrap(o: Outer): Int                  // descriptor: (I)I, mangled name (param position)
```
`IrModuleExtractor.toKotlin()`'s existing recursive `valueClassUnderlying` extraction ALREADY captures this
whole chain today (confirmed by direct reading, ~L594-604: "a nested value class recurses once ... then
rejected by the mapper's allowlist") — the ONLY gap is `Scala3TypeMapping.tableStakesValueClassUnderlying`'s
single-level `assume(!underlying.isValueClass)` guard. **This is the one sub-shape of VALCLASS-03 that does
NOT need real class derivation at all** — see "The one cheap win" below.

### The real derivation design this codebase needs

Putting Facts 1-3 together: VALCLASS-03 (generic/nullable/`Any`/interface positions) and VALCLASS-04
(interface implementation) all reduce to the SAME missing capability — **the value class must exist as a
real, derived `Scala3ClassDef`, and every call boundary that needs the boxed representation must route
through `box-impl`/`unbox-impl`/the real mangled static member, none of which Kettle currently models.**
Concretely, across the pipeline:

1. **Extraction (`IrModuleExtractor.kt`/`MetadataClassExtractor.kt`).** The `!irClass.isValue` exclusion
   (~L216) must be lifted for a value class whose shape this phase supports, and a genuine `KClassDecl`
   extracted — but NOT the class's own Kotlin-source-level member bodies (those are irrelevant; Kettle
   never regenerates kotlinc's bytecode). What's actually needed is a declaration describing the REAL
   compiled ABI: the underlying field's real type, whether an interface is implemented (already captured by
   `valueClassHasExtraSupertype`), and — new — which of the class's OWN declared members have NO
   instance-dispatchable twin on the real class (Fact 1's `plus` case) versus which do (Fact 1's
   `compareTo` case, already interface-dispatchable via the real bridge).
2. **Mapper (`KotlinToScala3Mapper.kt`, `Scala3TypeMapping.kt`).** `mapClassDef`'s existing `isValueClass`
   backstop refuse (~L658, confirmed currently unreachable) becomes the REAL new derivation entry point.
   `unrepresentableConstruct`'s blanket `ref.isValueClass -> refuse` (~L273) must be narrowed to "refuse
   only when this shape is not (yet) derivable" — once narrowed, `List<UserId>`/`Meters?`/`val x: Any`
   become representable "for free" through the EXISTING, unchanged, general applied-type/nullable/Any
   mapping paths (no per-position special-casing needed downstream — this directly mirrors Phase 61's own
   INNER-02 finding: "promote, don't extend a narrow allowlist").
3. **Pickler + post-compile patching (`Scala3TreePickler.kt`, `RuntimeBackingSpec`/`*RuntimeBacking.kt`).**
   The derived `Scala3ClassDef` pickles like an ordinary class for members that already have a real,
   directly-callable compiled form (the interface bridge, `unbox-impl`, `box-impl` if exposed). For a member
   with NO instance-dispatchable real twin (Fact 1's `plus`), a NEW `RuntimeBackingKind` (or an extension of
   `OPERATOR_ALIAS`'s existing pattern) must patch a real bridge method directly onto the root class:
   unbox receiver/args, `INVOKESTATIC` the real mangled static method (resolved via the ALREADY-PROVEN
   `KOTLIN_VALUE_CLASS_MANGLED` scan), `box-impl` the result. Construction needs a `CaseClassRuntimeBacking`-
   style synthesized companion `apply` forwarding to `box-impl` (the real `<init>` is JVM-`private` and
   unreachable from Scala-authored `new`).

### VALCLASS-04's interface-dispatch half is cheap; representability is the shared hard part

Once `Duration`/`Meters` exists as a derived `Scala3ClassDef` with `Comparable[Duration]` as a parent
(A1FIX-01's already-shipped `classParentApply`, zero new work), a Scala consumer's `d1.compareTo(d2)` (where
`d1: Duration`, a concrete class, not the interface) resolves at the JVM level to the REAL, already-
kotlinc-emitted bridge `public int compareTo(java.lang.Object)` — this is exactly how Scala/Java interop
ALREADY works for any real Java class implementing a generic interface (e.g. `java.math.BigInteger implements
Comparable<BigInteger>`), not a new mechanism Kettle needs to build. **The genuinely hard, shared 80% of
VALCLASS-04's work is identical to VALCLASS-03's: making `Duration` exist as a real class at all.**

### The one cheap win: nested value class at a direct position

Extending `tableStakesValueClassUnderlying` to walk the underlying chain (`generateSequence(ref) {
it.valueClassUnderlying }` down to the first non-value-class type, checking THAT against the existing
allowlist, and requiring every intermediate level to have no extra supertype) is a small, position-scoped,
LOW-RISK change reusing 100% of the existing erase-and-mangled-scan mechanism (Fact 4 confirms the scan
mechanism is indifferent to nesting depth). This does NOT need real class derivation and could ship
independently of the harder VALCLASS-03/04 work, if wave budget is tight — it satisfies one literal reading
of VALCLASS-03's "...or nested inside another value class" wording (the DIRECT-position half; a nested
value class reachable only through a GENERIC/nullable/interface position of the OUTER class still needs
full derivation, same as any other non-primitive-underlying case).

## VALCLASS-05: `kotlin.Result` is a genuinely separate, harder problem

### The real, `javap`-measured CPS collision

Three real suspend functions were compiled (project-pinned kotlinc 2.4.0) and disassembled:
```kotlin
// Source: this session's fixture
suspend fun plain(x: Int): Int = x + 1
suspend fun wrapped(x: Int): Result<Int> = runCatching { x + 1 }
suspend fun explicit(x: Int): Result<Int> =
    if (x > 0) Result.success(x) else Result.failure(IllegalStateException("neg"))
```
```
// javap -p -s -c -- the REAL compiled shape
public static final java.lang.Object plain(int, kotlin.coroutines.Continuation<? super java.lang.Integer>);
  descriptor: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
  // body: iadd, Boxing.boxInt, areturn -- a plain boxed Integer, no Result involved at all

public static final java.lang.Object wrapped(int, kotlin.coroutines.Continuation<? super kotlin.Result<Integer>>);
  descriptor: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
  // success path: Boxing.boxInt -> Result."constructor-impl":(Object)Object  -- IDENTITY, returns the bare
  //   boxed Integer directly -- kotlin.Result.box-impl is NEVER called anywhere in this method
  // exception path (catch Throwable): ResultKt.createFailure(Throwable) -> Result."constructor-impl" --
  //   returns a bare kotlin.Result$Failure instance, ALSO never boxed via Result.box-impl
```
**The delivered raw value for `wrapped`'s SUCCESS case (a bare boxed `Integer`) is byte-for-byte
indistinguishable from `plain`'s own delivered value for ITS success case.** And `wrapped`'s "failure"
case delivers a bare `kotlin.Result$Failure` instance — which is EXACTLY what `Continuation
.resumeWithException(t)` ALSO delivers for `plain` if it threw (confirmed: `resumeWithException` is,
per real Kotlin stdlib source and per this measured ABI, nothing but `resumeWith(Result.failure(t))`).
**There is no runtime-observable difference, in the raw delivered `Any`, between "this suspend function
crashed" and "this suspend function's own `Result<T>`-declared body legitimately returned a failure."**
The REAL `kotlin.Result` class (with its own `box-impl`) is never even allocated on this path — confirmed
directly: `kotlin.Result.box-impl` does not appear anywhere in `wrapped`'s or `explicit`'s bytecode.

### Why this collides with the ALREADY-SHIPPED `kettle-runtime`

```scala
// Source: kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala (already shipped, v1.7)
override def resumeWith(result: Any): Unit = result match
  case failure: Result.Failure => complete(Failure(failure.exception))   // treated as a REAL crash
  case value: T @unchecked => complete(Success(value))
```
This is CORRECT, already-tested behavior for `Future.fromSuspend`'s existing use (an ordinary `T`-typed
suspend function) — but for a `Result<T>`-returning suspend function specifically, a delivered
`Result.Failure` is a NORMAL outcome that should surface as `Success(Result.failure(...))` to the Scala
caller, not as a `Future` failure. Reusing `FutureContinuation`/`Future.fromSuspend` unmodified for a
`Result<T>`-returning suspend function would SILENTLY misreport every one of its `Result.failure(...)`
outcomes as a crashed `Future`, and would deliver the SUCCESS payload as a bare, unboxed value rather than
a real `kotlin.Result` instance a Scala consumer's derived-facade signature (`Result[T]`) requires.

### The fix shape (new engineering, not a fixture)

Real Kotlin resolves this purely at the CALLER-codegen level (known statically from the callee's own
declared return type), which Kettle's own facade generator DOES know at TASTY/forwarder-emission time. The
fix therefore belongs in a NEW, dedicated `Continuation[T]` implementation used ONLY for a `Result<T>`-
declared suspend function's own derived forwarder: its `resumeWith` must ALWAYS treat the delivered value as
a successful outcome and `box-impl` it into a real `kotlin.Result` before completing the Scala `Future`/
returning to the caller — REGARDLESS of whether the raw value was a plain success payload or a
`Result$Failure`. This is real, new `kettle-runtime` code (a `ResultContinuation`-shaped sibling of
`FutureContinuation`, plus the mapper/pickler-side change to route a `Result<T>`-returning suspend function's
generated forwarder through it instead of the ordinary path) — not a verification-only task, and it
DEPENDS on `kotlin.Result` itself being derivable as a real class (VALCLASS-03/04's own capability), since
the forwarder's return value needs to actually BE a real, usable `kotlin.Result[T]` object.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Resolving kotlinc's undocumented parameter-position name-mangling hash | A hash-reproduction of kotlinc's own (undocumented, version-sensitive) mangling algorithm | `ModuleFacadeRuntimeBacking`'s existing `KOTLIN_VALUE_CLASS_MANGLED` name-prefix + exact-descriptor SCAN of the real compiled `.class` | Already built, already proven (VALCLASS-01/02), and confirmed this session to generalize for free to any nesting depth — `.planning/research/unsupported-construct-triage.md`'s own framing ("the blocker is reproducing kotlinc's... mangling") is measurably not the real blocker. |
| Patching a new bridge method directly onto a real, already-compiled root class | A brand-new ASM-emission subsystem | `RuntimeBackingSpec`/`ClassFileEditor`/the `OPERATOR_ALIAS`/`DEFAULT_FORWARD`/`CTOR_DEFAULT_FORWARD` `RuntimeBackingKind` precedent | Architecturally identical shape (unbox/call-real-static/rebox is the same "new method forwarding into real bytecode" pattern these three kinds already implement) — a new `RuntimeBackingKind`/trigger, not new infrastructure. |
| A synthesized construction path for a class whose real `<init>` is JVM-inaccessible | A new companion/module-synthesis mechanism | `CaseClassRuntimeBacking`'s already-proven companion-`apply`-forwards-to-real-constructor pattern | Same shape: a Kettle-authored companion module whose `apply` forwards into real (here: `box-impl`, not `<init>`) bytecode. |
| Modeling a value class's erased representation in TASTY | Scala 3's own `opaque type`/`AnyVal` mechanism | An ordinary, ABI-matching `Scala3ClassDef` with hand-written box/unbox bridging | **Measured, not assumed, to be the wrong tool** — see "State of the Art". `opaque type`'s own erasure would silently produce a `ClassCastException` for the generic-position case, since it cannot represent kotlinc's REAL boxed-wrapper-class scheme. |
| `kotlin.Result`'s suspend-CPS interaction | Reusing `Future.fromSuspend`/`FutureContinuation` as-is, with a special case bolted on | A new, dedicated `Continuation` implementation for `Result<T>`-returning suspend forwarders | The ambiguity (crash vs. legitimate `Result.failure`) is irreducible from the runtime value alone; only a purpose-built forwarder that ALWAYS treats the outcome as success (re-boxing via `Result.box-impl`) is correct. |

**Key insight:** every piece of NEW machinery this phase needs (bridge-method patching, companion-factory
construction, mangled-name resolution) is architecturally a variation on a pattern this codebase has already
built and proven for a DIFFERENT trigger. The work is real and non-trivial, but it is not unprecedented in
shape — the risk is in COVERAGE (how many distinct sub-shapes: return-position box, param-position
box+mangle, `Any`-position box, generic-argument box, static-only-member bridging, companion-construction
bridging, interface-dispatch-is-actually-free, nested-chain erasure, `Result`'s own CPS collision) and in
the SUM of that coverage's own real-JVM proof burden, not in inventing new categories of solution.

## Common Pitfalls

### Pitfall 1 (found this session): assuming "nullable" is a smaller sub-case than "generic position"
**What goes wrong:** Treating `Meters?` as "almost the same as the direct erase case, just add a null
check" and underestimating it as cheap.
**Why it happens:** VALCLASS-01/02's existing mechanism already handles nullable PRIMITIVES specially
(`NULLABLE_PRIMITIVE_BOXES`), which might suggest a similar small lookup-table extension would suffice for
a nullable VALUE CLASS too.
**How to avoid:** Fact 3 above (real `javap` measurement) shows a nullable value-class parameter is BOTH
boxed AND name-mangled — the full derivation machinery, not a table extension. Budget it as part of the
same real-derivation work as the generic/interface cases, not as a cheap add-on.
**Warning signs:** A plan that lists "nullable position" as a small separate task distinct in size from
"generic position" or "interface implementation."

### Pitfall 2 (found this session, corrects existing project doc): `opaque type` is NOT the target mechanism
**What goes wrong:** Following `.planning/research/unsupported-construct-triage.md`'s own B1 entry
("Scala 3 `opaque type` is the natural target") into a design that tries to pickle a derived value class as
an `opaque type` alias to its underlying.
**Why it happens:** `opaque type` IS Scala 3's own nearest analog to a Kotlin inline/value class, and this
triage note predates any real measurement of the generic-position boxing behavior.
**How to avoid:** See "State of the Art" — `opaque type`'s OWN erasure rule makes the alias type and its
underlying interchangeable EVERYWHERE, including inside a generic type argument, which directly contradicts
the real, measured fact that `List<UserId>` contains REAL boxed `vc.UserId` objects, not boxed underlying
values. An ordinary, nominal `Scala3ClassDef` (with hand-written box/unbox bridging) is the only mechanism
that can represent both the direct-erase case (already shipped) and the boxed-generic/nullable/`Any` case
in the SAME type identity.
**Warning signs:** Any design note proposing `TastyFormat.OPAQUE()` / an `OPAQUE`-flagged `TYPEDEF` for a
derived value class — `ValueClassGroundTruthTest` (already existing, `kettle-tasty-emitter`) is the
authoritative record that `Scala3TreePickler` has never emitted this tag; that absence is a design
CONSTRAINT this phase inherits, not a gap it needs to fill.

### Pitfall 3 (found this session): assuming `kotlin.Result`'s success payload is a boxed `kotlin.Result` object
**What goes wrong:** Designing the VALCLASS-05 fix around "unwrap the boxed `kotlin.Result`, re-box it" as
if the CPS boundary always deals in real `kotlin.Result` instances.
**Why it happens:** `kotlin.Result` LOOKS like an ordinary value class with a real `box-impl`, so it is easy
to assume the suspend-CPS machinery uses it the same way ordinary code does.
**How to avoid:** The `javap` evidence in "VALCLASS-05" shows `kotlin.Result.box-impl` is NEVER called on
the suspend-CPS success OR failure path — the raw delivered value is either the bare success payload or a
bare `Result$Failure`. Any fix must construct the real `kotlin.Result` object itself (via `box-impl`) from
that raw value; it cannot assume one already exists on the wire.
**Warning signs:** A design or test that pattern-matches on `kotlin.Result` (not `Result.Failure` or a raw
success payload) as the thing `resumeWith` receives.

### Pitfall 4 (= project Pitfall 6, applied to this phase): a partial VALCLASS-03/04 fix that only covers
the ROADMAP-named `kotlin.time.Duration` example
**What goes wrong:** Shipping derivation support only for the exact `Duration`-shaped case (interface-
implementing, `Comparable`, `Long` underlying) while leaving the OTHER three named VALCLASS-03 sub-shapes
(plain generic position, nullable, `Any`) or the static-only-member-bridging case (Fact 1's `plus`, which
`Duration` itself ALSO needs for its dozens of arithmetic operators) unaddressed, then declaring VALCLASS-03/
04 "done."
**Why it happens:** `Duration`'s `compareTo` happens to be the CHEAP half (interface dispatch, free via the
real bridge) — a plan that stops at "Duration's `<` comparison works" would miss that `Duration` ALSO has
~20 static-only arithmetic members (`plus-LRDsOJo`, `times-UwyO8pc`, etc.) needing the harder bridging
mechanism, and would miss `List<UserId>`/nullable/`Any` entirely.
**How to avoid:** Fixture coverage must include at minimum one instance of EACH of: direct-erase (existing,
regression-only), generic-position, nullable-position, `Any`-position, nested-at-direct-position (cheap),
interface-dispatch (cheap), and static-only-member bridging (hard) — each proven on a real JVM, not just
type-checked.

## Code Examples

### The current, still-active blanket refuse (re-verified this session against current mainline)
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt (~L273-278)
fun unrepresentableConstruct(ref: KTypeRef): UnsupportedConstruct? = when {
    ref.dottedName == "kotlin.Result" -> UnsupportedConstruct.VALUE_CLASS
    ref.isValueClass -> UnsupportedConstruct.VALUE_CLASS   // <-- the boundary this phase must move
    // ...
}
```

### The extraction-time exclusion (re-verified this session)
```kotlin
// Source: kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt (~L205-217)
assume(
    irClass.kind != ClassKind.ANNOTATION_CLASS &&
        irClass.kind != ClassKind.ENUM_ENTRY &&
        !irClass.isValue,   // <-- every value class declaration is dropped here, not just refused later
)
```

### The mapper's own currently-unreachable backstop (the real new derivation entry point)
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt (~L658-667)
// "a KClassDecl with isValueClass=true is never actually built today ... Kept, not removed, so this
// stays SAFE and DIAGNOSABLE ... if that extraction-level exclusion is ever loosened later"
if (isValueClass) {
    refuseAndAbort(UnsupportedConstruct.VALUE_CLASS, "class", fullName, /* ... */)
}
```

## State of the Art

| Old Approach / Assumption | Current, Measured Reality | When Found | Impact |
|---|---|---|---|
| `.planning/research/unsupported-construct-triage.md`'s B1: "Scala 3 `opaque type` is the natural target" | REFUTED — `opaque type`'s erasure is transparent everywhere, including generic arguments, which cannot represent kotlinc's REAL boxed-wrapper-class scheme measured for `List<UserId>` | This session, 2026-09-29, via real `javap` of `idsOf(): List<UserId>` | Design must use an ordinary, nominal `Scala3ClassDef` with hand-written box/unbox bridging, not `opaque type`/`AnyVal` machinery. A documentation correction this phase's planning should carry forward. |
| "The blocker is reproducing kotlinc's undocumented mangling" (same triage entry) | The SCAN-based resolution (`KOTLIN_VALUE_CLASS_MANGLED`) already sidesteps this for VALCLASS-01/02 and measurably generalizes to any nesting depth with zero new code | This session, via the nested-value-class fixture | Lowers the real risk of the mangling half specifically; the real remaining risk is box/unbox CALL-SITE generation (a genuinely new capability), not name resolution. |
| VALCLASS-03/04 framed as "extend VALCLASS-01/02" (ROADMAP goal text) | No existing mechanism to extend — value classes are extraction-excluded entirely; real derivation is a new capability | CONTEXT.md (pre-research), RE-CONFIRMED this session with fresh ground truth | Matches Phase 61's own INNER-02 pattern of ROADMAP-framing correction. |
| VALCLASS-05 framed as "needs a dedicated fixture to verify no collision" (Pitfall 8's own wording) | A REAL, previously-unmeasured ABI collision, root-caused this session: `Result<T>`-returning suspend's CPS delivery is byte-identical to a genuine crash | This session, via real `javap` of three compiled suspend functions | VALCLASS-05 needs new `kettle-runtime` engineering (a dedicated `Continuation`), not verification-only work. |

**Deprecated/outdated:** the `unsupported-construct-triage.md` B1 entry's `opaque type` framing should be
corrected (or at minimum superseded by this document) the next time that file is touched, mirroring this
project's own precedent (Phase 60/61) of correcting stale prior-doc framing in a fresh RESEARCH.md rather
than silently working around it.

## Open Questions

1. **Exactly how much of the real derivation capability (return-box, param-box+mangle, `Any`-box,
   generic-argument-box, static-only-member bridging, companion construction) fits this phase's own wave
   budget, versus needing to be split across Phase 62 and a follow-on phase?**
   - What we know: all six sub-capabilities are real, individually-scoped, individually-measurable pieces of
     work; none is a blocking prerequisite for the OTHERS to be independently proven (e.g. `List<UserId>`'s
     read-only round-trip doesn't need the `plus`-style bridging capability at all).
   - What's unclear: the TOTAL size, since no prior phase has combined this many genuinely-new sub-
     capabilities (see "Size and Risk Assessment").
   - Recommendation: sequence as multiple waves within Phase 62 if it fits; if it does not, ship the
     cheapest, most requirement-coverage-dense slice first (representability without member-bridging: a
     value class with only property accessors, no operator-shaped members, covers `List<UserId>`/nullable/
     `Any`/basic `Duration.compareTo` dispatch) and explicitly flag the static-only-member-bridging
     capability (needed for `Duration`'s own arithmetic operators, and any value class with an ordinary
     member function) as a named residual for a follow-on phase, rather than silently declaring VALCLASS-04
     "done" against a `Duration` that can only compare, not add.

2. **Should a derived value class's construction respect Kotlin-source-level `internal`/`private`
   constructor visibility (refusing Scala-side construction when Kotlin itself hides it, as `Duration`'s own
   real primary constructor is `internal`), or expose whatever is JVM-public (`box-impl` is always
   JVM-`public` regardless of Kotlin-level visibility, confirmed this session)?**
   - What we know: `kotlin.time.Duration`'s own public API surface is its Companion's/top-level extension
     functions' factories (`.seconds`, `Duration.parse(...)`, etc.), not direct construction — construction
     via `box-impl` directly would let a Scala consumer bypass `Duration`'s own intended invariants
     (`rawValue`'s packed bit-encoding).
   - What's unclear: whether Kettle should model Kotlin-level `internal`/`private` visibility on a value
     class's primary constructor as a REFUSE for the synthesized companion-`apply` construction path, or
     simply not synthesize one for such a class (making it representable as a parameter/return/field type
     and for interface dispatch, but not directly constructible from Scala).
   - Recommendation: refuse the construction-only sub-capability for a non-public constructor with a located
     diagnostic (consistent with this project's "refuse more, ship less" convention elsewhere), while still
     deriving the class for USE (parameters, returns, generic positions, interface dispatch) — needs a real
     Wave-0 confirmation this doesn't itself hide a further ABI wrinkle (e.g. whether kotlinc's own compiled
     `.class` even distinguishes `internal` vs `public` constructors at the bytecode-visibility level, or
     only via the `@Metadata`/IR-level flag Kettle's own extractor already reads for other purposes).

3. **What exactly should Kettle do for a value-class member function whose real compiled form has BOTH a
   static-only shape (like `plus`) AND the member happens to be an operator Kotlin itself would call via
   `+`/`-` sugar — does Kettle emit a plain `def`, or also synthesize a Scala-symbolic operator alias
   (mirroring `OperatorAliasRuntimeBacking`'s own existing, unrelated mechanism for ordinary classes)?**
   - What we know: `OperatorAliasRuntimeBacking` already exists for ORDINARY (non-value-class) Kotlin
     `operator fun` members, patching a Scala-symbolic-named alias directly onto the real root class.
   - What's unclear: whether that EXACT existing mechanism composes cleanly with the NEW value-class bridge-
     method mechanism (both patch new methods onto the same real root class — order/composition unmeasured)
     or needs its own combined variant.
   - Recommendation: a real Wave-0 fixture (`Meters`/`Duration`-shaped, with an `operator fun plus`) proving
     the two mechanisms compose before assuming either.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5, via Gradle (`./gradlew`) |
| Config file | Root `build.gradle.kts` + per-module `build.gradle.kts`; `kettle-testkit`'s `reachFixture` source set for real-consumer-jar proof |
| Quick run command | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*"` (mapper-level, fastest signal) |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-runtime:test --rerun-tasks` (run once per Scala matrix leg, sequentially — this project's established discipline for any shared-mapper/pickler change; `kettle-runtime` included this phase for VALCLASS-05) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| VALCLASS-03 (nested-at-direct-position, cheap win) | `Outer(val i: Inner)`-shaped fixture erases fully to the root primitive at a direct position | unit + real kotlinc + real JVM | extend `ValueClassMappingTest`/`ValueClassAcceptanceTest`/`ValueClassConsumerProofTest` | ❌ Wave 0 — new fixture, existing test files |
| VALCLASS-03 (generic position, `List<UserId>`) | A value class inside a `List` type argument derives and round-trips on a real JVM | acceptance, real derived jar + real JVM | extend `ValueClassConsumerProofTest` (currently asserts REFUSAL for this exact fixture — flips to SHIPPED) | ✅ file exists (refusal test), flips this phase |
| VALCLASS-03 (nullable position) | `Meters?` derives, boxes, round-trips on a real JVM including the null case | acceptance, real kotlinc + real JVM | new fixture + test | ❌ Wave 0 — genuinely missing |
| VALCLASS-03 (`Any` position) | A value class stored/read as `Any` derives and round-trips | acceptance, real kotlinc + real JVM | new fixture + test | ❌ Wave 0 — genuinely missing |
| VALCLASS-04 (interface dispatch, cheap half) | `Meters`/`Duration`-shaped `.compareTo(...)` dispatches correctly via the real bridge | acceptance, real kotlinc + real JVM | new fixture + test | ❌ Wave 0 — genuinely missing |
| VALCLASS-04 (static-only-member bridging, hard half) | An ordinary value-class member (`plus`-shaped) with no instance twin executes correctly via a new patched bridge method | acceptance, real kotlinc + real JVM | new fixture + test | ❌ Wave 0 — genuinely missing, new `RuntimeBackingKind` needed first |
| VALCLASS-04 (construction) | A derived value class is constructible from Scala via a synthesized companion factory | acceptance, real kotlinc + real JVM | new fixture + test | ❌ Wave 0 — genuinely missing |
| VALCLASS-05 (`suspend fun f(): Result<T>`, success) | The Scala facade receives `Success(Result.success(value))`, not a raw/unboxed value | acceptance, real kotlinc + real JVM, new `kettle-runtime` code | new fixture + test in `kettle-runtime`/`kettle-testkit` | ❌ Wave 0 — genuinely missing, new runtime code needed first |
| VALCLASS-05 (`suspend fun f(): Result<T>`, `Result.failure(...)` returned normally) | The Scala facade receives `Success(Result.failure(ex))`, NOT a `Future` failure | acceptance, real kotlinc + real JVM | new fixture + test | ❌ Wave 0 — genuinely missing, this is the collision this research root-caused |
| VALCLASS-05 (genuine crash still surfaces as failure) | A `suspend fun f(): Int` (ordinary, non-`Result`) that throws still surfaces as a real `Future` failure (regression guard on the EXISTING `FutureContinuation` behavior) | acceptance, real kotlinc + real JVM | re-run existing `FutureContinuationOutcomesTest`/`CoroutineSuspendedIdentityTest` unchanged | ✅ exists, regression-only |
| Golden-byte guard | Zero movement on existing VALCLASS-01/02 table-stakes fixtures | acceptance, byte comparison | re-run `ValueClassAcceptanceTest`/`ValueClassMappingTest`/`ValueClassGroundTruthTest` unchanged | ✅ exists |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:test --tests "*ValueClass*"` (fast, mapper-scoped)
- **Per wave merge:** `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test :kettle-runtime:test --tests "*ValueClass*" --tests "*Result*" --tests "*Duration*"` (real-compiler-backed, both matrix legs eventually)
- **Phase gate:** full blanket both-legs gate, matching Phase 34.1/37/60/61's own precedent for any
  `KotlinToScala3Mapper.kt`/`Scala3TreePickler.kt` change (shared files, wide blast radius by design) plus
  `kettle-runtime`'s own Scala test suite for VALCLASS-05.

### Wave 0 Gaps
- [ ] A real kotlinc-compile fixture (and test) for EACH of: nested-at-direct-position (cheap),
      nullable-position, `Any`-position, static-only-member bridging (`plus`-shaped), and companion
      construction — none has an existing test file to extend; all are genuinely new.
- [ ] A real kotlinc-compile fixture proving whether `OperatorAliasRuntimeBacking`'s existing mechanism and
      the new value-class bridge-method mechanism compose cleanly when both patch the same real root class
      (Open Question 3).
- [ ] A real measurement of whether kotlinc's compiled `.class` distinguishes `internal` vs `public`
      constructor visibility at the bytecode-access-flag level, or only via IR/metadata (Open Question 2)
      — needed before designing the construction-refuse boundary.
- [ ] A new `kettle-runtime` fixture (`suspend fun f(): Result<T>` returning both success and
      `Result.failure(...)`) proving the new dedicated `Continuation` variant correctly disambiguates from a
      genuine crash — the concrete, previously-unmeasured collision this research root-caused.
- [x] Real kotlinc 2.4.0 (project-pinned) ABI measurement for interface-implementing value classes —
      COMPLETED this session via a hand-built `Meters : Comparable<Meters>` fixture AND the real
      `kotlin.time.Duration` class pulled directly from `kotlin-stdlib:2.4.0`.
- [x] Real kotlinc 2.4.0 ABI measurement for generic-position, nullable-position, and `Any`-position value
      classes — COMPLETED this session (`idsOf(): List<UserId>`, `maybe`/`show`/`anyBox` fixtures).
- [x] Real kotlinc 2.4.0 ABI measurement for a two-level nested value class — COMPLETED this session
      (`Outer(val i: Inner)` fixture).
- [x] Real kotlinc 2.4.0 ABI measurement for `kotlin.Result`'s suspend-CPS interaction — COMPLETED this
      session (`plain`/`wrapped`/`explicit` suspend-function fixtures), root-causing the collision with
      `FutureContinuation.resumeWith`.

## Sources

### Primary (HIGH confidence — real, fresh measurements this session, or direct reading of current-mainline files)
- **`javap -p -s -c` against real `.class` files compiled with the project-pinned
  `org.jetbrains.kotlin:kotlin-compiler:2.4.0`** (resolved from `~/.m2/repository/org/jetbrains/kotlin/
  kotlin-compiler/2.4.0/kotlin-compiler-2.4.0.jar`, run via `java -jar ... K2JVMCompiler`), this session,
  2026-09-29 — five fixtures: `Meters : Comparable<Meters>` (interface implementation), `UserId` inside
  `List<UserId>` (generic position), `Meters?`/`Any`-typed `Meters` (nullable/`Any` position),
  `Outer(val i: Inner)` (nested value class), and `plain`/`wrapped`/`explicit` (`suspend fun ... : Result<T>`
  variants). Full fixture source and `javap` output captured in this document's "Architecture Patterns" and
  "VALCLASS-05" sections verbatim.
- **`javap -p -s` against the REAL `kotlin.time.Duration.class` and `kotlin.Result.class`/
  `kotlin.Result$Failure.class`, extracted directly from the project-pinned `kotlin-stdlib-2.4.0.jar`**
  (`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.4.0/`), this session,
  2026-09-29 — not a synthetic fixture, the REAL stdlib class Kettle would need to derive.
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — `extractClass`'s
  `!irClass.isValue` guard (~L205-217), `toKotlin()`'s `valueClassUnderlying`/`valueClassHasExtraSupertype`
  computation (~L575-609) — read directly.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — `unrepresentableConstruct`/
  `unrepresentableReason`/`VALUE_CLASS_UNDERLYING_ALLOWLIST`/`tableStakesValueClassUnderlying`/
  `SANCTIONED_UNSIGNED_PRIMITIVES` (full file read) — read directly.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — the two
  `tableStakesValueClassUnderlying` call sites (~L1182, ~L1234), the `mapClassDef` `isValueClass` backstop
  (~L648-667) — read directly.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KTypeRef.isValueClass`/
  `valueClassUnderlying`/`valueClassHasExtraSupertype`, `KClassDecl.isValueClass` — read in full, including
  KDoc.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`,
  `ModuleFacadeRuntimeBacking.kt` (the `KOTLIN_VALUE_CLASS_MANGLED` scan, ~L397-427),
  `CaseClassRuntimeBacking.kt` (companion-`apply`-factory pattern, KDoc + structure) — read directly.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `classParentApply`/
  `requireSupportedReference` call sites — read directly (cross-checked against Phase 61's own fresh
  re-verification of the same mechanism, 2026-09-29).
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3ClassDef`/`Scala3DefDef` —
  read in full; confirmed no existing `isValueClass`/`AnyVal`/opaque-type concept.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ValueClassGroundTruthTest.kt` — read in full;
  the authoritative record that `Scala3TreePickler` has never emitted an `OPAQUE` TASTY node, and the
  real, measured native-`opaque type` TASTY shape for comparison.
- `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala`,
  `kettle-runtime/src/main/scala/dev/kettle/runtime/Continuation.scala` — read in full; the already-shipped
  `Result.Failure` special-case this research found collides with VALCLASS-05.
- `.planning/REQUIREMENTS.md` — full `VALCLASS-03`/`VALCLASS-04`/`VALCLASS-05` text and the phase-coverage
  table — read directly.
- `.planning/ROADMAP.md` — Phase 62 section (~L397-413) — read in full.
- `.planning/research/PITFALLS.md` § Pitfall 8 — read in full.
- `.planning/research/unsupported-construct-triage.md` § B1 — read directly; its `opaque type` framing is
  corrected by this research (see "State of the Art").
- `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/61-RESEARCH.md` — read
  in full, as this project's own most-recent gold-standard RESEARCH.md precedent and as the sibling
  investigation confirming `List<UserId>` is "currently and DELIBERATELY refused everywhere, by design" and
  explicitly assigned to this phase.
- `.planning/phases/62-value-class-deep-cut/62-CONTEXT.md` — read in full; this phase's own real spec.
- `gradle.properties` (`kettleKotlinVersion=2.4.0`), `gradle/libs.versions.toml` (`kotlinMetadataJvm =
  "2.4.0"`) — read directly, confirming the project's own pinned Kotlin compiler version used for every
  measurement in this document.

### Secondary (MEDIUM confidence)
- None beyond the above — every claim in this document is grounded in a directly-read project file or a
  freshly measured (this session) real `javap`/compile artifact, not inferred from training data or
  re-stated from a prior document without independent verification.

## Metadata

**Confidence breakdown:**
- "No existing mechanism, real derivation required" core finding: HIGH — re-confirmed via direct code
  reading AND five independent real-compiler measurements this session, against the project's own pinned
  Kotlin 2.4.0 compiler (not the ambient, different-version system `kotlinc`).
- The real ABI facts (Facts 1-4, the `kotlin.Result` CPS collision): HIGH — every claim is a direct `javap`
  transcript captured in this document, reproducible via the exact commands in "Sources".
- The derivation DESIGN (new `RuntimeBackingKind`, companion-factory construction, narrowing
  `unrepresentableConstruct`): HIGH for the mechanism shape (grounded in direct reading of the existing,
  analogous `RuntimeBackingSpec`/`CaseClassRuntimeBacking` machinery) — MEDIUM for the exact TASTY encoding
  of a value class's own declared members (a genuine open design choice, not yet built or measured against
  real dotc consumption — see Open Questions).
- The `kotlin.Result`/VALCLASS-05 fix shape: HIGH on the ROOT CAUSE (directly `javap`-measured) — MEDIUM on
  the exact new `kettle-runtime` API shape (a real design decision, not yet built).
- Size/risk assessment (see below): MEDIUM — a reasoned judgment grounded in counting the real,
  individually-confirmed new sub-capabilities against Phase 60's own already-closed scope, not a formal
  estimate.

### Size and Risk Assessment (explicit, honest, per CONTEXT.md's own Claude's-Discretion instruction)

**This is LARGER than Phase 60's own class-level F-bounded pickler work, and very likely too large for one
phase at this project's established rigor.** Phase 60 (closed 2026-09-29) built exactly ONE new pickler
capability — a `TYPEREFsymbol`+prefix writer for a self-referential class-level type-parameter bound — proven
against two shapes (argument-position, CRTP head-position) on both Scala legs, with zero golden-byte
movement. Phase 62's real value-class-derivation work requires, by count, at least SIX independently-real,
individually-measured-this-session new sub-capabilities: (1) extraction-time derivation of a genuine
ABI-matching `KClassDecl` for a value class (currently wholly absent), (2) return/`Any`/nullable-position
boxing in the mapper, (3) generic-type-argument-position boxing (narrowing `unrepresentableConstruct`),
(4) a NEW `RuntimeBackingKind`-shaped post-compile bridge-method-patching mechanism for static-only members
(needed for `Duration`'s OWN arithmetic operators, not just its named `compareTo`), (5) a
`CaseClassRuntimeBacking`-shaped companion-construction-factory mechanism, and — architecturally separate —
(6) a new `kettle-runtime` `Continuation` variant for `kotlin.Result`'s own CPS collision. Each is
individually a real, contained, Phase-60-scale (or smaller) piece of engineering with its own real-JVM proof
burden; their SUM, at this project's own "measured, not assumed" per-shape rigor (a real kotlinc fixture,
real scalac compile, real JVM execution, per named sub-shape, per Pitfall 4/6's own repeated lesson against
partial fixes), is materially larger than any single phase this milestone has run so far. **If wave budget
cannot absorb all six at full rigor, this document's own explicit recommendation (see "Primary
recommendation" and Open Question 1) is to ship representability-without-member-bridging first (sub-
capabilities 1-3 and 5, which alone satisfy `List<UserId>`/nullable/`Any`/`Duration.compareTo` dispatch) and
name sub-capability 4 (static-only-member bridging) as an explicit, honestly-disclosed residual for a
follow-on phase — never silently declare VALCLASS-04 "done" against a `Duration` that can compare but not
add, matching this milestone's own repeatedly-cited Pitfall 6 lesson.**

**Research date:** 2026-09-29
**Valid until:** Effectively indefinite for the ABI-measurement facts (real, `javap`-captured, kotlinc-
version-pinned evidence that changes only if the project's own `kettleKotlinVersion` is bumped) — re-verify
the mechanism-design claims (narrowing `unrepresentableConstruct`, the `RuntimeBackingSpec` call sites) if
any concurrently-executing phase lands a change to `KotlinToScala3Mapper.kt`, `Scala3TypeMapping.kt`, or
`Scala3TreePickler.kt` before this phase starts executing.
