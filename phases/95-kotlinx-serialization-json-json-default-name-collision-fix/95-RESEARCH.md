# Phase 95: kotlinx-serialization-json — Json.Default Name-Collision Fix - Research

**Researched:** 2026-10-21
**Domain:** Kettle's mapper (`kettle-mapper`, `$package` facade construction) and runtime backing
(`kettle-tasty-emitter`, `RuntimeBackingSpec` / `DefaultForwarderRuntimeBacking`), checked against Dotty 3.9.0's
package-member resolution
**Confidence:** HIGH for the root cause and the target Scala shape (both reproduced directly: the real jar derived
through the real `DerivedJarAssembler`, `javap` on the derived output, `scalac 3.9.0` against it, and a pure-Scala
separate-compilation reproduction plus a target-shape prototype run on a real JVM). MEDIUM for the in-Kettle fix
itself. The engine prototype was **not** applied in this session (production-source edits were out of bounds
for a research pass), so the end-to-end Kettle-emitted behaviour after the fix is still a prediction. Plan 1's
RED/GREEN run is the first measurement of it.

**Worktree note:** this research ran in an isolated worktree that was first fast-forwarded to `master@d8581779`,
so it sees the **post-Phase-94** `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`: `derive()` no longer
injects a stdlib jar (removed by `b18cb422`). The file was read only, not edited.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None stated as locked. The phase's own CONTEXT.md puts everything under Claude's Discretion (below).

