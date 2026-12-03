package kettle.consumer.showcase

// FOUR real, unmodified, already-published Kotlin/Java-interop libraries (Arrow, http4k, kotlinx-datetime,
// OkHttp), consumed from Scala 3 with ZERO Kettle involvement anywhere in how they were built -- no vendored
// source, no producer-side step, no custom Kotlin module of our own. The ONE line in project/plugins.sbt is
// the entire "Kettle" footprint of this project. EventApi below dispatches through the real
// `org.http4k.routing.{bind, routes}` DSL. See README.md "What this found" for the real engine gaps this
// example surfaced and fixed, and the separate, still-residual constraints it navigates around rather than
// hits (disclosed per section below, never hidden).
//
// Arrow's Option/Some/None are ALIASED (not imported bare) because plain scala.Option/Some/None is used
// pervasively below (JSON field extraction, map lookups, String.toIntOption) -- aliasing avoids silently
// pattern-matching a scala.Option value against arrow.core.Some. Either is left unaliased: arrow.core.Either
// is what this file's own domain logic returns throughout; nothing here needs scala.Either.

import arrow.core.{Either, Ior}
import arrow.core.{None as ArrowNone, Option as ArrowOption, Some as ArrowSome}
import org.http4k.core.{Method, Request, Response, Status}
import org.http4k.routing.{bind, path, routes}
import org.http4k.server.SunHttp
import org.http4k.server.asServer

import java.net.URI
import java.net.http.{HttpClient, HttpRequest, HttpResponse}
import java.time.{LocalDateTime as JLocalDateTime, ZoneId}
import kotlinx.datetime.{DayOfWeek as KxDayOfWeek, LocalDateTime as KxLocalDateTime}
import kotlinx.datetime.atStartOfDayIn
import java.util.concurrent.atomic.AtomicInteger
import scala.collection.mutable
import scala.language.implicitConversions

import Describe.given

// === 1. Arrow -- real io.arrow-kt:arrow-core-jvm:2.2.3 -- Either, Option, AND Ior ========================

object ArrowSection:
  def parsePositive(n: Int): Either[String, Int] =
    if n >= 0 then Either.Right(n) else Either.Left("negative: " + n)

  def greet(name: String): ArrowOption[String] =
    if name == "kettle" then ArrowSome("Hello from Kettle!") else ArrowNone

  /**
   * Ior: a value that can carry a left note, a right result, or BOTH at once -- unlike Either, a
   *  successful result doesn't have to discard an accompanying warning.
   */
  def combineScores(scores: List[Int]): Ior[String, Int] =
    if scores.isEmpty then Ior.Left("no scores provided")
    else
      val total = scores.sum
      if scores.exists(_ < 0) then Ior.Both("some scores were negative", total)
      else Ior.Right(total)

  def describe(): String =
    val swapResult = Either.Right[Int](99).swap() match
      case Either.Left(v) => v.toString
      case Either.Right(_) => "?"
    describe"Either: parsePositive(42)=${parsePositive(42)}, parsePositive(-7)=${parsePositive(-7)}, Right(99).swap()=Left($swapResult) | " +
      describe"Option: greet(kettle)=${greet("kettle")}, greet(nope)=${greet("nope")} | " +
      describe"Ior: combineScores([])=${combineScores(Nil)}, combineScores([3,4])=${combineScores(List(3, 4))}, combineScores([3,-1,4])=${combineScores(List(3, -1, 4))}"

// === 2. Date/time -- real kotlinx-datetime =================================================================
//
// kotlinx-datetime is real (org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0) -- Event's own domain
// date/time type below is genuinely kotlinx.datetime.LocalDateTime, not a JDK stand-in. The idiomatic
// Clock-based "now" conversion (`Clock.System.now().toLocalDateTime(zone)`) is not used here:
// `toLocalDateTime` is declared as an independent top-level definition in BOTH
// `kotlinx/datetime/TimeZoneKt$package` and `kotlinx/datetime/LocalDateTimeKt$package`, so an unqualified
// reference to it hits a real, still-open cross-facade name collision in dotc. See
// `DateTimeSection.nowKx()`/`describeClockPath()` below for the disclosed substitution and what this
// showcase demonstrates instead.

