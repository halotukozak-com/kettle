package kettle.consumer

object C {
  def describe(r: kettle.sample.Result): Int = r match {
    case kettle.sample.Loading => 0
    case l: kettle.sample.Loaded => 1
  }
}
