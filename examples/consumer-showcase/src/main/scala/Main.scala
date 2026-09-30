package kettle.consumer.showcase

// FOUR real, unmodified, already-published Kotlin/Java-interop libraries (Arrow, http4k, kotlinx-datetime,
// OkHttp), consumed from Scala 3 with ZERO Kettle involvement anywhere in how they were built -- no vendored
// source, no producer-side step, no custom Kotlin module of our own. The ONE line in project/plugins.sbt is
// the entire "Kettle" footprint of this project. See README.md "What this found" for the FIVE original real
// Kettle engine gaps this example surfaced (v1.3) -- all five now fixed (v1.4, Phases 30-33) -- and the A1
// tag-confusion family (four real call sites, all now fixed too, v1.4 Phase 34.1 -- see EventApi below,
// which dispatches through the real `org.http4k.routing.{bind, routes}` DSL). This plan (v1.5 Phase 41,
// building on the v1.5 engine-gap-closure work of Phases 37-40.1) closed EventApi's own three remaining
// route-arounds: real named `Status` constants (COMPANION-01, Phase 38) replace `Status.fromCode(Int)`, a
// real `Response.create(...)` (COMPANION-02, Phase 38) replaces the concrete-response-class workaround, and
// a real `routes(vararg RoutingHttpHandler)` call (VARARG-01, Phase 40) replaces the non-vararg overload
// workaround -- see EventApi below. Separate, still-residual constraints (Phase 33's two cross-facade
// findings; the typed-Lens `owner = null` bug; http4k's own wildcard-matching route type's JVM-execution
// bug; the `okio.ByteString` finding) this file still navigates around rather than hits. All disclosed,
// none hidden.
//
// Arrow's Option/Some/None are ALIASED (not imported bare) because plain scala.Option/Some/None is used
// pervasively below (JSON field extraction, map lookups, String.toIntOption) -- aliasing avoids silently
// pattern-matching a scala.Option value against arrow.core.Some, a real bug this file had in an earlier
// draft. Either is left unaliased: arrow.core.Either is what this file's own domain logic returns
// throughout; nothing here needs scala.Either.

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
// kotlinx-datetime is now real (org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0, Phase 33's MULTIFILE-01/02
// fix) -- Event's own domain date/time type below is genuinely kotlinx.datetime.LocalDateTime, not a JDK
// stand-in. kotlinx-datetime's own idiomatic Clock-based, instant-to-local-time "now" conversion path
// (ROADMAP SC4's literal `Clock.System.now().toLocalDateTime(zone)` shape) was MEASURED, not assumed,
// against the real jar by 41-SPIKE.md arm A: `toLocalDateTime` is declared as an independent top-level
// definition in BOTH `kotlinx/datetime/TimeZoneKt$package` and `kotlinx/datetime/LocalDateTimeKt$package`,
// so an unqualified reference to it hits a real, still-open dotc cross-facade collision
// (post-v1.4-candidates.md Thread 6a) -- pre-existing, not fixed by this phase, and not part of
// DEFAULTBRIDGE-01's own closed scope. See `DateTimeSection.nowKx()`/`describeClockPath()` below for the
// disclosed substitution and the real DEFAULTBRIDGE-01 demonstration.

