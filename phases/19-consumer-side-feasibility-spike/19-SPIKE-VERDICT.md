# Phase 19 — Consumer-Side Feasibility Spike: Verdict

**Measured:** 2026-09-04 · **Legs:** Scala 3.3.8 LTS + 3.8.4 · **Requirement:** CSPIKE-01

## Verdict: GO

The derived jar — the plain-kotlinc toy's own `.class` files patched with a matching `TASTY` attribute,
plus the generated `.tasty`, plus the runtime-backing classes — rung-3-executes on **both** matrix legs
using the **unchanged**, already-shipped `kettle-tasty-emitter/classfile/` primitives (`TastyAttributionPass.run`
composed with `RuntimeBackingPass.run`, `CompanionClassWriter.addTastyAttributes`, `ClassFileEditor`), with
**zero** internal adaptation needed for an exploded-published-jar work dir instead of kotlinc's fresh output
dir. `kotlin-metadata-jvm 2.4.0`'s `readLenient` policy is workable end to end across the whole measured
version-skew matrix and never aborts. Every `KotlinDecls.kt` field is fillable from `@Metadata` + ASM except
one (`KSourceLocation.line`), and that loss is diagnostic-cosmetic only — no construct becomes
unrepresentable. `kettle-mapper` survives **completely unchanged** — not even the pre-blessed
`KSourceLocation.UNKNOWN` tolerance is needed (see § 7). One genuine, measured per-leg divergence (a
3.8.4-only compile-time standalone-`.tasty` resolution path) is real and must be named for Phase 22, but it
does not change the derived-jar requirement itself and does not require a materially more complex packaging
mechanism — so it does not trigger ADJUST-SCOPE under 19-CONTEXT.md's locked semantics.

---

## 1. Blocker A — the derived jar

**Mechanism** (measured, `19-02-SUMMARY.md`): a derived jar is the dependency's own `.class` files, each
patched via `CompanionClassWriter.addTastyAttributes(classBytes, uuid16)` with a `TASTY` class attribute (16
UUID bytes) + an empty `Scala` attribute, paired with a sibling `.tasty` whose header UUID matches exactly
(`TastyAttributionPass.uuidOf`), plus every runtime-backing `.class` Kettle synthesizes (module facades,
plain-accessor forwarders). Identity is an **invented coordinate** (a fresh, Kettle-owned Maven/Ivy
coordinate distinct from the original published artifact); delivery is by classpath **substitution** — the
derived jar REPLACES the original in the resolution graph, it is never prepended alongside it.

**Per-leg rung-3 execution** (`ConsumerJarProofTest`, 19-02, Task 2): both 3.3.8 and 3.8.4 independently
compile `-Werror` and a real JVM executes `new Point(1,2); new Box[Int](40); p.x + p.sum() + b.value == 44`
— `p.x` (a native Scala field, not `getX()`) resolves via the derived jar's `TASTY` attribute, and a second
consumer proves `val v: Int = b.value` typechecks via TASTY where the erased Java shape
(`getValue(): Object`) could never accept it. `attribution.runtimeBacking.skipped` is empty on both legs.

**derived-jar rung-3 — on 3.3.8: yes, on 3.8.4: yes.**

**`TastyAttributionPass.Report` for the toy** (both units, either leg, unchanged code, zero adaptation):
`patched = [Box.class, Point.class]`, `created = []`, `alreadyAttributed = []`;
`runtimeBacking.backed = [Box.class, Point.class]` (`PLAIN_ACCESSORS`), `runtimeBacking.skipped = []`.

**Mismatched TASTY UUID** (negative control, 19-02 Task 3 test 4): real dotty on both legs reports
`<jar>(kettle/sample/Point.class) is out of sync with its TASTy file. Loaded TASTy file. Try cleaning the
project to fix this issue` — wording differs from 19-RESEARCH.md's assumed "UUID ... does not match" text,
but the fail outcome is measured and confirmed on both legs. On **3.8.4** this is a WARNING promoted to a
hard failure only by `ConsumerJarOracle`'s default `-Werror` (making `-Werror` load-bearing for the harness,
not cosmetic); on **3.3.8** the identical condition is a hard ERROR by default. Both legs: compile fails
either way.

**Bare `.tasty` with no TASTY-attributed sibling `.class`** (19-02 Task 3 test 5 — the significant,
genuinely new finding): 19-RESEARCH.md's claim ("no standalone-`.tasty` classpath mode exists on either
leg") is **FALSE at COMPILE time on 3.8.4**, TRUE on 3.3.8.

