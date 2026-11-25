package kettle.consumer.vc17ordinal
import kettle.sample.{Ordinal, bumpOrdinal}

object Consumer:
  def run: Int = bumpOrdinal(Ordinal(5)).v
