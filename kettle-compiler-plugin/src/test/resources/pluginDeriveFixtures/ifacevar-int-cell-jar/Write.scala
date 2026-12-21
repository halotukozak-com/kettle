package kettle.consumer.ifacevarint

import kettle.sample.IntCell

object Write {
  def run: String = {
    val c = new IntCell()
    c.value = 2
    c.value.toString
  }
}
