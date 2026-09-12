# Phase 34: Milestone Acceptance — Research

**Researched:** 2026-09-10
**Domain:** sbt example-project rewrite (Scala 3 consumer of real http4k/kotlinx-datetime/OkHttp jars via `kettle-sbt-plugin`); no Kettle engine (`src/main`) work
**Confidence:** HIGH for library coordinates, proven call shapes, and one critical newly-confirmed blocker; MEDIUM for the exact minimal http4k-routing wiring (flagged, needs a cheap Wave-0 spike before committing)

<user_constraints>
## User Constraints (from CONTEXT.md)

34-CONTEXT.md does not use the standard `## Decisions` / `## Claude's Discretion` / `## Deferred Ideas`
headers — it uses `## Phase Boundary`, `## Implementation Decisions`, and `## Canonical References`. The
content below is copied verbatim from those sections since they carry the same locked-decision weight.

### Locked Decisions (from `## Implementation Decisions`, verbatim)

> **Restore all three previously-JDK-workaround sections** (http4k REST server, kotlinx-datetime for the event
> service's date/time handling, OkHttp for the REST client) to their originally-intended real libraries — the
> README's own "What this found" section documents the ORIGINAL FOUR-library intent; this phase fulfills it,
> modulo the known residual constraints above (which existed before and are unrelated to the five FIXED gaps).
>
> **Each of the four fixed constructs must be demonstrably exercised at runtime**, not just present in a
> dependency: a real `data object` (e.g. http4k's `BodyMode.Memory` or similar, from the real
> `Http4kConsumerProofTest`-proven set), a real multi-file-class-derived type (kotlinx-datetime's
> `LocalDate`/`LocalDateTime`/`DayOfWeek`, per Phase 33's own proof set), a `ByteArray`-taking overload (real
> `okhttp3.RequestBody.create(...)`, per Phase 32's proven call shapes), and a previously-wrongly-abstract
> method (e.g. `RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()`, per Phase 32's fix) — each traceable
> to the exact real-library shape already validated in `kettle-testkit`'s own consumer-proof tests
> (`Http4kConsumerProofTest`, `KotlinxDatetimeConsumerProofTest`, `RequestBodyConsumerProofTest`,
> `OkHttpConsumerProofTest`). Reuse those exact proven call shapes rather than re-discovering them from
> scratch — they're the ground truth for "what compiles and runs" against these real jars today.
>
> **README rewrite, not just build changes.** The "What this found" section (5 gaps, 4 now fixed) needs
> updating to reflect the NEW state: which gaps are now fixed (with the fixing phase named), which residual
> gaps remain and why they're being navigated around rather than hit (the A1 family + Phase 33's two new
> findings, all already documented in `.planning/research/post-v1.4-candidates.md` and
> `.planning/research/unsupported-construct-triage.md` — cite those, don't re-derive). This mirrors how
> `arrow-showcase`'s own README treats its findings — disclosure-first, not silent.
>
> **Where verification runs.** This is an sbt-based example (`kettle-sbt-plugin`, not `kettle-testkit`) —
> follow `run.sh`'s existing three-step pattern (publish Kettle modules → publish sbt plugin → `sbt run`) as
> the acceptance mechanism, matching v1.0 Phase 8 / v1.2 Phase 24's own precedent for this exact example
> project. No new kettle-testkit consumer-proof test is needed here — the example project itself IS the proof.
>
> **Gate scope**: this phase REVERTS to the full blanket both-legs gate (per ROADMAP.md — the dependency-
> scoped gate's last scheduled use was Phase 33). No `src/main` changes are expected in ANY Kettle module this
> phase (frozen — this phase only touches the example project), so the closing plan's gate is primarily a
> final full-milestone regression confirmation, not a change-scoped one.

### Known Residual Constraints (from `## Phase Boundary`, verbatim — navigate, do not fix)

> - **The A1 family (`APPLIEDtpt`/162 tag confusion)** — blocks http4k's typed `Lens` API entirely
>   (`org.http4k.lens.LensExtractor`/`LensInjector`/`BiDiLens`, refused not just crashing) and crashes on
>   `okhttp3.MediaType` (any Scala subclass of `okhttp3.RequestBody` that reaches `contentType(): MediaType`).
>   The example's http4k usage should avoid the typed-Lens API (use ordinary path/body parsing instead,
>   mirroring how `Http4kConsumerProofTest`/`RequestBodyConsumerProofTest` already route around it); OkHttp
>   `RequestBody` usage should avoid triggering `MediaType.tasty` loading if possible, or explicitly document
>   the constraint if it can't be avoided (e.g. use `RequestBody.create(String, ByteArray)`-shaped calls that
>   don't force a `contentType()` override in a NEW Scala subclass).
> - **Phase 33's two new findings**: cross-facade top-level name collision (avoid referencing kotlinx-datetime
>   members that resolve through `UtcOffset`, e.g. `offsetIn`/`offsetAt`, or cross-facade colliding names like
>   `toLocalDateTime` called ambiguously — stick to `LocalDate`/`LocalDateTime`/`DayOfWeek`/`Month`/`LocalTime`
>   member access patterns already proven in `KotlinxDatetimeConsumerProofTest`); the unexposed
>   `OverloadMarker`/`$default` bridge (avoid kotlinx-datetime functions gated behind it, e.g.
>   `TimeZoneKt.atStartOfDayIn`/`toInstant`/`localDateTimeToInstant` — use `TimeZone.of(...)` construction and
>   simple `LocalDate`/`LocalDateTime` arithmetic instead, which Phase 33's own consumer proof already
>   confirmed works).
> - **Phase 33's `enumCaseValDef()` gap** (from Phase 31/32's routed findings) and Phase 32's `generic
>   kotlin.Array<T>` gap — unlikely to surface given the example's planned usage shape, but keep in mind if
>   a compile error appears in an unexpected place.

**IMPORTANT — this list is incomplete.** This research surfaced a fourth, more severe, already-routed
residual constraint CONTEXT.md's list omits — see "CRITICAL FINDING" below and Open Question 1. It is not a
new (sixth) v1.4 gap; Phase 30's own `30-GATE-EVIDENCE.md` already routed it forward **by name, to Phase 34**
— this research is the first to connect that routing to this phase's actual planning.

### Deferred / Out of Scope
No explicit "Deferred Ideas" section exists in 34-CONTEXT.md. Scope exclusions are stated in `## Phase
Boundary`: "**Unfrozen this phase**: none expected... If it uncovers a residual gap not already covered by
Phases 30-33, that is a v1.5 candidate to route by name, NOT folded in here." No `src/main` changes are
expected in any Kettle module.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| EXAMPLE-01 | `examples/consumer-showcase/` updated to use REAL http4k, kotlinx-datetime, OkHttp instead of today's JDK workarounds, running successfully end-to-end on a real JVM | This document's "Standard Stack" (verified coordinates), "Architecture Patterns" (exact Main.scala rewrite shape per section), "Code Examples" (literally reusable proven snippets from the four consumer-proof tests), and "Common Pitfalls" (the OkHttp-transport blocker + http4k-routing risk) together specify the minimal, real, verified rewrite. "Validation Architecture" maps EXAMPLE-01 to the literal `./run.sh` acceptance command. |
</phase_requirements>

## Summary

Phase 34 does not touch any Kettle engine module — it is a rewrite of one example project
(`examples/consumer-showcase/`), an sbt project with a single `addSbtPlugin` line, currently using
`java.time`/`com.sun.net.httpserver.HttpServer`/`java.net.http.HttpClient` as JDK stand-ins for
kotlinx-datetime/http4k/OkHttp respectively (only Arrow survived v1.3's real-library attempt intact). The
four Phase 30-33 fixes are all closed and validated; this phase's job is to prove they hold together in this
real project, not to fix anything further.

The four "fixed constructs" CONTEXT.md requires exercising at runtime are all already proven, with exact
compilable/executable code shapes, in `kettle-testkit`'s four consumer-proof tests — this research's primary
contribution is extracting those exact shapes (Maven coordinates, exact overloads, exact member names) so the
plan can copy them rather than re-derive them, and — critically — measuring one real, previously
under-examined risk CONTEXT.md's own "known residual constraints" list does not name: **`okhttp3.OkHttpClient`
itself cannot be constructed/used as an HTTP transport today** — a real, already-measured, already-routed
(Phase 30, by name, to Phase 34) `scala.MatchError: 162` crash reading `okhttp3/Handshake.tasty`, reached the
moment anything resolves `okhttp3.Call`'s `execute(): Response` return type. This means OkHttp can genuinely
supply the REST client's `RequestBody` construction (the ByteArray-overload + previously-abstract-method
proof CONTEXT.md asks for) but **cannot** genuinely replace `java.net.http.HttpClient` as the request-issuing
transport without hitting a real, unresolved crash — the plan must architect around this explicitly and
disclose it in the rewritten README, not silently attempt full OkHttp transport and get stuck mid-plan.

A second, lower-confidence risk this research surfaced independently (via `javap` against the real,
resolved `http4k-core-6.58.0.0.jar` already cached on this machine): `org.http4k.routing.RoutingHttpHandler`
(the type `bind`/`routes` produce) has the exact class-parent-position applied-generic-type shape
(`extends RoutingHandler<Response, Filter, RoutingHttpHandler>`) that the ALREADY-crashing `Wildcard`
(`implements SimpleRange<*>`) has — the same A1/`APPLIEDtpt` family CONTEXT.md's constraint list already
names for Lens/MediaType. This has NOT been measured either way (no existing consumer-proof test compiles
against `org.http4k.routing.*`) — flagged as Open Question 1's second half, with a cheap Wave-0 verification
spike recommended before committing to http4k's `bind`/`routes` DSL.

**Primary recommendation:** copy the four proven call shapes verbatim into `Main.scala` (BodyMode pattern
match, `LocalDateTime`/`DayOfWeek` factory constructors, `RequestBody.create(...)` MediaType-first overloads,
`.contentLength()`/`.isDuplex()`/`.isOneShot()`), keep `java.net.http.HttpClient` as the literal transport
(OkHttp supplies real `RequestBody` construction only), run a cheap compile-only Wave-0 spike against the
already-resolvable http4k-core/kotlinx-datetime-jvm/okhttp-jvm jars to confirm the exact wiring before
rewriting `Main.scala` in full, and write the README's "What this found" section to disclose both the
already-fixed four gaps (naming Phases 30-33) and the still-residual ones (A1/Lens/MediaType, Phase 33's two
findings, and this research's OkHttpClient-transport finding — all pre-existing, all already routed to v1.5,
none newly discovered by Phase 34 itself).

## User Constraints
(see `<user_constraints>` above — this section intentionally left as a pointer per the template; do not
duplicate the full block twice.)

## Standard Stack

### Core — the three real libraries, exact resolved coordinates

| Library | Coordinate | Version | Confirmed via |
|---------|-----------|---------|----------------|
| http4k-core | `org.http4k:http4k-core` | `6.58.0.0` | `kettle-testkit/build.gradle.kts`'s `http4kProbe` (Phase 31), reused unmodified through Phase 34's own research; jar physically present in this machine's Gradle cache (`~/.gradle/caches/modules-2/files-2.1/org.http4k/http4k-core/6.58.0.0/`), inspected directly with `javap`/`unzip` for this research |
| kotlinx-datetime-jvm | `org.jetbrains.kotlinx:kotlinx-datetime-jvm` | `0.8.0` | `kettle-testkit/build.gradle.kts`'s `kotlinxDatetimeProbe` (Phase 33) |
| okhttp-jvm | `com.squareup.okhttp3:okhttp-jvm` | `5.5.0` | `kettle-testkit/build.gradle.kts`'s `okhttpProbe` (Phase 30), transitively resolves `com.squareup.okio:okio-jvm:3.18.1` |
| kotlin-stdlib | `org.jetbrains.kotlin:kotlin-stdlib` | `2.4.0` | Already in `consumer-showcase/build.sbt` for Arrow; all three probes above independently resolve the SAME `2.4.0` — no version-skew risk |

All three are the exact, already-Maven-Central-resolved, already-`javap`-measured versions this milestone's
own regression tests derive and compile against — **do not float any of them**. All three are already
`-jvm`-suffixed (http4k-core is not multiplatform so carries no suffix; kotlinx-datetime-jvm and okhttp-jvm
are explicit JVM-variant artifact names), matching the SAME "no Gradle-variant-selection-ambiguity" pattern
`build.sbt`'s own comment already documents for `arrow-core-jvm` (sbt/Ivy has no Gradle attribute-based
variant selection — naming the JVM artifact directly sidesteps that entirely). MEDIUM confidence that sbt/
Coursier resolves them exactly as cleanly as Gradle already does (not yet measured under sbt specifically —
`run.sh`'s own execution is the confirming measurement this phase performs).

**`libraryDependencies` addition (build.sbt):**
```scala
libraryDependencies ++= Seq(
  "io.arrow-kt" % "arrow-core-jvm" % "2.2.3",
  "org.jetbrains.kotlin" % "kotlin-stdlib" % "2.4.0",
  "org.http4k" % "http4k-core" % "6.58.0.0",
  "org.jetbrains.kotlinx" % "kotlinx-datetime-jvm" % "0.8.0",
  "com.squareup.okhttp3" % "okhttp-jvm" % "5.5.0",
)
```
No new resolvers, no new sbt plugins, no `project/plugins.sbt` change — all three resolve from Maven Central,
the same default resolver Arrow already uses.

### How derivation actually happens (mechanism, not just coordinates)

`kettle-sbt-plugin`'s `KettleClasspathOverride.substitute` (`kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/
KettleClasspathOverride.scala`) walks the FULL resolved classpath and, for every `.jar` that is NOT on the
`kotlin-runtime` denylist and DOES carry `@kotlin.Metadata`, derives it independently via a forked
`ConsumerMain` (one Kettle derivation per jar, each with the FULL original classpath as resolution roots) —
**not** a single combined derivation. Confirmed by reading the file directly (no assumption): this is
auto-detection, not an opt-in list — adding the three coordinates above to `libraryDependencies` is
sufficient; no per-library Kettle configuration is needed anywhere in this project (matches how Arrow already
works today with zero extra config).

One consequence worth noting explicitly: `okhttp-jvm`'s own transitive `okio-jvm` ALSO carries Kotlin
metadata and will ALSO be auto-derived (a jar Phase 30-32's own tests deliberately keep as an
UNDERIVED sibling classpath entry in their own narrower unit-test harness — `RequestBodyConsumerProofTest`
only ever derives the ONE jar under test via `DerivedJarAssembler.assemble(plainJar = okhttpJvmJar, ...)`,
treating okio as pass-through). In the real sbt project, `okio-jvm` genuinely gets its own independent
derivation pass. This is not expected to be a problem (the proven `okhttp3.RequestBody.create(...)` call
shapes in the consumer-proof tests already call real Okio methods, e.g. `okio.ByteString.encodeUtf8(...)`,
against an UNDERIVED `okio-jvm` and it works — most likely because that specific member is `@JvmStatic` and
resolves via plain Java interop with no TASTY needed at all) but is untested with a DERIVED okio-jvm
specifically — low-risk, flagged for awareness only, not an Open Question requiring action.

### Alternatives considered

| Instead of | Could use | Tradeoff |
|------------|-----------|----------|
| `okhttp3.OkHttpClient`/`Call`/`execute()` as the real HTTP transport | Keep `java.net.http.HttpClient` as transport, use `okhttp3.RequestBody` only for body construction | The ONLY viable option today — see "Common Pitfalls" #1. Not a preference, a measured necessity. |
| http4k `routing` DSL (`bind`/`routes`) for dispatch | A hand-rolled dispatcher over `org.http4k.core.{Request,Response,Method,Status}` only, mirroring today's manual `segments match { ... }` structure | Only needed IF the Wave-0 spike (Open Question 1) finds `RoutingHttpHandler` crashes; keep the DSL if the spike is clean — simpler code, and `bind`/`routes` are the idiomatic http4k shape. |
| http4k typed `Lens` API (`Path.of`, `Body.string(...).toLens()`, `Query.of`) | Plain `req.uri.path` string parsing (path params), `req.bodyString()` (body), `req.query("name")` (query string) | REQUIRED, not optional — `LensExtractor`/`LensInjector`/`BiDiLens` are refused at derivation (`ENCLOSING_CLASS_TYPE_PARAM_BOUND`), not merely crashing; any reference to `org.http4k.lens.*` in `Main.scala` will fail to compile because those types were never derived. |

## Architecture Patterns

### Recommended `Main.scala` restructuring (minimal, section-by-section)

The existing file already has clean per-library sections (`ArrowSection`, `DateTimeSection`, the domain
model, `EventApi`, `HttpSection`). Keep that structure; swap implementations section-by-section, matching
CONTEXT.md's "minimal footprint, no speculative generalization" instruction:

1. **`ArrowSection`** — unchanged. Already real, already working.

2. **`DateTimeSection` → kotlinx-datetime, with an explicit `java.time` bridge for "now"/arithmetic.**
   kotlinx-datetime's idiomatic "get current time" path (`Clock.System.now().toLocalDateTime(TimeZone...)`)
   is NOT usable today — `toLocalDateTime` is one of Phase 33's own two routed findings (collides with
   `TimeZoneKt`'s own `toLocalDateTime`, AND several of the `Clock`/`TimeZone` conversion helpers are gated
   behind the unexposed `OverloadMarker` bridge). The event service's actual domain type (`Event.startsAt`/
   `endsAt`) should be `kotlinx.datetime.LocalDateTime` (this is what "exercises the fixed multi-file-class
   construct… in real runtime code paths" per CONTEXT.md's own bar), but "now" and date arithmetic
   (`plusDays`, `plusMinutes`) should stay on `java.time.LocalDateTime` internally, bridged via the proven
   all-`Int` constructor at the boundary:
   ```scala
   def nowKx(): kotlinx.datetime.LocalDateTime =
     val n = java.time.LocalDateTime.now()
     kotlinx.datetime.LocalDateTime(n.getYear, n.getMonthValue, n.getDayOfMonth, n.getHour, n.getMinute, n.getSecond, n.getNano)
   ```
   `compareTo` (used by `EventStatusLogic.statusOf`) works directly on `kotlinx.datetime.LocalDateTime`
   (it implements `Comparable`, an ordinary interface method, unrelated to the collision/OverloadMarker
   defects) — no bridge needed there. Exercise `DayOfWeek` via the PROVEN factory-call shape
   (`kotlinx.datetime.DayOfWeek(1)`, not a `someDate.dayOfWeek` PROPERTY access — see Open Question 2 for
   why the property form is unverified and riskier).

3. **`EventApi`/server → `org.http4k.core.{Request,Response,Status,Method}` + `org.http4k.server.SunHttp`.**
   `SunHttp` is a REAL class already inside `http4k-core` itself (confirmed via `unzip -l` on the real jar —
   `org/http4k/server/SunHttp.class`, `SunHttpServerKt.class`) — **no separate http4k server-engine
   dependency needed** (no `http4k-server-jetty`/`-undertow`/etc.); it is http4k's own zero-extra-dependency
   backend, itself built on `com.sun.net.httpserver` under the hood. This is the minimal-footprint choice:
   swap the HANDLER TYPE from `com.sun.net.httpserver.HttpHandler` to http4k's
   `Request => Response` function type, keep the manual segment-based routing logic (`exchange.getRequestURI`
   → `request.uri.path`), and swap the backend wiring from raw `HttpServer.create(...)` to
   `handler.asServer(SunHttp(port)).start()` (the `asServer` extension function, confirmed present:
   `Http4kServerKt.asServer(Function1<Request,Response>, ServerConfig): Http4kServer`).
   Use `BodyMode.Memory` explicitly SOMEWHERE real (either as an actual server-config knob if http4k's
   `SunHttp`/`ServerConfig` exposes one, or — simplest, safest, and EXACTLY the proven shape — a small
   standalone demonstration function reusing `Http4kConsumerProofTest`'s own pattern-match verbatim, the
   same way `ArrowSection`/`DateTimeSection` already are small demonstration sections separate from the
   REST wiring). Do NOT use `org.http4k.core.Wildcard` (recorded-not-hard-asserted in its own proof test —
   known A1-family risk, not required by CONTEXT.md, which names `BodyMode.Memory` specifically).
   **Routing mechanism is Open Question 1** — see below before committing to `bind`/`routes`.

4. **`HttpSection` (client) → OkHttp `RequestBody` construction, `java.net.http.HttpClient` transport (kept).**
   Build the JSON POST body via the proven overload
   (`okhttp3.RequestBody.create(null, jsonBody)`, MediaType-first `null`), read its `.contentLength()`/
   `.isDuplex()`/`.isOneShot()` (all proven non-abstract, safe to call) to satisfy the "previously-wrongly-
   abstract method… exercised at runtime" bar, then hand the JSON STRING itself (not the `RequestBody`
   object) to `java.net.http.HttpRequest.BodyPublishers.ofString(jsonBody)` exactly as today — `RequestBody`
   is constructed and inspected for real, at runtime, in the real request path; it does not need to be the
   literal transport mechanism to satisfy CONTEXT.md's bar (which only names `RequestBody.create(...)` and
   the three previously-abstract methods, never `OkHttpClient`/`Call`/`execute()`). See Common Pitfalls #1
   for why `okhttp3.OkHttpClient` itself must NOT be constructed.

### Anti-patterns to avoid
- **Constructing `okhttp3.OkHttpClient` or calling anything that returns `okhttp3.Call`/`Response`** — crashes
  today, real evidence quoted in Common Pitfalls #1. Not a style choice; a hard, measured blocker.
- **Any `org.http4k.lens.*` reference** (`Path.of`, `Query.of`, `Body.string(...).toLens()`, `BiDiLens`) —
  refused at derivation, not merely crashing; will not compile at all.
- **Subclassing `okhttp3.RequestBody` in Scala** (e.g. to build a streaming body) — forces completing
  `contentType(): MediaType`, which crashes on `okhttp3/MediaType.tasty` (`RequestBodyConsumerProofTest`
  method 5, hard-measured). Use the companion `create(...)` factory only, never `extends okhttp3.RequestBody`.
- **`kotlinx.datetime.Clock.System.now().toLocalDateTime(...)`, `TimeZoneKt.atStartOfDayIn`/`toInstant`/
  `localDateTimeToInstant`, or any `offsetIn`/`offsetAt`** — all independently confirmed broken (Phase 33's
  two routed findings). Use the `java.time`-bridge pattern in Architecture Patterns #2 instead.
- **`org.http4k.core.Wildcard`** — not required by CONTEXT.md, recorded-not-hard-asserted in its own proof
  test due to the A1 family; `BodyMode.Memory` is the safe, already-hard-asserted-GREEN choice for the
  data-object proof point.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "Which http4k/kotlinx-datetime/OkHttp call shapes actually compile+execute against Kettle-derived TASTY" | A fresh investigation from scratch | The exact snippets already in `Http4kConsumerProofTest.kt`, `KotlinxDatetimeConsumerProofTest.kt`, `RequestBodyConsumerProofTest.kt` | These are real, committed, `-Werror`-compiled, real-JVM-executed, already-passing proofs — re-deriving them risks re-discovering the SAME pitfalls (Lens refusal, MediaType crash, OverloadMarker gate, cross-facade collision) the hard way, mid-rewrite, with no test harness to isolate the failure. |
| A README "What this found" rewrite structure | Freehand | `examples/feature-showcase/README.md`'s own `### What this found` section (verified to exist and use the exact same disclosure-first pattern) — see Open Question 3 for why `arrow-showcase`'s README (CONTEXT.md's named precedent) cannot be used, it doesn't exist | Keeps the milestone's own established "disclosure over silence" convention consistent across all three example READMEs. |

## Common Pitfalls

### Pitfall 1 (CRITICAL, HIGH confidence): `okhttp3.OkHttpClient` cannot be used as an HTTP transport today

**What goes wrong:** Any Scala reference that forces resolving `okhttp3.Call.execute()`'s return type
(`Response`) — which includes the ordinary, idiomatic `client.newCall(request).execute()` call pattern, and
even the bare `new okhttp3.OkHttpClient.Builder().build()` construction alone, since building the client
forces completing `OkHttpClient`'s own member signatures (`newCall(): Call`), which forces completing
`Call.execute(): Response`, which forces completing `Response`'s own member `handshake: Handshake?` — crashes
real dotc while reading `okhttp3/Handshake.tasty`:
```
Could not read definition method execute in .../okhttp-jvm-derived.jar(okhttp3/Call.tasty). Caused by:
dotty.tools.dotc.core.UnpicklingError: Could not read definition class Response in
  .../okhttp-jvm-derived.jar(okhttp3/Response.tasty). Caused by:
dotty.tools.dotc.core.UnpicklingError: Could not read definition class Handshake in
  .../okhttp-jvm-derived.jar(okhttp3/Handshake.tasty). Caused by:
scala.MatchError: 162 (of class java.lang.Integer)
```
(quoted verbatim from `.planning/phases/30-corrupted-classfile-root-cause-fix/evidence/
30-02-okhttp-builder-probe-scala-3.8.4.txt`, reproduced identically on the 3.3.8 leg).

**Why it happens:** the same `APPLIEDtpt`/162 tag-confusion family (A1) that blocks http4k's `Lens` API and
crashes on `okhttp3.MediaType` — `Handshake` is a THIRD, independent emission site for the same underlying
`kettle-tasty-emitter` pickler defect, reached via a completely different code path (`Call`→`Response`, not
subclassing).

**Why this is not a new v1.4 gap and not something Phase 34 should try to fix:** `30-GATE-EVIDENCE.md` §
"Out-of-scope findings routed forward" #1 already names this exact defect and explicitly states: *"Routed
to: Phase 34 (`examples/consumer-showcase`'s real-OkHttp acceptance will hit it — `Handshake` sits directly
in `OkHttpClient.Builder().build()`'s reachable closure) and a v1.5 candidate."* Phase 30 already root-caused
and routed this forward BY NAME to this exact phase — nine months before this research document existed.
CONTEXT.md's own "known residual constraints" list (the A1 family bullet) mentions Lens and MediaType but
does not explicitly restate the Handshake/`OkHttpClient` consequence — this research closes that gap.

**How to avoid:** do not construct `okhttp3.OkHttpClient` anywhere in `Main.scala`. Use `okhttp3.RequestBody`
(the companion `create(...)` factory — proven safe, see Code Examples) to build request bodies and to
demonstrate the previously-wrongly-abstract methods, but keep `java.net.http.HttpClient` as the actual
request-issuing transport (exactly as it is today, unchanged). Document this explicitly in the rewritten
README's "What this found" section — this is a residual, ALREADY-KNOWN, ALREADY-ROUTED (not new) finding;
frame it that way, quoting `30-GATE-EVIDENCE.md`'s own routing language, not as a fresh Phase-34 discovery.

**Warning signs:** any compile error mentioning `okhttp3/Handshake` alongside `scala.MatchError: 162` —
if this appears, it is this exact pre-existing, already-routed defect, not a Phase-34 regression.

### Pitfall 2 (MEDIUM confidence, unverified): http4k's `routing` DSL may hit the same A1 family

**What goes wrong (potential, not confirmed):** `org.http4k.routing.RoutingHttpHandler` — the type
`bind`/`routes` (the idiomatic http4k dispatch combinators) produce — has, per direct `javap` inspection of
the real `http4k-core-6.58.0.0.jar` performed for this research, the SAME class-parent-position applied-type
shape the already-crashing `Wildcard` has:
```
public final class org.http4k.routing.RoutingHttpHandler
    extends org.http4k.routing.RoutingHandler<org.http4k.core.Response, org.http4k.core.Filter, org.http4k.routing.RoutingHttpHandler>
```
vs. the confirmed-crashing `Wildcard`:
```
data object Wildcard : SimpleRange<*>   // -> implements org.http4k.core.SimpleRange<java.lang.Object> at the classfile level
```
Both are class-level `extends`/`implements` clauses naming an APPLIED (parameterized) type — the documented
trigger shape for `UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND` / the `Http4kWildcardProbe`'s
`scala.MatchError: 162`.

**Why this is only MEDIUM confidence, not a confirmed blocker:** the trigger conditions measured so far
(`Wildcard`'s star-projected `SimpleRange<*>`, `MediaType`'s abstract-method return type,
`Handshake`'s nested-field type) are narrower and more varied than "any class with an applied parent type" —
ordinary enums (`Method extends java.lang.Enum<Method>`, an F-bounded applied superclass, ALSO measured via
`javap` for this research) are known-working (enum support has been solid since v1.0), so the bug is not
simply "any applied class-parent type crashes." No existing consumer-proof test compiles Scala source against
`org.http4k.routing.*` at all — this is a genuine, unmeasured gap, not a known-good or known-bad fact.

**How to avoid / verify:** before committing to the `bind`/`routes` DSL for `EventApi`'s dispatch, run a
cheap, isolated Wave-0 compile-only spike (reusing `Http4kConsumerProofTest`'s own `derive()`/
`ConsumerJarOracle.compileAgainst` pattern, or even a throwaway scratch probe) against a minimal snippet like:
```scala
import org.http4k.core.{Request, Response, Status, Method}
import org.http4k.routing.{bind, routes}
object RoutingSpike {
  def run(): String = {
    val h = routes("/health" bind Method.GET to { _: Request => Response(Status.OK) })
    h(Request(Method.GET, "/health")).status.code.toString
  }
}
```
If this compiles and runs, use `bind`/`routes` freely (idiomatic, less code). If it hits the SAME
`scala.MatchError: 162` pattern, fall back to a HAND-ROLLED dispatcher over bare `Request`/`Response`/
`Method`/`Status` (pattern-matching `request.uri.path`/`request.method` manually, mirroring today's JDK
`segments match { ... }` structure) — `Request`/`Response`/`Status`/`SunHttp` themselves all measured with
SIMPLE (non-parameterized) class-parent shapes via `javap` for this research and are lower-risk. Either way,
this is a five-minute check, not a phase-derailing investigation, and should happen FIRST, before the full
`EventApi` rewrite — mirrors this project's own "ground-truth before implementation" convention.

### Pitfall 3: kotlinx-datetime's idiomatic "now"/arithmetic path is blocked
Already covered under Architecture Patterns #2 and the "known residual constraints" — restated here as a
pitfall because it's easy to reach for the ergonomic `Clock.System.now().toLocalDateTime(tz)` one-liner out
of habit; it is broken (Phase 33's OverloadMarker + cross-facade-collision findings), and the failure mode
(a missing-argument error, THEN a singleton-vs-class type mismatch if you try to pass the marker explicitly)
does not look like an obvious "this API isn't supported" error at first glance.

### Pitfall 4: `LocalDate.dayOfWeek`/similar extension-PROPERTY access may be refused (unverified either way)
`KotlinxDatetimeConsumerProofTest`'s own DayOfWeek probe deliberately uses the FACTORY form
(`kotlinx.datetime.DayOfWeek(1)`), never `someDate.dayOfWeek` (property-access form). Given the ALREADY
-confirmed `isoDayNumber` extension-property refusal (PRE-EXISTING, `33-RESEARCH.md` Pitfall 4 — "extension
property (has a receiver type) is not representable"), `dayOfWeek` accessed as a property on `LocalDate`
may hit the SAME class of refusal. Not measured either way by this research. See Open Question 2 — prefer
the proven factory-call form; if property-style access is wanted, verify it compiles before relying on it.

## Code Examples

Verified, already-passing patterns to reuse VERBATIM (adjusted only for package/object naming to fit
`Main.scala`) — sources cited are the real files in this repository, not external docs.

### 1. `data object` proof — `BodyMode.Memory`/`.Stream` (Source: `Http4kConsumerProofTest.kt`, hard-asserted GREEN)
```scala
private def describeBodyMode(m: org.http4k.core.BodyMode): String = m match {
  case org.http4k.core.BodyMode.Memory => "memory"
  case org.http4k.core.BodyMode.Stream => "stream"
}
// describeBodyMode(BodyMode.Memory) + "|" + describeBodyMode(BodyMode.Stream) == "memory|stream"
```

### 2. Multi-file-class proof — `LocalDateTime`/`DayOfWeek` (Source: `KotlinxDatetimeConsumerProofTest.kt`, hard-asserted GREEN)
```scala
val common = kotlinx.datetime.LocalDateTime(2024, 1, 1, 0, 0, 0, 0)                    // common-part factory
val jvm    = kotlinx.datetime.LocalDateTime(2024, java.time.Month.JANUARY, 1, 0, 0, 0, 0) // jvm-part factory
// common.toString + "|" + jvm.toString == "2024-01-01T00:00|2024-01-01T00:00"
kotlinx.datetime.DayOfWeek(1).toString // == "MONDAY"
```

### 3. `ByteArray`-overload proof — `RequestBody.create(...)` (Source: `RequestBodyConsumerProofTest.kt`, hard-asserted GREEN)
```scala
val bs = Array[Byte](1, 2, 3, 4, 5)
val a = okhttp3.RequestBody.create(null, "hello")                           // MediaType?, String
val c = okhttp3.RequestBody.create(null, bs)                                // MediaType?, ByteArray
val e = okhttp3.RequestBody.create(null, bs, 0, 5)                          // MediaType?, ByteArray, Int, Int
// contentLength() on each == 5; MediaType is passed as bare `null`, never given a member selection
// (this is what keeps this call shape from touching okhttp3/MediaType.tasty at all)
```

### 4. Previously-wrongly-abstract-method proof — `.contentLength()`/`.isDuplex()`/`.isOneShot()` (Source: same test, same instances)
```scala
a.contentLength()  // proven non-abstract, real body -- safe to call on a companion-factory instance
a.isDuplex()
a.isOneShot()
```

### 5. http4k server wiring shape (Source: real `javap` measurement of `http4k-core-6.58.0.0.jar`, MEDIUM confidence — not yet compiled end-to-end)
```scala
val handler: org.http4k.core.Request => org.http4k.core.Response = { req => /* dispatch */ ??? }
val server = handler.asServer(org.http4k.server.SunHttp(port)).start()
// ... server.stop()
```

## State of the Art

| Old Approach (v1.3, current file) | New Approach (Phase 34) | When Changed | Impact |
|--------------|------------------|---------------|--------|
| `java.time.LocalDateTime`/`ZoneId` | `kotlinx.datetime.LocalDateTime` (domain type) + `java.time` bridge for now/arithmetic | This phase | MULTIFILE-01/02 proof; Phase 33's two collision findings dictate the bridge |
| `com.sun.net.httpserver.HttpServer` | `org.http4k.core.{Request,Response,...}` + `org.http4k.server.SunHttp` | This phase | DATAOBJ-01/02 proof (BodyMode); Lens API must be avoided entirely |
| `java.net.http.HttpClient` (full transport) | Stays as transport; `okhttp3.RequestBody` supplies real body construction only | This phase | BYTEARRAY-01/02 + ABSTRACT-01/02 proof; `OkHttpClient`/`Call`/`Response` itself remains unusable (Pitfall 1) |

**Not deprecated, still current:** `java.net.http.HttpClient` as the actual transport — this is not a
downgrade or a leftover workaround, it is the measured-necessary architecture given Pitfall 1.

## Open Questions

1. **Does http4k's `bind`/`routes` DSL (`RoutingHttpHandler`) compile/execute against the Kettle-derived
   jar, or does it hit the same A1/`APPLIEDtpt` family as `Wildcard`?**
   - What we know: `RoutingHttpHandler`'s class-parent shape (`extends RoutingHandler<Response, Filter,
     RoutingHttpHandler>`) structurally matches the trigger pattern of the ALREADY-confirmed-crashing
     `Wildcard`; but ordinary enums (a different applied-class-parent shape) are known-safe, so this is not
     conclusive either way.
   - What's unclear: whether THIS specific shape crashes.
   - Recommendation: a five-minute Wave-0 compile-only spike (see Pitfall 2) before writing the full
     `EventApi` rewrite. If it crashes, fall back to hand-rolled `Request`/`Response`/`Method` dispatch
     (no functional loss, more code). Either outcome should be recorded in the closing plan/README, not
     silently assumed.

2. **Is `kotlinx.datetime.LocalDate.dayOfWeek` (property-access form) usable, or does it hit the same
   extension-property refusal as `isoDayNumber`?**
   - What we know: the PROVEN `KotlinxDatetimeConsumerProofTest` deliberately uses the factory form
     (`DayOfWeek(1)`), never property access; a structurally similar extension property (`isoDayNumber`) is
     confirmed refused.
   - What's unclear: whether `dayOfWeek` specifically shares that fate.
   - Recommendation: use the proven factory form in the rewrite (no functional need for the property form);
     do not spend time verifying the property form unless a future need for it arises.

3. **CONTEXT.md's own canonical reference `examples/arrow-showcase/README.md` does not exist — never has.**
   - What we know: confirmed via `find`/`git log --all --diff-filter=D` — no README.md file, current or
     deleted, has ever existed at that path. `examples/arrow-showcase/` contains only `run.sh` and two
     subdirectories (`kotlin-lib/`, `scala-consumer/`), no README anywhere. This is a PRE-EXISTING broken
     cross-reference: `consumer-showcase/README.md`'s OWN current text already links to and quotes this
     nonexistent file ("the same way `arrow-showcase`'s own 'What this proves, and what it found' section
     treats its own five findings"), and `Main.scala`'s own comments reference "README.md 'Why not http4k?'"
     — a section that, checking the actual current README, also does not exist under that literal heading
     (the closest is the "What this found" section, finding #1).
   - What's unclear: nothing — this is simply a stale/aspirational reference the rewrite should not
     propagate further.
   - Recommendation: mirror `examples/feature-showcase/README.md`'s own `### What this found` section
     instead (verified to exist, same disclosure-first style: fixed-vs-still-open findings, each with a
     one-line root cause and a routing note). Do not attempt to point at `arrow-showcase/README.md` again in
     the rewritten text; if a cross-project pointer is wanted, point at `feature-showcase/README.md`
     instead, or drop the cross-reference and stand on this project's own prior findings.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | None in the traditional sense — this is an sbt example project with no test sources; acceptance is a real `sbt run` execution with captured, asserted stdout, matching this exact example's own `run.sh` precedent (v1.0 Phase 8, v1.2 Phase 24) |
| Config file | `examples/consumer-showcase/build.sbt` / `run.sh` (unchanged mechanism) |
| Quick run command | `cd examples/consumer-showcase && ./run.sh` (full three-step: publish Kettle modules → publish sbt plugin → `sbt run`) — there is no faster partial check; `sbt run` itself is the compile+execute step |
| Full suite command | Same command — there is no larger suite scope for this example project. The engine-wide regression confirmation (full blanket both-legs gate, per CONTEXT.md's "Gate scope" decision) is a SEPARATE, standard `kettle-testkit`/engine-module gate, not part of this example's own run |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| EXAMPLE-01 | `./run.sh` compiles and executes `Main.scala` against the real, derived http4k/kotlinx-datetime/OkHttp jars, producing expected literal output (each of the four fixed constructs demonstrably exercised) | e2e / manual-triggered real-tool run | `cd examples/consumer-showcase && ./run.sh` (captured output, asserted against expected literal strings — e.g. `"memory\|stream"`, `"2024-01-01T..."`, `"5\|5\|5\|5\|5"`-shaped fragments, matching the exact literal outputs the four consumer-proof tests already assert) | ✅ `run.sh` exists unchanged; the assertion/capture step itself is Wave 0's own new work (this project has no precedent for scripted output-diffing of `run.sh`'s stdout — v1.0 Phase 8/v1.2 Phase 24 evidence files show captured-and-manually-reviewed transcripts, not an automated diff — the closing plan should decide whether to add a lightweight `grep`-based assertion over captured stdout, matching that same precedent, rather than inventing a new test-file convention for a project with none) |

### Sampling Rate
- **Per task commit:** not applicable in the usual JUnit sense — each Main.scala section rewrite should be
  confirmed with a full `./run.sh` (there is no cheaper partial-compile check available for an sbt example
  with no test sources; `sbt compile` alone would at least catch compile errors faster than a full `run.sh`,
  and is a reasonable interim check between the full three-step runs).
- **Per wave merge:** full `./run.sh`, output captured to an evidence file (matching this milestone's own
  `evidence/` convention used by every other Phase 30-33 plan).
- **Phase gate:** full blanket both-legs engine gate (per CONTEXT.md's own "Gate scope" decision) — this is
  a full-milestone regression confirmation, run from the repo root, not scoped to this example.

### Wave 0 Gaps
- [ ] The Pitfall 2 / Open Question 1 verification spike (http4k routing DSL risk) — a throwaway compile-only
  probe, not a committed test file, should run FIRST, before the full `EventApi` rewrite.
- [ ] No `kettle-testkit` test file gap — CONTEXT.md is explicit that "No new kettle-testkit consumer-proof
  test is needed here — the example project itself IS the proof."
- [ ] Decide (closing plan's own call, not this research's) whether `run.sh`'s captured stdout gets a
  lightweight automated assertion (e.g. a wrapper script `grep`-checking for the expected literal fragments)
  or stays a manually-reviewed transcript, matching v1.0 Phase 8 / v1.2 Phase 24's own precedent for this
  exact project convention either way.

## Sources

### Primary (HIGH confidence)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` — read in full
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` — read in full
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyConsumerProofTest.kt` — read in full
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkHttpConsumerProofTest.kt` — read in full
- `kettle-testkit/build.gradle.kts` — `http4kProbe`/`okhttpProbe`/`kotlinxDatetimeProbe` configuration blocks
- `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettleClasspathOverride.scala` — read in full (derivation mechanism)
- `examples/consumer-showcase/{README.md,build.sbt,run.sh,project/plugins.sbt,project/build.properties,src/main/scala/Main.scala}` — read in full
- `.planning/phases/30-corrupted-classfile-root-cause-fix/30-GATE-EVIDENCE.md` and its
  `evidence/30-02-okhttp-builder-probe-scala-3.8.4.txt` — the Handshake/OkHttpClient finding, quoted verbatim
- Real `javap -v -p` / `unzip -l` measurement against the actual cached
  `~/.gradle/caches/modules-2/files-2.1/org.http4k/http4k-core/6.58.0.0/.../http4k-core-6.58.0.0.jar`
  (this research's own direct measurement — `Request`/`Response`/`HttpMessage`/`Method`/`RoutingHttpHandler`/
  `SunHttp`/`Status`/`BindKt`/`Http4kServerKt` class shapes)
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`, `.planning/phases/
  34-milestone-acceptance/34-CONTEXT.md` — read in full

### Secondary (MEDIUM confidence)
- `examples/feature-showcase/README.md` — read in full, confirmed as the actual existing disclosure-first
  precedent (CONTEXT.md's named precedent, `arrow-showcase/README.md`, does not exist — see Open Question 3)
- Inference about `okio-jvm` auto-derivation behavior (structurally reasoned from `KettleClasspathOverride`'s
  auto-detection logic, not independently re-measured under sbt for this research)

### Tertiary (LOW confidence)
- None — every claim in this document is backed by either a read file, a committed evidence file, or a
  direct `javap`/`unzip` measurement performed for this research.

## Metadata

**Confidence breakdown:**
- Standard stack (coordinates/versions): HIGH — all three independently verified against
  `kettle-testkit/build.gradle.kts`'s own probe configurations, already Maven-Central-resolved by three prior
  phases' own passing tests.
- Architecture (Main.scala rewrite shape): MEDIUM-HIGH — the four required proof points are HIGH confidence
  (verbatim reuse of already-passing code); the http4k server/routing wiring is MEDIUM (structurally
  reasoned from real `javap` measurement, not yet compiled end-to-end) — see Open Question 1.
- Pitfalls: HIGH for the OkHttpClient/Handshake finding (real, committed, quoted evidence, already routed to
  this exact phase by Phase 30); MEDIUM for the http4k-routing risk (real structural signal, not yet
  measured either way).

**Research date:** 2026-09-10
**Valid until:** This phase's own close (no time-based staleness risk — no new library versions are expected
mid-phase; the open questions resolve via direct measurement during Wave 0, not via external drift).
