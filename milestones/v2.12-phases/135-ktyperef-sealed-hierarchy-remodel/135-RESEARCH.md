# Phase 135: KTypeRef Sealed-Hierarchy Remodel - Research

**Researched:** 2026-11-07
**Domain:** Kotlin data-modeling refactor (flat nullable-field tagged union → sealed hierarchy), zero-behavior-change, inside `kettle-model`'s shared IR type consumed by `kettle-mapper`, `kettle-tasty-emitter`, `kettle-metadata-frontend`, `kettle-compiler-plugin`, `kettle-testkit`, `kettle-consumer`.
**Confidence:** HIGH (every number below is a fresh `grep`/`Read` against the live tree on 2026-11-07, not carried from REQUIREMENTS.md's or Phase 125's framing)

## Summary

`KTypeRef` (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:40-141`) is **not** a smaller copy of pre-remodel `Scala3TypeRef`. It carries **11 constructor fields and exactly ONE `require()`** — not four. The single invariant is `isTypeParameterRef == (packageName == null)`. Every other field (`isNullable`, `isInterface`, `isValueClass`, `valueClassUnderlying`, `valueClassHasExtraSupertype`, `overridesPrimitiveGenericSupertypeMember`, `abbreviation`, `typeArguments`, `simpleName`) is **orthogonal** metadata with no cross-field `require()` tying it to `isTypeParameterRef` or to each other — and measurement shows at least one of them (`isNullable`) is genuinely exercised on a type-parameter ref today (`FBoundedMethodTypeParamNarrowingTest.kt:157`, `tp("R").copy(isNullable = true)`), so it cannot be moved into a "named-type-only" variant without an actual behavior change.

There is no "owner-qualified nested" variant on `KTypeRef` at all — unlike `Scala3TypeRef`, Kotlin's own type-reference shape at this IR layer has no nested/owner-qualified case; a nested Kotlin class is referenced by `packageName`/`simpleName` alone (the outer-class qualification lives on `KClassDecl`/`KSealedSubclass`, not on `KTypeRef`). There is also no alias-as-sibling-variant case — `abbreviation` is carried alongside the expanded reference, not as a replacement for it (confirmed by its own KDoc at `KotlinDecls.kt:144-148` and its exactly one real-world setter, `MetadataTypeMapperImpl.kt:256`). **The real structural split is binary: a package-rooted "named" reference vs. a package-less "type-parameter" reference.** This is a materially smaller and differently-shaped problem than the 4-variant `Scala3TypeRef` precedent, and copying that precedent's shape mechanically (2 or 4 full sibling `data class` subtypes each re-declaring every field) would be the wrong design here.

**Primary recommendation:** Do **not** mirror Phase 125's "sealed outer class with N full data-class siblings" shape literally. Instead, keep `KTypeRef` itself a single `data class` (so its 20+ existing single-field `.copy(...)` call sites across 3 modules — `kettle-mapper`, `kettle-metadata-frontend`, `kettle-compiler-plugin` — keep compiling with ZERO edits) and move only the one real invariant into a small nested `sealed interface Shape` member (`Named(packageName)` / `data object TypeParam`), with `packageName`/`isTypeParameterRef` becoming computed properties delegating to `shape`. This is the literal pattern the project's own `kotlin-invariant-sealed-hierarchy` skill names as the fallback when ".copy() is the only real blocker and most fields are shared": *"keep fields every variant shares as flat properties on the outer class, move only the variant-owned fields into a `shape = ...` sealed member."* Section "Proposed Design" below gives the exact shape, the companion compatibility factory, and why the alternative (a full Phase-125-style sealed outer class) is strictly worse here.

## Re-Verified Facts (fresh read, 2026-11-07)

### Live field shape (`KotlinDecls.kt:40-97`)

```kotlin
data class KTypeRef(
    val packageName: NonEmptyString?,
    val simpleName: NonEmptyString,
    val typeArguments: List<KTypeRef> = [],
    val isTypeParameterRef: Boolean = false,
    val isNullable: Boolean = false,
    val isInterface: Boolean = false,
    val isValueClass: Boolean = false,
    val valueClassUnderlying: KTypeRef? = null,
    val valueClassHasExtraSupertype: Boolean = false,
    val overridesPrimitiveGenericSupertypeMember: Boolean = false,
    val abbreviation: KTypeAbbreviation? = null,
) {
    init {
        require(isTypeParameterRef == (packageName == null)) {
            "a type-parameter ref must have an empty package and a named type must have one; got " +
                "packageName='$packageName', isTypeParameterRef=$isTypeParameterRef"
        }
    }
    val dottedName: NonEmptyString get() = qualifiedName(packageName, simpleName)
    override fun toString(): String = dottedName.toString() + /* type args suffix */
    companion { /* 12 constants (INT..ANY), typeParameter(), starProjectionSubstitute() */ }
}
```

**11 constructor fields, 1 `require()`.** No custom `equals`/`hashCode` (plain data-class defaults). `toString()` is hand-written, same shape as `Scala3TypeRef`'s.

**The one invariant, restated precisely:** `packageName == null` **iff** `isTypeParameterRef`. That is the entire cross-field constraint. Nothing else is checked at construction time.

### Every other field is orthogonal, not part of any tagged union

Measured by grepping every `.copy(` and every direct `KTypeRef(...)` construction that sets `isTypeParameterRef = true` (10 sites, listed below) and checking whether any of them also sets `isInterface`/`isValueClass`/`valueClassUnderlying`/`valueClassHasExtraSupertype`/`overridesPrimitiveGenericSupertypeMember`/`abbreviation`: **none do**. But one site **does** combine `isTypeParameterRef`-shaped values with `isNullable`:

- `FBoundedMethodTypeParamNarrowingTest.kt:157`: `tp("R").copy(isNullable = true)` — `tp(name)` returns `KTypeRef.typeParameter(NES(name))`, a type-parameter ref. **This is a real, currently-exercised type-parameter ref with `isNullable = true`.**
- `Scala3TypeMapping.kt:247`: `ref.isTypeParameterRef && ref.typeArguments.isNotEmpty()` — a refusal check in the mapper, and `NestedClassMappingTest.kt:267`'s comment confirms directly: *"`KTypeRef.typeParameter("A", ...)` with typeArguments is refused by `Scala3TypeMapping`"* — i.e. a type-parameter ref with **non-empty `typeArguments`** is a real, constructible (if mapper-refused) shape, not something the model itself forbids.

**Conclusion: `isNullable`, `typeArguments`, and `simpleName` are genuinely shared across both shapes and must stay on every variant/variant-independent. `isInterface`, `isValueClass`, `valueClassUnderlying`, `valueClassHasExtraSupertype`, `overridesPrimitiveGenericSupertypeMember`, and `abbreviation` are never observed combined with `isTypeParameterRef = true` today, but nothing in the model enforces that — they are "accidentally always false on a type-param ref in practice," not "structurally impossible on one."**

### `.copy(...)` sites — the blocker the `kotlin-invariant-sealed-hierarchy` skill says to measure first — are far more numerous and more spread out than `Scala3TypeRef`'s were

Grepped every `.copy(` whose argument names are one of `KTypeRef`'s 11 fields, across the whole repo, main and test, excluding `Scala3TypeRef`/`Scala3ClassDef`/`Scala3ObjectDef` receivers:

| Field copied | Sites | Modules | Main or test |
|---|---|---|---|
| `isNullable` | 6 | `kettle-mapper` (5), none elsewhere | test only |
| `valueClassHasExtraSupertype` | 4 | `kettle-mapper` (3), `kettle-tasty-emitter` (1) | test only |
| `overridesPrimitiveGenericSupertypeMember` | 4 | `kettle-metadata-frontend` (2, **main**), `kettle-compiler-plugin` (1, **main**), `kettle-metadata-frontend` (1 more, **main** — `MetadataClassExtractor.kt:321`) | **3 of 4 are MAIN source** |
| `abbreviation` | 1 | `kettle-metadata-frontend` (**main**, `MetadataTypeMapperImpl.kt:256`) | **main** |
| `simpleName` (on `KTypeRef`, via `NestedClassRouting.kt:89`'s rename helper) | 1 | `kettle-mapper` (**main**) | main |
| `typeArguments` | 1 | `kettle-mapper` (**main**, `NestedClassRouting.kt:102`) | main |

**This is the decisive measurement.** Phase 125's `Scala3TypeRef` had exactly ONE field (`typeArguments`) individually `.copy()`'d, in 5 sites, all in 2 modules. `KTypeRef` has SIX different fields individually `.copy()`'d, in 17 sites, across **3 modules whose main source directly calls `.copy()`** (`kettle-mapper`, `kettle-metadata-frontend`, `kettle-compiler-plugin`). If `KTypeRef` became a sealed outer class with full data-class siblings (no shared generic `.copy()`), **every one of these 17 sites would need a dedicated `withX(...)` replacement function** (`withNullable`, `withValueClassHasExtraSupertype`, `withOverridesPrimitiveGenericSupertypeMember`, `withAbbreviation`, `withSimpleName`, `withTypeArguments` — six helpers, not one), and each of the six would need a defined (and disclosed) behavior for the `TypeParam` branch even though real callers never invoke most of them there. That is a strictly worse, higher-risk design than keeping `KTypeRef` a single `data class` with a nested `Shape`.

### Construction-site blast radius (every flat `KTypeRef(...)` call, by module)

`grep -c "KTypeRef("` (direct construction only, not `.typeParameter()`/`.ANY`/etc. companion references): **314 occurrences across the repo.**

| Module | Main files | Test files | Notes |
|---|---|---|---|
| `kettle-model` | 1 (`KotlinDecls.kt` — the type's own companion: 12 constants + `typeParameter()` + `starProjectionSubstitute()`) | 3 (`KTypeRefTest.kt`, `KotlinDeclsTest.kt`, + 1 more) | |
| `kettle-mapper` | 0 direct flat constructions in main (but 5 main files reference `KTypeRef` via `.typeParameter()`/field reads — see below) | 35 files, the heaviest consumer | Test fixtures build `KModule`/`KClassDecl` trees by hand |
| `kettle-metadata-frontend` | 2 (`MetadataClassExtractor.kt`, `MetadataTypeMapperImpl.kt`) | 7 | Real extraction path — this is a producer, not just a consumer |
| `kettle-compiler-plugin` | 1 (`IrModuleExtractor.kt` — the OTHER real producer, from Kotlin IR) | 7 | |
| `kettle-tasty-emitter` | **0** — confirmed zero direct `KTypeRef` references anywhere in main source | 5 | Tasty emitter operates on `Scala3TypeRef` (the mapped output), never `KTypeRef` directly; its tests build `KModule` input fixtures |
| `kettle-testkit` | 0 | 1 (`ToyKModule.kt`, via `.typeParameter()`) | |
| `kettle-consumer` | 0 | 1 | |
| `kettle-util`, `kettle-consumer-support`, `kettle-gradle-plugin`, `kettle-runtime`, `kettle-coroutines-runtime` | 0 | 0 | Confirmed zero `KTypeRef` references anywhere |

Total raw `KTypeRef` token occurrences repo-wide (any form: construction, field read, `.typeParameter()`, `.ANY`, etc.): **1134**, across **~61 files**.

**`KTypeRef` is produced in TWO independent real extraction paths** — `IrModuleExtractor.kt` (Kotlin IR, kotlinc compiler-plugin path) and `MetadataClassExtractor.kt`/`MetadataTypeMapperImpl.kt` (`.kotlin_metadata` annotation path, kettle-metadata-frontend). Both must keep compiling and both are genuine **producers**, not just consumers — this is unlike `Scala3TypeRef`, which has exactly one producer (`kettle-mapper`). Any flat-construction compatibility factory must serve both producers' call shapes identically.

### Don't conflate: `KTypeRef` vs `Scala3TypeRef`

Confirmed by grep: **zero shared construction/read sites.** Every `.copy(` hit above was individually read to confirm its receiver's declared type. The two `NestedClassRouting.kt` `.copy(typeArguments = ...)` hits that Phase 125's own research flagged as "KTypeRef, not Scala3TypeRef, do not touch" are exactly the two sites this phase DOES need to touch (`:89` simpleName-rename, `:102` typeArguments-reset) — both are safe under the proposed design because `KTypeRef` keeps a generic `.copy()`.

### `KotlinDecls.kt`'s foreign-dirty status (re-checked 2026-11-07)

`git status --short` shows **6 tracked modifications + 2 untracked dirs**, none of which touch `kettle-model` at all:
```
M kettle-tasty-emitter/.../classfile/CompanionFieldRuntimeBacking.kt
M kettle-tasty-emitter/.../classfile/JvmDescriptors.kt
M kettle-tasty-emitter/.../classfile/RuntimeBackingSpecBuilders.kt
M kettle-tasty-emitter/src/test/.../VarargOverloadDisambiguationTest.kt
M kettle-util/.../Catching.kt
M kettle-util/.../Nullable.kt
?? .metals/
?? .openidea/
```
Every one of these 6 files was individually grepped for `KTypeRef`: **zero matches in any of them.** `KotlinDecls.kt` itself is **not** in `git status` output — it is clean. The standing constraint ("never touch these 6 files + 2 dirs") is confirmed compatible with this phase's scope: `kettle-model` is unrelated to the concurrent WIP zone, and `kettle-tasty-emitter`'s main source has zero `KTypeRef` dependency anyway, so even its WIP files in that module could never have collided with this phase's work.

## Proposed Design

Reject a literal copy of Phase 125's "sealed outer class, N full data-class siblings, abstract `get()`-overridden properties on the base" shape. It solves a problem `KTypeRef` doesn't have (4 variants, 4 invariants, fields genuinely owned by one variant) and creates one `KTypeRef` doesn't need to have (6 different `withX` helpers for fields that are shared, not variant-owned).

**Recommended shape** — keep `KTypeRef` a `data class`; move only the real invariant into a nested sealed `Shape`:

```kotlin
data class KTypeRef(
    val shape: Shape,
    val simpleName: NonEmptyString,
    val typeArguments: List<KTypeRef> = [],
    val isNullable: Boolean = false,
    val isInterface: Boolean = false,
    val isValueClass: Boolean = false,
    val valueClassUnderlying: KTypeRef? = null,
    val valueClassHasExtraSupertype: Boolean = false,
    val overridesPrimitiveGenericSupertypeMember: Boolean = false,
    val abbreviation: KTypeAbbreviation? = null,
) {
    /** Exactly one of: a package-rooted named type, or a package-less type-parameter reference. */
    sealed interface Shape
    data class Named(val packageName: NonEmptyString) : Shape
    data object TypeParam : Shape

    val packageName: NonEmptyString? get() = (shape as? Named)?.packageName
    val isTypeParameterRef: Boolean get() = shape is TypeParam

    val dottedName: NonEmptyString get() = qualifiedName(packageName, simpleName)   // unchanged body
    override fun toString(): String = /* unchanged body — still ONE data class, ONE generated/overridden toString */

    companion {
        // unchanged constants (INT, LONG, ..., ANY) now built as KTypeRef(Named(kotlinPkg), NES("Int")), etc.

        /** Compatibility bridge for the ~300+ existing flat-shape call sites across every module
         *  (kettle-mapper, kettle-metadata-frontend, kettle-compiler-plugin, tests). Re-validates the
         *  one invariant, verbatim wording, then picks the Shape. */
        operator fun invoke(
            packageName: NonEmptyString?,
            simpleName: NonEmptyString,
            typeArguments: List<KTypeRef> = [],
            isTypeParameterRef: Boolean = false,
            isNullable: Boolean = false,
            isInterface: Boolean = false,
            isValueClass: Boolean = false,
            valueClassUnderlying: KTypeRef? = null,
            valueClassHasExtraSupertype: Boolean = false,
            overridesPrimitiveGenericSupertypeMember: Boolean = false,
            abbreviation: KTypeAbbreviation? = null,
        ): KTypeRef {
            require(isTypeParameterRef == (packageName == null)) { /* exact R1 message, verbatim */ }
            val shape = if (isTypeParameterRef) TypeParam else Named(checkNotNull(packageName) { "unreachable" })
            return KTypeRef(shape, simpleName, typeArguments, isNullable, isInterface, isValueClass,
                valueClassUnderlying, valueClassHasExtraSupertype, overridesPrimitiveGenericSupertypeMember, abbreviation)
        }

        fun typeParameter(name: NonEmptyString): KTypeRef = KTypeRef(TypeParam, name)
        // starProjectionSubstitute unchanged in signature/behavior, builds via the same invoke/primary ctor
    }
}
```

**Why this exact shape wins over a full Phase-125-style sealed class, measured against this phase's own data:**

1. **Zero migration for all 17 non-`packageName`/`isTypeParameterRef` `.copy()` sites** (the `isNullable`/`valueClassHasExtraSupertype`/`overridesPrimitiveGenericSupertypeMember`/`abbreviation`/`simpleName`/`typeArguments` ones) across `kettle-mapper`, `kettle-metadata-frontend`, `kettle-compiler-plugin` — `.copy()` is still the data class's own generated function. This is the single biggest risk-reduction versus mirroring Phase 125's shape literally.
2. **No `final override fun toString()` requirement** — `KTypeRef` is still exactly one class, so there is only ever one generated-or-overridden `toString()`. Phase 125 needed `final override` only because `Scala3TypeRef` became N separate `data class` siblings that would otherwise each generate their own. That whole category of risk does not exist here.
3. **No "which fields live on which variant" design problem** — every field except `packageName`/`isTypeParameterRef` is unconditionally shared, exactly matching measured reality (only one real cross-field relationship exists).
4. **The one real invariant (`isTypeParameterRef == (packageName == null)`) still becomes structurally impossible to violate** via the primary constructor — `Shape.Named` cannot exist without a package, `Shape.TypeParam` cannot carry one — satisfying the literal "sealed hierarchy, no cross-field `require()` on the main construction path" goal, with the one `require()` surviving only in the compatibility bridge exactly as Phase 125's own factory does.
5. Matches the project's own `kotlin-invariant-sealed-hierarchy` skill's documented fallback almost word for word: *"keep fields every variant shares as flat properties on the outer class, move only the variant-owned fields into a `shape = ...` sealed member, and migrate constructor calls mechanically."*

**Alternative considered and rejected:** a full `sealed class KTypeRef` with `Named`/`TypeParam` (or more) as top-level `data class` siblings, each re-declaring all 11 fields (mirroring Phase 125 literally). Rejected because: it forces 6 new `withX` helper functions (one per field that gets individually `.copy()`'d today) instead of 0; it forces a `final override toString()` guard that doesn't otherwise matter here; and it still has no actual benefit over the `Shape`-nested design, since every field besides `packageName` is shared, not variant-owned. If the planner's own interpretation of "the same sealed-hierarchy remodel" in REQUIREMENTS.md INVARIANT-06 is read as requiring the outer type itself to be `sealed class KTypeRef` (not merely containing a sealed member), this alternative is the fallback — but it should be chosen only after confirming with the user/ROADMAP that the nested-`Shape` design (which is still unambiguously "a sealed hierarchy," just scoped to the one real variant axis) does not satisfy the requirement's intent.

**Even simpler alternative, explicitly NOT recommended without confirming intent:** delete the stored `isTypeParameterRef` field entirely and make it `get() = packageName == null` with no sealed type introduced at all. This also eliminates the one `require()` and is less code than the `Shape` design, but it does not produce "a sealed hierarchy" in any sense — it directly conflicts with the phase's own title and REQUIREMENTS.md's explicit ask to reuse "the pattern... validated on the larger type." Noted here only so the planner doesn't independently arrive at it and mistake it for satisfying the requirement.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Preserving ~314 existing flat `KTypeRef(packageName=..., isTypeParameterRef=...)` construction call sites while removing the cross-field `require()` from the primary constructor | A sed/codemod rewrite of every call site | The companion `operator fun invoke(...)` compatibility bridge (shown above), exactly Phase 125's pattern | Same reasoning Phase 125 used: the compiler, not a regex, decides which `Shape` a given flat input maps to; zero risk of mis-converting one of 300+ sites |
| Replacing 17 single-field `.copy(...)` call sites across 3 modules if a full sealed-sibling design were chosen anyway | 6 separate bespoke `withX` functions, each re-deriving "what happens on the TypeParam branch" | Keep `KTypeRef` a single `data class` (the recommended design) so `.copy()` stays generic and none of these 17 sites need any change | The `withX`-per-field approach is exactly the complexity Phase 125 avoided by only ever needing ONE such helper (`withTypeArguments`) for ONE field; `KTypeRef` would need six, which is a sign the design is wrong, not that the pattern needs six helpers |

## Common Pitfalls

### Pitfall 1: Assuming `isNullable`/`typeArguments` are "named-type-only" fields and moving them off a shared base
**What goes wrong:** Designing a `TypeParam` variant with no `isNullable` or no `typeArguments` parameter, assuming a bare type-parameter reference is never nullable and never has arguments.
**Why it happens:** It is true in the overwhelming majority of real call sites, and matches intuition ("a type parameter has no arguments, how could it be nullable independently of its bound").
**How to avoid:** `FBoundedMethodTypeParamNarrowingTest.kt:157` and the `Scala3TypeMapping.kt:247`/`NestedClassMappingTest.kt:267` refusal path both prove the model allows (and the mapper has dedicated refusal logic for) a type-parameter ref with `isNullable = true` or non-empty `typeArguments`. Keep both fields shared across every shape, exactly as the measured evidence requires.
**Warning signs:** `FBoundedMethodTypeParamNarrowingTest` fails to compile or changes behavior; `Scala3TypeMapping.kt:247`'s refusal check becomes unreachable or uncompilable.

### Pitfall 2: Treating `KTypeRef` as having an owner-qualified "Nested" variant because `Scala3TypeRef` has one
**What goes wrong:** Importing `Scala3TypeRef`'s 4-variant vocabulary (`TopLevel`/`TypeParam`/`Nested`/`Alias`) onto `KTypeRef` by name, inventing a `Nested` variant that does not correspond to any real field.
**Why it happens:** Priming from the precedent phase's design.
**How to avoid:** `KTypeRef` has no `owner` field and never did. A nested Kotlin class's qualification is `packageName`/`simpleName` of the OUTER facade or simply absent at this layer — re-read `KotlinDecls.kt` fresh; do not assume field-for-field correspondence with `Scala3TypeRef`.
**Warning signs:** Introducing a field on `KTypeRef` that doesn't exist today, which would not be "zero behavior change."

### Pitfall 3: Missing the 3 main-source `.copy()` sites outside `kettle-mapper`
**What goes wrong:** Scoping the call-site survey to `kettle-mapper`/`kettle-model`/`kettle-tasty-emitter` (Phase 125's module set) and missing that `kettle-metadata-frontend` and `kettle-compiler-plugin` each have real **main-source** `.copy()` calls on `KTypeRef` (`overridesPrimitiveGenericSupertypeMember`, `abbreviation`).
**Why it happens:** Those two modules had zero `Scala3TypeRef` involvement in Phase 125, so a researcher/planner primed by that phase might not think to check them for `KTypeRef`.
**How to avoid:** Re-run the per-field `.copy(` grep from this document fresh before planning/executing; do not reuse Phase 125's module list.
**Warning signs:** `kettle-metadata-frontend:compileKotlin` or `kettle-compiler-plugin:compileKotlin` failing after the remodel lands, with neither module in the plan's declared file list.

### Pitfall 4: Forgetting `KTypeRef` has TWO real producers
**What goes wrong:** Verifying only `kettle-mapper`'s/`kettle-model`'s tests green and assuming the remodel is safe, because `Scala3TypeRef` had exactly one producer module.
**Why it happens:** Precedent bias again.
**How to avoid:** Both `IrModuleExtractor.kt` (kettle-compiler-plugin, from Kotlin IR) and `MetadataClassExtractor.kt`/`MetadataTypeMapperImpl.kt` (kettle-metadata-frontend, from `.kotlin_metadata`) construct `KTypeRef` from two independently-derived real inputs. Both need their own full test re-run, not just a compile-only check.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 (Jupiter), via `libs.junit.jupiter`/`libs.junit.platform.launcher` in each module's `build.gradle.kts` |
| Config file | per-module `build.gradle.kts`; no root-level JUnit config |
| Quick run command | `./gradlew :kettle-model:test --tests "dev.kettle.model.intermediate.KTypeRefTest" --tests "dev.kettle.model.intermediate.KotlinDeclsTest"` |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test --rerun --continue --no-build-cache` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| INVARIANT-06 | `KTypeRef`'s one `require()` replaced by a structurally-impossible `Shape`; zero behavior change | unit | `./gradlew :kettle-model:test --tests "dev.kettle.model.intermediate.KTypeRefTest" --tests "dev.kettle.model.intermediate.KotlinDeclsTest"` | ✅ both exist |
| INVARIANT-06 | Both real producers (`IrModuleExtractor`, `MetadataClassExtractor`/`MetadataTypeMapperImpl`) and the mapper/emitter consumers keep compiling and passing, identical pass counts | integration (full-module) | per-module full suite above | ✅ all 5 touched modules already have test suites |

### Sampling Rate
- **Per task commit:** the quick run above, plus a targeted `.copy(`-site module's own test class (e.g. `:kettle-metadata-frontend:test --tests '*MetadataClassExtraction*'` after touching `MetadataClassExtractor.kt`)
- **Per wave merge:** full suite for `kettle-model`, `kettle-mapper`, `kettle-metadata-frontend`, `kettle-compiler-plugin`, `kettle-tasty-emitter`
- **Phase gate:** two-worktree before/after protocol (Phase 124/125 precedent), full suite green, before `/gsd:verify-work`

### Wave 0 Gaps
None — `KTypeRefTest.kt`, `KotlinDeclsTest.kt`, and the full test suites of every touched module already cover every construction/read path this phase affects.

## Which modules need their own before/after test re-run

Re-measured fresh (per `kettle-measurement-first-planning`), not assumed from Phase 125/129's precedent list:

| Module | Why | Protocol |
|---|---|---|
| `kettle-model` | Owns the type; `KTypeRefTest.kt`, `KotlinDeclsTest.kt` directly exercise it | Full test re-run, per-testcase diff |
| `kettle-mapper` | 35 test files + at least 2 main-source `.copy()`/dispatch sites (`FunctionMapping.kt`, `Scala3TypeMapping.kt`, `NestedClassRouting.kt`, `CompanionSynthesis.kt`) | Full test re-run, per-testcase diff |
| `kettle-metadata-frontend` | A real PRODUCER (`MetadataClassExtractor.kt`, `MetadataTypeMapperImpl.kt`) with 3 main-source `.copy()` sites | Full test re-run, per-testcase diff |
| `kettle-compiler-plugin` | The OTHER real producer (`IrModuleExtractor.kt`), 1 main-source `.copy()` site | Full test re-run, per-testcase diff |
| `kettle-tasty-emitter` | Zero main-source `KTypeRef` dependency, but 5 test files construct `KModule` input fixtures using it | Full test re-run anyway (test-source dependency), not compile-only |
| `kettle-testkit` | 1 test file (`ToyKModule.kt`) uses `KTypeRef.typeParameter(...)` | Compile-only unless its own test suite is part of the gate already |
| `kettle-consumer` | 1 test file references `KTypeRef` | Compile-only |
| `kettle-util`, `kettle-consumer-support`, `kettle-gradle-plugin`, `kettle-runtime`, `kettle-coroutines-runtime` | Confirmed zero `KTypeRef` references | Compile-only, or skip entirely if not in the module's dependency chain on `kettle-model` |

Before running: re-confirm `git status --short` is still exactly the 6 files + 2 dirs disclosed in this phase's standing constraint, and that none of them has grown a `KTypeRef` reference since this research was written (it is a live, shared worktree).

## Open Questions

1. **Does REQUIREMENTS.md's "gets the same sealed-hierarchy remodel" mandate the outer type itself be `sealed class KTypeRef`, or is a nested `sealed interface Shape` member (this document's recommendation) an acceptable reading of "sealed-hierarchy remodel"?**
   - What we know: `Shape` is unambiguously a sealed type encoding the one real invariant structurally; the outer `KTypeRef` stays a `data class`.
   - What's unclear: Whether the milestone's intent (validated once on the "larger type," now applied to "the smaller one") expects textual/structural mirroring of Phase 125's exact shape, or just the same underlying principle ("stop using `require()` to cross-check a nullable field against a boolean flag").
   - Recommendation: Default to the `Shape`-nested design given its measured, large risk/complexity reduction (0 vs. 6 new `withX` helpers, 3 main-source modules spared from touch). Flag this choice explicitly in the plan's `<decisions>` block the way Phase 125 did for its own criterion-5 tension, so it is a disclosed decision, not a silent deviation.

2. **Should the 3 modules with main-source `.copy()` sites on fields unrelated to the invariant (`kettle-metadata-frontend`, `kettle-compiler-plugin`) be touched at all by this phase?**
   - What we know: under the recommended `Shape` design, they need ZERO edits — `.copy(overridesPrimitiveGenericSupertypeMember = true)` etc. keep compiling unchanged.
   - What's unclear: whether the planner wants to use this phase as an opportunity to also look at these sites for unrelated cleanup (out of scope per REQUIREMENTS.md's own "narrow to the literal requirement" note and the Out-of-Scope table's INVARIANT-06 row).
   - Recommendation: Touch nothing in those two modules beyond what's needed to keep them green; REQUIREMENTS.md's Out-of-Scope table already warns against absorbing newly-surfaced siblings into this phase.

## Sources

### Primary (HIGH confidence — all re-measured live on 2026-11-07)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (full file read)
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt` (full file read)
- `.planning/phases/125-scala3typeref-sealed-hierarchy-remodel/125-RESEARCH.md`, `125-02-PLAN.md`, `125-02-SUMMARY.md`, `125-04-SUMMARY.md`, `deferred-items.md` (full reads — the validated precedent and its actual-as-executed design, which differs from its own research draft)
- `.claude/skills/kotlin-invariant-sealed-hierarchy/SKILL.md`, `.claude/skills/kettle-derivation-model-rules/SKILL.md` (full reads)
- `.planning/REQUIREMENTS.md` (full read, INVARIANT-06 and its Out-of-Scope row)
- Repo-wide `grep` for `KTypeRef(`, `KTypeRef\.typeParameter(`, `\.copy(` against each of the 11 field names, `isTypeParameterRef = true`, across every module's `src/main` and `src/test` — run and cross-checked multiple times in this session
- `git status --short`, individually re-grepped against each of the 6 disclosed foreign-dirty files for `KTypeRef`
- `settings.gradle.kts`, `grep -rl kettle-model --include=build.gradle.kts` (module dependency graph)

### Secondary (MEDIUM confidence)
- None used — pure internal-codebase refactor, no external library/API claims.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Current field shape / 1 require / orthogonal-field evidence: HIGH — every claim is a fresh grep/read, cross-checked against actual call sites (not just field declarations).
- `.copy()` site census (17 sites, 6 fields, 3 modules): HIGH — individually grepped per field name and spot-read to confirm receiver type.
- Proposed `Shape`-nested design: HIGH confidence it satisfies "zero behavior change" and "sealed hierarchy" as measured; MEDIUM confidence on whether it satisfies the REQUIREMENTS.md author's unstated intent for how literally to mirror Phase 125 (see Open Question 1) — this is a planning/scope decision, not a technical unknown.
- Module dependency/test-scope table: HIGH — derived from direct grep of `KTypeRef` references per module's `src/main`/`src/test`, not from Phase 125/129's precedent list.

**Research date:** 2026-11-07
**Valid until:** Re-verify `git status --short` and the `.copy()`/construction-site grep immediately before planning/executing — this is an actively-shared worktree; even a same-day gap could shift both.
