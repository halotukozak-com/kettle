package kettle.consumer.vc62ordinaldispatch
import kettle.sample.ordinalOrNull

object Consumer:
  def run: Int = ordinalOrNull(9).compareTo(ordinalOrNull(4))
