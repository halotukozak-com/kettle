# consumer-showcase

`consumer-showcase/` proves the "consumer-side, one plugin line, real libraries" pitch directly, with no
producer-side step at all: a single Scala 3 [sbt](https://www.scala-sbt.org/) project, one
`addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)` line, and real, already-published, unmodified
Kotlin/Java-interop libraries pulled straight from Maven Central. Unlike
[`arrow-showcase`](../arrow-showcase/README.md) and [`feature-showcase`](../feature-showcase/README.md), there
is no `kotlin-lib` module here, no vendored source, and nothing built with `kotlinc` at all.

The original plan was FOUR real Kotlin libraries (Arrow, kotlinx-datetime, http4k, OkHttp) wired into one
real service. Trying that surfaced **five separate, real Kettle engine gaps** -- none of them this example's
bug, all of them genuine and disclosed, exactly the way [`arrow-showcase`](../arrow-showcase/README.md)'s
own "What this proves, and what it found" section treats its own findings. Only **Arrow** survived intact at
first; the REST server and client used plain JDK APIs instead, and date/time used plain `java.time`.

**All four libraries now run for real.** `EventApi`'s REST server is real
`org.http4k.core.{Request,Response}` served by `org.http4k.server.SunHttp`; `Event`'s domain date/time type is
real `kotlinx.datetime.LocalDateTime`; `HttpSection` constructs a real `okhttp3.RequestBody` for every
request. The five original engine gaps that blocked this are all fixed -- `data object` singletons, Kotlin's
JVM multi-file-class merging, `ByteArray`-typed overload poisoning and wrongly-abstract method flags, and a
corrupted derived classfile. The three route-arounds `EventApi` itself still carried were later closed too
-- real `Status` constants, a real `Response.create(...)`, and a real vararg `routes(...)` call replace the
last of the original workarounds -- and the two remaining success criteria were re-measured for real rather
than assumed fixed. Most recently, `org.http4k.lens.Path.of(...)`'s own companion-factory construction was
fixed, closing the last open half of the typed Lens API. See "What this found" below for the full detail on
what's fixed, what's now used for real, what's still residual, and why -- it's arguably the more valuable
half of this example.

## What actually runs

| Library | Coordinate | Used for |
|---|---|---|
| [Arrow](https://arrow-kt.io/) | `io.arrow-kt:arrow-core-jvm:2.2.3` | `Either` (create-request validation, two independent failure modes), `Option` (a standalone lookup demo), and `Ior` (a value that can carry a warning ALONGSIDE a result, not just instead of one). The same real, published coordinate is already exercised elsewhere in this repo's own test suite. |
| [http4k-core](https://http4k.org/) | `org.http4k:http4k-core:6.58.0.0` | The REST server, via `org.http4k.server.SunHttp` + the real `org.http4k.routing` `bind`/`routes` DSL, dispatching through a real `routes(vararg RoutingHttpHandler)` `T*` call; real `Status.OK`/`.CREATED`/`.BAD_REQUEST`/`.NOT_FOUND` named constants and a real `Response.create(...)` factory; a real, constructed, EXTRACTING `Query` typed `Lens` and a real, constructed `Path` lens extracting the `/events/{id}` segment, while `Body.auto()` stays a permanent Kotlin reified-generics boundary; see "What this found". Also a `BodyMode.Memory`/`.Stream` `data object` demo. |
| [kotlinx-datetime](https://github.com/Kotlin/kotlinx-datetime) | `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` | `Event.startsAt`/`endsAt`'s domain date/time type, exercising both the multi-file-class common and JVM parts of `LocalDateTime`/`DayOfWeek` merging into one usable Scala type, plus a real `atStartOfDayIn` default-parameter-bridge demonstration -- see "What this found" for why the literal `Clock.System.now().toLocalDateTime(zone)` shape itself stays substituted. |
| [OkHttp](https://square.github.io/okhttp/) | `com.squareup.okhttp3:okhttp-jvm:5.5.0` | Real `RequestBody` construction only -- `java.net.http.HttpClient` stays the actual request-issuing transport; see "What this found" for why. |
| `java.net.http.HttpClient` (JDK) | -- | The REST client's actual transport, paired with real OkHttp `RequestBody` construction for every request body it sends. |

`Main.scala` wires Arrow into a real (if small) in-memory event-scheduling service, not a single throwaway
call: `EventValidation` returns real `Either`s with two independent failure modes, `EventStore` keeps real
mutable state across requests, `EventStatusLogic` computes Upcoming/Ongoing/Past by comparing real
`kotlinx.datetime.LocalDateTime` values, and `EventApi` exposes it as five real routes (including `?status=`
query-string filtering and `/events/{id}` path extraction, both via real extracting `Lens`es) over a real
http4k server. The client exercise (`HttpSection`) makes eight real HTTP requests against the running
server: a health check, two intentionally-invalid creates (each hitting a different validation failure, each
getting a real `400`), two valid creates, an unfiltered list, a filtered list, a lookup by id, and a `404`
on a missing id -- constructing a real `okhttp3.RequestBody` (and printing its previously-broken methods'
now-correct values) before every `POST`.

## Run it

```bash
cd examples/consumer-showcase
./run.sh
```

Requires a JDK (21 recommended) and `sbt` on `PATH`. No Kotlin toolchain is invoked anywhere in this
example. `run.sh` does exactly three things:

1. `./gradlew publishAllPublicationsToKettleTestRepoRepository` at the repo root — publishes Kettle's own
   modules to `build/kettle-test-repo`.
2. `(cd kettle-sbt-plugin && sbt publish)` — publishes the sbt plugin itself into the same repo, so this
   project's `project/plugins.sbt` can resolve `addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)`.
3. `sbt run` — resolves Arrow/http4k/kotlinx-datetime/OkHttp from Maven Central, substitutes Kettle-derived
   jars on both the `Compile` and `Runtime` classpaths via the one plugin line, compiles `Main.scala` with a
   real `scalac`, and runs it on a real forked JVM.

Run the other Scala 3 matrix leg with `SCALA_VERSION=3.9.0 ./run.sh` (or `./verify.sh`) -- this switches the
Scala version for that one invocation only, via sbt's own `++`, leaving `build.sbt`'s pinned LTS default
(3.3.8) byte-unchanged.

`./verify.sh` runs `./run.sh` and greps the captured output for every proof fragment shown below, plus a
negative gate asserting none of `NoSuchMethodError`/`IncompatibleClassChangeError`/`VerifyError`/
`LensFailure` appears anywhere in a green run.

Expected output (abridged):

```
=== Arrow (real arrow-core-jvm): Either, Option, Ior ===
Either: parsePositive(42)=Right(42), parsePositive(-7)=Left(negative: -7), Right(99).swap()=Left(99) | ...
=== date/time (real org.jetbrains.kotlinx:kotlinx-datetime-jvm) ===
now in Europe/Warsaw -> ... | merge proof: 2024-01-01T00:00|2024-01-01T00:00 | DayOfWeek proof: MONDAY | clock path proof: 2024-01-01T00:00:00Z
=== data object proof (BodyMode.Memory/.Stream via real http4k-core) ===
memory|stream
=== Event service: Arrow-validated REST API (real http4k SunHttp server + plain JDK HttpClient) ===
routing DSL proof: EventApi's router class = org.http4k.routing.RoutingHttpHandler
Status proof: OK=200 OK | CREATED=201 | NOT_FOUND=404
vararg routes proof: 4
lens proof: query
path lens proof: path/id
GET  /health                      -> 200 OK
okhttp3.RequestBody proof (ByteArray overload + previously-abstract methods) -> cl=75 duplex=false oneShot=false
POST /events (blank name)         -> 400 {"error":"name must not be blank"}
POST /events (endsAt<startsAt)    -> 400 {"error":"startsAt must be before endsAt"}
POST /events (valid)              -> 201 {"id":1,"name":"Kettle demo",...,"status":"Past"}
GET  /events?status=Upcoming      -> 200 [...]
GET  /events/1                    -> 200 {"id":1,...}
GET  /events/9999                 -> 404 {"error":"no event with id 9999"}
Done -- all four libraries above are real, unmodified jars straight from Maven Central, ...
```

## What this found

Building this example against real http4k/kotlinx-datetime/OkHttp originally surfaced **five real, measured
Kettle engine gaps** — none a code bug in this example, all confirmed by real subprocess builds and real
classfile inspection, none hidden. **All five were fixed**: the fifth (a genuinely corrupted derived
classfile) immediately surfaced a SEPARATE finding one step further down the same reachable closure — a
TASTY-tag confusion family — which itself was fixed too. Fixing that in turn surfaced its own residual
findings, several of which were later closed — this rewrite swapped `EventApi`'s remaining route-arounds for
the real APIs those fixes unblocked, and re-measured (rather than assumed) the two success criteria whose
literal shape stayed genuinely blocked at the time. Most recently, the `Path` lens's own companion-factory
construction was fixed too, closing the last open half of the typed Lens API. This section documents what's
fixed-and-now-used, what remains residual and why, and states plainly where a claim is still blocked, per
real measurement -- never over-claimed.

### Fixed

- **`data object` (a zero-constructor-parameter Kotlin singleton).** Kettle's own validation used to
  hard-code `require(!isData || primaryConstructorParams.isNotEmpty())`, correct for an ordinary
  `data class` but wrong for a `data object` legitimately having zero params — aborting derivation of the
  ENTIRE jar the moment one was present anywhere in it (found via real `org.http4k.core.BodyMode$Memory`).
  Exercised here at runtime by `BodyModeDemo`: the exact `BodyMode.Memory`/`.Stream` pattern match prints
  `memory|stream`.
- **Kotlin's JVM multi-file-class merging.** Every kotlinx-datetime-jvm type with both a common-source
  declaration and a JVM-specific one (`LocalDate`, `LocalDateTime`, `DayOfWeek`, ...) used to derive into TWO
  separate classfile facades sharing the same top-level Scala name, both claiming the same name and killing
  the whole jar's derivation. Exercised here at runtime by `DateTimeSection`: the common-part 7-`Int` factory
  and the JVM-part `java.time.Month` factory both resolve to the SAME merged `LocalDateTime`
  (`2024-01-01T00:00|2024-01-01T00:00`), and the proven `DayOfWeek(1)` factory form prints `MONDAY`.
- **A `kotlin.ByteArray`-typed parameter poisoning overload resolution for the whole method name.**
  `okhttp3.RequestBody`'s companion has a dozen-plus `create(...)` overloads, several taking `byte[]`; one
  unresolvable `kotlin.type.ByteArray` reference used to fail EVERY call to `create`, regardless of which
  overload was wanted. Exercised here at runtime by `HttpSection`: every `POST` constructs a real
  `okhttp3.RequestBody` via `RequestBody.create(null, jsonBody)`.
- **Concrete methods with real default bodies wrongly marked abstract.**
  `RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()` are ordinary open methods with real default
  bodies (confirmed via `javap`; none abstract in the real class), but used to derive as abstract, forcing
  any subclass to needlessly reimplement them. Exercised here at runtime by the same `HttpSection` call: the
  printed `okhttp3.RequestBody proof` line calls all three and prints their (correct, non-broken) values.
- **A TASTY-tag confusion family (`scala.MatchError: 162`, TASTY tag `APPLIEDtpt`).** A real, pre-existing
  dotc-unpickling defect: real dotc's own SEMANTIC type reader (`readType()`) has a case for TASTY tag
  `APPLIEDtype` (161) and none for `APPLIEDtpt` (162) — Kettle's pickler always wrote 162 for an applied type
  at several genuinely-semantic-reader positions. Fixed by threading a `semantic: Boolean` flag through
  `Scala3TreePickler`'s `typeRef`/`appliedType` family, flipped `true` at all four real call sites
  (`identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s applied branch, and
  `classParentApply` — a class's own superclass constructor-call applied type). Re-confirmed fixed with real
  rung-3 (derive → real scalac → real JVM execution) evidence for `okhttp3.Handshake`, `okhttp3.MediaType`,
  and `org.http4k.routing.RoutingHttpHandler`. This is exactly what unblocked the real http4k `bind`/`routes`
  routing DSL `EventApi` uses below.

  **This did NOT mean the whole http4k surface worked yet -- three things it did not cover, all revisited
  below:**
  - http4k's own typed **Lens** API (`Query.string().required(...)`, `Path.of(...)`, `Body.auto()`) stayed
    blocked by a SEPARATE, unrelated `org.http4k.lens.*` emission bug (`owner = null` threading). This was
    fixed in two steps: the construction/injection/introspection half first, then the `Path` lens's own
    construction -- see "Fixed and now actually used" below for the real, now-measured outcome across
    `Query`/`Path`/`Body.auto()`.
  - http4k's own catch-all wildcard-matching route type (`org.http4k.core.Wildcard`) compiles but still
    fails at real JVM EXECUTION with a separate, still-open bug: real measurement shows an
    `org.opentest4j.AssertionFailedError` on the value's own stale-default `Object.toString()`
    (`org.http4k.core.Wildcard$@...` instead of the real Kotlin `data object` singleton's own `"Wildcard"`
    string). Still residual -- see below.
  - `class Sorter<T : Comparable<T>>`-shaped self-referencing class-level f-bounds were blocked: the tag fix
    converted the old `scala.MatchError: 162` into a different, previously-masked real dotc `[E046] Cyclic
    Error` ("Cyclic reference while unpickling definition") — the class-level bound's own self-referencing
    type parameter needed a `TYPEREFsymbol`+prefix writer the pickler didn't have yet. **Since fixed** -- see
    "Still residual" below for the current status.

- **A genuinely corrupted derived classfile.** Merely referencing `okhttp3.OkHttpClient` (via its `Builder`,
  which transitively touched `WebSocketListener`) used to fail with a real `scalac` classfile-reader crash
  (`class file okhttp3/WebSocketListener.class is broken`, `ArrayIndexOutOfBoundsException`) — genuine
  bytecode corruption in the derived jar, not a Kettle-level refusal. Fixing it immediately surfaced the
  TASTY-tag confusion family described above, one step further down the same reachable closure.

### Fixed and now actually used

`EventApi`'s own three original route-arounds are fully closed and swapped for the real API; two further
success criteria were re-measured for real, and each had a genuinely mixed outcome at the time -- stated
plainly below rather than force-passed. Every proof fragment named here is a literal `check` line in
`verify.sh`.

- **Real named `Status` constants.** http4k-core's `Status.OK`/`.CREATED`/`.BAD_REQUEST`/`.NOT_FOUND` are
  `@JvmField`-hoisted PUBLIC STATIC FIELDS on the `Status` class, with no corresponding companion getter;
  these could previously only be reached through `Status`'s own code-to-status conversion factory,
  `fromCode(Int)`. The field-backed accessor fix makes the real named constants directly referenceable;
  `EventApi` now builds every one of its four `Status` values from them. Fragment: `Status proof: OK=200`.
- **Real `Response.create(...)`.** Neither the bare `Response(status, version)` invoke-sugar nor the
  `.create(...)`/`Companion.create(...)` companion factory was usable before; every JSON response was
  instead built via a concrete, unrelated response implementation's own case-class `apply`. Both forms are
  now proven (`Http4kConsumerProofTest.kt:872-880`); `EventApi.jsonResponse` now calls the real
  `Response.create(status, "HTTP/1.1")` factory. Proven by the real round-trip status codes:
  `POST /events (valid)              -> 201`.
- **Real `routes(vararg ...)` `T*` dispatch.** Both of `org.http4k.routing`'s vararg `routes` overloads take
  a `kotlin.Array<T>` parameter, which direct `T*` syntax could not call at all before; `EventApi` routed
  around it via `HttpKt`'s third, fully qualified, non-vararg `routes(java.util.List<RoutingHttpHandler>)`
  overload. The generic-array vararg gap is now closed (`@targetName`-based JVM-name disambiguation); the
  router is built via a real `routes(h1, h2, h3, h4)` Scala `T*` call. Fragment: `vararg routes proof: 4`
  (`router.getRoutes().size()` -- an observable only a correctly Seq-to-array-bridged, correctly-dispatched
  vararg call can produce).
- **The java.time bridge -- measured PARTIAL.** `Clock.System.now().toLocalDateTime(zone)` was named
  literally as the shape to reach. Real measurement found that call still blocked: `toLocalDateTime` is
  declared as an independent top-level definition in BOTH `kotlinx/datetime/TimeZoneKt$package` and
  `kotlinx/datetime/LocalDateTimeKt$package`, so an unqualified reference to it hits a real, still-open dotc
  cross-facade top-level-name collision -- pre-existing, unrelated to the default-parameter-bridge fix
  itself. `DateTimeSection.nowKx()`/`.parseKx(...)` keep their `java.time` bridge as an honest, disclosed
  substitution rather than force the blocked call. What the default-parameter-bridge fix actually enabled is
  demonstrated separately and for real by `DateTimeSection.describeClockPath()`: a fixed-input round trip
  through the already-proven `atStartOfDayIn` reduced-arity `$default`-bridged call, with NO
  `OverloadMarker` argument construction. Fragment: `clock path proof: 2024-01-01T00:00:00Z`.
- **The typed `Lens` API -- Query and Path are both real now; `Body.auto()` remains the one permanent
  boundary.** The `org.http4k.lens` package could not be touched at all at first: the derived `Query$` module
  facade carried `java.lang.Object` as its `super_class`, so `Query.string()` threw `VerifyError` on a real
  JVM, and `EventApi` routed around it entirely with `Request.query(String)`/`routing`'s own lens-free
  `path(String)` extension.
  - **Query lens -- real and used.** The facade-supertype fix makes `Query.string()` genuinely constructible;
    the READ (extraction) direction was then separately measured and found fully GREEN: `statusLens.extract
    (req)` on an `optional(...)`-built lens returns the present value or real `null` when absent, exactly the
    semantic `Option(req.query("status"))` used to provide. `EventApi.statusLens` is now a real, constructed,
    extracting `Query` `Lens`; the `?status=` filter reads through it. Fragment: `lens proof: query`
    (`statusLens.meta.location`, the idiomatic property spelling -- `lens.getMeta().getLocation()` does NOT
    resolve, per `Http4kConsumerProofTest.kt:585-626`).
  - **Path lens -- fixed.** `org.http4k.lens.Path.of("id", "", ...)`'s own CONSTRUCTION used to throw
    `java.lang.NoSuchMethodError: 'org.http4k.lens.BiDiPathLens org.http4k.lens.Path$.of(...)'` at real JVM
    execution. The measured root cause: the derived `Path$` facade fell back to plain `java.lang.Object`
    because `BiDiPathLensSpec`'s only constructor needs a `LensSet` argument that real http4k exposes
    through no getter or `access$` bridge at all -- the same module-facade supertype mechanism already fixed
    for `Query$`, just a new case within it. The fix: the derived facade now really extends
    `BiDiPathLensSpec`, sourcing that one constructor argument from the real singleton's own private field,
    read reflectively, never fabricated. `EventApi.idLens` is now a real, constructed, object-level `val`,
    and the `/events/{id}` route extracts the segment through it. Fragment: `path lens proof: path/id`.
    Regression test: `Http4kConsumerProofTest`'s `` `the derived http4k Path facade really extends
    BiDiPathLensSpec and Path of executes on a real JVM` `` test.
  - **`Body.auto()` -- permanently out of scope, a Kotlin language boundary, not a Kettle gap.**
    `Body.auto()` does not exist as a callable member on the derived facade at all. It is declared
    `inline fun <reified T>` on `org.http4k.format.Jackson`, in the separate `http4k-format-jackson` artifact
    (not `http4k-core`); Kettle's own existing mapper refusal (`KotlinToScala3Mapper.kt`'s
    `KFunctionDecl.map`, `UnsupportedConstruct.REIFIED_TYPE_PARAMETER`, see
    [`../../docs/FEATURE_PARITY.md`](../../docs/FEATURE_PARITY.md)) excludes any function carrying a
    `reified` type parameter BEFORE any other mapping step, so `auto` never becomes a callable Scala member
    -- a compile-time exclusion, the same permanent Kotlin inline/reified language boundary as `suspend fun`
    is for a non-coroutine caller, not a Kettle engine gap. The documented non-inline alternative,
    `Jackson.json(Body.Companion, ...)`, now WORKS: the crash was a missing declaration of the Kotlin
    companion's own class on the Kettle-derived owner (`WsMessage`/`Body`), amplified by dotc completing
    every same-named `json` overload once any one of them is referenced -- the SHARED amplifier with the
    `okio.ByteString` case documented in `build.sbt` is real, but the broken reference underneath it was
    different (a correctly-shaped owner-qualified `Owner.Companion` reference the derived owner never
    declared, not an unmapped `kotlin.ByteArray` builtin). Regression tests:
    `JsonCompletionConsumerProofTest` (3 real-http4k-format-jackson tests) and `CompanionFixtureTest`'s
    Witness test. This showcase still does not adopt `http4k-format-jackson` as a dependency, though: doing
    so transitively resolves `http4k-realtime-core`, and deriving both jars together trips a DIFFERENT,
    newly-measured engine gap -- scalac refuses with "Toplevel definition bind is defined in ...
    Bind$package.class and also in ... Poly$package.class" because Kettle emits one package object per
    derived jar, and two separately-derived jars both contributing members to the same Scala package
    (`org.http4k.routing`, `org.http4k.server`) collide. `handleCreate` keeps using `Json.field(...)` regex
    extraction.

### Still residual (not fixed, navigated around, or permanently out of scope)

- **`okio.ByteString implements Comparable<ByteString>`** (an applied-type interface in a class's own PARENT
  position, reached merely by RESOLVING — never subclassing or naming — any overload of the real
  `okhttp3.RequestBody.Companion.create(...)` cluster). This is the SAME `identTpt` applied-parent mechanism
  already fixed for `Handshake`/`MediaType`/`Wildcard`'s own compile half, so it is EXPECTED fixed by the
  same mechanism — but it has never been re-measured for real. `build.sbt` keeps its hidden `OkioReal` Ivy
  configuration regardless, unchanged.
- **`java.net.http.HttpClient` stays the REST client's actual transport**, not `OkHttpClient`. Constructing a
  real `OkHttpClient` (via its `Builder().build()`'s reachable closure) used to hit the TASTY-tag confusion
  family reading `okhttp3.Handshake` -- now fixed -- but swapping the actual transport was an explicit,
  separate scope decision (transport-vs-body-construction split), not one of this example's own named gaps,
  and has not been revisited since.
- **http4k's own catch-all wildcard-matching route type (`org.http4k.core.Wildcard`) still fails at real JVM
  execution** with its own separate, still-open bug (an `org.opentest4j.AssertionFailedError` on the value's
  own stale-default `Object.toString()` instead of the real Kotlin `data object` singleton's own `"Wildcard"`
  string) -- see the "Fixed" section above for the full detail.
- **`class Sorter<T : Comparable<T>>`-shaped self-referencing class-level f-bounds** -- RESOLVED via a
  `TYPEREFsymbol`+prefix writer in `Scala3TreePickler`; the dotc `[E046]` Cyclic Error described above no
  longer reproduces (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassLevelFBoundShapeAcceptanceTest.kt`).
- **`RoutingHandler<R,F,Self>.invoke(Request): R`'s own class-level generic return type** trips a real,
  separate, still-open `IncompatibleClassChangeError` when a member is chained directly off its raw result.
  `EventApi`'s own call site does NOT trip it -- `router.invoke(req)`'s result is bound to a typed
  `Request => Response` value, never chained directly -- but this remains a real, unfixed engine gap
  navigated around, not closed.
- **Two cross-facade kotlinx-datetime findings.** (a) Two separate, unrelated Kotlin files/facades each
  independently declaring a top-level function/val with the same simple name (e.g.
  `UtcOffsetKt`/`UtcOffsetJvmKt`, `LocalDateTimeKt`/`TimeZoneKt`) collide once Kettle emits each as its own
  Scala `$package` object — a DIFFERENT, broader shape than the `@JvmMultifileClass` merging fix above; this
  is the SAME collision the java.time bridge finding hits on `toLocalDateTime` specifically. (b) Kotlin's
  internal `$default`/`OverloadMarker` default-parameter bridge (e.g.
  `TimeZoneKt.atStartOfDayIn`/`toInstant`/`localDateTimeToInstant`) derives a signature requiring an
  internal, name-mangled sentinel value no external caller can construct at full arity --
  `describeClockPath()` above calls it at REDUCED arity specifically to avoid needing one.
- The java.time bridge's own literal `Clock.System.now().toLocalDateTime(zone)` shape and the `Body.auto()`
  sub-claim -- both described in full above, repeated here only as pointers so this section is a complete
  residual inventory: the substitution is `nowKx()`/`describeClockPath()`; `Body.auto()`'s permanent
  reified-generics exclusion is unchanged -- the `Path` lens was the only still-open item in the Lens API,
  and it is now fixed (see above).

None of this is hidden: `build.sbt` and `Main.scala` both comment, at the exact place each residual
constraint would otherwise bite, exactly which finding it is and why the real, working alternative is used
instead.

### Rebuilding after a Kettle change

```bash
rm -rf target project/target
./run.sh
```
