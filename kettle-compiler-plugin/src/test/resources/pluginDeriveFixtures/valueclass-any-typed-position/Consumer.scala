package kettle.consumer.vc62any
import kettle.sample.anyBox

object Consumer:
  def run: Double = anyBox.asInstanceOf[kettle.sample.Meters].v
