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
 * Note: `kotlin.time.Duration` is a Kotlin `@JvmInline value class`. At JVM
 * call sites the type erases to `long`. `DurationKt.toDuration` returns `Long`
 * from Scala's perspective. We use `Duration.box-impl(rawLong)` via reflection
 * to produce a properly-typed `Duration` instance — the same pattern used by
 * the generated relay code in the `example` module.
 */
object DurationSyntax:

  // box-impl is a static method on kotlin.time.Duration that wraps a raw long
  // into a Duration instance. Scala 3's classfile reader does not expose it as
  // an accessible companion member, so we invoke it via reflection once.
  private val _durationClass: java.lang.Class[?] =
    java.lang.Class.forName("kotlin.time.Duration")
  private val _boxImpl: java.lang.reflect.Method =
    _durationClass.getDeclaredMethods.find(m => m.getName == "box-impl" && m.getParameterCount == 1).get

  private def boxDuration(rawLong: Long): kotlin.time.Duration =
    _boxImpl.invoke(null, rawLong.asInstanceOf[AnyRef]).asInstanceOf[kotlin.time.Duration]

  // ── Long receiver (DUR-01) ─────────────────────────────────────
  extension (self: Long)
    def nanoseconds:  kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.NANOSECONDS))
    def microseconds: kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.MICROSECONDS))
    def milliseconds: kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.MILLISECONDS))
    def seconds:      kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.SECONDS))
    def minutes:      kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.MINUTES))
    def hours:        kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.HOURS))
    def days:         kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.DAYS))

  // ── Int receiver (DUR-02) ──────────────────────────────────────
  extension (self: Int)
    def nanoseconds:  kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.NANOSECONDS))
    def microseconds: kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.MICROSECONDS))
    def milliseconds: kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.MILLISECONDS))
    def seconds:      kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.SECONDS))
    def minutes:      kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.MINUTES))
    def hours:        kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.HOURS))
    def days:         kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.DAYS))

  // ── Double receiver (DUR-03) ───────────────────────────────────
  extension (self: Double)
    def nanoseconds:  kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.NANOSECONDS))
    def microseconds: kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.MICROSECONDS))
    def milliseconds: kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.MILLISECONDS))
    def seconds:      kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.SECONDS))
    def minutes:      kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.MINUTES))
    def hours:        kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.HOURS))
    def days:         kotlin.time.Duration = boxDuration(DurationKt.toDuration(self, DurationUnit.DAYS))
