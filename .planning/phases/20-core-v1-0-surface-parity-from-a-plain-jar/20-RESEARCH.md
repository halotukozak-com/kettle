# Phase 20: Core v1.0 Surface Parity from a Plain Jar - Research

**Researched:** 2026-09-04
**Domain:** `kotlin-metadata-jvm` + ASM extraction front-end (mirror of `IrModuleExtractor`), classpath-wide
classifier resolution, differential-equivalence testing against a shipped compiler-plugin oracle
**Confidence:** HIGH for what to build and in what order (19-SPIKE-VERDICT.md §8 + ARCHITECTURE.md Q2 already
measured/derived this); HIGH for the `kotlin-metadata-jvm` API surface (Context7 + official kotlinlang API
docs, cross-checked against the pinned `2.4.0`'s own measured behavior in `19-03-SUMMARY.md`); MEDIUM for the
exact differential-harness module placement and the `MemberKind` open question below (reasoned from source,
not yet measured against the real API).

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Locked by measurement — `19-SPIKE-VERDICT.md` §8 ("What Phase 20 must do")**

This section IS the technical spec. Restated here as locked, not re-derived:

- **Module dependency set:** `kettle-model` + `org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.0` +
  `asm` (the same pin `kettle-tasty-emitter` uses). Whether `asm-tree` is ALSO needed (for
  annotation-array reads) is decided at implementation time — Phase 19 never had to answer this
  since it built no real reader.
- **`checkFrontendPurity` stays green** — no `kotlin-compiler*` / `dotc` / `scala3-` artifact may
  EVER resolve on `kettle-metadata-frontend`'s four classpaths (already scaffolded in Phase 19,
  `19-01`).
