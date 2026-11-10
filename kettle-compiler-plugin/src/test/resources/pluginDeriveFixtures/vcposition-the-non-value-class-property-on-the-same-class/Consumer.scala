package kettle.consumer.vcpropctl
import kettle.sample.makeBox

object Consumer {
  def control: Int = makeBox(5.0).plainCount
  def run: Int = control
}
