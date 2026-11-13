# Phase 119: Front-End Extractor & Pickler Decomposition - Research

**Researched:** 2026-11-05
**Domain:** Internal Kotlin refactor — unifying one near-parallel pair of inline blocks in Kettle's TASTY
pickler (`kettle-tasty-emitter`) and decomposing two structurally-mirroring `extractClass` functions across
two independent front-end modules (`kettle-compiler-plugin`, `kettle-metadata-frontend`), zero behavior
change
**Confidence:** HIGH (every structural, line-range, and test-coverage finding below is verified by a direct
full-file read of all 3 target files at current HEAD `69f250dc`, plus a repo-wide grep for every claimed test
gap — no training-data recall was trusted for any of it; this is a pure-refactor phase in a closed codebase,
no external library research applies)

## Summary

This phase touches **3 genuinely unrelated files in 2 unrelated modules**, each independently confirmed
against the live source: `Scala3TreePickler.kt` (`kettle-tasty-emitter`, pickler), `IrModuleExtractor.kt`
(`kettle-compiler-plugin`, IR front end), and `MetadataClassExtractor.kt` (`kettle-metadata-frontend`,
metadata front end). None of the three references or depends on either of the other two — `moduleClass`
pickles an already-mapped `Scala3ObjectDef`, while the two `extractClass` functions each produce the
language-neutral `KClassDecl` intermediate model that feeds `kettle-mapper`, several pipeline stages upstream
of the pickler. **The ROADMAP's three structural claims are all correct, with one real divergence worth
flagging in the plan**: the two `extractClass` functions genuinely mirror each other's 3-helper shape, but
the metadata front end's "JVM-internal-name computation" helper is a one-line direct field read (not a
computation at all — the file's own KDoc says so explicitly), and its "secondary-constructor extraction"
helper needs an explicit `context(_: KSourceLocation)` header the IR side's twin does not need. Unlike Phase
117's `ModuleMapping.kt`, **none of these 3 extractions hits a local-class/local-function visibility wall**:
`moduleClass` and both `extractClass` functions are ordinary private member functions of their own classes,
so every new helper can be an ordinary `private fun` (IR/pickler side) or a context-parameterized `private
fun` (metadata side, one helper only) — the straightforward Phase 115/116 shape, not Phase 117's local-fun
workaround.

**The pickler's two nested-object blocks are confirmed to be the SAME computation reaching the same value via
two different paths, not a coincidental shape match** — `Scala3ClassDef.owner`'s own KDoc
(`kettle-model/.../Scala3Tree.kt:743`) states explicitly that a paired nested class's `owner` field IS
`Scala3TypeRef(obj.packageName, obj.simpleName)`, the exact expression the standalone branch computes fresh
as `standaloneOwner`. Unifying them into one `nestedObjectMembers` helper taking `(objectDef: Scala3ObjectDef,
owner: Scala3TypeRef, obj: Scala3ObjectDef) -> List<Picked>` (or equivalent) is a safe, zero-behavior-change
merge, not a behavior risk. **One real test-coverage gap exists on this branch**: no unit-level pickler test
(`Scala3TreePicklerTest.kt`, `NestedClassShapeAcceptanceTest.kt`, `RuntimeBackingSpecTest.kt`) constructs a
`nestedObjects` entry with no matching `nestedClasses` sibling (the standalone branch) — every existing
pickler-level test only exercises the paired branch. The standalone branch's only real exercise anywhere in
the repo is `DataObjectFixtureTest`'s nested-sealed `data object` case, a full real-`scalac` consumer-proof
test that is **already a known, pre-existing RED baseline failure** (disclosed in
`kettle-gradle-build-hygiene` SKILL.md's standing baseline, dated 2026-10-17, unrelated to this phase). A
GREEN-first regression pin at the pickler unit level is warranted before unifying the two blocks, per this
project's own Phase 115/116/117 precedent.

**The metadata front end's `extractClass` has a second, more serious test-coverage gap**: a repo-wide grep
found **zero** tests anywhere — not in `kettle-metadata-frontend`'s own unit suite, not in
`kettle-testkit`'s real-published-jar consumer-proof suites — exercising its secondary-constructor extraction
branch (lines 235-240). No Kotlin fixture source anywhere under `kettle-metadata-frontend/` or
`kettle-testkit/` declares a secondary constructor (`^\s*constructor(` matched zero files). By contrast, the
IR front end's twin branch is well covered (`ConstructorDefaultGroundTruthTest.kt`,
`ExpectActualDefaultExtractionTest.kt`), and the metadata front end's own **outer-param-folding** branch (the
other half of the same claimed helper) IS covered end-to-end, but only via one real consumer-proof test —
`InnerClassConsumerProofTest.kt`, whose own KDoc calls itself "the FIRST genuine code-exercise of the metadata
front-end's `$outer`-parameter synthesis... UNTESTED until now." A GREEN-first regression pin for the
secondary-constructor branch is the one genuinely new hazard this phase must close before extracting.

The ASM-migration directory this milestone's REQUIREMENTS.md names as out of scope
(`kettle-tasty-emitter/.../emitter/{classfile,asm}/`) is confirmed **landed and committed** as of today
(commit `f06e4903`, 2026-11-05, on `master`, ancestor of current HEAD) — `git status --short` is clean
repo-wide, and `git worktree list` shows only the main worktree. The concurrent peer session's migration is
no longer "someone else's uncommitted work"; the exclusion is now a pure scope-boundary policy decision (per
REQUIREMENTS.md's own `ASM-MIGRATION-FOLLOWUP` v2 note, deliberately deferring that directory's own cleanup
pass), not a live collision risk. `moduleClass` lives in `kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt`,
structurally unrelated to and never imported by either `classfile/` or `asm/` — SC5's guard is a cheap,
real, keep-it-this-way check, not a hazard this phase is likely to trip.

**Primary recommendation:** Treat this as 3 independent, low-interaction tracks that can run in parallel
waves (disjoint files, disjoint modules, no shared helper or state): (1) the pickler unification, gated by
one new GREEN-first standalone-branch pin; (2) the IR front end's 3-helper split, no new test needed (every
branch already covered); (3) the metadata front end's 3-helper split, gated by one new GREEN-first
secondary-constructor pin. Each of the 3 tracks closes with its own before/after gate scoped to its own
module's dependency graph (listed below), and the phase's closing plan runs the union of all 3 scopes once.

