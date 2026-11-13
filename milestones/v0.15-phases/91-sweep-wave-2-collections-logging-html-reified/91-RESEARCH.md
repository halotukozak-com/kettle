# Phase 91: Sweep Wave 2 — Collections, Logging, HTML DSL & the Reified-Generics Boundary - Research

**Researched:** 2026-10-19
**Domain:** Real-library Kotlin/JVM consumer-proof sweep (`kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, `koin-core`) through Kettle's existing `DerivedJarAssembler` + `kettle-testkit` harness
**Confidence:** HIGH for every API/call-shape fact below (every signature is measured directly, either via `javap -p` against the real cached jar or via direct fetch of the pinned-tag Kotlin source — no claim rests on training-data memory alone). MEDIUM for the full Scala-compiles-and-runs round trip (not yet executed through a real `scalac`/JVM pass; that is this phase's own plan work, not research).

No `CONTEXT.md` exists for this phase (standalone sweep wave, no `/gsd:discuss-phase` run) — there is no `## User Constraints` section to carry forward. The binding constraints instead come from `89-ACCEPTANCE-TEMPLATE.md` (cited throughout, do not re-derive) and the milestone-level Scope Override quoted verbatim below.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COMMUNITY-07 | `kotlinx-collections-immutable` (persistent-collection builder DSLs) derives and passes a real smoke test the same way, or is honestly disclosed | §"kotlinx-collections-immutable" below: measured `ExtensionsKt.persistentListOf(vararg)`/`toPersistentList()`/`mutate{}` and `PersistentList.builder()`/`PersistentList.Builder.build()` are all plain erased generics (zero reified), self-contained, no new fixture needed |
| COMMUNITY-08 | `kotlin-logging` (a small, low-risk reified-inline-function boundary probe) derives and passes a real smoke test the same way, or is honestly disclosed, with any reified-generics refusal named precisely | §"kotlin-logging" below: **measured correction to the ROADMAP's own framing** — the real 8.0.4 headline API (`KotlinLogging.logger(() -> Unit)`/`logger(String)`, `KLogger.info{}` etc.) contains **zero** `inline fun <reified T>` declarations anywhere in its public surface; the library deliberately replaced the old reified-`logger<T>()` idiom with a non-reified lambda-class-name trick. Expected outcome is FULL PASS / PARTIAL on ordinary grounds, not a reified refusal |
| COMMUNITY-09 | `kotlinx-html` (the canonical receiver-lambda DSL teaching example) derives and passes a real smoke test the same way, or is honestly disclosed | §"kotlinx-html" below: measured `StreamKt.createHTML(boolean,boolean)` and the generated `Gen_consumer_tagsKt.html/body/p/div(...)` receiver-lambda extensions are all plain erased generics (`<T, C extends TagConsumer<? extends T>>`), zero reified, self-contained, no new fixture needed |
| COMMUNITY-10 | `koin-core` (highest reified-generics density) is measured end-to-end and its outcome — expected Partial/refused — is disclosed precisely, with the exact refused call sites named | §"koin-core" below: measured, call-site-exact split between 7 confirmed `inline fun <reified T>` declarations (refused) and the parallel non-reified `Class<*>`/`KClass<*>`-based overloads of the same operations (the real, working path) — directly fetched from the pinned-tag 4.2.2 Kotlin source, not inferred |

</phase_requirements>

## Summary

This wave sweeps the real, unmodified JARs of `kotlinx-collections-immutable-jvm:0.5.2`, `kotlin-logging-jvm:8.0.4`, `kotlinx-html-jvm:0.12.0`, and `koin-core-jvm:4.2.2` through the real production `DerivedJarAssembler`, following the exact harness pattern Phase 90 already established (flat `<Lib>RealLibraryConsumerProofTest.kt` consumer-proof class per library, `derive()` helper printing the report before any assertion, `-Werror` `scalac` compile + real JVM execution on the single current Scala 3 leg). All four candidates' Gradle probes, coordinates, and resolved sibling classpaths are **already locked and fully wired** by Phase 89 (`89-ACCEPTANCE-TEMPLATE.md` §1, `kettle-testkit/build.gradle.kts` — `kotlinxCollectionsImmutableProbe`/`kotlinLoggingProbe`/`kotlinxHtmlProbe`/`koinCoreProbe` Configurations declared at lines 953-972, dependency pins at 1084-1093, system-property wiring in the shared `CommandLineArgumentProvider` at lines 1297-1301). Confirmed directly against the live build script: **unlike Phase 90, this wave needs zero shared-fixture-equivalent plan.** Three of the four libraries (collections-immutable, kotlin-logging, kotlinx-html) are fully self-contained against their own real jar plus primitive Kotlin stdlib types — no new plain-`kotlinc` target fixture is needed at all. Only `koin-core` needs one small, new, plain-`kotlinc` Gradle fixture (justified below), and that addition belongs inside `koin-core`'s own plan, not a separate Wave-0-style plan, because no other library in this wave shares it.

The second major finding directly contradicts the ROADMAP's own framing of `kotlin-logging` as carrying meaningful reified-boundary risk: measured against the real `kotlin-logging-jvm-8.0.4.jar` (every public class decompiled and `javap -p`'d) and cross-checked against `KLoggerNameResolver.name$kotlin_logging(Function0<Unit>)`'s own real implementation, **the current oshai/kotlin-logging line deliberately replaced the historical `inline fun <reified T: Any> T.logger(): KLogger` idiom with a non-reified trick**: `KotlinLogging.logger(() -> Unit)` resolves the caller's class name by inspecting the lambda's own compiled class name (Kotlin lambdas are compiled as nested classes of their enclosing class), never touching reification at all. Every public method on `KotlinLogging`, `KLogging`, `KLoggable`, `NamedKLogging`, `KLoggerFactory`, `DirectLoggerFactory`, and every `*Kt` top-level-function facade in the jar (`DefaultAppenderKt`, `KotlinLoggingConfigurationKt`, `KotlinLoggingMDCKt`, `Slf4jExtensionsKt`, `LogbackExtensionsKt`) was checked; zero carry a reified type parameter. `KLoggingMDCKt.withLoggingContext<T>` and `KLogger.exit<T>`/`catching<T: Throwable>` are ordinary (non-reified) generics. This phase's own "boundary probe" is very likely to land FULL PASS or an ordinary (non-reified) PARTIAL — the plan must not assume a reified refusal going in, and must re-verify this finding is still the measured reality (not just cited) before writing the disclosure.

The third, central finding is the exact, call-site-precise shape of `koin-core`'s reified/non-reified split, fetched directly from the real `InsertKoinIO/koin` GitHub source at tag `4.2.2` (not inferred from erased bytecode, which cannot distinguish a reified type parameter from an ordinary one — both erase identically to `Object`/absence of a `Class` parameter):

**Refused at Kettle's permanent `REIFIED_TYPE_PARAMETER` boundary** (all confirmed `inline fun <reified T` or `inline fun <reified T: Any>` in the pinned-tag source):
- `KoinComponent.get(qualifier, parameters): T` — extension on `KoinComponent` (`core/koin-core/.../component/KoinComponent.kt`)
- `KoinComponent.inject(qualifier, mode, parameters): Lazy<T>` — same file
- `Scope.get(qualifier, parameters): T` (the overload **without** a `KClass` parameter) — `core/koin-core/.../scope/Scope.kt`
- `Scope.getOrNull(qualifier, parameters): T?` (no-`KClass` overload) — same file
- `Scope.inject(qualifier, mode, parameters): Lazy<T>` — same file
- `Module.single(qualifier, createdAtStart, definition): KoinDefinition<T>` — `core/koin-core/.../module/Module.kt`
- `Module.factory(qualifier, definition): KoinDefinition<T>` — same file

