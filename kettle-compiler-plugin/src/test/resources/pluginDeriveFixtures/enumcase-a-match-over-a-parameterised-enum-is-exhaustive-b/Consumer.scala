package kettle.consumer.bad
object D {
  def describe(p: kettle.sample.Planet): Double = p match {
    case kettle.sample.Planet.EARTH => p.mass
  }
}
