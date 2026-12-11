package kettle.consumer.gvcoverrideprop

import kettle.sample.{Base, Leaf, Middle, read}

object Consumer {
  def run: String = {
    val all: List[Base] = List(new Base(), new Middle(), new Leaf())
    all.map(_.b.v).mkString("|") + "/" + all.map(read).mkString("|")
  }
}
