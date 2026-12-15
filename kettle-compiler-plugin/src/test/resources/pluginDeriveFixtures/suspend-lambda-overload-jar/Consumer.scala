package kettle.consumer.suspendlambdajar

import kettle.sample.{Runner, Tools, applyTwice, mapWith, plusOne}

object Consumer {
  def run: String =
    List(
      applyTwice(3, _ * 2),
      5.mapWith(x => x + 1),
      applyTwice(1, x => plusOne(x)),
      Tools.triple(2, _ + 1),
      new Runner(4).run(x => plusOne(x))
    ).mkString("|")
}
