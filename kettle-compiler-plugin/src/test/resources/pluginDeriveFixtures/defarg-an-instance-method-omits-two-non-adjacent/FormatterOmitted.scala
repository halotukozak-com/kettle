package kettle.consumer.defaults

object FormatterOmitted {
  def run: String = new kettle.sample.Formatter("B").fmt(x = 1, y = "y", z = 0.5)
}
