package kettle.consumer2

object C2 {
  def describe(n: kettle.sample.Nested): Int = n match {
    case a: kettle.sample.LeafA => 0
    case b: kettle.sample.LeafB => 1
    case o: kettle.sample.OtherChild => 2
  }
}
