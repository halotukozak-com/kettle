# Phase 41 Wave-0 spike

Three genuinely-unmeasured risks 41-RESEARCH.md surfaced, resolved by real measurement against the real,
unmodified `kotlinx-datetime-jvm:0.8.0` and `http4k-core:6.58.0.0` derived jars -- not assumed. Full
transcripts: `evidence/41-01-spike-a-clock.txt`, `evidence/41-01-spike-c-lens-read.txt`,
`evidence/41-01-spike-b-format-jackson.txt`.

## Arm A -- SC4 (Clock.System.now().toLocalDateTime(zone))

**Probe (A1 -- ROADMAP SC4's literal, idiomatic shape):**
```scala
package kettle.consumer.datetime.spike

import kotlinx.datetime.toLocalDateTime

object ClockSpikeA1 {
  def go(): String = {
    val zone = kotlinx.datetime.TimeZone.of("UTC")
    val now = kotlin.time.Clock.System.INSTANCE.now()
    now.toLocalDateTime(zone).toString
  }
}
```
**Observed (verbatim):**
```
A1 success=false errorCount=2
-- Error: .../ClockSpikeA1.scala:3:7
3 |import kotlinx.datetime.toLocalDateTime
  |       ^
  |Toplevel definition toLocalDateTime is defined in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeKt$package.tasty)
  |and also in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/TimeZoneKt$package.tasty)
  |One of these files should be removed from the classpath.
-- [E008] Not Found Error: .../ClockSpikeA1.scala:9:8
9 |    now.toLocalDateTime(zone).toString
  |    ^^^^^^^^^^^^^^^^^^^
  |    value toLocalDateTime is not a member of kotlin.time.Instant
2 errors found
```

**Probe (A2 -- DIAGNOSTIC ONLY, fully-qualified escape hatch, never used in the rewrite):**
```scala
package kettle.consumer.datetime.spike

object ClockSpikeA2 {
  def go(): String = {
    val zone = kotlinx.datetime.TimeZone.of("UTC")
    val now = kotlin.time.Clock.System.INSTANCE.now()
    kotlinx.datetime.TimeZoneKt.toLocalDateTime(now, zone).toString
  }
}
```
**Observed:** `A2 success=true errorCount=0`; execution `SUCCEEDED: 2026-09-16T20:55:04.788912`.

**Probe (A3 -- CONTROL, verbatim from `KotlinxDatetimeConsumerProofTest.kt:752-769`):**
```scala
package kettle.consumer.datetime.spike

import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant

object ClockSpikeA3 {
  def zoned(): String = {
    val date = kotlinx.datetime.LocalDate(2024, 1, 1)
    val zone = kotlinx.datetime.TimeZone.of("UTC")
    date.atStartOfDayIn(zone).toString
  }
  def instant(): String = {
    val dt = kotlinx.datetime.LocalDateTime(2024, 1, 1, 12, 0, 0, 0)
    val zone = kotlinx.datetime.TimeZone.of("UTC")
    dt.toInstant(zone).toString
  }
}
```
**Observed:** `A3 success=true errorCount=0`; `zoned()` SUCCEEDED: `2024-01-01T00:00:00Z`; `instant()`
SUCCEEDED: `2024-01-01T12:00:00Z` -- the control passed, confirming the harness itself is sound, so A1's
failure is attributable to `toLocalDateTime` specifically.

VERDICT A: RED -- dotc's real "Toplevel definition toLocalDateTime is defined in kotlinx/datetime/LocalDateTimeKt$package.tasty and also in kotlinx/datetime/TimeZoneKt$package.tasty" error, confirmed present exactly as 41-RESEARCH.md Pitfall 1 / post-v1.4-candidates.md Thread 6a predicted, not a new finding; SC4's literal shape is unreachable. 41-03 substitutes the already-proven atStartOfDayIn/toInstant shape as DEFAULTBRIDGE-01's demonstration and 41-05 discloses the substitution explicitly in gate evidence; SC4 renders PARTIAL, never force-PASSed.

## Arm C -- SC5 lens extraction (read direction)

**Probe (`.extract(...)`, the only spelling attempted -- it compiled cleanly, so no `.invoke(...)` retry
fired):**
```scala
package kettle.consumer.http4k.spike

object QueryReadSpike {
  private val statusLens =
    org.http4k.lens.LensSpecKt.string(org.http4k.lens.Query)
      .optional("status", "", java.util.Collections.emptyMap())

  private def req(uri: String): org.http4k.core.Request =
    org.http4k.core.Request.create(org.http4k.core.Method.GET, uri, "HTTP/1.1")

  def queryPresent(): String = String.valueOf(statusLens.extract(req("/events?status=Upcoming")))
  def queryAbsent(): String = String.valueOf(statusLens.extract(req("/events")))
}

object PathReadSpike {
  private val idLens =
    org.http4k.lens.Path.of("id", "", java.util.Collections.emptyMap())

  private def req(uri: String): org.http4k.core.Request =
    org.http4k.core.Request.create(org.http4k.core.Method.GET, uri, "HTTP/1.1")

  def pathCompilesOnly(): String = String.valueOf(idLens.extract(req("/events/1")))
}
```
(Split into two independent objects after a first-attempt combined-object run masked the path finding behind
a shared `<clinit>` -- see `evidence/41-01-spike-c-lens-read.txt`'s "Methodology note" for the full
explanation.)

**Observed (verbatim):**
```
.extract(...) success=true errorCount=0
ARM C execution of QueryReadSpike.queryPresent -> SUCCEEDED: Upcoming
ARM C execution of QueryReadSpike.queryAbsent -> SUCCEEDED: null
ARM C execution of PathReadSpike.pathCompilesOnly -> THREW: java.lang.NoSuchMethodError:
  'org.http4k.lens.BiDiPathLens org.http4k.lens.Path$.of(java.lang.String, java.lang.String, java.util.Map)'
```

VERDICT C: RED -- Query extraction is fully GREEN (`.extract` resolves without a retry; `statusLens.extract(req)` on an `optional(...)`-built lens returns `"Upcoming"` when present and real `null` -- not a thrown `LensFailure` -- when absent, exactly the semantic `Option(req.query("status"))` relies on), but `org.http4k.lens.Path.of("id", "", ...)`'s own CONSTRUCTION throws `java.lang.NoSuchMethodError: 'org.http4k.lens.BiDiPathLens org.http4k.lens.Path$.of(...)'` at real JVM execution -- a NEW finding (the same companion-backing symptom family as COMPANION-01/02, but on `Path$`'s own `of` factory, never before measured at execution time; `37-04`/`40.1-GATE-EVIDENCE.md`'s prior "already independently reachable" claim was COMPILE-only, never executed). 41-03 uses real `Query.string().optional(...).extract(...)` for the query filter (GREEN), keeps `req.path("id")` as a documented route-around for the path id (`Path.of(...)` itself is broken, not just its extraction direction), and 41-05 reports this NEW engine gap explicitly rather than folding it into SC5's existing narrative; SC5 renders PARTIAL.

## Arm B -- SC5 Body.auto() / http4k-format-jackson

**Probe (B1 -- add the coordinate, unreferenced, confirm `./run.sh` still passes end to end):**
```scala
"org.http4k" % "http4k-format-jackson" % "6.58.0.0",
```

**Probe (B2/B3/B4 -- `BodyAutoSpike.scala`, throwaway, deleted at the end of this task):**
```scala
package kettle.consumer.showcase

object BodyAutoSpike {
  final case class Probe(id: Int, name: String)

  def main(args: Array[String]): Unit = {
    val autoOutcome =
      try {
        val spec = org.http4k.format.Jackson.auto[Probe](
          org.http4k.core.Body,
          "",
          org.http4k.lens.ContentNegotiation.None,
          org.http4k.core.ContentType.APPLICATION_JSON,
        )
        "auto() RETURNED: " + String.valueOf(spec)
      } catch { case t: Throwable => "auto() THREW: " + t }
    println("B3 auto() execution -> " + autoOutcome)

    val jsonOutcome =
      try {
        val j: org.http4k.format.AutoMarshallingJson[com.fasterxml.jackson.databind.JsonNode] =
          org.http4k.format.Jackson
        val spec = j.json(
          org.http4k.core.Body,
          "",
          org.http4k.lens.ContentNegotiation.None,
          org.http4k.core.ContentType.APPLICATION_JSON,
        )
        "json() RETURNED: " + String.valueOf(spec)
      } catch { case t: Throwable => "json() THREW: " + t }
    println("B4 json() execution -> " + jsonOutcome)
  }
}
```

B1 derive: SUCCEEDED end to end (`./run.sh` green, all four pre-existing proof lines unchanged). Kettle
derived all four new jars cleanly: `http4k-format-jackson-6.58.0.0.jar` (patched=2 created=0 backed=6
skipped=0), `http4k-format-core-6.58.0.0.jar` (patched=8 created=0 backed=10 skipped=2),
`http4k-realtime-core-6.58.0.0.jar` (patched=45 created=0 backed=104 skipped=7), and
`jackson-module-kotlin-2.22.2.jar` (patched=5 created=0 backed=10 skipped=0). No skip/diagnostic anywhere
names `auto` or `json` by member name.

B2 compile: `auto[Probe](...)` FAILED under both the `.INSTANCE.auto` and bare `.auto` spellings --
`value auto is not a member of object org.http4k.format.Jackson` both times. `json(...)` FAILED under both
the bare-receiver and `AutoMarshallingJson`-narrowed-receiver attempts, both with the identical
`Cannot resolve reference to type ... WsMessage ... Companion` dotc internal error, not an arity/type
mismatch on the wanted 4-arg overload.

B3 execute auto(): SKIPPED -- did not compile under either spelling tried. Real root cause (not a
member-spelling contingency): Kettle's mapper (`KotlinToScala3Mapper.kt`'s `KFunctionDecl.map`) ALREADY,
deliberately refuses any function carrying a `reified` type parameter (`UnsupportedConstruct
.REIFIED_TYPE_PARAMETER` -> `FUTURE-01`, cross-referenced in `docs/FEATURE_PARITY.md`'s "Reified generics ...
No representable Scala 3 shape exists ... reclassified out of scope" line) BEFORE any other mapping step, so
`auto` is excluded from the derived TASTY entirely -- it never becomes a callable Scala member at all. This
diverges from this plan's own `<interfaces>`-block prediction (compiles, then throws
`Intrinsics.needClassReification()` at execution) -- the measurement wins: Kettle's existing protection is
stronger than predicted (compile-time exclusion, not a runtime trap), though the underlying conclusion is the
same permanent Kotlin inline/reified language boundary, not a Kettle engine gap.

