# kotlinx-collections-immutable evidence

Library: `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.5.2`
Headline jar: `kotlinx-collections-immutable-jvm-0.5.2.jar`
Probe: `kotlinxCollectionsImmutableProbe` / `kettle.kotlinxCollectionsImmutableJvm.files` (already wired by Phase 89)

## Measured call shapes

`javap -p` against the real cached jar
(`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-collections-immutable-jvm/0.5.2/.../kotlinx-collections-immutable-jvm-0.5.2.jar`):

```
// ExtensionsKt (compiled from "extensions.kt")
public final class kotlinx.collections.immutable.ExtensionsKt {
  public static final <T> PersistentList<T> mutate(PersistentList<? extends T>, Function1<? super List<T>, Unit>);
  public static final <K, V> PersistentMap<K, V> mutate(PersistentMap<? extends K, ? extends V>, Function1<? super Map<K, V>, Unit>);
  public static final <E> PersistentList<E> persistentListOf(E...);
  public static final <E> PersistentList<E> persistentListOf();
  public static final <K, V> PersistentMap<K, V> persistentMapOf(Pair<? extends K, ? extends V>...);
  public static final <K, V> PersistentMap<K, V> persistentMapOf();
}

// PersistentList (compiled from "ImmutableList.kt")
public interface kotlinx.collections.immutable.PersistentList<E>
    extends ImmutableList<E>, PersistentCollection<E> {
  public abstract PersistentList<E> add(E);
  public abstract PersistentList$Builder<E> builder();
}

// PersistentList.Builder (compiled from "ImmutableList.kt")
public interface kotlinx.collections.immutable.PersistentList$Builder<E>
    extends java.util.List<E>, PersistentCollection$Builder<E>, KMutableList {
  public abstract PersistentList<E> build();   // covariant override -- no cast needed
}

// PersistentCollection.Builder (compiled from "ImmutableCollection.kt")
public interface kotlinx.collections.immutable.PersistentCollection$Builder<E>
    extends java.util.Collection<E>, KMutableCollection {
  public abstract PersistentCollection<E> build();
}

// PersistentMap (compiled from "ImmutableMap.kt")
public interface kotlinx.collections.immutable.PersistentMap<K, V> extends ImmutableMap<K, V> {
  public abstract PersistentMap<K, V> put(K, V);
}

// ImmutableMap (compiled from "ImmutableMap.kt") -- IS-A java.util.Map directly, so
// .get(Object)/.containsKey(Object) are plain inherited JDK methods, not Kotlin-metadata members:
public interface kotlinx.collections.immutable.ImmutableMap<K, V>
    extends java.util.Map<K, V>, KMappedMarker { ... }

// ImmutableList (compiled from "ImmutableList.kt") -- IS-A java.util.List directly:
public interface kotlinx.collections.immutable.ImmutableList<E>
    extends java.util.List<E>, ImmutableCollection<E>, KMappedMarker { ... }
```

