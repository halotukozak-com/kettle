package kettle.consumer

import kettle.sample.Outer

object Use {
  def label(k: Outer.Mid.Kind): String = k match {
    case Outer.Mid.Kind.X => "x"
    case Outer.Mid.Kind.Y => "y"
  }

  def run: String =
    Outer.Mid.Kind.values.map(label).mkString(",") + "|" + Outer.Mid.Kind.X.ordinal.toString + "|" + Outer.Mid.Kind.valueOf("Y").toString
}
