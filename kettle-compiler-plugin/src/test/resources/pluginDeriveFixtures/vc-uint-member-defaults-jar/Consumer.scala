package kettle.consumer.vcuintdefaults

import kettle.sample.*

object Consumer:
  def run: String =
    val c = Rgb(255)
    List(c.toHex(), c.toHex(false), c.toHex(true, Render.NEVER)).mkString("|")