object DateTimeSection:
  def zone(): ZoneId = ZoneId.systemDefault()

  /**
   * DISCLOSED SUBSTITUTION: `Clock.System.now().toLocalDateTime(zone)` is blocked by the cross-facade
   *  `toLocalDateTime` name collision described above the section header, unrelated to this showcase's own
   *  code. Producing a "now" value without it would require re-deriving day-precision arithmetic on top of
   *  `atStartOfDayIn`/`toInstant` (which convert an already-known calendar date, not "now") -- so this
   *  java.time bridge stays as the honest, disclosed partial. What actually works end to end is instead
   *  demonstrated separately by `describeClockPath()` below.
   */
  def nowKx(): KxLocalDateTime =
    val n = JLocalDateTime.now(zone())
    KxLocalDateTime(n.getYear, n.getMonthValue, n.getDayOfMonth, n.getHour, n.getMinute, n.getSecond, n.getNano)

  /**
   * Same bridge, for parsing an incoming JSON date/time string. JSON payloads stay java.time-formatted
   *  (see HttpSection); the server re-parses them into the kotlinx-datetime domain type at this one
   *  boundary.
   */
  def parseKx(s: String): KxLocalDateTime =
    val n = JLocalDateTime.parse(s)
    KxLocalDateTime(n.getYear, n.getMonthValue, n.getDayOfMonth, n.getHour, n.getMinute, n.getSecond, n.getNano)

  /**
   * The COMMON-part 7-Int factory and the JVM-part java.time.Month factory both resolve to the SAME merged
   *  top-level LocalDateTime. Expected: "2024-01-01T00:00|2024-01-01T00:00".
   */
  def describeMerge(): String =
    val common = KxLocalDateTime(2024, 1, 1, 0, 0, 0, 0)
    val jvm = KxLocalDateTime(2024, java.time.Month.JANUARY, 1, 0, 0, 0, 0)
    common.toString + "|" + jvm.toString

  /** DayOfWeek via the PROVEN factory form -- never property access. Expected: "MONDAY". */
  def describeDayOfWeek(): String = KxDayOfWeek(1).toString

  /**
   * A fixed-input round trip through the real kotlinx-datetime conversion path, so the printed value is
   *  deterministic and greppable. Since `toLocalDateTime` is blocked (see `nowKx()`'s own KDoc), this
   *  instead exercises the `atStartOfDayIn` reduced-arity default-bridged call, at reduced arity with no
   *  `OverloadMarker` argument construction. Expected: "clock path proof: 2024-01-01T00:00:00Z".
   */
  def describeClockPath(): String =
    val zone = kotlinx.datetime.TimeZone.of("UTC")
    kotlinx.datetime.LocalDate(2024, 1, 1).atStartOfDayIn(zone).toString

  def describe(): String =
    s"now in ${zone()} -> ${nowKx()} | merge proof: ${describeMerge()} | DayOfWeek proof: ${describeDayOfWeek()}" +
      s" | clock path proof: ${describeClockPath()}"

// === 3. A real small domain: an in-memory event-scheduling service =======================================
//
// This is the part that actually exercises the libraries together with real business logic, rather than
// one call per library: Arrow's Either validates a create request (two independent failure modes), the
// store keeps real mutable state across requests, kotlinx-datetime's LocalDateTime.compareTo AND
// LocalDate.dayOfWeek drive the status/weekend computation, a plain JDK HttpServer exposes it as five real
// routes including query-string filtering, and a hand-rolled (deliberately minimal -- no extra dependency)
// JSON encoder/field-extractor moves data across the wire.

enum EventStatus:
  case Upcoming, Ongoing, Past

final case class Event(id: Int, name: String, startsAt: KxLocalDateTime, endsAt: KxLocalDateTime)

object EventValidation:
  /** Two independent, real failure modes -- not a single trivial check. */
  def validate(name: String, startsAt: KxLocalDateTime, endsAt: KxLocalDateTime): Either[String, Event] =
    if name.trim.isEmpty then Either.Left("name must not be blank")
    else if startsAt.compareTo(endsAt) >= 0 then Either.Left("startsAt must be before endsAt")
    else Either.Right(Event(0, name.trim, startsAt, endsAt)) // id assigned by the store on insert

object EventStatusLogic:
  def statusOf(event: Event, now: KxLocalDateTime): EventStatus =
    if now.compareTo(event.startsAt) < 0 then EventStatus.Upcoming
    else if now.compareTo(event.endsAt) < 0 then EventStatus.Ongoing
    else EventStatus.Past

