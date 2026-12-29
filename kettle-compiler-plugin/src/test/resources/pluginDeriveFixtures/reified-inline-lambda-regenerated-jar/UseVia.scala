package kettle.consumer

import kettle.sample.viaCrossinline

object UseVia {
  def run: String = viaCrossinline[String]("a").toString
}
