# Phase 104: html-receiver-constructor-parameter-mismatch-fix - Research

> **Planning-time corrections (2026-10-24, by source read; the PLAN objectives, not this file, are what executors
> follow):** (1) the proposed top-level `acceptAnyCrate`/`acceptAnySink` functions in `Variance.kt` would break
> `MetadataModuleExtractionTest` (it asserts `Variance.kt` has no top-level functions) -- the plans use member
> functions on a new `StarProbe` class; (2) explicit covariant bounds are NOT substituted (only "bounded only by
> `Any`"); (3) `kotlin`/`kotlin.*` targets are excluded on both paths (the IR path sees built-in type parameters the
> metadata path cannot resolve, and their Scala-side mappings such as `java.util.List` are invariant); (4) the rule
> is all-or-nothing per reference, so no new partial-arity applied type is created.

**Researched:** 2026-10-24
**Domain:** Kettle's Kotlin-metadata extraction layer (`kettle-metadata-frontend`, mirrored in
`kettle-compiler-plugin`'s IR extractor) — how a Kotlin star projection (`*`) inside a generic type argument
list is carried (or dropped) into `kettle-model`'s `KTypeRef`, and how that choice determines whether the
derived Scala 3 TASTY type for the argument is a legally-applied generic type.
**Confidence:** HIGH — the real constructor's generic signature was measured directly with `javap -v`
(`Signature` attribute) against the pinned, unmodified `kotlinx-html-jvm:0.12.0` jar; the class's own declared
variance was measured directly by reading its real `@kotlin.Metadata` annotation through `kotlin-metadata-jvm`
2.4.0 (the exact library/version this repo already depends on); and the exact root-cause lines, the exact
downstream convergence points, and the exact already-wired regression-test home were all located by direct
source read, not assumption.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None recorded as a `## Decisions` section — 104-CONTEXT.md uses a `Claude's Discretion` framing instead (see
below). Nothing is locked beyond the phase's own ROADMAP.md Goal/Success Criteria.

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/engine-fix phase, same shape as
Phase 103 and v0.16's own gap-fix phases (95-102), none of which used `/gsd:discuss-phase`. Success criteria
are entirely technical (JVM descriptor / mapper-pass correctness, real-scalac/real-JVM execution), with no
user-facing behavior to design.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.

### Explicit scope guard (from 104-CONTEXT.md's Specific Ideas)
Independent of Phases 103, 105-107 — no shared file or mechanism was found with any of them during
roadmapping. Not assumed to be the same file Phase 103 touched (`RuntimeBackingSpec.kt`'s
`buildDefaultForwarder`): that fix erases a bounded METHOD type parameter's receiver to its bound inside a
`$default` bridge descriptor; this phase's bug is a dropped type ARGUMENT on an ordinary constructor
parameter's type reference, a structurally different mechanism, confirmed below to live in a different
module entirely (`kettle-metadata-frontend`/`kettle-compiler-plugin`, not `kettle-tasty-emitter`).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| HTMLDSL-06 | Reaching `kotlinx-html`'s `body` via a directly-constructed `HTML` receiver, currently blocked by an unrelated derived-constructor parameter-type mismatch, resolves correctly from a real Scala 3 caller against the real published jar. | Root cause measured and pinned to exact lines in BOTH `MetadataTypeMapper.classifierRef` (`kettle-metadata-frontend`) and `IrModuleExtractor.toKotlin` (`kettle-compiler-plugin`): a Kotlin star projection (`*`) in a type-argument list is dropped entirely rather than substituted, so `TagConsumer<*>` arrives at the emitter with `typeArguments = []`, which the pickler then writes as an *unapplied* (non-generic-looking) `TYPEREF` instead of an `APPLIEDtype`. `TagConsumer`'s own type parameter is confirmed (direct metadata read) to be declared `out R` with no explicit bound, and Kettle already translates that into a real Scala `+R` on its own derived `TagConsumer` trait — so substituting the star with the type parameter's own upper bound (`kotlin.Any`, the existing fallback for "no explicit bound") is a sound, already-precedented fix that needs **no** new TASTY mechanism, no new model field, and is confirmed by direct code read to leave JVM-descriptor erasure and every other `isApplied` consumer unaffected. |
</phase_requirements>

## Summary

The real, published `HTML` class's constructor is `(Map<String,String>, TagConsumer<?>, String)` — `javap -v`
confirms its `Signature` attribute reads `(...;Lkotlinx/html/TagConsumer<*>;...)V`, a **star-projected**
(wildcard) argument, not `TagConsumer<String>` as the roadmap's own prose implies. The roadmap's "carries its
real `TagConsumer[String]`-shaped type" sentence describes the *value* a real caller would pass (obtained
from `createHTML()`), not the parameter's own declared type — 102-GATE-EVIDENCE.md's own wording is the
accurate one: the derived parameter is mapped as "a bare, unparameterized `TagConsumer`", which a real
`TagConsumer[String]` value does not satisfy.

Both of Kettle's producer-side type extractors — `MetadataTypeMapper.classifierRef`
(`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt:246-252`, the path
actually exercised when deriving a pre-compiled jar like `kotlinx-html-jvm`) and `IrModuleExtractor.toKotlin`
(`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:615-627`, the path
exercised when Kettle's own plugin compiles Kotlin source) — **deliberately drop a star projection** from a
type reference's `typeArguments` list (`projection.type?.toKotlin()` / `it.typeOrNull?.toKotlin()`, both
`null` for `*`, both filtered out by `mapNotNull`). The code comments at both sites explicitly say this
mirrors the other path. For `TagConsumer<*>`, this collapses a 1-argument reference to a 0-argument one.

