# Phase 132: Sweep Wave 1 — Reflection & Suspend-Heavy Cluster — Research

**Researched:** 2026-11-08
**Domain:** Real-library community-build sweep (Ktor server routing, MockK, clikt, arrow-fx-coroutines) through
Kettle's real production `DerivedJarAssembler` pipeline, confirm-or-correct against Phase 131's locked harness.
**Confidence:** HIGH for every measured fact (javap against the real jars already resolved in the local Gradle
cache, or GitHub source read at the exact release tag); MEDIUM for the one genuine judgment call this phase
must make (Ktor's own smoke-test wiring shape, see `## Open Questions`).

This document does not re-derive Phase 131's harness, candidate list, or template — it cites
`131-ACCEPTANCE-TEMPLATE.md` and `131-RESOLUTION-EVIDENCE.md` throughout and confirms, corrects, or extends
their findings with fresh measurements against the real jars.

## Standing constraints (restated, binding on every plan/executor for this phase)

- **Rule-1/Rule-3 scope override is in force.** Any real Kettle engine gap found while deriving, compiling, or
  smoke-testing any of this wave's four libraries is **not** in scope to fix inline under this project's
  standing Rule 1 ("a bug found mid-plan is in scope, fix it") or Rule 3 ("a blocking issue gets an auto-fix").
  It is disclosed as a Known gap in `docs/FEATURE_PARITY.md` and recorded in this phase's own closing evidence,
  classified by the 4-way failure taxonomy (`131-ACCEPTANCE-TEMPLATE.md` section 6). A plan-checker or executor
  meeting a real engine gap in this phase must not fall back to the standing auto-fix convention. Test-harness
  authoring (smoke-test code, Scala/Kotlin fixtures, probe wiring) is not an engine fix and stays in scope.
- NEVER invoke a `gsd-tools.cjs` WRITE subcommand.
- Commit trailer: `Co-Authored-By: Claude Sonnet 5 <noreply@anthropic.com>`.
- The working tree carries ~38-40 unrelated dirty files from other concurrent sessions (an idiomatic-cleanup
  sweep across several modules, plus an untracked `kettle-util/.../IO.kt`). Never touch, stage, or revert these.
- Single Scala leg only today (`kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`) — no
  `-PscalaTestVersion` flag anywhere in this phase's plans or CI wiring.
- No GSD phase/plan/requirement IDs in any source or test KDoc/comment a plan creates.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COMMUNITY2-02 | Ktor (`ktor-server-core-jvm`) measured end-to-end (real derive → real-scalac-compile → real-JVM smoke test via `ktor-server-test-host-jvm`'s in-process routing, single Scala leg), FULL PASS or honestly disclosed PARTIAL/BLOCKED. | `## 1. Ktor` below: confirmed routing-DSL signatures, confirmed `testApplication`/`ApplicationTestBuilder` suspend shape, confirmed combined-probe sibling union, recommended glue-fixture design with a direct-call fallback. |
| COMMUNITY2-04 | MockK (`mockk-jvm`, via `MockKDsl`'s non-reified fallback entry points) measured end-to-end, same bar. | `## 2. MockK` below: `javap -p` directly confirms the three exact `MockKDsl.INSTANCE` method signatures the template names; fresh GitHub-source read at tag `v1.14.11` classifies every public sugar wrapper's reification precisely, correcting the template's blanket "all sugar is reified" framing. |
| COMMUNITY2-06 | `clikt-jvm` (delegated-property CLI DSL) measured end-to-end, same bar. | `## 3. clikt` below: confirmed real headline/sibling filenames (re-validates 131's anomaly), confirmed `CliktCommand`/`CoreCliktCommand` constructor and `run()` shape, confirmed `ArgumentDelegate`/`OptionDelegate`'s `provideDelegate`/`getValue` protocol for a non-`by`-sugar Scala call site. |
| COMMUNITY2-08 | `arrow-fx-coroutines-jvm` (pulls `arrow-core-jvm:2.3.0`, classpath-only, not new coverage) measured end-to-end, same bar. | `## 4. arrow-fx-coroutines` below: confirmed real top-level surface (`ResourceScope`/`ParZipKt`/`ParMapKt`/`CountDownLatch`/`CyclicBarrier`/`ExitCase`), confirmed suspend-heavy shape, mapped every exercisable scaling-rule category, confirmed Kettle's existing suspend-call bridge (`Future.fromSuspend`) is the right calling convention. |
</phase_requirements>

## Summary

Phase 131's locked template and measured evidence are accurate and current — nothing below requires a
build-script change. This research's own fresh measurements (direct `javap -p` against the real jars already
resolved in the local Gradle cache, plus a GitHub source read at the exact release tags) confirm every one of
131's per-library design decisions (template section 7) and surface one real, actionable correction: MockK's
public sugar wrappers are **not** uniformly reified — only `mockk<T>()`, `spyk<T>()` (both overloads), and
`slot<T>()` are `inline fun <reified T>`; `mockkClass<T>()`, `mockkObject(vararg)`, and `mockkStatic(vararg)`
are plain `inline fun` with ordinary (non-reified) generics or no generics at all, and `every`/`coEvery`/
`verify`/`coVerify`/`verifyOrder`/`verifyAll`/`verifySequence` are not `inline` at all. This does not change the
locked plan (the template already targets `MockKDsl.INSTANCE`'s non-reified `internal*` methods directly, never
the sugar), but a plan or evidence file must not assert "every sugared entry point is a reified refusal" as a
measured fact — it is not.

The one genuine judgment call this phase must make is Ktor's own smoke-test wiring: `ktor-server-test-host-jvm`'s
`testApplication { }` is itself a top-level **suspend** function (`Function2<ApplicationTestBuilder,
Continuation<Unit>, Object>`), and every routing-handler lambda in the DSL (`get("/x") { call.respondText(...) }`)
is *also* suspend-shaped, with the handler body itself calling further suspend functions (`call.respondText`).
Kettle's existing suspend-call bridge (`Future.fromSuspend`, shipped at v2.0 COROUTINES-01) supports calling one
derived suspend function at a time from Scala by implementing a `Continuation` and completing it — it was never
exercised at this nesting depth (a suspend driver, whose body registers suspend handlers, whose bodies call more
suspend functions) in any existing sweep test. The recommendation below (mirroring the Koin/Arrow glue-fixture
precedent) is a thin, plain-Kotlin, non-suspend-surfaced glue function as the Scala entry point, with a documented
direct-call fallback if the plan prefers to prove more of the real signature chain from Scala itself.

**Primary recommendation:** Keep the per-library smoke tests exactly as the template's section 7 locks them
(MockK via `MockKDsl.INSTANCE.internal*`, clikt via `argument()`/`option()`'s `provideDelegate`/`getValue`
protocol called directly — no `by` sugar needed since that's pure Kotlin compile-time desugaring, not a runtime
feature — arrow-fx-coroutines via its real suspend/sealed/companion surface bridged through
`Future.fromSuspend`), and resolve Ktor's routing DSL via a small plain-Kotlin glue fixture (never derived, just
like `koinModuleFixture`) that exposes one ordinary, non-suspend, `fun runXxx(): String`-shaped entry point so
the Scala consumer's own call site stays a plain static-method call, while the real `ktor-server-core-jvm` jar
is still derived and the real routing/response pipeline still executes in-process.

## 1. Ktor (`ktor-server-core-jvm` + `ktor-server-test-host-jvm` support probe)

### Confirmed facts (HIGH confidence — `javap -p` against the real resolved jars)

- `io.ktor.server.routing.RoutingBuilderKt` declares the HTTP-method routing shortcuts as **extension
  functions on `Route`**, every one trailing-lambda-shaped and suspend:
  `get(Route, String, Function2<RoutingContext, Continuation<Unit>, Object>): Route`, and likewise for `post`,
  `put`, `patch`, `delete`, `head`, `options`, `query` (both a path-taking and a no-path overload each).
  `route(Route, String, Function1<Route, Unit>): Route` (path-grouping) is **not** suspend — it is a plain
  `Function1` callback, since it only builds the route tree, it does not handle a call.
- `io.ktor.server.routing.RoutingRootKt.routing(Application, Function1<Routing, Unit>): RoutingRoot` — the
  top-level `routing { }` builder on `Application` is **also plain, non-suspend** (`Function1`, not
  `Function2`/`Continuation`). Only the per-route HANDLER body (the lambda passed to `get`/`post`/etc.) is
  suspend.
- `io.ktor.server.routing.Route` is an interface; `handle(Function2<RoutingContext, Continuation<Unit>,
  Object>): Unit` is abstract and suspend-shaped.
- `io.ktor.server.testing.TestApplicationKt.testApplication(Function2<ApplicationTestBuilder,
  Continuation<Unit>, Object>): Unit` — confirmed suspend. There is no non-suspend overload in this jar.
  `TestApplication(Function1<TestApplicationBuilder, Unit>): TestApplication` (capital-T, the lower-level
  constructor-style builder) is plain/non-suspend, but does not itself start the client/server round trip the
  success criterion asks for — `testApplication { }` (lower-case) is the one locked by `COMMUNITY2-02`'s own
  wording ("real, value-asserted in-process smoke test ... via `ktor-server-test-host-jvm`").
- `ApplicationTestBuilder` (what `testApplication { }`'s receiver lambda runs against) extends
  `TestApplicationBuilder` and implements `ClientProvider`; `getClient(): HttpClient` and
  `createClient(Function1<HttpClientConfig, Unit>): HttpClient` are both **plain, non-suspend** methods. The
  actual HTTP call (`client.get("/x")`) is on `ktor-client-core`'s own `HttpClient`, which is itself suspend —
  confirmed indirectly: `ktor-client-core-jvm` is a transitive sibling of `ktorServerTestHostProbe` (already
  recorded in `131-RESOLUTION-EVIDENCE.md`'s manifest), and Ktor's client request methods are suspend
  throughout the whole library (consistent with the already-swept, narrower `ktor-client-core-jvm` touch in
  `KtorClientCoreRealLibraryConsumerProofTest.kt`, which never calls `HttpClient { }`'s zero-arg factory for an
  unrelated reason — missing engine — but never disputes the suspend shape).
- No `get`/`post`/routing shortcut lives in `ktor-server-core-jvm` outside `RoutingBuilderKt` — confirmed by a
  full class listing of `io/ktor/server/routing/*.class`; no separate "`MethodKt`" or similar file exists in
  this jar.

### Correction to 131

None. 131-RESOLUTION-EVIDENCE.md's sibling manifests for `ktorServerCoreProbe` (12 siblings) and
`ktorServerTestHostProbe` (26 siblings, including `ktor-server-core-jvm-3.6.1.jar` byte-identical to the
dedicated probe's own headline) are confirmed accurate; nothing above required re-measuring them.

### Combining the two probe classpaths

`ktorServerCoreProbe`'s own headline jar (`ktor-server-core-jvm-3.6.1.jar`) appears **identically** inside
`ktorServerTestHostProbe`'s resolved file list (confirmed in 131's own manifest, same SHA via the same Maven
coordinate/version). The smoke test must never pass this file twice into one classpath list (duplicate
classpath entries are harmless to the JVM but would double-derive if naively looped) — the pattern every
existing single-headline test already uses (`files.singleOrNull { it.fileName.toString() == exactName }`) is
sufficient: read both system properties (`kettle.ktorServerCoreJvm.files`, `kettle.ktorServerTestHostJvm.files`),
select ONE headline (`ktor-server-core-jvm-3.6.1.jar`, exact filename) from the `ktorServerCoreProbe` list only,
derive it once via `DerivedJarAssembler.assemble`, and pass **the union, de-duplicated by `Path` equality
(not just filename)**, of both lists' remaining files as classpath siblings — `ktorServerTestHostProbe`'s own
26-file list already resolves its own copy of every sibling `ktorServerCoreProbe` resolves (both are the same
Ktor 3.6.1 release line, same transitive graph), so a plain `(coreFiles + testHostFiles).distinct()` before
removing the headline is the correct, simplest recipe — no per-file version reconciliation is needed here (unlike
the `kotlinx-io-core-jvm` `0.9.1`-vs-`0.9.2` drift, which is a *different* artifact version pair recorded in 131
and does not apply to this specific union since both probes resolve `kotlinx-io-*` at the identical `0.9.1`).

### Design recommendation (the phase's one real judgment call — MEDIUM confidence)

**Recommended: thin plain-Kotlin glue fixture, mirroring the Koin precedent, never derived.**

Add a new plain-kotlinc fixture module (sibling to `koinModuleFixture`/`arrowGlueFixture` in
`kettle-testkit/build.gradle.kts`'s existing fixture-source-set pattern) containing:

```kotlin
// plain Kotlin, compiled by kotlinc only, never run through DerivedJarAssembler as a plainJar
package kettle.ktorglue

import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import kotlinx.coroutines.runBlocking

fun runRoutingSmokeTest(): String = runBlocking {
    testApplication {
        application {
            routing {
                get("/greet/{name}") {
                    call.respondText("hello, ${call.parameters["name"]}")
                }
            }
        }
        val resp = client.get("/greet/kettle")
        resp.bodyAsText()
    }
}
```

The Scala consumer's ONLY call site is a plain, zero-argument static method
(`kettle.ktorglue.KtorGlueKt.runRoutingSmokeTest(): String`) requiring no suspend/`Continuation` interop
whatsoever on the Scala side — exactly the shape `KoinCoreRealLibraryConsumerProofTest`'s
`GlobalContext.startKoin { ... }` call already proves Kettle's object/companion dispatch handles. This fixture
is classpath-only (never a `plainJar` under `DerivedJarAssembler.assemble`), same as `koinModuleFixtureJar` —
it needs no derivation because the Scala side never subclasses or pattern-matches any Kotlin type it declares;
it is purely a value producer called via ordinary JVM interop.

This design still satisfies the floor:
- **Derive (SC-L.1):** the real, unmodified `ktor-server-core-jvm-3.6.1.jar` is still passed to
  `DerivedJarAssembler.assemble` directly, exactly like every other sweep candidate — the glue fixture is a
  SEPARATE, classpath-only artifact, never a substitute for deriving the real library.
- **Construction + Calls (SC-L.2/SC-L.3):** "at least 2 representative objects... at least 2 value-asserted
  calls per object" can be satisfied with a MIX of (a) one or two simpler, direct calls into the real derived
  `ktor-server-core-jvm` facade from Scala for genuinely non-suspend members (candidates below), proving Scala
  really does call the derived library's own real members, not just the glue — plus (b) the one full
  routing-round-trip call through the glue, satisfying `COMMUNITY2-02`'s literal wording ("via
  `ktor-server-test-host-jvm`'s in-process routing").
- **Compile/Execute (SC-L.4/SC-L.5):** real `-Werror` scalac compile against the derived jar plus the
  (unmodified, plain) glue fixture jar on the classpath, real JVM execution, asserted against the real response
  body string (`"hello, kettle"`), never a bare "did not throw".

**Direct-call candidates for the non-glue half of the floor** (both plain, non-suspend, directly callable from
a Scala consumer of the derived jar, confirmed via `javap`):
- `io.ktor.http.HttpMethod` (declared in the `ktor-http-jvm` sibling, not the headline — so this is a
  classpath-reference only, not a second derivation target) has a real `Companion` object with named factory
  vals (`Get`, `Post`, ...) and a `data class`-like `value: String` — exercising it from Scala (reading
  `HttpMethod.Companion.getGet().getValue()`) is a genuine, simple, non-suspend call but touches a SIBLING jar,
  not the headline; if the plan wants every assertion to touch the headline `ktor-server-core-jvm` jar itself,
  prefer `io.ktor.server.routing.RoutingBuilderKt.route(route, "/admin", block)` (plain, non-suspend, builds a
  real sub-route and returns the real `Route` object) as the second, headline-touching, non-suspend call,
  asserting on the returned `Route`'s own `getSelector()`/`toString()`.

**Fallback if the plan prefers to prove the suspend chain directly from Scala** (higher risk, not recommended
as the primary design, but technically supported by Kettle's existing `Future.fromSuspend` bridge): write the
route handler and the `testApplication` driver as hand-built `Function2`/`Continuation` implementations in
Scala, exactly mirroring the single-suspend-call pattern `ArrowConsumerProofTest`'s `raise`/`recover`/`result`
tests already use, but nested two levels deep (driver suspends, handler suspends inside it). This has never
been exercised at this depth by any existing test; if attempted and it fails, the failure is a genuine
taxonomy-3 finding (`scalac -Werror` accepts but the JVM throws/misbehaves) worth disclosing precisely, not a
reason to fall back silently to the glue without recording why.

### Siblings and version notes (inherited from 131, not re-measured because 131 already measured them fresh)

12 siblings on `ktorServerCoreProbe`, 26 on `ktorServerTestHostProbe` (listing already in
`131-RESOLUTION-EVIDENCE.md`'s `## Per-probe resolved manifest`). `kotlin-stdlib`/`kotlin-reflect`/
`org.jetbrains:annotations` are Gradle-conflict-resolved to one uniform version (`2.5.0-Beta2`/`2.3.21`/
`23.0.0`) across both — no stdlib/reflect divergence risk within this probe pair specifically.

## 2. MockK (`mockk-jvm`)

### Confirmed facts (HIGH confidence — `javap -p` against the real `mockk-dsl-jvm-1.14.11.jar`)

```
public final class io.mockk.MockKDsl {
  public static final io.mockk.MockKDsl INSTANCE;
  private io.mockk.MockKDsl();
  public final <T> T internalMockk(java.lang.String, boolean, kotlin.reflect.KClass<?>[], boolean, kotlin.jvm.functions.Function1<? super T, kotlin.Unit>);
  public final <T> io.mockk.MockKStubScope<T, T> internalEvery(kotlin.jvm.functions.Function1<? super io.mockk.MockKMatcherScope, ? extends T>);
  public final void internalVerify(io.mockk.Ordering, boolean, int, int, int, long, kotlin.jvm.functions.Function1<? super io.mockk.MockKVerificationScope, kotlin.Unit>);
  ...
}
```

This is an EXACT, byte-for-byte match to `131-ACCEPTANCE-TEMPLATE.md` section 7's locked signatures — no
correction needed. `MockKDsl` compiles to a real Kotlin `object` (static `INSTANCE` field, private
constructor), satisfying the floor's companion/module-facade requirement directly. None of
`internalMockk`/`internalEvery`/`internalVerify` is `inline` or reified — all three are ordinary generic
instance methods on `INSTANCE`, directly callable from a derived Scala facade with zero reification concern.

Also confirmed present and plain-callable (useful if the plan wants a 2nd/3rd representative object beyond the
template's named three): `internalSlot()`, `internalStaticMockk(KClass<?>[])`,
`internalConstructorMockk(boolean, boolean)`, `internalMockkObject(Object[], boolean)`,
`internalIsMockKMock(...)` — all plain generic/non-reified instance methods on the same `INSTANCE`.

### Correction to 131 (real, actionable)

The template's design-decision prose for MockK says: *"The sugared `mockk<T>()` / `mockkClass` / `every { }` /
`verify { }` surface is expected to be refused and named precisely; which of those are `inline fun <reified T>`
must be classified from MockK's Kotlin source at the `1.14.11` tag."* Fresh GitHub source read at the exact
tag `v1.14.11` (`modules/mockk/src/commonMain/kotlin/io/mockk/MockK.kt`) classifies them precisely, and the
classification is **not** "every one of these is reified":

| Sugar wrapper | Exact declaration | Reified? | Delegates to |
|---|---|---|---|
| `mockk<T>()` | `inline fun <reified T : Any> mockk(...)` | **Yes** | `MockKDsl.internalMockk(...)` |
| `spyk<T>()` (both overloads) | `inline fun <reified T : Any> spyk(...)` | **Yes** | `MockKDsl.internalSpyk(...)` |
| `slot<T>()` | `inline fun <reified T : Any?> slot(): CapturingSlot<T>` | **Yes** | `MockKDsl.internalSlot<T>()` |
| `mockkClass<T>()` | `inline fun <T : Any> mockkClass(...)` | **No** — plain generic `T`, no `reified` | `MockKDsl.internalMockkClass(...)` |
| `mockkObject(vararg)` | `inline fun mockkObject(...)` | **No** — no generic type parameter at all | `MockKDsl.internalMockkObject(...)` |
| `mockkStatic(vararg KClass)` | `inline fun mockkStatic(vararg classes: KClass<*>)` | **No** — ordinary vararg, no generic | `MockKDsl.internalMockkStatic(...)` |
| `every { }` | `fun <T> every(stubBlock: ...): MockKStubScope<T, T>` | **No** — not even `inline` | `MockKDsl.internalEvery(stubBlock)` |
| `coEvery { }` | `fun <T> coEvery(...)` | **No** | `MockKDsl.internalCoEvery(...)` |
| `verify { }` | `fun verify(...)` | **No** | `MockKDsl.internalVerify(...)` |
| `coVerify`/`verifyOrder`/`verifyAll`/`verifySequence` | plain `fun`, no generics | **No** | corresponding `internal*` |

Only `mockk<T>()`, `spyk<T>()`, and `slot<T>()` are genuinely `inline fun <reified T>` — these three are the
real expected-refusal boundary (mirroring Koin's own reified-registration precedent). `mockkClass`,
`mockkObject`, `mockkStatic`, `every`, `coEvery`, `verify`, `coVerify`, `verifyOrder`, `verifyAll`,
`verifySequence` carry **no** reification at all; several (`every`, `verify`, ...) are not even `inline`. This
does not change the locked plan — the template already targets `MockKDsl.INSTANCE`'s own non-reified
`internal*` methods directly, bypassing every sugar wrapper regardless of its reification — but a plan or
evidence file must not assert "the whole sugar surface is a reified refusal" as a measured finding; only three
named functions are.

(Separately, note: this classification is about the PUBLIC `io.mockk` sugar in the `mockk` artifact, a module
whose own jar is never swept here — only `mockk-jvm`'s own module graph down through `mockk-dsl-jvm` is derived.
If a smoke test accidentally derives or references the sugar names at all — it should not, per the locked
design — this table is what a resulting skip/refuse entry should be checked against.)

### Environment prerequisite (JEP 451), not re-spiked here

131-RESOLUTION-EVIDENCE.md's note (c) already measured the test JVM as `openjdk 21.0.10` and recorded the
expectation that MockK's inline mock maker's Byte Buddy self-attach works on this JDK "with at most a warning."
This research did **not** re-run a live Gradle spike against `mockkProbe` (that would mutate shared build state
in a tree carrying unrelated concurrent-session WIP, and the task explicitly offers "note it as something the
plan must verify in its own Task 1" as the alternative). Confirmed via `grep` of the current
`kettle-testkit/build.gradle.kts`: **no** `-XX:+EnableDynamicAgentLoading` or `-Djdk.attach.allowAttachSelf=true`
JVM arg exists anywhere in the module's `tasks.test` block today — the plan's Task 1 should add a real,
disposable spike run (e.g. `./gradlew :kettle-testkit:test --tests
'...MockkRealLibraryConsumerProofTest' --info`) before deciding whether to add either flag, consistent with
131's own framing: this is an environment-setup concern, not a Kettle engine gap, and must not be disclosed as
one either way.

## 3. clikt (`clikt-jvm`)

### Confirmed facts (HIGH confidence — `javap -p` against the real `clikt-mordant-jvm.jar` headline + its
`clikt-jvm.jar` (= `clikt-core-jvm`) sibling, both already resolved in the local Gradle cache)

- **131's filename-swap anomaly is re-confirmed, unchanged.** The real headline file for the
  `com.github.ajalt.clikt:clikt-jvm:5.1.0` coordinate is `clikt-mordant-jvm.jar`; its own `clikt-core-jvm`
  sibling's real file is `clikt-jvm.jar`. A filename-prefix match on `"clikt-jvm"` or `"clikt"` cannot
  disambiguate these — the smoke test must select by exact filename (`"clikt-mordant-jvm.jar"` for the headline)
  or by resolved coordinate, never a `startsWith` guess.
- `com.github.ajalt.clikt.core.CliktCommand` (the real, public-facing entry point most Clikt users subclass)
  lives in the **headline** jar (`clikt-mordant-jvm.jar`), not the `clikt-core-jvm` sibling:
  ```
  public abstract class com.github.ajalt.clikt.core.CliktCommand extends com.github.ajalt.clikt.core.CoreCliktCommand {
    public com.github.ajalt.clikt.core.CliktCommand(java.lang.String);
    public com.github.ajalt.clikt.core.CliktCommand();
  }
  ```
  `CoreCliktCommand` (the `clikt-core-jvm` sibling's own abstract base) declares `public abstract void run();` —
  a Scala subclass overriding `run()` is the standard, already-proven Kettle pattern (subclassing a derived
  Kotlin abstract class and overriding an abstract member), no new engine feature implied.
- `argument()`/`option()` are **ordinary, non-reified extension functions**, directly callable from Scala with
  no sugar needed at all:
  ```
  ArgumentKt.argument(BaseCliktCommand<?>, String name, String help, Map<String,String> tags, CompletionCandidates): ProcessedArgument<String,String>
  OptionWithValuesKt.option(ParameterHolder, String[] names, String help, String metavar, boolean required=false default, String envvar, Map tags, CompletionCandidates, String valueSourceKey, boolean hidden): OptionWithValues<String,String,String>
  ```
- The delegated-property protocol is a plain, documented Kotlin interface contract — **not** compiler magic
  invisible to bytecode. `ArgumentDelegate<T>`/`OptionDelegate<T>` both extend
  `kotlin.properties.PropertyDelegateProvider` and `kotlin.properties.ReadOnlyProperty`:
  ```
  public interface ArgumentDelegate<T> extends Argument, ReadOnlyProperty<BaseCliktCommand<?>, T>,
      PropertyDelegateProvider<BaseCliktCommand<?>, ReadOnlyProperty<? super BaseCliktCommand<?>, ? extends T>> {
    T getValue();                                                   // no-arg getter
    T getValue(BaseCliktCommand<?>, KProperty<?>);                   // ReadOnlyProperty contract
    ReadOnlyProperty<BaseCliktCommand<?>, T> provideDelegate(BaseCliktCommand<?>, KProperty<?>); // registers the argument with the command
  }
  ```
  Kotlin's `val name by argument()` syntax is pure **compile-time desugaring**: it calls `provideDelegate(this,
  property)` once (registering the argument into the command's internal `_arguments` list) and stores the
  returned `ReadOnlyProperty`, then calls `.getValue(this, property)` on every property read. A Scala consumer
  can perform the exact same two calls explicitly, with a `null` `KProperty` (confirmed unused by the
  implementation's own registration logic, which only needs the `BaseCliktCommand` receiver) — no `by`-sugar
  equivalent is needed in Scala source at all.
- `CoreCliktCommandKt.parse(CoreCliktCommand, String[])` is the real parse entry point — a plain, non-suspend,
  top-level (package-facade) function, directly callable as `CoreCliktCommandKt.parse(cmd, Array("value"))`.

### Recommended smoke-test shape (no glue fixture needed — this construct is fully Scala-callable)

```scala
class MyCmd extends CliktCommand("test"):
  val nameArg: ProcessedArgument[String, String] =
    ArgumentKt.argument(this, "name", "a name", java.util.Map.of(), null)
  val nameProp = nameArg.provideDelegate(this, null)
  override def run(): Unit = ()

val cmd = new MyCmd()
CoreCliktCommandKt.parse(cmd, Array("kettle"))
val value = nameProp.getValue(cmd, null)  // "kettle"
```

This directly exercises: construction (`new MyCmd()`, a real `CliktCommand`/`CoreCliktCommand` subclass),
`argument()`'s real extension-function call, the real `ArgumentDelegate` interface's `provideDelegate`/
`getValue` protocol, and the real `parse()` entry point — all against the real, derived headline jar, with at
least 2 value-asserted calls (the parsed value, and e.g. `cmd.getCommandName()`). A second representative
object using `option()` (`OptionWithValuesKt.option(...)` → `OptionWithValues`, which extends `OptionDelegate`
with the identical `provideDelegate`/`getValue` shape) satisfies the "at least 2 representative objects"
floor item without needing a second command class — a single command with both an argument and an option
delegate, parsed once, read twice, is simplest and still meets the floor's letter (2 objects = the command
instance built via the plain constructor, AND via `option()`'s own module-facade-shaped extension function
entry point — `OptionWithValuesKt`/`ArgumentKt` are both plain Kotlin `object`-shaped package facades,
satisfying the "at least 1 via companion/object/module-facade" floor item).

### Correction to 131

None substantive. Re-confirms the filename-swap anomaly exactly as measured; adds the `provideDelegate`/
`getValue` protocol detail (not previously spelled out in the template, which only said "standard floor; the
target construct is the delegated-property CLI DSL" with no mechanism detail).

## 4. arrow-fx-coroutines (`arrow-fx-coroutines-jvm`)

### Confirmed facts (HIGH confidence — `javap -p` against the real `arrow-fx-coroutines-jvm-2.3.0.jar`)

Real top-level members (package `arrow.fx.coroutines`): `ResourceScope`/`ResourceKt` (resource DSL:
`resourceScope`, `resource`, `use`, `autoCloseable`, all suspend), `ParZipKt` (`parZip` with 2/3/4 concurrent
branches, all suspend, generic over each branch's result type), `ParMapKt` (`parMap`/`parMapNotNull`/
`parMapOrAccumulate`, all suspend, generic, Arrow-`Either`-returning for the accumulate variants), `CountDownLatch`
(plain class, `long` constructor, plain non-suspend `count()`/`countDown()`, one suspend `await()`),
`CyclicBarrier` (plain class, `(int, Function0<Unit>)` constructor, non-suspend `getCapacity()`, suspend
`await()`/`reset()`), `ExitCase` (abstract class with a real `Companion` object and three real case subclasses
`Completed`/`Cancelled`/`Failure` — a genuine sealed-shaped hierarchy with a companion/object factory point).

Mapped against the scaling rule's 9 categories:

| Category | Exercisable? | Evidence |
|---|---|---|
| sealed | Yes | `ExitCase`/`Completed`/`Cancelled`/`Failure` — abstract class + exhaustive case subclasses |
| data | Not directly in this module (data-shaped types live in the `arrow-core-jvm` sibling, already recorded as classpath-only, not re-validated) | — |
| enum | Not found in this module's own top-level surface | — |
| companion/object factory | Yes | `ExitCase.Companion` |
| generics | Yes | `parZip<A,B,C>`/`parZip<A,B,C,D>`, `parMap<A,B>` |
| suspend | Yes, heavily | `resourceScope`, `use`, `parZip`, `parMap`, `CountDownLatch.await`, `CyclicBarrier.await`/`.reset` |
| vararg | Not found in this module's own top-level surface (checked `ParZipKt`/`ParMapKt`/`ResourceKt`/`CountDownLatch`/`CyclicBarrier`/`ExitCase`; none declare a vararg parameter) | — |
| defaultArgs | Yes | `ManagedSupervisorScope$default`/`ManagedCoroutineScope$default` (default `CoroutineContext` param), `autoCloseable$default` |
| valueClass | Not found in this module itself (Arrow's `@JvmInline value class` types live in `arrow-core-jvm`, already out of scope per the template's own note that the version-delta sibling is classpath-only) | — |

5 of 9 categories (sealed, companion/object factory, generics, suspend, defaultArgs) are genuinely exercisable
from this module's own real public surface without reaching into a sibling jar — enough for a 5-assertion floor
under the scaling rule, before even counting the base SC-L.1-5 floor items.

### Suspend-call bridging (confirms, does not re-derive, the v2.0 COROUTINES-01 convention)

`kettle-runtime`'s `FutureContinuation`/`Future.fromSuspend` (in `kettle-runtime/src/main/scala/dev/kettle/
runtime/FutureContinuation.scala`) is the existing, already-shipped mechanism for calling one derived suspend
function from Scala: it implements `kotlin.coroutines.Continuation[T]`, and `Future.fromSuspend[T](call)(using
outer: CoroutineContext)` invokes the suspend call with that continuation, returning a Scala `Future[T]`. This
is a SINGLE-suspend-call bridge (one continuation, one completion) — it is the right, already-proven shape for
`CountDownLatch.await()` or `arrow.fx.coroutines.ResourceKt.resourceScope(block)` (both bottom-out in exactly one
suspend call each from the Scala side, unlike Ktor's own nested suspend-within-suspend routing handler shape).
`ArrowConsumerProofTest`'s own context-parameter `raise` test and `AllLibrariesCollisionTest`'s
`CoroutinesCombinedProbe` both already depend on `kettleRuntimeJar` being on the classpath for exactly this
reason (a derived suspend-shaped signature pickles a reference to `dev.kettle.runtime.CoroutineSuspended`,
needed by `scalac` to resolve the facade even for a call site that itself never actually suspends) — the
arrow-fx-coroutines smoke test will need the identical `kettleRuntimeJar` classpath addition.

### Correction to 131

None. The template's note ("standard floor; the `arrow-core-jvm` version delta is recorded, not re-validated")
is confirmed sufficient — this module's own real, exercisable surface (above) is large enough that the smoke
test does not need to touch the version-delta sibling at all to clear the floor.

## 5. Cross-library collision check (SC5, this wave's own 4 jars only)

`AllLibrariesCollisionTest.kt` (the existing, broader 9-library check) is the right model, narrowed to this
wave's 4 derived jars (`ktor-server-core-jvm` — or, if the glue-fixture design above is adopted, the derived
headline jar plus the never-derived glue fixture on the classpath — `mockk-jvm`, `clikt-jvm`/
`clikt-mordant-jvm.jar`, `arrow-fx-coroutines-jvm`). Reuse its exact four file-private helpers verbatim
(`artifactKey`, `dedupeByHighestVersion`, the duplicate-`.class`/`.tasty`-entry check, the shared-`$package`-
facade check), per this project's own established convention of copying these small recipes per file rather
than extracting a shared base class (confirmed convention: `AllLibrariesCollisionTest.kt`'s own KDoc states the
three prior collision tests "each define the identical four functions independently").

**Real, measured version-clash risk specific to this wave's own 4 libraries:** `kotlinx-coroutines-core-jvm`
resolves at **`1.10.2`** on `mockkProbe`'s classpath, but at **`1.11.0`** on both `ktorServerCoreProbe`'s and
`arrowFxCoroutinesProbe`'s classpaths (both facts already measured in `131-RESOLUTION-EVIDENCE.md`'s manifest;
confirmed again here, not re-measured). `clikt`'s own resolved set carries no `kotlinx-coroutines-core` at all.
`dedupeByHighestVersion` (the existing recipe) will collapse this pair to the single highest version (`1.11.0`)
for the combined classpath, exactly as it already does for the broader 9-library check's own analogous
`kotlin-reflect`/`kotlin-stdlib`/`annotations` collapses. This is the one real thing worth a dedicated printed
observation (not an assertion, mirroring `AllLibrariesCollisionTest`'s own "Observation" comment for its stdlib
collapse): MockK's own call sites in this smoke test (`internalMockk`/`internalEvery`/`internalVerify`) do not
themselves call into `kotlinx-coroutines-core` (only `internalCoEvery`/`internalCoVerify` — both out of this
phase's locked scope — do), so this version bump is very unlikely to matter at runtime for the specific calls
this phase actually makes; a failure traceable only to it would be a taxonomy-4 scope note, not a collision
finding, per the taxonomy's own category-4 definition.

`kotlin-stdlib`/`kotlin-reflect`/`org.jetbrains:annotations` are uniformly Gradle-conflict-resolved to one
version each across all of `kettle-testkit`'s probes (confirmed in 131's own raw output: every probe resolves
`kotlin-stdlib-2.5.0-Beta2.jar` regardless of each library's own, older POM-declared pin) — no divergence risk
there specific to this wave.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Deriving a real published jar | A hand-rolled metadata extractor/mapper | `DerivedJarAssembler.assemble(plainJar, classpath, workRoot, outJar)` | The real production pipeline; this is the whole point of the sweep |
| Calling one derived suspend function from Scala | A bespoke continuation shim per library | `dev.kettle.runtime.FutureContinuation` / `Future.fromSuspend` | Already shipped (v2.0 COROUTINES-01), already proven against Arrow's own suspend/context-parameter surface |
| Selecting a headline/sibling jar by name | `startsWith`/substring guesses | Exact filename match (or `ResolvedArtifactResult`/`ComponentArtifactIdentifier` moduleVersion) | clikt's and MockK's own filename collision traps are real and measured, not hypothetical |
| Cross-library namespace/version collision check | A fresh ad hoc test design | `AllLibrariesCollisionTest.kt`'s four file-private helpers, copied verbatim into a new, narrower test | Established, already-working convention this project deliberately keeps un-abstracted |

**Key insight:** every mechanism this phase needs (derivation, suspend bridging, exact-filename selection,
collision checking) already exists and is already proven elsewhere in this codebase — this phase's own job is
pure, careful reuse plus four new library-specific smoke-test bodies, not new infrastructure.

## Common Pitfalls

### Pitfall 1: Trusting a filename prefix for clikt or MockK
**What goes wrong:** `startsWith("clikt")` matches two files with no way to tell which is which; `startsWith
("mockk-jvm")` can accidentally match `mockk-dsl-jvm-*`/`mockk-core-jvm-*` if the match is not anchored to the
exact filename.
**Why it happens:** every OTHER sweep candidate this round and last round follows the normal
`artifactId-version.jar` convention, so it is easy to assume this one does too.
**How to avoid:** select by the exact measured filename (`clikt-mordant-jvm.jar`, `mockk-jvm-1.14.11.jar`)
every time, never a prefix guess.
**Warning signs:** `.singleOrNull { ... }` returning `null` (zero matches) or throwing on ambiguity (more than
one match) at test-collection time, before any derivation even starts.

### Pitfall 2: Assuming MockK's whole sugar surface is a reified refusal
**What goes wrong:** asserting "every sugared entry point (`mockk`, `mockkClass`, `every`, `verify`, ...) is
refused as `REIFIED_TYPE_PARAMETER`" as a blanket, measured fact.
**Why it happens:** the template's own prose implies this; erased bytecode alone cannot disprove it without
reading the actual Kotlin source.
**How to avoid:** this research's own `## 2. MockK` section above gives the precise per-function table — only
`mockk`, `spyk`, `slot` are reified; the rest are plain or non-reified `inline`. The locked plan bypasses all of
them anyway (targeting `internal*` directly), so this mostly matters for evidence-file wording, not test design.
**Warning signs:** an evidence file or `docs/FEATURE_PARITY.md` entry that names `every`/`verify`/`mockkClass`
as "reified, refused" without having independently re-derived and observed a real refusal entry for them.

### Pitfall 3: Writing Ktor's nested suspend routing chain by hand in Scala as the primary design
**What goes wrong:** attempting to implement `testApplication`'s suspend driver AND the route handler's own
suspend body as raw `Function2`/`Continuation` objects in Scala, nested two suspend-levels deep, as the FIRST
thing tried.
**Why it happens:** it is technically supported by the existing single-suspend-call bridge, so it looks like a
natural, "more real" extension of the precedent.
**How to avoid:** default to the thin plain-Kotlin glue fixture (`## 1. Ktor`'s recommendation above); treat the
nested-raw-suspend approach as an explicitly higher-risk fallback, attempted only if the plan specifically wants
to stress that depth, with any failure recorded as a genuine taxonomy-3 finding rather than silently abandoned.
**Warning signs:** a plan task whose very first attempt is the raw nested-suspend Scala implementation with no
glue-fixture fallback named at all.

### Pitfall 4: Double-deriving `ktor-server-core-jvm` or passing it twice on one classpath
**What goes wrong:** since `ktor-server-core-jvm-3.6.1.jar` is byte-identical whether reached via
`ktorServerCoreProbe` or as a transitive sibling of `ktorServerTestHostProbe`, a naive combination of both
probes' file lists (without de-duplication) either derives the same jar twice (wasted time, and a possible
"already attributed" code path exercised unintentionally) or puts two copies of the same file on one classpath.
**How to avoid:** `.distinct()` the combined file list by `Path` before selecting the headline and deriving.
**Warning signs:** the derivation report printing twice, or `javac`/`scalac` warning about a duplicate classpath
entry.

## Validation Architecture

### Test Framework

| Property | Value |
|---|---|
| Framework | JUnit 5 (JUnit Platform), via `kettle-testkit`'s existing `tasks.test { useJUnitPlatform() }` |
| Config file | `kettle-testkit/build.gradle.kts` (probes already added by Phase 131 plan 131-01, commit `79b96e15`; this phase adds **zero** build-script changes — new test files only, per the template's section 8) |
| Quick run command (single new test class) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.<ClassName>' --rerun --info --console=plain` |
| Full suite command | `./gradlew :kettle-testkit:test` (this module's full suite; the project-wide combined invocation is `./gradlew build --continue`, per the CI recipe in `131-ACCEPTANCE-TEMPLATE.md` section 9) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| COMMUNITY2-02 | `ktor-server-core-jvm` derives; real in-process routing round trip via `ktor-server-test-host-jvm` executes and returns the expected response body | integration (real derive + real `-Werror` compile + real JVM execution) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KtorServerCoreRealLibraryConsumerProofTest'` | ❌ Wave 0 (new file) |
| COMMUNITY2-04 | `mockk-jvm` derives; `MockKDsl.INSTANCE.internalMockk`/`internalEvery`/`internalVerify` execute and assert real mocked/verified values | integration | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.MockkRealLibraryConsumerProofTest'` | ❌ Wave 0 (new file) |
| COMMUNITY2-06 | `clikt-jvm` derives; the delegated-property `argument()`/`option()` CLI DSL parses real arguments and returns the real parsed value | integration | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.CliktRealLibraryConsumerProofTest'` | ❌ Wave 0 (new file) |
| COMMUNITY2-08 | `arrow-fx-coroutines-jvm` derives; its sealed/companion/generic/suspend/defaultArgs surface executes and returns real values | integration | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.ArrowFxCoroutinesRealLibraryConsumerProofTest'` | ❌ Wave 0 (new file) |
| (SC5, all four reqs) | Zero namespace/version collision across this wave's 4 derived jars on one shared classpath | integration | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Wave1CollisionTest'` (name illustrative — the plan names it) | ❌ Wave 0 (new file) |

### Sampling Rate

- **Per task commit:** the quick single-class run above, for the one class the task just added/changed.
- **Per wave merge:** `./gradlew :kettle-testkit:test` (full module suite — this module alone is a meaningful,
  fast-enough gate; it already contains every other sweep wave's own tests, so a regression anywhere in the
  sweep surface is caught here).
- **Phase gate:** full suite green before `/gsd:verify-work`; per the scope override, the phase's own closing
  evidence additionally requires a before/after diff showing **zero** `src/main` engine changes across every
  module (a disclosure-only round).

### Wave 0 Gaps

- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorServerCoreRealLibraryConsumerProofTest.kt` — covers COMMUNITY2-02
- [ ] A new plain-Kotlin glue fixture source set (e.g. `kettle-testkit/src/ktorGlueFixture/kotlin/kettle/ktorglue/KtorGlue.kt`), wired the same way `koinModuleFixture`/`arrowGlueFixture` already are in `kettle-testkit/build.gradle.kts` — needed only if the recommended glue design (section 1) is adopted; the plan's own Task 1 is where this is decided and (if adopted) built — note this IS a build-script change, but a NEW fixture source set addition, not an edit to an existing probe Phase 131 already locked
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MockkRealLibraryConsumerProofTest.kt` — covers COMMUNITY2-04
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CliktRealLibraryConsumerProofTest.kt` — covers COMMUNITY2-06
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowFxCoroutinesRealLibraryConsumerProofTest.kt` — covers COMMUNITY2-08
- [ ] A new, narrower collision test (e.g. `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Wave1CollisionTest.kt`), modeled on `AllLibrariesCollisionTest.kt` — covers SC5
- [ ] JEP 451 spike: a real, disposable `./gradlew :kettle-testkit:test --tests '...MockkRealLibraryConsumerProofTest'` run, to confirm whether `-XX:+EnableDynamicAgentLoading`/`-Djdk.attach.allowAttachSelf=true` must be added to `kettle-testkit/build.gradle.kts`'s `tasks.test` block — an environment-setup decision, not an engine fix, per 131's own note (c)

## Open Questions

1. **Does Ktor's routing DSL need the glue-fixture design, or can the plan prove more of it with raw Scala
   suspend interop?**
   - What we know: `testApplication { }` and every route handler are suspend; Kettle's existing suspend bridge
     handles ONE suspend call at a time from Scala, already proven on Arrow's single-level suspend surface;
     nesting (a suspend driver registering suspend handlers) has never been exercised by any existing test.
   - What's unclear: whether attempting the nested-raw-suspend approach would succeed, and if it did, whether
     it would be worth the extra plan complexity for a disclosure-only sweep phase.
   - Recommendation: default to the glue-fixture design (section 1); if the plan author wants to attempt the
     raw nested approach instead or in addition, do so as an explicitly separate, higher-risk task with its own
     named fallback to the glue, not as the only attempt.

2. **Does the JEP 451 dynamic-agent flag need adding to `kettle-testkit/build.gradle.kts`'s `tasks.test` block?**
   - What we know: 131 measured the test JVM as `openjdk 21.0.10` and expects self-attach to work "with at most
     a warning" on this JDK; no flag exists in the build script today.
   - What's unclear: whether a warning alone is acceptable for a green CI run, or whether MockK's own mock
     creation actually fails/throws without the flag on this exact JDK patch version.
   - Recommendation: the plan's own Task 1 runs a real, disposable spike (the single-class quick-run command
     above) before writing any assertion; add the flag only if the spike shows it is actually needed, and
     record either outcome (needed/not needed) in the phase's evidence, per 131's explicit instruction that this
     is an environment concern, never an engine gap.

## Sources

### Primary (HIGH confidence)

- `javap -p` against the real, already-resolved jars in the local Gradle cache (`~/.gradle/caches/modules-2`):
  `mockk-dsl-jvm-1.14.11.jar` (`io.mockk.MockKDsl`), `clikt-mordant-jvm.jar`/`clikt-jvm.jar` (`CliktCommand`,
  `CoreCliktCommand`, `ArgumentDelegate`, `OptionDelegate`, `ArgumentKt`, `OptionWithValuesKt`,
  `OptionWithValues`, `ProcessedArgumentImpl`), `arrow-fx-coroutines-jvm-2.3.0.jar` (`ResourceKt`, `ParMapKt`,
  `ParZipKt`, `CountDownLatch`, `CyclicBarrier`, `ExitCase`), `ktor-server-core-jvm-3.6.1.jar`
  (`RoutingBuilderKt`, `RoutingRootKt`, `Route`), `ktor-server-test-host-jvm-3.6.1.jar` (`TestApplicationKt`,
  `ApplicationTestBuilder`, `TestApplication`).
- `kettle-testkit/build.gradle.kts` — confirmed exact probe names, system properties, and the absence of any
  `-XX:+EnableDynamicAgentLoading`/`javaagent`/`jvmArgs` wiring today.
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` — confirmed `assemble(plainJar,
  classpath, workRoot, outJar): DerivedJar` signature and the `DerivedJar` report shape.
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` — confirmed
  `compile`/`compileAgainst`/`run`/`assertRoundTrips`/`assertRoundTripsAgainst` signatures.
- `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` — confirmed the real suspend-call
  bridging mechanism and its single-suspend-call shape.
- `.planning/phases/131-foundation-candidate-lock-harness/131-ACCEPTANCE-TEMPLATE.md` and
  `131-RESOLUTION-EVIDENCE.md` — the locked template and fresh measured evidence this research builds on.
- GitHub source at the exact release tag `v1.14.11`
  (`https://raw.githubusercontent.com/mockk/mockk/v1.14.11/modules/mockk/src/commonMain/kotlin/io/mockk/MockK.kt`)
  — confirmed the per-function reification table in `## 2. MockK`.

### Secondary (MEDIUM confidence)

- The Ktor glue-fixture design recommendation (section 1) — a judgment call informed by, but not identical to,
  the Koin/Arrow precedent; flagged explicitly as this phase's one real open design decision.

### Tertiary (LOW confidence)

- None. Every other finding in this document is either a direct `javap`/source measurement or a citation of
  131's own already-fresh (2026-11-07) measured evidence.

## Metadata

**Confidence breakdown:**
- Standard stack / library surface: HIGH — every signature quoted above is a direct `javap -p` read against
  the real jar, or a GitHub source read at the exact pinned release tag.
- Architecture (harness pattern, suspend bridging, collision-check model): HIGH — all three already exist and
  are already proven in this codebase; this phase reuses them, does not invent new mechanism.
- Pitfalls: HIGH for the filename/version pitfalls (directly measured); MEDIUM for the MockK sugar-reification
  pitfall's precise boundary (GitHub-source-confirmed, not independently re-derived from a real Kettle
  refusal).
- The Ktor design recommendation itself: MEDIUM — a judgment call, not a measured fact; the alternative is
  named and viable, just higher-risk.

**Research date:** 2026-11-08
**Valid until:** 2026-11-22 (30 days is this project's own standard for a stable-domain phase; the 9 Maven
coordinates were themselves re-checked fresh on 2026-11-07, so treat this as valid at most until the next
`maven-metadata.xml` re-check cadence 131 itself establishes — about 2-3 weeks per its own note (c)).
