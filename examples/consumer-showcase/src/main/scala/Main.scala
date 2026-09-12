package kettle.consumer.showcase

// FOUR real, unmodified, already-published Kotlin/Java-interop libraries (Arrow, http4k, kotlinx-datetime,
// OkHttp), consumed from Scala 3 with ZERO Kettle involvement anywhere in how they were built -- no vendored
// source, no producer-side step, no custom Kotlin module of our own. The ONE line in project/plugins.sbt is
// the entire "Kettle" footprint of this project. See README.md "What this found" for the FIVE original real
// Kettle engine gaps this example surfaced (v1.3) -- all five now fixed (v1.4, Phases 30-33) -- plus the A1
// tag-confusion family (four real call sites, all now fixed too, v1.4 Phase 34.1 -- see EventApi below,
// which now dispatches through the real, previously-blocked `org.http4k.routing.{bind, routes}` DSL) and the
// separate, still-residual constraints (Phase 33's two cross-facade findings; the typed-Lens `owner = null`
// bug; http4k's own wildcard-matching route type's JVM-execution bug; the `okio.ByteString` finding) this
// file still navigates around rather than hits. All disclosed, none hidden.
//
// Arrow's Option/Some/None are ALIASED (not imported bare) because plain scala.Option/Some/None is used
// pervasively below (JSON field extraction, map lookups, String.toIntOption) -- aliasing avoids silently
// pattern-matching a scala.Option value against arrow.core.Some, a real bug this file had in an earlier
// draft. Either is left unaliased: arrow.core.Either is what this file's own domain logic returns
// throughout; nothing here needs scala.Either.

import arrow.core.{Either, Ior}
import arrow.core.{Option as ArrowOption, Some as ArrowSome, None as ArrowNone}
import org.http4k.core.{MemoryBody, MemoryResponse, Method, Request, Response, Status}
import org.http4k.routing.{bind, path}
import org.http4k.server.SunHttp
import org.http4k.server.asServer

import java.net.URI
import java.net.http.{HttpClient, HttpRequest, HttpResponse}
import java.time.{LocalDateTime as JLocalDateTime, ZoneId}
import kotlinx.datetime.{LocalDateTime as KxLocalDateTime, DayOfWeek as KxDayOfWeek}
import java.util.concurrent.atomic.AtomicInteger
import scala.collection.mutable
import Conversion.into


opaque type Described <: String = String

given [A: Describe] => Conversion[A, Described] = _.describe

extension (sc: StringContext)
  def describe(args: into[Described]*): String


// A tiny type class for the "convert one value to a display String" spots below (BodyMode, Ior) --
// the report-shaped `describe()` methods on ArrowSection/DateTimeSection stay as-is, since those combine
// several independent proofs into one string rather than describing a single value.
trait Describe[A]:

  extension (a: A) def describe: String

object Describe:

  given describeIor: Describe[Ior[String, Int]] with
    extension (i: Ior[String, Int])
      def describe: String = i match
        case Ior.Left(note) => "Left(" + note + ")"
        case Ior.Right(total) => "Right(" + total + ")"
        case Ior.Both(note, total) => "Both(" + note + "," + total + ")"

  given describeBodyMode: Describe[org.http4k.core.BodyMode] with
    extension (m: org.http4k.core.BodyMode)
      def describe: String = m match
        case org.http4k.core.BodyMode.Memory => "memory"
        case org.http4k.core.BodyMode.Stream => "stream"

  given describeEither[L, R]: Describe[Either[L, R]] with
    extension (e: Either[L, R])
      def describe: String = e match
        case Either.Right(v) => "Right(" + v + ")"
        case Either.Left(l) => "Left(" + l + ")"

  given describeOption[A]: Describe[ArrowOption[A]] with
    extension (o: ArrowOption[A])
      def describe: String = o match
        case ArrowSome(v) => "Some(" + v + ")"
        case ArrowNone => "None"

import Describe.given

// === 1. Arrow -- real io.arrow-kt:arrow-core-jvm:2.2.3 -- Either, Option, AND Ior ========================

