package kettle.consumer.featuresgenericoff

import kettle.sample.{Div, echo, wrap}

object Consumer {
  def run: String = {
    val d = new Div
    List(d.wrap("flat", t => ()), "q".echo("p", v => ())).mkString("|")
  }
}
