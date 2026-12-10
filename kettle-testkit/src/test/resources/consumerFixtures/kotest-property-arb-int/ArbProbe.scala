package kettle.consumer.kotestproperty

import io.kotest.property.Arb
import io.kotest.property.RandomSource
import io.kotest.property.arbitrary.int
import kotlin.ranges.IntRange

object ArbProbe:
  def run: String =
    val arb = Arb.int(new IntRange(1, 5))
    val value: Int = arb.sample(RandomSource.seeded(42L)).value
    (value >= 1 && value <= 5).toString
