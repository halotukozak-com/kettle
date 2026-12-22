package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = {
    s"${Outer.In.make().n}|${Outer.In.Companion.make().n}"
  }
}
