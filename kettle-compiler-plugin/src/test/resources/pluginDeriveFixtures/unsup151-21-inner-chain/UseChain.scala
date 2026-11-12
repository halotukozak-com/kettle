package kettle.consumer

import kettle.sample.Host

object UseChain {
  def run: String = {
    val host = new Host("H")
    val mid = new Host.Mid(host, 2)
    val leaf = new Host.Mid.Leaf(mid, 3)
    leaf.describe()
  }
}
