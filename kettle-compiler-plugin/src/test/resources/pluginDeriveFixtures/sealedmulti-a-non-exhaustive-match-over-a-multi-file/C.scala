package kettle.consumer2

object C2 {
  def describe(s: kettle.sample.Shape): Int = s match {
    case c: kettle.sample.Circle => 0
  }
}
