# Architecture Research

**Domain:** Kettle v1.2 "Consumer-Side TASTY Generation" — a metadata+bytecode extraction front-end feeding the existing `kettle-model → kettle-mapper → kettle-tasty-emitter` pipeline
**Researched:** 2026-09-04
**Confidence:** HIGH for the seam / pipeline integration (read directly against shipped v1.0/v1.1 source, every claim cites file:line); MEDIUM for `kotlin-metadata-jvm` field-by-field availability (grounded in the official metadata-jvm docs + the extractor's own measured notes, not yet probed against a real Arrow jar); MEDIUM for the delivery mechanism (Gradle artifact-transform behaviour is well-documented but not yet prototyped here).

---

## Executive summary

The v1.1 architecture research already proved the pipeline is a five-layer seam (Extraction → Model → Mapping → Pickler → Runtime backing). v1.2 replaces **only the Extraction layer** and adds a **delivery wrapper**. Concretely:

1. **`kettle-model` is genuinely front-end-agnostic.** Every type is a plain `data class` with `init{}` validation and zero `org.jetbrains.kotlin.*` / Scala / TASTY references, enforced mechanically by `checkModelPurity` (`kettle-model/build.gradle.kts:20-59`). `kettle-mapper`'s entire `src/main` has **zero non-`dev.kettle` imports** — it consumes `KModule` and cannot tell how it was built. The IR extractor builds model objects with public constructors the new front-end calls identically; there is no factory/builder layer to reimplement, but also none to hide behind — the new front-end must satisfy every `init{}` invariant by hand.

2. **`IrModuleExtractor.kt` (706 lines) reads ~40 distinct facts from IR.** ~30 map cleanly to a `kotlin-metadata-jvm` `KmClass`/`KmFunction`/`KmProperty`/`KmType` field — several *more* cleanly than from IR (extension receiver is a first-class field; sealed inheritors are baked in; real erased/mangled JVM signatures are carried as extensions). ~6 need ASM bytecode (`SourceFile` attribute, `ACC_INTERFACE`, synthetic-method existence checks). ~4 degrade to an approximation or a coarser diagnostic (source line numbers → file-only; data-class synthesized-member origin → name heuristic; enum-entry body override → bytecode nested-class scan).

3. **Runtime backing in a published jar is solved by an overlay/shadow jar.** Kettle already has the dependency's `.class` bytes in hand (it is reading the jar for metadata + ASM anyway). Patch the copies that need mutating, emit them into Kettle's own output artifact, and put that artifact **first on the consumer's classpath** (cleanest: a Gradle artifact transform that rewrites the jar in place). Of the 7 `RuntimeBackingKind`s, 2 already target Kettle-authored classes (no dependency mutation), 2 more (`CTOR_DEFAULT_FORWARD`, plain-class `DEFAULT_FORWARD`/`OPERATOR_ALIAS`) *can* be re-routed to Kettle-authored companions / Scala-3 `extension` methods, and only `CASE_CLASS` / `ENUM` / `PLAIN_ACCESSORS` genuinely require patched copies of the real classes.

4. **Delivery: a standalone pre-compile step wrapped in a Gradle artifact transform.** Not a scalac compiler plugin as the primary mechanism — injecting new TASTY into an already-initialised dotc classpath is fragile and drags `kotlin-metadata-jvm`+ASM into the compiler process. The transform reads the resolved dependency jar bytes, writes a `.tasty` + carrier-`.class` + patched-classes jar, and Gradle caches it keyed on `(jar content hash, kettle version)` for free.

5. **Module structure: three new modules, zero changes to `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`.** `kettle-metadata-frontend` (`kettle-model` + `kotlin-metadata-jvm` + ASM), `kettle-consumer` (orchestrator: frontend + mapper + emitter + the reused `RuntimeBackingPass`), `kettle-consumer-gradle-plugin`. `checkModelPurity` is untouched because the new dependencies live outside `kettle-model`.

6. **~6 phases:** metadata-reader foundation + vertical slice → core declaration surface → data/enum/sealed + overlay assembly → extensions/context params → delivery plugin + caching → Arrow-as-plain-jar validation + v1.1 fidelity reach.

---

## Standard Architecture

### System Overview — where v1.2 sits

```
┌──────────────────────── v1.0 / v1.1 PATH (unchanged, shipped) ────────────────────────┐
│  kotlinc IR ──► kettle-compiler-plugin/ir/IrModuleExtractor ──► KModule                │
└──────────────────────────────────────────────────────────────────────────────────────┘
                                                                     │
┌──────────────────────── v1.2 PATH (new) ─────────────────────┐     │
│  published Kotlin jar                                        │     │
│   (.class bytecode + @Metadata)                              │     │
│        │                                                     │     │
│        ├─ kotlin-metadata-jvm ─► KmClass/KmPackage/KmFunction │     │
│        │                          KmProperty/KmType/KmTypeAlias│    │
│        └─ ASM ClassNode ─► SourceFile, ACC_INTERFACE,         │     │
│                            synthetic-method existence         │     │
│        │                                                     │     │
│        ▼                                                     │     │
│  kettle-metadata-frontend / MetadataModuleExtractor ─────────┼──► KModule
│        (NEW module — mirror image of IrModuleExtractor)      │     │
└─────────────────────────────────────────────────────────────┘     │
                                                                    ▼
                        kettle-mapper / KotlinToScala3Mapper ──► Scala3SourceUnit   (UNCHANGED)
                                                                    │
                        kettle-tasty-emitter / Scala3TastyEmitter ──► .tasty + .kettle-backing sidecars (UNCHANGED)
                                                                    │
                        kettle-tasty-emitter/.../classfile/RuntimeBackingPass       (UNCHANGED code;
                          patches class files copied out of the dependency jar       new caller assembles
                          into a work dir, then re-jars                              the work dir)
                                                                    │
                        kettle-consumer / overlay-jar assembler ──► kettle-<artifact>-<ver>-tasty.jar   (NEW)
                                                                    │
                        kettle-consumer-gradle-plugin / artifact transform ──► prepended to scalac classpath   (NEW)
```

### Component Responsibilities

| Component | Responsibility | Status in v1.2 |
|-----------|----------------|----------------|
| `kettle-model` | Language-neutral IR (`KModule` tree + `Scala3SourceUnit` tree). Pure data, `checkModelPurity`-guarded. | **UNCHANGED** — verified agnostic below |
| `kettle-mapper` | `KModule` → `Scala3SourceUnit`; case-class/enum/sealed synthesis; refuse-and-continue registry. | **UNCHANGED** — zero non-`dev.kettle` imports in `src/main` |
| `kettle-tasty-emitter` | Pickle `Scala3SourceUnit` → `.tasty`; write `.kettle-backing` sidecars; `RuntimeBackingPass` patches real `.class`. | **UNCHANGED code**, new caller |
| `kettle-compiler-plugin/ir/IrModuleExtractor` | IR → `KModule` (the v1.0/v1.1 front-end). | **UNCHANGED** — becomes the *spec* for the new front-end |
| **`kettle-metadata-frontend`** (NEW) | `@Metadata` + bytecode → `KModule`. Mirror of `IrModuleExtractor`. Depends on `kotlin-metadata-jvm` + ASM, **not** kotlinc. | NEW |
| **`kettle-consumer`** (NEW) | Orchestrate frontend → mapper → emitter → `RuntimeBackingPass`; assemble the overlay jar. Analogue of `KettleTastyPipeline` + the post-compile pass, minus kotlinc. | NEW |
| **`kettle-consumer-gradle-plugin`** (NEW) | Register the artifact transform; wire the transformed classpath into Scala compile tasks. Analogue of `KettleGradlePlugin`. | NEW |
| `kettle-testkit` | `ScalaOracle` real-scalac/real-JVM harness. | Extended with a "plain jar → overlay → scalac → JVM" flow |

---

## Q1 — The `kettle-model` seam: is it front-end-agnostic?

**Verified: yes, genuinely.** Not assumed — read in full.

### Evidence of agnosticism

- **File-level contract.** `KotlinDecls.kt:3-9`: *"Nothing here may reference `org.jetbrains.kotlin.*` or any Scala/TASTY type — `:kettle-model:checkModelPurity` enforces that mechanically (INFRA-04)."* `Scala3Tree.kt:8-11` says the same for the target tree.
- **Mechanical enforcement.** `kettle-model/build.gradle.kts:20-59` — `checkModelPurity` fails the build if `compileClasspath`/`runtimeClasspath`/`testCompileClasspath`/`testRuntimeClasspath` resolves any artifact whose name contains `kotlin-compiler`, `kotlin-scripting`, `scala3-`, `scala-library`, `scala-reflect`, `tasty-`, or `kctfork`. Wired into `check` (line 61-63).
- **No IR-isms in the types.** Every field of every `KModule`-side type is a `String`, an `Int`/`Boolean`, a `kettle-model` enum (`KVariance`, `KDeclKind`, `KVisibility`), a nested `kettle-model` data class, or a `List` of those. No lazy references, no symbol handles, no `IrType`, no callbacks, nothing that assumes a live compiler. `KTypeRef` (`KotlinDecls.kt:50-114`) is a fully self-contained recursive data class with `require()` invariants; it is not a thin wrapper over `IrType`.
- **`kettle-mapper` proves it downstream.** `grep` of every `import` in `kettle-mapper/src/main/**/*.kt` that is not `dev.kettle.*` returns **nothing**. `Scala3TypeMapping.kt:3-5` imports exactly `KTypeRef`, `UnsupportedConstruct`, `Scala3TypeRef`. `KotlinToScala3Mapper.map(module: KModule): MappedModule` (`KotlinToScala3Mapper.kt:90` onward) is the whole entry point — it cannot observe how `KModule` was produced.
- **`jvmOwnerIsStatic` is decided by the mapper, not the front-end.** `KotlinToScala3Mapper.kt:161, 412, 463, 698, 944` — the mapper passes `jvmOwnerIsStatic = true` for file-facade members and `false` for class/object members, purely from the model *shape*. The front-end only supplies `jvmOwnerInternalName` strings.

### Documentary (not structural) coupling to the IR extractor

Some fields exist purely because *"the extractor has no diagnostic channel — the `UnsupportedFeature` registry is populated exclusively by `KotlinToScala3Mapper.refuse`"* (`KotlinDecls.kt:376-385`). These are **carry-so-the-mapper-can-refuse** flags:

| Field | Purpose |
|-------|---------|
| `KClassDecl.isOuterGeneric` (`KotlinDecls.kt:367-385`) | inner class whose outer is generic → mapper refuses with `INNER_CLASS` |
| `KClassDecl.secondaryConstructors` / `KSecondaryConstructor` (`KotlinDecls.kt:312-328, 386-391`) | a defaulted secondary-ctor param → mapper refuses with `DEFAULT_ARGUMENT` |
| `KTypeAliasDecl.typeParameterNames` (`KotlinDecls.kt:451-460`) | generic alias → mapper refuses with `TYPE_ALIAS` |
| `KTypeRef.valueClassHasExtraSupertype` (`KotlinDecls.kt:88-95`) | interface-implementing value class → stays refused |

The new front-end must populate these the same way (they are all readable from metadata — see Q2). Field KDocs reference IR mechanics ("`IrValueParameter.defaultValue != null`", `KotlinDecls.kt:148-151`) as *documentation of intent*, not as a contract the model enforces.

### Every `KModule`-side type the front-end must construct

All are **plain data classes** — none is IR-coupled. "Difficulty" below is about *sourcing the values*, not constructing the object.

| Type | Fields | Construction difficulty | Sourcing difficulty (see Q2) |
|------|--------|-------------------------|------------------------------|
| `KModule` | `files` | trivial | trivial |
| `KFileDecl` | `packageName, fileName, classes, topLevelFunctions, topLevelProperties, jvmFacadeInternalName, topLevelTypeAliases` | trivial | **MEDIUM** — "file" grouping must be reconstructed from `@Metadata` kind + `SourceFile` attr |
| `KClassDecl` | 25 fields incl. `kind, typeParameters, superClass, superInterfaces, functions, properties, isData, primaryConstructorParams, enumEntries, isSealed, sealedSubclasses, nested, isCompanion, isInner, isOuterGeneric, secondaryConstructors, isValueClass, isAbstract, visibility, location` | trivial (respect the 12 `require()`s at `:393-425`) | **EASY–MEDIUM** — most fields are direct `KmClass` reads |
| `KFunctionDecl` | `name, returnType, typeParameters, valueParameters, extensionReceiver, contextParameters, isAbstract, visibility, location, jvmOwnerInternalName, isOperator` (+ `skippedParameterKinds`, `hasParameterClause` — leave defaulted) | trivial (respect the 5 name-collision `require()`s at `:210-227`) | **EASY** — metadata is cleaner than IR here |
| `KPropertyDecl` | `name, type, isMutable, isAbstract, visibility, location, jvmOwnerInternalName` | trivial | **EASY** |
| `KValueParam` | `name, type, hasDefault` | trivial | **EASY** — `KmValueParameter.declaresDefaultValue` |
| `KTypeParam` | `name, variance, upperBounds, isReified` | trivial | **EASY** |
| `KTypeRef` | `packageName, simpleName, typeArguments, isTypeParameterRef, isNullable, isValueClass, valueClassUnderlying, valueClassHasExtraSupertype` | trivial (invariant: `isTypeParameterRef == packageName.isEmpty()`, `:99`) | **MEDIUM** — type-param classifier is a numeric ID in metadata, not a name; needs a resolution scope stack; value-class fields need cross-class resolution |
| `KEnumEntry` | `name, hasBodyOverride` | trivial | **MEDIUM** — `hasBodyOverride` needs a bytecode nested-class scan |
| `KSealedSubclass` | `type, isObject, isTopLevel` | trivial | **EASY** — `KmClass.sealedSubclasses` is baked into metadata |
| `KSecondaryConstructor` | `params, location` | trivial | **EASY** — `KmClass.constructors.filter { it.isSecondary }` |
| `KTypeAliasDecl` | `name, target, typeParameterNames, location` | trivial | **EASY** — `KmTypeAlias` |
| `KSourceLocation` | `fileName, line` | trivial | **DEGRADED** — file from `SourceFile` attr, `line` → 0 (metadata carries no positions) |
| enums `KVariance` / `KDeclKind` / `KVisibility` | — | trivial | direct `KmVariance` / `KmClass.kind` / `KmVisibility` mapping |

**There is no clean factory surface** — `IrModuleExtractor` calls the public constructors directly (`KClassDecl(...)`, `KTypeRef(...)`, `KFunctionDecl(...)`). The new front-end does the same. Recommendation: give `kettle-metadata-frontend` its own internal builders that centralise the `init{}`-invariant handling (name-collision synthesis for receivers, the `isTypeParameterRef`/`packageName` coupling, the `require(!isOuterGeneric || isInner)` etc.), so the invariants are satisfied in one place rather than scattered.

---

## Q2 — `IrModuleExtractor` field-by-field: the front-end's spec

Every distinct fact `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` pulls from IR, and its metadata+bytecode source. Legend: **M** = `kotlin-metadata-jvm`, **A** = ASM `ClassNode`, **≈** = approximate, **✗** = unavailable.

### File level (`extractFile`, `:128-182`)

| IR fact (file:line) | Model field | v1.2 source |
|---------------------|-------------|-------------|
| `file.packageFqName` (`:129`) | `KFileDecl.packageName` | **M** package part of `KmClass.name` / class internal name (**A**) |
| `file.fileEntry.name` (`:160`) | `KFileDecl.fileName`, every `KSourceLocation.fileName` | **A** `ClassNode.sourceFile` (the `SourceFile` attribute — the `.kt` name) |
| `file.declarations` partition into `IrClass` / `IrSimpleFunction` / `IrProperty` / `IrTypeAlias` (`:134-150`) | which list an entry lands in | **M** — a `.class` with `@Metadata(kind=Class)` → class; `kind=FileFacade` → `KmPackage` (`.functions`/`.properties`/`.typeAliases`); `kind=MultiFileClassFacade`/`Part` for `@JvmMultifileClass`. Grouping *classes* back to their source file uses **A** `SourceFile`. **MEDIUM** — Kettle must enumerate the jar and bucket entries itself; there is no `IrFile` handed to it |
| `getFileClassInfo().facadeClassFqName` (`:182`) | `KFileDecl.jvmFacadeInternalName` | **M/A** — the FileFacade / MultiFileClassFacade class you are reading *is* the facade; its own name is the answer. `@file:JvmName` is already reflected in that class name |
| `functions.isNotEmpty() || properties.isNotEmpty()` gate on computing the facade name (`:157`) | (behavioural) | trivial |

### Class level (`extractClass`, `:184-366`)

| IR fact (file:line) | Model field | v1.2 source |
|---------------------|-------------|-------------|
| `irClass.kind` → `ANNOTATION_CLASS`/`ENUM_ENTRY` skip (`:215`) | (skip) | **M** `KmClass.kind` (has `ANNOTATION_CLASS`, `ENUM_ENTRY`, `COMPANION_OBJECT`, …) |
| `irClass.isValue` → skip class entirely (`:215`) | (skip) + `KClassDecl.isValueClass` | **M** `KmClass.isValue` |
| `irClass.kind.toKDeclKind()` (`:222, 559-582`) | `KClassDecl.kind` (`CLASS`/`INTERFACE`/`OBJECT`/`ENUM_CLASS`) | **M** `KmClass.kind` |
| `irClass.superTypes` partitioned by `isInterfaceType()` (`:217, 675`) | `superClass` (≤1) / `superInterfaces` | **M** `KmClass.supertypes: List<KmType>`; partition by resolving each classifier — either that class's own `@Metadata` kind, or **A** `ACC_INTERFACE`. Note: metadata *includes* `kotlin/Any`; filter it as the extractor does for interfaces (`:232`) |
| `irClass.typeParameters` → name, `variance`, `superTypes`→`upperBounds`, `isReified` (`:325, 591-597`) | `KClassDecl.typeParameters` | **M** `KmClass.typeParameters` (`.name`, `.id`, `.variance`, `.upperBounds`, `.isReified`) |
| `irClass.primaryConstructor.parameters` (Regular) → `toKValueParam` (`:235-240, 599-608`) | `primaryConstructorParams` | **M** `KmClass.constructors.first { !it.isSecondary }.valueParameters` (`.name`, `.type`, `.declaresDefaultValue`) |
| inner-class `$outer` `DispatchReceiver` param folded in as leading `KValueParam` (`:241-266`) | leading entry of `primaryConstructorParams` | **M** `KmClass.isInner` + enclosing class name → synthesize identically (`OUTER_BASE_NAME`, `:446-447`); the `$outer` param is *not* in metadata's ctor params (metadata models the source signature), exactly as it is not a `Regular` IR param |
| `IrConstructor` where `!isPrimary` → `KSecondaryConstructor` (`:275-284`) | `secondaryConstructors` | **M** `KmClass.constructors.filter { it.isSecondary }` (`.valueParameters`); `location` → `UNKNOWN` |
| `irClass.isInner && (parent as IrClass).typeParameters.isNotEmpty()` (`:288`) | `isOuterGeneric` | **M** `isInner` + resolve enclosing `KmClass.typeParameters` |
| `IrEnumEntry` list: `name`, `correspondingClass != null` (`:292-299`) | `enumEntries` (`KEnumEntry.name` / `.hasBodyOverride`) | **M** `KmClass.enumEntries: List<String>` (names). `hasBodyOverride` **≈ A** — an entry with a body compiles to a synthetic class `Enum$ENTRY`; scan nested classes. Per Decision A this only drives a diagnostic, so a false negative degrades identically to the mapper's existing path |
| `irClass.modality == SEALED` (`:308`) | `isSealed` | **M** `KmClass.modality == SEALED` |
| `irClass.sealedSubclasses` → `toKSealedSubclass` (type / `isObject` / `isTopLevel`) (`:309, 683-696`) | `sealedSubclasses` | **M** `KmClass.sealedSubclasses: List<ClassName>` — **baked into metadata by the Kotlin frontend, same as IR**. `isObject` = resolve each subclass's `KmClass.kind`; `isTopLevel` = ClassName has no `.`-nesting segment |
| member `IrSimpleFunction` filtered by `isEligibleMember()` (`:328-332, 525-529`) | `KClassDecl.functions` | **M** `KmClass.functions`. The four eligibility filters map as: `!isFakeOverride` — **free** (metadata lists only *declared* members, never inherited); `correspondingPropertySymbol == null` — **free** (accessors are in `KmClass.properties`); `!isSynthesizedDataClassMember` (`copy`/`componentN` always, `equals`/`hashCode`/`toString` when `GENERATED_DATA_CLASS_MEMBER`) — **≈** name heuristic: when `isData`, drop `copy`/`componentN` and drop `equals`/`hashCode`/`toString` (dropping a user override is harmless — Kettle re-synthesizes the Scala shape, and bodies are out of scope); `!isSynthesizedEnumMember` (`values`/`valueOf`/`entries`) — **≈** name filter |
| `extractFunction`: `name`, `returnType`, `typeParameters`, Regular params, `ExtensionReceiver` param → synthesized name, `Context` params, `modality==ABSTRACT`, `visibility`, `isOperator` (`:368-410`) | `KFunctionDecl` | **M** `KmFunction`: `.name`, `.returnType`, `.typeParameters`, `.valueParameters`, `.receiverParameterType` (**first-class field — cleaner than IR's `<this>` param-kind fishing**), `.contextReceiverTypes` / context parameters (Kotlin 2.x metadata), `.modality`, `.visibility`, `.isOperator`. Receiver *name* synthesized identically (`RECEIVER_BASE_NAME`, `:430-437`) since metadata carries no receiver name |
| `function.copy(jvmOwnerInternalName = classInternalName)` (`:332`); `classInternalName` = `$`-joined owner name (`:315-320`) | `KFunctionDecl.jvmOwnerInternalName` | **A/M** — the class's own JVM internal name; `$`-join for a one-level-nested class / companion, exactly as `:315-320`. Metadata's `KmFunction.signature` (JVM extension) additionally gives the **real erased descriptor and real (possibly mangled) method name** — a bonus IR never had directly |
| member `IrProperty` filtered (not enum-synthetic, not extension-receiver, not context-param) → `extractProperty` (`:339-344, 463-479, 499-510`) | `KClassDecl.properties` | **M** `KmClass.properties`: `.name`, `.returnType` (or first-non-null of getter return / backing-field type — metadata's `returnType` already is this), `.isVar`, `.modality`, `.visibility`; skip when `.receiverParameterType != null` or it declares context params. `KmProperty.getterSignature` gives the real `getX()` JVM name for runtime backing |
| nested `IrClass` recursion (`:352-355`) | `KClassDecl.nested` | **M** `KmClass.nestedClasses: List<String>` → load each sibling `.class`/`@Metadata` and recurse |
| `irClass.isCompanion` (`:356`) | `isCompanion` | **M** `KmClass.kind == COMPANION_OBJECT` (or enclosing `KmClass.companionObject == thisSimpleName`) |
| `irClass.isInner` (`:358`) | `isInner` | **M** `KmClass.isInner` |
| `modality ABSTRACT \|\| SEALED \|\| kind INTERFACE` (`:362`) | `isAbstract` | **M** `KmClass.modality` + `.kind` |
| `irClass.visibility` (`:363, 698-705`) | `visibility` | **M** `KmClass.visibility` (`PUBLIC`/`PROTECTED`/`INTERNAL`/`PRIVATE`/…) |
| `irClass.locationIn(file)` (`:363, 488-496`) | `location` | **≈** file from `SourceFile` attr (**A**); `line` → `0` (`KSourceLocation(fileName, 0)`, a legal value per `:9-10`). Diagnostics keep the file, lose the line |

### Type references (`IrType.toKTypeRef`, `:610-668`)

| IR fact (file:line) | Model field | v1.2 source |
|---------------------|-------------|-------------|
| classifier `is IrTypeParameterSymbol` → `KTypeRef.typeParameter(owner.name)` (`:611-613`) | `isTypeParameterRef` + `simpleName` | **M** `KmType.classifier is KmClassifier.TypeParameter(id)` — **metadata identifies type params by numeric `id`, not name**. The front-end must thread a resolution scope (class type params + enclosing method type params) mapping `id → name`. This is the one genuine bookkeeping difference from the IR path |
| class classifier → `classId.packageFqName` + `classId.relativeClassName` (dotted, nesting-aware) (`:615-627`) | `packageName` / `simpleName` | **M** `KmClassifier.Class(name)` where `name` is `kotlin/collections/List` (slash) with `.` for nesting → parse to package + relative name |
| `IrSimpleType.arguments` → `typeOrNull` (star projections dropped) (`:619-623`) | `typeArguments` (recursive) | **M** `KmType.arguments: List<KmTypeProjection>`; `KmTypeProjection.STAR` → drop |
| `isNullable()` (`:629`) | `isNullable` | **M** `KmType.isNullable` |
| `classSymbol.owner.isValue` (`:630`) | `isValueClass` | **M** resolve classifier → its `KmClass.isValue` (cross-class read) |
| value class's sole primary-ctor Regular param type (`:638-647`) | `valueClassUnderlying` | **M** resolve value class → `constructors.first{!isSecondary}.valueParameters.single().type` |
| `classSymbol.owner.superTypes.any { !isKotlinAny() }` (`:652-653, 664-668`) | `valueClassHasExtraSupertype` | **M** resolve value class → `supertypes` minus `kotlin/Any` non-empty |
| — (IR: Fir2Ir *expands* `typealias` at every use site, `:443-450`) | — | **DIVERGENCE / verify:** metadata **preserves** `typealias` references at use sites. `KmType.abbreviatedType` carries the alias; `KmType.classifier` is *already* the expansion. Using `.classifier` and ignoring `.abbreviatedType` reproduces the IR behaviour. **Flag for a probe** — confirm `.classifier` is fully expanded for chained aliases and alias-to-function-type |

### Top-level type aliases (`:139-148`)

| IR fact | Model field | v1.2 source |
|---------|-------------|-------------|
| `IrTypeAlias` where `visibility == PUBLIC` → `name`, `expandedType`, `typeParameters.map{name}`, `location` | `KTypeAliasDecl` | **M** `KmPackage.typeAliases` / `KmClass.typeAliases` (`KmTypeAlias`: `.name`, `.expandedType`, `.typeParameters`, `.visibility`) |

### Summary of gaps

| Kind | Facts affected | Mitigation |
|------|----------------|------------|
| **Degrade** | source line numbers (all `KSourceLocation.line`) | file-only diagnostics; `line = 0` |
| **Approximate (bytecode scan)** | enum-entry body override; data-class synthesized-member origin | nested-class presence; drop-by-name when `isData` |
| **Reconstruct** | "which source file" grouping of classes; type-parameter `id → name` | jar enumeration + `SourceFile` attr; a resolution-scope stack |
| **Verify** | typealias expansion at use sites | probe `KmType.classifier` vs `.abbreviatedType` on a real jar |
| **Bonus over IR** | extension receiver as a field; sealed inheritors baked in; real erased/mangled JVM signatures | use `KmFunction.signature` / `KmProperty.getterSignature` for runtime backing |

---

## Q3 — Runtime backing when the `.class` files are in a published dependency jar

### What the pass does today

`RuntimeBackingPass.run(rootDir)` (`kettle-tasty-emitter/.../classfile/RuntimeBackingPass.kt:27-197`) walks a directory, finds `*.kettle-backing` sidecars, and for each: resolves `rootDir.resolve(spec.rootInternalName + ".class")` (`:45`), patches it via ASM, writes it back, and deletes the sidecar. It **assumes the real Kotlin `.class` is present in `rootDir`** — in v1.0/v1.1 that is kotlinc's own fresh build output.

### The seven `RuntimeBackingKind`s and whether each mutates the dependency

`RuntimeBackingSpec.kt:45` — `CASE_CLASS, ENUM, MODULE_FACADE, PLAIN_ACCESSORS, DEFAULT_FORWARD, OPERATOR_ALIAS, CTOR_DEFAULT_FORWARD`.

| Kind | Target class today | Mutates the dependency jar? | v1.2 recommendation |
|------|--------------------|-----------------------------|---------------------|
| **`MODULE_FACADE`** | `<Root>$.class` / `<File>$package.class` — **Kettle-authored** (kotlinc never emits these; `Scala3TastyEmitter.writeTo:106-116` writes the placeholder, `ModuleFacadeRuntimeBacking` fills it). Forwards *into* real Kotlin methods by `INVOKESTATIC`/`INVOKEVIRTUAL`. | **No** — the class is Kettle's. It only *reads* the real host `.class` to verify descriptors (`RuntimeBackingPass.kt:148-152` passes a `host -> bytes` reader). | **Overlay jar** carries the Kettle-authored `$`/`$package` class. Host verification reads bytes from the dependency jar. **Zero dependency mutation.** |
| **`CTOR_DEFAULT_FORWARD`** | real root class — adds a reduced-arity `<init>` that `INVOKESPECIAL`s kotlinc's marker+mask `<init>` (`RuntimeBackingSpec.kt:35-43, 118-132`). | **Yes** today. | **Re-route (option b):** synthesize a companion `apply` overload on the **Kettle-authored `<Root>$.class`** that does `NEW`/`DUP`/`INVOKESPECIAL` the real marker+mask `<init>`. The companion is already Kettle's. Falls back to overlay-patched `<init>` only if a consumer needs `new Box(1)` syntax specifically. |
| **`OPERATOR_ALIAS`** | real root class for a *class member* operator (`:29-34`); Kettle-authored facade for an *object/companion* operator (`facadeForwarders`, `:728-746`). | **Yes** for the class-member case; no for the facade case. | **Re-route the class-member case:** emit a Kettle-authored Scala 3 `extension (v: Vec) def +(o: Vec)` in a Kettle-owned `$package` file, body-less `DEFDEF`, runtime-backed by a Kettle-authored class. Preserves `a + b` call syntax with **zero dependency mutation**. Fall back to overlay-patched `$plus` on the real class only if measurement shows the extension encoding loses fidelity. |
| **`DEFAULT_FORWARD`** | real root class for a *class member* method (`ALOAD_THIS`, `RuntimeBackingSpec.kt:454-467`); Kettle-authored facade for top-level / object / companion methods (`facadeForwarders`, `:703-721`). | **Yes** for the class-member case; no for the facade case. | Same as `OPERATOR_ALIAS`: re-route class-member defaults to a Kettle-authored extension/overload where possible; overlay otherwise. Facade cases already clean. |
| **`PLAIN_ACCESSORS`** | real root class — adds bare-name `value()` alongside kotlinc's `getValue()` (`RuntimeBackingSpec.kt:411-431`, FIDELITY-11). | **Yes.** A Scala `x.value` needs a `value()` method *on the real type*. | **Overlay jar** — patched copy of the real class. Cannot be re-routed (JVM resolves `INVOKEVIRTUAL Box.value` against `Box`). |
| **`CASE_CLASS`** | real root class **and** `<Root>$.class`. Adds Scala `Product` shape (`productElement`, `productArity`, `_1`…, `canEqual`, Scala-shaped `equals`/`hashCode`), `copy` overloads, `unapply` on companion. `unapply`/`apply` land on the Kettle-authored companion; the `Product` methods must be **instance methods on the real data class** (needed for `Mirror`-based `derives` at runtime and generic `Product` use). | **Yes** — the `Product` methods. | **Overlay jar** — patched copy of the real data class. `apply`/`unapply` stay on the Kettle-authored companion. |
| **`ENUM`** | real root class **and** `<Root>$.class`. Scala enum runtime members (`values`, `fromOrdinal`, `$ordinal`, `$name`). | **Yes** — some land on the real enum. | **Overlay jar** — patched copy. |

### Recommended mechanism: an overlay / shadow jar, ideally via a Gradle artifact transform

- **Kettle already has the bytes.** `kettle-consumer` reads the dependency jar for metadata + ASM; patching a copy costs one extra ASM round-trip.
- **Assembly:** for every sidecar, copy `spec.rootInternalName.class` (and each `Forwarder.hostInternalName` referenced) out of the jar into a work dir; drop the emitter's `.tasty` + carrier `.class` + Kettle-authored `$`/`$package` classes + sidecars into the same dir; run the **unchanged** `RuntimeBackingPass.run(workDir)`; jar the result as `kettle-<artifact>-<ver>.jar`.
- **Shadowing:** put the overlay jar **first** on the consumer's compile *and* runtime classpath. First-wins duplicate resolution means the patched `Box.class` shadows the original.
- **Cleanest delivery — a Gradle artifact transform** that consumes the real jar and *outputs the overlay in its place* (transform output replaces the input artifact in every resolved classpath, so ordering is automatic and there is no "declare it first" fragility). See Q4.
- **Correctness note:** the overlay only shadows within the consuming Scala project's classpaths; the published jar is never modified, and a Kotlin/Java module depending on the same coordinate elsewhere is unaffected.
- **`RuntimeBackingPass` code change: none.** The only new work is `kettle-consumer` assembling the work dir (copying the needed real classes in before calling the pass). `RuntimeBackingPass.kt:45` already resolves `rootInternalName` relative to the dir it is handed.

### Option (c) — point TASTY at the real synthetic/mangled method (v1.1 Phase 16/17 relevance)

Already the design for **value-class forwarders** (`Scala3DefDef.valueClassMangledHost`, `RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED`, `RuntimeBackingSpec.kt:285-298`): the Kettle-authored facade forwarder *resolves* kotlinc's real `foo-<hash>` method by scanning the real `.class` and calls it — **no mutation of the real class**. In v1.2 this gets *easier*: `KmFunction.signature` gives the mangled name directly, so the `.class` scan can become a metadata read. Extend the same "resolve, don't patch" approach to `$default` forwarders where the forwarder itself can live on a Kettle-authored class (facade / companion / extension). What genuinely cannot be re-routed: anything the JVM resolves by `INVOKEVIRTUAL`/`INVOKESPECIAL` *against the real type* — `PLAIN_ACCESSORS`, `CASE_CLASS` Product methods, `ENUM` members — those need the overlay.

---

## Q4 — Delivery-mechanism architecture

### The three options

| Option | Where it sits | Reads | Writes | Verdict |
|--------|---------------|-------|--------|---------|
| **A. Scala 3 compiler plugin** (`PluginPhase` before `typer`) | inside dotc | `ctx.settings.classpath` entries; scans for `@Metadata` | `.tasty` into a dir — but must then make it visible to the *same* compilation, and dotc's TASTY loader is initialised before plugin phases run | **Reject as primary.** Classpath injection mid-compilation is fragile; drags `kotlin-metadata-jvm` + ASM + tasty-core into the compiler process. Keep as a possible future convenience only. |
| **B. Standalone pre-compile step** (CLI / JavaExec) | a task before `compileScala` | the resolved dependency jar(s) as `@InputFiles` (raw bytes) | one overlay jar per input jar, into `build/kettle/` | **Good.** Mirrors the existing out-of-process `kettleAttachTasty` JavaExec pattern (`KettleGradlePlugin.kt:84-129`) that keeps tasty-core off the buildscript classpath. |
| **C. Gradle artifact transform** (wraps B) | Gradle dependency resolution | the resolved jar artifact | the overlay jar, *replacing* the artifact in the classpath | **Recommended.** Caching + classpath ordering + incremental-build interaction all come for free. |

### Recommended: `kettle-consumer-gradle-plugin` + artifact transform

```
consumer build.gradle.kts:
  plugins { scala; id("dev.kettle.consumer") }
  dependencies { implementation("io.arrow-kt:arrow-core:2.0.0") }   // a plain Kotlin jar

dev.kettle.consumer plugin does:
  1. registerTransform(KettleTastyTransform) {
        from.attribute(kettleProcessed, false)
        to.attribute(kettleProcessed, true)
        parameters { kettleVersion = <this plugin's version>; scalaBinaryVersion = "3" }
     }
  2. mark the scala compile classpath configuration to request kettleProcessed=true
  3. the transform, per artifact:
        - is this jar a Kotlin lib? (contains a class with @Metadata)  — if not, pass through unchanged
        - explode needed classes + run frontend→mapper→emitter→RuntimeBackingPass (out of process via JavaExec on kettle-consumer's own resolved classpath — tasty-core stays off the buildscript)
        - output: overlay jar (patched classes + .tasty + carrier .class + $-classes)
  4. Gradle substitutes the transform output for the original artifact on compileClasspath AND runtimeClasspath
```

### What it reads / writes / how scalac picks it up

- **Reads:** the transform input is a single resolved `File` (the jar). `ArtifactTransform` gets it via `@InputArtifact`. No `Configuration` plumbing in user code.
- **Writes:** into the transform's `TransformOutputs` — a jar containing `META-INF/`, the Kettle-authored `X$.class` / `X$package.class`, the attributed carrier `X.class` files, the `X.tasty` files, and the runtime-backing-patched copies of the real classes. Non-Kotlin jars are emitted unchanged (or not transformed at all).
- **scalac pickup:** the transformed jar *is* the classpath entry scalac sees. Scala 3 auto-loads `.tasty` from any classpath jar that has a TASTY-attributed `.class` sibling (`TastyAttributionPass.kt:11-14` — the same 02-01 ground truth the compiler-plugin path relies on). No `-Ytasty` flags, no extra settings.

### Caching model

- **Gradle artifact transforms are cached keyed on `hash(input artifact) + hash(transform parameters)`.** Set `parameters { kettleVersion; scalaBinaryVersion; configHash }`. A published jar is immutable → the cache entry is valid forever until Kettle is upgraded. Result: **generate once per `(jar, kettle-version)`**, exactly as asked, with no bespoke cache code.
- For the standalone-CLI fallback (non-Gradle): `~/.kettle/cache/<sha256(jar)>-<kettleVersion>/overlay.jar`, skip if present.

### Incremental compilation

- The overlay jar is an ordinary binary classpath entry. Zinc/scalac treat it as an unchanging library dependency → **no re-typecheck churn** on normal edits.
- A Kettle version bump changes the transform parameter hash → the overlay jar's content hash changes → Zinc invalidates downstream — correct and expected, matching how the compiler-plugin path treats a `.tasty` as a whole-file artifact (no sub-file incrementality anywhere in Kettle).

---

## Q5 — Module structure

### Constraints

- `checkModelPurity` (`kettle-model/build.gradle.kts:20-59`) forbids `kotlin-compiler`, `scala3-`, `scala-library`, `tasty-`, `kctfork` on `kettle-model`'s classpaths. It does **not** name `kotlin-metadata-jvm` or `asm` — but the fix is not to relax it; the front-end is a *separate* module.
- `kotlin-metadata-jvm` (`org.jetbrains.kotlin:kotlin-metadata-jvm`) is a **standalone library**, not the compiler. Depending on it does not pull in kotlinc.
- `kettle-mapper` depends only on `kettle-model` (`kettle-mapper/build.gradle.kts:12`). `kettle-tasty-emitter` depends on `kettle-model` + tasty-core + tasty-query + asm (`kettle-tasty-emitter/build.gradle.kts:28-31`). Both stay as-is.
- Do **not** extend `kettle-compiler-plugin` — it has `compileOnly("org.jetbrains.kotlin:kotlin-compiler")` (`:42`) and its identity is the kotlinc SPI. The front-end must run with zero kotlinc.

### Proposed module graph

```
kettle-model              (pure; UNCHANGED)
│
├── kettle-mapper                    (UNCHANGED)
│     └── kettle-tasty-emitter       (UNCHANGED — owns RuntimeBackingPass, reused)
│
├── kettle-metadata-frontend   ◄── NEW
│     deps: kettle-model, org.jetbrains.kotlin:kotlin-metadata-jvm,
│           org.ow2.asm:asm, org.ow2.asm:asm-tree
│     no kotlinc, no dotc, no Scala
│     public API: MetadataModuleExtractor.extract(source): KModule
│
├── kettle-consumer            ◄── NEW
│     deps: kettle-metadata-frontend, kettle-mapper, kettle-tasty-emitter
│     the orchestrator: frontend → mapper → Scala3TastyEmitter.writeTo →
│       assemble work dir (copy real classes from jar) → RuntimeBackingPass.run →
│       jar the overlay
│     ships a main() for JavaExec / a CLI
│
├── kettle-consumer-gradle-plugin  ◄── NEW
│     deps: kettle-model (coordinates only), Gradle API
│     references kettle-consumer by Maven coordinate (like kettle-gradle-plugin
│       references kettle-compiler-plugin / kettle-tasty-emitter — KettleGradlePlugin.kt:100-107)
│     registers the artifact transform; wires the transformed classpath into Scala compile tasks
│
├── kettle-compiler-plugin           (UNCHANGED)
├── kettle-gradle-plugin             (UNCHANGED)
└── kettle-testkit                   (extended: "plain jar → overlay → scalac → JVM" harness)
```

`settings.gradle.kts` gains `kettle-metadata-frontend`, `kettle-consumer`, `kettle-consumer-gradle-plugin`.

### Purity guard for the new front-end

Add a symmetric `checkFrontendPurity` to `kettle-metadata-frontend/build.gradle.kts` forbidding `kotlin-compiler`, `kotlin-scripting`, `scala3-`, `tasty-`, `dotty` — the guarantee that the front-end stays compiler-free is the entire architectural point, and it should be mechanically enforced exactly as `checkModelPurity` is.

### Why not fewer modules

- `kettle-metadata-frontend` must be usable **without** the emitter's tasty-core / tasty-query deps (a pure `KModule` producer, testable in isolation against golden `KModule` trees) — mirrors how `IrModuleExtractor` lives in its own package with only `kettle-model` on the model side.
- `kettle-consumer` is where tasty-core enters (via `kettle-tasty-emitter`), so it must be downstream of the frontend.
- `kettle-consumer-gradle-plugin` must stay Gradle-API-only and reference `kettle-consumer` by coordinate — the same anti-pattern-3 boundary (`KettlePluginCoordinates.kt:5-11`, `KettleGradlePlugin.kt:74-77`) that keeps `kettle-gradle-plugin` from an in-build dependency on `kettle-compiler-plugin`.

---

## Q6 — Suggested build order (observable outcome per phase)

Foundation → progressive construct coverage → delivery → real-jar validation. ~6 phases; 3-5 could be compressed.

### Phase 1 — Metadata-reader foundation + first end-to-end vertical slice
**Delivers:** `kettle-metadata-frontend` module (+ `checkFrontendPurity`); `KotlinClassMetadata.readLenient` on a single plain `.class` (kind=Class); the type-parameter `id → name` resolution scope; jar/dir enumeration; `SourceFile` via ASM. Produce a `KClassDecl` for the simplest shape (plain class, no generics, a few methods/properties), run it straight through `kettle-mapper` + `Scala3TastyEmitter`, and add a `kettle-testkit` flow: compile a tiny Kotlin lib **without** the Kettle plugin, hand the raw jar to the front-end, assert a real scalac resolves the emitted TASTY.
**Observable outcome:** `class Point(val x: Int, val y: Int)` published plain → a Scala 3 program does `new Point(1, 2).x` and *runs* on both Scala legs, via consumer-generated TASTY.

### Phase 2 — Core declaration surface parity
**Delivers:** file facades (`KmPackage` → top-level funcs/props + `$package`), objects / companion objects, interfaces + inheritance (supertype interface/class partition via `ACC_INTERFACE` or referenced-class metadata), declaration-site generics + variance + bounds, static nested classes.
**Observable outcome:** the v1.0 core surface *minus* data/enum/sealed/extension resolves and executes from a plain jar on both legs (plain classes, generics-with-variance, objects, top-level defs/properties).

### Phase 3 — Data classes, enums, sealed hierarchies + overlay-jar runtime backing
**Delivers:** `KmClass.isData` / `enumEntries` / `sealedSubclasses` → `KClassDecl`; the `isSynthesizedDataClassMember` / `isSynthesizedEnumMember` name approximation; `hasBodyOverride` bytecode scan; `kettle-consumer` wiring of `RuntimeBackingPass` — copy the sidecar-referenced real classes out of the jar into a work dir, patch, re-jar; overlay-jar classpath shadowing proven.
**Observable outcome:** a plain-published `data class` / `enum class` / `sealed` hierarchy supports `apply` / `unapply` / `copy`, exhaustive `match`, and `Mirror`-based `derives` from a Scala consumer, real-JVM-executed.

### Phase 4 — Extension functions + context parameters + remaining v1.0 fidelity
**Delivers:** `KmFunction.receiverParameterType` → `KFunctionDecl.extensionReceiver`; context parameters → `contextParameters`; operator aliases (`isOperator`) routed to Kettle-authored Scala-3 `extension` operators to avoid dependency mutation.
**Observable outcome:** dot-syntax extension methods + `using`-clause context params + `a + b` operator syntax, all from a plain jar, on both legs.

### Phase 5 — Delivery mechanism: `kettle-consumer-gradle-plugin` + artifact transform + caching
**Delivers:** the `dev.kettle.consumer` Gradle plugin; the artifact transform keyed on `(jar hash, kettle version, scalaBinaryVersion)`; out-of-process invocation of `kettle-consumer` via JavaExec; classpath wiring into `compileScala`/`compileScala3`.
**Observable outcome:** a consumer adds `id("dev.kettle.consumer")` + a normal `implementation("<kotlin lib>")` and scalac transparently typechecks against generated TASTY with **no manual step**; the second build is a cache hit (transform not re-run).

### Phase 6 — Arrow-as-a-plain-jar validation + v1.1 fidelity reach
**Delivers:** consume the real published `io.arrow-kt:arrow-core` jar (no Kettle in its build) through the full pipeline; port `examples/arrow-showcase` to the consumer path; measure v1.1-surface coverage — value classes (`KmClass.isValue` + `KmFunction.signature` mangled names), default arguments (`declaresDefaultValue` + `$default`), typealiases, interface delegation, inner classes — and ship what clears the rung-3 bar, refusing the rest with located (file-level) diagnostics.
**Observable outcome:** the milestone acceptance bar — a real Scala 3 program using Arrow's `Either` / `Option` / `Ior` / extension functions, compiled and executed on both Scala legs, against TASTY generated purely from Arrow's published artifact with no cooperation from Arrow's build.

### Ordering rationale

- **Foundation before coverage** (1 before 2-4): the `id → name` scope, jar enumeration, and the testkit "plain jar in, scalac out" loop must exist before any construct is worth adding.
- **Data/enum/sealed pulled forward to Phase 3** because they are the first constructs that force the overlay-jar assembly — the single riskiest new integration point — and it is better to hit it early with well-understood shapes than late with Arrow.
- **Delivery (Phase 5) after the pipeline works headless** (1-4): the artifact transform is a thin wrapper; debugging it on top of a broken pipeline would conflate two failure domains. `kettle-consumer` runs from a plain `main()` / testkit until Phase 5.
- **Arrow last** (Phase 6) — same discipline as v1.0 Phase 8 / v1.1 Phase 18: the real-library pass is the falsifiable gate, run once against a stable pipeline, not a moving target.
- **v1.1 "refuse more, ship less" precedent** (`PROJECT.md:235-239`) applies throughout: metadata's missing line numbers and any construct whose metadata shape is ambiguous should be refused with a located (file-level) diagnostic rather than guessed.

---

## Architectural Patterns

### Pattern 1: Front-end swap at a pure-data seam
**What:** a second producer of the same `kettle-model` `KModule` tree, feeding an unchanged mapper + emitter.
**When to use:** the model is provably free of producer-specific types (verified: `checkModelPurity` + zero non-`dev.kettle` imports in `kettle-mapper/src/main`).
**Trade-offs:** the new producer must satisfy every `init{}` invariant by hand (no shared builder), and must replicate *documentary* behaviours the model does not enforce (receiver-name synthesis, `$outer` folding, synthesized-member filtering).

### Pattern 2: Overlay jar for runtime backing you cannot apply in place
**What:** patch copies of the dependency's `.class` files, emit them in a Kettle-owned artifact, and shadow the originals by classpath order (cleanest: an artifact transform that replaces the artifact).
**When to use:** the JVM resolves a needed method against the real type (`PLAIN_ACCESSORS`, `CASE_CLASS` Product methods, `ENUM` members).
**Trade-offs:** the overlay must be on both compile and runtime classpath, first; a transform makes ordering automatic but adds a Gradle-version floor.

### Pattern 3: Resolve-don't-patch for forwarders that can live on a Kettle-owned class
**What:** put the forwarder on a Kettle-authored facade / companion / Scala-3 `extension`, and have it *resolve* the real (possibly mangled) target method rather than mutating the real class.
**When to use:** `MODULE_FACADE`, value-class mangled forwarders (already the design — `RuntimeBackingSpec.kt:285-298`), and re-routable `DEFAULT_FORWARD` / `OPERATOR_ALIAS` / `CTOR_DEFAULT_FORWARD` cases.
**Trade-offs:** some call syntaxes (`new Box(1)`, `a + b`) may need measurement to confirm the Kettle-owned encoding is fidelity-equivalent.

### Pattern 4: Out-of-process invocation to keep tasty-core off the buildscript
**What:** the Gradle plugin shells out to `kettle-consumer` via `JavaExec` on its own resolved configuration — exactly `KettleGradlePlugin.kt:84-129`'s existing `kettleAttachTasty` approach.
**When to use:** any time Gradle-side code would otherwise need `tasty-core` / `scala3-library` / `kotlin-metadata-jvm` on the buildscript classpath.

---

## Anti-Patterns

### Anti-Pattern 1: Adding `kotlin-metadata-jvm` or ASM to `kettle-model` or `kettle-mapper`
**What people do:** reach for a metadata type in the model "just for the front-end".
**Why it's wrong:** breaks the seam that makes the front-end swap possible; `checkModelPurity` will fail the build, and `kettle-mapper` would stop being provably agnostic.
**Do this instead:** all new dependencies live in `kettle-metadata-frontend`; the model gains at most new *plain* fields (the established additive-defaulted-field pattern).

### Anti-Pattern 2: A scalac compiler plugin as the primary delivery mechanism
**What people do:** "symmetry with the kotlinc plugin" → build a dotc `PluginPhase`.
**Why it's wrong:** dotc's TASTY/classpath loader is initialised before plugin phases; injecting new TASTY mid-compilation is fragile, and it drags `kotlin-metadata-jvm` + ASM + tasty-core into the compiler process.
**Do this instead:** a standalone pre-step wrapped in a Gradle artifact transform; keep a scalac plugin as an optional future convenience only.

### Anti-Pattern 3: Mutating the resolved dependency jar in the Gradle cache
**What people do:** patch `~/.gradle/caches/.../arrow-core-2.0.0.jar` in place.
**Why it's wrong:** corrupts the shared cache for every other project and every non-Scala consumer; non-reproducible.
**Do this instead:** an artifact transform outputs a *new* jar; Gradle substitutes it only within the resolving project's classpaths.

### Anti-Pattern 4: Guessing a metadata shape from training data
**What people do:** assume a `Km*` field exists / has a given meaning.
**Why it's wrong:** the project's founding discipline is "measured, not assumed" (`PROJECT.md:216-221`); `kotlin-metadata-jvm`'s API has moved (`kotlin.metadata.*` package, `readStrict`/`readLenient` split).
**Do this instead:** a probe test against a real Arrow jar (and the pinned Kotlin 2.4.0's own `kotlin-metadata-jvm`) precedes each construct's implementation — the v1.0/v1.1 `*GroundTruthTest` pattern.

---

## Integration Points

### Internal boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| `kettle-metadata-frontend` → `kettle-model` | constructs `KModule` via public constructors | must satisfy all `init{}` invariants; recommend internal builders |
| `kettle-metadata-frontend` ↔ `kotlin-metadata-jvm` | `KotlinClassMetadata.readLenient(metadataAnnotation)` on `@Metadata` bytes extracted via ASM (no reflection — the jar is not on the runtime classpath) | `readLenient` (not `readStrict`) for forward-compat with newer metadata versions |
| `kettle-consumer` → `kettle-mapper` / `kettle-tasty-emitter` | `KotlinToScala3Mapper().map(module)` then `Scala3TastyEmitter().writeTo(unit, outDir, createRootClassFile)` — identical to `KettleTastyPipeline.run` (`KettleTastyPipeline.kt:42-63`) minus the `MessageCollector` | reuse `MappedUnit.kettleMustCreateRootClassFile` verbatim |
| `kettle-consumer` → `RuntimeBackingPass` | `RuntimeBackingPass.run(workDir)` — **unchanged** — after copying every sidecar-referenced real `.class` from the jar into `workDir` | `RuntimeBackingPass.kt:45` resolves `rootInternalName` relative to the dir it is handed |
| `kettle-consumer-gradle-plugin` → `kettle-consumer` | Maven coordinate + `JavaExec` (anti-pattern-3 boundary) | mirrors `KettleGradlePlugin.kt:100-107` |
| artifact transform → scalac | outputs the overlay jar; Gradle substitutes it on `compileClasspath` + `runtimeClasspath` | Scala 3 auto-loads `.tasty` from a TASTY-attributed classpath jar (02-01 ground truth, `TastyAttributionPass.kt:11-14`) |

### External services / libraries

| Library | Integration | Notes |
|---------|-------------|-------|
| `org.jetbrains.kotlin:kotlin-metadata-jvm` | `KotlinClassMetadata` / `KmClass` / `KmPackage` / `KmFunction` / `KmProperty` / `KmType` / `KmTypeAlias` | **NOT** `kotlin-compiler`; standalone. Pin to the Kotlin version already in `gradle.properties` (2.4.0) for metadata-version alignment with Arrow's likely producer version — but read with `readLenient`. |
| `org.ow2.asm:asm` + `asm-tree` | `SourceFile` attribute, `ACC_INTERFACE`, synthetic-method existence, `@Metadata` extraction from `.class` bytes | already a Kettle dependency (`kettle-tasty-emitter/build.gradle.kts:31`) |
| Gradle artifact transforms | `TransformAction<Parameters>` + `registerTransform` | caching keyed on input-artifact hash + parameter hash; Gradle 7+ |

---

## Confidence Assessment

| Area | Confidence | Basis |
|------|------------|-------|
| `kettle-model` agnosticism | **HIGH** | read in full; `checkModelPurity` mechanical; zero non-`dev.kettle` imports in `kettle-mapper/src/main` |
| `IrModuleExtractor` fact inventory | **HIGH** | read in full (706 lines), every fact cited by line |
| Metadata field availability | **MEDIUM** | official metadata-jvm docs + the extractor's own measured notes; not yet probed against a real Arrow jar. Type-alias expansion and context-parameter metadata shape flagged for a probe |
| Runtime-backing / overlay-jar solution | **MEDIUM-HIGH** | `RuntimeBackingPass` / `RuntimeBackingSpec` read; the "resolve don't patch" precedent already exists for value classes; the overlay-jar re-routing of `CTOR_DEFAULT_FORWARD` / `OPERATOR_ALIAS` needs a fidelity measurement |
| Delivery via artifact transform | **MEDIUM** | Gradle transform semantics are well-documented; not prototyped here; the scalac-plugin rejection is reasoned, not measured |
| Module graph | **HIGH** | follows the existing `kettle-*` boundaries and anti-pattern-3 exactly; `checkModelPurity` demonstrably unaffected |
| Phase order | **MEDIUM** | mirrors v1.0/v1.1 precedent (foundation → coverage → real library last); phase count is an estimate |

## Gaps to resolve during planning

- **Probe `KmType.classifier` vs `.abbreviatedType`** on a real jar with chained typealiases and alias-to-function-type — confirm the front-end can reproduce IR's transparent expansion.
- **Confirm context-parameter representation** in Kotlin 2.4.0 metadata (`contextReceiverTypes` vs a named context-parameter list) — the extractor reads `IrParameterKind.Context` with real names (`IrModuleExtractor.kt:380-386`); metadata may only carry types.
- **Measure the `CTOR_DEFAULT_FORWARD` / `OPERATOR_ALIAS` re-route** (companion `apply` / Scala-3 `extension`) against the current in-place-patch encoding — is `new Box(1)` / `a + b` fidelity preserved?
- **Enumerate which real classes a sidecar transitively references** so `kettle-consumer` copies the right set into the work dir (`spec.rootInternalName` + every `Forwarder.hostInternalName` + `parentInternalName` for PermittedSubclasses patching, `RuntimeBackingPass.kt:168-181`).
- **Gradle version floor** for the artifact-transform API and Scala-plugin classpath attribute wiring.

## Sources

- Kettle v1.0/v1.1 source, read directly 2026-09-04:
  - `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`, `.../UnsupportedFeature.kt`, `.../KSourceLocation.kt`, `.../scala3/Scala3Tree.kt`, `.../KettlePluginCoordinates.kt`
  - `kettle-model/build.gradle.kts` (`checkModelPurity`), `kettle-mapper/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`, `kettle-compiler-plugin/build.gradle.kts`, `kettle-gradle-plugin/build.gradle.kts`, `settings.gradle.kts`
  - `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (full), `.../KettleTastyPipeline.kt`, `.../KettleIrGenerationExtension.kt`
  - `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (partial), `.../Scala3TypeMapping.kt` (partial); import audit of all `kettle-mapper/src/main`
  - `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt`, `.../classfile/RuntimeBackingSpec.kt` (lines 1-903), `.../classfile/RuntimeBackingPass.kt`, `.../classfile/TastyAttributionPass.kt`, `.../classfile/TastyAttributionMain.kt`
  - `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt`
- `.planning/PROJECT.md` (v1.2 Current Milestone, Constraints, Key Decisions), `.planning/MILESTONES.md`, `.planning/milestones/v1.1-research/ARCHITECTURE.md`
- Kotlin official docs — `kotlin-metadata-jvm` (`https://kotlinlang.org/docs/metadata-jvm.html`): `KotlinClassMetadata.readStrict`/`readLenient`, `kmClass`/`kmPackage`, `KmClass`/`KmFunction`/`KmProperty`/`KmType`/`KmClassifier`, extracting `@Metadata` from bytecode via ASM (via Context7, `/websites/kotlinlang`)

---
*Architecture research for: Kettle v1.2 Consumer-Side TASTY Generation*
*Researched: 2026-09-04*
