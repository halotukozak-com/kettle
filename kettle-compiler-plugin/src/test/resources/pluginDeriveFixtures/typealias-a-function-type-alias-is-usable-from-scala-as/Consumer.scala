package kettle.consumer.aliases

import kettle.sample.apply as applyHandler

object AliasFunction {
  def run: String = applyHandler((n: Int) => "n=" + n.toString, 3)
}