`standalone-.tasty classpath mode on 3.8.4: yes` (compile-time resolution only — measured: `p.x` typechecks
against a bare `.tasty` with no sibling `TASTY`-attributed `.class` at all, and once resolved it eclipses
the untouched class's own real Java-interop shape entirely, `p.getX()` then fails to compile). On 3.3.8 the
bare `.tasty` is fully inert at compile time — `p.x` fails identically to the original 19-01/02-01 ground
truth ("`value x is not a member of kettle.sample.Point`"), `p.getX()` compiles and executes.

**What holds on BOTH legs regardless — why the derived jar remains mandatory:** RUNG-3 EXECUTION against a
bare `.tasty` never succeeds on either leg. 3.3.8 never even compiles it; 3.8.4 compiles it but the real JVM
throws `NoSuchMethodError: kettle.sample.Point.x()` (no runtime-backing accessor exists on the untouched,
un-attributed `.class`). The derived-jar requirement itself is unaffected — only 19-RESEARCH.md's narrower
compile-time-only sub-claim about 3.8.4 was wrong. A 3.8.4 `-help` scan found no separate NAMED
classpath-tasty-resolution flag beyond the known `-from-tasty` single-file compile mode; the behavior is
default, undocumented classpath scanning. **19-02's own key-decision log flags this as a v1.2 hazard for
Phase 22/23: a stray un-backed `.tasty` reaching a 3.8.4-only classpath could produce a misleading
compile-success-then-runtime-crash on that leg specifically, which 3.3.8 would never exhibit** — carried
forward to § 8.

**Original jar first on the classpath** (negative control, 19-02 Task 3 test 6): both legs — with the
original toy jar listed BEFORE the derived jar, `p.x` fails (the original, un-attributed `Point.class` wins
first-match classpath resolution). With only the derived jar, `p.x` compiles. This is the measured
justification for Phase 23's dependency **substitution** delivery mechanism, never prepending.

---

## 2. Blocker B — metadata-version skew

**Policy** (measured, `19-03-SUMMARY.md`, `MetadataVersionGroundTruthTest` — PERMANENT, ships in CI): Phase
20/22 must implement, verbatim:

- `readLenient` is used **ALWAYS** for every `@Metadata` read — never `readStrict`.
- A too-new `mv` (metadata version) is read **leniently, successfully, with a usable model**, and emits
  **exactly ONE** module-level diagnostic; extraction **never aborts** for the whole module.
- If `readLenient` itself throws for one class (a genuinely malformed read), that becomes a **located
  refusal for that one class only** — the module still compiles.
- A `@Metadata`-less class (stripped/obfuscated/not-Kotlin) is **detected and refused with a clear message**
  — never silently skipped.

**Measured reader ceiling** for the pinned `kotlin-metadata-jvm 2.4.0`:
`MetadataReaderCeiling.LATEST_STABLE_SUPPORTED = [2, 4, 0]` (now carries a `PINNED` doc comment recording
this exact observed value; `MetadataVersionGroundTruthTest` fails loudly if a future `kotlinMetadataJvm` bump
drifts it).

**Observed behavior at each skew point** (same toy source throughout):

| Point | Mechanism | Observed |
|---|---|---|
| Older (`mv=[2,0,0]`) | `-Xmetadata-version=2.0.0` on the SAME pinned kotlinc (route (c); decisive check confirmed the built `Point.class` genuinely carries `mv=[2,0,0]` on the first attempt — the ASM-patch-down fallback was never needed) | `readLenient` reads cleanly, no diagnostic, identical declaration surface to the pinned point |
| Pinned (`mv=[2,4,0]`) | normal toy build | `readLenient` reads cleanly, identical to the older point |
| Synthetic too-new (`mv=[99,0,0]`) | ASM-patch the pinned point's `mv` array | `readLenient` **succeeds leniently** with a usable model (class name + ctor params still readable) — never aborts |
| `readStrict` contrast, SAME too-new bytes | — | **throws** `IllegalArgumentException: "Provided Metadata instance has version 99.0.0, while maximum supported version is 2.5.0."` — the measured justification for "readLenient always" |
| `@Metadata`-stripped | ASM-remove the annotation | `metadataAnnotation() == null` and `readMetadataLenient() == null` — mechanically detectable, refuse with a clear message |
| Java-shaped class vs. stripped Kotlin class | — | both produce the identical `null` result at this single-class ASM-read layer — indistinguishable HERE; telling them apart needs jar-level heuristics, deferred to **Phase 22 (DJAR-04)** |

**Which older-metadata route was taken:** route (c) — `-Xmetadata-version=2.0.0` on the pinned kotlinc,
`VERSCFG-02`'s single Kotlin-version knob left untouched. The plan's decisive check passed first-try, so
Pitfall 4's ASM-patch-down fallback was never invoked — no narrowing to record.

---

## 3. Delivery: build-tool pre-step, NOT a scalac plugin

Restated with the measured proof attached: consumer-side TASTY generation is delivered as a **build-tool
pre-step / Gradle artifact transform**, **NOT a scalac compiler plugin**. This is **NOT a scalac plugin** —
PROJECT.md's earlier "compiler plugin **or** pre-compile step" wording is superseded by this measurement.

**Measured justification:**
1. **The original-jar-first control** (§ 1, "Original jar first on the classpath"): when the original,
   un-derived jar is present on the classpath ahead of the derived jar, the original wins first-match
   classpath resolution and the `TASTY` attribute is never consulted. A Scala 3 `PluginPhase` runs strictly
   **after** the frontend has already fixed the classpath and loaded dependency symbols from whichever jar
   won that resolution — a compiler plugin phase has no hook point early enough to swap which jar the
   frontend already committed to. **Substitution must happen at the build-tool/classpath-resolution layer,
   before scalac's frontend ever runs** — which is exactly what a Gradle artifact transform / dependency
   substitution mechanism does, and exactly what a `PluginPhase` structurally cannot do.
2. A compiler-plugin delivery would also drag `kotlin-metadata-jvm` + ASM into `dotc`'s own runtime
   classpath — the opposite of the `checkFrontendPurity`/`checkModelPurity` seam Phase 19's module topology
   just proved out.

---

## 4. Audit 1 — `KotlinDecls.kt` field-by-field walk

Legend: **full** = fillable from `@Metadata` alone; **partial** = needs an ASM read or a classifier
resolution (Phase 20's classifier resolver); **needs-v1.2-fallback** = degraded or refused.

### `KSourceLocation` (`UnsupportedFeature.kt` — read by every `location` field below)

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `fileName` | partial | ASM `SourceFile` attribute (the `.kt` name) | measured pattern, `IrModuleExtractor.locationIn` mirror |
| `line` | **needs-v1.2-fallback** | `@Metadata` carries NO source positions at all | `KSourceLocation(fileName, 0)` is a legal value (`init{}` only requires `line >= 0`); diagnostic-cosmetic — see losses list below |

### `KTypeRef`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `packageName` | full | `KmClassifier.Class(name)` split on last `/` | ARCHITECTURE.md Q2 |
| `simpleName` | full | same split, nesting-aware (`.` for nested) | ARCHITECTURE.md Q2 |
| `typeArguments` | full | `KmType.arguments`; `KmTypeProjection.STAR` → drop (same as IR dropping `typeOrNull==null`) | ARCHITECTURE.md Q2 |
| `isTypeParameterRef` | partial | `KmType.classifier is KmClassifier.TypeParameter(id)` — metadata identifies by numeric **`id`**, not name; needs a resolution-scope stack (class tparams + enclosing method tparams) — the ONE genuine bookkeeping difference from the IR path | ARCHITECTURE.md Q2 |
| `isNullable` | full | `KmType.isNullable` — first-class, per-position, lossless | **MEASURED** (`MetadataSurfaceProbeTest` probe 3): `describe(name: Name, n: Int?)` — `name`'s `isNullable == false`, `n`'s `isNullable == true` |
| `isValueClass` | partial | resolve classifier → its `KmClass.isValue` (cross-class read) | ARCHITECTURE.md Q2 |
| `valueClassUnderlying` | partial | resolve value class → `constructors.first{!isSecondary}.valueParameters.single().type` | ARCHITECTURE.md Q2 |
| `valueClassHasExtraSupertype` | partial | resolve value class → `supertypes` minus `kotlin/Any` non-empty | ARCHITECTURE.md Q2 |

### `KTypeParam`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `name` | full | `KmTypeParameter.name` | ARCHITECTURE.md Q2 |
| `variance` | full | `KmTypeParameter.variance` — declaration-site variance carried VERBATIM | **MEASURED** (probe 4): `Out<out T>`'s type parameter has `variance == KmVariance.OUT`, carried verbatim |
| `upperBounds` | full | `KmTypeParameter.upperBounds` | ARCHITECTURE.md Q2 |
| `isReified` | full | `KmTypeParameter.isReified` | ARCHITECTURE.md Q2 |

### `KValueParam`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `name` | full | `KmValueParameter.name` | **MEASURED** (probe 2): primary-ctor param names `["a", "b"]` for `Pair2` |
| `type` | full | `KmValueParameter.type` | ARCHITECTURE.md Q2 |
| `hasDefault` | full | `KmValueParameter.declaresDefaultValue` | **MEASURED** (probe 2): both `declaresDefaultValue == false` |

### `KFunctionDecl`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `name` | full | `KmFunction.name` | ARCHITECTURE.md Q2 |
| `returnType` | full | `KmFunction.returnType` | ARCHITECTURE.md Q2 |
| `typeParameters` | full | `KmFunction.typeParameters` | ARCHITECTURE.md Q2 |
| `valueParameters` | full | `KmFunction.valueParameters` | ARCHITECTURE.md Q2 |
| `extensionReceiver` | full | `KmFunction.receiverParameterType` — a FIRST-CLASS field, cleaner than IR's `<this>`-param-kind fishing | ARCHITECTURE.md Q2 |
| `contextParameters` | full (MEDIUM on old jars) | `KmFunction.contextParameters` (named, Kotlin 2.2+); older jars carry `contextReceiverTypes` (unnamed) — read both | ARCHITECTURE.md Q2 |
| `hasParameterClause` | full | trivial (always `true`, as today) | — |
| `isAbstract` | full | `KmFunction.modality == ABSTRACT` | ARCHITECTURE.md Q2 |
| `visibility` | full | `KmFunction.visibility` | ARCHITECTURE.md Q2 |
| `skippedParameterKinds` | full | trivial (empty, as today — metadata has no unrepresented parameter kind) | — |
| `location` | see `KSourceLocation` above | — | — |
| `jvmOwnerInternalName` | full | the class's own JVM internal name (ASM) — `KmFunction.signature` additionally gives the real erased descriptor + possibly-mangled name **for free** | **MEASURED** (probe 7): `Pair2.component1.signature.toString() == "component1()I"` |
| `isOperator` | full | `KmFunction.isOperator` | ARCHITECTURE.md Q2 |
| (behavioral) `isSynthesizedDataClassMember` name filter | **≈** (name-filter approximation, not IR-flag-exact) | `KmClass.functions` for a `data class` lists ALL SIX of `copy`/`component1`/`component2`/`equals`/`hashCode`/`toString` — no IR-style synthesized-origin flag exists on the metadata path, so filtering is a pure NAME match when `isData` | **MEASURED** (probe 1): exactly `{copy, component1, component2, equals, hashCode, toString}` for `Pair2` |

### `KPropertyDecl`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `name` | full | `KmProperty.name` | ARCHITECTURE.md Q2 |
| `type` | full | `KmProperty.returnType` | ARCHITECTURE.md Q2 |
| `isMutable` | full | `KmProperty.isVar` | ARCHITECTURE.md Q2 |
| `isAbstract` | full | `KmProperty.modality == ABSTRACT` | ARCHITECTURE.md Q2 |
| `visibility` | full | `KmProperty.visibility` | ARCHITECTURE.md Q2 |
| `location` | see `KSourceLocation` above | — | — |
| `jvmOwnerInternalName` | full | the class's own JVM internal name; `KmProperty.getterSignature`/`setterSignature`/`fieldSignature` give the real accessor names **for free** | **MEASURED** (probe 7): property `a`'s `fieldSignature == "a:I"`, `getterSignature == "getA()I"` |

### `KEnumEntry`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `name` | full | `KmClass.kmEnumEntries` | ARCHITECTURE.md Q2 |
| `hasBodyOverride` | **needs-v1.2-fallback** (ASM fallback confirmed) | `@Metadata` alone CANNOT distinguish a bodied entry — `Color.nestedClasses` is EMPTY and `Color.functions` carries only the base `label`; the ASM `InnerClasses` attribute DOES list `kettle/sample/Color$GREEN`, confirming the anticipated fallback | **MEASURED** (probe 6): `Color.kmEnumEntries` lists `[RED, GREEN]` with nothing at the `@Metadata` level distinguishing `GREEN` (bodied) from `RED`; `KotlinDecls.kt`'s own documented verdict (per-04-02 Decision A: a false negative degrades identically to the mapper's existing plain-companion-`val` path) already anticipated exactly this |

### `KSealedSubclass`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `type` | full | `KmClass.sealedSubclasses: List<ClassName>` — baked into metadata by the Kotlin frontend, IDENTICAL to `IrClass.sealedSubclasses` | ARCHITECTURE.md Q2 |
| `isObject` | partial | resolve each subclass's own `KmClass.kind` | ARCHITECTURE.md Q2 |
| `isTopLevel` | partial | ClassName nesting-segment check | ARCHITECTURE.md Q2 |

### `KSecondaryConstructor`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `params` | full | `KmClass.constructors.filter{isSecondary}.valueParameters` | ARCHITECTURE.md Q2 |
| `location` | see `KSourceLocation` above (→ `UNKNOWN`) | — | — |

### `KClassDecl`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `packageName` | full | class internal name (ASM) | ARCHITECTURE.md Q2 |
| `simpleName` | full | class internal name (ASM) | ARCHITECTURE.md Q2 |
| `kind` | full | `KmClass.kind` | ARCHITECTURE.md Q2 |
| `typeParameters` | full | `KmClass.typeParameters` | ARCHITECTURE.md Q2 |
| `superClass` | partial | `KmClass.supertypes` flat list; partition by resolving each classifier's own `@Metadata` kind, or ASM `ACC_INTERFACE`; filter the implicit `kotlin/Any` entry | ARCHITECTURE.md Q2 |
| `superInterfaces` | partial | same partition | ARCHITECTURE.md Q2 |
| `functions` | full (metadata cleaner than IR) | `KmClass.functions` — eligibility filters map to FREE metadata behavior (only *declared* members ever listed — no fake-override filtering needed at all) | ARCHITECTURE.md Q2 + probe 1 |
| `properties` | full | `KmClass.properties` | ARCHITECTURE.md Q2 |
| `isData` | full | `KmClass.isData` | ARCHITECTURE.md Q2 |
| `primaryConstructorParams` | full | `KmClass.constructors.first{!isSecondary}.valueParameters` | ARCHITECTURE.md Q2 + probe 2 |
| `enumEntries` | full | `KmClass.kmEnumEntries` (names) | ARCHITECTURE.md Q2 + probe 6 |
| `isSealed` | full | `KmClass.modality == SEALED` | ARCHITECTURE.md Q2 |
| `sealedSubclasses` | full | `KmClass.sealedSubclasses` | ARCHITECTURE.md Q2 |
| `nested` | partial | `KmClass.nestedClasses: List<String>` → load each sibling `.class`/`@Metadata` and recurse | ARCHITECTURE.md Q2 |
| `isCompanion` | full | `KmClass.kind == COMPANION_OBJECT` | ARCHITECTURE.md Q2 |
| `isAbstract` | full | `KmClass.modality` + `.kind` | ARCHITECTURE.md Q2 |
| `visibility` | full | `KmClass.visibility` | ARCHITECTURE.md Q2 |
| `location` | see `KSourceLocation` above | — | — |
| `isValueClass` | full | `KmClass.isValue` | ARCHITECTURE.md Q2 |
| `isInner` | full | `KmClass.isInner` | ARCHITECTURE.md Q2 |
| `isOuterGeneric` | partial | `isInner` + resolve enclosing `KmClass.typeParameters` non-empty | ARCHITECTURE.md Q2 |
| `secondaryConstructors` | full | `KmClass.constructors.filter{isSecondary}` | ARCHITECTURE.md Q2 |
| (behavioral) inner-class `$outer` leading param synthesis | full | `KmClass.isInner` + enclosing name → synthesize identically (`OUTER_BASE_NAME`), same as the IR path — the `$outer` param is NOT itself in metadata's ctor params (metadata models the source signature, exactly as it is absent from IR's `Regular`-kind params too) | ARCHITECTURE.md Q2 |

