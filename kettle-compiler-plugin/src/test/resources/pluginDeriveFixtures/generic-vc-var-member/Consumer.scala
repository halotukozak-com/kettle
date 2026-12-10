package kettle.consumer.gvcvarmember

import kettle.sample.{Holder, box}

object Consumer {
  def run: String = {
    val h = new Holder()
    val before = h.b.v
    h.b = box("z")
    s"$before|${h.b.v}"
  }
}
