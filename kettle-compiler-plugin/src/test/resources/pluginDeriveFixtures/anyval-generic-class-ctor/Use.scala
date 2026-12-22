package kettle.consumer.anyvalgenctor

import kettle.anyvalgenctor.*

object Use:
  def run: String =
    val t = Tagged[String]("a", Id(1))
    t.value + "|" + t.id.raw
