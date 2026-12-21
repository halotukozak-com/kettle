package kettle.consumer.durationconstruction

import kettle.sample.{describe, millis}
import kotlin.time.{Duration, DurationUnit, toDuration}

object Consumer {
  def run: String =
    val parsed = Duration.parse("1m 30s")
    val iso = Duration.parseIsoString("PT2M")
    val seconds = Duration.seconds(5)
    val converted = 5.toDuration(DurationUnit.SECONDS)
    val zero = Duration.ZERO
    List(
      millis(parsed),
      millis(iso),
      describe("seconds", seconds),
      describe("converted", converted),
      millis(seconds) == millis(converted),
      describe("zero", zero)
    ).mkString("|")
}
