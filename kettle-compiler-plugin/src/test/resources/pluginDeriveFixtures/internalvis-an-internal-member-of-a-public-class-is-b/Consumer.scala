package kettle.consumer.internalvis

import kettle.sample.Widget

object WidgetInternalTouch {
  def run: String = new Widget("lbl").internalMethod()
}
