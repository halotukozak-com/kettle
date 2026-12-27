package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = {
    val r: Widget.Row = Widget.make(3)
    val r2 = new Widget.Row(5)
    val viaHandle: Widget.Companion.Row = r
    val kind: Widget.Companion.Kind = Widget.Kind.Large
    val leaf: Outer.Inner.Companion.Leaf = Outer.Inner.leaf("l")
    val t: Mode.Tag = Mode.tag("x")
    val t2 = new Mode.Tag("y")
    s"${r.twice()}|${r2.n}|${t.label}|${t2.label}|$kind|${leaf.s}"
  }
}
