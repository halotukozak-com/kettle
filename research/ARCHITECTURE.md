# Architecture Research: JVM-`actual`-only `expect`/`actual` Integration

**Domain:** Integration-point mapping for Kotlin Multiplatform `expect`/`actual` (JVM-`actual`-only scope)
against Kettle's existing two-front-end, shared-core architecture
**Researched:** 2026-10-05
**Confidence:** HIGH for Q1/Q2 (both settled by a real, reproducible `kotlinc` 2.4.0 run against Kettle's own
pinned Kotlin version, inspected by both the real plugin IR-dump mechanism and `javap`/ASM on the real
compiled `.class` output); MEDIUM for Q3 (settled by the documented Gradle variant-attribute mechanism, not a
live multi-variant-publish rehearsal); LOW/flagged for the one adjacent sbt/Mill risk noted but explicitly
out of this question's scope.

## Method

This is not a training-data guess. Every claim below that can be settled empirically WAS settled empirically,
this session, against Kettle's own real pinned Kotlin version (`kettleKotlinVersion=2.4.0`, `gradle.properties:39`)
and Kettle's own real resolved plugin classpath (`kotlin-compiler:2.4.0` + `kotlin-reflect:1.6.10` +
`kotlinx-coroutines-core-jvm:1.8.0`, confirmed via `./gradlew :kettle-compiler-plugin:dependencies
--configuration testRuntimeClasspath`):

1. A real two-file Kotlin Multiplatform fixture was written (`demo` package): `src/common/Api.kt` declares
   `expect class Greeter(name: String) { val name: String; fun greet(): String; companion object { fun
   create(): Greeter } }`, `expect fun platformName(): String`, `expect val CONSTANT: Int`, `expect interface
   Formatter`, `expect annotation class MyAnno()`, `expect object Registry`, and (added for a second pass)
   `expect class AliasTarget`. `src/jvm/ApiJvm.kt` provides the matching `actual` for every one of those,
   plus `actual typealias AliasTarget = java.util.Date` for the typealias-actualization case.
2. A minimal `IrGenerationExtension`-based probe plugin (`ProbeExtension`/`ProbeRegistrar`, ~60 lines) was
   hand-compiled against the exact same `kotlin-compiler:2.4.0` API Kettle's own `IrModuleExtractor.kt`
   compiles against, and packaged with a real `META-INF/services/org.jetbrains.kotlin.compiler.plugin.
   CompilerPluginRegistrar` entry — the same discovery mechanism Kettle's real `KettlePluginRegistrar` uses.
   It walks `moduleFragment.files` → `declarations` and prints each `IrClass`/`IrSimpleFunction`/`IrProperty`
   node's name, `isExpect`, origin, modality, and (for functions) whether a body is present.
