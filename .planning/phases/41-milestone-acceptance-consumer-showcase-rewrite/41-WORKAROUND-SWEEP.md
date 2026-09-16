# Phase 41 Plan 01 -- Full workaround sweep of Main.scala and Describe.scala

**Swept:** 2026-09-16
**Method:** both files read end to end (405 + 51 lines), plus the two mandated greps below, plus every hit
read in its surrounding comment block.

```
cd examples/consumer-showcase/src/main/scala
grep -n "Routed around\|routed around\|route-around\|workaround\|blocked\|residual\|navigat\|instead of\|not fixed\|fully qualified\|fully-qualified" Main.scala Describe.scala
grep -n "java\.util\.\|java\.time\.\|fromCode\|MemoryResponse\|MemoryBody\|HttpKt\|\.invoke(" Main.scala Describe.scala
```

`Describe.scala` (51 lines) contains no workaround, route-around, or blocked-comment site at all -- every
`given`/`extension` in it is a plain, real-API display helper (`BodyMode.Memory`/`.Stream` pattern match,
`Either`/`Ior`/`Option` case matches). It is not rewritten by any wave of this phase.

## Inventory

| # | file:line | what it does instead | what it routes around | in scope for Phase 41? | owning plan |
|---|-----------|----------------------|------------------------|--------------------------|--------------|
| 1 | Main.scala:202-205 (comment 194-201) | Constructs each `Status` via the companion **method** `Status.fromCode(Int)` (200/201/400/404) instead of referencing the real named constants `Status.OK`/`.CREATED`/`.BAD_REQUEST`/`.NOT_FOUND` | The derived TASTY models http4k's `@JvmField`-hoisted PUBLIC STATIC FIELDS on the `Status` class as companion-object methods, so referencing them by name compiles but throws `NoSuchMethodError: org.http4k.core.Status org.http4k.core.Status$.OK()` at runtime (COMPANION-01, Phase 38, now Validated) | YES (SC1) | 41-02 |
| 2 | Main.scala:219-223 (comment 210-218) | Builds every JSON response via the concrete `MemoryResponse(status, headers, body, "HTTP/1.1")` case-class `apply` instead of `Response.create(...)`/`Response(status, version)` invoke-sugar | Both `Response(status, version)` (compiles, throws `NoSuchMethodError` at runtime -- an unbacked derived `apply` alias) and `Response.create(...)`/`Response.Companion.create(...)` (don't compile at all) were unusable (COMPANION-02, Phase 38, now Validated) | YES (SC2) | 41-02 |
| 3 | Main.scala:277-285 (comment 252-276) | Dispatches via `org.http4k.routing.HttpKt.routes(java.util.List.of(h1, h2, h3, h4))`, the third, non-vararg, fully-qualified overload | Both `routes(vararg RoutingHttpHandler)` and `routes(vararg Pair<Method, HttpHandler>)` are declared with a `kotlin.Array<T>` parameter, hitting the (at the time) unresolved generic-array vararg gap -- direct `T*` syntax could not be used at all (VARARG-01, Phase 40 gap-closure wave 40-08..40-11, now Validated) | YES (SC3) | 41-02 |
| 4 | Main.scala:79-88 (comment 75-78) | `nowKx()`/`parseKx(s)` manually decompose a `java.time.LocalDateTime` (`java.time.LocalDateTime.now(zone())` or `.parse(s)`) into its seven `Int` fields and reassemble them via `KxLocalDateTime`'s all-`Int` factory constructor, instead of using kotlinx-datetime's own idiomatic `Clock.System.now().toLocalDateTime(zone)` conversion | Phase 33's OverloadMarker + cross-facade collision findings blocked the idiomatic Clock-based path at the time this comment was written; this plan's own Task 2 (arm A) re-measures whether `toLocalDateTime` specifically is reachable today and records `VERDICT A` | YES (SC4) | 41-03 (branches on `41-SPIKE.md` VERDICT A) |
| 5 | Main.scala:282-283 (comment block 177-190) | `handleList`/`handleGet` extract query/path values via `org.http4k.routing`'s own lens-free `Option(req.query("status"))` / `Option(req.path("id"))` extensions instead of the typed `Lens` API (`Query.string().optional(...)`, `Path.of(...)`, `Body.auto()`) | A separate `org.http4k.lens.*` emission bug (`owner = null` threading gap, `IllegalArgumentException` at emission time) blocked the typed Lens API entirely at the time this comment was written; QUERYFACADE-01 (Phase 40.1) fixed the construction/injection/introspection half but EXTRACTION (read) was never measured by any committed test, and `Body.auto()` needs an artifact never derived before -- this plan's own Task 2 (arm C) and Task 3 (arm B) resolve both and record `VERDICT C`/`VERDICT B` | YES (SC5) | 41-03 (branches on `41-SPIKE.md` VERDICT B and VERDICT C) |
| 6 | Main.scala:335 (comment 330-334) | Constructs every request body via the MediaType-first, bare-`null` overload `okhttp3.RequestBody.create(null, jsonBody)` | The alternate, non-`null` `MediaType`-first overload would resolve `okhttp3.MediaType.tasty`, historically hitting the A1 tag-confusion family (`scala.MatchError: 162`) -- now fixed by A1FIX-01 (Phase 34.1) for `Handshake`/`MediaType`/`Wildcard`'s own compile half, but this specific call site was never re-measured after that fix landed | NO -- this is `okio.ByteString`/`OkioReal`'s own still-open, unmeasured residual item, tracked since v1.4 Phase 34-03 and explicitly named "unmeasured, needs a real re-check" in `README.md`'s own "What this found" section (not one of this milestone's five ROADMAP gaps; `41-CONTEXT.md`'s phase boundary is the five named gaps plus whatever the sweep finds that IS in scope -- this finding predates and is independent of all five) | -- (out of scope) |
| 7 | Main.scala:297-310 (comment, `HttpSection` header) | Uses `java.net.http.HttpClient` (JDK) as the actual HTTP request-issuing transport; only `okhttp3.RequestBody` construction is real OkHttp | Historically, constructing a real `OkHttpClient` (via `Builder().build()`'s reachable closure) hit the same A1 tag-confusion family reading `okhttp3.Handshake` -- now fixed (A1FIX-01), but swapping the transport itself was never re-attempted after the fix landed | NO -- explicit v1.4 Phase 34-03 scope decision (transport-vs-body-construction split), not one of this milestone's five gaps; the comment itself states this is "a separate change, out of A1FIX-02's own scope ... has not been re-measured since the fix landed" | -- (out of scope) |
| 8 | Main.scala:287 | `val handler: Request => Response = (req: Request) => router.invoke(req)` -- calls the routing result via Kotlin's own `invoke` member name, wrapped in a fresh Scala lambda literal, rather than direct application | Not a route-around of a Kettle defect -- `RoutingHttpHandler` is a real Kotlin class implementing `HttpHandler` via inheritance, so Scala must call `.invoke(...)` by name (confirmed by the real compiler's own "does not take parameters" diagnostic when bare `router(req)` was tried); this is required Kotlin-interop shape, not a workaround | NO -- ordinary Kotlin-interop calling convention (the same SAM-conversion-needs-a-lambda-literal shape `HttpSection.run`'s own `asServer` comment already documents elsewhere in this file), not a route-around of any engine defect; must be preserved as-is by 41-02's SC3 rewrite (only the `routes(...)` construction line changes, not this dispatch line) | -- (out of scope) |
| 9 | Main.scala:287 (same site as #8, distinct risk) | `router.invoke(req)`'s return value is assigned to a typed `Request => Response` value; no `.status`/other member is chained directly off the raw `invoke()` result anywhere in this file | `RoutingHandler<R,F,Self>.invoke(Request): R`'s own class-level generic return type trips a real, separate, still-open `IncompatibleClassChangeError` when a member is chained directly off its raw result (found by plan 40-11, `deferred-items.md` under `.planning/phases/40-generic-array-vararg-support/`) -- this file's current call site does NOT trip it (per `41-CONTEXT.md`'s own "Known non-blocking findings to navigate" section), but any of waves 2/3's rewrites must not introduce a new direct `.invoke(...).status`-shaped chain | NO -- not a current workaround (the current code is already immune), but flagged here per `41-CONTEXT.md`'s own instruction to check during the rewrite rather than rediscover mid-phase; `deferred-items.md`'s entry is the tracking anchor, not a new finding | -- (out of scope; guardrail for 41-02/41-03) |
| 10 | Main.scala:96 | `KxLocalDateTime(2024, java.time.Month.JANUARY, 1, 0, 0, 0, 0)` -- a `java.time.Month`-typed factory overload, used deliberately alongside the plain all-`Int` factory | Not a route-around at all -- this is `describeMerge()`'s own deliberate MULTIFILE-01/02 demonstration (the JVM-specific overload of a multi-file-merged `LocalDateTime`, proving Phase 33's fix), the intended positive proof, not an avoidance of a broken path | NO -- this IS the fix's own proof call, not a workaround; already real, unmodified API usage exercising a real overload on purpose | -- (out of scope) |

## Stale-comment inventory

Comment blocks in `Main.scala` that state a constraint or workaround as current fact, and that become FALSE
(fully or partially, pending `41-SPIKE.md`'s VERDICT A/B/C) once waves 2 and 3 land -- 41-02/41-03 must
rewrite these, and 41-04's README rewrite depends on knowing exactly which claims changed:

- **Lines 3-12 (file-header block).** Currently says the file "still navigates around" five/four residual
  findings via workarounds that this phase closes (SC1-3 unconditionally; SC4/SC5 conditionally, pending
  `41-SPIKE.md`). Must be rewritten to reflect the phase-41 end state, not the phase-34.1 end state.
- **Lines 64-78 (`DateTimeSection` section header + `nowKx`/`parseKx` doc comment).** States the idiomatic
  Clock-based path "is blocked today" -- must be rewritten per `VERDICT A`, either to describe the real
  `Clock.System.now().toLocalDateTime(zone)` path (GREEN) or to explicitly disclose the still-open collision
  and the substituted demonstration (RED), never left claiming "blocked" unconditionally once a real
  measurement exists.
- **Lines 177-190 (`EventApi` section header, the Lens-avoidance block).** States the typed Lens API is
  "STILL not usable" -- must be rewritten per `VERDICT C` (and `VERDICT B` for `Body.auto()` specifically),
  since QUERYFACADE-01 already fixed the construction/injection half this comment predates.
- **Lines 194-201 (SC1's `Status.fromCode` comment).** Must be removed/rewritten once 41-02 swaps to real
  `Status.OK`/sibling constants -- the `NoSuchMethodError` this comment describes no longer applies to the
  rewritten call site.
- **Lines 210-218 (SC2's `MemoryResponse` comment).** Must be removed/rewritten once 41-02 swaps to real
  `Response.create(...)`.
- **Lines 252-276 (SC3's `HttpKt.routes(java.util.List.of(...))` comment, the longest block in the file).**
  Must be removed/rewritten once 41-02 swaps to real `routes(h1, h2, h3, h4)` `T*` dispatch -- note lines
  270-274's `router.invoke(req)` explanation (row #8 above) is NOT part of what becomes stale; only the
  vararg-blocked portion (263-269) does.
- **Line 404 (`Main.main`'s closing `println`).** References "the five original real Kettle engine gaps ...
  and the separate, still-residual constraints navigated around above" -- must be updated once SC4/SC5's
  actual disposition (GREEN or a disclosed PARTIAL) is known, so the printed summary stays truthful.

Rows #6, #7, #8, #9, #10 above are each cited by their own concrete reason and are NOT stale-comment sites --
they describe residual/intentional/immune states this phase does not change, so their comments stay accurate
as-is.
</content>
