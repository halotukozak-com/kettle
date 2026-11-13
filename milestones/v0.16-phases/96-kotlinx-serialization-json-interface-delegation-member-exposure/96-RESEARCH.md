# Phase 96: kotlinx-serialization-json — Interface-Delegation Member Exposure - Research

**Researched:** 2026-10-21
**Domain:** Kettle metadata front-end member extraction (`kettle-metadata-frontend`), checked against the
IR-plugin path that already handles the same construct
**Confidence:** HIGH. Every load-bearing claim was measured directly in an isolated worktree based on
`d8581779`, which includes Phase 94's `b18cb422`. The measurements were: a `kotlin-metadata-jvm 2.4.0` dump
of the real jar's `@Metadata`, `javap -p` on the real classfiles, real derivations through
`DerivedJarAssembler`, real `-Werror` Scala 3.9.0 compiles, and real JVM runs, each done before and after a
throwaway candidate fix. The candidate fix was then reverted, and `git status` was confirmed clean.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None stated as locked. CONTEXT.md puts every implementation choice under Claude's Discretion (below).

### Claude's Discretion
This is a pure internal-engine bug-fix phase, not a user-facing design surface — there is no DSL, API shape, or
visual/interaction choice to discuss. ROADMAP.md's own 4 success criteria are already fully specific and
falsifiable (`JsonObject.get` real value on real JVM, `containsKey`/`size` likewise, zero regression to
`JsonPrimitive.getContent()`, and a generalized bare-delegation regression fixture). All implementation choices
(exactly where `MemberKind.DELEGATION` is filtered out and how it should instead be surfaced) are at Claude's
discretion, to be determined by this phase's own research reading `MetadataMemberExtractor.kt`'s existing
`MemberKind.DELEGATION` filter (confirmed to exist, per the v0.16 roadmap's own phase-grouping rationale).

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| SERFIX-02 | `JsonObject`'s own Map-style element access (`get`/`containsKey`/`size`, inherited via Kotlin interface delegation `by content`) is reachable from a real Scala 3 caller against the real published `kotlinx-serialization-json-jvm` jar. | Root cause pinned to `MetadataMemberExtractor.kt:77-79` (functions) and `:157-159` (properties). A three-part candidate fix (below) was measured end to end on the real jar. Values from a real JVM: `obj.get("n")` returns `3`; `containsKey("n")`/`containsKey("zz")`/`size`/`isEmpty()`/`keys.size`/`values.size`/`entries.size` return `true\|false\|2\|false\|2\|2\|2`. `JsonPrimitive.content` still returns `3`. `JsonArray` is fixed by the same change: `get(1)\|size\|contains(get(0))` returns `8\|2\|true`. |
</phase_requirements>

## Summary

The DELEGATION filter exists and drops these members, but nothing ever measured it. It was added "defensively" in
`114edb71` (2026-09-04, `feat(20-03)`). The reason given was a premise that turns out to be false. The KDoc at
`MetadataMemberExtractor.kt:49-50` says "the metadata-level list is already declared-only". It is not. kotlinc
writes every interface-delegation forwarder into `KmClass.functions`/`.properties` with
`kind = MemberKind.DELEGATION` (measured: `JsonObject` has 4 functions and 4 properties tagged DELEGATION).
The filter therefore does not prevent a duplicate or any other real problem. It drops the only declaration of
the forwarder on the delegating class.

Until now this was mostly invisible, because a delegated member can also be reached through the class's own
supertype in TASTY whenever that supertype survives extraction. That is how `CachingRepo : Repo by backing`
works (`FidelityReachProofTest.kt:248-310`). `JsonObject` cannot use that route. Its supertype is
`kotlin/collections/Map`, a compiler built-in with no `.class` file, and `MetadataClassExtractor.kt:140-150`
drops it as "unresolved supertype classifier on the classpath". That supertype drop is Phase 99's COLL-01
mechanism. So the derived `JsonObject.tasty` has neither the forwarders nor `java.util.Map` as a parent, and
the result is `value get is not a member of kotlinx.serialization.json.JsonObject`.

The IR-plugin path keeps delegated forwarders as ordinary members (`InterfaceDelegationProbeTest`). It marks
their getters `isOverride` (`IrModuleExtractor.kt:506`) and boxes their primitive-bound generic returns
(`IrModuleExtractor.kt:395-402`). The fix is metadata-path parity with that behaviour.

Lifting the filter alone gets `JsonObject` working, but the bare generality probe found two more breakages
behind it:

- A delegated `var` hits a Scala "Failure to disambiguate overloaded reference" between the class's member
  and the interface's member. The fix is `isOverride = true` on delegated properties, the exact case
  `KotlinToScala3Mapper.kt:1905-1919` was written for.
- A delegated member whose generic return type is bound to a primitive compiles but throws
  `NoSuchMethodError` (`Doubler.invoke(I)I`, `Ints.get(I)I`, `IntBox.getV()I`). The fix is
  `overridesPrimitiveGenericSupertypeMember`, decided from the member's real JVM descriptor in metadata.

The bare probe also exposed a separate, real bug in shipped code. A delegated `var` on a plain user interface
compiles from Scala today, then fails on a real JVM with `NoSuchMethodError: LoudGreeter.uses_$eq(int)`. The
existing reach fixture misses it because `CachingRepo` only delegates a `fun`. The same fix closes it.

**Primary recommendation:** Make the change in `MetadataMemberExtractor` only. Treat `MemberKind.DELEGATION` as
a declared member. Set `isOverride = true` on delegated properties. Set
`overridesPrimitiveGenericSupertypeMember = true` on a delegated function's return type or property type when
its real JVM return descriptor is the box of its Kotlin primitive type. Do not touch supertype resolution: that
is Phase 99. Prove generality with a new in-test-kotlinc acceptance test in `kettle-compiler-plugin`, and with
the now-possible `assertClassesEqual("CachingRepo")`/`("IntRepo")` IR-parity assertions in
`FidelityReachDifferentialTest`.

## Reproduction Evidence

### 1. The real classfile and its metadata (unmodified `kotlinx-serialization-json-jvm-1.11.0.jar`)

`javap -p kotlinx.serialization.json.JsonObject` (abridged):
```
public final class kotlinx.serialization.json.JsonObject extends kotlinx.serialization.json.JsonElement
    implements java.util.Map<java.lang.String, kotlinx.serialization.json.JsonElement>, kotlin.jvm.internal.markers.KMappedMarker {
  public boolean containsKey(java.lang.String);          // forwarder
  public kotlinx.serialization.json.JsonElement get(java.lang.String);
  public int getSize();
  public java.util.Set<java.lang.String> getKeys();  ... getValues(); getEntries(); isEmpty(); containsValue(JsonElement)
  public final boolean containsKey(java.lang.Object);    // kotlinc Java-interop bridges, all final
  public final kotlinx.serialization.json.JsonElement get(java.lang.Object);
  public final int size();  public final java.util.Set<java.lang.String> keySet();
  public final java.util.Collection<...> values();  public final java.util.Set<...> entrySet();
  ...  (mutator stubs: put/remove/clear/... from java.util.Map)
```

`@Metadata` read with `kotlin-metadata-jvm 2.4.0` (a throwaway dump tool, kept in the session scratchpad):
```
== kotlinx/serialization/json/JsonObject kind=CLASS
  supertype Class(name=kotlinx/serialization/json/JsonElement)
  supertype Class(name=kotlin/collections/Map) args=[String, JsonElement]
  fun equals/hashCode/toString kind=DECLARATION
  fun containsKey   kind=DELEGATION sig=containsKey(Ljava/lang/String;)Z
  fun containsValue kind=DELEGATION sig=containsValue(Lkotlinx/serialization/json/JsonElement;)Z
  fun get           kind=DELEGATION sig=get(Ljava/lang/String;)Lkotlinx/serialization/json/JsonElement;
  fun isEmpty       kind=DELEGATION sig=isEmpty()Z
  val content kind=DECLARATION
  val entries/keys/size/values kind=DELEGATION getter=getEntries()/getKeys()/getSize()I/getValues()
```
`JsonArray` has the same shape: supertype `kotlin/collections/List`, with 10 DELEGATION functions plus
`val size`.

### 2. Baseline Scala 3.9.0 `-Werror` compile against the real derived jar (unmodified tree)

| Probe | Result |
|-------|--------|
| `obj.get("n")` | `value get is not a member of kotlinx.serialization.json.JsonObject` |
| `obj.containsKey("n")` | `value containsKey is not a member of kotlinx.serialization.json.JsonObject` |
| `val m: java.util.Map[String, JsonElement] = obj` | `Found: JsonObject, Required: java.util.Map[...]` (the supertype drop, Phase 99) |
| `arr.get(1)` (JsonArray) | `value get is not a member of kotlinx.serialization.json.JsonArray` |
| `getJsonPrimitive(...).getContent()` | `value getContent is not a member of ...JsonPrimitive`. The Scala spelling is `.content` (a property). See Pitfall 5. |

Front-end diagnostics (baseline) include `kotlin/collections/Map ... unresolved supertype classifier on the
classpath (JsonElement.kt)` and `kotlin/collections/List ... unresolved supertype classifier`, plus one
`MemberKind.DELEGATION function/property, not a declared member` entry per forwarder.

### 3. With the candidate fix (measured, then reverted)

| Probe | Result |
|-------|--------|
| `obj.get("n").toString` | compiles, JVM → `3` |
| `containsKey("n")`, `containsKey("zz")`, `size`, `isEmpty()`, `keys.size`, `values.size`, `entries.size` | compiles, JVM → `true\|false\|2\|false\|2\|2\|2` |
| `arr.get(1)`, `arr.size`, `arr.contains(arr.get(0))` | compiles, JVM → `8\|2\|true` |
| `getJsonPrimitive(parse("3")).content` | compiles, JVM → `3` (no regression) |
| `val m: java.util.Map[...] = obj` | still `Type Mismatch`, expected because it is Phase 99's mechanism, not this one |

`mapperUnsupported` stays identical (10 entries before and after: the same reified/sealed refusals).
`skipped` stays at 0. Two new located front-end diagnostics appear:
`kotlin/collections/ListIterator ... unresolved classifier on the classpath`. They come from the
newly-extracted `JsonArray.listIterator` return types. See Pitfall 4.

### 4. Bare generality probe (in-test kctfork compile → `DerivedJarAssembler` → scalac 3.9.0 `-Werror` → JVM)

The fixture shapes are in "Code Examples" below. Three columns: baseline (unmodified), A = DELEGATION filter
lifted only, B = full candidate fix.

| Shape | Baseline | A: filter lifted only | B: full fix |
|-------|----------|-----------------------|-------------|
| `LoudGreeter(g) : Greeter by g` (user iface; fun + `val` + `var`) | compiles; **JVM `NoSuchMethodError: LoudGreeter.uses_$eq(int)`** | **compile error: "Failure to disambiguate overloaded reference with variable uses in class LoudGreeter and variable uses in trait Greeter"** | `Hello, K\|Hello\|4` ✅ |
| `StringScorer(s) : Scorer<String> by s` (generic user iface) | `4` ✅ | `4` ✅ | `4` ✅ |
| `Registry(m) : Map<String, Int> by m` | `value get is not a member` | `2\|true\|false\|2\|false\|2` ✅ | same ✅ |
| `Names(l) : List<String> by l` | `value get is not a member` | `y\|3\|true\|2` ✅ | same ✅ |
| `Ints(l) : List<Int> by l` | `value get is not a member` | compiles; **JVM `NoSuchMethodError: Ints.get(int)` returning `int`** | `6\|3\|true\|2` ✅ |
| `Text(s) : CharSequence by s` | `value length is not a member` | `5\|e\|el` ✅ | same ✅ |
| `Doubler(f) : (Int) -> Int by f` | `value invoke is not a member` | compiles; **JVM `NoSuchMethodError: Doubler.invoke(int)` returning `int`** | `42` ✅ |
| `IntBox(b) : Box<Int> by b` (`val v: T`, `fun peek(): T`) | not measured | compiles; **JVM `NoSuchMethodError: IntBox.getV()` returning `int`** | `8\|9` ✅ |
| `Cmp(c) : Comparator<String> by c` (Java iface, supertype resolves) | `1` ✅ | `1` ✅ | `1` ✅ |
| `val m: java.util.Map[String, Integer] = new Registry(...)` | Type Mismatch | Type Mismatch | Type Mismatch (Phase 99, out of scope) |

`javap` confirms the boxed returns: `Ints` has `public java.lang.Integer get(int)` plus a `get(int)` bridge
returning `Object`. `Doubler` has `public java.lang.Integer invoke(int)`. `IntBox` has
`public java.lang.Integer getV()`. kotlinc boxes because each one overrides a generic `T`-returning member.
The `Ints.get` case only produces `NoSuchMethodError` because of the supertype drop (unresolved built-in).
The `IntBox` case is a resolved user interface, yet the property still needs the flag:
`primitiveBoundOverridePositions` (`MetadataClassExtractor.kt:168-175`, `:388-401`) only scans **functions**,
and only on **resolvable** interfaces.

### 5. Regression sweep with the candidate fix (functions + `isOverride`; property-type boxing added later, see Open Question 3)

`./gradlew :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test
:kettle-compiler-plugin:test :kettle-testkit:test :kettle-runtime:test :kettle-coroutines-runtime:test --continue`
took 14m49s:

| Module | Tests | Failures |
|--------|-------|----------|
| kettle-metadata-frontend | 127 | 0 |
| kettle-mapper | 388 | 0 |
| kettle-tasty-emitter | 738 | 0 |
| kettle-consumer | 40 | 0 |
| kettle-compiler-plugin | 641 | 0 |
| kettle-testkit | 343 | **1** (the expected flip of the `JsonObject` tripwire, `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt:237-265`) |
| kettle-coroutines-runtime | 15 | 0 |
| kettle-runtime | n/a | `compileTestScala` FAILED. This failure already existed before the fix (Phase 94's research notes it). The derived stdlib is untouched in any case: `kotlin-stdlib-2.4.0.jar` has **0** classes with DELEGATION members (measured). |

Every real-library proof suite passed: http4k, Arrow, koin, okhttp, ktor, exposed, kotlinx-html,
kotlin-logging, kotlinx-collections-immutable, kotlinx-datetime, atomicfu, the serialization libraries,
`AllLibrariesCollisionTest`, and `JsonReflectiveLibrariesCollisionTest`. That includes the libraries whose
derived surface grows (see "Other affected real libraries").

`FidelityReachDifferentialTest` with `assertClassesEqual("CachingRepo")` and `assertClassesEqual("IntRepo")`
added (temporarily) was RED on baseline: "class CachingRepo diverges between the IR oracle and the metadata
path ... functions=[KFunctionDecl(name=get, ...". It was GREEN with the fix. That is a direct IR-parity proof.

## Root Cause — exact mechanism

1. **Where the member is dropped.** `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt`:
   - `:77-79` — `MemberKind.FAKE_OVERRIDE, MemberKind.DELEGATION -> diagnostics.skip(fn.name, "MemberKind.${fn.kind} function, not a declared member")`
   - `:157-159` — the same for properties.
   - `:49-50` — the KDoc premise ("skipped defensively even though the metadata-level list is already
     declared-only") is **measured false for DELEGATION**. It is true for FAKE_OVERRIDE: fake overrides never
     appear in `KmClass.functions`.
   - Called from `MetadataClassExtractor.kt:283-285` (functions) and `:302-304` (properties).
2. **Why nothing else recovers it for JsonObject.** `MetadataClassExtractor.kt:140-150`:
   `index.resolve("kotlin/collections/Map")` returns null, because the built-in has no classfile.
   `ClasspathIndex.bootstrapBytesOf` (`ClasspathIndex.kt:105-114`) only covers `java/`/`javax/`. The result is
   `diagnostics.skip(name, "unresolved supertype classifier on the classpath")`, so the supertype is absent from
   `superInterfaces` (`:159`). `KOTLIN_BUILTIN_INTERFACES` (`MetadataTypeMapper.kt:122-148`) is consulted only
   for type references (`:256-273`), never for supertypes. **This is Phase 99's COLL-01 mechanism. Do not fix it
   here.**
3. **Why `CachingRepo` appeared to work.** Its supertype `kettle/reach/Repo` resolves, so Scala finds the
   inherited abstract `Repo.get` and dispatches virtually to the real forwarder. That only holds for a
   delegated **function**. A delegated **`var`** links `uses_$eq` on the delegating class, which Kettle never
   backs, so baseline gives `NoSuchMethodError`. The comments at `FidelityReachProofTest.kt:253-256` and
   `FidelityReachDifferentialTest.kt:28-31,90-97` ("benign ... recovered through the `Repo` supertype") are
   wrong for that shape.
4. **What the filter was protecting against.** Nothing that was ever measured. `git log -S "MemberKind.DELEGATION"`
   finds only `114edb71`, whose commit message says "skipped defensively". The 20-RESEARCH field table lists
   `kind` only as a possible data-class signal. The IR path made the opposite, measured choice (v0.2 Phase 12,
   `12-DELEGATION-PROBE.md`: "delegation zero-code: yes"): forwarders are ordinary eligible members. A
   duplicate-emission risk does not arise. A delegating class's own `KmClass.functions` holds exactly one
   entry per forwarder, and the interface's own declaration is emitted on the interface, not the class.
   kotlinc's final Java-interop bridges (`size()`, `values()`, `charAt`, `get(Object)`) are not in metadata.
   If a runtime-backing pass ever tries to write a same-named method, `ClassFileEditor.Emitter` skips it as
   already declared (`ClassFileEditor.kt:51`, `alreadyDeclares`).

## Recommended Fix Shape

Every change lives in `MetadataMemberExtractor.kt`, plus one shared constant. No model, mapper, emitter, or IR
change is needed.

1. **Stop skipping DELEGATION.** At `:77` keep only `MemberKind.FAKE_OVERRIDE ->` in the skip arm; DELEGATION
   falls through to the `else` arm, like DECLARATION. Do the same at `:157`.
2. **`isOverride` for delegated properties.** In the `KPropertyDecl(...)` constructed at `:170-181`, add
   `isOverride = property.kind == MemberKind.DELEGATION`. A delegation forwarder always implements an
   interface member, so this mirrors `IrModuleExtractor.kt:506`
   (`property.getter?.overriddenSymbols?.isNotEmpty()`). The model KDoc (`KotlinDecls.kt:286-290`) already
   names "a kotlinc-generated `DELEGATED_MEMBER` forwarder" as the canonical `isOverride` case. The mapper uses
   it to alias the property to its real getter (`KotlinToScala3Mapper.kt:1919`), which removes the
   ambiguity. `MetadataClassExtractor.kt:336-340` only rewrites `isOverride` for abstract properties, and a
   delegated property is `OPEN`, so the value survives.
3. **Boxed generic returns, decided by the real descriptor.** For a DELEGATION function, take
   `fn.erasedDescriptor()` (`JvmSignatureFacts.kt:18`). For a DELEGATION property, take
   `property.getterSignature?.descriptor`. If the return descriptor is the box of the member's own Kotlin
   primitive classifier (`kotlin/Int` → `Ljava/lang/Integer;`, and so on), copy the type with
   `overridesPrimitiveGenericSupertypeMember = true`. This mirrors `IrModuleExtractor.kt:395-402`. Read it
   from the compiled descriptor; do not guess it from supertypes.
   - Put the `kotlin/X` → box-descriptor table next to `PRIMITIVE_BACKED_CLASS_NAMES`
     (`MetadataClassExtractor.kt:35-38`), as one map that both sites read. Do not duplicate the eight
     literals. `kettle-metadata-frontend` cannot import `kettle-tasty-emitter`'s `JvmDescriptors.kt`
     (front-end purity).
   - Match the Kotlin classifier to its own box: an `Int` member must return exactly `Ljava/lang/Integer;`.
     That is strictly more precise than "any box".
4. **Correct the KDoc** at `:41-50` so it states the measured fact: DELEGATION members are kotlinc's real
   forwarders, emitted like declarations. Do not cite GSD IDs.
5. **Hygiene (recommended):** add `kotlin/collections/ListIterator` and `kotlin/collections/MutableListIterator`
   to `KOTLIN_BUILTIN_CLASSIFIERS` and `KOTLIN_BUILTIN_INTERFACES` (`MetadataTypeMapper.kt:60-113` / `:122-148`).
   The mapper already maps both (`Scala3TypeMapping.kt:101-102`). Without this, every
   `List`/`MutableList` delegation adds a spurious "unresolved classifier" diagnostic, and the type reference
   gets `isInterface = false`. Measured: 2 new diagnostics on the real jar, and 2 on the bare probe.

The throwaway diff that was measured (scratchpad
`/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/p96/final-patch.diff`)
is reproduced under Code Examples. It is a measurement artifact, not production code: it uses an inline
literal set and a looser "any box" match.

## Other affected real libraries (generality beyond this phase — awareness only, do not fix here)

A whole-jar scan of every probe jar wired in `kettle-testkit/build.gradle.kts`, plus http4k-core, plus
`kotlin-stdlib-2.4.0` found public classes with DELEGATION members. This is a lower bound: classes whose
superclass failed to load in the scanner were skipped.

- **Delegating over a `kotlin.collections.*` built-in** (members newly reachable after this phase; the upcast
  to `java.util.*` stays broken until Phase 99):
  - `kotlinx.serialization.json.JsonArray` (`List`)
  - `arrow.core.NonEmptyList` (`List`)
  - `arrow.core.NonEmptySet` (`Set`)
  - `kotlinx.collections.immutable.adapters.ImmutableCollectionAdapter`/`ImmutableListAdapter`/`ImmutableMapAdapter`
  - `org.http4k.core.WwwAuthenticate` (`Map`)
- **Delegating over `kotlin.Function1`/`kotlin.Comparable`** (unresolved built-ins):
  - `org.http4k.events.StdOutEvents`/`StdErrEvents`
  - `org.http4k.routing.RoutingMatch`
- **Delegating over a resolvable interface** (already reachable through the supertype; this phase adds direct
  members plus correct `var` setters):
  - `org.http4k.routing.RequestWithContext`/`ResponseWithContext`
  - `arrow.core.raise.IorRaise`/`RaiseAccumulate`/`ResultRaise`
  - the kotlinx-datetime `*Serializer` objects (12), via `KSerializer`
  - ktor `ClientSSESession`/`ClientSSESessionWithDeserialization`/`DefaultClientWebSocketSession`
  - `com.squareup.moshi.KotlinJsonAdapterFactory`
  - `org.jetbrains.exposed.v1.core.AutoIncColumnType`
  - `kotlinx.html.consumers.TraceConsumer`
  - `kotlinx.coroutines.channels.ConflatedBroadcastChannel`
  - `okhttp3.MultipartReader.Part`
  - `io.github.oshai.kotlinlogging.Slf4jMarker`, whose `getName` DELEGATION diagnostic is the one excluded at
    `KotlinLoggingRealLibraryConsumerProofTest.kt:118-128`
- **Counts:** koin-core 0; atomicfu 0; kotlin-stdlib 0.

The regression sweep above passed with all of these surfaces grown. Note for the planner: `kotlin/CharSequence`
(`Text` above) is a dropped built-in supertype too, and it is **not** in Phase 99's named classifier list.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Knowing whether a forwarder's return is boxed | A walk over the interface's generic signature, or a supertype-resolution heuristic | The member's real JVM descriptor already in metadata (`fn.erasedDescriptor()`, `property.getterSignature?.descriptor`) | It is what kotlinc actually compiled. It works for unresolvable built-ins (`Function1`, `List`) where `primitiveBoundOverridePositions` returns nothing. |
| Making `JsonObject` a `java.util.Map` from Scala | A built-in → `java.util` supertype mapping in this phase | Leave it to Phase 99 (COLL-01) | It is a different mechanism with a different requirement. Mixing them hides which fix closed which symptom. |
| Writing JVM forwarder methods for delegated members | A new runtime-backing kind | Nothing: kotlinc already compiled real forwarders on the class | `javap` shows `get(String)`, `getSize()`, etc. already present. Only the TASTY surface was missing. |
| A fixture-jar compile helper | A fourth private copy of `compilePlainFixtureJar` | Lift the existing helper (currently private copies in `NothingErasureAcceptanceTest`, `KReflectTypeAcceptanceTest`, `JvmStaticObjectMemberAcceptanceTest`) into `kettle-compiler-plugin/src/test/.../support/` and reuse it | The project owner flags repo-wide duplication. The existing KDoc already says this copy was deferred only because a prior plan's scope excluded it. |

## Common Pitfalls

### Pitfall 1: Lifting the filter and stopping there
**What goes wrong:** `JsonObject` goes GREEN, so the phase looks done. But a delegated user-interface `var` now
fails to **compile** ("Failure to disambiguate overloaded reference"), and every delegated primitive-bound
generic return (`List<Int>.get`, `(Int)->Int`, `Box<Int>.v`) compiles and then throws `NoSuchMethodError`.
**How to avoid:** Ship all three parts of the fix together, and gate on the bare fixture covering the `var`
case and the primitive-bound cases.
**Warning signs:** A green real-library test alongside no bare-fixture JVM run.

### Pitfall 2: Over-claiming SC4 with a user-interface-only fixture
**What goes wrong:** A `class X(d: Iface) : Iface by d` fixture whose interface is a resolvable,
function-only user interface is already GREEN on baseline (`StringScorer`, `CachingRepo`). It cannot fail
before the fix.
**How to avoid:** The bare fixture must include shapes that are RED on baseline:
- a built-in-supertype delegation: `Map`, `List`, `CharSequence`, `(Int) -> Int`
- a user-interface delegated `var`
- the primitive-bound generic cases

Keep the green shapes only as controls (`Comparator`, function-only user interface).

### Pitfall 3: Letting the fixture or test assert the `java.util.Map` upcast
**What goes wrong:** `val m: java.util.Map[...] = obj` stays a Type Mismatch after this phase. That is Phase
99's mechanism. Asserting it turns this phase RED for the wrong reason. Pinning it as a tripwire here would
also collide with Phase 99's own work.
**How to avoid:** Leave the upcast out of Phase 96's assertions. Phase 99 owns it.

### Pitfall 4: New front-end diagnostics read as regressions
**What goes wrong:** After the fix, `List` delegations emit located `kotlin/collections/ListIterator ...
unresolved classifier` diagnostics: 2 on the real jar, 2 on the bare probe. A test that asserts
`frontEndDiagnostics.isEmpty()` on a list-delegating fixture fails.
**How to avoid:** Add the two `ListIterator` spellings to the built-in sets (Fix Shape step 5), or scope the
fixture's diagnostic assertion to its own subjects.

### Pitfall 5: Stale symbol names in the ROADMAP success criteria
- SC3 names `JsonPrimitive.getContent()`. From Scala that is `prim.content`; `getContent()` is a measured
  `value getContent is not a member`. Assert `.content`, which is what the existing `DefaultProbe` already
  uses at line 415.
- SC1 says "both Scala matrix legs". There is one leg (`kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`).
- `isEmpty` must be called as `obj.isEmpty()` from Scala (measured: `method isEmpty in class JsonObject must be
  called with () argument`). `size`, `keys`, `values`, and `entries` are properties with no parentheses.

### Pitfall 6: Conflicting with Phase 95 in the same test file
**What goes wrong:** Phase 95 also edits `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`, in the
`Json.Default` tripwire at `:168-216` and probably `DefaultProbe`'s `Json((jb) => Unit)` workaround at
`:400-415`. Phase 96 must edit:
- the `JsonObject` tripwire at `:218-265`
- `DefaultProbe`'s now-stale comment at `:409-412`
- optionally `DefaultProbe`'s bare-primitive parse
**How to avoid:** Run the two phases sequentially in one tree, or rebase before editing. Keep Phase 96's
assertions in its own isolated Scala constant, replacing `JSON_OBJECT_GET_SCALA`. Change only the comment
lines inside `SERIALIZERS_SCALA`.

### Pitfall 7: The full testkit run writes untracked evidence into archived phase directories
**What goes wrong:** A full `:kettle-testkit:test` run created untracked
`.planning/phases/{38-companion-surface-backing,39-default-parameter-bridge-exposure,40-generic-array-vararg-support,40.1-query-facade-supertype-fix}/evidence/*.txt`
(18 files). A `git add -A` would commit them.
**How to avoid:** Use explicit pathspecs, and check `git status --short` before each commit.

### Pitfall 8: Stale comments and assertions that encode the old "benign drop" belief
These need updating; no GSD IDs in the new text:
- `FidelityReachProofTest.kt:253-256,274-281`: the DELEGATION diagnostic list is now empty. Assert
  `isEmpty()` rather than "all located".
- `FidelityReachDifferentialTest.kt:28-31,61` (the test name "every non-delegation reach construct") and
  `:90-97`: the DELEGATION `filterNot` clause becomes dead. Add `assertClassesEqual("CachingRepo")` and
  `("IntRepo")`.
- `KotlinLoggingRealLibraryConsumerProofTest.kt:118-122`: the comment about the `Slf4jMarker` DELEGATION
  diagnostic.
- `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt:218-224,409-412`.
- `MetadataMemberExtractor.kt:49-50`.

## Code Examples

### Measured candidate fix (throwaway, reverted; tighten per Fix Shape 3 before shipping)
```kotlin
// MetadataMemberExtractor.extractFunction
when (fn.kind) {
    MemberKind.FAKE_OVERRIDE -> diagnostics.skip(fn.name, "MemberKind.${fn.kind} function, not a declared member")
    // DELEGATION now falls through to the DECLARATION arm
    ...
    else -> context(scope.push(fn.typeParameters)) {
        KFunctionDecl(
            name = fn.name,
            returnType = fn.returnType.toKotlin().let { rt ->
                if (fn.kind == MemberKind.DELEGATION && fn.erasedDescriptor()?.substringAfterLast(')') in BOXES)
                    rt.copy(overridesPrimitiveGenericSupertypeMember = true) else rt
            },
            ...

// MetadataMemberExtractor.extractProperty
property.kind == MemberKind.FAKE_OVERRIDE -> diagnostics.skip(...)
...
KPropertyDecl(
    name = property.name,
    type = property.returnType.toKotlin().let { rt ->
        if (property.kind == MemberKind.DELEGATION &&
            property.getterSignature?.descriptor?.substringAfterLast(')') in BOXES)   // import kotlin.metadata.jvm.getterSignature
            rt.copy(overridesPrimitiveGenericSupertypeMember = true) else rt
    },
    ...
    isOverride = property.kind == MemberKind.DELEGATION,
)
```

### SC4 bare regression fixture (measured shapes, Kotlin side)
```kotlin
package kettle.deleg

interface Greeter { fun greet(name: String): String; val salutation: String; var uses: Int }
class PoliteGreeter : Greeter {
    override fun greet(name: String): String = salutation + ", " + name
    override val salutation: String = "Hello"
    override var uses: Int = 0
}
class LoudGreeter(g: Greeter) : Greeter by g                 // RED today: JVM NoSuchMethodError uses_$eq

interface Box<T> { val v: T; fun peek(): T }
class IntBoxImpl : Box<Int> { override val v: Int = 9; override fun peek(): Int = 8 }
class IntBox(b: Box<Int>) : Box<Int> by b                    // primitive-bound generic, resolvable iface

class Registry(m: Map<String, Int>) : Map<String, Int> by m  // RED today: value get is not a member
class Names(l: List<String>) : List<String> by l             // RED today
class Ints(l: List<Int>) : List<Int> by l                    // RED today; NoSuchMethodError if fix step 3 missing
class Text(s: CharSequence) : CharSequence by s              // RED today: value length is not a member
class Doubler(f: (Int) -> Int) : (Int) -> Int by f           // RED today; NoSuchMethodError if fix step 3 missing
class Cmp(c: Comparator<String>) : Comparator<String> by c   // GREEN control (java iface resolves)
```
**Pitfall:** `class Cmp : Comparator<String> by Comparator { a, b -> ... }` does not compile under kotlinc 2.4
("Classifier 'typealias Comparator' does not have a companion object"). Take the delegate as a constructor
parameter.

### SC4 Scala consumer assertions (measured shapes and values)
```scala
package kettle.consumer.deleg
import kettle.deleg.*

object UserIface:       // "Hello, K|Hello|4"
  def run: String =
    val g = new LoudGreeter(new PoliteGreeter())
    g.uses = 4
    g.greet("K") + "|" + g.salutation + "|" + g.uses
object IntBoxDeleg:     // "8|9"
  def run: String = { val b = new IntBox(new IntBoxImpl()); "" + b.peek() + "|" + b.v }
object MapDeleg:        // "2|true|false|2|false|2"
  def run: String =
    val r = new Registry(java.util.Map.of("a", 1, "b", 2))
    "" + r.get("b") + "|" + r.containsKey("a") + "|" + r.containsKey("z") + "|" + r.size + "|" + r.isEmpty() + "|" + r.keys.size
object ListDeleg:       // "y|3|true|2"
  def run: String = { val n = new Names(java.util.List.of("x", "y", "z")); n.get(1) + "|" + n.size + "|" + n.contains("z") + "|" + n.indexOf("z") }
object IntListDeleg:    // "6|3|true|2"
  def run: String = { val n = new Ints(java.util.List.of(5, 6, 7)); "" + n.get(1) + "|" + n.size + "|" + n.contains(7) + "|" + n.indexOf(7) }
object CharSeqDeleg:    // "5|e|el"
  def run: String = { val t = new Text("hello"); "" + t.length + "|" + t.get(1) + "|" + t.subSequence(1, 3) }
object FnDeleg:         // "42"
  def run: String = "" + new Doubler((i: Int) => i * 2).invoke(21)
object CmpDeleg:        // "1"
  def run: String = "" + new Cmp(java.util.Comparator.comparingInt[String]((s: String) => s.length)).compare("aaa", "b")
```
Derivation and run harness: the `NothingErasureAcceptanceTest` pattern. That is a kctfork compile with
`compilerPluginRegistrars = emptyList()`, then jar → `DerivedJarAssembler.assemble(plainJar, classpath =
listOf(stdlib), ...)`, then `ScalaOracle.compile(..., options = listOf("-Werror"))`, then
`ScalaOracle.invokeObjectMethod(...)`. Compile each consumer in its own unit, so one RED shape cannot hide
another. Use `ConsumerJarOracle.kotlinStdlibJar` for the stdlib path; it resolves by filename.

### JsonObject real-library value assertion (replaces the tripwire at `:218-265`)
```scala
package kettle.consumer.serializationjson
object JsonObjectMapAccessProbe:
  def run: String =
    val parsed = kotlinx.serialization.json.Json(
      (jb: kotlinx.serialization.json.JsonBuilder) => kotlin.Unit.INSTANCE,
    ).parseToJsonElement("{\"n\":3,\"m\":4}")
    val obj = kotlinx.serialization.json.JsonElementKt.getJsonObject(parsed)
    obj.get("n").toString + "|" + obj.containsKey("n") + "|" + obj.containsKey("zz") + "|" + obj.size +
      "|" + obj.isEmpty() + "|" + obj.keys.size
// measured: "3|true|false|2|false|2"
```
If Phase 95 lands first and `Json.Default` becomes reachable, the `Json((jb) => Unit)` construction may
switch to it. This phase does not depend on that.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Metadata path drops `MemberKind.DELEGATION` "defensively" | Emit them as declared members, with `isOverride` and descriptor-based boxing, as the IR path does | This phase | Delegated members become reachable whatever happens to the supertype. Delegated `var`s stop throwing `NoSuchMethodError`. |
| Primitive-bound override detected only through resolvable interfaces' generic signatures (`primitiveBoundOverridePositions`) | For DELEGATION members, read it from the real JVM descriptor | This phase (DELEGATION-scoped) | Works for `Function1`/`List`/`Map` built-ins and for properties. Declared (non-delegated) overrides of unresolvable built-ins keep the old behaviour (Open Question 2). |

## Open Questions

1. **Should the descriptor-based boxing rule apply to every function, not just DELEGATION?**
   - What we know: a declared `override fun invoke(i: Int): Int` in `class D : (Int) -> Int` has the same
     unresolved-built-in blind spot in `primitiveBoundOverridePositions` (`MetadataClassExtractor.kt:168-175`).
     A non-null `Int` member compiles to a boxed descriptor only when it overrides a generic `T`. The rule
     looks safe in general.
   - What's unclear: that generalization was **not measured**. The regression sweep ran with the rule scoped
     to DELEGATION only.
   - Recommendation: keep it DELEGATION-scoped in this phase. Record the declared-override case as a named
     follow-up or Known gap. Phase 99, which resolves built-in supertypes, may supersede it anyway.
2. **A delegated generic-primitive `var` setter** (`interface Cell<T> { var value: T }`,
   `class IntCell(c: Cell<Int>) : Cell<Int> by c`; kotlinc likely compiles `setValue(Ljava/lang/Integer;)V`).
   - What we know: the getter side is covered by Fix Shape 3, measured on `IntBox.v`.
   - What's unclear: whether the mapper/emitter applies `overridesPrimitiveGenericSupertypeMember` to the
     **setter parameter** erasure. Not measured.
   - Recommendation: add `IntCell` to the bare fixture as a generality probe. If it fails, either extend the
     fix (setter descriptor via `property.setterSignature`) or pin it as a named gap. Do not silently drop it.
3. **Property-type boxing was measured on the bare probe only, not in the full regression sweep.**
   - What we know: the 14m49s sweep ran with steps 1, 2, and function-level step 3. The property-level step 3
     was added afterwards and measured on the bare probe only (all shapes GREEN, including `IntBox.v`).
   - Recommendation: the phase-gate full sweep must run with the final shape. The risk is low, because the
     rule only fires for DELEGATION properties with a boxed getter descriptor.
4. **Where the bare fixture lives.**
   - Recommendation: a new `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt`.
     The in-test kctfork pattern was measured working in this session.
   - Rejected alternative: extending `kettle-testkit/src/reachFixture/kotlin/kettle/reach/ReachSurface.kt`.
     That ripples into `ReachFixtureHygieneTest`, `FidelityReachProofTest`, and
     `FidelityReachDifferentialTest`'s whole-fixture diagnostics assertion, including the new `ListIterator`
     diagnostics.
   - Still worth doing: add the two `assertClassesEqual` calls to `FidelityReachDifferentialTest`. They are
     cheap, measured RED to GREEN, and give an IR-parity proof that the bare acceptance test does not.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 via Gradle; kctfork in-process kotlinc 2.4.0; `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution |
| Config file | None dedicated; each module's `build.gradle.kts` (`configureKettlePluginTest()` in `kettle-compiler-plugin/build.gradle.kts:293`; the `kotlinxSerializationJsonProbe` configuration in `kettle-testkit/build.gradle.kts:954,1097`) |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPath*" --tests "*FidelityReachDifferentialTest*" --rerun` / `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` |
| Full suite command | `./gradlew :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-coroutines-runtime:test --continue` (about 15 min measured; `:kettle-runtime:compileTestScala` fails before and after the change) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|--------------|
| SERFIX-02 (SC1, SC2) | `JsonObject.get("n")`, `containsKey`, `size`, `isEmpty()`, `keys` return real values from a real JVM against the real derived jar | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` | ✅ file exists. Its tripwire at `:237-265` must flip to a value assertion (it is RED once the fix lands, which is the expected flip). |
| SERFIX-02 (SC3) | `JsonPrimitive.content` still returns the real value | regression | same command (`DefaultProbe` at `:400-415` asserts `parts[1] == "3"`) | ✅ |
| SERFIX-02 (SC4) | Bare `class X(...) : Iface by d` shapes: user-iface fun/val/var, generic primitive-bound, `Map`/`List`/`List<Int>`/`CharSequence`/`Function1` built-ins, plus a `Comparator` control. Each compiles under `-Werror` and returns its measured value on a real JVM. | integration (kctfork → derive → scalac → JVM) | `./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPath*" --rerun` | ❌ Wave 0 |
| SERFIX-02 (IR parity) | The metadata path's `CachingRepo`/`IntRepo` equal the IR oracle | differential | `./gradlew :kettle-compiler-plugin:test --tests "*FidelityReachDifferentialTest*" --rerun` | ✅ add 2 assertions (measured RED on baseline, GREEN on the fix) |
| SERFIX-02 (no hidden drop) | No `MemberKind.DELEGATION` diagnostic remains on the reach fixture | regression | `./gradlew :kettle-testkit:test --tests "*FidelityReachProofTest*" --rerun` | ✅ tighten `:274-281` to `isEmpty()` |
| SERFIX-02 (unit) | `MetadataMemberExtractor` keeps a DELEGATION function or property, sets `isOverride` on the property, and sets the box flag only when the descriptor's return is the member's own box | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataMemberExtraction*" --rerun` | ✅ the file exists (`MetadataMemberExtractionTest.kt`); add cases |

### Sampling Rate
- **Per task commit:** the quick run command for the files that task touches.
- **Per wave merge:** both quick commands, plus `:kettle-metadata-frontend:test`.
- **Phase gate:** the full-suite command above, with the final fix shape (Open Question 3). Expected result:
  only the pre-existing `:kettle-runtime:compileTestScala` failure. Then `git status --short`, because of the
  untracked evidence directories (Pitfall 7).
- No consumer-cache clear is needed for these tests: every one of them calls `DerivedJarAssembler.assemble`
  directly, and `DerivedJarCache` is not involved. Clear `~/.kettle/consumer-cache` anyway before any
  Gradle-plugin-based validation run.

### Wave 0 Gaps
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt`,
  the SC4 bare fixture and consumers above, written RED-first. Expected RED on baseline: `MapDeleg`,
  `ListDeleg`, `IntListDeleg`, `CharSeqDeleg`, and `FnDeleg` fail to compile ("not a member"); `UserIface`
  fails on the JVM (`NoSuchMethodError uses_$eq`).
- [ ] Shared plain-fixture-jar helper in `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/`
  (see Don't Hand-Roll). Optionally migrate the three existing private copies.
- [ ] New `MetadataMemberExtractionTest` cases for DELEGATION (keep / isOverride / box flag, including a
  negative control: a DELEGATION member returning a non-boxed primitive descriptor must not get the flag).
- [ ] No framework install needed.

## Sources

### Primary (HIGH confidence — direct measurement this session, isolated worktree on `d8581779`)
- `javap -p` on the real `kotlinx-serialization-json-jvm-1.11.0.jar` (`JsonObject`) and on the kctfork-compiled
  bare fixture (`Doubler`, `Ints`, `IntBox`, `IntBoxImpl`, `LoudGreeter`, `Text`).
- `kotlin-metadata-jvm 2.4.0` dump of `JsonObject`/`JsonArray` `@Metadata`, and a whole-jar DELEGATION scan of
  15 probe jars plus http4k-core plus kotlin-stdlib-2.4.0 (throwaway tools in the session scratchpad).
- Real derivations, `-Werror` scalac 3.9.0 compiles, and JVM runs, before and after the throwaway fix (scratch
  tests, deleted).
- The full regression sweep (8 Gradle test tasks, `--continue`, 14m49s) with the candidate fix applied.
- Source reads:
  - `MetadataMemberExtractor.kt` (full)
  - `MetadataClassExtractor.kt:60-401`
  - `ClasspathIndex.kt` (full)
  - `MetadataTypeMapper.kt:60-160,245-275`
  - `InheritedPropertyNames.kt:55-110`
  - `JvmSignatureFacts.kt`
  - `KotlinDecls.kt:270-300`
  - `KotlinToScala3Mapper.kt:1880-1925`
  - `IrModuleExtractor.kt:380-405,495-510`
  - `PlainAccessorRuntimeBacking.kt:1-200`
  - `ClassFileEditor.kt:47-75,151-181`
  - `FidelityReachProofTest.kt:246-330`
  - `FidelityReachDifferentialTest.kt` (full)
  - `InterfaceDelegationAcceptanceTest.kt`/`InterfaceDelegationProbeTest.kt` (headers)
  - `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` (full; the post-`b18cb422` version, with the
    stdlib-ordering workaround already removed)
  - `docs/FEATURE_PARITY.md:120,365-374,401-418`
- `git log -S "MemberKind.DELEGATION"` → `114edb71`, and `20-RESEARCH.md`/`12-01-SUMMARY.md` in the archived
  milestones.

### Secondary (MEDIUM confidence)
- None needed.

### Tertiary (LOW confidence)
- Open Question 2 (setter-side boxing) and Open Question 1 (declared-override generalization) are unmeasured
  and labelled as such.

## Metadata

**Confidence breakdown:**
- Root cause: HIGH. Reproduced and reversed by the minimal change, with an IR-parity differential going RED on
  baseline and GREEN on the fix.
- Fix shape: HIGH for the three measured parts. MEDIUM for the tightened "own-box" match and the shared
  constant, which are a refinement of the measured looser rule and must be re-measured.
- Pitfalls: HIGH. Pitfalls 1-4 and 7 were each hit in this session. Pitfalls 5, 6, and 8 are direct source
  facts.

**Research date:** 2026-10-21
**Valid until:** any change to `MetadataMemberExtractor.kt`, `MetadataClassExtractor.kt`'s supertype
resolution (Phase 99 will change it), or the mapper's `isOverride`/`targetName` rule. If Phase 99 lands first,
re-run the bare probe: the built-in shapes will then also gain `java.util.*` parents, and the delegated
members must not conflict with the inherited Java ones (for example `values` vs `values()`, `size` vs
`size()`).
