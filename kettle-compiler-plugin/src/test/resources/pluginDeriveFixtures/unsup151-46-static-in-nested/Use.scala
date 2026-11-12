package kettle.consumer

import kettle.sample.Outer

object Use {
  def run: String = new Outer.Mid.Leaf(3).twice().toString
}
