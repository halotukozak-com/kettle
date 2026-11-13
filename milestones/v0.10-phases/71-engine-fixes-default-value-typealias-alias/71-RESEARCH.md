# Phase 71: Engine Fixes — Default-Value Fidelity & Typealias Alias-Name Preservation — Research

**Researched:** 2026-10-07
**Domain:** Kotlin IR actualizer internals (`kotlin-compiler:2.4.0`) + `kotlin-metadata-jvm:2.4.0`'s
`KmType.abbreviatedType` — both read directly from source/real-compile, not from training-data recall.
**Confidence:** HIGH for KMP-04 (directly measured against the real pinned compiler, see the headline finding
below); HIGH for KMP-05's call-site location and API shape, MEDIUM for the exact scoping rule the fix should
use (a concrete, justified recommendation is given, but SC4's "zero golden-byte movement" bar makes this the
one thing the plan should still spike before committing).

## Summary

This phase was planned, in `.planning/research/SUMMARY.md`/`PITFALLS.md`, around the assumption that
`IrModuleExtractor.kt:622`'s `hasDefault = this.defaultValue != null` reads `false` for an `actual fun`
whose default lives only on the `expect` side — a real code-level bug requiring a fix that walks the
actual-to-expect IR correspondence. **This research directly measured that exact scenario against the real,
pinned `kotlin-compiler:2.4.0`, using the identical single-module fragment compilation scheme Phase 70
proved Gradle uses for a `jvm()` target, and found the opposite: the Kotlin compiler's own
`IrActualizer` (specifically `FunctionDefaultParametersActualizer`, a real, dedicated pass in
`org.jetbrains.kotlin.backend.common.actualizer`) already copies the `expect`-side default value onto the
`actual` parameter's `IrValueParameter.defaultValue` BEFORE Kettle's `IrGenerationExtension.generate()` hook
ever runs.** `hasDefault` already reads `true` today, with zero Kettle code change, for both a top-level
`actual fun` and an `actual class`'s member `actual fun`. The compiled bytecode confirms this is not just an
IR-level artifact: the real `.class` output carries the ordinary `<name>$default(...)` synthetic bridge
method, the exact ABI shape DEFARG-01..04/DEFAULTBRIDGE-01 already know how to consume.

This means KMP-04, as a PRODUCTION-CODE-CHANGE item, is very likely already closed by upstream compiler
behavior — Phase 71's real job for KMP-04 is to write the regression test that proves this (using the
project's own existing, lighter-weight kctfork `-Xcommon-sources`/`-Xmulti-platform` harness, not a new
Gradle fixture), and to widen the measurement past the two shapes this research checked (top-level function,
class member function) before closing the requirement. This is the same "validate before you build"
correction Phase 70 itself delivered for KMP-01 — this research extends that discipline one phase further.
PITFALLS.md's own prediction was explicitly hedged ("will almost certainly evaluate to `false`" — reasoned
from source inspection, never measured against a real fixture); this research supplies the missing
measurement and it disagrees.

KMP-05 (typealias alias-name preservation) is a real, still-open gap with a precisely located call site:
`MetadataTypeMapper.kt`'s `KmType.toKotlin()` (`kettle-metadata-frontend`), which has its own KDoc already
documenting that it deliberately ignores `KmType.abbreviatedType` to match `IrModuleExtractor`'s
expand-at-use-site behavior. That expand-at-use-site behavior is correct and must stay unchanged for
ordinary (same-language) typealiases — flipping it generally would move bytes on the existing
typealias-mapping fixtures, violating SC4. The research below gives a scoping rule (key on whether the
*expanded* classifier resolves as `ResolvedClassifier.JavaOrMetadataless` — i.e., a platform/Java class with
no `@Metadata`, not a Kotlin-authored one) that should satisfy both SC3 (alias name preserved for a generic
platform-class alias) and SC4 (zero movement for the ordinary case) simultaneously, because kotlinc's own
compiled metadata carries **no signal distinguishing an `actual typealias` from an ordinary one** — by the
time `kettle-metadata-frontend` reads it, both look like an identical `KmType`/`abbreviatedType` shape. The
"actual-ness" is therefore not an available signal for the fix at all (consistent with this whole milestone's
premise that expect/actual resolves away before either front-end observes it); what IS available, and
appears to be exactly what the roadmap's chosen example turns on, is whether the expansion target is
Kotlin-authored or not.

A separate, concrete finding: the roadmap's own motivating example (`kotlinx-atomicfu`'s `actual typealias
AtomicRef<T> = java.util.concurrent.atomic.AtomicReference<T>`) **no longer matches the real, currently
published artifact.** The real `atomicfu-jvm:0.33.0` jar (the exact version Phase 70's own SC4 pre-flight
measured) ships `AtomicRef` as a genuine standalone class with its own fields/methods, not a typealias to
`java.util.concurrent.atomic.AtomicReference` at all. **KMP-05's fixture must be a hand-written, synthetic
`actual typealias`-to-platform-class fixture — it cannot be proven end-to-end against the real,
currently-published `kotlinx-atomicfu` dependency already in this project's toolchain.** This does not change
KMP-05's own scope (the roadmap text says "a real fixture," not "a real published library" — that bar is
KMP-06/Phase 72's, not this phase's), but the plan should not assume it can reuse Phase 70's `atomicfu-jvm`
dependency as this fixture's proof point.

