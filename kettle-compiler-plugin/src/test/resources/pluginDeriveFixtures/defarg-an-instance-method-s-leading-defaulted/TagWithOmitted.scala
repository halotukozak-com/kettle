package kettle.consumer.defaults

object TagWithOmitted {
  def run: String = new kettle.sample.Tagger("b").tagWith(7)
}
