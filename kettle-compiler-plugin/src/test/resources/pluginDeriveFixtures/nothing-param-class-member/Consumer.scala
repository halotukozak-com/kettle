package kettle.consumer.nothingparam

import kettle.sample.{Accumulator, Plain}

object Consumer:
  def run: String =
    val plain = new Plain("plain")
    val p = plain.getValue(null, null) + "|" + plain.pick("picked", null)
    val tracked = new Accumulator().track("inner")
    p + "|" + tracked.getValue(null, null)
