package kettle.consumer.vc17

object Consumer:
  def run: Double = kettle.sample.raw(kettle.sample.stretch(3.0))