That 0-argument list then makes `Scala3TypeRef.isApplied` (`kettle-model/.../Scala3Tree.kt:73`,
`typeArguments.isNotEmpty()`) false for this reference everywhere downstream — `Scala3TypeMapping.toScala3()`
just maps the (empty) list recursively, so nothing in `kettle-mapper` repairs it. `Scala3TreePickler.typeRef`
(`kettle-tasty-emitter/.../Scala3TreePickler.kt:1227-1233`) branches on exactly this flag: `isApplied == true`
emits an `APPLIEDtype`/`APPLIEDtpt` node (tycon + one child per type argument); `isApplied == false` emits a
plain, unapplied `TYPEREF` to the class symbol itself. For a genuinely non-generic class this is correct; for
`TagConsumer` (a real one-type-parameter interface) it emits a reference to the bare type constructor instead
of a properly-applied `*`-kinded value type — this is the measured mechanism behind 102-03's "bare,
unparameterized `TagConsumer`" finding, confirmed (not merely re-cited) by this research.

**The fix needs no new TASTY tag, no new model field, and no emitter change.** `TagConsumer<R>`'s own `R` is
declared `out R` (covariant) with no explicit upper bound — confirmed by reading the real
`@kotlin.Metadata` annotation on the jar's own `TagConsumer.class` through `kotlin-metadata-jvm` 2.4.0 (the
library this repo already depends on for metadata extraction). Kettle already translates a Kotlin
declaration-site `out`/`in` into a real Scala 3 `+`/`-` TASTY flag on the corresponding class-level type
parameter (`KotlinToScala3Mapper.kt:2358-2359`, `Scala3TreePickler.kt:1085-1093`), so Kettle's own derived
`TagConsumer` trait is already declared `trait TagConsumer[+R, ...]`. Under ordinary Scala 3 covariance,
`TagConsumer[String] <: TagConsumer[Any]`. So the right fix is: **when extraction encounters a star
projection whose target type parameter is covariant, substitute that parameter's own upper bound (`kotlin.Any`
when none is declared — the exact fallback `KotlinToScala3Mapper.kt:2340` already uses for an unbounded
parameter's own declaration-site bound) instead of dropping the argument.** This keeps `typeArguments.size`
correctly at 1, flips `isApplied` to true, and the already-built, already-tested `appliedType`/`selfAwareApplied`
machinery (built for ordinary applied generics like `Box<String>`) picks up the rest for free. Direct reading
of both JVM-descriptor erasure functions (`JvmDescriptors.descriptorOf` and its hand-synced duplicate
`JvmErasure.descriptorOf`) confirms their applied/unapplied branches for a non-`Array` head *already converge
to the identical descriptor* (`L<package>/<simpleName>;`), so this fix is JVM-descriptor-safe by construction
— confirmed by reading, not merely assumed.

**Primary recommendation:** in `MetadataTypeMapper.classifierRef` (reordering the existing classifier
resolution to run *before* the `typeArguments` computation, since the fix needs the resolved target class's
own `KmClass.typeParameters` at that point) and in `IrModuleExtractor.toKotlin` (no reordering needed — the
resolved `classSymbol` is already available before `typeArguments` is computed there), replace the
`mapNotNull`-based drop with a position-preserving transform: for each argument slot, if the projection is a
real type, map it as today; if it is a star, look up the *target class's own* type parameter at that
position and substitute its upper bound (covariant) or `kotlin.Nothing` (contravariant); for an invariant star
(no safe single substitute exists), leave today's drop behavior unchanged and record it as a named residual
gap — no fixture in this phase's measured scope needs it.

## Standard Stack

Not applicable in the usual library/framework sense — this is an internal Kotlin-metadata-extraction fix
inside Kettle's own `kettle-metadata-frontend` and `kettle-compiler-plugin` modules. No new dependency,
library, or tool is introduced; `kotlin-metadata-jvm` (used below only to *measure* the real jar's variance,
read-only, from this research) is already a `kettle-metadata-frontend` production dependency at the pinned
`2.4.0`.

### Core

| Component | Location | Purpose | Why this one |
|-----------|----------|---------|---------------|
| `MetadataTypeMapper.classifierRef` | `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt:245-293` | Builds a `KTypeRef` for a classifier-typed use site read from pre-compiled Kotlin metadata — the path actually exercised when deriving `kotlinx-html-jvm:0.12.0` | This is where the star projection for `HTML`'s real `consumer: TagConsumer<*>` parameter is dropped **today**; it is the path this phase's own real-jar success criteria exercise |
| `IrModuleExtractor.toKotlin` (private `IrType.toKotlin`) | `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:615-627` | The mirror extraction for Kotlin *source* compiled through Kettle's own IR plugin | `MetadataTypeMapperImpl`'s own KDoc and inline comments explicitly say this structurally mirrors `IrModuleExtractor` — both must be fixed together or `DifferentialEquivalenceTest` (below) will measure a real divergence |
| `Scala3TypeRef.isApplied` | `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:73` | `typeArguments.isNotEmpty()` — the single flag the pickler branches on | Confirmed by reading every one of its 7 call sites across `kettle-mapper`/`kettle-tasty-emitter`: none of the OTHER consumers of this flag are affected by this fix (see Architecture Patterns) |
| `Scala3TreePickler.typeRef` / `appliedType` | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:1227-1317` | Emits `APPLIEDtype`/`APPLIEDtpt` when `ref.isApplied`, a plain `TYPEREF` otherwise | Already fully supports an ordinary applied generic; **no change needed here at all** once `typeArguments` carries the right arity |

### Supporting

| Component | Location | Purpose | When relevant |
|-----------|----------|---------|----------------|
| `JvmDescriptors.descriptorOf` / its hand-synced duplicate `JvmErasure.descriptorOf` | `kettle-tasty-emitter/.../classfile/JvmDescriptors.kt:136-186`, `kettle-mapper/.../JvmErasure.kt:79-117` | JVM erasure computation | Read in full and confirmed: for a non-`Array` head, the `isApplied == true` branch recurses with `typeArguments = emptyList()` and lands in the *same* `else` branch the `isApplied == false` case already uses — so making `TagConsumer<*>` "applied" does not change its erased descriptor (`Lkotlinx/html/TagConsumer;`) at all. Confirmed safe, not touched by this fix. |
| `KotlinToScala3Mapper.kt:2252-2340` (`KTypeParam.map`) | `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` | Maps a type parameter's own *declaration-site* bounds (and the existing `upperBound = mapped.firstOrNull() ?: Scala3TypeRef.ANY` fallback) | This is the **existing, already-precedented convention** this fix's own "substitute `kotlin.Any` when unbounded" rule mirrors — not touched by this fix (operates on a different code path: a type PARAMETER's own bounds, not a use-site reference's type ARGUMENTS), confirmed by reading, since `TagConsumer`'s own `R` has an empty `upperBounds` list regardless of this fix |
| `DifferentialEquivalenceTest` | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt` | Compiles `kettle-testkit/src/coreFixture/kotlin/kettle/core/*.kt` ONCE through the real IR path (the "oracle"), re-reads the SAME `.class` output through the metadata front-end, and diffs the two `KModule` trees field-by-field | Already exists, already wired, and `typeArguments` has no listed expected-divergence row — so it already enforces IR/metadata parity for this exact fix, for free, IF the shared fixture (`Variance.kt`, below) is extended with a star-projected use site |

