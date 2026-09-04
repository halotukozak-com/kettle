# Stack Research

**Domain:** Consumer-side bytecode/metadata → Scala 3 TASTY generation (Kettle v1.2 extraction front-end + delivery)
**Researched:** 2026-09-04
**Confidence:** HIGH for library choice + versions (Context7 / official kotlinlang API docs / Maven Central); HIGH for the metadata-vs-bytecode split; MEDIUM for a few `KmClass`-surface edge cases flagged below as "measure before relying on" (consistent with this project's own "measured, not assumed" discipline).

---

## TL;DR

The new work is one Gradle module — call it **`kettle-metadata-frontend`** — that produces the existing
`dev.kettle.model.intermediate.KModule` from a published `.jar` instead of from Kotlin IR. It needs exactly
three new third-party dependencies:

| Need | Library | Version | Already in repo? |
|------|---------|---------|------------------|
| Read Kotlin `@Metadata` | `org.jetbrains.kotlin:kotlin-metadata-jvm` | `2.4.0` | No — new |
| Read `.class` JVM-level facts | `org.ow2.asm:asm` | `9.10.1` (`libs.asm`) | **Yes** — reuse `gradle/libs.versions.toml` `asm` alias verbatim |
| Resolve the target jar + transitive deps (standalone/CLI path only) | `io.get-coursier:interface` | `1.0.29-M3` (latest 1.0.x) | No — new, and optional (build-tool plugins can pass pre-resolved jars) |

**Delivery mechanism: recommend option (b) — a standalone pre-compile step (CLI + thin Gradle/sbt task
wrappers) that writes `.tasty` (and patched `.class`) into an output jar the consumer puts on its
classpath. Do NOT build a Scala 3 compiler plugin.** Rationale in the delivery section — the short
version is that a compiler plugin forces a hard, per-binary-version `scala3-compiler_3` dependency whose
internals are explicitly unstable, and the `StandardPlugin` API itself changed shape between 3.3.8 and
3.8.4 (the two legs Kettle must support). The pre-compile step reuses `kettle-model` → `kettle-mapper` →
`kettle-tasty-emitter` untouched and keeps Kettle's founding "no dotc dependency" architecture.

---

## Recommended Stack

### Core Technologies

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| `org.jetbrains.kotlin:kotlin-metadata-jvm` | `2.4.0` | Parse the `@kotlin.Metadata` annotation on a compiled `.class` into the `KmClass` / `KmPackage` / `KmFunction` / `KmProperty` / `KmType` model | The **official**, JetBrains-maintained, **compiler-free** reader for Kotlin metadata. Stable public API since Kotlin 2.0 (package `kotlin.metadata`, artifact renamed from `org.jetbrains.kotlinx:kotlinx-metadata-jvm`). Its only transitive deps are `kotlin-stdlib` + a shaded protobuf — it does **not** pull `kotlin-compiler`. This is the whole point of the v1.2 architecture: the metadata is a deliberately-frozen wire format with a tiny reader, not the compiler. |
| `org.ow2.asm:asm` | `9.10.1` | Read the JVM-level facts metadata cannot carry (real erased descriptors as a cross-check, `InnerClasses`/`PermittedSubclasses`/`SourceFile` attributes, `ACC_SYNTHETIC`/`ACC_BRIDGE` screening) and, in the delivery step, re-emit patched `.class` files into the output jar | Already Kettle's pinned bytecode tool (`kettle-tasty-emitter` uses it for `ClassFileEditor` runtime-backing; `kettle-testkit` uses it for `ClassFileFacts`). Reuse the **exact** `libs.versions.toml` pin — no second ASM version, no divergence. Core visitor API only (`ClassReader`/`ClassVisitor`/`ClassWriter`), matching every existing Kettle usage; **no `asm-tree`, `asm-commons`, or `asm-analysis`**. |
| `io.get-coursier:interface` | `1.0.29-M3` | Standalone-CLI path only: given `group:artifact:version`, fetch the jar plus its transitive dependency jars as local `File`s so the front-end can scan them | Zero-dependency, **fully shaded** Java API (`coursierapi.Fetch` / `coursierapi.Dependency`) — it bundles coursier + all its Scala deps under a private package, so it cannot conflict with any Scala version on the consumer's build or with `tasty-query`'s transitive `scala3-library`. Pure-Java surface, so it is trivially callable from the Kotlin module. When Kettle runs *inside* a build (Gradle/sbt plugin), that build's own resolver supplies the jars and Coursier is not invoked. |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `org.jetbrains.kotlin:kotlin-metadata-jvm` `KotlinModuleMetadata` (same artifact) | `2.4.0` | Parse `.kotlin_module` entries to group multi-file-class parts back to their logical package/file | Only if `@JvmMultifileClass` grouping proves to need it; `MultiFileClassPart.facadeClassName` on the part's own metadata is usually enough. |
| `org.scala-lang:tasty-core_3` | `3.8.4` (`libs.versions.toml` `tastyCore`) | Already a `kettle-tasty-emitter` dep — unchanged | No new action; listed so the roadmap knows the emitter side needs nothing added. |
| `ch.epfl.scala:tasty-query_3` | `1.8.0` | Already a `kettle-tasty-emitter` dep for stdlib symbol lookup — unchanged | No new action. |
| JUnit 5 (`libs.junit.jupiter` `5.14.4`) + kctfork (`libs.kctfork.core` `0.13.0`) | as pinned | kctfork stays available to compile **fixture** Kotlin libraries in tests, then the front-end reads their `.class` output (kctfork here plays the role kotlinc-the-build plays for a real consumer) | Test scope only. Never a production dependency of `kettle-metadata-frontend`. |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| `javap -v -p` / `tasty` byte-dump / `tasty-query` | Ground-truth every `KmClass`-surface claim against a real kotlinc-compiled jar before relying on it | Same evidentiary discipline v1.0/v1.1 used; several rows in the gap table below are explicitly marked "measure first". |
| A `checkFrontendPurity` Gradle task (mirror of `kettle-model`'s `checkModelPurity`) | Assert `kettle-metadata-frontend`'s runtime classpath never contains `org.jetbrains.kotlin:kotlin-compiler*` | The v1.2 architectural invariant, enforced mechanically like INFRA-04 already is on the model. |
| A `gradle.properties` knob `kettleMetadataJvmVersion` (default `= kettleKotlinVersion`) | Let the metadata reader version float independently of the compiler-plugin's `kotlin-compiler` pin | The reader is now a *real* runtime dependency, not an `@ExperimentalCompilerApi` SPI, so the "must stay in lockstep with the compiler" reasoning in `gradle.properties` (VERSCFG-02) does **not** apply to it. |

## Installation

```kotlin
// gradle/libs.versions.toml  [versions]
kotlinMetadataJvm = "2.4.0"   // default; overridable via -PkettleMetadataJvmVersion / gradle.properties
coursierInterface = "1.0.29-M3"
// asm = "9.10.1"              // ALREADY PRESENT — reuse

// gradle/libs.versions.toml  [libraries]
// kotlin-metadata-jvm = { module = "org.jetbrains.kotlin:kotlin-metadata-jvm", version.ref = "kotlinMetadataJvm" }
// coursier-interface  = { module = "io.get-coursier:interface", version.ref = "coursierInterface" }

// kettle-metadata-frontend/build.gradle.kts
dependencies {
    implementation(project(":kettle-model"))
    implementation(project(":kettle-mapper"))
    implementation(project(":kettle-tasty-emitter"))
    implementation(libs.kotlin.metadata.jvm)   // NEW — compiler-free @Metadata reader
    implementation(libs.asm)                    // REUSED pin
    implementation(libs.coursier.interface)     // NEW — standalone/CLI resolution only

    testImplementation(project(":kettle-testkit"))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kctfork.core)       // compile fixture Kotlin libs, then read their .class
    testRuntimeOnly(libs.junit.platform.launcher)
}
```

No `kotlin-compiler`, no `kotlin-reflect`, no `scala3-compiler`, no `dotc`.

---

## Delivery Mechanism — Analysis

### Recommendation: (b) standalone pre-compile step (CLI core + thin build-tool wrappers)

The consumer runs a task that: resolves `foo-1.2.3.jar` (+ transitive Kotlin deps) → for each `.class`
reads `@Metadata` + ASM facts → builds `KModule` → `kettle-mapper` → `kettle-tasty-emitter` → writes
`foo-1.2.3-kettle.jar` containing the original classes **plus** the generated `*.tasty` entries **plus**
any `.class` files the existing runtime-backing pass patched (interfaces added, `MODULE$` synthesised,
`PermittedSubclasses` extended — `ClassFileEditor.augment` already does exactly this). The consumer puts
that jar on the `scalac` classpath in place of the original.

| Aspect | Detail |
|--------|--------|
| New dependencies | `kotlin-metadata-jvm`, `asm` (reused), `coursier-interface` (CLI only). **Zero** Scala-compiler dependency. |
| Reuse of existing pipeline | `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` **unchanged** — exactly the locked-scope goal. |
| Scala 3.3.8 vs 3.8.4 | Irrelevant to the delivery tool — it emits `.tasty`, and Kettle **already** emits TASTY both legs consume today. The output jar is version-agnostic in the same way v1.0/v1.1 output already is. |
| Runtime-backing on the consumer side | Same `ClassFileEditor.augment` mechanism, but the input bytes come from the **published jar** instead of kotlinc's fresh output directory; the patched bytes go into the new jar. This is a repackaging step, not a new capability. |
| Prior art | This is precisely how Kettle already runs `scalac` as an out-of-process acceptance oracle (`kettle-tasty-emitter/build.gradle.kts` `scalaOracle` configuration) — an external, version-parameterised Scala 3 the build resolves, never a compile-time dependency. |
| Packaging | Plain executable jar / `Main-Class`; Gradle wrapper is a `@CacheableTask` with `@InputFiles` = resolved config, `@OutputFile` = the `-kettle.jar`; sbt wrapper is an `update`-driven task. Mill analogous. |

### Rejected: (a) Scala 3 compiler plugin (`StandardPlugin` / `PluginPhase`)

| Blocker | Evidence |
|---------|----------|
| **Hard `scala3-compiler_3:<exact-version>` dependency.** Compiler-plugin code links against `dotty.tools.dotc.*` internals, which carry **no** cross-version stability guarantee. A plugin jar built against 3.3.8 is not loadable by 3.8.4 and vice versa — you would have to cross-publish a plugin matrix (3.3.8 … 3.8.4 and every future leg). | Scala 3 backward-binary-compat covers *library* TASTY, **not** compiler internals; the community-build routinely pins `scala3-library` == compiler version to dodge compiler↔library breaks. |
| **The `StandardPlugin` entry-point API itself changed within the supported range.** 3.3.x: `def init(options: List[String]): List[PluginPhase]`. 3.5.0+: `def initialize(options: List[String])(using Context): List[PluginPhase]` with the old `init` deprecated. Supporting both legs needs per-version source shims. | scala/scala3 #20185; docs.scala-lang.org "Changes in Compiler Plugins". |
| **Breaks Kettle's founding architecture.** Kettle deliberately depends only on `tasty-core` (frozen format constants) + `tasty-query`, never on `dotc`. A plugin reintroduces the whole compiler as a dependency. | `.planning/PROJECT.md` Context: "a hand-built TASTY pickler … using `dotty.tools.tasty`'s format constants directly rather than a full dotc dependency". |
| **`StandardPlugin` phases run *after* `Pickler`** — they cannot cleanly inject the symbols a downstream `typer` needs from an external artifact. `ResearchPlugin` can reorder the pipeline but is **nightly-only** and even less stable. | docs.scala-lang.org "Changes in Compiler Plugins" — the example phase runs "after Pickler.name". |

A compiler plugin buys nothing the pre-compile step lacks: both ultimately hand `scalac` a `.tasty`
Kettle produced.

### Rejected as the *foundation*: (c) sbt/Mill/Gradle build plugin as the primary artifact

Fine as **thin wrappers** over the CLI core (and worth shipping for DX), but not the substrate: each
couples to one build tool's resolution + task API. Build the tool-agnostic CLI/library core first; the
Gradle task is ~30 lines on top of it and the sbt plugin similar.

### Coursier vs build-tool resolution (option b, resolving the jar bytes — Q5)

- **Standalone CLI:** `coursierapi.Fetch.create().addDependencies(Dependency.of("io.arrow-kt","arrow-core","2.0.0")).fetch()` → `List<File>` (jar + transitive deps). Scan with `java.util.jar.JarFile` + ASM. `interface` is shaded so it will not fight `tasty-query`'s `scala3-library_3` on the classpath.
- **Inside Gradle:** resolve a detached `Configuration` and hand the front-end `configuration.files` — no Coursier needed. Same for sbt (`update` / `Classpaths`).
- Recommendation: front-end core takes `Iterable<Path>` of already-resolved jars; the CLI's Coursier call and the Gradle plugin's `Configuration` are both just *producers* of that list. Keeps Coursier out of the in-build path entirely.

---

## The crux: `KmClass` surface vs `kettle-model` needs

Legend — **M** = from `@Metadata` via `kotlin-metadata-jvm`; **A** = from `.class` bytecode via ASM;
**M+resolve** = metadata, but requires loading a *referenced* class's own `@Metadata`/`.class` too;
**LOSS** = not recoverable, front-end degrades gracefully; **⚠measure** = believed available, verify
against a real jar first.

### `KClassDecl`

| `kettle-model` field | Source | Notes |
|----------------------|--------|-------|
| `packageName`, `simpleName` | M | `KmClass.name` is a JVM-ish `ClassName` (`foo/bar/Baz`, nested joined with `.`). Split on last `/` for package; nested segments become the `$`-joined `simpleName` + `jvmOwnerInternalName` chain. Cross-check the `$` binary name via ASM `visit`/`visitInnerClass`. |
| `kind` (`CLASS`/`INTERFACE`/`OBJECT`/`ENUM_CLASS`) | M | `KmClass.kind` ∈ {`CLASS`,`INTERFACE`,`ENUM_CLASS`,`ENUM_ENTRY`,`ANNOTATION_CLASS`,`OBJECT`,`COMPANION_OBJECT`}. Same `ANNOTATION_CLASS`/`ENUM_ENTRY`/value-class early-refuse as `IrModuleExtractor.extractClass`. |
| `typeParameters` (`KTypeParam`: name, variance, upperBounds, isReified) | M | `KmClass.typeParameters` → `KmTypeParameter{ id, name, variance: KmVariance, upperBounds: List<KmType> }`. **Variance IS carried** (`INVARIANT`/`IN`/`OUT`). `isReified` attribute exists (only ever true for function type params). |
| `superClass` / `superInterfaces` | M+resolve | `KmClass.supertypes: List<KmType>` is **flat**, class + interfaces together, **with** type arguments (`KmType.arguments`). Partition class-vs-interface by resolving each supertype's classifier to `kind == INTERFACE` — via that class's own `@Metadata` (or ASM `ACC_INTERFACE` on its `.class`). `kotlin.Any` present only when zero explicit supertypes (same rule the IR path already documents). |
| `functions` | M (+A for JVM names) | `KmClass.functions` → `KmFunction{ name, visibility, modality, typeParameters, receiverParameterType, contextParameters, valueParameters, returnType, isOperator, isSuspend, isInline… }`. **`KmFunction.signature` (JVM extension) gives the exact emitted method name + descriptor** — including `@JvmName` renames and value-class `-<hash>impl` mangling — so `jvmOwnerInternalName` + mangled-name resolution come essentially free (big reduction in ASM work vs. expectation). Screen `isSuspend` → refuse (FUTURE-03). |
| `properties` | M (+A) | `KmClass.properties` → `KmProperty{ name, visibility, modality, returnType, receiverParameterType, contextParameters, hasGetter, hasSetter/isVar }`. `getterSignature`/`setterSignature`/`fieldSignature` JVM extensions give real accessor names. `isVar` → `isMutable`. Skip extension properties (`receiverParameterType != null`) and contextual properties (`contextParameters` non-empty) exactly as `IrModuleExtractor` does. |
| `isData` | M | `KmClass.isData` attribute. |
| `primaryConstructorParams` (`KValueParam`: name, type, hasDefault) | M | `KmClass.constructors.first { !it.isSecondary }.valueParameters` → `KmValueParameter{ name, type, declaresDefaultValue }`. **`declaresDefaultValue` → `hasDefault` directly.** |
| `secondaryConstructors` | M | `KmClass.constructors.filter { it.isSecondary }`. Used only for the DEFARG-03 located refusal, same as today. |
| `enumEntries` (`KEnumEntry`: name, hasBodyOverride) | M name / A body | `KmClass.kmEnumEntries` (or `enumEntries` names list on older readers) → entry names in ordinal order. `hasBodyOverride` (anonymous class body) is **not** a metadata flag → detect via `KmClass.nestedClasses` containing `EnumName.ENTRY` **or** ASM `InnerClasses`. ⚠measure. |
| `isSealed` / `sealedSubclasses` (`KSealedSubclass`: type, isObject, isTopLevel) | M / M+resolve | `KmClass.modality == SEALED`; `KmClass.sealedSubclasses: List<ClassName>` gives **direct** children names (same per-level scoping the IR path relies on). `isObject` → resolve each child's `kind`; `isTopLevel` → child `ClassName` has no nested (`.`) segment. |
| `nested` | M+resolve | `KmClass.nestedClasses: List<String>` (simple names) → resolve each to its own `.class` + `@Metadata` and recurse. The jar scan must index all entries first so lookups are local. |
| `isCompanion` | M | `KmClass.kind == COMPANION_OBJECT` (and the owner's `KmClass.companionObject` names it). |
| `isAbstract` | M | `modality ∈ {ABSTRACT, SEALED}` or `kind == INTERFACE` — same predicate as `IrModuleExtractor`. |
| `visibility` (`PUBLIC`/`PROTECTED`/`INTERNAL`/`PRIVATE`) | M | `KmClass.visibility`. **`INTERNAL` is carried** — critical, since FIDELITY-06 filters it and plain Java reflection would have lost it. (`PRIVATE_TO_THIS`/`LOCAL` also exist → map conservatively to `PRIVATE`/`PUBLIC` like the IR path's `else` branch.) |
| `isValueClass` | M | `KmClass.isValue`. Same whole-class early-refuse as today. |
| `isInner` | M | `KmClass.isInner`. |
| `isOuterGeneric` | M+resolve | Resolve the enclosing class (from nesting) and check `its.typeParameters.isNotEmpty()` — the exact signal 13-INNER-VERDICT measured. |
| `location` (`KSourceLocation` file + line) | **LOSS (partial)** | `@Metadata` carries **no** source position. ASM `SourceFile` attribute gives the `.kt` **file name** only — no per-declaration line (LineNumberTable exists only inside method bodies). Front-end emits `KSourceLocation(sourceFileName, 0)`; diagnostics say `Either.kt` not `Either.kt:488`. Accept this degradation (mapper/`UnsupportedFeature` already handle line `0`). |

### `KTypeRef` (from `KmType`)

| `kettle-model` field | Source | Notes |
|----------------------|--------|-------|
| `packageName` / `simpleName` | M | `KmType.classifier` ∈ {`KmClassifier.Class(name)`, `KmClassifier.TypeParameter(id)`, `KmClassifier.TypeAlias(name)`}. For `Class`, split the `ClassName`. `TypeAlias` classifiers should not appear at use sites — metadata expands aliases (`abbreviatedType` holds the pre-expansion form if ever needed). |
| `typeArguments` | M | `KmType.arguments: List<KmTypeProjection>` → `{ variance, type }`; `KmTypeProjection.STAR` == star projection → **drop**, exactly as the IR path drops `typeOrNull == null`. |
| `isTypeParameterRef` | M (+bookkeeping) | classifier is `KmClassifier.TypeParameter` → but it carries an **Int `id`, not a name**. Resolve `id` → name against the enclosing declaration's `typeParameters` (IR gave the name directly; this is the one extra bit of bookkeeping the metadata path needs). |
| `isNullable` | M | `KmType.isNullable`. Reference vs primitive boxing (FIDELITY-03) is then the mapper's existing job. |
| `isValueClass` / `valueClassUnderlying` / `valueClassHasExtraSupertype` | M+resolve | Resolve the classifier class's `@Metadata`: `isValue`, `inlineClassUnderlyingType` / `inlineClassUnderlyingPropertyName` (JVM extensions), and `supertypes` minus `Any` non-empty. |

### `KFileDecl` / top-level declarations / `KTypeAliasDecl`

| `kettle-model` field | Source | Notes |
|----------------------|--------|-------|
| top-level `functions` / `properties` / `typeAliases` | M | `KotlinClassMetadata.FileFacade` (one per `.kt` file) exposes a `KmPackage{ functions, properties, typeAliases }`. `@JvmMultifileClass` → `MultiFileClassFacade` + `MultiFileClassPart` (part carries `facadeClassName`). This replaces the IR path's `IrFile.declarations` walk. |
| `jvmFacadeInternalName` | M + jar entry name | The facade `.class`'s own internal name (e.g. `arrow/core/EitherKt`) is the entry name on disk; `@JvmName`/`@JvmMultifileClass` effects are already baked into it. The IR path derived this via `getFileClassInfo()`; here it is simply observed. |
| `fileName` | A | ASM `SourceFile` attribute on the facade class. |
| `KTypeAliasDecl` (name, target, typeParameterNames) | M | `KmTypeAlias{ name, typeParameters, underlyingType, expandedType, annotations }`. Metadata gives **both** underlying and expanded forms (IR only exposed expanded). Generic alias (`typeParameters` non-empty) → same located refusal as Phase 12. |

### Facts that genuinely need ASM (not in `@Metadata`)

1. **`SourceFile` attribute** — the only source-location signal available (file name, no line).
2. **`InnerClasses` attribute** — exact `$`-joined binary nesting + which nested classes are `static`; disambiguates `jvmOwnerInternalName`, companion naming (FIDELITY-09), and enum-entry-with-body detection.
3. **`PermittedSubclasses` attribute (JEP 409)** — presence/contents, consumed by `ClassFileEditor.addPermittedSubclass` in the runtime-backing pass (FIDELITY-12). Metadata's `sealedSubclasses` is the *logical* list; the bytecode attribute is a separate thing to patch.
4. **`ACC_SYNTHETIC` / `ACC_BRIDGE` / `ACC_STATIC` screening** — cross-check that a method metadata describes really exists with the expected shape, and skip compiler bridges. (`$default` forwarders are absent from metadata and Kettle synthesises its own anyway.)
5. **Re-emitting patched `.class` bytes into the output jar** — `ClassReader` → `ClassWriter` round-trip via the existing `ClassFileEditor.augment`, now fed from published-jar bytes.
6. **Cross-check of `KmFunction.signature`** against the actually-present method (defensive; `readLenient` on a newer-Kotlin jar may drop the signature extension).

### What `@Metadata` carries that IR did *not* expose conveniently (bonus)

- `KmTypeAlias.underlyingType` **and** `expandedType` (IR: expanded only).
- Per-parameter `declaresDefaultValue` directly (IR: `defaultValue != null`, equivalent).
- Exact emitted JVM signatures (`signature` / `getterSignature` / `fieldSignature`) without a separate erasure computation — including value-class mangled names.
- `INTERNAL` visibility (same as IR — both preserve it; plain Java reflection would not).

### Open items to measure before relying on (⚠)

| Item | Why it matters | How to measure |
|------|----------------|----------------|
| Are data-class `copy` / `componentN` present in `KmClass.functions`? | The IR path filters them by `origin`; metadata has no origin, so the front-end must filter by name + `isData`. If they *are* present, the name filter is mandatory; if absent, it is a harmless guard. | `javap` + dump `KmClass.functions` for a real `data class`. |
| Does `KmClass.kmEnumEntries` distinguish an entry with an anonymous-class body? | `KEnumEntry.hasBodyOverride`. | Compile an enum with one bodied entry; inspect `kmEnumEntries` + `nestedClasses` + `InnerClasses`. |
| `readStrict` vs `readLenient` for a jar compiled with a **newer** Kotlin than `kettleMetadataJvmVersion` | Real consumers will hit this. | Default to `readLenient` (tolerates unknown fields, cannot be written back — fine, Kettle never writes metadata); fall back to `readStrict` only when exact-version match is asserted. |
| `contextParameters` vs legacy `contextReceiverTypes` naming on `KmFunction`/`KmProperty` at 2.4.0 | CTXREC-01 parity. | Check the 2.4.0 `kotlin.metadata` API — Kotlin 2.2+ stable `context(name: Type)` is exposed as `contextParameters: List<KmValueParameter>`; older `contextReceiverTypes: List<KmType>` may still exist for the deprecated form. |

---

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| `org.jetbrains.kotlin:kotlin-metadata-jvm` `2.4.0` | `org.jetbrains.kotlinx:kotlinx-metadata-jvm` `0.9.0` (old artifact/package `kotlinx.metadata`) | Never for new code — renamed and frozen in favour of `kotlin-metadata-jvm` (package `kotlin.metadata`) at Kotlin 2.0. Only relevant if forced onto a pre-2.0 toolchain, which Kettle is not. |
| `kotlin-metadata-jvm` (static metadata read) | `kotlin-reflect` | If you needed *runtime* reflection over *loaded* classes with a live classloader. The v1.2 front-end analyses jars it never loads — metadata-jvm is the correct, far lighter tool. |
| ASM core visitor API | ASM `tree` API (`ClassNode`) | If the front-end needed random-access, multi-pass mutation of a class model. Kettle's needs are single-pass attribute/flag reads + `augment`-style copy — visitor API suffices and matches all existing usage. |
| Standalone pre-compile step | Scala 3 compiler plugin | Only if a future requirement genuinely needs *in-typer* behaviour (e.g. call-site rewriting) that a `.tasty` file cannot express — none in v1.2 scope. Even then, scope it as an add-on, not the delivery substrate. |
| `io.get-coursier:interface` | `io.get-coursier::coursier` (full Scala API) | Never — the full API drags a specific Scala version and would collide with `tasty-query`'s `scala3-library`. |
| `io.get-coursier:interface` | Build tool's own resolver (Gradle `Configuration`, sbt `update`) | **Preferred** whenever Kettle runs inside that build. Coursier is only for the tool-agnostic standalone CLI. |
| Consume `.class` + `@Metadata` (JVM) | `.klib` reader | Explicitly out of v1.2 scope (`.planning/PROJECT.md` Out of Scope). Revisit for a later phase / v1.3. |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| `org.jetbrains.kotlin:kotlin-compiler` / `kotlin-compiler-embeddable` as a dependency of the front-end | Defeats the entire v1.2 premise ("no cooperation from the library author, no compiler"). ~40 MB, `@ExperimentalCompilerApi`, version-locked. | `kotlin-metadata-jvm` — the compiler-free reader (a few hundred KB). Enforce with a `checkFrontendPurity` task. |
| `scala3-compiler_3` as a compile/runtime dependency (i.e. the compiler-plugin route) | Unstable internals with no cross-version guarantee; would need a per-Scala-binary plugin matrix for 3.3.8 … 3.8.4; `StandardPlugin` entry API changed (`init` → `initialize(...)(using Context)` at 3.5.0); breaks Kettle's "no dotc dependency" architecture. | The standalone pre-compile step, emitting version-agnostic `.tasty` — exactly what v1.0/v1.1 already produce. Keep the existing `scalaOracle`-style out-of-process pattern for any scalac invocation. |
| `kotlin-reflect` | Requires the target classes to be loadable and a live classloader; runtime-oriented; heavy. | `kotlin-metadata-jvm` static read over jar bytes. |
| `asm-tree` / `asm-commons` / `asm-analysis` | Unneeded surface area; no existing Kettle code uses them; visitor API + `COMPUTE_FRAMES` already covers the `augment` case. | `org.ow2.asm:asm` core only, reusing `libs.asm`. |
| A second/independent ASM version pin | Divergence risk with `kettle-tasty-emitter` / `kettle-testkit`. | The single `libs.versions.toml` `asm = "9.10.1"` alias. |
| A new TASTY writer, or any `dotty.tools.dotc` dependency | `kettle-tasty-emitter` already does this with only `tasty-core` format constants. | Reuse `kettle-tasty-emitter` unchanged (locked scope). |
| Hand-rolled `@Metadata` protobuf parsing | The metadata wire format is an internal protobuf that JetBrains explicitly reserves the right to evolve; `kotlin-metadata-jvm` is the supported abstraction over exactly that churn. | `kotlin-metadata-jvm` with `readLenient`. |

## Stack Patterns by Variant

**If running inside the consumer's Gradle build (recommended default DX):**
- Resolve the target via a detached `Configuration`; hand `configuration.files` to the front-end core.
- Skip Coursier entirely.
- Emit the `-kettle.jar` as a `@CacheableTask` output; wire it ahead of `compileScala`.

**If running as a standalone CLI (CI pre-step, non-Gradle consumers):**
- Use `coursierapi.Fetch` to resolve `group:artifact:version` + transitive deps to local files.
- Same front-end core; output jar written to a specified path.

**If the target jar was compiled with a newer Kotlin than `kettleMetadataJvmVersion`:**
- `KotlinClassMetadata.readLenient(...)` — tolerate unknown fields, never write back.
- Surface a single INFO diagnostic ("read leniently; metadata version N > reader M") rather than failing.

**If the target is a multiplatform / `.klib` artifact:**
- Out of scope — refuse with a located, categorised message pointing at the v1.2 Out-of-Scope note.

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| `kotlin-metadata-jvm:2.4.0` | jars compiled by Kotlin ≤ 2.4.0 via `readStrict`; newer via `readLenient` | Reader understands metadata format version ≤ its own. Package `kotlin.metadata` (stable since Kotlin 2.0). |
| `kotlin-metadata-jvm:2.4.0` | `kotlin-stdlib` (its only real transitive dep) + shaded protobuf | Does **not** bring `kotlin-compiler`. Safe alongside `kettle-compiler-plugin`'s `compileOnly` compiler SPI. |
| `org.ow2.asm:asm:9.10.1` | Class file major versions through recent JDKs (Java 8 … 24-era) | Same pin already validated across `kettle-tasty-emitter` + `kettle-testkit`. `Opcodes.ASM9` API level. |
| `io.get-coursier:interface:1.0.29-M3` | Any Scala version on the consumer classpath; JDK 8+ | Fully shaded — no `scala-library` / `scala3-library` on its public classpath, so no clash with `tasty-query`'s transitive `scala3-library_3`. |
| Generated `.tasty` | Scala 3.3.8 **and** 3.8.4 | Unchanged from v1.0/v1.1 — the delivery mechanism does not touch TASTY version handling. |
| `kettle-metadata-frontend` output jar | consumer `scalac` classpath | Must be ordered before the original jar (or replace it) so scalac reads Kettle's `.tasty` not the bare `.class`. |

## Sources

- Context7 `/jetbrains/kotlin` — `kotlin-metadata-jvm` `ReadMe.md` / `Migration.md`: `KotlinClassMetadata.readStrict`/`readLenient`, `when` over `Class`/`FileFacade`/`MultiFileClassPart`, `metadata.kmClass` — HIGH
- https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/-km-class/ — `KmClass` properties (`supertypes`, `sealedSubclasses`, `nestedClasses`, `companionObject`, `typeAliases`, `kmEnumEntries`) and attributes (`visibility`, `modality`, `kind`, `isData`, `isValue`, `isFunInterface`, `isInner`) — HIGH
- https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/-km-type/ — `KmType` (`classifier`, `arguments`, `abbreviatedType`, `outerType`, `flexibleTypeUpperBound`, `isNullable`, `isDefinitelyNonNull`, `isRaw`), `KmTypeProjection.STAR`, `KmVariance`, `KmValueParameter.declaresDefaultValue` — HIGH
- https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata.jvm/ — JVM extension properties: `JvmMethodSignature(name, descriptor)`, `KmFunction.signature`, `KmProperty.getterSignature`/`setterSignature`/`fieldSignature`/`syntheticMethodForAnnotations`, `moduleName`, `localDelegatedProperties` — HIGH
- https://kotlinlang.org/docs/metadata-jvm.html — library overview, compiler-free positioning — HIGH
- https://central.sonatype.com/artifact/org.jetbrains.kotlin/kotlin-metadata-jvm + https://mvnrepository.com/artifact/org.jetbrains.kotlin/kotlin-metadata-jvm — latest version `2.4.0` — HIGH
- https://mvnrepository.com/artifact/org.ow2.asm/asm + https://asm.ow2.io/versions.html — ASM `9.10.1` (2026-05), matches existing `libs.versions.toml` pin — HIGH
- https://github.com/coursier/interface + https://get-coursier.io/docs/api — `io.get-coursier:interface`, zero-dependency shaded `coursierapi.Fetch` Java API; latest `1.0.29-M3` — MEDIUM (Maven Central version via search, not Context7)
- https://docs.scala-lang.org/scala3/reference/changed-features/compiler-plugins.html + https://dotty.epfl.ch/docs/reference/changed-features/compiler-plugins.html — `StandardPlugin`/`ResearchPlugin`, `PluginPhase` `runsBefore`/`runsAfter`, `plugin.properties`, phases run after `Pickler`, no analyzer-plugin support — HIGH
- https://github.com/scala/scala3/issues/20185 — `StandardPlugin.init` → `initialize(options)(using Context)` change (3.5.0), source-compat impact on existing plugins — HIGH
- https://docs.scala-lang.org/overviews/core/binary-compatibility-of-scala-releases.html + VirtusLab community-build notes — Scala 3 backward-compat covers library TASTY, not compiler internals; `scala3-library` pinned == compiler version — MEDIUM
- https://github.com/lampepfl/dotty/blob/master/compiler/src/dotty/tools/dotc/core/classfile/ClassfileParser.scala + scala/scala3 PR #6344 — `ClassfileParser` + `JavaNullInterop.nullifyMember` under `-Yexplicit-nulls` is the only established "read plain classfile → richer symbols" precedent; compiler-internal, spec-driven not external-metadata-driven; confirms emitting a real `.tasty` (not a symbol-injecting plugin) is the supported lever — MEDIUM
- Repo inspection: `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` + `UnsupportedFeature.kt` (target IR shape); `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt` (existing front-end contract); `kettle-tasty-emitter/build.gradle.kts` + `classfile/ClassFileEditor.kt` + `kettle-testkit/.../ClassFileFacts.kt` (existing ASM usage — core visitor API, `libs.asm` `9.10.1`); `gradle/libs.versions.toml`, `gradle.properties` (version-knob conventions) — HIGH

---
*Stack research for: consumer-side Kotlin `.class`+`@Metadata` → Scala 3 TASTY extraction front-end & delivery*
*Researched: 2026-09-04*