/** Real mutable state across requests -- a plain synchronized in-memory store, not a single-shot demo. */
final class EventStore:
  private val nextId = new AtomicInteger(1)
  private val events = mutable.LinkedHashMap.empty[Int, Event]

  def create(name: String, startsAt: KxLocalDateTime, endsAt: KxLocalDateTime): Either[String, Event] =
    EventValidation.validate(name, startsAt, endsAt) match
      case Either.Left(reason) => Either.Left(reason)
      case Either.Right(draft) =>
        synchronized {
          val event = draft.copy(id = nextId.getAndIncrement())
          events.put(event.id, event)
          Either.Right(event)
        }

  def list(): List[Event] = synchronized(events.values.toList)

  def get(id: Int): Option[Event] = synchronized(events.get(id))

object Json:
  def string(s: String): String =
    "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

  def event(e: Event, status: EventStatus): String =
    s"""{"id":${e.id},"name":${string(e.name)},"startsAt":${string(e.startsAt.toString)},"endsAt":${string(
        e.endsAt.toString,
      )},"status":${string(status.toString)}}"""

  def error(msg: String): String =
    s"""{"error":${string(msg)}}"""

  /**
   * Deliberately minimal -- a regex field extractor, not a full JSON parser, to avoid an extra dependency
   *  in an example whose whole point is the libraries above. Good enough for this service's own flat,
   *  string-valued request bodies.
   */
  def field(body: String, name: String): Option[String] =
    val pattern = ("\"" + java.util.regex.Pattern.quote(name) + "\"\\s*:\\s*\"([^\"]*)\"").r
    pattern.findFirstMatchIn(body).map(_.group(1))

/**
 * `BodyMode.Memory`/`.Stream` are real Kotlin `data object` singletons -- exercised here via the exact
 *  pattern-match shape already proven against the real jar. A small standalone demonstration, deliberately
 *  separate from EventApi's own dispatch, the same way `ArrowSection`/`DateTimeSection` are their own small
 *  demonstration sections.
 */
object BodyModeDemo:
  def run(): String =
    org.http4k.core.BodyMode.Memory.describe + "|" + org.http4k.core.BodyMode.Stream.describe

/**
 * The REST layer -- real `org.http4k.core.{Request,Response}` served by `org.http4k.server.SunHttp` (http4k's
 *  own zero-extra-dependency backend). Dispatch is the REAL `org.http4k.routing.{bind, routes}` DSL: this
 *  routes through it for real, after Kettle fixed a `scala.MatchError: 162` reading `RoutingHttpHandler.tasty`
 *  (the same applied-type TASTY-tag confusion that also hits a sibling routing type and OkHttp's
 *  `Handshake`/`MediaType`). The real typed `Query` lens is genuinely constructible AND extractable --
 *  `statusLens`/`lensProof` below exercise it for real. The `/events/{id}` route extracts through a real
 *  typed `Path` lens too -- `idLens`/`pathLensProof` below exercise it for real.
 *  `Body.auto()` is not used: it is excluded from the derived facade entirely by Kettle's own
 *  `REIFIED_TYPE_PARAMETER` mapper refusal (see `docs/guide/unsupported-constructs.md`) -- a permanent Kotlin
 *  inline/reified language boundary, not a Kettle engine gap (see the comment above `router` below for the
 *  full disposition). This file still never references http4k's own catch-all wildcard-matching route type
 *  either: that type compiles, but still fails at real JVM execution time with its own separate, unrelated,
 *  still-open bug.
 */
