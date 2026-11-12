package kettle.consumer

import kettle.sample.Outer

object UseLevel {
  def label(l: Outer.Level): String = l match {
    case Outer.Level.LOW => "low"
    case Outer.Level.HIGH => "high"
  }

  def run: String = Outer.Level.values.map(label).mkString(",") + "|" + Outer.Level.HIGH.ordinal.toString
}
