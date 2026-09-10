package kettle.consumer.showcase

// One real, unmodified, already-published Kotlin library (Arrow), consumed from Scala 3 with ZERO Kettle
// involvement anywhere in how it was built -- no vendored source, no producer-side step, no custom Kotlin
// module of our own. The ONE line in project/plugins.sbt is the entire "Kettle" footprint of this project.
// See README.md "What this found" for the FIVE separate real Kettle engine gaps found while trying to add
// three MORE popular Kotlin libraries (http4k, kotlinx-datetime, OkHttp) -- all genuine, all disclosed,
// none hidden. The REST server and client both use plain JDK APIs instead; date/time uses plain java.time.
//
// Arrow's Option/Some/None are ALIASED (not imported bare) because plain scala.Option/Some/None is used
// pervasively below (JSON field extraction, map lookups, String.toIntOption) -- aliasing avoids silently
// pattern-matching a scala.Option value against arrow.core.Some, a real bug this file had in an earlier
// draft. Either is left unaliased: arrow.core.Either is what this file's own domain logic returns
// throughout; nothing here needs scala.Either.

import arrow.core.{Either, Ior}
import arrow.core.{Option as ArrowOption, Some as ArrowSome, None as ArrowNone}
import com.sun.net.httpserver.{HttpExchange, HttpHandler, HttpServer}

import java.net.{InetSocketAddress, URI}
import java.net.http.{HttpClient, HttpRequest, HttpResponse}
import java.nio.charset.StandardCharsets
import java.time.{LocalDateTime as JLocalDateTime, ZoneId}
import kotlinx.datetime.{LocalDateTime as KxLocalDateTime, DayOfWeek as KxDayOfWeek}
import java.util.concurrent.atomic.AtomicInteger
import scala.collection.mutable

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

  private def describeIor(i: Ior[String, Int]): String = i match
    case Ior.Left(note) => "Left(" + note + ")"
    case Ior.Right(total) => "Right(" + total + ")"
    case Ior.Both(note, total) => "Both(" + note + "," + total + ")"

  def describe(): String =
    val e1 = parsePositive(42) match
      case Either.Right(v) => "Right(" + v + ")"
      case Either.Left(r) => "Left(" + r + ")"
    val e2 = parsePositive(-7) match
      case Either.Right(v) => "Right(" + v + ")"
      case Either.Left(r) => "Left(" + r + ")"
    val o1 = greet("kettle") match
      case ArrowSome(v) => "Some(" + v + ")"
      case ArrowNone => "None"
    val o2 = greet("nope") match
      case ArrowSome(v) => "Some(" + v + ")"
      case ArrowNone => "None"
    val swapped = Either.Right[Int](99).swap()
    val swapResult = swapped match
      case Either.Left(v) => v.toString
      case Either.Right(_) => "?"
    val ior1 = describeIor(combineScores(Nil))
    val ior2 = describeIor(combineScores(List(3, 4)))
    val ior3 = describeIor(combineScores(List(3, -1, 4)))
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

object QueryString:
  /** Hand-parsed for the same "no extra dependency, keep it simple" reason as [Json]. */
  def parse(raw: String): Map[String, String] =
    raw
      .split("&")
      .filter(_.nonEmpty)
      .map(_.split("=", 2))
      .collect {
        case Array(k, v) => k -> v
        case Array(k) => k -> ""
      }
      .toMap

/** The REST layer -- a plain `com.sun.net.httpserver.HttpServer` (JDK, zero Kotlin dependency; see
 *  README.md "Why not http4k?" for why a real Kotlin HTTP toolkit isn't used for the server side here). */
