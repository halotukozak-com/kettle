package kettle.consumer2

object C2 {
  def describe(r: kettle.sample.Result): Int = r match {
    case l: kettle.sample.Loaded => 1
  }
}
