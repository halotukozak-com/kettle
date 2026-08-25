# Phase 5: Sealed Hierarchies - Research

**Researched:** 2026-08-25
**Domain:** Kotlin `sealed class`/`sealed interface` → Scala 3 `sealed trait`/`sealed abstract class` + case-class
hierarchy translation (TASTY `SEALED` flag, `@scala.annotation.internal.Child` annotations, multi-file/multi-level
subclass discovery)
**Confidence:** HIGH — the load-bearing architectural question (whole-module subclass discovery) and the exact TASTY
byte encoding for both a flat and a nested sealed hierarchy were verified directly against Kotlin 2.4.0 compiler
source (decompiled/inspected from the real `kotlin-compiler-2.4.0.jar`/sources jar already pinned in this project)
and against a REAL scalac 3.3.8 compile-and-dump of a hand-written sealed trait + case class + nested-sealed fixture,
using this project's own pinned toolchain versions. This is markedly higher confidence than the project-level
PITFALLS.md/FEATURES.md entries for this phase, which were written before this codebase existed and therefore assumed
Kettle would need to hand-build the whole-module analysis itself.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

None — this phase has no user-facing/visual decisions.

### Claude's Discretion

This phase has no user-facing/visual decisions — it's backend compiler-plugin plumbing with concrete, technical success
criteria (same category as Phases 1-4, all of which used Claude's Discretion). All implementation choices are at
Claude's discretion, guided by:

- Research findings in `.planning/research/FEATURES.md`: sealed hierarchies must map to a **sealed trait/abstract class
  + case-class subtypes**, not a Scala 3 `enum` — Kotlin sealed classes impose none of the constraints Scala 3 `enum`
  requires (subclasses can be `data class`, plain `class`, or nested `object`; can live in separate files since Kotlin
  1.5; can carry arbitrary extra members per subtype)
- Explicit dependency noted in FEATURES.md: "Data classes → case classes is a prerequisite for sealed-hierarchy
  fidelity, not an independent feature" — Phase 4's case-class runtime backing (module class + `Product`/`Equals`
  bytecode augmentation) is the direct foundation for sealed-subtype-that-is-a-data-class shapes here