**Primary recommendation:** Treat KMP-04 as "prove it already works, widen the measurement, add the
regression test" rather than "write a fix" — only escalate to a production-code change if the plan's own
Wave 0 measurement finds a shape where `hasDefault` really does read `false` (e.g. a shape this research did
not check: secondary constructors, suspend functions, value-class-mangled hosts, or multi-parameter/
non-trailing defaults). For KMP-05, implement `abbreviatedType`-preference in `MetadataTypeMapper.classifierRef`
scoped to `JavaOrMetadataless` expansion targets, backed by a synthetic fixture (not real `atomicfu`).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| KMP-04 | An `actual fun`'s default parameter value — declared only on the `expect` side, never repeated on `actual` per Kotlin's own language rule — is correctly reflected in the derived Scala facade. Fixes `IrModuleExtractor.kt:622`'s `hasDefault = this.defaultValue != null`, which the roadmap predicted reads `false` for such a parameter today, silently narrowing the derived API's callable surface. | Directly measured, with the real pinned `kotlin-compiler:2.4.0` and the real single-module `-Xfragments`/`-Xfragment-refines` **and** the lighter `-Xcommon-sources` scheme, that `hasDefault` already reads `true` for both a top-level `actual fun` and an `actual class`'s member `actual fun` — see "Headline Finding" below. Confirmed down to the compiled bytecode (`greet$default` synthetic bridge present). Recommend: Wave 0 task re-measures this via the existing kctfork harness, widens coverage to untested shapes, and only writes a production fix if a real gap is found. |
| KMP-05 | An `actual typealias` to a generic platform class (e.g. kotlinx-atomicfu's `actual typealias AtomicRef<T> = java.util.concurrent.atomic.AtomicReference<T>`) preserves the alias's own common-source-set name in the derived Scala facade, not the underlying platform class's name. New `abbreviatedType`-handling logic in `kettle-metadata-frontend`. | Exact call site located: `MetadataTypeMapper.kt`'s `KmType.toKotlin()`/`classifierRef` (lines ~180-263). `KmType.abbreviatedType` API shape confirmed against the real pinned `kotlin-metadata-jvm:2.4.0` sources. Scoping rule recommended (key on `ResolvedClassifier.JavaOrMetadataless`) so SC3 (alias preserved) and SC4 (zero movement on ordinary typealias fixtures) can both hold, since actual-ness itself is not observable at this layer. Real `kotlinx-atomicfu:0.33.0` does NOT exhibit this shape today — fixture must be synthetic. |
</phase_requirements>

## Headline Finding — KMP-04's premise, directly measured and found false for the two shapes checked

### Method

Used the real pinned `org.jetbrains.kotlin:kotlin-compiler:2.4.0` jar (resolved from this project's own
Gradle cache) to invoke `K2JVMCompiler` directly, with a hand-written `IrGenerationExtension` probe plugin
(packaged as a `META-INF/services`-registered `CompilerPluginRegistrar`, the same SPI Kettle's own
`KettlePluginRegistrar` uses) that dumps every function's parameters' `hasDefault`/`defaultValue` at the
exact point Kettle's own `IrGenerationExtension.generate()` hook would see them.

Two real multiplatform compilation schemes were both tried, since the project has used both historically:

1. The scheme Phase 70 measured real Gradle actually uses for a `jvm()` target (`-Xmulti-platform
   -Xfragments=jvmMain,commonMain -Xfragment-refines=jvmMain:commonMain
   -Xfragment-sources=jvmMain:<path>,commonMain:<path>`).
2. The older, lighter `-Xmulti-platform -Xcommon-sources=<commonPaths>` scheme this project's OWN existing
   test harness (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`'s
   `compileFiles`) already uses for the real Arrow expect/actual fixture.

Fixture:
```kotlin
// commonMain
expect fun greet(name: String = "world"): String
expect class Greeter() {
    fun hello(name: String = "common-default"): String
}

// jvmMain — the actual is REQUIRED to omit the default by Kotlin's own language rule
actual fun greet(name: String): String = "hello, $name"
actual class Greeter actual constructor() {
    actual fun hello(name: String): String = "hi, $name"
}
```

### Result (identical under both compilation schemes)

```
FUN greet isExpect=false origin=DEFINED
  PARAM name kind=Regular hasDefault=true defaultDump="world"
CLASS Greeter isExpect=false origin=DEFINED
  FUN hello isExpect=false origin=DEFINED
    PARAM <this> kind=DispatchReceiver hasDefault=false defaultDump=null
    PARAM name kind=Regular hasDefault=true defaultDump="common-default"
```

`hasDefault` reads `true` for BOTH the top-level `actual fun`'s parameter and the `actual class` member
function's parameter, in the exact place `IrModuleExtractor.kt:622` reads it — with no Kettle code involved
at all (the probe plugin only reads IR; it is not Kettle's plugin). The compiled bytecode confirms the
ABI consequence:

```
$ javap -p out/jvm/com/example/ApiJvmKt.class
public final class com.example.ApiJvmKt {
  public static final java.lang.String greet(java.lang.String);
  public static java.lang.String greet$default(java.lang.String, int, java.lang.Object);
}
```

The real, compiled `.class` carries the ordinary `greet$default(String, int, Object)` synthetic bridge
method — the identical shape an ordinary (non-multiplatform) Kotlin function with a default parameter
compiles to, and the exact ABI DEFARG-01..04/DEFAULTBRIDGE-01 already consume.

### Why this happens — the real compiler mechanism

Read directly from `kotlin-compiler:2.4.0`'s own sources (not training-data recall):
`org.jetbrains.kotlin.backend.common.actualizer.FunctionDefaultParametersActualizer` (file
`FunctionDefaultParametersActualizer.kt`) is a dedicated, real pass:

```kotlin
internal class FunctionDefaultParametersActualizer(
    symbolRemapper: ActualizerSymbolRemapper,
    private val expectActualMap: IrExpectActualMap
) {
    fun actualize() {
        for ((expect, actual) in expectActualMap.symbolMap) {
            if (expect is IrFunctionSymbol) {
                actualize(expect.owner, (actual as IrFunctionSymbol).owner)
            }
        }
    }

    private fun actualize(expectFunction: IrFunction, actualFunction: IrFunction) {
        expectFunction.parameters.zip(actualFunction.parameters).forEach { (expectParameter, actualParameter) ->
            val expectDefaultValue = expectParameter.defaultValue
            if (actualParameter.defaultValue == null && expectDefaultValue != null) {
                actualParameter.defaultValue = expectDefaultValue.deepCopyWithSymbols(actualFunction).transform(visitor, null)
            }
        }
    }
}
```

This runs as step 2 of `IrActualizer.actualizeCallablesAndMergeModules()` (`IrActualizer.kt`), which in turn
runs inside `Fir2IrConversionResult.runActualizationPipeline()`
(`org.jetbrains.kotlin.fir.pipeline.convertToIr.kt`) — and crucially, `pluginContext.applyIrGenerationExtensions
(mainIrFragment, irGeneratorExtensions)` (the call that invokes every registered `IrGenerationExtension`,
including Kettle's own) happens strictly AFTER this actualization step, on the already-merged, already
-default-backfilled `mainIrFragment`. `createIrActualizer()` returns non-null whenever
`dependentIrFragments.isNotEmpty()` — true for exactly the multi-fragment JVM-target compile Gradle's KMP
plugin produces (and that this research's own CLI probe reproduces via both `-Xfragments` and
`-Xcommon-sources`). So by the time Kettle's hook ever sees the module, the compiler has already done the
work the roadmap's SC2 describes ("threads through the actual-to-expect IR correspondence") — Kettle's
`hasDefault = this.defaultValue != null` reads the ALREADY-backfilled value, correctly, with no additional
code.

### What this does NOT prove / residual risk for the plan

- Only two shapes were measured: a top-level `actual fun`, and an `actual class`'s ordinary member `actual
  fun`. NOT measured: secondary constructors, suspend functions, value-class-mangled hosts, non-trailing/
  multi-parameter defaults, or a default expression referencing another `expect` declaration (the
  visitor's own `visitGetValue` remapping exists specifically to handle receiver/symbol remapping in such
  expressions, so it is plausible this also works, but it was not independently measured here).
- "`actual val`'s default parameter value," named in ROADMAP SC1's text alongside `actual fun`, has no clear
  referent — Kotlin properties do not take parameters, and `FunctionDefaultParametersActualizer` only
  matches `IrFunctionSymbol`. The plan should either narrow this to "actual fun" only or identify what
  concrete `actual val` shape the roadmap intends (e.g. a property with a parameterized setter does not
  exist in Kotlin; this may be loose phrasing inherited from KMP-04's own requirement text, which uses the
  same "fun's or val's" phrasing). Flagged as an open question, not resolved here.
- This was measured via direct `K2JVMCompiler` CLI invocation, matching Phase 70's own "real flags, real
  compiler, not reasoned from docs" bar, but not through a full real `./gradlew` build the way Phase 70's
  SC1 was. Given Phase 70 already proved the real Gradle build produces the identical `-Xfragment-*` flags
  this research's probe used, re-deriving the same conclusion through a third full-Gradle pass is very
  likely redundant — but if the plan wants Phase-70-level rigor for the regression test itself (not just
  this research), it can route it through `KettleCompilation.compileFiles`'s existing `-Xcommon-sources`
  path (already real, already proven for Arrow) rather than standing up a new Gradle fixture.
- No full mapper → tasty-emitter → scalac → JVM-execution round trip was run — only IR-level extraction and
  raw bytecode shape were checked. SC1's full text ("derives a Scala facade where that parameter is still
  optional... proven by a real fixture, real scalac compile, and real JVM execution") still needs that full
  round trip; this research only establishes that the extraction-level premise the roadmap assumed is
  broken does not hold, which is the necessary precondition for that round trip to even be worth running.

### Reproducing this measurement

The exact classpath and probe-plugin construction is NOT checked into the repo (this was a throwaway
spike using a scratch directory); the shape to reproduce it:

```bash
# Resolve the real pinned kotlin-compiler + stdlib + kotlin-reflect + kotlinx-coroutines-core
# (needed transitively) from this project's own Gradle cache — kotlin-compiler-embeddable and any
# OTHER kotlin-reflect version must be excluded from this classpath, or you get
# `IncompatibleClassChangeError: class kotlin.collections.ArrayDeque overrides final method
# kotlin.collections.AbstractMutableList.size()I` from stdlib version clash.
java -cp "$MINIMAL_CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -d out -cp "$MINIMAL_CP" -Xplugin=probe.jar -Xmulti-platform \
  -Xfragments=jvmMain,commonMain \
  -Xfragment-sources=jvmMain:path/to/ApiJvm.kt,commonMain:path/to/Api.kt \
  -Xfragment-refines=jvmMain:commonMain \
  path/to/ApiJvm.kt path/to/Api.kt
```

Far simpler for the actual Phase 71 regression test: use the existing
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`'s `compileFiles`
(already supports `-Xmulti-platform`/`-Xcommon-sources`, already proven against real Arrow expect/actual
source) with `onIrModule` wired to assert `hasDefault` directly off the extracted `KModule`, or simpler
still, off the real compiled `.class` (`greet$default` presence) the way `ConstructorDefaultGroundTruthTest`
already asserts ABI shapes for the ordinary (non-multiplatform) DEFARG-03 case.

## KMP-04 — Existing Downstream Mechanism (reused unchanged, per SC2)

`hasDefault = this.defaultValue != null` is read at
`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:622`, inside
`IrValueParameter.toKotlin()`. Nothing downstream filters on `isExpect`/`isActual` anywhere in the
production codebase — confirmed by `grep -rn "isExpect\|isActual" kettle-compiler-plugin/src/main
kettle-mapper/src/main kettle-metadata-frontend/src/main` returning zero hits. So once `hasDefault` is
`true` (already the case per the headline finding), the EXISTING, already-shipped, already-real-library
-proven machinery fires with no further changes needed:

- **DEFARG-01..04** (v0.2, Phase 14) — `kettle-mapper/KotlinToScala3Mapper.kt` synthesizes the reduced-arity
  overload(s); `kettle-tasty-emitter/DefaultForwarderRuntimeBacking.kt` emits the real forwarding bytecode
  (`INVOKESTATIC ...$default` for ordinary functions, `INVOKESPECIAL` marker+mask chaining for
  constructors).
- **DEFAULTBRIDGE-01** (v0.6, Phase 39) — a DIFFERENT front-end's mechanism (`kettle-metadata-frontend`
  consumer path, recognizing an already-compiled library's `$default`/`OverloadMarker` convention). Not
  directly in KMP-04's own call path (KMP-04's gap is in the compiler-plugin/producer path), but the
  roadmap names it alongside DEFARG-01..04 as "the existing default-argument-bridge mechanism" — both are
  mature, real-library-proven (`kotlinx-datetime-jvm`'s `atStartOfDayIn`/`toInstant`), unrelated to this
  phase's own change surface.

No production file among these needs modification for KMP-04, per the headline finding — they are cited
here only so the plan's regression test can assert the right downstream shape (reduced-arity overload +
real `$default` forwarding) fires automatically, not merely that `hasDefault` itself reads `true`.

## KMP-05 — Call Site, API Shape, and Scoping Recommendation

### Exact call site

`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt`, lines ~180-263:

```kotlin
/**
 * `type.abbreviatedType` is deliberately never read here for ordinary mapping: `type.classifier` is
 * already fully expanded by the Kotlin compiler at every use site — reading `.classifier` directly and
 * ignoring `.abbreviatedType` reproduces `IrModuleExtractor`'s own expand-at-use-site behavior exactly.
 * The one place `abbreviatedType` would ever matter (recovering the alias name itself, not its
 * expansion) is out of this function's scope.
 */
context(location: KSourceLocation, scope: TypeParameterScope)
fun KmType.toKotlin(): KTypeRef = when (val classifier = classifier) {
    is KmClassifier.TypeParameter -> { ... }
    is KmClassifier.Class -> { classifierRef(classifier.name, this) }
    is KmClassifier.TypeAlias -> { /* "can only legitimately appear inside abbreviatedType" */ ... }
}
```

This KDoc is the exact pre-existing acknowledgment of the scope boundary KMP-05 needs to cross. The
author already knew `abbreviatedType` existed and deliberately scoped it out — this is the single call
site to extend, not new ground to discover.

### `KmType.abbreviatedType` — confirmed API shape (`kotlin-metadata-jvm:2.4.0` real sources)

```kotlin
// kotlin/metadata/Nodes.kt
public class KmType internal constructor(internal var flags: Int) {
    public lateinit var classifier: KmClassifier
    public val arguments: MutableList<KmTypeProjection> = ArrayList(0)

    /**
     * Abbreviation of this type. Note that all types are expanded for metadata produced by the Kotlin
     * compiler. For example:
     *     typealias A<T> = MutableList<T>
     *     fun foo(a: A<Any>) {}
     * The type of foo's parameter in the metadata is actually `MutableList<Any>`, and its abbreviation
     * is `A<Any>`.
     */
    public var abbreviatedType: KmType? = null
}

sealed class KmClassifier {
    data class Class(val name: ClassName) : KmClassifier()
    data class TypeParameter(val id: Int) : KmClassifier()
    /** Represents a type alias used as a classifier. ... may only appear in [KmType.abbreviatedType]. */
    data class TypeAlias(val name: ClassName) : KmClassifier()
}
```

Confirmed: `abbreviatedType` is a general field on EVERY `KmType`, populated for ANY typealias usage (not
an actual-typealias-specific field) — `typealias A<T> = MutableList<T>` in the official KDoc example is an
entirely ordinary, non-multiplatform typealias. `abbreviatedType`'s own `.arguments` correctly carries the
alias's own type arguments (`A<Any>`, not `MutableList<Any>`'s own argument list, though for a simple
generic alias they are structurally parallel).

