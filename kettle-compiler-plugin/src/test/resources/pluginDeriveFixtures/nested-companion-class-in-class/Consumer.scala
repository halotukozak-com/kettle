package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = {
    val a = Outer.In.make(4)
    s"${a.n}|${Outer.In.fixed()}|${Outer.In.C}|${Outer.In.F}|${Outer.In.Companion.make(5).n}"
  }
}
