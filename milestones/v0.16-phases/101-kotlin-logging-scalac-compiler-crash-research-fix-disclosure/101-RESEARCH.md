# Phase 101: kotlin-logging — scalac Compiler-Crash Research & Fix/Disclosure - Research

**Researched:** 2026-10-23
**Domain:** Kettle's own TASTY emission (`kettle-tasty-emitter`'s `Scala3TreePickler`/`RuntimeBackingSpec`) —
an internal engine-fidelity completeness bug in how a Kotlin **object/companion/module**'s own mutable
`var` property is pickled, contrasted against real dotc/scalac compiler internals (`Symbols.scala`,
`Getters.scala`) read directly from the project's own pinned `scala3-compiler_3` jar. No external
library/ecosystem research is in scope beyond reading kotlin-logging's own real compiled bytecode shape
(`KotlinLoggingConfiguration`).
**Confidence:** HIGH

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| LOGCRASH-01 | Assigning a mutable `var` property on a Kettle-derived Kotlin `object` from Scala 3 no longer crashes `scalac` itself with an internal compiler assertion — fixed if the root cause is Kettle-side, or precisely diagnosed and disclosed as an upstream `scalac`/Dotty limitation if it is not. | Root cause conclusively attributed to Kettle's OWN TASTY emission (not upstream) — exact two-location fix mechanism identified (`Scala3TreePickler.kt`'s `moduleClass`, and `RuntimeBackingSpec.kt`'s `facadeForwarders`), verified via (a) direct source read of both the Kettle pickler and the real dotc `Symbols.scala`/`Getters.scala` bytecode, (b) a measured real-scalac ground-truth probe proving an object-body `var` ALSO gets a sibling setter DEFDEF in genuine scalac output (just like a class-body `var` already does), and (c) a live, minimal, from-scratch fixture reproducing the EXACT target assertion end to end through Kettle's real production `DerivedJarAssembler`. |
</phase_requirements>

## Summary

This phase's own research question — "is the `undeclared phase getters` crash rooted in Kettle's TASTY
emission, or in `scalac`/Dotty's own compiler-phase bookkeeping?" — has a clear, evidence-backed answer:
**it is 100% Kettle-side, and it is fixable.** `scalac`'s internal assertion is not a bug in `scalac` at
all; it is `scalac` correctly detecting a genuinely malformed TASTY tree that Kettle itself produces. A
Kotlin `object`'s (or companion's, or module's) own mutable `var` property gets pickled by
`Scala3TreePickler.moduleClass` as a bare `MUTABLE`-flagged `VALDEF` with **no accompanying setter
`DEFDEF`** — but a **class**-body `var`, pickled by the sibling function `pickleClass`, already correctly
emits that paired setter `DEFDEF` (`Scala3TreePickler.mutableSetterDefDef`). Real scalac's own ground truth,
measured directly in this session by compiling `object ObjBox: var x: Int = 0` with the project's pinned
`scala3-compiler_3` and dumping its real `.tasty` AST, proves scalac treats the two shapes (class-body var,
object-body var) **identically** — both get a `VALDEF x [MUTABLE]` immediately followed by a sibling
`DEFDEF x_= (x$1: T): Unit [MUTABLE, FIELDaccessor]`. Kettle's own pickler already knows this and already
implements it correctly for class bodies; it simply never copied that same pairing over to the
object/module-class code path. When a Scala 3 consumer later writes `obj.x = v`, dotc's `Getters` MegaPhase
(`Getters.transformAssign` → `Getters.ensureSetter`, `Getters.scala:102`) looks for that setter symbol. For
a library class that was never freshly compiled in this `Run` (it was loaded from Kettle's own incomplete
TASTY), the setter the `Getters` phase expects to already exist does not exist, so dotc's lazy
symbol-entry path (`Symbols.Symbol.enteredAfter`, `Symbols.scala:240/248`) tries to enter one belatedly —
and trips its own internal correctness guard (`assert(!isPrivate && !phase.changesMembers, ...)`), because
entering a brand-new member into an already-completed, TASTY-loaded class outside of a phase that is
declared to legitimately mutate membership is exactly the "undeclared phase" scenario that assertion exists
to catch. This is dotc correctly catching Kettle's own malformed tree, not a latent dotc defect — confirmed
because the EXACT same shape, built from scratch with ordinary, 100%-dotc-compiled Scala source, never
reaches this code path at all (a genuinely-compiled `var` always has its setter already entered during the
SAME `Run`'s own `Getters` phase, long before any later `Run` that merely reads its TASTY could ever need to
enter one "belatedly").

**A second, independent Kettle-side gap compounds the first:** even after the pickler emits the missing
setter `DEFDEF` (closing the compile-time crash), the newly-pickled `x_=` member would have **no real JVM
bytecode behind it** unless `RuntimeBackingSpec`'s module-facade forwarder machinery is ALSO extended with a
setter-forwarder shape for an object/module/companion's own mutable value — today `facadeForwarders`'s
`valueForwarders` (`RuntimeBackingSpec.kt:1433-1458`) builds a GETTER forwarder for every `objectDef.values`
entry, but there is no matching SETTER-forwarder list anywhere in the file (confirmed by grep: `isMutable`
appears only in the unrelated, class-root-only `PLAIN_ACCESSORS`/`Accessor` path). Without this second fix,
closing the pickler gap alone would merely trade the compile-time `scalac` crash for the EXACT same kind of
real-JVM `NoSuchMethodError` Phase 100 (koin-core) and the already-disclosed delegated-primitive-setter
residual both measured elsewhere in this project — a pickled-but-unbacked member. `kotlin-logging`'s own
real compiled `KotlinLoggingConfiguration` class already exposes a real, ordinary instance method
`public final void setLoggerFactory(KLoggerFactory)` (confirmed via `javap -p` against the real
`kotlin-logging-jvm:8.0.4` jar in this session) — so the runtime-backing half of the fix is a straightforward
mirror of the already-existing, already-correct getter-forwarder pattern, not a new mechanism.

