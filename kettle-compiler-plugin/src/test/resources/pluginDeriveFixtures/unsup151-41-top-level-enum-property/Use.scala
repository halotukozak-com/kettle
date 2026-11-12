package kettle.consumer

import kettle.sample.Level

object Use {
  def run: String =
    Level.values.map(l => l.label + l.weight.toString).mkString(",") + "|" + Level.HIGH.weight.toString + Level.LOW.label
}
