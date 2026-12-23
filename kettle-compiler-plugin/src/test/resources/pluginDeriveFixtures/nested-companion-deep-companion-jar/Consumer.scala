package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = s"${Outer.In.Deep.mk()}|${Outer.In.Deep.K}"
}