### Claude's Discretion
This is a pure internal-engine bug-fix phase, not a user-facing design surface — there is no DSL, API shape, or
visual/interaction choice to discuss. ROADMAP.md's own 4 success criteria are already fully specific and
falsifiable (bare qualified reference, explicit import, zero regression to the builder function, real
value-asserted JVM execution on both Scala matrix legs). All implementation choices (exactly where the derived
package facade's name collision is introduced and how to disambiguate it) are at Claude's discretion, to be
determined by this phase's own research reading the real derived TASTY/class output for
`kotlinx-serialization-json-jvm`.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| SERFIX-01 | `kotlinx.serialization.json.Json.Default` is reachable from a real Scala 3 caller (a bare, qualified reference and an explicit `import`), resolving the derived-package name collision between class `Json` (companion `Default`) and the colliding top-level `Json(...)` builder function, without breaking the builder function's own existing default-argument forwarding. | Root cause measured: Kettle puts the Kotlin top-level `fun Json(...)` into the package-level `Json$package` facade, next to the companion object `Json`. Scala source forbids that pair (E161). Dotty unions the two term members (`SymDenotations.scala:2587-2611` @3.9.0), and selecting `.Default` on that union fails. Fix shape: move each same-named top-level function onto the companion as an `apply` overload. Shown in pure Scala to make all 5 consumer spellings compile and run. Both runtime-backing hooks it needs are located (see "Recommended Fix Shape"). |
</phase_requirements>

## Summary

The FEATURE_PARITY.md disclosure (`docs/FEATURE_PARITY.md:352-364`) reports the right symptom but the wrong
cause. It says this is "Scala 3's own dot-chain resolution ... picks the term overload set first". That is how
the failure shows up, not why it happens. The cause is a package shape that Kettle emits and that **Scala itself
forbids at source level**:

- Kettle maps the Kotlin top-level `fun Json(from: Json = Json.Default, builderAction: JsonBuilder.() -> Unit)`
  into the package object `kotlinx.serialization.json.Json$package` (from file `Json.kt`, **not**
  `JsonKt$package`).
- It maps class `Json` with its Kotlin companion `Default` into a Scala class `Json` plus a companion **object
  `Json`**.

Both are term members named `Json` in one package. Writing that pair in Scala source gives
`[E161] Json is already defined as object Json` (measured, scalac 3.9.0). When the two arrive pre-compiled from
TASTY, Dotty's `PackageClassDenotation.computeMembersNamed` unions the package-object member with the package's
own member. A term-position `Json.Default`, or `import ...Json.Default`, then resolves against that union and
fails:

- E134 "None of the overloaded alternatives of method Json ... match expected type ?{ Default: ? }" for the
  qualified reference.
- E051 "Ambiguous overload" for the import.

Both are reproduced exactly against the real derived jar. The default-argument forwarding is **incidental**.
With one overload the error just changes shape (measured: `value Zero is not a member of String => p.Foo`, or
`method Job ... must be called with () argument`). The arrow `flatMap` precedent in the
`kettle-toplevel-name-collisions` skill is a **different mechanism**: two `$package` facades declaring the same
top-level name, raising "Toplevel definition ... is defined in". It was disclosed, never fixed, so there is no
fix to copy. Its "don't silence a facade unless a real Scala call still executes" guard does still apply.

**Primary recommendation:** add a mapper post-pass in `KModule.mapModule()`. For every facade function with no
receiver whose name equals a same-package top-level class that **has a mapped companion objectDef**, and is
not an enum:

1. Remove the function from the `$package` facade.
2. Re-home it on that companion as `def apply(...)`, carrying `jvmMethodName = <original name>`,
   `jvmOwnerInternalName = <facade's JvmFacadeInternalName, e.g. kotlinx/serialization/json/JsonKt>` and
   `jvmOwnerIsStatic = true`.
3. Give `RuntimeBackingSpec.DefaultForwarder` a separate host-method name, because today it reuses `name` to
   build the `<name>$default` target.

The result is idiomatic Scala (companion `apply`). In the target shape, measured in pure Scala and run on a real
JVM, `Json.Default`, `import Json.Default`, `Json(b)`, `Json(from, b)` and wildcard-import `Json(...)` all work
(`type|type|kind|type|type/type`).

## Reproduction Evidence

All commands ran against throwaway files under the session scratchpad. Nothing in the repo was modified.

### 1. Real derivation of the real jar (`ConsumerMain`, i.e. the production `DerivedJarAssembler`)
`kotlinx-serialization-json-jvm-1.11.0.jar` was derived with classpath `kotlinx-serialization-core-jvm-1.11.0` and
`kotlin-stdlib-2.4.21`: `patched=23 created=0 backed=36 skipped=0`. Derived entries for the name:

```
kotlinx/serialization/json/Json.tasty           Json.class      Json$.class     Json$Default.class
kotlinx/serialization/json/Json$package.tasty   Json$package.class   Json$package$.class   JsonKt.class
```

`javap -p -c` on the derived output:

```
public final class kotlinx.serialization.json.Json$package$ {          // the package-level facade
  public kotlinx.serialization.json.Json Json(Json, Function1);       // INVOKESTATIC JsonKt.Json
  public kotlinx.serialization.json.Json Json(Function1);             // INVOKESTATIC JsonKt.Json$default (mask 1)
}
public final class kotlinx.serialization.json.Json$ {                 // the companion module
  public kotlinx.serialization.json.Json$Default Default();           // GETSTATIC Json.Default
}
```

The real, underived `JsonKt` has `static Json(Json, Function1)` and `static Json$default(Json, Function1, int, Object)`.
The real `Json` has `public static final Json$Default Default`.

### 2. `scalac 3.9.0 -Werror` against the derived jar (consumer probes)

| Probe | Result |
|-------|--------|
| `kotlinx.serialization.json.Json.Default.configuration.classDiscriminator` | **E134** `None of the overloaded alternatives of method Json in package kotlinx.serialization.json with types (builderAction: Function1[JsonBuilder, Unit]): Json / (from: Json, builderAction²: ...): Json match expected type ?{ Default: ? }` |
| `import kotlinx.serialization.json.Json.Default` | **E051** `Ambiguous overload. The overloaded alternatives of method Json in package kotlinx.serialization.json ... both match expected type a type that can be selected or applied` |
| `Json((jb: JsonBuilder) => kotlin.Unit.INSTANCE)` and `Json(j, (jb: JsonBuilder) => { jb.classDiscriminator = "kind"; ... })` | compiles and **runs**: `C=type\|kind` (the builder's default forwarding works today and must keep working) |

The fragment the existing tripwire test asserts (`"Ambiguous overload" || "match expected type"`) matches both.

### 3. Pure-Scala reproduction (no Kettle involved), scalac 3.9.0
- Same compile run, `package p; abstract class Json; object Json { val Default ... }` plus, in another file,
  `def Json(from: Json, b: Int)` and `def Json(b: Int)`, gives **E161 `Json is already defined as object Json`**.
  Scala source cannot express the shape Kettle emits.
- Separate compilation (the class first, then the defs against it on the classpath, which mirrors Kettle's
  pre-pickled TASTY) compiles. The consumer then reproduces **exactly** E134 for `p.Json.Default` and E051 for
  `import p.Json.Default`. `p.Json(3)` compiles.

### 4. Target-shape prototype (pure Scala, separate compilation, real JVM run)
The library has `object Json { val Default; def apply(from: Json, b: Function[JB, Unit]); def apply(b: Function[JB, Unit]) }`
and no package-level `Json`. Consumer under `-Werror`:
`p.Json.Default.disc | import p.Json.Default; Default.disc | p.Json(b).disc | p.Json(p.Json.Default, b).disc | { import p.*; Json(b).disc + "/" + Json.Default.disc }`
outputs **`type|type|kind|type|type/type`**. All five spellings work.

### 5. Constructor-proxy regression check (pure Scala)
Take `class Foo(val x: Int)` with a companion. **Today's shape** (a package-level `def Foo(s: String)`) already
breaks `p.Foo(3)`, because the universal-apply constructor proxy is shadowed (E007 `Found: (3 : Int) Required:
String`). It also breaks `p.Foo.Zero` (`value Zero is not a member of String => p.Foo`). **After relocation**
(`object Foo { def apply(s: String) }`), `p.Foo(3)` fails identically (standard Scala semantics), and
`p.Foo("abc")`, `new p.Foo(4)` and `p.Foo.Zero` all compile. So relocation is a strict improvement with no new
regression for constructor-proxy calls.

## Root Cause — exact mechanism, with file:line

1. **Facade construction**: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:172-207`
   (`KFileDecl.map()`). Every public `topLevelFunctions` entry is mapped (`:175-181`) into one synthetic
   `Scala3ObjectDef(simpleName = "<facadeBaseName>$package", isSynthetic = true, jvmFacadeInternalName = ...)`
   (`:189-198`). Nothing checks whether a same-package class owns a companion **term** of the same name.
2. **Companion construction**: `KotlinToScala3Mapper.kt:485-511` (inside `mapTopLevelClass`). A class with a Kotlin
   companion gets `mapObjectDef(pkg, simpleName, companion, ...)` (`:489`), renamed to the **owner's** simple name
   (see the KDoc at `:1133-1136`), plus `withCompanionHandle` (`:345-361`), which adds the `Default` handle val. Synthesized
   companions (data class `:487`, value class `:488`, a sealed class hosting nested children `:493-500`, enum
   `:597-622`) also produce a term named after the class.
3. **Module-level view exists but goes unused for this**: `KotlinToScala3Mapper.kt:144-149` (`mapModule`) already
   builds `topLevelDeclsByFullName` and flat-maps every file's units, so a post-pass with whole-module
   visibility fits exactly there.
4. **Why Dotty fails**: `scala/scala3@3.9.0 compiler/src/dotty/tools/dotc/core/SymDenotations.scala:2587-2611`.
   `PackageClassDenotation.computeMembersNamed` recurses over package objects, accumulates their members, then
   `acc.union(directMembers.filterWithPredicate(!_.symbol.isAbsent()))`. The package-object `Json` defs and the
   companion module `Json` end up in one denotation union. `dropStale` keeps it (all package-object alternatives
   come from one file). The Typer then sees an overloaded `Json` for a selection prototype and fails. This
   source citation is MEDIUM confidence for the exact Typer path. The end-to-end behaviour is measured (HIGH).
5. **Runtime backing is host-per-member already**: `RuntimeBackingSpec.kt:1286-1347` (`facadeForwarders` →
   `Forwarder(name = ..., hostInternalName = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName },
   hostIsStatic = def.jvmOwnerIsStatic, hostName = def.jvmMethodName ?: def.name)`), consumed per member by
   `ModuleFacadeRuntimeBacking.kt:562-727` (INVOKESTATIC on `hostInternalName.effectiveHostName` when
   `hostIsStatic`). A companion module (`companionFacadeSpec`, `RuntimeBackingSpec.kt:976-996`) can therefore
   already host a forwarder named `apply` that INVOKESTATICs `JsonKt.Json`. **No new emission code is needed for
   the full-arity overload.**
6. **The one real backing gap**: `RuntimeBackingSpec.DefaultForwarder` (`RuntimeBackingSpec.kt:323-345`) has a
   single `name`. Its KDoc (`:324`) states the new method and the real function "always match". That `name` is
   used for **both** the emitted method name (`DefaultForwarderRuntimeBacking.kt:249`, `ModuleFacadeRuntimeBacking.kt:815`)
   **and** the `$default` target (`DefaultForwarderRuntimeBacking.kt:72` verify key, `:193` INVOKESTATIC name).
   `buildDefaultForwarder` (`RuntimeBackingSpec.kt:1590-1649`) sets `name = def.name` and ignores
   `def.jvmMethodName`. A relocated `apply(builderAction)` overload would therefore target `JsonKt.apply$default`,
   which does not exist. Verify would skip it with a located reason, and the Scala call would then fail with
   `NoSuchMethodError` / `AbstractMethodError` at runtime, because TASTY still declares `apply`.
   The same field also persists through the sidecar text format: `render` at `RuntimeBackingSpec.kt:1962-1978`
   (`defaultforward <name> ...`) and `parse` at `:2155-2195` (7- or 10-part lines). Scala3TastyEmitter writes
   that sidecar (`Scala3TastyEmitter.kt:111-117`), and the backing pass reads it back.

## Recommended Fix Shape

**Mechanism: relocate a same-named top-level function into its class's companion as `apply`.** This is Scala's own
idiom for "a factory named like the type". It is the only shape Scala source can express (E161 forbids the
current one), and it was measured to make every SC1-SC3 spelling compile and run (Evidence §4).

### Mapper (`kettle-mapper`, `KotlinToScala3Mapper.mapModule`)
Add a post-pass over `files.flatMap { it.map() }`:
1. Index the mapped units that have **both** `classDef` and `objectDef` by `(packageName, rootName)`.
   **Exclude enum roots** (`classDef.isEnum`). The ENUM backing spec (`RuntimeBackingSpec.kt:670-682`) builds
   no forwarders, so an `apply` relocated there would be unbacked at runtime.
2. For each synthetic facade unit (`objectDef.isSynthetic && classDef == null`), split its `methods` into the
   ones whose `name` matches an indexed companion in the same package and whose `receiverParam == null`.
   Move each of those with `copy(name = "apply", jvmMethodName = jvmMethodName ?: name,
   jvmOwnerInternalName = jvmOwnerInternalName.ifEmpty { facade.jvmFacadeInternalName }, jvmOwnerIsStatic = true)`.
   Move the default-forward siblings (`defaultForward != null`) **together** with their full-arity def.
3. Before appending to the companion's `methods`, run an **erasure-collision guard**: `JvmErasure.overloadKey`,
   the same key `resolveDefaultOverloadCollisions` uses (`KotlinToScala3Mapper.kt:1252-1281`). Check it against
   the companion's existing `apply`s. Those can come from a Kotlin `operator fun invoke` alias, a data class's
   synthesized `apply`, or a value class's `apply`. They can also come from another relocated facade, as with
   kotlinx-datetime `UtcOffset`, where `UtcOffset()` exists in two facades. On collision, keep the existing
   member and `refuse(...)` the relocated one with a located diagnostic. Never emit two identically-erased
   `apply`s.
4. If a facade becomes empty (no methods, values or type aliases), drop that `MappedUnit`. For `Json.kt`, the two
   `Json` defs are the facade's only members.
5. A colliding facade **extension** function (`receiverParam != null`) or `val` would still shadow the companion.
   It must be either kept as-is (and disclosed) or refused. See Open Question 2. None exists in this jar.

### Runtime backing (`kettle-tasty-emitter`)
1. Add a host-method-name field to `RuntimeBackingSpec.DefaultForwarder`, for example
   `val hostName: String = name`, appended **last** so the existing 9-component destructurings at `:1962` and
   elsewhere keep compiling. Set it in `buildDefaultForwarder` as `def.jvmMethodName ?: def.name`.
2. Use `hostName` (not `name`) for the `$default` target in `DefaultForwarderRuntimeBacking.verify` (`:72`) and
   `emitBody` (`:193`). Keep `name` for the emitted method (`:249`, `ModuleFacadeRuntimeBacking.kt:815`).
3. Extend the sidecar `render`/`parse` (`RuntimeBackingSpec.kt:1962-1978`, `:2155-2195`) so `hostName` survives
   the round trip. Pin it with a parse(render(x)) unit test **and** a fixture-driven end-to-end test, per the
   test-authoring rule that an in-memory fix can still be dropped at the persisted round trip.
4. Side benefit, unmeasured: an `@JvmName`-renamed function with defaults has the same latent `<kotlinName>$default`
   mistargeting today. Fix 1-2 corrects that too. Do not claim it without a test.

### What stays untouched
- The full-arity `apply` forwarder needs no backing change. `Forwarder.hostName = def.jvmMethodName ?: def.name`
  already exists (`RuntimeBackingSpec.kt:1342`).
- A class with **no** Scala companion term needs nothing. Negative control, measured: `kotlinx.coroutines.CoroutineScope(EmptyCoroutineContext)`
  compiles against today's derived coroutines jar, so the facade def stays where it is.

## Generality Check (for the planner's awareness — fixing beyond kotlinx-serialization-json is out of scope)

The same scan (a `$package$` method name equal to a same-package class that has a `<Name>$.class` module in the
derived jar) was run over five libraries derived in this session:

| Library | Colliding pairs (facade fn ↔ companion term) | Measured consumer symptom |
|---------|---------------------------------------------|---------------------------|
| kotlinx-serialization-json 1.11.0 | `Json` (Json.kt); **`JsonPrimitive`** (JsonElement.kt, 8 factory overloads vs companion `serializer()`/`Companion`) | `Json.Default`: E134/E051 (above); `JsonPrimitive.serializer()`: **E134** (measured) |
| kotlin-stdlib 2.4.21 (derived) | **`kotlin.random.Random`** (`fun Random(seed: Int/Long)` vs `companion object Default`). It is the exact twin of `Json.Default` | `kotlin.random.Random.Default.nextInt(1, 2)`: **E134** (measured) |
| kotlinx-coroutines-core 1.11.0 | `Job` (`Job.Key`), `Channel`, `CoroutineExceptionHandler` | `kotlinx.coroutines.Job.Key`: **E100** `method Job ... must be called with () argument` (measured) |
| kotlinx-datetime 0.8.0 | `DateTimePeriod`, `LocalDate`, `LocalDateTime`, `UtcOffset` (also the cross-facade "Toplevel definition" case), plus **enums** `DayOfWeek`, `Month` | not measured individually |
| kotlinx-serialization-core 1.11.0, arrow-core 2.2.3 | none (`SerialDescriptor`/`SerializersModule` factories have no companion term, so there is no collision) | — |

Implications for the planner:
- The general mapper post-pass also changes kotlinx-datetime's `LocalDate(...)`/`LocalDateTime(...)` from
  package-level calls into companion `apply` calls. Several kotlinx-datetime tests in `kettle-testkit` call these
  factories: `KotlinxDatetimeConsumerProofTest.kt:395-396, 568-569, 667, 760, 765`,
  `CoroutinesDatetimeCollisionTest.kt:167-168` and `AllLibrariesCollisionTest.kt:328-329`. The same applies to
  `examples/consumer-showcase/src/main/scala/Main.scala:140`. Evidence §5 says these spellings still compile.
  But `UtcOffset`'s cross-facade duplicates and the enum `Month`/`DayOfWeek` factories (excluded by design) need
  those tests re-run. The cross-facade "Toplevel definition LocalDateTime/UtcOffset" pins in
  `KotlinxDatetimeConsumerProofTest` might **flip**, because both facades' defs would land in one companion.
  That is unmeasured. Treat a flip as a measured deviation, not a regression.
- `examples/coroutines-showcase/src/main/scala/Main.scala:25` calls `JobKt.Job(null)`, the real static class.
  That is unaffected.
- Recommended scope: implement the post-pass **generally** (it is the shared resolution path; see the
  measurement-first skill's generality-probe rule) but gate SERFIX-01 only on `Json`. Add `JsonPrimitive` as the
  same-library generality probe. Add `Random.Default` as an optional stdlib generality probe, but only if the
  phase wants to touch `kettle-runtime`'s derived stdlib (Open Question 3). Re-run the kotlinx-datetime and
  coroutines suites as the regression set.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Forwarding a relocated `apply` to `JsonKt.Json` | a new backing kind or bytecode emitter | existing `Forwarder` with `hostName = def.jvmMethodName` (`RuntimeBackingSpec.kt:1342`) and `ModuleFacadeRuntimeBacking`'s static branch | already verifies against the real host bytes and INVOKESTATICs a different-name host |
| Reduced-arity `apply(builderAction)` | a bespoke `$default` caller | `DefaultForwarderRuntimeBacking` with a new `hostName` field | mask/dummy interleaving is already correct and pinned by `DefaultForwarderRuntimeBackingTest` |
| Overload-erasure collision detection | structural `Scala3TypeRef` equality | `JvmErasure.overloadKey` | erasure, not structure, decides JVM legality (see the `resolveDefaultOverloadCollisions` KDoc) |
| Renaming the Kotlin function to dodge the clash (`Json_`, `JsonFactory`) | invented names | companion `apply` | invented names are undiscoverable and break `Json(builder)`, which SC3 forbids |
| Dropping the facade def and telling users to call `JsonKt.Json` | — | — | regresses SC3 (`Json(builderAction)` must keep working) and goes through the derived-facade-shadowing path the measurement-first skill warns about |

## Common Pitfalls

### Pitfall 1: Moving only the full-arity def, not its default-forward siblings
**What goes wrong:** `Json(builderAction)` (the `defaultForward` sibling) stays in the facade, so a package-level
`Json` still exists and the collision stays. Or it moves without the `hostName` fix and targets `apply$default`.
**How to avoid:** relocate by Kotlin source name, all overloads together, and land the `DefaultForwarder.hostName`
change in the same plan. Assert that the real derived `Json$.class` declares both `apply` descriptors with
bodies that call `JsonKt.Json` / `JsonKt.Json$default` (`javap -c`).
**Warning signs:** a runtime-backing skip such as `kettle: expected kotlinx/serialization/json/JsonKt.apply$default...`
in `d.skipped`. Or the compile succeeds and the JVM run throws `AbstractMethodError`/`NoSuchMethodError`.

### Pitfall 2: Relocating into an enum companion
**What goes wrong:** the ENUM spec (`RuntimeBackingSpec.kt:670-682`) has no forwarders, so a relocated `Month(int)`
compiles and then fails at runtime. kotlinx-datetime's `Month`/`DayOfWeek` are real enum hits.
**How to avoid:** exclude `classDef.isEnum` in the post-pass, and keep a unit test pinning that exclusion.

### Pitfall 3: Duplicate `apply` erasures
**What goes wrong:** the companion already has `apply` (a data class's synthesized one, a value class's, a Kotlin
`operator fun invoke` alias), or two facades contribute the same erasure (`UtcOffset()` in both `UtcOffset$package$`
and `UtcOffsetJvm$package$`, measured). The result is an invalid class (duplicate method) or a dotc double-def.
**How to avoid:** use the `JvmErasure.overloadKey` guard with a located `refuse`. Keep the first, refuse the
rest, and never abort the module.

### Pitfall 4: Trusting the old tripwire's fragment after the flip
The current tripwire (`KotlinxSerializationJsonRealLibraryConsumerProofTest.kt:168-216`) asserts `!result.success`.
Per the test-authoring rule, it must become a **positive value assertion** when the gap closes, not be kept
as a guard. Its sibling comments in `SERIALIZERS_SCALA` (`:388-392`, `:402-404`) describe `Json(no-op)` as
a stand-in for `Json.Default`. Those need rewording, and the comments must carry no phase/requirement IDs.

### Pitfall 5: A dead forbidden-declaration entry
`KotlinxSerializationJsonRealLibraryConsumerProofTest.kt:108` lists `kotlinx/serialization/json/JsonKt$package$.Json`.
The real facade is `Json$package$` (from `Json.kt`, measured), so that entry can never match anything. After the
fix, the builder's skip/unsupported declaration would read `kotlinx/serialization/json/Json$.apply` (the
`spec.moduleInternalName.name` format, `ModuleFacadeRuntimeBacking.kt:565-591`). Replace the dead entry with the
real post-fix declaration name, and verify it against a printed `d.skipped` line, not this prediction.

### Pitfall 6: Cached derived jars
The proof test calls `DerivedJarAssembler.assemble` directly into `@TempDir`, so it is not cached. The gradle-plugin,
sbt and Mill paths, and any test going through `~/.kettle/consumer-cache`, can replay a pre-fix jar (the key
includes `kettleVersion=0.1.0-SNAPSHOT`). Clear the cache before any run that decides a RED→GREEN flip.

### Pitfall 7: Proving RED for the right reason
The RED run must show the **E134/E051** fragment, not some unrelated compile error. A probe written as
`getConfiguration.getClassDiscriminator` fails with E008, because derived TASTY exposes Kotlin properties as
`configuration`/`classDiscriminator` (measured in this session). Use property syntax.

## Code Examples

### Consumer probe shapes (measured to compile under -Werror once the shape is right; measured RED today)
```scala
// SC1 — bare qualified reference (RED today: E134)
package kettle.consumer.serializationjson
object JsonDefaultQualifiedProbe:
  def run: String = kotlinx.serialization.json.Json.Default.configuration.classDiscriminator   // expect "type"

// SC2 — explicit import (RED today: E051 Ambiguous overload)
package kettle.consumer.serializationjson
import kotlinx.serialization.json.Json.Default
object JsonDefaultImportProbe:
  def run: String = Default.configuration.classDiscriminator                                   // expect "type"

// SC3 — builder forwarding, both arities (GREEN today, must stay GREEN; measured "type|kind")
import kotlinx.serialization.json.*
val j: Json  = Json((jb: JsonBuilder) => kotlin.Unit.INSTANCE)
val j2: Json = Json(j, (jb: JsonBuilder) => { jb.classDiscriminator = "kind"; kotlin.Unit.INSTANCE })
// optional, stronger: Json(Json.Default, ...) — the full-arity overload fed with Default itself
```
A useful value assertion for SC1/SC2 beyond the discriminator: `Json.Default eq <the real Json.Default>`. For
example, compare `Default.getClass.getName == "kotlinx.serialization.json.Json$Default"` to prove that the real
singleton (`GETSTATIC Json.Default`) was returned and not a copy.

### Synthetic regression fixture (compiler-plugin acceptance; mixed JVM types per the test-authoring rule)
```kotlin
package kettle.sample
abstract class Cfg(val tag: String, val width: Int) { companion object Default : Cfg("type", 0) }
fun Cfg(from: Cfg = Cfg.Default, width: Int, build: (StringBuilder) -> Unit = {}): Cfg = /* ... */
```
Scala consumer: `Cfg.Default.tag`, `import kettle.sample.Cfg.Default`, `Cfg(width = 3)` (drops `from` and
`build`, so non-trailing plus trailing), and `Cfg(Cfg.Default, 3, sb => ())`. Model it on
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryAcceptanceTest.kt` (it already proves a
companion `apply` executes via `KettleEmittedClasspath`). Add negative controls: an enum with a same-named factory
stays a facade def, and a class without a companion plus a same-named factory stays a facade def.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Scala 2 package objects (`package object p { def Json(...) }`) silently co-existed with `object Json` in some cases | Scala 3 rejects the pair at source (E161) and unions it from TASTY (`SymDenotations.scala:2587-2611`) | Scala 3 | Kettle must never emit a top-level term that shares a name with a companion term |
| — | Scala 3 creator applications: `C(args)` → `C.apply(args)` if the companion has `apply`; otherwise a constructor proxy | Scala 3.0 | Relocated `apply` shadows constructor proxies exactly like today's facade def does (Evidence §5) |

## Open Questions

1. **Should the post-pass apply generally, or only to `kotlinx.serialization.json.Json`?**
   - What we know: the mechanism is general (5 libraries, 13 pairs). A name-specific special case would violate the
     "fix belongs in the shared resolution path" rule.
   - What's unclear: whether the general change flips the existing kotlinx-datetime cross-facade pins (Toplevel
     definition `LocalDateTime`/`UtcOffset`), because both facades' defs would then land in one companion.
   - Recommendation: implement it generally. Gate SERFIX-01 on `Json` alone. Run the kotlinx-datetime,
     kotlinx-coroutines and `AllLibrariesCollisionTest` suites as the regression set. Report any pin flip as a
     measured deviation and update FEATURE_PARITY accordingly, instead of silently re-pinning.
