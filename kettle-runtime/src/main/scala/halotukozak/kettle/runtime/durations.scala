package halotukozak.kettle.runtime

import kotlin.time.{toDuration, DurationUnit}

import scala.concurrent.duration.FiniteDuration

// Against the plain `kotlin-stdlib`, Scala reads `kotlin.time.Duration` from its class file, which has no way to build
// one: the factories have mangled names and `toDuration` returns the raw `long`.
extension (duration: FiniteDuration)
  def toKotlinDuration: kotlin.time.Duration = duration.toNanos.toDuration(DurationUnit.NANOSECONDS)
