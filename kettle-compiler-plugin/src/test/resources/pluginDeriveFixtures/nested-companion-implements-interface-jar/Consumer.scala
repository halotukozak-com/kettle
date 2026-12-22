package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = {
    val maker: Maker[Outer.In] = Outer.In.Companion
    s"${maker.make().n}|${Outer.In.make().n}"
  }
}
