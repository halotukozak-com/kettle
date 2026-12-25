package kettle.consumer.defaultclashsibling

import kettle.sample.*

object Consumer {
  def run: String =
    val registry = new Registry()
    List(
      registry.basic("a", p => p.realm = "x"),
      registry.basic("a", "b", p => p.realm = "y"),
      registry.basic(p => p.realm = "z"),
    ).mkString("|")
}