**The real, working, non-reified path for the identical operations** (confirmed plain `fun <T>` with an explicit `Class<*>`/`KClass<*>` parameter, zero `reified`):
- `KoinJavaComponent.get(clazz: Class<*>, qualifier, parameters): T` / `.inject(...)` / `.getOrNull(...)` — `@JvmStatic @JvmOverloads`, `core/koin-core/.../java/KoinJavaComponent.kt`, the object/module-facade entry point (`KoinJavaComponent` is a real Kotlin `object`)
- `Scope.get(clazz: KClass<*>, qualifier, parameters): T` / `.getOrNull(clazz: KClass<*>, ...)` — the `KClass`-taking overloads in the same `Scope.kt`
- `Koin.get(clazz: KClass<*>, qualifier, parameters): T` / `.getOrNull(...)` — instance methods on `org.koin.core.Koin`
- `GlobalContext.startKoin(Function1<KoinApplication, Unit>): KoinApplication` and `KoinApplication.modules(Module)` — both plain, non-reified, fully callable from Scala against the real derived jar

This confirms `89-ACCEPTANCE-TEMPLATE.md` §7's locked design decision exactly, now backed by the pinned-tag source rather than a template citation alone. The one gap the template does not resolve: **registering** a binding via the idiomatic DSL (`single<T>{}`/`factory<T>{}`) is itself reified, so *something* has to build at least one `Module` without going through Scala's call into those two reified members. See Architecture Decision 1 below for the resolution.

**Primary recommendation:** derive each of the four locked headline jars exactly once (already resolved by Phase 89), write one flat `<Lib>RealLibraryConsumerProofTest.kt` per library following the Phase 90 pattern. For `koin-core`, add one small new plain-`kotlinc` glue fixture (one target class + one top-level function building a `Module` via the real, reified `single<T>{}` DSL, compiled by a real kotlinc and never derived) so the module-registration half runs natively, then exercise Koin's own non-reified retrieval/startup surface (`GlobalContext.startKoin{}`, `KoinJavaComponent.get(Class)`, `Scope.get(KClass,...)`) from Scala against the real **derived** `koin-core-jvm` jar for a genuine, value-asserted pass — and separately attempt (and expect, then pin precisely) a direct Scala call into one of the seven reified call sites above as the Known-gap evidence. For the other three libraries, call their real, self-contained, non-reified entry points directly; no fixture, no reified-refusal disclosure is expected going in for any of them, though the plan must still attempt and confirm this rather than assume it.

## Scope Override (binding — quote verbatim in every plan/checker/executor prompt)

From `ROADMAP.md`'s v0.15 milestone overview (confirmed present at HEAD, lines approximately 385-393, restated at the Phase 91 ROADMAP section lines 501-505 and cited in `89-ACCEPTANCE-TEMPLATE.md` §9):

> "...this project's standing executor conventions (Rule 1, "a bug found mid-plan is in scope, fix it"; Rule 3, "a blocking issue gets an auto-fix") are explicitly OVERRIDDEN for this milestone. Any real Kettle engine gap found while deriving, compiling, or smoke-testing a swept library in Phases 90, 91, or 92 is NOT in scope to fix under Rule 1 or Rule 3 — it gets disclosed as a Known gap in `docs/FEATURE_PARITY.md` and recorded in the owning phase's own closing evidence, exactly as the 4-way failure taxonomy requires, and left for a dedicated future fix milestone."

And the Phase 91 ROADMAP section's own restatement (confirmed at HEAD):

> "**Scope note**: per this milestone's explicit, user-confirmed scope override (stated in the milestone overview above), any real engine gap found while deriving/smoke-testing any of this wave's four libraries — including `koin-core`'s expected reified-generics refusals — is disclosed as a Known gap in `docs/FEATURE_PARITY.md` and this phase's own closing evidence; it is NOT Rule-1/Rule-3 bug-in-scope, and must not be fixed inline."

And, explicitly, per ROADMAP's own success criterion #4 for this phase: **"`koin-core` is measured end-to-end and its outcome — expected Partial/refused, not a clean Pass — is disclosed precisely... this is a known, accepted outcome per ROADMAP.md's own success criteria #4, not something to investigate how to 'fix.'"** (binding_scope_override text, quoted verbatim per this research task's own instruction). koin-core landing PARTIAL is the expected, correct, successful outcome of this phase — not a blocker, not a defect to chase, and not something any plan, plan-checker, or executor may attempt to work around by fixing Kettle's `REIFIED_TYPE_PARAMETER` boundary.

Every planner/plan-checker/executor prompt for this phase must restate this verbatim — subagents do not inherit it automatically (`kettle-gsd-phase-workflow`, "Sweep milestones: scope override").

## Locked foundation (cite, do not re-derive)

Everything below is already locked by Phase 89 and fully wired in `kettle-testkit/build.gradle.kts` — confirmed by direct read, not re-resolved:

| Library | Coordinate | Probe Configuration | System property | Headline jar filename |
|---|---|---|---|---|
| kotlinx-collections-immutable | `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.5.2` | `kotlinxCollectionsImmutableProbe` | `kettle.kotlinxCollectionsImmutableJvm.files` | `kotlinx-collections-immutable-jvm-0.5.2.jar` |
| kotlin-logging | `io.github.oshai:kotlin-logging-jvm:8.0.4` | `kotlinLoggingProbe` | `kettle.kotlinLoggingJvm.files` | `kotlin-logging-jvm-8.0.4.jar` |
| kotlinx-html | `org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0` | `kotlinxHtmlProbe` | `kettle.kotlinxHtmlJvm.files` | `kotlinx-html-jvm-0.12.0.jar` |
| koin-core | `io.insert-koin:koin-core-jvm:4.2.2` | `koinCoreProbe` | `kettle.koinCoreJvm.files` | `koin-core-jvm-4.2.2.jar` |

Resolved sibling classpaths (`89-RESOLUTION-EVIDENCE.md`, already resolved, never re-resolved):
- **kotlinxCollectionsImmutableProbe**: zero extra Kotlin-`@Metadata` siblings — cleanest candidate of the whole 10-library list, matches prediction exactly.
- **kotlinLoggingProbe**: zero extra siblings, zero SLF4J transitive (the jar bundles its own `slf4j`/`logback`/`jul` adapter classes internally and resolves them reflectively at runtime via `module-info.class`'s `requires static`-style optional module declarations — confirmed present but not pulled onto this probe's own resolved classpath).
- **kotlinxHtmlProbe**: zero extra siblings.
- **koinCoreProbe**: three Touchlab `stately-*-jvm:2.1.0` siblings (`stately-concurrency-jvm`, `stately-concurrent-collections-jvm`, `stately-strict-jvm` — the third one a real finding beyond the original prediction), all carrying real Kotlin `@Metadata`, all classpath-only, never independently derived or smoke-tested, per the locked Scope Decision below.

