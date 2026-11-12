package kettle.consumer.vcdefault

import kettle.sample.Scaler
import kettle.sample.fromDefault
import kettle.sample.mix
import kettle.sample.scaled

object DefaultConsumer {
  def run: String = {
    val s = new Scaler(2.0)
    List(
      scaled(3.0),
      scaled(3.0, 4.0),
      mix(2.0),
      mix(5, 2.0),
      mix(2.0, 7),
      mix(9, 2.0, 8),
      fromDefault(4),
      fromDefault(2.0, 4),
      s.scale(3.0),
      s.scale(3.0, 5.0)
    ).mkString("|")
  }
}
