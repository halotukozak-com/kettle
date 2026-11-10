package kettle.consumer
object C {
  def describe(o: kettle.sample.Only): Int = o match {
    case kettle.sample.Only.SOLE => 0
  }
}
