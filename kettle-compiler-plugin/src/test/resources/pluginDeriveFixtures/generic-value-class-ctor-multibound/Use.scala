package kettle.consumer.taggedctor

import kettle.sample.{Id, Tagged}

object Use:
  def run: String =
    val t = Tagged[String]("a", Id(1))
    t.value + "|" + t.id.raw