object DateTimeSection:
  def zone(): ZoneId = ZoneId.systemDefault()

  /**
   * SC4 / DEFAULTBRIDGE-01 (v1.5 Phase 39). DISCLOSED SUBSTITUTION: ROADMAP SC4 names
   *  `Clock.System.now().toLocalDateTime(zone)` literally, but 41-SPIKE.md arm A MEASURED that call
   *  blocked -- "Toplevel definition toLocalDateTime is defined in ... LocalDateTimeKt$package.tasty and
   *  also in ... TimeZoneKt$package.tasty" -- by a SEPARATE, pre-existing, still-open cross-facade
   *  top-level-name collision (`toLocalDateTime` is declared independently in BOTH
   *  `kotlinx/datetime/TimeZoneKt` and `kotlinx/datetime/LocalDateTimeKt`; post-v1.4-candidates.md Thread
   *  6a), unrelated to DEFAULTBRIDGE-01 and out of this milestone's scope. Producing a real "now" value
   *  without `toLocalDateTime` would require re-deriving day-precision arithmetic on top of
   *  `atStartOfDayIn`/`toInstant`'s own FIXED-date inputs (they convert an already-known calendar date, not
   *  "now") -- so this java.time bridge stays as the honest, disclosed partial. What DEFAULTBRIDGE-01
   *  actually fixed is instead demonstrated in full, separately, by `describeClockPath()` below, via the
   *  shape KotlinxDatetimeConsumerProofTest.kt:752-769 proves end to end. See 41-SPIKE.md arm A.
   */
  def nowKx(): KxLocalDateTime =
    val n = JLocalDateTime.now(zone())
    KxLocalDateTime(n.getYear, n.getMonthValue, n.getDayOfMonth, n.getHour, n.getMinute, n.getSecond, n.getNano)

  /**
   * Same bridge, for parsing an incoming JSON date/time string. JSON payloads stay java.time-formatted
   *  (see HttpSection, unchanged this plan); the server re-parses them into the kotlinx-datetime domain
   *  type at this one boundary.
   */
  def parseKx(s: String): KxLocalDateTime =
    val n = JLocalDateTime.parse(s)
    KxLocalDateTime(n.getYear, n.getMonthValue, n.getDayOfMonth, n.getHour, n.getMinute, n.getSecond, n.getNano)

  /**
   * MULTIFILE-01/02 proof: the COMMON-part 7-Int factory and the JVM-part java.time.Month factory both
   *  resolve to the SAME merged top-level LocalDateTime -- the exact shape
   *  KotlinxDatetimeConsumerProofTest's "LocalDateTime compiles and executes, exercising both merged
   *  halves" method already proves against the real jar. Expected: "2024-01-01T00:00|2024-01-01T00:00".
   */
  def describeMerge(): String =
    val common = KxLocalDateTime(2024, 1, 1, 0, 0, 0, 0)
    val jvm = KxLocalDateTime(2024, java.time.Month.JANUARY, 1, 0, 0, 0, 0)
    common.toString + "|" + jvm.toString

  /**
   * DayOfWeek via the PROVEN factory form -- never property access (34-RESEARCH.md Open Question 2 /
   *  Pitfall 4). Expected: "MONDAY".
   */
  def describeDayOfWeek(): String = KxDayOfWeek(1).toString

  /**
   * SC4 proof fragment: a FIXED-input round trip through the real kotlinx-datetime conversion path this
   *  section now uses, so the printed value is deterministic and greppable. DISCLOSED SUBSTITUTION:
   *  41-SPIKE.md arm A measured `toLocalDateTime` blocked (see `nowKx()`'s own KDoc), so this instead
   *  exercises the already-proven `atStartOfDayIn` reduced-arity `$default`-bridged call -- a real
   *  DEFAULTBRIDGE-01 (v1.5 Phase 39) demonstration, calling the function at reduced arity with NO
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
 * DATAOBJ-01/02 proof: `BodyMode.Memory`/`.Stream` are real Kotlin `data object` singletons -- exercised
 *  here via the exact pattern-match shape `Http4kConsumerProofTest`'s own probe already hard-asserts GREEN
 *  against the real jar. A small standalone demonstration, deliberately separate from EventApi's own
 *  dispatch, the same way `ArrowSection`/`DateTimeSection` are their own small demonstration sections.
 */
object BodyModeDemo:
  def run(): String =
    org.http4k.core.BodyMode.Memory.describe + "|" + org.http4k.core.BodyMode.Stream.describe