Zero `inline fun <reified T>` anywhere; every declaration above is a plain erased generic. `add`/`build` on
`PersistentCollection$Builder`/`PersistentList$Builder` and `get`/`containsKey` on `PersistentMap` (via
`ImmutableMap`'s real `java.util.Map` supertype) are plain JDK interface methods, not Kotlin-metadata
members Kettle re-declares -- they are inherited, not derived.

## Derivation report

Verbatim, from `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.KotlinxCollectionsImmutableRealLibraryConsumerProofTest.xml`
(gate test run):

```
[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] Scala matrix leg: 3.9.0
[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] lib jar: .../kotlinx-collections-immutable-jvm-0.5.2.jar
[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] siblings: [kotlin-stdlib-2.4.20.jar, annotations-13.0.jar]
[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] derived jar: <tmp>/kotlinx-collections-immutable-derived.jar
[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] frontEndDiagnostics (76):
  MetadataDiagnostic(subject=META-INF/versions/9/module-info, reason=no @kotlin.Metadata -- stripped, obfuscated or not Kotlin, location=<unknown>)
  MetadataDiagnostic(subject=kotlin/collections/Collection, reason=unresolved supertype classifier on the classpath, location=ImmutableCollection.kt)
  MetadataDiagnostic(subject=kotlin/collections/List, reason=unresolved supertype classifier on the classpath, location=ImmutableList.kt)
  MetadataDiagnostic(subject=kotlin/collections/Map, reason=unresolved supertype classifier on the classpath, location=ImmutableMap.kt)
  MetadataDiagnostic(subject=kotlin/collections/Set, reason=unresolved supertype classifier on the classpath, location=ImmutableSet.kt)
  MetadataDiagnostic(subject=kotlin/collections/MutableCollection, reason=unresolved supertype classifier on the classpath, location=ImmutableCollection.kt)
  MetadataDiagnostic(subject=kotlin/collections/MutableList, reason=unresolved supertype classifier on the classpath, location=ImmutableList.kt)
  MetadataDiagnostic(subject=kotlin/collections/MutableMap, reason=unresolved supertype classifier on the classpath, location=ImmutableMap.kt)
  MetadataDiagnostic(subject=kotlin/collections/MutableSet, reason=unresolved supertype classifier on the classpath, location=ImmutableSet.kt)
  ... (67 more -- all either "unresolved supertype classifier" notes about kotlin.collections.* supertypes
  across many Persistent*/ImmutableSet implementation files, or MemberKind.DELEGATION notes scoped entirely
  to the unrelated `adapters/ReadOnlyCollectionAdapters.kt` legacy-adapter classes, which this probe's call
  sites never reference)
[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] skipped (0):
[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] mapperUnsupported (0):
[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] derived .tasty entries: [kotlinx/collections/immutable/Extensions$package.tasty, kotlinx/collections/immutable/ImmutableCollection.tasty, kotlinx/collections/immutable/ImmutableList.tasty, kotlinx/collections/immutable/ImmutableMap.tasty, kotlinx/collections/immutable/ImmutableSet.tasty, kotlinx/collections/immutable/PersistentCollection.tasty, kotlinx/collections/immutable/PersistentList.tasty, kotlinx/collections/immutable/PersistentMap.tasty, kotlinx/collections/immutable/PersistentSet.tasty, kotlinx/collections/immutable/adapters/ImmutableCollectionAdapter.tasty, kotlinx/collections/immutable/adapters/ImmutableListAdapter.tasty, kotlinx/collections/immutable/adapters/ImmutableMapAdapter.tasty, kotlinx/collections/immutable/adapters/ImmutableSetAdapter.tasty, kotlinx/collections/immutable/implementations/immutableList/AbstractPersistentList.tasty]

KOTLINX-COLLECTIONS-IMMUTABLE-SKIPPED: 0
KOTLINX-COLLECTIONS-IMMUTABLE-UNSUPPORTED: 0
KOTLINX-COLLECTIONS-IMMUTABLE-OWN-FRONT-END-DIAGNOSTICS: 6
  MetadataDiagnostic(subject=kotlin/collections/Collection, reason=unresolved supertype classifier on the classpath, location=ImmutableCollection.kt)
  MetadataDiagnostic(subject=kotlin/collections/List, reason=unresolved supertype classifier on the classpath, location=ImmutableList.kt)
  MetadataDiagnostic(subject=kotlin/collections/Map, reason=unresolved supertype classifier on the classpath, location=ImmutableMap.kt)
  MetadataDiagnostic(subject=kotlin/collections/MutableCollection, reason=unresolved supertype classifier on the classpath, location=ImmutableCollection.kt)
  MetadataDiagnostic(subject=kotlin/collections/MutableList, reason=unresolved supertype classifier on the classpath, location=ImmutableList.kt)
  MetadataDiagnostic(subject=kotlin/collections/MutableMap, reason=unresolved supertype classifier on the classpath, location=ImmutableMap.kt)
```

Siblings measured: two -- `kotlin-stdlib-2.4.20.jar`, `annotations-13.0.jar` (both carry `kotlin.Metadata` but
neither is independently derived or smoke-tested, per the headline-jar-only Scope Decision). This is slightly
more than the research's "zero/stdlib-only" prediction's literal "zero" framing, but matches its own
"expected empty or stdlib-only" caveat exactly.

## Call-site gate

Every member Task 2's probes call -- `ExtensionsKt.persistentListOf`, `ExtensionsKt.persistentMapOf`,
`ExtensionsKt.mutate`, `PersistentList.builder`, `PersistentCollection$Builder.add`,
`PersistentCollection$Builder.build`, `PersistentMap.put`, `PersistentMap.containsKey`, `PersistentMap.get`
-- was checked against all three report channels:

- `d.skipped` (0 entries total) -- none of the 9 terms appears.
- `d.mapperUnsupported` (0 entries total) -- none of the 9 terms appears.
- `d.frontEndDiagnostics`, scoped to diagnostics whose own `location.fileName` is one of this probe's own
  declaring files (`extensions.kt`, `ImmutableList.kt`, `ImmutableMap.kt`, `ImmutableCollection.kt`) -- 6
  entries scoped in, all "unresolved supertype classifier" notes about the Kotlin-level `kotlin.collections.*`
  supertype (not about any of the 9 call-site terms); none of the 9 terms appears among them either.

(The unscoped diagnostic list DOES contain `get`/`containsKey`/`size`/... as subjects, but every one of
those is a `MemberKind.DELEGATION` note on the unrelated legacy `adapters/ReadOnlyCollectionAdapters.kt`
classes -- never referenced by this probe's own call sites -- which is why the gate scopes by declaring
file rather than matching the bare term name everywhere in the jar.)

Result: **every planned call site passes the gate uncontested.** Zero pinned gaps were needed for Task 1.

## Smoke results

8 planned assertions, mapped 1:1 onto the plan's own original 3+2+3 breakdown. 4 pass on a real Scala
3/JVM round trip; 4 are pinned gaps (all one measured root cause, split across two interfaces).

| Probe | Expected | Actual | Result (PASS / PINNED-GAP) |
|---|---|---|---|
| A1 `BuilderProbe` -- `base` unchanged after growing a copy | `[1, 2, 3]` | `[1, 2, 3]` | PASS (alternate path -- see Gaps found) |
| A2 `BuilderProbe` -- the grown copy contains the added element | `[1, 2, 3, 4]` | `[1, 2, 3, 4]` | PASS (alternate path -- see Gaps found) |
| A3 `BuilderProbe` -- `grown.size()` (the planned, dedicated Phase-40 generic-array-vararg confirmation, reached via `builder().add(4).build()`) | `4` | compile error | PINNED-GAP |
| B1 `MutateProbe` -- `base2` unchanged after `mutate{}` | `[a, b]` | `[a, b]` | PASS |
| B2 `MutateProbe` -- `mutated` reflects both the add and the removeAt in one batch | `[b, c]` | `[b, c]` | PASS |
| C1 `MapProbe` -- `m.containsKey("y")` before `put` | `false` | compile error | PINNED-GAP |
| C2 `MapProbe` -- `m2.get("x")` (unchanged key survives `put`) | `1` | compile error | PINNED-GAP |
| C3 `MapProbe` -- `m2.get("y")` (the newly `put` key) | `2` | compile error | PINNED-GAP |

Separately confirmed, not counted among the 8 rows above (cited for completeness, measured in an earlier
scratch compile+run against the same derived jar before the final isolated gap tests were written):
`PersistentMap.put` itself compiles and runs correctly -- `m.toString() == "{x=1}"` before, `m2.toString() ==
"{x=1, y=2}"` after `m.put("y", 2)`.

## Gaps found

**1. [Taxonomy 2] `PersistentList.Builder.add` and `PersistentList.size` are unreachable from Scala**
- Exact call sites: `kotlinx.collections.immutable.PersistentList$Builder<E>.add(E)` (inherited solely from
  the Kotlin-level `kotlin.collections.MutableList<E>` supertype) and `kotlinx.collections.immutable.PersistentList<E>.size()`
  (inherited solely from the Kotlin-level `kotlin.collections.Collection<E>` supertype).
- Verbatim `scalac` errors (measured):
  ```
  value add is not a member of kotlinx.collections.immutable.PersistentList.Builder[Int]
  value size is not a member of kotlinx.collections.immutable.PersistentList[Int]
  ```
- Mechanism hypothesis: `MetadataModuleExtractor` records `kotlin/collections/MutableList` and
  `kotlin/collections/Collection` as "unresolved supertype classifier on the classpath" for `ImmutableList.kt`
  (see the Derivation report above -- these are 2 of the 6 own-scoped `frontEndDiagnostics` Task 1's gate
  already surfaced, non-fatally, before any assertion ran). Kettle appears to drop every member sourced ONLY
  from an unresolved Kotlin-level supertype, rather than falling back to the real JVM-level supertype the
  bytecode already carries (`javap -p` confirms `PersistentList$Builder` really does `implements
  java.util.List, ...` and `PersistentList` really does (via `ImmutableList`) `implements java.util.List`
  directly at the class-file level) -- so a member that is ONLY inherited, never redeclared, becomes entirely
  invisible to the derived TASTY even though the real class already satisfies it at the JVM level.
- No fix attempted, per this milestone's binding scope override.

**2. [Taxonomy 2] `PersistentMap.containsKey` and `PersistentMap.get` are unreachable from Scala, same root cause**
- Exact call sites: `kotlinx.collections.immutable.PersistentMap<K,V>.containsKey(K)` and `.get(K)`, both
  inherited solely from the Kotlin-level `kotlin.collections.Map<K,V>` supertype (`ImmutableMap.kt`'s own
  "unresolved supertype classifier" diagnostic, confirmed in the Derivation report above).
- Verbatim `scalac` errors (measured):
  ```
  value containsKey is not a member of kotlinx.collections.immutable.PersistentMap[String, Integer]
  value get is not a member of kotlinx.collections.immutable.PersistentMap[String, Integer]
  ```
- Mechanism hypothesis: identical to Gap 1 -- `kotlin/collections/Map` is an unresolved supertype classifier
  on `ImmutableMap.kt`, so every member sourced only from it (not redeclared directly on `PersistentMap`) is
  dropped, even though the real bytecode already `implements java.util.Map` directly.
- `PersistentMap.put(K,V)` is UNAFFECTED (explicitly, directly declared on `PersistentMap` itself, not
  inherited) -- confirmed reachable and correct (see "Separately confirmed" note above).
- No fix attempted, per this milestone's binding scope override.

Both gaps share one systemic root cause worth stating plainly: for `kotlinx-collections-immutable` (and
likely any library whose Kotlin source implements `kotlin.collections.{Collection,List,Map,Set,MutableList,
MutableMap,MutableSet}` directly rather than redeclaring every member locally), essentially the ENTIRE
`java.util.Collection`/`List`/`Map` surface (`size`, `get`, `isEmpty`, `contains`, `add`/`remove` on mutable
variants, iteration, etc.) is invisible to a Scala consumer of the derived jar -- only members a type
explicitly, locally redeclares in its own Kotlin source survive derivation. This is a substantially larger
and more consequential finding than the ROADMAP's own framing of this library as a low-risk, "cleanest
candidate" sweep target.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| `kotlinx-collections-immutable-jvm` | PARTIAL | 8/4 | vararg, generics, companion/object factory | 0 | 0 (all 4 gaps are front-end "unresolved supertype classifier" notes, not runtime-backing skips) | 2 (both category 2 -- derivation skip/refuse at a smoke-test call site) | `kotlin-stdlib-2.4.20.jar`, `annotations-13.0.jar` |

KOTLINX-COLLECTIONS-IMMUTABLE-VERDICT: PARTIAL