### The scoping problem — "actual-ness" is not observable here, and SC4 forbids a blanket change

Reading `abbreviatedType`'s name UNCONDITIONALLY whenever present would change behavior for every
ordinary (non-multiplatform) Kotlin-to-Kotlin typealias usage too — the official KDoc's own `typealias A<T>
= MutableList<T>` example shows this is not `actual`-specific at the metadata level. **The compiled JVM
metadata carries zero signal distinguishing "this alias usage came from an `actual typealias`" from "this
alias usage came from an ordinary same-module typealias"** — both produce an identical `KmType`/
`abbreviatedType` shape, consistent with this whole milestone's premise (confirmed independently by Phase
70) that expect/actual resolves away before either Kettle front-end observes it. A blanket "always prefer
`abbreviatedType`" change would very likely move bytes on existing typealias-mapping output, directly
violating SC4's "zero golden-byte movement on the existing, ordinary... typealias regression fixtures" bar.

**Recommended scoping rule:** only substitute the alias's name (and the alias's own `abbreviatedType.
arguments`, mapped recursively) when the EXPANDED classifier (`type.classifier`, the ordinary `Class`
case) resolves, via the existing `ClasspathIndex.resolve`, to `ResolvedClassifier.JavaOrMetadataless` — a
classifier with no `@Metadata` annotation at all (i.e., genuinely Java/platform-authored, not
Kotlin-authored). This distinction already exists in the same file (`classifierRef`, lines 232-246,
used today to decide `isInterface`/`isValueClass`) and needs no new resolution machinery:

```kotlin
sealed interface ResolvedClassifier {
    data class KotlinAuthored(val internalName: String, val kmClass: KmClass, val classFile: ...) : ResolvedClassifier
    data class JavaOrMetadataless(val internalName: String, val classFile: ...) : ResolvedClassifier
}
```

This rule:
- Fires for exactly the roadmap's own motivating shape: `actual typealias AtomicRef<T> =
  java.util.concurrent.atomic.AtomicReference<T>` — `AtomicReference` has no `@Metadata` (a plain JDK
  class), so `JavaOrMetadataless`, so the alias name wins.
- Does NOT fire for an ordinary Kotlin-to-Kotlin typealias (`typealias UserId = String` expands to
  `kotlin.String`, itself mapped via `BUILTINS`/resolved as Kotlin-authored where applicable, or a
  same-module class, always `KotlinAuthored` if it has its own compiled `@Metadata`) — so SC4's bar holds
  by construction, not by a special-cased flag.
- Is NOT scoped to "came from an `actual typealias`" (impossible to detect) but to "expands to a
  non-Kotlin-authored platform class" — a strictly broader, but practically-coincident, condition. The
  plan should document this honestly: the fix is general (any aliased-to-a-platform-class usage benefits),
  not expect/actual-specific; the roadmap's framing is about the MOTIVATING case, not the fix's own
  boundary.

### The roadmap's own fixture example is stale — real `atomicfu-jvm:0.33.0` no longer matches it

Verified by unzipping the real `atomicfu-jvm-0.33.0.jar` (the exact coordinate Phase 70's own SC4
pre-flight measured, `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-GATE-EVIDENCE.md`):

```
$ javap -p kotlinx/atomicfu/AtomicRef.class
public final class kotlinx.atomicfu.AtomicRef<T> {
  private final kotlinx.atomicfu.TraceBase trace;
  private volatile T value;
  public kotlinx.atomicfu.AtomicRef(T, kotlinx.atomicfu.TraceBase);
  public final T getValue();
  public final void setValue(T);
  ...
}
```

`AtomicRef` in the real, currently-published artifact is a genuine standalone class with its own fields
and methods (a real `@Metadata`-bearing, `KotlinAuthored` classifier) — NOT a typealias to
`java.util.concurrent.atomic.AtomicReference` at all. This is almost certainly because atomicfu's own JVM
implementation changed to a real wrapper class at some point after the version this milestone's research
session had in mind (plausible but unverified — not independently dated here; flagged as a training-data
-adjacent claim, not re-verified against atomicfu's own changelog). **Actionable consequence: KMP-05's
fixture must be a hand-written, synthetic `actual typealias`-to-a-generic-platform-class (the roadmap's own
`AtomicRef`/`AtomicReference` example works fine as a SYNTHETIC fixture; it just cannot be sourced from the
real, currently-pinned `atomicfu-jvm` dependency).** No other currently-vetted real KMP library in this
project's toolchain (`kotlinx-serialization-core-jvm`, `ktor-client-core-jvm`, `kotlinx-datetime-jvm`,
`kotlinx-coroutines-core-jvm`) was checked for an equivalent real shape — not ruled out, just not found by
this research; a quick scan for one is cheap but was not prioritized given the roadmap's own SC3 text
already only requires "a real fixture," not a real published library.

### Existing test coverage for this exact area — none, in this exact module

`kettle-metadata-frontend/src/test` has no test exercising `MetadataModuleExtractor.publicTypeAliases` or
`MetadataTypeMapperImpl`'s typealias handling at all (`grep -n "typealias\|TypeAlias"` against
`MetadataTypeMappingTest.kt` and `MetadataModuleExtractionTest.kt` returns zero hits). The project's real
generic-typealias precedent (Arrow's `EitherNel`/`IorNel`) is exercised through the PRODUCER path
(`kettle-compiler-plugin`'s `ArrowIorAcceptanceTest.kt`, direct source compile), not the CONSUMER path
(`kettle-metadata-frontend`, reading an already-published jar's metadata) KMP-05's own fix lands in. So
SC4's "zero golden-byte movement on the existing... typealias regression fixtures" bar, for THIS specific
module, has nothing pre-existing to regress — the plan should read SC4 as applying to the
PRODUCER-path fixtures (`kettle-compiler-plugin/TypeAliasExtractionTest.kt`/`TypeAliasAcceptanceTest.kt`,
`kettle-mapper/TypeAliasMappingTest.kt`, `kettle-tasty-emitter/TypeAliasGroundTruthTest.kt`/
`TypeAliasShapeAcceptanceTest.kt`, and the pickler's own `Scala3TreePicklerTest.kt` golden bytes), all of
which are automatically unaffected by a `kettle-metadata-frontend`-only change in the first place.

### Secondary consideration — representability of the expanded platform class, not a blocker

Once the alias name is preserved, the EXPANDED type (`java.util.concurrent.atomic.AtomicReference`) still
needs to be representable in the emitted TASTY as the alias's own underlying/erasure target (or however the
mapper chooses to back it). `Scala3TypeMapping.kt`'s `BUILTINS` map only remaps `kotlin.*`-sourced names
that have a different real JVM name (e.g. `kotlin.String` → `java.lang.String`) — a raw `java.*` FQN like
`java.util.concurrent.atomic.AtomicReference` needs no such remapping; it is already a real, resolvable
class on both the Kotlin and Scala compile classpaths. `ClasspathIndex` likely will not resolve it (JDK
platform classes are not walked as a dependency-jar root), but `classifierRef`'s own existing fallback
(`diagnostics.skip(..., "unresolved classifier on the classpath")` + a name-only `KTypeRef`, never a crash)
already handles this gracefully — unresolved-but-correctly-named is sufficient, since scalac resolves the
reference against its own classpath at Scala-compile time, not against Kettle's index. Not expected to be a
blocker; worth a quick confirming check in the plan's own fixture, not new engineering.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Gradle `test` task), Kotlin 2.4.0 test sources |
| Config file | Per-module `build.gradle.kts` (no central JUnit config file) |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.<NewTestClass>' --console=plain` (KMP-04) / `./gradlew :kettle-metadata-frontend:test --tests 'dev.kettle.metadata.<NewTestClass>' --console=plain` (KMP-05) |
| Full suite command | `./scripts/blanket-gate.sh` (both Scala legs, hand-run only — see the script's own header) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|--------------|
| KMP-04 | `actual fun`/class-member `actual fun` with expect-only default: `hasDefault` reads `true` at extraction; derived Scala facade is callable with argument omitted; zero regression to ordinary DEFARG-01..04 output | unit (extraction) + acceptance (real scalac compile + JVM execution) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.<NewExpectActualDefaultTest>'` ; full round-trip via a new `kctfork`-based acceptance test mirroring `ConstructorDefaultGroundTruthTest`'s/`DefaultArgumentAcceptanceTest`'s own pattern | ❌ Wave 0 — new test class; existing pattern files to mirror: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentGroundTruthTest.kt`, `DefaultArgumentAcceptanceTest.kt` |
| KMP-05 | `actual typealias` to a generic platform class: Scala facade type is named after the alias, not the expanded platform class; zero regression to ordinary typealias mapping | unit (metadata extraction/type-mapping) + acceptance (real scalac compile + JVM execution) | `./gradlew :kettle-metadata-frontend:test --tests 'dev.kettle.metadata.<NewAbbreviatedTypeTest>'` ; acceptance leg via a synthetic fixture jar consumed through the real `kettle-consumer` pipeline | ❌ Wave 0 — new test class; no existing `kettle-metadata-frontend` typealias test to mirror structurally, but `MetadataTypeMappingTest.kt`/`MetadataModuleExtractionTest.kt` are the right home files |

### Sampling Rate

- **Per task commit:** the relevant module's targeted `--tests` run (above).
- **Per wave merge:** both modules' full `test` task (`:kettle-compiler-plugin:test`,
  `:kettle-metadata-frontend:test`) plus the pickler golden-byte test (`:kettle-tasty-emitter:test
  --tests '*Scala3TreePickler*'`) to directly verify SC4's "zero golden-byte movement" claim.
