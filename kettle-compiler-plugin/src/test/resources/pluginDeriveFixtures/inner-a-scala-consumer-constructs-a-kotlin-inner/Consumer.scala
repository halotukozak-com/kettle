package kettle.consumer.inner

object InnerProbe {
  def run: String = {
    val o = new kettle.sample.Outer("L")
    val i = new kettle.sample.Outer.Inner(o, 5)
    i.describe()
  }
}
