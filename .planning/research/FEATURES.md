# Feature Research

**Domain:** Consumer-side / post-hoc Scala 3 TASTY generation from a compiled, *plain* Kotlin JVM artifact (`.class` + Kotlin `@Metadata`, read via `kotlin-metadata-jvm` + ASM) — Kettle v1.2 "Consumer-Side TASTY Generation"
**Researched:** 2026-09-04
**Confidence:** HIGH for what Kotlin `@Metadata` carries (confirmed against the current `kotlin-metadata-jvm` API reference) and for the "reuse `kettle-mapper`/`kettle-tasty-emitter` unchanged" leverage (confirmed against `kettle-model` source). MEDIUM for the exact bytecode-ABI edges under kotlinc *version skew* (not re-measured across multiple kotlinc majors) and for the delivery/overlay mechanics (design, not prototyped). MEDIUM that `KmFunction.contextParameters` is populated for jars compiled by older kotlinc (context params stabilized ~2.2; older jars carry `contextReceiverTypes`).

---

## The one-paragraph finding

**Kotlin `@Metadata` is a declaration-surface serialization format — it exists precisely to let post-hoc tools reconstruct a Kotlin API without the compiler.** Almost every v1.0/v1.1 construct is *fully recoverable* from metadata + bytecode, because Kettle's IR front-end already throws away everything metadata also lacks (expression-level bodies) via the Phase-7 "body-less `DEFDEF` + dispatch to real kotlinc bytecode" strategy — and in the consumer path that bytecode is *literally the runtime dependency the consumer already resolved*, so the dispatch targets exist for free. The genuinely new work is not per-construct fidelity; it is three pieces of shared infrastructure: (1) a **classpath-wide classifier resolver** (the compiler gave the IR front-end resolved types; metadata gives you `ClassName` strings you must resolve yourself, e.g. to partition `supertypes` into class-vs-interface), (2) a **`.class` overlay emitter** for the runtime-backing pass (it can no longer patch the upstream `.class` files in place — the jar is immutable), and (3) **version-skew tolerance** (the plugin path only ever meets one kotlinc; the consumer path must ingest a jar built by *any* kotlinc and degrade to skip-with-warning, never crash).

---

## Reachability table — every v1.0 + v1.1 construct

**Legend for the verdict column:**

- **RECOVERABLE** — the new front-end can populate the exact `kettle-model` fields the (unchanged) mapper reads, from metadata and/or a straightforward ASM bytecode read. `kettle-mapper` + `kettle-tasty-emitter` behave identically to the plugin path.
- **RECOVERABLE\*** — recoverable, but *only* once the shared classpath resolver (infra item 1) exists. No per-construct research risk.
- **PARTIAL** — recoverable with a measurable loss or extra effort; the loss is cosmetic or already-diagnosed-only in v1.0/v1.1.
- **NOT RECOVERABLE** — needs information only the compiler frontend has. (Spoiler: exactly one item, and it is diagnostic cosmetics.)

### v1.0 core surface

| # | Construct (req) | Verdict | Metadata source | Bytecode (ASM) needed for | `kettle-model` field(s) to fill | Notes / dependency on existing modules |
|---|---|---|---|---|---|---|
| 1 | `class`/`interface` + inheritance (TYPE-02) | RECOVERABLE\* | `KotlinClassMetadata.Class` → `KmClass.kind`, `.supertypes`, `.visibility`, `.modality` | nothing (supertype names are in metadata) | `KClassDecl.kind`, `.superClass`, `.superInterfaces`, `.isAbstract`, `.visibility` | Partitioning `supertypes` into `superClass` vs `superInterfaces` needs the classifier resolver (resolve each `ClassName` → its `KmClass.kind`). IR did this with `IrType.isInterface()`. Mapper/emitter unchanged. |
| 2 | Generics + `in`/`out` variance (TYPE-03) | RECOVERABLE | `KmTypeParameter.variance` (declaration-site), `KmTypeProjection.variance` (use-site), `KmType.arguments` | nothing | `KTypeParam.variance`, `KTypeRef.typeArguments` | **Lossless** — metadata carries declaration-site variance verbatim. This is *strictly better* than reading a Java `.class` (which only has use-site wildcards). |
| 3 | Top-level functions/properties (TYPE-04) | RECOVERABLE | `KotlinClassMetadata.FileFacade` → `KmPackage.functions/properties`; `MultiFileClassFacade`/`MultiFileClassPart` handled explicitly by the API | facade class name (or read `@JvmName`/multifile facade name from JVM extensions) | `KFileDecl.topLevelFunctions/Properties`, `.jvmFacadeInternalName` | Cleaner than IR: the metadata API *tells you* the file-facade kind. `jvmFacadeInternalName` is just the `.class` you're reading (or the multifile facade name from `KmPackageExtension`). |
| 4 | `object` / companion `object` (TYPE-05) | RECOVERABLE\* | `KmClass.kind == OBJECT`/`COMPANION_OBJECT`, `KmClass.companionObject` (name) | `INSTANCE` / `Companion` / `MODULE$` field descriptors; facade class shape | `KClassDecl.isCompanion`, `.nested` containment | Companion-linkage is containment in the model (no back-pointer), same as IR. Runtime-backing facade (`MODULE$`) goes to the **overlay** (infra item 2), not into the upstream jar. |
| 5 | `data class` (DATA-01) | RECOVERABLE | `KmClass.isData`, primary `KmConstructor.valueParameters` | `componentN()`, `copy(...)`, `copy$default(...)` method signatures | `KClassDecl.isData`, `.primaryConstructorParams` | `CaseClassSynthesis` in the mapper is unchanged. `copy$default` read is the same read Phase 14 (DEFARG-01) already does. |
| 6 | `enum class` (DATA-02) | RECOVERABLE | `KmClass.kind == ENUM_CLASS`, `KmClass.kmEnumEntries` (names) | enum `$VALUES`/`values()`/`valueOf` present by construction | `KClassDecl.enumEntries` (`KEnumEntry.name`) | See #7 for the body-override sub-case. |
| 6a | Enum entry with class body (`KEnumEntry.hasBodyOverride`) | PARTIAL | entry present in `kmEnumEntries`; a body-override entry also appears as a synthetic nested class / `kind == ENUM_ENTRY` | detect the synthetic `Enum$Entry` nested class | `KEnumEntry.hasBodyOverride` | v1.0 (04-02 Decision A) only *diagnoses* this and emits a plain companion `val` anyway, so the PARTIAL detection loss changes nothing observable. Carried-forward known tech-debt (parameterized enum cases typecheck-only) is unchanged. |
| 7 | `sealed class`/`interface` (SEALED-01/02/03) | RECOVERABLE\* | `KmClass.sealedSubclasses: List<ClassName>` — **this is exactly the Kotlin frontend's own computed inheritor list**, identical to `IrClass.sealedSubclasses` | `PermittedSubclasses` attr not needed (Kettle patches it into the overlay itself, FIDELITY-12) | `KClassDecl.isSealed`, `.sealedSubclasses` (`KSealedSubclass.type/isObject/isTopLevel`) | Per-subclass `isObject`/`isTopLevel` need the resolver: resolve each subclass `ClassName` → `KmClass.kind == OBJECT`, and nesting from the name shape (`Outer.Inner`). This is the single best-matched field between the two front-ends. |
| 8 | Extension functions (`fun T.f()`) (EXT-01/02) | RECOVERABLE | `KmFunction.receiverParameterType: KmType?` | facade/owner internal name for the forwarder | `KFunctionDecl.extensionReceiver` (folded as leading `KValueParam`, same as IR) | Receiver-name synthesis identical to the IR path. SIP-54 cross-file same-name resolution is an emitter concern, untouched. |
| 9 | Method bodies (`if`/call control flow) (BODY-01) | RECOVERABLE — **and this is the key insight** | signatures only (as always) | nothing extra | body-less `Scala3DefDef` (unchanged) | Phase 7's strategy *still works and is more natural here*: the consumer already has the real kotlinc `.class` on its runtime classpath (it's the dependency!), so `DEFDEF` typechecking + real-bytecode runtime dispatch needs **zero** new work. No expression→TASTY translator. |
| 10 | `when`-over-sealed-hierarchy (BODY-02) | RECOVERABLE | rides #7 + `Mirror` shape | nothing | n/a (consumer-side Scala construct) | Exhaustiveness is produced by the emitter's `@Child` encoding, which rides #7. |

