package kettle.consumer.aliases

import kettle.sample.{Table, firstOf}

object GenericTable {
  def run: String = {
    val table: Table[String, Int] = java.util.Map.of("a", java.util.List.of[Int](7, 8))
    firstOf(table, "a").toString
  }
}
