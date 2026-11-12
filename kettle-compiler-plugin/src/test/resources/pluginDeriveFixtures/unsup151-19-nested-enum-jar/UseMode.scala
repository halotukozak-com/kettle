package kettle.consumer

import kettle.sample.Outer

object UseMode {
  def label(m: Outer.Mode): String = m match {
    case Outer.Mode.A => "a"
    case Outer.Mode.B => "b"
  }

  def run: String =
    Outer.Mode.values.map(label).mkString(",") + "|" + Outer.Mode.A.ordinal.toString + "|" + Outer.Mode.valueOf("B").toString
}
