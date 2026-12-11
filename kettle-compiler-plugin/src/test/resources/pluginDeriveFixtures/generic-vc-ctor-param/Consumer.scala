package kettle.consumer.gvcctorparam

import kettle.sample.{Holder, box}

object Consumer {
  def run: String = {
    val h = new Holder(box("a"), 3)
    s"${h.describe()}|${h.b.v}|${h.n}"
  }
}