object ArrowSection:
  def parsePositive(n: Int): Either[String, Int] =
    if n >= 0 then Either.Right(n) else Either.Left("negative: " + n)

  def greet(name: String): ArrowOption[String] =
    if name == "kettle" then ArrowSome("Hello from Kettle!") else ArrowNone

  /** Ior: a value that can carry a left note, a right result, or BOTH at once -- unlike Either, a
   *  successful result doesn't have to discard an accompanying warning. */
  def combineScores(scores: List[Int]): Ior[String, Int] =
    if scores.isEmpty then Ior.Left("no scores provided")
    else
      val total = scores.sum
      if scores.exists(_ < 0) then Ior.Both("some scores were negative", total)
      else Ior.Right(total)

  def describe(): String =
    val e1 = parsePositive(42).describe
    val e2 = parsePositive(-7).describe
    val o1 = greet("kettle").describe
    val o2 = greet("nope").describe
    val swapped = Either.Right[Int](99).swap()
    val swapResult = swapped match
      case Either.Left(v) => v.toString
      case Either.Right(_) => "?"
    val ior1 = combineScores(Nil).describe
    val ior2 = combineScores(List(3, 4)).describe
    val ior3 = combineScores(List(3, -1, 4)).describe
    s"Either: parsePositive(42)=$e1, parsePositive(-7)=$e2, Right(99).swap()=Left($swapResult) | " +
      s"Option: greet(kettle)=$o1, greet(nope)=$o2 | " +
      s"Ior: combineScores([])=$ior1, combineScores([3,4])=$ior2, combineScores([3,-1,4])=$ior3"

// === 2. Date/time -- real kotlinx-datetime =================================================================
//
// kotlinx-datetime is now real (org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0, Phase 33's MULTIFILE-01/02
// fix) -- Event's own domain date/time type below is genuinely kotlinx.datetime.LocalDateTime, not a JDK
// stand-in. See README.md "What this found" for the still-residual constraints this file navigates around
// (kotlinx-datetime's idiomatic Clock-based, instant-to-local-time "now" conversion path, and a couple of
// specific cross-facade-colliding members) -- unrelated to the multi-file-class gap this phase's fix closes.

object DateTimeSection:
  def zone(): ZoneId = ZoneId.systemDefault()

  /** Bridges java.time's "now" into kotlinx.datetime.LocalDateTime via the proven all-Int factory
   *  constructor (34-RESEARCH.md Architecture Patterns #2) -- kotlinx-datetime's own idiomatic
   *  Clock-based, instant-to-local-time conversion path is blocked today (Phase 33's OverloadMarker +
   *  cross-facade collision findings; see README.md "What this found"). */
  def nowKx(): KxLocalDateTime =
    val n = JLocalDateTime.now(zone())
    KxLocalDateTime(n.getYear, n.getMonthValue, n.getDayOfMonth, n.getHour, n.getMinute, n.getSecond, n.getNano)

  /** Same bridge, for parsing an incoming JSON date/time string. JSON payloads stay java.time-formatted
   *  (see HttpSection, unchanged this plan); the server re-parses them into the kotlinx-datetime domain
   *  type at this one boundary. */
  def parseKx(s: String): KxLocalDateTime =
    val n = JLocalDateTime.parse(s)
    KxLocalDateTime(n.getYear, n.getMonthValue, n.getDayOfMonth, n.getHour, n.getMinute, n.getSecond, n.getNano)

  /** MULTIFILE-01/02 proof: the COMMON-part 7-Int factory and the JVM-part java.time.Month factory both
   *  resolve to the SAME merged top-level LocalDateTime -- the exact shape
   *  KotlinxDatetimeConsumerProofTest's "LocalDateTime compiles and executes, exercising both merged
   *  halves" method already proves against the real jar. Expected: "2024-01-01T00:00|2024-01-01T00:00". */
  def describeMerge(): String =
    val common = KxLocalDateTime(2024, 1, 1, 0, 0, 0, 0)
    val jvm = KxLocalDateTime(2024, java.time.Month.JANUARY, 1, 0, 0, 0, 0)
    common.toString + "|" + jvm.toString

  /** DayOfWeek via the PROVEN factory form -- never property access (34-RESEARCH.md Open Question 2 /
   *  Pitfall 4). Expected: "MONDAY". */
  def describeDayOfWeek(): String = KxDayOfWeek(1).toString

  def describe(): String =
    s"now in ${zone()} -> ${nowKx()} | merge proof: ${describeMerge()} | DayOfWeek proof: ${describeDayOfWeek()}"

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
    s"""{"id":${e.id},"name":${string(e.name)},"startsAt":${string(e.startsAt.toString)},"endsAt":${string(e.endsAt.toString)},"status":${string(status.toString)}}"""

  def error(msg: String): String =
    s"""{"error":${string(msg)}}"""

  /** Deliberately minimal -- a regex field extractor, not a full JSON parser, to avoid an extra dependency
   *  in an example whose whole point is the libraries above. Good enough for this service's own flat,
   *  string-valued request bodies. */
  def field(body: String, name: String): Option[String] =
    val pattern = ("\"" + java.util.regex.Pattern.quote(name) + "\"\\s*:\\s*\"([^\"]*)\"").r
    pattern.findFirstMatchIn(body).map(_.group(1))

