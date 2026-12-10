package kettle.consumer.defaultclashsametyped

import kettle.sample.layout

object Consumer {
  def run: String = layout(7, 8, 9, n => s"n$n")
}
