package kettle.consumer.finiteduration

import halotukozak.kettle.runtime.toKotlinDuration
import kettle.sample.{describe, millis}
import scala.concurrent.duration.*

object Consumer {
  def run: String =
    List(
      millis(1500.millis.toKotlinDuration),
      millis(2.seconds.toKotlinDuration),
      millis((-3).seconds.toKotlinDuration),
      describe("wait", 90.seconds.toKotlinDuration)
    ).mkString("|")
}