3. `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` was invoked directly (`java -cp <kotlin-compiler jar +
   matched deps> ... K2JVMCompiler -Xmulti-platform -Xfragments=common,jvm -Xfragment-sources=common:Api.kt
   -Xfragment-sources=jvm:ApiJvm.kt -Xfragment-refines=jvm:common -Xplugin=probe-plugin.jar Api.kt ApiJvm.kt`)
   — the `-Xfragments`/`-Xfragment-sources`/`-Xfragment-refines` CLI flags are the real, modern (K2 HMPP)
   mechanism the Kotlin Gradle plugin itself uses to compile one platform target's sources together with its
   shared/common sources in a SINGLE compiler module, confirmed independently by JetBrains's own September
   2026 blog post on Kotlin Multiplatform's compilation scheme (see Sources) describing exactly this
   single-invocation, common+platform-together shape for the JVM target (and explicitly contrasting it with
   every OTHER target, which compiles common code to a klib first). A naive `-Xmulti-platform` two-file
   invocation without the fragment flags was tried first and correctly rejected by the compiler ("expect and
   corresponding actual are declared in the same module") — confirming the fragment-based invocation, not
   the naive one, is the one that matches how a real multiplatform module actually compiles.
4. The emitted `.class` files were inspected directly with `javap -v` to read the real `@kotlin.Metadata`
   annotation's raw `k=`/`d1=`/`d2=` fields.

Every finding below cites which of these four real artifacts it rests on, with the exact command/output
reproduced where it matters.

## System Overview (current, pre-this-milestone)

```
┌──────────────────── GENERATION (2 live front-ends) ────────────────────┐
│  Path 1: kettle-compiler-plugin                                        │
│    KettlePluginRegistrar → KettleIrGenerationExtension.generate(...)   │
│      → IrModuleExtractor.extract(IrModuleFragment): KModule            │
│    Runs INSIDE a real kotlinc compilation, after Fir2Ir, BEFORE any    │
│    JVM lowering (IrModuleExtractor.kt:57-61's own documented premise)  │
│                                                                         │
│  Path 2: kettle-metadata-frontend                                      │
│    MetadataModuleExtractor.extract(Path) reads an ALREADY-COMPILED,    │
│    ALREADY-PUBLISHED jar: ASM (AsmClassFacts.kt) + kotlinx-metadata-   │
│    jvm (MetadataClassExtractor.kt/MetadataMemberExtractor.kt) → the    │
│    SAME KModule shape. No kotlinc anywhere in this path.               │
└────────────────────┬───────────────────────┬───────────────────────────┘
                      │ both produce KModule  │
                      ▼                       ▼
              kettle-mapper (KotlinToScala3Mapper.kt — UNCHANGED by this question's scope)
                      ▼
              kettle-tasty-emitter (Scala3TreePickler.kt — UNCHANGED by this question's scope)
                      ▼
              kettle-consumer (ConsumerMain, DerivedJarAssembler) — Path 2 only
                      │
              kettle-gradle-plugin: KettleDerivedJarTransform (dev.kettle.derived artifact transform)
              + KettleConsumerGradlePlugin (requests the transform on the whole compile/runtime classpath)
```

**Where `expect`/`actual` could, in principle, touch this picture:** only the TWO extraction front-ends
(`IrModuleExtractor.kt`, `kettle-metadata-frontend`'s extractors) and the ONE Gradle-side artifact-selection
step (`KettleDerivedJarTransform`/`KettleConsumerGradlePlugin`) sit upstream of `KModule`. `kettle-mapper`,
`kettle-tasty-emitter`, and `kettle-consumer`'s own assembler are all downstream of `KModule` and — per every
finding below — never see anything expect/actual-shaped reach them in the first place, so they are **out of
scope for this milestone by construction**, not by assumption.

## Finding 1 (Q1): The compiler-plugin path sees ONLY resolved `actual` IR — nothing to filter

**Verdict: `IrModuleExtractor.kt` needs ZERO new exclusion rule. Nothing expect-related ever reaches it.**

Real probe output (method step 3, full command reproduced), stderr, exit code 0, run twice (once without and
once with the `actual typealias` case added):

```
=== PROBE MODULE: <main> ===
--- FILE: .../src/jvm/ApiJvm.kt pkg=demo ---
CLASS Greeter kind=CLASS isExpect=false modality=FINAL visibility=public origin=DEFINED
  OTHER IrConstructorImpl origin=DEFINED
  PROP name isExpect=false getterBody=true origin=DEFINED
  FUN greet isExpect=false isFakeOverride=false modality=FINAL body=true origin=DEFINED
  CLASS Companion kind=OBJECT isExpect=false modality=FINAL visibility=public origin=DEFINED
    ... (equals/hashCode/toString FAKE_OVERRIDE, as for any ordinary class)
FUN platformName isExpect=false isFakeOverride=false modality=FINAL body=true origin=DEFINED
PROP CONSTANT isExpect=false getterBody=true origin=DEFINED
CLASS Formatter kind=INTERFACE isExpect=false modality=ABSTRACT visibility=public origin=DEFINED
CLASS MyAnno kind=ANNOTATION_CLASS isExpect=false modality=OPEN visibility=public origin=DEFINED
CLASS Registry kind=OBJECT isExpect=false modality=FINAL visibility=public origin=DEFINED
OTHER IrTypeAliasImpl origin=DEFINED           <- actual typealias AliasTarget = java.util.Date
--- FILE: .../src/common/Api.kt pkg=demo ---
(zero CLASS/FUN/PROP/OTHER lines — the file node exists, its declaration list is EMPTY)
```

Interpretation, each point independently load-bearing:

- **One `IrModuleFragment`, one module name (`<main>`), both files inside it** — for the JVM target, common
  and platform sources compile together in a single compiler invocation (confirmed independently by
  JetBrains's own September 2026 architecture blog post, see Sources: "during compilation of a platform
  source set, both the code inside it (`jvmMain`) and the code in all relevant shared source sets
  (`commonMain`) ... is compiled" as one unit for JVM, unlike every other target which klib-compiles common
  code first and links it in via a separate `IrActualizer` pass). This is WHY Kettle's extractor never needs
  cross-module linking logic: for JVM-`actual`-only, there is no second module to link.
- **The common file's `IrFile.declarations` is empty.** Every `expect` declaration in `Api.kt` — a class with
  a constructor/property/function/companion, a top-level function, a top-level property, an interface, an
  annotation class, an object, and a typealias target — produced **zero** corresponding IR declaration nodes.
  This is NOT the backend's `ExpectDeclarationsRemoveLowering` pass at work (that pass runs during JVM
  lowering, which `IrModuleExtractor.kt`'s own doc comment already correctly states fires AFTER Kettle's
  hook) — it is Fir2Ir, in the single-module HMPP/fragment scheme, never materializing IR for an `expect`
  declaration that has a same-module `actual` at all. `expect` stays a purely FIR/frontend-level contract for
  type-checking; by the time `IrGenerationExtension.generate` runs, only the real, already-linked `actual`
  implementation exists as IR.
- **Every `actual` declaration carries `isExpect=false`, `origin=DEFINED`** — structurally and
  representationally identical to an ordinary, non-multiplatform Kotlin declaration. There is no
  `isActual`-equivalent flag surfaced as "this came from an actual" and no distinct origin marker a filter
  could even key off if one wanted to — because there is nothing to distinguish it from.
- **`actual typealias AliasTarget = java.util.Date` produces an ordinary `IrTypeAliasImpl`** node, exactly the
  shape `IrModuleExtractor.kt:147-156`'s existing `is IrTypeAlias if decl.visibility.toKVisibility() ==
  KVisibility.PUBLIC` branch already handles — zero new code needed for this sub-case either.

**Consequence for `IrModuleExtractor.kt`:** `isEligibleMember()` (line 562), the `IrClass`/`IrSimpleFunction`/
`IrProperty`/`IrTypeAlias` `when` branches in `extractFile` (lines 133-161) and `extractClass` (lines
326-358) need **no new filter, no new `KClassDecl`/`KFunctionDecl`/`KPropertyDecl` field, and no change at
all** to correctly handle a JVM-`actual`-only multiplatform module. A real `expect class Greeter` / `actual
class Greeter` pair, compiled together exactly as the Kotlin Gradle plugin compiles a real `jvm()` target,
extracts through today's unmodified extractor as if `Greeter` had been an ordinary, single-platform Kotlin
class all along.

**Residual risk (why this is HIGH, not PROVEN-beyond-all-doubt):** the probe drove `K2JVMCompiler` directly
with the `-Xfragments`/`-Xfragment-sources`/`-Xfragment-refines` flags, which is the real underlying
mechanism — but it was NOT driven through an actual `./gradlew` build of a real `kotlin("multiplatform") {
jvm() }` module with Kettle's REAL, unmodified `KettlePluginRegistrar`/`kettle-compiler-plugin` Gradle
artifact applied via `apply plugin`. The Kotlin Gradle plugin could in principle pass one additional flag or
wire source sets slightly differently for a real multi-target module (e.g. one with `jvm()` AND `linuxX64()`
both declared) in a way a common+jvm-only two-fragment CLI invocation doesn't exercise. **Recommended before
closing this milestone:** one real `./gradlew` smoke build of a tiny real KMP module (`jvm()` target only,
applying the real, un-modified `kettle-compiler-plugin`) as this milestone's own ground-truth spike,
mirroring the precedent `COROUTINES-01` (v2.0, Phase 64) set for exactly this kind of "verify assumptions
against a real build before writing feature code" discipline. Given this finding, that spike is very likely
to confirm "ship with zero `kettle-compiler-plugin` production code changes" rather than surface new work —
but it is the one empirical gap this session's direct-CLI probe could not close.

## Finding 2 (Q2): A multiplatform JVM-target jar is bytecode-for-bytecode ordinary — nothing for the metadata front-end to special-case

**Verdict: `kettle-metadata-frontend` needs ZERO change for the jar's CONTENT.**

Real `javap -v` output on the real compiled `demo/Greeter.class` (method step 4):

```
RuntimeVisibleAnnotations:
    kotlin.Metadata(
      k=1
      xi=48
      d1=["\u0000\u0012\n\u0002\u0018\u0002..."]
      d2=["Ldemo/Greeter;","","name","","<init>","(Ljava/lang/String;)V","getName","()Ljava/lang/String;","greet","Companion"]
```

This is an entirely ordinary `k=1` (class) `@kotlin.Metadata` annotation — the exact shape
`MetadataClassExtractor.kt`/`MetadataReader.kt` already parse for any plain, single-platform Kotlin class.
No multiplatform-specific flag, no different package, no synthetic "this came from an `actual`" marker, and
(directory listing of the real compiled output) **no extra synthetic `.class` file for the `expect` side at
all** — only `Greeter.class`, `Greeter$Companion.class`, `Formatter.class`, `MyAnno.class`, `Registry.class`,
and `ApiJvmKt.class` (the ordinary top-level-function/property facade for `platformName`/`CONSTANT`) exist.
The `expect`-only file contributes no classfile whatsoever, matching Finding 1's "zero IR" result one layer
down the pipeline.

Checked against the three places this COULD have mattered and didn't:

- **`AsmClassFacts.kt`/`MetadataClassExtractor.kt`/`MetadataMemberExtractor.kt`** read ordinary ASM
  `ClassNode` + `KotlinClassMetadata.Class`/`FileFacade` shapes — exactly what a real `jvm()`-target MPP
  library's published jar contains. Nothing new to branch on.
- **`MetadataModuleExtractor.kt`'s own package-layout assumption** (one `KFileDecl` per `(packageName,
  fileName)` or per shared multi-file-class facade, lines 48-52/166-173) is undisturbed: a multiplatform
  library's JVM-target jar uses the SAME package layout a single-platform library would for that target —
  Kotlin's `expect`/`actual` mechanism is a source-level, pre-codegen contract, not a JVM packaging
  convention (unlike, say, `@JvmMultifileClass`, which genuinely does change packaging and which this file
  already special-cases for a real, previously-fixed reason — kotlinx-datetime's multi-file merge, v1.4
  Phase 33).
- **`KotlinJarClassifier.carriesKotlinMetadata`/`isKotlinRuntimeJar`** (`kettle-consumer-support/.../
  KotlinJarClassifier.kt`) are content-based (`carriesKotlinMetadata` scans for the `kotlin/Metadata`
  constant-pool marker; `isKotlinRuntimeJar`'s filename-prefix denylist is scoped to exact, known
  `kotlin-stdlib*`/`kotlin-reflect`/`annotations-` names) — a real KMP library's own `-jvm`-classified jar
  (e.g. `mylib-jvm-1.0.0.jar`) matches neither denylist signal and correctly falls through to
  `carriesKotlinMetadata` → true → sent to `ConsumerMain` exactly like any other Kotlin jar. No change needed.

## Finding 3 (Q3): Gradle's own variant-aware resolution already hands `KettleDerivedJarTransform` exactly one jar — before the transform ever runs

**Verdict: `KettleDerivedJarTransform.kt`/`KettleConsumerGradlePlugin.kt` need ZERO change for variant
selection.** (Confidence MEDIUM: grounded in the documented Gradle Module Metadata attribute-matching
mechanism and a named Kotlin-tooling-engineer reference, not a live multi-variant publish-and-resolve
rehearsal this session.)

Kotlin Multiplatform publishing uses Gradle Module Metadata (`.module` files), which describe each target as
a separate, independently-selectable VARIANT distinguished by Gradle attributes — `org.jetbrains.kotlin.
platform.type = jvm` (vs. `js`/`native`/`androidJvm`/...) combined with the ordinary `org.gradle.usage =
java-api`/`java-runtime` and `org.gradle.libraryelements = jar` attributes every plain Java/Kotlin dependency
already carries. Gradle's variant-aware dependency resolution selects the single matching variant — and
therefore the single underlying jar FILE (e.g. `mylib-jvm-1.0.0.jar`, not the root/metadata-only module) —
for a `jvm`-flavored consumer automatically, BEFORE that resolved file ever reaches any artifact transform's
`@InputArtifact` provider. An artifact transform is registered on a downstream attribute (`dev.kettle.
derived`) and operates on whatever file Gradle's variant-selection has already settled on; it has no
participation in, and no visibility into, the variant-selection step itself.

Concretely, for `KettleDerivedJarTransform` (`kettle-gradle-plugin/.../KettleDerivedJarTransform.kt`):
`inputArtifact` (`@InputArtifact`) and `dependencyArtifacts` (`@InputArtifactDependencies`, line 67) both
receive files AFTER Gradle's own `org.jetbrains.kotlin.platform.type`/`org.gradle.usage` matching has already
collapsed a multiplatform dependency's several published variants down to the one real JVM-target jar — the
exact same resolution step that already runs, unmodified, for the Kotlin stdlib/kotlin-reflect/any ordinary
Kotlin dependency on that classpath today. `KettleConsumerGradlePlugin` requesting `dev.kettle.derived=true`
on "the WHOLE compile/runtime classpath" (per `KettleDerivedJarTransform.kt`'s own comment, line 86) is
exactly as correct for a KMP-sourced JVM-target jar as it already is for a plain one.

**One adjacent, explicitly out-of-scope risk worth flagging for a LATER decision, not this milestone:**
non-Gradle resolvers (Coursier, which backs both `kettle-sbt-plugin` and `kettle-mill-plugin`) have a
documented, ongoing history of incomplete Gradle Module Metadata variant support outside the Gradle
ecosystem itself (e.g. `bazel-contrib/rules_jvm_external#864`, "Resolving Kotlin Multiplatform via Gradle
Metadata"). This question was scoped explicitly to "`kettle-consumer`'s Gradle-artifact-transform", and
Gradle's own resolution is unambiguously fine per the above — but if a FUTURE milestone extends
`expect`/`actual` consumption to the sbt/Mill delivery layers, `kettle-sbt-plugin`/`kettle-mill-plugin`'s own
dependency resolution (not `kettle-consumer`'s transform, which is Gradle-only and shared by none of the
other delivery layers) would need its own real measured spike before assuming Coursier picks the right
`-jvm` artifact for a real published KMP library. Flagged, not investigated further — LOW confidence, no
measurement performed, named here only so it is not silently lost.

## Integration Points (by file/function, new vs. modified made explicit)

| File / Function | New or Modified? | What (if anything) changes |
|---|---|---|
| `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` | **UNMODIFIED** | Finding 1: the `IrModuleFragment` it receives already contains only resolved `actual` IR, indistinguishable from ordinary Kotlin IR. `isEligibleMember()`, the `extractFile`/`extractClass` `when` branches, and the `IrTypeAlias` branch all already handle every case correctly. |
| `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleIrGenerationExtension.kt` / `KettlePluginRegistrar.kt` | **UNMODIFIED** | No new extension point needed — the single existing `IrGenerationExtension.generate` hook already fires once per JVM-target compilation and already sees the fully-actualized module. |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/{AsmClassFacts,MetadataClassExtractor,MetadataMemberExtractor,MetadataModuleExtractor,MetadataReader,MetadataTypeMapper}.kt` | **UNMODIFIED** | Finding 2: a real JVM-target MPP jar's `.class`+`@Metadata` shape is bytecode-identical to an ordinary jar's. |
| `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt` | **UNMODIFIED** | Content-based classification already correctly includes a KMP `-jvm` jar as a derivable Kotlin jar and excludes nothing it shouldn't. |
| `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt` / `KettleConsumerGradlePlugin.kt` | **UNMODIFIED** | Finding 3: Gradle's own variant-aware resolution (`org.jetbrains.kotlin.platform.type` + standard usage/libraryelements attributes) already resolves to exactly one jvm-target jar before the transform's `@InputArtifact` runs. |
| `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-consumer` (`DerivedJarAssembler`/`ConsumerMain`) | **UNMODIFIED, out of scope by construction** | Nothing expect/actual-shaped ever reaches `KModule` from either front-end (Findings 1-2), so every component downstream of `KModule` has nothing new to handle. |
| A new, small **ground-truth validation phase** (no new production module) | **NEW, but test/spike-only** | A real `./gradlew` build of a tiny `kotlin("multiplatform") { jvm() }` module applying the REAL, unmodified `kettle-compiler-plugin` (not the direct-`K2JVMCompiler` probe used this session), asserting the derived TASTY for an `expect`/`actual class`+`fun`+`val`+`interface`+`object`+`typealias` spread matches what an equivalent single-platform module would have produced. Closes Finding 1's one residual risk. |

## Suggested Build Order (IF the ground-truth spike surfaces real work; the default expectation is it will not)

1. **Ground-truth spike first, always** — run the real-`kotlinc`-via-real-Gradle-KMP-module smoke test
   described in Finding 1's residual-risk note BEFORE writing any "fix". This mirrors the `COROUTINES-01`
   precedent (v2.0, Phase 64): measure before building, because the measured answer here is "nothing to
   build" and a phase plan should not be written against an unconfirmed hypothesis either way.
2. **IF (and only if) the spike finds a real gap** in `IrModuleExtractor.kt` (e.g. some multi-target-module
   shape this session's two-fragment, JVM-only probe didn't exercise — such as a module ALSO declaring a
   non-JVM target alongside `jvm()`, which could plausibly route through `IrActualizer`'s klib-linking path
   instead of the single-fragment path this session measured): fix `IrModuleExtractor.kt` first, since
   `kettle-metadata-frontend` and `kettle-consumer`'s Gradle transform are both independently confirmed clean
   (Findings 2-3) and have no dependency on whatever the compiler-plugin-path fix turns out to be.
3. **`kettle-metadata-frontend` and `kettle-gradle-plugin`'s transform have no ordering dependency on each
   other or on step 2** — both are already-independent findings (Findings 2-3), so if either needed real
   work it could proceed in parallel with step 2, not after it.
4. **Milestone acceptance**, matching this project's own established bar (`EXAMPLE-01`/`EXAMPLE-02`/
   `COROUTINES-06` precedent): a real, minimal KMP fixture (`jvm()` target, `expect`/`actual class`+`fun`+
   `val`+`object`+`interface`+`typealias`) proven end-to-end through BOTH front-ends independently — real
   `kotlinc` compiler-plugin derive AND real published-jar metadata-frontend derive of the SAME source,
   differential-equivalence-checked against each other (mirroring the existing `kettle-metadata-frontend`
   acceptance bar from v1.2, Phase 20-24) — then real `scalac` compile and real JVM execution of the derived
   TASTY, both Scala matrix legs.

**Most likely actual outcome given Findings 1-3:** this milestone is overwhelmingly likely to be a
**validation/documentation milestone, not an engine-change milestone** — one ground-truth spike phase (step
1) that confirms zero production code changes are needed, followed by a milestone-acceptance phase (step 4)
that proves the already-correct, unmodified pipeline against a real `expect`/`actual` fixture, with no fix
phase in between. This mirrors how `COROUTINES-01`'s own ground-truth spike (v2.0, Phase 64) returned a
"compose from existing mechanism, zero new bridge" verdict rather than a list of defects to fix.

## Anti-Patterns to Avoid

### Anti-Pattern: Assuming `expect`/`actual` needs IR-level filtering because that is how klib-based targets work

**What people would do:** read that Kotlin Multiplatform uses an `IrActualizer` to merge expect/actual IR
across klib module boundaries (true for native/JS/Android-non-JVM targets) and assume the JVM target works
the same way, adding a defensive `!decl.isExpect` filter to `IrModuleExtractor.kt` "just in case."
**Why it's wrong:** for JVM specifically, there is no klib step and no cross-module `IrActualizer` merge —
common and platform sources compile together in ONE module (Finding 1), and `expect` declarations never
reach IR generation at all when a same-module `actual` exists. A defensive filter would be dead code at best;
worse, it risks being WRONG if ever exercised (e.g. silently dropping a genuine `actual`-tagged declaration
in some edge case nobody measured), which is worse than no filter when the real data says the filter target
never appears.
**Do this instead:** trust the measured IR shape (Finding 1) and add nothing. If a future multi-target module
shape (e.g. `jvm()` + `linuxX64()` in the same module) turns out to route differently, add the filter THEN,
driven by a real measured gap — not preemptively.

### Anti-Pattern: Treating "multiplatform" as a jar-packaging concern for the metadata front-end

**What people would do:** add multiplatform-aware branching to `MetadataModuleExtractor.kt` (e.g. a new
`KModule`/`KFileDecl` field for "this came from a KMP library") on the assumption that a published KMP
library's jar needs special handling, by analogy with the real, already-handled `@JvmMultifileClass` case.
**Why it's wrong:** `@JvmMultifileClass` genuinely changes JVM packaging (multiple source files merged into
one facade) and genuinely needed the v1.4 Phase 33 fix. `expect`/`actual` does not touch packaging at all —
it is resolved away entirely before codegen (Finding 1), so the resulting classfile (Finding 2) carries no
trace of having come from a multiplatform source tree.
**Do this instead:** nothing — confirmed bytecode-identical, confirmed via real `javap` output, not inferred.

## Sources

- **Primary (this session's own measurement, HIGH confidence):** real `kotlinc` 2.4.0 (`kotlin-compiler:
  2.4.0` + `kotlin-reflect:1.6.10` + `kotlinx-coroutines-core-jvm:1.8.0`, the exact versions Kettle's own
  `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` resolves) invoked
  directly via `K2JVMCompiler` with `-Xfragments`/`-Xfragment-sources`/`-Xfragment-refines`, a hand-written
  `IrGenerationExtension` probe plugin, and `javap -v` on the real compiled output. Commands and full output
  reproduced in Findings 1-2 above.
- [A More Reliable Compilation Scheme for Kotlin Multiplatform Modules — The JetBrains Blog, Sept 2026](https://blog.jetbrains.com/kotlin/2026/09/a-more-reliable-compilation-scheme-for-kotlin-multiplatform-modules/) — confirms JVM-target compilation compiles `commonMain`+`jvmMain` together in one invocation, the premise Finding 1's probe methodology relies on.
- [ExpectDeclarationsRemoveLowering (JetBrains/kotlin, IR backend.common lowering)](https://github.com/JetBrains/kotlin/blob/master/compiler/ir/backend.common/src/org/jetbrains/kotlin/backend/common/extensions/IrGenerationExtension.kt) — confirms `expect` removal (where it would even apply) is a LOWERING pass, strictly after `IrGenerationExtension.generate`, consistent with `IrModuleExtractor.kt`'s own existing doc comment.
- [Kotlin Usages of Gradle Variant-Aware Dependency Management (h0tk3y, Kotlin tooling engineer)](https://gist.github.com/h0tk3y/41c73d1f822378f52f1e6cce8dcf56aa) — `org.jetbrains.kotlin.platform.type` attribute mechanics underlying Finding 3.
- [Configure a Gradle project — Kotlin docs](https://kotlinlang.org/docs/gradle-configure-project.html) — official confirmation that Gradle Module Metadata variant resolution picks the correct per-platform-type artifact automatically for a consumer.
- [Resolving Kotlin Multiplatform via Gradle Metadata — bazel-contrib/rules_jvm_external#864](https://github.com/bazelbuild/rules_jvm_external/issues/864) — the adjacent, explicitly out-of-scope non-Gradle-resolver risk noted in Finding 3's footnote (LOW confidence, flagged not investigated).
- Local, already-read source (this repo): `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`, `KettleIrGenerationExtension.kt`, `KettlePluginRegistrar.kt`; `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt`; `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt`; `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt`; `gradle.properties` (`kettleKotlinVersion=2.4.0`).

---
*Architecture research for: Kotlin Multiplatform `expect`/`actual` (JVM-`actual`-only) integration into Kettle*
*Researched: 2026-10-05*
