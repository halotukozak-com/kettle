package kettle.consumer.opext

import kettle.sample.{Builder, Snippet}

object Consumer:
  def run: String =
    val builder = new Builder
    import builder.*
    val a = new Snippet("a")
    val b = new Snippet("b")
    List((a + b).text, (b + a).text, a.plus(b).text).mkString("|")
