package kettle.consumer.vcbare

import kettle.sample.asT

object AsT {
  def run: String = List(asT[Double](3.0), asT[Double](3.0, 2)).mkString("|")
}
