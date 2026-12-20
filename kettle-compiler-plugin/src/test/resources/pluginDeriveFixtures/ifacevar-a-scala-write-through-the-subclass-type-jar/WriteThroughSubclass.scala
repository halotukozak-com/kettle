package kettle.consumer.ifacevar

import kettle.sample.StringCell

object WriteThroughSubclass {
  def run: String = {
    val s = new StringCell()
    s.value = "b"
    s.value
  }
}