2. **Colliding extension functions or top-level `val`s**: if a same-named facade member has a receiver (or is a
   property), relocation as `apply` would change its meaning.
   - Recommendation: leave it in place and record it with an `UnsupportedFeature` diagnostic (the collision
     remains for that rare shape). None exists in kotlinx-serialization-json, so this is not on SERFIX-01's path.
3. **`kotlin.random.Random.Default` (the stdlib twin)**: the post-pass would change `kettle-runtime`'s derived
   stdlib on its next re-derivation.
   - Recommendation: note it in the phase's gate evidence. Re-run `DerivedStdlibSelfConsistencyTest`, which
     Phase 94 added and which loads every derived stdlib class, and require it to stay green. Add a
     `Random.Default` value probe only if cheap.
4. **Scala matrix "both legs"**: `gradle.properties:19-20` has `kettleScalaLtsVersion=3.9.0` and
   `kettleScalaLatestVersion=3.9.0`, and the second leg was retired project-wide on 2026-10-02 (`8c34f2c8`). SC4's
   "both Scala 3 matrix legs" is one run on 3.9.0. Do not add `-PscalaTestVersion=3.3.8`.
5. **FEATURE_PARITY wording**: the disclosure at `docs/FEATURE_PARITY.md:352-364` should be replaced with the
   measured cause (companion-term vs package-level-def collision, a shape Scala forbids) and the fix. The
   still-open sibling instances that the fix does not reach (enum factories, extension-shaped collisions) stay as
   named Known gaps.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 via Gradle. Scala consumers compiled by `ScalaOracle` / `ConsumerJarOracle.compileAgainst` (scalac 3.9.0, `-Werror` default, `ConsumerJarOracle.kt:46-54`) and run with `ConsumerJarOracle.run` |