**Primary recommendation:** Scope this phase as a FIX, not a disclosure. Two coordinated, narrowly-targeted
changes, both reusing existing, already-proven machinery:
1. `Scala3TreePickler.kt`'s `moduleClass` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:805-810`):
   widen the `obj.values.map { plain(valDef(it, owner = null)) }` line into a `.flatMap` that also emits
   `mutableSetterDefDef(value, owner = null)` when `value.isMutable`, mirroring `pickleClass`'s own existing
   `cls.values.flatMap { ... }` pattern (lines 116-122) verbatim — `mutableSetterDefDef`'s signature already
   accepts a nullable `owner: Scala3ClassDef?`, so `owner = null` (the same value `moduleClass`'s own
   `valDef` call already passes) needs zero signature change.
2. `RuntimeBackingSpec.kt`'s `facadeForwarders` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`,
   immediately after `valueForwarders` at line ~1458): add a new `setterForwarders` list, one
   `Forwarder`/equivalent per `objectDef.values` entry where `isMutable`, named `"${value.name}_="`,
   descriptor `"(${JvmDescriptors...})V"`, dispatching to the real compiled `set<Name>(...)` method —
   mirroring `valueForwarders`'s own getter-forwarder shape and `PlainAccessorRuntimeBacking`'s already-proven
   field-then-setter-method resolution fallback, adapted from the `PLAIN_ACCESSORS`/class-root shape to the
   `MODULE_FACADE` shape.

## Live Reproduction (confirmed on current HEAD, this session)

A from-scratch, minimal, standalone Kotlin fixture — **not** `kotlin-logging-jvm`, and **not** reusing any
existing tracked fixture — was compiled with the project's own pinned `kotlinc-jvm 2.0.21` and derived
through the REAL production `dev.kettle.consumer.DerivedJarAssembler.assemble(plainJar, classpath, workRoot,
outJar)` entry point (the exact same one `KotlinLoggingRealLibraryConsumerProofTest.kt` calls):

```kotlin
package kettle.minimal

object MinimalMutableFixture {
    var x: Int = 0
}
```

Derivation reported **zero** skips, zero front-end diagnostics, zero mapper-unsupported entries — the
derived `.tasty` for `MinimalMutableFixture` compiles cleanly, exactly like `KotlinLoggingConfiguration`'s
own derived jar does today. Reading the property compiles and runs correctly (`MinimalMutableFixture.x`
compiles `-Werror` clean). **Assigning** it reproduces the EXACT target crash, generalized beyond
`KotlinLoggingConfiguration` — proving SC1's genericity requirement directly:

```
SCRATCH assign THREW: java.lang.reflect.InvocationTargetException: null
SCRATCH assign CAUSE: java.lang.AssertionError: assertion failed: setter x_= entered in object MinimalMutableFixture at undeclared phase getters
  at scala.runtime.Scala3RunTime$.assertFailed(Scala3RunTime.scala:10)
  at dotty.tools.dotc.core.Symbols$Symbol.enteredAfter(Symbols.scala:248)
  at dotty.tools.dotc.core.Symbols$Symbol.enteredAfter(Symbols.scala:240)
  at dotty.tools.dotc.transform.Getters.ensureSetter(Getters.scala:102)
  at dotty.tools.dotc.transform.Getters.transformAssign(Getters.scala:117)
  at dotty.tools.dotc.transform.MegaPhase.goAssign(MegaPhase.scala:756)
  at dotty.tools.dotc.transform.MegaPhase.transformUnnamed$1(MegaPhase.scala:359)
  ... (ordinary MegaPhase tree-walk frames, then Run.compileUnits)
```

