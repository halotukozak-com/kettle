# Phase 90: Sweep Wave 1 — JSON & Reflective-Construction Diversity - Research

> **Superseded by measurement (2026-10-19, planning-time `unzip -l`/`javap` on the cached jars; the plans,
> not this file, are what executors follow):** (1) moshi-kotlin's factory is
> `com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory`, not `com.squareup.moshi.kotlin.KotlinJsonAdapterFactory`
> (a legacy `com.squareup.moshi.KotlinJsonAdapterFactory` also exists). (2) exposed-core 1.6.0's only public
> `getValue/setValue(Object, KProperty)` pair is on `transactions.TransactionStore` (transaction-scoped), so the
> delegated-property DSL is a scope note under the locked no-transaction decision; `Column<T>.check`/`Table.check`
> take plain lambdas, and `QueryBuilder.invoke(QueryBuilder.() -> Unit)` is the receiver-lambda surface.
> (3) The research's three-library fixture is planned as one shared `reflectiveTargetFixture` source set, a
> recorded departure from 89-ACCEPTANCE-TEMPLATE.md §8's "a wave edits no build.gradle.kts" line.

**Researched:** 2026-10-18
**Domain:** Real-library Kotlin/JVM consumer-proof sweep (kotlinx-serialization-json, jackson-module-kotlin, moshi-kotlin, exposed-core) through Kettle's existing `DerivedJarAssembler` + `kettle-testkit` harness
**Confidence:** MEDIUM-HIGH (coordinates/classpath/package-rename facts are HIGH, measured directly; the four per-library smoke-test *shapes* are MEDIUM — derived from official docs/source, not yet run through a real `scalac`/JVM round-trip)

No `CONTEXT.md` exists for this phase (standalone sweep wave, no `/gsd:discuss-phase` run) — there is no `## User Constraints` section to carry forward. The binding constraints instead come from `89-ACCEPTANCE-TEMPLATE.md` (cited throughout below) and the milestone-level Scope Override quoted verbatim in the next section.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COMMUNITY-03 | `kotlinx-serialization-json` (sealed-class polymorphic JSON serialization) derives through the real production pipeline and a real, value-asserted JVM smoke test passes on both Scala 3 matrix legs, or is honestly disclosed Partial/Blocked | §"kotlinx-serialization-json" below: confirmed `PolymorphicSerializer`/`SerializersModule.polymorphic`/`subclass(KClass, KSerializer)` are PUBLIC, non-internal, non-reified kotlinx-serialization-**core** API (classpath-only sibling, already resolved); a new plain-kotlinc fixture source set supplies the real Kotlin `sealed class` target; the compiler-plugin-generated-serializer path is explicitly NOT required and NOT recommended (see Architecture Decision 1) |
| COMMUNITY-04 | `jackson-module-kotlin` (reflection-driven, default-argument-aware data class construction) derives and passes the same bar, or is honestly disclosed | §"jackson-module-kotlin" below: confirmed real 2.22.4 source — `jacksonObjectMapper()`/`kotlinModule()`/`registerKotlinModule()` are plain (non-reified) top-level/extension functions (the module-facade entry point); every `readValue<T>` extension is `inline fun <reified T>` and is the PREDICTED `REIFIED_TYPE_PARAMETER` refusal to disclose; the plain Java `ObjectMapper.readValue(String, Class<T>)` inherited from `jackson-databind` is the non-reified call path that actually exercises the default-argument-aware construction |
| COMMUNITY-05 | `moshi-kotlin` (a second, independent reflective JSON construction strategy) derives and passes the same bar, or is honestly disclosed | §"moshi-kotlin" below: `KotlinJsonAdapterFactory` is a plain, non-generic, zero-arg-constructible class (real `@Metadata`, confirmed by 89-RESOLUTION-EVIDENCE.md); `Moshi.Builder`/`Moshi.adapter(Class)` live in the plain-Java, classpath-only `moshi-1.15.2.jar` sibling; needs the same new plain-kotlinc target-fixture pattern as jackson, with its own default-valued property |
| COMMUNITY-06 | `exposed-core` (delegated-property DSL, receiver-lambda DSL, operator overloading, no live-database dependency needed) derives and passes the same bar, or is honestly disclosed | §"exposed-core" below: confirmed real 1.6.0 source — **the entire public DSL package was renamed from the legacy `org.jetbrains.exposed.sql` to `org.jetbrains.exposed.v1.core`** (a real, previously-unflagged finding); `Table`/`Column`/`varchar`/`integer` confirmed member functions of `Table`; the real `eq` operator is a top-level, non-deprecated `infix fun <T> ExpressionWithColumnType<T>.eq(t: T): Op<Boolean>` in `OpBuilder.kt`, matching the locked design decision's DSL-construction-only, no-`Database.connect`/`transaction` scope exactly |
</phase_requirements>

## Summary

This wave sweeps the real, unmodified JARs of `kotlinx-serialization-json-jvm:1.11.0`, `jackson-module-kotlin:2.22.4`, `moshi-kotlin:1.15.2`, and `exposed-core:1.6.0` through the real production `DerivedJarAssembler`, following the harness pattern `AtomicfuRealLibraryConsumerProofTest.kt`/`SerializationCoreRealLibraryConsumerProofTest.kt` already establish (flat consumer-proof class, read the pinned system property, pick the headline jar by exact filename, `derive()` helper that prints the report before any assertion, then `-Werror` `scalac` compile + real JVM execution). All four candidates' Gradle probes, coordinates, and resolved sibling classpaths are **already locked and wired** by Phase 89 (`89-ACCEPTANCE-TEMPLATE.md` §1, `kettle-testkit/build.gradle.kts` lines 913-957/1055-1062/1126-1129/1268-1271) — this phase's plan touches zero Gradle probe wiring for the libraries themselves.

The one genuinely new infrastructure need this wave introduces, beyond what Phase 89 built: **three of the four libraries (kotlinx-serialization-json, jackson-module-kotlin, moshi-kotlin) need a real, plain-`kotlinc`-compiled "target" Kotlin class on the classpath** — a sealed hierarchy for serialization's polymorphism, and a data class with a default-valued constructor parameter for Jackson's and Moshi's reflective construction. These target classes are themselves **never derived or smoke-tested**; they exist only so the real library jar under test has something genuinely Kotlin-metadata-bearing to introspect/construct reflectively. This is exactly the same Gradle pattern this project already uses for `companionFixture`/`defaultBridgeFixture`/`varargFixture` (a new `sourceSets.create(...)`, a `Jar` task, a `*Elements` configuration, and the 3-spot `tasks.test` wiring) — not a new mechanism, but new to this wave's own plan. `exposed-core` needs no such target fixture: its own `object X : Table("...")` construction is self-contained.

The second major finding is a real, previously-unflagged API-drift risk: **Exposed 1.6.0 renamed its entire core DSL package from the legacy `org.jetbrains.exposed.sql` to `org.jetbrains.exposed.v1.core`.** Any plan or fixture written from training-data memory of "classic" Exposed will use the wrong package and fail to compile. This is now confirmed directly against the real 1.6.0 GitHub source, not inferred.

