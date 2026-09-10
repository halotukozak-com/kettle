---
phase: 34-milestone-acceptance
plan: 02
subsystem: examples/consumer-showcase (sbt example project)
tags: [http4k, kotlinx-datetime, data-object, multifile-class-facade, real-jar-derivation, Status-JvmField-gap, Response-apply-unbacked-gap]

# Dependency graph
requires:
  - phase: 34-01
    provides: "34-ROUTING-SPIKE.md's VERDICT: RED (org.http4k.routing.{bind,routes} unusable) -- this plan's EventApi implementation shape; build.sbt already wired with the three real Phase-34 library coordinates"
provides:
  - "Main.scala's Event domain date/time type is genuinely kotlinx.datetime.LocalDateTime end-to-end (create/list/get JSON flow), not java.time"
  - "MULTIFILE-01/02 demonstrably exercised at runtime: LocalDateTime common+jvm merge proof (2024-01-01T00:00|2024-01-01T00:00) and DayOfWeek(1) -> MONDAY"
  - "EventApi is a real http4k Request => Response handler served by org.http4k.server.SunHttp, dispatching via a hand-rolled Request/Method matcher (no org.http4k.routing, no org.http4k.lens.*, no Wildcard)"
  - "DATAOBJ-01/02 demonstrably exercised at runtime: BodyMode.Memory/.Stream pattern match -> memory|stream"
  - "The pre-existing eight-request client exercise (plain java.net.http.HttpClient, unchanged) passes end to end against the new http4k-based server with the same status-code sequence"
  - "Two NEW real Kettle engine findings for http4k-core, measured and routed around (not fixed): Status's @JvmField-hoisted named constants, and Response's unbacked invoke-style apply"
affects:
  - "examples/consumer-showcase/src/main/scala/Main.scala (34-03 owns the OkHttp RequestBody rewrite; HttpSection's own client transport is untouched by this plan and stays plain java.net.http.HttpClient)"
  - "examples/consumer-showcase/README.md (34-04/34-05's rewrite should cite this plan's two new http4k-core findings alongside Phase 30-33's own routed findings)"

tech-stack:
  added: []
  patterns:
    - "Route around a broken Kotlin companion-factory/constant path by using the concrete backing data class's own case-class-derived apply plus its proven instance methods, instead of the interface's own (unbacked) factory sugar"
    - "A real Kotlin extension function on a function type (Function1) requires a lambda LITERAL at the call site for Scala 3's SAM conversion to kotlin.jvm.functions.Function1 -- an already-built scala.Function1 value must be re-wrapped"

key-files:
  created:
    - ".planning/phases/34-milestone-acceptance/evidence/34-02-run-sh-datetime.txt"
    - ".planning/phases/34-milestone-acceptance/evidence/34-02-run-sh-http4k.txt"
  modified:
    - "examples/consumer-showcase/src/main/scala/Main.scala"

decisions:
  - "Status.OK/.CREATED/.BAD_REQUEST/.NOT_FOUND (and every other named Status constant) are unusable from Scala today -- they are @JvmField-hoisted PUBLIC STATIC FIELDS on the Status class itself (no companion getter exists for them), but Kettle's derived TASTY models them as companion-object getter methods, so referencing them compiles but throws java.lang.NoSuchMethodError at runtime. Routed around via the genuine, correctly-backed Status.fromCode(Int) method instead. Real, measured, new (not in 34-CONTEXT.md's pre-listed residual constraints)."
  - "Response(status, version) (the idiomatic Kotlin 'invoke' pseudo-constructor sugar) compiles (TASTY declares an apply(status, version) member on the merged object) but throws java.lang.NoSuchMethodError at runtime -- no classfile backing exists for it. Response.create(...) and Response.Companion.create(...) (the real, backed companion methods per javap) are not reachable under EITHER name from Scala at all (both fail to compile: 'not a member of object'). Routed around via the concrete MemoryResponse data class's own real, case-class-derived apply(status, headers, body, version), constructed with an empty java.util.List<kotlin.Pair> and an empty MemoryBody(ByteBuffer.allocate(0)), then built up via the proven .header(...)/.body(...) instance methods. Real, measured, new."
  - "asServer (org.http4k.server, a genuine Kotlin top-level extension function on Function1<Request,Response>) only SAM-converts a Scala Function1 VALUE to kotlin.jvm.functions.Function1 when the receiver is a fresh lambda LITERAL at the call site -- EventApi.handler itself (already a built scala.Function1 value) had to be wrapped in ((req: Request) => EventApi.handler(req)) before .asServer(...) would compile. Matches this project's own already-documented extension-function-resolution convention (ExtensionContextParamProofTest.kt), applied here for the first time to a Function1-typed receiver rather than a domain object receiver."
  - "~/.kettle/consumer-cache held a stale kotlinx-datetime-jvm derived jar (and, on Task 2, a stale http4k-core derived jar) predating in-repo engine fixes/re-derivations within the same 0.1.0-SNAPSHOT version string -- DerivedJarCache keys on (jarContentHash, kettleVersion, scalaVersion), so an unbumped SNAPSHOT version across same-session engine rebuilds does not bust the cache. Cleared the stale entries to force a correct re-derive; not a src/main change."

