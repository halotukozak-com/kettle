package kettle.consumer.vcvar

import kettle.sample.*

object Consumer:
  def run: String =
    val c = new IdCell()
    val first = c.value.raw
    c.value = Id(2)
    val second = readCell(c)
    writeCell(c, 3)
    List(first, second, c.value.raw).map(_.toString).mkString("|")
