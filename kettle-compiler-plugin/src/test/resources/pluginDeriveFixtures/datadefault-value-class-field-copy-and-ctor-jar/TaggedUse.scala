package kettle.consumer.datadefault

object TaggedUse {
  def a = new kettle.sample.Tagged(3)
  def b = kettle.sample.Tagged(3)
  def c = kettle.sample.Tagged(3, "x")
  def d = kettle.sample.Tagged(3, "x").copy(id = 4)
  def e = kettle.sample.Tagged(3, "x").copy(label = "y")
  def f = kettle.sample.Tagged(3, "x").copy(4, "z")
  def run: Int = {
    val t = new kettle.sample.Tagged(3).copy(id = 4)
    t.id + t.label.length
  }
}
