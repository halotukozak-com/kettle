package kettle.consumer.featurescurrieddefault

import kettle.sample.scaled

object Consumer {
  def run: String =
    List(
      scaled(7, block = (i: Int) => i),
      scaled(7, (i: Int) => i * 2),
      scaled(7, 5, i => i)
    ).mkString("|")
}
