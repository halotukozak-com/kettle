package kettle.consumer.defaults

object DescribeOmitted {
  def run: String = kettle.sample.describe(5, (n: Int) => "n" + n)
}