| Config file | none dedicated. Each module's `build.gradle.kts` wires `useJUnitPlatform()`, and `kettle-testkit/build.gradle.kts:954-1098,1320` wires `kotlinxSerializationJsonProbe` → `-Dkettle.kotlinxSerializationJsonJvm.files` |
| Quick run command | `./gradlew :kettle-mapper:test --tests "*CompanionFactoryRelocation*"` (new) / `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --tests "*DefaultForwarderRuntimeBackingTest*"` |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun --continue` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| SERFIX-01 (SC1) | `kotlinx.serialization.json.Json.Default` qualified reference compiles under `-Werror` and runs, returning the real `Json$Default` singleton / `"type"` discriminator | real-library integration | `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` | ✅ file exists; the tripwire at `:168-216` flips to a value assertion |
| SERFIX-01 (SC2) | `import kotlinx.serialization.json.Json.Default` compiles and runs | real-library integration | same | ❌ new probe in the same file |
| SERFIX-01 (SC3) | `Json(builderAction)` and `Json(from, builderAction)` still compile and run (`DefaultProbe`/`PolymorphicProbe` stay green, plus the explicit both-arity probe) | real-library regression | same | ✅ (`:139-166`, `:267-300`) |
| SERFIX-01 (SC4) | value-asserted JVM run on the single 3.9.0 leg | real-library integration | same | ✅ |
| SERFIX-01 (mapper) | the post-pass moves same-named non-extension facade fns into a non-enum companion as `apply` with `jvmMethodName`/static owner; leaves enum / no-companion / extension cases alone; refuses erasure collisions; drops empty facades | unit | `./gradlew :kettle-mapper:test --tests "*CompanionFactoryRelocation*"` | ❌ Wave 0 |
| SERFIX-01 (backing) | `DefaultForwarder.hostName` drives the `$default` target; sidecar `render`→`parse` round-trips it | unit | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --tests "*DefaultForwarderRuntimeBackingTest*"` | ✅ files exist; new cases needed |
| SERFIX-01 (fixture) | a synthetic Kotlin class with a named companion plus a same-named defaulted factory: `Cfg.Default`, an import, reduced-arity and full-arity factory calls execute; enum and no-companion controls are unchanged | compiler-plugin acceptance (real kotlinc + scalac + JVM) | `./gradlew :kettle-compiler-plugin:test --tests "*CompanionFactoryRelocationAcceptanceTest*"` | ❌ Wave 0 |
| generality | `JsonPrimitive.serializer()` is reachable and `JsonPrimitive(3)` still works (same jar) | real-library integration | proof-test command above | ❌ new probe |
| regression | kotlinx-datetime, coroutines and all-libraries collision suites | real-library regression | `./gradlew :kettle-testkit:test --tests "*KotlinxDatetime*" --tests "*Coroutines*" --tests "*AllLibrariesCollision*" --tests "*DerivedStdlibSelfConsistency*" --rerun` | ✅ |

