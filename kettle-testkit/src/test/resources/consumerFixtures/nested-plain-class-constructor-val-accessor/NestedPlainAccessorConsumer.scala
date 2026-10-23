package kettle.consumer.nestedaccessor
import kettle.nested.{Node, Tree, Wrapper}

object NestedPlainAccessorConsumer {
  def run(): String = {
    val leaf = new Tree.Leaf(7)
    val impl = new Node.Impl(5)
    val branch = new Tree.Branch(leaf, new Tree.Leaf(1))
    val l = branch.left match {
      case x: Tree.Leaf => x.value
      case _: Tree.Branch => -1
    }
    s"${leaf.value},${impl.value},${l},${new Wrapper(9).value}"
  }
}
