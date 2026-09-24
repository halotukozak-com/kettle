# Phase 51: Suspend ABI Construction — Base Mapping - Research

**Researched:** 2026-09-24
**Domain:** Kotlin-suspend-fn-to-Scala-3-TASTY ABI mapping — new `ORtype` (union-return) + trailing-`using`
TASTY emission, a new `RuntimeBackingPass` verification kind, mapper compounding-feature measurement
**Confidence:** HIGH for the TASTY tag/erasure facts (independently re-derived this session from the real
local `dotc` source checkout, not just cited from prior research); MEDIUM for the exact pickler
clause-separator byte sequence and the exact `RuntimeBackingKind.SUSPEND_FORWARD` code shape (both explicitly
flagged below as needing an in-phase golden-byte/ASM ground-truth test before finalizing, per this project's
own established discipline)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**`Continuation[T]` type reference in emitted signatures**
- The derived facade's trailing `using` parameter references **`kotlin.coroutines.Continuation[T]`
  directly**, not `dev.kettle.runtime.Continuation[T]`.
- Reasoning (user approved the recommended option, 2026-09-24): `kettle-runtime`'s `Continuation[T]` is a
  bare type alias (`type Continuation[T] = kotlin.coroutines.Continuation[T]`) — both spellings erase
  identically in TASTY/bytecode. Referencing the real kotlin-stdlib type directly means a Scala consumer does
  NOT need `kettle-runtime` on their classpath just to declare/call a derived suspend signature; it only
  becomes relevant when they want the convenience of `kettle-runtime`'s `FutureContinuation` adapter.
- This does NOT change how `CoroutineSuspended` is referenced — that type is NOT a bare alias (it's a real
  `opaque type` Kettle owns), so the union return type `T | CoroutineSuspended` still references
  `dev.kettle.runtime.CoroutineSuspended` by name (mirroring the existing `Scala3TypeRef.MIRROR` pattern).
  **This research resolves the flagged open question definitively — see "Resolved: CoroutineSuspended's
  mangled companion does NOT affect the type-position reference" below.**

**SC4 compounding-scenario priority (suspend + context-param / default-arg / value-class)**
- All three combinations are weighted equally. User explicitly declined to prioritize any one combination
  over the others (2026-09-24): "measure honestly, report whatever comes out" for each.
- A named, located refusal is a fully acceptable outcome for ANY of the three (per ROADMAP SC4's own
  wording) — there is no user expectation that extra effort be spent pushing any particular combination past
  a refusal into a working state. Do not treat suspend+value-class or suspend+default-arg as needing to
  "work" more than the others.
- Directly relevant existing constraint (found during codebase scouting): value-class-mangled-host +
  default-valued-parameter is ALREADY refused outright today (`KotlinToScala3Mapper.kt` lines ~1281-1289,
  pre-existing, not part of this phase's scope to fix). This phase's suspend+value-class measurement should
  interact with that existing refusal honestly, not attempt to lift it.

### Claude's Discretion
Everything else — this remains a pure infrastructure/mechanical-ABI-mapping phase, matching Phases 44-50's
own treatment. Every ROADMAP success criterion (SC1-SC4) is a technical, mechanically-verifiable outcome
already fully specified by ROADMAP.md. Specifically at Claude's discretion:
- Exact shape of the new trailing-`using`-clause TASTY pickler mechanism (modeled on, but NOT reusing, the
  existing leading-only `contextClause`/`contextSplitClause` mechanism in `Scala3TreePickler.defDef()`).
- Exact shape of the new union-type (`T | CoroutineSuspended`) representation in `Scala3TypeRef`/the model,
  and its TASTY `ORtype` emission — genuinely new territory, zero existing precedent to follow.
- New `RuntimeBackingKind.SUSPEND_FORWARD` implementation details (new `SuspendRuntimeBacking.kt` sibling to
  the existing `DefaultForwarderRuntimeBacking.kt`/`OperatorAliasRuntimeBacking.kt` family) and exactly how
  it reads back the real post-lowering descriptor via ASM to fail loud on mismatch.
  Cross-reference against Phase 50's `kettle-runtime` module (`49-VERDICT.md`, `50-GATE-EVIDENCE.md`), not
  re-derived from scratch.
- Which specific arity/genericity/return-type fixture combinations constitute adequate coverage for SC1 and
  SC3 (the primitive-return regression class) — planner's call, informed by this project's own bug history
  (forced-boxing/erasure-descriptor mismatches are explicitly named in ROADMAP as the highest-probability
  regression class).
- Whether/how `isSuspend`-gating interacts with the existing default-overload-synthesis early-return guard
  (`KotlinToScala3Mapper.kt` line ~1351, `if (isAbstract || contextParams.isNotEmpty()) return listOf(primary)`).

### Deferred Ideas (OUT OF SCOPE)
- Extension functions (SUSPEND-03) — Phase 52
- Class/interface members (SUSPEND-04) — Phase 53
- Overloaded suspend/non-suspend pairs (SUSPEND-05) — Phase 54
- End-to-end real-fixture proof (SUSPEND-08) — Phase 55
- Full `kotlinx-coroutines` primitives, suspend-lambda-as-parameter — already out of this milestone's scope,
  not re-deferred here
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SUSPEND-02 | A derived Scala 3 facade for a plain top-level or member `suspend fun` matches the real compiled JVM ABI: `Continuation[T]` threaded as a trailing `using` (context) parameter, return type expressed as the union `T \| COROUTINE_SUSPENDED`, both verified against the exact pinned Kotlin compiler version's real compiled output (not assumed) | This document's "Architecture Patterns" (trailing-clause pickler design, `ORtype` writer), "Code Examples" (real `ORtype`/erasure evidence), and "Validation Architecture" sections give the concrete TASTY/descriptor design and the exact tests SC1-SC4 need. The union-erasure proof (below) and the class-member-vs-facade-forwarder scope split resolve the two biggest open design questions this requirement's acceptance bar depends on. |

ROADMAP.md's own four success criteria for this phase (quoted verbatim, the authoritative acceptance bar):
1. A derived Scala 3 facade for a plain top-level `suspend fun` (varying arity, genericity, and
   `Unit`/reference/primitive return) carries a trailing `using Continuation[T]` parameter and a
   `T | CoroutineSuspended`-shaped return type in its pickled TASTY, confirmed via a golden-byte +
   real-scalac-readback acceptance test.
2. A new `RuntimeBackingPass` `SUSPEND_FORWARD` kind reads the REAL post-lowering method descriptor via ASM
   and fails loud (a located skip) on any mismatch between the assumed and the real compiled shape.
3. A PRIMITIVE-returning suspend fixture (e.g. `suspend fun answer(): Int`) executes correctly end-to-end
   on a real JVM — this project's own highest-probability regression class (forced-boxing/erasure-
   descriptor mismatch) is proven closed via real execution, not merely typechecked.
