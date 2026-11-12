package kettle.consumer

import kettle.sample.Widget

object Use {
  def run: String = new Widget.Row(4).twice().toString
}
