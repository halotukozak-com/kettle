package kettle.consumer

import kettle.sample.pairUp

object UsePair {
  def run: String = pairUp[String, Int]("x", 3)
}