### Sampling Rate
- **Per task commit:** the module's quick command (mapper or emitter unit tests). For the real-library proof, the
  single test class with `--rerun`.
- **Per wave merge:** the full suite command above with `--continue` (a gate without it stops at the first
  pre-existing failure; see the test-authoring skill), and `~/.kettle/consumer-cache` cleared.
- **Phase gate:** the full suite green (or pre-existing failures attributed to base), a cache-cleared fresh
  derivation of `kotlinx-serialization-json-jvm-1.11.0`, `javap -c` showing `Json$.apply` bodies that INVOKESTATIC
  `JsonKt.Json` and `JsonKt.Json$default`, and an end-to-end RED proof by checking out the fix files at
  `FIX_SHA~1` (test-authoring skill), before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CompanionFactoryRelocationTest.kt` (name at the planner's
      choice). Covers the post-pass contract, including the enum / no-companion / extension / erasure-collision /
      empty-facade cases, following `CompanionHandleMappingTest.kt`'s `KModule`-literal style.
- [ ] New `DefaultForwarder.hostName` cases in `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt`
      (render→parse round trip) and `DefaultForwarderRuntimeBackingTest.kt` (the `$default` INVOKESTATIC uses
      `hostName`).
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryRelocationAcceptanceTest.kt`:
      the synthetic fixture plus the enum and no-companion negative controls.
