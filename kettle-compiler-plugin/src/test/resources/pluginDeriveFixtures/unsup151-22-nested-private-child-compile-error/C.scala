package kettle.consumer

object C {
  def describe(t: kettle.sample.Tree): Int = t match {
    case l: kettle.sample.Tree.Leaf => 0
  }
}
