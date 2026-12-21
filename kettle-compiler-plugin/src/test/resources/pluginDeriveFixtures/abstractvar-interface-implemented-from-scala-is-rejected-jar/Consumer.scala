package kettle.consumer.absvarrej

import kettle.sample.*

final class ScalaCounter extends Counter:
  var n: Int = 1

object Consumer:
  def run: String = new ScalaCounter().n.toString