- [ ] New SC2, SC3-explicit and `JsonPrimitive` probes in `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`,
      the tripwire flip, and the dead `JsonKt$package$.Json` forbidden entry replaced.
- No framework install is needed.

## Sources

### Primary (HIGH confidence — direct measurement this session)
- Real derivation of `kotlinx-serialization-json-jvm-1.11.0.jar` via `dev.kettle.consumer.ConsumerMain`
  (production `DerivedJarAssembler`, built from `master@d8581779`), plus `javap -p -c` on `Json$package$`, `Json$`,
  `JsonPrimitive$` and `JsonElement$package$`
- `scalac 3.9.0 -Werror` consumer probes against the derived jar (E134 / E051 / builder GREEN plus a JVM run)
- Pure-Scala separate-compilation reproduction (E161 / E134 / E051) and the target-shape prototype run on a JVM
  (`type|type|kind|type|type/type`), plus the constructor-proxy before/after check
- Real derivations of kotlin-stdlib 2.4.21, kotlinx-coroutines-core 1.11.0, kotlinx-datetime 0.8.0,
  kotlinx-serialization-core 1.11.0 and arrow-core 2.2.3, with the facade-vs-companion scan, the
  `Random.Default` (E134) and `Job.Key` (E100) probes, and the `CoroutineScope(...)` negative control (GREEN)
