package kettle.consumer

object ReversedRun {
  def run: String = kettle.sample.DescribeReversed.describe[kettle.sample.Person](new kettle.sample.Person("ann", 3))
}
