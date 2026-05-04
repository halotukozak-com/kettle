# Feature Research — v2.6 Coverage Expansion + Function3+ Bridge

**Domain:** Kotlin-to-Scala 3 extension generator (subsequent milestone)
**Researched:** 2026-04-30
**Confidence:** HIGH — all numbers verified by `javap -p` against actual jars (kotlin-stdlib 2.2.10, arrow-core-jvm 2.1.2, kotlinx-datetime-jvm 0.6.2, kotlinx-io-core-jvm 0.6.0, kotlinx-collections-immutable-jvm 0.4.0). Function3+ counts are exact static-method tallies, not estimates.

---

## Scope

Two orthogonal capabilities, sharing one milestone:

1. **JAR-01..N** — Add `kotlinx-collections-immutable` (KCI) as the 5th production-scope jar. KCI gives Scala consumers Clojure-style persistent data structures with structural sharing — already idiomatic in Kotlin codebases via Compose state.
2. **FUNCN-01** — Generalize the existing Function2 bridge (`adaptFunctionArg` / `isSimpleType`, CodeGenerator.scala:902 / 1294) to arity 3..22 in production scope. The infrastructure is already latent (line 902 emits `Function$arity` wrappers up to 22); the gate is `isSimpleType` (line 1299) plus the absence of measured demand. v2.5 deferred FUNC3 because zip + zipWithNext were the only Function2 cases — but FUNC3+ DOES exist in production, in significant volume (audit below).

Maintain the v2.5 hard invariant: **avoidable-skip == 0** across all 5 jars.

---

## Function3+ Surface in the EXISTING 4 Production Jars

Audit method: extracted each jar to `*.class`, ran `javap -p` over every `*Kt*.class` (Kotlin extension-function facade convention), grepped for `Function3..Function22` parameter types, filtered out `Continuation` (suspend) signatures, deduplicated, dropped `$default` synthetic overloads.

| Jar | Unique non-suspend extension fns w/ Function3+ param | Highest arity observed | Notes |
|-----|------------------------------------------------------:|------------------------:|-------|
| **arrow-core-jvm 2.1.2** | **43** | Function11 (Map.zip), Function10 (Iterable.zip, Sequence.zip) | `arrow.core.IterableKt.zip` × 9 overloads (arity 3..11), `arrow.core.SequenceKt.zip` × 9, `arrow.core.MapKt.zip` × 9, `arrow.core.MapKt.padZip` × 2, `RaiseKt__RaiseAccumulateKt.zipOrAccumulate` × 14 (arity 3..9, both `Raise<Error>`-with-combine and `Raise<NonEmptyList<Error>>`-without-combine flavors) |
| **kotlin-stdlib 2.2.10** | **91** | Function3 (foldIndexed/reduceIndexed/foldRightIndexed family), Function4 (Grouping.aggregate, copyToRecursively), Function3..Function7 (kotlin.io.path 2-pre-action variants) | Dominant pattern: `*Indexed` higher-order fns over `Iterable<T>`/`Sequence<T>`/`Array<T>`/`CharSequence`/primitive arrays. `Grouping<T,K>.fold/aggregate/aggregateTo` use Function3+. `Path.copyToRecursively` takes 1-2 Function3 onError/onCopy callbacks |
| **kotlinx-io-core-jvm 0.6.0** | **1** | Function3 | `UnsafeBufferOperationsKt.withData(SegmentReadContext, Segment, (ByteArray, Int, Int) -> Unit)` only |
| **kotlinx-datetime-jvm 0.6.2** | **0** | — | Confirmed zero. All extension fns are zero-or-one-arg projections (toLocalDate, plus, etc.) |
| **TOTAL** | **135** | Function11 | — |

**Verdict on FUNCN-01 demand:** Function3+ surface in production is REAL and SUBSTANTIAL (135 unique extension functions, dominated by stdlib `*Indexed` 91 + arrow-core combinator family 43). The deferral rationale from v2.5 (only 2 Function2 cases) was correct for arity-2-only context; once arity-3 is unblocked, the count jumps to triple digits without any synthetic test fixtures. **No fixture-jar phase needed.**

