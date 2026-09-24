# Phase 53: Suspend Class/Interface Members - Research

**Researched:** 2026-09-24
**Domain:** Routing Kotlin `suspend fun` class-body/interface-body members (concrete class member, abstract
interface member, interface default/JVM-default member, `open`/`override` virtual-dispatch member) through
Kettle's existing "no facade, called straight through TASTY onto the real root class" mechanism — closing the
one reserved-but-unimplemented `RuntimeBackingKind.SUSPEND_FORWARD` direct-root-patch hook Phase 51 left behind.
**Confidence:** HIGH for every architectural claim (all independently re-derived this session by reading this
repo's own current `kettle-mapper`/`kettle-tasty-emitter` source directly, not cited from a prior doc or
inferred by analogy) and for the `-jvm-default=all` finding (backed by this project's own prior, dated
milestone-level research, cross-referenced against the pinned kotlinc version). MEDIUM for the "pure
verification, zero new bytecode" expectation for all four SCs — strongly supported by direct-source evidence
below, but CONTEXT.md itself explicitly asks for this to be RE-CONFIRMED against a real compiled fixture before
being trusted, not assumed blindly, and this session did not compile a real fixture to close that gap.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Scope widened beyond ROADMAP's original SC1/SC2**
- Interface default (concrete-bodied) suspend methods are IN SCOPE (user's explicit call, 2026-09-24) — ROADMAP's
  original wording covered only "concrete member of class" and "abstract member of interface," saying nothing
  about a real JVM default method (`suspend fun` with a body, declared directly on a Kotlin `interface`). User
  chose to include this rather than defer it. New ROADMAP SC3.
- `open`/`override` suspend class members (virtual dispatch through a subclass) are IN SCOPE (user's explicit
  call, 2026-09-24) — also absent from the original ROADMAP wording. User chose to include this rather than
  defer it. New ROADMAP SC4. This means Phase 53 must prove that calling an `open suspend fun` through a
  base-typed reference from Scala dispatches to the real subclass override, not just that the method is callable
  at all.
- Both additions are recorded directly in ROADMAP.md's Phase 53 section (SC3/SC4) so downstream research,
  planning, and the closing gate treat them as first-class success criteria, not afterthoughts.

**Runtime-backing architecture for class-body suspend members**
- Per `51-RESEARCH.md` (lines 306-336) and `51-03-SUMMARY.md` (line 119)'s own explicit deferral: a genuine
  class-body suspend member's TASTY-emitted descriptor and its real post-lowering compiled descriptor should
  already be IDENTICAL (no bridging/forwarder needed, unlike the `MODULE_FACADE`-routed top-level/object case
  Phase 51 built `SUSPEND_FORWARD` for). Phase 53's runtime-backing job is expected to be **pure verification** —
  read the real compiled method's descriptor via ASM and assert it matches, failing loud on any mismatch — not
  new bytecode generation. `RuntimeBackingPass.kt`'s `SUSPEND_FORWARD` branch already has an explicit hook
  reserved for this ("a future Phase 53 direct-root-patch kind").
- Whether this verification-only behavior is implemented as a new `RuntimeBackingKind` or an extension of the
  existing `SUSPEND_FORWARD` handling is left to Claude's discretion — a technical implementation choice, not a
  founder-level decision. The architectural expectation above (verification-only, no new bytecode) should be
  measured/confirmed with a real fixture during planning or Wave 0, not assumed blindly — if a real compiled
  class-body suspend member's descriptor does NOT match TASTY's emission byte-for-byte, that is a genuine,
  surprising finding worth flagging loudly.

**Value-class-mangled-name compounding, re-measured (not re-decided)**
- The existing suspend+value-class refusal (`KotlinToScala3Mapper.kt` lines 1314-1324,
  `SUSPEND_VALUE_CLASS_COMPOUNDING`) is specific to `SuspendRuntimeBacking.verify`'s exact-name host lookup,
  measured against the `MODULE_FACADE`/facade-forwarder case. Class members route through a different
  runtime-backing path (per the decision above), so whether the same refusal fires, fires differently, or
  doesn't apply at all for a value-class-receiver class member must be RE-MEASURED honestly against Phase 53's
  real fixtures — not assumed to carry over unchanged. Same "measure honestly, named refusal is a fully
  acceptable outcome" policy as Phase 51's SC4 compounding scenarios.

### Claude's Discretion
- Exact new-`RuntimeBackingKind` naming (if a new kind is added) and its file layout (sibling to
  `SuspendRuntimeBacking.kt`, per the existing one-class-per-kind convention).
- Exact fixture set/shape for SC3 (interface default method) and SC4 (open/override virtual dispatch) beyond "at
  least one did-not-suspend and one did-suspend-and-resumed case for each," mirroring Phase 51/52's own fixture
  density.
- `$completion` naming/collision handling needs no new decision — already fixed and collision-safe
  (`KotlinToScala3Mapper.kt` lines 1360-1363), applies unchanged to members.

### Deferred Ideas (OUT OF SCOPE)
None — both scope questions raised during this discussion (interface default methods, open/override virtual
dispatch) were pulled IN rather than deferred, per explicit user choice. Extension functions (Phase 52, already
closed) and overloaded suspend/non-suspend pairs (Phase 54) remain out of this phase's scope as originally
planned.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SUSPEND-04 | A derived Scala 3 facade for a `suspend fun` declared on a class or interface, called (not implemented) from Scala, works identically to the top-level/member case (SUSPEND-02) — covering the dominant real-world shape (Room/Retrofit-style DAO and service interfaces) | This document's "Architecture Patterns" section gives the exact, already-reserved integration points (`RuntimeBackingSpec.allFor`'s spec list, `RuntimeBackingPass`'s `SUSPEND_FORWARD` branch) and the exact `Forwarder`-building template (`facadeForwarders`' own `suspendForwarders` block) the new direct-root-patch spec needs to mirror. The "Resolved" findings on `isAbstract`/`isTrait`/absent-override-tracking and the `-jvm-default=all` finding close the four biggest open design questions SC1-SC4 each depend on — all four success criteria are argued, with source citations, to require the SAME one piece of new engineering (a `SUSPEND_FORWARD` direct-root-patch spec + pass-branch implementation) plus fixtures, not four separate mechanisms. |

ROADMAP.md's own four success criteria for this phase (quoted verbatim per the phase description, the
authoritative acceptance bar — SC3/SC4 added by the widened scope, see `<user_constraints>` above):
1. A derived Scala 3 facade for a `suspend fun` declared as a concrete member of a Kotlin `class` is callable
   from Scala and executes correctly on a real JVM, both the did-not-suspend and did-suspend paths.
2. A derived Scala 3 facade for a `suspend fun` declared as an abstract member of a Kotlin `interface` (the
   dominant Room/Retrofit-style DAO/service shape) is callable from Scala against a real implementing instance,
   executed on a real JVM.
3. A `suspend fun` declared as a default (concrete-bodied) member of a Kotlin `interface` — a real JVM default
   method — is callable from Scala against a real implementing instance, both directly and via an override,
   executed on a real JVM.
4. An `open suspend fun` declared on a Kotlin class, overridden in a real subclass, dispatches virtually —
   calling it through the base type from Scala executes the subclass's override, not the base implementation —
   proven on a real JVM.