**Scope Decision (already locked, restated for this phase's plan to cite):** `DerivedJarAssembler.assemble(plainJar = <headline jar>, classpath = every other resolved file, ...)` runs exactly once per library. Every sibling is classpath-only — never independently derived or smoke-tested by this phase. The `kettle-testkit` probe path is the validation surface; the production Gradle/sbt/Mill delivery layers are a different, explicitly out-of-scope surface for Phases 90-92.

**Floor and scaling rule (locked, cited from `89-ACCEPTANCE-TEMPLATE.md` §3/§4):** real Gradle resolution (done), full derivation via the real production `DerivedJarAssembler` (headline jar only), ≥2 representative objects per library with ≥1 through a companion/`object`/module-facade entry point, ≥2 value-asserted calls per object (≥4 total, every assertion a real value check, never only "did not throw"), `scalac -Werror` + real JVM execution on "both Scala 3 matrix legs" — today the single default leg only (`kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`, confirmed in `gradle.properties`; no `-PscalaTestVersion` flag), full derivation report printed before any assertion. Scaling rule: +1 assertion per construct category actually exercised from `{sealed, data, enum, companion/object factory, generics, suspend, vararg, defaultArgs, valueClass}`, hard cap 10 total per library.

**4-way failure taxonomy (locked, cited from `89-ACCEPTANCE-TEMPLATE.md` §6):** (1) derivation crash; (2) derivation skip/refuse at a smoke-test call site; (3) compiles but throws/misbehaves at runtime; (4) transitive-dependency resolution/derivation failure. Every category's destination is a Known gap row in `docs/FEATURE_PARITY.md` plus this phase's own closing evidence — none fixed inline. Verdicts are FULL PASS / PARTIAL / BLOCKED, never rounded up or down.

**Verify Maven coordinates are still current before writing any plan** (`89-ACCEPTANCE-TEMPLATE.md` note (c), `kettle-gsd-phase-workflow` "Sweep milestones: scope override"): re-read each `maven-metadata.xml` `<release>` if plans are written more than ~2-3 weeks after the 2026-10-18 lock date; this research pass did not re-check them (not needed yet, only ~1 day elapsed).

## Harness pattern (cited, not reinvented)

Identical to Phase 90's own pattern, confirmed against the same real precedent files (`AtomicfuRealLibraryConsumerProofTest.kt`, the five Phase 90 consumer-proof tests):

- One flat class per library: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/<Lib>RealLibraryConsumerProofTest.kt`. No abstract base class, no parameterized class.
- Read `System.getProperty("<system property>") ?: error(...)`, split on `File.pathSeparator`, select the headline jar by **exact** `<artifactId>-<version>.jar` filename.
- A private `derive(tmp)` helper prints `ScalaOracle.scalaVersion`, every path, `frontEndDiagnostics`, `skipped`, `mapperUnsupported`, and derived `.tasty` keys — before any assertion.
- `@Test` methods use `ConsumerJarOracle.compileAgainst(...)` (asserts `-Werror` success) then `ConsumerJarOracle.run(...)`.
- Derive inside each `@Test` method against that method's own `@TempDir`; never share one class-level `@TempDir`.
- No GSD phase/plan/requirement IDs anywhere in new test source or KDoc.
- Before creating any file, `Glob` `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/` for an existing one to extend — confirmed none of these four exists yet.
- Each sweep's evidence row shape (`91-GATE-EVIDENCE.md`): `Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings`, plus the cross-library collision-check result.

## No shared Wave-0-equivalent plan needed this wave

Confirmed by direct read of `kettle-testkit/build.gradle.kts` (lines 953-972, 1084-1093, 1297-1301): all four probe Configurations, their coordinate pins, and their `-Dkettle.*.files=` system-property wiring are **already fully in place** — Phase 89 wired all 10 candidates' probes in one pass, unlike Phase 90 which still needed a new shared `reflectiveTargetFixture` plan (90-01) because three of its four libraries needed a plain-`kotlinc` target class to introspect/construct. This wave's own fixture need is narrower and asymmetric: three of the four libraries (collections-immutable, kotlin-logging, kotlinx-html) need **zero** new fixture at all — their own headline jar is fully self-contained against primitive Kotlin stdlib types. Only `koin-core` needs one small new fixture, and because no other library in this wave shares it, it belongs inside `koin-core`'s own plan (exactly how exposed-core's plan in Phase 90 needed no fixture of its own and touched no fixture code at all, while three other libraries shared one). **No 91-01-equivalent shared-setup plan is needed this wave.**

## Per-library findings

### kotlinx-collections-immutable

- **Headline jar's own real surface to call directly:** `kotlinx.collections.immutable.ExtensionsKt` (a package-level `$package` facade after derivation) — `persistentListOf(vararg elements: E): PersistentList<E>` / `persistentListOf(): PersistentList<E>`, `toPersistentList()` (on `Iterable<T>`/`Array<T>`/`Sequence<T>`/`CharSequence`), `persistentMapOf(vararg Pair<K,V>)`, `persistentSetOf(vararg)` — all measured plain erased generics via `javap -p`, zero reified type parameters anywhere in the class.
- **The builder DSL itself (ROADMAP's own named mechanism):** `PersistentList<E>.builder(): PersistentList.Builder<E>` where `PersistentList.Builder<E> : java.util.List<E>, PersistentCollection.Builder<E>, KMutableList` and `PersistentCollection.Builder<E>.build(): PersistentCollection<E>` — a classic immutable-builder-then-build pattern, fully non-generic-parameter-sugar at the call site (ordinary `add`/`build` calls). `ExtensionsKt.mutate(PersistentList<T>, Function1<List<T>, Unit>): PersistentList<T>` is the higher-level "batch mutate" sibling of the same idiom (`list.mutate { it.add(x); it.removeAt(0) }`).
- **Representative objects (≥2):** (1) `persistentListOf(1, 2, 3).builder()` → `.add(4)` → `.build()`, asserting the built list's contents and that the original 3-element list is unchanged (persistence); (2) `persistentMapOf("a" to 1).toPersistentMap()`-style construction plus `.put("b", 2)`, asserting both the new and old map contents.
- **Construct categories exercised (scaling rule):** `vararg` (`persistentListOf(vararg E)` — note this is the **same generic-array-vararg shape Phase 40 specifically fixed**, `kettle.model.intermediate`'s generic-array vararg support; this is the first real-published-library confirmation of that fix, worth a dedicated assertion), `generics` (`PersistentList<E>`/`PersistentMap<K,V>` throughout), `companion/object factory` only if the plan also reaches for one of the `object`-free top-level facade functions as the "module-facade" floor item — confirmed `ExtensionsKt`'s derived `$package` facade itself satisfies this (Phase 90's own `Json`/`KotlinModule` precedent treats a derived top-level-function package facade as satisfying this floor item too).
- **New fixture needed:** no. Every call uses only `Int`/`String`/stdlib `Pair` as element types.
- **Risk:** none identified beyond the generic sibling-jar caveats already general to this milestone (there are no siblings here at all — zero extra Kotlin-`@Metadata` jars on this probe's classpath, so this risk doesn't even apply).

### kotlin-logging

- **Headline jar's own real surface to call directly:** `io.github.oshai.kotlinlogging.KotlinLogging` (a real Kotlin `object`, confirmed `public static final KotlinLogging INSTANCE`) — `.logger(func: () -> Unit): KLogger` and `.logger(name: String): KLogger`, both measured plain, non-generic, zero-reified methods. This `object` satisfies the companion/module-facade floor item directly.
- **Measured correction to the ROADMAP's own "reified-inline-function boundary probe" framing:** every public class in the jar was `javap -p`'d (`KotlinLogging`, `KLogging`, `KLoggable`, `NamedKLogging`, `KLoggerFactory`, `DirectLoggerFactory`, `KLogger`, `KLoggingEventBuilder`, and every top-level `*Kt` facade: `DefaultAppenderKt`, `KotlinLoggingConfigurationKt`, `KotlinLoggingMDCKt`, `slf4j/Slf4jExtensionsKt`, `logback/LogbackExtensionsKt`). **Zero** carry an `inline fun <reified T>` declaration. The name-resolution mechanism behind `KotlinLogging.logger {}` — `internal/KLoggerNameResolver.name$kotlin_logging(Function0<Unit>)` — derives the logger's name by inspecting the **lambda's own compiled class name** (`func.javaClass`, then stripping Kotlin-specific suffixes via `toCleanClassName`), a deliberate non-reified trick the oshai fork adopted specifically so the function stays callable without inlining/reification (confirmed directly from the decompiled method's own existence and signature; this is the same name-resolver class the `KLogging`/`NamedKLogging` convenience base classes delegate to for the `class Foo: KLogging()` companion idiom). `KLoggingMDCKt.withLoggingContext<T>(...)` and `KLogger.exit<T>(T)`/`catching<T: Throwable>(T)` are ordinary non-reified generics (erased to `Object`, with a `$default` bridge for the boolean-default overload — no `reified` anywhere). **There is no reified call site anywhere in this library's public API as of 8.0.4.** The plan should still attempt to call `KotlinLogging.logger {}` from Scala and confirm it derives/compiles/runs cleanly (Scala can supply a `Function0[Unit]` for the lambda parameter with zero special syntax), rather than assuming either outcome without running it — but go in expecting an ordinary FULL PASS or non-reified PARTIAL, not a boundary refusal.
- **Representative objects (≥2):** (1) `KotlinLogging.logger("kettle.wave2.test")` → call `.info { "..." }`/`.isInfoEnabled(...)`, asserting on observable state (e.g. `.name == "kettle.wave2.test"`, or capture emitted output via a custom `Appender`/`TagConsumer`-style sink if one is easy to wire, else assert purely on `KLogger.name`/`isXEnabled` boolean state, which is already a real value, not just "did not throw"); (2) the `Function0`-based `KotlinLogging.logger {}` overload, asserting the resolved name is non-blank and differs appropriately from the explicit-string case — this is the one call site that genuinely exercises the lambda-class-name-resolution mechanism, the real "probe" ROADMAP intends.
- **Construct categories exercised:** `companion/object factory` (`KotlinLogging` object), `generics` only if `withLoggingContext<T>` or `KLogger.exit<T>`/`catching<T>` are also exercised (optional, not required to hit the floor — these three add little value over the two `logger()` overloads already satisfying the floor on their own).
- **New fixture needed:** no.
- **Risk:** none specific to this library beyond the general sibling-jar caveat (moot here — zero siblings). If the plan wants to assert on actual emitted log text (not just `KLogger` state), it will need either a custom `Appender` (confirmed public interface `io.github.oshai.kotlinlogging.Appender`, constructible from Scala) registered via `KotlinLoggingConfiguration`, or to accept the lighter-weight `KLogger.name`/`isXEnabled` value assertions as sufficient — the latter is simpler and still a genuine value check.

### kotlinx-html

- **Headline jar's own real surface to call directly:** `kotlinx.html.stream.StreamKt.createHTML(prettyPrint: Boolean = true, xhtmlCompatible: Boolean = false): TagConsumer<String>` — a plain top-level function (derives to a `$package` facade), zero reified, with a `$default` bridge for its two defaulted `Boolean` parameters (a real, Kettle-relevant `defaultArgs` construct category hit).
- **The receiver-lambda DSL itself (ROADMAP's own named mechanism):** the generated tag-builder facade `kotlinx.html.Gen_consumer_tagsKt` — `html(C, classes: String?, block: Function1<HTML, Unit>): T where C: TagConsumer<? extends T>`, and identically-shaped `body(...)`, `div(...)`, `p(...)` — every one measured plain, non-reified, generic over `<T, C extends TagConsumer<? extends T>>`. This is the idiomatic `createHTML().html { body { p { +"text" } } }` chain, fully exercised through ordinary Kotlin extension-function-with-receiver-lambda dispatch, nothing Kettle-specific-risky beyond "does the receiver-lambda translation work," which is exactly what this candidate is meant to probe.
- **Representative objects (≥2):** (1) `createHTML().html { body { p { +"Hello" } } }.toString()`-returning chain (actually `createHTML()` returns a `TagConsumer<String>`; the idiomatic call is `createHTML().html { ... }` directly, which returns the finalized `String` because `TagConsumer<T>.finalize(): T` runs at the end of the top-level tag call) — assert the returned HTML string contains the expected tag/text structure (a real value check, e.g. `result.contains("<p>Hello</p>")`); (2) a second call using `div(classes = "wrapper") { +"text" }` nested one level deeper to exercise the `classes: String?` defaulted parameter explicitly supplied (not omitted, per the general sibling/derived-default caveat below), asserting the class attribute rendered.
- **Construct categories exercised:** `generics` (`TagConsumer<T>`/the `<T, C>` bound throughout), `defaultArgs` (`createHTML`'s two Boolean defaults, `html`/`body`/`div`/`p`'s `classes: String? = null` default — since this headline jar itself IS what's derived, Kettle's own real default-argument forwarder applies here; a dedicated assertion that omits `classes` entirely is worth adding to genuinely exercise that forwarder against a real library, mirroring Phase 90's own note about exposed-core's `varchar`/`integer` defaults).
- **New fixture needed:** no. Every call constructs tags via stdlib `String`/this library's own generated tag types; no external target class needed.
- **Risk:** none identified; zero siblings, zero reified anywhere measured.

### koin-core

- **The exact reified/non-reified split (measured, call-site-precise — see Summary above for the full table).** Re-stated here for the plan to copy directly: refused — `KoinComponent.get`/`.inject`, `Scope.get`/`.getOrNull`/`.inject` (the no-`KClass` overloads), `Module.single`/`.factory`. Working, non-reified — `KoinJavaComponent.get`/`.inject`/`.getOrNull` (`Class<*>`-based, `@JvmStatic @JvmOverloads`), `Scope.get`/`.getOrNull` (the `KClass<*>`-taking overloads), `Koin.get`/`.getOrNull` (`KClass<*>`-based instance methods), `GlobalContext.startKoin`, `KoinApplication.modules`.
- **The one gap `89-ACCEPTANCE-TEMPLATE.md` §7 does not resolve, and this research's own Architecture Decision:** every public way to **register** a binding into a `Module` (`single<T>{}`/`factory<T>{}`) is itself reified — there is no non-reified public overload of either. `Module`'s own lower-level plumbing (`BeanDefinition`'s public primary constructor taking an explicit `KClass<*> primaryType`, and `Module.indexPrimaryType`/`saveMapping`, both genuinely public, not `internal`, measured via `javap -p`) *could* technically construct and register a binding by hand without ever touching a reified call — but this is Koin's own internal implementation plumbing (what `single<T>{}` compiles down to), not a documented, idiomatic public API; using it would test Kettle against Koin's internals rather than its real consumer-facing DSL, and the 89-ACCEPTANCE-TEMPLATE floor explicitly wants "the library's own real idiom."
  - **Architecture Decision (recommended):** add one small, new, plain-`kotlinc`-compiled Gradle fixture (same established pattern as `arrowGlueFixture`/`defaultBridgeFixture`/etc. — a new `sourceSets.create(...)`, `Jar` task, `*Elements` configuration, 3-spot `tasks.test` wiring) containing (a) one trivial target class (e.g. a two-property data/plain class), and (b) one top-level function that builds a `Module` via the real, reified `single<T>{}`/`module {}` DSL, inferred at a real kotlinc call site — never touching Kettle at all, because this fixture is classpath-only and never derived, exactly like every other plain-Kotlin fixture in this project. The Scala consumer-proof test then: (1) calls this fixture's plain top-level function to obtain the already-built `Module`; (2) calls the real, DERIVED `koin-core-jvm` jar's own non-reified surface — `GlobalContext.INSTANCE.startKoin { modules(theModule) }` then `KoinJavaComponent.get(TargetClass::class.java)` (or `Scope.get(KClass::class, null, null)`) — asserting on the retrieved instance's real property value; this is a genuine, value-asserted call into the real headline jar's own derivation, satisfying the floor without reimplementing Koin's own registration logic from outside. (3) Separately, attempt one direct Scala call into exactly one of the seven reified call sites above (e.g. `scope.get[Target]()` attempting to resolve the no-`KClass` overload, or attempting to reference `Module.single` directly) and pin the exact resulting `scalac`/derivation-skip message as the Known-gap evidence, mirroring Phase 90's jackson `readValue<T>` disclosure pattern exactly (Pitfall 4 of `90-RESEARCH.md`).
  - **Alternative the plan may choose instead (flagged, not mandated):** skip the new fixture entirely and use the low-level `BeanDefinition`/`Module.indexPrimaryType`/`saveMapping` path directly from Scala, accepting that this exercises Koin's internal plumbing rather than its public DSL idiom. This avoids any new Gradle wiring but is a real departure from the floor's "real idiom" wording that the plan should record explicitly as a Scope Decision if chosen, exactly as 90-RESEARCH.md recorded its own kotlinx-serialization hand-written-`KSerializer` departure.
- **Companion/module-facade floor item:** `KoinJavaComponent` (a real Kotlin `object`) satisfies this on its own, independent of which registration path is chosen.
- **Construct categories exercised:** `generics` (`KClass<*>`-typed retrieval throughout), `companion/object factory` (`KoinJavaComponent`), plus whichever of `data`/`defaultArgs` the fixture's own tiny target class happens to use (optional, since the fixture itself is never derived — only the headline jar's own construct categories count toward the scaling rule, and `KoinJavaComponent`'s `@JvmOverloads`-defaulted `qualifier`/`parameters` parameters are a genuine `defaultArgs` hit worth a dedicated assertion that omits them).
- **Underived, classpath-only siblings (cite, do not re-derive):** `stately-concurrency-jvm-2.1.0.jar`, `stately-concurrent-collections-jvm-2.1.0.jar`, `stately-strict-jvm-2.1.0.jar` — all three carry real Kotlin `@Metadata`, all are Touchlab's internal concurrency primitives Koin uses for its own thread-safe registry, irrelevant to this smoke test's own call sites (the smoke test never references `stately.*` types directly).
- **Risk:** the module-registration glue fixture, once built, must not itself be mistaken for "derived" — it sits on the Scala classpath exactly like `reflectiveTargetFixture`/`arrowGlueFixture`, compiled by plain kotlinc, never run through `DerivedJarAssembler`. Keep its package distinct from every other fixture's package per this project's established convention.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Resolving/pinning any of the 4 libraries' Maven coordinates | A new probe Configuration, a new version pin | The existing, already-wired `kotlinxCollectionsImmutableProbe`/`kotlinLoggingProbe`/`kotlinxHtmlProbe`/`koinCoreProbe` Configurations (`kettle-testkit/build.gradle.kts` lines 953-972/1084-1093/1297-1301) | Phase 89 already resolved, verified, and wired all four; re-deriving this is wasted, risk-bearing work explicitly warned against in `89-ACCEPTANCE-TEMPLATE.md`'s own header |
| A shared base class or parameterized test for the 4 libraries | An abstract `RealLibraryConsumerProofTestBase` | 4 independent flat classes, composition over `dev.kettle.testkit` utilities | `kettle-test-authoring`: flat files stay below the abstraction threshold at this scale, confirmed again by Phase 90's own choice |
| A manual Koin bean registry to sidestep the reified `single<T>{}` DSL | A hand-rolled `Map<KClass<*>, () -> Any>` service-locator substitute inside the test | Either the real `Module`/`single<T>{}` DSL via a tiny real-kotlinc glue fixture, or (if the plan prefers) Koin's own public `BeanDefinition`/`indexPrimaryType` plumbing | The whole point of this sweep is exercising the real library's own real runtime machinery; reimplementing Koin's registry tests nothing about the real library |
| Verifying kotlin-logging's name-resolution behavior by hand-parsing class names in the test | A custom "strip the Kotlin lambda suffix" helper | Just call `KotlinLogging.logger {}` / `.logger(String)` and assert on the real `KLogger.name`/behavior the library itself produces | That resolution logic **is** the headline mechanism under test |

**Key insight:** every "don't hand-roll" item above reduces to the same discipline this whole sweep milestone is built on — call the real library's real public entry points through the real derived jar, and disclose what doesn't work rather than working around it inside the test.

## Common Pitfalls

### Pitfall 1: Assuming kotlin-logging hits the REIFIED_TYPE_PARAMETER boundary because the ROADMAP calls it a "reified-inline-function boundary probe"
**What goes wrong:** writing the plan/disclosure around an expected reified refusal for `KotlinLogging.logger {}`, without first confirming against the real 8.0.4 jar.
**Why it happens:** older kotlin-logging lines (pre-oshai-fork, and some early oshai 1.x-4.x releases) really did use a reified `inline fun <reified T: Any> T.logger(): KLogger` idiom, and the ROADMAP's own phrasing ("a small, low-risk reified-inline-function boundary probe") was written from that general-domain expectation, not from re-measuring 8.0.4 specifically.
**How to avoid:** this research already measured it — the 8.0.4 public API has zero reified declarations (see §"kotlin-logging" above). The plan should still attempt the call for real and record the actual outcome, but should not pre-write a reified-refusal disclosure before running it.
**Warning signs:** a `scalac` "value logger is not a member of" error would be the only real signal of an actual boundary hit; absent that, the call should simply compile and run.

### Pitfall 2: Treating koin-core's `BeanDefinition`/`Module.indexPrimaryType` public visibility as "the real idiom"
**What goes wrong:** using `BeanDefinition`'s public constructor and `Module.indexPrimaryType`/`saveMapping` directly (because they are technically public, non-`internal` methods, confirmed via `javap -p`) as if this were Koin's documented, idiomatic registration surface, and reporting a clean FULL PASS on that basis.
**Why it happens:** these methods are not marked `internal` in the bytecode and are therefore callable from Scala with zero derivation issues — an easy, Kettle-friction-free path that superficially looks like "the real API."
**How to avoid:** Koin's own documentation and every public tutorial register bindings exclusively via `single<T>{}`/`factory<T>{}` inside a `module { }` block — that is the real idiom the floor's "library's own real idiom" wording means. If the plan uses the low-level plumbing instead (the Alternative noted in the koin-core findings above), it must say so explicitly as a recorded Scope Decision, not report it as if it were the idiomatic DSL.
**Warning signs:** a plan/evidence file that never mentions `single`/`factory`/`module {}` at all when describing how the Koin module under test was built.

### Pitfall 3: Selecting the wrong headline jar, or missing that `koinCoreProbe` carries three (not two) Touchlab `stately-*-jvm` siblings
**What goes wrong:** filtering `koinCoreProbe`'s resolved files with an assumption of only two `stately-*` siblings (the originally predicted count in `89-RESEARCH.md`, since corrected by `89-RESOLUTION-EVIDENCE.md` to three — `stately-strict-jvm` was a real, newly-measured addition), or a loose prefix match that could, in principle, pick up a wrong file.
**Why it happens:** carrying forward the pre-measurement prediction instead of the `89-RESOLUTION-EVIDENCE.md` measured reality.
**How to avoid:** filter by the exact filename `koin-core-jvm-4.2.2.jar`; when listing/counting siblings in evidence, cite all three `stately-*-jvm` jars, not two.
**Warning signs:** an evidence file naming only two Touchlab siblings.

### Pitfall 4: Forgetting kotlinx-html's `createHTML()` returns a `TagConsumer<String>`, not a `String`, until the outermost tag call finalizes it
**What goes wrong:** writing `val consumer = createHTML(); consumer.toString()` expecting HTML output, instead of chaining `createHTML().html { ... }` (whose return value — not the original `TagConsumer`'s own `toString()` — is the finalized `String`, because the outermost tag-builder extension function itself calls `consumer.finalize(): R` internally and returns that).
**Why it happens:** `TagConsumer<R>.finalize(): R` is where the actual string-building happens; calling it implicitly via the tag-builder chain is the idiom, not calling it on the bare consumer before any tag is written.
**How to avoid:** always capture the *outermost tag call's own return value* (`val htmlString: String = createHTML().html { ... }`), not the `createHTML()` receiver itself.
**Warning signs:** an assertion against an essentially-empty string.

### Pitfall 5: Forgetting that sibling jars (the three Touchlab `stately-*-jvm` jars under koin-core) are classpath-only, not Kettle-derived
**What goes wrong:** writing a Scala call site against a `stately.*` type expecting Kettle's own default-argument/top-level-function-as-package-member translation to apply.
**Why it happens:** the headline-jar-only Scope Decision means only `koin-core-jvm` itself gets Kettle's full derivation treatment.
**How to avoid:** the smoke test's own call sites should never need to reference `stately.*` types directly at all (confirmed: nothing in `KoinJavaComponent`/`Scope`/`Koin`/`GlobalContext`'s own public signatures surfaces a `stately.*` type) — if a future assertion ever does, supply every parameter explicitly and verify the real JVM signature with `javap -p` first.
**Warning signs:** a `scalac` "not enough arguments" error or a `NoSuchMethodError` naming a `$default`-suffixed method on a `stately.*` class.

## Code Examples

### kotlinx-collections-immutable's real builder-DSL surface
```kotlin
// Source: javap -p against the real kotlinx-collections-immutable-jvm-0.5.2.jar
// (measured directly, 2026-10-19 -- not training-data memory).
val base: PersistentList<Int> = persistentListOf(1, 2, 3)   // vararg, generic, zero reified
val grown: PersistentList<Int> = base.builder().apply { add(4) }.build()
// base is unchanged ([1, 2, 3]); grown == [1, 2, 3, 4]
```

### kotlin-logging's real, non-reified name-resolution mechanism
```kotlin
// Source: javap -p against kotlin-logging-jvm-8.0.4.jar's KotlinLogging/KLoggerNameResolver classes
// (measured directly -- no reified type parameter anywhere in this jar's public API).
val named = KotlinLogging.logger("kettle.wave2.named")      // plain String overload
val lambda = KotlinLogging.logger {}                         // Function0<Unit> overload --
// name resolved from the lambda's OWN compiled class, not from any reified T::class.
```

### koin-core's exact reified-vs-non-reified split
```kotlin
// Source: raw.githubusercontent.com/InsertKoinIO/koin at tag 4.2.2,
// projects/core/koin-core/src/commonMain/kotlin/org/koin/{core/component/KoinComponent.kt,
// core/scope/Scope.kt, core/module/Module.kt}, and src/jvmMain/.../java/KoinJavaComponent.kt
// (fetched directly, 2026-10-19).

// REFUSED -- inline fun <reified T> -- cannot be called from Scala, Kettle derives no member for these:
inline fun <reified T : Any> KoinComponent.get(qualifier: Qualifier? = null, noinline parameters: ParametersDefinition? = null): T
inline fun <reified T> Module.single(qualifier: Qualifier? = null, createdAtStart: Boolean = false, noinline definition: Definition<T>): KoinDefinition<T>

// WORKING -- plain fun <T>, explicit Class<*>/KClass<*> parameter, fully callable from Scala
// against the real DERIVED koin-core-jvm jar:
@JvmStatic @JvmOverloads
fun <T> KoinJavaComponent.get(clazz: Class<*>, qualifier: Qualifier? = null, parameters: ParametersDefinition? = null): T
fun <T> Scope.get(clazz: KClass<*>, qualifier: Qualifier? = null, parameters: ParametersDefinition? = null): T
```

## State of the Art

| Old approach (training-data default) | Current (confirmed 8.0.4 / 4.2.2) | When changed | Impact |
|---|---|---|---|
| kotlin-logging's canonical idiom: `inline fun <reified T: Any> T.logger(): KLogger` (an extension on the caller's own type, reified to capture `T::class.java.name`) | `KotlinLogging.logger(() -> Unit)` / `KotlinLogging.logger(name: String)` — a top-level, non-reified pair resolving the name from the lambda's own compiled class | The oshai fork's post-5.x line (exact version not independently dated by this research pass) | This wave's "reified-inline-function boundary probe" characterization is itself the stale part — the real current API very likely does not hit Kettle's boundary at all |
| Exposed-style "classic Kotlin DI" expectation that reified generics are koin-core's *only* public resolution mechanism | Every reified retrieval member (`KoinComponent.get`/`Scope.get` no-KClass overload) has a parallel, fully public, non-reified `Class<*>`/`KClass<*>`-based twin (`KoinJavaComponent.get`/`Scope.get(KClass,...)`/`Koin.get(KClass,...)`) | Present since Koin's own Java-interop design (not a recent change, but easy to miss without reading the source directly) | A real, value-asserted smoke test is achievable without ever needing to fix or work around the reified boundary for the *retrieval* half — only the *registration* half (`single<T>{}`/`factory<T>{}`) has no non-reified public twin |

**Deprecated/outdated:** none identified specific to this wave's four libraries at their pinned versions.

## Open Questions

1. **Does Scala's own type-inference make `KoinJavaComponent.get(clazz, qualifier, parameters)`'s generic `<T>` return type usable cleanly, or will the plan need an explicit `.asInstanceOf[Target]`-style cast?**
   - What we know: the JVM-level signature is `public static final <T> T get(Class<?>, Qualifier, Function0)`, an ordinary erased generic return type — Java callers rely on target-typing/explicit generic witness; Scala 3 should infer `T` from the assignment context the same way, but this has not yet been run through a real `scalac` pass.
   - What's unclear: whether Scala 3's own overload resolution across the `get(Class<?>)`/`get(Class<?>, Qualifier)`/`get(Class<?>, Qualifier, Function0)` `@JvmOverloads`-generated triple picks the right arity cleanly, or needs an explicit cast/named-argument form.
   - Recommendation: the plan's first task should run a minimal `scalac` compile of exactly this call before committing to the full smoke-test shape, per `kettle-test-authoring`'s "measure before writing RED tests" discipline.

2. **Exact Kotlin version line the `koin-core-jvm:4.2.2` tag's commonMain sources were fetched at (`projects/core/koin-core/src/commonMain/...` vs. an older `core/koin-core/src/commonMain/...` path) — confirm the GitHub tag path layout hasn't drifted between the source fetched here and the exact binary resolved by Gradle.**
   - What we know: the fetched source (tag `4.2.2`, path `projects/core/koin-core/src/commonMain/kotlin/org/koin/...`) matches every signature independently confirmed via `javap -p` against the real resolved jar (zero discrepancy found across `KoinComponent`/`Scope`/`Module`/`KoinJavaComponent`).
   - What's unclear: nothing substantive — this is recorded only for completeness since source-fetch path layout can drift across a monorepo's history and should be re-confirmed if the plan is written long after this research date.
   - Recommendation: no action needed; the cross-check already happened in this research pass.

3. **Whether the koin-core glue fixture's module-registration should also exercise `createdAtStart`/a `Qualifier` to pick up an extra `defaultArgs`/`generics` scaling-rule assertion, or whether the floor's 4 base assertions are sufficient on their own.**
   - What we know: the floor requires ≥4 value-asserted calls total; the scaling rule caps at +1 per category, 10 total.
   - What's unclear: whether the plan-checker will want koin-core's own construct-category count pushed higher given its outsized "reified-generics density" billing in the ROADMAP, even though most of that density is the EXPECTED refusal, not additional passing surface.
   - Recommendation: default to the floor (4 assertions: register+retrieve by `Class`, register+retrieve by `KClass` with an explicit qualifier, omit-default retrieval, one pinned reified-refusal) and let the plan's own checker decide if more is warranted.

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
| COMMUNITY-07 | kotlinx-collections-immutable derives, persistent builder DSL (`builder()`/`build()`/`mutate{}`) round-trips correctly on a real JVM | integration (real derivation + real `scalac` + real JVM) | `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun` | ❌ new file, no new fixture |
| COMMUNITY-08 | kotlin-logging derives, the non-reified `KotlinLogging.logger{}`/`logger(String)` name-resolution mechanism produces correct, value-asserted `KLogger` state | integration | `./gradlew :kettle-testkit:test --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun` | ❌ new file, no new fixture |
| COMMUNITY-09 | kotlinx-html derives, the `createHTML().html{body{p{...}}}` receiver-lambda DSL chain produces correctly-structured HTML | integration | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ❌ new file, no new fixture |
| COMMUNITY-10 | koin-core derives, the non-reified startup/retrieval surface (`GlobalContext.startKoin`/`KoinJavaComponent.get`/`Scope.get(KClass,...)`) retrieves a real, correctly-valued instance registered via a real-kotlinc glue module; the reified `KoinComponent.get`/`Scope.get`/`Module.single`/`.factory` family is attempted and its exact refusal is pinned | integration | `./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun` | ❌ new file + one new small plain-`kotlinc` glue fixture source set in `kettle-testkit/build.gradle.kts` |

### Sampling Rate
- **Per task commit:** the targeted `--tests "*<Lib>...*"` quick-run command for the library that task touches.
- **Per wave merge:** `./gradlew :kettle-testkit:test --rerun` (full module, catches cross-library classpath/collision issues within this wave, same as Phase 90's own practice).
- **Phase gate:** per this phase's own ROADMAP success criterion 5, a dedicated cross-library integration/collision check across this wave's four derived jars (package-namespace collision check, mirroring Phase 90's own `JsonReflectiveLibrariesCollisionTest.kt` precedent) before `/gsd:verify-work`. The milestone's one reserved full blanket gate (`./gradlew build --continue`) is NOT run per-wave — reserved for Phase 93 only.

### Wave 0 Gaps
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt` — covers COMMUNITY-07
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt` — covers COMMUNITY-08
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` — covers COMMUNITY-09
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt` — covers COMMUNITY-10
- [ ] One new, small plain-`kotlinc` glue fixture source set (e.g. `koinModuleFixture`) + `Jar` task + 3-spot `tasks.test` wiring in `kettle-testkit/build.gradle.kts`, scoped to `koin-core`'s own plan only — the only Gradle-touching change in this wave (unless the plan instead chooses the low-level `BeanDefinition` alternative, in which case this gap does not apply and should be struck in the plan, not silently dropped)
- [ ] No test framework install needed — `kettle-testkit:test` and JUnit 5 are already fully configured; the other three probes need zero Gradle changes at all.

## Recommended plan breakdown

**5 plans**, one fewer than Phase 90's 6, because no shared fixture plan is needed (only one library needs new Gradle wiring, and it fits inside that library's own plan):

1. **91-01 — kotlinx-collections-immutable**: derive + value-asserted Scala smoke test (`persistentListOf` vararg, `.builder()`/`.build()`, `.mutate{}`). Creates `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt` + `91-EVIDENCE-kotlinx-collections-immutable.md`. Touches no other files (mirrors Phase 90's 90-03/90-04/90-05 disjoint-file shape exactly).
2. **91-02 — kotlin-logging**: derive + value-asserted Scala smoke test (`KotlinLogging.logger(String)`, `KotlinLogging.logger {}`), explicitly re-confirming (not assuming) the no-reified-call-site finding above before writing the disclosure either way. Creates `KotlinLoggingRealLibraryConsumerProofTest.kt` + `91-EVIDENCE-kotlin-logging.md`.
3. **91-03 — kotlinx-html**: derive + value-asserted Scala smoke test (`createHTML().html { body { p { +"..." } } }`, one call omitting a default `classes` argument). Creates `KotlinxHtmlRealLibraryConsumerProofTest.kt` + `91-EVIDENCE-kotlinx-html.md`.
4. **91-04 — koin-core**: the one plan in this wave that touches `kettle-testkit/build.gradle.kts` (new glue fixture, per the Architecture Decision above, or the low-level alternative if the plan chooses that instead — record which). Derive + value-asserted Scala smoke test exercising the non-reified startup/retrieval surface, plus one pinned reified-refusal call site. Creates `KoinCoreRealLibraryConsumerProofTest.kt` + `91-EVIDENCE-koin-core.md` (+ the new fixture source files + the build script diff).
5. **91-05 — Closing**: cross-library collision check across this wave's four derived jars (mirroring `JsonReflectiveLibrariesCollisionTest.kt`'s exact pattern — real zip-entry/`$package`-facade overlap measurement, not just "no compile error"), a module-scoped gate run with failure attribution against the phase base, `91-GATE-EVIDENCE.md`, new Known-gap disclosure bullets in `docs/FEATURE_PARITY.md` (expected: at minimum koin-core's seven pinned reified refusals; possibly zero new gaps for the other three libraries if they land FULL PASS), and REQUIREMENTS/ROADMAP/STATE bookkeeping ticking COMMUNITY-07..10 Complete with their real measured verdicts.

Each of plans 1-4 commits to its own fully disjoint set of files (one new test file + one new evidence file each; plan 4 additionally owns the sole build-script diff), exactly matching Phase 90's own established per-library disjointness (confirmed directly from `90-02`/`90-03`/`90-04`/`90-05`'s `key-files` frontmatter — each touched zero files any sibling plan touched). This disjointness is what makes a parallel-worktree dispatch safe for plans 1-3 (91-04 should run after or in its own isolated worktree too, since its build-script change is still disjoint from the other three's test-file-only changes, but a build-script change changing shared Gradle state is worth flagging to the orchestrator explicitly as the one plan needing its own isolated worktree if any parallel dispatch is attempted).

## 429-mitigation and parallel-worktree-isolation conventions (cite, do not reinvent)

**Maven Central 429 mitigation** — confirmed reused verbatim by `89-ACCEPTANCE-TEMPLATE.md` §9 (CITE-429: CONFIRMED at `1d796477`): the concurrency group (`.github/workflows/ci.yml` lines 12-13), the per-leg 45-second stagger (line 68), and the single combined `./gradlew build ... --continue` invocation (line 141) all already cover `:kettle-testkit:test`, where every one of this wave's four new probes resolves. No new CI step or mitigation is needed for this wave — all four coordinates are already resolved once per CI run inside the existing combined invocation.

**Parallel-worktree isolation** (`kettle-gradle-build-hygiene`, "Parallel builds" — confirmed by direct read): concurrent `:module:test` runs in one working tree share `build/`, `.gradle/`, and the daemon socket, and race on JUnit result-aggregation files — an overlapping run shows up as `EOFException`/`NoSuchFileException` on a binary under `build/test-results`, not a real failure. The robust fix for any parallel dispatch of this wave's plans is **one detached worktree per agent** (`git worktree add --detach DIR BASE`); the cheaper fallback is staggering invocations or retrying ~30 seconds later. A dispatch prompt for a parallel wave must name each worktree's path or its position in the sequential run order explicitly — "retry on contention" alone is not isolation (this exact mistake recurred at Phase 88 wave 1 after Phase 84 wave 1 had already hit it once). Before dispatching into a pre-existing worktree, confirm the plan's own commit is already in that worktree's history (`git merge-base --is-ancestor <plan-commit> HEAD`), or make the executor's first step a `git merge --ff-only master` and have it stop if its own `PLAN.md` is still missing afterward — worktrees branch from whatever commit they were created on and do not see later commits to `master` automatically.

**`kettle-gsd-phase-workflow`'s own binding instruction for this milestone's phases:** "Restate the override verbatim in every planner, plan-checker, and executor prompt for those phases. Subagents do not inherit it, and a checker that meets a real engine gap must not fall back to the auto-fix convention." — this applies to every one of this wave's 5 plans, most pointedly 91-04 (koin-core), where the expected PARTIAL/refused outcome must not be treated as something to fix.

## Scope Decisions (narrow the phase to the literal ROADMAP wording — flag adjacent gaps as out of scope)

Per `kettle-gsd-phase-workflow`'s own convention of narrowing a phase to the literal requirement and recording each adjacent gap as a named Scope Decision rather than silently absorbing it:

1. **koin-core's module-registration glue fixture, if built, is itself out of scope for derivation/smoke-testing.** It exists purely as classpath-only Kotlin bytecode (exactly like `reflectiveTargetFixture`/`arrowGlueFixture`) so the reified `single<T>{}` DSL can run natively; Kettle never derives it, and no assertion should ever target it directly as "the thing under test." The library under test remains `koin-core-jvm` itself.
2. **koin-core's three Touchlab `stately-*-jvm` siblings are explicitly out of scope for independent derivation/smoke-testing this phase**, per the locked headline-jar-only Scope Decision — recorded here again so no plan mistakenly treats "koin-core's own reified-generics density" as license to also sweep its dependency's own API surface.
3. **kotlin-logging's SLF4J/Logback/JUL bridge classes (`slf4j/Slf4jExtensionsKt`, `logback/LogbackExtensionsKt`, `jul/internal/JulLoggerFactory`) are out of scope.** None of these are on the probe's own resolved classpath (confirmed zero SLF4J/Logback/JUL transitive dependency — `89-RESOLUTION-EVIDENCE.md`), so none of this bridging code is reachable or meaningful to smoke-test here; the library's own internal fallback (`DirectLoggerFactory`/`LogbackNotOnClasspath`) is what actually activates with zero backend on the classpath, and that default-backend path (not any specific backend integration) is the correct, in-scope surface.
4. **kotlinx-html's non-`stream` rendering backends (DOM-building `kotlinx.html.dom`, any JS-target-only API) are out of scope.** This wave targets only the JVM `stream`-package `createHTML`/`appendHTML` string-rendering surface, matching the headline jar's own JVM-only resolution; no DOM-backed or multiplatform-only surface is in scope.
5. **kotlinx-collections-immutable's `ImmutableCollection`/`ImmutableList`/`ImmutableMap`/`ImmutableSet` *read-only* adapter interfaces (vs. the `Persistent*` builder-DSL interfaces the ROADMAP names) are not the headline mechanism and do not need their own dedicated assertion.** The ROADMAP text names "persistent-collection builder DSLs" specifically — the plan should focus assertions on `Persistent*`/`.builder()`/`.build()`/`.mutate{}`, not on the separately-named, non-builder `Immutable*` read-only family, even though both live in the same headline jar and both are technically reachable.
6. **No attempt to reconcile or re-verify `exposed-core`'s classpath-only `kotlinx-datetime-jvm:0.7.1-0.6.x-compat` sibling, or any other Phase 90/92 concern, inside this phase.** That reconciliation is explicitly Phase 92's own decision per `89-RESOLUTION-EVIDENCE.md`'s "Flagged for later phases" section (c); nothing in this wave's four libraries touches `kotlinx-datetime` at all, so this phase has no occasion to touch it either.

## Sources

### Primary (HIGH confidence — measured directly against this repository or the real published artifact)
- `.planning/phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md` — locked candidate list, Scope Decision, floor/scaling rule, 4-way taxonomy, per-library design decisions (§7's koin-core entry point names), harness pattern, 429 mitigation, Rule-1/Rule-3 override citations.
- `.planning/phases/89-foundation-candidate-lock-harness/89-RESOLUTION-EVIDENCE.md` — exact resolved classpath per probe, denylist/`@Metadata` classification, the koin stately-sibling prediction-vs-measurement divergence (2 predicted, 3 measured).
- `kettle-testkit/build.gradle.kts` (read directly, lines 1-1311 across two passes) — exact probe Configuration declarations (953-972), dependency pins (1084-1093), `tasks.test` 3-spot wiring pattern (1151-1155, 1201-1205, 1297-1301), and every prior fixture source-set precedent.
- Direct `javap -p` measurement (2026-10-19) against the real cached jars in `~/.gradle/caches/modules-2/files-2.1/`: `kotlinx-collections-immutable-jvm-0.5.2.jar` (`ExtensionsKt`, `PersistentList`/`PersistentCollection`/`PersistentMap` and their `$Builder` nested interfaces), `kotlin-logging-jvm-8.0.4.jar` (every public class and `*Kt` facade, plus `internal/KLoggerNameResolver`), `kotlinx-html-jvm-0.12.0.jar` (`stream/StreamKt`, `TagConsumer`, `HTMLTag`, `Gen_consumer_tagsKt`), `koin-core-jvm-4.2.2.jar` (`java/KoinJavaComponent`, `core/component/KoinComponentKt`, `core/module/Module`, `core/scope/Scope`, `core/Koin`, `core/context/GlobalContext`, `core/instance/{InstanceFactory,SingleInstanceFactory}`, `core/definition/BeanDefinition`, `core/KoinApplication`).
- `github.com/InsertKoinIO/koin` at tag `4.2.2`, fetched directly (`projects/core/koin-core/src/commonMain/kotlin/org/koin/core/component/KoinComponent.kt`, `.../core/scope/Scope.kt`, `.../core/module/Module.kt`, and `src/jvmMain/kotlin/org/koin/java/KoinJavaComponent.kt`) — confirmed the exact `inline fun <reified T>` vs plain `fun <T>` split for every `get`/`getOrNull`/`inject`/`single`/`factory` declaration.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/` (Glob'd directly) — confirmed none of this wave's four consumer-proof test files exists yet.
- `.claude/skills/kettle-gsd-phase-workflow/SKILL.md` ("Sweep milestones: scope override" section) and `.claude/skills/kettle-gradle-build-hygiene/SKILL.md` ("Parallel builds" section) — read directly for the 429/worktree-isolation conventions cited above.
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-RESEARCH.md`, `90-06-SUMMARY.md`, and `90-02`..`90-05-SUMMARY.md` frontmatter (read directly) — the exact plan-breakdown, disjoint-file, and closing-plan precedent this phase's own recommended breakdown mirrors.
- `.planning/REQUIREMENTS.md` (COMMUNITY-07 through COMMUNITY-10 exact wording) and `docs/FEATURE_PARITY.md` (existing `REIFIED_TYPE_PARAMETER` general-mechanism wording, to confirm this phase's own koin-core disclosure will be a genuinely new per-library bullet, not a duplicate — mirroring how Phase 90's jackson disclosure was confirmed non-duplicate).

### Secondary (MEDIUM confidence)
- None — every substantive claim above was independently confirmed against either the real jar (`javap -p`) or the real pinned-tag source (direct fetch), not left at WebSearch-only confidence.

### Tertiary (LOW confidence — flagged for validation before the plan locks the fixture shape)
- The exact Scala 3 overload-resolution behavior across `KoinJavaComponent`'s `@JvmOverloads`-generated method triples (Open Question 1) — described from the JVM signature level only; not yet run through a real `scalac` pass.

## Metadata

**Confidence breakdown:**
- Standard stack / locked foundation: HIGH — directly re-read from Phase 89's own committed evidence files and the live `build.gradle.kts`, zero re-derivation.
- Architecture (4 per-library smoke-test shapes, koin-core's reified/non-reified split, kotlin-logging's non-reified correction): HIGH — every signature is either `javap -p`-measured against the real cached jar or fetched directly from the pinned-tag source; no claim rests on training-data memory alone. The one remaining MEDIUM-confidence slice is the full Scala-compiles-and-runs round trip, not yet executed.
- Pitfalls: HIGH — every pitfall above cites a directly-measured fact (the stately-sibling count, the kotlin-logging reified-absence finding, the `TagConsumer.finalize()` mechanics), not an assumption.

**Research date:** 2026-10-19
**Valid until:** about 2-3 weeks from this date for the Maven coordinates (per `89-ACCEPTANCE-TEMPLATE.md`'s own note (c) — re-verify every `maven-metadata.xml` `<release>` if the plan is written more than 2-3 weeks after the 2026-10-18 lock date); the koin-core reified/non-reified split and the kotlin-logging non-reified finding are structural facts of the pinned versions themselves and do not expire on the same clock.
