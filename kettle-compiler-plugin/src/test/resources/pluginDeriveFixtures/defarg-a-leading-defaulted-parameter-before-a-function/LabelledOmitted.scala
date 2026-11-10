package kettle.consumer.defaults

object LabelledOmitted {
  def run: String = kettle.sample.labelled((x: Int) => x + 1)
}
