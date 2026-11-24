package kettle.consumer.lateinit1

import kettle.lateinit1.*

object Consumer {
  def run: String = {
    val h = Holder()
    val before = h.isNameSet()
    h.name = "kettle"
    s"$before|${h.isNameSet()}|${h.name}"
  }
}
