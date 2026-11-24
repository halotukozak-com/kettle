package kettle.consumer.vc17name

object Consumer:
  def run: String = kettle.sample.label(kettle.sample.greet(kettle.sample.Name("bob")))
