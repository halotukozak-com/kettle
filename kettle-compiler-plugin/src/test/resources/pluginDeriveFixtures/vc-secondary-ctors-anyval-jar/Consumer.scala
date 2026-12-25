package kettle.consumer.vcsecondaryanyval

import kettle.sample.*

object Consumer:
  def run: String =
    List(Pixel(5).value(), Pixel(1, 2).value(), Pixel(1, 2, 3).value(), Pixel(1, 2, 3, 4).value(), Pixel(1, 2, 3, 0).value()).mkString("|")
