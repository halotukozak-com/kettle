package kettle.consumer.vcgenunsigned

import kettle.sample.{asLong, big, bump, halved}
import kotlin.text.toUInt

object UnsignedUse:
  def run: String =
    List(
      asLong(bump(toUInt("5")())),
      bump(5),
      asLong(big()),
      asLong(halved(big())()),
    ).mkString("|")
