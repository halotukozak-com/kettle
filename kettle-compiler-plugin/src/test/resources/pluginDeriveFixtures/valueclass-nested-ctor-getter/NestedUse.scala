package kettle.consumer

import kettle.sample.*

object NestedUse:
  def run: String =
    val outer = Outer(5)
    outer.i.v.toString + "|" + unwrap(outer).toString