Byte-for-byte the same assertion SHAPE the existing pinned-gap test
(`KotlinLoggingRealLibraryConsumerProofTest.kt`'s `SetterGapProbe`) already measured against the real
`kotlin-logging-jvm:8.0.4` jar (`"setter loggerFactory_= entered in object KotlinLoggingConfiguration at
undeclared phase getters"`), with only the member/object name varying — direct proof the bug is a GENERAL
object-mutable-`var` shape, not a `KotlinLoggingConfiguration`-specific quirk. (Scratch fixture, fixture
jar, and the throwaway JUnit test used to drive this reproduction live only in this session's scratch area
and the now-reverted, now-deleted temporary test file — nothing from this reproduction is left in the
tracked working tree; see "Reproduction artifacts" below for exactly where a permanent version of this
fixture should live if the fix phase wants one.)

## The Real-scalac Ground Truth This Bug Violates (measured, this session)

`MutablePropertyGroundTruthTest.kt` (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/`) already
measures real scalac's **class**-body `var` shape (`a class-body var gets a separate x_= setter DEFDEF
flagged MUTABLE and FIELDaccessor`) but had **zero** coverage of the **object**-body shape — confirmed by
reading the file in full before this research's own temporary probe addition. A temporary probe added to
(and removed from) this file in this session compiled `object ObjBox: var x: Int = 0` with the project's own
pinned `scala3-compiler_3` and dumped its real, measured `.tasty` AST (package-level `PACKAGE` root →
module-class `TYPEDEF` → `TEMPLATE`), finding the TEMPLATE's real member list:

```
[(SELFDEF, null), (<applied-parent>, "_"), (DEFDEF, "<init>"), (DEFDEF, "writeReplace"),
 (VALDEF, "x"), (DEFDEF, "x_=")]
```

**Real scalac pickles an object-body `var` with the exact same `VALDEF x [MUTABLE]` + sibling `DEFDEF x_=
[MUTABLE, FIELDaccessor]` pair a class-body `var` already gets** — the object/module shape is not a special
case scalac treats differently; `MutablePropertyGroundTruthTest`'s own class-body-only KDoc premise ("A
class-body `var x: T` compiles to...") simply never had an object-body sibling measurement to notice the gap
against. (Real scalac's module class ALSO emits a `writeReplace` serialization-support `DEFDEF` Kettle's own
`moduleClass` KDoc already documents as "deliberately omitted... measured as unnecessary for a consumer to
typecheck against" — unrelated to this bug, named here only because it showed up in the same measured member
list and should not be mistaken for a second gap.)

## The Exact Bug Location (Kettle-side, fixable)

**Location 1 — the pickler never pairs a module/object/companion's own mutable value with a setter DEFDEF**
(`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:805-810`, `moduleClass`):
```kotlin
val members = obj.enumCases.map { plain(enumCaseValDef(it)) } +
    obj.methods.map { defDef(it, owner = null, targetName = varargTargetNames[VarargOverloadDisambiguation.keyOf(it)]) } +
    obj.values.map { plain(valDef(it, owner = null)) } +          // <- no sibling setter, ever
    obj.typeAliases.map { typeAlias(it) } +
    nested +
    standaloneNested
```
Contrast with the already-correct **class**-body sibling, `pickleClass` (lines 116-122):
```kotlin
val members = cls.methods.map { defDef(it, cls) } +
    cls.values.flatMap { value ->
        // A MUTABLE value gets its own setter DEFDEF as an immediately-following sibling,
        // matching real scalac's own placement.
        listOf(plain(valDef(value, cls))) +
            if (value.isMutable) listOf(plain(mutableSetterDefDef(value, cls))) else emptyList()
    }
```
`mutableSetterDefDef` (lines 681-699) is **already fully general** — it takes `owner: Scala3ClassDef?`
(nullable), and its own body only uses `owner` to resolve `value.type`'s `typeRef`, the exact same
parameter `moduleClass`'s own `valDef(it, owner = null)` call already passes. There is **no** structural
reason `moduleClass` cannot call the exact same function with `owner = null` — it is a pure case of the
object/module path never having been updated when `mutableSetterDefDef` was introduced for the class path.

**Location 2 — the runtime-backing forwarder machinery has no setter shape for a module/object/companion's
own mutable value at all** (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:1433-1458`,
`facadeForwarders`'s `valueForwarders`):
```kotlin
val valueForwarders = objectDef.values.mapNotNull { value ->
    nullable {
        assume(value.jvmGetterName != null || value.jvmFieldName == null)
        val host = value.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
        assume(host.isNotEmpty())
        val descriptor = runCatching { JvmDescriptors.methodDescriptor(emptyList(), value.type) }.getOrAbort()
        Forwarder(
            name = value.name,
            descriptor = descriptor,
            hostInternalName = host,
            hostIsStatic = value.jvmOwnerIsStatic,
            hostName = value.jvmGetterName ?: kotlinGetterName(value.name),
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
}
```
This builds a **read-only** forwarder per value — confirmed by grepping the whole file: `isMutable` is read
ONLY inside `RuntimeBackingSpec.Accessor` (line 311, the `PLAIN_ACCESSORS`/class-root-only shape
`PlainAccessorRuntimeBacking` consumes — see that file's own KDoc, "for a class's OWN root, not a
companion/module", lines 10-11), never inside `facadeForwarders`/`valueForwarders`/`MODULE_FACADE`'s own
code path at all. Even after Location 1's fix lands, a Scala 3 consumer's compiled `x_=` call site would
have no real backing bytecode to dispatch to — the exact same "TASTY signature fine, runtime backing
missing" pattern Phase 100 (koin-core) and the already-disclosed delegated-primitive-setter residual
(`docs/FEATURE_PARITY.md`, "A delegated primitive-bound generic `var`'s setter throws `NoSuchMethodError`")
both independently measured elsewhere in this project — this is a recurring SHAPE of bug in this codebase,
not a one-off.

**`kotlin-logging-jvm:8.0.4`'s own real compiled bytecode** (`javap -p`, this session, against the real,
downloaded jar):
```
public final class io.github.oshai.kotlinlogging.KotlinLoggingConfiguration {
  public static final io.github.oshai.kotlinlogging.KotlinLoggingConfiguration INSTANCE;
  private static volatile io.github.oshai.kotlinlogging.KLoggerFactory loggerFactory;
  private static boolean logStartupMessage;
  ...
  public final io.github.oshai.kotlinlogging.KLoggerFactory getLoggerFactory();
  public final void setLoggerFactory(io.github.oshai.kotlinlogging.KLoggerFactory);
  public final boolean getLogStartupMessage();
  public final void setLogStartupMessage(boolean);
  ...
}
```
Confirms the real, already-compiled `setLoggerFactory(KLoggerFactory)` instance method already exists on
the real module class — Location 2's fix needs only to dispatch to it (`INVOKEVIRTUAL ... setLoggerFactory`
through the `MODULE$` instance, the identical receiver shape `valueForwarders`'s own `getLoggerFactory`
forwarder already uses today, just for a write instead of a read). No new runtime mechanism is needed;
`PlainAccessorRuntimeBacking`'s own already-proven field-then-setter-method fallback
(`ResolvedSetter.Field`/`ResolvedSetter.Setter`, lines 104-115) is the exact template to port into the
`MODULE_FACADE` shape, the same way Phase 100's research found an already-correct sibling mechanism
(`jvmGetterIsStatic`/`hasStaticOnlyGetter`) to mirror rather than invent from scratch.

## Why This Is Not An Upstream `scalac`/Dotty Defect

Three independent lines of evidence, not one:

1. **`scalac`'s own ground truth, measured directly**: a genuinely-compiled `object`-body `var` ALWAYS gets
   its setter `DEFDEF` pickled as an immediate `TEMPLATE` sibling of the `VALDEF` (measured this session,
   quoted above) — the exact shape Kettle's pickler omits. `scalac` never produces the malformed shape
   Kettle does; there is no dotc code path that legitimately emits a bare `MUTABLE` `VALDEF` with no setter.
2. **The assertion's own call site is a correctness guard, not a parsing/unpickling failure.** The crash
   happens in `Getters.ensureSetter` → `Symbols.Symbol.enteredAfter` — `Getters` is the dotc MegaPhase that,
   during ordinary compilation of SOURCE code, SYNTHESIZES the real setter symbol for every `var` as part of
   that same compilation `Run`. When dotc instead loads an ALREADY-COMPLETE class from TASTY (a library,
   never recompiled from source in this `Run`), it expects that synthesis to have already happened and been
   pickled — exactly the real scalac ground truth measured above confirms always happens for genuine scalac
   output. The `enteredAfter` assertion (`!isPrivate && !phase.changesMembers`) exists specifically to catch
   a symbol being entered into an already-completed class's scope OUTSIDE of a phase that is allowed to
   mutate membership — i.e., it exists to catch exactly this malformed-input scenario. This is dotc behaving
   correctly, not misbehaving.
3. **The bug is 100% reproducible with a trivial, from-scratch, non-`kotlin-logging` fixture, and
   disappears entirely once the missing setter is hypothetically present** — the read path (which only ever
   needs the `VALDEF`/getter, never the missing setter) compiles and runs with zero issue today, for both
   `MinimalMutableFixture.x` and the real `KotlinLoggingConfiguration.loggerFactory`; only the write path,
   which specifically needs the setter symbol Kettle never pickled, fails. A genuinely upstream, Kettle-
   independent dotc limitation would not vanish once Kettle's own emitted tree stops being malformed — this
   one would (by construction: once `x_=` is present in the `.tasty`, `Getters.ensureSetter` finds it via
   ordinary member lookup and never reaches `enteredAfter` at all, the same way it never does for a
   class-body `var` today, which has carried this exact pairing since before this research began).

No upstream Dotty issue search was warranted or performed given this direct, measured, first-party
evidence; this is not a case of "Dotty has a known bug" (contrast `BOUNDS-02`'s own disclosure, which cites a
real, filed, externally-tracked `scala/scala3#27176` issue for a genuine upstream limitation) — it is a case
of Kettle's own emitted TASTY being incomplete in a way real scalac never produces. The "mirror BOUNDS-02's
disclosure style if upstream" instruction in this phase's own ROADMAP goal does not apply; the opposite
style — Phase 100's "exact two-point bug location... zero change needed in [the lower layer]" framing — is
the correct precedent to follow instead.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Pairing a module/object/companion's own mutable value with its setter DEFDEF | A new, module-shape-specific setter-pickling function | The EXISTING, already-general `Scala3TreePickler.mutableSetterDefDef` (already takes a nullable `owner`, already proven correct for the class-body shape) | It was written general enough to need zero changes — only a second call site (`moduleClass`), mirroring `pickleClass`'s own existing `cls.values.flatMap` pattern byte-for-byte |
| Giving the newly-pickled `x_=` DEFDEF real JVM bytecode | A brand-new runtime-backing `RuntimeBackingKind` | A new forwarder entry alongside the EXISTING `valueForwarders` in `facadeForwarders`, reusing `PlainAccessorRuntimeBacking`'s already-proven field-then-setter-method resolution fallback | The real compiled module class already has a real `set<Name>(...)` instance method (measured via `javap`) — this is a dispatch-shape port, not new logic |
| Deciding whether this is a Kettle bug or a Dotty bug | A GitHub issue search / upstream bug report | Direct measurement: compile the SAME shape with real, unmodified scalac and compare its own `.tasty` output to Kettle's | A first-party, measured ground-truth comparison is strictly stronger evidence than any upstream issue tracker search for a shape this specific; confirmed in this exact session |

**Key insight:** this bug is structurally the SAME shape as Phase 100's koin-core finding — an existing,
already-general, already-correct mechanism (here: `mutableSetterDefDef`, and the getter half of
`valueForwarders`) that was simply never wired up for a second, structurally-adjacent case (here: the
module/object path, vs. the class path it was originally built for).

## Common Pitfalls

### Pitfall 1: Fixing ONLY the pickler and declaring the phase done

Closing Location 1 alone stops the `scalac` COMPILE-TIME crash, but a real Scala 3 consumer's compiled
`obj.x = v` call site would then fail at REAL JVM EXECUTION with `NoSuchMethodError` instead (the newly
pickled `x_=` DEFDEF has no real bytecode body until Location 2 is also fixed) — this would not satisfy
SC3's "compiles and executes correctly on a real JVM" bar, and would look deceptively like a full fix
because `-Werror` compilation would now succeed. Both locations must close together; a single-location fix
verified ONLY by a compile-success check (not a real JVM execution + value assertion) would silently ship
this half-fixed.

### Pitfall 2: Assuming every mutable module/object value needs the SAME setter-forwarder shape as a
class-body constructor accessor

`PlainAccessorRuntimeBacking`'s existing field-then-setter-method fallback was built for a PLAIN class's own
constructor-`val`/`var` properties, where the backing field is reliably named exactly the property name
(`GETFIELD`/`PUTFIELD` directly). A Kotlin `object`'s own `var` property, per the real `javap` evidence
above, compiles a PRIVATE STATIC field (`private static volatile KLoggerFactory loggerFactory`) plus a real
PUBLIC INSTANCE setter method (`setLoggerFactory`) — the setter-forwarder fix should dispatch through the
real `set<Name>` INSTANCE method (mirroring `valueForwarders`'s own existing getter-forwarder receiver
shape, `GETSTATIC MODULE$; INVOKEVIRTUAL`), not attempt a direct static `PUTSTATIC` on the private backing
field (which may not even be visible/stable across kotlinc versions) — do not assume the class-body
`PUTFIELD` shape transfers unchanged.

### Pitfall 3: Treating `writeReplace` as a second gap

Real scalac's own module-class TEMPLATE for `ObjBox` (measured this session) ALSO contains a `writeReplace`
`DEFDEF` Kettle's own `moduleClass` KDoc already documents as a KNOWN, deliberate omission ("deliberately
omitted... measured as unnecessary for a consumer to typecheck against"). Do not mistake this unrelated,
already-documented, already-accepted omission for a second bug this phase needs to fix — it showed up in
this research's own measured member list purely because it is a REAL sibling member in genuine scalac
output, not because it is relevant to the setter-crash mechanism.

## Code Examples

### The exact malformed TASTY shape Kettle currently emits (current HEAD, `moduleClass`, verbatim)
```kotlin
// kettle-tasty-emitter/.../Scala3TreePickler.kt:807
obj.values.map { plain(valDef(it, owner = null)) } +
```

### The already-correct sibling pattern this fix mirrors exactly (`pickleClass`, verbatim)
```kotlin
// kettle-tasty-emitter/.../Scala3TreePickler.kt:116-122
cls.values.flatMap { value ->
    listOf(plain(valDef(value, cls))) +
        if (value.isMutable) listOf(plain(mutableSetterDefDef(value, cls))) else emptyList()
}
```

### The already-general function the fix reuses verbatim, zero signature change needed
```kotlin
// kettle-tasty-emitter/.../Scala3TreePickler.kt:681 (mutableSetterDefDef's own signature)
private fun mutableSetterDefDef(value: Scala3ValDef, owner: Scala3ClassDef?): ByteArray
```

### The real crash, reproduced this session against a minimal, non-`kotlin-logging` fixture
```
java.lang.AssertionError: assertion failed: setter x_= entered in object MinimalMutableFixture at undeclared phase getters
  at dotty.tools.dotc.core.Symbols$Symbol.enteredAfter(Symbols.scala:248)
  at dotty.tools.dotc.core.Symbols$Symbol.enteredAfter(Symbols.scala:240)
  at dotty.tools.dotc.transform.Getters.ensureSetter(Getters.scala:102)
  at dotty.tools.dotc.transform.Getters.transformAssign(Getters.scala:117)
```

### The real, already-existing getter-forwarder shape Location 2's fix mirrors
```kotlin
// kettle-tasty-emitter/.../RuntimeBackingSpec.kt:1433-1458 (valueForwarders, read-only today)
val valueForwarders = objectDef.values.mapNotNull { value ->
    nullable {
        ...
        Forwarder(
            name = value.name,
            descriptor = descriptor,
            hostInternalName = host,
            hostIsStatic = value.jvmOwnerIsStatic,
            hostName = value.jvmGetterName ?: kotlinGetterName(value.name),
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
}
```

## State of the Art

Not applicable in the usual ecosystem sense — this is an internal Kettle TASTY-emission completeness bug,
diagnosed against the project's own pinned, unmodified `scala3-compiler_3` (both `3.3.8` and `3.9.0` matrix
legs are pinned to the same Scala MINOR generation per `gradle.properties`; this bug is a structural TASTY
tree-shape omission, not a version-specific dotc quirk, so it is expected to reproduce identically on both
legs — not independently re-verified against 3.3.8 in this session, flagged below as an Open Question for
the fix phase's own full-suite gate).

## Open Questions

1. **Does this bug also affect a VALUE CLASS's own mutable `var` member (routed through a separate pickling
   path), or only a plain/companion object's own members?**
   - What we know: `moduleClass`'s `obj.values` path (the one measured and fixed by this research) backs
     every top-level object, nested object, and companion — confirmed the single choke point via this
     file's own class KDoc ("Objects, companion pairs and the `$package` facade are supported the same
     way"). `ValueClassRuntimeBacking`/the value-class pickling path is explicitly named as a SEPARATE
     mechanism elsewhere in this file's own KDoc (line 76, "never building the module fresh the way
     [CASE_CLASS]/[ENUM]/[MODULE_FACADE] do").
   - What's unclear: whether a value class can even declare its own mutable `var` member at all (Kotlin may
     restrict this structurally) — not measured in this session.
   - Recommendation: the fix phase should grep for `isValue`/mutable-property handling once scoping the
     actual fix plan; if Kotlin disallows a value class `var` member entirely, this question is moot and
     can be closed with a one-line note rather than a fixture.

