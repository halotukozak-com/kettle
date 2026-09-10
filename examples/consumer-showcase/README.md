# consumer-showcase

`consumer-showcase/` proves the "consumer-side, one plugin line, real libraries" pitch directly, with no
producer-side step at all: a single Scala 3 [sbt](https://www.scala-sbt.org/) project, one
`addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)` line, and real, already-published, unmodified
Kotlin/Java-interop libraries pulled straight from Maven Central. Unlike
[`arrow-showcase`](../arrow-showcase/README.md) and [`feature-showcase`](../feature-showcase/README.md), there
is no `kotlin-lib` module here, no vendored source, and nothing built with `kotlinc` at all.

The original plan (v1.3) was FOUR real Kotlin libraries (Arrow, kotlinx-datetime, http4k, OkHttp) wired into
one real service. Trying that surfaced **five separate, real Kettle engine gaps** -- none of them this
example's bug, all of them genuine and disclosed, exactly the way
[`arrow-showcase`](../arrow-showcase/README.md)'s own "What this proves, and what it found" section treats
its own findings. Only **Arrow** survived intact at the time; the REST server and client used plain JDK APIs
instead, and date/time used plain `java.time`.

**All four libraries now run for real (v1.4)**: `EventApi`'s REST server is real
`org.http4k.core.{Request,Response}` served by `org.http4k.server.SunHttp`; `Event`'s domain date/time type is
real `kotlinx.datetime.LocalDateTime`; `HttpSection` constructs a real `okhttp3.RequestBody` for every
request. The five original engine gaps that blocked this in v1.3 are all fixed -- `data object` singletons
(Phase 31), Kotlin's JVM multi-file-class merging (Phase 33), `ByteArray`-typed overload poisoning and
wrongly-abstract method flags (both Phase 32), and a corrupted derived classfile (Phase 30). See "What this
found" below for the full detail on what's fixed, what's still residual, and why -- it's arguably the more
valuable half of this example.

## What actually runs

| Library | Coordinate | Used for |
|---|---|---|
| [Arrow](https://arrow-kt.io/) | `io.arrow-kt:arrow-core-jvm:2.2.3` | `Either` (create-request validation, two independent failure modes), `Option` (a standalone lookup demo), and `Ior` (a value that can carry a warning ALONGSIDE a result, not just instead of one). The same real, published coordinate `SBT-04`/`MILL-03`/`CVALID-01` already measure inside this repo's own test suite. |
| [http4k-core](https://http4k.org/) | `org.http4k:http4k-core:6.58.0.0` | The REST server, via `org.http4k.server.SunHttp` + a hand-rolled `Request`/`Method` dispatcher (not http4k's own `routing`/`lens` DSL -- see "What this found"), and a `BodyMode.Memory`/`.Stream` `data object` demo. |
| [kotlinx-datetime](https://github.com/Kotlin/kotlinx-datetime) | `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` | `Event.startsAt`/`endsAt`'s domain date/time type, exercising both the multi-file-class common and JVM parts of `LocalDateTime`/`DayOfWeek` merging into one usable Scala type. |
| [OkHttp](https://square.github.io/okhttp/) | `com.squareup.okhttp3:okhttp-jvm:5.5.0` | Real `RequestBody` construction only -- `java.net.http.HttpClient` stays the actual request-issuing transport; see "What this found" for why. |
| `java.net.http.HttpClient` (JDK) | -- | The REST client's actual transport, paired with real OkHttp `RequestBody` construction for every request body it sends. |

`Main.scala` wires Arrow into a real (if small) in-memory event-scheduling service, not a single throwaway
call: `EventValidation` returns real `Either`s with two independent failure modes, `EventStore` keeps real
mutable state across requests, `EventStatusLogic` computes Upcoming/Ongoing/Past by comparing real
`kotlinx.datetime.LocalDateTime` values, and `EventApi` exposes it as five real routes (including `?status=`
query-string filtering) over a real http4k server. The client exercise (`HttpSection`) makes eight real HTTP
requests against the running server: a health check, two intentionally-invalid creates (each hitting a
different validation failure, each getting a real `400`), two valid creates, an unfiltered list, a filtered
list, a lookup by id, and a `404` on a missing id -- constructing a real `okhttp3.RequestBody` (and printing
its previously-broken methods' now-correct values) before every `POST`.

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

Expected output (abridged; real captured transcript in
`.planning/phases/34-milestone-acceptance/evidence/34-03-run-sh-okhttp.txt`):

```
=== Arrow (real arrow-core-jvm): Either, Option, Ior ===
Either: parsePositive(42)=Right(42), parsePositive(-7)=Left(negative: -7), Right(99).swap()=Left(99) | ...
=== date/time (real org.jetbrains.kotlinx:kotlinx-datetime-jvm) ===
now in Europe/Warsaw -> ... | merge proof: 2024-01-01T00:00|2024-01-01T00:00 | DayOfWeek proof: MONDAY
=== data object proof (BodyMode.Memory/.Stream via real http4k-core) ===
memory|stream
=== Event service: Arrow-validated REST API (real http4k SunHttp server + plain JDK HttpClient) ===
GET  /health                      -> 200 OK
okhttp3.RequestBody proof (ByteArray overload + previously-abstract methods) -> cl=75 duplex=false oneShot=false
POST /events (blank name)         -> 400 {"error":"name must not be blank"}
POST /events (endsAt<startsAt)    -> 400 {"error":"startsAt must be before endsAt"}
POST /events (valid)              -> 201 {"id":1,"name":"Kettle demo",...,"status":"Upcoming"}
GET  /events?status=Upcoming      -> 200 [...]
GET  /events/9999                 -> 404 {"error":"no event with id 9999"}
Done -- all four libraries above are real, unmodified jars straight from Maven Central, ...
```

## What this found

Building this example against real http4k/kotlinx-datetime/OkHttp originally surfaced **five real, measured
Kettle engine gaps** (v1.3) — none a code bug in this example, all confirmed by real subprocess builds and
real classfile inspection, none hidden. **Four of the five are now fixed (v1.4, Phases 30-33)**; this section
documents both what's fixed and where, and the residual constraints this rewrite navigates around rather
than hits. Full technical detail for the residual items lives in
[`.planning/research/post-v1.4-candidates.md`](../../.planning/research/post-v1.4-candidates.md) and
[`.planning/research/unsupported-construct-triage.md`](../../.planning/research/unsupported-construct-triage.md)
— cited by name below rather than re-derived here.

### Fixed (v1.4)

- **`data object` (a zero-constructor-parameter Kotlin singleton) — DATAOBJ-01/02, Phase 31.** Kettle's own
  validation used to hard-code `require(!isData || primaryConstructorParams.isNotEmpty())`, correct for an
  ordinary `data class` but wrong for a `data object` legitimately having zero params — aborting derivation
  of the ENTIRE jar the moment one was present anywhere in it (found via real `org.http4k.core.BodyMode$Memory`).
  Exercised here at runtime by `BodyModeDemo`: the exact `BodyMode.Memory`/`.Stream` pattern match prints
  `memory|stream`.
- **Kotlin's JVM multi-file-class merging — MULTIFILE-01/02, Phase 33.** Every kotlinx-datetime-jvm type with
  both a common-source declaration and a JVM-specific one (`LocalDate`, `LocalDateTime`, `DayOfWeek`, ...)
  used to derive into TWO separate classfile facades sharing the same top-level Scala name, both claiming the
  same name and killing the whole jar's derivation. Exercised here at runtime by `DateTimeSection`: the
  common-part 7-`Int` factory and the JVM-part `java.time.Month` factory both resolve to the SAME merged
  `LocalDateTime` (`2024-01-01T00:00|2024-01-01T00:00`), and the proven `DayOfWeek(1)` factory form prints
  `MONDAY`.
- **A `kotlin.ByteArray`-typed parameter poisoning overload resolution for the whole method name —
  BYTEARRAY-01/02, Phase 32.** `okhttp3.RequestBody`'s companion has a dozen-plus `create(...)` overloads,
  several taking `byte[]`; one unresolvable `kotlin.type.ByteArray` reference used to fail EVERY call to
  `create`, regardless of which overload was wanted. Exercised here at runtime by `HttpSection`: every `POST`
  constructs a real `okhttp3.RequestBody` via `RequestBody.create(null, jsonBody)`.
- **Concrete methods with real default bodies wrongly marked abstract — ABSTRACT-01/02, Phase 32.**
  `RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()` are ordinary open methods with real default
  bodies (confirmed via `javap`; none abstract in the real class), but used to derive as abstract, forcing
  any subclass to needlessly reimplement them. Exercised here at runtime by the same `HttpSection` call: the
  printed `okhttp3.RequestBody proof` line calls all three and prints their (correct, non-broken) values.

### Fixed, but a separate finding remains (CORRUPT-01/02, Phase 30)

- **A genuinely corrupted derived classfile.** Merely referencing `okhttp3.OkHttpClient` (via its
  `Builder`, which transitively touched `WebSocketListener`) used to fail with a real `scalac` classfile-reader
  crash (`class file okhttp3/WebSocketListener.class is broken`, `ArrayIndexOutOfBoundsException`) — genuine
  bytecode corruption in the derived jar, not a Kettle-level refusal. **This IS fixed**: referencing
  `OkHttpClient.Builder` no longer crashes the classfile reader.

Fixing it, however, immediately surfaced a **separate, still-residual** finding one step further down the
same reachable closure — see below.

### Still residual, navigated around (not fixed this milestone, routed to v1.5)

- **The A1 tag-confusion family (`scala.MatchError: 162`, TASTY tag `APPLIEDtpt`).** A real, pre-existing
  dotc-unpickling defect that crashes reading certain Kotlin-derived classes with an applied-type interface
  in their own PARENT position (e.g. `Wildcard : SimpleRange<*>`) or certain generic type-parameter bounds.
  Four real emission sites are now known: `okhttp3.Handshake` (reached the moment anything resolves
  `okhttp3.Call.execute(): Response` — why `okhttp3.OkHttpClient` is NOT this example's HTTP transport;
  `java.net.http.HttpClient` remains the transport, OkHttp supplies real `RequestBody` construction only),
  `org.http4k.routing.Wildcard`/`org.http4k.lens.*` (why `EventApi` dispatches via a hand-rolled
  `Request`/`Method` matcher instead of http4k's own `bind`/`routes`/`Lens` DSL — see `34-ROUTING-SPIKE.md`'s
  measured `VERDICT: RED`), `okhttp3.MediaType` (reached the instant anything SUBCLASSES the real
  `okhttp3.RequestBody` — why this file only ever calls the companion `create(...)` factory, never
  `extends okhttp3.RequestBody`), and `okio.ByteString` (reached merely by RESOLVING, never subclassing or
  even naming, any overload of that same `create(...)` cluster — because `okio-jvm` is itself Kotlin and gets
  derived unconditionally alongside `okhttp-jvm` on a real classpath; routed around at the `build.sbt` level
  by keeping `okio-jvm` a real, unmanaged jar, not a Kettle engine fix). Full technical detail:
  `post-v1.4-candidates.md` § Thread 2 and § Thread 8; `unsupported-construct-triage.md` § A1.
  Two more, unrelated Phase 34 findings live in the same http4k-core surface: `Status`'s `@JvmField`-hoisted
  named constants and `Response`'s unbacked invoke-style `apply` compile clean but throw `NoSuchMethodError`
  at runtime — a DIFFERENT, companion-backing defect family, routed separately (`post-v1.4-candidates.md` §
  Thread 7), navigated around in `EventApi` via `Status.fromCode(Int)` and `MemoryResponse`'s case-class
  `apply`.
- **Phase 33's two cross-facade kotlinx-datetime findings.** (a) Two separate, unrelated Kotlin
  files/facades each independently declaring a top-level function/val with the same simple name (e.g.
  `UtcOffsetKt`/`UtcOffsetJvmKt`, `LocalDateTimeKt`/`TimeZoneKt`) collide once Kettle emits each as its own
  Scala `$package` object — a DIFFERENT, broader shape than MULTIFILE-01/02's own `@JvmMultifileClass`
  merging (which Phase 33 does fix). (b) Kotlin's internal `$default`/`OverloadMarker` default-parameter
  bridge (e.g. `TimeZoneKt.atStartOfDayIn`/`toInstant`/`localDateTimeToInstant`) derives a signature
  requiring an internal, name-mangled sentinel value no external caller can construct. This example avoids
  both: `DateTimeSection` uses only the proven `LocalDate`/`LocalDateTime`/`DayOfWeek` factory forms, and
  bridges `java.time`'s own "now"/arithmetic into `kotlinx.datetime.LocalDateTime` instead of
  `Clock.System.now().toLocalDateTime(...)`. Full technical detail: `post-v1.4-candidates.md` § Thread 6.

None of this is hidden: `build.sbt` and `Main.scala` both comment, at the exact place each residual
constraint would otherwise bite, exactly which finding it is and why the real, working alternative is used
instead.

### Rebuilding after a Kettle change

```bash
rm -rf target project/target
./run.sh
```