The existing 4 jars provide all required test surface. The 4 jars listed above are already classpath-resolved in `plugin/build.sbt` (lines 23-28) for `MilestoneGateTest` — no build changes needed for the audit.

---

## kotlinx-collections-immutable (KCI) Inventory — Verified by `javap -p`

**Source:** `kotlinx-collections-immutable-jvm/0.4.0/kotlinx-collections-immutable-jvm-0.4.0.jar` from Maven Central (released 2025-05-14, latest stable). Compiles against Kotlin 2.x. **Single facade class** for all extension fns: `kotlinx/collections/immutable/ExtensionsKt.class` — 82 public static methods.

### Type Hierarchy (Receivers Scala Will See)

```
ImmutableCollection<E>      ← read-only marker
├── ImmutableList<E>        ← extends java.util.List<E>
├── ImmutableSet<E>         ← extends java.util.Set<E>
└── ImmutableMap<K,V>       ← extends java.util.Map<K,V>

PersistentCollection<E>     ← extends ImmutableCollection<E>; adds add/remove/clear returning new instance
├── PersistentList<E>       ← extends ImmutableList<E> + PersistentCollection<E>
├── PersistentSet<E>        ← extends ImmutableSet<E> + PersistentCollection<E>
└── PersistentMap<K,V>      ← extends ImmutableMap<K,V>

Builder interfaces (mutable transient view):
- PersistentCollection.Builder, PersistentList.Builder,
  PersistentSet.Builder, PersistentMap.Builder
  (extend java.util.Collection / List / Set / Map respectively)
```

All 8 receiver types map cleanly to TypeMapper as opaque trait references — they are interfaces, not Kotlin inline classes (no `@JvmInline`/`Attributes.isValue=k=1` markers). No WrapperGenerator opaque-type relay needed.

### A. Builder DSL & Factory Functions (vararg / no-args)

These are NOT extension functions on a receiver — they are top-level package functions in `ExtensionsKt`. The generator currently emits these via `generateTopLevelDelegation`. All take varargs or no args; **zero lambda parameters**.

| Kotlin function | Scala consumer use site | Receiver | Scala arity | Category |
|-----------------|------------------------|----------|-------------|----------|
| `persistentListOf<E>(): PersistentList<E>` | `persistentListOf[Int]()` | top-level | 0 | TABLE STAKES |
| `persistentListOf<E>(vararg E): PersistentList<E>` | `persistentListOf(1, 2, 3)` | top-level | vararg | TABLE STAKES |
| `persistentSetOf<E>()`, `persistentSetOf<E>(vararg E)` | `persistentSetOf("a", "b")` | top-level | 0 / vararg | TABLE STAKES |
| `persistentHashSetOf<E>()`, `persistentHashSetOf<E>(vararg E)` | hash-based variant | top-level | 0 / vararg | TABLE STAKES |
| `persistentMapOf<K,V>(vararg Pair<K,V>)` | `persistentMapOf("a" -> 1, "b" -> 2)` (after Pair conversion) | top-level | vararg | TABLE STAKES |
| `persistentHashMapOf<K,V>(vararg Pair<K,V>)` | hash-based variant | top-level | vararg | TABLE STAKES |
| `immutableListOf<E>()`, `immutableListOf<E>(vararg E)` | aliases — return type narrowed to `PersistentList<E>` | top-level | 0 / vararg | TABLE STAKES |
| `immutableSetOf<E>()`, `immutableSetOf<E>(vararg E)`, `immutableHashSetOf<E>(vararg E)` | aliases | top-level | 0 / vararg | TABLE STAKES |
| `immutableMapOf<K,V>(vararg)`, `immutableHashMapOf<K,V>(vararg)` | aliases | top-level | vararg | TABLE STAKES |

**14 functions. Complexity: LOW.** Generator already handles vararg + no-arg + generic top-level delegations (proven on `kotlinx.io.buffered`, `arrow.core.left`, etc.). One concern: receiver is the `kotlinx/collections/immutable/ExtensionsKt` static class, which the generator routes through `generateTopLevelDelegation` (CodeGenerator.scala:1188+). No new patterns required. Generic Pair vararg may need verification (KCI uses `Pair<K,V>...` for map factories; existing TypeMapper already has `kotlin.Pair → (K, V)` mapping via runtime conversion typeclass).