/** DATAOBJ-01/02 proof: `BodyMode.Memory`/`.Stream` are real Kotlin `data object` singletons -- exercised
 *  here via the exact pattern-match shape `Http4kConsumerProofTest`'s own probe already hard-asserts GREEN
 *  against the real jar. A small standalone demonstration, deliberately separate from EventApi's own
 *  dispatch, the same way `ArrowSection`/`DateTimeSection` are their own small demonstration sections. */
object BodyModeDemo:
  def run(): String =
    org.http4k.core.BodyMode.Memory.describe + "|" + org.http4k.core.BodyMode.Stream.describe

/** The REST layer -- real `org.http4k.core.{Request,Response}` served by `org.http4k.server.SunHttp` (http4k's
 *  own zero-extra-dependency backend). Dispatch is the REAL `org.http4k.routing.{bind, routes}` DSL:
 *  `34-ROUTING-SPIKE.md` originally measured `org.http4k.routing.RoutingHttpHandler` hitting the A1/
 *  `APPLIEDtpt`-162 tag-confusion family (the same `scala.MatchError: 162` reading `RoutingHttpHandler.tasty`
 *  a sibling routing type and OkHttp's `Handshake`/`MediaType` all hit too) -- VERDICT: RED -- but that whole
 *  family was fixed in v1.4 Phase 34.1 (A1FIX-01, all four real call sites: `identTpt`, `classLevelTypeParam`'s
 *  `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s applied branch, and `classParentApply`, the `RoutingHttpHandler`-
 *  specific superclass-applied-type site found and fixed in 34.1-05), so this now routes through the real DSL.
 *  Still never references http4k's own typed Lens API (the `lens` package's `Query.string()`/`Path.of()`/
 *  `Body.auto()`) -- that is a SEPARATE, unrelated, still-open `owner = null` companion-backing bug, not part
 *  of the A1 family -- path parameters instead come from `org.http4k.routing`'s own lens-free `path`
 *  extension (`req.path("id")`). Still never references http4k's own catch-all wildcard-matching route type
 *  either: that type now COMPILES post-A1FIX-01, but still fails at real JVM execution time with its own
 *  separate, unrelated, still-open bug (34.1-CONTEXT.md). */
