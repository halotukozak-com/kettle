package kettle.consumer

object MixedRun {
  def run: String = kettle.sample.MixedPick.pick[kettle.sample.Dog](new kettle.sample.Dog("rex", 5))
}
