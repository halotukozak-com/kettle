package kettle.consumer.taggedctor

import kettle.sample.Tagged

object Use:
  def run: String =
    val t = Tagged[String]("a", 1)
    t.value + "|" + t.id
