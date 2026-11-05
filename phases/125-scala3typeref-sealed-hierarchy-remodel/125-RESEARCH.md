# Phase 125: Scala3TypeRef Sealed-Hierarchy Remodel - Research

**Researched:** 2026-11-05
**Domain:** Kotlin data-modeling refactor (flat nullable-field data class → sealed hierarchy), zero-behavior-change, inside `kettle-model`'s shared IR type consumed by `kettle-mapper` and `kettle-tasty-emitter`.
**Confidence:** HIGH (every claim below is a fresh `grep`/`Read` against the live tree on 2026-11-05, not a citation carried from the ROADMAP/REQUIREMENTS text)

## Summary

`Scala3TypeRef` (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:41-70`, not `:37-66` as cited) is a 7-field flat `data class` with 4 `require()`s in its `init {}`. Live measurement shows the "3-4 variants" the ROADMAP describes are really **3 mutually exclusive structural shapes** (top-level package-rooted, type-parameter, owner-qualified nested) plus **alias**, which is NOT mutually exclusive with top-level — the current invariants force an alias reference to also be package-rooted. The cleanest sealed design that still satisfies the ROADMAP's literal "one subtype per variant" wording treats alias as its own 4th sibling variant (duplicating `packageName`), which this document recommends.

The single most important finding is **a direct conflict between two of the phase's own success criteria**: criterion 5 demands zero touches under `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{classfile,asm}/`, but that directory contains **two files with real, load-bearing `Scala3TypeRef` dependencies** — `RuntimeBackingSpecBuilders.kt` (3 construction sites) and `JvmDescriptors.kt` (1 nullable-field read) — both of which will fail to compile against a naively-designed sealed hierarchy. Section "Critical Tension" below gives a measured, concrete design (nullable abstract accessors on the sealed base + a companion compatibility factory) that resolves this without touching either file, and without touching 4 more foreign-dirty test files under that same directory tree that also construct `Scala3TypeRef`.

**Primary recommendation:** Make `Scala3TypeRef` a `sealed class` with 4 data-class subtypes (`TopLevel`, `TypeParam`, `Nested`, `Alias`), each declaring/overriding `packageName`/`owner`/`isTypeParamRef`/`aliasExpansion`/`aliasModule` as covariant overrides of **nullable/false-defaulted abstract members declared on the sealed base itself** (not removed from the base — only removed from being independently *settable*), plus a companion `operator fun invoke(...)` matching the exact old flat 7-parameter signature. This is the one design that satisfies every one of the 5 ROADMAP success criteria simultaneously, including the two in tension, and that leaves literally byte-identical `git diff` output for every file this phase must not touch.

## Re-Verified Facts (fresh read, not trusting cited line numbers)

### Live field shape (Scala3Tree.kt:41-70)

```kotlin
data class Scala3TypeRef(
    val packageName: NonEmptyString?,
    val simpleName: NonEmptyString,
    val typeArguments: List<Scala3TypeRef> = [],
    val isTypeParamRef: Boolean = false,
    val owner: Scala3TypeRef? = null,
    val aliasExpansion: Scala3TypeRef? = null,
    val aliasModule: String? = null,
) {
    init {
        require(!(isTypeParamRef && owner != null)) { /* R1 */ }
        require(packageName == null == (isTypeParamRef || owner != null)) { /* R2 */ }
        require(aliasExpansion == null || (!isTypeParamRef && owner == null)) { /* R3 */ }
        require(aliasModule == null || aliasExpansion != null) { /* R4 */ }
    }
    val dottedName: NonEmptyString get() = ...
    val isNested: Boolean get() = owner != null
    val isApplied: Boolean get() = typeArguments.isNotEmpty()
    val isScalaArray: Boolean get() = packageName == scalaPkg && simpleName == NES("Array")
    override fun toString(): String = ...  // custom, not reflection-based
    companion { /* 18 vals + 5 helper functions, all construct via the primary constructor */ }
}
```

No custom `equals`/`hashCode` — plain data-class defaults. No `@Serializable`/kotlinx.serialization annotation anywhere on the type (confirmed by grep). `toString()` is hand-written (`dottedName` + bracketed type args), not reflection/ordinal-based.

**R1-R4, restated precisely from the live code (not the ROADMAP's paraphrase):**
- R1: a type-parameter ref cannot carry an `owner`.
- R2: `packageName == null` **iff** (`isTypeParamRef` **or** `owner != null`) — i.e. exactly the type-param and nested shapes have no package; everything else (plain top-level, and therefore alias too, since alias requires `!isTypeParamRef && owner==null`) must have one.
- R3: `aliasExpansion != null` implies **not** type-param and **not** owner-qualified — by R2, this means an alias reference is always package-rooted. **Alias is additive to top-level, not a 4th mutually-exclusive sibling, under the current invariants.**
- R4: `aliasModule` requires `aliasExpansion` to be set.

**Only R1 has a dedicated unit test** (`Scala3TreeTest.kt:225-230`, "a type-param ref cannot also be owner-qualified"). R2, R3, R4 have **zero** dedicated tests today — grepped every `assertThrows(IllegalArgumentException...)` block in `Scala3TreeTest.kt`, `JvmDescriptorsTest.kt`; only R1's combination is exercised. This means removing R2-R4 has no existing RED-test safety net; the sealed hierarchy's compile-time impossibility is the *only* regression guard for those three, which is itself a strict improvement (a construction that violates them won't compile, vs. today where it compiles and throws at runtime only if exercised).

### The 5 `!!` sites — confirmed STALE line citation

Live `grep -n "packageName!!"` in `Scala3TreePickler.kt` on 2026-11-05: **lines 1294, 1299, 1308, 1386, 1631** — not `1311,1316,1325,1403,1643` as ROADMAP/REQUIREMENTS cite. All 5 are `names.qualified(ref.packageName!!)` / `names.qualified(owner.packageName!!)` inside `typeRef()` (1294, 1299, 1308) and `ownerModuleTypeRef()` (1386, 1631 — this function is called from two places, `ownerReference` and recursively from itself, which is why the same source line pattern appears twice total across the file; re-grep after any edit, line numbers will move again).

### Every other nullable-pattern read site that encodes variant logic without `!!`

These are NOT in the ROADMAP's "5 sites" count but structurally encode the same discrimination and must become exhaustive `when` arms for the refactor to be coherent (though, per the "Critical Tension" section, most can also be left untouched if the base class keeps nullable abstract accessors):

| File:Line | Pattern | What it means |
|---|---|---|
| `Scala3TreePickler.kt:1273-1274` | `val refOwner = ref.owner; if (refOwner != null)` | dispatch to the nested/owner-qualified branch |
| `Scala3TreePickler.kt:1284` | `if (ref.aliasExpansion != null)` | dispatch to the alias branch |
| `Scala3TreePickler.kt:1303` | `if (!ref.isTypeParamRef)` | dispatch to the plain top-level branch (the final `else` is type-param) |
| `Scala3TreePickler.kt:1144` | `!ref.isTypeParamRef && ref.packageName == owner.packageName && ... && ref.owner == owner.owner` (`namesOwnerClass`) | **Hazard**: `ref.owner` here is compared against a `Scala3ClassDef`'s own (separate, differently-invariant) `owner` field — see "Don't conflate" below. Also: today an **Alias** ref can satisfy this check (R3 doesn't exclude it from `namesOwnerClass`'s "else" path) — an exhaustive rewrite must keep `TopLevel` and `Alias` on the same branch here, not special-case `Alias` to `false`, or behavior silently changes. |
| `Scala3TreePickler.kt:1259` | `if (ref.isTypeParamRef) identTpt(...) else typeRef(...)` | top-level dispatcher |
| `Scala3TreePickler.kt:1317` | `if (enclosing.owner != null)` | `enclosing: Scala3ClassDef`, not `Scala3TypeRef` — **not in scope**, see below |
| `Scala3TreePickler.kt:1400` | `!(ref.isTypeParamRef && ref.typeArguments.isNotEmpty())` (`requireSupportedReference`) | orthogonal require, stays (not one of R1-R4; it's a legitimate cross-field guard per the skill's own carve-out) |
| `JvmErasure.kt:60-63,87-122` | `ref.aliasExpansion != null`, `ref.owner != null`, `ref.isTypeParamRef`, `ref.packageName == null` (two `DeepRecursiveFunction` `when{}` chains: `internalNameOf`, `descriptorOf`) | kettle-model's own erasure table — **not under the off-limits directory**, free to migrate to exhaustive `when` |
| `JvmDescriptors.kt:103` (kettle-tasty-emitter, **under `classfile/`, off-limits**) | `ref.packageName == NES("scala")` | a nullable-field equality read with no `!!` — **must keep compiling without edits**, see "Critical Tension" |

### `.copy(typeArguments = ...)` — the blocker the `kotlin-invariant-sealed-hierarchy` skill asks to measure first

Grepped `.copy(` in every one of the 45 files that construct `Scala3TypeRef`. Exactly **5 sites**, all doing the identical operation (reset/replace `typeArguments`, keep everything else):

- `Scala3TreePickler.kt:1164, 1350, 1571` — `ref.copy(typeArguments = [])`
- `JvmErasure.kt:112` — `ref.copy(typeArguments = [])`
- `Scala3TreePicklerTest.kt:1051` (test) — `Scala3TypeRef.typeParam(NES("T")).copy(typeArguments = [Scala3TypeRef.ANY])`

No other `.copy(` call in the repo touches `owner`, `isTypeParamRef`, `packageName`, `aliasExpansion`, or `aliasModule` on a `Scala3TypeRef` instance (every other `.copy(` hit in the 45 files operates on `Scala3ClassDef`, `Scala3ObjectDef`, `Scala3DefDef`, `KTypeRef`, `Picked`, `RuntimeBackingSpec`, or test-local types — confirmed by reading each hit's receiver). This is a small, uniform, 5-site blast radius — trivially solved by one `withTypeArguments(args: List<Scala3TypeRef>): Scala3TypeRef = when (this) { is TopLevel -> copy(typeArguments = args); ... }` extension, OR (see below) made moot entirely by keeping `typeArguments` a flat property on the sealed base.

### Construction-site blast radius (every `Scala3TypeRef(...)` call)

`grep -c "Scala3TypeRef("` across the repo: **313 occurrences in 45 files**. By module:

| Module | Main files | Test files | Notes |
|---|---|---|---|
| `kettle-model` | 1 (`Scala3Tree.kt`, 39 — the type's own companion constants/helpers) | 2 (`Scala3TreeTest.kt` 14, `JvmErasureTest.kt` 2) | |
| `kettle-mapper` | 4 (`Scala3TypeMapping.kt` 24, `ClassDefMapping.kt` 1, `CompanionSynthesis.kt` 6, `NestedClassRouting.kt` 3) | 12 files, ~70 occurrences | |
| `kettle-tasty-emitter` | 2 (`Scala3TreePickler.kt` 6, `RuntimeBackingSpecBuilders.kt` 3 — **off-limits directory**) | 27 files, ~170 occurrences (`JvmDescriptorsTest.kt` 32, `RuntimeBackingSpecTest.kt` 31, `Scala3TreePicklerTest.kt` 23 are the heaviest) | |
| `kettle-metadata-frontend` | 0 | 0 | confirmed zero `Scala3TypeRef` references anywhere in this module |
| `kettle-consumer` | 0 | 0 | confirmed zero `Scala3TypeRef` references anywhere in this module |

**Every one of these 313 call sites uses the OLD flat 2-7-argument signature.** None use named-arg-only forms that would be impossible to route through a single compatibility factory — spot-checked a sample across mapper/pickler/tests; all pass `packageName` and `simpleName` positionally or by name, with `owner=`/`isTypeParamRef=`/`typeArguments=`/`aliasExpansion=`/`aliasModule=` as named optional args exactly matching today's defaults.

### Alias usage — rare, confirms the "additive to top-level" reading

Only 3 main-source construction sites set `aliasExpansion`/`aliasModule` (`Scala3TypeMapping.kt:374-375`, plus the two companion constants that never set it) and 2 read sites (`Scala3TreePickler.kt:1284-1285`, `JvmErasure.kt:60,87-88`). Test coverage: `PlatformTypeAliasMappingTest.kt`, `GenericTypeAliasShapeAcceptanceTest.kt`, `JvmDescriptorsTest.kt:453`, `JvmErasureTest.kt:36`. Small, well-isolated blast radius regardless of whether Alias becomes its own sealed variant or an optional field nested inside `TopLevel`.

## Critical Tension: Success Criterion 1/2 vs. Success Criterion 5 (measured, not hypothesized)

**Criterion 5** says `git diff` must show zero touches under `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{classfile,asm}/`. That directory is the live, uncommitted, concurrent ASM-wrapper-migration session's own territory (confirmed: 19 of the ~23 foreign-dirty files under `kettle-tasty-emitter` sit exactly there).

**But two files in exactly that off-limits subtree have real `Scala3TypeRef` dependencies that a naive sealed-hierarchy rewrite breaks:**

1. `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` — **currently foreign-dirty** — constructs `Scala3TypeRef` 3 times with the old flat signature: `Scala3TypeRef(objectDef.packageName, objectDef.simpleName)` (line 498, plain top-level), `Scala3TypeRef(null, nested.simpleName, owner = ownerRef)` (line 500, nested), `Scala3TypeRef(null, cls.simpleName, owner = requireNotNull(cls.owner))` (line 569, nested). It also reads `Scala3TypeRef.OBJECT`/`.UNIT` (companion constants — unaffected regardless of design).
2. `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` — **currently clean** (not foreign-dirty) — reads `ref.packageName == NES("scala")` at line 103 with no `!!`. If `packageName` stops being a property directly readable on a `Scala3TypeRef`-typed parameter, this line fails to compile.

Additionally (not covered by criterion 5's literal `src/main/kotlin` wording, but covered by the broader foreign-dirty hazard disclosed in the task prompt), 2 **test** files under that same tree are both foreign-dirty **and** construct `Scala3TypeRef` with the old flat signature: `DirectBoxBridgeRuntimeBackingSpecTest.kt` and `ValueClassErasureBridgeRuntimeBackingTest.kt`.

**Resolution that satisfies all 5 criteria at once, measured against every site above:**

1. Declare `packageName: NonEmptyString?`, `owner: Scala3TypeRef?`, `isTypeParamRef: Boolean`, `aliasExpansion: Scala3TypeRef?`, `aliasModule: String?` as **abstract members on the sealed base class itself** (nullable/false-defaulted, exactly as today), with each subtype overriding only the ones it legitimately owns (Kotlin permits covariant override: `abstract val owner: Scala3TypeRef?` on the base, `override val owner: Scala3TypeRef` non-null on `Nested`; the others simply don't override it, inheriting a fixed `= null`/`= false` default from the base, OR override to a fixed default per variant). This keeps `typeArguments` and every nullable accessor resolvable, unchanged, on every pre-existing read site anywhere in the repo that reads but does not construct — this is what makes `JvmDescriptors.kt:103` keep compiling with **zero edits**.
2. Add a companion `operator fun invoke(packageName: NonEmptyString?, simpleName: NonEmptyString, typeArguments: List<Scala3TypeRef> = [], isTypeParamRef: Boolean = false, owner: Scala3TypeRef? = null, aliasExpansion: Scala3TypeRef? = null, aliasModule: String? = null): Scala3TypeRef` that reproduces the OLD flat constructor's exact parameter list and dispatches internally to the correct variant (re-running R1-R4 as plain `require()`s **inside this one bridging function only**, since it is the sole remaining path that accepts an unvalidated flat shape). This makes all 313 old-style call sites — including the 3 in `RuntimeBackingSpecBuilders.kt` and the 2 in the foreign-dirty test files — keep compiling **byte-for-byte unchanged**.
3. Migrate `Scala3TreePickler.kt`'s 5 `!!` sites (plus the related dispatcher branches at 1144/1259/1273-1274/1284/1303/1317) to exhaustive `when (ref) { is TopLevel -> ...; is TypeParam -> ...; is Nested -> ...; is Alias -> ... }`, using the *subtype* constructors (`TopLevel(...)`, `Nested(...)`, etc.) directly rather than the compatibility `invoke`, which is what genuinely earns criterion 2/3's "structurally guaranteed" claim where it matters most — the file the ROADMAP specifically calls out.
4. Leave `JvmErasure.kt` (kettle-model, not off-limits) as a planner discretion item: migrating its two `DeepRecursiveFunction` `when{}` chains to exhaustive sealed matching is **recommended** for consistency (it sits right next to the type and does the same kind of discrimination the pickler does) but is **not required** by any success criterion, since its existing nullable-field reads keep compiling unchanged under design point 1.

This design means the *only* files that need real edits are `Scala3Tree.kt` (the type itself) and `Scala3TreePickler.kt` (the 5 cited sites + their immediate dispatcher neighbors); every mapper/test/off-limits-directory call site is a pure recompile, not a text change. `kettle-mapper`'s own construction sites (`Scala3TypeMapping.kt`, `CompanionSynthesis.kt`, `NestedClassRouting.kt`, `ClassDefMapping.kt`) and its ~12 test files are **free to stay on the compatibility `invoke`** (zero required edits) or be migrated to direct subtype constructors at the planner's discretion for code-quality reasons (not forced by any success criterion) — recommend migrating at least the main-source call sites in `kettle-mapper`, since they are not under any off-limits/foreign-dirty constraint and direct subtype construction is strictly more self-documenting than the compatibility shim.

**Honest trade-off to flag:** criterion 2 says "each invariant now structurally guaranteed by the correct variant's own constructor shape" — this is literally true for every call site using the new subtype constructors directly, but the compatibility `invoke` factory is a single remaining place where the 4 old checks are re-validated at runtime rather than structurally precluded, scoped deliberately to the ~5 files this phase is not allowed to (or should not, for foreign-dirty reasons) touch. This should be stated explicitly in the plan rather than silently declared "100% structural," per the project's honest-reporting norm.

## Don't Conflate: Scala3ClassDef.owner, Scala3ObjectDef.packageName, KTypeRef, Scala3TypeRef

Measured, not assumed — four distinct, separately-invariant lookalikes exist in the same file/module, and this phase touches only the last:

- **`Scala3ClassDef.owner: Scala3TypeRef? = null`** (`Scala3Tree.kt:641`) — a *different* field on a *different* type, with its own asymmetric KDoc ("does NOT blank packageName when set... the two types encode different things, a declaration vs. a reference"). `Scala3TreePickler.kt:1144`'s `namesOwnerClass(ref: Scala3TypeRef, owner: Scala3ClassDef)` reads `owner.packageName`/`owner.owner` where `owner` is this **`Scala3ClassDef`** parameter, not a `Scala3TypeRef` — those two reads are unaffected by this phase.
- **`Scala3ObjectDef.packageName`** (always non-null) — read at `Scala3TreePickler.kt:859,961,974` and `RuntimeBackingSpecBuilders.kt:498` (as the *argument* to a `Scala3TypeRef(...)` construction, not a field of `Scala3TypeRef` itself) — unaffected.
- **`KTypeRef`** (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:36-80`, not `:86-91` as REQUIREMENTS.md's INVARIANT-06 cites) — a structurally similar but **entirely separate** data class (different file, different fields: `isNullable`, `isInterface`, `isValueClass`, `valueClassUnderlying`, `valueClassHasExtraSupertype`, `abbreviation` — none of which `Scala3TypeRef` has). **Zero shared code, zero shared construction/read sites** — confirmed by grepping every `Scala3TypeRef(` and every `KTypeRef(` call site; no function constructs or reads both types through a shared helper. This phase's own `.copy(isNullable = true)`/`.copy(valueClassHasExtraSupertype = true)` grep hits earlier in this document (`ValueClassMappingTest.kt`, `JvmStaticObjectMemberMappingTest.kt`) are all on `KTypeRef`-typed locals (`metersRef`, `innerRef`), **not** `Scala3TypeRef` — out of scope per REQUIREMENTS.md's explicit INVARIANT-06 deferral, and this phase must not touch `KotlinDecls.kt` at all. `KotlinDecls.kt` is additionally foreign-dirty right now (see hazard section) with a trivial, unrelated 1-property `by lazy` change at line ~605, nowhere near `KTypeRef`'s own declaration (line 36) — no collision risk either way, because this phase doesn't touch the file.

## Live Hazard: Foreign-Dirty Files (re-measured 2026-11-05, this exact session)

`git status --short` currently shows **50** entries (49 tracked modifications + `.planning/phases/124-.../124-VERIFICATION.md` untracked, plus `.metals/`/`.openidea/` untracked IDE dirs). Re-verified file-by-file, not trusted from the task prompt's list:

- **`Scala3TreePickler.kt` is confirmed CLEAN** — not in `git status --short` output at all. Success criterion 3's target file is fully spared today.
- **`Scala3Tree.kt`'s foreign diff is exactly 3 lines**: import reordering (`NonEmptyString`/`NonEmptyList` swapped) plus 2 new imports (`kotlin.contracts.ExperimentalContracts`, `kotlin.contracts.contract`), confined to lines 3-9 (the import block). `git diff` confirms it does not touch the `Scala3TypeRef` class body (lines 41-159) at all. **Risk: LOW for the current snapshot**, but the two new `kotlin.contracts` imports are currently unused in the file (`grep -c "contract\b\|ExperimentalContracts"` → only the 2 import lines match) — meaning the foreign session has added imports for work it hasn't landed yet. **This is a live signal that the foreign session's next edit batch may add code to this exact file.** Re-`Read` `Scala3Tree.kt` immediately before editing (not from this research's cached view), per the `shared-worktree-foreign-dirty-files` skill's "file can change on disk mid-task" rule, and keep the actual edit to `Scala3TypeRef`'s region (lines 27-159: the `Scala3Variance` enum through the closing `}` of `Scala3TypeRef`) as a clean, atomic, minimal-diff rewrite to shrink the collision window.
- **`KotlinDecls.kt`'s foreign diff** is a trivial, unrelated `facadeBaseName by lazy` caching change at line ~605 — nowhere near `KTypeRef`'s declaration (line 36). Not touched by this phase; no risk either way.
- **`NonEmptyString.kt`'s foreign diff** is a 1-line `inline` keyword addition on an unrelated extension function. Not touched by this phase.
- **`RuntimeBackingSpecBuilders.kt`'s foreign diff** (3 construction sites for `Scala3TypeRef` live in this file, see "Critical Tension") touches unrelated lines (55, 953-965, 1266-1272) — no line-level overlap with the `Scala3TypeRef` construction sites (90, 349, 498, 500, 509, 569, 790, 1247) **today**, but this phase must not edit this file regardless (see Critical Tension's resolution).
- **`AbstractMemberDefaultGroundTruthTest.kt`/`EnumRuntimeBackingTest.kt`** (kettle-compiler-plugin tests) — confirmed **zero** `Scala3TypeRef` references in either file; fully unrelated to this phase.
- **`DirectBoxBridgeRuntimeBackingSpecTest.kt`/`ValueClassErasureBridgeRuntimeBackingTest.kt`** — foreign-dirty **and** construct `Scala3TypeRef` with the old flat signature (see Critical Tension); protected by the compatibility-`invoke` design, zero edits needed.
- The remaining ~19 `kettle-tasty-emitter/.../{asm,classfile}/` main-source files and ~6 more test files in the hazard list were spot-checked for `Scala3TypeRef` references: **only `RuntimeBackingSpecBuilders.kt` and `JvmDescriptors.kt`** (clean) reference the type among all `classfile`/`asm` main sources; the rest are unrelated ASM-wrapper-migration churn.

**Overall collision risk: LOW**, conditional on (a) re-reading `Scala3Tree.kt` fresh immediately before the edit lands, (b) keeping that edit atomic and scoped to lines 27-159, and (c) adopting the compatibility-`invoke` design so that none of `RuntimeBackingSpecBuilders.kt`, `JvmDescriptors.kt`, or the 2 foreign-dirty test files need any edit at all.

## Proposed Sealed Hierarchy Shape

```kotlin
sealed class Scala3TypeRef {
    abstract val simpleName: NonEmptyString
    abstract val typeArguments: List<Scala3TypeRef>
    abstract val packageName: NonEmptyString?      // non-null only on TopLevel/Alias
    abstract val isTypeParamRef: Boolean           // true only on TypeParam
    abstract val owner: Scala3TypeRef?             // non-null only on Nested
    abstract val aliasExpansion: Scala3TypeRef?    // non-null only on Alias
    abstract val aliasModule: String?              // only ever set on Alias

    data class TopLevel(
        override val packageName: NonEmptyString,
        override val simpleName: NonEmptyString,
        override val typeArguments: List<Scala3TypeRef> = [],
    ) : Scala3TypeRef() {
        override val isTypeParamRef = false
        override val owner: Scala3TypeRef? = null
        override val aliasExpansion: Scala3TypeRef? = null
        override val aliasModule: String? = null
    }

    data class TypeParam(
        override val simpleName: NonEmptyString,
        override val typeArguments: List<Scala3TypeRef> = [],
    ) : Scala3TypeRef() {
        override val packageName: NonEmptyString? = null
        override val isTypeParamRef = true
        override val owner: Scala3TypeRef? = null
        override val aliasExpansion: Scala3TypeRef? = null
        override val aliasModule: String? = null
    }

    data class Nested(
        override val owner: Scala3TypeRef,
        override val simpleName: NonEmptyString,
        override val typeArguments: List<Scala3TypeRef> = [],
    ) : Scala3TypeRef() {
        override val packageName: NonEmptyString? = null
        override val isTypeParamRef = false
        override val aliasExpansion: Scala3TypeRef? = null
        override val aliasModule: String? = null
    }

    data class Alias(
        override val packageName: NonEmptyString,
        override val simpleName: NonEmptyString,
        override val aliasExpansion: Scala3TypeRef,
        override val aliasModule: String? = null,
        override val typeArguments: List<Scala3TypeRef> = [],
    ) : Scala3TypeRef() {
        override val isTypeParamRef = false
        override val owner: Scala3TypeRef? = null
    }

    companion {
        /** Compatibility bridge for the ~300 call sites this phase does not migrate (mapper/test/
         *  off-limits-directory code). Re-validates R1-R4 as plain requires -- the ONE place they still
         *  run at runtime instead of being structurally precluded. New production code in
         *  Scala3TreePickler.kt should construct TopLevel/TypeParam/Nested/Alias directly instead. */
        operator fun invoke(
            packageName: NonEmptyString?,
            simpleName: NonEmptyString,
            typeArguments: List<Scala3TypeRef> = [],
            isTypeParamRef: Boolean = false,
            owner: Scala3TypeRef? = null,
            aliasExpansion: Scala3TypeRef? = null,
            aliasModule: String? = null,
        ): Scala3TypeRef {
            require(!(isTypeParamRef && owner != null)) { /* same message as today's R1 */ }
            require(packageName == null == (isTypeParamRef || owner != null)) { /* R2 */ }
            require(aliasExpansion == null || (!isTypeParamRef && owner == null)) { /* R3 */ }
            require(aliasModule == null || aliasExpansion != null) { /* R4 */ }
            return when {
                aliasExpansion != null -> Alias(packageName!!, simpleName, aliasExpansion, aliasModule, typeArguments)
                owner != null -> Nested(owner, simpleName, typeArguments)
                isTypeParamRef -> TypeParam(simpleName, typeArguments)
                else -> TopLevel(packageName!!, simpleName, typeArguments)
            }
        }
        // 18 existing vals (NOTHING, ANY, ... MIRROR_PRODUCT, MIRROR_SUM, ...) and 5 helper functions
        // (continuation, array, repeated, typeParam, comparable) are unchanged in signature; only their
        // bodies swap the flat constructor call for the matching subtype constructor, e.g.
        // val NOTHING: Scala3TypeRef = TopLevel(scalaPkg, NES("Nothing"))
        // fun typeParam(name: NonEmptyString): Scala3TypeRef = TypeParam(name)
    }
}

/** Replaces the 5 sites that did `ref.copy(typeArguments = ...)`. */
fun Scala3TypeRef.withTypeArguments(args: List<Scala3TypeRef>): Scala3TypeRef = when (this) {
    is Scala3TypeRef.TopLevel -> copy(typeArguments = args)
    is Scala3TypeRef.TypeParam -> copy(typeArguments = args)
    is Scala3TypeRef.Nested -> copy(typeArguments = args)
    is Scala3TypeRef.Alias -> copy(typeArguments = args)
}
```

**Why this exact shape:**
- Satisfies criterion 1 literally: 4 concrete subtypes, one per variant (3 structural + alias as its own sibling), replacing the single flat data class.
- Satisfies criterion 2: R1-R4 are gone from any `init {}` on the main type; each subtype's own constructor cannot express the forbidden combination (`TypeParam` has no `owner` parameter at all; `Nested`'s `owner` is non-optional; `Alias`'s `aliasExpansion` is non-optional and non-nullable). The one remaining `require()` cluster lives in the compatibility bridge only, and is disclosed as such rather than hidden.
- Satisfies criterion 3: `Scala3TreePickler.kt`'s dispatch becomes `when (ref) { is Nested -> ...ref.owner (smart-cast non-null)...; is Alias -> ...ref.aliasExpansion (smart-cast non-null)...; is TypeParam -> ...; is TopLevel -> ...ref.packageName (smart-cast non-null)... }` — zero `!!`.
- Satisfies criterion 4/5 jointly: because every accessor stays available (nullable) on the sealed base and the compatibility `invoke` preserves the old call shape, zero text changes are forced in any off-limits or foreign-dirty file; the real behavior (what bytes get pickled) is unchanged because every subtype constructor and the compatibility bridge produce field-for-field identical instances to what the old flat constructor produced for the same inputs.
- `equals`/`hashCode`: Kotlin's per-subtype `data class` auto-generated `equals` now also checks the runtime type (a `TopLevel` is never `==` to a `Nested` even if some coincidental field happened to match) — strictly more correct than before, where the flat class's generated `equals` already compared all 7 fields including the irrelevant always-null ones, so behavior is unchanged for any two values that were valid under R1-R4 (the only case that could differ is comparing two objects that both violate the invariants, which could not exist before either).
- No destructuring (`component1()`/`component2()`) is used anywhere on `Scala3TypeRef` in Kotlin source (confirmed by repo-wide grep) — the only "destructuring" hits are about generated *Scala* `unapply`, unrelated. No risk from per-variant differing constructor arity.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Preserving ~300 existing call sites' old flat constructor syntax while introducing a sealed hierarchy | A sed/codemod rewrite of every call site to a variant-specific constructor | The companion `operator fun invoke(...)` compatibility bridge (shown above) | Zero risk of a mechanical rewrite mistakenly picking the wrong variant for one of 300+ sites; the compiler, not a regex, decides correctness via the existing R1-R4 logic reused verbatim inside the one bridge function |
| Resetting `typeArguments` while preserving the variant at the 5 `.copy(typeArguments=...)` sites | A bespoke `when` block duplicated at each of the 5 call sites | One shared `withTypeArguments` extension (shown above) | Single point of truth; matches the skill's own documented precedent pattern for this exact situation |

## Common Pitfalls

### Pitfall 1: Treating Alias as fully independent of TopLevel
**What goes wrong:** Designing `Alias` with no `packageName`, assuming "4 mutually exclusive variants" means alias excludes top-level-ness.
**Why it happens:** The ROADMAP's prose list ("top-level package-rooted, type-parameter, owner-qualified nested, alias") reads as 4 flatly-parallel options.
**How to avoid:** R2/R3 together prove an alias reference is *always* package-rooted (`packageName` non-null). `Alias` must carry its own `packageName`, duplicating the field rather than omitting it — confirmed by `Scala3TypeMapping.kt:371-375`'s real construction (`packageName = abbrev.packageName` alongside `aliasExpansion =`/`aliasModule =`).
**Warning signs:** If the new `Alias` variant has no `packageName` field, `Scala3TreePickler.kt:1294`'s `names.qualified(ref.packageName!!)` branch (now `ref.packageName` on the smart-cast `Alias`) won't compile, or will need an awkward secondary lookup through `aliasExpansion`.

### Pitfall 2: Collapsing `namesOwnerClass`'s `Alias` handling to `false`
**What goes wrong:** An exhaustive rewrite of `Scala3TreePickler.kt:1143-1144` that special-cases `is Alias -> false` "because alias isn't really top-level."
**Why it happens:** Natural instinct once `Alias` is its own sealed sibling of `TopLevel`.
**How to avoid:** Today's flat-class version of this function does **not** exclude alias refs — only `isTypeParamRef` is excluded. An alias ref with matching `packageName`/`simpleName` against a class's own owner **does** satisfy `namesOwnerClass` today. Keep `TopLevel` and `Alias` on the same branch (e.g. introduce a small `val Scala3TypeRef.topLevelPackageNameOrNull: NonEmptyString? get() = when (this) { is TopLevel -> packageName; is Alias -> packageName; else -> null }` shared helper) to preserve exact behavior.
**Warning signs:** A regression in `ArrowShapeGroundTruthTest` or any CRTP/self-referencing-bound test (`boundReferencesSelf` calls into `namesOwnerClass`) that happens to involve an aliased self-type — unlikely in the real fixture set given alias's narrow usage, but the behavior-preservation argument must be stated explicitly in the plan, not assumed.

### Pitfall 3: Forgetting the compatibility bridge needs the SAME `require()` wording
**What goes wrong:** Writing new, differently-worded validation messages in the `invoke` bridge.
**Why it happens:** Treating this as "new code" rather than "relocated code."
**How to avoid:** Copy R1-R4's exact message strings from the current `init {}` verbatim into the bridge — any test asserting on `IllegalArgumentException` message text (none currently found, but future-proof) stays green.

### Pitfall 4: Trusting any cited line number without re-grepping after the first edit lands
**What goes wrong:** The plan or executor cites `Scala3TreePickler.kt:1294` etc. in a follow-up step after having already edited the file once, and the numbers have shifted.
**Why it happens:** Exactly how this phase's own ROADMAP citations went stale (`1311,1316,1325,1403,1643` vs. the measured `1294,1299,1308,1386,1631`) between the audit and today.
**How to avoid:** Re-`grep -n "packageName!!"` after every edit to `Scala3TreePickler.kt`, not just once at the start.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 (Jupiter), via `libs.junit.jupiter` / `libs.junit.platform.launcher` in each module's `build.gradle.kts` |
| Config file | per-module `build.gradle.kts` (`kettle-model/build.gradle.kts`, `kettle-mapper/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`, etc.) — no root-level JUnit config beyond the Gradle `test {}` block's parallel-execution system properties |
| Quick run command | `./gradlew :kettle-model:test --tests "dev.kettle.model.scala3.Scala3TreeTest"` (fastest targeted re-run while iterating on the type itself) |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test --rerun --continue --no-build-cache` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| INVARIANT-01 (criterion 1/2) | Sealed hierarchy replaces flat data class; R1-R4 gone from `init{}` | unit | `./gradlew :kettle-model:test --tests "dev.kettle.model.scala3.Scala3TreeTest"` | ✅ (`Scala3TreeTest.kt` exists; the one existing R1 test at lines 225-230 should be deleted/replaced with a "does not compile" comment or `kotlin-compile-testing` negative-compile assertion — R2-R4 have no existing tests to update) |
| INVARIANT-01 (criterion 3) | 5 `!!` sites gone, exhaustive matching in `Scala3TreePickler.kt` | unit | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.Scala3TreePicklerTest"` | ✅ |
| INVARIANT-01 (criterion 4) | Identical pass/fail/skip counts, 6 modules | integration (full-module) | see "Verification Strategy" below | ✅ (all 6 modules already have test suites) |
| INVARIANT-01 (criterion 5) | Zero touches under `classfile`/`asm` | static/manual | `git diff --name-only <base> <head> -- 'kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/*' 'kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/*'` must be empty | n/a — a grep-based gate, not a test |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-model:test --tests "dev.kettle.model.scala3.Scala3TreeTest"` then `:kettle-tasty-emitter:test --tests "dev.kettle.emitter.Scala3TreePicklerTest"` (the two files with the real behavior change)
- **Per wave merge:** Full module suite for `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`
- **Phase gate:** The two-worktree before/after protocol below, full suite green, before `/gsd:verify-work`

### Wave 0 Gaps
None — existing test infrastructure (`Scala3TreeTest.kt`, `Scala3TreePicklerTest.kt`, `JvmErasureTest.kt`, and the full `kettle-mapper`/`kettle-tasty-emitter` suites) already covers every construction/read path this phase touches. The only required test-file edit is removing/replacing the single R1-specific test in `Scala3TreeTest.kt`; R2-R4 need no test deletions since none exist.

## Recommended Verification Strategy (mirrors Phase 124's two-worktree protocol)

Phase 124's `124-GATE-EVIDENCE.md` used: two `git worktree add --detach` checkouts (PHASE_BASE, PHASE_HEAD), one `./gradlew :MODULE:test --rerun --continue --no-build-cache` per module per tree run **in parallel** (confirmed safe there via a `DerivedJarCache`/`defaultCacheRoot` grep returning zero hits — re-run that same check for this phase before assuming parallel-safety), then a per-testcase JUnit XML diff, plus a downstream compile-only pass for consumers that don't need their own test re-run.

For Phase 125, scope it to the exact 6 modules success criterion 4 names, split into "gate" (real test re-run) vs. "compile-only" (just confirm it still builds, since they don't construct `Scala3TypeRef` at all):

| Module | Why | Protocol |
|---|---|---|
| `kettle-model` | Owns the type; `Scala3TreeTest.kt`, `JvmErasureTest.kt` directly exercise it | Full test re-run, per-testcase diff |
| `kettle-mapper` | 4 main files + 12 test files construct it | Full test re-run, per-testcase diff |
| `kettle-tasty-emitter` | Owns the 5 `!!` sites being fixed; heaviest test exposure (`JvmDescriptorsTest.kt`, `RuntimeBackingSpecTest.kt`, `Scala3TreePicklerTest.kt`, plus the off-limits-directory files) | Full test re-run, per-testcase diff — this is the module where a behavior change would most likely surface |
| `kettle-compiler-plugin` | Confirmed **zero** direct `Scala3TypeRef` references; depends on `kettle-model`/`kettle-mapper` transitively | Compile-only (main + test), per Phase 124's precedent for pure-transitive consumers |
| `kettle-metadata-frontend` | Confirmed **zero** direct `Scala3TypeRef` references | Compile-only |
| `kettle-consumer` | Confirmed **zero** direct `Scala3TypeRef` references | Compile-only |

Before running: re-confirm the scope guard (`git diff --name-status $PHASE_BASE $PHASE_HEAD -- . ':(exclude).planning'` lists exactly the expected files, with special attention to the compatibility-bridge design meaning `RuntimeBackingSpecBuilders.kt` and `JvmDescriptors.kt` should appear in **neither** base nor head diff), and the criterion-5 grep (`git diff --name-only ... -- 'kettle-tasty-emitter/.../classfile/*' 'kettle-tasty-emitter/.../asm/*'` empty). Re-run the foreign-dirty-file census (`git status --short | wc -l`) before and after to confirm the count is unchanged (it was 50 at research time, including the untracked `124-VERIFICATION.md` and IDE dirs — expect 48 tracked-modified + 2 untracked once this phase's own commits land on top, matching Phase 124's own "48 unchanged" pattern).

## Open Questions

1. **Should `kettle-mapper`'s main-source construction sites (`Scala3TypeMapping.kt`, `CompanionSynthesis.kt`, `NestedClassRouting.kt`, `ClassDefMapping.kt` — 4 files, ~35 call sites) be migrated to direct subtype constructors, or left on the compatibility bridge?**
   - What we know: Neither is forced by any success criterion; `kettle-mapper` is not under any off-limits or foreign-dirty constraint.
   - What's unclear: Whether the planner wants the "cleanliness" win (self-documenting constructor calls, e.g. `Scala3TypeRef.Nested(...)` instead of the ambiguous flat 7-arg form) now, or wants to minimize this already-highest-risk phase's diff size by deferring that cleanup.
   - Recommendation: Migrate `kettle-mapper`'s **main** sources (not its 12 test files) — this captures most of the readability win in production code at modest additional diff size (~35 call sites, all in 4 files already well-tested), while leaving test files alone keeps the gate's per-testcase diff count at zero/near-zero for `kettle-mapper`.

2. **Does `JvmErasure.kt` (kettle-model) get migrated to exhaustive `when`, or left on nullable reads?**
   - What we know: Not forced by any criterion; not under any off-limits constraint; sits in the same module as the type.
   - What's unclear: Whether leaving it with `ref.isTypeParamRef`/`ref.owner != null`-style reads right next to a freshly-sealed type reads as an inconsistent half-refactor to a future maintainer.
   - Recommendation: Migrate it — it's a small, self-contained file (2 `DeepRecursiveFunction`s), directly analogous to the pickler's own dispatch, and doing so in the same phase avoids a future "finish the job" phase against a file that will otherwise look stale.

3. **Exact placement/visibility of the compatibility `operator fun invoke`:** should it live permanently, or carry a `@Deprecated("use the specific subtype constructor")` to steer future call sites away from it without breaking today's 300+ existing callers?
   - Recommendation: Add the `@Deprecated` annotation with `DeprecationLevel.WARNING` (not `ERROR`, which would fail every one of the 300+ existing call sites' compilation) — documents intent without violating "zero behavior change."

## Sources

### Primary (HIGH confidence — all re-measured live on 2026-11-05)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (full read of lines 1-170; targeted reads of 540-720)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (full read of lines 840-980, 1125-1410)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt` (full read)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` (grepped, lines 480-510/560-575 context read)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` (grepped, full relevant excerpt read)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (lines 30-80 read)
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` (lines 1-100, 205-240, 540-700 read)
- `.claude/skills/kotlin-invariant-sealed-hierarchy/SKILL.md`, `.claude/skills/kettle-measurement-first-planning/SKILL.md`, `.claude/skills/shared-worktree-foreign-dirty-files/SKILL.md` (full read)
- `.planning/REQUIREMENTS.md` (lines 70-138), `.planning/ROADMAP.md` (lines 600-670)
- `.planning/phases/124-model-mapper-core-duplication-cleanup/124-GATE-EVIDENCE.md` (full read, precedent protocol)
- `git status --short`, `git diff --stat`/`git diff` against every foreign-dirty file named in the task prompt (verified each one individually)
- `.planning/config.json` (confirms `workflow.nyquist_validation: true`)

### Secondary (MEDIUM confidence)
- None used — this phase is a pure internal-codebase refactor; no external library/API claims were needed.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Current field shape / 4 requires / 5 `!!` sites / construction-site count: HIGH — every number is a fresh grep/read against the live tree, cross-checked at least twice (e.g. the 5 `.copy()` sites, the 313 construction sites by module).
- Proposed sealed-hierarchy design: HIGH confidence that it satisfies all 5 success criteria as measured; MEDIUM confidence on the exact Kotlin override syntax details (covariant nullable→non-null override of an abstract `val` is standard Kotlin and compiles, but was not test-compiled in this research pass — the plan's first task should verify this compiles before building on it).
- Foreign-dirty hazard assessment: HIGH — every file named in the task prompt's hazard list was individually `git diff`'d, not sampled.
- Pitfalls (especially `namesOwnerClass`'s Alias handling): MEDIUM — derived from careful reading of the current boolean logic, not from an existing test that exercises an aliased self-referencing bound (no such test was found to exist today).

**Research date:** 2026-11-05
**Valid until:** Re-verify line numbers and foreign-dirty status immediately before planning/executing — this is an actively-shared worktree; even a same-day gap could shift both.
