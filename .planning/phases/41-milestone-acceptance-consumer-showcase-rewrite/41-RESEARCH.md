# Phase 41: Milestone Acceptance — Consumer-Showcase Rewrite - Research

**Researched:** 2026-09-16
**Domain:** Rewriting a real-library Scala 3 / Kettle-derived consumer example (http4k, kotlinx-datetime) to use previously-blocked real Kotlin APIs, mirroring already-committed acceptance-test call shapes
**Confidence:** MEDIUM-HIGH (four of five gaps HIGH confidence, exact call shapes lifted verbatim from committed proof tests; one gap — SC4's literal `Clock.System.now().toLocalDateTime(zone)` — is HIGH-confidence **at risk**, a real open engine defect this research found that no CONTEXT/ROADMAP document had flagged)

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
|----|-------------|-----------------|
| EXAMPLE-02 | `examples/consumer-showcase` is rewritten to use the real, idiomatic Kotlin API for all five original gaps once fixed — real `Status.OK`, real `Response.create(...)`, real `routes(vararg ...)`, real `Clock.System.now().toLocalDateTime(zone)`, real typed `Lens` API (`Query.string()`, `Path.of()`, `Body.auto()`) — zero workarounds remaining, real derive → real scalac compile → real JVM execution on both Scala 3 matrix legs | Sections "Standard Stack" (exact call shapes per gap, lifted from each fix phase's own committed acceptance test) and "Open Questions" (SC4's literal call shape is NOT proven working — a real, still-open, previously-unflagged risk this research surfaced; SC5's `Body.auto()` is confirmed genuinely absent from http4k-core, requiring a new dependency + a never-attempted derivation) directly inform how EXAMPLE-02's five sub-claims should be planned, sequenced, and risk-gated |
</phase_requirements>

## Summary

Four of the five gaps this phase must close have an exact, already-measured, real-JVM-executed call shape
sitting in a committed acceptance test (`Http4kConsumerProofTest.kt`, `KotlinxDatetimeConsumerProofTest.kt`)
or gate-evidence document — the planner should treat those call shapes as **prescriptive**, not exploratory:
copy them, don't re-derive them. Those four are `Status.OK.code`-style constant access (COMPANION-01),
`Response.create(status, version)`/`Response(status, version)` invoke-sugar (COMPANION-02), direct `T*`
`routes(h1, h2)` vararg calls via `import org.http4k.routing.{bind, routes}` (VARARG-01), and
`org.http4k.lens.LensSpecKt.string(org.http4k.lens.Query)` / `Path.of("id", "", Collections.emptyMap())`
construction plus `lens.meta.location` / `lens.invoke(request)` / `lens.extract(request)` access
(QUERYFACADE-01 + pre-existing LENS-01/FBOUND-01).

**The fifth gap is where this research earns its keep.** ROADMAP's own SC4 says the rewrite must call real
`Clock.System.now().toLocalDateTime(zone)` — but DEFAULTBRIDGE-01 (Phase 39), the fix this success criterion
depends on, never actually fixed that call. DEFAULTBRIDGE-01's own scope was narrowly `atStartOfDayIn`/
`toInstant`/`localDateTimeToInstant`'s `$default`/`OverloadMarker` sentinel problem. `toLocalDateTime` hits a
**different, still-open, unassigned defect** — Thread 6a in `post-v1.4-candidates.md`: `LocalDateTimeKt` and
`TimeZoneKt` both independently declare a real, legitimately-overloaded top-level `toLocalDateTime`, and
Kettle's one-`$package`-object-per-file model collides the two, producing a real dotc "Toplevel definition X
is defined in ... and also in ..." error — confirmed present in Phase 33's own pre-fix evidence and **still
present after Phase 33's fix landed**, never touched by any phase since. No requirement ID, no v1.5 phase, and
no v2-backlog entry (A8/A9/A10) currently owns this defect. Nothing in `39-GATE-EVIDENCE.md`,
`KotlinxDatetimeConsumerProofTest.kt`, or ROADMAP's own Phase 41 dependency-status paragraphs claims
`toLocalDateTime` was ever re-measured. Also newly measured in this research pass, via `javap` against the
real jar: `org.http4k.core.Body.Companion` (http4k-core 6.58.0.0) declares only `create(String)`/
`create(ByteBuffer)`/`create(InputStream, Long)` — **no `auto()` method exists in http4k-core at all**,
confirming ROADMAP's own note that `Body.auto()` requires a separate `http4k-format-{jackson,moshi,...}`
artifact Kettle has never derived before, an artifact-availability question this phase's plan must resolve,
not assume.

**Primary recommendation:** Sequence this phase like v1.4 Phase 34 did — a Wave-0 spike (or two) measuring
the two genuinely open questions (SC4's real `toLocalDateTime` call shape against the real jar; SC5's
`Body.auto()` artifact-availability, both compile- and derive-time) BEFORE committing to a `Main.scala`
rewrite plan, then one wave per proven-safe gap swap, then a README/verify.sh wave, then a CLOSING gate wave.
Do not plan the SC4/SC5 rewrite tasks as if their call shapes are already proven — they are not.

## Standard Stack

Not a library-selection problem — every dependency is already pinned in `build.sbt` and already the exact
version every fix phase measured against. No version bump is expected unless SC5's spike concludes a new
`http4k-format-*` dependency is needed.

### Core (already in `build.sbt`, unchanged unless SC5 needs an addition)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `org.http4k:http4k-core` | 6.58.0.0 | REST server/client, Status/Response/routes/Lens | Exact version `Http4kConsumerProofTest.kt` derives and measures against |
| `org.jetbrains.kotlinx:kotlinx-datetime-jvm` | 0.8.0 | `Event`'s domain date/time type | Exact version `KotlinxDatetimeConsumerProofTest.kt` derives and measures against |
| `io.arrow-kt:arrow-core-jvm` | 2.2.3 | `Either`/`Option`/`Ior` (unrelated to this phase's five gaps — leave untouched) | Already real since v1.0 |
| `com.squareup.okhttp3:okhttp-jvm` | 5.5.0 | `RequestBody` construction (unrelated to this phase's five gaps — leave untouched) | Already real since v1.4 Phase 32 |
| `org.jetbrains.kotlin:kotlin-stdlib` | 2.4.0 | Transitive runtime dep for `kotlin.jvm.functions.Function1` etc. | Already pinned |

**Version verification (2026-09-16):** confirmed via the local Gradle cache
(`~/.gradle/caches/modules-2/files-2.1/org.http4k/http4k-core/6.58.0.0/`) and direct `javap` inspection of the
real jar — see "Open Questions" for what that inspection found regarding `Body.auto()`.

### Possible new dependency (ONLY if SC5's spike is GO)
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `org.http4k:http4k-format-jackson` (or `-moshi`/`-gson`) | match http4k-core's own 6.58.0.0 line if published | Supplies the actual `Body.auto()` extension + a JSON `AutoMarshallingJson` | Only if the Wave-0 spike proves this artifact (a) resolves at that version, (b) derives cleanly through Kettle with zero new engine gaps, (c) compiles/executes a real `Body.auto<Event>().toLens()` round-trip — this is a genuinely new derivation Kettle has never attempted, not a proven path |

No installation command applies — `examples/consumer-showcase` is an sbt project; dependencies are added as
`libraryDependencies` entries in `build.sbt`.

## Architecture Patterns

### v1.4 Phase 34's own wave structure (the cited structural precedent, confirmed by reading its 5 plans)
Phase 34 (four gaps, not five — `data object`, multi-file-class merge, `ByteArray` overloads, corrupted
classfile) sequenced as:
- **Wave 1 (34-01):** a throwaway Wave-0 SPIKE — a real, compile-only probe against the real, unmodified jar,
  measuring an open risk (there: whether `org.http4k.routing.{bind,routes}` DSL would even compile) BEFORE
  any `EventApi` rewrite exists. Produces a written `VERDICT: GREEN|RED` document later waves depend on. The
  spike test file itself is NOT committed to `kettle-testkit` — only its verdict persists. Also: add the
  new/bumped real dependencies to `build.sbt` with nothing yet referencing them, confirm `./run.sh` still
  passes end-to-end (proves the new deps resolve/derive cleanly before any consuming code touches them).
- **Wave 2 (34-02):** the first real-API swap wave (there: kotlinx-datetime + http4k EventApi rewrite
  together, since both landed in the same `Main.scala` region). `must_haves.truths` explicitly **forbade**
  the still-blocked call shapes by name (`"Neither Clock.System.now().toLocalDateTime(...) nor ... appears
  anywhere in Main.scala"`) — i.e. the plan encoded a negative assertion for known-still-open gaps, not just
  a positive one for the fixed gap.
  should mirror this via its own SC4 negative assertion, in reverse.
- **Wave 3 (34-03):** the next real-API swap wave (there: OkHttp `RequestBody`) **plus the README rewrite**,
  bundled into the same wave rather than deferred to closing.
- **Wave 4 (34-04):** add/update `verify.sh` — a single automated command that runs the full `./run.sh` and
  greps captured stdout for every fixed construct's literal proof fragment, exiting non-zero if any is
  missing. Also write a `34-ACCEPTANCE.md` mapping each ROADMAP success criterion to the specific captured
  evidence line(s) that satisfy it.
- **Wave 5 (34-05, CLOSING):** `34-GATE-EVIDENCE.md` citing `34-ACCEPTANCE.md` rather than re-deriving the
  SC-by-SC case; full blanket both-legs engine gate; frozen-boundary `git diff` proof (zero `src/main`
  changes across the whole phase); `EXAMPLE-01` (this milestone's `EXAMPLE-02`) ticked Validated,
  Traceability/Coverage updated; `ROADMAP.md`/`STATE.md` hand-edited, no `gsd-tools` state mutation.

**Recommendation for Phase 41:** the same five-wave shape applies, but Wave 1 needs TWO spikes, not one — the
SC4 `toLocalDateTime` risk and the SC5 `Body.auto()` artifact-availability risk are both genuinely
unmeasured and independent of each other, unlike Phase 34's single open risk (the routing DSL). A `VERDICT`
document per spike, matching `34-ROUTING-SPIKE.md`'s own shape, lets the swap waves proceed from a cited fact
rather than an assumption, exactly as `34-02` was gated on `34-01`'s verdict.

### Anti-Patterns to Avoid
- **Assuming a ROADMAP success-criterion call shape is proven just because its requirement is `[x]
  Validated`.** DEFAULTBRIDGE-01 is Validated — but Validated only covers `atStartOfDayIn`/`toInstant`, not
  the literal `toLocalDateTime` call SC4 names. Always trace a success criterion back to the specific
  acceptance-test method (or gate-evidence SC section) that measured it, not just the requirement's overall
  status.
- **Reading `.invoke(...).status` off a `RoutingHttpHandler`/`RoutingHandler<R,F,Self>` result directly.**
  This hits a separate, still-open, non-VARARG-01 `IncompatibleClassChangeError` (found by plan 40-11,
  `deferred-items.md`). Plain `router.invoke(req)` assigned to a `Request => Response`-typed value (exactly
  what `Main.scala` line 287 already does today) does NOT hit this — only an immediately-chained `.status`
  access on the raw `invoke()` return does. Route real request dispatch through the actual HTTP round-trip
  (`HttpSection`'s real client against the real running `SunHttp` server), which is what `Main.scala` already
  does and does not touch this bug at all.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Proving a real-API call shape compiles/executes | A fresh, hand-guessed Scala snippet | The exact snippet already compiled+executed by the fix phase's own acceptance test (quoted verbatim below) | Four of five call shapes are already measured against the exact real jar this phase uses; guessing risks a subtly wrong member spelling (e.g. `getMeta().getLocation()` vs `.meta.location` — the QUERYFACADE-01 test tried BOTH and only one resolved) |
| Verifying whether `toLocalDateTime`/`Body.auto()` work | Assuming ROADMAP's SC text is achievable as literally worded | A real, throwaway compile-only spike (mirroring `34-01`'s own `34-ROUTING-SPIKE.md` precedent) | Both are genuinely unmeasured by any existing test; guessing either direction (assume works / assume blocked) risks either a silently-wrong rewrite or an unnecessarily weakened one |

**Key insight:** this phase is almost entirely "wire the already-proven call shape into the example," not
"discover a call shape." The one place real investigation is still owed is exactly the two items no fix
phase's evidence covers — treat those as first-class spike tasks, not planning-time assumptions.

## Common Pitfalls

### Pitfall 1: SC4's literal call (`Clock.System.now().toLocalDateTime(zone)`) may not compile at all
**What goes wrong:** `LocalDateTimeKt` and `TimeZoneKt` (two unrelated Kotlin files) each declare a real,
legitimately-overloaded top-level `toLocalDateTime`. Kettle emits each file as its own Scala `$package`
object; referencing `toLocalDateTime` from either forces dotc to resolve a name declared in two different
derived facades, producing "Toplevel definition X is defined in ... and also in ..." — the SAME diagnostic
shape MULTIFILE-01 fixed, but a structurally different, still-open root cause (Thread 6a,
`post-v1.4-candidates.md` lines 254-280).
**Why it happens:** Kettle's per-file-facade → per-`$package`-object model doesn't replicate Kotlin's own
per-file top-level scoping when two unrelated files legitimately share a simple name.
**How to avoid:** Run a real, throwaway compile probe against the real `kotlinx-datetime-jvm:0.8.0` derived
jar BEFORE planning the `DateTimeSection` rewrite: `Clock.System.now().toLocalDateTime(zone)` (or
`.toLocalDateTime(TimeZone)` however it's actually referenced) as a standalone expression. If it hits this
collision, the honest path is either (a) document SC4 as measured-blocked with a cited gate-evidence entry
and route it to v1.5's future/deferred backlog (matching how Phase 40 left VARARG-01 measured-PARTIAL rather
than force-ticking it), or (b) — since "Claude's Discretion" covers the exact observable shape per gap —
substitute the ALREADY-PROVEN `atStartOfDayIn`/`toInstant` call shape (`LocalDate(...).atStartOfDayIn(zone)`,
`LocalDateTime(...).toInstant(zone)`) as the DEFAULTBRIDGE-01 demonstration instead of the literal
`Clock.System.now().toLocalDateTime(zone)` text, since both equally demonstrate "$default/OverloadMarker
route-around removed" (DEFAULTBRIDGE-01's actual, narrower fix), just not literally ROADMAP's chosen example
call. Either way this must be a **named, disclosed decision** in the phase's own output, not a silent
substitution — flag to the user/coordinator before committing.
**Warning signs:** `scalac` reporting `Toplevel definition ... is defined in ... and also in ...` naming
`kotlinx/datetime/LocalDateTimeJvm$package` / `kotlinx/datetime/TimeZoneJvm$package` (or their common-part
siblings) — the exact shape already reproduced in `33-03-broad-surface-scala-3.8.4.txt`.

### Pitfall 2: SC5's `Body.auto()` requires a dependency that doesn't exist in `http4k-core`
**What goes wrong:** `javap` against the real `http4k-core-6.58.0.0.jar` (this research's own direct
measurement) shows `org.http4k.core.Body$Companion` declares exactly three methods —
`create(String)`/`create(ByteBuffer)`/`create(InputStream, Long)` — and no `auto` method anywhere. `Body.auto`
is an extension shipped by a separate `http4k-format-{jackson,moshi,gson,...}` artifact, paired with an
actual JSON library (e.g. Jackson) — neither is in `build.sbt` today, and Kettle has never attempted to
derive `http4k-format-jackson` (a real, published Kotlin artifact) before.
**Why it happens:** ROADMAP named `Body.auto()` as one of SC5's three required Lens-API call sites without
first confirming the artifact was reachable — `40.1-04-SUMMARY.md`/ROADMAP's own Phase 41 dependency-status
paragraph already flag this honestly ("`Body.auto()` remains untested — a separate artifact-availability
question, not a Kettle gap").
**How to avoid:** Spike it first: add `http4k-format-jackson` (pinned to whatever version line is actually
published alongside `http4k-core:6.58.0.0` — verify via Maven Central, do not assume version parity) plus its
own Jackson transitive deps, run the existing `./run.sh` pipeline with ONLY that new dependency added and
nothing yet referencing it (mirroring `34-01`'s own "add deps unreferenced, confirm pipeline still green"
step), then a small standalone compile+derive+execute probe of `Body.auto<SomeType>().toLens()`. If Kettle's
derivation of `http4k-format-jackson` surfaces a NEW engine gap, this phase's frozen boundary (examples-only,
zero engine `src/main` changes) means it CANNOT be fixed here — the honest outcome is documenting SC5's
`Body.auto()` sub-claim as blocked/deferred, not silently faking it.
**Warning signs:** any `DerivedJarAssembler` failure or `mapperUnsupported`/`skipped` entry naming a class
under `org.http4k.format.*` or the paired JSON library; any compile error referencing `Body.Companion` not
having an `auto` member.

### Pitfall 3: Lens EXTRACTION (`.invoke(request)`/`.extract(request)`) is unmeasured by any acceptance test
**What goes wrong:** every committed proof test exercises the Lens API's WRITE/introspection half
(`lens.inject(value, target)`, `lens.meta.location`) or construction half (`LensSpecKt.string(Query)`,
`Path.of(...)`), never the READ half needed to actually replace `req.query("status")`/`req.path("id")` in
`EventApi`.
**Why it happens:** no fix phase needed to prove extraction specifically — LENS-01/FBOUND-01/QUERYFACADE-01
all targeted the construction/injection path where the bugs actually lived.
**How to avoid:** this research independently confirmed (via direct `javap` against the real jar, not
training-data guessing) that `org.http4k.lens.Lens<IN,FINAL>` — `BiDiLens`'s own superclass — declares plain,
ordinary instance methods `public FINAL invoke(IN)` and `public FINAL extract(IN) throws LensFailure`
(`Lens` implements `LensExtractor<IN,FINAL> extends kotlin.jvm.functions.Function1<IN,FINAL>`). Neither uses
companion backing, vararg, or default parameters — the three mechanisms this milestone's five fixes actually
targeted — so extraction is very likely unaffected by any of them. Still: verify with a small compile+execute
probe (`statusLens.invoke(req)` or `.extract(req)`) as part of the SC5 wave rather than assuming; this is
LOWER risk than Pitfalls 1/2 but still genuinely new ground.
**Warning signs:** a `LensFailure` at runtime for `.extract(...)` on a lens built via `.optional(...)` where
the parameter is genuinely absent (expected — `.optional` should return the extraction as `null`/not throw;
`.required` throws `LensFailure` on absence) — confirm which builder (`optional` vs `required`) matches each
existing `Option(req.query(...))`/`Option(req.path(...))` call site's own null-handling semantics before
swapping.

## Code Examples

Verified patterns lifted VERBATIM from already-committed, already-passing acceptance tests (source file +
line range cited per snippet) or from direct `javap` measurement against the real jar (this research pass).

### Gap 1 — `Status.OK` and sibling constants (COMPANION-01)
```scala
// Source: kettle-testkit/src/test/kotlin/.../Http4kConsumerProofTest.kt:759-766
// (real JVM execution measured: okCode()=200, createdCode()=201)
org.http4k.core.Status.OK.code
org.http4k.core.Status.CREATED.code
org.http4k.core.Status.OK.description
```
Replaces `Main.scala`'s current `Status.fromCode(200)`/`Status.fromCode(201)`/etc. (lines ~194-205). Idiomatic
property access (`.code`, not `.getCode()`) — matches Kettle's Kotlin-property-to-Scala-property convention,
confirmed working by the same test.

### Gap 2 — `Response.create(...)` (COMPANION-02)
```scala
// Source: kettle-testkit/src/test/kotlin/.../Http4kConsumerProofTest.kt:872-880
// (real JVM execution measured: viaInvokeSugar()=200, viaRealJvmName()=201)
org.http4k.core.Response(org.http4k.core.Status.OK, "HTTP/1.1").status.code        // invoke-sugar
org.http4k.core.Response.create(org.http4k.core.Status.CREATED, "HTTP/1.1").status.code  // real @JvmName
```
Replaces `Main.scala`'s `jsonResponse`'s `MemoryResponse(status, ..., emptyBody, "HTTP/1.1")` construction
(lines ~219-223). ROADMAP's SC2 names `Response.create(...)` specifically — use that form (both are proven,
`.create` is the one ROADMAP names by name).

### Gap 3 — `routes(vararg ...)` real `T*` syntax (VARARG-01)
```scala
// Source: kettle-testkit/src/test/kotlin/.../Http4kConsumerProofTest.kt:1277-1290
// (real JVM execution measured: routes(h1, h2).getRoutes().size() == 2)
import org.http4k.routing.{bind, routes}
import org.http4k.core.{Method, Request, Response, Status}

val h1 = "/r1".bind(Method.GET).to((req: Request) => Response(Status.OK, "HTTP/1.1"))
val h2 = "/r2".bind(Method.GET).to((req: Request) => Response(Status.CREATED, "HTTP/1.1"))
routes(h1, h2)   // direct T* vararg call -- no fully-qualified HttpKt, no java.util.List.of
```
Replaces `Main.scala`'s `org.http4k.routing.HttpKt.routes(java.util.List.of(...))` (lines ~277-285). The
consumer's own compiled call site must resolve to one of the derived facade's real
`@targetName`-disambiguated names (`routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair`) — this happens
automatically via the plain `routes(...)` import+call, no manual name reference needed.

### Gap 4 — typed Lens API construction + introspection (QUERYFACADE-01 + LENS-01/FBOUND-01)
```scala
// Source: kettle-testkit/src/test/kotlin/.../Http4kConsumerProofTest.kt:590-626 (member-spelling contingency
// measured: lens.getMeta().getLocation() does NOT compile; lens.meta.location DOES)
val spec = org.http4k.lens.LensSpecKt.string(org.http4k.lens.Query)
val lens = spec.required("name", "", java.util.Collections.emptyMap())
lens.meta.location   // idiomatic property spelling -- the one that resolves

// Source: Http4kConsumerProofTest.kt:504-505 (Path -- all 3 args required explicitly, no default-bridge
// support for this overload)
org.http4k.lens.Path.of("id", "", java.util.Collections.emptyMap())

// Injection (write) direction, proven -- Http4kConsumerProofTest.kt:492-493
lens.inject(value, target)
```
```scala
// EXTRACTION (read) direction -- NOT measured by any committed test; verified only via this research's own
// javap read of org/http4k/lens/Lens.class (Lens<IN,FINAL> implements LensExtractor<IN,FINAL>):
//   public FINAL invoke(IN)
//   public FINAL extract(IN) throws LensFailure
// Likely real shape for replacing req.query("status")/req.path("id") -- VERIFY with a real compile+execute
// probe before relying on it:
val statusLens = org.http4k.lens.LensSpecKt.string(org.http4k.lens.Query).optional("status", "", java.util.Collections.emptyMap())
statusLens.extract(req)   // or .invoke(req) -- both are plain interface methods, unmeasured but low-risk
```
`Body.auto()` deliberately has NO example here — see Pitfall 2, it requires an artifact not currently on the
classpath and was never attempted by any fix phase.

### Gap 5 — DEFAULTBRIDGE-01's actually-proven call shape (for reference/fallback if Pitfall 1 confirms SC4 blocked)
```scala
// Source: kettle-testkit/src/test/kotlin/.../KotlinxDatetimeConsumerProofTest.kt:752-769
// (real JVM execution measured: zoned()="2024-01-01T00:00:00Z", instant()="2024-01-01T12:00:00Z")
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant

val date = kotlinx.datetime.LocalDate(2024, 1, 1)
val zone = kotlinx.datetime.TimeZone.of("UTC")
date.atStartOfDayIn(zone).toString        // no OverloadMarker construction needed

val dt = kotlinx.datetime.LocalDateTime(2024, 1, 1, 12, 0, 0, 0)
dt.toInstant(zone).toString               // no OverloadMarker construction needed
```

## State of the Art

| Old (workaround, current `Main.scala`) | New (real API, this phase) | Fixed by | Impact |
|--------------------------------------|------------------------------|----------|--------|
| `Status.fromCode(200)` etc. (lines ~194-205) | `Status.OK.code` etc. | COMPANION-01, Phase 38 | Direct constant access, no fragile int-code round-trip |
| `MemoryResponse(status, headers, body, "HTTP/1.1")` (lines ~210-223) | `Response.create(status, "HTTP/1.1")` | COMPANION-02, Phase 38 | Real factory, no concrete-subclass reach-around |
| `org.http4k.routing.HttpKt.routes(java.util.List.of(...))` (lines ~260-285) | `routes(h1, h2, ...)` real `T*` | VARARG-01, Phase 40 (gap-closure wave 40-08..40-11) | Idiomatic Scala varargs, no fully-qualified Java-List escape hatch |
| `java.time.LocalDateTime.now()` bridged manually into `kotlinx.datetime.LocalDateTime` (lines 79-88) | **UNRESOLVED — see Pitfall 1.** ROADMAP names `Clock.System.now().toLocalDateTime(zone)`; only `atStartOfDayIn`/`toInstant` are actually proven | DEFAULTBRIDGE-01 fixed a narrower problem than SC4 names | Real risk this phase's plan must resolve with a spike, not assume |
| `req.query("status")`/`req.path("id")` lens-free extensions (lines 282-283); no `Body`/JSON lens usage anywhere today | `Query.string().optional(...)`/`Path.of(...)` extraction; `Body.auto()` — **latter unresolved, see Pitfall 2** | QUERYFACADE-01 (Phase 40.1) for Query/Path; nothing yet for `Body.auto()` | Query/Path swap is low-risk; `Body.auto()` needs its own spike and may end up documented-blocked |

**Deprecated/outdated:** the README's current "What this found" section (lines 86-210) documents all five as
still-residual; per the locked README decision, this entire section must be rewritten to describe the
post-Phase-41 state, citing the ACTUAL measured outcome of each gap (including, honestly, if SC4/SC5 end up
only partially closed).

## Open Questions

1. **Does `Clock.System.now().toLocalDateTime(zone)` (or any `toLocalDateTime` call) actually compile against
   the real `kotlinx-datetime-jvm:0.8.0` derived jar today?**
   - What we know: `atStartOfDayIn`/`toInstant` (DEFAULTBRIDGE-01's own actual scope) are proven working.
     `toLocalDateTime` hits a DIFFERENT, unrelated, still-open cross-facade name-collision defect
     (`post-v1.4-candidates.md` Thread 6a) that was measured RED before Phase 33's own fix and confirmed
     STILL present after it landed — no phase since has touched it, and it is not assigned to any requirement
     ID or tracked in the v2 backlog.
   - What's unclear: whether the collision is triggered merely by having both derived facades on the
     classpath (unconditional) or only by actually referencing the ambiguous name (use-triggered) — the
     `UtcOffset` sibling case in the same evidence file was use-triggered, suggesting `toLocalDateTime` is too,
     but this was never directly re-measured for `toLocalDateTime` specifically post-Phase-33.
   - Recommendation: a Wave-0 spike, mirroring `34-01`'s `34-ROUTING-SPIKE.md` precedent — a real, throwaway
     compile probe referencing `Clock.System.now().toLocalDateTime(zone)` against the real derived jar, with
     a written `VERDICT: GREEN|RED` document gating the `DateTimeSection` rewrite plan. If RED, escalate this
     explicitly (it may mean SC4 as ROADMAP-literally-worded is not achievable this phase) rather than
     silently substituting `atStartOfDayIn`/`toInstant` without disclosure.

2. **Is `http4k-format-jackson` (or another `http4k-format-*`) resolvable at a version compatible with
   `http4k-core:6.58.0.0`, and does Kettle derive it cleanly with zero new engine gaps?**
   - What we know: `Body.auto()` does not exist in `http4k-core` itself (confirmed via direct `javap` on the
     real jar this research pass performed) — it is a real, separate artifact, never before derived by
     Kettle, containing real Kotlin code Kettle has never seen.
   - What's unclear: whether that artifact's own real Kotlin shapes hit any NEW engine gap beyond this
     milestone's five — and if so, this phase's frozen boundary (zero engine `src/main` changes) means it
     literally cannot fix whatever it finds.
   - Recommendation: a second Wave-0 spike, independent of the first, with its own `VERDICT` document. A RED
     verdict here should be handled the same way ROADMAP's own Phase 40.1 dependency-status paragraph already
     handled it for the phase overall — name it plainly as a discharged-vs-still-open artifact-availability
     question, and let the phase's own closing gate render SC5 PASS/PARTIAL honestly rather than force a tick.

3. **What is the real, idiomatic Scala call shape for Lens EXTRACTION (`Query`/`Path` read direction)?**
   - What we know: `Lens<IN,FINAL>` (via `LensExtractor<IN,FINAL> extends Function1<IN,FINAL>`) declares
     plain `invoke(IN): FINAL` and `extract(IN): FINAL throws LensFailure` — ordinary interface methods, none
     of the three mechanisms (companion backing / vararg / default params) this milestone's fixes targeted.
   - What's unclear: which of `.invoke(...)` vs `.extract(...)` reads more idiomatically from Scala, and
     whether `.optional(...)`-built lenses return a Scala-friendly nullable/Option shape matching the existing
     `Option(req.query(...))` call sites' own null-handling.
   - Recommendation: low-risk relative to Open Questions 1/2 — fold verification into the SC5 rewrite wave
     itself (a real compile+execute probe) rather than a separate spike; the mechanism underneath is unlikely
     to be broken given it was never gated by any of this milestone's five fixes.

## Validation Architecture

`examples/consumer-showcase` has no unit-test framework — its own acceptance mechanism (matching v1.4 Phase
34's own precedent) is a shell script that runs the full real pipeline and greps captured stdout for literal
proof fragments.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | bash smoke-test script (`verify.sh`), no JUnit/ScalaTest in this example project |
| Config file | none — `examples/consumer-showcase/verify.sh` (already exists, written by Phase 34) |
| Quick run command | `cd examples/consumer-showcase && ./verify.sh` (runs the full 3-step `./run.sh` pipeline; not fast — publishes Kettle, publishes the sbt plugin, resolves/derives 5 real jars, forks a JVM) |
| Full suite command | same — there is no faster subset; this is the example's only automated gate |

### Phase Requirement → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| EXAMPLE-02 (SC1, Status) | real `Status.OK.code` prints/executes correctly | smoke (stdout grep) | `./verify.sh` — new `check "..."` line naming a `Status.OK`-derived literal | ❌ Wave: verify.sh update |
| EXAMPLE-02 (SC2, Response) | real `Response.create(...)` executes correctly | smoke (stdout grep) | `./verify.sh` — new `check` line | ❌ Wave: verify.sh update |
| EXAMPLE-02 (SC3, routes vararg) | real `routes(h1, h2, ...)` `T*` dispatches correctly | smoke (stdout grep) | `./verify.sh` — likely already partially covered by the existing `"routing DSL proof:"` check; extend if the class name observable changes | ❌ Wave: verify.sh update |
| EXAMPLE-02 (SC4, Clock/date) | the actually-achieved date/time call executes correctly | smoke (stdout grep) | `./verify.sh` — new `check` line; content depends on Open Question 1's resolution | ❌ Wave: verify.sh update, gated on Wave-0 spike |
| EXAMPLE-02 (SC5, Lens) | `Query.string()`/`Path.of()` (and `Body.auto()` if resolved) extract real request data correctly | smoke (stdout grep) + real end-to-end HTTP round-trip via `HttpSection` | `./verify.sh` — new `check` line(s); `Body.auto()` content depends on Open Question 2's resolution | ❌ Wave: verify.sh update, gated on Wave-0 spike |

### Sampling Rate
- **Per task commit:** no fast subset exists for this example project — real derive/compile/execute is the
  only signal. Avoid running `./verify.sh` more often than necessary given its cost (publishes + resolves +
  forks a JVM); prefer a smaller throwaway compile-only probe (mirroring `34-ROUTING-SPIKE.md`'s own pattern)
  for spike verification, reserving the full `./verify.sh` for confirming an actual `Main.scala` change.
- **Per wave merge:** `./verify.sh`
- **Phase gate:** `./verify.sh` green, both Scala 3 matrix legs (this example's `scalaVersion` is pinned to
  one leg at a time in `build.sbt` — matching every other real-library proof in this project, both legs must
  be exercised, likely via two separate `./verify.sh` runs with `build.sbt`'s `scalaVersion` temporarily
  swapped, or however this project's existing matrix-leg-switching convention works elsewhere)

### Wave 0 Gaps
- [ ] A `41-CLOCK-SPIKE.md` (or similarly named) throwaway compile probe + written `VERDICT`, resolving Open
      Question 1 before `DateTimeSection`'s rewrite is planned in detail
- [ ] A `41-BODYAUTO-SPIKE.md` throwaway probe + written `VERDICT`, resolving Open Question 2 before SC5's
      `Body.auto()` sub-claim is planned in detail (including whether a new `build.sbt` dependency is added
      at all)
- [ ] `verify.sh` needs new `check "..."` lines for whichever literal proof fragments the rewritten
      `Main.scala` actually prints for each of the five gaps — none of today's `check` lines name the NEW
      real-API call shapes (they still assert the OLD workaround-era output like `"200 OK"`/generic health
      checks, which stay valid, plus the pre-Phase-41 `"routing DSL proof: ... RoutingHttpHandler"` line)

## Sources

### Primary (HIGH confidence)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` (read in full,
  1687 lines) — exact real-API call shapes + real JVM execution results for COMPANION-01, COMPANION-02,
  VARARG-01 SC1/SC2, and QUERYFACADE-01's `Query$` supertype/`lens.meta.location` proof, all against real,
  unmodified `http4k-core:6.58.0.0`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` (read in
  full, 877 lines) — DEFAULTBRIDGE-01's own actual scope (`atStartOfDayIn`/`toInstant`), and the class-level
  KDoc's own explicit documentation of the still-open `toLocalDateTime` cross-facade collision (Finding 2)
- Direct `javap` inspection of the real, locally-cached `http4k-core-6.58.0.0.jar`
  (`~/.gradle/caches/modules-2/files-2.1/org.http4k/http4k-core/6.58.0.0/`) — `org.http4k.lens.Lens`,
  `LensExtractor`, `LensInjector`, `BiDiLens`, `BiDiLensSpec`, `org.http4k.core.Body$Companion` — confirms
  extraction method shapes and confirms `Body.auto()` genuinely does not exist in this artifact
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 41 section, lines 842-887, including its own
  Phase 40/40.1 dependency-status paragraphs) — requirement traceability and the already-partially-flagged
  SC5 artifact-availability risk
- `.planning/research/post-v1.4-candidates.md` Thread 6 (lines 254-280) — the still-open cross-facade
  `toLocalDateTime` collision, its own root-cause explanation, and confirmation it was never assigned to any
  requirement
- `.planning/milestones/v1.4-phases/34-milestone-acceptance/34-01-PLAN.md` through `34-05-PLAN.md` — the
  cited structural precedent's actual wave sequencing (read in full)
- `examples/consumer-showcase/src/main/scala/Main.scala`, `Describe.scala`, `README.md`, `build.sbt`,
  `run.sh`, `verify.sh` (all read in full) — exact current workaround locations and existing automated gate

### Secondary (MEDIUM confidence)
- `.planning/phases/40.1-query-facade-supertype-fix/40.1-04-SUMMARY.md` — corroborates `Body.auto()`
  untested/artifact-availability framing independently of ROADMAP's own paragraph

### Tertiary (LOW confidence)
- WebSearch for `http4k-format-jackson` Maven Central coordinates/version compatibility with
  `http4k-core:6.58.0.0` — inconclusive, did not confirm an exact matching published version; **must be
  re-verified directly against Maven Central before any `build.sbt` edit**, not assumed from this search

## Metadata

**Confidence breakdown:**
- Standard stack (gaps 1-3, Lens construction/injection half of gap 4): HIGH — exact call shapes copied
  verbatim from committed, passing acceptance tests measured against the exact same real jar this phase uses
- Gap 4's extraction (read) direction: MEDIUM — mechanism confirmed safe via direct bytecode inspection, but
  genuinely never exercised end-to-end by any test
- Gap 5 (SC4) and Body.auto() (part of SC5): MEDIUM-HIGH confidence that a REAL RISK EXISTS (well-sourced,
  multiple independent documents corroborate), LOW confidence on the actual outcome (GREEN or RED) since
  neither was re-measured in this research pass — that measurement is exactly what Phase 41's own Wave-0
  spikes must do
- Architecture/sequencing: HIGH — read all 5 of Phase 34's actual plan files in full, not summaries

**Research date:** 2026-09-16
**Valid until:** short — this research is tied to the exact current state of Phases 37-40.1's evidence and
this project's very active same-day development pace; re-verify Open Questions 1/2 with a fresh jar/evidence
check if more than a few days elapse before Phase 41 is planned/executed