## User Constraints

<user_constraints>
## User Constraints (from CONTEXT.md)

No `CONTEXT.md` exists for Phase 119 (the phase directory contained no files at all before this research ran;
the phase has not gone through `/gsd:discuss-phase`). No locked decisions or discretion areas to copy
verbatim. The phase's scope is fixed entirely by `REQUIREMENTS.md`'s `REFACTOR-04`/`REFACTOR-05`/`REFACTOR-06`
entries and `ROADMAP.md`'s Phase 119 description/success criteria (both reproduced below) — treat those as
the binding constraint set, exactly as Phase 117's own RESEARCH.md did when no CONTEXT.md existed yet.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| REFACTOR-04 | `Scala3ObjectDef.moduleClass`'s two near-parallel paired-vs-standalone nested-object blocks are unified into one private helper, with zero behavior change. | "The Pickler: `moduleClass`'s Two Nested-Object Blocks" section gives the exact current line ranges, the `Scala3ClassDef.owner`-identity proof that unification is sound, and the one confirmed test-coverage gap (standalone branch, no unit-level pickler test). |
| REFACTOR-05 | `extractClass` in the IR front end (`kettle-compiler-plugin/.../IrModuleExtractor.kt`, ~189 lines) is split into named helper functions (ctor-param + outer-param-folding extraction, secondary-constructor extraction, JVM-internal-name computation), with zero behavior change. | "The IR Front End: `extractClass`'s 3 Helpers" section gives the exact current line ranges (184-372, 189 lines, confirming the ROADMAP's estimate exactly) and confirms all 3 claimed boundaries are real, self-contained, dependency-clean blocks with no context-parameter complications. |
| REFACTOR-06 | `extractClass` in the metadata front end (`kettle-metadata-frontend/.../MetadataClassExtractor.kt`, ~328 lines) is split into named helper functions mirroring REFACTOR-05's decomposition shape, with zero behavior change. | "The Metadata Front End: `extractClass`'s 3 Helpers" section gives the exact current line ranges (100-428, 329 lines, confirming the ROADMAP's estimate almost exactly) and flags the one real shape divergence (trivial JVM-name read; secondary-ctor helper needs a `context(_: KSourceLocation)` header) plus the one confirmed test-coverage gap (secondary constructors, zero coverage anywhere). |
</phase_requirements>

**ROADMAP.md Phase 119 (verbatim):**
> **Goal**: `Scala3ObjectDef.moduleClass`'s two near-parallel paired-vs-standalone nested-object blocks are
> unified into one private helper, and `extractClass` in both the IR front end and the metadata front end are
> each split into named, mirroring helper functions — with zero behavior change.
> **Depends on**: Nothing (independent of the `kettle-mapper` cluster in Phases 114-118, and independent of
> itself — REFACTOR-04/05/06 touch three unrelated files)
> **Success Criteria**:
>  1. `Scala3ObjectDef.moduleClass`'s paired-vs-standalone nested-object handling (`Scala3TreePickler.kt`) is
>     unified into one private helper (e.g. `nestedObjectMembers`), called once instead of two separately
>     inline blocks.
>  2. `extractClass` in `IrModuleExtractor.kt` is decomposed into its 3 named helpers: ctor-param +
>     outer-param-folding extraction, secondary-constructor extraction, JVM-internal-name computation.
>  3. `extractClass` in `MetadataClassExtractor.kt` is decomposed mirroring the same shape.
>  4. A real before/after test re-run for `kettle-tasty-emitter`, `kettle-compiler-plugin`,
>     `kettle-metadata-frontend`, and every downstream-dependent module produces byte-identical pass/fail/
>     skip counts to the pre-change baseline.
>  5. `git diff` shows zero touches under `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
>     {classfile,asm}/`.

## Confirmed Independence of the 3 Tracks

- `Scala3TreePickler.kt` (`kettle-tasty-emitter/.../pickle/`) never imports or references `IrModuleExtractor`
  or `MetadataClassExtractor`; its input is the already-mapped `Scala3ObjectDef`/`Scala3ClassDef` model from
  `kettle-model`, several stages downstream of either front end.
- `IrModuleExtractor.kt` (`kettle-compiler-plugin`) and `MetadataClassExtractor.kt`
  (`kettle-metadata-frontend`) are peers, not callers of each other — both produce `KClassDecl` independently
  from their own source (Kotlin IR vs. `@Metadata`+ASM), and `kettle-metadata-frontend` has **no project
  dependency on `kettle-compiler-plugin`, `kettle-mapper`, or `kettle-tasty-emitter`** (confirmed by reading
  `kettle-metadata-frontend/build.gradle.kts`: only `kettle-model`/`kettle-util`). The shared
  `OUTER_BASE_NAME`/`freshName` helper both extractors call was already unified into `kettle-util` in Phase
  114 (DEDUP-01) — this phase does not touch that shared helper, only each extractor's own local use of it.
- All 3 target functions (`moduleClass`, both `extractClass`s) are **ordinary private member functions**
  of their own classes (`Scala3TreePickler`, `IrModuleExtractor`, `MetadataClassExtractor`) — none is a local
  function nested inside a wider enclosing function the way Phase 117's `resolveNameCollision` was. New
  helpers can be ordinary `private fun`s (optionally with a `context(...)` header where the body needs one —
  see the metadata-front-end section below), with no local-class-visibility wall to work around.
- **Conclusion: the 3 tracks can be planned and executed as independent, parallelizable waves** with
  disjoint `files_modified` sets and disjoint module gates, exactly as the ROADMAP's "Depends on: Nothing...
  independent of itself" line claims.

## The Pickler: `moduleClass`'s Two Nested-Object Blocks

**File:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — **1714
lines total**, confirmed by `wc -l` at current HEAD `69f250dc`. `moduleClass` spans **lines 798-879** (82
lines), a plain `private fun moduleClass(obj: Scala3ObjectDef, owner: Scala3TypeRef?): Picked` with no
`context(...)` header on the class or the function.

### The two blocks, exact line ranges

| Lines | Block | Computation |
|---|---|---|
| 815-824 | **Paired** (a nested case class's own companion) | `obj.nestedClasses.flatMap { cls -> listOf(pickleClass(cls)) + (obj.nestedObjects.firstOrNull { it.simpleName == cls.simpleName }?.let { [plain(moduleValue(it, owner = cls.owner)), moduleClass(it, owner = cls.owner)] }.orEmpty()) }` |
| 835-840 | **Standalone** (a sealed-hierarchy child `object`/`data object` with no case-class sibling) | `pairedNestedObjectNames = obj.nestedClasses.map { it.simpleName }.toSet()`; `standaloneNestedObjects = obj.nestedObjects.filterNot { it.simpleName in pairedNestedObjectNames }`; `standaloneOwner = Scala3TypeRef(obj.packageName, obj.simpleName)`; `standaloneNestedObjects.flatMap { [plain(moduleValue(it, owner = standaloneOwner)), moduleClass(it, owner = standaloneOwner)] }` |

Both blocks ultimately call the identical pair `[plain(moduleValue(it, owner = X)), moduleClass(it, owner =
X)]` on every entry in `obj.nestedObjects` not yet consumed by the other — the paired block consumes entries
whose `simpleName` matches a `nestedClasses` sibling, the standalone block consumes the rest. **Both compute
the same owner value for their own slice**: the paired block reads it off `cls.owner` (the nested class's own
field); the standalone block recomputes it fresh as `Scala3TypeRef(obj.packageName, obj.simpleName)`.

### Proof the two owner values are identical, not merely similar

`Scala3ObjectDef.nestedClasses`'s own KDoc (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/
Scala3Tree.kt:742-743`) states the invariant directly: *"A nested class's own `packageName` is its ENCLOSING
PACKAGE and its `simpleName` is the bare inner name (`Left`, never `Either.Left`); its
`[Scala3ClassDef.owner]` names this object."* "This object" is `obj` itself — i.e. every `cls` in
`obj.nestedClasses` is constructed (by the mapper, in `NestedClassRouting.kt`/`CompanionSynthesis.kt`) with
`cls.owner == Scala3TypeRef(obj.packageName, obj.simpleName)`, the exact literal expression the standalone
branch recomputes. **Unifying the two blocks into one helper that always computes the owner the standalone
branch's way (`Scala3TypeRef(obj.packageName, obj.simpleName)`), used for both the paired and standalone
slices, is therefore provably zero-behavior-change**, not an assumption resting on the two branches merely
looking alike.

### Recommended shape

```kotlin
private fun nestedObjectMembers(obj: Scala3ObjectDef): List<Picked> {
    val owner = Scala3TypeRef(obj.packageName, obj.simpleName)
    val pairedNestedObjectNames = obj.nestedClasses.map { it.simpleName }.toSet()
    return obj.nestedObjects.map { nestedObj ->
        [plain(moduleValue(nestedObj, owner = owner)), moduleClass(nestedObj, owner = owner)]
    }.flatten()
    // nestedClasses' own pickleClass(cls) entries stay in moduleClass's own `nested` list, interleaved in
    // original per-nestedClasses-entry order with each one's paired companion pair — see Pitfall 1 below
    // for why a naive single-pass merge of "nested" and "standaloneNested" would NOT preserve that order.
}
```

**One ordering hazard, not a behavior-change risk if handled, but worth flagging explicitly in the plan**:
the ORIGINAL code appends the paired triples (interleaved with each nested class's own `pickleClass(cls)`
TYPEDEF) first, then ALL standalone pairs afterward (`addAll(nested); addAll(standaloneNested)` at lines
868-869). A unified helper must preserve this exact two-phase append order in the `members` buildList — the
paired nested-class TYPEDEFs and their companion pairs must still precede every standalone pair, in the same
relative order. The cleanest zero-risk shape keeps `nested` (the paired flatMap, still including
`pickleClass(cls)`) and a new, unified `standaloneNested`-equivalent as two separate values computed by the
new helper(s), appended in the same order — i.e., the "one private helper" could reasonably be interpreted as
one helper computing the shared **owner-and-pairing-set** logic (`pairedNestedObjectNames`, `owner`) that
both the kept paired-block and a simplified standalone-block then consume, rather than a single helper
producing the full merged list in one call. State the chosen exact shape in the plan — SC1's "called once
instead of two separately inline blocks" is satisfied either way as long as the per-entry owner computation
and the `[moduleValue, moduleClass]` pair construction exist in exactly one place.

### Existing test coverage — confirmed gap on the standalone branch

- **Paired branch**: directly, repeatedly unit-tested at the pickler level — `Scala3TreePicklerTest.kt`'s
  `nestedEitherUnit()` fixture (lines 1229-1248) and `NestedClassShapeAcceptanceTest.kt`'s `ROOT_OBJECT`
  fixture (both construct `nestedObjects` entries whose `simpleName` matches a `nestedClasses` sibling).
  `RuntimeBackingSpecTest.kt` has a third, independent paired fixture (`nestedLeftCompanion`, line 631).
- **Standalone branch**: a repo-wide grep (`nestedObjects\s*=` across every `kettle-tasty-emitter` test file)
  found **zero** constructions of a standalone (unmatched) `nestedObjects` entry anywhere in
  `kettle-tasty-emitter`'s own test suite. The branch's only real exercise anywhere in the repo is
  `kettle-testkit`'s `DataObjectFixtureTest`'s nested-sealed `data object` case (a `sealed class` with a
  `data object` child declared directly in its body — exactly the shape that produces an unmatched standalone
  `nestedObjects` entry) — a full real-`DerivedJarAssembler` + real-`scalac -Werror` + real-JVM consumer-proof
  test, not a pickler unit test. **This exact test ("a data object case of a sealed interface participates in
  an exhaustive match") is named in `kettle-gradle-build-hygiene` SKILL.md's own standing baseline-failure
  list** (dated 2026-10-17, phases 83-87) as a pre-existing, already-RED failure, unrelated to this phase —
  re-confirm it reproduces on this phase's own `PHASE_BASE` before trusting that citation, per that skill's
  own "Attributing gate failures to a phase" protocol, rather than assuming it is still red today.
- **Recommendation**: add one GREEN-first pickler-unit-level regression pin (in `Scala3TreePicklerTest.kt` or
  a new small test) constructing a standalone `nestedObjects` entry (no matching `nestedClasses` sibling) and
  asserting the current pre-extraction TASTY shape (a `VALDEF`+`TYPEDEF` pair owner-qualified to `obj` itself)
  before unifying the two blocks — this project's own "GREEN-first regression-pin-before-extract" discipline
  (Phase 115/117) for a genuinely unpinned-at-the-unit-level branch, independent of whatever state
  `DataObjectFixtureTest` happens to be in.

## The IR Front End: `extractClass`'s 3 Helpers

**File:** `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — **719 lines
total**. `extractClass` spans **lines 184-372** (189 lines — matching the ROADMAP's "~189 lines" exactly), a
plain `private fun extractClass(pkg: String, irClass: IrClass, file: IrFile, ownerInternalName: Name? =
null): KClassDecl? = nullable { ... }`, with no `context(...)` header on the class or the function (the body
is wrapped in the `nullable { }` scope function from `kettle-util`, used only for its early-exit-on-`assume`
behavior at line 205 — none of the 3 target helper blocks below call `assume`/`abort`, so none needs the
`nullable` scope's context).

### The 3 helper blocks, exact line ranges, all self-contained

| Lines | Audit's name | Inputs | Output | Context needed |
|---|---|---|---|---|
| 221-249 | **ctor-param + outer-param-folding extraction** | `irClass` | `ctorParams: List<KValueParam>` (`declaredCtorParams` + optional folded `outerParam`) | None — plain `ifOrNull`/`listOfNotNull`, no `assume`/`abort`/`contextOf` calls |
| 250-265 | **secondary-constructor extraction** | `irClass`, `file` | `secondaryConstructors: List<KSecondaryConstructor>` | None — `ctor.locationIn(file)` is a plain call taking `file` as an explicit argument |
| 292-302 | **JVM-internal-name computation** | `ownerInternalName`, `pkg`, `irClass` | `classInternalName: Name` | None — pure string building |

None of the 3 blocks reads or mutates any local declared in a different block (`kind`, computed at line 212,
is read by `superClass`'s computation, lines 220, but not by any of these 3), so each is a trivially
self-contained extraction. `isOuterGeneric` (lines 269-273) sits between the secondary-constructor block and
the `entries`/`sealedChildren` computations, and is **not** one of the 3 named helpers per the ROADMAP's own
wording — leave it inline in the orchestrator (it is a short, 5-line, cross-cutting computation reading
`irClass.isInner` and `irClass.parent`, not cleanly owned by any one of the 3 named helpers; widening scope to
a 4th helper is not requested and would need its own, separately-justified name).

### Existing test coverage — fully covered, no new pins needed

- **ctor-param + outer-param-folding**: `IrModuleExtractorTest.kt` (54 `@Test` methods) directly covers plain
  ctor-param extraction (`a non-data class still has its primary-constructor params extracted...`, line 405)
  and data-class ordering (line 355); `InnerClassAcceptanceTest.kt`, `InnerClassExtractionTest.kt`, and
  `InnerClassIrProbeTest.kt` cover the outer-param-folding branch (single-level non-generic outer) and the
  generic-outer refusal (`isOuterGeneric`) branch end to end.
- **secondary-constructor extraction**: `ConstructorDefaultGroundTruthTest.kt` and
  `ExpectActualDefaultExtractionTest.kt` both exercise `secondaryConstructors` directly.
- **JVM-internal-name computation**: `IrModuleExtractorTest.kt`'s `FIDELITY-09 -- a companion's own function
  records the real dollar-joined internal name, not the outer's` (line 220) directly exercises the
  `ownerInternalName != null` nested-one-level branch; the top-level and `pkg.isEmpty()` branches are
  exercised by the suite's many plain top-level-class tests.
- **Conclusion: no GREEN-first regression pin is needed for this file** — every branch of every claimed
  helper already has direct, passing unit coverage.

## The Metadata Front End: `extractClass`'s 3 Helpers

**File:** `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` — **532
lines total**. `extractClass` spans **lines 100-428** (329 lines — the ROADMAP's "~328 lines" is accurate to
within 1 line), a class member `fun extractClass(classFile: KotlinClassFile, kmClass: KmClass,
ownerInternalName: String? = null, outerScope: TypeParameterScope = TypeParameterScope.EMPTY): KClassDecl? =
context(locationOf(classFile.node)) { ... }`. The entire body (and a second, inner `context(outerScope.push(
kmClass.typeParameters)) { ... }` wrapper starting at line 116) wraps through line 427 — **all 3 target
helper blocks sit inside both context blocks**, which matters for exactly one of them (see below). The
class's own KDoc (line 68-72) states explicitly that this function is written to mirror
`IrModuleExtractor.extractClass` "structurally, with the metadata source substituted per field" — confirming
the ROADMAP's mirroring premise is a deliberate, pre-existing design intent, not a coincidence this phase
would be inventing.

### The 3 helper blocks, exact line ranges, and the two real divergences from the IR shape

| Lines | Audit's name | Inputs | Output | Context needed |
|---|---|---|---|---|
| 220-234 | **ctor-param + outer-param-folding extraction** (includes `isOuterGeneric`, see note) | `kmClass`, `ownerInternalName`, `index` (class member) | `ctorParams: List<KValueParam>`, `isOuterGeneric: Boolean` | None |
| 235-240 | **secondary-constructor extraction** | `kmClass` | `secondaryConstructors: List<KSecondaryConstructor>` | **`context(_: KSourceLocation)`** — calls `contextOf<KSourceLocation>()` at line 238, which requires either staying inside the ambient `context(locationOf(classFile.node))` block or declaring its own explicit `context(_: KSourceLocation)` parameter if extracted as a standalone member function |
| 245 | **JVM-internal-name computation** | `classFile` | `classInternalName: String` | None — a **one-line direct field read** (`classFile.internalName`), not a computation |

**Divergence 1 — the "JVM-internal-name computation" helper is nearly a no-op here.** The code's own KDoc
(lines 242-244) states this explicitly: *"This class's own JVM internal name — always read directly off
`classFile` (its own self-reported ASM name), never re-derived from `ownerInternalName`/`pkg`/`simpleName` by
hand (unlike `IrModuleExtractor`, which must build it because IR has no ASM node at all yet)."* Extracting
this single line into its own named `private fun jvmInternalNameOf(classFile: KotlinClassFile): String =
classFile.internalName` is legal and harmless, but it is not meaningfully "decomposing a computation" the way
the IR side's multi-branch `when` is. State this divergence explicitly in the plan rather than silently
treating both sides as equally substantial — this is a real, measured structural difference the ROADMAP's
"mirroring" language does not anticipate, not a planning oversight to paper over.

**Divergence 2 — `isOuterGeneric`'s placement order differs from the IR side, but its inputs don't overlap
either neighbor.** On the IR side, `isOuterGeneric` is computed AFTER secondary-constructor extraction
(between lines 265 and 292); on the metadata side, it is computed BEFORE secondary-constructor extraction
(lines 233-234, between `ctorParams` and `secondaryConstructors`). Since `isOuterGeneric` depends only on
`isInner`/`ownerInternalName`/`index` (metadata side) or `irClass.isInner`/`irClass.parent` (IR side) — never
on `ctorParams` or `secondaryConstructors` — it is safe to group it with either neighboring helper on either
side without changing behavior. Recommend grouping it with the ctor-param/outer-param helper on BOTH sides
(it is semantically about the inner/outer relationship, same family as outer-param-folding), which is already
its natural position on the metadata side and requires only a one-block relocation on the IR side (purely
reordering code within the orchestrator, still zero behavior change since nothing between the two original
positions depends on order).

### Recommended signature for the one context-bearing helper

```kotlin
context(_: KSourceLocation)
private fun extractSecondaryConstructors(kmClass: KmClass): List<KSecondaryConstructor> =
    kmClass.constructors.filter { it.isSecondary }.map { ctor ->
        KSecondaryConstructor(params = ctor.valueParameters.map { it.toKotlin() }, location = contextOf<KSourceLocation>())
    }
```
Called from within `extractClass`'s own `context(locationOf(classFile.node)) { ... }` block, the ambient
`KSourceLocation` context resolves implicitly at the call site — no explicit argument needed, the same
`context(...)`-threading idiom Phase 115/116 established for their own new top-level helpers (simpler than
Phase 117's local-fun workaround, since there is no local-class-visibility wall here).

### Existing test coverage — one confirmed, genuine gap

- **ctor-param extraction (plain)**: broadly covered across `MetadataClassExtractionTest.kt`,
  `DataEnumSealedExtractionTest.kt`, and others.
- **outer-param-folding + `isOuterGeneric`**: **zero** unit-level coverage anywhere in
  `kettle-metadata-frontend`'s own test tree (repo-wide grep for `isInner`/`InnerClass`/`OUTER_BASE_NAME`/
  `isOuterGeneric` in `kettle-metadata-frontend/src/test` returned no matches at all). The ONLY real exercise
  anywhere in the repo is `kettle-testkit`'s `InnerClassConsumerProofTest.kt`, whose own KDoc states: *"The
  FIRST genuine code-exercise of the metadata front-end's `$outer`-parameter synthesis
  (`dev.kettle.util.OUTER_BASE_NAME` / `isOuterGeneric` — 'fully general but UNTESTED' per its own KDoc until
  now)."* This is a real, passing, full consumer-proof (`DerivedJarAssembler` → real `scalac -Werror` → real
  JVM execution) test, already green — **not** a coverage gap requiring a new pin, just the single and only
  guard for this branch, worth naming so the extraction plan does not accidentally break it unnoticed.
- **secondary-constructor extraction**: a repo-wide grep for `secondaryConstructors`/`isSecondary` in
  `kettle-metadata-frontend/src/test` and `kettle-testkit/src/test` returned **zero** matches, and a grep for
  literal secondary-constructor Kotlin syntax (`^\s*constructor(`) across every `.kt` file under
  `kettle-metadata-frontend/` and `kettle-testkit/` also returned **zero** matches. **No fixture anywhere in
  the repo exercises the metadata front end's secondary-constructor branch at all.** This is a genuine,
  previously-unpinned hazard — the one GREEN-first regression pin this phase's metadata-front-end track needs
  before extracting `extractSecondaryConstructors`.
- **JVM-internal-name read**: exercised implicitly by every single test that calls `extractClass` at all
  (it is a direct field read used throughout the function), so no dedicated pin is needed for this
  near-trivial helper.
- **Recommendation**: add one GREEN-first unit test to `kettle-metadata-frontend`'s own test suite (most
  naturally `MetadataClassExtractionTest.kt`) compiling a tiny Kotlin fixture with a class declaring a
  secondary constructor, deriving it through the real `MetadataClassExtractor.extractClass`, and asserting
  the current pre-extraction `secondaryConstructors` shape (params + location) before extracting the helper.

## Common Pitfalls

### Pitfall 1: A naive single-pass merge of the pickler's two blocks can silently reorder TASTY output
**What goes wrong:** The current code appends every paired triple (`pickleClass(cls)` + its companion pair,
per `nestedClasses` entry, in `nestedClasses` order) BEFORE any standalone pair (`addAll(nested);
addAll(standaloneNested)`, lines 868-869). A unified helper that iterates `obj.nestedObjects` in ITS OWN list
order and emits each entry's pair inline — rather than preserving the two-phase paired-then-standalone
append order — would reorder TASTY members for any object mixing both shapes, a genuine observable behavior
change (TASTY member order is load-bearing for some decode paths this project has pinned, per existing
pickler golden-byte tests).
**Why it happens:** The two original blocks are keyed off different collections (`nestedClasses.flatMap`
vs. `obj.nestedObjects.filterNot {...}`), so a surface-level "just loop `nestedObjects` once" merge looks
equivalent but changes which TYPEDEF/VALDEF triples appear first when an object has both shapes.
**How to avoid:** Keep the paired-vs-standalone PARTITION explicit inside the new helper's own body (compute
`pairedNestedObjectNames` once, partition `obj.nestedObjects` by membership, append paired-owner pairs first,
then standalone-owner pairs) — only the owner COMPUTATION is unified, not the append order. Confirm no
existing fixture actually mixes both shapes on one object (if none does, this is a latent-but-real risk, not
yet observed) via a fresh grep for a test constructing both `nestedClasses` and extra unmatched
`nestedObjects` entries on one `Scala3ObjectDef`.
**Warning signs:** A golden-byte pickler test whose TYPEDEF/VALDEF ordering assertion flips from pass to fail
after unification, on an object fixture that happens to carry both a paired and a standalone nested entry.

### Pitfall 2: The metadata side's `context(_: KSourceLocation)` is easy to drop silently
**What goes wrong:** Extracting `secondaryConstructors` (lines 235-240) as a plain `private fun` with no
`context(...)` header fails to compile at the `contextOf<KSourceLocation>()` call inside it — Kotlin's
context-parameter resolution requires either lexical nesting inside the providing `context(...)` block or an
explicit `context(_: KSourceLocation)` parameter on the function itself.
**Why it happens:** The IR side's twin helper needs no such header (it takes `file: IrFile` as a plain
explicit parameter instead), so a planner working file-by-file in IR-first order may carry the "no context
header needed" assumption over to the metadata side without re-checking.
**How to avoid:** Add `context(_: KSourceLocation)` to `extractSecondaryConstructors`'s own signature; confirm
with `./gradlew :kettle-metadata-frontend:compileKotlin --rerun` immediately after this one extraction step
(per `kettle-gradle-build-hygiene`'s "compile per step" refactor-sweep discipline), before extracting anything
else in the same file.
**Warning signs:** A compile error at the `contextOf<KSourceLocation>()` call site reading something like
"no value passed for context parameter" or "unresolved reference: contextOf" immediately after the first
extraction attempt.

### Pitfall 3: The ASM-migration directory guard (SC5) now checks a landed, not an in-flight, change
**What goes wrong:** Treating SC5's "zero touches under `emitter/{classfile,asm}/`" guard as protection
against clobbering a concurrent peer session's uncommitted work (the original framing in REQUIREMENTS.md's
milestone frontmatter and Out-of-Scope table) could lead a plan to treat a real, intentional later decision
to touch that directory as forbidden by an outdated reason, when the real reason has shifted.
**Why it happens:** The migration (hand-rolled ASM wrapper → real ASM library) was genuinely uncommitted at
this milestone's 2026-11-04 kickoff; it has since landed (commit `f06e4903`, dated 2026-11-05, confirmed an
ancestor of current HEAD, with a clean `git status` and `git worktree list` showing only the main worktree).
**How to avoid:** Keep the guard (it is still correct scope-boundary policy per REQUIREMENTS.md's
`ASM-MIGRATION-FOLLOWUP` v2 note, which deliberately defers that directory's own cleanup to a future pass),
but state in the plan that it is now a scope-boundary decision, not a live-collision-avoidance measure — so a
future session reading this phase's evidence does not misinterpret a past "someone else is working there"
caveat as still true today.
**Warning signs:** None expected in this phase — `moduleClass` lives in `pickle/`, a sibling package never
importing `classfile/` or `asm/`. This pitfall is about correct documentation, not a behavior risk.

## Existing Test Coverage — Downstream Module Dependency Graphs

### `kettle-tasty-emitter` (pickler track)
| Module | Dependency kind | Why it matters |
|---|---|---|
| `kettle-compiler-plugin` | `implementation(project(":kettle-tasty-emitter"))` (via the shared `kettlePluginMainDeps` helper, `build.gradle.kts`) | Real IR-plugin pipeline invokes the pickler directly at the end of every derivation. |
| `kettle-consumer` | `implementation(project(":kettle-tasty-emitter"))` | Plain-jar consumer-side derivation tool. |
| `kettle-testkit` | `testImplementation(project(":kettle-tasty-emitter"))` | Shared test-harness and every real-library consumer-proof test. |
| `kettle-metadata-frontend` | no dependency | Correctly run anyway as a zero-impact negative control, matching Phase 115/116/117's own precedent. |

### `kettle-compiler-plugin` (IR front-end track)
| Module | Dependency kind | Why it matters |
|---|---|---|
| (none of the other 2 target files' modules depend on `kettle-compiler-plugin`) | — | This track's own change is confined to its own module; downstream impact is through its OWN consumers only (`kettle-gradle-plugin`'s composite-build publish list, not a real project dependency per Phase 115/116/117's own conclusion). |

### `kettle-metadata-frontend` (metadata front-end track)
| Module | Dependency kind | Why it matters |
|---|---|---|
| `kettle-consumer` | `implementation(project(":kettle-metadata-frontend"))` | Plain-jar consumer-side derivation entry point. |
| `kettle-compiler-plugin` | `implementation(project(":kettle-metadata-frontend"))` (test-only, per `kettlePluginTestDeps`) | `DifferentialEquivalenceTest`-style tests compare the metadata front end against the IR oracle. |
| `kettle-testkit` | `testImplementation(project(":kettle-metadata-frontend"))` | Every real-published-jar consumer-proof test. |

**Recommended combined gate scope (union of all 3 tracks' own scopes, matching SC4's own wording and
Phase 115/116/117/118's identical closing-gate module set):** `kettle-tasty-emitter`, `kettle-compiler-plugin`,
`kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, plus `kettle-mapper` as an additional zero-impact
negative control (it depends on none of the 3 target files but was included in every prior phase's own gate
set for consistency).

**Baseline test counts (Phase 118's own fresh closing-gate numbers, HEAD-adjacent to this phase's own
`PHASE_BASE`, format tests/failures/errors/skipped) — treat as a sanity cross-check only, re-measure fresh on
this phase's own `PHASE_BASE` per the two-detached-worktree protocol, not as a trusted baseline:**
`kettle-mapper` 440/0/0/0, `kettle-compiler-plugin` 666/0/0/0, `kettle-tasty-emitter` 729/0/0/0,
`kettle-consumer` 44/0/0/0, `kettle-testkit` 371/1/0/1 (one pre-existing, disclosed `MultiFileFacadeFixtureTest`
RED plus its paired `ContextReuseCanaryTest` SKIP — exclude from the regression count per
`kettle-gradle-build-hygiene`'s "Attributing gate failures to a phase" protocol; also re-confirm whether
`DataObjectFixtureTest`'s own cluster, named separately in that same skill's standing baseline, is still red
today, since it is NOT the same disclosed failure as `MultiFileFacadeFixtureTest`), `kettle-metadata-frontend`
151/0/0/0.

**Quick run commands per track:**
- Pickler: `./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*" --rerun`
- IR front end: `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --rerun`
- Metadata front end: `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtractionTest*" --rerun`

## Decomposition Precedent (house idiom — same as Phase 115/116/117, applied to 3 independent, simpler-shaped
tracks here)

- Phase 115 (`FunctionMapping.kt`, 8 helpers), 116 (`ClassDefMapping.kt`, 9 helpers + 2 shared), and 117
  (`ModuleMapping.kt`, 5 local funs) are the directly comparable in-repo precedents for GREEN-first
  regression-pin-before-extract discipline, "compile per step, test once at the end" gating, and the
  two-detached-worktree before/after closing-gate protocol. This phase's 3 tracks are each smaller than any
  of those (82, 189, and 329 lines respectively, vs. 250-510 lines across 6-9 helpers in the prior phases),
  so each track likely fits in 2-3 plans: one pin-plus-extraction plan per track (or a combined pin-plus-both-
  extractClass-tracks plan, if the planner judges the IR and metadata tracks similar enough to batch), plus
  one shared closing plan for the combined before/after gate.
- Unlike Phase 117, none of this phase's 3 tracks hits a local-class/local-function visibility wall — every
  new helper is an ordinary `private fun` (optionally `context(...)`-headed on the metadata side's one
  secondary-constructor helper), the same straightforward shape Phase 115/116 used.
- Expect exactly 2 new regression-pinning tests total across all 3 tracks (1 for the pickler's standalone
  branch, 1 for the metadata front end's secondary-constructor branch) — the IR front end needs zero new
  tests (every branch already covered).

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| Config file | each module's own `build.gradle.kts` (`tasks.test { }` block); no shared root test config beyond `allprojects { }` group/version |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*" --rerun` (pickler); `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --rerun` (IR); `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtractionTest*" --rerun` (metadata) |
| Full suite command | `./gradlew :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-metadata-frontend:test :kettle-consumer:test :kettle-testkit:test :kettle-mapper:test --rerun --continue` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| REFACTOR-04 (paired branch) | Nested case class + companion pickles the existing TYPEDEF/VALDEF/TYPEDEF triple, owner-qualified to the enclosing object | unit (hand-built-fixture) | `./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*" --rerun` | ✅ |
| REFACTOR-04 (standalone branch) | A sealed-hierarchy-child `object` with no `nestedClasses` sibling pickles the VALDEF+TYPEDEF pair, owner-qualified to the enclosing object | unit (hand-built-fixture) | `./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*" --rerun` | ❌ Wave 0 — new pin required |
| REFACTOR-05 (all 3 helpers) | Byte-identical `KClassDecl` output before/after decomposition, across ctor-param, outer-param, secondary-ctor, and JVM-name branches | unit (hand-built-fixture, existing suite) | `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --rerun` plus `*InnerClass*Test*`/`*ConstructorDefault*Test*` | ✅ (fully covered, no gap) |
| REFACTOR-06 (ctor-param + outer-param-folding) | Byte-identical `KClassDecl` output, including `isOuterGeneric`, before/after decomposition | integration (real consumer-proof) | `./gradlew :kettle-testkit:test --tests "*InnerClassConsumerProofTest*" --rerun` | ✅ |
| REFACTOR-06 (secondary-constructor extraction) | A class with a secondary constructor extracts its params and location before AND after decomposition | unit (hand-built-fixture) | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtractionTest*" --rerun` | ❌ Wave 0 — new test required |
| REFACTOR-04/05/06 (all) | Downstream real-`kotlinc`/real-`scalac` pipelines see no observable change | integration/acceptance | `./gradlew :kettle-consumer:test :kettle-testkit:test --rerun` | ✅ |

### Sampling Rate
- **Per task commit:** `./gradlew :MODULE:compileKotlin :MODULE:compileTestKotlin --rerun` per touched module, per `kettle-gradle-build-hygiene`'s "compile per step" discipline — this is the step that surfaces the metadata front end's missing `context(_: KSourceLocation)` header immediately (Pitfall 2).
- **Per plan close:** the relevant track's own targeted `--tests` run above, plus a full `:MODULE:test --rerun` once at the end of each track's extraction plan(s).
- **Phase gate:** the fresh two-detached-worktree, 6-module before/after diff (`kettle-tasty-emitter`,
  `kettle-compiler-plugin`, `kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, `kettle-mapper` as
  control), byte-identical apart from the 2 new pins (standalone-pickler-branch pin, metadata-secondary-ctor
  pin), before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] One new pickler-unit-level test in `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/
  Scala3TreePicklerTest.kt` (or a new small file) — covers REFACTOR-04's standalone nested-object branch,
  written and confirmed GREEN on the unmodified code before unifying the two blocks.
- [ ] One new unit test in `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/
  MetadataClassExtractionTest.kt` — covers REFACTOR-06's secondary-constructor extraction branch, written and
  confirmed GREEN on the unmodified code before extracting `extractSecondaryConstructors`.

## Open Questions

1. **Exact shape of the pickler's unified helper (single merged-list helper vs. a shared owner/partition
   helper consumed by two still-separate append sites).**
   - What we know: either shape is zero-behavior-change as long as the owner computation exists in exactly
     one place and the paired-then-standalone append order is preserved (Pitfall 1).
   - What's unclear: whether "one private helper" (SC1's wording) is satisfied more cleanly by one helper
     producing the full `List<Picked>` for all of `obj.nestedObjects` (paired + standalone together, in the
     right order), or by a narrower helper that only unifies the owner computation while two call sites
     remain in `moduleClass` itself.
   - Recommendation: prefer the single full-list helper (`nestedObjectMembers(obj): List<Picked>`) if a clean
     partition-then-map shape is achievable without duplicating logic; state the final choice explicitly in
     the plan, as Phase 115/116/117 each did for their own open design choices.

2. **Whether to batch the IR and metadata front-end tracks into one combined plan or keep them fully
   separate.**
   - What we know: both tracks are independent (different modules, no shared file), and the IR track needs no
     new test while the metadata track needs exactly one.
   - What's unclear: whether the planner prefers 2 separate small plans (one per front end) or 1 combined plan
     covering both `extractClass` decompositions together, given their near-identical shape.
   - Recommendation: either is sound; a combined plan may read more naturally given the two functions'
     deliberate mirroring, but keeping them separate makes each plan's `files_modified` set strictly smaller
     and the before/after diff easier to attribute per track. State the choice explicitly.

3. **Whether `DataObjectFixtureTest`'s standing RED cluster is still reproducible today.**
   - What we know: it was disclosed as a pre-existing baseline failure dated 2026-10-17 (Phases 83-87), a
     different failure from `kettle-testkit`'s other disclosed RED (`MultiFileFacadeFixtureTest`).
   - What's unclear: whether it still reproduces on this phase's own fresh `PHASE_BASE`, given roughly 3 weeks
     and dozens of intervening phases since it was last confirmed.
   - Recommendation: reproduce it fresh on `PHASE_BASE` in a detached worktree before citing it in this
     phase's own closing gate evidence, per `kettle-gradle-build-hygiene`'s "Attributing gate failures to a
     phase" protocol — do not assume the 2026-10-17 citation still holds without re-measuring.

## Sources

### Primary (HIGH confidence — direct source read against current HEAD `69f250dc`)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (full read of
  `moduleClass`, lines 798-959) — exact block line ranges, the owner-computation paths, the append order.
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (full read of `Scala3ClassDef`,
  `Scala3ObjectDef`, lines 614-777) — the `owner`-identity proof underlying REFACTOR-04's soundness.
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (full read, lines 1-420)
  — exact `extractClass` line ranges and all 3 helper block boundaries.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` (full read, lines
  1-429) — exact `extractClass` line ranges, both context-block wrappers, the 2 divergences from the IR
  shape.
- Repo-wide greps (`nestedObjects\s*=`, `secondaryConstructors`, `isOuterGeneric`, `OUTER_BASE_NAME`,
  `^\s*constructor(`) across `kettle-tasty-emitter/src/test`, `kettle-compiler-plugin/src/test`,
  `kettle-metadata-frontend/src/test`, and `kettle-testkit/src/test` — the test-coverage-gap findings for
  both confirmed hazards (pickler standalone branch, metadata secondary-ctor branch) and the one confirmed
  non-gap (metadata outer-param-folding, covered by `InnerClassConsumerProofTest.kt`).
- `git log`/`git status`/`git worktree list` on `kettle-tasty-emitter/.../emitter/{classfile,asm}/` — confirmed
  the ASM migration (commit `f06e4903`, 2026-11-05) has landed and the tree is clean.
- `*/build.gradle.kts` for `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-metadata-frontend`,
  `kettle-consumer`, `kettle-testkit` (grepped fresh) — the module dependency graph for each of the 3 tracks.
- `.planning/phases/117-modulemapping-kt-decomposition/117-RESEARCH.md` and `.planning/phases/
  118-classdefmapping-kt-file-split/118-03-SUMMARY.md` — the directly comparable sibling phases' established
  process, plan-granularity precedent, and the Phase 118 closing-gate's fresh baseline test counts.
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 114-122 sections), `.planning/STATE.md` — scope,
  success criteria, confirmation the phase has not started, and the ASM-migration frontmatter note.
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`, `.claude/skills/kotlin-extract-helper-zero-behavior-
  change/SKILL.md`, `.claude/skills/kettle-test-authoring/SKILL.md`, `.claude/skills/kettle-gsd-phase-
  workflow/SKILL.md`, `.claude/skills/kettle-kotlin-idiom-helpers/SKILL.md` (read in full) — before/after gate
  protocol, extraction discipline, GREEN-first-pin convention, standing baseline-failure disclosures. Note:
  the `kotlin-no-indirection-wrappers` skill cited by `kettle-kotlin-idiom-helpers`'s own KDoc does not
  currently exist in `.claude/skills/` (confirmed by a direct search) — not relevant to this phase's own
  scope (it governs ASM-visitor-wrapper class design, not helper-function extraction), but flagged here since
  it was named in this research's own briefing as a skill to check.

### Secondary (MEDIUM confidence)
None — no WebSearch or Context7 lookups were needed or performed; this phase is a pure internal refactor with
no external library surface, identical in kind to Phase 115/116/117.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Exact function line ranges and the 3-track independence finding: HIGH — verified by direct full-file reads
  against current HEAD and a grep across every relevant `build.gradle.kts`.
- The pickler owner-identity proof (REFACTOR-04's soundness): HIGH — verified against `Scala3ClassDef`'s own
  KDoc invariant, not inferred from the pickler code's shape alone.
- Test-coverage gaps (pickler standalone branch, metadata secondary-ctor branch): HIGH — confirmed by
  repo-wide greps across every test source directory in every plausibly-relevant module, not just the target
  module's own test tree.
- The metadata front end's `context(_: KSourceLocation)` requirement: HIGH — confirmed by reading the exact
  call (`contextOf<KSourceLocation>()`) and its enclosing `context(locationOf(classFile.node))` wrapper.
- ASM-migration landed status: HIGH — confirmed via `git log`, `git merge-base --is-ancestor`, `git status
  --short`, and `git worktree list`, not assumed from the milestone frontmatter's stale wording.
- Baseline test counts: MEDIUM — carried forward from Phase 118's own closing-gate evidence (same-day, same
  HEAD lineage), not independently re-run by this research pass; re-measure fresh per the two-detached-
  worktree protocol before relying on them as this phase's own gate baseline.

**Research date:** 2026-11-05
**Valid until:** Effectively indefinite for the structural findings (a point-in-time snapshot of 3 unchanging
files, not a moving external dependency) — re-verify exact line numbers with a fresh read if any other phase
or concurrent session touches any of the 3 target files before this phase's plan is executed. The fresh
test-count baseline and the `DataObjectFixtureTest`/ASM-migration status are valid only as of HEAD
`69f250dc`-adjacent commits; re-measure before relying on them as this phase's own gate baseline.
