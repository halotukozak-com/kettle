package kettle.consumer.featureslibraryonglobaloff

import kettle.sample.{Html, body}

object Consumer {
  def run: String = {
    val h = new Html
    List(
      h.body("c") { b => b.text("x"); b.text("y") },
      h.body("flat", b => b.text("f"))
    ).mkString("|")
  }
}