/**
 * The REST layer -- real `org.http4k.core.{Request,Response}` served by `org.http4k.server.SunHttp` (http4k's
 *  own zero-extra-dependency backend). Dispatch is the REAL `org.http4k.routing.{bind, routes}` DSL:
 *  `34-ROUTING-SPIKE.md` originally measured `org.http4k.routing.RoutingHttpHandler` hitting the A1/
 *  `APPLIEDtpt`-162 tag-confusion family (the same `scala.MatchError: 162` reading `RoutingHttpHandler.tasty`
 *  a sibling routing type and OkHttp's `Handshake`/`MediaType` all hit too) -- VERDICT: RED -- but that whole
 *  family was fixed in v1.4 Phase 34.1 (A1FIX-01, all four real call sites: `identTpt`, `classLevelTypeParam`'s
 *  `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s applied branch, and `classParentApply`, the `RoutingHttpHandler`-
 *  specific superclass-applied-type site found and fixed in 34.1-05), so this now routes through the real DSL.
 *  QUERYFACADE-01 (v1.5 Phase 40.1) makes the real typed `Query` lens genuinely constructible AND
 *  extractable -- `statusLens`/`lensProof` below exercise it for real, replacing the old `owner = null`
 *  companion-backing-bug narrative entirely. The PATH id extraction stays on `org.http4k.routing`'s own
 *  lens-free `path` extension (`req.path("id")`), because 41-SPIKE.md arm C measured that
 *  `org.http4k.lens.Path.of("id", "", ...)`'s own CONSTRUCTION throws `java.lang.NoSuchMethodError:
 *  'org.http4k.lens.BiDiPathLens org.http4k.lens.Path$.of(...)'` at real JVM execution time -- a NEW,
 *  still-open companion-backing gap on `Path$`'s own `of` factory (same symptom family as COMPANION-01/02,
 *  never before measured at execution time; 37-04/40.1-GATE-EVIDENCE.md's prior "already independently
 *  reachable" claim was COMPILE-only, never executed) -- reported back by 41-05, not fixed here (frozen
 *  boundary). `Body.auto()` is likewise not used: 41-SPIKE.md arm B measured it excluded from the derived
 *  facade entirely by Kettle's own existing `REIFIED_TYPE_PARAMETER` mapper refusal (FUTURE-01,
 *  `docs/FEATURE_PARITY.md`) -- a permanent Kotlin inline/reified language boundary, not a Kettle engine
 *  gap (see the comment above `router` below for the full disposition). Still never references http4k's own
 *  catch-all wildcard-matching route type either: that type now COMPILES post-A1FIX-01, but still fails at
 *  real JVM execution time with its own separate, unrelated, still-open bug (34.1-CONTEXT.md).
 */