### v1.0 Phase 10 (context parameters, Mirror)

| # | Construct (req) | Verdict | Metadata source | Bytecode needed for | `kettle-model` field(s) | Notes |
|---|---|---|---|---|---|---|
| 11 | Context parameters → `using` clause (CTXREC-01) | RECOVERABLE (MEDIUM confidence on old jars) | `KmFunction.contextParameters: List<KmValueParameter>` — **with names and types** (confirmed in current API) | descriptor confirms leading position | `KFunctionDecl.contextParameters` | Names are needed for CTXREC-01's `using` encoding — metadata has them. Risk: a jar compiled by kotlinc < ~2.2 carries the older `KmFunction.contextReceiverTypes` (unnamed) instead — front-end should read both and synthesize names for the legacy form. |
| 12 | `Mirror` derivation (MIRROR-01) | RECOVERABLE | rides #5/#7 (case/sealed shape) | nothing | n/a — **zero production code** (Scala 3's typer synthesizes it from the emitted symbol shape) | Same zero-code outcome as v1.0, for the same reason. |

### v1.1 Extended Fidelity surface

| # | Construct (req) | Verdict | Metadata source | Bytecode (ASM) needed for | `kettle-model` field(s) | Notes / reuse |
|---|---|---|---|---|---|---|
| 13 | Named arguments (FIDELITY-01a) | RECOVERABLE | `KmValueParameter.name` (Kotlin source names) | — | `KValueParam.name` | Metadata names are authoritative — better than scraping `MethodParameters`/`LocalVariableTable` from bytecode (often stripped). Watch `hasNonStableParameterNames`. Zero mapper code (Scala reads TASTY param names). |
| 14 | Operator overloading (FIDELITY-02) | RECOVERABLE | `KmFunction.isOperator` flag | plain method name confirmed unchanged (as v1.1 measured) | `KFunctionDecl.isOperator`, `.hasParameterClause` | `OPERATOR_ALIAS` runtime-backing spec unchanged; the alias `.class` goes to the **overlay**. |
| 15 | Nullable types (`T?`) (FIDELITY-03) | RECOVERABLE | `KmType.isNullable` — **per type position, lossless** | — | `KTypeRef.isNullable` | The question flags this specifically: **yes, `isNullable` is a first-class metadata attribute.** Nullable-primitive boxing (`Int?` → `java.lang.Integer`) rides `isNullable` + primitive classifier, exactly as `Scala3TypeMapping.NULLABLE_PRIMITIVE_BOXES` already does. |
| 16 | Delegated properties (`by lazy`, custom) (FIDELITY-04) | RECOVERABLE | `KmProperty` (`IS_DELEGATED` flag / `hasDelegate`); `getterSignature`/`setterSignature` in JVM extensions | the real `getX()`/`setX()` are named in metadata; `x$delegate` field discoverable via `syntheticMethodForDelegate` or a bytecode scan | `KPropertyDecl.name/type/isMutable`, `jvmOwnerInternalName` | Matches v1.1's `PlainAccessorRuntimeBacking` "call the real getter/setter" fallback — the signatures are handed to you by metadata. |
| 17 | Companion factory (`companion object { operator fun invoke }`) (FIDELITY-05) | RECOVERABLE | rides #14 on a companion member | companion `INSTANCE`/field | — | Not a distinct mechanism (it's #14 applied to a companion member), same as v1.1. |
| 18 | `internal` visibility exclusion (FIDELITY-06) | RECOVERABLE — **easier than IR** | `KmClass/KmFunction/KmProperty.visibility == INTERNAL` | — | filter before building `KClassDecl` | Metadata visibility is precise; no name-mangling guesswork. Same "filter to PUBLIC (+ PROTECTED where relevant)" rule the mapper already enforces. |
| 19 | Function literals with receiver (FUTURE-07) | RECOVERABLE | function type = `kotlin/FunctionN` classifier + `@kotlin.ExtensionFunctionType` annotation on the `KmType` | — | `KTypeRef` for the function type | Erasure to `kotlin.jvm.functions.FunctionN` is identical; the `@ExtensionFunctionType` marker is in metadata if the receiver-ness ever needs distinguishing (it currently doesn't — folded to leading positional param). |
| 20 | Callable/property refs as a function type (FUTURE-10) | RECOVERABLE | member's declared function type | — | `KTypeRef` | Reference-vs-lambda is internal to the library; the consumer only sees a `FunctionN`-typed member. |
| 21 | `fun interface` / SAM (FUTURE-11) | RECOVERABLE | `KmClass.isFunInterface` flag (and a 1-abstract-method interface even without it) | — | `KClassDecl` as interface | Scala 3 SAM conversion does the rest; zero mapper code, same as v1.1. |
| 22 | Mutable `var` class-body properties (FIDELITY-14) | RECOVERABLE | `KmProperty` `IS_VAR` flag; `setterSignature` in JVM extensions | real `setX` / `x_$eq` name confirmation | `KPropertyDecl.isMutable` (`Scala3ValDef.isMutable`) | Metadata gives `isVar` directly. `mutableSetterDefDef` emitter path unchanged; setter forwarder in the overlay. |
| 23 | `typealias` (TYPEALIAS-01/02) | RECOVERABLE — **as good as or better than IR** | `KmClass.typeAliases` / `KmPackage.typeAliases` → `KmTypeAlias{name, typeParameters, underlyingType, expandedType, visibility}` | — | `KFileDecl.topLevelTypeAliases` (`KTypeAliasDecl.name/target/typeParameterNames`) | The IR front-end had to *un-drop* `IrTypeAlias` and only got the declaration; metadata carries the alias natively. Generic alias (`typeParameterNames` non-empty) → refuse, same as v1.1. Bonus (not needed for parity): `KmType.abbreviatedType` preserves alias references at *use* sites, which Fir2Ir erases — a latent future fidelity gain. |
| 24 | Interface delegation (`class X : Y by z`) (DELEG-01) | RECOVERABLE | delegated members appear in `KmClass.functions/properties` with `kind == MemberKind.DELEGATION` | forwarder bodies exist in the upstream `.class` | ordinary `KFunctionDecl`/`KPropertyDecl` (kind filter: keep `DECLARATION` + `DELEGATION`, drop `FAKE_OVERRIDE`) | `$$delegate_0` is not a metadata property → naturally absent, exactly the v1.1 "zero production code" outcome. Only nuance: mirror the IR path's `isEligibleMember()` kind filter onto `MemberKind`. |
| 25 | Single-level `inner class` (INNER-01) | RECOVERABLE\* | `KmClass.isInner` flag; enclosing class known from nesting structure | `<init>` descriptor confirms outer-instance-first ABI | `KClassDecl.isInner`, synthesized leading `OUTER_BASE_NAME` param in `primaryConstructorParams`; `KClassDecl.isOuterGeneric` (check enclosing `KmClass.typeParameters`) | Same "fold outer into the primary constructor" extraction trick — the mapper/emitter/runtime-backing are untouched (byte-identical `Scala3TreePickler`). `isOuterGeneric`/`inner data class`/multi-level → located `INNER_CLASS` refusal, same categories as v1.1. |
| 26 | `copy()` partial application (DEFARG-01) | RECOVERABLE | `KmConstructor.valueParameters[i].declaresDefaultValue` (which params) | `copy$default(...)` static (or the reduced-arity `copy` overloads Kettle synthesizes) | `KValueParam.hasDefault` on primary-ctor params | v1.1's reduced-arity-`copy`-overload mechanism (`ALOAD 0; GETFIELD`) is unchanged; overloads land in the overlay. Nested-data-class limitation carries over verbatim. |
| 27 | Non-trailing default parameters (DEFARG-02) | RECOVERABLE | `KmValueParameter.declaresDefaultValue` **marks exactly which params have defaults, including non-trailing ones — no inference needed** | `<name>$default(<params>, int mask, Object marker)` synthetic static | `KValueParam.hasDefault` per param | The `$default` mask ABI (`mask bit = 1 shl i`, always `ACC_STATIC`) is stable and already frozen by `DefaultArgumentGroundTruthTest`. Metadata flag vs. bytecode `$default` method: **both agree**; use the metadata flag as the source of truth and the bytecode method as the forwarder target. Collision guard unchanged. |
| 28 | Constructor default parameters (DEFARG-03) | RECOVERABLE | primary `KmConstructor.valueParameters[i].declaresDefaultValue`; `KmConstructor.isSecondary` | `<init>(<params>, int mask, kotlin/jvm/internal/DefaultConstructorMarker)` synthetic | `KValueParam.hasDefault`; `KClassDecl.secondaryConstructors` (for the refusal path) | Secondary-ctor defaults → located refusal, same as v1.1. `<init>$default` is never static (a JVM `<init>` can't be) — the marker+mask `<init>` is read exactly as `ConstructorDefaultGroundTruthTest` froze it. |
| 29 | Generic-constructor type-argument inference (GENINFER-02) | RECOVERABLE — **no new front-end work** | generic class + primary-ctor params (from #2 + #5) | — | ordinary generic `KClassDecl` + `primaryConstructorParams` | The Invariant-1 exception lives entirely in `Scala3TreePickler.primaryConstructor` (reused unchanged). The front-end only has to emit the same generic-class-with-primary-constructor shape it already emits for #1/#5. |
| 30 | `@JvmInline value class` table-stakes (VALCLASS-01) | RECOVERABLE — **metadata helps directly** | `KmClass.isValue`; `inlineClassUnderlyingType` + `inlineClassUnderlyingPropertyName` give the underlying type *directly*; `KmFunction.signature` carries the real `-<hash>` mangled method name | Phase 17's `.class`-prefix + erased-descriptor scan is a **reusable fallback**; often `signature` already has the mangled name | `KTypeRef.isValueClass`, `.valueClassUnderlying`, `.valueClassHasExtraSupertype` (from `KmClass.supertypes`) | The IR path read `IrType.classOrNull.owner.isValue` + underlying `IrType`; metadata gives the same two facts more directly. `erase-everywhere` mapping and all deep-cut refusals unchanged. |
| 31 | Unsigned primitives `UInt`/`ULong`/`UByte`/`UShort` (VALCLASS-02) | RECOVERABLE | the four stdlib types are `@JvmInline value class` in the `kotlin-stdlib` jar (on the classpath) — same `isValue` + `inlineClassUnderlyingType` read | rides #30's mechanism | rides #30 | `SANCTIONED_UNSIGNED_PRIMITIVES` carve-out unchanged. Raw round-trip only (unchanged scope). |

### v2-deferred items (out of v1.2 scope — reachability noted for completeness)

| Construct | Metadata reachability | Note |
|---|---|---|
| Multiple upper bounds emission (BOUNDS-01, emission half shipped) | RECOVERABLE — `KmTypeParameter.upperBounds: List<KmType>` | `KTypeParam.upperBounds` is already a `List` in the model. Front-end populates it; emitter's `ANDtype` writer is unchanged. The BOUNDS-01 *runtime* residual (JVM erasure divergence) is orthogonal to which front-end produced the TASTY. |
| F-bounds (BOUNDS-02) | RECOVERABLE — self-referential `upperBounds` visible in metadata | Mapper's `CLASS_LEVEL_APPLIED_FBOUND` / `FBOUNDED_METHOD_TYPE_PARAMETER` refusals unchanged. |
| Reified type params (FUTURE-01, out of scope) | RECOVERABLE — `KmTypeParameter.isReified` flag | `KTypeParam.isReified` → mapper refuses the whole function, unchanged. |
| `suspend` (FUTURE-03, out of scope) | RECOVERABLE — `KmFunction.isSuspend` flag | Refuse, unchanged. |

### The one NOT RECOVERABLE item

| Construct | Verdict | Why | Impact |
|---|---|---|---|
| Source file / line positions (`KSourceLocation`) | **NOT RECOVERABLE** | Kotlin `@Metadata` carries no source positions; the bytecode `LineNumberTable` covers method *bodies*, not declaration sites, and there is no reliable declaration→line mapping | **Diagnostic cosmetics only.** Every `UnsupportedFeature` located-warning degrades from `File.kt:42` to a declaration signature (`com.foo.Bar#baz(kotlin.Int): kotlin.String`). `KModule` sets `KSourceLocation.UNKNOWN` everywhere. No construct becomes unrepresentable; the "skip with warning, never abort" contract is intact, the warning is just less precise. A best-effort enhancement: use the `.class` file name + the first `LineNumberTable` entry of the member's primary method as an approximate location. |

**Reachability scorecard:** of ~35 tracked v1.0/v1.1 constructs, **~31 RECOVERABLE / RECOVERABLE\*, 2 PARTIAL (both already diagnose-only in v1.0/v1.1), 1 NOT RECOVERABLE (diagnostic cosmetics)**. Metadata is *richer* than Kotlin IR for at least three: `typealias` (native vs. un-dropped), `abbreviatedType` (alias at use sites, erased by Fir2Ir), and `internal` visibility (precise flag vs. name-mangling heuristics).

---

## Feature Landscape

### Table Stakes (a consumer-side generator is expected to have these)

| Feature | Why Expected | Complexity | Notes |
|---|---|---|---|
| **Core v1.0 surface parity from a plain jar** — classes/interfaces, data classes, sealed hierarchies, enums, generics-with-variance, extension functions, top-level defs/properties, objects/companions | This is the whole point; a bridge that only does the compiler-plugin path doesn't help a consumer of an already-published lib | **MEDIUM** | Each construct is RECOVERABLE/RECOVERABLE\* per the table. Cost is concentrated in the shared **classpath classifier resolver** (infra 1), not in any single construct. |
| **Classpath classifier resolver** | `supertypes`, `sealedSubclasses`, value-class detection on a referenced type — all need "resolve this `ClassName` to its `KmClass`" across the whole compile classpath incl. `kotlin-stdlib` and transitive Kotlin deps | **MEDIUM–HIGH** | The compiler gave the IR front-end this for free. Build a lazy resolver over the consumer's compile classpath: locate `<name>.class`, read `@Metadata`, cache. Must handle: name not found (unresolved supertype → skip-with-warning), a Java class (no `@Metadata` → treat as opaque JVM type, let scalac's own Java reader handle it), stdlib types (baked-in fast paths acceptable). |
| **`.class` overlay emitter for the runtime-backing pass** | v1.0/v1.1's `RuntimeBackingPass` patches the just-compiled `.class` files in place (operator aliases, `$default`/`copy` forwarders, mangled-name forwarders, `MODULE$` facades, `PermittedSubclasses`). The upstream jar is immutable here. | **MEDIUM** | Emit an **overlay directory / sidecar jar** that (a) contains full *replacement* `.class` files for any upstream class that gains a Kettle-synthesized member (read original with ASM, add methods, rewrite), and (b) is placed **earlier on the consumer's classpath** so it shadows the original. This is the shading pattern; well-trodden but new to Kettle. |
| **Version-skew tolerance** | The consumer path ingests a jar built by *any* kotlinc (1.5 → 2.4+); the plugin path only ever meets one | **MEDIUM** | See the dedicated section below. Minimum bar: never crash on an unsupported `@Metadata` binary version, on a missing/stripped `@Metadata` (R8/ProGuard), or on an ABI shape the frozen GroundTruthTests don't cover — skip-with-warning at the coarsest safe granularity (member, then class). |
| **Skip-with-warning at least as robust as the plugin path** | The library author can't "fix it in their build"; the generator must survive an arbitrary published jar | **LOW (given the existing registry)** | `UnsupportedFeature` registry + `KotlinToScala3Mapper.refuse` are reused. New callers: unresolved classifier, unsupported metadata version, obfuscated jar, mixed Java/Kotlin jar. |
| **Deliver as one build-tool setting** | Consumers expect `@types`-style ergonomics, not a manual codegen ritual | **MEDIUM** | An sbt/Gradle plugin task that runs before `compile`, keyed on the resolved Kotlin jar's coordinates+hash, output cached. See "Consumer workflow" below. |
| **Validate against Arrow's *official published* jars** | The project's standing acceptance discipline, adapted: no Kettle plugin in Arrow's build | **MEDIUM** | `examples/arrow-showcase` re-pointed at Maven Central Arrow artifacts + the generated overlay. |

### Differentiators (raise the bar past "it compiles")

| Feature | Value Proposition | Complexity | Notes |
|---|---|---|---|
| **Full v1.1 fidelity depth without the compiler** — nullable-primitive boxing, operator aliases, delegated/mutable properties, value classes + unsigned primitives, default arguments (`copy()`/non-trailing/constructor), `typealias`, interface delegation, inner classes, generic-constructor inference, context parameters, SAM | "Kettle-quality TASTY from a jar you didn't build" — matches the plugin path's depth, which no other Kotlin↔Scala interop approach reaches | **MEDIUM** | Per the table, every one is RECOVERABLE and the mapper/emitter logic is *already written*. The differentiator is that it works at all from metadata; the incremental cost per construct is small. |
| **Differential (plugin-path vs metadata-path) equivalence testing** | A uniquely strong acceptance lever v1.2 gets for free: run both front-ends on the same Kotlin source, diff the emitted `kettle-model` / `.tasty` | **LOW–MEDIUM** | The plugin path is the oracle. Any divergence is a front-end bug with a precise construct attribution. Golden-file friendly. |
| **`KmType.abbreviatedType` — surface the alias name at use sites** | The plugin path *loses* this (Fir2Ir expands aliases); the metadata path could show `Handler` in a signature where the plugin shows `Function1<Int,String>` | **MEDIUM** | Strictly a v1.2+ stretch — parity only needs the top-level `type` alias (#23). Flag as a latent fidelity edge the metadata path is *better* positioned for. |
| **Cache keyed on jar content hash → generate once per dependency version** | Zero marginal cost on incremental builds; the `.tasty` overlay is a pure function of the input jar + Kettle version | **LOW** | Standard build-cache pattern. Makes the "runs per build?" answer "no, per dependency-version". |
| **Transitive-closure generation** | A Kotlin lib depends on other Kotlin libs; generating TASTY for the whole reachable Kotlin surface makes the consumer experience seamless | **MEDIUM–HIGH** | MVP can do direct deps + *resolve-only* (not emit) transitive supertypes. Full transitive emit is a v1.2.x expansion. |

### Anti-Features (tempting, wrong for this milestone)

| Feature | Why Requested | Why Problematic | Better Approach |
|---|---|---|---|
| **Reconstruct expression-level method bodies into TASTY** | "Then the consumer wouldn't need the Kotlin jar at runtime" | The consumer *depends on the Kotlin jar* — the bytecode is already on the runtime classpath. Building an expression→TASTY translator is exactly what Phase 7 deliberately avoided; it buys nothing here and is enormous. | Body-less `DEFDEF` + dispatch to the real `.class` (construct #9). Unchanged from v1.0. |
| **Reproduce kotlinc's value-class name-mangling hash** | "Then we wouldn't need to read the `.class`" | Undocumented, versioned (changed in 1.4.30, has compat flags), a moving target across kotlinc releases — and the consumer path faces *more* versions, not fewer | Read the real mangled name from `KmFunction.signature` (metadata gives it directly) with Phase 17's `.class`-scan as fallback (VALCLASS-01, reused). |
| **A transparent scalac plugin that synthesizes Kotlin symbols in-memory during typecheck** (the "dotc ClassfileParser for Kotlin" dream) | Zero-config, no artifact, feels magical | scalac's plugin API is not built for on-demand symbol synthesis from a foreign format the way `ClassfileParser`/`TastyReader` are compiler-internal; you'd be fighting the phase ordering and re-implementing TASTY-reader plumbing. High risk, unbounded. | A **pre-compile step / resolver** that emits a real `.tasty` overlay (reuses the entire existing emitter + sidecar + runtime-backing pipeline). The locked scope already allows "compiler plugin *or* pre-compile step" — choose the step. |
| **Support `.klib` in v1.2** | "Kotlin Multiplatform libraries" | Explicitly out of scope (PROJECT.md) — a separate binary format and problem. Dilutes the committed `.class` + `kotlin-metadata-jvm` scope. | Defer to a later v1.2 phase or v1.3, as PROJECT.md states. |
| **Re-research the v1.0/v1.1 Scala-3-shape mappings** | "It's a new front-end" | The Scala-3 target shape, refusal logic, and runtime-backing specs are all in `kettle-mapper`/`kettle-tasty-emitter` and reused **unchanged** (locked scope). Re-deciding them is wasted effort and risks divergence from the plugin path. | Treat the plugin path's output as the oracle (differential testing). Only the `KModule` population is new. |
| **Patch the upstream dependency jar in place / re-publish it** | "Simplest way to add the runtime-backing methods" | Mutating a resolved artifact breaks build reproducibility, cache integrity, and signature verification | Classpath-shadowing overlay (table stakes). |
| **Best-effort guess an unresolved supertype / unknown metadata version** | "Don't want to drop declarations" | A wrong guess is a silent runtime trap — exactly the failure family (`NoSuchMethodError`, false-safe exhaustive `match`) this project's discipline exists to prevent | Located skip-with-warning; the consumer gets Java-interop fallback for that one type, not a broken TASTY symbol. |

---

## Feature Dependencies

```
Classpath classifier resolver (infra 1)
    ├──required by──> class/interface partition (#1)
    ├──required by──> sealed hierarchy isObject/isTopLevel (#7)
    ├──required by──> object/companion linkage (#4)
    ├──required by──> inner-class outer-type synthesis (#25)
    └──required by──> value-class detection on a referenced type (#30)

.class overlay emitter (infra 2)
    ├──required by──> object/companion MODULE$ facades (#4)
    ├──required by──> operator aliases (#14) / companion factory (#17)
    ├──required by──> default-arg & copy forwarders (#26, #27, #28)
    ├──required by──> mutable-property setter forwarders (#22)
    ├──required by──> value-class mangled-name forwarders (#30, #31)
    └──required by──> PermittedSubclasses patch for sealed (#7, FIDELITY-12)

Version-skew tolerance (infra 3)
    ├──enhances──> every construct that reads a synthetic bytecode ABI (#26/#27/#28/#30)
    └──gates──> the acceptance matrix (build fixtures with 2-3 kotlinc majors)

kettle-model KModule population (the only genuinely new front-end code)
    └──feeds──> kettle-mapper (UNCHANGED) ──> kettle-tasty-emitter (UNCHANGED)

Build-tool integration (sbt/Gradle task + content-hash cache)
    └──requires──> a working end-to-end generate-from-jar pipeline first
```

### Dependency notes

- **The classifier resolver is the critical path.** It is a prerequisite for the core surface (#1, #4, #7) and should be the first phase's spine. Everything else is additive on top of a working resolver + `KModule` builder.
- **The overlay emitter and the resolver are independent** and can be built in parallel: the resolver is a read-side concern, the overlay is a write-side concern.
- **`kettle-mapper`/`kettle-tasty-emitter` are a hard "do not touch" boundary** (locked scope). If a construct seems to need a mapper/emitter change, that is a signal the `KModule` isn't being populated faithfully — fix the front-end, not the mapper.
- **Differential testing depends on nothing** beyond both front-ends existing — wire it in from the first construct.
- **Version-skew fixtures depend on the acceptance harness** but not on feature completeness — a 2-construct slice built with 3 kotlinc versions is a valid early gate.

---

## Consumer workflow & ergonomic contract

### The intended workflow

1. Consumer has a Scala 3 `build.sbt` / `build.gradle` with a plain Kotlin dependency, e.g. `"io.arrow-kt" % "arrow-core" % "x.y.z"` (a normal published jar, **no Kettle in Arrow's build**).
2. Consumer adds the Kettle v1.2 build-tool plugin (one line) and, ideally, marks which dependencies are Kotlin (or Kettle auto-detects them by scanning for `@Metadata`).
3. On `compile`, a **pre-compile task** resolves each targeted Kotlin jar, runs the extraction front-end → `kettle-model` → mapper → emitter, and writes a **generated overlay** (`.tasty` + `.kettle-backing` sidecars + rewritten/added `.class` files) into a cache dir.
4. The task prepends that overlay to the Scala compile classpath (and the runtime classpath).
5. `scalac` now resolves the Kotlin library from the generated `.tasty` with full fidelity — extension methods, sealed `match`, `Mirror` derivation, context parameters, etc. — exactly as if the library had been built with the Kettle compiler plugin.
6. At runtime, the body-less `DEFDEF`s dispatch into the original Kotlin `.class` bytecode (already on the runtime classpath as a normal transitive dependency); the overlay supplies the small set of Kettle-synthesized forwarder/alias/facade classes.

### Ergonomic expectations

| Question | Answer |
|---|---|
| Zero-config or one setting? | **One setting** (add the plugin) + optional per-dependency opt-in/opt-out. Auto-detection of Kotlin jars (presence of `@Metadata`) makes the common case effectively zero-config. Not achievable as *truly* zero-config because the consumer must at minimum add the plugin. |
| Per-build or once-per-dependency-version? | **Once per dependency version.** The overlay is a pure function of `(kotlin jar content hash, Kettle version, target Scala 3 version)`. Cache on that key; incremental builds pay nothing. This is the `@types` / DefinitelyTyped model, not the `tsc` model. |
| Compiler plugin or pre-compile step? | **Pre-compile step** (the anti-feature analysis explains why the transparent-scalac-plugin route is high-risk). The locked scope permits either; the step reuses the entire existing emit pipeline. A thin scalac-plugin *shim* that only injects the cached overlay onto the classpath is fine and orthogonal. |
| What does the consumer see on failure? | A build-time warning naming the unrepresentable declaration (by signature, since there's no source location) and the reason; that one type falls back to plain Java-interop. Never a hard failure, never a silent runtime trap. |
| Does it touch the upstream jar? | **No.** Overlay-and-shadow only. |
| CI story? | The cache dir is CI-cacheable; a cold CI run regenerates overlays for all Kotlin deps once. |

---

## Prior art — how comparable tools set their UX contract

| Tool | What it does | UX contract | Lesson for Kettle v1.2 |
|---|---|---|---|
| **Scala 3 `dotc` reading Java `.class`** | `ClassfileParser` reconstructs Scala symbols from Java bytecode + the generic `Signature` attribute on demand during typecheck; nullability via `-Yexplicit-nulls` + `@Nullable`/`@Nonnull` annotations | Fully transparent, zero-config, per-compile, **no artifact**, in-memory | The gold-standard UX — but it lives *inside* the compiler with privileged access. Kettle can't match "no artifact" without becoming a compiler; the overlay+cache is the pragmatic equivalent. |
| **Scala 3 TASTY reader** | Reads `.tasty` off the classpath transparently | Zero-config; the `.tasty` is just shipped in the jar | Kettle's target output *is* `.tasty`; the only question is who produces it and when. v1.2 answer: a cached pre-step, transparent thereafter. |
| **TypeScript `.d.ts` generation** (`tsc --declaration`) | Library build emits `.d.ts` alongside `.js`, shipped in the npm package | Consumer gets types for free *if the library ships them* | This is Kettle's **plugin path** (v1.0/v1.1) — library cooperation. |
| **TypeScript `@types/*` / DefinitelyTyped** | Third-party, separately-published type declarations for libraries that ship none; resolved by package-name convention, cached in `node_modules` | Consumer adds `@types/foo`; regenerated/re-fetched only on version change; occasional imprecision accepted | This is Kettle's **consumer path** (v1.2). Sets the expectation: one extra dependency/setting, per-version caching, "good enough" fidelity with graceful degradation is acceptable. |
| **`jextract`** (Java / Project Panama) | CLI run once against a native library header → generates Java binding source/classes | Explicit one-shot codegen; output committed or built once; not per-build | Confirms "run once per library version, cache the output" is an accepted contract for foreign-artifact binding generation. |
| **`kotlinpoet-metadata`, KSP, Anvil, Compose compiler, Moshi** | All read `@Metadata` off classpath `.class` during their own processor/compiler run, in-memory | Per-build, no persisted artifact, transparent to the user of the processor | Confirms `kotlin-metadata-jvm` is the right, well-supported tool for reading a Kotlin declaration surface post-hoc; these tools routinely reconstruct constructors, properties, nullability, type parameters, sealed subclasses from metadata alone. |
| **`kotlin-metadata-jvm` itself** | JetBrains' stable (since Kotlin 2.0) library for exactly this | Stable API; explicit metadata-version compatibility handling (`KotlinClassMetadata.read` returns/raises on incompatible versions) | The library *hands you* the version-skew problem as an explicit API surface — use it; don't paper over it. |

**UX synthesis:** every successful "read a compiled artifact, produce richer types" tool sets the contract as *one extra setting/dependency + per-version regeneration + cached + graceful degradation on the parts it can't model*. Kettle v1.2 should adopt exactly that contract. The plugin path stays the "full fidelity, library cooperated" tier; the consumer path is the "no cooperation needed, ~equal fidelity, degrades gracefully" tier.

---

## Verification / acceptance shape (rung-3 discipline, adapted)

v1.0/v1.1 rung-3 = real kotlinc → real Kettle plugin → real scalac → real JVM execution, both Scala 3 matrix legs. v1.2's equivalent:

### The core harness

1. **Purpose-built fixture library:** a small Kotlin module exercising each construct, compiled with **plain kotlinc** (no Kettle compiler plugin, no Kettle Gradle plugin), **published to a local Maven/file repo** (`publishToMavenLocal` or an on-disk repo).
2. **Run the consumer-side generator** against the resolved fixture jar → produces the `.tasty` overlay + `.kettle-backing` + rewritten `.class` files.
3. **Real Scala 3 consumer** (both matrix legs, 3.3.8 LTS and 3.8.4) adds `[fixture jar] + [generated overlay]` to its classpath, compiles under `-Werror`.
4. **Real JVM execution** via `ScalaOracle.invokeObjectMethod` (existing helper) — assert returned values, exactly the existing `*AcceptanceTest` pattern.
5. **For a refusal:** assert the located, categorized `UnsupportedFeature` warning fires AND the symbol is genuinely absent from the generated TASTY (consumer fails to resolve it) — never silently present-and-broken.

### Additional v1.2-specific gates

- **Differential equivalence test:** run the IR plugin front-end AND the metadata front-end on the *same* Kotlin source; diff emitted `kettle-model` and/or `.tasty`. The plugin path is the oracle. Golden-file friendly. This is the single most powerful new lever — it turns "did we recover this construct?" into a mechanical diff.
- **Real published Arrow:** `examples/arrow-showcase` re-pointed at Maven Central `arrow-core` (no Kettle-built Arrow), consumed through the generated overlay, real JVM execution, both legs — the direct analogue of v1.0 ARROW-01/02/03.
- **Version-skew matrix:** build the fixture library with 2–3 kotlinc majors (e.g. 1.9.x, 2.0.x, 2.4.0), run the generator against each, assert the same consumer program compiles+runs. This is where genuinely-new behavior (see below) gets exercised.
- **Robustness corpus:** feed the generator (a) a pure-Java jar (expect: clean pass-through, no crash), (b) an R8/ProGuard-shrunk jar with stripped `@Metadata` (expect: skip-with-warning), (c) a jar compiled by kotlinc newer than the bundled `kotlin-metadata-jvm` supports (expect: coarse skip-with-warning, no crash).
- **`GroundTruthTest` reuse:** the frozen-ABI tests (`DefaultArgumentGroundTruthTest`, `ConstructorDefaultGroundTruthTest`, `ValueClassGroundTruthTest`, value-class mangling, `<init>`+marker shape) are reused directly — they were always measuring real kotlinc bytecode, which is exactly the consumer-path input.

---

## What's genuinely NEW behavior vs. the plugin path

| New concern | Why it only exists on the consumer path | Mitigation |
|---|---|---|
| **Version skew is a first-class feature, not an edge case** | The plugin runs *inside* one kotlinc invocation — it sees exactly one compiler version, one metadata version, one ABI. The consumer path is handed a jar built by an arbitrary kotlinc (older *or* newer than Kettle's own pin). | (a) Gate on `KotlinClassMetadata.read` returning an incompatible-version result → coarse skip-with-warning. (b) Prefer metadata-provided facts (`signature`, `declaresDefaultValue`, `inlineClassUnderlyingType`) over reproduced formulas. (c) Defensive bytecode probing (Phase 17's "scan for the real method, 0-or-many → skip" pattern) generalizes. (d) Record each jar's metadata version; keep a small compatibility table for known-variant ABIs (`-Xjvm-default` modes, pre-1.5 `inline` vs `value`, `@JvmDefault`/`DefaultImpls`). (e) Acceptance matrix builds fixtures with multiple kotlinc majors. |
| **No "fix it upstream" escape hatch** | With the plugin, a representability bug can be worked around in the library's own build. The consumer can't modify the published jar. | The generator must degrade gracefully on *anything* — even more conservatively than the plugin. Extend the skip-with-warning corpus; coarsen granularity (member → class → jar) rather than ever emitting a broken symbol. |
| **Cross-artifact type resolution** | The compiler resolved every referenced type for the IR front-end. Metadata gives `ClassName` strings; a referenced type may live in `kotlin-stdlib`, a transitive Kotlin dep, or a Java jar. | The classpath classifier resolver (infra 1). Unresolved → skip-with-warning that declaration; Java class → opaque JVM type, defer to scalac's own Java reader. |
| **Immutable input artifact** | The plugin patches `.class` files it just produced. | Overlay-and-shadow classpath model (infra 2). |
| **Mixed Java/Kotlin jars, generated/synthetic classes, obfuscated jars** | The plugin only ever sees kotlinc's own IR output for the module being compiled. | Detect `@Metadata` presence per class; classes without it are not Kettle's concern. Synthetic classes (`WhenMappings`, lambdas, `$$serializer`) are filtered by metadata kind (`SyntheticClass`) or absence. |
| **Diagnostics lack source positions** | Metadata has no line info. | Degrade `UnsupportedFeature` messages to declaration signatures; optional best-effort approximate location from bytecode `LineNumberTable`. |
| **Transitive Kotlin dependency graph** | The plugin compiles one module; the consumer resolves a whole dependency tree. | MVP: generate for direct Kotlin deps, resolve-only for transitive supertypes. Full transitive emit is a later expansion. |

---

## MVP Definition

### Launch With (v1.2)

- [ ] **Classpath classifier resolver** — the spine; unblocks the core surface
- [ ] **`KModule` builder from `KotlinClassMetadata` + ASM** — the only genuinely new front-end code; targets the existing `kettle-model` IR
- [ ] **`.class` overlay emitter** — adapts the existing `RuntimeBackingPass` output to an immutable-input world
- [ ] **Core v1.0 surface parity** — classes/interfaces, data classes, sealed hierarchies, enums, generics-with-variance, extension functions, top-level defs/properties, objects/companions (constructs #1–#10)
- [ ] **Differential equivalence test harness** — plugin path as oracle, from day one
- [ ] **Build-tool integration** — one sbt/Gradle setting, content-hash cache, overlay on classpath
- [ ] **Skip-with-warning hardening** — unresolved classifier, unsupported metadata version, stripped-metadata jar, mixed Java/Kotlin jar
- [ ] **Arrow (official published jars) acceptance** — `examples/arrow-showcase` re-pointed, both matrix legs, real JVM execution
- [ ] **Version-skew acceptance slice** — fixture built with ≥2 kotlinc majors

### Add After Validation (v1.2.x)

- [ ] **v1.1 fidelity surface** — nullable-primitive boxing (#15), operator aliases (#14), delegated/mutable properties (#16, #22), `internal` exclusion (#18), SAM/`fun interface` (#21), function-literal-with-receiver (#19) — mostly ride the existing mapper once `KModule` carries the fields
- [ ] **Default arguments** — `copy()` partial (#26), non-trailing (#27), constructor (#28) — need the frozen-ABI bytecode reads, reused from v1.1 GroundTruthTests
- [ ] **Value classes + unsigned primitives** (#30, #31) — `inlineClassUnderlyingType` + `signature` mangled name; Phase 17 mechanism reused
- [ ] **`typealias` (#23), interface delegation (#24), inner classes (#25)** — metadata-native or near-native
- [ ] **Generic-constructor type inference (#29)** — zero new front-end work; just emit the generic-class shape
- [ ] **Context parameters (#11)** — `KmFunction.contextParameters`; verify population on the target kotlinc jars

### Future Consideration (v1.3+)

- [ ] **Transitive-closure TASTY generation** for the whole reachable Kotlin dependency graph
- [ ] **`.klib` input** (Kotlin/Native / Multiplatform) — explicitly out of v1.2 scope
- [ ] **`KmType.abbreviatedType` alias-at-use-site fidelity** — a place the metadata path can *exceed* the plugin path
- [ ] **A transparent scalac-plugin delivery mode** — only if the pre-compile-step model proves ergonomically insufficient
- [ ] **Scala 2 → TASTY path** — the sibling "read an already-compiled artifact" problem; this milestone's infrastructure (overlay emitter, no-compiler front-end discipline) is directly reusable

---

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---|---|---|---|
| Classpath classifier resolver | HIGH (nothing works without it) | MEDIUM–HIGH | **P1** |
| `KModule` builder (metadata + ASM) | HIGH | MEDIUM | **P1** |
| `.class` overlay emitter | HIGH | MEDIUM | **P1** |
| Core v1.0 surface parity | HIGH | MEDIUM (mapper reused) | **P1** |
| Differential equivalence test harness | HIGH (acceptance backbone) | LOW–MEDIUM | **P1** |
| Build-tool integration + content-hash cache | HIGH (the whole ergonomic contract) | MEDIUM | **P1** |
| Skip-with-warning hardening | HIGH (robustness is the point) | LOW–MEDIUM | **P1** |
| Arrow official-jar acceptance | HIGH (project's standing bar) | MEDIUM | **P1** |
| Version-skew tolerance + matrix | HIGH (genuinely new, first-class) | MEDIUM | **P1 (slice) / P2 (full matrix)** |
| v1.1 fidelity surface (nullable, operators, properties, SAM, visibility) | MEDIUM–HIGH | LOW (fields into a reused mapper) | **P2** |
| Default arguments (`copy()`/non-trailing/constructor) | MEDIUM | MEDIUM | **P2** |
| Value classes + unsigned primitives | MEDIUM | MEDIUM | **P2** |
| `typealias` / interface delegation / inner classes | MEDIUM | LOW–MEDIUM | **P2** |
| Generic-constructor type inference | MEDIUM | LOW (emitter already does it) | **P2** |
| Context parameters | MEDIUM | LOW–MEDIUM | **P2** |
| Transitive-closure generation | MEDIUM | HIGH | **P3** |
| `.klib` input | LOW (this milestone) | HIGH | **P3** |
| `abbreviatedType` alias fidelity | LOW | MEDIUM | **P3** |

**Priority key:** P1 must-have for the milestone · P2 add once the core generate-from-jar path is proven · P3 defer.

---

## Competitor / prior-art feature analysis

| Concern | dotc Java `.class` reader | TypeScript `@types` | KSP / metadata consumers | Kettle v1.2 approach |
|---|---|---|---|---|
| Trigger | transparent, per-compile | add `@types/foo` dep | runs in the processor's build | one build-tool setting, per-dependency-version |
| Artifact | none (in-memory) | published `.d.ts` package | none (in-memory) | cached `.tasty` overlay, content-hash keyed |
| Fidelity vs. native | lossy (wildcards, platform types) | "good enough", occasional imprecision | full declaration surface | ~plugin-path parity; graceful degradation on the rest |
| Version skew | compiler handles one input | package pins a version range | metadata-version aware | first-class: multi-kotlinc acceptance matrix, coarse skip on incompatible metadata |
| Failure mode | falls back to raw Java types | `any` / missing types | processor error or skip | located skip-with-warning → Java-interop fallback for that type |
| Nullability | needs `-Yexplicit-nulls` + annotations | inline in `.d.ts` | `KmType.isNullable` (authoritative) | `KmType.isNullable` (construct #15) — better than the Java-`.class` path |

---

## Sources

- **`kotlin-metadata-jvm` API reference — `KmClass`** ([kotlinlang.org](https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/-km-class/)) — confirmed: `sealedSubclasses: MutableList<ClassName>`, `typeAliases`, `kmEnumEntries`, `companionObject`, `nestedClasses`, `inlineClassUnderlyingType`/`inlineClassUnderlyingPropertyName`, `supertypes`, `typeParameters`, `constructors`; flags `isData`/`isInner`/`isValue`/`isFunInterface`/`isExpect`/`hasEnumEntries`, `visibility`/`modality`/`kind`. HIGH confidence.
- **`kotlin-metadata-jvm` API reference — `KmFunction`** ([kotlinlang.org](https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/-km-function/)) — confirmed: `contextParameters: MutableList<KmValueParameter>` (named), `receiverParameterType`, `valueParameters`, `typeParameters`, `returnType`; flags `isOperator`/`isInfix`/`isInline`/`isSuspend`/`isExpect`; JVM ext `signature: JvmMethodSignature?`. HIGH confidence.
- **`kotlin-metadata-jvm` ReadMe + Migration guide** ([github.com/JetBrains/kotlin](https://github.com/JetBrains/kotlin/blob/master/libraries/kotlinx-metadata/jvm/ReadMe.md), [Migration.md](https://github.com/JetBrains/kotlin/blob/master/libraries/kotlinx-metadata/jvm/Migration.md)) — `KotlinClassMetadata.read(header)` sealed dispatch over `Class`/`FileFacade`/`MultiFileClassFacade`/`MultiFileClassPart`/`SyntheticClass`; "function bodies and implementation details are not preserved". HIGH confidence.
- **`kotlin-metadata-jvm` ChangeLog** ([github.com/JetBrains/kotlin](https://github.com/JetBrains/kotlin/blob/master/libraries/kotlinx-metadata/jvm/ChangeLog.md)) — `IS_VALUE` (0.3.0) superseding `IS_INLINE`; `contextReceiverTypes` (0.5.0, since evolved to `contextParameters`); stable since Kotlin 2.0. MEDIUM confidence on exact per-version context-parameter naming.
- **`KmType` / `TypeAlias` API** ([KmType](https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/-km-type/-km-type.html), [KmClassifier.TypeAlias](https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/-km-classifier/-type-alias/)) — `KmType.isNullable`, `arguments` with per-projection `variance`, `abbreviatedType` (alias reference at use site; "all types are expanded for metadata produced by the Kotlin compiler" — the alias survives only in `abbreviatedType`). HIGH confidence.
- **`KmValueParameter.declaresDefaultValue`** ([kotlin.metadata API](https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/)) — boolean; "the default value itself is a complex expression and is not available"; an override does not re-declare it. HIGH confidence — this settles the "metadata flag vs `$default` synthetic" question: the flag is authoritative for *which* params, the bytecode `$default` method is the forwarder *target*.
- **Kotlin Metadata JVM documentation** ([kotlinlang.org/docs/metadata-jvm.html](https://kotlinlang.org/docs/metadata-jvm.html)) — intended use: post-hoc reconstruction of a Kotlin API surface without the compiler.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — the authoritative `KModule`/`KClassDecl`/`KFunctionDecl`/`KPropertyDecl`/`KTypeRef`/`KTypeParam`/`KValueParam`/`KEnumEntry`/`KSealedSubclass`/`KSecondaryConstructor`/`KTypeAliasDecl`/`KFileDecl` field list — the reachability analysis is "can metadata + bytecode fill each of these?". HIGH confidence.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/PROJECT.md` (v1.2 Current Milestone; Key Decisions — body-less `DEFDEF`, value-class erase-everywhere, `.class`-scan mangled-name resolution) and `/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/MILESTONES.md` (v1.0/v1.1 delivered surface).
- `/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/FEATURE-PARITY.md` — construct-by-construct v1.0/v1.1 status, the JVM Interop Pain Points table, and the dated footers for value-class ABI, default-arg ABI, inner-class fold, delegation `DELEGATED_MEMBER` shape, mutable-property setter name encoding.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/milestones/v1.1-research/FEATURES.md` — v1.1 per-feature dossiers (default-arg `$default` mask ABI, value-class `constructor-impl`/mangling, delegation forwarders, inner-class `this$0` ctor shape) — all measuring *real kotlinc bytecode*, i.e. exactly the v1.2 consumer-path input.

---
*Feature research for: consumer-side Kotlin-jar → Scala 3 TASTY generation (no compiler plugin), Kettle v1.2*
*Researched: 2026-09-04*
