package kettle.consumer.vcsecondaryctors

import kettle.sample.*

object Consumer:
  def run: String =
    List(
      Rgb(1, 2, 3).hex(),
      Rgb(1, 2, 3, 4).hex(),
      Rgb(1f, 0f, 0f).hex(),
      Rgb(0f, 0f, 1f, 0f).hex()
    ).mkString("|")
