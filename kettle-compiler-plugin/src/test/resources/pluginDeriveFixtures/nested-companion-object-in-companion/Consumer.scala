package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = s"${Outer.In.Reg.x}|${Outer.In.Reg.twice()}"
}
