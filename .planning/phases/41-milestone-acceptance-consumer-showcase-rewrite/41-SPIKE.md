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
