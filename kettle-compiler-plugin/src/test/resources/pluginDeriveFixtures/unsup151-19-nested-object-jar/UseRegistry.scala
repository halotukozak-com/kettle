package kettle.consumer

import kettle.sample.Outer

object UseRegistry {
  def run: String = Outer.Registry.tag() + "|" + Outer.Registry.n.toString
}
