# Phase 3: Kotlin IR Extraction & Core Type Mapping - Research

**Researched:** 2026-08-02 **Domain:** Kotlin K2/IR compiler-plugin extraction + Kotlin→Scala3 tree mapping + Gradle
wiring **Confidence:** HIGH (IR shapes verified directly against `JetBrains/kotlin` master source and TASTY tags
verified directly against `scala/scala3` master source; the object/companion TASTY encoding and the general-pickler
design are MEDIUM — no ground-truth byte measurement exists yet for them, unlike Phase 2's single-parent class)

<user_constraints>

## User Constraints (from CONTEXT.md)

### Locked Decisions

None — this phase has no user-facing/visual decisions. All implementation choices (exact IR-extraction visitor
structure, intermediate model shape, variance-mapping details, Gradle plugin wiring specifics) are at Claude's
discretion, guided by:

- Research findings in `.planning/research/STACK.md` (Kotlin 2.4.0, `IrGenerationExtension` as the single stable
  extension point, no FIR extensions needed, `kotlin-compiler` not `-embeddable`)
- Architecture findings in `.planning/research/ARCHITECTURE.md` (five-module pipeline: IR Extractor → Intermediate
  Model → Semantic Mapper → TASTY Emitter; `kettle-compiler-plugin` and `kettle-gradle-plugin` as separate artifacts
  referenced only by Maven coordinates, never direct class dependencies — Anti-Pattern 3)
- Features findings in `.planning/research/FEATURES.md` (classes/interfaces, generics/variance, objects/companion
  objects, top-level functions/properties are all "table stakes," near-1:1 JVM-level mappings, low-medium complexity —
  the cleanest starting point)
- Pitfalls findings in `.planning/research/PITFALLS.md` (Pitfall 8: Kotlin plugin API instability — isolate FIR-touching
  code behind a seam, though this phase shouldn't need FIR at all per the architecture decision; Pitfall 9: incremental
  compilation tension with whole-module analysis — not yet load-bearing until Phase 5's sealed hierarchies, but worth
  keeping in mind for the extraction design)
- Phase 2's proven `kettle-tasty-emitter` (`TastyEmitter`, `ClassPickler`, `StdlibSymbols`) and `kettle-testkit`
  (`ScalaOracle`, `TastyInspector`) — this phase's IR extractor and mapper feed into that existing, tested emitter; do
  not rebuild or duplicate emitter/pickling logic

### Claude's Discretion

Everything: IR-extraction visitor structure, intermediate model shape, variance-mapping details, Gradle plugin wiring
specifics, and — per this research — how to evolve Phase 2's `MinimalClassDef`/`ClassPickler` into something that can
represent the general case (see "Evolving Phase 2's Model" below, the single most load-bearing architectural finding of
this research).

### Deferred Ideas (OUT OF SCOPE)

- Data classes, sealed hierarchies, extension functions, enums, method-body translation — explicitly out of scope for
  this phase, covered by Phases 4-7
- Use-site variance / star-projections (`List<out T>` at call sites) — flagged as an open question in
  `.planning/research/FEATURES.md`; only declaration-site variance is in scope here
  </user_constraints>

<phase_requirements>

## Phase Requirements

| ID      | Description                                                                                                                           | Research Support                                                                                                                                                                                                                                          |
|---------|---------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| TYPE-01 | Kotlin compiler plugin hooks `IrGenerationExtension` and emits a `.tasty` file alongside normal `.class` output during a Gradle build | "IrGenerationExtension Registration" + "Gradle Plugin Wiring" sections give exact registration code (`CompilerPluginRegistrar`, `META-INF/services`, `KotlinCompilerPluginSupportPlugin`) verified against the official `Kotlin/compiler-plugin-template` |
| TYPE-02 | Generated TASTY represents regular Kotlin classes/interfaces and inheritance                                                          | "Extracting Supertypes" + "Evolving Phase 2's Model" sections: `IrClass.superTypes: List<IrType>`, and why `ClassPickler`'s single-parent assumption cannot be reused as-is                                                                               |
| TYPE-03 | Generated TASTY represents generics with correct declaration-site variance (`in`/`out` ↔ `-`/`+`)                                     | "Extracting Generics/Variance" section: `IrTypeParameter.variance: Variance` (`org.jetbrains.kotlin.types.Variance`), confirmed enum values, and the TASTY `TYPEPARAM`/`COVARIANT`/`CONTRAVARIANT` tags it must pickle to                                 |
| TYPE-04 | Generated TASTY represents top-level Kotlin functions and properties without an exposed wrapper class                                 | "Top-Level Functions/Properties: There Is No Facade to Unwrap" — the single most surprising, load-bearing correction in this research                                                                                                                     |
| TYPE-05 | Generated TASTY represents Kotlin objects and companion objects as Scala objects with correct companion linkage                       | "Extracting Objects/Companions" section + flagged as an Open Question (MEDIUM confidence, no ground-truth byte measurement yet)                                                                                                                           |

</phase_requirements>

## Summary

Kotlin 2.4.0's `IrGenerationExtension` fires once per module, after Fir2Ir but **before any JVM-specific lowering** —
including `FileClassLowering`, the pass that moves top-level functions/properties into a synthetic `FooKt` facade class.
This means the extractor never sees a facade class to unwrap: `IrFile.declarations` already contains top-level
`IrSimpleFunction`/`IrProperty` directly, and TASTY's own `PACKAGE` node natively holds a flat list of `TopLevelStat`
(classes, functions, properties, mixed) with no wrapper required either. TYPE-04 is therefore the *simplest* mapping in
this phase, not a special case needing "unwrapping" — the risk is the opposite: accidentally treating Kotlin's
package-part/facade-class machinery as something to model, when it is JVM bytecode-only machinery that never exists at
the point Kettle reads IR.

The single most consequential planning finding is that **Phase 2's `MinimalClassDef`/`ClassPickler` cannot be extended
to cover this phase's scope — it must be superseded, not adapted.** `ClassPickler.pickle` hard-rejects
`parents.size != 1`, trait parents, and any parent with `typeParamCount != 0`; it has no concept of type parameters,
multiple members, or objects at all. That was a deliberate, correct scope decision for Phase 2 (see `02-CONTEXT.md`'s
Deferred Ideas), but it means Phase 3 needs a **new, general TASTY tree-writer** — informed by the same low-level
primitives Phase 2 already proved (`NameTableWriter`, `TastyFileWriter`, `TastyVersionTarget`, `CompanionClassWriter`,
`StdlibSymbols`) and the same measurement discipline (golden bytes from real `scalac`, `tasty-query` read-back,
real-compiler round trip), but new pickling logic. `MinimalClassDef`, `QualifiedRef`, and `ClassPickler` already live
inside `kettle-tasty-emitter` as phase-2-scoped internals (not in `kettle-model`) — they can be left completely
untouched, and Phase 2's tests keep passing unmodified, while Phase 3 adds sibling code next to them.

**Primary recommendation:** Build the general `kettle-model.intermediate`/`kettle-model.scala3tree` types fresh in
`kettle-model` (currently empty) exactly as `ARCHITECTURE.md`'s module map describes; extract via a single
`IrElementVisitorVoid` walk over `IrModuleFragment.files` in `kettle-compiler-plugin`; keep the mapper in
`kettle-mapper` close to identity (Kotlin's shape already matches Scala 3's at this feature tier — the real work is
variance-flag translation and package-vs-class-member placement); and treat "extend the TASTY emitter to a general
multi-parent/generic/top-level/object writer" as its own explicit, measurement-driven unit of work in
`kettle-tasty-emitter`, reusing Phase 2's primitives but not its `ClassPickler`.

## Architecture Patterns

### Pattern 1: `IrGenerationExtension` registration (verified against the official template)

Kotlin 2.4.0 registers backend extensions through `CompilerPluginRegistrar`, discovered via `META-INF/services`, which
registers `IrGenerationExtension` on an `ExtensionStorage`:

```kotlin
// compiler-plugin main source set
class KettlePluginRegistrar : CompilerPluginRegistrar() {
    override val supportsK2: Boolean get() = true
    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        IrGenerationExtension.registerExtension(KettleIrGenerationExtension(configuration))
    }
}

class KettleIrGenerationExtension(
    private val configuration: CompilerConfiguration,
) : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        // one call, whole module — see ARCHITECTURE.md Pattern 1
    }
}
```

```
// src/main/resources/META-INF/services/org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
dev.kettle.plugin.KettlePluginRegistrar
```

A `CommandLineProcessor` (also `META-INF/services`-registered) is required even with zero options — the official
template ships one that just returns `emptyList()` for `pluginOptions` and calls `error(...)` on any unexpected option;
copy that shape. `pluginId` on both the registrar-adjacent `CommandLineProcessor` and the Gradle plugin's
`getCompilerPluginId()` must be the identical string — keep it as one `const val` shared between
`kettle-compiler-plugin` and `kettle-gradle-plugin` (a tiny shared `dev.kettle.plugin.KettlePluginId` object with zero
other deps, or generate it, to prevent drift).

Source: `github.com/Kotlin/compiler-plugin-template` (`compiler-plugin/src/.../SimplePluginComponentRegistrar.kt`,
`SimpleCommandLineProcessor.kt`, `ir/SimpleIrGenerationExtension.kt`, `resources/META-INF/services/*`) — fetched
directly, HIGH confidence.

### Pattern 2: One visitor walk, `IrModuleFragment.files` → `IrFile.declarations`

Confirmed directly from `IrModuleFragment.kt`/`IrFile.kt`/`IrPackageFragment.kt` (generated IR tree sources, Kotlin
2.4-era):

```kotlin
abstract class IrModuleFragment { val files: MutableList<IrFile> }
abstract class IrFile : IrPackageFragment() { /* + fileEntry */ }
abstract class IrPackageFragment : IrDeclarationContainer {
    var packageFqName: FqName
    // declarations: MutableList<IrDeclaration> inherited from IrDeclarationContainer
}
```

So the extractor's outer loop is simply:

```kotlin
for (file in moduleFragment.files) {
    val pkg = file.packageFqName.asString()
    for (decl in file.declarations) {
        when (decl) {
            is IrClass -> extractClass(pkg, decl)
            is IrSimpleFunction -> extractTopLevelFunction(pkg, decl)
            is IrProperty -> extractTopLevelProperty(pkg, decl)
            else -> Unit // IrTypeAlias, IrScript, etc. — out of scope this phase
        }
    }
}
```

Use `IrElementVisitorVoid`/`acceptChildrenVoid` (as the official template's own `SimpleIrGenerationExtension` does)
rather than hand-rolling recursion if the visitor needs to descend into nested classes — `IrClass.declarations` (via
`IrDeclarationContainer`) already yields nested `IrClass` (inner/nested classes, companion objects) alongside members.

Source: `github.com/JetBrains/kotlin`, files fetched directly: `compiler/ir/ir.tree/gen/.../IrModuleFragment.kt`,
`IrFile.kt`, `IrPackageFragment.kt`, `IrDeclarationContainer.kt` — HIGH confidence.

### Pattern 3: Top-level functions/properties — there is no facade to unwrap

**Corrects an assumption in this phase's own task framing.** `FileClassLowering` ("Puts file-level function and property
declaration into a class" — its own doc comment) lives in `compiler/ir/backend.jvm/lower/`, a **JVM-backend-specific**
lowering pass that runs strictly after `IrGenerationExtension.generate()` per `ARCHITECTURE.md`'s own pipeline diagram.
At the point Kettle's extractor runs, `IrFile.declarations` contains top-level `IrSimpleFunction`/`IrProperty`
**directly** — there is no `FooKt` class in the IR tree yet to detect or unwrap.

Symmetrically, TASTY's own `PACKAGE` node is defined to contain `TopLevelStat*` directly (confirmed against
`scala/scala3`'s `TastyFormat.scala`: `PACKAGE = 128` is the first "length-framed" tag, and `VALDEF`/`DEFDEF`/`TYPEDEF`/
`IMPORT`/`EXPORT` are siblings at that same level, mixed freely) — Scala 3 itself represents top-level `def`/`val` as
direct package members at the TASTY tree level, with its own JVM-facing `<pkg>$package` class synthesized only during
Scala 3's own later bytecode-generation phase, never appearing in TASTY.

**Practical consequence:** map a Kotlin top-level `IrSimpleFunction`/`IrProperty` straight to a Scala3-tree "top-level
def/val" node that the general pickler writes as a direct `TopLevelStat` sibling of the file's `TYPEDEF`s under
`PACKAGE` — no synthetic wrapper class in the intermediate model, no synthetic wrapper class in the Scala3 tree model,
no synthetic `object`/module anywhere in this path. This is the cleanest of the five requirements once the "no facade"
fact is internalized; the risk this research flags is a plan that spends effort building unwrap/facade-detection logic
that no phase actually needs.

Sources: `compiler/ir/backend.jvm/lower/src/.../FileClassLowering.kt` (fetched directly, doc comment + JVM-lowering
placement) — HIGH confidence for the Kotlin side. TASTY `PACKAGE`/`TopLevelStat` shape from `scala/scala3`'s
`TastyFormat.scala` (fetched directly) plus general Scala 3 compiler knowledge for the "no wrapper in TASTY" claim —
MEDIUM-HIGH confidence (not independently byte-measured this phase the way Phase 2 measured single-class output, but the
tag grammar is unambiguous and consistent with `02-04-PLAN.md`'s own `PACKAGE → TYPEDEF` sibling-list shape).

### Pattern 4: Evolving Phase 2's model — supersede, don't adapt

`MinimalClassDef`/`QualifiedRef`/`ClassPickler` live in `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/`
and `.../pickle/ClassPickler.kt` — **inside the emitter module, not in `kettle-model`**. `kettle-model` itself is still
empty (only the `checkModelPurity` guard and a `.gitkeep`). This is good news: there is no shared public model to
migrate away from. Concretely:

- `ClassPickler.pickle(classDef, parents)` `require(parents.size == 1)`, rejects trait parents, rejects parents with
  `typeParamCount != 0` — by design (`02-04-PLAN.md`'s own docstring: "Multiple parents (traits) arrive with the
  sealed-hierarchy work in a later phase," which is actually *this* phase for the multi-interface case and Phase 5 for
  sealed specifically).
- None of TYPE-02 (multi-parent inheritance), TYPE-03 (type parameters), TYPE-04 (top-level, non-class `TopLevelStat`s),
  or TYPE-05 (module/companion `TYPEDEF`+`VALDEF` pair) can be expressed by `MinimalClassDef` at all — not "won't fit
  the golden bytes," but "the data type has no field for it."

**Recommendation:** do not attempt an adapter from a new general model down into `MinimalClassDef`. Instead:

1. Build `kettle-model.intermediate` (Kotlin-neutral: `KFile`, `KClassDecl`, `KFunctionDecl`, `KPropertyDecl`,
   `KTypeParam` with a `KVariance` enum, `KTypeRef`) and `kettle-model.scala3tree` (target-shaped: `Scala3ClassDef`,
   `Scala3ObjectDef`, `Scala3DefDef`, `Scala3ValDef`, `Scala3TypeParam` with declaration-site `+`/`-`/none,
   `Scala3ParentRef`) as new, plain data types in `kettle-model`, per `ARCHITECTURE.md`'s module map. `checkModelPurity`
   already guarantees this stays compiler/Scala-dependency-free.
2. Leave `kettle-tasty-emitter`'s existing `MinimalClassDef`, `QualifiedRef`, `ClassPickler`, `TastyEmitter`, and all
   four existing test classes byte-for-byte untouched — they are a phase-2-scoped internal, not a public contract this
   phase must honor or extend.
3. Add a **new**, general pickling path in `kettle-tasty-emitter` (e.g. a `TemplatePickler`/`GeneralClassPickler` plus a
   package-level `TopLevelPickler`, and a new facade alongside `TastyEmitter`) that consumes `Scala3ClassDef`/
   `Scala3ObjectDef`/top-level defs and reuses `NameTableWriter`, `TastyFileWriter`, `TastyVersionTarget`,
   `CompanionClassWriter`, and `StdlibSymbols` exactly as Phase 2 built them — those four are genuinely general-purpose
   already (buffer/name-table/file-container/stdlib-lookup have no per-shape assumptions baked in). Only the
   tree-shape-specific logic (`TEMPLATE` construction, parent-list handling, `TYPEPARAM` encoding, multiple `DEFDEF`/
   `VALDEF` members, module `TYPEDEF`+`VALDEF` pairing) is new work.
4. Treat this new pickler as its own measurement-driven deliverable, following Phase 2's own method exactly: hand-write
   the target Kotlin source, compile the **equivalent Scala 3 source** with `ScalaOracle`, dump its `ASTs` bytes with
   `TastyDump`/`TastyInspector`, and pickle to match — do not guess TASTY tree shapes for multi-parent classes, type
   parameters, or objects from documentation or training data alone.

Confidence: HIGH that `MinimalClassDef`/`ClassPickler` cannot be reused as-is (directly read from source and its own
`require()` guards). MEDIUM that "new sibling pickler, not adapter" is the right shape — this is architectural judgment
applied to verified facts, not an independently documented pattern.

## Extracting Inheritance/Supertypes (TYPE-02)

`IrClass` (confirmed directly from the generated IR tree source, `compiler/ir/ir.tree/gen/.../IrClass.kt`):

```kotlin
abstract class IrClass : IrDeclarationBase(), IrDeclarationWithVisibility, IrTypeParametersContainer, IrDeclarationContainer {
    abstract var kind: ClassKind          // CLASS, INTERFACE, ENUM_CLASS, ENUM_ENTRY, ANNOTATION_CLASS, OBJECT
    abstract var modality: Modality
    abstract var isCompanion: Boolean
    abstract var isInner: Boolean
    abstract var isData: Boolean
    abstract var isValue: Boolean
    abstract var isFun: Boolean
    abstract var superTypes: List<IrType>     // flat list: class parent (if any) + all interfaces
    abstract var thisReceiver: IrValueParameter?
    abstract var sealedSubclasses: List<IrClassSymbol>
    // + typeParameters: List<IrTypeParameter>   (from IrTypeParametersContainer)
    // + declarations: MutableList<IrDeclaration> (from IrDeclarationContainer)
}
```

`superTypes` is **flat** — Kotlin's own "one superclass + N interfaces" model is not structurally distinguished in this
list by position alone. Do not assume index 0 is always the class parent; partition robustly instead:

```kotlin
val (classParents, traitParents) = irClass.superTypes.partition { !it.isInterface() /* classOrNull?.owner?.kind == ClassKind.INTERFACE */ }
require(classParents.size <= 1) { "a Kotlin class has at most one superclass" }
```

(`IrType.isInterface()` is a real extension confirmed in `compiler/ir/ir.tree/src/.../IrTypeUtils.kt`:
`classOrNull?.owner?.kind == ClassKind.INTERFACE`.) Kotlin classes with no explicit `superTypes` entry for `Any` still
need `java.lang.Object`/`scala.Any`-equivalent handling exactly as Phase 2's `StdlibSymbols` already resolves it — reuse
that class unmodified, it has no Kotlin-specific assumptions.

Confidence: HIGH — `IrClass.kt`, `IrTypeUtils.kt`, `ClassKind.kt` fetched directly from `JetBrains/kotlin` master.

## Extracting Generics/Variance (TYPE-03)

`IrTypeParameter` (confirmed directly, `compiler/ir/ir.tree/gen/.../IrTypeParameter.kt`):

```kotlin
abstract class IrTypeParameter : IrDeclarationBase(), IrDeclarationWithName {
    abstract var variance: Variance      // org.jetbrains.kotlin.types.Variance
    abstract var index: Int
    abstract var isReified: Boolean
    abstract var superTypes: List<IrType> // upper bounds
}
```

`Variance` (confirmed directly, `core/language.model/src/org/jetbrains/kotlin/types/Variance.kt`):

```kotlin
enum class Variance(val label: String, ...) {
    INVARIANT(""), IN_VARIANCE("in"), OUT_VARIANCE("out")
}
```

Mapping table (TYPE-03's exact ask):

| Kotlin `Variance`       | Kotlin source | Scala 3 declaration-site variance | TASTY encoding                                             |
|-------------------------|---------------|-----------------------------------|------------------------------------------------------------|
| `Variance.INVARIANT`    | (no modifier) | (no modifier)                     | `TYPEPARAM` (133) with no `COVARIANT`/`CONTRAVARIANT` flag |
| `Variance.OUT_VARIANCE` | `out T`       | `+T`                              | `TYPEPARAM` + `COVARIANT` flag (28)                        |
| `Variance.IN_VARIANCE`  | `in T`        | `-T`                              | `TYPEPARAM` + `CONTRAVARIANT` flag (29)                    |

`TYPEPARAM = 133`, `PARAM = 134`, `TYPEBOUNDS = 163`, `POLYtype = 169` all confirmed directly against `scala/scala3`'s
`tasty/src/dotty/tools/tasty/TastyFormat.scala` (same source Phase 2 disassembled for its own tag table in
`02-04-PLAN.md`). A generic class's `TEMPLATE` gains a `TYPEPARAM` child per type parameter (with the flag above), and
the primary constructor/methods reference them the same way dotc's own `TreePickler` does — read `TreePickler.scala`'s
`pickleParam`/`pickleTypeParamList` for the exact node shape and sequencing before writing the general pickler; do not
derive it from documentation alone (per `ARCHITECTURE.md` Pattern 2: dotc's own pickler source is a reference to read,
not a dependency to embed).

Confidence: HIGH for both the Kotlin-side enum values and the TASTY tag values (both fetched directly from primary
source). MEDIUM for the exact TASTY node nesting/ordering for a generic `TEMPLATE` — unlike Phase 2's single-parent
class, no golden-byte measurement exists yet for this shape; flagged as an Open Question below.

## Extracting Objects/Companions (TYPE-05)

`IrClass.kind == ClassKind.OBJECT` identifies any Kotlin `object`; `IrClass.isCompanion: Boolean` (also on `IrClass`,
confirmed in the same source fetch as above) distinguishes a companion object from a standalone one. A companion is
simply a member `IrClass` nested inside its owner class's `declarations` with `isCompanion = true` — no separate "link"
field to chase; the owner relationship is already the containment relationship.

On the TASTY side, this is the phase's **highest-uncertainty area** (see Open Questions): Scala's `object Foo`/
`class Foo { companion }` idiom is known (general Scala 3 compiler knowledge, not independently byte-measured this
research) to pickle as a `TYPEDEF` for the module class (flagged `OBJECT` = tag 19 as a modifier, module class name
suffixed via the `OBJECTCLASS` **name tag** = 23, i.e. `Foo$`) paired with a `VALDEF` for the singleton term (typed as
the module class), with companionship between a `class Foo` and its `object Foo`/`companion object` inferred from
same-scope, same-simple-name convention rather than an explicit cross-reference field. This is exactly the kind of claim
`PITFALLS.md`'s Pitfall 10 warns against trusting without a real-compiler round trip.

**Recommendation:** before writing the general pickler's object-handling path, run a Phase-2-style ground-truth
measurement pass: compile `object Foo`, `class Foo; object Foo` (companion), and a class with only a companion (no
standalone class body) with `ScalaOracle`, dump the `ASTs` bytes with `TastyDump`, and use that as the pickler's spec —
do not guess this shape from training data or documentation.

Confidence: HIGH for the Kotlin-side `kind`/`isCompanion` extraction (directly confirmed). MEDIUM for the TASTY
module/companion encoding sketch above (reasoned from general Scala 3 compiler-internals knowledge, not independently
measured this research cycle).

## Extracting Function/Property Modifiers

`IrFunction` (confirmed directly, `compiler/ir/ir.tree/src/.../IrFunction.kt` — hand-written, not generated, per its own
comment "This class is not autogenerated"):

```kotlin
sealed class IrFunction : IrDeclarationBase(), IrDeclarationWithVisibility, IrTypeParametersContainer {
    abstract var isInline: Boolean
    abstract var isExpect: Boolean
    abstract var returnType: IrType
    var parameters: List<IrValueParameter>   // ALL params: dispatch receiver, context, extension receiver, regular
    val dispatchReceiverParameter: IrValueParameter?  // derived: first parameter with kind == DispatchReceiver
    abstract var body: IrBody?
}
// IrSimpleFunction : IrFunction(), IrOverridableDeclaration<IrSimpleFunctionSymbol>
//   -> adds: modality: Modality, overriddenSymbols, isTailrec, isSuspend, isOperator, isInfix, correspondingPropertySymbol
// IrDeclarationWithVisibility -> var visibility: DescriptorVisibility  (on both IrFunction and IrProperty)
```

`IrProperty` (confirmed directly, `compiler/ir/ir.tree/gen/.../IrProperty.kt`): `backingField: IrField?`,
`getter: IrSimpleFunction?`, `setter: IrSimpleFunction?`, `isVar`, `isConst`, `isLateinit`, `isDelegated`; extends
`IrOverridableDeclaration<IrPropertySymbol>` so it also carries `modality`/`visibility`.

**State-of-the-art correction (verify against training data before writing extraction code):** Kotlin 2.2/2.3 replaced
the old `valueParameters: List<IrValueParameter>` + separate `dispatchReceiverParameter`/`extensionReceiverParameter`
fields with a single unified `parameters: List<IrValueParameter>`, distinguished per-entry by a new
`IrValueParameter.kind: IrParameterKind` (`DispatchReceiver`, `Context`, `ExtensionReceiver`, `Regular`). The old fields
are deprecated (scheduled removal "around 2.2.20 or 2.3"), and Kotlin 2.4.0 (this project's pinned version) is past that
migration. **Any tutorial/blog snippet (including the `bnorm.dev` compiler-plugin series, which predates this migration)
using `valueParameters`/`extensionReceiverParameter` directly is describing a removed API surface** — write extraction
code against `parameters` + `IrParameterKind` from the start. This phase's own scope (signatures/shapes only, no method
bodies) mostly needs `parameters.filter { it.kind == IrParameterKind.Regular }` plus `returnType`; extension-receiver
handling is explicitly Phase 6 (`EXT-01`/`EXT-02`), so Kettle should skip/flag (not silently drop) any
`IrParameterKind.ExtensionReceiver`/`Context` parameter encountered on an in-scope declaration this phase.

Confidence: HIGH — `IrFunction.kt`, `IrProperty.kt`, `IrParameterKind.kt`, and
`docs/backend/IR_parameter_api_migration.md` all fetched directly from `JetBrains/kotlin` master.

## Don't Hand-Roll

| Problem                                                                                                         | Don't Build                                                                 | Use Instead                                                                                                                                                      | Why                                                                                                                                                                                                                     |
|-----------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Resolving `java.lang.Object`/`scala.Any`/etc. as parent references                                              | A second stdlib-symbol resolver for the general pickler                     | Phase 2's `StdlibSymbols`/`ResolvedStdlibRef` (`kettle-tasty-emitter`), unmodified                                                                               | Already proven read-only against both Scala 3 matrix legs (EMIT-02); it has no per-shape assumptions that block reuse                                                                                                   |
| TASTY buffer/name-table/header encoding                                                                         | A second `TastyBuffer`/name-table writer                                    | Phase 2's `NameTableWriter`, `TastyFileWriter`, `TastyVersionTarget`, `CompanionClassWriter`                                                                     | Same reasoning — these are shape-agnostic primitives, not `MinimalClassDef`-specific                                                                                                                                    |
| Kotlin plugin registration boilerplate (`CompilerPluginRegistrar`, `CommandLineProcessor`, `META-INF/services`) | Custom discovery mechanism                                                  | The exact shape in `Kotlin/compiler-plugin-template`, copied structurally                                                                                        | This is the officially blessed, version-matched pattern; deviating risks subtle plugin-loading failures that are hard to diagnose                                                                                       |
| Gradle-side compiler-plugin wiring                                                                              | Hand-built `Exec`/`CompilerArgumentsProducer` task wiring                   | `KotlinCompilerPluginSupportPlugin` (`applyToCompilation`, `getPluginArtifact`, `isApplicable`)                                                                  | Standard, version-stable Gradle Kotlin plugin API (`kotlin-gradle-plugin-api`, already a dependency) — exactly what kotlinx.serialization/Compose compiler use                                                          |
| Verifying IR/tasty-query API member names from memory                                                           | Guessing method names on `tastyquery.*`/`org.jetbrains.kotlin.ir.*` classes | The disassembly-then-lock pattern Phase 2 already used for `tasty-query` (see `02-03-PLAN.md`'s `<interfaces>` block, "javap-verified against the resolved jar") | Training data is stale for fast-moving compiler-internal APIs; Kotlin's own IR parameter API changed between 2.1 and 2.4 (see above) — verify against the actual resolved `kotlin-compiler:2.4.0` jar, not recollection |

**Key insight:** almost everything genuinely reusable from Phase 2 is already reusable without modification
(`StdlibSymbols`, `NameTableWriter`, `TastyFileWriter`, `CompanionClassWriter`); the only thing that looks reusable but
isn't is `ClassPickler`/`MinimalClassDef` themselves, because they were deliberately scoped to a single test fixture,
not a general shape.

## Common Pitfalls

### Pitfall A: Assuming a facade class exists to unwrap for top-level declarations

**What goes wrong:** Building detection/unwrapping logic for a synthetic `FooKt`-style class in the IR extractor. **Why
it happens:** Java-interop documentation (and Kotlin's own JVM bytecode output) describes top-level functions as static
members of a generated class, which is true of `.class` output but not of the IR seen by `IrGenerationExtension` (see
Pattern 3 above — `FileClassLowering` runs later, JVM-backend-only). **How to avoid:** Extract top-level
`IrSimpleFunction`/`IrProperty` directly from `IrFile.declarations`; map straight to a package-level Scala3-tree node
with no wrapper. **Warning signs:** Any extraction code searching `IrClass` declarations for a name ending in the file's
capitalized name, or any test that only exercises top-level functions bundled inside a Kotlin `object`/class (never
truly top-level).

### Pitfall B: Extracting parameters via the deprecated `valueParameters`/`extensionReceiverParameter` API

**What goes wrong:** Code compiles against `kotlin-compiler:2.4.0` (deprecated-but-present APIs still exist for a
transition window) but silently mishandles context parameters/extension receivers, or breaks on a future Kotlin bump
once the deprecated accessors are removed. **How to avoid:** Use `IrFunction.parameters: List<IrValueParameter>` +
`IrValueParameter.kind: IrParameterKind` uniformly from the start (see "Extracting Function/Property Modifiers" above);
explicitly filter/skip `ExtensionReceiver`/`Context` kinds rather than relying on old fields being absent. **Phase to
address:** This phase (all extraction code) — a foundational choice, expensive to retrofit later.

### Pitfall C: Assuming `superTypes[0]` is always the class parent

**What goes wrong:** `IrClass.superTypes` is a flat `List<IrType>` with no dedicated "superclass" slot; a class with
only interface parents (rare for `class`, common conceptually) or unusual ordering could misassign the wrong type as the
class parent. **How to avoid:** Partition by `IrType.isInterface()` (confirmed extension,
`classOrNull?.owner?.kind == ClassKind.INTERFACE`) rather than trusting position. **Confidence:** MEDIUM — Kotlin's
FIR/IR generation conventionally emits the class parent first when one exists, but this research did not find an
explicit documented guarantee of that ordering; partitioning defensively costs nothing and removes the assumption
entirely.

### Pitfall D: Guessing the object/companion TASTY shape from memory instead of measuring it

**What goes wrong:** Exactly Pitfall 1/10 from the project-level `PITFALLS.md` — TASTY has no public writer spec beyond
the format-tag list; the specific node sequence for `object`/companion linkage is reasoned from general Scala compiler
knowledge in this research, not measured. **How to avoid:** Follow Phase 2's `TastyGroundTruthTest`/`ClassPicklerTest`
methodology exactly: compile real Scala 3 `object`/companion sources with `ScalaOracle`, dump with `TastyDump`, and
pickle to match before trusting any object-encoding design. **Phase to address:** This phase, before TYPE-05 is claimed
complete — see Open Questions.

### Pitfall E: Reusing `ClassPickler`'s single-parent `require()` as if it were a temporary limitation to loosen

**What goes wrong:** Attempting to "generalize" `ClassPickler` in place risks either breaking Phase 2's golden-byte
tests (which assert exact bytes for the single-parent, no-generics case) or accumulating conditional branches that make
the single well-tested path harder to trust. **How to avoid:** New pickling logic lives in new classes; `ClassPickler`/
`MinimalClassDef`/their tests are frozen phase-2 artifacts (see Pattern 4 above).

## Gradle Plugin Wiring (TYPE-01)

Confirmed directly against `Kotlin/compiler-plugin-template`'s `gradle-plugin/src/.../SimpleGradlePlugin.kt`:

```kotlin
class KettleGradlePlugin : KotlinCompilerPluginSupportPlugin {
    override fun apply(target: Project) { /* register an extension if configurability is needed later; can be a no-op body for v1 */ }
    override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean = true
    override fun getCompilerPluginId(): String = KettlePluginId.ID
    override fun getPluginArtifact(): SubpluginArtifact = SubpluginArtifact(
        groupId = "dev.kettle", artifactId = "kettle-compiler-plugin", version = kettleVersion,
    )
    override fun applyToCompilation(kotlinCompilation: KotlinCompilation<*>): Provider<List<SubpluginOption>> =
        kotlinCompilation.target.project.provider { emptyList() }
}
```

Register via `META-INF/services/org.jetbrains.kotlin.gradle.plugin.KotlinCompilerPluginSupportPlugin` (standard
`java-gradle-plugin` service-loader discovery, already scaffolded per `kettle-gradle-plugin/build.gradle.kts`'s
`java-gradle-plugin` block) or the `gradlePlugin { plugins { ... } }` DSL block. Per `ARCHITECTURE.md` Anti-Pattern 3
(already reflected in the current `kettle-gradle-plugin/build.gradle.kts`, which has **zero** project dependency on
`kettle-compiler-plugin`): `getPluginArtifact()` references the compiler-plugin module only by Maven coordinates
(`groupId`/`artifactId`/`version` strings), resolved onto a `compilerPluginClasspath` configuration by the Kotlin Gradle
Plugin itself — never a direct project/class reference. For a local multi-module build (this repo), Gradle's own
project-to-project dependency substitution makes `"dev.kettle:kettle-compiler-plugin:0.1.0-SNAPSHOT"`-style coordinates
resolve to the sibling module automatically as long as `group`/`version` (already set in the root `build.gradle.kts`'s
`allprojects` block) match.

Confidence: HIGH — fetched directly from the official template, current as of Kotlin 2.4.0/Gradle 9.6.1 (matching this
project's pinned versions).

## Test/Acceptance Strategy (Pitfall 10 applied to this phase)

`kettle-compiler-plugin/build.gradle.kts` already has `testImplementation(libs.kctfork.core)` and
`testImplementation(libs.kotlin.compiler)` wired (from Phase 1 scaffolding) — no new dependency needed.
`dev.zacsweers.kctfork:core:0.13.0` (pinned in `gradle/libs.versions.toml`) exposes a `KotlinCompilation` test DSL that
compiles Kotlin in-process and can register a compiler plugin for the compilation under test. **Verify the exact field
name on the resolved 0.13.0 jar before writing tests** — public README examples found during this research reference an
older `compilerPlugins: List<ComponentRegistrar>` (K1-era) API; Kotlin 2.4.0/K2-era kctfork almost certainly exposes
`compilerPluginRegistrars: List<CompilerPluginRegistrar>` (and a separate `commandLineProcessors` list) instead,
matching the K2 registrar type this phase actually implements. Disassemble/inspect the resolved `kctfork:core:0.13.0`
classes the same way Phase 2 did for `tasty-query` (`02-03-PLAN.md`'s javap-verification approach) rather than trusting
README text — this is exactly the "training data as hypothesis" trap the project's own research discipline exists to
catch.

Apply the three-tier pyramid per feature (TYPE-01 through TYPE-05), reusing `kettle-testkit` unmodified:

1. **In-process plugin test** (kctfork): compile a small Kotlin fixture with the real `KettlePluginRegistrar` attached;
   assert the plugin runs without crashing and a `.tasty` file lands next to the `.class` output.
2. **Structural read-back** (`TastyInspector`/`tasty-query`, already proven in Phase 1/2): assert the emitted class's
   parents/type-param variance/declared members match the Kotlin source's semantics.
3. **Real-compiler round trip** (`ScalaOracle`, already proven in Phase 2): compile a small hand-written Scala 3
   consumer file against the Kettle-emitted classpath and execute it — this is the actual acceptance bar per each of the
   five success criteria in `03-CONTEXT.md`.

For the Gradle-level acceptance criterion specifically ("running a Gradle build on a Kotlin module with the plugin
applied produces a `.tasty` file"), a real `GradleRunner`-based functional test (already implied by `java-gradle-plugin`
's test-kit conventions, no new dependency) against a tiny sample Kotlin Gradle project is the only test that actually
proves TYPE-01 end-to-end — kctfork alone proves the compiler-plugin half but not the Gradle-wiring half.

## Open Questions

1. **Exact TASTY node shape for `object`/companion linkage (TYPE-05)**
    - What we know: `IrClass.kind == ClassKind.OBJECT` + `isCompanion` fully identify the Kotlin side; TASTY's `OBJECT`
      (19) modifier flag and `OBJECTCLASS` (23) name tag exist and are named suggestively.
    - What's unclear: The precise `VALDEF`+`TYPEDEF` pairing/ordering/flag combination `scalac` actually emits for
      `object Foo` and for `class Foo` + companion — not byte-measured this research cycle (unlike Phase 2's
      single-class shape).
    - Recommendation: Run a dedicated ground-truth measurement task (mirroring `02-01`'s `TastyGroundTruthTest`
      approach) as an early task in this phase's plan, before the general pickler's object-handling path is implemented.

2. **`superTypes` ordering guarantee**
    - What we know: `IrClass.superTypes: List<IrType>` is flat; partitioning by `isInterface()` is always safe.
    - What's unclear: Whether Kotlin's FIR2IR conversion guarantees the class parent (if any) is always first — not
      confirmed from an explicit doc/comment.
    - Recommendation: Don't depend on ordering at all (see Pitfall C); no further research needed if the partition
      approach is adopted.

3. **Exact kctfork 0.13.0 field names for registering a `CompilerPluginRegistrar`**
    - What we know: The public README (possibly stale) shows `compilerPlugins`/`ComponentRegistrar` (K1-era naming).
    - What's unclear: Whether 0.13.0 (K2-era) renamed these fields.
    - Recommendation: `javap`/decompile the resolved jar at plan-execution time (same technique as `02-03-PLAN.md`), do
      not write test code against the README's field names without verifying first.

4. **General pickler `TEMPLATE`/`TYPEPARAM` nesting order for a generic class**
    - What we know: The relevant TASTY tags (`TYPEPARAM`, `PARAM`, `TYPEBOUNDS`, `POLYtype`) and their numeric values.
    - What's unclear: Exact child ordering/nesting inside `TEMPLATE` for a class with type parameters — Phase 2 only
      measured a zero-type-parameter class.
    - Recommendation: Golden-byte measurement (compile `class Box[+A](value: A)`-equivalent Scala 3 source with
      `ScalaOracle`, dump with `TastyDump`) as a required early task, exactly like Phase 2's Wave 1.

## Validation Architecture

### Test Framework

| Property           | Value                                                                                                                                      |
|--------------------|--------------------------------------------------------------------------------------------------------------------------------------------|
| Framework          | JUnit 5 (`junit-jupiter:5.14.4`, already the project-wide standard)                                                                        |
| Config file        | Per-module `tasks.test { useJUnitPlatform() }` (already present in every module's `build.gradle.kts`)                                      |
| Quick run command  | `./gradlew :kettle-compiler-plugin:test --tests "*<Feature>*"` (kctfork in-process, no Gradle-in-Gradle)                                   |
| Full suite command | `export JAVA_HOME=$(/usr/libexec/java_home -v 25) && ./gradlew build --continue` (both `-PscalaTestVersion` legs per Phase 1/2 convention) |

### Phase Requirements → Test Map

| Req ID  | Behavior                                                                                     | Test Type                                                       | Automated Command                                                              | File Exists? |
|---------|----------------------------------------------------------------------------------------------|-----------------------------------------------------------------|--------------------------------------------------------------------------------|--------------|
| TYPE-01 | Plugin hooks `IrGenerationExtension`, `.tasty` lands next to `.class` in a real Gradle build | integration (GradleRunner functional test)                      | `./gradlew :kettle-gradle-plugin:test --tests "*FunctionalTest*"`              | ❌ Wave 0    |
| TYPE-01 | Plugin runs in-process without crashing on a minimal Kotlin source                           | unit (kctfork)                                                  | `./gradlew :kettle-compiler-plugin:test --tests "*PluginRegistrarTest*"`       | ❌ Wave 0    |
| TYPE-02 | Class/interface + inheritance round-trips through real `scalac`                              | acceptance (ScalaOracle + TastyInspector)                       | `./gradlew :kettle-compiler-plugin:test --tests "*InheritanceAcceptanceTest*"` | ❌ Wave 0    |
| TYPE-03 | Generic class with `in`/`out` variance pickles to matching `+`/`-`                           | acceptance (TastyInspector variance assertion)                  | `./gradlew :kettle-compiler-plugin:test --tests "*VarianceAcceptanceTest*"`    | ❌ Wave 0    |
| TYPE-04 | Top-level function/property callable from Scala 3 with no wrapper class                      | acceptance (ScalaOracle consumer compile)                       | `./gradlew :kettle-compiler-plugin:test --tests "*TopLevelAcceptanceTest*"`    | ❌ Wave 0    |
| TYPE-05 | Object/companion appears as Scala object with companion linkage                              | acceptance, gated on Open Question 1's ground-truth measurement | `./gradlew :kettle-compiler-plugin:test --tests "*ObjectAcceptanceTest*"`      | ❌ Wave 0    |

### Sampling Rate

- **Per task commit:** targeted `--tests "*<Feature>*"` run (kctfork tier, fast, no real `scalac` invocation where
  avoidable)
- **Per wave merge:** full `ScalaOracle`/`TastyInspector` acceptance tier for every feature touched in that wave, on the
  default Scala 3 leg
- **Phase gate:** full suite green on **both** `-PscalaTestVersion` legs (3.3.8 LTS + 3.8.4 latest) before
  `/gsd:verify-work`, matching Phase 1/2's established discipline

### Wave 0 Gaps

- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/PluginRegistrarTest.kt` — kctfork-based smoke test that
  the registrar loads and `generate()` runs without throwing; covers TYPE-01's in-process half
- [ ] `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginFunctionalTest.kt` — `GradleRunner`
  -based test against a small sample project; covers TYPE-01's real-build half
- [ ] `kettle-model` — no test infra exists yet at all (module is currently empty besides `.gitkeep`); needs its own
  `src/test` scaffold for the new intermediate/scala3tree data types
- [ ] Ground-truth measurement tests for generics-with-variance and object/companion TASTY shapes (Open Questions 1 and
    4) — new `TastyGroundTruthTest`-style fixtures in `kettle-tasty-emitter`, extending (not replacing) Phase 2's
       existing one
- [ ] Framework install: none needed — JUnit 5, kctfork, `tasty-query`, and `scala3-compiler` (via `ScalaOracle`) are
  all already resolvable from every relevant module's existing `build.gradle.kts`

## Sources

### Primary (HIGH confidence)

- `github.com/JetBrains/kotlin` (fetched directly via `gh api`, master branch):
  `compiler/ir/backend.common/.../IrGenerationExtension.kt`; `compiler/ir/ir.tree/gen/.../IrClass.kt`,
  `IrTypeParameter.kt`, `IrProperty.kt`, `IrDeclarationWithVisibility.kt`, `IrOverridableDeclaration.kt`,
  `IrOverridableMember.kt`, `IrFile.kt`, `IrModuleFragment.kt`, `IrPackageFragment.kt`, `IrDeclarationContainer.kt`,
  `IrTypeParametersContainer.kt`, `IrParameterKind.kt`; `compiler/ir/ir.tree/src/.../IrFunction.kt`, `IrTypeUtils.kt`;
  `compiler/ir/backend.jvm/lower/.../FileClassLowering.kt`; `core/language.model/.../Variance.kt`;
  `core/compiler.common/.../ClassKind.kt`; `docs/backend/IR_parameter_api_migration.md`
- `github.com/Kotlin/compiler-plugin-template` (fetched directly, master branch):
  `compiler-plugin/src/.../SimplePluginComponentRegistrar.kt`, `SimpleCommandLineProcessor.kt`,
  `ir/SimpleIrGenerationExtension.kt`, `resources/META-INF/services/*`; `gradle-plugin/src/.../SimpleGradlePlugin.kt`,
  `SimpleGradleExtension.kt`
- `github.com/scala/scala3` `tasty/src/dotty/tools/tasty/TastyFormat.scala` (fetched directly, main branch) — full
  AST/name/attribute tag list, cross-checked against Phase 2's own `02-04-PLAN.md` tag table (which was independently
  disassembled from `tasty-core_3:3.8.4` during Phase 2 planning) — values agree
- This project's own `.planning/phases/02-tasty-emitter-core/02-01-PLAN.md`, `02-03-PLAN.md`, `02-04-PLAN.md` — locked
  Phase 2 contracts (`MinimalClassDef`, `QualifiedRef`, `ClassPickler`, `TastyEmitter`, `StdlibSymbols`, `TastyDump`,
  `ScalaOracle`, `TastyInspector`) read directly from disk, and the current on-disk `build.gradle.kts` for every module
  (read directly)

### Secondary (MEDIUM confidence)

- WebSearch: `kctfork` field-name claims (`compilerPlugins`/`ComponentRegistrar`) — likely stale K1-era naming; flagged
  as Open Question 3, not asserted as fact
- General Scala 3 compiler-internals knowledge for the `object`/companion TASTY encoding sketch (VALDEF+TYPEDEF pairing,
  `OBJECTCLASS` name-tag suffixing) — internally consistent with the confirmed tag list but not independently
  byte-measured this research cycle; flagged as Open Question 1

### Tertiary (LOW confidence)

- None asserted as load-bearing; all LOW-confidence findings from WebSearch were either corroborated by direct source
  fetch (promoted to HIGH) or explicitly carried into Open Questions rather than stated as fact

## Metadata

**Confidence breakdown:**

- Standard stack: HIGH — no new libraries needed; everything is already pinned in `gradle/libs.versions.toml` and proven
  in Phase 1/2
- Architecture (extraction visitor, top-level "no facade" finding, model evolution strategy): HIGH for the Kotlin IR
  mechanics (directly source-verified), MEDIUM for the recommended module/pickler restructuring (architectural judgment,
  not independently documented prior art for this exact combination)
- Pitfalls: HIGH for the IR parameter API migration and top-level facade correction (directly source-verified); MEDIUM
  for the object/companion TASTY shape (reasoned, not measured)

**Research date:** 2026-08-02 **Valid until:** 30 days for the Gradle/kctfork wiring pattern (stable-ish tooling); 7-14
days for anything touching Kotlin's own IR API surface given the confirmed history of mid-2.x parameter-API churn —
re-verify against the exact resolved `kotlin-compiler:2.4.0` jar if this research is consumed more than two weeks after
the date above

---
*Research for: Phase 3 (Kotlin IR Extraction & Core Type Mapping)*
*Researched: 2026-08-02*