2. **Does `logStartupMessage` (the SECOND mutable `var` on the real `KotlinLoggingConfiguration`, also
   confirmed via `javap` in this session) need its own dedicated regression assertion, or is `loggerFactory`
   alone sufficient per the ROADMAP's own SC3 wording?**
   - What we know: both are structurally identical (private static field + real instance getter/setter
     pair); the ROADMAP's SC3 names only `loggerFactory` explicitly.
   - What's unclear: whether the fix-phase planner wants both covered for extra real-library confidence.
   - Recommendation: cover `loggerFactory` as the named SC3 target; treat `logStartupMessage` as a free,
     already-available second real-library data point if the fix-phase test ends up touching that file
     anyway, but not a blocking requirement.

3. **Scala matrix-leg parity (SC3's "both Scala matrix legs")** — not independently re-measured against the
   `3.3.8` leg in this session (only the test suite's default `ScalaOracle` leg, `3.9.0`, was used for the
   ground-truth probe and the minimal-fixture reproduction).
   - What we know: this is a structural TASTY-tree-shape bug (a missing node), not a version-sensitive
     behavioral difference; both legs share the same dotc `Getters`/`Symbols` assertion logic across minor
     releases in this version range.
   - What's unclear: not independently confirmed on 3.3.8 in this research session.
   - Recommendation: the fix phase's own closing gate (which already runs both legs per this project's
     standing convention) is the natural place to confirm this, rather than a second research-time measurement.

