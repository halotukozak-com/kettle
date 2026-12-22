package kettle.consumer.updateset

import kettle.sample.*

object Consumer:
  def run: String =
    val builder = new Builder
    builder(new Column[String]("a")) = "x"
    builder(new Column[String]("b")) = new Literal[String]("sql")
    builder.updates.toArray.mkString("|")