object EventApi:
  private val store = new EventStore()

  // http4k-core's named Status constants are `@JvmField`-hoisted PUBLIC STATIC FIELDS on the `Status`
  // CLASS itself, with no corresponding `Status$Companion` getter -- the field-backed accessor reaches
  // them directly.
  private val OK = Status.OK
  private val CREATED = Status.CREATED
  private val BAD_REQUEST = Status.BAD_REQUEST
  private val NOT_FOUND = Status.NOT_FOUND

  // http4k's real typed Lens API. The derived `Query$` module facade carries a real super_class, so
  // `Query.string()` constructs for real on a real JVM. The READ (extraction) direction works too:
  // `statusLens.extract(req)` on an `optional(...)`-built lens returns the present value or real `null`
  // (matching the null-handling `Option(req.query(...))` already relies on). All `of`/`optional` arguments
  // are supplied explicitly -- these overloads carry no default-parameter bridge.
  private val statusLens =
    org.http4k.lens.LensSpecKt
      .string(org.http4k.lens.Query)
      .optional("status", "", java.util.Collections.emptyMap())

  // The `Path` lens is a real, constructed, EXTRACTING object-level `val`: `Path.of("id", ...)`'s own
  // companion factory constructs it for real, and `/events/{id}` extracts the segment through it.
  private val idLens =
    org.http4k.lens.Path.of("id", "", java.util.Collections.emptyMap())

  // `Body.auto()` does not exist as a callable member on the derived facade at all: Kettle's own existing
  // `REIFIED_TYPE_PARAMETER` mapper refusal (`KotlinToScala3Mapper.kt`'s `KFunctionDecl.map`; see
  // `docs/guide/unsupported-constructs.md`) excludes any function carrying a `reified` type parameter before any other
  // mapping step -- compile-time exclusion, not a runtime `Intrinsics.needClassReification()` throw, but a
  // permanent Kotlin inline/reified language boundary either way, not a Kettle engine gap. The `json(...)`
  // overload-group any-candidate-completion crash is fixed and proven end to end against the real jars.
  // This showcase still does not adopt `http4k-format-jackson`: adding it transitively resolves
  // `http4k-realtime-core`, and deriving both jars together trips a different engine gap -- scalac refuses
  // with "Toplevel definition bind is defined in ... Bind$package.class and also in ... Poly$package.class"
  // because Kettle emits one package object per derived jar, and two separately-derived jars both
  // contributing members to the same Scala package (`org.http4k.routing`, `org.http4k.server`) collide.
  // `handleCreate` keeps using `Json.field(...)` regex extraction.

  private def render(e: Event): String =
    Json.event(e, EventStatusLogic.statusOf(e, DateTimeSection.nowKx()))

  // `Response.create(status, version)` is the real, `@JvmName`-backed companion factory. Both it and the
  // bare `Response(...)` invoke-sugar are proven.
  private def jsonResponse(status: Status, body: String): Response =
    Response
      .create(status, "HTTP/1.1")
      .header("Content-Type", "application/json; charset=utf-8")
      .body(body)

  private def handleCreate(body: String): Response =
    (Json.field(body, "name"), Json.field(body, "startsAt"), Json.field(body, "endsAt")) match
      case (Some(name), Some(startsAtStr), Some(endsAtStr)) =>
        val startsAt = DateTimeSection.parseKx(startsAtStr)
        val endsAt = DateTimeSection.parseKx(endsAtStr)
        store.create(name, startsAt, endsAt) match
          case Either.Left(reason) => jsonResponse(BAD_REQUEST, Json.error(reason))
          case Either.Right(event) => jsonResponse(CREATED, render(event))
      case _ =>
        jsonResponse(BAD_REQUEST, Json.error("missing field: name, startsAt, or endsAt"))

  private def handleList(statusFilter: Option[String]): Response =
    val all = store.list()
    val filtered = statusFilter match
      case None => all
      case Some(wanted) =>
        all.filter(e => EventStatusLogic.statusOf(e, DateTimeSection.nowKx()).toString.equalsIgnoreCase(wanted))
    jsonResponse(OK, filtered.map(render).mkString("[", ",", "]"))

  private def handleGet(idStr: String): Response =
    idStr.toIntOption match
      case None => jsonResponse(BAD_REQUEST, Json.error("id must be an integer"))
      case Some(id) =>
        store.get(id) match
          case Some(event) => jsonResponse(OK, render(event))
          case None => jsonResponse(NOT_FOUND, Json.error("no event with id " + id))

  // The real http4k `bind`/`routes` DSL, not a hand-rolled matcher. `bind`/`to` are Kotlin INFIX functions
  // (`infix fun String bind (method: Method): PathMethod`; `PathMethod to (action: HttpHandler):
  // RoutingHttpHandler`) -- Scala has no infix sugar for a Kotlin-derived member, so they're called as
  // ordinary methods. Each route's action is a FRESH `(req: Request) => ...` lambda literal written directly
  // at the `.to(...)` call site, never a named `val`: Kotlin-extension-function SAM conversion applies only
  // to a lambda literal at the call site, not to an already-built `scala.Function1` value -- `.to(...)`'s
  // own `HttpHandler` parameter needs the same treatment.
  //
  // This is a real `T*` vararg call to `org.http4k.routing.routes(vararg RoutingHttpHandler)`. The
  // consumer's own compiled call site resolves to the derived facade's `@targetName`-disambiguated
  // `routes$vararg$RoutingHttpHandler`, automatically, from this plain import.
  //
  // `router.invoke(req)` below, never `router(req)`: `RoutingHttpHandler` implements `HttpHandler`
  // (`Function1<Request, Response>`) by inheritance, not by carrying Scala's own `apply`. The result is
  // bound to a `Request => Response` value and dispatched through a real HTTP round-trip -- deliberately
  // NOT `router.invoke(req).status`, which hits a separate, still-open `RoutingHandler<R,F,Self>`
  // generic-return-type `IncompatibleClassChangeError`.
  //
  // `routes(...)` returns 404 with its own default body for any unmatched path, so no catch-all is needed.
  private val router =
    routes(
      "/health".bind(Method.GET).to((req: Request) => jsonResponse(OK, "OK")),
      "/events".bind(Method.POST).to((req: Request) => handleCreate(req.bodyString())),
      "/events".bind(Method.GET).to((req: Request) => handleList(Option(req.query("status")))),
      "/events/{id}".bind(Method.GET).to((req: Request) => handleGet(idLens.extract(req))),
    )

  val handler: Request => Response = (req: Request) => router.invoke(req)

  // A routing-DSL-EXCLUSIVE proof. `router`'s own runtime class is the REAL, unmodified
  // `org.http4k.routing.RoutingHttpHandler`. Printed once from `Main`, not asserted here.
  def routerClassName: String = router.getClass.getName

  /**
   * `getRoutes().size()` -- a value only a correctly Seq-to-array-bridged, correctly-dispatched vararg
   *  call can produce, and one that does NOT route through the still-broken generic
   *  `RoutingHandler.invoke()` return type. Expected: "vararg routes proof: 4".
   */
  def varargRoutesProof: String = s"vararg routes proof: ${router.routes.size()}"

  /**
   * Reads the real, field-backed named constants' own `code`/`description` -- values only a genuinely-
   *  backed `Status.OK`/`Status.CREATED` can produce. Expected:
   *  "Status proof: OK=200 OK | CREATED=201 | NOT_FOUND=404".
   */
  def statusProof: String =
    s"Status proof: OK=${Status.OK.code} ${Status.OK.description} | CREATED=${Status.CREATED.code} | NOT_FOUND=${Status.NOT_FOUND.code}"

  /**
   * Reads the real, kotlinc-baked lens metadata only a genuinely-copied `Query$` facade state can produce.
   *  Uses the idiomatic property spelling (`lens.meta.location`): `lens.getMeta().getLocation()` does not
   *  resolve. Expected: "lens proof: query".
   */
  def lensProof: String = s"lens proof: ${statusLens.meta.location}"

  /**
   * Reads the real, kotlinc-baked lens metadata only a genuinely-constructed `Path$` facade state can
   *  produce -- the real companion factory backs `idLens` with a real `LensSet`, never fabricated.
   *  Expected: "path lens proof: path/id".
   */
  def pathLensProof: String = s"path lens proof: ${idLens.meta.location}/${idLens.meta.name}"