The third finding is the predicted, expected Partial path for `jackson-module-kotlin`: every one of its idiomatic `readValue<T>`/`convertValue<T>`/`addMixIn<T,U>` extension functions is `inline fun <reified ...>`, so they hit Kettle's permanent `REIFIED_TYPE_PARAMETER` boundary exactly like `koin-core`'s reified entry points (Phase 91) — this is a legitimate, disclosable Known gap per the milestone's Scope Override, not a blocker, because the plain Java `ObjectMapper.readValue(String, Class<T>)` (inherited unmodified from `jackson-databind`, not a Kotlin extension at all) is the real, non-reified path that still exercises the headline "default-argument-aware construction" mechanism end to end.

**Primary recommendation:** For each library, derive only the locked headline jar (already resolved by Phase 89), write one flat `<Lib>RealLibraryConsumerProofTest.kt` per the established pattern, and — for the three libraries needing a Kotlin-metadata-bearing target type (serialization/jackson/moshi) — add one new, minimal plain-`kotlinc` fixture source set (one shared one is fine; these are three tiny, unrelated classes) following the `defaultBridgeFixture` Gradle pattern exactly. Call every library's real, non-reified, non-internal entry points; disclose the reified-generics misses (`jackson-module-kotlin`'s `readValue<T>` family) as a Known gap per the Scope Override, not a blocker.

## Scope Override (binding — quote verbatim in every plan/checker/executor prompt)

From `ROADMAP.md`'s v0.15 milestone overview (confirmed present at HEAD, also restated at the Phase 90 ROADMAP section and cited in `89-ACCEPTANCE-TEMPLATE.md` §9):

> "...this project's standing executor conventions (Rule 1, "a bug found mid-plan is in scope, fix it"; Rule 3, "a blocking issue gets an auto-fix") are explicitly OVERRIDDEN for this milestone. Any real Kettle engine gap found while deriving, compiling, or smoke-testing a swept library in Phases 90, 91, or 92 is NOT in scope to fix under Rule 1 or Rule 3 — it gets disclosed as a Known gap in `docs/FEATURE_PARITY.md` and recorded in the owning phase's own closing evidence, exactly as the 4-way failure taxonomy requires, and left for a dedicated future fix milestone."

And the Phase 90 ROADMAP section's own restatement:

> "**Scope note**: per this milestone's explicit, user-confirmed scope override (stated in the milestone overview above), any real engine gap found while deriving/smoke-testing any of this wave's four libraries is disclosed as a Known gap in `docs/FEATURE_PARITY.md` and this phase's own closing evidence — it is NOT Rule-1/Rule-3 bug-in-scope, and must not be fixed inline."

Every planner/plan-checker/executor prompt for this phase must restate this verbatim — subagents do not inherit it automatically (`kettle-gsd-phase-workflow`, "Sweep milestones: scope override").

## Locked foundation (cite, do not re-derive)

Everything below is already locked by Phase 89 and must be cited, not redone:

| Library | Coordinate | Probe Configuration | System property | Headline jar filename |
|---|---|---|---|---|
| kotlinx-serialization-json | `org.jetbrains.kotlinx:kotlinx-serialization-json-jvm:1.11.0` | `kotlinxSerializationJsonProbe` | `kettle.kotlinxSerializationJsonJvm.files` | `kotlinx-serialization-json-jvm-1.11.0.jar` |
| jackson-module-kotlin | `com.fasterxml.jackson.module:jackson-module-kotlin:2.22.4` | `jacksonModuleKotlinProbe` | `kettle.jacksonModuleKotlinJvm.files` | `jackson-module-kotlin-2.22.4.jar` |
| moshi-kotlin | `com.squareup.moshi:moshi-kotlin:1.15.2` | `moshiKotlinProbe` | `kettle.moshiKotlinJvm.files` | `moshi-kotlin-1.15.2.jar` |
| exposed-core | `org.jetbrains.exposed:exposed-core:1.6.0` | `exposedCoreProbe` | `kettle.exposedCoreJvm.files` | `exposed-core-1.6.0.jar` |

