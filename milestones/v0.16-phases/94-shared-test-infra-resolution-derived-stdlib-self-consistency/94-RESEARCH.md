# Phase 94: Shared Test-Infra Resolution & Derived-Stdlib Self-Consistency - Research

> **Planning-time notes (2026-10-20) -- the PLAN files, not this research, are what executors follow:**
> - Superseded by measurement: Open Question 2 / Validation Architecture's `:kettle-runtime:test --tests "*ArrayDeque*"`.
>   `:kettle-runtime:compileTestScala` is a standing pre-existing compile failure, so no kettle-runtime test runs;
>   the STDLIB-01 proof lives in kettle-testkit (`DerivedStdlibSelfConsistencyTest`).
> - Fix-shape step 3 ("skip both getter and setter") is narrowed to a per-method name+descriptor check: Kettle's
>   setter is `<name>_$eq`, which no kotlinc bridge uses, so `ArrayDeque` keeps its working `size_$eq` setter.
> - Generality probe measured at planning time: loading every class of the current derived stdlib jar
>   (scala-library 3.9.0 on the loader) fails on exactly 1/1251 classes (ArrayDeque); the real stdlib loads 994/994.
> - Not found by this research: 18 kettle-testkit test files carry private copies of the same
>   `Unit::class.java.protectionDomain` stdlib lookup; plan 94-01 routes them through the fixed helper. Both
>   real-library workarounds (koin-core `runReal`, kotlinx-serialization-json `runProbe`) are removed by 94-03.

