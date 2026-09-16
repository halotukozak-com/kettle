# Phase 41: Milestone Acceptance — Consumer-Showcase Rewrite - Research

**Researched:** 2026-09-16
**Domain:** Scala 3 consumer-side rewrite against real, unmodified Kotlin libraries (http4k-core, kotlinx-datetime), closing a milestone's own acceptance bar
**Confidence:** MEDIUM — the four already-measured call shapes (Status/Response/routes/Lens-inject) are HIGH confidence, cited verbatim from committed acceptance tests; two of the five success criteria (SC4's `Clock.System.now().toLocalDateTime(zone)`, SC5's `Body.auto()`) carry real, evidence-backed risk this document surfaces in detail — see Open Questions and Common Pitfalls.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Scope of "zero workarounds remaining"**
- Full sweep of `Main.scala`/`Describe.scala`, not just the 5 originally-named call sites — read through
  and flag/fix anything else that looks like a workaround, even if not one of the original five.

**Vararg risk (now moot, decision preserved for record)**
- User's original instruction: if Phase 40's vararg fix landed PARTIAL, Phase 41 should wait for full
  resolution rather than proceeding with a documented residual workaround. Phase 40's gap-closure wave
  (40-08..40-11) fully resolved this — VARARG-01 is Validated, both `routes(vararg RoutingHttpHandler)`
  and `routes(vararg Pair<Method, HttpHandler>)` execute correctly via real `T*` syntax. No blocker remains.

**README**
- Update `examples/consumer-showcase/README.md` to match the rewritten code — it currently documents the
  five workarounds as the state of the world; leaving it stale after the rewrite would mislead anyone
  reading the example.

