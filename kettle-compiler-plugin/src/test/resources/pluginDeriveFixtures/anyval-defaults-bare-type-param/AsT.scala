package kettle.consumer.vcbare

import kettle.sample.Meters
import kettle.sample.asT

object AsT {
  def run: String = List(asT[Double](Meters(3.0)), asT[Double](Meters(3.0), 2)).mkString("|")
}
