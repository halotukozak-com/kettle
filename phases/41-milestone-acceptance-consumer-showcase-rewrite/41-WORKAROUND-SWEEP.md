# Phase 41 Full Workaround Sweep

Read `examples/consumer-showcase/src/main/scala/Main.scala` (all 405 lines) and `Describe.scala` (all 51
lines) end to end, cross-referenced against `README.md`'s "What this found" (lines 86-211) and
`41-CONTEXT.md`'s locked "full sweep" decision. Systematic greps run first (see the plan's own `<action>`
block) turned up every candidate; each is read in its surrounding comment block below, not just by pattern
match. Zero edits made to `Main.scala`/`Describe.scala` in this task.

`Describe.scala` carries no workarounds of its own -- it is a small, self-contained type class + string
interpolator with no library-avoidance call sites. Every row below is in `Main.scala`.

| # | file:line | what it does instead | what it routes around | in scope for Phase 41? | owning plan |
|---|-----------|----------------------|------------------------|--------------------------|-------------|
| 1 | Main.scala:202-205 | Calls `Status.fromCode(200)` / `.fromCode(201)` / `.fromCode(400)` / `.fromCode(404)` instead of the named `Status.OK` / `.CREATED` / `.BAD_REQUEST` / `.NOT_FOUND` constants | The pre-fix companion-backing gap where the derived TASTY modeled `@JvmField`-hoisted static fields as companion-object methods, throwing `java.lang.NoSuchMethodError: org.http4k.core.Status org.http4k.core.Status$.OK()` at runtime (COMPANION-01, Phase 38) | YES (SC1) | 41-02 |
| 2 | Main.scala:219-223 | Constructs responses via the concrete `MemoryResponse(status, java.util.Collections.emptyList(), emptyBody, "HTTP/1.1")` data-class `apply` instead of `Response.create(status, "HTTP/1.1")` | The pre-fix gap where `Response`'s invoke-style `apply` compiled but threw `NoSuchMethodError` at runtime, and `Response.create(...)`/`Response.Companion.create(...)` didn't even compile (COMPANION-02, Phase 38) | YES (SC2) | 41-02 |
| 3 | Main.scala:277-285 | Dispatches via the fully-qualified, non-vararg third overload `org.http4k.routing.HttpKt.routes(java.util.List.of(h1, h2, h3, h4))` instead of a direct `routes(h1, h2, h3, h4)` `T*` vararg call | The pre-fix generic `kotlin.Array<T>` representability gap that blocked BOTH of `org.http4k.routing`'s real vararg `routes(...)` overloads entirely (VARARG-01, Phase 40, fully closed via the 40-08..40-11 gap-closure wave) | YES (SC3) | 41-02 |
| 4 | Main.scala:79-88 (`DateTimeSection.nowKx`/`parseKx`) | Manually bridges `java.time.LocalDateTime`'s getters (`getYear`/`getMonthValue`/.../`getNano`) into `kotlinx.datetime.LocalDateTime` via the all-Int factory constructor, instead of `Clock.System.now().toLocalDateTime(zone)` | The still-open, never-directly-re-measured cross-facade `toLocalDateTime` name collision between `LocalDateTimeKt` and `TimeZoneKt` (`post-v1.4-candidates.md` Thread 6a) -- DEFAULTBRIDGE-01 (Phase 39) fixed a narrower `$default`/`OverloadMarker` problem, not this one | YES (SC4) | 41-03 (call shape gated on `41-SPIKE.md` VERDICT A) |
| 5 | Main.scala:282-283 | Extracts request data via the lens-free `Option(req.query("status"))` / `Option(req.path("id")).getOrElse("")` extension functions instead of `org.http4k.lens.LensSpecKt.string(Query).optional(...)` / `Path.of(...)` | The pre-fix `Query$` facade `owner = null` companion-backing bug that threw `IllegalArgumentException` at emission time for any typed-Lens construction (QUERYFACADE-01, Phase 40.1) -- construction is now fixed, but the EXTRACTION (read) direction this call site actually needs was never exercised by any committed test | YES (SC5) | 41-03 (extraction call shape gated on `41-SPIKE.md` VERDICT C) |
| 6 | Main.scala:152-167 (`Json` object) / no `Body.auto()` reference anywhere in the file | Hand-rolls a minimal regex-based JSON field-extractor/encoder (`Json.string`/`Json.field`/`Json.event`/`Json.error`) instead of a typed `Body.auto[Event]()` lens round-trip | `Body.auto()`'s own artifact-availability gap -- it is not a `http4k-core` member at all (confirmed via direct `javap`), requires the never-before-derived `http4k-format-jackson` artifact, and its inline/reified JVM shape is independently at risk (see `41-RESEARCH.md` Pitfall 2) | YES (SC5) | 41-03 (disposition gated on `41-SPIKE.md` VERDICT B; note: `Body.auto()` is only the THIRD of SC5's three named call sites -- `Query.string()`/`Path.of()` are the other two, rows 5 and this row's Path half; replacing the hand-rolled `Json` object wholesale, even if VERDICT B is GREEN, is Claude's Discretion territory for 41-03, not mandated by this sweep) |
| 7 | Main.scala:335 (`HttpSection.post`) | Constructs `okhttp3.RequestBody.create(null, jsonBody)` -- the bare-`null`, `MediaType`-omitting overload -- instead of the `MediaType`-first overload | The still-real `okio.ByteString implements Comparable<ByteString>` A1-family manifestation, reached merely by RESOLVING (not even calling) the `MediaType`-first overload cluster, which forces dotc to complete every candidate's parameter types including the derived `okio/ByteString.tasty` | NO -- tracked since v1.4 Phase 32/34-03 as a residual, unmeasured-since-A1FIX-01 finding in `README.md`'s "What this found" (the `okio.ByteString` bullet) and `build.sbt`'s own `OkioReal` Ivy-configuration comment block; not one of this milestone's five ROADMAP gaps |
| 8 | Main.scala:297-310, 318-319 (`HttpSection`, transport) | Uses `java.net.http.HttpClient` (JDK) as the actual HTTP-issuing transport instead of a real `okhttp3.OkHttpClient` | The pre-A1FIX-01 `scala.MatchError: 162` (TASTY tag `APPLIEDtpt`) reading `okhttp3.Handshake`, reachable through `OkHttpClient.Builder()`'s own closure | NO -- Main.scala's own header comment (lines 297-303) names this explicitly as "a separate change, out of A1FIX-02's own scope (routing dispatch only), and has not been re-measured since the fix landed"; no requirement ID covers a transport swap, and it is not one of this milestone's five ROADMAP gaps |
| 9 | Main.scala:277-287 (`router.invoke(req)`) | Dispatches the real `RoutingHttpHandler` by calling `router.invoke(req)`, assigned directly to a `Request => Response`-typed `val handler` | Nothing -- this is the correct, required Kotlin-interop call for a Kotlin-derived `Function1`-implementing class (`RoutingHandler`'s own `invoke` member name), confirmed by the real compiler's own "does not take parameters" diagnostic when bare `router(req)` was tried first; flagged here only as a trap-avoidance note | NO -- `router.invoke(req)` here is never immediately chained with `.status`, so it does NOT hit the real, separate, non-VARARG-01 `RoutingHandler<R,F,Self>.invoke(Request): R` `IncompatibleClassChangeError` documented in `.planning/phases/40-generic-array-vararg-support/deferred-items.md`; 41-02/41-03 must not introduce a NEW immediately-chained `.invoke(...).status` call anywhere, including inside any rewritten `EventApi` route action |
| 10 | Main.scala (`EventApi`, `HttpSection`) -- no reference to `org.http4k.core.Wildcard` anywhere | Never uses http4k's own wildcard/catch-all route-matching type at all; `routes(...)`'s own default 404 body covers every unmatched path today | `org.http4k.core.Wildcard`'s own separate, still-open real-JVM-execution bug (`34.1-CONTEXT.md`: the value's own stale-default `Object.toString()` instead of the real Kotlin `data object` singleton's `"Wildcard"` string) | NO -- avoidance is incidental (no catch-all route exists in this file to reach `Wildcard` at all), the bug is `34.1-CONTEXT.md`'s own still-open finding unrelated to this milestone's five gaps, and introducing a wildcard route is out of this phase's scope |

## Stale-comment inventory

Comment blocks that document a NOW-FALSE (post-Wave-2/3) state of the world once 41-02/41-03 land. 41-02
owns rows 1-3 below (SC1/SC2/SC3); 41-03 owns rows 4-6 (SC4/SC5); 41-04's README rewrite depends on knowing
exactly which claims changed, in addition to the rewritten `Main.scala` comments themselves.

1. **Main.scala:3-12 (file-header block).** Currently frames the file as exercising "the separate,
   still-residual constraints (Phase 33's two cross-facade findings; the typed-Lens `owner = null` bug;
   http4k's own wildcard-matching route type's JVM-execution bug; the `okio.ByteString` finding) this file
   still navigates around". Once SC4/SC5 land (fully or partially per the spike verdicts), the Lens `owner =
   null` bug clause is stale (QUERYFACADE-01 already fixed construction; this plan's own spike measures
   extraction) and the cross-facade `toLocalDateTime` clause needs to name the ACTUAL measured outcome, not
   a generic "Phase 33" citation. 41-02/41-03 must rewrite this.

2. **Main.scala:64-70 (`DateTimeSection` section header).** States "kotlinx-datetime's idiomatic Clock-based,
   instant-to-local-time 'now' conversion path is blocked today (Phase 33's OverloadMarker + cross-facade
   collision findings)". False the moment 41-03 lands SC4 in either its GREEN or disclosed-substitution RED
   form -- must be rewritten to state the measured outcome, not "blocked today".

3. **Main.scala:75-78 (`nowKx` doc comment).** "kotlinx-datetime's own idiomatic Clock-based, instant-to-
   local-time conversion path is blocked today (Phase 33's OverloadMarker + cross-facade collision findings;
   see README.md 'What this found')" -- same staleness as #2, at the specific call site being replaced.

4. **Main.scala:177-190 (`EventApi` object header).** States the typed Lens API "is a SEPARATE, unrelated,
   still-open `owner = null` companion-backing bug, not part of the A1 family" and that path parameters
   "instead come from `org.http4k.routing`'s own lens-free `path` extension". False once 41-03 lands SC5 --
   must cite QUERYFACADE-01 (Phase 40.1) as the fix and the real Lens extraction call shape used.

5. **Main.scala:194-201 (`EventApi`'s `OK`/`CREATED`/`BAD_REQUEST`/`NOT_FOUND` comment block).** States the
   companion-backing `NoSuchMethodError` finding and that it is "not fixed -- out of this frozen phase's
   `src/main` boundary" -- false once 41-02 lands SC1; must be rewritten to name COMPANION-01/Phase 38 as the
   fix, matching 41-02-PLAN.md's own must-have.

6. **Main.scala:210-218 (`jsonResponse`'s `MemoryResponse` comment block) and Main.scala:252-276 (the
   `routes(vararg ...)`/`HttpKt.routes(java.util.List.of(...))` comment block).** Both state their respective
   finding is "not fixed -- out of this frozen phase's `src/main` boundary" -- false once 41-02 lands SC2/SC3;
   must be rewritten to name COMPANION-02/Phase 38 and VARARG-01/Phase 40 (40-08..40-11 gap-closure wave) as
   the fixes.

Rows 7-10's own NO-scoped findings (`okio.ByteString`, the JDK `HttpClient` transport, `router.invoke(req)`'s
trap-avoidance, and `Wildcard`) are each already accurately described where they appear in `Main.scala`
today (lines 297-310, 334) and do NOT need rewriting by 41-02/41-03/41-04 -- they remain true after the
rewrite and should stay, possibly with a small cross-reference update once 41-04's README rewrite lands.
