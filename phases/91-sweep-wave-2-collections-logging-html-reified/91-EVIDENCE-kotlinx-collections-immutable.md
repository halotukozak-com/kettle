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