### Alternatives Considered

| Instead of | Could use | Tradeoff |
|------------|-----------|----------|
| Substituting the star with the type parameter's own covariant upper bound (`kotlin.Any`/explicit bound) | Inventing a genuine Scala 3 existential/wildcard TASTY encoding (`TagConsumer[?]`, a `TYPEBOUNDS`-as-type-argument node) | Measured (`grep` across the whole emitter) that **no such mechanism exists anywhere in this codebase today** — it would be new, unmeasured TASTY-format work (needing a fresh ground-truth ground-truth ScalaOracle dump of a real `scalac`-compiled wildcard use site, in the same style as `ArrowShapeGroundTruthTest`/`GenericTypeAliasGroundTruthTest`). The upper-bound substitution is sound (covariance makes `TagConsumer[String] <: TagConsumer[Any]`), already-precedented, and fully reuses existing, already-tested pickler code — recommended over inventing a new mechanism for a construct this phase's own measured scope does not require. |
| Fixing both `MetadataTypeMapperImpl` and `IrModuleExtractor` together | Fixing only `MetadataTypeMapperImpl` (the path this phase's real-jar criteria actually exercise) | `DifferentialEquivalenceTest` diffs the two trees field-by-field with no expected-divergence row for `typeArguments`; fixing only one side risks a fresh, real test failure the moment the shared `Variance.kt` fixture (or any other coreFixture file) is extended with a star-projected use site. Fixing both, in the same mechanism, at the same time, is cheap (the IR side needs zero reordering, confirmed below) and keeps the two paths honestly in sync, matching `kettle-derivation-model-rules`' own "producer and consumer parity tests stay green" instruction. |

**Installation:** None — no new dependency.

**Version verification:** Not applicable (internal fix, no external package version to pin). The `javap` and
`kotlin-metadata-jvm` measurements below used the exact versions already pinned in this repo
(`org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0`, `org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.0`) — no
version drift risk.

## Architecture Patterns

### Ground-truth measurement 1: the real compiled constructor's generic signature

Direct `javap -v` on the pinned, unmodified `kotlinx-html-jvm-0.12.0.jar`
(`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-html-jvm/0.12.0/
5848165ef07532e4b72919ac26f527c0835b7555/kotlinx-html-jvm-0.12.0.jar`, class `kotlinx/html/HTML.class`):

```
public kotlinx.html.HTML(java.util.Map<java.lang.String, java.lang.String>, kotlinx.html.TagConsumer<?>, java.lang.String);
  descriptor: (Ljava/util/Map;Lkotlinx/html/TagConsumer;Ljava/lang/String;)V
  Signature: #9  // (Ljava/util/Map<Ljava/lang/String;Ljava/lang/String;>;Lkotlinx/html/TagConsumer<*>;Ljava/lang/String;)V
```

The real second parameter is `TagConsumer<*>` — Kotlin's star projection, a genuine wildcard, **not**
`TagConsumer<String>`. (ROADMAP.md's own Goal sentence for this phase, "carries its real
`TagConsumer[String]`-shaped type", describes the VALUE a caller passes, e.g. from `createHTML()`, not this
parameter's own declared type; 102-GATE-EVIDENCE.md's phrasing — "a real `TagConsumer[String]` value does not
satisfy" the derived parameter — is the measurement-accurate framing, now independently re-confirmed.)

### Ground-truth measurement 2: `TagConsumer`'s own declared variance and bound

The jar's own `@kotlin.Metadata` annotation, read through `kotlin-metadata-jvm:2.4.0` (the exact version this
repo's `kettle-metadata-frontend` module depends on — `KotlinClassMetadata.readStrict(klass.getAnnotation
(Metadata::class.java))`), not inferred from Java-visible bytecode alone:

```
Class: kotlinx/html/TagConsumer
TypeParam id=0 name=R variance=OUT upperBounds=[]
Ctor (HTML)
  param consumer classifier=Class(name=kotlinx/html/TagConsumer) args=[null:STAR]
```

`R` is `KmVariance.OUT` (Kotlin `out R`, covariant) with **no explicit upper bound** (Kotlin's implicit bound
for an unconstrained type parameter is `Any?`; the metadata itself carries an empty list, not an implicit
`kotlin/Any?` entry). `HTML`'s own `consumer` constructor parameter's single type argument is confirmed to be
a real star projection (`variance=null`, `type=STAR`) at the metadata level too, consistent with measurement 1.

### The drop, at both producer paths

```kotlin
// Source: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt:246-252
private fun classifierRef(name: ClassName, type: KmType): KTypeRef {
    val (packageName, simpleName) = splitClassName(name)
    val typeArguments = type.arguments.mapNotNull { projection ->
        // `KmTypeProjection.STAR` (`*`) has a null `.type` and is DROPPED here, mirroring IR's own
        // `typeOrNull == null` drop for a star projection.
        projection.type?.toKotlin()
    }
    // ... `resolved`/`kmClass` (the TARGET class's own type parameters) are computed AFTER this point today
```

```kotlin
// Source: kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:615-627
private fun IrType.toKotlin(): KTypeRef {
    val classifier = classifierOrNull
    if (classifier is IrTypeParameterSymbol) { return KTypeRef.typeParameter(classifier.owner.name.asString()) }
    val classSymbol = classOrNull ?: error("...")   // <-- already resolved HERE, before typeArguments below
    val classId = classSymbol.owner.classIdOrFail
    val typeArguments = (this as? IrSimpleType)?.arguments.orEmpty()
        .mapNotNull { it.typeOrNull?.toKotlin() } // star projections (typeOrNull == null) are dropped
    return KTypeRef(...)
}
```

Zero existing tests exercise either drop (`grep -rn "KmTypeProjection.STAR"` across the whole repo matches
only this one comment) — this is genuinely untested code today, a real Wave-0 gap, not a case of an existing
pinned test that needs updating.

### Why the drop breaks the derived TASTY type

```kotlin
// Source: kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:73
val isApplied: Boolean get() = typeArguments.isNotEmpty()
```

```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:1227-1233
private fun typeRef(ref: Scala3TypeRef, owner: Scala3ClassDef?, semantic: Boolean = false): ByteArray {
    if (ref.isApplied) return appliedType(ref, owner, semantic)
    // ... else: a plain, unapplied TYPEREF to the class symbol itself
}
```

With `typeArguments = []` for `TagConsumer<*>`, `isApplied` is false, so the pickler never emits the
`APPLIEDtype`/`APPLIEDtpt` wrapper at all — the TASTY parameter type is a bare reference to the `TagConsumer`
*type constructor* symbol itself, not a properly `*`-kinded applied value type. This is precisely "a bare,
unparameterized `TagConsumer`": structurally ill-kinded for a value-type position, and not something a real
`TagConsumer[String]` value can satisfy under Scala 3's own kind rules.

### Confirmed safe: every OTHER consumer of `isApplied`

Read in full, all 7 call sites across the codebase:

- `JvmDescriptors.descriptorOf` / `JvmErasure.descriptorOf` (JVM erasure, two hand-synced duplicate
  functions): for a non-`Array` head, the `isApplied == true` branch strips `typeArguments` and recurses,
  landing in the exact same `else` branch the `isApplied == false` case already uses. Both converge to
  `L<package>/<simpleName>;`. **Confirmed unaffected.**
- `Scala3TreePickler.selfBoundType` / `requireSupportedReference` / `selfAwareApplied` (×2 more call sites):
  these all gate on `ref.isApplied` to decide tree shape for an ALREADY-applied reference (e.g. a
  self-referencing class bound `Sorter<T : Comparable<T>>`). `TagConsumer`'s own star-substituted reference
  is a plain, non-self-referencing applied type — none of these special-cased branches fire for it.
- `KotlinToScala3Mapper.kt:2277-2278` (the class-level F-bound-detection guard, `mapped.any { it.isApplied }`):
  operates on a type PARAMETER's own **declaration-site** `upperBounds` list (e.g., does `T`'s own bound look
  like `Comparable<T>`?) — a structurally different code path from a value reference's **use-site**
  `typeArguments`. `TagConsumer`'s own `R` has an empty `upperBounds` list regardless of this fix, so this
  guard's input is completely unchanged by it. **Confirmed unaffected by direct reading.**

### Anti-Patterns to Avoid

- **Treating the arity-shortfall as "detect an all-star generic and special-case it."** A multi-argument
  generic with a star in a NON-trailing or NON-first position (e.g. a hypothetical `Map<String, *>`) is
  mis-handled by `mapNotNull` TODAY in exactly the same silent way — any star anywhere in the list, not only
  "all stars", shifts every later argument's position. The fix must use a position-preserving transform
  (`mapIndexed`/`withIndex`), substituting independently per slot from the TARGET class's own type parameter
  at that index, not a blanket "if the whole thing is a star, treat specially" branch.
- **Substituting the INVARIANT case with an approximate bound anyway.** For an invariant star-projected
  parameter there is no sound single-type substitute (unlike covariant/contravariant, where the class's own
  declared bound/`Nothing` is always safe). No fixture in this phase's measured scope needs this; leave
  today's drop behavior unchanged for the invariant case and record it as a named residual gap rather than
  silently widening scope with an unsound substitution.
- **Fixing only one of the two extraction paths.** `DifferentialEquivalenceTest` diffs the two paths'
  `KModule` output field-by-field with no expected-divergence row for `typeArguments`; an asymmetric fix is a
  real, measured regression risk the moment the shared fixture gets a star-projected use site (see Code
  Examples).
- **Reaching into `kettle-tasty-emitter`'s pickler at all.** Confirmed by reading every `isApplied` call site:
  once `typeArguments` carries the right arity, the existing `appliedType`/`selfAwareApplied` machinery
  already handles the rest correctly — this is NOT a pickler bug, despite 102-03's own framing naming the
  *symptom* ("a bare, unparameterized `TagConsumer`") at the TASTY level.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Deciding what a star-projected generic argument should resolve to | A new "wildcard"/"existential" `KTypeRef`/TASTY concept | The target type parameter's own already-modeled `KVariance` + `upperBounds` (metadata) / `.variance` + `.superTypes` (IR) — exactly the fields `KTypeParam.map`'s own `upperBound = mapped.firstOrNull() ?: Scala3TypeRef.ANY` fallback (`KotlinToScala3Mapper.kt:2340`) already reads for a *different* purpose (a parameter's own declaration-site default) | Kotlin's own semantics already define what `*` means for a declared-variance type parameter (covariant → its upper bound, contravariant → `Nothing`); Kettle already carries and translates that variance correctly end to end (confirmed: `KVariance.OUT` → Scala `+R` → real `COVARIANT` TASTY flag) — reusing it needs no new concept, only not throwing the information away at extraction |

**Key insight:** this is not a missing feature; it is a premature drop of information Kettle already computes
and carries correctly everywhere else. The fix restores an already-resolvable fact (the target class's own
type-parameter variance, resolved at the exact call site that currently drops it) instead of inventing new
machinery.

## Common Pitfalls

### Pitfall 1: Assuming the fix belongs in `kettle-tasty-emitter` because the symptom appears at the TASTY level
**What goes wrong:** 102-03's own framing ("the derived `HTML` constructor's own second parameter being
mapped as a bare, unparameterized `TagConsumer`") is a TASTY-level description, which invites looking at
`Scala3TreePickler` first.
**Why it happens:** the visible symptom (a type-mismatch compile error against a bare `TagConsumer`) only
appears once the TASTY is read back by `scalac`; the actual information loss happened two layers earlier, at
extraction.
**How to avoid:** trace `ref.isApplied`'s only input (`typeArguments.isNotEmpty()`) back to where
`typeArguments` is first populated for this exact reference — both producer paths, confirmed by direct read,
not the pickler.
**Warning signs:** a candidate fix that touches `Scala3TreePickler.kt` without first confirming (via a unit
test on `MetadataTypeMapperImpl`/`IrModuleExtractor` alone, with no pickling involved) that `typeArguments` itself
is wrong.

### Pitfall 2: Fixing the metadata path's `classifierRef` in place, without reordering
**What goes wrong:** the fix needs the TARGET class's own resolved `kmClass.typeParameters` (to read each
star slot's variance/bound) — but in `MetadataTypeMapper.classifierRef` today, `resolved`/`kmClass` is
computed AFTER `typeArguments` (lines 248 vs. 260-266). A naive inline fix at line 248 would reference
`kmClass` before it exists.
**Why it happens:** the function's current top-to-bottom order happens to work for the drop-only behavior,
which never needed cross-class information.
**How to avoid:** move the classifier resolution (`resolved`/`kmClass`) to run BEFORE the `typeArguments`
computation in this one function. `IrModuleExtractor.toKotlin` needs NO such reordering — `classSymbol` is
already resolved before its own `typeArguments` line (confirmed by direct read, see Architecture Patterns).
**Warning signs:** a compile error referencing `kmClass`/`resolved` as not-yet-initialized, or (worse) a
silent `null`/fallback substitution because the lookup ran against an uninitialized or wrong value.

### Pitfall 3: Assuming `kotlin-metadata-jvm`'s `KmTypeParameter.upperBounds` is non-empty for an unconstrained parameter
**What goes wrong:** code that assumes "no explicit bound" means "one implicit `kotlin/Any?` entry" (the way
some other metadata APIs model implicit bounds) would read `upperBounds.first()` and crash or silently
misbehave.
**Why it happens:** Kotlin's own *semantic* unconstrained bound is `Any?`, but `kotlin-metadata-jvm` does NOT
materialize that as a list entry — measured directly (`TagConsumer`'s own `R`: `upperBounds=[]`).
**How to avoid:** use `upperBounds.firstOrNull() ?: <substitute for kotlin.Any>`, mirroring
`KotlinToScala3Mapper.kt:2340`'s own already-correct `mapped.firstOrNull() ?: Scala3TypeRef.ANY` idiom exactly
— at the KOTLIN-model level this phase's fix operates at, synthesize a `KTypeRef(packageName = "kotlin",
simpleName = "Any")` (the literal shape `KModuleNormalizer.kt:270` already uses elsewhere), which then flows
through the EXISTING, unmodified `kotlin.Any` → `scala.Any` mapping with no special-casing.
**Warning signs:** a `NoSuchElementException` on `upperBounds.first()`, or a test asserting an upper bound
exists for a plain unconstrained `out T` parameter.

### Pitfall 4: Assuming the HTML/body call-shape sequencing just works once the type mismatch is fixed
**What goes wrong:** `HTML(...)` is normally constructed indirectly by `createHTML().html { ... }`, which
likely performs lifecycle bookkeeping (`onTagStart`/visiting) around the raw constructor call that a bare
`new HTML(...)` from Scala would skip.
**Why it happens:** this research confirmed the TYPE-level root cause and fix with HIGH confidence, but did
NOT execute a real end-to-end "construct `HTML` directly, then call `.body{...}`, then read back real
rendered content" round trip on a real JVM — that is Success Criterion 2/3's own job, deliberately left to the
plan's RED-first measurement step.
**How to avoid:** the plan's first task should write the real consumer fixture (see Code Examples) and
observe EXACTLY what fails before the fix (the measured type-mismatch compile error, per Success Criterion 2's
own wording) and what the correct post-fix runtime value is, rather than assuming today's measured type-level
root cause is the ONLY thing standing between direct construction and working output.
**Warning signs:** the fixture compiles after the fix but produces empty/wrong rendered HTML at runtime
(a second, closely-related but distinct lifecycle gap, not this phase's own named root cause).

## Code Examples

### The exact RED-first unit-level fixture shape to write (mirrors `MetadataTypeMappingTest.kt`'s own existing idiom)

```kotlin
// Source: direct read of kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt
// (existing idiom, e.g. "Crate's type parameter is OUT and Sink's is IN, carried verbatim"), adapted to a
// star-projected USE SITE of the SAME already-shared coreFixture classes (Crate<out T>, Sink<in T>).
@Test
fun `a star-projected argument against a covariant type parameter substitutes its upper bound, not drop`() {
    // Requires a new star-projected use site added to kettle-testkit/src/coreFixture/kotlin/kettle/core/Variance.kt,
    // e.g. `fun acceptAnyCrate(c: Crate<*>): Int = 1` — a function whose parameter type is the star-projected
    // reference this phase's fix targets.
    val fn = index.kmClassOf("kettle/core/VarianceKt")!! // or wherever the new top-level fun lands
    val param = fn.functions.single { it.name == "acceptAnyCrate" }.valueParameters.single()

    val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { param.type.toKotlin() } }

    // BEFORE the fix: KTypeRef(packageName = "kettle.core", simpleName = "Crate", typeArguments = emptyList())
    // AFTER the fix:  KTypeRef(packageName = "kettle.core", simpleName = "Crate",
    //                           typeArguments = listOf(KTypeRef(packageName = "kotlin", simpleName = "Any")))
    assertEquals(1, ref.typeArguments.size)
    assertEquals(KTypeRef(packageName = "kotlin", simpleName = "Any"), ref.typeArguments.single())
}
```

Mirror the identical shape in `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt`
against the SAME new `Crate<*>` use site, compiled through the real IR path.

### The free parity check: extend the ALREADY-WIRED `Variance.kt` coreFixture

```kotlin
// Source: kettle-testkit/src/coreFixture/kotlin/kettle/core/Variance.kt (existing file, read in full above)
// Add a star-projected use site next to the existing out/in declarations:
fun acceptAnyCrate(c: Crate<*>): Int = 1
fun acceptAnySink(s: Sink<*>): Int = 2
```

Once added, `DifferentialEquivalenceTest`'s existing, already-wired IR-vs-metadata diff
(`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt`) automatically
re-derives both trees and compares `typeArguments` field-by-field — a real, free regression test for BOTH
extraction paths staying in sync, with zero new test infrastructure.

### The real-jar consumer fixture (Success Criterion 3) — mirrors the existing `kotlinx-html-tagconsumer-interface-members` fixture

```scala
// Source: pattern measured from kettle-testkit/src/test/resources/consumerFixtures/
// kotlinx-html-tagconsumer-interface-members/TagConsumerProbe.scala (existing fixture, confirms
// createHTML(true, false) already round-trips as a real TagConsumer[String] from Scala today)
package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
import java.util.Collections

object DirectHtmlReceiverProbe:
  def run: String =
    val tc: TagConsumer[String] = createHTML(true, false)
    val html = new HTML(Collections.emptyMap[String, String](), tc, "")
    html.body(null, (b: BODY) => { b.text("Hi") })
    val result: String = tc.finalize()
    result.contains("<body>Hi</body>").toString
```

Per `kettle-test-authoring`'s "never hand-write `expected.check`" rule: run once with a `PLACEHOLDER` first and
copy the real `actual:`/compile-error text verbatim, for BOTH the pre-fix (`expect` = the measured
type-mismatch compile error) and post-fix (`expect=success`) states, per Success Criterion 2's own explicit
"fails before the fix ... compiles + executes correctly after it" wording — this likely means the SAME
fixture folder's `expect`/`expected.check` flips once, not two separate folders, matching how
`kotlinx-html-hyphenated-facade-string-overload` (Phase 102) was flipped in place rather than duplicated.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| A star projection (`*`) in any type-argument list is dropped unconditionally at both extraction paths, mirrored deliberately between them | A star projection against a KNOWN-VARIANCE (covariant/contravariant) target type parameter is substituted with that parameter's own bound/`Nothing`; an invariant star stays dropped (no safe substitute) | This phase (not yet landed as of this research) | Any class reference using `*` against a covariant or contravariant type parameter anywhere in Kettle's derived surface (not only `kotlinx-html`'s `TagConsumer`) becomes a correctly `isApplied` reference instead of a bare, ill-kinded one — the fix's real reach is almost certainly wider than the one named `HTML` constructor, exactly the same "measure the real blast radius" situation 103-RESEARCH.md's own Pitfall 2 named for a different mechanism. Not measured in this research (no code change made); flagged as an Open Question for the plan to resolve post-fix. |

**Deprecated/outdated:** None — no API is being removed; this restores information that was always
semantically available (the target type parameter's declared variance) but previously discarded.

## Open Questions

1. **How much wider than `HTML`'s one constructor parameter is this fix's real reach?**
   - What we know: the drop happens generically, for ANY star-projected type argument against ANY resolvable
     classifier, at both extraction paths — not specific to `HTML`/`TagConsumer`.
   - What's unclear: how many OTHER derived classes/functions across the libraries Kettle already derives
     (kotlinx-html itself and every other swept library) currently carry a star-projected argument that is
     silently dropped today, and whether any of them are currently WORKING by coincidence (e.g. because the
     dropped argument's target type parameter was never actually exercised by a real consumer call) versus
     silently broken but unmeasured.
   - Recommendation: after implementing the fix, grep a fresh derivation's own `Scala3TypeRef` dumps (or run
     the existing full consumer-proof suites) for any NEWLY-applied reference that previously would have been
     unapplied, and disclose the measured wider reach the same way 103-RESEARCH.md's own Pitfall 2 did for a
     structurally similar wider-than-named blast radius. Not required to block this phase's own named success
     criteria (HTMLDSL-06 only needs the one `HTML`/`TagConsumer` case proven end to end), but should not be
     silently ignored either.

2. **Does the directly-constructed `HTML` + `.body{...}` call sequence need any lifecycle call
   (`onTagStart`/visiting) that `createHTML().html{...}` normally performs implicitly, which a bare `new
   HTML(...)` from Scala would skip?**
   - What we know: `createHTML(true, false)` already round-trips as a real `TagConsumer[String]` from Scala
     today (confirmed by the existing, passing `kotlinx-html-tagconsumer-interface-members` fixture).
   - What's unclear: whether `HTML`'s own `body` extension function (and the `HTMLTag`/
     `CommonAttributeGroupFacade` machinery it's built on) requires any setup beyond the bare constructor call
     to produce real rendered output when driven directly, rather than through `createHTML().html{...}`'s own
     entry point.
   - Recommendation: this is exactly what the plan's own RED-first measurement task should discover by running
     the real fixture (see Code Examples) BEFORE assuming the type-level fix alone is sufficient for a
     passing, value-asserted Success Criterion 3. If a second, lifecycle-shaped gap is found, name it
     separately rather than conflating it with this phase's own measured root cause.

3. **Should the invariant-star residual gap get its own regression tripwire in this phase, even though no
   fixture needs it?**
   - What we know: an invariant star projection has no sound single-type substitute, and this phase's drop
     behavior for that case is unchanged from today.
   - What's unclear: whether leaving it completely silent (no pinned test either way) versus adding one named
     tripwire unit test documenting "invariant star stays dropped, by design, no safe substitute exists"
     better serves a future reader who might otherwise assume the general mechanism now handles ALL variance
     cases.
   - Recommendation: add one small unit test (not a real-jar proof) pinning the invariant case's unchanged
     behavior, per `kettle-test-authoring`'s "known engine gaps in sweep tests: tripwire pins" convention — low
     cost, prevents a future silent regression in either direction.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle |
| Config file | each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no separate test-framework config file |
| Quick run command | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataTypeMappingTest*" --rerun` (metadata-path unit fixture) |
| Full suite command | `./gradlew :kettle-compiler-plugin:test --tests "*DifferentialEquivalenceTest*" --rerun` then `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --tests "*ConsumerFixtureFactoryTest*" --rerun` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| HTMLDSL-06 | A star-projected argument against a covariant/contravariant type parameter substitutes its bound/`Nothing` instead of being dropped (metadata path) | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataTypeMappingTest*" --rerun` | ❌ Wave 0 (new test method; needs a new star-projected use site added to `Variance.kt`) |
| HTMLDSL-06 | The same substitution, IR path (parity with the metadata path) | unit | `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --rerun` | ❌ Wave 0 (new test method, same new `Variance.kt` use site) |
| HTMLDSL-06 | IR-path and metadata-path trees stay structurally identical for the new star-projected use site | differential | `./gradlew :kettle-compiler-plugin:test --tests "*DifferentialEquivalenceTest*" --rerun` | ✅ (existing test, automatically covers the new `Variance.kt` use site once added — no test-code edit needed, only the fixture source) |
| HTMLDSL-06 | A real Scala 3 consumer directly constructs `HTML(...)` and reaches `body`, compiling under `-Werror` and executing on a real JVM with an asserted value, against the real published jar | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` (new `consumerFixtures/kotlinx-html-direct-html-receiver-body` folder) | ❌ Wave 0 (new fixture folder; the RED state — the exact measured pre-fix compile error — must be captured before flipping to `expect=success`) |
| HTMLDSL-06 | Zero regressions across the existing kotlinx-html consumer-proof suite and the broader generic-constructor-parameter test coverage | regression | `./gradlew :kettle-metadata-frontend:test :kettle-compiler-plugin:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test --continue --rerun` | ✅ (existing suites) |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-metadata-frontend:test --tests "*MetadataTypeMappingTest*" --rerun`
- **Per wave merge:** `./gradlew :kettle-compiler-plugin:test --tests "*DifferentialEquivalenceTest*" --tests "*IrModuleExtractorTest*" --rerun` then `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun`
- **Phase gate:** Full suite green before `/gsd:verify-work` — use `--continue` and separately run any module a halted gate does not reach, per `kettle-test-authoring`'s blanket-gate discipline.

### Wave 0 Gaps
- [ ] A new star-projected use site added to `kettle-testkit/src/coreFixture/kotlin/kettle/core/Variance.kt`
  (e.g. `fun acceptAnyCrate(c: Crate<*>): Int = 1`, `fun acceptAnySink(s: Sink<*>): Int = 2`) — the single
  source-level change that unlocks the already-wired `DifferentialEquivalenceTest` parity check for free.
- [ ] A new unit test method in `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt`, mirroring the existing `Crate`/`Sink` idioms, covering the metadata-path substitution.
- [ ] A new unit test method in `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt`, covering the IR-path substitution against the SAME new fixture use site.
- [ ] A new `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body` folder exercising a directly-constructed `HTML` reaching `body` on a real JVM — see Code Examples for the sketch; the exact pre-fix `expect`/measured error text must be captured fresh, per `kettle-test-authoring`'s "never hand-write `expected.check`" rule.

*(Framework itself — JUnit 5 via Gradle — is already fully present repo-wide; no new framework install needed.)*

## Sources

### Primary (HIGH confidence)
- Direct `javap -v` run against the pinned, unmodified `kotlinx-html-jvm-0.12.0.jar`
  (`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-html-jvm/0.12.0/
  5848165ef07532e4b72919ac26f527c0835b7555/kotlinx-html-jvm-0.12.0.jar`), classes `kotlinx/html/HTML.class`
  and `kotlinx/html/TagConsumer.class` — the real constructor's generic `Signature` attribute
  (`TagConsumer<*>`, confirmed star-projected, not `TagConsumer<String>`).
- A throwaway Kotlin script (compiled with this repo's own pinned `build/kettle-kotlinc/2.4.0/kotlinc`,
  classpath `org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.0` — the exact dependency version
  `kettle-metadata-frontend` already uses) that reads `TagConsumer`'s and `HTML`'s real `@kotlin.Metadata`
  annotations through `KotlinClassMetadata.readStrict`, confirming `R`'s `KmVariance.OUT` and empty
  `upperBounds`, and `HTML`'s `consumer` parameter's single argument being a real `KmTypeProjection` star
  (`variance=null`, `type=STAR`). Reverted/discarded after measurement (scratch file, never committed).
- Direct read of `MetadataTypeMapper.kt:1-360` (the metadata-path root cause and its surrounding
  classifier-resolution machinery), `IrModuleExtractor.kt:40-80,560-650` (the mirrored IR-path extraction and
  its own already-correct resolution ordering), `Scala3Tree.kt:33-80` (`Scala3TypeRef`/`isApplied`),
  `Scala3TypeMapping.kt:54-503` (the mapper's recursive, unmodified-needed `toScala3()`), `Scala3TreePickler.kt:
  1227-1370` (`typeRef`/`appliedType`/`requireSupportedReference`, confirmed no change needed),
  `JvmDescriptors.kt:136-199` and `JvmErasure.kt:60-117` (both erasure functions, confirmed convergent/safe),
  and `KotlinToScala3Mapper.kt:2252-2360` (the F-bound guard and the `upperBound ?: Scala3TypeRef.ANY`
  fallback this fix's own substitution mirrors).
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt` (read in full) and
  `kettle-testkit/src/coreFixture/kotlin/kettle/core/Variance.kt` (read in full) — the already-wired
  IR/metadata parity harness and its own shared fixture, confirmed to carry no star-projected use site today.
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt` (read in full,
  first ~60 lines) — the correct RED-first unit-test home for the metadata-path fix, using the SAME
  `Crate`/`Sink` fixture classes.
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-tagconsumer-interface-members/` and
  `kotlinx-html-nested-chain-generic-body-root/` (both read in full) — existing, passing fixture folders
  confirming `createHTML()`'s own round trip to `TagConsumer[String]` already works, and the exact
  `setup.properties`/Scala-source shape to mirror for the new direct-construction fixture.
- `.planning/phases/102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization/102-GATE-EVIDENCE.md`
  — the original disclosed-not-fixed finding's exact wording, re-confirmed (not merely re-cited) by this
  research's own direct measurement.
- `.planning/ROADMAP.md` (Phase 104 section) — read directly, and its own "TagConsumer[String]-shaped" prose
  flagged above as describing the passed VALUE, not the parameter's own declared (star-projected) type;
  corrected against the measured ground truth, not assumed.
- Project skills `.claude/skills/kettle-measurement-first-planning/SKILL.md`,
  `.claude/skills/kettle-derivation-model-rules/SKILL.md`, `.claude/skills/kettle-test-authoring/SKILL.md`,
  `.claude/skills/kettle-finding-triage/SKILL.md` — read in full for project-specific extraction/model/
  fixture conventions this research and the eventual plan must follow.

### Secondary (MEDIUM confidence)
- `TagConsumer<out R>`'s declaration-site covariance, independently corroborated by a Traditional-Chinese
  community blog post describing the same interface before this research confirmed it directly from the real
  jar's own metadata (Primary source above) — kept here only as a secondary cross-check, not relied upon
  alone.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Root cause location and exact fix shape: HIGH — confirmed by direct `javap -v` measurement of the real
  jar's generic signature, direct metadata-level measurement of the target class's own variance/bounds, and
  direct source read of every file in the data-flow path from extraction through pickling.
- JVM-descriptor/erasure safety of the fix: HIGH — confirmed by reading both erasure functions in full and
  tracing that their applied/unapplied branches already converge for a non-`Array` head.
- Full blast radius beyond `HTML`'s one named constructor parameter: MEDIUM — the mechanism is confirmed
  general (any star-projected argument against a resolvable classifier, at both extraction paths), but no
  sweep of every other derived library's own star-projected use sites was run in this research (Open
  Question 1).
- Runtime lifecycle sequencing of a directly-constructed `HTML` + `.body{...}` call: LOW/unmeasured — this
  research confirmed the TYPE-level root cause with real `javap`/metadata evidence but did not execute a real
  compile-and-run round trip; flagged explicitly (Pitfall 4, Open Question 2) as the plan's own first
  measurement task, not assumed solved by this research.

**Research date:** 2026-10-24
**Valid until:** No external dependency is involved (purely an internal, already-committed-codebase fix) and
no external library version drift risk exists (`kotlinx-html-jvm:0.12.0` and `kotlin-metadata-jvm:2.4.0` are
both already pinned in this repo). This research stays valid until the fix lands (at which point it becomes
historical record, same as `103-RESEARCH.md`) or until an unrelated, intervening commit shifts the cited line
numbers in `MetadataTypeMapper.kt`/`IrModuleExtractor.kt`/`Scala3TreePickler.kt`.
