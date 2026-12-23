package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = {
    s"${Outer.In.make(4).n}|${Outer.In.C}"
  }
}
