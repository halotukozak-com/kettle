package kettle.consumer.innersecondary

import kettle.sample.{Column, Table}

object Consumer {
  def run(): String = {
    val t = new Table("t")
    List(
      new Table.PrimaryKey(t, new Column("a"), Array(new Column("b")), "pk").render(),
      new Table.PrimaryKey(t, new Column("a"), Array(new Column("b"))).render(),
      new Table.PrimaryKey(t, "x", 3).render(),
      new Table.PrimaryKey(t, "x").render()
    ).mkString("|")
  }
}