### `KTypeAliasDecl`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `name` | full | `KmTypeAlias.name` | ARCHITECTURE.md Q2 |
| `target` | full (as good as / BETTER than IR) | `KmTypeAlias.underlyingType`/`.expandedType` — metadata carries the alias NATIVELY; IR had to un-drop it via Fir2Ir's own expansion-at-use-site behavior | **MEASURED** (probe 5): `typealias Name = String` — `underlyingType.classifier` AND `expandedType.classifier` both `Class(kotlin/String)` (direct, non-chained) |
| `typeParameterNames` | full | `KmTypeAlias.typeParameters` | ARCHITECTURE.md Q2 |
| `location` | see `KSourceLocation` above | — | — |

### `KFileDecl`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `packageName` | full | package part of `KmClass.name` / class internal name (ASM) | ARCHITECTURE.md Q2 |
| `fileName` | partial | ASM `SourceFile` attribute | ARCHITECTURE.md Q2 |
| `classes` | partial | file-grouping RECONSTRUCTION: jar enumeration + `SourceFile` attr bucketing (there is no `IrFile` handed to a metadata reader) | ARCHITECTURE.md Q2 — **MEDIUM**, the one genuinely reconstructive fact in this whole audit |
| `topLevelFunctions` | full | `KmPackage.functions` (FileFacade) | ARCHITECTURE.md Q2 |
| `topLevelProperties` | full | `KmPackage.properties` | ARCHITECTURE.md Q2 |
| `jvmFacadeInternalName` | full | the FileFacade/MultiFileClassFacade `.class` you are reading IS the facade; its own name is the answer (`@file:JvmName` is already reflected in it) | ARCHITECTURE.md Q2 |
| `topLevelTypeAliases` | full | `KmPackage.typeAliases` | ARCHITECTURE.md Q2 |

