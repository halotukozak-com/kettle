package kettle.consumer.n51vararg

import kettle.sample.{`join all`, `sum all`, Joiner}

object Consumer {
  def run: String =
    List(
      `join all`("a", "b", "c"),
      `sum all`(1, 2, 3).toString,
      new Joiner("t").`tag all`(Array("x", "y"))
    ).mkString("|")
}
