package kettle.consumer4

object C4 {
  def describe(c: kettle.sample.NestedChild): Int = c match {
    case a: kettle.sample.LeafA => 0
    case b: kettle.sample.LeafB => 1
  }
}
