package kettle.consumer3

object C3 {
  def describe(n: kettle.sample.Nested): Int = n match {
    case a: kettle.sample.LeafA => 0
    case o: kettle.sample.OtherChild => 2
  }
}
