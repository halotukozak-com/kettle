package kettle.consumer
object C {
  def describe(c: kettle.sample.Color): Int = c match {
    case kettle.sample.Color.RED => 0
    case kettle.sample.Color.GREEN => 1
    case kettle.sample.Color.BLUE => 2
  }
}