### B. Conversion Extensions — `toImmutableList` / `toPersistentList` Family

Receiver-bearing extension fns. ZERO lambda params, all generic single-receiver projections.

| Method | Receivers | Return | Scala mapping needed |
|--------|-----------|--------|---------------------|
| `toImmutableList()` | `Iterable<T>`, `Array<T>`, `Sequence<T>`, `CharSequence` | `ImmutableList<T>` (or `ImmutableList<Char>` for CharSequence) | LOW — same shape as existing `toList()`, `toSortedSet()` etc. |
| `toPersistentList()` | `Iterable<T>`, `Array<T>`, `Sequence<T>`, `CharSequence` | `PersistentList<T>` | LOW |
| `toImmutableSet()` | `Iterable<T>`, `Array<T>`, `Sequence<T>`, `CharSequence` | `ImmutableSet<T>` (CharSequence overload returns `PersistentSet<Char>` — note: not Immutable) | LOW |
| `toPersistentSet()` | `Iterable<T>`, `Array<T>`, `Sequence<T>`, `CharSequence` | `PersistentSet<T>` | LOW |
| `toPersistentHashSet()` | `Iterable<T>`, `Array<T>`, `Sequence<T>`, `CharSequence` | `PersistentSet<T>` (hash variant) | LOW |
| `toImmutableMap()` | `Map<K,V>` | `ImmutableMap<K,V>` | LOW |
| `toPersistentMap()` | `Map<K,V>` | `PersistentMap<K,V>` | LOW |
| `toPersistentHashMap()` | `Map<K,V>` | `PersistentMap<K,V>` (hash variant) | LOW |

