package kettle.consumer.inner

object TwoOuters {
  def run: String = {
    val a = new kettle.sample.Outer("A")
    val b = new kettle.sample.Outer("B")
    val i1 = new kettle.sample.Outer.Inner(a, 1)
    val i2 = new kettle.sample.Outer.Inner(b, 2)
    i1.describe() + "|" + i2.describe()
  }
}
