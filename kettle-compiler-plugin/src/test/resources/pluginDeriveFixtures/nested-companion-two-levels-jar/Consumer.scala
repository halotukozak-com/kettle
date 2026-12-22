package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = {
    s"${Outer.Mid.In.make().n}|${Outer.Mid.In.Companion.make().n}"
  }
}
