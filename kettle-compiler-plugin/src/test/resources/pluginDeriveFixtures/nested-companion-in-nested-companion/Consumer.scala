package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = {
    val d = new Outer.In.Deep(7)
    s"${Outer.In.make(4).n}|${d.d}|${d.twice()}"
  }
}