- `.planning/research/PITFALLS.md` Pitfall 3 (whole-module subclass discovery): Scala's exhaustiveness checker and the
  JVM-level `@scala.annotation.internal.Child` annotations require **all** direct subclasses to be known at the moment
  the sealed supertype's TASTY is finalized/emitted. Kotlin only requires same-package-same-module, not same-file —
  subclasses may legally live in separate files. A per-file/per-class IR-generation hook that emits TASTY before all
  sibling files are resolved will silently under-report children, producing either false non-exhaustiveness or a
  false-safe `match` with a real runtime `MatchError` risk. This phase requires a genuine two-pass whole-module
  discovery step (find all direct subclasses across the entire module before emitting the sealed supertype's TASTY),
  not an incremental/streaming approach
- Nested/multi-level hierarchies (a sealed subtype that is itself sealed) must remain exhaustiveness-checkable at every
  level, not just the root — this is SEALED-03's explicit success criterion and should inform how the subclass-discovery
  and `@Child`-encoding logic is structured (recursive, not root-only)

### Deferred Ideas (OUT OF SCOPE)

- Extension functions, method-body IR translation (Phases 6-7) — a Kotlin `when` expression over a sealed hierarchy
  becoming a genuine Scala 3 `match` with correct branch bodies is explicitly Phase 7's BODY-02, not this phase's
  concern; this phase only needs to make the *type-level* hierarchy exhaustively matchable, not translate `when`/`match`
  bodies themselves
- Arrow real-world validation (`Either`/`Ior` sealed hierarchies with generic variance) — Phase 8
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SEALED-01 | Generated TASTY represents Kotlin sealed classes/interfaces as Scala 3 sealed trait + case-class hierarchies (not Scala 3 `enum`) | Architecture Patterns (model changes), Code Examples (measured `SEALED` flag + `@Child` byte shapes for both a `sealed trait` root and a `sealed abstract class`-style root by analogy to the already-proven enum root shape) |
| SEALED-02 | Sealed hierarchy subclass discovery is complete across multiple Kotlin files within the same module before TASTY is emitted (two-pass whole-module analysis) | Architecture Patterns Pattern 1 (`IrClass.sealedSubclasses` / `FirSealedClassInheritorsProcessor` — Kotlin's own frontend already performs the two-pass whole-module analysis before `IrGenerationExtension.generate` fires); Don't Hand-Roll |
| SEALED-03 | Nested/multi-level Kotlin sealed hierarchies remain exhaustiveness-checkable on the Scala 3 side at every level, not just the root | Code Examples (measured: `NestedChild`, itself sealed, carries its own `SEALED`/`TRAIT` flags and its own `@Child` list of only its direct children — confirmed both on the Kotlin-source side, via `FirSealedClassInheritorsProcessor`'s per-parent inheritor collection, and on the Scala3-target side, via a real scalac compile+dump) |
</phase_requirements>

## Summary

The single most important finding of this research is that **the "two-pass whole-module sealed-subclass discovery"
problem CONTEXT.md and PITFALLS.md Pitfall 3 both flag as this phase's central risk is already solved by the Kotlin
compiler itself**, before Kettle's `IrGenerationExtension` ever runs. Verified directly against the pinned
`kotlin-compiler-2.4.0` sources: Kotlin's K2 frontend runs a dedicated global resolution phase,
`FirSealedClassInheritorsProcessor` (`FirResolvePhase.SEALED_CLASS_INHERITORS`), which is *itself* a genuine two-pass
collector/transformer over `Collection<FirFile>` — i.e. every file in the current module — executed once, before
Fir2Ir conversion. Its result is copied onto `IrClass.sealedSubclasses: List<IrClassSymbol>` during Fir2Ir
(`Fir2IrVisitor.kt`: `if (regularClass.isSealed) irClass.sealedSubclasses = regularClass.getIrSymbolsForSealedSubclasses()`),
which happens for **every** file, well before `IrGenerationExtension.generate(IrModuleFragment, ...)` is invoked. By
the time Kettle's `IrModuleExtractor` runs, every sealed `IrClass` in the module already carries a complete, correct,
per-level (direct-children-only) list of its own subclasses, resolved regardless of which file declared them or which
order `IrModuleExtractor` visits files in. This same field is trusted deeply enough that Kotlin's own JVM backend uses
it, unmodified, to emit the real Java 17+ `PermittedSubclasses` class-file attribute
(`ClassCodegen.generatePermittedSubclasses()`). **Kettle should read `IrClass.sealedSubclasses`, not hand-build a
second whole-module analysis pass** — this eliminates the largest architectural risk item this phase was expected to
carry.

The second major finding is the exact TASTY byte shape for `@Child` on a sealed hierarchy whose children are case
classes (the common case — matches CONTEXT.md's own framing that "most real sealed subtypes are themselves data
classes"), verified by compiling a hand-written `sealed trait Shape { case class Circle; case class Square }` plus a
two-level `sealed trait Nested { sealed trait NestedChild { case class NestedLeaf } ; case class OtherNestedChild }`
fixture with the project's own pinned scalac 3.3.8 and dumping the raw TASTY node tree with `dotc`'s own
`TastyPrinter`. Two concrete, previously-unmeasured facts fall out of this, both documented in Code Examples below:
(1) a **class-shaped** `@Child` argument is an ordinary package-qualified `TYPEREF`, not the `TERMREF`-in-`TYPEAPPLY`
shape Phase 4's enum work already built for **term-shaped** (companion-val) children — this pickler already has the
exact primitive needed (`typeRef()`), it just needs a second `Scala3Annotation` argument shape; and (2) the measured
flag-write order for a plain (non-enum) `sealed trait` is `SEALED` before `TRAIT`, which differs from this pickler's
current hardcoded `TRAIT, CASE, ENUM, SEALED, ABSTRACT` order — a discrepancy that needs a targeted real-scalac
acceptance check (not just a byte-diff) before deciding whether it needs fixing, following this project's own
established "prove real-scalac acceptance, don't just match dotc's bytes" precedent from the enum `@Child` work.

Nested/multi-level correctness (SEALED-03) is confirmed on *both* sides of the pipeline independently: Kotlin's own
`FirSealedClassInheritorsProcessor` attaches inheritors per immediate sealed parent (a grandchild is recorded only
against its own direct parent, never against an ancestor), and the real scalac dump shows the identical shape —
`NestedChild` (itself sealed) carries its own `SEALED`/`TRAIT` flags plus its own single-entry `@Child` list
(`NestedLeaf`), completely independent of `Nested`'s own two-entry `@Child` list. No transitive-closure computation is
needed or wanted; the "two-pass" analysis Kettle must reuse (not rebuild) is inherently per-level already.

**Primary recommendation:** Extend `KClassDecl` with `isSealed`/`sealedSubclasses: List<KTypeRef>` populated directly
from `irClass.sealedSubclasses` (no new analysis pass); extend `Scala3Annotation` with a type-argument-shaped `@Child`
variant reusing the pickler's existing `typeRef()` helper; wire `KotlinToScala3Mapper.mapClassDef` to set
`isSealed`/`annotations` for any `decl.isSealed` class exactly the way it already does for `decl.isData` and enum
roots; leave `RuntimeBackingSpec`/`CaseClassRuntimeBacking`/`RuntimeBackingPass` untouched (verified: Scala 3
exhaustiveness checking is a TASTY-only mechanism with no JVM-bytecode-level counterpart Kettle needs to emit).

## Standard Stack

No new dependencies. This phase is pure extension of the existing `kettle-model` → `kettle-mapper` →
`kettle-tasty-emitter` pipeline already proven through Phases 3-4, using the same pinned versions confirmed still
current and still installed in this environment:

| Library | Version (verified installed) | Purpose | Why Standard |
|---------|-------------------------------|---------|---------------|
| `org.jetbrains.kotlin:kotlin-compiler` | 2.4.0 | `IrClass.sealedSubclasses` / `IrClass.modality == Modality.SEALED` — both already present and used identically to existing `isAbstract`/`isData` reads in `IrModuleExtractor` | Same compiler already pinned project-wide; no plugin-API surface change needed (`IrGenerationExtension` only, no new FIR extension) |
| `org.scala-lang:scala3-compiler_3` | 3.3.8 / 3.8.4 (both already pinned as the CI matrix) | Acceptance-test oracle only, per the existing three-rungs-of-evidence pattern | Both versions were used directly during this research to produce and cross-check the measured TASTY shapes below |
| `dotty.tools.tasty` (`tasty-core_3`, already a `kettle-tasty-emitter` dependency) | 3.3.8 / 3.8.4 | `TastyFormat.SEALED()` (already used), no new tag needed for the class-shaped `@Child` argument | The exact same `TYPEREF`/`APPLY`/`TYPEAPPLY`/`SELECTin`/`NEW` primitives Phase 4 already uses for the enum `@Child` shape cover the class-shaped variant too |

**Installation:** none — no `build.gradle.kts` changes needed for this phase.

**Version verification:** re-confirmed against this project's own installed Gradle cache during this research
(`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-compiler/2.4.0/...`,
`~/.gradle/caches/modules-2/files-2.1/org.scala-lang/scala3-compiler_3/{3.3.8,3.8.4}/...`) — identical to
STACK.md/project config, no drift.

## Architecture Patterns

### Recommended Project Structure

No new modules or packages. Every change lands in existing files, following the exact same pattern Phase 4's enum
work already established:

```
kettle-model/
  intermediate/KotlinDecls.kt   # KClassDecl: + isSealed, + sealedSubclasses: List<KTypeRef>
  scala3/Scala3Tree.kt          # Scala3Annotation: + typeArgument: Scala3TypeRef? (alternative to termArgumentOwner/Name)
                                 # Scala3ClassDef.isSealed/annotations ALREADY EXIST (04-02) — zero changes needed here
kettle-compiler-plugin/
  ir/IrModuleExtractor.kt       # extractClass(): read irClass.modality == Modality.SEALED and irClass.sealedSubclasses
kettle-mapper/
  SealedHierarchySynthesis.kt   # NEW, mirrors EnumSynthesis.kt: childAnnotations(subclasses: List<Scala3TypeRef>)
  KotlinToScala3Mapper.kt       # mapClassDef(): set isSealed / annotations for decl.isSealed, same shape as decl.isData/enum root wiring
kettle-tasty-emitter/
  pickle/Scala3TreePickler.kt   # annotation(): branch on ann.typeArgument != null -> typeRef(...) instead of TERMREF+ownerReference
                                 # pickleClass(): flag-order question, see Common Pitfalls — verify before changing
```

### Pattern 1: Trust `IrClass.sealedSubclasses` — Kotlin's frontend already did the whole-module two-pass analysis

**What:** Kotlin's K2 frontend runs `FirSealedClassInheritorsProcessor` as a dedicated global resolve phase
(`FirResolvePhase.SEALED_CLASS_INHERITORS`), strictly before Fir2Ir conversion. Verified directly from
`kotlin-compiler-2.4.0-sources.jar` (`org/jetbrains/kotlin/fir/resolve/transformers/FirSealedClassInheritorsProcessor.kt`):

```kotlin
class FirSealedClassInheritorsProcessor(...) : FirGlobalResolveProcessor(session, scopeSession, FirResolvePhase.SEALED_CLASS_INHERITORS) {
    override fun process(files: Collection<FirFile>) {
        val sealedClassInheritorsMap = mutableMapOf<FirRegularClass, MutableSet<ClassId>>()
        val inheritorsCollector = InheritorsCollector(session)
        files.forEach { it.accept(inheritorsCollector, sealedClassInheritorsMap) }   // PASS 1: collect, whole module
        files.forEach { it.transformSingle(InheritorsTransformer(sealedClassInheritorsMap), null) } // PASS 2: attach
    }
    class InheritorsCollector(...) {
        override fun visitRegularClass(regularClass: FirRegularClass, data: ...) {
            regularClass.declarations.forEach { it.accept(this, data) }   // recurses into nested sealed types too
            for (typeRef in regularClass.superTypeRefs) {
                val parent = extractClassFromTypeRef(typeRef).takeIf { it?.modality == Modality.SEALED } ?: continue
                if (parent.classId.packageFqName != regularClass.classId.packageFqName) continue  // Kotlin's own restriction
                data.computeIfAbsent(parent) { mutableSetOf() } += regularClass.symbol.classId    // attaches to DIRECT parent only
            }
        }
    }
}
```

This is *exactly* the two-pass ("collect everything across all files", then "attach") analysis PITFALLS.md Pitfall 3
worried Kettle would need to hand-build. It runs over `files: Collection<FirFile>` — every file in the current
module/compilation session, not just the current file — and it is unconditional: it always runs before Fir2Ir, for
every sealed class in every file. The `parent.classId.packageFqName != regularClass.classId.packageFqName` check
confirms PITFALLS.md's "same package" framing precisely (Kotlin's own compiler rejects cross-package sealed
subclasses at the FIR level; Kettle will never see a legally-compiled cross-package case to worry about).

`Fir2IrVisitor.kt` then copies this onto the IR class Kettle actually reads:

```kotlin
val irClass = classifierStorage.getIrClass(regularClass)
if (regularClass.isSealed) {
    irClass.sealedSubclasses = regularClass.getIrSymbolsForSealedSubclasses()
}
```

— for every sealed `IrClass`, regardless of file, before `IrGenerationExtension.generate` is ever invoked. Confirmed
this is not a doc-only field but a backend-trusted one: Kotlin's own JVM backend
(`backend/jvm/codegen/ClassCodegen.kt`) reads the identical field, unmodified, to emit the real Java 17+
`PermittedSubclasses` class attribute:

```kotlin
private fun generatePermittedSubclasses() {
    val sealedSubclasses = irClass.sealedSubclasses
    if (sealedSubclasses.isEmpty()) return
    for (sealedSubclassSymbol in sealedSubclasses)
        classVisitor.visitPermittedSubclass(typeMapper.mapClass(sealedSubclassSymbol.owner).internalName)
}
```

**When to use:** `IrModuleExtractor.extractClass` — read `irClass.modality == Modality.SEALED` for `isSealed`, and
`irClass.sealedSubclasses.map { it.owner }` for the direct-children list, building each as an ordinary `KTypeRef` the
exact same way `IrType.toKTypeRef()` already does from a `classIdOrFail` (packageFqName + relativeClassName). No
second module-wide pass, no reverse index, no mutable state carried between file visits — `KModule` already holds
every file's declarations from one `extract(module: IrModuleFragment)` call (confirmed: `module.files.map {
extractFile(it) }` already sees the whole module), but even that isn't load-bearing for correctness here, because
`irClass.sealedSubclasses`'s `IrClassSymbol`s are already fully resolved regardless of extraction order — the mapper
only ever needs each child's *name* (package + simple name) to write a `@Child` annotation, never the child's own
`KClassDecl`/`Scala3ClassDef` object.

**Trade-offs:** Accessing `IrClassSymbol.owner` requires the same `@OptIn(UnsafeDuringIrConstructionAPI::class)`
already used elsewhere in `IrModuleExtractor.kt` for `IrType.isInterfaceType()` — confirmed via `javap` against the
real `kotlin-compiler-2.4.0.jar`: `IrBindableSymbol.getOwner()` carries `@UnsafeDuringIrConstructionAPI`. Easy to miss
(compile error, not silent breakage) if a future implementer doesn't reuse the existing opt-in pattern.

### Pattern 2: Recursion falls out for free — every sealed node gets its own flags + its own direct-children `@Child` list

**What:** Because `FirSealedClassInheritorsProcessor.InheritorsCollector.visitRegularClass` recurses into
`regularClass.declarations` unconditionally and attaches each inheritor only to its immediate sealed parent (never
walking further up), `IrClass.sealedSubclasses` is inherently **direct children only**, for every sealed class in the
module including intermediate ones. Verified end-to-end against real scalac output (Code Examples below): a
two-level hierarchy (`Nested` sealed trait → `NestedChild` sealed trait → `NestedLeaf` case class, plus
`OtherNestedChild` case class directly under `Nested`) produces a `Nested.tasty` whose `@Child` list has exactly two
entries (`NestedChild`, `OtherNestedChild`) and a *separate* `NestedChild.tasty` whose own `@Child` list has exactly
one entry (`NestedLeaf`) — `Nested` never lists `NestedLeaf`.

**When to use:** This is exactly SEALED-03's requirement ("recursive, not root-only"). The mapper needs no special
recursive-walk logic of its own — `mapClassDef` already runs once per `KClassDecl` regardless of nesting depth
(Kettle already emits one independent `Scala3SourceUnit`/`.tasty` file per class, sealed or not); the ONLY new logic
needed is "if `decl.isSealed`, attach `@Child` annotations for `decl.sealedSubclasses`" inside that existing per-class
function. Because `irClass.sealedSubclasses` is already correctly scoped to direct children by Kotlin's own frontend,
applying this rule uniformly to every sealed `KClassDecl` (root or intermediate) is sufient — no special-casing "is
this the root" is needed anywhere in the mapper or pickler.

**Trade-offs:** None identified — this is strictly simpler than a hand-rolled recursive discovery pass would have
been.

### Pattern 3: Sealed-hierarchy emission needs no changes to `Scala3SourceUnit`/file-emission architecture

**What:** Each sealed subclass (case class, plain class, or object; same file or a different file) continues to
become its own fully independent `Scala3SourceUnit`/`.tasty`/`.class` output, exactly like every other class Phases
3-4 already emit. The sealed root's own `Scala3SourceUnit` carries `@Child` annotations that reference subclasses
*purely by name* (`Scala3TypeRef`, i.e. package + simple name), never by a live reference to the subclass's own
`Scala3ClassDef` object. This means emission order across files is provably irrelevant: unit A (the sealed root) never
needs unit B (a subclass, possibly from a different file) to have been mapped or pickled yet — it only needs to know
B's *name*, which `KClassDecl.sealedSubclasses: List<KTypeRef>` already supplies straight from the Kotlin IR.

**When to use:** Confirms no change is needed to `KettleTastyPipeline`, `Scala3SourceUnit`, or the per-file iteration
order in `IrModuleExtractor`/`KotlinToScala3Mapper` — the "two-pass" property this phase's success criteria demand is
fully satisfied by Pattern 1 alone (Kotlin's frontend already resolved the whole-module subclass map before Kettle's
extractor ever runs); nothing downstream needs its own ordering guarantee.

### Pattern 4: Runtime backing needs zero changes — sealed-hierarchy exhaustiveness is TASTY-only, not a JVM-bytecode mechanism

**What:** Directly verified with `javap -v` against a real scalac 3.3.8-compiled `sealed trait Shape` /
`case class Circle`: with no `-release`/`-Xtarget` flag (the default the existing `ScalaOracle`/`kettle-testkit`
harness uses, targeting older bytecode), the compiled `Shape.class` carries `ACC_PUBLIC, ACC_INTERFACE, ACC_ABSTRACT`
and **no** `PermittedSubclasses` attribute — scalac's own exhaustiveness checking is driven entirely by the `SEALED`
TASTY flag + `@Child` TASTY annotations read back from `.tasty`/classpath at compile time, never by any JVM-level
marker on the `.class` file itself. (A newer Java target *would* add `PermittedSubclasses` on the Scala side too, but
this is orthogonal to and not required for exhaustiveness checking — confirmed by the fact Phase 4's enum
exhaustiveness already worked end-to-end, per `EnumShapeAcceptanceTest`/`EnumClassCaseAcceptanceTest`, using the exact
same "no JVM-level marker" TASTY-only mechanism.)

**When to use:** Directly answers CONTEXT.md's open framing ("`SEALED` TASTY flag plus `@Child` annotation encoding
... subclasses that are data classes route through Phase 4's existing `CaseClassRuntimeBacking`/`RuntimeBackingPass`
machinery unchanged") — confirms literally zero new `RuntimeBackingSpec`/`RuntimeBackingKind` variant, zero new
`ClassFileEditor` logic, and zero new JVM bytecode work is needed for this phase. A sealed subtype that is a Kotlin
data class is *already* fully handled by Phase 4's `RuntimeBackingSpec.of()` (keyed purely on `classDef.isCase`,
oblivious to whether that class also extends a sealed parent) — this phase only adds work in `kettle-model`,
`kettle-mapper`, and `kettle-tasty-emitter/pickle`, never in `kettle-tasty-emitter/classfile`.

**Trade-offs:** A Kotlin sealed subtype that is a plain `object` (not a data class, not a companion) is architecturally
representable (`Scala3SourceUnit` already allows an `objectDef`-only unit, e.g. the existing `$package` facade
pattern) but its own runtime shape (a term/singleton `@Child` child, not a class/type one — see Open Questions) has
not been measured this research pass; flagged below, not resolved.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Whole-module sealed-subclass discovery across files (SEALED-02) | A second `KModule`-level two-pass analysis pass (e.g. building a `Map<SealedParent, List<Child>>` by walking every `KFileDecl` in `kettle-mapper` before emitting anything) | `IrClass.sealedSubclasses` (already populated by Kotlin's own `FirSealedClassInheritorsProcessor`, verified above) | Kotlin's frontend already performs exactly this analysis, whole-module, before `IrGenerationExtension.generate` runs; duplicating it in Kettle's own code would be redundant, would need to independently reproduce the same-package restriction and recursive nested-sealed handling Kotlin already gets right, and would risk disagreeing with Kotlin's own notion of "which files are in this module" |
| Recursive multi-level `@Child` computation (SEALED-03) | A recursive walk in `kettle-mapper` that, for a sealed root, transitively enumerates all descendants and decides which annotation goes on which node | Apply the same "if `decl.isSealed`, annotate with `decl.sealedSubclasses`" rule uniformly per-`KClassDecl`, sealed or not, root or intermediate | `irClass.sealedSubclasses` is already correctly scoped to *direct* children only, at every level (verified: `NestedChild`'s own `sealedSubclasses` excludes `Nested`'s other children and vice versa) — recursion is a property of "call the same per-class mapping function for every sealed class", not a property that needs its own tree-walk |
| A JVM-bytecode-level "sealed" marker (`PermittedSubclasses`, an ASM-level flag, etc.) | Any new `RuntimeBackingKind`/`ClassFileEditor` logic for sealed hierarchies | Nothing — reuse Phase 4's `CaseClassRuntimeBacking`/`RuntimeBackingPass` completely unchanged for any sealed subtype that is a data class | Verified via `javap`: scalac's own exhaustiveness checking never reads a JVM-level marker; it is a pure TASTY/compile-time mechanism (see Pattern 4) |

**Key insight:** This phase's biggest risk, as scoped by CONTEXT.md and PITFALLS.md before this codebase existed, was
assumed to be *building* a two-pass whole-module analysis. The actual work is almost entirely *reading data Kotlin's
own compiler already computed* and *carrying it through three existing, already-proven pipeline stages* (extractor →
mapper → pickler) using patterns (`isData`-style boolean flags, `annotations: List<Scala3Annotation>`, the existing
`typeRef()` pickler primitive) every one of which Phase 4 already built and proved for the structurally analogous
enum-root case.

## Common Pitfalls

### Pitfall 1: A class-shaped `@Child` argument is a `TYPEREF`, not the `TERMREF`-in-`TYPEAPPLY` shape Phase 4 already built

**What goes wrong:** Phase 4's enum work (`EnumSynthesis.childAnnotations`, `Scala3TreePickler.annotation()`) only
ever needed to encode a **term**-shaped `@Child` argument (a companion `val`, i.e. a singleton/module reference) —
that's why `Scala3Annotation` only has `termArgumentOwner`/`termArgumentName` fields today, and why the pickler writes
`TERMREF <name> -> <owner reference>` inside the `TYPEAPPLY`. A sealed hierarchy's children are usually **case
classes** — a fundamentally different kind of symbol (a type, not a term), and dotc's own `Annotations.Child` source
confirms this explicitly: the annotation's type argument is built from `sym.owner.thisType.select(sym.name, sym)`,
which produces a `TermRef` for a term symbol (val/object) but a plain member-`TypeRef` for a type symbol (a class).
Reusing the enum shape unmodified for a case-class child would either crash the pickler (no term owner/name to plug
in) or, worse, produce a plausible-looking-but-wrong `TERMREF` where dotc expects a `TYPEREF`.

**Why it happens:** Phase 4 only ever needed the term-child shape (enum cases), so the model (`Scala3Annotation`) and
pickler (`annotation()`) were never generalized to the type-child shape — an easy trap for an implementer who
pattern-matches "Phase 4 already solved `@Child`" without checking which symbol kind it solved it for.

**How to avoid:** Verified via real scalac 3.3.8 compile + `TastyPrinter` dump of `sealed trait Shape { case class
Circle(...); case class Square(...) }` (full byte trace in Code Examples): the class-shaped argument is
`TYPEREF <ChildSimpleName> -> TERMREFpkg <package>` — i.e. **exactly** what this pickler's existing `typeRef(ref,
owner=null)` helper already produces for any ordinary top-level type reference (confirmed by reading
`Scala3TreePickler.typeRef()`: for a non-applied, non-owner-qualified, non-type-param `Scala3TypeRef`, it already
writes precisely `TYPEREF <simple> -> TERMREFpkg <package>`). No new low-level TASTY primitive is needed — add a
`typeArgument: Scala3TypeRef?` field to `Scala3Annotation` (mutually exclusive with the existing
`termArgumentOwner`/`termArgumentName` pair), and branch in `annotation()`: if `typeArgument != null`, splice in
`typeRef(ann.typeArgument, owner)` in place of the existing `TERMREF + ownerReference(...)` construction.

**Warning signs:** A test that only exercises the enum `@Child` path (single companion-val child) and never a
case-class `@Child` path would not catch this — Wave 0 test fixtures must include an actual `sealed trait` + `case
class` pair, not just reuse the enum ground-truth fixtures.

### Pitfall 2: Measured flag-write order (`SEALED` before `TRAIT`) does not match this pickler's current hardcoded order — verify before "fixing"

**What goes wrong:** `Scala3TreePickler.pickleClass()`'s flags block currently writes, in this fixed order: `TRAIT`
(if `isTrait`), `CASE`, `ENUM`, `SEALED`, `ABSTRACT`. This order was measured and correct for Phase 4's two exercised
combinations (a plain `isCase` class: `CASE` only; an enum root: `ENUM, SEALED, ABSTRACT`, never `isTrait`). Phase 5
introduces a NEW combination this pickler has never exercised: `isTrait=true` together with `isSealed=true` (a Kotlin
`sealed interface`). Compiling `sealed trait Shape` with real scalac 3.3.8 and dumping it with `TastyPrinter` shows
the measured order is **`SEALED` then `TRAIT`** — the reverse of what this pickler's current code would write for
that same combination.

**Why it happens:** dotc's own flag-writing order is apparently governed by the order modifiers were assigned to the
underlying `Symbol` during typechecking, not a single fixed global sequence — Phase 4 only ever measured two
combinations, and this pickler generalized that into one hardcoded sequence that happens to be wrong for the new
`TRAIT`+`SEALED` combination.

**How to avoid:** Do **not** assume this needs fixing by reordering the code, and do not assume it's safe to ignore
either — resolve this the way this project's own precedent (the enum `@Child` TERMREF-by-name-vs-address-form
deviation, proven real-scalac-accepted rather than byte-matched) already establishes: write a targeted ground-truth
test that compiles a plain `sealed trait` fixture through Kettle's *existing* flag order unchanged and confirms real
scalac (both 3.3.8 and 3.8.4) accepts it and performs correct exhaustiveness checking (`-Werror` + a genuinely
non-exhaustive `match` still gets diagnosed). TASTY modifier/flag tags are conventionally read by the unpickler in an
order-flexible loop (not position-dependent), so this is likely a non-issue in practice — but it must be **verified**,
not assumed, before deciding whether `pickleClass()` needs any change at all.

**Warning signs:** Skipping a real-scalac round trip for the plain-`sealed trait`-no-`isCase`-no-`isEnum` combination
and only testing case-class children (which never carry these two flags together) would let this slip through
untested.

### Pitfall 3: Kotlin `object` sealed subtypes need the term-shaped `@Child` argument, whose exact top-level (non-companion) shape is unmeasured

**What goes wrong:** CONTEXT.md explicitly notes Kotlin sealed subclasses "can be `data class`, plain `class`, or
nested `object`" — a plain `object` subtype needs a **term**-shaped `@Child` argument (like the existing enum case),
not the newly-added type-shaped one. But Phase 4's existing term-shaped encoding (`ownerReference()`,
`ownerModuleTypeRef()`) was built and measured specifically for a companion-object-owned enum case (`Color$.RED`-style
owner chain: `THIS` + module `TYPEREF`). A sealed hierarchy's `object` subtype is typically a **top-level** singleton
(not anyone's companion), whose own reference shape (`TERMREF <name> -> TERMREFpkg <package>`, most likely, by
analogy with the now-measured class case's simplicity) has not been independently verified this research pass.

**Why it happens:** This research prioritized the higher-frequency, Arrow-relevant case (case-class children, per
CONTEXT.md's own framing: "most real sealed subtypes are themselves data classes"); the `object`-subtype case is
real but lower-priority and was not measured against real scalac in the time available.

**How to avoid:** Treat as an explicit Wave 0 / early-planning ground-truth gap (see Open Questions) — compile a
`sealed trait Foo; case object Bar extends Foo` (or plain `object`) fixture with real scalac and dump its `@Child`
shape the same way this research did for the class case, before writing the mapper/pickler code for `object`
children. Do not assume the enum's `ownerReference()` machinery applies unchanged; it may need a simpler top-level
variant.

**Warning signs:** A `Scala3Annotation` term-argument path that silently reuses `EnumSynthesis`'s
companion-object-owner assumption for a top-level `object` sealed child would produce a plausible-but-wrong owner
chain, caught only by a real-scalac round trip, never by unit tests against the model alone.

## Code Examples

Verified patterns from a real scalac 3.3.8 compile (this project's own pinned toolchain) of a hand-written fixture,
dumped with `dotc`'s own `dotty.tools.dotc.core.tasty.TastyPrinter`:

### Flat sealed hierarchy — `sealed trait Shape { case class Circle(radius: Double); case class Square(side: Double) }`

```
TYPEDEF(78) 4 [Shape]
  TEMPLATE(13)
    TYPEREF 5 [Object] -> TERMREFpkg 8 [java.lang]
    DEFDEF(7) 9 [<init>]
      EMPTYCLAUSE
      TYPEREF 10 [Unit] -> TERMREFpkg 11 [scala]
      STABLE
  SEALED
  TRAIT
  ANNOTATION(16)         -- @SourceFile(...), irrelevant to sealed hierarchies
  ANNOTATION(20)
    TYPEREF 22 [Child] -> SHAREDtype 28
    APPLY(14)
      TYPEAPPLY(12)
        SELECTin(6) 24 [<init>[Signed Signature(List(1),...Child) @<init>]]
          NEW
            SHAREDtype 44
          SHAREDtype 44
        TYPEREF 25 [Square] -> TERMREFpkg 3 [kettle.sample]     -- CLASS-shaped @Child argument
  ANNOTATION(18)
    SHAREDtype 44          -- same Child tycon, written again per Kettle's own "no address back-references" invariant
    APPLY(14)
      TYPEAPPLY(12)
        SELECTin(6) 24 [...]
          NEW
            SHAREDtype 44
          SHAREDtype 44
        TYPEREF 26 [Circle] -> SHAREDtype 62      -- (SHAREDtype here = same TERMREFpkg 3 [kettle.sample] written earlier)
```

Note: `Square` appears before `Circle` in the emitted `@Child` list despite being declared second in source — dotc's
own internal ordering is not source-declaration order. Kettle does not need to reproduce dotc's exact internal
ordering (only completeness matters for exhaustiveness); use whatever order `irClass.sealedSubclasses` provides.

### Multi-level nesting — `sealed trait Nested { sealed trait NestedChild extends Nested { case class NestedLeaf(x: Int) }; case class OtherNestedChild(y: Int) }`

`Nested.tasty`: `SEALED TRAIT` + two `@Child` entries (`OtherNestedChild`, `NestedChild`) — both class-shaped `TYPEREF`s,
identical structure to the flat case above.

`NestedChild.tasty` (the intermediate sealed node — itself a subclass of `Nested` AND itself sealed):

```
TYPEDEF(64) 4 [NestedChild]
  TEMPLATE(19)
    TYPEREF 5 [Object] -> TERMREFpkg 8 [java.lang]
    IDENTtpt 9 [Nested]                    -- its own trait parent, ordinary mixin shape (already-proven Phase 3 pattern)
      TYPEREF 9 [Nested] -> TERMREFpkg 3 [kettle.sample]
    DEFDEF(7) 10 [<init>]
      EMPTYCLAUSE
      TYPEREF 11 [Unit] -> TERMREFpkg 12 [scala]
      STABLE
  SEALED
  TRAIT
  ANNOTATION(16)          -- @SourceFile
  ANNOTATION(20)
    TYPEREF 23 [Child] -> SHAREDtype 34
    APPLY(14)
      TYPEAPPLY(12)
        SELECTin(6) 25 [...]
          NEW
            SHAREDtype 50
          SHAREDtype 50
        TYPEREF 26 [NestedLeaf] -> SHAREDtype 17   -- its OWN, single, direct child only — never OtherNestedChild
```

`NestedChild`'s `@Child` list contains exactly `NestedLeaf` — `Nested`'s other child `OtherNestedChild` never appears
here, confirming direct-children-only scoping recurses correctly with zero extra logic needed beyond applying the
same per-class rule uniformly.

### Existing pickler primitive that already produces the class-shaped `@Child` argument verbatim

```kotlin
// dev.kettle.emitter.pickle.Scala3TreePickler — ALREADY EXISTS, unchanged
private fun typeRef(ref: Scala3TypeRef, owner: Scala3ClassDef?): ByteArray {
    // ...
    if (!ref.isTypeParamRef) {
        return buffer {
            it.writeByte(TastyFormat.TYPEREF())
            it.writeNat(names.utf8(ref.simpleName))
            it.writeByte(TastyFormat.TERMREFpkg())
            it.writeNat(names.qualified(ref.packageName))
        }
    }
    // ...
}
```

Calling `typeRef(childRef, owner = null)` for a plain top-level `Scala3TypeRef` produces exactly the measured
`TYPEREF <simple> -> TERMREFpkg <package>` shape above — no new primitive needed, only a new call site inside
`annotation()`.

### Existing multi-file test harness already supports the SEALED-02 acceptance shape

```kotlin
// dev.kettle.plugin.support.KettleCompilation — ALREADY EXISTS, unchanged
KettleCompilation.compile(
    "Shape.kt" to "package kettle.sample\nsealed interface Shape",
    "Circle.kt" to "package kettle.sample\ndata class Circle(val radius: Double) : Shape",
    "Square.kt" to "package kettle.sample\ndata class Square(val side: Double) : Shape",
)
```

`KettleCompilation.compile(vararg sources: Pair<String, String>, ...)` already accepts multiple named source files in
one `kctfork` compilation and already exposes `onModuleExtracted`/`onIrModule` hooks — the exact shape SEALED-02's
acceptance test needs, with zero changes to test-support code.

## State of the Art

| Old Approach (assumed in project-level PITFALLS.md, written 2026-08-01, before this codebase existed) | Current Approach (this research, verified against the actual pinned Kotlin 2.4.0 compiler) | When Changed | Impact |
|---|---|---|---|
| Kettle must implement its own two-pass whole-module sealed-subclass discovery inside the compiler-plugin extraction layer | Read `IrClass.sealedSubclasses`, already populated whole-module by Kotlin's own `FirSealedClassInheritorsProcessor` before `IrGenerationExtension.generate` fires | N/A — this was never true for Kotlin 2.4.0's K2 frontend; PITFALLS.md's framing predates verification against this codebase's actual pinned compiler | Eliminates the single largest architectural risk item this phase was scoped to carry; SEALED-02 becomes primarily a "read existing IR data correctly" task, not a "design and build an analysis pass" task |

**Deprecated/outdated:** PITFALLS.md Pitfall 3's specific remediation ("Implement sealed-hierarchy handling as an
explicit two-pass process... Pass 1 walks the entire module's IR/FIR... Pass 2 emits TASTY only after Pass 1 is
complete") describes work that is no longer necessary to build — the underlying *concern* (don't emit an incomplete
children list) remains fully valid and is satisfied by trusting `irClass.sealedSubclasses` directly rather than by
building a second pass.

## Open Questions

1. **Exact `@Child` term-argument shape for a top-level (non-companion) `object` sealed subtype**
   - What we know: Phase 4 already measured and built the term-shaped `@Child` argument for a *companion-owned*
     enum case (`ownerReference()`/`ownerModuleTypeRef()`, a `THIS` + module-`TYPEREF` chain). This research measured
     and confirmed the *class*-shaped argument for a case-class sealed child (a plain `typeRef()` call, no owner
     chain needed). A plain top-level Kotlin `object` sealed subtype needs a term-shaped argument too, but for a
     *top-level*, not companion-owned, singleton.
   - What's unclear: Whether the top-level case reuses `ownerReference()`'s `THIS`-based chain unchanged, or needs a
     simpler `TERMREF <name> -> TERMREFpkg <package>` shape (by analogy with how much simpler the class case turned
     out to be versus what the enum precedent might suggest).
   - Recommendation: A small, targeted ground-truth measurement (compile `sealed trait Foo; case object Bar extends
     Foo` with real scalac 3.3.8, dump with `TastyPrinter`, same method used in this research) before the mapper/
     pickler code for `object`-shaped sealed children is written. Low urgency relative to SEALED-01/02/03's stated
     wording (which centers on the class-shaped case Arrow itself uses), but should not be silently assumed.

2. **Whether `Scala3TreePickler`'s current flag-write order needs changing for the new `TRAIT`+`SEALED` combination**
   - What we know: real scalac's own output orders `SEALED` before `TRAIT` for a plain sealed trait (Pitfall 2); this
     pickler's current code would write `TRAIT` before `SEALED` for that same combination.
   - What's unclear: Whether TASTY's unpickler is order-sensitive for trailing modifier/flag tags on a `TYPEDEF` (if
     not, no code change is needed at all — only a documented, real-scalac-verified deviation, matching this
     project's existing enum-`@Child`-shape precedent).
   - Recommendation: A real-scalac round-trip ground-truth test targeting specifically the `isTrait=true,
     isSealed=true, isEnum=false, isCase=false` combination, run before deciding whether to touch `pickleClass()`'s
     flag-writing code at all.

3. **`sealed abstract class` (Kotlin `sealed class`, not `sealed interface`) root shape**
   - What we know: by direct analogy with the already-proven enum root shape (`isEnum=true, isSealed=true,
     isAbstract=true, isTrait=false, classParent=Object`, proven end-to-end in 04-06/04-08), a Kotlin `sealed class`
     root should map to `isSealed=true, isAbstract=true, isTrait=false`, with `classParent` resolved the same way
     `mapClassDef` already resolves any non-interface class's `classParent` (superclass or `Object`).
   - What's unclear: Whether the `SEALED`/`ABSTRACT` flag pair (no `ENUM`, no `TRAIT`) behaves identically to the
     enum root's already-measured `ENUM, SEALED, ABSTRACT` order, or needs its own confirming measurement (per Open
     Question 2's general caution about flag order not being a fixed universal sequence).
   - Recommendation: One additional ground-truth compile (`sealed abstract class Shape; case class Circle(...)
     extends Shape`) alongside the `sealed trait` fixture already measured in this research, during Wave 0.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter:junit-jupiter`), consistent across all six modules |
| Config file | none — see Wave 0 (no sealed-hierarchy-specific test infra exists yet; existing per-module `build.gradle.kts` test blocks apply unchanged) |
| Quick run command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test` |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test` (the same "whole downstream gate" STATE.md already references for Phase 4) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|--------------|
| SEALED-01 | A hand-built `Scala3ClassDef(isSealed=true, isTrait=true, annotations=[...])` pickles to the measured `SEALED TRAIT` + class-shaped `@Child` byte shape and a real scalac accepts it as a valid sealed trait + case-class hierarchy | ground-truth + real-scalac acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*SealedGroundTruthTest*" --tests "*SealedShapeAcceptanceTest*"` | ❌ Wave 0 |
| SEALED-01 | A real Kotlin `sealed interface`/`sealed class` compiled through the real kotlinc+Kettle plugin produces TASTY a real scalac resolves as `sealed trait`/`sealed abstract class` (never emits a Scala 3 `enum`) | real-pipeline acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*SealedHierarchyAcceptanceTest*"` | ❌ Wave 0 |
| SEALED-02 | A sealed hierarchy whose direct subclasses are declared across two (or more) separate Kotlin files in the same module compiles through `IrModuleExtractor`/`KettleCompilation.compile(multiple sources)` with `KClassDecl.sealedSubclasses` complete | unit (extractor) + real-pipeline acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --tests "*MultiFileSealedHierarchyAcceptanceTest*"` | ❌ Wave 0 |
| SEALED-03 | A `match` over a nested (2+ level) sealed hierarchy is exhaustiveness-checked correctly at every level — a real scalac `-Werror` compile of an exhaustive match at each level succeeds, and a deliberately non-exhaustive match at an INTERMEDIATE (not just root) level is genuinely diagnosed | real-scalac typecheck-only (rung 1 of the three-rungs pattern) | `./gradlew :kettle-tasty-emitter:test --tests "*NestedSealedExhaustivenessAcceptanceTest*"` | ❌ Wave 0 |

### Sampling Rate

- **Per task commit:** `./gradlew :kettle-model:test :kettle-mapper:test` (fast, no real-compiler round trip)
- **Per wave merge:** the quick-run command above (adds `:kettle-tasty-emitter:test`, includes real-scalac acceptance tests)
- **Phase gate:** full suite green before `/gsd:verify-work`, matching every prior phase's established gate

### Wave 0 Gaps

- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedGroundTruthTest.kt` — measures the exact flag order for the `isTrait=true, isSealed=true` combination (Pitfall 2) and confirms/refutes whether it needs fixing, plus the `sealed abstract class` root shape (Open Question 3), against real scalac 3.3.8/3.8.4, following the exact `CaseClassGroundTruthTest`/`EnumGroundTruthTest` pattern and reusing `AstDecoder`/`TastyDump` (`dev.kettle.emitter.support`, already exist)
- [ ] A hand-built `Scala3ClassDef` sealed-hierarchy fixture proving the new `Scala3Annotation.typeArgument` pickler path end-to-end (`Scala3TreePickler` unit test + a real-scalac `SealedShapeAcceptanceTest`, mirroring `CaseClassShapeAcceptanceTest`/`EnumShapeAcceptanceTest`)
- [ ] A real-Kotlin-through-real-pipeline multi-file acceptance test (SEALED-02) using the already-existing `KettleCompilation.compile(vararg sources)` multi-source support — no new test-support code needed, only a new test file
- [ ] A real-Kotlin-through-real-pipeline nested/multi-level acceptance test (SEALED-03), including a deliberately non-exhaustive `match` at an intermediate sealed level (not just the root) to prove the diagnostic fires at every level, per PITFALLS.md Pitfall 4's "sealed is not transitive... verify recursively, not just for two-level hierarchies" warning
- [ ] Framework install: none — all test infrastructure (JUnit 5, kctfork, `ScalaOracle`, `AstDecoder`/`TastyDump`, `KettleCompilation`) already exists and needs no new dependencies

## Sources

### Primary (HIGH confidence)

- `kotlin-compiler-2.4.0.jar` / `kotlin-compiler-2.4.0-sources.jar` (already pinned in this project's own Gradle
  cache) — `org/jetbrains/kotlin/ir/declarations/IrClass.kt` (`sealedSubclasses` field, verified via `javap`),
  `org/jetbrains/kotlin/fir/backend/Fir2IrVisitor.kt` (line 213: `irClass.sealedSubclasses =
  regularClass.getIrSymbolsForSealedSubclasses()`), `org/jetbrains/kotlin/fir/resolve/transformers/
  FirSealedClassInheritorsProcessor.kt` (full source read — the two-pass collector/transformer), `org/jetbrains/
  kotlin/backend/jvm/codegen/ClassCodegen.kt` (`generatePermittedSubclasses()`, confirms the field is backend-trusted)
- Real scalac 3.3.8 (`org.scala-lang:scala3-compiler_3:3.3.8`, already pinned in this project's Gradle cache) compile
  of a hand-written `sealed trait Shape { case class Circle; case class Square }` and a two-level `sealed trait
  Nested { sealed trait NestedChild extends Nested { case class NestedLeaf } ; case class OtherNestedChild }` fixture,
  dumped with `dotty.tools.dotc.core.tasty.TastyPrinter` (invoked directly via `java -cp ...
  dotty.tools.dotc.core.tasty.TastyPrinter <path>.tasty`) — produced every byte-level shape quoted in Code Examples
- `javap -v` against the real scalac-compiled `Shape.class` — confirms no JVM `PermittedSubclasses` attribute at the
  default (no `-release`) target, supporting Pattern 4's "TASTY-only" finding
- This project's own existing source: `dev.kettle.model.scala3.Scala3Tree.kt`, `dev.kettle.model.intermediate.
  KotlinDecls.kt`, `dev.kettle.emitter.pickle.Scala3TreePickler.kt`, `dev.kettle.emitter.classfile.
  RuntimeBackingSpec.kt`/`RuntimeBackingPass.kt`, `dev.kettle.mapper.KotlinToScala3Mapper.kt`/`EnumSynthesis.kt`,
  `dev.kettle.plugin.ir.IrModuleExtractor.kt`, `dev.kettle.plugin.support.KettleCompilation.kt` — read directly to
  confirm every recommended integration point already exists in the shape described

### Secondary (MEDIUM confidence)

- WebFetch of `dotty.tools.dotc.core.Annotations.Child`'s `apply`/`makeChildLater`/`unapply` (fetched from
  `github.com/scala/scala3` `main` branch, not the exact 3.3.8/3.8.4 tag) — corroborates, but does not itself prove,
  the TERMREF-vs-TYPEREF distinction; the direct TASTY byte dump against the actual pinned 3.3.8 compiler (primary
  source above) is the load-bearing evidence, this is only cross-confirmation of *why* the two shapes differ
  (`sym.owner.thisType.select(sym.name, sym)` produces a `NamedType` that is a `TermRef` for a term symbol or a
  `TypeRef` for a type symbol)

### Tertiary (LOW confidence)

- None — every claim in this document that mattered for planning was verified against either the actual pinned
  compiler source or an actual real-compiler byte dump produced during this research session, not left as an
  unverified WebSearch claim.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new dependencies; existing pinned versions re-confirmed present
- Architecture (whole-module discovery): HIGH — verified directly against the pinned Kotlin compiler's own source,
  cross-confirmed by its JVM-backend consumer
- TASTY encoding (SEALED flag, `@Child` shapes, nesting): HIGH — verified with a real scalac compile-and-dump of both
  a flat and a nested fixture using this project's own pinned toolchain, not inferred from documentation
- Pitfalls (flag order, object-subtype shape): MEDIUM — the *existence* of the flag-order discrepancy and the
  object-subtype gap are HIGH confidence (directly observed / directly reasoned from measured evidence), but their
  *resolution* (does flag order matter; exact object-subtype shape) is explicitly left as an Open Question requiring
  a small additional ground-truth measurement during planning/Wave 0, not resolved by this research pass

**Research date:** 2026-08-25
**Valid until:** Pinned to this project's exact installed Kotlin 2.4.0 / Scala 3.3.8+3.8.4 toolchain versions — revalidate
if either toolchain version is bumped project-wide (30 days or next toolchain bump, whichever first, consistent with
project-level STACK.md guidance for a fast-moving compiler-internals domain).

---
*Research for: Kettle Phase 5 (Sealed Hierarchies)*
*Researched: 2026-08-25*
