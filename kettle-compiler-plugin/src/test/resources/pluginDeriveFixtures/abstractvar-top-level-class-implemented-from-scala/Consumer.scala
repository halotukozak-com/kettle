package kettle.consumer.absvar

import kettle.sample.*

final class ScalaBase extends CounterBase:
  var m: Int = 20

object Consumer:
  def run: String = new ScalaBase().bump().toString