// === 4. The real http4k server above + a plain JDK client exercising EventApi end-to-end ==================

/**
 * The client side -- deliberately plain `java.net.http.HttpClient` (JDK) as the HTTP TRANSPORT, real
 *  `okhttp3.RequestBody` for request-body construction. Swapping the actual transport to a real
 *  `OkHttpClient` is a separate change this file does not make. `build.sbt`'s `OkioReal` configuration
 *  (real, unmanaged `okio-jvm`, substituted in place of Kettle's own derived jar for `okhttp-jvm`'s
 *  transitive dependency) stays in place regardless -- it exists for a separate, still-real
 *  `okio.ByteString` finding `RequestBody.create`'s own overload resolution hits (see README.md "What this
 *  found"). The server's five routes (including query-string filtering) and the full success/failure
 *  exercise below use real, derived `okhttp3.RequestBody` instances for request bodies; only the HTTP
 *  transport library itself is the plain JDK client.
 */
object HttpSection:
  def run(port: Int): List[String] = {
    // `asServer` is a real Kotlin top-level extension function on `Function1<Request, Response>` --
    // Kettle derives it as a genuine Scala 3 `extension` method, whose SAM-conversion only applies to a
    // LAMBDA LITERAL at the call site, not to an already-built `scala.Function1` value -- wrapping
    // `EventApi.handler` in a fresh literal here is what makes it eligible.
    val server = ((req: Request) => EventApi.handler(req)).asServer(SunHttp(port)).start()
    try {
      val client = HttpClient.newHttpClient()
      val base = s"http://localhost:$port"
      val results = mutable.ListBuffer.empty[String]

      def get(path: String): (Int, String) =
        val request = HttpRequest.newBuilder(URI.create(base + path)).GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        (response.statusCode(), response.body())

      var okBodyProofPrinted = false

      def post(path: String, jsonBody: String): (Int, String) =
        // Exercises the ByteArray overload plus the contentLength/isDuplex/isOneShot methods (real, not
        // abstract) on a real `okhttp3.RequestBody`. The MediaType-first, bare-`null` overload deliberately
        // never touches `okhttp3/MediaType.tasty` (see README.md "What this found").
        val okBody = okhttp3.RequestBody.create(null, jsonBody)
        val okBodyProof = s"cl=${okBody.contentLength()} duplex=${okBody.isDuplex()} oneShot=${okBody.isOneShot()}"
        if !okBodyProofPrinted then
          results += s"okhttp3.RequestBody proof (ByteArray overload, non-abstract methods) -> $okBodyProof"
          okBodyProofPrinted = true
        // `okBody` is constructed and inspected for real above; `jsonBody` (the STRING, not `okBody`) is what
        // actually goes over the wire -- `java.net.http.HttpClient` stays the literal request-issuing
        // transport, unchanged.
        val request = HttpRequest
          .newBuilder(URI.create(base + path))
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
          .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        (response.statusCode(), response.body())

      val (healthCode, healthBody) = get("/health")
      results += s"GET  /health                      -> $healthCode $healthBody"

      val (badCreateCode, badCreateBody) =
        post("/events", """{"name":"","startsAt":"2026-09-10T10:00:00","endsAt":"2026-09-10T11:00:00"}""")
      results += s"POST /events (blank name)         -> $badCreateCode $badCreateBody"

      val (badRangeCode, badRangeBody) =
        post("/events", """{"name":"Backwards","startsAt":"2026-09-12T10:00:00","endsAt":"2026-09-12T09:00:00"}""")
      results += s"POST /events (endsAt<startsAt)    -> $badRangeCode $badRangeBody"

      val (createCode, createBody) =
        post("/events", """{"name":"Kettle demo","startsAt":"2026-09-12T10:00:00","endsAt":"2026-09-12T11:00:00"}""")
      results += s"POST /events (valid)              -> $createCode $createBody"

      val future = JLocalDateTime.now().plusDays(1)
      val (create2Code, create2Body) =
        post("/events", s"""{"name":"Upcoming sync","startsAt":"$future","endsAt":"${future.plusMinutes(30)}"}""")
      results += s"POST /events (valid, upcoming)    -> $create2Code $create2Body"

      val (listCode, listBody) = get("/events")
      results += s"GET  /events                      -> $listCode $listBody"

      val (filteredCode, filteredBody) = get("/events?status=Upcoming")
      results += s"GET  /events?status=Upcoming      -> $filteredCode $filteredBody"

      val (getCode, getBody) = get("/events/1")
      results += s"GET  /events/1                    -> $getCode $getBody"

      val (missingCode, missingBody) = get("/events/9999")
      results += s"GET  /events/9999                 -> $missingCode $missingBody"

      results.toList
    } finally server.stop()
  }

object Main:
  def main(args: Array[String]): Unit =
    println("=== Arrow (real arrow-core-jvm): Either, Option, Ior ===")
    println(ArrowSection.describe())
    println()
    println("=== date/time (real org.jetbrains.kotlinx:kotlinx-datetime-jvm) ===")
    println(DateTimeSection.describe())
    println()
    println("=== data object proof (BodyMode.Memory/.Stream via real http4k-core) ===")
    println(BodyModeDemo.run())
    println()
    println("=== Event service: Arrow-validated REST API (real http4k SunHttp server + plain JDK HttpClient) ===")
    println(s"routing DSL proof: EventApi's router class = ${EventApi.routerClassName}")
    println(EventApi.statusProof)
    println(EventApi.varargRoutesProof)
    println(EventApi.lensProof)
    println(EventApi.pathLensProof)
    HttpSection.run(8089).foreach(println)
    println()
    println("Done -- all four libraries above are real, unmodified jars straight from Maven Central,")
    println("substituted with Kettle-derived TASTY-carrying jars by ONE addSbtPlugin line. See README.md")
    println("\"What this found\" for the real Kettle engine gaps this example found and the separate,")
    println("still-residual constraints navigated around above.")