- **Phase gate:** full `./scripts/blanket-gate.sh` (both Scala legs) before `/gsd:verify-work`, per this
  project's own standing discipline (see `70-GATE-EVIDENCE.md`'s own gate section for the exact invocation
  and triage pattern to follow if pre-existing, out-of-scope failures resurface — three were logged to
  `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/deferred-items.md` and should be re-checked,
  not re-litigated, if they reappear).

### Wave 0 Gaps

- [ ] A new KMP-04 regression test class under `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/`
      — re-measures the headline finding above (both top-level and class-member `actual fun` shapes) via
      the existing `KettleCompilation.compile`/`compileFiles` kctfork harness
      (`-Xmulti-platform`/`-Xcommon-sources`), widened to cover secondary constructors, suspend functions,
      value-class hosts, and non-trailing/multi-parameter defaults not checked by this research.
- [ ] A new KMP-05 regression test class under `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/`
      — exercises `MetadataTypeMapper.classifierRef`'s new `abbreviatedType`-preference logic against a
      synthetic fixture (hand-written `.class`/`@Metadata` or a tiny real `kotlinc`-compiled module), not
      the real `atomicfu-jvm` dependency (confirmed stale for this shape — see above).
- [ ] No new test framework/fixture infrastructure needed — both `KettleCompilation` (producer path) and
      `kettle-metadata-frontend`'s existing `MetadataReader`/`ClasspathIndex` test scaffolding (consumer
      path) already support what both new tests need.

