package kettle.consumer.defaults

object LabelledFullArity {
  def run: String = kettle.sample.labelled("X", (x: Int) => x * 3)
}
