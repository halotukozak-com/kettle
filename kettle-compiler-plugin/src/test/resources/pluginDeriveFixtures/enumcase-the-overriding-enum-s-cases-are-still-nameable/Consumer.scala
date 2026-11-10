package kettle.consumer
object C {
  val w: kettle.sample.State = kettle.sample.State.WAITING
  def describe(s: kettle.sample.State): Int = s match {
    case kettle.sample.State.WAITING => 0
    case kettle.sample.State.TALKING => 1
  }
}
