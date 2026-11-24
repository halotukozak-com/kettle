package kettle.consumer.vc17
import kettle.sample.stretch

object Consumer {
  def run: Double = stretch(kettle.sample.Meters(3.0)).v
}
