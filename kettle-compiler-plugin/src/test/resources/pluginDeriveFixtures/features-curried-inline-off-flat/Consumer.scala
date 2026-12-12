package kettle.consumer.featurescurriedoff

import kettle.sample.{Html, body}

object Consumer {
  def run: String = {
    val h = new Html
    h.body("flat", b => b.text("f"))
  }
}
