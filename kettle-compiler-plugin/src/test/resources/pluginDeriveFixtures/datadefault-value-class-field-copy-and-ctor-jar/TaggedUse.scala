package kettle.consumer.datadefault

import kettle.sample.{Id, Tagged}

object TaggedUse {
  def a = new Tagged(Id(3))
  def b = Tagged(Id(3))
  def c = Tagged(Id(3), "x")
  def d = Tagged(Id(3), "x").copy(id = Id(4))
  def e = Tagged(Id(3), "x").copy(label = "y")
  def f = Tagged(Id(3), "x").copy(Id(4), "z")
  def run: Int = {
    val t = new Tagged(Id(3)).copy(id = Id(4))
    t.id.raw + t.label.length
  }
}
