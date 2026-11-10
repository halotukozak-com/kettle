package kettle.consumer.aliases

import kettle.sample.{Alias, Box, unbox}

object AliasSignature {
  def take(a: Alias): Int = unbox(a)
  def run: Int = take(Box(11))
}