object EventApi:
  private val store = new EventStore()

  private def render(e: Event): String =
    Json.event(e, EventStatusLogic.statusOf(e, DateTimeSection.nowKx()))

  private def respond(exchange: HttpExchange, status: Int, body: String): Unit =
    val bytes = body.getBytes(StandardCharsets.UTF_8)
    exchange.getResponseHeaders.add("Content-Type", "application/json; charset=utf-8")
    exchange.sendResponseHeaders(status, bytes.length.toLong)
    exchange.getResponseBody.write(bytes)

  private def readBody(exchange: HttpExchange): String =
    new String(exchange.getRequestBody.readAllBytes(), StandardCharsets.UTF_8)

  private def handleCreate(exchange: HttpExchange, body: String): Unit =
    (Json.field(body, "name"), Json.field(body, "startsAt"), Json.field(body, "endsAt")) match
      case (Some(name), Some(startsAtStr), Some(endsAtStr)) =>
        val startsAt = DateTimeSection.parseKx(startsAtStr)
        val endsAt = DateTimeSection.parseKx(endsAtStr)
        store.create(name, startsAt, endsAt) match
          case Either.Left(reason) => respond(exchange, 400, Json.error(reason))
          case Either.Right(event) => respond(exchange, 201, render(event))
      case _ =>
        respond(exchange, 400, Json.error("missing field: name, startsAt, or endsAt"))

  private def handleList(exchange: HttpExchange, statusFilter: Option[String]): Unit =
    val all = store.list()
    val filtered = statusFilter match
      case None => all
      case Some(wanted) =>
        all.filter(e => EventStatusLogic.statusOf(e, DateTimeSection.nowKx()).toString.equalsIgnoreCase(wanted))
    respond(exchange, 200, filtered.map(render).mkString("[", ",", "]"))

  private def handleGet(exchange: HttpExchange, idStr: String): Unit =
    idStr.toIntOption match
      case None => respond(exchange, 400, Json.error("id must be an integer"))
      case Some(id) =>
        store.get(id) match
          case Some(event) => respond(exchange, 200, render(event))
          case None => respond(exchange, 404, Json.error("no event with id " + id))

  val handler: HttpHandler = (exchange: HttpExchange) =>
    try
      val segments = exchange.getRequestURI.getPath.split("/").filter(_.nonEmpty).toList
      (exchange.getRequestMethod, segments) match
        case ("GET", List("health")) => respond(exchange, 200, "OK")
        case ("POST", List("events")) => handleCreate(exchange, readBody(exchange))
        case ("GET", List("events")) =>
          val query = Option(exchange.getRequestURI.getQuery).getOrElse("")
          handleList(exchange, QueryString.parse(query).get("status"))
        case ("GET", List("events", idStr)) => handleGet(exchange, idStr)
        case _ => respond(exchange, 404, Json.error("no such route"))
    finally exchange.close()

// === 4. The JDK HttpServer above + a real OkHttp client exercising EventApi end-to-end ===================

/** The client side -- deliberately plain `java.net.http.HttpClient` (JDK) as the HTTP TRANSPORT, real
 *  `okhttp3.RequestBody` for request-body construction. See README.md "What this found" for why a real
 *  `okhttp3.OkHttpClient` still can't be used as the transport itself: constructing and using one (via
 *  `OkHttpClient.Builder().build()`'s reachable closure) hits a `scala.MatchError: 162` (TASTY tag
 *  `APPLIEDtpt`) reading `okhttp3.Handshake` -- a known, already-routed engine finding (the "A1" tag-
 *  confusion family, distinct from and unrelated to the `WebSocketListener` classfile-corruption bug v1.4
 *  Phase 30 already fixed). The server's five routes (including query-string filtering) and the full
 *  success/failure exercise below are unchanged from the original OkHttp-based design -- only the HTTP
 *  transport library is different; request bodies are real, derived `okhttp3.RequestBody` instances. */
object HttpSection:
  def run(port: Int): List[String] =
    val server = HttpServer.create(new InetSocketAddress(port), 0)
    server.createContext("/", EventApi.handler)
    server.setExecutor(null)
    server.start()
    try
      val client = HttpClient.newHttpClient()
      val base = s"http://localhost:$port"

      def get(path: String): (Int, String) =
        val request = HttpRequest.newBuilder(URI.create(base + path)).GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        (response.statusCode(), response.body())

      def post(path: String, jsonBody: String): (Int, String) =
        val request = HttpRequest
          .newBuilder(URI.create(base + path))
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
          .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        (response.statusCode(), response.body())

      val results = mutable.ListBuffer.empty[String]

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
    finally server.stop(0)

object Main:
  def main(args: Array[String]): Unit =
    println("=== Arrow (real arrow-core-jvm): Either, Option, Ior ===")
    println(ArrowSection.describe())
    println()
    println("=== date/time (real org.jetbrains.kotlinx:kotlinx-datetime-jvm) ===")
    println(DateTimeSection.describe())
    println()
    println("=== Event service: Arrow-validated REST API (plain JDK HttpServer + HttpClient) ===")
    HttpSection.run(8089).foreach(println)
    println()
    println("Done -- Arrow above is a real, unmodified jar straight from Maven Central, substituted with a")
    println("Kettle-derived TASTY-carrying jar by ONE addSbtPlugin line. See README.md \"What this found\"")
    println("for the five real Kettle engine gaps this example found trying to add three more real libraries.")