### `KModule`

| Field | Verdict | Source | Evidence |
|---|---|---|---|
| `files` | full | trivial (jar enumeration) | ARCHITECTURE.md Q2 |

### Losses list (the GO/ADJUST-SCOPE gate)

- **`KSourceLocation.line`** — **diagnostic-cosmetic.** `@Metadata` carries no source positions at all; the
  file name survives via ASM `SourceFile`, only the line is lost (`line = 0`, a legal value). No construct
  becomes unrepresentable — a located diagnostic degrades from `File.kt:42` to `File.kt`. See § 7 for the
  measured proof this doesn't even produce an ugly message.
- **`KEnumEntry.hasBodyOverride`** — **diagnostic-cosmetic**, and already anticipated by `KotlinDecls.kt`'s
  own KDoc before this phase even started: per Decision A (04-02), a bodied enum entry is ALREADY emitted as
  a plain companion `val` (losing its extra members) in v1.0/v1.1 too — the ASM `InnerClasses` fallback
  (`Color$GREEN`) closes the metadata-only gap completely, so this row does not even represent a NEW loss
  relative to the IR path.
- No row in this audit is **coverage-shrinking** (no construct becomes unreachable/unrepresentable that the
  IR path could represent). This is the deciding fact for the GO verdict above.

---

