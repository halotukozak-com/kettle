package kettle.consumer

object C {
  def describe(e: kettle.sample.Expr): Int = e match {
    case n: kettle.sample.Num => 0
    case g: kettle.sample.Neg => 1
  }
}
