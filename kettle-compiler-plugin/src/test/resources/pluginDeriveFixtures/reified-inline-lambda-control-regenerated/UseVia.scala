package kettle.consumer

import kettle.sample.viaPlain

object UseVia {
  def run: String = viaPlain[String]("a").toString
}
