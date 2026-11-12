package kettle.consumer

import kettle.sample.Tree

object Use {
  def label(t: Tree): String = t match {
    case _: Tree.Leaf => "leaf"
    case _ => "other"
  }

  def run: String = label(Tree.leaf()) + "," + label(Tree.hidden())
}
