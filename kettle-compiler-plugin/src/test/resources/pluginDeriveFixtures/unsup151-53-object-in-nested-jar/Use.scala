package kettle.consumer

import kettle.sample.Outer

object Use {
  def run: String = Outer.Mid.Deep.tag() + "|" + Outer.Mid.Deep.n.toString
}
