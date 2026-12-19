package kettle.consumer.ifacevar

import kettle.sample.{Backing, Cell, Repo, StringCell}

object WriteThroughInterface {
  def run: String = {
    val r: Repo = new Backing()
    r.cursor = 5
    val c: Cell[String] = new StringCell()
    c.value = "x"
    r.cursor.toString + c.value
  }
}
