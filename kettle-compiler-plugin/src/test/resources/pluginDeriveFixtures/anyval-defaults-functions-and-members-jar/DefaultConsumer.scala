package kettle.consumer.vcdefault

import kettle.sample.Meters
import kettle.sample.Scaler
import kettle.sample.fromDefault
import kettle.sample.mix
import kettle.sample.scaled

object DefaultConsumer {
  def run: String = {
    val s = new Scaler(2.0)
    List(
      scaled(Meters(3.0)).value,
      scaled(Meters(3.0), 4.0).value,
      mix(Meters(2.0)),
      mix(5, Meters(2.0)),
      mix(Meters(2.0), 7),
      mix(9, Meters(2.0), 8),
      fromDefault(4),
      fromDefault(Meters(2.0), 4),
      s.scale(Meters(3.0)).value,
      s.scale(Meters(3.0), 5.0).value
    ).mkString("|")
  }
}
