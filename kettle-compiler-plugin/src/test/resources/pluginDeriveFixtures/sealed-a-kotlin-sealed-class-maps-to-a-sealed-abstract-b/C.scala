package kettle.consumer2

object C2 {
  def describe(e: kettle.sample.Expr): Int = e match {
    case n: kettle.sample.Num => 0
  }
}