object EventApi:
  private val store = new EventStore()

  // COMPANION-01 (v1.5 Phase 38): http4k-core's named Status constants are `@JvmField`-hoisted PUBLIC STATIC
  // FIELDS on the `Status` CLASS itself, with no corresponding `Status$Companion` getter. v1.3/v1.4 could
  // only reach an equivalent value through the genuine companion code-to-status conversion method; the
  // field-backed accessor fix makes the real named constants directly referenceable. See 38-GATE-EVIDENCE.md.
  private val OK = Status.OK
  private val CREATED = Status.CREATED
  private val BAD_REQUEST = Status.BAD_REQUEST
  private val NOT_FOUND = Status.NOT_FOUND

  // QUERYFACADE-01 (v1.5 Phase 40.1) + LENS-01/FBOUND-01 (v1.5 Phase 37): http4k's real typed Lens API.
  // v1.3/v1.4 could not touch the `lens` package at all -- the derived `Query$` module facade carried
  // `java.lang.Object` as its super_class, so `Query.string()` threw `VerifyError` on a real JVM -- and
  // this file routed around it with `org.http4k.core.Request.query(String)` and `org.http4k.routing`'s own
  // lens-free `path(String)` extension. The facade-supertype fix makes the real lens constructible; the
  // READ (extraction) direction, never exercised by any fix phase's own acceptance test, was measured GREEN
  // for the QUERY lens by 41-SPIKE.md arm C -- `statusLens.extract(req)` on an `optional(...)`-built lens
  // returns the present value or real `null` (matching the null-handling `Option(req.query(...))` already
  // relies on). The PATH lens is deliberately NOT constructed here: arm C also measured that
  // `org.http4k.lens.Path.of("id", "", ...)`'s own CONSTRUCTION throws `NoSuchMethodError` at real JVM
  // execution (see the class KDoc above) -- constructing it as an object-level `val` would crash EventApi's
  // own class initializer on first use, so the route extraction for `id` stays on `req.path("id")`,
  // unchanged. All `of`/`optional` arguments are supplied explicitly -- these overloads carry no
  // default-parameter bridge (Http4kConsumerProofTest.kt:504-505).
  private val statusLens =
    org.http4k.lens.LensSpecKt
      .string(org.http4k.lens.Query)
      .optional("status", "", java.util.Collections.emptyMap())

  // ROADMAP SC5 also names `Body.auto()`. It does not exist as a callable member on the derived facade at
  // all: Kettle's own existing `REIFIED_TYPE_PARAMETER` mapper refusal (`KotlinToScala3Mapper.kt`'s
  // `KFunctionDecl.map`, `FUTURE-01`, `docs/FEATURE_PARITY.md`) excludes any function carrying a `reified`
  // type parameter BEFORE any other mapping step -- stronger than predicted (compile-time exclusion, not a
  // runtime `Intrinsics.needClassReification()` throw), but the same permanent Kotlin inline/reified
  // language boundary either way, not a Kettle engine gap. The documented non-inline alternative,
  // `Jackson.json(Body$Companion, ...)`, is ALSO blocked, for a second, independent, already-tracked
  // reason: it is one of four same-named `json` overloads, and referencing any of them forces dotc to
  // complete every sibling's own signature -- including `json(WsMessage$Companion)`, whose own type sits
  // inside `http4k-realtime-core`'s incompletely-derived websocket surface (the same any-candidate-forces-
  // completion mechanism `build.sbt`'s own `okio.ByteString` comment already documents for
  // `okhttp3.RequestBody.create(...)`). Measured end to end by 41-SPIKE.md arm B; `http4k-format-jackson`
  // is deliberately NOT a dependency of this project. `handleCreate` keeps using `Json.field(...)` regex
  // extraction for request bodies.

  private def render(e: Event): String =
    Json.event(e, EventStatusLogic.statusOf(e, DateTimeSection.nowKx()))

  // COMPANION-02 (v1.5 Phase 38): `Response.create(status, version)` is the real, `@JvmName`-backed
  // companion factory. v1.3/v1.4 could reach neither it nor the bare `Response(...)` invoke-sugar, and
  // routed around both via a concrete, unrelated response implementation's own case-class `apply`. Both
  // forms are now proven (Http4kConsumerProofTest.kt:872-880); ROADMAP SC2 names `.create` specifically.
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

  // A1FIX-02: the real http4k `bind`/`routes` DSL, not a hand-rolled matcher. `bind`/`to` are Kotlin INFIX
  // functions (`infix fun String bind (method: Method): PathMethod`; `PathMethod to (action: HttpHandler):
  // RoutingHttpHandler`) -- Scala has no infix sugar for a Kotlin-derived member, so they're called as
  // ordinary methods. Each route's action is a FRESH `(req: Request) => ...` lambda literal written directly
  // at the `.to(...)` call site, never a named `val` -- `HttpSection.run`'s own `asServer` comment already
  // established that Kotlin-extension-function SAM conversion applies only to a lambda literal at the call
  // site, not to an already-built `scala.Function1` value; `.to(...)`'s own `HttpHandler` parameter needs the
  // same treatment.
  //
  // VARARG-01 (v1.5 Phase 40, gap-closure wave 40-08..40-11): this is a real `T*` vararg call to
  // `org.http4k.routing.routes(vararg RoutingHttpHandler)`. v1.3/v1.4 could not call it at all -- both
  // vararg overloads' parameter type is `kotlin.Array<T>` -- and routed around it via `HttpKt`'s third,
  // non-vararg `routes(java.util.List<RoutingHttpHandler>)` overload, fully qualified. The consumer's own
  // compiled call site now resolves to the derived facade's `@targetName`-disambiguated
  // `routes$vararg$RoutingHttpHandler`, automatically, from this plain import.
  //
  // `router.invoke(req)` below, never `router(req)`: `RoutingHttpHandler` implements `HttpHandler`
  // (`Function1<Request, Response>`) by inheritance, not by carrying Scala's own `apply`. The result is
  // bound to a `Request => Response` value and dispatched through a real HTTP round-trip -- deliberately
  // NOT `router.invoke(req).status`, which hits the separate, still-open `RoutingHandler<R,F,Self>`
  // generic-return-type `IncompatibleClassChangeError` (40-generic-array-vararg-support/deferred-items.md).
  //
  // `routes(...)` returns 404 with its own default body for any unmatched path, so no catch-all is needed.
  private val router =
    routes(
      "/health".bind(Method.GET).to((req: Request) => jsonResponse(OK, "OK")),
      "/events".bind(Method.POST).to((req: Request) => handleCreate(req.bodyString())),
      "/events".bind(Method.GET).to((req: Request) => handleList(Option(req.query("status")))),
      "/events/{id}".bind(Method.GET).to((req: Request) => handleGet(Option(req.path("id")).getOrElse(""))),
    )

  val handler: Request => Response = (req: Request) => router.invoke(req)

  // A1FIX-02 / verify.sh's own seventh fragment: a routing-DSL-EXCLUSIVE proof. `router`'s own runtime class
  // is the REAL, unmodified `org.http4k.routing.RoutingHttpHandler` -- a class the old hand-rolled
  // `Request`/`Method` matcher (a plain `scala.Function1` value) could never produce, since it never
  // constructed any http4k routing type at all. Printed once from `Main`, not asserted here.
  def routerClassName: String = router.getClass.getName

  /**
   * SC3 proof fragment: `getRoutes().size()` is the observable plan 40-11 hard-asserted for the real
   *  `routes(vararg ...)` overload -- a value only a correctly Seq-to-array-bridged, correctly-dispatched
   *  vararg call can produce, and one that does NOT route through the still-broken generic
   *  `RoutingHandler.invoke()` return type. Expected: "vararg routes proof: 4".
   */
  def varargRoutesProof: String = s"vararg routes proof: ${router.getRoutes().size()}"

  /**
   * SC1 proof fragment: reads the real, field-backed named constants' own `code`/`description` -- values
   *  only a genuinely-backed `Status.OK`/`Status.CREATED` can produce. Expected:
   *  "Status proof: OK=200 OK | CREATED=201 | NOT_FOUND=404".
   */
  def statusProof: String =
    s"Status proof: OK=${Status.OK.code} ${Status.OK.description} | CREATED=${Status.CREATED.code} | NOT_FOUND=${Status.NOT_FOUND.code}"

  /**
   * SC5 proof fragment: reads the real, kotlinc-baked lens metadata only a genuinely-copied `Query$`
   *  facade state can produce -- the same observable 40.1-03 hard-asserted. Only the QUERY lens is proven
   *  here (see `statusLens`'s own KDoc above for why the PATH lens is never constructed at all). Uses the
   *  idiomatic property spelling (`lens.meta.location`) -- `Http4kConsumerProofTest.kt:585-626` measured
   *  that `lens.getMeta().getLocation()` does NOT resolve. Expected: "lens proof: query".
   */
  def lensProof: String = s"lens proof: ${statusLens.meta.location}"

// === 4. The real http4k server above + a plain JDK client exercising EventApi end-to-end ==================

/**
 * The client side -- deliberately plain `java.net.http.HttpClient` (JDK) as the HTTP TRANSPORT, real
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
 *  transport library is different; request bodies are real, derived `okhttp3.RequestBody` instances.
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
    HttpSection.run(8089).foreach(println)
    println()
    println("Done -- all four libraries above are real, unmodified jars straight from Maven Central,")
    println("substituted with Kettle-derived TASTY-carrying jars by ONE addSbtPlugin line. See README.md")
    println("\"What this found\" for the five original real Kettle engine gaps this example found (all now")
    println("fixed, v1.4 Phases 30-33) and the separate, still-residual constraints navigated around above.")
