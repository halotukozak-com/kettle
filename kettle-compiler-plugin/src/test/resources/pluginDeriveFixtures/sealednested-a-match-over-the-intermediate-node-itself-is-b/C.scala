package kettle.consumer5

object C5 {
  def describe(c: kettle.sample.NestedChild): Int = c match {
    case a: kettle.sample.LeafA => 0
  }
}
