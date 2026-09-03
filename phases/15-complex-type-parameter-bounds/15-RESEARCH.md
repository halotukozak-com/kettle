# Phase 15: Complex Type-Parameter Bounds - Research

**Researched:** 2026-09-03
**Domain:** Kettle's own mapper + Scala-3-tree model + `Scala3TreePickler` — internal codebase archaeology, plus the local scala3 compiler source (`dotty.tools.tasty.TastyFormat`) as TASTY ground truth
**Confidence:** HIGH on what exists today (every claim line-cited from source); MEDIUM on the exact `ANDtype` byte shape scalac accepts in `TYPEBOUNDStpt` hi-position (that is precisely what the phase's ground-truth plan must measure on both legs)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Phase boundary:** BOUNDS-01 only (BOUNDS-02 is Phase 16). The milestone's warm-up before the
symbol-sharing pickler work in Phase 16.

**BOUNDS-01** — a Kotlin type parameter with multiple upper bounds (`fun <T> f() where T : Comparable<T>,
T : Serializable` / `class C<T>() where T : A, T : B`) is emitted as a Scala 3 intersection upper bound
(`T <: Comparable[T] & Serializable`), replacing the current `MULTIPLE_UPPER_BOUNDS` refusal in
`KotlinToScala3Mapper` / `UnsupportedFeature`.

Mechanism (from ROADMAP): an additive `ANDtype` pickler branch at the three type-parameter call sites; the
single-bound path stays byte-identical. Ground-truth first: dump a native Scala `def f[T <: A & B]` on both
legs (3.3.8, 3.8.4) and confirm scalac accepts `ANDtype` directly in `TYPEBOUNDStpt` hi-position before
implementing.

**Out of scope:** class-level and method-level f-bounds where the bound refers to the parameter's own symbol
in a way needing cross-scope symbol sharing (`class Sorter<T : Comparable<T>>` self-reference beyond what
already works) — that is BOUNDS-02 / GENINFER-02, Phase 16. A plain `where T : Comparable<T>, T :
Serializable` (where `Comparable<T>` refers to `T` but only as an ordinary applied-type argument, which
already works for single-bound f-bounds today) IS in scope — the new work is purely the intersection
(`&` / `ANDtype`), not new self-reference machinery. Lower bounds / `in` variance bounds: not part of
BOUNDS-01. Anything in Phases 16-18.

### Implementation Decisions (verbatim from CONTEXT.md `<decisions>`)

- **Measure before building**: dump native Scala `def f[T <: A & B]`'s real TASTY on BOTH legs first
  (`TYPEBOUNDStpt` with an `ANDtype` in hi-position) — the ground-truth plan carries NO requirement ID,
  mirroring 13-01 / 14-01.
- **Additive only**: the single-upper-bound path (the overwhelmingly common case) must stay byte-identical
  — proven by the existing golden-byte guards (`Scala3TreePicklerTest`, `*GroundTruthTest`),
  `TastyQueryReadBackTest`, `MirrorAcceptanceTest` staying green. The `ANDtype` branch is only taken when a
  type parameter has 2+ upper bounds.
- **Three call sites**: the additive branch goes in whatever shared helper emits a type-param's bounds, or
  at all three sites if there's no shared helper. Research must identify the exact call sites.
- **Rung-3 evidence bar** for BOUNDS-01: real kotlinc → real Kettle plugin → real scalac → real JVM
  execution via `invokeObjectMethod`, dual-channel (`kettleWarnings.isEmpty()` +
  `runtimeBacking.skipped.isEmpty()`) under `-Werror`. A type argument satisfying only ONE of the two
  bounds must be rejected at scalac compile time (negative control).
- A multi-bound where ONE bound references an unrepresentable type must still be refused, inheriting the
  existing per-bound unrepresentable-type diagnostic (propagate `Scala3TypeMapping`'s reason, same pattern
  as Phase 12's typealias-bad-target).
- The `MULTIPLE_UPPER_BOUNDS` `UnsupportedFeature`/`UnsupportedConstruct` category is REMOVED (or narrowed to
  only the genuinely-still-refused sub-cases, if any remain after measurement) — its former callers now take
  the `ANDtype` path. Every test currently asserting the `MULTIPLE_UPPER_BOUNDS` refusal
  (`GenericSignatureAcceptanceTest`, `UnsupportedFeatureSkipAcceptanceTest`, `KettleTastyPipelineTest`) must
  be updated to assert the new positive behaviour — a deliberate, reviewed test change, the same way Phase
  12 flipped the `IorNel` typealias assertion.

### Verification policy (per STATE.md § "v1.1 Phases 14-17 — fast-leg-only execution")
- Ground-truth dump test classes run on BOTH legs (leg comparison is their purpose, cheap targeted runs).
- Full `./gradlew build` gates run FAST LEG (3.8.4) ONLY per this phase; the both-legs gate + both-legs
  showcases are batched into Phase 18. Requirement tick for BOUNDS-01 in the closing plan is provisional
  ("Validated (fast leg)") until Phase 18 confirms on 3.3.8.

### Structure
- Ground-truth plan (wave 1, no requirement ID) → implementation plan(s) for BOUNDS-01 → closing plan
  (only one carrying `requirements: [BOUNDS-01]`, runs the fast-leg gate + fast-leg showcase, ticks
  BOUNDS-01, updates FEATURE-PARITY.md).

### Deferred Ideas (OUT OF SCOPE)
- BOUNDS-02 (class-level + method-level f-bounds needing cross-scope symbol sharing) — Phase 16, shares
  machinery with GENINFER-02.
- Lower bounds, variance bounds — not part of BOUNDS-01, no current requirement.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| BOUNDS-01 | A Kotlin type parameter with multiple upper bounds (`where T : Comparable<T>, T : Serializable`) is emitted as a Scala 3 intersection bound (`T <: Comparable[T] & Serializable`), replacing the `MULTIPLE_UPPER_BOUNDS` refusal | § "The current refusal — exactly one production site" (mapper change is a single `when` branch at `KotlinToScala3Mapper.kt:1238-1247` + the parallel `typeParamIsMappable` predictor at `:801-805`); § "Extraction is already complete" (`KTypeParam.upperBounds` is already a `List`, no extractor work — the opposite of the DEFARG-03 finding); § "Model gap: `Scala3TypeParam.upperBound` is singular" (recommend an additive `additionalUpperBounds` field); § "Pickler: `ANDtype` is a brand-new use site for Kettle" + § "The three type-param call sites" (bound-writing logic is DUPLICATED across 3 functions, no shared helper today); § "`ANDtype` is binary — 3+ bounds need left-nesting"; § "The f-bound boundary" (class-level self-referential bounds throw today — that's BOUNDS-02; BOUNDS-01's class acceptance fixture must use non-recursive bounds); § "Tests that must flip" |
</phase_requirements>

## Summary

BOUNDS-01 is genuinely the low-risk warm-up the ROADMAP frames it as. The two hardest parts of a fidelity
feature — extraction and the "is this even representable" question — are already solved:

1. **Extraction is complete.** `KTypeParam.upperBounds` is already `List<KTypeRef>`
   (`KotlinDecls.kt:101`), populated from `superTypes.map { it.toKTypeRef() }`
   (`IrModuleExtractor.kt:564-570`) — every bound kotlinc's IR carries is captured, not just the first.
   No extractor or `kettle-model` intermediate-layer work is needed. (Contrast DEFARG-03, where secondary
   constructors were not modelled at all.)

2. **The mapper already iterates the bounds list per-bound**, refuses any individually-unrepresentable
   bound with a located diagnostic (`KotlinToScala3Mapper.kt:1212-1226`), and filters the implicit
   `java.lang.Object`/`Any` bound. The ONLY thing it does wrong for BOUNDS-01 is the terminal
   `else -> refuse(MULTIPLE_UPPER_BOUNDS)` branch of `when (remainingBounds.size)`
   (`KotlinToScala3Mapper.kt:1238-1247`). The "bad bound inherits the refusal" behaviour the CONTEXT
   mandates **already exists** and needs no new code.

The real work is three things, all in `kettle-model` + `Scala3TreePickler`:

- **A model shape for the intersection.** `Scala3TypeParam.upperBound` is a single `Scala3TypeRef`
  (`Scala3Tree.kt:117-126`). Recommend an additive `additionalUpperBounds: List<Scala3TypeRef> =
  emptyList()` field (mirrors how `Scala3DefDef.receiverParam` / `.defaultForward` were bolted on as
  defaulted fields), so the single-bound serialization path is provably untouched.

- **An `ANDtype` writer in `Scala3TreePickler` — a genuinely new use site.** **The CONTEXT.md note that
  "`ANDtype` … is already used by Kettle for interface delegation / mixin parents" is incorrect.**
  `grep -rn "ANDtype\|ANDtpt" kettle-tasty-emitter/src/main` returns **zero** hits. Kettle writes a class's
  mixin parents as `identTpt` (`Scala3TreePickler.kt:247`), never `ANDtype`. The tag exists in the library
  Kettle already depends on (`dotty.tools.tasty.TastyFormat.ANDtype()` == 165, grammar
  `ANDtype Length left_Type right_Type`, `TastyFormat.scala:179,608`) but Kettle has never emitted it.
  This is a new tag AND a new writer for this codebase — small, but do not plan it as "reuse the existing
  ANDtype code," because there is none.

- **The additive branch at three DUPLICATED call sites.** There is no shared "emit a type-param's upper
  bound" helper today. `classLevelTypeParam` (`:805`), `constructorLevelTypeParam` (`:836`) and
  `selfAwareConstructorLevelTypeParam` (`:863`) each independently write
  `typeRef(param.lowerBound, …) + typeRef(param.upperBound, …)`. The cleanest change is to extract a shared
  `upperBoundTree(...)` helper (it needs a `ByteArray`-with-owner form, a `ByteArray`-ownerless form, and a
  `Picked` self-aware form) and put the `if (additionalUpperBounds.isEmpty()) <single> else andType(...)`
  fork in one place.

**Ground-truth question the phase must resolve first (both legs):** does scalac 3.3.8 AND 3.8.4 accept an
`ANDtype` node *directly* in the `high_Term` position of `TYPEBOUNDStpt` (and `TYPEBOUNDS`), or does it need
a wrapper (`IDENTtpt`, `REFINEDtpt`, an `APPLIEDtpt`-style frame)? `ANDtype` is a `Type`-category tag, and
`TYPEBOUNDStpt`'s slot is a *type-tree* slot — but Kettle already writes a bare `TYPEREF` (also a `Type`)
there unwrapped and scalac accepts it (see `BOUNDED_METHOD_TYPEPARAM_TAGS`), so direct acceptance is the
likely outcome. Confirm, don't assume. Also confirm whether real scalac left-nests `A & B & C` as
`ANDtype(ANDtype(A,B),C)` (near-certain from the binary grammar, but pin it).

**Primary recommendation:** Run the ground-truth plan first (native `def f[T <: A & B]` and `[T <: A & B &
C]` dumped on both legs, plus a `class C[T <: A & B]` for the class-level `TYPEBOUNDS` variant). Then: add
`Scala3TypeParam.additionalUpperBounds`; lift the mapper's `else ->` branch to populate it; add one
`andType` writer + one shared `upperBoundTree` helper feeding all three call sites; keep every fixture's
class-level bound **non-recursive** (`T : A, T : B` with plain interfaces) so it never touches the
class-level f-bound gap that is Phase 16's problem.

## Standard Stack

Not applicable — this is internal compiler-bridge work, no external libraries are added or changed. The
authoritative external reference is the TASTY format spec as embodied in the `tasty-core_3` artifact Kettle
already pins (3.3.8 / 3.8.4 legs), mirrored by the local scala3 compiler checkout at
`/Users/bartlomiejkozak/IdeaProjects/scala3/scala3/tasty/src/dotty/tools/tasty/TastyFormat.scala`.

Relevant TASTY tags (all already present in the pinned `tasty-core_3`, no format-version bump — consistent
with `.planning/research/STACK.md:366`):

| Tag | Value | Grammar | Kettle status |
|-----|-------|---------|---------------|
| `ANDtype` | 165 | `ANDtype Length left_Type right_Type` — `left & right` | **NEW use site** — never emitted by Kettle today |
| `TYPEBOUNDStpt` | 164 | `TYPEBOUNDStpt Length low_Term high_Term?` | emitted today for every constructor/method type param (`Scala3TreePickler.kt:840,869`) |
| `TYPEBOUNDS` | 163 | `TYPEBOUNDS Length lowOrAlias_Type high_Type? Variance*` | emitted today for every class-level type param (`Scala3TreePickler.kt:812`) |
| `IDENTtpt` | — | `IDENTtpt NameRef Type` | real scalac wraps a bound in this; Kettle writes bounds unwrapped and scalac accepts it |

## Architecture Patterns

### Extraction is already complete — no `kettle-compiler-plugin` / `kettle-model` intermediate work

`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:97-118`:
```kotlin
data class KTypeParam(
    val name: String,
    val variance: KVariance = KVariance.INVARIANT,
    val upperBounds: List<KTypeRef> = emptyList(),   // <-- already a LIST, since before this milestone
    val isReified: Boolean = false,
)
```

`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:564-570`:
```kotlin
private fun IrTypeParameter.toKTypeParam(): KTypeParam =
    KTypeParam(
        name = name.asString(),
        variance = variance.toKVariance(),
        upperBounds = superTypes.map { it.toKTypeRef() },   // <-- ALL superTypes, not superTypes.first()
        isReified = isReified,
    )
```

`toKTypeParam` is called at exactly two sites — `irClass.typeParameters.map { it.toKTypeParam() }`
(`:303`, class-level) and `function.typeParameters.map { it.toKTypeParam() }` (`:370`, method/function
level). Both already deliver the complete bounds list. **A Kotlin `where T : A, T : B` clause and an inline
`<T : A>` bound both surface identically as `IrTypeParameter.superTypes` — kotlinc's frontend normalizes
the `where` syntax away before IR.** An unbounded parameter's `superTypes` contains `kotlin.Any?`, which the
mapper filters (see below).

### The current refusal — exactly one production site

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1205-1251`, `mapTypeParam`:
```kotlin
private fun mapTypeParam(ownerFullName, param, ownerLocation): Scala3TypeParam? {
    val variance = mapVariance(param.variance)

    val remainingBounds =
        param.upperBounds.filter { bound ->
            val reason = Scala3TypeMapping.unrepresentableReason(bound)
            if (reason != null) {
                refuse(Scala3TypeMapping.unrepresentableConstruct(bound)!!, "type parameter",
                       "$ownerFullName.${param.name}", reason, ownerLocation)
                return null                                    // <-- per-bound bad-type refusal ALREADY here
            }
            Scala3TypeMapping.toScala3(bound).dottedName != "java.lang.Object"   // <-- implicit-Any filter
        }

    val upperBound =
        when (remainingBounds.size) {
            0 -> Scala3TypeRef.ANY
            1 -> Scala3TypeMapping.toScala3(remainingBounds.single())
            else -> {
                refuse(UnsupportedConstruct.MULTIPLE_UPPER_BOUNDS, "type parameter",
                       "$ownerFullName.${param.name}",
                       "type parameter ${param.name} has multiple upper bounds", ownerLocation)
                return null                                    // <-- THE ONLY BOUNDS-01 CHANGE
            }
        }

    return Scala3TypeParam(name = param.name, variance = variance, upperBound = upperBound)
}
```

**Diagnostic text today:** `"type parameter <name> has multiple upper bounds"`, category
`UnsupportedConstruct.MULTIPLE_UPPER_BOUNDS` (`UnsupportedFeature.kt:69`, label
`"multiple upper bounds"`, reason `"v1 representability limit"`). The `UnsupportedFeature` is surfaced as a
`kettleWarnings` entry `"[<category label>] <kind> <fullName> [at <file>:<line>]: <reason>"` — the flipped
tests grep substrings of that.

**`mapTypeParam` has three callers** (all must keep compiling; none needs logic changes beyond the return
type still being `Scala3TypeParam?`):
- `KotlinToScala3Mapper.kt:378` — enum class type params (`mapEnumClass`)
- `KotlinToScala3Mapper.kt:625` — class / interface type params (`mapClassDef`)
- `KotlinToScala3Mapper.kt:997` — function / method type params (`mapFunction`)

**Second refusal predictor — `typeParamIsMappable`** (`KotlinToScala3Mapper.kt:797-805`), used to decide
whether a sealed child's own type parameter maps cleanly (`:791`):
```kotlin
private fun typeParamIsMappable(param: KTypeParam): Boolean {
    if (param.upperBounds.any { Scala3TypeMapping.unrepresentableReason(it) != null }) return false
    val remaining = param.upperBounds.filter { Scala3TypeMapping.toScala3(it).dottedName != "java.lang.Object" }
    return remaining.size <= 1     // <-- this `<= 1` must become "every bound representable" (drop the size cap)
}
```
This is a second, parallel spot encoding the same "at most one bound" rule. BOUNDS-01 must relax it too, or
a multi-bounded sealed child will be silently refused while a multi-bounded ordinary class is emitted.

### Model gap: `Scala3TypeParam.upperBound` is singular

`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:117-126`:
```kotlin
data class Scala3TypeParam(
    val name: String,
    val variance: Scala3Variance = Scala3Variance.INVARIANT,
    val lowerBound: Scala3TypeRef = Scala3TypeRef.NOTHING,
    val upperBound: Scala3TypeRef = Scala3TypeRef.ANY,
)
```

**Recommended (additive, byte-safe):** add `val additionalUpperBounds: List<Scala3TypeRef> = emptyList()`.
`upperBound` stays the *first* bound; `additionalUpperBounds` carries bounds 2..n. When the list is empty
the pickler runs its exact current code path — byte-identity is then structurally guaranteed, not merely
tested. This mirrors the established "defaulted extra field" evolution pattern in this same file
(`Scala3DefDef.receiverParam` 06-02, `.defaultForward` Phase 11, `Scala3ObjectDef.nestedClasses` 08-07).

Alternative considered — change `upperBound: Scala3TypeRef` to `upperBounds: List<Scala3TypeRef>`: cleaner
conceptually but rewrites every construction and read site (`Scala3TreePickler` x3, `KotlinToScala3Mapper`,
`CaseClassSynthesis`, ~6 test files) and loses the "empty list ⇒ provably-identical" property. Not
recommended for a phase whose entire safety story is "single-bound path stays byte-identical."

Do **not** try to model the intersection inside `Scala3TypeRef` itself (e.g. an `intersectionOf: List<...>`
field) — `Scala3TypeRef`'s `init` invariants (`Scala3Tree.kt:58-67`) are tightly coupled to
"named type | applied type | type-param ref | owner-qualified" and an intersection fits none of them.

### Pickler: the three type-param call sites (bound-writing is DUPLICATED)

All in `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`:

| Fn | Lines | Tag | `owner` passed? | Return | Called from |
|----|-------|-----|-----------------|--------|-------------|
| `classLevelTypeParam` | 805-829 | `TYPEBOUNDS` (163) | **yes** (`owner: Scala3ClassDef`) | `ByteArray` | `pickleClass` TEMPLATE, `:121` |
| `constructorLevelTypeParam` | 836-847 | `TYPEBOUNDStpt` (164) | no (`owner = null`) | `ByteArray` | `primaryConstructor`, `:300` |
| `selfAwareConstructorLevelTypeParam` | 863-881 | `TYPEBOUNDStpt` (164) | no; uses `methodTypeParamLabels` | `Picked` | `defDef`, `:511` |

Each writes the bounds as (paraphrased):
```kotlin
lengthFramed(TYPEBOUNDStpt(), typeRef(param.lowerBound, owner) + typeRef(param.upperBound, owner))
//                            ^^^ lo half unchanged      ^^^ hi half — the ANDtype fork goes here
```
`selfAwareConstructorLevelTypeParam` uses `selfAwareTypeRef(...)` + `lengthFramedPicked` / `concatPicked`
instead of raw `typeRef` / `lengthFramed`, because a method type-param's bound may reference another of the
same method's type params.

**Recommended shape:** one new `andType` writer plus one shared `upperBoundTree` helper with three overloads
(owner-aware `ByteArray`, ownerless `ByteArray`, self-aware `Picked`), each doing
`if (param.additionalUpperBounds.isEmpty()) <existing single call> else andType(firstBound + rest)`.

`andType` (binary, left-nested):
```kotlin
// ByteArray form:
private fun andType(refs: List<Scala3TypeRef>, owner: Scala3ClassDef?): ByteArray =
    refs.drop(1).fold(typeRef(refs.first(), owner)) { acc, r ->
        lengthFramed(TastyFormat.ANDtype(), acc + typeRef(r, owner))
    }
// Picked form: same, with lengthFramedPicked(ANDtype(), concatPicked(listOf(acc, selfAwareTypeRef(r, ...))))
```

### `ANDtype` is binary — 3+ bounds need left-nesting

`TastyFormat.scala:179`: `ANDtype  Length left_Type right_Type  -- left & right`. It is strictly binary.
`T <: A & B & C` therefore pickles as `ANDtype(ANDtype(A, B), C)` (left-associative), matching how dotc's
`AndType` is structured. **This is HIGH confidence from the grammar** but the ground-truth plan should still
dump a native `def f[T <: A & B & C]` on both legs to pin the exact nesting and confirm no `SHAREDtype`
back-references appear between the operands.

### Intern-order caveat (from `classLevelTypeParam`'s own KDoc, `:796-804`)

The name-table indices are order-sensitive: the type param's own name is interned before its bounds, and
the existing golden byte sequences depend on that. Adding more bound operands appends *more* name-table
entries *after* the existing ones — fine for the NEW multi-bound path (no golden bytes exist for it yet),
but the helper MUST return byte-for-byte the current output when `additionalUpperBounds` is empty (i.e. it
must not, e.g., always route through a new code path that interns in a different order for the 1-bound
case).

### Anti-patterns to avoid

- **Believing the "ANDtype already used" note.** It is not. Plan a new writer + a new
  `AstDecoder`/`TastyDump` expectation, not "call the existing helper."
- **Touching a class-level *self-referential* bound.** `class Sorter<T : Comparable<T>>` is BOUNDS-02 and
  currently throws at pickling time (see § "The f-bound boundary"). Keep BOUNDS-01's class fixtures'
  bounds non-recursive.
- **Rewriting `Scala3TypeParam.upperBound` to a list.** Loses the byte-identity guarantee; large blast
  radius; not worth it for this phase.
- **Emitting `ANDtype` for a single bound "for uniformity."** Byte movement on the single-bound path =
  every golden-byte guard goes red = the phase's safety story is gone.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Capturing "all" upper bounds from IR | A `superTypes.first()` + a "collect the rest" pass | Nothing — `KTypeParam.upperBounds` is already the complete list (`IrModuleExtractor.kt:568`) | Extraction is done |
| Refusing a multi-bound where one bound is unrepresentable | A new guard in the `else ->` branch | The existing per-bound `unrepresentableReason` filter (`KotlinToScala3Mapper.kt:1213-1224`) already refuses+diagnoses+`return null` before the size check | Same mechanism Phase 12 used for typealias bad targets; already wired |
| Filtering the implicit `Any` / `java.lang.Object` bound kotlinc adds | A special-case for unbounded params | The existing `.dottedName != "java.lang.Object"` filter (`:1225`) | Already there; an unbounded `<T>`'s `superTypes` is `[kotlin.Any?]` → filtered → `remainingBounds.size == 0` → `Scala3TypeRef.ANY` |
| A left-nested binary-tree builder for `A & B & C` | A recursive ad-hoc function per call site | A single `andType(refs, owner)` fold, shared by all 3 call sites via `upperBoundTree` | One writer, one place to get the nesting right |
| A refusal category for the "bad bound in a multi-bound" case | A new `UnsupportedConstruct` entry | Whatever `Scala3TypeMapping.unrepresentableConstruct(bound)` returns for that bound (`VALUE_CLASS`, higher-kinded, etc.) — propagated verbatim, exactly as today | Consistent with Phase 12's "propagate the target's own reason" |

**Key insight:** every genuinely hard part of representing multiple bounds is already handled. The residual
work is one model field, one `when`-branch flip (+ its `typeParamIsMappable` twin), and one new TASTY
writer wired at three sites.

## Common Pitfalls

### Pitfall 1: Trusting CONTEXT.md's "`ANDtype` is already used by Kettle" note
**What goes wrong:** A plan task says "reuse the existing `ANDtype` writer for mixin parents" — there is
none. Mixin parents go through `identTpt` (`Scala3TreePickler.kt:247`); `grep -rn ANDtype
kettle-tasty-emitter/src/main` is empty.
**How to avoid:** Treat `ANDtype` as a new tag for Kettle. The ground-truth plan measures its byte shape
from real scalac; the implementation plan adds a new `andType` writer and new decoder expectations in
`AstDecoder` / `TastyDump` support if needed.
**Warning signs:** A plan referencing an existing `ANDtype`/`andType` symbol by name.

### Pitfall 2: Byte movement on the single-bound path
**What goes wrong:** The new `upperBoundTree` helper is written such that even the 1-bound case flows
through new code that interns names in a different order or frames the bound differently — every
golden-byte guard (`GOLDEN_BOX_ASTS`, `BOUNDED_METHOD_TYPEPARAM_TAGS`, `Scala3ShapeGroundTruthTest`'s
TYPEBOUNDS/TYPEBOUNDStpt structural tests) goes red, and `TastyQueryReadBackTest` / `MirrorAcceptanceTest`
may too.
**Why it happens:** It is tempting to "clean up" all three call sites into one uniform path.
**How to avoid:** The helper's first line is `if (param.additionalUpperBounds.isEmpty()) return
<the exact current expression>`. Prove it with the golden-byte guards BEFORE adding the multi-bound branch.
**Warning signs:** Any `*GroundTruthTest` or `Scala3TreePicklerTest` diff in a commit that claims to be
"additive."

### Pitfall 3: A class-level fixture whose bound references its own type parameter
**What goes wrong:** `class Box<T : Comparable<T>, ...>` (or a two-bound version with `Comparable<T>` as
one bound) reaches `constructorLevelTypeParam` → `typeRef(Comparable[T], owner = null)` →
`typeRef(T-ref, owner = null)` → `requireNotNull(owner) { "type-parameter reference '…' has no enclosing
class to qualify it" }` throws (`Scala3TreePickler.kt:928-931`). This is the class-level f-bound gap that
GENINFER-01's verdict assigned to Phase 16 (fresh-`TYPEPARAM`-in-the-ctor-`DEFDEF` + patch mechanism).
**Why it happens:** BOUNDS-01's requirement text literally shows `where T : Comparable<T>, T :
Serializable`, which reads as if class-level self-reference is in scope.
**How to avoid:** For a CLASS type parameter, keep both bounds non-recursive (`T : A, T : B`, plain
interfaces) — exactly what success criterion #2 describes. Put the `Comparable<T>` self-referential
multi-bound case on a METHOD (`fun <T> f(x: T): ... where T : Comparable<T>, T : Serializable`), where
`selfAwareConstructorLevelTypeParam` already resolves `T` via `methodTypeParamLabels` (proven by Arrow's
`Atomic.update` `<V, U : V, R>`). The ground-truth plan MUST verify this boundary explicitly.
**Warning signs:** A fixture `class X<T : SomethingOf<T>, T : Other>`; a pickling `IllegalArgumentException`
mentioning "no enclosing class to qualify it".

### Pitfall 4: Forgetting `typeParamIsMappable`
**What goes wrong:** The mapper's `else ->` branch is fixed but `typeParamIsMappable`
(`KotlinToScala3Mapper.kt:801-805`) still has `remaining.size <= 1`, so a multi-bounded *sealed child*
type parameter is still silently predicted unrepresentable and its whole sealed hierarchy is refused.
**How to avoid:** Relax `typeParamIsMappable` in the same task — it should return `true` iff every bound is
individually representable (drop the size cap).
**Warning signs:** A sealed-hierarchy acceptance test regressing; the phrase "one of X's type parameters is
not representable" (`:792`) appearing for a multi-bounded child.

## Code Examples

### Real scalac's measured single-bound method TYPEPARAM shape (the byte-identity baseline)
```kotlin
// Source: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt:375-384
// `bounded[A <: CharSequence]`'s TYPEPARAM — real scalac 3.3.8 + 3.8.4, measured
val BOUNDED_METHOD_TYPEPARAM_TAGS: List<Int> =
    listOf(
        TastyFormat.TYPEPARAM(),
        TastyFormat.TYPEBOUNDStpt(),
        TastyFormat.SHAREDtype(),   // Nothing (lo), already interned
        TastyFormat.IDENTtpt(),     // real scalac WRAPS the hi bound in IDENTtpt(CharSequence)
        TastyFormat.TYPEREF(),
        TastyFormat.TERMREFpkg(),
    )
// Kettle writes the hi bound UNWRAPPED (bare TYPEREF, no IDENTtpt) and scalac accepts it — see
// Scala3TreePickler.selfAwareConstructorLevelTypeParam KDoc ":860". The ground-truth plan should record
// whether real scalac wraps EACH operand of `A & B` in IDENTtpt, and whether Kettle's unwrapped
// `ANDtype(TYPEREF A, TYPEREF B)` is likewise accepted (expected: yes, same substitution rule).
```

### The current pickler bound-writing (what the additive branch modifies)
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:836-847
private fun constructorLevelTypeParam(param: Scala3TypeParam): ByteArray {
    val nameRef = names.utf8(param.name)
    val bounds =
        lengthFramed(
            TastyFormat.TYPEBOUNDStpt(),
            typeRef(param.lowerBound, owner = null) + typeRef(param.upperBound, owner = null),
            //                                        ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
            //                        becomes: upperBoundTree(param, owner = null)
        )
    return lengthFramed(TastyFormat.TYPEPARAM(), buffer { it.writeNat(nameRef) } + bounds)
}
```

### TASTY grammar for the new tag
```
// Source: /Users/bartlomiejkozak/IdeaProjects/scala3/scala3/tasty/src/dotty/tools/tasty/TastyFormat.scala
:128  TYPEBOUNDStpt  Length low_Term high_Term?                 -- >: low <: high     (tag 164)
:179  ANDtype        Length left_Type right_Type                -- left & right       (tag 165)
:127  TYPEBOUNDS     Length lowOrAlias_Type high_Type? Variance* -- >: low <: high    (tag 163)
```

## State of the Art

| Old (Kettle today) | New (BOUNDS-01) | Impact |
|--------------------|-----------------|--------|
| `where T : A, T : B` → `UnsupportedConstruct.MULTIPLE_UPPER_BOUNDS` refusal, whole declaration skipped with a warning | `T <: A & B` emitted as `TYPEBOUNDStpt(lo, ANDtype(A, B))` | Bounded generics (pervasive in real Kotlin + Arrow) stop being dropped |
| `Scala3TypeParam.upperBound: Scala3TypeRef` (singular) | `+ additionalUpperBounds: List<Scala3TypeRef> = emptyList()` | Additive; empty list ⇒ current path verbatim |
| `MULTIPLE_UPPER_BOUNDS` is an active refusal category | Retained as a deliberately-unused enum entry (precedent: `METHOD_TYPE_PARAMETER` `:46`, `DEFAULT_ARGUMENT` `:58-66` — both kept after their refusals were lifted), OR narrowed if measurement finds a still-refused sub-case | Source-compat for existing test references to the enum name |

**Not deprecated, just never used:** `ANDtype` (tag 165) has been in every `tasty-core_3` Kettle has ever
depended on; Kettle simply never had a construct that needed it until now.

## Open Questions

1. **Does scalac accept `ANDtype` directly in `TYPEBOUNDStpt` / `TYPEBOUNDS` hi-position on BOTH legs?**
   - What we know: `ANDtype` is a `Type`-category tag; Kettle already writes a bare `TYPEREF` (also a
     `Type`) unwrapped in that slot and both legs accept it. `.planning/research/SUMMARY.md:400` flags this
     same question ("`ANDtype` … vs needing a `REFINEDtpt` wrapper").
   - What's unclear: whether an unwrapped `ANDtype`, or `ANDtype(IDENTtpt(A), IDENTtpt(B))`, or a
     `REFINEDtpt`-framed form is what unpickles cleanly.
   - Recommendation: ground-truth plan dumps native `def f[T <: A & B]`, `[T <: A & B & C]`, and
     `class C[T <: A & B]` on 3.3.8 AND 3.8.4; records the exact tag tree; a throwaway
     `TastyQueryReadBackTest` check on a hand-built `ANDtype` bound confirms Kettle's unwrapped form is
     accepted before any mapper wiring.

2. **Left-nesting for 3+ bounds** — near-certain (`ANDtype(ANDtype(A,B),C)`) from the binary grammar, but
   pin it in the same dump. Also confirm no inter-operand `SHAREDtype` back-reference that Kettle's
   write-by-name convention would have to replicate.

3. **Is a single-bound class-level f-bound (`class Sorter<T : Comparable<T>>`) refused, or does it
   throw?** My reading of `constructorLevelTypeParam` (owner = null) + `typeRef`'s
   `requireNotNull(owner)` (`:928`) says it throws at pickling time — i.e. it is NOT gracefully handled
   today. If the ground-truth plan confirms an uncaught exception (not a located refusal), that is a
   pre-existing latent bug worth noting for Phase 16, and BOUNDS-01 fixtures must avoid the shape
   entirely. If the mapper somehow refuses it first, confirm which category.

4. **Do `kotlin.Comparable` and `java.io.Serializable` map cleanly as bounds today?** `Comparable` is
   almost certainly in `Scala3TypeMapping.BUILTINS`; `Serializable` is a plain reference type with no
   special-case in `unrepresentableReason` (`Scala3TypeMapping.kt:230-256`). Expected yes for both; the
   ground-truth / first implementation plan should assert it rather than assume, since the requirement's
   headline example uses exactly these two.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter (JUnit 5) via Gradle `useJUnitPlatform()` — already wired in `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-testkit` |
| Config file | none — plain `tasks.test { useJUnitPlatform() }` per module `build.gradle.kts` |
| Matrix leg selector | `-PscalaTestVersion=3.8.4` (fast leg) / `-PscalaTestVersion=3.3.8` (LTS leg) |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.*Bound*" -PscalaTestVersion=3.8.4` (swap module/pattern per task) |
| Full suite command (this phase) | `./gradlew build --continue -PscalaTestVersion=3.8.4` — **fast leg only**, per STATE.md § "v1.1 Phases 14-17 — fast-leg-only execution"; both-legs batched into Phase 18 |
| Ground-truth dump exception | ground-truth test classes run on BOTH legs (`-PscalaTestVersion=3.8.4` then `3.3.8`, sequentially — never concurrently, per the documented concurrent-Gradle-build hazard) because cross-leg comparison is their purpose |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| (ground truth, NO req ID) | Native `def f[T <: A & B]`, `[T <: A & B & C]`, `class C[T <: A & B]` — real scalac TASTY tag tree, BOTH legs; native construction executes | measurement | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.IntersectionBoundGroundTruthTest" -PscalaTestVersion=3.8.4` (then `3.3.8`) | ❌ Wave 0 |
| BOUNDS-01 | A Scala consumer instantiates a Kotlin `class C<T>() where T : A, T : B` with an arg satisfying both bounds, calls a method, `invokeObjectMethod` returns the asserted value | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.MultipleUpperBoundsAcceptanceTest" -PscalaTestVersion=3.8.4` | ❌ Wave 0 |
| BOUNDS-01 | A type arg satisfying only ONE bound is rejected at scalac compile time (negative control) | acceptance | same class, negative-compile assertion (`compiled.success == false`) | ❌ Wave 0 |
| BOUNDS-01 | Method-level multi-bound incl. an f-bound component (`fun <T> f() where T : Comparable<T>, T : Serializable`) executes | acceptance (rung-3) | same class, method fixture | ❌ Wave 0 |
| BOUNDS-01 | A multi-bound where one bound is unrepresentable still refused with a located diagnostic | unit + acceptance | `KotlinToScala3MapperTest` new case + `kettleWarnings` assertion in the acceptance class | ⚠️ mapper test file exists, add case |
| BOUNDS-01 | Single-bound path byte-identical | regression (golden byte) | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.Scala3TreePicklerTest" --tests "dev.kettle.emitter.*GroundTruthTest" -PscalaTestVersion=3.8.4` + `TastyQueryReadBackTest` + `MirrorAcceptanceTest` | ✅ existing |
| BOUNDS-01 | `MULTIPLE_UPPER_BOUNDS` refusal assertions flipped to positive behaviour | test edit (reviewed) | `GenericSignatureAcceptanceTest`, `UnsupportedFeatureSkipAcceptanceTest`, `KettleTastyPipelineTest`, `KotlinToScala3MapperTest` | ✅ existing, must edit |
| (criterion #4) | Both showcases rebuild green (fast leg); full downstream gate green (fast leg) | phase gate | `./gradlew build --continue -PscalaTestVersion=3.8.4` + showcase rebuild scripts | N/A |

### Sampling Rate
- **Per task commit:** the module-scoped `--tests` command for the file the task touched, fast leg.
- **Per wave merge:** the touched module's full `./gradlew :<module>:test -PscalaTestVersion=3.8.4`, plus
  the golden-byte guard set (`Scala3TreePicklerTest`, `*GroundTruthTest`, `TastyQueryReadBackTest`,
  `MirrorAcceptanceTest`).
- **Phase gate (closing plan):** `./gradlew build --continue -PscalaTestVersion=3.8.4` green + both
  showcases rebuilt on the 3.8.4 consumer leg. Provisional BOUNDS-01 tick ("Validated (fast leg)").
- **Deferred to Phase 18:** both-legs full gate, both-legs regression guard, both-legs showcase rebuild.

### Wave 0 Gaps
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundGroundTruthTest.kt`
      (MEASUREMENT ONLY, no req ID) — native `T <: A & B`, `T <: A & B & C`, `class C[T <: A & B]` tag
      trees on both legs + a native-construction execution assertion pinning the value the acceptance test
      must reproduce.
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MultipleUpperBoundsAcceptanceTest.kt` —
      rung-3: class multi-bound + method f-bound multi-bound + one-bound-only negative control + bad-bound
      refusal, dual-channel under `-Werror`.
- [ ] `KotlinToScala3MapperTest` — flip `type parameter with two non-Any upper bounds skips the whole class
      with a diagnostic` (`:158-181`) to assert the intersection `Scala3TypeParam` shape; add a
      one-bad-bound-still-refused case.
- [ ] `GenericSignatureAcceptanceTest` — replace `REFUSED_SOURCE` / test `a higher-kinded declaration is
      refused…` (`:63-76`, `:233-265`) with either a positive assertion or a different still-refused
      construct (its KDoc mandates "do not simply delete the negative case").
- [ ] `UnsupportedFeatureSkipAcceptanceTest` — replace `mixedFixture`'s `where T : Named, T : Aged` and the
      `warning.contains("multiple upper bounds")` assertion (`:39-58`, `:90-100`) with a genuinely
      still-refused construct (reified type param, value class, `Raise` surface).
- [ ] `KettleTastyPipelineTest` — replace the `where T : Named, T : Aged` fixture in `an unrepresentable
      declaration is reported as a warning…` (`:244-269`).
- [ ] Framework install: none — JUnit Jupiter already wired everywhere.

## Sources

### Primary (HIGH confidence — read directly from this repo's source, 2026-09-03)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:97-118` — `KTypeParam.upperBounds: List<KTypeRef>`
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt:40-75` — `MULTIPLE_UPPER_BOUNDS` (`:69`), the "retained deliberately unused" precedent (`:46`, `:58-66`)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:37-126` — `Scala3TypeRef` invariants, `Scala3TypeParam` (singular `upperBound`)
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:303,370,557-570` — `toKTypeParam`, `superTypes.map`, two call sites
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:378,625,797-805,997,1205-1268` — `mapTypeParam`, its 3 callers, `typeParamIsMappable`, the `MULTIPLE_UPPER_BOUNDS` refusal, `refuse`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:190-256` — `unrepresentableReason` / `unrepresentableConstruct` (per-bound)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:116-142,242-248,300,505-513,794-881,907-949,1006-1015` — `pickleClass`, `pickleParents` (mixins via `identTpt`, NOT `ANDtype`), the 3 type-param writers, `typeRef`'s `requireNotNull(owner)`, `requireSupportedReference`
- `grep -rn "ANDtype\|ANDtpt" kettle-tasty-emitter/src/main` — **zero hits** (the CONTEXT.md "already used" note is wrong)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt:349-395` — `METHOD_TYPEPARAM_TAGS`, `BOUNDED_METHOD_TYPEPARAM_TAGS` (real-scalac single-bound golden)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt:115-145` — TYPEBOUNDS / TYPEBOUNDStpt structural guards
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt:177-227` — method-level TYPEPARAM shape guard
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericSignatureAcceptanceTest.kt:50-76,233-265` — the `combine` refusal fixture + test
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsupportedFeatureSkipAcceptanceTest.kt:26-125` — `mixedFixture`, the 3 tests, the `"multiple upper bounds"` assertion
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KettleTastyPipelineTest.kt:244-269` — the pipeline refusal test
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt:140-181,355-371` — the unit refusal test + the single-bound-maps case
- `/Users/bartlomiejkozak/IdeaProjects/scala3/scala3/tasty/src/dotty/tools/tasty/TastyFormat.scala:125-185,603-608,850-855` — `ANDtype` (165), `TYPEBOUNDStpt` (164), `TYPEBOUNDS` (163) grammar
- `.planning/config.json` — `workflow.nyquist_validation: true`
- `.planning/STATE.md` § "v1.1 Phases 14-17 — fast-leg-only execution"; § "Row 27 / GENINFER-01 spike verdict"

### Secondary (MEDIUM confidence)
- `.planning/research/{STACK,ARCHITECTURE,FEATURES,SUMMARY}.md` — milestone-planning notes; corroborate
  "`ANDtype` 165", "3 call sites `classLevelTypeParam` / `constructorLevelTypeParam` /
  `selfAwareConstructorLevelTypeParam`", "one pickler branch + model shape + lift the mapper refusal", and
  the open question "`ANDtype` direct vs `REFINEDtpt` wrapper". These are older estimates, not measurements.

### Tertiary (LOW confidence — flagged for the ground-truth plan)
- Exact byte shape scalac accepts for `ANDtype` in `TYPEBOUNDStpt` hi-position (wrapped vs unwrapped
  operands; direct vs framed). — Open Question 1.
- Whether a single-bound class-level f-bound currently throws vs is refused. — Open Question 3.
- Whether `kotlin.Comparable` / `java.io.Serializable` map cleanly as bounds. — Open Question 4 (expected
  yes).

## Metadata

**Confidence breakdown:**
- Extraction completeness (no `kettle-model`/plugin work): HIGH — `upperBounds` is a `List`, line-cited,
  two call sites checked.
- Mapper change surface (one `when` branch + `typeParamIsMappable`): HIGH — read the whole `mapTypeParam`
  and both refusal sites.
- Pickler: `ANDtype` is a new use site, 3 duplicated call sites, no shared helper: HIGH — grep + read all
  three functions.
- `ANDtype` binary / left-nesting for 3+: HIGH from the TASTY grammar; MEDIUM that scalac accepts Kettle's
  unwrapped form directly — that is the ground-truth plan's job.
- f-bound boundary (class-level self-ref throws, method-level works): MEDIUM-HIGH — derived from
  `typeRef`'s `requireNotNull(owner)` and the `constructorLevelTypeParam(owner = null)` call site, plus
  GENINFER-01's verdict; the ground-truth plan should confirm the exact failure mode.
- Which test assertions must flip: HIGH — all four files read directly.

**Research date:** 2026-09-03
**Valid until:** Structural findings (extraction complete, single mapper site, 3 duplicated pickler sites,
no existing `ANDtype`) are effectively permanent architecture facts. The unmeasured `ANDtype` byte shape is
"valid until the ground-truth plan runs" — this phase's own first plan.
