package kettle.consumer.nullablereturnbad

import kettle.sample.*

object Consumer:
  def run(words: java.util.List[String]): String =
    val x: String = firstOrNull(words)
    x
