package kettle.consumer.edgevc

import kettle.sample.*

object Consumer {
  def run: String = List(show(Box("a")), show(null)).mkString("|")
}
