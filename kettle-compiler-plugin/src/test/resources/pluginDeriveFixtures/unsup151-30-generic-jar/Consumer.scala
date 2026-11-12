package kettle.consumer.vcgeneric

import kettle.sample.{Box, Holder}

object Consumer {
  def run: String = {
    val s = Box("a")
    val i = Box(5)
    val deep = Box(Box(1))
    val holder = new Holder()
    List(
      s.v,
      i.v + 1,
      deep.v.v + 1,
      holder.boxes().get(0).v + holder.boxes().get(1).v,
      holder.nested().get(0).v.v
    ).mkString("|")
  }
}
