package kettle.consumer

object C {
  def describe(n: kettle.sample.Nested): Int = n match {
    case c: kettle.sample.NestedChild => 0
    case o: kettle.sample.OtherChild => 1
  }
}
