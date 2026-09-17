# Phase 41 Gate Evidence — Milestone Acceptance: Consumer-Showcase Rewrite

**Measured:** 2026-09-17 · **Requirement:** EXAMPLE-02 · **Tools:** Gradle 9.6.1, Java 21 (OpenJDK 21.0.10,
Homebrew), Scala 3 matrix: default leg (resolved `kettleScalaLatestVersion` 3.9.0) + LTS floor 3.3.8; real
`arrow-core-jvm:2.2.3`, `http4k-core:6.58.0.0`, `kotlinx-datetime-jvm:0.8.0`, `okhttp:4.12.0` (all unmodified,
consumed straight from Maven Central via Kettle's own derivation)
**Frozen-boundary expectation (ROADMAP):** `examples/consumer-showcase` only; zero Kettle engine `src/main`
files touched.

This is Phase 41's designated closing-plan gate (41-05), backing all five of `ROADMAP.md` "### Phase 41"'s
success criteria and the milestone's own single requirement, **EXAMPLE-02**. Every "Measured" line below is
quoted verbatim from a committed evidence file — never a SUMMARY's paraphrase. Every "Absence proof" line is
a real `grep` run against the shipped `Main.scala` at this commit, distinguishing a live call site from a
comment-only historical citation where the two differ.

**Ground truth before this plan.** `41-WORKAROUND-SWEEP.md` (plan 41-01) inventoried all ten workaround/
route-around sites in `Main.scala`/`Describe.scala` before any of waves 2-4 touched the file, tagging five
as this milestone's own ROADMAP-named gaps (rows 1-5) and five as out-of-scope or intentional (rows 6-10).
`41-SPIKE.md` (plan 41-01) then measured, against the real unmodified jars, the three genuinely-unknown
risks: VERDICT A (SC4's literal `Clock.System.now().toLocalDateTime(zone)` shape) RED, VERDICT B (SC5's
`Body.auto()`) RED, VERDICT C (SC5's Lens extraction direction) RED-but-mixed (Query extraction GREEN, Path
construction a NEW finding). Plans 41-02/41-03 rewrote `Main.scala` against exactly these three verdicts;
plan 41-04 extended `verify.sh`/`run.sh` and proved both matrix legs green; this plan (41-05) renders the
final SC-by-SC verdict from all of the above.

---

## SC1

**ROADMAP criterion (verbatim):** "`examples/consumer-showcase` calls real `Status.OK` (and sibling
constants) directly, zero `Status.fromCode(Int)` route-around remaining, compiling and executing correctly."

**Before** (`41-WORKAROUND-SWEEP.md` row 1, pre-rewrite `Main.scala:202-205`, comment `194-201`):
constructed each `Status` via the companion **method** `Status.fromCode(Int)` (200/201/400/404) instead of
the real named constants, because the derived TASTY modeled http4k's `@JvmField`-hoisted PUBLIC STATIC
FIELDS on the `Status` class as companion-object methods, so referencing them by name threw
`NoSuchMethodError: org.http4k.core.Status org.http4k.core.Status$.OK()` at runtime.

**After** (`Main.scala:237-240`, `EventApi`):
```scala
private val OK = Status.OK
private val CREATED = Status.CREATED
private val BAD_REQUEST = Status.BAD_REQUEST
private val NOT_FOUND = Status.NOT_FOUND
```

**Measured**, quoted verbatim from `evidence/41-04-verify-scala-3.3.8.txt` (line 160) and
`evidence/41-04-verify-scala-3.9.0.txt` Transcript B (the real 3.9.0 leg, line 1925 — see that file's own
header for why Transcript A is a false-green sbt `++` no-op, not a real 3.9.0 run):
```
[info] Status proof: OK=200 OK | CREATED=201 | NOT_FOUND=404
```
Guarded by `verify.sh`'s own `check "Status proof: OK=200"` line (SC1).

**Absence proof:** `grep -c 'Status.fromCode' Main.scala` → `1`, but that one hit is the file-header
historical citation at line 11 ("real named `Status` constants ... replace `Status.fromCode(Int)`"), not a
call site — **0 live call sites**.

## Verdict: PASS

---

## SC2

**ROADMAP criterion (verbatim):** "`examples/consumer-showcase` calls real `Response.create(...)` directly,
zero `MemoryResponse`-apply route-around remaining, compiling and executing correctly."

