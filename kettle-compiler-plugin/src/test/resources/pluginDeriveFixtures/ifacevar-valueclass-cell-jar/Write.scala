package kettle.consumer.ifacevarvc

import kettle.sample.{Id, IdCell, readCell, writeCell}

object Write {
  def run: String = {
    val c = new IdCell()
    val first = c.value.raw
    c.value = Id("b")
    val second = readCell(c)
    writeCell(c, "c")
    List(first, second, c.value.raw).mkString("|")
  }
}
