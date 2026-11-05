# Phase 116: ClassDefMapping.kt Decomposition + Companion Dedup - Research

**Researched:** 2026-11-05
**Domain:** Internal Kotlin refactor — decomposing two large functions and deduplicating two companion-synthesis blocks in Kettle's Kotlin→Scala3 mapper (`kettle-mapper`), zero behavior change
**Confidence:** HIGH (every finding below is verified by direct source read against the current file at HEAD `f1b7fd8d`, not training-data recall or trust in the audit's stale citations — this is a pure-refactor phase in a closed codebase, no external library research applies)

## Summary

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` is **exactly 1027 lines** at current HEAD (`f1b7fd8d`), and every line range the seeding audit (`.planning/research/v2.10-cleanup-audit.md`) cites for this file — `mapClassDef` at 655-907, the `mapTopLevelClass` CLASS/INTERFACE branch at 188-339, the Mirror-surface blocks at 489-502/630-644, the collision-merge blocks at 512-532/597-612 — matches the current file **exactly, line for line**. Neither Phase 114 nor Phase 115 touched this file (Phase 114 touched `ClassNames.kt`/`DerivedJarAssembler.kt`-family files; Phase 115 touched only `FunctionMapping.kt`), so the audit is still fully current and its line numbers can be trusted directly rather than re-derived.

This phase is the direct structural sibling of Phase 115 (`FunctionMapping.kt` Decomposition, closed 2026-11-05) and should follow its exact established process: GREEN-first extraction of named `private fun` top-level helpers (this file has no enclosing class, same as `FunctionMapping.kt`), called from the orchestrating function in the *exact original sequence*, one or a few helpers per plan, each committed atomically, with a final plan running a fresh two-detached-worktree before/after gate across every downstream-dependent module.

**Unlike Phase 115, this phase has no non-local-return hazard analogous to its Pitfall 1.** `mapClassDef`, `mapDataClassCompanion`, `mapValueClassCompanion`, and `mapTopLevelClass`'s CLASS/INTERFACE branch are all wrapped in `nullable { context(location) { ... } }` (both `inline`, so every `return` inside is a non-local return out of the enclosing function) — but in every one of the 6+3+2 helper spans identified below, each `return` statement sits at the very end of its own branch with nothing after it to skip. Converting a "return as early branch exit" into "last expression of an extracted helper, consumed as the caller's own return value" is behavior-identical in every case here (verified individually below), which is structurally different from Phase 115's `return [primary]` (which skipped alias synthesis and collision resolution still to come). This phase's real hazards are narrower: (1) `computeSealedAnnotations`'s two outputs (`emitSealed` is consumed in two places, not one) must both be threaded out; (2) `buildCompanionObjectDef`'s dependency on `sealedChildObjects`'s own output (`nestedSealedChildObjects`) plus an ungrouped ~23-line refusal span (247-269) that the audit's 3-helper split leaves unassigned; (3) the DEDUP-03/DEDUP-04 shared helpers must each tolerate the genuine shape differences between their two call sites (see below) rather than assuming the two sites are byte-identical.

**Primary recommendation:** Extract all 6 `mapClassDef` groups and all 3 `mapTopLevelClass`-branch groups as top-level `private fun` in `ClassDefMapping.kt` (matching the `isJvmPubliclyVisible` precedent from commit `58ed5f75`), assign the ungrouped lines 247-269 to `sealedChildObjects` (it only makes sense alongside the `nestedSealedChildObjects` computation it reports diagnostics against), build the DEDUP-03 shared helper to take a pre-built `selfType: Scala3TypeRef` from each caller (the two sites differ in whether `owner` is set) rather than building it internally, and build the DEDUP-04 shared helper with a `mirrorTraitParents`/`mirrorTypeAliases` pair of parameters defaulting to empty lists (the value-class call site has neither). Gate with `:kettle-mapper:test` plus the same 6-module before/after set Phase 115 used (`kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend` as a zero-dependency negative control), per `kettle-gradle-build-hygiene`'s two-detached-worktree diff protocol.

## User Constraints

No `CONTEXT.md` exists yet for Phase 116 (the phase directory contains no `*-CONTEXT.md` file; the phase has not yet run through `/gsd:discuss-phase`). No locked decisions or discretion areas to copy. The phase's scope is fixed entirely by `REQUIREMENTS.md`'s `REFACTOR-02`/`REFACTOR-03`/`DEDUP-03`/`DEDUP-04` entries and `ROADMAP.md`'s Phase 116 description/success-criteria (both reproduced in `Phase Requirements` below) — treat those as the binding constraint set.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| REFACTOR-02 | `KClassDecl.mapClassDef` (~250 lines) split into 6 named helpers (value-class shape validation, parent/interface mapping, ctor-param erasure, ctor-default-overload synthesis, secondary-constructor diagnostics, sealed-annotation computation), zero behavior change. | "The 6 `mapClassDef` Helper Groups" section below gives the verified exact current line ranges, inputs/outputs, and cross-group data dependencies for all 6 named groups. |
| REFACTOR-03 | `KClassDecl.mapTopLevelClass`'s `CLASS, INTERFACE` branch (~150 lines) split into 3 named helpers (emittable-nested-declaration filtering, sealed-child-object routing, companion-object assembly), zero behavior change. | "The 3 `mapTopLevelClass`-Branch Helper Groups" section below gives the verified line ranges and flags the one ungrouped ~23-line span (247-269) the audit's own 3-way split leaves unassigned, with a concrete recommendation for where it belongs. |
| DEDUP-03 | The ~14-line Mirror-surface-synthesis block duplicated between `mapDataClassCompanion` and `nestedCaseCompanion` becomes one shared helper, called from both sites. | "DEDUP-03: Mirror-Surface Synthesis" section gives the exact current line ranges for both sites, the one real shape difference (the `selfType`'s `owner` argument) between them, and a verified-safe recommended signature. |
| DEDUP-04 | The collision-merge-into-existing-companion pattern duplicated between `mapDataClassCompanion` and `mapValueClassCompanion` becomes one shared helper, called from both sites. | "DEDUP-04: Collision-Merge-Into-Companion" section gives the exact current line ranges for both sites, the real shape differences (filter vs. filterNot phrasing — logically identical; traitParents/typeAliases merge present only on one side; differing diagnostic message text), and a verified-safe recommended signature. |
</phase_requirements>

## Exact Current Structure

**File:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` — **1027 lines total**, confirmed by full read at current HEAD (`f1b7fd8d1e12c2cc0113453cff8dd415f7fee269`, 2026-11-05, the commit that closed Phase 115).

Confirmed by full file read (not re-derived from the audit): every line range the audit cites for this file matches exactly, because neither Phase 114 nor Phase 115 touched it. This is the **second-largest function (`mapClassDef`, ~250 lines) and the largest `when`-branch (`mapTopLevelClass`'s CLASS/INTERFACE arm, ~150 lines)** in the audit's scope, plus two independently-duplicated ~14–20-line companion-synthesis blocks.

### The 6 functions/blocks this phase touches, in file order

| Lines | Name | Role |
|---|---|---|
| 48-74 | `innerRefusalReason` | existing top-level helper, unchanged, already extracted (precedes this phase's scope) |
| 89-128 | `promoteOuterTypeParams` | existing top-level helper, unchanged, already extracted |
| 139-170 | `Scala3ObjectDef.withCompanionHandle` | existing helper, unchanged |
| 176-177 | `KClassDecl.isJvmPubliclyVisible` | existing helper (commit `58ed5f75` precedent), unchanged |
| 180-348 | `KClassDecl.mapTopLevelClass` | **REFACTOR-03 target** — CLASS/INTERFACE branch is lines 188-339 |
| 482-533 | `mapDataClassCompanion` | **DEDUP-03 + DEDUP-04 target** (one of each block's two sites) |
| 552-614 | `mapValueClassCompanion` | **DEDUP-04 target** (the other site) |
| 626-652 | `nestedCaseCompanion` | **DEDUP-03 target** (the other site) — exactly **one call site**, line 276, inside `mapTopLevelClass`'s own CLASS/INTERFACE branch |
| 655-907 | `KClassDecl.mapClassDef` | **REFACTOR-02 target** |

### Call sites

`KClassDecl.mapClassDef` is called from 2 sites, both internal to this same file: line 273 (`mapTopLevelClass`'s own branch, nested-class recursion, `nested = true`) and line 309 (`mapTopLevelClass`'s own branch, the top-level class itself, default `nested = false`). `mapDataClassCompanion`/`mapValueClassCompanion`/`mapObjectDef` are called only from line 311-314 (also inside `mapTopLevelClass`'s branch). `nestedCaseCompanion` is called only from line 276. **Implication:** every one of this phase's 4 requirements is confined to logic reachable from, or itself part of, `mapTopLevelClass`'s own CLASS/INTERFACE branch — there is no external caller outside this file for any of the touched functions except `mapTopLevelClass` itself, which `ModuleMapping.kt` calls once per top-level class declaration (confirmed by grep: `ModuleMapping.kt` is the sole external caller of `mapTopLevelClass`, unaffected since its signature doesn't change).

## The 6 `mapClassDef` Helper Groups (REFACTOR-02)

All 6 names and line ranges come from the audit (`v2.10-cleanup-audit.md §1.2`); this research re-verified every boundary against the current file (all confirmed exact) and additionally traced each group's real inputs/outputs and cross-group dependencies, which the audit did not do.

### 1. `validateValueClassShape` — lines 661-677 (comment 661-668, check 669-677)
**Does:** refuses (`mapper.refuseAndAbort`) a value class that declares its own type parameter(s) except `kotlin.Result`.
**Inputs:** `this: KClassDecl` (`isValueClass`, `typeParameters`, `fullName`).
**Output:** none (pure gate — same shape as the start of Phase 115's group 1, before `mappedTypeParams` is folded in).
**Context needed:** `context(mapper: KotlinToScala3Mapper, _: BreakContext, location: KSourceLocation)` — calls `refuseAndAbort`.
**Dependency:** none — runs first, unchanged position.

### 2. `mapParentsAndInterfaces` — lines 681-705
**Computes:** `isTrait` (681), `classParent: Scala3TypeRef?` (683-694, refuses + aborts on an unrepresentable superclass), `mappedInterfaces` (696-699, refuses + aborts per unrepresentable interface), `traitParents` (701-705, the trait-must-list-Object-explicitly rule).
**3 outputs:** `isTrait: Boolean`, `classParent: Scala3TypeRef?`, `traitParents: List<Scala3TypeRef>`. (`mappedInterfaces` itself is consumed only to build `traitParents` — verify with a grep after extraction that nothing past line 705 reads `mappedInterfaces` directly; a quick check of the current file shows it is not referenced again.)
**Inputs:** `this: KClassDecl` (`kind`, `superClass`, `superInterfaces`, `fullName`).
**Context needed:** `context(mapper: KotlinToScala3Mapper, _: BreakContext, location: KSourceLocation)`.
**Dependency:** none on other groups.
**Downstream use of `isTrait`:** read again at lines 747 (`!isTrait && !nested`), 840 (`finalTraitParents`), 865/878/903 (diagnostic label, `kind` computation, `isAbstract`) — so `isTrait` must be threaded all the way to the final `Scala3ClassDef` construction, not just consumed locally. Plan this group's output type to include it explicitly.

### 3. `mapCtorParams` — lines 707-714 (already an isolated block — "just needs extracting" per the audit)
**Computes:** `anyCtorParamErased: Boolean` (mutated inside the loop) and `mappedCtorParams: List<Scala3Param>`.
**Inputs:** `this: KClassDecl` (`isValueClass`, `primaryConstructorParams`, `fullName`).
**Output:** 2 outputs (`anyCtorParamErased`, `mappedCtorParams`) — both consumed much later (`anyCtorParamErased` at line 897's `valueClassErasedCtor`; `mappedCtorParams` pervasively — `selfType`'s nothing, but `synthesizeCtorDefaultOverloads`, `CaseClassSynthesis.classMembers`, `caseAccessors`, and the final `ctorParams` field).
**Context needed:** `context(mapper: KotlinToScala3Mapper, _: BreakContext, location: KSourceLocation)`.
**Dependency:** needs `isValueClass` (from `this`, not from group 2 — `isValueClass` is a `KClassDecl` property, independent of `isTrait`).

### 4. `synthesizeCtorDefaultOverloads` — lines 766-811 ("already a self-contained block building `ctorOverloads`" per the audit)
**Computes:** `ctorOverloads: MutableList<Scala3DefDef>`, built via trailing-suffix-drop (781-790) then every non-trailing-defaulted subset (799-807), then appended into the enclosing `methods` list at 809-811 via `methods += ctorOverloads.resolveDefaultOverloadCollisions(fullName)`.
**Recommended split:** have the helper return the post-`resolveDefaultOverloadCollisions` list (or the raw `ctorOverloads` list, with the caller doing the `resolveDefaultOverloadCollisions` call and the `if (ctorOverloads.isNotEmpty())` guard) — either is zero-behavior-change; state the choice explicitly in the plan, mirroring Phase 115's own explicit-choice pattern for its group 1's `mappedTypeParams` question.
**Inputs:** `this: KClassDecl` (`nested`, `primaryConstructorParams`, `fullName`), `mappedCtorParams` (group 3's output).
**Context needed:** if `resolveDefaultOverloadCollisions(fullName)` stays inside the helper, it needs `context(mapper: KotlinToScala3Mapper, location: KSourceLocation)` (the 2-context, non-aborting shape documented in Phase 115's research, defined in `OverloadCollisionResolution.kt`) — no `BreakContext` needed either way, since nothing in this span calls `refuseAndAbort`.
**Dependency:** needs group 3's `mappedCtorParams`. Must run after group 3.
**Note:** `defaultOverloadDroppedIndexSets` (called at line 799) is an existing helper elsewhere in the mapper — unchanged, just called from the new helper exactly as today.

### 5. `diagnoseSecondaryConstructors` — lines 813-833
**Does:** for each secondary constructor with a defaulted parameter, reports (not aborts) `UnsupportedConstruct.DEFAULT_ARGUMENT` via `mapper.refuse` inside a per-item `context(location)` (the secondary constructor's own location, destructured from the loop, distinct from the class's own `location`).
**Inputs:** `this: KClassDecl` (`secondaryConstructors`, `fullName`).
**Output:** none (pure diagnostic pass).
**Context needed:** `context(mapper: KotlinToScala3Mapper)` only — the per-item `location` is re-entered explicitly inside the loop body (`context(location) { mapper.refuse(...) }`), so the helper itself needs no ambient `location`/`BreakContext` beyond what it already re-enters per item. `mapper.refuse` (non-aborting) needs no `BreakContext`.
**Dependency:** none on other groups — can run any time after `mapCtorParams`-era construction completes (currently runs right after `synthesizeCtorDefaultOverloads`, no reason to reorder).

### 6. `computeSealedAnnotations` — lines 850-870
**Does:** computes `sealedReason: String?` via `SealedHierarchySynthesis.unrepresentableReason` (854-860, only `if (isSealed)`), reports `UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE` via `mapper.refuse` if non-null (862-869), computes `emitSealed: Boolean` (870).
**Critically, this group's name underspecifies its real output surface:** the actual `annotations` list (`SealedHierarchySynthesis.childAnnotations(sealedSubclasses)`, used only `if (emitSealed)`) is built later, at line 904, inside the final `Scala3ClassDef(...)` construction — **not** inside lines 850-870. And `emitSealed` itself is read **twice** downstream: once at line 898 (`isSealed = emitSealed`) and once at line 904 (gating `annotations`). **Recommendation:** either (a) have the helper return just `emitSealed: Boolean` (truest to the audit's literal 850-870 span, with the caller building `annotations` inline at the construction site exactly as today — simplest, matches the audit's name least literally since "computeSealedAnnotations" implies it returns annotations), or (b) extend the helper to also build and return `annotations: List<Scala3Annotation>` alongside `emitSealed` (matches the name more literally, requires passing `sealedSubclasses` in too, and the caller then reads both fields — `isSealed = result.emitSealed`, `annotations = result.annotations`). Either is zero-behavior-change; state the choice explicitly, same discipline as groups 1 and 4 above.
**Inputs:** `this: KClassDecl` (`isSealed`, `sealedSubclasses`, `isTrait` from group 2 — used only for the diagnostic's label string `"sealed interface"`/`"sealed class"`), `childIsEmittable: (KSealedSubclass) -> Boolean` (the `mapClassDef` function parameter, unchanged), and (for option (b)) `sealedChildMappingFailureReason` (already an existing top-level helper at line 922, unchanged, called via a lambda at line 857).
**Context needed:** `context(mapper: KotlinToScala3Mapper, location: KSourceLocation)` — `mapper.refuse` only, no `BreakContext`.
**Dependency:** needs group 2's `isTrait` for the diagnostic label only.

### Lines NOT covered by any of the 6 named groups (stay inline in `mapClassDef`)
Lines 679 (`typeParams`), 716-724 (`selfType`), 726-749 (`methods`/`values` mapping via `KFunctionDecl.toScala3`/property mapping — this is the *other* mapper's own logic, out of this phase's scope entirely), 835-848 (data-class member synthesis via `CaseClassSynthesis.classMembers`/`caseAccessors`), 872-906 (final `kind` computation + `Scala3ClassDef` construction). The audit's 6 named groups intentionally leave these inline — they are the orchestration itself, not cohesive sub-concerns worth naming. Confirm this matches the planner's intent; it mirrors Phase 115's own pattern of leaving the final construction + a short-circuit check inline in the orchestrator.

## The 3 `mapTopLevelClass`-Branch Helper Groups (REFACTOR-03)

All 3 names and line ranges come from the audit (`v2.10-cleanup-audit.md §1.3`); re-verified exact against the current file.

### 1. `emittableNestedDecls` — lines 195-228
**Computes:** `nestedDecls` (195-203, the non-companion, JVM-publicly-visible, outer-type-param-promoted nested declarations), `refusedInner` (217, filters `nestedDecls` for `isInner` + a non-null `innerRefusalReason`), reports `UnsupportedConstruct.INNER_CLASS` per refused inner class (218-227), `emittableNested` (228, the set difference).
**Output:** `emittableNested: List<KClassDecl>`.
**Inputs:** `this: KClassDecl` (`nested`, `fullName`), `pkg: Name?` (unused inside this span, confirm by re-read — actually `pkg` is NOT referenced inside 195-228 at all; drop it from the signature if so, a genuine small simplification over the audit's inferred shape).
**Context needed:** `context(mapper: KotlinToScala3Mapper)` only — the per-item `context(bad.location) { mapper.refuse(...) }` (219-226) is re-entered explicitly per item, same pattern as `diagnoseSecondaryConstructors` above.
**Dependency:** calls existing top-level helpers `promoteOuterTypeParams`/`innerRefusalReason`/`KClassDecl.isJvmPubliclyVisible` (all unchanged, already extracted) — none on this phase's own new helpers.

### 2. `sealedChildObjects` — lines 236-246, **plus the ungrouped refusal span at 247-269 (see below)**
**Computes (236-246):** `sealedChildSimpleNames: Set<Name>` (the sealed subclasses' own simple names, only `if (isSealed)`), `nestedSealedChildObjects` (244-246, the subset of `emittableNested` that are non-companion objects whose simple name is a sealed child).
**Output:** `nestedSealedChildObjects: List<KClassDecl>`.
**Inputs:** `this: KClassDecl` (`isSealed`, `sealedSubclasses`, `fullName`), `emittableNested: List<KClassDecl>` (group 1's output).
**Context needed:** none for lines 236-246 alone (no refusals in this exact span).
**The ungrouped span, lines 247-269:** `for (bad in emittableNested) { if ((bad.kind == OBJECT || ENUM_CLASS) && bad !in nestedSealedChildObjects) { ... mapper.refuse(NESTED_CLASS, ...) } }` — reports a diagnostic for every emittable nested object/enum-class declaration that is *not* a sealed child, and records its qualified name into `mapper.refusedNestedTypeNames`. **The audit's 3-helper split (195-228 / 236-246 / 270-331) leaves this ~23-line span with no assigned name at all** — it sits strictly between the audit's own `sealedChildObjects` range and `buildCompanionObjectDef` range. It genuinely depends on both `emittableNested` (group 1) and `nestedSealedChildObjects` (this group's own 236-246 output), and reports no value either helper needs downstream (`mapper.refusedNestedTypeNames` is a side effect on the mapper, read elsewhere in the module, not locally). **Recommendation:** fold lines 247-269 into `sealedChildObjects` itself — it is the natural "what about the nested kinds that are excluded" complement to computing which ones ARE sealed children, and keeping it there avoids inventing a 4th helper name the success criteria doesn't list. State this explicitly as a planning decision (the alternative — leaving 247-269 inline in `mapTopLevelClass` itself, uncalled-out — is also zero-behavior-change and slightly more literal to the audit's stated range, but produces a messier final orchestration with a bare diagnostic loop sitting between two helper calls).
**Context needed (with 247-269 folded in):** `context(mapper: KotlinToScala3Mapper)` — the per-item `context(bad.location) { ... }` (258) is re-entered explicitly, same pattern as above.
**Dependency:** needs group 1's `emittableNested`.

### 3. `buildCompanionObjectDef` — lines 270-331
**Computes:** `nestedClasses` (270-275, recursive `mapClassDef(nested = true)` calls + owner-tagging), `nestedObjects` (276, `nestedCaseCompanion` calls — the DEDUP-03 call site), `nestedSealedChildMapped` (286-295, `mapObjectDef` calls for each sealed-child object + `jvmFacadeInternalName` patch), `nestedSimpleNames`/`nestedSealedChildNames`/`childIsEmittable` lambda (296-307), `classDef` (309, the `mapClassDef(nested = false)` call for the class itself — the REFACTOR-02 target, called from here), `objectDef` (310-331, the `isData`/`isValueClass`/plain-companion branch — the DEDUP-03/04 call sites for `mapDataClassCompanion`/`mapValueClassCompanion`, plus the sealed-children-synthesized-companion fallback and `withCompanionHandle`).
**Output:** needs to produce the final `Scala3SourceUnit` (332-337) and the `MappedUnit` wrapper (338) — i.e. this helper most naturally returns the whole `List<MappedUnit>` the branch itself returns, making it the bulk of the branch's real logic with only the outer `when` dispatch left in `mapTopLevelClass`.
**Inputs:** `this: KClassDecl`, `pkg: Name?`, `emittableNested: List<KClassDecl>` (group 1), `nestedSealedChildObjects: List<KClassDecl>` (group 2's real output, needed at line 286).
**Context needed:** `context(mapper: KotlinToScala3Mapper)` — every refusal/abort inside the functions it calls (`mapClassDef`, `mapDataClassCompanion`, `mapValueClassCompanion`, `mapObjectDef`) manages its own `BreakContext`/`location` internally via its own `nullable { context(location) { ... } }` wrapper (each is itself `context(mapper: KotlinToScala3Mapper)`-scoped only) — this helper itself calls none of `refuse`/`refuseAndAbort` directly, so it needs no `BreakContext`/`location` of its own. Verify this by re-reading lines 270-331 for any bare `mapper.refuse*` call outside a nested function call — none found.
**Dependency:** needs group 1's `emittableNested` and group 2's `nestedSealedChildObjects`.

## DEDUP-03: Mirror-Surface Synthesis

**Sites:** `mapDataClassCompanion` lines 489-502, `nestedCaseCompanion` lines 630-644. Both confirmed exact against the current file.

Both compute, in the identical order: `isGeneric` (`typeParams.isNotEmpty()`), a `selfType` built from the type's own type parameters, `companionTypeParams` (type params forced `INVARIANT`), `synthesized = CaseClassSynthesis.companionMembers(selfType, ctorParams, companionTypeParams) + if (isGeneric) [] else CaseClassSynthesis.mirrorMembers(selfType)`, `mirrorTraitParents = if (isGeneric) [] else [CaseClassSynthesis.mirrorParent()]`, `mirrorTypeAliases = if (isGeneric) [] else [CaseClassSynthesis.mirrorTypeAlias(selfType)]`.

**The one real difference between the two sites:** `selfType`'s construction.
- `mapDataClassCompanion` (line 490-494): `Scala3TypeRef(pkg, decl.simpleName, typeArguments = classDef.typeParams.map { Scala3TypeRef.typeParam(it.name) })` — no `owner` (top-level class), `pkg` set, `typeParams`/`ctorParams` read off the passed-in `classDef: Scala3ClassDef` parameter.
- `nestedCaseCompanion` (line 631-636): `Scala3TypeRef(null, simpleName, typeArguments = typeParams.map { Scala3TypeRef.typeParam(it.name) }, owner = owner)` — `pkg = null`, `owner` set to the receiver's own `owner` field (required non-null via `requireNotNull`, lines 627-629), `typeParams`/`ctorParams` read directly off `this@nestedCaseCompanion: Scala3ClassDef` (it's an extension function on that type already).

**Recommended shared helper** (matches the audit's own suggestion, verified safe): have each caller build its own `selfType` first (one line each, the only genuinely different part), then call one shared helper taking the pre-built `selfType` plus `ctorParams`/`typeParams`:

```kotlin
private data class CaseClassCompanionSurface(
    val synthesized: List<Scala3DefDef>,
    val mirrorTraitParents: List<Scala3TypeRef>,
    val mirrorTypeAliases: List<Scala3TypeAlias>,
)

private fun caseClassCompanionSurface(
    selfType: Scala3TypeRef,
    ctorParams: List<Scala3Param>,
    typeParams: List<Scala3TypeParam>,
): CaseClassCompanionSurface {
    val isGeneric = typeParams.isNotEmpty()
    val companionTypeParams = typeParams.map { it.copy(variance = Scala3Variance.INVARIANT) }
    val synthesized = CaseClassSynthesis.companionMembers(selfType, ctorParams, companionTypeParams) +
        if (isGeneric) [] else CaseClassSynthesis.mirrorMembers(selfType)
    return CaseClassCompanionSurface(
        synthesized,
        if (isGeneric) [] else [CaseClassSynthesis.mirrorParent()],
        if (isGeneric) [] else [CaseClassSynthesis.mirrorTypeAlias(selfType)],
    )
}
```
No `context(mapper: ...)` needed at all — confirmed, neither original span calls any `refuse`/`refuseAndAbort`/mapper method. `CaseClassSynthesis` (an `internal object` at `CaseClassSynthesis.kt:23`) exposes exactly `companionMembers`, `mirrorParent`, `mirrorTypeAlias`, `mirrorMembers` with the signatures used above, unchanged.

**Downstream use is NOT confined to the 14-line span** — `synthesized`/`mirrorTraitParents`/`mirrorTypeAliases` are each read again later in both functions (the `companion == null` early-return branch, and — in `mapDataClassCompanion` only — the DEDUP-04 merge branch). The shared helper's 3 returned fields must all be threaded through to those later call sites exactly as the current locals are.

## DEDUP-04: Collision-Merge-Into-Companion

**Sites:** `mapDataClassCompanion` lines 512-532, `mapValueClassCompanion` lines 597-612. Both confirmed exact against the current file.

Both: call `mapObjectDef(pkg, decl.simpleName, companion, isSynthetic = false)` (already called, `companion` already null-checked by the caller before this span), collect `existingNames = mapped.methods.map { it.name }.toSet()`, filter `synthesized` reporting `UnsupportedConstruct.MEMBER_NAME_COLLISION` per colliding member, return `mapped.copy(...)` with the non-colliding members appended.

**Real differences between the two sites:**
1. **Filter phrasing is inverted but logically identical:** `mapDataClassCompanion` uses `synthesized.filter { member -> ...; !collision }` (keeps non-colliding); `mapValueClassCompanion` uses `synthesized.filterNot { member -> ...; collision }` (also keeps non-colliding). Both produce the same `toAppend` set for the same inputs — safe to unify under either phrasing in the shared helper.
2. **`traitParents`/`typeAliases` merge is present only in `mapDataClassCompanion`:** its `return` (527-531) does `mapped.copy(traitParents = mapped.traitParents + mirrorTraitParents, methods = mapped.methods + toAppend, typeAliases = mapped.typeAliases + mirrorTypeAliases)`. `mapValueClassCompanion`'s `return` (612) does only `mapped.copy(methods = mapped.methods + toAppend)` — it has no `mirrorTraitParents`/`mirrorTypeAliases` at all (value classes never synthesize a Mirror surface). **The shared helper needs `mirrorTraitParents`/`mirrorTypeAliases` parameters defaulting to empty lists**, so the value-class call site can omit them with zero behavior change (`mapped.traitParents + []` == `mapped.traitParents`).
3. **Diagnostic label and message text differ** — `constructLabel`: `"data class"` vs. `"value class"`; message: `"its companion already declares '${member.name}'; Kettle's synthesized case-class ${member.name} was not emitted"` vs. `"its companion already declares '${member.name}'; Kettle's synthesized value-class construction entry point was not emitted"`. Neither message is a simple template of the other (the data-class message repeats the member name, the value-class message names a fixed concept, "construction entry point") — pass the fully-rendered message (or a `(Name) -> String` lambda, per the audit's own suggested shape) rather than trying to templatize both into one string pattern.

**Recommended shared helper signature** (matches the audit's own suggestion, verified against both call sites):
```kotlin
private fun mergeSynthesizedIntoCompanion(
    mapped: Scala3ObjectDef,
    synthesized: List<Scala3DefDef>,
    constructLabel: String,
    declFullName: Name,
    mirrorTraitParents: List<Scala3TypeRef> = [],
    mirrorTypeAliases: List<Scala3TypeAlias> = [],
    skippedMessage: (Name) -> String,
): Scala3ObjectDef
```
Context needed: `context(mapper: KotlinToScala3Mapper)` — calls `mapper.refuse` (non-aborting), no `BreakContext`. **Note:** `mapper.refuse`'s own signature needs a `location` — both current call sites are already inside `context(decl.location) { ... }` (the enclosing function's own context block, entered at the top of each function body), so the shared helper, called from inside that same block, inherits `location` ambiently without needing it threaded explicitly (same mechanism documented in Phase 115's research for `.nn()`/`BreakContext` — Kotlin context-parameter resolution is by type, found transitively up the call's lexical dynamic scope). Confirm this compiles as expected in the plan's first extraction step, per `kettle-gradle-build-hygiene`'s "compile per step" discipline — it is a correct, well-understood application of the existing feature, but worth an isolated check before building out the rest.

**No non-local-return hazard:** both sites' `return mapped.copy(...)` is the unconditional final statement of its branch (nothing follows it in either function), so folding the `return`'s value into a helper call (`return mergeSynthesizedIntoCompanion(...)`, or simply making it the function's last expression without the `return` keyword) is behavior-identical. Confirmed by re-reading both functions' full bodies end to end — there is no code after either `return` that the non-local-return semantics are currently skipping.

## Context-Parameter Threading (carried forward from Phase 115, same mechanism)

Kettle's context-parameters feature (`@file:OptIn(ExperimentalStdlibApi::class)`) applies identically here. Three context values matter:
- `mapper: KotlinToScala3Mapper` — needed by any helper calling `mapper.refuse*`.
- `_: BreakContext` — needed transitively by `mapper.refuseAndAbort` and `.nn()`. Created once by the outermost `nullable { ... }` wrapper (`mapClassDef`'s own, or `mapTopLevelClass`'s own) and available to any function called from inside that dynamic scope, however deeply nested — Kotlin resolves context parameters by type, not by name.
- `location: KSourceLocation` — supplied by the enclosing `context(location) { ... }` (or, for per-item diagnostics inside a loop over a different location-bearing collection, re-entered explicitly per item, as `diagnoseSecondaryConstructors`/`emittableNestedDecls`/`sealedChildObjects` all already do in the current source).

Precedent for the `context(mapper: KotlinToScala3Mapper, _: BreakContext, location: KSourceLocation)` 3-context shape now exists in this codebase (Phase 115's groups 1/2/4/5 in `FunctionMapping.kt`) — this phase's groups 1-3 of `mapClassDef` need the identical shape. The 2-context `context(mapper: KotlinToScala3Mapper, location: KSourceLocation)` shape (used by `resolveDefaultOverloadCollisions`, and needed by `diagnoseSecondaryConstructors`/`computeSealedAnnotations`/`mergeSynthesizedIntoCompanion` above) is also already precedented in `OverloadCollisionResolution.kt`. No genuinely new context-parameter combination is needed for this phase — purely mechanical application of an already-proven pattern.

## Decomposition Precedent (house idiom — same as Phase 115)

Follow the exact same two precedents Phase 115 already validated as the house idiom:
- **`37cb0b30`** ("split `Scala3TreePickler.defDef` into focused helpers") — extract each cohesive group into a helper, called from the orchestrator in the *exact original sequence*; merge any two call sites that turn out structurally identical into one helper, not two (directly applicable to DEDUP-03/04 here).
- **`58ed5f75`** ("extract `isJvmPubliclyVisible` helper in `ClassDefMapping`") — **already lives in this exact file**, the most directly on-point precedent: top-level `private fun` (not `internal fun` — nothing outside this file calls any of these 11 new helpers), extension function on `KClassDecl`/`Scala3ClassDef` where that reads naturally, with the original inline comments relocated to sit above the new helper rather than re-derived or dropped (serves `COMMENT-01`'s sibling concern without fighting it, exactly as Phase 115 noted).
- Phase 115's own freshly-closed precedent (`229b0ede`+, the 5-plan sequence) is now itself the most recent, most directly comparable in-repo example of this exact milestone's discipline applied end to end — read `.planning/phases/115-functionmapping-kt-decomposition/115-0{1,2,3,4,5}-{PLAN,SUMMARY}.md` for the exact plan-granularity and commit-atomicity pattern the planner should replicate (GREEN-first regression pins for genuine hazards in an early plan, extraction plans in the middle, one closing plan for the fresh before/after gate + scope guards + requirement bookkeeping).

Both precedents, and Phase 115, add **no new unit tests for the extraction itself** — they rely entirely on the existing integration-style fixture suites to prove zero behavior change. Phase 115 did add 4 regression-pinning tests, but only because it found two genuine, previously-unpinned hazards (the non-local return, the variable-naming collision) that this phase's own analysis above found **no equivalent of** — so the default expectation for Phase 116 is zero new tests, with that expectation open to revision only if the plan's own hazard analysis surfaces something this research missed (e.g., during the `computeSealedAnnotations` output-shape decision, or the `sealedChildObjects`-vs-247-269 grouping decision).

## Existing Test Coverage

`kettle-mapper`'s own `src/test` source set exercises `mapClassDef`/`mapTopLevelClass`/the companion-synthesis functions extensively and indirectly, the same way Phase 115 found for `FunctionMapping.kt` — every test that maps a class-bearing `KModule` end to end routes through this file. No test is named directly after `ClassDefMapping.kt`; representative files whose purpose is one of this phase's specific concerns: `ValueClassMappingTest.kt` (value-class shape validation, the box-impl `apply` synthesis), sealed-hierarchy-focused tests (grep for `SealedHierarchySynthesis`/`isSealed` fixtures), data-class/companion-focused tests (grep for `CaseClassSynthesis`/`mirrorMembers`/`Mirror.Product` fixtures), `DefaultArgumentMappingTest.kt` (also covers constructor-level default-overload synthesis, not just function-level). A full test-file-by-file read was not performed in this research pass (mirrors Phase 115's own "MEDIUM confidence" caveat on its equivalent section) — the plan's own early tasks should grep/read the specific fixture files covering each of the 6+3+2 groups before extracting, to confirm each hazard point above (the `isTrait`/`emitSealed` dual-use, the `mirrorTraitParents`/`mirrorTypeAliases` empty-default case, the 247-269 grouping) is actually exercised by an existing fixture.

**Quick run command:** `./gradlew :kettle-mapper:test --rerun` (same as Phase 115 — all existing `kettle-mapper` test files are fast, hand-built-fixture unit tests with no real `kotlinc`/`scalac` invocation).

### Downstream modules depending on `kettle-mapper` — identical graph to Phase 115, re-confirmed fresh via grep today

| Module | Dependency kind | Why it matters |
|---|---|---|
| `kettle-compiler-plugin` | `implementation` | Real IR-plugin pipeline, routes every class through this exact mapper. |
| `kettle-consumer` | `implementation` | Consumer-side derivation tool. |
| `kettle-tasty-emitter` | `testImplementation` only | Its own tests build `Scala3ClassDef`/`Scala3ObjectDef` via this mapper. |
| `kettle-testkit` | `testImplementation` only | Shared test-harness module. |
| `kettle-gradle-plugin` | composite-build publish list only | Not a real Gradle project dependency; not needed for this gate. |
| `kettle-metadata-frontend` | **no dependency found** (re-confirmed) | Correctly excluded from "real" coverage, but Phase 115's own closing gate ran it anyway as a zero-impact negative control — same recommendation here. |

**Recommended gate scope** (identical to Phase 115's own closing-gate set, which already proved this exact 6-module list works and is affordable): `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend` (control). Phase 115's own fresh baseline counts (HEAD `f1b7fd8d`, i.e. right now): `kettle-mapper` 433/0/0/0, `kettle-compiler-plugin` 666/0/0/0, `kettle-tasty-emitter` 729/0/0/0, `kettle-consumer` 44/0/0/0, `kettle-testkit` 371/1/0/1 (one pre-existing, disclosed, deliberately-RED marker test — `MultiFileFacadeFixtureTest`, excluded from the regression count per `kettle-gradle-build-hygiene`'s "Attributing gate failures to a phase" protocol), `kettle-metadata-frontend` 151/0/0/0. **Treat these as a sanity cross-check only, not as the Phase 116 baseline itself** — re-measure fresh on this phase's own `PHASE_BASE` per the two-detached-worktree protocol, exactly as Phase 115 did (do not assume zero drift between sessions).

## Common Pitfalls

### Pitfall 1: `emitSealed`'s two independent downstream reads
**What goes wrong:** `computeSealedAnnotations`'s `emitSealed: Boolean` output is read at two separate later points in `mapClassDef` (line 898 `isSealed = emitSealed`, and line 904 `annotations = if (emitSealed) ... else []`) — a helper that returns only `annotations` (pre-gated) and silently drops `emitSealed` itself would lose the value line 898 needs.
**How to avoid:** Return `emitSealed` explicitly from the helper regardless of which of the two output-shape options (returning only it, or also returning `annotations`) is chosen; verify after extraction that both line 898's and line 904's (or the caller's inlined equivalent of 904) reads are satisfied.
**Warning signs:** a sealed class's emitted `Scala3ClassDef` has `isSealed = true` but no `@Child` annotations, or vice versa — grep the sealed-hierarchy fixture tests' assertions on both fields before and after extraction.

### Pitfall 2: Assuming the two DEDUP-03/DEDUP-04 call sites are byte-identical
**What goes wrong:** Both blocks look identical at a skim (same local-variable names, same multi-line shape), but each pair has one genuine shape difference (DEDUP-03: the `selfType`'s `owner` argument and where `typeParams`/`ctorParams` are read from; DEDUP-04: the presence/absence of `mirrorTraitParents`/`mirrorTypeAliases` merging, and the filter/filterNot phrasing). A helper written by eyeballing only one site and assuming the other matches exactly would compile but subtly change behavior at the un-matched site.
**How to avoid:** Read both sites side by side (done above) before writing either shared helper's signature; let each caller supply the one or two values that actually differ (pre-built `selfType` for DEDUP-03; optional `mirrorTraitParents`/`mirrorTypeAliases` defaulting to empty for DEDUP-04) rather than trying to make the helper itself branch on which caller invoked it.
**Warning signs:** a value class's companion gaining a spurious `Mirror.Product` trait parent or type alias it never had before, or a nested case class's Mirror-surface losing its `owner`-qualified `selfType` and instead taking a bare top-level one.

### Pitfall 3: Lines 247-269 of `mapTopLevelClass`'s branch have no audit-assigned name
**What goes wrong:** The audit's own 3-helper split for REFACTOR-03 (`emittableNestedDecls` 195-228, `sealedChildObjects` 236-246, `buildCompanionObjectDef` 270-331) leaves this ~23-line diagnostic loop unassigned to any of the 3 named helpers. A plan that follows the audit's line ranges too literally risks either leaving this span orphaned inline (producing a messier final orchestration than the success criteria's "3 helpers" implies) or silently dropping/duplicating it.
**How to avoid:** Fold it into `sealedChildObjects` (this research's recommendation — it depends on and complements that group's own `nestedSealedChildObjects` output) and state the decision explicitly in the plan, the same way Phase 115 stated its own `mappedTypeParams`-placement decision explicitly rather than resolving it silently.

## Open Questions

1. **Should `synthesizeCtorDefaultOverloads` and `computeSealedAnnotations` keep their `resolveDefaultOverloadCollisions`/annotation-construction call inside the helper, or leave it in the caller?**
   - What we know: both options are zero-behavior-change (see each group's own "Recommended split" note above).
   - What's unclear: which shape the planner prefers for single-responsibility clarity, mirroring Phase 115's own explicitly-left-open equivalent question for its group 1.
   - Recommendation: state the choice explicitly in the plan rather than resolving it silently, exactly as Phase 115 did.

2. **Does any existing `kettle-mapper` fixture already exercise the `mirrorTraitParents`/`mirrorTypeAliases`-absent case for DEDUP-04's value-class call site, and the `owner`-vs-top-level `selfType` difference for DEDUP-03?**
   - What we know: both code paths visibly exist and are exercised by *some* existing test (value classes and nested case classes both have dedicated test files per "Existing Test Coverage" above).
   - What's unclear: this research did not read every candidate fixture file line-by-line to confirm the exact edge combinations are pinned (same caveat Phase 115 flagged for its own equivalent section).
   - Recommendation: the plan's first task should grep/read the relevant fixture files (value-class + nested-case-class + sealed-hierarchy tests) to settle this before extracting, same discipline Phase 115 applied to `ContextParameterMappingTest.kt`.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| Config file | each module's own `build.gradle.kts` (`tasks.test { }` block); no shared root test config beyond `allprojects { }` group/version |
| Quick run command | `./gradlew :kettle-mapper:test --rerun` |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-testkit:test :kettle-metadata-frontend:test --rerun --continue` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| REFACTOR-02 | `KClassDecl.mapClassDef` produces byte-identical `Scala3ClassDef` output before/after decomposition, across both call sites (nested + top-level) and every refusal/synthesis path | integration (hand-built-fixture, no new tests expected) | `./gradlew :kettle-mapper:test --rerun` | ✅ (existing fixture suite) |
| REFACTOR-03 | `mapTopLevelClass`'s CLASS/INTERFACE branch produces byte-identical `MappedUnit` output, including nested-class/sealed-child/companion routing | integration (hand-built-fixture) | `./gradlew :kettle-mapper:test --rerun` | ✅ |
| DEDUP-03 | Mirror-surface synthesis is byte-identical for both the data-class-companion site and the nested-case-companion site after sharing one helper | integration (hand-built-fixture) | `./gradlew :kettle-mapper:test --rerun` | ✅ |
| DEDUP-04 | Collision-merge is byte-identical for both the data-class-companion site and the value-class-companion site after sharing one helper | integration (hand-built-fixture) | `./gradlew :kettle-mapper:test --rerun` | ✅ |
| All four | Downstream real-`kotlinc`/real-`scalac` pipelines see no observable change | integration/acceptance | `./gradlew :kettle-compiler-plugin:test --rerun` and `./gradlew :kettle-tasty-emitter:test --rerun` | ✅ |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun` (compile-only gate per extracted helper, per `kettle-gradle-build-hygiene`'s "compile per step" refactor-sweep discipline).
- **Per wave merge / plan close:** full `:kettle-mapper:test --rerun`, plus the two-detached-worktree before/after diff against the other 5 modules (see `kettle-gradle-build-hygiene`'s "For a phase-wide before/after proof" section for the exact worktree/diff protocol Phase 115 already used successfully).
- **Phase gate:** full 6-module suite green (apart from the one disclosed pre-existing `kettle-testkit` failure), before/after diff empty apart from zero expected new tests (or any regression pins the plan's own hazard analysis adds), before `/gsd:verify-work`.

### Wave 0 Gaps
None — existing test infrastructure (kettle-mapper's hand-built-fixture suite, plus kettle-compiler-plugin's and kettle-tasty-emitter's own real-pipeline suites) covers every one of the 6+3+2 groups' behavior already, per "Existing Test Coverage" above. This phase adds no new production behavior, so it needs no new test files by default; Open Question 2 is the only place a new regression-pinning test might turn out to be warranted, and that decision is deferred to the plan itself after reading the relevant fixture files.

## Sources

### Primary (HIGH confidence — direct source read against current HEAD)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` (full file read, all 1027 lines, at HEAD `f1b7fd8d`) — exact function/block boundaries for all 6+3+2 groups, the `emitSealed` dual-use hazard, the DEDUP-03/04 shape differences, the ungrouped 247-269 span.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt` (grepped for the 4 called functions' signatures) — confirmed `companionMembers`/`mirrorParent`/`mirrorTypeAlias`/`mirrorMembers` are unchanged and exactly as used by both DEDUP-03 sites.
- `.planning/research/v2.10-cleanup-audit.md §§1.2, 1.3, 3.3, 3.4` — the original seeding citations for all 4 requirements, re-verified exact against the current file rather than trusted blindly.
- `.planning/phases/115-functionmapping-kt-decomposition/115-RESEARCH.md`, `115-01..05-{PLAN,SUMMARY}.md` — the directly comparable, freshly-closed sibling phase's established process, context-parameter-threading findings, and before/after gate protocol, all directly reused here.
- `build.gradle.kts`, `kettle-compiler-plugin/build.gradle.kts`, `kettle-gradle-plugin/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`, `kettle-consumer/build.gradle.kts`, `kettle-testkit/build.gradle.kts` (grepped fresh, today) — re-confirmed the downstream module dependency graph is unchanged since Phase 115.
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 115/116/118 sections), `.planning/STATE.md` (grepped for Phase 115/116 status) — scope, success criteria, and confirmation the phase has not started.
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`, `.claude/skills/kettle-kotlin-idiom-helpers/SKILL.md`, `.claude/skills/kettle-test-authoring/SKILL.md`, `.claude/skills/kotlin-companion-block-migration/SKILL.md` (read in full) — before/after gate protocol, idiom conventions (none of this phase's extractions trigger the companion-block-migration skill's own narrower scope — that skill covers `companion object` → `companion { }` block migration, not companion-synthesis logic; confirmed not applicable here beyond general awareness).

### Secondary (MEDIUM confidence)
None — no WebSearch or Context7 lookups were needed or performed; this phase is a pure internal refactor with no external library surface, identical in kind to Phase 115.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Exact function/block structure, all 11 helper groups' line ranges and dependencies: HIGH — verified by direct full-file read against current HEAD, not by trusting the audit's citations (though they turned out to match exactly).
- `emitSealed` dual-use hazard, DEDUP-03/04 shape-difference findings: HIGH — verified by reading every downstream use site of each local variable, side by side across both call sites of each duplicated block.
- Absence of a non-local-return hazard (unlike Phase 115): HIGH — verified by re-reading every `return` statement's full enclosing function body to confirm nothing follows it.
- Module dependency graph: HIGH — re-confirmed via fresh grep across every `build.gradle.kts`, identical to Phase 115's own finding.
- Test coverage mapping: MEDIUM — confirmed the relevant test files exist by name/grep; did not read every candidate fixture's exact assertions line-by-line (same caveat Phase 115 disclosed for its own equivalent section), so Open Question 2 remains genuinely open.

**Research date:** 2026-11-05
**Valid until:** Effectively indefinite for the structural findings (a point-in-time snapshot of an unchanging file, not a moving external dependency) — re-verify exact line numbers with a fresh read if any other phase or concurrent session touches `ClassDefMapping.kt` before this phase's plan is executed. The fresh test-count baseline above is valid only as of HEAD `f1b7fd8d`; re-measure before relying on it as a gate baseline.