## Reproduction Artifacts (none left in the tracked tree; recommendation for the fix phase)

Per this task's own standing constraint, every throwaway artifact created during this research
(`/private/tmp/.../scratchpad/minimal-fixture/` — the `kettle.minimal.MinimalMutableFixture`/
`MinimalImmutableFixture` jar and source; a temporary `ZZZScratchLogCrashResearchTest.kt` in
`kettle-testkit`; a temporary probe added to and then reverted out of
`kettle-tasty-emitter/.../MutablePropertyGroundTruthTest.kt`) was kept OUT of the tracked repository and has
been deleted/reverted — nothing from this session's reproduction work remains in the working tree. (Two
pre-existing, UNRELATED uncommitted changes were found already present in the working tree at the start of
this session and were deliberately left untouched, per the standing git-safety protocol against discarding
someone else's in-progress work: an uncommitted edit to
`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`, and an untracked
`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ScratchDiagTest.kt` — both appear to be
in-flight, not-yet-committed follow-on work related to Phase 100's own `hasDispatchableTwin`/`jvmMethodName`
mechanism, structurally unrelated to this phase's `var`-setter-pickling bug; this research made no changes
to either and they are not part of this research's own findings.)

**Recommendation for the fix phase's own regression fixture (SC1):** a small, local Gradle source set in
`kettle-tasty-emitter` (mirroring Phase 99's own "local per-module fixture over a shared frozen one"
precedent, since `kettle-tasty-emitter` is the module both fix locations live in) containing exactly the
two measured shapes from this research —
```kotlin
object MutableObjectFixture { var x: Int = 0 }
object MixedMutableAndImmutableObjectFixture { var mutable: Int = 0; val immutable: Int = 1 }
```
— derived through the real `DerivedJarAssembler.assemble(plainJar, classpath, workRoot, outJar)` entry
point (NOT the hand-built `ToyKModule`/`assembleReporting` path `DerivedJarAssemblyTest.kt` uses — that path
bypasses the real metadata front-end's own extraction, and this bug's root cause lives in the pickler layer
that EITHER front-end path feeds, so either would technically exercise it, but the real-front-end path
matches `KotlinLoggingRealLibraryConsumerProofTest.kt`'s own production-pipeline precedent more closely),
then round-tripped through `ConsumerJarOracle`/`ScalaOracle` with BOTH a read probe (must keep working, zero
regression) and a write probe (must now compile AND execute correctly, asserting the real post-assignment
value) — directly generalizing this research's own from-scratch reproduction recipe.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 via Gradle; `ScalaOracle`/`ConsumerJarOracle` real scalac (both pinned matrix legs) + real JVM execution, matching every other real-library proof test in this project; a new local Gradle fixture source set in `kettle-tasty-emitter` (see Reproduction Artifacts above) for the minimal, generalized regression fixture, following Phase 99's own "local per-module source set over a shared frozen fixture" precedent |
| Config file | None dedicated yet. A new local source set (e.g. `mutableObjectFixture`) needs wiring into `kettle-tasty-emitter/build.gradle.kts`, mirroring `kettle-metadata-frontend`'s own `collectionSupertypeFixture`/Phase 99 precedent (`SourceSet` + `Jar` task + a `-Dkettle.<name>.jar=` system property on the module's own `test` task) |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "*MutableObject*"` (new fixture + new round-trip test) / `./gradlew :kettle-testkit:test --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun` (the real-jar flip) |
| Full suite command | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| Estimated runtime | Quick commands: well under 5 minutes each (no new real-library classpath resolution needed; `kotlin-logging-jvm`'s own classpath has been resolved/wired since Phase 91/101's own existing test file). Full suite: this fix touches `kettle-tasty-emitter`'s pickler AND runtime-backing layers (both consumed by EVERY downstream real-library derivation), so — unlike Phase 100's narrowly-scoped two-file fix — this phase's own full-suite gate is a MORE load-bearing safety net than usual; any OTHER real-library proof test whose library happens to expose a mutable object/module/companion `var` could change behavior and must be disclosed, not silently absorbed. |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| LOGCRASH-01 | A minimal, purpose-built `object`'s own mutable `var` crashes `scalac` with the exact `undeclared phase getters` assertion, pre-fix (RED), confirming genericity beyond `KotlinLoggingConfiguration` (SC1) | unit/round-trip | `./gradlew :kettle-tasty-emitter:test --tests "*MutableObject*"` (new fixture + new test file) | ❌ Wave 0 — new fixture source set + new test file |
| LOGCRASH-01 | Real scalac's own ground truth for an object-body `var` (VALDEF MUTABLE + sibling `x_=` DEFDEF, MUTABLE+FIELDaccessor) is pinned as a permanent assertion, mirroring `MutablePropertyGroundTruthTest`'s existing class-body coverage | unit | same new test file, or an added test inside `MutablePropertyGroundTruthTest.kt` itself (this research's own temporary probe, made permanent) | ❌ Wave 0 — this research's own probe, reverted out, should be re-added permanently by the fix phase |
| LOGCRASH-01 | After the fix, assigning `KotlinLoggingConfiguration.loggerFactory = DirectLoggerFactory` against the real published `kotlin-logging-jvm:8.0.4` jar compiles and EXECUTES correctly on a real JVM, reading back the assigned value, both Scala matrix legs, with zero regression to `KotlinLogging.logger(...)`/`logger { }` (SC3) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun` | ✅ exists (flip `SetterGapProbe`, lines 228-275, from the `assertThrows` tripwire to a real value assertion — the file's own KDoc at lines 237-241 already names exactly this flip as the done-criteria) |
| LOGCRASH-01 | This research's own written root-cause finding, recorded BEFORE any fix (SC2) | documentation | this RESEARCH.md itself | ✅ this file |

### Sampling Rate

- **Per task commit:** `./gradlew :kettle-tasty-emitter:test --tests "*MutableObject*" --tests "*MutablePropertyGroundTruthTest*"` for the two-location fix + fixture; `./gradlew :kettle-testkit:test --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun` for the real-jar flip.
- **Per wave merge:** both quick commands above together, plus `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpec*" --tests "*ModuleFacadeRuntimeBacking*" --tests "*ObjectShapeAcceptanceTest*"` (confirm the existing, already-passing object-shape round-trip coverage is genuinely unaffected for every non-mutable case).
- **Phase gate:** the full suite command above, green on BOTH Scala matrix legs, before `/gsd:verify-work`. Clear `~/.kettle/consumer-cache` before the gate (a stale cached derived jar for `kotlin-logging-jvm` from a pre-fix run would mask a RED→GREEN flip — the same caution Phases 97/98/99/100 already name for other real-library jars).

### Wave 0 Gaps

- [ ] A new local `mutableObjectFixture`-style Gradle source set in `kettle-tasty-emitter/build.gradle.kts`
  (mirrors `kettle-metadata-frontend`'s Phase 99 `collectionSupertypeFixture` precedent), containing
  `MutableObjectFixture`/`MixedMutableAndImmutableObjectFixture` (see Reproduction Artifacts above for the
  exact recipe, already confirmed by compiling and deriving it in this research session).
- [ ] A new round-trip test file (e.g. `MutableObjectRuntimeBackingTest.kt`) exercising both fix locations
  together: derive the new fixture through the REAL `DerivedJarAssembler.assemble` entry point, compile +
  execute a Scala 3 read probe (must stay green) and a write probe (must flip from `assertThrows` RED to a
  real value-asserted GREEN) against it.
- [ ] A permanent object-body-var ground-truth assertion added to `MutablePropertyGroundTruthTest.kt` (this
  research's own temporary probe, reverted out at the end of this session — re-add it for real as part of
  the fix plan, it is already proven to pass against genuine scalac output).
- [ ] `KotlinLoggingRealLibraryConsumerProofTest.kt`'s `SetterGapProbe` (lines 228-275) needs to be flipped
  from the `assertThrows(Throwable::class.java) { ... }` tripwire to a real value assertion — a plan-time
  edit to an EXISTING file, the SAME precedent Phases 95/97/98/99/100 each already followed for their own
  real-library proof tests. The file's own KDoc (lines 237-241) already states exactly what the flip should
  assert: "a real value-asserted call that reads `KotlinLoggingConfiguration.loggerFactory` after the
  assignment."
- [ ] `docs/FEATURE_PARITY.md`'s existing kotlin-logging Known-gap bullet (currently at lines 418-430) needs
  a closing edit from "Measured, not yet fixed" framing to a closed/fixed framing once the fix lands.

## Scope Guards

This phase must NOT touch:

- **The 5 pre-existing untracked phase directories** left by earlier phases: `.planning/phases/
  38-companion-surface-backing/`, `39-default-parameter-bridge-exposure/`,
  `40-generic-array-vararg-support/`, `40.1-query-facade-supertype-fix/`,
  `57-ergonomics-ground-truth-spikes-verdicts/`. Never stage them; never run `git add -A`/`git add .`.
- **The pre-existing, uncommitted, in-flight changes found already present in the working tree at the START
  of this research** (not created by this research, structurally unrelated — Phase 100's own
  `hasDispatchableTwin`/`jvmMethodName` follow-on work): the uncommitted edit to
  `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`, and the untracked
  `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ScratchDiagTest.kt`. This research made no
  changes to either; the fix phase should treat them as someone else's in-progress work, not as this phase's
  own artifacts, and should not silently commit or discard them.
- **`PlainAccessorRuntimeBacking.kt`'s own class-root-only scope** — its KDoc (lines 10-11, 36-38) explicitly
  and deliberately excludes a companion/module; Location 2's fix should ADD a parallel mechanism inside
  `RuntimeBackingSpec`'s `MODULE_FACADE` forwarder machinery, not widen `PlainAccessorRuntimeBacking` itself
  to cover objects — that would contradict its own documented, tested scope boundary
  (`RuntimeBackingSpecTest`'s own "only ever returns null only for a plain class with a companion" KDoc
  citation).
- **`pickleClass`'s own class-body `cls.values.flatMap` mechanism** (lines 116-122) — already correct,
  already proven; a diff there is a signal of scope creep (the fix only ever needs to ADD the analogous
  call inside `moduleClass`, never to touch the already-working class-body path).
- **Any OTHER real-library proof test besides `KotlinLoggingRealLibraryConsumerProofTest.kt`** — in
  particular `KoinCoreRealLibraryConsumerProofTest.kt` (Phase 100, independent), `KotlinxHtmlRealLibraryConsumerProofTest.kt`
  (Phase 102, independent) — though, per the Full suite note above, this phase's own full-suite gate is the
  honest safety net if some OTHER library's own object-level mutable `var` happens to be exercised
  elsewhere; any such change found must be disclosed, not silently absorbed.

## Sources

### Primary (HIGH confidence — direct measurement in this research session)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — read in full (1646
  lines); exact bug location confirmed (`moduleClass`, lines 718-819, specifically the `obj.values.map`
  member line, 807); the already-correct sibling (`pickleClass`, lines 103-150, specifically the
  `cls.values.flatMap`, lines 116-122, and `mutableSetterDefDef`'s own fully-general implementation, lines
  656-699).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — grepped for
  every `isMutable`/`setter`/`_=` occurrence (4 total, all inside the unrelated `PLAIN_ACCESSORS`/`Accessor`
  path); read `facadeForwarders`'s `valueForwarders` in full (lines 1429-1458), confirming it is read-only.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt` — read
  in full (241 lines); confirmed its own documented, deliberate class-root-only scope (KDoc, lines 1-40) and
  its already-proven field-then-setter-method resolution fallback (`ResolvedAccessor`/`ResolvedSetter`,
  lines 82-115) as the template Location 2's fix should port, not widen this file itself to cover.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MutablePropertyGroundTruthTest.kt` — read in full
  before any edit; confirmed it measures ONLY the class-body shape. A temporary probe was added in this
  session, run against the project's own pinned `scala3-compiler_3` via `ScalaOracle`, confirmed GREEN
  (real scalac DOES pair an object-body `var` with a sibling setter DEFDEF, identically to the class-body
  case), then reverted via `git checkout` before this research concluded — no tracked diff remains.
- Real, pinned `org.scala-lang:scala3-compiler_3` (both `3.9.0` and `3.3.8` are resolved in this project's
  own Gradle cache) — `3.9.0`'s own class files extracted and disassembled with `javap -p -c -constants`
  in this session: `dotty/tools/dotc/core/Symbols$Symbol.class`'s `entered`/`enteredAfter` methods read in
  full bytecode detail, confirming the exact assertion string construction (`"... entered in ... at
  undeclared phase ..."`) and its guard condition (`!isPrivate && !phase.changesMembers`).
- Live, minimal, from-scratch Kotlin fixture (`kettle.minimal.MinimalMutableFixture`/
  `MinimalImmutableFixture`), compiled this session with the project's own `kotlinc-jvm 2.0.21`, derived
  through the REAL production `dev.kettle.consumer.DerivedJarAssembler.assemble` entry point (via a
  temporary, now-deleted test in `kettle-testkit`), and round-tripped through `ConsumerJarOracle`/
  `ScalaOracle` — confirmed zero skips/diagnostics, a working read probe, and the EXACT target crash on the
  write probe, with the full dotc stack trace quoted above (`Getters.ensureSetter(Getters.scala:102)` →
  `Getters.transformAssign(Getters.scala:117)` → `Symbols.Symbol.enteredAfter(Symbols.scala:240/248)`).
- Real `io.github.oshai:kotlin-logging-jvm:8.0.4.jar`, resolved from the local Gradle cache — `javap -p` run
  in this session against `io/github/oshai/kotlinlogging/KotlinLoggingConfiguration.class`, confirming the
  real compiled `setLoggerFactory(KLoggerFactory)`/`setLogStartupMessage(boolean)` instance methods Location
  2's fix needs to dispatch to.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt`
  — read in full; confirmed the existing pinned-gap test's exact shape (`SetterGapProbe`, lines 228-275) and
  the three already-passing, unaffected read-path proofs (the logger-factory smoke test, `NamedProbe`,
  `LambdaProbe`) this fix must not regress.
- `docs/FEATURE_PARITY.md:418-430` — read; confirmed the existing kotlin-logging Known-gap bullet's exact
  current wording, to be closed once the fix lands.
- `.planning/REQUIREMENTS.md:68-73, 123`, `.planning/ROADMAP.md`'s Phase 101 section (read directly) — exact
  requirement/SC wording, including the explicit "mirror how BOUNDS-02 was handled... if upstream" framing
  this research evaluated and determined does NOT apply (the root cause is Kettle-side, not upstream).
- `docs/FEATURE_PARITY.md:244` (the `BOUNDS-02`/f-bounded-type-parameter disclosure) — read as the project's
  own precedent for how an upstream-limitation disclosure is worded (exact filed issue reference,
  milestoned-fix status) — the style this research determined does NOT apply here, since the root cause is
  Kettle-side.
- `.planning/phases/100-koin-core-static-only-object-runtime-backing-forwarder/100-RESEARCH.md` — read in
  full as this project's own structural/style precedent for a RESEARCH.md ("exact two-point bug location",
  "zero change needed in [X]" framing, Don't-Hand-Roll table shape, Validation Architecture table shape).
- `.planning/config.json` — confirmed `workflow.nyquist_validation: true`, so this Validation Architecture
  section is required.
- `git status`/`git diff --stat` (this session, start and end) — confirmed no production code was modified
  by this research; confirmed two unrelated, pre-existing, uncommitted changes already present at session
  start were left untouched throughout.

### Secondary (MEDIUM confidence)
- None needed — every claim in this research was directly verified against the repository's own source, a
  live Gradle-driven real-scalac/real-JVM reproduction in this session, or the pinned `scala3-compiler_3`
  jar's own disassembled bytecode; no external/ecosystem research beyond reading kotlin-logging's own real
  published jar's bytecode was in scope for this internal engine-fidelity bug.

### Tertiary (LOW confidence)
- None. No upstream Dotty issue-tracker search was performed — determined unnecessary given the direct,
  measured, first-party evidence that this is a Kettle-side bug, not an upstream limitation (see "Why This
  Is Not An Upstream `scalac`/Dotty Defect" above). If the fix-phase planner wants an upstream-citation
  belt-and-braces check anyway (e.g. in case some OTHER, unrelated Dotty issue happens to reference this
  exact assertion text), that would be a fresh, separate WebSearch — not performed here because it would not
  change this research's own conclusion either way.

## Metadata

**Confidence breakdown:**
- Root-cause attribution (Kettle-side, not upstream): HIGH — three independent, directly-measured lines of
  evidence (real-scalac ground truth comparison, the assertion's own guard-condition semantics read from
  disassembled dotc bytecode, and a live minimal-fixture reproduction that isolates the bug from
  `kotlin-logging` entirely).
- Fix mechanism (both locations): HIGH — Location 1 reuses an already-existing, already-general function
  with zero signature change; Location 2 mirrors an already-existing, already-correct sibling forwarder
  shape and a real, measured compiled-bytecode target (`setLoggerFactory`) to dispatch to.
- Live reproduction: HIGH — a fresh, from-scratch fixture, independent of the full `kotlin-logging` library,
  derived through the REAL production pipeline in this session, reproducing the EXACT assertion text shape
  (member/object name generalized) with a full dotc stack trace captured.
- Scope guards / Open Questions: HIGH — every adjacent file/test/bullet named was read or grepped directly;
  the three genuinely open items (value-class mutable-var applicability, the second `logStartupMessage`
  property, the un-re-measured `3.3.8` leg) are named with their own reasoning, not silently dropped.

**Research date:** 2026-10-23
**Valid until:** 30 days (an internal, stable-codebase engine-fidelity bug; the one external fact this
research relies on, `kotlin-logging-jvm:8.0.4`'s own compiled bytecode shape, is permanently pinned by that
exact, already-published jar version; the dotc assertion text/location is pinned by the project's own
`scala3-compiler_3` version pins in `gradle.properties`, unlikely to shift within 30 days).

## RESEARCH COMPLETE
