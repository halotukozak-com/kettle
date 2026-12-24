package kettle.consumer.nestedself

import kettle.nestedself.*

object Consumer {
  def run: String = Outer.In.Deep.mk().d.toString
}
