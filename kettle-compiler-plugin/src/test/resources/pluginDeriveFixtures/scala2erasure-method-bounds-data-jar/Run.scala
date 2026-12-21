package kettle.consumer

import kettle.sample.*

object Run {
  private def size(n: Node): Int = n match
    case Node.Leaf(_) => 1
    case Node.Branch(l, r) => size(l) + size(r)

  def run: String =
    val Box(v) = Box("boxed")
    val color = Color.GREEN match
      case Color.RED => "red"
      case Color.GREEN => "green"
    List(describe(v), size(Node.Branch(Node.Leaf("a"), Node.Leaf("b"))), color, Color.values.length).mkString("|")
}