**Researched:** 2026-10-20
**Domain:** Gradle multi-project classpath resolution (artifact-set shadowing) + Kettle's own runtime-backing
bytecode-patching engine (`kettle-tasty-emitter`)
**Confidence:** HIGH — both root causes were reproduced directly against the real, unmodified tree (a live
Gradle artifact-resolution dump and `javap -p`/`javap -c` on the real derived jar vs. the real published
`kotlin-stdlib-2.4.20.jar`), not inferred from `docs/FEATURE_PARITY.md`'s prose.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None stated as locked — see Claude's Discretion below (the phase's own CONTEXT.md puts everything here).

### Claude's Discretion
This is a pure internal-engine/test-infrastructure bug-fix phase, not a user-facing design surface — there
is no DSL, API shape, or visual/interaction choice to discuss. ROADMAP.md's own success criteria are already
fully specific and falsifiable (exact jar sha256 identity check, exact `IncompatibleClassChangeError`
elimination, exact regression-fixture requirements). All implementation choices (where exactly to intercept
the shadowed resolution, how exactly to fix the `ArrayDeque`/`AbstractMutableList` override inconsistency)
are at Claude's discretion, to be determined by the phase's own research reading the real
`ConsumerJarOracle.kt` and the derivation pass that marks `AbstractMutableList.size()` `final`.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| TESTINFRA-01 | `ConsumerJarOracle.kotlinStdlibJar` resolves the real published `kotlin-stdlib` jar even inside `kettle-testkit` itself, instead of silently substituting `kettle-runtime`'s derived stdlib copy. | Root cause reproduced live (see "Reproduction Evidence" below): `kettle-testkit:test`'s `testRuntimeClasspath` resolves BOTH `kotlin-stdlib-derived.jar` (classifier `derived-stdlib`, from `project(:kettle-runtime)`'s `runtimeElements`) and the real `kotlin-stdlib-2.4.20.jar`, with the derived one ordered BEFORE the real one. `ConsumerJarOracle.kotlinStdlibJar`'s classloader-introspection mechanism (`Unit::class.java.protectionDomain.codeSource.location`) is therefore non-deterministic/order-dependent and currently resolves to the wrong jar. Concrete fix mechanism identified below (filename-pattern classpath scan, matching the project's own already-proven workaround idiom). |
| STDLIB-01 | `kettle-runtime`'s derived `kotlin.collections.ArrayDeque`/`AbstractMutableList` pair is internally consistent — `ArrayDeque` no longer overrides a method the derivation marked `final` on `AbstractMutableList`. | Root cause isolated to one exact file/function: `PlainAccessorRuntimeBacking.kt`'s `apply()` (lines 108–210), fed by `RuntimeBackingSpec.kt`'s `plainAccessorsSpec()` (lines 1114–1125) and its top-level call site (line 697–698). Confirmed via `javap`: the REAL, unmodified `kotlin-stdlib-2.4.20.jar`'s `ArrayDeque` has NO `size()` method at all (only `getSize()`); it inherits an already-correct, already-`final` Java-interop `size()` bridge from `AbstractMutableList` (`public final int size(){ return this.getSize(); }`, itself calling `getSize()` virtually — i.e., it already dispatches correctly to `ArrayDeque`'s own override). Kettle's `PlainAccessorRuntimeBacking` unconditionally synthesizes a brand-new, non-final `size()` forwarder directly onto `ArrayDeque.class` for its own concrete `size` property, which illegally overrides the inherited `final` method. A near-identical bug (a class's OWN abstract re-declaration of `size`) was already found and fixed for `kotlin.collections.AbstractList` (see the `isAbstract` exclusion filter in `plainAccessorsSpec`, with its own KDoc citing the exact same `IncompatibleClassChangeError` family) — but that fix does not catch the `ArrayDeque` case because `ArrayDeque`'s own `size` property is concretely declared (not abstract), several classes BELOW the ancestor that already owns the final bridge. |

</phase_requirements>

## Summary

Both requirements are two measured facets of one Gradle-classpath-plus-derivation-engine chain reaction, but
they are genuinely two independent fixes in two different modules, exactly as `docs/FEATURE_PARITY.md`
already frames them (a cross-cutting test-infra gap, and a separate, generalizable engine bug it happened to
expose). Neither fix requires architecture discovery — both root causes are now pinned to an exact
file/line, with a direct bytecode-level (`javap`) reproduction confirming the measured mechanism, not the
prose summary in `docs/FEATURE_PARITY.md` or `KoinCoreRealLibraryConsumerProofTest.kt`'s own workaround KDoc.

**TESTINFRA-01** is a Gradle artifact-resolution fact, confirmed live: `kettle-testkit`'s
`testImplementation(project(":kettle-runtime"))` dependency (declared to reach `kettle-runtime`'s
`CoroutineSuspended` marker type) ALSO drags in `kettle-runtime`'s own extra `runtimeElements` artifact — the
`kotlin-stdlib-derived.jar` classified artifact `kettle-runtime/build.gradle.kts` deliberately publishes
alongside its main jar (its own KDoc already warns consumers about exactly this risk: "A consumer that also
resolves the PLAIN kotlin-stdlib ... gets BOTH files on its runtime classpath"). `ConsumerJarOracle`'s
`kotlinStdlibJar` resolves the wrong one because its mechanism — reading `kotlin.Unit`'s own loaded
`Class`'s `protectionDomain.codeSource` — is a classloader-order-dependent heuristic, and Gradle's resolved
artifact order places the derived jar BEFORE the real one on `kettle-testkit:test`'s classpath (measured
directly, see Reproduction Evidence).

**STDLIB-01** is a genuine, generalizable Kettle derivation-engine bug: `PlainAccessorRuntimeBacking`
synthesizes a brand-new bare-named accessor method for every concrete (non-abstract) class property,
without ever checking whether an ancestor class in the REAL compiled hierarchy already provides an
equivalent, already-`final` Java-interop bridge method of the identical name+descriptor. `ArrayDeque`
inherits exactly such a bridge from `AbstractMutableList` (itself the real, unmodified kotlinc output,
unrelated to Kettle) — and Kettle's own synthesized `size()` illegally overrides it. The project's OWN prior
fix for a structurally adjacent case (`AbstractList`'s own abstract re-declaration of `size`) is visible
directly in the code and explains the pattern, but its guard (`isAbstract` exclusion) does not reach this
shape (concrete property, inherited final bridge from several classes up the hierarchy).

**Primary recommendation:** Fix TESTINFRA-01 by replacing `ConsumerJarOracle.kotlinStdlibJar`'s
classloader-introspection mechanism with an explicit, deterministic classpath scan for the real stdlib jar's
filename pattern (the exact pattern already proven as a per-test workaround in
`KoinCoreRealLibraryConsumerProofTest.kt`), scanning the JVM's actual classpath
(`System.getProperty("java.class.path")`) rather than relying on which same-named class a classloader
happens to resolve first. Fix STDLIB-01 by extending `PlainAccessorRuntimeBacking.apply` to accept the same
`hostClassBytes: (String) -> ByteArray?` ancestor-lookup callback `ModuleFacadeRuntimeBacking`/`CaseClassRuntimeBacking`/
`DefaultForwarderRuntimeBacking` already use, walk the superclass chain (mirroring
`ModuleFacadeRuntimeBacking`'s own `MAX_SUPERCLASS_CHAIN_HOPS` pattern), and skip synthesizing any accessor
whose name+descriptor is already declared `final` by an ancestor — the inherited final bridge already
virtually dispatches to this class's own getter correctly, so skipping is not just safe but strictly
correct.

## Reproduction Evidence

### TESTINFRA-01 — live Gradle artifact-resolution dump

Ran a throwaway init-script task resolving `:kettle-testkit:testRuntimeClasspath` and printing every
resolved artifact with its originating component and classifier (never committed; config-cache disabled to
allow eager resolution). Relevant excerpt, in Gradle's own resolved order:

```
ARTIFACT: kettle-runtime-0.1.0-SNAPSHOT.jar      [id=project ':kettle-runtime'] [classifier=null]
ARTIFACT: kotlin-stdlib-derived.jar              [id=project ':kettle-runtime'] [classifier=derived-stdlib]
ARTIFACT: kettle-util-0.1.0-SNAPSHOT.jar         [id=project ':kettle-util']    [classifier=null]
ARTIFACT: kotlin-stdlib-2.4.20.jar               [id=org.jetbrains.kotlin:kotlin-stdlib:2.4.20] [classifier=null]
```

`kotlin-stdlib-derived.jar` (from `kettle-runtime`'s own `deriveStdlibJar` task output,
`kettle-runtime/build/kettle-derived/kotlin-stdlib-derived.jar`) is resolved and placed on the classpath
BEFORE the real `kotlin-stdlib-2.4.20.jar`. Both coexist because `kettle-testkit`'s
`build.gradle.kts:1036` declares a plain `testImplementation(project(":kettle-runtime"))` with no artifact
selector and no exclusion — unlike `kettle-coroutines-runtime/build.gradle.kts:54-58`, which deliberately
`exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")`s on its own `implementation(project(":kettle-runtime"))`
dependency specifically because of this exact risk (see that file's own comment, lines 47-52). The JVM's
classloader resolves same-named classes (`kotlin.Unit`, present in BOTH jars) in classpath order, so
`Unit::class.java.protectionDomain.codeSource.location` deterministically returns the DERIVED jar's path
inside `kettle-testkit`'s own test JVM — confirmed, not merely plausible.

**Root file:** `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt:64-69`:
```kotlin
val kotlinStdlibJar: Path by lazy {
    Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )
}
```

**Already-proven workaround idiom** (per-test-file only, in
`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt:103-111`):
select the real jar from the resolved classpath file list by filename pattern, never by classloader
introspection:
```kotlin
val stdlibJarShape = Regex("^kotlin-stdlib-[0-9]+\\.[0-9]+\\.[0-9]+\\.jar$")
val realStdlib = siblings.single { stdlibJarShape.matches(it.fileName.toString()) }
```
This pattern deliberately excludes any `kotlin-stdlib-derived.jar`/`kotlin-stdlib-derived-*.jar` name (the
derived artifact's filename never matches `^kotlin-stdlib-[0-9]+\.[0-9]+\.[0-9]+\.jar$` — confirmed by its
actual produced name, `kotlin-stdlib-derived.jar`, from `kettle-runtime/build.gradle.kts`'s own
`derivedJar.set(layout.buildDirectory.file("kettle-derived/kotlin-stdlib-derived.jar"))`).

### STDLIB-01 — direct `javap` comparison, real jar vs. derived jar

Real, unmodified `kotlin-stdlib-2.4.20.jar` (resolved from the Gradle cache):
```
$ javap -p -classpath <extracted> kotlin.collections.AbstractMutableList
  public abstract int getSize();
  public final int size();

$ javap -p -classpath <extracted> kotlin.collections.ArrayDeque
  private int size;
  public int getSize();
  (— no size() method at all —)

$ javap -v -classpath <extracted> kotlin.collections.ArrayDeque | grep super_class
  super_class: #5    // kotlin/collections/AbstractMutableList

$ javap -c kotlin.collections.AbstractMutableList   # body of size()
  public final int size();
    Code:
       0: aload_0
       1: invokevirtual #150     // Method getSize:()I
       4: ireturn
```
`AbstractMutableList.size()` is a real, kotlinc-authored, `final` Java-interop bridge that virtually
dispatches to `getSize()` — so it ALREADY calls `ArrayDeque`'s own override correctly, with zero Kettle
involvement, in the real jar.

`kettle-runtime/build/kettle-derived/kotlin-stdlib-derived.jar` (Kettle's own derivation output, produced by
`kettle-runtime`'s `deriveStdlibJar` Gradle task):
```
$ javap -p -classpath <extracted> kotlin.collections.AbstractMutableList
  public abstract int getSize();
  public final int size();          # UNCHANGED vs. the real jar

$ javap -p -classpath <extracted> kotlin.collections.ArrayDeque
  private int size;
  public int getSize();
  public int size();                # NEW — synthesized by Kettle, NOT final
  public void size_$eq(int);
```
This is the exact, byte-level confirmation of the measured `IncompatibleClassChangeError: class
kotlin.collections.ArrayDeque overrides final method kotlin.collections.AbstractMutableList.size()I`
`docs/FEATURE_PARITY.md` already records: `ArrayDeque.class` now carries a NEW, non-final `size()` method
that Kettle itself added, illegally overriding the inherited `final` one.

## Root Cause — STDLIB-01, exact mechanism

**File:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt`

`PlainAccessorRuntimeBacking.apply(spec, rootClassBytes)` (lines 108-210) augments a class's OWN compiled
`.class` bytes with one new method PER entry in `spec.accessors`, unconditionally:
```kotlin
// lines 155-176
val augmentedRoot = ClassFileEditor.augment(rootClassBytes, addInterfaces = emptyList()) {
    for (accessor in realAccessors) {
        method(accessor.name, "()${accessor.descriptor}") {
            visitVarInsn(Opcodes.ALOAD, 0)
            // ... GETFIELD or INVOKEVIRTUAL getX() ...
            visitInsn(Type.getType(accessor.descriptor).getOpcode(Opcodes.IRETURN))
        }
    }
    // ... same for mutable setters ...
}
```
There is NO check here (or in its caller) for whether an ancestor class in the real compiled hierarchy
already declares a method with the identical name+descriptor, `final` or otherwise.

`spec.accessors` is built by `RuntimeBackingSpec.kt`'s `plainAccessorsSpec()` (lines 1114-1125):
```kotlin
private fun plainAccessorsSpec(
    rootInternalName: String,
    simpleName: String,
    values: List<Scala3ValDef>,
): RuntimeBackingSpec = RuntimeBackingSpec(
    kind = RuntimeBackingKind.PLAIN_ACCESSORS,
    rootInternalName = rootInternalName,
    moduleInternalName = "",
    simpleName = simpleName,
    accessors = values.filterNot { it.isAbstract || it.valueClassMemberBridge }
        .map { Accessor(it.name, JvmDescriptors.descriptorOf(it.type), isMutable = it.isMutable) },
)
```
invoked for a top-level plain class at line 697-698:
```kotlin
classDef.values.any { !it.isAbstract && !it.valueClassMemberBridge } ->
    plainAccessorsSpec(rootInternalName, unit.rootName, classDef.values)
```
`ArrayDeque`'s own `size` property is a CONCRETE override (real backing field, confirmed by `javap`:
`private int size;`), so `isAbstract == false` — it is NOT excluded by the existing filter, and ends up in
`spec.accessors`, triggering the brand-new `size()` method write.

**Why the project's existing, structurally adjacent fix does not already cover this:** the KDoc directly
above `plainAccessorsSpec` (lines 1094-1104) documents and guards against exactly one shape — a class's OWN
property being `isAbstract` (e.g. `kotlin.collections.AbstractList` RE-ABSTRACTING `Collection.size`,
line 787-790's KDoc: *"a brand-new, non-final `size()` forwarder... collides with the REAL, inherited,
Kotlin-compiled `AbstractCollection.size()` ... final Java-interop bridge"*). That fix is a MODEL-level
guard (`isAbstract` is a flag already known from Kotlin metadata, no bytecode/classpath lookup needed). The
`ArrayDeque` case is a DIFFERENT shape of the SAME family: the property is NOT abstract here — it is a
perfectly legitimate concrete override — but the class several levels below the one that originally bridges
the Java interop method (`AbstractMutableList`, itself several levels below `AbstractCollection`) ALSO needs
no accessor of its own, because the ALREADY-FINAL inherited bridge ALREADY dispatches correctly. Catching
this shape requires an ancestor-chain BYTECODE lookup (walking real `.class` bytes up the hierarchy), not a
model-level flag — a fundamentally different (and currently absent) check.

**A directly reusable mechanism already exists in the same codebase:**
`ModuleFacadeRuntimeBacking.kt` (lines 236, 344-355) already walks a class's real superclass chain via a
`hostClassBytes: (String) -> ByteArray?` lookup callback, stopping at `java.lang.Object` or
`MAX_SUPERCLASS_CHAIN_HOPS = 16`:
```kotlin
val chainInternalNames = mutableListOf<String>()
var current: String? = rootInternalName
var hops = 0
while (current != null && current != OBJECT_INTERNAL_NAME && hops < MAX_SUPERCLASS_CHAIN_HOPS) {
    val bytes = if (current == rootInternalName) rootBytes else hostClassBytes(current) ?: break
    chainInternalNames += current
    current = ClassReader(bytes).superName
    hops++
}
```
`PlainAccessorRuntimeBacking.apply` currently does NOT accept a `hostClassBytes` callback at all (unlike
`CaseClassRuntimeBacking.apply`, `ModuleFacadeRuntimeBacking.apply`, `DefaultForwarderRuntimeBacking.apply`,
and `InlineBodyTransplantRuntimeBacking`, all of which already do). Its sole caller,
`RuntimeBackingPass.kt:86-99`, already has the identical `hostClassBytes` reader closure available in scope
(wired for the `CASE_CLASS`/`DEFAULT_FORWARD` branches immediately above/below it, lines 56-68 and 110-119):
```kotlin
{ host ->
    rootDir.resolve("$host.class").takeIf(Files::exists)?.let(Files::readAllBytes)
}
```
— for the whole-jar stdlib derivation, `rootDir` contains every stdlib `.class` file including
`AbstractMutableList.class`, so this lookup will resolve the ancestor correctly with zero new
classpath-wiring.

**Recommended fix shape** (not prescriptive on exact code, since this is Claude's Discretion per CONTEXT.md,
but concrete enough to scope a plan):
1. Extend `PlainAccessorRuntimeBacking.apply`'s signature to accept the same
   `hostClassBytes: (String) -> ByteArray? = { null }` parameter the other `*RuntimeBacking.apply` functions
   already have (default no-op preserves every existing caller/test).
2. Before adding a given accessor's new method, walk `rootInternalName`'s real superclass chain (same
   `MAX_SUPERCLASS_CHAIN_HOPS` pattern as `ModuleFacadeRuntimeBacking`) and check each ancestor's own
   `ClassMemberTable`/`ClassReader`-read method set for a `final`-flagged method with the identical
   name+descriptor.
3. Skip writing that one accessor (both getter and setter, since a `final` getter bridge implies the same
   risk for a setter) when found — this must be a per-accessor skip, not a whole-spec skip, since a plain
   class can have both a genuinely-needed accessor (e.g. a Kettle-authored property with no interop bridge)
   and an already-bridged one (`size`) at once.
4. Update `RuntimeBackingPass.kt:88` to pass the SAME `hostClassBytes` closure already written for
   `CASE_CLASS`/`DEFAULT_FORWARD` immediately adjacent to it.
5. Generality check (per `kettle-measurement-first-planning`'s "generality probe"): grep the real stdlib for
   other classes implementing `java.util.Collection`/`Map`/`List` with their own concrete property that could
   hit the same shape (e.g. `kotlin.collections.HashMap`-derived classes, `kotlin.collections.ArrayList` if
   present) before declaring the fix complete — a single-class fixture risks under-covering the bug family.

## Root Cause — TESTINFRA-01, exact mechanism

**File:** `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt:64-69` (NOTE: this file's
real path is `kettle-testkit/src/main/kotlin/...`, i.e. `main`, not `test` — the phase brief's stated path
under `src/test/kotlin/.../consumer/` does not exist; it was renamed/moved to `src/main` at some point, is a
plain top-level member of `dev.kettle.testkit`, not `dev.kettle.testkit.consumer`, and its usages import it
as `dev.kettle.testkit.ConsumerJarOracle`, confirmed directly in `KoinCoreRealLibraryConsumerProofTest.kt:5`).

`kotlinStdlibJar` is a `lazy` property that resolves the jar containing `kotlin.Unit`'s OWN loaded class, via
JVM reflection on the already-loaded `Class` object:
```kotlin
val kotlinStdlibJar: Path by lazy {
    Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())
}
```
This is correct ONLY when exactly one jar on the classpath declares `kotlin.Unit`. Inside
`kettle-testkit`'s own test JVM, TWO jars declare it: the real `kotlin-stdlib-2.4.20.jar` AND
`kettle-runtime`'s own `kotlin-stdlib-derived.jar` (reproduced live above). Whichever the JVM's system
classloader resolves first — determined entirely by classpath ORDER, itself an artifact of Gradle's own
dependency-resolution algorithm, never something `ConsumerJarOracle` controls or asserts — silently decides
the outcome. Measured: the derived jar wins in `kettle-testkit`'s own test JVM today.

**Why both jars are on the classpath at all:** `kettle-testkit/build.gradle.kts:1036` depends on
`project(":kettle-runtime")` ONLY to reach its `CoroutineSuspended` marker type (comment at
lines 1033-1035: *"kettle-runtime's own CoroutineSuspended marker type -- scalac needs it on the classpath to
resolve ... kettle-runtime/src/main never depends on kettle-testkit."*) — it has NO actual need for
`kettle-runtime`'s OWN derived-stdlib artifact. `kettle-runtime/build.gradle.kts` (lines ~177-185) publishes
that derived jar as an ADDITIONAL `runtimeElements` artifact (classifier `derived-stdlib`) specifically so
`kettle-coroutines-runtime` can consume it — but any OTHER project dependency on `:kettle-runtime` gets it
too, by Gradle's own artifact-set semantics (an `artifacts.add("runtimeElements", ...)` call attaches to the
WHOLE configuration's resolved artifact set, not a separate opt-in variant). `kettle-runtime`'s own build
file explicitly documents this exact hazard in its own comment (*"A consumer that also resolves the PLAIN
kotlin-stdlib ... gets BOTH files on its runtime classpath, which non-deterministically shadows its own
compiled bytecode's expected shape ... The consumer is responsible for excluding the plain kotlin-stdlib from
its own runtime classpath"*) and names the fix pattern already applied elsewhere
(`kettle-coroutines-runtime/build.gradle.kts:54-58`):
```kotlin
implementation(project(":kettle-runtime")) {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}
compileOnly("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")
```
**This exact pattern is the WRONG fix for `kettle-testkit`**, though: `kettle-coroutines-runtime` wants to
rely SOLELY on the derived stdlib at runtime (hence excluding the plain one). `kettle-testkit` wants the
OPPOSITE — it needs the REAL plain `kotlin-stdlib` jar specifically, to supply derived CONSUMER jars'
(Arrow, koin-core, etc.) runtime classpath with real `kotlin.jvm.internal.Intrinsics` and friends (see
`ConsumerJarOracle.kt`'s own comment at lines 56-63). Excluding the module entirely would remove BOTH jars
(including the one `kettle-testkit` actually needs), and would not by itself fix the underlying
non-determinism if some OTHER project dependency ever reintroduces a derived-stdlib-publishing module onto
the same test classpath.

**Recommended fix shape:** fix `ConsumerJarOracle.kotlinStdlibJar` itself to be classpath-order-independent,
reusing the exact filename-pattern-matching mechanism already proven correct as a local workaround in
`KoinCoreRealLibraryConsumerProofTest.kt` (see Reproduction Evidence above), scanning
`System.getProperty("java.class.path")` (standard JVM system property; `kettle-testkit:test` is a plain
forked JVM, so this property reliably contains Gradle's full resolved test classpath) split on
`File.pathSeparator`, filtering to the one entry whose filename matches `^kotlin-stdlib-[0-9]+\.[0-9]+\.[0-9]+\.jar$`
(a pattern that, by construction, can never match `kotlin-stdlib-derived.jar` or any classifier-decorated
name). This directly satisfies ROADMAP.md's own SC1 ("resolves and returns the real published `kotlin-stdlib`
jar by sha256 identity, not `kettle-runtime`'s own derived copy — proven by a dedicated regression test
asserting the returned jar's hash matches the real Gradle-resolved artifact"), is a pure behavior fix inside
the SAME file the phase brief names, and requires zero build-file changes. A complementary (optional,
belt-and-suspenders) build-level mitigation — having `kettle-testkit`'s own
`testImplementation(project(":kettle-runtime"))` select only the default (non-classified) artifact via an
explicit `artifact { ... }` block — is a secondary hardening option the planner may consider, but is not
required to satisfy the stated success criteria once the classloader-introspection mechanism itself is
replaced.

**Secondary consideration — classpath feed vs. classloader read:** since `kotlinStdlibJar` is consumed by
`ConsumerJarOracle.run`/`assertRoundTrips`/`assertRoundTripsAgainst` to build the EXECUTION classpath for
derived consumer jars, the fix must keep returning a `Path` (not the whole file list) — the existing call
sites (`listOf(outDir, derived.derivedJar, kotlinStdlibJar) + derived.extraRuntimeJars`) all expect exactly
one jar back.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Resolving "the real jar for class X among several same-named candidates on the classpath" | A new classpath-introspection utility class | The already-proven `Regex("^kotlin-stdlib-[0-9]+\\.[0-9]+\\.[0-9]+\\.jar$")` filename-match idiom, already used once in this exact codebase (`KoinCoreRealLibraryConsumerProofTest.kt`) | It is already measured correct against this exact ambiguity, in this exact project, against this exact pair of jars |
| Ancestor-class bytecode lookup for an inherited method check | A brand-new classfile-walking utility | `ModuleFacadeRuntimeBacking`'s existing `hostClassBytes: (String) -> ByteArray?` + superclass-chain-walk pattern (`MAX_SUPERCLASS_CHAIN_HOPS`), and `RuntimeBackingPass.kt`'s already-wired `rootDir`-relative reader closure | The exact same mechanism, with the exact same safety bound (16 hops, stop at `java.lang.Object`), is already production code one file away — reinventing it risks a second, subtly different ancestor-walk with its own bugs |

**Key insight:** both fixes are "use the pattern this codebase already proved correct one call site away,"
not "design a new mechanism." The phase's hardest work was isolating WHICH existing pattern applies where,
not inventing new machinery.

## Common Pitfalls

### Pitfall 1: Fixing TESTINFRA-01 at the build-file level only
**What goes wrong:** Excluding `kotlin-stdlib` from `kettle-testkit`'s `kettle-runtime` dependency (mirroring
`kettle-coroutines-runtime`'s pattern) removes the ambiguity locally, but `ConsumerJarOracle.kotlinStdlibJar`
remains fundamentally non-deterministic (classloader-order-dependent) and will silently break again the
moment any future project dependency re-introduces a same-named class from a second jar.
**Why it happens:** The symptom (two jars, one shadows the other) looks like a dependency-hygiene problem,
and the project's own established pattern (`kettle-coroutines-runtime`'s exclude) is right there to copy.
**How to avoid:** Fix the HELPER's own resolution mechanism (deterministic filename match), not just this
one call site's dependency graph.
**Warning signs:** A fix that touches ONLY `build.gradle.kts` and leaves `ConsumerJarOracle.kt` unchanged is
the generic-but-wrong version of this fix; ROADMAP's own SC1 explicitly asks for a regression test asserting
sha256 identity FROM INSIDE `kettle-testkit`'s own test JVM — that only proves anything if the fix lives in
the helper itself.

### Pitfall 2: Fixing STDLIB-01 by special-casing `ArrayDeque`/`size` by name
**What goes wrong:** A fixture or fix that pattern-matches on the literal strings `"ArrayDeque"`/`"size"`
closes exactly one measured symptom and leaves the general bug (any concrete property on any class several
levels below a Java-interop-bridging ancestor) open for the next real library that happens to touch it.
**Why it happens:** The measured reproduction is scoped to one pair of classes, and a name-based guard is the
fastest-looking fix.
**How to avoid:** Implement the general ancestor-final-method check (see Root Cause — STDLIB-01 above);
verify with at least one OTHER stdlib class pair beyond `ArrayDeque`/`AbstractMutableList` as a generality
probe, per `kettle-measurement-first-planning`'s own documented discipline.
**Warning signs:** A regression test whose fixture is a hand-built synthetic class named `ArrayDeque` rather
than re-deriving the REAL stdlib jar end-to-end.

### Pitfall 3: Trusting a cached derived jar across the fix
**What goes wrong:** `kettle-runtime`'s `deriveStdlibJar` Gradle task is a normal up-to-date-checked task; a
stale `build/kettle-derived/kotlin-stdlib-derived.jar` from BEFORE the fix can be re-used if Gradle considers
inputs unchanged, making a "GREEN" run meaningless.
**Why it happens:** `kettle-test-authoring`'s own documented pitfall — a GREEN run that reused a cached jar
proves nothing; this project ALSO has a separate on-disk `~/.kettle/consumer-cache` for the CONSUMER-side
pipeline, a different cache from the Gradle task cache, but both must be considered.
**How to avoid:** Use `--rerun-tasks` (or equivalent) for `:kettle-runtime:deriveStdlibJar` and clear
`~/.kettle/consumer-cache` before any RED-to-GREEN confirmation run, per the project's own established
`kettle-test-authoring` discipline.
**Warning signs:** A "fixed" verdict based on a build that did not print `deriveStdlibJar`'s own task
execution (i.e., it was `UP-TO-DATE`).

## Code Examples

### The already-proven filename-match workaround to generalize into `ConsumerJarOracle.kotlinStdlibJar`
```kotlin
// Source: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt:103-105
val stdlibJarShape = Regex("^kotlin-stdlib-[0-9]+\\.[0-9]+\\.[0-9]+\\.jar$")
val realStdlib = siblings.single { stdlibJarShape.matches(it.fileName.toString()) }
```

### The already-proven ancestor-chain-walk pattern to generalize into `PlainAccessorRuntimeBacking`
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt:236,344-355
private const val MAX_SUPERCLASS_CHAIN_HOPS = 16
// ...
val chainInternalNames = mutableListOf<String>()
var current: String? = rootInternalName
var hops = 0
while (current != null && current != OBJECT_INTERNAL_NAME && hops < MAX_SUPERCLASS_CHAIN_HOPS) {
    val bytes = if (current == rootInternalName) rootBytes else hostClassBytes(current) ?: break
    chainInternalNames += current
    current = ClassReader(bytes).superName
    hops++
}
```

### The already-wired `hostClassBytes` reader closure, one branch away from `PLAIN_ACCESSORS`
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt:59-68
CaseClassRuntimeBacking.apply(
    spec,
    Files.readAllBytes(rootClassFile),
) { host ->
    rootDir
        .resolve("$host.class")
        .takeIf(Files::exists)
        ?.let(Files::readAllBytes)
}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|---|---|---|---|
| `plainAccessorsSpec` excludes only `isAbstract`/`valueClassMemberBridge` properties | Needs to ALSO exclude any accessor whose name+descriptor is already declared `final` by a real ancestor class | Not yet changed — this phase's own fix | Generalizes the existing single-class-shape guard (`AbstractList`) into the full family (any concrete override several classes below a Java-interop-bridging ancestor) |
| `ConsumerJarOracle.kotlinStdlibJar` via classloader introspection | Deterministic classpath filename scan | Not yet changed — this phase's own fix | Removes a latent, build-graph-order-dependent flakiness risk that has already recurred twice (Phase 90, Phase 91) |

**Deprecated/outdated:** None — both fixes are additive/corrective to existing, still-current mechanisms;
nothing here is superseded by a newer Kettle or Gradle feature.

## Open Questions

1. **Does the `ArrayDeque`/`AbstractMutableList` shape recur elsewhere in the real stdlib derivation?**
   - What we know: confirmed for exactly this one pair via `javap`.
   - What's unclear: whether `kotlin.collections.HashMap`/`LinkedHashMap`/other `Abstract*`-derived concrete
     classes hit the identical shape (same family: a concrete property several classes below a class that
     already bridges a `java.util.*` interface method).
   - Recommendation: the implementing plan should re-derive the WHOLE real stdlib jar after the fix and diff
     its own `derivation-report.txt` (`kettle-runtime`'s `deriveStdlibJar` task already writes one) for any
     OTHER `IncompatibleClassChangeError`-shaped skip/diagnostic, rather than assuming `ArrayDeque` is the
     only instance — a direct generality check, not a guess.

2. **Where should the STDLIB-01 regression test live?**
   - What we know: `kettle-runtime`'s own build already wires `-Dkettle.runtime.derivedJar=...` and
     `-Dkettle.runtime.plainJar=...` system properties into its OWN test task (`build.gradle.kts`, `tasks.test`
     block), and its own test sources already mix Kotlin fixtures + Scala assertions against the derived
     stdlib.
   - What's unclear: whether the planner prefers a `kettle-runtime`-local regression test (closest to the
     derivation task that produces the artifact under test) or a `kettle-testkit`-hosted one (closest to
     where the bug was discovered, and where `KoinCoreRealLibraryConsumerProofTest.kt`'s own workaround needs
     to be removed per ROADMAP SC3).
   - Recommendation: SC3 (removing `KoinCoreRealLibraryConsumerProofTest.kt`'s own local workaround) is only
     satisfiable from `kettle-testkit`; a SEPARATE, more minimal regression (constructing/mutating a derived
     `ArrayDeque` directly through its `AbstractMutableList`-typed reference) can live in either module —
     `kettle-runtime` is the more natural home since it already owns the derivation task and its system
     properties, but `kettle-testkit` already has the richer Scala-consumer-proof test infrastructure
     (`ConsumerJarOracle`/`ScalaOracle`). Both are valid; this is Claude's Discretion per CONTEXT.md.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter`) via Gradle, with Scala 3 compiled consumer-proof sources (`ScalaCompile`) |
| Config file | No dedicated JUnit config file; wired via each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`) |
| Quick run command | `./gradlew :kettle-testkit:test --tests "*ConsumerJarOracle*"` (TESTINFRA-01) / `./gradlew :kettle-runtime:test --tests "*ArrayDeque*"` or equivalent new class name (STDLIB-01) |
| Full suite command | `./gradlew :kettle-testkit:test --rerun` and `./gradlew :kettle-runtime:test --rerun` (both modules touched) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|--------------|
| TESTINFRA-01 | `ConsumerJarOracle.kotlinStdlibJar` returns the real published stdlib jar by sha256 identity, measured from inside `kettle-testkit`'s own test JVM | unit/integration | `./gradlew :kettle-testkit:test --tests "*ConsumerJarOracleKotlinStdlibJarTest*"` | ❌ Wave 0 — new test file needed |
| STDLIB-01 | A real JVM call path constructs/mutates a derived `ArrayDeque` through its `AbstractMutableList` supertype with no `IncompatibleClassChangeError`, both Scala legs (both legs are 3.9.0 today — see `gradle.properties`, the second leg was retired project-wide 2026-10-02) | integration (real re-derivation + real JVM execution) | `./gradlew :kettle-runtime:test --tests "*ArrayDeque*"` (or the planner's chosen module/class name) | ❌ Wave 0 — new test file needed |
| TESTINFRA-01 (SC3) | `KoinCoreRealLibraryConsumerProofTest.kt`'s own local workaround (`runReal`'s real-stdlib-jar reordering) is removable with no regression | regression | `./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun` | ✅ exists today (currently workaround-dependent; must still pass once the workaround is deleted) |

### Sampling Rate
- **Per task commit:** the quick run command for whichever requirement that task's own commit touches
- **Per wave merge:** both full suite commands above, with `--rerun-tasks` on `:kettle-runtime:deriveStdlibJar`
  specifically (see Pitfall 3) to guarantee a fresh derived jar, and `~/.kettle/consumer-cache` cleared before
  the merge-gate run
- **Phase gate:** both full suites green before `/gsd:verify-work`, PLUS a fresh (`--rerun-tasks`) re-derivation
  of the whole stdlib jar with zero new `IncompatibleClassChangeError`-shaped entries in
  `kettle-runtime/build/kettle-derived/derivation-report.txt`

### Wave 0 Gaps
- [ ] A new regression test file asserting `ConsumerJarOracle.kotlinStdlibJar`'s returned path's sha256 matches
      the real Gradle-resolved `kotlin-stdlib` artifact's sha256, run from inside `kettle-testkit`'s own test
      JVM (satisfies ROADMAP SC1) — covers TESTINFRA-01
- [ ] A new regression test (location per planner's choice, see Open Question 2) deriving the real stdlib jar
      fresh and executing a real JVM call path through `ArrayDeque`'s `AbstractMutableList`-typed supertype
      (`size`, add/remove) on the single Scala leg (satisfies ROADMAP SC2) — covers STDLIB-01
- [ ] No new test framework/config needed — both modules already have working JUnit 5 + Gradle test wiring

*(No other gaps — existing test infrastructure (`ConsumerJarOracle`, `ScalaOracle`, `kettle-runtime`'s
`deriveStdlibJar`/system-property wiring) covers everything else this phase needs.)*

## Sources

### Primary (HIGH confidence — direct measurement against the real, unmodified tree)
- Live Gradle artifact-resolution dump of `:kettle-testkit:testRuntimeClasspath` (throwaway init script, this
  session) — confirmed both `kotlin-stdlib-derived.jar` (from `project(:kettle-runtime)`, classifier
  `derived-stdlib`) and the real `kotlin-stdlib-2.4.20.jar` present, in that order
- `javap -p`/`javap -c`/`javap -v` directly on `kettle-runtime/build/kettle-derived/kotlin-stdlib-derived.jar`
  and the real `kotlin-stdlib-2.4.20.jar` from the Gradle module cache — confirmed the exact bytecode shape
  described above (this session)
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` (full file read)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt` (full
  file read)
- `kettle-testkit/build.gradle.kts` (partial read, `testImplementation(project(":kettle-runtime"))` at line
  1036, `koinCoreProbe` configuration)
- `kettle-runtime/build.gradle.kts` (full file read)
- `kettle-coroutines-runtime/build.gradle.kts` (grep + targeted read of the stdlib-exclusion pattern)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt` (full
  file read)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (targeted reads,
  lines 670-840 and 1040-1190)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` (targeted read,
  lines 25-124)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` (targeted
  read, lines 236-380)
- `docs/FEATURE_PARITY.md` (full read) — the "Known gaps" section's exact measured exception text and
  cross-reference to the two independent v0.15 sweep-wave hits
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 94 section), `.planning/phases/94-.../94-CONTEXT.md`

### Secondary (MEDIUM confidence)
- `.planning/STATE.md` (grepped sections only, file too large to read whole) — confirms `ConsumerJarOracle.
  kotlinStdlibJar` was widened to `public` visibility in an earlier (2026-09-16) phase, and that the
  mis-resolution was independently found twice before (Phase 90, Phase 91) — corroborates
  `docs/FEATURE_PARITY.md`'s own "confirmed-recurring" framing

### Tertiary (LOW confidence)
- None — every load-bearing claim in this document was directly verified against the real tree this session.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — this phase has no library/stack choice; it is a bug-fix-in-place phase in an already
  fixed Gradle + Kotlin + Scala 3 toolchain
- Architecture (root cause mechanisms): HIGH — both reproduced directly (`javap`, live Gradle resolution
  dump), not inferred
- Pitfalls: HIGH — pitfall 1/2 are directly derived from the measured mechanism (a narrower fix leaves the
  general bug open); pitfall 3 is this project's own documented, previously-hit caching hazard
  (`kettle-test-authoring` skill)

**Research date:** 2026-10-20
**Valid until:** Until either `PlainAccessorRuntimeBacking.kt`, `ConsumerJarOracle.kt`, or
`kettle-runtime/build.gradle.kts`'s derived-stdlib publication mechanism changes — these are source-code
facts, not version-pinned ecosystem facts, so no calendar expiry is meaningful; re-verify with fresh `javap`
output if any of those three files changes before this phase's plans execute.