4. Each of suspend+context-param, suspend+default-argument, and suspend+value-class-parameter is
   independently measured against a real fixture: either proven correct via real JVM execution, or
   explicitly refused with a named, located diagnostic — no combination is left to the mechanical rule
   unverified.
</phase_requirements>

## Summary

Phase 51's job is genuinely new TASTY-emitter territory (a union return type, a trailing `using` clause) laid
on top of well-understood, already-shipped machinery (`ANDtype`, the `GIVEN`-flagged-`PARAM` `using`-clause
shape, `RuntimeBackingSpec`'s "assume the rule, then verify against a real `.class` scan" discipline).
Phase 49/50 already pinned the two hardest external facts — the real compiled descriptor
(`(...Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`, invariant across every suspend shape) and
`kettle-runtime`'s real type names — so this phase's own remaining risk is entirely internal: getting the new
pickler branch, the mapper's return/parameter synthesis, and the new runtime-backing verification kind to
agree with each other and with reality.

This session independently re-derived, from the real local `dotc` source checkout
(`/Users/bartlomiejkozak/IdeaProjects/scala3/scala3`), two load-bearing facts beyond what the milestone-level
research already established: **(1)** `T | CoroutineSuspended` erases to `java.lang.Object` **unconditionally**
for every `T` (primitive, reference, generic, or `Unit`) under real dotc's own `erasedLub`/`TypeComparer.orType`
rules — meaning Kettle's own facade/forwarder descriptor computation must simply hardcode `Object` for a
suspend return, with **zero** facade-vs-host descriptor divergence needed for the return half (unlike vararg's
Seq/Array split); and **(2)** the `CoroutineSuspended` companion's mangled JVM class name
(`CoroutineSuspended$package$CoroutineSuspended$`, per `50-GATE-EVIDENCE.md` finding 4) is a **value-level**
JVM-access concern only — it does not affect a bare **type-position** package-rooted reference
(`Scala3TypeRef("dev.kettle.runtime", "CoroutineSuspended")`), which resolves through the exact same
already-proven `TYPEREF <name> -> TERMREFpkg <package>` mechanism Kettle's own `$package`-facade top-level
declarations already use successfully. Both findings are argued in full below with real source citations.

**Primary recommendation:** Do NOT generalize `Scala3TypeRef` into a structural union-type variant consumed
everywhere. Confine the union/trailing-clause shape to `Scala3DefDef` via narrow, additive fields (mirroring
the project's own established pattern for `valueClassMangledHost`/`defaultForward`/`operatorAlias`), special-
cased only in `Scala3TreePickler.defDef()` (new `orType` writer + new trailing-clause branch) and in
`JvmDescriptors`/`VarargOverloadDisambiguation.descriptorsOf` (hardcode `Object` return + append the trailing
continuation descriptor) — this keeps blast radius to exactly the one suspend-`DEFDEF` position, matching how
every comparable synthesized-shape decision in this codebase already lives on `Scala3DefDef`, never on
`Scala3TypeRef` itself.

## Standard Stack

No new external dependency. Every technology this phase needs is already pinned and already verified working
by Phases 49-50:

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `org.scala-lang:tasty-core_3` | 3.8.4 (existing pin) | `TastyFormat.ORtype()`=167, `TastyFormat.GIVEN()`, `TastyFormat.SPLITCLAUSE()`/`EMPTYCLAUSE()` — all already present, no version bump | Confirmed present this session by reading the real `dotc` checkout (see Code Examples) |
| `org.jetbrains.kotlin:kotlin-stdlib` | 2.4.0 (existing pin) | `kotlin.coroutines.Continuation` — referenced directly (locked decision), not via `kettle-runtime`'s alias | Real, already-pinned dependency; zero change needed |
| `dev.kettle:kettle-runtime` (Phase 50 output) | in-repo, not yet published | `CoroutineSuspended`'s well-known dotted name (`dev.kettle.runtime.CoroutineSuspended`) referenced by TASTY name only — no build dependency added to `kettle-mapper`/`kettle-tasty-emitter` | Mirrors the existing `Scala3TypeRef.MIRROR` (`scala.deriving.Mirror`) pattern exactly |

**Installation:** none — this phase touches only `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter` source,
no `build.gradle.kts`/`libs.versions.toml` change.

**Version verification:** `tasty-core_3` 3.8.4 is already the pinned version project-wide (`libs.versions.toml`,
unchanged since v1.0). `ORtype`'s tag number (167) and `isTypeTreeTag` exclusion were re-confirmed this session
directly against `dotty.tools.tasty.TastyFormat` in the real local checkout, not from a cached jar — see Code
Examples.

## Architecture Patterns

### Recommended `Scala3DefDef` additions (NOT a `Scala3TypeRef` union variant)

```kotlin
data class Scala3DefDef(
    // ...unchanged existing fields...

    /**
     * Non-null ONLY on a suspend-derived DEFDEF: the trailing `using Continuation[T]` clause slot.
     * Written by Scala3TreePickler.defDef() strictly AFTER `clause` (ordinary params) and BEFORE
     * `returnType` — the opposite end of the DEFDEF from `contextParams`, which stays leading-only and
     * semantically distinct (real Kotlin `context(...)`, never suspend's Continuation).
     */
    val trailingUsingParam: Scala3Param? = null,

    /**
     * True ONLY on a suspend-derived DEFDEF. Drives two special cases nowhere else touches:
     *  - Scala3TreePickler.defDef(): pickle `returnType` wrapped as `ORtype(<returnType>, CoroutineSuspended)`
     *    instead of the bare type.
     *  - JvmDescriptors/VarargOverloadDisambiguation.descriptorsOf: the computed descriptor's return
     *    component is hardcoded `Ljava/lang/Object;`, NEVER derived from `returnType`'s own erasure rule
     *    (see "Code Examples" below for the real-dotc proof this is always correct) — and `trailingUsingParam`
     *    is appended AFTER `params` when building the descriptor, mirroring how `contextParams` is already
     *    prepended BEFORE `receiverParam`/`params` today.
     */
    val isSuspend: Boolean = false,
)
```

Why NOT a general `Scala3TypeRef.union(...)` shape (a refinement of what the milestone-level `ARCHITECTURE.md`
speculated): a union return type appears in exactly ONE position across this entire milestone's scope (a
suspend `DEFDEF`'s return type) — generalizing `Scala3TypeRef` to carry a union variant would force every
OTHER consumer of `Scala3TypeRef` (`JvmDescriptors.descriptorOf`, `Scala3TypeMapping`, `RuntimeBackingSpec`'s
various erasure/name-resolution paths, the class-level/method-level `TYPEBOUNDS` writers) to either explicitly
refuse-or-ignore a shape they can structurally never see, or silently mishandle it if a future caller passes
one in error. Every existing synthesized-shape decision in this codebase (`valueClassMangledHost`,
`defaultForward`, `operatorAlias`, `copyOverload`) already lives as a narrow, position-scoped field directly on
`Scala3DefDef`/`Scala3ValDef`, never as a `Scala3TypeRef` variant — this phase's two new fields follow that
same, already-proven pattern.

### Pickler: the new trailing-clause + `ORtype` writer

`Scala3TreePickler.defDef()`'s current clause-assembly order (lines 558-572):
```
contextClause, contextSplitClause, receiverClause, splitClause, clause, returnType, rhs, flags, annotations
```
The new trailing `using` clause inserts between `clause` and `returnType`:
```
contextClause, contextSplitClause, receiverClause, splitClause, clause,
    trailingUsingClause, trailingSplitClause,      // <-- NEW
    returnType (wrapped in ORtype when isSuspend), rhs, flags, annotations
```

`trailingUsingClause` reuses the EXACT SAME `PARAM(name, type, GIVEN)` shape `contextClause` already writes
(`Scala3TreePickler.kt:403-414`) — zero new node kind, just a second call site for the identical writer logic,
parameterized by `def.trailingUsingParam` instead of `def.contextParams`.

`trailingSplitClause`'s rule is the SAME self-delimiting-unless-both-sides-non-empty rule `splitClause` and
`contextSplitClause` already use (`Scala3TreePickler.kt:416-424,444-450`): write `SPLITCLAUSE` only when BOTH
`clause` is a non-empty `PARAM` sequence AND the trailing using-clause is present. When `clause` is
`EMPTYCLAUSE` (arity-0 suspend fun) or absent, no separator is needed — `EMPTYCLAUSE` is already
self-delimiting. **This exact separator placement is the single highest-uncertainty pickler design point in
this phase and needs its own golden-byte + real-scalac-readback test before being trusted** (see Open
Questions) — the existing `SPLITCLAUSE` rule is a strong prior (every other clause boundary in this pickler
follows it), but a TRAILING (not leading) `using` clause has never been byte-measured against real scalac in
this codebase before.

The return-type wrap:
```kotlin
val returnTypeBytes = if (def.isSuspend) {
    orType(def.returnType, Scala3TypeRef("dev.kettle.runtime", "CoroutineSuspended"), owner, semantic = true)
} else {
    selfAwareTpt(def.returnType, owner, methodTypeParamLabels)
}
```
`orType` is a new, small writer function directly modeled on the ALREADY-SHIPPED `andType`/`andTypePicked`
functions (`Scala3TreePickler.kt:881-911`) — swap `TastyFormat.ANDtype()` for `TastyFormat.ORtype()`, thread the
same `semantic: Boolean` flag through both operands via the existing `typeRef(ref, owner, semantic = true)`
call, and both operands go through the exact same code path `andType` already uses. Per the milestone's own
`STACK.md`/`PITFALLS.md` research (re-confirmed this session directly against `TastyFormat.scala` — see Code
Examples), `ORtype` has exactly ONE opcode (167), no `-tpt` tree-position variant to disambiguate — genuinely
simpler than the `APPLIEDtype`/`APPLIEDtpt` (161/162) case that cost v1.4 its own dedicated Phase 34.1.

### Resolved: `CoroutineSuspended`'s mangled companion does NOT affect the type-position reference

CONTEXT.md flagged this as an open question to verify, not assume. **Resolved this session, HIGH confidence:**

- `50-GATE-EVIDENCE.md` finding 4 states the mangled name (`CoroutineSuspended$package$CoroutineSuspended$`)
  is "the real, mangled class name a Kotlin caller must reference... to reach the companion object DIRECTLY
  FROM KOTLIN SOURCE" — this is explicitly a JVM **value-level** access concern (reaching the singleton
  `object CoroutineSuspended`'s `MODULE$`-equivalent instance, e.g. to call `.unapply(...)`), not a TASTY
  **type-position** reference concern.
- `dev.kettle.runtime/CoroutineSuspended.scala` declares `opaque type CoroutineSuspended = AnyRef` as a
  TOP-LEVEL declaration (no enclosing `object`/`class`) — i.e. a member of the SAME synthetic `$package`
  facade Scala 3 already gives every top-level declaration in a file. Kettle's own pickler ALREADY references
  top-level declarations this exact way for its OWN derived output: every `Scala3ObjectDef.isSynthetic`
  `$package` facade member is addressed in TASTY via the plain `TYPEREF <name> -> TERMREFpkg <package>` pair
  (`moduleClassTypeRef`/`moduleValueTermRef`, `Scala3TreePickler.kt:825-852`) with **no explicit `$package` in
  the reference at all** — real scalac transparently resolves the package-rooted reference into the actual
  `$package` object internally at the CONSUMER's own compile time. This is a proven, already-shipped mechanism
  in this exact codebase (every derived top-level Kettle function/value works this way today).
- The union return type only ever needs a TYPE-position reference to `CoroutineSuspended` (the right operand of
  `ORtype`) — it never needs to construct, pattern-match, or otherwise touch the companion `object
  CoroutineSuspended`'s VALUE at all. The runtime-backing forwarder (SUSPEND_FORWARD) that actually issues the
  real JVM call never references `CoroutineSuspended` either — it forwards straight to the real Kotlin method
  and returns its raw `Object` result (which the CALLER's own Scala code compares/pattern-matches against
  `CoroutineSuspended.unapply(...)` only if IT chooses to, using kettle-runtime's own `MethodHandles`-based
  binding, which is precisely why `CoroutineSuspended.scala` builds its own `instance` via
  `MethodHandles`/`findStatic` rather than a naive direct call — see `Continuation.scala`/`CoroutineSuspended.scala`).

**Conclusion:** `Scala3TypeRef("dev.kettle.runtime", "CoroutineSuspended")`, a bare package-rooted type
reference identical in shape to the existing `Scala3TypeRef.MIRROR` pattern, is safe and correct — the mangled
companion class name is irrelevant to this phase's own emission and needs no special handling anywhere in
`kettle-mapper`/`kettle-tasty-emitter`.

### `JvmDescriptors`/forwarder-descriptor changes needed

`JvmDescriptors.methodDescriptor(params, returnType, typeParamBounds)` (`JvmDescriptors.kt:158-163`) and
`VarargOverloadDisambiguation.descriptorsOf` (which builds `leading = contextParams + receiverParam`, then
`leading + params`, per `VarargOverloadDisambiguation.kt:31-33`) both need a new, symmetric TRAILING
component for `def.trailingUsingParam`, appended AFTER `params` — the mirror image of how `contextParams` is
already prepended BEFORE everything else. Concretely: `descriptorsOf` needs `trailing = listOfNotNull(def
.trailingUsingParam?.type)` appended after the existing params list, for BOTH the facade descriptor and the
real host descriptor (they are IDENTICAL for the trailing-continuation component — see the erasure proof
below, there is no facade-vs-host divergence to encode here, unlike vararg's `hostDescriptor`/
`varargElementInternalName` split).

The RETURN component: per the real-dotc erasure proof below, `descriptorOf`/`methodDescriptor` must hardcode
`Ljava/lang/Object;` when `def.isSuspend`, bypassing `returnType`'s own normal erasure entirely (never `I`/`Z`/
etc. even for `suspend fun answer(): Int`) — this is the exact, concrete fix Pitfall 9 (this milestone's own
named highest-probability regression class) calls for, now backed by a source-verified mechanism rather than
just the general JetBrains-doc-level claim.

### Scope clarification: what "member" means in this phase's own Goal statement

ROADMAP's Phase 51 Goal statement says "a plain top-level **or member** `suspend fun`", but SC1 explicitly
says "top-level" only, and Phase 53 is separately named "Suspend Class/Interface Members." Reading
`KotlinToScala3Mapper.kt`'s own routing (`KFunctionDecl.map` is called from exactly 3 sites:
`mapEnumClass`/`mapClassDef`'s companion-methods branch/`mapObjectDef`, ALL passing `jvmOwnerIsStatic = false`,
vs. the top-level file-facade call site's implicit default `jvmOwnerIsStatic = true`) shows a real, pre-existing
split this phase's design should respect:

- **Object/companion members** (`mapObjectDef`, a companion's own extra methods in `mapClassDef`/
  `mapEnumClass`) are dispatched through the SAME `MODULE_FACADE`/`Forwarder` mechanism a top-level function
  uses (`GETSTATIC host.INSTANCE` or `GETSTATIC outer.Companion`, per `DefaultReceiverSource.GETSTATIC_INSTANCE`/
  `GETSTATIC_COMPANION_FIELD`) — structurally "static-shaped" dispatch, no real per-instance polymorphism.
  **This is almost certainly what Phase 51's Goal statement means by "member."**
- **Genuine class-body instance members** (a Kotlin `class Foo { suspend fun bar() }`, called through a real
  receiver instance) are dispatched with NO facade at all — TASTY calls straight through onto the real root
  class (`RuntimeBackingSpec`'s own doc: "A Kotlin class's OWN methods... get NO module-class forwarder at
  all... called straight through TASTY onto their real root class"). This is Phase 53's explicit target
  ("declared on a class or interface, called... from Scala"), NOT Phase 51's.

**Recommendation:** scope Phase 51's own fixtures to top-level functions plus object/companion-member
functions only; explicitly leave genuine class-body instance-member suspend functions to Phase 53. Confirm this
reading early (Wave 0) rather than discovering a scope mismatch mid-implementation — it materially changes
which `RuntimeBackingKind` code path SUSPEND_FORWARD needs to touch first.

### `RuntimeBackingKind.SUSPEND_FORWARD`: two structurally different jobs depending on host shape

Given the scope clarification above, `SUSPEND_FORWARD`'s job splits into two cases with genuinely different
code shapes — both are needed for full Phase 51 coverage (top-level AND object/companion member):

1. **MODULE_FACADE-routed (top-level function, object/companion member)** — a Kettle-authored forwarder method
   must be ADDED to the facade (same as every other `Forwarder` entry) whose body loads the ordinary
   parameters, loads the trailing `Continuation` argument from its own local slot, and
   `INVOKESTATIC`/`INVOKEVIRTUAL`s the real Kotlin method — genuinely new bytecode-EMISSION work, closest
   precedent `DefaultForwarderRuntimeBacking`'s/`OperatorAliasRuntimeBacking`'s body-emission pattern (loads
   params from local slots in order, `INVOKE*`s the real host method). The forwarder's OWN descriptor and the
   real host method's descriptor should be IDENTICAL here (per the erasure proof — no divergence needed), so
   this is simpler than `DEFAULT_FORWARD`'s mask/dummy-value bridging, closer to a "plain passthrough forwarder
   with one extra trailing parameter."
2. **Direct-dispatch case (if any class-body member ends up in scope — see scope clarification; likely NOT
   Phase 51's job per the recommendation above)** — TASTY already calls straight onto the real class with no
   Kettle-authored intermediary at all, so there is nothing to GENERATE; `SUSPEND_FORWARD`'s only job here
   would be pure VERIFICATION: read the real compiled method's descriptor via ASM and assert it matches exactly
   what the mapper assumed when building the pickled TASTY signature, failing loud (a located skip) on
   mismatch — this is closer in spirit to the `verify()`-before-patch discipline every existing
   `RuntimeBackingSpec` writer already applies (per `RuntimeBackingSpec`'s own class KDoc: "the eventual writer
   treats kotlinc's own class file as the source of truth and reports a mismatch rather than emitting
   bytecode that lies") than to any existing forwarder-generation kind.

Both cases need the SAME "read the real ASM descriptor, fail loud on any mismatch" discipline ROADMAP SC2
names explicitly — case 1 needs it as a PRECONDITION before emitting the new forwarder body (to know exactly
what descriptor/dispatch instruction to emit); case 2 needs it as the ENTIRE mechanism (no generation at all).
Recommend: implement `SuspendRuntimeBacking.kt` (new `RuntimeBackingKind.SUSPEND_FORWARD` sibling to
`DefaultForwarderRuntimeBacking.kt`) scoped to case 1 first (matches the scope-clarification recommendation
above), with case 2 deferred to whichever phase actually needs class-body suspend members (Phase 53) unless
Wave 0's scope investigation finds Phase 51 genuinely needs it too.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Union-type TASTY encoding | A custom `ORtpt` tree-position tag, or a from-scratch union writer | `TastyFormat.ORtype()` (167) via a new `orType` function modeled 1:1 on the already-shipped `andType`/`andTypePicked` (`Scala3TreePickler.kt:881-911`) | `ORtype` has exactly one opcode, confirmed against the real `dotc` source this session — inventing a tree-position variant solves a problem that does not exist (Pitfall 10, milestone `PITFALLS.md`) |
| `using`-clause `GIVEN`-flagged `PARAM` shape | A new parameter-node kind for the trailing continuation | The EXACT existing `PARAM(name, type, GIVEN)` writer `contextClause` already uses (`Scala3TreePickler.kt:403-414`), called a second time for the new trailing field | `GIVEN` is a per-PARAM flag byte, not a per-clause-position mechanism — fully clause-position-agnostic already |
| `CoroutineSuspended` reachability from Kettle-emitted TASTY | A dedicated `$package`-qualified reference, or any special-casing for the mangled companion | A bare `Scala3TypeRef("dev.kettle.runtime", "CoroutineSuspended")`, identical shape to the existing `Scala3TypeRef.MIRROR` constant | The mangled name only matters for JVM value-level access from Kotlin source, which this phase's TASTY emission never does — see the resolved open question above |
| Suspend return-type descriptor erasure | Any code path that computes the union return's JVM descriptor FROM `T`'s own erasure rule (even as a fallback) | An unconditional, hardcoded `Ljava/lang/Object;` for every `isSuspend` DEFDEF's return descriptor | Verified this session against real `dotc` `TypeErasure.scala`/`TypeComparer.scala`: `T \| X` ALWAYS erases to `Object` regardless of T — see Code Examples |

**Key insight:** every piece of new TASTY-emitter machinery this phase needs is a small, position-scoped
extension of an already-shipped, already-proven mechanism (`ANDtype` → `ORtype`; leading `using` clause →
trailing `using` clause; `Forwarder`'s existing `hostDescriptor` divergence pattern → the SAME pattern, but this
phase's own erasure proof shows the RETURN half needs no divergence at all, only the trailing-parameter half
does).

## Common Pitfalls

(Full detail already captured in `.planning/research/PITFALLS.md` — not re-derived here. The single most
directly actionable item for THIS phase, now backed by a concrete source-level proof rather than an external
doc citation, is reproduced below.)

### Pitfall: Forced-boxing/erasure-descriptor mismatch for suspend-function return types
**What goes wrong:** Kettle's forwarder/facade descriptor computation reuses ordinary type-directed erasure
for a suspend function's return type, correctly emitting `I` for `suspend fun answer(): Int` in isolation but
producing a descriptor that does not match the REAL compiled Kotlin method (which is unconditionally
`Ljava/lang/Object;`, regardless of `T`).
**Why it happens:** this project's own established erasure logic generally tries to preserve primitive-ness
where the real bytecode does too — suspend is the one case where that instinct is wrong, and it's easy to
reuse the existing `Scala3TypeMapping`/`JvmDescriptors` machinery by habit rather than special-casing it.
**How to avoid:** hardcode `Ljava/lang/Object;` for the return component of any `isSuspend`-flagged
`Scala3DefDef`'s descriptor computation — verified this session (not merely asserted) to be the CORRECT choice
independent of `T`, because real scalac's OWN erasure of the pickled `T | CoroutineSuspended` union ALSO always
produces `Object` (see Code Examples) — the two sides of the wire agree by construction once this rule is
applied, with no divergence to bridge.
**Warning signs:** a `NoSuchMethodError`/`VerifyError` on JVM execution of specifically a primitive-returning
suspend fixture (while a `String`/reference-returning one works) — this project's own repeated bug shape
(`COMPANION-01/02`, `FBOUND-01`, `A10`) under a new name.
**Phase to address:** this phase (mapper/`JvmDescriptors`/pickler implementation) — one dedicated
`suspend fun answer(): Int`-shaped fixture, proven via real JVM execution (SC3), not typecheck-only.

## Code Examples

### `ORtype`'s real TASTY tag and grammar (verified this session, real local `dotc` checkout)

```scala
// Source: /Users/bartlomiejkozak/IdeaProjects/scala3/scala3/tasty/src/dotty/tools/tasty/TastyFormat.scala
// (grepped and read directly this session — same file the milestone-level STACK.md research already cited,
// independently re-confirmed here)
// ANDtype = 165 (already shipped, MULTIPLE_UPPER_BOUNDS)
// (166 reserved, unused — confirms no -tpt variant for AND either)
// ORtype  = 167  -- grammar: "ORtype Length left_Type right_Type -- left | right"
// (168 reserved, unused — confirms no -tpt variant for OR)
```
`TastyFormat.isTypeTreeTag` (the same file) does NOT list `ORtype` among the tree-position tags — confirming
`readTpt()`'s existing fallback (`if (isTypeTreeTag(nextByte)) readTree() else { readType(); wrap in TypeTree }`)
already handles a bare `ORtype` correctly at the `DEFDEF`'s `<returnType>` slot with zero new unpickler-side
work needed.

### Real dotc erasure proof: `T | CoroutineSuspended` always erases to `Object` (NEW this session)

```scala
// Source: /Users/bartlomiejkozak/IdeaProjects/scala3/scala3/compiler/src/dotty/tools/dotc/core/TypeErasure.scala
// apply(tp), the OrType branch (read directly this session):
case OrType(tp1, tp2) =>
  val e1 = this(tp1)
  val e2 = this(tp2)
  val result = if e1.isInstanceOf[WildcardType] || e2.isInstanceOf[WildcardType]
    then WildcardType
    else TypeComparer.orType(e1, e2, isErased = true)
  // ...
  result

// Source: .../core/TypeComparer.scala, orType(...) (read directly this session):
final def orType(tp1: Type, tp2: Type, isSoft: Boolean = true, isErased: Boolean = ctx.erasedTypes): Type = {
  val t1 = distributeOr(tp1, tp2, isSoft)
  if (t1.exists) t1
  else {
    val t2 = distributeOr(tp2, tp1, isSoft)
    if (t2.exists) t2
    else if (isErased) erasedLub(tp1, tp2)     // <-- this branch, always taken at erasure time
    else liftIfHK(...)
  }
}

// Source: .../core/TypeErasure.scala, erasedLub(tp1, tp2) (read directly this session):
// For tp1 = erased `Int` (a primitive-value classSymbol) and tp2 = erased `CoroutineSuspended`
// (an AnyRef-derived opaque type, classSymbol effectively Object-rooted):
//   tp2superclasses = tp1.baseClasses.filter(cls2.derivesFrom)
// Int's own baseClasses do not include anything CoroutineSuspended's erased classSymbol derives from
// (a JVM primitive shares no common ancestor below Object with a reference type) -> tp2superclasses is
// empty -> minimums.lastOption is None -> falls through to the final `case _ => defn.ObjectType` branch.
// Same result (Object) for T = String, T = a value-class-erased primitive, T = a bare type parameter, and
// T = Unit (isErasedToVoid does NOT trigger for an OrType unless the WHOLE union =:= Unit, which
// `Unit | CoroutineSuspended` never is).
```

**Conclusion, HIGH confidence (independently re-derived from real compiler source, not cited from any prior
research doc): `T | CoroutineSuspended` erases to `java.lang.Object` for every representable `T` this
milestone's Level-1 scope covers — primitive, reference, generic, or `Unit`.** This is the exact mechanism
that makes the real Kotlin ABI (always `Object` return) and the real Scala 3 consumer-side erasure of Kettle's
own pickled union type (also always `Object`) agree automatically, with zero divergence for Kettle's own
descriptor-computation code to bridge — it only needs to KNOW this and hardcode it, never derive it from `T`.

### Existing `andType` writer — the direct template for `orType`

```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:882-888
private fun andType(
    refs: List<Scala3TypeRef>,
    owner: Scala3ClassDef?,
    semantic: Boolean = false,
): ByteArray = refs.drop(1).fold(typeRef(refs.first(), owner, semantic)) { acc, r ->
    lengthFramed(TastyFormat.ANDtype(), acc + typeRef(r, owner, semantic))
}
// orType's shape: identical, TastyFormat.ORtype() in place of ANDtype(), exactly two operands (no fold
// needed — a suspend return type is always a binary union, never a chain).
```

### Golden-byte + real-scalac-readback test idiom (SC1's own acceptance mechanism)

```kotlin
// Source: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundShapeAcceptanceTest.kt
// (the direct template — hand-build a Scala3SourceUnit carrying the new shape, write it via
// Scala3TastyEmitter().writeTo(unit, outDir, createRootClassFile = true), then compile a real Scala 3
// consumer against it via ScalaOracle.compile(...) and assert success/failure + diagnostic content)
val ok = ScalaOracle.compile(
    mapOf("Use.scala" to consumerSource),
    tmp.resolve("out"),
    extraClasspath = listOf(dep),
    options = listOf("-Werror"),
)
assertTrue(ok.success, "scalac rejected the emitted shape:\n" + ok.output)
```
A new `UnionReturnTypeShapeAcceptanceTest`/`TrailingUsingClauseGroundTruthTest` pair, built exactly this way
over a HAND-BUILT `Scala3SourceUnit` (bypassing the mapper entirely), is the recommended Wave-0-or-early-Wave-1
spike to settle the `SPLITCLAUSE` placement question before wiring the mapper — mirrors this project's own
`ContextParameterGroundTruthTest`/`IntersectionBoundShapeAcceptanceTest` precedent exactly.

## State of the Art

| Old Approach (pre-this-phase) | New Approach (this phase) | When Changed | Impact |
|--------------------------------|----------------------------|---------------|--------|
| `isSuspend` extracted by both front-ends (Phase 49) but never consumed — a `suspend fun` derives IDENTICALLY to an ordinary function, silently wrong | `isSuspend` gates a new mapper branch synthesizing the trailing `Continuation[T]` clause and `T \| CoroutineSuspended` return | This phase | First point in the pipeline where `isSuspend` changes emitted output at all — closes the "silent, unsound pass-through" gap ROADMAP names as this milestone's whole reason to exist |
| `Scala3TreePickler.defDef()`'s `using` clause is leading-only (`CTXREC-01`) | A SEPARATE, additive trailing-`using`-clause capability, position-gated by `isSuspend`, sharing the same `PARAM(GIVEN)` node writer | This phase | `contextParams`' own documented "leading, precedes receiver/params" contract stays byte-identical and untouched; suspend's trailing Continuation is a genuinely new clause slot, never a reuse of `contextParams` (confirmed real-ABI-incompatible: Kotlin `context(...)` is leading, `Continuation` is trailing) |
| `JvmDescriptors`/erasure always tries to preserve `T`'s own primitive-ness where the real bytecode does too | A suspend-flagged DEFDEF's return descriptor is unconditionally `Object`, regardless of `T` | This phase | Closes Pitfall 9 (this milestone's own named highest-probability regression class) at its root, with a now-verified mechanism (dotc's own `erasedLub`) rather than an unverified assumption |

**Deprecated/outdated:** nothing prior is deprecated by this phase — every existing mechanism it touches
(`ANDtype`, leading `using` clauses, `Forwarder`'s descriptor-divergence pattern) stays exactly as-is for every
non-suspend caller; this phase is purely additive.

## Open Questions

1. **Exact `SPLITCLAUSE`-vs-none placement between a non-empty ordinary `params` clause and the new trailing
   `using` clause.**
   - What we know: the existing rule (`SPLITCLAUSE` separates two adjacent NON-EMPTY clauses; `EMPTYCLAUSE`
     is self-delimiting and needs none) is well-precedented for every OTHER clause boundary in this pickler.
   - What's unclear: a TRAILING (not leading) `using` clause has never been byte-measured against real scalac
     in this codebase. The `Continuation` clause is unconditionally non-empty (exactly one param, always), so
     the only real branch to measure is "ordinary params clause is non-empty" (needs `SPLITCLAUSE`) vs.
     "ordinary params clause is `EMPTYCLAUSE`" (self-delimiting, no separator) — but this needs a real
     golden-byte + readback confirmation, not an assumption, before locking in.
   - Recommendation: a small, dedicated ground-truth test (hand-built `Scala3SourceUnit`, both arity-0 and
     arity>0 cases) as an early Wave-0/Wave-1 task, before wiring the mapper.

2. **Whether Phase 51's own "member" scope (per the Goal statement, distinct from SC1's "top-level" and
   distinct from Phase 53's "class/interface members") truly means object/companion-member only.**
   - What we know: `KFunctionDecl.map`'s three call sites split cleanly into "MODULE_FACADE-routed, static-
     shaped dispatch" (object/companion members) vs. "direct-dispatch, no facade at all" (plain class-body
     instance members) — the latter is Phase 53's own explicitly stated target.
   - What's unclear: whether the ROADMAP author intended Phase 51 to ALSO cover plain class-body instance
     members (contradicting Phase 53's own separate scope), or whether "member" was meant loosely.
   - Recommendation: confirm this scope reading explicitly during planning (cheap — a one-line decision), and
     scope Phase 51's own fixtures to top-level + object/companion members only, consistent with SC1's literal
     "top-level" wording and Phase 53's separate existence.

3. **Whether `isSuspend`-gating needs to explicitly join the existing default-overload-synthesis early-return
   guard (`KotlinToScala3Mapper.kt:1351`, `if (isAbstract || contextParams.isNotEmpty()) return listOf(primary)`).**
   - What we know: the new trailing-continuation field is deliberately NOT part of `contextParams` (per the
     locked position-correctness decision), so this existing guard will NOT automatically catch a suspend
     function with default-valued parameters — it would fall through into the trailing-default-suffix-overload
     synthesis logic (`KotlinToScala3Mapper.kt:1354-1393`), which was built and measured against the
     non-suspend mask/dummy-value `$default`-forwarding ABI, with NO precedent for interacting with a trailing
     synthetic Continuation parameter.
   - What's unclear: whether that synthesis logic, unmodified, would silently mis-emit for a suspend+default
     combination, or whether it needs an explicit `|| isSuspend` addition to the guard (routing suspend+default
     straight to a named refusal, which SC4 explicitly permits as a fully acceptable outcome).
   - Recommendation: given the user's own SC4 guidance ("measure honestly, a named refusal is fully
     acceptable"), the pragmatic, LOW-risk choice is to add `isSuspend` to this early-return guard explicitly —
     refusing suspend+default-argument with a located diagnostic rather than risking a silently-wrong overload.
     This is Claude's own discretion per CONTEXT.md; flagged here as the recommended default, not a locked
     decision.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 Jupiter (already pinned project-wide, `libs.junit.jupiter`) |
| Config file | none dedicated — existing `tasks.test { useJUnitPlatform() }` blocks in `kettle-tasty-emitter/build.gradle.kts`, `kettle-mapper/build.gradle.kts` |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.*Suspend*"` and `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.*Suspend*"` |
| Full suite command | `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-model:test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|---------------|
| SUSPEND-02 (SC1) | Trailing `using Continuation[T]` + `T \| CoroutineSuspended` return pickled correctly, real scalac reads it back | golden-byte + real-scalac-readback acceptance | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.UnionReturnTypeShapeAcceptanceTest"` (new) | ❌ Wave 0 |
| SUSPEND-02 (SC1, positioning spike) | Trailing `using`-clause `SPLITCLAUSE` placement matches real scalac for both arity-0 and arity>0 hosts | golden-byte + real-scalac-readback | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.TrailingUsingClauseGroundTruthTest"` (new) | ❌ Wave 0 |
| SUSPEND-02 (SC2) | New `RuntimeBackingKind.SUSPEND_FORWARD` reads the real post-lowering descriptor via ASM, fails loud (located skip) on mismatch | unit (real-bytecode-backed) | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.classfile.SuspendRuntimeBackingTest"` (new) | ❌ Wave 0 |
| SUSPEND-02 (SC3) | `suspend fun answer(): Int`-shaped fixture, derived + compiled + executed on a real JVM, no `NoSuchMethodError`/`VerifyError` | integration (rung-3, real JVM execution) | `./gradlew :kettle-testkit:test --tests "*Suspend*PrimitiveReturn*"` (new fixture in the existing acceptance-test harness) | ❌ Wave 0 |
| SUSPEND-02 (SC4) | suspend+context-param, suspend+default-arg, suspend+value-class each measured: real JVM execution OR a named, located refusal | integration + unit (refusal diagnostics) | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendCompoundingFeatureTest"` (new) + `./gradlew :kettle-testkit:test --tests "*SuspendCompounding*"` for the passing case(s) | ❌ Wave 0 |
| SUSPEND-02 (mapper) | `isSuspend` synthesizes the trailing param + union return in `KFunctionDecl.map`; primitive-return descriptor hardcodes `Object` | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` (new, modeled on `ContextParameterMappingTest.kt`) | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** targeted `--tests` run for the file(s) touched (quick-run commands above).
- **Per wave merge:** `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-model:test` (the three
  modules this phase's own `src/main` work touches — matches this project's own dependency-scoped-gate
  precedent from v1.4 Phase 32/33).
- **Phase gate:** full three-module suite green, PLUS one real-JVM-execution run of the SC3/SC4 fixtures
  through `kettle-testkit` (rung-3, this project's own non-negotiable "measured, not typechecked" bar for any
  success criterion naming real execution), before `/gsd:verify-work`. Given this phase does NOT touch
  `kettle-compiler-plugin`/`kettle-metadata-frontend`/`kettle-consumer*`/`kettle-gradle-plugin` `src/main` at
  all (pure `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` engine work, matching the "frozen-engine
  boundary" every v1.7 phase so far has respected), the repo-wide both-legs blanket gate is not required for
  THIS phase's own gate — reserve it for Phase 55's milestone-closing acceptance run, consistent with how v1.4
  reserved its own full blanket gate for dedicated milestone-boundary phases.

### Wave 0 Gaps
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/UnionReturnTypeShapeAcceptanceTest.kt` — does
      not exist; the SC1 golden-byte + readback proof for the new `ORtype` writer.
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TrailingUsingClauseGroundTruthTest.kt` — does
      not exist; settles the `SPLITCLAUSE`-placement Open Question above before the mapper is wired.
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/SuspendRuntimeBacking.kt` — does not
      exist; the new `RuntimeBackingKind.SUSPEND_FORWARD` sibling to `DefaultForwarderRuntimeBacking.kt`.
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/SuspendRuntimeBackingTest.kt` — does
      not exist; mirrors `DefaultForwarderRuntimeBackingTest.kt`'s own structure.
- [ ] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` — does not exist; mirrors
      `ContextParameterMappingTest.kt`'s own structure for the new `isSuspend`-gated mapper branch.
- [ ] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendCompoundingFeatureTest.kt` — does not exist; SC4's
      three named-combination measurements (pass-or-refuse).
- [ ] A new real-JVM-execution fixture in `kettle-testkit` (or a dedicated new test class in whichever module
      already carries this project's own rung-3 acceptance-test harness) exercising `suspend fun answer(): Int`
      — SC3's own acceptance mechanism; no existing fixture in `examples/consumer-showcase` or `kettle-testkit`
      exercises `suspend fun` at all (confirmed by the milestone-level `SUMMARY.md`'s own gap finding, still
      true as of this session).
- [ ] Framework install: none — every framework needed (`JUnit 5`, `kctfork`, `ScalaOracle`/`Scala3TastyEmitter`
      test support) is already pinned and already used by the exact precedent tests this phase's new tests are
      modeled on.

## Sources

### Primary (HIGH confidence)
- Real local `dotc` compiler source, read directly this session:
  `/Users/bartlomiejkozak/IdeaProjects/scala3/scala3/tasty/src/dotty/tools/tasty/TastyFormat.scala` (`ORtype`=167,
  `ANDtype`=165, reserved 166/168, `isTypeTreeTag`), `.../compiler/src/dotty/tools/dotc/core/TypeErasure.scala`
  (`apply(tp)`'s `OrType` branch, `erasedLub`, `eraseResult`/`isErasedToVoid`), `.../core/TypeComparer.scala`
  (`orType(...)`, `isErased` branch calling `erasedLub`) — this session's own independent re-derivation of the
  "union return always erases to `Object`" finding, not cited from any prior research document
- This repo's own real source, read directly this session: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/
  emitter/pickle/Scala3TreePickler.kt` (full `defDef()`, `andType`/`andTypePicked`, `typeRef`/`selfAwareTpt`,
  clause-assembly order), `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (full file),
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/{RuntimeBackingPass,RuntimeBackingSpec,
  JvmDescriptors}.kt`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines
  1100-1450, `KFunctionDecl.map` in full, the three call sites), `kettle-mapper/.../Scala3TypeMapping.kt`
  (`tableStakesValueClassUnderlying`), `kettle-mapper/.../VarargOverloadDisambiguation.kt`,
  `kettle-runtime/src/main/scala/dev/kettle/runtime/{Continuation,CoroutineSuspended}.scala`,
  `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (`isSuspend` field, Phase 49)
- `.planning/phases/49-ground-truth-spike-suspend-detection/49-VERDICT.md` — the real suspend descriptor shape,
  quoted and consumed directly (`(...Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`)
- `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/50-GATE-EVIDENCE.md` (finding 4, the
  mangled-companion fact) — quoted and its scope resolved by this document
- `.planning/research/{STACK,ARCHITECTURE,PITFALLS,SUMMARY}.md` — this milestone's own 2026-09-23 domain
  research, built on directly rather than re-derived; every claim reused here is either cited or explicitly
  extended with new evidence this session
- `.planning/phases/51-suspend-abi-construction-base-mapping/51-CONTEXT.md` — locked decisions and codebase
  scout, copied verbatim into `<user_constraints>` above

### Secondary (MEDIUM confidence)
- The exact byte-level `SPLITCLAUSE` placement for a TRAILING `using` clause (Open Question 1) — reasoned by
  analogy to the existing, well-precedented leading-clause separator rule, not yet golden-byte-confirmed
  against real scalac; flagged explicitly as needing its own dedicated ground-truth test before implementation

### Tertiary (LOW confidence)
- None — every claim in this document is either a direct real-source citation (HIGH) or explicitly flagged as
  needing an in-phase spike before being trusted (MEDIUM, listed above)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new dependencies, every version already pinned and proven by Phases 49-50
- Architecture (pickler/mapper design): HIGH for the `ORtype`/`Forwarder`-pattern reuse and the union-erasure
  proof (independently re-derived from real `dotc` source this session); MEDIUM for the exact `SPLITCLAUSE`
  byte sequence and the exact `RuntimeBackingKind.SUSPEND_FORWARD` code split (both explicitly need an
  in-phase spike, per this project's own "measured, not assumed" discipline — the milestone research already
  flagged both as MEDIUM before this session, and this session's own investigation narrowed but did not fully
  close either gap)
- Pitfalls: HIGH — directly reuses the milestone-level `PITFALLS.md`'s own well-sourced research, with Pitfall
  9 (forced-boxing) now additionally backed by this session's own real-dotc-source proof

**Research date:** 2026-09-24
**Valid until:** stable for the remaining lifetime of this milestone (v1.7) unless the pinned `kotlinc`/
`tasty-core_3`/`scalac` versions change — no fast-moving external dependency involved; ~30 days is a reasonable
conservative estimate given this project's own release cadence

---
*Phase: 51-suspend-abi-construction-base-mapping*
*Research completed: 2026-09-24*
