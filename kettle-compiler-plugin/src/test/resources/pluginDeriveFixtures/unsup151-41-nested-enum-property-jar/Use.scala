package kettle.consumer

import kettle.sample.Outer

object Use {
  def run: String =
    Outer.Level.HIGH.weight.toString + Outer.Level.LOW.label + "|" +
      Outer.Level.values.map(l => l.weight.toString + l.label).mkString(",")
}
