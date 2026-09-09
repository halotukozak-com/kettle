# consumer-showcase

`consumer-showcase/` proves the "consumer-side, one plugin line, real libraries" pitch directly, with no
producer-side step at all: a single Scala 3 [sbt](https://www.scala-sbt.org/) project, one
`addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)` line, and a real, already-published, unmodified
Kotlin library pulled straight from Maven Central. Unlike [`arrow-showcase`](../arrow-showcase/README.md) and
[`feature-showcase`](../feature-showcase/README.md), there is no `kotlin-lib` module here, no vendored
source, and nothing built with `kotlinc` at all.

The original plan was FOUR real Kotlin libraries (Arrow, kotlinx-datetime, http4k, OkHttp) wired into one
real service. Trying that surfaced **five separate, real Kettle engine gaps** -- none of them this example's
bug, all of them genuine and disclosed, exactly the way [`arrow-showcase`](../arrow-showcase/README.md)'s own
"What this proves, and what it found" section treats its own five findings. Only **Arrow** survived intact;
the REST server and client both use plain JDK APIs instead. See "What this found" below for the full detail
-- it's arguably the more valuable half of this example.

## What actually runs

| Library | Coordinate | Used for |
|---|---|---|
| [Arrow](https://arrow-kt.io/) | `io.arrow-kt:arrow-core-jvm:2.2.3` | `Either` (create-request validation, two independent failure modes), `Option` (a standalone lookup demo), and `Ior` (a value that can carry a warning ALONGSIDE a result, not just instead of one). The same real, published coordinate `SBT-04`/`MILL-03`/`CVALID-01` already measure inside this repo's own test suite. |
| `java.time` (JDK) | — | Date/time for the event service -- stands in for kotlinx-datetime (see finding #2 below). |
| `com.sun.net.httpserver.HttpServer` (JDK) | — | The REST server -- stands in for http4k (see finding #1 below). |
| `java.net.http.HttpClient` (JDK) | — | The REST client -- stands in for OkHttp (see findings #3-5 below). |

`Main.scala` wires Arrow into a real (if small) in-memory event-scheduling service, not a single throwaway
call: `EventValidation` returns real `Either`s with two independent failure modes, `EventStore` keeps real
mutable state across requests, `EventStatusLogic` computes Upcoming/Ongoing/Past by comparing `java.time`
values, and `EventApi` exposes it as five real routes (including `?status=` query-string filtering). The
client exercise (`HttpSection`) makes eight real HTTP requests against the running server: a health check,
two intentionally-invalid creates (each hitting a different validation failure, each getting a real `400`),
two valid creates, an unfiltered list, a filtered list, a lookup by id, and a `404` on a missing id.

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
3. `sbt run` — resolves Arrow from Maven Central, substitutes a Kettle-derived jar on both the `Compile`
   and `Runtime` classpaths via the one plugin line, compiles `Main.scala` with a real `scalac`, and runs it
   on a real forked JVM.

Expected output (abridged):

```
=== Arrow (real arrow-core-jvm): Either, Option, Ior ===
Either: parsePositive(42)=Right(42), parsePositive(-7)=Left(negative: -7), Right(99).swap()=Left(99) | ...
=== Event service: Arrow-validated REST API (plain JDK HttpServer + HttpClient) ===
GET  /health                      -> 200 OK
POST /events (blank name)         -> 400 {"error":"name must not be blank"}
POST /events (endsAt<startsAt)    -> 400 {"error":"startsAt must be before endsAt"}
POST /events (valid)              -> 201 {"id":1,"name":"Kettle demo",...,"status":"Upcoming"}
GET  /events?status=Upcoming      -> 200 [...]
GET  /events/9999                 -> 404 {"error":"no event with id 9999"}
Done -- Arrow above is a real, unmodified jar straight from Maven Central, ...
```

## What this found

Getting this example to genuinely run surfaced **five real, measured Kettle engine gaps** — none a code bug
in this example, all confirmed by real subprocess builds and real classfile inspection, none hidden. Every
one is out of scope to fix during v1.3 (`kettle-model`/`kettle-mapper`/etc. `src/main` is a frozen boundary
for this whole milestone) — candidates for whatever milestone comes next.

1. **`data object` (a zero-constructor-parameter Kotlin singleton) crashes the whole jar's derivation.**
   Found via real `io.arrow-kt`... no — via real `org.http4k:http4k-core:6.58.0.0`, which contains
   `org.http4k.core.BodyMode$Memory`, a real `data object`. Kettle's own validation
   (`kettle-model/.../KotlinDecls.kt:404`) hard-codes `require(!isData || primaryConstructorParams.isNotEmpty())`
   — correct for an ordinary `data class`, but it doesn't account for `data object` legitimately having zero
   params. The exception aborts deriving the ENTIRE jar, even though this example never touches
   `BodyMode` directly:
   ```
   java.lang.IllegalArgumentException: Memory is a data class but has no primary-constructor parameters;
   Kotlin requires a data class primary constructor to have at least one parameter
       at dev.kettle.model.intermediate.KClassDecl.<init>(KotlinDecls.kt:404)
       at dev.kettle.consumer.ConsumerMain.main(ConsumerMain.kt:19)
   ```
   Net effect: **http4k-core cannot be added to any Kettle-managed project today.**

2. **kotlinx-datetime: Kotlin's own JVM multi-file-class merging isn't handled.** Every kotlinx-datetime-jvm
   type with both a common-source declaration and a JVM-specific one (`LocalDate`, `LocalDateTime`,
   `DayOfWeek`, likely more) derives into TWO separate `.class` facades in the same jar (e.g.
   `kotlinx/datetime/LocalDateTime$package.class` AND `.../LocalDateTimeJvm$package.class`), both claiming
   the SAME top-level Scala name. Real Kotlin merges these at compile time
   (`@JvmMultifileClass`/`@JvmName`); Kettle's per-classfile metadata extraction sees two independent
   declarations:
   ```
   Toplevel definition LocalDateTime is defined in
     .../kotlinx-datetime-jvm-...jar(kotlinx/datetime/LocalDateTimeJvm$package.class)
   and also in
     .../kotlinx-datetime-jvm-...jar(kotlinx/datetime/LocalDateTime$package.class)
   ```
   Confirmed for both `DayOfWeek` and `LocalDateTime` independently (dropping one still failed on the
   other). Net effect: **almost none of kotlinx-datetime-jvm's public surface can be used today.**

3. **A `kotlin.ByteArray`-typed parameter poisons overload resolution for the whole method name.**
   `okhttp3.RequestBody`'s companion has a dozen-plus `create(...)` overloads, several taking `byte[]`. At
   least one candidate's derived TASTY has an unresolvable `kotlin.type.ByteArray` reference. Once that's
   true, ANY call to `create` — regardless of which overload you actually want — and even just
   *subclassing* `RequestBody` to avoid the companion entirely, fails:
   ```
   Cannot resolve reference to type kotlin.type.ByteArray.
   The classfile defining the type might be missing from the classpath.
   ```
   Confirmed this isn't about which overload gets picked (tried both argument orders, then tried
   subclassing instead of calling `create` at all — same failure both times).

4. **Concrete methods with real default bodies are wrongly marked abstract in derived TASTY.**
   `RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()` are ordinary open methods with real default
   bodies, and `.sha256()` is `final` — confirmed via `javap`, none abstract in the real class. Kettle's
   derived TASTY marks all four abstract, forcing a subclass (see #3) to reimplement methods that shouldn't
   need reimplementing. Harmless to work around; a real signal the abstract/concrete flag isn't always
   derived correctly for ordinary open classes.

5. **A genuinely corrupted derived classfile — the most severe finding.** Merely referencing
   `okhttp3.OkHttpClient` (via `OkHttpClient.Builder`, which transitively touches `WebSocketListener`) fails
   with a `scalac` classfile-reader crash, not a Kettle-level error — real bytecode corruption in the
   derived jar:
   ```
   error while loading WebSocketListener,
     class file okhttp3/WebSocketListener.class is broken (version 52.0),
     reading aborted with class java.lang.ArrayIndexOutOfBoundsException:
     Index 499 out of bounds for length 499
   ```
   This is the finding that finally made a real OkHttp-based client infeasible here — worked around with
   plain `java.net.http.HttpClient`.

None of this is hidden: `build.sbt` and `Main.scala` both comment, at the exact place each library would
have been used, exactly which finding blocked it and why the JDK stand-in is there instead.

### Rebuilding after a Kettle change

```bash
rm -rf target project/target
./run.sh
```