### Claude's Discretion
- Exact observable/assertion shape for each of the five real-API call sites (mirroring whatever pattern
  each fix's own acceptance test already established — e.g. `Http4kConsumerProofTest.kt`'s SC1/SC2 tests
  for vararg, `40.1-03`'s `lens.meta.location == "query"` observable for Lens).
- Whether to restructure `Main.scala` significantly or do a minimal in-place swap of workaround call sites
  for real ones — driven by what "full sweep" actually turns up, not decided in advance.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope. (Suspend-function support and the full-docs milestone are
both separately tracked for AFTER v1.5 closes, not deferred ideas within this phase.)
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| EXAMPLE-02 | `examples/consumer-showcase` is rewritten to use the real, idiomatic Kotlin API for all five original gaps once fixed — real `Status.OK`, real `Response.create(...)`, real `routes(vararg ...)`, real `Clock.System.now().toLocalDateTime(zone)`, real typed `Lens` API (`Query.string()`, `Path.of()`, `Body.auto()`) — zero workarounds remaining, real derive → real scalac compile → real JVM execution on both Scala 3 matrix legs | Exact call shapes for SC1/SC2/SC3 and the Lens-inject half of SC5 extracted verbatim from `Http4kConsumerProofTest.kt` (HIGH confidence, see Code Examples). SC4's literal call and SC5's `Body.auto()` are flagged as unverified/at-risk against real evidence found in this research (see Open Questions) — the plan must resolve both before or during the rewrite, not assume they compile. |
</phase_requirements>

## Summary

Four of the five gaps this phase must route through real APIs are cleanly, directly measured by already-committed acceptance tests in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt`: `Status.OK`/`Status.CREATED` field access, `Response.create(...)`/invoke-sugar construction, `routes(h1, h2)` real Scala `T*` vararg syntax, and the Lens DSL's construction/injection half (`LensSpecKt.string(Query)`, `Path.of(...)`, `.inject(...)`, `.meta.location`). These four have HIGH-confidence, copy-shape-ready code examples cited below with exact source lines.

The remaining two success criteria carry real, previously-undisclosed risk this research surfaced by reading the actual gate evidence rather than trusting the ROADMAP's own summary sentence:

1. **SC4's literal call, `Clock.System.now().toLocalDateTime(zone)`, is very likely still blocked.** DEFAULTBRIDGE-01 (Phase 39) fixed the `$default`/`OverloadMarker` bridge for `atStartOfDayIn`/`toInstant`/`localDateTimeToInstant` only. `toLocalDateTime` was explicitly measured, pre-fix, as hitting a **different, unrelated, still-open** defect — a cross-facade top-level name collision between `LocalDateTimeKt` and `TimeZoneKt` (both declare a real, legitimately-overloaded top-level `toLocalDateTime`), which Kettle's one-`$package`-object-per-file model cannot currently disambiguate. This defect (`post-v1.4-candidates.md` Thread 6a) was deliberately left unfixed by Phase 33, is not listed in `REQUIREMENTS.md`'s v2 backlog, and is not mentioned anywhere in Phase 41's own ROADMAP entry or CONTEXT.md. It must be spiked for real before the rewrite commits to this call shape.
2. **SC5's `Body.auto()` cannot resolve from `http4k-core` alone.** Direct inspection of the real `http4k-core-6.58.0.0.jar` (`unzip -l`) confirms zero `Body`/`Body$Companion` class exists in that jar — only `BodyKt`, `BodyLens`, `BodyLensSpec`. `Body.auto()` requires a separate `http4k-format-{jackson,moshi,...}` artifact, never resolved onto any fix phase's classpath and never derived by Kettle at all. ROADMAP.md already names this as an "artifact-availability question Phase 41 planning must resolve itself" — this research confirms via direct classfile inspection that the gap is real, not hypothetical.

**Primary recommendation:** Mirror v1.4 Phase 34's own wave structure — a Wave-0 spike (recording a written VERDICT) for the two at-risk call shapes BEFORE touching `Main.scala`, then per-gap rewrite waves for the four measured shapes, then a README/verify.sh wave, then a CLOSING/gate wave. Do not assume SC4's or SC5's literal wording is achievable as written; the spike's VERDICT should drive whether the plan uses the literal call or a documented, evidence-backed substitute (Claude's Discretion in CONTEXT.md explicitly permits this for "exact observable/assertion shape").

## Standard Stack

### Core (unchanged from current `build.sbt` — matches what phases 37-40.1 actually tested against)

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|---------------|
| `org.http4k:http4k-core` | 6.58.0.0 | REST server/client, Status/Response/routes/Lens surface | Exact coordinate `Http4kConsumerProofTest.kt` derives and proves against — verified via direct jar inspection this session |
| `org.jetbrains.kotlinx:kotlinx-datetime-jvm` | 0.8.0 | `Event`'s domain date/time type | Exact coordinate `KotlinxDatetimeConsumerProofTest.kt` derives and proves against |
| `io.arrow-kt:arrow-core-jvm` | 2.2.3 | Either/Option/Ior — untouched by this phase (no gap here) | Already real, unmodified this milestone |
| `org.jetbrains.kotlin:kotlin-stdlib` | 2.4.0 | Function-interop resolution for derived Kotlin TASTY | Already pinned, no change needed |
| `com.squareup.okhttp3:okhttp-jvm` | 5.5.0 | `RequestBody` construction — untouched by this phase | Already real, unmodified this milestone |

### Potential new dependency — ONLY if SC5's `Body.auto()` spike returns GREEN

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `org.http4k:http4k-format-jackson` (or another `http4k-format-*`) | match `6.58.0.0` if published, else nearest compatible | Supplies the real `Body.auto()` extension and a JSON `AutoMarshallingJson` implementation | Only add if the Wave-0 spike (deriving this NEW, never-before-derived Kotlin artifact through Kettle) proves clean — this is untested territory for the whole project, not just this example |

**Version verification:** `http4k-format-jackson`'s exact coordinate and whether a `6.58.0.0` release exists was NOT confirmed via Maven Central during this research (WebSearch found only older `3.x`/`6.4.0.0` hits, no evidence of `6.58.0.0` specifically). The plan must run `npm`-equivalent verification for JVM coordinates (a real Maven Central / Gradle resolution check) before committing to a version number — do not assume `6.58.0.0` is published for the format module just because `http4k-core` is.

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `Body.auto()` via a real `http4k-format-*` marshaller | Skip `Body.auto()`, satisfy SC5 with only `Query.string()`+`Path.of()`, document the artifact-availability gap explicitly | Lower engineering risk (no new untested Kotlin-artifact derivation), but technically leaves ROADMAP SC5's literal wording unmet — must be explicitly renegotiated with the user or accepted as a documented, evidence-backed exception, not silently dropped |
| `Clock.System.now().toLocalDateTime(zone)` | `LocalDate(...).atStartOfDayIn(zone)` / `LocalDateTime(...).toInstant(zone)` (DEFAULTBRIDGE-01's own actually-proven call shapes) | Loses the literal "now" framing but is the ONLY kotlinx-datetime default-bridge call shape any acceptance test has proven end-to-end; `Clock.System.now()` itself is very likely fine (no default params), only the `.toLocalDateTime(zone)` chain is at risk |

**Installation:** No `build.sbt` change needed for the four measured gaps — `libraryDependencies` already pins the correct versions. Only add a new coordinate if the SC5 spike (see Open Questions) returns GREEN.

## Architecture Patterns

### Recommended Wave Structure (mirrors v1.4 Phase 34's own precedent exactly)

v1.4 Phase 34 (`.planning/milestones/v1.4-phases/34-milestone-acceptance/`) rewrote FOUR real-library gaps in `Main.scala` using this wave shape — Phase 41 has FIVE gaps and two open-risk items, so it needs one additional spike wave up front:

```
Wave 0 (NEW for Phase 41, no v1.4 Phase 34 precedent — this phase's own risk profile requires it):
  Spike: compile-only probes against the real, unmodified http4k-core-6.58.0.0/kotlinx-datetime-jvm-0.8.0
  jars (NOT modifying Main.scala yet) for:
    (a) `Clock.System.now().toLocalDateTime(zone)` — does the cross-facade `toLocalDateTime` collision
        (Thread 6a) actually fire against these exact pinned versions?
    (b) `Body.auto()` — does adding a real http4k-format-* artifact + deriving it through Kettle actually
        work end to end, or does it surface a NEW engine gap this phase's frozen boundary cannot fix?
    (c) LensExtractor's real Scala extraction call (`lens.invoke(request)` or `lens.extract(request)`,
        both real Lens<IN,FINAL> methods per this session's own javap measurement) — never previously
        exercised by any acceptance test in either the read (extraction) direction.
  Record a written VERDICT (mirroring 34-01-PLAN.md's `34-ROUTING-SPIKE.md` precedent) before Wave 1.

Wave 1: EventApi's COMPANION-01/02 half — Status.OK/sibling constants + Response.create(...), replacing
  Status.fromCode(Int) and MemoryResponse's case-class apply (lines ~194-223 of current Main.scala).

Wave 2: EventApi's VARARG-01 half — real routes(h1, h2, ...) T* syntax, replacing the fully-qualified
  HttpKt.routes(java.util.List.of(...)) call (lines ~260-285). Watch the IncompatibleClassChangeError
  trap (Common Pitfalls) — keep dispatch through a real HTTP round-trip, never chain
  `.invoke(req).status` directly.

Wave 3: EventApi's Lens half (QUERYFACADE-01 + LENS-01) — Query.string()/Path.of() replacing the
  lens-free `req.query("status")`/`req.path("id")` extensions, plus Body.auto() IF Wave 0's spike (b)
  returned GREEN, otherwise this wave documents why it's out of reach and satisfies SC5 with the two
  proven Lens call sites only.

Wave 4: DateTimeSection's DEFAULTBRIDGE-01 half — the literal Clock.System.now().toLocalDateTime(zone)
  call IF Wave 0's spike (a) returned GREEN; otherwise the proven atStartOfDayIn/toInstant shape,
  documented as the evidence-backed substitute.

Wave 5: README.md rewrite (CONTEXT.md's own locked decision) + verify.sh assertion update (new literal
  proof fragments for all five real call sites, replacing the four-fragment v1.4-era checks).

Wave 6 (CLOSING): Gate evidence (mirroring 34-GATE-EVIDENCE.md's SC-by-SC PASS structure), frozen-boundary
  proof (zero Kettle src/main files touched — confirm via git diff --name-only against the pre-phase
  commit), EXAMPLE-02 bookkeeping tick.
```

### Pattern: "Full sweep" workaround detection

CONTEXT.md's locked decision requires reading ALL of `Main.scala`/`Describe.scala`, not just the five named sites. From this session's own full read of `Main.scala`, the workaround comments to search for and remove are self-labeled — every one of the five original gaps has an explicit `// Real, measured Kettle engine finding (this plan): ...` or `// Routed around here (not fixed ...)` comment immediately above the workaround code. Grep for `"Routed around here"` and `"Real, measured Kettle engine finding"` as a mechanical first pass; every hit maps to exactly one of the five gaps (confirmed: 4 hits found this session, at lines ~194-201 Status, ~210-218 Response, ~194 Status again is same block, ~261-276 routes). The Lens-avoidance site (line ~177-190) is phrased as prose in `EventApi`'s own class-level KDoc rather than an inline `// Routed around` comment — grep alone will miss it; a full read is still required.

### Anti-Patterns to Avoid
- **Assuming ROADMAP's literal success-criteria wording is proven just because the requirement phase closed.** DEFAULTBRIDGE-01 and QUERYFACADE-01 are both `[x]` Validated in `REQUIREMENTS.md`, but neither's own gate evidence proves the EXACT call shape ROADMAP's Phase 41 SC4/SC5 text names (`Clock.System.now().toLocalDateTime(zone)`, `Body.auto()`). Validated-requirement status describes the FIX's own scope, not automatically every call shape a downstream consumer might want.
- **Chaining `.invoke(req).status` on a constructed `RoutingHttpHandler`/`Response` in one expression** — this specific shape hits the still-open, non-VARARG-01 `IncompatibleClassChangeError` (see Common Pitfalls). Assign the invocation result to a value first if `.status` access is needed, or route through a real HTTP round-trip as `EventApi.handler`/`HttpSection` already do.
- **Adding a new `http4k-format-*` dependency without first confirming Kettle can derive it cleanly.** No fix phase has ever exercised Kettle against this artifact family. A blind `libraryDependencies +=` risks surfacing a brand-new engine gap this phase's frozen boundary (`zero Kettle engine src/main files touched`) explicitly forbids fixing.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Reading a `@JvmField`-hoisted constant | A custom `Status`-code lookup table | `Status.OK`/`Status.CREATED`/etc. direct field access | COMPANION-01 proves this is now field-backed and real; a lookup table would silently re-introduce a workaround the phase exists to remove |
| Constructing an http4k `Response` | `MemoryResponse`'s case-class `apply` | `Response.create(status, version)` or `Response(status, version)` invoke-sugar | COMPANION-02 proves both real names are now callable; `MemoryResponse` was always the workaround, never the idiomatic path |
| Query-string / path-param extraction | The lens-free `org.http4k.routing` `path`/`query` extension functions | Typed `Lens` (`Query.string(...)`, `Path.of(...)`) | This is the literal SC5 acceptance bar — the lens-free extensions were always the workaround this milestone exists to remove |

**Key insight:** every "don't hand-roll" item here is not a general library-ecosystem recommendation — it is literally the workaround this specific milestone exists to delete. There is no third-party alternative library question in this phase; the entire task is "stop routing around real Kettle output."

## Common Pitfalls

### Pitfall 1: Member-spelling contingency on Lens introspection
**What goes wrong:** `lens.getMeta().getLocation()` (the raw JVM-getter spelling) fails to compile.
**Why it happens:** Kettle derives a Kotlin `val meta`/`val location` as an idiomatic Scala 3 property, not a JVM getter pair.
**How to avoid:** Use `lens.meta.location` (idiomatic property spelling) directly — proven by `Http4kConsumerProofTest.kt`'s own measured contingency (both attempts recorded; the idiomatic spelling is what actually resolved).
**Warning signs:** A "value getMeta is not a member of ..." compiler error.

### Pitfall 2: Cross-facade top-level name collision on `toLocalDateTime` (SC4's own literal risk)
**What goes wrong:** `scalac` throws `Toplevel definition toLocalDateTime is defined in ... and also in ...` (or a resolution ambiguity of the same shape) when referencing `Instant.toLocalDateTime(TimeZone)`.
**Why it happens:** `LocalDateTimeKt` and `TimeZoneKt` both declare a real, legitimately-overloaded top-level `toLocalDateTime` in the real kotlinx-datetime-jvm jar; Kettle emits each file-facade as its own Scala `$package` object, so two independently-declared same-named top-level members collide once both are on the classpath and referenced — a genuinely different, unrelated defect from DEFAULTBRIDGE-01's own `$default`/`OverloadMarker` fix (`post-v1.4-candidates.md` Thread 6a, confirmed still open in Phase 39's own evidence, same day as this research).
**How to avoid:** Spike this call shape FIRST (Wave 0), before rewriting `DateTimeSection`. If it's still red, use the actually-proven `atStartOfDayIn`/`toInstant` shapes instead and document why, per CONTEXT.md's own Claude's-Discretion latitude on "exact observable/assertion shape."
**Warning signs:** Any `"Toplevel definition"` string in `scalac` output naming `toLocalDateTime`.

### Pitfall 3: `Body.auto()` requires an artifact `http4k-core` does not contain
**What goes wrong:** `Body.auto()` (or any `Body.*` companion member) fails to resolve — `Body`/`Body$Companion` does not exist anywhere in `http4k-core-6.58.0.0.jar` (confirmed via direct `unzip -l` inspection this session: only `BodyKt`, `BodyLens`, `BodyLensSpec` are present).
**Why it happens:** `Body.auto()` ships in a separate `http4k-format-{jackson,moshi,...}` artifact, never resolved onto any fix phase's probe classpath and never derived by Kettle at all (ROADMAP.md's own "Phase 40.1 dependency status" paragraph already names this).
**How to avoid:** Treat as its own spike (Wave 0c) — resolve the format artifact, attempt real derivation, and only wire it into `Main.scala` if the spike is clean. Do not assume the mere existence of a Jackson-based JSON marshaller in the Kotlin/JVM ecosystem means Kettle can derive it without incident.
**Warning signs:** `object Body is not a member of package org.http4k.lens` or a Kettle-side derivation failure/skip naming the new artifact's classes.

### Pitfall 4: `RoutingHandler.invoke(Request).status` generic-bridge `IncompatibleClassChangeError`
**What goes wrong:** Chaining `someRoutingHttpHandler.invoke(request).status.code` (or similar) throws `IncompatibleClassChangeError: Found interface org.http4k.core.Response, but class was expected` at real JVM execution — a SEPARATE, non-VARARG-01 gap (`.planning/phases/40-generic-array-vararg-support/deferred-items.md`).
**Why it happens:** `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return type erasure interacts badly with the derived facade's bridge method when the result is immediately member-accessed in the same expression.
**How to avoid:** Never chain `.invoke(...).status` (or any immediate member access) directly. Dispatch through a real HTTP round-trip (the pattern `EventApi.handler`/`HttpSection` already use) or assign the invocation result to a `val` first — plan 40-11 sidestepped this exact trap by switching its own SC1/SC2 observable from `.invoke(req).status.code` to `.getRoutes().size()`.
**Warning signs:** `IncompatibleClassChangeError` naming `org.http4k.core.Response`.

### Pitfall 5: `kotlin.Pair` construction for the vararg Pair overload
**What goes wrong:** Using Scala's `Tuple2`/`->` syntax where a real `kotlin.Pair` is required.
**Why it happens:** `routes(vararg Pair<Method, HttpHandler>)`'s parameter type is `kotlin.Pair`, not `scala.Tuple2` — they are unrelated classfiles despite structural similarity.
**How to avoid:** Construct explicitly: `new kotlin.Pair(method, handler)`. `kotlin-stdlib` must be on the classpath (already true via `http4kSiblingJars`/existing `build.sbt`).
**Warning signs:** A type-mismatch compiler error naming `Tuple2` where `Pair` is expected.

## Code Examples

Verified patterns extracted from `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt`, all HIGH confidence (committed, passing, real-http4k-derived acceptance tests):

### SC1 — real `Status.OK` field access
```scala
// Source: Http4kConsumerProofTest.kt, "a Scala 3 consumer reads and executes real http4k JvmField-hoisted
// Status constants" (lines ~759-767)
import org.http4k.core.Status

def okCode(): Int = Status.OK.code
def createdCode(): Int = Status.CREATED.code
def okDescription(): String = Status.OK.description
```
Idiomatic property access (`.code`/`.description`), never the raw JVM getter spelling — matches this file's own existing `EventApi` style.

### SC2 — real `Response.create(...)` / invoke-sugar
```scala
// Source: Http4kConsumerProofTest.kt, "a Scala 3 consumer constructs real http4k Responses via
// invoke-sugar and via the real create name" (lines ~872-880)
import org.http4k.core.{Response, Status}

def viaInvokeSugar(): Int =
  Response(Status.OK, "HTTP/1.1").status.code
def viaRealJvmName(): Int =
  Response.create(Status.CREATED, "HTTP/1.1").status.code
```
Either name works; `Response.create(...)` is the literal ROADMAP-named target for SC2.

### SC3 — real `routes(vararg ...)` via Scala `T*` syntax
```scala
// Source: Http4kConsumerProofTest.kt, "a Scala 3 consumer calls real http4k routes with real Scala
// varargs syntax" (lines ~1277-1290)
import org.http4k.routing.{bind, routes}
import org.http4k.core.{Method, Request, Response, Status}

val h1 = "/r1".bind(Method.GET).to((req: Request) => Response(Status.OK, "HTTP/1.1"))
val h2 = "/r2".bind(Method.GET).to((req: Request) => Response(Status.CREATED, "HTTP/1.1"))
val router = routes(h1, h2)   // real T* call, no fully-qualified HttpKt.routes(java.util.List.of(...))
```
The `Pair<Method, HttpHandler>` overload (SC3's sibling, if `EventApi`'s rewrite uses it) needs explicit `kotlin.Pair` construction (Pitfall 5).

### SC5 (partial — construction/injection half) — real typed `Lens` DSL
```scala
// Source: Http4kConsumerProofTest.kt, "the derived http4k Query facade really extends BiDiLensSpec and
// executes on a real JVM" (lines ~590-623) + "a Scala 3 consumer compiles and executes against real
// http4k Lens generic methods" (lines ~500-505)
import org.http4k.lens.{LensSpecKt, Query, Path}
import java.util.Collections

val spec = LensSpecKt.string(Query)                               // Query.string() real derived spelling
val nameLens = spec.required("name", "", Collections.emptyMap())  // or .optional(...) — both confirmed present
val idLens = Path.of("id", "", Collections.emptyMap())            // all 3 args required explicitly (no default-bridge support for this overload)

// Introspection (idiomatic property spelling, NOT lens.getMeta().getLocation()):
nameLens.meta.location  // => "query"
```

### Lens extraction direction — measured via direct classfile inspection this session (NOT by any acceptance test; verify with a spike before relying on it)
```scala
// javap-confirmed: org.http4k.lens.Lens<IN,FINAL> (BiDiLens's own parent) declares:
//   public FINAL invoke(IN)
//   public FINAL extract(IN) throws LensFailure
// Both are ordinary interface/class methods — no OverloadMarker, no vararg, no companion backing.
val statusFilter: String = nameLens.invoke(req)     // or nameLens.extract(req)
```
This is the real, idiomatic replacement for `req.query("status")`/`req.path("id")` — but it has never been exercised end-to-end by any committed acceptance test (only the injection direction, `.inject(...)`, and introspection, `.meta.location`, are proven). Treat as MEDIUM confidence pending a real spike.

## State of the Art

| Workaround (current `Main.scala`) | Real replacement | Source lines (current) | Gap closed by |
|---|---|---|---|
| `Status.fromCode(200)`/`.fromCode(201)`/etc. | `Status.OK`/`Status.CREATED`/`Status.BAD_REQUEST`/`Status.NOT_FOUND` | ~194-205 | COMPANION-01, Phase 38 |
| `MemoryResponse(status, ..., emptyBody, "HTTP/1.1")` case-class apply | `Response.create(status, "HTTP/1.1")` | ~210-223 | COMPANION-02, Phase 38 |
| `org.http4k.routing.HttpKt.routes(java.util.List.of(...))` fully qualified | `routes(h1, h2, ...)` real `T*` vararg | ~260-285 | VARARG-01, Phase 40 (+ gap-closure wave 40-08..40-11) |
| `java.time.LocalDateTime.now()` bridged manually into `kotlinx.datetime.LocalDateTime` via the 7-Int constructor (`DateTimeSection.nowKx`) | `Clock.System.now().toLocalDateTime(zone)` **— AT RISK, see Pitfall 2** | ~72-88 | DEFAULTBRIDGE-01, Phase 39 — but DEFAULTBRIDGE-01's own proof never exercised this exact call; only `atStartOfDayIn`/`toInstant` are proven |
| `req.query("status")`/`req.path("id")` lens-free routing extensions | `Query.string(...)`/`Path.of(...)` typed Lens, `.invoke(req)`/`.extract(req)` to read | ~177-190 (doc comment), 282-283 (concrete calls) | LENS-01 (Phase 37) + QUERYFACADE-01 (Phase 40.1) for construction; extraction direction unmeasured |
| (nothing — SC5's `Body.auto()` was never attempted in any prior version of this file) | `Body.auto(...)` — **AT RISK, see Pitfall 3, requires a new dependency not yet in `build.sbt`** | n/a | Not a Kettle engine gap — an artifact-availability question this phase must resolve itself |

**Deprecated/outdated:** The whole `// Routed around here (not fixed -- out of this frozen phase's src/main boundary)` comment convention throughout `Main.scala` should be removed at each site once the real call replaces it — leaving a stale workaround-justification comment next to real code would itself be a "workaround remaining," which the "full sweep" decision explicitly targets.

## Open Questions

1. **Does `Clock.System.now().toLocalDateTime(zone)` actually compile against the real, pinned `kotlinx-datetime-jvm:0.8.0` derived jar today?**
   - What we know: `atStartOfDayIn`/`toInstant` are proven fixed (DEFAULTBRIDGE-01). `toLocalDateTime` was measured pre-fix as hitting a DIFFERENT, unrelated, still-open cross-facade name-collision defect (Thread 6a) that Phase 33 deliberately left unfixed and no subsequent phase (36-40.1) has touched.
   - What's unclear: whether that measurement (from Phase 33's `33-03-broad-surface` evidence) still reproduces identically against the current derivation pipeline, given phases 36-40.1's other, unrelated changes.
   - Recommendation: Wave 0 spike, compile-only probe, BEFORE any `DateTimeSection` rewrite. If red, use `atStartOfDayIn`/`toInstant` as the documented substitute (permitted by CONTEXT.md's Claude's-Discretion clause).

2. **Is a real `http4k-format-*` artifact resolvable and cleanly derivable by Kettle for `Body.auto()`?**
   - What we know: `Body`/`Body$Companion` does not exist in `http4k-core-6.58.0.0.jar` at all (confirmed via direct jar inspection this session). No fix phase has ever attempted deriving any `http4k-format-*` artifact.
   - What's unclear: which exact coordinate/version is compatible with `http4k-core:6.58.0.0`; whether Kettle can derive it without hitting a brand-new engine gap (which this phase's frozen boundary forbids fixing).
   - Recommendation: Wave 0 spike. If it surfaces a new engine gap, the plan must either scope SC5 down to the two proven Lens call sites (documenting why, matching this milestone's own "disclose everything" convention already used throughout `README.md`) or explicitly renegotiate SC5 with the user rather than silently declaring it done.

3. **What is the real, idiomatic Scala extraction call for reading a Lens value from a Request — `.invoke(req)` or `.extract(req)`?**
   - What we know: both are real, ordinary methods on `Lens<IN,FINAL>` (confirmed via javap this session), no OverloadMarker/vararg/companion-backing involved.
   - What's unclear: which spelling is idiomatic from Kettle-derived Scala (mirroring the member-spelling contingency pattern already seen for `.meta.location`) — no acceptance test exercises either.
   - Recommendation: Try `.extract(req)` first (throws `LensFailure` on absence for a `.required(...)` lens — natural fit for `handleGet`'s existing `Option`-based control flow after catching); fall back to `.invoke(req)` if it doesn't resolve, recording both attempts the same way `40.1-03`'s own test recorded its member-spelling contingency.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | None (this example has no JUnit/ScalaTest suite) — validation is a real end-to-end run asserted via shell-script grep, matching v1.4 Phase 34's own precedent |
| Config file | `examples/consumer-showcase/verify.sh` (exists today, checks four v1.4-era literal proof fragments) |
| Quick run command | `./examples/consumer-showcase/verify.sh` (runs the full three-step `run.sh` pipeline — Kettle publish, sbt-plugin publish, `sbt run` — then greps captured stdout) |
| Full suite command | Same command — there is no separate "full" tier for this example; the whole pipeline IS the test |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| EXAMPLE-02 (SC1) | `Status.OK`/sibling constants used directly | smoke (grep captured stdout for new literal proof fragment) | `./examples/consumer-showcase/verify.sh` | ✅ script exists, ❌ new fragment check needs adding |
| EXAMPLE-02 (SC2) | `Response.create(...)` used directly | smoke | `./examples/consumer-showcase/verify.sh` | ❌ new fragment check needs adding |
| EXAMPLE-02 (SC3) | `routes(vararg ...)` T* used directly | smoke | `./examples/consumer-showcase/verify.sh` | ❌ new fragment check needs adding (existing "routing DSL proof" line covers the pre-VARARG-01 workaround, not the new real vararg path specifically) |
| EXAMPLE-02 (SC4) | Clock/date real call used directly (or documented substitute) | smoke | `./examples/consumer-showcase/verify.sh` | ❌ new fragment check needs adding |
| EXAMPLE-02 (SC5) | Real Lens API used directly | smoke | `./examples/consumer-showcase/verify.sh` | ❌ new fragment check needs adding |

Also relevant, reusable as regression guards during the Wave-0 spike (not modified by this phase, only read/re-run): `Http4kConsumerProofTest.kt`'s existing Status/Response/routes/Query tests, `KotlinxDatetimeConsumerProofTest.kt`'s `atStartOfDayIn`/`toInstant` test — running these full suites before/after the example rewrite is a cheap non-regression check even though this phase's own frozen boundary means it should never need to change them.

### Sampling Rate
- **Per task commit:** compile-only probe of the specific call site being rewritten (fast, catches syntax/API-shape errors immediately)
- **Per wave merge:** full `./run.sh` (real derive → real scalac → real JVM execution, both Scala matrix legs)
- **Phase gate:** `./verify.sh` green on both matrix legs, full blanket `kettle-testkit`/`kettle-tasty-emitter` engine suites re-run as a non-regression check (frozen boundary implies they should be untouched, but Phase 40.1's own precedent re-ran them anyway as cheap insurance)

### Wave 0 Gaps
- [ ] `verify.sh` needs new `check "..."` lines for all five real call sites' literal proof fragments (currently only has four v1.4-era fragments)
- [ ] No compile-only spike harness exists yet for Wave 0's three at-risk probes (`Clock.System.now().toLocalDateTime`, `Body.auto()`, Lens extraction direction) — these are throwaway probes, matching `34-01-PLAN.md`'s own "spike test file does NOT remain in the committed source tree, only its written VERDICT persists" convention; no new permanent test file is required unless the spike's own findings warrant one

## Sources

### Primary (HIGH confidence)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` (read in full for the relevant sections) — Status/Response/routes/Lens-construction/Lens-injection real call shapes, all committed and passing
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` (read in full) — DEFAULTBRIDGE-01's actual proven scope (`atStartOfDayIn`/`toInstant` only), and the still-open `toLocalDateTime` cross-facade collision (Finding 2 / Thread 6a)
- Direct `javap`/`unzip -l` inspection of the real `http4k-core-6.58.0.0.jar` (this session) — confirmed `Lens<IN,FINAL>.invoke`/`.extract` real method shapes, confirmed `Body`/`Body$Companion` absent from `http4k-core` entirely
- `.planning/ROADMAP.md` (Phase 41 entry, lines 842-887) — the Phase 40/40.1 dependency-status paragraphs, which already name the `IncompatibleClassChangeError` and `Body.auto()` artifact-availability risks
- `.planning/research/post-v1.4-candidates.md` (Thread 6, lines ~256-282) — Thread 6a (cross-facade collision, unfixed) vs Thread 6b (default-param bridge, fixed as DEFAULTBRIDGE-01)
- `.planning/milestones/v1.4-phases/34-milestone-acceptance/34-01-PLAN.md` through `34-05-PLAN.md` — the wave-by-wave structural precedent this phase should mirror
- `examples/consumer-showcase/src/main/scala/Main.scala`, `Describe.scala`, `README.md`, `build.sbt`, `verify.sh`, `run.sh` (all read in full)

### Secondary (MEDIUM confidence)
- WebSearch for `http4k-format-jackson` Maven Central coordinates at `6.58.0.0` — did not confirm a matching version exists; flagged as an Open Question requiring real registry verification before the plan commits to a coordinate

### Tertiary (LOW confidence)
None — every claim in this document is either sourced from a committed test file, direct classfile inspection performed this session, or an explicit ROADMAP/REQUIREMENTS.md statement.

## Metadata

**Confidence breakdown:**
- Standard stack (4 unchanged coordinates): HIGH — read directly from current `build.sbt`, cross-checked against fix phases' own test classpaths
- SC1/SC2/SC3 real call shapes: HIGH — copied verbatim from committed, passing acceptance tests
- SC5 construction/injection half: HIGH (same sourcing); SC5 extraction direction and `Body.auto()`: MEDIUM/LOW — never exercised by any acceptance test, flagged explicitly
- SC4 literal call shape: MEDIUM-LOW — real, sourced evidence suggests it is still blocked by an unrelated, unfixed defect; needs a real spike to confirm either way, not assumed working
- Architecture/wave structure: HIGH — directly mirrors v1.4 Phase 34's own already-executed, already-closed plan structure

**Research date:** 2026-09-16
**Valid until:** Should be re-verified if any phase between this research and Phase 41's actual execution touches `kettle-tasty-emitter`'s file-facade/package-object emission (would affect the `toLocalDateTime` collision) or if the http4k-format artifact question is separately resolved before planning
