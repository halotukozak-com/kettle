package kettle.consumer.inner.bad

object MissingOuter {
  def run: Int = new kettle.sample.Outer.Inner(5).n
}