- **Extraction order** (mirrors `IrModuleExtractor`'s own two-pass shape):
  1. Enumerate the jar; bucket `.class` entries by `@Metadata.kind` (`Class` / `FileFacade` /
     `MultiFileClassFacade` / `MultiFileClassPart`); reconstruct `KFileDecl`'s file-grouping from
     the ASM `SourceFile` attribute + `@JvmMultifileClass` merging (the one genuinely
     reconstructive fact — no `IrFile` exists on this path).
  2. Build the **classpath-wide classifier resolver FIRST**, before any single class is fully
     mapped — every `superClass`/`superInterfaces` partition, every `isTypeParameterRef`
     `id → name` resolution, every value-class cross-class read depends on it existing.
  3. Read each class's `@Metadata` via `KotlinClassMetadata.readLenient` — **NEVER
     `readStrict`** (Blocker B's pinned policy) — producing the `KClassDecl`/`KFunctionDecl`/
     `KPropertyDecl`/etc. tree per the Audit-1 field table.
  4. Read the ASM-only facts in the SAME pass over the SAME already-open `.class` bytes — no
     second jar walk.
- **Fields needing the classifier resolver** (Audit 1 `partial` rows): `KClassDecl.superClass` /
  `.superInterfaces` / `.nested` / `.isOuterGeneric`; `KTypeRef.isValueClass` /
  `.valueClassUnderlying` / `.valueClassHasExtraSupertype`; `KSealedSubclass.isObject` /
  `.isTopLevel`. (Most of these belong to constructs Phase 21/22 add — the resolver is built
  fully general NOW so those phases don't re-touch it.)
- **Fields needing an ASM read** (never in `@Metadata`): `KSourceLocation.fileName` (all of
  them); `KEnumEntry.hasBodyOverride` (Phase 21's concern, but the `InnerClasses` fallback
  mechanism is the resolver-adjacent infrastructure this phase's ASM pass sets up).
- **Fields that are free via the metadata signature object — do NOT ASM-scan for these:** erased
  descriptor / `@JvmName` / mangled name, via `KmFunction.signature` /
  `KmProperty.getterSignature`/`setterSignature`/`fieldSignature` directly.
- **The one degrading field:** `KSourceLocation.line` → `0` (diagnostic-cosmetic only; verdict §7
  measured that `UnsupportedFeature.toString()`/`.render()` already handle `line=0` and
  `UNKNOWN` gracefully — no mapper change needed).
- **`readLenient` call site:** exactly ONE call site in `kettle-metadata-frontend`, wrapping every
  `readLenient` invocation for the whole module. Phase 20 only needs it to not crash (its own
  fixtures are all pinned-version); the "emit exactly one module-level diagnostic on a too-new
  `mv`" *policy* is EXTRACT-04's job (Phase 22) — but route every read through this one site now
  so Phase 22 has a single place to add the diagnostic later.
- **Differential-test oracle:** the shipped IR-plugin path (`kettle-compiler-plugin` +
  `IrModuleExtractor`) is the oracle. Compile the SAME fixture through both paths, diff the
  resulting `kettle-model` trees (and/or emitted `.tasty`); any divergence is attributed to a
  named construct. Audit 1's per-field table (in the verdict) is the pre-built checklist of where
  a divergence is EXPECTED (`partial` rows) vs. a genuine bug (any `full` row that diverges).
- **Source-of-truth matrix enforcement (Audit 2):** funnel every type/name resolution through ONE
  helper per fact (one for "erased descriptor", one for "declaration surface", one for
  "nesting/static-ness") — never re-derive ad hoc at each call site.
- **Named constraints, unconditional:** no pickler change (a metadata-sourced generic hitting
  `APPLIEDtpt`/`162` is refused with the EXISTING diagnostic, exactly like the IR path — Phase 12
  precedent, not re-opened); `kettle-mapper`/`kettle-tasty-emitter` `src/main` stay byte-unchanged,
  only NEW CALLERS are added; carry forward the 3.8.4-only bare-`.tasty` compile-time-resolution
  hazard as a named Phase 21/22/23 design constraint (not this phase's problem to solve, but the
  real derived-jar assembler, Phase 21, must never leave an un-backed `.tasty` reachable).

**Fixture shapes for the 4 required both-legs constructs (success criterion 3)**
- **Plain class:** `class Point(val x: Int, val y: Int)` — reuse the SAME shape as the Phase 19
  toy (already proven end-to-end through the derived-jar path in `19-02`), or a close sibling;
  the point is continuity with the spike's own evidence, not novelty.
- **Generic class with `in`/`out` variance:** a NEW fixture, e.g. `class Box<out T>(val value: T)`
  plus a consumer/producer pair (`class Sink<in T>`) — must exercise BOTH variance directions,
  since `19-03`'s probe only measured `out` on `Out<out T>`.
  contravariant use.
- **Object / companion object:** a plain `object Registry { fun greet(): String = ... }` plus a
  class with a companion (`class Widget { companion object { fun create(): Widget = Widget() } }`).
- **Top-level function + property + `@JvmMultifileClass` facade:** at least 2 files under
  `@file:JvmName("Utils")` `@file:JvmMultifileClass` merging into one facade, each with a
  top-level `fun` and `val`, so the facade-vs-part `jvmOwnerInternalName` distinction (Audit 1) is
  genuinely exercised, not simulated.
- These fixtures live in a NEW fixture source set (this phase's construct set is broader than
  Phase 19's minimal 2-class toy) — parallel to, not a replacement for, `kettle-testkit`'s existing
  `toyFixture`/`toyFixtureOld` source sets from Phase 19.

**Bookkeeping discipline (tracked past bug — carried forward)**
- Phase 20 requirement IDs: EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06,
  CPARITY-01. Non-closing plans carry `requirements: []`; only the designated closing plan ticks
  all six, and only after all 5 success criteria hold with evidence.
- Hand-verify `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` after every `gsd-tools` call (the tool
  has corrupted these files in every phase so far this milestone — drops the milestone column,
  clobbers frontmatter with stale text).
- Sequential plan execution (concurrent-Gradle-build hazard) — same as every v1.2 phase.
- Both matrix legs (3.3.8 + 3.8.4) for every rung-3 measurement — the v1.1 fast-leg lever does not
  carry into v1.2.

### Claude's Discretion
- Plan decomposition (how many plans; how the resolver / extraction passes / ASM-fact reads /
  differential harness / the 4 fixture constructs / purity-guard maintenance are grouped).
- Whether `asm-tree` is added, decided against the actual annotation-array reads needed.
- Exact internal shape of the classifier resolver (data structures, caching, jar-index format).
- Exact differential-diff mechanics (tree equality vs. structural diff vs. `.tasty`-byte diff) —
  whichever most cheaply and reliably attributes a divergence to a named construct.
- Whether the "one helper per fact" enforcement (Audit 2) is a shared object, an extension
  function set, or something else — the constraint is ONE call site per fact category, not a
  specific Kotlin idiom.

### Deferred Ideas (OUT OF SCOPE)
- Data classes / enums / sealed hierarchies + the real derived-jar assembler — Phase 21.
- Extension functions / context parameters / `Mirror` / the EXTRACT-04 diagnostic-emission policy
  — Phase 22.
- Gradle artifact-transform delivery — Phase 23.
- Arrow-as-plain-jar validation + v1.1 fidelity reach — Phase 24.
- MRJAR / signed-jar / `module-info.class` hygiene — explicitly deferred to Phase 22 (DJAR-04) by
  the verdict itself, not exercised by this phase's plain fixtures.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| EXTRACT-01 | Reads `@Metadata` (via `kotlin-metadata-jvm`) and reconstructs the declaration surface (kind, type params w/ variance/reified, supertypes w/ type args, functions, properties, ctors, visibility incl. `internal`, modality, `isData`/`isValue`/`isInner`, enum entries, `sealedSubclasses`, companion, nested classes). | `19-SPIKE-VERDICT.md` Audit 1 (field-by-field) + this doc's full `kotlin-metadata-jvm` API tables (§ Standard Stack) give every field name/type needed to write the extractor's action blocks; § Architecture Patterns gives the extraction order and the `IrModuleExtractor` mirror structure. |
| EXTRACT-02 | Reads `.class` bytecode via ASM for JVM-level facts `@Metadata` omits: erased descriptor/`@JvmName`/mangled name, `SourceFile`, `InnerClasses` nesting+static-ness, `ACC_SYNTHETIC`/`ACC_BRIDGE` screening, `PermittedSubclasses`. | § ASM-Level Facts below gives the exact `ClassNode`/`InnerClassNode` fields and clarifies erased-descriptor facts are metadata-signature-sourced, NOT ASM-sourced (Audit 2 row 2) — narrowing what EXTRACT-02's ASM reads actually need to cover. |
| EXTRACT-03 | Classpath-wide classifier resolver: index every jar entry up front, resolve transitive supertypes from other jars, class-vs-interface known, unresolved = located skip-with-warning. | § The Classpath-Wide Classifier Resolver gives a concrete index design (no existing scanning library in `gradle/libs.versions.toml` — build from `java.util.zip.ZipFile`/`JarFile` enumeration), and the class-vs-interface decision rule (metadata `KmClass.kind` when present, ASM `ACC_INTERFACE` fallback for a `@Metadata`-less classifier). |
| EXTRACT-05 | Differential test: compiles a fixture both ways (IR-plugin path as oracle), diffs `kettle-model`. | § The Differential-Test Harness identifies the EXISTING reusable oracle (`KettleCompilation.compile` in `kettle-compiler-plugin/src/test`), the ONE-COMPILE-TWO-PATHS design (kctfork's own `outputDirectory` feeds the metadata front-end directly since Kettle's `IrGenerationExtension` never mutates bytecode), the module-placement constraint (`checkFrontendPurity` forbids this from living inside `kettle-metadata-frontend`), and a structural-equality diff mechanic (every `kettle-model` type is a plain `data class`, so `==`/`assertEquals` already gives a field-wise diff for free). |
| EXTRACT-06 | `checkFrontendPurity` Gradle task; `kotlin-metadata` denylisted on `checkModelPurity`. | Both ALREADY EXIST and are green (Phase 19, `19-01`) — no new research needed; this doc's § Wave 0 Gaps notes the one new dependency wrinkle (`asm-tree` moving from test-only to `implementation`) that must not trip the denylist (it doesn't — `asm`/`asm-tree` are deliberately excluded from `forbiddenFrontendArtifacts`). |
| CPARITY-01 | Core v1.0 surface consumed from a plain published jar compiles `-Werror` and EXECUTES, both legs, for the 4 fixture constructs. | § Fixture Buildability confirms the existing `toyFixture` Gradle source-set pattern extends cleanly to all 4 constructs including the `@JvmMultifileClass` case (ordinary same-source-set multi-file compilation, no new Gradle mechanism); § Validation Architecture maps each construct to a reused/extended `ConsumerJarOracle` + Phase 19's throwaway `DerivedJarAssembler`, now fed the REAL metadata front-end's `KModule` instead of the hand-built `ToyKModule`. |

</phase_requirements>

## Summary

Everything genuinely uncertain about *what* to build was already answered by `19-SPIKE-VERDICT.md` §4-§8 —
this research does not re-derive that. What was still missing for the planner to write concrete `<action>`
blocks is the **full `kotlin-metadata-jvm` API surface** (the verdict only probed 7 specific facts, not the
whole `Km*` type inventory), the **exact ASM-level API** for the JVM-only facts, a **concrete design for the
classpath-wide classifier resolver** (no scanning library exists in this repo — it's a from-scratch
`ZipFile`-enumeration index), the **exact `@JvmMultifileClass` facade/part metadata shape**
(`MultiFileClassFacade.partClassNames` / `MultiFileClassPart.facadeClassName`), and — the single most
load-bearing new finding — an **already-built, reusable "run the IR path and capture its `KModule`" harness**
(`KettleCompilation.compile` in `kettle-compiler-plugin/src/test`) whose compiled-output directory can be fed
straight into the new metadata front-end for the SAME fixture, making the differential test a single kotlinc
invocation compared two ways rather than two separate builds.

**Primary recommendation:** build `kettle-metadata-frontend`'s extraction pipeline as a literal structural
mirror of `IrModuleExtractor` (same `extract → extractFile → extractClass → extractFunction/extractProperty →
toKTypeRef` shape, same helper functions renamed to their metadata sources), reading every full-confidence
`Km*` field directly per this doc's tables, funneling the 3 partial/reconstructive fact categories through the
classifier resolver, and placing the differential test in `kettle-compiler-plugin/src/test` (the only module
that can legally depend on both the real kotlinc harness and the new frontend without touching
`checkFrontendPurity`).

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|---------------|
| `org.jetbrains.kotlin:kotlin-metadata-jvm` | `2.4.0` (already pinned, `gradle/libs.versions.toml`) | Reads `@kotlin.Metadata` into `KmClass`/`KmPackage`/`KmFunction`/`KmProperty`/`KmType`/etc. | Official JetBrains standalone library for compiler-free metadata reading; already proven end-to-end by Phase 19's `MetadataVersionGroundTruthTest`/`MetadataSurfaceProbeTest` against the real toy jar. |
| `org.ow2.asm:asm` | `9.10.1` (already pinned, matches `kettle-tasty-emitter`'s pin) | Low-level `.class` byte reads (`SourceFile`, `InnerClasses`, flags, `PermittedSubclasses`). | Already Kettle's own bytecode-manipulation library; reusing the pin avoids a second ASM version on the classpath. |
| `org.ow2.asm:asm-tree` | `9.10.1` (same pin as `asm`, already a `testImplementation` dep of `kettle-metadata-frontend`) | The `ClassNode`/`AnnotationNode`/`InnerClassNode` convenience tree API — needed to extract the raw `@Metadata` annotation off a class's bytes (the `k`/`mv`/`d1`/`d2`/`xs`/`pn`/`xi` fields) AND to read `SourceFile`/`InnerClasses`/`permittedSubclasses` as plain fields instead of hand-writing a `ClassVisitor`. | **Recommendation, resolving the CONTEXT.md "Claude's Discretion" item:** move `asm-tree` from `testImplementation` to `implementation` in `kettle-metadata-frontend/build.gradle.kts`. Phase 19's own `MetadataFixtures.kt` (test scope) already uses `ClassNode`/`AnnotationNode` for exactly this recipe (the official kotlinlang-documented pattern, verified below) — the front-end's `src/main` needs the identical capability, not a different one. `checkFrontendPurity`'s denylist deliberately excludes `"asm"` already, so this addition trips nothing. |

### Version verification

```bash
$ grep -A1 'kotlinMetadataJvm\|^asm =' gradle/libs.versions.toml
kotlinMetadataJvm = "2.4.0"
asm = "9.10.1"
```
Both are Kettle's own already-pinned production versions (not a test-matrix knob) — no bump needed for this
phase. `kotlin-metadata-jvm 2.4.0`'s reader ceiling is independently pinned and CI-tripwired by
`MetadataVersionGroundTruthTest` (`MetadataReaderCeiling.LATEST_STABLE_SUPPORTED = [2, 4, 0]`, Phase 19).

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Hand-rolled `ZipFile`-enumeration classpath index | A general-purpose classpath-scanning library (e.g. ClassGraph) | **Rejected** — no such library exists in `gradle/libs.versions.toml`, and adding one is a NEW purity-review surface (`checkFrontendPurity`'s denylist would need auditing for anything the library itself pulls in transitively). The resolver's actual job (index every `.class` entry's internal name → `@Metadata` kind, resolve a classifier lazily) is small enough that a from-scratch `ZipFile`/`JarFile` walk plus a `Map<String, ...>` is simpler and has zero new dependency-purity risk. |
| ASM `ClassNode` tree API for the whole extraction pass | Raw `ClassVisitor`/`AnnotationVisitor` (the style every existing `kettle-tasty-emitter/classfile/*.kt` file uses for its own narrow reads) | The existing codebase's convention is visitor-style for narrow, single-fact reads (e.g. one `ACC_STATIC` check). The metadata front-end's ASM pass needs SEVERAL facts off the SAME class in one pass (`SourceFile`, `InnerClasses`, `ACC_SYNTHETIC`/`ACC_BRIDGE` per member, `permittedSubclasses`) — `ClassNode`'s plain-field API is a better fit here and is already the pattern Phase 19's `MetadataFixtures.kt` established for the `@Metadata` annotation read itself. Recommend `ClassNode` for this module; the visitor style stays appropriate for `kettle-tasty-emitter`'s narrow patch-time reads. |

## Architecture Patterns

### Recommended extraction shape — literal structural mirror of `IrModuleExtractor`

`IrModuleExtractor.kt` (706 lines, `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/`) has this
shape; the new `MetadataModuleExtractor` (or whatever name the planner picks) should mirror it 1:1, function
for function, so every future maintainer can diff the two side by side:

```
extract(module) -> KModule                      // IR: module.files.map(::extractFile)
                                                  // metadata: jar entries grouped into "files" (below)
  extractFile(file) -> KFileDecl                 // IR: partitions IrFile.declarations by type
                                                  // metadata: one KFileDecl per (Class-kind .class OR
                                                  //   FileFacade OR MultiFileClassPart) grouped by ASM
                                                  //   SourceFile; jvmFacadeInternalName resolved per below
    extractClass(pkg, class, owner) -> KClassDecl  // IR: reads IrClass fields directly
                                                    // metadata: reads KmClass fields directly (§ below);
                                                    //   RECURSES into KmClass.nestedClasses exactly as IR
                                                    //   recurses into IrClass declarations
      extractFunction(fn) -> KFunctionDecl         // IR: partitions IrFunction.parameters by IrParameterKind
                                                    // metadata: reads KmFunction fields directly — no
                                                    //   partition needed, receiver/context are already
                                                    //   separate first-class fields (§ below)
      extractProperty(prop) -> KPropertyDecl       // IR: reads getter/backing-field type
                                                    // metadata: reads KmProperty.returnType directly
    toKTypeRef(type) -> KTypeRef                   // IR: IrType -> classifier dispatch
                                                    // metadata: KmType -> KmClassifier dispatch (§ below)
```

**Do not invent a different shape.** `ARCHITECTURE.md` Q2 and `19-SPIKE-VERDICT.md` Audit 1 already did the
field-by-field mapping for every fact `IrModuleExtractor` reads — this document's job is to supply the API
names those mappings need, not to re-derive the mapping itself (already cited per-field in Audit 1 — read that
table alongside this one).

### Pattern 1: `KotlinClassMetadata` is a sealed class — the extraction entry point is a `when`

```kotlin
// Source: Context7 /websites/kotlinlang, "Parse Kotlin Metadata with readLenient"
val metadata = KotlinClassMetadata.readLenient(annotationData) // NEVER readStrict (Blocker B)
when (metadata) {
    is KotlinClassMetadata.Class -> metadata.kmClass                 // kind=Class: ordinary class/interface/object/enum
    is KotlinClassMetadata.FileFacade -> metadata.kmPackage           // kind=FileFacade: plain top-level file
    is KotlinClassMetadata.MultiFileClassFacade -> metadata.partClassNames // kind=MultiFileClassFacade: @JvmMultifileClass facade
    is KotlinClassMetadata.MultiFileClassPart -> metadata.kmPackage to metadata.facadeClassName // kind=MultiFileClassPart
    is KotlinClassMetadata.SyntheticClass -> Unit /* lambdas, $DefaultImpls — skip, not a declaration */
    is KotlinClassMetadata.Unknown -> Unit /* unrecognized kind — skip-with-warning per Blocker B policy */
}
```

Full field inventory for each case (from the official kotlinlang API docs, WebFetch-verified against the
current `kotlinx-metadata-jvm` API reference, 2026-09-04):

| `KotlinClassMetadata` subtype | Fields |
|---|---|
| `Class` | `var kmClass: KmClass` |
| `FileFacade` | `var kmPackage: KmPackage` |
| `MultiFileClassFacade` | `var partClassNames: List<String>` — JVM internal names of the combined part classes |
| `MultiFileClassPart` | `var kmPackage: KmPackage`, `var facadeClassName: String` — JVM internal name of the corresponding facade |
| `SyntheticClass` | `var kmLambda: KmLambda?`, `val isLambda: Boolean` |
| `Unknown` | `var version: JvmMetadataVersion`, `var flags: Int` (no declaration content) |
| (all subtypes, inherited) | `abstract var version: JvmMetadataVersion`, `abstract var flags: Int` |

### Pattern 2: `@JvmMultifileClass` facade/part merging — the concrete mechanics

- A `MultiFileClassFacade` `.class` (the one named after `@file:JvmName("Utils")`) carries **no
  declarations of its own** — only `partClassNames`, the JVM internal names of every part class
  (e.g. `["kettle/sample/Utils__AFileKt", "kettle/sample/Utils__BFileKt"]`).
- Each `MultiFileClassPart` `.class` carries a REAL `KmPackage` (its own `functions`/`properties`/
  `typeAliases`) exactly like an ordinary `FileFacade`, PLUS `facadeClassName` pointing back at the
  facade's JVM internal name (`"kettle/sample/Utils"`).
- **Routing rule for `jvmOwnerInternalName` / `jvmFacadeInternalName`:** every top-level function/property
  read off a part's `KmPackage` must have `jvmOwnerInternalName` set to the **facade's** internal name
  (`part.facadeClassName`), never the part's own internal name — this is the exact fact
  `IrModuleExtractor.jvmFacadeInternalName()`'s KDoc already documents measuring (08-02): *"a
  `@file:JvmMultifileClass` facade — not either part class — carries the public static forwarders a
  runtime-backing forwarder must target."* The metadata path gets this for free via `facadeClassName`
  instead of `getFileClassInfo()`.
- **File-grouping resolution (the KFileDecl-per-source-file question):** `IrModuleExtractor` produces
  ONE `IrFile`/`KFileDecl` per original `.kt` source file even under `@JvmMultifileClass` (Fir2Ir still
  sees the two source files as separate `IrFile`s; only the JVM-level facade merges them). To structurally
  match the oracle for the differential test, the metadata path MUST do the same: **one `KFileDecl` per
  `MultiFileClassPart`** (using that part's OWN ASM `SourceFile` attribute for `fileName`), each with
  `jvmFacadeInternalName = part.facadeClassName` — NOT one merged `KFileDecl` per facade. This resolves an
  otherwise-ambiguous modeling choice the CONTEXT.md fixture description left open.
- A `MultiFileClassFacade` `.class` itself becomes zero `KFileDecl`s — it has no declarations, only routing
  metadata already consumed via `partClassNames`.

### Pattern 3: The classpath-wide classifier resolver

No classpath-scanning library exists in this repo (`grep -c 'testFixtures\|classgraph\|reflections' gradle/libs.versions.toml` → 0). Build a small, purpose-built index:

```kotlin
// Sketch — not prescriptive on exact types, per CONTEXT.md's "Claude's Discretion: exact internal shape"
class ClasspathIndex private constructor(
    private val entries: Map<String, JarEntryLocation>, // JVM internal name -> which jar + entry path
) {
    // Resolved LAZILY (not eagerly parsed) — only classifiers actually referenced need a full @Metadata read.
    fun resolve(internalName: String): ResolvedClassifier? { ... }

    companion object {
        // ONE upfront pass: java.util.zip.ZipFile / java.util.jar.JarFile enumeration of every jar on the
        // classpath (the dependency jar itself + every transitive jar Phase 20's fixtures need — kotlin-stdlib
        // at minimum), collecting entry.name -> jar mapping. No .class bytes are read at this stage.
    }
}

sealed interface ResolvedClassifier {
    data class KotlinAuthored(val kmClass: KmClass, val jarEntry: JarEntryLocation) : ResolvedClassifier
    data class JavaOrMetadataless(val asmNode: ClassNode, val jarEntry: JarEntryLocation) : ResolvedClassifier
    // "unresolved" is the ABSENCE of an entry — the caller must skip-with-warning per EXTRACT-03, never crash
}
```

**Class-vs-interface, concretely (the exact question `additional_context` asked to clarify):**
- For a classifier that resolves to a `KotlinAuthored` entry: `KmClass.kind == ClassKind.INTERFACE` is
  authoritative (the metadata self-declares its kind) — no ASM read needed for THIS classifier.
- For a classifier that resolves to `JavaOrMetadataless` (no `@Metadata` at all — a plain Java class, or a
  Kotlin class compiled by a version too old to carry metadata at all, which does not arise in Phase 20's
  fixtures but the resolver must not crash on it): ASM `(access and Opcodes.ACC_INTERFACE) != 0` on the
  already-open `ClassNode` is the fallback — this is the ONLY place `ACC_INTERFACE` is needed, since every
  Kotlin-authored classifier already self-reports its kind via metadata.
- **Unresolved classifier** (referenced but not found in any indexed jar — e.g. a transitive dependency not
  on the fixture's test classpath): per EXTRACT-03, this is a **located skip-with-warning**, never a crash —
  the class/member that referenced it is refused with a diagnostic naming the missing classifier, mirroring
  the project's established "skip with warning, never abort" contract (`ARCHITECTURE.md` Anti-Pattern list;
  `IrModuleExtractor`'s own 08-01 precedent for a single unsupported declaration).

**What needs indexing, concretely, for Phase 20's own fixtures:** the dependency jar itself (the toy fixture
jar) plus `kotlin-stdlib` (for `kotlin.Any`/`kotlin.Unit`/etc. classifier resolution — every class implicitly
or explicitly references `kotlin/Any`). Phase 20's fixtures do not need a THIRD jar, but the resolver must be
written generally (index N jars, not 2) since Phase 21+ and the real Arrow validation (Phase 24) will need
more.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Reading the `@kotlin.Metadata` annotation's raw fields (`k`/`mv`/`d1`/`d2`/`xs`/`pn`/`xi`) off a `.class`'s bytes | A hand-written `AnnotationVisitor` that manually extracts each key | The `ClassNode`/`AnnotationNode` recipe already in `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt` (Phase 19) — `classNodeOf` + `metadataAnnotation()` + `reconstructMetadataAnnotation()` — is the OFFICIAL kotlinlang-documented pattern (Context7-verified, same code shape) and already proven against the real pinned toy jar. | Reinventing this risks a subtly wrong annotation-value extraction (e.g. missing the `mv`/`d1`/`d2` array-vs-scalar distinction) that Phase 19 already got right and tested. |
| A general classpath/dependency scanner | A full third-party classpath-scanning library | The purpose-built `ClasspathIndex` sketch above (§ Pattern 3) | No such library exists in this repo's dependency graph today, and the resolver's actual requirement (index `.class` entries, lazily resolve a classifier) is small — adding a general scanner is a disproportionate new dependency-purity review surface for `checkFrontendPurity`. |
| A structural-diff / tree-diff library for the differential test | A generic JSON-diff or reflection-based deep-diff library | Plain Kotlin `data class` structural equality (`==`/`assertEquals`) — EVERY `kettle-model` type (`KModule`, `KFileDecl`, `KClassDecl`, `KFunctionDecl`, `KPropertyDecl`, `KTypeRef`, etc., confirmed by direct read of `KotlinDecls.kt`) is a plain `data class` with value-based `equals`/`hashCode` already generated by the Kotlin compiler | A diff library adds a dependency and indirection for a job Kotlin's own `data class` already does for free; the only real work is NORMALIZING the two trees first (dropping/zeroing the fields Audit 1 marks as expected-divergent, e.g. `KSourceLocation.line`) before comparing, which a diff library would not save you from either. |

**Key insight:** almost nothing in this phase needs new infrastructure beyond what Phase 19 already built and
proved (the `@Metadata` ASM recipe, `ConsumerJarOracle`, the throwaway `DerivedJarAssembler` shape) — the
genuinely new work is the resolver (small, purpose-built) and the extraction logic itself (a mechanical,
field-by-field mirror of `IrModuleExtractor`, per Audit 1).

## The Full `kotlin-metadata-jvm` API Surface

WebFetch-verified against the official kotlinlang API reference (`kotlinlang.org/api/kotlinx-metadata-jvm/...`,
`kotlin.metadata` package), 2026-09-04. This is the FULL field inventory beyond the 7 facts `19-03-SUMMARY.md`
specifically probed — use this table to write concrete `<action>` blocks; do not re-derive field names from
training-data guesses (Anti-Pattern 4, `ARCHITECTURE.md`).

### `KmClass`

| Field | Type | Notes for Phase 20 |
|---|---|---|
| `name` | `ClassName` (= `String`) | The class's own JVM internal name, slash-package/dot-nested (e.g. `kettle/sample/Widget.Companion`) — this class's OWN self-identification, usable to cross-check against the ASM `ClassNode.name` for the "shaded jar" mismatch-detection row (Audit 2). |
| `kind` | `ClassKind` | `CLASS` / `INTERFACE` / `ENUM_CLASS` / `ENUM_ENTRY` / `ANNOTATION_CLASS` / `OBJECT` / `COMPANION_OBJECT` |
| `typeParameters` | `MutableList<KmTypeParameter>` | direct read → `KClassDecl.typeParameters` |
| `supertypes` | `MutableList<KmType>` | flat list, partition per § Pattern 3 above |
| `functions` | `MutableList<KmFunction>` | direct read; only DECLARED members (Audit 1 — no fake-override filtering needed) |
| `properties` | `MutableList<KmProperty>` | direct read |
| `constructors` | `MutableList<KmConstructor>` | `.filter { !it.isSecondary }.first()` for primary, `.filter { it.isSecondary }` for `secondaryConstructors` |
| `nestedClasses` | `MutableList<String>` | simple/relative names — resolve each via the classifier resolver and recurse, exactly as `IrModuleExtractor.extractClass`'s own nested recursion |
| `sealedSubclasses` | `MutableList<ClassName>` | baked into metadata identically to IR (Audit 1) |
| `kmEnumEntries` | `MutableList<KmEnumEntry>` | names; `hasBodyOverride` needs the ASM `InnerClasses` fallback (Audit 1) |
| `companionObject` | `String?` | simple name of the companion, if any — alternative/cross-check to `isCompanion` on the nested entry itself |
| `versionRequirements` | `MutableList<KmVersionRequirement>` | not needed by Phase 20's surface |
| `isInner` | `Boolean` | direct → `KClassDecl.isInner` |
| `isData` | `Boolean` | direct → `KClassDecl.isData` |
| `isValue` | `Boolean` | direct → `KClassDecl.isValueClass` / `KTypeRef.isValueClass` |
| `isExpect` | `Boolean` | not modeled — Phase 20 has no `expect`/`actual` scope |
| `isExternal` | `Boolean` | not modeled |
| `isFunInterface` | `Boolean` | not modeled (fun interfaces out of v1.0/v1.1 scope already) |
| `visibility` | `Visibility` | direct → `KClassDecl.visibility`, see § Visibility mapping below |
| `modality` | `Modality` | `FINAL` / `OPEN` / `ABSTRACT` / `SEALED` — direct → `isAbstract`/`isSealed` per IR's own rule (`modality == ABSTRACT || SEALED || kind == INTERFACE`) |
| `annotations` | `MutableList<KmAnnotation>` | not modeled by `KotlinDecls.kt` today |
| `typeAliases` | `MutableList<KmTypeAlias>` | class-nested type aliases — `KTypeAliasDecl` today is top-level-only per `KFileDecl.topLevelTypeAliases`; a class-nested one is out of Phase 20's modeled surface (note for planner: confirm whether any fixture needs this — the CONTEXT.md fixture list does not) |
| `inlineClassUnderlyingPropertyName` / `inlineClassUnderlyingType` | `String?` / `KmType?` | value-class underlying — Phase 21's `VALCLASS`-style concern, not this phase's core surface, but note this is a MORE DIRECT source than "resolve then read the single ctor param" if it holds up under a quick probe |
| `compilerPluginMetadata`, `moduleName`, `isCompiledInCompatibilityMode`, `hasMethodBodiesInInterface`, `hasAnnotationsInBytecode`, `hasEnumEntries`, `anonymousObjectOriginName`, `localDelegatedProperties` | — | not needed by Phase 20's core surface |

### `KmFunction`

| Field | Type | Notes |
|---|---|---|
| `name` | `String` | direct |
| `typeParameters` | `MutableList<KmTypeParameter>` | direct |
| `valueParameters` | `MutableList<KmValueParameter>` | direct — already excludes receiver/context (they are separate fields, unlike IR's flat `parameters` list needing a `kind`-partition) |
| `returnType` | `KmType` (`lateinit`) | direct |
| `receiverParameterType` | `KmType?` | direct → `KFunctionDecl.extensionReceiver` (still needs `receiverName()`-style synthesis since metadata carries no receiver NAME, only its type — Audit 1) |
| `contextParameters` | `MutableList<KmValueParameter>` | **NAMED, Kotlin 2.2+ metadata** — direct → `KFunctionDecl.contextParameters`, and (unlike the receiver) these ARE named in metadata, so no synthesis needed, matching IR's behavior exactly. Older-jar metadata may carry only the deprecated, UNNAMED `contextReceiverTypes` instead — Audit 1 flags reading both is safest, though Phase 20's own fixtures are all on the pinned 2.4.0 metadata version so this only matters for forward-compat robustness, not for this phase's fixtures. |
| `visibility` | `Visibility` | direct |
| `modality` | `Modality` | direct → `isAbstract = modality == ABSTRACT` |
| `kind` | `MemberKind` | `DECLARATION` / `FAKE_OVERRIDE` / `DELEGATION` / `SYNTHESIZED` — **see § Open Questions: possibly a BETTER data-class-member-origin signal than the name heuristic Audit 1 settled for; the Phase 19 probe never checked this field.** |
| `isOperator` | `Boolean` | direct → `KFunctionDecl.isOperator` |
| `isInfix`, `isInline`, `isTailrec`, `isExternal`, `isSuspend`, `isExpect` | `Boolean` | not modeled by Phase 20's core surface (v1.1-era/future fidelity concerns) |
| `hasNonStableParameterNames` | `Boolean` | not modeled |
| `signature` | `JvmMethodSignature?` | **the free erased-descriptor/mangled-name fact** (Audit 2 row 2) — `JvmMethodSignature(name: String, descriptor: String)`, e.g. `"component1()I"`, `.toString()` gives `name+descriptor` concatenated (measured, probe 7) |
| `lambdaClassOriginName`, `annotations`, `extensionReceiverParameterAnnotations`, `compilerPluginMetadata`, `contract`, `returnValueStatus`, `hasAnnotationsInBytecode` | — | not needed |

### `KmProperty`

| Field | Type | Notes |
|---|---|---|
| `name` | `String` | direct |
| `returnType` | `KmType` (`lateinit`) | direct → `KPropertyDecl.type` |
| `receiverParameterType` | `KmType?` | extension-property receiver — Phase 20's core surface has no extension-property construct (out of scope, same as the IR path today); use `!= null` as the skip filter, mirroring `IrProperty.hasExtensionReceiver()` |
| `typeParameters` | `MutableList<KmTypeParameter>` | generic extension properties — not modeled |
| `contextParameters` | `MutableList<KmValueParameter>` | mirrors `IrProperty.hasContextParameters()`'s skip filter |
| `getter` | `KmPropertyAccessorAttributes` | visibility/modality of the getter specifically — `KPropertyDecl` today reads the PROPERTY's own `visibility`/`modality`, not the getter's; confirm the metadata top-level `KmProperty.visibility`/`.modality` extension (below) is the equivalent source, not `getter`'s |
| `setter` | `KmPropertyAccessorAttributes?` | present only for `var` |
| `setterParameter` | `KmValueParameter?` | the setter's own value parameter — not modeled (Phase 20 doesn't need setter param names) |
| `visibility` | `Visibility` | extension property on `KmProperty` (same shape as `KmClass`/`KmFunction`) — direct → `KPropertyDecl.visibility` |
| `modality` | `Modality` | direct → `isAbstract = modality == ABSTRACT` |
| `kind` | `MemberKind` | same `DECLARATION`/`FAKE_OVERRIDE`/`DELEGATION`/`SYNTHESIZED` enum as `KmFunction.kind` |
| `isVar` | `Boolean` | direct → `KPropertyDecl.isMutable` |
| `isConst`, `isLateinit`, `isDelegated`, `hasConstant` | `Boolean` | not modeled by Phase 20's core surface |
| `fieldSignature` | `JvmFieldSignature?` | the free backing-field name/descriptor (Audit 2 row 2), e.g. `"a:I"` (measured, probe 7) |
| `getterSignature` / `setterSignature` | `JvmMethodSignature?` | the free real accessor JVM name (e.g. `"getA()I"`, measured probe 7) — used by runtime-backing forwarders, not by `KPropertyDecl` itself (which only carries `jvmOwnerInternalName`, not per-accessor names) |
| `syntheticMethodForAnnotations`, `syntheticMethodForDelegate`, `hasAnnotationsInBytecode`, `isMovedFromInterfaceCompanion`, `backingFieldAnnotations`, `delegateFieldAnnotations`, `extensionReceiverParameterAnnotations`, `versionRequirements`, `compilerPluginMetadata`, `returnValueStatus` | — | not needed |

### `KmType`

| Field | Type | Notes |
|---|---|---|
| `classifier` | `KmClassifier` (`lateinit`) | dispatch target — see `KmClassifier` below |
| `arguments` | `MutableList<KmTypeProjection>` | `KmTypeProjection.STAR` → drop (mirrors IR's `typeOrNull == null` drop) |
| `abbreviatedType` | `KmType?` | **the typealias-at-use-site survivor** — `.classifier` on the OUTER type is already fully expanded; `.abbreviatedType.classifier` is the ONLY place the alias reference itself survives (measured, probe 5). Using `.classifier` and ignoring `.abbreviatedType` reproduces IR's expand-at-use-site behavior exactly — do NOT resolve through `.abbreviatedType` for ordinary type mapping. |
| `outerType` | `KmType?` | populated when `classifier` is an INNER class — gives the enclosing type's own type arguments (relevant to `isOuterGeneric` resolution, resolver-adjacent) |
| `flexibleTypeUpperBound` | `KmFlexibleTypeUpperBound?` | platform (Java-interop) flexible types — not expected in Phase 20's pure-Kotlin fixtures |
| `isNullable` | `Boolean` (JVM extension property) | direct, per-position, lossless (measured, probe 3) |
| `isDefinitelyNonNull`, `isSuspend` | `Boolean` | not modeled |
| `isRaw`, `annotations` | (JVM extension) | not needed |

### `KmClassifier` (sealed)

```kotlin
sealed class KmClassifier
data class Class(val name: ClassName) : KmClassifier()          // ClassName = slash-package/dot-nested String
data class TypeAlias(val name: ClassName) : KmClassifier()      // ONLY appears inside KmType.abbreviatedType
data class TypeParameter(val id: Int) : KmClassifier()          // numeric id, NOT globally unique — see Pitfalls
```

### `KmTypeParameter`

| Field | Type | Notes |
|---|---|---|
| `id` | `Int` | **numeric, scoped to the declaration that owns it** — `class A<T> { fun <T> foo(t: T) }`'s two `T`s have DIFFERENT `id`s; a resolution-scope stack (class-level + enclosing-method-level) is required, exactly as Audit 1 already states |
| `name` | `String` | direct |
| `variance` | `KmVariance` | declaration-site variance, carried verbatim (measured, probe 4) |
| `upperBounds` | `MutableList<KmType>` | direct |
| `isReified` | `Boolean` | direct |
| `annotations` | `MutableList<KmAnnotation>` | not needed |

### `KmValueParameter`

| Field | Type | Notes |
|---|---|---|
| `name` | `String` | direct |
| `type` | `KmType` (`lateinit`) | direct |
| `varargElementType` | `KmType?` | not modeled (Phase 20 core surface has no `vararg`) |
| `declaresDefaultValue` | `Boolean` | direct → `KValueParam.hasDefault` (measured, probe 2) |
| `isCrossinline`, `isNoinline` | `Boolean` | not modeled |
| `annotations`, `annotationParameterDefaultValue`, `hasAnnotationsInBytecode` | — | not needed |

### `KmConstructor`

| Field | Type | Notes |
|---|---|---|
| `valueParameters` | `MutableList<KmValueParameter>` | direct → primary/secondary ctor params |
| `visibility` | `Visibility` | not modeled by `KSecondaryConstructor` today (no visibility field on that type) |
| `isSecondary` | `Boolean` | the primary/secondary partition key (`.filter { !isSecondary }.first()` / `.filter { isSecondary }`) |
| `hasNonStableParameterNames`, `annotations`, `versionRequirements`, `compilerPluginMetadata`, `hasAnnotationsInBytecode`, `returnValueStatus` | — | not needed |
| `signature` | `JvmMethodSignature?` (JVM extension) | not currently consumed by `KotlinDecls.kt`'s ctor types, but available if a future runtime-backing need arises |

### `KmPackage` (a `FileFacade` or `MultiFileClassPart`'s declaration container)

| Field | Type | Notes |
|---|---|---|
| `functions` | `MutableList<KmFunction>` | → `KFileDecl.topLevelFunctions` |
| `properties` | `MutableList<KmProperty>` | → `KFileDecl.topLevelProperties` |
| `typeAliases` | `MutableList<KmTypeAlias>` | → `KFileDecl.topLevelTypeAliases` |
| `localDelegatedProperties` | `MutableList<KmProperty>` | not needed |
| `moduleName` | `String?` | not needed |

### `KmTypeAlias`

| Field | Type | Notes |
|---|---|---|
| `name` | `String` | direct |
| `typeParameters` | `MutableList<KmTypeParameter>` | → `KTypeAliasDecl.typeParameterNames` (`.map { it.name }`) |
| `underlyingType` | `KmType` (`lateinit`) | the alias's OWN declared RHS — NOT what `IrModuleExtractor` reads (it reads `IrTypeAlias.expandedType`) |
| `expandedType` | `KmType` (`lateinit`) | **use this one** — matches IR's `expandedType` semantics (measured, probe 5: both fully expand to the same classifier for a non-chained alias) |
| `visibility` | `Visibility` | filter for `PUBLIC` only, mirroring `IrTypeAlias.visibility == PUBLIC` gate |
| `annotations`, `versionRequirements`, `compilerPluginMetadata` | — | not needed |

### `Visibility` mapping (→ `KVisibility`)

`kotlin.metadata.Visibility` has MORE cases than `KVisibility`'s 4 (`PUBLIC`/`PROTECTED`/`INTERNAL`/`PRIVATE`):
it also has `PRIVATE_TO_THIS` and `LOCAL`. Mirror `IrModuleExtractor.toKVisibility`'s own defensive `else ->
KVisibility.PUBLIC` catch-all shape, but map `PRIVATE_TO_THIS → KVisibility.PRIVATE` specifically (closest
semantic match — still hidden from a Scala consumer) rather than defaulting it to `PUBLIC`. `LOCAL` should be
structurally unreachable at this layer (`KmClass.functions`/`KmPackage.functions` never contain a LOCAL
function — locals live inside a function body, which metadata does not model at all) but keep the exhaustive
`when`'s `else` branch defensive regardless, per this project's "never assume, always defend" convention.

## ASM-Level Facts (EXTRACT-02)

No existing helper in this codebase reads `SourceFile`/`InnerClasses`/`PermittedSubclasses` — every existing
`kettle-tasty-emitter/classfile/*.kt` ASM use is a narrow, single-fact, visitor-style read (grep confirms only
`ACC_STATIC`/`ACC_BRIDGE`/`ACC_SYNTHETIC` flag checks exist, no `ClassNode.sourceFile`/`.innerClasses`/
`.permittedSubclasses` reads anywhere in the shipped codebase). This is genuinely new code, but the ASM `9.10.1`
tree API (`org.objectweb.asm.tree.ClassNode`) exposes every needed fact as a plain field, matching the pattern
Phase 19's `MetadataFixtures.kt` already established for the `@Metadata` annotation read:

| Fact | ASM API | Notes |
|---|---|---|
| `SourceFile` attribute | `ClassNode.sourceFile: String?` | the `.kt` file name, e.g. `"Point.kt"` — populated automatically by `ClassReader.accept` with no special parsing flag |
| `InnerClasses` nesting + static-ness | `ClassNode.innerClasses: List<InnerClassNode>`, each with `.name` (the inner class's own internal name), `.outerName` (nullable — null for a LOCAL/anonymous inner entry), `.innerName` (nullable — the simple name), `.access` (bitmask; `access and Opcodes.ACC_STATIC != 0` for static-ness) | used for the `KEnumEntry.hasBodyOverride` fallback (`Color$GREEN` appears here even though it's invisible at the `@Metadata` level, measured probe 6) |
| `ACC_SYNTHETIC` / `ACC_BRIDGE` screening | `MethodNode.access` / `FieldNode.access` bitmask, checked via `Opcodes.ACC_SYNTHETIC`/`Opcodes.ACC_BRIDGE` | `ClassNode.methods: List<MethodNode>` / `.fields: List<FieldNode>` after a normal `ClassReader(bytes).accept(node, ClassReader.SKIP_CODE)` parse (method bodies are never needed — Phase 20 reads signatures only) |
| `PermittedSubclasses` (JEP 409, Java 17+) | `ClassNode.permittedSubclasses: List<String>?` (ASM 9.1+ tree API field) | **Clarification requested by `additional_context`:** this attribute is a JVM-level, Java-17+-only bytecode artifact that Kotlin's OWN JVM backend writes FROM `IrClass.sealedSubclasses` (per `IrModuleExtractor.kt`'s own comment: `"Kotlin's own JVM backend trusts this same field to emit the Java 17+ PermittedSubclasses attribute"`). `KmClass.sealedSubclasses` (the metadata-level fact, § above) is `ClassName`-based and version-independent — it is the CORRECT, PRIMARY source for `KClassDecl.sealedSubclasses`, exactly as Audit 1 states. The ASM `PermittedSubclasses` read is a REDUNDANT cross-check / fallback ONLY relevant when a fixture's `-jvm-target` is 17+ (per `FIDELITY-12`'s own note in `KettleCompilation.kt`, kotlinc only emits this attribute at that target). Recommend: read `KmClass.sealedSubclasses` as the sole source for Phase 20 (which has no sealed-hierarchy fixture anyway — that's Phase 21's CPARITY-03 scope); do not build a `PermittedSubclasses`-reading code path in Phase 20 at all — EXTRACT-02's literal wording lists it, but the construct it backs (sealed hierarchies) is explicitly out of THIS phase's scope per CONTEXT.md's `<domain>` section, so satisfy EXTRACT-02's letter with a documented "read via `KmClass.sealedSubclasses`; `PermittedSubclasses` cross-check deferred to Phase 21 alongside the sealed-hierarchy construct itself" note rather than building unused code. |

**Reading recipe (mirrors `MetadataFixtures.classNodeOf`):**
```kotlin
// Source: pattern established in kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt
fun classNodeOf(bytes: ByteArray): ClassNode =
    ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }
// node.sourceFile, node.innerClasses, node.methods[i].access, node.fields[i].access,
// node.permittedSubclasses are then all plain field reads — one ClassReader pass covers every EXTRACT-02 fact.
```

## The Classpath-Wide Classifier Resolver

See § Architecture Patterns Pattern 3 above for the concrete design. Key points not to lose:

- **Index-then-resolve, not resolve-then-index.** EXTRACT-03's wording ("indexing every entry in the
  dependency jar up front") means step 2 of the locked extraction order builds the FULL entry-name → jar
  mapping before any `@Metadata` is read for a SECOND class — this is cheap (jar TOC enumeration only, no
  `.class` byte reads) and lets every later resolution be a map lookup.
- **Resolution itself can stay lazy per-classifier** (only actually read `@Metadata`/ASM bytes for a
  classifier the moment something references it) — the "index up front" requirement is about the NAME→JAR
  map, not about eagerly parsing every class's full metadata.
- **class-vs-interface is ALREADY KNOWN for every Kotlin-authored classifier without any ASM read** — `KmClass.kind` self-reports it. ASM `ACC_INTERFACE` is only the fallback for a `@Metadata`-less (Java-authored) classifier.

## Code Examples

Verified patterns from official sources (Context7, `/websites/kotlinlang`, 2026-09-04):

### Reading `@Metadata` off raw `.class` bytes via ASM
```kotlin
// Source: https://kotlinlang.org/docs/metadata-jvm.html ("Extract Kotlin metadata from bytecode using ASM")
// — matches kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt's own recipe.
fun ClassNode.readMetadataLenient(): KotlinClassMetadata? {
    val metadataAnnotation = findAnnotation("kotlin/Metadata", false) ?: return null
    val metadata = Metadata(
        kind = metadataAnnotation["k"] as Int?,
        metadataVersion = (metadataAnnotation["mv"] as List<Int>?)?.toIntArray(),
        data1 = (metadataAnnotation["d1"] as List<String>?)?.toTypedArray(),
        data2 = (metadataAnnotation["d2"] as List<String>?)?.toTypedArray(),
        extraString = metadataAnnotation["xs"] as String?,
        packageName = metadataAnnotation["pn"] as String?,
        extraInt = metadataAnnotation["xi"] as Int?,
    )
    return KotlinClassMetadata.readLenient(metadata) // NEVER readStrict
}
```

### Dispatching on `KotlinClassMetadata`'s sealed subtypes
```kotlin
// Source: https://kotlinlang.org/docs/metadata-jvm.html ("Parse Kotlin Metadata with readLenient")
when (val metadata = classNode.readMetadataLenient()) {
    is KotlinClassMetadata.Class -> metadata.kmClass.functions.forEach { /* ... */ }
    is KotlinClassMetadata.FileFacade -> metadata.kmPackage.functions.forEach { /* ... */ }
    else -> Unit // MultiFileClassFacade/Part, SyntheticClass, Unknown — handled per § Pattern 1/2 above
}
```

### The reusable IR-oracle harness (kettle-compiler-plugin/src/test, NOT kettle-metadata-frontend)
```kotlin
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt (existing, Phase 3+)
val result: KettleCompilationResult = KettleCompilation.compile("Fixture.kt" to source)
check(result.success)
val irModule: KModule = result.extractedModules.single()      // the IR-path oracle's own KModule
val classesDir: File = result.outputDirectory                  // the SAME compiled .class files —
                                                                 // Kettle's IrGenerationExtension is a pure
                                                                 // observation seam (never mutates IR/bytecode),
                                                                 // so this directory is what the metadata
                                                                 // front-end should also be pointed at for the
                                                                 // SAME fixture, in the SAME compile.
```

## State of the Art

| Old Approach (v1.0/v1.1) | Current Approach (v1.2, this phase) | When Changed | Impact |
|---|---|---|---|
| `KModule` built exclusively from live Kotlin IR (`IrGenerationExtension.generate`, `kettle-compiler-plugin`) | A second `KModule` producer reading `@Metadata` + ASM off ALREADY-COMPILED `.class` bytes, no compiler in the loop | v1.2, Phase 20 | Enables consuming an already-published jar whose author never ran Kettle — the entire point of the v1.2 milestone. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` are unchanged; only a new producer is added at the same seam. |
| `kotlinx-metadata-jvm` (the OLD Maven coordinate/package, `kotlinx.metadata.*`) | `kotlin-metadata-jvm` (the CURRENT coordinate, `kotlin.metadata.*` package) | Kotlin's own library rename, predates this milestone but worth flagging: training data / old blog posts may reference the OLD `kotlinx.metadata` package name | Always import from `kotlin.metadata`/`kotlin.metadata.jvm`, never `kotlinx.metadata` — the pinned `2.4.0` dependency (`gradle/libs.versions.toml`) is the current-naming artifact; Phase 19's own `MetadataFixtures.kt` already uses the correct current imports. |

**Deprecated/outdated:**
- `contextReceiverTypes` (unnamed context receivers, `-Xcontext-receivers`) is being removed upstream in favor
  of named `contextParameters` (stable since Kotlin 2.2) — `KmFunction.contextParameters` is the current,
  correct field to read; `contextReceiverTypes` is a legacy fallback only relevant for metadata produced by an
  OLDER kotlinc than Phase 20's pinned fixtures use.

## Open Questions

1. **Is `KmFunction.kind`/`KmProperty.kind` (`MemberKind.SYNTHESIZED`) a more precise data-class-member-origin
   signal than the name heuristic Audit 1 settled for?**
   - What we know: `19-SPIKE-VERDICT.md` Audit 1 states "no IR-style synthesized-origin flag exists on the
     metadata path" for distinguishing Kotlin-synthesized `equals`/`hashCode`/`toString` from a user override,
     settling on a pure NAME filter (`isData && name in {copy, componentN, equals, hashCode, toString}`).
     That finding was based on `MetadataSurfaceProbeTest` probe 1, which checked `KmClass.functions`'
     membership but is not recorded as having checked the `.kind` field specifically.
   - What's unclear: whether `MemberKind.SYNTHESIZED` (a documented enum value on both `KmFunction.kind` and
     `KmProperty.kind`, confirmed to exist by this research's API fetch) actually distinguishes a
     Kotlin-synthesized data-class member from a user-declared one at the metadata level, or whether it means
     something else entirely (e.g. delegate-forwarding synthesis) that happens not to apply here.
   - Recommendation: add ONE assertion to a `MetadataSurfaceProbeTest`-style probe checking `Pair2.functions.
     single { it.name == "copy" }.kind` (and the same for a user-declared `equals` override on a DIFFERENT
     data class fixture) before committing to the name-heuristic in the closing implementation — if `kind`
     IS the discriminator, Audit 1's `≈` approximation becomes a `full` and the mapper-parity risk drops to
     zero; if not, the existing name-heuristic (already validated end-to-end by probe 1) stays exactly as
     planned. Either outcome is cheap to confirm and does not block starting other Phase 20 work.

2. **Exact differential-test harness module placement.**
   - What we know: `KettleCompilation.compile` (the reusable "run the IR path, capture `KModule` + compiled
     `.class` output dir" harness) lives in `kettle-compiler-plugin/src/test`, which depends on
     `kotlin-compiler`/kctfork — dependencies `checkFrontendPurity` forbids on ANY of `kettle-metadata-frontend`'s
     four classpaths. The differential test therefore cannot live inside `kettle-metadata-frontend`.
   - What's unclear: whether the cleanest home is (a) `kettle-compiler-plugin/src/test` with a new
     `testImplementation(project(":kettle-metadata-frontend"))` dependency added, or (b) a brand-new dedicated
     test-only module/source-set. `kettle-compiler-plugin` has no purity guard of its own to violate, so (a)
     is the lower-friction choice and needs no new module registered in `settings.gradle.kts`.
   - Recommendation: (a) — extend `kettle-compiler-plugin/src/test` — unless the planner has a reason (e.g.
     wanting this test runnable independent of `kettle-compiler-plugin`'s own large test suite) to prefer a
     dedicated module. This is explicitly within CONTEXT.md's "Claude's Discretion: plan decomposition" scope,
     not a locked decision — flagged here only so the planner does not have to re-derive the purity constraint
     from scratch.

3. **`KmClass.inlineClassUnderlyingType` vs. the resolve-then-read-ctor-param path for value-class underlying types.**
   - What we know: Audit 1 documents `valueClassUnderlying` as sourced via "resolve value class →
     `constructors.first{!isSecondary}.valueParameters.single().type`". This research's API fetch surfaces a
     MORE DIRECT field, `KmClass.inlineClassUnderlyingType: KmType?`, that appears to be exactly this same
     fact without the constructor-parameter indirection.
   - What's unclear: whether `inlineClassUnderlyingType` is reliably populated across the pinned `2.4.0`
     metadata version, and whether it's semantically identical to the ctor-param read Audit 1 already measured
     working.
   - Recommendation: this is a Phase 21+ concern (value classes are explicitly out of Phase 20's core surface,
     per CONTEXT.md's `<domain>` section) — noted here only so Phase 21's research doesn't have to rediscover
     this field from scratch. No action needed in Phase 20.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`junit-jupiter` 5.14.4, `junit-platform-launcher` 1.14.4 — already pinned, `gradle/libs.versions.toml`), run via Gradle's `useJUnitPlatform()` |
| Config file | none centrally — each module's own `build.gradle.kts` `tasks.test { useJUnitPlatform() }` block (see `kettle-metadata-frontend/build.gradle.kts:22-24`, already present) |
| Quick run command | `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.*"` (or the specific new test class, e.g. `--tests MetadataClassExtractionTest`) |
| Full suite command | `./gradlew build --continue` — run on BOTH matrix legs, sequentially (3.3.8 then 3.8.4 or vice versa — CONTEXT.md's carried-forward "both legs, sequential Gradle build" discipline), e.g. `./gradlew build --continue -PscalaTestVersion=3.3.8 && ./gradlew build --continue -PscalaTestVersion=3.8.4` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|-------------|
| EXTRACT-01 | `@Metadata` → `KClassDecl` reconstruction (kind, type params, supertypes, functions/properties, ctors, visibility, modality, isData/isValue/isInner, companion, nested) for the 4 fixture constructs | unit | `./gradlew :kettle-metadata-frontend:test --tests "*ClassExtraction*"` | ❌ Wave 0 |
| EXTRACT-02 | ASM-only facts: `SourceFile`, `InnerClasses` nesting/static-ness, `ACC_SYNTHETIC`/`ACC_BRIDGE` | unit | `./gradlew :kettle-metadata-frontend:test --tests "*AsmFact*"` | ❌ Wave 0 |
| EXTRACT-03 | Classifier resolver: cross-jar resolution, class-vs-interface, unresolved = located skip-with-warning (never crash) | unit | `./gradlew :kettle-metadata-frontend:test --tests "*ClasspathIndex*"` or `*ClassifierResolver*` | ❌ Wave 0 |
| EXTRACT-05 | Differential test: same fixture through IR-oracle path AND metadata path, diff the `KModule` trees | integration | `./gradlew :kettle-compiler-plugin:test --tests "*DifferentialEquivalence*"` (placed here, not in `kettle-metadata-frontend`, per § Open Questions #2) | ❌ Wave 0 |
| EXTRACT-06 | `checkFrontendPurity` stays green; `kotlin-metadata`/`asm` denylisted on `checkModelPurity` | build-time check (not JUnit) | `./gradlew :kettle-metadata-frontend:checkFrontendPurity :kettle-model:checkModelPurity` | ✅ already exists and green (Phase 19) |
| CPARITY-01 | Rung-3: real Scala 3 `-Werror` compile + real JVM execution, both legs, for all 4 fixture constructs | acceptance (rung-3) | `./gradlew :kettle-testkit:test --tests "*ConsumerJarProof*"` (extended) or a new `*CoreSurfaceProof*` test, once per leg via `-PscalaTestVersion` | ❌ Wave 0 (extends Phase 19's `ConsumerJarProofTest` pattern) |

### Sampling Rate
- **Per task commit:** the relevant module's quick `--tests` run (JUnit-scoped, single leg where matrix legs
  don't matter — e.g. EXTRACT-01/02/03 unit tests never touch Scala at all).
- **Per wave merge:** `./gradlew build --continue` on the FAST leg only is insufficient here — CONTEXT.md
  explicitly carries forward "both matrix legs for every rung-3 measurement, the v1.1 fast-leg lever does not
  carry into v1.2" — so any wave touching `ConsumerJarOracle`/rung-3 must run both legs before merging.
- **Phase gate:** full suite green on BOTH legs, sequentially, before `/gsd:verify-work` — matches every prior
  v1.2 phase's closing-plan discipline (19-04's own verification block).

### Wave 0 Gaps
- [ ] `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt` (or equivalent
      entry point) — does not exist yet; only the `MetadataReaderCeiling.kt` skeleton from Phase 19 exists.
- [ ] `kettle-metadata-frontend/build.gradle.kts` — move `asm-tree` from `testImplementation` to
      `implementation` (§ Standard Stack recommendation above); `checkFrontendPurity`'s denylist already
      tolerates this (it excludes `"asm"` explicitly).
- [ ] A NEW fixture source set (or an extension of `kettle-testkit`'s existing `toyFixture`) covering the 4
      CONTEXT.md-specified constructs beyond `Point`/`Box<T>`/`Pair2`/`Color`/`Out`/`describe` — specifically
      an `in`-variance class, a plain `object`, a class-with-companion, and a 2-file `@JvmMultifileClass`
      facade pair. Confirmed buildable with the SAME Gradle source-set mechanism Phase 19 already established
      (§ Fixture Buildability below) — no new Gradle plugin or mechanism needed.
- [ ] `kettle-compiler-plugin/build.gradle.kts` — add `testImplementation(project(":kettle-metadata-frontend"))`
      for the differential-test harness (§ Open Questions #2).
- [ ] The differential-equivalence test itself (`kettle-compiler-plugin/src/test/...`) — does not exist yet.
- [ ] The classpath-wide `ClasspathIndex`/resolver type — does not exist yet.

## Fixture Buildability

The existing `kettle-testkit`'s `toyFixture` Gradle source-set pattern (`kettle-testkit/build.gradle.kts:30-45`,
Phase 19) extends cleanly to all 4 CONTEXT.md-specified constructs:

- **Plain class / generic-with-variance / object-and-companion:** ordinary additional `.kt` files in the SAME
  (or a new, parallel) source set — no Gradle wrinkle at all, identical mechanism to how `Probes.kt` was added
  alongside `Point.kt` in Phase 19.
- **`@JvmMultifileClass` facade (2 files, same `@file:JvmName`):** ALSO no Gradle wrinkle — the Kotlin Gradle
  Plugin compiles every `.kt` file in a source set in ONE kotlinc invocation by default, so two files under
  `@file:JvmName("Utils") @file:JvmMultifileClass` in the SAME source set are merged into one facade + two
  parts by the SAME `compileToyFixtureKotlin`-style task automatically — this is exactly how a real published
  library (e.g. Arrow's own `EitherKt`/`Either.kt`+`Predef.kt` split, referenced in `IrModuleExtractor.kt`'s
  own KDoc) already works, and requires no special per-file compilation step or extra Gradle configuration.

Per CONTEXT.md, this NEW fixture set is deliberately parallel to (not a replacement for) `toyFixture`/
`toyFixtureOld` — exact source-set naming and file organization is Claude's discretion at plan-writing time.

## Sources

### Primary (HIGH confidence)
- `/websites/kotlinlang` (Context7) — `kotlin-metadata-jvm` official docs: `readStrict`/`readLenient`,
  `KotlinClassMetadata` sealed-class dispatch, the ASM `@Metadata`-extraction recipe, `KmClass`/`KmPackage`
  read patterns.
- `kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/...` (WebFetch, official API reference,
  2026-09-04) — full field inventories for `KotlinClassMetadata` (+ `Class`/`FileFacade`/
  `MultiFileClassFacade`/`MultiFileClassPart`/`SyntheticClass`/`Unknown`), `KmClass`, `KmFunction`,
  `KmProperty`, `KmType`, `KmClassifier`, `KmTypeParameter`, `KmValueParameter`, `KmConstructor`, `KmPackage`,
  `KmTypeAlias`.
- Direct source reads, 2026-09-04: `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/
  IrModuleExtractor.kt` (full, 706 lines), `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/
  KotlinDecls.kt` (full, 504 lines), `kettle-metadata-frontend/build.gradle.kts`, `kettle-testkit/
  build.gradle.kts`, `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt`,
  `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt`, `kettle-testkit/src/
  toyFixture/kotlin/kettle/sample/{Point,Probes}.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/
  plugin/support/KettleCompilation.kt`, `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/
  KettleIrGenerationExtension.kt`, `gradle/libs.versions.toml`, `kettle-tasty-emitter/src/main/kotlin/dev/
  kettle/emitter/classfile/*.kt` (grepped for existing ASM read patterns).
- `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` (full) — Audits 1-3, §7-8, the
  load-bearing measured spec this document builds on without re-deriving.
- `.planning/phases/19-consumer-side-feasibility-spike/19-0{1,2,3}-SUMMARY.md` (full) — raw measurements,
  `ConsumerJarOracle`/`DerivedJarAssembler`/`ToyKModule` shapes, the 7 Audit-1 probe answers.
- `.planning/research/ARCHITECTURE.md` (full) — Q1-Q6, the `IrModuleExtractor` field-by-field spec table,
  module-graph rationale.
- `.planning/REQUIREMENTS.md` — EXTRACT-01/02/03/05/06, CPARITY-01 full text.
- `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-CONTEXT.md` (full) — locked decisions,
  fixture shapes, bookkeeping discipline.

### Secondary (MEDIUM confidence)
- `WebSearch` results confirming `MultiFileClassFacade`/`MultiFileClassPart` semantics (partClassNames /
  facadeClassName), cross-verified against the Context7 + WebFetch API-doc results above (multiple sources
  agree).

### Tertiary (LOW confidence)
- None of this document's claims rest on a single unverified source — every `Km*` field table was WebFetched
  directly from the official kotlinlang API reference pages and, where a training-data assumption might have
  drifted, cross-checked against Phase 19's own measured probes (`19-03-SUMMARY.md`).

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — versions are already pinned in this repo and independently CI-tripwired
  (`MetadataVersionGroundTruthTest`).
- `kotlin-metadata-jvm` API surface: HIGH — WebFetched directly from the official current API reference,
  cross-checked against Phase 19's own measured probes for the subset that overlaps.
- ASM-level facts: HIGH for the API shape (stable, long-established ASM tree API); MEDIUM for the
  `PermittedSubclasses` scoping recommendation (reasoned from `IrModuleExtractor.kt`'s own comment + a Phase-20
  scope reading, not independently measured against a real 17+-target `.class`).
- Classifier resolver design: MEDIUM — no existing library/precedent to point to in this repo; the design here
  is reasoned from the requirement text and the absence of a scanning library, not measured against a real
  multi-jar fixture yet (that measurement is this phase's own implementation work).
- Differential-harness placement: MEDIUM — the `KettleCompilation`/`checkFrontendPurity` constraint is a HIGH-
  confidence structural fact (read directly from source), but the RECOMMENDED module (vs. an alternative
  dedicated module) is a reasoned suggestion, explicitly left as Claude's discretion per CONTEXT.md.
- Open Question 1 (`MemberKind.SYNTHESIZED`): LOW-MEDIUM — the field's EXISTENCE is HIGH confidence (WebFetched
  from the official API), but whether it actually improves on the name-heuristic Audit 1 already validated is
  UNMEASURED — flagged explicitly as an open question, not asserted as fact.

**Research date:** 2026-09-04
**Valid until:** ~30 days (stable APIs — `kotlin-metadata-jvm`/ASM are pinned production dependencies, not a
fast-moving surface; re-verify only if `kotlinMetadataJvm`/`asm` versions bump in `gradle/libs.versions.toml`).
