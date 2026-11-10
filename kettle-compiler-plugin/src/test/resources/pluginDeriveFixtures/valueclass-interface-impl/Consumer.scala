package kettle.consumer.vc17ordinal
import kettle.sample.bumpOrdinal

object Consumer:
  def run: Int = bumpOrdinal(5)