**Before** (`41-WORKAROUND-SWEEP.md` row 2, pre-rewrite `Main.scala:219-223`, comment `210-218`): built every
JSON response via the concrete `MemoryResponse(status, headers, body, "HTTP/1.1")` case-class `apply`,
because neither `Response(status, version)` invoke-sugar (compiled, threw `NoSuchMethodError` — an unbacked
derived `apply` alias) nor `Response.create(...)` (did not compile at all) was usable at the time.

**After** (`Main.scala:282-285`, `EventApi.jsonResponse`):
```scala
private def jsonResponse(status: Status, body: String): Response =
  Response.create(status, "HTTP/1.1")
    .header("Content-Type", "application/json; charset=utf-8")
    .body(body)
```

**Measured**, quoted verbatim from `evidence/41-04-verify-scala-3.3.8.txt` (line 167) and
`evidence/41-04-verify-scala-3.9.0.txt` Transcript B (line 1932):
```
[info] POST /events (valid)              -> 201 {"id":1,"name":"Kettle demo","startsAt":"2026-09-12T10:00","endsAt":"2026-09-12T11:00","status":"Past"}
```
The `201` is produced entirely through `jsonResponse`'s own `Response.create(...)` call — guarded by
`verify.sh`'s own `check "POST /events (valid)              -> 201"` line (SC2).

**Absence proof:** `grep -c 'MemoryResponse' Main.scala` → `0`.

## Verdict: PASS

---

## SC3

**ROADMAP criterion (verbatim):** "`examples/consumer-showcase` calls real `routes(vararg ...)` directly,
zero fully-qualified non-vararg route-around remaining, compiling and executing correctly."

**Before** (`41-WORKAROUND-SWEEP.md` row 3, pre-rewrite `Main.scala:277-285`, comment `252-276`): dispatched
via `org.http4k.routing.HttpKt.routes(java.util.List.of(h1, h2, h3, h4))`, the third, non-vararg,
fully-qualified overload, because both real vararg overloads (`routes(vararg RoutingHttpHandler)`,
`routes(vararg Pair<Method, HttpHandler>)`) are declared with a `kotlin.Array<T>` parameter, hitting the
(at the time) unresolved generic-array vararg gap.

**After** (`Main.scala:337-343`, `EventApi.router`):
```scala
private val router =
  routes(
    "/health".bind(Method.GET).to((req: Request) => jsonResponse(OK, "OK")),
    "/events".bind(Method.POST).to((req: Request) => handleCreate(req.bodyString())),
    "/events".bind(Method.GET).to((req: Request) => handleList(Option(req.query("status")))),
    "/events/{id}".bind(Method.GET).to((req: Request) => handleGet(Option(req.path("id")).getOrElse(""))),
  )
```
a real Scala `T*` vararg call to `org.http4k.routing.routes(vararg RoutingHttpHandler)`, resolving to the
derived facade's `@targetName`-disambiguated `routes$vararg$RoutingHttpHandler` (VARARG-01, Phase 40
gap-closure wave).

**Measured**, quoted verbatim from `evidence/41-04-verify-scala-3.3.8.txt` (lines 159, 161) and
`evidence/41-04-verify-scala-3.9.0.txt` Transcript B (lines 1924, 1926):
```
[info] routing DSL proof: EventApi's router class = org.http4k.routing.RoutingHttpHandler
[info] vararg routes proof: 4
```
Guarded by `verify.sh`'s own `check "vararg routes proof: 4"` line (SC3).

**Absence proof:** `grep -c 'HttpKt.routes' Main.scala` → `0`; `grep -c 'java.util.List.of' Main.scala` →
`0`.

## Verdict: PASS

---

## SC4

**ROADMAP criterion (verbatim):** "`examples/consumer-showcase` calls real
`Clock.System.now().toLocalDateTime(zone)` directly, zero `$default`/`OverloadMarker` route-around
remaining, compiling and executing correctly."

**Before** (`41-WORKAROUND-SWEEP.md` row 4, pre-rewrite `Main.scala:79-88`, comment `75-78`): `nowKx()`/
`parseKx(s)` manually decompose a `java.time.LocalDateTime` into its seven `Int` fields and reassemble them
via `KxLocalDateTime`'s all-`Int` factory constructor, instead of using kotlinx-datetime's own idiomatic
Clock-based "now" conversion.