object EventApi:
  private val store = new EventStore()

  // Real, measured Kettle engine finding (this plan): http4k-core's named Status constants (`Status.OK`,
  // `.CREATED`, `.BAD_REQUEST`, `.NOT_FOUND`, ...) are `@JvmField`-hoisted PUBLIC STATIC FIELDS declared
  // directly on the `Status` CLASS itself (confirmed via `javap` -- no corresponding getter method exists
  // on `Status$Companion` for any of them), not ordinary companion-object members -- but the derived TASTY
  // models them as companion-object METHODS, so referencing them by name compiles but throws a real
  // `java.lang.NoSuchMethodError: org.http4k.core.Status org.http4k.core.Status$.OK()` at runtime. Routed
  // around here (not fixed -- out of this frozen phase's `src/main` boundary) by using the proven, genuine
  // companion METHOD `Status.fromCode(Int)` instead, which IS backed correctly.
  private val OK = Status.fromCode(200)
  private val CREATED = Status.fromCode(201)
  private val BAD_REQUEST = Status.fromCode(400)
  private val NOT_FOUND = Status.fromCode(404)

  private def render(e: Event): String =
    Json.event(e, EventStatusLogic.statusOf(e, DateTimeSection.nowKx()))

  // Real, measured Kettle engine finding (this plan): NEITHER the bare `Response(status, version)`
  // invoke-style call NOR `Response.create(...)`/`Response.Companion.create(...)` is usable -- the first
  // compiles but throws a real `java.lang.NoSuchMethodError` at runtime (the derived TASTY declares an
  // `apply` alias with no matching classfile backing, confirmed via the real `sbt compile`/`javap`
  // evidence this plan captured); the second two don't even compile (`Response`/`Response.Companion`'s
  // real, backed `create(...)` methods are not exposed under either name from Scala). Routed around here
  // (not fixed -- out of this frozen phase's `src/main` boundary) via the PROVEN-working path instead: the
  // concrete `MemoryResponse` data class's real, genuinely case-class-derived `apply`, exactly the same
  // DATAOBJ-proof-adjacent case-class support this milestone already exercises elsewhere.
  private def jsonResponse(status: Status, body: String): Response =
    val emptyBody = MemoryBody(java.nio.ByteBuffer.allocate(0))
    MemoryResponse(status, java.util.Collections.emptyList(), emptyBody, "HTTP/1.1")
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

  // A1FIX-02: the real http4k `bind`/`routes` DSL, not a hand-rolled matcher. `bind`/`to` are Kotlin INFIX
  // functions (`infix fun String bind (method: Method): PathMethod`; `PathMethod to (action: HttpHandler):
  // RoutingHttpHandler`) -- Scala has no infix sugar for a Kotlin-derived member, so they're called as
  // ordinary methods. Each route's action is a FRESH `(req: Request) => ...` lambda literal written directly
  // at the `.to(...)` call site, never a named `val` -- `HttpSection.run`'s own `asServer` comment already
  // established that Kotlin-extension-function SAM conversion applies only to a lambda literal at the call
  // site, not to an already-built `scala.Function1` value; `.to(...)`'s own `HttpHandler` parameter needs the
  // same treatment.
  //
  // Real, measured Kettle engine finding (this plan, real end-to-end run): `org.http4k.routing`'s own
  // `routes(vararg RoutingHttpHandler)` overload (and its sibling `routes(vararg Pair<Method, Function1<...>>)`
  // overload, both declared in `HttpKt`/`http.kt`) could not be used AT ALL -- not even a bare, unqualified
  // `routes` import from that same package -- because BOTH vararg overloads' own parameter type is
  // `kotlin.Array<T>`, hitting the SEPARATE, already-known, already-routed-to-v1.5 generic `kotlin.Array<T>`
  // gap (`Scala3TypeMapping.kt`'s own `PRIMITIVE_ARRAY_ELEMENTS` KDoc, "Open Question 1") -- unrelated to the
  // A1 family this plan fixes. Routed around here (not fixed -- out of this plan's `src/main` boundary, and
  // out of A1FIX-02's own scope) by calling `HttpKt`'s THIRD, non-vararg overload directly and fully
  // qualified -- `routes(java.util.List<RoutingHttpHandler>)` -- which never references `kotlin.Array<T>` at
  // all (confirmed via real `javap` against the unmodified http4k-core jar). `router.invoke(req)`, not
  // `router(req)`: `RoutingHttpHandler` is a real Kotlin class implementing `HttpHandler`
  // (`Function1<Request, Response>`) via inheritance, not a value already carrying Scala's own `apply` --
  // calling it requires Kotlin's own `invoke` member name, confirmed via the real compiler's own
  // "value router in object EventApi does not take parameters" diagnostic when `router(req)` was tried first.
  // `routes(...)` returns 404 with its own default body for any unmatched path -- verified against the real
  // captured GET /events/9999 -> 404 response below, so no explicit catch-all route is needed.
  private val router =
    org.http4k.routing.HttpKt.routes(
      java.util.List.of(
        "/health".bind(Method.GET).to((req: Request) => jsonResponse(OK, "OK")),
        "/events".bind(Method.POST).to((req: Request) => handleCreate(req.bodyString())),
        "/events".bind(Method.GET).to((req: Request) => handleList(Option(req.query("status")))),
        "/events/{id}".bind(Method.GET).to((req: Request) => handleGet(Option(req.path("id")).getOrElse(""))),
      ),
    )

  val handler: Request => Response = (req: Request) => router.invoke(req)

  // A1FIX-02 / verify.sh's own seventh fragment: a routing-DSL-EXCLUSIVE proof. `router`'s own runtime class
  // is the REAL, unmodified `org.http4k.routing.RoutingHttpHandler` -- a class the old hand-rolled
  // `Request`/`Method` matcher (a plain `scala.Function1` value) could never produce, since it never
  // constructed any http4k routing type at all. Printed once from `Main`, not asserted here.
  def routerClassName: String = router.getClass.getName