## 5. Audit 2 — metadata-vs-bytecode source-of-truth matrix

| Fact | Source of truth | Fallback | Enforcement note |
|---|---|---|---|
| Declaration surface, names, Kotlin types, nullability, variance, defaults, sealed-ness, data-ness, visibility, `operator`/`inline`/`inner` flags | **`@Metadata`** (this is what it's *for*) | — | — |
| Erased descriptors, real JVM method names, `@JvmName` renames, value-class mangled names, which host class declares the impl | **`kotlin.metadata.jvm.signature` / `getterSignature` / `setterSignature` / `fieldSignature`** — supplies the erased descriptor and possibly-mangled name WITHOUT an ASM read | ASM bytecode scan | **MEASURED** (probe 7): `Pair2.copy.signature.toString() == "copy(ILjava/lang/String;)Lkettle/sample/Pair2;"` — a real erased JVM descriptor read straight off the metadata object, zero ASM needed for this fact |
| `SourceFile`, `InnerClasses` nesting + static-ness, `PermittedSubclasses`, `ACC_SYNTHETIC`/`ACC_BRIDGE`/`ACC_STATIC` screening | **ASM** (not in `@Metadata` at all) | — | The `KEnumEntry.hasBodyOverride` fallback (Audit 1) is a concrete instance: `Color$GREEN`'s `InnerClasses` entry is the ONLY place that fact lives |
| Type alias reference at a USE site | **`KmType.abbreviatedType`** — the alias reference survives ONLY here; `.classifier` is already the FULLY EXPANDED type | — | **MEASURED** (probe 5): a use of `Name` (`describe`'s `name` param) reports `classifier = Class(kotlin/String)` (expanded) while `abbreviatedType.classifier = TypeAlias(kettle/sample/Name)` (the alias survives) — using `.classifier` and ignoring `.abbreviatedType` reproduces the IR path's expand-at-use-site behavior exactly, per design |
| metadata self class-id ≠ ASM class name | → **shaded jar → refuse** the jar/class with a diagnostic | — | Phase 20 concern; not exercised by the toy (no shaded jar in this spike) |

**Enforcement rule for Phase 20 (stated here per this audit's own charter):** funnel every type/name
resolution through **ONE helper per fact** (one for "erased descriptor", one for "declaration surface", one
for "nesting/static-ness") so the matrix above is enforced in exactly one place in `kettle-metadata-frontend`,
never re-derived ad hoc at each call site.

---

## 6. Audit 3 — `kettle-tasty-emitter/classfile/` pure-vs-orchestrator

15 files, as of this phase (`ls kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/`).
`Measured verdict` is exactly one of `reusable as-is` / `needs a v1.2 caller` / `needs adaptation`.

| File | Class (b→b \| FS) | First-pass verdict | Measured verdict | Evidence |
|---|---|---|---|---|
| `ClassFileEditor.kt` | b→b | reusable as-is | **reusable as-is** | `19-02-SUMMARY.md`: `ClassFileEditor`-family byte helpers used unchanged by the toy assembler's step 3/5; no source edit anywhere in `kettle-tasty-emitter/src/main` (`git status --porcelain -- 'kettle-tasty-emitter/src/main/*'` empty throughout 19-02/19-03) |
| `CompanionClassWriter.kt` | b→b | reusable as-is | **reusable as-is** | `addTastyAttributes(classBytes, uuid16)` called unchanged by `TastyAttributionPass.run` inside the exploded-jar work dir; `DerivedJarAssemblyTest` confirms the resulting `.class` carries a `TASTY` attribute whose 16 bytes match the sibling `.tasty` header UUID |
| `KettleClassFileWriter.kt` | b→b | reusable as-is | **reusable as-is** | unchanged, no `src/main` edit; not directly exercised by the toy (no new root `.class` needed for `Point`/`Box`, both pre-exist in the published jar) but no adaptation required either |
| `JvmDescriptors.kt` | b→b | reusable as-is | **reusable as-is** | pure descriptor helpers, no ASM import, unchanged, `src/main` byte-identical |
| `CaseClassRuntimeBacking.kt` | b→b | reusable as-is | **reusable as-is** | unchanged `apply(spec, hostBytes)` core; not directly exercised by the 2-class toy (neither `Point` nor `Box` needed CASE_CLASS backing on this path — `Point`/`Box` used `PLAIN_ACCESSORS`), but no `src/main` edit at all across 19-02/19-03 |
| `EnumRuntimeBacking.kt` | b→b | reusable as-is | **reusable as-is** | same shape, unchanged, no edit; not exercised by the toy (no enum in `Point`/`Box`) |
| `ModuleFacadeRuntimeBacking.kt` | b→b | reusable as-is | **reusable as-is** | same shape, unchanged, no edit |
| `PlainAccessorRuntimeBacking.kt` | b→b | reusable as-is | **reusable as-is** — **directly exercised, this IS the `Box<T>` toy's own runtime-backing path** | `19-02-SUMMARY.md`: measured `runtimeBacking.backed = [Box.class, Point.class]` with kind `PLAIN_ACCESSORS`, `runtimeBacking.skipped = []` — this exact pass ran unchanged over the exploded published jar |
| `DefaultForwarderRuntimeBacking.kt` | b→b | reusable as-is | **reusable as-is** | unchanged, no edit; not exercised (no defaulted-parameter forwarder needed by `Point`/`Box`) |
| `CtorDefaultForwarderRuntimeBacking.kt` | b→b | reusable as-is | **reusable as-is** | unchanged, no edit; not exercised |
| `OperatorAliasRuntimeBacking.kt` | b→b | reusable as-is | **reusable as-is** | unchanged, no edit; not exercised (no `operator` member in the toy) |
| `RuntimeBackingSpec.kt` | b→b | reusable as-is | **reusable as-is** | pure data + `parse`/`serialize` sidecar text (`SIDECAR_EXTENSION`/`FORMAT_HEADER`); `Scala3TastyEmitter.writeTo` (unchanged) wrote real `.kettle-backing` sidecars into the SAME exploded-jar work dir that `RuntimeBackingPass.run` then walked — confirmed by `DerivedJarAssemblyTest`'s "no `.kettle-backing` sidecar leaks" assertion (they were consumed and deleted) |
| `RuntimeBackingPass.kt` | **FS** | first-pass: "reusable as-is; the new work is the caller assembling the work dir" | **CONFIRMED, reusable as-is** | `19-02-SUMMARY.md`: `RuntimeBackingPass.run(workDir)` needed **ZERO adaptation** to walk an exploded PUBLISHED jar instead of kotlinc's fresh output dir — it already resolves `rootInternalName` relative to whatever dir it is handed; the only real requirement (satisfied by the throwaway assembler's own step ordering) is that the emitter wrote the sidecars into that same dir first. The genuinely new work for Phase 21 is entirely in the **caller** (the real derived-jar assembler), never inside this file |
| `TastyAttributionPass.kt` | **FS** | first-pass: "reusable as-is over an exploded-jar work dir" | **CONFIRMED, reusable as-is** | `19-02-SUMMARY.md`: `TastyAttributionPass.run(workDir)` (= `RuntimeBackingPass.run` then patch every `.class` with its sibling `.tasty`'s UUID) ran UNCHANGED over the exploded toy jar; measured `Report`: `patched=[Box.class, Point.class]`, `created=[]`, `alreadyAttributed=[]` — needs a v1.2 caller (the real assembler), no internal change |
| `TastyAttributionMain.kt` | FS (CLI) | reusable as-is for a CLI, or superseded by a future `kettle-consumer` main | **needs a v1.2 caller** | not exercised by this spike at all (the throwaway assembler calls `TastyAttributionPass.run` directly, bypassing this CLI entry point); Phase 21/23 either reuses this `main(args)` shape for a headless invocation or supersedes it with a dedicated `kettle-consumer` main — either way it is the ONE file in this audit whose future shape is a genuinely open Phase-21/23 scoping question, not a code change to THIS file |

**MRJAR / `module-info.class` / signed-jar hygiene note:** none of these 15 files' behavior with a
multi-release jar (`META-INF/versions/N/`), a `module-info.class`, or a signed jar was exercised by the toy
fixture (a plain, single-release, unsigned jar) — deliberately deferred to **Phase 22 (DJAR-04)**, per
19-CONTEXT.md's own out-of-scope list.

**Confirmation of the research's pre-stated correction:** every b→b (pure `bytes→bytes`) file above is
**reusable as-is**, unchanged; both FS orchestrator passes (`RuntimeBackingPass`, `TastyAttributionPass`) are
**confirmed reusable as-is too** — the "correction" the research predicted (pickler + runtime-backing cores
reuse unchanged; the two orchestrator passes need new consumer-side callers) is validated exactly:
**zero files in this directory need internal adaptation.** The only genuinely open item is
`TastyAttributionMain.kt`'s CLI-entry-point *shape*, a Phase 21/23 caller-design decision, not a defect in
this audit's classification.

---

## 7. Does `kettle-mapper` survive unchanged?

**Yes — completely unchanged. Not even the pre-blessed `KSourceLocation.UNKNOWN` tolerance is needed.**

`KSourceLocation.UNKNOWN` is already the model default for `location` on `KClassDecl`/`KFunctionDecl`/
`KPropertyDecl`/`KTypeAliasDecl`/`KSecondaryConstructor` (`KotlinDecls.kt`), and `kettle-mapper`
(`KotlinToScala3Mapper.kt`) already consumes `location` structurally — every `refuse(...)` call site
(`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:219,230,301,313,...`, 20+ call
sites grepped) just forwards the `KSourceLocation` it was handed straight into
`UnsupportedFeature(construct, kind, fullName, reason, location)`; no mapper logic branches on whether the
location came from IR or from metadata.

**The residual risk named by 19-RESEARCH.md — checked directly against the real code, not assumed:**
`KSourceLocation.toString()` (`UnsupportedFeature.kt:15`) is `if (line <= 0) fileName else "$fileName:$line"`
— when metadata's `line = 0` (the v1.2 degraded value from Audit 1's ONE loss), this ALREADY renders as the
bare file name, `Point.kt`, never the ugly `Point.kt:0`. And `UnsupportedFeature.render()`
(`UnsupportedFeature.kt:132`) is `if (location == KSourceLocation.UNKNOWN) "" else " [at $location]"` — for
the literal `KSourceLocation.UNKNOWN` sentinel the whole `"[at ...]"` clause is omitted entirely. Both
existing formatting paths were **already written defensively enough** for a metadata-sourced,
line-less location, years before this spike measured why that would matter. No mapper message reads poorly
at `line == 0`.

**The hard boundary — restated, not re-opened:** metadata-sourced generics that hit the known
`class X : Interface<Concrete>` (`APPLIEDtpt` / `162`) pickler gap are **REFUSED with the existing
diagnostic** — `12-03-SUMMARY.md`'s measured finding (real scalac's `scala.MatchError: 162` unpickling
Kettle's own applied-class-path-mixin-parent `APPLIEDtpt` shape) is a PRE-EXISTING, IR-path-and-metadata-path
-shared latent gap, not something Phase 19/20 introduces or must fix. **The pickler is not re-opened**
(Phase 12 precedent, carried forward unchanged into v1.2).

---

## 8. What Phase 20 must do

Concrete enough to scope `kettle-metadata-frontend` from THIS section alone:

**Module dependency set:** `kettle-model` + `kotlin-metadata-jvm:2.4.0` + `asm` (+ `asm-tree` iff the
Audit-1/2 annotation-array reads need it — Phase 19 never had to decide this since it built no real reader;
Phase 20 decides at implementation time). `checkFrontendPurity` (already scaffolded, Phase 19) stays green:
no `kotlin-compiler*`/`dotc`/`scala3-` artifact may EVER resolve on any of the four classpaths.

**Extraction order** (mirrors `IrModuleExtractor`'s own two-pass shape, Audit 1/`ARCHITECTURE.md` Q2):
1. Enumerate the jar; bucket `.class` entries by `@Metadata.kind` (`Class` / `FileFacade` /
   `MultiFileClassFacade` / `MultiFileClassPart`), reconstructing `KFileDecl`'s "which classes form one
   file" grouping from `SourceFile` attr + `@JvmMultifileClass` merging (Audit 1's ONE reconstructive fact).
2. Build the classpath-wide classifier resolver FIRST (deferred to Phase 20 by design, per
   19-RESEARCH.md/19-CONTEXT.md) — every `superClass`/`superInterfaces` partition, every `isTypeParameterRef`
   `id → name` resolution, every value-class cross-class read in Audit 1 depends on it existing before any
   single class can be fully mapped.
3. Read each class's `@Metadata` via `readLenient` (NEVER `readStrict` — § 2's policy), producing the
   `KClassDecl`/`KFunctionDecl`/`KPropertyDecl`/etc. tree per Audit 1's per-field table above.
4. Read the ASM-only facts (Audit 2, row 3) in the SAME pass over the same `.class` bytes already opened for
   step 3 — no second jar walk.

**Which `KotlinDecls` fields need the classifier resolver** (Audit 1's `partial` rows): `KClassDecl.superClass`
/ `.superInterfaces` / `.nested` / `.isOuterGeneric`; `KTypeRef.isValueClass` / `.valueClassUnderlying` /
`.valueClassHasExtraSupertype`; `KSealedSubclass.isObject` / `.isTopLevel`.

**Which need an ASM read** (never available in `@Metadata`): `KSourceLocation.fileName` (all of them);
`KEnumEntry.hasBodyOverride` (the `InnerClasses` `<Owner>$<EntryName>` fallback, § Audit 1); the erased
descriptor / `@JvmName` / mangled-name facts ARE actually free via `KmFunction.signature` etc. (Audit 2 row
2) — do NOT ASM-scan for those, read them off the metadata signature object directly.

**Which degrade:** `KSourceLocation.line` only (→ `0`, diagnostic-cosmetic, § Audit 1 losses list).

**The `readLenient` call site and the single module-level diagnostic** (§ 2): ONE call site in
`kettle-metadata-frontend`, wrapping every `KotlinClassMetadata.readLenient(metadata)` invocation for the
whole module; on a too-new `mv`, emit exactly ONE module-level diagnostic (not one per class) the first time
it is detected, then continue normally for every remaining class in the module.

**The differential-test harness's oracle:** the SHIPPED IR-plugin path (`kettle-compiler-plugin` +
`IrModuleExtractor`) is the oracle. Compile the SAME fixture through BOTH paths, diff the resulting
`kettle-model` trees (and/or the emitted `.tasty`), and attribute any divergence to a NAMED construct —
Audit 1's per-field table above is the pre-built checklist of where a divergence is EXPECTED (the `partial`
rows) versus a genuine bug (any `full` row that diverges).

**Named constraints carried forward, unconditionally:**
- No pickler change (§ 7) — a metadata-sourced generic hitting `APPLIEDtpt`/`162` is refused with the
  EXISTING diagnostic, exactly like the IR path.
- The source-of-truth matrix (§ 5) is enforced by ONE helper per fact, never re-derived ad hoc.
- `kettle-mapper`/`kettle-tasty-emitter` `src/main` stay byte-unchanged; only NEW CALLERS are added (§ 6).
- Carry forward the 3.8.4-only bare-`.tasty` compile-time-resolution hazard (§ 1) as an explicit Phase 22/23
  design constraint: the real derived-jar assembler (Phase 21) must never leave an un-backed `.tasty` file
  reachable on a consumer's classpath without its matching attributed `.class` — on 3.3.8 this is harmless
  (bare `.tasty` is inert), but on 3.8.4 it is a LATENT misleading-compile-success-then-runtime-crash trap
  specific to that leg.

---

## 9. Evidence index

| Claim | Test class | Recorded in |
|---|---|---|
| Rung-3 derived-jar execution, both legs; `skipped.isEmpty()`; TASTY-vs-Java-shape discriminator | `ConsumerJarProofTest` | `19-02-SUMMARY.md` |
| Derived-jar structural shape (`TASTY` attribute UUID match, no sidecar leak, no root-`.class` duplication) | `DerivedJarAssemblyTest` | `19-02-SUMMARY.md` |
| Reader ceiling, the 4-point skew matrix, `readLenient`/`readStrict` contrast, stripped/Java-shape controls | `MetadataVersionGroundTruthTest` (PERMANENT) | `19-03-SUMMARY.md` |
| All 7 Audit-1 "measure first" probe answers | `MetadataSurfaceProbeTest` | `19-03-SUMMARY.md` |
| Rung-3 published-jar harness proof; the falsifiable Java-interop "before" control | `ConsumerJarOracleSmokeTest` | `19-01-SUMMARY.md` |
| Toy fixture hygiene (`dev.kettle`-free, no stray TASTY bytes) | `ToyFixtureHygieneTest` | `19-01-SUMMARY.md` |
| Module topology / `checkFrontendPurity` / denylist tripwire proof | — (Gradle task green) | `19-01-SUMMARY.md` |
| `kettle-mapper` location-formatting behavior (`KSourceLocation.toString`, `UnsupportedFeature.render`) | — (direct source read, this plan) | `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt:15,132`; § 7 above |
| The `APPLIEDtpt`/`162` pickler boundary (pre-existing, not re-opened) | `InterfaceDelegationAcceptanceTest` (the generic-supertype finding) | `12-03-SUMMARY.md` |

---

*Phase: 19-consumer-side-feasibility-spike*
*Verdict rendered: 2026-09-04*
