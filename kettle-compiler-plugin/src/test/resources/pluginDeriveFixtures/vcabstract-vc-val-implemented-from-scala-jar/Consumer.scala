package kettle.consumer.vcval

import kettle.sample.*

final class ScalaTall extends Tall:
  val height: Meters = Meters(41)

final class ScalaBase extends TallBase:
  val reach: Meters = Meters(7)

object Consumer:
  def run: String = List(readHeight(new ScalaTall), new ScalaBase().describe()).mkString("|")