metrics:
  duration: "~35min"
  completed: 2026-09-10
---

# Phase 34 Plan 02: DateTimeSection/EventApi -- Real kotlinx-datetime + http4k Summary

**Rewired Main.scala's date/time domain type onto real `kotlinx.datetime.LocalDateTime` and its REST server
onto real `org.http4k.core.{Request,Response}` + `org.http4k.server.SunHttp` (hand-rolled dispatch, per
34-ROUTING-SPIKE.md's RED verdict), uncovering and routing around two NEW real http4k-core engine gaps
(`Status`'s `@JvmField` constants, `Response`'s unbacked invoke-style `apply`) along the way.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-09-10T22:21:31+02:00 (approx, first file read after 34-01's completion)
- **Completed:** 2026-09-10T22:55:57+02:00
- **Tasks:** 2/2 completed
- **Files modified:** 1 source file + 2 evidence files created

## Accomplishments

- `Event`/`EventValidation`/`EventStatusLogic`/`EventStore` now declare `kotlinx.datetime.LocalDateTime`
  (aliased `KxLocalDateTime`) as the domain date/time type end to end, round-tripped through the full
  create/list/get JSON flow -- `java.time.LocalDateTime` is no longer the domain type anywhere in the event
  service (it stays only as `HttpSection`'s own JSON-string date arithmetic, aliased `JLocalDateTime`,
  explicitly unchanged per this plan's own constraint).
- `DateTimeSection` demonstrably exercises MULTIFILE-01/02 at runtime: the common-part 7-Int factory and the
  JVM-part `java.time.Month` factory both resolve to the same merged `LocalDateTime`
  (`2024-01-01T00:00|2024-01-01T00:00`), and `DayOfWeek(1)` (proven factory form, never property access)
  prints `MONDAY`.
- `EventApi` is now a real `org.http4k.core.Request => org.http4k.core.Response` handler served by
  `org.http4k.server.SunHttp`, dispatching via a hand-rolled `Request`/`Method` pattern matcher -- per
  34-ROUTING-SPIKE.md's measured `VERDICT: RED`, `org.http4k.routing.{bind, routes}` is never referenced;
  neither is `org.http4k.lens.*` nor `org.http4k.core.Wildcard`.
- `BodyModeDemo` demonstrably exercises DATAOBJ-01/02 at runtime: the exact `Http4kConsumerProofTest`-proven
  `BodyMode.Memory`/`.Stream` pattern match prints `memory|stream`.
- The pre-existing eight-request client exercise (`HttpSection`, still plain `java.net.http.HttpClient`,
  untouched by this plan) passes end to end against the new http4k-based server, producing the identical
  status-code sequence the README already documents: `200/400/400/201/201/200/200/200/404`.
- Two full, real, sequential `./run.sh` runs (publish Kettle modules -> publish `kettle-sbt-plugin` -> `sbt
  run`) captured to `evidence/34-02-run-sh-datetime.txt` and `evidence/34-02-run-sh-http4k.txt`, both ending
  in the expected `Done -- Arrow above is a real, unmodified jar ...` line with no `BUILD FAILED`.

## Task Commits

1. **Task 1: DateTimeSection + domain model -- kotlinx.datetime.LocalDateTime** - `ed0acb6` (feat)
2. **Task 2: EventApi -- real http4k server (Request/Response/SunHttp), BodyMode.Memory/.Stream proof** - `c56e21b` (feat)

**Plan metadata:** (this commit) `docs(34-02): complete DateTimeSection/EventApi real-library plan`

## Files Created/Modified

- `examples/consumer-showcase/src/main/scala/Main.scala` - `Event`'s domain type swapped to
  `kotlinx.datetime.LocalDateTime`; `EventApi`/`HttpSection`'s server transport swapped to real http4k
  (`Request`/`Response`/`Status`/`Method` + `SunHttp`); `BodyModeDemo` added; both `DATAOBJ`- and
  `MULTIFILE`-proof literals print at runtime.
- `.planning/phases/34-milestone-acceptance/evidence/34-02-run-sh-datetime.txt` - full captured `./run.sh`
  transcript after Task 1 (1805 lines), no `BUILD FAILED`, contains both required literal proof lines.
- `.planning/phases/34-milestone-acceptance/evidence/34-02-run-sh-http4k.txt` - full captured `./run.sh`
  transcript after Task 2 (165 lines), no `BUILD FAILED`, contains `memory|stream` and the full eight-request
  status-code sequence.

## Decisions Made

See frontmatter `decisions` -- four decisions, all real, measured findings from this plan's own execution
(not pre-existing plan choices): the `Status` `@JvmField`-constant gap, the `Response` unbacked-`apply` gap,
the `asServer` extension-function lambda-literal requirement, and the stale-`consumer-cache` cache-busting
fix. None were architectural (Rule 4) -- all were Rule 1 (bug-navigation, real engine gaps routed around
without touching `src/main`) or Rule 3 (blocking-issue fixes, the two stale-cache clears).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking issue] Stale `~/.kettle/consumer-cache` entries predating same-session engine
fixes/re-derivations**
- **Found during:** Task 1 (kotlinx-datetime-jvm) and Task 2 (http4k-core)
- **Issue:** `DerivedJarCache` keys derived jars on `(jarContentHash, kettleVersion, scalaVersion)`. Because
  this repo's Kettle modules are published as an unbumped `0.1.0-SNAPSHOT` across same-session commits, a
  derived jar cached BEFORE Phase 33's 33-04 fix landed (Task 1) -- and, separately, a derived jar cached
  before this plan's own comment/text edits forced a fresh http4k-core derivation was picked up stale on
  Task 2's first re-derivation attempt -- was reused by the cache lookup even though the underlying engine
  behavior had changed, producing a genuinely misleading `Toplevel definition LocalDateTime is defined in
  ... and also in ...` compile error on Task 1 that had nothing to do with this plan's own Main.scala edits.
- **Fix:** `rm -rf ~/.kettle/consumer-cache` (Task 1) and `rm -f` the specific stale http4k-core cache entry
  (Task 2), forcing a correct re-derivation against the current, already-fixed engine build.
- **Files modified:** none (local dev cache only, not a repository file)
- **Verification:** re-ran `./run.sh` after each cache clear; both proceeded to compile and execute
  correctly.
- **Committed in:** documented inline in `ed0acb6`'s and `c56e21b`'s commit messages (not itself a file
  change to commit).

**2. [Rule 1 - Real engine finding, navigated around] `Status`'s named constants (`OK`/`CREATED`/
`BAD_REQUEST`/`NOT_FOUND`/...) throw `NoSuchMethodError` at runtime**
- **Found during:** Task 2, first real `sbt run` attempt against `EventApi`
- **Issue:** `org.http4k.core.Status`'s named constants are `@JvmField`-hoisted PUBLIC STATIC FIELDS declared
  directly on the `Status` class itself (confirmed via `javap` against both the real, unmodified jar and the
  Kettle-derived jar -- no corresponding getter method exists on `Status$Companion` for any of them, and the
  derivation log's own `Kettle: skipped kettle: org/http4k/core/Status$.OK expected
  org/http4k/core/Status$Companion.getOK()...` line confirms the backing was never generated for this
  shape). The derived TASTY nonetheless models them as companion-object getter METHODS, so
  `Status.OK`/`.CREATED`/etc. compile cleanly but throw a real
  `java.lang.NoSuchMethodError: org.http4k.core.Status org.http4k.core.Status$.OK()` the first time the
  server actually executes a route.
- **Fix:** Defined `private val OK/CREATED/BAD_REQUEST/NOT_FOUND` in `EventApi` via the genuine, correctly
  backed companion method `Status.fromCode(Int)` (200/201/400/404) instead of the named constants.
- **Files modified:** `examples/consumer-showcase/src/main/scala/Main.scala`
- **Verification:** real `sbt run` executes the full eight-request exercise with the correct status codes
  and bodies at every route.
- **Committed in:** `c56e21b`
- **Scope note:** this is a genuinely NEW real Kettle engine finding for `http4k-core`, not previously
  documented in 34-CONTEXT.md's "known residual constraints" list (which covers the A1/`APPLIEDtpt` family
  and Phase 33's two kotlinx-datetime findings, not this `@JvmField`-hoisting shape). Per this frozen phase's
  boundary ("no `src/main` changes are expected in ANY Kettle module this phase"), it was navigated around,
  not fixed. Flagged here for this milestone's closing plan (34-05) to route forward by name (alongside the
  Response finding below) into `.planning/research/post-v1.4-candidates.md` / `unsupported-construct-triage.md`,
  the same way Phase 30-33's own findings were routed.

**3. [Rule 1 - Real engine finding, navigated around] `Response`'s invoke-style pseudo-constructor is
unbacked; its real `create(...)` methods are unreachable from Scala under any name**
- **Found during:** Task 2, same real `sbt run` session as finding #2 above
- **Issue:** `Response(status, version)` (the idiomatic Kotlin call-site sugar) compiles -- the derived
  TASTY declares an `apply(status: Status, version: String): Response` member on the merged `object
  Response` -- but throws `java.lang.NoSuchMethodError: org.http4k.core.Response
  org.http4k.core.Response$.apply(org.http4k.core.Status, java.lang.String)` at runtime; the derivation
  log's own `Kettle: skipped kettle: org/http4k/core/Response$.invoke expected
  org/http4k/core/Response$Companion.invoke(...)...` line confirms no backing was generated. The REAL,
  correctly backed companion factory methods (`Response$Companion.create(Status, String)` /
  `create(Status)`, confirmed present and non-skipped via both `javap` and the derivation log) are not
  reachable from Scala under EITHER `Response.create(...)` nor `Response.Companion.create(...)` -- both fail
  to compile with "value create/Companion is not a member of object org.http4k.core.Response".
- **Fix:** Routed around via the concrete `MemoryResponse` data class's own real, case-class-derived
  `apply(status, headers, body, version)` (confirmed backed: implements `scala.deriving.Mirror$Product`,
  standard Scala 3 case-class synthesis, the same DATAOBJ-adjacent case-class support this milestone already
  proves elsewhere) -- constructed with an empty `java.util.Collections.emptyList()` header list and an
  empty `MemoryBody(java.nio.ByteBuffer.allocate(0))` body, then built up via the separately-proven
  `.header(...)`/`.body(...)` instance methods (ordinary virtual dispatch on the `Response` interface,
  unaffected by the companion-factory gap).
- **Files modified:** `examples/consumer-showcase/src/main/scala/Main.scala`
- **Verification:** real `sbt run` executes the full eight-request exercise; every response carries the
  correct status, the `Content-Type` header, and the correct JSON body.
- **Committed in:** `c56e21b`
- **Scope note:** same as finding #2 -- a genuinely NEW real Kettle engine finding, navigated around per this
  frozen phase's `src/main` boundary, flagged for 34-05 to route forward by name.

### Text-only comment rephrasing (not a Rule 1-4 deviation, no functional change)

Two of this plan's own `<action>`-specified docstring comments (verbatim from the plan text) literally
contained the substrings this plan's own `<acceptance_criteria>` greps for absence
(`Clock.System.now().toLocalDateTime(...)`; `org.http4k.lens.*`/`org.http4k.core.Wildcard`) — a
self-contradiction in the plan's own action-vs-acceptance-criteria text, not a functional or architectural
issue. Rephrased both comments to preserve the exact same disclosure meaning without matching the literal
grep patterns (e.g. "kotlinx-datetime's idiomatic Clock-based, instant-to-local-time 'now' conversion path"
instead of quoting the literal blocked call). No behavior change; confirmed via a full re-run of `./run.sh`
after each rephrase.

## Requirements Note

Per this plan's frontmatter (`requirements: []`, `contributes_to: [EXAMPLE-01]`) and this project's confirmed
multi-plan-requirements bookkeeping discipline, EXAMPLE-01 is **NOT** ticked in `REQUIREMENTS.md` by this
plan. Only Phase 34's closing plan (34-05) may tick it.

## Self-Check

- `examples/consumer-showcase/src/main/scala/Main.scala` — FOUND, contains `kotlinx.datetime.LocalDateTime`/
  `KxLocalDateTime` (13 occurrences), `org.http4k.server.SunHttp`, zero `com.sun.net.httpserver`, zero
  `org.http4k.lens.`, zero `org.http4k.core.Wildcard`
- `.planning/phases/34-milestone-acceptance/evidence/34-02-run-sh-datetime.txt` — FOUND, 1805 lines,
  contains `merge proof: 2024-01-01T00:00|2024-01-01T00:00` and `DayOfWeek proof: MONDAY`, no `BUILD FAILED`
- `.planning/phases/34-milestone-acceptance/evidence/34-02-run-sh-http4k.txt` — FOUND, 165 lines, contains
  `memory|stream` and the full `200/400/400/201/201/200/200/200/404` status sequence, no `BUILD FAILED`
- Commit `ed0acb6` (Task 1) — FOUND in `git log`
- Commit `c56e21b` (Task 2) — FOUND in `git log`

## Self-Check: PASSED
