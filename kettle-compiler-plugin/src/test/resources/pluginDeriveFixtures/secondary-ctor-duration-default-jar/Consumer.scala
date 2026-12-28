package kettle.consumer.pacer

import kettle.sample.*

object Consumer {
  // kotlin.time.Duration is passed as its raw encoded Long: 10 seconds is 10_000_000_000 ns shifted left once
  private val tenSeconds = 20_000_000_000L

  def run: String =
    List(
      new Pacer("a").show(),
      new Pacer("b", true).show(),
      new Pacer("c", true, tenSeconds).show(),
      new Pacer("d", true, tenSeconds, sharedClock).show(),
    ).mkString("|")
}
