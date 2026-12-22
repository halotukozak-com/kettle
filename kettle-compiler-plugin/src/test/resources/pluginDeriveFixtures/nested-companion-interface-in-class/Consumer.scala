package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = {
    s"${Outer.In.make().id()}|${Outer.In.Companion.make().id()}"
  }
}
