package kettle.consumer.anyvaldata

import kettle.anyvaldata.*

object TaggedUse:
  def run: String =
    val a = Tagged(Id(3))
    val b = Tagged(Id(3), "x")
    val c = b.copy(id = Id(4))
    val d = b.copy(label = "y")
    List(a.id.raw, a.label, b.label, c.id.raw, d.label, new Tagged(Id(7)).id.raw).mkString("|")
