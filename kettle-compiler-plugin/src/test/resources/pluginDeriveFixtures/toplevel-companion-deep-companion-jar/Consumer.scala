package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = s"${Host.Deep.mk()}|${Host.Reg.x}"
}
