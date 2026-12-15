package kettle.consumer.suspendlambdaoff

import kettle.sample.{applyTwice, mapWith, plusOne}

object Consumer {
  def run: String =
    List(
      applyTwice(3, _ * 2),
      5.mapWith(x => x + 1),
      applyTwice(1, x => plusOne(x))
    ).mkString("|")
}
