package kettle.consumer.curriedinline

import kettle.sample.{Body, Tags, body, two}

object Consumer {
  def run: String = List(
    body("c") { b => b.text("x"); b.text("y") },
    two("p", 2) { b => b.text("z") },
    Tags.tag("div") { b => b.text("w") },
    body("flat", b => b.text("f"))
  ).mkString("|")
}
