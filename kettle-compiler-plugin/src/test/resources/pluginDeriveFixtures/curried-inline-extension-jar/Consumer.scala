package kettle.consumer.curriedextension

import kettle.sample.{Html, body, section}

object Consumer {
  def run: String = {
    val h = new Html
    List(
      h.body("c") { b => b.text("x"); b.text("y") },
      h.section("a") { b => b.text("y") },
      h.section(7) { b => b.text("z") },
      h.section("b", 2) { b => b.text("w") },
      h.section { b => b.text("v") },
      h.body("flat", b => b.text("f"))
    ).mkString("|")
  }
}