## Open Questions

1. **Does "`actual val`'s default parameter value" (ROADMAP SC1 text) refer to a real, distinct Kotlin
   shape, or is it loose phrasing inherited from KMP-04's own requirement text?**
   - What we know: `FunctionDefaultParametersActualizer` only actualizes `IrFunctionSymbol`s; Kotlin
     properties do not take parameters the way functions do.
   - What's unclear: whether the roadmap intends a property-backed-by-a-defaulted-constructor-parameter
     shape (already covered by DEFARG-03/the headline finding's class-member case, since a constructor is
     reached the same way) or something else entirely.
   - Recommendation: the plan should scope SC1 to `actual fun` (including class-member and constructor
     shapes) unless a concrete `actual val` shape is identified; do not invent new engineering for an
     undefined case.

2. **Should KMP-05's `abbreviatedType`-preference logic be scoped to `JavaOrMetadataless` targets only, or
   should the plan consider a narrower/different signal?**
   - What we know: `JavaOrMetadataless` precisely separates the roadmap's own motivating case (alias to a
     JDK class) from the case SC4 forbids regressing (alias to another Kotlin type), using machinery
     already in the file.
   - What's unclear: whether a real KMP library exists today that aliases to a Kotlin-authored (not
     Java-authored) platform-ish type in a way this scoping would miss — not found in this research's
     scope, but not exhaustively ruled out either.
   - Recommendation: implement the `JavaOrMetadataless` scoping rule as the default; if the plan's own
     fixture work turns up a counter-example, revisit before closing.

