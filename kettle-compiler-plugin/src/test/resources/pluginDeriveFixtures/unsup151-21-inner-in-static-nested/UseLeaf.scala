package kettle.consumer

import kettle.sample.Host

object UseLeaf {
  def run: String = {
    val mid = new Host.Mid(4)
    val leaf = new Host.Mid.Leaf(mid, 5)
    leaf.describe()
  }
}