**After** — **DISCLOSED SUBSTITUTION, not the literal ROADMAP shape.** `41-SPIKE.md` VERDICT A (plan 41-01,
arm A1) measured the literal call, verbatim:
```scala
import kotlinx.datetime.toLocalDateTime
...
now.toLocalDateTime(zone).toString
```
against the real, unmodified `kotlinx-datetime-jvm:0.8.0` jar, and got a real, still-open dotc error:
```
Toplevel definition toLocalDateTime is defined in
  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeKt$package.tasty)
and also in
  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/TimeZoneKt$package.tasty)
One of these files should be removed from the classpath.
```
(post-v1.4-candidates.md Thread 6a's own predicted cross-facade collision, confirmed still present — not a
new finding, and unrelated to DEFAULTBRIDGE-01's own closed scope.) `nowKx()` (`Main.scala:98-100`)
therefore **keeps its java.time bridge unchanged**, disclosed as an honest partial in its own KDoc
(`Main.scala:86-97`). Separately, `describeClockPath()` (`Main.scala:128-130`) demonstrates the real,
already-proven DEFAULTBRIDGE-01 mechanism instead:
```scala
def describeClockPath(): String =
  val zone = kotlinx.datetime.TimeZone.of("UTC")
  kotlinx.datetime.LocalDate(2024, 1, 1).atStartOfDayIn(zone).toString
```
— a real reduced-arity `atStartOfDayIn` call with **no** `OverloadMarker` argument construction, exactly
the shape DEFAULTBRIDGE-01 (Phase 39) fixed, but not the `Clock.System.now().toLocalDateTime(zone)` call
SC4 names verbatim.

**Measured**, quoted verbatim from `evidence/41-04-verify-scala-3.3.8.txt` (line 155) and
`evidence/41-04-verify-scala-3.9.0.txt` Transcript B (line 1920):
```
[info] now in Europe/Warsaw -> 2026-09-17T09:13:12.051919 | merge proof: 2024-01-01T00:00|2024-01-01T00:00 | DayOfWeek proof: MONDAY | clock path proof: 2024-01-01T00:00:00Z
```
`clock path proof: 2024-01-01T00:00:00Z` proves the substituted `describeClockPath()` demonstration, not
the literal ROADMAP shape. Guarded by `verify.sh`'s own `check "clock path proof: 2024-01-01T00:00:00Z"`
line (SC4).

**Absence proof:** `grep -c 'Clock.System.now().toLocalDateTime' Main.scala` → `2`, both KDoc/comment
citations of the measured-blocked shape (`Main.scala:75`, `:87`), never a live call site — the literal
ROADMAP call was never attempted in shipped code (only measured, then deleted, in 41-01's own throwaway
spike).

## Verdict: PARTIAL

**Root cause, precisely:** a real, still-open dotc cross-facade top-level-name collision in the real,
unmodified `kotlinx-datetime-jvm:0.8.0` jar (`toLocalDateTime` independently declared in both
`LocalDateTimeKt$package` and `TimeZoneKt$package`), pre-existing and out of DEFAULTBRIDGE-01's own closed
scope, out of this phase's frozen boundary (examples-only; this phase cannot fix an engine defect). The
substituted demonstration (`describeClockPath()`) works perfectly and proves DEFAULTBRIDGE-01's own real
mechanism, but per this plan's own hard rule, a working substitution is not rounded up to PASS when
ROADMAP's own literal wording is not achieved.

---

## SC5

**ROADMAP criterion (verbatim):** "`examples/consumer-showcase` uses the real typed `Lens` API
(`Query.string()`, `Path.of()`, `Body.auto()`) directly, zero Lens-avoidance route-around remaining — all
five verified via real derive → real scalac compile → real JVM execution on both Scala 3 matrix legs."

**Before** (`41-WORKAROUND-SWEEP.md` row 5, pre-rewrite `Main.scala:282-283`, comment block `177-190`):
`handleList`/`handleGet` extracted query/path values via `org.http4k.routing`'s own lens-free
`Option(req.query("status"))` / `Option(req.path("id"))` extensions, and a hand-rolled `Json` object stood
in for `Body.auto()`, because a separate `org.http4k.lens.*` emission bug (`owner = null` threading gap)
blocked the typed Lens API entirely.

**After — three call sites, three different outcomes, none fully live-swapped into the router's own
dispatch:**

1. **`Query.string()`** (`Main.scala:256-258`, `EventApi.statusLens`):
   ```scala
   private val statusLens =
     org.http4k.lens.LensSpecKt.string(org.http4k.lens.Query)
       .optional("status", "", java.util.Collections.emptyMap())
   ```
   really constructed and really exercised — `lensProof` (`Main.scala:370`) reads
   `statusLens.meta.location`, a value only a genuinely-copied `Query$` facade state (QUERYFACADE-01,
   Phase 40.1) can produce. **But the router's own live query filtering (`Main.scala:341`) still calls
   `Option(req.query("status"))`, not `statusLens.extract(req)`** — the real lens is proven independently,
   not wired into the actual request-handling path. `41-SPIKE.md` VERDICT C measured
   `statusLens.extract(req)` fully GREEN (returns the present value or real `null`, matching
   `Option(req.query(...))`'s own null-handling), so the substitution was deliberate, not blocked — disclosed
   explicitly in `statusLens`'s own KDoc (`Main.scala:242-255`).
2. **`Path.of()`**: **NOT constructed anywhere.** `req.path("id")` (`Main.scala:342`) remains the live
   route-around. `41-SPIKE.md` VERDICT C also measured `Path.of("id", "", ...)`'s own CONSTRUCTION —
   independent of extraction — throwing at real JVM execution:
   ```
   ARM C execution of PathReadSpike.pathCompilesOnly -> THREW: java.lang.NoSuchMethodError:
     'org.http4k.lens.BiDiPathLens org.http4k.lens.Path$.of(java.lang.String, java.lang.String, java.util.Map)'
   ```
   a **NEW, still-open, companion-backing-family engine gap** (same symptom family as COMPANION-01/02, but
   on `Path$`'s own `of` factory, never before measured at execution time — 37-04's/`40.1-GATE-EVIDENCE.md`'s
   own prior "already independently reachable" claim was COMPILE-only, never executed). Disclosed in-source
   in both the class KDoc (`Main.scala:218-223`) and `statusLens`'s own KDoc (`Main.scala:250-255`).
3. **`Body.auto()`**: **NOT used.** `41-SPIKE.md` VERDICT B measured it excluded from the derived facade
   entirely by Kettle's own existing `REIFIED_TYPE_PARAMETER` mapper refusal (`FUTURE-01`,
   `docs/FEATURE_PARITY.md`) — a permanent Kotlin inline/reified language boundary, not a Kettle engine gap.
   The documented non-inline alternative, `Jackson.json(Body$Companion, ...)`, is ALSO blocked, for a
   second, independent, already-tracked reason: it is one of four same-named `json` overloads, and
   referencing any of them forces dotc to complete every sibling's own signature — including
   `json(WsMessage$Companion)`, whose own type sits inside `http4k-realtime-core`'s incompletely-derived
   websocket surface (the same any-candidate-forces-completion mechanism already disclosed for
   `okio.ByteString`/`okhttp3.RequestBody.create(...)` in `build.sbt`'s own comment). Disclosed in-source
   (`Main.scala:260-273`).

**Measured**, quoted verbatim from `evidence/41-04-verify-scala-3.3.8.txt` (lines 162, 171) and
`evidence/41-04-verify-scala-3.9.0.txt` Transcript B (lines 1927, 1936):
```
[info] lens proof: query
[info] GET  /events/1                    -> 200 {"id":1,"name":"Kettle demo","startsAt":"2026-09-12T10:00","endsAt":"2026-09-12T11:00","status":"Past"}
```
`lens proof: query` proves the standalone `statusLens` demonstration works, on both legs. `GET /events/1 ->
200` is the real Path ROUND-TRIP — but it goes through the still-route-around `req.path("id")` extraction,
not a Path-lens-backed one. Guarded by `verify.sh`'s own `check "lens proof: query"` and
`check "GET  /events/1                    -> 200"` lines (both SC5).

**Absence proof:** `grep -c 'Path.of(' Main.scala` → `2`, both comment citations of the measured
`NoSuchMethodError` (`Main.scala:219`, `:251`), never a live call site. `grep -c 'Body.auto' Main.scala` →
`2`, both comment citations (`Main.scala:224`, `:260`), never a live call site. `grep -c 'Option(req.query'
Main.scala` → `2` — one comment mention (`:249`) and **one LIVE call site** (`:341`, the router's own
dispatch). `grep -c 'Option(req.path' Main.scala` → `1`, **LIVE** (`:342`, the router's own dispatch). Both
original lens-avoidance route-arounds remain live in the actual request-handling path.

## Verdict: PARTIAL

**Root cause, precisely, per sub-claim:**
- `Query.string()`: real, constructed, and independently proven via `lensProof` — but deliberately NOT
  swapped into the router's own live dispatch (a scoping choice this plan's own predecessor made, disclosed
  in-source, not a defect), so the route-around it would replace is still live.
- `Path.of()`: blocked by a NEW, still-open, companion-backing-family engine gap
  (`Path$.of(...)` `NoSuchMethodError`), out of this phase's frozen boundary (examples-only) to fix.
- `Body.auto()`: blocked by a permanent Kotlin inline/reified language boundary (not a Kettle gap) plus a
  second, independent, already-tracked overload-completion crash on `json(WsMessage$Companion)`.

None of SC5's three named call sites is both fully constructed AND live-swapped into the router with zero
route-around remaining. Per this plan's own hard rule, a working partial substitution plus a precisely
root-caused blocker is not rounded up to PASS.

---

## Frozen boundary

From `evidence/41-05-frozen-boundary.txt` (anchor `20355096587b7f454f03a06113ac870580b79de1`, the commit
immediately preceding this phase's own first commit):

```
$ git diff --name-only 20355096587b7f454f03a06113ac870580b79de1..HEAD -- '*/src/main/*'
examples/consumer-showcase/src/main/scala/Main.scala
```

**Result: exactly ONE `src/main` file, and it is the example project's own source file, not a Kettle engine
file.** ROADMAP's own frozen-boundary expectation for this phase ("`examples/consumer-showcase` only; zero
Kettle engine `src/main` files touched") is met exactly — zero files touched across
`kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/
`kettle-consumer`/`kettle-consumer-support`/`kettle-gradle-plugin`/`kettle-testkit`/`kettle-util` anywhere
in this phase's whole five-plan span. The complete file set this phase touched (`git diff --name-only`
against the same anchor): four `examples/consumer-showcase` files (`README.md`, `run.sh`, `Main.scala`,
`verify.sh`), seven evidence transcripts under this phase's own `evidence/` directory (41-01 through 41-04),
this plan's own three new evidence files, and this phase's own `.planning` planning/summary/bookkeeping
documents — no other module, no other example, no stray file. `git ls-files | grep -E
'Phase41Spike|BodyAutoSpike|consumer/scratch/'` → no match — every throwaway spike file from plan 41-01 was
deleted before that plan's own final commit, confirmed again here.

---

## Blanket gate

From `evidence/41-05-blanket-gate-scala-default.txt` and `evidence/41-05-blanket-gate-scala-3.3.8.txt` (this
plan's own Task 1):

```
default leg (resolved 3.9.0): 268 classes / 1800 tests / 0 failures / 0 errors / 0 skipped
3.3.8 leg (LTS floor):        268 classes / 1800 tests / 0 failures / 0 errors / 3 pre-existing,
                               version-gated skips (ExtensionAmbiguityAcceptanceTest family, matching
                               Phase 37's own recorded baseline by test class AND method name exactly)
```

Every command `BUILD SUCCESSFUL`, run strictly sequentially with `--rerun-tasks`, across all ten
subprojects (`kettle-util` is new since Phases 39/40's own concurrent cleanup wave — a `src/main`-only
module, 0 tests by construction). The `TargetNameSpikeTest`/`DerivedTastyLoadSweep` pre-existing flake
(`.planning/phases/40.1-query-facade-supertype-fix/deferred-items.md`) reproduced on both legs during this
gate's own command 7 (`:kettle-testkit:test` standalone) and, on the 3.3.8 leg, additionally inside command
8's own aggregate `check` graph — each occurrence re-run once per this plan's own mandated protocol, and
every re-run came back clean, confirming it is still non-deterministic rather than a hard regression, on
both legs.

**This discharges the milestone-end v1.5 full rerun explicitly deferred from Phase 39
(`ROADMAP.md:609`) and Phase 40 (`ROADMAP.md:1199-1201`) to cover Phases 39/40/41 together**, per the
standing user instruction both prior gate-evidence documents recorded. The delta against Phase 38's own
last-measured full-blanket baseline (260c/1724t nine subprojects, both legs) is +8 classes/+76 tests/+1 new
subproject, fully attributable to Phases 39/40/40.1's own new test files (itemized in full in
`41-05-blanket-gate-scala-default.txt`'s own "Delta" section) — Phase 41 itself adds zero new Kettle engine
test files.

---

## New findings

**Not empty.** Two findings this phase's own Wave-0 spike (41-01) surfaced, both already disclosed
in-source by plan 41-03 and named again here for explicit report-back, per this plan's own mandatory
instruction — neither is absorbed into this phase's own scope, since both are out of this phase's frozen
boundary (examples-only) to fix:

1. **`org.http4k.lens.Path$.of(...)`'s own CONSTRUCTION throws `NoSuchMethodError` at real JVM execution.**
   First measured by 41-01's own Wave-0 spike (`41-SPIKE.md` VERDICT C, arm C), against the real, unmodified
   `http4k-core:6.58.0.0` jar. This is a companion-backing-family defect (same symptom shape as
   COMPANION-01/02: a derived facade forwarder targeting a member the real classfile does not declare under
   that name), specifically on `Path$`'s own `of` factory, never before measured at execution time —
   `37-04`'s own Rung C measurement and `40.1-GATE-EVIDENCE.md`'s own "already independently reachable"
   claim were both COMPILE-only, never executed. Disclosed in-source (`Main.scala:218-223`, `:250-255`), and
   is directly why SC5's Path sub-claim renders PARTIAL above. **No requirement ID; not assigned to any
   phase.** Recommend: a small, targeted follow-up phase (or fold into a future companion-backing hardening
   pass alongside COMPANION-01/02's own family) to extend the field-backed/alternate-name-accessor mechanism
   Phase 38 built to `Path$.of`'s specific forwarder shape.
2. **`json(WsMessage$Companion)`'s own any-candidate-forces-completion crash blocks
   `http4k-format-jackson`'s non-inline `AutoMarshallingJson.json(...)` alternative.** First measured by
   41-01's own Wave-0 spike (`41-SPIKE.md` VERDICT B, arm B4), against the real, unmodified
   `http4k-format-jackson:6.58.0.0`/`http4k-realtime-core:6.58.0.0` jars. This is a new manifestation of an
   ALREADY-TRACKED mechanism (`build.sbt`'s own `okio.ByteString` comment already documents the identical
   any-overload-completion-forces-every-sibling's-signature crash for `okhttp3.RequestBody.create(...)`) —
   newly named here for `WsMessage$Companion`'s own type, which sits inside `http4k-realtime-core`'s
   incompletely-derived websocket/SSE surface. Disclosed in-source (`Main.scala:260-273`). **No requirement
   ID; not assigned to any phase.** Recommend: routed together with the pre-existing `okio.ByteString`
   finding into a future "incompletely-derived transitive surface" hardening pass — both share the same root
   mechanism (an unresolved-classifier-heavy incompletely-derived module forcing eager completion of every
   overload candidate), so a single fix is likely to close both.

Both findings are named explicitly here, in this document, rather than silently absorbed into SC5's own
narrative or left for a future phase to rediscover independently.

---

## Bookkeeping call

**EXAMPLE-02 is NOT ticked.** Of this document's five `## Verdict:` lines, **three render PASS (SC1, SC2,
SC3)** and **two render PARTIAL (SC4, SC5)**. Per this plan's own explicit, non-negotiable instruction —
"EXAMPLE-02 gets `[x]`/Validated only if every one of the five success criteria renders `## Verdict: PASS`
in `41-GATE-EVIDENCE.md` on both matrix legs" — EXAMPLE-02 stays `[ ]`/Pending in `REQUIREMENTS.md`. This is
plan 40-07's own precedent (VARARG-01 left honestly Pending against a measured PARTIAL) applied identically
here: a real, measured mechanism for three of five criteria, plus two precisely root-caused, disclosed
blockers, is recorded instead of a tick that is not true.