B4 execute json(): SKIPPED -- did not compile under either receiver-typing attempt tried (capped at two of
the three permitted attempts once the mechanism was clear). `AutoMarshallingJson.json` is one of four
same-named overloads (including `json(WsMessage$Companion)`); referencing ANY of them forces dotc to
complete every candidate's own signature before overload resolution proceeds -- the SAME already-disclosed
any-candidate-forces-completion mechanism `build.sbt`'s own `okio.ByteString` comment already documents for
`okhttp3.RequestBody.create(...)`, newly manifesting here because `org.http4k.websocket.WsMessage`'s own
companion type sits inside `http4k-realtime-core`'s own incompletely-derived websocket/SSE surface (visible
throughout B1's own derivation transcript as numerous "unresolved supertype classifier"/"unresolved
classifier on the classpath" `MetadataDiagnostic` entries for `ws.kt`/`sse.kt`/`WsResponse.kt`). A genuinely
NEW finding (a new manifestation of an already-tracked mechanism), named explicitly here, not silently
absorbed. B4 did NOT succeed -- no real JSON-body-lens demonstration via `http4k-format-jackson` is available
to 41-03 at all.

VERDICT B: RED (inline/reified boundary, plus a second, independent any-overload-completion block on the non-inline alternative) -- `auto()` never compiles: Kettle's own existing `REIFIED_TYPE_PARAMETER` mapper refusal (FUTURE-01, `docs/FEATURE_PARITY.md`) excludes it from the derived facade entirely, a stronger-than-predicted but same-category permanent Kotlin inline/reified language boundary, not a Kettle engine gap and not fixable inside this phase's frozen boundary. The documented non-inline alternative, `json(Body$Companion, ...)`, is ALSO blocked, but for a second, independent, already-tracked reason: it is one of four same-named `json` overloads, and referencing any of them forces dotc to complete every sibling's own signature, including `json(WsMessage$Companion)`, whose own type sits inside `http4k-realtime-core`'s incompletely-derived websocket surface -- the same any-candidate-forces-completion mechanism already disclosed for `okio.ByteString`/`okhttp3.RequestBody.create(...)`, newly named here for `WsMessage$Companion`. 41-03 does NOT use `Body.auto()` or `Jackson.json()`; the `http4k-format-jackson` dependency has been REVERTED out of `build.sbt` (confirmed byte-identical via `git diff --stat`); 41-05 renders SC5's `Body.auto()` sub-claim as structurally-out-of-scope (the reified boundary) plus reports the new `WsMessage$Companion` overload-completion finding, and SC5 is NOT force-PASSed on either.
