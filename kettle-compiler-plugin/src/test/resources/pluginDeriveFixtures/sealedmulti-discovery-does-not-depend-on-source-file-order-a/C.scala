package kettle.consumer

object C {
  def describe(s: kettle.sample.Shape): Int = s match {
    case c: kettle.sample.Circle => 0
    case sq: kettle.sample.Square => 1
  }
}