3. **Is there any real, currently-published KMP library (beyond the stale `atomicfu` example) that still
   exhibits a real `actual typealias`-to-generic-platform-class shape, usable as a stronger-than-synthetic
   fixture?**
   - What we know: `atomicfu-jvm:0.33.0` does not; no other library was checked.
   - What's unclear: whether one exists among libraries already in this project's toolchain or dependency
     graph.
   - Recommendation: not worth a dedicated search given SC3's own text only requires "a real fixture" (not
     a real library) — treat a synthetic fixture as sufficient and move on; KMP-06/Phase 72 is where real
     -library breadth belongs.

## Sources

### Primary (HIGH confidence — direct measurement or direct source reads, this session)

- Real `K2JVMCompiler` invocation against the pinned `kotlin-compiler:2.4.0` jar (resolved from this
  project's own Gradle cache, classpath confirmed via `./gradlew --no-configuration-cache
  :kettle-compiler-plugin:printTestCp`), with a hand-written `IrGenerationExtension` probe plugin, under
  both `-Xfragments`/`-Xfragment-refines` and `-Xcommon-sources` multiplatform schemes — see "Headline
  Finding" above for the full fixture and output.
- `javap -p` disassembly of the resulting real `.class` output, confirming the `greet$default` synthetic
  bridge method.
- Kotlin compiler sources, read directly from the real pinned `kotlin-compiler-2.4.0-sources.jar`:
  `org/jetbrains/kotlin/backend/common/actualizer/FunctionDefaultParametersActualizer.kt`,
  `IrActualizer.kt`, `org/jetbrains/kotlin/fir/pipeline/convertToIr.kt`.
- `kotlin-metadata-jvm:2.4.0`'s real sources jar: `kotlin/metadata/Nodes.kt` (`KmType.abbreviatedType`,
  `KmClassifier.TypeAlias` KDoc and shape), `kotlin/metadata/internal/Readers.kt`/`Writers.kt`.
- Kettle's own source, read directly: `IrModuleExtractor.kt:622` and surrounding
  `IrValueParameter.toKotlin()`; `MetadataTypeMapper.kt`'s `KmType.toKotlin()`/`classifierRef`/
  `TypeParameterScope`; `ClasspathIndex.kt`'s `ResolvedClassifier` sealed interface;
  `MetadataModuleExtractor.kt`'s `publicTypeAliases`; `Scala3TypeMapping.kt`'s `BUILTINS` map;
  `KettleCompilation.kt`'s `compile`/`compileFiles` (confirming `-Xmulti-platform`/`-Xcommon-sources`
  support already exists and is already proven against real Arrow expect/actual source).
- Real `atomicfu-jvm-0.33.0.jar` (resolved from this project's own Gradle cache, the exact coordinate Phase
  70's SC4 measured), unzipped and disassembled directly, confirming `AtomicRef` is a real standalone class
  today, not a typealias to `java.util.concurrent.atomic.AtomicReference`.
- `grep -rn "isExpect\|isActual" kettle-compiler-plugin/src/main kettle-mapper/src/main
  kettle-metadata-frontend/src/main` (zero hits) and `grep -n "typealias\|TypeAlias"` against
  `kettle-metadata-frontend`'s test sources (zero hits) — both run directly this session.
- `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-GATE-EVIDENCE.md`/`70-VERDICT.md` — the
  confirmed-correct extraction baseline this phase's fixes land against, and the exact `atomicfu-jvm`
  coordinate cross-checked against.
- `.planning/milestones/v0.2-phases/14-default-argument-values-full/14-DEFARG-VERDICT.md` — DEFARG-01..04's
  own locked mechanism (ABI shapes, mapper/runtime-backing design decisions), cited to confirm what fires
  downstream of `hasDefault` unchanged.

### Secondary (MEDIUM confidence)

- `.planning/research/SUMMARY.md`/`PITFALLS.md` — the original, now partially-superseded prediction for
  KMP-04 (explicitly hedged as "almost certainly," never measured); still correct and unaffected on KMP-05's
  own existence and call-site description.

### Tertiary (LOW confidence — needs validation)

- The claim that `atomicfu`'s JVM implementation "changed to a real wrapper class at some point after an
  older version" is a plausible but unverified inference from this session's own direct jar inspection —
  atomicfu's own changelog/release history was not independently checked to confirm WHEN or WHY this
  changed.

## Metadata

**Confidence breakdown:**
- KMP-04's core premise (does `hasDefault` already read `true`): HIGH — directly measured against the real
  pinned compiler, two compilation schemes, two declaration shapes, cross-confirmed via real bytecode.
- KMP-04's full scope (every shape the roadmap might intend, including the undefined "actual val" case):
  MEDIUM — two shapes measured, several plausible-but-unchecked shapes remain (see Open Questions).
- KMP-05's call site and API shape: HIGH — read directly from real pinned sources, call site has its own
  pre-existing KDoc confirming the scope boundary.
- KMP-05's scoping rule: MEDIUM — well-justified and reuses existing machinery, but not independently
  measured against a built fixture in this research session (recommended as Wave 0 work).
- KMP-05's fixture strategy (synthetic, not real `atomicfu`): HIGH — directly measured against the real,
  currently-pinned `atomicfu-jvm:0.33.0` jar.

**Research date:** 2026-10-07
**Valid until:** Pinned to `kotlin-compiler:2.4.0`/`kotlin-metadata-jvm:2.4.0`/`atomicfu-jvm:0.33.0` — revisit
if any of these versions move. Otherwise stable (compiler internals, not a fast-moving external API).