- Source reads: `KotlinToScala3Mapper.kt` (`:144-214`, `:343-361`, `:485-511`, `:1133-1137`, `:1252-1281`),
  `RuntimeBackingSpec.kt` (`:323-345`, `:600-700`, `:960-996`, `:1242-1649`, `:1955-1990`, `:2150-2195`),
  `ModuleFacadeRuntimeBacking.kt` (`:1-45`, `:538-929`), `DefaultForwarderRuntimeBacking.kt` (`:60-219`),
  `Scala3Tree.kt` (`Scala3DefDef`, `Scala3ObjectDef`, `Scala3SourceUnit`), `Scala3TastyEmitter.kt:105-117`
- `scala/scala3` tag `3.9.0`, `compiler/src/dotty/tools/dotc/core/SymDenotations.scala:2587-2663`
  (`PackageClassDenotation.computeMembersNamed` / `dropStale`)
- `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` (full read, post-Phase-94 version), `docs/FEATURE_PARITY.md`
  (`:168-185`, `:340-370`, `:430-445`, `:500-512`), `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 95),
  `95-CONTEXT.md`, `gradle.properties`
- Skills: `kettle-toplevel-name-collisions` (plus `references/evidence-a03009c6.md`), `kettle-measurement-first-planning`,
  `kettle-test-authoring`

### Secondary (MEDIUM confidence)
- The exact Typer path from the denotation union to E134/E051 is inferred from `SymDenotations.scala`. The
  error behaviour itself is measured.

### Tertiary (LOW confidence — predictions, not measured)
- That the Kettle-emitted relocated `apply` (TASTY plus `Json$` backing) behaves exactly like the pure-Scala
  prototype. The production-source prototype was not applied in this session.
- Whether the general post-pass flips kotlinx-datetime's cross-facade "Toplevel definition" pins.

## Metadata

**Confidence breakdown:**
- Root cause: HIGH. Reproduced against the real derived jar and in pure Scala, with the Dotty source cited
- Fix shape (Scala side): HIGH. Target shape compiled and run on a JVM for all SC1-SC3 spellings
- Fix shape (Kettle side): MEDIUM. Every hook is located at file:line and the only backing gap (`DefaultForwarder`
  name reuse) is identified, but it was not prototyped end to end
- Generality / regression surface: HIGH for the scan and the three probes. LOW for the predicted datetime pin
  behaviour

**Research date:** 2026-10-21
**Valid until:** until `KotlinToScala3Mapper`'s facade/companion construction, `RuntimeBackingSpec.DefaultForwarder`,
or the pinned Scala version (3.9.0) changes. These are source facts, not calendar facts.