// === 4. The real http4k server above + a plain JDK client exercising EventApi end-to-end ==================

/** The client side -- deliberately plain `java.net.http.HttpClient` (JDK) as the HTTP TRANSPORT, real
 *  `okhttp3.RequestBody` for request-body construction. This file previously kept `java.net.http.HttpClient`
 *  here because constructing a real `OkHttpClient` (via its `Builder().build()`'s reachable closure) hit a
 *  `scala.MatchError: 162` (TASTY tag `APPLIEDtpt`) reading `okhttp3.Handshake` -- that whole A1 tag-
 *  confusion family (distinct from and unrelated to the `WebSocketListener` classfile-corruption bug v1.4
 *  Phase 30 already fixed) is now FIXED (v1.4 Phase 34.1, A1FIX-01). Swapping the actual transport to
 *  `OkHttpClient` is still NOT done here -- that is a separate change, out of A1FIX-02's own scope (routing
 *  dispatch only), and has not been re-measured since the fix landed. `build.sbt`'s `OkioReal` configuration
 *  (real, unmanaged `okio-jvm`, substituted in place of Kettle's own derived jar for `okhttp-jvm`'s
 *  transitive dependency) stays in place regardless -- it exists for the separate, still-real `okio.ByteString`
 *  finding `RequestBody.create`'s own overload resolution hits (34-03/README.md "What this found"), which
 *  this plan does not touch. The server's five routes (including query-string filtering) and the full
 *  success/failure exercise below are unchanged from the original OkHttp-based design -- only the HTTP
 *  transport library is different; request bodies are real, derived `okhttp3.RequestBody` instances. */
object HttpSection:
  def run(port: Int): List[String] =
    // `asServer` is a real Kotlin top-level extension function on `Function1<Request, Response>` --
    // Kettle derives it as a genuine Scala 3 `extension` method, whose SAM-conversion only applies to a
    // LAMBDA LITERAL at the call site, not to an already-built `scala.Function1` value -- wrapping
    // `EventApi.handler` in a fresh literal here is what makes it eligible.
    val server = ((req: Request) => EventApi.handler(req)).asServer(SunHttp(port)).start()
    try
      val client = HttpClient.newHttpClient()
      val base = s"http://localhost:$port"
      val results = mutable.ListBuffer.empty[String]

      def get(path: String): (Int, String) =
        val request = HttpRequest.newBuilder(URI.create(base + path)).GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        (response.statusCode(), response.body())

      var okBodyProofPrinted = false

      def post(path: String, jsonBody: String): (Int, String) =
        // BYTEARRAY-01/02 (ByteArray overload resolves) + ABSTRACT-01/02 (contentLength/isDuplex/isOneShot
        // are non-abstract) runtime proof, Phase 32 -- see RequestBodyConsumerProofTest for the ground-truth
        // call shape. The MediaType-first, bare-`null` overload never touches `okhttp3/MediaType.tasty`
        // (the SEPARATE, still-residual A1-family crash -- see README.md "What this found").
        val okBody = okhttp3.RequestBody.create(null, jsonBody)
        val okBodyProof = s"cl=${okBody.contentLength()} duplex=${okBody.isDuplex()} oneShot=${okBody.isOneShot()}"
        if !okBodyProofPrinted then
          results += s"okhttp3.RequestBody proof (ByteArray overload + previously-abstract methods) -> $okBodyProof"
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
    finally server.stop()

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
    HttpSection.run(8089).foreach(println)
    println()
    println("Done -- all four libraries above are real, unmodified jars straight from Maven Central,")
    println("substituted with Kettle-derived TASTY-carrying jars by ONE addSbtPlugin line. See README.md")
    println("\"What this found\" for the five original real Kettle engine gaps this example found (all now")
    println("fixed, v1.4 Phases 30-33) and the separate, still-residual constraints navigated around above.")
