package kettle.consumer.vc17named

object Bad:
  def run: Double = kettle.sample.raw(kettle.sample.stretch(kettle.sample.Meters(3.0)))