</phase_requirements>

## Summary

Phase 53 is, like Phase 52, primarily a **composition/extension-proof phase riding on already-shipped
machinery**, not a new-mechanism phase — but unlike Phase 52 (where the composition was already fully wired end
to end and only lacked a real-JVM test), Phase 53 has exactly **one genuine, reserved-but-unbuilt gap**: a
`RuntimeBackingKind.SUSPEND_FORWARD` spec that patches a class/interface's own real root class DIRECTLY (the
"no facade, called straight through TASTY" mechanism `DEFAULT_FORWARD`/`OPERATOR_ALIAS`/`CTOR_DEFAULT_FORWARD`
already use for genuine class-body members), plus the corresponding `RuntimeBackingPass.kt` branch, which today
is a literal placeholder that just prints a skip reason and does nothing (`RuntimeBackingPass.kt:180-191`).
Everything else — the mapper's `isSuspend`-driven trailing-Continuation/union-return synthesis
(`KFunctionDecl.map`), the pickler's trailing-`using`-clause + `ORtype` writer, the `isAbstract`-gated
placeholder-rhs mechanism that already makes a concrete class/interface member pickle as non-abstract — is
ALREADY fully shared, unconditional, member-vs-top-level-agnostic code, proven this session by direct source
reading (not analogy) to have **zero** branching on "is this a class/interface member."

This session's own direct-source investigation additionally found, with HIGH confidence, that **all four**
ROADMAP success criteria (concrete class member, abstract interface member, interface default/JVM-default
member, `open`/`override` virtual dispatch) are structurally the SAME one gap, not four separate problems:

1. **`isAbstract` already correctly distinguishes an abstract interface member from an interface DEFAULT
   (concrete-bodied) member** — both front-ends compute `isAbstract = function.modality == Modality.ABSTRACT`
   (`IrModuleExtractor.kt:401`, `MetadataMemberExtractor.kt:114`); a Kotlin interface default method's real
   modality is `OPEN`, never `ABSTRACT`, so `isAbstract` is already `false` for it — the pickler's existing
   placeholder-rhs mechanism (`Scala3TreePickler.kt:522-547`, "written ONLY when `!def.isAbstract`") already
   pickles it non-abstract, byte-identically to an ordinary class-body concrete method. **No mapper/pickler
   change is needed to distinguish SC2 from SC3** — the existing `isAbstract` gate already does it correctly,
   by construction, for suspend and non-suspend members alike.
2. **Kotlin 2.2+ (the pinned kotlinc 2.4.0) compiles interface functions to REAL JVM default methods BY
   DEFAULT** (`-jvm-default=all`, confirmed against this project's own prior, dated research —
   `.planning/milestones/v1.1-research/FEATURES.md:574-577`, itself citing the official Kotlin 2.2 What's New
   and Compatibility Guide docs) — meaning SC3's default method body compiles DIRECTLY into the interface's own
   `.class` file (`ACC_PUBLIC`, no `ACC_ABSTRACT`), NOT into a separate `Interface$DefaultImpls` bridge class
   (the pre-2.2 / `-jvm-default=disable` shape). This is the single most important external fact this phase
   depends on and was NOT previously verified anywhere in this milestone's research — it is what makes SC3
   reachable by the exact same "no facade, called straight through TASTY onto the real root class" mechanism
   SC1/SC2/SC4 already use, rather than needing a completely different `$DefaultImpls`-forwarding mechanism.
3. **Kettle tracks NO `isOpen`/`isFinal`/`isOverride`/`Modality` field anywhere in its model** (confirmed via a
   full-file grep of `KotlinDecls.kt` — `isAbstract` is the ONLY modality fact extracted, for
   `KClassDecl`/`KFunctionDecl`/`KPropertyDecl` alike) and the pickler writes **no `FINAL`/`OVERRIDE` TASTY
   flag anywhere** (confirmed via a full-file grep of `Scala3TreePickler.kt`). Every derived Scala 3 class/method
   is therefore ALREADY unconditionally non-final/overridable in Kettle's own emitted TASTY, regardless of the
   real Kotlin source's `open`/`final` modifier — a pre-existing, unrelated-to-suspend fact this phase does not
   need to fix. Consequently, an `open suspend fun`/`override suspend fun` pair (SC4) is mapped through the
   EXACT SAME `KFunctionDecl.map` pathway as any other concrete class-body suspend method, on BOTH the base and
   subclass, with zero override-specific code anywhere to interact with. Virtual dispatch itself is a real-JVM
   mechanism (`INVOKEVIRTUAL`/`INVOKEINTERFACE` resolves dynamically against the receiver's actual runtime
   class's vtable, built by kotlinc, not by Kettle) — Kettle's only job is making sure BOTH the base class's and
   the subclass's own derived TASTY signatures, and their real compiled descriptors, agree (the same
   descriptor-verification job SC1-SC3 already need).

