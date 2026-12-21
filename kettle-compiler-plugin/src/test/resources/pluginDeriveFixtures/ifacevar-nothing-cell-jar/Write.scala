package kettle.consumer.ifacevarnothing

import kettle.sample.NullCell

object Write {
  def run: String = {
    val c = new NullCell()
    c.value = null
    if (c.value == null) "null" else "set"
  }
}
