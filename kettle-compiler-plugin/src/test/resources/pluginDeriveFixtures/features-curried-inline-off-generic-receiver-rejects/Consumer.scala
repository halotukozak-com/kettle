package kettle.consumer.featuresgenericoffreject

import kettle.sample.{Div, wrap}

object Consumer {
  def run: String = new Div().wrap("a") { t => () }
}
