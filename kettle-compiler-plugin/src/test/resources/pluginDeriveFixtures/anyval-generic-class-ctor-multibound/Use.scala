package kettle.consumer.anyvalgenmulti

import kettle.anyvalgenmulti.*

object Use:
  def run: String =
    val t = Tagged[String]("a", Id(1))
    t.value + "|" + t.id.raw
