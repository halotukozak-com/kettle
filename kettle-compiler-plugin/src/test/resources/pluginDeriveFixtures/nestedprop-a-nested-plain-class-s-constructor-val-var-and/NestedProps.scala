package kettle.consumer.nestedprops

import kettle.sample.Outer

object NestedProps {
  def run: String = {
    val i = new Outer.Inner(3, "a")
    i.label = "b"
    s"${i.count},${i.doubled},${i.label}"
  }
}
