package kettle.consumer.table

import kettle.sample.Table

object TableUse:
  def run: String =
    val t = new Table()
    List(t.get(1), t.invoke(2)).mkString("|")
