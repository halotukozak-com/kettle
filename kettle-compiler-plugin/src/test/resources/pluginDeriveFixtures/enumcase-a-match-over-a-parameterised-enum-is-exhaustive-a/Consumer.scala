package kettle.consumer
object C {
  def describe(p: kettle.sample.Planet): Double = p match {
    case kettle.sample.Planet.EARTH => p.mass
    case kettle.sample.Planet.MARS => p.mass
  }
}
