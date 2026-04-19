package kotlin.time

/** Scala-side idiomatic literal syntax for kotlin.time.Duration.
 *
 * Mirrors Kotlin's `500.milliseconds` / `5.seconds` / `2.hours` extension
 * properties by delegating to the kotlin-stdlib static facade
 * `kotlin.time.DurationKt.toDuration(receiver, DurationUnit.X)`.
 *
 * Usage:
 * {{{
 *   import kotlin.time.DurationSyntax.*
 *   val timeout: kotlin.time.Duration = 500.milliseconds
 *   val tiny:    kotlin.time.Duration = 10L.nanoseconds
 *   val slow:    kotlin.time.Duration = 2.5.seconds
 * }}}
 *
 * Zero generator involvement — this file is entirely hand-written and lives
 * under the `runtime` module. Extensions delegate directly to the Kotlin stdlib
 * static facade `DurationKt.toDuration(receiver, DurationUnit.X)` rather than
 * through the generated `object _ktInterop` in `kotlin_time_extensions.scala`
 * because that generated object lives in the `example` module and is not on
 * the `runtime` classpath.
 *
 * Note: at JVM level `kotlin.time.Duration` is an inline value class erased to
 * `long`. Scala 3's classfile reader surfaces the raw `Long` return type from
 * `DurationKt.toDuration`. The `asInstanceOf[kotlin.time.Duration]` cast below
 * is a zero-cost identity conversion (same bits, value-class erasure).
 */
object DurationSyntax:

  // ── Long receiver (DUR-01) ─────────────────────────────────────
  extension (self: Long)
    def nanoseconds:  kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.NANOSECONDS).asInstanceOf[kotlin.time.Duration]
    def microseconds: kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.MICROSECONDS).asInstanceOf[kotlin.time.Duration]
    def milliseconds: kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.MILLISECONDS).asInstanceOf[kotlin.time.Duration]
    def seconds:      kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.SECONDS).asInstanceOf[kotlin.time.Duration]
    def minutes:      kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.MINUTES).asInstanceOf[kotlin.time.Duration]
    def hours:        kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.HOURS).asInstanceOf[kotlin.time.Duration]
    def days:         kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.DAYS).asInstanceOf[kotlin.time.Duration]

  // ── Int receiver (DUR-02) ──────────────────────────────────────
  extension (self: Int)
    def nanoseconds:  kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.NANOSECONDS).asInstanceOf[kotlin.time.Duration]
    def microseconds: kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.MICROSECONDS).asInstanceOf[kotlin.time.Duration]
    def milliseconds: kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.MILLISECONDS).asInstanceOf[kotlin.time.Duration]
    def seconds:      kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.SECONDS).asInstanceOf[kotlin.time.Duration]
    def minutes:      kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.MINUTES).asInstanceOf[kotlin.time.Duration]
    def hours:        kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.HOURS).asInstanceOf[kotlin.time.Duration]
    def days:         kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.DAYS).asInstanceOf[kotlin.time.Duration]

  // ── Double receiver (DUR-03) ───────────────────────────────────
  extension (self: Double)
    def nanoseconds:  kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.NANOSECONDS).asInstanceOf[kotlin.time.Duration]
    def microseconds: kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.MICROSECONDS).asInstanceOf[kotlin.time.Duration]
    def milliseconds: kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.MILLISECONDS).asInstanceOf[kotlin.time.Duration]
    def seconds:      kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.SECONDS).asInstanceOf[kotlin.time.Duration]
    def minutes:      kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.MINUTES).asInstanceOf[kotlin.time.Duration]
    def hours:        kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.HOURS).asInstanceOf[kotlin.time.Duration]
    def days:         kotlin.time.Duration = DurationKt.toDuration(self, DurationUnit.DAYS).asInstanceOf[kotlin.time.Duration]
