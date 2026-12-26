package kettle.consumer.offsetfactory

import kettle.sample.Offset

object Consumer {
  def run: String = List(Offset().seconds, Offset(2).seconds, Offset(1, 30).seconds).mkString("|")
}