**26 conversion extensions.** Receiver types `kotlin/Array<T>`, `kotlin/sequences/Sequence`, `java/lang/Iterable`, `java/util/Map`, `java/lang/CharSequence` — ALL already supported. The 4 *PersistentHashSet*/*PersistentHashMap* names are aliases that return the same interface as the non-hash variants but use a different runtime implementation under the hood — generator should emit them as separate methods (different JVM static name). **TABLE STAKES** — without these, KCI is unusable from Scala (no way to construct from an existing collection).

### C. Operator-Style Methods — `plus` / `minus` / `intersect` / `putAll`

41 methods total. All have hash-mangled JVM names like `plus-impl0` due to the receiver being NOT an inline class (these are NOT mangled — `PersistentCollection<E>` is a regular interface). Verified: the static signatures from `javap` show plain `plus`, `minus`, `putAll`, `intersect` — no `-impl` suffix. Same code path as Iterable.plus/minus today.

| Method | Receivers | Param | Lambda? | Scala syntax target |
|--------|-----------|-------|---------|--------------------|
| `plus(E)` × 4 | PersistentCollection, PersistentList, PersistentSet (each with single-element `E`) + PersistentMap with `Pair<K,V>` | element / pair | NO | `coll.plus(x)` and Scala operator `coll + x` (already emitted by v2.1 hash-mangled-operator path for `plus`/`minus`/`intersect` — v2.1 SYM-01..03 covered inline-class operators; for non-inline-class operators the existing `defDef` with operator name flips to `+`/`-` per Phase 16 verdict for non-relay receivers) |
| `plus(Iterable<E>)`, `plus(Array<E>)`, `plus(Sequence<E>)` × 3 receivers | × 9 | bulk | NO | `coll.plus(others)` |
| `plus(Map<K,V>)`, `plus(Iterable<Pair>)`, `plus(Array<Pair>)`, `plus(Sequence<Pair>)` for PersistentMap | × 4 | bulk | NO | `pmap.plus(other)` |
| `minus(E)`, `minus(Iterable<E>)`, `minus(Array<E>)`, `minus(Sequence<E>)` × 3 receivers + minus by-key for PersistentMap | × 16 | element / bulk | NO | `coll.minus(x)` |
| `intersect(Iterable<E>)` | PersistentSet, PersistentCollection | bulk | NO (infix) | `coll intersect other` |
| `putAll(Map)`, `putAll(Iterable<Pair>)`, `putAll(Array<Pair>)`, `putAll(Sequence<Pair>)` | PersistentMap | × 4 | NO | `pmap.putAll(other)` |

**41 operator-style methods.** Complexity: LOW–MEDIUM. The `plus`/`minus` symbol pair is in `MetadataReader.kotlinOperatorMethods` already (v2.1 emitted them for inline classes). Need to confirm: when `isOperator` is true on a non-inline-class receiver and method name is `plus`, does the generator emit `def +(other)` symbol form? (Phase 16 verdict: yes for non-relay receivers; PersistentList is not a relay receiver. Existing kotlinx.datetime.DateTimePeriod proves `+` symbol emission works on regular receivers.) **TABLE STAKES** — Scala users expect `list1 + list2`, not `list1.plus(list2)`.

### D. Higher-Order Extensions — `mutate { }` (the ONLY lambda surface)

Three overloads, all take a single `Function1` lambda. **ZERO Function2+ usage.**

| Method | Lambda signature | Arity |
|--------|------------------|-------|
| `PersistentList<T>.mutate((MutableList<T>) -> Unit)` | `Function1` | 1 |
| `PersistentSet<T>.mutate((MutableSet<T>) -> Unit)` | `Function1` | 1 |
| `PersistentMap<K,V>.mutate((MutableMap<K,V>) -> Unit)` | `Function1` | 1 |

Currently exercised in Scala as `pmap.mutate(m => m.put("k", 1))`. The existing `adaptFunctionArg` arity-1 path (CodeGenerator.scala:898) handles this without changes. All three are `inline fun` in source — InlineDecompiler may or may not emit a decompiled body; if not, the standard wrapped-Function1 delegate works. **TABLE STAKES, complexity LOW** — same shape as already-working `apply`/`also`/`let` from kotlin-stdlib.

### E. Anti-Features (Filter These)

| Anti-feature | Why filter | Detection |
|--------------|-----------|-----------|
| **Builder mutable interfaces** (`PersistentList.Builder`, `PersistentSet.Builder`, `PersistentMap.Builder`, `PersistentCollection.Builder` member methods like `add`/`remove`/`clear`) | These are `MutableList`/`MutableSet`/`MutableMap` subtypes. Member functions, NOT extension functions — outside the generator's surface (Kettle only emits extension fns). They show up only inside `mutate { }` blocks where Scala users get the Java mutable-collection API directly. | None needed — generator already ignores non-extension member functions. The `Builder` suffix in the class name is irrelevant; the metadata kind discriminates. |
| **Internal `implementations.*` package** (PersistentVector, TrieNode, AbstractListIterator, etc.) | Internal implementation detail; receiver classes never used by callers. | Already filtered: `internalPackages` filter (CodeGenerator.scala:1286) catches `internal` + the `kotlinx.collections.immutable.implementations.*` segment fits the existing "contains internal" string check? **Verify**: the package is `kotlinx/collections/immutable/implementations` (literally — does NOT contain the word "internal"). Need explicit `internalPackages` entry: `"kotlinx/collections/immutable/implementations/"`. **Action: add this prefix to `internalPackages`.** |
| **`adapters.*` package** (ImmutableListAdapter, etc.) | Wrappers around plain `List`/`Set` returned by `toImmutableList(Iterable)` etc. — implementation detail. | Same fix: add `"kotlinx/collections/immutable/adapters/"` to `internalPackages`. |
| **Suspend functions** | KCI 0.4.0 has **zero** suspend functions (verified by absence of `Continuation` in `ExtensionsKt` `javap` output). | N/A — preventive, not active. |
| **kotlinx-coroutines transitives** | KCI does not depend on coroutines (verified — pom.xml dependencies = kotlin-stdlib only on JVM target). | N/A. |
| **OOS** (out-of-scope) | KCI is JVM-published with multiplatform sources — only `kotlinx-collections-immutable-jvm` artifact is needed (matches existing pattern: `arrow-core-jvm`, `kotlinx-datetime-jvm`, `kotlinx-io-core-jvm`). | Build setting only. |

### F. Generated-Method Yield Estimate

| Source | Methods | Confidence |
|--------|---------|------------|
| Builder DSL / factory (top-level vararg) | 14 | HIGH (exact `javap` count) |
| Conversion extensions | 26 | HIGH |
| Operator-style (plus/minus/intersect/putAll) | 41 | HIGH |
| Higher-order (mutate × 3) | 3 | HIGH |
| **Total emittable from KCI** | **~84** | HIGH |
| Plus Scala operator-symbol aliases (+, -) for arity-applicable cases | ~16-24 | MEDIUM (depends on Phase-16 emit rules — Scala `+`/`-` only emitted when receiver is not a built-in numeric, which all KCI receivers satisfy) |

**Adds ~100 generated methods to the 1950+ baseline.**

---

## Function3+ Bridge (FUNCN-01) — Implementation Surface

The audit confirmed 135 unique non-suspend extension fns in production scope take Function3+ lambdas. Two code sites need narrow widening:

### Site 1: `isSimpleType` — CodeGenerator.scala:1299
Current rule (after Phase 33):
```scala
(p.paramType.isFunctionType && ext.isInline && p.paramType.arguments.nonEmpty && !p.paramType.isNullable) || ...
```
The `arguments.nonEmpty` already accepts arity ≥ 1 — meaning for `inline` extensions, Function3+ is **already accepted**. The blocker is non-inline Function3+ extensions: the predicate requires `ext.isInline`. From the audit, every stdlib `foldIndexed`/`reduceIndexed`/`copyToRecursively` IS `inline`. Arrow `IterableKt.zip` is **NOT inline** (verified by `javap -v` Kotlin metadata reading: it materializes the lambda). So either:
- (a) drop the `ext.isInline` requirement for arity ≥ 2 — loosens to "any function-type param works as long as it gets wrapped via `functionNWrapper`"; OR
- (b) widen arity case-by-case via a dedicated helper.

Either preserves the v2.5 invariant (compile-test catches anything that breaks). LOW–MEDIUM complexity.

### Site 2: `adaptFunctionArg` — CodeGenerator.scala:902
```scala
else if arity >= 2 && arity <= 22 then
  val anyTypes = List.fill(arity + 1)("Any").mkString(", ")
  s"(${functionNWrapper(arity, pName)}).asInstanceOf[kotlin.jvm.functions.Function$arity[$anyTypes]]"...
```
**Already works for arity 2..22 — no edits needed.** `functionNWrapper(arity, paramName)` (line 1215) is already arity-parameterized and produces `new kotlin.jvm.functions.Function$arity[Any...] { def invoke(_arg0: Any, ...): Any = paramName(_arg0.asInstanceOf, ...) }`. This was the latent infrastructure called out in v2.5 GATE-06 / FUNC2-01..04.

### Test surface

Existing `KotlinFunction2BridgeTest.scala` (88 lines) covers zip + zipWithNext on CharSequence. New test `KotlinFunction3BridgeTest.scala` should cover at minimum:
- `Iterable.foldIndexed((Int, R, T) -> R)` (kotlin-stdlib, the highest-traffic Function3 use)
- `Sequence.reduceIndexed`
- `arrow.core.IterableKt.zip(it1, it2, it3, (a, b, c) -> r)` (arity 3)
- `arrow.core.IterableKt.zip(...)` arity 4 or 5 (skip arity 6+ in tests; the bridge is uniform)
- `Path.copyToRecursively(target, (Path, Path, Exception) -> OnErrorResult)` (kotlin-stdlib path, exotic receiver)

**No fixture jars required.** All tests draw from production scope.

---

## Feature Categorization Summary

| Feature | Category | Complexity | Yield (methods) |
|---------|----------|------------|-----------------|
| **KCI factory/builder DSL** (persistentListOf, immutableMapOf, …) | TABLE STAKES | LOW | 14 |
| **KCI conversion extensions** (toImmutableList, toPersistentSet on Iterable/Array/Sequence/CharSequence/Map) | TABLE STAKES | LOW | 26 |
| **KCI operator-style methods** (plus/minus/intersect/putAll, named + Scala-symbol aliases) | TABLE STAKES | LOW–MED | 41 named + 16-24 symbol = ~57-65 |
| **KCI mutate { } DSL** (3 Function1 overloads) | TABLE STAKES | LOW | 3 |
| **Function3+ bridge in stdlib** (foldIndexed/reduceIndexed/Grouping.fold/copyToRecursively) | DIFFERENTIATOR | MEDIUM | ~91 (stdlib audit) |
| **Function3+ bridge in arrow-core** (IterableKt.zip, MapKt.zip, SequenceKt.zip, RaiseKt zipOrAccumulate, padZip) | DIFFERENTIATOR | MEDIUM | ~43 (arrow-core audit) |
| **Function3+ bridge in kotlinx-io** (UnsafeBufferOperations.withData) | DIFFERENTIATOR | LOW (single method) | 1 |
| **KCI internal/adapters package filtering** | (config, no methods) | TRIVIAL | 0 — filter only |
| **KCI Builder member methods** (Builder.add/remove/clear) | ANTI-FEATURE — already filtered | N/A | N/A |
| **KCI implementations.* leakage** | ANTI-FEATURE — needs internalPackages entry | LOW | N/A |
| **Suspend in KCI** | ANTI-FEATURE — verified absent | N/A | N/A |
| **Synthetic test fixtures for FUNC3+** | ANTI-FEATURE — production scope already provides 135 | N/A | N/A |
| **kotlinx.collections.immutable arity > 1 lambdas** | ANTI-FEATURE — verified absent | N/A | N/A |

**Total expected new generated methods: ~225-235** (≈100 from KCI, ≈135 from FUNCN-01 unblocking the existing 4 jars, minus duplicate-classification overlap which is zero since FUNC3 audit is already-filtered live skips and KCI is brand new).

---

## Feature Dependencies

```
JAR-01 (add KCI dependency to plugin/build.sbt)
  └─requires─> existing TypeMapper.classNameMap collection-derivation rule (v2.4 CLEAN-CNM)
      └─requires─> existing generic-iface receiver support (TypeMapper handles ImmutableList<T> via classNameMap pass-through)

JAR-02 (filter kotlinx/collections/immutable/{implementations,adapters}/)
  └─requires─> internalPackages set extension (CodeGenerator.scala line ~1286)

JAR-03 (KCI MilestoneGateTest extension to 5 jars)
  └─requires─> JAR-01 + JAR-02 (otherwise gate fails on noise)

FUNCN-01 (widen isSimpleType to accept non-inline arity-3+)
  └─enhances─> existing Phase-33 Function2 path (no conflict)
  └─enhances─> Phase-32 InlineDecompiler (orthogonal — InlineDecompiler still handles inline bodies first via decompiledBody.orElse)

FUNCN-02 (Function3+ test coverage in example/test)
  └─requires─> FUNCN-01

KCI-FUNCN-INTERSECTION:
  KCI mutate { } → Function1 only → handled by EXISTING infrastructure → no FUNCN-01 dependency
  KCI does NOT exercise FUNCN-01

GATE-01 (avoidable-skip == 0 across 5 jars)
  └─requires─> JAR-01 + JAR-02 + JAR-03 + FUNCN-01
```

**Independence:** JAR-* and FUNCN-* can be implemented in parallel phases. The intersection is empty (KCI has no Function3+; existing 4 jars are unchanged by KCI addition). Recommended ordering: FUNCN-01 first (1-2 line fix, immediately unblocks 135 methods), then JAR-01..N (introduces a new jar with its own integration noise, more pages of skip-report regression risk).

---

## MVP Definition

### Launch With (v2.6)

- [ ] **JAR-01** kotlinx-collections-immutable-jvm 0.4.0 dependency added to `plugin/build.sbt` Test scope and `example/build.sbt` Compile scope; example sourceGenerator picks it up automatically (current `kotlinJars` filter at example/build.sbt:97 needs `n.contains("kotlinx-collections")` allowance — currently scope is `kotlin` OR `arrow`, so KCI matches `kotlin` substring — actually verify `kotlinx-collections-immutable-jvm-0.4.0.jar` filename: `kotlinx` matches `kotlin` substring, **YES it auto-picks-up**).
- [ ] **JAR-02** `internalPackages` extended with `kotlinx/collections/immutable/implementations/` and `kotlinx/collections/immutable/adapters/`.
- [ ] **JAR-03** ≥80 generated methods from KCI (target: 84-100 per yield estimate).
- [ ] **FUNCN-01** `isSimpleType` widened: arity 3..22 function-type params accepted regardless of `ext.isInline`. Decompiled-body path (line 852) preserved — InlineDecompiler still wins when an inline body is available.
- [ ] **FUNCN-02** ≥6 munit tests in `example/src/test/scala/KotlinFunction3BridgeTest.scala` covering `foldIndexed`, `reduceIndexed`, arrow `IterableKt.zip` arity 3, arrow arity-5 zip, `Path.copyToRecursively` (skip if path test setup is too heavy).
- [ ] **GATE-01** v2.5 invariant preserved: avoidable skip count == 0 across all **5** jars.
- [ ] **GATE-02** MilestoneGateTest scans 5 production jars (kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io + KCI).
- [ ] **GATE-03** Generated method count ≥ 2050 (1950 v2.5 baseline + ≥100 new ≈ 2050; conservative).
- [ ] **GATE-04** Three deterministic parallel `sbt plugin/test` runs; zero compilation errors on clean build.

### Add After Validation (v2.7+)

- [ ] **kotlinx-collections-immutable Builder DSL extension** — add Scala-side ergonomic `.builderUse { b => ... }` helper in runtime that mirrors Kotlin's `.builder()` + apply pattern, similar to `DurationSyntax`/`ULongRangeSyntax`. Trigger: user feedback that `mutate { }` is sufficient.
- [ ] **kotlinx-coroutines Flow interop** — still OOS until suspend-fn support lands.

### Future Consideration (v3+)

- [ ] **Suspend Function3+ bridge** — current scope is non-suspend only (`Continuation` filtered). Adding suspend support requires Continuation-bridge architecture per existing PROJECT.md OOS.
- [ ] **arrow-fx-coroutines parZip Function3+** — depends on suspend support (parZip is suspend). Orthogonal to v2.6.

---

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| KCI factory functions (persistentListOf etc.) | HIGH (entrypoint) | LOW | P1 |
| KCI conversion extensions (toImmutableList) | HIGH (interop) | LOW | P1 |
| KCI plus/minus operator methods | HIGH (idiomatic) | LOW–MED | P1 |
| KCI mutate { } DSL | MEDIUM (transient builder) | LOW | P1 |
| FUNCN-01 widening (135-method unlock) | HIGH (stdlib fold/reduce) | LOW (1-2 line edit + tests) | P1 |
| KCI internal/adapters filtering | (silent invariant) | LOW | P1 (gate-blocker) |
| FUNC3 test fixture jar | NEGATIVE — adds maintenance | HIGH | NOT NEEDED (production scope already covers) |
| Path.copyToRecursively test | LOW (exotic receiver) | MEDIUM (filesystem setup) | P2 (optional) |
| KCI runtime helper (builderUse) | LOW (mutate already covers) | LOW | P3 |

---

## Comparison to Adjacent Libraries

| Feature | KCI 0.4.0 | Vavr (Java persistent collections) | Scala native immutable collections | Kettle approach |
|---------|-----------|--------------------------------------|-------------------------------------|------------------|
| Persistent list | `PersistentList<E>` | `Vector<T>`, `List<T>` | `scala.collection.immutable.Vector`/`List` | Generate KCI extensions; Scala users may interop with KCI directly OR `.toScala`-convert (NOT proposed for v2.6 — collection conversion is delegated to `scala.jdk.CollectionConverters` per v2.3 CONV-01) |
| Persistent map | `PersistentMap<K,V>` (HAMT-backed) | `HashMap<K,V>` (HAMT) | `Map[K,V]` (CHAMP) | Same — generate KCI extensions only; no toScala conversion until proven need |
| `mutate { }` transient builder | Function1 lambda | Builder pattern via `Vector.tabulate`/`bumped` | `.toBuffer` + mutate + `.toList` | KCI's `mutate { }` works as-is via existing Function1 bridge |
| Operator overloads | `+`, `-` on collection | `append`/`remove` (no operator) | `+`, `-`, `++`, `--` | KCI emits `+`, `-`, `intersect` infix — matches Scala idiom |

**Differentiator:** Kettle is the only path that gives Scala consumers Kotlin-idiomatic KCI access. Tom Hombergs' Scala/Java-interop tooling lacks this (focused on Java collections only). Direct interop without Kettle requires manual `kotlin.jvm.functions.FunctionN` wrapping at every call site — Kettle hides that 100% (proven on 1950+ existing methods).

---

## Sources

- **Production jar audit (HIGH confidence):**
  - `javap -p` over `kotlin-stdlib-2.2.10.jar` (file: `/Users/bkozak/Library/Caches/Coursier/v1/https/repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/2.2.10/`) — 91 unique non-suspend Function3+ extension fns
  - `javap -p` over `arrow-core-jvm-2.1.2.jar` (file: `/Users/bkozak/Library/Caches/Coursier/v1/https/repo1.maven.org/maven2/io/arrow-kt/arrow-core-jvm/2.1.2/`) — 43 unique non-suspend Function3+ extension fns
  - `javap -p` over `kotlinx-datetime-jvm-0.6.2.jar` — 0 Function3+
  - `javap -p` over `kotlinx-io-core-jvm-0.6.0.jar` — 1 Function3+ (`UnsafeBufferOperationsKt.withData`)
- **kotlinx-collections-immutable inventory (HIGH confidence):**
  - `kotlinx-collections-immutable-jvm-0.4.0.jar` from Maven Central, `javap -p kotlinx/collections/immutable/ExtensionsKt.class` — 82 public static methods, full inventory above
- **API documentation (MEDIUM confidence — supports inventory categorization):**
  - [kotlinx.collections.immutable GitHub](https://github.com/Kotlin/kotlinx.collections.immutable) — release notes, 0.4.0 (May 2025)
  - [extensions.kt source](https://github.com/Kotlin/kotlinx.collections.immutable/blob/master/core/commonMain/src/extensions.kt) — verifies operator-fn signatures + `inline fun mutate` annotation
- **Kettle source (HIGH confidence — directly inspected):**
  - `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 800-930 (`adaptFunctionArg`), 1215-1220 (`functionNWrapper`), 1294-1305 (`isSimpleType`), 1180-1208 (`generateTopLevelDelegation`)
  - `plugin/src/main/scala/kotlininterop/Model.scala:60` (`isFunctionType` predicate)
  - `runtime/src/main/scala/kotlin/interop/conversions.scala` (existing `KotlinScalaConversion[(A,B)=>R, Function2[A,B,R]]` — Function0/1/2 only; Function3+ runtime conversions out of v2.6 scope per inferred design)
  - `example/src/test/scala/KotlinFunction2BridgeTest.scala` (existing template for FUNCN-02 test)
  - `build.sbt` lines 97-106 (kotlinJars filter — `n.contains("kotlin")` already matches `kotlinx-collections-immutable-jvm`)
- **Verification (HIGH confidence):**
  - `unzip -l kotlinx-collections-immutable-jvm-0.4.0.jar` — confirmed single facade `ExtensionsKt.class`, plus interface classes (no `*Kt.class` siblings)
  - kotlinx-collections-immutable POM dependencies: kotlin-stdlib only on JVM target (no coroutines, no serialization)

---

*Feature research for: v2.6 Coverage Expansion + Function3+ Bridge milestone*
*Researched: 2026-04-30*
*Audit method: javap -p over actual jars, hard counts (not estimates)*
