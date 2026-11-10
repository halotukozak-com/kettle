package kettle.consumer.internalvis

import kettle.sample.Widget

object WidgetCaller {
  def run: String = {
    val w = new Widget("lbl")
    w.publicMethod()
  }
}
