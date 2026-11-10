package kettle.consumer3

object C3 {
  def describe(s: kettle.sample.Shape): Int = s match {
    case c: kettle.sample.Circle => 0
    case sq: kettle.sample.Square => 1
    case t: kettle.sample.Triangle => 2
  }
}
