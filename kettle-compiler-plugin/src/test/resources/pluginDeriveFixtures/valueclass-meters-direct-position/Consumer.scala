package kettle.consumer.vc17

object Consumer:
  def run: Double = kettle.sample.raw(kettle.sample.stretch(kettle.sample.Meters(3.0)))