Resolved sibling classpaths (from `89-RESOLUTION-EVIDENCE.md`, already on each probe's classpath, never re-resolved):

- **kotlinxSerializationJsonProbe**: `kotlinx-serialization-core-jvm-1.11.0.jar` (real `@Metadata`, already-covered-ground from v0.10), `kotlin-stdlib-2.4.20.jar`, `annotations-13.0.jar` (both denylisted/pass-through).
- **jacksonModuleKotlinProbe**: `jackson-databind-2.22.4.jar`, `jackson-core-2.22.4.jar`, `jackson-annotations-2.22.jar` (all plain Java, zero `@Metadata`), `kotlin-reflect-2.1.21.jar` (denylisted, pass-through — **this is the runtime reflection jar Jackson's Kotlin module needs**), `kotlin-stdlib-2.4.20.jar`, `annotations-13.0.jar`.
- **moshiKotlinProbe**: `moshi-1.15.2.jar` (the plain "Java core" moshi jar — **real finding**: it carries real `@Metadata`, `META-INF/moshi.kotlin_module` plus `_MoshiKotlinExtensionsKt`/`_MoshiKotlinTypesExtensionsKt`; classpath-only, never independently derived per the Scope Decision), `okio-jvm-3.7.0.jar` (also real `@Metadata`, classpath-only), `kotlin-reflect-1.8.21.jar` + `kotlin-stdlib-jdk7`/`jdk8-1.8.21.jar` (denylisted, pass-through), `kotlin-stdlib-2.4.20.jar`.
- **exposedCoreProbe**: `kotlinx-coroutines-core-jvm-1.11.0.jar` (already-covered-ground, classpath-only), `kotlinx-datetime-jvm-0.7.1-0.6.x-compat.jar` (flagged — different version string than the `0.8.0` directly pinned for Phase 92; classpath-only, irrelevant to this phase's own smoke test, which touches neither coroutines nor datetime), `slf4j-api-2.0.9.jar` (plain Java), `kotlin-reflect-2.3.20.jar` (denylisted), `kotlin-stdlib-2.4.20.jar`, `annotations-23.0.0.jar`.

**Scope Decision (already locked, restated for this phase's plan to cite):** `DerivedJarAssembler.assemble(plainJar = <headline jar>, classpath = <every other resolved file>, ...)` runs exactly once per library. Every sibling above is classpath-only — never independently derived or smoke-tested by this phase. The `kettle-testkit` probe path is the validation surface; the production Gradle/sbt/Mill delivery layers (which *would* derive every Kotlin-metadata sibling on the resolved classpath) are a different, explicitly out-of-scope surface for Phases 90-92.

**Floor and scaling rule (locked, cited from `89-ACCEPTANCE-TEMPLATE.md` §3/§4):** real Gradle resolution (done), full derivation via the real production `DerivedJarAssembler` (headline jar only), ≥2 representative objects per library with ≥1 through a companion/`object`/module-facade entry point, ≥2 value-asserted calls per object (≥4 total, every assertion a real value check, never only "did not throw"), `scalac -Werror` + real JVM execution on "both Scala 3 matrix legs" — which today means the single default leg only (`kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`, confirmed in `gradle.properties`; no `-PscalaTestVersion` flag), full derivation report printed before any assertion. Scaling rule: +1 assertion per construct category actually exercised from `{sealed, data, enum, companion/object factory, generics, suspend, vararg, defaultArgs, valueClass}`, hard cap 10 total per library.

**4-way failure taxonomy (locked, cited from `89-ACCEPTANCE-TEMPLATE.md` §6):** (1) derivation crash — whole jar aborts; (2) derivation skip/refuse at a smoke-test call site — in `skipped`/`mapperUnsupported`/a located `UnsupportedConstruct`; (3) compiles but throws/misbehaves at runtime; (4) transitive-dependency resolution/derivation failure. Every category's destination is a Known gap row in `docs/FEATURE_PARITY.md` plus this phase's own closing evidence — none fixed inline. Verdicts are FULL PASS / PARTIAL / BLOCKED, never rounded up or down.

## Harness pattern (cited, not reinvented)

From `89-ACCEPTANCE-TEMPLATE.md` §8 and the two existing real examples read directly (`AtomicfuRealLibraryConsumerProofTest.kt`, `SerializationCoreRealLibraryConsumerProofTest.kt`):

- One flat class per library: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/<Lib>RealLibraryConsumerProofTest.kt`. No abstract base class, no parameterized class.
- Pattern per class: read `System.getProperty("<system property>") ?: error(...)`, split on `File.pathSeparator`, select the headline jar by **exact** `<artifactId>-<version>.jar` filename (not a loose prefix — `moshi-` would also match the sibling `moshi-1.15.2.jar`; `kotlinx-coroutines-core-jvm-` is a sibling inside `exposedCoreProbe`), keep the rest as `siblings`.
- A private `derive(tmp: Path): DerivedJarAssembler.DerivedJar` helper calls `DerivedJarAssembler.assemble(plainJar = libJar, classpath = siblings, workRoot = tmp.resolve("work"), outJar = tmp.resolve("<lib>-derived.jar"))`, prints `ScalaOracle.scalaVersion`, lib/sibling/derived paths, `frontEndDiagnostics`, `skipped`, `mapperUnsupported` (rendered), and derived `.tasty` keys — **before** any assertion.
- `@Test` methods use `ConsumerJarOracle.compileAgainst(sources, outDir, listOf(d.jar) + siblings)` (asserts `result.success` under `-Werror`) then `ConsumerJarOracle.run(DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings), outDir, fqn, methodName)`.
- A `declarationNameOf(message: String)` private helper (copied per-file, not imported — established convention) scopes a "this skip isn't one of my own call sites" check to a skip/unsupported entry's own declaration name, not a bare substring match across the whole message.
- Derive inside each `@Test` method against that method's own `@TempDir`; never share one class-level `@TempDir` across methods (`kettle-test-authoring`: "its files vanish after the first method").
- No GSD phase/plan/requirement IDs anywhere in the new test source or KDoc (`89-ACCEPTANCE-TEMPLATE.md` §8, and the project-wide convention in `kettle-test-authoring`/`kettle-gradle-build-hygiene`).
- Before creating any file, `Glob` `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/` for an existing one to extend (per the template) — confirmed none of the four exists yet.
- Each sweep's evidence row shape (`{N}-GATE-EVIDENCE.md`): `Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings`, plus the cross-library collision-check result.

## Architecture Decision 1 — how to exercise kotlinx-serialization-json's sealed-class polymorphism *without* the Kotlin serialization compiler plugin

The phase description's headline mechanism is "sealed-class polymorphic JSON serialization." The idiomatic way a real Kotlin project gets this is `@Serializable sealed class Shape { @Serializable data class Circle(...): Shape() ... }`, where the `kotlin("plugin.serialization")` **Kotlin compiler plugin** auto-generates a `.serializer()`/`$serializer` companion for every `@Serializable` type and auto-registers sealed subclasses via an internal `SealedClassSerializer`. **Nothing in this repository currently applies that compiler plugin to any fixture** (confirmed by grep: zero `kotlinx-serialization` compiler-plugin/`-Xplugin` references anywhere in `build.gradle.kts`/`settings.gradle.kts`/test sources outside Phase 89's probe coordinates). Wiring it up for this one phase would be new Gradle machinery (resolving `org.jetbrains.kotlinx:kotlinx-serialization-compiler-plugin-embeddable`, adding a new `-Xplugin=` JavaExec invocation) — disproportionate to a 4-library sweep wave.

**Confirmed, fully public, non-internal alternative** (verified directly against the official `kotlinx.serialization` API docs for the 1.11.0 line, not training-data memory):

- `kotlinx.serialization.PolymorphicSerializer<T : Any>(baseClass: KClass<T>) : AbstractPolymorphicSerializer<T>` — **public, carries no `@InternalSerializationApi` or other opt-in annotation** (confirmed by direct fetch of the API page; the opt-in annotation sits only on unrelated lookup helpers `findPolymorphicSerializer`/`findPolymorphicSerializerOrNull`). Package `kotlinx.serialization`, module `kotlinx-serialization-core` (the classpath-only sibling, not the headline jar).
- `kotlinx.serialization.modules.SerializersModule { polymorphic(Shape::class) { subclass(Circle::class, circleSerializer); subclass(Square::class, squareSerializer) } }` — `PolymorphicModuleBuilder<Base>.subclass(subclass: KClass<T>, serializer: KSerializer<T>)` is the documented two-argument member overload that takes an **explicit, hand-written `KSerializer`**, deliberately avoiding any dependency on a generated `.serializer()`. (A separate `inline fun ... subclass(serializer: KSerializer<T>)` extension overload exists too but is reified — do not use it; the member overload with an explicit `KClass` plus `KSerializer` is non-reified and matches this harness's call-from-Scala requirement.)
- `kotlinx.serialization.descriptors.buildClassSerialDescriptor(serialName, builderAction = { element<String>("..."); element<Double>("...") })` plus a hand-implemented `object : KSerializer<T>` (`descriptor`, `serialize(Encoder, T)`, `deserialize(Decoder): T` via `beginStructure`/`encodeXElement`/`endStructure`) is the standard, fully-public recipe for writing a serializer by hand (confirmed against the official docs page, standard recipe, not compiler-plugin-dependent).
- `kotlinx.serialization.json.Json { serializersModule = thatModule }` (the **headline jar's own** builder — this is the actual kotlinx-serialization-**json** API under test) then `json.encodeToString(PolymorphicSerializer(Shape::class), someShape)` / `json.decodeFromString(...)` drives the real discriminator-based (`"type":"..."`) polymorphic dispatch inside the real, derived headline jar.

**Recommendation:** build a tiny real Kotlin `sealed class Shape` with two `data class` subclasses in a new plain-`kotlinc` fixture (no serialization plugin at all — ordinary `kotlinc`, exactly like every other fixture in `kettle-testkit/build.gradle.kts`), hand-write two trivial `KSerializer` objects for the subclasses **in the Scala consumer source itself** (implementing the plain Kotlin `KSerializer` interface from Scala — verify the exact JVM method shape with `javap -p` against `kotlinx-serialization-core-jvm-1.11.0.jar` before writing the fixture, per `kettle-test-authoring`'s "measure the consumer call shape... before writing RED tests"), and drive `Json.encodeToString`/`decodeFromString` through the real headline jar with the hand-registered `PolymorphicSerializer`. This is a Scope Decision the phase's own plan should record explicitly (it departs from the "idiomatic Kotlin" compiler-plugin path), not an engine gap — kotlinx-serialization's own public API is explicitly designed to support hand-written serializers for exactly this scenario.

**Confidence: MEDIUM.** The constructor/overload shapes above are confirmed against the official kotlinx.serialization API reference pages (HIGH per-fact confidence), but the full Scala-calls-a-hand-implemented-Kotlin-interface round trip has not yet been run through a real `scalac`/JVM — the plan must verify the exact JVM method names (`getDescriptor()`/`serialize(...)`/`deserialize(...)` vs. Kotlin-mangled equivalents) with `javap -p` before committing to this fixture shape.

## Per-library findings

### kotlinx-serialization-json

- **Headline jar's own real surface to call directly:** `kotlinx.serialization.json.Json` (the companion/module-facade entry point — `Json` is a Kotlin `object` default plus the `Json { }` builder function, both live in the headline jar) — satisfies the "≥1 object through a companion/module-facade entry point" floor item directly.
- **Representative objects (≥2):** (1) a plain `data class` encode/decode round trip through `Json.Default.encodeToString`/`decodeFromString` using a built-in serializer (exercises the `data` construct category with zero extra fixture); (2) the sealed hierarchy from Architecture Decision 1 above (exercises `sealed`).
- **Construct categories exercised (scaling rule, `{sealed, data, enum, companion/object factory, generics, suspend, vararg, defaultArgs, valueClass}`):** `sealed`, `data`, `companion/object factory` (the `Json` object itself), `generics` (`PolymorphicSerializer<T>`/`KSerializer<T>` are both generic). That's 4 categories → floor of 2 objects/4 calls plus up to +4 scaling assertions, within the 10-assertion hard cap.
- **New fixture needed:** yes — a plain-`kotlinc`-compiled `sealed class Shape` + 2 `data class` subclasses, in a new Gradle source set (see "New Gradle fixture needed" below).
- **Risk:** `kotlinx-serialization-core-jvm` (carrying `KSerializer`/`SerializersModule`/`PolymorphicSerializer`/`buildClassSerialDescriptor`) is a classpath-only sibling in this probe, **not derived**. Every call into it from Scala is therefore a plain-JVM-bytecode-level call (ordinary constructor/method invocation), not a Kettle-derived, Kotlin-idiomatic call (no named/default-argument sugar). This is fine as long as every call site supplies every parameter explicitly (never omitting a Kotlin default argument) — confirmed no blocking issue, but worth a one-line note in the plan so the executor does not reach for named/default-arg Scala syntax against an undraderived type.
- **Precedent risk already proven, not expected to recur:** `SerializationCoreRealLibraryConsumerProofTest.kt`'s own KDoc flags that a derived nested Kotlin `object` singleton's `toString()` does not delegate to the real override (general, pre-existing, not multifile/sealed-specific) — watch for the same if any assertion touches a derived enum-like singleton's `toString()`.

### jackson-module-kotlin

- **Headline jar's own real surface to call directly (non-reified):** `jacksonObjectMapper(): ObjectMapper` and `jacksonObjectMapper(initializer: KotlinModule.Builder.() -> Unit = {}): ObjectMapper` — both plain top-level functions in `Extensions.kt` (merges into a package-facade class, e.g. `ExtensionsKt$package`, confirmed real, verified directly against the 2.22.4 GitHub source, not training data). `KotlinModule.Builder().build()` is the other intended, non-deprecated construction path (`KotlinModule`'s own primary constructor is `private`; the one public no-arg secondary constructor is `@Deprecated(level = DeprecationLevel.HIDDEN)` — do not use it). `KotlinModule` itself has a real (if functionally empty) companion object, satisfying the companion/module-facade floor item on its own if `jacksonObjectMapper()`'s package facade is not preferred.
- **Predicted, disclosable PARTIAL:** every `ObjectMapper.readValue<T>(...)` / `readValues<T>` / `treeToValue<T>` / `convertValue<T>` / `addMixIn<T,U>` / `configOverride<T>` extension in `Extensions.kt`, plus the standalone `jacksonTypeRef<T>()`, is `inline fun <reified ...>` — confirmed directly against the real 2.22.4 source. These are refused at Kettle's permanent `REIFIED_TYPE_PARAMETER` boundary exactly like `koin-core`'s reified entry points (Phase 91). Name every refused call site precisely in the closing evidence, per the taxonomy category 2 destination.
- **The real, non-reified path that still exercises "reflection-driven, default-argument-aware data class construction":** `ObjectMapper.readValue(content: String, valueType: Class<T>): T` — a **plain Java method inherited unmodified from `jackson-databind`** (not a Kotlin extension at all, so it needs no Kettle derivation of its own and is already callable from Scala with zero fixture work on the Jackson side). Register `KotlinModule.Builder().build()` on a `jacksonObjectMapper()`-produced `ObjectMapper`, then call this plain overload against a real Kotlin `data class` target with a default-valued constructor parameter, feeding JSON that omits the defaulted field, and assert the default value landed.
- **New fixture needed:** yes — the same new plain-`kotlinc` source set as kotlinx-serialization-json's target type, but with its own Kotlin `data class` carrying a default parameter (e.g. `data class Widget(val name: String, val priority: Int = 5)`), unrelated package.
- **Runtime dependency:** `kotlin-reflect-2.1.21.jar` is already resolved on `jacksonModuleKotlinProbe`'s classpath (denylisted, byte-unchanged pass-through) — this is the jar jackson-module-kotlin's reflective constructor-selection logic needs at runtime. No extra Gradle work needed; just make sure the smoke test's `extraRuntimeJars`/classpath includes the full `siblings` list (the established pattern already does this).
- **Construct categories exercised:** `data`, `defaultArgs`, `companion/object factory` (either `KotlinModule`'s companion or the `jacksonObjectMapper()` facade).

### moshi-kotlin

- **Headline jar's own real surface to call directly:** `com.squareup.moshi.kotlin.KotlinJsonAdapterFactory` — confirmed a plain, zero-arg-constructible class (not an `object`, not generic, no reified anything) with real `@Metadata` in the headline jar (`89-RESOLUTION-EVIDENCE.md`). Construct it with `new KotlinJsonAdapterFactory()` from Scala, `.add()` it onto a `Moshi.Builder()` (last, per Moshi's own documented factory-ordering convention — "the reflection factory should go last" since Moshi tries adapters in registration order), `.build()`, then `moshi.adapter(TargetClass::class.java).fromJson(json)`/`.toJson(value)`.
- **Companion/module-facade floor item:** `KotlinJsonAdapterFactory` itself is the simplest module-facade-shaped entry point (implements the plain-Java `JsonAdapter.Factory` interface) — no separate `object` needed, though `Moshi.Builder`/`Moshi.adapter(Class)` are plain-Java calls from the classpath-only `moshi-1.15.2.jar` sibling, not derived, so they don't themselves count toward the "derived object" floor item; only `KotlinJsonAdapterFactory`'s own construction and the actual adapter dispatch into it count as exercising the headline jar.
- **New fixture needed:** yes — a second small Kotlin `data class` with its own default-valued property (parallel to jackson's, in the same new source set or its own), so the adapter's reflective, default-argument-aware construction is genuinely exercised, independent of jackson's.
- **Real finding already recorded (89-RESOLUTION-EVIDENCE.md, cite, do not re-derive):** the plain Java-core `moshi-1.15.2.jar` sibling (not `moshi-kotlin`) genuinely carries real Kotlin `@Metadata` (`META-INF/moshi.kotlin_module` plus two Kotlin-compiled extension classes, `_MoshiKotlinExtensionsKt`/`_MoshiKotlinTypesExtensionsKt`) — classpath-only, never independently derived here, per the Scope Decision. Do not accidentally select it as the headline jar: filter by the **exact** filename `moshi-kotlin-1.15.2.jar`, not a `moshi-` prefix match (the harness-pattern note above, and `89-ACCEPTANCE-TEMPLATE.md` §8, both call this out explicitly).
- **Runtime dependency:** `kotlin-reflect-1.8.21.jar` + `kotlin-stdlib-jdk7`/`jdk8-1.8.21.jar` already resolved (denylisted pass-through) on `moshiKotlinProbe`'s classpath.
- **Construct categories exercised:** `data`, `defaultArgs`, plus `companion/object factory` only if the plan also exercises a Kotlin `object`-typed Moshi adapter target (optional, not required to hit the floor).

### exposed-core

- **CRITICAL, previously-unflagged finding — package rename.** Confirmed directly against the real `JetBrains/Exposed` GitHub source at tag `1.6.0`: the entire core DSL now lives under package **`org.jetbrains.exposed.v1.core`**, not the legacy `org.jetbrains.exposed.sql` that older tutorials, Baeldung articles, and most LLM training data (including this researcher's own prior knowledge) still show. `Table.kt`, `Column.kt`, `OpBuilder.kt`, `SQLExpressionBuilder.kt` (note: capital `SQL`, not `Sql`) all declare `package org.jetbrains.exposed.v1.core`. Any plan, fixture, or Scala source written from memory must use the `v1.core` package or it will fail to compile against the real 1.6.0 jar — this is a real API-drift risk specific to this candidate, not a Kettle engine concern.
- **Confirmed real API shape (directly from the 1.6.0 source, not inferred):**
  - `open class Table(name: String = "") : ColumnSet(), DdlAware` — construct via `object X : Table("x_table")` (an `object` extending an open class — exactly the companion/module-facade-shaped entry point the floor requires, and exactly matching this locked design decision's own wording).
  - `Table.varchar(name: String, length: Int, collate: String? = null): Column<String>` and `Table.integer(name: String, checkConstraintName: String? = null): Column<Int>` are real member functions of `Table` (not extensions, not generic) — call as ordinary inherited methods from the Scala `object X extends Table("x_table")` subclass body or from an instance reference.
  - The real `eq` operator is **not** the deprecated, `ERROR`-level `ISqlExpressionBuilder`/`SqlExpressionBuilder` member path (both those declarations in `SQLExpressionBuilder.kt` are `@Deprecated(DeprecationLevel.ERROR)` and every overload body is a stub returning `Op.TRUE` — calling them would silently produce a wrong-but-compiling result, exactly the kind of trap this project's "Negative Claims Without Evidence"/stale-API discipline warns about). The real, working `eq` is the **top-level** `infix fun <T> ExpressionWithColumnType<T>.eq(t: T): Op<Boolean>` declared directly in `OpBuilder.kt`, package `org.jetbrains.exposed.v1.core`, annotated `@LowPriorityInOverloadResolution`. This is non-reified, non-deprecated, and returns a real `Op<Boolean>` whose structure (it wraps an `EqOp(expr1, expr2)` from `Op.kt`) can be asserted on directly (e.g. via its rendered SQL fragment or its declared type).
- **Locked scope decision (already written, cite verbatim, do not re-derive):** DSL construction only. The probe resolves zero JDBC API, zero driver, no `exposed-jdbc`/`exposed-dao`. The test declares/uses an `object X : Table("...")` with column declarations and builds operator expressions (e.g. `X.id eq 5` producing an `Op<Boolean>`); asserts on column name/type and expression structure; never calls `Database.connect(...)` or `transaction { }`; adds no H2 or other database dependency.
- **No new fixture needed** — this library is fully self-contained via its own headline jar's `Table`/`Column`/`eq` surface; there is no separate "target class" concept the way Jackson/Moshi/serialization need one.
- **Construct categories exercised:** `companion/object factory` (`object X : Table(...)`), `generics` (`Column<T>`/`ExpressionWithColumnType<T>`/`Op<Boolean>`), `defaultArgs` (`varchar`'s `collate` parameter, `integer`'s `checkConstraintName` parameter — supply explicitly, same caveat as above since `Table`'s own members ARE part of the derived headline jar, so Kettle's real default-argument forwarders should actually apply here and could be worth a dedicated assertion that omits the optional param entirely, genuinely exercising Kettle's own default-forwarder mechanism against a real library for the first time in this sweep).
- **Risk:** `kotlinx-coroutines-core-jvm`/`kotlinx-datetime-jvm` siblings are classpath-only and irrelevant to a DSL-construction-only smoke test — do not reference `Transaction`/suspend-returning members anywhere in this phase's test, or the scope decision is silently violated.

## New Gradle fixture needed (not yet built — required for 3 of 4 libraries)

Confirmed by reading `kettle-testkit/build.gradle.kts` directly: this project has an established, repeated pattern (11+ prior examples — `toyFixture`, `companionFixture`, `defaultBridgeFixture`, `varargFixture`, etc.) for a small, real, plain-`kotlinc`-compiled Kotlin source set that exists purely to give a consumer-proof test genuine Kotlin bytecode/`@Metadata` to target. None of the existing fixtures fit this wave's need (a sealed hierarchy plus two small data classes with default parameters). The pattern, exactly as `defaultBridgeFixture` (`kettle-testkit/build.gradle.kts` lines 620-636) shows it:

```kotlin
val <name>Fixture: SourceSet = sourceSets.create("<name>Fixture")

val <name>FixtureJar =
    tasks.register<Jar>("<name>FixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc <description> fixture (<package>.*)."
        archiveClassifier.set("<name>-fixture")
        from(<name>Fixture.output)
    }

val <name>FixtureElements =
    configurations.create("<name>FixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(<name>FixtureElements.name, <name>FixtureJar)
```

Then the 3-spot `tasks.test` wiring (`kettle-gradle-build-hygiene`, confirmed against the real `companionFixtureJar`/`defaultBridgeFixtureJar` wiring at lines 1111-1112/1166-1167/1251-1256): `inputs.files(<name>FixtureJar).withPropertyName("<name>FixtureJarFiles")`, a captured `val <name>FixtureJarFile = <name>FixtureJar.flatMap { it.archiveFile }`, and one `-Dkettle.<name>Fixture.jar=${<name>FixtureJarFile.get().asFile.absolutePath}` line in the shared `CommandLineArgumentProvider`.

**Recommendation:** one shared new source set (e.g. `communityWave1Fixture`, package e.g. `kettle.communitywave1`) holding all three small, mutually-unrelated target types — a `sealed class Shape` + 2 `data class` subclasses for kotlinx-serialization-json, and 2 independent `data class`es with default parameters for jackson/moshi — keeps the Gradle diff to one new source set/jar/3-spot-wiring instead of three. This does not conflate "different purpose test shapes" within one *test* (each library still gets its own flat consumer-proof test file); it only shares the Kotlin-compilation plumbing. If the plan-checker prefers three separate fixtures matching the "one language construct per fixture" precedent more literally, that is a reasonable alternative — flag it as the plan's own call, not a research mandate either way.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Resolving/pinning any of the 4 libraries' Maven coordinates | A new probe Configuration, a new version pin | The existing, already-wired `kotlinxSerializationJsonProbe`/`jacksonModuleKotlinProbe`/`moshiKotlinProbe`/`exposedCoreProbe` Configurations (`kettle-testkit/build.gradle.kts` lines 913-957, dependencies at 1055-1062, `tasks.test` wiring at 1125-1129/1268-1271) | Phase 89 already resolved, verified, and wired all four; re-deriving this is wasted, risk-bearing work explicitly warned against in `89-ACCEPTANCE-TEMPLATE.md`'s own header ("cite this file; do not re-derive") |
| A shared base class or parameterized test for the 4 libraries | An abstract `RealLibraryConsumerProofTestBase` | 4 independent flat classes, composition over `dev.kettle.testkit` utilities (`ConsumerJarOracle`, `ScalaOracle`, `DerivedTastyInspector`) | `kettle-test-authoring`: "Do not introduce an abstract base class: at v0.10 three near-identical suites were kept flat on purpose, and the duplication stayed below the abstraction threshold" |
| A hand-rolled sealed-polymorphism JSON discriminator scheme | A custom ad hoc "type" field + manual `when` dispatch in Scala | kotlinx-serialization-json's own real `PolymorphicSerializer`/`SerializersModule.polymorphic`/`classDiscriminator` machinery (see Architecture Decision 1) | The whole point of this sweep is exercising the real library's own real runtime machinery, not reimplementing its job around it |
| Verifying Jackson's/Moshi's default-argument handling by writing a custom reflective constructor-selector | Manual `KClass`/`KParameter` introspection in the test | Just register `KotlinModule`/`KotlinJsonAdapterFactory` and call the library's own real `readValue(String, Class)`/`moshi.adapter(Class).fromJson(...)` | That reflective default-argument logic **is** the headline mechanism under test; reimplementing it tests nothing about the real library |

**Key insight:** every "don't hand-roll" item above reduces to the same discipline this whole sweep milestone is built on — call the real library's real public entry points through the real derived jar, and disclose what doesn't work rather than working around it inside the test.

## Common Pitfalls

### Pitfall 1: Selecting the wrong headline jar by loose prefix match
**What goes wrong:** `moshiKotlinProbe`'s resolved files include both `moshi-kotlin-1.15.2.jar` (the real headline) and `moshi-1.15.2.jar` (a classpath-only sibling that also carries real `@Metadata`). A `startsWith("moshi")` filter matches both; `singleOrNull { ... }` then throws on "more than one element matched."
**Why it happens:** the established `AtomicfuRealLibraryConsumerProofTest.kt` pattern uses `startsWith(...)`, which is safe for `atomicfu-jvm` (no colliding sibling) but not safe here.
**How to avoid:** filter by the **exact** filename (`it.fileName.toString() == "moshi-kotlin-1.15.2.jar"`), exactly as `89-ACCEPTANCE-TEMPLATE.md` §8 explicitly calls out for this library and for `exposedCoreProbe`'s `kotlinx-coroutines-core-jvm-` sibling.
**Warning signs:** a `singleOrNull { ... } ?: error(...)` throwing immediately at test start, before any derivation runs.

### Pitfall 2: Treating Exposed's deprecated `eq` members as the real API
**What goes wrong:** `ISqlExpressionBuilder`/`SqlExpressionBuilder` in `SQLExpressionBuilder.kt` both declare `eq` overloads marked `@Deprecated(DeprecationLevel.ERROR)` whose bodies are stubs returning `Op.TRUE` unconditionally. Scala does not see Kotlin's `DeprecationLevel.ERROR` annotation at all (it's a Kotlin-compiler-only enforcement, invisible to `scalac`) — a Scala call to this path would **compile and run without error, and silently always evaluate to true**, a wrong-value bug that no compile error would catch.
**Why it happens:** Exposed's own 1.x migration kept the old interface-based API around as a deprecated, broken stub for source compatibility during the migration; the real implementation moved to a top-level function.
**How to avoid:** use the top-level `infix fun <T> ExpressionWithColumnType<T>.eq(t: T): Op<Boolean>` in `OpBuilder.kt` directly (package `org.jetbrains.exposed.v1.core`), confirmed the real, non-deprecated implementation.
**Warning signs:** any assertion involving `eq` that would pass even if the comparison were logically wrong (e.g. asserting only "it's an `Op<Boolean>`" without checking its rendered SQL/structure) is a sign the test may have silently hit the stub path instead of the real one.

### Pitfall 3: Assuming the classic `org.jetbrains.exposed.sql` package still exists
**What goes wrong:** writing `import org.jetbrains.exposed.sql.Table` (correct for Exposed 0.x, the version essentially all public tutorials and this researcher's own training data default to) against the real 1.6.0 jar, which only has `org.jetbrains.exposed.v1.core.Table`.
**Why it happens:** Exposed's 1.x line introduced a breaking package rename (`v1.core`) that is recent enough that most public documentation/tutorials have not caught up.
**How to avoid:** use `org.jetbrains.exposed.v1.core.*` for every exposed-core import in the fixture/test; confirm with `javap`/`unzip -l` against the real `exposed-core-1.6.0.jar` in the Gradle cache before writing the Scala source, per `kettle-test-authoring`'s "measure... before writing RED tests" discipline.
**Warning signs:** a `scalac` "object exposed is not a member of package org.jetbrains" or "object sql is not a member" error.

### Pitfall 4: Reaching for jackson-module-kotlin's reified `readValue<T>` as the "idiomatic" call and treating its refusal as a blocker
**What goes wrong:** writing the smoke test around `mapper.readValue<Widget>(json)` (the genuinely idiomatic Kotlin spelling), hitting `REIFIED_TYPE_PARAMETER`, and either treating the whole library as BLOCKED or trying to fix the reified-generics boundary inline.
**Why it happens:** `readValue<T>` is the first thing every Jackson-Kotlin tutorial shows; it is also, confirmed directly against the real 2.22.4 source, `inline fun <reified T> ObjectMapper.readValue(...)` — a fundamental, permanent Kettle boundary, not a library-specific bug.
**How to avoid:** use the plain Java `ObjectMapper.readValue(String, Class<T>)` overload (inherited unmodified from `jackson-databind`, needs zero Kotlin-side derivation) for the smoke-tested call; disclose the reified family as a named Known gap (taxonomy category 2) per the Scope Override, exactly like `koin-core`'s expected reified refusals in Phase 91 — this is the intended, expected shape of the result, not a defect to chase.
**Warning signs:** none at compile/runtime — this is a planning-time pitfall, not a runtime symptom. Catch it by checking the plan names `readValue(String, Class)` explicitly, not bare `readValue<T>`.

### Pitfall 5: Forgetting that sibling jars (kotlinx-serialization-core, jackson-databind, moshi's plain jar) are classpath-only, not Kettle-derived
**What goes wrong:** writing Scala call sites against sibling-jar types using Kotlin-idiomatic sugar (omitted default arguments, named arguments, expecting a top-level function to appear as a package member the way a *derived* jar's facade would) and getting a `scalac` error or a `NoSuchMethodError`.
**Why it happens:** this sweep's headline-jar-only Scope Decision means only the library actually under test gets Kettle's full derivation treatment (default-argument forwarders, top-level-function-as-package-member translation, etc.). Everything else on the classpath is the real, plain, un-derived JVM class — ordinary Java/Scala interop rules apply, nothing Kettle-specific.
**How to avoid:** every sibling-jar call site must supply every parameter explicitly (never omit a Kotlin default argument), and reference the type exactly as its real JVM class/method shape presents it (verify with `javap -p` first, same discipline as Pitfall 3).
**Warning signs:** a `scalac` "not enough arguments" error, or (if it does compile) a `NoSuchMethodError` at runtime naming a `$default`-suffixed method.

## Code Examples

### Hand-written KSerializer + PolymorphicSerializer recipe (kotlinx-serialization-json, Architecture Decision 1)
```kotlin
// Source: kotlinlang.org/api/kotlinx.serialization (official API reference, confirmed by direct fetch,
// not training-data memory) -- standard public recipe, no compiler plugin involved.
import kotlinx.serialization.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*

object CircleSerializer : KSerializer<Circle> {
    override val descriptor: SerialDescriptor =
        buildClassSerialDescriptor("Circle") { element<Double>("radius") }
    override fun serialize(encoder: Encoder, value: Circle) {
        val c = encoder.beginStructure(descriptor)
        c.encodeDoubleElement(descriptor, 0, value.radius)
        c.endStructure(descriptor)
    }
    override fun deserialize(decoder: Decoder): Circle { /* mirror of serialize */ }
}
// Registration, fully public, non-reified member overload of `subclass`:
val module = SerializersModule {
    polymorphic(Shape::class) {
        subclass(Circle::class, CircleSerializer)
        subclass(Square::class, SquareSerializer)
    }
}
val json = Json { serializersModule = module }
json.encodeToString(PolymorphicSerializer(Shape::class), Circle(5.0))
// -> {"type":"kettle.communitywave1.Circle","radius":5.0}
```

### Jackson's real, non-reified default-argument-aware construction path
```kotlin
// Source: github.com/FasterXML/jackson-module-kotlin at tag jackson-module-kotlin-2.22.4,
// src/main/kotlin/.../KotlinModule.kt and Extensions.kt (fetched directly).
val mapper = jacksonObjectMapper() // plain top-level fun, non-reified -- the module-facade entry point
val widget = mapper.readValue(
    """{"name":"widget-a"}""",     // "priority" omitted on purpose
    Widget::class.java,            // plain Java ObjectMapper.readValue(String, Class<T>) overload
)
// widget.priority == 5 (the Kotlin primary-constructor default, applied via kotlin-reflect)
```

### Exposed's real DSL surface (package renamed in 1.x)
```kotlin
// Source: github.com/JetBrains/Exposed at tag 1.6.0, exposed-core/.../v1/core/{Table,OpBuilder}.kt
// (fetched directly -- NOT org.jetbrains.exposed.sql, the pre-1.x package most docs still show).
package kettle.communitywave1
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.eq // top-level infix fun, OpBuilder.kt

object Users : Table("users") {
    val id = integer("id")
    val name = varchar("name", 50)
}
val predicate = Users.id eq 5 // real Op<Boolean>, via the real top-level `eq`, not the deprecated stub
```

## State of the Art

| Old approach (training-data default) | Current (confirmed 1.6.0) | When changed | Impact |
|---|---|---|---|
| `org.jetbrains.exposed.sql.Table`/`Column`/`eq` | `org.jetbrains.exposed.v1.core.Table`/`Column`/`eq` | Exposed's 1.x line (exact version not independently dated by this research pass) | Every exposed-core fixture/test/import in this phase must use the `v1.core` package, or it fails to compile |
| `ISqlExpressionBuilder`/`SqlExpressionBuilder.eq` (member, interface-based) | Top-level `infix fun eq` in `OpBuilder.kt` | Same 1.x migration | The old members are kept only as `@Deprecated(ERROR)` stubs that silently return `Op.TRUE` — a real trap for anyone writing from memory |
| `KotlinModule()` public constructor | `KotlinModule()` primary constructor private; public no-arg secondary constructor `@Deprecated(HIDDEN)`; `KotlinModule.Builder().build()` is the only intended path | Some pre-2.22 jackson-module-kotlin release (exact version not independently dated) | A plan reaching for `KotlinModule()` directly either fails to compile (private ctor) or hits a hidden-deprecation warning path; use the Builder |

**Deprecated/outdated:** `ISqlExpressionBuilder`/`SqlExpressionBuilder`'s member `eq`/comparison family (Exposed) — kept for source compatibility only, functionally broken stubs, not usable in this sweep.

## Open Questions

1. **Does one shared `communityWave1Fixture` source set (vs. three separate ones) match this project's established fixture-granularity convention closely enough for the plan-checker?**
   - What we know: every prior fixture in `kettle-testkit/build.gradle.kts` is scoped to one language-construct concept (one sealed/enum/data shape, one default-parameter shape, one vararg shape, etc.), never shared across unrelated libraries' needs.
   - What's unclear: whether "one new source set holding three small, mutually-unrelated target types for three different *libraries*' tests" is a meaningfully different kind of sharing than the existing single-concept-per-fixture convention tolerates.
   - Recommendation: default to one shared source set (smaller Gradle diff, same 3-spot-wiring cost paid once instead of three times); let the plan explicitly flag this as a deliberate departure so the checker can accept or split it without rediscovering the question.

2. **Exact JVM-visible method names for a Scala-implemented `KSerializer<T>`.**
   - What we know: the Kotlin interface declares `val descriptor: SerialDescriptor`, `fun serialize(encoder: Encoder, value: T)`, `fun deserialize(decoder: Decoder): T` — standard Kotlin property/method compilation would make these `getDescriptor()`/`serialize(...)`/`deserialize(...)` at the JVM level.
   - What's unclear: whether `KSerializer<T>`'s real compiled interface (across its `Serializer<T>`/`DeserializationStrategy<T>`/`SerializationStrategy<T>` supertype chain) has any Kotlin-specific signature wrinkle (bridge methods, erasure quirks) that would trip up a Scala `new KSerializer[Circle] { ... }` implementation.
   - Recommendation: before writing the fixture, run `javap -p` against the real `kotlinx-serialization-core-jvm-1.11.0.jar`'s `KSerializer`/`SerializationStrategy`/`DeserializationStrategy` class files and confirm the exact signatures, per `kettle-test-authoring`'s established "measure with `javap` before trusting the fixture" discipline — do not trust this research's Kotlin-source-level description alone.

3. **Exact Exposed version at which the `v1.core` package rename landed, and whether exposed-core 1.6.0's own `CHANGELOG`/migration guide documents any other call-site-relevant rename beyond `Table`/`Column`/`eq`.**
   - What we know: the rename is real and confirmed at 1.6.0 by direct source fetch.
   - What's unclear: the exact originating version, and whether other DSL surfaces this phase might reach for (e.g. any additional comparison operators beyond `eq`, if the scaling rule calls for a second operator-overloading assertion) have similar deprecated-stub traps.
   - Recommendation: if the plan adds more than one Exposed operator assertion, re-run the same "is this the real top-level function or a deprecated interface-member stub" check per operator before trusting it, rather than assuming `eq`'s shape generalizes.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `kettle-testkit:test` |
| Config file | `kettle-testkit/build.gradle.kts` (probe Configurations + `tasks.test` wiring; no separate JUnit config file) |
| Quick run command | `./gradlew :kettle-testkit:test --tests "*<Lib>RealLibraryConsumerProofTest*" --rerun --console=plain` |
| Full suite command | `./gradlew :kettle-testkit:test --rerun --console=plain` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COMMUNITY-03 | kotlinx-serialization-json derives, sealed-class polymorphic JSON round-trips correctly on a real JVM | integration (real derivation + real `scalac` + real JVM) | `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` | ❌ Wave 0 (new file + new fixture source set) |
| COMMUNITY-04 | jackson-module-kotlin derives, non-reified `readValue(String, Class)` + registered `KotlinModule` applies a real default argument | integration | `./gradlew :kettle-testkit:test --tests "*JacksonModuleKotlinRealLibraryConsumerProofTest*" --rerun` | ❌ Wave 0 (new file; shares the new fixture source set) |
| COMMUNITY-05 | moshi-kotlin derives, `KotlinJsonAdapterFactory` reflectively constructs a real target with a default value | integration | `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun` | ❌ Wave 0 (new file; shares the new fixture source set) |
| COMMUNITY-06 | exposed-core derives, `object X : Table(...)` + real `eq` operator produce correct structure, zero DB | integration | `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` | ❌ Wave 0 (new file, no new fixture needed) |

### Sampling Rate
- **Per task commit:** the targeted `--tests "*<Lib>...*"` quick-run command for the library that task touches.
- **Per wave merge:** `./gradlew :kettle-testkit:test --rerun` (full module, catches cross-library classpath/collision issues within this wave).
- **Phase gate:** per this phase's own ROADMAP success criterion 5, a dedicated cross-library integration/collision check across this wave's four derived jars (package-namespace collision, mirroring the already-confirmed repeatable Arrow/http4k collision failure mode) before `/gsd:verify-work`. The milestone's one reserved full blanket gate (`./gradlew build --continue`) is NOT run per-wave — it is reserved for Phase 93 only, per the milestone's own grouping rationale.

### Wave 0 Gaps
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` — covers COMMUNITY-03
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JacksonModuleKotlinRealLibraryConsumerProofTest.kt` — covers COMMUNITY-04
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt` — covers COMMUNITY-05
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExposedCoreRealLibraryConsumerProofTest.kt` — covers COMMUNITY-06
- [ ] New Gradle fixture source set (e.g. `communityWave1Fixture`) + `Jar` task + 3-spot `tasks.test` wiring in `kettle-testkit/build.gradle.kts`, supplying the plain-`kotlinc`-compiled `sealed class Shape`/two subclasses (for COMMUNITY-03) and two `data class`es with a default parameter (for COMMUNITY-04/05) — exact same mechanism as the existing `defaultBridgeFixture`/`companionFixture`/`varargFixture` precedent, no new Gradle mechanism.
- [ ] No test framework install needed — `kettle-testkit:test` and JUnit 5 are already fully configured.

## Sources

### Primary (HIGH confidence — measured directly against this repository or the real published artifact)
- `.planning/phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md` — locked candidate list, Scope Decision, floor/scaling rule, 4-way taxonomy, per-library design decisions, harness pattern, 429 mitigation, Rule-1/Rule-3 override citations.
- `.planning/phases/89-foundation-candidate-lock-harness/89-RESOLUTION-EVIDENCE.md` — exact resolved classpath per probe, denylist/`@Metadata` classification, the moshi/koin prediction-vs-measurement divergences.
- `kettle-testkit/build.gradle.kts` (read directly, lines 320-960, 1030-1280) — exact probe Configuration declarations, dependency pins, `tasks.test` 3-spot wiring pattern, and every prior fixture source-set precedent (`toyFixture`, `companionFixture`, `defaultBridgeFixture`, `varargFixture`, etc.).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AtomicfuRealLibraryConsumerProofTest.kt` and `SerializationCoreRealLibraryConsumerProofTest.kt` (read directly) — the exact harness pattern this phase's 4 new test files must follow.
- `.claude/skills/kettle-gsd-phase-workflow/SKILL.md`, `kettle-finding-triage/SKILL.md`, `kettle-test-authoring/SKILL.md`, `kettle-gradle-build-hygiene/SKILL.md` (read directly) — project conventions governing this phase's plan/execution.
- `docs/FEATURE_PARITY.md` (grepped directly) — confirms operator overloading and delegated properties are already-supported mapper mechanisms (relevant to exposed-core's DSL), and that reflective `KFunction`/`KProperty` access needs the consumer's own `kotlin-reflect` (already resolved as a sibling on all three reflection-using probes).
- `github.com/FasterXML/jackson-module-kotlin` at tag `jackson-module-kotlin-2.22.4` — `KotlinModule.kt` and `Extensions.kt` fetched directly: confirmed private primary constructor, `Builder` shape, and the full reified-vs-plain split of every top-level/extension function.
- `github.com/JetBrains/Exposed` at tag `1.6.0` — `Table.kt`, `OpBuilder.kt`, `SQLExpressionBuilder.kt` fetched directly: confirmed the `org.jetbrains.exposed.v1.core` package rename, the real non-deprecated top-level `eq`, and the deprecated/stubbed interface-member `eq` trap.
- `kotlinlang.org/api/kotlinx.serialization/kotlinx-serialization-core/...` — `PolymorphicSerializer`, `SealedClassSerializer`, `subclass` overloads, `buildClassSerialDescriptor` fetched directly: confirmed public, non-internal, non-reified status and exact constructor/method shapes.

### Secondary (MEDIUM confidence — WebSearch cross-referenced with official sources above)
- Moshi's `KotlinJsonAdapterFactory`/`Moshi.Builder` factory-ordering convention ("the reflection factory should go last") — WebSearch summary of community articles plus the library's own README description, not independently re-fetched from Square's GitHub source in this pass.
- The hand-written `KSerializer` recipe's exact `beginStructure`/`encodeXElement`/`endStructure` call shape — confirmed against the official API reference page's own example, but not yet run through a real `scalac`/JVM round trip from Scala.

### Tertiary (LOW confidence — flagged for validation before the plan locks the fixture shape)
- The exact JVM-visible method signatures a Scala class would need to implement to satisfy Kotlin's `KSerializer<T>` interface (Open Question 2) — described from the Kotlin-source level only; not yet confirmed with `javap -p` against the real jar.

## Metadata

**Confidence breakdown:**
- Standard stack / locked foundation: HIGH — directly re-read from Phase 89's own committed evidence files and the live `build.gradle.kts`, zero re-derivation.
- Architecture (4 per-library smoke-test shapes, new fixture need, Exposed package rename): MEDIUM-HIGH — every API fact is confirmed against official docs or real GitHub source at the exact pinned version/tag, but no shape has yet been run through a real `scalac`+JVM round trip.
- Pitfalls: MEDIUM-HIGH — Pitfalls 1/3/4 are directly confirmed facts (filename collision, package rename, reified annotation); Pitfall 2 (deprecated `eq` stub) and Pitfall 5 (sibling-jar default-argument calling convention) are confirmed from source reading but not yet observed as an actual compile/runtime failure in this project's own CI.

**Research date:** 2026-10-18
**Valid until:** about 2-3 weeks from this date for the Maven coordinates (per `89-ACCEPTANCE-TEMPLATE.md`'s own note (c): re-verify every `maven-metadata.xml` `<release>` if the plan is written more than 2-3 weeks after this lock date) — the Exposed package-rename and jackson-module-kotlin reified-function findings are structural facts of the pinned versions themselves and do not expire on the same clock.