**Primary recommendation:** Implement exactly ONE new piece of production code — a
`SUSPEND_FORWARD`-kind `RuntimeBackingSpec` built analogous to the existing `defaultForwardSpec`/
`operatorAliasSpec` pair (`RuntimeBackingSpec.kt:556-597`), collecting every `isSuspend` entry from
`classDef.methods` (abstract AND concrete alike — an abstract interface member's descriptor is still declared,
un-bodied, in the real interface `.class` file, and ASM's `SKIP_CODE` visitor still enumerates it) into a list
of `Forwarder`s targeting `rootInternalName` directly (mirroring `facadeForwarders`' own `suspendForwarders`
block, `RuntimeBackingSpec.kt:895-916`, `hostIsStatic = false`) — then implement `RuntimeBackingPass.kt`'s
already-reserved `SUSPEND_FORWARD` branch (`RuntimeBackingPass.kt:180-191`) to call
`SuspendRuntimeBacking.verify` (already exists, unchanged) against the real root class bytes for each entry,
collecting any mismatch into `skippedReasons`, and (per CONTEXT.md's own locked expectation) writing NO changed
bytes back — a pure, fail-loud verification pass. All four SCs' new fixtures then exercise this SAME new code
path. Confirm the "pure verification, zero bytecode divergence" expectation against one real compiled fixture
(ideally in Wave 0, per CONTEXT.md's own explicit ask) before finalizing this as the whole scope of the phase.

## Standard Stack

No new external dependency, no new internal module dependency. Every mechanism this phase needs is already
pinned and already shipped by Phases 44-52.

| Component | Status | Purpose | Why Standard |
|---|---|---|---|
| `KotlinToScala3Mapper.KFunctionDecl.map` (`kettle-mapper`) | Unmodified — already the single call site for class members, interface members, AND top-level/object functions (`mapClassDef` line 721, identically for `isTrait`/non-`isTrait`) | Produces the `Scala3DefDef` (trailing Continuation, union-erased-to-`Object` return, `isAbstract`) for every suspend class/interface member | Direct source reading this session confirms zero branching on member-vs-top-level anywhere in this function |
| `Scala3TreePickler.defDef()` (`kettle-tasty-emitter`) | Unmodified — the placeholder-rhs/`ABSTRACT`-flag mechanism (`Scala3TreePickler.kt:522-568`) is driven purely by `def.isAbstract`, with no owner-kind (class/interface/trait) special-casing at the DEFDEF level | Emits the correct non-abstract-vs-abstract TASTY shape for every one of SC1-SC4's member kinds | Confirmed via direct source reading: the ONLY owner-kind-sensitive pickling happens at the CLASS level (`isTrait` → `TRAIT` flag, `pickleClass`), never per-member |
| `RuntimeBackingSpec.buildDefaultForwarder`/`buildOperatorAlias` (`kettle-tasty-emitter`) | Unmodified — the direct TEMPLATE this phase's new spec-builder function should mirror (same `host = rootInternalName`, `receiverSource`/`hostIsStatic` shape) | Reference implementation for "patch/verify a genuine class-body member directly on its real root class, no facade" | Already proven, already shipped (Phases 44-50), exact structural precedent |
| `SuspendRuntimeBacking.verify` (`kettle-tasty-emitter`) | Unmodified, ALREADY EXISTS, currently only called from the `MODULE_FACADE`-routed `ModuleFacadeRuntimeBacking` path | The exact ASM-descriptor-readback verify function Phase 53's new direct-root-patch branch needs — ASM `ClassReader(SKIP_CODE)`, exact-name `hostName+hostDescriptor` lookup, `hostIsStatic` check | Built by Phase 51 specifically for a suspend forwarder's real-host verification; its `EXACT`-only `HostNameResolution` handling (its own KDoc: "a suspend member combined with a value-class name-mangled host is untested this phase and would simply fail this EXACT lookup, SKIPPED") is EXACTLY the honest-refusal shape CONTEXT.md asks Phase 53 to re-measure, not fix |
| `-jvm-default=all` (Kotlin 2.2+ default compiler behavior) | Not a Kettle-controlled setting — a pinned-kotlinc (2.4.0) DEFAULT, unconditional unless a fixture opts out with `-Xjvm-default=disable` | Makes a Kotlin interface's default (concrete-bodied) method compile as a REAL JVM 8 default method directly on the interface's own `.class` file | Confirmed via this project's own prior, dated milestone research (`FEATURES.md:574-577`), itself citing official JetBrains docs; NOT independently re-verified against a real compiled `.class` file this session — flagged as the single highest-value Wave 0 confirmation (see Open Questions) |

**Installation:** none — this phase is expected to touch only `kettle-tasty-emitter`'s
`classfile/RuntimeBackingSpec.kt` + `RuntimeBackingPass.kt` (the new spec-builder + the pass-branch
implementation) plus new test sources; no `build.gradle.kts`/`libs.versions.toml` change predicted.

**Version verification:** kotlinc `2.4.0` is the existing project-wide pin (`gradle/libs.versions.toml:47`,
`kotlinMetadataJvm`), unchanged from Phases 44-52; `-jvm-default=all` is that version's own default mode, not a
Kettle build-config knob to verify/bump.

## Architecture Patterns

### The reserved gap: `RuntimeBackingKind.SUSPEND_FORWARD`'s direct-root-patch case

`RuntimeBackingSpec.kt`'s own KDoc for `RuntimeBackingKind.SUSPEND_FORWARD` (lines 56-67) states explicitly:
> "...never `spec.kind` for any spec this phase (51) constructs... Reserved for a future Phase 53 direct-root-patched, genuine class-body-member kind; until one exists, a sidecar somehow carrying this kind is a safe, located no-op, never a crash."

`RuntimeBackingPass.kt:180-191`'s own `SUSPEND_FORWARD` branch is that literal placeholder today:
```kotlin
RuntimeBackingKind.SUSPEND_FORWARD -> {
    // ... Reserved for a future Phase 53 direct-root-patched, genuine
    // class-body-member kind; until one exists, a sidecar somehow carrying this
    // kind is a safe, located no-op, never a crash.
    skippedReasons += "kettle: ${spec.rootInternalName} carries " +
        "RuntimeBackingKind.SUSPEND_FORWARD as its own kind, which no current pass " +
        "backs directly -- see RuntimeBackingSpec.suspendForwarders instead; skipped"
}
```
Phase 53's whole job is closing this ONE reserved gap — no other reserved hook, TODO, or "future phase" comment
was found anywhere in `kettle-mapper`/`kettle-tasty-emitter`/`kettle-model` referencing Phase 53 during this
session's search.

### Recommended spec-builder (mirrors `defaultForwardSpec`/`operatorAliasSpec` exactly)

`RuntimeBackingSpec.kt:556-597` already has two structurally identical siblings for genuine class-body
(non-suspend) members, both built inside `allFor(unit)`:
```kotlin
val defaultForwardSpec = classDef
    ?.methods
    ?.filter { it.name != CONSTRUCTOR_NAME }
    ?.mapNotNull { def -> buildDefaultForwarder(def, host = rootInternalName, receiverSource = DefaultReceiverSource.ALOAD_THIS) }
    ?.takeIf { it.isNotEmpty() }
    ?.let { entries -> RuntimeBackingSpec(kind = RuntimeBackingKind.DEFAULT_FORWARD, rootInternalName = rootInternalName, moduleInternalName = "", simpleName = unit.rootName, defaultForwarders = entries) }
```
Phase 53's new `suspendVerificationSpec` (naming at Claude's discretion) should follow the IDENTICAL shape,
sourcing entries from `classDef?.methods?.filter { it.isSuspend }`, reusing `facadeForwarders`' own
already-proven `Forwarder`-building shape (`RuntimeBackingSpec.kt:895-916`, the `suspendForwarders` block) with
`host = rootInternalName`, `hostIsStatic = false` (a genuine class-body member is always an instance method —
`jvmOwnerIsStatic` is passed `false` at `mapClassDef`'s own `it.map(fullName, jvmOwnerIsStatic = false)` call
site, line 721), and `hostNameResolution = if (def.valueClassMangledHost) KOTLIN_VALUE_CLASS_MANGLED else EXACT`
— the SAME field that already carries CONTEXT.md's "re-measure, don't fix" expectation: a value-class-mangled
class-body suspend member will hit `SuspendRuntimeBacking.verify`'s own EXACT-only lookup and be SKIPPED with a
reason (matching Phase 51's own facade-case precedent) UNLESS the mapper-level `SUSPEND_VALUE_CLASS_COMPOUNDING`
refusal (below) already excludes it before it ever reaches this code at all.

**Important, not previously stated anywhere in this milestone's research: include BOTH abstract and concrete
suspend members in this list.** An abstract interface member (SC2) has no method BODY in the real compiled
`.class` file, but it DOES have a real, declared method (name+descriptor, `ACC_ABSTRACT`, no code) — ASM's
`ClassReader(SKIP_CODE)` visitor (the exact idiom `SuspendRuntimeBacking.readMembers` already uses) still
enumerates it via `visitMethod`, SKIP_CODE only omits the bytecode body, never the method declaration itself.
Verifying an abstract suspend interface member's descriptor this same way closes exactly the same
"forced-boxing/erasure-descriptor mismatch" regression class (Pitfall 9, this milestone's own named
highest-probability bug shape) for SC2 that Phase 51 already closed for the top-level case — there is no reason
to scope verification to concrete members only.

### Pass-branch implementation (mirrors `DEFAULT_FORWARD`'s own branch, but with no bytecode write)

`RuntimeBackingPass.kt:95-115`'s `DEFAULT_FORWARD` branch is the closest structural template:
```kotlin
RuntimeBackingKind.DEFAULT_FORWARD -> {
    when (val result = DefaultForwarderRuntimeBacking.apply(spec, Files.readAllBytes(rootClassFile))) {
        is BackingResult.Backed -> {
            Files.write(rootClassFile, result.value.rootBytes)
            backedFiles.add(rootClassFile)
            skippedReasons += result.value.skipped
        }
        is BackingResult.Skipped -> { skippedReasons += result.reason }
    }
}
```
Phase 53's new `SUSPEND_FORWARD` branch differs in exactly one way, per CONTEXT.md's own locked expectation
("pure verification... not new bytecode generation"): it should call `SuspendRuntimeBacking.verify` (unchanged,
already exists) for EACH entry in `spec.suspendForwarders` against `Files.readAllBytes(rootClassFile)`,
collecting any non-null reason into `skippedReasons`, and issue **no `Files.write` call at all** — there is no
`rootBytes`/augmented-class payload to write back, since nothing about the real root class's bytecode changes
(the TASTY signature is the only new artifact, and TASTY is written elsewhere, by `TastyAttributionPass`, not
by this pass). This is a genuinely different shape from every existing `BackingResult.Backed`-returning branch
(all of which DO write bytes) — whether to model this as a bespoke small loop directly in the `when` branch, a
`BackingResult<Unit>`-returning `SuspendRuntimeBacking.applyVerificationOnly(...)` companion function (closer to
the existing one-function-per-kind convention), or writing back byte-identical `rootBytes` for symmetry with
every other branch, is exactly the "new `RuntimeBackingKind` vs. extension" implementation choice CONTEXT.md
explicitly leaves to Claude's discretion.

### Resolved: `isAbstract` already correctly distinguishes SC2 (abstract interface member) from SC3 (interface default member)

Both front-ends compute the SAME rule, unconditional on owner kind:
```kotlin
// kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:401
isAbstract = function.modality == Modality.ABSTRACT,
// kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt:114
isAbstract = fn.modality == Modality.ABSTRACT,
```
A Kotlin interface member with a body (SC3's target) has `Modality.OPEN` (or `FINAL` if explicitly non-open),
never `ABSTRACT` — `isAbstract` is already `false` for it, exactly like an ordinary class-body concrete method.
`Scala3TreePickler.defDef()`'s placeholder-rhs mechanism (lines 522-547) is driven purely by `!def.isAbstract`:
a `false` `isAbstract` writes a `UNITconst` placeholder rhs (making dotc's own `rhsIsEmpty`-driven `Deferred`
inference correctly conclude "not abstract"), regardless of whether the owning `Scala3ClassDef.isTrait` is true
or false. **No new mapper/pickler code is needed to make SC3 pickle correctly** — the existing SC1/SC2
machinery, unconditionally, already produces the right shape once `isAbstract` is correctly read from the real
Kotlin modality (which it already is, pre-existing, unrelated to this phase).

### Resolved: interface default methods compile as REAL JVM default methods on the pinned kotlinc (not `$DefaultImpls`)

This project's own prior, dated milestone-level research already established this fact, cross-checked again
this session against the still-pinned kotlinc version:
> "[What's new in Kotlin 2.2](https://kotlinlang.org/docs/whatsnew22.html) — interface functions compile to real JVM default methods by default (`-jvm-default=all`); pinned kotlinc 2.4.0 inherits this" — `.planning/milestones/v1.1-research/FEATURES.md:574-575`

This is the single fact that makes SC3 reachable via the SAME "no facade, straight through TASTY onto the real
root class" mechanism SC1/SC2/SC4 use, rather than needing an entirely different `Interface$DefaultImpls`
static-bridge-method mechanism (the PRE-2.2 / explicit `-Xjvm-default=disable` shape, which this project has
never built any support for and which would be a materially larger scope than "verification only"). **This
fact was not independently re-verified against a real compiled `.class` file this session** — recommended as
the single highest-value Wave 0 confirmation (a `javap -p` on a real fixture's default-method interface,
confirming `ACC_PUBLIC` with no `ACC_ABSTRACT` and no companion `$DefaultImpls` class emitted) before relying on
it further (see Open Questions).

### Resolved: `open`/`override` (SC4) needs zero new mapper/pickler code — virtual dispatch is a real-JVM mechanism, not a Kettle one

Confirmed via a full-file grep of both `KotlinDecls.kt` (zero `isOpen`/`isFinal`/`isOverride`/`Modality` field
anywhere — `isAbstract` is the only modality fact extracted for any of `KClassDecl`/`KFunctionDecl`/
`KPropertyDecl`) and `Scala3TreePickler.kt` (zero `TastyFormat.FINAL()`/`TastyFormat.OVERRIDE()` call anywhere).
Every derived Scala 3 class and method is therefore unconditionally non-final in Kettle's own emitted TASTY
today, regardless of the real Kotlin source's `open`/`final` status — a pre-existing fact, unrelated to suspend,
not this phase's job to change. A base class's `open suspend fun foo()` and a subclass's `override suspend fun
foo()` are therefore each mapped through the EXACT SAME `KFunctionDecl.map` call (once per class, since
`mapClassDef`'s `functions` list only contains members DECLARED on that specific class — an unoverridden
inherited member simply never appears in a subclass's own list, matching ordinary Kotlin IR/metadata semantics),
producing two independent, structurally identical concrete-member `Scala3DefDef`s, each verified against its own
class's real compiled descriptor by the SAME new `SUSPEND_FORWARD` direct-root-patch mechanism above. At real
JVM execution, a Scala consumer's `b.foo()` call (where `b`'s static type is the base class) compiles to an
ordinary `INVOKEVIRTUAL`/`INVOKEINTERFACE`, which the JVM resolves DYNAMICALLY against `b`'s actual runtime
class's vtable — a vtable kotlinc itself already builds correctly for the real, already-compiled Kotlin
class hierarchy. **Kettle authors zero bytecode for this dispatch** (no forwarder, per the "no facade" rule) —
its only contribution is making sure the derived TASTY signature and the real compiled descriptor agree on BOTH
classes, which is precisely the SUSPEND_FORWARD verification job SC1-SC3 already need. SC4's own novel risk is
therefore not a design risk but a PROOF risk: `InheritanceAndVarianceAcceptanceTest.kt` (pre-existing, this
repo's own closest precedent) proves Kotlin class hierarchies TYPECHECK and WIDEN/NARROW correctly through
Kettle's derived TASTY, but proves ZERO actual overridden-METHOD EXECUTION anywhere — no existing test in this
repo calls a method through a base-typed reference and asserts the SUBCLASS's override actually ran. SC4's own
new fixture is genuinely the first real-JVM proof of this in the whole project, suspend or not.

### Resolved: the existing suspend+value-class refusal already covers class members unconditionally

`KotlinToScala3Mapper.kt:1314-1324`'s `SUSPEND_VALUE_CLASS_COMPOUNDING` refusal fires inside `KFunctionDecl.map`
itself — the SAME single call site every class/interface member, top-level function, and object/companion member
all flow through — with no `jvmOwnerIsStatic`/owner-kind condition anywhere in its guard (`if (isSuspend &&
valueClassMangledHost)`). A value-class-mangled-return-or-parameter suspend class member is therefore ALREADY
refused, unconditionally, before the function is ever added to `classDef.methods` at all — it can never reach
the new `SUSPEND_FORWARD` direct-root-patch spec in the first place. This means CONTEXT.md's "re-measure, don't
assume it carries over" instruction resolves to: **it does carry over, by construction, because it fires
upstream of the member/top-level split entirely** — the only genuinely open question is whether
`SuspendRuntimeBacking.verify`'s OWN `KOTLIN_VALUE_CLASS_MANGLED` handling (untested, per its own KDoc, "a
suspend member combined with a value-class name-mangled host is untested this phase and would simply fail this
EXACT lookup") would ALSO need to fire for some as-yet-unmeasured edge case the blanket mapper refusal doesn't
already catch — recommend one throwaway spike/fixture confirming the blanket refusal really does fire for a
value-class-erased suspend class member before assuming zero further work is needed here.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Descriptor verification for a genuine class-body suspend member | A new, bespoke ASM-reading verify function | `SuspendRuntimeBacking.verify` (already exists, already correct, already used by the `MODULE_FACADE` case) | Built by Phase 51 for exactly this ASM-descriptor-readback job; its `EXACT`-only `HostNameResolution` handling is already the right honest-refusal shape for a value-class-mangled edge case |
| Spec construction for a class-body member's runtime backing | A wholesale-new spec-building mechanism | `defaultForwardSpec`/`operatorAliasSpec`'s own established shape (`RuntimeBackingSpec.kt:556-597`) as the direct template | Two already-shipped, already-tested siblings solving the IDENTICAL "genuine class-body member, no facade, patch/verify `rootInternalName` directly" problem exist in this exact file |
| Interface-default-method bridging (`$DefaultImpls`) | Any static-bridge-method forwarding mechanism | Nothing — the pinned kotlinc's own `-jvm-default=all` default already compiles a real JVM 8 default method directly onto the interface's own `.class` file | Confirmed via this project's own prior research; building a `$DefaultImpls` bridge would be solving a problem that (on this pinned compiler version) does not exist — Wave 0 should CONFIRM this with a real fixture before ruling it out entirely, but should not pre-build the bridge speculatively |
| Virtual-dispatch/override-aware TASTY flags for SC4 | A new `OVERRIDE`/`FINAL` TASTY writer, or any mapper-level `isOpen`/`isOverride` tracking | Nothing — real JVM `INVOKEVIRTUAL`/`INVOKEINTERFACE` dispatch, resolved against kotlinc's own already-correct compiled vtable | Kettle authors zero bytecode for a direct-dispatch class member call; the JVM's own dynamic dispatch mechanism does the actual "call the right override" work, entirely outside Kettle's control or need for involvement |

**Key insight:** Phase 53's entire risk surface is "does one reserved-but-unbuilt verification hook, once built,
correctly cover four success criteria that this session's own source reading argues are the SAME underlying gap"
— the mapper/pickler machinery those four criteria depend on is already fully shared and unconditional. The
remaining work is one new spec-builder + one pass-branch implementation, then proof (real fixtures, real JVM
execution) for each of the four shapes.

## Common Pitfalls

### Pitfall 1: Assuming `-jvm-default=all` without confirming it against a real compiled fixture
**What goes wrong:** Building/testing SC3 against the assumption that a Kotlin interface default method always
compiles directly onto the interface's own `.class` file, without ever running `javap` (or an ASM scan) against
a REAL fixture compiled with the pinned kotlinc, and discovering only late (or never) that some interaction
(e.g. a suspend-specific lowering quirk, or a project-level compiler-plugin option this session did not find)
routes it through a `$DefaultImpls`-shaped bridge after all.
**Why it happens:** the `-jvm-default=all` fact is well-sourced (official JetBrains docs, cited by this
project's own prior research) but was never independently re-verified THIS session against a real `.class` file
— an easy trap given how confidently the milestone-level `FEATURES.md` doc states it.
**How to avoid:** as an early Wave 0/Wave 1 step, compile a minimal real Kotlin fixture (`interface Svc {
suspend fun greet(): String = "hi" }`) with the exact pinned kotlinc/plugin toolchain this project's test
harness already uses, and `javap -p -c` (or an ASM scan) the resulting `.class` file — confirm `greet` is
declared directly, `ACC_PUBLIC`, with a real code body, and no `Svc$DefaultImpls` class is emitted alongside it.
**Warning signs:** a `NoSuchMethodError`/`AbstractMethodError` on SC3's real-JVM execution, or a compiled
fixture unexpectedly producing an extra `$DefaultImpls`-suffixed `.class` file.
**Phase to address:** this phase, ideally Wave 0 (cheap, decisive, and gates whether SC3's scope is "verification
only" or materially larger).

### Pitfall 2: Scoping the new `SUSPEND_FORWARD` verification to concrete members only, missing SC2's abstract case
**What goes wrong:** Building the new spec-builder to only walk `classDef.methods.filter { it.isSuspend &&
!it.isAbstract }`, reasoning "an abstract method has no real dispatch target to verify against" — missing that
an abstract interface member's own descriptor IS declared (un-bodied) in the real compiled interface `.class`
file, and that verifying it closes the exact same forced-boxing/erasure-descriptor regression class Phase 51
already proved is this milestone's own highest-probability bug shape.
**Why it happens:** every OTHER existing direct-root-patch spec (`DEFAULT_FORWARD`/`OPERATOR_ALIAS`) implicitly
excludes abstract members already, because `def.defaultForward`/`def.operatorAlias` are never populated for an
abstract member in the first place (no data to forward) — it is easy to assume the same implicit exclusion
should apply here, when in fact SC2's whole point is that an abstract member's descriptor still needs verifying.
**How to avoid:** explicitly include BOTH `isAbstract` and non-`isAbstract` suspend members in the new spec's
entry list; do not filter on `isAbstract` at all (mirroring `facadeForwarders`' own `suspendForwarders` block,
which likewise applies to every `isSuspend` member regardless of abstractness).
**Warning signs:** SC2's own fixture typechecks but a primitive-returning abstract suspend DAO method
(`suspend fun count(): Int`) executes with a boxing/erasure mismatch that a dedicated verification pass would
otherwise have caught at build time.
**Phase to address:** this phase.

### Pitfall 3: Treating SC4 as requiring new mapper/pickler code because it "sounds like" it needs override-awareness
**What goes wrong:** Spending engineering effort adding an `isOverride`/`isOpen` field to `KFunctionDecl`/
`Scala3DefDef` and a corresponding `OVERRIDE`/`FINAL` TASTY flag writer, under the assumption that Scala 3's own
override-checking machinery requires it for correct virtual dispatch.
**Why it happens:** "override" sounds like a language-level modifier concern (which Scala DOES have, `override
def foo()`), inviting an instinct to represent it explicitly — but TASTY consumed from a pre-compiled
dependency is read structurally (member lookup + subtyping), not re-validated for "requires an explicit
override modifier" the way a same-project compilation would be; and the actual JVM dispatch bytecode a Scala
consumer's own call site compiles to is entirely a function of the STATIC type Kettle already correctly derives
(base vs. subclass), with the DYNAMIC resolution happening entirely inside the JVM's own vtable mechanism,
untouched by any Kettle-authored bytecode.
**How to avoid:** do not add any new mapper/pickler code for SC4 beyond what SC1/SC3 already need (the new
`SUSPEND_FORWARD` verification hook). Treat SC4 purely as a fixture-and-proof task confirming the
already-existing, unconditional mapping machinery composes correctly with a real two-class (base + override)
Kotlin hierarchy.
**Warning signs:** none expected if the recommendation above is followed — flagged pre-emptively because it is
the single most likely place a planner might over-scope this phase.
**Phase to address:** n/a (a pitfall to avoid causing, not one already present).

## Code Examples

### The reserved `SUSPEND_FORWARD` pass-branch placeholder this phase must implement

```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt:180-191
RuntimeBackingKind.SUSPEND_FORWARD -> {
    // Never spec.kind for any spec THIS phase (51) constructs -- a suspend
    // forwarder for a top-level/object/companion member lands on
    // spec.suspendForwarders on a MODULE_FACADE spec instead (backed by the
    // MODULE_FACADE branch below, see RuntimeBackingKind.SUSPEND_FORWARD's own
    // KDoc). Reserved for a future Phase 53 direct-root-patched, genuine
    // class-body-member kind; until one exists, a sidecar somehow carrying this
    // kind is a safe, located no-op, never a crash.
    skippedReasons += "kettle: ${spec.rootInternalName} carries " +
        "RuntimeBackingKind.SUSPEND_FORWARD as its own kind, which no current pass " +
        "backs directly -- see RuntimeBackingSpec.suspendForwarders instead; skipped"
}
```

### The direct template for the new spec-builder — `defaultForwardSpec` (non-suspend, already shipped)

```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:556-574
val defaultForwardSpec = classDef
    ?.methods
    ?.filter { it.name != CONSTRUCTOR_NAME }
    ?.mapNotNull { def ->
        buildDefaultForwarder(def, host = rootInternalName, receiverSource = DefaultReceiverSource.ALOAD_THIS)
    }?.takeIf { it.isNotEmpty() }
    ?.let { entries ->
        RuntimeBackingSpec(
            kind = RuntimeBackingKind.DEFAULT_FORWARD,
            rootInternalName = rootInternalName,
            moduleInternalName = "",
            simpleName = unit.rootName,
            defaultForwarders = entries,
        )
    }
```

### The `Forwarder`-building shape a suspend member already uses in the facade case (the template for the new direct-root-patch entries)

```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:895-916
val suspendForwarders = objectDef.methods.mapNotNull { def ->
    nullable {
        assume(def.isSuspend)
        val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
        assume(host.isNotEmpty())
        val descriptors = assumeNotNull(runCatching { VarargOverloadDisambiguation.descriptorsOf(def) }.getOrAbort())
        Forwarder(
            name = varargTargetNames[VarargOverloadDisambiguation.keyOf(def)] ?: def.name,
            descriptor = descriptors.facade,
            hostDescriptor = descriptors.host,
            varargElementInternalName = descriptors.varargElementInternalName,
            hostInternalName = host,
            hostIsStatic = def.jvmOwnerIsStatic,
            hostName = def.jvmMethodName ?: def.name,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
            hostNameResolution = if (def.valueClassMangledHost) HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED else HostNameResolution.EXACT,
        )
    }
}
```
Phase 53's new direct-root-patch builder needs the identical shape, sourced from `classDef.methods.filter { it.isSuspend }` instead of `objectDef.methods`, with `host = rootInternalName` and `hostIsStatic = false` fixed
(no `def.jvmOwnerIsStatic`/`objectDef.jvmFacadeInternalName` fallback needed — a class-body member's host is
always its own class, already known statically).

### `isAbstract`'s owner-agnostic placeholder-rhs mechanism (already correct for SC3, unchanged)

```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:541-547
val rhs = plain(
    if (!def.isAbstract) {
        buffer { it.writeByte(TastyFormat.UNITconst()) }
    } else {
        ByteArray(0)
    },
)
```
No `owner.isTrait` condition anywhere in this function — a concrete interface (default) method and a concrete
class method pickle byte-identically via this exact same code path.

### Existing structural precedent for the real end-to-end harness (non-suspend, abstract interface member)

```kotlin
// Source: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt
// (real metadata front-end -> mapper/emitter/attribution -> real Scala 3 consumer -> real JVM, non-suspend)
@Test
fun `interface implementation resolves through the interface type -- Greeter EnglishGreeter`(@TempDir tmp: Path) {
    val derived = derived(tmp)
    val src = """
        package kettle.consumer
        import kettle.core.Greeter
        import kettle.core.EnglishGreeter
        object GreeterConsumer {
          def run(): String = {
            val g: Greeter = new EnglishGreeter("bob")
            g.greet()
          }
        }
    """.trimIndent()
    // ... ConsumerJarOracle.assertRoundTrips(..., "hi bob")
}
```
`Greeter`/`EnglishGreeter` (`kettle-testkit/src/coreFixture/kotlin/kettle/core/Shapes.kt:12-21`) is this repo's
own closest structural sibling for SC2's fixture shape — a plain interface + implementing class, proven callable
through the interface type on a real JVM. Phase 53's own SC2 fixture is the direct suspend-adding twin of this.
No existing fixture anywhere in this repo combines a class hierarchy with actual overridden-method EXECUTION
(the closest, `InheritanceAndVarianceAcceptanceTest.kt`, proves only typecheck-level subtype widening/narrowing,
never a real dispatched call) — SC4's own new fixture is genuinely novel proof, not an adaptation of an existing
one.

## State of the Art

| Old Approach (pre-this-phase) | New Approach (this phase) | When Changed | Impact |
|---|---|---|---|
| `RuntimeBackingKind.SUSPEND_FORWARD` exists only as a NAMED classification attached to `MODULE_FACADE`/`CASE_CLASS` specs' own `suspendForwarders` field (Phase 51); as a top-level `spec.kind`, it is an inert placeholder | `SUSPEND_FORWARD` becomes a real, first-class `spec.kind` for a genuine class-body/interface-body member, verified (never bytecode-patched) directly against its own real root class | This phase | Closes the one reserved-but-unbuilt gap Phase 51 explicitly deferred; the sidecar wire format, `Forwarder` shape, and `SuspendRuntimeBacking.verify` logic all already support this without further change — only the spec-builder + pass-branch are new |
| A class/interface's own concrete or abstract suspend member has NO runtime-backing verification at all — its mapper-computed descriptor is trusted blind | Every class/interface-body `isSuspend` member (abstract or concrete) gets its real compiled descriptor read via ASM and compared, failing loud (a located skip) on mismatch | This phase | Closes Pitfall 9 (forced-boxing/erasure-descriptor mismatch, this milestone's own named highest-probability regression class) for the member case, exactly as Phase 51 already closed it for the top-level/facade case |
| No test in this repo executes a method call through a base-typed reference and asserts the runtime-dispatched SUBCLASS override actually ran | SC4's new fixture becomes the first such real-JVM proof in the whole project | This phase | Not suspend-specific in principle — this phase's own SC4 fixture happens to be the first place this gets proven, because it was never a prior phase's own success criterion |

**Deprecated/outdated:** nothing. Every mechanism this phase touches (`defaultForwardSpec`/`operatorAliasSpec`'s
own established pattern, `SuspendRuntimeBacking.verify`, the `isAbstract`-driven placeholder-rhs pickling) stays
exactly as-is for every existing caller; this phase is purely additive (one new spec kind's real implementation).

## Open Questions

1. **Whether the "pure verification, zero new bytecode" expectation genuinely holds for every one of SC1-SC4,
   confirmed against a REAL compiled fixture rather than argued from source reading alone.**
   - What we know: `51-RESEARCH.md`'s own real-dotc erasure proof (`T | CoroutineSuspended` always erases to
     `Object`) plus this session's own direct reading of `KFunctionDecl.map`/`Scala3TreePickler.defDef()`
     (zero owner-kind branching) strongly argue that a class/interface-body suspend member's TASTY-emitted
     descriptor and its real post-lowering compiled descriptor are identical, exactly as CONTEXT.md's own
     locked-decision section already expects.
   - What's unclear: this session did not compile a single real Kotlin fixture through the pinned toolchain to
     directly confirm this — it is argued from source, not measured, for THIS specific phase (Phase 51 DID
     measure the analogous top-level case directly).
   - Recommendation: CONTEXT.md itself already asks for this — make it literally the FIRST Wave 0 task: a
     minimal real fixture (`class C { suspend fun answer(): Int = 42 }`), real kotlinc compile, `javap -p -c`
     (or an ASM scan) confirming the real compiled descriptor, cross-checked against what
     `VarargOverloadDisambiguation.descriptorsOf` would compute for the equivalent mapped `Scala3DefDef`.

2. **Whether `-jvm-default=all` genuinely applies unmodified to THIS project's own compiler-plugin invocation
   (not just a bare `kotlinc` CLI invocation) — the compiler-plugin test harness could theoretically pass its
   own `-Xjvm-default=...` override that this session's grep did not find under a different flag spelling.**
   - What we know: this session's grep of every `build.gradle.kts`/`.kt` file for `Xjvm-default`/`jvmDefault`/
     `freeCompilerArgs` found no explicit override anywhere in `kettle-compiler-plugin`, `kettle-testkit`, or
     `kettle-consumer`'s own build configuration.
   - What's unclear: whether the Kettle compiler PLUGIN itself (as opposed to the Gradle Kotlin plugin, which
     is what `freeCompilerArgs` configures) could independently influence this at the `IrModuleExtractor`/
     `IrClass` level — considered unlikely (this is a kotlinc frontend/backend-lowering concern, not something
     a compiler-plugin `IrGenerationExtension` typically touches) but not exhaustively ruled out this session.
   - Recommendation: covered by Open Question 1's own Wave 0 fixture — the SAME real-compile step that confirms
     the descriptor-identity expectation also confirms (via `javap`) whether the pinned toolchain's ACTUAL
     compiled interface default method looks like SC3 needs it to.

3. **Exact `SuspendRuntimeBacking.verify` re-measurement for a value-class-mangled class-body suspend member —
   does the blanket mapper-level `SUSPEND_VALUE_CLASS_COMPOUNDING` refusal genuinely make this code path
   unreachable, or is there an edge case (e.g. a value-class PARAMETER, not return, on a class member
   specifically) the blanket refusal's own guard does not already cover?**
   - What we know: `KotlinToScala3Mapper.kt:1314`'s guard is `if (isSuspend && valueClassMangledHost)`, and
     `valueClassMangledHost` is set `true` by EITHER an erased return type OR ANY erased parameter type
     (`KotlinToScala3Mapper.kt:1229,1234`) — this appears to be a complete, owner-agnostic guard.
   - What's unclear: whether this session's reading missed a narrower code path (e.g. a class member whose
     value-class erasure happens through a different, not-yet-found branch) that could still reach the new
     `SUSPEND_FORWARD` spec with a value-class-mangled host.
   - Recommendation: one small, cheap fixture (a class-body `suspend fun` taking or returning a `@JvmInline
     value class`) as a negative-control test, confirming the mapper-level refusal fires with the EXPECTED
     `SUSPEND_VALUE_CLASS_COMPOUNDING` diagnostic and the function never reaches `classDef.methods` at all —
     closing CONTEXT.md's own explicit "re-measure, don't assume" ask cheaply.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 Jupiter (already pinned project-wide, `libs.junit.jupiter`) |
| Config file | none dedicated — existing `tasks.test { useJUnitPlatform() }` blocks in each module's `build.gradle.kts` |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.*Suspend*"` (unit/spec-level) |
| Full suite command | `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| SUSPEND-04 (SC1) | Concrete class member `suspend fun`, real JVM execution, both did-not-suspend and did-suspend paths | integration (real kotlinc → plugin → scalac → JVM) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest"` (new, modeled on `SuspendAbiConstructionAcceptanceTest.kt`) | ❌ Wave 0 |
| SUSPEND-04 (SC2) | Abstract interface member `suspend fun` (Room/Retrofit DAO shape), real implementing instance, real JVM | integration (real kotlinc → plugin → scalac → JVM) | same new test class, an additional `@Test`/sibling method, modeled on `CoreSurfaceProofTest`'s `Greeter`/`EnglishGreeter` shape | ❌ Wave 0 |
| SUSPEND-04 (SC3) | Interface DEFAULT (concrete-bodied) suspend member, callable both directly (unoverridden) and via a real override, real JVM | integration (real kotlinc → plugin → scalac → JVM) | same new test class, two `@Test` methods (direct + override) | ❌ Wave 0 |
| SUSPEND-04 (SC4) | `open suspend fun`/`override suspend fun`, called through the BASE type, dispatches to the SUBCLASS's real override, real JVM | integration (real kotlinc → plugin → scalac → JVM) | same new test class, one `@Test` asserting the subclass's own distinguishable return value | ❌ Wave 0 |
| SUSPEND-04 (runtime-backing) | New `RuntimeBackingKind.SUSPEND_FORWARD` direct-root-patch spec verifies every class/interface-body suspend member's real descriptor, fails loud on mismatch, writes no bytecode | unit (real-bytecode-backed) | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.classfile.ClassMemberSuspendRuntimeBackingTest"` (new, modeled on `DefaultForwarderRuntimeBackingTest.kt`) | ❌ Wave 0 |
| SUSPEND-04 (mapper, negative control) | Value-class-mangled class-body suspend member is refused with `SUSPEND_VALUE_CLASS_COMPOUNDING`, never reaches `classDef.methods` | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` (extend existing) | ❌ Wave 0 (new test method in an existing file) |

### Sampling Rate
- **Per task commit:** targeted `--tests` run for the file(s) touched (quick-run command above).
- **Per wave merge:** `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-compiler-plugin:test`
  (the three modules this phase's own `src/main` work is predicted to touch).
- **Phase gate:** the new end-to-end test class green on the default Scala leg at minimum, PLUS the new
  `ClassMemberSuspendRuntimeBackingTest` unit suite green, before `/gsd:verify-work` — matching Phase 51/52's own
  "blanket both-legs gate reserved for Phase 55's milestone-closing acceptance run" precedent
  (`51-VALIDATION.md`), since this phase is not predicted to touch `kettle-metadata-frontend`/`kettle-consumer*`/
  `kettle-gradle-plugin` `src/main` at all.

### Wave 0 Gaps
- [ ] A real, minimal compiled fixture (`javap`/ASM-confirmed) proving the "pure verification, zero new
      bytecode" expectation AND the `-jvm-default=all` interface-default-method shape — the single highest-value
      confirmation step this document recommends running FIRST, before any production code changes (Open
      Questions 1-2).
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — new
      spec-builder function (naming at Claude's discretion) mirroring `defaultForwardSpec`/`operatorAliasSpec`,
      producing a `RuntimeBackingKind.SUSPEND_FORWARD` spec from `classDef.methods.filter { it.isSuspend }`.
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` — the
      `SUSPEND_FORWARD` branch (lines 180-191) needs its real implementation (verify-only, per the locked
      decision), replacing today's unconditional-skip placeholder.
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ClassMemberSuspendRuntimeBackingTest.kt`
      — does not exist; mirrors `DefaultForwarderRuntimeBackingTest.kt`'s own structure for the new spec+pass
      behavior.
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt` (or
      equivalent new file/sibling methods) — does not exist; SC1-SC4's own real end-to-end proof, modeled on
      `SuspendAbiConstructionAcceptanceTest.kt` (real-JVM suspend idiom) + `CoreSurfaceProofTest`'s `Greeter`/
      `EnglishGreeter` shape (interface/implementation idiom) + a new base/subclass fixture for SC4 (no existing
      precedent for the latter anywhere in this repo).
- [ ] A negative-control test confirming `SUSPEND_VALUE_CLASS_COMPOUNDING` fires for a value-class-mangled
      class-body suspend member (Open Question 3) — new test method in an existing `SuspendMappingTest.kt`-style
      file.
- [ ] Framework install: none — every framework needed (JUnit 5, `ScalaOracle`, `KettleEmittedClasspath`,
      `ConsumerJarOracle`, `TastyInspector`) is already pinned and already used by the exact precedent tests this
      phase's new tests are modeled on.

## Sources

### Primary (HIGH confidence)
- This repo's own real source, read directly this session:
  `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (`KFunctionDecl.map` in full,
  `mapClassDef` lines 700-882, the three `it.map(fullName, jvmOwnerIsStatic = false)` call sites, both suspend
  compounding refusals),
  `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (full-file grep for
  `isOpen`/`isFinal`/`Modality`/`isAbstract` — confirming `isAbstract` is the only modality fact tracked),
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (`defDef()` in full,
  full-file grep for `FINAL()`/`OVERRIDE()` — confirming neither is ever written),
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/{RuntimeBackingSpec,RuntimeBackingPass,
  SuspendRuntimeBacking,DefaultForwarderRuntimeBacking,BackingResult}.kt` (full spec-builder/pass-branch
  architecture, the `SUSPEND_FORWARD` reserved-hook KDoc and placeholder branch, the `Forwarder`-building
  templates for both the facade and direct-root-patch cases),
  `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` +
  `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` (both front-ends'
  `isAbstract = ... == Modality.ABSTRACT` computation),
  `kettle-testkit/src/coreFixture/kotlin/kettle/core/Shapes.kt` +
  `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt` (the `Greeter`/
  `EnglishGreeter` real-JVM interface-implementation precedent),
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InheritanceAndVarianceAcceptanceTest.kt` (confirming
  the exact scope/limit of this repo's existing inheritance-hierarchy proof — typecheck/widen/narrow only, no
  overridden-method execution anywhere)
- `.planning/milestones/v1.1-research/FEATURES.md:574-577` — this project's own prior, dated research citing the
  official Kotlin 2.2 What's New / Compatibility Guide docs for the `-jvm-default=all` default-mode fact
- `gradle/libs.versions.toml:47` — the pinned `kotlinMetadataJvm = "2.4.0"` version, confirming the `-jvm-default`
  finding applies to the actually-pinned compiler
- `.planning/phases/51-suspend-abi-construction-base-mapping/51-RESEARCH.md` — the real-dotc union-erasure proof
  (`T | CoroutineSuspended` always erases to `Object`) this phase's own descriptor-identity argument builds on,
  and the original `SUSPEND_FORWARD`/scope-split reasoning this phase directly extends
- `.planning/phases/52-suspend-extension-functions/52-RESEARCH.md` — the direct methodological precedent for
  this document's own "argue orthogonality from direct source reading, then require a real-JVM proof, not
  analogy alone" structure
- `.planning/phases/53-suspend-class-interface-members/53-CONTEXT.md` — locked decisions, codebase scout, and
  the widened SC3/SC4 scope, copied verbatim into `<user_constraints>` above
- `.planning/REQUIREMENTS.md`, `.planning/STATE.md` — SUSPEND-04's full wording, traceability, and current
  milestone position

### Secondary (MEDIUM confidence)
- The "pure verification, zero new bytecode" expectation for all four SCs (this document's own Primary
  Recommendation) — strongly argued from direct source reading (HIGH confidence for the SOURCE claims
  themselves) but not yet confirmed against one real compiled fixture this session, exactly as CONTEXT.md's own
  locked-decision section anticipates and explicitly asks to be re-confirmed (Open Question 1)
- The `-jvm-default=all` applicability to THIS project's own compiler-plugin invocation specifically (as opposed
  to a bare `kotlinc` CLI) — sourced from official docs + this project's own prior research, but not
  independently re-verified against a real compiled `.class` file this session (Open Question 2)

### Tertiary (LOW confidence)
- None — every claim in this document is either a direct real-source citation (HIGH) or an explicitly flagged,
  reasoned recommendation pending a Wave 0 real-fixture confirmation (MEDIUM, listed above).

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new dependencies; every mechanism already pinned and already shipped by Phases
  44-52
- Architecture (the "one reserved gap closes all four SCs" thesis): HIGH for the SOURCE-LEVEL claims
  (independently re-derived this session by reading `KotlinToScala3Mapper.kt`, `Scala3TreePickler.kt`,
  `RuntimeBackingSpec.kt`/`RuntimeBackingPass.kt` directly — not cited from a prior doc or inferred by analogy);
  MEDIUM for the "this is therefore sufficient, zero new bytecode needed" CONCLUSION, which CONTEXT.md itself
  explicitly asks to be re-confirmed against a real fixture before finalizing (not yet done this session)
- Pitfalls: HIGH for Pitfalls 2-3 (directly reasoned from this session's own source reading); MEDIUM for Pitfall
  1 (the `-jvm-default=all` fact is well-sourced from this project's own prior research but not independently
  re-verified against a real `.class` file this session)

**Research date:** 2026-09-24
**Valid until:** stable for the remaining lifetime of this milestone (v1.7) unless the pinned kotlinc/
`tasty-core_3`/scalac versions change — no fast-moving external dependency involved; ~30 days is a reasonable
conservative estimate given this project's own release cadence, though this phase's own likely execution window
is much shorter than that.

---
*Phase: 53-suspend-class-interface-members*
*Research completed: 2026-09-24*
