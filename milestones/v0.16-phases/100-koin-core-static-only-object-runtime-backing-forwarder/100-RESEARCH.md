# Phase 100: koin-core — Static-Only Object Runtime-Backing Forwarder - Research

**Researched:** 2026-10-23
**Domain:** Kettle's own metadata front-end (`kettle-metadata-frontend`) and mapper (`kettle-mapper`) — an
internal engine-fidelity bug in object-member runtime-backing data collection, no external library/ecosystem
research in scope (the runtime-backing emitter itself, `kettle-tasty-emitter`, already needs ZERO change —
see "Why The Existing Machinery Already Proves The Downstream Path Works" below)
**Confidence:** HIGH

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| DI-01 | A Kotlin `object` whose own members compile STATIC-ONLY with zero instance-dispatchable form at any arity (e.g. `koin-core`'s `KoinJavaComponent`) has a working runtime-backed forwarder callable from a real Scala 3 consumer, instead of throwing `NoSuchMethodError`. | Exact two-point bug location identified and verified live on current HEAD, via direct source read, a live Gradle test run, and `javap -p` against the real jar plus a self-compiled kotlinc 2.0.21 fixture; exact minimal fix mechanism proposed, reusing an already-existing, already-general field (`KFunctionDecl.hasDispatchableTwin`) and an already-existing, already-general emitter decision tree (`DefaultReceiverSource`/`Forwarder.hostIsStatic`) — zero change needed in `kettle-tasty-emitter` itself; regression fixture design for SC2/SC3 confirmed by compiling and `javap`-ing a purpose-built fixture in this session. |
</phase_requirements>

## Summary

This is a narrowly-scoped, already fully-diagnosed data-collection bug with an unusually small, two-line
fix. Phase 91 (the v0.15 "sweep wave 2" measurement pass) already ran the real published
`io.insert-koin:koin-core-jvm:4.2.2` jar through the real production `DerivedJarAssembler`, reproduced the
exact symptom (`NoSuchMethodError: 'java.lang.Object org.koin.java.KoinJavaComponent$.get(java.lang.Class)'`),
and named the exact mechanism in `docs/FEATURE_PARITY.md`. This research re-confirms the gap is still live
on current HEAD (Phases 92, 94–99 all closed since; none of them touched either file this fix needs),
locates the exact two faulty lines, and confirms — by reading the full downstream emitter pipeline — that
**no new runtime-backing shape, kind, or emitter code is needed at all**: `kettle-tasty-emitter` was already
built generically enough to back a static-only object member correctly; it has simply never been TOLD the
member is static-only, because the one fact that would tell it (`KFunctionDecl.hasDispatchableTwin`) is
currently computed ONLY for `@JvmInline value class` members and is unconditionally hardcoded `false`
(meaning "always has an instance twin") for every object/companion function regardless of what the real
class file says.

**The mechanism, precisely:** Kotlin's `@JvmStatic` on a plain (or companion) `object` function does **not**
always generate the familiar "static method + delegating instance method" pair most Kotlin developers
expect. Confirmed in this session with a from-scratch `kotlinc 2.0.21` fixture (`object X { @JvmStatic fun
f() = ... }` compiles `f` as `public static final` with **zero** instance-dispatchable twin at all — only a
mixed object, where some members are `@JvmStatic` and others are not, keeps the non-`@JvmStatic` members as
ordinary instance methods). `javap -p` against the real `koin-core-jvm:4.2.2` jar confirms `KoinJavaComponent`
(every member annotated `@JvmStatic` in the real, downloaded sources jar) matches this exact shape: every
public method (`get`, `getOrNull`, `inject`, `injectOrNull`, `getKoin`, and every `$default` sibling) is
`public static`, with only the `private` no-arg constructor non-static. `KotlinToScala3Mapper.mapObjectDef`
nonetheless unconditionally passes `jvmOwnerIsStatic = false` for **every** object/companion function
(believing, per its own comment, that "a plain Kotlin object's own methods are JVM INSTANCE methods... --
measured fact", true for the common case but false for this one), so `RuntimeBackingSpec.facadeForwarders`
builds every `Forwarder`/`DefaultForwarder` for `KoinJavaComponent` expecting an instance method and an
instance-shaped `$default` receiver — both diverge from the real, static-only compiled class, so
`ModuleFacadeRuntimeBacking.apply`'s own real-class-file verification step (which is already fully general
and already correctly supports a static host — see below) skips every one of them with a located, measured
reason: `"... to be an instance method, but it is static; skipped"` (confirmed verbatim against this
session's own fresh test run). The facade class is therefore built with **zero** methods backing
`KoinJavaComponent`'s TASTY-declared members — the TASTY signature itself still compiles fine (dotc has no
way to know the real JVM shape), so the consumer's `-Werror` compile succeeds, and the failure surfaces only
at real JVM link time as `NoSuchMethodError`.

**Primary recommendation:** Generalize the EXISTING, already-correctly-named `KFunctionDecl.hasDispatchableTwin`
field's computation in `MetadataClassExtractor.kt` from "only for a `@JvmInline value class`'s own member"
to "for a value class's own member, OR a plain/companion object's own member" (one `||` added to one `if`
condition, reusing the exact same already-existing ASM helper, `KotlinClassFile.hasRealDispatchableTwin`),
then make `KotlinToScala3Mapper.mapObjectDef` read that now-correctly-populated fact
(`jvmOwnerIsStatic = !it.hasDispatchableTwin`) instead of unconditionally hardcoding `false` — mirroring the
exact pattern its own sibling line already uses for properties (`jvmOwnerIsStatic = it.jvmGetterIsStatic`).
Every downstream consumer of `jvmOwnerIsStatic`/`hostIsStatic` (the `DefaultReceiverSource` decision tree for
`defaultForwarders`/`operatorAliases`/`directBoxBridges`, and `ModuleFacadeRuntimeBacking.apply`'s own
static-vs-instance verification and `INVOKESTATIC`-vs-`INVOKEVIRTUAL` body emission) **already** branches
correctly on this value — proven by reading the KDoc and code of `DefaultReceiverSource.NONE` and
`ModuleFacadeRuntimeBacking`'s own forwarding-shapes KDoc, both of which document the static-host shape as an
already-supported, already-measured case (file facades/top-level functions already use it today). This
phase's entire job is correcting one upstream fact-collection omission, not building anything new.

## Existing Disclosure (found, not re-discovered)

Per the task's own instruction to find prior disclosure before re-deriving anything — exact citations:

1. **`.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-GATE-EVIDENCE.md:29`** (and its
   own verdict table at line 14) — names the gap as one of two newly-discovered findings in the koin-core
   measurement, isolated from the seven already-known reified refusals.
2. **`.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-05-SUMMARY.md`** (lines 14, 40,
   77-78, 102, 137, 154-155) — repeatedly names it "koin-core's newly-found `KoinJavaComponent` static-only-
   object gap" and explicitly records that the combined cross-library collision probe (Task 91-05)
   deliberately avoided exercising it, using `GlobalContext`/`Koin.get(KClass, ...)` instead.
3. **`docs/FEATURE_PARITY.md:463-477`** — the full, precise, already-accurate disclosure: exact symptom
   (`NoSuchMethodError` text, wrapped in `InvocationTargetException`), exact root cause ("Kettle's
   object-member runtime backing always expects an instance-dispatchable form, which this real Kotlin
   `object` genuinely does not have (confirmed via `javap -p`: only its private no-arg constructor is
   non-static)"), and the exact negative control (`GlobalContext`/`Koin.get(KClass, ...)`, "a real Kotlin
   `object` with genuinely instance-dispatched members, confirmed working end to end").
4. **`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt`**
   — the pinned-gap test itself already exists, already fully wired (lines 1-37's own class KDoc states the
   gap precisely; the dedicated test at lines 166-211 pins the exact `NoSuchMethodError` message, cause
   chain, and compile-succeeds-but-runtime-fails taxonomy). **No Wave 0 test-infra gap exists for SC1/SC4** —
   this file, its `koinCoreProbe`/`koinModuleFixture` Gradle wiring, and the `GlobalContext`/`Koin.get`
   working-alternative proofs (the other three `@Test` methods in the same file) are all already present and
   already passing.
5. `.planning/REQUIREMENTS.md:63-65` — `DI-01`'s own canonical wording, and line 122's traceability row
   (`DI-01 | Phase 100 | Pending`).

Nothing in this disclosure needed correction; this research's job was locating the exact lines responsible
and confirming the fix mechanism, not re-deriving the symptom.

## Live Reproduction (confirmed on current HEAD, this session)

```
./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun --console=plain
```
`BUILD SUCCESSFUL`, all 5 `@Test` methods PASS — including the dedicated gap test (`UNEXPECTED GAP --
KoinJavaComponent's object members are compiled static-only, so a real retrieval call throws
NoSuchMethodError`), confirming the exact `NoSuchMethodError` is still reproduced verbatim on current HEAD
(none of Phases 92/94-99 touched the two files this fix needs — confirmed below). The fresh JUnit XML
(`kettle-testkit/build/test-results/test/TEST-...KoinCoreRealLibraryConsumerProofTest.xml`) carries the exact
`d.skipped` entries, verbatim:

```
kettle: org/koin/java/KoinJavaComponent$.inject expected org/koin/java/KoinJavaComponent.inject(Ljava/lang/Class;Lorg/koin/core/qualifier/Qualifier;Lkotlin/jvm/functions/Function0;)Lkotlin/Lazy; to be an instance method, but it is static; skipped
kettle: org/koin/java/KoinJavaComponent$.injectOrNull expected ... to be an instance method, but it is static; skipped
kettle: org/koin/java/KoinJavaComponent$.get expected ... to be an instance method, but it is static; skipped
kettle: org/koin/java/KoinJavaComponent$.getOrNull expected ... to be an instance method, but it is static; skipped
kettle: org/koin/java/KoinJavaComponent$.getKoin expected org/koin/java/KoinJavaComponent.getKoin()Lorg/koin/core/Koin; to be an instance method, but it is static; skipped
kettle: expected org/koin/java/KoinJavaComponent.inject$default(Lorg/koin/java/KoinJavaComponent;Ljava/lang/Class;...)..., but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
  [... repeated for injectOrNull$default/get$default/getOrNull$default]
```

These two skip shapes are the EXACT output of `ModuleFacadeRuntimeBacking.apply`'s own verification code
(cited verbatim below) — direct, textual proof that the bug is a `hostIsStatic`/`jvmOwnerIsStatic` mismatch,
not a missing feature.

**`javap -p` against the real jar** (`io.insert-koin:koin-core-jvm:4.2.2`, resolved from the local Gradle
cache, `org/koin/java/KoinJavaComponent.class`):
```
public final class org.koin.java.KoinJavaComponent {
  public static final org.koin.java.KoinJavaComponent INSTANCE;
  private org.koin.java.KoinJavaComponent();
  public static final <T> kotlin.Lazy<T> inject(java.lang.Class<?>, ...);
  public static kotlin.Lazy inject$default(java.lang.Class, ...);
  public static final <T> T get(java.lang.Class<?>, ...);
  public static java.lang.Object get$default(java.lang.Class, ...);   // <- no leading receiver param at all
  public static final org.koin.core.Koin getKoin();
  ... (every public member above is `static`; only the private ctor is not)
}
```
Confirms `docs/FEATURE_PARITY.md`'s claim exactly: every public member is static, with an `INSTANCE` field
still present (it IS a genuine singleton object — just one with zero instance-dispatchable members). Note
`get$default`'s descriptor has NO leading receiver parameter — this matters for the `$default`-skip half of
the bug (see "The Exact Bug Location").

**Negative control, `javap -p`, `org/koin/core/context/GlobalContext.class`** (the already-working
alternative `docs/FEATURE_PARITY.md`/SC3 name):
```
public final class org.koin.core.context.GlobalContext implements org.koin.core.context.KoinContext {
  public static final org.koin.core.context.GlobalContext INSTANCE;
  private org.koin.core.context.GlobalContext();
  public org.koin.core.Koin get();          // instance method, no `static`
  public org.koin.core.Koin getOrNull();     // instance method, no `static`
  public void stopKoin();                    // instance method, no `static`
  public org.koin.core.KoinApplication startKoin(...);  // instance method, no `static`
  ...
}
```
Every `GlobalContext` member is a genuine, real instance method — **zero** `@JvmStatic` anywhere in its own
real published source (`jvmMain/org/koin/core/context/GlobalContext.kt`, confirmed by downloading and reading
the real `koin-core-jvm:4.2.2-sources.jar`). This is Kettle's ordinary, already-correctly-handled
`GETSTATIC_INSTANCE`/`INVOKEVIRTUAL` shape — SC3's "zero regression" claim is proven true by construction:
after this fix, `hasRealDispatchableTwin` will find a real non-static method for every one of
`GlobalContext`'s members (there IS one), so `hasDispatchableTwin` stays `true` and `jvmOwnerIsStatic` stays
`false`, identical to today. **`Koin.get(KClass, ...)`** (the sibling non-reified SC3 call site) is an
ordinary `public final` instance method on a plain Kotlin `class` (`org.koin.core.Koin`, not an `object` at
all) — it never goes through `RuntimeBackingSpec.MODULE_FACADE`/`facadeForwarders` in the first place (a
plain class's own methods are called straight through TASTY onto the real root class, per
`RuntimeBackingSpec.kt`'s own "classDef.methods get NO module-class forwarder at all" comment, lines
715-723) — entirely untouched by this fix by construction, not merely by measurement.

**Fixture recipe confirmed by compiling it, not assuming it** (this session, `kotlinc-jvm 2.0.21`):
```kotlin
object StaticOnlyFixture {
    @JvmStatic fun greet(name: String): String = "hello, $name"
    @JvmStatic fun answer(): Int = 42
}
object MixedFixture {
    @JvmStatic fun staticOnly(): Int = 1
    fun ordinary(): Int = 2
}
```
`javap -p` output:
```
public final class kettle.fixture.StaticOnlyFixture {
  public static final kettle.fixture.StaticOnlyFixture INSTANCE;
  private kettle.fixture.StaticOnlyFixture();
  public static final java.lang.String greet(java.lang.String);
  public static final int answer();
}
public final class kettle.fixture.MixedFixture {
  public static final kettle.fixture.MixedFixture INSTANCE;
  private kettle.fixture.MixedFixture();
  public static final int staticOnly();   // static-only
  public final int ordinary();            // ordinary instance method, unaffected
}
```
This is the exact, minimal, general recipe SC2's regression fixture needs — per-member granularity (a
`MixedFixture`-shaped sibling proves the fix is member-level, not object-level) confirmed empirically, not
assumed. **Companion edge case, also confirmed by compiling it** (not merely inferred from the property-side
KDoc's claim): a companion's own `@JvmStatic fun` member keeps a real, non-static instance method on the
companion's own class file — `@JvmStatic override fun` is rejected by `kotlinc` entirely
(`error: override member cannot be '@JvmStatic' in an object`), so no override can ever be static-only:
```kotlin
class Widget { companion object { @JvmStatic fun create(): Widget = Widget() } }
```
```
public final class kettle.fixture.Widget$Companion {
  private kettle.fixture.Widget$Companion();
  public final kettle.fixture.Widget create();   // instance method -- NOT static, despite @JvmStatic
  public kettle.fixture.Widget$Companion(kotlin.jvm.internal.DefaultConstructorMarker);
}
```
This confirms the widened extractor condition is safe to apply uniformly to `KDeclKind.OBJECT` (which
already covers both plain objects AND companions, per `isCompanion` being a separate flag on the same
`kind`) with **no** extra `!isCompanion` guard needed — `hasRealDispatchableTwin` returns `true` for a
companion member by construction, exactly the same "safe by construction" reasoning
`MetadataClassExtractor.kt`'s own existing `hasStaticOnlyGetter` comment (line 342-344) already relies on
for the sibling property case.

## The Exact Bug Location

**Location 1 — the fact is never collected for an object's own function**
(`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt:316-324`):
```kotlin
                    }.map { decl ->
                        // Only a value class's own member can compile static-only -- every other function
                        // keeps the default `true` unconditionally, matching IrModuleExtractor.
                        if (kmClass.isValue) {
                            decl.copy(hasDispatchableTwin = classFile.hasRealDispatchableTwin(decl.name))
                        } else {
                            decl
                        }
                    },
```
The comment's own premise ("Only a value class's own member can compile static-only") is the exact false
assumption this phase corrects — `KoinJavaComponent` is a plain `object`, never a value class, and genuinely
compiles static-only. `KotlinClassFile.hasRealDispatchableTwin` (lines 478-482, same file) is a fully general
ASM check with zero value-class-specific logic in its own body:
```kotlin
    private fun KotlinClassFile.hasRealDispatchableTwin(declaredName: String): Boolean =
        node.methods.orEmpty().any { method ->
            (method.name == declaredName || method.name.startsWith("$declaredName-")) &&
                (method.access and Opcodes.ACC_STATIC) == 0
        }
```
— it is gated to value classes only by its ONE caller, not by anything in its own implementation. The
sibling property-side mechanism (`hasStaticOnlyGetter`, lines 489-494, and its own caller at lines 341-352)
is **already general** — already keyed on `kind == KDeclKind.OBJECT`, with no value-class restriction at
all:
```kotlin
                    }.map { decl ->
                        // Only a plain (non-companion) object's own getter can be genuinely static-only --
                        // a companion's own class file always carries an INSTANCE getter, so the ASM check
                        // below returns false for it by construction.
                        val getterName = decl.jvmGetterName
                        if (kind == KDeclKind.OBJECT && getterName != null &&
                            classFile.hasStaticOnlyGetter(getterName)
                        ) {
                            decl.copy(jvmGetterIsStatic = true)
                        } else {
                            decl
                        }
                    }.map { ... },
```
This is the EXACT precedent to mirror for functions — the only reason it does not already cover functions is
that `hasDispatchableTwin` (the function-level equivalent fact) was introduced later, for a narrower
value-class-only need, and nobody has yet widened its own gating condition the way the property path's
gating condition was already widened.

**Location 2 — the (now-available, but still unread) fact is never consulted for an object's own function**
(`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1327-1343`, `mapObjectDef`):
```kotlin
            // A plain Kotlin object's own methods are JVM INSTANCE methods on the object's own class, reached
            // through its INSTANCE field (measured fact) -- ModuleFacadeRuntimeBacking's forwarder must
            // therefore GETSTATIC INSTANCE; INVOKEVIRTUAL, never INVOKESTATIC. A `@JvmStatic val` property
            // getter is the one exception (bare static getter, no instance twin), so its value threads
            // through the real `jvmGetterIsStatic` fact instead of the unconditional `false` below.
            val methods = decl.functions
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .flatMap { it.map(decl.fullName, jvmOwnerIsStatic = false) }      // <- always false
                .toList()
                .let { resolveOperatorAliasCollisions(it, decl.fullName) }
                .let { resolveDefaultOverloadCollisions(it, decl.fullName) }
            val values = decl.properties
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .mapNotNull { it.map(decl.fullName, jvmOwnerIsStatic = it.jvmGetterIsStatic) }   // <- already correct, per-declaration
                .toList()
```
The comment's own stated premise ("A `@JvmStatic val` property getter is the one exception") is the second
half of the same false assumption — this research shows `@JvmStatic fun` is an equally real exception, just
not yet modeled. `mapObjectDef` is the SINGLE choke point for every `Scala3ObjectDef` Kettle ever builds —
confirmed by grepping every call site (`KotlinToScala3Mapper.kt:513, 627, 653, 846, 932`): a plain top-level
object AND every companion object (data-class companion, plain-class companion, enum... no — enum companions
route through a separate, fully-synthesized path, see `mapEnumClass`, out of scope by construction since
`EnumSynthesis` never forwards to real Kotlin bytecode at all) are built through this exact function. One fix
point here is therefore sufficient for every object/companion shape that can possibly exhibit this bug.

## Why The Existing Machinery Already Proves The Downstream Path Works

Once `jvmOwnerIsStatic` carries the correct per-declaration fact, **every** downstream consumer already
branches correctly — confirmed by reading each one, not assumed:

1. **`RuntimeBackingSpec.Forwarder.hostIsStatic`** (`RuntimeBackingSpec.kt:483`) is set directly from
   `def.jvmOwnerIsStatic` at every `methodForwarders`/`suspendForwarders`/`valueForwarders` call site in
   `facadeForwarders` (lines 1373, 1419, 1448). No further change needed there.
2. **The `DefaultReceiverSource` decision tree** for `defaultForwarders`/`operatorAliases`/`directBoxBridges`
   (lines 1489-1494, 1520-1524, 1553-1557) ALREADY checks `def.jvmOwnerIsStatic` FIRST, in every single one of
   the three places, before falling back to `GETSTATIC_COMPANION_FIELD`/`GETSTATIC_INSTANCE`:
   ```kotlin
   val receiverSource = when {
       def.jvmOwnerIsStatic -> DefaultReceiverSource.NONE
       companionOuterInternalName != null -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
       else -> DefaultReceiverSource.GETSTATIC_INSTANCE
   }
   ```
   Once `jvmOwnerIsStatic` is `true` for `KoinJavaComponent`'s members, this already selects `NONE`.
3. **`buildDefaultForwarder`'s own descriptor computation** (`RuntimeBackingSpec.kt:1641-1657`) already
   special-cases `DefaultReceiverSource.NONE` to omit the receiver prefix entirely:
   ```kotlin
   val receiverDescriptor = when (receiverSource) {
       DefaultReceiverSource.NONE -> { "" }
       ...
       else -> { "L$host;" }
   }
   ```
   This is EXACTLY what resolves the second observed skip class ("the real `$default` method genuinely does
   not exist") — today the descriptor is wrongly computed WITH a receiver prefix (because `receiverSource`
   wrongly resolves to `GETSTATIC_INSTANCE`), so the computed `defaultMethodDescriptor` never matches the
   real, receiver-less `inject$default(Class, Qualifier, Function0, int, Object)` kotlinc actually compiled
   (confirmed by `javap -p`, Location 1's citation above).
4. **`ModuleFacadeRuntimeBacking`'s own forwarding-shapes KDoc** (lines 32-36) already documents BOTH shapes
   as measured, already-supported cases — the static-host shape is not new, it is the SAME shape a file
   facade (a top-level function) already uses today:
   ```
   // static host (a file facade): ALOAD 1..N; INVOKESTATIC host.name descriptor; <return>
   // instance host (a plain object): GETSTATIC host.INSTANCE Lhost;; ALOAD 1..N; INVOKEVIRTUAL host.name descriptor; <return>
   ```
5. **`ModuleFacadeRuntimeBacking.apply`'s own verify step** (lines 616-621) is the exact code producing the
   measured skip message quoted above — it already fails SAFELY (skip with a located reason, never emit a
   lying forwarder) on a `hostIsStatic` mismatch; once the mismatch is eliminated at the source, this code
   needs no change to correctly take the `hostIsStatic` branch (confirmed the branch itself exists and is
   exercised today by every top-level/file-facade function, lines 661-672 for the `INVOKESTATIC` branch, ~713
   for `INVOKEVIRTUAL`).

**Conclusion: zero change needed in `kettle-tasty-emitter` for this phase.** The entire fix is two
`kettle-metadata-frontend`/`kettle-mapper` edits that correct a fact-collection omission; the consuming
machinery was already built general enough and is already exercised today by other, already-working call
shapes (top-level functions for the static branch, `@JvmStatic val` properties for the "static-only object
member" branch specifically).

## Concrete Fix Mechanism Proposal

### Fix 1 (`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt:316-324`)

Widen the gating condition from `kmClass.isValue` to `kmClass.isValue || kind == KDeclKind.OBJECT`, reusing
the exact same `hasRealDispatchableTwin` call already present — zero new helper function, zero new ASM read:
```kotlin
                    }.map { decl ->
                        // A value class's own member, or a plain/companion object's own member, can compile
                        // static-only -- every other function (a top-level/extension function, an ordinary
                        // class member) keeps the default `true` unconditionally, matching IrModuleExtractor.
                        // A companion's own @JvmStatic member always keeps a real instance twin on the
                        // companion's own class file (measured: an @JvmStatic override is rejected by
                        // kotlinc entirely, and an ordinary @JvmStatic companion member still compiles a
                        // real, non-static instance method on Companion's own class) -- hasRealDispatchableTwin
                        // returns true for it by construction, mirroring hasStaticOnlyGetter's identical
                        // reasoning for the sibling property case below.
                        if (kmClass.isValue || kind == KDeclKind.OBJECT) {
                            decl.copy(hasDispatchableTwin = classFile.hasRealDispatchableTwin(decl.name))
                        } else {
                            decl
                        }
                    },
```
`kind` is already in scope at this exact point in `extractClass` (it is read two lines above, at line 319's
own sibling condition, and used again at line 346 for the property case) — no new parameter threading
needed.

### Fix 2 (`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1332-1336`, `mapObjectDef`)

Read the now-correctly-populated fact instead of hardcoding `false`, mirroring the adjacent property line's
exact pattern:
```kotlin
            val methods = decl.functions
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .flatMap { it.map(decl.fullName, jvmOwnerIsStatic = !it.hasDispatchableTwin) }
                .toList()
                .let { resolveOperatorAliasCollisions(it, decl.fullName) }
                .let { resolveDefaultOverloadCollisions(it, decl.fullName) }
```
The surrounding comment (quoted under "The Exact Bug Location" above) should be updated to drop its own
"measured fact"/"one exception" framing, since it is no longer exclusively a property-side exception.

**No third fix is needed.** `decl.values`' own `jvmOwnerIsStatic = it.jvmGetterIsStatic` (line 1342) is
already correct and untouched; every downstream `RuntimeBackingSpec`/`ModuleFacadeRuntimeBacking` consumer is
already correct (see above); `kettle-compiler-plugin`'s own `IrModuleExtractor.kt:429` has an analogous gap
(`hasDispatchableTwin = !ownerIsValueClass || function.overriddenSymbols.isNotEmpty()`, also value-class-only)
but is a **separate extraction path** (live Kotlin IR, used only when Kettle's own plugin compiles Kotlin
source directly — e.g. `kettle-runtime`'s own module — never when deriving an already-published jar like
koin-core). See "Open Questions" below for why this is recommended OUT of this phase's scope.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Deciding whether an object/companion member has a real instance-dispatchable JVM form | A new ASM pass, a new model field, or a new `RuntimeBackingKind` | The EXISTING `KFunctionDecl.hasDispatchableTwin` field + `KotlinClassFile.hasRealDispatchableTwin` ASM helper, both already general-purpose, currently gated to value classes only | Building a parallel mechanism (e.g. a new `jvmMethodIsStatic` field mirroring `jvmGetterIsStatic` instead) would duplicate logic `hasDispatchableTwin` already provides identically, and would need its own new test coverage from scratch instead of inheriting the value-class path's existing coverage as a sibling precedent |
| Emitting an `INVOKESTATIC`-shaped forwarder body for a static-only object member | A new runtime-backing shape/kind, a new emitter code path | The EXISTING `ModuleFacadeRuntimeBacking.apply`'s `hostIsStatic` branch (already exercised today for every top-level/file-facade function) | Confirmed by reading the emitter's own code and KDoc — the static-host shape is not new, just never reached for an object member because the upstream fact was always wrong |
| Computing the correct `$default`-forwarder receiver descriptor for a static-only member | New logic inside `buildDefaultForwarder` | The EXISTING `DefaultReceiverSource.NONE` branch (already selected correctly once `jvmOwnerIsStatic` is true) | Confirmed by reading `buildDefaultForwarder`'s own descriptor-computation `when` — `NONE` already omits the receiver prefix exactly as the real, receiver-less `$default` method needs |

**Key insight:** every piece of machinery this bug needs was already built — for a different but structurally
identical need (value classes, and `@JvmStatic val` properties). The fix is admitting a second real-world
trigger into an existing, general mechanism, not inventing a new one.

## Common Pitfalls

### Pitfall 1: Assuming `hasDispatchableTwin` needs widening on the PROPERTY side too

The property side already has its OWN, independent, already-general mechanism (`jvmGetterIsStatic`, computed
via `hasStaticOnlyGetter`, already gated on `kind == KDeclKind.OBJECT` with no value-class restriction). Do
not also widen `hasDispatchableTwin`'s property-side computation (`MetadataClassExtractor.kt:325-340`) — that
would be redundant (two independent flags computing overlapping facts for properties) and is not what
`mapObjectDef`'s `values` mapping reads from (it already reads `jvmGetterIsStatic`, not `hasDispatchableTwin`).
Scope this fix to the FUNCTION side (`hasDispatchableTwin`) only.

### Pitfall 2: Treating `kettle-compiler-plugin`'s `IrModuleExtractor.kt` as part of this fix

`IrModuleExtractor.kt:429` has the identical restrictive pattern (`!ownerIsValueClass || ...`), but it backs
a DIFFERENT extraction path — live Kotlin IR, exercised only when Kettle's own compiler plugin is attached
directly to a `kotlinc` invocation (Kettle's own `kettle-runtime` module, and any Kettle-side compiler-plugin
test fixture). `koin-core-jvm` — like every real published library jar Kettle derives — goes through
`kettle-metadata-frontend`'s `MetadataClassExtractor` exclusively; it is never compiled with Kettle's plugin
attached. Fixing `IrModuleExtractor.kt` is not required to close DI-01 and is explicitly out of this phase's
scope (see "Open Questions").

### Pitfall 3: Forgetting the TWO independent skip classes in the measured evidence

The live reproduction's `d.skipped` output shows TWO distinct skip messages per affected member: one for the
PRIMARY forwarder ("...to be an instance method, but it is static; skipped") and one for its `$default`
sibling ("...but that host declares no such member..."). Both are caused by the SAME single upstream fact
(`jvmOwnerIsStatic`), but they are two DIFFERENT code paths inside `ModuleFacadeRuntimeBacking`/
`RuntimeBackingSpec` (`Forwarder.hostIsStatic` verification vs. `DefaultForwarder`'s receiver-descriptor
computation). A fix verification that only checks the first skip class and forgets the five `$default`
siblings would under-count the fix's own effect — the real jar derivation report's `skipped` count should
drop by the FULL measured count (5 primary + 6 `$default`, 11 total skip lines, confirmed in this session's
fresh JUnit XML) once fixed, not just 5.

## Regression Fixture Design (SC2/SC3)

**Recommended pattern, mirroring Phase 99's own ACTUAL (not originally-researched) precedent:** Phase 99's
own planning deliberately avoided editing or extending a shared, frozen, whole-jar-hygiene-tested fixture
(`kettle-testkit`'s `coreFixture`) and instead created a brand-new, small, LOCAL Gradle source set scoped to
the exact module whose unit tests need it (`kettle-metadata-frontend`'s own `collectionSupertypeFixture`,
wired directly into `kettle-metadata-frontend/build.gradle.kts`, consumed by a new
`CollectionSupertypeClassifierExtractionTest.kt`) — explicitly reasoned in `99-01-SUMMARY.md`: "Local
per-module Gradle fixture source set... as the preferred pattern over reusing a frozen, whole-jar-hygiene-
tested fixture... when a deliberately-RED-pre-fix class would collide with that fixture's own existing
all-green hygiene tests." Phase 100 should follow the SAME actual precedent, not the stale "reuse an existing
frozen fixture" framing that might otherwise seem attractive on paper.

**Recommended fixture** (new local Gradle source set, e.g. `staticOnlyObjectFixture`, package
`kettle.staticonly`, wired into `kettle-metadata-frontend/build.gradle.kts` the same way
`collectionSupertypeFixture` was for Phase 99):
```kotlin
package kettle.staticonly

object StaticOnlyObject {
    @JvmStatic
    fun greet(name: String): String = "hello, $name"

    @JvmStatic
    fun answer(): Int = 42
}

// Negative/stability control -- proves the fix is member-level, not object-level.
object MixedStaticAndInstanceObject {
    @JvmStatic
    fun staticOnly(): Int = 1

    fun ordinary(): Int = 2
}
```
**New unit test** (new file, mirroring `CollectionSupertypeClassifierExtractionTest.kt`'s own exact
`MetadataClassExtractor.extractClass` + fixture-jar-via-system-property pattern — direct JVM-level assertion,
no scalac needed):
- `StaticOnlyObject.greet`/`.answer` both extract with `hasDispatchableTwin == false` (SC2's "distinct,
  recognized runtime-backing case" proof, generalized beyond `KoinJavaComponent`).
- `MixedStaticAndInstanceObject.staticOnly` extracts `hasDispatchableTwin == false`, while
  `.ordinary` extracts `hasDispatchableTwin == true` on the SAME object — proves per-member granularity, not
  an object-level flag (SC3's "zero regression to an ordinary member" proof, at the unit level).
- A companion stability control (`class Widget { companion object { @JvmStatic fun create(): Widget =
  Widget() } }`) extracting `hasDispatchableTwin == true` for `create` — proves the widened `kind ==
  KDeclKind.OBJECT` condition does not regress the companion case (confirmed safe by construction above, but
  worth a pinned assertion per this module's own stated "drives the REAL... extractor... never a hand-built
  `KmClass`" testing convention, `ClassifierRefNormalizationTest.kt`).

**SC1/SC4 (the real-library end-to-end proof):** flip
`KoinCoreRealLibraryConsumerProofTest.kt`'s existing dedicated gap test (lines 166-211) from asserting the
`NoSuchMethodError` to asserting the real returned value, mirroring Phases 95/97/98/99's own precedent of
flipping an existing pinned-gap test rather than writing a new file. The existing `koinModuleFixture`/
`koinCoreProbe` Gradle wiring needs zero change. The flipped test should call `KoinJavaComponent.get(clazz)`
(and ideally `.getOrNull`/`.inject`/`.injectOrNull`/`.getKoin`, at least once each, to cover "every arity") in
a real started Koin context (the SAME `GlobalContext.startKoin`/`kettle.koinglue.KoinGlueKt.buildGreeterModule`
setup the other three passing tests in the same file already use) and assert on the real returned `Greeter`
value, not merely that it compiles.

## Code Examples

### The exact bug, current HEAD (verbatim)
```kotlin
// kettle-metadata-frontend/.../MetadataClassExtractor.kt:316-324
if (kmClass.isValue) {
    decl.copy(hasDispatchableTwin = classFile.hasRealDispatchableTwin(decl.name))
} else {
    decl
}

// kettle-mapper/.../KotlinToScala3Mapper.kt:1335 (mapObjectDef)
.flatMap { it.map(decl.fullName, jvmOwnerIsStatic = false) }
```

### The already-correct sibling pattern this fix mirrors exactly
```kotlin
// kettle-metadata-frontend/.../MetadataClassExtractor.kt:341-352 (property path, already general)
val getterName = decl.jvmGetterName
if (kind == KDeclKind.OBJECT && getterName != null && classFile.hasStaticOnlyGetter(getterName)) {
    decl.copy(jvmGetterIsStatic = true)
} else {
    decl
}

// kettle-mapper/.../KotlinToScala3Mapper.kt:1342 (mapObjectDef, property path, already correct)
.mapNotNull { it.map(decl.fullName, jvmOwnerIsStatic = it.jvmGetterIsStatic) }
```

### The downstream decision tree this fix needs zero change to (already correct, already present)
```kotlin
// kettle-tasty-emitter/.../RuntimeBackingSpec.kt:1489-1494 (one of three identical copies)
val receiverSource = when {
    def.jvmOwnerIsStatic -> DefaultReceiverSource.NONE
    companionOuterInternalName != null -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
    else -> DefaultReceiverSource.GETSTATIC_INSTANCE
}
```

### The measured skip this fix eliminates (verbatim, this session's fresh JUnit XML)
```
kettle: org/koin/java/KoinJavaComponent$.get expected org/koin/java/KoinJavaComponent.get(Ljava/lang/Class;Lorg/koin/core/qualifier/Qualifier;Lkotlin/jvm/functions/Function0;)Ljava/lang/Object; to be an instance method, but it is static; skipped
```
Produced by:
```kotlin
// kettle-tasty-emitter/.../ModuleFacadeRuntimeBacking.kt:616-621
if (actualIsStatic != hostIsStatic) {
    skippedMembers += "kettle: ${spec.moduleInternalName}.$name expected " +
        "$hostInternalName.$effectiveHostName$hostDescriptor to be " +
        "${if (hostIsStatic) "static" else "an instance method"}, but it is " +
        "${if (actualIsStatic) "static" else "an instance method"}; skipped"
    continue
}
```

## State of the Art

Not applicable in the usual ecosystem sense — this is an internal Kettle engine-fidelity fix, not a
library/framework choice. The one relevant "state of the art" fact worth recording: Kotlin's own
`@JvmStatic`-on-a-plain-`object`-function compiled-form (static-only, zero instance twin, confirmed with
`kotlinc 2.0.21` in this session) is not a recent change or a deprecated/legacy shape — it is simply a
less-commonly-exercised compiled shape than the "static + delegating instance method" pair most Kotlin/Java
interop documentation describes, which only applies in practice to some object shapes, not universally.

## Open Questions

1. **Should `kettle-compiler-plugin`'s `IrModuleExtractor.kt:429` also be widened, for consistency?**
   - What we know: it has the structurally identical restrictive pattern
     (`hasDispatchableTwin = !ownerIsValueClass || function.overriddenSymbols.isNotEmpty()`), gated to value
     classes only, same as the metadata-frontend path before this fix.
   - What's unclear: whether any REAL, in-scope consumer of the IR-extraction path (i.e. Kettle's own
     `kettle-runtime` module, or a `kettle-compiler-plugin` test fixture) ever declares a plain/companion
     object with an `@JvmStatic` member today, or is ever likely to.
   - Recommendation: leave it untouched for this phase. DI-01's own success criteria are all scoped to a
     real published jar (the metadata-frontend path) and a "bare regression fixture" whose most natural,
     precedent-matching implementation (per the Regression Fixture Design section above) is itself a
     plain-`kotlinc`-compiled jar run through the SAME metadata-frontend path, not through
     `kettle-compiler-plugin`. Fixing `IrModuleExtractor.kt` too would be a second, independent generalization
     with its own separate test surface (`ValueClassIrProbeTest.kt`'s own precedent) and risks scope creep
     beyond DI-01's own stated success criteria. If the planner wants full consistency across both
     extraction paths, this should be called out explicitly as a deliberate scope decision, not silently
     done or silently skipped.

2. **Does the `varargCollisionDiagnostics`/`resolveVarargDescriptorCollisions` safety net interact with this
   fix at all?**
   - What we know: `KoinJavaComponent` has no overloaded same-named vararg members among its five public
     functions (confirmed via the `javap -p` listing above — no `vararg` parameters anywhere in its surface).
   - What's unclear: nothing specific to this phase; flagged only so the planner's own full-suite regression
     gate (below) is not surprised by an unrelated vararg-collision diagnostic if some OTHER real-library
     object happens to combine both shapes (static-only members AND vararg overloads) somewhere in the full
     test suite.
   - Recommendation: no action needed; the full-suite gate is the safety net.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 via Gradle; direct JVM-side assertions for `kettle-metadata-frontend`'s own unit-level regression fixture (no scalac needed — mirrors `CollectionSupertypeClassifierExtractionTest.kt`'s exact pattern, Phase 99's own actual precedent); `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution for the koin-core real-library proof (flipping the existing pinned-gap test) |
| Config file | None dedicated for the fix itself. The new fixture needs ONE new local Gradle source set in `kettle-metadata-frontend/build.gradle.kts` (e.g. `staticOnlyObjectFixture`), mirroring `collectionSupertypeFixture`'s own exact wiring (`SourceSet` + `Jar` task + a `-Dkettle.<name>.jar=` system property on the module's own `test` task) — NOT a reuse of any `kettle-testkit` fixture (see Regression Fixture Design's precedent note) |
| Quick run command | `./gradlew :kettle-metadata-frontend:test --tests "*StaticOnlyObject*" --rerun` (the fix + the new unit-level fixture/assertions) / `./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun` (the real-jar proof, flipped gap test) |
| Full suite command | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| Estimated runtime | Quick commands: well under 5 minutes each (no new real-library resolution; `koinCoreProbe`'s classpath has been fully resolved/wired since Phase 91). Full suite: comparable to Phase 99's measured baseline — this fix touches exactly two files, both narrowly in the object/companion function-mapping path; the full-suite gate is the safety net for any OTHER real-library proof test whose library exercises a static-only object member Kettle has not yet measured (none identified by this research among Phases 90-99's already-closed libraries). |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DI-01 | `StaticOnlyObject.greet`/`.answer` extract with `hasDispatchableTwin == false`; `MixedStaticAndInstanceObject.staticOnly` is `false` while `.ordinary` stays `true` on the SAME object (SC2, generality + per-member granularity) | unit | `./gradlew :kettle-metadata-frontend:test --tests "*StaticOnlyObject*"` (new fixture + new test file) | ❌ Wave 0 — new fixture source set + new test file |
| DI-01 | A companion's own `@JvmStatic fun` member stays `hasDispatchableTwin == true` — zero regression to the companion shape (part of SC3, unit-level stability control) | unit | same command as above (new assertion in the same new test file) | ❌ Wave 0 — same new file |
| DI-01 | `KoinJavaComponent.get`/`.getOrNull`/`.inject`/`.injectOrNull`/`.getKoin` are all callable from a real Scala 3 consumer against the real published jar without `NoSuchMethodError`, real JVM (SC1) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun` | ✅ exists (flip the existing dedicated gap test, lines 166-211, from the `NoSuchMethodError` assertion to a real value assertion) |
| DI-01 | `GlobalContext`/`Koin.get(KClass, ...)` remain unaffected — zero regression (SC3, real-library level) | real-library consumer proof | same command as SC1 — the file's OTHER three `@Test` methods already exercise this path and must stay green, unchanged | ✅ exists (no new file; confirm the other three tests in the same file still pass) |
| DI-01 | Both Scala 3 matrix legs pass the real, value-asserted proof (SC4) | real-library consumer proof | same command as SC1; both legs are currently `3.9.0` per `gradle.properties:19-20`, so a single invocation currently covers both | ✅ exists (same flipped file; no second-leg-specific work needed today) |

### Sampling Rate

- **Per task commit:** `./gradlew :kettle-metadata-frontend:test --tests "*StaticOnlyObject*"` for the fix
  + unit fixture; `./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun`
  for the real-jar flip.
- **Per wave merge:** both quick commands above together, plus
  `./gradlew :kettle-tasty-emitter:test --tests "*ModuleFacadeRuntimeBacking*" --tests "*RuntimeBackingSpec*"`
  (confirm the emitter's own existing test suite is genuinely untouched — this phase should produce a
  zero-diff on every file under `kettle-tasty-emitter`, per "Why The Existing Machinery Already Proves The
  Downstream Path Works" above; a diff there is a signal the fix has drifted from the recommended, minimal,
  two-file mechanism).
- **Phase gate:** the full suite command above, green before `/gsd:verify-work`. Clear
  `~/.kettle/consumer-cache` before the gate (a stale cached derived jar for koin-core from a PRE-fix run
  would mask a RED→GREEN flip — the same caution Phases 97/98/99's own research already name for other
  real-library jars).

### Wave 0 Gaps

- [ ] The new local `staticOnlyObjectFixture` Gradle source set in `kettle-metadata-frontend/build.gradle.kts`
  (new `SourceSet`/`Jar` task/system-property wiring on the module's own `test` task — mirrors
  `collectionSupertypeFixture`'s exact Phase 99 precedent, NOT a reuse of any `kettle-testkit` fixture).
- [ ] The new fixture source itself (`kettle.staticonly.StaticOnlyObject`/`MixedStaticAndInstanceObject`, plus
  a companion stability control) — see Regression Fixture Design above for the exact recipe, already
  confirmed by compiling it in this research session.
- [ ] A new unit test file (e.g. `StaticOnlyObjectExtractionTest.kt`) asserting the 3 unit-level facts named
  in the Phase Requirements → Test Map table above, mirroring `CollectionSupertypeClassifierExtractionTest.kt`'s
  exact `MetadataClassExtractor.extractClass` + system-property-driven fixture-jar pattern.
- [ ] `KoinCoreRealLibraryConsumerProofTest.kt`'s existing dedicated gap test (lines 166-211) needs to be
  flipped from a tripwire (`NoSuchMethodError`) assertion to a real value assertion — a plan-time edit to an
  EXISTING file (same precedent as Phases 95/97/98/99's own flips of their respective real-library proof
  tests), not a new file.
- [ ] `docs/FEATURE_PARITY.md`'s existing koin-core `KoinJavaComponent` Known-gap bullet (lines 463-477) needs
  a closing edit once the fix lands — from "Measured, not yet fixed" framing to a closed/fixed framing, while
  PRESERVING the separate, still-open seven-reified-refusals bullet immediately above it (out of this phase's
  scope — do not touch that bullet).

## Scope Guards

This phase must NOT touch:

- **The 5 pre-existing untracked phase directories** left by earlier phases: `.planning/phases/
  38-companion-surface-backing/`, `39-default-parameter-bridge-exposure/`,
  `40-generic-array-vararg-support/`, `40.1-query-facade-supertype-fix/`,
  `57-ergonomics-ground-truth-spikes-verdicts/`. Never stage them; never run `git add -A`/`git add .`.
- **`KoinCoreRealLibraryConsumerProofTest.kt`'s own seven-reified-refusals test** (the FIRST `@Test` method in
  the file) and its own `docs/FEATURE_PARITY.md` bullet (lines 453-462) — that is a SEPARATE, already-closed,
  by-design `PARTIAL` verdict (`COMMUNITY-10`, Phase 91) that stays exactly as-is; only the SECOND,
  `KoinJavaComponent`-specific bullet (463-477) and the dedicated gap `@Test` are in scope.
- **Any other real-library proof test** besides `KoinCoreRealLibraryConsumerProofTest.kt` — in particular, do
  not touch `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt` (Phase 99, closed),
  `ExposedCoreRealLibraryConsumerProofTest.kt` (Phase 97, closed), `MoshiKotlinRealLibraryConsumerProofTest.kt`
  (Phase 98, closed), `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` (Phases 95/96, closed), or
  `KotlinLoggingRealLibraryConsumerProofTest.kt`/`KotlinxHtmlRealLibraryConsumerProofTest.kt` (Phases 101-102,
  not yet planned, independent per the ROADMAP's own "independent of Phases 95-99, 101-102" framing).
  **Caveat worth flagging to the planner:** because this fix is a general front-end/mapper change (not a
  koin-core-specific patch), it may ALSO silently change behavior for any OTHER real-library proof test whose
  library directly exercises a static-only `@JvmStatic`-on-an-object/companion function shape — the full-suite
  gate (above) is the safety net; any such change found must be disclosed, not silently absorbed into this
  phase's own commit without comment. No such library was identified among Phases 90-99's own closed
  evidence during this research.
- **`kettle-compiler-plugin`'s `IrModuleExtractor.kt`** — the structurally identical but functionally separate
  IR-extraction-path gap, explicitly named as an Open Question above and recommended out of scope.
- **`docs/FEATURE_PARITY.md`'s seven-reified-refusals koin-core bullet** (lines 453-462) — stays exactly as-is;
  only the `KoinJavaComponent` static-only bullet (463-477) gets a closing edit.
- **`MetadataClassExtractor.kt`'s property-side `hasDispatchableTwin` computation** (lines 325-340) and its
  already-correct, independent `jvmGetterIsStatic`/`hasStaticOnlyGetter` mechanism (lines 341-352, 489-494) —
  both already correct for this exact shape family; a diff to either is a signal of scope creep (Pitfall 1).
- **`kettle-tasty-emitter` — every file under it.** This phase's own fix should produce a ZERO-diff there (see
  "Why The Existing Machinery Already Proves The Downstream Path Works"). A diff anywhere under
  `kettle-tasty-emitter/src/main` is a signal the fix has drifted from the recommended, minimal mechanism.

## Sources

### Primary (HIGH confidence — direct measurement in this research session)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` — read in full;
  exact bug location confirmed (lines 316-324, the restrictive `if (kmClass.isValue)` gate on functions'
  `hasDispatchableTwin`; lines 325-340, the sibling property-side gate, confirmed out of scope per Pitfall 1;
  lines 341-352, the already-general `jvmGetterIsStatic`/`hasStaticOnlyGetter` precedent this fix mirrors;
  lines 478-494, `hasRealDispatchableTwin`/`hasStaticOnlyGetter`'s own fully general ASM implementations).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — read in full around lines
  1302-1364 (`mapObjectDef`, the exact second bug location, lines 1332-1336); grepped every `mapObjectDef(`
  call site (lines 513, 627, 653, 846, 932) confirming it is the sole choke point for every object/companion
  shape; read lines 1860-1877 confirming `hasDispatchableTwin`'s OTHER consumer (`valueClassMemberBridge`,
  gated on `ownerIsValueClass`) is structurally disjoint from this fix (always `false` for a plain/companion
  object) and cannot be affected by this change.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — read in full
  (2413 lines, read in sections); confirmed `Forwarder.hostIsStatic` (line 483) and its three identical
  `DefaultReceiverSource` decision-tree copies (lines 1489-1494, 1520-1524, 1553-1557) already branch
  correctly on `def.jvmOwnerIsStatic`; confirmed `buildDefaultForwarder`'s own `DefaultReceiverSource.NONE`
  receiver-descriptor special case (lines 1641-1657) already omits the receiver prefix exactly as needed.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` — read
  lines 1-60 (the file's own forwarding-shapes KDoc, lines 18-39, documenting BOTH the static-host and
  instance-host shapes as already-measured) and lines 538-625 (`apply`'s own verify step, confirmed to
  produce the EXACT measured skip message this session's fresh test run reproduced verbatim).
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — read lines 160-300; confirmed
  `KFunctionDecl.hasDispatchableTwin` (line 224) and `KPropertyDecl.hasDispatchableTwin`/`jvmGetterIsStatic`
  (lines 283-298) already exist with the exact shape needed, no new model field required.
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:429` — grepped; confirmed
  the structurally identical, separately-gated restriction on the IR-extraction path, and confirmed (by
  reading `KotlinDecls.kt`'s own doc and this file's own usage) it is a genuinely separate extraction path
  from `MetadataClassExtractor`, never exercised when deriving a published jar (Open Question 1).
- Real `io.insert-koin:koin-core-jvm:4.2.2.jar`, resolved from the local Gradle cache
  (`~/.gradle/caches/modules-2/files-2.1/io.insert-koin/koin-core-jvm/4.2.2/.../koin-core-jvm-4.2.2.jar`) —
  `javap -p` run in this session against `org/koin/java/KoinJavaComponent.class`,
  `org/koin/core/context/GlobalContext.class`, and `org/koin/core/Koin.class`, confirming the exact static/
  instance bytecode shapes cited above.
- Real `io.insert-koin:koin-core-jvm:4.2.2-sources.jar`, downloaded from Maven Central in this session —
  read `org/koin/java/KoinJavaComponent.kt` in full (confirmed every member carries `@JvmStatic`) and
  `org/koin/core/context/GlobalContext.kt`'s existence/package (confirmed zero `@JvmStatic` anywhere in that
  file via its own compiled bytecode shape).
- Self-compiled fixtures, this session, `kotlinc-jvm 2.0.21` + `javap -p`: `StaticOnlyFixture`/`MixedFixture`
  (plain-object per-member static-only recipe, confirmed) and `Widget$Companion` (companion `@JvmStatic`
  safety confirmation, including the `@JvmStatic override` compile-error confirmation).
- Live Gradle run, this session: `./gradlew :kettle-testkit:test --tests
  "*KoinCoreRealLibraryConsumerProofTest*" --rerun --console=plain` — `BUILD SUCCESSFUL`, all 5 tests PASS
  (confirming the gap still reproduces exactly on current HEAD, after Phases 92/94-99); read the fresh JUnit
  XML (`kettle-testkit/build/test-results/test/TEST-...KoinCoreRealLibraryConsumerProofTest.xml`) for the
  exact, verbatim skip-message text quoted throughout this document.
- `git log --oneline -- .../MetadataClassExtractor.kt` / `.../KotlinToScala3Mapper.kt` — confirmed the most
  recent touches to each file (Phase 99's `20cb6f34` for the extractor, touching only the UNRELATED
  supertype-candidate loop; Phase 97's `57ce2c64`/`1ffe67a1` for the mapper, touching only UNRELATED
  nested-visibility logic) — neither fix's own diff intersects the two lines this phase needs.
- `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-GATE-EVIDENCE.md`,
  `91-05-SUMMARY.md` — grepped/read; original measurement and the gap's own repeated, explicit naming.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt` — read
  in full; confirmed the existing pinned-gap test's exact shape and the three already-passing
  `GlobalContext`/`Koin.get` proofs this fix must not regress.
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CollectionSupertypeClassifierExtractionTest.kt`
  and `.planning/phases/99-kotlinx-collections-immutable-supertype-classifier-member-visibility/99-01-SUMMARY.md`
  — read in full; confirmed Phase 99's own ACTUAL (not merely researched) fixture-design precedent, including
  its own explicit reasoning for a new local source set over reusing a frozen shared fixture.
- `kettle-testkit/build.gradle.kts` (grepped `coreFixture`/`frozen`) — confirmed the "frozen evidence, not
  edited" convention governing `kettle-testkit`'s own shared fixtures, informing the Regression Fixture
  Design's recommendation against reusing one for this phase.
- `docs/FEATURE_PARITY.md:453-477` — read; confirmed both koin-core bullets (the separate, out-of-scope
  seven-reified-refusals bullet, and the in-scope `KoinJavaComponent` bullet).
- `.planning/REQUIREMENTS.md:63-65, 122`, `.planning/ROADMAP.md`'s Phase 100 section (read via direct `sed`
  range) — exact requirement/SC wording.
- `.planning/config.json` — confirmed `workflow.nyquist_validation: true`, so this Validation Architecture
  section is required.
- `gradle.properties:16-20` — confirmed both Scala matrix legs (`kettleScalaLtsVersion`,
  `kettleScalaLatestVersion`) are currently both `3.9.0`.

### Secondary (MEDIUM confidence)
- None needed — every claim in this research was directly verified against the repository's own source, a
  live test run, a live `javap`/`kotlinc` measurement, or the project's own prior-phase planning documents; no
  external/ecosystem research beyond reading koin-core's own real published jar/sources jar was in scope for
  this internal engine-fidelity bug.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Bug location / fix mechanism: HIGH — both locations read directly, both read in the context of their full
  surrounding function; the fix reuses an already-existing, already-correct sibling mechanism
  (`jvmGetterIsStatic`/`hasStaticOnlyGetter`) proven correct for the identical shape family at a sibling call
  site, and the entire downstream consumption chain was read and confirmed to already branch correctly.
- Live reproduction: HIGH — a fresh Gradle test run this session, plus `javap -p` against the real jar and
  two self-compiled confirming fixtures (plain object, companion), not assumed from documentation alone.
- Regression fixture design: HIGH — the exact recipe was compiled and `javap`-ed in this session, not
  inferred; the Gradle-wiring pattern recommendation is grounded in Phase 99's own actual (not merely
  researched) precedent, read directly from its summary.
- Scope guards / Open Questions: HIGH — every adjacent file/test/bullet named was read or grepped directly;
  the one deliberately-deferred item (`IrModuleExtractor.kt`) is named with its own reasoning, not silently
  dropped.

**Research date:** 2026-10-23
**Valid until:** 30 days (an internal, stable-codebase engine-fidelity bug; no external dependency drift
risk — the only external fact this research relies on, `koin-core-jvm:4.2.2`'s own compiled bytecode shape,
is permanently pinned by that exact, already-published jar version).

## RESEARCH COMPLETE
