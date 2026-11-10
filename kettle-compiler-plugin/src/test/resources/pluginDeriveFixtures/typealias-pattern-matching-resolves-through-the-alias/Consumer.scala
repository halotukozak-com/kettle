package kettle.consumer.aliases

import kettle.sample.{Alias, Box}

object AliasMatch {
  def run: Int = {
    val a: Alias = Box(8)
    a match { case Box(v) => v }
  }
}
