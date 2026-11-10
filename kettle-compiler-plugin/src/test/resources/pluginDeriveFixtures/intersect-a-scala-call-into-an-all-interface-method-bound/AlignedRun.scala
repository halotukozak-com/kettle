package kettle.consumer

object AlignedRun {
  def run: String = kettle.sample.Describe.describe[kettle.sample.Person](new kettle.sample.Person("ann", 3))
}
