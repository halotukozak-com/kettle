package kettle.consumer6

object C6 {
  def describe(c: kettle.sample.NestedChild): Int = c match {
    case a: kettle.sample.LeafA => 0
    case b: kettle.sample.LeafB => 1
    case o: kettle.sample.OtherChild => 2
  }
}
